package com.jjkfruits.boss;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.relic.RelicItem;
import com.jjkfruits.util.FX;

import it.unimi.dsi.fastutil.bytes.ByteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Nui, the fear of being known through and through: a seamstress with a porcelain face that was broken and sewn
 * together again. She would rather talk. Her threads lie on the floor before they snap tight, so watch the floor. In
 * her second phase she takes off the face and unfolds the rest of her arms.
 */
public class Nui extends TalkingBoss {
    public static final byte RAKE = 5;
    public static final byte SEAMS = 6;
    public static final byte NEEDLES = 7;
    public static final byte SLIP = 8;
    public static final byte PIN = 9;
    public static final byte DECOY = 10;
    public static final byte HEM = 11;

    /** Timing in ticks, shared with the model. */
    public static final int RAKE_HIT = 13;
    public static final int RAKE_GAP = 8;
    public static final int SEAMS_AT = 10;
    public static final int NEEDLES_AT = 12;
    public static final int SLIP_START = 14;
    public static final int PIN_LOCK = 11;
    public static final int PIN_HIT = 19;
    public static final int DECOY_AT = 12;
    public static final int HEM_SNAP = 36;
    public static final int HEM_AGAIN = 54;
    public static final int PHASE_TICKS = 54;
    /** Within {@link #PHASE}: the face comes off. */
    public static final int UNMASK = 26;

    private static final int THREAD = 0xC22A3A;
    private static final double SLIP_SPEED = 1.35;

    private Vec3 mark = Vec3.ZERO;
    private int slipTicks;

    public Nui(EntityType<? extends Nui> type, Level level) {
        super(type, level, BossEvent.BossBarColor.WHITE);
    }

    @Override
    protected String id() {
        return "nui";
    }

    @Override
    protected int voiceColor() {
        return 0xE9DDE4;
    }

    @Override
    protected SoundEvent voiceSound() {
        return SoundEvents.ILLUSIONER_AMBIENT;
    }

    @Override
    public float getVoicePitch() {
        return 1.35F + this.random.nextFloat() * 0.15F;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return this.isPhase2() ? SoundEvents.WOOL_BREAK : SoundEvents.DECORATED_POT_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.DECORATED_POT_SHATTER;
    }

    @Override
    protected SoundEvent guardSound() {
        return SoundEvents.WOOL_HIT;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.SHEEP_SHEAR, 0.25F, 1.6F); // scissor blades for legs
    }

    @Override
    protected float phaseAt() {
        return 0.45F;
    }

    @Override
    protected double reach() {
        return 6.0; // keeps a polite distance
    }

    // --- Choosing ----------------------------------------------------------------------------------------------------

    @Override
    protected byte choose(ServerLevel level, LivingEntity target, double d) {
        ByteArrayList can = new ByteArrayList();
        boolean sees = this.hasLineOfSight(target);
        if (d < 3.8) {
            can.add(RAKE);
            can.add(RAKE);
        }
        if (d < 9 && this.ready(HEM)) {
            can.add(HEM);
            can.add(HEM);
        }
        if (d < 20 && sees) {
            if (this.ready(SEAMS)) {
                can.add(SEAMS);
                can.add(SEAMS);
            }
            if (this.ready(NEEDLES)) {
                can.add(NEEDLES);
                can.add(NEEDLES);
            }
            if (d > 3 && d < 16 && this.ready(PIN)) {
                can.add(PIN);
            }
            if (this.ready(SLIP)) {
                can.add(SLIP);
            }
            // The false ones wear her old face, so without it they fool nobody.
            if (!this.isPhase2() && this.ready(DECOY) && this.getHealth() < this.getMaxHealth() * 0.85F) {
                can.add(DECOY);
                can.add(DECOY);
            }
        }
        return can.isEmpty() ? IDLE : can.getByte(this.random.nextInt(can.size()));
    }

    /** One quick slip to the side; with no room for it she folds her sleeves in front of her. */
    @Override
    protected void react(LivingEntity from) {
        this.getNavigation().stop();
        Vec3 away = this.position().subtract(from.position()).horizontal();
        Vec3 side = away.lengthSqr() < 1.0E-4 ? this.forward().yRot(Mth.HALF_PI) : new Vec3(-away.z, 0, away.x).normalize();
        side = this.random.nextBoolean() ? side : side.reverse();
        for (int i = 0; i < 2; i++, side = side.reverse()) {
            Vec3 dir = side.add(away.normalize().scale(0.35)).normalize();
            AABB landing = this.getBoundingBox().move(dir.scale(3.0)).move(0, 0.1, 0);
            if (this.level().noCollision(this, landing) && !this.level().noCollision(this, landing.move(0, -1.3, 0))) {
                this.launch(dir.scale(0.95).add(0, 0.12, 0));
                this.setAction(DODGE);
                this.playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.2F, 1.5F);
                if (this.random.nextInt(4) == 0) {
                    this.say("dodge", 2, false);
                }
                return;
            }
        }
        this.setAction(GUARD);
        this.playSound(SoundEvents.WOOL_PLACE, 1.2F, 0.8F);
    }

    // --- Attacks -----------------------------------------------------------------------------------------------------

    @Override
    protected void perform(ServerLevel level, LivingEntity target, byte action, int t) {
        switch (action) {
            case RAKE -> this.rake(level, target, t);
            case SEAMS -> this.seams(level, target, t);
            case NEEDLES -> this.needles(level, target, t);
            case SLIP -> this.slip(level, target, t);
            case PIN -> this.pin(level, target, t);
            case DECOY -> this.decoy(level, target, t);
            case HEM -> this.hem(level, target, t);
            default -> this.rest(10);
        }
    }

    /** Needle fingers from the side; with all her arms she does it three times. */
    private void rake(ServerLevel level, LivingEntity target, int t) {
        int strokes = this.isPhase2() ? 3 : 1;
        int since = t - RAKE_HIT;
        if (t == 1) {
            this.playSound(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1.2F, 1.6F);
        }
        if (since < 0 || since < strokes * RAKE_GAP) {
            this.turn(target.position(), since < -3 ? 16.0F : 5.0F);
        }
        if (since >= 0 && since % RAKE_GAP == 0 && since / RAKE_GAP < strokes) {
            this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.5F);
            this.launch(this.forward().scale(0.25));
            for (LivingEntity e : this.prey(this.position(), 3.9, 2.5)) {
                if (this.isInFront(e, 0.4) && this.hasLineOfSight(e)) {
                    this.hit(e, strokes > 1 ? 6.0F : 8.0F, 0.3, 0.0);
                }
            }
            for (int i = -1; i <= 1; i++) {
                FX.point(level, ParticleTypes.SWEEP_ATTACK, this.position().add(this.forward().yRot(i * 0.6F).scale(2.4)).add(0, 1.3, 0));
            }
        }
        if (t >= RAKE_HIT + strokes * RAKE_GAP + 6) {
            this.rest(20);
        }
    }

    /** Threads across the floor: the first ones under your feet, the rest where you might run. */
    private void seams(ServerLevel level, LivingEntity target, int t) {
        this.turn(target.position(), 8.0F);
        if (t == 1) {
            this.playSound(SoundEvents.TRIPWIRE_ATTACH, 1.6F, 0.7F);
            this.say("seams", 2, false);
        }
        if (t == SEAMS_AT || this.isPhase2() && t == SEAMS_AT + 16) {
            List<LivingEntity> all = this.prey(this.position(), 24, 6);
            all.remove(target);
            all.addFirst(target);
            int lines = 4 + Math.min(3, all.size() - 1) + (this.isPhase2() ? 1 : 0);
            float turn = this.random.nextFloat() * Mth.PI;
            for (int i = 0; i < lines; i++) {
                Vec3 at = all.get(i % all.size()).position();
                Vec3 dir = new Vec3(0, 0, 1).yRot(turn + i * Mth.PI / lines + (this.random.nextFloat() - 0.5F) * 0.3F);
                double off = i < all.size() ? 0 : (this.random.nextBoolean() ? 1 : -1) * (1.6 + this.random.nextDouble() * 1.6);
                Vec3 mid = at.add(new Vec3(-dir.z, 0, dir.x).scale(off));
                NuiThread.seam(level, this, reach(level, mid, dir, 8.0), reach(level, mid, dir.reverse(), 8.0), 24, 7.0F);
            }
        }
        if (t >= SEAMS_AT + (this.isPhase2() ? 32 : 24)) {
            this.cooldown(SEAMS, 110);
            this.rest(18);
        }
    }

    /** From a point on the floor straight on until a wall is in the way. */
    private static Vec3 reach(Level level, Vec3 from, Vec3 dir, double far) {
        Vec3 knee = from.add(0, 0.7, 0);
        BlockHitResult hit = level.clip(new ClipContext(knee, knee.add(dir.scale(far)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
            net.minecraft.world.phys.shapes.CollisionContext.empty()));
        Vec3 end = hit.getType() == HitResult.Type.MISS ? knee.add(dir.scale(far)) : hit.getLocation().subtract(dir.scale(0.1));
        return new Vec3(end.x, floor(level, end), end.z);
    }

    /** Needles gather around people and wait for a moment before they fly. */
    private void needles(ServerLevel level, LivingEntity target, int t) {
        this.turn(target.position(), 8.0F);
        if (t == 1) {
            this.playSound(SoundEvents.CROSSBOW_LOADING_START.value(), 1.4F, 1.6F);
            this.say("needles", 2, false);
        }
        if (t == NEEDLES_AT) {
            List<LivingEntity> all = this.prey(this.position(), 24, 8);
            if (!all.contains(target)) {
                all.add(target);
            }
            int each = Math.max(2, (this.isPhase2() ? 7 : 5) - (all.size() - 1));
            for (LivingEntity e : all.subList(0, Math.min(5, all.size()))) {
                float turn = this.random.nextFloat() * Mth.TWO_PI;
                for (int i = 0; i < each; i++) {
                    Vec3 offset = new Vec3(0, 0.6 + this.random.nextDouble() * 1.8, 4.2).yRot(turn + i * Mth.TWO_PI / each);
                    NuiNeedle.hang(level, this, e, offset, 20 + i * 4);
                }
            }
        }
        if (t >= NEEDLES_AT + 24) {
            this.cooldown(NEEDLES, 120);
            this.rest(20);
        }
    }

    /** She pulls herself along one of her threads and comes out swinging. */
    private void slip(ServerLevel level, LivingEntity target, int t) {
        if (t == 1) {
            Vec3 to = this.slipTo(level, target);
            if (to == null) {
                this.cooldown(SLIP, 40);
                this.rest(4);
                return;
            }
            this.mark = to;
            this.slipTicks = Math.max(2, Mth.ceil(to.distanceTo(this.position()) / SLIP_SPEED));
            NuiThread.seam(level, this, this.position(), to, SLIP_START, 5.0F);
            this.playSound(SoundEvents.TRIPWIRE_CLICK_ON, 1.4F, 1.4F);
        }
        if (t < SLIP_START) {
            this.turn(this.mark, 25.0F);
        } else if (t < SLIP_START + this.slipTicks) {
            Vec3 way = this.mark.subtract(this.position());
            this.launch(way.normalize().scale(Math.min(SLIP_SPEED, way.length())));
            FX.point(level, FX.dust(THREAD, 0.8F), this.position().add(0, 1.2, 0));
            if (t == SLIP_START) {
                this.playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.4F, 1.3F);
            }
        } else {
            this.launch(this.getDeltaMovement().scale(0.2));
            this.turn(target.position(), 60.0F);
            if (t >= SLIP_START + this.slipTicks + 4) {
                this.cooldown(SLIP, 90);
                this.rest(3);
            }
        }
    }

    /** A free spot next to or behind the target that she can reach in a straight line. */
    private @Nullable Vec3 slipTo(ServerLevel level, LivingEntity target) {
        Vec3 beyond = target.position().subtract(this.position()).horizontal().normalize();
        for (int i = 0; i < 10; i++) {
            Vec3 at = target.position().add(beyond.yRot((this.random.nextFloat() - 0.5F) * 3.6F).scale(2.8 + this.random.nextDouble()));
            Vec3 spot = new Vec3(at.x, floor(level, at), at.z);
            AABB there = this.getDimensions(this.getPose()).makeBoundingBox(spot.add(0, 0.05, 0));
            if (Math.abs(spot.y - this.getY()) < 1.5 && level.noCollision(this, there) && !level.noCollision(this, there.move(0, -0.6, 0)) && level.clip(new ClipContext(this.position().add(0, 1, 0), spot.add(0, 1, 0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) {
                return spot;
            }
        }
        return null;
    }

    /** She sews a shadow to the floor. A shadow that has left the floor, or moved on, cannot be sewn. */
    private void pin(ServerLevel level, LivingEntity target, int t) {
        this.turn(target.position(), 12.0F);
        if (t == 1) {
            this.playSound(SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 1.4F, 1.2F);
        }
        if (t <= PIN_LOCK) {
            this.mark = new Vec3(target.getX(), floor(level, target.position()), target.getZ());
        }
        if (t < PIN_HIT) {
            FX.ring(level, FX.dust(0x1A0D18, 1.0F), this.mark.add(0, 0.08, 0), 1.25 - (t > PIN_LOCK ? 0.05 * (t - PIN_LOCK) : 0), 14);
        } else if (t == PIN_HIT) {
            this.playSound(SoundEvents.CROSSBOW_SHOOT, 1.4F, 1.6F);
            FX.line(level, FX.dust(THREAD, 0.5F), this.getEyePosition(), this.mark, 0.5);
            boolean caught = target.onGround() && target.position().subtract(this.mark).horizontalDistance() < 1.35;
            NuiThread.pin(level, this, this.mark, caught ? target : null);
            if (caught && this.hit(target, 3.0F, 0.0, 0.0)) {
                this.say("pinned", 2, false);
            }
        }
        if (t >= PIN_HIT + 14) {
            this.cooldown(PIN, 200);
            this.rest(16);
        }
    }

    /** A swirl of cloth, and there are several of her. */
    private void decoy(ServerLevel level, LivingEntity target, int t) {
        if (t == 1) {
            this.playSound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.4F, 1.3F);
            this.say("decoy", 2, false);
        }
        if (t < DECOY_AT) {
            FX.burst(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PURPLE_WOOL.defaultBlockState()), this.position().add(0, 1.2, 0), 6, 0.6, 0.1);
        } else if (t == DECOY_AT) {
            List<Vec3> spots = new ArrayList<>();
            int wanted = this.isFinale() ? 4 : 3;
            for (int i = 0; i < 24 && spots.size() < wanted; i++) {
                Vec3 at = target.position().add(new Vec3(0, 0, 4 + this.random.nextDouble() * 2.5).yRot(this.random.nextFloat() * Mth.TWO_PI));
                Vec3 spot = new Vec3(at.x, floor(level, at), at.z);
                AABB there = this.getDimensions(this.getPose()).makeBoundingBox(spot.add(0, 0.05, 0));
                if (level.noCollision(this, there) && !level.noCollision(this, there.move(0, -0.6, 0)) && spots.stream().allMatch(s -> s.distanceTo(spot) > 2.5)) {
                    spots.add(spot);
                }
            }
            this.playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.4F, 1.2F);
            for (int i = 0; i < spots.size(); i++) {
                Vec3 spot = spots.get(i);
                FX.burst(level, ParticleTypes.POOF, spot.add(0, 1.2, 0), 14, 0.4, 0.03);
                if (i == 0) {
                    FX.burst(level, ParticleTypes.POOF, this.position().add(0, 1.2, 0), 14, 0.4, 0.03);
                    this.teleportTo(spot.x, spot.y, spot.z);
                    this.launch(Vec3.ZERO);
                    this.turn(target.position(), 360.0F);
                } else {
                    NuiDecoy.sew(level, this, spot, target);
                }
            }
        }
        if (t >= DECOY_AT + 8) {
            this.cooldown(DECOY, 520);
            this.rest(24);
        }
    }

    /** Her great work: threads in every direction. Stand in a gap, or be far away. */
    private void hem(ServerLevel level, LivingEntity target, int t) {
        if (t == 1) {
            this.playSound(SoundEvents.UI_LOOM_TAKE_RESULT, 2.0F, 0.5F);
            this.playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 1.4F, 1.2F);
            this.say("hem", 2, false);
        }
        if (t == 4) {
            this.sunburst(level, this.random.nextFloat() * Mth.TWO_PI, HEM_SNAP - 4);
        }
        if (this.isPhase2() && t == HEM_AGAIN - 30) {
            this.sunburst(level, this.random.nextFloat() * Mth.TWO_PI, 30);
        }
        if (t >= (this.isPhase2() ? HEM_AGAIN : HEM_SNAP) + 12) {
            this.cooldown(HEM, 300);
            this.endBig(20);
        }
    }

    private void sunburst(ServerLevel level, float turn, int warn) {
        int rays = 9;
        for (int i = 0; i < rays; i++) {
            Vec3 dir = new Vec3(0, 0, 1).yRot(turn + i * Mth.TWO_PI / rays);
            NuiThread.seam(level, this, this.position().add(dir.scale(0.8)), reach(level, this.position(), dir, 14.0), warn, 11.0F);
        }
    }

    // --- Talking -----------------------------------------------------------------------------------------------------

    /** She knows things. Only the one she speaks about hears them. */
    @Override
    protected void chat(LivingEntity target) {
        if (target instanceof ServerPlayer p && this.random.nextBoolean()) {
            List<String> known = known(p);
            if (!known.isEmpty()) {
                this.whisper(p, known.get(this.random.nextInt(known.size())));
                return;
            }
        }
        super.chat(target);
    }

    private List<String> known(ServerPlayer p) {
        List<String> known = new ArrayList<>();
        ServerStatsCounter stats = p.getStats();
        CursedData data = CursedData.get(p);
        if (p.getRespawnConfig() != null) {
            known.add("know_bed");
        }
        if (stats.getValue(Stats.CUSTOM.get(Stats.DEATHS)) >= 5) {
            known.add("know_deaths");
        }
        if (stats.getValue(Stats.CUSTOM.get(Stats.TIME_SINCE_REST)) > 48000) {
            known.add("know_sleepless");
        }
        if (stats.getValue(Stats.CUSTOM.get(Stats.CROUCH_TIME)) > 20 * 60 * 10) {
            known.add("know_sneak");
        }
        if (p.getFoodData().getFoodLevel() < 10) {
            known.add("know_hungry");
        }
        if (p.getHealth() < p.getMaxHealth() * 0.4F) {
            known.add("know_heart");
        }
        if (RelicItem.eaten(data) > 0) {
            known.add("know_finger");
        }
        if (data.hasAny()) {
            known.add("know_power");
        }
        if (this.level().getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(SIGHT)).size() == 1) {
            known.add("know_alone");
        }
        return known;
    }

    /** A decoy was torn open; she comments on it. */
    void decoyGone() {
        this.say("torn", 2, false);
    }

    void threadCut() {
        this.say("cut", 2, false);
    }

    // --- Second phase and death --------------------------------------------------------------------------------------

    @Override
    protected int phaseTicks() {
        return PHASE_TICKS;
    }

    /** Her great work pulls the seams of the sky tight as well. */
    @Override
    public float domainPulse(float partialTick) {
        float t = this.actionTicks(partialTick);
        return this.action() != HEM ? 0.0F : Math.max(pull(t, 4, HEM_SNAP), pull(t, HEM_AGAIN - 30, HEM_AGAIN));
    }

    /** Tighter and tighter until the thread snaps, then loose again. */
    private static float pull(float t, int from, int snap) {
        return Mth.clamp(t < snap ? (t - from) / (snap - from) : 1.0F - (t - snap) / 8.0F, 0.0F, 1.0F);
    }

    @Override
    protected void phaseTick(ServerLevel level, int t) {
        if (t == 4) {
            this.playSound(SoundEvents.SHEEP_SHEAR, 1.6F, 0.6F);
        }
        if (t == UNMASK) {
            this.playSound(SoundEvents.DECORATED_POT_SHATTER, 1.8F, 0.7F);
            FX.burst(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.QUARTZ_BLOCK.defaultBlockState()), this.getEyePosition().add(this.forward().scale(0.6)), 24, 0.2, 0.1);
        }
        if (t > UNMASK && t < UNMASK + 18 && t % 4 == 0) {
            this.playSound(SoundEvents.CREAKING_TWITCH, 1.4F, 0.8F + (t - UNMASK) * 0.03F);
        }
        if (t == PHASE_TICKS - 8) {
            this.playSound(SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, 2.0F, 0.6F);
            FX.explode(level, FX.dust(THREAD, 1.2F), this.position().add(0, 1.6, 0), 50, 0.5);
            FX.shakeAround(level, this.position(), 24, 0.4F, 12);
        }
    }

    /** The seams come undone and the cloth falls. */
    @Override
    protected void dying(ServerLevel level, int t) {
        Vec3 c = this.position().add(0, 1.3, 0);
        if (t < 70 && t % 9 == 0) {
            this.playSound(SoundEvents.TRIPWIRE_DETACH, 1.4F, 1.6F - t * 0.01F);
            FX.explode(level, FX.dust(THREAD, 0.7F), c.add(0, (this.random.nextDouble() - 0.5) * 1.6, 0), 8, 0.2);
        }
        if (t == 34 || t == 52) {
            this.playSound(SoundEvents.WOOL_BREAK, 1.6F, 0.7F);
            FX.burst(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PURPLE_WOOL.defaultBlockState()), c, 30, 0.4, 0.05);
        }
        if (t == 76) {
            this.playSound(SoundEvents.DECORATED_POT_BREAK, 1.6F, 0.8F);
        }
        if (t == DEATH_TICKS - 1) {
            for (BlockState cloth : new BlockState[] {Blocks.PURPLE_WOOL.defaultBlockState(), Blocks.WHITE_WOOL.defaultBlockState(), Blocks.RED_WOOL.defaultBlockState()}) {
                FX.burst(level, new BlockParticleOption(ParticleTypes.BLOCK, cloth), this.position().add(0, 0.3, 0), 24, 0.6, 0.02);
            }
        }
    }
}
