// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.kernel;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The ore kernels: the seeds of metals. A kernel is crystallised in the Imbuing Trough from raw ore or ore, and smelts into an ingot of its
 * metal. There is one kernel item per metal, named {@code ore_kernel_<metal>}.
 * <p>
 * The recipes that crystallise and smelt the kernels are data: their seeds and ingots are tags of other mods for most metals, so they are
 * written by datagen and gated on the tags being non-empty, see {@code OreKernelRecipeProvider}.
 */
public final class OreKernels {

    /**
     * The item tag of all ore kernels, for the creative tab and for the JEI and book lists.
     */
    public static final TagKey<Item> ITEM_TAG = TagKey.create(Registries.ITEM, PrincipiaMagica.loc("ore_kernels"));

    /**
     * A metal with an ore kernel.
     *
     * @param name      the name of the metal, the kernel item is {@code ore_kernel_<name>}.
     * @param primary   the ARGB colour of the metal layer of the kernel.
     * @param highlight the ARGB colour of the highlight layer of the kernel.
     */
    public record Metal(String name, int primary, int highlight) {
    }

    /**
     * The metals in registry order. The colours are the layers of the kernel model, see {@code OreKernelModels}.
     */
    public static final List<Metal> METALS = List.of(
            new Metal("iron", 0xFFC9C9C9, 0xFFF0F0F0),
            new Metal("copper", 0xFFE07A4E, 0xFFF6B08A),
            new Metal("gold", 0xFFF5C842, 0xFFFFF3A0),
            new Metal("tin", 0xFFB8C4CC, 0xFFE6EEF2),
            new Metal("lead", 0xFF6C6F8A, 0xFFA3A6C2),
            new Metal("silver", 0xFFC8D4E0, 0xFFF4F8FC),
            new Metal("nickel", 0xFFC9C7A0, 0xFFEEECD0),
            new Metal("zinc", 0xFFA9B7B0, 0xFFDDE6E1),
            new Metal("osmium", 0xFF8DA6C2, 0xFFCFE0F0),
            new Metal("uranium", 0xFF6FAE4A, 0xFFB8E68F),
            new Metal("aluminum", 0xFFD6DCE0, 0xFFF7F9FA),
            new Metal("platinum", 0xFFA8D0E0, 0xFFE6F6FC)
    );

    private OreKernels() {
    }

    /**
     * @return the path of the kernel item of the metal, {@code ore_kernel_<name>}.
     */
    public static String itemName(Metal metal) {
        return "ore_kernel_" + metal.name();
    }

    /**
     * The side whose recipes an active set is computed from. An integrated server runs in the client's JVM, so the server and the client each
     * keep their own set, and neither clears the other's.
     */
    public enum Side {
        SERVER,
        CLIENT
    }

    /**
     * The kernels that some crystallisation recipe with a seed item makes, per side. Refreshed from the recipes, see {@link #refreshActive}.
     */
    private static volatile Set<Item> serverActive = Set.of();
    private static volatile Set<Item> clientActive = Set.of();

    private static Set<Item> active(Side side) {
        return side == Side.SERVER ? serverActive : clientActive;
    }

    /**
     * @return true if the item is an ore kernel.
     */
    public static boolean isKernel(Item item) {
        return item instanceof OreKernelItem;
    }

    /**
     * A kernel is active if a crystallisation recipe with a seed item that exists makes it. Only active kernels are listed in the creative tab,
     * JEI and the book, and only they can be the byproduct of a crystallisation.
     *
     * @param side the side whose recipes decide, see {@link Side}.
     * @return true if the item is not a kernel, or is an active kernel of the side.
     */
    public static boolean isAvailable(Side side, Item item) {
        return !isKernel(item) || active(side).contains(item);
    }

    /**
     * @param side the side whose active kernels are wanted, see {@link Side}.
     * @return the ore kernels that some crystallisation recipe with a seed of the side makes.
     */
    public static Set<Item> activeKernels(Side side) {
        return active(side).stream().filter(OreKernels::isKernel).collect(Collectors.toSet());
    }

    /**
     * @param side the side whose recipes decide, see {@link Side}.
     * @return true if the item is an ore kernel that some crystallisation recipe of the side makes.
     */
    public static boolean isActive(Side side, Item item) {
        return active(side).contains(item);
    }

    /**
     * The ingot a kernel smelts into: the ingot tag of the metal is resolved to one item, preferring the vanilla namespace, then this mod, then the
     * first other item. Resolved when the recipe loads, from the tag contents, so mods that add an ingot need no change here.
     *
     * @param ingots the items of the ingot tag, see {@link OreKernelSmeltingRecipe}.
     * @return the ingot as a result stack.
     */
    public static ItemStackTemplate ingotOf(HolderSet<Item> ingots) {
        Holder<Item> chosen = null;
        int chosenRank = Integer.MAX_VALUE;
        for (Holder<Item> ingot : ingots) {
            int rank = ingot.unwrapKey().map(key -> namespaceRank(key.identifier().getNamespace())).orElse(OTHER_NAMESPACE_RANK);
            if (rank < chosenRank) {
                chosen = ingot;
                chosenRank = rank;
            }
        }
        if (chosen == null) {
            throw new IllegalArgumentException("The ingot tag of an ore kernel has no items");
        }
        return new ItemStackTemplate(chosen, 1, DataComponentPatch.EMPTY);
    }

    private static final int OTHER_NAMESPACE_RANK = 2;

    private static int namespaceRank(String namespace) {
        return switch (namespace) {
            case "minecraft" -> 0;
            case PrincipiaMagica.MODID -> 1;
            default -> OTHER_NAMESPACE_RANK;
        };
    }

    /**
     * Recomputes the active kernels of a side from its crystallisation recipes. The server calls this on each reload, the client on each recipe
     * sync.
     *
     * @param side    the side the recipes belong to.
     * @param recipes the loaded crystallisation recipes.
     */
    public static void refreshActive(Side side, Collection<CrystallisationRecipe> recipes) {
        Set<Item> made = new HashSet<>();
        for (CrystallisationRecipe recipe : recipes) {
            if (recipe.seed().isEmpty() || recipe.seed().get().items().findAny().isEmpty()) {
                continue;
            }
            made.add(recipe.result().item().value());
        }
        if (side == Side.SERVER) {
            serverActive = Set.copyOf(made);
        } else {
            clientActive = Set.copyOf(made);
        }
    }
}
