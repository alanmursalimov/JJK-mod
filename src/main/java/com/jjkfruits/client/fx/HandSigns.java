package com.jjkfruits.client.fx;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.client.fx.HandSignModel.Moment;
import com.jjkfruits.client.fx.HandSignModel.Placed;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.network.GesturePayload;
import com.jjkfruits.network.GesturePayload.Gesture;
import com.jjkfruits.network.HandSignPayload;
import com.jjkfruits.sukuna.SukunaRegistry;
import com.jjkfruits.sukuna.boss.SukunaShadow;
import com.jjkfruits.sukuna.client.SukunaShadowRenderer;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The hand sign before a domain: the server names the caster, the arms rise ({@link HandSignModel#poseArms}, called by
 * HandSignMixin), real fingers form the sign at their ends, and the caster sees the same sign before his own eyes.
 * Arm movements of techniques ({@link Gestures}) run on the same rails.
 */
public final class HandSigns {
    /** Ticks for the arms to rise; they sink again after the sign's time is over. */
    private static final float RAISE_TICKS = 7.0F;
    private static final float LOWER_TICKS = 6.0F;
    /** The domain's opening may arrive this much later than the client's own count of the sign. */
    private static final int LATE_TICKS = 4;
    /** Ticks in which the caster's normal first person hands drop out of view. */
    private static final float HANDS_DOWN_TICKS = 2.0F;
    /** Sizes (pixels) and strengths of the layers of light around the hands, together a soft edge. */
    private static final float[] RIM_SIZE = {0.14F, 0.32F, 0.6F};
    private static final float[] RIM_ALPHA = {0.32F, 0.2F, 0.11F};

    /** Additive light that hides behind the hands but never hides anything itself. */
    private static final RenderPipeline RIM_PIPELINE = RenderPipelines.LIGHTNING.toBuilder()
        .withLocation(JJKFruits.id("pipeline/hand_sign_rim"))
        .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
        .build();
    private static final RenderType RIM = RenderType.create("jjkfruits_hand_sign_rim", RenderSetup.builder(RIM_PIPELINE).createRenderSetup());

    private static final ContextKey<Shown> KEY = new ContextKey<>(JJKFruits.id("hand_sign"));
    private static final Map<Entity, Active> ACTIVE = new HashMap<>();

    /** @param since the entity's age in ticks when the sign started */
    private record Active(@Nullable Sorcerer sign, @Nullable Gesture gesture, int since, int ticks) {
    }

    /** One entity's sign in this frame. */
    private record Shown(Moment moment, boolean slim, int color) {
    }

    private HandSigns() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterRenderPipelinesEvent.class, e -> e.registerPipeline(RIM_PIPELINE));
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, e -> {
            e.register(HandSignPayload.TYPE, (p, ctx) -> receive(p.entityId(), p.sign(), null, p.ticks()));
            e.register(GesturePayload.TYPE, (p, ctx) -> receive(p.entityId(), null, p.gesture(), p.ticks()));
        });
        VfxRenderer.addSource((shown, camera, partial) -> ACTIVE.forEach((entity, a) -> {
            if (a.gesture != null && entity instanceof LivingEntity who && !who.isRemoved()) {
                Gestures.lights(shown, who, a.gesture, who.tickCount - a.since + partial, a.ticks, camera, partial);
            }
        }));
        modBus.addListener(RegisterRenderStateModifiersEvent.class, HandSigns::registerModifiers);
        modBus.addListener(EntityRenderersEvent.AddLayers.class, HandSigns::addLayers);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            LocalPlayer player = Minecraft.getInstance().player;
            Active own = player == null ? null : ACTIVE.get(player);
            if (own != null && own.gesture != Gesture.DISK_THROW && player.tickCount - own.since >= HANDS_DOWN_TICKS) {
                raiseHands(player); // keeps the hidden hands down, so that they rise from there and don't pop up first
            }
            ACTIVE.entrySet().removeIf(s -> isOver(s.getKey(), s.getValue()));
        });
        NeoForge.EVENT_BUS.addListener(RenderHandEvent.class, HandSigns::renderFirstPerson);
        SignCamera.init();
        DomainCard.init(modBus);
    }

    // ---- which signs there are --------------------------------------------------------------------------------------

    private static void receive(int entityId, @Nullable Sorcerer sign, @Nullable Gesture gesture, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        Entity entity = mc.level == null ? null : mc.level.getEntity(entityId);
        if (entity == null) {
            return;
        }
        if (ticks > 0) {
            ACTIVE.put(entity, new Active(sign, gesture, entity.tickCount, ticks));
        } else if (ACTIVE.remove(entity) != null) {
            raiseHands(entity);
        }
    }

    /** How far this entity's sign is, 0..1. 0: none, broken, or over for longer than the network may lag behind. */
    static float forming(Entity entity) {
        Active sign = ACTIVE.get(entity);
        float age = sign == null ? 0 : entity.tickCount - sign.since;
        return sign == null || sign.sign == null || age > sign.ticks + LATE_TICKS ? 0 : Math.min(1, age / sign.ticks);
    }

    private static boolean isOver(Entity entity, Active sign) {
        boolean gone = entity.isRemoved() || entity.level() != Minecraft.getInstance().level;
        if (!gone && entity.tickCount - sign.since < sign.ticks + LOWER_TICKS) {
            return false;
        }
        raiseHands(entity);
        return true;
    }

    /** After the caster's own sign the normal first person hands come up from below, as after switching items. */
    private static void raiseHands(Entity entity) {
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player) {
            ItemInHandRenderer hands = mc.gameRenderer.itemInHandRenderer;
            hands.itemUsed(InteractionHand.MAIN_HAND);
            hands.itemUsed(InteractionHand.OFF_HAND);
        }
    }

    /** The state of a sign {@code age} ticks after its start. */
    static Moment moment(Sorcerer sign, float age, int ticks) {
        float lower = 1 - ease((age - ticks) / LOWER_TICKS);
        float fall = 1 - Mth.clamp((age - RAISE_TICKS - 2) / 2.5F, 0, 1);
        float tension = ease((age - RAISE_TICKS) / Math.max(1, ticks - RAISE_TICKS)) * lower;
        return new Moment(HandSignShape.of(sign), ease(age / RAISE_TICKS) * lower, ease((age - 3) / RAISE_TICKS) * lower,
            (float) Math.sqrt(fall), Mth.sin(age * 2.6F) * (0.03F + 0.07F * tension));
    }

    private static float ease(float t) {
        return (float) Mth.smoothstep(Mth.clamp(t, 0, 1));
    }

    /** The character's color at full brightness: this is light, and some of the colors are dark. */
    static int light(int c, float strength) {
        float full = 1.0F / Math.max(ARGB.red(c), Math.max(ARGB.green(c), ARGB.blue(c)));
        return ARGB.colorFromFloat(strength, ARGB.red(c) * full, ARGB.green(c) * full, ARGB.blue(c) * full);
    }

    private static @Nullable Shown shown(Entity entity, float partialTick, boolean slim) {
        Active sign = ACTIVE.get(entity);
        if (sign == null) {
            return null;
        }
        float age = entity.tickCount - sign.since + partialTick;
        if (sign.gesture != null) {
            Moment move = Gestures.onBody(sign.gesture, age, sign.ticks, (LivingEntity) entity, partialTick);
            return new Shown(move, slim, light(Gestures.color(sign.gesture), move.close() * 0.8F));
        }
        Moment moment = moment(sign.sign, age, sign.ticks);
        // the light swells until the domain opens
        float swell = 0.5F + 0.5F * Mth.clamp(age / sign.ticks, 0, 1);
        return new Shown(moment, slim, light(sign.sign.color, moment.close() * swell * (0.9F + 0.1F * Mth.sin(age * 0.9F))));
    }

    // ---- third person ----------------------------------------------------------------------------------------------

    private static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                extract(avatar, state, state.skin.model() == PlayerModelType.SLIM);
            }
        });
        event.registerEntityModifier(SukunaShadowRenderer.class, (shadow, state) -> {
            extract(shadow, state, false);
            if (state.getRenderData(KEY) != null) {
                state.attackState = SukunaShadow.IDLE; // its attack poses would move the arms again
            }
        });
    }

    private static void extract(Entity entity, HumanoidRenderState state, boolean slim) {
        Shown shown = shown(entity, state.partialTick, slim);
        if (shown != null) {
            state.setRenderData(KEY, shown);
            state.rightHandItemState.clear();
            state.leftHandItemState.clear();
        }
    }

    /** This entity forms a sign or makes a gesture. */
    static boolean isBusy(Entity entity) {
        return ACTIVE.containsKey(entity);
    }

    /** The same for the state of one frame. */
    public static boolean isPosing(HumanoidRenderState state) {
        return state.getRenderData(KEY) != null;
    }

    /** At the end of {@link HumanoidModel#setupAnim}: also moves armor sleeves, whose models use the same state. */
    public static void pose(HumanoidModel<?> model, HumanoidRenderState state) {
        Shown shown = state.getRenderData(KEY);
        if (shown != null) {
            HandSignModel.poseArms(model.rightArm, model.leftArm, shown.moment, shown.slim);
        }
    }

    private static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerModelType type : event.getSkins()) {
            AvatarRenderer<AbstractClientPlayer> renderer = event.getPlayerRenderer(type);
            if (renderer != null) {
                renderer.addLayer(new Layer<>(renderer, renderer::getTextureLocation));
            }
        }
        SukunaShadowRenderer shadow = event.getRenderer(SukunaRegistry.SUKUNA_SHADOW.get());
        if (shadow != null) {
            shadow.addLayer(new Layer<>(shadow, shadow::getTextureLocation));
        }
    }

    private static final class Layer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {
        private final Function<S, Identifier> skin;

        Layer(RenderLayerParent<S, M> parent, Function<S, Identifier> skin) {
            super(parent);
            this.skin = skin;
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
            Shown shown = state.getRenderData(KEY);
            if (shown == null || state.isInvisible) {
                return;
            }
            M model = getParentModel();
            int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
            submitHand(poseStack, collector, HandSignModel.onArm(model.rightArm, true, shown.moment, shown.slim), shown, this.skin.apply(state), light, overlay);
            submitHand(poseStack, collector, HandSignModel.onArm(model.leftArm, false, shown.moment, shown.slim), shown, this.skin.apply(state), light, overlay);
        }
    }

    private static void submitHand(PoseStack poseStack, SubmitNodeCollector collector, @Nullable Placed at, Shown shown, Identifier skin, int light, int overlay) {
        if (at == null) {
            return;
        }
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(skin), (pose, buffer) -> {
            HandSignModel.drawHand(pose, buffer, at, shown.moment, false, light, overlay);
            HandSignModel.drawHand(pose, buffer, at, shown.moment, true, light, overlay);
        });
        collector.order(1).submitCustomGeometry(poseStack, RIM, (pose, buffer) -> rim(pose, buffer, at, shown.moment, shown.color));
    }

    static void rim(PoseStack.Pose pose, VertexConsumer buffer, Placed at, Moment moment, int color) {
        for (int i = 0; i < RIM_SIZE.length; i++) {
            HandSignModel.drawRim(pose, buffer, at, moment, RIM_SIZE[i], ARGB.multiplyAlpha(color, RIM_ALPHA[i]));
        }
    }

    // ---- first person ----------------------------------------------------------------------------------------------

    private static void renderFirstPerson(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        boolean slim = player.getSkin().model() == PlayerModelType.SLIM;
        Shown shown = shown(player, event.getPartialTick(), slim);
        if (shown == null) {
            return;
        }
        PoseStack poseStack = event.getPoseStack();
        Active active = ACTIVE.get(player);
        float age = player.tickCount - active.since + event.getPartialTick();
        if (age < HANDS_DOWN_TICKS && active.gesture != Gesture.DISK_THROW) {
            if (event.getHand() == InteractionHand.MAIN_HAND) {
                poseStack.translate(0, -0.3F * age, 0); // stays on the stack for the off hand
            }
            return;
        }
        event.setCanceled(true);
        // While a bow or crossbow is drawn in the off hand, vanilla only draws that hand.
        boolean offOnly = player.isUsingItem() && player.getUsedItemHand() == InteractionHand.OFF_HAND
            && (player.getUseItem().is(Items.BOW) || player.getUseItem().is(Items.CROSSBOW));
        if (event.getHand() != (offOnly ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND) || player.isInvisible()) {
            return;
        }
        Identifier skin = player.getSkin().body().texturePath();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        int light = event.getPackedLight();
        poseStack.pushPose();
        poseStack.scale(-1, -1, 1); // the axes of entity models
        for (boolean isRight : new boolean[] {true, false}) {
            Placed at = active.gesture != null ? Gestures.inView(active.gesture, isRight, age, active.ticks, shown.moment) : HandSignModel.inView(isRight, shown.moment);
            if (at != null) {
                boolean sleeve = player.isModelPartShown(isRight ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE);
                collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(skin),
                    (pose, buffer) -> HandSignModel.drawArm(pose, buffer, at, slim, sleeve, light, OverlayTexture.NO_OVERLAY));
                submitHand(poseStack, collector, at, shown, skin, light, OverlayTexture.NO_OVERLAY);
            }
        }
        poseStack.popPose();
    }
}
