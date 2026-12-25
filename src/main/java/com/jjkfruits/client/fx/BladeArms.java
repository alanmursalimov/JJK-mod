package com.jjkfruits.client.fx;

import java.util.HashMap;
import java.util.Map;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.chars.mahito.MahitoKeys;
import com.jjkfruits.client.fx.HandSignModel.Placed;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Self-Transfiguration: from the elbow on both arms are long blades of flesh and bone, for others and before his own eyes.
 * They grow out when the technique is switched on, and go back while he uses an item or forms a hand sign: that takes hands.
 */
public final class BladeArms {
    private static final Identifier TEXTURE = JJKFruits.id("textures/entity/mahito_blade.png");
    private static final int GROW_TICKS = 6;
    /** What is left of the arm. */
    private static final float ARM = 0.55F;
    private static final float LENGTH = 23.0F;
    private static final int SECTIONS = 12;
    /** How far the arms are raised at rest. */
    private static final float READY = -0.95F;

    private static final ContextKey<Float> KEY = new ContextKey<>(JJKFruits.id("blade_arms"));
    private static final Map<Player, Integer> GROWN = new HashMap<>();

    private BladeArms() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterRenderStateModifiersEvent.class, e -> e.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                float grown = avatar instanceof Player player && !HandSigns.isBusy(avatar) ? grown(player, state.partialTick) : 0;
                if (grown > 0) {
                    state.setRenderData(KEY, grown);
                    state.rightHandItemState.clear();
                    state.leftHandItemState.clear();
                }
            }
        }));
        modBus.addListener(EntityRenderersEvent.AddLayers.class, e -> {
            for (PlayerModelType type : e.getSkins()) {
                AvatarRenderer<AbstractClientPlayer> renderer = e.getPlayerRenderer(type);
                if (renderer != null) {
                    renderer.addLayer(new Layer(renderer));
                }
            }
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(RenderHandEvent.class, BladeArms::renderFirstPerson);
    }

    private static void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        GROWN.keySet().removeIf(p -> p.isRemoved() || p.level() != level);
        if (level == null || Minecraft.getInstance().isPaused()) {
            return;
        }
        for (Player player : level.players()) {
            int before = GROWN.getOrDefault(player, 0);
            int now = Mth.clamp(before + (hasBlades(player) ? 1 : -1), 0, GROW_TICKS);
            if (now > 0) {
                GROWN.put(player, now);
            } else if (before > 0) {
                GROWN.remove(player);
            }
        }
    }

    private static boolean hasBlades(Player player) {
        CursedData data = CursedData.get(player);
        return data.has(Sorcerer.MAHITO) && data.getVar(MahitoKeys.BLADE, 0) > 0 && !player.isUsingItem() && !player.isSpectator();
    }

    private static float grown(Player player, float partial) {
        int ticks = GROWN.getOrDefault(player, 0);
        if (ticks == 0) {
            return 0;
        }
        return ease((ticks + (hasBlades(player) ? partial : -partial)) / GROW_TICKS);
    }

    private static float ease(float t) {
        return (float) Mth.smoothstep(Mth.clamp(t, 0, 1));
    }

    // ---- third person ----------------------------------------------------------------------------------------------

    /** At the end of {@link HumanoidModel#setupAnim}, also for armor sleeves. */
    public static void pose(HumanoidModel<?> model, HumanoidRenderState state) {
        Float grown = state.getRenderData(KEY);
        if (grown == null) {
            return;
        }
        boolean stands = state.swimAmount <= 0 && !state.isFallFlying;
        poseArm(model.rightArm, true, grown, stands, state.attackArm == HumanoidArm.RIGHT ? state.attackTime : 0);
        poseArm(model.leftArm, false, grown, stands, state.attackArm == HumanoidArm.LEFT ? state.attackTime : 0);
    }

    /** @param stands else the arms keep their swimming or gliding movement */
    static void poseArm(ModelPart arm, boolean isRight, float grown, boolean stands, float attack) {
        arm.yScale = Mth.lerp(grown, 1.0F, ARM);
        if (!stands) {
            return;
        }
        float side = isRight ? 1 : -1;
        // hanging straight down the blades would stick in the ground
        float x = READY + 0.3F * Mth.clamp(arm.xRot, -1.2F, 1.2F);
        float y = side * 0.12F;
        float z = side * 0.34F;
        if (attack > 0) {
            x = READY + slash(attack, -1.7F, 0.5F);
            y = side * slash(attack, 0.35F, -0.75F);
            z = side * slash(attack, 0.3F, -0.1F);
        }
        arm.xRot = Mth.lerp(grown, arm.xRot, x);
        arm.yRot = Mth.lerp(grown, arm.yRot, y);
        arm.zRot = Mth.lerp(grown, arm.zRot, z);
    }

    /** One blow: 0 at the beginning, back to {@code up}, fast through to {@code down}, and home again. */
    private static float slash(float t, float up, float down) {
        if (t < 0.25F) {
            return up * ease(t / 0.25F);
        }
        return t < 0.6F ? Mth.lerp(ease((t - 0.25F) / 0.35F), up, down) : down * (1 - ease((t - 0.6F) / 0.4F));
    }

    /** From the shoulder joint to the blade's root, for an arm that {@link #poseArm} has posed. */
    static void toBlade(PoseStack poseStack, ModelPart arm, boolean isRight, boolean slim) {
        poseStack.translate(arm.x / 16, arm.y / 16, arm.z / 16);
        poseStack.mulPose(new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot));
        poseStack.translate((slim ? 0.5F : 1.0F) * (isRight ? -1 : 1) / 16, 10 * arm.yScale / 16, 0);
    }

    private static final class Layer extends RenderLayer<AvatarRenderState, PlayerModel> {
        Layer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
            Float grown = state.getRenderData(KEY);
            if (grown == null || state.isInvisible) {
                return;
            }
            boolean slim = state.skin.model() == PlayerModelType.SLIM;
            int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
            for (boolean isRight : new boolean[] {true, false}) {
                poseStack.pushPose();
                toBlade(poseStack, isRight ? getParentModel().rightArm : getParentModel().leftArm, isRight, slim);
                submitBlade(poseStack, collector, grown, light, overlay);
                poseStack.popPose();
            }
        }
    }

    // ---- first person ----------------------------------------------------------------------------------------------

    private static void renderFirstPerson(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        float grown = grown(player, event.getPartialTick());
        if (grown <= 0) {
            return;
        }
        event.setCanceled(true);
        if (player.isInvisible()) {
            return;
        }
        boolean isRight = (event.getHand() == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT);
        boolean slim = player.getSkin().model() == PlayerModelType.SLIM;
        boolean sleeve = player.isModelPartShown(isRight ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE);
        Placed at = inView(isRight, event.getSwingProgress());
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.scale(-1, -1, 1); // the axes of entity models
        event.getSubmitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(player.getSkin().body().texturePath()),
            (pose, buffer) -> HandSignModel.drawArm(pose, buffer, at, slim, sleeve, event.getPackedLight(), OverlayTexture.NO_OVERLAY));
        toBlade(poseStack, at);
        submitBlade(poseStack, event.getSubmitNodeCollector(), grown, event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    /** The arm in front of the eyes, turned around an elbow below the view. */
    static Placed inView(boolean isRight, float attack) {
        float side = isRight ? 1 : -1;
        float pitch = -24 + slash(attack, -34, 40);
        float yaw = side * (-9 + slash(attack, 24, -38));
        // forward, the edge down and a little outwards, so that the flat of the blade can be seen
        Quaternionf turn = new Quaternionf().rotationY(yaw * Mth.DEG_TO_RAD).rotateX((pitch - 90) * Mth.DEG_TO_RAD).rotateY(side * -68 * Mth.DEG_TO_RAD);
        Vector3f wrist = new Vector3f(0, 9, 0).rotate(turn).add(-side * 9.0F, 10.0F, -5);
        return new Placed(isRight, wrist, turn, turn);
    }

    static void toBlade(PoseStack poseStack, Placed at) {
        poseStack.translate(at.wrist().x / 16, at.wrist().y / 16, at.wrist().z / 16);
        poseStack.mulPose(at.arm());
        poseStack.translate(0, -1.5F / 16, 0);
        poseStack.scale(0.85F, 0.85F, 0.85F);
    }

    // ---- drawing ----------------------------------------------------------------------------------------------------

    private static void submitBlade(PoseStack poseStack, SubmitNodeCollector collector, float grown, int light, int overlay) {
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEXTURE), (pose, buffer) -> drawBlade(pose, buffer, grown, light, overlay));
    }

    /**
     * A blade along +y with its edge towards +z, in pixels, rooted in the end of the arm at the origin. The texture runs
     * from the back (left) to the edge (right) and from the root (top) to the tip.
     */
    static void drawBlade(PoseStack.Pose pose, VertexConsumer buffer, float grown, int light, int overlay) {
        Vector3f[] before = null;
        float vBefore = 0;
        for (int i = 0; i <= SECTIONS; i++) {
            float t = (float) i / SECTIONS;
            Vector3f[] now = section(t, grown);
            if (before != null) {
                for (int k = 0; k < 4; k++) {
                    int next = (k + 1) % 4;
                    quad(pose, buffer, before[k], before[next], now[next], now[k], U[k], U[next], vBefore, t, light, overlay);
                }
            }
            before = now;
            vBefore = t;
        }
    }

    /** Where back, flat, edge and the other flat lie on the texture. */
    private static final float[] U = {0.02F, 0.42F, 0.98F, 0.42F};

    /** The four corners of the blade at {@code t} of its length: back, right flat, edge, left flat. */
    private static Vector3f[] section(float t, float grown) {
        float y = -2.0F + (LENGTH + 2.0F) * t * grown;
        float swell = (float) Math.exp(-Mth.square((t - 0.1F) / 0.1F)); // the flesh bulges where it leaves the arm
        float narrow = 1 - (float) Math.pow(t, 2.6);
        float back = -1.9F * narrow - 0.7F * swell + 3.4F * t * t;
        float edge = (1.6F + 3.2F * ease(t / 0.35F)) * narrow + 3.4F * t * t + 0.5F * swell;
        float thick = (1.9F * (1 - ease(t / 0.3F)) + 0.85F * narrow + 0.5F * swell) * (1 - 0.15F * t) + 0.02F;
        float flat = Mth.lerp(0.36F, back, edge);
        return new Vector3f[] {new Vector3f(0, y, back), new Vector3f(-thick, y, flat), new Vector3f(0, y, edge), new Vector3f(thick, y, flat)};
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vector3f a, Vector3f b, Vector3f c, Vector3f d,
        float u0, float u1, float v0, float v1, int light, int overlay) {
        Vector3f normal = new Vector3f(c).sub(a).cross(new Vector3f(d).sub(b));
        if (normal.lengthSquared() < 1.0E-8F) {
            return;
        }
        normal.normalize();
        Vector3f middle = new Vector3f(a).add(c).mul(0.5F);
        if (normal.x * middle.x < 0) { // always outwards
            normal.negate();
        }
        vertex(pose, buffer, a, u0, v0, normal, light, overlay);
        vertex(pose, buffer, b, u1, v0, normal, light, overlay);
        vertex(pose, buffer, c, u1, v1, normal, light, overlay);
        vertex(pose, buffer, d, u0, v1, normal, light, overlay);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float u, float v, Vector3f normal, int light, int overlay) {
        buffer.addVertex(pose, at.x / 16, at.y / 16, at.z / 16).setColor(-1).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, normal.x, normal.y, normal.z);
    }
}
