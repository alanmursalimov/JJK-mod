package com.jjkfruits.chars.higuruma.client;

import com.jjkfruits.chars.higuruma.HigurumaContent;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-side setup for Higuruma (renderers, client payload handlers). Called from JJKClient. */
public final class HigurumaClient {
    private HigurumaClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class, e -> {
            e.registerLayerDefinition(JudgemanModel.LAYER, JudgemanModel::createBodyLayer);
            e.registerLayerDefinition(GavelSmashModel.LAYER, GavelSmashModel::createLayer);
        });
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(HigurumaContent.JUDGEMAN.get(), JudgemanRenderer::new);
            e.registerEntityRenderer(HigurumaContent.GAVEL_SMASH.get(), GavelSmashRenderer::new);
        });
    }
}
