package com.jjkfruits.chars.yuta;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Domain Expansion: Authentic Mutual Love. A closed barrier domain whose floor is a field of real swords stuck
 * point-down in the ground at all angles ({@link DomainSword} entities). Swords keep pushing up out of the ground,
 * and the domain keeps tearing them out and hurling them at the trapped victims: one every {@link #LAUNCH_PERIOD}
 * ticks plus a volley every {@link #VOLLEY_PERIOD} ticks. Each one that connects deals {@link #SWORD_DAMAGE} domain
 * damage; the blades glow and trail in the colour of the technique Yuta copied (Yuta's own colour when nothing is
 * copied). Swords that miss stick where they land and can fly again. Every sword vanishes when the domain closes.
 */
public final class YutaDomain extends Domain {
    public static final int RADIUS = 13;
    public static final int DURATION = 20 * 30;
    public static final float SWORD_DAMAGE = 3.0F;
    /** Swords in the ground when the domain opens, and how many it keeps growing back to. */
    private static final int FIELD_SWORDS = 56;
    /** Hard cap of sword entities (stuck + flying). */
    private static final int MAX_SWORDS = 90;
    private static final int LAUNCH_PERIOD = 12;
    private static final int VOLLEY_PERIOD = 100;
    private static final int VOLLEY_SIZE = 6;
    /** One new sword grows out of the floor this often while the field is below {@link #FIELD_SWORDS}. */
    private static final int REGROW_PERIOD = 4;

    private final int swordColor;
    private final List<DomainSword> swords = new ArrayList<>();
    private boolean decorated;

    private YutaDomain(ServerLevel level, ServerPlayer caster, int swordColor) {
        super(level, caster, Sorcerer.YUTA, RADIUS, DURATION);
        this.swordColor = swordColor;
    }

    static boolean cast(ServerPlayer player, @Nullable Technique copied) {
        int color = copied != null ? copied.owner.color : Sorcerer.YUTA.color;
        YutaDomain domain = new YutaDomain((ServerLevel) player.level(), player, color);
        DomainManager.Result r = DomainManager.open(domain);
        switch (r) {
            case OPENED, CLASH -> {
                return true;
            }
            case TOO_CLOSE -> player.sendOverlayMessage(Component.translatable("message.jjkfruits.domain_too_close").withStyle(ChatFormatting.GRAY));
            case ALREADY_OPEN -> player.sendOverlayMessage(Component.translatable("message.jjkfruits.domain_already").withStyle(ChatFormatting.GRAY));
        }
        return false;
    }

    /** Colour of the blades' glow: the copied technique's owner (or Yuta's own). */
    int swordColor() {
        return this.swordColor;
    }

    @Override
    public Component displayName() {
        return Component.translatable("domain.jjkfruits.authentic_mutual_love");
    }

    @Override
    protected BlockState shellState(BlockPos pos) {
        return YutaContent.DOMAIN_BARRIER.get().defaultBlockState();
    }

    @Override
    protected BlockState floorState(BlockPos pos) {
        return YutaContent.DOMAIN_FLOOR.get().defaultBlockState();
    }

    @Override
    protected void decorate() {
        if (this.decorated) {
            return;
        }
        this.decorated = true;
        // the whole field rises out of the ground in a wave from the centre outwards
        for (int i = 0; i < FIELD_SWORDS; i++) {
            spawnSword(true);
        }
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 2.0F, 0.5F);
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.5F, 0.7F);
    }

    /** A new sword growing out of a random spot of the floor (when {@code wave}, its delay depends on the distance). */
    private @Nullable DomainSword spawnSword(boolean wave) {
        DomainSword sword = YutaContent.DOMAIN_SWORD.get().create(this.level, EntitySpawnReason.TRIGGERED);
        if (sword == null) {
            return null;
        }
        RandomSource r = this.level.getRandom();
        Vec3 feet = randomFloorPos(this.radius - 2.5);
        // spread inside the block, a random lean (up to ~32 degrees from straight down) in a random direction
        Vec3 ground = new Vec3(feet.x + (r.nextDouble() - 0.5) * 0.7, feet.y, feet.z + (r.nextDouble() - 0.5) * 0.7);
        double lean = Math.toRadians(4.0 + r.nextDouble() * 28.0);
        double around = r.nextDouble() * Math.PI * 2.0;
        Vec3 dir = new Vec3(Math.sin(lean) * Math.cos(around), -Math.cos(lean), Math.sin(lean) * Math.sin(around));
        Vec3 tip = ground.add(dir.scale(DomainSword.BURY));
        int delay = wave ? (int) (ground.distanceTo(this.centerVec) * 1.6) + r.nextInt(6) : 0;
        sword.domain = this;
        sword.setVariant(r.nextInt(DomainSword.VARIANTS));
        sword.setEmerging(tip, dir, delay);
        this.level.addFreshEntity(sword);
        this.swords.add(sword);
        return sword;
    }

    @Override
    protected void tickEffects() {
        RandomSource r = this.level.getRandom();
        if (this.age() % 3 == 0) {
            Vec3 p = randomFloorPos(this.radius - 1.0).add(0, 1.2 + r.nextDouble() * 2.5, 0);
            FX.point(this.level, FX.dust(0xFFC0E0, 1.0F), p);
        }
        if (!this.decorated) {
            return;
        }
        this.swords.removeIf(s -> s.isRemoved());
        List<DomainSword> stuck = new ArrayList<>();
        int grounded = 0;
        for (DomainSword s : this.swords) {
            if (s.isStuck()) {
                stuck.add(s);
            }
            if (!s.isBusy()) {
                grounded++;
            }
        }
        // a stuck sword glints in the copied technique's colour now and then
        if (this.age() % 4 == 0 && !stuck.isEmpty()) {
            DomainSword s = stuck.get(r.nextInt(stuck.size()));
            FX.point(this.level, FX.dust(this.swordColor, 1.1F), s.position().add(0, 1.4, 0));
        }
        // new swords keep growing out of the ground
        if (this.age() % REGROW_PERIOD == 0 && grounded < FIELD_SWORDS && this.swords.size() < MAX_SWORDS) {
            spawnSword(false);
        }
        if (stuck.isEmpty()) {
            return;
        }
        List<LivingEntity> victims = new ArrayList<>();
        forEachVictim(e -> {
            if (DomainSword.canHit(this, e)) {
                victims.add(e);
            }
        });
        if (victims.isEmpty()) {
            return;
        }
        int sinceBuilt = this.age() - BUILD_TICKS;
        if (sinceBuilt < 30) {
            return; // let the field finish rising first
        }
        if ((sinceBuilt - 30) % VOLLEY_PERIOD == 0) {
            // a volley: several swords tear out of the ground together and fly at everyone
            for (int i = 0; i < VOLLEY_SIZE && !stuck.isEmpty(); i++) {
                LivingEntity v = victims.get(i % victims.size());
                DomainSword s = pickSword(stuck, v);
                if (s != null && s.launch(v)) {
                    stuck.remove(s);
                }
            }
            this.level.playSound(null, this.centerVec.x, this.centerVec.y + 2, this.centerVec.z, SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 1.0F, 1.6F);
        } else if (sinceBuilt % LAUNCH_PERIOD == 0) {
            LivingEntity v = victims.get(r.nextInt(victims.size()));
            DomainSword s = pickSword(stuck, v);
            if (s != null) {
                s.launch(v);
            }
        }
    }

    /** A stuck sword at a good distance from the victim (not right under its feet, not across the whole dome). */
    private @Nullable DomainSword pickSword(List<DomainSword> stuck, LivingEntity victim) {
        RandomSource r = this.level.getRandom();
        DomainSword best = null;
        double bestScore = Double.MAX_VALUE;
        for (int i = 0; i < 8; i++) {
            DomainSword s = stuck.get(r.nextInt(stuck.size()));
            double d = s.position().distanceTo(victim.position());
            double score = Math.abs(d - 8.0) + r.nextDouble() * 2.0;
            if (d < 2.5) {
                score += 20.0;
            }
            if (score < bestScore) {
                bestScore = score;
                best = s;
            }
        }
        return best;
    }

    /** The nearest victim a sword can still go for (its own target died or left). */
    @Nullable
    LivingEntity nearestVictim(Vec3 from) {
        LivingEntity[] best = {null};
        double[] bestD = {Double.MAX_VALUE};
        forEachVictim(e -> {
            if (DomainSword.canHit(this, e)) {
                double d = e.position().distanceToSqr(from);
                if (d < bestD[0]) {
                    bestD[0] = d;
                    best[0] = e;
                }
            }
        });
        return best[0];
    }

    @Override
    protected void onClosed() {
        for (DomainSword s : this.swords) {
            if (!s.isRemoved()) {
                FX.burst(this.level, FX.dust(0xFFFFFF, 1.0F), s.position().add(0, 0.8, 0), 3, 0.3, 0.02);
                s.discard();
            }
        }
        this.swords.clear();
        // anything left over (a sword that lost track of its domain) goes too
        for (DomainSword s : this.level.getEntitiesOfClass(DomainSword.class, new AABB(this.center).inflate(this.radius + 4.0), s -> s.domain == this)) {
            s.discard();
        }
        FX.burst(this.level, ParticleTypes.END_ROD, this.centerVec.add(0, 1.5, 0), 40, this.radius * 0.35, 0.05);
        FX.flashAround(this.level, this.centerVec, this.radius + 10, 0xFFFFFF, 0.6F, 10);
    }
}
