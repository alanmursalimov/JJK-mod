package com.jjkfruits.core;

import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Cursed Energy Infusion (shared toggle): cursed energy is run through the held weapon. While on, melee hits with a
 * weapon deal +60% and +4 damage and cost {@link #COST_PER_HIT} each; the toggle also drains a little every second
 * and turns off at 0 cursed energy. The weapon aura is drawn on the client (client/InfusionAura).
 */
public final class CursedInfusion {
    /** Synced CursedData var: 1 while the infusion is on. */
    public static final String VAR = "core.infusion";
    public static final float DAMAGE_FACTOR = 1.6F;
    public static final float DAMAGE_FLAT = 4.0F;
    public static final float COST_PER_HIT = 40.0F;
    /** Drain while on: 8 cursed energy per second (regeneration is 60/s). */
    public static final float DRAIN_PER_TICK = 0.4F;

    private CursedInfusion() {
    }

    static void register(IEventBus bus) {
        bus.addListener(PlayerTickEvent.Post.class, CursedInfusion::onPlayerTick);
        // LOW: after the other bonuses (Sukuna's four-arm strike adds its arms first), so the whole hit is infused.
        bus.addListener(EventPriority.LOW, LivingIncomingDamageEvent.class, CursedInfusion::onIncomingDamage);
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> CursedData.get(e.getEntity()).removeVar(VAR));
    }

    public static boolean isOn(CursedData data) {
        return data.getVar(VAR, 0.0) > 0.0;
    }

    /** Swords, axes, spears, tridents, maces and every other item with a weapon component (the mod's weapons too). */
    public static boolean isWeapon(ItemStack stack) {
        // tools get a weapon component too (vanilla gives every tool one): mining tools are not weapons here
        if (stack.isEmpty() || stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES)) {
            return false;
        }
        return stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(ItemTags.SPEARS)
            || stack.is(Items.TRIDENT) || stack.is(Items.MACE)
            || stack.has(DataComponents.WEAPON) || stack.has(DataComponents.PIERCING_WEAPON) || stack.has(DataComponents.KINETIC_WEAPON);
    }

    /** A weapon in either hand. */
    public static boolean holdsWeapon(Player player) {
        return isWeapon(player.getMainHandItem()) || isWeapon(player.getOffhandItem());
    }

    /** The aura colour: the player's (first) fruit colour. */
    public static int color(CursedData data) {
        java.util.List<Sorcerer> owned = data.owned();
        return owned.isEmpty() ? 0x4A5CFF : owned.get(0).color;
    }

    static void set(ServerPlayer player, CursedData data, boolean on) {
        if (on) {
            data.setVar(VAR, 1.0);
        } else {
            data.removeVar(VAR);
        }
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (!isOn(data)) {
            return;
        }
        if (!SharedTechniques.hasCursedEnergy(data) || !player.isAlive()) {
            set(player, data, false);
            return;
        }
        if (!player.isCreative() && (data.energy <= 0.5F || !data.trySpend(DRAIN_PER_TICK))) {
            set(player, data, false);
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.infusion_out").withStyle(ChatFormatting.GRAY));
            ServerLevel level = (ServerLevel) player.level();
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6F, 1.4F);
        }
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker) || event.getSource().getDirectEntity() != attacker
            || !event.getSource().is(DamageTypes.PLAYER_ATTACK)) {
            return;
        }
        CursedData data = CursedData.get(attacker);
        // the main hand must hold a weapon; Sukuna's four arms also strike with an off-hand weapon
        boolean armed = isWeapon(attacker.getMainHandItem()) || (data.sukuna && isWeapon(attacker.getOffhandItem()));
        if (!isOn(data) || !armed || !SharedTechniques.hasCursedEnergy(data)) {
            return;
        }
        if (!attacker.isCreative() && !data.trySpend(COST_PER_HIT)) {
            set(attacker, data, false);
            attacker.sendOverlayMessage(Component.translatable("message.jjkfruits.infusion_out").withStyle(ChatFormatting.GRAY));
            return;
        }
        event.setAmount(event.getAmount() * DAMAGE_FACTOR + DAMAGE_FLAT);

        LivingEntity target = event.getEntity();
        ServerLevel level = (ServerLevel) attacker.level();
        Vec3 c = target.position().add(0, target.getBbHeight() * 0.55, 0);
        int color = color(data);
        FX.burst(level, FX.dust(color, 0x0B0B2E, 1.3F), c, 18, 0.35, 0.05);
        FX.burst(level, FX.dust(0x0A0A1E, 1.6F), c, 10, 0.3, 0.02);
        FX.burst(level, ParticleTypes.SOUL_FIRE_FLAME, c, 10, 0.25, 0.06);
        // a dark slash trace through the target, across the attacker's view
        Vec3 look = attacker.getLookAngle();
        Vec3 side = new Vec3(-look.z, 0, look.x);
        side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 a = c.add(side.scale(0.8)).add(up.scale(0.45));
        Vec3 b = c.subtract(side.scale(0.8)).subtract(up.scale(0.45));
        FX.line(level, FX.dust(color, 0.9F), a, b, 0.12);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.2F, 0.7F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 0.9F, 0.6F);
    }
}
