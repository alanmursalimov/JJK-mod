package com.jjkfruits.gojo.tech;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.gojo.GojoTasks;
import com.jjkfruits.network.GesturePayload;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Hollow Technique: Purple. The caster points up with one finger, Red and Blue circle above it and become one, the arm
 * comes down to where he looks ({@link GesturePayload.Gesture#PURPLE}, drawn by the client), and the imaginary mass
 * erases everything in its path: a huge sphere that flies forward deleting blocks (no drops) and dealing
 * {@link #DAMAGE} armour-piercing damage once to everything it touches.
 * Sneak while casting for the chanted 200% version: longer charge, bigger, flies 1000 blocks and kills anything it touches.
 */
public final class PurpleTask implements GojoTasks.Task {
    public static final float DAMAGE = 50.0F;
    /** The 200% (chanted) Purple kills anything it touches (armour, Infinity and Sukuna's toughness don't help). */
    public static final float ONE_SHOT_DAMAGE = 1_000_000.0F;
    private static final int ERASE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
    private static final String[] CHANT = {
        "Phase... Twilight.", "Eyes of Wisdom.", "Nine Ropes. Polarized Light.", "Crow and Declaration.", "Between Front and Back."
    };

    private final ServerLevel level;
    private final ServerPlayer caster;
    private final boolean chanted;
    private final int chargeTicks;
    private final double radius;
    private final int flightTicks;
    private final double speed;
    /** Chanted Purple flies this far (loading chunks ahead of it), the normal one {@code flightTicks * speed}. */
    public static final double CHANTED_RANGE = 1000.0;
    private static final double CHANTED_SPEED = 4.0;
    private static final int MAX_CHUNK_WAIT = 200;
    private double traveled;
    private int waited;
    private int age;
    private Vec3 pos = Vec3.ZERO;
    private Vec3 dir = Vec3.ZERO;
    private @Nullable Domain startDomain;
    private final Set<UUID> hit = new HashSet<>();

    public PurpleTask(ServerLevel level, ServerPlayer caster, boolean chanted) {
        this.level = level;
        this.caster = caster;
        this.chanted = chanted;
        this.chargeTicks = chanted ? 60 : 30;
        this.radius = chanted ? 5.5 : 3.6;
        this.flightTicks = chanted ? Integer.MAX_VALUE : 50;
        this.speed = chanted ? CHANTED_SPEED : 1.7;
        caster.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, this.chargeTicks, 3, false, false, false));
        GesturePayload.send(caster, GesturePayload.Gesture.PURPLE, this.chargeTicks);
        FX.sound(level, caster.position(), ModSounds.CHARGE, 2.0F, 40.0F / this.chargeTicks); // the sound lasts 40 ticks at pitch 1
    }

    public int chargeTicks() {
        return this.chargeTicks;
    }

    @Override
    public boolean tick() {
        this.age++;
        // Once launched it keeps going even if Gojo dies or leaves.
        if (this.age <= this.chargeTicks && (!this.caster.isAlive() || this.caster.level() != this.level)) {
            GesturePayload.send(this.caster, GesturePayload.Gesture.PURPLE, 0);
            return false;
        }
        if (this.age <= this.chargeTicks) {
            charge();
            return true;
        }
        if (this.age == this.chargeTicks + 1) {
            launch();
        }
        return fly();
    }

    /** Red and Blue meet above the finger (drawn by the client); a ring shows how wide the sphere will be. */
    private void charge() {
        float t = this.age / (float) this.chargeTicks;
        Vec3 look = this.caster.getLookAngle().normalize();
        boolean merged = t >= GesturePayload.PURPLE_MEET;
        if (this.age == Math.round(this.chargeTicks * GesturePayload.PURPLE_MEET)) {
            FX.sound(this.level, this.caster.getEyePosition(), ModSounds.BURST, 1.2F, 1.5F);
        }
        if (merged) {
            Vec3 seed = this.caster.getEyePosition().add(t < GesturePayload.PURPLE_DOWN ? new Vec3(0, 1.2, 0) : look.scale(1.8));
            FX.implode(this.level, FX.dust(FX.LIGHT_PURPLE, 0.8F), seed, 2.5, 2 + (int) (5 * t));
        }
        // it stands where the sphere will start and is as wide as it
        if (merged && this.age % 2 == 0) {
            FX.ring(this.level, FX.dust(FX.PURPLE, 1.2F), this.caster.getEyePosition().add(look.scale(this.radius + 1.0)), look, this.radius, 28, this.age * 0.1);
        }
        if (this.chanted && this.age % 12 == 1) {
            int line = Math.min(CHANT.length - 1, this.age / 12);
            Component msg = Component.literal(CHANT[line]).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC);
            for (ServerPlayer p : this.level.players()) {
                if (p.distanceTo(this.caster) < 40) {
                    p.sendOverlayMessage(msg);
                }
            }
        }
    }

    private void launch() {
        this.dir = this.caster.getLookAngle().normalize();
        this.pos = this.caster.getEyePosition().add(this.dir.scale(this.radius + 1.0));
        this.startDomain = DomainManager.domainAt(this.level, this.pos);
        Component name = Component.literal(this.chanted ? "Hollow Purple  200%" : "Hollow Technique: Purple").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD);
        this.caster.sendOverlayMessage(name);
        FX.sound(this.level, this.pos, ModSounds.PURPLE, 4.0F, this.chanted ? 0.8F : 1.0F);
        FX.sound(this.level, this.pos, ModSounds.IMPACT_HEAVY, 3.0F, 0.7F);
        FX.flashAround(this.level, this.pos, 64, 0xA020F0, 0.55F, 14);
        FX.shakeAround(this.level, this.pos, 80, 1.6F, 30);
        FX.explode(this.level, FX.dust(FX.PURPLE, 3.0F), this.pos, 40, 1.0);
        Vfx.burst(this.level, this.pos, (float) (this.radius * 1.2), FX.PURPLE, 10);
        Vfx.wave(this.level, this.caster.position(), (float) this.radius, FX.PURPLE, 14);
    }

    private boolean fly() {
        int flown = this.age - this.chargeTicks;
        if (flown > this.flightTicks) {
            fade();
            return false;
        }
        if (this.traveled >= CHANTED_RANGE) {
            fade();
            return false;
        }
        if (this.chanted) {
            // Load the chunks ahead (asynchronously) and wait at the edge of the loaded world instead of
            // generating terrain on the main thread.
            for (int ahead = 16; ahead <= 48; ahead += 16) {
                Vec3 p = this.pos.add(this.dir.scale(ahead));
                this.level.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL, ChunkPos.containing(BlockPos.containing(p)), 2);
            }
            Vec3 next = this.pos.add(this.dir.scale(this.speed + this.radius + 2));
            if (!this.level.isLoaded(BlockPos.containing(next)) && this.level.isInWorldBounds(BlockPos.containing(next))) {
                if (++this.waited > MAX_CHUNK_WAIT) {
                    fade();
                    return false;
                }
                visuals(flown);
                return true;
            }
        }
        // move in small steps so nothing is skipped
        double stepLen = this.chanted ? 1.0 : 0.8;
        int steps = (int) Math.ceil(this.speed / stepLen);
        for (int s = 0; s < steps; s++) {
            this.pos = this.pos.add(this.dir.scale(this.speed / steps));
            this.traveled += this.speed / steps;
            if (DomainManager.domainAt(this.level, this.pos) != this.startDomain || !this.level.isInWorldBounds(BlockPos.containing(this.pos))) {
                fade();
                return false;
            }
            erase();
        }
        visuals(flown);
        return true;
    }

    private void erase() {
        int r = (int) Math.ceil(this.radius);
        BlockPos c = BlockPos.containing(this.pos);
        double r2 = this.radius * this.radius;
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    BlockPos p = c.offset(dx, dy, dz);
                    if (p.distToCenterSqr(this.pos) > r2) {
                        continue;
                    }
                    BlockState state = this.level.getBlockState(p);
                    if (!state.isAir() && CursedPowers.canTechniqueBreak(this.level, p, state, false)) {
                        this.level.setBlock(p, air, ERASE_FLAGS);
                    }
                }
            }
        }
        AABB box = new AABB(this.pos, this.pos).inflate(this.radius + 0.5);
        for (Entity e : this.level.getEntities((Entity) null, box, e -> e != this.caster && e.isAlive() && !e.isSpectator())) {
            if (e.getBoundingBox().distanceToSqr(this.pos) > (this.radius + 0.5) * (this.radius + 0.5)) {
                continue;
            }
            if (e instanceof LivingEntity le) {
                if (this.hit.add(le.getUUID())) {
                    le.hurtServer(this.level, CursedPowers.damage(this.level, CursedPowers.HOLLOW_PURPLE, this.caster), this.chanted ? ONE_SHOT_DAMAGE : DAMAGE);
                    le.setDeltaMovement(le.getDeltaMovement().add(this.dir.scale(1.5)).add(0, 0.4, 0));
                    le.hurtMarked = true;
                    FX.explode(this.level, FX.dust(FX.LIGHT_PURPLE, 2.0F), le.position().add(0, 1, 0), 40, 0.6);
                }
            } else if (e instanceof ItemEntity || e instanceof ExperienceOrb || e instanceof Projectile) {
                e.discard();
            }
        }
    }

    private void visuals(int flown) {
        double r = this.radius;
        Vfx.orb(this.level, this.pos, this.dir.scale(this.speed), (float) r, FX.PURPLE, 4);
        // lightning crawls over the edge of what it erases
        Vec3 a = randomUnit();
        Vec3 b = a.add(randomUnit().scale(0.8)).normalize();
        Vfx.bolt(this.level, this.pos.add(a.scale(r * 1.05)), this.pos.add(b.scale(r * 1.2)), FX.LIGHT_PURPLE, 4);
        FX.sphere(this.level, FX.dust(FX.LIGHT_PURPLE, 2.5F), this.pos, r, 16, false);
        FX.burst(this.level, ParticleTypes.REVERSE_PORTAL, this.pos.subtract(this.dir.scale(r)), 8, r * 0.4, 0.1);
        if (flown % 4 == 0) {
            this.level.playSound(null, this.pos.x, this.pos.y, this.pos.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 3.0F, 0.5F);
        }
        if (flown % 6 == 0) {
            FX.shakeAround(this.level, this.pos, 24, 0.6F, 8);
        }
    }

    private Vec3 randomUnit() {
        return new Vec3(this.level.getRandom().nextGaussian(), this.level.getRandom().nextGaussian(), this.level.getRandom().nextGaussian()).normalize();
    }

    private void fade() {
        FX.explode(this.level, FX.dust(FX.LIGHT_PURPLE, 3.0F), this.pos, 30, 0.8);
        Vfx.burst(this.level, this.pos, (float) (this.radius * 1.5), FX.PURPLE, 14);
        FX.sound(this.level, this.pos, ModSounds.BURST, 3.0F, 0.6F);
    }
}
