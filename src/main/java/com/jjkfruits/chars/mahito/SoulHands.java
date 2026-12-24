package com.jjkfruits.chars.mahito;

import org.joml.Vector3f;
import org.joml.Vector3fc;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The ring of giant hands around one victim, only a picture: {@link FleshHands} moves it, tells it the time and removes
 * it, and the client works out the pose of every finger from that time alone. Never saved.
 */
public class SoulHands extends Entity {
    /** Turn of the ring (radians), size of the hands, radius of the ring. Never changes. */
    private static final EntityDataAccessor<Vector3fc> DATA_SHAPE = SynchedEntityData.defineId(SoulHands.class, EntityDataSerializers.VECTOR3);
    /** The time of {@link FleshHands}, so that someone who comes later sees the same pose. */
    private static final EntityDataAccessor<Integer> DATA_TIME = SynchedEntityData.defineId(SoulHands.class, EntityDataSerializers.INT);

    private final InterpolationHandler interpolation = new InterpolationHandler(this, 3);
    /** Client only: the time shown, and the one a tick ago. -1 = not known yet. */
    private int time = -1;
    private int lastTime;

    public SoulHands(EntityType<? extends SoulHands> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    SoulHands(ServerLevel level, float turn, float size, float ring) {
        this(MahitoContent.SOUL_HANDS.get(), level);
        this.entityData.set(DATA_SHAPE, new Vector3f(turn, size, ring));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SHAPE, new Vector3f(0.0F, 1.0F, 3.0F));
        builder.define(DATA_TIME, 0);
    }

    public Vector3fc shape() {
        return this.entityData.get(DATA_SHAPE);
    }

    /** Direction from the victim to hand {@code k}, as an angle (0 = +z). The ring is a little uneven. */
    public static float angle(float turn, int k) {
        return turn + k * Mth.TWO_PI / FleshHands.HANDS + 0.125F * Mth.sin(turn * 40.0F + k * 2.4F);
    }

    Vec3 radial(int k) {
        float a = angle(this.shape().x(), k);
        return new Vec3(Mth.sin(a), 0, Mth.cos(a));
    }

    void setTime(int t) {
        this.entityData.set(DATA_TIME, t);
    }

    public float time(float partialTick) {
        return this.time < 0 ? this.entityData.get(DATA_TIME) : Mth.lerp(partialTick, (float) this.lastTime, (float) this.time);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide()) {
            return;
        }
        this.interpolation.interpolate();
        // runs by itself, and a little faster or slower when the server is ahead or behind
        int behind = this.entityData.get(DATA_TIME) - this.time;
        if (this.time < 0 || Math.abs(behind) > 10) {
            this.time = this.entityData.get(DATA_TIME);
            this.lastTime = this.time;
        } else {
            this.lastTime = this.time;
            this.time += behind > 3 ? 2 : behind < -2 ? 0 : 1;
        }
    }

    @Override
    public InterpolationHandler getInterpolation() {
        return this.interpolation;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96 * 96; // the entity is tiny, its hands are not
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
