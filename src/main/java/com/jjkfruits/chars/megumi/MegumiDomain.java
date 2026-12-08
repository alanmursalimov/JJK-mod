package com.jjkfruits.chars.megumi;

import java.util.ArrayList;
import java.util.List;

import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Domain Expansion: Chimera Shadow Garden. A closed barrier domain whose floor is shadow liquid. Everyone trapped
 * sinks (Slowness III and a constant downward pull). Every three seconds a shadow hand grabs a random victim, hits
 * them and drags them down. Megumi moves faster (Speed II), and his shikigami cost nothing while it is open.
 */
public final class MegumiDomain extends Domain {
    public static final int RADIUS = 14;
    public static final int DURATION = 20 * 25;
    private static final int GRAB_PERIOD = 60;
    private static final float GRAB_DAMAGE = 8.0F;

    private MegumiDomain(ServerLevel level, ServerPlayer caster) {
        super(level, caster, Sorcerer.MEGUMI, RADIUS, DURATION);
    }

    static boolean cast(ServerPlayer player) {
        MegumiDomain domain = new MegumiDomain((ServerLevel) player.level(), player);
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

    @Override
    public Component displayName() {
        return Component.translatable("domain.jjkfruits.chimera_shadow_garden");
    }

    @Override
    protected BlockState shellState(BlockPos pos) {
        return MegumiContent.SHADOW_BARRIER.get().defaultBlockState();
    }

    @Override
    protected BlockState floorState(BlockPos pos) {
        return MegumiContent.SHADOW_FLOOR.get().defaultBlockState();
    }

    @Override
    protected void onOpened() {
        Vec3 c = this.centerVec;
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.AMBIENT, 3.0F, 0.5F);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.WARDEN_EMERGE, SoundSource.AMBIENT, 1.5F, 0.8F);
        FX.flashAround(this.level, c, this.radius + 20, 0x0A0A0A, 0.8F, 20);
        FX.shakeAround(this.level, c, this.radius + 20, 0.5F, 15);
    }

    @Override
    protected void tickEffects() {
        // Shadow liquid rising from the floor.
        if (this.age() % 4 == 0) {
            Vec3 p = randomFloorPos(this.radius - 2.0);
            FX.point(this.level, FX.dust(0x2A1E4A, 1.4F), p.add(0, 0.1, 0));
        }

        List<LivingEntity> victims = new ArrayList<>();
        forEachVictim(victims::add);
        for (LivingEntity e : victims) {
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2, false, false, false));
            Vec3 v = e.getDeltaMovement();
            e.setDeltaMovement(v.x * 0.85, Math.min(v.y, 0.0) - 0.06, v.z * 0.85);
            e.hurtMarked = true;
            if (e.tickCount % 8 == 0) {
                FX.implode(this.level, FX.dust(FX.BLACK, 0.8F), e.position().add(0, 0.2, 0), 1.6, 4);
            }
        }

        LivingEntity caster = caster();
        if (caster instanceof ServerPlayer megumi) {
            megumi.addEffect(new MobEffectInstance(MobEffects.SPEED, 40, 1, false, false, false));
        }

        if (this.age() > 0 && this.age() % GRAB_PERIOD == 0 && !victims.isEmpty()) {
            LivingEntity victim = victims.get(this.level.getRandom().nextInt(victims.size()));
            shadowHand(victim, caster);
        }
    }

    /** A hand of shadow rises from the floor under the victim, hits them and pulls them down. */
    private void shadowHand(LivingEntity victim, LivingEntity caster) {
        Vec3 at = victim.position();
        FX.burst(this.level, ParticleTypes.SQUID_INK, at.add(0, 0.2, 0), 30, 0.6, 0.2);
        FX.explode(this.level, FX.dust(FX.BLACK, 1.8F), at.add(0, 0.5, 0), 50, 0.6);
        for (double y = 0; y < 1.8; y += 0.3) {
            FX.point(this.level, FX.dust(0x0A0A0A, 2.0F), at.add(0, y, 0));
        }
        victim.hurtServer(this.level, caster != null ? CursedPowers.damage(this.level, CursedPowers.DOMAIN, caster) : CursedPowers.damage(this.level, CursedPowers.DOMAIN, victim), GRAB_DAMAGE);
        victim.setDeltaMovement(0, -1.2, 0);
        victim.hurtMarked = true;
        if (victim instanceof ServerPlayer p) {
            FX.flash(p, 0x0A0A0A, 0.6F, 14);
            FX.shake(p, 0.5F, 12);
            p.sendOverlayMessage(Component.translatable("message.jjkfruits.megumi.shadow_hand").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    protected void onClosed() {
        FX.explode(this.level, FX.dust(FX.BLACK, 2.0F), this.centerVec.add(0, 2, 0), 100, 1.0);
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.AMBIENT, 2.0F, 0.6F);
    }
}
