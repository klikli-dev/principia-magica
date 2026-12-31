// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveIndexBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWall;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWallShape;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Shared helpers of the archive tests: placing a formed wall at relative positions and reading its slates.
 */
public final class ArchiveTestSupport {

    private ArchiveTestSupport() {
    }

    /**
     * Places a completely filled formed wall whose index is at {@code index}, facing {@code facing}, with the given shape. Blocks are
     * placed as slates and then the index last, so formation happens when the last block is placed.
     */
    public static ArchiveWall placeWall(GameTestHelper helper, BlockPos index, Direction facing, int width, int height, int indexX, int indexY) {
        ArchiveWallShape shape = new ArchiveWallShape(width, height, indexX, indexY);
        ArchiveWall wall = new ArchiveWall(index, facing, shape);
        for (BlockPos pos : wall.allBlocks()) {
            if (!pos.equals(index)) {
                helper.setBlock(pos, slateState(facing));
            }
        }
        helper.setBlock(index, indexState(facing));
        return wall;
    }

    /**
     * Places a 2x2 wall with its index at the bottom-left block (the given position), facing south.
     */
    public static ArchiveWall placeWall(GameTestHelper helper, BlockPos index) {
        return placeWall(helper, index, Direction.SOUTH, 2, 2, 0, 0);
    }

    /**
     * Places stone under the wall's bottom row and one block in front of it so golems have a floor to stand on.
     */
    public static void floorWall(GameTestHelper helper, BlockPos index, Direction facing, int width) {
        ArchiveWall wall = wallAt(index, facing, 2, 2, 0, 0);
        for (int x = 0; x < width; x++) {
            BlockPos bottom = wall.posAt(x, 0);
            helper.setBlock(bottom.below(), Blocks.STONE);
            helper.setBlock(bottom.relative(facing).below(), Blocks.STONE);
        }
    }

    /**
     * A wall value for position calculations without placing blocks.
     */
    public static ArchiveWall wallAt(BlockPos index, Direction facing, int width, int height, int indexX, int indexY) {
        return new ArchiveWall(index, facing, new ArchiveWallShape(width, height, indexX, indexY));
    }

    public static BlockState slateState(Direction facing) {
        return BlockRegistry.ARCHIVE_SLATE.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
    }

    public static BlockState indexState(Direction facing) {
        return BlockRegistry.ARCHIVE_INDEX.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
    }

    /**
     * @return the first slate of a 2x2 wall with index at the bottom-left facing south: the top-left slate
     */
    public static ArchiveSlateBlockEntity firstSlate(GameTestHelper helper, BlockPos index) {
        return slateAt(helper, index.above());
    }

    public static ArchiveSlateBlockEntity slateAt(GameTestHelper helper, BlockPos rel) {
        return (ArchiveSlateBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(rel));
    }

    public static ArchiveBlock blockAt(GameTestHelper helper, BlockPos rel) {
        return (ArchiveBlock) helper.getLevel().getBlockState(helper.absolutePos(rel)).getBlock();
    }

    /**
     * @return whether the block at the relative position is a formed archive block
     */
    public static boolean isFormed(GameTestHelper helper, BlockPos rel) {
        BlockState state = helper.getLevel().getBlockState(helper.absolutePos(rel));
        return state.getBlock() instanceof ArchiveBlock && state.getValue(ArchiveBlock.FORMED);
    }

    /**
     * @return the index block state at the relative position, asserting it is an archive index
     */
    public static boolean isIndex(GameTestHelper helper, BlockPos rel) {
        return helper.getLevel().getBlockState(helper.absolutePos(rel)).getBlock() instanceof ArchiveIndexBlock;
    }

    public static boolean isSlate(GameTestHelper helper, BlockPos rel) {
        return helper.getLevel().getBlockState(helper.absolutePos(rel)).getBlock() instanceof ArchiveSlateBlock;
    }

    private static final AtomicInteger FAR_CHUNKS = new AtomicInteger();

    /**
     * A real 2x2 wall across a chunk boundary far from the test structure: the index and its column lie in chunk (chunkX, chunkZ), the
     * right column lies in chunk (chunkX + 1, chunkZ). Force-loading both chunks builds it, releasing the second unloads its column.
     */
    public static final class FarWall {
        public final BlockPos index;
        public final int chunkX;
        public final int chunkZ;

        FarWall(BlockPos index, int chunkX, int chunkZ) {
            this.index = index;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
        }

        public BlockPos loadedSlate() {
            return this.index.above();
        }

        public BlockPos otherSlate() {
            return this.index.east();
        }

        public void forceLoad(ServerLevel level, boolean otherColumn) {
            retain(level, this.chunkX, this.chunkZ);
            if (otherColumn) {
                retain(level, this.chunkX + 1, this.chunkZ);
            }
        }

        public void forceOtherColumn(ServerLevel level, boolean loaded) {
            if (loaded) {
                retain(level, this.chunkX + 1, this.chunkZ);
            } else {
                releaseTicket(level, this.chunkX + 1, this.chunkZ);
            }
        }

        public void release(ServerLevel level) {
            releaseTicket(level, this.chunkX, this.chunkZ);
            releaseTicket(level, this.chunkX + 1, this.chunkZ);
        }

        /**
         * Keeps a chunk at FULL level only: unlike a forced chunk it does not keep its neighbours loaded, so the chunk of the other wall
         * column can unload while this one stays loaded.
         */
        private static void retain(ServerLevel level, int chunkX, int chunkZ) {
            ChunkPos pos = new ChunkPos(chunkX, chunkZ);
            level.getChunkSource().addTicketWithRadius(TicketType.PLAYER_LOADING, pos, 0);
            level.getChunk(chunkX, chunkZ, ChunkStatus.FULL, true);
        }

        private static void releaseTicket(ServerLevel level, int chunkX, int chunkZ) {
            level.getChunkSource().removeTicketWithRadius(TicketType.PLAYER_LOADING, new ChunkPos(chunkX, chunkZ), 0);
        }

        public boolean loaded(Level level) {
            return level.isLoaded(this.index) && level.isLoaded(this.index.above())
                    && level.isLoaded(this.index.east()) && level.isLoaded(this.index.east().above());
        }

        public boolean otherColumnLoaded(Level level) {
            return level.isLoaded(this.index.east()) && level.isLoaded(this.index.east().above());
        }

        /**
         * @return whether the other column's chunk is no longer full and accessible, so promoting it again must reconcile the wall
         */
        public boolean otherColumnGone(ServerLevel level) {
            return !this.otherColumnLoaded(level) && level.getChunkSource().getChunkNow(this.chunkX + 1, this.chunkZ) == null;
        }
    }

    public static FarWall allocateFarWall() {
        int id = FAR_CHUNKS.getAndIncrement();
        int chunkX = 500000 + id * 8;
        int chunkZ = 500000;
        return new FarWall(new BlockPos(chunkX * 16 + 15, 100, chunkZ * 16 + 8), chunkX, chunkZ);
    }

    /**
     * Places the far wall across the two loaded chunks, with the index at its bottom left facing south.
     */
    public static ArchiveWall placeFarWall(Level level, FarWall far) {
        ArchiveWall wall = wallAt(far.index, Direction.SOUTH, 2, 2, 0, 0);
        for (BlockPos pos : wall.allBlocks()) {
            if (!pos.equals(far.index)) {
                level.setBlock(pos, slateState(Direction.SOUTH), 3);
            }
        }
        level.setBlock(far.index, indexState(Direction.SOUTH), 3);
        return wall;
    }
}
