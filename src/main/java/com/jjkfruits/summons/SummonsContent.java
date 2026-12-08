package com.jjkfruits.summons;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

/** Common-side setup for the summons (entity types, attributes, AI events). Called from JJKFruits. */
public final class SummonsContent {
    private SummonsContent() {
    }

    public static void init(IEventBus modBus) {
        SummonEntities.register(modBus);
        SummonManager.init(NeoForge.EVENT_BUS);
    }
}
