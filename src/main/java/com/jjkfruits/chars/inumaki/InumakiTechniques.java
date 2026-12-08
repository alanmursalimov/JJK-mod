package com.jjkfruits.chars.inumaki;

import java.util.List;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Toge Inumaki's cursed speech. Each command is a technique of its own (cycle order = registration order) and costs
 * no cursed energy: it costs throat strain instead (see {@link InumakiVoice}).
 */
public final class InumakiTechniques {
    /** Effect applied to one victim. {@code weak} = player or boss: half duration. */
    interface Effect {
        void apply(ServerLevel level, ServerPlayer caster, LivingEntity victim, boolean weak);
    }

    /** "Don't move!": victims are frozen for 3 s (6 s would be too much to hold a boss). */
    public static final Technique DONT_MOVE = command("dont_move", "dont_move", 12, (level, caster, v, weak) -> {
        int ticks = weak ? 30 : 60;
        v.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 255, false, false, true));
        InumakiTasks.add(new InumakiTasks.Freeze(v, ticks));
    });

    /** "Blast away!": a huge push away from Inumaki. */
    public static final Technique BLAST_AWAY = command("blast_away", "blast_away", 15, (level, caster, v, weak) -> {
        double power = weak ? 1.6 : 3.2;
        v.knockback(power, caster.getX() - v.getX(), caster.getZ() - v.getZ());
        v.setDeltaMovement(v.getDeltaMovement().add(0, 0.4, 0));
        v.hurtMarked = true;
    });

    /** "Crush!": 15 damage and a slam toward the ground. */
    public static final Technique CRUSH = command("crush", "crush", 20, (level, caster, v, weak) -> {
        v.hurtServer(level, CursedPowers.damage(level, CursedPowers.CURSED_TECHNIQUE, caster), 15.0F);
        v.setDeltaMovement(0, -2.2, 0);
        v.hurtMarked = true;
    });

    /** "Sleep!": Blindness and Slowness for 6 s; mobs forget whom they were fighting. */
    public static final Technique SLEEP = command("sleep", "sleep", 15, (level, caster, v, weak) -> {
        int ticks = weak ? 60 : 120;
        v.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0, false, true, true));
        v.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 1, false, true, true));
        if (v instanceof Mob m) {
            InumakiTasks.add(new InumakiTasks.Sleep(m, ticks));
        }
    });

    /** "Run away!": mobs flee from Inumaki for 8 s; players are pushed back and get Speed. */
    public static final Technique RUN_AWAY = command("run_away", "run_away", 15, (level, caster, v, weak) -> {
        int ticks = weak ? 80 : 160;
        if (v instanceof Mob m) {
            InumakiTasks.add(new InumakiTasks.Flee(m, caster, ticks));
        } else {
            v.knockback(weak ? 0.8 : 1.2, caster.getX() - v.getX(), caster.getZ() - v.getZ());
            v.hurtMarked = true;
        }
        v.addEffect(new MobEffectInstance(MobEffects.SPEED, ticks, 1, false, true, true));
    });

    /** "Explode!": a small blast at each victim (no block damage), 10 damage. Highest strain. */
    public static final Technique EXPLODE = command("explode", "explode", 35, (level, caster, v, weak) -> {
        Vec3 at = v.position().add(0, v.getBbHeight() * 0.5, 0);
        FX.burst(level, ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0);
        FX.burst(level, ParticleTypes.EXPLOSION, at, 6, 0.5, 0.05);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 1.0F);
        v.hurtServer(level, CursedPowers.damage(level, CursedPowers.CURSED_TECHNIQUE, caster), 10.0F);
    });

    private InumakiTechniques() {
    }

    public static void init() {
    }

    private static Technique command(String id, String line, int strain, Effect effect) {
        return Techniques.register(new Technique(id, Sorcerer.INUMAKI) {
            @Override
            public int cooldown(ServerPlayer p, CursedData d) {
                return 30;
            }

            @Override
            public boolean activate(ServerPlayer player, CursedData data) {
                ServerLevel level = (ServerLevel) player.level();
                List<LivingEntity> victims = InumakiVoice.cone(player);
                boolean big = victims.stream().anyMatch(InumakiVoice::isPlayerOrBoss);
                InumakiVoice.speak(player, line, victims);
                for (LivingEntity v : victims) {
                    effect.apply(level, player, v, InumakiVoice.isPlayerOrBoss(v));
                }
                InumakiVoice.addStrain(player, data, big ? strain * 2 : strain);
                return true;
            }
        });
    }
}
