package com.jjkfruits.chars.yuta;

import java.util.ArrayList;
import java.util.function.BooleanSupplier;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.gojo.Aim;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.summons.SummonKind;
import com.jjkfruits.summons.Summons;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Yuta Okkotsu's techniques. Copy takes one technique from a player you look at (or a Blaze, Creeper or Enderman
 * you look at) and Mimicry uses it. Registration order = cycle order; the three mob copies are not in the cycle.
 */
public final class YutaTechniques {
    /** Copied technique: index into {@link Techniques#all()} (the copy is saved per player). */
    public static final String COPIED = "yuta.copied";
    public static final String RIKA_ON = "yuta.rika_on";
    public static final String RIKA_FULL = "yuta.rika_full";
    /** Game time at which Rika (either form) has to go back into the ring. */
    public static final String RIKA_UNTIL = "yuta.rika_until";
    /** Old key (full form only); still cleared. */
    public static final String RIKA_FULL_UNTIL = "yuta.rika_full_until";

    private static final int COPY_RANGE = 8;
    private static final int OUTPUT_RANGE = 10;
    private static final float BEAM_DAMAGE = 40.0F;
    private static final int BEAM_LENGTH = 60;

    // ---- copies of mobs (not in the cycle) -------------------------------------------------------------------

    /** Copied from a Blaze: a fireball that bursts where it lands. */
    public static final Technique COPIED_FIREBALL = Techniques.register(new Technique("copied_fireball", Sorcerer.YUTA) {
        @Override
        public boolean inCycle() {
            return false;
        }

        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 300.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 3;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            if (!(player.level() instanceof ServerLevel level)) {
                return false;
            }
            Vec3 start = player.getEyePosition().add(player.getLookAngle().scale(1.2));
            Vec3 dir = player.getLookAngle().scale(1.0);
            YutaEvents.addTask(new Fireball(level, player, start, dir));
            return true;
        }
    });

    /** Copied from a Creeper: an explosion where you look. */
    public static final Technique COPIED_EXPLOSION = Techniques.register(new Technique("copied_explosion", Sorcerer.YUTA) {
        @Override
        public boolean inCycle() {
            return false;
        }

        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 600.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 8;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            if (!(player.level() instanceof ServerLevel level)) {
                return false;
            }
            Aim aim = Aim.of(player, 12);
            Vec3 at = aim.hitSomething ? aim.pulledBack(player, 1.0) : player.getEyePosition().add(player.getLookAngle().scale(12));
            boom(level, player, at, 4.5, 14.0F, 2);
            return true;
        }
    });

    /** Copied from an Enderman: blink to the spot you look at (up to 12 blocks). */
    public static final Technique COPIED_TELEPORT = Techniques.register(new Technique("copied_teleport", Sorcerer.YUTA) {
        @Override
        public boolean inCycle() {
            return false;
        }

        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 250.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 4;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            if (!(player.level() instanceof ServerLevel level)) {
                return false;
            }
            Aim aim = Aim.of(player, 12);
            Vec3 feet = aim.hitSomething ? aim.pulledBack(player, 1.0).add(0, -1.62, 0) : player.getEyePosition().add(player.getLookAngle().scale(12)).add(0, -1.62, 0);
            if (!level.getBlockState(BlockPos.containing(feet.add(0, 1, 0))).isAir() || !DomainManager.canTeleport(player, feet)) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.yuta.no_room").withStyle(ChatFormatting.GRAY));
                return false;
            }
            Vec3 from = player.position();
            player.teleportTo(feet.x, feet.y, feet.z);
            player.fallDistance = 0;
            FX.burst(level, ParticleTypes.PORTAL, from.add(0, 1, 0), 40, 0.4, 0.4);
            FX.burst(level, ParticleTypes.REVERSE_PORTAL, feet.add(0, 1, 0), 40, 0.4, 0.2);
            level.playSound(null, feet.x, feet.y, feet.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
            return true;
        }
    });

    // ---- Copy and Mimicry --------------------------------------------------------------------------------------

    public static final Technique COPY = Techniques.register(new Technique("copy", Sorcerer.YUTA) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 200.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 5;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            Aim aim = Aim.of(player, COPY_RANGE);
            LivingEntity target = aim.entity != null ? aim.entity : assistTarget(player);
            if (target == null || target == player) {
                // Copy really needs someone to copy from: say so and show where the look went.
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.yuta.look_at_target").withStyle(ChatFormatting.GRAY));
                if (player.level() instanceof ServerLevel level) {
                    FX.burst(level, FX.dust(0xB0A0FF, 0.9F), aim.pos, 10, 0.3, 0.05);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.6F, 0.6F);
                }
                return false;
            }
            Technique copied;
            if (target instanceof ServerPlayer other) {
                List<Technique> pool = copyablePool(other);
                if (pool.isEmpty()) {
                    player.sendOverlayMessage(Component.translatable("message.jjkfruits.yuta.nothing_to_copy").withStyle(ChatFormatting.GRAY));
                    return false;
                }
                copied = pool.get(player.getRandom().nextInt(pool.size()));
            } else {
                copied = mobCopy(target);
                if (copied == null) {
                    player.sendOverlayMessage(Component.translatable("message.jjkfruits.yuta.nothing_to_copy").withStyle(ChatFormatting.GRAY));
                    return false;
                }
            }
            data.setVar(COPIED, Techniques.all().indexOf(copied));
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.yuta.copied", copied.name()).withStyle(copied.owner.chat));
            if (player.level() instanceof ServerLevel level) {
                FX.explode(level, FX.dust(copied.owner.color, 1.5F), target.position().add(0, target.getBbHeight() / 2, 0), 60, 0.5);
            }
            return true;
        }
    });

    public static final Technique MIMICRY = Techniques.register(new Technique("mimicry", Sorcerer.YUTA) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            Technique t = copied(d);
            if (t == null || t.isToggle() && t.isToggledOn(d)) {
                return 0.0F;
            }
            return CursedPowers.costFor(p, t, d);
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            Technique t = copied(data);
            if (t == null) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.yuta.copy_first").withStyle(ChatFormatting.GRAY));
                return false;
            }
            long now = player.level().getGameTime();
            if (data.onCooldown(t.id, now)) {
                long left = (data.cooldownEnd(t.id) - now + 19) / 20;
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.cooldown", t.name(), left).withStyle(t.owner.chat));
                return false;
            }
            if (!t.activate(player, data)) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.yuta.mimicry_failed", t.name()).withStyle(ChatFormatting.DARK_GRAY));
                return false;
            }
            data.setCooldown(t.id, now, t.cooldown(player, data));
            return true;
        }
    });

    // ---- Rika ---------------------------------------------------------------------------------------------------

    /**
     * Rika: a toggle. Use to call her (partial manifestation); sneak while using it for the full form. Either way she
     * stays at most 5 minutes, then returns to the ring and Rika cools down for 5 minutes; sending her back earlier
     * (use it again) only costs a 1 minute cooldown. The clock runs in {@link YutaEvents}.
     */
    public static final Technique RIKA = Techniques.register(new Technique("rika", Sorcerer.YUTA) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return p.isShiftKeyDown() ? 1500.0F : 400.0F;
        }

        @Override
        public boolean isToggle() {
            return true;
        }

        @Override
        public boolean isToggledOn(CursedData data) {
            return isRikaOn(data);
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            long now = player.level().getGameTime();
            if (isRikaOn(data)) {
                // sent back before her time is up: short cooldown
                YutaEvents.sendRikaBack(player);
                YutaEvents.endRika(player, data, YutaEvents.RIKA_EARLY_COOLDOWN);
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.yuta.rika_dismissed").withStyle(ChatFormatting.LIGHT_PURPLE));
                return true;
            }
            boolean full = player.isShiftKeyDown();
            if (!Summons.summon(player, full ? SummonKind.RIKA_FULL : SummonKind.RIKA)) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.yuta.summon_failed").withStyle(ChatFormatting.DARK_GRAY));
                return false;
            }
            data.setVar(RIKA_ON, 1.0);
            data.setVar(RIKA_UNTIL, now + YutaEvents.RIKA_TICKS);
            if (full) {
                data.setVar(RIKA_FULL, 1.0);
            }
            return true;
        }
    });

    /** Pure Love Beam: a huge line of cursed energy, only while Rika is out. Half of the whole energy bar. */
    public static final Technique PURE_LOVE_BEAM = Techniques.register(new Technique("pure_love_beam", Sorcerer.YUTA) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return d.maxEnergy() / 2.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 20;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            if (!isRikaOn(data)) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.yuta.needs_rika").withStyle(ChatFormatting.GRAY));
                return false;
            }
            if (!(player.level() instanceof ServerLevel level)) {
                return false;
            }
            Vec3 start = player.getEyePosition().add(player.getLookAngle().scale(0.8));
            Vec3 dir = player.getLookAngle();
            Vec3 end = start.add(dir.scale(BEAM_LENGTH));
            beam(level, player, start, end);
            return true;
        }
    });

    /** Reverse Cursed Technique: Output. Heals the player or mob you look at fully and clears their bad effects. */
    public static final Technique OUTPUT = Techniques.register(new Technique("reverse_cursed_output", Sorcerer.YUTA) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 800.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 30;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            Aim aim = Aim.of(player, OUTPUT_RANGE);
            LivingEntity target = aim.entity != null ? aim.entity : player;
            if (target == player) {
                // Nobody in the crosshair: Yuta mends himself.
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.yuta.healed_self").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            target.setHealth(target.getMaxHealth());
            for (MobEffectInstance inst : new ArrayList<>(target.getActiveEffects())) {
                if (inst.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                    target.removeEffect(inst.getEffect());
                }
            }
            if (player.level() instanceof ServerLevel level) {
                Vec3 c = target.position().add(0, target.getBbHeight() / 2, 0);
                FX.explode(level, FX.dust(0xFFC0E0, 1.6F), c, 60, 0.5);
                FX.burst(level, ParticleTypes.HEART, c, 10, 0.5, 0.05);
                FX.ring(level, FX.dust(0xFFC0E0, 1.2F), target.position().add(0, 0.1, 0), 1.0, 20);
                FX.burst(level, ParticleTypes.END_ROD, c, 12, 0.5, 0.08);
                level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 1.4F);
            }
            if (target instanceof ServerPlayer p && p != player) {
                p.sendOverlayMessage(Component.translatable("message.jjkfruits.yuta.healed_by", player.getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            return true;
        }
    });

    /** Domain: Authentic Mutual Love. */
    public static final Technique AUTHENTIC_MUTUAL_LOVE = Techniques.register(new Technique("authentic_mutual_love", Sorcerer.YUTA) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 2000.0F;
        }

        @Override
        public boolean isDomain() {
            return true;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            return YutaDomain.cast(player, copied(data));
        }
    });

    private YutaTechniques() {
    }

    public static void init() {
        // Static registration above; nothing else to do.
    }

    public static boolean isRikaOn(CursedData data) {
        return data.getVar(RIKA_ON, 0.0) == 1.0;
    }

    /** The technique Yuta copied, or null. */
    public static @Nullable Technique copied(CursedData data) {
        if (!data.vars.containsKey(COPIED)) {
            return null;
        }
        List<Technique> all = Techniques.all();
        int i = (int) data.getVar(COPIED, -1.0);
        return i >= 0 && i < all.size() ? all.get(i) : null;
    }

    /** Techniques a player can be copied from: every fruit or Gojo/Sukuna technique they have, except domains and Yuta's own. */
    private static List<Technique> copyablePool(ServerPlayer other) {
        CursedData od = CursedData.get(other);
        List<Technique> pool = new ArrayList<>();
        for (Technique t : Techniques.all()) {
            if (t.owner == Sorcerer.SHARED || t.owner == Sorcerer.YUTA || t.isDomain() || !t.inCycle()) {
                continue;
            }
            if (Techniques.canUse(od, t)) {
                pool.add(t);
            }
        }
        return pool;
    }

    /**
     * Generous aim for Copy: when the crosshair is not exactly on someone, the nearest player (or Blaze, Creeper,
     * Enderman) within {@link #COPY_RANGE} blocks and about 30 degrees of the view direction is taken.
     */
    private static @Nullable LivingEntity assistTarget(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, eye).inflate(COPY_RANGE),
                e -> e != player && e.isAlive() && !e.isSpectator() && (e instanceof ServerPlayer || mobCopy(e) != null))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double d = to.length();
            if (d < 1.0E-3 || d > COPY_RANGE || to.scale(1.0 / d).dot(look) < 0.87) {
                continue;
            }
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    private static @Nullable Technique mobCopy(LivingEntity target) {
        if (target instanceof Blaze) {
            return COPIED_FIREBALL;
        }
        if (target instanceof Creeper) {
            return COPIED_EXPLOSION;
        }
        if (target instanceof EnderMan) {
            return COPIED_TELEPORT;
        }
        return null;
    }

    /** Explosion: knocks, hurts and breaks blocks lightly (only with mob griefing on). */
    static void boom(ServerLevel level, ServerPlayer player, Vec3 at, double radius, float damage, int breakRadius) {
        FX.explode(level, FX.dust(0xFF7A1A, 2.5F), at, 120, 1.0);
        FX.burst(level, ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0);
        FX.shakeAround(level, at, radius * 4, 1.0F, 15);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.0F, 0.9F);
        AABB box = new AABB(at, at).inflate(radius);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive())) {
            Vec3 d = e.position().add(0, e.getBbHeight() / 2, 0).subtract(at);
            if (d.length() > radius) {
                continue;
            }
            e.hurtServer(level, CursedPowers.damage(level, CursedPowers.CURSED_TECHNIQUE, player), damage);
            e.setDeltaMovement(e.getDeltaMovement().add(d.normalize().scale(1.2)).add(0, 0.4, 0));
            e.hurtMarked = true;
        }
        for (int dx = -breakRadius; dx <= breakRadius; dx++) {
            for (int dy = -breakRadius; dy <= breakRadius; dy++) {
                for (int dz = -breakRadius; dz <= breakRadius; dz++) {
                    BlockPos p = BlockPos.containing(at).offset(dx, dy, dz);
                    BlockState s = level.getBlockState(p);
                    if (p.distSqr(BlockPos.containing(at)) <= breakRadius * breakRadius && CursedPowers.canTechniqueBreak(level, p, s, false)
                        && level.getRandom().nextFloat() < 0.5F) {
                        level.destroyBlock(p, true, player, 512);
                    }
                }
            }
        }
    }

    /** Pure Love: a straight beam; hits everything along the line and cuts through blocks near it. */
    static void beam(ServerLevel level, ServerPlayer player, Vec3 start, Vec3 end) {
        Vec3 d = end.subtract(start);
        double len2 = d.lengthSqr();
        AABB box = new AABB(start, end).inflate(2.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive() && !e.isSpectator())) {
            Vec3 p = e.position().add(0, e.getBbHeight() / 2, 0);
            double t = Math.max(0, Math.min(1, p.subtract(start).dot(d) / len2));
            Vec3 closest = start.add(d.scale(t));
            if (closest.distanceTo(p) <= 1.5 + e.getBbWidth() / 2) {
                e.hurtServer(level, CursedPowers.damage(level, CursedPowers.CURSED_TECHNIQUE, player), BEAM_DAMAGE);
                e.setDeltaMovement(e.getDeltaMovement().add(d.normalize().scale(1.5)));
                e.hurtMarked = true;
            }
        }
        for (int i = 0; i <= BEAM_LENGTH; i++) {
            Vec3 at = start.add(d.normalize().scale(i));
            BlockPos center = BlockPos.containing(at);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos p = center.offset(dx, dy, dz);
                        BlockState s = level.getBlockState(p);
                        if (CursedPowers.canTechniqueBreak(level, p, s, false) && level.getRandom().nextFloat() < 0.35F) {
                            level.destroyBlock(p, true, player, 512);
                        }
                    }
                }
            }
        }
        Vec3 dir = d.normalize();
        Vec3 from = start.add(dir.scale(1.2)).add(0, -0.8, 0); // below the eyes, so the caster can see past the beam
        Vfx.beam(level, from, end, 0.9F, Sorcerer.YUTA.color, 16); // with its glow as wide as it hits
        Vfx.burst(level, end, 3.0F, Sorcerer.YUTA.color, 12);
        FX.line(level, FX.dust(Sorcerer.YUTA.color, 2.2F), from, end, 1.5);
        FX.shakeAround(level, start, 40, 1.2F, 20);
        FX.flash(player, Sorcerer.YUTA.color, 0.5F, 14);
        FX.sound(level, start, ModSounds.BEAM, 3.0F, 1.0F);
        FX.sound(level, end, ModSounds.BURST, 2.0F, 1.0F);
    }

    /** A fireball flying a block per tick until it hits something; then it bursts and sets things on fire. */
    private static final class Fireball implements BooleanSupplier {
        private final ServerLevel level;
        private final ServerPlayer owner;
        private Vec3 pos;
        private final Vec3 step;
        private int life = 60;

        Fireball(ServerLevel level, ServerPlayer owner, Vec3 pos, Vec3 dir) {
            this.level = level;
            this.owner = owner;
            this.pos = pos;
            this.step = dir.normalize().scale(1.0);
        }

        @Override
        public boolean getAsBoolean() {
            this.life--;
            Vec3 next = this.pos.add(this.step);
            FX.point(this.level, ParticleTypes.FLAME, this.pos);
            FX.point(this.level, FX.dust(0xFF7A1A, 1.2F), this.pos);
            boolean hit = !this.level.getBlockState(BlockPos.containing(next)).getCollisionShape(this.level, BlockPos.containing(next)).isEmpty();
            LivingEntity victim = null;
            for (LivingEntity e : this.level.getEntitiesOfClass(LivingEntity.class, new AABB(next, next).inflate(0.8), e -> e != this.owner && e.isAlive())) {
                victim = e;
                break;
            }
            if (hit || victim != null || this.life <= 0) {
                boom(this.level, this.owner, next, 3.0, 8.0F, 0);
                for (LivingEntity e : this.level.getEntitiesOfClass(LivingEntity.class, new AABB(next, next).inflate(3.0), e -> e != this.owner && e.isAlive())) {
                    e.setRemainingFireTicks(20 * 4);
                }
                return false;
            }
            this.pos = next;
            return true;
        }
    }
}
