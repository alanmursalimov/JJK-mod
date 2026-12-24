package com.jjkfruits.chars.jogo;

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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Domain Expansion: Coffin of the Iron Mountain. Closed barrier domain styled as the inside of a volcano: black
 * stone walls, a cracked floor over lava, lava falling from above. Everyone trapped burns: 3 domain damage per second
 * that fire resistance does not stop.
 */
public final class IronCoffinDomain extends Domain {
    public static final int RADIUS = 14;
    public static final int DURATION = 20 * 20;
    private static final float BURN_DAMAGE = 3.0F;

    private IronCoffinDomain(ServerLevel level, ServerPlayer caster) {
        super(level, caster, Sorcerer.JOGO, RADIUS, DURATION);
    }

    static boolean cast(ServerPlayer player) {
        IronCoffinDomain domain = new IronCoffinDomain((ServerLevel) player.level(), player);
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
        return Component.translatable("domain.jjkfruits.iron_coffin");
    }

    @Override
    protected BlockState shellState(BlockPos pos) {
        return JogoContent.BARRIER.get().defaultBlockState();
    }

    @Override
    protected BlockState floorState(BlockPos pos) {
        // no magma: its burns would come out of a floor that the drawn room covers
        int h = (pos.getX() * 31 + pos.getZ() * 17) & 7;
        return h < 3 ? Blocks.BASALT.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState();
    }

    @Override
    protected void onOpened() {
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.BLAZE_DEATH, SoundSource.PLAYERS, 3.0F, 0.5F);
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.LAVA_AMBIENT, SoundSource.PLAYERS, 3.0F, 0.6F);
        FX.flashAround(this.level, this.centerVec, this.radius + 20, 0xFF6A00, 0.8F, 20);
        FX.shakeAround(this.level, this.centerVec, this.radius + 20, 0.8F, 20);
        forEachVictim(e -> {
            if (e instanceof ServerPlayer p) {
                p.sendSystemMessage(Component.translatable("message.jjkfruits.jogo.coffin_trapped").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
            }
        });
    }

    @Override
    protected void tickEffects() {
        LivingEntity caster = caster();
        forEachVictim(e -> {
            if (isCaster(e)) {
                return;
            }
            if (this.age % 20 == 0 && caster != null) {
                e.hurtServer(this.level, CursedPowers.damage(this.level, CursedPowers.DOMAIN, caster), BURN_DAMAGE);
            }
            if (this.age % 4 == 0) {
                FX.burst(this.level, ParticleTypes.FLAME, e.position().add(0, e.getBbHeight() / 2, 0), 3, e.getBbWidth() * 0.4, 0.02);
            }
        });
        if (this.age % 3 == 0) {
            // Lava falling from the rim, and smoke and embers rising from the floor.
            double a = this.level.getRandom().nextDouble() * Math.PI * 2;
            double r = this.level.getRandom().nextDouble() * (this.radius - 2);
            Vec3 top = this.centerVec.add(Math.cos(a) * r, this.radius - 2, Math.sin(a) * r);
            FX.burst(this.level, ParticleTypes.FALLING_LAVA, top, 1, 0.2, 0.0);
            Vec3 floor = this.centerVec.add(Math.cos(a) * r, -this.radius + 2, Math.sin(a) * r);
            FX.burst(this.level, ParticleTypes.SMOKE, floor, 1, 0.3, 0.01);
            FX.burst(this.level, ParticleTypes.LAVA, floor, 1, 0.3, 0.0);
        }
        if (this.age % 120 == 0) {
            this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.LAVA_POP, SoundSource.PLAYERS, 1.5F, 0.5F);
        }
    }

    @Override
    public boolean isParalyzed(LivingEntity entity) {
        return false;
    }
}
