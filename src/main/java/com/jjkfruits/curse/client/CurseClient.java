package com.jjkfruits.curse.client;

import com.jjkfruits.curse.CurseContent;

import net.minecraft.client.renderer.entity.NoopRenderer;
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
            e.registerLayerDefinition(ToothsackModel.LAYER, ToothsackModel::createBodyLayer);
            e.registerLayerDefinition(MoldlingModel.LAYER, MoldlingModel::createBodyLayer);
            e.registerLayerDefinition(DrownlingModel.LAYER, DrownlingModel::createBodyLayer);
            e.registerLayerDefinition(ClockwretchModel.LAYER, ClockwretchModel::createBodyLayer);
            e.registerLayerDefinition(DoormanModel.LAYER, DoormanModel::createBodyLayer);
            e.registerLayerDefinition(CrowdcrushModel.LAYER, CrowdcrushModel::createBodyLayer);
            e.registerLayerDefinition(GraveveilModel.LAYER, GraveveilModel::createBodyLayer);
            e.registerLayerDefinition(CurseSpitRenderer.LAYER, CurseSpitRenderer::createLayer);
        });
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(CurseContent.MUMBLER.get(),
                c -> new CurseRenderer<>(c, "mumbler", new MumblerModel(c.bakeLayer(MumblerModel.LAYER)), 0.7F, MumblerModel::glow));
            e.registerEntityRenderer(CurseContent.STAIRLING.get(),
                c -> new CurseRenderer<>(c, "stairling", new StairlingModel(c.bakeLayer(StairlingModel.LAYER)), 0.7F, StairlingModel::glow));
            e.registerEntityRenderer(CurseContent.LAMPWICK.get(),
                c -> new CurseRenderer<>(c, "lampwick", new LampwickModel(c.bakeLayer(LampwickModel.LAYER)), 0.5F, LampwickModel::glow));
            e.registerEntityRenderer(CurseContent.TOOTHSACK.get(),
                c -> new CurseRenderer<>(c, "toothsack", new ToothsackModel(c.bakeLayer(ToothsackModel.LAYER)), 0.6F, ToothsackModel::glow));
            e.registerEntityRenderer(CurseContent.MOLDLING.get(),
                c -> new CurseRenderer<>(c, "moldling", new MoldlingModel(c.bakeLayer(MoldlingModel.LAYER)), 0.45F, MoldlingModel::glow));
            e.registerEntityRenderer(CurseContent.DROWNLING.get(),
                c -> new CurseRenderer<>(c, "drownling", new DrownlingModel(c.bakeLayer(DrownlingModel.LAYER)), 0.8F, DrownlingModel::glow));
            e.registerEntityRenderer(CurseContent.CLOCKWRETCH.get(),
                c -> new CurseRenderer<>(c, "clockwretch", new ClockwretchModel(c.bakeLayer(ClockwretchModel.LAYER)), 0.6F, ClockwretchModel::glow));
            e.registerEntityRenderer(CurseContent.DOORMAN.get(),
                c -> new CurseRenderer<>(c, "doorman", new DoormanModel(c.bakeLayer(DoormanModel.LAYER)), 0.8F, DoormanModel::glow));
            e.registerEntityRenderer(CurseContent.CROWDCRUSH.get(),
                c -> new CurseRenderer<>(c, "crowdcrush", new CrowdcrushModel(c.bakeLayer(CrowdcrushModel.LAYER)), 1.2F, CrowdcrushModel::glow));
            e.registerEntityRenderer(CurseContent.GRAVEVEIL.get(),
                c -> new CurseRenderer<>(c, "graveveil", new GraveveilModel(c.bakeLayer(GraveveilModel.LAYER)), 0.7F, GraveveilModel::glow));
            e.registerEntityRenderer(CurseContent.SPORE_CLOUD.get(), NoopRenderer::new); // only particles
            e.registerEntityRenderer(CurseContent.CURSE_SPIT.get(), CurseSpitRenderer::new);
        });
    }
}
