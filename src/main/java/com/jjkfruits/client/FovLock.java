package com.jjkfruits.client;

import com.jjkfruits.core.CursedData;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Fruit owners keep a steady field of view: speed boosts (Toji, Todo, effects, techniques) and flying (Float, Nue)
 * no longer widen the camera. Drawing a bow still zooms in; the spyglass is handled by vanilla before this event.
 */
public final class FovLock {
    private FovLock() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ComputeFovModifierEvent.class, FovLock::onFov);
    }

    private static void onFov(ComputeFovModifierEvent event) {
        if (!(event.getPlayer() instanceof AbstractClientPlayer player) || !CursedData.get(player).hasAny()) {
            return;
        }
        float modifier = 1.0F;
        if (player.isUsingItem() && player.getUseItem().is(Items.BOW)) {
            float scale = Math.min(player.getTicksUsingItem() / 20.0F, 1.0F);
            modifier *= 1.0F - Mth.square(scale) * 0.15F;
        }
        event.setNewFovModifier(Mth.lerp(event.getFovScale(), 1.0F, modifier));
    }
}
