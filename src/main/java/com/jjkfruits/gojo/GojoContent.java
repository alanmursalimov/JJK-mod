package com.jjkfruits.gojo;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedFruitItem;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.core.Holder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Common-side setup for Gojo: items, techniques, events. */
public final class GojoContent {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);

    public static final ResourceKey<EquipmentAsset> BLINDFOLD_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, JJKFruits.id("blindfold"));

    public static final DeferredItem<CursedFruitItem> GOJO_FRUIT = ITEMS.registerItem("gojo_fruit",
        p -> new CursedFruitItem(p, Sorcerer.GOJO));

    /** Gojo's blindfold. Worn on the head; for a Gojo player it focuses the Six Eyes. Craft: 3 wool in a row. */
    public static final DeferredItem<Item> BLINDFOLD = ITEMS.registerSimpleItem("blindfold", p -> p
        .stacksTo(1)
        .rarity(Rarity.UNCOMMON)
        .component(net.minecraft.core.component.DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD)
            .setEquipSound(SoundEvents.ARMOR_EQUIP_LEATHER)
            .setAsset(BLINDFOLD_ASSET)
            .setDamageOnHurt(false)
            .build()));

    private GojoContent() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        GojoTechniques.init();
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() == CreativeModeTabs.COMBAT) {
                e.accept(BLINDFOLD.get()); // the fruits are deliberately in no tab (surprise!)
            }
        });
        GojoEvents.register(NeoForge.EVENT_BUS);
    }
}
