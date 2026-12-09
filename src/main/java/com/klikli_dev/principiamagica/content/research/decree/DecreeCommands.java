// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.decree;

import com.klikli_dev.principiamagica.content.readings.Readings;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceKeyArgument;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * Debug commands for decrees, op level 2, under the {@code /principiamagica} root:
 * <ul>
 *     <li>{@code decree give <player> <decree>}: gives a fresh, unsolved note with the player's seed for the decree.</li>
 *     <li>{@code decree give <player> <decree> random}: the same, with a random seed, for other gap layouts.</li>
 *     <li>{@code decree reset <player> [<decree>]}: rewinds the decree's book entry to its note stage, so a note can be bought again, and takes
 *     the decree's fact back, which locks the book entries that require it. Without a decree, every decree is reset.</li>
 * </ul>
 * The decree argument suggests the decrees of the datapack registry. The tree is attached to the root by the readings commands.
 */
public final class DecreeCommands {

    private static final String PLAYER = "player";
    private static final String DECREE = "decree";

    private static final DynamicCommandExceptionType UNKNOWN_DECREE = new DynamicCommandExceptionType(
            id -> Component.translatable("command.principiamagica.decree.unknown", id.toString()));

    private DecreeCommands() {
    }

    /**
     * @return the {@code decree} literal with its subcommands, to be added to the {@code principiamagica} root.
     */
    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("decree")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("give")
                        .then(Commands.argument(PLAYER, EntityArgument.player())
                                .then(Commands.argument(DECREE, ResourceKeyArgument.key(PrincipiaMagicaRegistries.Keys.DECREE))
                                        .executes(context -> give(context, false))
                                        .then(Commands.literal("random")
                                                .executes(context -> give(context, true))))))
                .then(Commands.literal("reset")
                        .then(Commands.argument(PLAYER, EntityArgument.player())
                                .executes(DecreeCommands::resetAll)
                                .then(Commands.argument(DECREE, ResourceKeyArgument.key(PrincipiaMagicaRegistries.Keys.DECREE))
                                        .executes(DecreeCommands::resetOne))));
    }

    private static int give(CommandContext<CommandSourceStack> context, boolean randomSeed) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        ResourceKey<Decree> key = resolve(context);
        Optional<Decree> decree = decreeOf(player, key);
        if (decree.isEmpty()) {
            throw UNKNOWN_DECREE.create(key.identifier());
        }
        long seed = randomSeed ? RandomSource.create().nextLong() : DecreeGaps.seedFor(player.getUUID(), key.identifier());
        ItemStack note = giveNote(player, decree.get(), key.identifier(), seed);
        context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.decree.give",
                Component.translatable(Util.makeDescriptionId("decree", key.identifier())), player.getName(),
                randomSeed ? Component.translatable("command.principiamagica.decree.random_seed") : Component.literal(Long.toString(seed))), true);
        return note.getCount();
    }

    private static int resetAll(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        List<Holder.Reference<Decree>> decrees = player.level().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.DECREE).listElements().toList();
        for (Holder.Reference<Decree> decree : decrees) {
            resetDecree(player, decree.key().identifier(), decree.value().fact());
        }
        context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.decree.reset_all", decrees.size(), player.getName()), true);
        return decrees.size();
    }

    private static int resetOne(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        ResourceKey<Decree> key = resolve(context);
        Decree decree = decreeOf(player, key).orElseThrow(() -> UNKNOWN_DECREE.create(key.identifier()));
        resetDecree(player, key.identifier(), decree.fact());
        context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.decree.reset",
                Component.translatable(Util.makeDescriptionId("decree", key.identifier())), player.getName()), true);
        return 1;
    }

    private static ResourceKey<Decree> resolve(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return ResourceKeyArgument.getRegistryKey(context, DECREE, PrincipiaMagicaRegistries.Keys.DECREE, UNKNOWN_DECREE);
    }

    private static Optional<Decree> decreeOf(ServerPlayer player, ResourceKey<Decree> key) {
        return player.level().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.DECREE).get(key).map(Holder.Reference::value);
    }

    /**
     * Gives the player a fresh, unsolved note for the decree, in the inventory or dropped at their feet if the inventory is full.
     *
     * @return the note.
     */
    public static ItemStack giveNote(ServerPlayer player, Decree decree, Identifier id, long seed) {
        ItemStack note = DecreeNoteItem.create(DecreeNoteData.fresh(id, seed, DecreeGaps.positions(decree, seed)));
        if (!player.getInventory().add(note)) {
            player.drop(note, false);
        }
        return note;
    }

    /**
     * Forgets that the decree was solved: its note stage is current again, so the player can buy another note, and the decree's fact is taken
     * back. The book entries that the fact gated are locked again.
     */
    public static void resetDecree(ServerPlayer player, Identifier decree, Identifier fact) {
        DecreeProgression.resetNoteStages(player, decree);
        DecreeProgression.revoke(player, fact);
    }

    /**
     * Takes every decree fact back, and rewinds the book stages that hand out the notes. Used by the full readings reset.
     */
    public static void resetAllDecrees(ServerPlayer player) {
        for (Holder.Reference<Decree> decree : player.level().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.DECREE).listElements().toList()) {
            DecreeProgression.resetNoteStages(player, decree.key().identifier());
            DecreeProgression.revoke(player, decree.value().fact());
        }
    }
}
