package com.jjkfruits.summons.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.summons.SummonEntities;
import com.jjkfruits.summons.entity.MaxElephant;
import com.jjkfruits.summons.entity.RoundDeer;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-side setup for the summons (entity renderers, models). Called from JJKClient. */
public final class SummonsClient {
    private SummonsClient() {
    }

    private static Identifier tex(String name) {
        return JJKFruits.id("textures/entity/" + name + ".png");
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class, e -> {
            e.registerLayerDefinition(MahoragaModel.LAYER, MahoragaModel::createBodyLayer);
            e.registerLayerDefinition(RikaModel.LAYER, RikaModel::createBodyLayer);
            e.registerLayerDefinition(ElephantModel.LAYER, ElephantModel::createBodyLayer);
            e.registerLayerDefinition(DeerModel.LAYER, DeerModel::createBodyLayer);
            e.registerLayerDefinition(NueModel.LAYER, NueModel::createBodyLayer);
        });
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(SummonEntities.DIVINE_DOG.get(), SimpleSummonRenderers.Dog::new);
            e.registerEntityRenderer(SummonEntities.NUE.get(), NueRenderer::new);
            e.registerEntityRenderer(SummonEntities.TOAD.get(), SimpleSummonRenderers.ToadR::new);
            e.registerEntityRenderer(SummonEntities.TRANSFIGURED_HUMAN.get(), SimpleSummonRenderers.Human::new);
            e.registerEntityRenderer(SummonEntities.MAHORAGA_ENTITY.get(), MahoragaRenderer::new);
            e.registerEntityRenderer(SummonEntities.RIKA.get(), RikaRenderer::new);
            e.registerEntityRenderer(SummonEntities.MAX_ELEPHANT.get(),
                ctx -> new BeastRenderer<MaxElephant, ElephantModel>(ctx, new ElephantModel(ctx.bakeLayer(ElephantModel.LAYER)), 1.0F,
                    tex("summons_elephant"), MaxElephant::getState));
            e.registerEntityRenderer(SummonEntities.ROUND_DEER.get(),
                ctx -> new BeastRenderer<RoundDeer, DeerModel>(ctx, new DeerModel(ctx.bakeLayer(DeerModel.LAYER)), 0.5F,
                    tex("summons_deer"), d -> 0));
        });
    }
}
