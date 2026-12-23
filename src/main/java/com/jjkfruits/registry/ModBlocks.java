package com.jjkfruits.registry;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.domain.DomainBlock;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Shared domain blocks. No block items: they only exist while a domain is open. */
public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(JJKFruits.MOD_ID);

    /** Unlimited Void barrier: black with faint stars. */
    public static final DeferredBlock<DomainBlock> VOID_BARRIER = BLOCKS.registerBlock("void_barrier", com.jjkfruits.domain.VoidShellBlock::new, () -> domainProps(MapColor.COLOR_BLACK, 3));
    /** Unlimited Void floor: dark, glowing faintly. */
    public static final DeferredBlock<DomainBlock> VOID_FLOOR = BLOCKS.registerBlock("void_floor", DomainBlock::new, () -> domainProps(MapColor.COLOR_BLACK, 7));
    /** Malevolent Shrine barrier: very dark red-black. */
    public static final DeferredBlock<DomainBlock> SHRINE_BARRIER = BLOCKS.registerBlock("shrine_barrier", DomainBlock::new, () -> domainProps(MapColor.COLOR_RED, 2));
    /** Malevolent Shrine floor: dark stone-like with a red tint. */
    public static final DeferredBlock<DomainBlock> SHRINE_FLOOR = BLOCKS.registerBlock("shrine_floor", DomainBlock::new, () -> domainProps(MapColor.COLOR_RED, 5));

    private ModBlocks() {
    }

    public static BlockBehaviour.Properties domainProps(MapColor color, int light) {
        return BlockBehaviour.Properties.of()
            .mapColor(color)
            .strength(-1.0F, 3600000.0F)
            .noLootTable()
            .sound(SoundType.AMETHYST)
            .lightLevel(s -> light)
            .pushReaction(PushReaction.BLOCK)
            .isValidSpawn((s, l, p, t) -> false);
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
    }
}
