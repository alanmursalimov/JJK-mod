package com.jjkfruits.chars.todo;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** Aoi Todo's techniques. Registration order = cycle order. */
public final class TodoTechniques {
    /** Reach of Boogie Woogie and Swap Others. */
    static final double REACH = 40.0;
    /** Swap Others: the mark lasts 20 seconds. */
    static final long MARK_TICKS = 20 * 20L;

    /** Player UUID -> the entity they marked with Swap Others, and until when (server ticks). */
    private static final Map<UUID, Mark> MARKS = new HashMap<>();

    private record Mark(Entity target, long until) {
    }

    private TodoTechniques() {
    }

    public static void init() {
        // Touching this class registers the techniques (see class statics below).
    }

    /** Boogie Woogie: swap places with whatever you look at. */
    public static final Technique BOOGIE_WOOGIE = Techniques.register(new Technique("todo_boogie_woogie", Sorcerer.TODO) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 60.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 10; // 0.5 s
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            Entity target = TodoClap.lookTarget(player, REACH);
            if (target == null) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.todo.no_target").withStyle(ChatFormatting.GRAY));
                return false;
            }
            if (target.isPassenger() || target.isVehicle() || player.isPassenger() || player.isVehicle()) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.todo.riding").withStyle(ChatFormatting.GRAY));
                return false;
            }
            TodoClap.clap(player);
            TodoClap.swap(player, target);
            return true;
        }
    });

    /** Feint Clap: a clap that makes nearby mobs lose their target for 2 seconds. */
    public static final Technique FEINT_CLAP = Techniques.register(new Technique("todo_feint_clap", Sorcerer.TODO) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 150.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 20 * 8;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            TodoClap.clap(player);
            TodoEvents.confuseMobsTargeting(player);
            ServerLevel level = (ServerLevel) player.level();
            for (ServerPlayer other : level.players()) {
                if (other != player && other.distanceToSqr(player) <= 8.0 * 8.0) {
                    other.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 40, 0, false, false, true));
                }
            }
            FX.ring(level, FX.dust(FX.WHITE, 1.0F), player.position().add(0, 1, 0), 3.0, 30);
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.todo.clap_feint").withStyle(ChatFormatting.WHITE));
            return true;
        }
    });

    /** Swap Others: first use marks what you look at (glowing); the second use swaps the mark with the next target. */
    public static final Technique SWAP_OTHERS = Techniques.register(new Technique("todo_swap_others", Sorcerer.TODO) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 200.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 20;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            ServerLevel level = (ServerLevel) player.level();
            long now = level.getServer().getTickCount();
            Mark mark = MARKS.get(player.getUUID());
            if (mark != null && (now >= mark.until() || !mark.target().isAlive() || mark.target().level() != level)) {
                clearMark(player.getUUID());
                mark = null;
            }
            Entity target = TodoClap.lookTarget(player, REACH);
            if (mark == null) {
                if (target == null) {
                    player.sendOverlayMessage(Component.translatable("message.jjkfruits.todo.no_target").withStyle(ChatFormatting.GRAY));
                    return false;
                }
                target.setGlowingTag(true);
                MARKS.put(player.getUUID(), new Mark(target, now + MARK_TICKS));
                TodoClap.clap(player);
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.todo.marked", target.getDisplayName()).withStyle(ChatFormatting.WHITE));
                return true;
            }
            if (target == null || target == mark.target()) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.todo.swap_same").withStyle(ChatFormatting.GRAY));
                return false;
            }
            if (target.level() != level || target.isPassenger() || target.isVehicle() || mark.target().isPassenger() || mark.target().isVehicle()) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.todo.swap_far").withStyle(ChatFormatting.GRAY));
                return false;
            }
            clearMark(player.getUUID());
            TodoClap.clap(player);
            TodoClap.swap(mark.target(), target);
            return true;
        }
    });

    private static void clearMark(UUID player) {
        Mark old = MARKS.remove(player);
        if (old != null) {
            old.target().setGlowingTag(false);
        }
    }

    /** Ends every mark that ran out (called every server tick). */
    static void expireMarks(long now) {
        MARKS.entrySet().removeIf(e -> {
            if (now >= e.getValue().until() || !e.getValue().target().isAlive()) {
                e.getValue().target().setGlowingTag(false);
                return true;
            }
            return false;
        });
    }
}
