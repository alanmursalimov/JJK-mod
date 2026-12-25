package com.jjkfruits.domain;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.network.HandSignPayload;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The moment before a domain: the caster forms their hand sign, then the domain technique is used for real, with
 * every check made again. Energy and cooldown are only taken then, so a broken sign costs nothing.
 */
public final class HandSign {
    public static final int TICKS = 30;

    private static final class Cast {
        final Technique technique;
        final ServerLevel level;
        int age;

        Cast(Technique technique, ServerLevel level) {
            this.technique = technique;
            this.level = level;
        }
    }

    private static final Map<UUID, Cast> CASTS = new HashMap<>();

    private HandSign() {
    }

    static void registerGameEvents(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> tick(e.getServer().getPlayerList()::getPlayer));
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> CASTS.remove(e.getEntity().getUUID()));
        bus.addListener(ServerStoppingEvent.class, e -> CASTS.clear());
    }

    public static boolean isForming(ServerPlayer player) {
        return CASTS.containsKey(player.getUUID());
    }

    /** Everyone who sees this entity sees it form the sign. */
    public static void show(LivingEntity caster, Sorcerer sign, int ticks) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(caster, new HandSignPayload(caster.getId(), sign, ticks));
    }

    public static void begin(ServerPlayer player, Technique technique) {
        CASTS.put(player.getUUID(), new Cast(technique, player.level()));
        show(player, technique.owner, TICKS);
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, TICKS, 3, false, false, false));
        FX.sound(player.level(), player.position(), ModSounds.SIGN, 1.4F, 1.0F);
        Vfx.wave(player.level(), player.position(), 2.4F, technique.owner.color, 14);
    }

    private static void tick(java.util.function.Function<UUID, ServerPlayer> players) {
        for (UUID id : java.util.List.copyOf(CASTS.keySet())) {
            Cast cast = CASTS.get(id);
            ServerPlayer p = players.apply(id);
            if (p == null || !p.isAlive() || p.level() != cast.level || DomainManager.isParalyzed(p)) {
                CASTS.remove(id);
                if (p != null) {
                    show(p, cast.technique.owner, 0);
                }
                continue;
            }
            Vec3 c = p.position().add(0, 1.2, 0);
            FX.implode(cast.level, FX.dust(cast.technique.owner.color, 1.2F), c, 1.5 + 2.5 * cast.age / TICKS, 6);
            if (cast.age % 10 == 0) {
                FX.ring(cast.level, ParticleTypes.END_ROD, p.position().add(0, 0.1, 0), 1.0 + cast.age * 0.08, 14);
            }
            if (++cast.age >= TICKS) {
                CursedPowers.finishSign(p, cast.technique);
                CASTS.remove(id);
            }
        }
    }
}
