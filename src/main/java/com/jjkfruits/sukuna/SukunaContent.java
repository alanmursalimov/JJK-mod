package com.jjkfruits.sukuna;

import com.jjkfruits.sukuna.network.SukunaChantPayload;
import com.jjkfruits.sukuna.technique.SukunaTechniques;
import com.jjkfruits.sukuna.trial.SukunaTrial;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Common-side setup for this character: registries, techniques, game-bus listeners. */
public final class SukunaContent {
    private SukunaContent() {
    }

    public static void init(IEventBus modBus) {
        SukunaRegistry.register(modBus);
        SukunaTechniques.init();
        modBus.addListener(RegisterPayloadHandlersEvent.class, e ->
            // client handler is registered in SukunaClient
            e.registrar("1").playToClient(SukunaChantPayload.TYPE, SukunaChantPayload.CODEC));
        IEventBus game = NeoForge.EVENT_BUS;
        SukunaTasks.register(game);
        SukunaEvents.register(game);
        SukunaTrial.register(game);
    }
}
