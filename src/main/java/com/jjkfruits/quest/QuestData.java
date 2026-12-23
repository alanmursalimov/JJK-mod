package com.jjkfruits.quest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.jjkfruits.registry.ModAttachments;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

/** A player's quests. Saved, kept on death, synced only to that player. Change it through {@link QuestEngine}. */
public final class QuestData {
    /** Running quests: id -> progress per objective. */
    public final Map<String, List<Integer>> active = new HashMap<>();
    public final Set<String> done = new HashSet<>();
    /** Got the guide book already. */
    public boolean bookGiven;

    transient boolean dirty;

    public QuestData() {
    }

    private QuestData(Map<String, List<Integer>> active, List<String> done, boolean bookGiven) {
        active.forEach((k, v) -> this.active.put(k, new ArrayList<>(v)));
        this.done.addAll(done);
        this.bookGiven = bookGiven;
    }

    public static final Codec<QuestData> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.unboundedMap(Codec.STRING, Codec.INT.listOf()).optionalFieldOf("active", Map.of()).forGetter(d -> d.active),
        Codec.STRING.listOf().optionalFieldOf("done", List.of()).forGetter(d -> List.copyOf(d.done)),
        Codec.BOOL.optionalFieldOf("book", false).forGetter(d -> d.bookGiven)
    ).apply(i, QuestData::new));

    public static final StreamCodec<ByteBuf, QuestData> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list())), d -> new HashMap<>(d.active),
        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), d -> List.copyOf(d.done),
        ByteBufCodecs.BOOL, d -> d.bookGiven,
        QuestData::new);

    public static QuestData get(Player player) {
        return player.getData(ModAttachments.QUESTS.get());
    }

    public int progress(Quest q, int objective) {
        List<Integer> p = this.active.get(q.id());
        return p == null || objective >= p.size() ? 0 : p.get(objective);
    }

    public boolean unlocked(Quest q) {
        return this.done.containsAll(q.requires());
    }
}
