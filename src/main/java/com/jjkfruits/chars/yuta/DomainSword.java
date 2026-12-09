package com.jjkfruits.chars.yuta;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.summons.entity.SummonBase;
import com.jjkfruits.util.FX;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One of the countless swords of Authentic Mutual Love. A real sword (rendered with a vanilla sword item model, see
 * {@code DomainSwordRenderer}) that is stuck point-down in the domain floor, pushes itself out of the ground when
 * it appears, tears itself out again when the domain launches it, turns towards its victim and flies at it,
 * homing a little, and hurts it on contact. A sword that misses sticks into whatever block it hits and can be
 * launched again later.
 *
 * <p>The entity position is the sword's TIP; its yaw/pitch (synced like any entity's) give the direction the tip
 * points to ({@link Entity#calculateViewVector}). All movement runs on the server; the client only draws it.
 * Never saved: it only lives while its {@link YutaDomain} is open and vanishes when the domain collapses.
 */
public class DomainSword extends Entity {
    public static final int STUCK = 0;
    /** A new sword pushing itself up out of the floor. */
    public static final int EMERGING = 1;
    /** Torn out of the ground, rising and turning towards the victim. */
    public static final int RISING = 2;
    public static final int FLYING = 3;

    /** Number of sword looks (see {@link #stack}). */
    public static final int VARIANTS = 5;
    /** How deep the tip of a stuck sword sits in the ground (blocks). */
    public static final double BURY = 0.45;
    private static final double EMERGE_DEPTH = 2.6;
    private static final int EMERGE_TICKS = 10;
    private static final int RISE_TICKS = 14;
    private static final double RISE_HEIGHT = 2.4;
    private static final double SPEED = 1.45;
    private static final int MAX_FLIGHT = 50;

    private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(DomainSword.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_VARIANT = SynchedEntityData.defineId(DomainSword.class, EntityDataSerializers.INT);

    private static ItemStack[] stacks;
    private static ItemStack[] glowingStacks;

    // ---- server only ----
    @Nullable
    YutaDomain domain;
    private @Nullable LivingEntity target;
    private int stateTicks;
    private int delay;
    private Vec3 from = Vec3.ZERO;
    private Vec3 fromDir = new Vec3(0, -1, 0);
    private Vec3 restPos = Vec3.ZERO;
    private Vec3 dir = new Vec3(0, -1, 0);

    public DomainSword(EntityType<? extends DomainSword> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        setNoGravity(true);
    }

    // ---- set up (server) -------------------------------------------------------------------------------------

    /** A sword already stuck at {@code tip} pointing along {@code dir}. */
    void setStuck(Vec3 tip, Vec3 tipDir) {
        this.dir = tipDir.normalize();
        this.restPos = tip;
        setPos(tip.x, tip.y, tip.z);
        aim(this.dir);
        setState(STUCK);
    }

    /** A sword that will push itself out of the ground to {@code tip}, starting after {@code delay} ticks. */
    void setEmerging(Vec3 tip, Vec3 tipDir, int delay) {
        this.dir = tipDir.normalize();
        this.restPos = tip;
        this.delay = delay;
        // starts buried below its resting place (further along the tip direction, i.e. down into the ground)
        Vec3 start = tip.add(this.dir.scale(EMERGE_DEPTH));
        setPos(start.x, start.y, start.z);
        aim(this.dir);
        setState(EMERGING);
    }

    void setVariant(int variant) {
        this.entityData.set(DATA_VARIANT, Math.floorMod(variant, VARIANTS));
    }

    /** Tear the sword out of the ground and send it at the victim. Only stuck swords can be launched. */
    boolean launch(LivingEntity victim) {
        if (getState() != STUCK || isRemoved()) {
            return false;
        }
        this.target = victim;
        this.from = position();
        this.fromDir = this.dir;
        setState(RISING);
        if (level() instanceof ServerLevel level) {
            Vec3 ground = groundPoint();
            BlockState floor = level.getBlockState(BlockPos.containing(ground.add(0, -0.3, 0)));
            if (!floor.isAir()) {
                FX.burst(level, new BlockParticleOption(ParticleTypes.BLOCK, floor), ground, 14, 0.25, 0.15);
            }
            level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.8F, 0.6F + this.random.nextFloat() * 0.3F);
        }
        return true;
    }

    public boolean isStuck() {
        return getState() == STUCK;
    }

    public boolean isBusy() {
        return getState() == RISING || getState() == FLYING;
    }

    // ---- synced data -----------------------------------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_STATE, STUCK);
        builder.define(DATA_VARIANT, 0);
    }

    public int getState() {
        return this.entityData.get(DATA_STATE);
    }

    private void setState(int s) {
        this.entityData.set(DATA_STATE, s);
        this.stateTicks = 0;
    }

    public int getVariant() {
        return this.entityData.get(DATA_VARIANT);
    }

    /** The sword item drawn for this entity; flying swords shine with cursed energy (enchantment glint). */
    public ItemStack displayStack() {
        if (stacks == null || glowingStacks == null) {
            ItemStack[] plain = {
                new ItemStack(Items.IRON_SWORD), new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.NETHERITE_SWORD),
                new ItemStack(Items.IRON_SWORD), new ItemStack(Items.GOLDEN_SWORD)
            };
            ItemStack[] glow = new ItemStack[plain.length];
            for (int i = 0; i < plain.length; i++) {
                glow[i] = plain[i].copy();
                glow[i].set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            }
            stacks = plain;
            glowingStacks = glow;
        }
        int v = Math.floorMod(getVariant(), VARIANTS);
        return isBusy() ? glowingStacks[v] : stacks[v];
    }

    // ---- ticking ---------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        YutaDomain d = this.domain;
        if (d == null || d.isClosed()) {
            discard();
            return;
        }
        if (d.isCollapsing()) {
            // the domain dissolves: every sword shatters into light
            FX.burst(level, FX.dust(0xFFFFFF, 1.0F), centerPoint(), 4, 0.3, 0.02);
            discard();
            return;
        }
        this.stateTicks++;
        switch (getState()) {
            case EMERGING -> tickEmerging(level);
            case RISING -> tickRising(level, d);
            case FLYING -> tickFlying(level, d);
            default -> {
            }
        }
    }

    private void tickEmerging(ServerLevel level) {
        if (this.delay > 0) {
            this.delay--;
            this.stateTicks = 0;
            return;
        }
        if (this.stateTicks == 1) {
            Vec3 ground = groundPoint();
            BlockState floor = level.getBlockState(BlockPos.containing(ground.add(0, -0.3, 0)));
            if (!floor.isAir()) {
                FX.burst(level, new BlockParticleOption(ParticleTypes.BLOCK, floor), ground, 10, 0.2, 0.12);
            }
            if (this.random.nextInt(3) == 0) {
                level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.5F, 0.5F + this.random.nextFloat() * 0.4F);
            }
        }
        double k = Math.min(1.0, this.stateTicks / (double) EMERGE_TICKS);
        k = 1.0 - (1.0 - k) * (1.0 - k);
        // pushed back out of the ground, against the tip direction, up to its resting place
        Vec3 p = this.restPos.add(this.dir.scale(EMERGE_DEPTH * (1.0 - k)));
        setPos(p.x, p.y, p.z);
        if (this.stateTicks >= EMERGE_TICKS) {
            setStuck(this.restPos, this.dir);
            FX.burst(level, FX.dust(this.domain != null ? this.domain.swordColor() : 0xFFC0E0, 0.8F), groundPoint().add(0, 0.2, 0), 4, 0.2, 0.01);
        }
    }

    private void tickRising(ServerLevel level, YutaDomain d) {
        LivingEntity t = validTarget(d, this.target) ? this.target : d.nearestVictim(position());
        this.target = t;
        int s = this.stateTicks;
        // pulled straight up out of the ground (fast at first), then hovering and trembling while it takes aim
        double up = RISE_HEIGHT * (1.0 - Math.pow(1.0 - Math.min(1.0, s / 7.0), 3));
        Vec3 p = this.from.add(0, up, 0);
        if (s > 7) {
            p = p.add((this.random.nextDouble() - 0.5) * 0.06, (this.random.nextDouble() - 0.5) * 0.06, (this.random.nextDouble() - 0.5) * 0.06);
        }
        setPos(p.x, p.y, p.z);
        Vec3 want = t != null ? aimPoint(t).subtract(position()) : this.fromDir;
        if (want.lengthSqr() < 1.0E-4) {
            want = this.fromDir;
        }
        double k = Mth.clamp(s / (double) (RISE_TICKS - 2), 0.0, 1.0);
        k = k * k * (3.0 - 2.0 * k);
        Vec3 turned = this.fromDir.scale(1.0 - k).add(want.normalize().scale(k));
        if (turned.lengthSqr() < 1.0E-3) {
            turned = new Vec3(0.3, 0, 0.3).add(want.normalize());
        }
        this.dir = turned.normalize();
        aim(this.dir);
        if (s % 2 == 0) {
            FX.point(level, FX.dust(d.swordColor(), 0.9F), centerPoint());
        }
        if (s >= RISE_TICKS) {
            setState(FLYING);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1.0F, 1.2F + this.random.nextFloat() * 0.3F);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.6F, 1.5F);
        }
    }

    private void tickFlying(ServerLevel level, YutaDomain d) {
        LivingEntity t = validTarget(d, this.target) ? this.target : d.nearestVictim(position());
        this.target = t;
        if (t != null) {
            Vec3 want = aimPoint(t).subtract(position());
            if (want.lengthSqr() > 1.0E-4) {
                this.dir = this.dir.scale(0.72).add(want.normalize().scale(0.28)).normalize();
            }
        }
        Vec3 p0 = position();
        Vec3 p1 = p0.add(this.dir.scale(SPEED));
        aim(this.dir);

        // trail in the colour of the copied technique
        FX.point(level, FX.dust(d.swordColor(), 1.3F), p0.subtract(this.dir.scale(1.0)));
        FX.point(level, FX.dust(0xFFFFFF, 0.7F), p0.subtract(this.dir.scale(0.4)));
        if (this.stateTicks % 3 == 0) {
            FX.point(level, ParticleTypes.END_ROD, p0.subtract(this.dir.scale(1.6)));
        }

        // hit a victim on the way?
        LivingEntity hit = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(p0, p1).inflate(1.0), e -> canHit(d, e))) {
            AABB box = e.getBoundingBox().inflate(0.35);
            if (box.contains(p1) || box.clip(p0, p1).isPresent()) {
                double dd = e.distanceToSqr(p0);
                if (dd < best) {
                    best = dd;
                    hit = e;
                }
            }
        }
        if (hit != null) {
            strike(level, d, hit);
            return;
        }
        // hit a block: it sticks where it is; flew out of the domain or too long: it shatters
        BlockPos bp = BlockPos.containing(p1);
        boolean solid = !level.getBlockState(bp).getCollisionShape(level, bp).isEmpty();
        if (!solid && (this.stateTicks > MAX_FLIGHT || !d.contains(p1))) {
            // nothing to stick into (it would hang in mid-air): it breaks apart into light, the field grows a new one
            FX.burst(level, FX.dust(d.swordColor(), 1.0F), centerPoint(), 8, 0.35, 0.03);
            FX.burst(level, ParticleTypes.END_ROD, centerPoint(), 4, 0.3, 0.04);
            discard();
            return;
        }
        if (solid) {
            Vec3 tip = p1.subtract(this.dir.scale(0.2));
            setStuck(tip, this.dir);
            this.target = null;
            level.playSound(null, tip.x, tip.y, tip.z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 0.9F, 0.9F + this.random.nextFloat() * 0.2F);
            BlockState st = level.getBlockState(bp);
            if (!st.isAir()) {
                FX.burst(level, new BlockParticleOption(ParticleTypes.BLOCK, st), tip, 8, 0.2, 0.1);
            }
            return;
        }
        setPos(p1.x, p1.y, p1.z);
    }

    /** The sword runs the victim through: domain damage, sparks in the sword colour, then it breaks apart. */
    private void strike(ServerLevel level, YutaDomain d, LivingEntity victim) {
        Vec3 at = victim.position().add(0, victim.getBbHeight() * 0.55, 0);
        LivingEntity caster = d.caster();
        DamageSource src = caster != null ? CursedPowers.damage(level, CursedPowers.DOMAIN, caster) : CursedPowers.damage(level, CursedPowers.DOMAIN, victim);
        // a hail of swords: every blade counts, the hurt cooldown does not swallow the next one
        victim.invulnerableTime = 0;
        victim.hurtServer(level, src, YutaDomain.SWORD_DAMAGE);
        victim.setDeltaMovement(victim.getDeltaMovement().add(this.dir.x * 0.25, 0.08, this.dir.z * 0.25));
        victim.hurtMarked = true;
        FX.burst(level, ParticleTypes.CRIT, at, 14, 0.35, 0.35);
        FX.burst(level, ParticleTypes.ENCHANTED_HIT, at, 10, 0.3, 0.3);
        FX.burst(level, FX.dust(d.swordColor(), 1.5F), at, 12, 0.35, 0.05);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0F, 0.9F + this.random.nextFloat() * 0.3F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.8F, 1.1F);
        if (victim instanceof ServerPlayer p) {
            FX.flash(p, d.swordColor(), 0.3F, 6);
        }
        discard();
    }

    private static boolean validTarget(YutaDomain d, @Nullable LivingEntity e) {
        return e != null && e.isAlive() && !e.isRemoved() && e.level() == d.level && d.contains(e.position()) && canHit(d, e);
    }

    /** Domain victims only: never the caster, never the caster's own summons (Rika ...). */
    static boolean canHit(YutaDomain d, LivingEntity e) {
        if (!e.isAlive() || e.isSpectator() || d.isCaster(e) || !d.isTrapped(e)) {
            return false;
        }
        return !(e instanceof SummonBase s && d.casterId.equals(s.getOwnerId()));
    }

    private static Vec3 aimPoint(LivingEntity t) {
        return t.position().add(0, t.getBbHeight() * 0.55, 0);
    }

    // ---- geometry --------------------------------------------------------------------------------------------

    private void aim(Vec3 d) {
        double h = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (Mth.atan2(-d.y, h) * Mth.RAD_TO_DEG);
        setYRot(yaw);
        setXRot(pitch);
    }

    /** Where the blade of a stuck sword comes out of the ground. */
    private Vec3 groundPoint() {
        return this.restPos.subtract(this.dir.scale(BURY));
    }

    /** Middle of the blade. */
    private Vec3 centerPoint() {
        return position().subtract(this.dir.scale(0.9));
    }

    // ---- plain non-living entity ---------------------------------------------------------------------------

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    /** The tiny hitbox would hide swords past ~25 blocks: draw them across the whole dome and beyond. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 72.0 * 72.0;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    protected boolean couldAcceptPassenger() {
        return false;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    public void push(Entity entity) {
    }
}
