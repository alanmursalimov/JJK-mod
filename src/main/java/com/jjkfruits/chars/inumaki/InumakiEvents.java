package com.jjkfruits.chars.inumaki;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Inumaki's passives: throat strain slowly eases, throat syrup clears it, and he cannot speak while coughing blood. */
public final class InumakiEvents {
    private InumakiEvents() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(PlayerTickEvent.Post.class, InumakiEvents::onPlayerTick);
        bus.addListener(LivingEntityUseItemEvent.Finish.class, InumakiEvents::onFinishItem);
        CursedPowers.addUseBlocker((player, technique) -> {
            if (technique.owner != Sorcerer.INUMAKI || !CursedData.get(player).has(Sorcerer.INUMAKI)) {
                return null;
            }
            long now = player.level().getGameTime();
            if (CursedData.get(player).getVar(InumakiVoice.MUTE_UNTIL, 0.0) > now) {
                return Component.translatable("message.jjkfruits.inumaki.mute").withStyle(ChatFormatting.DARK_RED);
            }
            return null;
        });
    }

    /** Strain eases by 1 every second. */
    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (!data.has(Sorcerer.INUMAKI) || player.tickCount % 20 != 0) {
            return;
        }
        double strain = data.getVar(InumakiVoice.STRAIN, 0.0);
        if (strain > 0.0) {
            data.setVar(InumakiVoice.STRAIN, Math.max(0.0, strain - 1.0));
        }
    }

    /** Throat syrup: a honey bottle clears 50 strain. */
    private static void onFinishItem(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getItem().is(Items.HONEY_BOTTLE)) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (!data.has(Sorcerer.INUMAKI)) {
            return;
        }
        double strain = data.getVar(InumakiVoice.STRAIN, 0.0);
        data.setVar(InumakiVoice.STRAIN, Math.max(0.0, strain - InumakiVoice.SYRUP_RELIEF));
        player.sendOverlayMessage(Component.translatable("message.jjkfruits.inumaki.syrup").withColor(Sorcerer.INUMAKI.color));
    }
}
