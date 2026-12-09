// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.readings;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Offering;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.libation.slab.OfferingDissolvedEvent;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageSyncReadings;
import com.klikli_dev.principiamagica.registry.AttachmentTypeRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side knowledge of the principles: which items a player has read.
 * <p>
 * Reading an item records the item and every item whose offering is identical to its offering, the same chain and tier, so one scan reads
 * the whole tag: reading one log reads every log. Profane items have no offering and cannot be read. A reading used at a Scribe's Desk is
 * spent once, for good, see {@link #spend}. Creative players record nothing, they see every chain on the client, see the client readings
 * cache.
 */
public final class Readings {

    private Readings() {
    }

    /**
     * The result of reading an item.
     */
    public enum ReadResult {
        /**
         * The item and its equivalents were recorded now.
         */
        NEW,
        /**
         * The item was read before, or the player is in creative mode and nothing is recorded.
         */
        ALREADY_KNOWN,
        /**
         * The item has no offering, so there is nothing to read.
         */
        PROFANE
    }

    /**
     * @return the readings of the player.
     */
    public static ReadingsData data(Player player) {
        return player.getData(AttachmentTypeRegistry.READINGS.get());
    }

    /**
     * @return true if the player has read the item. Does not look at the creative mode, that is a display rule of the client.
     */
    public static boolean isRead(Player player, Item item) {
        return data(player).isRead(itemId(item));
    }

    /**
     * @return the chains of the read items, each chain once. Items that are read but no longer have an offering are left out. A spent
     *         chain is still known, it is only no longer usable at a desk, so callers that offer readings filter it out themselves.
     */
    public static Set<Chain> knownChains(Player player) {
        Set<Chain> chains = new LinkedHashSet<>();
        for (Identifier id : data(player).readItems()) {
            itemById(id).flatMap(Offerings::get).ifPresent(offering -> chains.add(offering.chain()));
        }
        return chains;
    }

    /**
     * @return the chains of the readings the player has spent at a desk. They stay known, and are never usable again.
     */
    public static Set<Chain> spentChains(Player player) {
        return data(player).spentChains();
    }

    /**
     * @return true if the chain is a spent reading of the player.
     */
    public static boolean isSpent(Player player, Chain chain) {
        return data(player).isSpent(chain);
    }

    /**
     * Spends a reading of the player: its chain is recorded as spent, for every papyrus, forever. Reading an item with the same chain
     * again does not un-spend it. Creative players record nothing, like readings.
     *
     * @return true if the chain was spent now.
     */
    public static boolean spend(ServerPlayer player, Chain chain) {
        if (player.isCreative()) {
            return false;
        }
        ReadingsData data = data(player);
        ReadingsData next = data.withSpent(List.of(chain));
        if (next.equals(data)) {
            return false;
        }
        player.setData(AttachmentTypeRegistry.READINGS.get(), next);
        syncSpent(player, List.of(chain));
        return true;
    }

    /**
     * Reads the item of the stack for the player. A profane item is refused. Creative players record nothing, and get
     * {@link ReadResult#ALREADY_KNOWN} since they see everything.
     *
     * @return the outcome of the reading. The readings are changed only for {@link ReadResult#NEW}.
     */
    public static ReadResult read(ServerPlayer player, ItemStack stack) {
        if (Offerings.get(stack).isEmpty()) {
            return ReadResult.PROFANE;
        }
        if (player.isCreative()) {
            return ReadResult.ALREADY_KNOWN;
        }

        Item item = stack.getItem();
        ReadingsData data = data(player);
        if (data.isRead(itemId(item))) {
            return ReadResult.ALREADY_KNOWN;
        }
        Set<Identifier> equivalents = equivalentItemIds(item);
        player.setData(AttachmentTypeRegistry.READINGS.get(), data.withRead(equivalents));
        syncAdded(player, equivalents);
        return ReadResult.NEW;
    }

    /**
     * @return the formatted chain of the item, for server messages that report a new reading: the chain itself, with no unknown-principle
     * hiding, unlike the client display of {@code ClientReadings#chainText}.
     */
    public static Optional<Component> chainText(Item item) {
        return Offerings.get(item).map(offering -> offering.chain().text());
    }

    /**
     * Builds the message that reports a new reading of the item: its name and its formatted chain. The kin text is used when the item has
     * equivalents, so one reading recorded more than the item itself.
     *
     * @param key    the translation key for an item without equivalents, with two arguments: the item, then the chain.
     * @param kinKey the translation key when the item also read its kin.
     * @return the message.
     */
    public static Component newReadingMessage(Item item, String key, String kinKey) {
        Component chain = chainText(item).orElse(Component.empty());
        return Component.translatable(equivalentItemIds(item).size() > 1 ? kinKey : key, item.getName(new ItemStack(item)), chain);
    }

    /**
     * Tells the player in the action bar that the item was read now, naming it and showing its chain. Does nothing unless the result is new.
     */
    public static void announceNewReading(ServerPlayer player, Item item, ReadResult result) {
        if (result == ReadResult.NEW) {
            player.sendOverlayMessage(newReadingMessage(item, "message.principiamagica.readings.read", "message.principiamagica.readings.read_kin"));
        }
    }

    /**
     * Sends all the readings and spent chains to the player, which replaces what the client knows. Used on login, respawn and a change of
     * dimension.
     */
    public static void syncFull(ServerPlayer player) {
        ReadingsData data = data(player);
        Networking.sendTo(player, new MessageSyncReadings(true, List.copyOf(data.readItems()), List.copyOf(data.spentChains())));
    }

    /**
     * Sends the items that were read now, as a delta.
     */
    private static void syncAdded(ServerPlayer player, Collection<Identifier> items) {
        Networking.sendTo(player, new MessageSyncReadings(false, List.copyOf(items), List.of()));
    }

    /**
     * Sends the chains that were spent now, as a delta.
     */
    private static void syncSpent(ServerPlayer player, Collection<Chain> chains) {
        Networking.sendTo(player, new MessageSyncReadings(false, List.of(), List.copyOf(chains)));
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncFull(player);
        }
    }

    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncFull(player);
        }
    }

    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncFull(player);
        }
    }

    /**
     * @return the ids of every item whose offering is identical to the offering of the item, the item included. Empty for a profane item.
     */
    public static Set<Identifier> equivalentItemIds(Item item) {
        Set<Identifier> ids = new LinkedHashSet<>();
        Optional<Offering> target = Offerings.get(item);
        if (target.isEmpty()) {
            return ids;
        }
        for (Item candidate : BuiltInRegistries.ITEM) {
            if (Offerings.get(candidate).filter(target.get()::equals).isPresent()) {
                ids.add(itemId(candidate));
            }
        }
        return ids;
    }

    /**
     * Debug: records the item and its equivalents, whatever the game mode of the player.
     *
     * @return true if the readings changed.
     */
    public static boolean add(ServerPlayer player, Item item) {
        if (Offerings.get(item).isEmpty()) {
            return false;
        }
        ReadingsData data = data(player);
        ReadingsData next = data.withRead(equivalentItemIds(item));
        player.setData(AttachmentTypeRegistry.READINGS.get(), next);
        return !next.equals(data);
    }

    /**
     * Debug: removes the reading of the item only, its equivalents stay read.
     *
     * @return true if the readings changed.
     */
    public static boolean remove(ServerPlayer player, Item item) {
        ReadingsData data = data(player);
        ReadingsData next = data.withoutRead(itemId(item));
        player.setData(AttachmentTypeRegistry.READINGS.get(), next);
        return !next.equals(data);
    }

    /**
     * Debug: removes every reading, and every spent chain with them. The {@code readings clear} and {@code readings reset} commands both
     * go through here, so a reset-readings command always clears the spent readings too.
     */
    public static void clear(ServerPlayer player) {
        player.setData(AttachmentTypeRegistry.READINGS.get(), data(player).withoutReadItems());
    }

    /**
     * Debug: reads every item with an offering.
     *
     * @return the number of items that were not read before.
     */
    public static int fill(ServerPlayer player) {
        Set<Identifier> offerable = new LinkedHashSet<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (Offerings.get(item).isPresent()) {
                offerable.add(itemId(item));
            }
        }
        ReadingsData data = data(player);
        ReadingsData next = data.withRead(offerable);
        player.setData(AttachmentTypeRegistry.READINGS.get(), next);
        return next.readItems().size() - data.readItems().size();
    }

    /**
     * Reads the item of an offering that dissolved in a slab a player put by hand, see {@link OfferingDissolvedEvent}. Items fed by a hopper or
     * a pipe have no owner and read nothing. An owner who is offline reads nothing either.
     */
    public static void onOfferingDissolved(OfferingDissolvedEvent event) {
        UUID owner = event.getOwner();
        if (owner == null || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
        if (player != null) {
            ItemStack stack = event.getStack();
            announceNewReading(player, stack.getItem(), read(player, stack));
        }
    }

    /**
     * @return the registry id of the item.
     */
    public static Identifier itemId(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    private static Optional<Item> itemById(Identifier id) {
        return BuiltInRegistries.ITEM.getOptional(id);
    }
}
