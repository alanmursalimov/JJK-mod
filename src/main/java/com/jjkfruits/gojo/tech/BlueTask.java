package com.jjkfruits.gojo.tech;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.gojo.GojoTasks;
import com.jjkfruits.mixin.BlockDisplayAccessor;
import com.jjkfruits.mixin.DisplayAccessor;
import com.jjkfruits.util.FX;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Lapse: Blue. A point of attraction: pulls entities in, rips nearby blocks out and spins them around itself,
 * then drops everything it collected as items when it fades. Obsidian and bedrock stay where they are.
 * <p>
 * The player's Blue is a toggle: it stays out, follows the crosshair and drains cursed energy until it is switched
 * off (or the energy runs out).
 */
public final class BlueTask implements GojoTasks.Task {
    public static final int LIFETIME = 70;
    private static final double PULL_RADIUS = 9.0;
    private static final int BLOCK_RADIUS = 4;
    /** Blocks shown spinning in the ball at once; older ones get crushed into the core (still dropped at the end). */
    private static final int MAX_VISIBLE = 40;
    /** Blocks Blue can hold in total before it stops ripping more out. */
    private static final int MAX_COLLECTED = 512;
    /** Tag on Blue's block displays, so leftovers (after a crash) are removed when they load. */
    public static final String DISPLAY_TAG = "jjkfruits_blue_block";

    /** Energy per tick while a steered Blue is out (regeneration is 3 per tick). */
    public static final float DRAIN = 4.5F;
    public static final float DRAIN_MAXIMUM = 7.0F;
    /** How far in front of the caster a steered Blue floats (shorter if the crosshair is on something closer). */
    private static final double STEER_MIN = 3.0;
    private static final double STEER_MAX = 24.0;

    private final ServerLevel level;
    private final ServerPlayer caster;
    private Vec3 center;
    private final boolean steered;
    private final boolean maximumOutput;
    private final double scale;
    private final @Nullable Domain startDomain;
    private int age;
    /** A ripped-out block on its way to (or locked into) its slot in the ball. */
    private static final class Held {
        final Display.BlockDisplay display;
        final Vec3 offset;
        Vec3 pos;
        boolean locked;

        Held(Display.BlockDisplay display, Vec3 offset, Vec3 pos) {
            this.display = display;
            this.offset = offset;
            this.pos = pos;
        }
    }

    private final List<Held> flying = new ArrayList<>();
    private int slotCounter;
    private Vec3 lastCenter;
    private final List<BlockState> collected = new ArrayList<>();

    public BlueTask(ServerLevel level, ServerPlayer caster, Vec3 center, boolean maximumOutput) {
        this(level, caster, center, maximumOutput, false);
    }

    /** @param steered toggle mode: no time limit, follows the caster's crosshair, drains energy */
    public BlueTask(ServerLevel level, ServerPlayer caster, Vec3 center, boolean maximumOutput, boolean steered) {
        this.level = level;
        this.caster = caster;
        this.center = center;
        this.steered = steered;
        this.lastCenter = center;
        this.maximumOutput = maximumOutput;
        this.scale = maximumOutput ? 1.6 : 1.0;
        this.startDomain = DomainManager.domainAt(level, center);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.0F, 1.8F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.6F, 2.0F);
    }

    @Override
    public boolean tick() {
        this.age++;
        if (this.steered && !steer()) {
            return false;
        }
        if (!this.steered && this.age > LIFETIME || DomainManager.domainAt(this.level, this.center) != this.startDomain) {
            return false;
        }
        visuals();
        pullEntities();
        if (this.steered || this.age < LIFETIME - 15) {
            ripBlocks();
        }
        steerBlocks();
        this.lastCenter = this.center;
        if (this.age % 20 == 0) {
            this.level.playSound(null, this.center.x, this.center.y, this.center.z, SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 2.0F, 2.0F);
        }
        return true;
    }

    /** Toggle mode: keep going while switched on and paid for, and move towards the crosshair. */
    private boolean steer() {
        CursedData data = CursedData.get(this.caster);
        if (!data.blueActive || !data.hasPowers(com.jjkfruits.core.Sorcerer.GOJO) || !this.caster.isAlive() || this.caster.hasDisconnected() || this.caster.level() != this.level) {
            return false;
        }
        if (!this.caster.isCreative() && !data.trySpend(this.maximumOutput ? DRAIN_MAXIMUM : DRAIN)) {
            this.caster.sendOverlayMessage(Component.translatable("message.jjkfruits.blue_out").withColor(FX.GOJO_BLUE));
            return false;
        }
        // Blocks only: the mobs Blue pulls in must not drag it back towards the caster.
        Vec3 eye = this.caster.getEyePosition();
        Vec3 look = this.caster.getLookAngle();
        BlockHitResult hit = this.level.clip(new ClipContext(eye, eye.add(look.scale(STEER_MAX)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.caster));
        Vec3 target = hit.getType() == HitResult.Type.MISS ? eye.add(look.scale(12.0)) : hit.getLocation().subtract(look.scale(1.5));
        double dist = target.distanceTo(eye);
        if (dist < STEER_MIN) {
            target = eye.add(this.caster.getLookAngle().scale(STEER_MIN));
        }
        // Smooth follow so it glides after the mouse instead of teleporting.
        this.center = this.center.add(target.subtract(this.center).scale(0.3));
        return true;
    }

    private void visuals() {
        double pulse = 0.9 + 0.15 * Math.sin(this.age * 0.6);
        double r = 0.8 * this.scale * pulse;
        FX.sphere(this.level, FX.dust(FX.GOJO_BLUE, 2.2F), this.center, r, 18, true);
        FX.sphere(this.level, FX.dust(FX.LIGHT_BLUE, 1.0F), this.center, r * 0.5, 6, true);
        FX.point(this.level, FX.dust(FX.WHITE, 1.5F), this.center);
        // swirling rings and inward-flowing streams
        FX.ring(this.level, FX.dust(FX.LIGHT_BLUE, 0.8F), this.center, new Vec3(Math.sin(this.age * 0.2), 1, Math.cos(this.age * 0.2)), 1.6 * this.scale, 14, this.age * 0.3);
        FX.ring(this.level, FX.dust(FX.GOJO_BLUE, 0.8F), this.center, new Vec3(1, Math.sin(this.age * 0.15), 0), 2.2 * this.scale, 18, -this.age * 0.25);
        FX.implode(this.level, FX.dust(FX.GOJO_BLUE, 0.7F), this.center, PULL_RADIUS * this.scale * 0.6, 10);
        FX.implode(this.level, ParticleTypes.PORTAL, this.center, 3.0 * this.scale, 6);
    }

    private void pullEntities() {
        double radius = PULL_RADIUS * this.scale;
        AABB box = new AABB(this.center, this.center).inflate(radius);
        for (Entity e : this.level.getEntities((Entity) null, box, e -> e.isAlive() && !e.isSpectator() && !(e instanceof Display))) {
            if (e == this.caster || e.isAlliedTo(this.caster)) {
                continue;
            }
            Vec3 to = this.center.subtract(e.position().add(0, e.getBbHeight() / 2, 0));
            double dist = to.length();
            if (dist > radius || dist < 0.05) {
                continue;
            }
            double strength = 0.12 + 0.35 * (1.0 - dist / radius);
            Vec3 v = e.getDeltaMovement().scale(0.6).add(to.normalize().scale(strength));
            e.setDeltaMovement(v);
            e.hurtMarked = true;
            e.fallDistance = 0;
            if (e instanceof LivingEntity le && dist < 1.8 * this.scale && this.age % 10 == 0) {
                le.hurtServer(this.level, CursedPowers.damage(this.level, CursedPowers.CURSED_TECHNIQUE, this.caster), (float) (4.0 * this.scale));
            }
            if (e instanceof ItemEntity item && dist < 1.0) {
                item.setDeltaMovement(Vec3.ZERO);
            }
        }
    }

    private void ripBlocks() {
        if (this.collected.size() >= MAX_COLLECTED * this.scale) {
            return;
        }
        int r = (int) Math.round(BLOCK_RADIUS * this.scale);
        BlockPos c = BlockPos.containing(this.center);
        int grabbed = 0;
        int perTick = (int) Math.round(5 * this.scale);
        for (int i = 0; i < 90 && grabbed < perTick; i++) {
            BlockPos p = c.offset(this.level.getRandom().nextInt(2 * r + 1) - r, this.level.getRandom().nextInt(2 * r + 1) - r, this.level.getRandom().nextInt(2 * r + 1) - r);
            if (p.distToCenterSqr(this.center) > r * r) {
                continue;
            }
            BlockState state = this.level.getBlockState(p);
            if (state.getFluidState().isSource() || this.level.getBlockEntity(p) != null || !CursedPowers.canTechniqueBreak(this.level, p, state, true)) {
                continue;
            }
            this.level.setBlock(p, state.getFluidState().createLegacyBlock(), Block.UPDATE_ALL);
            this.collected.add(state);
            grabbed++;
            this.level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, state), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.05);
            showBlock(state, Vec3.atCenterOf(p));
        }
    }

    /** Spawn the display of a ripped block. When the ball is full, the oldest block is crushed into the core. */
    private void showBlock(BlockState state, Vec3 from) {
        if (this.flying.size() >= MAX_VISIBLE * this.scale) {
            Held oldest = this.flying.remove(0);
            oldest.display.discard();
            FX.point(this.level, FX.dust(FX.LIGHT_BLUE, 1.0F), oldest.pos);
        }
        Display.BlockDisplay d = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, this.level);
        ((BlockDisplayAccessor) d).jjkfruits$setBlockState(state);
        ((DisplayAccessor) d).jjkfruits$setPosRotInterpolationDuration(2);
        d.addTag(DISPLAY_TAG);
        // the block's corner sits at the entity position: shift by half a block so it is centred
        d.setPos(from.subtract(0.5, 0.5, 0.5));
        this.level.addFreshEntity(d);
        this.flying.add(new Held(d, slotOffset(this.slotCounter++), from));
    }

    /** Points spread evenly over nested shells: a tight ball around the centre. */
    private Vec3 slotOffset(int i) {
        int n = (int) (MAX_VISIBLE * this.scale);
        int k = i % n;
        double golden = Math.PI * (3.0 - Math.sqrt(5.0));
        double y = 1.0 - 2.0 * (k + 0.5) / n;
        double ring = Math.sqrt(1.0 - y * y);
        double theta = golden * k;
        double radius = (0.9 + 0.9 * Math.cbrt((k + 1.0) / n)) * this.scale;
        return new Vec3(Math.cos(theta) * ring, y, Math.sin(theta) * ring).scale(radius);
    }

    /**
     * Blocks are sucked straight into their slot and then locked there: the whole ball spins slowly and moves
     * exactly with Blue, so nothing flies off or trails behind, however fast Blue is moved.
     */
    private void steerBlocks() {
        Vec3 shift = this.center.subtract(this.lastCenter);
        double angle = this.age * 0.12;
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        for (Held h : this.flying) {
            if (!h.display.isAlive()) {
                continue;
            }
            Vec3 o = h.offset;
            Vec3 target = this.center.add(o.x * cos - o.z * sin, o.y, o.x * sin + o.z * cos);
            if (h.locked) {
                h.pos = target;
            } else {
                // carried along with Blue, then pulled in fast
                h.pos = h.pos.add(shift);
                Vec3 to = target.subtract(h.pos);
                if (to.length() < 0.5) {
                    h.pos = target;
                    h.locked = true;
                } else {
                    h.pos = h.pos.add(to.scale(0.4));
                }
            }
            h.display.setPos(h.pos.subtract(0.5, 0.5, 0.5));
        }
    }

    @Override
    public void finish() {
        if (this.steered) {
            CursedData data = CursedData.get(this.caster);
            if (data.blueActive) {
                data.blueActive = false;
                data.markDirty();
            }
        }
        // Everything collapses: the flying blocks vanish and drop as items at the centre.
        for (Held h : this.flying) {
            h.display.discard();
        }
        BlockPos at = BlockPos.containing(this.center);
        for (BlockState state : this.collected) {
            Block.dropResources(state, this.level, at);
        }
        this.flying.clear();
        this.collected.clear();
        FX.explode(this.level, FX.dust(FX.LIGHT_BLUE, 1.2F), this.center, 40, 0.5);
        FX.burst(this.level, ParticleTypes.REVERSE_PORTAL, this.center, 30, 0.6, 0.1);
        this.level.playSound(null, this.center.x, this.center.y, this.center.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 2.0F, 1.6F);
    }
}
