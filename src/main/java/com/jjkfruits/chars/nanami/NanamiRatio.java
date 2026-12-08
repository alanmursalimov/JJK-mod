package com.jjkfruits.chars.nanami;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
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
 * The Ratio Technique: every third melee hit on the same target lands on its "7:3" weak point (x2 damage, a yellow
 * line across the target, a crit sound). Counting restarts when you switch target or wait too long.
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

    /** Melee hits by a Nanami player: count them and make every third one a weak-point crit. */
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
        if (combo.hits % 3 == 0) {
            event.setAmount(event.getAmount() * 2.0F);
            weakPoint((ServerLevel) attacker.level(), target);
        }
    }

    /** The visual and audible part of a weak-point crit: a yellow line across the target, and a crit sound. */
    static void weakPoint(ServerLevel level, LivingEntity target) {
        AABB box = target.getBoundingBox();
        Vec3 from = new Vec3(box.minX, box.minY + box.getYsize() * 0.7, box.minZ);
        Vec3 to = new Vec3(box.maxX, box.minY + box.getYsize() * 0.3, box.maxZ);
        FX.line(level, FX.dust(WEAK_POINT_COLOR, 1.1F), from, to, 0.12);
        FX.burst(level, ParticleTypes.CRIT, target.position().add(0, target.getBbHeight() * 0.5, 0), 6, 0.3, 0.1);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.4F);
    }
}
