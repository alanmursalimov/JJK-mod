package com.jjkfruits.chars.mahito;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.mixin.BlockDisplayAccessor;
import com.jjkfruits.mixin.DisplayAccessor;
import com.jjkfruits.util.FX;
import com.mojang.math.Transformation;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * One victim of Self-Embodiment of Perfection and the giant grey hands that seize it.
 *
 * Timeline (ticks since the victim was seized):
 * <ul>
 * <li>0-12: five closed hands rise out of the flesh floor around the victim and follow it.</li>
 * <li>14, 28, 42, 56, 70: the hands open one by one, finger after finger, thumb last.</li>
 * <li>84-100: they lean in and reach. 0-100 is the 5 s window: casting your own domain (a won clash shatters
 * Mahito's domain for everyone; even a lost clash shields the caster's own soul), raising Infinity, or killing
 * Mahito (the domain closes) saves the victim.</li>
 * <li>100-106: the hands close over the victim, covering it, and hold it in place.</li>
 * <li>106-146: the victim's shape twists violently (scale pulses, jitter, shaking, grey and purple flesh).</li>
 * <li>146: the body bursts: {@link FleshDomain#BURST_DAMAGE} armor-reducible damage, no blood, no block damage.</li>
 * </ul>
 *
 * The hands are block displays (12 bones each: forearm, palm, 4 fingers of 2 segments, a thumb of 2 segments)
 * posed every other tick from a small skeleton; the client interpolates between poses so they move smoothly.
 */
final class FleshHands {
    /** Tag of every hand display: leftovers (after a crash) are dropped when they load, see MahitoEvents. */
    static final String DISPLAY_TAG = "jjkfruits_mahito_hand";
    static final Identifier TWIST_SCALE = JJKFruits.id("mahito_twist_scale");

    static final int RISE = 12;
    static final int FIRST_OPEN = 14;
    static final int OPEN_STEP = 14;
    static final int OPEN_TICKS = 8;
    static final int REACH_START = 84;
    static final int COUNTDOWN = FleshDomain.COUNTDOWN;
    static final int SNAP = 6;
    static final int TWIST_START = COUNTDOWN + SNAP;
    static final int TWIST = 40;
    static final int BURST = TWIST_START + TWIST;
    static final int END = BURST + 6;

    static final int HANDS = 5;
    private static final int BONES = 12;
    private static final int POSE_EVERY = 2;
    private static final Brightness LIGHT = new Brightness(11, 12);

    // ---- hand geometry, in blocks, for a victim of player size ----
    private static final float FOREARM_W = 0.95F;
    private static final float FOREARM_LEN = 1.8F;
    private static final float FOREARM_T = 0.85F;
    private static final float PALM_W = 1.7F;
    private static final float PALM_LEN = 1.4F;
    private static final float PALM_T = 0.55F;
    private static final float FINGER_W = 0.36F;
    private static final float TIP_W = 0.32F;
    /** Finger roots across the top of the palm, from -x to +x. */
    private static final float[] FINGER_X = {-0.63F, -0.21F, 0.21F, 0.63F};
    /** Segment lengths, pinky to index. */
    private static final float[] PROX = {0.55F, 0.72F, 0.82F, 0.72F};
    private static final float[] DIST = {0.48F, 0.62F, 0.70F, 0.62F};
    private static final float HAND_HEIGHT = FOREARM_LEN + PALM_LEN + 1.6F;

    final java.util.UUID victimId;
    private final ServerLevel level;
    private final FleshDomain domain;
    private final float size;
    private final float ring;
    private final List<Hand> hands = new ArrayList<>();
    private final Map<String, Long> domainCooldowns = new HashMap<>();
    /** Ring centre: under the victim, on the floor. */
    private Vec3 anchor;
    /** Where the victim is held once the hands closed. */
    private Vec3 hold = Vec3.ZERO;
    private int t;

    FleshHands(FleshDomain domain, LivingEntity victim, boolean withHands) {
        this.domain = domain;
        this.level = domain.level;
        this.victimId = victim.getUUID();
        this.size = Mth.clamp(victim.getBbHeight() / 1.8F, 0.55F, 2.6F);
        this.ring = 2.7F * this.size + victim.getBbWidth() * 0.5F;
        this.anchor = new Vec3(victim.getX(), baseY(victim), victim.getZ());

        if (victim instanceof ServerPlayer p) {
            CursedData data = CursedData.get(p);
            for (Technique tech : Techniques.all()) {
                if (tech.isDomain()) {
                    this.domainCooldowns.put(tech.id, data.cooldownEnd(tech.id));
                }
            }
            p.sendSystemMessage(Component.translatable("message.jjkfruits.flesh_trapped").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        }

        if (!withHands) {
            return;
        }
        RandomSource r = this.level.getRandom();
        double start = r.nextDouble() * Math.PI * 2;
        BlockState skin = MahitoContent.HAND_FLESH.get().defaultBlockState();
        BlockState arm = MahitoContent.FLESH_BARRIER.get().defaultBlockState();
        for (int k = 0; k < HANDS; k++) {
            double a = start + k * (Math.PI * 2 / HANDS) + (r.nextDouble() - 0.5) * 0.25;
            Vec3 radial = new Vec3(Math.sin(a), 0, Math.cos(a));
            // the palm (local +z) faces the victim: rotY(yaw) maps +z onto -radial
            Hand h = new Hand(radial, (float) (a + Math.PI), k % 2 == 0 ? 1 : -1, FIRST_OPEN + k * OPEN_STEP);
            for (int b = 0; b < BONES; b++) {
                h.bones[b] = spawnBone(b == 0 ? arm : skin);
            }
            this.hands.add(h);
            pose(h);
            for (Display.BlockDisplay d : h.bones) {
                this.level.addFreshEntity(d);
            }
        }
        this.level.playSound(null, this.anchor.x, this.anchor.y, this.anchor.z, SoundEvents.MUD_BREAK, SoundSource.PLAYERS, 2.0F, 0.5F);
        this.level.playSound(null, this.anchor.x, this.anchor.y, this.anchor.z, SoundEvents.WARDEN_DIG, SoundSource.PLAYERS, 1.2F, 1.3F);
    }

    private static final class Hand {
        final Vec3 radial;
        final float yaw;
        /** Thumb side: +1 or -1 (left and right hands alternate). */
        final int side;
        /** Tick the fingers start to unfold. */
        final int openAt;
        final Display.BlockDisplay[] bones = new Display.BlockDisplay[BONES];
        float jitterLean;
        float jitterCurl;

        Hand(Vec3 radial, float yaw, int side, int openAt) {
            this.radial = radial;
            this.yaw = yaw;
            this.side = side;
            this.openAt = openAt;
        }
    }

    // ---- per tick -------------------------------------------------------------------------------------------

    /** Returns false when finished (burst, saved, or the victim is gone): the hands are gone by then. */
    boolean tick(LivingEntity victim, LivingEntity caster) {
        if (!victim.isAlive() || victim.level() != this.level) {
            cleanup(victim);
            return false;
        }
        this.t++;
        if (this.t < COUNTDOWN) {
            if (castOwnDomain(victim)) {
                escape(victim, caster, "message.jjkfruits.flesh_saved_domain", 0xC8A8FF);
                return false;
            }
            if (hasInfinity(victim)) {
                escape(victim, caster, "message.jjkfruits.flesh_saved_infinity", FX.LIGHT_BLUE);
                return false;
            }
            follow(victim);
            countdownEffects(victim);
        } else if (this.t == COUNTDOWN) {
            seize(victim);
        } else if (this.t < BURST) {
            if (this.t >= TWIST_START) {
                twist(victim);
            } else {
                holdVictim(victim, 0.0F);
            }
        } else if (this.t == BURST) {
            burst(victim, caster);
        } else if (this.t >= END) {
            discardHands(false);
            return false;
        }
        if (this.t % POSE_EVERY == 0 || this.t == COUNTDOWN || this.t == BURST) {
            RandomSource r = this.level.getRandom();
            boolean squeezing = this.t >= TWIST_START && this.t < BURST;
            for (Hand h : this.hands) {
                h.jitterLean = squeezing ? (r.nextFloat() - 0.5F) * 7.0F : 0.0F;
                h.jitterCurl = squeezing ? (r.nextFloat() - 0.5F) * 18.0F : 0.0F;
                pose(h);
            }
        }
        return true;
    }

    /** Seconds left in the countdown (shown to Mahito), or -1 once the hands closed. */
    int secondsLeft() {
        return this.t < COUNTDOWN ? (COUNTDOWN - this.t + 19) / 20 : -1;
    }

    private void countdownEffects(LivingEntity victim) {
        if (this.t % 20 == 0 || this.t == 1) {
            int secs = (COUNTDOWN - this.t + 19) / 20;
            if (victim instanceof ServerPlayer p) {
                p.sendOverlayMessage(Component.translatable("message.jjkfruits.flesh_countdown", secs).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
            }
            this.level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.6F, 0.7F + (5 - secs) * 0.12F);
        } else if (this.t % 10 == 0 && victim instanceof ServerPlayer p) {
            // refresh the overlay so it never fades during the window
            int secs = (COUNTDOWN - this.t + 19) / 20;
            p.sendOverlayMessage(Component.translatable("message.jjkfruits.flesh_countdown", secs).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        }
        if (this.t == RISE) {
            for (Hand h : this.hands) {
                FX.burst(this.level, FX.dust(0x6E6268, 1.6F), handPos(h, 0.3), 14, 0.5, 0.05);
            }
        }
        for (Hand h : this.hands) {
            if (this.t == h.openAt) {
                Vec3 palm = handPos(h, FOREARM_LEN + PALM_LEN);
                this.level.playSound(null, palm.x, palm.y, palm.z, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.PLAYERS, 1.6F, 0.5F);
                this.level.playSound(null, palm.x, palm.y, palm.z, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 1.2F, 0.6F);
                FX.burst(this.level, FX.dust(0xB4B0AE, 1.1F), palm, 10, 0.5, 0.03);
                FX.burst(this.level, ParticleTypes.SCULK_SOUL, palm, 4, 0.4, 0.02);
            }
        }
        if (this.t % 3 == 0) {
            // souls drift from the victim toward the hands
            Vec3 c = victim.position().add(0, victim.getBbHeight() * 0.6, 0);
            FX.point(this.level, FX.dust(0x8A7AA0, 0.8F), c.add((this.level.getRandom().nextDouble() - 0.5) * 1.2, (this.level.getRandom().nextDouble() - 0.5), (this.level.getRandom().nextDouble() - 0.5) * 1.2));
        }
    }

    /** The countdown ran out: the hands close over the victim and hold it. */
    private void seize(LivingEntity victim) {
        this.hold = new Vec3(this.anchor.x, victim.getY(), this.anchor.z);
        holdVictim(victim, 0.0F);
        Vec3 c = victim.position().add(0, victim.getBbHeight() * 0.5, 0);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 2.5F, 0.4F);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.PLAYERS, 2.0F, 0.5F);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.PLAYERS, 1.2F, 0.5F);
        FX.implode(this.level, FX.dust(0xB4B0AE, 1.4F), c, 3.5 * this.size, 40);
        if (victim instanceof ServerPlayer p) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(2, 30, 10));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("title.jjkfruits.flesh_touched").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("subtitle.jjkfruits.flesh_touched").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
            p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, TWIST + SNAP + 60, 0, false, false, false));
            FX.shake(p, 0.4F, 8);
        }
    }

    /** The victim's shape twists: scale pulses, jitter, shaking, flesh particles, sounds. */
    private void twist(LivingEntity victim) {
        float p = (this.t - TWIST_START) / (float) TWIST;
        RandomSource r = this.level.getRandom();
        holdVictim(victim, p);
        if (this.t % 2 == 0) {
            // swelling and shrinking more and more violently, swelling up right before the burst
            float amount = (r.nextFloat() * 2.0F - 1.0F) * (0.15F + 0.45F * p) + 0.4F * p * p;
            setScale(victim, Mth.clamp(amount, -0.45F, 1.2F));
        }
        if (!(victim instanceof ServerPlayer)) {
            float yaw = victim.getYRot() + (r.nextFloat() - 0.5F) * (40.0F + 120.0F * p);
            victim.setYRot(yaw);
            victim.setYHeadRot(yaw + (r.nextFloat() - 0.5F) * 120.0F);
            victim.setYBodyRot(yaw);
            victim.setXRot((r.nextFloat() - 0.5F) * 120.0F * p);
        } else if (this.t % 4 == 0) {
            FX.shake((ServerPlayer) victim, 0.35F + 0.9F * p, 5);
        }
        Vec3 c = victim.position().add(0, victim.getBbHeight() * 0.5, 0);
        double spread = victim.getBbWidth() * 0.6 + 0.2;
        FX.burst(this.level, FX.dust(0x8C8A92, 1.2F + p), c, 3 + (int) (p * 6), spread, 0.02);
        FX.burst(this.level, FX.dust(0x6A3F8F, 1.0F + p), c, 2 + (int) (p * 4), spread, 0.03);
        FX.burst(this.level, FX.dust(0xC8C2BC, 0.8F), c, 2, spread, 0.04);
        if (this.t % 4 == 0) {
            FX.burst(this.level, ParticleTypes.SCULK_SOUL, c, 2 + (int) (p * 4), spread, 0.05);
        }
        if (this.t % 6 == 0) {
            this.level.playSound(null, c.x, c.y, c.z, SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.6F, 0.5F + 0.7F * p);
        }
        if (this.t % 7 == 3) {
            this.level.playSound(null, c.x, c.y, c.z, SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, 1.4F, 0.5F + r.nextFloat() * 0.4F);
        }
        if (this.t % 10 == 0) {
            this.level.playSound(null, c.x, c.y, c.z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 2.0F, 0.9F + 0.9F * p);
        }
        if (this.t == BURST - 12) {
            this.level.playSound(null, c.x, c.y, c.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.PLAYERS, 1.8F, 1.4F);
        }
    }

    /** The reshaped body bursts. Heavy damage that armor reduces; never blood, never block damage. */
    private void burst(LivingEntity victim, LivingEntity caster) {
        clearScale(victim);
        Vec3 c = victim.position().add(0, victim.getBbHeight() * 0.5, 0);
        FX.point(this.level, ParticleTypes.EXPLOSION_EMITTER, c);
        FX.explode(this.level, FX.dust(0x9A979C, 2.6F), c, 140, 0.9);
        FX.explode(this.level, FX.dust(0x6A3F8F, 2.2F), c, 90, 0.7);
        FX.explode(this.level, FX.dust(0xD8D2CC, 1.6F), c, 60, 1.1);
        FX.burst(this.level, ParticleTypes.SCULK_SOUL, c, 40, 0.8, 0.2);
        FX.burst(this.level, ParticleTypes.SOUL, c, 24, 0.8, 0.08);
        FX.burst(this.level, ParticleTypes.WHITE_ASH, c, 60, 1.5, 0.1);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.5F, 0.7F);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.PLAYERS, 2.5F, 0.5F);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, 2.0F, 0.6F);
        FX.shakeAround(this.level, c, 24, 0.9F, 16);
        FX.flashAround(this.level, c, 18, 0xB8A8D0, 0.45F, 8);
        if (victim instanceof ServerPlayer p) {
            FX.flash(p, 0xE8E0F0, 0.9F, 14);
        }
        // the hands are flung open by the burst, then vanish
        for (Hand h : this.hands) {
            FX.burst(this.level, FX.dust(0xB4B0AE, 1.6F), handPos(h, FOREARM_LEN + PALM_LEN), 12, 0.6, 0.15);
        }
        victim.invulnerableTime = 0;
        victim.hurtServer(this.level, CursedPowers.damage(this.level, MahitoKeys.BURST, caster), FleshDomain.BURST_DAMAGE);
        if (caster instanceof ServerPlayer mahito) {
            mahito.sendOverlayMessage(Component.translatable("message.jjkfruits.flesh_burst", victim.getDisplayName()).withColor(0xB8A8D0));
        }
    }

    /** Saved inside the window: the hands crumble. */
    private void escape(LivingEntity victim, LivingEntity caster, String key, int color) {
        if (victim instanceof ServerPlayer p) {
            p.sendOverlayMessage(Component.translatable(key).withColor(color));
            p.sendSystemMessage(Component.translatable(key).withColor(color));
        }
        if (caster instanceof ServerPlayer mahito) {
            mahito.sendOverlayMessage(Component.translatable("message.jjkfruits.flesh_escaped", victim.getDisplayName()).withStyle(ChatFormatting.GRAY));
        }
        Vec3 c = victim.position().add(0, victim.getBbHeight() * 0.5, 0);
        FX.explode(this.level, FX.dust(color, 1.6F), c, 40, 0.5);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.PLAYERS, 2.0F, 0.8F);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.5F, 1.2F);
        discardHands(true);
    }

    /** Remove everything this victim left behind (the domain closed, or the victim is gone). */
    void cleanup(@Nullable LivingEntity victim) {
        if (victim != null) {
            clearScale(victim);
        }
        discardHands(true);
    }

    // ---- escape checks --------------------------------------------------------------------------------------

    /** The victim cast a domain of their own during the window (its cooldown started after the seizure). */
    private boolean castOwnDomain(LivingEntity victim) {
        if (!(victim instanceof ServerPlayer p) || this.domainCooldowns.isEmpty()) {
            return false;
        }
        CursedData data = CursedData.get(p);
        for (Map.Entry<String, Long> e : this.domainCooldowns.entrySet()) {
            if (data.cooldownEnd(e.getKey()) > e.getValue()) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasInfinity(LivingEntity victim) {
        return victim instanceof ServerPlayer p && CursedData.get(p).infinity;
    }

    // ---- victim handling ------------------------------------------------------------------------------------

    private double baseY(LivingEntity victim) {
        double floor = this.domain.center.getY();
        double above = victim.getY() - floor;
        return above > 2.5 || above < -0.5 ? victim.getY() : floor;
    }

    /** During the window the ring of hands glides after the victim. */
    private void follow(LivingEntity victim) {
        Vec3 target = new Vec3(victim.getX(), baseY(victim), victim.getZ());
        Vec3 d = target.subtract(this.anchor);
        if (d.lengthSqr() < 0.0025) {
            return;
        }
        this.anchor = d.lengthSqr() > 64 ? target : this.anchor.add(d.scale(0.3));
        for (Hand h : this.hands) {
            for (Display.BlockDisplay b : h.bones) {
                if (b != null) {
                    b.setPos(this.anchor);
                }
            }
        }
    }

    /** Held in the closed hands; {@code shake} 0..1 makes it jitter. */
    private void holdVictim(LivingEntity victim, float shake) {
        RandomSource r = this.level.getRandom();
        double j = shake <= 0 ? 0.0 : 0.04 + 0.12 * shake;
        double x = this.hold.x + (r.nextDouble() - 0.5) * 2 * j;
        double z = this.hold.z + (r.nextDouble() - 0.5) * 2 * j;
        double y = this.hold.y + (shake <= 0 ? 0.0 : r.nextDouble() * j);
        victim.teleportTo(x, y, z);
        victim.setDeltaMovement(Vec3.ZERO);
        victim.hurtMarked = true;
    }

    private static void setScale(LivingEntity victim, float amount) {
        AttributeInstance inst = victim.getAttribute(Attributes.SCALE);
        if (inst != null) {
            inst.addOrUpdateTransientModifier(new AttributeModifier(TWIST_SCALE, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    static void clearScale(LivingEntity victim) {
        AttributeInstance inst = victim.getAttribute(Attributes.SCALE);
        if (inst != null) {
            inst.removeModifier(TWIST_SCALE);
        }
    }

    // ---- the hands ------------------------------------------------------------------------------------------

    private Display.BlockDisplay spawnBone(BlockState state) {
        Display.BlockDisplay d = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, this.level);
        ((BlockDisplayAccessor) d).jjkfruits$setBlockState(state);
        DisplayAccessor a = (DisplayAccessor) d;
        a.jjkfruits$setTransformationInterpolationDuration(3);
        a.jjkfruits$setPosRotInterpolationDuration(3);
        a.jjkfruits$setBrightnessOverride(LIGHT);
        d.addTag(DISPLAY_TAG);
        d.setPos(this.anchor);
        return d;
    }

    private void discardHands(boolean crumble) {
        for (Hand h : this.hands) {
            if (crumble) {
                FX.burst(this.level, FX.dust(0xB4B0AE, 1.4F), handPos(h, FOREARM_LEN + PALM_LEN * 0.5), 16, 0.6, 0.05);
                FX.burst(this.level, FX.dust(0x5E5458, 1.2F), handPos(h, FOREARM_LEN * 0.5), 10, 0.5, 0.03);
            }
            for (Display.BlockDisplay b : h.bones) {
                if (b != null && !b.isRemoved()) {
                    b.discard();
                }
            }
        }
        this.hands.clear();
    }

    /** A point on the hand's axis, {@code up} blocks above its base (ignoring the lean), for particles. */
    private Vec3 handPos(Hand h, double up) {
        return this.anchor.add(h.radial.scale(this.ring)).add(0, up * this.size, 0);
    }

    private static float smooth(float x) {
        float c = Mth.clamp(x, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    private static float rad(float deg) {
        return deg * Mth.DEG_TO_RAD;
    }

    /**
     * Pose one hand for the current tick. Local frame: +y along the hand, +z out of the palm (toward the victim),
     * +x across the palm. Curling a finger is a positive rotation about x (toward the palm).
     */
    private void pose(Hand h) {
        float t = this.t;
        float rise = smooth(t / RISE);
        float reach = smooth((t - REACH_START) / (float) (COUNTDOWN - REACH_START));
        float close = smooth((t - COUNTDOWN) / (float) SNAP);
        float burst = smooth((t - BURST) / 3.0F);
        float s = this.size * (1.0F + 0.3F * burst);

        float lean = Mth.lerp(close, 12.0F * reach, 30.0F) + h.jitterLean;
        lean = Mth.lerp(burst, lean, -40.0F);
        float wrist = Mth.lerp(close, 8.0F * reach, 15.0F);
        wrist = Mth.lerp(burst, wrist, -15.0F);

        float out = this.ring + 2.0F * burst * this.size;
        Vector3f base = new Vector3f((float) h.radial.x * out, -(HAND_HEIGHT + 0.3F) * this.size * (1.0F - rise), (float) h.radial.z * out);
        Quaternionf root = new Quaternionf().rotateY(h.yaw).rotateX(rad(lean));
        seg(h.bones[0], base, root, FOREARM_W * s, FOREARM_LEN * s, FOREARM_T * s);

        Vector3f palmO = offset(base, root, 0, FOREARM_LEN * s, 0);
        Quaternionf palmQ = new Quaternionf(root).rotateX(rad(wrist));
        seg(h.bones[1], palmO, palmQ, PALM_W * s, PALM_LEN * s, PALM_T * s);

        for (int j = 0; j < 4; j++) {
            int li = h.side > 0 ? j : 3 - j; // pinky .. index, the index finger next to the thumb
            int order = 3 - li;               // the index finger unfolds first, the pinky last
            float open = smooth((t - h.openAt - order * 2) / (float) OPEN_TICKS);
            float prox = Mth.lerp(open, 95.0F, -12.0F);
            prox = Mth.lerp(close, prox, 50.0F) + h.jitterCurl;
            prox = Mth.lerp(burst, prox, -40.0F);
            float dist = Mth.lerp(open, 105.0F, -6.0F);
            dist = Mth.lerp(close, dist, 58.0F) + h.jitterCurl;
            dist = Mth.lerp(burst, dist, -20.0F);
            float splay = (j - 1.5F) * (8.0F * open * (1.0F - 0.7F * close) + 14.0F * burst);

            Vector3f fo = offset(palmO, palmQ, FINGER_X[j] * s, PALM_LEN * s, 0);
            Quaternionf fq = new Quaternionf(palmQ).rotateZ(rad(-splay)).rotateX(rad(prox));
            seg(h.bones[2 + j * 2], fo, fq, FINGER_W * s, PROX[li] * s, FINGER_W * s);
            Vector3f to = offset(fo, fq, 0, PROX[li] * s, 0);
            Quaternionf tq = new Quaternionf(fq).rotateX(rad(dist));
            seg(h.bones[3 + j * 2], to, tq, TIP_W * s, DIST[li] * s, TIP_W * s);
        }

        // the thumb opens last
        float open = smooth((t - h.openAt - 8) / (float) OPEN_TICKS);
        float spread = Mth.lerp(open, 18.0F, 58.0F);
        spread = Mth.lerp(close, spread, 30.0F);
        spread = Mth.lerp(burst, spread, 75.0F);
        float curl = Mth.lerp(open, 70.0F, -5.0F);
        curl = Mth.lerp(close, curl, 45.0F) + h.jitterCurl * 0.5F;
        curl = Mth.lerp(burst, curl, -20.0F);
        float tipCurl = Mth.lerp(open, 60.0F, 0.0F);
        tipCurl = Mth.lerp(close, tipCurl, 40.0F);
        tipCurl = Mth.lerp(burst, tipCurl, -10.0F);
        Vector3f tho = offset(palmO, palmQ, h.side * (PALM_W * 0.5F - 0.1F) * s, 0.2F * s, 0.06F * s);
        Quaternionf thq = new Quaternionf(palmQ).rotateZ(rad(-h.side * spread)).rotateX(rad(curl));
        seg(h.bones[10], tho, thq, 0.42F * s, 0.62F * s, 0.42F * s);
        Vector3f tht = offset(tho, thq, 0, 0.62F * s, 0);
        Quaternionf thtq = new Quaternionf(thq).rotateX(rad(tipCurl));
        seg(h.bones[11], tht, thtq, 0.38F * s, 0.5F * s, 0.38F * s);
    }

    /** origin + rotation * (x, y, z) */
    private static Vector3f offset(Vector3f origin, Quaternionf q, float x, float y, float z) {
        return q.transform(new Vector3f(x, y, z)).add(origin);
    }

    /** A box of w x len x th whose bottom face centre sits at {@code o}, extending along the frame's +y. */
    private static void seg(Display.BlockDisplay d, Vector3f o, Quaternionf q, float w, float len, float th) {
        if (d == null) {
            return;
        }
        Vector3f corner = offset(o, q, -w * 0.5F, 0, -th * 0.5F);
        DisplayAccessor a = (DisplayAccessor) d;
        a.jjkfruits$setTransformation(new Transformation(corner, new Quaternionf(q), new Vector3f(w, len, th), null));
        a.jjkfruits$setTransformationInterpolationDelay(0);
    }
}
