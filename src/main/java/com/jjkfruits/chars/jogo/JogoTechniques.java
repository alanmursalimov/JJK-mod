package com.jjkfruits.chars.jogo;

import java.util.Random;

import com.jjkfruits.chars.jogo.tech.EmberInsectTask;
import com.jjkfruits.chars.jogo.tech.FireBreathTask;
import com.jjkfruits.chars.jogo.tech.MeteorTask;
import com.jjkfruits.chars.jogo.tech.VolcanoTask;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.util.FX;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Jogo's techniques (Disaster Flames). Registration order = cycle order. */
public final class JogoTechniques {
    /** Volcano reach from the crosshair. */
    public static final double VOLCANO_RANGE = 25.0;

    private static final Random RANDOM = new Random();

    /** Ember Insects: six homing fire insects that hunt the nearest enemy and explode on contact. */
    public static final Technique EMBER = Techniques.register(new Technique("ember_insects", Sorcerer.JOGO) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 150.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 60;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            ServerLevel level = (ServerLevel) player.level();
            Vec3 look = player.getLookAngle();
            Vec3 eye = player.getEyePosition();
            for (int i = 0; i < 6; i++) {
                double yaw = (i / 6.0) * Math.PI * 2 + RANDOM.nextDouble() * 0.4;
                Vec3 spread = new Vec3(Math.cos(yaw), RANDOM.nextDouble() * 0.6 - 0.3, Math.sin(yaw)).scale(0.35);
                Vec3 dir = look.add(spread).normalize();
                Vec3 start = eye.add(dir.scale(0.8));
                JogoTasks.add(new EmberInsectTask(level, player, start, dir));
            }
            FX.burst(level, ParticleTypes.FLAME, eye.add(look.scale(1.0)), 24, 0.5, 0.15);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.2F, 1.4F);
            return true;
        }
    });

    /**
     * Volcano: the ground under the crosshair cracks, then erupts into a column of fire and lava that launches
     * everything above it. Sneak for Maximum Output: Meteor, a molten ball from the sky with a huge blast.
     */
    public static final Technique VOLCANO = Techniques.register(new Technique("volcano", Sorcerer.JOGO) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return p.isShiftKeyDown() ? 1500.0F : 400.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return p.isShiftKeyDown() ? 1200 : 200;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            ServerLevel level = (ServerLevel) player.level();
            Spot spot = aimSpot(player, VOLCANO_RANGE);
            if (player.isShiftKeyDown()) {
                JogoTasks.add(new MeteorTask(level, player, spot.grounded() ? Vec3.atBottomCenterOf(spot.pos().above()) : Vec3.atCenterOf(spot.pos())));
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.jogo.meteor").withColor(0xFF7A1A));
            } else {
                JogoTasks.add(new VolcanoTask(level, player, spot.pos(), spot.grounded()));
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.jogo.volcano").withColor(0xFF7A1A));
            }
            return true;
        }
    });

    /** Fire Breath: a short flamethrower cone in front of Jogo, sustained for two seconds. */
    public static final Technique FIRE_BREATH = Techniques.register(new Technique("fire_breath", Sorcerer.JOGO) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 200.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 100;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            JogoTasks.add(new FireBreathTask((ServerLevel) player.level(), player));
            return true;
        }
    });

    /** Coffin of the Iron Mountain: closed domain styled as the inside of a volcano. Cast with V. */
    public static final Technique IRON_COFFIN = Techniques.register(new Technique("iron_coffin", Sorcerer.JOGO) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 2500.0F;
        }

        @Override
        public boolean isDomain() {
            return true;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            return IronCoffinDomain.cast(player);
        }
    });

    private JogoTechniques() {
    }

    /** Touch the class so the techniques register (in cycle order). */
    public static void init() {
    }

    /** Where Volcano / Meteor lands: {@code pos} is the ground block; {@code grounded} is false only over a bottomless void. */
    record Spot(BlockPos pos, boolean grounded) {
    }

    /**
     * The block the player looks at within range. When nothing is hit the point at maximum range in the look direction
     * is used and dropped onto the first block below it (up to 64 blocks down); with no ground at all the spot is that
     * point in the air (a flying eruption: damage and fire, no blocks changed).
     */
    static Spot aimSpot(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        BlockHitResult hit = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.MISS) {
            return new Spot(hit.getBlockPos(), true);
        }
        BlockHitResult down = player.level().clip(new ClipContext(end, end.add(0, -64, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (down.getType() != HitResult.Type.MISS) {
            return new Spot(down.getBlockPos(), true);
        }
        return new Spot(BlockPos.containing(end), false);
    }
}
