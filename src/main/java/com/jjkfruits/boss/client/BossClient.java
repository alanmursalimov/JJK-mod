package com.jjkfruits.boss.client;

import com.jjkfruits.boss.BossContent;
import com.jjkfruits.boss.Nui;
import com.jjkfruits.boss.NuiDecoy;
import com.jjkfruits.boss.Role;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only setup of the two talking special grades and of everybody in the tales (called from JJKClient, client dist only). */
public final class BossClient {
    /** The model is a little taller than her hit box. */
    private static final float NUI_SIZE = 0.92F;

    private BossClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class, e -> {
            e.registerLayerDefinition(SuzugamaModel.LAYER, SuzugamaModel::createBodyLayer);
            e.registerLayerDefinition(NuiModel.LAYER, NuiModel::createBodyLayer);
            e.registerLayerDefinition(EmberRenderer.LAYER, EmberRenderer::createLayer);
            e.registerLayerDefinition(NeedleRenderer.LAYER, NeedleRenderer::createLayer);
            for (Role role : Role.values()) {
                e.registerLayerDefinition(DuelistRenderer.layer(role), () -> DuelistMesh.create(role));
            }
        });
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(BossContent.SUZUGAMA.get(), SuzugamaRenderer::new);
            e.registerEntityRenderer(BossContent.NUI.get(),
                c -> new BossRenderer<Nui>(c, new NuiModel(c.bakeLayer(NuiModel.LAYER), true), 0.6F, NUI_SIZE, s -> "nui", NuiModel::glow));
            e.registerEntityRenderer(BossContent.NUI_DECOY.get(),
                c -> new BossRenderer<NuiDecoy>(c, new NuiModel(c.bakeLayer(NuiModel.LAYER), false), 0.6F, NUI_SIZE, s -> "nui_decoy", s -> 0.0));
            e.registerEntityRenderer(BossContent.EMBER.get(), EmberRenderer::new);
            e.registerEntityRenderer(BossContent.NUI_NEEDLE.get(), NeedleRenderer::new);
            e.registerEntityRenderer(BossContent.NUI_THREAD.get(), ThreadRenderer::new);
            e.registerEntityRenderer(BossContent.DUELIST.get(), DuelistRenderer::new);
        });
    }
}
