package com.jjkfruits.world;

import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import com.jjkfruits.JJKFruits;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Which 16x16x16 sections of each site were changed, and since when. Saved with the story dimension. */
public final class SiteDamage extends SavedData {
    static final class Entry {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("since").forGetter(e -> e.since),
            Codec.LONG.listOf().fieldOf("sections").forGetter(e -> List.copyOf(e.sections))
        ).apply(i, (since, sections) -> {
            Entry e = new Entry();
            e.since = since;
            e.sections.addAll(sections);
            return e;
        }));

        /** Game time of the first change after the site was last whole. Means nothing while {@link #sections} is empty. */
        long since;
        /** SectionPos as long. */
        final LinkedHashSet<Long> sections = new LinkedHashSet<>();
        /** Being rebuilt right now (starts over after a restart). */
        boolean rebuilding;
        /** Ticks of this rebuild without any progress. */
        int stuck;
    }

    private static final Codec<SiteDamage> CODEC = Codec.unboundedMap(Codec.STRING, Entry.CODEC).xmap(SiteDamage::new, d -> {
        Map<String, Entry> out = new java.util.HashMap<>();
        d.sites.forEach((s, e) -> out.put(s.name(), e));
        return out;
    });
    private static final SavedDataType<SiteDamage> TYPE = new SavedDataType<>(JJKFruits.id("site_damage"), () -> new SiteDamage(Map.of()), CODEC);

    private final Map<Site, Entry> sites = new EnumMap<>(Site.class);

    private SiteDamage(Map<String, Entry> saved) {
        for (Site s : Site.values()) {
            this.sites.put(s, saved.getOrDefault(s.name(), new Entry()));
        }
    }

    static SiteDamage get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    Entry of(Site site) {
        return this.sites.get(site);
    }

    void changed(Site site, long section, long gameTime) {
        Entry e = of(site);
        if (e.sections.isEmpty()) {
            e.since = gameTime;
        }
        if (e.sections.add(section)) {
            setDirty();
        }
    }
}
