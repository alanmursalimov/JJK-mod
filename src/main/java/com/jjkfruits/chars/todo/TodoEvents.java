package com.jjkfruits.chars.todo;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.Holder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Game-bus logic for Todo: the passive body and mark expiry. */
public final class TodoEvents {
    private TodoEvents() {
    }

    static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, TodoEvents::onServerTick);
        CursedPowers.addRefreshHook(TodoEvents::refresh);
        // Boogie Woogie: Mark state is dropped on logout, death (either side) and server stop
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> TodoMark.clear(e.getEntity().getUUID()));
        bus.addListener(LivingDeathEvent.class, e -> {
            if (!e.getEntity().level().isClientSide()) {
                TodoMark.onEntityDied(e.getEntity());
            }
        });
        bus.addListener(ServerStoppingEvent.class, e -> TodoMark.clearAll());
    }

    /** Passive body: +4 attack damage, +20% speed, +4 max health while Todo's fruit is owned. */
    private static void refresh(ServerPlayer player, CursedData data) {
        boolean on = data.has(Sorcerer.TODO);
        applyModifier(player, Attributes.ATTACK_DAMAGE, "todo_power", 4.0, AttributeModifier.Operation.ADD_VALUE, on);
        applyModifier(player, Attributes.MOVEMENT_SPEED, "todo_speed", 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, on);
        applyModifier(player, Attributes.MAX_HEALTH, "todo_body", 4.0, AttributeModifier.Operation.ADD_VALUE, on);
    }

    private static void applyModifier(ServerPlayer player, Holder<Attribute> attribute, String id, double amount,
                                      AttributeModifier.Operation op, boolean on) {
        AttributeInstance inst = player.getAttribute(attribute);
        if (inst == null) {
            return;
        }
        Identifier key = JJKFruits.id(id);
        if (on) {
            inst.addOrUpdateTransientModifier(new AttributeModifier(key, amount, op));
        } else {
            inst.removeModifier(key);
        }
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        long now = event.getServer().getTickCount();
        TodoTechniques.expireMarks(now);
        TodoMark.tick(event.getServer(), now);
    }
}
