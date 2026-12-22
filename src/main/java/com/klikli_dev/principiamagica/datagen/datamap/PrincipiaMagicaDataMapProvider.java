// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.datamap;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Offering;
import com.klikli_dev.principiamagica.content.chain.ValueTier;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.DataMapTypeRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.data.DataMapProvider;
import net.neoforged.neoforge.registries.datamaps.builtin.FurnaceFuel;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;

import java.util.concurrent.CompletableFuture;

public class PrincipiaMagicaDataMapProvider extends DataMapProvider {
    public PrincipiaMagicaDataMapProvider(PackOutput packOutput, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(packOutput, lookupProvider);
    }

    @Override
    protected void gather(HolderLookup.Provider provider) {
        // A pitch cake burns four times as long as coal.
        this.builder(NeoForgeDataMaps.FURNACE_FUELS)
                .add(ItemRegistry.PITCH_CAKE.get().builtInRegistryHolder(), new FurnaceFuel(6400), false);

        this.builder(DataMapTypeRegistry.LEAF_SAPLINGS)
                .add(Blocks.OAK_LEAVES.builtInRegistryHolder(), Items.OAK_SAPLING, false)
                .add(Blocks.SPRUCE_LEAVES.builtInRegistryHolder(), Items.SPRUCE_SAPLING, false)
                .add(Blocks.BIRCH_LEAVES.builtInRegistryHolder(), Items.BIRCH_SAPLING, false)
                .add(Blocks.JUNGLE_LEAVES.builtInRegistryHolder(), Items.JUNGLE_SAPLING, false)
                .add(Blocks.ACACIA_LEAVES.builtInRegistryHolder(), Items.ACACIA_SAPLING, false)
                .add(Blocks.DARK_OAK_LEAVES.builtInRegistryHolder(), Items.DARK_OAK_SAPLING, false)
                .add(Blocks.PALE_OAK_LEAVES.builtInRegistryHolder(), Items.PALE_OAK_SAPLING, false)
                .add(Blocks.CHERRY_LEAVES.builtInRegistryHolder(), Items.CHERRY_SAPLING, false)
                .add(Blocks.AZALEA_LEAVES.builtInRegistryHolder(), Items.AZALEA, false)
                .add(Blocks.FLOWERING_AZALEA_LEAVES.builtInRegistryHolder(), Items.FLOWERING_AZALEA, false)
                .add(Blocks.MANGROVE_LEAVES.builtInRegistryHolder(), Items.MANGROVE_PROPAGULE, false);

        // What items dissolve into. Items override tags, so the explicit charcoal entry wins over #minecraft:logs.
        Holder<Principle> silt = PrincipleRegistry.SILT;
        Holder<Principle> gleam = PrincipleRegistry.GLEAM;
        Holder<Principle> sap = PrincipleRegistry.SAP;
        Holder<Principle> ash = PrincipleRegistry.ASH;
        Holder<Principle> glaze = PrincipleRegistry.GLAZE;

        var offerings = this.builder(DataMapTypeRegistry.OFFERINGS);

        offerings.add(Items.GRAVEL.builtInRegistryHolder(), offering(ValueTier.COMMON, link(silt, 1), link(ash, 1), link(silt, 1)), false);
        offerings.add(Items.COBBLESTONE.builtInRegistryHolder(), offering(ValueTier.COMMON, link(silt, 2), link(ash, 1)), false);
        offerings.add(Items.DIRT.builtInRegistryHolder(), offering(ValueTier.COMMON, link(silt, 1), link(sap, 1)), false);
        offerings.add(Items.CLAY_BALL.builtInRegistryHolder(), offering(ValueTier.TRACE, link(sap, 1), link(silt, 1)), false);
        offerings.add(ItemTags.SAND, offering(ValueTier.COMMON, link(silt, 1), link(ash, 1), link(gleam, 1)), false);

        offerings.add(Items.GLOWSTONE_DUST.builtInRegistryHolder(), offering(ValueTier.REFINED, link(gleam, 1)), false);
        offerings.add(Items.GLASS.builtInRegistryHolder(), offering(ValueTier.BASIC, link(silt, 1), link(ash, 1), link(gleam, 1)), false);
        offerings.add(Items.FEATHER.builtInRegistryHolder(), offering(ValueTier.TRACE, link(gleam, 1), link(ash, 1)), false);
        offerings.add(Items.GOLD_NUGGET.builtInRegistryHolder(), offering(ValueTier.TRACE, link(gleam, 1), link(ash, 1), link(gleam, 1)), false);
        // The plain torch only: soul, redstone and copper torches have no offering. Three of them make the Gleam Ash Gleam of the gold route.
        offerings.add(Items.TORCH.builtInRegistryHolder(), offering(ValueTier.BASIC, link(gleam, 1), link(ash, 1), link(gleam, 1)), false);

        offerings.add(ItemTags.SAPLINGS, offering(ValueTier.COMMON, link(sap, 1), link(silt, 1)), false);
        offerings.add(ItemTags.LEAVES, offering(ValueTier.TRACE, link(gleam, 1), link(sap, 1), link(silt, 1)), false);
        offerings.add(Items.STICK.builtInRegistryHolder(), offering(ValueTier.TRACE, link(sap, 1), link(silt, 1), link(ash, 1)), false);
        offerings.add(Items.WHEAT_SEEDS.builtInRegistryHolder(), offering(ValueTier.TRACE, link(sap, 1), link(silt, 1)), false);
        offerings.add(Items.WHEAT.builtInRegistryHolder(), offering(ValueTier.BASIC, link(sap, 1), link(silt, 1), link(sap, 1)), false);
        offerings.add(Items.CARROT.builtInRegistryHolder(), offering(ValueTier.BASIC, link(sap, 1), link(silt, 1), link(sap, 1), link(gleam, 1)), false);
        offerings.add(ItemTags.LOGS, offering(ValueTier.BASIC, link(sap, 1), link(silt, 1), link(ash, 1)), false);

        offerings.add(Items.COAL.builtInRegistryHolder(), offering(ValueTier.BASIC, link(ash, 1), link(silt, 1)), false);
        offerings.add(Items.CHARCOAL.builtInRegistryHolder(), offering(ValueTier.BASIC, link(ash, 1), link(silt, 1), link(sap, 1)), false);
        offerings.add(Items.FLINT.builtInRegistryHolder(), offering(ValueTier.BASIC, link(silt, 1), link(ash, 1)), false);
        offerings.add(Items.BONE.builtInRegistryHolder(), offering(ValueTier.BASIC, link(ash, 2), link(silt, 1)), false);
        // rotten flesh is unsettled: its sap and ash sit side by side when it dissolves
        offerings.add(Items.ROTTEN_FLESH.builtInRegistryHolder(), offering(ValueTier.COMMON, link(sap, 1), link(ash, 1)), false);

        offerings.add(Items.IRON_INGOT.builtInRegistryHolder(), offering(ValueTier.REFINED, link(silt, 1), link(ash, 1)), false);
        offerings.add(Items.COPPER_INGOT.builtInRegistryHolder(), offering(ValueTier.REFINED, link(sap, 1), link(silt, 1), link(ash, 1)), false);
        offerings.add(Items.GOLD_INGOT.builtInRegistryHolder(), offering(ValueTier.PRECIOUS, link(gleam, 1), link(ash, 1), link(gleam, 1)), false);
        offerings.add(Items.BLAZE_ROD.builtInRegistryHolder(), offering(ValueTier.PRECIOUS, link(glaze, 1), link(ash, 1)), false);

        // The vanilla ore kernels dissolve like the ingots of their metal, the same chain and tier. The modded kernels have no offering.
        offerings.add(oreKernel("iron").builtInRegistryHolder(), offering(ValueTier.REFINED, link(silt, 1), link(ash, 1)), false);
        offerings.add(oreKernel("copper").builtInRegistryHolder(), offering(ValueTier.REFINED, link(sap, 1), link(silt, 1), link(ash, 1)), false);
        offerings.add(oreKernel("gold").builtInRegistryHolder(), offering(ValueTier.PRECIOUS, link(gleam, 1), link(ash, 1), link(gleam, 1)), false);

        // Pottery sherds (the #minecraft:decorated_pot_sherds tag). Each one holds a compound natively, which makes it a shortcut
        // for the Principle it is made of. Every sherd has its own chain, and none of them uses an Exalted principle (T2).
        Holder<Principle> loam = PrincipleRegistry.LOAM;
        Holder<Principle> shard = PrincipleRegistry.SHARD;
        Holder<Principle> myrrh = PrincipleRegistry.MYRRH;
        Holder<Principle> mire = PrincipleRegistry.MIRE;
        Holder<Principle> bitumen = PrincipleRegistry.BITUMEN;
        Holder<Principle> unguent = PrincipleRegistry.UNGUENT;
        Holder<Principle> kohl = PrincipleRegistry.KOHL;

        offerings.add(Items.ANGLER_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.BASIC, link(gleam, 1), link(mire, 1)), false);
        offerings.add(Items.ARCHER_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.BASIC, link(silt, 1), link(kohl, 1)), false);
        offerings.add(Items.ARMS_UP_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.BASIC, link(myrrh, 1), link(gleam, 1)), false);
        offerings.add(Items.BLADE_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.REFINED, link(shard, 1), link(ash, 1)), false);
        offerings.add(Items.BREWER_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.BASIC, link(unguent, 1), link(sap, 1)), false);
        offerings.add(Items.BURN_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.REFINED, link(bitumen, 1), link(ash, 1)), false);
        offerings.add(Items.DANGER_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.REFINED, link(kohl, 1), link(ash, 1), link(kohl, 1)), false);
        offerings.add(Items.EXPLORER_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.BASIC, link(loam, 1), link(gleam, 1)), false);
        offerings.add(Items.FLOW_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.BASIC, link(unguent, 1), link(mire, 1)), false);
        offerings.add(Items.FRIEND_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.BASIC, link(sap, 1), link(myrrh, 1)), false);
        offerings.add(Items.GUSTER_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.REFINED, link(gleam, 2), link(glaze, 1)), false);
        offerings.add(Items.HEART_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.REFINED, link(sap, 2), link(glaze, 1)), false);
        offerings.add(Items.HEARTBREAK_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.BASIC, link(loam, 1), link(ash, 1)), false);
        offerings.add(Items.HOWL_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.BASIC, link(ash, 2), link(gleam, 1)), false);
        offerings.add(Items.MINER_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.REFINED, link(silt, 2), link(bitumen, 1)), false);
        offerings.add(Items.MOURNER_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.REFINED, link(mire, 1), link(bitumen, 1)), false);
        offerings.add(Items.PLENTY_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.PRECIOUS, link(loam, 2)), false);
        offerings.add(Items.PRIZE_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.PRECIOUS, link(glaze, 1), link(gleam, 1), link(glaze, 1)), false);
        offerings.add(Items.SCRAPE_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.BASIC, link(shard, 2)), false);
        offerings.add(Items.SHEAF_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.BASIC, link(loam, 1), link(sap, 1)), false);
        offerings.add(Items.SHELTER_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.REFINED, link(silt, 2), link(shard, 1)), false);
        offerings.add(Items.SKULL_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.REFINED, link(shard, 1), link(ash, 2)), false);
        offerings.add(Items.SNORT_POTTERY_SHERD.builtInRegistryHolder(), offering(ValueTier.BASIC, link(silt, 1), link(myrrh, 1)), false);
    }

    private static Link link(Holder<Principle> principle, int multiplicity) {
        return new Link(principle, multiplicity);
    }

    private static Item oreKernel(String metal) {
        return ItemRegistry.ORE_KERNELS.stream()
                .map(kernel -> kernel.get())
                .filter(kernel -> kernel.metal().name().equals(metal))
                .findFirst()
                .orElseThrow();
    }

    private static Offering offering(ValueTier tier, Link... links) {
        return new Offering(Chain.of(links), tier);
    }
}
