package com.jjkfruits.chars.nanami;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Aiming geometry for Nanami, shared by the server (what actually happens) and the client (the aim preview of the
 * selected technique): the 7:3 weak point, the Collapse slab and the Machete Slash cone. Pure geometry, no side effects.
 */
public final class NanamiAim {
    /** Ratio Technique shows its weak-point line on living entities this close in the look direction. */
    public static final double RATIO_RANGE = 8.0;
    /** The weak point sits 70% of the body length below the top of the hitbox. */
    public static final double WEAK_FRACTION_FROM_TOP = 0.7;

    /** Collapse reaches this far; beyond it (or at air) it still goes off at the end of its reach. */
    public static final double COLLAPSE_REACH = 8.0;
    /** Radius of the debris shockwave around the impact point. */
    public static final double COLLAPSE_RADIUS = 3.5;
    /** The slab is 5x5 wide and 2 deep. */
    public static final int SLAB_HALF = 2;
    public static final int SLAB_DEPTH = 2;

    /** Machete Slash reach and half angle of its cone (60 degrees = dot product 0.5). */
    public static final double SLASH_REACH = 4.0;
    public static final double SLASH_HALF_ANGLE = Math.toRadians(60.0);

    private NanamiAim() {
    }

    // ---- Ratio Technique -------------------------------------------------------------------------------------------

    /** The nearest living entity along the look ray (not through walls), or null. */
    public static @Nullable LivingEntity lookedLiving(Player player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        BlockHitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, stop, new AABB(eye, stop).inflate(1.5),
            e -> e instanceof LivingEntity && e != player && e.isAlive() && !e.isSpectator(), eye.distanceToSqr(stop));
        return hit == null ? null : (LivingEntity) hit.getEntity();
    }

    /** Height of the 7:3 line: 70% of the body length down from the top of the hitbox. */
    public static double weakY(AABB box) {
        return box.maxY - box.getYsize() * WEAK_FRACTION_FROM_TOP;
    }

    /** How far above or below the line still counts as hitting the weak point. */
    public static double weakTolerance(AABB box) {
        return Math.max(0.12, box.getYsize() * 0.07);
    }

    /** Where the look ray enters the (slightly grown) hitbox, if it does. */
    public static @Nullable Vec3 lookHit(Player player, AABB box) {
        Vec3 eye = player.getEyePosition();
        return box.inflate(0.05).clip(eye, eye.add(player.getLookAngle().scale(RATIO_RANGE))).orElse(null);
    }

    /** Whether the look ray crosses the hitbox at the height of the weak point line. */
    public static boolean aimsAtWeakPoint(Player player, LivingEntity target) {
        AABB box = target.getBoundingBox();
        Vec3 at = lookHit(player, box);
        return at != null && Math.abs(at.y - weakY(box)) <= weakTolerance(box);
    }

    /** Points of a horizontal line around the hitbox at height {@code y}. */
    public static List<Vec3> ring(AABB box, double y, double step) {
        AABB b = box.inflate(0.06);
        List<Vec3> out = new ArrayList<>();
        edge(out, b.minX, b.minZ, b.maxX, b.minZ, y, step);
        edge(out, b.maxX, b.minZ, b.maxX, b.maxZ, y, step);
        edge(out, b.maxX, b.maxZ, b.minX, b.maxZ, y, step);
        edge(out, b.minX, b.maxZ, b.minX, b.minZ, y, step);
        return out;
    }

    private static void edge(List<Vec3> out, double x1, double z1, double x2, double z2, double y, double step) {
        double len = Math.hypot(x2 - x1, z2 - z1);
        int n = Math.max(1, (int) Math.ceil(len / step));
        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            out.add(new Vec3(x1 + (x2 - x1) * t, y, z1 + (z2 - z1) * t));
        }
    }

    // ---- Collapse --------------------------------------------------------------------------------------------------

    /**
     * Where Collapse lands: the looked-at block (with its face), or an entity in the way, or simply the end of its
     * reach in the look direction. {@code block} is null when no block was hit.
     */
    public record CollapseAim(@Nullable BlockHitResult block, Vec3 impact, @Nullable LivingEntity entity) {
    }

    public static CollapseAim collapseAim(Player player) {
        Level level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(COLLAPSE_REACH));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        boolean block = hit.getType() == HitResult.Type.BLOCK;
        Vec3 stop = block ? hit.getLocation() : end;
        EntityHitResult eh = ProjectileUtil.getEntityHitResult(player, eye, stop, new AABB(eye, stop).inflate(1.0),
            e -> e instanceof LivingEntity && e != player && e.isAlive() && !e.isSpectator(), eye.distanceToSqr(stop));
        LivingEntity entity = eh == null ? null : (LivingEntity) eh.getEntity();
        if (block) {
            return new CollapseAim(hit, hit.getLocation(), entity);
        }
        return new CollapseAim(null, eh != null ? eh.getLocation() : end, entity);
    }

    /** The 5x5x2 slab behind the punched face, as block positions. */
    public static List<BlockPos> slab(BlockHitResult hit) {
        Direction face = hit.getDirection();
        Direction inward = face.getOpposite();
        Direction.Axis[] plane = planeAxes(face);
        List<BlockPos> out = new ArrayList<>();
        for (int depth = 0; depth < SLAB_DEPTH; depth++) {
            BlockPos layer = hit.getBlockPos().relative(inward, depth);
            for (int u = -SLAB_HALF; u <= SLAB_HALF; u++) {
                for (int v = -SLAB_HALF; v <= SLAB_HALF; v++) {
                    out.add(shift(shift(layer, plane[0], u), plane[1], v));
                }
            }
        }
        return out;
    }

    private static Direction.Axis[] planeAxes(Direction face) {
        Direction.Axis[] out = new Direction.Axis[2];
        int i = 0;
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (axis != face.getAxis()) {
                out[i++] = axis;
            }
        }
        return out;
    }

    private static BlockPos shift(BlockPos pos, Direction.Axis axis, int n) {
        return pos.relative(Direction.get(n >= 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE, axis), Math.abs(n));
    }

    private static Vec3 unit(Direction.Axis axis) {
        return Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, axis).getUnitVec3i());
    }

    /** Outline of what Collapse will hit: the 5x5 square on the punched face, or a ring at the end of its reach. */
    public static List<Vec3> collapseOutline(CollapseAim aim, Vec3 look, double step) {
        List<Vec3> out = new ArrayList<>();
        if (aim.block() != null) {
            Direction face = aim.block().getDirection();
            Direction.Axis[] plane = planeAxes(face);
            Vec3 u = unit(plane[0]);
            Vec3 v = unit(plane[1]);
            Vec3 c = Vec3.atCenterOf(aim.block().getBlockPos()).add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(0.52));
            double h = SLAB_HALF + 0.5;
            Vec3[] corners = {
                c.add(u.scale(-h)).add(v.scale(-h)), c.add(u.scale(h)).add(v.scale(-h)),
                c.add(u.scale(h)).add(v.scale(h)), c.add(u.scale(-h)).add(v.scale(h))
            };
            for (int i = 0; i < 4; i++) {
                Vec3 a = corners[i];
                Vec3 b = corners[(i + 1) % 4];
                int n = Math.max(1, (int) Math.ceil(a.distanceTo(b) / step));
                for (int k = 0; k < n; k++) {
                    out.add(a.lerp(b, (double) k / n));
                }
            }
            return out;
        }
        Vec3 n = look.normalize();
        Vec3 a = Math.abs(n.y) < 0.95 ? n.cross(new Vec3(0, 1, 0)).normalize() : n.cross(new Vec3(1, 0, 0)).normalize();
        Vec3 b = n.cross(a).normalize();
        int count = Math.max(12, (int) Math.ceil(Math.PI * 2 * COLLAPSE_RADIUS / step));
        for (int i = 0; i < count; i++) {
            double ang = Math.PI * 2 * i / count;
            out.add(aim.impact().add(a.scale(Math.cos(ang) * COLLAPSE_RADIUS)).add(b.scale(Math.sin(ang) * COLLAPSE_RADIUS)));
        }
        return out;
    }

    // ---- Machete Slash ---------------------------------------------------------------------------------------------

    /** Horizontal look direction; falls back to the body yaw when looking straight up or down. */
    public static Vec3 flatLook(Player player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1.0E-4) {
            double yaw = Math.toRadians(player.getYRot());
            return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        }
        return flat.normalize();
    }

    /** Whether an entity lies inside the slash cone (horizontal reach and angle, and roughly at body height). */
    public static boolean inSlash(Player player, Vec3 flat, LivingEntity e) {
        Vec3 to = e.position().subtract(player.position());
        Vec3 horizontal = new Vec3(to.x, 0, to.z);
        double dist = horizontal.length() - e.getBbWidth() * 0.5;
        AABB box = e.getBoundingBox();
        boolean heightOk = box.maxY >= player.getY() - 0.5 && box.minY <= player.getEyeY() + 0.5;
        return heightOk && dist <= SLASH_REACH && (horizontal.lengthSqr() < 0.04 || horizontal.normalize().dot(flat) >= Math.cos(SLASH_HALF_ANGLE));
    }

    /** Outline of the slash cone at chest height: the two edges and the arc. */
    public static List<Vec3> slashOutline(Player player, Vec3 flat, double step) {
        Vec3 o = player.position().add(0, player.getBbHeight() * 0.62, 0);
        double base = Math.atan2(flat.z, flat.x);
        List<Vec3> out = new ArrayList<>();
        for (double r = 0.8; r <= SLASH_REACH; r += step) {
            for (int side = -1; side <= 1; side += 2) {
                double ang = base + side * SLASH_HALF_ANGLE;
                out.add(o.add(Math.cos(ang) * r, 0, Math.sin(ang) * r));
            }
        }
        int arc = Math.max(8, (int) Math.ceil(2 * SLASH_HALF_ANGLE * SLASH_REACH / step));
        for (int i = 0; i <= arc; i++) {
            double ang = base - SLASH_HALF_ANGLE + 2 * SLASH_HALF_ANGLE * i / arc;
            out.add(o.add(Math.cos(ang) * SLASH_REACH, 0, Math.sin(ang) * SLASH_REACH));
        }
        return out;
    }
}
