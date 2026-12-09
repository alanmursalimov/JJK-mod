package com.jjkfruits.chars.higuruma;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Game-bus logic for Higuruma: sealed techniques, guilty marks, the executioner's sword, and gavel growth. */
final class HigurumaEvents {
    /** Saved in CursedData vars: game time when the sword crumbles. */
    static final String SWORD_VAR = "higuruma.sword_until";
    /** Saved in CursedData vars: game time when the gavel growth ends. */
    static final String GROWTH_VAR = "higuruma.growth_until";
    static final int GROWTH_TICKS = 20 * 10;
    private static final Identifier GROWTH_REACH = JJKFruits.id("higuruma_growth_reach");
    private static final Identifier GROWTH_DAMAGE = JJKFruits.id("higuruma_growth_damage");

    /** Guilty mark: entity UUID -> game time when the guilt ends (only the executioner's sword cares). */
    private static final Map<UUID, Long> GUILTY = new HashMap<>();

    private HigurumaEvents() {
    }

    static void register(IEventBus bus) {
        bus.addListener(PlayerTickEvent.Post.class, HigurumaEvents::onPlayerTick);
        bus.addListener(EventPriority.HIGH, LivingIncomingDamageEvent.class, HigurumaEvents::onIncomingDamage);
        // Deadly Sentencing: the defense and the prosecution speak through chat; the defendant cannot teleport out of the dock
        bus.addListener(EventPriority.HIGH, ServerChatEvent.class, HigurumaEvents::onChat);
        bus.addListener(EntityTeleportEvent.EnderPearl.class, e -> {
            if (DeadlySentencing.heldInDock(e.getEntity())) {
                e.setCanceled(true);
            }
        });
        bus.addListener(EntityTeleportEvent.ItemConsumption.class, e -> {
            if (DeadlySentencing.heldInDock(e.getEntity())) {
                e.setCanceled(true);
            }
        });
        bus.addListener(EntityTeleportEvent.EnderEntity.class, e -> {
            if (DeadlySentencing.heldInDock(e.getEntity())) {
                e.setCanceled(true);
            }
        });
        // Confiscation: a sealed player cannot use any technique until the seal runs out.
        CursedPowers.addUseBlocker((player, technique) -> isSealed(player)
            ? Component.translatable("message.jjkfruits.higuruma_sealed").withStyle(ChatFormatting.DARK_RED)
            : null);
    }

    private static void onChat(ServerChatEvent event) {
        if (DeadlySentencing.onChat(event.getPlayer(), event.getRawText())) {
            event.setCanceled(true);
        }
    }

    static boolean isSealed(ServerPlayer player) {
        return CursedData.get(player).getVar(DeadlySentencing.SEALED_VAR, -1.0) > player.level().getGameTime();
    }

    static void markGuilty(UUID id, long until) {
        GUILTY.put(id, until);
    }

    static boolean isGuilty(UUID id, long now) {
        Long until = GUILTY.get(id);
        return until != null && until > now;
    }

    /** Puts the executioner's sword in the judge's hands for 60 s. */
    static void giveSword(ServerPlayer judge, long now) {
        CursedData data = CursedData.get(judge);
        data.setVar(SWORD_VAR, (double) (now + DeadlySentencing.SENTENCE_TICKS));
        ItemStack sword = new ItemStack(HigurumaContent.EXECUTIONERS_SWORD.get());
        if (!judge.getInventory().add(sword)) {
            judge.drop(sword, false);
        }
        judge.sendSystemMessage(Component.translatable("message.jjkfruits.higuruma_sword_given").withStyle(ChatFormatting.GOLD));
    }

    /** Removes every executioner's sword from the inventory. */
    static void clearSword(ServerPlayer player) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(HigurumaContent.EXECUTIONERS_SWORD.get())) {
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
    }

    /**
     * Puts Higuruma's gavel in his hand if he does not carry one yet (main hand if it is free, else the inventory).
     */
    static void summonGavel(ServerPlayer player) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(HigurumaContent.GAVEL.get())) {
                return;
            }
        }
        ItemStack gavel = new ItemStack(HigurumaContent.GAVEL.get());
        if (isGrowing(player)) {
            gavel.set(DataComponents.CUSTOM_MODEL_DATA, BIG_GAVEL);
        }
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, gavel);
        } else if (!inv.add(gavel)) {
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        FX.burst(level, FX.dust(0x6B4A2A, 1.2F), player.position().add(0, 1.2, 0), 24, 0.5, 0.04);
        FX.burst(level, ParticleTypes.ENCHANT, player.position().add(0, 1.2, 0), 20, 0.5, 0.3);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WOOD_PLACE, SoundSource.PLAYERS, 1.2F, 0.7F);
        player.sendOverlayMessage(Component.translatable("message.jjkfruits.higuruma_gavel_summoned").withStyle(ChatFormatting.GOLD));
    }

    private static boolean isGrowing(ServerPlayer player) {
        return CursedData.get(player).getVar(GROWTH_VAR, -1.0) > player.level().getGameTime();
    }

    /** Custom model data flag 0: the item model shows the swollen gavel (Gavel Growth). */
    private static final CustomModelData BIG_GAVEL = new CustomModelData(List.of(), List.of(true), List.of(), List.of());

    /** Makes every gavel the player carries big (Gavel Growth) or normal again. */
    private static void setGavelsBig(ServerPlayer player, boolean big) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.is(HigurumaContent.GAVEL.get())) {
                continue;
            }
            boolean isBig = stack.has(DataComponents.CUSTOM_MODEL_DATA);
            if (big && !isBig) {
                stack.set(DataComponents.CUSTOM_MODEL_DATA, BIG_GAVEL);
            } else if (!big && isBig) {
                stack.remove(DataComponents.CUSTOM_MODEL_DATA);
            }
        }
    }

    static void startGrowth(ServerPlayer player) {
        applyGrowth(player);
        CursedData.get(player).setVar(GROWTH_VAR, (double) (player.level().getGameTime() + GROWTH_TICKS));
    }

    private static void applyGrowth(ServerPlayer player) {
        AttributeInstance reach = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        if (reach != null) {
            reach.addOrUpdateTransientModifier(new AttributeModifier(GROWTH_REACH, 2.0, AttributeModifier.Operation.ADD_VALUE));
        }
        AttributeInstance damage = player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) {
            damage.addOrUpdateTransientModifier(new AttributeModifier(GROWTH_DAMAGE, 6.0, AttributeModifier.Operation.ADD_VALUE));
        }
        setGavelsBig(player, true);
    }

    private static void removeGrowth(ServerPlayer player) {
        AttributeInstance reach = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        if (reach != null) {
            reach.removeModifier(GROWTH_REACH);
        }
        AttributeInstance damage = player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) {
            damage.removeModifier(GROWTH_DAMAGE);
        }
        setGavelsBig(player, false);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) {
            return;
        }
        CursedData data = CursedData.get(player);
        long now = player.level().getGameTime();

        double swordUntil = data.getVar(SWORD_VAR, -1.0);
        if (swordUntil > 0 && now >= swordUntil) {
            clearSword(player);
            data.removeVar(SWORD_VAR);
            player.sendSystemMessage(Component.translatable("message.jjkfruits.higuruma_sword_crumbles").withStyle(ChatFormatting.GRAY));
        }

        double growthUntil = data.getVar(GROWTH_VAR, -1.0);
        if (growthUntil > 0) {
            if (now >= growthUntil) {
                removeGrowth(player);
                data.removeVar(GROWTH_VAR);
            } else {
                applyGrowth(player); // keeps the modifiers after a relog
            }
        }
    }

    /** One hit with the executioner's sword kills a guilty target; the sword then crumbles. */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || !player.getMainHandItem().is(HigurumaContent.EXECUTIONERS_SWORD.get())) {
            return;
        }
        if (!isGuilty(target.getUUID(), target.level().getGameTime())) {
            return;
        }
        event.setAmount(target.getMaxHealth() * 100.0F + 1000.0F);
        GUILTY.remove(target.getUUID());
        clearSword(player);
        CursedData.get(player).removeVar(SWORD_VAR);
        ServerLevel level = (ServerLevel) target.level();
        FX.explode(level, FX.dust(0x8B0000, 2.0F), target.position().add(0, 1, 0), 120, 1.1);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 2.0F, 0.5F);
        player.sendSystemMessage(Component.translatable("message.jjkfruits.higuruma_sword_used").withStyle(ChatFormatting.GOLD));
    }
}
