// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Offering;
import com.klikli_dev.principiamagica.content.chain.Operations;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.item.StylusActions;
import com.klikli_dev.principiamagica.content.golem.item.StylusClick;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageJob;
import com.klikli_dev.principiamagica.network.messages.MessageEraseZone;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.GlyphTargeting;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkArea;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkFootprint;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.principle.recipe.ImbuedVariants;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import java.util.List;
import java.util.UUID;

/**
 * Tests of the storage job: sorting between catch-all and sorted containers, the homes and rules that keep items where they are, double
 * chests, conservation of items, the carry across axiom removal, death and save/load, the Sap carry, the stylus cycle and the axiom recipe.
 */
public class StorageGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos SECOND_GOLEM_POS = new BlockPos(0, 2, 2);
    private static final BlockPos CATCH_ALL_POS = new BlockPos(2, 2, 0);
    private static final BlockPos INTAKE_POS = new BlockPos(2, 2, 2);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final BlockPos FAR_SORTED_POS = new BlockPos(6, 2, 0);
    static final BlockPos DOUBLE_LEFT = new BlockPos(2, 2, 4);
    static final BlockPos DOUBLE_RIGHT = new BlockPos(3, 2, 4);

    /**
     * Stone under the whole area, so the golems walk on it.
     */
    static void buildFloor(GameTestHelper helper) {
        for (int x = 0; x <= 7; x++) {
            for (int z = 0; z <= 7; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    static ContainerLink link(GameTestHelper helper, BlockPos rel, ContainerRole role) {
        return new ContainerLink(helper.absolutePos(rel), Direction.UP, role);
    }

    /**
     * A chest with the given stacks in its first slots. Each slot gets its own copy: a container never shares a stack between slots, so the
     * caller may pass one stack several times.
     */
    static void chest(GameTestHelper helper, BlockPos rel, ItemStack... stacks) {
        helper.setBlock(rel, Blocks.CHEST);
        Container container = ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(rel));
        for (int i = 0; i < stacks.length; i++) {
            container.setItem(i, stacks[i].copy());
        }
    }

    /**
     * A chest with every slot full of the item.
     */
    private static void fullChest(GameTestHelper helper, BlockPos rel, Item item) {
        helper.setBlock(rel, Blocks.CHEST);
        Container container = ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(rel));
        for (int i = 0; i < container.getContainerSize(); i++) {
            container.setItem(i, new ItemStack(item, 64));
        }
    }

    /**
     * Two halves of a double chest facing north: the left half connects to the east, the right half to the west.
     */
    static void doubleChest(GameTestHelper helper) {
        helper.setBlock(DOUBLE_LEFT, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT));
        helper.setBlock(DOUBLE_RIGHT, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT));
    }

    static GolemEntity spawnStorage(GameTestHelper helper, BlockPos rel, List<ContainerLink> links, int sap) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), rel);
        Imbuement imbuement = sap > 0 ? new Imbuement(List.of(new Link(PrincipleRegistry.SAP, sap))) : null;
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD).withJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(StorageJob.KEY).orElseThrow(), imbuement));
        golem.setOwnerUUID(UUID.randomUUID());
        golem.setAnchor(GlobalPos.of(level.dimension(), helper.absolutePos(rel)));
        golem.updateWorkplace(workplace -> workplace.withLinks(links).markInitialized());
        return golem;
    }

    /**
     * @return how many of the item the container at rel holds, counted through its item handler, so both halves of a double chest count
     */
    static int countIn(GameTestHelper helper, BlockPos rel, Item item) {
        ResourceHandler<ItemResource> handler = ContainerAccess.itemHandler(helper.getLevel(), link(helper, rel, ContainerRole.SUPPLY));
        if (handler == null) {
            return -1;
        }

        int count = 0;
        for (int slot = 0; slot < handler.size(); slot++) {
            ItemResource resource = handler.getResource(slot);
            if (!resource.isEmpty() && resource.toStack().is(item)) {
                count += handler.getAmountAsInt(slot);
            }
        }

        return count;
    }

    static int carried(GolemEntity golem, Item item) {
        int count = 0;
        for (int slot = 0; slot < golem.carrySlotCount(); slot++) {
            ItemStack stack = golem.getCarriedSlot(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }

        return count;
    }

    public static void storageSortsIntoSortedContainer(GameTestHelper helper) {
        buildFloor(helper);
        chest(helper, CATCH_ALL_POS, new ItemStack(Items.COBBLESTONE, 5));
        chest(helper, SORTED_POS, new ItemStack(Items.COBBLESTONE, 1));
        GolemEntity golem = spawnStorage(helper, GOLEM_POS,
                List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)), 0);

        helper.succeedWhen(() -> {
            int sorted = countIn(helper, SORTED_POS, Items.COBBLESTONE);
            int catchAll = countIn(helper, CATCH_ALL_POS, Items.COBBLESTONE);
            helper.assertTrue(sorted == 6 && catchAll == 0,
                    "All 6 cobblestone should end in the sorted chest, sorted has " + sorted + ", catch-all has " + catchAll + ", carried " + carried(golem, Items.COBBLESTONE));
        });
    }

    public static void storageLeavesUnmatchedItems(GameTestHelper helper) {
        buildFloor(helper);
        chest(helper, CATCH_ALL_POS, new ItemStack(Items.DIRT, 4), new ItemStack(Items.COBBLESTONE, 3));
        chest(helper, SORTED_POS, new ItemStack(Items.COBBLESTONE, 1));
        spawnStorage(helper, GOLEM_POS,
                List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)), 0);

        helper.succeedWhen(() -> {
            helper.assertTrue(countIn(helper, SORTED_POS, Items.COBBLESTONE) == 4, "The cobblestone should be sorted, sorted has " + countIn(helper, SORTED_POS, Items.COBBLESTONE));
            helper.assertTrue(countIn(helper, CATCH_ALL_POS, Items.DIRT) == 4, "Dirt has no sorted home and should stay, catch-all has " + countIn(helper, CATCH_ALL_POS, Items.DIRT));
        });
    }

    public static void storageEmptySortedTakesNothing(GameTestHelper helper) {
        buildFloor(helper);
        chest(helper, CATCH_ALL_POS, new ItemStack(Items.COBBLESTONE, 3));
        helper.setBlock(SORTED_POS, Blocks.CHEST);
        spawnStorage(helper, GOLEM_POS,
                List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)), 0);

        helper.runAfterDelay(200, () -> {
            helper.assertTrue(countIn(helper, CATCH_ALL_POS, Items.COBBLESTONE) == 3, "An empty sorted container should take nothing, catch-all has " + countIn(helper, CATCH_ALL_POS, Items.COBBLESTONE));
            helper.assertTrue(countIn(helper, SORTED_POS, Items.COBBLESTONE) == 0, "An empty sorted container should hold nothing");
            helper.succeed();
        });
    }

    public static void storageFullSortedLeavesItems(GameTestHelper helper) {
        buildFloor(helper);
        chest(helper, CATCH_ALL_POS, new ItemStack(Items.COBBLESTONE, 3));
        fullChest(helper, SORTED_POS, Items.COBBLESTONE);
        spawnStorage(helper, GOLEM_POS,
                List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)), 0);

        helper.runAfterDelay(200, () -> {
            helper.assertTrue(countIn(helper, CATCH_ALL_POS, Items.COBBLESTONE) == 3, "A full sorted container should leave the items, catch-all has " + countIn(helper, CATCH_ALL_POS, Items.COBBLESTONE));
            helper.succeed();
        });
    }

    /**
     * The two halves are one container: an item in the catch-all half is not moved into the sorted half of the same chest.
     */
    public static void storageDoubleChestHalvesStayOneContainer(GameTestHelper helper) {
        buildFloor(helper);
        doubleChest(helper);
        ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(DOUBLE_LEFT)).setItem(0, new ItemStack(Items.COBBLESTONE, 3));
        ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(DOUBLE_RIGHT)).setItem(0, new ItemStack(Items.COBBLESTONE, 1));
        spawnStorage(helper, GOLEM_POS,
                List.of(link(helper, DOUBLE_LEFT, ContainerRole.CATCH_ALL), link(helper, DOUBLE_RIGHT, ContainerRole.SORTED)), 0);

        helper.runAfterDelay(200, () -> {
            ResourceHandler<ItemResource> handler = ContainerAccess.itemHandler(helper.getLevel(), link(helper, DOUBLE_LEFT, ContainerRole.CATCH_ALL));
            helper.assertTrue(handler != null && handler.size() == 54, "A double chest half should expose all 54 slots, got " + (handler == null ? "none" : handler.size()));
            helper.assertTrue(countIn(helper, DOUBLE_LEFT, Items.COBBLESTONE) == 4, "The double chest should keep all 4 cobblestone, has " + countIn(helper, DOUBLE_LEFT, Items.COBBLESTONE));
            helper.succeed();
        });
    }

    /**
     * Both halves linked as catch-all, the sorted chest elsewhere: the items reach the sorted chest once, and the count stays stable.
     */
    public static void storageDoubleChestBothHalvesLinkedDoesNotLoop(GameTestHelper helper) {
        buildFloor(helper);
        doubleChest(helper);
        ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(DOUBLE_LEFT)).setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        chest(helper, FAR_SORTED_POS, new ItemStack(Items.COBBLESTONE, 1));
        spawnStorage(helper, GOLEM_POS,
                List.of(link(helper, DOUBLE_LEFT, ContainerRole.CATCH_ALL), link(helper, DOUBLE_RIGHT, ContainerRole.CATCH_ALL),
                        link(helper, FAR_SORTED_POS, ContainerRole.SORTED)), 0);

        helper.runAfterDelay(400, () -> {
            helper.assertTrue(countIn(helper, FAR_SORTED_POS, Items.COBBLESTONE) == 5, "All 5 cobblestone should be in the sorted chest, has " + countIn(helper, FAR_SORTED_POS, Items.COBBLESTONE));
            helper.assertTrue(countIn(helper, DOUBLE_LEFT, Items.COBBLESTONE) == 0, "The double chest should be empty, has " + countIn(helper, DOUBLE_LEFT, Items.COBBLESTONE));
            helper.succeed();
        });
    }

    /**
     * Two golems on the same links: every item ends up in the sorted chest exactly once, none lost, none duplicated.
     */
    public static void storageTwoGolemsKeepEveryItem(GameTestHelper helper) {
        buildFloor(helper);
        chest(helper, CATCH_ALL_POS, new ItemStack(Items.COBBLESTONE, 20));
        chest(helper, SORTED_POS, new ItemStack(Items.COBBLESTONE, 1));
        List<ContainerLink> links = List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED));
        GolemEntity first = spawnStorage(helper, GOLEM_POS, links, 0);
        GolemEntity second = spawnStorage(helper, SECOND_GOLEM_POS, links, 0);

        helper.runAfterDelay(500, () -> {
            int sorted = countIn(helper, SORTED_POS, Items.COBBLESTONE);
            int carried = carried(first, Items.COBBLESTONE) + carried(second, Items.COBBLESTONE);
            helper.assertTrue(sorted == 21 && countIn(helper, CATCH_ALL_POS, Items.COBBLESTONE) == 0 && carried == 0,
                    "21 cobblestone should be sorted exactly once, sorted " + sorted + ", carried " + carried + ", catch-all " + countIn(helper, CATCH_ALL_POS, Items.COBBLESTONE));
            helper.succeed();
        });
    }

    /**
     * An unsorted item the golem carries goes back to a catch-all container when no sorted container has room for it.
     */
    public static void storageReturnsUnsortedCarryToCatchAll(GameTestHelper helper) {
        buildFloor(helper);
        helper.setBlock(CATCH_ALL_POS, Blocks.CHEST);
        GolemEntity golem = spawnStorage(helper, GOLEM_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL)), 0);
        golem.setHandItem(new ItemStack(Items.DIRT, 3));

        helper.succeedWhen(() -> {
            helper.assertTrue(countIn(helper, CATCH_ALL_POS, Items.DIRT) == 3 && carried(golem, Items.DIRT) == 0,
                    "The unsorted dirt should return to the catch-all, catch-all has " + countIn(helper, CATCH_ALL_POS, Items.DIRT) + ", carried " + carried(golem, Items.DIRT));
        });
    }

    /**
     * An intake container is emptied into the sorted container that already holds the kind, before anything else.
     */
    public static void storageIntakeSortsIntoSortedHome(GameTestHelper helper) {
        buildFloor(helper);
        chest(helper, INTAKE_POS, new ItemStack(Items.COBBLESTONE, 5));
        chest(helper, SORTED_POS, new ItemStack(Items.COBBLESTONE, 1));
        GolemEntity golem = spawnStorage(helper, GOLEM_POS,
                List.of(link(helper, INTAKE_POS, ContainerRole.INTAKE), link(helper, SORTED_POS, ContainerRole.SORTED)), 0);

        helper.succeedWhen(() -> {
            int sorted = countIn(helper, SORTED_POS, Items.COBBLESTONE);
            int intake = countIn(helper, INTAKE_POS, Items.COBBLESTONE);
            helper.assertTrue(sorted == 6 && intake == 0,
                    "All 6 cobblestone should end in the sorted chest, sorted has " + sorted + ", intake has " + intake + ", carried " + carried(golem, Items.COBBLESTONE));
        });
    }

    /**
     * An intake item with no sorted home goes to a catch-all container with room, and stays there.
     */
    public static void storageIntakeFallsBackToCatchAll(GameTestHelper helper) {
        buildFloor(helper);
        chest(helper, INTAKE_POS, new ItemStack(Items.DIRT, 4));
        chest(helper, CATCH_ALL_POS);
        chest(helper, SORTED_POS, new ItemStack(Items.COBBLESTONE, 1));
        spawnStorage(helper, GOLEM_POS,
                List.of(link(helper, INTAKE_POS, ContainerRole.INTAKE), link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)), 0);

        helper.succeedWhen(() -> {
            int catchAll = countIn(helper, CATCH_ALL_POS, Items.DIRT);
            int intake = countIn(helper, INTAKE_POS, Items.DIRT);
            helper.assertTrue(catchAll == 4 && intake == 0,
                    "The dirt should move from the intake to the catch-all, catch-all has " + catchAll + ", intake has " + intake);
        });
    }

    /**
     * An intake item with no sorted home and no catch-all with room stays in the intake, and the golem reports why.
     */
    public static void storageIntakeStaysWithoutDestination(GameTestHelper helper) {
        buildFloor(helper);
        chest(helper, INTAKE_POS, new ItemStack(Items.DIRT, 3));
        chest(helper, SORTED_POS, new ItemStack(Items.COBBLESTONE, 1));
        GolemEntity golem = spawnStorage(helper, GOLEM_POS,
                List.of(link(helper, INTAKE_POS, ContainerRole.INTAKE), link(helper, SORTED_POS, ContainerRole.SORTED)), 0);

        helper.succeedWhen(() -> {
            int intake = countIn(helper, INTAKE_POS, Items.DIRT);
            helper.assertTrue(intake == 3 && golem.getStatus() == GolemStatus.INTAKE_STUCK,
                    "The dirt should stay in the intake and the golem should report it stuck, intake has " + intake + ", status " + golem.getStatus());
        });
    }

    /**
     * A carried item never goes into an intake container while a catch-all container has room for it.
     */
    public static void storageNeverReturnsCarryToIntake(GameTestHelper helper) {
        buildFloor(helper);
        chest(helper, INTAKE_POS);
        chest(helper, CATCH_ALL_POS);
        GolemEntity golem = spawnStorage(helper, GOLEM_POS,
                List.of(link(helper, INTAKE_POS, ContainerRole.INTAKE), link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL)), 0);
        golem.setHandItem(new ItemStack(Items.DIRT, 3));

        helper.succeedWhen(() -> {
            int catchAll = countIn(helper, CATCH_ALL_POS, Items.DIRT);
            int intake = countIn(helper, INTAKE_POS, Items.DIRT);
            helper.assertTrue(catchAll == 3 && intake == 0 && carried(golem, Items.DIRT) == 0,
                    "The carried dirt should return to the catch-all, not the intake; catch-all has " + catchAll + ", intake has " + intake);
        });
    }

    /**
     * A carried item with nowhere else to go returns to the intake once, and is not picked up from there again while nothing takes it.
     */
    public static void storageIntakeReturnsCarryOnceWithoutLooping(GameTestHelper helper) {
        buildFloor(helper);
        chest(helper, INTAKE_POS);
        chest(helper, SORTED_POS, new ItemStack(Items.COBBLESTONE, 1));
        GolemEntity golem = spawnStorage(helper, GOLEM_POS,
                List.of(link(helper, INTAKE_POS, ContainerRole.INTAKE), link(helper, SORTED_POS, ContainerRole.SORTED)), 0);
        golem.setHandItem(new ItemStack(Items.DIRT, 3));

        helper.runAfterDelay(300, () -> {
            int intake = countIn(helper, INTAKE_POS, Items.DIRT);
            helper.assertTrue(intake == 3 && carried(golem, Items.DIRT) == 0,
                    "The unplaceable dirt should rest in the intake once, intake has " + intake + ", carried " + carried(golem, Items.DIRT));
            helper.succeed();
        });
    }

    /**
     * A storage golem has no work area: an erase sent for its stored footprint is refused, and the footprint stays for another axiom.
     */
    public static void storageEraseRefusedWithoutWorkArea(GameTestHelper helper) {
        GolemEntity golem = spawnStorage(helper, GOLEM_POS, List.of(), 0);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        golem.setOwnerUUID(player.getUUID());
        WorkFootprint footprint = WorkFootprint.ofBox(helper.absolutePos(new BlockPos(1, 1, 1)), helper.absolutePos(new BlockPos(5, 1, 5)), helper.getLevel().dimension());
        golem.updateWorkplace(workplace -> workplace.withFootprints(List.of(footprint)).markInitialized());
        // Next to the footprint's corner, so the corner reach of the handler is not what refuses the erase
        player.setPos(golem.getX() + 1.0, golem.getY(), golem.getZ() + 1.0);

        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        stylus.set(DataComponentRegistry.STYLUS_SELECTION.get(), golem.getUUID());
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);

        helper.assertTrue(!WorkArea.usedBy(golem), "A storage golem should have no work area");
        helper.assertTrue(StylusItem.isWithinRange(player, golem) && StylusItem.holdsSelection(player, golem),
                "The erase must reach the handler: the golem should be in range and selected");
        helper.assertTrue(GlyphTargeting.isCornerEditable(player.getEyePosition(), footprint),
                "The footprint's corner should be in reach, so only the work area refuses the erase");
        new MessageEraseZone(golem.getId(), 0).onServerReceived(helper.getLevel().getServer(), player);
        helper.assertTrue(golem.getWorkplace(helper.getLevel()).orElseThrow().footprints().size() == 1,
                "The work area of a storage golem should not be erased");
        helper.succeed();
    }

    /**
     * Without a usable storage link the golem reports that it has nowhere to sort to.
     */
    public static void storageReportsNoStorage(GameTestHelper helper) {
        GolemEntity golem = spawnStorage(helper, GOLEM_POS, List.of(), 0);

        helper.succeedWhen(() -> helper.assertTrue(golem.getStatus() == GolemStatus.NO_STORAGE, "A storage golem without links should report no storage, got " + golem.getStatus()));
    }

    /**
     * Removing the axiom leaves the carried items in the hand, and reinstalling the job finds them still there.
     */
    public static void storageCarriesAcrossAxiomRemoval(GameTestHelper helper) {
        GolemEntity golem = spawnStorage(helper, GOLEM_POS, List.of(), 0);
        golem.setHandItem(new ItemStack(Items.COBBLESTONE, 5));

        helper.runAfterDelay(2, () -> {
            ItemStack axiom = golem.takeJob();
            helper.assertTrue(axiom.is(ItemRegistry.AXIOM_OF_STORAGE.get()), "Removing the job should return the axiom of storage, got " + axiom);
            helper.assertTrue(golem.getHandItem().is(Items.COBBLESTONE) && golem.getHandItem().getCount() == 5, "The carried stack should stay after the axiom is removed, hand " + golem.getHandItem());

            golem.installJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(StorageJob.KEY).orElseThrow(), null, null);
            helper.assertTrue(golem.getHandItem().is(Items.COBBLESTONE) && golem.getHandItem().getCount() == 5, "The carried stack should stay after the job is reinstalled, hand " + golem.getHandItem());
            helper.succeed();
        });
    }

    /**
     * The extra stacks of a Sap-widened golem are dropped with the rest of its carry when it dies.
     */
    public static void storageDeathDropsExtraStacks(GameTestHelper helper) {
        GolemEntity golem = spawnStorage(helper, GOLEM_POS, List.of(), 2);
        golem.setCarriedSlot(2, new ItemStack(Items.DIRT, 10));
        golem.setCarriedSlot(3, new ItemStack(Items.COBBLESTONE, 7));

        helper.runAfterDelay(2, () -> golem.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), Float.MAX_VALUE));
        helper.runAfterDelay(10, () -> {
            AABB area = AABB.ofSize(Vec3.atCenterOf(helper.absolutePos(GOLEM_POS)), 8, 8, 8);
            int dirt = 0;
            int cobblestone = 0;
            for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, area)) {
                if (item.getItem().is(Items.DIRT)) {
                    dirt += item.getItem().getCount();
                } else if (item.getItem().is(Items.COBBLESTONE)) {
                    cobblestone += item.getItem().getCount();
                }
            }

            helper.assertTrue(dirt == 10 && cobblestone == 7, "The extra stacks should drop on death, dropped dirt " + dirt + ", cobblestone " + cobblestone);
            helper.succeed();
        });
    }

    /**
     * Sap gives two extra carry stacks for two strength, so two kinds are carried at once, and every item still ends up sorted exactly once.
     */
    public static void storageSapWidensCarryWithoutDuplicating(GameTestHelper helper) {
        buildFloor(helper);
        chest(helper, CATCH_ALL_POS, new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.DIRT, 64));
        chest(helper, SORTED_POS, new ItemStack(Items.COBBLESTONE, 1), new ItemStack(Items.DIRT, 1));
        GolemEntity golem = spawnStorage(helper, GOLEM_POS,
                List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)), 2);

        helper.succeedWhen(() -> {
            helper.assertTrue(golem.carrySlotCount() == 4, "Sap 2 should give 4 carry slots, got " + golem.carrySlotCount());
            helper.assertTrue(countIn(helper, SORTED_POS, Items.COBBLESTONE) == 65 && countIn(helper, SORTED_POS, Items.DIRT) == 65,
                    "Both kinds should be sorted once each, sorted has " + countIn(helper, SORTED_POS, Items.COBBLESTONE) + " cobblestone and " + countIn(helper, SORTED_POS, Items.DIRT) + " dirt");
            helper.assertTrue(countIn(helper, CATCH_ALL_POS, Items.COBBLESTONE) == 0 && countIn(helper, CATCH_ALL_POS, Items.DIRT) == 0, "The catch-all should be empty");
        });
    }

    /**
     * The extra stacks survive save and load, with the hand.
     */
    public static void storageSaveLoadKeepsExtraStacks(GameTestHelper helper) {
        GolemEntity golem = spawnStorage(helper, GOLEM_POS, List.of(), 2);
        golem.setHandItem(new ItemStack(Items.WHEAT, 5));
        golem.setCarriedSlot(2, new ItemStack(Items.DIRT, 10));

        ServerLevel level = helper.getLevel();
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        golem.saveWithoutId(output);

        GolemEntity loaded = EntityTypeRegistry.GOLEM.get().create(level, EntitySpawnReason.LOAD);
        helper.assertTrue(loaded != null, "Golem entity should be creatable for loading");
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult()));

        helper.assertTrue(loaded.carrySlotCount() == 4, "The extra carry slots should survive load, got " + loaded.carrySlotCount());
        helper.assertTrue(loaded.getCarriedSlot(2).is(Items.DIRT) && loaded.getCarriedSlot(2).getCount() == 10, "The extra stack should survive load, got " + loaded.getCarriedSlot(2));
        helper.assertTrue(loaded.getHandItem().is(Items.WHEAT) && loaded.getHandItem().getCount() == 5, "The hand should survive load, got " + loaded.getHandItem());
        helper.succeed();
    }

    /**
     * The stylus cycles a storage golem's links through intake, sorted and catch-all, then removes them, and a link of another role moves into
     * the cycle. Other jobs keep their both, supply and deposit cycle.
     */
    public static void storageStylusCyclesStorageRoles(GameTestHelper helper) {
        List<ContainerRole> roles = StorageJob.LINK_ROLES;
        helper.assertTrue(StylusClick.nextRole(null, roles) == ContainerRole.INTAKE, "A plain click on a new storage link should set Intake");
        helper.assertTrue(StylusClick.nextRole(ContainerRole.INTAKE, roles) == ContainerRole.SORTED, "Intake should cycle to Sorted");
        helper.assertTrue(StylusClick.nextRole(ContainerRole.SORTED, roles) == ContainerRole.CATCH_ALL, "Sorted should cycle to Catch-all");
        helper.assertTrue(StylusClick.nextRole(ContainerRole.CATCH_ALL, roles) == null, "Catch-all should unlink");
        helper.assertTrue(StylusClick.nextRole(ContainerRole.SUPPLY, roles) == ContainerRole.INTAKE, "A supply link should move into the storage cycle");
        helper.assertTrue(StylusClick.nextRole(null, ContainerRole.DEFAULT_CYCLE) == ContainerRole.BOTH, "Other jobs should still start at Both");
        helper.assertTrue(StylusClick.nextRole(ContainerRole.DEPOSIT, ContainerRole.DEFAULT_CYCLE) == null, "Other jobs should still unlink after Deposit");

        BlockPos pos = new BlockPos(1, 1, 1);
        Workplace workplace = StylusActions.cycleLink(Workplace.EMPTY, pos, Direction.UP, roles);
        helper.assertTrue(workplace.links().get(0).role() == ContainerRole.INTAKE, "The first storage click should store Intake");
        workplace = StylusActions.cycleLink(workplace, pos, Direction.UP, roles);
        helper.assertTrue(workplace.links().get(0).role() == ContainerRole.SORTED, "The second storage click should store Sorted");
        workplace = StylusActions.cycleLink(workplace, pos, Direction.UP, roles);
        helper.assertTrue(workplace.links().get(0).role() == ContainerRole.CATCH_ALL, "The third storage click should store Catch-all");
        workplace = StylusActions.cycleLink(workplace, pos, Direction.UP, roles);
        helper.assertTrue(workplace.links().isEmpty(), "The fourth storage click should remove the link");
        helper.succeed();
    }

    /**
     * The storage axiom's chain: the Steeping Jar's dark union of charcoal leaves Bitumen and Sap, the same chain as the wet axiom's.
     */
    public static void storageAxiomRecipeChain(GameTestHelper helper) {
        ImbuedVariants.Family family = ImbuedVariants.families().stream()
                .filter(candidate -> candidate.name().equals("wet_axiom_of_storage"))
                .findFirst()
                .orElse(null);
        helper.assertTrue(family != null, "The storage axiom should have an imbuing family");
        if (family == null) {
            helper.succeed();
            return;
        }

        Chain expected = Chain.of(new Link(PrincipleRegistry.BITUMEN, 1), new Link(PrincipleRegistry.SAP, 1));
        helper.assertTrue(family.baseChain().equals(expected), "The storage axiom should imbue Bitumen, Sap, got " + family.baseChain().text().getString());
        helper.assertTrue(family.baseKa() == 250, "The storage axiom should cost 250 Ka, got " + family.baseKa());
        helper.assertTrue(family.result() == ItemRegistry.WET_AXIOM_OF_STORAGE.get(), "The storage family should make the wet axiom of storage");

        Libation charcoal = Offerings.get(Items.CHARCOAL).map(Offering::dissolve).orElseThrow();
        Outcome<Libation> dark = Operations.union(charcoal, Principle.Polarity.DARK, VesselLimits.T1);
        if (dark instanceof Outcome.Ok<Libation> ok) {
            helper.assertTrue(ok.value().chain().equals(expected), "One Steeping Jar pass over charcoal should give Bitumen, Sap, got " + ok.value().chain().text().getString());
        } else {
            helper.fail("The dark union of charcoal should succeed, was " + dark);
        }
        helper.succeed();
    }
}
