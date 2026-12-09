// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.readings.client;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.network.messages.MessageSyncReadings;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client copy of the items the player has read and of the reading chains the player has spent, kept in sync by
 * {@link MessageSyncReadings}. Only the ids are kept here: the offerings come from the synced offerings data map, so the client needs
 * nothing else to decide what to show.
 * <p>
 * Creative players see every chain, for display only: the server records nothing for them.
 */
public final class ClientReadings {

    private static final Set<Identifier> READ = ConcurrentHashMap.newKeySet();
    private static final Set<Chain> SPENT = ConcurrentHashMap.newKeySet();

    private ClientReadings() {
    }

    /**
     * Applies a sync: a full sync replaces the items and the spent chains, a delta adds them.
     */
    public static void accept(MessageSyncReadings message) {
        if (message.replace()) {
            READ.clear();
            SPENT.clear();
        }
        READ.addAll(message.items());
        SPENT.addAll(message.spentChains());
    }

    /**
     * @return true if the chain is a spent reading, used up at a desk.
     */
    public static boolean isSpent(Chain chain) {
        return SPENT.contains(chain);
    }

    /**
     * @return the chains of the spent readings, each chain once.
     */
    public static List<Chain> spentChains() {
        return List.copyOf(SPENT);
    }

    /**
     * @return the chains of the items the player has read, each chain once. Used by the Scribe's Desk screen to list the readings.
     */
    public static List<Chain> knownChains() {
        Set<Chain> chains = new LinkedHashSet<>();
        for (Identifier id : READ) {
            BuiltInRegistries.ITEM.getOptional(id).flatMap(Offerings::get).ifPresent(offering -> chains.add(offering.chain()));
        }
        return List.copyOf(chains);
    }

    /**
     * @return the names of the read items whose offering is the chain, for the readings tooltips. Empty if no read item has the chain.
     */
    public static List<Component> sourcesOf(Chain chain) {
        List<Component> names = new ArrayList<>();
        for (Identifier id : READ) {
            BuiltInRegistries.ITEM.getOptional(id)
                    .filter(item -> Offerings.get(item).filter(offering -> offering.chain().equals(chain)).isPresent())
                    .ifPresent(item -> names.add(new ItemStack(item).getHoverName()));
        }
        names.sort((a, b) -> a.getString().compareTo(b.getString()));
        return names;
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        READ.clear();
        SPENT.clear();
    }

    /**
     * @return true if the chain of the item may be shown: the player has read the item, or is in creative mode.
     */
    public static boolean knows(Item item) {
        Player player = Minecraft.getInstance().player;
        if (player != null && player.isCreative()) {
            return true;
        }
        return READ.contains(BuiltInRegistries.ITEM.getKey(item));
    }

    /**
     * The chain of an item for display: the chain if the player knows the item, otherwise "Unknown Principle" with the number of links.
     *
     * @return the text, or empty if the item has no offering. A profane item has no chain to show.
     */
    public static Optional<Component> chainText(Item item) {
        return Offerings.get(item).map(offering -> knows(item)
                ? offering.chain().text()
                : unknownText(offering.chain()));
    }

    /**
     * @return "Unknown Principle ×N", N being the number of links of the chain.
     */
    public static Component unknownText(Chain chain) {
        return Component.translatable("tooltip.principiamagica.unknown_principle", chain.length());
    }
}
