// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic;

import com.klikli_dev.principiamagica.registry.RelicPayloadTypeRegistry;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Debug commands for encrusted relics, op level 2, under the {@code /principiamagica} root:
 * <ul>
 *     <li>{@code relic give <type> [<player>]}: gives an encrusted relic whose payload is rolled for the player, as a find would roll it,
 *     but only among the candidates of the type.</li>
 *     <li>{@code relic give_revealed <type> [<player>]}: gives the payload itself, unwrapped, as a dried relic does.</li>
 * </ul>
 * The types are {@code teaching_ostracon}, {@code formula_ostracon}, {@code weathered_decree}, {@code complete_decree}, {@code cylinder_seal}
 * and {@code random}, which rolls any type as a find does. A type with no candidate for the player, e.g. a decree tablet with no open
 * decree, gives nothing and says so. Giving a relic counts as finding one, see {@link RelicFind#discover}.
 */
public final class RelicCommands {

    private static final String TYPE = "type";
    private static final String PLAYER = "player";
    private static final String RANDOM = "random";

    /**
     * Any profile that always finds, for the random type. The find chance is not part of a debug give.
     */
    private static final FindProfile ALWAYS = new FindProfile(1.0, Map.of());

    private static final Map<String, Supplier<RelicPayloadType<?>>> TYPES = new LinkedHashMap<>();

    static {
        TYPES.put("teaching_ostracon", RelicPayloadTypeRegistry.TEACHING_OSTRACON::get);
        TYPES.put("formula_ostracon", RelicPayloadTypeRegistry.FORMULA_OSTRACON::get);
        TYPES.put("weathered_decree", RelicPayloadTypeRegistry.WEATHERED_DECREE::get);
        TYPES.put("complete_decree", RelicPayloadTypeRegistry.COMPLETE_DECREE::get);
        TYPES.put("cylinder_seal", RelicPayloadTypeRegistry.CYLINDER_SEAL::get);
    }

    private static final DynamicCommandExceptionType UNKNOWN_TYPE = new DynamicCommandExceptionType(
            name -> Component.translatable("command.principiamagica.relic.unknown_type", name.toString()));

    private RelicCommands() {
    }

    /**
     * @return the {@code relic} literal with its subcommands, to be added to the {@code principiamagica} root.
     */
    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("relic")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("give").then(typeArgument(false)))
                .then(Commands.literal("give_revealed").then(typeArgument(true)));
    }

    /**
     * @return the type argument with its player argument. Without a player, the command gives the relic to the player who runs it.
     */
    private static RequiredArgumentBuilder<CommandSourceStack, String> typeArgument(boolean revealed) {
        return Commands.argument(TYPE, StringArgumentType.word())
                .suggests((context, builder) -> SharedSuggestionProvider.suggest(suggestedTypes(), builder))
                .executes(context -> give(context, context.getSource().getPlayerOrException(), revealed))
                .then(Commands.argument(PLAYER, EntityArgument.player())
                        .executes(context -> give(context, EntityArgument.getPlayer(context, PLAYER), revealed)));
    }

    private static List<String> suggestedTypes() {
        List<String> names = new ArrayList<>(TYPES.keySet());
        names.add(RANDOM);
        return names;
    }

    private static int give(CommandContext<CommandSourceStack> context, ServerPlayer player, boolean revealed) throws CommandSyntaxException {
        String name = StringArgumentType.getString(context, TYPE);
        RelicPayloadType<?> type = typeOf(name);
        Optional<ItemStack> given = revealed ? giveRevealed(player, type, player.getRandom()) : giveRelic(player, type, player.getRandom());
        if (given.isEmpty()) {
            context.getSource().sendFailure(Component.translatable("command.principiamagica.relic.no_candidate", player.getName(), name));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.translatable(
                revealed ? "command.principiamagica.relic.give_revealed" : "command.principiamagica.relic.give",
                player.getName(), given.get().getHoverName()), true);
        return 1;
    }

    /**
     * @return the payload type of the name, or null for the random type. The name is checked against the types of the command.
     */
    private static @Nullable RelicPayloadType<?> typeOf(String name) throws CommandSyntaxException {
        if (RANDOM.equals(name)) {
            return null;
        }
        Supplier<RelicPayloadType<?>> type = TYPES.get(name);
        if (type == null) {
            throw UNKNOWN_TYPE.create(name);
        }
        return type.get();
    }

    /**
     * Gives the player an encrusted relic holding a payload of the type, rolled for the player. The type null rolls any type, as a find does.
     *
     * @return a copy of the relic that was given, or empty if the type has no candidate for the player.
     */
    public static Optional<ItemStack> giveRelic(ServerPlayer player, @Nullable RelicPayloadType<?> type, RandomSource random) {
        return roll(player, type, random).map(payload -> {
            ItemStack relic = EncrustedRelicItem.create(payload);
            ItemStack given = relic.copy();
            give(player, relic);
            RelicFind.discover(player);
            return given;
        });
    }

    /**
     * Gives the player the payload of the type, unwrapped: the item a dried relic would give, rolled for the player. The type null rolls any type.
     *
     * @return a copy of the item that was given, or empty if the type has no candidate for the player.
     */
    public static Optional<ItemStack> giveRevealed(ServerPlayer player, @Nullable RelicPayloadType<?> type, RandomSource random) {
        return roll(player, type, random).map(payload -> {
            ItemStack item = payload.unwrap();
            ItemStack given = item.copy();
            give(player, item);
            return given;
        });
    }

    private static Optional<RelicPayload> roll(ServerPlayer player, @Nullable RelicPayloadType<?> type, RandomSource random) {
        if (type == null) {
            return RelicFinds.roll(player, ALWAYS, random);
        }
        return RelicFinds.rollOfType(player, type, random);
    }

    /**
     * Puts the stack in the inventory, or drops it at the feet of the player if the inventory is full.
     */
    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }
}
