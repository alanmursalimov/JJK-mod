package com.jjkfruits.relic;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.quest.QuestData;
import com.jjkfruits.quest.QuestEngine;
import com.jjkfruits.quest.Quests;
import com.jjkfruits.sukuna.trial.SukunaTrial;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;

/**
 * A finger relic of the king: lacquered bone held together by iron rings. Ten of them, eaten one by one, let him in.
 * Each one hurts; some lend a first taste of his techniques. After the tenth his shadow waits in the mindscape.
 */
public class RelicItem extends Item {
    public static final int NEEDED = 10;
    /** Synced, so the client also knows which techniques are lent. */
    public static final String EATEN = "sukuna.relics";
    private static final String RETRY = "mindscape";
    private static final int RETRY_TICKS = 20 * 60 * 5;
    private static final int DISMANTLE_AT = 3;
    private static final int CLEAVE_AT = 6;

    public RelicItem(Properties p) {
        super(p.stacksTo(NEEDED).fireResistant().rarity(Rarity.EPIC)
            .food(new FoodProperties.Builder().nutrition(0).saturationModifier(0.0F).alwaysEdible().build()));
    }

    /** Half-eaten king: single techniques are lent without his body (extra health, four arms). */
    public static void init() {
        Techniques.addGrant((data, t) -> t.id.equals("dismantle") && eaten(data) >= DISMANTLE_AT || t.id.equals("cleave") && eaten(data) >= CLEAVE_AT);
    }

    public static int eaten(CursedData data) {
        return (int) data.getVar(EATEN, 0);
    }

    /** Why the player can't take a relic in, or null. */
    private static Component refuse(ServerPlayer player) {
        CursedData data = CursedData.get(player);
        if (!data.isSorcerer() || !QuestData.get(player).done.contains(Quests.AWAKENING)) {
            return Component.translatable("message.jjkfruits.relic_not_ready");
        }
        if (SukunaTrial.inTrial(player)) {
            return Component.translatable("message.jjkfruits.relic_not_now");
        }
        return CursedPowers.whyNot(player, Sorcerer.SUKUNA);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer p) {
            Component why = refuse(p);
            if (why == null && eaten(CursedData.get(p)) >= NEEDED) {
                tryTrial(p); // nothing left to eat: face him again
                return InteractionResult.SUCCESS;
            }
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
        if (refuse(p) != null || eaten(data) >= NEEDED) {
            return stack;
        }
        ItemStack rest = super.finishUsingItem(stack, level, entity);
        int n = eaten(data) + 1;
        data.setVar(EATEN, n);
        QuestEngine.progressSolo(p, "relic", 1);
        p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120));
        p.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
        ((ServerLevel) level).playSound(null, p.blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.PLAYERS, 0.7F, 0.6F + n * 0.04F);
        p.sendSystemMessage(Component.translatable("message.jjkfruits.relic_eaten", n, NEEDED).withStyle(ChatFormatting.DARK_RED));
        if (n == DISMANTLE_AT || n == CLEAVE_AT) {
            p.sendSystemMessage(Component.translatable("message.jjkfruits.relic_lends", Techniques.get(n == DISMANTLE_AT ? "dismantle" : "cleave").name()).withStyle(ChatFormatting.RED));
        }
        if (n >= NEEDED) {
            tryTrial(p);
        }
        return rest;
    }

    /** Enter the mindscape if all relics are eaten (first time or again after a loss). */
    public static void tryTrial(ServerPlayer p) {
        Component why = refuse(p);
        if (why == null && eaten(CursedData.get(p)) < NEEDED) {
            why = Component.translatable("message.jjkfruits.relic_eaten", eaten(CursedData.get(p)), NEEDED);
        }
        CursedData data = CursedData.get(p);
        long now = p.level().getGameTime();
        // The trial heals and moves the player, so it must not be a way out of a fight or a domain.
        if (why == null && (DomainManager.trappingDomain(p) != null || DomainManager.isParalyzed(p) || p.getLastDamageSource() != null && p.getLastDamageSource().getEntity() != null)) {
            why = Component.translatable("message.jjkfruits.relic_not_now");
        }
        if (why == null && data.onCooldown(RETRY, now)) {
            why = Component.translatable("message.jjkfruits.relic_retry", (data.cooldownEnd(RETRY) - now + 19) / 20);
        }
        if (why != null) {
            p.sendOverlayMessage(why.copy().withStyle(ChatFormatting.DARK_RED));
            return;
        }
        data.setCooldown(RETRY, now, RETRY_TICKS);
        SukunaTrial.begin(p);
    }
}
