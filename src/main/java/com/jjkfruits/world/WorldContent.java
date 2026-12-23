package com.jjkfruits.world;

import com.jjkfruits.JJKFruits;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The story dimension with the academy and Shibuya. */
public final class WorldContent {
    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS = DeferredRegister.create(Registries.CHUNK_GENERATOR, JJKFruits.MOD_ID);

    private WorldContent() {
    }

    public static void init(IEventBus modBus) {
        GENERATORS.register("sites", () -> SiteGenerator.CODEC);
        GENERATORS.register(modBus);
        SiteKeeper.register(NeoForge.EVENT_BUS);
        SiteTravel.register(NeoForge.EVENT_BUS);
    }
}
