// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Offering;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.libation.AmountSmoother;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.LibationTank;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.libation.RecipeCache;
import com.klikli_dev.principiamagica.content.libation.SyncThrottle;
import com.klikli_dev.principiamagica.content.libation.drying.DryingSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlock;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.slab.SpoutSide;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlock;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.principle.recipe.DryingRecipe;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;

public class LibationGameTests {

    /**
     * A spout placed on the north side of a slab opens the north rim, and removing the spout closes it again.
     */
    public static void spoutOpensHoleInSlab(GameTestHelper helper) {
        BlockPos slab = new BlockPos(3, 2, 3);
        BlockPos spout = new BlockPos(3, 2, 2);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        helper.assertBlockProperty(slab, LibationSlabBlock.SPOUT, SpoutSide.NONE);

        helper.setBlock(spout, BlockRegistry.LIBATION_SPOUT.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        helper.runAfterDelay(1, () -> {
            helper.assertBlockProperty(slab, LibationSlabBlock.SPOUT, SpoutSide.NORTH);

            helper.destroyBlock(spout);
            helper.runAfterDelay(1, () -> {
                helper.assertBlockProperty(slab, LibationSlabBlock.SPOUT, SpoutSide.NONE);
                helper.succeed();
            });
        });
    }

    /**
     * A spout drops off when the slab it is attached to is removed.
     */
    public static void spoutPopsOffWhenHostIsRemoved(GameTestHelper helper) {
        BlockPos slab = new BlockPos(3, 2, 3);
        BlockPos spout = new BlockPos(3, 2, 2);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        helper.setBlock(spout, BlockRegistry.LIBATION_SPOUT.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));

        helper.destroyBlock(slab);
        helper.runAfterDelay(1, () -> {
            helper.assertBlockState(spout, state -> state.isAir(), state -> Component.literal("The spout should be removed with its host"));
            helper.succeed();
        });
    }

    /**
     * A spout placed on the side of a slab is open when no redstone signal reaches it.
     */
    public static void spoutIsPlacedOpen(GameTestHelper helper) {
        BlockPos slab = new BlockPos(3, 2, 3);
        BlockPos spout = new BlockPos(3, 2, 2);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        placeSpoutByItem(helper, slab, spout);

        helper.runAfterDelay(1, () -> {
            helper.assertBlockProperty(spout, BlockStateProperties.OPEN, true);
            helper.assertBlockProperty(spout, BlockStateProperties.POWERED, false);
            helper.succeed();
        });
    }

    /**
     * Redstone is a stop valve: a signal at the spout closes it, the same way it closed the vessel taps.
     */
    public static void spoutClosesFromRedstone(GameTestHelper helper) {
        BlockPos slab = new BlockPos(3, 2, 3);
        BlockPos spout = new BlockPos(3, 2, 2);
        BlockPos power = new BlockPos(3, 2, 1);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        placeSpoutByItem(helper, slab, spout);
        helper.setBlock(power, Blocks.REDSTONE_BLOCK);

        helper.runAfterDelay(2, () -> {
            helper.assertBlockProperty(spout, BlockStateProperties.POWERED, true);
            helper.assertBlockProperty(spout, BlockStateProperties.OPEN, false);
            helper.succeed();
        });
    }

    /**
     * Once the redstone signal ends the spout opens again, on the falling edge.
     */
    public static void spoutReopensWhenUnpowered(GameTestHelper helper) {
        BlockPos slab = new BlockPos(3, 2, 3);
        BlockPos spout = new BlockPos(3, 2, 2);
        BlockPos power = new BlockPos(3, 2, 1);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        placeSpoutByItem(helper, slab, spout);
        helper.setBlock(power, Blocks.REDSTONE_BLOCK);

        helper.runAfterDelay(2, () -> {
            helper.assertBlockProperty(spout, BlockStateProperties.OPEN, false);
            helper.setBlock(power, Blocks.AIR);
            helper.runAfterDelay(2, () -> {
                helper.assertBlockProperty(spout, BlockStateProperties.POWERED, false);
                helper.assertBlockProperty(spout, BlockStateProperties.OPEN, true);
                helper.succeed();
            });
        });
    }

    /**
     * A spout opened by hand stays open through neighbour updates. Only a redstone edge changes it.
     */
    public static void handOpenedSpoutSurvivesNeighbourUpdate(GameTestHelper helper) {
        BlockPos slab = new BlockPos(3, 2, 3);
        BlockPos spout = new BlockPos(3, 2, 2);
        BlockPos neighbour = new BlockPos(3, 1, 2);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        helper.setBlock(spout, BlockRegistry.LIBATION_SPOUT.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(BlockStateProperties.OPEN, true));

        helper.setBlock(neighbour, Blocks.STONE);
        helper.runAfterDelay(2, () -> {
            helper.assertBlockProperty(spout, BlockStateProperties.OPEN, true);
            helper.succeed();
        });
    }

    /**
     * A spout placed on a slab by a plain right-click with the spout in hand. The slab takes no water, queues nothing and keeps its libation.
     */
    public static void spoutPlacesOnSlabFromHand(GameTestHelper helper) {
        BlockPos slab = new BlockPos(3, 2, 3);
        BlockPos spout = new BlockPos(3, 2, 2);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        LibationSlabBlockEntity be = (LibationSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(slab));
        Libation stored = be.getStored();
        int water = be.getWater();

        useItemOnHost(helper, slab, Direction.NORTH, new ItemStack(ItemRegistry.LIBATION_SPOUT.get()));

        helper.assertBlockState(spout, state -> state.is(BlockRegistry.LIBATION_SPOUT.get()),
                state -> Component.literal("A plain right-click with a spout should place it on the slab"));
        helper.assertTrue(be.getQueuedItems() == 0 && be.getWater() == water && be.getStored().equals(stored),
                "The slab should not take the spout, queued " + be.getQueuedItems() + ", water " + be.getWater());
        helper.succeed();
    }

    /**
     * A plain right-click on the imbuing trough with a vessel tap in hand does not take the tap into the trough. The tap is not placed either,
     * as the trough is not a host of a tap.
     */
    public static void tapIsNotTakenByTrough(GameTestHelper helper) {
        BlockPos trough = new BlockPos(3, 2, 3);
        BlockPos tap = new BlockPos(3, 2, 2);
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(trough), Direction.SOUTH);
        ImbuingTroughBlockEntity be = (ImbuingTroughBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(trough));

        useItemOnHost(helper, trough, Direction.NORTH, new ItemStack(ItemRegistry.VESSEL_TAP.get()));

        helper.assertTrue(be.getInput().isEmpty(), "The trough should not take the tap, holds " + be.getInput());
        helper.assertBlockState(tap, state -> state.isAir(), state -> Component.literal("A tap should not be placed on a trough"));
        helper.succeed();
    }

    /**
     * A right-click on a host with an item in hand, as a player makes it: the vanilla item use of the server, with the host's block use first.
     * Returns the result of the use.
     */
    static InteractionResult useItemOnHost(GameTestHelper helper, BlockPos host, Direction face, ItemStack stack) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos absolute = helper.absolutePos(host);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolute), face, absolute, false);
        return player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND, hit);
    }

    /**
     * Places a spout item on the north side of the slab, the way a player does, so the spout takes its placement state.
     */
    private static void placeSpoutByItem(GameTestHelper helper, BlockPos slab, BlockPos spout) {
        Player player = MockPlayers.serverPlayer(helper);
        ItemStack stack = new ItemStack(ItemRegistry.LIBATION_SPOUT.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos absoluteSlab = helper.absolutePos(slab);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absoluteSlab), Direction.NORTH, absoluteSlab, false);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertBlockState(spout, state -> state.is(BlockRegistry.LIBATION_SPOUT.get()), state -> Component.literal("The spout item should place a spout"));
    }

    /**
     * Without any spout the slab still dissolves a washed item: its water covers the principles and they are kept in its storage.
     */
    public static void slabDissolvesWithoutSpout(GameTestHelper helper) {
        BlockPos slab = new BlockPos(3, 2, 3);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        LibationSlabBlockEntity be = stockSlab(helper, slab);

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(be.getStored().volume() == 125, "The slab should store the 125 mB of coal's Ash Silt without a spout, stored " + be.getStored().volume());
            helper.succeed();
        });
    }

    /**
     * Breaking a slab keeps its water, its libation and its queue in the item, and placing the item again restores all three. The queue
     * is not dropped into the world.
     */
    public static void slabBreakKeepsContentsAcrossReplace(GameTestHelper helper) {
        BlockPos slab = new BlockPos(3, 2, 3);
        helper.setBlock(slab.below(), Blocks.STONE);
        LibationSlabBlockEntity be = ContainerGameTests.slabWithWater(helper, slab);
        ContainerGameTests.insertLibation(helper, slab, Libation.ofVolume(Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1)), 500));
        ContainerGameTests.insertItem(helper, slab, new ItemStack(Items.GRAVEL, 2));
        ContainerGameTests.insertItem(helper, slab, new ItemStack(Items.OAK_SAPLING));

        int water = be.getWater();
        Libation stored = be.getStored();
        List<ItemStack> queue = be.getQueue();
        helper.assertTrue(water > 0 && !stored.isEmpty() && queue.size() == 2,
                "The slab should hold water, libation and two queued stacks before it is broken");

        // The helper's destroyBlock does not drop the loot, so the level breaks the block with its drops
        helper.getLevel().destroyBlock(helper.absolutePos(slab), true);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(slab)).inflate(2));
        helper.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(ItemRegistry.LIBATION_SLAB.get()),
                "Breaking the slab should drop one slab item and nothing else, dropped " + drops.size() + " entities");
        ItemStack item = drops.getFirst().getItem().copy();
        drops.getFirst().discard();

        Player player = MockPlayers.serverPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        BlockPos floor = helper.absolutePos(slab.below());
        item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor), Direction.UP, floor, false)));

        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(slab)) instanceof LibationSlabBlockEntity,
                "Placing the slab item should place a slab");
        LibationSlabBlockEntity placed = (LibationSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(slab));
        helper.assertTrue(placed.getWater() == water, "The water should survive the break, was " + water + ", is " + placed.getWater());
        helper.assertTrue(placed.getStored().equals(stored), "The libation should survive the break, was " + stored + ", is " + placed.getStored());
        helper.assertTrue(sameStacks(placed.getQueue(), queue), "The queue should survive the break, was " + describeStacks(queue) + ", is " + describeStacks(placed.getQueue()));
        helper.succeed();
    }

    /**
     * Stacks are the same when they hold the same item with the same components, in the same count, in the same order. Compared
     * this way, because the restored stacks carry the item's default components explicitly.
     */
    private static boolean sameStacks(List<ItemStack> actual, List<ItemStack> expected) {
        if (actual.size() != expected.size()) {
            return false;
        }
        for (int index = 0; index < actual.size(); index++) {
            ItemStack a = actual.get(index);
            ItemStack e = expected.get(index);
            if (a.getCount() != e.getCount() || !ItemStack.isSameItemSameComponents(a, e)) {
                return false;
            }
        }
        return true;
    }

    private static String describeStacks(List<ItemStack> stacks) {
        return stacks.stream().map(stack -> stack.getCount() + " " + stack.getItem()).toList().toString();
    }

    /**
     * Stored principles wait while the spout is closed, and drain into the trough below once the spout is open.
     */
    public static void slabDrainsOnlyThroughOpenSpout(GameTestHelper helper) {
        BlockPos slab = new BlockPos(3, 3, 3);
        BlockPos spout = new BlockPos(3, 3, 2);
        BlockPos trough = new BlockPos(3, 1, 2);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        helper.setBlock(spout, BlockRegistry.LIBATION_SPOUT.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(trough), Direction.SOUTH);
        LibationSlabBlockEntity be = stockSlab(helper, slab);
        ImbuingTroughBlockEntity troughBe = (ImbuingTroughBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(trough));

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(be.getStored().volume() == 125, "A closed spout should keep the principles in storage, stored " + be.getStored().volume());
            helper.assertTrue(troughBe.getLibation().volume() == 0, "A closed spout should not drain, trough holds " + troughBe.getLibation().volume());

            helper.setBlock(spout, BlockRegistry.LIBATION_SPOUT.get().defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                    .setValue(BlockStateProperties.OPEN, true));
            helper.runAfterDelay(120, () -> {
                helper.assertTrue(be.getStored().volume() == 0, "An open spout should drain the storage, stored " + be.getStored().volume());
                helper.assertTrue(troughBe.getLibation().volume() == 125, "The trough should receive the 125 mB, holds " + troughBe.getLibation().volume());
                helper.succeed();
            });
        });
    }

    /**
     * The drying slab dries its input into the output, which needs light above the slab.
     */
    public static void dryingSlabDriesIntoOutput(GameTestHelper helper) {
        int time = dryingTime(helper);
        BlockPos slab = new BlockPos(3, 2, 3);
        DryingSlabBlockEntity be = dryingSlabPlaced(helper, slab);

        LightSettle.then(helper, slab.above(), LibationFlow.FULL_LIGHT, () -> {
            holdAndUse(MockPlayers.serverPlayer(helper), new ItemStack(ItemRegistry.WET_AXIOM_OF_HARVEST.get()), be);
            helper.runAfterDelay(time + 10, () -> {
                helper.assertTrue(be.getOutput().is(ItemRegistry.AXIOM_OF_HARVEST.get()), "The slab should dry the item into the axiom, output is " + be.getOutput());
                helper.assertTrue(be.getInput().isEmpty(), "The dried item should leave the input, holds " + be.getInput());
                helper.succeed();
            });
        });
    }

    /**
     * One sugar cane dries into exactly two paper at the standard drying time. The cane leaves the input, and a player takes both
     * paper back from the output with an empty hand.
     */
    public static void dryingSlabDriesSugarCaneIntoTwoPaper(GameTestHelper helper) {
        int time = ImbuingGameTests.recipeTime(helper, "drying/sugar_cane");
        BlockPos slab = new BlockPos(3, 2, 3);
        DryingSlabBlockEntity be = dryingSlabPlaced(helper, slab);
        Player player = MockPlayers.serverPlayer(helper);

        LightSettle.then(helper, slab.above(), LibationFlow.FULL_LIGHT, () -> {
            holdAndUse(player, new ItemStack(Items.SUGAR_CANE), be);
            helper.runAfterDelay(time + 10, () -> {
                helper.assertTrue(be.getOutput().is(Items.PAPER) && be.getOutput().getCount() == 2,
                        "One sugar cane should dry into exactly two paper, output is " + be.getOutput());
                helper.assertTrue(be.getInput().isEmpty(), "The cane should leave the input, holds " + be.getInput());

                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                be.useWithoutItem(player);
                helper.assertTrue(be.getOutput().isEmpty(), "The output should be empty once taken, holds " + be.getOutput());
                helper.assertTrue(player.getInventory().countItem(Items.PAPER) == 2,
                        "The player should get both paper back, has " + player.getInventory().countItem(Items.PAPER));
                helper.succeed();
            });
        });
    }

    /**
     * A torch beside the slab, under a roof, is the only light there is. It reads 12 above the slab, which is full speed, so the slab dries
     * in the full time, as it does in daylight.
     */
    public static void dryingSlabDriesByTorchlight(GameTestHelper helper) {
        int time = dryingTime(helper);
        BlockPos slab = new BlockPos(3, 2, 3);
        cage(helper, new BlockPos(2, 1, 2), new BlockPos(5, 4, 5));
        helper.setBlock(slab, BlockRegistry.DRYING_SLAB.get().defaultBlockState());
        helper.setBlock(slab.east(), Blocks.TORCH);
        DryingSlabBlockEntity be = (DryingSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(slab));

        LightSettle.then(helper, slab.above(), 12, () -> {
            holdAndUse(MockPlayers.serverPlayer(helper), new ItemStack(ItemRegistry.WET_AXIOM_OF_HARVEST.get()), be);
            helper.runAfterDelay(time + 10, () -> {
                helper.assertTrue(be.getOutput().is(ItemRegistry.AXIOM_OF_HARVEST.get()),
                        "A torch beside the slab should dry the item in full time, output is " + be.getOutput());
                helper.succeed();
            });
        });
    }

    /**
     * The drying rate is the light over 12, capped at full speed: a torch's 12 and daylight's 15 both dry at full speed, dimmer light is
     * proportionally slower, and no light waits.
     */
    public static void dryingRateScalesWithLightUpToTorchlight(GameTestHelper helper) {
        helper.assertTrue(DryingSlabBlockEntity.rate(0) == 0.0F, "No light dries nothing");
        helper.assertTrue(DryingSlabBlockEntity.rate(6) == 0.5F, "Half the full light is half the speed, got " + DryingSlabBlockEntity.rate(6));
        helper.assertTrue(DryingSlabBlockEntity.rate(12) == 1.0F, "A torch beside the slab dries at full speed, got " + DryingSlabBlockEntity.rate(12));
        helper.assertTrue(DryingSlabBlockEntity.rate(15) == 1.0F, "Daylight dries at full speed, got " + DryingSlabBlockEntity.rate(15));
        helper.succeed();
    }

    /**
     * Walls the box in with stone, a floor and a roof, and clears its inside, so no sky light reaches the slab.
     */
    static void cage(GameTestHelper helper, BlockPos min, BlockPos max) {
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    boolean shell = x == min.getX() || x == max.getX() || y == min.getY() || y == max.getY()
                            || z == min.getZ() || z == max.getZ();
                    helper.setBlock(new BlockPos(x, y, z), (shell ? Blocks.STONE : Blocks.AIR).defaultBlockState());
                }
            }
        }
    }

    /**
     * Axioms stack to one, so once the output holds an axiom the next dried item cannot merge into it. The slab then stalls
     * and keeps the next item in its input.
     */
    public static void dryingSlabStallsWhenOutputIsFull(GameTestHelper helper) {
        int time = dryingTime(helper);
        BlockPos slab = new BlockPos(3, 2, 3);
        DryingSlabBlockEntity be = dryingSlabPlaced(helper, slab);

        LightSettle.then(helper, slab.above(), LibationFlow.FULL_LIGHT, () -> {
            holdAndUse(MockPlayers.serverPlayer(helper), new ItemStack(ItemRegistry.WET_AXIOM_OF_HARVEST.get()), be);
            helper.runAfterDelay(time + 10, () -> {
                helper.assertTrue(be.getOutput().is(ItemRegistry.AXIOM_OF_HARVEST.get()) && be.getOutput().getCount() == 1, "The first item should be dried into one axiom, output is " + be.getOutput());
                holdAndUse(MockPlayers.serverPlayer(helper), new ItemStack(ItemRegistry.WET_AXIOM_OF_HARVEST.get()), be);

                helper.runAfterDelay(time + 10, () -> {
                    helper.assertTrue(be.getInput().getCount() == 1, "The second item should not be consumed while the output is full, input is " + be.getInput());
                    helper.assertTrue(be.getOutput().getCount() == 1, "The output should stay at one axiom, output is " + be.getOutput());
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A hopper inserts a drying input into the empty input of the drying slab, and only extracts the dried output. The input
     * cannot be extracted from outside, and a second input of the same item stacks onto the input while the first one dries.
     */
    public static void dryingSlabHopperInsertsInputAndExtractsOutput(GameTestHelper helper) {
        int time = dryingTime(helper);
        BlockPos slab = new BlockPos(3, 2, 3);
        helper.setBlock(slab, BlockRegistry.DRYING_SLAB.get().defaultBlockState());
        helper.setBlock(slab.above(), Blocks.GLOWSTONE);
        DryingSlabBlockEntity be = (DryingSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(slab));
        ResourceHandler<ItemResource> handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(slab), Direction.UP);
        helper.assertTrue(handler != null, "The drying slab should expose an item capability");
        ItemStack steeped = new ItemStack(ItemRegistry.WET_AXIOM_OF_HARVEST.get());

        LightSettle.then(helper, slab.above(), LibationFlow.FULL_LIGHT, () -> {
            int refused;
            int accepted;
            int extractedInput;
            try (Transaction transaction = Transaction.open(null)) {
                refused = handler.insert(ItemResource.of(new ItemStack(Items.DIRT)), 1, transaction);
                accepted = handler.insert(ItemResource.of(steeped), 1, transaction);
                transaction.commit();
            }
            try (Transaction transaction = Transaction.open(null)) {
                extractedInput = handler.extract(ItemResource.of(steeped), 1, transaction);
                transaction.commit();
            }
            helper.assertTrue(refused == 0, "The slab should refuse items that do not dry, accepted " + refused);
            helper.assertTrue(accepted == 1, "The slab should accept a drying input into its empty input, accepted " + accepted);
            helper.assertTrue(extractedInput == 0, "The input should not be extractable from outside, extracted " + extractedInput);
            helper.assertTrue(be.getInput().is(ItemRegistry.WET_AXIOM_OF_HARVEST.get()), "The input should hold the inserted item, got " + be.getInput());

            int topUp;
            try (Transaction transaction = Transaction.open(null)) {
                topUp = handler.insert(ItemResource.of(steeped), 1, transaction);
                transaction.commit();
            }
            helper.assertTrue(topUp == 1 && be.getInput().getCount() == 2,
                    "The slab should stack the same input on the one that dries, accepted " + topUp + ", input is " + be.getInput());

            helper.runAfterDelay(time + 10, () -> {
                helper.assertTrue(be.getOutput().is(ItemRegistry.AXIOM_OF_HARVEST.get()), "The input should dry into the output, got " + be.getOutput());
                int extractedOutput;
                try (Transaction transaction = Transaction.open(null)) {
                    extractedOutput = handler.extract(ItemResource.of(new ItemStack(ItemRegistry.AXIOM_OF_HARVEST.get())), 1, transaction);
                    transaction.commit();
                }
                helper.assertTrue(extractedOutput == 1, "A hopper should extract the finished axiom, extracted " + extractedOutput);
                helper.assertTrue(be.getOutput().isEmpty(), "The output should be empty after the extraction, got " + be.getOutput());
                helper.succeed();
            });
        });
    }

    /**
     * Topping up a drying input with the same item, by a player and by a hopper, keeps the progress of the item that dries:
     * the first item still finishes at the drying time, and the stacked items wait behind it.
     */
    public static void dryingSlabTopUpKeepsProgress(GameTestHelper helper) {
        int time = dryingTime(helper);
        BlockPos slab = new BlockPos(3, 2, 3);
        helper.setBlock(slab, BlockRegistry.DRYING_SLAB.get().defaultBlockState());
        helper.setBlock(slab.above(), Blocks.GLOWSTONE);
        DryingSlabBlockEntity be = (DryingSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(slab));
        Player player = MockPlayers.serverPlayer(helper);
        ItemResource steeped = ItemResource.of(new ItemStack(ItemRegistry.WET_AXIOM_OF_HARVEST.get()));
        ResourceHandler<ItemResource> handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(slab), Direction.UP);
        helper.assertTrue(handler != null, "The drying slab should expose an item capability");

        LightSettle.then(helper, slab.above(), LibationFlow.FULL_LIGHT, () -> {
            holdAndUse(player, new ItemStack(ItemRegistry.WET_AXIOM_OF_HARVEST.get()), be);

            helper.runAfterDelay(time / 2, () -> {
                float before = be.getProgress();
                helper.assertTrue(before > 0, "The first item should be drying, progress is " + before);

                holdAndUse(player, new ItemStack(ItemRegistry.WET_AXIOM_OF_HARVEST.get(), 2), be);
                helper.assertTrue(be.getInput().getCount() == 3, "A player should top up the input, input is " + be.getInput());
                helper.assertTrue(be.getProgress() >= before, "Topping up should not reset the progress, was " + before + " is " + be.getProgress());

                int hopperTopUp;
                try (Transaction transaction = Transaction.open(null)) {
                    hopperTopUp = handler.insert(steeped, 1, transaction);
                    transaction.commit();
                }
                helper.assertTrue(hopperTopUp == 1 && be.getInput().getCount() == 4,
                        "A hopper should top up the input, accepted " + hopperTopUp + ", input is " + be.getInput());
                helper.assertTrue(be.getProgress() >= before, "A hopper top-up should not reset the progress, is " + be.getProgress());

                helper.runAfterDelay(time / 2 + 10, () -> {
                    // The first item finishes at the drying time as if nothing was stacked, the others wait behind it.
                    helper.assertTrue(be.getOutput().is(ItemRegistry.AXIOM_OF_HARVEST.get()) && be.getOutput().getCount() == 1,
                            "The first item should dry at its own time, output is " + be.getOutput());
                    helper.assertTrue(be.getInput().getCount() == 3, "Three items should wait in the input, input is " + be.getInput());
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Once the storage of a slab is drained through an open spout, the drain stops: the trough receives all 50 mB and nothing
     * moves on afterwards.
     */
    public static void drainStopsWhenStorageIsEmpty(GameTestHelper helper) {
        BlockPos slab = new BlockPos(3, 3, 3);
        BlockPos spout = new BlockPos(3, 3, 2);
        BlockPos trough = new BlockPos(3, 1, 2);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        helper.setBlock(spout, BlockRegistry.LIBATION_SPOUT.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(trough), Direction.SOUTH);
        LibationSlabBlockEntity be = stockSlab(helper, slab);
        ImbuingTroughBlockEntity troughBe = (ImbuingTroughBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(trough));

        // The spout is opened by hand once the storage is full, as in slabDrainsOnlyThroughOpenSpout.
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(be.getStored().volume() == 125, "The slab should store the 125 mB of coal while the spout is closed, stored " + be.getStored().volume());
            helper.setBlock(spout, BlockRegistry.LIBATION_SPOUT.get().defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                    .setValue(BlockStateProperties.OPEN, true));
            helper.runAfterDelay(120, () -> {
                helper.assertBlockProperty(spout, BlockStateProperties.OPEN, true);
                helper.assertTrue(be.getStored().isEmpty(), "The drain should empty the storage, stored " + be.getStored().volume());
                helper.assertTrue(troughBe.getLibation().volume() == 125, "The trough should receive all 125 mB, holds " + troughBe.getLibation().volume());
                helper.runAfterDelay(60, () -> {
                    helper.assertTrue(be.getStored().isEmpty(), "A stopped drain should not refill the storage, stored " + be.getStored().volume());
                    helper.assertTrue(troughBe.getLibation().volume() == 125, "A stopped drain should not move principles, trough holds " + troughBe.getLibation().volume());
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A requested sync waits until the sync interval has passed since the last sync, and is flushed on the tick that ends it.
     */
    public static void syncThrottleFlushesRequestsAtTheInterval(GameTestHelper helper) {
        BlockPos trough = new BlockPos(3, 1, 3);
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(trough), Direction.NORTH);
        ImbuingTroughBlockEntity be = (ImbuingTroughBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(trough));
        SyncThrottle throttle = new SyncThrottle(be);

        throttle.syncNow();
        throttle.requestSync();
        helper.assertTrue(throttle.pending(), "A requested sync should be pending");
        for (int tick = 1; tick < SyncThrottle.SYNC_INTERVAL; tick++) {
            throttle.tick();
        }
        helper.assertTrue(throttle.pending(), "A requested sync should wait for the sync interval");
        throttle.tick();
        helper.assertTrue(!throttle.pending(), "A requested sync should be flushed once the sync interval passed");
        helper.succeed();
    }

    /**
     * The displayed amount of a liquid snaps when it first shows and when it empties or refills, and otherwise eases towards the
     * synced amount.
     */
    public static void displayedAmountEasesTowardsSyncedAmount(GameTestHelper helper) {
        AmountSmoother smoother = new AmountSmoother();
        helper.assertTrue(smoother.update(100, 0, 0.0F) == 100.0F, "The first amount should snap to the synced amount");
        float eased = smoother.update(200, 10, 0.0F);
        helper.assertTrue(eased > 100.0F && eased < 200.0F, "The amount should ease towards the synced amount, got " + eased);
        helper.assertTrue(smoother.update(0, 11, 0.0F) == 0.0F, "An amount that empties should snap to zero");
        helper.assertTrue(smoother.update(50, 12, 0.0F) == 50.0F, "An amount that refills should snap, got " + smoother.update(50, 12, 0.0F));
        helper.succeed();
    }

    /**
     * The libation slab takes washable items from pipes but never gives them back to them. Players take the stack back, and
     * the slab refuses items that are not washable.
     */
    public static void libationSlabHopperInsertsWashableItemOnly(GameTestHelper helper) {
        BlockPos slab = new BlockPos(3, 2, 3);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        LibationSlabBlockEntity be = (LibationSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(slab));
        ResourceHandler<ItemResource> items = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(slab), Direction.UP);
        helper.assertTrue(items != null, "The slab should expose an item capability");

        int refused;
        try (Transaction tx = Transaction.open(null)) {
            refused = items.insert(ItemResource.of(new ItemStack(Items.DIAMOND)), 1, tx);
        }
        helper.assertTrue(refused == 0, "The slab should refuse an item that is not washable, accepted " + refused);

        int accepted;
        try (Transaction tx = Transaction.open(null)) {
            accepted = items.insert(ItemResource.of(new ItemStack(Items.BONE)), 1, tx);
            tx.commit();
        }
        helper.assertTrue(accepted == 1, "A hopper should insert a washable item into the slab, accepted " + accepted);

        int extracted;
        try (Transaction tx = Transaction.open(null)) {
            extracted = items.extract(ItemResource.of(new ItemStack(Items.BONE)), 1, tx);
        }
        helper.assertTrue(extracted == 0, "A hopper should not take the washable item back out, extracted " + extracted);

        Player player = MockPlayers.serverPlayer(helper);
        InteractionResult taken = be.useWithoutItem(player);
        helper.assertTrue(taken.consumesAction() && be.getQueue().isEmpty(), "A player should take the stack back out of the slab");
        helper.assertTrue(player.getInventory().countItem(Items.BONE) == 1, "The taken stack should land in the player's inventory");
        helper.succeed();
    }

    /**
     * A water bucket tops off a partly filled slab. The slab fills to its capacity, the rest of the water is voided and the bucket empties
     * into an empty bucket in survival. A full slab takes no more water.
     */
    public static void waterBucketTopsOffPartlyFilledSlab(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        LibationSlabBlockEntity slab = slabAt(helper, pos);
        insertWater(helper, pos, 68);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(!player.hasInfiniteMaterials(), "The test player should play in survival");
        useHeldOnSlab(player, new ItemStack(Items.WATER_BUCKET), slab);
        helper.assertTrue(slab.getWater() == LibationSlabBlockEntity.WATER_CAPACITY,
                "The water bucket should top the slab off to its capacity, holds " + slab.getWater());
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET) && player.getMainHandItem().getCount() == 1,
                "The bucket should empty into an empty bucket, holds " + player.getMainHandItem());
        helper.assertTrue(player.getInventory().countItem(Items.WATER_BUCKET) == 0,
                "The excess water should be voided, not kept in a bucket");

        useHeldOnSlab(player, new ItemStack(Items.WATER_BUCKET), slab);
        helper.assertTrue(slab.getWater() == LibationSlabBlockEntity.WATER_CAPACITY && player.getMainHandItem().is(Items.WATER_BUCKET),
                "A full slab should refuse another water bucket, holds " + slab.getWater() + " and " + player.getMainHandItem());
        helper.succeed();
    }

    /**
     * A pipe inserts water exactly through the fluid capability: it gets only what fits, and the slab never voids water for automation.
     */
    public static void pipeWaterInsertIsExact(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        LibationSlabBlockEntity slab = slabAt(helper, pos);
        insertWater(helper, pos, 68);

        ResourceHandler<FluidResource> handler = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(handler != null, "The slab should expose a fluid capability");
        int accepted;
        try (Transaction tx = Transaction.open(null)) {
            accepted = handler.insert(FluidResource.of(Fluids.WATER), 1000, tx);
            tx.commit();
        }
        helper.assertTrue(accepted == LibationSlabBlockEntity.WATER_CAPACITY - 68, "A pipe should insert only the water that fits, inserted " + accepted);
        helper.assertTrue(slab.getWater() == LibationSlabBlockEntity.WATER_CAPACITY, "The slab should be full, holds " + slab.getWater());
        helper.succeed();
    }

    /**
     * An empty bucket takes the 1000 mB of a full slab as a water bucket, and the empty bucket is used up in survival.
     */
    public static void emptyBucketTakesWaterFromFullSlab(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        LibationSlabBlockEntity slab = slabAt(helper, pos);
        insertWater(helper, pos, LibationSlabBlockEntity.WATER_CAPACITY);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        useHeldOnSlab(player, new ItemStack(Items.BUCKET), slab);
        helper.assertTrue(slab.getWater() == 0, "A full slab should give up its 1000 mB, holds " + slab.getWater());
        helper.assertTrue(player.getInventory().countItem(Items.WATER_BUCKET) == 1,
                "The player should get one water bucket, holds " + player.getInventory().countItem(Items.WATER_BUCKET));
        helper.assertTrue(player.getInventory().countItem(Items.BUCKET) == 0, "The empty bucket should be used up in survival");
        helper.succeed();
    }

    /**
     * An empty bucket on a partly filled slab pours the water out. The bucket stays empty, so no water bucket is made from the partial amount.
     */
    public static void emptyBucketPoursOutPartialWater(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        LibationSlabBlockEntity slab = slabAt(helper, pos);
        insertWater(helper, pos, 68);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        useHeldOnSlab(player, new ItemStack(Items.BUCKET), slab);
        helper.assertTrue(slab.getWater() == 0, "Pouring out should clear the water, holds " + slab.getWater());
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET) && player.getMainHandItem().getCount() == 1,
                "The bucket should stay empty, holds " + player.getMainHandItem());
        helper.assertTrue(player.getInventory().countItem(Items.WATER_BUCKET) == 0,
                "No water bucket should be made from the partial amount");
        helper.succeed();
    }

    /**
     * A creative player keeps the container, as with vanilla buckets: a top-off keeps the water bucket in hand, and emptying a full slab
     * gives the water bucket to the inventory and keeps the empty bucket in hand.
     */
    public static void creativeKeepsBucketsOnSlab(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        LibationSlabBlockEntity slab = slabAt(helper, pos);
        insertWater(helper, pos, 68);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getAbilities().instabuild = true;
        helper.assertTrue(player.hasInfiniteMaterials(), "The test player should be in creative");
        useHeldOnSlab(player, new ItemStack(Items.WATER_BUCKET), slab);
        helper.assertTrue(slab.getWater() == LibationSlabBlockEntity.WATER_CAPACITY && player.getMainHandItem().is(Items.WATER_BUCKET),
                "A creative top-off should keep the water bucket in hand, holds " + player.getMainHandItem());

        useHeldOnSlab(player, new ItemStack(Items.BUCKET), slab);
        helper.assertTrue(slab.getWater() == 0, "Emptying a full slab should clear it, holds " + slab.getWater());
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET) && player.getMainHandItem().getCount() == 1,
                "A creative player should keep the empty bucket, holds " + player.getMainHandItem());
        helper.assertTrue(player.getInventory().countItem(Items.WATER_BUCKET) == 1,
                "A creative player should get the water bucket in the inventory, holds " + player.getInventory().countItem(Items.WATER_BUCKET));
        helper.succeed();
    }

    /**
     * Emptying the water leaves the libation and the queue as they are. The queued item waits for water and neither dissolves nor disappears.
     */
    public static void emptyingKeepsLibationAndQueue(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        LibationSlabBlockEntity slab = slabAt(helper, pos);
        insertWater(helper, pos, LibationSlabBlockEntity.WATER_CAPACITY);
        Libation stored = Libation.ofVolume(Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1)), 500);
        ContainerGameTests.insertLibation(helper, pos, stored);
        ContainerGameTests.insertItem(helper, pos, new ItemStack(Items.GRAVEL));
        List<ItemStack> queue = slab.getQueue();

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        useHeldOnSlab(player, new ItemStack(Items.BUCKET), slab);
        helper.assertTrue(slab.getWater() == 0, "The full slab should be emptied, holds " + slab.getWater());
        helper.assertTrue(slab.getStored().equals(stored), "Emptying a full slab should keep the libation, is " + slab.getStored());
        helper.assertTrue(sameStacks(slab.getQueue(), queue), "Emptying a full slab should keep the queue, is " + describeStacks(slab.getQueue()));

        insertWater(helper, pos, 68);
        useHeldOnSlab(player, new ItemStack(Items.BUCKET), slab);
        helper.assertTrue(slab.getWater() == 0, "Pouring out should clear the water, holds " + slab.getWater());
        helper.assertTrue(slab.getStored().equals(stored), "Pouring out should keep the libation, is " + slab.getStored());
        helper.assertTrue(sameStacks(slab.getQueue(), queue), "Pouring out should keep the queue, is " + describeStacks(slab.getQueue()));

        helper.runAfterDelay(60, () -> {
            helper.assertTrue(slab.getStored().equals(stored), "The libation should stay in the slab, is " + slab.getStored());
            helper.assertTrue(sameStacks(slab.getQueue(), queue), "The queue should wait unchanged, is " + describeStacks(slab.getQueue()));
            helper.assertTrue(slab.blockedReason() == Outcome.Reason.NOT_ENOUGH_WATER,
                    "The queue should wait for water, reason is " + slab.blockedReason());
            helper.succeed();
        });
    }

    /**
     * Emptying the slab while an item dissolves stalls the dissolution, and loses neither the item nor the water it would take. The item
     * stays at the front of the queue and dissolves once water is back, into exactly the water it costs.
     */
    public static void emptyingDuringDissolutionKeepsItemUntilWaterIsBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        LibationSlabBlockEntity slab = slabAt(helper, pos);
        insertWater(helper, pos, LibationSlabBlockEntity.WATER_CAPACITY);
        ContainerGameTests.insertItem(helper, pos, new ItemStack(Items.GRAVEL));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        int cost = LibationSlabBlockEntity.waterCost(Offerings.get(Items.GRAVEL).map(Offering::dissolve).orElseThrow());

        helper.runAfterDelay(2, () -> {
            helper.assertTrue(slab.isDissolving(), "The gravel should be dissolving, queue is " + slab.getQueue());
            useHeldOnSlab(player, new ItemStack(Items.BUCKET), slab);
            helper.assertTrue(slab.getWater() == 0, "The water should be taken during the dissolution, holds " + slab.getWater());

            helper.runAfterDelay(LibationSlabBlockEntity.DISSOLVE_TIME + 10, () -> {
                helper.assertTrue(slab.getQueuedItems() == 1, "The gravel should stay in the queue without water, queue is " + slab.getQueue());
                helper.assertTrue(slab.getStored().isEmpty(), "The stalled dissolution should make no libation, holds " + slab.getStored());
                helper.assertTrue(slab.blockedReason() == Outcome.Reason.NOT_ENOUGH_WATER,
                        "The slab should wait for water, reason is " + slab.blockedReason());

                insertWater(helper, pos, LibationSlabBlockEntity.WATER_CAPACITY);
                helper.runAfterDelay(LibationSlabBlockEntity.DISSOLVE_TIME * 2 + 10, () -> {
                    helper.assertTrue(slab.getQueuedItems() == 0, "The gravel should dissolve once water is back, queue is " + slab.getQueue());
                    helper.assertTrue(slab.getStored().volume() > 0, "The gravel should leave libation in the tank");
                    helper.assertTrue(slab.getWater() == LibationSlabBlockEntity.WATER_CAPACITY - cost,
                            "The gravel should cost exactly " + cost + " mB of water, water is " + slab.getWater());
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The tank of a vessel takes one libation: an empty tank or the identical chain. Another chain is refused, a chain beyond the
     * vessel limits is refused, and the volume is capped at the capacity of the tank.
     */
    public static void libationTankOnlyAcceptsIdenticalChainsWithinLimits(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(pos), Direction.NORTH);
        ImbuingTroughBlockEntity trough = (ImbuingTroughBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        LibationTank tank = trough.libationTank();
        Chain siltAsh = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1));

        helper.assertTrue(tank.fill(Libation.ofVolume(siltAsh, 100), false).volume() == 100, "An empty tank should take the libation");
        helper.assertTrue(tank.fill(Libation.ofVolume(Chain.of(new Link(PrincipleRegistry.ASH, 1)), 50), false).volume() == 0,
                "A different chain should be refused by a tank that holds a libation");
        helper.assertTrue(tank.fill(Libation.ofVolume(siltAsh, 50), false).volume() == 50, "The identical chain should merge");
        helper.assertTrue(tank.libation().volume() == 150, "The tank should hold 150 mB, holds " + tank.libation().volume());

        Chain fiveLinks = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1), new Link(PrincipleRegistry.SILT, 1),
                new Link(PrincipleRegistry.ASH, 1), new Link(PrincipleRegistry.SILT, 1));
        helper.assertTrue(!tank.limits().fits(Libation.ofVolume(fiveLinks, 1)), "A chain of five links should not fit the T1 limits");
        helper.assertTrue(tank.fill(Libation.ofVolume(fiveLinks, 100), false).volume() == 0, "A chain beyond the limits should be refused");

        helper.assertTrue(tank.fill(Libation.ofVolume(siltAsh, 3000), false).volume() == 1850, "The tank should cap the volume at its capacity");
        helper.assertTrue(tank.libation().volume() == 2000, "The tank should be full at 2000 mB, holds " + tank.libation().volume());
        helper.succeed();
    }

    /**
     * Our own transfers move Ka. Silt · Ash at Ka 501 (250 mB, one Ka left over) is a partial move of 100 mB first: 200 Ka move and the
     * remaining 301 Ka keep their remainder. Then the whole volume moves, and all the Ka arrives, the sub-mB remainder included.
     */
    public static void fullTransferKeepsRemainder(GameTestHelper helper) {
        BlockPos from = new BlockPos(3, 2, 3);
        BlockPos to = new BlockPos(6, 2, 3);
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(from), Direction.NORTH);
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(to), Direction.NORTH);
        LibationTank source = ((ImbuingTroughBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(from))).libationTank();
        LibationTank target = ((ImbuingTroughBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(to))).libationTank();
        Chain siltAsh = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1));
        source.set(Libation.fromKa(siltAsh, 501));

        Libation partial = LibationTank.move(source, target, 100);
        helper.assertTrue(partial.ka() == 200 && partial.volume() == 100, "A partial move of 100 mB should move 200 Ka, moved " + partial.ka());
        helper.assertTrue(source.libation().ka() == 301 && source.volume() == 150, "The source should keep 301 Ka, holds " + source.libation().ka());
        helper.assertTrue(target.libation().ka() == 200, "The target should hold 200 Ka, holds " + target.libation().ka());

        Libation whole = LibationTank.move(source, target, 1000);
        helper.assertTrue(whole.ka() == 301, "A whole move should take all 301 Ka including the remainder, took " + whole.ka());
        helper.assertTrue(source.isEmpty(), "The source should be empty after the whole move, holds " + source.libation());
        helper.assertTrue(target.libation().ka() == 501 && target.volume() == 250,
                "The target should hold all 501 Ka, holds " + target.libation().ka());
        helper.succeed();
    }

    /**
     * The fluid capability speaks mB. An extract of n mB removes {@code n × W} Ka, and all the Ka if n is at least the volume. An insert of n mB
     * adds {@code n × W} Ka. Silt · Ash at Ka 501: extracting 100 mB removes 200 Ka, the rest is 301 Ka (150 mB). Extracting more than the
     * volume takes all of it, the remainder included. Inserting 150 mB into an empty trough adds exactly 300 Ka: the sub-mB remainder that
     * left through the capability is not restored, the documented rule of foreign transfers.
     */
    public static void externalCapabilityWorksInMb(GameTestHelper helper) {
        BlockPos from = new BlockPos(3, 2, 3);
        BlockPos to = new BlockPos(6, 2, 3);
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(from), Direction.NORTH);
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(to), Direction.NORTH);
        LibationTank source = ((ImbuingTroughBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(from))).libationTank();
        LibationTank target = ((ImbuingTroughBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(to))).libationTank();
        ResourceHandler<FluidResource> sourceHandler = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(from), Direction.UP);
        ResourceHandler<FluidResource> targetHandler = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(to), Direction.UP);
        helper.assertTrue(sourceHandler != null && targetHandler != null, "The troughs should expose their libation as fluid");

        Chain siltAsh = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1));
        FluidResource resource = FluidRegistry.resourceFor(siltAsh);
        source.set(Libation.fromKa(siltAsh, 501));
        helper.assertTrue(sourceHandler.getAmountAsInt(0) == 250, "The fluid amount should be the derived volume, 250 mB, was " + sourceHandler.getAmountAsInt(0));

        int extracted;
        try (Transaction transaction = Transaction.open(null)) {
            extracted = sourceHandler.extract(resource, 100, transaction);
            transaction.commit();
        }
        helper.assertTrue(extracted == 100 && source.libation().ka() == 301, "Extracting 100 mB should remove 200 Ka, holds " + source.libation().ka());

        int all;
        try (Transaction transaction = Transaction.open(null)) {
            all = sourceHandler.extract(resource, 1000, transaction);
            transaction.commit();
        }
        helper.assertTrue(all == 150 && source.isEmpty(), "Extracting more than the volume should take all of it, took " + all);

        int inserted;
        try (Transaction transaction = Transaction.open(null)) {
            inserted = targetHandler.insert(resource, 150, transaction);
            transaction.commit();
        }
        helper.assertTrue(inserted == 150 && target.libation().ka() == 300, "Inserting 150 mB should add 300 Ka, holds " + target.libation().ka());
        helper.assertTrue(targetHandler.getAmountAsInt(0) == 150, "The fluid amount should follow the volume, was " + targetHandler.getAmountAsInt(0));
        helper.succeed();
    }

    /**
     * The libation of a vessel survives a save and a load, as it does on a chunk load.
     */
    public static void libationTankSurvivesReload(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(pos), Direction.NORTH);
        ImbuingTroughBlockEntity trough = (ImbuingTroughBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        Libation libation = Libation.ofVolume(Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 2)), 333);
        trough.libationTank().set(libation);

        ServerLevel level = helper.getLevel();
        CompoundTag saved = trough.saveWithFullMetadata(level.registryAccess());
        BlockEntity copy = BlockEntity.loadStatic(trough.getBlockPos(), trough.getBlockState(), saved, level.registryAccess());
        helper.assertTrue(copy instanceof LibationContainer, "The saved trough should load again");
        helper.assertTrue(((LibationContainer) copy).getLibation().equals(libation), "The libation should survive the reload");
        helper.succeed();
    }

    /**
     * Places a drying slab with a glowstone above it for full light. The caller waits for the light to settle, see {@link LightSettle}, and
     * then puts the input into the slab.
     */
    static DryingSlabBlockEntity dryingSlabPlaced(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegistry.DRYING_SLAB.get().defaultBlockState());
        helper.setBlock(pos.above(), Blocks.GLOWSTONE);
        return (DryingSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    /**
     * Puts the stack into the main hand of the player and uses the drying slab with it, the way a click does.
     */
    static void holdAndUse(Player player, ItemStack stack, DryingSlabBlockEntity slab) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
        slab.useItemOn(player.getMainHandItem(), player, InteractionHand.MAIN_HAND);
    }

    static int dryingTime(GameTestHelper helper) {
        DryingRecipe recipe = (DryingRecipe) helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc("drying/axiom_of_harvest"))).orElseThrow().value();
        return recipe.time();
    }

    private static LibationSlabBlockEntity slabAt(GameTestHelper helper, BlockPos pos) {
        return (LibationSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    /**
     * Puts water into the slab through its fluid capability, the way a pipe does, so the amount is exact.
     */
    private static void insertWater(GameTestHelper helper, BlockPos pos, int amount) {
        ResourceHandler<FluidResource> handler = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(handler != null, "The slab should expose a fluid capability");
        try (Transaction tx = Transaction.open(null)) {
            int accepted = handler.insert(FluidResource.of(Fluids.WATER), amount, tx);
            helper.assertTrue(accepted == amount, "The slab should take " + amount + " mB of water, took " + accepted);
            tx.commit();
        }
    }

    /**
     * Holds the stack in the main hand of the player and uses it on the slab, the way a click does.
     */
    private static void useHeldOnSlab(Player player, ItemStack held, LibationSlabBlockEntity slab) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        slab.useItemOn(player.getMainHandItem(), player, InteractionHand.MAIN_HAND);
    }

    /**
     * Fills the slab with water from a bucket and puts a coal in it, which dissolves into 125 mB of Ash Silt (Ka 250, weight 2).
     */
    private static LibationSlabBlockEntity stockSlab(GameTestHelper helper, BlockPos pos) {
        LibationSlabBlockEntity slab = (LibationSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        Player player = MockPlayers.serverPlayer(helper);
        ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        player.setItemInHand(InteractionHand.MAIN_HAND, bucket);
        slab.useItemOn(bucket, player, InteractionHand.MAIN_HAND);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COAL));
        slab.useItemOn(player.getMainHandItem(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(slab.getWater() == LibationSlabBlockEntity.WATER_CAPACITY, "A water bucket should fill the slab, got " + slab.getWater());
        return slab;
    }

    /**
     * Crafting four clay balls in the shape of the phial recipe yields eight unfired clay phials. Quickened clay is not used.
     */
    public static void clayPhialRecipeProducesEight(GameTestHelper helper) {
        CraftingInput input = CraftingInput.of(3, 2, List.of(
                new ItemStack(Items.CLAY_BALL),
                new ItemStack(Items.CLAY_BALL),
                new ItemStack(Items.CLAY_BALL),
                ItemStack.EMPTY,
                new ItemStack(Items.CLAY_BALL),
                ItemStack.EMPTY
        ));
        var recipe = helper.getLevel().getServer().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(recipe.isPresent(), "Clay phial crafting recipe should match 4 clay balls");
        ItemStack output = recipe.get().value().assemble(input);
        helper.assertTrue(output.is(ItemRegistry.UNFIRED_CLAY_PHIAL.get()) && output.getCount() == 8,
                "Expected 8 unfired clay phials, got " + output);
        helper.succeed();
    }

    /**
     * The Alembic recipe takes an empty clay phial. A filled phial does not match, so its principles are not consumed by the crafting.
     */
    public static void alembicRecipeTakesOnlyEmptyPhial(GameTestHelper helper) {
        RecipeManager manager = helper.getLevel().getServer().getRecipeManager();
        helper.assertTrue(alembicCraftsWith(helper, manager, new ItemStack(ItemRegistry.CLAY_PHIAL.get())),
                "The alembic recipe should take an empty clay phial");
        helper.assertTrue(!alembicCraftsWith(helper, manager, ClayPhialItem.createFilled(PrincipleRegistry.SILT)),
                "The alembic recipe should refuse a filled clay phial");
        helper.succeed();
    }

    private static boolean alembicCraftsWith(GameTestHelper helper, RecipeManager manager, ItemStack phial) {
        CraftingInput input = CraftingInput.of(3, 2, List.of(
                new ItemStack(Items.COPPER_INGOT), phial, new ItemStack(Items.COPPER_INGOT),
                new ItemStack(Items.TERRACOTTA), ItemStack.EMPTY, new ItemStack(Items.TERRACOTTA)
        ));
        return manager.getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(recipe -> recipe.value().assemble(input).is(ItemRegistry.ALEMBIC.get()))
                .orElse(false);
    }

    /**
     * Unfired clay phials fire into clay phials, both in a furnace and on a campfire.
     */
    public static void clayPhialFiresIntoPhial(GameTestHelper helper) {
        SingleRecipeInput input = new SingleRecipeInput(new ItemStack(ItemRegistry.UNFIRED_CLAY_PHIAL.get()));

        var smelting = helper.getLevel().getServer().getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, input, helper.getLevel());
        helper.assertTrue(smelting.isPresent(), "Smelting recipe should match an unfired clay phial");
        helper.assertTrue(smelting.get().value().assemble(input).is(ItemRegistry.CLAY_PHIAL.get()),
                "Smelting an unfired clay phial should yield a clay phial");

        var campfire = helper.getLevel().getServer().getRecipeManager()
                .getRecipeFor(RecipeType.CAMPFIRE_COOKING, input, helper.getLevel());
        helper.assertTrue(campfire.isPresent(), "Campfire recipe should match an unfired clay phial");
        helper.assertTrue(campfire.get().value().assemble(input).is(ItemRegistry.CLAY_PHIAL.get()),
                "Cooking an unfired clay phial on a campfire should yield a clay phial");
        helper.succeed();
    }

    /**
     * Crafting one quickened clay with three natron yields one natron sponge.
     */
    public static void natronSpongeRecipeProducesOne(GameTestHelper helper) {
        CraftingInput input = CraftingInput.of(2, 2, List.of(
                new ItemStack(ItemRegistry.QUICKENED_CLAY.get()),
                new ItemStack(ItemRegistry.NATRON.get()),
                new ItemStack(ItemRegistry.NATRON.get()),
                new ItemStack(ItemRegistry.NATRON.get())
        ));
        var recipe = helper.getLevel().getServer().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(recipe.isPresent(), "Natron sponge crafting recipe should match 1 quickened clay + 3 natron");
        ItemStack output = recipe.get().value().assemble(input);
        helper.assertTrue(output.is(ItemRegistry.NATRON_SPONGE.get()) && output.getCount() == 1,
                "Expected 1 natron sponge, got " + output);
        helper.succeed();
    }

}
