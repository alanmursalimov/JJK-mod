package com.jjkfruits.gojo;

import org.jspecify.annotations.Nullable;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Where a player is looking: first block or living entity along the view ray. */
public final class Aim {
    public final Vec3 pos;
    public final @Nullable LivingEntity entity;
    public final boolean hitSomething;

    private Aim(Vec3 pos, @Nullable LivingEntity entity, boolean hit) {
        this.pos = pos;
        this.entity = entity;
        this.hitSomething = hit;
    }

    public static Aim of(Player player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(range));
        BlockHitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 blockEnd = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        EntityHitResult ent = ProjectileUtil.getEntityHitResult(player, eye, blockEnd,
            new AABB(eye, blockEnd).inflate(1.5), e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && e != player, eye.distanceToSqr(blockEnd));
        if (ent != null && ent.getEntity() instanceof LivingEntity le) {
            return new Aim(ent.getLocation(), le, true);
        }
        return new Aim(blockEnd, null, block.getType() != HitResult.Type.MISS);
    }

    /** A point {@code back} blocks before the hit, so things don't spawn inside walls. */
    public Vec3 pulledBack(Player player, double back) {
        Vec3 dir = this.pos.subtract(player.getEyePosition());
        double len = dir.length();
        if (len <= back) {
            return player.getEyePosition();
        }
        return this.pos.subtract(dir.scale(back / len));
    }

    public static boolean isFriendlyTarget(Entity caster, Entity target) {
        return target == caster || target.isAlliedTo(caster);
    }
}
