// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemMode;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.MachineRun;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlockEntity;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

/**
 * Productions with machine steps: furnaces, a blast furnace and a smoker, fed by the golems with fuel from the storage. The ledger of the production holds
 * on every tick until something is done to a machine or an order by force, and from then on the items are counted: what went in is there, as the raw
 * item or as what was made of it. The fuel is counted apart: it only ever burns, and never goes into a silo.
 */
public final class ProductionMachineGameTests {

    static final int END = 3500;

    private static final BlockPos BOARD = new BlockPos(4, 2, 0);
    private static final BlockPos RAW = new BlockPos(2, 2, 0);
    private static final BlockPos TARGET = ProductionHandoverGameTests.CATCH_ALL_REL;
    private static final BlockPos FUEL = new BlockPos(2, 2, 4);
    private static final BlockPos FURNACE_ONE = new BlockPos(4, 2, 4);
    private static final BlockPos FURNACE_TWO = new BlockPos(6, 2, 4);
    private static final int COAL = 16;
    /** The seeds of the random runs, one gametest each. */
    public static final int RUNS = 10;
    /** The states that say an order still makes progress or waits for a machine: at the end of a random run they are a stall. */
    private static final Set<OrderAccounting.State> STALLS = Set.of(OrderAccounting.State.QUEUED, OrderAccounting.State.IN_PROGRESS,
            OrderAccounting.State.CRAFTING, OrderAccounting.State.COLLECTING, OrderAccounting.State.RETURNING, OrderAccounting.State.PROCESSING,
            OrderAccounting.State.WAITING_MACHINE, OrderAccounting.State.WAITING_FUEL);

    private ProductionMachineGameTests() {
    }

    /**
     * An iron pickaxe from raw iron and a log, three steps deep: the ingots are smelted, the planks and sticks crafted, and the pickaxe is crafted from
     * both.
     */
    public static void pickaxeFromRawIronAndLogs(GameTestHelper helper) {
        List<ItemStack> tablets = List.of(
                smelt(helper, "furnace", Items.RAW_IRON, Items.IRON_INGOT),
                CraftingGameTests.tablet(helper, Items.OAK_PLANKS, null, null, Items.OAK_PLANKS, null, null, null, null, null),
                CraftingGameTests.tablet(helper, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, null, Items.STICK, null, null, Items.STICK, null));
        Scene scene = build(helper, 3, tablets, Blocks.FURNACE, List.of(FURNACE_ONE), true,
                new ItemStack(Items.RAW_IRON, 3), new ItemStack(Items.OAK_LOG, 1));
        Productions.depthFor(scene.workshop(), 3);
        Order order = scene.order(Items.IRON_PICKAXE, 1);
        scene.start(order, List.of(Items.RAW_IRON, Items.OAK_LOG), () -> true);
        scene.finish(order, () -> scene.delivered(order, Items.IRON_PICKAXE, 1));
    }

    /**
     * The last step is a smelting, and so is the one before: no step is crafted, so no work mat is needed. The results go from the machine to the
     * order's chest.
     */
    public static void finalStepSmelts(GameTestHelper helper) {
        Scene scene = build(helper, 2, smoothStoneTablets(helper), Blocks.FURNACE, List.of(FURNACE_ONE), true, new ItemStack(Items.COBBLESTONE, 2));
        Workshops.of(scene.level()).update(scene.workshop(), workshop -> workshop.withParts(
                workshop.parts().stream().filter(part -> part.kind() != PartKind.MAT).toList()));
        Order order = scene.order(Items.SMOOTH_STONE, 2);
        scene.start(order, List.of(Items.COBBLESTONE), () -> true);
        scene.finish(order, () -> scene.delivered(order, Items.SMOOTH_STONE, 2));
    }

    /**
     * Nine raw iron and two furnaces: the smelting is shared between them, and both run at once.
     */
    public static void twoFurnacesInParallel(GameTestHelper helper) {
        List<ItemStack> tablets = List.of(
                smelt(helper, "furnace", Items.RAW_IRON, Items.IRON_INGOT),
                CraftingGameTests.tablet(helper, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT,
                        Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT));
        Scene scene = build(helper, 3, tablets, Blocks.FURNACE, List.of(FURNACE_ONE, FURNACE_TWO), true, new ItemStack(Items.RAW_IRON, 9));
        Order order = scene.order(Items.IRON_BLOCK, 1);
        scene.start(order, List.of(Items.RAW_IRON), () -> true);
        int[] together = {0};
        for (int tick = 1; tick < END - 1; tick++) {
            helper.runAfterDelay(tick, () -> together[0] = Math.max(together[0], scene.running(order).size()));
        }
        scene.finish(order, () -> {
            helper.assertTrue(together[0] == 2, "Both furnaces run at once, at most " + together[0] + " did");
            scene.delivered(order, Items.IRON_BLOCK, 1);
        });
    }

    /**
     * Dried kelp in a smoker, then pressed into a block at the mat.
     */
    public static void smokerStep(GameTestHelper helper) {
        List<ItemStack> tablets = List.of(
                smelt(helper, "smoker", Items.KELP, Items.DRIED_KELP),
                CraftingGameTests.tablet(helper, Items.DRIED_KELP, Items.DRIED_KELP, Items.DRIED_KELP, Items.DRIED_KELP, Items.DRIED_KELP,
                        Items.DRIED_KELP, Items.DRIED_KELP, Items.DRIED_KELP, Items.DRIED_KELP));
        Scene scene = build(helper, 2, tablets, Blocks.SMOKER, List.of(FURNACE_ONE), true, new ItemStack(Items.KELP, 9));
        Order order = scene.order(Items.DRIED_KELP_BLOCK, 1);
        scene.start(order, List.of(Items.KELP), () -> true);
        scene.finish(order, () -> scene.delivered(order, Items.DRIED_KELP_BLOCK, 1));
    }

    /**
     * Raw iron in a blast furnace, then a bucket of the ingots.
     */
    public static void blastFurnaceStep(GameTestHelper helper) {
        List<ItemStack> tablets = List.of(smelt(helper, "blast_furnace", Items.RAW_IRON, Items.IRON_INGOT), bucketTablet(helper));
        Scene scene = build(helper, 2, tablets, Blocks.BLAST_FURNACE, List.of(FURNACE_ONE), true, new ItemStack(Items.RAW_IRON, 3));
        Order order = scene.order(Items.BUCKET, 1);
        scene.start(order, List.of(Items.RAW_IRON), () -> true);
        scene.finish(order, () -> scene.delivered(order, Items.BUCKET, 1));
    }

    /**
     * An order whose machine is not marked starts no production, and the board says that there is no machine, as for a single-step order. Once the
     * furnace is marked, the golems start the production on their own.
     */
    public static void noFurnaceThenOneMarked(GameTestHelper helper) {
        Scene scene = build(helper, 2, smoothStoneTablets(helper), Blocks.FURNACE, List.of(FURNACE_ONE), false, new ItemStack(Items.COBBLESTONE, 1));
        Order order = scene.order(Items.SMOOTH_STONE, 1);
        scene.watch(order, List.of(Items.COBBLESTONE), () -> true);
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "No production starts without a furnace");
            Workshop workshop = scene.get();
            OrderAccounting.State state = OrderAccounting.stateOf(scene.level(), workshop, workshop.order(order.id()).orElseThrow());
            helper.assertTrue(state == OrderAccounting.State.NO_MACHINE, "No machine is marked, got " + state);
            scene.mark(FURNACE_ONE);
        });
        scene.finish(order, () -> scene.delivered(order, Items.SMOOTH_STONE, 1));
    }

    /**
     * The last step is crafted, and only the one before needs a machine: without one the board still says that there is no machine, and not that the
     * ingots are missing.
     */
    public static void noFurnaceForAnInnerStep(GameTestHelper helper) {
        Scene scene = build(helper, 2, ironBucketTablets(helper), Blocks.FURNACE, List.of(FURNACE_ONE), false, new ItemStack(Items.RAW_IRON, 3));
        Order order = scene.order(Items.BUCKET, 1);
        scene.watch(order, List.of(Items.RAW_IRON), () -> true);
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(Productions.of(scene.level(), order.id()).isEmpty(), "No production starts without a furnace");
            Workshop workshop = scene.get();
            OrderAccounting.State state = OrderAccounting.stateOf(scene.level(), workshop, workshop.order(order.id()).orElseThrow());
            helper.assertTrue(state == OrderAccounting.State.NO_MACHINE, "No machine is marked, got " + state);
            scene.mark(FURNACE_ONE);
        });
        scene.finish(order, () -> scene.delivered(order, Items.BUCKET, 1));
    }

    /**
     * The furnace is broken while it smelts: the production ends, and every item is still there, as raw iron or as an ingot.
     */
    public static void furnaceBrokenWhileSmelting(GameTestHelper helper) {
        Scene scene = build(helper, 2, ironBucketTablets(helper), Blocks.FURNACE, List.of(FURNACE_ONE), true, new ItemStack(Items.RAW_IRON, 3));
        Order order = scene.order(Items.BUCKET, 1);
        boolean[] broken = {false};
        scene.start(order, List.of(Items.RAW_IRON), () -> !broken[0]);
        scene.once(() -> scene.running(order).size() > 0 && scene.furnace(FURNACE_ONE).getItem(2).getCount() > 0, () -> {
            broken[0] = true;
            helper.setBlock(FURNACE_ONE, Blocks.AIR);
        });
        scene.conserved(3, () -> broken[0], () -> scene.count(Items.RAW_IRON) + scene.count(Items.IRON_INGOT) + 3 * scene.count(Items.BUCKET));
        scene.finish(order, () -> {
            helper.assertTrue(broken[0], "The furnace was broken");
            scene.ended(order);
            helper.assertTrue(Workshops.of(scene.level()).batchesOf(scene.workshop()).isEmpty(), "The broken furnace's batch is gone");
        });
    }

    /**
     * A player takes the first stone out of the furnace, which smelts three: the production ends and what the furnace still smelts is collected to
     * storage. The order stays, so the golems go on with the two stone as they do without a production, and it is not completed.
     */
    public static void playerTakesTheResult(GameTestHelper helper) {
        Scene scene = build(helper, 2, smoothStoneTablets(helper), Blocks.FURNACE, List.of(FURNACE_ONE), true, new ItemStack(Items.COBBLESTONE, 3));
        Order order = scene.order(Items.SMOOTH_STONE, 3);
        boolean[] taken = {false};
        boolean[] ended = {false};
        scene.start(order, List.of(Items.COBBLESTONE), () -> !taken[0]);
        scene.once(() -> scene.running(order).size() > 0 && scene.furnace(FURNACE_ONE).getItem(2).getCount() > 0, () -> {
            taken[0] = true;
            scene.scene.players().getFirst().getInventory().add(scene.furnace(FURNACE_ONE).removeItem(2, 1));
            helper.runAfterDelay(40, () -> {
                Optional<Production> production = Productions.of(scene.level(), order.id());
                helper.assertTrue(production.map(found -> found.stage() == Production.Stage.RETURNING).orElse(true),
                        "The production ends after the player took the result, got " + production);
                ended[0] = true;
            });
        });
        scene.conserved(3, () -> taken[0], () -> scene.stone());
        scene.finish(order, () -> {
            helper.assertTrue(ended[0], "The player took a result");
            scene.ended(order);
            int stored = scene.stored(Items.COBBLESTONE) + scene.stored(Items.STONE) + scene.stored(Items.SMOOTH_STONE);
            helper.assertTrue(stored == 2, "The rest is in the storage, got " + stored);
            helper.assertTrue(scene.get().order(order.id()).map(open -> open.remaining() > 0).orElse(false), "The order is still open");
            helper.assertTrue(Workshops.of(scene.level()).batchesOf(scene.workshop()).isEmpty(), "The batch is collected");
        });
    }

    /**
     * The order is cancelled while the furnace smelts three stone: the production ends, and the stone goes to storage as the furnace makes it.
     */
    public static void cancelWhileSmelting(GameTestHelper helper) {
        Scene scene = build(helper, 2, smoothStoneTablets(helper), Blocks.FURNACE, List.of(FURNACE_ONE), true, new ItemStack(Items.COBBLESTONE, 3));
        Order order = scene.order(Items.SMOOTH_STONE, 3);
        boolean[] cancelled = {false};
        scene.start(order, List.of(Items.COBBLESTONE), () -> !cancelled[0]);
        scene.once(() -> scene.running(order).size() > 0, () -> {
            cancelled[0] = true;
            WorkshopOrders.cancel(scene.level(), scene.workshop(), order.id());
        });
        scene.conserved(3, () -> cancelled[0], () -> scene.stone());
        scene.finish(order, () -> {
            helper.assertTrue(cancelled[0], "The order was cancelled");
            scene.ended(order);
            helper.assertTrue(scene.stored(Items.STONE) == 3, "The three stone are in the storage, got " + scene.stored(Items.STONE));
            helper.assertTrue(Workshops.of(scene.level()).batchesOf(scene.workshop()).isEmpty(), "The batch is collected");
        });
    }
    /**
     * The workshops are saved and loaded while the furnace smelts, and the golems stop working until the furnace is done, with the workshop asleep. The
     * results finished meanwhile are collected afterwards, and the order gets its smooth stone.
     */
    public static void savedAndAsleepWhileSmelting(GameTestHelper helper) {
        Scene scene = build(helper, 2, smoothStoneTablets(helper), Blocks.FURNACE, List.of(FURNACE_ONE), true, new ItemStack(Items.COBBLESTONE, 3));
        Order order = scene.order(Items.SMOOTH_STONE, 3);
        scene.start(order, List.of(Items.COBBLESTONE), () -> true);
        boolean[] loaded = {false};
        scene.once(() -> scene.running(order).size() > 0, () -> {
            loaded[0] = true;
            ServerLevel level = scene.level();
            GlobalPos key = GlobalPos.of(level.dimension(), helper.absolutePos(FURNACE_ONE));
            Tag saved = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, Workshops.of(level)).getOrThrow();
            Workshops back = Workshops.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
            Production production = back.production(order.id()).orElseThrow();
            MachineBatch batch = back.batchAt(key).orElseThrow();
            helper.assertTrue(production.running().size() == 1 && production.running().equals(scene.running(order)),
                    "The run is saved, got " + production.running());
            helper.assertTrue(batch.purpose() instanceof CraftPurpose.ProductionStep step && step.order().equals(order.id()),
                    "The batch is saved for the step, got " + batch.purpose());
            Workshops.of(level).putProduction(production);
            Workshops.of(level).putBatch(batch);

            Optional<GlobalPos> board = Optional.of(GlobalPos.of(level.dimension(), helper.absolutePos(BOARD)));
            Workshops.of(level).update(scene.workshop(), workshop -> workshop.withBoard(
                    Optional.of(GlobalPos.of(level.dimension(), helper.absolutePos(new BlockPos(4000, 2, 4000))))));
            scene.scene.golems().forEach(golem -> golem.setMode(GolemMode.STAY));
            // Longer than the batch's time limit after the last result: the machine is done, not stuck
            helper.runAfterDelay(1800, () -> {
                helper.assertTrue(scene.furnace(FURNACE_ONE).getItem(2).getCount() == 3 && scene.running(order).size() == 1,
                        "The results wait in the furnace, got " + scene.furnace(FURNACE_ONE).getItem(2) + " and " + scene.running(order));
                Workshops.of(level).update(scene.workshop(), workshop -> workshop.withBoard(board));
                scene.scene.golems().forEach(golem -> golem.setMode(GolemMode.WORK));
            });
        });
        scene.finish(order, () -> {
            helper.assertTrue(loaded[0], "The workshops were saved and loaded");
            scene.delivered(order, Items.SMOOTH_STONE, 3);
        });
    }

    /**
     * A random run of one seed: smooth stone from cobblestone, two machine steps, with one to three golems and one or two furnaces. Golems are killed,
     * furnaces and the silo broken and placed again, a player takes from a furnace, the order is cancelled and placed again, the workshops are saved
     * and loaded and the golems stop for a while. On every tick each cobblestone is still there, as itself, as stone or as smooth stone; at the end
     * nothing is stuck.
     */
    public static void randomRun(GameTestHelper helper, long seed) {
        Random random = new Random(seed);
        int golems = 1 + random.nextInt(3);
        List<BlockPos> machines = random.nextBoolean() ? List.of(FURNACE_ONE, FURNACE_TWO) : List.of(FURNACE_ONE);
        int amount = 1 + random.nextInt(3);
        int cobblestone = amount + random.nextInt(4);
        Scene scene = build(helper, golems, smoothStoneTablets(helper), Blocks.FURNACE, machines, true,
                new ItemStack(Items.COBBLESTONE, cobblestone));
        Order[] order = {scene.order(Items.SMOOTH_STONE, amount)};
        Workshops.of(scene.level()).update(scene.workshop(), workshop -> workshop.withOrders(List.of(order[0])));
        List<String> history = new ArrayList<>();
        history.add(golems + " golems, " + machines.size() + " furnaces, " + amount + " ordered of " + cobblestone);

        int events = 3 + random.nextInt(4);
        for (int event = 0; event < events; event++) {
            long tick = 40 + random.nextInt(1200);
            int kind = random.nextInt(7);
            int golem = random.nextInt(golems);
            BlockPos machine = machines.get(random.nextInt(machines.size()));
            int slot = random.nextBoolean() ? 0 : 2;
            helper.runAfterDelay(tick, () -> disturb(scene, order, history, tick, kind, golem, machine, slot));
        }

        int[] coal = {COAL};
        for (int tick = 1; tick < END - 1; tick++) {
            int at = tick;
            helper.runAfterDelay(tick, () -> {
                int stone = scene.stone();
                int fuel = scene.count(Items.COAL);
                helper.assertTrue(stone == cobblestone && fuel <= coal[0], "Seed " + seed + " at " + at + ": " + stone + " of " + cobblestone
                        + " stone, " + fuel + " coal after " + coal[0] + "; " + history);
                coal[0] = fuel;
            });
        }

        scene.finish(order[0], () -> {
            Workshop workshop = scene.get();
            Optional<Production> production = Productions.of(scene.level(), order[0].id());
            helper.assertTrue(production.map(found -> found.stage() != Production.Stage.RETURNING).orElse(true), "Seed " + seed
                    + ": nothing still returns, got " + production + "; " + history);
            workshop.order(order[0].id()).filter(open -> !open.finished()).ifPresent(open -> {
                OrderAccounting.State state = OrderAccounting.stateOf(scene.level(), workshop, open);
                helper.assertTrue(!STALLS.contains(state), "Seed " + seed + ": the order is stuck as " + state + " with production " + production
                        + ", batches " + Workshops.of(scene.level()).batchesOf(scene.workshop()) + "; " + history);
            });
        });
    }

    private static void disturb(Scene scene, Order[] order, List<String> history, long tick, int kind, int index, BlockPos machine, int slot) {
        GameTestHelper helper = scene.helper();
        ServerLevel level = scene.level();
        List<GolemEntity> golems = scene.scene().golems();
        GolemEntity golem = golems.get(index);
        switch (kind) {
            case 0 -> {
                if (golem.isRemoved()) {
                    return;
                }
                history.add(tick + " kill golem " + index);
                golem.kill(level);
                golem.getPouch().stacks().forEach(stack -> level.addFreshEntity(
                        new ItemEntity(level, golem.getX(), golem.getY(), golem.getZ(), stack.copy())));
                golem.getPouch().clear();
                helper.runAfterDelay(40, () -> {
                    if (golems.get(index).isRemoved()) {
                        golems.set(index, scene.connectedGolem());
                    }
                });
            }
            case 1 -> {
                history.add(tick + " cancel and order again");
                int amount = order[0].amount();
                WorkshopOrders.cancel(level, scene.workshop(), order[0].id());
                helper.runAfterDelay(20, () -> {
                    order[0] = scene.order(Items.SMOOTH_STONE, amount);
                    Workshops.of(level).update(scene.workshop(), workshop -> workshop.withOrders(List.of(order[0])));
                });
            }
            case 2 -> {
                history.add(tick + " break a furnace");
                helper.setBlock(machine, Blocks.AIR);
                helper.runAfterDelay(60, () -> {
                    helper.setBlock(machine, Blocks.FURNACE.defaultBlockState()
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
                    if (scene.get().partAt(helper.absolutePos(machine)).isEmpty()) {
                        scene.mark(machine);
                    }
                });
            }
            case 3 -> {
                if (level.getBlockEntity(helper.absolutePos(machine)) instanceof AbstractFurnaceBlockEntity furnace
                        && !furnace.getItem(slot).isEmpty()) {
                    history.add(tick + " player takes " + furnace.getItem(slot));
                    scene.scene().players().getFirst().getInventory().add(furnace.removeItem(slot, 1));
                }
            }
            case 4 -> {
                history.add(tick + " save and load");
                Tag saved = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, Workshops.of(level)).getOrThrow();
                Workshops back = Workshops.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
                int productions = Workshops.of(level).productions().size();
                helper.assertTrue(back.productions().size() == productions, "All productions are saved, " + history);
                back.productions().stream().filter(found -> found.workshop().equals(scene.workshop()))
                        .forEach(Workshops.of(level)::putProduction);
                back.batchesOf(scene.workshop()).forEach(Workshops.of(level)::putBatch);
            }
            case 5 -> {
                if (!(level.getBlockEntity(scene.scene().silo()) instanceof SiloBlockEntity)) {
                    return;
                }
                history.add(tick + " break the silo");
                BlockPos silo = scene.scene().silo().subtract(helper.absolutePos(BlockPos.ZERO));
                helper.setBlock(silo, Blocks.AIR);
                helper.runAfterDelay(60, () -> {
                    WorkshopBuiltPartsGameTests.placeSilo(helper, silo);
                    if (scene.get().partAt(helper.absolutePos(silo)).isEmpty()) {
                        scene.link(helper.absolutePos(silo));
                    }
                });
            }
            default -> {
                history.add(tick + " the golems stop");
                golems.forEach(found -> found.setMode(GolemMode.STAY));
                helper.runAfterDelay(300, () -> golems.forEach(found -> found.setMode(GolemMode.WORK)));
            }
        }
    }

    /**
     * A golem loses its job while it works for a production: it holds no work any more, so no claim of its mat or machine is left behind.
     */
    public static void jobTakenWhileWorking(GameTestHelper helper) {
        Scene scene = build(helper, 1, smoothStoneTablets(helper), Blocks.FURNACE, List.of(FURNACE_ONE), true, new ItemStack(Items.COBBLESTONE, 1));
        Order order = scene.order(Items.SMOOTH_STONE, 1);
        boolean[] taken = {false};
        scene.start(order, List.of(Items.COBBLESTONE), () -> !taken[0]);
        GolemEntity golem = scene.scene.golems().getFirst();
        scene.once(() -> Productions.of(scene.level(), order.id()).flatMap(production -> production.workOf(golem.getUUID())).isPresent(), () -> {
            taken[0] = true;
            golem.takeJob();
            helper.assertTrue(Productions.of(scene.level(), order.id()).flatMap(production -> production.workOf(golem.getUUID())).isEmpty(),
                    "The golem holds no work, got " + Productions.of(scene.level(), order.id()));
        });
        scene.finish(order, () -> helper.assertTrue(taken[0], "The golem had a work"));
    }

    /**
     * A production whose silo is not loaded ends: it returns, as the silo may hold its items, and is not dropped.
     */
    public static void endWithUnloadedSilo(GameTestHelper helper) {
        Scene scene = build(helper, 1, smoothStoneTablets(helper), Blocks.FURNACE, List.of(FURNACE_ONE), true, new ItemStack(Items.COBBLESTONE, 1));
        Order order = scene.order(Items.SMOOTH_STONE, 1);
        scene.start(order, List.of(Items.COBBLESTONE), () -> true);
        Production started = Productions.of(scene.level(), order.id()).orElseThrow();
        BlockPos far = helper.absolutePos(new BlockPos(4000, 2, 4000));
        Workshops.of(scene.level()).putProduction(started.withStage(Production.Stage.CRAFTING).withSilos(List.of(far)));
        Productions.end(scene.level(), order.id());
        Optional<Production> ended = Productions.of(scene.level(), order.id());
        helper.assertTrue(ended.map(found -> found.stage() == Production.Stage.RETURNING).orElse(false),
                "The production returns, got " + ended);
        Workshops.of(scene.level()).removeProduction(order.id());
        Workshops.of(scene.level()).update(scene.workshop(), workshop -> workshop.withOrders(List.of()));
        helper.succeed();
    }

    private static ItemStack smelt(GameTestHelper helper, String machine, Item input, Item output) {
        ItemStack tablet = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        helper.assertTrue(RecipeTabletItem.writeMachine(tablet, new MachineRecipe(Identifier.fromNamespaceAndPath("minecraft", machine),
                List.of(new MachineRecipe.Input(new ItemStack(input), 1)), new ItemStack(output), Optional.empty(), Optional.empty())),
                "The machine recipe is written");
        return tablet;
    }

    static List<ItemStack> smoothStoneTablets(GameTestHelper helper) {
        return List.of(smelt(helper, "furnace", Items.COBBLESTONE, Items.STONE), smelt(helper, "furnace", Items.STONE, Items.SMOOTH_STONE));
    }

    private static ItemStack bucketTablet(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper, Items.IRON_INGOT, null, Items.IRON_INGOT, null, Items.IRON_INGOT, null, null, null, null);
    }

    private static List<ItemStack> ironBucketTablets(GameTestHelper helper) {
        return List.of(smelt(helper, "furnace", Items.RAW_IRON, Items.IRON_INGOT), bucketTablet(helper));
    }

    /**
     * The scene of {@link ProductionHandoverGameTests#build}, with the tablets on the shelf, a chest of raw items, a chest of coal, and the machines,
     * marked with a fuel target of coal.
     */
    static Scene build(GameTestHelper helper, int golems, List<ItemStack> tablets, Block machine, List<BlockPos> machines, boolean marked,
                               ItemStack... raw) {
        ServerLevel level = helper.getLevel();
        for (BlockPos pos : List.of(FURNACE_ONE, FURNACE_TWO)) {
            GlobalPos key = GlobalPos.of(level.dimension(), helper.absolutePos(pos));
            Workshops.of(level).removeBatch(key);
            MachineBatches.unreserve(key);
        }
        List<ProductionHandoverGameTests.Chest> chests = new ArrayList<>();
        chests.add(new ProductionHandoverGameTests.Chest(RAW, null, raw));
        chests.add(new ProductionHandoverGameTests.Chest(TARGET, null));
        chests.add(new ProductionHandoverGameTests.Chest(FUEL, null, new ItemStack(Items.COAL, COAL)));
        ProductionHandoverGameTests.Scene scene = ProductionHandoverGameTests.build(helper, golems, chests, List.of(tablets.getFirst()));
        for (ItemStack tablet : tablets) {
            helper.assertTrue(WorkshopRecipeGameTests.shelf(helper).addTablet(tablet), "The tablet goes on the shelf");
        }
        Productions.enableCraftingFor(scene.workshop());
        for (BlockPos pos : machines) {
            helper.setBlock(pos, machine.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        }
        Scene built = new Scene(helper, scene);
        if (marked) {
            machines.forEach(built::mark);
        }
        return built;
    }

    record Scene(GameTestHelper helper, ProductionHandoverGameTests.Scene scene) {

        ServerLevel level() {
            return this.scene.level();
        }

        UUID workshop() {
            return this.scene.workshop();
        }

        Workshop get() {
            return Workshops.of(this.level()).get(this.workshop()).orElseThrow();
        }

        Order order(Item item, int amount) {
            return new Order(UUID.randomUUID(), new ItemStack(item), amount, 0, Optional.empty(), Optional.empty(), 0L);
        }

        /** Links the part at the position to the workshop, through a golem that is there. */
        void link(BlockPos absolute) {
            GolemEntity golem = this.scene.golems().stream().filter(found -> !found.isRemoved()).findFirst().orElseThrow();
            this.helper.assertTrue(WorkshopBoards.togglePart(this.scene.players().getFirst(), this.level(), this.helper.absolutePos(BOARD), absolute,
                    golem) == WorkshopBoards.PartResult.LINKED, "The part links");
        }

        /** A new golem of the workshop, in place of a lost one. */
        GolemEntity connectedGolem() {
            List<ContainerLink> links = this.scene.chests().stream()
                    .map(pos -> new ContainerLink(pos, Direction.UP, pos.equals(this.helper.absolutePos(TARGET))
                            ? ContainerRole.CATCH_ALL : ContainerRole.SORTED))
                    .toList();
            GolemEntity golem = CraftingGameTests.craftingGolem(this.helper, new BlockPos(0, 2, 6), links,
                    ProductionStartGameTests.chestTablet(this.helper));
            golem.setOwnerUUID(this.scene.players().getFirst().getUUID());
            this.helper.assertTrue(WorkshopBoards.connect(this.scene.players().getFirst(), this.level(), this.helper.absolutePos(BOARD), golem)
                    == WorkshopBoards.ConnectResult.CONNECTED, "A golem connects");
            return golem;
        }

        /** Marks the furnace at the position as a machine of the workshop, with a fuel target of coal. */
        void mark(BlockPos rel) {
            BlockPos pos = this.helper.absolutePos(rel);
            this.link(pos);
            Optional<Machine.Fuel> fuel = Optional.of(new Machine.Fuel(BuiltInRegistries.ITEM.getKey(Items.COAL), 2));
            Workshops.of(this.level()).update(this.workshop(), workshop -> workshop.withParts(workshop.parts().stream()
                    .map(part -> part.pos().equals(pos) ? part.withMachine(part.machine().orElseThrow().withFuel(fuel)) : part)
                    .toList()));
        }

        /** Places the order, starts its production, and watches the ledger while {@code whole} holds. */
        void start(Order order, List<Item> raw, BooleanSupplier whole) {
            this.watch(order, raw, whole);
            Productions.Result result = Productions.tryStart(this.level(), this.get(), order);
            this.helper.assertTrue(result.start() == Productions.Start.STARTED, "The production starts, got " + result);
        }

        /**
         * Places the order, and checks on every tick: the ledger of the raw items while {@code whole} holds, and the fuel, which is never more than
         * before and never in a silo.
         */
        void watch(Order order, List<Item> raw, BooleanSupplier whole) {
            Workshops.of(this.level()).update(this.workshop(), workshop -> workshop.withOrders(List.of(order)));
            Map<Item, Integer> start = ProductionLedger.start(this.helper, this.scene.golems(), this.scene.players(), this.workshop(), raw);
            int[] coal = {COAL};
            for (int tick = 1; tick < END - 1; tick++) {
                this.helper.runAfterDelay(tick, () -> {
                    if (whole.getAsBoolean()) {
                        ProductionLedger.check(this.helper, this.workshop(), order.id(), this.scene.golems(), this.scene.players(), start);
                    }
                    int now = this.count(Items.COAL);
                    this.helper.assertTrue(now <= coal[0], "Fuel only burns: " + now + " coal now, " + coal[0] + " before");
                    coal[0] = now;
                    if (this.level().getBlockEntity(this.scene.silo()) instanceof SiloBlockEntity silo) {
                        this.helper.assertTrue(silo.count(new ItemStack(Items.COAL)) == 0, "No fuel goes into a silo");
                    }
                });
            }
        }

        /** Runs the action on the first tick on which the condition holds. */
        void once(BooleanSupplier when, Runnable action) {
            boolean[] done = {false};
            for (int tick = 1; tick < END - 1; tick++) {
                this.helper.runAfterDelay(tick, () -> {
                    if (!done[0] && when.getAsBoolean()) {
                        done[0] = true;
                        action.run();
                    }
                });
            }
        }

        /** The cobblestone everywhere, as itself, as stone or as smooth stone. */
        int stone() {
            return this.count(Items.COBBLESTONE) + this.count(Items.STONE) + this.count(Items.SMOOTH_STONE);
        }

        /** The items of the kind in the chests of the scene. */
        int stored(Item item) {
            return this.countIn(RAW, item) + this.countIn(FUEL, item) + this.countIn(TARGET, item);
        }

        /** From the tick {@code since} holds on, what {@code counted} counts everywhere is the total there was. */
        void conserved(int total, BooleanSupplier since, IntSupplier counted) {
            for (int tick = 1; tick < END - 1; tick++) {
                this.helper.runAfterDelay(tick, () -> {
                    if (since.getAsBoolean()) {
                        int now = counted.getAsInt();
                        this.helper.assertTrue(now == total, "All items are there: " + now + " of " + total);
                    }
                });
            }
        }

        /** The checks a tick before the end, and the end. */
        void finish(Order order, Runnable checks) {
            this.helper.runAfterDelay(END - 1, () -> {
                checks.run();
                Workshops.of(this.level()).removeProduction(order.id());
                Workshops.of(this.level()).update(this.workshop(), workshop -> workshop.withOrders(new ArrayList<>()));
                Set<BlockPos> machines = new HashSet<>(List.of(this.helper.absolutePos(FURNACE_ONE), this.helper.absolutePos(FURNACE_TWO)));
                for (BlockPos pos : machines) {
                    GlobalPos key = GlobalPos.of(this.level().dimension(), pos);
                    Workshops.of(this.level()).removeBatch(key);
                    MachineBatches.unreserve(key);
                }
                this.helper.succeed();
            });
        }

        /** The order's chest holds the items, the production is gone with its silo empty, and no batch is left. */
        void delivered(Order order, Item item, int amount) {
            this.helper.assertTrue(this.countIn(TARGET, item) == amount, "The order got " + amount + " " + item + ", the chest holds "
                    + this.countIn(TARGET, item) + ", production " + Productions.of(this.level(), order.id()) + ", batches "
                    + Workshops.of(this.level()).batchesOf(this.workshop()));
            this.ended(order);
            this.helper.assertTrue(Workshops.of(this.level()).batchesOf(this.workshop()).isEmpty(), "No batch is left");
        }

        void ended(Order order) {
            this.helper.assertTrue(Productions.of(this.level(), order.id()).isEmpty(), "The production is gone, got "
                    + Productions.of(this.level(), order.id()));
            if (this.level().getBlockEntity(this.scene.silo()) instanceof SiloBlockEntity silo) {
                this.helper.assertTrue(silo.used() == 0, "The silo is empty, it holds " + silo.used());
            }
        }

        List<MachineRun> running(Order order) {
            return Productions.of(this.level(), order.id()).map(Production::running).orElse(List.of());
        }

        AbstractFurnaceBlockEntity furnace(BlockPos rel) {
            return (AbstractFurnaceBlockEntity) this.level().getBlockEntity(this.helper.absolutePos(rel));
        }

        int count(Item item) {
            return ProductionLedger.worldCount(this.helper, this.scene.golems(), this.scene.players(), this.workshop(), item,
                    List.of(this.scene.silo()));
        }

        int countIn(BlockPos rel, Item item) {
            return this.level().getBlockEntity(this.helper.absolutePos(rel)) instanceof Container container ? container.countItem(item) : 0;
        }
    }
}
