package com.jjkfruits.core;

import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** World record of who holds each power, and who is in the trial for one right now. (Id kept from the fruit days.) */
public final class FruitRegistry extends SavedData {
    /** Per power: who holds it and who is taking its trial right now. */
    public static final class Entry {
        @Nullable UUID owner;
        @Nullable UUID reserved;

        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(e -> Optional.ofNullable(e.owner)),
            UUIDUtil.CODEC.optionalFieldOf("reserved").forGetter(e -> Optional.ofNullable(e.reserved))
        ).apply(i, (owner, reserved) -> {
            Entry e = new Entry();
            e.owner = owner.orElse(null);
            // reserved is not restored: no trial survives a restart
            return e;
        }));
    }

    public static final Codec<FruitRegistry> CODEC = RecordCodecBuilder.create(i -> i.group(
        Entry.CODEC.optionalFieldOf("gojo", new Entry()).forGetter(r -> r.entry(Sorcerer.GOJO)),
        Entry.CODEC.optionalFieldOf("sukuna", new Entry()).forGetter(r -> r.entry(Sorcerer.SUKUNA)),
        Codec.unboundedMap(Codec.STRING, Entry.CODEC).optionalFieldOf("others", java.util.Map.of()).forGetter(r -> {
            java.util.Map<String, Entry> out = new java.util.HashMap<>();
            r.entries.forEach((k, v) -> {
                if (k != Sorcerer.GOJO && k != Sorcerer.SUKUNA) {
                    out.put(k.name(), v);
                }
            });
            return out;
        })
    ).apply(i, FruitRegistry::new));

    public static final SavedDataType<FruitRegistry> TYPE = new SavedDataType<>(JJKFruits.id("fruits"), FruitRegistry::new, CODEC);

    private final java.util.Map<Sorcerer, Entry> entries = new java.util.EnumMap<>(Sorcerer.class);

    public FruitRegistry() {
    }

    private FruitRegistry(Entry gojo, Entry sukuna, java.util.Map<String, Entry> others) {
        this.entries.put(Sorcerer.GOJO, gojo);
        this.entries.put(Sorcerer.SUKUNA, sukuna);
        others.forEach((k, v) -> {
            try {
                this.entries.put(Sorcerer.valueOf(k), v);
            } catch (IllegalArgumentException ignored) {
            }
        });
    }

    public static FruitRegistry get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    private Entry entry(Sorcerer s) {
        return this.entries.computeIfAbsent(s, k -> new Entry());
    }

    public @Nullable UUID owner(Sorcerer s) {
        return entry(s).owner;
    }

    /** Somebody already owns this power, or is in its trial, and it is not this player. */
    public boolean takenByOther(Sorcerer s, UUID player) {
        Entry e = entry(s);
        return e.owner != null && !e.owner.equals(player) || e.reserved != null && !e.reserved.equals(player);
    }

    /** The power is held by someone or in a trial. */
    public boolean claimed(Sorcerer s) {
        Entry e = entry(s);
        return e.owner != null || e.reserved != null;
    }

    public void setOwner(Sorcerer s, @Nullable UUID player) {
        Entry e = entry(s);
        e.owner = player;
        e.reserved = null;
        setDirty();
    }

    /** This player's trial ended without a win. Someone else's reservation stays. */
    public void release(Sorcerer s, UUID player) {
        if (player.equals(entry(s).reserved)) {
            reserve(s, null);
        }
    }

    /** A trial for this power started (player), or ended without a winner (null). */
    public void reserve(Sorcerer s, @Nullable UUID player) {
        Entry e = entry(s);
        e.reserved = player;
        setDirty();
    }
}
