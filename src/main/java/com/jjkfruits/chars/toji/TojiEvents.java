package com.jjkfruits.chars.toji;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Game-bus logic for Toji: physical gifts, the weapon hits, immunity to Slowness and Weakness. */
public final class TojiEvents {
    /** Attribute modifier ids (applied while he is Toji, removed otherwise). */
    static final net.minecraft.resources.Identifier GIFT_HEALTH = JJKFruits.id("toji_gift_health");
    static final net.minecraft.resources.Identifier GIFT_DAMAGE = JJKFruits.id("toji_gift_damage");
    /** Speed gift (+35%). The camera FOV is kept steady for fruit owners on the client (client/FovLock). */
    static final net.minecraft.resources.Identifier GIFT_SPEED = JJKFruits.id("toji_gift_speed");
    static final net.minecraft.resources.Identifier GIFT_STEP = JJKFruits.id("toji_gift_step");
    static final net.minecraft.resources.Identifier GIFT_JUMP = JJKFruits.id("toji_gift_jump");
    static final net.minecraft.resources.Identifier GIFT_KNOCKBACK = JJKFruits.id("toji_gift_knockback");
    static final net.minecraft.resources.Identifier GIFT_EXPLOSION = JJKFruits.id("toji_gift_explosion");
    /** Heavenly Restriction durability: he takes only this fraction of every hit (75% reduction), never zero. */
    static final float DURABILITY_FACTOR = 0.25F;

    private TojiEvents() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> TojiTasks.tick());
        bus.addListener(ServerStoppingEvent.class, e -> TojiTasks.clear());
        bus.addListener(PlayerTickEvent.Post.class, TojiEvents::onPlayerTick);
        bus.addListener(EntityTickEvent.Post.class, TojiEvents::onEntityTick);
        // Runs even when Gojo's Infinity already cancelled the hit: the spear must get through.
        bus.addListener(EventPriority.HIGHEST, true, LivingIncomingDamageEvent.class, TojiEvents::onIncomingDamage);
        // Last: after every bonus (infusion, arms, domain damage) so the whole hit is cut down.
        bus.addListener(EventPriority.LOWEST, LivingIncomingDamageEvent.class, TojiEvents::onToughness);

        CursedPowers.addRefreshHook((player, data) -> applyGifts(player, data.has(Sorcerer.TOJI)));
    }

    /** Max health, attack damage, movement speed, step height, jump, knockback resistance (immunity to Slowness and Weakness in the tick). */
    private static void applyGifts(ServerPlayer player, boolean on) {
        modify(player, Attributes.MAX_HEALTH, GIFT_HEALTH, 10.0, AttributeModifier.Operation.ADD_VALUE, on);
        modify(player, Attributes.ATTACK_DAMAGE, GIFT_DAMAGE, 6.0, AttributeModifier.Operation.ADD_VALUE, on);
        modify(player, Attributes.MOVEMENT_SPEED, GIFT_SPEED, 0.35, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, on);
        modify(player, Attributes.STEP_HEIGHT, GIFT_STEP, 1.0, AttributeModifier.Operation.ADD_VALUE, on);
        modify(player, Attributes.JUMP_STRENGTH, GIFT_JUMP, 0.15, AttributeModifier.Operation.ADD_VALUE, on);
        modify(player, Attributes.KNOCKBACK_RESISTANCE, GIFT_KNOCKBACK, 0.8, AttributeModifier.Operation.ADD_VALUE, on);
        modify(player, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, GIFT_EXPLOSION, 0.8, AttributeModifier.Operation.ADD_VALUE, on);
        if (on) {
            player.setHealth(Math.min(player.getHealth(), player.getMaxHealth()));
        }
    }

    private static void modify(LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
                               net.minecraft.resources.Identifier id, double amount, AttributeModifier.Operation op, boolean on) {
        AttributeInstance inst = e.getAttribute(attr);
        if (inst == null) {
            return;
        }
        if (on) {
            inst.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
        } else {
            inst.removeModifier(id);
        }
    }

    /** A dropped copy of a weapon that was replaced by a newer one disappears. */
    private static void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof ItemEntity item && item.tickCount % 20 == 7 && item.level() instanceof ServerLevel level
            && TojiWeapons.kindOf(item.getItem()) != null && TojiWeapons.isStale(level.getServer(), item.getItem())) {
            item.discard();
        }
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.tickCount % 20 == 0) {
            TojiWeapons.reconcile(player);
        }
        if (player.tickCount % 10 != 0 || !CursedData.get(player).has(Sorcerer.TOJI)) {
            return;
        }
        // Heavenly Restriction: techniques cannot slow or weaken him.
        player.removeEffect(MobEffects.SLOWNESS);
        player.removeEffect(MobEffects.WEAKNESS);
    }

    /**
     * Heavenly Restriction durability: Toji takes a quarter of every hit (fire, magic, explosions, techniques, falls
     * ...), but he can still be killed. Only damage that bypasses invulnerability (the void, /kill) is not reduced.
     */
    private static void onToughness(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
            || !CursedData.get(victim).has(Sorcerer.TOJI)) {
            return;
        }
        event.setAmount(event.getAmount() * DURABILITY_FACTOR);
    }

    /**
     * Toji's melee with the Inverted Spear (cancels Infinity, turns off the victim's active toggles) or the Playful
     * Cloud (extra knockback). The hit is re-dealt with the weapon's own damage type. Fall damage is halved for Toji.
     */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        var src = event.getSource();

        if (victim instanceof Player && src.is(DamageTypeTags.IS_FALL) && CursedData.get((Player) victim).has(Sorcerer.TOJI)) {
            event.setAmount(event.getAmount() * 0.5F);
            return;
        }
        if (!(src.getEntity() instanceof ServerPlayer attacker) || src.getDirectEntity() != attacker || !src.is(DamageTypeTags.IS_PLAYER_ATTACK)) {
            return;
        }
        if (victim == attacker || !CursedData.get(attacker).has(Sorcerer.TOJI)) {
            return;
        }
        ItemStack held = attacker.getMainHandItem();
        boolean spear = held.is(TojiContent.INVERTED_SPEAR.get());
        boolean cloud = held.is(TojiContent.PLAYFUL_CLOUD.get());
        if (!spear && !cloud) {
            return;
        }
        ServerLevel level = (ServerLevel) attacker.level();
        float amount = event.getAmount();
        event.setCanceled(true);

        if (spear) {
            if (victim instanceof ServerPlayer target) {
                CursedData d = CursedData.get(target);
                d.infinity = false;
                d.floating = false;
                d.blueActive = false;
                d.markDirty();
                CursedPowers.sync(target);
                target.sendOverlayMessage(Component.translatable("message.jjkfruits.toji_spear_cancelled").withStyle(ChatFormatting.WHITE));
            }
            FX.burst(level, ParticleTypes.CRIT, victim.position().add(0, victim.getBbHeight() * 0.6, 0), 14, 0.3, 0.2);
            FX.line(level, FX.dust(0xE8E8E8, 0.8F), victim.position().add(0, 1, 0), victim.position().add(0, 1, 0).add(attacker.getLookAngle().scale(1.5)), 0.3);
            level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0F, 0.6F);
            victim.hurtServer(level, CursedPowers.damage(level, TojiKeys.INVERTED_SPEAR, attacker), amount);
        } else {
            Vec3 push = victim.position().subtract(attacker.position()).multiply(1, 0, 1);
            if (push.lengthSqr() < 1.0E-4) {
                push = attacker.getLookAngle().multiply(1, 0, 1);
            }
            push = push.normalize();
            FX.ring(level, FX.dust(0xF2F2F2, 1.0F), victim.position().add(0, 1, 0), push, 0.8, 18, 0);
            level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.2F, 0.8F);
            victim.hurtServer(level, CursedPowers.damage(level, TojiKeys.PLAYFUL_CLOUD, attacker), amount * 1.5F);
            victim.knockback(3.0, -push.x, -push.z);
            victim.hurtMarked = true;
        }
    }
}
