package com.jjkfruits.client.story;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.client.JJKClient;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.JJKConfig;
import com.jjkfruits.boss.TalkingBoss;
import com.jjkfruits.curse.CurseBase;
import com.jjkfruits.curse.CurseGrade;
import com.jjkfruits.quest.Quest;
import com.jjkfruits.quest.QuestData;
import com.jjkfruits.quest.Quests;
import com.jjkfruits.relic.RelicItem;
import com.jjkfruits.start.StoryContent;
import com.jjkfruits.story.Missions;
import com.jjkfruits.story.Person;
import com.jjkfruits.story.StoryPerson;
import com.jjkfruits.sukuna.trial.SukunaTrial;
import com.jjkfruits.story.Tale;
import com.jjkfruits.world.Site;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Shows the way: a panel with the quest being followed and what to do now, an arrow with name and distance, and a
 * column of light where the place is known. Everything comes from data this client already has.
 */
public final class QuestMarker {
    private static final KeyMapping NEXT = new KeyMapping("key.jjkfruits.next_quest", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, JJKClient.CATEGORY);
    private static final int GOLD = 0xFFFFC94A;
    private static final int PANEL_WIDTH = 158;
    /** Canvas height between the ticket hall and the street, and the top of the widest stairs down to it. */
    private static final double BELOW_STREET = Site.BASE_Y + 21;
    private static final Vec3 STAIRS = new Vec3(Site.SHIBUYA.x0 + 129.5, Site.BASE_Y + 25, 123.0);

    /** Where to go: a thing that moves or a fixed point, never both. */
    private record Target(@Nullable Entity entity, @Nullable Vec3 spot, Component name) {
        Vec3 foot(float partial) {
            return this.entity != null ? this.entity.getPosition(partial) : this.spot;
        }

        double height() {
            return this.entity != null ? this.entity.getBbHeight() : 1.9;
        }
    }

    /** What the panel says. */
    private record View(Quest quest, int objective, int have, Component hint, @Nullable Target target, int index, int count) {
    }

    private static @Nullable String followed;
    private static boolean hidden;
    private static final Set<String> KNOWN = new HashSet<>();
    private static boolean fresh = true;
    private static @Nullable LocalPlayer last;
    /** Villagers already questioned for Higuruma; the server forgets them on logout too. */
    private static final Set<UUID> ASKED = new HashSet<>();
    /** Lower end of the boss bars drawn this frame. */
    private static int bossBottom;
    private static @Nullable View view;

    private QuestMarker() {
    }

    static void init(IEventBus modBus) {
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(NEXT));
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerBelow(VanillaGuiLayers.CHAT, JJKFruits.id("quest_marker"), QuestMarker::hud));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(SubmitCustomGeometryEvent.class, QuestMarker::light);
        NeoForge.EVENT_BUS.addListener(CustomizeGuiOverlayEvent.BossEventProgress.class, e -> bossBottom = Math.max(bossBottom, e.getY() + e.getIncrement()));
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.EntityInteract.class, e -> {
            if (e.getLevel().isClientSide() && e.getTarget() instanceof AbstractVillager v && QuestData.get(e.getEntity()).active.containsKey("higuruma_1")) {
                ASKED.add(v.getUUID());
            }
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            view = null;
            followed = null;
            KNOWN.clear();
            ASKED.clear();
            last = null;
            fresh = true;
        });
    }

    // --- Which quest -------------------------------------------------------------------------------------------------

    /** Story first, then the power paths, in book order. */
    private static List<Quest> running(QuestData data) {
        List<Quest> story = new ArrayList<>();
        List<Quest> paths = new ArrayList<>();
        for (Quest q : Quests.all()) {
            if (data.active.containsKey(q.id())) {
                (q.isStory() ? story : paths).add(q);
            }
        }
        story.addAll(paths);
        return story;
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.level.dimension() == SukunaTrial.MINDSCAPE) {
            view = null;
            return;
        }
        // After a journey or death the quests arrive a little later than the new player: none of them has just begun.
        if (player != last) {
            last = player;
            fresh = true;
        }
        List<Quest> running = CursedData.get(player).isSorcerer() ? running(QuestData.get(player)) : List.of();
        // A quest that has just begun is the one you want to see.
        for (Quest q : running) {
            if (KNOWN.add(q.id()) && !fresh) {
                followed = q.id();
                hidden = false;
            }
        }
        KNOWN.removeIf(id -> running.stream().noneMatch(q -> q.id().equals(id)));
        fresh &= running.isEmpty();
        int at = 0;
        while (at < running.size() && !running.get(at).id().equals(followed)) {
            at++;
        }
        if (at == running.size()) {
            at = 0;
        }
        while (NEXT.consumeClick()) {
            // One after the other, then off, then from the beginning.
            if (hidden) {
                hidden = false;
                at = 0;
            } else if (++at >= running.size()) {
                hidden = true;
                at = 0;
            }
            player.sendOverlayMessage(Component.translatable(hidden ? "hint.jjkfruits.off" : "hint.jjkfruits.on", NEXT.getTranslatedKeyMessage()));
        }
        if (hidden || running.isEmpty()) {
            view = null;
            return;
        }
        followed = running.get(at).id();
        if (view == null || !view.quest.id().equals(followed) || player.tickCount % 5 == 0) {
            view = look(player, running.get(at), at, running.size());
        }
    }

    // --- Where to go -------------------------------------------------------------------------------------------------

    private static View look(LocalPlayer player, Quest quest, int index, int count) {
        QuestData data = QuestData.get(player);
        int i = 0;
        while (i < quest.objectives().size() - 1 && data.progress(quest, i) >= quest.objectives().get(i).count()) {
            i++;
        }
        String key = quest.objectives().get(i).key();
        int missing = quest.objectives().get(i).count() - data.progress(quest, i);
        int fingers = player.getInventory().countItem(StoryContent.KINGS_RELIC.get());
        Target target = null;
        Tale tale = Tale.of(quest.id());
        if (tale != null) {
            Tale.Scene scene = tale.scenes().get(i);
            Vec3 spot = scene.site().spot(scene.spot());
            boolean there = Site.at(player.level(), player.getX(), player.getZ()) == scene.site() && player.position().closerThan(spot, 90);
            if (there) {
                target = nearest(player, e -> e instanceof StoryPerson p ? p.who() == Person.CIVILIAN
                    : e instanceof CurseBase c && !c.isBound() && !(e instanceof TalkingBoss b && b.isWaiting()));
                target = target != null ? target : new Target(null, spot, quest.title());
            }
            return new View(quest, i, data.progress(quest, i), there ? Component.literal(scene.hint())
                : Component.translatable("hint.jjkfruits.tale", StoryClient.GUIDE.getTranslatedKeyMessage()), target, index, count);
        }
        String hint = key.startsWith("use_") ? "use" : key;
        Site here = Site.at(player.level(), player.getX(), player.getZ());
        Site goal = switch (key) {
            case "meet_setsu", "meet_daigo", "meet_mio", "meet_itsuki", "ask_itsuki", "decide", "exam" -> Site.CAMPUS;
            case "rescue", "hold", "beat_suzugama", "beat_nui", "beat_remade" -> Site.SHIBUYA;
            case "relic_fate" -> fingers >= missing ? Site.CAMPUS : null;
            default -> null;
        };
        if (missing <= 0) {
            hint = "refused"; // finished, but the server could not hand out the power
        } else if (goal == null && key.startsWith("relic") && RelicItem.pending(CursedData.get(player))
            && (key.equals("relic") || CursedData.get(player).owned().size() < JJKConfig.MAX_POWERS.get())) { // else burning is the only way left
            hint = "relic_pending";
        } else if (key.equals("relic") && fingers > 0) {
            hint = "relic_eat";
        } else if (goal != null) {
            if (here != goal) {
                hint = "go." + goal.name().toLowerCase(java.util.Locale.ROOT);
            } else if (goal == Site.CAMPUS) {
                Person who = switch (key) {
                    case "meet_daigo", "exam" -> Person.DAIGO;
                    case "meet_mio" -> Person.MIO;
                    case "meet_itsuki", "ask_itsuki" -> Person.ITSUKI;
                    default -> Person.SETSU;
                };
                hint = key.equals("relic_fate") ? "burn" : hint;
                // No curse comes to the academy by itself: one close by means the exam is running around the player.
                target = key.equals("exam") ? nearest(player, e -> e instanceof CurseBase c && !c.isBound() && c.distanceTo(player) < 48) : null;
                if (target != null) {
                    hint = "exam_ring";
                } else {
                    target = new Target(null, new Vec3(Site.CAMPUS.x0 + who.x, Site.BASE_Y + who.y, who.z),
                        Component.translatable("person.jjkfruits." + who.name().toLowerCase(java.util.Locale.ROOT)));
                }
            } else {
                target = switch (key) {
                    case "rescue" -> nearest(player, e -> e instanceof StoryPerson p && p.who() == Person.CIVILIAN);
                    case "beat_nui" -> player.getY() > BELOW_STREET ? place(STAIRS, "stairs") : place(Missions.HALL, "hall");
                    default -> null;
                };
                if (target == null) {
                    target = place(Missions.CROSSING, "crossing");
                }
            }
        } else {
            Predicate<Entity> wanted = switch (key) {
                case "see_curse", "kill_curse" -> e -> e instanceof CurseBase c && !c.isBound();
                case "relic", "relic_fate" -> e -> e instanceof CurseBase c && !c.isBound() && !c.isStaged(); // those drop nothing
                case "kill_curse_g3" -> e -> e instanceof CurseBase c && !c.isBound() && c.grade().atLeast(CurseGrade.THREE);
                case "question" -> e -> e instanceof AbstractVillager && !ASKED.contains(e.getUUID());
                case "guard" -> e -> e instanceof AbstractVillager;
                case "kill_illager" -> e -> e instanceof AbstractIllager;
                case "cure_villager" -> e -> e instanceof ZombieVillager;
                default -> null;
            };
            target = wanted == null ? null : nearest(player, wanted);
            boolean curses = key.equals("see_curse") || key.startsWith("kill_curse") || key.startsWith("relic");
            if (target == null && here == Site.CAMPUS && (curses || key.startsWith("kill_"))) {
                hint = "go.home";
            } else if (target == null && curses) {
                long left = 13000 - player.level().getOverworldClockTime() % 24000;
                if (here == null && player.level().dimension() != Level.OVERWORLD) {
                    hint = "go.overworld";
                } else if (left > 0) {
                    return new View(quest, i, data.progress(quest, i), Component.translatable("hint.jjkfruits.night", Mth.ceil(left / 1200.0F)), null, index, count);
                }
            }
        }
        return new View(quest, i, data.progress(quest, i), Component.translatable("hint.jjkfruits." + hint, StoryClient.GUIDE.getTranslatedKeyMessage()), target, index, count);
    }

    private static Target place(Vec3 at, String name) {
        return new Target(null, at, Component.translatable("place.jjkfruits." + name));
    }

    private static @Nullable Target nearest(LocalPlayer player, Predicate<Entity> wanted) {
        List<Entity> found = new ArrayList<>();
        for (Entity e : Minecraft.getInstance().level.entitiesForRendering()) {
            if (e instanceof LivingEntity l && l.isAlive() && wanted.test(e)) {
                found.add(e);
            }
        }
        return found.stream().min(Comparator.comparingDouble(player::distanceToSqr)).map(e -> new Target(e, null, e.getDisplayName())).orElse(null);
    }

    // --- On the screen -----------------------------------------------------------------------------------------------

    private static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        View v = view;
        int below = bossBottom;
        bossBottom = 0;
        if (v == null || mc.player == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        if (mc.screen == null) {
            arrow(g, mc, v, delta.getGameTimeDeltaPartialTick(false));
        }
        panel(g, mc.font, v, 5 + PANEL_WIDTH > g.guiWidth() / 2 - 91 ? Math.max(5, below) : 5); // clear of the boss bars
    }

    private static void panel(GuiGraphicsExtractor g, Font font, View v, int y) {
        Quest.Objective o = v.quest.objectives().get(v.objective);
        List<FormattedCharSequence> title = font.split(v.quest.title(), PANEL_WIDTH - 12);
        List<FormattedCharSequence> task = font.split(o.count() > 1 ? Component.empty().append(o.text()).append(" " + v.have + "/" + o.count()) : o.text(), PANEL_WIDTH - 12);
        List<FormattedCharSequence> hint = font.split(v.hint, PANEL_WIDTH - 12);
        int lines = title.size() + task.size() + hint.size() + (v.count > 1 ? 1 : 0);
        int x = 5;
        g.fill(x, y, x + PANEL_WIDTH, y + lines * 10 + 10, 0x90101018);
        g.fill(x, y, x + 2, y + lines * 10 + 10, v.quest.power() == null ? GOLD : 0xFF000000 | v.quest.power().color);
        y += 4;
        for (FormattedCharSequence s : title) {
            g.text(font, s, x + 8, y, GOLD, true);
            y += 10;
        }
        for (FormattedCharSequence s : task) {
            g.text(font, s, x + 8, y, 0xFFFFFFFF, true);
            y += 10;
        }
        y += 2;
        for (FormattedCharSequence s : hint) {
            g.text(font, s, x + 8, y, 0xFFB9D8E8, true);
            y += 10;
        }
        if (v.count > 1) {
            g.text(font, Component.translatable("hint.jjkfruits.next", NEXT.getTranslatedKeyMessage(), v.index + 1, v.count), x + 8, y, 0xFF9A9AA6, true);
        }
    }

    /** Above the target when it is in view, otherwise at the rim of the screen, pointing towards it. */
    private static void arrow(GuiGraphicsExtractor g, Minecraft mc, View v, float partial) {
        Target t = v.target;
        if (t == null || t.entity != null && t.entity.isRemoved()) {
            return;
        }
        Vec3 foot = t.foot(partial);
        double distance = mc.player.getPosition(partial).distanceTo(foot);
        if (distance < 2.5) {
            return;
        }
        Vec3 at = foot.add(0, t.height() + 0.7, 0);
        Vec3 seen = mc.gameRenderer.projectPointToScreen(at);
        boolean ahead = at.subtract(mc.gameRenderer.getMainCamera().position()).dot(new Vec3(mc.gameRenderer.getMainCamera().forwardVector())) > 0;
        float w = g.guiWidth() / 2.0F;
        float h = g.guiHeight() / 2.0F;
        float dx = (float) (ahead ? seen.x : -seen.x) * w;
        float dy = (float) (ahead ? -seen.y : seen.y) * h;
        float rimX = w - 26;
        float rimY = h - 46;
        boolean inView = ahead && Math.abs(dx) < rimX && Math.abs(dy) < rimY;
        float angle = 0; // pointing down
        if (inView) {
            dy -= 3 + 2 * Mth.sin((mc.player.tickCount + partial) * 0.2F);
        } else {
            if (!ahead && Math.abs(dx) + Math.abs(dy) < 1) {
                dy = 1; // exactly behind
            }
            float out = 1 / Math.max(Math.abs(dx) / rimX, Math.abs(dy) / rimY);
            dx *= out;
            dy *= out;
            angle = (float) Mth.atan2(dy, dx) - Mth.HALF_PI;
        }
        g.pose().pushMatrix();
        g.pose().translate(w + dx, h + dy);
        g.pose().rotate(angle);
        for (int i = 0; i < 8; i++) {
            g.fill(-8 + i, -9 + i, 8 - i, -8 + i, 0xD0000000);
        }
        for (int i = 0; i < 6; i++) {
            g.fill(-6 + i, -8 + i, 6 - i, -7 + i, GOLD);
        }
        g.pose().popMatrix();
        Component label = Component.translatable("hint.jjkfruits.distance", t.name, Mth.ceil(distance));
        int half = mc.font.width(label) / 2;
        int lx = Mth.clamp((int) (w + dx), half + 4, g.guiWidth() - half - 4);
        int ly = (int) (h + dy) + (inView || dy < 0 ? inView ? -21 : 10 : -21);
        g.fill(lx - half - 2, ly - 2, lx + half + 2, ly + 9, 0x80000000);
        g.text(mc.font, label, lx - half, ly, 0xFFFFFFFF, true);
    }

    // --- In the world ------------------------------------------------------------------------------------------------

    /** A column of golden light and a ring on the ground where the player should go. */
    private static void light(SubmitCustomGeometryEvent event) {
        View v = view;
        Minecraft mc = Minecraft.getInstance();
        if (v == null || v.target == null || v.target.spot == null || mc.player == null || mc.options.hideGui) {
            return;
        }
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        Vec3 at = v.target.spot.subtract(cam);
        double flat = at.horizontalDistance();
        float near = (float) Mth.clamp((flat - 2) / 6, 0, 1); // out of the way of a conversation
        float pulse = 0.75F + 0.25F * Mth.sin(mc.player.tickCount * 0.12F);
        Vec3 side = flat < 0.01 ? new Vec3(1, 0, 0) : new Vec3(-at.z / flat, 0, at.x / flat);
        double wide = Math.max(1, flat / 40); // still a line from far away
        event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), RenderTypes.debugQuads(), (pose, buffer) -> {
            column(buffer, pose, at, side.scale(0.55 * wide), 60, (int) (70 * near * pulse));
            column(buffer, pose, at, side.scale(0.16 * wide), 60, (int) (170 * near * pulse));
            for (int i = 0; i < 24; i++) {
                float a = i * Mth.TWO_PI / 24;
                float b = (i + 1) * Mth.TWO_PI / 24;
                int color = (int) (190 * pulse) << 24 | GOLD & 0xFFFFFF;
                ring(buffer, pose, at, a, 1.15, color);
                ring(buffer, pose, at, a, 0.95, color);
                ring(buffer, pose, at, b, 0.95, color);
                ring(buffer, pose, at, b, 1.15, color);
            }
        });
    }

    private static void column(VertexConsumer buffer, PoseStack.Pose pose, Vec3 at, Vec3 half, double top, int alpha) {
        int low = alpha << 24 | GOLD & 0xFFFFFF;
        int high = GOLD & 0xFFFFFF;
        vertex(buffer, pose, at.subtract(half), low);
        vertex(buffer, pose, at.add(half), low);
        vertex(buffer, pose, at.add(half).add(0, top, 0), high);
        vertex(buffer, pose, at.subtract(half).add(0, top, 0), high);
    }

    private static void ring(VertexConsumer buffer, PoseStack.Pose pose, Vec3 at, float angle, double r, int color) {
        vertex(buffer, pose, at.add(Mth.cos(angle) * r, 0.06, Mth.sin(angle) * r), color);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Vec3 p, int color) {
        buffer.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(color);
    }
}
