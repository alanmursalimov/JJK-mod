package com.jjkfruits.summons.entity;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.curse.Bond;
import com.jjkfruits.curse.CurseBase;
import com.jjkfruits.summons.SummonKind;
import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Shared base of every summon: an owner (saved), loyalty rules (never hurts the owner or the owner's other
 * summons), defending the owner, no loot, a shadow/dust farewell and automatic removal when the owner is gone.
 * Summons are never written to disk (they vanish with the chunk / server), so there can be no orphans; if one is
 * loaded anyway it removes itself on its first tick because its owner is not online.
 */
public abstract class SummonBase extends PathfinderMob {
    @Nullable
    protected UUID ownerId;
    private boolean vanished;

    protected SummonBase(EntityType<? extends SummonBase> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder baseAttributes(double health, double speed, double damage) {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, health)
            .add(Attributes.MOVEMENT_SPEED, speed)
            .add(Attributes.ATTACK_DAMAGE, damage)
            .add(Attributes.FOLLOW_RANGE, 40.0)
            .add(Attributes.STEP_HEIGHT, 1.0)
            .add(Attributes.SAFE_FALL_DISTANCE, 64.0);
    }

    public abstract SummonKind kind();

    /** Mahoraga: attacks everyone, the summoner included. */
    public boolean hostileToOwner() {
        return false;
    }

    /** Defends the owner (targets what hurt the owner / what the owner hits / nearby hostiles). */
    protected boolean fightsForOwner() {
        return true;
    }

    /** Teleports to the owner when too far away. */
    protected boolean followsOwner() {
        return true;
    }

    /** Keeps living (and fighting) while its owner is dead, offline or elsewhere (untamed Mahoraga). */
    protected boolean staysWithoutOwner() {
        return false;
    }

    /** Lifetime in ticks, -1 for unlimited. */
    protected int maxLifeTicks() {
        return -1;
    }

    protected int fxColor() {
        return 0x0A0A0A;
    }

    public @Nullable UUID getOwnerId() {
        return this.ownerId;
    }

    public void setOwner(ServerPlayer owner) {
        this.ownerId = owner.getUUID();
    }

    public boolean isOwnedBy(@Nullable Entity entity) {
        return entity != null && this.ownerId != null && this.ownerId.equals(entity.getUUID());
    }

    public @Nullable ServerPlayer getOwner() {
        if (this.ownerId == null || !(level() instanceof ServerLevel level)) {
            return null;
        }
        return level.getServer().getPlayerList().getPlayer(this.ownerId);
    }

    // ---- loyalty ---------------------------------------------------------------------------------------------

    private boolean isFriendlySummon(@Nullable Entity e) {
        return e instanceof SummonBase other && this.ownerId != null && this.ownerId.equals(other.ownerId)
            && !(other instanceof Mahoraga m && !m.isTamed()) && !(this instanceof Mahoraga self && !self.isTamed());
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (target == this) {
            return false;
        }
        if (!hostileToOwner() && (isOwnedBy(target) || isFriendlySummon(target))) {
            return false;
        }
        if (!hostileToOwner() && target instanceof CurseBase c && c.isBound() && getOwner() instanceof ServerPlayer o && !Bond.mayHarm(o, c)) {
            return false;
        }
        return super.canAttack(target);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        if (attacker != null && !hostileToOwner() && (isOwnedBy(attacker) || isFriendlySummon(attacker))) {
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    // ---- lifecycle ------------------------------------------------------------------------------------------

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        ServerPlayer owner = getOwner();
        if (owner == null || !owner.isAlive() || owner.isRemoved() || owner.level() != level) {
            if (staysWithoutOwner()) {
                if (fightsForOwner() && this.tickCount % 8 == 0) {
                    updateTarget(level, null);
                }
                summonTick(level, null);
                return;
            }
            dismiss();
            return;
        }
        int life = maxLifeTicks();
        if (life > 0 && this.tickCount > life) {
            dismiss();
            return;
        }
        if (followsOwner() && !hasControllingPassenger()) {
            double d = distanceToSqr(owner);
            if (d > 40.0 * 40.0 || (d > 26.0 * 26.0 && getTarget() == null)) {
                teleportNear(owner);
            }
        }
        if (fightsForOwner() && this.tickCount % 8 == 0) {
            updateTarget(level, owner);
        }
        summonTick(level, owner);
    }

    /** Per-tick behaviour of the concrete summon (owner is null only for summons that {@link #staysWithoutOwner()}). */
    protected void summonTick(ServerLevel level, ServerPlayer owner) {
    }

    // ---- targeting -------------------------------------------------------------------------------------------

    protected boolean isValidFoe(@Nullable LivingEntity e) {
        if (e == null || e == this || !e.isAlive() || e.isRemoved() || e.isSpectator()) {
            return false;
        }
        if (e instanceof Player p && p.isCreative()) {
            return false;
        }
        return canAttack(e);
    }

    protected void updateTarget(ServerLevel level, ServerPlayer owner) {
        LivingEntity current = getTarget();
        LivingEntity wanted = pickTarget(level, owner);
        if (wanted != null) {
            if (wanted != current) {
                setTarget(wanted);
            }
        } else if (current != null && (!isValidFoe(current) || current.distanceToSqr(owner) > 30.0 * 30.0)) {
            setTarget(null);
        }
    }

    protected @Nullable LivingEntity pickTarget(ServerLevel level, ServerPlayer owner) {
        LivingEntity attacker = owner.getLastHurtByMob();
        if (isValidFoe(attacker) && owner.tickCount - owner.getLastHurtByMobTimestamp() < 120) {
            return attacker;
        }
        LivingEntity victim = owner.getLastHurtMob();
        if (isValidFoe(victim) && owner.tickCount - owner.getLastHurtMobTimestamp() < 120) {
            return victim;
        }
        LivingEntity current = getTarget();
        if (isValidFoe(current) && current.distanceToSqr(owner) < 24.0 * 24.0) {
            return current;
        }
        return nearestThreat(level, owner, 14.0);
    }

    protected @Nullable LivingEntity nearestThreat(ServerLevel level, ServerPlayer owner, double radius) {
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (Mob m : level.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(radius), e -> e instanceof Enemy && !(e instanceof SummonBase) && !(e instanceof CurseBase c && c.isBound()))) {
            if (!isValidFoe(m)) {
                continue;
            }
            double d = m.distanceToSqr(owner);
            if (d < bestD) {
                bestD = d;
                best = m;
            }
        }
        return best;
    }

    // ---- movement helpers ------------------------------------------------------------------------------------

    protected void teleportNear(Entity target) {
        for (int i = 0; i < 12; i++) {
            double x = target.getX() + (this.random.nextDouble() - 0.5) * 6.0;
            double y = target.getY() + this.random.nextInt(3) - 1;
            double z = target.getZ() + (this.random.nextDouble() - 0.5) * 6.0;
            if (level().noCollision(this, getBoundingBox().move(x - getX(), y - getY(), z - getZ()))) {
                arriveAt(x, y, z);
                return;
            }
        }
        arriveAt(target.getX(), target.getY(), target.getZ());
    }

    protected void arriveAt(double x, double y, double z) {
        fxPulse(12);
        teleportTo(x, y, z);
        getNavigation().stop();
        fxPulse(12);
    }

    /** Turn smoothly to face a point (used while an attack locks the body in place). */
    protected void faceTowards(Vec3 point, float maxTurn) {
        double dx = point.x - getX();
        double dz = point.z - getZ();
        float want = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
        float yaw = Mth.approachDegrees(getYRot(), want, maxTurn);
        setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
    }

    protected void fxPulse(int count) {
        if (level() instanceof ServerLevel level) {
            Vec3 c = position().add(0, getBbHeight() / 2, 0);
            FX.burst(level, FX.dust(fxColor(), 1.2F), c, count, Math.max(0.3, getBbWidth() * 0.4), 0.02);
        }
    }

    // ---- going away --------------------------------------------------------------------------------------------

    /** Leave with a shadow/dust effect (dismissed, owner left, lifetime over). */
    public void dismiss() {
        if (this.vanished || isRemoved()) {
            return;
        }
        this.vanished = true;
        vanishFx();
        ejectPassengers();
        discard();
    }

    protected void vanishFx() {
        if (level() instanceof ServerLevel level) {
            Vec3 c = position().add(0, getBbHeight() / 2, 0);
            double w = Math.max(0.4, getBbWidth() * 0.5);
            FX.burst(level, FX.dust(fxColor(), 1.6F), c, 36, w, 0.03);
            FX.burst(level, ParticleTypes.LARGE_SMOKE, c, 14, w, 0.03);
            FX.burst(level, ParticleTypes.SOUL, c, 6, w, 0.04);
        }
    }

    @Override
    protected void tickDeath() {
        if (!this.vanished && level() instanceof ServerLevel) {
            this.vanished = true;
            vanishFx();
            ejectPassengers();
        }
        remove(RemovalReason.KILLED);
    }

    @Override
    protected boolean shouldDropLoot(ServerLevel level) {
        return false;
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    public void checkDespawn() {
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
        return false;
    }

    // ---- save data (kept for completeness; summons are not written to chunks) --------------------------------------

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.ownerId != null) {
            output.putString("SummonOwner", this.ownerId.toString());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        input.getString("SummonOwner").ifPresent(s -> {
            try {
                this.ownerId = UUID.fromString(s);
            } catch (IllegalArgumentException ignored) {
            }
        });
    }
}
