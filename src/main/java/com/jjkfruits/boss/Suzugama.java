package com.jjkfruits.boss;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.util.FX;

import it.unimi.dsi.fastutil.bytes.ByteArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Suzugama, the fear of fire in the night: a temple furnace cast as a great bell, with a clapper for a tongue. Slow,
 * proud and loud. His shell cracks as he is hurt; below 40% he overheats, burns the ground he walks on and can no
 * longer close the hatch over his fire.
 */
public class Suzugama extends TalkingBoss {
    public static final byte HAMMER = 5;
    public static final byte COMBO = 6;
    public static final byte TOLL = 7;
    public static final byte EMBERS = 8;
    public static final byte RUSH = 9;
    public static final byte BLAST = 10;

    /** Timing in ticks, shared with the model. */
    public static final int HAMMER_HIT = 18;
    public static final int SWEEP_HIT = 34;
    public static final int TOLL_HIT = 26;
    public static final int TOLL_AGAIN = 42;
    public static final int RUSH_START = 22;
    public static final int RUSH_LOCK = 15;
    public static final int RUSH_END = 48;
    public static final int BLAST_LOCK = 36;
    public static final int BLAST_START = 45;
    public static final int BLAST_END = 59;
    public static final int BLAST_TOTAL = 76;
    public static final int PHASE_TICKS = 46;
    public static final float RING_SPEED = 0.55F;
    public static final float RING_MAX = 15.0F;
    public static final float BLAST_REACH = 13.0F;
    /** Cosine of half the angle of the blast. */
    public static final float BLAST_COS = 0.88F;

    private static final int EMBER = 0xFF7A1E;
    private static final int MAX_PATCHES = 40;

    /** Burning ground: smokes for half a second first. */
    private record Patch(Vec3 at, int from, int until) {
    }

    private final List<Patch> patches = new ArrayList<>();
    private final IntSet struck = new IntOpenHashSet();
    private int blockedTicks;
    private int stuck;

    public Suzugama(EntityType<? extends Suzugama> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW);
    }

    @Override
    protected String id() {
        return "suzugama";
    }

    @Override
    protected int voiceColor() {
        return 0xF08A3C;
    }

    @Override
    protected SoundEvent voiceSound() {
        return SoundEvents.RAVAGER_AMBIENT;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F + this.random.nextFloat() * 0.1F;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BELL_RESONATE;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.NETHERITE_BLOCK_STEP, 1.2F, 0.5F);
        this.playSound(SoundEvents.CHAIN_STEP, 0.5F, 0.5F);
    }

    @Override
    public void setRemainingFireTicks(int ticks) {
        // He is a furnace.
    }

    @Override
    protected float phaseAt() {
        return 0.4F;
    }

    @Override
    protected double reach() {
        return 3.4;
    }

    /** The hatch over his fire stands open. */
    public boolean isOpen() {
        byte a = this.action();
        return this.isPhase2() || a == STAGGER || a == EMBERS || a == BLAST && this.actionTicks(0) > 10;
    }

    @Override
    protected float soften(DamageSource source, float damage, @Nullable LivingEntity from) {
        if (source.is(CursedPowers.FLAME) || source.is(DamageTypeTags.IS_FIRE)) {
            damage *= 0.35F;
        }
        return from != null && this.isOpen() && this.isInFront(from, 0.5) ? damage * 1.35F : damage;
    }

    // --- Choosing ----------------------------------------------------------------------------------------------------

    @Override
    protected byte choose(ServerLevel level, LivingEntity target, double d) {
        ByteArrayList can = new ByteArrayList();
        boolean sees = this.hasLineOfSight(target);
        double dy = Math.abs(target.getY() - this.getY());
        if (d < 4.6 && dy < 3) {
            can.add(this.isPhase2() || this.random.nextBoolean() ? COMBO : HAMMER);
            can.add(HAMMER);
        }
        if (d < 11 && dy < 2.5 && this.ready(TOLL)) {
            can.add(TOLL);
        }
        if (d > 3 && d < 10 && dy < 3 && sees && this.ready(BLAST)) {
            can.add(BLAST);
            can.add(BLAST);
        }
        if ((d > 6 || dy >= 3) && d < 26 && this.ready(EMBERS)) {
            can.add(EMBERS);
        }
        // Walls do not stop the rush, so he need not see his target.
        if (d > 6 && d < 20 && this.ready(RUSH) && dy < 3) {
            can.add(RUSH);
            can.add(RUSH);
        }
        return can.isEmpty() ? IDLE : can.getByte(this.random.nextInt(can.size()));
    }

    @Override
    protected void react(LivingEntity from) {
        this.getNavigation().stop();
        this.setAction(GUARD);
        this.playSound(SoundEvents.IRON_DOOR_CLOSE, 1.0F, 0.5F);
        if (this.random.nextInt(4) == 0) {
            this.say("guard", 2, false);
        }
    }

    // --- Attacks -----------------------------------------------------------------------------------------------------

    @Override
    protected void perform(ServerLevel level, LivingEntity target, byte action, int t) {
        switch (action) {
            case HAMMER -> this.hammer(level, target, t, false);
            case COMBO -> this.hammer(level, target, t, true);
            case TOLL -> this.toll(level, target, t);
            case EMBERS -> this.embers(level, target, t);
            case RUSH -> this.rush(level, target, t);
            case BLAST -> this.blast(level, target, t);
            default -> this.rest(10);
        }
    }

    /** The right fist from above; as a combo the left arm sweeps after it. */
    private void hammer(ServerLevel level, LivingEntity target, int t, boolean combo) {
        if (t == 1) {
            this.playSound(SoundEvents.CHAIN_FALL, 1.4F, 0.5F);
        }
        if (t < HAMMER_HIT) {
            this.turn(target.position(), t < HAMMER_HIT - 5 ? 14.0F : 2.0F);
        } else if (t == HAMMER_HIT) {
            Vec3 at = this.position().add(this.forward().scale(2.7));
            this.smash(level, at, 2.4F);
            for (LivingEntity e : this.prey(at, 2.4, 2.5)) {
                if (this.hasLineOfSight(e)) {
                    this.hit(e, 10.0F, 0.9, 0.15);
                }
            }
            this.scorch(level, at);
        } else if (combo && t < SWEEP_HIT) {
            this.turn(target.position(), t < SWEEP_HIT - 4 ? 9.0F : 1.0F);
            if (t == HAMMER_HIT + 6) {
                this.playSound(SoundEvents.CHAIN_HIT, 1.4F, 0.4F);
            }
        } else if (combo && t == SWEEP_HIT) {
            this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.4F);
            for (LivingEntity e : this.prey(this.position(), 4.4, 2.5)) {
                if (this.isInFront(e, -0.15) && this.hasLineOfSight(e)) {
                    this.hit(e, 8.0F, 1.3, 0.2);
                }
            }
            for (int i = -5; i <= 5; i++) {
                FX.point(level, ParticleTypes.SWEEP_ATTACK, this.position().add(this.forward().yRot(i * 0.3F).scale(3.6)).add(0, 1.2, 0));
            }
        }
        if (t >= (combo ? SWEEP_HIT + 18 : HAMMER_HIT + 14)) {
            this.rest(16);
        }
    }

    private void smash(ServerLevel level, Vec3 at, float size) {
        Vec3 ground = new Vec3(at.x, floor(level, at), at.z);
        BlockState below = level.getBlockState(BlockPos.containing(ground.subtract(0, 0.5, 0)));
        FX.burst(level, new BlockParticleOption(ParticleTypes.BLOCK, below.isAir() ? Blocks.STONE.defaultBlockState() : below), ground, (int) (size * 28), size * 0.4, 0.15);
        FX.burst(level, ParticleTypes.LAVA, ground, 6, size * 0.3, 0);
        FX.ring(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, ground.add(0, 0.1, 0), size, 12);
        FX.shakeAround(level, ground, 16, 0.5F, 8);
        this.playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4F, 0.6F);
        this.playSound(SoundEvents.ANVIL_LAND, 0.7F, 0.4F);
    }

    /** He strikes himself like a bell: a ring runs along the ground that only a jump clears. */
    private void toll(ServerLevel level, LivingEntity target, int t) {
        if (t == 1) {
            this.playSound(SoundEvents.CHAIN_PLACE, 1.6F, 0.4F);
            this.say("toll", 2, false);
        }
        if (t < TOLL_HIT) {
            this.turn(target.position(), 4.0F);
            if (t % 5 == 0) {
                this.playSound(SoundEvents.CHAIN_STEP, 1.2F, 0.5F + t * 0.02F);
            }
            return;
        }
        this.ring(level, t - TOLL_HIT);
        if (this.isPhase2()) {
            this.ring(level, t - TOLL_AGAIN);
        }
        if (t >= (this.isPhase2() ? TOLL_AGAIN : TOLL_HIT) + (int) (RING_MAX / RING_SPEED)) {
            this.cooldown(TOLL, 180);
            this.rest(18);
        }
    }

    private void ring(ServerLevel level, int age) {
        if (age < 0) {
            return;
        }
        if (age == 0) {
            this.struck.clear();
            this.playSound(SoundEvents.BELL_BLOCK, 4.0F, 0.35F);
            this.playSound(SoundEvents.BELL_RESONATE, 2.5F, 0.6F);
            this.smash(level, this.position(), 2.0F);
        }
        float r = 1.0F + age * RING_SPEED;
        if (r > RING_MAX) {
            return;
        }
        BlockState dust = this.getBlockStateOn();
        for (int i = 0; i < 8; i++) {
            float a = this.random.nextFloat() * Mth.TWO_PI;
            FX.point(level, new BlockParticleOption(ParticleTypes.BLOCK, dust.isAir() ? Blocks.STONE.defaultBlockState() : dust),
                this.position().add(Mth.cos(a) * r, 0.2, Mth.sin(a) * r));
        }
        for (LivingEntity e : this.prey(this.position(), r + 1.0, 2.5)) {
            double d = e.position().subtract(this.position()).horizontalDistance();
            // Two rings may be on their way: far apart, so each of them counts for itself.
            if (Math.abs(d - r) < 0.65 && e.onGround() && this.struck.add(e.getId())) {
                this.hit(e, 8.0F, 0.4, 0.35);
            }
        }
    }

    /** Handfuls of embers, lobbed at where people will be. */
    private void embers(ServerLevel level, LivingEntity target, int t) {
        this.turn(target.position(), 8.0F);
        if (t == 1) {
            this.playSound(SoundEvents.IRON_DOOR_OPEN, 1.2F, 0.5F);
            this.playSound(SoundEvents.FURNACE_FIRE_CRACKLE, 2.0F, 0.5F);
        }
        int shots = this.isPhase2() ? 6 : 4;
        int shot = t - 14;
        if (shot >= 0 && shot % 4 == 0 && shot / 4 < shots) {
            List<LivingEntity> all = this.prey(this.position(), 26, 12);
            LivingEntity at = shot == 0 || all.isEmpty() ? target : all.get(this.random.nextInt(all.size()));
            Vec3 lead = at.getKnownMovement().horizontal().scale(12.0);
            Vec3 spot = at.position().add(lead).add((this.random.nextDouble() - 0.5) * 3, 0, (this.random.nextDouble() - 0.5) * 3);
            Vec3 hand = this.position().add(this.forward().scale(1.4)).add(0, 2.4, 0);
            Ember.lob(level, this, hand, new Vec3(spot.x, floor(level, spot), spot.z));
            this.playSound(SoundEvents.BLAZE_SHOOT, 1.0F, 0.5F);
        }
        if (t >= 14 + shots * 4 + 10) {
            this.cooldown(EMBERS, 130);
            this.rest(14);
        }
    }

    /** Head down and straight on, through whatever wall there is. */
    private void rush(ServerLevel level, LivingEntity target, int t) {
        if (t == 1) {
            this.struck.clear();
            this.blockedTicks = 0;
            this.playSound(SoundEvents.RAVAGER_ROAR, 2.0F, 0.5F);
            this.say("rush", 2, false);
        }
        if (t < RUSH_START) {
            if (t < RUSH_LOCK) {
                this.turn(target.position(), 16.0F);
            }
            if (t % 6 == 0) {
                Vec3 foot = this.position().add(this.forward().scale(-0.8));
                FX.burst(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, foot.add(0, 0.2, 0), 4, 0.3, 0.02);
                this.playSound(SoundEvents.NETHERITE_BLOCK_STEP, 1.6F, 0.4F);
            }
            return;
        }
        if (t >= RUSH_END) {
            this.launch(this.getDeltaMovement().multiply(0.6, 1, 0.6));
            if (t >= RUSH_END + 8) {
                this.cooldown(RUSH, 220);
                this.endBig(16);
            }
            return;
        }
        Vec3 dir = this.forward();
        double speed = this.isPhase2() ? 0.85 : 0.72;
        for (LivingEntity e : this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.6, 0, 0.6), this::isPrey)) {
            if (this.struck.add(e.getId())) {
                this.hit(e, 11.0F, 1.6, 0.35);
                this.playSound(SoundEvents.ANVIL_LAND, 1.0F, 0.5F);
            }
        }
        if (!level.noCollision(this, this.getBoundingBox().move(dir.scale(speed + 0.2)).inflate(-0.05).setMinY(this.getY() + 1.15))) {
            int broken = this.wreck(level, this.position().add(dir.scale(1.5)).add(0, 1.7, 0), 2.1, 60);
            if (broken > 0) {
                this.playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6F, 0.5F);
                FX.shakeAround(level, this.position(), 24, 0.6F, 8);
            } else if (++this.blockedTicks > 1) {
                // Something that does not give way: the bell rings, and so does his head.
                this.playSound(SoundEvents.BELL_BLOCK, 4.0F, 0.4F);
                this.cooldown(RUSH, 220);
                this.stagger();
                return;
            }
        }
        if (this.fromHome(this.position().add(dir.scale(2))) > 37) {
            this.setAction(IDLE);
            this.cooldown(RUSH, 220);
            this.rest(20);
            return;
        }
        this.launch(new Vec3(dir.x * speed, this.getDeltaMovement().y, dir.z * speed));
        if (t % 2 == 0) {
            FX.burst(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, this.position().add(0, 0.3, 0), 3, 0.5, 0.01);
            FX.burst(level, ParticleTypes.FLAME, this.position().add(0, 0.3, 0), 4, 0.5, 0.02);
            this.playSound(SoundEvents.NETHERITE_BLOCK_STEP, 1.4F, 0.4F);
        }
        if (this.isPhase2() && t % 4 == 0) {
            this.burn(level, this.position(), 80);
        }
    }

    /** The hatch opens, the fire draws breath, and everything in front of him burns. */
    private void blast(ServerLevel level, LivingEntity target, int t) {
        Vec3 mouth = this.position().add(this.forward().scale(1.0)).add(0, 1.3, 0);
        if (t == 1) {
            this.struck.clear();
            this.playSound(SoundEvents.IRON_DOOR_OPEN, 1.6F, 0.4F);
            this.say("blast", 3, false);
        }
        if (t < BLAST_LOCK) {
            this.turn(target.position(), 5.0F);
        }
        if (t < BLAST_START) {
            if (t % 2 == 0) {
                FX.implode(level, ParticleTypes.FLAME, mouth, 3.5, 6 + t / 5);
                FX.implode(level, FX.dust(EMBER, 1.3F), mouth, 3.0, 4);
            }
            if (t % 8 == 0) {
                this.playSound(SoundEvents.BLAZE_BURN, 1.6F, 0.4F + t * 0.02F);
            }
            return;
        }
        if (t < BLAST_END) {
            float far = Math.min(BLAST_REACH, 3.0F + (t - BLAST_START) * 1.6F);
            if (t == BLAST_START) {
                this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 2.0F, 0.6F);
                this.playSound(SoundEvents.FIRECHARGE_USE, 2.0F, 0.5F);
                FX.shakeAround(level, mouth, 28, 0.8F, 16);
            }
            for (int i = 0; i < 24; i++) {
                Vec3 dir = this.forward().yRot((this.random.nextFloat() - 0.5F) * 0.9F).add(0, (this.random.nextDouble() - 0.45) * 0.3, 0);
                double speed = 0.35 + this.random.nextDouble() * 0.75;
                level.sendParticles(i % 5 == 0 ? ParticleTypes.LARGE_SMOKE : i % 7 == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, true, true,
                    mouth.x, mouth.y, mouth.z, 0, dir.x, dir.y, dir.z, speed);
            }
            for (LivingEntity e : this.prey(this.position(), far, 3.5)) {
                if (this.isInFront(e, BLAST_COS) && this.hasLineOfSight(e) && this.struck.add(e.getId()) && this.hit(e, 12.0F, 1.0, 0.2)) {
                    e.igniteForSeconds(3.0F);
                }
            }
            if (this.isPhase2() && t % 4 == 1) {
                this.burn(level, this.position().add(this.forward().yRot((this.random.nextFloat() - 0.5F) * 0.7F).scale(far * 0.8)), 100);
            }
            return;
        }
        if (t % 4 == 0) {
            FX.burst(level, ParticleTypes.LARGE_SMOKE, mouth, 8, 0.4, 0.02);
        }
        if (t >= BLAST_TOTAL) {
            this.cooldown(BLAST, 320);
            this.endBig(20);
        }
    }

    // --- Burning ground ----------------------------------------------------------------------------------------------

    private void scorch(ServerLevel level, Vec3 at) {
        if (this.isPhase2()) {
            this.burn(level, at, 100);
        }
    }

    void burn(ServerLevel level, Vec3 at, int ticks) {
        if (this.patches.size() < MAX_PATCHES) {
            this.patches.add(new Patch(new Vec3(at.x, floor(level, at), at.z), this.tickCount + 10, this.tickCount + 10 + ticks));
        }
    }

    private void tickPatches(ServerLevel level) {
        this.patches.removeIf(p -> this.tickCount > p.until);
        for (Patch p : this.patches) {
            if (this.tickCount < p.from) {
                if (this.tickCount % 2 == 0) {
                    FX.burst(level, ParticleTypes.SMOKE, p.at.add(0, 0.1, 0), 3, 0.4, 0.0);
                }
                continue;
            }
            if (this.tickCount % 3 == 0) {
                level.sendParticles(ParticleTypes.FLAME, p.at.x, p.at.y + 0.1, p.at.z, 3, 0.45, 0.02, 0.45, 0.01);
            }
            if ((this.tickCount - p.from) % 12 == 0) {
                for (LivingEntity e : this.prey(p.at, 1.0, 0.6)) {
                    if (e.hurtServer(level, this.damageSources().mobAttack(this), 2.0F)) {
                        e.igniteForSeconds(1.0F);
                    }
                }
            }
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.tickPatches(level);
        if (this.isWaiting()) {
            return;
        }
        if (this.isPhase2() && this.action() == IDLE && this.tickCount % 14 == 0 && this.getDeltaMovement().horizontalDistanceSqr() > 1.0E-3) {
            this.burn(level, this.position(), 60);
        }
        // Walks into a wall while hunting: then the wall has to go.
        this.stuck = this.horizontalCollision && this.action() == IDLE && this.getTarget() != null ? this.stuck + 1 : 0;
        if (this.stuck > 15) {
            this.stuck = 0;
            if (this.wreck(level, this.position().add(this.forward().scale(1.3)).add(0, 1.7, 0), 2.0, 40) > 0) {
                this.playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2F, 0.6F);
            }
        }
    }

    // --- Second phase and death --------------------------------------------------------------------------------------

    @Override
    protected int phaseTicks() {
        return PHASE_TICKS;
    }

    /** Every toll runs over the sky, too. */
    @Override
    public float domainPulse(float partialTick) {
        float t = this.actionTicks(partialTick) - TOLL_HIT;
        if (this.action() != TOLL || t < 0) {
            return 0.0F;
        }
        return Math.max(0.0F, 1.0F - (t < TOLL_AGAIN - TOLL_HIT ? t : t - TOLL_AGAIN + TOLL_HIT) / 24.0F);
    }

    @Override
    protected void phaseTick(ServerLevel level, int t) {
        Vec3 c = this.position().add(0, 1.7, 0);
        if (t == 1) {
            this.playSound(SoundEvents.ANVIL_DESTROY, 2.0F, 0.4F);
        }
        if (t < 24 && t % 3 == 0) {
            FX.implode(level, ParticleTypes.FLAME, c, 3.0, 8);
            this.playSound(SoundEvents.ANVIL_HIT, 0.8F, 0.4F + t * 0.02F);
        }
        if (t == 24) {
            FX.explode(level, ParticleTypes.FLAME, c, 90, 0.5);
            FX.burst(level, ParticleTypes.LAVA, c, 30, 0.8, 0);
            FX.burst(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ANVIL.defaultBlockState()), c, 60, 0.9, 0.3);
            FX.shakeAround(level, c, 32, 0.9F, 20);
            this.playSound(SoundEvents.RAVAGER_ROAR, 2.5F, 0.4F);
            this.playSound(SoundEvents.BELL_BLOCK, 4.0F, 0.3F);
            for (int i = 0; i < 8; i++) {
                this.burn(level, this.position().add(new Vec3(0, 0, 3.0).yRot(i * Mth.TWO_PI / 8)), 100);
            }
        }
    }

    /** The shell splits, the fire goes out. */
    @Override
    protected void dying(ServerLevel level, int t) {
        Vec3 c = this.position().add(0, 1.6, 0);
        if (t == 1) {
            this.patches.clear();
        }
        if (t < 40 && t % 8 == 0) {
            this.playSound(SoundEvents.ANVIL_HIT, 1.0F, 0.6F - t * 0.008F);
            FX.burst(level, ParticleTypes.LAVA, c, 5, 0.6, 0);
        }
        if (t == 42) {
            this.playSound(SoundEvents.BELL_BLOCK, 5.0F, 0.3F);
            this.playSound(SoundEvents.ANVIL_DESTROY, 2.0F, 0.4F);
            FX.explode(level, ParticleTypes.FLAME, c, 40, 0.25);
            FX.burst(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ANVIL.defaultBlockState()), c, 80, 0.8, 0.2);
        }
        if (t == 56) {
            this.smash(level, this.position(), 3.0F);
        }
        if (t > 42 && t % 3 == 0) {
            FX.burst(level, ParticleTypes.LARGE_SMOKE, this.position().add(0, 0.8, 0), 6, 0.8, 0.02);
        }
        if (t == 70) {
            this.playSound(SoundEvents.FIRE_EXTINGUISH, 1.6F, 0.5F);
        }
        if (t == DEATH_TICKS - 1) {
            FX.burst(level, ParticleTypes.ASH, this.position().add(0, 0.5, 0), 80, 1.0, 0.0);
            FX.burst(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, this.position().add(0, 0.4, 0), 16, 0.8, 0.01);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.isAlive()) {
            // The crooked chimney behind his right shoulder smokes, more when he is hot.
            if (this.random.nextInt(this.isPhase2() ? 2 : 6) == 0) {
                Vec3 f = Vec3.directionFromRotation(0, this.yBodyRot);
                Vec3 at = this.position().add(f.scale(-0.7)).add(new Vec3(-f.z, 0, f.x).scale(0.55)).add(0, 3.7, 0);
                this.level().addParticle(this.isPhase2() && this.random.nextInt(3) == 0 ? ParticleTypes.LAVA : ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    at.x, at.y, at.z, 0, 0.05, 0);
            }
            if (this.isPhase2()) {
                this.level().addParticle(ParticleTypes.SMALL_FLAME, this.getRandomX(0.6), this.getRandomY(), this.getRandomZ(0.6), 0, 0.03, 0);
            }
        }
    }
}
