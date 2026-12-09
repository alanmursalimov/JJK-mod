package com.jjkfruits.chars.toji;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Keeps Toji's two weapons unique. Every summoned weapon is stamped with its owner and a serial number; the owner's
 * current serial lives in his cursed data. A stack with an older serial is a stale copy and is removed wherever it is
 * seen (inventories every second, dropped items, the Weapon Worm, the ender chest). A Toji holding two stacks of the
 * same weapon keeps one. Summoning first looks for the existing weapon (inventory, Weapon Worm) and moves that one
 * to the hand; only when it is gone (lost in a chest, dropped far away, ...) is a fresh one made, which makes every
 * older copy stale.
 */
final class TojiWeapons {
    private static final String OWNER = "jjkfruits_owner";
    private static final String SERIAL = "jjkfruits_serial";

    enum Kind {
        SPEAR("toji.spear_serial", () -> TojiContent.INVERTED_SPEAR.get()),
        CLOUD("toji.cloud_serial", () -> TojiContent.PLAYFUL_CLOUD.get());

        final String var;
        private final Supplier<Item> item;

        Kind(String var, Supplier<Item> item) {
            this.var = var;
            this.item = item;
        }

        Item item() {
            return this.item.get();
        }
    }

    private TojiWeapons() {
    }

    static @Nullable Kind kindOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        for (Kind k : Kind.values()) {
            if (stack.is(k.item())) {
                return k;
            }
        }
        return null;
    }

    private static @Nullable UUID ownerOf(ItemStack stack) {
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) {
            return null;
        }
        String s = cd.copyTag().getStringOr(OWNER, "");
        try {
            return s.isEmpty() ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static int serialOf(ItemStack stack) {
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd == null ? -1 : cd.copyTag().getIntOr(SERIAL, -1);
    }

    private static void stamp(ItemStack stack, UUID owner, int serial) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putString(OWNER, owner.toString());
            tag.putInt(SERIAL, serial);
        });
    }

    /** A new serial for this player's weapon of this kind (every older copy becomes stale). */
    private static int bump(ServerPlayer player, Kind kind) {
        CursedData data = CursedData.get(player);
        int serial = (int) data.getVar(kind.var, 0.0) + 1;
        data.setVar(kind.var, serial);
        return serial;
    }

    /** A weapon stamped for somebody who is online and has made a newer one since. */
    static boolean isStale(MinecraftServer server, ItemStack stack) {
        Kind kind = kindOf(stack);
        UUID owner = kind == null ? null : ownerOf(stack);
        if (owner == null) {
            return false;
        }
        ServerPlayer p = server.getPlayerList().getPlayer(owner);
        return p != null && serialOf(stack) < (int) CursedData.get(p).getVar(kind.var, 0.0);
    }

    /** Containers to scan for a player's weapons: inventory (with offhand), ender chest and, for Toji, the Weapon Worm. */
    private static List<Container> containers(ServerPlayer player, boolean toji) {
        List<Container> out = new ArrayList<>();
        out.add(player.getInventory());
        out.add(player.getEnderChestInventory());
        if (toji) {
            out.add(player.getData(TojiContent.WORM.get()));
        }
        return out;
    }

    /**
     * Removes stale copies from everyone's inventories and, for a Toji, extra copies of his own weapons (he keeps
     * one per kind) and unstamped ones (adopted when he has no other, else removed). Called every second per player.
     */
    static void reconcile(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        boolean toji = CursedData.get(player).has(Sorcerer.TOJI);
        List<Container> containers = containers(player, toji);
        for (Container c : containers) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack st = c.getItem(i);
                if (kindOf(st) != null && isStale(server, st)) {
                    c.setItem(i, ItemStack.EMPTY);
                }
            }
        }
        if (!toji) {
            return;
        }
        for (Kind kind : Kind.values()) {
            boolean kept = false;
            Container keptIn = null;
            int keptAt = -1;
            // First pass: the stamped weapon that belongs to him.
            for (Container c : containers) {
                for (int i = 0; i < c.getContainerSize(); i++) {
                    ItemStack st = c.getItem(i);
                    if (!st.is(kind.item())) {
                        continue;
                    }
                    boolean mine = player.getUUID().equals(ownerOf(st));
                    if (mine && !kept) {
                        kept = true;
                        keptIn = c;
                        keptAt = i;
                        if (st.getCount() > 1) {
                            st.setCount(1);
                        }
                    } else if (mine) {
                        c.setItem(i, ItemStack.EMPTY);
                    }
                }
            }
            // Second pass: unstamped copies (creative, /give). One is adopted when he has none; the rest are removed.
            for (Container c : containers) {
                for (int i = 0; i < c.getContainerSize(); i++) {
                    ItemStack st = c.getItem(i);
                    if (!st.is(kind.item()) || ownerOf(st) != null) {
                        continue;
                    }
                    if (!kept) {
                        kept = true;
                        keptIn = c;
                        keptAt = i;
                        st.setCount(1);
                        stamp(st, player.getUUID(), Math.max(1, (int) CursedData.get(player).getVar(kind.var, 0.0)));
                        if (CursedData.get(player).getVar(kind.var, 0.0) < 1) {
                            CursedData.get(player).setVar(kind.var, 1.0);
                        }
                    } else {
                        c.setItem(i, ItemStack.EMPTY);
                    }
                }
            }
            if (keptIn != null) {
                keptIn.setChanged();
            }
        }
    }

    /**
     * Toji's weapon technique. Holding the weapon: stow it (Weapon Worm first, else inventory). Otherwise the one he
     * already has (inventory or Weapon Worm) goes to the main hand; only when he has none is a fresh one made.
     * Whatever was in the hand moves to the inventory (or drops when full).
     */
    static void summon(ServerPlayer player, Kind kind) {
        reconcile(player);
        ItemStack held = player.getMainHandItem();
        if (held.is(kind.item())) {
            ItemStack stow = held.copy();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            ItemStack rest = player.getData(TojiContent.WORM.get()).addItem(stow);
            if (!rest.isEmpty() && !player.getInventory().add(rest)) {
                player.drop(rest, false);
            }
            return;
        }
        ItemStack weapon = takeExisting(player, kind);
        if (weapon.isEmpty()) {
            weapon = new ItemStack(kind.item());
            stamp(weapon, player.getUUID(), bump(player, kind));
        }
        ItemStack previous = held.copy();
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        if (!previous.isEmpty() && !player.getInventory().add(previous)) {
            player.drop(previous, false);
        }
    }

    private static ItemStack takeExisting(ServerPlayer player, Kind kind) {
        Container inv = player.getInventory();
        TojiContent.WeaponWorm worm = player.getData(TojiContent.WORM.get());
        for (Container c : new Container[] {inv, worm}) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack st = c.getItem(i);
                if (st.is(kind.item()) && player.getUUID().equals(ownerOf(st))) {
                    ItemStack out = st.copy();
                    c.setItem(i, ItemStack.EMPTY);
                    out.setCount(1);
                    return out;
                }
            }
        }
        return ItemStack.EMPTY;
    }
}
