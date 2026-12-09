package com.jjkfruits.chars.higuruma;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Domain Expansion: Deadly Sentencing. A courtroom. The Judgeman picks the nearest victim, reads the charge and
 * gives a verdict. Guilty: a player's cursed techniques are sealed for 2 minutes and they drop what they hold,
 * a mob is weakened for 60 s; Higuruma receives the Executioner's Sword (60 s, one hit on the guilty). Not
 * guilty: the court closes at once. Nothing here hurts anyone: it is a trial, not a fight.
 *
 * The court: wooden panelling, a raised judge's bench with the Judgeman floating behind it, the defendant's dock
 * (the accused is placed there when the trial starts), a witness stand, Higuruma's table, a red aisle and a gallery.
 * Everything is laid out along the direction the caster faced when the domain opened.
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
    /** Courtroom axis: the bench lies this way from the caster. */
    private final Direction forward;
    private final Direction right;
    private Judgeman judgeman;

    private DeadlySentencing(ServerLevel level, ServerPlayer caster) {
        super(level, caster, Sorcerer.HIGURUMA, RADIUS, DURATION);
        this.forward = caster.getDirection();
        this.right = this.forward.getClockWise();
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

    // ---- the courtroom -----------------------------------------------------------------------------------------

    /** Block position {@code f} blocks forward, {@code s} to the right and {@code y} up from the caster's feet. */
    private BlockPos rel(int f, int s, int y) {
        return this.center.offset(this.forward.getStepX() * f + this.right.getStepX() * s, y, this.forward.getStepZ() * f + this.right.getStepZ() * s);
    }

    private Vec3 relVec(double f, double s, double y) {
        return this.centerVec.add(this.forward.getStepX() * f + this.right.getStepX() * s, y, this.forward.getStepZ() * f + this.right.getStepZ() * s);
    }

    /** Place a decoration block, never into the barrier shell. */
    private void deco(BlockPos p, BlockState state) {
        if (distanceTo(Vec3.atCenterOf(p)) < this.radius - 1.6) {
            place(p, state);
        }
    }

    private void deco(int f, int s, int y, BlockState state) {
        deco(rel(f, s, y), state);
    }

    private static BlockState stairs(Direction facing) {
        return Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing);
    }

    private static BlockState slab(SlabType type) {
        return Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, type);
    }

    /** Fences that connect to each other (placement skips neighbour updates, so connections are set here). */
    private void fences(Set<BlockPos> posts) {
        for (BlockPos p : posts) {
            BlockState st = Blocks.DARK_OAK_FENCE.defaultBlockState();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (posts.contains(p.relative(d))) {
                    st = st.setValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(d), true);
                }
            }
            deco(p, st);
        }
    }

    @Override
    protected void decorate() {
        BlockState plank = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        // wainscot panelling all around the room
        int r = this.radius;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double h = Math.hypot(dx, dz);
                if (h >= 9.4 && h < 10.4) {
                    deco(this.center.offset(dx, 0, dz), plank);
                    deco(this.center.offset(dx, 1, dz), slab(SlabType.BOTTOM));
                }
            }
        }
        // red aisle from the gallery to the bench
        for (int f = -9; f <= 5; f++) {
            for (int s = -1; s <= 1; s++) {
                deco(f, s, 0, Blocks.RED_CARPET.defaultBlockState());
            }
        }
        // judge's bench: a high wooden desk with gold trim, on a raised dais
        for (int s = -5; s <= 5; s++) {
            for (int f = 7; f <= 10; f++) {
                deco(f, s, 0, plank);
            }
            deco(6, s, 0, plank);
            deco(6, s, 1, Math.abs(s) == 5 || s == 0 ? Blocks.GOLD_BLOCK.defaultBlockState() : plank);
            deco(6, s, 2, slab(SlabType.BOTTOM));
        }
        // lamps at the bench corners
        for (int s : new int[] {-6, 6}) {
            Set<BlockPos> post = new HashSet<>();
            post.add(rel(6, s, 0));
            post.add(rel(6, s, 1));
            fences(post);
            deco(6, s, 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        }
        // red hangings behind the Judgeman
        for (int s : new int[] {-3, 3}) {
            for (int y = 1; y <= 4; y++) {
                deco(9, s, y, Blocks.RED_WOOL.defaultBlockState());
            }
        }
        // defendant's dock (right of the aisle), open at the back
        Set<BlockPos> dock = new HashSet<>();
        for (int f = 1; f <= 3; f++) {
            for (int s = 3; s <= 5; s++) {
                if (s == 4 && f <= 2) {
                    continue;
                }
                dock.add(rel(f, s, 0));
            }
        }
        fences(dock);
        deco(2, 4, -1, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
        deco(1, 4, -1, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
        deco(2, 4, 0, Blocks.BLACK_CARPET.defaultBlockState());
        // witness stand (left of the aisle): raised box with a rail and a step
        Set<BlockPos> rail = new HashSet<>();
        for (int f = 3; f <= 5; f++) {
            for (int s = -6; s <= -4; s++) {
                if (f == 3 && s == -5) {
                    deco(f, s, 0, stairs(this.forward));
                    continue;
                }
                deco(f, s, 0, plank);
                if (!(f == 4 && s == -5)) {
                    rail.add(rel(f, s, 1));
                }
            }
        }
        fences(rail);
        // Higuruma's table
        deco(2, -3, 0, slab(SlabType.TOP));
        deco(2, -2, 0, slab(SlabType.TOP));
        // the bar and the gallery benches behind it
        Set<BlockPos> bar = new HashSet<>();
        for (int s = -7; s <= 7; s++) {
            if (Math.abs(s) >= 2) {
                bar.add(rel(-3, s, 0));
            }
        }
        fences(bar);
        deco(-3, -2, 1, Blocks.LANTERN.defaultBlockState());
        deco(-3, 2, 1, Blocks.LANTERN.defaultBlockState());
        for (int f : new int[] {-5, -7}) {
            for (int s = -6; s <= 6; s++) {
                if (Math.abs(s) >= 2) {
                    deco(f, s, 0, stairs(this.forward.getOpposite()));
                }
            }
        }
        spawnJudgeman();
    }

    private void spawnJudgeman() {
        Judgeman jm = HigurumaContent.JUDGEMAN.get().create(this.level, EntitySpawnReason.MOB_SUMMONED);
        if (jm == null) {
            return;
        }
        Vec3 at = relVec(8.0, 0.0, 1.3);
        float yaw = this.forward.getOpposite().toYRot();
        jm.snapTo(at.x, at.y, at.z, yaw, 0.0F);
        jm.setYHeadRot(yaw);
        jm.setYBodyRot(yaw);
        jm.court = this;
        jm.anchor = at;
        // the court keeps its own officer: trapped, so the barrier neither throws it out nor counts it as a victim
        this.trapped.add(jm.getUUID());
        this.level.addFreshEntity(jm);
        this.judgeman = jm;
        FX.burst(this.level, FX.dust(0x0A0A0A, 2.0F), at.add(0, 1.7, 0), 60, 0.8, 0.04);
        FX.burst(this.level, ParticleTypes.LARGE_SMOKE, at.add(0, 1.0, 0), 20, 0.6, 0.02);
        this.level.playSound(null, at.x, at.y, at.z, SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.PLAYERS, 2.0F, 0.5F);
        judgemanSays("message.jjkfruits.higuruma_jm_open");
    }

    @Override
    protected void onClosed() {
        if (this.judgeman != null) {
            this.judgeman.vanish();
            this.judgeman = null;
        }
    }

    /** A chat line from the Judgeman ("JUDGEMAN: ...") for everyone near the court. */
    private void judgemanSays(String key, Object... args) {
        Component line = Component.empty()
            .append(Component.translatable("message.jjkfruits.higuruma_jm_prefix").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD))
            .append(Component.translatable(key, args).withStyle(ChatFormatting.GRAY));
        AABB near = new AABB(this.center).inflate(RADIUS + 24);
        for (ServerPlayer p : this.level.getEntitiesOfClass(ServerPlayer.class, near)) {
            p.sendSystemMessage(line);
        }
        if (this.judgeman != null) {
            this.level.playSound(null, this.judgeman.getX(), this.judgeman.getY() + 2.5, this.judgeman.getZ(), SoundEvents.EVOKER_AMBIENT, SoundSource.PLAYERS, 1.6F, 0.45F);
        }
    }

    /** Put the accused into the dock, facing the bench. */
    private void placeInDock(LivingEntity e) {
        Vec3 spot = relVec(2.0, 4.0, 0.0);
        float yaw = this.forward.toYRot();
        FX.burst(this.level, FX.dust(0x0A0A0A, 1.4F), e.position().add(0, 1, 0), 20, 0.4, 0.03);
        e.teleportTo(this.level, spot.x, spot.y, spot.z, Set.of(), yaw, 0.0F, false);
        e.setYHeadRot(yaw);
        e.setDeltaMovement(Vec3.ZERO);
        e.hurtMarked = true;
        FX.burst(this.level, FX.dust(0x0A0A0A, 1.4F), spot.add(0, 1, 0), 20, 0.4, 0.03);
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
        placeInDock(nearest);
        if (this.judgeman != null) {
            this.judgeman.setAccused(nearest);
            this.judgeman.setPhase(Judgeman.WEIGHING);
        }
        announce(Component.translatable("message.jjkfruits.higuruma_judgeman").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
            Component.translatable("message.jjkfruits.higuruma_charge", this.defendantName).withStyle(ChatFormatting.GRAY));
        judgemanSays("message.jjkfruits.higuruma_jm_charge", this.defendantName);
        judgemanSays("message.jjkfruits.higuruma_jm_weigh");
    }

    private void giveVerdict() {
        LivingEntity e = defendantEntity();
        this.guilty = e != null && isGuilty(e);
        if (this.judgeman != null) {
            this.judgeman.setPhase(this.guilty ? Judgeman.GUILTY : Judgeman.NOT_GUILTY);
        }
        judgemanSays(this.guilty ? "message.jjkfruits.higuruma_jm_guilty" : "message.jjkfruits.higuruma_jm_not_guilty", this.defendantName);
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
        judgemanSays(e instanceof ServerPlayer ? "message.jjkfruits.higuruma_jm_sentence_player" : "message.jjkfruits.higuruma_jm_sentence_mob");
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
        forEachVictim(e -> {
            if (!(e instanceof Judgeman)) {
                out.add(e);
            }
        });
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
