package com.jjkfruits.sukuna.domain;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.registry.ModBlocks;
import com.jjkfruits.sukuna.SukunaFX;
import com.jjkfruits.util.FX;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Malevolent Shrine. A shrine stands at the centre; its platform is the only place without slashes. Everywhere else
 * slashes keep landing on a fixed rhythm (4 beats, then a lull). Knockback grows the closer a victim gets to the
 * shrine, but during the lull anyone can walk in. The caster is never hit.
 */
public class MalevolentShrineDomain extends Domain {
    /** Rhythm: a slash beat every BEAT ticks for BEATS beats, then a lull until CYCLE. */
    public static final int BEAT = 20;
    public static final int BEATS = 4;
    public static final int CYCLE = 100;

    /** Open shrine: knockback grows within this distance of the shrine. */
    public static final double OPEN_PUSH_RANGE = 24.0;
    /** Open shrine: the shrine's own space (cleared, then built; protected while the domain stands). */
    public static final int OPEN_FOOTPRINT = 10;
    public static final int OPEN_CLEAR_HEIGHT = ShrineBuilder.TOP + 3;

    private final float slashDamage;
    private final Direction front;
    private final boolean open;
    /** Free ground for whoever must leave the shrine when it ends. */
    private Vec3 castFrom;
    /** The roof top was inside rock before the shrine cleared it: that rock comes back. */
    private boolean buried;

    /** Closed (barrier) shrine, used by the mindscape boss. */
    public MalevolentShrineDomain(ServerLevel level, LivingEntity caster, int radius, int duration, float slashDamage) {
        this(level, caster, radius, duration, slashDamage, false);
    }

    /**
     * @param open no barrier: only the shrine is built, and its slashes reach every living thing within the radius
     */
    public MalevolentShrineDomain(ServerLevel level, LivingEntity caster, int radius, int duration, float slashDamage, boolean open) {
        super(level, caster, Sorcerer.SUKUNA, radius, duration);
        this.slashDamage = slashDamage;
        this.castFrom = caster.position();
        this.front = caster.getDirection();
        this.open = open;
    }

    @Override
    public boolean hasBarrier() {
        return !this.open;
    }

    @Override
    protected double openFootprint() {
        return OPEN_FOOTPRINT + 1;
    }

    /** Where ambient particles and decorative slashes appear (an open domain is far too big to fill). */
    private double effectRadius() {
        return this.open ? 32.0 : this.radius - 2;
    }

    @Override
    protected BlockState shellState(BlockPos pos) {
        return ModBlocks.SHRINE_BARRIER.get().defaultBlockState();
    }

    @Override
    protected BlockState floorState(BlockPos pos) {
        return ModBlocks.SHRINE_FLOOR.get().defaultBlockState();
    }

    @Override
    protected void decorate() {
        Vec3 top = this.centerVec.add(0, ShrineBuilder.TOP, 0);
        if (caster() instanceof ServerPlayer p) {
            // A closed domain that just lost to this one may have put rock back around the caster: go up from there.
            int up = 0;
            while (up < this.level.getHeight() && !this.level.noCollision(p, p.getBoundingBox().move(0, up, 0))) {
                up++;
            }
            this.castFrom = p.position().add(0, up, 0);
            this.buried = !this.level.noCollision(p, p.getBoundingBox().move(top.subtract(p.position())));
        }
        if (this.open) {
            // No barrier and no floor: clear the shrine's space in the terrain (restored when the domain closes).
            BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            for (int dx = -OPEN_FOOTPRINT; dx <= OPEN_FOOTPRINT; dx++) {
                for (int dz = -OPEN_FOOTPRINT; dz <= OPEN_FOOTPRINT; dz++) {
                    for (int y = 0; y < OPEN_CLEAR_HEIGHT; y++) {
                        BlockPos p = this.center.offset(dx, y, dz);
                        if (!this.level.getBlockState(p).isAir()) {
                            place(p, air);
                        }
                    }
                }
            }
        }
        if (this.open) {
            ShrineBuilder.steps((p, s) -> { // only where the ground falls away, and not into anybody
                if (this.level.getBlockState(p).canBeReplaced() && this.level.isUnobstructed(s, p, CollisionContext.empty())) {
                    place(p, s);
                }
            }, this.center);
        }
        ShrineBuilder.build(this::place, this.center, this.front, false);
        if (caster() instanceof ServerPlayer p) {
            if (this.level.noCollision(p, p.getBoundingBox().move(top.subtract(p.position())))) { // unbreakable or protected blocks stay
                p.stopRiding();
                p.teleportTo(top.x, top.y, top.z);
                p.setDeltaMovement(Vec3.ZERO);
                p.resetFallDistance();
            }
        }
        FX.explode(this.level, FX.dust(SukunaFX.CURSED_RED, 2.0F), this.centerVec.add(0, 3, 0), 80, 0.8);
    }

    @Override
    public Component displayName() {
        return Component.translatable("domain.jjkfruits.malevolent_shrine");
    }

    @Override
    protected void onOpened() {
        Vec3 c = this.centerVec;
        SukunaFX.sound(this.level, c, SoundEvents.WITHER_SPAWN, 1.5F, 0.6F);
        SukunaFX.sound(this.level, c, SoundEvents.BELL_BLOCK, 2.0F, 0.5F);
        FX.flashAround(this.level, c, this.radius + 8, SukunaFX.DARK_RED, 0.6F, 20);
        FX.shakeAround(this.level, c, this.radius + 8, 0.8F, 20);
    }

    /** The roof goes away under the caster's feet: let them glide down, or bring them out before rock closes around them. */
    @Override
    protected void onCollapse() {
        if (!(caster() instanceof ServerPlayer p)) {
            return;
        }
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, false));
        if (inShrine(p) && (this.buried || !this.level.noCollision(p))) {
            bringOut(p);
        }
    }

    private boolean inShrine(ServerPlayer p) {
        Vec3 off = p.position().subtract(this.centerVec);
        return this.open && Math.max(Math.abs(off.x), Math.abs(off.z)) <= OPEN_FOOTPRINT + 1 && off.y > -1 && off.y < OPEN_CLEAR_HEIGHT + 4;
    }

    private void bringOut(ServerPlayer p) {
        p.teleportTo(this.castFrom.x, this.castFrom.y, this.castFrom.z);
        p.resetFallDistance();
    }

    @Override
    protected void onClosed() {
        onCollapse(); // a clash closes it at once
        for (ServerPlayer p : this.level.players()) {
            if (!p.isSpectator() && inShrine(p) && !this.level.noCollision(p)) {
                bringOut(p); // the terrain is back, around whoever stood on the platform
            }
        }
        if (caster() instanceof ServerPlayer p) {
            CursedData.get(p).setCooldown(CursedPowers.BURNOUT, this.level.getGameTime(), 100);
        }
        SukunaFX.sound(this.level, this.centerVec, SoundEvents.BEACON_DEACTIVATE, 1.5F, 0.5F);
    }

    /** On the shrine platform: no slashes there. */
    public boolean isSafe(Vec3 pos) {
        return ShrineBuilder.onPlatform(pos.x - this.centerVec.x, pos.z - this.centerVec.z) && pos.y < this.centerVec.y + 6;
    }

    @Override
    protected void tickEffects() {
        if (this.age < BUILD_TICKS) {
            return;
        }
        int t = this.age - BUILD_TICKS;
        RandomSource r = this.level.getRandom();
        if (t % 2 == 0) {
            ambient(r);
        }
        int phase = t % CYCLE;
        boolean slashing = phase <= BEAT * (BEATS - 1);
        if (slashing && phase % BEAT == 0) {
            forEachVictim(this::hit);
        }
        if (phase == BEAT * (BEATS - 1) + 1) {
            // The lull starts: the shrine rings and the slashes pause.
            SukunaFX.sound(this.level, this.centerVec, SoundEvents.BELL_BLOCK, 1.6F, 0.7F);
            FX.ring(this.level, FX.dust(SukunaFX.SLASH_WHITE, 1.0F), this.centerVec.add(0, 0.2, 0), ShrineBuilder.PLATFORM + 0.5, 40);
        }
        if (slashing && t % 3 == 0) {
            decorativeSlash(r);
        }
    }

    private void ambient(RandomSource r) {
        for (int i = 0; i < 10; i++) {
            Vec3 p = randomInside(r);
            FX.point(this.level, FX.dust(i % 3 == 0 ? SukunaFX.CURSED_RED : SukunaFX.DARK_RED, 1.2F), p);
        }
        FX.point(this.level, ParticleTypes.CRIMSON_SPORE, randomInside(r));
        FX.point(this.level, ParticleTypes.ASH, randomInside(r));
    }

    private Vec3 randomInside(RandomSource r) {
        double a = r.nextDouble() * Math.PI * 2;
        double d = Math.sqrt(r.nextDouble()) * effectRadius();
        return this.centerVec.add(Math.cos(a) * d, 0.3 + r.nextDouble() * 7, Math.sin(a) * d);
    }

    /** Visual slash somewhere outside the safe zone, leaving a white scar on the floor. */
    private void decorativeSlash(RandomSource r) {
        Vec3 p = randomFloorPos(effectRadius() - 1);
        if (isSafe(p)) {
            return;
        }
        Vec3 dir = new Vec3(r.nextGaussian(), r.nextGaussian() * 0.3, r.nextGaussian());
        SukunaFX.slashAt(this.level, p.add(0, 0.6 + r.nextDouble() * 1.8, 0), dir, 1.4 + r.nextDouble());
        double a = r.nextDouble() * Math.PI;
        Vec3 scar = new Vec3(Math.cos(a), 0, Math.sin(a)).scale(1.5);
        FX.line(this.level, FX.dust(SukunaFX.SLASH_SILVER, 0.5F), p.add(0, 0.05, 0).subtract(scar), p.add(0, 0.05, 0).add(scar), 0.25);
        if (r.nextInt(3) == 0) {
            SukunaFX.sound(this.level, p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F, 1.4F + r.nextFloat() * 0.4F);
        }
    }

    private void hit(LivingEntity victim) {
        Vec3 pos = victim.position();
        if (isSafe(pos)) {
            return;
        }
        LivingEntity caster = caster();
        if (caster == null) {
            return;
        }
        Vec3 mid = pos.add(0, victim.getBbHeight() * 0.55, 0);
        SukunaFX.slashGrid(this.level, mid, mid.subtract(this.centerVec), 3, 1.3);
        SukunaFX.sound(this.level, mid, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.8F + this.level.getRandom().nextFloat() * 0.5F);
        SukunaFX.sound(this.level, mid, SoundEvents.PLAYER_ATTACK_CRIT, 0.7F, 1.3F);
        victim.hurtServer(this.level, CursedPowers.damage(this.level, CursedPowers.DOMAIN, caster), this.slashDamage);
        // Knockback away from the shrine, stronger near it.
        Vec3 away = new Vec3(pos.x - this.centerVec.x, 0, pos.z - this.centerVec.z);
        double d = away.length();
        away = d < 1.0E-3 ? new Vec3(1, 0, 0) : away.scale(1.0 / d);
        double safe = ShrineBuilder.PLATFORM + 0.5;
        double range = this.open ? OPEN_PUSH_RANGE : this.radius;
        double frac = Mth.clamp((range - 2.5 - d) / (range - 2.5 - safe), 0.0, 1.0);
        double strength = 0.35 + 1.25 * frac * frac;
        victim.push(away.x * strength, 0.2 + 0.15 * frac, away.z * strength);
        victim.hurtMarked = true;
        if (victim instanceof ServerPlayer sp) {
            FX.shake(sp, 0.25F + (float) frac * 0.4F, 6);
        }
    }
}
