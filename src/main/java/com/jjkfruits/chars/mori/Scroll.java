package com.jjkfruits.chars.mori;

import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.curse.CurseBase;
import com.jjkfruits.curse.CurseGrade;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

/** One sealed curse. While it is out, the living curse is only linked in memory: the scroll itself never leaves the list. */
public final class Scroll {
    static final Codec<Scroll> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.INT.fieldOf("id").forGetter(s -> s.id),
        Identifier.CODEC.fieldOf("curse").forGetter(s -> s.curse),
        Codec.STRING.fieldOf("grade").forGetter(s -> s.grade.name()),
        Codec.FLOAT.fieldOf("health").forGetter(s -> s.health),
        Codec.FLOAT.fieldOf("max_health").forGetter(s -> s.maxHealth)
    ).apply(i, (id, curse, grade, health, max) -> new Scroll(id, curse, CurseGrade.valueOf(grade), health, max)));

    static final StreamCodec<ByteBuf, Scroll> STREAM_CODEC = StreamCodec.of((buf, s) -> {
        ByteBufCodecs.VAR_INT.encode(buf, s.id);
        Identifier.STREAM_CODEC.encode(buf, s.curse);
        ByteBufCodecs.VAR_INT.encode(buf, s.grade.ordinal());
        buf.writeFloat(s.health);
        buf.writeFloat(s.maxHealth);
        buf.writeBoolean(s.isOut());
    }, buf -> {
        Scroll s = new Scroll(ByteBufCodecs.VAR_INT.decode(buf), Identifier.STREAM_CODEC.decode(buf),
            CurseGrade.values()[ByteBufCodecs.VAR_INT.decode(buf)], buf.readFloat(), buf.readFloat());
        s.shownOut = buf.readBoolean();
        return s;
    });

    /** Unique among this player's scrolls, never reused. */
    public final int id;
    /** Entity type. Kept as a name, so that one unknown curse can't make the whole archive unreadable. */
    public final Identifier curse;
    public final CurseGrade grade;
    public final float maxHealth;
    public float health;
    /** Server: the curse while it is out. */
    @Nullable CurseBase body;
    /** Client: what the server said. */
    private boolean shownOut;

    Scroll(int id, Identifier curse, CurseGrade grade, float health, float maxHealth) {
        this.id = id;
        this.curse = curse;
        this.grade = grade;
        this.health = health;
        this.maxHealth = maxHealth;
    }

    public boolean isOut() {
        return this.body != null || this.shownOut;
    }

    public Optional<EntityType<?>> type() {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(this.curse);
    }

    public Component name() {
        return type().map(EntityType::getDescription).orElseGet(() -> Component.literal(this.curse.getPath()));
    }
}
