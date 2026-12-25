package com.jjkfruits.chars.kashimo.client;

import com.jjkfruits.client.fx.AmberLightning;

import net.neoforged.bus.api.IEventBus;

/** Client-side setup for Kashimo (the lightning body of Mythical Beast Amber). Called from JJKClient. */
public final class KashimoClient {
    private KashimoClient() {
    }

    public static void init(IEventBus modBus) {
        AmberLightning.init(modBus);
    }
}
