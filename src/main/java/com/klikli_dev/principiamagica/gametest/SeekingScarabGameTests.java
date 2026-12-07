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
import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabItem;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Outcome;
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

/**
 * Gametests for the Seeking Scarab: pure Gleam recharging in the Imbuing Trough,
 * target cycling, visited-site tracking, safe failure when no ruin is in range, and entity flight.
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
            helper.assertTrue(trough.blockedReason() == Outcome.Reason.NO_MATCHING_CORE, "Should report NO_MATCHING_CORE, got " + trough.blockedReason());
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
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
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
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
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
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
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
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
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

    /**
     * Fills a 14x14 pool with a stone seabed at y=1 and water at y=2..4 within the test area.
     */
    private static void buildPool(GameTestHelper helper) {
        for (int x = 1; x <= 14; x++) {
            for (int z = 1; z <= 14; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                for (int y = 2; y <= 4; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.WATER);
                }
            }
        }
    }

    private static ImbuingTroughBlockEntity trough(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegistry.IMBUING_TROUGH.get().defaultBlockState());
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
