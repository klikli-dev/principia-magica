// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionPreviews;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.PlanPreview;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopPreview;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import net.minecraft.core.BlockPos;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The order board's preview of a production: what it shows of the plan and why it cannot start, and that asking for it starts and reserves nothing.
 */
public final class ProductionPreviewGameTests {

    private ProductionPreviewGameTests() {
    }

    private static Optional<PlanPreview> preview(ProductionStartGameTests.Scene scene, Item item, int amount) {
        return ProductionPreviews.of(scene.level(), scene.workshop(), new ItemStack(item), amount);
    }

    private static boolean is(PlanPreview.Node node, int indent, Item item, int count, PlanPreview.How how) {
        return node.indent() == indent && node.stack().is(item) && node.count() == count && node.how() == how;
    }

    /**
     * A chest from logs: two logs from stock, eight planks first, the tree from the chest down, and nothing is started or reserved.
     */
    public static void previewShowsThePlanAndReservesNothing(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);

        PlanPreview plan = preview(scene, Items.CHEST, 1).orElseThrow();
        helper.assertTrue(plan.blocker() == PlanPreview.Blocker.NONE, "Nothing stands in the way, got " + plan);
        helper.assertTrue(plan.steps() == 2 && plan.crafts() == 3, "Two steps, three crafts, got " + plan);
        helper.assertTrue(plan.slotsNeeded() > 0 && plan.slotsFree() >= plan.slotsNeeded(), "The archive holds the plan, got " + plan);
        helper.assertTrue(plan.stock().size() == 1 && plan.stock().getFirst().stack().is(Items.OAK_LOG) && plan.stock().getFirst().count() == 2,
                "Two logs come from stock, got " + plan.stock());
        helper.assertTrue(plan.make().size() == 1 && plan.make().getFirst().stack().is(Items.OAK_PLANKS)
                && plan.make().getFirst().count() == 8 && !plan.make().getFirst().machine(), "Eight planks are crafted first, got " + plan.make());
        helper.assertTrue(plan.missing().isEmpty(), "Nothing is missing");
        List<PlanPreview.Node> tree = plan.tree();
        helper.assertTrue(tree.size() == 3 && is(tree.get(0), 0, Items.CHEST, 1, PlanPreview.How.HAND)
                && is(tree.get(1), 1, Items.OAK_PLANKS, 8, PlanPreview.How.HAND)
                && is(tree.get(2), 2, Items.OAK_LOG, 2, PlanPreview.How.STOCK), "The tree runs from the chest to the logs, got " + tree);

        helper.assertTrue(ProductionStartGameTests.archiveSlate(helper).owner().isEmpty(), "The preview owns no archive");
        helper.assertTrue(scene.tryStart(scene.order(new ItemStack(Items.CHEST), 1)).start() == Productions.Start.STARTED,
                "The preview takes no place and reserves nothing: the chest still starts");
        roundTrips(helper, plan);
        helper.succeed();
    }

    private static void roundTrips(GameTestHelper helper, PlanPreview plan) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        WorkshopPreview sent = new WorkshopPreview(WorkshopPreview.Status.READY, 1, 1, 1, List.of(), ItemStack.EMPTY, false, Optional.of(plan));
        WorkshopPreview.STREAM_CODEC.encode(buf, sent);
        PlanPreview read = WorkshopPreview.STREAM_CODEC.decode(buf).plan().orElseThrow();
        helper.assertTrue(read.blocker() == plan.blocker() && read.crafts() == plan.crafts() && read.tree().size() == plan.tree().size()
                && read.stock().size() == plan.stock().size() && read.make().size() == plan.make().size(), "The plan survives the network");
        helper.assertTrue(read.missing().size() == plan.missing().size()
                        && IntStream.range(0, read.missing().size())
                        .allMatch(index -> read.missing().get(index).inDeposit() == plan.missing().get(index).inDeposit()),
                "The missing deposit counts survive the network, got " + read.missing());
        helper.assertTrue(read.tree().size() == plan.tree().size()
                        && IntStream.range(0, read.tree().size())
                        .allMatch(index -> read.tree().get(index).inDeposit() == plan.tree().get(index).inDeposit()),
                "The tree deposit counts survive the network, got " + read.tree());
        helper.assertTrue(buf.readableBytes() == 0, "All of it is read");
    }

    /**
     * With no logs the plan says they are missing, and still shows the steps: the logs are marked missing in the tree.
     */
    public static void previewMarksWhatIsMissing(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper);
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);

        PlanPreview plan = preview(scene, Items.CHEST, 1).orElseThrow();
        helper.assertTrue(plan.blocker() == PlanPreview.Blocker.MISSING, "The logs are missing, got " + plan);
        helper.assertTrue(plan.missing().size() == 1 && plan.missing().getFirst().stack().is(Items.OAK_LOG)
                && plan.missing().getFirst().count() == 2, "Two logs are missing, got " + plan.missing());
        helper.assertTrue(plan.stock().isEmpty(), "Nothing comes from stock, got " + plan.stock());
        helper.assertTrue(plan.tree().stream().anyMatch(node -> is(node, 2, Items.OAK_LOG, 2, PlanPreview.How.MISSING)),
                "The tree marks the logs missing, got " + plan.tree());
        helper.succeed();
    }

    /**
     * Logs only in a deposit-only chest are still missing for a multi-step plan: the summary and the tree say how many lie there, so the player
     * can tell that linking the chest as supply would fix it.
     */
    public static void previewCountsMissingInDepositChest(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper);
        BlockPos depositPos = new BlockPos(6, 2, 2);
        StorageGameTests.chest(helper, depositPos, new ItemStack(Items.OAK_LOG, 5));
        scene.golem().updateWorkplace(workplace -> workplace.withLinks(
                        Stream.concat(workplace.links().stream(),
                                        Stream.of(CraftingGameTests.link(helper, depositPos, ContainerRole.DEPOSIT)))
                                .toList()).markInitialized());
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);

        PlanPreview plan = preview(scene, Items.CHEST, 1).orElseThrow();
        helper.assertTrue(plan.blocker() == PlanPreview.Blocker.MISSING, "The logs are missing, got " + plan);
        helper.assertTrue(plan.missing().size() == 1 && plan.missing().getFirst().stack().is(Items.OAK_LOG)
                        && plan.missing().getFirst().count() == 2 && plan.missing().getFirst().inDeposit() == 5,
                "Two logs are missing, five lie in the deposit chest, got " + plan.missing());
        helper.assertTrue(plan.tree().stream().anyMatch(node -> is(node, 2, Items.OAK_LOG, 2, PlanPreview.How.MISSING)
                        && node.inDeposit() == 5),
                "The tree marks the logs missing with the deposit count, got " + plan.tree());
        roundTrips(helper, plan);
        helper.succeed();
    }

    /**
     * Eight chests from three logs: every cell of the chest would find its two logs, yet all of them together lack thirteen. The plan and the order's
     * missing items name the logs.
     */
    public static void previewCountsWhatAllCellsLack(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 3));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);

        PlanPreview plan = preview(scene, Items.CHEST, 8).orElseThrow();
        helper.assertTrue(plan.blocker() == PlanPreview.Blocker.MISSING, "Logs are missing, got " + plan);
        helper.assertTrue(plan.missing().size() == 1 && plan.missing().getFirst().stack().is(Items.OAK_LOG)
                && plan.missing().getFirst().count() == 13, "Thirteen logs are missing, got " + plan.missing());
        helper.assertTrue(plan.stock().size() == 1 && plan.stock().getFirst().count() == 3, "Three come from stock, got " + plan.stock());

        Productions.Result result = scene.tryStart(scene.order(new ItemStack(Items.CHEST), 8));
        helper.assertTrue(result.start() == Productions.Start.MISSING && result.lacking().size() == 1
                && result.lacking().getFirst().item().is(Items.OAK_LOG) && result.lacking().getFirst().count() == 13,
                "The order lacks the same logs, got " + result);
        helper.succeed();
    }

    /**
     * Without an archive and a mat there is only the hint, and only when both would let the golems make the item.
     */
    public static void previewWithoutPartsOnlyHints(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        PlanPreview plan = preview(scene, Items.CHEST, 1).orElseThrow();
        helper.assertTrue(plan.blocker() == PlanPreview.Blocker.NEEDS_PARTS && plan.tree().isEmpty() && plan.stock().isEmpty(),
                "Only the hint without archive and mat, got " + plan);
        helper.assertTrue(preview(scene, Items.CHEST, 2).isEmpty(), "No hint when two logs do not make two chests");

        ProductionStartGameTests.linkArchive(helper, scene);
        helper.assertTrue(preview(scene, Items.CHEST, 1).orElseThrow().blocker() == PlanPreview.Blocker.NEEDS_PARTS,
                "An archive alone is still only the hint");
        helper.succeed();
    }

    /**
     * An order the golems make in one step has no plan, and neither has a workshop with productions off.
     */
    public static void previewIsEmptyWhenOneStepCovers(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.scene(helper, true, CraftingGameTests.torchTablet(helper),
                new ItemStack(Items.COAL, 8), new ItemStack(Items.STICK, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        helper.assertTrue(preview(scene, Items.TORCH, 4).isEmpty(), "Torches from coal and sticks are one step");
        helper.succeed();
    }

    /**
     * The preview names why a complete plan would not start: no free planning place, then, with places free, no free archive space.
     */
    public static void previewNamesWhyItCannotStart(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 4));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order first = scene.order(new ItemStack(Items.CHEST), 1);
        helper.assertTrue(scene.tryStart(first).start() == Productions.Start.STARTED, "The first chest starts");

        PlanPreview noPlace = preview(scene, Items.CHEST, 1).orElseThrow();
        helper.assertTrue(noPlace.blocker() == PlanPreview.Blocker.NO_PLACE, "The one place is taken, got " + noPlace);

        ProductionStartGameTests.addParallelOrder(helper, scene);
        // The first order owns one slate of the 2x2 wall; the other two slates hold items without an owner, so no slate is free
        ProductionStartGameTests.archiveSlate(helper).owner().orElseThrow();
        ArchiveSlateBlockEntity topRight = ArchiveTestSupport.slateAt(helper, new BlockPos(8, 3, 0).east());
        ArchiveSlateBlockEntity bottomRight = ArchiveTestSupport.slateAt(helper, new BlockPos(8, 2, 0).east());
        topRight.insert(new ItemStack(Items.DIRT), 1);
        bottomRight.insert(new ItemStack(Items.DIRT), 1);
        PlanPreview noSpace = preview(scene, Items.CHEST, 1).orElseThrow();
        helper.assertTrue(noSpace.blocker() == PlanPreview.Blocker.ARCHIVE_SPACE && noSpace.slotsFree() == 0 && noSpace.slotsNeeded() > 0,
                "The wall has no free slate, got " + noSpace);
        helper.succeed();
    }
}
