package com.jjkfruits.chars.megumi;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.summons.SummonKind;
import com.jjkfruits.summons.Summons;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * One Ten Shadows shikigami as a toggle: use once to summon it, use again to send it back. The state is mirrored in
 * CursedData ("megumi.active.&lt;KIND&gt;" = 1) so the HUD can read it on the client; {@link MegumiEvents} clears it when
 * the summons package reports the shikigami gone.
 */
public final class ShikigamiTechnique extends Technique {
    private final SummonKind kind;
    private final float cost;

    public ShikigamiTechnique(String id, SummonKind kind, float cost) {
        super(id, Sorcerer.MEGUMI);
        this.kind = kind;
        this.cost = cost;
    }

    public SummonKind kind() {
        return this.kind;
    }

    public static String activeKey(SummonKind kind) {
        return "megumi.active." + kind.name();
    }

    public static boolean isOn(CursedData data, SummonKind kind) {
        return data.getVar(activeKey(kind), 0.0) == 1.0;
    }

    public static void setOn(CursedData data, SummonKind kind, boolean on) {
        if (on) {
            data.setVar(activeKey(kind), 1.0);
        } else {
            data.removeVar(activeKey(kind));
        }
    }

    @Override
    public float cost(ServerPlayer player, CursedData data) {
        return this.cost;
    }

    @Override
    public int cooldown(ServerPlayer player, CursedData data) {
        return 20 * 3;
    }

    @Override
    public boolean isToggle() {
        return true;
    }

    @Override
    public boolean isToggledOn(CursedData data) {
        return isOn(data, this.kind);
    }

    @Override
    public boolean activate(ServerPlayer player, CursedData data) {
        if (isOn(data, this.kind)) {
            Summons.dismiss(player, this.kind);
            setOn(data, this.kind, false);
            MegumiEvents.handSigns(player);
            return true;
        }
        if (!Summons.summon(player, this.kind)) {
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.megumi.summon_failed").withStyle(ChatFormatting.DARK_GRAY));
            return false;
        }
        setOn(data, this.kind, true);
        MegumiEvents.handSigns(player);
        MegumiEvents.puddle(player.level(), player.position(), 60);
        return true;
    }
}
