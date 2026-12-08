package com.jjkfruits.chars.hakari;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.gojo.Aim;
import com.jjkfruits.util.FX;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Kinji Hakari's techniques: Idle Death Gamble (domain), Rough Energy (pachinko barrage), Shutter Doors. */
public final class HakariTechniques {
    private static final int GOLD = 0xFFD94A;
    private static final int GREEN = 0x7CF0A0;

    public static final Technique IDLE_DEATH_GAMBLE = Techniques.register(new Technique("idle_death_gamble", Sorcerer.HAKARI) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 900.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 120;
        }

        @Override
        public boolean isDomain() {
            return true;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            return IdleDeathGamble.cast(player);
        }
    });

    /** Fast barrage of pachinko balls along the crosshair: 8 balls, 3 damage each, knockback. */
    public static final Technique ROUGH_ENERGY = Techniques.register(new Technique("rough_energy", Sorcerer.HAKARI) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 150.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 8;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            BARRAGES.add(new Barrage((ServerLevel) player.level(), player));
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.hakari_rough_energy").withColor(GOLD));
            return true;
        }
    });

    /** Two steel shutters slam onto the target you look at: 14 damage and Slowness for 3 s. */
    public static final Technique SHUTTER_DOORS = Techniques.register(new Technique("shutter_doors", Sorcerer.HAKARI) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 200.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 6;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            LivingEntity target = Aim.of(player, 12).entity;
            if (target == null) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.hakari_no_target").withStyle(net.minecraft.ChatFormatting.GRAY));
                return false;
            }
            ServerLevel level = (ServerLevel) player.level();
            Vec3 c = target.position().add(0, target.getBbHeight() * 0.5, 0);
            Vec3 look = player.getLookAngle();
            Vec3 side = new Vec3(-look.z, 0, look.x).normalize();
            // two metal walls, one on each side of the target, closing in
            for (double s : new double[] {-1.8, 1.8}) {
                for (double y = -1.0; y <= 1.0; y += 0.25) {
                    for (double a = -0.8; a <= 0.8; a += 0.4) {
                        Vec3 p = c.add(side.scale(s * (1.0 - Math.abs(a) * 0.05))).add(0, y, 0).add(look.scale(a));
                        FX.point(level, FX.dust(0xB8BEC6, 1.2F), p);
                    }
                }
            }
            FX.burst(level, net.minecraft.core.particles.ParticleTypes.CLOUD, c, 25, 0.8, 0.1);
            FX.explode(level, FX.dust(GOLD, 1.2F), c, 40, 0.7);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.IRON_DOOR_CLOSE, SoundSource.PLAYERS, 2.0F, 0.8F);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.8F, 1.6F);
            target.hurtServer(level, CursedPowers.damage(level, CursedPowers.CURSED_TECHNIQUE, player), 14.0F);
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2, false, false, true));
            return true;
        }
    });

    // ---- projectiles -------------------------------------------------------------------------------------

    private static final List<Barrage> BARRAGES = new ArrayList<>();
    private static final List<Ball> BALLS = new ArrayList<>();
    private static final int BALLS_PER_BARRAGE = 8;

    /** A pachinko ball: flies straight, hurts the first living thing it touches, then drops. */
    private static final class Ball {
        final ServerLevel level;
        final ServerPlayer owner;
        final Vec3 dir;
        final Set<UUID> hit = new HashSet<>();
        Vec3 pos;
        int life;

        Ball(ServerLevel level, ServerPlayer owner, Vec3 pos, Vec3 dir) {
            this.level = level;
            this.owner = owner;
            this.pos = pos;
            this.dir = dir;
        }
    }

    /** Launches the balls one after another so it reads as a rapid burst. */
    private static final class Barrage {
        final ServerLevel level;
        final ServerPlayer owner;
        int shotsLeft = BALLS_PER_BARRAGE;
        int wait;

        Barrage(ServerLevel level, ServerPlayer owner) {
            this.level = level;
            this.owner = owner;
        }
    }

    /** Advances every barrage and ball by one tick. Called from the server tick. */
    static void tickProjectiles() {
        for (Iterator<Barrage> it = BARRAGES.iterator(); it.hasNext(); ) {
            Barrage b = it.next();
            if (!b.owner.isAlive() || b.owner.level() != b.level) {
                it.remove();
                continue;
            }
            if (b.wait > 0) {
                b.wait--;
                continue;
            }
            Vec3 look = b.owner.getLookAngle();
            double jitter = 0.07;
            Vec3 dir = look.add(
                (b.level.getRandom().nextDouble() - 0.5) * jitter,
                (b.level.getRandom().nextDouble() - 0.5) * jitter,
                (b.level.getRandom().nextDouble() - 0.5) * jitter).normalize();
            Vec3 origin = b.owner.getEyePosition().add(dir.scale(0.8));
            BALLS.add(new Ball(b.level, b.owner, origin, dir));
            b.level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.6F, 1.6F + b.shotsLeft * 0.05F);
            b.shotsLeft--;
            b.wait = 2;
            if (b.shotsLeft <= 0) {
                it.remove();
            }
        }

        for (Iterator<Ball> it = BALLS.iterator(); it.hasNext(); ) {
            Ball ball = it.next();
            if (!stepBall(ball)) {
                it.remove();
            }
        }
    }

    /** Returns false when the ball is done (hit something, hit a wall, or flew too long). */
    private static boolean stepBall(Ball ball) {
        ball.life++;
        ball.pos = ball.pos.add(ball.dir.scale(1.4));
        FX.point(ball.level, FX.dust(ball.life % 2 == 0 ? GOLD : GREEN, 0.8F), ball.pos);
        if (ball.life > 30) {
            return false;
        }
        BlockPos bp = BlockPos.containing(ball.pos);
        if (!ball.level.getBlockState(bp).getCollisionShape(ball.level, bp).isEmpty()) {
            FX.burst(ball.level, FX.dust(GOLD, 0.6F), ball.pos, 6, 0.2, 0.05);
            return false;
        }
        AABB box = new AABB(ball.pos, ball.pos).inflate(0.6);
        List<LivingEntity> near = ball.level.getEntitiesOfClass(LivingEntity.class, box,
            e -> e.isAlive() && e != ball.owner && !ball.hit.contains(e.getUUID()));
        for (LivingEntity e : near) {
            ball.hit.add(e.getUUID());
            e.hurtServer(ball.level, CursedPowers.damage(ball.level, CursedPowers.CURSED_TECHNIQUE, ball.owner), 3.0F);
            e.knockback(0.5, -ball.dir.x, -ball.dir.z);
            e.hurtMarked = true;
            FX.burst(ball.level, FX.dust(GOLD, 0.8F), e.position().add(0, 1, 0), 8, 0.3, 0.1);
            ball.level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.8F, 1.8F);
            return false;
        }
        return true;
    }

    private HakariTechniques() {
    }

    static void init() {
    }

    /** Shared colour for Hakari's effects (used by the domain and the events). */
    static int gold() {
        return GOLD;
    }
}
