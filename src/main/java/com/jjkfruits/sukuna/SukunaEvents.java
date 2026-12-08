package com.jjkfruits.sukuna;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.sukuna.arms.ArmsData;
import com.jjkfruits.sukuna.technique.SukunaTechniques;
import com.jjkfruits.util.FX;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Sukuna's passives: body (height, health, strength), the extra arms in combat, Domain Amplification upkeep. */
public final class SukunaEvents {
    /** +40 max health (60 total): survives one Hollow Purple (50, ignores armor) from full health. Permanent so it is saved with the player. */
    public static final Identifier HEALTH_ID = JJKFruits.id("sukuna_health");
    public static final double HEALTH_BONUS = 40.0;
    /** Old saves had a +15% SCALE modifier; it is removed now (taller only visually, hitbox stays normal). */
    public static final Identifier SCALE_ID = JJKFruits.id("sukuna_scale");
    /** Jumps 2 blocks high: jump strength 0.42 -> 0.56 (about 2.1 blocks). */
    public static final Identifier JUMP_ID = JJKFruits.id("sukuna_jump");
    public static final double JUMP_BONUS = 0.14;
    /** Cursed energy reinforced body: +2 attack damage. */
    public static final Identifier STRENGTH_ID = JJKFruits.id("sukuna_strength");
    public static final double STRENGTH_BONUS = 2.0;
    /** Fraction of an extra arm's weapon damage added to melee hits (all four arms hit with one click). */
    public static final float EXTRA_ARM_FACTOR = 1.0F;
    public static final float AMPLIFIED_STRIKE = 4.0F;
    public static final float AMPLIFIED_REDUCTION = 0.7F;

    private SukunaEvents() {
    }

    static void register(IEventBus bus) {
        CursedPowers.addRefreshHook(SukunaEvents::refresh);
        bus.addListener(EventPriority.LOW, PlayerEvent.PlayerRespawnEvent.class, SukunaEvents::onRespawn);
        bus.addListener(LivingDropsEvent.class, SukunaEvents::onDrops);
        bus.addListener(LivingIncomingDamageEvent.class, SukunaEvents::onIncomingDamage);
        bus.addListener(AttackEntityEvent.class, SukunaEvents::onAttack);
        bus.addListener(PlayerTickEvent.Post.class, SukunaEvents::onPlayerTick);
    }

    // ---- body -----------------------------------------------------------------------------------------------

    private static void refresh(ServerPlayer player, CursedData data) {
        boolean on = data.sukuna;
        setModifier(player, Attributes.MAX_HEALTH, HEALTH_ID, on ? HEALTH_BONUS : 0, true);
        setModifier(player, Attributes.SCALE, SCALE_ID, 0, true);
        setModifier(player, Attributes.SCALE, SCALE_ID, 0, false);
        setModifier(player, Attributes.JUMP_STRENGTH, JUMP_ID, on ? JUMP_BONUS : 0, false);
        setModifier(player, Attributes.ATTACK_DAMAGE, STRENGTH_ID, on ? STRENGTH_BONUS : 0, false);
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
        if (!on) {
            SukunaTechniques.setAmplified(player, false);
            // Power gone: the lower arms are gone too, give their items back.
            ArmsData arms = ArmsData.get(player);
            for (int i = 0; i < ArmsData.SIZE; i++) {
                ItemStack stack = arms.get(i);
                if (!stack.isEmpty()) {
                    arms.set(i, ItemStack.EMPTY);
                    if (!player.getInventory().add(stack)) {
                        player.drop(stack, false, false);
                    }
                }
            }
            ArmsData.sync(player);
        } else {
            SukunaTechniques.AMPLIFIED_VIEW.put(data, SukunaTechniques.isAmplified(player));
        }
    }

    private static void setModifier(ServerPlayer player, Holder<Attribute> attribute, Identifier id, double amount, boolean permanent) {
        AttributeInstance inst = player.getAttribute(attribute);
        if (inst == null) {
            return;
        }
        if (amount == 0) {
            inst.removeModifier(id);
            return;
        }
        AttributeModifier mod = new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE);
        if (permanent) {
            inst.addOrReplacePermanentModifier(mod);
        } else {
            inst.addOrUpdateTransientModifier(mod);
        }
    }

    /** Runs after the core refresh: respawn with the full (bigger) health bar. */
    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && CursedData.get(player).sukuna) {
            refresh(player, CursedData.get(player));
            player.setHealth(player.getMaxHealth());
        }
    }

    /** Lower-arm items drop like the rest of the inventory (kept with keepInventory via copyOnDeath). */
    private static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel level = player.level();
        if (level.getGameRules().get(GameRules.KEEP_INVENTORY)) {
            return;
        }
        ArmsData arms = ArmsData.get(player);
        for (int i = 0; i < ArmsData.SIZE; i++) {
            ItemStack stack = arms.get(i);
            if (stack.isEmpty()) {
                continue;
            }
            arms.set(i, ItemStack.EMPTY);
            if (EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                continue;
            }
            ItemEntity item = new ItemEntity(level, player.getX(), player.getEyeY() - 0.3, player.getZ(), stack);
            item.setDefaultPickUpDelay();
            event.getDrops().add(item);
        }
        ArmsData.sync(player);
    }

    // ---- combat ---------------------------------------------------------------------------------------------

    /** Only real weapons strike with the extra arms (a pickaxe in a spare hand does nothing). */
    public static boolean isWeapon(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SPEARS)
            || stack.is(net.minecraft.world.item.Items.TRIDENT) || stack.is(net.minecraft.world.item.Items.MACE));
    }

    /** The flat attack damage bonus an item gives in the main hand. */
    public static double attackDamageOf(ItemStack stack) {
        double[] sum = {0};
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attr, mod) -> {
            if (attr.value() == Attributes.ATTACK_DAMAGE.value() && mod.operation() == AttributeModifier.Operation.ADD_VALUE) {
                sum[0] += mod.amount();
            }
        });
        return sum[0];
    }

    private static boolean isTechniqueDamage(DamageSource s) {
        return s.is(CursedPowers.SLASH) || s.is(CursedPowers.FLAME) || s.is(CursedPowers.CURSED_TECHNIQUE)
            || s.is(CursedPowers.HOLLOW_PURPLE) || s.is(CursedPowers.WORLD_SLASH) || s.is(CursedPowers.DOMAIN);
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        // Amplified Sukuna takes less technique damage.
        if (SukunaTechniques.isAmplified(event.getEntity()) && isTechniqueDamage(source)) {
            event.setAmount(event.getAmount() * AMPLIFIED_REDUCTION);
        }
        // All four arms strike with one click: the off hand and both lower arms add their weapon's damage.
        if (source.getEntity() instanceof ServerPlayer attacker && source.getDirectEntity() == attacker
            && source.is(DamageTypes.PLAYER_ATTACK) && CursedData.get(attacker).sukuna) {
            float bonus = 0;
            ItemStack off = attacker.getOffhandItem();
            if (isWeapon(off)) {
                bonus += (float) attackDamageOf(off) * EXTRA_ARM_FACTOR;
                off.hurtAndBreak(1, attacker, EquipmentSlot.OFFHAND);
                attacker.swing(net.minecraft.world.InteractionHand.OFF_HAND, true);
            }
            ArmsData arms = ArmsData.get(attacker);
            boolean armsChanged = false;
            for (int i = 0; i < ArmsData.SIZE; i++) {
                ItemStack stack = arms.get(i);
                if (isWeapon(stack)) {
                    bonus += (float) attackDamageOf(stack) * EXTRA_ARM_FACTOR;
                    stack.hurtAndBreak(1, attacker.level(), attacker, item -> {});
                    arms.set(i, stack);
                    armsChanged = true;
                }
            }
            if (armsChanged) {
                ArmsData.sync(attacker);
            }
            if (bonus > 0) {
                event.setAmount(event.getAmount() + bonus);
                FX.point(attacker.level(), net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK, event.getEntity().getBoundingBox().getCenter());
            }
        }
    }

    /** Domain Amplification: each melee hit carries a sure-hit strike (domain damage, pierces Infinity). */
    private static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getTarget() instanceof LivingEntity target)) {
            return;
        }
        if (!SukunaTechniques.isAmplified(player)) {
            return;
        }
        ServerLevel level = player.level();
        SukunaTasks.later(1, () -> {
            if (target.isAlive() && player.isAlive()) {
                target.invulnerableTime = 0;
                target.hurtServer(level, CursedPowers.damage(level, CursedPowers.DOMAIN, player), AMPLIFIED_STRIKE);
                FX.burst(level, FX.dust(SukunaFX.CURSED_RED, 1.0F), target.getBoundingBox().getCenter(), 12, 0.3, 0.0);
            }
        });
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !SukunaTechniques.isAmplified(player)) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (!data.sukuna || !player.isAlive() || (!player.isCreative() && !data.trySpend(SukunaTechniques.AMPLIFICATION_DRAIN))) {
            SukunaTechniques.setAmplified(player, false);
            return;
        }
        if (player.tickCount % 2 == 0) {
            FX.sphere(player.level(), FX.dust(SukunaFX.DARK_RED, 0.9F), player.position().add(0, player.getBbHeight() * 0.5, 0), 0.9, 4, false);
        }
    }
}
