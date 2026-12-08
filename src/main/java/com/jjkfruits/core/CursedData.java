package com.jjkfruits.core;

import java.util.HashMap;
import java.util.Map;

import com.jjkfruits.registry.ModAttachments;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

/**
 * Per-player cursed state: which fruits were eaten, cursed energy, toggles and cooldowns.
 * Stored as a NeoForge data attachment (saved, kept on death, synced to every client).
 * Mutate it on the server, then call {@link #markDirty()}; {@link CursedEvents} syncs dirty data every few ticks.
 */
public final class CursedData {
    public static final float BASE_MAX_ENERGY = 5000.0F;

    public boolean gojo;
    public boolean sukuna;
    public float energy = BASE_MAX_ENERGY;
    /** Gojo: Infinity toggle. */
    public boolean infinity;
    /** Gojo: floating (flight) toggle. */
    public boolean floating;
    /** Gojo: a steerable Blue is out (not saved: Blue ends when the player leaves). */
    public boolean blueActive;
    /** technique id -> game time when the cooldown ends. */
    public final Map<String, Long> cooldowns = new HashMap<>();

    private transient boolean dirty;

    public CursedData() {
    }

    private CursedData(boolean gojo, boolean sukuna, float energy, boolean infinity, boolean floating, Map<String, Long> cooldowns) {
        this.gojo = gojo;
        this.sukuna = sukuna;
        this.energy = energy;
        this.infinity = infinity;
        this.floating = floating;
        this.cooldowns.putAll(cooldowns);
    }

    public static final Codec<CursedData> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.BOOL.optionalFieldOf("gojo", false).forGetter(d -> d.gojo),
        Codec.BOOL.optionalFieldOf("sukuna", false).forGetter(d -> d.sukuna),
        Codec.FLOAT.optionalFieldOf("energy", BASE_MAX_ENERGY).forGetter(d -> d.energy),
        Codec.BOOL.optionalFieldOf("infinity", false).forGetter(d -> d.infinity),
        Codec.BOOL.optionalFieldOf("floating", false).forGetter(d -> d.floating),
        Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("cooldowns", Map.of()).forGetter(d -> d.cooldowns)
    ).apply(i, CursedData::new));

    public static final StreamCodec<ByteBuf, CursedData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public CursedData decode(ByteBuf buf) {
            boolean gojo = buf.readBoolean();
            boolean sukuna = buf.readBoolean();
            float energy = buf.readFloat();
            boolean infinity = buf.readBoolean();
            boolean floating = buf.readBoolean();
            boolean blue = buf.readBoolean();
            Map<String, Long> cds = ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_LONG).decode(buf);
            CursedData d = new CursedData(gojo, sukuna, energy, infinity, floating, cds);
            d.blueActive = blue;
            return d;
        }

        @Override
        public void encode(ByteBuf buf, CursedData d) {
            buf.writeBoolean(d.gojo);
            buf.writeBoolean(d.sukuna);
            buf.writeFloat(d.energy);
            buf.writeBoolean(d.infinity);
            buf.writeBoolean(d.floating);
            buf.writeBoolean(d.blueActive);
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_LONG).encode(buf, new HashMap<>(d.cooldowns));
        }
    };

    public static CursedData get(Player player) {
        return player.getData(ModAttachments.CURSED.get());
    }

    public boolean has(Sorcerer s) {
        return switch (s) {
            case GOJO -> this.gojo;
            case SUKUNA -> this.sukuna;
            case SHARED -> this.gojo || this.sukuna;
        };
    }

    public boolean hasAny() {
        return this.gojo || this.sukuna;
    }

    /** Maximum cursed energy (5000). */
    public float maxEnergy() {
        return BASE_MAX_ENERGY;
    }

    public long cooldownEnd(String id) {
        return this.cooldowns.getOrDefault(id, 0L);
    }

    public boolean onCooldown(String id, long gameTime) {
        return cooldownEnd(id) > gameTime;
    }

    public void setCooldown(String id, long gameTime, int ticks) {
        if (ticks > 0) {
            this.cooldowns.put(id, gameTime + ticks);
            markDirty();
        }
    }

    public boolean trySpend(float amount) {
        if (this.energy + 0.001F < amount) {
            return false;
        }
        this.energy -= amount;
        markDirty();
        return true;
    }

    public void addEnergy(float amount) {
        float before = this.energy;
        this.energy = Math.max(0.0F, Math.min(maxEnergy(), this.energy + amount));
        if (before != this.energy) {
            markDirty();
        }
    }

    public void markDirty() {
        this.dirty = true;
    }

    public boolean consumeDirty() {
        boolean d = this.dirty;
        this.dirty = false;
        return d;
    }
}
