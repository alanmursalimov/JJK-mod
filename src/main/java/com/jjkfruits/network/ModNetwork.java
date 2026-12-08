package com.jjkfruits.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {
    private ModNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1");
        r.playToServer(UseTechniquePayload.TYPE, UseTechniquePayload.CODEC, UseTechniquePayload::handle);
        // Client handler is registered in JJKClient (RegisterClientPayloadHandlersEvent).
        r.playToClient(ScreenFxPayload.TYPE, ScreenFxPayload.CODEC);
    }
}
