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
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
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
    /** The normal Idle Death Gamble cooldown (after a jackpot, or after the third miss in a row). */
    public static final int DOMAIN_COOLDOWN = 20 * 120;

    public static final Technique IDLE_DEATH_GAMBLE = Techniques.register(new Technique("idle_death_gamble", Sorcerer.HAKARI) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 900.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            // set at cast; a miss with attempts left clears it again (see IdleDeathGamble#onClosed)
            return DOMAIN_COOLDOWN;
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

    /**
     * Two steel shutters slam shut on the spot you look at (range 16): the entity there, or the looked-at block / the
     * point at maximum range when nothing is in the crosshair. Everything caught between them takes 14 damage and
     * Slowness for 3 s. With nobody there it still slams (and sounds) so you see where it landed.
     */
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
            Aim aim = Aim.of(player, SHUTTER_RANGE);
            Vec3 c;
            if (aim.entity != null) {
                c = aim.entity.position().add(0, aim.entity.getBbHeight() * 0.5, 0);
            } else if (aim.hitSomething) {
                c = aim.pulledBack(player, 0.7).add(0, 0.6, 0);
            } else {
                c = aim.pos;
            }
            Vec3 look = player.getLookAngle();
            Vec3 flat = new Vec3(look.x, 0, look.z);
            if (flat.lengthSqr() < 1.0E-4) {
                flat = new Vec3(1, 0, 0);
            }
            flat = flat.normalize();
            Vec3 side = new Vec3(-flat.z, 0, flat.x);
            ServerLevel level = (ServerLevel) player.level();
            level.playSound(null, c.x, c.y, c.z, SoundEvents.IRON_DOOR_OPEN, SoundSource.PLAYERS, 1.5F, 0.7F);
            SHUTTERS.add(new Shutter(level, player, c, side, flat));
            return true;
        }
    });

    // ---- shutters --------------------------------------------------------------------------------------------

    private static final double SHUTTER_RANGE = 16.0;
    private static final List<Shutter> SHUTTERS = new ArrayList<>();

    /** Two steel walls that close in over four ticks, then slam shut and hurt whatever stands between them. */
    private static final class Shutter {
        static final int CLOSE_TICKS = 4;
        final ServerLevel level;
        final ServerPlayer owner;
        final Vec3 center;
        final Vec3 side;
        final Vec3 forward;
        int age;

        Shutter(ServerLevel level, ServerPlayer owner, Vec3 center, Vec3 side, Vec3 forward) {
            this.level = level;
            this.owner = owner;
            this.center = center;
            this.side = side;
            this.forward = forward;
        }

        void drawWalls(double offset) {
            for (double s : new double[] {-1.0, 1.0}) {
                for (double y = -1.4; y <= 1.4; y += 0.35) {
                    for (double a = -1.2; a <= 1.2; a += 0.4) {
                        Vec3 p = this.center.add(this.side.scale(s * offset)).add(0, y, 0).add(this.forward.scale(a));
                        FX.point(this.level, FX.dust(y > 0.9 || y < -1.1 ? 0x8A9098 : 0xB8BEC6, 1.2F), p);
                    }
                }
            }
        }

        /** @return false when done */
        boolean tick() {
            this.age++;
            if (this.age < CLOSE_TICKS) {
                drawWalls(3.4 - 0.6 * this.age);
                return true;
            }
            drawWalls(1.1);
            Vec3 c = this.center;
            for (LivingEntity e : this.level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(2.2, 1.8, 2.2),
                    e -> e.isAlive() && e != this.owner && !e.isSpectator())) {
                e.hurtServer(this.level, CursedPowers.damage(this.level, CursedPowers.CURSED_TECHNIQUE, this.owner), 14.0F);
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2, false, false, true));
                FX.burst(this.level, FX.dust(GOLD, 1.0F), e.position().add(0, e.getBbHeight() * 0.5, 0), 14, 0.4, 0.2);
            }
            FX.burst(this.level, ParticleTypes.CLOUD, c, 25, 0.9, 0.1);
            FX.burst(this.level, ParticleTypes.CRIT, c, 20, 0.7, 0.4);
            FX.explode(this.level, FX.dust(GOLD, 1.2F), c, 40, 0.7);
            FX.shakeAround(this.level, c, 16, 0.5F, 6);
            this.level.playSound(null, c.x, c.y, c.z, SoundEvents.IRON_DOOR_CLOSE, SoundSource.PLAYERS, 2.0F, 0.8F);
            this.level.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.0F, 1.4F);
            return false;
        }
    }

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
            FX.sound(b.level, origin, ModSounds.WHOOSH, 0.5F, 1.7F);
            b.level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.6F, 1.6F + b.shotsLeft * 0.05F);
            b.shotsLeft--;
            b.wait = 2;
            if (b.shotsLeft <= 0) {
                it.remove();
            }
        }

        for (Iterator<Shutter> it = SHUTTERS.iterator(); it.hasNext(); ) {
            Shutter sh = it.next();
            if (!sh.owner.isAlive() || sh.owner.level() != sh.level || !sh.tick()) {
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
        Vfx.orb(ball.level, ball.pos, ball.dir.scale(1.4), 0.25F, GREEN, 3);
        if (ball.life > 30) {
            return false;
        }
        BlockPos bp = BlockPos.containing(ball.pos);
        if (!ball.level.getBlockState(bp).getCollisionShape(ball.level, bp).isEmpty()) {
            Vfx.burst(ball.level, ball.pos.subtract(ball.dir.scale(0.7)), 0.7F, GREEN, 5);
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
            Vfx.burst(ball.level, e.position().add(0, 1, 0), 1.0F, GREEN, 6);
            FX.sound(ball.level, e.position(), ModSounds.IMPACT, 0.7F, 1.5F);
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
