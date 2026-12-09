package com.jjkfruits.guardian.client;

import com.jjkfruits.guardian.GuardianContent;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only setup for the Cursed Guardian (called from JJKClient, client dist only). */
public final class GuardianClient {
    private GuardianClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class,
            e -> e.registerLayerDefinition(CursedGuardianModel.LAYER, CursedGuardianModel::createBodyLayer));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class,
            e -> e.registerEntityRenderer(GuardianContent.CURSED_GUARDIAN.get(), CursedGuardianRenderer::new));
    }
}
