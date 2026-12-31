// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.optics.MeridianFault;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalNetwork;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalTrace;
import com.klikli_dev.principiamagica.content.meridian.recipe.MeridianRecipe;
import com.klikli_dev.principiamagica.content.meridian.recipe.MeridianStep;
import com.klikli_dev.principiamagica.content.meridian.recipe.SkyRequirement;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;
import java.util.Optional;

/**
 * Gametests of the Meridian ray rules: mandatory bends after every ingredient, node spacing, one phase per ray,
 * splitter/combiner phase reset, order-independent ray assignment and loop safety.
 */
public class MeridianRayGameTests {

    private static final BlockPos SINGLE_DAIS = new BlockPos(10, 2, 6);
    private static final BlockPos TWO_PHASE_DAIS = new BlockPos(8, 2, 8);

    public static void straightLineThroughTwoIngredientsFails(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = SINGLE_DAIS;
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get());

        BlockPos collectorPos = daisPos.offset(-8, 0, 0);
        BlockPos prismPos = daisPos.offset(-6, 0, 0);
        BlockPos lens1Pos = daisPos.offset(-4, 0, 0);
        BlockPos lens2Pos = daisPos.offset(-2, 0, 0);
        MeridianTestLayouts.placeSunfireLamp(helper, collectorPos.north());
        MeridianTestLayouts.placeCollector(helper, collectorPos, MeridianTestLayouts.EAST);
        MeridianTestLayouts.placePrism(helper, prismPos, MeridianTestLayouts.EAST, MeridianTestLayouts.SILT_GLEAM, 500);
        MeridianTestLayouts.placeLens(helper, lens1Pos, MeridianTestLayouts.EAST, Items.QUARTZ.getDefaultInstance());
        MeridianTestLayouts.placeLens(helper, lens2Pos, MeridianTestLayouts.EAST, ItemRegistry.NATRON.get().getDefaultInstance());

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(Items.SANDSTONE));
        dais.surveyNow(level);
        OpticalNetwork network = OpticalTrace.survey(level, helper.absolutePos(daisPos));

        assertBrokenAt(helper, dais, network, lens2Pos, MeridianFault.NOT_BENT_AFTER_INGREDIENT);
        helper.assertTrue(helper.getBlockEntity(lens1Pos, LibationBlockEntity.class).rayFailure() == null,
                "The first ingredient optic is not the offending node of the break");
        helper.succeed();
    }

    public static void lastIngredientStraightToDaisFails(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = SINGLE_DAIS;
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get());

        BlockPos collectorPos = daisPos.offset(-8, 0, 2);
        BlockPos prismPos = daisPos.offset(-6, 0, 2);
        BlockPos lens1Pos = daisPos.offset(-4, 0, 2);
        BlockPos mirrorPos = daisPos.offset(-2, 0, 2);
        BlockPos lens2Pos = daisPos.offset(-2, 0, 0);
        MeridianTestLayouts.placeSunfireLamp(helper, collectorPos.north());
        MeridianTestLayouts.placeCollector(helper, collectorPos, MeridianTestLayouts.EAST);
        MeridianTestLayouts.placePrism(helper, prismPos, MeridianTestLayouts.EAST, MeridianTestLayouts.SILT_GLEAM, 500);
        MeridianTestLayouts.placeLens(helper, lens1Pos, MeridianTestLayouts.EAST, Items.QUARTZ.getDefaultInstance());
        MeridianTestLayouts.placeMirror(helper, mirrorPos, MeridianTestLayouts.NORTH);
        MeridianTestLayouts.placeLens(helper, lens2Pos, MeridianTestLayouts.EAST, ItemRegistry.NATRON.get().getDefaultInstance());

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(Items.SANDSTONE));
        dais.surveyNow(level);
        OpticalNetwork network = OpticalTrace.survey(level, helper.absolutePos(daisPos));

        assertBrokenAt(helper, dais, network, daisPos, MeridianFault.NOT_BENT_AFTER_INGREDIENT);
        helper.assertTrue(helper.getBlockEntity(lens2Pos, LibationBlockEntity.class).rayFailure() == null,
                "The last Lens Stand itself is not the offending node when the ray breaks at the dais");
        helper.succeed();
    }

    public static void straightMirrorDoesNotCount(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = SINGLE_DAIS;
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get());

        BlockPos collectorPos = daisPos.offset(-8, 0, 0);
        BlockPos prismPos = daisPos.offset(-6, 0, 0);
        BlockPos lensPos = daisPos.offset(-4, 0, 0);
        BlockPos mirrorPos = daisPos.offset(-2, 0, 0);
        MeridianTestLayouts.placeSunfireLamp(helper, collectorPos.north());
        MeridianTestLayouts.placeCollector(helper, collectorPos, MeridianTestLayouts.EAST);
        MeridianTestLayouts.placePrism(helper, prismPos, MeridianTestLayouts.EAST, MeridianTestLayouts.SILT_GLEAM, 500);
        MeridianTestLayouts.placeLens(helper, lensPos, MeridianTestLayouts.EAST, Items.QUARTZ.getDefaultInstance());
        MeridianTestLayouts.placeMirror(helper, mirrorPos, MeridianTestLayouts.EAST);

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(Items.SANDSTONE));
        dais.surveyNow(level);
        OpticalNetwork network = OpticalTrace.survey(level, helper.absolutePos(daisPos));

        assertBrokenAt(helper, dais, network, daisPos, MeridianFault.NOT_BENT_AFTER_INGREDIENT);
        helper.assertTrue(helper.getBlockEntity(mirrorPos, LibationBlockEntity.class).rayFailure() == null,
                "A mirror aimed straight is not an offending node; the ray simply did not bend");
        helper.succeed();
    }

    public static void adjacentNodesFail(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = SINGLE_DAIS;
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get());

        BlockPos collectorPos = daisPos.west(2);
        BlockPos prismPos = daisPos.west(1);
        MeridianTestLayouts.placeSunfireLamp(helper, collectorPos.north());
        MeridianTestLayouts.placeCollector(helper, collectorPos, MeridianTestLayouts.EAST);
        MeridianTestLayouts.placePrism(helper, prismPos, MeridianTestLayouts.EAST, MeridianTestLayouts.GLAZE, 500);

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(Items.SANDSTONE));
        dais.surveyNow(level);
        OpticalNetwork network = OpticalTrace.survey(level, helper.absolutePos(daisPos));

        assertBrokenAt(helper, dais, network, prismPos, MeridianFault.TOO_CLOSE);
        helper.succeed();
    }

    public static void diagonalAdjacentNodesFail(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = SINGLE_DAIS;
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get());

        BlockPos collectorPos = daisPos.offset(-2, 0, 2);
        BlockPos prismPos = collectorPos.offset(1, 0, -1);
        MeridianTestLayouts.placeSunfireLamp(helper, collectorPos.west());
        MeridianTestLayouts.placeCollector(helper, collectorPos, MeridianTestLayouts.NE);
        MeridianTestLayouts.placePrism(helper, prismPos, MeridianTestLayouts.EAST, MeridianTestLayouts.GLAZE, 500);

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(Items.SANDSTONE));
        dais.surveyNow(level);
        OpticalNetwork network = OpticalTrace.survey(level, helper.absolutePos(daisPos));

        assertBrokenAt(helper, dais, network, prismPos, MeridianFault.TOO_CLOSE);
        helper.succeed();
    }

    public static void oneBlockGapWorks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = SINGLE_DAIS;
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get());

        BlockPos collectorPos = daisPos.offset(-6, 0, 0);
        BlockPos prismPos = daisPos.offset(-4, 0, 0);
        MeridianTestLayouts.placeSunfireLamp(helper, collectorPos.north());
        MeridianTestLayouts.placeCollector(helper, collectorPos, MeridianTestLayouts.EAST);
        MeridianTestLayouts.placePrism(helper, prismPos, MeridianTestLayouts.EAST, MeridianTestLayouts.SILT_GLEAM, 500);

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(Items.SANDSTONE));
        dais.surveyNow(level);
        OpticalNetwork network = OpticalTrace.survey(level, helper.absolutePos(daisPos));

        helper.assertTrue(network.brokenRays().isEmpty(), "A one-block gap between prism and dais is valid");
        helper.assertTrue(network.branches().size() == 1, "Expected one valid branch, got " + network.branches().size());
        OpticalNetwork.OpticalBranch branch = network.branches().getFirst();
        helper.assertTrue(branch.segments().size() == 1
                        && branch.segments().getFirst().chain().equals(MeridianTestLayouts.SILT_GLEAM),
                "The ray should carry the prism's chain to the dais");
        helper.assertTrue(dais.faults().isEmpty(), "A valid one-block gap must not report faults");
        helper.succeed();
    }

    public static void oneRayCannotServeTwoPhases(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = SINGLE_DAIS;
        MeridianTestLayouts.placeSinglePhaseLine(helper, daisPos, true, MeridianTestLayouts.GLAZE,
                Items.GLASS.getDefaultInstance(), ItemRegistry.BRASS_INGOT.get().getDefaultInstance());

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(ItemRegistry.RELAY_MIRROR.get()));
        dais.surveyNow(level);
        OpticalNetwork network = OpticalTrace.survey(level, helper.absolutePos(daisPos));

        helper.assertTrue(network.branches().size() == 1, "The setup has exactly one phase ray");
        helper.assertTrue(!dais.canStart(), "One ray must not start a two-phase recipe");
        helper.assertTrue(dais.faults().contains(MeridianFault.EACH_PHASE_NEEDS_OWN_RAY),
                "The dais should report that each phase needs its own ray, got " + dais.faults());
        helper.assertTrue(!dais.tryActivate(level, null), "Activation must be refused");
        helper.assertTrue(dais.getItem().is(ItemRegistry.RELAY_MIRROR.get()), "Centerpiece must remain on the dais");
        helper.succeed();
    }

    public static void twoPhaseSplitterCrafts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = TWO_PHASE_DAIS;
        MeridianTestLayouts.TwoPhaseBranches branches = MeridianTestLayouts.placeSplitterTwoPhaseLayout(helper, daisPos);

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(ItemRegistry.RELAY_MIRROR.get()));
        dais.surveyNow(level);
        OpticalNetwork network = OpticalTrace.survey(level, helper.absolutePos(daisPos));
        helper.assertTrue(network.branches().size() == 2, "The splitter layout must produce two phase rays");
        helper.assertTrue(dais.canStart(), "The two-phase splitter layout must be ready to start");
        int glazeKaBefore = branches.glazePrism().getLibation().ka();
        int shardKaBefore = branches.shardPrism().getLibation().ka();
        helper.assertTrue(dais.tryActivate(level, null), "Expected the two-phase splitter ritual to start");

        helper.runAfterDelay(260, () -> {
            ItemStack out = dais.getItem();
            helper.assertTrue(out.is(ItemRegistry.SPLITTER_PRISM.get()) && out.getCount() == 1,
                    "Expected 1x Splitter Prism output, got " + out);
            helper.assertTrue(branches.glazePrism().getLibation().ka() < glazeKaBefore,
                    "Expected Ka consumed from the Glaze branch prism");
            helper.assertTrue(branches.shardPrism().getLibation().ka() < shardKaBefore,
                    "Expected Ka consumed from the Shard branch prism");
            helper.assertTrue(branches.glassLens().getItem().isEmpty()
                            && branches.brassLens().getItem().isEmpty()
                            && branches.quartzLens().getItem().isEmpty(),
                    "Both phases should consume their Lens Stand reagents");
            helper.succeed();
        });
    }

    public static void twoPhaseSeparateCollectorsCrafts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = TWO_PHASE_DAIS;
        MeridianTestLayouts.TwoPhaseBranches branches = MeridianTestLayouts.placeSeparateCollectorTwoPhaseLayout(helper, daisPos);

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(ItemRegistry.RELAY_MIRROR.get()));
        dais.surveyNow(level);
        OpticalNetwork network = OpticalTrace.survey(level, helper.absolutePos(daisPos));
        helper.assertTrue(network.branches().size() == 2, "The separate-collector layout must produce two phase rays");
        helper.assertTrue(network.branches().getFirst().segments().getLast().chain().equals(MeridianTestLayouts.SHARD),
                "The Shard collector is scanned first, so the Shard branch should come first");
        helper.assertTrue(network.branches().getLast().segments().getLast().chain().equals(MeridianTestLayouts.GLAZE),
                "The Glaze collector is scanned second");
        helper.assertTrue(dais.canStart(), "Matching must succeed regardless of ray order");
        int glazeKaBefore = branches.glazePrism().getLibation().ka();
        int shardKaBefore = branches.shardPrism().getLibation().ka();
        helper.assertTrue(dais.tryActivate(level, null), "Expected the two-phase separate-collector ritual to start");

        helper.runAfterDelay(260, () -> {
            ItemStack out = dais.getItem();
            helper.assertTrue(out.is(ItemRegistry.SPLITTER_PRISM.get()) && out.getCount() == 1,
                    "Expected 1x Splitter Prism output, got " + out);
            helper.assertTrue(branches.glazePrism().getLibation().ka() < glazeKaBefore
                            && branches.shardPrism().getLibation().ka() < shardKaBefore,
                    "Expected both branch prisms to supply their Ka");
            helper.assertTrue(branches.glassLens().getItem().isEmpty()
                            && branches.brassLens().getItem().isEmpty()
                            && branches.quartzLens().getItem().isEmpty(),
                    "Both phases should consume their Lens Stand reagents");
            helper.succeed();
        });
    }

    public static void assignmentOrderIndependent(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = TWO_PHASE_DAIS;
        MeridianTestLayouts.TwoPhaseBranches branches = MeridianTestLayouts.placeSplitterTwoPhaseLayout(helper, daisPos);
        // Both rays now carry the same chain: the first branch has GLASS+BRASS, the second only GLASS.
        branches.shardPrism().libationTank().set(
                Libation.ofVolume(MeridianTestLayouts.GLAZE, 500));
        branches.quartzLens().setItem(new ItemStack(Items.GLASS));

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(Items.SANDSTONE));
        dais.surveyNow(level);
        OpticalNetwork network = OpticalTrace.survey(level, helper.absolutePos(daisPos));
        helper.assertTrue(network.branches().size() == 2, "Expected two rays");
        helper.assertTrue(network.branches().getFirst().segments().getLast().items().size() == 2,
                "The first scanned ray should be the two-ingredient ray");
        helper.assertTrue(network.branches().getLast().segments().getLast().items().size() == 1,
                "The second scanned ray should be the single-ingredient ray");

        MeridianRecipe custom = new MeridianRecipe(
                Ingredient.of(Items.SANDSTONE),
                List.of(
                        new MeridianStep(MeridianTestLayouts.GLAZE, 100, List.of(Ingredient.of(Items.GLASS)), 0.35F),
                        new MeridianStep(MeridianTestLayouts.GLAZE, 100,
                                List.of(Ingredient.of(Items.GLASS), Ingredient.of(ItemRegistry.BRASS_INGOT.get())), 0.35F)
                ),
                SkyRequirement.ANY, 0, 100, Optional.empty(), Optional.empty());

        Optional<List<OpticalNetwork.MatchedStep>> matched = network.matchesRecipe(custom);
        helper.assertTrue(matched.isPresent(), "Backtracking must find the solution when the first ray also matches step 1");
        List<OpticalNetwork.MatchedStep> steps = matched.get();
        helper.assertTrue(steps.get(0).lensPositions().equals(List.of(branches.quartzLens().getBlockPos())),
                "Step 1 must use the single-ingredient ray, got " + steps.get(0).lensPositions());
        helper.assertTrue(steps.get(1).lensPositions().equals(
                        List.of(branches.glassLens().getBlockPos(), branches.brassLens().getBlockPos())),
                "Step 2 must use the two-ingredient ray in exact travel order, got " + steps.get(1).lensPositions());
        helper.succeed();
    }

    public static void trunkContentBeforeSplitterDoesNotCount(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = SINGLE_DAIS;
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get());

        BlockPos collectorPos = daisPos.offset(-8, 0, 6);
        BlockPos prismPos = daisPos.offset(-6, 0, 4);
        BlockPos lensPos = daisPos.offset(-4, 0, 2);
        BlockPos splitterPos = daisPos.offset(-2, 0, 0);
        MeridianTestLayouts.placeSunfireLamp(helper, collectorPos.north());
        MeridianTestLayouts.placeCollector(helper, collectorPos, MeridianTestLayouts.NE);
        MeridianTestLayouts.placePrism(helper, prismPos, MeridianTestLayouts.NE, MeridianTestLayouts.GLAZE, 500);
        MeridianTestLayouts.placeLens(helper, lensPos, MeridianTestLayouts.NE, Items.GLASS.getDefaultInstance());
        MeridianTestLayouts.placeSplitter(helper, splitterPos, MeridianTestLayouts.NE, false);

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(Items.SANDSTONE));
        dais.surveyNow(level);
        OpticalNetwork network = OpticalTrace.survey(level, helper.absolutePos(daisPos));
        helper.assertTrue(network.brokenRays().isEmpty(), "The splitter branches reset the trunk state cleanly");
        helper.assertTrue(network.branches().size() == 1, "The East splitter branch should reach the dais");
        OpticalNetwork.OpticalBranch branch = network.branches().getFirst();
        helper.assertTrue(branch.segments().isEmpty(),
                "Nothing on the shared trunk may count as a phase segment for the branch");

        MeridianRecipe custom = new MeridianRecipe(
                Ingredient.of(Items.SANDSTONE),
                List.of(new MeridianStep(MeridianTestLayouts.GLAZE, 100, List.of(Ingredient.of(Items.GLASS)), 0.35F)),
                SkyRequirement.ANY, 0, 100, Optional.empty(), Optional.empty());
        helper.assertTrue(network.matchesRecipe(custom).isEmpty(),
                "The trunk prism and item must not satisfy a phase after the split");
        helper.assertTrue(!dais.canStart(), "Trunk content must not start a recipe");
        helper.succeed();
    }

    public static void loopSafe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = SINGLE_DAIS;
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get());

        BlockPos collectorPos = daisPos.offset(-8, 0, 0);
        BlockPos mirror1Pos = daisPos.offset(-6, 0, 0);
        BlockPos mirror2Pos = daisPos.offset(-6, 0, 2);
        MeridianTestLayouts.placeSunfireLamp(helper, collectorPos.north());
        MeridianTestLayouts.placeCollector(helper, collectorPos, MeridianTestLayouts.EAST);
        MeridianTestLayouts.placeMirror(helper, mirror1Pos, MeridianTestLayouts.SOUTH);
        MeridianTestLayouts.placeMirror(helper, mirror2Pos, MeridianTestLayouts.NORTH);

        OpticalNetwork network = OpticalTrace.survey(level, helper.absolutePos(daisPos));
        helper.assertTrue(network.branches().isEmpty(), "A mirror loop must not produce a phase ray");
        helper.assertTrue(network.brokenRays().isEmpty(), "A mirror loop simply terminates without a broken ray");
        helper.assertTrue(network.visualSegments().size() < 20,
                "A loop must terminate after bounded work, got " + network.visualSegments().size() + " segments");
        helper.succeed();
    }

    public static void combinerMergesIntoOneRayAndResetsTrunk(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = SINGLE_DAIS;
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get());

        BlockPos northCollectorPos = daisPos.offset(-2, 0, -4);
        BlockPos prismPos = daisPos.offset(-2, 0, -2);
        BlockPos combinerPos = daisPos.west(2);
        BlockPos southCollectorPos = daisPos.west(2).south(2);
        MeridianTestLayouts.placeSunfireLamp(helper, northCollectorPos.north());
        MeridianTestLayouts.placeCollector(helper, northCollectorPos, MeridianTestLayouts.SOUTH);
        MeridianTestLayouts.placePrism(helper, prismPos, MeridianTestLayouts.SOUTH, MeridianTestLayouts.GLAZE, 500);
        MeridianTestLayouts.placeSplitter(helper, combinerPos, MeridianTestLayouts.EAST, true);
        MeridianTestLayouts.placeSunfireLamp(helper, southCollectorPos.east());
        MeridianTestLayouts.placeCollector(helper, southCollectorPos, MeridianTestLayouts.NORTH);

        OpticalNetwork network = OpticalTrace.survey(level, helper.absolutePos(daisPos));
        helper.assertTrue(network.brokenRays().isEmpty(), "Both combined rays are valid and the merged ray reaches the dais");
        helper.assertTrue(network.branches().size() == 1, "A merged ray is one ray, got " + network.branches().size());
        OpticalNetwork.OpticalBranch branch = network.branches().getFirst();
        helper.assertTrue(Math.abs(branch.finalIntensity() - 1.5F) < 1.0E-4F,
                "Two 0.8 Solar collectors merged and capped at 1.5, got " + branch.finalIntensity());
        helper.assertTrue(branch.segments().isEmpty(), "Libation before the combiner must not count for the merged ray");
        helper.succeed();
    }

    private static void assertBrokenAt(GameTestHelper helper, MeridianDaisBlockEntity dais, OpticalNetwork network,
                                       BlockPos offenderRel, MeridianFault fault) {
        BlockPos offenderAbs = helper.absolutePos(offenderRel);
        helper.assertTrue(network.branches().isEmpty(),
                "A broken ray must not produce a usable branch, got " + network.branches());
        helper.assertTrue(network.brokenRays().stream().anyMatch(broken ->
                        broken.offendingPos().equals(offenderAbs) && broken.fault() == fault),
                "Expected broken ray at " + offenderRel + " with " + fault + ", got " + network.brokenRays());
        helper.assertTrue(network.faults().get(offenderAbs) == fault,
                "Expected fault " + fault + " on offending node " + offenderRel + ", got " + network.faults());
        helper.assertTrue(!network.visualSegments().isEmpty(), "A broken ray still draws its segments");
        OpticalNetwork.BeamSegment last = network.visualSegments().getLast();
        helper.assertTrue(last.error(), "The final visual segment of a broken ray must use the error colour");
        BlockEntity offenderBe = helper.getLevel().getBlockEntity(offenderAbs);
        helper.assertTrue(offenderBe instanceof OpticNode, "Offending node must be an optic");
        OpticNode offending = (OpticNode) offenderBe;
        helper.assertTrue(last.to().distanceTo(offending.opticalCenter()) < 1.0E-6,
                "Broken ray must end at the offending node optical centre");

        helper.assertTrue(!dais.canStart(), "A dais with a broken ray must not report ready to start");
        helper.assertTrue(dais.faults().contains(fault),
                "Dais should report " + fault + ", got " + dais.faults());
        helper.assertTrue(!dais.syncedBeams().isEmpty() && dais.syncedBeams().getLast().error(),
                "Synced dais beams should end with the error segment");
        if (!offenderAbs.equals(dais.getBlockPos())) {
            LibationBlockEntity optic = helper.getBlockEntity(offenderRel, LibationBlockEntity.class);
            helper.assertTrue(optic.rayFailure() == fault,
                    "Offending optic should expose " + fault + ", got " + optic.rayFailure());
        }
    }
}
