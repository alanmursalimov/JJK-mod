package com.jjkfruits.relic;

import java.util.List;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedEvents;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.quest.QuestData;
import com.jjkfruits.quest.QuestEngine;
import com.jjkfruits.quest.Quests;
import com.jjkfruits.sukuna.boss.FingerStrength;
import com.jjkfruits.sukuna.trial.SukunaTrial;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;

/**
 * A finger relic of the king: lacquered bone held together by iron rings. Every one that is eaten calls him: the player
 * fights him in the mindscape while he rampages in their place. Only a finger that was fought for counts.
 */
public class RelicItem extends Item {
    /** Fingers taken in. Synced, so the client also knows which techniques are lent. */
    public static final String EATEN = "sukuna.relics";
    /** 1: a finger is eaten, but its fight is not won yet. */
    private static final String PENDING = "sukuna.pending";
    private static final String RETRY = "mindscape";
    private static final int RETRY_TICKS = 20 * 60;
    /** A hit given or taken this recently counts as a fight: the trial moves the player, so it must be no way out. */
    private static final int FIGHT_TICKS = 100;
    private static final int DISMANTLE_AT = 5;
    private static final int CLEAVE_AT = 12;

    public RelicItem(Properties p) {
        super(p.stacksTo(FingerStrength.FINGERS).fireResistant().rarity(Rarity.EPIC)
            .component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("item.jjkfruits.kings_relic.warning").withStyle(ChatFormatting.DARK_RED))))
            .food(new FoodProperties.Builder().nutrition(0).saturationModifier(0.0F).alwaysEdible().build()));
    }

    /** Half-eaten king: single techniques are lent without his body (extra health, four arms). */
    public static void init() {
        Techniques.addGrant((data, t) -> t.id.equals("dismantle") && eaten(data) >= DISMANTLE_AT || t.id.equals("cleave") && eaten(data) >= CLEAVE_AT);
    }

    public static int eaten(CursedData data) {
        return (int) data.getVar(EATEN, 0);
    }

    /** A finger was eaten whose fight is still to be won. */
    public static boolean pending(CursedData data) {
        return data.getVar(PENDING, 0) > 0;
    }

    /** The power is gone: he starts from nothing. */
    public static void forget(CursedData data) {
        data.removeVar(EATEN);
        data.removeVar(PENDING);
    }

    /** Why the player can't face the king now, or null. */
    private static Component refuse(ServerPlayer player) {
        CursedData data = CursedData.get(player);
        if (!data.isSorcerer() || !QuestData.get(player).done.contains(Quests.AWAKENING)) {
            return Component.translatable("message.jjkfruits.relic_not_ready");
        }
        if (SukunaTrial.inTrial(player) || DomainManager.trappingDomain(player) != null || DomainManager.isParalyzed(player)
            || CursedEvents.fought(player, FIGHT_TICKS)) {
            return Component.translatable("message.jjkfruits.relic_not_now");
        }
        long now = player.level().getGameTime();
        if (data.onCooldown(RETRY, now)) {
            return Component.translatable("message.jjkfruits.relic_retry", (data.cooldownEnd(RETRY) - now + 19) / 20);
        }
        return CursedPowers.whyNot(player, Sorcerer.SUKUNA);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p) {
            if (pending(CursedData.get(p))) {
                tryTrial(p); // the last finger first
                return InteractionResult.SUCCESS;
            }
            Component why = refuse(p);
            if (why != null) {
                p.sendOverlayMessage(why.copy().withStyle(ChatFormatting.DARK_RED));
                return InteractionResult.FAIL;
            }
        }
        return super.use(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof ServerPlayer p)) {
            return super.finishUsingItem(stack, level, entity);
        }
        CursedData data = CursedData.get(p);
        if (pending(data) || refuse(p) != null) {
            return stack;
        }
        ItemStack rest = super.finishUsingItem(stack, level, entity);
        data.setVar(PENDING, 1);
        ((ServerLevel) level).playSound(null, p.blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.PLAYERS, 0.7F, 0.6F + eaten(data) * 0.02F);
        tryTrial(p);
        return rest;
    }

    /** Face him for the finger that was eaten last (at once, or again after a loss). */
    public static void tryTrial(ServerPlayer p) {
        CursedData data = CursedData.get(p);
        if (!pending(data)) {
            return;
        }
        Component why = refuse(p);
        if (why != null) {
            p.sendOverlayMessage(why.copy().withStyle(ChatFormatting.DARK_RED));
            return;
        }
        rest(p); // lifted by a win
        SukunaTrial.begin(p, Math.min(eaten(data) + 1, FingerStrength.FINGERS));
    }

    /** A minute without him: from the start of a fight, and again from a loss. */
    public static void rest(ServerPlayer p) {
        CursedData.get(p).setCooldown(RETRY, p.level().getGameTime(), RETRY_TICKS);
    }

    /** The king was beaten for this finger. */
    public static void takenIn(ServerPlayer p, int finger) {
        CursedData data = CursedData.get(p);
        data.setVar(EATEN, finger);
        data.removeVar(PENDING);
        data.cooldowns.remove(RETRY);
        data.markDirty();
        QuestEngine.progressSolo(p, "relic", 1);
        QuestEngine.progressSolo(p, "relic_fate", 1);
        p.sendSystemMessage(Component.translatable("message.jjkfruits.relic_eaten", finger, FingerStrength.FINGERS).withStyle(ChatFormatting.DARK_RED));
        if (finger == DISMANTLE_AT || finger == CLEAVE_AT) {
            p.sendSystemMessage(Component.translatable("message.jjkfruits.relic_lends", Techniques.get(finger == DISMANTLE_AT ? "dismantle" : "cleave").name()).withStyle(ChatFormatting.RED));
        }
    }
}
