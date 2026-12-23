package com.jjkfruits.story.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.story.DialoguePayload;
import com.jjkfruits.story.PeopleContent;
import com.jjkfruits.story.SpeechPayload;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client side of the story's people: their bodies, the conversation screen and the subtitles. */
public final class PeopleClient {
    private PeopleClient() {
    }

    public static void init(IEventBus modBus) {
        ModelLayerLocation[] layers = new ModelLayerLocation[PersonMesh.NAMES.length];
        for (int i = 0; i < layers.length; i++) {
            layers[i] = new ModelLayerLocation(JJKFruits.id("person"), PersonMesh.NAMES[i]);
        }
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class, e -> {
            for (int i = 0; i < layers.length; i++) {
                int who = i;
                e.registerLayerDefinition(layers[i], () -> PersonMesh.create(who));
            }
        });
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> e.registerEntityRenderer(PeopleContent.STORY_PERSON.get(), c -> {
            PersonModel[] bodies = new PersonModel[layers.length];
            for (int i = 0; i < layers.length; i++) {
                bodies[i] = new PersonModel(c.bakeLayer(layers[i]), i);
            }
            return new PersonRenderer(c, bodies);
        }));
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, e -> {
            e.register(DialoguePayload.TYPE, (p, ctx) -> DialogueScreen.receive(p));
            e.register(SpeechPayload.TYPE, (p, ctx) -> Subtitles.add(p));
        });
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAbove(VanillaGuiLayers.OVERLAY_MESSAGE, JJKFruits.id("subtitles"), Subtitles::render));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            DialogueScreen.openPending();
            Subtitles.tick();
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            DialogueScreen.forget();
            Subtitles.clear();
        });
    }
}
