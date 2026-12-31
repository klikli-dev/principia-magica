// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.TickCost;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopProductions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * How much the productions of a full workshop cost: 20 golems, 10 productions, 20 furnaces and 40 containers. The costly steps are counted, see
 * {@link TickCost}, and each stays far below once for every golem in every tick.
 */
public final class ProductionTickCostGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int GOLEMS = 20;
    private static final int PRODUCTIONS = 10;
    private static final int FURNACES = 20;
    private static final int CONTAINERS = 40;
    /** How many ticks are counted. */
    private static final int TICKS = 300;

    private ProductionTickCostGameTests() {
    }

    public static void aFullWorkshopCostsLittle(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x <= 15; x++) {
            for (int z = 0; z <= 11; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }

        List<BlockPos> containers = containerPositions();
        List<ContainerLink> links = new ArrayList<>();
        for (int i = 0; i < containers.size(); i++) {
            helper.setBlock(containers.get(i), Blocks.BARREL);
            links.add(CraftingGameTests.link(helper, containers.get(i), i == CONTAINERS - 1 ? ContainerRole.BOTH : ContainerRole.BOTH));
        }
        fill(helper, containers.get(5), new ItemStack(Items.OAK_LOG, PRODUCTIONS));
        fill(helper, containers.get(20), new ItemStack(Items.COBBLESTONE, PRODUCTIONS / 2));
        fill(helper, containers.get(30), new ItemStack(Items.COAL, 64));

        List<GolemEntity> golems = new ArrayList<>();
        ItemStack tablet = ProductionStartGameTests.chestTablet(helper);
        for (int i = 0; i < GOLEMS; i++) {
            golems.add(CraftingGameTests.craftingGolem(helper, new BlockPos(i % 16, 2, i < 16 ? 1 : 3), links, tablet));
        }
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golems.toArray(GolemEntity[]::new));
        WorkshopRecipeGameTests.workshopWithShelf(helper, golems.getFirst(), player);
        for (ItemStack shelved : List.of(
                CraftingGameTests.tablet(helper, Items.OAK_LOG, null, null, null, null, null, null, null, null),
                smelt(helper, Items.COBBLESTONE, Items.STONE), smelt(helper, Items.STONE, Items.SMOOTH_STONE))) {
            helper.assertTrue(WorkshopRecipeGameTests.shelf(helper).addTablet(shelved), "The tablet goes on the shelf");
        }
        BlockPos board = helper.absolutePos(new BlockPos(4, 2, 0));
        UUID workshop = WorkshopBoards.at(level, board).orElseThrow().id();
        for (GolemEntity golem : golems.subList(1, GOLEMS)) {
            helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "A golem connects");
        }
        Productions.enableFor(workshop);
        Productions.enableCraftingFor(workshop);

        List<BlockPos> parts = new ArrayList<>();
        for (BlockPos archive : archivePositions()) {
            WorkshopBuiltPartsGameTests.placeArchiveWall(helper, archive);
            parts.add(archive);
        }
        for (BlockPos mat : List.of(new BlockPos(9, 2, 10), new BlockPos(11, 2, 10))) {
            helper.setBlock(mat, BlockRegistry.WORK_MAT.get());
            parts.add(mat);
        }
        BlockPos orrery = new BlockPos(0, 2, 11);
        helper.setBlock(orrery, BlockRegistry.SCRIBAL_ORRERY.get());
        parts.add(orrery);
        for (BlockPos clock : List.of(new BlockPos(-1, 2, 10), new BlockPos(1, 2, 12), new BlockPos(-1, 2, 9), new BlockPos(1, 2, 13),
                new BlockPos(-2, 2, 10), new BlockPos(2, 2, 12), new BlockPos(-2, 2, 9), new BlockPos(2, 2, 13))) {
            helper.setBlock(clock, BlockRegistry.WATER_CLOCK.get());
        }
        List<BlockPos> furnaces = furnacePositions();
        for (BlockPos furnace : furnaces) {
            MachineBatches.unreserve(GlobalPos.of(level.dimension(), helper.absolutePos(furnace)));
            Workshops.of(level).removeBatch(GlobalPos.of(level.dimension(), helper.absolutePos(furnace)));
            helper.setBlock(furnace, Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
            if (level.getBlockEntity(helper.absolutePos(furnace)) instanceof AbstractFurnaceBlockEntity placed) {
                placed.setItem(1, new ItemStack(Items.COAL, 8));
            }
            parts.add(furnace);
        }
        for (BlockPos part : parts) {
            helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(part), golems.getFirst())
                    == WorkshopBoards.PartResult.LINKED, "The part at " + part + " links");
        }

        List<Order> orders = new ArrayList<>();
        for (int i = 0; i < PRODUCTIONS; i++) {
            Item item = i % 2 == 0 ? Items.CHEST : Items.SMOOTH_STONE;
            orders.add(new Order(UUID.randomUUID(), new ItemStack(item), 1, 0, Optional.empty(), Optional.empty(), 0L, false));
        }
        Workshops.of(level).update(workshop, found -> found.withOrders(orders));
        for (Order order : orders) {
            Productions.Result result = Productions.tryStart(level, Workshops.of(level).get(workshop).orElseThrow(), order);
            helper.assertTrue(result.start() == Productions.Start.STARTED, "Every production starts, got " + result);
        }

        UUID storage = workshop;
        BlockPos firstLink = links.getFirst().pos();
        golems.forEach(golem -> TickCost.watch(golem.getUUID()));
        TickCost.watch(workshop);
        TickCost.watch(storage);
        TickCost.watch(firstLink);

        helper.runAfterDelay(TICKS, () -> {
            int destinations = golems.stream().mapToInt(golem -> TickCost.of(TickCost.Work.DESTINATION, golem.getUUID())).sum();
            int outputs = golems.stream().mapToInt(golem -> TickCost.of(TickCost.Work.OUTPUT_CHECK, golem.getUUID())).max().orElse(0);
            int indexes = TickCost.of(TickCost.Work.STORAGE_INDEX, firstLink);
            int keys = TickCost.of(TickCost.Work.RECIPE_KEY, workshop);
            int sums = TickCost.of(TickCost.Work.RESERVATION_SUM, storage);
            LOGGER.info("Tick cost over {} ticks: destinations {}, output checks of one golem at most {}, indexes {}, recipe keys {}, "
                    + "reservation sums {}", TICKS, destinations, outputs, indexes, keys, sums);
            // Each look of the two behaviours that empty machines, one in LOOK_TICKS
            helper.assertTrue(outputs <= 2 * (TICKS / 10 + 1), "A golem looks at the outputs now and then, it looked " + outputs + " times");
            helper.assertTrue(destinations <= GOLEMS * TICKS / 20, "Destinations are kept, they were computed " + destinations + " times");
            helper.assertTrue(indexes <= 3 * TICKS, "No golem indexes the storage every tick, " + indexes + " indexes were built");
            helper.assertTrue(keys <= 2 * TICKS, "The key of the recipes is built once a tick, it was built " + keys + " times");

            // Asked over and over within one tick, each answer is worked out once at most
            Workshop found = Workshops.of(level).get(workshop).orElseThrow();
            int keysBefore = TickCost.of(TickCost.Work.RECIPE_KEY, workshop);
            int sumsBefore = TickCost.of(TickCost.Work.RESERVATION_SUM, storage);
            StorageIndex index = new StorageIndex(level, golems.getFirst().getWorkplace(level).orElseThrow());
            for (int i = 0; i < 100; i++) {
                WorkshopProductions.methodsOf(level, found);
            }
            for (var container : index.linked()) {
                CraftPlanning.takeable(level, container, new ItemStack(Items.OAK_LOG));
                CraftPlanning.takeable(level, container, new ItemStack(Items.COBBLESTONE));
            }
            int moreKeys = TickCost.of(TickCost.Work.RECIPE_KEY, workshop) - keysBefore;
            int moreSums = TickCost.of(TickCost.Work.RESERVATION_SUM, storage) - sumsBefore;
            helper.assertTrue(moreKeys <= 1, "A hundred questions build one key at most, they built " + moreKeys);
            helper.assertTrue(moreSums <= 2, "The reservations of two kinds are summed once each, they were summed " + moreSums + " times over "
                    + index.linked().size() + " containers");

            golems.forEach(golem -> TickCost.unwatch(golem.getUUID()));
            TickCost.unwatch(workshop);
            TickCost.unwatch(storage);
            TickCost.unwatch(firstLink);
            clear(helper, workshop);
            helper.succeed();
        });
    }

    /** Takes the workshop and every block of the scene away: it reaches beyond the structure. */
    private static void clear(GameTestHelper helper, UUID workshop) {
        ServerLevel level = helper.getLevel();
        orders(level, workshop).forEach(order -> Productions.end(level, order.id()));
        orders(level, workshop).forEach(order -> Workshops.of(level).removeProduction(order.id()));
        for (BlockPos furnace : furnacePositions()) {
            GlobalPos key = GlobalPos.of(level.dimension(), helper.absolutePos(furnace));
            Workshops.of(level).removeBatch(key);
            MachineBatches.unreserve(key);
        }
        Workshops.of(level).remove(workshop);
        for (BlockPos container : containerPositions()) {
            if (level.getBlockEntity(helper.absolutePos(container)) instanceof Container held) {
                held.clearContent();
            }
        }
        for (int x = 0; x <= 15; x++) {
            for (int z = 0; z <= 11; z++) {
                for (int y = 3; y >= 1; y--) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
    }

    private static List<Order> orders(ServerLevel level, UUID workshop) {
        return Workshops.of(level).get(workshop).map(Workshop::orders).orElse(List.of());
    }

    private static List<BlockPos> containerPositions() {
        List<BlockPos> positions = new ArrayList<>();
        for (int i = 0; i < CONTAINERS; i++) {
            positions.add(new BlockPos(i % 16, 2, 2 + 2 * (i / 16)));
        }
        return positions;
    }

    private static List<BlockPos> archivePositions() {
        // 2x2 archive walls are spaced two blocks apart so they do not touch or overlap
        return List.of(new BlockPos(8, 2, 6), new BlockPos(10, 2, 6), new BlockPos(12, 2, 6), new BlockPos(14, 2, 6),
                new BlockPos(4, 2, 10), new BlockPos(6, 2, 10));
    }

    private static List<BlockPos> furnacePositions() {
        List<BlockPos> positions = new ArrayList<>();
        for (int i = 0; i < FURNACES; i++) {
            positions.add(new BlockPos(i % 16, 2, 8 + 2 * (i / 16)));
        }
        return positions;
    }

    private static void fill(GameTestHelper helper, BlockPos rel, ItemStack stack) {
        ((Container) helper.getLevel().getBlockEntity(helper.absolutePos(rel))).setItem(0, stack);
    }

    private static ItemStack smelt(GameTestHelper helper, Item input, Item output) {
        ItemStack tablet = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        helper.assertTrue(RecipeTabletItem.writeMachine(tablet, new MachineRecipe(Identifier.fromNamespaceAndPath("minecraft", "furnace"),
                List.of(new MachineRecipe.Input(new ItemStack(input), 1)), new ItemStack(output), Optional.empty(), Optional.empty())),
                "The machine recipe is written");
        return tablet;
    }
}