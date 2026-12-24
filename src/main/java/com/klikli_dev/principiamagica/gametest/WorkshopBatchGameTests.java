// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of machine batches: a batch saves with its workshop and loads as it was, a workshop saved before batches existed still loads, and the
 * claim of a batch counts once, with the orders' amount never exceeded.
 */
public class WorkshopBatchGameTests {

    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 0);
    private static final BlockPos FURNACE_POS = new BlockPos(6, 2, 0);
    private static final BlockPos OTHER_FURNACE_POS = new BlockPos(6, 2, 4);
    private static final BlockPos CONTAINER_POS = new BlockPos(2, 2, 6);

    private static MachineRecipe glass(int outputs) {
        return new MachineRecipe(Identifier.fromNamespaceAndPath("minecraft", "furnace"),
                List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 1)), new ItemStack(Items.GLASS, outputs), Optional.empty(), Optional.empty());
    }

    /**
     * A batch saved with its workshop loads with the same purpose, recipe, crafts and progress, and is found again at its machine.
     */
    public static void batchSavesWithItsWorkshop(GameTestHelper helper) {
        UUID id = UUID.randomUUID();
        GlobalPos machine = GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 2, 3));
        MachineBatch batch = MachineBatch.started(id, machine, new CraftPurpose.Stock(new BlockPos(4, 5, 6)), glass(1), 3);

        Workshops data = new Workshops();
        data.put(Workshop.empty(id));
        data.putBatch(batch);
        Tag encoded = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        Workshops back = Workshops.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();

        helper.assertTrue(back.batchAt(machine).equals(Optional.of(batch)), "A batch should load as it was saved, it loaded as " + back.batchAt(machine));
        helper.assertTrue(back.batchesOf(id).size() == 1, "The batch belongs to its workshop");
        helper.succeed();
    }

    /**
     * The largest batch saves with a real encode: 64 crafts of an output of 99 collect 6336, the most, and a time limit of 3600 is kept. Values the
     * batch is made with beyond those limits are clamped where the batch is made, so they still save.
     */
    public static void batchExtremesSaveAndClamp(GameTestHelper helper) {
        UUID id = UUID.randomUUID();
        GlobalPos machine = GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 2, 3));
        MachineRecipe largest = new MachineRecipe(Identifier.fromNamespaceAndPath("minecraft", "furnace"),
                List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), MachineRecipe.MAX_INPUT_COUNT)),
                new ItemStack(Items.GLASS, MachineRecipe.MAX_OUTPUT_COUNT), Optional.of(MachineRecipe.MAX_TIME_LIMIT), Optional.empty());
        MachineBatch full = new MachineBatch(id, machine, new CraftPurpose.Stock(new BlockPos(4, 5, 6)), largest, MachineBatch.MAX_CRAFTS,
                MachineBatch.MAX_COLLECTED, Long.MAX_VALUE / 2, 0L, MachineBatch.State.STUCK);

        Workshops data = new Workshops();
        data.put(Workshop.empty(id));
        data.putBatch(full);
        Workshops back = Workshops.CODEC.parse(NbtOps.INSTANCE, Workshops.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow()).getOrThrow();
        helper.assertTrue(back.batchAt(machine).equals(Optional.of(full)), "The largest batch saves and loads as it was");

        MachineBatch overfull = new MachineBatch(id, machine, new CraftPurpose.Stock(new BlockPos(4, 5, 6)), largest, 1000, 999_999, 5L, 9L,
                MachineBatch.State.RUNNING);
        helper.assertTrue(overfull.crafts() == MachineBatch.MAX_CRAFTS, "Crafts over the most are clamped where the batch is made");
        helper.assertTrue(overfull.collected() == MachineBatch.MAX_COLLECTED, "Collected over the most is clamped where the batch is made");
        helper.assertTrue(overfull.progressAt() == 5L, "Progress is kept within the loaded ticks");
        data.putBatch(overfull.withCollected(0));
        helper.assertTrue(Workshops.CODEC.encodeStart(NbtOps.INSTANCE, data).result().isPresent(), "A clamped batch still saves");
        helper.succeed();
    }

    /**
     * One batch whose item is of a mod that is not loaded drops out of the save, with a log line; the other batch and the workshop still load. The save
     * is edited to name an item that does not exist, as a removed mod would leave it.
     */
    public static void unreadableBatchIsDroppedAloneYetOthersLoad(GameTestHelper helper) {
        UUID id = UUID.randomUUID();
        GlobalPos gone = GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 2, 3));
        GlobalPos kept = GlobalPos.of(Level.OVERWORLD, new BlockPos(7, 2, 3));
        Workshops data = new Workshops();
        data.put(Workshop.empty(id));
        data.putBatch(MachineBatch.started(id, gone, new CraftPurpose.Stock(new BlockPos(4, 5, 6)), glass(1), 2));
        data.putBatch(MachineBatch.started(id, kept, new CraftPurpose.Stock(new BlockPos(4, 5, 6)), glass(1), 2));

        CompoundTag root = (CompoundTag) Workshops.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        ListTag batches = (ListTag) root.get("batches");
        CompoundTag first = (CompoundTag) batches.get(0);
        CompoundTag input = (CompoundTag) ((ListTag) ((CompoundTag) first.get("recipe")).get("inputs")).get(0);
        ((CompoundTag) input.get("item")).put("id", StringTag.valueOf("nosuchmod:gone"));

        Workshops back = Workshops.CODEC.parse(NbtOps.INSTANCE, root).getOrThrow();
        helper.assertTrue(back.batchAt(gone).isEmpty(), "The batch with the unknown item is dropped");
        helper.assertTrue(back.batchAt(kept).isPresent(), "The other batch still loads");
        helper.assertTrue(back.get(id).isPresent(), "The workshop still loads");
        helper.succeed();
    }

    /**
     * A workshop save in the form from before batches existed, a plain list of workshops, still loads, with no batches.
     */
    public static void workshopListFromBeforeBatchesLoads(GameTestHelper helper) {
        Workshop workshop = Workshop.empty(UUID.randomUUID());
        Tag oldForm = Workshop.CODEC.listOf().encodeStart(NbtOps.INSTANCE, List.of(workshop)).getOrThrow();
        Workshops back = Workshops.CODEC.parse(NbtOps.INSTANCE, oldForm).getOrThrow();

        helper.assertTrue(back.get(workshop.id()).isPresent(), "The old workshop still loads");
        helper.assertTrue(back.allBatches().isEmpty(), "An old save has no batches");
        helper.succeed();
    }

    /**
     * A batch's claim is counted once, on the order: its results still owed are free for no one else. Two batches of two crafts each take the
     * order's four, and the balance holds; nothing is free any more.
     */
    public static void batchClaimIsCountedOnce(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopLinkGameTests.placeBoard(helper, CONTAINER_POS);
        ServerLevel level = helper.getLevel();
        UUID orderId = UUID.randomUUID();
        BlockPos board = helper.absolutePos(BOARD_POS);
        Workshop workshop = Workshop.empty(UUID.randomUUID()).withBoard(Optional.of(GlobalPos.of(level.dimension(), board)));
        Order order = new Order(orderId, new ItemStack(Items.GLASS), 4, 0, Optional.empty(), Optional.empty(), 0L);
        Workshops.of(level).put(workshop.withOrders(List.of(order)));
        Workshop placed = Workshops.of(level).get(workshop.id()).orElseThrow();
        CraftPurpose purpose = new CraftPurpose.Order(orderId, helper.absolutePos(CONTAINER_POS));

        helper.assertTrue(OrderAccounting.claimed(level, placed, orderId) == 0, "Nothing is claimed before a batch starts");
        Workshops.of(level).putBatch(MachineBatch.started(workshop.id(), GlobalPos.of(level.dimension(), helper.absolutePos(FURNACE_POS)), purpose,
                glass(1), 2));
        helper.assertTrue(OrderAccounting.claimed(level, placed, orderId) == 2, "A batch of two crafts claims two results");
        helper.assertTrue(OrderAccounting.free(level, placed, order) == 2, "Two results of the order are still free");

        Workshops.of(level).putBatch(MachineBatch.started(workshop.id(), GlobalPos.of(level.dimension(), helper.absolutePos(OTHER_FURNACE_POS)),
                purpose, glass(1), 2));
        Workshop full = Workshops.of(level).get(workshop.id()).orElseThrow();
        helper.assertTrue(OrderAccounting.claimed(level, full, orderId) == 4, "Two batches claim the order's four results");
        helper.assertTrue(OrderAccounting.free(level, full, order) == 0, "Nothing is free once the batches hold the order");
        helper.assertTrue(OrderAccounting.balanced(level, full), "The invariant holds: delivered plus claimed stays within the amount");
        helper.succeed();
    }
}
