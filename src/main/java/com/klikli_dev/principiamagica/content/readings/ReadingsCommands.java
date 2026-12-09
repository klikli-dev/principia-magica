// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.readings;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicCommands;
import com.klikli_dev.principiamagica.content.archaeology.seal.SealCommands;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaCommands;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.stream.Collectors;

/**
 * Debug commands under {@code /principiamagica}, op level 2:
 * <ul>
 *     <li>{@code readings add <player> <item>}: reads the item and its equivalents.</li>
 *     <li>{@code readings remove <player> <item>}: removes the reading of the item.</li>
 *     <li>{@code readings clear <player>}: removes every reading.</li>
 *     <li>{@code readings list <player>}: lists the read items.</li>
 *     <li>{@code readings fill <player>}: reads every item with an offering.</li>
 *     <li>{@code readings reset <player>}: a full reset for the mod: clears the readings, and resets every seshta, see the seshta commands.</li>
 * </ul>
 * The seshta, relic and seal commands are attached to the same root, see {@link SeshtaCommands}, {@link RelicCommands} and
 * {@link SealCommands}. The commands write whatever the game mode of the player
 * is, so a creative account can be given readings to test with.
 */
public final class ReadingsCommands {

    private static final String PLAYER = "player";
    private static final String ITEM = "item";

    private ReadingsCommands() {
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(PrincipiaMagica.MODID)
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("readings")
                        .then(Commands.literal("add")
                                .then(Commands.argument(PLAYER, EntityArgument.player())
                                        .then(Commands.argument(ITEM, ItemArgument.item(event.getBuildContext()))
                                                .executes(ReadingsCommands::add))))
                        .then(Commands.literal("remove")
                                .then(Commands.argument(PLAYER, EntityArgument.player())
                                        .then(Commands.argument(ITEM, ItemArgument.item(event.getBuildContext()))
                                                .executes(ReadingsCommands::remove))))
                        .then(Commands.literal("clear")
                                .then(Commands.argument(PLAYER, EntityArgument.player())
                                        .executes(ReadingsCommands::clear)))
                        .then(Commands.literal("list")
                                .then(Commands.argument(PLAYER, EntityArgument.player())
                                        .executes(ReadingsCommands::list)))
                        .then(Commands.literal("fill")
                                .then(Commands.argument(PLAYER, EntityArgument.player())
                                        .executes(ReadingsCommands::fill)))
                        .then(Commands.literal("reset")
                                .then(Commands.argument(PLAYER, EntityArgument.player())
                                        .executes(ReadingsCommands::reset))))
                .then(SeshtaCommands.node())
                .then(RelicCommands.node())
                .then(SealCommands.node()));
    }

    private static int add(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        Item item = ItemArgument.getItem(context, ITEM).createItemStack(1).getItem();
        if (Readings.add(player, item)) {
            Readings.syncFull(player);
            context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.readings.add.success",
                    Readings.itemId(item).toString(), player.getName()), true);
            return 1;
        }
        context.getSource().sendFailure(Component.translatable("command.principiamagica.readings.add.failure", Readings.itemId(item).toString()));
        return 0;
    }

    private static int remove(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        Item item = ItemArgument.getItem(context, ITEM).createItemStack(1).getItem();
        if (Readings.remove(player, item)) {
            Readings.syncFull(player);
            context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.readings.remove.success",
                    Readings.itemId(item).toString(), player.getName()), true);
            return 1;
        }
        context.getSource().sendFailure(Component.translatable("command.principiamagica.readings.remove.failure", Readings.itemId(item).toString()));
        return 0;
    }

    private static int clear(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        Readings.clear(player);
        Readings.syncFull(player);
        context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.readings.clear.success", player.getName()), true);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        String items = Readings.data(player).readItems().stream().map(Identifier::toString).sorted().collect(Collectors.joining(", "));
        Component list = items.isEmpty() ? Component.translatable("command.principiamagica.readings.list.none") : Component.literal(items);
        context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.readings.list.success", player.getName(), list), false);
        return Readings.data(player).readItems().size();
    }

    private static int fill(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        int added = Readings.fill(player);
        Readings.syncFull(player);
        context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.readings.fill.success", added, player.getName()), true);
        return added;
    }

    /**
     * Clears the readings and resets every seshta: its research fact, and the book stage that hands out its papyrus. The readings are then as they were before any seshta.
     */
    private static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        resetFully(player);
        context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.readings.reset.success", player.getName()), true);
        return 1;
    }

    /**
     * The full reset of the mod's player knowledge: the readings, and the research facts of every seshta with the book stages that hand out their papyruses.
     */
    public static void resetFully(ServerPlayer player) {
        Readings.clear(player);
        SeshtaCommands.resetAllSeshtas(player);
        Readings.syncFull(player);
    }
}
