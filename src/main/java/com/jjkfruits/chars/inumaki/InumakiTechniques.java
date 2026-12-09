package com.jjkfruits.chars.inumaki;

import java.util.List;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/**
 * Toge Inumaki's cursed speech. Each command is a technique of its own (cycle order = registration order) and costs
 * no cursed energy: it costs throat strain instead (see {@link InumakiVoice}). Every command reaches an 80 degree cone,
 * 30 blocks ahead; sneaking while speaking sends it out in all directions (14 blocks). Players and bosses ("weak")
 * get half the strength, and cost more strain.
 */
public final class InumakiTechniques {
    /** Effect applied to one victim. {@code weak} = player or boss: about half the strength. */
    interface Effect {
        void apply(ServerLevel level, ServerPlayer caster, LivingEntity victim, boolean weak);
    }

    /** Extra action of a command that is not about one victim (projectiles, the cost to the speaker). */
    interface Extra {
        void run(ServerLevel level, ServerPlayer caster, CursedData data, boolean around);
    }

    private static int potion(boolean weak, int strong, int weakTicks) {
        return weak ? weakTicks : strong;
    }

    private static void hurt(ServerLevel level, ServerPlayer caster, LivingEntity v, float amount) {
        v.hurtServer(level, CursedPowers.damage(level, CursedPowers.CURSED_TECHNIQUE, caster), amount);
    }

    /** "Don't move!": victims are held for 7 s (3 s for players and bosses): no movement, no mining, no hitting. */
    public static final Technique DONT_MOVE = command("dont_move", 8, 40, (level, caster, v, weak) -> {
        int ticks = potion(weak, 140, 60);
        v.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 255, false, false, true));
        v.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 4, false, false, true));
        v.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, ticks, 4, false, false, true));
        InumakiTasks.add(new InumakiTasks.Freeze(v, ticks));
        InumakiTasks.add(new InumakiTasks.Aura(v, ticks, InumakiVoice.VOICE_PURPLE));
    });

    /** "Blast away!": a huge push away from Inumaki, damage, and extra damage when they hit a wall. */
    public static final Technique BLAST_AWAY = command("blast_away", 10, 40, (level, caster, v, weak) -> {
        double power = weak ? 2.6 : 4.8;
        v.knockback(power, caster.getX() - v.getX(), caster.getZ() - v.getZ());
        v.setDeltaMovement(v.getDeltaMovement().add(0, weak ? 0.5 : 0.8, 0));
        v.hurtMarked = true;
        hurt(level, caster, v, weak ? 4.0F : 8.0F);
        InumakiTasks.add(new InumakiTasks.WallSlam(level, caster, v, weak ? 6.0F : 12.0F));
        Vec3 c = v.position().add(0, v.getBbHeight() * 0.5, 0);
        FX.burst(level, ParticleTypes.CLOUD, c, 14, 0.4, 0.2);
    });

    /** "Crush!": heavy damage and an invisible weight pins the victim to the ground for 3 s. */
    public static final Technique CRUSH = command("crush", 12, 50, (level, caster, v, weak) -> {
        hurt(level, caster, v, weak ? 10.0F : 24.0F);
        v.setDeltaMovement(0, -2.4, 0);
        v.hurtMarked = true;
        int ticks = potion(weak, 80, 40);
        v.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 3, false, false, true));
        InumakiTasks.add(new InumakiTasks.Press(level, v, ticks));
        Vec3 feet = v.position().add(0, 0.1, 0);
        FX.burst(level, ParticleTypes.EXPLOSION, feet, 1, 0, 0);
        FX.ring(level, FX.dust(InumakiVoice.VOICE_DARK, 1.8F), feet, 1.4, 22);
        level.playSound(null, feet.x, feet.y, feet.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.0F, 0.5F);
    });

    /** "Sleep!": Blindness, Slowness and Weakness for 12 s (5 s for players and bosses). Mobs stop moving and fighting. */
    public static final Technique SLEEP = command("sleep", 10, 50, (level, caster, v, weak) -> {
        int ticks = potion(weak, 240, 100);
        v.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0, false, true, true));
        v.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, weak ? 3 : 6, false, true, true));
        v.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 4, false, true, true));
        v.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, ticks, 4, false, true, true));
        if (weak) {
            v.addEffect(new MobEffectInstance(MobEffects.NAUSEA, ticks, 0, false, true, true));
        }
        if (v instanceof Mob m) {
            InumakiTasks.add(new InumakiTasks.Freeze(m, ticks));
            InumakiTasks.add(new InumakiTasks.Sleep(m, ticks));
        }
        InumakiTasks.add(new InumakiTasks.Aura(v, ticks, 0x6A7CFF));
    });

    /** "Run away!": mobs flee for 12 s; players are forced to run away from Inumaki for 2.5 s. Everyone gets Speed. */
    public static final Technique RUN_AWAY = command("run_away", 8, 40, (level, caster, v, weak) -> {
        int ticks = potion(weak, 240, 50);
        if (v instanceof Mob m) {
            InumakiTasks.add(new InumakiTasks.Flee(m, caster, ticks));
        } else {
            InumakiTasks.add(new InumakiTasks.Repel(v, caster, ticks, 0.55));
        }
        v.addEffect(new MobEffectInstance(MobEffects.SPEED, ticks, 2, false, true, true));
        InumakiTasks.add(new InumakiTasks.Aura(v, Math.min(ticks, 60), 0xFFE070));
    });

    /** "Explode!": a blast at each victim (no block damage): 18 damage (10 for players and bosses), fire and a shove. */
    public static final Technique EXPLODE = command("explode", 20, 60, (level, caster, v, weak) -> {
        Vec3 at = v.position().add(0, v.getBbHeight() * 0.5, 0);
        FX.burst(level, ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0);
        FX.burst(level, ParticleTypes.EXPLOSION, at, 8, 0.7, 0.05);
        FX.explode(level, FX.dust(InumakiVoice.VOICE_PURPLE, 1.8F), at, 40, 0.8);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.4F, 0.9F);
        hurt(level, caster, v, weak ? 10.0F : 18.0F);
        Vec3 away = v.position().subtract(caster.position());
        Vec3 flat = new Vec3(away.x, 0, away.z);
        if (flat.lengthSqr() > 1.0E-4) {
            v.setDeltaMovement(v.getDeltaMovement().add(flat.normalize().scale(weak ? 0.6 : 1.1)).add(0, 0.5, 0));
            v.hurtMarked = true;
        }
        v.setRemainingFireTicks(weak ? 40 : 80);
    });

    /** "Twist!": heavy damage, and the victim is spun around for a second with Nausea. */
    public static final Technique TWIST = command("twist", 14, 50, (level, caster, v, weak) -> {
        hurt(level, caster, v, weak ? 12.0F : 20.0F);
        int ticks = potion(weak, 30, 20);
        v.addEffect(new MobEffectInstance(MobEffects.NAUSEA, potion(weak, 200, 100), 0, false, true, true));
        v.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, potion(weak, 100, 50), 2, false, true, true));
        InumakiTasks.add(new InumakiTasks.Freeze(v, ticks));
        InumakiTasks.add(new InumakiTasks.Spin(level, v, ticks, weak ? 40.0F : 62.0F));
        Vec3 c = v.position().add(0, v.getBbHeight() * 0.5, 0);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.3F, 0.6F);
        FX.burst(level, ParticleTypes.CRIT, c, 20, 0.5, 0.5);
    });

    /** "Plummet!": the victim is thrown up and slammed down; damage grows with the height, plus a shockwave. */
    public static final Technique PLUMMET = command("plummet", 14, 60, (level, caster, v, weak) ->
        InumakiTasks.add(new InumakiTasks.Plummet(level, caster, v, weak)));

    /** "Come here!": victims are dragged through the air to Inumaki and are left winded for a moment. */
    public static final Technique COME_HERE = command("come_here", 8, 40, (level, caster, v, weak) -> {
        InumakiTasks.add(new InumakiTasks.Pull(level, caster, v, weak ? 0.65 : 1.0));
        v.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, potion(weak, 60, 30), 2, false, true, true));
    });

    /**
     * "Stop!": every projectile in the cone is frozen in mid-air for 3 s (fireballs and the like are cancelled when it
     * ends), and living things are halted for 2 s.
     */
    public static final Technique STOP = command("stop", 6, 30, (level, caster, v, weak) -> {
        int ticks = potion(weak, 50, 30);
        v.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 255, false, false, true));
        InumakiTasks.add(new InumakiTasks.Freeze(v, ticks));
        InumakiTasks.add(new InumakiTasks.Aura(v, ticks, 0xFFFFFF));
    }, 100, (level, caster, data, around) -> {
        List<Projectile> shots = InumakiVoice.area(caster, around, Projectile.class, p -> p.getOwner() != caster);
        for (Projectile p : shots) {
            InumakiTasks.add(new InumakiTasks.Hold(level, p, 60));
            FX.burst(level, ParticleTypes.ENCHANT, p.position(), 12, 0.4, 0.5);
            FX.burst(level, ParticleTypes.END_ROD, p.position(), 5, 0.2, 0.05);
        }
        if (!shots.isEmpty()) {
            level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.2F, 0.6F);
        }
    });

    /**
     * "Die!": the strongest word. 40 damage (14 and Wither for players and bosses), but it needs a throat that is
     * almost clear (strain 25 or less), adds 70 strain, hurts Inumaki and takes his voice for 6 seconds.
     */
    public static final Technique DIE = command("die", 70, 20 * 20, (level, caster, v, weak) -> {
        Vec3 c = v.position().add(0, v.getBbHeight() * 0.5, 0);
        hurt(level, caster, v, weak ? 14.0F : 40.0F);
        if (weak) {
            v.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1, false, true, true));
            v.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2, false, true, true));
        }
        FX.explode(level, FX.dust(InumakiVoice.VOICE_DARK, 2.2F), c, 50, 0.6);
        FX.explode(level, FX.dust(0xFF2040, 1.2F), c, 20, 0.4);
        FX.burst(level, ParticleTypes.SOUL, c, 12, 0.4, 0.05);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.5F, 1.8F);
    }, 25, (level, caster, data, around) -> {
        Vec3 mouth = caster.getEyePosition();
        FX.burst(level, FX.dust(0x8B0000, 1.2F), mouth, 20, 0.3, 0.05);
        caster.hurtServer(level, caster.damageSources().source(InumakiContent.COUGH), 6.0F);
        data.setVar(InumakiVoice.MUTE_UNTIL, (double) (level.getGameTime() + 120));
        FX.flash(caster, 0x200010, 0.5F, 20);
        FX.shake(caster, 1.0F, 20);
    }, false);

    private InumakiTechniques() {
    }

    public static void init() {
    }

    private static Technique command(String id, int strain, int cooldown, Effect effect) {
        return command(id, strain, cooldown, effect, InumakiVoice.STRAIN_MAX, null, true);
    }

    private static Technique command(String id, int strain, int cooldown, Effect effect, int maxStrainToUse, Extra extra) {
        return command(id, strain, cooldown, effect, maxStrainToUse, extra, true);
    }

    private static Technique command(String id, int strain, int cooldown, Effect effect, int maxStrainToUse, Extra extra, boolean scaleStrain) {
        return Techniques.register(new Technique(id, Sorcerer.INUMAKI) {
            @Override
            public int cooldown(ServerPlayer p, CursedData d) {
                return cooldown;
            }

            @Override
            public boolean activate(ServerPlayer player, CursedData data) {
                if (data.getVar(InumakiVoice.STRAIN, 0.0) > maxStrainToUse) {
                    player.sendOverlayMessage(Component.translatable("message.jjkfruits.inumaki.too_raw", maxStrainToUse).withStyle(ChatFormatting.DARK_RED));
                    return false;
                }
                ServerLevel level = (ServerLevel) player.level();
                boolean around = player.isShiftKeyDown();
                List<LivingEntity> victims = InumakiVoice.victims(player, around);
                boolean big = victims.stream().anyMatch(InumakiVoice::isPlayerOrBoss);
                InumakiVoice.speak(player, id, victims, around);
                if (extra != null) {
                    extra.run(level, player, data, around);
                }
                for (LivingEntity v : victims) {
                    if (!v.isAlive()) {
                        continue;
                    }
                    InumakiVoice.mark(level, v);
                    effect.apply(level, player, v, InumakiVoice.isPlayerOrBoss(v));
                }
                double cost = strain;
                if (scaleStrain) {
                    cost *= (big ? 1.5 : 1.0) * (around ? 1.25 : 1.0);
                }
                InumakiVoice.addStrain(player, data, (int) Math.round(cost));
                return true;
            }
        });
    }
}
