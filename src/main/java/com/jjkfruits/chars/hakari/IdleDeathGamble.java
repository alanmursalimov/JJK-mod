package com.jjkfruits.chars.hakari;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Domain Expansion: Idle Death Gamble. A closed pachinko hall. Every 12 s a slot roll plays: three reels tick
 * through 1-7 and stop on a result. Three equal numbers (1 in 4) is the jackpot: 4 min 11 s of free techniques,
 * full cursed energy and automatic healing (see {@link HakariEvents}). Victims take no damage, they are only
 * lit up and made nauseous: the domain's sure-hit is information.
 */
public final class IdleDeathGamble extends Domain {
    public static final int RADIUS = 14;
    /** The hall stays open for 3 minutes unless a jackpot closes it early. */
    public static final int DURATION = 20 * 60 * 3;
    /** Between two rolls. */
    static final int ROLL_INTERVAL = 20 * 12;
    /** Length of one roll (about 2 s of ticking). */
    static final int ROLL_TICKS = 40;
    /** 4 min 11 s. */
    public static final int JACKPOT_TICKS = 5020;
    /** Saved in CursedData vars: game time when the jackpot ends. */
    public static final String JACKPOT_VAR = "hakari.jackpot_end";
    /** Saved and synced in CursedData vars: 1 while the jackpot runs (the client reads it for borrowed powers). */
    public static final String JACKPOT_FLAG = "hakari.jackpot";

    private int nextRoll = 40;
    private boolean rolling;
    private int rollStart;
    private final int[] shown = new int[3];
    private final int[] result = new int[3];
    private boolean riichi;

    private IdleDeathGamble(ServerLevel level, ServerPlayer caster) {
        super(level, caster, Sorcerer.HAKARI, RADIUS, DURATION);
    }

    static boolean cast(ServerPlayer player) {
        IdleDeathGamble domain = new IdleDeathGamble((ServerLevel) player.level(), player);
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
        return Component.translatable("domain.jjkfruits.idle_death_gamble");
    }

    @Override
    protected BlockState shellState(BlockPos pos) {
        return HakariContent.BARRIER.get().defaultBlockState();
    }

    @Override
    protected BlockState floorState(BlockPos pos) {
        return HakariContent.FLOOR.get().defaultBlockState();
    }

    @Override
    protected void onOpened() {
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 3.0F, 1.2F);
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 3.0F, 0.9F);
        FX.flashAround(this.level, this.centerVec, this.radius + 20, HakariTechniques.gold(), 0.5F, 12);
    }

    @Override
    protected void tickEffects() {
        // pachinko lights around the walls
        RandomSource r = this.level.getRandom();
        for (int i = 0; i < 4; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double y = r.nextDouble() * this.radius * 0.8;
            Vec3 p = this.centerVec.add(Math.cos(a) * (this.radius - 2), y, Math.sin(a) * (this.radius - 2));
            FX.point(this.level, FX.dust(i % 2 == 0 ? 0xFFD94A : 0x7CF0A0, 1.2F), p);
        }

        if (!this.rolling && this.age >= this.nextRoll) {
            startRoll();
        }
        if (this.rolling) {
            stepRoll();
        }

        forEachVictim(e -> {
            if (this.age % 20 == 0) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false, false));
            }
            if (this.age % 40 == 0) {
                e.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, false, false, false));
            }
            FX.implode(this.level, FX.dust(HakariTechniques.gold(), 0.5F), e.getEyePosition(), 2.2, 2);
        });
    }

    private void startRoll() {
        this.rolling = true;
        this.rollStart = this.age;
        RandomSource r = this.level.getRandom();
        boolean jackpot = r.nextInt(4) == 0;
        if (jackpot) {
            int n = 1 + r.nextInt(7);
            this.result[0] = n;
            this.result[1] = n;
            this.result[2] = n;
        } else {
            do {
                for (int i = 0; i < 3; i++) {
                    this.result[i] = 1 + r.nextInt(7);
                }
            } while (this.result[0] == this.result[1] && this.result[1] == this.result[2]);
        }
        // two equal numbers first sometimes: the riichi tease
        this.riichi = !jackpot && this.result[0] == this.result[1] && r.nextBoolean();
        this.level.playSound(null, this.centerVec.x, this.centerVec.y + 1, this.centerVec.z, SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.AMBIENT, 2.0F, 1.0F);
    }

    private void stepRoll() {
        int t = this.age - this.rollStart;
        RandomSource r = this.level.getRandom();
        for (int i = 0; i < 3; i++) {
            int stopAt = (i + 1) * ROLL_TICKS / 3;
            if (t >= stopAt) {
                this.shown[i] = this.result[i];
            } else if (t % 2 == 0) {
                this.shown[i] = 1 + r.nextInt(7);
            }
        }
        if (t % 4 == 0 && t < ROLL_TICKS) {
            this.level.playSound(null, this.centerVec.x, this.centerVec.y + 1, this.centerVec.z, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.AMBIENT, 1.4F, 0.6F + this.shown[0] * 0.1F);
        }
        if (t == (2 * ROLL_TICKS) / 3 && this.riichi) {
            announce(Component.literal(reels()).withColor(0xFFD94A), Component.translatable("message.jjkfruits.hakari_riichi").withColor(0xFF6A4A));
        } else if (t % 2 == 0 && t < ROLL_TICKS) {
            announce(Component.literal(reels()).withColor(0xFFD94A), Component.empty());
        }
        if (t >= ROLL_TICKS) {
            finishRoll();
        }
    }

    private void finishRoll() {
        this.rolling = false;
        this.nextRoll = this.age + ROLL_INTERVAL;
        boolean jackpot = this.result[0] == this.result[1] && this.result[1] == this.result[2];
        if (jackpot) {
            startJackpot();
        } else {
            announce(Component.literal(reels()).withColor(0x9A9A9A), Component.translatable("message.jjkfruits.hakari_miss").withStyle(ChatFormatting.GRAY));
            this.level.playSound(null, this.centerVec.x, this.centerVec.y + 1, this.centerVec.z, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.AMBIENT, 1.2F, 0.7F);
        }
    }

    private void startJackpot() {
        if (!(caster() instanceof ServerPlayer player)) {
            return;
        }
        CursedData data = CursedData.get(player);
        data.setVar(JACKPOT_VAR, (double) (this.level.getGameTime() + JACKPOT_TICKS));
        data.setVar(JACKPOT_FLAG, 1.0);
        data.energy = data.maxEnergy();
        data.markDirty();
        CursedPowers.sync(player);

        announce(Component.translatable("message.jjkfruits.hakari_jackpot").withColor(HakariTechniques.gold()),
            Component.translatable("message.jjkfruits.hakari_jackpot_sub").withColor(0xFFF2B0));
        Vec3 c = this.centerVec.add(0, 3, 0);
        FX.explode(this.level, FX.dust(HakariTechniques.gold(), 2.5F), c, 200, 1.2);
        FX.burst(this.level, ParticleTypes.HAPPY_VILLAGER, c, 60, 3.0, 0.2);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 3.0F, 1.0F);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 2.0F, 0.8F);
        FX.flash(player, HakariTechniques.gold(), 0.8F, 30);
        FX.shake(player, 0.5F, 20);
        HakariEvents.announceBorrowed(player, data);
        close();
    }

    private String reels() {
        return "[ " + this.shown[0] + " ]  [ " + this.shown[1] + " ]  [ " + this.shown[2] + " ]";
    }

    private void announce(Component title, Component sub) {
        AABB near = new AABB(this.center).inflate(RADIUS + 24);
        for (ServerPlayer p : this.level.getEntitiesOfClass(ServerPlayer.class, near)) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(0, 8, 4));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
        }
    }
}
