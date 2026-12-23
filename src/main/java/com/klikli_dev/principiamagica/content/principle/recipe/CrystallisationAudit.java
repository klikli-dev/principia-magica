// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.principle.recipe;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.kernel.OreKernels;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Checks the crystallisation recipes when the datapacks reload, and logs a warning for recipes that break the design rules:
 * <ul>
 *     <li>two recipes without a seed for the same chain make different results, the chain must identify one result. Seeded recipes may share
 *     a chain, the seed picks the result</li>
 *     <li>the Ka is below the cost factor: without a seed, the Ka must be at least twice the dissolved Ka of the result; with a seed, it must
 *     be at least the dissolved Ka of the result minus the dissolved Ka of the seed</li>
 * </ul>
 * The dissolved Ka of an item is its tier Ka from the offerings data map, times its count. Items without an offering are skipped. A seed
 * of several items is checked against its cheapest item with an offering.
 */
public final class CrystallisationAudit {

    private static final Logger LOGGER = LogUtils.getLogger();

    private CrystallisationAudit() {
    }

    /**
     * Audits once the server has started with its datapacks, so that the warnings show on world load too.
     */
    public static void onServerStarted(ServerStartedEvent event) {
        audit(event.getServer().getRecipeManager());
    }

    /**
     * Audits on the datapack reload broadcast, which the reload command sends without a player. Syncs to single players are not audited again.
     */
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() != null) {
            return;
        }
        MinecraftServer server = event.getPlayerList().getServer();
        audit(server.getRecipeManager());
    }

    /**
     * Logs a warning for each rule a crystallisation recipe breaks. Recipes are not changed.
     *
     * @param manager the recipe manager with the loaded recipes.
     */
    public static void audit(RecipeManager manager) {
        Map<Chain, Item> resultByChain = new HashMap<>();
        List<CrystallisationRecipe> recipes = new ArrayList<>();
        for (RecipeHolder<?> holder : manager.getRecipes()) {
            if (!(holder.value() instanceof CrystallisationRecipe recipe)) {
                continue;
            }
            recipes.add(recipe);
            ItemStack result = recipe.result().create();
            Item item = result.getItem();

            // Only the unseeded recipes need their chain to identify the result: a seed picks the result of a shared chain, as the
            // ore kernels of several metals share the chain of shard.
            if (recipe.seed().isEmpty()) {
                Item previous = resultByChain.putIfAbsent(recipe.chain(), item);
                if (previous != null && previous != item) {
                    LOGGER.warn("Crystallisation recipes for the chain {} make different results: {} and {}", recipe.chain().text().getString(), previous, item);
                }
            }

            checkCostFactor(holder, recipe, result);
        }
        OreKernels.refreshActive(OreKernels.Side.SERVER, recipes);
        LOGGER.info("Ore kernels with a crystallisation recipe: {}", OreKernels.activeKernels(OreKernels.Side.SERVER).stream()
                .map(item -> BuiltInRegistries.ITEM.getKey(item).getPath()).sorted().toList());
        LOGGER.debug("Loaded ore kernel recipes: {}", manager.getRecipes().stream()
                .map(holder -> holder.id().identifier().getPath()).filter(path -> path.contains("ore_kernel")).sorted().toList());
    }

    private static void checkCostFactor(RecipeHolder<?> holder, CrystallisationRecipe recipe, ItemStack result) {
        int resultKa = dissolvedKa(result.getItem(), result.getCount());
        if (resultKa < 0) {
            return;
        }
        if (recipe.seed().isEmpty()) {
            if (recipe.ka() < 2 * resultKa) {
                LOGGER.warn("Crystallisation {} takes {} Ka for {}, below twice its dissolved {} Ka", holder.id(), recipe.ka(), result, resultKa);
            }
            return;
        }

        Optional<Integer> seedKa = cheapestSeedKa(recipe.seed().get());
        if (seedKa.isEmpty()) {
            return;
        }
        if (recipe.ka() < resultKa - seedKa.get()) {
            LOGGER.warn("Crystallisation {} takes {} Ka for {}, below its dissolved {} Ka minus the seed's {} Ka",
                    holder.id(), recipe.ka(), result, resultKa, seedKa.get());
        }
    }

    /**
     * The seed Ka the cost rule is checked against: the lowest Ka of the seed items that have an offering. The rule is strictest for
     * the cheapest seed, so every item of the seed must pass it. Items without an offering are skipped.
     *
     * @return the lowest Ka, or empty if no item of the seed has an offering.
     */
    private static Optional<Integer> cheapestSeedKa(Ingredient seed) {
        return seed.items()
                .map(holder -> dissolvedKa(holder.value(), 1))
                .filter(ka -> ka >= 0)
                .min(Integer::compare);
    }

    /**
     * @return the Ka the items dissolve into, or -1 if the item has no offering.
     */
    private static int dissolvedKa(Item item, int count) {
        Optional<Integer> ka = Offerings.get(item).map(offering -> offering.tier().ka() * count);
        return ka.orElse(-1);
    }
}
