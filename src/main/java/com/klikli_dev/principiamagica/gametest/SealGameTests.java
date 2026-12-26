// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.codedefinedgui.CodeDefinedGui;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterState;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeRule;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterState;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealKind;
import com.klikli_dev.principiamagica.content.seal.SealItem;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Arrays;
import java.util.List;

/**
 * Tests of the clay seal: how a sealed sorted container admits items, how misplaced items leave it, and how several seals combine.
 * Sorting uses the storage job's rules, see {@link StorageGameTests}.
 */
public class SealGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos CATCH_ALL_POS = new BlockPos(2, 2, 0);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final BlockPos FAR_SORTED_POS = new BlockPos(6, 2, 0);
    private static final BlockPos DOUBLE_LEFT = new BlockPos(2, 2, 4);
    private static final BlockPos DOUBLE_RIGHT = new BlockPos(3, 2, 4);

    /**
     * A seal at rel, on the side of the container at rel - facing. Its configuration is set through its block entity.
     */
    static void seal(GameTestHelper helper, BlockPos rel, Direction facing, SealConfig config) {
        Block block = config.kind() == SealKind.ITEMS ? BlockRegistry.CLAY_SEAL.get() : BlockRegistry.CLAY_ATTRIBUTE_SEAL.get();
        BlockState state = block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        helper.setBlock(rel, state);
        helper.getBlockEntity(rel, SealBlockEntity.class).setConfig(config);
    }

    /**
     * An Items configuration with one entry per item, matched by item.
     */
    static SealConfig.ItemsSettings itemsConfig(Item... items) {
        List<ItemStack> stacks = Arrays.stream(items).map(ItemStack::new).toList();
        return SealConfig.ItemsSettings.EMPTY.withItems(new ListFilterState(ItemContainerContents.fromItems(stacks),
                ListFilterMode.ALLOW, false));
    }

    /**
     * The count of the item in the container at rel, see {@link StorageGameTests#countIn}.
     */
    private static int count(GameTestHelper helper, BlockPos rel, Item item) {
        return StorageGameTests.countIn(helper, rel, item);
    }

    /**
     * An attribute configuration with one rule: the planks tag, which the planks of any kind pass.
     */
    private static SealConfig.AttributeSettings planksRules() {
        CompoundTag payload = new CompoundTag();
        payload.putString("id", "minecraft:planks");
        AttributeRule planks = new AttributeRule(Identifier.fromNamespaceAndPath(CodeDefinedGui.MODID, "in_tag"), CustomData.of(payload), false);
        return new SealConfig.AttributeSettings(new AttributeFilterState(ItemStack.EMPTY, AttributeFilterMode.MATCH_ANY, List.of(planks)), ItemStack.EMPTY);
    }

    /**
     * An empty sorted container with an attribute seal for the planks rule takes the planks, which pass its rules, and leaves the dirt in the
     * catch-all, which the rules do not pass.
     */
    public static void sealAttributeSortedAcceptsMatchingRules(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.DIRT, 3), new ItemStack(Items.OAK_PLANKS, 3));
        helper.setBlock(SORTED_POS, Blocks.CHEST);
        seal(helper, new BlockPos(5, 2, 0), Direction.EAST, planksRules());
        StorageGameTests.spawnStorage(helper, GOLEM_POS,
                List.of(StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), StorageGameTests.link(helper, SORTED_POS, ContainerRole.SORTED)), 0);

        helper.runAfterDelay(400, () -> {
            int planks = count(helper, SORTED_POS, Items.OAK_PLANKS);
            int dirt = count(helper, SORTED_POS, Items.DIRT);
            helper.assertTrue(planks == 3 && dirt == 0 && count(helper, CATCH_ALL_POS, Items.DIRT) == 3,
                    "The attribute seal should sort the 3 planks and leave the dirt, sorted has " + planks + " planks and " + dirt + " dirt");
            helper.succeed();
        });
    }

    /**
     * An empty sorted container with a seal admits its matching item, even though it holds nothing yet.
     */
    public static void sealSortedAcceptsMatchingWhenEmpty(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COBBLESTONE, 3));
        helper.setBlock(SORTED_POS, Blocks.CHEST);
        seal(helper, new BlockPos(5, 2, 0), Direction.EAST, itemsConfig(Items.COBBLESTONE));
        StorageGameTests.spawnStorage(helper, GOLEM_POS,
                List.of(StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), StorageGameTests.link(helper, SORTED_POS, ContainerRole.SORTED)), 0);

        helper.runAfterDelay(400, () -> {
            int sorted = count(helper, SORTED_POS, Items.COBBLESTONE);
            int catchAll = count(helper, CATCH_ALL_POS, Items.COBBLESTONE);
            helper.assertTrue(sorted == 3 && catchAll == 0,
                    "The empty sealed container should take all 3 matching cobblestone, sorted has " + sorted + ", catch-all has " + catchAll);
            helper.succeed();
        });
    }

    /**
     * An empty sorted container with a seal for cobblestone does not take dirt: the seal admits exactly what matches.
     */
    public static void sealSortedRejectsNonMatching(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.DIRT, 3));
        helper.setBlock(SORTED_POS, Blocks.CHEST);
        seal(helper, new BlockPos(5, 2, 0), Direction.EAST, itemsConfig(Items.COBBLESTONE));
        StorageGameTests.spawnStorage(helper, GOLEM_POS,
                List.of(StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), StorageGameTests.link(helper, SORTED_POS, ContainerRole.SORTED)), 0);

        helper.runAfterDelay(300, () -> {
            int sorted = count(helper, SORTED_POS, Items.DIRT);
            int catchAll = count(helper, CATCH_ALL_POS, Items.DIRT);
            helper.assertTrue(sorted == 0 && catchAll == 3,
                    "Dirt does not match the seal and should stay in the catch-all, sorted has " + sorted + ", catch-all has " + catchAll);
            helper.succeed();
        });
    }

    /**
     * Dirt that sits in a sealed container its seal does not admit moves to the catch-all, which has room.
     */
    public static void sealMisplacedMovesToCatchAll(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        helper.setBlock(CATCH_ALL_POS, Blocks.CHEST);
        StorageGameTests.chest(helper, SORTED_POS, new ItemStack(Items.DIRT, 2));
        seal(helper, new BlockPos(5, 2, 0), Direction.EAST, itemsConfig(Items.COBBLESTONE));
        StorageGameTests.spawnStorage(helper, GOLEM_POS,
                List.of(StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), StorageGameTests.link(helper, SORTED_POS, ContainerRole.SORTED)), 0);

        helper.runAfterDelay(400, () -> {
            int sorted = count(helper, SORTED_POS, Items.DIRT);
            int catchAll = count(helper, CATCH_ALL_POS, Items.DIRT);
            helper.assertTrue(sorted == 0 && catchAll == 2,
                    "The misplaced dirt should leave the sealed container for the catch-all, sorted has " + sorted + ", catch-all has " + catchAll);
            helper.succeed();
        });
    }

    /**
     * Misplaced dirt in one sealed container goes to another sealed container that admits dirt, not to a catch-all.
     */
    public static void sealMisplacedMovesToMatchingSealedHome(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, SORTED_POS, new ItemStack(Items.DIRT, 2));
        helper.setBlock(FAR_SORTED_POS, Blocks.CHEST);
        seal(helper, new BlockPos(4, 2, 1), Direction.SOUTH, itemsConfig(Items.COBBLESTONE));
        seal(helper, new BlockPos(6, 2, 1), Direction.SOUTH, itemsConfig(Items.DIRT));
        StorageGameTests.spawnStorage(helper, GOLEM_POS,
                List.of(StorageGameTests.link(helper, SORTED_POS, ContainerRole.SORTED), StorageGameTests.link(helper, FAR_SORTED_POS, ContainerRole.SORTED)), 0);

        helper.runAfterDelay(500, () -> {
            int first = count(helper, SORTED_POS, Items.DIRT);
            int second = count(helper, FAR_SORTED_POS, Items.DIRT);
            helper.assertTrue(first == 0 && second == 2,
                    "The misplaced dirt should move to the sealed container that admits dirt, first has " + first + ", second has " + second);
            helper.succeed();
        });
    }

    /**
     * Misplaced items stay where they are when no sorted home and no catch-all has room. They are not lost, and nothing loops.
     */
    public static void sealMisplacedStaysWithoutDestination(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, SORTED_POS, new ItemStack(Items.DIRT, 2));
        seal(helper, new BlockPos(5, 2, 0), Direction.EAST, itemsConfig(Items.COBBLESTONE));
        StorageGameTests.spawnStorage(helper, GOLEM_POS, List.of(StorageGameTests.link(helper, SORTED_POS, ContainerRole.SORTED)), 0);

        helper.runAfterDelay(400, () -> {
            int sorted = count(helper, SORTED_POS, Items.DIRT);
            helper.assertTrue(sorted == 2, "Dirt without a destination should stay in the sealed container, has " + sorted);
            helper.succeed();
        });
    }

    /**
     * Seals on both halves of a double chest combine with any: each half's item is admitted, and the chest is one container.
     */
    public static void sealDoubleChestHalvesCombineWithAny(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.doubleChest(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COBBLESTONE, 2), new ItemStack(Items.DIRT, 2));
        seal(helper, new BlockPos(2, 2, 3), Direction.NORTH, itemsConfig(Items.COBBLESTONE));
        seal(helper, new BlockPos(3, 2, 3), Direction.NORTH, itemsConfig(Items.DIRT));
        StorageGameTests.spawnStorage(helper, GOLEM_POS,
                List.of(StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), StorageGameTests.link(helper, DOUBLE_LEFT, ContainerRole.SORTED)), 0);

        helper.runAfterDelay(500, () -> {
            int cobblestone = count(helper, DOUBLE_LEFT, Items.COBBLESTONE);
            int dirt = count(helper, DOUBLE_LEFT, Items.DIRT);
            int catchAll = count(helper, CATCH_ALL_POS, Items.COBBLESTONE) + count(helper, CATCH_ALL_POS, Items.DIRT);
            helper.assertTrue(cobblestone == 2 && dirt == 2 && catchAll == 0,
                    "Both halves' seals should admit their item, chest has " + cobblestone + " cobblestone and " + dirt + " dirt, catch-all has " + catchAll);
            helper.succeed();
        });
    }

    /**
     * Two sealed containers that both admit cobblestone: each cobblestone ends up in one of them, the count stays the same, nothing loops.
     */
    public static void sealTwoMatchingSealedContainersDoNotLoop(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COBBLESTONE, 3));
        helper.setBlock(SORTED_POS, Blocks.CHEST);
        helper.setBlock(FAR_SORTED_POS, Blocks.CHEST);
        seal(helper, new BlockPos(4, 2, 1), Direction.SOUTH, itemsConfig(Items.COBBLESTONE));
        seal(helper, new BlockPos(6, 2, 1), Direction.SOUTH, itemsConfig(Items.COBBLESTONE));
        StorageGameTests.spawnStorage(helper, GOLEM_POS,
                List.of(StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL),
                        StorageGameTests.link(helper, SORTED_POS, ContainerRole.SORTED),
                        StorageGameTests.link(helper, FAR_SORTED_POS, ContainerRole.SORTED)), 0);

        helper.runAfterDelay(600, () -> {
            int sorted = count(helper, SORTED_POS, Items.COBBLESTONE) + count(helper, FAR_SORTED_POS, Items.COBBLESTONE);
            int catchAll = count(helper, CATCH_ALL_POS, Items.COBBLESTONE);
            helper.assertTrue(sorted == 3 && catchAll == 0,
                    "All 3 cobblestone should end in the two sealed containers exactly once, they hold " + sorted + ", catch-all has " + catchAll);
            helper.succeed();
        });
    }

    /**
     * An Items seal without entries is unconfigured: it does not filter, so the sorted container takes the kinds it already holds.
     */
    public static void sealUnconfiguredDoesNotFilter(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COBBLESTONE, 3));
        StorageGameTests.chest(helper, SORTED_POS, new ItemStack(Items.COBBLESTONE, 1));
        seal(helper, new BlockPos(5, 2, 0), Direction.EAST, SealConfig.ItemsSettings.EMPTY);
        StorageGameTests.spawnStorage(helper, GOLEM_POS,
                List.of(StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), StorageGameTests.link(helper, SORTED_POS, ContainerRole.SORTED)), 0);

        helper.runAfterDelay(400, () -> {
            int sorted = count(helper, SORTED_POS, Items.COBBLESTONE);
            int catchAll = count(helper, CATCH_ALL_POS, Items.COBBLESTONE);
            helper.assertTrue(sorted == 4 && catchAll == 0,
                    "An unconfigured seal should not filter, sorted has " + sorted + ", catch-all has " + catchAll);
            helper.succeed();
        });
    }

    /**
     * A seal on a catch-all container is a label: the catch-all keeps its items, and the sorted container still takes the matching kind.
     */
    public static void sealCatchAllSealIsLabelOnly(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COBBLESTONE, 3));
        StorageGameTests.chest(helper, SORTED_POS, new ItemStack(Items.COBBLESTONE, 1));
        seal(helper, new BlockPos(3, 2, 0), Direction.EAST, itemsConfig(Items.DIRT));
        StorageGameTests.spawnStorage(helper, GOLEM_POS,
                List.of(StorageGameTests.link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), StorageGameTests.link(helper, SORTED_POS, ContainerRole.SORTED)), 0);

        helper.runAfterDelay(400, () -> {
            int sorted = count(helper, SORTED_POS, Items.COBBLESTONE);
            int catchAll = count(helper, CATCH_ALL_POS, Items.COBBLESTONE);
            helper.assertTrue(sorted == 4 && catchAll == 0,
                    "A catch-all seal should not change sorting, sorted has " + sorted + ", catch-all has " + catchAll);
            helper.succeed();
        });
    }

}
