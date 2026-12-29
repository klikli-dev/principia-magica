// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;

/**
 * Gametests of a machine that goes away in the middle of a workshop's work: it is unmarked, broken, replaced by another block, or the workshop ends
 * because its board is broken. Each happens while the machine's batch runs, while a golem walks to the machine with its ingredients, and while a golem
 * carries the batch's collected results. The claim is freed at once, nothing is lost or duplicated at any tick, and a machine that only changes its
 * block state is not replaced.
 */
public class WorkshopMachineGoneGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);

    /**
     * How the machine goes away.
     */
    public enum Gone {
        /** The player unmarks the machine: its contents stay in it, and it is an ordinary block again. */
        UNMARK,
        /** The machine is broken, its contents drop. */
        BREAK,
        /** Another block takes the machine's place. */
        REPLACE,
        /** The board is broken, so the workshop ends. */
        BOARD_BREAK,
        /** The machine changes only its block state (lit): it is not replaced. */
        LIT
    }

    /**
     * When the machine goes away: a batch runs, a golem has ingredients for the machine and no batch yet, or a golem carries collected results.
     */
    public enum Moment {
        RUNNING,
        WITH_INGREDIENTS,
        CARRYING_RESULTS
    }

    /**
     * One furnace with a stock target of glass fed with four sand, the machine going away in the given way and at the given moment. The checks run on
     * every tick: sand plus glass equals the four sand, and once the machine is gone its batch is gone at the next tick, and the workshop waits no longer
     * for its claim.
     */
    static void machineGoes(GameTestHelper helper, Gone gone, Moment moment) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        wideFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 4),
                new ItemStack(Items.SAND, 4));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links,
                WorkshopMachineFlowGameTests.tablet(helper, WorkshopMachineFlowGameTests.vanillaGlass()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopMachineRunGameTests.workshopWithFurnace(helper, golem, player);
        Workshops.of(level).update(workshop.id(), w -> w.withStockTarget(new ItemStack(Items.GLASS), 4));
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        BlockPos board = helper.absolutePos(WorkshopMachineRunGameTests.BOARD_POS);
        BlockPos furnace = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        GlobalPos key = GlobalPos.of(level.dimension(), furnace);

        boolean[] acted = {false};
        String[] before = {""};
        String[] after = {""};
        int[] testTick = {0};
        boolean[] ended = {false};
        StringBuilder trail = new StringBuilder();
        String[] lastNearby = {""};
        helper.onEachTick(() -> {
            testTick[0]++;
            if (ended[0]) {
                return;
            }
            if (acted[0]) {
                String now = nearby(level, furnace);
                if (!now.equals(lastNearby[0]) && trail.length() < 3000) {
                    trail.append(" [tick ").append(testTick[0]).append(": ").append(now).append(" golem at ")
                            .append(golem.blockPosition()).append(" task ").append(golem.getTask().type()).append("]");
                    lastNearby[0] = now;
                }
            }
            helper.assertTrue(countSand(helper, player) + countGlass(helper, player) == 4, "Sand and glass are conserved at every tick, test tick " + testTick[0] + ": " + countSand(helper, player)
                    + " sand and " + countGlass(helper, player) + " glass, of 4; batch " + Workshops.of(level).batchAt(key) + "; ground " + onGround(helper) + "; golem pouch sand " + CraftingGameTests.countPouch(golem, Items.SAND) + " glass "
                    + CraftingGameTests.countPouch(golem, Items.GLASS) + "; hand " + golem.getHandItem() + "; back " + golem.getBackItem()
                    + "; furnace " + WorkshopMachineRunGameTests.furnaceOrNull(helper) + "; before the change: " + before[0] + "; " + after[0]
                    + "; trail" + trail);
            if (acted[0] || !triggers(level, golem, key, moment)) {
                return;
            }

            acted[0] = true;
            before[0] = "test tick " + testTick[0] + " furnace " + WorkshopMachineRunGameTests.furnaceOrNull(helper) + ", chest sand "
                    + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.SAND) + " glass "
                    + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) + ", golem task " + golem.getTask() + ", run " + golem.getCraftRun()
                    + ", hand " + golem.getHandItem() + ", ground " + onGround(helper);
            switch (gone) {
                case UNMARK -> WorkshopBoards.togglePart(player, level, board, furnace, golem);
                case BREAK -> helper.destroyBlock(WorkshopMachineRunGameTests.FURNACE_POS);
                // A player cannot place stone over a furnace: the furnace breaks first, and its contents drop, then the stone is placed.
                // A bare setBlock removes the furnace with its contents and no drop, in vanilla too, see the report.
                case REPLACE -> {
                    helper.destroyBlock(WorkshopMachineRunGameTests.FURNACE_POS);
                    helper.setBlock(WorkshopMachineRunGameTests.FURNACE_POS, Blocks.STONE);
                }
                case BOARD_BREAK -> WorkshopBoards.dissolve(level, workshop.id());
                case LIT -> level.setBlock(furnace, level.getBlockState(furnace).setValue(BlockStateProperties.LIT, true), 3);
            }

            helper.runAfterDelay(1, () -> {
                after[0] = "one tick after the change, items within ten blocks of the furnace: " + nearby(level, furnace)
                        + ", golems: " + level.getEntitiesOfClass(GolemEntity.class, WorkshopMachineFlowGameTests.area(helper)).stream()
                        .map(found -> "hand " + found.getHandItem() + " pouch " + found.getPouch().stacks()).toList();
                if (gone == Gone.LIT) {
                    helper.assertTrue(Workshops.of(level).batchAt(key).isPresent(), "A furnace that only lights keeps its batch");
                    return;
                }
                helper.assertTrue(Workshops.of(level).batchAt(key).isEmpty(), "The claim of a machine that went away is freed at once, batch "
                        + Workshops.of(level).batchAt(key));
                if (gone == Gone.UNMARK) {
                    helper.assertTrue(Workshops.of(level).get(workshop.id()).flatMap(found -> found.partAt(furnace)).flatMap(part -> part.machine()).isEmpty(),
                            "An unmarked machine is no machine of the workshop");
                    helper.assertTrue(level.getBlockState(furnace).is(Blocks.FURNACE), "An unmarked machine stays a furnace");
                }
            });
        });

        helper.runAfterDelay(400, () -> {
            helper.assertTrue(acted[0], "The machine should go away: the moment " + moment + " should come");
            if (gone != Gone.LIT) {
                helper.assertTrue(Workshops.of(level).batchAt(key).isEmpty(), "No batch is left at the machine that went away");
            }
            // Once the scene succeeds, the framework clears its area, so the per-tick checks stop with the scene
            ended[0] = true;
            helper.succeed();
        });
    }

    /**
     * The moment the machine goes away in: a batch runs, the golem holds sand and no batch exists yet, or the golem holds glass while a batch runs.
     */
    private static boolean triggers(ServerLevel level, GolemEntity golem, GlobalPos key, Moment moment) {
        boolean batch = Workshops.of(level).batchAt(key).isPresent();
        return switch (moment) {
            case RUNNING -> batch;
            case WITH_INGREDIENTS -> !batch && golem.getPouch().count(stack -> stack.is(Items.SAND)) > 0;
            case CARRYING_RESULTS -> batch && golem.getPouch().count(stack -> stack.is(Items.GLASS)) > 0;
        };
    }

    /**
     * A marked furnace is replaced by a chest, the mark stays, and it happens once the golem holds its glass run: the golem chose the run while the
     * furnace stood. The golem gathers the sand while the furnace is gone, and the chest takes no feed. The chest has the item handlers a machine has,
     * but it is not the machine's block, so it is no free machine.
     */
    public static void goneMachineIsNotFedWhileTheIngredientsAreGathered(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 4),
                new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = WorkshopNoFuelGameTests.golemWith(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshopGone = WorkshopNoFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        Workshops.of(level).update(workshopGone.id(), w -> w.withStockTarget(new ItemStack(Items.GLASS), 4));
        BlockPos machine = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        GlobalPos key = GlobalPos.of(level.dimension(), machine);

        boolean[] gathered = {false};
        boolean[] replaced = {false};
        helper.onEachTick(() -> {
            if (!replaced[0] && golem.getCraftRun() != null) {
                replaced[0] = true;
                helper.setBlock(WorkshopMachineRunGameTests.FURNACE_POS, Blocks.CHEST);
            }
            if (golem.getPouch().count(stack -> stack.is(Items.SAND)) > 0) {
                gathered[0] = true;
            }
            helper.assertTrue(Workshops.of(level).batchAt(key).isEmpty(), "No batch runs at the gone machine");
            int fed = 0;
            if (level.getBlockEntity(machine) instanceof Container container) {
                for (int slot = 0; slot < container.getContainerSize(); slot++) {
                    if (container.getItem(slot).is(Items.SAND) || container.getItem(slot).is(Items.GLASS)) {
                        fed += container.getItem(slot).getCount();
                    }
                }
            }
            helper.assertTrue(fed == 0, "The chest where the machine was takes no feed, it holds " + fed);
        });
        helper.runAfterDelay(400, () -> {
            helper.assertTrue(replaced[0], "The golem chose its run while the furnace stood, so the furnace is replaced once the run is open");
            helper.assertTrue(gathered[0], "The golem gathers the sand while the machine is gone");
            helper.succeed();
        });
    }

    /** A waiting, unfuelled batch's machine is freed by unmarking it, with the ingredients left in the machine for the player. */
    public static void waitingUnfuelledMachineUnmarked(GameTestHelper helper) {
        waitingMachineGoes(helper, Gone.UNMARK);
    }

    /** A waiting, unfuelled batch's machine is freed by breaking it; the ingredients drop and nothing is lost. */
    public static void waitingUnfuelledMachineBroken(GameTestHelper helper) {
        waitingMachineGoes(helper, Gone.BREAK);
    }

    /** A waiting, unfuelled batch's machine is freed by replacing the block; nothing is lost. */
    public static void waitingUnfuelledMachineReplaced(GameTestHelper helper) {
        waitingMachineGoes(helper, Gone.REPLACE);
    }

    /**
     * One furnace with a stock target of two glass and two sand, unfuelled so its batch waits. The machine goes away by unmarking, breaking or
     * replacing its block: the claim is freed at the next tick, the ingredients stay or drop, and sand plus glass equals two at every tick.
     */
    private static void waitingMachineGoes(GameTestHelper helper, Gone gone) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        wideFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 2),
                new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links,
                WorkshopMachineFlowGameTests.tablet(helper, WorkshopMachineFlowGameTests.vanillaGlass()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopMachineRunGameTests.workshopWithFurnace(helper, golem, player);
        Workshops.of(level).update(workshop.id(), w -> w.withStockTarget(new ItemStack(Items.GLASS), 2));
        BlockPos board = helper.absolutePos(WorkshopMachineRunGameTests.BOARD_POS);
        BlockPos furnace = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        GlobalPos key = GlobalPos.of(level.dimension(), furnace);

        boolean[] acted = {false};
        boolean[] finished = {false};
        helper.onEachTick(() -> {
            if (finished[0]) {
                return;
            }
            helper.assertTrue(countSand(helper, player) + countGlass(helper, player) == 2,
                    "The two glass are conserved at every tick: " + countSand(helper, player) + " sand, " + countGlass(helper, player) + " glass");
            if (acted[0] || Workshops.of(level).batchAt(key).isEmpty() || countSand(helper, player) < 2
                    || WorkshopMachineRunGameTests.furnace(helper).getItem(0).getCount() != 2) {
                return;
            }
            acted[0] = true;
            switch (gone) {
                case UNMARK -> WorkshopBoards.togglePart(player, level, board, furnace, golem);
                case BREAK -> helper.destroyBlock(WorkshopMachineRunGameTests.FURNACE_POS);
                case REPLACE -> {
                    helper.destroyBlock(WorkshopMachineRunGameTests.FURNACE_POS);
                    helper.setBlock(WorkshopMachineRunGameTests.FURNACE_POS, Blocks.STONE);
                }
                default -> throw new IllegalArgumentException("Not a way to free a waiting machine: " + gone);
            }
            helper.runAfterDelay(1, () -> {
                helper.assertTrue(Workshops.of(level).batchAt(key).isEmpty(), "The waiting batch is freed at once, batch " + Workshops.of(level).batchAt(key));
                helper.assertTrue(countSand(helper, player) == 2, "Both sand are still there after " + gone);
            });
        });
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(acted[0], "The batch reached the furnace and the machine went away by " + gone);
            helper.assertTrue(Workshops.of(level).batchAt(key).isEmpty(), "No batch is left at the machine that went away");
            helper.assertTrue(countSand(helper, player) + countGlass(helper, player) == 2, "Both glass are still conserved");
            helper.assertTrue(golem.getCraftRun() == null, "No golem stays tied to the freed machine, it has run " + golem.getCraftRun());
            finished[0] = true;
            helper.succeed();
        });
    }

    /**
     * Stone past the edges of the test's own floor. The furnace is close to the edge, and the items a broken or replaced furnace scatters roll past
     * it: on air they fall out of the test, and no check counts them any more. The counted area is wider, see {@link WorkshopMachineFlowGameTests#area}.
     */
    private static void wideFloor(GameTestHelper helper) {
        for (int x = -1; x <= 11; x++) {
            for (int z = -1; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    /**
     * @return the item entities within ten blocks of the position, with their positions, for the message of a failed check
     */
    private static String nearby(ServerLevel level, BlockPos center) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(10)).stream()
                .map(entity -> entity.getItem().getCount() + " " + entity.getItem().getItem() + " at " + entity.blockPosition())
                .toList().toString();
    }

    /**
     * @return the item entities on the ground in the test area, for the message of a failed check
     */
    private static String onGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        return level.getEntitiesOfClass(ItemEntity.class, WorkshopMachineFlowGameTests.area(helper)).stream()
                .map(entity -> entity.getItem().getCount() + " " + entity.getItem().getItem() + " at " + entity.blockPosition())
                .toList().toString();
    }

    private static int countSand(GameTestHelper helper, ServerPlayer player) {
        return WorkshopMachineFlowGameTests.countItem(helper, player, Items.SAND);
    }

    private static int countGlass(GameTestHelper helper, ServerPlayer player) {
        return WorkshopMachineFlowGameTests.countItem(helper, player, Items.GLASS);
    }
}
