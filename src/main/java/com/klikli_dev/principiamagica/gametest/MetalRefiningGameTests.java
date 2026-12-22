// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Offering;
import com.klikli_dev.principiamagica.content.chain.Operations;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.Settling;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationRecipe;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Gametests of the metal-free routes of the metal refining entries. Each route builds the chain of a metal's kernel from matter that is not the
 * metal, with the same operations the machines run, and the trough then crystallises the kernel from raw metal with that chain.
 */
public class MetalRefiningGameTests {

    private static final BlockPos ORIGIN = new BlockPos(3, 2, 3);

    private static final Chain SILT_ASH = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1));
    private static final Chain SAP_SILT_ASH = Chain.of(new Link(PrincipleRegistry.SAP, 1), new Link(PrincipleRegistry.SILT, 1),
            new Link(PrincipleRegistry.ASH, 1));
    private static final Chain GLEAM_ASH_GLEAM = Chain.of(new Link(PrincipleRegistry.GLEAM, 1), new Link(PrincipleRegistry.ASH, 1),
            new Link(PrincipleRegistry.GLEAM, 1));
    private static final Chain SHARD = Chain.of(new Link(PrincipleRegistry.SHARD, 1));
    private static final Chain LOAM_ASH = Chain.of(new Link(PrincipleRegistry.LOAM, 1), new Link(PrincipleRegistry.ASH, 1));
    private static final Chain GLAZE_GLEAM = Chain.of(new Link(PrincipleRegistry.GLAZE, 1), new Link(PrincipleRegistry.GLEAM, 1));

    /**
     * Iron: three flints stack in a slab into Silt Ash at Ka 750. The light union of the Wabet Basin unites them into Shard, 20% dissipated: Ka 600.
     * The trough crystallises the Shard from raw iron (500 Ka) into two iron kernels and keeps 100 Ka.
     */
    public static void metalFreeIronRouteCrystallisesIron(GameTestHelper helper) {
        Libation flints = Libation.EMPTY;
        for (int i = 0; i < 3; i++) {
            flints = settle(helper, flints, dissolve(Items.FLINT), "flint " + (i + 1));
        }
        expectLibation(helper, flints, Libation.fromKa(SILT_ASH, 750), "three flints");

        Libation shard = expectOk(helper, Operations.union(flints, Principle.Polarity.LIGHT, VesselLimits.T1), "light union of the flints");
        expectLibation(helper, shard, Libation.fromKa(SHARD, 600), "flints in the basin");

        crystallise(helper, shard, Items.RAW_IRON, "crystallisation/ore_kernel_iron_from_raw", kernel("iron"), 2);
    }

    /**
     * Copper: three logs stack in a slab into Sap Silt Ash at Ka 750. The light union unites the first Sap and Silt into Loam, leaving Loam Ash
     * at Ka 600. The trough crystallises Loam Ash from raw copper (500 Ka) into two copper kernels and keeps 100 Ka.
     */
    public static void metalFreeCopperRouteCrystallisesCopper(GameTestHelper helper) {
        Libation logs = Libation.EMPTY;
        for (int i = 0; i < 3; i++) {
            logs = settle(helper, logs, dissolve(Items.OAK_LOG), "log " + (i + 1));
        }
        expectLibation(helper, logs, Libation.fromKa(SAP_SILT_ASH, 750), "three logs");

        Libation loamAsh = expectOk(helper, Operations.union(logs, Principle.Polarity.LIGHT, VesselLimits.T1), "light union of the logs");
        expectLibation(helper, loamAsh, Libation.fromKa(LOAM_ASH, 600), "logs in the basin");

        crystallise(helper, loamAsh, Items.RAW_COPPER, "crystallisation/ore_kernel_copper_from_raw", kernel("copper"), 2);
    }

    /**
     * Gold: twenty feathers stack in a slab into Gleam Ash at Ka 1000, the base of the sema table. One glowstone dust dissolves into Gleam at Ka 500,
     * the addition. Five measures of 100 mB from each vase join into Gleam Ash Gleam at Ka 1500, which fills the output of 500 mB. The light union
     * unites Gleam and Ash into Glaze, 20% dissipated: Glaze Gleam at Ka 1200. The trough crystallises it from raw gold (1000 Ka) into two gold kernels.
     */
    public static void metalFreeGoldRouteCrystallisesGold(GameTestHelper helper) {
        Libation base = Libation.EMPTY;
        for (int i = 0; i < 20; i++) {
            base = settle(helper, base, dissolve(Items.FEATHER), "feather " + (i + 1));
        }
        expectLibation(helper, base, Libation.fromKa(Chain.of(new Link(PrincipleRegistry.GLEAM, 1), new Link(PrincipleRegistry.ASH, 1)), 1000),
                "twenty feathers in the lotus vase");

        Libation addition = dissolve(Items.GLOWSTONE_DUST);
        expectLibation(helper, addition, Libation.fromKa(Chain.of(new Link(PrincipleRegistry.GLEAM, 1)), 500), "glowstone dust in the papyrus vase");

        // The sema table joins a measure from each vase every cycle, the same way its plan does, and puts the result in its output of 500 mB.
        Libation output = Libation.EMPTY;
        for (int cycle = 0; cycle < 5; cycle++) {
            Libation basePortion = base.portion(Libation.MEASURE);
            Libation additionPortion = addition.portion(Libation.MEASURE);
            Libation joined = expectOk(helper, Settling.combine(basePortion, additionPortion, VesselLimits.T1), "sema join " + (cycle + 1)).libation();
            helper.assertTrue(Libation.accepted(output, joined, 500).equals(joined), "The sema output should take the join " + (cycle + 1));
            output = output.isEmpty() ? joined : Libation.fromKa(output.chain(), output.ka() + joined.ka());
            base = base.minus(basePortion);
            addition = addition.minus(additionPortion);
        }
        helper.assertTrue(base.isEmpty() && addition.isEmpty(), "Five measures should use up both vases, holds " + base + " and " + addition);
        expectLibation(helper, output, Libation.fromKa(GLEAM_ASH_GLEAM, 1500), "five measures in the sema output");

        Libation glazeGleam = expectOk(helper, Operations.union(output, Principle.Polarity.LIGHT, VesselLimits.T1), "light union of the sema output");
        expectLibation(helper, glazeGleam, Libation.fromKa(GLAZE_GLEAM, 1200), "sema output in the basin");

        crystallise(helper, glazeGleam, Items.RAW_GOLD, "crystallisation/ore_kernel_gold_from_raw", kernel("gold"), 2);
    }

    /**
     * Settles an offering onto the libation, the way a slab stacks identical chains, and fails the test if the settling is blocked.
     */
    private static Libation settle(GameTestHelper helper, Libation base, Libation offering, String what) {
        return expectOk(helper, Settling.offer(base, offering, VesselLimits.T1), what).libation();
    }

    /**
     * @return the libation of what the item dissolves into, from the offerings data map.
     */
    private static Libation dissolve(Item item) {
        return Offerings.get(item).map(Offering::dissolve).orElseThrow();
    }

    /**
     * Puts the libation into an imbuing trough in the light, seeds it with the raw metal and checks the kernels, the Ka left over and the input.
     * The libation must be the exact chain of the recipe, with enough Ka, the trough takes the recipe's Ka.
     */
    private static void crystallise(GameTestHelper helper, Libation libation, Item seed, String recipeId, Item kernel, int kernels) {
        CrystallisationRecipe recipe = recipe(helper, recipeId);
        helper.assertTrue(libation.chain().equals(recipe.chain()), "The route's chain " + libation.chain().text().getString()
                + " should be the chain of " + recipeId + ", " + recipe.chain().text().getString());
        helper.assertTrue(libation.ka() >= recipe.ka(), "The route's Ka " + libation.ka() + " should cover the " + recipe.ka() + " Ka of " + recipeId);

        ImbuingTroughBlockEntity trough = trough(helper);
        helper.setBlock(ORIGIN.above(), Blocks.GLOWSTONE);
        LightSettle.then(helper, ORIGIN.above(), LibationFlow.FULL_LIGHT, () -> {
            trough.libationTank().set(libation);
            ContainerGameTests.insertItem(helper, ORIGIN, new ItemStack(seed));

            helper.runAfterDelay(recipe.time() + 10, () -> {
                ItemStack output = trough.getOutput();
                helper.assertTrue(output.is(kernel) && output.getCount() == kernels, "The seed should crystallise into " + kernels
                        + " kernels, output is " + output);
                helper.assertTrue(trough.getInput().isEmpty(), "The seed should be used up, input is " + trough.getInput());
                helper.assertTrue(trough.getLibation().ka() == libation.ka() - recipe.ka(), "The crystallisation should take " + recipe.ka()
                        + " Ka, the trough holds " + trough.getLibation().ka() + " Ka");
                helper.succeed();
            });
        });
    }

    private static CrystallisationRecipe recipe(GameTestHelper helper, String id) {
        return (CrystallisationRecipe) helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc(id))).orElseThrow().value();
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

    private static ImbuingTroughBlockEntity trough(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.IMBUING_TROUGH.get().defaultBlockState());
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(ORIGIN));
        helper.assertTrue(blockEntity instanceof ImbuingTroughBlockEntity, "An imbuing trough should be at " + ORIGIN);
        return (ImbuingTroughBlockEntity) blockEntity;
    }

    private static void expectLibation(GameTestHelper helper, Libation actual, Libation expected, String what) {
        helper.assertTrue(actual.chain().equals(expected.chain()) && actual.ka() == expected.ka(),
                what + ": expected Ka " + expected.ka() + " of " + expected.chain().text().getString() + " but was Ka " + actual.ka()
                        + " of " + actual.chain().text().getString());
    }

    private static <T> T expectOk(GameTestHelper helper, Outcome<T> outcome, String what) {
        if (outcome instanceof Outcome.Ok<T> ok) {
            return ok.value();
        }
        helper.fail(what + " should have succeeded but was blocked: " + ((Outcome.Blocked<T>) outcome).reason());
        return null;
    }
}
