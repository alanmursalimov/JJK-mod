package com.jjkfruits.chars.nanami;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Kento Nanami's techniques. Registration order = cycle order. */
public final class NanamiTechniques {
    /** Collapse reaches this far. */
    static final double COLLAPSE_REACH = 6.0;
    /** Machete Slash reaches this far. */
    static final double SLASH_REACH = 4.0;

    private NanamiTechniques() {
    }

    public static void init() {
        // Touching this class registers the techniques (see class statics below).
    }

    /** Collapse: punch the surface you look at. A 5x5x2 slab of blocks falls apart into debris that hits what is in front. */
    public static final Technique COLLAPSE = Techniques.register(new Technique("nanami_collapse", Sorcerer.NANAMI) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 400.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 20 * 8;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            ServerLevel level = (ServerLevel) player.level();
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(COLLAPSE_REACH)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (hit.getType() != HitResult.Type.BLOCK) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.nanami.collapse_no_target").withStyle(ChatFormatting.GRAY));
                return false;
            }
            Direction face = hit.getDirection();
            Direction inward = face.getOpposite();
            List<Direction.Axis> plane = new ArrayList<>();
            for (Direction.Axis axis : Direction.Axis.values()) {
                if (axis != face.getAxis()) {
                    plane.add(axis);
                }
            }
            BlockPos origin = hit.getBlockPos();
            int broken = 0;
            for (int depth = 0; depth < 2; depth++) {
                BlockPos layer = origin.relative(inward, depth);
                for (int u = -2; u <= 2; u++) {
                    for (int v = -2; v <= 2; v++) {
                        BlockPos pos = shift(shift(layer, plane.get(0), u), plane.get(1), v);
                        if (collapse(level, pos, look)) {
                            broken++;
                        }
                    }
                }
            }
            if (broken == 0) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.nanami.collapse_no_target").withStyle(ChatFormatting.GRAY));
                return false;
            }
            Vec3 at = hit.getLocation();
            hitInFront(level, player, at, look);
            FX.burst(level, FX.dust(NanamiRatio.WEAK_POINT_COLOR, 1.4F), at, 30, 1.2, 0.15);
            FX.burst(level, ParticleTypes.EXPLOSION, at, 2, 0.4, 0.0);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 1.5F);
            return true;
        }
    });

    /** Overtime: after 6 pm only. Strength II, Speed I and faster cursed energy regeneration until sunrise. */
    public static final Technique OVERTIME = Techniques.register(new Technique("nanami_overtime", Sorcerer.NANAMI) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 300.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 20;
        }

        @Override
        public boolean isToggle() {
            return true;
        }

        @Override
        public boolean isToggledOn(CursedData data) {
            return NanamiEvents.overtimeOn(data);
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            if (NanamiEvents.overtimeOn(data)) {
                data.setVar(NanamiEvents.OVERTIME_VAR, 0.0);
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.nanami.overtime_off").withStyle(ChatFormatting.GRAY));
                return true;
            }
            ServerLevel level = (ServerLevel) player.level();
            if (!NanamiEvents.isOvertimeHour(level)) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.nanami.not_overtime").withStyle(ChatFormatting.GRAY));
                return false;
            }
            data.setVar(NanamiEvents.OVERTIME_VAR, 1.0);
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.nanami.overtime_on").withColor(NanamiRatio.WEAK_POINT_COLOR));
            FX.ring(level, FX.dust(NanamiRatio.WEAK_POINT_COLOR, 1.0F), player.position().add(0, 0.2, 0), 1.5, 24);
            return true;
        }
    });

    /** Machete Slash: a short, strong cone slash. The nearest target always takes a weak-point crit. */
    public static final Technique MACHETE_SLASH = Techniques.register(new Technique("nanami_machete_slash", Sorcerer.NANAMI) {
        private static final float DAMAGE = 14.0F;

        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 250.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 20;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            ServerLevel level = (ServerLevel) player.level();
            Vec3 origin = player.position();
            Vec3 flat = new Vec3(player.getLookAngle().x, 0, player.getLookAngle().z).normalize();
            List<LivingEntity> targets = new ArrayList<>();
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(SLASH_REACH + 1),
                other -> other != player && other.isAlive())) {
                Vec3 to = e.position().subtract(origin);
                Vec3 horizontal = new Vec3(to.x, 0, to.z);
                double dist = horizontal.length();
                if (dist <= SLASH_REACH && dist > 0.01 && horizontal.normalize().dot(flat) >= 0.5) {
                    targets.add(e);
                }
            }
            if (targets.isEmpty()) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.nanami.slash_no_target").withStyle(ChatFormatting.GRAY));
                return false;
            }
            targets.sort(Comparator.comparingDouble(e -> e.distanceToSqr(player)));
            Vec3 arc = origin.add(0, 1.0, 0).add(flat.scale(1.8));
            FX.burst(level, ParticleTypes.SWEEP_ATTACK, arc, 1, 0.0, 0.0);
            FX.line(level, FX.dust(NanamiRatio.WEAK_POINT_COLOR, 1.0F), arc.add(flat.z * -1.4, -0.6, flat.x * 1.4),
                arc.add(flat.z * 1.4, 0.6, flat.x * -1.4), 0.2);
            level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2F, 0.8F);
            boolean first = true;
            for (LivingEntity target : targets) {
                float amount = first ? DAMAGE * 2.0F : DAMAGE;
                if (first) {
                    NanamiRatio.weakPoint(level, target);
                }
                target.hurt(CursedPowers.damage(level, CursedPowers.SLASH, player), amount);
                target.knockback(0.5, -flat.x, -flat.z);
                first = false;
            }
            return true;
        }
    });

    /** Breaks one block of the Collapse slab. Returns true when it actually left a debris entity behind. */
    private static boolean collapse(ServerLevel level, BlockPos pos, Vec3 look) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || level.getBlockEntity(pos) != null || !CursedPowers.canTechniqueBreak(level, pos, state, false)) {
            return false;
        }
        FallingBlockEntity debris = FallingBlockEntity.fall(level, pos, state);
        double speed = 0.5 + level.getRandom().nextDouble() * 0.5;
        debris.setDeltaMovement(look.scale(speed).add(0, 0.25, 0));
        return true;
    }

    /** Debris that flies out of the wall hits everything in the 6 blocks in front of the punch. */
    private static void hitInFront(ServerLevel level, ServerPlayer player, Vec3 at, Vec3 look) {
        AABB area = new AABB(at, at.add(look.scale(COLLAPSE_REACH - 1))).inflate(2.5);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != player && e.isAlive())) {
            e.hurt(CursedPowers.damage(level, CursedPowers.CURSED_TECHNIQUE, player), 9.0F);
            e.knockback(0.6, look.x, look.z);
        }
    }

    private static BlockPos shift(BlockPos pos, Direction.Axis axis, int n) {
        return pos.relative(Direction.get(n >= 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE, axis), Math.abs(n));
    }
}
