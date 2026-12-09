package com.jjkfruits.chars.mahito;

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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Domain Expansion: Self-Embodiment of Perfection. A closed hall of grey flesh and hands. Everyone trapped inside is
 * touched by Idle Transfiguration every second: soul damage that ignores armor. Sukuna fruit owners are immune.
 */
public final class FleshDomain extends Domain {
    public static final int RADIUS = 14;
    public static final int DURATION = 20 * 20;
    /** Soul damage per second to everyone inside. */
    public static final float TOUCH = 6.0F;

    private FleshDomain(ServerLevel level, ServerPlayer caster) {
        super(level, caster, Sorcerer.MAHITO, RADIUS, DURATION);
    }

    static boolean cast(ServerPlayer player) {
        DomainManager.Result r = DomainManager.open(new FleshDomain((ServerLevel) player.level(), player));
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
        return Component.translatable("domain.jjkfruits.self_embodiment");
    }

    @Override
    protected BlockState shellState(BlockPos pos) {
        return MahitoContent.FLESH_BARRIER.get().defaultBlockState();
    }

    @Override
    protected BlockState floorState(BlockPos pos) {
        return MahitoContent.FLESH_FLOOR.get().defaultBlockState();
    }

    @Override
    protected void onOpened() {
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 2.5F, 0.5F);
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.AMBIENT, 2.0F, 0.6F);
        FX.flashAround(this.level, this.centerVec, this.radius + 20, 0x6E4A4A, 0.7F, 16);
        FX.shakeAround(this.level, this.centerVec, this.radius + 20, 0.5F, 14);
        forEachVictim(e -> {
            if (e instanceof ServerPlayer p) {
                p.sendSystemMessage(Component.translatable("message.jjkfruits.flesh_trapped").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
            }
        });
    }

    @Override
    protected void tickEffects() {
        // A hall of hands: pale and dark flesh rising from the floor, reaching for the sky.
        for (int i = 0; i < 4; i++) {
            Vec3 p = this.centerVec.add(rand() * this.radius * 0.8, Math.abs(rand()) * 0.5, rand() * this.radius * 0.8);
            FX.point(this.level, FX.dust(i % 2 == 0 ? 0xC8A088 : 0x4A3434, 1.0F), p);
        }
        if (this.age % 10 == 0) {
            Vec3 p = this.centerVec.add(rand() * this.radius * 0.7, 0.2, rand() * this.radius * 0.7);
            FX.point(this.level, ParticleTypes.SCULK_SOUL, p);
        }
        if (this.age % 40 == 0) {
            this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.SOUL_SAND_STEP, SoundSource.AMBIENT, 1.5F, 0.6F);
        }

        if (this.age % 20 == 10) {
            LivingEntity c = caster();
            forEachVictim(e -> {
                FX.implode(this.level, FX.dust(0xC8A088, 0.6F), e.getEyePosition(), 2.0, 6);
                if (c instanceof ServerPlayer mahito) {
                    MahitoEvents.soulHit(mahito, e, TOUCH);
                } else {
                    e.hurtServer(this.level, CursedPowers.damage(this.level, MahitoKeys.SOUL, e), TOUCH);
                }
            });
        }
    }

    private double rand() {
        return this.level.getRandom().nextDouble() * 2 - 1;
    }

    @Override
    protected void onClosed() {
        FX.explode(this.level, FX.dust(0x6E4A4A, 2.0F), this.centerVec.add(0, 2, 0), 80, 0.9);
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.PLAYERS, 2.0F, 0.6F);
    }
}
