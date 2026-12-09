package com.jjkfruits;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jjkfruits.core.CursedEvents;
import com.jjkfruits.core.SharedTechniques;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.gojo.GojoContent;
import com.jjkfruits.network.ModNetwork;
import com.jjkfruits.registry.ModAttachments;
import com.jjkfruits.registry.ModBlocks;
import com.jjkfruits.sukuna.SukunaContent;
import com.jjkfruits.yuta.YutaContent;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(JJKFruits.MOD_ID)
public class JJKFruits {
    public static final String MOD_ID = "jjkfruits";
    public static final Logger LOGGER = LoggerFactory.getLogger(JJKFruits.class);

    public JJKFruits(IEventBus modBus) {
        ModAttachments.register(modBus);
        ModBlocks.register(modBus);
        modBus.addListener(ModNetwork::register);

        SharedTechniques.init();
        // Character content. Each character owns its own registries and event listeners.
        GojoContent.init(modBus);
        SukunaContent.init(modBus);
        YutaContent.init(modBus);

        CursedEvents.registerGameEvents(NeoForge.EVENT_BUS);
        DomainManager.registerGameEvents(NeoForge.EVENT_BUS);
        LOGGER.info("Jujutsu Cursed Fruits loaded");
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
