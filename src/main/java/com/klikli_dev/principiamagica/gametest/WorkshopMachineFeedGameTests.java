// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPouch;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of feeding a machine with whole crafts: every ingredient entry counts once per craft, the sides that take the input are all tried, and
 * the limit of a batch is the time without new output.
 */
public class WorkshopMachineFeedGameTests {
    private static final BlockPos FURNACE_POS = new BlockPos(6, 2, 0);
    private static final Identifier FURNACE = Identifier.fromNamespaceAndPath("minecraft", "furnace");

    private static MachineRecipe sandToGlass(List<MachineRecipe.Input> inputs, Optional<Integer> timeLimit) {
        return new MachineRecipe(FURNACE, inputs, new ItemStack(Items.GLASS), timeLimit, Optional.empty());
    }

    private static AbstractFurnaceBlockEntity furnace(GameTestHelper helper) {
        return (AbstractFurnaceBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(FURNACE_POS));
    }

    /**
     * Two entries of sand, two each, need four sand for one craft. A pouch with two sand holds only half of them: nothing goes into the furnace, and
     * the pouch keeps its sand.
     */
    public static void feedCountsEveryIngredientEntryOnce(GameTestHelper helper) {
        WorkshopMachineGameTests.placeFurnace(helper, FURNACE_POS);
        ServerLevel level = helper.getLevel();
        MachineRecipe twice = sandToGlass(List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 2),
                new MachineRecipe.Input(new ItemStack(Items.SAND), 2)), Optional.empty());
        CraftPouch pouch = new CraftPouch();
        pouch.insert(new ItemStack(Items.SAND, 2));

        int fed = MachineBatches.feed(level, helper.absolutePos(FURNACE_POS), Machine.of(FURNACE), twice, pouch, 1);

        helper.assertTrue(fed == 0, "One craft needs four sand, the pouch holds two, so nothing is fed, it fed " + fed);
        helper.assertTrue(furnace(helper).getItem(0).isEmpty(), "No sand goes into the furnace, it holds " + furnace(helper).getItem(0));
        helper.assertTrue(pouch.count(stack -> stack.is(Items.SAND)) == 2, "The pouch keeps its two sand");
        helper.succeed();
    }

    /**
     * The machine takes ingredients from its down side and its up side, but the down side refuses sand. The feed tries every side of the input role,
     * so the sand goes in through the up side.
     */
    public static void feedTriesEverySideOfTheInputRole(GameTestHelper helper) {
        WorkshopMachineGameTests.placeFurnace(helper, FURNACE_POS);
        ServerLevel level = helper.getLevel();
        Machine twoInputSides = new Machine(FURNACE, Map.of(Direction.DOWN, MachineSide.INPUT, Direction.UP, MachineSide.INPUT), Optional.empty());
        MachineRecipe smelt = sandToGlass(List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 2)), Optional.empty());
        CraftPouch pouch = new CraftPouch();
        pouch.insert(new ItemStack(Items.SAND, 2));

        int fed = MachineBatches.feed(level, helper.absolutePos(FURNACE_POS), twoInputSides, smelt, pouch, 1);

        helper.assertTrue(fed == 1, "The up side takes the sand, so one craft is fed, it fed " + fed);
        helper.assertTrue(furnace(helper).getItem(0).getCount() == 2, "Two sand are in the furnace's input, it holds " + furnace(helper).getItem(0));
        helper.succeed();
    }

    /**
     * Collecting more than the batch saw is new output: the machine made results since the last look, so the batch makes progress and is running
     * again. Collecting what it saw is not progress, and a stuck batch stays stuck.
     */
    public static void collectingMoreThanSeenIsProgress(GameTestHelper helper) {
        MachineRecipe smelt = sandToGlass(List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 2)), Optional.empty());
        GlobalPos machine = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(FURNACE_POS));
        CraftPurpose purpose = new CraftPurpose.Stock(BlockPos.ZERO);

        MachineBatch unseen = MachineBatch.started(UUID.randomUUID(), machine, purpose, smelt, 1, 0).polled(1300, 0);
        helper.assertTrue(unseen.state() == MachineBatch.State.STUCK, "The batch is stuck, it is " + unseen);
        MachineBatch moreThanSeen = unseen.withCollected(5, 1300);
        helper.assertTrue(moreThanSeen.state() == MachineBatch.State.RUNNING && moreThanSeen.progressAt() == 1300,
                "Five collected past one seen is new output: running, with progress now, it is " + moreThanSeen);

        MachineBatch seen = MachineBatch.started(UUID.randomUUID(), machine, purpose, smelt, 1, 3).polled(1300, 3);
        helper.assertTrue(seen.state() == MachineBatch.State.STUCK, "The batch is stuck, it is " + seen);
        MachineBatch sameAsSeen = seen.withCollected(3, 1300);
        helper.assertTrue(sameAsSeen.state() == MachineBatch.State.STUCK, "Collecting what it saw is not progress, it is " + sameAsSeen);
        helper.succeed();
    }

    /**
     * A furnace's sand-to-glass recipe names no time limit: the batch takes the vanilla cooking time times three, at least 30 seconds, which is 30 for
     * the 200 ticks of the vanilla glass.
     */
    public static void vanillaCookingSetsTheTimeLimit(GameTestHelper helper) {
        MachineRecipe smelt = sandToGlass(List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 2)), Optional.empty());
        MachineRecipe batch = MachineBatches.batchRecipe(helper.getLevel(), smelt);

        helper.assertTrue(batch.timeLimit().equals(Optional.of(30)), "The vanilla glass gives 30 seconds, it gives " + batch.timeLimit());
        helper.succeed();
    }

    /**
     * A batch of 64 crafts without a time limit may go a minute without new output, not 64 minutes: the limit is the time without new output, which
     * is not multiplied by the crafts.
     */
    public static void timeLimitIsNotMultipliedByTheCrafts(GameTestHelper helper) {
        MachineRecipe smelt = sandToGlass(List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 2)), Optional.empty());
        MachineBatch batch = MachineBatch.started(UUID.randomUUID(), GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(FURNACE_POS)),
                new CraftPurpose.Stock(BlockPos.ZERO), smelt, 64);

        helper.assertTrue(batch.limitTicks() == MachineBatch.DEFAULT_LIMIT_TICKS,
                "Without a time limit a batch may go 60 seconds without new output, it may go " + batch.limitTicks() / 20 + " seconds");
        helper.succeed();
    }
}
