package com.jjkfruits.story;

import java.util.Locale;

import org.jspecify.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/** One of the story's people, or a civilian. Nothing in the game can hurt or move them; they only talk. */
public class StoryPerson extends PathfinderMob {
    /** Different civilians. */
    public static final int LOOKS = 4;

    private static final EntityDataAccessor<Byte> DATA_WHO = SynchedEntityData.defineId(StoryPerson.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_LOOK = SynchedEntityData.defineId(StoryPerson.class, EntityDataSerializers.BYTE);

    /** Where the keeper wants a named person to stand. */
    private @Nullable Vec3 post;

    // client animation: eased so that poses never snap
    private float calm;
    private float calmBefore;
    private float notice;
    private float noticeBefore;

    public StoryPerson(EntityType<? extends StoryPerson> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        if (!level.isClientSide()) {
            this.setLook(this.random.nextInt(LOOKS));
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        // over 30 health also keeps them out of reach of transfiguration
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 100.0)
            .add(Attributes.MOVEMENT_SPEED, 0.3)
            .add(Attributes.FOLLOW_RANGE, 40.0)
            .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(DATA_WHO, (byte) Person.CIVILIAN.ordinal());
        data.define(DATA_LOOK, (byte) 0);
    }

    public Person who() {
        return Person.values()[this.entityData.get(DATA_WHO)];
    }

    public void setWho(Person who) {
        this.entityData.set(DATA_WHO, (byte) who.ordinal());
    }

    /** Which civilian, 0 to {@link #LOOKS} - 1. */
    public int look() {
        return this.entityData.get(DATA_LOOK);
    }

    public void setLook(int look) {
        this.entityData.set(DATA_LOOK, (byte) Math.floorMod(look, LOOKS));
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("person.jjkfruits." + this.who().name().toLowerCase(Locale.ROOT));
    }

    // --- Staying put -------------------------------------------------------------------------------------------------

    void stayAt(Vec3 at) {
        this.post = at;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.calmBefore = this.calm;
            this.calm = Mth.approach(this.calm, this.walkAnimation.speed() > 0.05F ? 1.0F : 0.0F, 0.08F);
            this.noticeBefore = this.notice;
            this.notice = Mth.approach(this.notice, this.level().getNearestPlayer(this, 4.5) != null ? 1.0F : 0.0F, 0.07F);
        } else if (this.post != null) {
            // whatever dragged them off their spot
            double dx = this.getX() - this.post.x;
            double dz = this.getZ() - this.post.z;
            if (dx * dx + dz * dz > 0.04 || Math.abs(this.getY() - this.post.y) > 1.0) {
                this.snapTo(this.post);
                this.setDeltaMovement(Vec3.ZERO);
            }
        }
    }

    /** 0 cowering, 1 on their feet (civilians). */
    public float calm(float partial) {
        return Mth.lerp(partial, this.calmBefore, this.calm);
    }

    /** 1 while somebody stands right by them. */
    public float notice(float partial) {
        return Mth.lerp(partial, this.noticeBefore, this.notice);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 10.0F, 0.9F));
        this.goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    // --- Talking -----------------------------------------------------------------------------------------------------

    /** Replaces the whole vanilla interaction: no name tags, leads or spawn eggs on them. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand != InteractionHand.MAIN_HAND || !this.isAlive() || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            Missions.talkedTo(serverPlayer, this);
        }
        return InteractionResult.SUCCESS;
    }

    // --- Out of the game's reach -------------------------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean hurtClient(DamageSource source) {
        return false;
    }

    @Override
    public void setHealth(float health) {
        super.setHealth(this.getMaxHealth());
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean skipAttackInteraction(Entity source) {
        return true;
    }

    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(Entity other) {
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    protected void doPush(Entity other) {
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public void knockback(double power, double x, double z) {
    }

    @Override
    public void makeStuckInBlock(BlockState state, Vec3 speed) {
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
    public void thunderHit(ServerLevel level, LightningBolt bolt) {
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    /** Commands and techniques cannot send them anywhere; code that must move one uses snapTo. */
    @Override
    public void teleportTo(double x, double y, double z) {
    }

    @Override
    public @Nullable Entity teleport(TeleportTransition transition) {
        return null;
    }

    /** People in hiding stay in their mission while their part of the city is unloaded. */
    @Override
    public boolean shouldBeSaved() {
        return this.who() != Person.CIVILIAN && super.shouldBeSaved();
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }
}
