// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.board.PreviewLimiter;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopPreview;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopPreviews;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopPreview;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/**
 * Gametests of the order board's ingredient preview: the server answers only a player in reach of the board, for a made item and a whole amount,
 * within a rate limit. The answer repeats the item and the amount asked for, and says what is missing, or that no crafting golem is loaded.
 */
public class WorkshopPreviewGameTests {

    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final BlockPos DEPOSIT_POS = new BlockPos(6, 2, 2);

    /**
     * A connected golem with its sorted chest, and a board, and the owner standing next to the board.
     *
     * @param level    the level
     * @param owner    the owner, next to the board
     * @param workshop the workshop of the board
     * @param board    the absolute position of the board
     */
    private record Setup(ServerLevel level, ServerPlayer owner, Workshop workshop, BlockPos board) {
    }

    private static Setup setup(GameTestHelper helper, ItemStack... contents) {
        return setupWithTablet(helper, CraftingGameTests.torchTablet(helper), contents);
    }

    private static Setup setupWithTablet(GameTestHelper helper, ItemStack tablet, ItemStack... contents) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0), contents);
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, tablet);
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        Workshop workshop = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow();
        moveTo(helper, owner, 0.5, 1.5);
        return new Setup(level, owner, workshop, helper.absolutePos(BOARD_POS));
    }

    /**
     * A stick tablet, an empty supply chest and a second chest at {@link #DEPOSIT_POS} linked with the given role, holding the given contents.
     * When a stock configuration is given, the second chest gets that seal instead of a plain chest.
     */
    private static Setup setupWithSecondChest(GameTestHelper helper, ContainerRole secondRole, SealConfig secondStock, ItemStack... secondContents) {
        ItemStack tablet = CraftingGameTests.tablet(helper, null, Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, null, null, null, null);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0));
        if (secondStock == null) {
            StorageGameTests.chest(helper, DEPOSIT_POS, secondContents);
        } else {
            CraftingGameTests.sortedChest(helper, DEPOSIT_POS, secondStock, secondContents);
        }
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH),
                CraftingGameTests.link(helper, DEPOSIT_POS, secondRole));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, tablet);
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        Workshop workshop = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow();
        moveTo(helper, owner, 0.5, 1.5);
        return new Setup(level, owner, workshop, helper.absolutePos(BOARD_POS));
    }

    /**
     * Moves the player to the given offset from the board's corner, in the test's space.
     */
    private static void moveTo(GameTestHelper helper, ServerPlayer player, double dx, double dz) {
        Vec3 spot = helper.absoluteVec(new Vec3(BOARD_POS.getX() + dx, 2, BOARD_POS.getZ() + dz));
        player.teleportTo(helper.getLevel(), spot.x, spot.y, spot.z, Set.of(), 0F, 0F, false);
    }

    private static WorkshopPreview answer(Setup setup, ItemStack item, int amount, PreviewLimiter limiter, long now) {
        return WorkshopPreviews.answer(setup.owner(), setup.board(), item, amount, limiter, now);
    }

    /**
     * The preview is answered only for a player in reach, a made item and an amount from one to the maximum; the rate limit is checked after
     * those, and a refused request is not counted against it.
     */
    public static void previewValidatesReachItemAndAmount(GameTestHelper helper) {
        Setup setup = setup(helper, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        PreviewLimiter limiter = new PreviewLimiter();
        ItemStack torch = new ItemStack(Items.TORCH);

        helper.assertTrue(answer(setup, torch, 4, limiter, 0).status() == WorkshopPreview.Status.READY, "A made item gets a ready preview");
        helper.assertTrue(answer(setup, new ItemStack(Items.CAKE), 4, limiter, 0).status() == WorkshopPreview.Status.NO_RECIPE,
                "An item no tablet makes gets no recipe");
        helper.assertTrue(answer(setup, ItemStack.EMPTY, 4, limiter, 0).status() == WorkshopPreview.Status.REFUSED, "An empty item is refused");
        helper.assertTrue(answer(setup, torch, 0, limiter, 0).status() == WorkshopPreview.Status.REFUSED, "An amount below one is refused");
        helper.assertTrue(answer(setup, torch, Order.MAX_AMOUNT + 1, limiter, 0).status() == WorkshopPreview.Status.REFUSED,
                "An amount above the order's maximum is refused");

        moveTo(helper, setup.owner(), 40.5, 40.5);
        helper.assertTrue(answer(setup, torch, 4, limiter, 0).status() == WorkshopPreview.Status.NO_BOARD,
                "A player out of reach gets no preview");
        helper.succeed();
    }

    /**
     * The answer carries the amount rounded to whole crafts, the crafts, and the ingredients; it survives the network, and it repeats the item and the
     * amount the player asked for, so the screen can drop an answer to an old request.
     */
    public static void previewAnswerRepeatsTheRequest(GameTestHelper helper) {
        Setup setup = setup(helper, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        ItemStack torch = new ItemStack(Items.TORCH);
        WorkshopPreview preview = answer(setup, torch, 5, new PreviewLimiter(), 0);

        helper.assertTrue(preview.status() == WorkshopPreview.Status.READY, "The torch preview is ready");
        helper.assertTrue(preview.perCraft() > 0, "A craft makes items");
        helper.assertTrue(preview.amount() == WorkshopOrders.amountFor(5, preview.perCraft()), "The amount is the order's amount, in whole crafts");
        helper.assertTrue(preview.crafts() * preview.perCraft() == preview.amount(), "The crafts make the amount");
        helper.assertTrue(!preview.ingredients().isEmpty(), "The ingredients of the crafts are listed");
        helper.assertTrue(preview.ingredients().size() <= WorkshopPreview.MAX_INGREDIENTS, "The ingredients are bounded");

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        MessageWorkshopPreview.STREAM_CODEC.encode(buf, new MessageWorkshopPreview(torch, 5, preview));
        MessageWorkshopPreview decoded = MessageWorkshopPreview.STREAM_CODEC.decode(buf);
        helper.assertTrue(ItemStack.isSameItemSameComponents(decoded.item(), torch), "The answer repeats the item");
        helper.assertTrue(decoded.requested() == 5, "The answer repeats the amount asked for");
        helper.assertTrue(decoded.preview().amount() == preview.amount() && decoded.preview().crafts() == preview.crafts()
                && decoded.preview().ingredients().size() == preview.ingredients().size(), "The preview survives the network");
        helper.succeed();
    }

    /**
     * A player may ask for the preview a few times in a window of ticks; the next asks are refused until the window ends, and the window restarts.
     */
    public static void previewIsRateLimited(GameTestHelper helper) {
        Setup setup = setup(helper, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        PreviewLimiter limiter = new PreviewLimiter();
        ItemStack torch = new ItemStack(Items.TORCH);

        for (int i = 0; i < PreviewLimiter.MAX_PER_WINDOW; i++) {
            helper.assertTrue(answer(setup, torch, 4, limiter, 100).status() == WorkshopPreview.Status.READY, "Ask " + i + " in the window is answered");
        }
        helper.assertTrue(answer(setup, torch, 4, limiter, 100).status() == WorkshopPreview.Status.LIMITED, "The ask past the limit is refused");
        helper.assertTrue(answer(setup, torch, 4, limiter, 100 + PreviewLimiter.WINDOW_TICKS - 1).status() == WorkshopPreview.Status.LIMITED,
                "The window has not ended yet");
        helper.assertTrue(answer(setup, torch, 4, limiter, 100 + PreviewLimiter.WINDOW_TICKS).status() == WorkshopPreview.Status.READY,
                "A new window answers again");
        helper.succeed();
    }

    /**
     * With no crafting golem loaded, the answer says so, which is not the same as an item nobody makes.
     */
    public static void previewWithoutCraftingGolemSaysSo(GameTestHelper helper) {
        Setup setup = setup(helper, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        for (GolemEntity golem : setup.level().getEntitiesOfClass(GolemEntity.class, helper.getBounds().inflate(4))) {
            golem.discard();
        }
        helper.assertTrue(answer(setup, new ItemStack(Items.TORCH), 4, new PreviewLimiter(), 0).status() == WorkshopPreview.Status.NO_CRAFTER,
                "No loaded crafting golem is said, not no recipe");
        helper.succeed();
    }

    /**
     * An ingredient the storage lacks is listed as missing, so the screen can say that the order waits for it.
     */
    public static void previewListsMissingIngredients(GameTestHelper helper) {
        Setup setup = setup(helper, new ItemStack(Items.STICK, 16));
        WorkshopPreview preview = answer(setup, new ItemStack(Items.TORCH), 4, new PreviewLimiter(), 0);
        helper.assertTrue(preview.status() == WorkshopPreview.Status.READY, "The torch preview is ready");
        helper.assertTrue(preview.ingredients().stream().anyMatch(row -> row.missing() > 0 && row.stack().is(Items.COAL)),
                "The coal the storage lacks is missing");
        helper.succeed();
    }

    /**
     * Two recipe cells of the same item give one ingredient row: a craft of sticks needs two planks, one from each cell.
     */
    public static void previewMergesRepeatedIngredients(GameTestHelper helper) {
        ItemStack tablet = CraftingGameTests.tablet(helper, null, Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, null, null, null, null);
        Setup setup = setupWithTablet(helper, tablet, new ItemStack(Items.OAK_PLANKS, 16));
        WorkshopPreview preview = answer(setup, new ItemStack(Items.STICK), 4, new PreviewLimiter(), 0);
        helper.assertTrue(preview.status() == WorkshopPreview.Status.READY, "The stick preview is ready");
        helper.assertTrue(preview.ingredients().size() == 1, "The two plank cells merge into one row, got " + preview.ingredients());
        helper.assertTrue(preview.ingredients().get(0).stack().is(Items.OAK_PLANKS), "The merged row is oak planks");
        helper.assertTrue(preview.ingredients().get(0).needed() == 2, "The merged row needs both planks");
        helper.succeed();
    }

    /**
     * The merged row sums what each cell took from the shared pool: with one plank in stock, one of the two is missing.
     */
    public static void previewMergedIngredientSumsAvailable(GameTestHelper helper) {
        ItemStack tablet = CraftingGameTests.tablet(helper, null, Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, null, null, null, null);
        Setup setup = setupWithTablet(helper, tablet, new ItemStack(Items.OAK_PLANKS, 1));
        WorkshopPreview preview = answer(setup, new ItemStack(Items.STICK), 4, new PreviewLimiter(), 0);
        helper.assertTrue(preview.status() == WorkshopPreview.Status.READY, "The stick preview is ready");
        helper.assertTrue(preview.ingredients().size() == 1, "The two plank cells merge into one row, got " + preview.ingredients());
        WorkshopPreview.Row row = preview.ingredients().get(0);
        helper.assertTrue(row.needed() == 2 && row.available() == 1 && row.missing() == 1,
                "One plank in stock leaves one missing, got " + row);
        helper.succeed();
    }

    /**
     * Planks only in a deposit chest are missing: the golems never take from there, and the row says how many lie there. The count survives the
     * network.
     */
    public static void previewCountsPlanksOnlyInDepositChest(GameTestHelper helper) {
        Setup setup = setupWithSecondChest(helper, ContainerRole.DEPOSIT, null, new ItemStack(Items.OAK_PLANKS, 16));
        WorkshopPreview preview = answer(setup, new ItemStack(Items.STICK), 4, new PreviewLimiter(), 0);
        helper.assertTrue(preview.status() == WorkshopPreview.Status.READY, "The stick preview is ready");
        helper.assertTrue(preview.ingredients().size() == 1, "The two plank cells merge into one row, got " + preview.ingredients());
        WorkshopPreview.Row row = preview.ingredients().getFirst();
        helper.assertTrue(row.needed() == 2 && row.available() == 0 && row.missing() == 2 && row.inDeposit() == 16,
                "Two planks are missing, all sixteen lie in the deposit chest, got " + row);

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        MessageWorkshopPreview.STREAM_CODEC.encode(buf, new MessageWorkshopPreview(new ItemStack(Items.STICK), 4, preview));
        WorkshopPreview.Row decoded = MessageWorkshopPreview.STREAM_CODEC.decode(buf).preview().ingredients().getFirst();
        helper.assertTrue(decoded.inDeposit() == 16, "The deposit count survives the network, got " + decoded);
        helper.succeed();
    }

    /**
     * The same chest linked as both is a supply chest too: the planks are available, nothing is missing, and the deposit count is zero.
     */
    public static void previewBothChestIsNotDepositOnly(GameTestHelper helper) {
        Setup setup = setupWithSecondChest(helper, ContainerRole.BOTH, null, new ItemStack(Items.OAK_PLANKS, 16));
        WorkshopPreview preview = answer(setup, new ItemStack(Items.STICK), 4, new PreviewLimiter(), 0);
        helper.assertTrue(preview.status() == WorkshopPreview.Status.READY, "The stick preview is ready");
        WorkshopPreview.Row row = preview.ingredients().getFirst();
        helper.assertTrue(row.needed() == 2 && row.available() == 2 && row.missing() == 0 && row.inDeposit() == 0,
                "A both chest supplies its planks, got " + row);
        helper.succeed();
    }

    /**
     * With no per-container stock floor, all items in a deposit-only chest are reported as inDeposit.
     */
    public static void previewDepositStockTargetLeavesOnlySurplus(GameTestHelper helper) {
        Setup setup = setupWithSecondChest(helper, ContainerRole.DEPOSIT,
                CraftingGameTests.stock(new Item[]{Items.OAK_PLANKS}, 8), new ItemStack(Items.OAK_PLANKS, 16));
        WorkshopPreview preview = answer(setup, new ItemStack(Items.STICK), 4, new PreviewLimiter(), 0);
        helper.assertTrue(preview.status() == WorkshopPreview.Status.READY, "The stick preview is ready");
        WorkshopPreview.Row row = preview.ingredients().getFirst();
        helper.assertTrue(row.needed() == 2 && row.available() == 0 && row.missing() == 2 && row.inDeposit() == 16,
                "All 16 planks in the deposit chest are free with no stock floor, got " + row);
        helper.succeed();
    }
}
