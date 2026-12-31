// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStorage;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageJob;
import com.klikli_dev.principiamagica.content.golem.menu.GolemCommands;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkReservations;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.network.messages.MessageSetCraftTarget;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests for PRINCIPIA-81: crafting golems without an order board crafting an amount set on the golem itself.
 */
public class SelfCraftingGameTests {

    private static final BlockPos SUPPLY_POS = new BlockPos(0, 2, 2);
    private static final BlockPos DEPOSIT_POS = new BlockPos(2, 2, 2);
    private static final BlockPos MAT_POS = new BlockPos(1, 2, 1);
    private static final BlockPos FURNACE_POS = new BlockPos(1, 2, 3);
    private static final BlockPos BOARD_POS = new BlockPos(3, 2, 3);
    private static final BlockPos GOLEM_POS = new BlockPos(1, 2, 2);

    private static void setupFloor(GameTestHelper helper) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 2, z), Blocks.AIR);
                helper.setBlock(new BlockPos(x, 3, z), Blocks.AIR);
            }
        }
    }

    private static ItemStack planksTablet(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper, Items.OAK_LOG, null, null, null, null, null, null, null, null);
    }

    private static MachineRecipe ironRecipe() {
        return new MachineRecipe(
                BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE),
                List.of(new MachineRecipe.Input(new ItemStack(Items.RAW_IRON), 1)),
                new ItemStack(Items.IRON_INGOT, 1),
                Optional.empty(),
                Optional.empty());
    }

    private static ItemStack ironTablet() {
        ItemStack tablet = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        RecipeTabletItem.writeMachine(tablet, ironRecipe());
        return tablet;
    }

    private static MachineRecipe timedIronRecipe(int seconds) {
        return new MachineRecipe(
                BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE),
                List.of(new MachineRecipe.Input(new ItemStack(Items.RAW_IRON), 1)),
                new ItemStack(Items.IRON_INGOT, 1),
                Optional.of(seconds),
                Optional.empty());
    }

    private static ItemStack timedIronTablet(int seconds) {
        ItemStack tablet = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        RecipeTabletItem.writeMachine(tablet, timedIronRecipe(seconds));
        return tablet;
    }

    private static MachineBatch ironBatch(GolemEntity golem, GameTestHelper helper, int crafts) {
        return MachineBatch.started(golem.getUUID(), GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(FURNACE_POS)),
                new CraftPurpose.Self(helper.absolutePos(DEPOSIT_POS)), ironRecipe(), crafts);
    }

    /**
     * @return the raw iron and iron ingots everywhere the golem's iron can be: both chests, the pouch, the furnace's input and output, and the item
     * entities in the test area
     */
    private static int ironTotal(GameTestHelper helper, GolemEntity golem, FurnaceBlockEntity furnace) {
        int total = countInChest(helper, SUPPLY_POS, Items.RAW_IRON) + countInChest(helper, SUPPLY_POS, Items.IRON_INGOT)
                + countInChest(helper, DEPOSIT_POS, Items.RAW_IRON) + countInChest(helper, DEPOSIT_POS, Items.IRON_INGOT)
                + golem.getPouch().count(stack -> stack.is(Items.RAW_IRON) || stack.is(Items.IRON_INGOT));
        for (int slot : new int[]{0, 2}) {
            if (furnace.getItem(slot).is(Items.RAW_IRON) || furnace.getItem(slot).is(Items.IRON_INGOT)) {
                total += furnace.getItem(slot).getCount();
            }
        }
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(golem.blockPosition()).inflate(8))) {
            if (entity.getItem().is(Items.RAW_IRON) || entity.getItem().is(Items.IRON_INGOT)) {
                total += entity.getItem().getCount();
            }
        }
        return total;
    }

    /**
     * A lone golem waits for its linked furnace without fuel, shows the neutral machine-busy status naming the furnace, and releases its batch when
     * the machine is unlinked: the batch and the golem are free at once, the raw iron stays in the furnace for the player, and nothing is lost or
     * duplicated.
     */
    public static void loneGolemWaitingNamesMachineAndReleasesOnUnlink(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, ironTablet());
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        BlockPos absFurnace = helper.absolutePos(FURNACE_POS);
        FurnaceBlockEntity furnace = helper.getBlockEntity(FURNACE_POS, FurnaceBlockEntity.class);
        golem.setWorkstation(absFurnace);
        chestAt(helper, SUPPLY_POS).setItem(0, new ItemStack(Items.RAW_IRON, 1));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 1, false), "Amount 1 accepted");

        boolean[] sawWaiting = {false};
        boolean[] acted = {false};
        helper.onEachTick(() -> {
            helper.assertTrue(ironTotal(helper, golem, furnace) == 1, "One iron is conserved at every tick");
            if (acted[0]) {
                return;
            }
            if (golem.getOwnBatch() != null && golem.getStatus() == GolemStatus.WAITING_MACHINE && golem.getMissing().is(Items.FURNACE)) {
                sawWaiting[0] = true;
            }
            if (!sawWaiting[0] || golem.getOwnBatch() == null) {
                return;
            }
            acted[0] = true;
            helper.assertTrue(furnace.getItem(0).is(Items.RAW_IRON) && furnace.getItem(0).getCount() == 1,
                    "The furnace holds the raw iron, it holds " + furnace.getItem(0));
            GlobalPos key = GlobalPos.of(helper.getLevel().dimension(), absFurnace);
            golem.setWorkstation(null);
            helper.assertTrue(golem.getOwnBatch() == null, "Unlinking the machine releases the batch at once");
            helper.assertTrue(!MachineBatches.machineOccupied(helper.getLevel(), key, UUID.randomUUID()), "The machine is free again");
            helper.runAfterDelay(40, () -> {
                helper.assertTrue(golem.getOwnBatch() == null, "No batch comes back");
                helper.assertTrue(furnace.getItem(0).is(Items.RAW_IRON) && furnace.getItem(0).getCount() == 1,
                        "The released raw iron stays in the furnace for the player, it holds " + furnace.getItem(0));
                helper.assertTrue(ironTotal(helper, golem, furnace) == 1, "One iron is still conserved");
                helper.assertTrue(countInChest(helper, DEPOSIT_POS, Items.IRON_INGOT) == 0, "Nothing is delivered");
                helper.succeed();
            });
        });
    }

    /**
     * Linking another place releases the lone golem's active batch at once: the old furnace keeps its raw iron for the player and the machine is
     * free; nothing is lost or duplicated.
     */
    public static void loneGolemBatchReleasesOnRelink(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, ironTablet());
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        BlockPos absFurnace = helper.absolutePos(FURNACE_POS);
        FurnaceBlockEntity furnace = helper.getBlockEntity(FURNACE_POS, FurnaceBlockEntity.class);
        golem.setWorkstation(absFurnace);
        chestAt(helper, SUPPLY_POS).setItem(0, new ItemStack(Items.RAW_IRON, 1));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 1, false), "Amount 1 accepted");

        boolean[] acted = {false};
        helper.onEachTick(() -> {
            helper.assertTrue(ironTotal(helper, golem, furnace) == 1, "One iron is conserved at every tick");
            if (acted[0] || golem.getOwnBatch() == null) {
                return;
            }
            acted[0] = true;
            helper.assertTrue(furnace.getItem(0).is(Items.RAW_IRON) && furnace.getItem(0).getCount() == 1,
                    "The furnace holds the raw iron, it holds " + furnace.getItem(0));
            GlobalPos key = GlobalPos.of(helper.getLevel().dimension(), absFurnace);
            golem.setWorkstation(helper.absolutePos(MAT_POS));
            helper.assertTrue(golem.getOwnBatch() == null, "Linking another place releases the batch at once");
            helper.assertTrue(!MachineBatches.machineOccupied(helper.getLevel(), key, UUID.randomUUID()), "The old machine is free again");
            helper.runAfterDelay(40, () -> {
                helper.assertTrue(golem.getOwnBatch() == null, "No batch comes back");
                helper.assertTrue(furnace.getItem(0).is(Items.RAW_IRON) && furnace.getItem(0).getCount() == 1,
                        "The released raw iron stays in the old furnace for the player, it holds " + furnace.getItem(0));
                helper.assertTrue(ironTotal(helper, golem, furnace) == 1, "One iron is still conserved");
                helper.succeed();
            });
        });
    }

    /**
     * The player setting the amount to 0 releases the lone golem's batch at once while the machine stays linked: the item stays in the furnace, and
     * the existing idle collection brings the result the furnace makes later to storage. Nothing is lost or duplicated.
     */
    public static void loneGolemBatchReleasesWhenPlayerSetsAmountZero(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, ironTablet());
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        BlockPos absFurnace = helper.absolutePos(FURNACE_POS);
        FurnaceBlockEntity furnace = helper.getBlockEntity(FURNACE_POS, FurnaceBlockEntity.class);
        golem.setWorkstation(absFurnace);
        chestAt(helper, SUPPLY_POS).setItem(0, new ItemStack(Items.RAW_IRON, 1));
        furnace.setItem(1, new ItemStack(Items.COAL, 1));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 1, false), "Amount 1 accepted");

        boolean[] released = {false};
        helper.onEachTick(() -> helper.assertTrue(ironTotal(helper, golem, furnace) == 1, "One iron is conserved at every tick"));
        helper.succeedWhen(() -> {
            if (!released[0] && golem.getOwnBatch() != null) {
                released[0] = true;
                helper.assertTrue(MessageSetCraftTarget.apply(golem, 0, false), "The player sets the amount to 0");
                helper.assertTrue(golem.getOwnBatch() == null, "Setting the amount to 0 releases the batch at once");
                helper.assertTrue(golem.getCraftAmount() == 0, "The amount is 0");
                helper.assertTrue(!furnace.getItem(0).isEmpty() || !furnace.getItem(2).isEmpty(),
                        "The released item stays in the furnace for the player, it holds " + furnace.getItem(0) + " / " + furnace.getItem(2));
            }
            helper.assertTrue(released[0], "The batch reached the furnace before the player stopped the golem");
            helper.assertTrue(countInChest(helper, SUPPLY_POS, Items.IRON_INGOT) + countInChest(helper, DEPOSIT_POS, Items.IRON_INGOT) == 1,
                    "The later result is brought to storage by the idle collection, chests hold "
                            + countInChest(helper, SUPPLY_POS, Items.IRON_INGOT) + " + " + countInChest(helper, DEPOSIT_POS, Items.IRON_INGOT));
            helper.assertTrue(furnace.getItem(2).isEmpty(), "The furnace's output is emptied, it holds " + furnace.getItem(2));
            helper.assertTrue(ironTotal(helper, golem, furnace) == 1, "One iron is still conserved");
        });
    }

    /**
     * The amount counting down to 0 by itself as results are delivered does not release the batch: the golem keeps its batch, the machine stays
     * occupied for other lone golems, and the golem still collects the results the machine gives later. Nothing is lost or duplicated.
     */
    public static void loneGolemCountdownToZeroDoesNotReleaseBatch(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, ironTablet());
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        BlockPos absFurnace = helper.absolutePos(FURNACE_POS);
        FurnaceBlockEntity furnace = helper.getBlockEntity(FURNACE_POS, FurnaceBlockEntity.class);
        golem.setWorkstation(absFurnace);
        golem.setCraftTarget(1, false);
        golem.setOwnBatch(ironBatch(golem, helper, 1));
        furnace.setItem(0, new ItemStack(Items.RAW_IRON, 1));
        furnace.setItem(1, new ItemStack(Items.COAL, 1));
        GlobalPos key = GlobalPos.of(helper.getLevel().dimension(), absFurnace);

        helper.onEachTick(() -> helper.assertTrue(ironTotal(helper, golem, furnace) == 1, "One iron is conserved at every tick"));
        golem.recordSelfDelivered(1);
        helper.assertTrue(golem.getCraftAmount() == 0, "The amount counted down to 0");
        helper.assertTrue(golem.getOwnBatch() != null, "Counting down to 0 does not release the batch");
        helper.assertTrue(MachineBatches.machineOccupied(helper.getLevel(), key, UUID.randomUUID()),
                "The machine stays occupied while the batch still owes results");
        helper.succeedWhen(() -> {
            helper.assertTrue(golem.getOwnBatch() == null, "The batch ends once its result is collected");
            helper.assertTrue(countInChest(helper, SUPPLY_POS, Items.IRON_INGOT) + countInChest(helper, DEPOSIT_POS, Items.IRON_INGOT) == 1,
                    "The golem still collects the result and it reaches storage");
            helper.assertTrue(ironTotal(helper, golem, furnace) == 1, "One iron is still conserved");
        });
    }

    /**
     * A picked-up lone golem keeps its batch on the golem item, yet the machine is not blocked for other golems while the golem is an item, and the
     * items stay in the furnace. Nothing is lost or duplicated.
     */
    public static void pickedUpLoneGolemDoesNotBlockMachine(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, ironTablet());
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        BlockPos absFurnace = helper.absolutePos(FURNACE_POS);
        FurnaceBlockEntity furnace = helper.getBlockEntity(FURNACE_POS, FurnaceBlockEntity.class);
        golem.setWorkstation(absFurnace);
        chestAt(helper, SUPPLY_POS).setItem(0, new ItemStack(Items.RAW_IRON, 1));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 1, false), "Amount 1 accepted");
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);

        boolean[] acted = {false};
        helper.onEachTick(() -> {
            helper.assertTrue(ironTotal(helper, golem, furnace) == 1, "One iron is conserved at every tick");
            if (acted[0] || golem.getOwnBatch() == null) {
                return;
            }
            acted[0] = true;
            GlobalPos key = GlobalPos.of(helper.getLevel().dimension(), absFurnace);
            helper.assertTrue(StylusItem.pickUp(owner, golem), "The owner picks up the lone golem");
            helper.assertTrue(!MachineBatches.machineOccupied(helper.getLevel(), key, UUID.randomUUID()),
                    "A picked-up golem's batch does not block the machine for others");
            helper.assertTrue(furnace.getItem(0).is(Items.RAW_IRON) && furnace.getItem(0).getCount() == 1,
                    "The raw iron stays in the furnace, it holds " + furnace.getItem(0));
            helper.runAfterDelay(40, () -> {
                helper.assertTrue(furnace.getItem(0).is(Items.RAW_IRON) && furnace.getItem(0).getCount() == 1,
                        "The raw iron stays in the furnace, it holds " + furnace.getItem(0));
                helper.assertTrue(ironTotal(helper, golem, furnace) == 1, "One iron is still conserved");
                helper.succeed();
            });
        });
    }

    /**
     * A killed lone golem drops its tablet and pouch, releases its batch, and leaves the machine free; the items in the furnace stay for the player.
     * Nothing is lost or duplicated.
     */
    public static void killedLoneGolemReleasesMachine(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, ironTablet());
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        BlockPos absFurnace = helper.absolutePos(FURNACE_POS);
        FurnaceBlockEntity furnace = helper.getBlockEntity(FURNACE_POS, FurnaceBlockEntity.class);
        golem.setWorkstation(absFurnace);
        chestAt(helper, SUPPLY_POS).setItem(0, new ItemStack(Items.RAW_IRON, 1));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 1, false), "Amount 1 accepted");

        boolean[] acted = {false};
        helper.onEachTick(() -> {
            if (acted[0] || golem.getOwnBatch() == null) {
                return;
            }
            acted[0] = true;
            GlobalPos key = GlobalPos.of(helper.getLevel().dimension(), absFurnace);
            golem.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), Float.MAX_VALUE);
            helper.assertTrue(golem.getOwnBatch() == null, "A killed golem releases its batch");
            helper.assertTrue(!MachineBatches.machineOccupied(helper.getLevel(), key, UUID.randomUUID()),
                    "A killed golem's batch does not block the machine");
            helper.assertTrue(furnace.getItem(0).is(Items.RAW_IRON) && furnace.getItem(0).getCount() == 1,
                    "The raw iron stays in the furnace for the player, it holds " + furnace.getItem(0));
            helper.runAfterDelay(40, () -> {
                int total = furnace.getItem(0).getCount() + countInChest(helper, SUPPLY_POS, Items.RAW_IRON)
                        + countInChest(helper, DEPOSIT_POS, Items.RAW_IRON);
                for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(golem.blockPosition()).inflate(8))) {
                    if (entity.getItem().is(Items.RAW_IRON)) {
                        total += entity.getItem().getCount();
                    }
                }
                helper.assertTrue(total == 1, "One raw iron is conserved, there are " + total);
                helper.succeed();
            });
        });
    }

    private static GolemEntity spawnLoneCrafter(GameTestHelper helper, ItemStack tablet) {
        setupFloor(helper);
        helper.setBlock(SUPPLY_POS, Blocks.CHEST);
        helper.setBlock(DEPOSIT_POS, Blocks.CHEST);
        List<ContainerLink> links = List.of(
                new ContainerLink(helper.absolutePos(SUPPLY_POS), Direction.UP, ContainerRole.SUPPLY),
                new ContainerLink(helper.absolutePos(DEPOSIT_POS), Direction.UP, ContainerRole.DEPOSIT)
        );
        return CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, tablet);
    }

    private static ChestBlockEntity chestAt(GameTestHelper helper, BlockPos rel) {
        return helper.getBlockEntity(rel, ChestBlockEntity.class);
    }

    private static int countInChest(GameTestHelper helper, BlockPos rel, Item item) {
        ChestBlockEntity chest = chestAt(helper, rel);
        int count = 0;
        for (int i = 0; i < chest.getContainerSize(); i++) {
            ItemStack stack = chest.getItem(i);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /** Setting amount 8 planks (step 4) crafts 2 logs -> 8 planks, counts down to 0, stops, and conserves items. */
    public static void countsDownToZero(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, planksTablet(helper));
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        golem.setWorkstation(helper.absolutePos(MAT_POS));
        chestAt(helper, SUPPLY_POS).setItem(0, new ItemStack(Items.OAK_LOG, 10));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 8, false), "Amount 8 must be accepted for output step 4");

        helper.runAfterDelay(599, () -> {
            int planks = countInChest(helper, DEPOSIT_POS, Items.OAK_PLANKS);
            int logs = countInChest(helper, SUPPLY_POS, Items.OAK_LOG);
            helper.assertTrue(planks == 8, "Expected exactly 8 planks delivered, got " + planks);
            helper.assertTrue(logs == 8, "Expected exactly 8 logs left (2 consumed), got " + logs);
            helper.assertTrue(golem.getCraftAmount() == 0, "Expected craftAmount to reach 0, got " + golem.getCraftAmount());
            helper.succeed();
        });
    }

    /** Unlimited mode keeps crafting across multiple batches until ingredients run out. */
    public static void unlimitedCraftsUntilEmpty(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, planksTablet(helper));
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        golem.setWorkstation(helper.absolutePos(MAT_POS));
        chestAt(helper, SUPPLY_POS).setItem(0, new ItemStack(Items.OAK_LOG, 3));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 0, true), "Unlimited should be accepted");

        helper.runAfterDelay(599, () -> {
            int planks = countInChest(helper, DEPOSIT_POS, Items.OAK_PLANKS);
            int logs = countInChest(helper, SUPPLY_POS, Items.OAK_LOG);
            helper.assertTrue(planks == 12, "Expected 12 planks from 3 logs, got " + planks);
            helper.assertTrue(logs == 0, "Expected 0 logs left, got " + logs);
            helper.assertTrue(golem.isCraftUnlimited(), "Unlimited must stay on when ingredients run out");
            helper.succeed();
        });
    }

    /** Missing ingredients waits and reports MISSING_INGREDIENT, then resumes automatically when restocked. */
    public static void waitsAndResumesOnIngredients(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, planksTablet(helper));
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        golem.setWorkstation(helper.absolutePos(MAT_POS));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 4, false), "Amount 4 accepted");

        helper.runAfterDelay(80, () -> {
            helper.assertTrue(golem.getStatus() == GolemStatus.MISSING_INGREDIENT,
                    "Expected MISSING_INGREDIENT, got " + golem.getStatus());
            chestAt(helper, SUPPLY_POS).setItem(0, new ItemStack(Items.OAK_LOG, 1));
        });

        helper.runAfterDelay(599, () -> {
            helper.assertTrue(countInChest(helper, DEPOSIT_POS, Items.OAK_PLANKS) == 4, "Should resume and deliver 4 planks");
            helper.assertTrue(golem.getCraftAmount() == 0, "Craft amount should reach 0");
            helper.succeed();
        });
    }

    /** Bench recipes without a board require a linked work mat; without one the golem reports NO_MAT and crafts nothing. */
    public static void requiresWorkMatWithoutBoard(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, planksTablet(helper));
        chestAt(helper, SUPPLY_POS).setItem(0, new ItemStack(Items.OAK_LOG, 4));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 4, false), "Amount 4 accepted");

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(golem.getStatus() == GolemStatus.NO_MAT, "Expected NO_MAT status, got " + golem.getStatus());
            helper.assertTrue(countInChest(helper, DEPOSIT_POS, Items.OAK_PLANKS) == 0, "Must not craft without a work mat");
            helper.assertTrue(countInChest(helper, SUPPLY_POS, Items.OAK_LOG) == 4, "Must not consume logs without a work mat");
            helper.succeed();
        });
    }

    /** When the linked work mat is reserved by another entity, the lone golem waits with MAT_BUSY. */
    public static void waitsWhenMatBusy(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, planksTablet(helper));
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        BlockPos absMat = helper.absolutePos(MAT_POS);
        golem.setWorkstation(absMat);
        chestAt(helper, SUPPLY_POS).setItem(0, new ItemStack(Items.OAK_LOG, 4));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 4, false), "Amount 4 accepted");

        UUID other = UUID.randomUUID();
        helper.onEachTick(() -> WorkReservations.tryReserve(helper.getLevel(), absMat, other, 40));

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(countInChest(helper, DEPOSIT_POS, Items.OAK_PLANKS) == 0, "Must wait while mat is busy");
            helper.assertTrue(golem.getStatus() == GolemStatus.MAT_BUSY || golem.activeBlocker() == GolemStatus.MAT_BUSY,
                    "Expected MAT_BUSY while mat is reserved, got " + golem.getStatus());
            WorkReservations.release(helper.getLevel(), absMat, other);
            helper.succeed();
        });
    }

    /** Full deposit chest waits without losing items and reports STORAGE_FULL or NO_ROOM, then resumes when emptied. */
    public static void waitsWhenChestFull(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, planksTablet(helper));
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        golem.setWorkstation(helper.absolutePos(MAT_POS));
        chestAt(helper, SUPPLY_POS).setItem(0, new ItemStack(Items.OAK_LOG, 1));
        ChestBlockEntity deposit = chestAt(helper, DEPOSIT_POS);
        for (int i = 0; i < deposit.getContainerSize(); i++) {
            deposit.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
        }
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 4, false), "Amount 4 accepted");

        helper.runAfterDelay(260, () -> {
            helper.assertTrue(golem.getCraftAmount() == 4, "Amount must stay 4 while chest is full, got " + golem.getCraftAmount());
            helper.assertTrue(golem.getStatus() == GolemStatus.STORAGE_FULL || golem.getStatus() == GolemStatus.NO_ROOM,
                    "Expected STORAGE_FULL or NO_ROOM, got " + golem.getStatus());
            for (int i = 0; i < deposit.getContainerSize(); i++) {
                deposit.setItem(i, ItemStack.EMPTY);
            }
        });

        helper.runAfterDelay(650, () -> {
            helper.assertTrue(countInChest(helper, DEPOSIT_POS, Items.OAK_PLANKS) == 4, "Should resume and deliver 4 planks after chest emptied");
            helper.assertTrue(golem.getCraftAmount() == 0, "Expected craftAmount to reach 0 after delivery, got " + golem.getCraftAmount());
            helper.succeed();
        });
    }

    /** Furnace recipe with no fuel keeps its batch, never inserts fuel, then finishes when player adds fuel. */
    public static void machineWaitsForFuelThenCompletes(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, ironTablet());
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        golem.setWorkstation(helper.absolutePos(FURNACE_POS));
        chestAt(helper, SUPPLY_POS).setItem(0, new ItemStack(Items.RAW_IRON, 1));
        chestAt(helper, SUPPLY_POS).setItem(1, new ItemStack(Items.COAL, 4));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 1, false), "Amount 1 accepted for furnace output 1");

        helper.runAfterDelay(200, () -> {
            FurnaceBlockEntity furnace = helper.getBlockEntity(FURNACE_POS, FurnaceBlockEntity.class);
            helper.assertTrue(furnace.getItem(1).isEmpty(), "Lone golem must NEVER insert fuel into furnace");
            helper.assertTrue(countInChest(helper, SUPPLY_POS, Items.COAL) == 4, "Coal must stay untouched in supply chest");
            furnace.setItem(1, new ItemStack(Items.COAL, 1));
        });

        helper.runAfterDelay(700, () -> {
            helper.assertTrue(countInChest(helper, DEPOSIT_POS, Items.IRON_INGOT) == 1, "Expected 1 iron ingot delivered after fuel added");
            helper.assertTrue(golem.getCraftAmount() == 0, "Expected craftAmount to reach 0");
            helper.succeed();
        });
    }

    /**
     * Clearing rules: tablet change, tablet remove, axiom remove, linking another place and joining a board clear amount/unlimited and release any
     * own machine batch, so neither golem nor machine stays blocked.
     */
    public static void clearingRules(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, planksTablet(helper));
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        BlockPos absFurnace = helper.absolutePos(FURNACE_POS);
        MachineBatch batch = MachineBatch.started(golem.getUUID(), GlobalPos.of(helper.getLevel().dimension(), absFurnace),
                new CraftPurpose.Self(helper.absolutePos(DEPOSIT_POS)),
                new MachineRecipe(BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE), List.of(new MachineRecipe.Input(new ItemStack(Items.RAW_IRON), 1)),
                        new ItemStack(Items.IRON_INGOT, 1), Optional.empty(), Optional.empty()), 1);
        golem.setWorkstation(absFurnace);
        golem.setOwnBatch(batch);
        golem.setCraftTarget(8, true);

        // Tablet remove
        golem.takeTablet();
        helper.assertTrue(golem.getCraftAmount() == 0 && !golem.isCraftUnlimited(), "Removing tablet must clear target");
        helper.assertTrue(golem.getOwnBatch() == null, "Removing tablet must release ownBatch");

        // Tablet change
        golem.setWorkstation(absFurnace);
        golem.setTablet(planksTablet(helper));
        golem.setOwnBatch(batch);
        golem.setCraftTarget(12, true);
        golem.putTablet(ironTablet());
        helper.assertTrue(golem.getCraftAmount() == 0 && !golem.isCraftUnlimited(), "Changing tablet must clear target");
        helper.assertTrue(golem.getOwnBatch() == null, "Changing tablet must release ownBatch");

        // Linking another place releases the batch, and unlinking releases it too
        golem.setOwnBatch(batch);
        golem.setWorkstation(helper.absolutePos(MAT_POS));
        helper.assertTrue(golem.getOwnBatch() == null, "Linking another workstation must release ownBatch");
        golem.setOwnBatch(batch);
        golem.setWorkstation(null);
        helper.assertTrue(golem.getOwnBatch() == null, "Unlinking the machine must release ownBatch");

        // Axiom removal
        golem.setWorkstation(absFurnace);
        golem.setOwnBatch(batch);
        golem.setCraftTarget(4, true);
        golem.takeJob();
        helper.assertTrue(golem.getCraftAmount() == 0 && !golem.isCraftUnlimited(), "Removing crafting axiom must clear target");
        helper.assertTrue(golem.getOwnBatch() == null, "Removing crafting axiom must release ownBatch");

        // Joining a board clears amount, unlimited, and workstation and releases ownBatch
        GolemEntity boardGolem = spawnLoneCrafter(helper, planksTablet(helper));
        helper.setBlock(BOARD_POS, BlockRegistry.ORDER_BOARD.get());
        boardGolem.setWorkstation(absFurnace);
        boardGolem.setOwnBatch(batch);
        boardGolem.setCraftTarget(8, true);
        ServerPlayer player = MockPlayers.serverPlayer(helper, GameType.SURVIVAL);
        boardGolem.setOwnerUUID(player.getUUID());
        WorkshopBoards.ConnectResult result = WorkshopBoards.connect(player, helper.getLevel(), helper.absolutePos(BOARD_POS), boardGolem);
        helper.assertTrue(result == WorkshopBoards.ConnectResult.CONNECTED_DISCARDED, "Expected CONNECTED_DISCARDED, got " + result);
        helper.assertTrue(boardGolem.getCraftAmount() == 0 && !boardGolem.isCraftUnlimited(), "Joining board must clear target");
        helper.assertTrue(boardGolem.getWorkstation() == null, "Joining board must clear workstation");
        helper.assertTrue(boardGolem.getOwnBatch() == null, "Joining board must release ownBatch");
        helper.succeed();
    }

    /** Save/reload and pickup/restore preserve amount, unlimited, workstation, and ownBatch. */
    public static void saveReloadAndPickupPreserveState(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, planksTablet(helper));
        BlockPos absMat = helper.absolutePos(MAT_POS);
        golem.setWorkstation(absMat);
        golem.setCraftTarget(12, true);
        MachineBatch batch = MachineBatch.started(golem.getUUID(), GlobalPos.of(helper.getLevel().dimension(), absMat),
                new CraftPurpose.Self(helper.absolutePos(DEPOSIT_POS)),
                new MachineRecipe(BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE), List.of(new MachineRecipe.Input(new ItemStack(Items.RAW_IRON), 1)),
                        new ItemStack(Items.IRON_INGOT, 1), Optional.empty(), Optional.empty()), 1);
        golem.setOwnBatch(batch);

        // Save/load round-trip
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        golem.saveWithoutId(output);
        GolemEntity loaded = EntityTypeRegistry.GOLEM.get().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        helper.assertTrue(loaded != null, "Failed to create loaded golem");
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), output.buildResult()));
        helper.assertTrue(loaded.getCraftAmount() == 12, "Saved craftAmount mismatch");
        helper.assertTrue(loaded.isCraftUnlimited(), "Saved craftUnlimited mismatch");
        helper.assertTrue(absMat.equals(loaded.getWorkstation()), "Saved workstation mismatch");
        helper.assertTrue(loaded.getOwnBatch() != null && loaded.getOwnBatch().claim() == 1, "Saved ownBatch mismatch");

        // Pickup/restore round-trip
        GolemStorage snapshot = GolemStorage.capture(golem);
        GolemEntity placed = EntityTypeRegistry.GOLEM.get().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        helper.assertTrue(placed != null, "Failed to create placed golem");
        snapshot.restoreTo(placed);
        helper.assertTrue(placed.getCraftAmount() == 12, "Picked-up craftAmount mismatch");
        helper.assertTrue(placed.isCraftUnlimited(), "Picked-up craftUnlimited mismatch");
        helper.assertTrue(absMat.equals(placed.getWorkstation()), "Picked-up workstation mismatch");
        helper.assertTrue(placed.getOwnBatch() != null && placed.getOwnBatch().claim() == 1, "Picked-up ownBatch mismatch");
        helper.succeed();
    }

    /** Server-side validation rejects invalid bounds, step sizes, non-crafting golems, non-owners, too-far players, and board golems. */
    public static void serverValidationRejectsBadTargets(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, planksTablet(helper));
        ServerPlayer owner = MockPlayers.serverPlayer(helper, GameType.SURVIVAL);
        owner.setPos(golem.getX(), golem.getY(), golem.getZ());
        golem.setOwnerUUID(owner.getUUID());
        helper.assertTrue(GolemCommands.findOwnedGolem(owner, golem.getId()).isPresent(), "Owner in range must be accepted");

        ServerPlayer stranger = MockPlayers.serverPlayer(helper, GameType.SURVIVAL);
        stranger.setPos(golem.getX(), golem.getY(), golem.getZ());
        helper.assertTrue(GolemCommands.findOwnedGolem(stranger, golem.getId()).isEmpty(), "Non-owner must be rejected");

        owner.setPos(golem.getX() + 100.0, golem.getY(), golem.getZ());
        helper.assertTrue(GolemCommands.findOwnedGolem(owner, golem.getId()).isEmpty(), "Player too far must be rejected");
        owner.setPos(golem.getX(), golem.getY(), golem.getZ());

        helper.assertTrue(!MessageSetCraftTarget.apply(golem, -4, false), "Negative amount must be rejected");
        helper.assertTrue(!MessageSetCraftTarget.apply(golem, GolemEntity.MAX_CRAFT_AMOUNT + 4, false), "Over-max amount must be rejected");
        helper.assertTrue(!MessageSetCraftTarget.apply(golem, 5, false), "Non-multiple of output step 4 must be rejected");
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 8, false), "Valid multiple of 4 must be accepted");

        // Non-crafting golem
        GolemEntity storage = EntityTypeRegistry.GOLEM.get().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        storage.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD).withJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(StorageJob.KEY).orElseThrow()));
        helper.getLevel().addFreshEntity(storage);
        helper.assertTrue(!MessageSetCraftTarget.apply(storage, 4, false), "Non-crafting golem must reject craft target");

        // Golem on an order board
        helper.setBlock(BOARD_POS, BlockRegistry.ORDER_BOARD.get());
        helper.assertTrue(WorkshopBoards.connect(owner, helper.getLevel(), helper.absolutePos(BOARD_POS), golem)
                == WorkshopBoards.ConnectResult.CONNECTED_DISCARDED, "Expected CONNECTED_DISCARDED");
        helper.assertTrue(!MessageSetCraftTarget.apply(golem, 4, false), "Golem on a board must reject craft target");
        helper.succeed();
    }

    /** Self amount runs before seal stock when both exist, without overproduction. */
    public static void selfAmountRunsBeforeSealStock(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, planksTablet(helper));
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        golem.setWorkstation(helper.absolutePos(MAT_POS));
        chestAt(helper, SUPPLY_POS).setItem(0, new ItemStack(Items.OAK_LOG, 1));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 4, false), "Amount 4 accepted");

        // Also put a Clay Seal with stock target 8 on deposit chest; with only 1 log, self (4) must complete to 0 first
        CraftingGameTests.sortedChest(helper, DEPOSIT_POS, CraftingGameTests.stock(new Item[]{Items.OAK_PLANKS}, 8));

        helper.runAfterDelay(599, () -> {
            int planks = countInChest(helper, DEPOSIT_POS, Items.OAK_PLANKS);
            helper.assertTrue(golem.getCraftAmount() == 0, "Self amount should complete to 0 first");
            helper.assertTrue(planks == 4, "Expected exactly 4 planks from 1 log with no overproduction; got " + planks);
            helper.succeed();
        });
    }

    /** Output step follows recipe output size and rejects non-multiples / out-of-bounds values. */
    public static void outputStepsAndBounds(GameTestHelper helper) {
        GolemEntity planksGolem = spawnLoneCrafter(helper, planksTablet(helper));
        helper.assertTrue(planksGolem.craftOutputStep() == 4, "Planks step must be 4");
        helper.assertTrue(!MessageSetCraftTarget.apply(planksGolem, 1, false), "1 must be rejected for step 4");
        helper.assertTrue(!MessageSetCraftTarget.apply(planksGolem, 2, false), "2 must be rejected for step 4");
        helper.assertTrue(!MessageSetCraftTarget.apply(planksGolem, 3, false), "3 must be rejected for step 4");
        helper.assertTrue(MessageSetCraftTarget.apply(planksGolem, 0, false), "0 must be accepted");
        helper.assertTrue(MessageSetCraftTarget.apply(planksGolem, 4, false), "4 must be accepted");
        helper.assertTrue(MessageSetCraftTarget.apply(planksGolem, GolemEntity.MAX_CRAFT_AMOUNT, false), "4096 must be accepted");
        helper.assertTrue(!MessageSetCraftTarget.apply(planksGolem, GolemEntity.MAX_CRAFT_AMOUNT + 4, false), "4100 must be rejected");

        GolemEntity ironGolem = spawnLoneCrafter(helper, ironTablet());
        helper.assertTrue(ironGolem.craftOutputStep() == 1, "Iron ingot step must be 1");
        helper.assertTrue(MessageSetCraftTarget.apply(ironGolem, 3, false), "3 must be accepted for step 1");
        helper.succeed();
    }

    /** Furnace happy path: smelts with pre-supplied fuel, delivers 1 ingot, counts down to 0, never touches supply chest coal. */
    public static void machineFurnaceHappyPath(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, ironTablet());
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        FurnaceBlockEntity furnace = helper.getBlockEntity(FURNACE_POS, FurnaceBlockEntity.class);
        furnace.setItem(1, new ItemStack(Items.COAL, 1));
        golem.setWorkstation(helper.absolutePos(FURNACE_POS));
        chestAt(helper, SUPPLY_POS).setItem(0, new ItemStack(Items.RAW_IRON, 1));
        chestAt(helper, SUPPLY_POS).setItem(1, new ItemStack(Items.COAL, 4));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 1, false), "Amount 1 accepted");

        helper.runAfterDelay(550, () -> {
            helper.assertTrue(countInChest(helper, DEPOSIT_POS, Items.IRON_INGOT) == 1, "Expected 1 iron ingot delivered");
            helper.assertTrue(countInChest(helper, SUPPLY_POS, Items.COAL) == 4, "Supply chest coal must remain untouched");
            helper.assertTrue(golem.getCraftAmount() == 0, "Expected craftAmount to reach 0");
            helper.succeed();
        });
    }

    /** Death mid-run drops tablet and pouch items without duplication and unregisters ownBatch. */
    public static void deathMidRunDropsItems(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, planksTablet(helper));
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        BlockPos absFurnace = helper.absolutePos(FURNACE_POS);
        GlobalPos furnaceKey = GlobalPos.of(helper.getLevel().dimension(), absFurnace);
        golem.getPouch().insert(new ItemStack(Items.OAK_PLANKS, 4));
        golem.setOwnBatch(MachineBatch.started(golem.getUUID(), furnaceKey,
                new CraftPurpose.Self(helper.absolutePos(DEPOSIT_POS)),
                new MachineRecipe(BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE), List.of(new MachineRecipe.Input(new ItemStack(Items.RAW_IRON), 1)),
                        new ItemStack(Items.IRON_INGOT, 1), Optional.empty(), Optional.empty()), 1));

        golem.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), Float.MAX_VALUE);
        helper.runAfterDelay(5, () -> {
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(GOLEM_POS)).inflate(4));
            int planksDropped = drops.stream().filter(e -> e.getItem().is(Items.OAK_PLANKS)).mapToInt(e -> e.getItem().getCount()).sum();
            long tabletsDropped = drops.stream().filter(e -> e.getItem().is(ItemRegistry.RECIPE_TABLET.get())).count();
            helper.assertTrue(planksDropped == 4, "Expected exactly 4 planks dropped, got " + planksDropped);
            helper.assertTrue(tabletsDropped == 1, "Expected 1 recipe tablet dropped, got " + tabletsDropped);
            helper.assertTrue(!MachineBatches.ownBatchByOther(helper.getLevel(), furnaceKey, UUID.randomUUID()),
                    "Dead golem's ownBatch must be unregistered");
            helper.succeed();
        });
    }

    /** Two lone golems linked to the same furnace cannot overwrite or double-feed it. */
    public static void twoLoneGolemsDoNotShareActiveFurnace(GameTestHelper helper) {
        GolemEntity first = spawnLoneCrafter(helper, ironTablet());
        GolemEntity second = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(
                new ContainerLink(helper.absolutePos(SUPPLY_POS), Direction.UP, ContainerRole.SUPPLY),
                new ContainerLink(helper.absolutePos(DEPOSIT_POS), Direction.UP, ContainerRole.DEPOSIT)
        ), ironTablet());
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        BlockPos absFurnace = helper.absolutePos(FURNACE_POS);
        GlobalPos furnaceKey = GlobalPos.of(helper.getLevel().dimension(), absFurnace);
        first.setWorkstation(absFurnace);
        second.setWorkstation(absFurnace);
        first.setOwnBatch(MachineBatch.started(first.getUUID(), furnaceKey,
                new CraftPurpose.Self(helper.absolutePos(DEPOSIT_POS)),
                new MachineRecipe(BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE), List.of(new MachineRecipe.Input(new ItemStack(Items.RAW_IRON), 1)),
                        new ItemStack(Items.IRON_INGOT, 1), Optional.empty(), Optional.empty()), 1));

        helper.assertTrue(MachineBatches.ownBatchByOther(helper.getLevel(), furnaceKey, second.getUUID()),
                "Second golem must see first golem's ownBatch");
        helper.assertTrue(MachineBatches.machineOccupied(helper.getLevel(), furnaceKey, second.getUUID()),
                "Second golem must see furnace as occupied");
        helper.assertTrue(!MachineBatches.ownBatchByOther(helper.getLevel(), furnaceKey, first.getUUID()),
                "First golem must not block itself");
        first.setOwnBatch(null);
        helper.succeed();
    }

    /** A lone golem cannot link a furnace that belongs to a workshop via Stylus, nor feed it while a workshop batch runs. */
    public static void loneGolemRespectsWorkshopFurnace(GameTestHelper helper) {
        GolemEntity boardGolem = spawnLoneCrafter(helper, ironTablet());
        helper.setBlock(BOARD_POS, BlockRegistry.ORDER_BOARD.get());
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        BlockPos absBoard = helper.absolutePos(BOARD_POS);
        BlockPos absFurnace = helper.absolutePos(FURNACE_POS);
        ServerPlayer player = MockPlayers.serverPlayer(helper, GameType.SURVIVAL);
        player.setPos(helper.absolutePos(GOLEM_POS).getX(), helper.absolutePos(GOLEM_POS).getY(), helper.absolutePos(GOLEM_POS).getZ());
        boardGolem.setOwnerUUID(player.getUUID());
        helper.assertTrue(WorkshopBoards.connect(player, helper.getLevel(), absBoard, boardGolem)
                == WorkshopBoards.ConnectResult.CONNECTED_DISCARDED, "Expected CONNECTED_DISCARDED");
        helper.assertTrue(WorkshopBoards.togglePart(player, helper.getLevel(), absBoard, absFurnace, boardGolem)
                == WorkshopBoards.PartResult.LINKED, "Expected furnace LINKED to workshop");

        // Lone golem clicks the workshop's furnace with the Stylus -> must NOT link as lone workstation
        GolemEntity lone = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(
                new ContainerLink(helper.absolutePos(SUPPLY_POS), Direction.UP, ContainerRole.SUPPLY),
                new ContainerLink(helper.absolutePos(DEPOSIT_POS), Direction.UP, ContainerRole.DEPOSIT)
        ), ironTablet());
        lone.setOwnerUUID(player.getUUID());
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        stylus.set(DataComponentRegistry.STYLUS_SELECTION.get(), lone.getUUID());
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        stylus.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(absFurnace), Direction.UP, absFurnace, false)));
        helper.assertTrue(lone.getWorkstation() == null, "Lone golem must NOT link a workshop furnace");

        // Even if occupied by a workshop batch, machineOccupied returns true
        UUID wsId = WorkshopBoards.boardWorkshopOf(helper.getLevel(), boardGolem).orElseThrow().id();
        GlobalPos furnaceKey = GlobalPos.of(helper.getLevel().dimension(), absFurnace);
        Workshops.of(helper.getLevel()).putBatch(MachineBatch.started(wsId, furnaceKey,
                new CraftPurpose.Self(helper.absolutePos(DEPOSIT_POS)),
                new MachineRecipe(BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE), List.of(new MachineRecipe.Input(new ItemStack(Items.RAW_IRON), 1)),
                        new ItemStack(Items.IRON_INGOT, 1), Optional.empty(), Optional.empty()), 1));
        helper.assertTrue(MachineBatches.machineOccupied(helper.getLevel(), furnaceKey, lone.getUUID()),
                "Workshop batch must mark furnace occupied for lone golem");
        Workshops.of(helper.getLevel()).removeBatch(furnaceKey);
        helper.succeed();
    }

    /**
     * A manually emptied furnace keeps the lone golem's ownBatch on reconcile: its capabilities show nothing, but a machine may still consume or make
     * something internally, so the batch goes on waiting. Breaking the furnace clears it.
     */
    public static void emptiedFurnaceClearsOwnBatch(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, ironTablet());
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        BlockPos absFurnace = helper.absolutePos(FURNACE_POS);
        golem.setWorkstation(absFurnace);
        MachineBatch batch = MachineBatch.started(golem.getUUID(), GlobalPos.of(helper.getLevel().dimension(), absFurnace),
                new CraftPurpose.Self(helper.absolutePos(DEPOSIT_POS)),
                new MachineRecipe(BuiltInRegistries.BLOCK.getKey(Blocks.FURNACE), List.of(new MachineRecipe.Input(new ItemStack(Items.RAW_IRON), 1)),
                        new ItemStack(Items.IRON_INGOT, 1), Optional.empty(), Optional.empty()), 1);
        golem.setOwnBatch(batch);

        // The furnace has an empty input and an empty output: reconcile keeps the batch, it cannot tell an idle machine from a busy one
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(golem.getOwnBatch() != null && golem.getOwnBatch().machine().equals(batch.machine()),
                    "A manually emptied furnace keeps ownBatch, it holds " + golem.getOwnBatch());
            helper.setBlock(FURNACE_POS, Blocks.AIR);
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(golem.getOwnBatch() == null, "Breaking the furnace clears ownBatch on reconcile");
                helper.succeed();
            });
        });
    }

    /** Stylus click links a mat, clicking a furnace replaces it, and clicking the furnace again unlinks it. */
    public static void stylusLinksReplacesUnlinks(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, planksTablet(helper));
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        BlockPos absMat = helper.absolutePos(MAT_POS);
        BlockPos absFurnace = helper.absolutePos(FURNACE_POS);
        ServerPlayer player = MockPlayers.serverPlayer(helper, GameType.SURVIVAL);
        player.setPos(golem.getX(), golem.getY(), golem.getZ());
        golem.setOwnerUUID(player.getUUID());
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        stylus.set(DataComponentRegistry.STYLUS_SELECTION.get(), golem.getUUID());
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);

        stylus.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(absMat), Direction.UP, absMat, false)));
        helper.assertTrue(absMat.equals(golem.getWorkstation()), "First click should link mat");

        stylus.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(absFurnace), Direction.UP, absFurnace, false)));
        helper.assertTrue(absFurnace.equals(golem.getWorkstation()), "Second click on furnace should replace mat");

        stylus.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(absFurnace), Direction.UP, absFurnace, false)));
        helper.assertTrue(golem.getWorkstation() == null, "Third click on same furnace should unlink it");
        helper.succeed();
    }

    /** A lone golem with a linked workstation, amount 0, unlimited off, and no seal target reports IDLE_ZERO. */
    public static void idleZeroWithWorkstation(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, planksTablet(helper));
        helper.setBlock(MAT_POS, BlockRegistry.WORK_MAT.get());
        golem.setWorkstation(helper.absolutePos(MAT_POS));
        helper.assertTrue(golem.getCraftAmount() == 0 && !golem.isCraftUnlimited(), "Starts at 0 / not unlimited");

        helper.runAfterDelay(80, () -> {
            helper.assertTrue(golem.getStatus() == GolemStatus.IDLE_ZERO,
                    "Expected IDLE_ZERO with linked workstation and amount 0, got " + golem.getStatus());
            helper.succeed();
        });
    }

    /**
     * A released batch's result left in the linked furnace is collected as an idle leftover after relinking, not counted as a result of the golem's
     * new target: the golem still crafts its one target from the raw iron and only that craft counts down the amount. Both iron ingots are there at
     * every tick: the old released one back in storage and the new one in the deposit chest.
     */
    public static void releasedBatchResultNotCountedAfterRelink(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, ironTablet());
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        BlockPos absFurnace = helper.absolutePos(FURNACE_POS);
        FurnaceBlockEntity furnace = helper.getBlockEntity(FURNACE_POS, FurnaceBlockEntity.class);
        golem.setWorkstation(absFurnace);
        chestAt(helper, SUPPLY_POS).setItem(0, new ItemStack(Items.RAW_IRON, 1));
        furnace.setItem(1, new ItemStack(Items.COAL, 1));
        furnace.setItem(2, new ItemStack(Items.IRON_INGOT, 1));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 1, false), "Amount 1 accepted");

        helper.onEachTick(() -> helper.assertTrue(ironTotal(helper, golem, furnace) == 2, "Two iron are conserved at every tick"));
        helper.succeedWhen(() -> {
            helper.assertTrue(golem.getCraftAmount() == 0, "The new target of one is finished, it is " + golem.getCraftAmount());
            helper.assertTrue(countInChest(helper, SUPPLY_POS, Items.RAW_IRON) == 0, "The raw iron was crafted, the supply chest holds "
                    + countInChest(helper, SUPPLY_POS, Items.RAW_IRON));
            helper.assertTrue(countInChest(helper, DEPOSIT_POS, Items.IRON_INGOT) == 1, "One new ingot is delivered, the deposit chest holds "
                    + countInChest(helper, DEPOSIT_POS, Items.IRON_INGOT));
            helper.assertTrue(countInChest(helper, SUPPLY_POS, Items.IRON_INGOT) == 1, "The old released result is back in storage, the supply chest holds "
                    + countInChest(helper, SUPPLY_POS, Items.IRON_INGOT));
            helper.assertTrue(golem.getOwnBatch() == null && golem.getCraftRun() == null, "The golem is idle after the new craft");
        });
    }

    /**
     * A lone golem's three-second time limit interrupts its un-fuelled furnace batch: the raw iron goes back to the supply chest, the batch is
     * released, and the machine is free. The golem retries the same recipe and machine only after the backoff, so it does not spin, and every
     * retry waits about its full limit. One iron is conserved at every tick.
     */
    public static void loneGolemTimeLimitReturnsIngredientsAndBacksOff(GameTestHelper helper) {
        GolemEntity golem = spawnLoneCrafter(helper, timedIronTablet(3));
        helper.setBlock(FURNACE_POS, Blocks.FURNACE);
        BlockPos absFurnace = helper.absolutePos(FURNACE_POS);
        FurnaceBlockEntity furnace = helper.getBlockEntity(FURNACE_POS, FurnaceBlockEntity.class);
        golem.setWorkstation(absFurnace);
        chestAt(helper, SUPPLY_POS).setItem(0, new ItemStack(Items.RAW_IRON, 1));
        helper.assertTrue(MessageSetCraftTarget.apply(golem, 1, false), "Amount 1 accepted");

        List<Long> starts = new ArrayList<>();
        List<Long> ends = new ArrayList<>();
        boolean[] present = {false};
        helper.onEachTick(() -> {
            helper.assertTrue(ironTotal(helper, golem, furnace) == 1, "One iron is conserved at every tick");
            boolean has = golem.getOwnBatch() != null;
            if (has && !present[0]) {
                present[0] = true;
                starts.add(helper.getLevel().getGameTime());
            } else if (!has && present[0]) {
                present[0] = false;
                ends.add(helper.getLevel().getGameTime());
                helper.assertTrue(furnace.getItem(0).isEmpty() && furnace.getItem(2).isEmpty(),
                        "The interrupted furnace is empty, it holds " + furnace.getItem(0) + " / " + furnace.getItem(2));
                helper.assertTrue(countInChest(helper, SUPPLY_POS, Items.RAW_IRON) == 1,
                        "The raw iron is back in the supply chest, it holds " + countInChest(helper, SUPPLY_POS, Items.RAW_IRON));
                helper.assertTrue(MachineBatches.coolingDown(helper.getLevel(), absFurnace, timedIronRecipe(3)),
                        "The machine and recipe back off after the interruption");
            }
        });
        helper.runAfterDelay(560, () -> {
            helper.assertTrue(starts.size() >= 2, "The golem retries after the interruption, batches started at " + starts + " and ended at " + ends);
            helper.assertTrue(starts.size() <= 4, "The retry is no tight loop, there were " + starts.size() + " batches");
            long gap = starts.get(1) - ends.get(0);
            helper.assertTrue(gap >= MachineBatches.INTERRUPT_BACKOFF_TICKS - 5,
                    "The retry waits the backoff, the gap was " + gap + " ticks");
            for (int index = 0; index < ends.size(); index++) {
                long duration = ends.get(index) - starts.get(index);
                helper.assertTrue(duration >= 40, "Each batch runs for about its three-second limit, batch " + index + " lasted " + duration);
            }
            helper.succeed();
        });
    }
}
