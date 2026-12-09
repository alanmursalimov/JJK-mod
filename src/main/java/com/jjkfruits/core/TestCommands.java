package com.jjkfruits.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * TESTING ONLY (operators): /jjk give|remove|fruit|energy|cooldowns|list. Remove this class and its one register
 * call in JJKFruits before the mod goes on the real server.
 */
public final class TestCommands {
    private TestCommands() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(
            Commands.literal("jjk")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("give")
                    .then(fruitArg(true)
                        .executes(ctx -> give(ctx, self(ctx)))
                        .then(Commands.argument("targets", EntityArgument.players())
                            .executes(ctx -> give(ctx, EntityArgument.getPlayers(ctx, "targets"))))))
                .then(Commands.literal("remove")
                    .then(fruitArg(true)
                        .executes(ctx -> remove(ctx, self(ctx)))
                        .then(Commands.argument("targets", EntityArgument.players())
                            .executes(ctx -> remove(ctx, EntityArgument.getPlayers(ctx, "targets"))))))
                .then(Commands.literal("fruit")
                    .then(fruitArg(false).executes(TestCommands::fruit)))
                .then(Commands.literal("energy")
                    .executes(ctx -> energy(ctx, -1))
                    .then(Commands.argument("amount", FloatArgumentType.floatArg(0))
                        .executes(ctx -> energy(ctx, FloatArgumentType.getFloat(ctx, "amount")))))
                .then(Commands.literal("cooldowns").executes(TestCommands::cooldowns))
                .then(Commands.literal("list").executes(TestCommands::list))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> fruitArg(boolean allowAll) {
        return Commands.argument("fruit", StringArgumentType.word()).suggests((ctx, b) -> {
            List<String> keys = new ArrayList<>();
            if (allowAll) {
                keys.add("all");
            }
            for (Sorcerer s : Sorcerer.values()) {
                if (s.isFruit()) {
                    keys.add(s.key());
                }
            }
            return SharedSuggestionProvider.suggest(keys, b);
        });
    }

    private static Collection<ServerPlayer> self(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        return List.of(ctx.getSource().getPlayerOrException());
    }

    /** The fruits named by the argument ("all" = every fruit), or null after an error message. */
    private static List<Sorcerer> fruits(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "fruit").toLowerCase(Locale.ROOT);
        List<Sorcerer> out = new ArrayList<>();
        for (Sorcerer s : Sorcerer.values()) {
            if (s.isFruit() && (name.equals("all") || s.key().equals(name))) {
                out.add(s);
            }
        }
        if (out.isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable("command.jjkfruits.test.unknown", name));
            return null;
        }
        return out;
    }

    private static Component fruitName(Sorcerer s) {
        return Component.translatable("item.jjkfruits." + s.key() + "_fruit").withColor(s.color);
    }

    private static int give(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players) {
        List<Sorcerer> list = fruits(ctx);
        if (list == null) {
            return 0;
        }
        int n = 0;
        for (ServerPlayer p : players) {
            for (Sorcerer s : list) {
                if (!CursedData.get(p).has(s)) {
                    CursedPowers.grant(p, s); // skips Sukuna's trial; takes the power over if someone else owned it
                    n++;
                }
            }
            p.sendSystemMessage(Component.translatable("message.jjkfruits.controls").withStyle(ChatFormatting.GRAY));
        }
        int count = n;
        ctx.getSource().sendSuccess(() -> Component.translatable("command.jjkfruits.test.given", count, players.size()), true);
        return n;
    }

    private static int remove(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> players) {
        List<Sorcerer> list = fruits(ctx);
        if (list == null) {
            return 0;
        }
        int n = 0;
        for (ServerPlayer p : players) {
            for (Sorcerer s : list) {
                if (CursedData.get(p).has(s)) {
                    RemovePowersCommand.removePower(p, s);
                    n++;
                }
            }
        }
        int count = n;
        ctx.getSource().sendSuccess(() -> Component.translatable("command.jjkfruits.test.removed", count, players.size()), true);
        return n;
    }

    private static int fruit(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        List<Sorcerer> list = fruits(ctx);
        if (list == null) {
            return 0;
        }
        Sorcerer s = list.get(0);
        FruitRegistry reg = FruitRegistry.get(player.level().getServer());
        if (reg.claimed(s)) {
            ctx.getSource().sendFailure(Component.translatable("command.jjkfruits.test.claimed", fruitName(s)));
            return 0;
        }
        CursedFruitItem item = CursedFruitItem.of(s);
        if (item == null) {
            return 0;
        }
        // A fresh valid copy: any older copy becomes invalid and crumbles.
        ItemStack stack = CursedFruitItem.returnFruit(player.level().getServer(), item);
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("command.jjkfruits.test.fruit", fruitName(s)), true);
        return 1;
    }

    private static int energy(CommandContext<CommandSourceStack> ctx, float amount) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        CursedData data = CursedData.get(player);
        data.energy = amount < 0 ? data.maxEnergy() : Math.min(amount, data.maxEnergy());
        data.cooldowns.remove(CursedPowers.EXHAUSTED);
        data.markDirty();
        CursedPowers.sync(player);
        int now = (int) data.energy;
        ctx.getSource().sendSuccess(() -> Component.translatable("command.jjkfruits.test.energy", now), false);
        return 1;
    }

    private static int cooldowns(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        CursedData data = CursedData.get(player);
        data.cooldowns.clear();
        data.markDirty();
        CursedPowers.sync(player);
        ctx.getSource().sendSuccess(() -> Component.translatable("command.jjkfruits.test.cooldowns"), false);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        FruitRegistry reg = FruitRegistry.get(ctx.getSource().getServer());
        for (Sorcerer s : Sorcerer.values()) {
            if (!s.isFruit()) {
                continue;
            }
            UUID owner = reg.owner(s);
            Component who;
            if (owner == null) {
                who = Component.translatable(reg.serial(s) != 0 ? "command.jjkfruits.test.list_fruit" : "command.jjkfruits.test.list_free")
                    .withStyle(ChatFormatting.DARK_GRAY);
            } else {
                ServerPlayer p = ctx.getSource().getServer().getPlayerList().getPlayer(owner);
                who = Component.literal(p != null ? p.getGameProfile().name() : owner.toString().substring(0, 8)).withStyle(ChatFormatting.WHITE);
            }
            ctx.getSource().sendSuccess(() -> Component.empty().append(fruitName(s)).append(Component.literal(": ").withStyle(ChatFormatting.GRAY)).append(who), false);
        }
        return 1;
    }
}
