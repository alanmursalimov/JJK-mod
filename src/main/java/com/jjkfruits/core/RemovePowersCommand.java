package com.jjkfruits.core;

import java.util.List;
import java.util.Locale;

import com.jjkfruits.domain.Domain;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.summons.Summons;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /removepowers [fruit]: a player gives up his own powers (all of them, or one fruit). It only ever acts on the
 * player who runs it. The power is freed, so it can be earned again.
 */
public final class RemovePowersCommand {
    private RemovePowersCommand() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(
            Commands.literal("removepowers")
                .executes(ctx -> run(ctx, null))
                .then(Commands.argument("fruit", StringArgumentType.word())
                    .suggests((ctx, b) -> {
                        ServerPlayer p = ctx.getSource().getPlayer();
                        List<String> owned = p == null ? List.of() : CursedData.get(p).owned().stream().map(Sorcerer::key).toList();
                        return SharedSuggestionProvider.suggest(owned, b);
                    })
                    .executes(ctx -> run(ctx, StringArgumentType.getString(ctx, "fruit"))))));
    }

    /** Take one fruit's power from the player: closes its domain, sends back summons, frees the fruit. */
    public static void removePower(ServerPlayer player, Sorcerer s) {
        Domain own = DomainManager.domainOf(player);
        if (own != null && own.owner == s) {
            own.close();
        }
        if (s == Sorcerer.MEGUMI || s == Sorcerer.YUTA || s == Sorcerer.MAHITO) {
            Summons.dismissAll(player);
        }
        if (s == Sorcerer.MEGUMI) {
            CursedData.get(player).removeVar(com.jjkfruits.summons.entity.Mahoraga.TAMED_VAR);
        }
        if (s == Sorcerer.SUKUNA) {
            com.jjkfruits.sukuna.trial.SukunaTrial.cancel(player);
            com.jjkfruits.relic.RelicItem.forget(CursedData.get(player));
        }
        if (s == Sorcerer.MORI || s == Sorcerer.YUTA && !CursedData.get(player).has(Sorcerer.MORI)) { // Yuta can copy the ink
            com.jjkfruits.chars.mori.Scrolls.clear(player);
        }
        CursedPowers.revoke(player, s);
        com.jjkfruits.quest.QuestEngine.forget(player, s);
        FruitRegistry reg = FruitRegistry.get(player.level().getServer());
        if (player.getUUID().equals(reg.owner(s))) {
            reg.setOwner(s, null); // someone else can earn it now
        }
    }

    private static int run(CommandContext<CommandSourceStack> ctx, String which) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        CursedData data = CursedData.get(player);
        List<Sorcerer> targets;
        if (which == null) {
            targets = data.owned();
        } else {
            Sorcerer s;
            try {
                s = Sorcerer.valueOf(which.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                s = null;
            }
            if (s == null || !s.isFruit() || !data.has(s)) {
                ctx.getSource().sendFailure(Component.translatable("command.jjkfruits.removepowers.not_owned", which));
                return 0;
            }
            targets = List.of(s);
        }
        if (targets.isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable("command.jjkfruits.removepowers.none"));
            return 0;
        }
        for (Sorcerer s : targets) {
            removePower(player, s);
            ctx.getSource().sendSuccess(() -> Component.translatable("command.jjkfruits.removepowers.done",
                CursedPowers.powerName(s)).withStyle(ChatFormatting.GRAY), false);
        }
        return targets.size();
    }
}
