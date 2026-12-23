package com.jjkfruits.quest;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /duo invite &lt;player&gt; | accept | leave: quest together (up to 4). */
public final class PartyCommand {
    private PartyCommand() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("duo")
            .then(Commands.literal("invite").then(Commands.argument("player", EntityArgument.player()).executes(PartyCommand::invite)))
            .then(Commands.literal("accept").executes(PartyCommand::accept))
            .then(Commands.literal("leave").executes(PartyCommand::leave))));
    }

    private static int invite(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer from = ctx.getSource().getPlayerOrException();
        ServerPlayer to = EntityArgument.getPlayer(ctx, "player");
        if (!Parties.get(ctx.getSource().getServer()).invite(from, to)) {
            ctx.getSource().sendFailure(Component.translatable("command.jjkfruits.duo.cant_invite"));
            return 0;
        }
        to.sendSystemMessage(Component.translatable("command.jjkfruits.duo.invited", from.getDisplayName())
            .withStyle(s -> s.withColor(ChatFormatting.GOLD).withClickEvent(new ClickEvent.RunCommand("/duo accept"))));
        ctx.getSource().sendSuccess(() -> Component.translatable("command.jjkfruits.duo.sent", to.getDisplayName()), false);
        return 1;
    }

    private static int accept(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        Parties parties = Parties.get(ctx.getSource().getServer());
        if (!parties.accept(p)) {
            ctx.getSource().sendFailure(Component.translatable("command.jjkfruits.duo.no_invite"));
            return 0;
        }
        for (java.util.UUID id : parties.members(p.getUUID())) {
            ServerPlayer m = ctx.getSource().getServer().getPlayerList().getPlayer(id);
            if (m != null) {
                m.sendSystemMessage(Component.translatable("command.jjkfruits.duo.joined", p.getDisplayName()).withStyle(ChatFormatting.GOLD));
            }
        }
        return 1;
    }

    private static int leave(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        if (!Parties.get(ctx.getSource().getServer()).leave(p.getUUID())) {
            ctx.getSource().sendFailure(Component.translatable("command.jjkfruits.duo.none"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("command.jjkfruits.duo.left"), false);
        return 1;
    }
}
