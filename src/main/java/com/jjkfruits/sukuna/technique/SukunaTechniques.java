package com.jjkfruits.sukuna.technique;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.network.GesturePayload;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.sukuna.SukunaFX;
import com.jjkfruits.sukuna.SukunaRegistry;
import com.jjkfruits.sukuna.SukunaTasks;
import com.jjkfruits.sukuna.domain.MalevolentShrineDomain;
import com.jjkfruits.sukuna.network.SukunaChantPayload;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;
import com.jjkfruits.world.SiteKeeper;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** All of Sukuna's techniques. Registered in cycle order. */
public final class SukunaTechniques {
    // ---- numbers (also documented in SUKUNA_NOTES.md) ----
    public static final float DISMANTLE_DAMAGE = 5.0F;
    public static final float SPIDERWEB_DAMAGE = 10.0F;
    public static final float FUGA_DAMAGE = 24.0F;
    /** Flame blast radius of the player's Fuga (the boss uses a smaller one). */
    public static final double FUGA_RADIUS = 9.0;
    /** Power of the real explosion (TNT is 4, a charged creeper 6). */
    public static final float FUGA_EXPLOSION_POWER = 9.0F;
    /** Everything within this distance of the blast catches fire. */
    public static final int FUGA_FIRE_RADIUS = 16;
    /** Flight time of Fuga's arrow in ticks (speed 1.6 per tick: about 192 blocks, 3x the old 40 ticks). */
    public static final int FUGA_MAX_TICKS = 120;
    /** Flight time of the boss's flame arrows in ticks (about 64 blocks). */
    public static final int ARROW_MAX_TICKS = 40;
    public static final float WCS_DAMAGE = 34.0F;
    public static final float AMPLIFICATION_DRAIN = 7.0F;

    /**
     * Domain Amplification state by CursedData identity, because {@link Technique#isToggledOn} only gets the data.
     * The server fills it on toggle; the client fills it every tick from the synced attachment.
     */
    public static final Map<CursedData, Boolean> AMPLIFIED_VIEW = Collections.synchronizedMap(new WeakHashMap<>());

    private SukunaTechniques() {
    }

    public static void init() {
        // registration happens in the static initialisers below
    }

    // ---- Dismantle (Kai) ------------------------------------------------------------------------------------

    /** Dismantle: three fast invisible slashes in the look direction. Cuts leaves, plants and glass. */
    public static final Technique DISMANTLE = Techniques.register(new Technique("dismantle", Sorcerer.SUKUNA) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 80.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 0; // no cooldown for slashes
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            dropAmplification(player);
            ServerLevel level = player.level();
            SukunaTasks.repeat(0, age -> {
                if (!player.isAlive() || player.level() != level) {
                    return false;
                }
                if (age % 2 == 0) {
                    dismantleSlash(level, player, player.getEyePosition().add(0, -0.15, 0), player.getLookAngle(), 24.0, DISMANTLE_DAMAGE);
                }
                return age < 4;
            });
            player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
            return true;
        }
    });

    /** One Dismantle slash from {@code from} along {@code dir}. Also used by the boss. */
    public static void dismantleSlash(ServerLevel level, LivingEntity attacker, Vec3 from, Vec3 dir, double range, float damage) {
        Vec3 end = SukunaCombat.travel(level, from, dir, range, attacker instanceof ServerPlayer);
        // a blade of air on its way, then the cut where it ends
        Vec3 way = dir.normalize();
        if (end.distanceToSqr(from) > 9.0) {
            Vfx.arc(level, from.add(way.scale(1.6)), way, level.getRandom().nextFloat() * 160.0F - 80.0F, 1.7F, SukunaFX.SLASH_SILVER, 5);
            Vfx.cut(level, from.add(way.scale(2.5)).add(0, -0.25, 0), end, SukunaFX.SLASH_SILVER, 5);
        }
        SukunaFX.slashAt(level, end, dir, 1.2);
        SukunaFX.sound(level, from, ModSounds.SLASH, 1.0F, 1.1F + level.getRandom().nextFloat() * 0.3F);
        for (LivingEntity e : SukunaCombat.alongSegment(level, from, end, 1.1, attacker)) {
            Vec3 c = e.getBoundingBox().getCenter();
            SukunaFX.slashAt(level, c, dir, 1.0);
            FX.burst(level, ParticleTypes.CRIT, c, 6, 0.3, 0.2);
            SukunaFX.sound(level, c, ModSounds.IMPACT, 0.7F, 1.4F);
            e.hurtServer(level, CursedPowers.damage(level, CursedPowers.SLASH, attacker), damage);
        }
    }

    // ---- Cleave (Hachi) -------------------------------------------------------------------------------------

    /** Cleave: touch-range slash whose damage adapts to the target's health and toughness. */
    public static final Technique CLEAVE = Techniques.register(new Technique("cleave", Sorcerer.SUKUNA) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 120.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 0;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            ServerLevel level = player.level();
            LivingEntity target = crosshairTarget(player, 5.0);
            if (target == null) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.cleave_no_target").withStyle(ChatFormatting.GRAY));
                return false;
            }
            dropAmplification(player);
            cleave(level, player, target, 6.0F);
            player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
            FX.shake(player, 0.35F, 6);
            return true;
        }
    });

    /** Cleave damage: base + 15% of max health + armor and toughness, capped. Also used by the boss. */
    public static float cleaveDamage(LivingEntity target, float base) {
        double armor = target.getAttributeValue(Attributes.ARMOR);
        double tough = target.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        return (float) Math.min(45.0, base + target.getMaxHealth() * 0.15 + armor * 0.6 + tough * 0.6);
    }

    public static void cleave(ServerLevel level, LivingEntity attacker, LivingEntity target, float base) {
        cleave(level, attacker, target, base, 1.0F);
    }

    public static void cleave(ServerLevel level, LivingEntity attacker, LivingEntity target, float base, float factor) {
        Vec3 c = target.getBoundingBox().getCenter();
        Vec3 dir = c.subtract(attacker.getEyePosition());
        SukunaFX.slashComb(level, c, dir, 5, Math.max(0.9, target.getBbHeight() * 0.6));
        FX.burst(level, FX.dust(SukunaFX.CURSED_RED, 0.7F), c, 10, 0.4, 0.0);
        SukunaFX.sound(level, c, ModSounds.SLASH_BIG, 1.3F, 1.1F);
        target.hurtServer(level, CursedPowers.damage(level, CursedPowers.SLASH, attacker), cleaveDamage(target, base) * factor);
        SukunaCombat.knockFrom(target, attacker.position(), 0.4, 0.15);
        if (target instanceof ServerPlayer sp) {
            FX.shake(sp, 0.5F, 8);
        }
    }

    // ---- Dismantle: Spiderweb -------------------------------------------------------------------------------

    /** Spiderweb: slam the ground, a web of slashes spreads from the point. */
    public static final Technique SPIDERWEB = Techniques.register(new Technique("spiderweb", Sorcerer.SUKUNA) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 200.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 0;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            dropAmplification(player);
            ServerLevel level = player.level();
            Vec3 eye = player.getEyePosition();
            BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(20)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            Vec3 point = hit.getType() == HitResult.Type.BLOCK ? Vec3.atBottomCenterOf(hit.getBlockPos().above()) : player.position();
            player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
            spiderweb(level, player, point, 7.0, SPIDERWEB_DAMAGE, 8);
            return true;
        }
    });

    /** Telegraphed web of slashes around {@code point}; strikes after {@code delay} ticks. Also used by the boss. */
    public static void spiderweb(ServerLevel level, LivingEntity attacker, Vec3 point, double radius, float damage, int delay) {
        SukunaFX.sound(level, point, SoundEvents.MACE_SMASH_GROUND, 1.2F, 0.6F);
        SukunaTasks.repeat(0, age -> {
            if (age < delay) {
                double r = radius * (age + 1) / delay;
                FX.ring(level, FX.dust(SukunaFX.CURSED_RED, 0.9F), point.add(0, 0.15, 0), r, (int) (12 + r * 6));
                return true;
            }
            webStrike(level, attacker, point, radius, damage);
            return false;
        });
    }

    private static void webStrike(ServerLevel level, LivingEntity attacker, Vec3 point, double radius, float damage) {
        Vec3 base = point.add(0, 0.15, 0);
        double phase = level.getRandom().nextDouble() * Math.PI;
        for (int i = 0; i < 8; i++) {
            double a = phase + i * Math.PI / 4;
            SukunaFX.slashLine(level, base, base.add(Math.cos(a) * radius, 0, Math.sin(a) * radius));
        }
        Vfx.wave(level, point, (float) radius, SukunaFX.SLASH_SILVER, 9);
        BlockState floor = level.getBlockState(BlockPos.containing(point).below());
        if (!floor.isAir()) {
            FX.sphere(level, new BlockParticleOption(ParticleTypes.BLOCK, floor), base, radius * 0.7, 60, true);
        }
        FX.burst(level, ParticleTypes.DUST_PLUME, base, 30, radius * 0.4, 0.05);
        SukunaFX.sound(level, point, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.5F, 0.7F);
        SukunaFX.sound(level, point, ModSounds.SLASH_BIG, 1.6F, 0.8F);
        FX.shakeAround(level, point, radius * 3, 0.6F, 10);
        for (LivingEntity e : SukunaCombat.inRadius(level, point.add(0, 1, 0), radius + 0.5, attacker)) {
            if (Math.abs(e.getY() - point.y) > 3) {
                continue;
            }
            double d = Math.sqrt(e.distanceToSqr(point.x, e.getY(), point.z));
            float dmg = (float) (damage - (damage * 0.4) * Math.min(1.0, d / radius));
            SukunaFX.slashComb(level, e.getBoundingBox().getCenter(), e.position().subtract(point), 2, 0.9);
            e.hurtServer(level, CursedPowers.damage(level, CursedPowers.SLASH, attacker), dmg);
            SukunaCombat.knockFrom(e, point, 0.4, 0.5);
        }
        // cut plants / glass in the web area (only where block breaking by techniques is allowed)
        if (attacker instanceof ServerPlayer) {
            BlockPos c = BlockPos.containing(point);
            int r = (int) radius;
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, 0, -r), c.offset(r, 2, r))) {
                if (p.distSqr(c) <= radius * radius) {
                    SukunaCombat.cutIfSoft(level, p);
                }
            }
        }
    }

    // ---- Fuga (Open: Flame Arrow) ---------------------------------------------------------------------------

    /**
     * Fuga: charge a flame arrow for 1.5 s, then fire it. A massive explosion where it lands, and everything around
     * it catches fire (blocks only if the mobGriefing game rule allows it).
     */
    public static final Technique FUGA = Techniques.register(new Technique("fuga", Sorcerer.SUKUNA) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 300.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 400;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            dropAmplification(player);
            ServerLevel level = player.level();
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 2, false, false, true));
            SukunaChantPayload.sendAround(level, player.position(), 24, "chant.jjkfruits.fuga", 0xFF6A20, 30);
            SukunaFX.sound(level, player.position(), SoundEvents.FIRECHARGE_USE, 1.0F, 0.5F);
            GesturePayload.send(player, GesturePayload.Gesture.FLAME_BOW, 30);
            SukunaTasks.repeat(0, age -> {
                if (!player.isAlive() || player.level() != level) {
                    GesturePayload.send(player, GesturePayload.Gesture.FLAME_BOW, 0);
                    return false;
                }
                Vec3 hand = handPos(player);
                if (age < 30) {
                    SukunaFX.flameCharge(level, hand, age);
                    if (age % 8 == 0) {
                        SukunaFX.sound(level, hand, SoundEvents.FIRE_AMBIENT, 1.0F, 0.6F + age * 0.02F);
                    }
                    return true;
                }
                fireArrow(level, player, hand, player.getLookAngle(), 1.6, FUGA_DAMAGE, FUGA_RADIUS, at -> massiveExplosion(level, player, at), FUGA_MAX_TICKS);
                return false;
            });
            return true;
        }
    });

    /**
     * Launch a flame arrow (simulated projectile). {@code onHit}: what else happens where it lands.
     * {@code maxTicks}: flight time before it bursts in mid-air if it hits nothing.
     */
    public static void fireArrow(ServerLevel level, LivingEntity attacker, Vec3 start, Vec3 dir, double speed, float damage, double radius, Consumer<Vec3> onHit, int maxTicks) {
        Vec3 vel = dir.normalize().scale(speed);
        SukunaFX.sound(level, start, ModSounds.FIRE, 1.8F, 1.0F);
        SukunaFX.sound(level, start, ModSounds.WHOOSH, 1.4F, 0.8F);
        Vfx.burst(level, start.add(dir.normalize().scale(1.5)), 1.4F, SukunaFX.FLAME, 6);
        Vec3[] pos = {start};
        SukunaTasks.repeat(0, age -> {
            Vec3 from = pos[0];
            Vec3 to = from.add(vel);
            BlockHitResult bh = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, attacker));
            Vec3 stop = bh.getType() == HitResult.Type.BLOCK ? bh.getLocation() : null;
            Vec3 segEnd = stop != null ? stop : to;
            boolean hitEntity = !SukunaCombat.alongSegment(level, from, segEnd, 0.6, attacker).isEmpty();
            Vfx.arrow(level, from, segEnd.subtract(from), 1.0F, SukunaFX.FLAME, 3);
            FX.line(level, ParticleTypes.FLAME, from, segEnd, 0.6);
            FX.point(level, ParticleTypes.SMOKE, from);
            if (stop != null || hitEntity || age >= maxTicks || !level.isLoaded(BlockPos.containing(segEnd))) {
                flameExplosion(level, attacker, segEnd, damage, radius);
                onHit.accept(segEnd);
                return false;
            }
            pos[0] = to;
            return true;
        });
    }

    private static void flameExplosion(ServerLevel level, LivingEntity attacker, Vec3 c, float damage, double radius) {
        SukunaFX.flameExplosion(level, c, radius);
        SukunaFX.sound(level, c, ModSounds.IMPACT_HEAVY, 3.0F, 0.8F);
        SukunaFX.sound(level, c, ModSounds.FIRE, 2.5F, 0.7F);
        FX.shakeAround(level, c, radius * 7, 1.0F, 16);
        FX.flashAround(level, c, radius * 5, 0xFF6A00, 0.35F, 10);
        for (LivingEntity e : SukunaCombat.inRadius(level, c, radius, attacker)) {
            double d = e.getBoundingBox().getCenter().distanceTo(c);
            float dmg = (float) Math.max(damage * 0.3, damage * (1.0 - d / (radius + 1.0)));
            e.hurtServer(level, CursedPowers.damage(level, CursedPowers.FLAME, attacker, attacker), dmg);
            e.igniteForSeconds(8.0F);
            SukunaCombat.knockFrom(e, c, 1.1, 0.45);
        }
    }

    /** Fuga's real explosion (never hurts the caster, damage capped) and the firestorm around it. */
    private static void massiveExplosion(ServerLevel level, LivingEntity attacker, Vec3 c) {
        ExplosionDamageCalculator calc = new ExplosionDamageCalculator() {
            @Override
            public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
                return entity != attacker && super.shouldDamageEntity(explosion, entity);
            }

            @Override
            public float getEntityDamageAmount(Explosion explosion, Entity entity, float exposure) {
                return Math.min(30.0F, super.getEntityDamageAmount(explosion, entity, exposure));
            }
        };
        level.explode(attacker, CursedPowers.damage(level, CursedPowers.FLAME, attacker, attacker), calc, c, FUGA_EXPLOSION_POWER, true,
            SiteKeeper.isArena(level, BlockPos.containing(c)) ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.MOB);
        // Second, delayed wave of fire: the whole area burns.
        SukunaTasks.later(4, () -> {
            igniteArea(level, attacker, BlockPos.containing(c), FUGA_FIRE_RADIUS);
            // the wave runs as far as things catch fire
            Vfx.wave(level, c, FUGA_FIRE_RADIUS, SukunaFX.FLAME, 18);
            FX.burst(level, ParticleTypes.FLAME, c, 90, FUGA_FIRE_RADIUS * 0.5, 0.15);
            FX.burst(level, ParticleTypes.LARGE_SMOKE, c.add(0, 3, 0), 50, FUGA_FIRE_RADIUS * 0.4, 0.05);
            SukunaFX.sound(level, c, ModSounds.FIRE, 3.0F, 0.5F);
        });
    }

    /** Set fire to every living thing and (if mobGriefing allows) to the ground within the radius. */
    private static void igniteArea(ServerLevel level, LivingEntity attacker, BlockPos center, int radius) {
        for (LivingEntity e : SukunaCombat.inRadius(level, Vec3.atCenterOf(center), radius, attacker)) {
            e.igniteForSeconds(10.0F);
        }
        if (!SiteKeeper.isArena(level, center) && !level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.MOB_GRIEFING)) {
            return;
        }
        net.minecraft.util.RandomSource r = level.getRandom();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius || r.nextFloat() > 0.55F) {
                    continue;
                }
                // Find the surface near the blast height: scan down from above.
                for (int dy = 6; dy >= -8; dy--) {
                    p.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (!level.getBlockState(p).isAir()) {
                        continue;
                    }
                    BlockPos below = p.below();
                    if (level.getBlockState(below).isAir()) {
                        continue;
                    }
                    if (DomainManager.isProtected(level, p)) {
                        break;
                    }
                    BlockState fire = BaseFireBlock.getState(level, p);
                    if (fire.canSurvive(level, p)) {
                        level.setBlock(p, fire, 11);
                    }
                    break;
                }
            }
        }
    }

    // ---- World Cutting Slash --------------------------------------------------------------------------------

    /** World Cutting Slash: 3-line chant, then a slash that cuts space itself (ignores Infinity). */
    public static final Technique WORLD_CUTTING_SLASH = Techniques.register(new Technique("world_cutting_slash", Sorcerer.SUKUNA) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 600.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 60; // only the length of its chant, so two chants never overlap
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            dropAmplification(player);
            ServerLevel level = player.level();
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 62, 3, false, false, true));
            SukunaTasks.repeat(0, age -> {
                if (!player.isAlive() || player.level() != level) {
                    return false;
                }
                if (age % 20 == 0 && age < 60) {
                    int line = age / 20 + 1;
                    SukunaChantPayload.sendAround(level, player.position(), 48, "chant.jjkfruits.wcs." + line, 0xE0303A, 22);
                    SukunaFX.sound(level, player.position(), SoundEvents.EVOKER_PREPARE_ATTACK, 1.2F, 0.5F + line * 0.15F);
                }
                SukunaFX.cursedGlow(level, handPos(player), 6);
                FX.ring(level, FX.dust(SukunaFX.SLASH_WHITE, 0.5F), player.position().add(0, 0.1, 0), 1.5 + (age % 20) * 0.08, 16);
                if (age < 60) {
                    return true;
                }
                SukunaChantPayload.sendAround(level, player.position(), 48, "chant.jjkfruits.wcs.cut", 0xFFFFFF, 30);
                worldSlash(level, player, player.getEyePosition(), player.getLookAngle(), 54.0, 7.0, WCS_DAMAGE);
                return false;
            });
            return true;
        }
    });

    /**
     * A huge flat slash: length {@code length} along {@code dir}, {@code halfWidth} to each side. The player's slash
     * also cuts a thin plane through every block in its path.
     */
    public static void worldSlash(ServerLevel level, LivingEntity attacker, Vec3 origin, Vec3 dir, double length, double halfWidth, float damage) {
        Vec3 f = dir.normalize();
        Vec3 right = Math.abs(f.y) < 0.95 ? f.cross(new Vec3(0, 1, 0)).normalize() : new Vec3(1, 0, 0);
        Vec3 normal = right.cross(f).normalize();
        SukunaFX.sound(level, origin, ModSounds.SLASH_BIG, 4.0F, 0.6F);
        SukunaFX.sound(level, origin, SoundEvents.GLASS_BREAK, 2.0F, 0.4F);
        FX.flashAround(level, origin, length + 16, 0xFFFFFF, 0.7F, 10);
        FX.shakeAround(level, origin, length + 16, 1.4F, 24);
        // damage once, everything in the slab
        AABB box = new AABB(origin, origin.add(f.scale(length))).inflate(halfWidth + 2);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != attacker && e.isAlive() && !e.isSpectator())) {
            Vec3 rel = e.getBoundingBox().getCenter().subtract(origin);
            double along = rel.dot(f);
            double side = rel.dot(right);
            double off = rel.dot(normal);
            if (along > 0 && along < length && Math.abs(side) < halfWidth && Math.abs(off) < 1.0 + e.getBbHeight() * 0.5) {
                e.hurtServer(level, CursedPowers.damage(level, CursedPowers.WORLD_SLASH, attacker), damage);
                SukunaFX.slashAt(level, e.getBoundingBox().getCenter(), f, 1.6);
                SukunaCombat.knockFrom(e, origin, 0.8, 0.3);
            }
        }
        // the visible cut sweeps forward over a few ticks and the rift lingers
        SukunaTasks.repeat(0, age -> {
            if (age < 8) {
                double a0 = age * length / 8.0;
                for (double a = a0; a < a0 + length / 8.0; a += 1.6) {
                    Vec3 mid = origin.add(f.scale(a));
                    SukunaFX.slashLine(level, mid.subtract(right.scale(halfWidth)), mid.add(right.scale(halfWidth)));
                }
                if (attacker instanceof ServerPlayer) {
                    cutPlane(level, origin, f, right, normal, Math.max(1.0, a0), a0 + length / 8.0, halfWidth);
                }
            }
            if (age % 3 == 0) {
                FX.line(level, FX.dust(0x050505, 1.2F), origin.add(f.scale(2)), origin.add(f.scale(length)), 1.0);
            }
            return age < 30;
        });
    }

    private static final int CUT_FLAGS = net.minecraft.world.level.block.Block.UPDATE_CLIENTS
        | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE | net.minecraft.world.level.block.Block.UPDATE_SUPPRESS_DROPS;

    /**
     * Cut every block in a thin plane (about one block thick) between {@code from} and {@code to} along the slash.
     * Space itself is cut, so hard blocks and obsidian go too; bedrock, block entities (chests etc.) and domain blocks
     * stay, and nothing is cut when the mobGriefing game rule is off. The cut blocks vanish without drops.
     */
    private static void cutPlane(ServerLevel level, Vec3 origin, Vec3 f, Vec3 right, Vec3 normal, double from, double to, double halfWidth) {
        java.util.Set<BlockPos> cut = new java.util.LinkedHashSet<>();
        for (double a = from; a < to; a += 0.5) {
            for (double s = -halfWidth; s <= halfWidth; s += 0.5) {
                for (double o = -0.4; o <= 0.4; o += 0.8) {
                    cut.add(BlockPos.containing(origin.add(f.scale(a)).add(right.scale(s)).add(normal.scale(o))));
                }
            }
        }
        BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        int n = 0;
        for (BlockPos p : cut) {
            BlockState state = level.getBlockState(p);
            if (state.isAir() || level.getBlockEntity(p) != null || !CursedPowers.canTechniqueBreak(level, p, state, false)) {
                continue;
            }
            level.setBlock(p, air, CUT_FLAGS);
            if (n++ % 6 == 0) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 3, 0.3, 0.2, 0.3, 0.05);
            }
        }
    }

    // ---- Domain Amplification -------------------------------------------------------------------------------

    /**
     * Domain Amplification (toggle): coats the body in Sukuna's domain. Melee hits add a sure-hit strike that pierces
     * Infinity, technique damage taken is reduced by 30%. Drains energy; using another technique ends it.
     */
    public static final Technique DOMAIN_AMPLIFICATION = Techniques.register(new Technique("domain_amplification", Sorcerer.SUKUNA) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 100.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 60;
        }

        @Override
        public boolean isToggle() {
            return true;
        }

        @Override
        public boolean isToggledOn(CursedData data) {
            return AMPLIFIED_VIEW.getOrDefault(data, Boolean.FALSE);
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            boolean on = !isAmplified(player);
            setAmplified(player, on);
            ServerLevel level = player.level();
            if (on) {
                FX.sphere(level, FX.dust(SukunaFX.CURSED_RED, 1.2F), player.position().add(0, 1, 0), 1.3, 60, false);
                SukunaFX.sound(level, player.position(), SoundEvents.BEACON_ACTIVATE, 1.0F, 0.6F);
            } else {
                SukunaFX.sound(level, player.position(), SoundEvents.BEACON_DEACTIVATE, 1.0F, 0.6F);
            }
            return true;
        }
    });

    public static boolean isAmplified(LivingEntity e) {
        return e instanceof ServerPlayer p && p.getData(SukunaRegistry.AMPLIFIED.get());
    }

    public static void setAmplified(ServerPlayer player, boolean on) {
        player.setData(SukunaRegistry.AMPLIFIED.get(), on);
        AMPLIFIED_VIEW.put(CursedData.get(player), on);
        CursedData.get(player).markDirty();
    }

    /** Sukuna cannot use other techniques while amplified (canon): using one switches amplification off. */
    public static void dropAmplification(ServerPlayer player) {
        if (isAmplified(player)) {
            setAmplified(player, false);
            SukunaFX.sound(player.level(), player.position(), SoundEvents.BEACON_DEACTIVATE, 0.8F, 0.8F);
        }
    }

    // ---- Malevolent Shrine (domain expansion) ---------------------------------------------------------------

    /** Open domain (no barrier): the slashes reach every living thing within 200 blocks. */
    public static final int SHRINE_RADIUS = 200;
    public static final int SHRINE_DURATION = 400;
    public static final float SHRINE_DAMAGE = 2.5F;

    public static final Technique MALEVOLENT_SHRINE = Techniques.register(new Technique("malevolent_shrine", Sorcerer.SUKUNA) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 700.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 1800;
        }

        @Override
        public boolean isDomain() {
            return true;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            dropAmplification(player);
            ServerLevel level = player.level();
            DomainManager.Result result = DomainManager.open(new MalevolentShrineDomain(level, player, SHRINE_RADIUS, SHRINE_DURATION, SHRINE_DAMAGE, true));
            switch (result) {
                case TOO_CLOSE -> {
                    player.sendOverlayMessage(Component.translatable("message.jjkfruits.domain_too_close").withStyle(ChatFormatting.GRAY));
                    return false;
                }
                case ALREADY_OPEN -> {
                    player.sendOverlayMessage(Component.translatable("message.jjkfruits.domain_already").withStyle(ChatFormatting.GRAY));
                    return false;
                }
                default -> {
                    SukunaFX.cursedGlow(level, handPos(player), 30);
                    return true;
                }
            }
        }
    });

    // ---- helpers --------------------------------------------------------------------------------------------

    /** Roughly where the main hand is, for charge effects. */
    public static Vec3 handPos(LivingEntity e) {
        Vec3 look = e.getLookAngle();
        Vec3 right = new Vec3(-look.z, 0, look.x);
        right = right.lengthSqr() < 1.0E-4 ? Vec3.ZERO : right.normalize();
        return e.getEyePosition().add(look.scale(0.8)).add(right.scale(0.35)).add(0, -0.35, 0);
    }

    /** The living entity under the crosshair within {@code range}, or null. */
    public static LivingEntity crosshairTarget(ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        BlockHitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (block.getType() == HitResult.Type.BLOCK) {
            end = block.getLocation();
        }
        AABB box = player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, box,
            e -> e instanceof LivingEntity l && l.isAlive() && !e.isSpectator() && e != player, range * range);
        if (hit != null && hit.getEntity() instanceof LivingEntity l) {
            return l;
        }
        // forgiving fallback: nearest living entity right in front
        LivingEntity best = null;
        double bestD = 3.0;
        for (Entity e : player.level().getEntities(player, player.getBoundingBox().inflate(3.0))) {
            if (e instanceof LivingEntity l && l.isAlive() && !l.isSpectator()) {
                Vec3 to = l.getBoundingBox().getCenter().subtract(eye);
                double d = to.length();
                if (d < bestD && to.normalize().dot(player.getLookAngle()) > 0.6) {
                    best = l;
                    bestD = d;
                }
            }
        }
        return best;
    }
}
