package com.jjkfruits.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {
    private ModNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1");
        r.playToServer(UseTechniquePayload.TYPE, UseTechniquePayload.CODEC, UseTechniquePayload::handle);
        r.playToServer(StoryActionPayload.TYPE, StoryActionPayload.CODEC, StoryActionPayload::handle);
        r.playToClient(DomainStatePayload.TYPE, DomainStatePayload.CODEC);
        r.playToClient(DomainCardPayload.TYPE, DomainCardPayload.CODEC); // handler: client.fx.DomainCard
        r.playToClient(HandSignPayload.TYPE, HandSignPayload.CODEC); // handler: client.fx.HandSigns
        r.playToClient(GesturePayload.TYPE, GesturePayload.CODEC); // handler: client.fx.HandSigns
        r.playToClient(OpenStartPayload.TYPE, OpenStartPayload.CODEC);
        r.playToClient(OpenGuidePayload.TYPE, OpenGuidePayload.CODEC);
        // Client handlers for the start screen and guide book are in client.story.StoryClient; this one's handler is registered in JJKClient (RegisterClientPayloadHandlersEvent).
        r.playToClient(com.jjkfruits.story.DialoguePayload.TYPE, com.jjkfruits.story.DialoguePayload.CODEC); // handlers: story.client.PeopleClient
        r.playToClient(com.jjkfruits.story.SpeechPayload.TYPE, com.jjkfruits.story.SpeechPayload.CODEC);
        r.playToClient(ScreenFxPayload.TYPE, ScreenFxPayload.CODEC);
        r.playToClient(VfxPayload.TYPE, VfxPayload.CODEC); // handler: client.fx.VfxRenderer
    }
}
