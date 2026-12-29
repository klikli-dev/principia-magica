// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecord;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the delivery of an order run, decided directly with {@link CraftPlanning#deliverRun}. A golem outside its workshop, or whose order
 * is finished or gone, ends its run; it never reports no room for that reason. A golem whose membership is still being settled waits. No room is
 * reported only for a container that has none.
 */
public class CraftDeliveryGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos TARGET_POS = new BlockPos(6, 2, 2);
    private static final BlockPos CATCH_ALL_POS = new BlockPos(2, 2, 0);
    private static final int AMOUNT = 4;

    /**
     * A golem that links a target chest, its owner, and the order's container key.
     */
    private record Linked(ServerLevel level, ServerPlayer owner, GolemEntity golem, BlockPos container) {
    }

    /**
     * A linked golem, connected to a board, with an order for torches into its target chest.
     */
    private record Scene(ServerLevel level, GolemEntity golem, UUID workshop, UUID order, BlockPos container) {
    }

    private static Linked linkedGolem(GameTestHelper helper, ItemStack... targetContents) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        ContainerLink catchAll = StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.BOTH);
        StorageGameTests.chest(helper, TARGET_POS, targetContents);
        ContainerLink target = StorageGameTests.link(helper, TARGET_POS, ContainerRole.BOTH);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(catchAll, target), CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        return new Linked(level, owner, golem, StorageItems.canonical(level, helper.absolutePos(TARGET_POS)));
    }

    private static Scene orderScene(GameTestHelper helper, ItemStack... targetContents) {
        Linked linked = linkedGolem(helper, targetContents);
        ServerLevel level = linked.level();
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(linked.owner(), level, board, linked.golem()) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        WorkshopLinkGameTests.addMat(helper, board, new BlockPos(2, 2, 2));
        UUID workshop = WorkshopBoards.at(level, board).orElseThrow().id();
        WorkshopOrders.Placement placed = WorkshopOrders.place(level, workshop, new ItemStack(Items.TORCH), AMOUNT,
                Optional.of(helper.absolutePos(TARGET_POS)), Optional.empty());
        helper.assertTrue(placed.result() == WorkshopOrders.PlaceResult.PLACED, "The order is placed, the result is " + placed.result());
        return new Scene(level, linked.golem(), workshop, placed.order().orElseThrow().id(), linked.container());
    }

    /**
     * Gives the golem a delivery run for the order, with the torches in its pouch, and returns the run.
     */
    private static CraftRun deliveryRun(GolemEntity golem, UUID order, BlockPos container) {
        CraftRun run = new CraftRun(CraftStage.DELIVER, new CraftPurpose.Order(order, container),
                TabletRecipe.withResult(new ItemStack(Items.TORCH, AMOUNT)), 1);
        golem.getPouch().insert(new ItemStack(Items.TORCH, AMOUNT));
        golem.setCraftRun(run);
        return run;
    }

    private static CraftPlanning.Delivery deliver(GameTestHelper helper, ServerLevel level, GolemEntity golem, CraftRun run) {
        Optional<CraftContainer> stock = CraftPlanning.stockOf(level, golem, run.purpose());
        helper.assertTrue(stock.isPresent(), "The golem links the order's container");
        return CraftPlanning.deliverRun(level, golem, run, stock.get());
    }

    /**
     * A UUID as the golem's save writes it, so a saved golem can be given another shared storage or member.
     */
    private static Tag uuidTag(UUID id) {
        return UUIDUtil.CODEC.encodeStart(NbtOps.INSTANCE, id).getOrThrow();
    }

    private static int pouchTorches(GolemEntity golem) {
        return golem.getPouch().count(stack -> stack.is(Items.TORCH));
    }

    /**
     * A golem outside any workshop, with an order run and its results in the pouch: the run ends and the results stay in the pouch. It does not
     * report no room, which would wait a long time for a room that no order can use.
     */
    public static void deliveryOutsideWorkshopEndsTheRun(GameTestHelper helper) {
        Linked linked = linkedGolem(helper);
        CraftRun run = deliveryRun(linked.golem(), UUID.randomUUID(), linked.container());
        CraftPlanning.Delivery delivery = deliver(helper, linked.level(), linked.golem(), run);
        helper.assertTrue(delivery == CraftPlanning.Delivery.ENDED, "A golem outside its workshop ends its run, the delivery is " + delivery);
        helper.assertTrue(linked.golem().getCraftRun() == null, "The run is ended");
        helper.assertTrue(pouchTorches(linked.golem()) == AMOUNT, "The results stay in the pouch, " + pouchTorches(linked.golem()) + " left");
        helper.succeed();
    }

    /**
     * An order that is finished while its golem carries results for it: the delivery limit is 0, so the run ends at once and does not report no room.
     */
    public static void deliveryToFinishedOrderEndsTheRun(GameTestHelper helper) {
        Scene scene = orderScene(helper);
        Order order = Workshops.of(scene.level()).get(scene.workshop()).orElseThrow().order(scene.order()).orElseThrow();
        Workshops.of(scene.level()).update(scene.workshop(), workshop -> workshop.replaceOrder(order.withDelivered(AMOUNT)));
        CraftRun run = deliveryRun(scene.golem(), scene.order(), scene.container());
        CraftPlanning.Delivery delivery = deliver(helper, scene.level(), scene.golem(), run);
        helper.assertTrue(delivery == CraftPlanning.Delivery.ENDED, "An order that is finished ends the run, the delivery is " + delivery);
        helper.assertTrue(scene.golem().getCraftRun() == null, "The run is ended");
        helper.succeed();
    }

    /**
     * A golem whose membership is still being settled, with no workshop yet: it waits, it neither ends its run nor reports no room.
     */
    public static void deliveryWhileMembershipSettlesWaits(GameTestHelper helper) {
        Linked linked = linkedGolem(helper);
        ServerLevel level = linked.level();
        CraftRun run = deliveryRun(linked.golem(), UUID.randomUUID(), linked.container());

        // Saved with a shared storage that is gone, and listed under another member id: loaded, its membership is not settled yet
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        linked.golem().saveWithoutId(output);
        CompoundTag tag = output.buildResult();
        tag.put("SharedStorage", uuidTag(UUID.randomUUID()));
        tag.put("SharedMember", uuidTag(UUID.randomUUID()));
        GolemEntity loaded = EntityTypeRegistry.GOLEM.get().create(level, EntitySpawnReason.LOAD);
        helper.assertTrue(loaded != null, "Golem entity should be creatable for loading");
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        helper.assertTrue(loaded.membershipSettling(), "The loaded golem's membership is not settled yet");
        helper.assertTrue(loaded.getCraftRun() != null, "The loaded golem still carries its run");

        CraftPlanning.Delivery delivery = deliver(helper, level, loaded, loaded.getCraftRun());
        helper.assertTrue(delivery == CraftPlanning.Delivery.SETTLING, "A golem that is settling waits, the delivery is " + delivery);
        helper.assertTrue(loaded.getCraftRun() != null, "The run is kept while the membership settles");
        helper.assertTrue(run.equals(loaded.getCraftRun()), "The run is the one that was saved");
        helper.succeed();
    }

    /**
     * A golem in its workshop with room in the order's container delivers the results: the guard for the cases above.
     */
    public static void deliveryWithRoomMoves(GameTestHelper helper) {
        Scene scene = orderScene(helper);
        CraftRun run = deliveryRun(scene.golem(), scene.order(), scene.container());
        // The ledger counts the torches everywhere before and after the move: a delivery moves them, it neither loses nor copies them
        int before = ProductionLedger.worldCount(helper, List.of(scene.golem()), List.of(), scene.workshop(), Items.TORCH, List.of());
        CraftPlanning.Delivery delivery = deliver(helper, scene.level(), scene.golem(), run);
        int after = ProductionLedger.worldCount(helper, List.of(scene.golem()), List.of(), scene.workshop(), Items.TORCH, List.of());
        helper.assertTrue(delivery == CraftPlanning.Delivery.MOVED, "A container with room takes the results, the delivery is " + delivery);
        helper.assertTrue(pouchTorches(scene.golem()) == 0, "The results left the pouch");
        helper.assertTrue(before == after && after == AMOUNT, "The torches are conserved by the delivery: " + before + " before, " + after + " after");
        helper.succeed();
    }

    /**
     * A golem in its workshop whose order container is full: the delivery reports no room, because the container really has none.
     */
    public static void deliveryIntoFullContainerIsNoRoom(GameTestHelper helper) {
        ItemStack[] full = new ItemStack[27];
        for (int slot = 0; slot < full.length; slot++) {
            full[slot] = new ItemStack(Items.COBBLESTONE, 64);
        }
        Scene scene = orderScene(helper, full);
        CraftRun run = deliveryRun(scene.golem(), scene.order(), scene.container());
        CraftPlanning.Delivery delivery = deliver(helper, scene.level(), scene.golem(), run);
        helper.assertTrue(delivery == CraftPlanning.Delivery.NO_ROOM, "A full container has no room, the delivery is " + delivery);
        helper.assertTrue(pouchTorches(scene.golem()) == AMOUNT, "The results stay in the pouch while the container is full");
        helper.succeed();
    }

    /**
     * An order to the player whose last craft overshoots: the golem carries four torches, and the order still owes three. The owed three go into the
     * record, and the surplus stays in the pouch. The run does not end before the owed results are delivered, so the order finishes.
     */
    public static void overshootDeliversOwedBeforeRunEnds(GameTestHelper helper) {
        WorkshopLedgerGameTests.Scene scene = WorkshopLedgerGameTests.build(helper, 16, 0);
        ServerLevel level = helper.getLevel();
        UUID player = scene.players().get(0).getUUID();
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, player);
        Optional<UUID> order = Workshops.of(level).get(scene.workshop()).stream()
                .flatMap(found -> found.orders().stream()).filter(Order::toPlayer).map(Order::id).findFirst();
        helper.assertTrue(order.isPresent(), "The order to the player is placed");
        // One torch already reached the order, from the chest: three are still owed
        OrderAccounting.recordDelivery(level, scene.workshop(), order.get(), 1);
        GolemEntity golem = scene.golems().get(0);
        golem.getPouch().insert(new ItemStack(Items.TORCH, 4));
        golem.setCraftRun(new CraftRun(CraftStage.DELIVER, new CraftPurpose.Order(order.get(), helper.absolutePos(new BlockPos(4, 2, 0))),
                TabletRecipe.withResult(new ItemStack(Items.TORCH, 4)), 0));
        // The check the golem makes on its run: the surplus is no reason to end a run that owes results to its record
        CraftPlanning.trimRun(level, golem);
        helper.assertTrue(golem.getCraftRun() != null, "The run to the record keeps its pouch, the surplus is no reason to end it");
        helper.runAfterDelay(400, () -> {
            Optional<Order> found = Workshops.of(level).get(scene.workshop()).flatMap(workshop -> workshop.order(order.get()));
            int inRecords = Workshops.of(level).records().stream().filter(record -> record.workshop().equals(scene.workshop()))
                    .mapToInt(DeliveryRecord::count).sum();
            helper.assertTrue(inRecords == 3, "The owed three go into the record: the order is " + found + ", the records hold " + inRecords
                    + ", the pouch " + pouchTorches(golem));
            helper.succeed();
        });
    }
}
