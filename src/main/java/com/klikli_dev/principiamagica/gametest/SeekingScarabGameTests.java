// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabData;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabLocator;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabTarget;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabVisitedSites;
import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabEntity;
import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabEntity.MoveAnim;
import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabEntity.Phase;
import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabItem;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlock;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuingRecipe;
import com.klikli_dev.principiamagica.registry.AttachmentTypeRegistry;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.List;

/**
 * Gametests for the Seeking Scarab: pure Gleam recharging in the Imbuing Trough,
 * target cycling, visited-site tracking, safe failure when no ruin is in range, entity flight, and the
 * underwater choreography (swim ahead, turn, swim to target) and the transitions between water and land.
 */
public class SeekingScarabGameTests {

    private static final BlockPos ORIGIN = new BlockPos(3, 2, 3);
    private static final Chain PURE_GLEAM = Chain.of(new Link(PrincipleRegistry.GLEAM, 1));
    private static final Chain SILT_ASH_GLEAM = Chain.of(
            new Link(PrincipleRegistry.SILT, 1),
            new Link(PrincipleRegistry.ASH, 1),
            new Link(PrincipleRegistry.GLEAM, 1)
    );

    public static void chargesWithPureGleam(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        // 150 Ka of pure Gleam -> 3 charges at 50 Ka/charge, leaving 0 Ka
        trough.libationTank().set(Libation.fromKa(PURE_GLEAM, 150));

        ItemStack scarab = new ItemStack(ItemRegistry.SEEKING_SCARAB.get());
        SeekingScarabItem.setData(scarab, new ScarabData(ScarabTarget.OCEAN, 0));
        insert(helper, ORIGIN, scarab);

        helper.runAfterDelay(imbuingTime(helper) + 10, () -> {
            ItemStack output = trough.getOutput();
            helper.assertTrue(output.is(ItemRegistry.SEEKING_SCARAB.get()), "Output should be a Seeking Scarab, got " + output);
            ScarabData data = SeekingScarabItem.getData(output);
            helper.assertTrue(data.charges() == 3, "150 Ka should add 3 charges, got " + data.charges());
            helper.assertTrue(data.target() == ScarabTarget.OCEAN, "Recharging should preserve target OCEAN, got " + data.target());
            helper.assertTrue(trough.getLibation().isEmpty(), "150 Ka should be fully consumed, remaining " + trough.getLibation().ka());
            helper.succeed();
        });
    }

    public static void chargeCapsAtMaxAndLeavesExcessKa(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        // Scarab has 6/8 charges (needs 2 = 100 Ka). Provide 250 Ka -> takes 100 Ka, leaves 150 Ka.
        trough.libationTank().set(Libation.fromKa(PURE_GLEAM, 250));

        ItemStack scarab = new ItemStack(ItemRegistry.SEEKING_SCARAB.get());
        SeekingScarabItem.setData(scarab, new ScarabData(ScarabTarget.TRAIL, 6));
        insert(helper, ORIGIN, scarab);

        helper.runAfterDelay(imbuingTime(helper) + 10, () -> {
            ItemStack output = trough.getOutput();
            ScarabData data = SeekingScarabItem.getData(output);
            helper.assertTrue(data.charges() == ScarabData.MAX_CHARGES, "Scarab should cap at 8 charges, got " + data.charges());
            helper.assertTrue(data.target() == ScarabTarget.TRAIL, "Recharging should preserve target TRAIL, got " + data.target());
            helper.assertTrue(trough.getLibation().ka() == 150, "2 charges (100 Ka) should leave 150 Ka, got " + trough.getLibation().ka());
            helper.succeed();
        });
    }

    public static void refusesNonPureGleam(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = trough(helper, ORIGIN);
        trough.libationTank().set(Libation.fromKa(SILT_ASH_GLEAM, 300));

        ItemStack scarab = new ItemStack(ItemRegistry.SEEKING_SCARAB.get());
        insert(helper, ORIGIN, scarab);

        helper.runAfterDelay(imbuingTime(helper) + 30, () -> {
            helper.assertTrue(trough.getOutput().isEmpty(), "Impure Gleam chain should not recharge scarab, output=" + trough.getOutput());
            helper.assertTrue(trough.getInput().is(ItemRegistry.SEEKING_SCARAB.get()), "Scarab should remain in input");
            helper.assertTrue(trough.blockedReason() == Outcome.Reason.WRONG_CHAIN, "Should report WRONG_CHAIN, got " + trough.blockedReason());
            helper.succeed();
        });
    }

    public static void fullScarabRefusedByTrough(GameTestHelper helper) {
        trough(helper, ORIGIN);
        ItemStack full = SeekingScarabItem.createCharged();
        ResourceHandler<ItemResource> handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(ORIGIN), Direction.UP);
        helper.assertTrue(handler != null, "Trough should expose item capability");
        try (Transaction tx = Transaction.open(null)) {
            int accepted = handler.insert(ItemResource.of(full), 1, tx);
            helper.assertTrue(accepted == 0, "Full scarab should not be accepted by trough, accepted=" + accepted);
        }
        helper.succeed();
    }

    public static void targetCyclesAndPersists(GameTestHelper helper) {
        ScarabData start = new ScarabData(ScarabTarget.DESERT, 4);
        ScarabTarget next = start.target().cycle(1);
        helper.assertTrue(next == ScarabTarget.OCEAN, "DESERT + 1 should be OCEAN, got " + next);
        ScarabTarget third = next.cycle(1);
        helper.assertTrue(third == ScarabTarget.TRAIL, "OCEAN + 1 should be TRAIL, got " + third);
        ScarabTarget wrapped = third.cycle(1);
        helper.assertTrue(wrapped == ScarabTarget.DESERT, "TRAIL + 1 should wrap to DESERT, got " + wrapped);
        ScarabTarget back = start.target().cycle(-1);
        helper.assertTrue(back == ScarabTarget.TRAIL, "DESERT - 1 should wrap to TRAIL, got " + back);

        ItemStack stack = new ItemStack(ItemRegistry.SEEKING_SCARAB.get());
        SeekingScarabItem.setData(stack, start.withTarget(ScarabTarget.OCEAN));
        ScarabData read = SeekingScarabItem.getData(stack);
        helper.assertTrue(read.target() == ScarabTarget.OCEAN && read.charges() == 4, "Data component should persist target and charges");
        helper.succeed();
    }

    public static void visitedSitesSkipsAndPersists(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        Identifier id = Identifier.withDefaultNamespace("desert_pyramid");
        ChunkPos chunkA = new ChunkPos(10, -20);
        ChunkPos chunkB = new ChunkPos(12, -20);

        ScarabVisitedSites initial = player.getData(AttachmentTypeRegistry.SCARAB_VISITED_SITES.get());
        helper.assertTrue(initial.count() == 0, "Initial visited sites should be empty");

        ScarabVisitedSites updated = initial.withVisited(Level.OVERWORLD, id, chunkA);
        player.setData(AttachmentTypeRegistry.SCARAB_VISITED_SITES.get(), updated);

        ScarabVisitedSites stored = player.getData(AttachmentTypeRegistry.SCARAB_VISITED_SITES.get());
        helper.assertTrue(stored.isVisited(Level.OVERWORLD, id, chunkA), "Chunk A should be marked visited");
        helper.assertTrue(!stored.isVisited(Level.OVERWORLD, id, chunkB), "Chunk B should still be unvisited");
        helper.succeed();
    }

    public static void noneInRangeDoesNotSpendCharge(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        ItemStack scarab = new ItemStack(ItemRegistry.SEEKING_SCARAB.get());
        SeekingScarabItem.setData(scarab, new ScarabData(ScarabTarget.DESERT, 5));
        player.setItemInHand(InteractionHand.MAIN_HAND, scarab);

        // In the flat GameTest world there are no desert pyramids in range
        scarab.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        ScarabData after = SeekingScarabItem.getData(player.getMainHandItem());
        helper.assertTrue(after.charges() == 5, "None in range must not spend a charge, charges=" + after.charges());
        helper.succeed();
    }

    public static void entityFliesAndDissolves(GameTestHelper helper) {
        Vec3 start = helper.absoluteVec(new Vec3(3.5, 3.0, 3.5));
        Vec3 dest = start.add(6.0, 0.0, 0.0);
        SeekingScarabEntity entity = new SeekingScarabEntity(helper.getLevel(), start.x, start.y, start.z);
        entity.launch(start, new Vec3(0.0, 0.0, 1.0), dest, ScarabTarget.DESERT, true);
        helper.getLevel().addFreshEntity(entity);

        helper.runAfterDelay(40, () -> {
            helper.assertTrue(entity.isAlive(), "Seeking scarab entity should still be active at tick 40");
            helper.assertTrue(entity.position().distanceTo(start) > 0.5, "Seeking scarab should have dropped/walked away from start");
        });

        helper.runAfterDelay(80, () -> {
            helper.assertTrue(entity.isAlive(), "Seeking scarab entity should still be flying at tick 80");
        });

        helper.runAfterDelay(190, () -> {
            helper.assertTrue(!entity.isAlive(), "Seeking scarab entity should have dissolved by tick 190");
            helper.succeed();
        });
    }

    public static void searchSessionRefundsWhenEmpty(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        ItemStack scarab = new ItemStack(ItemRegistry.SEEKING_SCARAB.get());
        SeekingScarabItem.setData(scarab, new ScarabData(ScarabTarget.DESERT, 4));
        player.setItemInHand(InteractionHand.MAIN_HAND, scarab);

        Vec3 start = helper.absoluteVec(new Vec3(3.5, 3.0, 3.5));
        SeekingScarabEntity entity = new SeekingScarabEntity(helper.getLevel(), start.x, start.y, start.z);
        entity.launchSearching(
                start,
                new Vec3(0.0, 0.0, 1.0),
                ScarabTarget.DESERT,
                ScarabLocator.SearchSession.empty(),
                player.getUUID(),
                InteractionHand.MAIN_HAND,
                true
        );
        helper.getLevel().addFreshEntity(entity);

        helper.runAfterDelay(5, () -> {
            helper.assertTrue(!entity.isAlive(), "Scarab should discard when search session finishes empty");
            ScarabData after = SeekingScarabItem.getData(player.getMainHandItem());
            helper.assertTrue(after.charges() == 5, "Failed async search should refund 1 charge (4 -> 5), got " + after.charges());
            helper.succeed();
        });
    }

    public static void swimsUnderwaterTowardTarget(GameTestHelper helper) {
        buildPool(helper);
        Vec3 start = helper.absoluteVec(new Vec3(2.5, 3.0, 2.5));
        Vec3 dest = helper.absoluteVec(new Vec3(12.5, 3.0, 2.5));
        SeekingScarabEntity entity = new SeekingScarabEntity(helper.getLevel(), start.x, start.y, start.z);
        entity.launch(start, new Vec3(1.0, 0.0, 0.0), dest, ScarabTarget.OCEAN, false);
        helper.getLevel().addFreshEntity(entity);

        helper.runAfterDelay(60, () -> {
            helper.assertTrue(entity.isAlive(), "Scarab should still be swimming at tick 60");
            helper.assertTrue(entity.getPhase() == SeekingScarabEntity.Phase.SWIM, "Scarab in water should swim, phase=" + entity.getPhase());
            helper.assertTrue(entity.isInWater(), "Scarab should stay in the water");
            double moved = entity.position().x - start.x;
            helper.assertTrue(moved > 2.0, "Scarab should have swum toward the underwater target, moved " + moved);
            helper.succeed();
        });
    }

    public static void fallingIntoWaterSwims(GameTestHelper helper) {
        buildPool(helper);
        Vec3 start = helper.absoluteVec(new Vec3(2.5, 5.2, 2.5));
        Vec3 dest = helper.absoluteVec(new Vec3(13.5, 3.0, 13.5));
        SeekingScarabEntity entity = new SeekingScarabEntity(helper.getLevel(), start.x, start.y, start.z);
        entity.launch(start, new Vec3(1.0, 0.0, 0.0), dest, ScarabTarget.OCEAN, false);
        helper.getLevel().addFreshEntity(entity);

        helper.runAfterDelay(60, () -> {
            helper.assertTrue(entity.isAlive(), "Scarab dropped into the pool should still be alive at tick 60");
            helper.assertTrue(entity.getPhase() == SeekingScarabEntity.Phase.SWIM,
                    "Falling into water should switch to swimming, phase=" + entity.getPhase());
            helper.succeed();
        });
    }

    public static void swimLeashHoldsScarabNearOwner(GameTestHelper helper) {
        buildPool(helper);
        ServerPlayer owner = MockPlayers.serverPlayer(helper);
        owner.setPos(helper.absoluteVec(new Vec3(2.5, 3.0, 2.5)));
        Vec3 start = helper.absoluteVec(new Vec3(3.5, 3.0, 3.5));
        Vec3 dest = helper.absoluteVec(new Vec3(14.5, 3.0, 14.5));
        SeekingScarabEntity entity = new SeekingScarabEntity(helper.getLevel(), start.x, start.y, start.z);
        entity.launch(start, new Vec3(1.0, 0.0, 0.0), dest, ScarabTarget.OCEAN, false);
        entity.setOwner(owner.getUUID());
        helper.getLevel().addFreshEntity(entity);

        helper.runAfterDelay(160, () -> {
            helper.assertTrue(entity.isAlive(), "Leashed scarab should still be alive at tick 160");
            double dist = entity.position().distanceTo(owner.position());
            helper.assertTrue(dist <= 8.5, "Leash should keep the scarab within 8 blocks of its owner, dist=" + dist);
            helper.assertTrue(dist >= 6.0, "Scarab should advance to the leash edge rather than stay at the owner, dist=" + dist);
            helper.succeed();
        });
    }

    public static void swimDissolvesOnArrivalUnderwater(GameTestHelper helper) {
        buildPool(helper);
        Vec3 start = helper.absoluteVec(new Vec3(9.5, 3.0, 2.5));
        Vec3 dest = helper.absoluteVec(new Vec3(10.5, 3.0, 2.5));
        SeekingScarabEntity entity = new SeekingScarabEntity(helper.getLevel(), start.x, start.y, start.z);
        entity.launch(start, new Vec3(1.0, 0.0, 0.0), dest, ScarabTarget.OCEAN, false);
        helper.getLevel().addFreshEntity(entity);

        helper.runAfterDelay(20, () -> {
            helper.assertTrue(!entity.isAlive(), "Scarab should dissolve once it reaches the underwater target");
            helper.succeed();
        });
    }

    public static void launchedInWaterSwimsAheadThenTurns(GameTestHelper helper) {
        buildPool(helper);
        ServerPlayer owner = MockPlayers.serverPlayer(helper);
        Vec3 start = helper.absoluteVec(new Vec3(2.5, 3.0, 2.5));
        owner.setPos(start);
        // Released facing +X, but the target lies to the +Z side, so the scarab has to turn.
        Vec3 dest = helper.absoluteVec(new Vec3(2.5, 3.0, 7.5));
        SeekingScarabEntity entity = new SeekingScarabEntity(helper.getLevel(), start.x, start.y, start.z);
        entity.launch(start, new Vec3(1.0, 0.0, 0.0), dest, ScarabTarget.OCEAN, false);
        entity.setOwner(owner.getUUID());
        helper.getLevel().addFreshEntity(entity);

        List<Phase> phases = new ArrayList<>();
        List<Vec3> positions = new ArrayList<>();
        sampleEachTick(helper, 150, () -> {
            phases.add(entity.getPhase());
            positions.add(entity.position());
        });

        helper.runAfterDelay(151, () -> {
            List<Phase> runs = phaseRuns(phases);
            helper.assertTrue(runs.size() >= 3 && runs.get(0) == Phase.SWIM_AHEAD && runs.get(1) == Phase.SWIM_TURN && runs.get(2) == Phase.SWIM,
                    "Underwater launch should run SWIM_AHEAD -> SWIM_TURN -> SWIM, got " + runs);
            for (Phase phase : phases) {
                helper.assertTrue(phase != Phase.FALL && phase != Phase.WALK && phase != Phase.SCAN && phase != Phase.TURN && phase != Phase.FLY,
                        "Underwater launch must not enter land phases, saw " + phase);
            }

            int aheadEnd = lastIndexOf(phases, Phase.SWIM_AHEAD);
            double awayFromOwner = positions.get(aheadEnd).distanceTo(start);
            helper.assertTrue(awayFromOwner >= 1.2, "Scarab should swim away from its owner first, moved " + awayFromOwner);

            int swimStart = firstIndexOf(phases, Phase.SWIM);
            helper.assertTrue(swimStart >= 0, "Scarab should reach the swim toward the target");
            Vec3 atSwimStart = positions.get(swimStart);
            helper.assertTrue(!entity.isAlive() || entity.position().distanceTo(dest) < atSwimStart.distanceTo(dest) - 1.0,
                    "Scarab should swim toward the target after turning, dist " + entity.position().distanceTo(dest));
            helper.succeed();
        });
    }

    public static void walkIntoWaterSwimsAhead(GameTestHelper helper) {
        buildShore(helper, 8);
        // Lands on the shore just short of the water, so the walk-ahead reaches the pool before it ends.
        Vec3 start = helper.absoluteVec(new Vec3(6.5, 3.0, 2.5));
        Vec3 dest = helper.absoluteVec(new Vec3(12.5, 3.0, 2.5));
        SeekingScarabEntity entity = new SeekingScarabEntity(helper.getLevel(), start.x, start.y, start.z);
        entity.launch(start, new Vec3(1.0, 0.0, 0.0), dest, ScarabTarget.OCEAN, false);
        helper.getLevel().addFreshEntity(entity);

        List<Phase> phases = new ArrayList<>();
        List<Boolean> wet = new ArrayList<>();
        List<Vec3> positions = new ArrayList<>();
        sampleEachTick(helper, 80, () -> {
            phases.add(entity.getPhase());
            wet.add(entity.isInWater());
            positions.add(entity.position());
        });

        helper.runAfterDelay(81, () -> {
            List<Phase> runs = phaseRuns(phases);
            int walkIndex = runs.indexOf(Phase.WALK);
            helper.assertTrue(walkIndex >= 0 && walkIndex + 1 < runs.size() && runs.get(walkIndex + 1) == Phase.SWIM_AHEAD,
                    "Walking into the pool should continue as a swim ahead, runs=" + runs);
            helper.assertTrue(!runs.contains(Phase.FLY), "Walk into water should not take off, runs=" + runs);

            int aheadStart = firstIndexOf(phases, Phase.SWIM_AHEAD);
            helper.assertTrue(wet.get(aheadStart), "The swim ahead should begin once the scarab is in the water");
            helper.assertTrue(positions.get(aheadStart + 1).x > positions.get(aheadStart).x,
                    "The scarab should keep moving east through the water after its walk-ahead became a swim");
            helper.succeed();
        });
    }

    /**
     * Released in the pool with a target on land past the shore. The scarab must leave the water within a few seconds, by
     * taking off from the surface, and must never go back in. It must not oscillate between swimming and walking at the
     * shoreline, which is what used to happen.
     */
    public static void swimBeachesAndTakesOff(GameTestHelper helper) {
        buildShore(helper, 8);
        Vec3 start = helper.absoluteVec(new Vec3(10.5, 3.0, 2.5));
        Vec3 dest = helper.absoluteVec(new Vec3(1.5, 2.0, 2.5));
        SeekingScarabEntity entity = new SeekingScarabEntity(helper.getLevel(), start.x, start.y, start.z);
        entity.launch(start, new Vec3(-1.0, 0.0, 0.0), dest, ScarabTarget.DESERT, false);
        helper.getLevel().addFreshEntity(entity);

        List<Phase> phases = new ArrayList<>();
        List<Boolean> wet = new ArrayList<>();
        List<MoveAnim> anims = new ArrayList<>();
        List<Boolean> alive = new ArrayList<>();
        sampleEachTick(helper, 150, () -> {
            phases.add(entity.getPhase());
            wet.add(entity.isInWater());
            anims.add(entity.moveAnim());
            alive.add(entity.isAlive());
        });

        helper.runAfterDelay(151, () -> {
            int takeOff = firstIndexOf(phases, Phase.FLY);
            helper.assertTrue(takeOff >= 0 && takeOff <= 90,
                    "Scarab should take off out of the water within 90 ticks, runs=" + phaseRuns(phases));
            for (int i = 0; i < takeOff; i++) {
                helper.assertTrue(wet.get(i), "Scarab must not leave the water before it takes off, dry at tick " + i + " in " + phases.get(i));
            }
            for (int i = takeOff; i < phases.size() && alive.get(i); i++) {
                helper.assertTrue(phases.get(i) == Phase.FLY, "Scarab must not swim again after taking off, saw " + phases.get(i) + " at tick " + i);
                helper.assertTrue(i > takeOff + 30 || anims.get(i) == MoveAnim.FLY,
                        "The flight out of the water should play the fly animation, anim=" + anims.get(i) + " at tick " + i);
                if (i >= takeOff + 30) {
                    helper.assertTrue(!wet.get(i), "Scarab must stay out of the water after takeoff, wet at tick " + i);
                }
            }
            helper.assertTrue(takeOff + 5 < alive.size() && alive.get(takeOff + 5),
                    "Scarab should still be flying a few ticks after taking off");
            helper.succeed();
        });
    }

    /**
     * A destination on land and high above the water. The scarab must cruise just under the surface, never break it while
     * swimming, and then break the surface and fly the rest of the way.
     */
    public static void targetAboveWaterCruisesNearSurfaceThenFliesOut(GameTestHelper helper) {
        buildShore(helper, 8);
        Vec3 start = helper.absoluteVec(new Vec3(12.5, 3.0, 2.5));
        Vec3 dest = helper.absoluteVec(new Vec3(2.5, 8.0, 2.5));
        double surface = helper.absoluteVec(new Vec3(2.5, 5.0, 2.5)).y;
        SeekingScarabEntity entity = new SeekingScarabEntity(helper.getLevel(), start.x, start.y, start.z);
        entity.launch(start, new Vec3(-1.0, 0.0, 0.0), dest, ScarabTarget.DESERT, false);
        helper.getLevel().addFreshEntity(entity);

        List<Phase> phases = new ArrayList<>();
        List<Double> heights = new ArrayList<>();
        List<MoveAnim> anims = new ArrayList<>();
        sampleEachTick(helper, 120, () -> {
            phases.add(entity.getPhase());
            heights.add(entity.getY());
            anims.add(entity.moveAnim());
        });

        helper.runAfterDelay(121, () -> {
            List<Phase> runs = phaseRuns(phases);
            int takeOff = firstIndexOf(phases, Phase.FLY);
            helper.assertTrue(takeOff > 0, "Scarab should take off toward the raised target, runs=" + runs);
            for (int i = 0; i < takeOff; i++) {
                helper.assertTrue(heights.get(i) <= surface + 1.0E-3,
                        "Scarab must not rise above the surface while swimming, y=" + heights.get(i) + " surface=" + surface + " at tick " + i);
            }
            double takeOffHeight = heights.get(takeOff);
            helper.assertTrue(takeOffHeight >= surface - 1.0 - 1.0E-3,
                    "Scarab should cruise near the surface before taking off, took off at y=" + takeOffHeight + " surface=" + surface);
            helper.assertTrue(anims.get(takeOff + 5) == MoveAnim.FLY, "The flight out should play the fly animation, anim=" + anims.get(takeOff + 5));
            helper.succeed();
        });
    }

    /**
     * Stalls in the pool: the destination is sealed in a stone ring it can never reach. With no owner to hold it back, the
     * scarab must give up and dissolve after the stuck time, well before the water lifetime cap.
     */
    public static void stuckScarabDissolvesWithoutProgress(GameTestHelper helper) {
        buildPool(helper);
        // A wall across the whole pool, taller than the surface. The destination lies four blocks behind it, beyond the
        // 2.5-block arrival radius, so the scarab stops at the wall rather than arriving.
        for (int z = 1; z <= 14; z++) {
            for (int y = 2; y <= 7; y++) {
                helper.setBlock(new BlockPos(10, y, z), Blocks.STONE);
            }
        }
        Vec3 start = helper.absoluteVec(new Vec3(3.5, 3.0, 12.5));
        Vec3 dest = helper.absoluteVec(new Vec3(14.5, 3.0, 12.5));
        SeekingScarabEntity entity = new SeekingScarabEntity(helper.getLevel(), start.x, start.y, start.z);
        entity.launch(start, new Vec3(1.0, 0.0, 0.0), dest, ScarabTarget.OCEAN, false);
        helper.getLevel().addFreshEntity(entity);

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(entity.isAlive(), "A stalled scarab should keep trying for the first 10 s");
        });
        helper.runAfterDelay(560, () -> {
            helper.assertTrue(!entity.isAlive(), "A scarab without progress should dissolve after the stuck time, phase=" + entity.getPhase());
            helper.succeed();
        });
    }

    /**
     * A water trip dissolves when its lifetime cap is reached. The owner stays in range at the leash, so the leash hold is
     * not mistaken for being stuck, and the cap is what ends the trip. The water cap is 90 s = 1800 ticks.
     */
    public static void waterTripDissolvesAtLifetimeCap(GameTestHelper helper) {
        buildPool(helper);
        ServerPlayer owner = MockPlayers.serverPlayer(helper);
        owner.setPos(helper.absoluteVec(new Vec3(2.5, 3.0, 2.5)));
        Vec3 start = helper.absoluteVec(new Vec3(3.5, 3.0, 3.5));
        Vec3 dest = helper.absoluteVec(new Vec3(14.5, 3.0, 14.5));
        SeekingScarabEntity entity = new SeekingScarabEntity(helper.getLevel(), start.x, start.y, start.z);
        entity.launch(start, new Vec3(1.0, 0.0, 0.0), dest, ScarabTarget.OCEAN, false);
        entity.setOwner(owner.getUUID());
        helper.getLevel().addFreshEntity(entity);

        helper.runAfterDelay(1790, () -> {
            helper.assertTrue(entity.isAlive(), "A water trip should last until the 90 s cap, dissolved early at phase " + entity.getPhase());
        });
        helper.runAfterDelay(1810, () -> {
            helper.assertTrue(!entity.isAlive(), "A water trip should dissolve at the 90 s cap, phase=" + entity.getPhase());
            helper.succeed();
        });
    }

    public static void landTurnToWaterTargetSwims(GameTestHelper helper) {
        buildShore(helper, 8);
        // Walks out on land facing +Z, then turns toward a target in the pool.
        Vec3 start = helper.absoluteVec(new Vec3(2.5, 3.0, 2.5));
        Vec3 dest = helper.absoluteVec(new Vec3(10.5, 3.0, 2.5));
        SeekingScarabEntity entity = new SeekingScarabEntity(helper.getLevel(), start.x, start.y, start.z);
        entity.launch(start, new Vec3(0.0, 0.0, 1.0), dest, ScarabTarget.OCEAN, false);
        helper.getLevel().addFreshEntity(entity);

        List<Phase> phases = new ArrayList<>();
        List<Vec3> positions = new ArrayList<>();
        sampleEachTick(helper, 70, () -> {
            phases.add(entity.getPhase());
            positions.add(entity.position());
        });

        helper.runAfterDelay(71, () -> {
            List<Phase> runs = phaseRuns(phases);
            helper.assertTrue(runs.contains(Phase.WALK) && runs.indexOf(Phase.TURN) > runs.indexOf(Phase.WALK),
                    "Land launch should walk then turn, runs=" + runs);
            helper.assertTrue(!runs.contains(Phase.SWIM_AHEAD) && !runs.contains(Phase.SWIM_TURN) && !runs.contains(Phase.SWIM_SCAN),
                    "Land launch with a water target should not enter water-start phases, runs=" + runs);
            int turnEnd = firstIndexOf(phases, Phase.SWIM);
            helper.assertTrue(turnEnd >= 0, "Turning toward the water target should switch to swimming, runs=" + runs);
            helper.assertTrue(runs.get(runs.indexOf(Phase.TURN) + 1) == Phase.SWIM, "TURN should be followed by SWIM, runs=" + runs);
            double advanced = entity.position().x - positions.get(turnEnd).x;
            helper.assertTrue(advanced > 0.5 || !entity.isAlive(), "Scarab should head for the water target after turning, advanced " + advanced);
            helper.succeed();
        });
    }

    public static void swimAheadStaysBelowSurface(GameTestHelper helper) {
        buildPool(helper);
        // Launched near the surface: it must not be lifted out of the water while swimming ahead.
        Vec3 start = helper.absoluteVec(new Vec3(2.5, 4.9, 2.5));
        double surface = helper.absoluteVec(new Vec3(2.5, 5.0, 2.5)).y;
        Vec3 dest = helper.absoluteVec(new Vec3(2.5, 3.0, 12.5));
        SeekingScarabEntity entity = new SeekingScarabEntity(helper.getLevel(), start.x, start.y, start.z);
        entity.launch(start, new Vec3(1.0, 0.0, 0.0), dest, ScarabTarget.OCEAN, false);
        helper.getLevel().addFreshEntity(entity);

        List<Phase> phases = new ArrayList<>();
        List<Boolean> wet = new ArrayList<>();
        List<Double> heights = new ArrayList<>();
        sampleEachTick(helper, 45, () -> {
            phases.add(entity.getPhase());
            wet.add(entity.isInWater());
            heights.add(entity.getY());
        });

        helper.runAfterDelay(46, () -> {
            helper.assertTrue(!phases.contains(Phase.FLY), "Scarab must not fly out of the water, runs=" + phaseRuns(phases));
            for (int i = 0; i < heights.size(); i++) {
                helper.assertTrue(heights.get(i) <= surface + 1.0E-3,
                        "Scarab rose above the surface at tick " + (i + 1) + ", y=" + heights.get(i) + " surface=" + surface);
            }
            helper.succeed();
        });
    }

    /**
     * Schedules {@code sample} once per tick for the first {@code ticks} ticks. Each tick gets its own runnable, because
     * the game test framework keys scheduled tasks by runnable identity and would otherwise keep only the last one.
     */
    private static void sampleEachTick(GameTestHelper helper, int ticks, Runnable sample) {
        for (int tick = 1; tick <= ticks; tick++) {
            helper.runAfterDelay(tick, () -> sample.run());
        }
    }

    /** Collapses consecutive equal phases, e.g. {@code [FALL, FALL, WALK]} becomes {@code [FALL, WALK]}. */
    private static List<Phase> phaseRuns(List<Phase> phases) {
        List<Phase> runs = new ArrayList<>();
        for (Phase phase : phases) {
            if (runs.isEmpty() || runs.get(runs.size() - 1) != phase) {
                runs.add(phase);
            }
        }
        return runs;
    }

    private static int firstIndexOf(List<Phase> phases, Phase phase) {
        return phases.indexOf(phase);
    }

    private static int lastIndexOf(List<Phase> phases, Phase phase) {
        return phases.lastIndexOf(phase);
    }

    /**
     * Fills a 14x14 area with a stone floor at y=1 and water at y=2..4. Columns with x below {@code shoreX} are dry land.
     * <p>
     * The area above is cleared, since the test template can have blocks overhead that would hide the water column.
     * Placed water spreads into adjacent air, so the pool is walled in, and the shore gets a pressure plate at floor level
     * (water cannot replace it, but the scarab can cross it) with stone above, so the dry strip stays dry.
     */
    private static void buildShore(GameTestHelper helper, int shoreX) {
        for (int x = 1; x <= 14; x++) {
            for (int z = 1; z <= 14; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                for (int y = 2; y <= 7; y++) {
                    helper.setBlock(new BlockPos(x, y, z), x >= shoreX && y <= 4 ? Blocks.WATER : Blocks.AIR);
                }
            }
        }
        for (int x = 0; x <= 15; x++) {
            for (int y = 2; y <= 4; y++) {
                helper.setBlock(new BlockPos(x, y, 0), Blocks.STONE);
                helper.setBlock(new BlockPos(x, y, 15), Blocks.STONE);
            }
        }
        for (int z = 1; z <= 14; z++) {
            for (int y = 2; y <= 4; y++) {
                helper.setBlock(new BlockPos(15, y, z), Blocks.STONE);
            }
        }
        if (shoreX > 1) {
            int dam = shoreX - 1;
            for (int z = 1; z <= 14; z++) {
                helper.setBlock(new BlockPos(dam, 2, z), Blocks.STONE_PRESSURE_PLATE);
                helper.setBlock(new BlockPos(dam, 3, z), Blocks.STONE);
                helper.setBlock(new BlockPos(dam, 4, z), Blocks.STONE);
            }
        }
    }

    /**
     * Fills a 14x14 pool with a stone seabed at y=1 and water at y=2..4 within the test area.
     */
    private static void buildPool(GameTestHelper helper) {
        buildShore(helper, 1);
    }

    private static ImbuingTroughBlockEntity trough(GameTestHelper helper, BlockPos pos) {
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(pos), Direction.NORTH);
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        helper.assertTrue(blockEntity instanceof ImbuingTroughBlockEntity, "An imbuing trough should be at " + pos);
        return (ImbuingTroughBlockEntity) blockEntity;
    }

    private static void insert(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        ResourceHandler<ItemResource> handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(handler != null, "Trough should expose item capability");
        try (Transaction tx = Transaction.open(null)) {
            int accepted = handler.insert(ItemResource.of(stack), stack.getCount(), tx);
            helper.assertTrue(accepted == stack.getCount(), "Trough should accept " + stack + ", accepted=" + accepted);
            tx.commit();
        }
    }

    private static int imbuingTime(GameTestHelper helper) {
        Recipe<?> recipe = helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc("imbuing/seeking_scarab")))
                .orElseThrow()
                .value();
        return ((ImbuingRecipe) recipe).time();
    }
}
