package com.jjkfruits.chars.jogo;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Jogo's passive (fire and lava immunity) and the tick loop for his tasks. */
public final class JogoEvents {
    private JogoEvents() {
    }

    static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, JogoTasks::onServerTick);
        bus.addListener(ServerStoppingEvent.class, JogoTasks::onServerStopping);
        bus.addListener(EventPriority.HIGHEST, LivingIncomingDamageEvent.class, JogoEvents::onIncomingDamage);
    }

    /** Disaster Flames: while he owns the fruit, Jogo takes no fire or lava damage. */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!CursedData.get(player).has(Sorcerer.JOGO)) {
            return;
        }
        DamageSource src = event.getSource();
        if (src.is(DamageTypeTags.IS_FIRE) || src.is(DamageTypes.LAVA)) {
            event.setCanceled(true);
        }
    }
}
