// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.seshta;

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
 * Debug commands for seshta, op level 2, under the {@code /principiamagica} root:
 * <ul>
 *     <li>{@code seshta give <player> <seshta>}: gives a fresh, unsolved papyrus with the player's seed for the seshta.</li>
 *     <li>{@code seshta give <player> <seshta> random}: the same, with a random seed, for other gap layouts.</li>
 *     <li>{@code seshta reset <player> [<seshta>]}: rewinds the seshta's book entry to its papyrus stage, so a papyrus can be bought again, and takes
 *     the seshta's fact back, which locks the book entries that require it. Without a seshta, every seshta is reset.</li>
 * </ul>
 * The seshta argument suggests the seshta of the datapack registry. The tree is attached to the root by the readings commands.
 */
public final class SeshtaCommands {

    private static final String PLAYER = "player";
    private static final String SESHTA = "seshta";

    private static final DynamicCommandExceptionType UNKNOWN_SESHTA = new DynamicCommandExceptionType(
            id -> Component.translatable("command.principiamagica.seshta.unknown", id.toString()));

    private SeshtaCommands() {
    }

    /**
     * @return the {@code seshta} literal with its subcommands, to be added to the {@code principiamagica} root.
     */
    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("seshta")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("give")
                        .then(Commands.argument(PLAYER, EntityArgument.player())
                                .then(Commands.argument(SESHTA, ResourceKeyArgument.key(PrincipiaMagicaRegistries.Keys.SESHTA))
                                        .executes(context -> give(context, false))
                                        .then(Commands.literal("random")
                                                .executes(context -> give(context, true))))))
                .then(Commands.literal("reset")
                        .then(Commands.argument(PLAYER, EntityArgument.player())
                                .executes(SeshtaCommands::resetAll)
                                .then(Commands.argument(SESHTA, ResourceKeyArgument.key(PrincipiaMagicaRegistries.Keys.SESHTA))
                                        .executes(SeshtaCommands::resetOne))));
    }

    private static int give(CommandContext<CommandSourceStack> context, boolean randomSeed) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        ResourceKey<Seshta> key = resolve(context);
        Optional<Seshta> seshta = seshtaOf(player, key);
        if (seshta.isEmpty()) {
            throw UNKNOWN_SESHTA.create(key.identifier());
        }
        long seed = randomSeed ? RandomSource.create().nextLong() : SeshtaGaps.seedFor(player.getUUID(), key.identifier());
        ItemStack papyrus = givePapyrus(player, seshta.get(), key.identifier(), seed);
        context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.seshta.give",
                Component.translatable(Util.makeDescriptionId("seshta", key.identifier())), player.getName(),
                randomSeed ? Component.translatable("command.principiamagica.seshta.random_seed") : Component.literal(Long.toString(seed))), true);
        return papyrus.getCount();
    }

    private static int resetAll(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        List<Holder.Reference<Seshta>> seshtas = player.level().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.SESHTA).listElements().toList();
        for (Holder.Reference<Seshta> seshta : seshtas) {
            resetSeshta(player, seshta.key().identifier(), seshta.value().fact());
        }
        context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.seshta.reset_all", seshtas.size(), player.getName()), true);
        return seshtas.size();
    }

    private static int resetOne(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, PLAYER);
        ResourceKey<Seshta> key = resolve(context);
        Seshta seshta = seshtaOf(player, key).orElseThrow(() -> UNKNOWN_SESHTA.create(key.identifier()));
        resetSeshta(player, key.identifier(), seshta.fact());
        context.getSource().sendSuccess(() -> Component.translatable("command.principiamagica.seshta.reset",
                Component.translatable(Util.makeDescriptionId("seshta", key.identifier())), player.getName()), true);
        return 1;
    }

    private static ResourceKey<Seshta> resolve(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return ResourceKeyArgument.getRegistryKey(context, SESHTA, PrincipiaMagicaRegistries.Keys.SESHTA, UNKNOWN_SESHTA);
    }

    private static Optional<Seshta> seshtaOf(ServerPlayer player, ResourceKey<Seshta> key) {
        return player.level().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.SESHTA).get(key).map(Holder.Reference::value);
    }

    /**
     * Gives the player a fresh, unsolved papyrus for the seshta, in the inventory or dropped at their feet if the inventory is full.
     *
     * @return the papyrus.
     */
    public static ItemStack givePapyrus(ServerPlayer player, Seshta seshta, Identifier id, long seed) {
        ItemStack papyrus = SeshtaPapyrusItem.create(SeshtaPapyrusData.fresh(id, seed, SeshtaGaps.positions(seshta, seed)));
        if (!player.getInventory().add(papyrus)) {
            player.drop(papyrus, false);
        }
        return papyrus;
    }

    /**
     * Forgets that the seshta was solved: its papyrus stage is current again, so the player can buy another papyrus, and the seshta's fact is taken
     * back. The book entries that the fact gated are locked again.
     */
    public static void resetSeshta(ServerPlayer player, Identifier seshta, Identifier fact) {
        SeshtaProgression.resetPapyrusStages(player, seshta);
        SeshtaProgression.revoke(player, fact);
    }

    /**
     * Takes every seshta fact back, and rewinds the book stages that hand out the papyruses. Used by the full readings reset.
     */
    public static void resetAllSeshtas(ServerPlayer player) {
        for (Holder.Reference<Seshta> seshta : player.level().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.SESHTA).listElements().toList()) {
            SeshtaProgression.resetPapyrusStages(player, seshta.key().identifier());
            SeshtaProgression.revoke(player, seshta.value().fact());
        }
    }
}
