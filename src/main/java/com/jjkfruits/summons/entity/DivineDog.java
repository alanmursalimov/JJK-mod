package com.jjkfruits.summons.entity;

import java.util.EnumSet;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.summons.SummonKind;
import com.jjkfruits.summons.SummonManager;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * One of Megumi's two Divine Dogs (white = variant 0, black = variant 1). They hunt in a pack: both circle the
 * target on opposite sides and take turns leaping in. When one falls, the survivor inherits its power.
 */
public class DivineDog extends SummonBase {
    private static final EntityDataAccessor<Integer> DATA_VARIANT = SynchedEntityData.defineId(DivineDog.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HUNTING = SynchedEntityData.defineId(DivineDog.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_POWERED = SynchedEntityData.defineId(DivineDog.class, EntityDataSerializers.BOOLEAN);

    private int leapTicks;
    private int leapCooldown = 20;
    private int biteCooldown;
    private boolean leapHit;

    public DivineDog(EntityType<? extends DivineDog> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return baseAttributes(26.0, 0.42, 5.0).add(Attributes.SCALE, 1.15);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, 0);
        builder.define(DATA_HUNTING, false);
        builder.define(DATA_POWERED, false);
    }

    @Override
    public SummonKind kind() {
        return SummonKind.DIVINE_DOGS;
    }

    public int getVariant() {
        return this.entityData.get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(DATA_VARIANT, variant);
    }

    public boolean isHunting() {
        return this.entityData.get(DATA_HUNTING);
    }

    public boolean isPowered() {
        return this.entityData.get(DATA_POWERED);
    }

    @Override
    protected int fxColor() {
        return getVariant() == 0 ? 0xF2F2F2 : 0x0A0A0A;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new HuntGoal());
        this.goalSelector.addGoal(5, new com.jjkfruits.summons.goal.FollowOwnerGoal(this, 1.5, 4.0, 2.5));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected void summonTick(ServerLevel level, ServerPlayer owner) {
        boolean hunting = getTarget() != null;
        if (hunting != isHunting()) {
            this.entityData.set(DATA_HUNTING, hunting);
        }
        if (this.biteCooldown > 0) {
            this.biteCooldown--;
        }
        if (this.leapCooldown > 0) {
            this.leapCooldown--;
        }
        if (isPowered() && this.tickCount % 3 == 0) {
            FX.point(level, ParticleTypes.SOUL_FIRE_FLAME, position().add((this.random.nextDouble() - 0.5) * 0.6, 0.3 + this.random.nextDouble() * 0.7, (this.random.nextDouble() - 0.5) * 0.6));
        }
        if (this.leapTicks > 0) {
            this.leapTicks--;
            LivingEntity t = getTarget();
            if (t != null && !this.leapHit && getBoundingBox().inflate(0.35).intersects(t.getBoundingBox())) {
                this.leapHit = true;
                doHurtTarget(level, t);
                playSound(SoundEvents.FOX_BITE, 1.0F, 0.9F);
            }
        }
    }

    // ---- pack power ----------------------------------------------------------------------------------------------

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level && this.ownerId != null) {
            for (SummonBase other : SummonManager.of(this.ownerId, SummonKind.DIVINE_DOGS)) {
                if (other != this && other instanceof DivineDog dog && dog.isAlive()) {
                    dog.inheritPower(level, this);
                }
            }
        }
    }

    private void inheritPower(ServerLevel level, DivineDog fallen) {
        if (isPowered()) {
            return;
        }
        this.entityData.set(DATA_POWERED, true);
        addBoost(Attributes.ATTACK_DAMAGE, 0.7, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        addBoost(Attributes.MOVEMENT_SPEED, 0.22, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        addBoost(Attributes.MAX_HEALTH, 18.0, AttributeModifier.Operation.ADD_VALUE);
        addBoost(Attributes.SCALE, 0.18, AttributeModifier.Operation.ADD_VALUE);
        setHealth(getMaxHealth());
        Vec3 c = position().add(0, 0.6, 0);
        FX.burst(level, ParticleTypes.SOUL_FIRE_FLAME, c, 40, 0.5, 0.08);
        FX.burst(level, FX.dust(fallen.fxColor(), 1.4F), c, 30, 0.5, 0.05);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_ROAR, SoundSource.NEUTRAL, 0.6F, 1.6F);
        ServerPlayer owner = getOwner();
        if (owner != null) {
            owner.sendSystemMessage(Component.translatable("message.jjkfruits.summons_dog_power").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
    }

    private void addBoost(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = getAttribute(attr);
        if (inst != null) {
            inst.addPermanentModifier(new AttributeModifier(JJKFruits.id("summons_dog_inherit"), amount, op));
        }
    }

    // ---- AI -----------------------------------------------------------------------------------------------------

    /** Circles the target on its own side of the pack, then leaps in and bites. */
    private class HuntGoal extends Goal {
        HuntGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = getTarget();
            return t != null && t.isAlive();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            getNavigation().stop();
            DivineDog.this.leapTicks = 0;
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target == null) {
                return;
            }
            getLookControl().setLookAt(target, 40.0F, 40.0F);
            double dist = distanceTo(target);
            boolean leaping = DivineDog.this.leapTicks > 0 && !onGround();
            if (leaping) {
                return;
            }
            int index = getVariant();
            // both dogs orbit in the same direction half a turn apart: always on opposite sides
            double angle = tickCount * 0.09 + index * Math.PI;
            double radius = dist > 10.0 ? 4.0 : 3.2;
            Vec3 anchor = target.position().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            boolean powered = isPowered();
            if (dist <= 2.1) {
                if (DivineDog.this.biteCooldown <= 0) {
                    DivineDog.this.biteCooldown = powered ? 10 : 15;
                    swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                    doHurtTarget(getServerLevel(DivineDog.this), target);
                    playSound(SoundEvents.FOX_BITE, 1.0F, 1.0F);
                }
                // keep moving around while biting
                getNavigation().moveTo(anchor.x, anchor.y, anchor.z, 1.7);
            } else if (dist <= 6.5 && dist >= 2.6 && DivineDog.this.leapCooldown <= 0 && onGround()
                && (tickCount + index * 11) % 3 == 0 && hasLineOfSight(target)) {
                leapAt(target);
            } else {
                getNavigation().moveTo(anchor.x, anchor.y, anchor.z, dist > 8.0 ? 1.9 : 1.6);
            }
        }

        private void leapAt(LivingEntity target) {
            Vec3 to = target.position().add(0, target.getBbHeight() * 0.4, 0).subtract(position());
            Vec3 flat = new Vec3(to.x, 0, to.z);
            double len = Math.max(flat.length(), 0.1);
            double speed = Math.min(1.0, 0.45 + len * 0.1);
            Vec3 h = flat.scale(speed / len);
            setDeltaMovement(h.x, 0.38 + Math.max(0, to.y) * 0.05, h.z);
            hurtMarked = true;
            DivineDog.this.leapTicks = 14;
            DivineDog.this.leapHit = false;
            DivineDog.this.leapCooldown = (isPowered() ? 22 : 34) + random.nextInt(14) + (getVariant() == 1 ? 8 : 0);
            getNavigation().stop();
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.8F, 1.5F);
        }
    }

    @Nullable
    public SummonBase partner() {
        if (this.ownerId == null) {
            return null;
        }
        for (SummonBase other : SummonManager.of(this.ownerId, SummonKind.DIVINE_DOGS)) {
            if (other != this) {
                return other;
            }
        }
        return null;
    }
}
