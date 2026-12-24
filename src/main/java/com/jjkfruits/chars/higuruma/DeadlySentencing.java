package com.jjkfruits.chars.higuruma;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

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
import net.minecraft.network.chat.MutableComponent;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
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
 * Domain Expansion: Deadly Sentencing. A courtroom and a short, interactive trial:
 * <ol>
 * <li>The Judgeman picks the nearest victim, puts it in the dock (an invisible wall closes around the dock: nobody
 * walks, jumps, flies or pearls out) and reads the charge from what the defendant really did (kills, damage dealt,
 * blocks broken, animals bred in its favour; a mob by its nature).</li>
 * <li>DEFENSE: a player defendant writes a defense in chat (no time limit: the window closes 2 s after they spoke; "silent" stays silent). A mob
 * "speaks" one of a few mob lines.</li>
 * <li>PROSECUTION: Higuruma writes his accusations in chat (same window).</li>
 * <li>The Judgeman deliberates and decides (see {@link CourtCase}: evidence, then the arguments, then a little chance)
 * and gives a reason.</li>
 * </ol>
 * Everything either party says during the debate is shown as courtroom dialogue instead of normal chat. Guilty: a
 * player's cursed techniques are sealed for 2 minutes and they drop what they hold, a mob is weakened for 60 s;
 * Higuruma receives the Executioner's Sword (60 s, one hit on the guilty) and the court stays a little while. Not
 * guilty: the court closes right after the verdict. Nothing here hurts anyone: it is a trial, not a fight.
 *
 * The court: wooden panelling, a raised judge's bench with the Judgeman floating behind it, the defendant's dock,
 * a witness stand, Higuruma's table, a red aisle and a gallery. Everything is laid out along the direction the caster
 * faced when the domain opened.
 */
public final class DeadlySentencing extends Domain {
    public static final int RADIUS = 12;
    /** Hard cap (both typing windows used to the full still end well before this; an empty court adjourns early). */
    public static final int DURATION = 20 * 75;
    /** Time between two Judgeman lines, so each one can be read (3.5 s). */
    private static final int LINE_GAP = 70;
    /** Court opens after this many ticks (the sphere is built and the opening line has been read). */
    private static final int TRIAL_AT = 20 * 4;
    /** After the charge (two lines): the defense is called. */
    private static final int DEFENSE_DELAY = LINE_GAP + 20;
    /** ...and it closes this long after its speaker first spoke (time for a second sentence). */
    private static final int AFTER_SPEECH = 40;
    /** A mob in the dock "speaks" this long after the defense is called. */
    private static final int MOB_SPEAKS = 30;
    /** After the Judgeman's reaction to the defense: the prosecution is called. */
    private static final int REACT_GAP = 50;
    /** Statements per side; more are cut off ("Order!"). */
    private static final int MAX_STATEMENTS = 3;
    /** Longest statement shown in court. */
    private static final int MAX_CHARS = 160;
    /** The Judgeman's gavel lands this many ticks after the verdict (matches the client strike animation). */
    private static final int GAVEL_IMPACT = 8;
    /** Guilty: the court stays open this long after the sentence (time for the Executioner's Sword), then adjourns. */
    private static final int ADJOURN_DELAY = 20 * 20;
    /** Confiscation and guilt length. */
    public static final int SENTENCE_TICKS = 20 * 60;
    public static final int SEAL_TICKS = 20 * 120;
    /** Saved in CursedData vars: game time when the player's techniques are sealed again. */
    public static final String SEALED_VAR = "higuruma.sealed_until";

    private enum Stage {
        WAITING, CHARGED, DEFENSE, PROSECUTION_CALL, PROSECUTION, VERDICT, SENTENCE, DONE
    }

    private Stage stage = Stage.WAITING;
    /** Age at which the current stage moves on (for the timed stages). */
    private int stageAt = -1;
    private UUID defendant;
    private String defendantName = "";
    private boolean defendantIsPlayer;
    private @Nullable CourtCase courtCase;
    /** Typing window: started at, closes at, first statement of the window's speaker (-1: not yet). */
    private int windowStart = -1;
    private int windowEnd = -1;
    private int spokeAt = -1;
    /** The invisible wall around the dock is up: the defendant is held there. */
    private boolean dockHeld;
    private int bangAt = -1;
    private int adjournAt = -1;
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
        // defendant's dock (right of the aisle), open at the back until the trial walls it in (raiseDockBarrier)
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
        this.dockHeld = false;
        if (this.judgeman != null) {
            this.judgeman.vanish();
            this.judgeman = null;
        }
    }

    /** Everyone near the court (players), for courtroom lines and titles. */
    private Iterable<ServerPlayer> audience() {
        return this.level.getEntitiesOfClass(ServerPlayer.class, new AABB(this.center).inflate(RADIUS + 24));
    }

    /** A chat line from the Judgeman ("JUDGEMAN: ...") for everyone near the court. */
    private void judgemanSays(String key, Object... args) {
        judgemanSays(Component.translatable(key, args).withStyle(ChatFormatting.GRAY));
    }

    private void judgemanSays(Component text) {
        Component line = Component.empty()
            .append(Component.translatable("message.jjkfruits.higuruma_jm_prefix").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD))
            .append(text);
        for (ServerPlayer p : audience()) {
            p.sendSystemMessage(line);
        }
        if (this.judgeman != null) {
            this.level.playSound(null, this.judgeman.getX(), this.judgeman.getY() + 2.5, this.judgeman.getZ(), SoundEvents.EVOKER_AMBIENT, SoundSource.PLAYERS, 1.6F, 0.45F);
        }
    }

    /** Put the accused into the dock, facing the bench. */
    private void placeInDock(LivingEntity e) {
        Vec3 spot = dockSpot();
        float yaw = this.forward.toYRot();
        FX.burst(this.level, FX.dust(0x0A0A0A, 1.4F), e.position().add(0, 1, 0), 20, 0.4, 0.03);
        e.teleportTo(this.level, spot.x, spot.y, spot.z, Set.of(), yaw, 0.0F, false);
        e.setYHeadRot(yaw);
        e.setDeltaMovement(Vec3.ZERO);
        e.hurtMarked = true;
        FX.burst(this.level, FX.dust(0x0A0A0A, 1.4F), spot.add(0, 1, 0), 20, 0.4, 0.03);
    }

    // ---- the dock: an invisible wall the defendant cannot leave until the court closes --------------------------

    /** Where the accused stands. The dock's inside is the two cells (1,4) and (2,4); its back (f = 0) was open. */
    private Vec3 dockSpot() {
        return relVec(2.0, 4.0, 0.0);
    }

    /** The inside of the dock (two cells, three blocks high). */
    private AABB dockBox() {
        return new AABB(relVec(0.5, 3.5, 0.0), relVec(2.5, 4.5, 3.0));
    }

    /**
     * Close the dock: barrier blocks in every free cell around its inside (over the fences, across the open back) up to
     * three blocks high, and a lid on top. Saved like every placed block, so the court puts everything back on close.
     */
    private void raiseDockBarrier() {
        // anyone else standing where the cage goes up (or inside the dock) steps out first, so nobody but the
        // defendant is shut in or stuck inside the invisible wall
        AABB cage = new AABB(relVec(-0.5, 2.5, 0.0), relVec(3.5, 5.5, 4.0));
        Vec3 out = relVec(-1.0, 4.0, 0.0);
        for (LivingEntity o : this.level.getEntitiesOfClass(LivingEntity.class, cage,
                o -> o.isAlive() && !o.isSpectator() && !(o instanceof Judgeman) && !o.getUUID().equals(this.defendant))) {
            o.teleportTo(out.x, out.y, out.z);
            o.setDeltaMovement(Vec3.ZERO);
            o.hurtMarked = true;
        }
        BlockState wall = HigurumaContent.DOCK_BARRIER.get().defaultBlockState();
        for (int f = 0; f <= 3; f++) {
            for (int s = 3; s <= 5; s++) {
                boolean inside = s == 4 && (f == 1 || f == 2);
                for (int y = 0; y <= 3; y++) {
                    if (inside && y < 3) {
                        continue;
                    }
                    BlockPos p = rel(f, s, y);
                    if (this.level.getBlockState(p).isAir()) {
                        deco(p, wall);
                    }
                }
            }
        }
        this.dockHeld = true;
        Vec3 c = dockSpot().add(0, 1.5, 0);
        FX.burst(this.level, FX.dust(0xD4AF37, 1.2F), c, 40, 1.0, 0.02);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.IRON_DOOR_CLOSE, SoundSource.PLAYERS, 1.6F, 0.6F);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.6F, 0.7F);
    }

    /** Thin gold bars of light show where the invisible wall is. */
    private void dockBarrierFx() {
        if (this.age % 6 != 0) {
            return;
        }
        var bar = FX.dust(0xD4AF37, 0.7F);
        double[][] posts = {{0.5, 3.5}, {0.5, 4.0}, {0.5, 4.5}, {2.5, 3.5}, {2.5, 4.5}, {1.5, 3.5}, {1.5, 4.5}};
        for (double[] p : posts) {
            FX.line(this.level, bar, relVec(p[0], p[1], 0.9), relVec(p[0], p[1], 3.0), 0.4);
        }
        FX.line(this.level, bar, relVec(0.5, 3.5, 3.0), relVec(2.5, 3.5, 3.0), 0.4);
        FX.line(this.level, bar, relVec(0.5, 4.5, 3.0), relVec(2.5, 4.5, 3.0), 0.4);
        FX.line(this.level, bar, relVec(0.5, 3.5, 3.0), relVec(0.5, 4.5, 3.0), 0.4);
        FX.line(this.level, bar, relVec(2.5, 3.5, 3.0), relVec(2.5, 4.5, 3.0), 0.4);
    }

    /** Whatever got the defendant out of the dock (a pearl that slipped through, a push, a command): back in. */
    private void holdDefendant() {
        LivingEntity e = defendantEntity();
        if (e == null) {
            return;
        }
        AABB box = dockBox().inflate(0.45, 0.3, 0.45);
        if (!box.contains(e.position())) {
            placeInDock(e);
            if (e instanceof ServerPlayer p) {
                p.sendOverlayMessage(Component.translatable("message.jjkfruits.higuruma_dock_held").withStyle(ChatFormatting.GOLD));
            }
        }
    }

    /** True while {@code e} is the defendant held in an open court's dock (pearls, chorus fruit and enderman teleports fail). */
    static boolean heldInDock(Entity e) {
        for (Domain d : DomainManager.active()) {
            if (d instanceof DeadlySentencing ds && ds.dockHeld && !ds.isClosed() && !ds.isCollapsing() && e.getUUID().equals(ds.defendant)) {
                return true;
            }
        }
        return false;
    }

    // ---- the trial ---------------------------------------------------------------------------------------------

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

        if (this.stage == Stage.WAITING) {
            if (this.age >= TRIAL_AT) {
                startTrial();
                // nobody can get through the barrier later: an empty court does not sit idle until the cap
                if (this.stage == Stage.WAITING && this.age >= TRIAL_AT + LINE_GAP) {
                    this.stage = Stage.DONE;
                    judgemanSays("message.jjkfruits.higuruma_jm_no_defendant");
                    close();
                }
            }
            return;
        }
        if (this.dockHeld) {
            dockBarrierFx();
            holdDefendant();
        }
        boolean beforeVerdict = this.stage.ordinal() <= Stage.VERDICT.ordinal();
        if (beforeVerdict && defendantEntity() == null) {
            this.stage = Stage.DONE;
            judgemanSays("message.jjkfruits.higuruma_jm_defendant_gone");
            close();
            return;
        }
        switch (this.stage) {
            case CHARGED -> {
                if (this.age >= this.stageAt) {
                    callDefense();
                }
            }
            case DEFENSE -> {
                windowTick(true);
                if (windowOver()) {
                    endDefense();
                }
            }
            case PROSECUTION_CALL -> {
                if (this.age >= this.stageAt) {
                    callProsecution();
                }
            }
            case PROSECUTION -> {
                windowTick(false);
                if (windowOver()) {
                    endProsecution();
                }
            }
            case VERDICT -> {
                if (this.age >= this.stageAt) {
                    giveVerdict();
                }
            }
            case SENTENCE -> {
                if (this.age >= this.stageAt) {
                    this.stage = Stage.DONE;
                    sentence();
                }
            }
            default -> {
            }
        }
        if (this.bangAt >= 0 && this.age == this.bangAt) {
            gavelBang();
        }
        if (this.adjournAt >= 0 && this.age == this.adjournAt) {
            judgemanSays("message.jjkfruits.higuruma_jm_adjourned");
            close();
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
        this.defendant = nearest.getUUID();
        this.defendantName = nearest.getName().getString();
        this.defendantIsPlayer = nearest instanceof ServerPlayer;
        this.courtCase = CourtCase.open(nearest);
        this.stage = Stage.CHARGED;
        this.stageAt = this.age + DEFENSE_DELAY;
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 3.0F, 0.5F);
        placeInDock(nearest);
        raiseDockBarrier();
        if (this.judgeman != null) {
            this.judgeman.setAccused(nearest);
            this.judgeman.setPhase(Judgeman.WEIGHING);
        }
        CourtCase c = this.courtCase;
        Component crime = Component.translatable(c.chargeKey).withStyle(ChatFormatting.RED);
        announce(Component.translatable("message.jjkfruits.higuruma_judgeman").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
            Component.translatable("message.jjkfruits.higuruma_charge", this.defendantName, crime).withStyle(ChatFormatting.GRAY));
        judgemanSays("message.jjkfruits.higuruma_jm_charge", this.defendantName, crime);
        if (c.player) {
            judgemanSays("message.jjkfruits.higuruma_record_player", c.playerKills, c.mobKills, c.damage, c.blocks);
            if (c.bred > 0) {
                judgemanSays("message.jjkfruits.higuruma_record_bred", c.bred);
            }
        } else {
            MutableComponent rec = Component.translatable(c.chargeKey.replace("higuruma_crime_", "higuruma_record_")).withStyle(ChatFormatting.GRAY);
            if (c.attackedPlayer) {
                rec.append(Component.translatable("message.jjkfruits.higuruma_record_attacked").withStyle(ChatFormatting.GRAY));
            }
            judgemanSays(rec);
        }
    }

    // ---- the debate: typing windows ----------------------------------------------------------------------------

    private void openWindow() {
        this.windowStart = this.age;
        this.windowEnd = Integer.MAX_VALUE; // no time cap: the speaker has the floor until they write something
        this.spokeAt = -1;
    }

    /** The trial never times out once it started: the court waits for the defense and the prosecution. */
    @Override
    protected boolean holdsOpen() {
        return this.stage != Stage.WAITING && (this.stage != Stage.DONE || this.adjournAt > this.age);
    }

    private boolean windowOver() {
        return this.age >= this.windowEnd || this.spokeAt >= 0 && this.age >= this.spokeAt + AFTER_SPEECH;
    }

    /** Countdown for whoever has the floor; a mob in the dock says its piece. */
    private void windowTick(boolean defense) {
        if (defense && !this.defendantIsPlayer) {
            if (this.spokeAt < 0 && this.age >= this.windowStart + MOB_SPEAKS && this.courtCase != null) {
                LivingEntity e = defendantEntity();
                String key = this.courtCase.mobDefense(this.level.getRandom());
                dialogue(true, this.defendantName, Component.translatable(key).withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC));
                if (e != null) {
                    statementFx(e);
                }
                this.spokeAt = this.age;
            }
            return;
        }
        if (this.spokeAt >= 0 || (this.age - this.windowStart) % 10 != 0) {
            return;
        }
        Entity speaker = defense ? defendantEntity() : caster();
        if (speaker instanceof ServerPlayer p) {
            p.sendOverlayMessage(Component.translatable(defense ? "message.jjkfruits.higuruma_type_defense" : "message.jjkfruits.higuruma_type_prosecution")
                .withStyle(ChatFormatting.GOLD));
        }
    }

    private void callDefense() {
        this.stage = Stage.DEFENSE;
        openWindow();
        if (this.judgeman != null) {
            this.judgeman.setAccused(defendantEntity());
        }
        if (!this.defendantIsPlayer) {
            this.windowEnd = this.age + MOB_SPEAKS + AFTER_SPEECH + 5;
            judgemanSays("message.jjkfruits.higuruma_jm_defense_mob", this.defendantName);
            return;
        }
        judgemanSays("message.jjkfruits.higuruma_jm_defense", this.defendantName);
        if (defendantEntity() instanceof ServerPlayer p) {
            title(p, Component.translatable("message.jjkfruits.higuruma_title_defense").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                Component.translatable("message.jjkfruits.higuruma_sub_defense").withStyle(ChatFormatting.GRAY));
            this.level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1.5F, 1.2F);
        }
    }

    private void endDefense() {
        CourtCase c = this.courtCase;
        if (c != null) {
            judgemanSays(this.defendantIsPlayer ? CourtCase.reactionKey(c.defense, true) : "message.jjkfruits.higuruma_react_mob", this.defendantName);
        }
        this.stage = Stage.PROSECUTION_CALL;
        this.stageAt = this.age + REACT_GAP;
    }

    private void callProsecution() {
        this.stage = Stage.PROSECUTION;
        openWindow();
        LivingEntity judge = caster();
        if (this.judgeman != null && judge != null) {
            this.judgeman.setAccused(judge); // the Judgeman turns to the prosecutor
        }
        String name = judge == null ? "" : judge.getName().getString();
        judgemanSays("message.jjkfruits.higuruma_jm_prosecution", name, this.defendantName);
        if (judge instanceof ServerPlayer p) {
            title(p, Component.translatable("message.jjkfruits.higuruma_title_prosecution").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                Component.translatable("message.jjkfruits.higuruma_sub_prosecution").withStyle(ChatFormatting.GRAY));
            this.level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1.5F, 1.0F);
        }
    }

    private void endProsecution() {
        CourtCase c = this.courtCase;
        if (c != null) {
            judgemanSays(CourtCase.reactionKey(c.prosecution, false), this.defendantName);
        }
        if (this.judgeman != null) {
            this.judgeman.setAccused(defendantEntity());
            this.judgeman.setPhase(Judgeman.WEIGHING);
        }
        judgemanSays("message.jjkfruits.higuruma_jm_weigh");
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.5F, 0.6F);
        this.stage = Stage.VERDICT;
        this.stageAt = this.age + LINE_GAP;
    }

    /**
     * Chat from a player while some court is debating: the defendant's or Higuruma's words become courtroom dialogue
     * (and count for their side) instead of normal chat. Returns true when the message was taken by a court.
     */
    static boolean onChat(ServerPlayer player, String raw) {
        for (Domain d : DomainManager.active()) {
            if (d instanceof DeadlySentencing ds && ds.hear(player, raw)) {
                return true;
            }
        }
        return false;
    }

    private boolean hear(ServerPlayer player, String raw) {
        if (isClosed() || isCollapsing() || this.courtCase == null || player.level() != this.level) {
            return false;
        }
        if (this.stage != Stage.DEFENSE && this.stage != Stage.PROSECUTION_CALL && this.stage != Stage.PROSECUTION) {
            return false;
        }
        boolean isDefendant = this.defendantIsPlayer && player.getUUID().equals(this.defendant);
        boolean isProsecutor = isCaster(player);
        if (!isDefendant && !isProsecutor) {
            return false;
        }
        String text = raw.strip();
        if (text.isEmpty()) {
            return true;
        }
        if (text.length() > MAX_CHARS) {
            text = text.substring(0, MAX_CHARS) + "...";
        }
        CourtCase.Side side = isDefendant ? this.courtCase.defense : this.courtCase.prosecution;
        if (side.statements >= MAX_STATEMENTS) {
            player.sendSystemMessage(Component.empty()
                .append(Component.translatable("message.jjkfruits.higuruma_jm_prefix").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD))
                .append(Component.translatable("message.jjkfruits.higuruma_jm_order").withStyle(ChatFormatting.GRAY)));
            return true;
        }
        dialogue(isDefendant, player.getName().getString(), Component.literal("\"" + text + "\"").withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC));
        statementFx(player);
        if (text.equalsIgnoreCase("silent")) {
            // staying silent counts as having spoken, but argues nothing
        } else if (isDefendant) {
            this.courtCase.hearDefense(text);
        } else {
            this.courtCase.hearProsecution(text, this.defendantName);
        }
        boolean hasTheFloor = isDefendant ? this.stage == Stage.DEFENSE : this.stage == Stage.PROSECUTION;
        if (hasTheFloor && this.spokeAt < 0) {
            this.spokeAt = this.age;
        }
        return true;
    }

    /** "[DEFENSE] Name: ..." / "[PROSECUTION] Name: ..." for everyone near the court. */
    private void dialogue(boolean defense, String name, Component words) {
        Component line = Component.empty()
            .append(Component.translatable(defense ? "message.jjkfruits.higuruma_tag_defense" : "message.jjkfruits.higuruma_tag_prosecution")
                .withStyle(defense ? ChatFormatting.AQUA : ChatFormatting.GOLD, ChatFormatting.BOLD))
            .append(Component.literal(name).withStyle(defense ? ChatFormatting.AQUA : ChatFormatting.GOLD))
            .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
            .append(words);
        for (ServerPlayer p : audience()) {
            p.sendSystemMessage(line);
        }
    }

    /** A speaker's words: a page turns, a scratch of a quill, a few glyphs around their head. */
    private void statementFx(LivingEntity e) {
        Vec3 head = e.position().add(0, e.getBbHeight() + 0.2, 0);
        FX.burst(this.level, ParticleTypes.ENCHANT, head, 24, 0.5, 0.4);
        this.level.playSound(null, head.x, head.y, head.z, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.5F, 1.0F);
        this.level.playSound(null, head.x, head.y, head.z, SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.PLAYERS, 1.0F, 1.1F);
    }

    // ---- verdict and sentence ----------------------------------------------------------------------------------

    /** The Judgeman's gavel comes down on the bench: a heavy wooden bang, splinters and a shake. */
    private void gavelBang() {
        Vec3 at = relVec(6.0, 0.6, 2.7); // on the bench, in front of the Judgeman's left hand
        this.level.playSound(null, at.x, at.y, at.z, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.PLAYERS, 3.0F, 0.6F);
        this.level.playSound(null, at.x, at.y, at.z, SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 2.0F, 0.7F);
        FX.burst(this.level, FX.dust(0x6B4A2A, 1.4F), at, 30, 0.6, 0.12);
        FX.burst(this.level, ParticleTypes.CRIT, at, 16, 0.5, 0.25);
        FX.shakeAround(this.level, at, RADIUS + 8, 0.4F, 8);
        FX.flashAround(this.level, this.centerVec, this.radius, 0x000000, 1.0F, 16); // the court goes dark for a moment
    }

    private void giveVerdict() {
        LivingEntity e = defendantEntity();
        CourtCase c = this.courtCase;
        this.guilty = e != null && c != null && c.decide(this.level.getRandom());
        this.stage = Stage.SENTENCE;
        this.stageAt = this.age + LINE_GAP;
        this.bangAt = this.age + GAVEL_IMPACT;
        if (this.judgeman != null) {
            this.judgeman.setPhase(this.guilty ? Judgeman.GUILTY : Judgeman.NOT_GUILTY);
        }
        judgemanSays(this.guilty ? "message.jjkfruits.higuruma_jm_guilty" : "message.jjkfruits.higuruma_jm_not_guilty", this.defendantName);
        Component reason = c == null ? Component.empty() : Component.translatable(c.reasonKey(this.guilty));
        if (c != null) {
            judgemanSays(Component.translatable("message.jjkfruits.higuruma_jm_reason", reason, Math.round(c.guilt * 100.0))
                .withStyle(ChatFormatting.GRAY));
        }
        if (this.guilty) {
            announce(Component.translatable("message.jjkfruits.higuruma_guilty").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                reason.copy().withStyle(ChatFormatting.DARK_RED));
        } else {
            announce(Component.translatable("message.jjkfruits.higuruma_not_guilty").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                reason.copy().withStyle(ChatFormatting.GRAY));
        }
    }

    private void sentence() {
        LivingEntity e = defendantEntity();
        if (!this.guilty || e == null) {
            close(); // not guilty: the court closes early
            return;
        }
        this.adjournAt = this.age + ADJOURN_DELAY;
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

    private @Nullable LivingEntity defendantEntity() {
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

    private void announce(Component title, Component sub) {
        for (ServerPlayer p : audience()) {
            title(p, title, sub);
        }
    }

    private static void title(ServerPlayer p, Component title, Component sub) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 50, 15));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
        p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
    }
}
