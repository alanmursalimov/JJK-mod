package com.jjkfruits.chars.todo;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.Holder;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Game-bus logic for Todo: the passive body, and Feint Clap's confusion. */
public final class TodoEvents {
    /** Feint Clap confusion lasts 2 seconds. */
    private static final long CONFUSION_TICKS = 40;
    /** Feint Clap reaches mobs this far away. */
    private static final double CONFUSION_RANGE = 16.0;

    private record Confusion(Mob mob, UUID todo, long until) {
    }

    private static final List<Confusion> CONFUSED = new ArrayList<>();

    private TodoEvents() {
    }

    static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, TodoEvents::onServerTick);
        CursedPowers.addRefreshHook(TodoEvents::refresh);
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

    /** Mobs that target this player lose him for 2 seconds (they are reset every tick until then). */
    static void confuseMobsTargeting(ServerPlayer todo) {
        ServerLevel level = (ServerLevel) todo.level();
        long now = level.getServer().getTickCount();
        AABB box = todo.getBoundingBox().inflate(CONFUSION_RANGE);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box)) {
            LivingEntity target = mob.getTarget();
            if (target != null && target.getUUID().equals(todo.getUUID())) {
                mob.setTarget(null);
                CONFUSED.add(new Confusion(mob, todo.getUUID(), now + CONFUSION_TICKS));
            }
        }
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        long now = event.getServer().getTickCount();
        Iterator<Confusion> it = CONFUSED.iterator();
        while (it.hasNext()) {
            Confusion c = it.next();
            if (now >= c.until() || !c.mob().isAlive()) {
                it.remove();
                continue;
            }
            LivingEntity t = c.mob().getTarget();
            if (t != null && t.getUUID().equals(c.todo())) {
                c.mob().setTarget(null);
            }
        }
        TodoTechniques.expireMarks(now);
    }
}
