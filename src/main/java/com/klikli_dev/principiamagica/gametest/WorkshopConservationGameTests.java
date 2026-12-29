// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.farming.FarmingJob;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests that items and orders survive what happens to a workshop mid-order: the board breaks, and the workshops are saved and loaded. Every tick
 * of the window, the order accounting must stay balanced, and the items must be conserved.
 * <p>
 * The conservation invariant: each torch craft takes one coal and one stick and makes four torches. So, counting the chest, the golems' pouches, the
 * owner's inventory and the items on the ground, four coal plus the torches is always the coal the order started with times four, plus the torch that
 * starts in the chest. The same holds for the sticks.
 */
public class WorkshopConservationGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final int COAL = 16;
    private static final int STICKS = 16;
    /**
     * One torch in the chest from the start, so that the conservation has to tell the crafted torches from the ones that were there.
     */
    private static final int TORCH_SEED = 1;
    /**
     * The window that is checked. The tests run side by side, and the window ends before the harness's own clean-up, see the report.
     */
    private static final int CHECK_TICKS = 300;
    /**
     * The window of the release and death tests: the change at tick 60, then checks on every tick until tick {@link #RELEASE_CHECK_TICKS}. The window
     * is long enough that a golem dying or items vanishing in the time after the change would show, and the test's time limit is above it.
     */
    private static final int RELEASE_CHECK_TICKS = 400;

    /**
     * A connected golem and its workshop, with a sorted chest of coal and sticks, and an order for sixteen torches.
     */
    private record Board(GolemEntity golem, UUID workshop, ServerPlayer owner) {
    }

    private static Board board(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH, Items.COAL, Items.STICK}, 0),
                new ItemStack(Items.COAL, COAL), new ItemStack(Items.STICK, STICKS), new ItemStack(Items.TORCH, TORCH_SEED));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        WorkshopLinkGameTests.addMat(helper, helper.absolutePos(BOARD_POS), new BlockPos(2, 2, 2));
        UUID workshop = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow().id();
        WorkshopOrders.place(level, workshop, new ItemStack(Items.TORCH), 16, Optional.empty(), Optional.empty());
        return new Board(golem, workshop, player);
    }

    /**
     * Checks the balance of the workshop, if it still exists, and the conservation of the items, on every tick up to {@link #CHECK_TICKS} - 1.
     * The last check is one tick before the end, matching {@link #checkReleased}: the test's end clears its structure on tick {@link #CHECK_TICKS}
     * and discards the golem, so a check on the end tick sees {@code removed=DISCARDED} with its pouch still holding the items.
     */
    private static void checkEveryTick(GameTestHelper helper, Board board) {
        for (int tick = 1; tick < CHECK_TICKS; tick++) {
            helper.runAfterDelay(tick, () -> assertInvariants(helper, board));
        }
    }

    private static void assertInvariants(GameTestHelper helper, Board board) {
        ServerLevel level = helper.getLevel();
        Optional<Workshop> workshop = Workshops.of(level).get(board.workshop());
        workshop.ifPresent(found -> helper.assertTrue(OrderAccounting.balanced(level, found), "The orders should stay balanced, they are " + found.orders()));

        int coal = countEverywhere(helper, board, Items.COAL);
        int sticks = countEverywhere(helper, board, Items.STICK);
        int torches = countEverywhere(helper, board, Items.TORCH);
        if (4 * coal + torches != 4 * COAL + TORCH_SEED) {
            int chestCoal = CraftingGameTests.countIn(helper, SORTED_POS, Items.COAL);
            int pouchCoal = board.golem().getPouch().count(s -> s.is(Items.COAL));
            helper.fail("Coal and torches must be conserved: " + coal + " coal, " + torches + " torches"
                    + " (alive=" + board.golem().isAlive() + ", removed=" + board.golem().getRemovalReason()
                    + ", chestCoal=" + chestCoal + ", pouchCoal=" + pouchCoal + ", pos=" + board.golem().blockPosition() + ")");
        }
        helper.assertTrue(4 * sticks + torches == 4 * STICKS + TORCH_SEED, "Sticks and torches must be conserved: " + sticks + " sticks, " + torches + " torches");
    }

    /**
     * The item in the chest, the golems' pouches, the owner's inventory and the items on the ground around the test.
     */
    private static int countEverywhere(GameTestHelper helper, Board board, Item item) {
        int total = CraftingGameTests.countIn(helper, SORTED_POS, item);
        boolean sawBoardGolem = false;
        for (GolemEntity golem : helper.getLevel().getEntitiesOfClass(GolemEntity.class, area(helper))) {
            if (golem.getUUID().equals(board.golem().getUUID())) {
                sawBoardGolem = true;
            }
            for (ItemStack stack : golem.getPouch().stacks()) {
                if (stack.is(item)) {
                    total += stack.getCount();
                }
            }
        }
        if (!sawBoardGolem && board.golem().isAlive()) {
            for (ItemStack stack : board.golem().getPouch().stacks()) {
                if (stack.is(item)) {
                    total += stack.getCount();
                }
            }
        }
        // A player standing by the golem picks up what is dropped, as in the world
        for (int slot = 0; slot < board.owner().getInventory().getContainerSize(); slot++) {
            ItemStack stack = board.owner().getInventory().getItem(slot);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        // The golems wander, so the ground is searched around the test golem, not in the fixed area
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, near(board.golem()))) {
            if (entity.getItem().is(item)) {
                total += entity.getItem().getCount();
            }
        }
        return total;
    }

    /**
     * The blocks the test uses, with a margin of one.
     */
    private static AABB area(GameTestHelper helper) {
        return new AABB(Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(-1, 0, -1))),
                Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(6, 6, 6))));
    }

    /**
     * A box of twelve blocks around the golem's current position, for the items it drops while it wanders.
     */
    private static AABB near(GolemEntity golem) {
        return golem.getBoundingBox().inflate(12, 6, 12);
    }

    /**
     * The board breaks mid-order: the workshop is gone, and the items are all still there.
     */
    public static void boardBreakKeepsBalanceAndItems(GameTestHelper helper) {
        boardBreakAt(helper, 60);
    }

    /**
     * Breaks the board at the given tick so every crafting stage is covered, checking conservation every tick.
     */
    public static void boardBreakAt(GameTestHelper helper, int breakTick) {
        Board board = board(helper);
        helper.runAfterDelay(breakTick, () -> WorkshopBoards.dissolve(helper.getLevel(), board.workshop()));
        checkEveryTick(helper, board);
        helper.runAfterDelay(CHECK_TICKS, () -> {
            helper.assertTrue(Workshops.of(helper.getLevel()).get(board.workshop()).isEmpty(), "The workshop is gone with its board");
            helper.succeed();
        });
    }

    /**
     * The pouch of a golem: what it holds for its run.
     */
    private static List<ItemStack> heldBy(GolemEntity golem) {
        List<ItemStack> held = new ArrayList<>();
        for (ItemStack stack : golem.getPouch().stacks()) {
            if (!stack.isEmpty()) {
                held.add(stack.copy());
            }
        }
        return held;
    }

    /**
     * After the golem leaves its crafting job, from the next tick on: its pouch is empty, and the items of the pouch lie on the ground at its position.
     */
    private static void checkReleased(GameTestHelper helper, Board board, List<ItemStack> held) {
        // The change happens at tick 60, so the checks of the change run one tick after it
        helper.runAfterDelay(61, () -> {
            helper.assertTrue(heldBy(board.golem()).isEmpty(), "The golem without a job holds no pouch, it holds " + heldBy(board.golem()));
            for (ItemStack stack : held) {
                int onGround = 0;
                for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, near(board.golem()))) {
                    if (ItemStack.isSameItemSameComponents(entity.getItem(), stack)) {
                        onGround += entity.getItem().getCount();
                    }
                }
                helper.assertTrue(onGround >= stack.getCount(), "The items should lie on the ground, " + stack + " is missing, found " + onGround);
            }
        });
        // The last check is one tick before the end: the test's end clears its structure in the same tick, so a check on the end tick sees nothing
        for (int tick = 2; tick < RELEASE_CHECK_TICKS; tick++) {
            helper.runAfterDelay(tick, () -> {
                helper.assertTrue(board.golem().isAlive(), "The golem should stay alive while its job is gone");
                assertInvariants(helper, board);
            });
        }
        helper.runAfterDelay(RELEASE_CHECK_TICKS, helper::succeed);
    }

    /**
     * The golem's job changes to farming mid-order: the pouch and the tablet have no job to walk them back, so they are dropped at the golem, and no
     * item is lost.
     */
    public static void jobChangeReleasesThePouchOnTheGround(GameTestHelper helper) {
        Board board = board(helper);
        List<ItemStack> held = new ArrayList<>();
        helper.runAfterDelay(60, () -> {
            held.addAll(heldBy(board.golem()));
            helper.assertTrue(!held.isEmpty(), "The golem holds items for its run before its job changes");
            board.golem().installJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(FarmingJob.KEY).orElseThrow(), null, null);
        });
        checkReleased(helper, board, held);
    }

    /**
     * The golem's axiom is removed mid-order: its axiom goes back to the caller, and the pouch and the tablet are dropped at the golem.
     */
    public static void axiomRemovalReleasesThePouchOnTheGround(GameTestHelper helper) {
        Board board = board(helper);
        List<ItemStack> held = new ArrayList<>();
        helper.runAfterDelay(60, () -> {
            held.addAll(heldBy(board.golem()));
            helper.assertTrue(!held.isEmpty(), "The golem holds items for its run before its axiom is removed");
            helper.assertTrue(!board.golem().takeJob().isEmpty(), "Removing the axiom returns the axiom");
        });
        checkReleased(helper, board, held);
    }

    /**
     * The golem dies mid-order. Its pouch is dropped where it stood, in one pass: the pouch is empty the next tick, and the coal and sticks of the
     * pouch lie on the ground, so nothing is lost. The balance and the conservation hold up to the last tick of the window.
     */
    public static void golemDeathKeepsBalanceAndItems(GameTestHelper helper) {
        Board board = board(helper);
        List<ItemStack> held = new ArrayList<>();
        helper.runAfterDelay(60, () -> {
            held.addAll(heldBy(board.golem()));
            helper.assertTrue(!held.isEmpty(), "The golem holds items for its run before it dies");
            board.golem().hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1000F);
        });
        helper.runAfterDelay(61, () -> {
            helper.assertTrue(!board.golem().isAlive(), "The golem should be dead");
            helper.assertTrue(heldBy(board.golem()).isEmpty(), "The dead golem keeps no pouch, it keeps " + heldBy(board.golem()));
            for (ItemStack stack : held) {
                int onGround = 0;
                for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, near(board.golem()))) {
                    if (ItemStack.isSameItemSameComponents(entity.getItem(), stack)) {
                        onGround += entity.getItem().getCount();
                    }
                }
                helper.assertTrue(onGround >= stack.getCount(), "The items should lie on the ground, " + stack + " is missing, found " + onGround);
            }
        });
        for (int tick = 2; tick < RELEASE_CHECK_TICKS; tick++) {
            int checkedAt = tick;
            helper.runAfterDelay(tick, () -> {
                // The golem dies at tick 60, see above: before that it is alive, after the change it must stay dead
                if (checkedAt > 61) {
                    helper.assertTrue(!board.golem().isAlive(), "The golem stays dead once it has died");
                }
                assertInvariants(helper, board);
            });
        }
        helper.runAfterDelay(RELEASE_CHECK_TICKS, helper::succeed);
    }

    /**
     * The workshops are saved and loaded mid-order: the loaded workshop is the saved one, and it is balanced.
     */
    public static void saveAndLoadMidOrderKeepsBalance(GameTestHelper helper) {
        Board board = board(helper);
        helper.runAfterDelay(150, () -> {
            ServerLevel level = helper.getLevel();
            Workshops saved = Workshops.of(level);
            Tag tag = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, saved).result().orElseThrow();
            Workshops loaded = Workshops.CODEC.parse(NbtOps.INSTANCE, tag).result().orElseThrow();

            Workshop before = saved.get(board.workshop()).orElseThrow();
            Workshop after = loaded.get(board.workshop()).orElseThrow();
            helper.assertTrue(before.equals(after), "The loaded workshop should equal the saved one");
            helper.assertTrue(OrderAccounting.balanced(level, after), "The loaded workshop should be balanced");
        });
        checkEveryTick(helper, board);
        helper.runAfterDelay(CHECK_TICKS, helper::succeed);
    }
}
