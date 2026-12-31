// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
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
import com.klikli_dev.principiamagica.network.messages.MessageSetCraftTarget;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * Random runs of machine batches outside productions: a workshop order on one or two furnaces, and a lone golem self-crafting a target amount. Events
 * remove fuel for a while, interrupt by a short tablet time limit, clear a batch, cancel and reorder, take items out of a furnace, break and replace a
 * furnace, unlink and relink a lone golem's machine, set its amount to zero and back, kill and replace a workshop golem, and save and load the batch.
 * Every tick the items of the test's own area are conserved, fuel never grows, the order accounting stays balanced, and after the settle no order
 * waits for a machine or a golem (an order whose ingredients the player took waits for ingredients, or was cancelled).
 */
public final class MachineRandomGameTests {

    /** The seeds committed as gametests, see GameTestRegistry. More seeds can be run by raising this locally. */
    public static final int RUNS = 10;

    static final int END = 1500;

    private static final int SETTLE = 650;

    private static final UUID NO_WORKSHOP = new UUID(0L, 0L);

    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos CHEST_POS = new BlockPos(4, 2, 0);
    private static final BlockPos FURNACE_POS = new BlockPos(6, 2, 0);
    private static final BlockPos SECOND_FURNACE_POS = new BlockPos(6, 2, 2);
    private static final BlockPos FUEL_POS = new BlockPos(2, 2, 4);
    private static final int FUEL_COAL = 32;

    private static final BlockPos LONE_GOLEM_POS = new BlockPos(1, 2, 2);
    private static final BlockPos LONE_SUPPLY_POS = new BlockPos(0, 2, 0);
    private static final BlockPos LONE_DEPOSIT_POS = new BlockPos(2, 2, 0);
    private static final BlockPos LONE_FUEL_POS = new BlockPos(4, 2, 0);
    private static final BlockPos LONE_FURNACE_POS = new BlockPos(1, 2, 3);

    private MachineRandomGameTests() {
    }

    /**
     * Runs one seed: even seeds run the workshop order scene, odd seeds the lone golem scene.
     */
    public static void randomRun(GameTestHelper helper, long seed) {
        if ((seed & 1L) == 0L) {
            randomWorkshopRun(helper, seed);
        } else {
            randomLoneRun(helper, seed);
        }
    }

    private static MachineRecipe glassRecipe(Optional<Integer> timeLimit) {
        return new MachineRecipe(Identifier.fromNamespaceAndPath("minecraft", "furnace"),
                List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 1)), new ItemStack(Items.GLASS), timeLimit, Optional.empty());
    }

    private static MachineRecipe ironRecipe(Optional<Integer> timeLimit) {
        return new MachineRecipe(Identifier.fromNamespaceAndPath("minecraft", "furnace"),
                List.of(new MachineRecipe.Input(new ItemStack(Items.RAW_IRON), 1)), new ItemStack(Items.IRON_INGOT), timeLimit, Optional.empty());
    }

    private static Optional<Integer> randomLimit(Random random) {
        return switch (random.nextInt(3)) {
            case 0 -> Optional.empty();
            case 1 -> Optional.of(60);
            default -> Optional.of(5);
        };
    }

    private static int countInContainers(GameTestHelper helper, List<BlockPos> containers, Item item) {
        ServerLevel level = helper.getLevel();
        int total = 0;
        for (BlockPos rel : containers) {
            if (level.getBlockEntity(helper.absolutePos(rel)) instanceof Container container) {
                for (int slot = 0; slot < container.getContainerSize(); slot++) {
                    ItemStack stack = container.getItem(slot);
                    if (stack.is(item)) {
                        total += stack.getCount();
                    }
                }
            }
        }
        return total;
    }

    private static String machineDetails(GameTestHelper helper, BlockPos rel) {
        ServerLevel level = helper.getLevel();
        BlockPos absolute = helper.absolutePos(rel);
        BlockState state = level.getBlockState(absolute);
        StringBuilder out = new StringBuilder(rel.toShortString()).append("=").append(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        state.getOptionalValue(BlockStateProperties.LIT).ifPresent(lit -> out.append(" lit=").append(lit));
        if (level.getBlockEntity(absolute) instanceof Container container) {
            out.append(" slots=").append(slots(container));
        } else {
            out.append(" no-block-entity");
        }
        return out.toString();
    }

    private static String golemDetails(List<GolemEntity> golems) {
        StringBuilder out = new StringBuilder("[");
        for (GolemEntity golem : golems) {
            out.append("{alive=").append(golem.isAlive()).append(" removed=").append(golem.isRemoved()).append(" status=")
                    .append(golem.getStatus()).append(" pouch=").append(stacks(golem.getPouch().stacks())).append(" run=")
                    .append(golem.getCraftRun()).append(" ownBatch=").append(golem.getOwnBatch()).append("},");
        }
        return out.append("]").toString();
    }

    private static String storageDetails(GameTestHelper helper, List<BlockPos> containers) {
        StringBuilder out = new StringBuilder("[");
        for (BlockPos rel : containers) {
            out.append(rel.toShortString()).append("=");
            if (helper.getLevel().getBlockEntity(helper.absolutePos(rel)) instanceof Container container) {
                out.append(slots(container));
            } else {
                out.append("none");
            }
            out.append(" ");
        }
        return out.append("]").toString();
    }

    private static String slots(Container container) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            stacks.add(container.getItem(slot));
        }
        return stacks(stacks);
    }

    private static String stacks(List<ItemStack> stacks) {
        StringBuilder out = new StringBuilder("[");
        for (ItemStack stack : stacks) {
            if (stack.isEmpty()) {
                continue;
            }
            if (out.length() > 1) {
                out.append(",");
            }
            out.append(BuiltInRegistries.ITEM.getKey(stack.getItem())).append("x").append(stack.getCount());
        }
        return out.append("]").toString();
    }

    private static int countEverywhere(GameTestHelper helper, List<GolemEntity> golems, List<ServerPlayer> players, List<BlockPos> containers, Item item) {
        ServerLevel level = helper.getLevel();
        int total = countInContainers(helper, containers, item);
        for (GolemEntity golem : golems) {
            total += golem.getPouch().count(stack -> stack.is(item));
            if (golem.getHandItem().is(item)) {
                total += golem.getHandItem().getCount();
            }
            if (golem.getBackItem().is(item)) {
                total += golem.getBackItem().getCount();
            }
        }
        for (ServerPlayer player : players) {
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (stack.is(item)) {
                    total += stack.getCount();
                }
            }
        }
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, WorkshopLedgerGameTests.area(helper))) {
            if (entity.getItem().is(item)) {
                total += entity.getItem().getCount();
            }
        }
        return total;
    }

    private static void discardGround(GameTestHelper helper) {
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, WorkshopLedgerGameTests.area(helper))) {
            entity.discard();
        }
    }

    private static void giveToPlayer(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        player.getInventory().add(stack);
        if (!stack.isEmpty()) {
            player.drop(stack, false);
        }
    }

    /**
     * Moves coal from the fuel chest, and if that has none, from the player, into the furnace's fuel slot if it is empty.
     */
    private static void fuelFurnace(GameTestHelper helper, BlockPos fuelRel, BlockPos furnaceRel, ServerPlayer player) {
        ServerLevel level = helper.getLevel();
        if (!(level.getBlockEntity(helper.absolutePos(furnaceRel)) instanceof AbstractFurnaceBlockEntity furnace) || !furnace.getItem(1).isEmpty()) {
            return;
        }
        int left = 8;
        if (level.getBlockEntity(helper.absolutePos(fuelRel)) instanceof Container chest) {
            for (int slot = 0; slot < chest.getContainerSize() && left > 0; slot++) {
                if (chest.getItem(slot).is(Items.COAL)) {
                    ItemStack taken = chest.removeItem(slot, left);
                    left -= taken.getCount();
                }
            }
        }
        for (int slot = 0; slot < player.getInventory().getContainerSize() && left > 0; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(Items.COAL)) {
                int take = Math.min(left, stack.getCount());
                stack.shrink(take);
                left -= take;
            }
        }
        int moved = 8 - left;
        if (moved > 0) {
            furnace.setItem(1, new ItemStack(Items.COAL, moved));
        }
    }

    private static void unfuelFurnace(GameTestHelper helper, BlockPos furnaceRel, ServerPlayer player) {
        ServerLevel level = helper.getLevel();
        if (level.getBlockEntity(helper.absolutePos(furnaceRel)) instanceof AbstractFurnaceBlockEntity furnace && !furnace.getItem(1).isEmpty()) {
            giveToPlayer(player, furnace.removeItem(1, furnace.getItem(1).getCount()));
        }
    }

    private static void takeFurnaceSlot(GameTestHelper helper, BlockPos furnaceRel, int slot, ServerPlayer player) {
        ServerLevel level = helper.getLevel();
        if (level.getBlockEntity(helper.absolutePos(furnaceRel)) instanceof AbstractFurnaceBlockEntity furnace && !furnace.getItem(slot).isEmpty()) {
            giveToPlayer(player, furnace.removeItem(slot, Math.min(1, furnace.getItem(slot).getCount())));
        }
    }

    private static void checkWorkshop(GameTestHelper helper, long seed, List<GolemEntity> golems, List<ServerPlayer> players, UUID workshop,
                                      List<BlockPos> containers, List<BlockPos> machines, int sandAndGlass, int coalStart, List<String> history, int tick) {
        int sand = countEverywhere(helper, golems, players, containers, Items.SAND);
        int glass = countEverywhere(helper, golems, players, containers, Items.GLASS);
        int coal = countEverywhere(helper, golems, players, containers, Items.COAL);
        String details = "seed " + seed + " tick " + tick + ": " + sand + " sand, " + glass + " glass, " + coal + " coal of " + coalStart
                + "; history " + history + "; batches " + Workshops.of(helper.getLevel()).batchesOf(workshop) + "; machines "
                + machineDetails(helper, FURNACE_POS) + " / " + machineDetails(helper, SECOND_FURNACE_POS) + "; golems "
                + golemDetails(golems) + "; storage " + storageDetails(helper, containers);
        helper.assertTrue(sand + glass == sandAndGlass, "Sand and glass are conserved: " + details);
        helper.assertTrue(coal <= coalStart, "Coal only burns or moves: " + details);
        ServerLevel level = helper.getLevel();
        for (BlockPos machine : machines) {
            if (level.getBlockEntity(helper.absolutePos(machine)) instanceof AbstractFurnaceBlockEntity furnace) {
                helper.assertTrue(!furnace.getItem(0).is(Items.COAL) && !furnace.getItem(2).is(Items.COAL),
                        "Coal stays in the fuel slot: " + details);
            }
        }
        Optional<Workshop> current = Workshops.of(level).get(workshop);
        current.ifPresent(found -> helper.assertTrue(OrderAccounting.balanced(level, found),
                "The order accounting balances: " + details + "; orders " + found.orders()));
    }

    /**
     * A workshop order on one or two furnaces with random golems. Events clear batches, cancel and place the order again, break and replace a
     * furnace, take items out of a furnace, remove fuel for a while, kill and reconnect a golem, and save and load the batches.
     */
    public static void randomWorkshopRun(GameTestHelper helper, long seed) {
        Random random = new Random(seed);
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        discardGround(helper);
        ServerLevel level = helper.getLevel();
        int golemCount = 1 + random.nextInt(2);
        List<BlockPos> machines = random.nextBoolean() ? List.of(FURNACE_POS, SECOND_FURNACE_POS) : List.of(FURNACE_POS);
        int amount = 1 + random.nextInt(2);
        int sand = amount + 1 + random.nextInt(2);
        Optional<Integer> limit = randomLimit(random);
        MachineRecipe recipe = glassRecipe(limit);
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        List<GolemEntity> golems = new ArrayList<>();
        GolemEntity first = WorkshopNoFuelGameTests.golemWith(helper, GOLEM_POS, links, recipe);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, first);
        golems.add(first);
        for (int index = 1; index < golemCount; index++) {
            GolemEntity extra = CraftingGameTests.craftingGolem(helper, new BlockPos(1, 2, 0), links,
                    WorkshopMachineFlowGameTests.tablet(helper, recipe));
            extra.setOwnerUUID(player.getUUID());
            golems.add(extra);
        }
        Workshop workshop = WorkshopNoFuelGameTests.board(helper, player, golems, machines.toArray(BlockPos[]::new));
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.SAND, sand));
        StorageGameTests.chest(helper, FUEL_POS, new ItemStack(Items.COAL, FUEL_COAL));
        for (BlockPos machine : machines) {
            if (random.nextBoolean()) {
                fuelFurnace(helper, FUEL_POS, machine, player);
            }
        }
        List<BlockPos> containers = new ArrayList<>(List.of(CHEST_POS, FUEL_POS, FURNACE_POS, SECOND_FURNACE_POS));
        int sandStart = countEverywhere(helper, golems, List.of(player), containers, Items.SAND);
        int glassStart = countEverywhere(helper, golems, List.of(player), containers, Items.GLASS);
        int sandAndGlass = sandStart + glassStart;
        int coalStart = countEverywhere(helper, golems, List.of(player), containers, Items.COAL);
        List<String> history = new ArrayList<>();
        history.add(golemCount + " golems, " + machines.size() + " furnaces, order " + amount + " glass from " + sand + " sand, limit " + limit);

        Order[] order = {WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), amount, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow()};
        List<Integer> kinds = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5, 6));
        Collections.shuffle(kinds, random);
        if (random.nextBoolean()) {
            kinds.add(random.nextInt(7));
        }
        for (int kind : kinds) {
            long tick = 50 + random.nextInt(400);
            int golemIndex = random.nextInt(golems.size());
            BlockPos machine = machines.get(random.nextInt(machines.size()));
            int slot = random.nextInt(3);
            int orderAmount = order[0].amount();
            long eventSeed = random.nextLong();
            helper.runAfterDelay(tick, () -> workshopDisturb(helper, eventSeed, tick, kind, golemIndex, machine, slot, order, orderAmount,
                    golems, player, workshop.id(), links, recipe, history));
        }
        for (int tick = 1; tick < END - 1; tick++) {
            int at = tick;
            helper.runAfterDelay(tick, () -> checkWorkshop(helper, seed, golems, List.of(player), workshop.id(), containers, machines, sandAndGlass, coalStart,
                    history, at));
        }
        List<BlockPos> allFurnaces = List.of(FURNACE_POS, SECOND_FURNACE_POS);
        helper.runAfterDelay(SETTLE, () -> {
            history.add("settle: fuel the furnaces");
            for (BlockPos machine : allFurnaces) {
                if (level.getBlockEntity(helper.absolutePos(machine)) instanceof AbstractFurnaceBlockEntity) {
                    fuelFurnace(helper, FUEL_POS, machine, player);
                }
            }
            // A furnace broken by a late event still comes back before the settle fuel
            for (BlockPos machine : machines) {
                if (helper.getLevel().getBlockState(helper.absolutePos(machine)).isAir()) {
                    helper.setBlock(machine, Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
                    fuelFurnace(helper, FUEL_POS, machine, player);
                }
            }
        });
        helper.runAfterDelay(END - 1, () -> {
            checkWorkshop(helper, seed, golems, List.of(player), workshop.id(), containers, machines, sandAndGlass, coalStart, history, END - 1);
            Workshop current = Workshops.of(level).get(workshop.id()).orElseThrow();
            Order open = current.order(order[0].id()).orElse(null);
            OrderAccounting.State state = open == null ? null : OrderAccounting.stateOf(level, current, open);
            helper.assertTrue(open == null || open.finished() || state == OrderAccounting.State.WAITING_INGREDIENTS,
                    "Seed " + seed + ": no order waits for a machine or a golem after the settle, it is " + open + " with state " + state
                            + "; history " + history + "; batches " + Workshops.of(level).batchesOf(workshop.id()) + "; sand chest "
                            + countInContainers(helper, containers, Items.SAND) + " glass chest " + countInContainers(helper, containers, Items.GLASS)
                            + "; furnace " + WorkshopMachineRunGameTests.furnaceOrNull(helper) + "; machines " + machineDetails(helper, FURNACE_POS)
                            + " / " + machineDetails(helper, SECOND_FURNACE_POS) + "; storage " + storageDetails(helper, containers) + "; members "
                            + current.members() + "; golems " + golemDetails(golems) + " " + golems.stream().map(golem -> golem.getUUID()
                                    + " inLevel=" + (level.getEntity(golem.getUUID()) != null) + " workshop=" + golem.workshop()).toList());
            helper.succeed();
        });
    }

    private static void workshopDisturb(GameTestHelper helper, long eventSeed, long tick, int kind, int golemIndex, BlockPos machineRel, int slot,
                                        Order[] order, int orderAmount, List<GolemEntity> golems, ServerPlayer player, UUID workshop, List<ContainerLink> links,
                                        MachineRecipe recipe, List<String> history) {
        ServerLevel level = helper.getLevel();
        BlockPos absMachine = helper.absolutePos(machineRel);
        GlobalPos key = GlobalPos.of(level.dimension(), absMachine);
        Random after = new Random(eventSeed);
        GolemEntity golem = golems.get(golemIndex);
        switch (kind) {
            case 0 -> {
                if (Workshops.of(level).batchAt(key).filter(batch -> batch.workshop().equals(workshop)).isPresent()) {
                    history.add(tick + " clear " + machineRel);
                    MachineBatches.clear(level, absMachine, player);
                }
            }
            case 1 -> {
                history.add(tick + " cancel and order " + orderAmount + " again");
                Workshop current = Workshops.of(level).get(workshop).orElse(null);
                if (current != null && current.order(order[0].id()).isPresent()) {
                    WorkshopOrders.cancel(level, workshop, order[0].id());
                }
                helper.runAfterDelay(20, () -> {
                    if (Workshops.of(level).get(workshop).isEmpty()) {
                        return;
                    }
                    WorkshopOrders.Placement placed = WorkshopOrders.place(level, workshop, new ItemStack(Items.GLASS), orderAmount, Optional.empty(),
                            Optional.of(player.getUUID()));
                    if (placed.result() == WorkshopOrders.PlaceResult.PLACED) {
                        order[0] = placed.order().orElseThrow();
                    }
                });
            }
            case 2 -> {
                if (!level.getBlockState(absMachine).is(Blocks.FURNACE)) {
                    return;
                }
                history.add(tick + " break furnace " + machineRel);
                helper.destroyBlock(machineRel);
                helper.runAfterDelay(60, () -> {
                    if (level.getBlockState(absMachine).isAir()) {
                        helper.setBlock(machineRel, Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
                    }
                });
            }
            case 3 -> {
                history.add(tick + " player takes slot " + slot + " of " + machineRel);
                takeFurnaceSlot(helper, machineRel, slot, player);
            }
            case 4 -> {
                history.add(tick + " unfuel " + machineRel + " for a while");
                unfuelFurnace(helper, machineRel, player);
                long refuelAt = 80 + after.nextInt(150);
                helper.runAfterDelay(refuelAt, () -> fuelFurnace(helper, FUEL_POS, machineRel, player));
            }
            case 5 -> {
                if (golem.isRemoved() || !golem.isAlive()) {
                    return;
                }
                history.add(tick + " kill golem " + golemIndex);
                golem.hurtServer(level, level.damageSources().generic(), Float.MAX_VALUE);
                golem.getPouch().stacks().forEach(stack -> level.addFreshEntity(new ItemEntity(level, golem.getX(), golem.getY(), golem.getZ(), stack.copy())));
                golem.getPouch().clear();
                helper.runAfterDelay(40, () -> {
                    if (!golems.get(golemIndex).isAlive() && golems.get(golemIndex).isRemoved()) {
                        GolemEntity replacement = CraftingGameTests.craftingGolem(helper, new BlockPos(golemIndex, 2, 6), links,
                                WorkshopMachineFlowGameTests.tablet(helper, recipe));
                        replacement.setOwnerUUID(player.getUUID());
                        if (WorkshopLinkGameTests.connectForTest(player, level, helper.absolutePos(BOARD_POS), replacement)
                                == WorkshopBoards.ConnectResult.CONNECTED) {
                            golems.set(golemIndex, replacement);
                        }
                    }
                });
            }
            default -> {
                history.add(tick + " save and load");
                Tag saved = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, Workshops.of(level)).getOrThrow();
                Workshops back = Workshops.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
                back.batchesOf(workshop).forEach(Workshops.of(level)::putBatch);
            }
        }
    }

    private static void checkLone(GameTestHelper helper, long seed, GolemEntity golem, ServerPlayer player, List<BlockPos> containers, int ironTotal,
                                  int coalStart, List<String> history, int tick) {
        int raw = countEverywhere(helper, List.of(golem), List.of(player), containers, Items.RAW_IRON);
        int ingot = countEverywhere(helper, List.of(golem), List.of(player), containers, Items.IRON_INGOT);
        int coal = countEverywhere(helper, List.of(golem), List.of(player), containers, Items.COAL);
        String details = "seed " + seed + " tick " + tick + ": " + raw + " raw iron, " + ingot + " iron ingots, " + coal + " coal of " + coalStart
                + "; history " + history + "; ownBatch " + golem.getOwnBatch() + "; run " + golem.getCraftRun() + "; amount " + golem.getCraftAmount()
                + "; machine " + machineDetails(helper, LONE_FURNACE_POS) + "; golems " + golemDetails(List.of(golem)) + "; storage "
                + storageDetails(helper, containers);
        helper.assertTrue(raw + ingot == ironTotal, "Raw iron and iron ingots are conserved: " + details);
        helper.assertTrue(coal <= coalStart, "Coal only burns or moves: " + details);
        if (helper.getLevel().getBlockEntity(helper.absolutePos(LONE_FURNACE_POS)) instanceof AbstractFurnaceBlockEntity furnace) {
            helper.assertTrue(!furnace.getItem(0).is(Items.COAL) && !furnace.getItem(2).is(Items.COAL), "Coal stays in the fuel slot: " + details);
            helper.assertTrue(!furnace.getItem(1).is(Items.RAW_IRON) && !furnace.getItem(1).is(Items.IRON_INGOT),
                    "Iron stays out of the fuel slot: " + details);
        }
    }

    /**
     * A lone golem self-crafting an iron target with random fuel removal, unlink and relink, amount zero and back, item taking from the furnace, and
     * a time limit. Raw iron and iron ingots are conserved at every tick, fuel never grows, and after the settle the golem keeps a valid state.
     */
    public static void randomLoneRun(GameTestHelper helper, long seed) {
        Random random = new Random(seed);
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        discardGround(helper);
        ServerLevel level = helper.getLevel();
        int target = 1 + random.nextInt(3);
        int raw = 4 + random.nextInt(3);
        Optional<Integer> limit = randomLimit(random);
        MachineRecipe recipe = ironRecipe(limit);
        ItemStack tablet = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        helper.assertTrue(RecipeTabletItem.writeMachine(tablet, recipe), "The iron tablet is written");
        StorageGameTests.chest(helper, LONE_SUPPLY_POS, new ItemStack(Items.RAW_IRON, raw));
        StorageGameTests.chest(helper, LONE_DEPOSIT_POS);
        StorageGameTests.chest(helper, LONE_FUEL_POS, new ItemStack(Items.COAL, FUEL_COAL));
        WorkshopMachineGameTests.placeFurnace(helper, LONE_FURNACE_POS);
        List<ContainerLink> links = List.of(
                CraftingGameTests.link(helper, LONE_SUPPLY_POS, ContainerRole.SUPPLY),
                CraftingGameTests.link(helper, LONE_DEPOSIT_POS, ContainerRole.DEPOSIT));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, LONE_GOLEM_POS, links, tablet);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        BlockPos absFurnace = helper.absolutePos(LONE_FURNACE_POS);
        golem.setWorkstation(absFurnace);
        if (random.nextBoolean()) {
            fuelFurnace(helper, LONE_FUEL_POS, LONE_FURNACE_POS, player);
        }
        List<BlockPos> containers = List.of(LONE_SUPPLY_POS, LONE_DEPOSIT_POS, LONE_FUEL_POS, LONE_FURNACE_POS);
        int ironTotal = countEverywhere(helper, List.of(golem), List.of(player), containers, Items.RAW_IRON)
                + countEverywhere(helper, List.of(golem), List.of(player), containers, Items.IRON_INGOT);
        int coalStart = countEverywhere(helper, List.of(golem), List.of(player), containers, Items.COAL);
        List<String> history = new ArrayList<>();
        history.add("lone golem, target " + target + ", " + raw + " raw iron, limit " + limit);
        helper.assertTrue(MessageSetCraftTarget.apply(golem, target, false), "The lone target " + target + " is accepted");

        List<Integer> kinds = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5));
        Collections.shuffle(kinds, random);
        if (random.nextBoolean()) {
            kinds.add(random.nextInt(6));
        }
        for (int kind : kinds) {
            long tick = 40 + random.nextInt(380);
            int slot = random.nextInt(3);
            long eventSeed = random.nextLong();
            helper.runAfterDelay(tick, () -> loneDisturb(helper, eventSeed, tick, kind, slot, golem, player, absFurnace, history));
        }
        checkLoneEveryTick(helper, seed, golem, player, containers, ironTotal, coalStart, history);
        helper.runAfterDelay(SETTLE, () -> {
            history.add("settle: relink, fuel and give a target");
            if (level.getBlockState(absFurnace).is(Blocks.FURNACE)) {
                golem.setWorkstation(absFurnace);
            }
            fuelFurnace(helper, LONE_FUEL_POS, LONE_FURNACE_POS, player);
            if (!golem.hasSelfCraftTarget()) {
                MessageSetCraftTarget.apply(golem, 1, false);
            }
        });
        helper.runAfterDelay(END - 1, () -> {
            checkLone(helper, seed, golem, player, containers, ironTotal, coalStart, history, END - 1);
            helper.assertTrue(golem.getCraftAmount() == 0 || golem.hasSelfCraftTarget(), "The lone golem keeps a valid target or finished: "
                    + golem.getCraftAmount() + "; history " + history + "; machine " + machineDetails(helper, LONE_FURNACE_POS) + "; golems "
                    + golemDetails(List.of(golem)) + "; storage " + storageDetails(helper, containers));
            helper.succeed();
        });
    }

    private static void checkLoneEveryTick(GameTestHelper helper, long seed, GolemEntity golem, ServerPlayer player, List<BlockPos> containers, int ironTotal,
                                           int coalStart, List<String> history) {
        for (int tick = 1; tick < END - 1; tick++) {
            int at = tick;
            helper.runAfterDelay(tick, () -> checkLone(helper, seed, golem, player, containers, ironTotal, coalStart, history, at));
        }
    }

    private static void loneDisturb(GameTestHelper helper, long eventSeed, long tick, int kind, int slot, GolemEntity golem, ServerPlayer player,
                                    BlockPos absFurnace, List<String> history) {
        ServerLevel level = helper.getLevel();
        Random after = new Random(eventSeed);
        switch (kind) {
            case 0 -> {
                history.add(tick + " unfuel for a while");
                unfuelFurnace(helper, LONE_FURNACE_POS, player);
                long refuelAt = 80 + after.nextInt(150);
                helper.runAfterDelay(refuelAt, () -> fuelFurnace(helper, LONE_FUEL_POS, LONE_FURNACE_POS, player));
            }
            case 1 -> {
                history.add(tick + " unlink and relink");
                golem.setWorkstation(null);
                long relinkAt = 20 + after.nextInt(120);
                helper.runAfterDelay(relinkAt, () -> {
                    if (level.getBlockState(absFurnace).is(Blocks.FURNACE)) {
                        golem.setWorkstation(absFurnace);
                    }
                });
            }
            case 2 -> {
                history.add(tick + " amount 0 and back");
                MessageSetCraftTarget.apply(golem, 0, false);
                long backAt = 20 + after.nextInt(80);
                int amount = 1 + after.nextInt(3);
                helper.runAfterDelay(backAt, () -> MessageSetCraftTarget.apply(golem, amount, false));
            }
            case 3 -> {
                history.add(tick + " player takes slot " + slot);
                takeFurnaceSlot(helper, LONE_FURNACE_POS, slot, player);
            }
            case 4 -> {
                history.add(tick + " fuel the furnace");
                fuelFurnace(helper, LONE_FUEL_POS, LONE_FURNACE_POS, player);
            }
            default -> {
                history.add(tick + " save and load the golem batch");
                if (golem.getOwnBatch() != null) {
                    Tag saved = MachineBatch.CODEC.encodeStart(NbtOps.INSTANCE, golem.getOwnBatch()).getOrThrow();
                    golem.setOwnBatch(MachineBatch.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
                }
            }
        }
    }
}
