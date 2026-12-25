package com.jjkfruits.chars.nanami;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * The Ratio Technique. Every living thing Nanami looks at (within 8 blocks) shows a glowing yellow line at its 7:3 point
 * (70% of the body length down from the top), visible only to Nanami (drawn client side by
 * {@code client.RatioRenderer}). A melee hit that lands on that line is always a weak-point crit (x2 damage); so is every
 * third hit on the same target, and the line turns white and gold just before that hit. Counting restarts when you switch
 * target or wait too long. Hits blocked by the target's hurt cooldown (spam clicks) do not count.
 *
 * <p>The client needs the combo state and the last crit to draw that: they are kept in cursed-data vars
 * ({@link #VAR_TARGET} ...) and synced right away.
 */
public final class NanamiRatio {
    /** Hits on the same target count as one combo for this long (game ticks, 10 s). */
    private static final long WINDOW = 200;
    /** Yellow line color for the weak point. */
    public static final int WEAK_POINT_COLOR = 0xFFE040;

    /** Synced vars for the client: entity id of the combo target, hits so far, game time the combo expires. */
    public static final String VAR_TARGET = "nanami.ratio_target";
    public static final String VAR_HITS = "nanami.ratio_hits";
    public static final String VAR_UNTIL = "nanami.ratio_until";
    /** Synced vars for the client: game time and entity id of the last weak-point crit (for the flash). */
    public static final String VAR_FLASH_TIME = "nanami.ratio_flash";
    public static final String VAR_FLASH_TARGET = "nanami.ratio_flash_target";

    private static final Map<UUID, Combo> COMBOS = new HashMap<>();

    private static final class Combo {
        UUID target;
        int hits;
        long last;
    }

    private NanamiRatio() {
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
        // This event fires before the hurt cooldown check: a click during the target's invulnerability frames deals
        // nothing, so it must not count towards the combo or eat the third-hit crit.
        if (target.invulnerableTime > 10 && !event.getSource().is(DamageTypeTags.BYPASSES_COOLDOWN)) {
            return;
        }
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
            weakPoint(attacker, target);
            attacker.sendOverlayMessage(Component.translatable("message.jjkfruits.nanami.weak_point").withColor(WEAK_POINT_COLOR));
        }
        CursedData data = CursedData.get(attacker);
        data.setVar(VAR_TARGET, target.getId());
        data.setVar(VAR_HITS, combo.hits);
        data.setVar(VAR_UNTIL, now + WINDOW);
        CursedPowers.sync(attacker);
    }

    /**
     * A weak-point crit by {@code attacker} on {@code target}: a burst of light at the 7:3 point and a crit sound for
     * everyone, and the white flash of the ratio line on the attacker's screen (synced vars, see the client renderer).
     */
    static void weakPoint(ServerPlayer attacker, LivingEntity target) {
        ServerLevel level = (ServerLevel) attacker.level();
        AABB box = target.getBoundingBox();
        double y = NanamiAim.weakY(box);
        for (Vec3 p : NanamiAim.ring(box, y, 0.25)) {
            FX.point(level, FX.dust(WEAK_POINT_COLOR, 1.2F), p);
        }
        // the cut lies on the weak line itself, a little wider than the body
        Vec3 at = new Vec3(target.getX(), y, target.getZ());
        Vec3 side = Vec3.directionFromRotation(0, attacker.getYRot() + 90).scale(box.getXsize() * 0.5 + 0.9);
        Vfx.cut(level, at.subtract(side), at.add(side), WEAK_POINT_COLOR, 9);
        Vfx.burst(level, at, 1.1F, WEAK_POINT_COLOR, 6);
        FX.burst(level, ParticleTypes.CRIT, at, 6, 0.3, 0.12);
        FX.sound(level, at, ModSounds.SLASH, 1.1F, 0.9F);
        FX.sound(level, at, ModSounds.IMPACT, 0.9F, 1.3F);
        CursedData data = CursedData.get(attacker);
        data.setVar(VAR_FLASH_TIME, level.getGameTime());
        data.setVar(VAR_FLASH_TARGET, target.getId());
        CursedPowers.sync(attacker);
    }
}
