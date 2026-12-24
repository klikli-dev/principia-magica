// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the machine runs of a workshop's golems, with a real furnace: a golem gathers the sand of whole crafts, feeds the furnace, and collects
 * the glass for the order. The accounting invariant and the conservation of the items hold at every tick.
 */
public class WorkshopMachineRunGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos CHEST_POS = new BlockPos(4, 2, 0);
    private static final BlockPos FURNACE_POS = new BlockPos(6, 2, 0);
    private static final Identifier FURNACE = Identifier.fromNamespaceAndPath("minecraft", "furnace");

    /**
     * Two sand make one glass in a furnace, and the recipe names the given time limit in seconds, if any.
     */
    private static MachineRecipe glassRecipe(Optional<Integer> timeLimit) {
        return new MachineRecipe(FURNACE, List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 2)),
                new ItemStack(Items.GLASS), timeLimit, Optional.empty());
    }

    private static ItemStack glassTablet(GameTestHelper helper, Optional<Integer> timeLimit) {
        ItemStack tablet = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        helper.assertTrue(RecipeTabletItem.writeMachine(tablet, glassRecipe(timeLimit)), "The machine recipe is valid and written");
        return tablet;
    }

    /**
     * The golem connected to the board of its owner, the furnace marked as a machine of the workshop, and the furnace fuelled with coal.
     */
    private static Workshop workshopWithFurnace(GameTestHelper helper, GolemEntity golem, ServerPlayer player) {
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopMachineGameTests.placeFurnace(helper, FURNACE_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopBoards.connect(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(FURNACE_POS), golem) == WorkshopBoards.PartResult.LINKED,
                "The furnace is marked as a machine of the workshop");
        return WorkshopBoards.at(level, board).orElseThrow();
    }

    /**
     * What the golem, its pouch and the furnace hold now, for the message of a failed check.
     */
    private static String stateOf(GameTestHelper helper, GolemEntity golem) {
        return "golem run=" + golem.getCraftRun() + ", pouch sand=" + CraftingGameTests.countPouch(golem, Items.SAND)
                + ", pouch glass=" + CraftingGameTests.countPouch(golem, Items.GLASS) + ", furnace=" + furnace(helper).getItem(0)
                + " / " + furnace(helper).getItem(1) + " / " + furnace(helper).getItem(2);
    }

    private static AbstractFurnaceBlockEntity furnace(GameTestHelper helper) {
        return (AbstractFurnaceBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(FURNACE_POS));
    }

    /**
     * The order, open or finished: a delivered order leaves the open list for the history.
     */
    private static Order orderOf(ServerLevel level, UUID workshop, UUID order) {
        Workshop found = Workshops.of(level).get(workshop).orElseThrow();
        return found.order(order).or(() -> found.finishedOrder(order)).orElseThrow();
    }

    /**
     * The accounting invariant at this tick, and the conservation of the items: the sand the furnace and the workshop hold never grows, and the glass
     * never grows past the order's amount.
     */
    private static void assertConserved(GameTestHelper helper, UUID workshop, GolemEntity golem, int sandAtStart, int glassAtMost) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(OrderAccounting.balanced(level, Workshops.of(level).get(workshop).orElseThrow()), "The accounting balances at every tick");
        int sand = CraftingGameTests.countIn(helper, CHEST_POS, Items.SAND) + CraftingGameTests.countPouch(golem, Items.SAND)
                + furnace(helper).getItem(0).getCount();
        helper.assertTrue(sand <= sandAtStart, "No sand appears out of nothing, the workshop holds " + sand + " of " + sandAtStart);
        int glass = CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS) + CraftingGameTests.countPouch(golem, Items.GLASS)
                + furnace(helper).getItem(2).getCount();
        helper.assertTrue(glass <= glassAtMost, "No more glass than the order asks for, there are " + glass);
    }

    /**
     * A golem gathers the sand of one whole craft and the next, feeds the furnace with them as one batch, and the furnace makes the glass the golem
     * collects and delivers to the chest. The order is finished, and the accounting and the items hold at every tick.
     */
    public static void machineRunDeliversAnOrderEndToEnd(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 4));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.SORTED));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, glassTablet(helper, Optional.empty()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();

        helper.onEachTick(() -> assertConserved(helper, workshop.id(), golem, 4, 2));
        helper.succeedWhen(() -> {
            helper.assertTrue(orderOf(level, workshop.id(), order).finished(), "The order should be finished, it is " + orderOf(level, workshop.id(), order)
                    + "; " + stateOf(helper, golem) + "; batches " + Workshops.of(level).allBatches());
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS) == 2, "Two glass should be delivered to the chest, it has "
                    + CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS));
            helper.assertTrue(Workshops.of(level).allBatches().isEmpty(), "No batch should be left once the glass is collected");
        });
    }

    /**
     * A batch whose machine gives no new output within its time limit, while its chunk is loaded, is stuck: nothing more goes in. Clearing it frees
     * its claim at once, takes the inputs the machine gives back out, and reports what stays inside.
     */
    public static void stuckBatchIsClearedAndFreesItsClaim(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.SORTED));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, glassTablet(helper, Optional.of(1)));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 1, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();
        BlockPos furnace = helper.absolutePos(FURNACE_POS);
        GlobalPos key = GlobalPos.of(level.dimension(), furnace);

        helper.succeedWhen(() -> {
            Optional<MachineBatch> batch = Workshops.of(level).batchAt(key);
            helper.assertTrue(batch.isPresent() && batch.get().state() == MachineBatch.State.STUCK,
                    "The batch should be stuck without fuel, it is " + batch + "; " + stateOf(helper, golem));
            helper.assertTrue(MachineBatches.claimedForOrder(level, workshop.id(), order) == 1, "The stuck batch still claims its glass");
            helper.assertTrue(furnace(helper).getItem(0).getCount() == 2, "The two sand should be in the furnace, it has " + furnace(helper).getItem(0));

            MachineBatches.Cleared cleared = MachineBatches.clear(level, furnace).orElseThrow();
            helper.assertTrue(cleared.inputsTaken() == 2 && cleared.resultsInside() == 0, "Clearing takes the two sand out, it reports " + cleared);
            helper.assertTrue(Workshops.of(level).batchAt(key).isEmpty(), "A cleared batch is gone");
            helper.assertTrue(MachineBatches.claimedForOrder(level, workshop.id(), order) == 0, "A cleared batch frees its claim");
            helper.assertTrue(OrderAccounting.balanced(level, Workshops.of(level).get(workshop.id()).orElseThrow()), "The accounting balances after the clear");
        });
    }

    /**
     * A batch saves its seen output and its state, and reads them back as they were: a batch that is stuck stays stuck after a load, and the output it
     * saw is kept.
     */
    public static void batchKeepsItsProgressThroughSave(GameTestHelper helper) {
        MachineRecipe recipe = glassRecipe(Optional.of(1));
        GlobalPos machine = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(FURNACE_POS));
        MachineBatch started = MachineBatch.started(UUID.randomUUID(), machine,
                new CraftPurpose.Stock(BlockPos.ZERO), recipe, 1, 3);
        MachineBatch polled = started.polled(20, 3).polled(40, 3);
        helper.assertTrue(polled.state() == MachineBatch.State.STUCK, "Without new output in the limit the batch is stuck, it is " + polled);
        helper.assertTrue(polled.seen() == 3, "The output before the start is seen, not progress, it is " + polled);

        MachineBatch resumed = polled.polled(60, 4);
        helper.assertTrue(resumed.state() == MachineBatch.State.RUNNING && resumed.progressAt() == 60,
                "New output ends a stuck batch and is progress, it is " + resumed);

        MachineBatch back = MachineBatch.CODEC.parse(NbtOps.INSTANCE,
                MachineBatch.CODEC.encodeStart(NbtOps.INSTANCE, polled).getOrThrow()).getOrThrow();
        helper.assertTrue(back.equals(polled) && back.seen() == 3 && back.state() == MachineBatch.State.STUCK,
                "A stuck batch saves and loads as it was, it is " + back);
        helper.succeed();
    }
}
