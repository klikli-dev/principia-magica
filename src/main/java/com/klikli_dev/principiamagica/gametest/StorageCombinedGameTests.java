// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * Storage with several containers at once: mixed loot from an intake, two golems on one intake, a misplaced item that has only an intake as
 * an alternative, and a wall of sealed containers three high. Each test checks exact counts, so an item that goes to the wrong container fails.
 */
public class StorageCombinedGameTests {

    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos SECOND_GOLEM_POS = new BlockPos(0, 2, 2);
    private static final BlockPos CATCH_ALL_POS = new BlockPos(2, 2, 0);
    private static final BlockPos INTAKE_POS = new BlockPos(2, 2, 2);
    /** A sorted container with a seal that admits cobblestone. */
    private static final BlockPos SEALED_POS = new BlockPos(4, 2, 0);
    /** A sorted container without a seal: it takes the kinds it already holds. */
    private static final BlockPos CONTENTS_POS = new BlockPos(6, 2, 0);

    /**
     * Mixed loot from an intake: cobblestone goes into the sealed empty coffer, dirt into the coffer sorted by contents, and oak logs and sand,
     * which have no sorted home, into the catch-all. The intake ends empty.
     */
    public static void mixedIntakeSortsIntoEveryKind(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS);
        helper.setBlock(SEALED_POS, Blocks.CHEST);
        SealGameTests.seal(helper, new BlockPos(5, 2, 0), Direction.EAST, SealGameTests.itemsConfig(Items.COBBLESTONE));
        StorageGameTests.chest(helper, CONTENTS_POS, new ItemStack(Items.DIRT, 2));
        StorageGameTests.chest(helper, INTAKE_POS,
                new ItemStack(Items.COBBLESTONE, 3), new ItemStack(Items.DIRT, 2), new ItemStack(Items.OAK_LOG, 4), new ItemStack(Items.SAND, 1));
        StorageGameTests.spawnStorage(helper, GOLEM_POS, List.of(
                StorageGameTests.link(helper, INTAKE_POS, ContainerRole.INTAKE),
                StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL),
                StorageGameTests.link(helper, SEALED_POS, ContainerRole.SORTED),
                StorageGameTests.link(helper, CONTENTS_POS, ContainerRole.SORTED)), 0);

        helper.runAfterDelay(900, () -> {
            int cobble = count(helper, SEALED_POS, Items.COBBLESTONE);
            int dirt = count(helper, CONTENTS_POS, Items.DIRT);
            int oak = count(helper, CATCH_ALL_POS, Items.OAK_LOG);
            int sand = count(helper, CATCH_ALL_POS, Items.SAND);
            int intake = count(helper, INTAKE_POS, Items.COBBLESTONE) + count(helper, INTAKE_POS, Items.DIRT)
                    + count(helper, INTAKE_POS, Items.OAK_LOG) + count(helper, INTAKE_POS, Items.SAND);
            helper.assertTrue(cobble == 3, "The sealed coffer should hold exactly 3 cobblestone, it holds " + cobble);
            helper.assertTrue(dirt == 4, "The coffer sorted by contents should hold 2 dirt plus the 2 from the intake, it holds " + dirt);
            helper.assertTrue(oak == 4, "The catch-all should hold the 4 oak logs, it holds " + oak);
            helper.assertTrue(sand == 1, "The catch-all should hold the 1 sand, it holds " + sand);
            helper.assertTrue(intake == 0, "The intake should be empty, it still holds " + intake + " items");
            helper.succeed();
        });
    }

    /**
     * Two golems share one intake and its containers. Each cobblestone goes to the sealed coffer exactly once, and the oak logs to the
     * catch-all, so the totals match what went in.
     */
    public static void twoGolemsShareIntake(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS);
        helper.setBlock(SEALED_POS, Blocks.CHEST);
        SealGameTests.seal(helper, new BlockPos(5, 2, 0), Direction.EAST, SealGameTests.itemsConfig(Items.COBBLESTONE));
        StorageGameTests.chest(helper, INTAKE_POS,
                new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.COBBLESTONE, 36), new ItemStack(Items.OAK_LOG, 30));
        List<ContainerLink> links = List.of(
                StorageGameTests.link(helper, INTAKE_POS, ContainerRole.INTAKE),
                StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL),
                StorageGameTests.link(helper, SEALED_POS, ContainerRole.SORTED));
        StorageGameTests.spawnStorage(helper, GOLEM_POS, links, 0);
        StorageGameTests.spawnStorage(helper, SECOND_GOLEM_POS, links, 0);

        helper.runAfterDelay(2400, () -> {
            int cobble = count(helper, SEALED_POS, Items.COBBLESTONE);
            int oak = count(helper, CATCH_ALL_POS, Items.OAK_LOG);
            int intake = count(helper, INTAKE_POS, Items.COBBLESTONE) + count(helper, INTAKE_POS, Items.OAK_LOG);
            helper.assertTrue(cobble == 100, "The sealed coffer should hold exactly the 100 cobblestone, it holds " + cobble);
            helper.assertTrue(oak == 30, "The catch-all should hold exactly the 30 oak logs, it holds " + oak);
            helper.assertTrue(intake == 0, "The intake should be empty, it still holds " + intake + " items");
            helper.succeed();
        });
    }

    /**
     * A misplaced dirt in a coffer sealed for cobblestone, with only an intake as an alternative. Dirt has no sorted home and no catch-all,
     * so it stays in the coffer. It never goes back to the intake.
     */
    public static void misplacedStaysWhenOnlyIntakeIsAlternative(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, INTAKE_POS);
        helper.setBlock(SEALED_POS, Blocks.CHEST);
        SealGameTests.seal(helper, new BlockPos(5, 2, 0), Direction.EAST, SealGameTests.itemsConfig(Items.COBBLESTONE));
        StorageGameTests.chest(helper, SEALED_POS, new ItemStack(Items.DIRT, 2));
        StorageGameTests.spawnStorage(helper, GOLEM_POS, List.of(
                StorageGameTests.link(helper, INTAKE_POS, ContainerRole.INTAKE),
                StorageGameTests.link(helper, SEALED_POS, ContainerRole.SORTED)), 0);

        helper.runAfterDelay(600, () -> {
            int sealed = count(helper, SEALED_POS, Items.DIRT);
            int intake = count(helper, INTAKE_POS, Items.DIRT);
            helper.assertTrue(sealed == 2 && intake == 0,
                    "The misplaced dirt should stay in the sealed coffer, not go to the intake; sealed has " + sealed + ", intake has " + intake);
            helper.succeed();
        });
    }

    /**
     * A wall of three sealed coffers, one above the other, with only the front free. Each coffer's seal admits a different kind, and the intake
     * holds one stack of each, so each coffer must be reached: the bottom, the middle and the top row.
     */
    public static void sealedCofferWallThreeHigh(GameTestHelper helper) {
        // The shared floor only reaches x 7, so the wall and the cells in front of it get their own floor
        for (int x = 0; x <= 10; x++) {
            for (int z = 0; z <= 10; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }

        BlockPos wallBottom = new BlockPos(8, 2, 8);
        for (int y = 2; y <= 4; y++) {
            helper.setBlock(new BlockPos(8, y, 8), Blocks.CHEST);
            helper.setBlock(new BlockPos(8, y, 7), Blocks.STONE);
            helper.setBlock(new BlockPos(8, y, 9), Blocks.STONE);
            helper.setBlock(new BlockPos(7, y, 8), Blocks.STONE);
        }

        // The seal of each row sits in the free cell in front of its coffer, so it has no collision to block the way
        SealGameTests.seal(helper, new BlockPos(9, 2, 8), Direction.EAST, SealGameTests.itemsConfig(Items.DIRT));
        SealGameTests.seal(helper, new BlockPos(9, 3, 8), Direction.EAST, SealGameTests.itemsConfig(Items.SAND));
        SealGameTests.seal(helper, new BlockPos(9, 4, 8), Direction.EAST, SealGameTests.itemsConfig(Items.COBBLESTONE));

        StorageGameTests.chest(helper, INTAKE_POS,
                new ItemStack(Items.COBBLESTONE, 10), new ItemStack(Items.DIRT, 5), new ItemStack(Items.SAND, 5));
        List<ContainerLink> links = List.of(
                StorageGameTests.link(helper, INTAKE_POS, ContainerRole.INTAKE),
                StorageGameTests.link(helper, wallBottom, ContainerRole.SORTED),
                StorageGameTests.link(helper, wallBottom.above(), ContainerRole.SORTED),
                StorageGameTests.link(helper, wallBottom.above(2), ContainerRole.SORTED));
        GolemEntity golem = StorageGameTests.spawnStorage(helper, GOLEM_POS, links, 0);

        helper.runAfterDelay(2400, () -> {
            int bottomDirt = count(helper, wallBottom, Items.DIRT);
            int middleSand = count(helper, wallBottom.above(), Items.SAND);
            int topCobble = count(helper, wallBottom.above(2), Items.COBBLESTONE);
            int intake = count(helper, INTAKE_POS, Items.COBBLESTONE) + count(helper, INTAKE_POS, Items.DIRT) + count(helper, INTAKE_POS, Items.SAND);
            helper.assertTrue(bottomDirt == 5, "The bottom coffer should hold the 5 dirt, it holds " + bottomDirt);
            helper.assertTrue(middleSand == 5, "The middle coffer should hold the 5 sand, it holds " + middleSand + ", intake sand "
                    + count(helper, INTAKE_POS, Items.SAND) + ", golem carries " + StorageGameTests.carried(golem, Items.SAND) + ", golem status " + golem.getStatus()
                    + ", intake cooldown " + golem.getBrain().getMemory(MemoryModuleTypeRegistry.STORAGE_INTAKE_COOLDOWN.value())
                    + ", unreachable " + golem.getBrain().getMemory(MemoryModuleTypeRegistry.UNREACHABLE_TARGETS.value()).orElse(java.util.Map.of()));
            helper.assertTrue(topCobble == 10, "The top coffer should hold the 10 cobblestone, it holds " + topCobble);
            helper.assertTrue(intake == 0, "The intake should be empty, it still holds " + intake + " items");
            helper.succeed();
        });
    }

    private static int count(GameTestHelper helper, BlockPos rel, Item item) {
        return StorageGameTests.countIn(helper, rel, item);
    }
}
