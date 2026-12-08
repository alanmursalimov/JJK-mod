package com.jjkfruits.summons.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.summons.entity.DivineDog;
import com.jjkfruits.summons.entity.Nue;
import com.jjkfruits.summons.entity.Toad;
import com.jjkfruits.summons.entity.TransfiguredHuman;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.model.animal.frog.FrogModel;
import net.minecraft.client.model.animal.wolf.AdultWolfModel;
import net.minecraft.client.model.animal.wolf.WolfModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.monster.phantom.PhantomModel;
import net.minecraft.client.model.monster.zombie.ZombieModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.FrogRenderState;
import net.minecraft.client.renderer.entity.state.PhantomRenderState;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Summons that reuse a vanilla model with a re-textured skin: dogs (wolf), Nue (phantom), Toad (frog), transfigured human (zombie). */
public final class SimpleSummonRenderers {
    private SimpleSummonRenderers() {
    }

    private static Identifier tex(String name) {
        return JJKFruits.id("textures/entity/" + name + ".png");
    }

    public static class Dog extends MobRenderer<DivineDog, WolfRenderState, WolfModel> {
        private static final Identifier WHITE = tex("summons_dog_white");
        private static final Identifier BLACK = tex("summons_dog_black");
        private static final Identifier WHITE_POWERED = tex("summons_dog_white_powered");
        private static final Identifier BLACK_POWERED = tex("summons_dog_black_powered");

        public Dog(EntityRendererProvider.Context context) {
            super(context, new AdultWolfModel(context.bakeLayer(ModelLayers.WOLF)), 0.5F);
        }

        @Override
        public WolfRenderState createRenderState() {
            return new WolfRenderState();
        }

        @Override
        public void extractRenderState(DivineDog entity, WolfRenderState state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            state.isAngry = entity.isHunting();
            state.isSitting = false;
            state.tailAngle = entity.isHunting() ? 0.9F : 0.5F;
            boolean powered = entity.isPowered();
            state.texture = entity.getVariant() == 0 ? (powered ? WHITE_POWERED : WHITE) : (powered ? BLACK_POWERED : BLACK);
        }

        @Override
        public Identifier getTextureLocation(WolfRenderState state) {
            return state.texture;
        }
    }

    public static class NueR extends MobRenderer<Nue, PhantomRenderState, PhantomModel> {
        private static final Identifier TEXTURE = tex("summons_nue");
        private static final RenderType GLOW = RenderTypes.eyes(tex("summons_nue_glow"));

        public NueR(EntityRendererProvider.Context context) {
            super(context, new PhantomModel(context.bakeLayer(ModelLayers.PHANTOM)), 0.9F);
            this.addLayer(new EyesLayer<PhantomRenderState, PhantomModel>(this) {
                @Override
                public RenderType renderType() {
                    return GLOW;
                }
            });
        }

        @Override
        public PhantomRenderState createRenderState() {
            return new PhantomRenderState();
        }

        @Override
        public void extractRenderState(Nue entity, PhantomRenderState state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            state.flapTime = entity.getId() * 3 + state.ageInTicks;
            state.size = 0;
        }

        @Override
        protected void scale(PhantomRenderState state, PoseStack poseStack) {
            poseStack.scale(1.0F, 1.0F, 1.0F);
            poseStack.translate(0.0F, 1.3125F, 0.1875F);
        }

        @Override
        protected void setupRotations(PhantomRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
            super.setupRotations(state, poseStack, bodyRot, entityScale);
            poseStack.mulPose(Axis.XP.rotationDegrees(state.xRot));
        }

        @Override
        public Identifier getTextureLocation(PhantomRenderState state) {
            return TEXTURE;
        }
    }

    public static class ToadR extends MobRenderer<Toad, FrogRenderState, FrogModel> {
        private static final Identifier TEXTURE = tex("summons_toad");

        public ToadR(EntityRendererProvider.Context context) {
            super(context, new FrogModel(context.bakeLayer(ModelLayers.FROG)), 0.4F);
        }

        @Override
        public FrogRenderState createRenderState() {
            return new FrogRenderState();
        }

        @Override
        public void extractRenderState(Toad entity, FrogRenderState state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            state.isSwimming = entity.isInWater();
            state.tongueAnimationState.copyFrom(entity.tongueAnimationState);
        }

        @Override
        public Identifier getTextureLocation(FrogRenderState state) {
            return TEXTURE;
        }
    }

    public static class Human extends HumanoidMobRenderer<TransfiguredHuman, ZombieRenderState, ZombieModel<ZombieRenderState>> {
        private static final Identifier TEXTURE = tex("summons_transfigured_human");

        public Human(EntityRendererProvider.Context context) {
            super(context, new ZombieModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5F);
        }

        @Override
        public ZombieRenderState createRenderState() {
            return new ZombieRenderState();
        }

        @Override
        public void extractRenderState(TransfiguredHuman entity, ZombieRenderState state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            state.isAggressive = entity.isAggressive();
        }

        @Override
        public Identifier getTextureLocation(ZombieRenderState state) {
            return TEXTURE;
        }
    }
}
