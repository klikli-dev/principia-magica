// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemMode;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStorage;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPouch;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.libation.drying.DryingSlabBlockEntity;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the machine flows that the single-furnace tests do not reach: a stock target fed through a furnace with surplus, a golem picked up
 * with the stylus mid-batch and placed again, the workshops and a golem saved and loaded mid-batch, and a full output chest that gets room again.
 * The items are conserved at every tick: the furnace is vanilla, so each sand becomes one glass, and sand plus glass never changes.
 */
public class WorkshopMachineFlowGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos OTHER_GOLEM_POS = new BlockPos(1, 2, 0);
    private static final BlockPos PLACE_POS = new BlockPos(2, 1, 2);
    private static final BlockPos SLAB_POS = new BlockPos(8, 2, 0);
    private static final Identifier FURNACE = Identifier.fromNamespaceAndPath("minecraft", "furnace");

    /**
     * One sand makes one glass, as the vanilla furnace makes it.
     */
    static MachineRecipe vanillaGlass() {
        return new MachineRecipe(FURNACE, List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 1)),
                new ItemStack(Items.GLASS), Optional.empty(), Optional.empty());
    }

    /**
     * A tablet that names one glass for two sand: the furnace makes one glass for each sand, so it makes more glass than the tablet names.
     */
    private static MachineRecipe twoSandForOneGlass() {
        return new MachineRecipe(FURNACE, List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 2)),
                new ItemStack(Items.GLASS), Optional.empty(), Optional.empty());
    }

    static ItemStack tablet(GameTestHelper helper, MachineRecipe recipe) {
        ItemStack tablet = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        helper.assertTrue(RecipeTabletItem.writeMachine(tablet, recipe),
                "The machine recipe is valid and written");
        return tablet;
    }

    /**
     * The items of the item kind in the world: the chest, the furnace, the golems' pouches in the area, the golem items in the owner's inventory with
     * their pouches, the owner's inventory and the items on the ground in the area.
     */
    static int countItem(GameTestHelper helper, ServerPlayer player, Item item) {
        ServerLevel level = helper.getLevel();
        int total = CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, item);
        for (BlockPos pos : List.of(WorkshopMachineRunGameTests.FURNACE_POS, WorkshopMachineRunGameTests.SECOND_FURNACE_POS)) {
            // A furnace that is not placed in the test has no block entity
            if (level.getBlockEntity(helper.absolutePos(pos)) instanceof AbstractFurnaceBlockEntity furnace) {
                for (int slot = 0; slot < furnace.getContainerSize(); slot++) {
                    if (furnace.getItem(slot).is(item)) {
                        total += furnace.getItem(slot).getCount();
                    }
                }
            }
        }

        AABB area = area(helper);
        for (GolemEntity golem : level.getEntitiesOfClass(GolemEntity.class, area)) {
            total += golem.getPouch().count(stack -> stack.is(item));
            // What a golem holds in its hand or on its back is its storage too
            for (ItemStack held : List.of(golem.getHandItem(), golem.getBackItem())) {
                if (held.is(item)) {
                    total += held.getCount();
                }
            }
        }

        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item)) {
                total += stack.getCount();
            }
            GolemStorage storage = stack.get(DataComponentRegistry.GOLEM_STORAGE.get());
            if (storage != null) {
                total += storage.pouch().count(carried -> carried.is(item));
            }
        }

        if (level.getBlockEntity(helper.absolutePos(SLAB_POS)) instanceof DryingSlabBlockEntity slab) {
            for (ItemStack stack : List.of(slab.getInput(), slab.getOutput())) {
                if (stack.is(item)) {
                    total += stack.getCount();
                }
            }
        }

        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, area)) {
            if (entity.getItem().is(item)) {
                total += entity.getItem().getCount();
            }
        }
        return total;
    }

    /**
     * A Drying Slab marked as a machine, lit by a glowstone above it as the slab needs. A stock target of paper is fed one sugar cane, the slab dries
     * it into two paper, and the golem collects and delivers them. Two paper stand for one cane at every tick, in the chest, the golem, and the slab.
     */
    public static void dryingSlabWithLightFromOrderToDelivery(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.PAPER}, 2),
                new ItemStack(Items.SUGAR_CANE, 1));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, tablet(helper, dryingPaper()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, WorkshopMachineRunGameTests.BOARD_POS);
        BlockPos board = helper.absolutePos(WorkshopMachineRunGameTests.BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        LibationGameTests.dryingSlabPlaced(helper, SLAB_POS);
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(SLAB_POS), golem) == WorkshopBoards.PartResult.LINKED,
                "The drying slab is marked as a machine of the workshop");
        Workshop workshop = WorkshopBoards.at(level, board).orElseThrow();
        Workshops.of(level).update(workshop.id(), w -> w.withStockTarget(new ItemStack(Items.PAPER), 2));
        GlobalPos machine = GlobalPos.of(level.dimension(), helper.absolutePos(SLAB_POS));
        Workshops.of(level).removeBatch(machine);
        MachineBatches.unreserve(machine);

        // The slab dries only in the light of the glowstone above it, see LibationGameTests#dryingSlabPlaced: until the light reaches it, the
        // input waits, and the batch does not run. The checks hold from the start, and the test ends once the paper is delivered.
        helper.onEachTick(() -> assertCaneAndPaper(helper, workshop.id(), player));
        helper.succeedWhen(() -> {
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.PAPER) == 2,
                    "Two paper are delivered to the chest, it holds " + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS,
                            Items.PAPER));
            helper.assertTrue(Workshops.of(level).batchesOf(workshop.id()).isEmpty(), "No batch should be left");
        });
    }

    /**
     * The machine recipe of the slab: one sugar cane makes two paper, the drying slab's result for the cane.
     */
    private static MachineRecipe dryingPaper() {
        return new MachineRecipe(PrincipiaMagica.loc("drying_slab"), List.of(new MachineRecipe.Input(new ItemStack(Items.SUGAR_CANE), 1)),
                new ItemStack(Items.PAPER, 2), Optional.empty(), Optional.empty());
    }

    private static void assertCaneAndPaper(GameTestHelper helper, UUID workshop, ServerPlayer player) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(OrderAccounting.balanced(level, Workshops.of(level).get(workshop).orElseThrow()), "The accounting balances at every tick");
        int cane = countItem(helper, player, Items.SUGAR_CANE);
        int paper = countItem(helper, player, Items.PAPER);
        helper.assertTrue(2 * cane + paper == 2, "Two paper stand for one cane: " + cane + " cane and " + paper + " paper");
    }

    static AABB area(GameTestHelper helper) {
        // Wider than the floor of the test: the items a broken furnace scatters roll past its edge, see WorkshopMachineGoneGameTests#wideFloor
        return new AABB(Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(-1, 0, -1))),
                Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(12, 6, 12))));
    }

    /**
     * The balance of the workshop, and sand plus glass equal to the sand the test started with, at this tick.
     */
    private static void assertSandAndGlass(GameTestHelper helper, UUID workshop, ServerPlayer player, int total) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(OrderAccounting.balanced(level, Workshops.of(level).get(workshop).orElseThrow()), "The accounting balances at every tick");
        int sand = countItem(helper, player, Items.SAND);
        int glass = countItem(helper, player, Items.GLASS);
        helper.assertTrue(sand + glass == total, "Sand and glass are conserved: " + sand + " sand and " + glass + " glass, of " + total);
    }

    private static int glassIn(GameTestHelper helper) {
        return CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS);
    }

    private static int sandIn(GameTestHelper helper) {
        return CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.SAND);
    }

    /**
     * A stock target of glass fed through a furnace whose tablet names one glass for two sand. The furnace makes one glass per sand, so the batch makes
     * more glass than its claim. The surplus is stored with the rest, the stock is reached, and no new run starts: two sand stay in the chest.
     */
    public static void stockSurplusFromTheFurnaceStartsNoNewRun(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 2),
                new ItemStack(Items.SAND, 6));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, tablet(helper, twoSandForOneGlass()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopMachineRunGameTests.workshopWithFurnace(helper, golem, player);
        Workshops.of(level).update(workshop.id(), w -> w.withStockTarget(new ItemStack(Items.GLASS), 2));
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        // A second, free furnace: a second run could start for the stock if the first batch's claim were not counted
        WorkshopMachineRunGameTests.addSecondFurnace(helper, player, golem);

        helper.onEachTick(() -> assertSandAndGlass(helper, workshop.id(), player, 6));
        helper.succeedWhen(() -> {
            helper.assertTrue(glassIn(helper) == 4, "The stock gets four glass, the chest holds " + glassIn(helper) + "; batches "
                    + Workshops.of(level).allBatches());
            helper.assertTrue(sandIn(helper) == 2, "No second run starts for the stock: two sand stay in the chest, it holds " + sandIn(helper));
            helper.assertTrue(Workshops.of(level).batchesOf(workshop.id()).isEmpty(), "No batch should be left");
        });
    }

    /**
     * A golem picked up with the stylus while its batch runs: the other golem collects and delivers, and the picked up golem is placed again. Its
     * pouch and its run go with it into the golem item and back, and sand plus glass is conserved at every tick.
     */
    public static void pickedUpGolemMidBatchIsPlacedAgain(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 4),
                new ItemStack(Items.SAND, 4));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, tablet(helper, vanillaGlass()));
        GolemEntity other = CraftingGameTests.craftingGolem(helper, OTHER_GOLEM_POS, links, tablet(helper, vanillaGlass()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem, other);
        Workshop workshop = WorkshopMachineRunGameTests.workshopWithFurnace(helper, golem, player);
        Workshops.of(level).update(workshop.id(), w -> w.withStockTarget(new ItemStack(Items.GLASS), 4));
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, helper.absolutePos(WorkshopMachineRunGameTests.BOARD_POS), other)
                == WorkshopBoards.ConnectResult.CONNECTED, "The second golem connects to the board");
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));

        // The other golem stays until then: idle golems take turns looking at a machine, so which of two collects first is not settled
        other.setMode(GolemMode.STAY);

        boolean[] picked = {false};
        boolean[] placed = {false};
        helper.onEachTick(() -> {
            // Picked up while the batch runs and the golem carries collected glass: the pouch goes with the golem
            if (!picked[0] && golem.isAlive() && !Workshops.of(level).batchesOf(workshop.id()).isEmpty()
                    && golem.getPouch().count(stack -> stack.is(Items.GLASS)) > 0) {
                picked[0] = true;
                helper.assertTrue(StylusItem.pickUp(player, golem), "The stylus picks the golem up mid-batch");
                other.setMode(GolemMode.WORK);
                helper.runAfterDelay(40, () -> {
                    ItemStack golemItem = findGolemItem(player);
                    helper.assertTrue(!golemItem.isEmpty(), "The picked up golem is an item in the inventory");
                    // The mock player is creative, which keeps the golem item when it is placed; a player places it out of survival, which uses it up
                    player.getAbilities().instabuild = false;
                    player.setShiftKeyDown(false);
                    player.setItemInHand(InteractionHand.MAIN_HAND, golemItem);
                    BlockPos clicked = helper.absolutePos(PLACE_POS);
                    InteractionResult result = golemItem.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false)));
                    helper.assertTrue(result.consumesAction(), "Placing the golem item again succeeds, got " + result);
                    helper.assertTrue(!level.getEntitiesOfClass(GolemEntity.class, new AABB(helper.absolutePos(PLACE_POS).above()).inflate(1)).isEmpty(),
                            "The placed golem stands at the new place");
                    placed[0] = true;
                });
            }
            assertSandAndGlass(helper, workshop.id(), player, 4);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(picked[0] && placed[0], "The golem should be picked up mid-batch and placed again");
            helper.assertTrue(glassIn(helper) == 4, "Four glass are delivered, the chest holds " + glassIn(helper));
            helper.assertTrue(sandIn(helper) == 0, "All the sand became glass, the chest holds " + sandIn(helper));
            helper.assertTrue(Workshops.of(level).batchesOf(workshop.id()).isEmpty(), "No batch should be left");
        });
    }

    private static ItemStack findGolemItem(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(ItemRegistry.GOLEM.get())) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * The workshops and a golem carrying collected glass are saved and loaded while the batch still runs: the loaded batches equal the saved ones,
     * and the loaded golem has the pouch and the run it had. Then the batch finishes as before.
     */
    public static void savedAndLoadedMidBatchKeepsBatchAndGolem(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 4),
                new ItemStack(Items.SAND, 4));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, tablet(helper, vanillaGlass()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopMachineRunGameTests.workshopWithFurnace(helper, golem, player);
        Workshops.of(level).update(workshop.id(), w -> w.withStockTarget(new ItemStack(Items.GLASS), 4));
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));

        boolean[] snapshot = {false};
        helper.onEachTick(() -> {
            assertSandAndGlass(helper, workshop.id(), player, 4);
            boolean running = !Workshops.of(level).batchesOf(workshop.id()).isEmpty();
            if (!snapshot[0] && running && golem.isAlive() && golem.getPouch().count(stack -> stack.is(Items.GLASS)) > 0) {
                snapshot[0] = true;
                assertSavedAndLoaded(helper, golem, workshop.id());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(snapshot[0], "The golem should carry collected glass while the batch still runs");
            helper.assertTrue(glassIn(helper) == 4, "Four glass are delivered after the load, the chest holds " + glassIn(helper));
            helper.assertTrue(Workshops.of(level).batchesOf(workshop.id()).isEmpty(), "No batch should be left");
        });
    }

    private static void assertSavedAndLoaded(GameTestHelper helper, GolemEntity golem, UUID workshop) {
        ServerLevel level = helper.getLevel();
        Workshops saved = Workshops.of(level);
        Tag tag = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, saved).result().orElseThrow();
        Workshops loaded = Workshops.CODEC.parse(NbtOps.INSTANCE, tag).result().orElseThrow();
        helper.assertTrue(!saved.batchesOf(workshop).isEmpty(), "A batch runs at the save");
        helper.assertTrue(loaded.batchesOf(workshop).equals(saved.batchesOf(workshop)),
                "The loaded batches are the saved ones, they are " + loaded.batchesOf(workshop));

        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        golem.saveWithoutId(output);
        CompoundTag golemTag = output.buildResult();
        GolemEntity loadedGolem = EntityTypeRegistry.GOLEM.get().create(level, EntitySpawnReason.LOAD);
        helper.assertTrue(loadedGolem != null, "The golem entity can be created for loading");
        loadedGolem.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), golemTag));
        StringBuilder diff = new StringBuilder();
        for (int slot = 0; slot < CraftPouch.SIZE; slot++) {
            ItemStack loadedStack = loadedGolem.getPouch().get(slot);
            ItemStack liveStack = golem.getPouch().get(slot);
            // Compared as the pouch compares its stacks: the count, and the same item with the same components
            if (loadedStack.getCount() != liveStack.getCount() || !ItemStack.isSameItemSameComponents(loadedStack, liveStack)) {
                diff.append(" slot ").append(slot).append(": ").append(loadedStack).append(" against ").append(liveStack).append(';');
            }
        }
        helper.assertTrue(diff.isEmpty(), "The loaded golem holds the pouch it had, the slots differ:" + diff);
        helper.assertTrue(Objects.equals(loadedGolem.getCraftRun(), golem.getCraftRun()), "The loaded golem keeps its run");
    }

    /**
     * A full output chest: the batch's glass has no room, so the golem keeps it in its pouch and nothing is lost, and when a stack leaves the chest the
     * glass is delivered.
     */
    public static void fullOutputChestKeepsGlassThenTakesItWhenRoomAppears(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        ItemStack[] stones = new ItemStack[27];
        for (int i = 0; i < stones.length; i++) {
            stones[i] = new ItemStack(Items.STONE, 64);
        }
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 2), stones);
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, tablet(helper, vanillaGlass()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopMachineRunGameTests.workshopWithFurnace(helper, golem, player);
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        WorkshopMachineRunGameTests.furnace(helper).setItem(0, new ItemStack(Items.SAND, 2));
        GlobalPos machine = GlobalPos.of(level.dimension(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS));
        Workshops.of(level).putBatch(MachineBatch.started(workshop.id(), machine,
                new CraftPurpose.Stock(helper.absolutePos(WorkshopMachineRunGameTests.CHEST_POS)), vanillaGlass(), 2));

        helper.onEachTick(() -> assertSandAndGlass(helper, workshop.id(), player, 2));
        // The vanilla furnace smelts one glass in 200 ticks, so two glass take about 400 ticks; the check comes after them
        helper.runAfterDelay(450, () -> {
            // The first glass went to the golem while the furnace still smelted; the golem now holds it and waits for room, so it does not collect the
            // second glass, which stays in the furnace's output until the golem is free. Nothing is lost, and nothing goes into the full chest.
            helper.assertTrue(glassIn(helper) == 0, "The full chest takes no glass, it holds " + glassIn(helper));
            int held = countItem(helper, player, Items.GLASS);
            helper.assertTrue(held == 2, "The two glass are kept, not lost: " + held + " of 2, batches " + Workshops.of(level).batchesOf(workshop.id())
                    + ", golem run " + golem.getCraftRun());
            Container chest = (Container) level.getBlockEntity(helper.absolutePos(WorkshopMachineRunGameTests.CHEST_POS));
            chest.setItem(0, ItemStack.EMPTY);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(glassIn(helper) == 2, "With room, the two glass are delivered, the chest holds " + glassIn(helper));
        });
    }
}
