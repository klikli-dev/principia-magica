// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.seal;

import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Debug commands for cylinder seals, op level 2, under the {@code /principiamagica} root:
 * <ul>
 *     <li>{@code seal give <attunement> [<charges>] [<player>]}: gives a seal attuned to the attunement, with the charges. Without charges it
 *     has all of them, see {@link CylinderSealData#MAX_CHARGES}. The attunements are silt, gleam, sap, ash, light and dark.</li>
 * </ul>
 * The command gives the seal to the player who runs it, unless a player is named.
 */
public final class SealCommands {

    private static final String ATTUNEMENT = "attunement";
    private static final String CHARGES = "charges";
    private static final String PLAYER = "player";

    private static final DynamicCommandExceptionType UNKNOWN_ATTUNEMENT = new DynamicCommandExceptionType(
            name -> Component.translatable("command.principiamagica.seal.unknown_attunement", name.toString()));

    private SealCommands() {
    }

    /**
     * @return the {@code seal} literal with its subcommands, to be added to the {@code principiamagica} root.
     */
    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("seal")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("give")
                        .then(attunementArgument()));
    }

    /**
     * The attunement argument: the charges and the player are both optional, in that order, so a player can only be named after the charges.
     * A player straight after the attunement would be read as a name for the charges, since any word is a player name, so it is not
     * offered. Without charges the seal has all of them.
     */
    private static RequiredArgumentBuilder<CommandSourceStack, String> attunementArgument() {
        return Commands.argument(ATTUNEMENT, StringArgumentType.word())
                .suggests((context, builder) -> SharedSuggestionProvider.suggest(attunementNames(), builder))
                .executes(context -> give(context, context.getSource().getPlayerOrException(), CylinderSealData.MAX_CHARGES))
                .then(Commands.argument(CHARGES, IntegerArgumentType.integer(0, CylinderSealData.MAX_CHARGES))
                        .executes(context -> give(context, context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, CHARGES)))
                        .then(Commands.argument(PLAYER, EntityArgument.player())
                                .executes(context -> give(context, EntityArgument.getPlayer(context, PLAYER),
                                        IntegerArgumentType.getInteger(context, CHARGES)))));
    }

    private static List<String> attunementNames() {
        List<String> names = new ArrayList<>();
        for (Attunement attunement : Attunement.values()) {
            names.add(attunement.getSerializedName());
        }
        return names;
    }

    private static int give(CommandContext<CommandSourceStack> context, ServerPlayer player, int charges) throws CommandSyntaxException {
        Attunement attunement = attunementOf(StringArgumentType.getString(context, ATTUNEMENT));
        int count = Math.min(charges, CylinderSealData.MAX_CHARGES);
        giveSeal(player, attunement, count);
        context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.seal.give", player.getName(),
                attunement.displayName(), count, CylinderSealData.MAX_CHARGES), true);
        return 1;
    }

    private static Attunement attunementOf(String name) throws CommandSyntaxException {
        for (Attunement attunement : Attunement.values()) {
            if (attunement.getSerializedName().equals(name)) {
                return attunement;
            }
        }
        throw UNKNOWN_ATTUNEMENT.create(name);
    }

    /**
     * Gives the player a cylinder seal attuned to the attunement, with the charges, clamped to the seal's range. The seal goes in the
     * inventory, or is dropped at the feet of the player if the inventory is full.
     *
     * @return a copy of the seal that was given.
     */
    public static ItemStack giveSeal(ServerPlayer player, Attunement attunement, int charges) {
        ItemStack seal = ItemRegistry.CYLINDER_SEAL.get().withCharges(CylinderSealItem.create(attunement), charges);
        ItemStack given = seal.copy();
        if (!player.getInventory().add(seal)) {
            player.drop(seal, false);
        }
        return given;
    }
}
