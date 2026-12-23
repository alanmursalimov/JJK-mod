package com.jjkfruits.client;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * Client-side selection: which character (fruit) is active and which of its techniques is selected.
 * G/H cycle only inside the selected character (plus the shared techniques at the end); the character is chosen
 * with the ring (long-press of the use key). Everything here is remembered on the client and auto-fixed when the
 * player loses a fruit or a borrowed power ends.
 */
public final class CharacterSelection {
    private static @Nullable Sorcerer selected;
    private static @Nullable String selectedTechnique;
    /** Last technique used per character, so switching back restores it. */
    private static final Map<Sorcerer, String> LAST = new EnumMap<>(Sorcerer.class);

    private CharacterSelection() {
    }

    /** Owned characters and borrowed powers (Hakari's jackpot ...), in enum order. */
    public static List<Sorcerer> members(CursedData data) {
        List<Sorcerer> out = new ArrayList<>();
        for (Sorcerer s : Sorcerer.values()) {
            if (s.isFruit() && data.hasPowers(s)) {
                out.add(s);
            }
        }
        return out;
    }

    public static boolean isBorrowed(CursedData data, Sorcerer s) {
        return !data.has(s);
    }

    /** The selected character, fixed up if it is no longer available. Null when the player has no powers. */
    public static @Nullable Sorcerer current(CursedData data) {
        List<Sorcerer> members = members(data);
        if (selected == null ? !members.isEmpty() : !members.contains(selected)) {
            selected = members.isEmpty() ? null : members.get(0);
            selectedTechnique = selected == null ? null : LAST.get(selected);
        }
        return selected;
    }

    public static void select(CursedData data, Sorcerer s) {
        Sorcerer old = current(data);
        if (old != null && selectedTechnique != null) {
            LAST.put(old, selectedTechnique);
        }
        selected = s;
        selectedTechnique = LAST.get(s);
    }

    /**
     * The techniques G/H cycle through for a character: its own, then temporarily lent single techniques whose owner
     * is not in the ring (Hakari's Fuga), then the shared ones (Reverse Cursed Technique, Cursed Energy Infusion).
     */
    public static List<Technique> techniques(CursedData data, @Nullable Sorcerer character) {
        List<Technique> all = Techniques.cycleFor(data);
        List<Sorcerer> members = members(data);
        List<Technique> own = new ArrayList<>();
        List<Technique> lent = new ArrayList<>();
        List<Technique> shared = new ArrayList<>();
        for (Technique t : all) {
            if (t.owner == Sorcerer.SHARED) {
                shared.add(t);
            } else if (t.owner == character) {
                own.add(t);
            } else if (!members.contains(t.owner)) {
                lent.add(t);
            }
        }
        own.addAll(lent);
        own.addAll(shared);
        return own;
    }

    /** Number of techniques of the character itself (not counting shared ones), for the ring. */
    public static int ownTechniqueCount(CursedData data, Sorcerer s) {
        int n = 0;
        for (Technique t : Techniques.cycleFor(data)) {
            if (t.owner == s) {
                n++;
            }
        }
        return n;
    }

    public static @Nullable Technique selectedTechnique(CursedData data) {
        Sorcerer cur = current(data);
        List<Technique> list = techniques(data, cur);
        if (list.isEmpty()) {
            return null;
        }
        if (selectedTechnique != null) {
            for (Technique t : list) {
                if (t.id.equals(selectedTechnique)) {
                    return t;
                }
            }
        }
        Technique first = list.get(0);
        selectedTechnique = first.id;
        return first;
    }

    public static void cycle(LocalPlayer player, CursedData data, int step) {
        Sorcerer cur = current(data);
        List<Technique> list = techniques(data, cur);
        if (list.isEmpty()) {
            return;
        }
        Technique now = selectedTechnique(data);
        int index = now == null ? 0 : Math.max(0, list.indexOf(now));
        Technique next = list.get(Math.floorMod(index + step, list.size()));
        selectedTechnique = next.id;
        if (cur != null) {
            LAST.put(cur, next.id);
        }
        player.sendOverlayMessage(Component.empty().append(next.name()).withColor(next.owner.color));
    }
}
