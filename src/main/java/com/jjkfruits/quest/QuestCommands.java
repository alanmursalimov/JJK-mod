package com.jjkfruits.quest;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.FruitRegistry;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.StartPath;
import com.jjkfruits.world.Site;
import com.jjkfruits.world.SiteKeeper;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Operator tools: /jjk quest finish|reset &lt;player&gt; ..., /jjk free &lt;power&gt; (a holder who no longer plays), /jjk rebuild now|later. */
public final class QuestCommands {
    private QuestCommands() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("jjk")
            .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .then(Commands.literal("quest")
                .then(Commands.literal("finish").then(Commands.argument("player", EntityArgument.player())
                    .then(Commands.argument("quest", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Quests.all().stream().map(Quest::id), b))
                        .executes(QuestCommands::finish))))
                .then(Commands.literal("reset").then(Commands.argument("player", EntityArgument.player()).executes(QuestCommands::reset))))
            .then(Commands.literal("rebuild")
                .then(Commands.literal("now").executes(c -> rebuild(c, true)))
                .then(Commands.literal("later").executes(c -> rebuild(c, false))))
            .then(Commands.literal("free").then(Commands.argument("power", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(java.util.Arrays.stream(Sorcerer.values()).filter(Sorcerer::isFruit).map(Sorcerer::key), b))
                .executes(QuestCommands::free)))));
    }

    private static int finish(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
        Quest q = Quests.get(StringArgumentType.getString(ctx, "quest"));
        if (q == null) {
            ctx.getSource().sendFailure(Component.translatable("command.jjkfruits.quest.unknown"));
            return 0;
        }
        QuestEngine.finish(p, q);
        ctx.getSource().sendSuccess(() -> Component.translatable("command.jjkfruits.quest.finished", q.title(), p.getDisplayName()), true);
        return 1;
    }

    /** Back to the start screen: quests and choice are cleared, powers stay (remove those with /jjk remove). */
    private static int reset(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
        QuestData data = QuestData.get(p);
        data.active.clear();
        data.done.clear();
        data.bookGiven = false;
        data.dirty = true;
        CursedData.get(p).startPath = StartPath.UNCHOSEN;
        CursedPowers.sync(p);
        com.jjkfruits.start.StoryActions.beginStory(p); // someone who still holds a power skips the start screen
        ctx.getSource().sendSuccess(() -> Component.translatable("command.jjkfruits.quest.reset", p.getDisplayName()), true);
        return 1;
    }

    private static int rebuild(CommandContext<CommandSourceStack> ctx, boolean now) {
        ServerLevel level = ctx.getSource().getServer().getLevel(Site.LEVEL);
        int sections = level == null ? 0 : SiteKeeper.setTimer(level, now);
        ctx.getSource().sendSuccess(() -> Component.translatable("command.jjkfruits.rebuild." + (now ? "now" : "later"), sections), true);
        return sections;
    }

    /** Frees a power. An offline holder keeps it unless someone else earns it before they return (CursedEvents#reconcile). */
    private static int free(CommandContext<CommandSourceStack> ctx) {
        Sorcerer s = null;
        for (Sorcerer v : Sorcerer.values()) {
            if (v.isFruit() && v.key().equals(StringArgumentType.getString(ctx, "power"))) {
                s = v;
            }
        }
        FruitRegistry reg = FruitRegistry.get(ctx.getSource().getServer());
        if (s == null || !reg.claimed(s)) {
            ctx.getSource().sendFailure(Component.translatable("command.jjkfruits.quest.not_held"));
            return 0;
        }
        Sorcerer power = s;
        if (s == Sorcerer.SUKUNA) {
            com.jjkfruits.sukuna.trial.SukunaTrial.cancelReserved(ctx.getSource().getServer());
        }
        ServerPlayer holder = reg.owner(s) == null ? null : ctx.getSource().getServer().getPlayerList().getPlayer(reg.owner(s));
        if (holder != null) {
            com.jjkfruits.core.RemovePowersCommand.removePower(holder, power);
        } else {
            reg.setOwner(power, null);
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("command.jjkfruits.quest.freed", CursedPowers.powerName(power)), true);
        return 1;
    }
}
