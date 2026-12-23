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
    /** Fruits other than Gojo/Sukuna that this player ate. */
    public final java.util.EnumSet<Sorcerer> fruits = java.util.EnumSet.noneOf(Sorcerer.class);
    /**
     * Free per-character state, saved and synced. Use namespaced keys: "hakari.jackpot_end", "yuta.copied" ...
     * Use {@link #getVar}/{@link #setVar} (setVar marks the data dirty).
     */
    public final Map<String, Double> vars = new HashMap<>();

    /** HUMAN until the player picks at the start screen; see {@link #path()}. */
    public StartPath startPath = StartPath.UNCHOSEN;
    /**
     * How far each owned power is mastered: 1 = trial done, 2 = mastery, 3 = domain. A power without an entry is fully
     * mastered: that is how powers from before the story update (eaten fruits) keep all their techniques.
     */
    public final Map<Sorcerer, Integer> tiers = new java.util.EnumMap<>(Sorcerer.class);

    private transient boolean dirty;

    public CursedData() {
    }

    private CursedData(boolean gojo, boolean sukuna, float energy, boolean infinity, boolean floating, Map<String, Long> cooldowns,
                       java.util.List<String> fruits, Map<String, Double> vars, String path, Map<String, Integer> tiers) {
        this(gojo, sukuna, energy, infinity, floating, cooldowns);
        for (String f : fruits) {
            try {
                this.fruits.add(Sorcerer.valueOf(f));
            } catch (IllegalArgumentException ignored) {
            }
        }
        this.vars.putAll(vars);
        this.startPath = StartPath.byName(path);
        tiers.forEach((k, v) -> {
            try {
                this.tiers.put(Sorcerer.valueOf(k), v);
            } catch (IllegalArgumentException ignored) {
            }
        });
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
        Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("cooldowns", Map.of()).forGetter(d -> d.cooldowns),
        Codec.STRING.listOf().optionalFieldOf("fruits", java.util.List.of()).forGetter(d -> d.fruits.stream().map(Enum::name).toList()),
        Codec.unboundedMap(Codec.STRING, Codec.DOUBLE).optionalFieldOf("vars", Map.of()).forGetter(d -> d.vars),
        Codec.STRING.optionalFieldOf("path", StartPath.UNCHOSEN.name()).forGetter(d -> d.startPath.name()),
        Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("tiers", Map.of()).forGetter(CursedData::tierNames)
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
            java.util.List<String> fr = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).decode(buf);
            Map<String, Double> vars = ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.DOUBLE).decode(buf);
            String path = ByteBufCodecs.STRING_UTF8.decode(buf);
            Map<String, Integer> tiers = ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT).decode(buf);
            CursedData d = new CursedData(gojo, sukuna, energy, infinity, floating, cds, fr, vars, path, tiers);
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
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).encode(buf, d.fruits.stream().map(Enum::name).toList());
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.DOUBLE).encode(buf, new HashMap<>(d.vars));
            ByteBufCodecs.STRING_UTF8.encode(buf, d.startPath.name());
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT).encode(buf, new HashMap<>(d.tierNames()));
        }
    };

    private Map<String, Integer> tierNames() {
        Map<String, Integer> out = new HashMap<>();
        this.tiers.forEach((k, v) -> out.put(k.name(), v));
        return out;
    }

    /** The chosen path. Anyone who already holds a power (old saves, commands) counts as a sorcerer. */
    public StartPath path() {
        return hasAny() ? StartPath.SORCERER : this.startPath;
    }

    /** Can use cursed energy: chose the sorcerer path, or holds a power. */
    public boolean isSorcerer() {
        return path() == StartPath.SORCERER;
    }

    /** Mastery of an owned power (1-3), 0 when it is not owned. */
    public int tier(Sorcerer s) {
        return has(s) ? this.tiers.getOrDefault(s, Techniques.MAX_TIER) : 0;
    }

    public static CursedData get(Player player) {
        return player.getData(ModAttachments.CURSED.get());
    }

    public boolean has(Sorcerer s) {
        return switch (s) {
            case GOJO -> this.gojo;
            case SUKUNA -> this.sukuna;
            case SHARED -> hasAny();
            default -> this.fruits.contains(s);
        };
    }

    /**
     * Owns this fruit or currently borrows its whole power (see {@link Techniques#addPowerGrant}). Use this for
     * passives and running techniques (Infinity, Float, Six Eyes ...); use {@link #has} for fruit ownership.
     */
    public boolean hasPowers(Sorcerer s) {
        return has(s) || (s != Sorcerer.SHARED && Techniques.powerGranted(this, s));
    }

    /** Sorcerers whose power is lent to this player right now without owning the fruit, in enum order. */
    public java.util.List<Sorcerer> borrowed() {
        java.util.List<Sorcerer> out = new java.util.ArrayList<>();
        for (Sorcerer s : Sorcerer.values()) {
            if (s.isFruit() && !has(s) && Techniques.powerGranted(this, s)) {
                out.add(s);
            }
        }
        return out;
    }

    public boolean hasAny() {
        return this.gojo || this.sukuna || !this.fruits.isEmpty();
    }

    /** Every fruit this player ate (not SHARED), in enum order. */
    public java.util.List<Sorcerer> owned() {
        java.util.List<Sorcerer> out = new java.util.ArrayList<>();
        for (Sorcerer s : Sorcerer.values()) {
            if (s.isFruit() && has(s)) {
                out.add(s);
            }
        }
        return out;
    }

    public double getVar(String key, double fallback) {
        return this.vars.getOrDefault(key, fallback);
    }

    public void setVar(String key, double value) {
        Double old = this.vars.put(key, value);
        if (old == null || old != value) {
            markDirty();
        }
    }

    public void removeVar(String key) {
        if (this.vars.remove(key) != null) {
            markDirty();
        }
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
