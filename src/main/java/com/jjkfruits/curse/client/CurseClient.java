package com.jjkfruits.curse.client;

import com.jjkfruits.curse.CurseContent;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only setup of the cursed spirits (called from JJKClient, client dist only). */
public final class CurseClient {
    private CurseClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class, e -> {
            e.registerLayerDefinition(MumblerModel.LAYER, MumblerModel::createBodyLayer);
            e.registerLayerDefinition(StairlingModel.LAYER, StairlingModel::createBodyLayer);
            e.registerLayerDefinition(LampwickModel.LAYER, LampwickModel::createBodyLayer);
            e.registerLayerDefinition(CurseSpitRenderer.LAYER, CurseSpitRenderer::createLayer);
        });
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(CurseContent.MUMBLER.get(),
                c -> new CurseRenderer<>(c, "mumbler", new MumblerModel(c.bakeLayer(MumblerModel.LAYER)), 0.7F, MumblerModel::glow));
            e.registerEntityRenderer(CurseContent.STAIRLING.get(),
                c -> new CurseRenderer<>(c, "stairling", new StairlingModel(c.bakeLayer(StairlingModel.LAYER)), 0.7F, StairlingModel::glow));
            e.registerEntityRenderer(CurseContent.LAMPWICK.get(),
                c -> new CurseRenderer<>(c, "lampwick", new LampwickModel(c.bakeLayer(LampwickModel.LAYER)), 0.5F, LampwickModel::glow));
            e.registerEntityRenderer(CurseContent.CURSE_SPIT.get(), CurseSpitRenderer::new);
        });
    }
}
