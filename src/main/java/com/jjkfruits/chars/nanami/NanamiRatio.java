package com.jjkfruits.chars.nanami;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * The Ratio Technique. Every living thing in front of Nanami (within 8 blocks) shows a yellow line at its 7:3 point
 * (70% of the body length down from the top), visible only to Nanami. A melee hit that lands on that line is always a
 * weak-point crit (x2 damage); so is every third hit on the same target, and the line turns bright white and gold
 * just before that hit. Counting restarts when you switch target or wait too long.
 */
public final class NanamiRatio {
    /** Hits on the same target count as one combo for this long (game ticks, 10 s). */
    private static final long WINDOW = 200;
    /** Yellow line color for the weak point. */
    static final int WEAK_POINT_COLOR = 0xFFE040;

    private static final Map<UUID, Combo> COMBOS = new HashMap<>();

    private static final class Combo {
        UUID target;
        int hits;
        long last;
    }

    private NanamiRatio() {
    }

    /** Whether the next melee hit of this player on this target is the third one of its combo. */
    private static boolean nextHitCrits(ServerPlayer attacker, LivingEntity target) {
        Combo combo = COMBOS.get(attacker.getUUID());
        if (combo == null || !target.getUUID().equals(combo.target) || attacker.level().getGameTime() - combo.last > WINDOW) {
            return false;
        }
        return (combo.hits + 1) % 3 == 0;
    }

    /** Melee hits by a Nanami player: a hit on the weak-point line or every third hit is a weak-point crit. */
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker)
            || event.getSource().getDirectEntity() != attacker
            || !event.getSource().is(DamageTypes.PLAYER_ATTACK)
            || !CursedData.get(attacker).has(Sorcerer.NANAMI)) {
            return;
        }
        LivingEntity target = event.getEntity();
        long now = attacker.level().getGameTime();
        Combo combo = COMBOS.computeIfAbsent(attacker.getUUID(), k -> new Combo());
        if (!target.getUUID().equals(combo.target) || now - combo.last > WINDOW) {
            combo.target = target.getUUID();
            combo.hits = 0;
        }
        combo.hits++;
        combo.last = now;
        boolean cycle = combo.hits % 3 == 0;
        boolean aimed = NanamiAim.aimsAtWeakPoint(attacker, target);
        if (cycle || aimed) {
            combo.hits = 0;
            event.setAmount(event.getAmount() * 2.0F);
            weakPoint((ServerLevel) attacker.level(), target);
            attacker.sendOverlayMessage(Component.translatable("message.jjkfruits.nanami.weak_point").withColor(WEAK_POINT_COLOR));
        }
    }

    /** The visual and audible part of a weak-point crit: a bright line around the target at the 7:3 point, and a crit sound. */
    static void weakPoint(ServerLevel level, LivingEntity target) {
        AABB box = target.getBoundingBox();
        double y = NanamiAim.weakY(box);
        for (Vec3 p : NanamiAim.ring(box, y, 0.1)) {
            FX.point(level, FX.dust(0xFFFFFF, 1.2F), p);
        }
        for (Vec3 p : NanamiAim.ring(box, y, 0.2)) {
            FX.point(level, FX.dust(WEAK_POINT_COLOR, 1.4F), p.add(0, 0.04, 0));
            FX.point(level, FX.dust(WEAK_POINT_COLOR, 1.4F), p.add(0, -0.04, 0));
        }
        FX.burst(level, ParticleTypes.CRIT, new Vec3(target.getX(), y, target.getZ()), 10, 0.3, 0.12);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.4F);
    }

    /**
     * The 7:3 line for Nanami only: when he looks at a living entity within 8 blocks, a horizontal band of yellow dust
     * circles it at the weak point. On the hit that will crit (every third), the band is white and gold and sparks.
     * Particles go to him alone ({@code sendParticles(player, ...)}). Called every few ticks.
     */
    static void preview(ServerPlayer player) {
        LivingEntity target = NanamiAim.lookedLiving(player, NanamiAim.RATIO_RANGE);
        if (target == null) {
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        AABB box = target.getBoundingBox();
        double y = NanamiAim.weakY(box);
        double tol = NanamiAim.weakTolerance(box);
        boolean crit = nextHitCrits(player, target);
        ParticleOptions center = crit ? FX.dust(0xFFFFFF, 1.1F) : FX.dust(WEAK_POINT_COLOR, 0.8F);
        ParticleOptions edge = crit ? FX.dust(0xFFD000, 0.9F) : FX.dust(0xFFF2A0, 0.5F);
        double step = crit ? 0.14 : 0.2;
        for (Vec3 p : NanamiAim.ring(box, y, step)) {
            send(player, level, center, p);
        }
        for (Vec3 p : NanamiAim.ring(box, y, step * 2)) {
            send(player, level, edge, p.add(0, tol, 0));
            send(player, level, edge, p.add(0, -tol, 0));
        }
        if (crit) {
            level.sendParticles(player, ParticleTypes.END_ROD, true, true, target.getX(), y, target.getZ(), 2, box.getXsize() * 0.5, 0.05,
                box.getZsize() * 0.5, 0.01);
        }
    }

    private static void send(ServerPlayer player, ServerLevel level, ParticleOptions particle, Vec3 at) {
        level.sendParticles(player, particle, true, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
    }
}
