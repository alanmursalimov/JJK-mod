package com.jjkfruits.chars.hakari;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.util.FX;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A pachinko / slot machine of Idle Death Gamble: a tall red and gold cabinet with a "BINGO" topper, three reels,
 * chasing lamps and a side lever. The domain spawns two lines of them beside Hakari, rushes them in and always turns
 * them to face him; their reels show the domain's roll. Purely visual: no collision, cannot be hurt, never saved, and
 * gone when its domain closes.
 */
public class BingoMachine extends Entity {
    public static final int IDLE = 0;
    /** Reels running (the reel bits in {@link #DATA_REELS} say which ones still spin). */
    public static final int SPIN = 1;
    public static final int JACKPOT = 2;
    public static final int MISS = 3;

    /** Packed: reel 0..2 value (1..7, 3 bits each), then 3 "still spinning" bits. */
    private static final EntityDataAccessor<Integer> DATA_REELS = SynchedEntityData.defineId(BingoMachine.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(BingoMachine.class, EntityDataSerializers.INT);

    /** Server only: the domain this machine belongs to (null after a reload: it removes itself). */
    @Nullable
    IdleDeathGamble domain;

    // ---- client animation ----
    /** Lever: 0 up, 1 pulled all the way down. */
    public float lever;
    public float leverO;
    private int lastSpinBits;
    private int pullTicks = -1;

    public BingoMachine(EntityType<? extends BingoMachine> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_REELS, pack(7, 7, 7, 0));
        builder.define(DATA_PHASE, IDLE);
    }

    static int pack(int a, int b, int c, int spinBits) {
        return (a & 7) | (b & 7) << 3 | (c & 7) << 6 | (spinBits & 7) << 9;
    }

    /** Server: show these reel values; {@code spinBits} bit i set = reel i still spinning. */
    void setReels(int a, int b, int c, int spinBits) {
        this.entityData.set(DATA_REELS, pack(a, b, c, spinBits));
    }

    public int reel(int i) {
        return this.entityData.get(DATA_REELS) >> (3 * i) & 7;
    }

    public int spinBits() {
        return this.entityData.get(DATA_REELS) >> 9 & 7;
    }

    public int getPhase() {
        return this.entityData.get(DATA_PHASE);
    }

    void setPhase(int phase) {
        this.entityData.set(DATA_PHASE, phase);
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (level() instanceof ServerLevel level) {
            if (this.domain == null || this.domain.isClosed()) {
                vanish();
                return;
            }
            // bulbs sparkling on top of the cabinet
            if (this.tickCount % 3 == 0) {
                int phase = getPhase();
                if (phase != MISS) {
                    int col = switch (this.random.nextInt(3)) {
                        case 0 -> 0xFFD94A;
                        case 1 -> 0xFF4FB8;
                        default -> 0x7CF0A0;
                    };
                    FX.point(level, FX.dust(col, phase == JACKPOT ? 1.6F : 1.0F),
                        position().add((this.random.nextDouble() - 0.5) * 1.6, 3.4 + this.random.nextDouble() * 0.5, (this.random.nextDouble() - 0.5) * 1.6));
                }
            }
        } else {
            clientAnimTick();
        }
    }

    private void clientAnimTick() {
        this.leverO = this.lever;
        int bits = spinBits();
        if (bits != 0 && this.lastSpinBits == 0) {
            this.pullTicks = 0; // a new spin: the lever gets yanked
        }
        this.lastSpinBits = bits;
        float want = 0.0F;
        if (this.pullTicks >= 0) {
            this.pullTicks++;
            want = this.pullTicks < 4 ? 1.0F : 0.0F;
            if (this.pullTicks > 14) {
                this.pullTicks = -1;
            }
        }
        this.lever += (want - this.lever) * (want > this.lever ? 0.7F : 0.25F);
        this.lever = Mth.clamp(this.lever, 0.0F, 1.0F);
    }

    /** Gone in a puff of gold coins. */
    void vanish() {
        if (level() instanceof ServerLevel level && !isRemoved()) {
            Vec3 c = position().add(0, 1.6, 0);
            FX.burst(level, FX.dust(0xFFD94A, 1.6F), c, 30, 0.8, 0.08);
            FX.burst(level, ParticleTypes.POOF, c, 10, 0.6, 0.03);
        }
        discard();
    }

    // ---- untouchable -------------------------------------------------------------------------------------------

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    protected boolean couldAcceptPassenger() {
        return false;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    public void push(Entity entity) {
    }
}
