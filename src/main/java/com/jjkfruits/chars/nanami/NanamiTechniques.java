package com.jjkfruits.chars.nanami;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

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
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Kento Nanami's techniques. Registration order = cycle order. */
public final class NanamiTechniques {
    /** Machete Slash reaches this far. */
    static final double SLASH_REACH = NanamiAim.SLASH_REACH;

    private NanamiTechniques() {
    }

    public static void init() {
        // Touching this class registers the techniques (see class statics below).
    }

    /**
     * Collapse: punch the surface you look at. A 5x5x2 slab behind the punched face breaks apart into debris and a
     * shockwave hits everything around the impact. With nothing in reach it still goes off at the end of its reach.
     */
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
            Vec3 look = player.getLookAngle();
            NanamiAim.CollapseAim aim = NanamiAim.collapseAim(player);
            Vec3 at = aim.impact();

            int broken = 0;
            if (aim.block() != null) {
                BlockHitResult hit = aim.block();
                Direction inward = hit.getDirection().getOpposite();
                // Debris flies on through the wall when there is room behind the slab, else back out of the face.
                BlockPos behind = hit.getBlockPos().relative(inward, NanamiAim.SLAB_DEPTH);
                boolean roomBehind = level.getBlockState(behind).getCollisionShape(level, behind).isEmpty();
                Vec3 fly = roomBehind ? look : Vec3.atLowerCornerOf(hit.getDirection().getUnitVec3i());
                for (BlockPos pos : NanamiAim.slab(hit)) {
                    if (collapse(level, pos, fly)) {
                        broken++;
                    }
                }
            }

            // Aim line from the hands and the impact outline, so everyone sees where it struck.
            Vec3 hands = player.getEyePosition().add(look.scale(0.8)).add(0, -0.3, 0);
            FX.line(level, FX.dust(NanamiRatio.WEAK_POINT_COLOR, 0.9F), hands, at, 0.4);
            for (Vec3 p : NanamiAim.collapseOutline(aim, look, 0.3)) {
                FX.point(level, FX.dust(NanamiRatio.WEAK_POINT_COLOR, 1.0F), p);
            }

            // Shockwave: everything near the impact (and what is directly in the way) takes damage.
            Set<LivingEntity> victims = new LinkedHashSet<>();
            if (aim.entity() != null) {
                victims.add(aim.entity());
            }
            AABB area = new AABB(at, at).inflate(NanamiAim.COLLAPSE_RADIUS + 1.0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != player && e.isAlive() && !e.isSpectator())) {
                if (e.getBoundingBox().getCenter().distanceTo(at) <= NanamiAim.COLLAPSE_RADIUS + e.getBbWidth() * 0.5) {
                    victims.add(e);
                }
            }
            for (LivingEntity e : victims) {
                e.hurt(CursedPowers.damage(level, CursedPowers.CURSED_TECHNIQUE, player), 9.0F);
                // knockback(x, z) pushes away from (x, z) as seen from the victim, so pass the impact point itself.
                Vec3 toImpact = at.subtract(e.position());
                if (toImpact.horizontalDistanceSqr() < 1.0E-4) {
                    toImpact = look.scale(-1);
                }
                e.knockback(0.6, toImpact.x, toImpact.z);
            }

            FX.burst(level, FX.dust(NanamiRatio.WEAK_POINT_COLOR, 1.4F), at, 30, 1.2, 0.15);
            FX.burst(level, ParticleTypes.EXPLOSION, at, 2, 0.4, 0.0);
            FX.burst(level, ParticleTypes.POOF, at, 12, 0.8, 0.08);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 1.5F);
            if (aim.block() != null && broken == 0) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.nanami.collapse_protected").withStyle(ChatFormatting.GRAY));
            }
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
            Vec3 flat = NanamiAim.flatLook(player);
            List<LivingEntity> targets = new ArrayList<>();
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(SLASH_REACH + 1, 3, SLASH_REACH + 1),
                other -> other != player && other.isAlive() && !other.isSpectator())) {
                if (NanamiAim.inSlash(player, flat, e) && player.hasLineOfSight(e)) {
                    targets.add(e);
                }
            }
            targets.sort(Comparator.comparingDouble(e -> e.distanceToSqr(player)));
            // The cone is drawn when the blade swings, hit or miss: edges, arc and a sweeping slash.
            Vec3 arc = origin.add(0, player.getBbHeight() * 0.62, 0).add(flat.scale(1.8));
            FX.burst(level, ParticleTypes.SWEEP_ATTACK, arc, 1, 0.0, 0.0);
            for (Vec3 p : NanamiAim.slashOutline(player, flat, 0.25)) {
                FX.point(level, FX.dust(NanamiRatio.WEAK_POINT_COLOR, 0.9F), p);
            }
            FX.line(level, FX.dust(0xFFFFFF, 1.1F), arc.add(flat.z * -1.6, -0.6, flat.x * 1.6),
                arc.add(flat.z * 1.6, 0.6, flat.x * -1.6), 0.15);
            level.playSound(null, origin.x, origin.y, origin.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2F, 0.8F);
            boolean first = true;
            for (LivingEntity target : targets) {
                float amount = first ? DAMAGE * 2.0F : DAMAGE;
                if (first) {
                    NanamiRatio.weakPoint(player, target);
                }
                target.hurt(CursedPowers.damage(level, CursedPowers.SLASH, player), amount);
                target.knockback(0.5, -flat.x, -flat.z);
                first = false;
            }
            return true;
        }
    });

    /**
     * Breaks one block of the Collapse slab. Solid blocks become debris (a falling block that vanishes where it lands,
     * no item drops, so nothing is duplicated and no rubble is left behind); plants and other non-solid blocks just
     * break. Fluids, block entities (chests...), unbreakable and protected blocks are left alone, and
     * {@code mob_griefing} off protects everything. Returns true when something was broken.
     */
    private static boolean collapse(ServerLevel level, BlockPos pos, Vec3 fly) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || level.getBlockEntity(pos) != null || !state.getFluidState().isEmpty() && state.getBlock() instanceof LiquidBlock
            || !CursedPowers.canTechniqueBreak(level, pos, state, false)) {
            return false;
        }
        if (state.getCollisionShape(level, pos).isEmpty()) {
            level.destroyBlock(pos, false);
            return true;
        }
        FallingBlockEntity debris = FallingBlockEntity.fall(level, pos, state);
        debris.dropItem = false;
        debris.disableDrop();
        RandomSource r = level.getRandom();
        double speed = 0.4 + r.nextDouble() * 0.5;
        debris.setDeltaMovement(fly.scale(speed).add((r.nextDouble() - 0.5) * 0.3, 0.2 + r.nextDouble() * 0.15, (r.nextDouble() - 0.5) * 0.3));
        return true;
    }
}
