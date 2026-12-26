// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardSnapshots;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot.BatchRow;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot.MachineRow;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot.OrderRow;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot.SideRow;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot.StandingRow;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot.CraftRow;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot.LinkRow;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot.Info;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot.Settings;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import com.mojang.logging.LogUtils;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the machines on the order board: the list of the workshop's machines shows each machine's block, sides, fuel target and held fuel,
 * and the batch in it. The list is bounded, and a snapshot round trips under the packet limit. A batch that only runs does not send a new snapshot,
 * while a change in a machine's fuel reaches the board without an event of its own.
 */
public class WorkshopMachineRowsGameTests {

    /**
     * The payload size below which NeoForge sends a message unsplit on an uncompressed connection: its splitter's packet limit, 2 MiB = 2097152 bytes
     * (GenericPacketSplitter, SizeLimits(2097152)). With compression on, the limit before a split is 8 MiB, and a client reassembles up to
     * splitPacketMaxSizeLimitMb, 128 MB by default. A frame on the wire is at most 2097151 bytes (Varint21FrameDecoder, 3-byte varint). The vanilla
     * 1 MiB cap of the custom payloads applies only to unregistered payloads, not to the mod's.
     */
    private static final int SPLIT_THRESHOLD = 2_097_152;

    private static final Identifier FURNACE_ID = Identifier.fromNamespaceAndPath("minecraft", "furnace");
    private static final Identifier COAL_ID = BuiltInRegistries.ITEM.getKey(Items.COAL);

    /**
     * The machine row of the position on the board, or null if the workshop lists no machine there.
     */
    private static MachineRow rowAt(ServerLevel level, UUID workshop, BlockPos pos) {
        Workshop found = Workshops.of(level).get(workshop).orElseThrow();
        return rowOf(BoardSnapshots.rebuild(level, found).snapshot(), pos);
    }

    /**
     * @return the machine row of the position in the snapshot, or null if the snapshot lists no machine there
     */
    private static MachineRow rowOf(WorkshopSnapshot snapshot, BlockPos pos) {
        for (MachineRow row : snapshot.info().machines()) {
            if (row.pos().equals(pos)) {
                return row;
            }
        }
        return null;
    }

    /**
     * A glass order, a furnace with a fuel target of four coal, and coal in the chest. The machine's row shows the furnace, the fuel target and the coal
     * it holds, and while the batch runs it shows the batch with its glass.
     */
    public static void machineRowShowsItsFuelAndItsBatch(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.SAND, 2), new ItemStack(Items.COAL, 10));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.SORTED));
        GolemEntity golem = WorkshopFuelGameTests.golemWith(helper, WorkshopFuelGameTests.GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        BlockPos furnace = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        WorkshopFuelGameTests.setFuel(level, workshop.id(), furnace, Optional.of(WorkshopFuelGameTests.fuel(COAL_ID, 4)));
        WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(player.getUUID()));

        boolean[] seen = {false};
        helper.onEachTick(() -> {
            MachineRow row = rowAt(level, workshop.id(), furnace);
            if (row != null && row.batch().isPresent() && row.batch().get().result().is(Items.GLASS)) {
                seen[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(seen[0], "While the batch runs, the machine's row shows the batch with its glass");
            MachineRow row = rowAt(level, workshop.id(), furnace);
            helper.assertTrue(row != null, "The workshop lists its furnace");
            helper.assertTrue(row.loaded(), "The furnace is loaded, so its fuel is read");
            helper.assertTrue(row.block().is(Items.FURNACE), "The row names the furnace, it names " + row.block());
            helper.assertTrue(row.fuelTarget() == 4 && row.fuel().is(Items.COAL), "The row names the fuel target: four coal, it is "
                    + row.fuelTarget() + " of " + row.fuel());
            helper.assertTrue(row.fuelHeld() >= 0 && row.fuelHeld() <= 4, "The row shows the coal the furnace holds, it holds " + row.fuelHeld());
            helper.assertTrue(row.sides().size() == Machine.of(FURNACE_ID).sides().size(), "The row lists the sides of the machine");
        });
    }

    /**
     * Machines beyond the cap are cut from the list, and the count of the cut is given. A snapshot of the largest size, with every list full, round
     * trips through the wire format and stays under the packet limit.
     */
    public static void machineListIsBoundedAndTheSnapshotRoundTrips(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.SORTED));
        GolemEntity golem = WorkshopFuelGameTests.golemWith(helper, WorkshopFuelGameTests.GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);

        // A workshop saved with more than Workshop.MAX_PARTS parts would not save, and the whole level's save would fail with it. So the workshop of
        // the cap is made in memory only and given to the snapshot; the machines are far beyond the test area, so they are listed unloaded.
        Workshop found = Workshops.of(level).get(workshop.id()).orElseThrow();
        List<WorkshopPart> parts = new ArrayList<>(found.parts());
        for (int i = 0; i < 20 + WorkshopSnapshot.MAX_MACHINES; i++) {
            parts.add(new WorkshopPart(new BlockPos(0, 2, 100_000 + i * 16), PartKind.MACHINE, Optional.of(Machine.of(FURNACE_ID))));
        }
        Workshop changed = found.withParts(parts);
        int machines = (int) changed.parts().stream().filter(part -> part.kind() == PartKind.MACHINE).count();

        WorkshopSnapshot snapshot = BoardSnapshots.rebuild(level, changed).snapshot();
        helper.assertTrue(snapshot.info().machines().size() == WorkshopSnapshot.MAX_MACHINES, "The list holds the cap of machines, it holds "
                + snapshot.info().machines().size());
        helper.assertTrue(snapshot.info().machinesCut() == machines - WorkshopSnapshot.MAX_MACHINES, "The count of the machines cut is "
                + (machines - WorkshopSnapshot.MAX_MACHINES) + ", it is " + snapshot.info().machinesCut());
        for (MachineRow row : snapshot.info().machines().subList(WorkshopSnapshot.MAX_MACHINES - 20, WorkshopSnapshot.MAX_MACHINES)) {
            helper.assertTrue(!row.loaded() && row.fuelHeld() == -1 && row.batch().isEmpty(), "An unloaded machine is listed without its fuel or batch");
        }
        assertRoundTrips(helper, level, snapshot, "The workshop's snapshot");

        WorkshopSnapshot plain = largest(level, workshop.id(), false);
        WorkshopSnapshot largest = largest(level, workshop.id(), true);
        int plainBytes = BoardSnapshots.encode(level, plain).length;
        int bytes = BoardSnapshots.encode(level, largest).length;
        LogUtils.getLogger().info("SNAPSHOT SIZE largest with item components {} bytes, with plain items {} bytes, split threshold {} bytes",
                bytes, plainBytes, SPLIT_THRESHOLD);
        helper.assertTrue(bytes < SPLIT_THRESHOLD, "The largest snapshot is below the split threshold, it is " + bytes + " bytes");
        assertRoundTrips(helper, level, largest, "The largest snapshot");
        helper.succeed();
    }

    /**
     * A round trip holds when the decoded snapshot encodes to the same bytes as the original. Item stacks have no value equality, so the bytes are the
     * comparison.
     */
    private static void assertRoundTrips(GameTestHelper helper, ServerLevel level, WorkshopSnapshot snapshot, String what) {
        WorkshopSnapshot decoded = decode(level, bytes(level, WorkshopSnapshot.STREAM_CODEC, snapshot));
        helper.assertTrue(java.util.Arrays.equals(bytes(level, WorkshopSnapshot.STREAM_CODEC, decoded), bytes(level, WorkshopSnapshot.STREAM_CODEC, snapshot)),
                what + " decodes to what it encoded, the parts that differ: " + differing(level, snapshot, decoded));
    }

    /**
     * A stack of the item. When realistic, it carries the components a named, described item of a workshop carries: a custom name, three lines of lore
     * and some damage.
     */
    private static ItemStack stack(Item item, int count, boolean realistic) {
        ItemStack stack = new ItemStack(item, count);
        if (realistic) {
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("Reinforced Workshop Stone of the Keeper"));
            stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Kept in the workshop for the golems to craft with"),
                    Component.literal("Stamped by the second hand of the keeper"), Component.literal("Do not sell this stack to the traders"))));
            stack.set(DataComponents.DAMAGE, 12);
        }
        return stack;
    }

    private static WorkshopSnapshot decode(ServerLevel level, byte[] encoded) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(encoded), level.registryAccess());
        WorkshopSnapshot decoded = WorkshopSnapshot.STREAM_CODEC.decode(buf);
        buf.release();
        return decoded;
    }

    private static <T> byte[] bytes(ServerLevel level, StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        codec.encode(buf, value);
        byte[] out = new byte[buf.readableBytes()];
        buf.getBytes(buf.readerIndex(), out);
        buf.release();
        return out;
    }

    /**
     * The parts of two snapshots that encode to different bytes, by name, for the message of a failed check. Machines are named by their index.
     */
    private static String differing(ServerLevel level, WorkshopSnapshot a, WorkshopSnapshot b) {
        StringBuilder names = new StringBuilder();
        if (!java.util.Arrays.equals(bytes(level, WorkshopSnapshot.Settings.STREAM_CODEC, a.settings()), bytes(level, WorkshopSnapshot.Settings.STREAM_CODEC, b.settings()))) {
            names.append(" settings");
        }
        if (!java.util.Arrays.equals(bytes(level, WorkshopSnapshot.Info.STREAM_CODEC, a.info()), bytes(level, WorkshopSnapshot.Info.STREAM_CODEC, b.info()))) {
            names.append(" info");
            if (!java.util.Arrays.equals(bytes(level, WorkshopSnapshot.Info.STREAM_CODEC, withMachines(a.info(), List.of())),
                    bytes(level, WorkshopSnapshot.Info.STREAM_CODEC, withMachines(b.info(), List.of())))) {
                names.append(" (outside the machines: counted ").append(a.info().counted()).append('>').append(b.info().counted())
                        .append(", golems ").append(a.info().golems()).append('>').append(b.info().golems())
                        .append(", counts ").append(a.info().counts()).append('>').append(b.info().counts())
                        .append(", linked ").append(a.info().linked().size()).append('>').append(b.info().linked().size())
                        .append(')');
            }
            for (int i = 0; i < Math.min(a.info().machines().size(), b.info().machines().size()); i++) {
                if (!java.util.Arrays.equals(bytes(level, MachineRow.STREAM_CODEC, a.info().machines().get(i)),
                        bytes(level, MachineRow.STREAM_CODEC, b.info().machines().get(i)))) {
                    names.append(" (machine ").append(i).append(')');
                    break;
                }
            }
            names.append(" sizes ").append(a.info().machines().size()).append(" and ").append(b.info().machines().size());
        }
        if (!java.util.Arrays.equals(bytes(level, WorkshopSnapshot.STREAM_CODEC, a), bytes(level, WorkshopSnapshot.STREAM_CODEC, b))
                && names.isEmpty()) {
            names.append(" the list parts");
        }
        return names.isEmpty() ? "none" : names.toString();
    }

    private static WorkshopSnapshot.Info withMachines(WorkshopSnapshot.Info info, List<MachineRow> machines) {
        return new WorkshopSnapshot.Info(info.linked(), info.counts(), info.golems(), info.counted(), machines, info.machinesCut(), info.asleep(),
                info.countedAt());
    }

    /**
     * A snapshot with every list at its cap: the rows of the open and finished orders, the craftables, the standing targets, the linked containers and the
     * machines, with the sides and the batches full. The largest that the board sends.
     */
    private static WorkshopSnapshot largest(ServerLevel level, UUID workshop, boolean realistic) {
        BlockPos pos = new BlockPos(0, 2, 0);
        List<ItemStack> favourites = new ArrayList<>();
        List<OrderRow> active = new ArrayList<>();
        List<OrderRow> finished = new ArrayList<>();
        List<CraftRow> craftables = new ArrayList<>();
        List<StandingRow> standing = new ArrayList<>();
        List<LinkRow> linked = new ArrayList<>();
        List<WorkshopSnapshot.MachineRow> machines = new ArrayList<>();
        List<SideRow> sides = new ArrayList<>();
        for (Direction direction : Direction.values()) {
            sides.add(new SideRow(direction, MachineSide.values()[0]));
        }
        List<ItemStack> missing = new ArrayList<>();
        for (int i = 0; i < WorkshopSnapshot.MAX_MISSING; i++) {
            missing.add(stack(Items.SAND, 64, realistic));
        }
        for (int i = 0; i < WorkshopSnapshot.MAX_ACTIVE; i++) {
            active.add(new OrderRow(UUID.randomUUID(), stack(Items.GLASS, 1, realistic), 64, 0, Optional.of(pos),
                    OrderAccounting.State.WAITING_INGREDIENTS, missing, false, Optional.empty(), false));
        }
        for (int i = 0; i < WorkshopSnapshot.MAX_FINISHED; i++) {
            finished.add(new OrderRow(UUID.randomUUID(), stack(Items.GLASS, 1, realistic), 64, 64, Optional.empty(), OrderAccounting.State.FINISHED,
                    List.of(), false, Optional.empty(), false));
        }
        for (int i = 0; i < WorkshopSnapshot.MAX_CRAFTABLES; i++) {
            craftables.add(new CraftRow(stack(Items.GLASS, 1, realistic), 4096));
        }
        for (int i = 0; i < WorkshopSnapshot.MAX_STANDING; i++) {
            standing.add(new StandingRow(pos, pos, i, stack(Items.COAL, 1, realistic), 64, 64, Optional.empty()));
        }
        for (int i = 0; i < WorkshopSnapshot.MAX_LINKED; i++) {
            linked.add(new LinkRow(pos, ContainerRole.SORTED, true, stack(Items.CHEST, 1, realistic)));
        }
        for (int i = 0; i < WorkshopSnapshot.MAX_MACHINES; i++) {
            machines.add(new MachineRow(pos, stack(Items.FURNACE, 1, realistic), true, sides, stack(Items.COAL, 1, realistic), 64, 64,
                    Optional.of(new BatchRow(stack(Items.GLASS, 1, realistic), MachineBatch.MAX_CRAFTS, MachineBatch.MAX_CRAFTS,
                            MachineBatch.State.STUCK, false))));
        }
        for (int i = 0; i < 16; i++) {
            favourites.add(stack(Items.GLASS, 1, realistic));
        }
        return new WorkshopSnapshot(new Settings(Optional.of(pos), true, favourites),
                new Info(linked, new WorkshopSnapshot.PartCounts(WorkshopSnapshot.MAX_LINKED, 0, 0, 0), WorkshopSnapshot.MAX_CRAFTABLES, true, machines, 0, false, -1L),
                active, finished, craftables, 0, 0, standing);
    }

    /**
     * A batch that only runs in a furnace that has fuel and no input: nothing comes out, so no result changes. Its loaded ticks move on every look, but
     * the board's copy keeps its bytes, so the same copy goes on being sent: no new snapshot while the batch runs.
     */
    public static void machineIsNotResentWhileItsBatchOnlyRuns(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.SORTED));
        GolemEntity golem = WorkshopFuelGameTests.golemWith(helper, WorkshopFuelGameTests.GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        BlockPos furnace = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        GlobalPos key = GlobalPos.of(level.dimension(), furnace);
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        // The golem stands still and is kept: a mob with no player near may be despawned by the game, which removes it from the workshop. That is a change
        // of its own, and not what this scene is about.
        golem.setNoAi(true);
        golem.setPersistenceRequired();
        // Another order's batch runs in the furnace: no input is in it, so it makes nothing
        Workshops.of(level).putBatch(MachineBatch.started(workshop.id(), key,
                new CraftPurpose.Order(UUID.randomUUID(), helper.absolutePos(WorkshopMachineRunGameTests.CHEST_POS)),
                WorkshopMachineFlowGameTests.vanillaGlass(), 1));

        // The first look at the workshop's storage settles the counts, which is a change of its own; the copy is compared from after that
        BoardSnapshots.Built[] first = {null};
        helper.runAfterDelay(2, () -> {
            MachineRow row = rowAt(level, workshop.id(), furnace);
            helper.assertTrue(row != null && row.batch().isPresent(), "The machine's row shows the batch that runs in it");
        });
        helper.runAfterDelay(2, () -> first[0] = BoardSnapshots.rebuild(level, Workshops.of(level).get(workshop.id()).orElseThrow()));
        // The copy is compared on every tick of the window. The test's own success removes its entities (the framework's cleanup), so the last
        // comparison runs in the callback of the last tick, before the success.
        Runnable compare = () -> {
            if (first[0] != null) {
                BoardSnapshots.Built now = BoardSnapshots.rebuild(level, Workshops.of(level).get(workshop.id()).orElseThrow());
                helper.assertTrue(now == first[0], "Nothing changed on the board while the batch only runs, but the copy changed: "
                        + differing(level, first[0].snapshot(), now.snapshot()) + "; golem alive " + golem.isAlive() + ", removed "
                        + golem.isRemoved() + " by " + golem.getRemovalReason());
            }
        };
        helper.onEachTick(() -> {
            if (helper.getTick() < 200) {
                compare.run();
            }
        });
        helper.runAfterDelay(200, () -> {
            compare.run();
            MachineBatch batch = Workshops.of(level).batchAt(key).orElseThrow();
            helper.assertTrue(batch.loadedTicks() > 0 && batch.state() == MachineBatch.State.RUNNING,
                    "The batch was polled while it ran, its loaded ticks are " + batch.loadedTicks());
            helper.succeed();
        });
    }

    /**
     * The furnace's fuel is changed with no event of the workshop: the board still shows it once the snapshot is taken again, since a copy is
     * made at least every snapshot interval.
     */
    public static void machineRowFollowsItsFuelWithoutAnEvent(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.SORTED));
        GolemEntity golem = WorkshopFuelGameTests.golemWith(helper, WorkshopFuelGameTests.GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopFuelGameTests.board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        BlockPos furnace = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(rowAt(level, workshop.id(), furnace).fuelHeld() == 0, "The furnace holds no fuel at first");
            // No event: the fuel is put in the slot directly. Unlit, with no input, the furnace burns nothing
            WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 5));
        });
        helper.runAfterDelay(30, () -> {
            // The viewers take the copy with current(): the last copy is kept only within the snapshot interval of its build, which ended long ago
            Workshop found = Workshops.of(level).get(workshop.id()).orElseThrow();
            MachineRow row = rowOf(BoardSnapshots.current(level, found).snapshot(), furnace);
            helper.assertTrue(row != null && row.fuelHeld() == 5, "The board shows the five coal the furnace holds, it shows "
                    + (row == null ? "no row" : row.fuelHeld()));
            helper.succeed();
        });
    }
}
