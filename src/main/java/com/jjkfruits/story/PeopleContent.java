package com.jjkfruits.story;

import java.util.List;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.world.Site;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The story_person entity, and the keeper that holds the four named people at their spots in the academy. */
public final class PeopleContent {
    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(JJKFruits.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<StoryPerson>> STORY_PERSON = ENTITIES.registerEntityType(
        "story_person", StoryPerson::new, MobCategory.MISC, b -> b.sized(0.6F, 1.95F).eyeHeight(1.7F).fireImmune().noSave().noLootTable().clientTrackingRange(8));

    private static final int EVERY = 40;
    private static final double WATCHED = 96.0;
    private static final double CLOSE = 8.0;

    private PeopleContent() {
    }

    public static void init(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> e.put(STORY_PERSON.get(), StoryPerson.createAttributes().build()));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> keep(e.getServer()));
    }

    /** Exactly one of each named person, on their spot, whenever somebody is near enough to notice. */
    private static void keep(MinecraftServer server) {
        ServerLevel level = server.getTickCount() % EVERY == 0 ? server.getLevel(Site.LEVEL) : null;
        if (level == null || level.players().isEmpty()) {
            return;
        }
        for (Person who : Person.values()) {
            if (who == Person.CIVILIAN) {
                continue;
            }
            Vec3 at = new Vec3(Site.CAMPUS.x0 + who.x, Site.BASE_Y + who.y, who.z);
            if (level.players().stream().noneMatch(p -> p.distanceToSqr(at) < WATCHED * WATCHED)
                || !level.isPositionEntityTicking(BlockPos.containing(at))) {
                continue;
            }
            // only the academy's: a mission may show the same face elsewhere
            List<? extends StoryPerson> found = level.getEntities(STORY_PERSON.get(), p -> p.who() == who && Site.CAMPUS.contains(p.getX(), p.getZ()));
            StoryPerson person;
            if (found.isEmpty()) {
                person = STORY_PERSON.get().create(level, EntitySpawnReason.EVENT);
                if (person == null) {
                    continue;
                }
                person.setWho(who);
                person.snapTo(at.x, at.y, at.z, who.yaw, 0.0F);
                face(person, who.yaw);
                level.addFreshEntity(person);
            } else {
                person = found.get(0);
                found.stream().skip(1).toList().forEach(StoryPerson::discard);
            }
            person.stayAt(at);
            // back to their work once the visitor has gone
            if (level.players().stream().noneMatch(p -> p.distanceToSqr(at) < CLOSE * CLOSE)) {
                face(person, who.yaw);
            }
        }
    }

    private static void face(StoryPerson person, float yaw) {
        person.setYRot(yaw);
        person.setYBodyRot(yaw);
        person.setYHeadRot(yaw);
    }
}
