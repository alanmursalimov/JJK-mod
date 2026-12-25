package com.jjkfruits;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jjkfruits.chars.todo.TodoContent;
import com.jjkfruits.chars.nanami.NanamiContent;
import com.jjkfruits.chars.megumi.MegumiContent;
import com.jjkfruits.chars.yuta.YutaContent;
import com.jjkfruits.chars.hakari.HakariContent;
import com.jjkfruits.chars.higuruma.HigurumaContent;
import com.jjkfruits.chars.jogo.JogoContent;
import com.jjkfruits.chars.kashimo.KashimoContent;
import com.jjkfruits.chars.choso.ChosoContent;
import com.jjkfruits.chars.inumaki.InumakiContent;
import com.jjkfruits.chars.toji.TojiContent;
import com.jjkfruits.chars.mahito.MahitoContent;
import com.jjkfruits.summons.SummonsContent;
import com.jjkfruits.core.CursedEvents;
import com.jjkfruits.core.SharedTechniques;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.gojo.GojoContent;
import com.jjkfruits.network.ModNetwork;
import com.jjkfruits.registry.ModAttachments;
import com.jjkfruits.registry.ModBlocks;
import com.jjkfruits.sukuna.SukunaContent;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(JJKFruits.MOD_ID)
public class JJKFruits {
    public static final String MOD_ID = "jjkfruits";
    public static final Logger LOGGER = LoggerFactory.getLogger(JJKFruits.class);

    public JJKFruits(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        com.jjkfruits.core.JJKConfig.register(container);
        ModAttachments.register(modBus);
        ModBlocks.register(modBus);
        com.jjkfruits.registry.ModSounds.SOUNDS.register(modBus);
        modBus.addListener(ModNetwork::register);

        SharedTechniques.init();
        com.jjkfruits.start.StoryContent.init(modBus);
        com.jjkfruits.world.WorldContent.init(modBus);
        // Character content. Each character owns its own registries and event listeners.
        GojoContent.init(modBus);
        SukunaContent.init(modBus);
        TodoContent.init(modBus);
        NanamiContent.init(modBus);
        MegumiContent.init(modBus);
        YutaContent.init(modBus);
        HakariContent.init(modBus);
        HigurumaContent.init(modBus);
        JogoContent.init(modBus);
        KashimoContent.init(modBus);
        ChosoContent.init(modBus);
        InumakiContent.init(modBus);
        TojiContent.init(modBus);
        MahitoContent.init(modBus);
        SummonsContent.init(modBus);
        com.jjkfruits.curse.CurseContent.init(modBus);
        com.jjkfruits.boss.BossContent.init(modBus);
        com.jjkfruits.chars.mori.MoriContent.init(modBus);
        com.jjkfruits.story.PeopleContent.init(modBus);
        com.jjkfruits.story.Missions.register(NeoForge.EVENT_BUS);
        com.jjkfruits.guardian.GuardianContent.init(modBus);

        CursedEvents.registerGameEvents(NeoForge.EVENT_BUS);
        com.jjkfruits.core.RemovePowersCommand.register(NeoForge.EVENT_BUS);
        com.jjkfruits.core.TestCommands.register(NeoForge.EVENT_BUS); // TESTING ONLY: remove before the real server
        DomainManager.registerGameEvents(NeoForge.EVENT_BUS);
        LOGGER.info("Jujutsu Cursed Fruits loaded");
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
