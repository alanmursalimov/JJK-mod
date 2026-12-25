package com.jjkfruits.boss;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.curse.CurseBase;
import com.jjkfruits.curse.CurseContent;
import com.jjkfruits.curse.CurseGrade;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A person or special grade of the tales: actor, friend (bound to a player) or enemy, whichever the scene needs. Who it
 * is decides {@link Role}; what they do is put together from the {@link Move}s, which are the same for everybody.
 */
public class Duelist extends TalkingBoss {
    private static final EntityDataAccessor<Byte> DATA_ROLE = SynchedEntityData.defineId(Duelist.class, EntityDataSerializers.BYTE);
    /** Entity event: it is speaking. */
    private static final byte TALK = 70;
    private static final int TALK_TICKS = 45;
    /** Friends help, but the players win the fight. */
    private static final float FRIEND_POWER = 0.45F;
    private static final float FRIEND_HURT = 0.35F;
    private static final int MAX_BROOD = 4;

    /** Something that comes down on a marked spot at {@code when}. */
    private record Strike(Vec3 at, int when) {
    }

    /** A slow shot of a volley. */
    private static final class Shot {
        final LivingEntity target;
        Vec3 at;
        Vec3 motion;
        int left = 60;

        Shot(LivingEntity target, Vec3 at, Vec3 motion) {
            this.target = target;
            this.at = at;
            this.motion = motion;
        }
    }

    private final List<Strike> strikes = new ArrayList<>();
    private final List<Shot> shots = new ArrayList<>();
    private final List<CurseBase> brood = new ArrayList<>();
    private final List<Vec3[]> cuts = new ArrayList<>();
    /** Whom the running attack has reached already. */
    private final IntSet struck = new IntOpenHashSet();
    /** Where the running attack goes; fixed before the blow, so that it can be dodged. */
    private Vec3 aim = Vec3.ZERO;
    private int talkUntil;

    public Duelist(EntityType<? extends Duelist> type, Level level) {
        super(type, level, BossEvent.BossBarColor.RED);
    }

    // --- Who it is ---------------------------------------------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(DATA_ROLE, (byte) Role.HUSK.ordinal());
    }

    /** On both sides. */
    public final Role role() {
        return Role.values()[this.entityData.get(DATA_ROLE)];
    }

    /** Before {@link #prepare} and before adding it to the level. */
    public void setRole(Role role) {
        this.entityData.set(DATA_ROLE, (byte) role.ordinal());
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(role.health);
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(role.speed * 0.9);
        this.setHealth(this.getMaxHealth());
    }

    /** One of several enemies at once. Before {@link #prepare}. */
    public void weaken(double part) {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(role().health * part);
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("role.jjkfruits." + role().key());
    }

    @Override
    protected String id() {
        return role().key();
    }

    @Override
    protected int voiceColor() {
        return role().color;
    }

    @Override
    protected SoundEvent voiceSound() {
        return (switch (role()) {
            case BENI, KOYOMI, NAGI, YUNO, MOTH_MOTHER, GLASS, RIME, SABLE -> ModSounds.VOICE_HIGH;
            default -> ModSounds.VOICE_LOW;
        }).get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }

    @Override
    protected boolean hasDomain() {
        return switch (role()) {
            case TALLOW, MOTH_MOTHER, GLASS, RAILMAN, RIME, PAPER_EATER, HOLLOW_KING -> true;
            default -> false;
        };
    }

    /** A line of the tale is spoken by it. */
    public void talk() {
        this.level().broadcastEntityEvent(this, TALK);
        this.playSound(this.voiceSound(), 0.8F, 0.92F + role().ordinal() % 7 * 0.03F);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == TALK) {
            this.talkUntil = this.tickCount + TALK_TICKS;
        } else {
            super.handleEntityEvent(id);
        }
    }

    /** Client: its mouth moves. */
    public boolean isTalking() {
        return this.tickCount < this.talkUntil;
    }

    @Override
    public float domainPulse(float partialTick) {
        Move m = Move.of(this.action());
        return m == null || !this.hasDomain() ? 0.0F : Mth.clamp(1.0F - Math.abs(this.actionTicks(partialTick) - m.hit) / 8.0F, 0.0F, 1.0F);
    }

    @Override
    protected float phaseAt() {
        return 0.5F;
    }

    @Override
    protected double reach() {
        return role().moves.contains(Move.COMBO) ? 2.4 : 4.0;
    }

    private boolean hasBlade() {
        return switch (role()) {
            case ROKU, SORA, GLASS, RIME, SABLE, HOLLOW_KING -> true;
            default -> false;
        };
    }

    // --- Being hit ---------------------------------------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isBound() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (source.getEntity() instanceof Player) {
                return false;
            }
            damage *= FRIEND_HURT;
            if (this.getHealth() - damage < this.getMaxHealth() * 0.15F) { // on one knee, but nobody of the story dies by accident
                this.setHealth(this.getMaxHealth() * 0.6F);
                this.stagger();
                return false;
            }
        }
        return super.hurtServer(level, source, damage);
    }

    /** A friend from the story fights no players, whatever they did to each other. */
    @Override
    public boolean canAttack(LivingEntity target) {
        return !(this.isBound() && target instanceof Player) && super.canAttack(target);
    }

    @Override
    protected void react(LivingEntity from) {
        this.getNavigation().stop();
        if (role().speed >= 0.31 || this.random.nextInt(3) == 0) {
            Vec3 side = from.position().subtract(this.position()).horizontal().normalize().yRot(this.random.nextBoolean() ? 1.9F : -1.9F);
            AABB landing = this.getBoundingBox().move(side.x * 2, 0.1, side.z * 2);
            if (this.level().noCollision(this, landing) && !this.level().noCollision(this, landing.move(0, -1.3, 0))) {
                this.setAction(DODGE);
                this.launch(new Vec3(side.x * 0.7, 0.2, side.z * 0.7));
                this.playSound(ModSounds.WHOOSH.get(), 0.8F, 1.3F);
                return;
            }
        }
        this.setAction(GUARD);
        this.playSound(SoundEvents.SHIELD_BLOCK.value(), 0.8F, 0.8F);
    }

    // --- Choosing ----------------------------------------------------------------------------------------------------

    @Override
    protected byte choose(ServerLevel level, LivingEntity target, double d) {
        List<Move> can = new ArrayList<>();
        boolean sees = this.hasLineOfSight(target);
        double dy = Math.abs(target.getY() - this.getY());
        for (Move m : role().moves) {
            if (!this.ready(m.action())) {
                continue;
            }
            if (switch (m) {
                case COMBO -> d < 3.4 && dy < 2.5;
                case HEAVY -> d < 4.6 && dy < 2.5;
                case DASH -> d > 4 && d < 14 && dy < 2 && sees;
                case BOLT -> d > 3 && d < 24 && sees;
                case VOLLEY -> d > 3.5 && d < 24;
                case BEAM -> d > 4 && d < 24 && sees;
                case SPIKES -> d > 2.5 && d < 15 && dy < 3;
                case RAIN -> d < 26;
                case NOVA -> d < 5.5 && dy < 4;
                case BLINK -> d > 4 && d < 24;
                case PULL -> d > 4 && d < 13 && sees;
                case SUMMON -> d < 26 && this.brood.stream().filter(LivingEntity::isAlive).count() < 2;
                case SLASHES -> d < 18 && dy < 3;
            }) {
                can.add(m);
            }
        }
        return can.isEmpty() ? IDLE : can.get(this.random.nextInt(can.size())).action();
    }

    private static int cooldownOf(Move m) {
        return switch (m) {
            case COMBO -> 0;
            case HEAVY -> 50;
            case BOLT -> 60;
            case DASH -> 90;
            case SPIKES, BLINK -> 110;
            case VOLLEY -> 120;
            case NOVA -> 140;
            case SLASHES -> 150;
            case PULL -> 160;
            case RAIN -> 180;
            case BEAM -> 200;
            case SUMMON -> 420;
        };
    }

    // --- Fighting ----------------------------------------------------------------------------------------------------

    @Override
    protected void perform(ServerLevel level, LivingEntity target, byte action, int t) {
        Move m = Move.of(action);
        if (m == null) {
            this.rest(10);
            return;
        }
        if (t == 1) {
            this.struck.clear();
            this.cooldown(action, cooldownOf(m));
        }
        switch (m) {
            case COMBO -> this.combo(level, target, t);
            case HEAVY -> this.heavy(level, target, t);
            case DASH -> this.dash(level, target, t);
            case BOLT -> this.bolt(level, target, t);
            case VOLLEY -> this.volley(level, target, t);
            case BEAM -> this.beam(level, target, t);
            case SPIKES -> this.spikes(level, target, t);
            case RAIN -> this.rain(level, target, t);
            case NOVA -> this.nova(level, target, t);
            case BLINK -> this.blink(level, target, t);
            case PULL -> this.pull(level, target, t);
            case SUMMON -> this.summon(level, target, t);
            case SLASHES -> this.slashes(level, target, t);
        }
        if (t >= m.end && this.action() == action) {
            switch (m) { // those that everybody can get away from leave it open
                case HEAVY, DASH, BEAM, SPIKES, NOVA -> this.endBig(16);
                default -> this.rest(m == Move.COMBO || m == Move.BLINK ? 12 : 18);
            }
        }
    }

    /** A hit of {@code part} of its power, with what it leaves behind. */
    private boolean blow(LivingEntity e, float part, double push, double lift) {
        if (!this.hit(e, role().power * part * (this.isBound() ? FRIEND_POWER : 1.0F), push, lift)) {
            return false;
        }
        switch (role().touch) {
            case BURN -> e.igniteForSeconds(3);
            case SLOW -> e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), this);
            case BLEED -> e.addEffect(new MobEffectInstance(MobEffects.WITHER, 50, 0), this);
            case NONE -> {
            }
        }
        return true;
    }

    private void sound(net.neoforged.neoforge.registries.DeferredHolder<SoundEvent, SoundEvent> s, float volume, float pitch) {
        this.playSound(s.get(), volume, pitch * (0.95F + this.random.nextFloat() * 0.1F));
    }

    private Vec3 chest() {
        return this.position().add(0, 1.3, 0);
    }

    /** Level direction from here to there. */
    private Vec3 flat(Vec3 to) {
        Vec3 d = to.subtract(this.position()).horizontal();
        return d.lengthSqr() < 1.0E-4 ? this.forward() : d.normalize();
    }

    private Vec3 onGround(Vec3 at) {
        return new Vec3(at.x, floor(this.level(), new Vec3(at.x, this.getY() + 0.2, at.z)), at.z);
    }

    private void combo(ServerLevel level, LivingEntity target, int t) {
        int n = t == 8 ? 0 : t == 16 ? 1 : t == 26 ? 2 : -1;
        if (n < 0) {
            this.turn(target.position(), 11.0F);
            return;
        }
        Vec3 f = this.forward();
        if (this.distanceTo(target) > 1.8) {
            this.launch(f.scale(0.42).add(0, this.getDeltaMovement().y, 0));
        }
        this.sound(this.hasBlade() ? ModSounds.SLASH : ModSounds.WHOOSH, 0.9F, n == 2 ? 0.8F : 1.0F);
        Vfx.arc(level, this.chest().add(f.scale(0.5)), this.getYRot(), 0, n == 0 ? 15 : n == 1 ? -25 : 80, 2.1F, role().color, 6);
        for (LivingEntity e : this.prey(this.position().add(f.scale(1.5)), 1.7, 2.2)) {
            if (this.hasLineOfSight(e) && this.blow(e, n == 2 ? 1.1F : 0.75F, n == 2 ? 0.9 : 0.2, n == 2 ? 0.2 : 0)) {
                this.sound(ModSounds.IMPACT, 0.9F, 1.0F);
            }
        }
    }

    private void heavy(ServerLevel level, LivingEntity target, int t) {
        if (t < 6) {
            this.turn(target.position(), 18.0F);
        } else if (t == 6) {
            this.aim = this.onGround(this.position().add(this.forward().scale(Math.min(2.6, this.distanceTo(target)))));
            Vfx.mark(level, this.aim, 2.8F, role().color, Move.HEAVY.hit - 6);
        } else if (t == Move.HEAVY.hit) {
            this.crash(level, this.aim, 2.8F, 1.5F);
        }
    }

    /** The ground bursts: hits everybody on it. */
    private void crash(ServerLevel level, Vec3 at, float radius, float part) {
        BlockState below = level.getBlockState(BlockPos.containing(at.subtract(0, 0.5, 0)));
        FX.burst(level, new BlockParticleOption(ParticleTypes.BLOCK, below.isAir() ? Blocks.STONE.defaultBlockState() : below), at, 40, radius * 0.4, 0.15);
        Vfx.wave(level, at, radius + 1.2F, role().color, 10);
        FX.shakeAround(level, at, 16, 0.4F, 7);
        this.sound(ModSounds.IMPACT_HEAVY, 1.4F, 0.9F);
        for (LivingEntity e : this.prey(at, radius, 2.5)) {
            this.blow(e, part, 0.9, 0.35);
        }
    }

    private void dash(ServerLevel level, LivingEntity target, int t) {
        int go = Move.DASH.hit;
        if (t < 4) {
            this.turn(target.position(), 30.0F);
        } else if (t == 4) {
            this.aim = this.flat(target.position());
            Vfx.lane(level, this.position(), this.position().add(this.aim.scale(13)), 1.8F, role().color, go - 4);
            this.sound(ModSounds.CHARGE, 0.7F, 1.6F);
        } else if (t >= go && t <= go + 12) {
            if (t == go) {
                this.sound(this.hasBlade() ? ModSounds.SLASH_BIG : ModSounds.WHOOSH, 1.3F, 0.9F);
            }
            this.turn(this.position().add(this.aim), 180.0F);
            this.launch(this.aim.scale(1.1).add(0, this.getDeltaMovement().y, 0));
            for (LivingEntity e : this.prey(this.position().add(this.aim.scale(0.6)), 1.4, 2.2)) {
                if (this.struck.add(e.getId())) {
                    this.blow(e, 1.4F, 1.1, 0.25);
                    Vfx.burst(level, e.getBoundingBox().getCenter(), 1.2F, role().color, 7);
                    this.sound(ModSounds.IMPACT, 1.2F, 0.9F);
                }
            }
            FX.point(level, ParticleTypes.CLOUD, this.position().add(0, 0.2, 0));
        } else if (t == go + 13) {
            this.launch(new Vec3(0, this.getDeltaMovement().y, 0));
        }
    }

    /** Everybody whose body touches the line. */
    private List<LivingEntity> along(Vec3 from, Vec3 to, double radius) {
        Vec3 line = to.subtract(from);
        double length = Math.max(line.lengthSqr(), 1.0E-6);
        return this.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(radius + 1), e -> {
            if (!this.isPrey(e)) {
                return false;
            }
            Vec3 c = e.getBoundingBox().getCenter();
            Vec3 near = from.add(line.scale(Mth.clamp(c.subtract(from).dot(line) / length, 0, 1)));
            return e.getBoundingBox().inflate(radius).contains(near) || c.distanceTo(near) < radius + e.getBbWidth() * 0.5;
        });
    }

    /** As far as the walls allow. */
    private Vec3 until(Vec3 from, Vec3 dir, double range) {
        HitResult hit = this.level().clip(new ClipContext(from, from.add(dir.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getLocation();
    }

    private void bolt(ServerLevel level, LivingEntity target, int t) {
        if (t < 7) {
            this.turn(target.position(), 25.0F);
        } else if (t == 7) {
            this.aim = target.getBoundingBox().getCenter().add(target.getKnownMovement().scale(3)).subtract(this.chest()).normalize();
            Vfx.lane(level, this.position(), this.onGround(this.position().add(this.aim.horizontal().scale(24))), 0.7F, role().color, Move.BOLT.hit - 7);
        } else if (t == Move.BOLT.hit) {
            Vec3 from = this.chest().add(this.aim.scale(0.6));
            Vec3 to = this.until(from, this.aim, 26);
            switch (role()) {
                case SQUALL -> {
                    Vfx.bolt(level, from, to, role().color, 8);
                    this.sound(ModSounds.THUNDER, 1.2F, 1.1F);
                }
                case NAGI -> {
                    Vfx.beam(level, from, to, 0.12F, role().color, 8);
                    this.sound(ModSounds.BURST, 1.2F, 0.7F);
                }
                case GLASS, RIME -> {
                    Vfx.beam(level, from, to, 0.3F, role().color, 8);
                    this.sound(role() == Role.GLASS ? ModSounds.BEAM : ModSounds.ICE, 1.1F, 1.3F);
                }
                default -> {
                    Vfx.cut(level, from, to, role().color, 8);
                    this.sound(ModSounds.BURST, 1.0F, 1.3F);
                }
            }
            this.along(from, to, 0.45).forEach(e -> this.blow(e, 1.2F, 0.6, 0.1));
        }
    }

    private void volley(ServerLevel level, LivingEntity target, int t) {
        this.turn(target.position(), 10.0F);
        int shot = t - Move.VOLLEY.hit;
        if (t == 2) {
            this.sound(ModSounds.CHARGE, 0.8F, 1.3F);
        }
        if (shot >= 0 && shot % 3 == 0 && shot / 3 < (this.isPhase2() ? 8 : 5)) {
            List<LivingEntity> all = this.prey(this.position(), 26, 12);
            LivingEntity at = shot % 6 == 0 || all.isEmpty() ? target : all.get(this.random.nextInt(all.size()));
            Vec3 side = this.forward().yRot(Mth.HALF_PI).scale((shot / 3 % 2 == 0 ? 1 : -1) * (0.8 + this.random.nextDouble()));
            Vec3 from = this.chest().add(side).add(0, 0.6 + this.random.nextDouble() * 0.6, 0);
            this.shots.add(new Shot(at, from, at.getBoundingBox().getCenter().subtract(from).normalize().scale(0.5)));
            this.sound(role().touch == Role.Touch.BURN ? ModSounds.FIRE : role().touch == Role.Touch.BLEED ? ModSounds.BLOOD : ModSounds.WHOOSH, 0.7F, 1.2F);
        }
    }

    private void beam(ServerLevel level, LivingEntity target, int t) {
        int go = Move.BEAM.hit;
        if (t == 2) {
            this.sound(ModSounds.CHARGE, 1.3F, 0.9F);
        }
        if (t < go - 14) {
            this.turn(target.position(), 14.0F);
            if (t % 6 == 0) {
                FX.implode(level, FX.dust(role().color, 1.2F), this.chest().add(this.forward().scale(0.8)), 2.5, 14);
            }
            return;
        }
        if (t == go - 14) {
            this.aim = target.getBoundingBox().getCenter().subtract(this.chest()).normalize();
            Vfx.lane(level, this.position(), this.onGround(this.position().add(this.aim.horizontal().scale(24))), 2.2F, role().color, 14);
        }
        if (t < go || t > go + 20) {
            return;
        }
        // It follows slowly: running across it works, standing still does not.
        Vec3 want = target.getBoundingBox().getCenter().subtract(this.chest()).normalize();
        this.aim = this.aim.add(want.subtract(this.aim).scale(0.035)).normalize();
        this.turn(this.position().add(this.aim), 90.0F);
        Vec3 from = this.chest().add(this.aim.scale(0.9));
        Vec3 to = this.until(from, this.aim, 28);
        if (t == go) {
            this.sound(role().touch == Role.Touch.BURN ? ModSounds.FIRE : ModSounds.BEAM, 1.8F, 0.9F);
            FX.shakeAround(level, this.position(), 24, 0.35F, 20);
        }
        if ((t - go) % 2 == 0) {
            Vfx.beam(level, from, to, 0.75F, role().color, 3);
        }
        if ((t - go) % 5 == 0) {
            this.along(from, to, 0.85).forEach(e -> this.blow(e, 0.8F, 0.3, 0));
            this.wreck(level, to, 1.6, 14);
        }
    }

    private void spikes(ServerLevel level, LivingEntity target, int t) {
        if (t < 6) {
            this.turn(target.position(), 25.0F);
        } else if (t == 6) {
            this.aim = this.flat(target.position());
            Vfx.lane(level, this.position(), this.position().add(this.aim.scale(16)), 2.2F, role().color, Move.SPIKES.hit - 6);
        }
        int i = t - Move.SPIKES.hit;
        if (i < 0 || i > 15) {
            return;
        }
        Vec3 at = this.onGround(this.position().add(this.aim.scale(1.6 + i)));
        BlockState stuff = (switch (role()) {
            case RIME -> Blocks.PACKED_ICE;
            case SILT -> Blocks.MUD;
            case TALLOW -> Blocks.MAGMA_BLOCK;
            case MARROW -> Blocks.BONE_BLOCK;
            default -> Blocks.BLACKSTONE;
        }).defaultBlockState();
        FX.burst(level, new BlockParticleOption(ParticleTypes.BLOCK, stuff), at.add(0, 0.6, 0), 14, 0.35, 0.1);
        Vfx.cut(level, at, at.add((this.random.nextDouble() - 0.5) * 1.2, 2.4 + this.random.nextDouble(), (this.random.nextDouble() - 0.5) * 1.2), role().color, 9);
        if (i % 3 == 0) {
            this.sound(role() == Role.RIME ? ModSounds.ICE : ModSounds.IMPACT, 1.0F, 0.7F + i * 0.03F);
        }
        for (LivingEntity e : this.prey(at, 1.2, 2.2)) {
            if (this.struck.add(e.getId())) {
                this.blow(e, 1.2F, 0.3, 0.6);
            }
        }
    }

    private void rain(ServerLevel level, LivingEntity target, int t) {
        this.turn(target.position(), 6.0F);
        if ((t - Move.RAIN.hit) % 18 != 0 || t < Move.RAIN.hit || t > Move.RAIN.hit + 36) {
            return;
        }
        this.sound(ModSounds.CHARGE, 0.8F, 1.5F);
        List<LivingEntity> all = this.prey(this.position(), 28, 14);
        for (int i = 0; i < Math.min(4, all.size()) + 2; i++) {
            Vec3 at = i < all.size() && i < 4 ? all.get(i).position()
                : target.position().add((this.random.nextDouble() - 0.5) * 9, 0, (this.random.nextDouble() - 0.5) * 9);
            at = new Vec3(at.x, floor(level, at), at.z);
            this.strikes.add(new Strike(at, this.tickCount + 24));
            Vfx.mark(level, at, 2.3F, role().color, 24);
        }
    }

    private void nova(ServerLevel level, LivingEntity target, int t) {
        if (t == 2) {
            Vfx.mark(level, this.onGround(this.position()), 6.0F, role().color, Move.NOVA.hit - 2);
            this.sound(ModSounds.CHARGE, 1.1F, 1.1F);
        } else if (t == Move.NOVA.hit) {
            Vfx.burst(level, this.chest(), 6.0F, role().color, 12);
            Vfx.wave(level, this.onGround(this.position()), 8.0F, role().color, 12);
            FX.shakeAround(level, this.position(), 20, 0.5F, 10);
            this.sound(ModSounds.BURST, 1.6F, 0.8F);
            for (LivingEntity e : this.prey(this.position(), 6.0, 4.0)) {
                this.blow(e, 1.4F, 1.6, 0.45);
            }
        }
    }

    private void blink(ServerLevel level, LivingEntity target, int t) {
        int go = Move.BLINK.hit - 6;
        if (t < go) {
            this.turn(target.position(), 20.0F);
        } else if (t == go) {
            Vec3 behind = target.position().subtract(Vec3.directionFromRotation(0, target.getYHeadRot()).scale(1.7));
            Vec3 at = new Vec3(behind.x, floor(level, behind), behind.z);
            AABB there = this.getDimensions(this.getPose()).makeBoundingBox(at.add(0, 0.05, 0));
            if (level.noCollision(this, there) && DomainManager.canTeleport(this, at)) {
                Vfx.burst(level, this.chest(), 1.4F, role().color, 7);
                this.teleportTo(at.x, at.y, at.z);
                Vfx.burst(level, this.chest(), 1.4F, role().color, 7);
            }
            this.sound(ModSounds.TELEPORT, 1.2F, 1.0F);
            this.turn(target.position(), 360.0F);
        } else if (t == Move.BLINK.hit) {
            Vec3 f = this.forward();
            this.sound(this.hasBlade() ? ModSounds.SLASH_BIG : ModSounds.WHOOSH, 1.0F, 1.0F);
            Vfx.arc(level, this.chest().add(f.scale(0.4)), this.getYRot(), 0, 40, 2.3F, role().color, 7);
            for (LivingEntity e : this.prey(this.position().add(f.scale(1.3)), 1.7, 2.2)) {
                this.blow(e, 1.2F, 0.8, 0.15);
            }
        }
    }

    private void pull(ServerLevel level, LivingEntity target, int t) {
        int i = t - Move.PULL.hit;
        this.turn(target.position(), 8.0F);
        if (i == 0) {
            this.sound(ModSounds.BLUE, 1.4F, 0.9F);
            Vfx.orb(level, this.chest().add(this.forward().scale(1.2)), Vec3.ZERO, 0.7F, role().color, 14);
        }
        if (i >= 0 && i < 12) {
            for (LivingEntity e : this.prey(this.position(), 13, 6)) {
                Vec3 to = this.position().subtract(e.position());
                if (to.length() > 2 && this.hasLineOfSight(e)) {
                    e.setDeltaMovement(e.getDeltaMovement().scale(0.6).add(to.normalize().scale(0.24)).add(0, 0.02, 0));
                    e.hurtMarked = true;
                }
            }
        } else if (i == 15) {
            this.crash(level, this.onGround(this.position().add(this.forward())), 3.0F, 1.2F);
        }
    }

    private void summon(ServerLevel level, LivingEntity target, int t) {
        if (t == 4) {
            this.sound(ModSounds.SHADOW, 1.3F, 0.8F);
        }
        if (t != Move.SUMMON.hit) {
            return;
        }
        this.brood.removeIf(c -> !c.isAlive());
        ServerPlayer master = this.master();
        for (int i = 0; i < (this.isPhase2() ? 3 : 2) && this.brood.size() < MAX_BROOD; i++) {
            CurseBase curse = CurseContent.random(i == 0 && this.isPhase2() ? CurseGrade.THREE : CurseGrade.FOUR, this.random).create(level, EntitySpawnReason.MOB_SUMMONED);
            Vec3 at = this.position().add(this.forward().yRot((i - 1) * 1.2F).scale(2.2));
            curse.snapTo(at.x, floor(level, at), at.z, this.getYRot(), 0);
            if (!level.noCollision(curse)) {
                curse.snapTo(this.position());
            }
            curse.setStaged();
            if (master != null) {
                curse.bindTo(master);
            } else {
                curse.setTarget(target);
            }
            if (level.addFreshEntity(curse)) {
                this.brood.add(curse);
                Vfx.burst(level, curse.position().add(0, 0.8, 0), 1.3F, role().color, 9);
            }
        }
    }

    /** Lines on the ground show where it will cut; between them is room. */
    private void slashes(ServerLevel level, LivingEntity target, int t) {
        this.turn(target.position(), 5.0F);
        if (t == 4 || t == 28) {
            this.cuts.clear();
            for (int i = 0; i < (this.isPhase2() ? 5 : 3); i++) {
                Vec3 mid = target.position().add(i == 0 ? 0 : (this.random.nextDouble() - 0.5) * 7, 0, i == 0 ? 0 : (this.random.nextDouble() - 0.5) * 7);
                Vec3 dir = new Vec3(0, 0, 8).yRot(this.random.nextFloat() * Mth.TWO_PI);
                Vec3[] cut = {this.onGround(mid.subtract(dir)), this.onGround(mid.add(dir))};
                this.cuts.add(cut);
                Vfx.lane(level, cut[0], cut[1], 1.1F, role().color, 18);
            }
            this.sound(ModSounds.CHARGE, 0.7F, 1.8F);
        } else if (t == 22 || t == 46) {
            this.struck.clear();
            this.sound(ModSounds.SLASH_BIG, 1.6F, 1.0F);
            for (Vec3[] cut : this.cuts) {
                Vfx.cut(level, cut[0].add(0, 0.4 + this.random.nextDouble(), 0), cut[1].add(0, 0.4 + this.random.nextDouble(), 0), role().color, 9);
                for (LivingEntity e : this.along(cut[0].add(0, 0.9, 0), cut[1].add(0, 0.9, 0), 0.6)) {
                    if (this.struck.add(e.getId())) {
                        this.blow(e, 1.2F, 0.3, 0.1);
                    }
                }
            }
        }
    }

    // --- What flies and falls on its own -----------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level && this.isAlive()) {
            this.strikes.removeIf(s -> {
                if (this.tickCount < s.when) {
                    return false;
                }
                this.fall(level, s.at);
                return true;
            });
            for (Iterator<Shot> it = this.shots.iterator(); it.hasNext();) {
                if (this.fly(level, it.next())) {
                    it.remove();
                }
            }
        }
    }

    private void fall(ServerLevel level, Vec3 at) {
        Vec3 sky = at.add(0, 14, 0);
        switch (role()) {
            case SQUALL -> {
                Vfx.bolt(level, sky, at, role().color, 8);
                this.playAt(level, at, ModSounds.THUNDER.get());
            }
            case TALLOW -> {
                Vfx.beam(level, sky, at, 0.8F, role().color, 7);
                FX.burst(level, ParticleTypes.LAVA, at, 10, 0.6, 0);
                this.playAt(level, at, ModSounds.FIRE.get());
            }
            case RIME -> {
                Vfx.beam(level, sky, at, 0.5F, role().color, 7);
                this.playAt(level, at, ModSounds.ICE.get());
            }
            default -> {
                Vfx.beam(level, sky, at, 0.5F, role().color, 7);
                this.playAt(level, at, ModSounds.IMPACT_HEAVY.get());
            }
        }
        Vfx.wave(level, at, 2.8F, role().color, 8);
        this.prey(at, 2.3, 3).forEach(e -> this.blow(e, 1.3F, 0.5, 0.3));
    }

    private void playAt(ServerLevel level, Vec3 at, SoundEvent sound) {
        level.playSound(null, at.x, at.y, at.z, sound, this.getSoundSource(), 1.1F, 0.9F + this.random.nextFloat() * 0.2F);
    }

    /** True when it is over. */
    private boolean fly(ServerLevel level, Shot s) {
        if (s.target.isAlive() && s.target.level() == level) {
            Vec3 want = s.target.getBoundingBox().getCenter().subtract(s.at).normalize().scale(0.55);
            s.motion = s.motion.add(want.subtract(s.motion).scale(0.07));
        }
        Vec3 to = s.at.add(s.motion);
        boolean wall = this.until(s.at, s.motion.normalize(), s.motion.length()).distanceToSqr(to) > 1.0E-3;
        List<LivingEntity> hit = this.along(s.at, to, 0.35);
        if (s.left % 4 == 0) {
            Vfx.orb(level, s.at, s.motion, 0.32F, role().color, 5);
        }
        s.at = to;
        if (!hit.isEmpty() || wall || --s.left <= 0) {
            hit.forEach(e -> this.blow(e, 0.7F, 0.3, 0.05));
            Vfx.burst(level, s.at, 0.9F, role().color, 6);
            this.playAt(level, s.at, ModSounds.IMPACT.get());
            return true;
        }
        return false;
    }

    // --- Second phase and end ----------------------------------------------------------------------------------------

    @Override
    protected int phaseTicks() {
        return 46;
    }

    @Override
    protected void phaseTick(ServerLevel level, int t) {
        if (t == 2) {
            this.sound(this.hasDomain() ? ModSounds.SIGN : ModSounds.CHARGE, 1.6F, 0.8F);
        }
        if (t < 24 && t % 4 == 0) {
            FX.implode(level, FX.dust(role().color, 1.4F), this.chest(), 4.0, 24);
        }
        if (t == 24) { // the moment its sky opens (TalkingBoss.DOMAIN_AT)
            this.sound(this.hasDomain() ? ModSounds.DOMAIN_OPEN : ModSounds.BURST, 2.0F, 0.9F);
            Vfx.burst(level, this.chest(), 7.0F, role().color, 14);
            Vfx.wave(level, this.onGround(this.position()), 14.0F, role().color, 20);
            FX.shakeAround(level, this.position(), 32, 0.7F, 16);
            for (LivingEntity e : this.prey(this.position(), 7, 4)) {
                e.knockback(1.6, this.getX() - e.getX(), this.getZ() - e.getZ());
                e.hurtMarked = true;
            }
        }
    }

    @Override
    protected void dying(ServerLevel level, int t) {
        if (t == 1) {
            this.scatter();
        }
        if (t % 3 == 0) {
            ParticleOptions p = t < DEATH_TICKS / 2 ? FX.dust(role().color, 1.2F) : ParticleTypes.WHITE_ASH;
            level.sendParticles(p, this.getX(), this.getY(0.5), this.getZ(), 4, 0.3, 0.6, 0.3, 0.02);
        }
        if (t == DEATH_TICKS - 4) {
            Vfx.burst(level, this.chest(), 2.5F, role().color, 12);
        }
    }

    private void scatter() {
        this.shots.clear();
        this.strikes.clear();
        this.brood.forEach(c -> {
            if (c.isAlive()) {
                c.discard();
            }
        });
        this.brood.clear();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide()) {
            this.scatter();
        }
        super.remove(reason);
    }

    /** Next to the one it speaks to or fights: used by the tales to find a speaker. */
    public static @Nullable Duelist among(Iterable<? extends LivingEntity> people, Role role) {
        for (LivingEntity e : people) {
            if (e instanceof Duelist d && d.role() == role && d.isAlive()) {
                return d;
            }
        }
        return null;
    }
}
