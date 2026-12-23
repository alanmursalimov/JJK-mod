package com.jjkfruits.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.network.DomainStatePayload;
import com.jjkfruits.network.DomainStatePayload.Phase;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A domain expansion: a sphere of unbreakable barrier blocks around the caster. Everything living inside when it
 * opens is trapped (cannot leave); everything outside cannot get in. All replaced blocks are saved and put back
 * when the domain closes. Subclasses decide the look (shell, floor, decorations) and the sure-hit effect.
 *
 * Geometry: a sphere centred on the caster's feet. The floor is the layer just below the caster's feet; the
 * inside above the floor is cleared; the terrain below the floor stays (but is protected). The sphere is built
 * outward over {@link #BUILD_TICKS} ticks so it visibly expands.
 */
public abstract class Domain {
    public static final int BUILD_TICKS = 12;
    /** Ticks a released (or expired) domain takes to crumble: blocks go back from the outside in. */
    public static final int COLLAPSE_TICKS = 20;
    private static final int PLACE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private static int nextId;

    /** Number of this domain for the clients. */
    public final int id = nextId++;
    public final ServerLevel level;
    public final UUID casterId;
    public final Sorcerer owner;
    /** The caster's feet block. */
    public final BlockPos center;
    /** Bottom centre of {@link #center}: the sphere's centre point. */
    public final Vec3 centerVec;
    public final int radius;
    public final int duration;
    protected int age;

    protected final Set<UUID> trapped = new HashSet<>();
    private final Map<BlockPos, BlockState> saved = new LinkedHashMap<>();
    /** The same terrain on disk, in case the server goes down while the domain is open. */
    private DomainSnapshots.@Nullable Snapshot snapshot;
    /** Inside {@link #open} or {@link #tick}: these write the snapshot once at the end instead of for every block. */
    private boolean batching;
    private Phase phase = Phase.BUILD;
    private long phaseSince;
    /** Players whose client knows about this domain. */
    final Set<UUID> informed = new HashSet<>();
    private List<BlockPos> buildOrder = List.of();
    private int buildIndex;
    private boolean closed;
    private boolean opened;
    /** Ticks since the collapse started (-1: not collapsing). */
    private int collapseAge = -1;
    private List<BlockPos> collapseOrder = List.of();
    private int collapseIndex;

    protected Domain(ServerLevel level, LivingEntity caster, Sorcerer owner, int radius, int duration) {
        this.level = level;
        this.casterId = caster.getUUID();
        this.owner = owner;
        this.center = caster.blockPosition();
        this.centerVec = new Vec3(this.center.getX() + 0.5, this.center.getY(), this.center.getZ() + 0.5);
        this.radius = radius;
        this.duration = duration;
    }

    // ---- look: override in subclasses ----------------------------------------------------------------------

    /** The shell (barrier) block. Use a {@link DomainBlock} so it is unbreakable and cleans itself up. */
    protected abstract BlockState shellState(BlockPos pos);

    /** The floor block (layer below the caster's feet). */
    protected abstract BlockState floorState(BlockPos pos);

    /** Block for the cleared inside above the floor. Default air. */
    protected BlockState interiorState(BlockPos pos) {
        return Blocks.AIR.defaultBlockState();
    }

    /** Called once the sphere is fully built: place structures with {@link #place}. */
    protected void decorate() {
    }

    /** The sure-hit effect, every tick while open (also during the build). */
    protected abstract void tickEffects();

    protected void onOpened() {
    }

    /** The domain starts to crumble. Not called when it closes at once. */
    protected void onCollapse() {
    }

    protected void onClosed() {
    }

    /** Whether this living entity is frozen in place (cannot move or act). */
    public boolean isParalyzed(LivingEntity entity) {
        return false;
    }

    /**
     * A trapped player used an item (right click). Return true to cancel the vanilla use.
     * Paralyzed players get every item use cancelled unless this returns false... see DomainManager.
     */
    public boolean onTrappedUseItem(ServerPlayer player, ItemStack stack, InteractionHand hand) {
        return false;
    }

    /**
     * Closed domains (default) build a barrier sphere and trap everyone inside. Open domains (Malevolent Shrine)
     * build no barrier: they only place their structure ({@link #decorate()}) and their sure-hit reaches every
     * living thing within {@link #radius}.
     */
    public boolean hasBarrier() {
        return true;
    }

    /** Open domains: radius of the structure they place (blocks protected, other domains can't overlap it). */
    protected double openFootprint() {
        return 8.0;
    }

    /** The space this domain physically occupies with blocks. */
    public double physicalRadius() {
        return hasBarrier() ? this.radius : openFootprint();
    }

    /** Name shown in the title when the domain opens. */
    public abstract Component displayName();

    /** Which look the clients draw for this domain (client.fx.DomainVisuals). An id without a look draws nothing. */
    public String visualId() {
        return this.owner.key();
    }

    /** The current state for the clients. */
    final DomainStatePayload state() {
        LivingEntity caster = caster();
        return new DomainStatePayload(this.id, visualId(), caster == null ? -1 : caster.getId(), this.centerVec, this.radius, hasBarrier(),
            this.phase, this.phaseSince, this.owner.color);
    }

    private void enter(Phase next) {
        this.phase = next;
        this.phaseSince = this.level.getGameTime();
        DomainManager.broadcastState(this);
    }

    // ---- geometry -------------------------------------------------------------------------------------------

    public double distanceTo(Vec3 pos) {
        return pos.distanceTo(this.centerVec);
    }

    /** Inside the barrier (with a small margin). Always false for open domains (they have no inside). */
    public boolean contains(Vec3 pos) {
        return hasBarrier() && distanceTo(pos) < this.radius - 0.5;
    }

    /** Within reach of the domain's sure-hit (inside the barrier, or within the radius of an open domain). */
    public boolean influences(Vec3 pos) {
        return hasBarrier() ? contains(pos) : distanceTo(pos) < this.radius;
    }

    /** Inside or on the barrier: blocks here are protected from techniques, players and explosions. */
    public boolean protects(BlockPos pos) {
        return distanceTo(Vec3.atCenterOf(pos)) < physicalRadius() + 1.0;
    }

    public boolean overlaps(Vec3 otherCenter, double otherPhysicalRadius) {
        return otherCenter.distanceTo(this.centerVec) < physicalRadius() + otherPhysicalRadius + 2;
    }

    public boolean isTrapped(Entity entity) {
        return this.trapped.contains(entity.getUUID());
    }

    public boolean isCaster(Entity entity) {
        return entity.getUUID().equals(this.casterId);
    }

    public @Nullable LivingEntity caster() {
        return this.level.getEntity(this.casterId) instanceof LivingEntity l ? l : null;
    }

    public int age() {
        return this.age;
    }

    public int ticksLeft() {
        return this.duration - this.age;
    }

    public boolean isBuilt() {
        return this.buildIndex >= this.buildOrder.size();
    }

    public boolean isClosed() {
        return this.closed;
    }

    /** Released or expired: the barrier is crumbling, the sure-hit has stopped, it closes in a moment. */
    public boolean isCollapsing() {
        return this.collapseAge >= 0 && !this.closed;
    }

    /**
     * Every victim except the caster (alive, in this level): the trapped entities of a closed domain, or everything
     * living within the radius of an open domain (except those shut inside another domain's barrier).
     */
    public void forEachVictim(Consumer<LivingEntity> action) {
        if (!hasBarrier()) {
            AABB box = new AABB(this.center).inflate(this.radius);
            for (LivingEntity e : this.level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !e.isSpectator())) {
                if (isCaster(e) || distanceTo(e.position()) >= this.radius) {
                    continue;
                }
                Domain other = DomainManager.trappingDomain(e);
                if (other != null && other != this) {
                    continue;
                }
                action.accept(e);
            }
            return;
        }
        for (UUID id : new ArrayList<>(this.trapped)) {
            if (id.equals(this.casterId)) {
                continue;
            }
            if (this.level.getEntity(id) instanceof LivingEntity e && e.isAlive()) {
                action.accept(e);
            }
        }
    }

    /** A random standing position on the floor inside the domain (feet position). */
    public Vec3 randomFloorPos(double maxDist) {
        if (!hasBarrier()) {
            double a = this.level.getRandom().nextDouble() * Math.PI * 2;
            double d = Math.sqrt(this.level.getRandom().nextDouble()) * Math.min(maxDist, this.radius);
            double x = this.centerVec.x + Math.cos(a) * d;
            double z = this.centerVec.z + Math.sin(a) * d;
            int y = this.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
            return new Vec3(x, y, z);
        }
        double r = Math.min(maxDist, this.radius - 3.0);
        for (int i = 0; i < 20; i++) {
            double a = this.level.getRandom().nextDouble() * Math.PI * 2;
            double d = Math.sqrt(this.level.getRandom().nextDouble()) * r;
            BlockPos p = BlockPos.containing(this.centerVec.x + Math.cos(a) * d, this.center.getY(), this.centerVec.z + Math.sin(a) * d);
            if (this.level.getBlockState(p).isAir() && this.level.getBlockState(p.above()).isAir()) {
                return new Vec3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
            }
        }
        return this.centerVec;
    }

    // ---- lifecycle (called by DomainManager) ----------------------------------------------------------------

    final void open() {
        this.opened = true;
        DomainManager.trackOpen(this, true);
        DomainSnapshots.finishRecovery(this.level, this.center, Mth.ceil(physicalRadius()));
        this.snapshot = DomainSnapshots.begin(this.level, this.center);
        this.batching = true;
        try {
            openInner();
        } finally {
            this.batching = false;
            DomainSnapshots.flush(this.level, this.snapshot);
        }
    }

    private void openInner() {
        if (!hasBarrier()) {
            this.trapped.add(this.casterId);
            this.buildOrder = List.of();
            announce(this.radius);
            decorate();
            enter(Phase.OPEN);
            onOpened();
            return;
        }
        // Trap everything living inside right now.
        AABB box = new AABB(this.center).inflate(this.radius);
        for (LivingEntity e : this.level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !e.isSpectator())) {
            if (contains(e.position())) {
                this.trapped.add(e.getUUID());
            }
        }
        this.trapped.add(this.casterId);

        // Every block position of the sphere, nearest first, so the build expands outward.
        List<BlockPos> positions = new ArrayList<>();
        int r = this.radius;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    BlockPos p = this.center.offset(dx, dy, dz);
                    if (distanceTo(Vec3.atCenterOf(p)) < r && this.level.isInWorldBounds(p)) {
                        positions.add(p);
                    }
                }
            }
        }
        positions.sort(Comparator.comparingDouble(p -> distanceTo(Vec3.atCenterOf(p))));
        this.buildOrder = positions;
        recordTerrain(positions);

        announce(this.radius + 24);
        enter(Phase.BUILD);
        onOpened();
    }

    /** Record everything the build is about to replace in one go, so that it takes one write instead of one per tick. */
    private void recordTerrain(List<BlockPos> positions) {
        int floorY = this.center.getY() - 1;
        this.snapshot.placing(Blocks.AIR.defaultBlockState());
        for (BlockPos p : positions) {
            boolean shell = distanceTo(Vec3.atCenterOf(p)) >= this.radius - 1.5;
            if (!shell && p.getY() < floorY) {
                continue;
            }
            BlockState current = this.level.getBlockState(p);
            // air inside stays air in most domains; place() records it if a domain puts something there
            if ((shell || p.getY() == floorY || !current.isAir()) && replaceable(p, current)) {
                this.snapshot.remember(p, current);
            }
        }
    }

    private void announce(double range) {
        Component title = Component.translatable("domain.jjkfruits.expansion").withColor(this.owner.color);
        Component sub = displayName().copy().withColor(this.owner.color);
        AABB near = new AABB(this.center).inflate(range);
        for (ServerPlayer p : this.level.getEntitiesOfClass(ServerPlayer.class, near)) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 40, 15));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
        }
    }

    final void tick() {
        if (this.closed) {
            return;
        }
        this.batching = true;
        try {
            tickInner();
        } finally {
            this.batching = false;
            if (!this.closed) {
                DomainSnapshots.flush(this.level, this.snapshot);
            }
        }
    }

    private void tickInner() {
        if (this.collapseAge >= 0) {
            collapseStep();
            return;
        }
        LivingEntity caster = caster();
        if (caster == null || !caster.isAlive() || caster.level() != this.level) {
            close();
            return;
        }
        buildStep();
        if (hasBarrier()) {
            enforceBarrier();
        }
        tickEffects();
        this.age++;
        if (this.age >= this.duration && !holdsOpen()) {
            DomainManager.release(this, false);
        }
    }

    /** A domain that must not time out yet (Higuruma's court waiting for someone to speak). */
    protected boolean holdsOpen() {
        return false;
    }

    /**
     * Start a visible collapse: over {@link #COLLAPSE_TICKS} the saved blocks go back from the outside in (the
     * structure first, then the barrier, then the floor), with shards of the barrier falling. Then {@link #close}.
     * No sure-hit and no barrier rules while collapsing. Called by {@link DomainManager#release}.
     */
    final void collapse() {
        if (this.closed || this.collapseAge >= 0) {
            return;
        }
        if (!this.opened || this.saved.isEmpty()) {
            close();
            return;
        }
        this.collapseOrder = new ArrayList<>(this.saved.keySet());
        this.collapseIndex = this.collapseOrder.size() - 1;
        this.collapseAge = 0;
        enter(Phase.COLLAPSE);
        onCollapse();
    }

    private void collapseStep() {
        this.collapseAge++;
        int total = this.collapseOrder.size();
        int keep = this.collapseAge >= COLLAPSE_TICKS ? 0 : total - (int) ((long) total * this.collapseAge / COLLAPSE_TICKS);
        net.minecraft.util.RandomSource r = this.level.getRandom();
        int shards = 0;
        while (this.collapseIndex >= keep && this.collapseIndex >= 0) {
            BlockPos p = this.collapseOrder.get(this.collapseIndex--);
            BlockState original = this.saved.remove(p);
            if (original == null) {
                continue;
            }
            BlockState current = this.level.getBlockState(p);
            this.level.setBlock(p, original, PLACE_FLAGS);
            if (shards < 30 && !current.isAir() && r.nextInt(10) == 0) {
                shards++;
                this.level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, current),
                    true, true, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.4, 0.4, 0.4, 0.1);
            }
        }
        if (this.collapseIndex < 0) {
            close();
        }
    }

    private void buildStep() {
        if (isBuilt()) {
            return;
        }
        int total = this.buildOrder.size();
        int target = this.age + 1 >= BUILD_TICKS ? total : (int) ((long) total * (this.age + 1) / BUILD_TICKS);
        int floorY = this.center.getY() - 1;
        while (this.buildIndex < target) {
            BlockPos p = this.buildOrder.get(this.buildIndex++);
            double d = distanceTo(Vec3.atCenterOf(p));
            if (d >= this.radius - 1.5) {
                place(p, shellState(p));
            } else if (p.getY() == floorY) {
                place(p, floorState(p));
            } else if (p.getY() > floorY) {
                place(p, interiorState(p));
            }
        }
        if (isBuilt()) {
            decorate();
            enter(Phase.OPEN);
        }
    }

    /**
     * Replace a block, remembering the original. Skips block entities (chests stay as they are) and unbreakable
     * blocks such as bedrock.
     */
    protected final void place(BlockPos pos, BlockState state) {
        BlockState current = this.level.getBlockState(pos);
        if (current == state) {
            return;
        }
        if (!this.saved.containsKey(pos)) {
            if (!replaceable(pos, current) || !this.snapshot.remember(pos, current)) {
                return;
            }
            this.saved.put(pos.immutable(), current);
        }
        this.snapshot.placing(state);
        if (!this.batching) {
            DomainSnapshots.flush(this.level, this.snapshot);
        }
        this.level.setBlock(pos, state, PLACE_FLAGS);
    }

    private boolean replaceable(BlockPos pos, BlockState current) {
        return this.level.getBlockEntity(pos) == null && (current.getDestroySpeed(this.level, pos) >= 0.0F || current.getBlock() instanceof DomainBlock
            || current.is(net.minecraft.world.level.block.Blocks.LIGHT));
    }

    public boolean ownsBlock(BlockPos pos) {
        return this.saved.containsKey(pos);
    }

    private void enforceBarrier() {
        // Trapped entities cannot leave.
        double keepIn = this.radius - 2.2;
        for (UUID id : this.trapped) {
            if (this.level.getEntity(id) instanceof LivingEntity e && e.isAlive()) {
                if (distanceTo(e.position()) > keepIn) {
                    Vec3 dir = horizontalDir(e.position());
                    Vec3 target = new Vec3(this.centerVec.x + dir.x * (this.radius - 3.5), this.center.getY(), this.centerVec.z + dir.z * (this.radius - 3.5));
                    e.teleportTo(target.x, target.y, target.z);
                    e.setDeltaMovement(Vec3.ZERO);
                    e.hurtMarked = true;
                }
            }
        }
        // Nothing else can be inside.
        AABB box = new AABB(this.center).inflate(this.radius + 1);
        for (LivingEntity e : this.level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !e.isSpectator())) {
            if (!this.trapped.contains(e.getUUID()) && distanceTo(e.position()) < this.radius) {
                Vec3 dir = horizontalDir(e.position());
                double tx = this.centerVec.x + dir.x * (this.radius + 2.5);
                double tz = this.centerVec.z + dir.z * (this.radius + 2.5);
                int ty = this.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(tx), Mth.floor(tz));
                e.teleportTo(tx, Math.max(ty, e.getY()), tz);
                e.setDeltaMovement(dir.scale(0.4));
                e.hurtMarked = true;
            }
        }
    }

    private Vec3 horizontalDir(Vec3 pos) {
        Vec3 d = new Vec3(pos.x - this.centerVec.x, 0, pos.z - this.centerVec.z);
        if (d.lengthSqr() < 1.0E-4) {
            return new Vec3(1, 0, 0);
        }
        return d.normalize();
    }

    /** Put every block back, then run {@link #onClosed}. Safe to call more than once. */
    public final void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        DomainManager.trackOpen(this, false);
        List<Map.Entry<BlockPos, BlockState>> entries = new ArrayList<>(this.saved.entrySet());
        for (int i = entries.size() - 1; i >= 0; i--) {
            Map.Entry<BlockPos, BlockState> e = entries.get(i);
            this.level.setBlock(e.getKey(), e.getValue(), PLACE_FLAGS);
        }
        this.saved.clear();
        if (this.snapshot != null) {
            DomainSnapshots.restored(this.level, this.snapshot);
        }
        if (this.opened) {
            enter(Phase.CLOSED);
            onClosed();
        }
    }
}
