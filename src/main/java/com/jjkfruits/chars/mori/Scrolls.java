package com.jjkfruits.chars.mori;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.curse.Bond;
import com.jjkfruits.curse.CurseBase;
import com.jjkfruits.registry.ModAttachments;
import com.jjkfruits.util.FX;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * A player's sealed curses (attachment: saved, kept on death, shown to the player only). A curse that is out stays in
 * the list and its health is written down every tick, so a relog, death or crash can neither lose nor double it.
 */
public final class Scrolls {
    public static final int MAX = 12;
    public static final int MAX_OUT = 4;
    /** On paper a curse mends from nothing to full in this many seconds. */
    private static final float MEND_SECONDS = 180.0F;

    public static final Codec<Scrolls> CODEC = RecordCodecBuilder.create(i -> i.group(
        Scroll.CODEC.listOf().optionalFieldOf("scrolls", List.of()).forGetter(s -> s.list),
        Codec.INT.optionalFieldOf("selected", 0).forGetter(s -> s.selected),
        Codec.INT.optionalFieldOf("next", 1).forGetter(s -> s.next)
    ).apply(i, Scrolls::new));

    public static final StreamCodec<ByteBuf, Scrolls> STREAM_CODEC = StreamCodec.composite(
        Scroll.STREAM_CODEC.apply(ByteBufCodecs.list()), s -> s.list,
        ByteBufCodecs.VAR_INT, s -> s.selected,
        ByteBufCodecs.VAR_INT, s -> s.next,
        Scrolls::new);

    public final List<Scroll> list;
    /** Id of the scroll that is released next. */
    public int selected;
    private int next;
    private boolean dirty;

    public Scrolls() {
        this(List.of(), 0, 1);
    }

    private Scrolls(List<Scroll> list, int selected, int next) {
        this.list = new ArrayList<>(list);
        this.selected = selected;
        this.next = next;
    }

    public static Scrolls get(Player player) {
        return player.getData(ModAttachments.SCROLLS.get());
    }

    public @Nullable Scroll byId(int id) {
        for (Scroll s : this.list) {
            if (s.id == id) {
                return s;
            }
        }
        return null;
    }

    public int out() {
        return (int) this.list.stream().filter(Scroll::isOut).count();
    }

    /** Scrolls whose curse is on the paper, weakest first. */
    public List<Scroll> stored() {
        return this.list.stream().filter(s -> !s.isOut()).sorted(Comparator.<Scroll>comparingInt(s -> s.grade.ordinal()).thenComparing(s -> s.maxHealth)).toList();
    }

    /** What the release technique calls: the selected scroll, or the next one in the archive that is not out. */
    public @Nullable Scroll nextToRelease() {
        int from = Math.max(0, this.list.indexOf(byId(this.selected)));
        for (int i = 0; i < this.list.size(); i++) {
            Scroll s = this.list.get((from + i) % this.list.size());
            if (!s.isOut()) {
                return s;
            }
        }
        return null;
    }

    // --- Server ------------------------------------------------------------------------------------------------------

    void add(ServerPlayer player, CurseBase curse) {
        Scroll s = new Scroll(this.next++, BuiltInRegistries.ENTITY_TYPE.getKey(curse.getType()), curse.grade(), curse.getHealth(), curse.getMaxHealth());
        this.list.add(s);
        if (byId(this.selected) == null) {
            this.selected = s.id;
        }
        sync(player);
    }

    void select(ServerPlayer player, int id) {
        if (byId(id) != null) {
            this.selected = id;
            sync(player);
        }
    }

    boolean release(ServerPlayer player, Scroll s) {
        ServerLevel level = player.level();
        if (s.isOut() || !(s.type().map(t -> t.create(level, EntitySpawnReason.MOB_SUMMONED)).orElse(null) instanceof CurseBase curse)) {
            return false;
        }
        Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
        Vec3 at = Bond.beside(curse, player, look);
        curse.snapTo(at.x, at.y, at.z, player.getYRot(), 0.0F);
        curse.setYHeadRot(player.getYRot());
        curse.setYBodyRot(player.getYRot());
        curse.setHealth(Math.max(1.0F, s.health));
        curse.bindTo(player);
        if (!level.addFreshEntity(curse)) {
            return false;
        }
        s.body = curse;
        InkFxPayload.send(level, InkFxPayload.Kind.RELEASE, curse, player, at, look.reverse(), List.of(s.curse));
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.4F, 0.6F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SQUID_SQUIRT, SoundSource.PLAYERS, 1.0F, 0.6F);
        Scroll after = nextToRelease();
        if (after != null) {
            this.selected = after.id;
        }
        sync(player);
        return true;
    }

    void recall(ServerPlayer player, Scroll s) {
        CurseBase curse = s.body;
        if (curse == null || curse.isDeadOrDying()) {
            return; // the next tick tears the scroll
        }
        s.health = curse.getHealth();
        s.body = null;
        if (!curse.isRemoved() && curse.level() instanceof ServerLevel level) {
            Vec3 at = curse.position();
            InkFxPayload.send(level, InkFxPayload.Kind.RECALL, curse, player, at, player.position().subtract(at).horizontal().normalize(), List.of(s.curse));
            level.playSound(null, at.x, at.y, at.z, SoundEvents.INK_SAC_USE, SoundSource.PLAYERS, 1.0F, 0.7F);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.BOOK_PUT, SoundSource.PLAYERS, 1.0F, 0.8F);
            curse.discard();
        }
        sync(player);
    }

    void recallAll(ServerPlayer player) {
        for (Scroll s : this.list) {
            recall(player, s);
        }
        tick(player); // whatever died in this very tick must not be saved
    }

    void remove(ServerPlayer player, Scroll s) {
        recall(player, s);
        this.list.remove(s);
        sync(player);
    }

    /** The power is gone: every curse with it. */
    public static void clear(ServerPlayer player) {
        Scrolls scrolls = get(player);
        scrolls.recallAll(player);
        scrolls.list.clear();
        scrolls.sync(player);
    }

    void tick(ServerPlayer player) {
        for (Scroll s : List.copyOf(this.list)) {
            if (s.body == null) {
                if (s.health < s.maxHealth && player.tickCount % 20 == 0) {
                    s.health = Math.min(s.maxHealth, s.health + s.maxHealth / MEND_SECONDS);
                    this.dirty = true;
                }
            } else if (s.body.isDeadOrDying()) {
                this.list.remove(s);
                this.dirty = true;
                FX.burst(player.level(), new ItemParticleOption(ParticleTypes.ITEM, Items.PAPER), s.body.position().add(0, s.body.getBbHeight() * 0.6, 0), 24, 0.35, 0.12);
                player.sendSystemMessage(Component.translatable("message.jjkfruits.mori.torn", s.name()).withStyle(ChatFormatting.GRAY));
                player.level().playSound(null, player.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 1.0F, 0.6F);
            } else if (s.body.isRemoved()) {
                s.body = null; // its chunk was unloaded or something else took it away: back to the paper
                this.dirty = true;
            } else if (s.body.level() == player.level() && !player.level().isPositionEntityTicking(s.body.blockPosition())) {
                recall(player, s); // left behind on a long journey
            } else if (s.health != s.body.getHealth()) {
                s.health = s.body.getHealth();
                this.dirty = true;
            }
        }
        if (this.dirty && player.tickCount % 10 == 0) {
            sync(player);
        }
    }

    private void sync(ServerPlayer player) {
        this.dirty = false;
        player.syncData(ModAttachments.SCROLLS.get());
    }
}
