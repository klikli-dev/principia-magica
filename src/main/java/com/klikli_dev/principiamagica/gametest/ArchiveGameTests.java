// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkReservations;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveContents;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveIndexBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveIndexBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveStructure;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveVessel;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWall;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWallShape;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWalls;
import com.klikli_dev.principiamagica.content.golem.workshop.info.WorkshopInfo;
import com.klikli_dev.principiamagica.content.golem.workshop.info.WorkshopInfoBuilder;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the archive blocks: formation and frame flags, growing and shrinking, walls touching and back to back, reasons, contents drops,
 * no item capability, saving and loading, the comparator and light, and the index active state.
 */
public final class ArchiveGameTests {

    static final BlockPos WALL = new BlockPos(3, 2, 3);

    private ArchiveGameTests() {
    }

    static ArchiveSlateBlockEntity slate(GameTestHelper helper, BlockPos rel) {
        return ArchiveTestSupport.slateAt(helper, rel);
    }

    static ArchiveIndexBlockEntity index(GameTestHelper helper, BlockPos rel) {
        return (ArchiveIndexBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(rel));
    }

    /**
     * Places a 2x2 wall at WALL facing south, with some contents in its top-left slate.
     */
    static ArchiveSlateBlockEntity archiveWith(GameTestHelper helper, Item item, int count) {
        StorageGameTests.buildFloor(helper);
        ArchiveTestSupport.placeWall(helper, WALL);
        ArchiveSlateBlockEntity slate = slate(helper, WALL.above());
        helper.assertTrue(slate != null, "The top-left slate has its block entity");
        if (count > 0) {
            helper.assertTrue(slate.insert(new ItemStack(item), count) == count, "The slate takes " + count + " " + item);
        }
        return slate;
    }

    static CompoundTag withDamagedEntry(CompoundTag saved) {
        CompoundTag copy = saved.copy();
        ListTag entries = copy.getListOrEmpty(ArchiveSlateBlockEntity.CONTENTS_KEY).copy();
        CompoundTag stack = new CompoundTag();
        stack.putString("id", "principiamagica:not_an_item");
        stack.putInt("count", 1);
        CompoundTag damaged = new CompoundTag();
        damaged.put("item", stack);
        damaged.putInt("count", 3);
        entries.add(damaged);
        copy.put(ArchiveSlateBlockEntity.CONTENTS_KEY, entries);
        return copy;
    }

    /**
     * Breaking one slate drops only that slate's own contents, once, and the slate item once; the other slates' contents stay.
     */
    public static void breakingSlateDropsOnlyItsOwnContents(GameTestHelper helper) {
        ArchiveSlateBlockEntity topLeft = archiveWith(helper, Items.DIRT, 70);
        topLeft.insert(new ItemStack(Items.COBBLESTONE), 7);
        ArchiveSlateBlockEntity bottomRight = slate(helper, WALL.east());
        bottomRight.insert(new ItemStack(Items.STONE), 5);
        ServerPlayer player = survivalPlayer(helper);
        player.gameMode.destroyBlock(helper.absolutePos(WALL.above()));

        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(WALL.above())).isAir(), "The broken slate is gone");
        AABB area = new AABB(helper.absolutePos(WALL.above())).inflate(3);
        helper.assertTrue(countDrops(helper, area, Items.DIRT) == 70, "Seventy dirt drop once, it is " + countDrops(helper, area, Items.DIRT));
        helper.assertTrue(countDrops(helper, area, Items.COBBLESTONE) == 7, "Seven cobblestone drop once");
        helper.assertTrue(countDrops(helper, area, Items.STONE) == 0, "Another slate's contents do not drop");
        helper.assertTrue(countDrops(helper, area, ItemRegistry.ARCHIVE_SLATE.get()) == 1, "The slate item drops once");
        helper.assertTrue(bottomRight.count(new ItemStack(Items.STONE)) == 5, "The other slate keeps its five stone");
        helper.succeed();
    }

    public static void slateBrokenInCreativeStillDropsContents(GameTestHelper helper) {
        archiveWith(helper, Items.DIRT, 12);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        player.gameMode.destroyBlock(helper.absolutePos(WALL.above()));
        AABB area = new AABB(helper.absolutePos(WALL.above())).inflate(3);
        helper.assertTrue(countDrops(helper, area, Items.DIRT) == 12, "The contents drop in creative too");
        helper.assertTrue(countDrops(helper, area, ItemRegistry.ARCHIVE_SLATE.get()) == 0, "Creative gives no slate item");
        helper.succeed();
    }

    public static void explosionDropsContentsOnce(GameTestHelper helper) {
        archiveWith(helper, Items.DIRT, 33);
        BlockPos center = helper.absolutePos(WALL.above());
        helper.getLevel().explode(null, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 1.5F, Level.ExplosionInteraction.BLOCK);
        AABB area = new AABB(center).inflate(4);
        helper.assertTrue(countDrops(helper, area, Items.DIRT) == 33, "Thirty-three dirt drop once, it is " + countDrops(helper, area, Items.DIRT));
        helper.assertTrue(countDrops(helper, area, ItemRegistry.ARCHIVE_SLATE.get()) <= 1, "The slate item drops at most once");
        helper.succeed();
    }

    public static void pistonDoesNotMoveSlateWithContents(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        BlockPos pistonPos = new BlockPos(1, 2, 3);
        BlockPos index = new BlockPos(2, 2, 3);
        ArchiveTestSupport.placeWall(helper, index);
        slate(helper, index.above()).insert(new ItemStack(Items.DIRT), 9);
        helper.setBlock(pistonPos, Blocks.PISTON.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        helper.setBlock(pistonPos.above(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(ArchiveTestSupport.isFormed(helper, index.above()), "The slate is not pushed");
            helper.assertTrue(slate(helper, index.above()).count(new ItemStack(Items.DIRT)) == 9, "The slate keeps its nine dirt");
            helper.assertTrue(!helper.getLevel().getBlockState(helper.absolutePos(pistonPos)).getValue(BlockStateProperties.EXTENDED),
                    "The piston does not extend");
            helper.succeed();
        });
    }

    public static void archiveCannotBeReachedByItemsOrGolems(GameTestHelper helper) {
        archiveWith(helper, Items.DIRT, 10);
        ServerLevel level = helper.getLevel();
        BlockPos slate = helper.absolutePos(WALL.above());
        BlockPos index = helper.absolutePos(WALL);
        for (Direction side : Direction.values()) {
            helper.assertTrue(level.getCapability(Capabilities.Item.BLOCK, slate, side) == null, "No item capability on the slate " + side);
            helper.assertTrue(level.getCapability(Capabilities.Item.BLOCK, index, side) == null, "No item capability on the index " + side);
        }
        helper.assertTrue(!(level.getBlockEntity(slate) instanceof Container), "The slate is not a container");
        helper.assertTrue(!(level.getBlockEntity(slate) instanceof MenuProvider), "The slate has no menu");
        helper.assertTrue(!ContainerAccess.hasItemCapability(level, slate), "The slate is no container for the stock");
        ContainerLink link = CraftingGameTests.link(helper, WALL.above(), ContainerRole.BOTH);
        helper.assertTrue(ContainerAccess.itemHandler(level, link) == null, "A golem's link to the slate gets no handler");
        helper.setBlock(WALL.above().above(), Blocks.HOPPER.defaultBlockState().setValue(BlockStateProperties.FACING_HOPPER, Direction.DOWN));
        BlockPos hopperPos = helper.absolutePos(WALL.above().above());
        HopperBlockEntity hopper = (HopperBlockEntity) level.getBlockEntity(hopperPos);
        hopper.setItem(0, new ItemStack(Items.STONE, 5));
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(slate(helper, WALL.above()).count(new ItemStack(Items.STONE)) == 0, "The hopper puts no stone in");
            helper.assertTrue(hopper.getItem(0).getCount() == 5, "The hopper keeps its stone");
            helper.succeed();
        });
    }

    public static void slateSavesContentsOwnerAndWall(GameTestHelper helper) {
        ArchiveSlateBlockEntity slate = archiveWith(helper, Items.DIRT, 10);
        UUID owner = UUID.fromString("11111111-2222-3333-4444-555555555555");
        slate.setOwner(Optional.of(owner));
        slate.insert(new ItemStack(Items.COBBLESTONE), 4);
        CompoundTag saved = slate.saveWithFullMetadata(helper.getLevel().registryAccess());
        BlockEntity loaded = BlockEntity.loadStatic(slate.getBlockPos(), slate.getBlockState(), saved, helper.getLevel().registryAccess());
        helper.assertTrue(loaded instanceof ArchiveSlateBlockEntity copy && copy.count(new ItemStack(Items.DIRT)) == 10
                        && copy.count(new ItemStack(Items.COBBLESTONE)) == 4 && copy.owner().equals(Optional.of(owner))
                        && copy.wall().isPresent() && copy.wall().get().index().equals(helper.absolutePos(WALL))
                        && copy.wall().get().shape().equals(new ArchiveWallShape(2, 2, 0, 0)),
                "The slate loads with contents, owner and wall reference, it is " + loaded);
        ArchiveIndexBlockEntity index = index(helper, WALL);
        CompoundTag indexSaved = index.saveWithFullMetadata(helper.getLevel().registryAccess());
        BlockEntity loadedIndex = BlockEntity.loadStatic(index.getBlockPos(), index.getBlockState(), indexSaved, helper.getLevel().registryAccess());
        helper.assertTrue(loadedIndex instanceof ArchiveIndexBlockEntity copy && copy.shape().equals(Optional.of(new ArchiveWallShape(2, 2, 0, 0))),
                "The index loads with its wall shape, it is " + loadedIndex);
        helper.succeed();
    }

    public static void damagedEntryIsDroppedAlone(GameTestHelper helper) {
        ArchiveSlateBlockEntity slate = archiveWith(helper, Items.DIRT, 10);
        CompoundTag damaged = withDamagedEntry(slate.saveWithFullMetadata(helper.getLevel().registryAccess()));
        BlockEntity loaded = BlockEntity.loadStatic(slate.getBlockPos(), slate.getBlockState(), damaged, helper.getLevel().registryAccess());
        helper.assertTrue(loaded instanceof ArchiveSlateBlockEntity copy && copy.count(new ItemStack(Items.DIRT)) == 10,
                "The valid dirt loads beside the damaged entry, it is " + loaded);
        helper.succeed();
    }

    /**
     * A saved wall shape whose index lies outside its rectangle does not throw: the shape fails to decode as a data error and the index loads
     * with no shape, so the wall is unformed.
     */
    public static void inconsistentWallShapeDegradesToUnformed(GameTestHelper helper) {
        CompoundTag inconsistent = new CompoundTag();
        inconsistent.putInt("width", 2);
        inconsistent.putInt("height", 2);
        inconsistent.putInt("index_x", 2);
        inconsistent.putInt("index_y", 0);
        helper.assertTrue(ArchiveWallShape.CODEC.parse(NbtOps.INSTANCE, inconsistent).result().isEmpty(),
                "An index outside the wall rectangle fails to decode instead of throwing");
        archiveWith(helper, Items.DIRT, 0);
        ArchiveIndexBlockEntity index = index(helper, WALL);
        CompoundTag saved = index.saveWithFullMetadata(helper.getLevel().registryAccess());
        saved.put("wall", inconsistent);
        BlockEntity loaded = BlockEntity.loadStatic(index.getBlockPos(), index.getBlockState(), saved,
                helper.getLevel().registryAccess());
        helper.assertTrue(loaded instanceof ArchiveIndexBlockEntity copy && copy.shape().isEmpty(),
                "An index with an inconsistent saved shape loads unformed, it is " + loaded);
        helper.succeed();
    }

    /**
     * The slate blockstate carries no per-slot properties; the used slots are the block entity's content, synced as a small mask without the
     * items through its update tag.
     */
    public static void slateSyncsUsedMaskNotItems(GameTestHelper helper) {
        int states = BlockRegistry.ARCHIVE_SLATE.get().getStateDefinition().getPossibleStates().size();
        helper.assertTrue(states <= 256, "The slate blockstate has no per-slot properties, it has " + states + " states");
        ArchiveSlateBlockEntity slate = archiveWith(helper, Items.DIRT, 10);
        helper.assertTrue(slate.usedMask() == 1, "One used slot is bit zero, mask is " + slate.usedMask());
        CompoundTag tag = slate.getUpdateTag(helper.getLevel().registryAccess());
        helper.assertTrue(tag.getIntOr("used_mask", 0) == 1, "The update tag carries the used mask, it is " + tag);
        helper.assertTrue(!tag.contains(ArchiveSlateBlockEntity.CONTENTS_KEY), "The update tag carries no items, it is " + tag);
        helper.assertTrue(tag.size() == 1, "The update tag carries only the mask, it is " + tag);
        ArchiveSlateBlockEntity copy = new ArchiveSlateBlockEntity(slate.getBlockPos(), slate.getBlockState());
        copy.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
        helper.assertTrue(copy.usedMask() == 1 && copy.used() == 0,
                "A client slate loads the mask and no items, mask " + copy.usedMask() + " used " + copy.used());
        slate.insert(new ItemStack(Items.COBBLESTONE), 64);
        helper.assertTrue(slate.usedMask() == 3, "Two used slots are the first two bits, mask is " + slate.usedMask());
        slate.extract(new ItemStack(Items.DIRT), 10);
        helper.assertTrue(slate.usedMask() == 2, "Emptying a slot clears its bit, mask is " + slate.usedMask());
        helper.succeed();
    }

    public static void comparatorAndLightFollowWallUsage(GameTestHelper helper) {
        archiveWith(helper, Items.DIRT, 0);
        ServerLevel level = helper.getLevel();
        BlockPos index = helper.absolutePos(WALL);
        ArchiveSlateBlockEntity topLeft = slate(helper, WALL.above());
        ArchiveIndexBlockEntity indexEntity = index(helper, WALL);
        helper.assertTrue(indexEntity.shape().equals(Optional.of(new ArchiveWallShape(2, 2, 0, 0))), "The index holds the wall shape");
        helper.assertTrue(level.getBlockState(index).getAnalogOutputSignal(level, index, Direction.NORTH) == 0, "An empty wall reads 0");
        topLeft.insert(new ItemStack(Items.DIRT), 1);
        helper.assertTrue(level.getBlockState(index).getAnalogOutputSignal(level, index, Direction.NORTH)
                        == ArchiveContents.comparatorSignal(1, 27), "One used slate slot reads its share of the wall's 27 slots");
        topLeft.insert(new ItemStack(Items.DIRT), 3 * 64 + 64);
        helper.assertTrue(level.getBlockState(index).getAnalogOutputSignal(level, index, Direction.NORTH)
                        == ArchiveContents.comparatorSignal(5, 27), "Five used slots read their share of the wall");
        helper.assertTrue(!level.getBlockState(index).getValue(ArchiveIndexBlock.ACTIVE), "An unowned wall is idle");
        helper.assertTrue(level.getBlockState(index).getLightEmission() == 0, "An idle index gives no light");
        topLeft.setOwner(Optional.of(UUID.randomUUID()));
        helper.assertTrue(level.getBlockState(index).getValue(ArchiveIndexBlock.ACTIVE), "A claimed wall is active");
        helper.assertTrue(level.getBlockState(index).getLightEmission() == 9, "An active index gives light 9");
        topLeft.setOwner(Optional.empty());
        helper.assertTrue(!level.getBlockState(index).getValue(ArchiveIndexBlock.ACTIVE), "Clearing the owner makes the wall idle again");
        helper.succeed();
    }

    public static void wallFormsWithFrameFlagsAndRejectsIncomplete(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        BlockPos index = WALL;
        helper.setBlock(index, ArchiveTestSupport.indexState(Direction.SOUTH));
        helper.setBlock(index.above(), ArchiveTestSupport.slateState(Direction.SOUTH));
        helper.setBlock(index.east(), ArchiveTestSupport.slateState(Direction.SOUTH));
        helper.assertTrue(!ArchiveTestSupport.isFormed(helper, index), "An incomplete 2x2 wall is not formed");
        helper.assertTrue(ArchiveWalls.reasonAt(helper.getLevel(), helper.absolutePos(index.above())) == ArchiveStructure.Reason.NEEDS_RECTANGLE,
                "An incomplete wall says it needs a filled rectangle");
        helper.setBlock(index.above().east(), ArchiveTestSupport.slateState(Direction.SOUTH));
        ArchiveWall wall = ArchiveWalls.formedWall(helper.getLevel(), helper.absolutePos(index)).orElse(null);
        helper.assertTrue(wall != null && wall.shape().equals(new ArchiveWallShape(2, 2, 0, 0)), "The completed 2x2 forms, got " + wall);
        BlockState bottomLeft = helper.getLevel().getBlockState(helper.absolutePos(index));
        helper.assertTrue(bottomLeft.getValue(ArchiveBlock.FORMED) && bottomLeft.getValue(ArchiveBlock.FRAME_LEFT)
                && bottomLeft.getValue(ArchiveBlock.FRAME_BOTTOM) && !bottomLeft.getValue(ArchiveBlock.FRAME_RIGHT)
                && !bottomLeft.getValue(ArchiveBlock.FRAME_TOP), "The bottom-left index has the left and bottom frame flags");
        BlockState topRight = helper.getLevel().getBlockState(helper.absolutePos(index.above().east()));
        helper.assertTrue(topRight.getValue(ArchiveBlock.FRAME_RIGHT) && topRight.getValue(ArchiveBlock.FRAME_TOP)
                && !topRight.getValue(ArchiveBlock.FRAME_LEFT) && !topRight.getValue(ArchiveBlock.FRAME_BOTTOM),
                "The top-right slate has the right and top frame flags");
        helper.succeed();
    }

    public static void wallGrowsWhenLargerRectangleCompletedAndShrinksWhenLost(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ArchiveTestSupport.placeWall(helper, WALL);
        BlockPos rightBottom = WALL.east().east();
        BlockPos rightTop = rightBottom.above();
        helper.setBlock(rightBottom, ArchiveTestSupport.slateState(Direction.SOUTH));
        ArchiveWall kept = ArchiveWalls.formedWall(helper.getLevel(), helper.absolutePos(WALL)).orElseThrow();
        helper.assertTrue(kept.shape().equals(new ArchiveWallShape(2, 2, 0, 0)), "An extra block keeps the wall at its 2x2 rectangle");
        helper.assertTrue(!ArchiveTestSupport.isFormed(helper, rightBottom), "The extra block stays unformed until the rectangle is filled");
        helper.setBlock(rightTop, ArchiveTestSupport.slateState(Direction.SOUTH));
        ArchiveWall grown = ArchiveWalls.formedWall(helper.getLevel(), helper.absolutePos(WALL)).orElseThrow();
        helper.assertTrue(grown.shape().equals(new ArchiveWallShape(3, 2, 0, 0)), "The completed 3x2 grows the wall, got " + grown.shape());
        helper.assertTrue(ArchiveTestSupport.isFormed(helper, rightTop), "The new right column is formed");
        helper.assertTrue(!helper.getLevel().getBlockState(helper.absolutePos(WALL.above().east())).getValue(ArchiveBlock.FRAME_RIGHT),
                "The old top-right edge loses its right frame flag as the wall grows");
        helper.setBlock(rightTop, Blocks.AIR);
        ArchiveWall shrunk = ArchiveWalls.formedWall(helper.getLevel(), helper.absolutePos(WALL)).orElseThrow();
        helper.assertTrue(shrunk.shape().equals(new ArchiveWallShape(2, 2, 0, 0)), "Losing a block recomputes the wall to its remaining 2x2, got "
                + shrunk.shape());
        helper.assertTrue(!ArchiveTestSupport.isFormed(helper, rightBottom), "The leftover block outside the recomputed wall is unformed");
        helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(WALL.above().east())).getValue(ArchiveBlock.FRAME_RIGHT),
                "The recomputed wall restores the right frame edge on the remaining top-right block");
        helper.succeed();
    }

    public static void twoIndexesHoleTooLargeAndMixedFacingGiveReasons(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        BlockPos base = new BlockPos(2, 2, 2);
        // Two indexes in a 2x2
        helper.setBlock(base, ArchiveTestSupport.indexState(Direction.SOUTH));
        helper.setBlock(base.east(), ArchiveTestSupport.indexState(Direction.SOUTH));
        helper.setBlock(base.above(), ArchiveTestSupport.slateState(Direction.SOUTH));
        helper.setBlock(base.above().east(), ArchiveTestSupport.slateState(Direction.SOUTH));
        helper.assertTrue(ArchiveWalls.reasonAt(helper.getLevel(), helper.absolutePos(base)) == ArchiveStructure.Reason.ONLY_ONE_INDEX,
                "Two indexes say only one index");
        // Mixed facing in a 2x2
        BlockPos mixed = new BlockPos(6, 2, 2);
        helper.setBlock(mixed, ArchiveTestSupport.indexState(Direction.SOUTH));
        helper.setBlock(mixed.east(), ArchiveTestSupport.slateState(Direction.EAST));
        helper.setBlock(mixed.above(), ArchiveTestSupport.slateState(Direction.SOUTH));
        helper.setBlock(mixed.above().east(), ArchiveTestSupport.slateState(Direction.SOUTH));
        helper.assertTrue(ArchiveWalls.reasonAt(helper.getLevel(), helper.absolutePos(mixed.above())) == ArchiveStructure.Reason.NEEDS_RECTANGLE,
                "A mixed-facing block leaves a hole and needs a filled rectangle");
        // Too large: six wide without an index
        BlockPos large = new BlockPos(1, 2, 6);
        for (int x = 0; x < 6; x++) {
            helper.setBlock(large.east(x), ArchiveTestSupport.slateState(Direction.SOUTH));
            helper.setBlock(large.east(x).above(), ArchiveTestSupport.slateState(Direction.SOUTH));
        }
        helper.assertTrue(ArchiveWalls.reasonAt(helper.getLevel(), helper.absolutePos(large)) == ArchiveStructure.Reason.TOO_LARGE,
                "A 6x2 group says too large");
        helper.succeed();
    }

    public static void touchingAndBackToBackWallsStaySeparate(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        BlockPos first = new BlockPos(2, 2, 2);
        BlockPos touching = new BlockPos(4, 2, 2);
        ArchiveTestSupport.placeWall(helper, first);
        ArchiveTestSupport.placeWall(helper, touching);
        ArchiveWall foundFirst = ArchiveWalls.formedWall(helper.getLevel(), helper.absolutePos(first)).orElseThrow();
        ArchiveWall foundTouching = ArchiveWalls.formedWall(helper.getLevel(), helper.absolutePos(touching)).orElseThrow();
        helper.assertTrue(foundFirst.index().equals(helper.absolutePos(first))
                        && foundTouching.index().equals(helper.absolutePos(touching))
                        && foundFirst.shape().equals(new ArchiveWallShape(2, 2, 0, 0))
                        && foundTouching.shape().equals(new ArchiveWallShape(2, 2, 0, 0)),
                "Touching walls stay their own 2x2 walls, got " + foundFirst + " and " + foundTouching);
        BlockPos back = new BlockPos(2, 2, 3);
        ArchiveTestSupport.placeWall(helper, back, Direction.NORTH, 2, 2, 0, 0);
        helper.assertTrue(ArchiveWalls.formedWall(helper.getLevel(), helper.absolutePos(back)).isPresent(),
                "A back-to-back wall forms in its own plane");
        helper.assertTrue(ArchiveWalls.formedWall(helper.getLevel(), helper.absolutePos(first)).orElseThrow().shape()
                        .equals(new ArchiveWallShape(2, 2, 0, 0)),
                "The back-to-back wall does not change the first wall");
        helper.succeed();
    }

    public static void placedBlockTakesOverWallFacing(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ArchiveTestSupport.placeWall(helper, WALL, Direction.SOUTH, 2, 2, 0, 0);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        ItemStack stack = new ItemStack(ItemRegistry.ARCHIVE_SLATE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos clicked = helper.absolutePos(WALL.above());
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        BlockPos placed = WALL.above().above();
        BlockState placedState = helper.getLevel().getBlockState(helper.absolutePos(placed));
        helper.assertTrue(placedState.getBlock() instanceof ArchiveSlateBlock
                        && placedState.getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.SOUTH,
                "A block placed against a south-facing wall takes its facing, got " + placedState);
        helper.succeed();
    }

    public static void unformedWallIndexGivesReasonOnStylusLinking(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        BlockPos index = new BlockPos(6, 2, 0);
        WorkshopLinkGameTests.placeBoard(helper, new BlockPos(4, 2, 0));
        helper.setBlock(index, ArchiveTestSupport.indexState(Direction.SOUTH));
        helper.setBlock(index.above(), ArchiveTestSupport.slateState(Direction.SOUTH));
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, new BlockPos(0, 2, 0));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(new BlockPos(4, 2, 0));
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        WorkshopBoards.PartResult result = WorkshopBoards.togglePart(player, level, board, helper.absolutePos(index), null);
        helper.assertTrue(result == WorkshopBoards.PartResult.ARCHIVE_NEEDS_RECTANGLE,
                "Linking an unformed archive says it needs a filled rectangle, got " + result);
        helper.succeed();
    }

    public static void formedWallAndClaimsRoundTrip(GameTestHelper helper) {
        archiveWith(helper, Items.DIRT, 9);
        ArchiveSlateBlockEntity slate = slate(helper, WALL.above());
        UUID owner = UUID.randomUUID();
        slate.setOwner(Optional.of(owner));
        ServerLevel level = helper.getLevel();
        ArchiveWall wall = ArchiveWalls.formedWall(level, helper.absolutePos(WALL)).orElseThrow();
        helper.assertTrue(ArchiveWalls.availability(level, wall) == ArchiveWalls.Availability.VALID, "The wall is valid");
        ArchiveSlateBlockEntity bottomRight = slate(helper, WALL.east());
        bottomRight.setOwner(Optional.of(owner));
        ArchiveWallShape shape = wall.shape();
        // Save and reload every archive block entity of the wall
        for (BlockPos pos : wall.allBlocks()) {
            BlockEntity entity = level.getBlockEntity(pos);
            CompoundTag saved = entity.saveWithFullMetadata(level.registryAccess());
            BlockEntity loaded = BlockEntity.loadStatic(entity.getBlockPos(), entity.getBlockState(), saved, level.registryAccess());
            if (pos.equals(wall.index())) {
                helper.assertTrue(loaded instanceof ArchiveIndexBlockEntity copy && copy.shape().equals(Optional.of(shape)),
                        "The index reloads its shape");
            } else if (pos.equals(wall.slatePositions().getFirst())) {
                helper.assertTrue(loaded instanceof ArchiveSlateBlockEntity copy && copy.owner().equals(Optional.of(owner))
                        && copy.count(new ItemStack(Items.DIRT)) == 9 && copy.wall().isPresent()
                        && copy.wall().get().shape().equals(shape), "The claimed slate reloads contents, owner and wall reference");
            }
        }
        helper.succeed();
    }

    public static void wallStoresAcrossItsSlatesAsOneVessel(GameTestHelper helper) {
        archiveWith(helper, Items.DIRT, 0);
        ServerLevel level = helper.getLevel();
        BlockPos index = helper.absolutePos(WALL);
        ArchiveWall wall = ArchiveWalls.formedWall(level, index).orElseThrow();
        UUID order = UUID.randomUUID();
        List<BlockPos> slates = wall.slatePositions();
        ArchiveSlateBlockEntity first = (ArchiveSlateBlockEntity) level.getBlockEntity(slates.get(0));
        ArchiveSlateBlockEntity second = (ArchiveSlateBlockEntity) level.getBlockEntity(slates.get(1));
        first.setOwner(Optional.of(order));
        second.setOwner(Optional.of(order));
        ArchiveVessel vessel = ArchiveWalls.vesselOf(level, wall, order).orElseThrow();
        helper.assertTrue(vessel.slates().size() == 2, "The vessel merges the two owned slates of the wall");
        helper.assertTrue(vessel.insert(new ItemStack(Items.COBBLESTONE), 8 * 64) == 8 * 64, "Eight stacks of cobblestone fill eight slots");
        helper.assertTrue(vessel.insert(new ItemStack(Items.DIRT), 100) == 100, "The vessel takes 100 dirt");
        helper.assertTrue(first.count(new ItemStack(Items.DIRT)) == 64 && second.count(new ItemStack(Items.DIRT)) == 36,
                "The dirt fills the last slot of the first slate and spills one partial stack into the second, got "
                        + first.count(new ItemStack(Items.DIRT)) + " and " + second.count(new ItemStack(Items.DIRT)));
        helper.assertTrue(first.partialCount(new ItemStack(Items.DIRT)) == 0 && second.partialCount(new ItemStack(Items.DIRT)) == 36,
                "There is only one partial dirt stack in the whole wall");
        helper.assertTrue(vessel.extract(new ItemStack(Items.DIRT), 10) == 10 && vessel.count(new ItemStack(Items.DIRT)) == 90,
                "An extract takes from the partial stack first");
        helper.assertTrue(second.count(new ItemStack(Items.DIRT)) == 26 && first.count(new ItemStack(Items.DIRT)) == 64,
                "The partial stack in the second slate shrinks");
        helper.succeed();
    }

    public static void twoWallsKeepTheirContentsAndVesselsSeparate(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        BlockPos second = WALL.east(4);
        ArchiveTestSupport.placeWall(helper, WALL);
        ArchiveTestSupport.placeWall(helper, second);
        ServerLevel level = helper.getLevel();
        ArchiveWall firstWall = ArchiveWalls.formedWall(level, helper.absolutePos(WALL)).orElseThrow();
        ArchiveWall secondWall = ArchiveWalls.formedWall(level, helper.absolutePos(second)).orElseThrow();
        helper.assertTrue(!firstWall.index().equals(secondWall.index()) && ArchiveWalls.availability(level, firstWall) == ArchiveWalls.Availability.VALID
                        && ArchiveWalls.availability(level, secondWall) == ArchiveWalls.Availability.VALID,
                "Two separate 2x2 walls form and are both valid");
        helper.assertTrue(ArchiveWalls.freeSlates(level, firstWall).size() == 3 && ArchiveWalls.freeSlates(level, secondWall).size() == 3,
                "Each wall has its own three free slates");
        ArchiveSlateBlockEntity firstSlate = (ArchiveSlateBlockEntity) level.getBlockEntity(firstWall.slatePositions().getFirst());
        firstSlate.insert(new ItemStack(Items.DIRT), 5);
        UUID owner = UUID.randomUUID();
        firstSlate.setOwner(Optional.of(owner));
        helper.assertTrue(ArchiveWalls.vesselOf(level, firstWall, owner).orElseThrow().count(new ItemStack(Items.DIRT)) == 5,
                "The first wall's vessel holds its slate's dirt");
        helper.assertTrue(ArchiveWalls.vesselOf(level, secondWall, owner).isEmpty(),
                "The second wall does not include the first wall's owned slate");
        ArchiveSlateBlockEntity secondSlate = (ArchiveSlateBlockEntity) level.getBlockEntity(secondWall.slatePositions().getFirst());
        helper.assertTrue(secondSlate.count(new ItemStack(Items.DIRT)) == 0, "The second wall's slates stay untouched");
        helper.succeed();
    }

    public static void breakingAnUnusedSlateDropsOnlyItself(GameTestHelper helper) {
        archiveWith(helper, Items.DIRT, 0);
        ArchiveSlateBlockEntity bottomRight = slate(helper, WALL.east());
        bottomRight.insert(new ItemStack(Items.STONE), 5);
        ServerPlayer player = survivalPlayer(helper);
        player.gameMode.destroyBlock(helper.absolutePos(WALL.above()));
        AABB area = new AABB(helper.absolutePos(WALL)).inflate(3);
        helper.assertTrue(countDrops(helper, area, Items.STONE) == 0, "The empty slate drops no stone");
        helper.assertTrue(countDrops(helper, area, ItemRegistry.ARCHIVE_SLATE.get()) == 1, "The broken slate drops itself once");
        helper.assertTrue(bottomRight.count(new ItemStack(Items.STONE)) == 5, "The other slate keeps its five stone");
        helper.assertTrue(!ArchiveTestSupport.isFormed(helper, WALL.east()), "The remaining blocks are no longer a formed wall");
        helper.succeed();
    }

    public static void breakingTheIndexUnformsTheWallAndKeepsSlateContents(GameTestHelper helper) {
        ArchiveSlateBlockEntity slate = archiveWith(helper, Items.DIRT, 7);
        ServerPlayer player = survivalPlayer(helper);
        BlockPos index = helper.absolutePos(WALL);
        player.gameMode.destroyBlock(index);
        helper.assertTrue(!ArchiveTestSupport.isIndex(helper, WALL), "The index is gone");
        helper.assertTrue(!ArchiveTestSupport.isFormed(helper, WALL.east()) && !ArchiveTestSupport.isFormed(helper, WALL.above()),
                "The slates are no longer part of a formed wall");
        helper.assertTrue(slate.count(new ItemStack(Items.DIRT)) == 7, "The slate keeps its seven dirt for the returning production");
        AABB area = new AABB(index).inflate(3);
        helper.assertTrue(countDrops(helper, area, Items.DIRT) == 0, "Breaking the index alone drops no slate contents");
        helper.assertTrue(countDrops(helper, area, ItemRegistry.ARCHIVE_INDEX.get()) == 1, "The broken index drops itself once");
        helper.succeed();
    }

    public static void tallWallTopRowIsAccessedFromAFrontFloorSpot(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ArchiveTestSupport.placeWall(helper, WALL, Direction.SOUTH, 2, 4, 0, 0);
        ArchiveTestSupport.floorWall(helper, WALL, Direction.SOUTH, 2);
        ServerLevel level = helper.getLevel();
        ArchiveWall wall = ArchiveWalls.formedWall(level, helper.absolutePos(WALL)).orElseThrow();
        helper.assertTrue(wall.height() == 4, "The wall is four blocks tall");
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, new BlockPos(0, 2, 0), List.of(), ProductionStartGameTests.chestTablet(helper));
        List<BlockPos> spots = ArchiveAccess.standableSpots(level, golem, wall);
        BlockPos front = helper.absolutePos(WALL.south());
        helper.assertTrue(spots.contains(front), "The floor spot in front of the bottom row is a standable access spot, spots " + spots);
        List<BlockPos> column = ArchiveAccess.archiveColumnInFront(level, front);
        helper.assertTrue(column.contains(helper.absolutePos(WALL.above(3))),
                "The column in front of the floor spot reaches the top row four blocks high, column " + column);
        helper.assertTrue(column.size() == 4, "The bottom column has all four wall blocks, column " + column);
        helper.succeed();
    }

    public static void severalGolemsTakeDifferentFrontSpots(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ArchiveTestSupport.placeWall(helper, WALL, Direction.SOUTH, 3, 2, 0, 0);
        ArchiveTestSupport.floorWall(helper, WALL, Direction.SOUTH, 3);
        ServerLevel level = helper.getLevel();
        ArchiveWall wall = ArchiveWalls.formedWall(level, helper.absolutePos(WALL)).orElseThrow();
        GolemEntity first = CraftingGameTests.craftingGolem(helper, new BlockPos(0, 2, 0), List.of(), ProductionStartGameTests.chestTablet(helper));
        GolemEntity second = CraftingGameTests.craftingGolem(helper, new BlockPos(0, 2, 2), List.of(), ProductionStartGameTests.chestTablet(helper));
        List<BlockPos> spots = ArchiveAccess.standableSpots(level, first, wall);
        helper.assertTrue(spots.size() == 3, "A three wide wall has three standable front floor spots, got " + spots);
        BlockPos taken = spots.getFirst();
        helper.assertTrue(WorkReservations.tryReserve(level, taken, first.getUUID(), 100), "The first golem reserves a front spot");
        BlockPos next = ArchiveAccess.spot(level, second, wall).orElseThrow();
        helper.assertTrue(!next.equals(taken) && spots.contains(next),
                "The second golem takes another front spot instead of crowding the reserved one, got " + next);
        helper.succeed();
    }

    public static void blockedFrontLeavesNoAccessSpot(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ArchiveTestSupport.placeWall(helper, WALL);
        ArchiveTestSupport.floorWall(helper, WALL, Direction.SOUTH, 2);
        ServerLevel level = helper.getLevel();
        ArchiveWall wall = ArchiveWalls.formedWall(level, helper.absolutePos(WALL)).orElseThrow();
        for (BlockPos block : wall.allBlocks()) {
            helper.setBlock(block.relative(Direction.SOUTH).subtract(helper.absolutePos(BlockPos.ZERO)), Blocks.STONE);
        }
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, new BlockPos(0, 2, 0), List.of(), ProductionStartGameTests.chestTablet(helper));
        helper.assertTrue(ArchiveAccess.standableSpots(level, golem, wall).isEmpty(),
                "A wall whose front is blocked leaves no standable access spot");
        helper.succeed();
    }

    /**
     * A real 2x2 wall across a chunk boundary: removing a loaded block while the other column is unloaded remembers the wall, the loaded
     * chunk's next load reconciles it without loading chunks, and refilling the hole reclaims the wall both while loaded and across a reload.
     */
    public static void wallAcrossUnloadedChunkReconcilesOnLoadAndRefill(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ArchiveTestSupport.FarWall far = ArchiveTestSupport.allocateFarWall();
        far.forceLoad(level, true);
        int[] phase = {0};
        helper.onEachTick(() -> {
            switch (phase[0]) {
                case 0 -> {
                    if (!far.loaded(level)) {
                        return;
                    }
                    ArchiveTestSupport.placeFarWall(level, far);
                    helper.assertTrue(ArchiveWalls.formedWall(level, far.index).isPresent(), "The far 2x2 wall forms across the loaded chunks");
                    far.forceOtherColumn(level, false);
                    phase[0] = 1;
                }
                case 1 -> {
                    if (!far.otherColumnGone(level)) {
                        return;
                    }
                    level.getChunkAt(far.loadedSlate()).setBlockState(far.loadedSlate(), Blocks.AIR.defaultBlockState(), 1);
                    helper.assertTrue(!far.otherColumnLoaded(level), "Removing a loaded block does not load the unloaded chunk");
                    far.forceOtherColumn(level, true);
                    phase[0] = 2;
                }
                case 2 -> {
                    if (!far.loaded(level) || ArchiveWalls.formedWall(level, far.index).isPresent()) {
                        return;
                    }
                    for (BlockPos pos : List.of(far.index, far.otherSlate(), far.otherSlate().above())) {
                        BlockState state = level.getBlockState(pos);
                        helper.assertTrue(!(state.getBlock() instanceof ArchiveBlock) || !state.getValue(ArchiveBlock.FORMED),
                                "The old wall's remaining blocks are unformed after the hole, at " + pos);
                    }
                    level.getChunkAt(far.loadedSlate()).setBlockState(far.loadedSlate(), ArchiveTestSupport.slateState(Direction.SOUTH), 1);
                    ArchiveWall reformed = ArchiveWalls.formedWall(level, far.index).orElse(null);
                    helper.assertTrue(reformed != null && reformed.shape().equals(new ArchiveWallShape(2, 2, 0, 0)),
                            "Refilling the hole forms the 2x2 wall again, got " + reformed);
                    far.forceOtherColumn(level, false);
                    phase[0] = 3;
                }
                case 3 -> {
                    if (!far.otherColumnGone(level)) {
                        return;
                    }
                    level.getChunkAt(far.loadedSlate()).setBlockState(far.loadedSlate(), Blocks.AIR.defaultBlockState(), 1);
                    level.getChunkAt(far.loadedSlate()).setBlockState(far.loadedSlate(), ArchiveTestSupport.slateState(Direction.SOUTH), 1);
                    helper.assertTrue(!far.otherColumnLoaded(level), "Refilling in the loaded chunk does not load the unloaded chunk");
                    far.forceOtherColumn(level, true);
                    phase[0] = 4;
                }
                case 4 -> {
                    if (!far.loaded(level)) {
                        return;
                    }
                    ArchiveWall repaired = ArchiveWalls.formedWall(level, far.index).orElse(null);
                    helper.assertTrue(repaired != null && repaired.shape().equals(new ArchiveWallShape(2, 2, 0, 0)),
                            "The wall refilled while the other column was unloaded is repaired when that chunk loads, got " + repaired);
                    for (BlockPos pos : repaired.allBlocks()) {
                        BlockState state = level.getBlockState(pos);
                        helper.assertTrue(state.getBlock() instanceof ArchiveBlock && state.getValue(ArchiveBlock.FORMED),
                                "Every block of the repaired wall is formed, at " + pos);
                    }
                    far.release(level);
                    phase[0] = 5;
                    helper.succeed();
                }
            }
        });
    }

    /**
     * Owners released while a slate is unloaded leave the index active until that slate loads; loading it must reconcile the active state,
     * not leave the index lit with no owner.
     */
    public static void indexActiveClearsWhenUnloadedSlateLoads(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ArchiveTestSupport.FarWall far = ArchiveTestSupport.allocateFarWall();
        far.forceLoad(level, true);
        int[] phase = {0};
        helper.onEachTick(() -> {
            switch (phase[0]) {
                case 0 -> {
                    if (!far.loaded(level)) {
                        return;
                    }
                    ArchiveTestSupport.placeFarWall(level, far);
                    far.forceOtherColumn(level, false);
                    phase[0] = 1;
                }
                case 1 -> {
                    if (!far.otherColumnGone(level)) {
                        return;
                    }
                    ArchiveSlateBlockEntity loadedSlate = (ArchiveSlateBlockEntity) level.getBlockEntity(far.loadedSlate());
                    helper.assertTrue(loadedSlate != null, "The loaded column's slate is there");
                    loadedSlate.setOwner(Optional.of(UUID.randomUUID()));
                    helper.assertTrue(level.getBlockState(far.index).getValue(ArchiveIndexBlock.ACTIVE),
                            "An owned slate activates the index");
                    loadedSlate.setOwner(Optional.empty());
                    helper.assertTrue(level.getBlockState(far.index).getValue(ArchiveIndexBlock.ACTIVE),
                            "The index keeps its active state while the other slate is unloaded");
                    far.forceOtherColumn(level, true);
                    phase[0] = 2;
                }
                case 2 -> {
                    if (!far.loaded(level)) {
                        return;
                    }
                    helper.assertTrue(!level.getBlockState(far.index).getValue(ArchiveIndexBlock.ACTIVE),
                            "Loading the last slate clears the index active state after the owners were released");
                    far.release(level);
                    phase[0] = 3;
                    helper.succeed();
                }
            }
        });
    }

    /**
     * HUD and stylus judge a stale broken formed wall by its real blocks, reporting the rectangle reason and refusing to link it instead of
     * treating the stale wall as fine.
     */
    public static void stylusAndHudReportBrokenWallReason(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        BlockPos boardPos = new BlockPos(4, 2, 0);
        WorkshopLinkGameTests.placeBoard(helper, boardPos);
        BlockPos index = new BlockPos(2, 2, 2);
        ArchiveTestSupport.placeWall(helper, index);
        GolemEntity golem = WorkshopLinkGameTests.golem(helper, new BlockPos(0, 2, 0));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(boardPos);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        BlockPos brokenAbs = helper.absolutePos(index.above());
        BlockPos otherAbs = helper.absolutePos(index.above().east());
        // Remove a slate without callbacks, as a stale wall left behind by an interrupted removal would be
        LevelChunk chunk = level.getChunkAt(brokenAbs);
        chunk.setBlockState(brokenAbs, Blocks.AIR.defaultBlockState(), 0);
        ArchiveWall stale = ArchiveWalls.formedWall(level, otherAbs).orElse(null);
        helper.assertTrue(stale != null && ArchiveWalls.availability(level, stale) == ArchiveWalls.Availability.BROKEN,
                "The wall is stale and broken, got " + stale);
        Optional<WorkshopInfo> info = WorkshopInfoBuilder.of(level, otherAbs, Vec3.atCenterOf(otherAbs));
        helper.assertTrue(info.isPresent() && info.get() instanceof WorkshopInfo.Archive archive && !archive.formed()
                        && archive.reason() == ArchiveStructure.Reason.NEEDS_RECTANGLE,
                "The HUD reports the broken wall as needing a rectangle, got " + info);
        WorkshopBoards.PartResult result = WorkshopBoards.togglePart(player, level, board, otherAbs, golem);
        helper.assertTrue(result == WorkshopBoards.PartResult.ARCHIVE_NEEDS_RECTANGLE,
                "The stylus refuses the broken wall with the rectangle reason, got " + result);
        helper.assertTrue(WorkshopBoards.at(level, board).orElseThrow().parts().stream().noneMatch(part -> part.kind() == PartKind.ARCHIVE),
                "The broken wall is not linked");
        helper.succeed();
    }

    /**
     * A chest, a work mat or a machine standing against the wall occupies the front cell and is not an archive access spot; the wall does not
     * take the cell over.
     */
    public static void occupiedFrontCellsAreNotAccessSpots(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ArchiveTestSupport.placeWall(helper, WALL);
        ServerLevel level = helper.getLevel();
        ArchiveWall wall = ArchiveWalls.formedWall(level, helper.absolutePos(WALL)).orElseThrow();
        BlockPos chestFront = WALL.south();
        BlockPos matFront = WALL.east().south();
        BlockPos machineFront = WALL.east().above().south();
        helper.setBlock(chestFront, Blocks.CHEST);
        helper.setBlock(matFront, BlockRegistry.WORK_MAT.get());
        helper.setBlock(machineFront, Blocks.FURNACE);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, new BlockPos(0, 2, 0), List.of(), ProductionStartGameTests.chestTablet(helper));

        helper.assertTrue(!ArchiveAccess.isAccessSpot(level, helper.absolutePos(chestFront)),
                "A chest in front of the wall is not an archive access spot");
        helper.assertTrue(!ArchiveAccess.isAccessSpot(level, helper.absolutePos(matFront)),
                "A work mat in front of the wall is not an archive access spot");
        helper.assertTrue(!ArchiveAccess.isAccessSpot(level, helper.absolutePos(machineFront)),
                "A furnace in front of the wall is not an archive access spot");
        helper.assertTrue(!ArchiveAccess.standableSpots(level, golem, wall).contains(helper.absolutePos(matFront)),
                "A work mat in front of the wall is not a standable archive spot");
        helper.succeed();
    }

    static ServerPlayer survivalPlayer(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return player;
    }

    static int countDrops(GameTestHelper helper, AABB area, Item item) {
        int total = 0;
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, area)) {
            if (entity.getItem().is(item)) {
                total += entity.getItem().getCount();
            }
        }
        return total;
    }
}
