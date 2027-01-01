// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.tag;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.item.AxiomItem;
import com.klikli_dev.principiamagica.content.kernel.OreKernels;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.vessel.NemsetJarBlock;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ItemTagsProvider;

import java.util.concurrent.CompletableFuture;

public class PrincipiaMagicaItemTagsProvider extends ItemTagsProvider {
    /**
     * The common brass ingot tag, which is also part of c:ingots.
     */
    private static final TagKey<Item> INGOTS_BRASS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "ingots/brass"));
    private static final TagKey<Item> INGOTS_ELECTRUM = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "ingots/electrum"));
    private static final TagKey<Item> NUGGETS_BRASS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "nuggets/brass"));
    private static final TagKey<Item> STORAGE_BLOCKS_BRASS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "storage_blocks/brass"));

    /**
     * Raw meat and raw fish together, for the natron preserving recipes.
     */
    public static final TagKey<Item> RAW_MEAT_OR_FISH = TagKey.create(Registries.ITEM, PrincipiaMagica.loc("raw_meat_or_fish"));

    public PrincipiaMagicaItemTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, lookupProvider, PrincipiaMagica.MODID);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        this.tag(AxiomItem.AXIOMS)
                .add(ItemRegistry.AXIOM_OF_HARVEST.get())
                .add(ItemRegistry.AXIOM_OF_FELLING.get())
                .add(ItemRegistry.AXIOM_OF_STORAGE.get())
                .add(ItemRegistry.AXIOM_OF_CRAFTING.get());

        // The gauge joins the spouts here only so that a container lets its placement through its item use, like a spout.
        this.tag(LibationUtils.SPOUTS)
                .add(ItemRegistry.LIBATION_SPOUT.get())
                .add(ItemRegistry.VESSEL_TAP.get())
                .add(ItemRegistry.PRINCIPLE_GAUGE.get());

        this.tag(NemsetJarBlock.CORNERS)
                .addTag(Tags.Items.DYES_BLUE)
                .add(Items.LAPIS_LAZULI);

        this.tag(RAW_MEAT_OR_FISH)
                .addTag(Tags.Items.FOODS_RAW_MEAT)
                .addTag(Tags.Items.FOODS_RAW_FISH);

        var oreKernels = this.tag(OreKernels.ITEM_TAG);
        for (var kernel : ItemRegistry.ORE_KERNELS) {
            oreKernels.add(kernel.get());
        }

        this.tag(INGOTS_BRASS)
                .add(ItemRegistry.BRASS_INGOT.get());

        this.tag(INGOTS_ELECTRUM)
                .add(ItemRegistry.ELECTRUM_INGOT.get());

        this.tag(Tags.Items.INGOTS)
                .addTag(INGOTS_BRASS)
                .addTag(INGOTS_ELECTRUM);

        this.tag(NUGGETS_BRASS)
                .add(ItemRegistry.BRASS_NUGGET.get());

        this.tag(Tags.Items.NUGGETS)
                .addTag(NUGGETS_BRASS);

        this.tag(STORAGE_BLOCKS_BRASS)
                .add(ItemRegistry.BRASS_BLOCK.get());

        this.tag(Tags.Items.STORAGE_BLOCKS)
                .addTag(STORAGE_BLOCKS_BRASS);
    }
}
