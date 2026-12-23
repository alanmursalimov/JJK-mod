package com.jjkfruits.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import it.unimi.dsi.fastutil.ints.Int2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.ChunkDataEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Crash journal of the terrain replaced by open domains, one file per level.
 *
 * <p>Chunks reach the disk at any moment (eager saving, unloading, autosave), not only together with SavedData, so
 * marking this file dirty is not enough. Two rules keep the terrain recoverable at every moment:
 * <ol>
 * <li>Write ahead: the originals of a position are on disk before the server thread leaves the step that replaced it.
 * Chunks are only serialized on that same thread, so no chunk on disk can hold a domain block this file does not know.
 * <li>Remove late: a snapshot is dropped only after every chunk it touches was written again <i>after</i> the terrain
 * was put back. Until then the chunk on disk may still be the one with the domain in it.
 * </ol>
 * After a crash the snapshots still in the file are put back in slices, one chunk at a time. A position is only touched
 * while it holds something the domain placed there; anything else was already restored or was built since.
 */
public final class DomainSnapshots extends SavedData {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    /** Blocks checked per level and tick while putting back leftovers after a crash. */
    private static final int BLOCKS_PER_TICK = 4096;

    private static final Codec<DomainSnapshots> CODEC = Snapshot.CODEC.listOf().fieldOf("open")
        .xmap(DomainSnapshots::new, d -> d.snapshots).codec();
    private static final SavedDataType<DomainSnapshots> TYPE =
        new SavedDataType<>(JJKFruits.id("domain_snapshots"), DomainSnapshots::new, CODEC);

    /** Oldest first, also when two of them overlap: the oldest holds the real terrain. */
    private final List<Snapshot> snapshots;
    private static boolean stopping;

    public DomainSnapshots() {
        this(List.of());
    }

    private DomainSnapshots(List<Snapshot> loaded) {
        this.snapshots = new ArrayList<>(loaded);
    }

    static void registerGameEvents(IEventBus bus) {
        bus.addListener(ServerStartedEvent.class, e -> onStarted(e.getServer()));
        bus.addListener(ChunkDataEvent.Save.class, DomainSnapshots::onChunkSaved);
        bus.addListener(LevelEvent.Save.class, DomainSnapshots::onLevelSaved);
    }

    // ---- used by Domain -------------------------------------------------------------------------------------

    static Snapshot begin(ServerLevel level, BlockPos origin) {
        Snapshot s = new Snapshot(origin.immutable());
        level.getDataStorage().computeIfAbsent(TYPE).snapshots.add(s);
        return s;
    }

    /** Write new originals to disk now (blocks for a few milliseconds). Does nothing when there is nothing new. */
    static void flush(ServerLevel level, Snapshot s) {
        if (!s.unwritten) {
            return;
        }
        level.getDataStorage().computeIfAbsent(TYPE).setDirty();
        level.getDataStorage().saveAndJoin();
        s.unwritten = false;
    }

    /** The terrain is back in the world: forget the snapshot as soon as the chunks on disk have it too. */
    static void restored(ServerLevel level, Snapshot s) {
        if (s.blocks.isEmpty()) {
            level.getDataStorage().computeIfAbsent(TYPE).snapshots.remove(s);
            return;
        }
        s.settle(level);
    }

    /** Leftovers of a crash near here must be put back before a new domain records the terrain. */
    static void finishRecovery(ServerLevel level, BlockPos center, int radius) {
        DomainSnapshots data = level.getDataStorage().get(TYPE);
        if (data == null) {
            return;
        }
        for (Snapshot s : data.snapshots) {
            if (s.state == State.LEFTOVER && s.origin.closerThan(center, s.reach() + radius + 2.0)) {
                s.recover(level, Integer.MAX_VALUE);
            }
        }
    }

    /** This position is waiting to be put back after a crash. */
    static boolean isLeftover(Level level, BlockPos pos) {
        DomainSnapshots data = level instanceof ServerLevel sl ? sl.getDataStorage().get(TYPE) : null;
        if (data == null) {
            return false;
        }
        for (Snapshot s : data.snapshots) {
            if (s.state == State.LEFTOVER && s.knows(pos)) {
                return true;
            }
        }
        return false;
    }

    static void tick(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            DomainSnapshots data = level.getDataStorage().get(TYPE);
            if (data == null || data.snapshots.isEmpty()) {
                continue;
            }
            for (Snapshot s : data.snapshots) {
                if (s.state == State.LEFTOVER) {
                    s.recover(level, BLOCKS_PER_TICK);
                    break; // one at a time, oldest first
                }
            }
            if (data.snapshots.removeIf(s -> s.settled(level))) {
                data.setDirty();
                level.getDataStorage().scheduleSave();
            }
        }
    }

    static void serverStopping() {
        stopping = true;
    }

    // ---- events ---------------------------------------------------------------------------------------------

    private static void onStarted(MinecraftServer server) {
        stopping = false;
        for (ServerLevel level : server.getAllLevels()) {
            DomainSnapshots data = level.getDataStorage().get(TYPE);
            if (data != null && !data.snapshots.isEmpty()) {
                JJKFruits.LOGGER.warn("{} domain(s) were still open in {} when the server went down, putting the terrain back",
                    data.snapshots.size(), level.dimension().identifier());
            }
        }
    }

    private static void onChunkSaved(ChunkDataEvent.Save event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        DomainSnapshots data = level.getDataStorage().get(TYPE);
        if (data != null) {
            long chunk = event.getChunk().getPos().pack();
            for (Snapshot s : data.snapshots) {
                if (s.unsavedChunks != null) {
                    s.unsavedChunks.remove(chunk);
                }
            }
        }
    }

    /** Clean shutdown: the final save has flushed the chunks and the level's data is written once more after this. */
    private static void onLevelSaved(LevelEvent.Save event) {
        if (!stopping || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        DomainSnapshots data = level.getDataStorage().get(TYPE);
        if (data != null && data.snapshots.removeIf(s -> s.unsavedChunks != null && s.unsavedChunks.isEmpty())) {
            data.setDirty();
        }
    }

    // ---- one domain -----------------------------------------------------------------------------------------

    private enum State { OPEN, LEFTOVER, SETTLING }

    static final class Snapshot {
        /** Offsets from the origin are packed as three 10 bit numbers. */
        private static final int HALF = 512;

        private static final Codec<Snapshot> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("origin").forGetter(s -> s.origin),
            BlockState.CODEC.listOf().fieldOf("palette").forGetter(s -> s.palette),
            BlockState.CODEC.listOf().fieldOf("placed").forGetter(s -> s.placed),
            Codec.INT_STREAM.fieldOf("offsets").forGetter(s -> s.blocks.keySet().intStream()),
            Codec.INT_STREAM.fieldOf("originals").forGetter(s -> s.blocks.values().intStream())
        ).apply(i, Snapshot::load));

        private final BlockPos origin;
        /** Original states; {@link #blocks} maps a packed offset to an index in here. */
        private final List<BlockState> palette = new ArrayList<>();
        /** Every state the domain placed that is not a {@link DomainBlock} (those are always the domain's). */
        private final List<BlockState> placed = new ArrayList<>();
        private final Int2IntLinkedOpenHashMap blocks = new Int2IntLinkedOpenHashMap();
        private State state = State.OPEN;
        private boolean unwritten;

        private int @Nullable [] recoverOrder;
        private int recoverIndex;
        private int recovered;

        /** SETTLING: chunks not yet serialized with the terrain back in them. */
        private @Nullable LongSet unsavedChunks;
        private @Nullable CompletableFuture<Void> chunkWrites;

        private Snapshot(BlockPos origin) {
            this.origin = origin;
        }

        private static Snapshot load(BlockPos origin, List<BlockState> palette, List<BlockState> placed, IntStream offsets, IntStream originals) {
            Snapshot s = new Snapshot(origin);
            s.palette.addAll(palette);
            s.placed.addAll(placed);
            int[] at = offsets.toArray();
            int[] what = originals.toArray();
            for (int k = 0; k < Math.min(at.length, what.length); k++) {
                if (what[k] >= 0 && what[k] < palette.size()) {
                    s.blocks.put(at[k], what[k]);
                }
            }
            s.state = State.LEFTOVER;
            return s;
        }

        /** Record the original state of a position (the first one counts). False when it is too far away to record. */
        boolean remember(BlockPos pos, BlockState original) {
            int key = key(pos);
            if (key < 0) {
                return false;
            }
            if (!this.blocks.containsKey(key)) {
                int idx = this.palette.indexOf(original);
                if (idx < 0) {
                    idx = this.palette.size();
                    this.palette.add(original);
                }
                this.blocks.put(key, idx);
                this.unwritten = true;
            }
            return true;
        }

        /** Record that the domain places this state. */
        void placing(BlockState state) {
            if (!(state.getBlock() instanceof DomainBlock) && !this.placed.contains(state)) {
                this.placed.add(state);
                this.unwritten = true;
            }
        }

        private boolean knows(BlockPos pos) {
            int key = key(pos);
            return key >= 0 && this.blocks.containsKey(key);
        }

        private int key(BlockPos pos) {
            int x = pos.getX() - this.origin.getX() + HALF;
            int y = pos.getY() - this.origin.getY() + HALF;
            int z = pos.getZ() - this.origin.getZ() + HALF;
            return ((x | y | z) & ~1023) != 0 ? -1 : x | y << 10 | z << 20;
        }

        private BlockPos pos(int key) {
            return this.origin.offset((key & 1023) - HALF, (key >> 10 & 1023) - HALF, (key >> 20 & 1023) - HALF);
        }

        private long chunk(int key) {
            return ChunkPos.pack(pos(key));
        }

        private double reach() {
            return Math.sqrt(this.blocks.keySet().intStream().mapToDouble(k -> pos(k).distSqr(this.origin)).max().orElse(0.0));
        }

        /** Put back up to {@code budget} blocks, loading at most one more chunk per call unless the budget is unlimited. */
        private void recover(ServerLevel level, int budget) {
            if (this.recoverOrder == null) {
                this.recoverOrder = this.blocks.keySet().intStream().boxed()
                    .sorted(Comparator.comparingLong(this::chunk)).mapToInt(Integer::intValue).toArray();
            }
            long chunk = this.recoverIndex < this.recoverOrder.length ? chunk(this.recoverOrder[this.recoverIndex]) : 0L;
            for (int n = 0; n < budget && this.recoverIndex < this.recoverOrder.length; n++) {
                int key = this.recoverOrder[this.recoverIndex];
                if (budget != Integer.MAX_VALUE && chunk(key) != chunk) {
                    return;
                }
                this.recoverIndex++;
                BlockPos p = pos(key);
                BlockState original = this.palette.get(this.blocks.get(key));
                BlockState current = level.getBlockState(p);
                if (current != original && (current.getBlock() instanceof DomainBlock || this.placed.contains(current))) {
                    level.setBlock(p, original, FLAGS);
                    this.recovered++;
                }
            }
            if (this.recoverIndex >= this.recoverOrder.length) {
                JJKFruits.LOGGER.info("Put back {} of {} blocks of a domain at {}", this.recovered, this.blocks.size(), this.origin.toShortString());
                this.recoverOrder = null;
                settle(level);
            }
        }

        private void settle(ServerLevel level) {
            this.state = State.SETTLING;
            this.chunkWrites = null;
            this.unsavedChunks = new LongOpenHashSet();
            for (int key : this.blocks.keySet()) {
                this.unsavedChunks.add(chunk(key));
            }
            for (long c : this.unsavedChunks.toLongArray()) {
                level.getChunk(ChunkPos.getX(c), ChunkPos.getZ(c)).markUnsaved();
            }
        }

        /** Every chunk was serialized after the terrain was put back, and those writes have reached the region files. */
        private boolean settled(ServerLevel level) {
            if (this.unsavedChunks == null || !this.unsavedChunks.isEmpty()) {
                return false;
            }
            if (this.chunkWrites == null) {
                this.chunkWrites = level.getChunkSource().chunkMap.synchronize(false);
            }
            if (!this.chunkWrites.isDone()) {
                return false;
            }
            if (this.chunkWrites.isCompletedExceptionally()) {
                settle(level); // a chunk could not be written: keep the snapshot and wait for the next save
                return false;
            }
            return true;
        }
    }
}
