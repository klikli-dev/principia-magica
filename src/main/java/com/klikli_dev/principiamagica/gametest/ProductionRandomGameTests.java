// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemMode;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Random runs of the production: one run per fixed seed, with one to four golems, one to three orders, one to three silos and desks and one to four
 * chests. Disturbances come at random ticks: a golem killed and placed again, a golem unloaded or picked up and placed again, a job taken and given back,
 * a player taking and returning stock, an order cancelled or placed again, a silo broken and placed again, the board asleep, a start by hand, and the saved
 * data encoded and decoded.
 * <p>
 * The ledger holds on every tick: the logs everywhere are the logs at the start. The record agrees with the silos, the golems and the claims on every
 * tick. Once the disturbances are over, the productions have settled: no production is returning, no silo keeps an owner without a production, no silo
 * holds items without an owner, no carry is left for a golem that is not there, and every collecting production names the items it waits for.
 * <p>
 * A failure names the seed and the last events, so a run can be replayed.
 */
public final class ProductionRandomGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** How many seeds run, one gametest each. */
    public static final int RUNS = 30;

    /** The seeds that also run with crafting: the same scenes, with the golems making their productions' steps. */
    public static final int CRAFT_RUNS = 12;

    /** The last tick a disturbance may begin on, and the ticks after it the disturbances' own ends take. */
    private static final int EVENTS_END = 900;
    /** The tick the run finishes on; the checks run on every tick before it. */
    static final int FINISH = 3600;
    /** How many ticks a silo may keep an owner without a production, or items without an owner, before it is a fault. */
    private static final int GRACE = 40;
    /** The order states that say an order still makes progress: at the end of a crafting run they are a stall, see {@link Run#settled}. */
    private static final Set<OrderAccounting.State> PROGRESSING = Set.of(OrderAccounting.State.QUEUED, OrderAccounting.State.IN_PROGRESS,
            OrderAccounting.State.CRAFTING, OrderAccounting.State.WAITING_MAT, OrderAccounting.State.COLLECTING, OrderAccounting.State.RETURNING);

    private static final BlockPos BOARD = new BlockPos(4, 2, 0);
    private static final BlockPos MAT = new BlockPos(8, 2, 2);
    private static final BlockPos FAR = new BlockPos(4000, 2, 4000);
    private static final BlockPos[] GOLEMS = {new BlockPos(0, 2, 0), new BlockPos(0, 2, 2), new BlockPos(0, 2, 4), new BlockPos(0, 2, 6)};
    private static final BlockPos[] CHESTS = {new BlockPos(2, 2, 0), new BlockPos(2, 2, 2), new BlockPos(2, 2, 4), new BlockPos(2, 2, 6)};
    private static final BlockPos[] SILOS = {new BlockPos(8, 2, 0), new BlockPos(4, 2, 4), new BlockPos(4, 2, 6)};
    private static final BlockPos[] DESKS = {new BlockPos(8, 2, 4), new BlockPos(8, 2, 6), new BlockPos(6, 2, 4)};

    private ProductionRandomGameTests() {
    }

    /**
     * Runs one seed: a scene from the seed, the disturbances at the seed's ticks, the ledger on every tick, and the settled checks at the end.
     */
    public static void run(GameTestHelper helper, long seed) {
        new Run(helper, seed, false).play();
    }

    /**
     * Runs one seed like {@link #run}, with the golems crafting the steps of their productions: each craft takes its inputs out of the silos, is made at
     * the mat and puts its results back.
     */
    public static void runCrafting(GameTestHelper helper, long seed) {
        new Run(helper, seed, true).play();
    }

    /**
     * A golem parked as an unloaded chunk parks it: its saved state, and the logs its pouch held when it was saved.
     */
    private record Parked(CompoundTag saved, int logs) {
    }

    /**
     * One seeded run: its scene, its golems by index, its order, and what the ledger checks.
     */
    private static final class Run {

        private final GameTestHelper helper;
        private final long seed;
        /** Whether the golems craft the steps of their productions in this run. */
        private final boolean crafting;
        private final Random random;
        private final ServerLevel level;
        /** The last disturbances, for a failure message. */
        private final List<String> history = new ArrayList<>();
        private final List<GolemEntity> golems = new ArrayList<>();
        private final Map<Integer, Parked> parked = new HashMap<>();
        private final List<ContainerLink> links = new ArrayList<>();
        private final List<BlockPos> chests = new ArrayList<>();
        private final List<BlockPos> silos = new ArrayList<>();
        private final List<Order> orders = new ArrayList<>();
        /** The ids of all orders the run placed, cancelled ones too, in placing order. */
        private final List<UUID> everOrders = new ArrayList<>();
        private final Map<BlockPos, Integer> strays = new HashMap<>();
        /** The stages the productions of the run were seen in, for the log: a run that never reaches a stage shows it. */
        private final Set<Production.Stage> stages = new HashSet<>();
        private int disturbances;
        private ServerPlayer player;
        private BlockPos board;
        private UUID workshop;
        private int startLogs;
        /** Where the logs were at the last count, for the failure message. */
        private String parts = "";
        private int lastLogs = -1;
        private int golemCount;

        Run(GameTestHelper helper, long seed, boolean crafting) {
            this.crafting = crafting;
            this.helper = helper;
            this.seed = seed;
            this.random = new Random(seed);
            this.level = helper.getLevel();
        }

        /**
         * The whole run: the scene, the disturbances, the checks on every tick, the settled checks, and the end.
         */
        void play() {
            this.build();
            this.schedule();
            for (int tick = 1; tick < FINISH; tick++) {
                long at = tick;
                this.helper.runAfterDelay(tick, () -> this.check(at));
            }
            this.helper.runAfterDelay(FINISH - 1, this::settled);
            this.helper.runAfterDelay(FINISH, () -> {
                this.cleanUp();
                this.helper.succeed();
            });
        }

        /**
         * The scene of the seed: the chests with the logs of the orders and some more, the golems, the board and its shelf, the silos, the mat and the
         * desks, and the orders placed on the board.
         */
        private void build() {
            int chestCount = 1 + this.random.nextInt(4);
            this.golemCount = 1 + this.random.nextInt(4);
            int siloCount = 1 + this.random.nextInt(3);
            int deskCount = 1 + this.random.nextInt(3);
            int orderCount = 1 + this.random.nextInt(3);
            int logCount = 2 * orderCount + this.random.nextInt(3);

            StorageGameTests.buildFloor(this.helper);
            int[] stock = new int[chestCount];
            for (int log = 0; log < logCount; log++) {
                stock[this.random.nextInt(chestCount)]++;
            }
            for (int index = 0; index < chestCount; index++) {
                BlockPos rel = CHESTS[index];
                ItemStack[] stacks = stock[index] > 0 ? new ItemStack[]{new ItemStack(Items.OAK_LOG, stock[index])} : new ItemStack[0];
                StorageGameTests.chest(this.helper, rel, stacks);
                this.links.add(CraftingGameTests.link(this.helper, rel, ContainerRole.SORTED));
                this.chests.add(this.helper.absolutePos(rel));
            }

            GolemEntity first = this.spawnGolem(0);
            this.player = WorkshopLinkGameTests.owner(this.helper, first);
            WorkshopRecipeGameTests.workshopWithShelf(this.helper, first, this.player);
            WorkshopRecipeGameTests.shelf(this.helper).addTablet(CraftingGameTests.tablet(this.helper, Items.OAK_LOG, null, null, null, null, null,
                    null, null, null));
            this.board = this.helper.absolutePos(BOARD);
            this.workshop = WorkshopBoards.at(this.level, this.board).orElseThrow().id();
            Productions.enableFor(this.workshop);
            if (this.crafting) {
                Productions.enableCraftingFor(this.workshop);
            }
            this.golems.add(first);
            for (int index = 1; index < this.golemCount; index++) {
                this.golems.add(this.connectedGolem(index));
            }

            for (int index = 0; index < siloCount; index++) {
                BlockPos rel = SILOS[index];
                WorkshopBuiltPartsGameTests.placeSilo(this.helper, rel);
                this.silos.add(this.helper.absolutePos(rel));
                this.link(this.helper.absolutePos(rel));
            }
            this.helper.setBlock(MAT, BlockRegistry.WORK_MAT.get());
            this.link(this.helper.absolutePos(MAT));
            for (int index = 0; index < deskCount; index++) {
                this.helper.setBlock(DESKS[index], BlockRegistry.PLANNING_DESK.get());
                this.link(this.helper.absolutePos(DESKS[index]));
            }

            for (int index = 0; index < orderCount; index++) {
                this.orders.add(this.newOrder());
            }
            this.publishOrders();
            this.clearGround();
            this.startLogs = this.logs();
            this.history.add("start: " + chestCount + " chests, " + this.golemCount + " golems, " + siloCount + " silos, " + deskCount + " desks, "
                    + orderCount + " orders, " + logCount + " logs");
        }

        /**
         * Spawns the golem of the index at its position, with the chests as its links and the chest tablet, owned by the player.
         */
        private GolemEntity spawnGolem(int index) {
            return CraftingGameTests.craftingGolem(this.helper, GOLEMS[index], this.links, ProductionStartGameTests.chestTablet(this.helper));
        }

        /**
         * Spawns the golem of the index and connects it to the board, as a golem of the workshop.
         */
        private GolemEntity connectedGolem(int index) {
            GolemEntity golem = this.spawnGolem(index);
            golem.setOwnerUUID(this.player.getUUID());
            this.require(WorkshopBoards.connect(this.player, this.level, this.board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                    "A golem connects to the workshop");
            return golem;
        }

        /**
         * Links the part at the absolute position to the workshop, through the first golem.
         */
        private void link(BlockPos absolute) {
            this.require(WorkshopBoards.togglePart(this.player, this.level, this.board, absolute, this.golems.get(0)) == WorkshopBoards.PartResult.LINKED,
                    "A part links to the workshop");
        }

        private Order newOrder() {
            Order order = new Order(UUID.randomUUID(), new ItemStack(Items.CHEST), 1, 0, Optional.empty(), Optional.empty(), 0L);
            this.everOrders.add(order.id());
            return order;
        }

        /**
         * Puts the orders the run holds on the board: the board keeps what it was given, and the golems scan it.
         */
        private void publishOrders() {
            List<Order> published = List.copyOf(this.orders);
            Workshops.of(this.level).update(this.workshop, workshop -> workshop.withOrders(published));
        }

        /**
         * The items on the ground of the test area are the scene's own ones only: the ledger starts without any.
         */
        private void clearGround() {
            for (ItemEntity entity : this.level.getEntitiesOfClass(ItemEntity.class, WorkshopLedgerGameTests.area(this.helper))) {
                entity.discard();
            }
        }

        /**
         * Schedules the disturbances: each at a random tick of the first part of the run, and the ends of the ones that need one.
         */
        private void schedule() {
            int events = 6 + this.random.nextInt(8);
            for (int index = 0; index < events; index++) {
                long tick = 30 + this.random.nextInt(EVENTS_END - 30);
                int golem = this.random.nextInt(this.golemCount);
                int other = this.random.nextInt(this.orders.size());
                int chest = this.random.nextInt(this.chests.size());
                int silo = this.random.nextInt(this.silos.size());
                int kind = this.random.nextInt(12);
                this.helper.runAfterDelay(tick, () -> this.disturb(kind, tick, golem, other, chest, silo));
            }
        }

        /**
         * Applies one disturbance of the kind, and schedules its end where it has one.
         */
        private void disturb(int kind, long tick, int golem, int order, int chest, int silo) {
            this.disturbances++;
            switch (kind) {
                case 0 -> this.kill(golem, tick);
                case 1 -> this.park(golem, tick, false);
                case 2 -> this.park(golem, tick, true);
                case 3 -> this.jobAway(golem, tick);
                case 4 -> this.playerTakes(chest, tick);
                case 5 -> this.cancel(order, tick, false);
                case 6 -> this.cancel(order, tick, true);
                case 7 -> this.addOrder(tick);
                case 8 -> this.breakSilo(silo, tick);
                case 9 -> this.sleepBoard(tick);
                case 10 -> this.startByHand(order, tick);
                default -> this.saveCheck(tick);
            }
        }

        private void note(long tick, String what) {
            this.history.add("t" + tick + " " + what);
        }

        /** A golem is killed, and placed again after a while at its position. */
        private void kill(int index, long tick) {
            GolemEntity golem = this.golems.get(index);
            if (golem.isRemoved()) {
                return;
            }
            this.note(tick, "kill golem " + index);
            // A death drops the pouch on the ground, as the game does: kill itself drops nothing, so the stacks are dropped here first
            for (ItemStack stack : golem.getPouch().stacks()) {
                this.level.addFreshEntity(new ItemEntity(this.level, golem.getX(), golem.getY(), golem.getZ(), stack.copy()));
            }
            golem.getPouch().clear();
            golem.kill(this.level);
            this.helper.runAfterDelay(tick + 40, () -> {
                if (this.golems.get(index).isRemoved() && !this.parked.containsKey(index)) {
                    this.note(tick + 40, "place golem " + index + " again");
                    this.golems.set(index, this.connectedGolem(index));
                }
            });
        }

        /**
         * A golem is unloaded with its pouch, after a stylus pickup when {@code pickup}, and is loaded again after a while. The pouch and the load are
         * saved with it.
         */
        private void park(int index, long tick, boolean pickup) {
            GolemEntity golem = this.golems.get(index);
            if (golem.isRemoved()) {
                return;
            }
            this.note(tick, (pickup ? "pick up golem " : "unload golem ") + index);
            if (pickup) {
                golem.releaseFromProduction();
            }
            int logs = logsIn(golem);
            TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, this.level.registryAccess());
            golem.saveWithoutId(output);
            CompoundTag saved = output.buildResult();
            golem.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            this.parked.put(index, new Parked(saved, logs));
            this.helper.runAfterDelay(tick + 40, () -> {
                Parked back = this.parked.remove(index);
                if (back != null) {
                    this.note(tick + 40, "load golem " + index);
                    GolemEntity loaded = EntityTypeRegistry.GOLEM.get().create(this.level, EntitySpawnReason.LOAD);
                    loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, this.level.registryAccess(), back.saved()));
                    this.level.addFreshEntity(loaded);
                    this.golems.set(index, loaded);
                }
            });
        }

        /** A golem loses its job, and gets it back after a while. */
        private void jobAway(int index, long tick) {
            GolemEntity golem = this.golems.get(index);
            if (golem.isRemoved() || golem.getSpec().job().isEmpty()) {
                return;
            }
            this.note(tick, "take the job of golem " + index);
            golem.takeJob();
            this.helper.runAfterDelay(tick + 60, () -> {
                if (!golem.isRemoved() && golem.getSpec().job().isEmpty()) {
                    this.note(tick + 60, "give the job back to golem " + index);
                    golem.setSpec(golem.getSpec().withJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(CraftingJob.KEY).orElseThrow(), null));
                    golem.setMode(GolemMode.WORK);
                }
            });
        }

        /** A player takes one or two logs out of a chest, and puts them back into the first chest after a while. */
        private void playerTakes(int index, long tick) {
            Container chest = this.container(this.chests.get(index));
            int slot = 0;
            while (chest != null && slot < chest.getContainerSize() && !chest.getItem(slot).is(Items.OAK_LOG)) {
                slot++;
            }
            if (chest == null || slot >= chest.getContainerSize()) {
                return;
            }
            ItemStack taken = chest.removeItem(slot, 1 + this.random.nextInt(2));
            this.player.getInventory().add(taken);
            this.note(tick, "player takes " + taken.getCount() + " logs from chest " + index);
            this.helper.runAfterDelay(tick + 50, () -> {
                Container first = this.container(this.chests.get(0));
                Inventory inventory = this.player.getInventory();
                for (int inv = 0; inv < inventory.getContainerSize(); inv++) {
                    ItemStack stack = inventory.getItem(inv);
                    if (stack.is(Items.OAK_LOG)) {
                        ItemStack rest = stack.copy();
                        inventory.removeItem(inv, stack.getCount());
                        this.putInto(first, rest);
                    }
                }
            });
        }

        /** An order is cancelled. A cancelled order that is placed again follows a while later, as a new order of the same item. */
        private void cancel(int index, long tick, boolean again) {
            if (index >= this.orders.size()) {
                return;
            }
            Order order = this.orders.get(index);
            this.note(tick, "cancel order " + index);
            WorkshopOrders.cancel(this.level, this.workshop, order.id());
            this.orders.remove(index);
            this.publishOrders();
            if (again) {
                this.helper.runAfterDelay(tick + 1 + this.random.nextInt(20), () -> this.addOrder(tick + 1));
            }
        }

        /** A new order of a chest is placed, if the run holds fewer than three. */
        private void addOrder(long tick) {
            if (this.orders.size() >= 3) {
                return;
            }
            this.note(tick, "order a chest");
            this.orders.add(this.newOrder());
            this.publishOrders();
        }

        /** A silo is broken, its items drop with it, and it is placed again after a while, unlinked and empty. */
        private void breakSilo(int index, long tick) {
            BlockPos absolute = this.silos.get(index);
            if (!(this.level.getBlockEntity(absolute) instanceof SiloBlockEntity)) {
                return;
            }
            this.note(tick, "break silo " + index);
            this.helper.setBlock(SILOS[index], Blocks.AIR);
            this.helper.runAfterDelay(tick + 60, () -> {
                if (!(this.level.getBlockEntity(absolute) instanceof SiloBlockEntity)) {
                    this.note(tick + 60, "place silo " + index + " again");
                    WorkshopBuiltPartsGameTests.placeSilo(this.helper, SILOS[index]);
                }
            });
        }

        /** The board is saved far away, so the workshop sleeps, and is saved at its place again after a while. */
        private void sleepBoard(long tick) {
            this.note(tick, "the board sleeps");
            Workshops.of(this.level).update(this.workshop, workshop -> workshop.withBoard(Optional.of(GlobalPos.of(this.level.dimension(),
                    this.helper.absolutePos(FAR)))));
            this.helper.runAfterDelay(tick + 50, () -> {
                this.note(tick + 50, "the board wakes");
                Workshops.of(this.level).update(this.workshop, workshop -> workshop.withBoard(Optional.of(GlobalPos.of(this.level.dimension(),
                        this.board))));
            });
        }

        /** The workshop plans the order at once, as a start by hand. */
        private void startByHand(int index, long tick) {
            if (index >= this.orders.size()) {
                return;
            }
            this.note(tick, "start order " + index + " by hand");
            Workshop found = Workshops.of(this.level).get(this.workshop).orElseThrow();
            Productions.tryStart(this.level, found, this.orders.get(index));
        }

        /** The saved data is encoded and decoded: the decoded productions are the productions. */
        private void saveCheck(long tick) {
            this.note(tick, "save and load the workshops");
            Tag saved = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, Workshops.of(this.level)).getOrThrow();
            Workshops back = Workshops.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
            // The saved form of each production of the run is the same after a load: nothing is lost or changed by the codec
            for (Production production : this.productions()) {
                Tag first = Production.CODEC.encodeStart(NbtOps.INSTANCE, production).getOrThrow();
                Production decoded = Production.CODEC.parse(NbtOps.INSTANCE, first).getOrThrow();
                Tag second = Production.CODEC.encodeStart(NbtOps.INSTANCE, decoded).getOrThrow();
                if (!first.equals(second)) {
                    this.fail("A saved production is saved the same after a load: " + first + " against " + second);
                }
            }
            this.require(back.productions().size() == Workshops.of(this.level).productions().size(), "The saved productions are all there after a load");
        }

        /**
         * The ledger on a tick: the logs everywhere are the start's, the productions keep the record's rules, the silos and the claims agree with them.
         */
        private void check(long tick) {
            for (Production production : this.productions()) {
                this.stages.add(production.stage());
            }
            int now = this.logs();
            if (now != this.lastLogs) {
                this.note(tick, "logs " + now + " (" + this.parts + ")");
                this.lastLogs = now;
            }
            // The crafts of the run consume logs: the change they made is expected, carried over when a production ends, see ProductionLedger
            int expected = this.startLogs + this.craftedLogChange();
            if (now != expected) {
                this.fail("The ledger balances at tick " + tick + ": " + now + " logs now (" + this.parts + "), " + expected + " expected from " + this.startLogs
                        + " at the start");
            }
            for (Production production : this.productions()) {
                for (Amount raw : production.plan().raw()) {
                    int collected = production.collectedOf(raw.item());
                    int carried = production.carriedOf(raw.item());
                    if (collected + carried > raw.count()) {
                        this.fail("Collected and carried are within the plan at tick " + tick + ": " + collected + " + " + carried + " of " + raw.count());
                    }
                    int inSilos = 0;
                    for (BlockPos pos : production.silos()) {
                        inSilos += this.siloCount(pos, raw.item());
                    }
                    // With crafting, the silos also hold what the made crafts put back and miss what they took: while a golem holds the item, it is not in the silos
                    int siloExpected = collected;
                    if (this.crafting && !this.busy(production, raw.item())) {
                        siloExpected += madeOutputs(production, raw.item().getItem());
                    }
                    // A target that waits for a place: every craft is done, and the made items the crafts consumed are not in the made count any more
                    if (this.crafting && (this.busy(production, raw.item()) || production.stage() == Production.Stage.DELIVERING)) {
                        siloExpected = inSilos;
                    }
                    if (inSilos != siloExpected) {
                        StringBuilder layout = new StringBuilder();
                        for (Production other : this.productions()) {
                            layout.append(" [").append(other.stage()).append(" silos ").append(other.silos()).append(" logs collected ")
                                    .append(other.collectedOf(new ItemStack(Items.OAK_LOG))).append(" finished ").append(other.finished()).append(" working ")
                                    .append(other.working()).append("]");
                        }
                        this.fail("The silos hold what the record collected at tick " + tick + ": " + inSilos + " against " + collected + " of "
                                + raw.item() + " (target " + production.plan().target() + ", silo expected " + siloExpected + ") in " + production.stage()
                                + layout);
                    }
                }
            }
            this.owners(tick);
            for (GolemEntity golem : this.golems) {
                if (golem.isRemoved()) {
                    continue;
                }
                Optional<Productions.Claim> claim = Productions.claimOf(golem.getUUID());
                if (claim.isPresent()) {
                    Optional<Production> owner = Productions.of(this.level, claim.get().order());
                    this.require(owner.isPresent() && owner.get().stage() == Production.Stage.COLLECTING,
                            "A claim is only held for a collecting production at tick " + tick);
                }
            }
        }

        /**
         * A silo keeps its owner only while the owner's production names it, and holds items only with an owner. A silo that is wrong for longer than
         * {@link #GRACE} ticks is a fault.
         */
        private void owners(long tick) {
            for (BlockPos pos : this.silos) {
                Optional<SiloBlockEntity> silo = this.silo(pos);
                if (silo.isEmpty()) {
                    this.strays.remove(pos);
                    continue;
                }
                boolean ok;
                if (silo.get().owner().isPresent()) {
                    Optional<Production> owner = Productions.of(this.level, silo.get().owner().get());
                    ok = owner.isPresent() && owner.get().silos().contains(pos);
                } else {
                    ok = silo.get().used() == 0;
                }
                if (ok) {
                    this.strays.remove(pos);
                } else {
                    int since = this.strays.merge(pos, 1, Integer::sum);
                    if (since > GRACE) {
                        this.fail("A silo keeps an owner without its production, or holds items without an owner, at tick " + tick + ": owner "
                                + silo.get().owner() + ", items " + silo.get().used());
                    }
                }
            }
        }

        /**
         * The checks once the disturbances are over: nothing returns, nothing is stranded, and what waits says why.
         */
        private void settled() {
            for (Production production : this.productions()) {
                this.require(production.stage() != Production.Stage.RETURNING,
                        "No production is still returning after the disturbances, got " + production.order() + " in " + production.stage());
                if (production.stage() == Production.Stage.COLLECTING) {
                    this.require(!Productions.missingOf(this.level, production).isEmpty(),
                            "A collecting production names the items it waits for, got " + production.order() + " with " + this.golemStates(production.storage())
                                    + ", silos " + production.silos() + ", collected " + production.collected() + ", carried " + production.carried());
                }
                for (var carry : production.carried()) {
                    Optional<GolemEntity> golem = this.golem(carry.golem());
                    this.require(golem.isPresent() && golem.get().getLoad() != null && golem.get().getLoad().order().equals(production.order()),
                            "A carry belongs to a golem that carries it");
                }
            }
            for (GolemEntity golem : this.golems) {
                if (!golem.isRemoved() && golem.getLoad() != null) {
                    this.require(Productions.of(this.level, golem.getLoad().order()).isPresent(), "A load of a golem has a production");
                }
            }
            if (this.crafting) {
                // Once the disturbances are over and the material is there, an order completes within the run: one that still makes progress at the end
                // did not. A blocked order names what blocks it, see OrderAccounting.State.
                Optional<Workshop> workshop = Workshops.of(this.level).get(this.workshop);
                for (Order order : workshop.map(Workshop::orders).orElse(List.of())) {
                    if (order.finished() || order.remaining() <= 0) {
                        continue;
                    }
                    OrderAccounting.State state = OrderAccounting.stateOf(this.level, workshop.get(), order);
                    this.require(!PROGRESSING.contains(state), "An order with its material completes within the limit, got " + state + " for "
                            + order.id() + " with " + order.remaining() + " left, production " + Productions.of(this.level, order.id()));
                }
            }
            LOGGER.info("Random run {}: stages seen {}, {} disturbances, {} productions left", this.seed, this.stages, this.disturbances,
                    this.productions().size());
        }

        /** What each golem of the run is doing, for a failure message: its job, its load and its claim. */
        private String golemStates(UUID storage) {
            StringBuilder text = new StringBuilder();
            for (int index = 0; index < this.golems.size(); index++) {
                GolemEntity golem = this.golems.get(index);
                text.append(" [").append(index).append(golem.isRemoved() ? " removed" : " alive")
                        .append(golem.getSpec().job().isPresent() ? " job" : " no-job")
                        .append(" storage=").append(golem.sharedStorage().map(found -> found.equals(storage) ? "same" : "other").orElse("none"))
                        .append(" run=").append(golem.getCraftRun() == null ? "none" : golem.getCraftRun().toString().substring(0, Math.min(160, golem.getCraftRun().toString().length())))
                        .append(" load=").append(golem.getLoad())
                        .append(" claim=").append(Productions.claimOf(golem.getUUID()).map(claim -> claim.count() + "@" + claim.container()).orElse("none"))
                        .append(" pouch=").append(logsIn(golem)).append(']');
            }
            return text.toString();
        }

        /** The productions of this run's workshop. */
        private List<Production> productions() {
            List<Production> found = new ArrayList<>();
            for (Production production : Workshops.of(this.level).productions()) {
                if (production.workshop().equals(this.workshop)) {
                    found.add(production);
                }
            }
            return found;
        }

        /** Removes what the run put in the saved data, so the next scene starts from nothing. */
        private void cleanUp() {
            for (Production production : this.productions()) {
                ProductionCollectGameTests.cleanUp(this.level, this.workshop, production.order());
            }
            for (Order order : this.orders) {
                ProductionCollectGameTests.cleanUp(this.level, this.workshop, order.id());
            }
        }

        /**
         * The change the crafts of the run made to the logs: each order's productions, the finished ones carried over, see {@link ProductionLedger}.
         */
        private int craftedLogChange() {
            int change = 0;
            // Every order of the run, cancelled ones too: a cancelled order's production has ended, and its crafts still count
            for (UUID order : this.everOrders) {
                Optional<Production> production = Productions.of(this.level, order);
                ProductionLedger.observe(order, production.orElse(null), Set.of(Items.OAK_LOG));
                change += ProductionLedger.carriedChange(order, Items.OAK_LOG);
            }
            return change;
        }

        /** The logs everywhere: containers, silos, pouches (parked ones too), the ground, and the player's inventory. */
        private int logs() {
            int containers = 0;
            for (int x = -4; x <= 12; x++) {
                for (int y = 0; y <= 8; y++) {
                    for (int z = -4; z <= 12; z++) {
                        if (this.level.getBlockEntity(this.helper.absolutePos(new BlockPos(x, y, z))) instanceof Container container) {
                            containers += countLogs(container);
                        }
                    }
                }
            }
            int silos = 0;
            for (BlockPos pos : this.silos) {
                silos += this.siloCount(pos, new ItemStack(Items.OAK_LOG));
            }
            int golems = 0;
            for (GolemEntity golem : this.golems) {
                if (!golem.isRemoved()) {
                    golems += logsIn(golem);
                }
            }
            int parked = 0;
            for (Parked away : this.parked.values()) {
                parked += away.logs();
            }
            int ground = 0;
            for (ItemEntity entity : this.level.getEntitiesOfClass(ItemEntity.class, WorkshopLedgerGameTests.area(this.helper))) {
                if (entity.getItem().is(Items.OAK_LOG)) {
                    ground += entity.getItem().getCount();
                }
            }
            int inventory = countLogs(this.player.getInventory());
            this.parts = "containers " + containers + ", silos " + silos + ", golems " + golems + ", parked " + parked + ", ground " + ground
                    + ", player " + inventory;
            return containers + silos + golems + parked + ground + inventory;
        }

        /**
         * The outputs the finished crafts of the production made of the item. Taking an input out of a silo uncollects it in the same step, so the
         * consumed items are already out of the collected count; the made outputs are what the silos gain on top of it.
         */
        private static int madeOutputs(Production production, Item item) {
            int total = 0;
            for (var span : production.finished()) {
                var step = production.plan().steps().get(span.step());
                for (var made : step.produces()) {
                    if (made.item().is(item)) {
                        total += made.count() * span.count() / step.crafts();
                    }
                }
            }
            return total;
        }

        /**
         * @return whether a golem holds the item out of the silos: a work of the production is in progress, or a golem's pouch holds the item
         */
        private boolean busy(Production production, ItemStack item) {
            if (!production.working().isEmpty()) {
                return true;
            }
            for (GolemEntity golem : this.golems) {
                if (!golem.isRemoved() && golem.getPouch().stacks().stream().anyMatch(stack -> ItemStack.isSameItem(stack, item))) {
                    return true;
                }
            }
            return false;
        }

        private int siloCount(BlockPos pos, ItemStack kind) {
            return this.silo(pos).map(silo -> silo.count(kind)).orElse(0);
        }

        private Optional<SiloBlockEntity> silo(BlockPos pos) {
            if (this.level.isLoaded(pos) && this.level.getBlockEntity(pos) instanceof SiloBlockEntity silo) {
                return Optional.of(silo);
            }
            return Optional.empty();
        }

        private Optional<GolemEntity> golem(UUID id) {
            return this.golems.stream().filter(golem -> !golem.isRemoved() && golem.getUUID().equals(id)).findFirst();
        }

        private Container container(BlockPos pos) {
            return this.level.getBlockEntity(pos) instanceof Container container ? container : null;
        }

        /** Puts the stack into the container's first empty slot, or into the nearest slot with room. */
        private void putInto(Container container, ItemStack stack) {
            if (container == null) {
                return;
            }
            for (int slot = 0; slot < container.getContainerSize() && !stack.isEmpty(); slot++) {
                ItemStack in = container.getItem(slot);
                if (in.isEmpty()) {
                    container.setItem(slot, stack.copy());
                    stack.setCount(0);
                } else if (ItemStack.isSameItemSameComponents(in, stack) && in.getCount() < in.getMaxStackSize()) {
                    int moved = Math.min(stack.getCount(), in.getMaxStackSize() - in.getCount());
                    in.grow(moved);
                    stack.shrink(moved);
                }
            }
        }

        private void log(String what) {
            this.history.add(what);
        }

        private void require(boolean ok, String what) {
            if (!ok) {
                this.fail(what);
            }
        }

        /** Fails the run, with the seed and the last events. */
        private void fail(String what) {
            int from = Math.max(0, this.history.size() - 14);
            this.helper.assertTrue(false, what + " (seed " + this.seed + "; last events: " + String.join(" | ", this.history.subList(from,
                    this.history.size())) + ")");
        }

        private static int countLogs(Container container) {
            int total = 0;
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                ItemStack stack = container.getItem(slot);
                if (stack.is(Items.OAK_LOG)) {
                    total += stack.getCount();
                }
            }
            return total;
        }

        private static int countLogs(Inventory inventory) {
            int total = 0;
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.is(Items.OAK_LOG)) {
                    total += stack.getCount();
                }
            }
            return total;
        }

        private static int logsIn(GolemEntity golem) {
            int total = 0;
            for (ItemStack stack : golem.getPouch().stacks()) {
                if (stack.is(Items.OAK_LOG)) {
                    total += stack.getCount();
                }
            }
            return total;
        }
    }
}
