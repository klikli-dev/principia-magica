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
        Machine twoInputSides = new Machine(FURNACE, Map.of(Direction.DOWN, MachineSide.INPUT, Direction.UP, MachineSide.INPUT));
        MachineRecipe smelt = sandToGlass(List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 2)), Optional.empty());
        CraftPouch pouch = new CraftPouch();
        pouch.insert(new ItemStack(Items.SAND, 2));

        int fed = MachineBatches.feed(level, helper.absolutePos(FURNACE_POS), twoInputSides, smelt, pouch, 1);

        helper.assertTrue(fed == 1, "The up side takes the sand, so one craft is fed, it fed " + fed);
        helper.assertTrue(furnace(helper).getItem(0).getCount() == 2, "Two sand are in the furnace's input, it holds " + furnace(helper).getItem(0));
        helper.succeed();
    }

    /**
     * Collecting more than the batch saw is new output: the machine made results since the last look, so the batch makes progress now. Collecting
     * what it saw is not progress, and the progress stays at the last new output.
     */
    public static void collectingMoreThanSeenIsProgress(GameTestHelper helper) {
        MachineRecipe smelt = sandToGlass(List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 2)), Optional.empty());
        GlobalPos machine = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(FURNACE_POS));
        CraftPurpose purpose = new CraftPurpose.Stock(BlockPos.ZERO);

        // A poll after the player took the output away keeps what the batch saw: the loss stays observable and the output does not count as new later
        MachineBatch disappeared = MachineBatch.started(UUID.randomUUID(), machine, purpose, smelt, 2, 0).polled(20, 2).polled(40, 0);
        helper.assertTrue(disappeared.seen() == 2, "A poll after the output was taken keeps what the batch saw, it is " + disappeared);
        helper.assertTrue(disappeared.progressAt() == 20, "The progress stays at the last new output, it is " + disappeared);
        helper.assertTrue(disappeared.polled(60, 1).progressAt() == 20 && disappeared.polled(60, 1).seen() == 2,
                "Output that came back below what was seen is no new progress, it is " + disappeared.polled(60, 1));

        MachineBatch unseen = MachineBatch.started(UUID.randomUUID(), machine, purpose, smelt, 1, 0).polled(1300, 0);
        MachineBatch moreThanSeen = unseen.withCollected(5, 1300);
        helper.assertTrue(moreThanSeen.progressAt() == 1300,
                "Five collected past one seen is new output: progress now, it is " + moreThanSeen);

        MachineBatch seen = MachineBatch.started(UUID.randomUUID(), machine, purpose, smelt, 1, 3).polled(1300, 3);
        MachineBatch sameAsSeen = seen.withCollected(3, 1300);
        helper.assertTrue(sameAsSeen.progressAt() == 0, "Collecting what it saw is not progress, it is " + sameAsSeen);
        helper.assertTrue(sameAsSeen.seen() == 0 && sameAsSeen.collected() == 3,
                "Collecting what it saw lowers what is seen, it is " + sameAsSeen);
        helper.succeed();
    }

    /**
     * Partial output waits for the same fixed loaded time on every machine and recipe: one tick less than the wait is not due, the wait is due,
     * and new output moves the progress so the wait starts again.
     */
    public static void partialWaitIsFixedAndRestartsOnNewOutput(GameTestHelper helper) {
        GlobalPos machine = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(FURNACE_POS));
        MachineRecipe smelt = sandToGlass(List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 2)), Optional.empty());
        MachineBatch started = MachineBatch.started(UUID.randomUUID(), machine, new CraftPurpose.Stock(BlockPos.ZERO), smelt, 2, 1);
        MachineBatch half = started.polled(MachineBatches.PARTIAL_WAIT_TICKS - 1, 1);
        helper.assertTrue(!MachineBatches.partialWaitOver(half), "One tick before the wait the partial output is not due");
        MachineBatch waited = started.polled(MachineBatches.PARTIAL_WAIT_TICKS, 1);
        helper.assertTrue(MachineBatches.partialWaitOver(waited), "At the wait the partial output is due");
        MachineBatch restarted = waited.polled(MachineBatches.PARTIAL_WAIT_TICKS * 2, 2);
        helper.assertTrue(!MachineBatches.partialWaitOver(restarted), "New output restarts the wait for the rest");
        helper.succeed();
    }
}
