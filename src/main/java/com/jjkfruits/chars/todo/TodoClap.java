package com.jjkfruits.chars.todo;

import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.projectile.ProjectileUtil;

/** Todo's shared mechanics: the clap (sound + white burst at the hands), aiming and the position swap. */
final class TodoClap {
    private TodoClap() {
    }

    /** What changes places is ringed on both ends, so everybody sees who went where. */
    private static void ringed(ServerLevel level, Vec3 feet) {
        Vfx.wave(level, feet, 1.6F, Sorcerer.TODO.color, 10);
    }

    /** Loud clap and a white burst at the hands. Every Todo technique does this when it succeeds. */
    static void clap(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        Vec3 hands = player.getEyePosition().add(player.getLookAngle().scale(0.7)).add(0, -0.35, 0);
        FX.sound(level, hands, ModSounds.CLAP, 2.2F, 1.0F);
        Vfx.burst(level, hands, 1.1F, Sorcerer.TODO.color, 6);
        Vfx.wave(level, player.position(), 3.0F, Sorcerer.TODO.color, 8);
        FX.burst(level, net.minecraft.core.particles.ParticleTypes.END_ROD, hands, 6, 0.15, 0.05);
    }

    /** Clap with nothing to swap with: a dull clap, grey puffs where the swap would have reached, and a message. */
    static void dudClap(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        Vec3 hands = player.getEyePosition().add(player.getLookAngle().scale(0.7)).add(0, -0.35, 0);
        FX.sound(level, hands, ModSounds.CLAP, 0.8F, 0.6F);
        level.playSound(null, hands.x, hands.y, hands.z, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 1.0F, 0.6F);
        FX.burst(level, FX.dust(FX.WHITE, 1.0F), hands, 10, 0.15, 0.04);
        Vec3 look = player.getLookAngle();
        for (int i = 3; i <= 12; i += 3) {
            FX.burst(level, net.minecraft.core.particles.ParticleTypes.SMOKE, hands.add(look.scale(i)), 3, 0.2, 0.01);
        }
        player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.jjkfruits.todo.no_target")
            .withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    /** Any entity along the look ray (mobs, players, item entities, projectiles, armor stands), stopping at walls. */
    static @Nullable Entity lookTarget(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        BlockHitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, stop, new AABB(eye, stop).inflate(1.5),
            e -> e != player && e.isAlive() && !e.isSpectator(), eye.distanceToSqr(stop));
        return hit == null ? null : hit.getEntity();
    }

    /** Two entities trade places. Each keeps its own facing and velocity. */
    static void swap(Entity a, Entity b) {
        Vec3 pa = a.position();
        Vec3 pb = b.position();
        Vec3 va = a.getDeltaMovement();
        Vec3 vb = b.getDeltaMovement();
        float ayaw = a.getYRot();
        float apitch = a.getXRot();
        float byaw = b.getYRot();
        float bpitch = b.getXRot();
        if (a.level() instanceof ServerLevel level) {
            ringed(level, pa);
            ringed(level, pb);
        }
        place(a, pb, va, ayaw, apitch);
        place(b, pa, vb, byaw, bpitch);
    }

    private static void place(Entity e, Vec3 to, Vec3 velocity, float yaw, float pitch) {
        ServerLevel level = (ServerLevel) e.level();
        e.teleportTo(level, to.x, to.y, to.z, Set.<Relative>of(), yaw, pitch, false);
        e.setDeltaMovement(velocity);
        if (e instanceof ServerPlayer sp) {
            sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
        }
    }
}
