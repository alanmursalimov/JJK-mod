package com.jjkfruits.chars.hakari.client;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.chars.hakari.IdleDeathGamble;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.registry.ModAttachments;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Hakari's jackpot dance (the hip-swaying, hand-waving dance from the anime): while the synced
 * {@link IdleDeathGamble#DANCE_VAR} runs, the player model hops on the beat, twists its hips, steps and kicks, waves
 * both arms over its head and then throws alternating disco points. Applied after the vanilla pose by
 * {@code HakariDanceMixin}; the dancer's own camera swings to the front view for the length of the dance.
 */
public final class HakariDance {
    public static final ContextKey<HakariDance> KEY = new ContextKey<>(JJKFruits.id("hakari_dance"));

    /** Beat: radians per tick (about 130 bpm). */
    private static final float BEAT = 0.68F;

    /** Ticks since the dance started. */
    final float elapsed;

    private HakariDance(float elapsed) {
        this.elapsed = elapsed;
    }

    /** Render data for this player, or null when it is not dancing. */
    static @Nullable HakariDance of(Entity entity, float partialTick) {
        if (!(entity instanceof Player player)) {
            return null;
        }
        CursedData data = player.getExistingDataOrNull(ModAttachments.CURSED.get());
        if (data == null) {
            return null;
        }
        double end = data.getVar(IdleDeathGamble.DANCE_VAR, -1.0);
        long now = player.level().getGameTime();
        if (end <= now) {
            return null;
        }
        float elapsed = Mth.clamp((float) (IdleDeathGamble.DANCE_TICKS - (end - now)) + partialTick, 0.0F, IdleDeathGamble.DANCE_TICKS);
        return new HakariDance(elapsed);
    }

    static void setRenderData(Entity avatar, AvatarRenderState state) {
        state.setRenderData(KEY, of(avatar, state.partialTick));
    }

    /** Called at the end of {@link HumanoidModel#setupAnim} (players and their armor). */
    public static void pose(HumanoidModel<?> model, HumanoidRenderState state) {
        HakariDance dance = state.getRenderData(KEY);
        if (dance == null) {
            return;
        }
        float a = state.ageInTicks;
        float e = dance.elapsed;
        float s = Mth.sin(a * BEAT);
        // ease in over the first few ticks so it does not snap
        float k = Mth.clamp(e / 4.0F, 0.0F, 1.0F);

        // hop on every beat
        float hop = -Math.abs(Mth.sin(a * BEAT)) * 1.6F * k;
        model.head.y += hop;
        model.body.y += hop;
        model.rightArm.y += hop;
        model.leftArm.y += hop;
        model.rightLeg.y += hop;
        model.leftLeg.y += hop;

        // hips and shoulders twist with the beat (arms follow the shoulders like the vanilla swing does)
        float twist = s * 0.35F * k;
        model.body.yRot = twist;
        model.rightArm.z = Mth.sin(twist) * 5.0F;
        model.rightArm.x = -Mth.cos(twist) * 5.0F;
        model.leftArm.z = -Mth.sin(twist) * 5.0F;
        model.leftArm.x = Mth.cos(twist) * 5.0F;

        // head bobs and sways
        model.head.zRot = s * 0.22F * k;
        model.head.xRot = Mth.lerp(k, model.head.xRot, Mth.sin(a * BEAT * 2.0F) * 0.15F);
        model.head.yRot = Mth.lerp(k, model.head.yRot, -twist * 0.5F);

        // legs step and kick out to the side
        model.rightLeg.xRot = s * 0.55F * k;
        model.leftLeg.xRot = -s * 0.55F * k;
        model.rightLeg.zRot = (0.08F + Math.max(0.0F, s) * 0.3F) * k;
        model.leftLeg.zRot = -(0.08F + Math.max(0.0F, -s) * 0.3F) * k;
        model.rightLeg.yRot = 0.0F;
        model.leftLeg.yRot = 0.0F;

        float rx;
        float rz;
        float lx;
        float lz;
        if (e < 20.0F || e >= 40.0F) {
            // both hands up, waving side to side together
            float wave = Mth.sin(a * BEAT) * 0.5F;
            rx = -2.75F;
            rz = 0.35F + wave;
            lx = -2.75F;
            lz = -0.35F + wave;
        } else {
            // disco: right hand points up, then the left, on alternate beats
            float p = Mth.sin(a * BEAT * 0.5F);
            float up = Math.max(0.0F, p);
            float down = Math.max(0.0F, -p);
            rx = -0.9F - 1.9F * up;
            rz = 0.25F + 0.7F * up;
            lx = -0.9F - 1.9F * down;
            lz = -0.25F - 0.7F * down;
        }
        model.rightArm.xRot = Mth.lerp(k, model.rightArm.xRot, rx);
        model.rightArm.zRot = Mth.lerp(k, model.rightArm.zRot, rz);
        model.rightArm.yRot = twist;
        model.leftArm.xRot = Mth.lerp(k, model.leftArm.xRot, lx);
        model.leftArm.zRot = Mth.lerp(k, model.leftArm.zRot, lz);
        model.leftArm.yRot = twist;
    }

    // ---- the dancer's camera ----------------------------------------------------------------------------------

    private static @Nullable CameraType savedCamera;

    /** Client tick: show the dancer his own dance from the front, then put the camera back. */
    static void tickCamera() {
        Minecraft mc = Minecraft.getInstance();
        boolean dancing = mc.player != null && of(mc.player, 0.0F) != null;
        if (dancing && savedCamera == null) {
            savedCamera = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        } else if (!dancing && savedCamera != null) {
            if (mc.player != null) {
                mc.options.setCameraType(savedCamera);
            }
            savedCamera = null;
        }
    }
}
