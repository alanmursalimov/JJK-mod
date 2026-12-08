package com.jjkfruits.chars.higuruma;

import java.util.UUID;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Domain Expansion: Deadly Sentencing. A courtroom. The Judgeman picks the nearest victim, reads the charge and
 * gives a verdict. Guilty: a player's cursed techniques are sealed for 2 minutes and they drop what they hold,
 * a mob is weakened for 60 s; Higuruma receives the Executioner's Sword (60 s, one hit on the guilty). Not
 * guilty: the court closes at once. Nothing here hurts anyone: it is a trial, not a fight.
 */
public final class DeadlySentencing extends Domain {
    public static final int RADIUS = 12;
    public static final int DURATION = 20 * 90;
    /** Court opens after this many ticks (the sphere has to be built first). */
    private static final int TRIAL_AT = 20 * 3;
    /** Charge read, then the verdict, then the sentence (ticks after the charge). */
    private static final int VERDICT_DELAY = 20 * 3;
    private static final int SENTENCE_DELAY = 20 * 2;
    /** Confiscation and guilt length. */
    public static final int SENTENCE_TICKS = 20 * 60;
    public static final int SEAL_TICKS = 20 * 120;
    /** Saved in CursedData vars: game time when the player's techniques are sealed again. */
    public static final String SEALED_VAR = "higuruma.sealed_until";

    private UUID defendant;
    private String defendantName = "";
    private boolean trialDone;
    private int verdictAt = -1;
    private int sentenceAt = -1;
    private boolean guilty;

    private DeadlySentencing(ServerLevel level, ServerPlayer caster) {
        super(level, caster, Sorcerer.HIGURUMA, RADIUS, DURATION);
    }

    static boolean cast(ServerPlayer player) {
        DeadlySentencing domain = new DeadlySentencing((ServerLevel) player.level(), player);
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
        return Component.translatable("domain.jjkfruits.deadly_sentencing");
    }

    @Override
    protected BlockState shellState(BlockPos pos) {
        return HigurumaContent.BARRIER.get().defaultBlockState();
    }

    @Override
    protected BlockState floorState(BlockPos pos) {
        return HigurumaContent.FLOOR.get().defaultBlockState();
    }

    @Override
    protected void onOpened() {
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 3.0F, 0.6F);
        FX.flashAround(this.level, this.centerVec, this.radius + 20, 0x6B4A2A, 0.5F, 12);
    }

    @Override
    protected void tickEffects() {
        // the courtroom air: dark dust drifting around the gallery
        RandomSource r = this.level.getRandom();
        for (int i = 0; i < 3; i++) {
            Vec3 p = this.centerVec.add((r.nextDouble() - 0.5) * this.radius * 1.6, 1 + r.nextDouble() * 4, (r.nextDouble() - 0.5) * this.radius * 1.6);
            FX.point(this.level, FX.dust(0x2A1A0A, 1.4F), p);
        }
        if (this.age % 40 == 0) {
            FX.burst(this.level, ParticleTypes.SMOKE, this.centerVec.add(0, 5, 0), 8, 1.0, 0.01);
        }

        if (!this.trialDone && this.age >= TRIAL_AT) {
            startTrial();
        }
        if (this.verdictAt >= 0 && this.age == this.verdictAt) {
            giveVerdict();
        }
        if (this.sentenceAt >= 0 && this.age == this.sentenceAt) {
            sentence();
        }
    }

    private void startTrial() {
        LivingEntity nearest = null;
        double best = Double.MAX_VALUE;
        // forEachVictim covers everyone trapped in the court (never the caster)
        for (LivingEntity e : victims()) {
            double d = distanceTo(e.position());
            if (d < best) {
                best = d;
                nearest = e;
            }
        }
        if (nearest == null) {
            return; // nobody to try yet; the court waits
        }
        this.trialDone = true;
        this.defendant = nearest.getUUID();
        this.defendantName = nearest.getName().getString();
        this.verdictAt = this.age + VERDICT_DELAY;
        this.sentenceAt = this.verdictAt + SENTENCE_DELAY;
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 3.0F, 0.5F);
        announce(Component.translatable("message.jjkfruits.higuruma_judgeman").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
            Component.translatable("message.jjkfruits.higuruma_charge", this.defendantName).withStyle(ChatFormatting.GRAY));
    }

    private void giveVerdict() {
        LivingEntity e = defendantEntity();
        this.guilty = e != null && isGuilty(e);
        if (this.guilty) {
            announce(Component.translatable("message.jjkfruits.higuruma_guilty").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                Component.translatable("message.jjkfruits.higuruma_sentence_coming").withStyle(ChatFormatting.DARK_RED));
        } else {
            announce(Component.translatable("message.jjkfruits.higuruma_not_guilty").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                Component.empty());
        }
    }

    private void sentence() {
        LivingEntity e = defendantEntity();
        if (!this.guilty || e == null) {
            close(); // not guilty: the court closes early
            return;
        }
        long now = this.level.getGameTime();
        ServerLevel lvl = this.level;
        if (e instanceof ServerPlayer victim) {
            CursedData vd = CursedData.get(victim);
            vd.setVar(SEALED_VAR, (double) (now + SEAL_TICKS));
            ItemStack held = victim.getMainHandItem().copy();
            if (!held.isEmpty()) {
                victim.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                victim.drop(held, true);
            }
            victim.sendSystemMessage(Component.translatable("message.jjkfruits.higuruma_sealed_you").withStyle(ChatFormatting.DARK_RED));
        } else {
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, SENTENCE_TICKS, 1, false, false, true));
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SENTENCE_TICKS, 0, false, false, true));
        }
        HigurumaEvents.markGuilty(e.getUUID(), now + SENTENCE_TICKS);
        Vec3 c = e.position().add(0, 1, 0);
        FX.explode(lvl, FX.dust(0x8B0000, 2.0F), c, 90, 0.9);
        lvl.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 2.0F, 0.6F);
        if (caster() instanceof ServerPlayer judge) {
            HigurumaEvents.giveSword(judge, now);
        }
    }

    private LivingEntity defendantEntity() {
        if (this.defendant == null) {
            return null;
        }
        Entity e = this.level.getEntity(this.defendant);
        return e instanceof LivingEntity l && l.isAlive() ? l : null;
    }

    private java.util.List<LivingEntity> victims() {
        java.util.List<LivingEntity> out = new java.util.ArrayList<>();
        forEachVictim(out::add);
        return out;
    }

    /** Guilty: a player who has killed anything (player kills or mob kills); a mob only if it is hostile. */
    static boolean isGuilty(LivingEntity e) {
        if (e instanceof ServerPlayer p) {
            return p.getStats().getValue(Stats.CUSTOM, Stats.PLAYER_KILLS) > 0 || p.getStats().getValue(Stats.CUSTOM, Stats.MOB_KILLS) > 0;
        }
        return e instanceof Enemy;
    }

    private void announce(Component title, Component sub) {
        AABB near = new AABB(this.center).inflate(RADIUS + 24);
        for (ServerPlayer p : this.level.getEntitiesOfClass(ServerPlayer.class, near)) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 50, 15));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
        }
    }
}
