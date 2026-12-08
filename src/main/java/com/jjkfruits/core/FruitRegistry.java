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

/**
 * World record that makes each fruit unique: one owner per power, and at most one valid fruit of each kind in the
 * world. The valid copy carries a secret token; any other copy (including one made with /give) crumbles to dust.
 */
public final class FruitRegistry extends SavedData {
    /** Per fruit: who owns the power, who is taking its trial right now, and the serial of the one valid copy (0 = none). */
    public static final class Entry {
        @Nullable UUID owner;
        @Nullable UUID reserved;
        /** Secret random token of the one valid copy (0 = no copy exists). A fruit from /give has none. */
        long serial;
        /** Token of the last copy made, so a copy that was only thought lost can become valid again. */
        long lastSerial;

        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(e -> Optional.ofNullable(e.owner)),
            UUIDUtil.CODEC.optionalFieldOf("reserved").forGetter(e -> Optional.ofNullable(e.reserved)),
            Codec.LONG.optionalFieldOf("token", 0L).forGetter(e -> e.serial),
            Codec.LONG.optionalFieldOf("last_token", 0L).forGetter(e -> e.lastSerial)
        ).apply(i, (owner, reserved, serial, last) -> {
            Entry e = new Entry();
            e.owner = owner.orElse(null);
            e.reserved = reserved.orElse(null);
            e.serial = serial;
            e.lastSerial = last;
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

    /** The power is claimed (owned or in a trial): no fruit of this kind may exist. */
    public boolean claimed(Sorcerer s) {
        Entry e = entry(s);
        return e.owner != null || e.reserved != null;
    }

    public void setOwner(Sorcerer s, @Nullable UUID player) {
        Entry e = entry(s);
        e.owner = player;
        e.reserved = null;
        e.serial = 0;
        setDirty();
    }

    /** The fruit was eaten and its trial started: no copy exists while the trial runs. */
    public void reserve(Sorcerer s, @Nullable UUID player) {
        Entry e = entry(s);
        e.reserved = player;
        e.serial = 0;
        setDirty();
    }

    public long serial(Sorcerer s) {
        return entry(s).serial;
    }

    /** Make a new copy the valid one. Returns its secret token. */
    public long issue(Sorcerer s) {
        Entry e = entry(s);
        long token = 0;
        while (token == 0) {
            token = new java.security.SecureRandom().nextLong();
        }
        e.serial = token;
        e.lastSerial = token;
        setDirty();
        return token;
    }

    /** A copy with an old serial turns up again while no other copy is valid (it was only thought lost): it is valid again. */
    public boolean adopt(Sorcerer s, long serial) {
        Entry e = entry(s);
        if (serial == 0 || e.serial != 0 || serial != e.lastSerial) {
            return false;
        }
        e.serial = serial;
        setDirty();
        return true;
    }

    /** The valid copy is gone for good (burnt, despawned, fell out of the world): a new one may appear. */
    public void lose(Sorcerer s, long serial) {
        Entry e = entry(s);
        if (serial != 0 && e.serial == serial) {
            e.serial = 0;
            setDirty();
        }
    }
}
