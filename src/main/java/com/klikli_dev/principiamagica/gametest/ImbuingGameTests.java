// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.libation.FixedSizeFluidStacksResourceHandler;
import com.klikli_dev.principiamagica.content.libation.FixedSizeItemStacksResourceHandler;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.drying.DryingSlabBlockEntity;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.Capabilities;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlock;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;

/**
 * Gametests of imbuing in the Imbuing Trough, the axiom extra principles, drying of imbued items on the Drying Slab and
 * crystallisation in the Imbuing Trough.
 * <p>
 * Ka is the stored quantity and the volume follows from it. Consumption takes exactly the Ka it costs, see {@link Libation#consumeKa}.
 */
public class ImbuingGameTests {

    private static final BlockPos ORIGIN = new BlockPos(3, 2, 3);
    private static final BlockPos OTHER = new BlockPos(6, 2, 3);

    private static final Chain UNGUENT = Chain.of(new Link(PrincipleRegistry.UNGUENT, 1));
    private static final Chain SHARD_SAP = Chain.of(new Link(PrincipleRegistry.SHARD, 1), new Link(PrincipleRegistry.SAP, 1));
    private static final Chain SHARD_SAP_TWICE = Chain.of(new Link(PrincipleRegistry.SHARD, 1), new Link(PrincipleRegistry.SAP, 2));
    private static final Chain LOAM_SAP_GLEAM = Chain.of(new Link(PrincipleRegistry.LOAM, 1), new Link(PrincipleRegistry.SAP, 1),
            new Link(PrincipleRegistry.GLEAM, 1));
    private static final Chain SILT_ASH = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1));
    private static final Chain SILT_ASH_TWICE = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 2));
    private static final Chain SHARD = Chain.of(new Link(PrincipleRegistry.SHARD, 1));
    private static final Chain SILT_ASH_GLEAM = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1),
            new Link(PrincipleRegistry.GLEAM, 1));
    private static final Chain GLEAM_LOAM_ASH = Chain.of(new Link(PrincipleRegistry.GLEAM, 1), new Link(PrincipleRegistry.LOAM, 1),
            new Link(PrincipleRegistry.ASH, 1));
    private static final Chain LOAM_ASH = Chain.of(new Link(PrincipleRegistry.LOAM, 1), new Link(PrincipleRegistry.ASH, 1));
    private static final Chain GLAZE_GLEAM = Chain.of(new Link(PrincipleRegistry.GLAZE, 1), new Link(PrincipleRegistry.GLEAM, 1));
    private static final Chain BITUMEN = Chain.of(new Link(PrincipleRegistry.BITUMEN, 1));
    private static final Chain KOHL = Chain.of(new Link(PrincipleRegistry.KOHL, 1));
    private static final Chain KOHL_ASH = Chain.of(new Link(PrincipleRegistry.KOHL, 1), new Link(PrincipleRegistry.ASH, 1));
    private static final Chain KOHL_GLEAM = Chain.of(new Link(PrincipleRegistry.KOHL, 1), new Link(PrincipleRegistry.GLEAM, 1));

    /**
     * Quickened clay: 50 Ka of unguent per clay ball. Unguent weighs 2, so 100 mB (200 Ka) gives 150 Ka after one clay.
     */
    public static void imbuingQuickenedClayConsumesExactKa(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        trough.libationTank().set(Libation.ofVolume(UNGUENT, 100));
        insert(helper, ORIGIN, new ItemStack(Items.CLAY_BALL));

        helper.runAfterDelay(recipeTime(helper, "imbuing/quickened_clay") + 10, () -> {
            ItemStack output = trough.getOutput();
            helper.assertTrue(output.is(ItemRegistry.QUICKENED_CLAY.get()) && output.getCount() == 1, "The clay should imbue into one quickened clay, output is " + output);
            helper.assertTrue(trough.getInput().isEmpty(), "The clay ball should leave the input, input is " + trough.getInput());
            helper.assertTrue(trough.getLibation().ka() == 150, "The imbuing should take exactly 50 Ka, the libation holds " + trough.getLibation().ka() + " Ka");
            helper.assertTrue(output.get(DataComponentRegistry.IMBUEMENT.get()) == null, "A per-item result should have no imbuement");
            helper.succeed();
        });
    }

    /**
     * Pitch: charcoal imbued with Bitumen costs 50 Ka per item. Bitumen weighs 2, so 100 mB (200 Ka) gives 150 Ka after one charcoal.
     */
    public static void imbuingPitchFromCharcoal(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        trough.libationTank().set(Libation.ofVolume(BITUMEN, 100));
        insert(helper, ORIGIN, new ItemStack(Items.CHARCOAL));

        helper.runAfterDelay(recipeTime(helper, "imbuing/pitch") + 10, () -> {
            ItemStack output = trough.getOutput();
            helper.assertTrue(output.is(ItemRegistry.PITCH.get()) && output.getCount() == 1, "The charcoal should imbue into one pitch, output is " + output);
            helper.assertTrue(trough.getInput().isEmpty(), "The charcoal should leave the input, input is " + trough.getInput());
            helper.assertTrue(trough.getLibation().ka() == 150, "The imbuing should take exactly 50 Ka, the libation holds " + trough.getLibation().ka() + " Ka");
            helper.succeed();
        });
    }

    /**
     * Shard and Sap weigh 3, so 300 mB is 900 Ka. The imbuing takes its fixed 250 Ka however rich the libation is, leaving
     * exactly 650 Ka in the trough. The base chain crafts the base variant, with no imbuement.
     */
    public static void imbuingAxiomTakesFixedKaFromRichLibation(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        trough.libationTank().set(Libation.ofVolume(SHARD_SAP, 300));
        insert(helper, ORIGIN, new ItemStack(ItemRegistry.AXIOM_TABLET.get()));

        helper.runAfterDelay(recipeTime(helper, "imbuing/wet_axiom_of_felling") + 10, () -> {
            ItemStack output = trough.getOutput();
            helper.assertTrue(output.is(ItemRegistry.WET_AXIOM_OF_FELLING.get()), "The tablet should imbue into a wet axiom of felling, output is " + output);
            helper.assertTrue(output.get(DataComponentRegistry.IMBUEMENT.get()) == null, "A base variant should carry no imbuement, got " + output.get(DataComponentRegistry.IMBUEMENT.get()));
            helper.assertTrue(trough.getLibation().ka() == 650, "The fixed 250 Ka should leave 650 Ka, the libation holds " + trough.getLibation().ka());
            helper.succeed();
        });
    }

    /**
     * 400 Ka pays the fixed 250 Ka exactly, leaving 150 Ka.
     */
    public static void imbuingAxiomTakesFixedKa(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        trough.libationTank().set(Libation.fromKa(SHARD_SAP, 400));
        insert(helper, ORIGIN, new ItemStack(ItemRegistry.AXIOM_TABLET.get()));

        helper.runAfterDelay(recipeTime(helper, "imbuing/wet_axiom_of_felling") + 10, () -> {
            helper.assertTrue(trough.getOutput().get(DataComponentRegistry.IMBUEMENT.get()) == null,
                    "A base axiom should carry no imbuement, got " + trough.getOutput().get(DataComponentRegistry.IMBUEMENT.get()));
            helper.assertTrue(trough.getLibation().ka() == 150, "The fixed 250 Ka should leave 150 Ka, the libation holds " + trough.getLibation().ka());
            helper.succeed();
        });
    }

    /**
     * Loam Sap Gleam is the exact chain of the Gleam variant of the wet axiom of harvest: the variant keeps Gleam as its extra principle.
     */
    public static void imbuingGleamVariantKeepsExtraLink(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        trough.libationTank().set(Libation.ofVolume(LOAM_SAP_GLEAM, 100));
        insert(helper, ORIGIN, new ItemStack(ItemRegistry.AXIOM_TABLET.get()));

        helper.runAfterDelay(recipeTime(helper, "imbuing/wet_axiom_of_harvest_gleam") + 10, () -> {
            ItemStack output = trough.getOutput();
            helper.assertTrue(output.is(ItemRegistry.WET_AXIOM_OF_HARVEST.get()), "The tablet should imbue into a wet axiom of harvest, output is " + output);
            Imbuement imbuement = output.get(DataComponentRegistry.IMBUEMENT.get());
            helper.assertTrue(imbuement != null, "The axiom should carry an imbuement");
            helper.assertTrue(imbuement != null && imbuement.links().equals(List.of(new Link(PrincipleRegistry.GLEAM, 1))),
                    "The extra principles should be Gleam, got " + imbuement);
            helper.succeed();
        });
    }

    /**
     * The libation must be the exact chain of a recipe: Shard Sap squared is no felling chain, base or variant. The input waits with the reason.
     */
    public static void imbuingRefusesWrongChain(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        trough.libationTank().set(Libation.ofVolume(SHARD_SAP_TWICE, 300));
        insert(helper, ORIGIN, new ItemStack(ItemRegistry.AXIOM_TABLET.get()));

        helper.runAfterDelay(recipeTime(helper, "imbuing/wet_axiom_of_felling") + 60, () -> {
            helper.assertTrue(trough.getOutput().isEmpty(), "A libation with the wrong chain should not imbue, output is " + trough.getOutput());
            helper.assertTrue(trough.getInput().is(ItemRegistry.AXIOM_TABLET.get()), "The tablet should stay in the input, input is " + trough.getInput());
            helper.assertTrue(trough.getLibation().equals(Libation.ofVolume(SHARD_SAP_TWICE, 300)), "A refused imbuing should keep the libation, holds " + trough.getLibation());
            helper.assertTrue(trough.blockedReason() == Outcome.Reason.WRONG_CHAIN, "The trough should say the chain is wrong, reason " + trough.blockedReason());
            helper.assertTrue(trough.holdsOtherLibation(), "The trough should hold leftover libation for its tablet");
            helper.succeed();
        });
    }

    /**
     * Ash is no extra principle of kohl makeup: Kohl Ash is the exact chain of no recipe, so an unfired phial crafts nothing and waits.
     */
    public static void imbuingKohlAshCraftsNothing(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        trough.libationTank().set(Libation.ofVolume(KOHL_ASH, 200));
        insert(helper, ORIGIN, new ItemStack(ItemRegistry.UNFIRED_CLAY_PHIAL.get()));

        helper.runAfterDelay(recipeTime(helper, "imbuing/kohl_makeup") + 60, () -> {
            helper.assertTrue(trough.getOutput().isEmpty(), "Kohl Ash should craft nothing, output is " + trough.getOutput());
            helper.assertTrue(trough.getInput().is(ItemRegistry.UNFIRED_CLAY_PHIAL.get()), "The phial should stay in the input, input is " + trough.getInput());
            helper.assertTrue(trough.getLibation().equals(Libation.ofVolume(KOHL_ASH, 200)), "A refused imbuing should keep the libation, holds " + trough.getLibation());
            helper.assertTrue(trough.blockedReason() == Outcome.Reason.WRONG_CHAIN, "The trough should say the chain is wrong, reason " + trough.blockedReason());
            helper.assertTrue(trough.holdsOtherLibation(), "The trough should hold leftover libation for its phial");
            helper.succeed();
        });
    }

    /**
     * Kohl Gleam is the exact chain of the Gleam variant of kohl makeup: Kohl weighs 2, so 200 mB of Kohl Gleam are 600 Ka,
     * the variant takes 375 Ka scaled by chain weight, and the result carries Gleam as its extra principle.
     */
    public static void imbuingKohlGleamCraftsGleamVariant(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        trough.libationTank().set(Libation.ofVolume(KOHL_GLEAM, 200));
        insert(helper, ORIGIN, new ItemStack(ItemRegistry.UNFIRED_CLAY_PHIAL.get()));

        helper.runAfterDelay(recipeTime(helper, "imbuing/kohl_makeup_gleam") + 10, () -> {
            ItemStack output = trough.getOutput();
            helper.assertTrue(output.is(ItemRegistry.KOHL_MAKEUP.get()), "The phial should imbue into kohl makeup, output is " + output);
            Imbuement imbuement = output.get(DataComponentRegistry.IMBUEMENT.get());
            helper.assertTrue(imbuement != null && imbuement.links().equals(List.of(new Link(PrincipleRegistry.GLEAM, 1))),
                    "The extra principles should be Gleam, got " + imbuement);
            helper.assertTrue(trough.getLibation().ka() == 225, "The variant should take 375 Ka leaving 225, the libation holds " + trough.getLibation().ka());
            helper.succeed();
        });
    }

    /**
     * Base Kohl is the exact chain of the base kohl makeup: 200 mB of Kohl are 400 Ka at weight 2, the base recipe takes 250 Ka,
     * and the result carries no imbuement.
     */
    public static void imbuingBaseKohlCraftsBase(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        trough.libationTank().set(Libation.ofVolume(KOHL, 200));
        insert(helper, ORIGIN, new ItemStack(ItemRegistry.UNFIRED_CLAY_PHIAL.get()));

        helper.runAfterDelay(recipeTime(helper, "imbuing/kohl_makeup") + 10, () -> {
            ItemStack output = trough.getOutput();
            helper.assertTrue(output.is(ItemRegistry.KOHL_MAKEUP.get()), "The phial should imbue into kohl makeup, output is " + output);
            helper.assertTrue(output.get(DataComponentRegistry.IMBUEMENT.get()) == null,
                    "A base variant should carry no imbuement, got " + output.get(DataComponentRegistry.IMBUEMENT.get()));
            helper.assertTrue(trough.getLibation().ka() == 150, "The base recipe should take 250 Ka leaving 150, the libation holds " + trough.getLibation().ka());
            helper.succeed();
        });
    }

    /**
     * Drying copies the imbuement of the wet axiom into the axiom, so its extra principles survive the drying.
     */
    public static void dryingCopiesImbuement(GameTestHelper helper) {
        DryingSlabBlockEntity slab = slab(helper, ORIGIN, true);
        Imbuement imbuement = new Imbuement(List.of(new Link(PrincipleRegistry.GLEAM, 1)));
        ItemStack wet = new ItemStack(ItemRegistry.WET_AXIOM_OF_FELLING.get());
        wet.set(DataComponentRegistry.IMBUEMENT.get(), imbuement);
        LightSettle.then(helper, ORIGIN.above(), LibationFlow.FULL_LIGHT, () -> {
            insert(helper, ORIGIN, wet);

            helper.runAfterDelay(recipeTime(helper, "drying/axiom_of_felling") + 10, () -> {
                ItemStack output = slab.getOutput();
                helper.assertTrue(output.is(ItemRegistry.AXIOM_OF_FELLING.get()), "The wet axiom should dry into an axiom, output is " + output);
                helper.assertTrue(imbuement.equals(output.get(DataComponentRegistry.IMBUEMENT.get())),
                        "Drying should copy the imbuement, got " + output.get(DataComponentRegistry.IMBUEMENT.get()));
                helper.succeed();
            });
        });
    }

    /**
     * An unfired clay phial dries into a clay phial on the drying slab in the light, the same as the wet axioms do.
     */
    public static void clayPhialDriesOnSlab(GameTestHelper helper) {
        DryingSlabBlockEntity slab = slab(helper, ORIGIN, true);
        LightSettle.then(helper, ORIGIN.above(), LibationFlow.FULL_LIGHT, () -> {
            ContainerGameTests.insertItem(helper, ORIGIN, new ItemStack(ItemRegistry.UNFIRED_CLAY_PHIAL.get()));

            helper.runAfterDelay(recipeTime(helper, "drying/clay_phial") + 10, () -> {
                ItemStack output = slab.getOutput();
                helper.assertTrue(output.is(ItemRegistry.CLAY_PHIAL.get()) && output.getCount() == 1,
                        "The unfired phial should dry into a clay phial, output is " + output);
                helper.succeed();
            });
        });
    }

    /**
     * The ore kernel item of the metal, see {@link ItemRegistry#ORE_KERNELS}.
     */
    private static Item kernel(String metal) {
        return ItemRegistry.ORE_KERNELS.stream()
                .map(kernel -> kernel.get())
                .filter(kernel -> kernel.metal().name().equals(metal))
                .findFirst()
                .orElseThrow();
    }

    /**
     * Raw iron and Shard crystallise into two iron ore kernels. Shard weighs 2, so the 500 Ka are 250 mB of Shard, which the tank loses in full.
     */
    public static void crystallisationIronWithSeed(GameTestHelper helper) {
        ImbuingTroughBlockEntity slab = troughLit(helper, ORIGIN, true);
        LightSettle.then(helper, ORIGIN.above(2), LibationFlow.FULL_LIGHT, () -> {
            slab.libationTank().set(Libation.ofVolume(SHARD, 250));
            insert(helper, ORIGIN, new ItemStack(Items.RAW_IRON));

            helper.runAfterDelay(recipeTime(helper, "crystallisation/ore_kernel_iron_from_raw") + 10, () -> {
                ItemStack output = slab.getOutput();
                helper.assertTrue(output.is(kernel("iron")) && output.getCount() == 2, "The seed should crystallise into two iron kernels, output is " + output);
                helper.assertTrue(slab.getInput().isEmpty(), "The seed should be used up, input is " + slab.getInput());
                helper.assertTrue(slab.getLibation().isEmpty(), "500 Ka should use all 250 mB of Shard, holds " + slab.getLibation());
                helper.succeed();
            });
        });
    }

    /**
     * Sand crystallises into one natron in the light: Silt Ash Gleam, with the 100 Ka the recipe takes exactly.
     */
    public static void crystallisationNatronFromSand(GameTestHelper helper) {
        ImbuingTroughBlockEntity slab = troughLit(helper, ORIGIN, true);
        LightSettle.then(helper, ORIGIN.above(2), LibationFlow.FULL_LIGHT, () -> {
            slab.libationTank().set(Libation.fromKa(SILT_ASH_GLEAM, 100));
            insert(helper, ORIGIN, new ItemStack(Items.SAND));

            helper.runAfterDelay(recipeTime(helper, "crystallisation/natron") + 10, () -> {
                ItemStack output = slab.getOutput();
                helper.assertTrue(output.is(ItemRegistry.NATRON.get()) && output.getCount() == 1, "Sand should crystallise into one natron, output is " + output);
                helper.assertTrue(slab.getInput().isEmpty(), "The sand should be used up, input is " + slab.getInput());
                helper.assertTrue(slab.getLibation().isEmpty(), "100 Ka should use all of the Silt Ash Gleam, holds " + slab.getLibation());
                helper.succeed();
            });
        });
    }

    /**
     * Copper crystallises into one brass ingot in the light: Gleam Loam Ash with 250 Ka, which the tank loses in full.
     */
    public static void crystallisationBrassFromCopper(GameTestHelper helper) {
        ImbuingTroughBlockEntity slab = troughLit(helper, ORIGIN, true);
        LightSettle.then(helper, ORIGIN.above(2), LibationFlow.FULL_LIGHT, () -> {
            slab.libationTank().set(Libation.fromKa(GLEAM_LOAM_ASH, 250));
            insert(helper, ORIGIN, new ItemStack(Items.COPPER_INGOT));

            helper.runAfterDelay(recipeTime(helper, "crystallisation/brass_ingot") + 10, () -> {
                ItemStack output = slab.getOutput();
                helper.assertTrue(output.is(ItemRegistry.BRASS_INGOT.get()) && output.getCount() == 1, "Copper should crystallise into one brass ingot, output is " + output);
                helper.assertTrue(slab.getInput().isEmpty(), "The copper should be used up, input is " + slab.getInput());
                helper.assertTrue(slab.getLibation().isEmpty(), "250 Ka should use all of the Gleam Loam Ash, holds " + slab.getLibation());
                helper.succeed();
            });
        });
    }

    /**
     * Raw copper crystallises into two copper ingots from Loam Ash: the refining chain of copper, with its 500 Ka.
     */
    public static void crystallisationCopperWithLoamAndAsh(GameTestHelper helper) {
        ImbuingTroughBlockEntity slab = troughLit(helper, ORIGIN, true);
        LightSettle.then(helper, ORIGIN.above(2), LibationFlow.FULL_LIGHT, () -> {
            slab.libationTank().set(Libation.fromKa(LOAM_ASH, 500));
            insert(helper, ORIGIN, new ItemStack(Items.RAW_COPPER));

            helper.runAfterDelay(recipeTime(helper, "crystallisation/ore_kernel_copper_from_raw") + 10, () -> {
                ItemStack output = slab.getOutput();
                helper.assertTrue(output.is(kernel("copper")) && output.getCount() == 2, "Raw copper should crystallise into two copper kernels, output is " + output);
                helper.assertTrue(slab.getLibation().isEmpty(), "500 Ka should use all of the Loam Ash, holds " + slab.getLibation());
                helper.succeed();
            });
        });
    }

    /**
     * Raw gold crystallises into two gold kernels from Glaze Gleam: the refining chain of gold, with its base Ka of 500.
     */
    public static void crystallisationGoldWithGlazeAndGleam(GameTestHelper helper) {
        ImbuingTroughBlockEntity slab = troughLit(helper, ORIGIN, true);
        LightSettle.then(helper, ORIGIN.above(2), LibationFlow.FULL_LIGHT, () -> {
            slab.libationTank().set(Libation.fromKa(GLAZE_GLEAM, 500));
            insert(helper, ORIGIN, new ItemStack(Items.RAW_GOLD));

            helper.runAfterDelay(recipeTime(helper, "crystallisation/ore_kernel_gold_from_raw") + 10, () -> {
                ItemStack output = slab.getOutput();
                helper.assertTrue(output.is(kernel("gold")) && output.getCount() == 2, "Raw gold should crystallise into two gold kernels, output is " + output);
                helper.assertTrue(slab.getLibation().isEmpty(), "500 Ka should use all of the Glaze Gleam, holds " + slab.getLibation());
                helper.succeed();
            });
        });
    }

    /**
     * The libation must be the exact chain of the recipe: Silt Ash does not crystallise copper, which needs Silt Sap Ash.
     */
    public static void crystallisationRefusesWrongChain(GameTestHelper helper) {
        ImbuingTroughBlockEntity slab = troughLit(helper, ORIGIN, true);
        LightSettle.then(helper, ORIGIN.above(2), LibationFlow.FULL_LIGHT, () -> {
            slab.libationTank().set(Libation.ofVolume(SILT_ASH, 250));
            insert(helper, ORIGIN, new ItemStack(Items.RAW_COPPER));

            helper.runAfterDelay(recipeTime(helper, "crystallisation/ore_kernel_copper_from_raw") + 60, () -> {
                helper.assertTrue(slab.getOutput().isEmpty(), "A wrong chain should not crystallise, output is " + slab.getOutput());
                helper.assertTrue(slab.getInput().is(Items.RAW_COPPER), "The seed should stay in the input, input is " + slab.getInput());
                helper.assertTrue(slab.getLibation().volume() == 250, "A refused crystallisation should keep the libation, holds " + slab.getLibation());
                helper.assertTrue(slab.blockedReason() == Outcome.Reason.WRONG_CHAIN, "The slab should say the chain is wrong, reason " + slab.blockedReason());
                helper.assertTrue(slab.holdsOtherLibation(), "The slab should hold leftover libation for its copper seed");
                helper.succeed();
            });
        });
    }

    /**
     * Crystallisation needs light above the slab: in the dark the seed waits, and the libation keeps its Ka.
     */
    public static void crystallisationNeedsLight(GameTestHelper helper) {
        ImbuingTroughBlockEntity slab = troughLit(helper, ORIGIN, false);
        LightSettle.then(helper, ORIGIN.above(), 0, () -> {
            slab.libationTank().set(Libation.ofVolume(SHARD, 250));
            insert(helper, ORIGIN, new ItemStack(Items.RAW_IRON));

            helper.runAfterDelay(recipeTime(helper, "crystallisation/ore_kernel_iron_from_raw") + 60, () -> {
                helper.assertTrue(slab.getOutput().isEmpty(), "Nothing should crystallise in the dark, output is " + slab.getOutput());
                helper.assertTrue(slab.getLibation().volume() == 250, "The libation should keep its Ka in the dark, holds " + slab.getLibation());
                helper.assertTrue(slab.blockedReason() == Outcome.Reason.NO_LIGHT, "The slab should say it needs light, reason " + slab.blockedReason());
                helper.assertTrue(!slab.holdsOtherLibation(), "Libation that matches the seed is not leftover, the slab should not show the hint");
                helper.succeed();
            });
        });
    }

    /**
     * A processed Natron Bed keeps its processed flag when it is broken and placed again: the placed vessel does not run its pass
     * again, and holds the same main libation.
     */
    public static void vesselBreakKeepsProcessed(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.NATRON_BED.get().defaultBlockState());
        VesselBlockEntity bed = (VesselBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(ORIGIN));
        bed.libationTank().set(Libation.ofVolume(SILT_ASH_TWICE, 100));

        helper.runAfterDelay(400, () -> {
            helper.assertTrue(bed.isProcessed(), "The bed should run its purification, it is not processed");
            Libation main = bed.getLibation();
            helper.assertTrue(!main.isEmpty(), "The bed should hold its main libation");

            DataComponentMap components = bed.collectComponents();
            ItemStack item = new ItemStack(ItemRegistry.NATRON_BED.get());
            item.applyComponents(components);

            helper.setBlock(ORIGIN, Blocks.AIR);
            helper.setBlock(OTHER, BlockRegistry.NATRON_BED.get().defaultBlockState());
            VesselBlockEntity placed = (VesselBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(OTHER));
            placed.applyComponentsFromItemStack(item);

            helper.assertTrue(placed.isProcessed(), "A broken processed vessel should be processed when placed again");
            helper.assertTrue(placed.getLibation().equals(main), "The main libation should survive the break, got " + placed.getLibation());

            helper.runAfterDelay(40, () -> {
                helper.assertTrue(placed.isProcessed() && placed.getLibation().equals(main),
                        "A placed processed vessel should not run its pass again");
                helper.succeed();
            });
        });
    }

    static int recipeTime(GameTestHelper helper, String id) {
        Recipe<?> recipe = helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc(id))).orElseThrow().value();
        if (recipe instanceof ImbuingRecipe imbuing) {
            return imbuing.time();
        }
        if (recipe instanceof CrystallisationRecipe crystallisation) {
            return crystallisation.time();
        }
        return ((DryingRecipe) recipe).time();
    }

    /**
     * The trough is processing only while it holds an item and libation and nothing blocks it: an empty trough is not, and a tablet with the
     * Shard Sap it imbues is. The clients show the motes of the libation while the trough processes.
     */
    public static void troughIsProcessingOnlyWhileItWorks(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        trough.libationTank().set(Libation.ofVolume(SHARD_SAP, 300));
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(!trough.isProcessing(), "An empty trough should not process, holds no item");
            insert(helper, ORIGIN, new ItemStack(ItemRegistry.AXIOM_TABLET.get()));
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(trough.isProcessing(), "The trough should process the tablet with its Shard Sap, blocked " + trough.blockedReason());
                helper.succeed();
            });
        });
    }

    /**
     * The drying slab holds no libation: it exposes no fluid capability, so no spout, tap, phial or pipe puts libation into it or takes any out.
     */
    public static void dryingSlabHoldsNoLibation(GameTestHelper helper) {
        slab(helper, ORIGIN, true);
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(ORIGIN), Direction.UP) == null,
                "The drying slab should expose no fluid capability");
        helper.succeed();
    }

    /**
     * The 1×2 Anointing Basin places both halves, delegates fluid and item capabilities on the upper arch to the lower basin,
     * and cleans up both halves when the upper half is removed.
     */
    public static void troughTwoBlockLifecycleAndUpperCapability(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        helper.assertTrue(helper.getBlockState(ORIGIN).is(BlockRegistry.IMBUING_TROUGH.get()), "Lower half should be present");
        helper.assertTrue(helper.getBlockState(ORIGIN.above()).is(BlockRegistry.IMBUING_TROUGH.get()), "Upper half should be present");
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(ORIGIN.above())) == null, "Upper half should not hold a block entity");

        helper.assertTrue(helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(ORIGIN.above()), Direction.UP) != null,
                "Upper half should delegate fluid capability to the lower basin");
        insert(helper, ORIGIN.above(), new ItemStack(Items.CLAY_BALL));
        helper.assertTrue(trough.getInput().is(Items.CLAY_BALL), "Item inserted into upper half should land in the lower basin");

        helper.destroyBlock(ORIGIN.above());
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(helper.getBlockState(ORIGIN).isAir(), "Destroying the upper half should clear the lower half");
            helper.assertTrue(helper.getBlockState(ORIGIN.above()).isAir(), "Upper half should be gone");
            helper.succeed();
        });
    }

    /**
     * A trough saved with fewer than its three item slots (including the two-slot shape of older development saves) loads with all slots
     * present, keeps the saved input and output and leaves the missing slots empty, so the next ticks do not hit an out-of-bounds slot.
     */
    public static void imbuingTroughLoadsShortItemsList(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        loadItems(helper, trough, new ItemStack(Items.CLAY_BALL));
        helper.assertTrue(trough.getInput().is(Items.CLAY_BALL), "A one-entry list should keep the input, got " + trough.getInput());
        helper.assertTrue(trough.getOutput().isEmpty() && trough.getByproduct().isEmpty(),
                "Missing output and byproduct slots should load empty, got " + trough.getOutput() + " and " + trough.getByproduct());

        trough.libationTank().set(Libation.ofVolume(UNGUENT, 100));
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(trough.getInput().is(Items.CLAY_BALL), "The short-loaded input should still be ticking safely");
            loadItems(helper, trough, new ItemStack(Items.CLAY_BALL), new ItemStack(ItemRegistry.QUICKENED_CLAY.get()));
            helper.assertTrue(trough.getInput().is(Items.CLAY_BALL) && trough.getOutput().is(ItemRegistry.QUICKENED_CLAY.get()),
                    "A two-entry list should keep input and output, got " + trough.getInput() + " and " + trough.getOutput());
            helper.assertTrue(trough.getByproduct().isEmpty(), "The old two-slot save should load an empty byproduct slot");
            helper.succeed();
        });
    }

    /**
     * A trough saved with more than its three item slots keeps the three real slots and does not let the handler grow beyond them.
     */
    public static void imbuingTroughLoadsOverlongItemsList(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        loadItems(helper, trough, new ItemStack(Items.CLAY_BALL), new ItemStack(ItemRegistry.QUICKENED_CLAY.get()),
                new ItemStack(Items.PAPER), new ItemStack(Items.STICK));
        helper.assertTrue(trough.getInput().is(Items.CLAY_BALL) && trough.getOutput().is(ItemRegistry.QUICKENED_CLAY.get())
                        && trough.getByproduct().is(Items.PAPER),
                "The three real slots should keep their saved items, got " + trough.getInput() + ", " + trough.getOutput() + ", " + trough.getByproduct());
        ResourceHandler<ItemResource> capability = helper.getLevel().getCapability(Capabilities.Item.BLOCK,
                helper.absolutePos(ORIGIN), Direction.UP);
        helper.assertTrue(capability != null && capability.size() == 3,
                "An overlong list must load exactly three slots, got " + (capability == null ? "no capability" : capability.size()));
        helper.succeed();
    }

    /**
     * The shared fixed-size item and fluid handlers pad short loaded lists with empty slots and trim overlong lists to their slot count.
     */
    public static void fixedSizeStackHandlersLoadShortAndOverlongLists(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FixedSizeItemStacksResourceHandler items = new FixedSizeItemStacksResourceHandler(2);
        items.deserialize(stackInput(level, ItemStack.OPTIONAL_CODEC.listOf(), List.of(new ItemStack(Items.CLAY_BALL))));
        helper.assertTrue(items.size() == 2, "A short item list must load two slots, got " + items.size());
        helper.assertTrue(items.getResource(0).toStack(items.getAmountAsInt(0)).is(Items.CLAY_BALL) && items.getResource(1).isEmpty(),
                "A short item list must keep slot 0 and leave slot 1 empty");

        items.deserialize(stackInput(level, ItemStack.OPTIONAL_CODEC.listOf(), List.of(
                new ItemStack(Items.CLAY_BALL), new ItemStack(Items.PAPER), new ItemStack(Items.STICK))));
        helper.assertTrue(items.size() == 2, "An overlong item list must stay at two slots, got " + items.size());
        helper.assertTrue(items.getResource(0).toStack(items.getAmountAsInt(0)).is(Items.CLAY_BALL)
                        && items.getResource(1).toStack(items.getAmountAsInt(1)).is(Items.PAPER),
                "An overlong item list must keep the two real slots");

        FixedSizeFluidStacksResourceHandler water = new FixedSizeFluidStacksResourceHandler(1, 1000);
        water.deserialize(stackInput(level, FluidStack.OPTIONAL_CODEC.listOf(), List.of()));
        helper.assertTrue(water.size() == 1 && water.getResource(0).isEmpty(), "An empty fluid list must load one empty slot");

        water.deserialize(stackInput(level, FluidStack.OPTIONAL_CODEC.listOf(), List.of(
                new FluidStack(Fluids.WATER, 200), new FluidStack(Fluids.WATER, 300))));
        helper.assertTrue(water.size() == 1 && water.getAmountAsInt(0) == 200,
                "An overlong fluid list must keep one slot with the first stack, got size " + water.size() + " and amount " + water.getAmountAsInt(0));
        helper.succeed();
    }

    private static <S> ValueInput stackInput(ServerLevel level, Codec<List<S>> listCodec, List<S> stacks) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        output.store("stacks", listCodec, stacks);
        return TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult());
    }

    private static void loadItems(GameTestHelper helper, BlockEntity blockEntity, ItemStack... stacks) {
        ServerLevel level = helper.getLevel();
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        output.child("items").store("stacks", ItemStack.OPTIONAL_CODEC.listOf(), List.of(stacks));
        blockEntity.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult()));
    }

    private static ImbuingTroughBlockEntity trough(GameTestHelper helper, BlockPos pos) {
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(pos), Direction.NORTH);
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        helper.assertTrue(blockEntity instanceof ImbuingTroughBlockEntity, "An imbuing trough should be at " + pos);
        return (ImbuingTroughBlockEntity) blockEntity;
    }

    /**
     * An imbuing trough, with glowstone above its upper arch for full light, or enclosed in stone for darkness. Crystallisation needs the light.
     */
    private static ImbuingTroughBlockEntity troughLit(GameTestHelper helper, BlockPos pos, boolean lit) {
        ImbuingTroughBlockEntity trough = trough(helper, pos);
        if (lit) {
            helper.setBlock(pos.above(2), Blocks.GLOWSTONE);
        } else {
            enclose(helper, pos);
        }
        return trough;
    }

    /**
     * A drying slab, with glowstone above it for full light, or enclosed in stone for darkness.
     */
    private static DryingSlabBlockEntity slab(GameTestHelper helper, BlockPos pos, boolean lit) {
        helper.setBlock(pos, BlockRegistry.DRYING_SLAB.get().defaultBlockState());
        if (lit) {
            helper.setBlock(pos.above(), Blocks.GLOWSTONE);
        } else {
            enclose(helper, pos);
        }
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        helper.assertTrue(blockEntity instanceof DryingSlabBlockEntity, "A drying slab should be at " + pos);
        return (DryingSlabBlockEntity) blockEntity;
    }

    /**
     * Encloses the cell above the block, and the block's own sides and floor, in stone, so that no light reaches the cell.
     */
    static void enclose(GameTestHelper helper, BlockPos vessel) {
        BlockPos cell = vessel.above();
        BlockPos top = vessel.above(2);
        helper.setBlock(vessel.below(), Blocks.STONE);
        helper.setBlock(vessel.west(), Blocks.STONE);
        helper.setBlock(vessel.east(), Blocks.STONE);
        helper.setBlock(vessel.north(), Blocks.STONE);
        helper.setBlock(vessel.south(), Blocks.STONE);
        helper.setBlock(cell.west(), Blocks.STONE);
        helper.setBlock(cell.east(), Blocks.STONE);
        helper.setBlock(cell.north(), Blocks.STONE);
        helper.setBlock(cell.south(), Blocks.STONE);
        helper.setBlock(top.west(), Blocks.STONE);
        helper.setBlock(top.east(), Blocks.STONE);
        helper.setBlock(top.north(), Blocks.STONE);
        helper.setBlock(top.south(), Blocks.STONE);
        helper.setBlock(top, Blocks.STONE);
    }

    /**
     * Inserts the stack through the item capability of the block, the way a hopper or pipe does.
     */
    private static void insert(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        ResourceHandler<ItemResource> handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(handler != null, "The block should expose an item capability");
        try (Transaction tx = Transaction.open(null)) {
            int accepted = handler.insert(ItemResource.of(stack), stack.getCount(), tx);
            helper.assertTrue(accepted == stack.getCount(), "The block should take " + stack + ", accepted " + accepted);
            tx.commit();
        }
    }
}
