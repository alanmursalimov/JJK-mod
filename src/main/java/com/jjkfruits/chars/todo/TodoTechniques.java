package com.jjkfruits.chars.todo;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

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
        // The swap key belongs to Mark: whoever may use Mark (also Yuta after copying it) may swap with the mark.
        Techniques.addGrant((data, t) -> t == MARK_SWAP && (Techniques.canUse(data, MARK)
            || data.hasPowers(Sorcerer.YUTA) && com.jjkfruits.chars.yuta.YutaTechniques.copied(data) == MARK));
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
                TodoClap.dudClap(player);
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
                    TodoClap.dudClap(player);
                    return false;
                }
                target.setGlowingTag(true);
                MARKS.put(player.getUUID(), new Mark(target, now + MARK_TICKS));
                TodoClap.clap(player);
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.todo.marked", target.getDisplayName()).withStyle(ChatFormatting.WHITE));
                return true;
            }
            if (target == null) {
                TodoClap.dudClap(player);
                return false;
            }
            if (target == mark.target()) {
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

    /**
     * Boogie Woogie: Mark. Mark the entity you look at; from then on the swap key trades places with it.
     * Marking another target replaces the mark; using it on nothing (or while crouching) clears the mark.
     */
    public static final Technique MARK = Techniques.register(new Technique("todo_mark", Sorcerer.TODO) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 5.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 0;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            Entity target = player.isShiftKeyDown() ? null : TodoClap.lookTarget(player, REACH);
            if (target == null) {
                if (TodoMark.clear(player.getUUID())) {
                    player.sendOverlayMessage(Component.translatable("message.jjkfruits.todo.mark_cleared").withStyle(ChatFormatting.GRAY));
                } else {
                    TodoClap.dudClap(player);
                }
                return false;
            }
            TodoMark.set(player, target);
            TodoClap.clap(player);
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.todo.mark_set", target.getDisplayName(),
                Component.keybind("key.jjkfruits.todo_swap")).withStyle(ChatFormatting.WHITE));
            return true;
        }
    });

    /** Swap with the marked entity. Not in the cycle: fired by its own key (default N). */
    public static final Technique MARK_SWAP = Techniques.register(new Technique("todo_mark_swap", Sorcerer.TODO) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return 10.0F;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 0;
        }

        @Override
        public boolean inCycle() {
            return false;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            return TodoMark.swap(player);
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
