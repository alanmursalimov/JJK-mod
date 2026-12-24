package com.jjkfruits.chars.jogo;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedFruitItem;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.domain.DomainBlock;
import com.jjkfruits.domain.VoidShellBlock;
import com.jjkfruits.registry.ModBlocks;

import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Common-side setup for Jogo: fruit item, techniques, game-bus listeners. Called from JJKFruits. */
public final class JogoContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(JJKFruits.MOD_ID);

    /** Coffin of the Iron Mountain barrier: looks like blackstone when domains are drawn with blocks. */
    public static final DeferredBlock<DomainBlock> BARRIER = BLOCKS.registerBlock("jogo_barrier", VoidShellBlock::new,
        () -> ModBlocks.domainProps(MapColor.COLOR_BLACK, 4));

    public static final DeferredItem<CursedFruitItem> JOGO_FRUIT = ITEMS.registerItem("jogo_fruit",
        p -> new CursedFruitItem(p, Sorcerer.JOGO));

    private JogoContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        JogoTechniques.init();
        JogoEvents.register(NeoForge.EVENT_BUS);
    }
}
