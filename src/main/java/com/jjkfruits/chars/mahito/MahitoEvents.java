package com.jjkfruits.chars.mahito;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.summons.Summons;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Game-bus logic for Mahito: the touch of Idle Transfiguration, blade arms, true form, soul immunity. */
public final class MahitoEvents {
    /** Transfiguration only reaches mobs up to this max health. */
    public static final float TRANSFIGURE_MAX_HEALTH = 30.0F;
    public static final float TOUCH_DAMAGE = 20.0F;

    private static final Identifier BLADE_DAMAGE = JJKFruits.id("mahito_blade_damage");
    private static final Identifier BLADE_REACH = JJKFruits.id("mahito_blade_reach");
    /** Blade arms drain this much cursed energy per second. */
    public static final float BLADE_DRAIN = 12.0F;

    private MahitoEvents() {
    }

    public static void register(IEventBus bus) {
        // Up to 1.0.14 the hands were block displays: drop those that a crash left in a saved world.
        bus.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, e -> {
            if (e.loadedFromDisk() && e.getEntity().entityTags().contains("jjkfruits_mahito_hand")) {
                e.setCanceled(true);
            }
        });
        bus.addListener(ServerTickEvent.Post.class, e -> MahitoTasks.tick());
        bus.addListener(ServerStoppingEvent.class, e -> MahitoTasks.clear());
        bus.addListener(PlayerTickEvent.Post.class, MahitoEvents::onPlayerTick);
        bus.addListener(EventPriority.HIGHEST, true, LivingIncomingDamageEvent.class, MahitoEvents::onIncomingDamage);
        bus.addListener(LivingDamageEvent.Post.class, MahitoEvents::onDamaged);

        CursedPowers.addRefreshHook((player, data) -> {
            boolean blade = data.has(Sorcerer.MAHITO) && data.getVar(MahitoKeys.BLADE, 0) > 0;
            modify(player, Attributes.ATTACK_DAMAGE, BLADE_DAMAGE, 8.0, AttributeModifier.Operation.ADD_VALUE, blade);
            modify(player, Attributes.ENTITY_INTERACTION_RANGE, BLADE_REACH, 1.5, AttributeModifier.Operation.ADD_VALUE, blade);
        });
    }

    private static void modify(LivingEntity e, Holder<Attribute> attr, Identifier id, double amount, AttributeModifier.Operation op, boolean on) {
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

    /** Blade arms: flesh particles, the drain of cursed energy each second, and the end of the true form. */
    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (!data.has(Sorcerer.MAHITO)) {
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        long now = level.getGameTime();
        if (data.getVar(MahitoKeys.BLADE, 0) > 0) {
            if (player.tickCount % 4 == 0) {
                Vec3 hand = player.position().add(0, 1.1, 0).add(player.getLookAngle().scale(0.6));
                FX.point(level, FX.dust(0x6B1E1E, 0.9F), hand.add(level.getRandom().nextGaussian() * 0.2, level.getRandom().nextGaussian() * 0.2, level.getRandom().nextGaussian() * 0.2));
                FX.point(level, ParticleTypes.CRIMSON_SPORE, hand);
            }
            if (player.tickCount % 20 == 0 && !player.isCreative()) {
                if (!data.trySpend(BLADE_DRAIN)) {
                    data.setVar(MahitoKeys.BLADE, 0);
                    CursedPowers.refresh(player);
                    player.sendOverlayMessage(Component.translatable("message.jjkfruits.mahito_blade_off").withStyle(ChatFormatting.GRAY));
                }
            }
        }
        if (data.getVar(MahitoKeys.TRUE_UNTIL, 0) > 0 && now >= data.getVar(MahitoKeys.TRUE_UNTIL, 0)) {
            data.removeVar(MahitoKeys.TRUE_UNTIL);
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.mahito_true_ends").withStyle(ChatFormatting.GRAY));
        }
    }

    /**
     * The touch: after Idle Transfiguration is primed, the next melee hit reshapes the victim's soul (20 damage that
     * ignores armor). A non-boss mob of at most 30 max health is transfigured instead when Summons can do it.
     */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        var src = event.getSource();
        if (!(src.getEntity() instanceof ServerPlayer mahito) || src.getDirectEntity() != mahito || !src.is(DamageTypeTags.IS_PLAYER_ATTACK)) {
            return;
        }
        CursedData data = CursedData.get(mahito);
        if (!data.has(Sorcerer.MAHITO) || event.getEntity() == mahito) {
            return;
        }
        long now = mahito.level().getGameTime();
        if (data.getVar(MahitoKeys.TOUCH_UNTIL, 0) <= now) {
            return;
        }
        data.removeVar(MahitoKeys.TOUCH_UNTIL);
        event.setCanceled(true);
        LivingEntity victim = event.getEntity();
        ServerLevel level = (ServerLevel) mahito.level();
        // as tall as the body it takes hold of
        Vec3 c = victim.position().add(0, victim.getBbHeight() * 0.5, 0);
        Vfx.burst(level, c, Math.max(1.2F, victim.getBbHeight() * 0.8F), 0x101820, 12);
        Vfx.wave(level, victim.position(), victim.getBbWidth() + 1.2F, Sorcerer.MAHITO.color, 10);
        FX.burst(level, ParticleTypes.SCULK_SOUL, c, 12, 0.4, 0.1);
        FX.sound(level, c, ModSounds.SOUL, 1.6F, 0.8F);

        if (isTransfigurable(victim) && Summons.transfigure(mahito, victim)) {
            return;
        }
        soulHit(mahito, victim, TOUCH_DAMAGE);
    }

    /** Non-boss, non-player mobs of at most 30 max health. */
    public static boolean isTransfigurable(LivingEntity victim) {
        return victim instanceof Mob
            && !(victim instanceof Player)
            && !(victim instanceof EnderDragon)
            && !(victim instanceof WitherBoss)
            && !(victim instanceof com.jjkfruits.sukuna.boss.SukunaShadow)
            && !(victim instanceof com.jjkfruits.curse.CurseBase curse && curse.grade() == com.jjkfruits.curse.CurseGrade.SPECIAL)
            && victim.getMaxHealth() <= TRANSFIGURE_MAX_HEALTH;
    }

    /**
     * Hit the soul: {@code amount} damage with the soul damage type. Players who own the Sukuna fruit are immune
     * (Sukuna protects the soul). Returns false when the hit was rejected.
     */
    public static boolean soulHit(ServerPlayer mahito, LivingEntity victim, float amount) {
        if (victim instanceof ServerPlayer target && CursedData.get(target).has(Sorcerer.SUKUNA)) {
            mahito.sendOverlayMessage(Component.translatable("message.jjkfruits.sukuna_rejects").withStyle(ChatFormatting.RED));
            target.sendOverlayMessage(Component.translatable("message.jjkfruits.sukuna_rejects").withStyle(ChatFormatting.RED));
            return false;
        }
        ServerLevel level = (ServerLevel) mahito.level();
        victim.hurtServer(level, CursedPowers.damage(level, MahitoKeys.SOUL, mahito), amount);
        return true;
    }

    /** True form: everything done to Mahito heals him a little afterwards. */
    private static void onDamaged(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getInflictedDamage() <= 0) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (!data.has(Sorcerer.MAHITO) || data.getVar(MahitoKeys.TRUE_UNTIL, 0) <= player.level().getGameTime()) {
            return;
        }
        player.heal(Math.max(0.5F, event.getInflictedDamage() * 0.15F));
    }
}
