package com.jjkfruits.chars.toji;

import java.util.ArrayList;
import java.util.List;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedFruitItem;
import com.jjkfruits.core.FruitBirth;
import com.jjkfruits.core.FruitFanfare;
import com.jjkfruits.core.Sorcerer;
import com.mojang.serialization.Codec;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Common-side setup for Toji: items, techniques, the weapon storage attachment and events. */
public final class TojiContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, JJKFruits.MOD_ID);

    public static final DeferredItem<CursedFruitItem> TOJI_FRUIT = ITEMS.registerItem("toji_fruit",
        p -> new CursedFruitItem(CursedFruitItem.fruitProperties(p), Sorcerer.TOJI, (pl, st) -> FruitFanfare.eat(pl, Sorcerer.TOJI)));

    /** The Inverted Spear of Heaven: its hits cancel Infinity and other active techniques of the victim. */
    public static final DeferredItem<Item> INVERTED_SPEAR = ITEMS.registerItem("toji_inverted_spear", p -> new Item(p
        .sword(ToolMaterial.DIAMOND, 4.0F, -2.4F)
        .stacksTo(1)
        .rarity(Rarity.EPIC)
        .fireResistant()));

    /** The Playful Cloud: a three-section staff with huge knockback. */
    public static final DeferredItem<Item> PLAYFUL_CLOUD = ITEMS.registerItem("toji_playful_cloud", p -> new Item(p
        .sword(ToolMaterial.NETHERITE, 5.0F, -2.6F)
        .stacksTo(1)
        .rarity(Rarity.EPIC)
        .fireResistant()));

    /** Weapon Worm storage: 27 slots (a chest menu needs 3 rows) saved on the player, copied on death. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<WeaponWorm>> WORM = ATTACHMENTS.register("toji_weapon_worm",
        () -> AttachmentType.builder(WeaponWorm::new)
            .serialize(WeaponWorm.CODEC.fieldOf("items"))
            .copyOnDeath()
            .build());

    private TojiContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        ATTACHMENTS.register(modBus);
        FruitBirth.register(Sorcerer.TOJI, Items.IRON_CHAIN);
        TojiTechniques.init();
        TojiEvents.register(NeoForge.EVENT_BUS);
    }

    /** The Weapon Worm's 27 slots. Old saves with 9 slots load into the first row. */
    public static final class WeaponWorm extends SimpleContainer {
        public static final int SIZE = 27;

        public WeaponWorm() {
            super(SIZE);
        }

        public static final Codec<WeaponWorm> CODEC = ItemStack.OPTIONAL_CODEC.listOf().xmap(list -> {
            WeaponWorm w = new WeaponWorm();
            for (int i = 0; i < Math.min(SIZE, list.size()); i++) {
                w.setItem(i, list.get(i));
            }
            return w;
        }, w -> {
            List<ItemStack> out = new ArrayList<>();
            for (int i = 0; i < SIZE; i++) {
                out.add(w.getItem(i));
            }
            return out;
        });
    }
}
