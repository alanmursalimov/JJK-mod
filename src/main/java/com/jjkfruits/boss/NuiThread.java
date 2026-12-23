package com.jjkfruits.boss;

import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.util.FX;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One of Nui's threads. A seam lies on the floor as a row of stitches until it snaps tight and cuts whoever stands on
 * it. A pin is a needle in somebody's shadow: it holds them for a moment, unless someone knocks it out of the floor.
 */
public class NuiThread extends Entity {
    public static final byte SEAM = 0;
    public static final byte TIGHT = 1;
    public static final byte PIN = 2;
    /** How long a snapped thread can be seen. */
    public static final int TIGHT_TICKS = 9;

    private static final int HOLD = 50;
    private static final Identifier SEWN = JJKFruits.id("nui_sewn");

    /** From this end to the other. */
    private static final EntityDataAccessor<Vector3fc> DATA_END = SynchedEntityData.defineId(NuiThread.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(NuiThread.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_WARN = SynchedEntityData.defineId(NuiThread.class, EntityDataSerializers.INT);

    private @Nullable Nui owner;
    private @Nullable LivingEntity sewn;
    private float damage;
    private int kindSince;

    public NuiThread(EntityType<? extends NuiThread> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static void seam(ServerLevel level, Nui owner, Vec3 from, Vec3 to, int warn, float damage) {
        NuiThread thread = new NuiThread(BossContent.NUI_THREAD.get(), level);
        thread.owner = owner;
        thread.damage = damage;
        thread.setPos(from);
        thread.entityData.set(DATA_END, to.subtract(from).toVector3f());
        thread.entityData.set(DATA_WARN, warn);
        level.addFreshEntity(thread);
    }

    /** The needle that holds a shadow; with nobody caught it only sticks in the floor for a moment. */
    static void pin(ServerLevel level, Nui owner, Vec3 at, @Nullable LivingEntity caught) {
        NuiThread thread = new NuiThread(BossContent.NUI_THREAD.get(), level);
        thread.owner = owner;
        thread.sewn = caught;
        thread.entityData.set(DATA_KIND, PIN);
        // Next to the feet, on her side, where it can be hit.
        Vec3 side = owner.position().subtract(at).horizontal().normalize().scale(caught == null ? 0 : 1.1);
        thread.setPos(at.add(side));
        thread.entityData.set(DATA_END, caught == null ? new Vector3f() : side.reverse().toVector3f());
        thread.hold(Attributes.MOVEMENT_SPEED, true);
        thread.hold(Attributes.JUMP_STRENGTH, true);
        level.addFreshEntity(thread);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        entityData.define(DATA_END, new Vector3f());
        entityData.define(DATA_KIND, SEAM);
        entityData.define(DATA_WARN, 1);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_KIND.equals(accessor)) {
            this.kindSince = this.tickCount;
        }
    }

    public byte kind() {
        return this.entityData.get(DATA_KIND);
    }

    public Vector3fc end() {
        return this.entityData.get(DATA_END);
    }

    /** 0 to 1: how close the seam is to snapping. */
    public float tension(float partialTick) {
        return Mth.clamp((this.tickCount + partialTick) / this.entityData.get(DATA_WARN), 0.0F, 1.0F);
    }

    public float kindTicks(float partialTick) {
        return this.tickCount - this.kindSince + partialTick;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.owner == null || !this.owner.isAlive()) {
            this.discard();
            return;
        }
        switch (this.kind()) {
            case SEAM -> {
                if (this.tickCount >= this.entityData.get(DATA_WARN)) {
                    this.entityData.set(DATA_KIND, TIGHT);
                    this.cut(level);
                }
            }
            case TIGHT -> {
                if (this.kindTicks(0) >= TIGHT_TICKS) {
                    this.discard();
                }
            }
            default -> {
                boolean holds = this.sewn != null && this.sewn.isAlive() && this.sewn.level() == level
                    && this.sewn.position().subtract(this.position()).horizontalDistance() < 3.0;
                if (this.tickCount > (holds ? HOLD : 14)) {
                    this.discard();
                }
            }
        }
    }

    private void cut(ServerLevel level) {
        Vec3 a = this.position();
        Vec3 d = new Vec3(this.end());
        this.playSound(SoundEvents.TRIPWIRE_CLICK_ON, 1.0F, 1.7F + this.random.nextFloat() * 0.3F);
        this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F, 1.9F);
        double len = Math.max(1.0E-4, d.lengthSqr());
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(a, a.add(d)).inflate(1.0, 1.5, 1.0), this.owner::isPrey)) {
            double f = Mth.clamp(e.position().subtract(a).dot(d) / len, 0.0, 1.0);
            Vec3 off = e.position().subtract(a.add(d.scale(f)));
            // It tightens at the height of the shins: whoever is in the air is missed.
            if (off.horizontalDistance() < 0.3 + e.getBbWidth() * 0.5 && off.y > -1.8 && off.y < 0.7) {
                this.owner.hit(e, this.damage, 0.0, 0.15);
            }
        }
    }

    // --- Pin ---------------------------------------------------------------------------------------------------------

    private void hold(net.minecraft.core.Holder<Attribute> attribute, boolean on) {
        AttributeInstance a = this.sewn == null ? null : this.sewn.getAttribute(attribute);
        if (a == null) {
            return;
        }
        if (on) {
            a.addOrUpdateTransientModifier(new AttributeModifier(SEWN, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        } else {
            a.removeModifier(SEWN);
        }
    }

    @Override
    public boolean isPickable() {
        return this.kind() == PIN;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.kind() != PIN || !(source.getEntity() instanceof LivingEntity e) || this.owner == null || !this.owner.isPrey(e) || this.isRemoved()) {
            return false;
        }
        FX.explode(level, FX.dust(0xC22A3A, 0.7F), this.position().add(0, 0.6, 0), 14, 0.2);
        this.playSound(SoundEvents.SHEEP_SHEAR, 1.4F, 1.3F);
        if (this.sewn != null) {
            this.owner.threadCut();
        }
        this.discard();
        return true;
    }

    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        if (!this.level().isClientSide()) {
            this.hold(Attributes.MOVEMENT_SPEED, false);
            this.hold(Attributes.JUMP_STRENGTH, false);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 64 * 64; // tiny by itself, but its thread is long
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
