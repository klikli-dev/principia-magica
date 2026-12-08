// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.lexicon;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicCommands;
import com.klikli_dev.principiamagica.content.archaeology.seal.SealCommands;
import com.klikli_dev.principiamagica.content.research.decree.DecreeCommands;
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
 *     <li>{@code lexicon add <player> <item>}: reads the item and its equivalents.</li>
 *     <li>{@code lexicon remove <player> <item>}: removes the reading of the item.</li>
 *     <li>{@code lexicon clear <player>}: removes every reading.</li>
 *     <li>{@code lexicon list <player>}: lists the read items.</li>
 *     <li>{@code lexicon fill <player>}: reads every item with an offering.</li>
 *     <li>{@code lexicon reset <player>}: a full reset for the mod: clears the readings, and resets every decree, see the decree commands.</li>
 * </ul>
 * The decree, relic and seal commands are attached to the same root, see {@link DecreeCommands}, {@link RelicCommands} and
 * {@link SealCommands}. The commands write whatever the game mode of the player
 * is, so a creative account can be given readings to test with.
 */
public final class LexiconCommands {

    private static final String PLAYER = "player";
    private static final String ITEM = "item";

    private LexiconCommands() {
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(PrincipiaMagica.MODID)
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("lexicon")
                        .then(Commands.literal("add")
                                .then(Commands.argument(PLAYER, EntityArgument.player())
                                        .then(Commands.argument(ITEM, ItemArgument.item(event.getBuildContext()))
                                                .executes(LexiconCommands::add))))
                        .then(Commands.literal("remove")
                                .then(Commands.argument(PLAYER, EntityArgument.player())
                                        .then(Commands.argument(ITEM, ItemArgument.item(event.getBuildContext()))
                                                .executes(LexiconCommands::remove))))
                        .then(Commands.literal("clear")
                                .then(Commands.argument(PLAYER, EntityArgument.player())
                                        .executes(LexiconCommands::clear)))
                        .then(Commands.literal("list")
                                .then(Commands.argument(PLAYER, EntityArgument.player())
                                        .executes(LexiconCommands::list)))
                        .then(Commands.literal("fill")
                                .then(Commands.argument(PLAYER, EntityArgument.player())
                                        .executes(LexiconCommands::fill)))
                        .then(Commands.literal("reset")
                                .then(Commands.argument(PLAYER, EntityArgument.player())
                                        .executes(LexiconCommands::reset))))
                .then(DecreeCommands.node())
                .then(RelicCommands.node())
                .then(SealCommands.node()));
    }

    private static int add(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        Item item = ItemArgument.getItem(context, ITEM).createItemStack(1).getItem();
        if (Lexicon.add(player, item)) {
            Lexicon.syncFull(player);
            context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.lexicon.add.success",
                    Lexicon.itemId(item).toString(), player.getName()), true);
            return 1;
        }
        context.getSource().sendFailure(Component.translatable("command.principiamagica.lexicon.add.failure", Lexicon.itemId(item).toString()));
        return 0;
    }

    private static int remove(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        Item item = ItemArgument.getItem(context, ITEM).createItemStack(1).getItem();
        if (Lexicon.remove(player, item)) {
            Lexicon.syncFull(player);
            context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.lexicon.remove.success",
                    Lexicon.itemId(item).toString(), player.getName()), true);
            return 1;
        }
        context.getSource().sendFailure(Component.translatable("command.principiamagica.lexicon.remove.failure", Lexicon.itemId(item).toString()));
        return 0;
    }

    private static int clear(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        Lexicon.clear(player);
        Lexicon.syncFull(player);
        context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.lexicon.clear.success", player.getName()), true);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        String items = Lexicon.data(player).readItems().stream().map(Identifier::toString).sorted().collect(Collectors.joining(", "));
        Component list = items.isEmpty() ? Component.translatable("command.principiamagica.lexicon.list.none") : Component.literal(items);
        context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.lexicon.list.success", player.getName(), list), false);
        return Lexicon.data(player).readItems().size();
    }

    private static int fill(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        int added = Lexicon.fill(player);
        Lexicon.syncFull(player);
        context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.lexicon.fill.success", added, player.getName()), true);
        return added;
    }

    /**
     * Clears the readings and resets every decree: its research fact, and the book stage that hands out its note. The lexicon is then as it was before any decree.
     */
    private static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        resetFully(player);
        context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.lexicon.reset.success", player.getName()), true);
        return 1;
    }

    /**
     * The full reset of the mod's player knowledge: the readings, and the research facts of every decree with the book stages that hand out their notes.
     */
    public static void resetFully(ServerPlayer player) {
        Lexicon.clear(player);
        DecreeCommands.resetAllDecrees(player);
        Lexicon.syncFull(player);
    }
}
