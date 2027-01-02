// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * General safety net for player interactions on a warded block. While a player interacts with a warded block, any
 * block change to a warded position is refused in {@code LevelChunk.setBlockState}. The interaction phase refuses
 * changes of the block type (so normal same-block use such as doors, buttons, levers and machines still works); an
 * item use phase refuses every change of a warded block and restores the used item stack if the item tried to change
 * the block anyway (a modded tool that calls setBlock directly).
 */
public final class WardedBlockGuard {

    public enum Mode {
        INTERACTION,
        ITEM_USE,
        AREA_GROWTH
    }

    private static final class Frame {
        final Level level;
        final @Nullable Player player;
        final @Nullable BlockPos clickedPos;
        final Direction face;
        final @Nullable Vec3 hitLocation;
        final Mode mode;
        final @Nullable ItemStack trackedStack;
        final @Nullable ItemStack snapshot;
        final @Nullable ItemStack invocationStack;
        final @Nullable ItemStack invocationSnapshot;
        boolean triggered;

        Frame(Level level, @Nullable Player player, @Nullable BlockPos clickedPos, Direction face,
              @Nullable Vec3 hitLocation, Mode mode, @Nullable ItemStack trackedStack, @Nullable ItemStack snapshot,
              @Nullable ItemStack invocationStack, @Nullable ItemStack invocationSnapshot) {
            this.level = level;
            this.player = player;
            this.clickedPos = clickedPos == null ? null : clickedPos.immutable();
            this.face = face;
            this.hitLocation = hitLocation;
            this.mode = mode;
            this.trackedStack = trackedStack;
            this.snapshot = snapshot;
            this.invocationStack = invocationStack;
            this.invocationSnapshot = invocationSnapshot;
        }
    }

    private static final ThreadLocal<Deque<Frame>> FRAMES = ThreadLocal.withInitial(ArrayDeque::new);

    private WardedBlockGuard() {
    }

    public static void pushInteraction(Level level, @Nullable Player player, BlockHitResult hit) {
        if (player == null || !WardedBlocksData.isWarded(level, hit.getBlockPos())) {
            return;
        }
        FRAMES.get().push(new Frame(level, player, hit.getBlockPos(), hit.getDirection(), hit.getLocation(),
                Mode.INTERACTION, null, null, null, null));
    }

    public static void popInteraction(Level level) {
        Deque<Frame> frames = FRAMES.get();
        Frame frame = frames.peek();
        if (frame != null && frame.level == level && frame.mode == Mode.INTERACTION) {
            frames.pop();
        }
    }

    public static void pushItemUse(UseOnContext context, ItemStack invocationStack) {
        Player player = context.getPlayer();
        if (player == null) {
            return;
        }
        Level level = context.getLevel();
        if (!WardedBlocksData.isWarded(level, context.getClickedPos())) {
            return;
        }
        ItemStack tracked = context.getItemInHand();
        ItemStack trackedSnapshot = tracked.isEmpty() ? null : tracked.copy();
        boolean sameStack = invocationStack == tracked;
        ItemStack selfSnapshot = sameStack ? null : invocationStack.copy();
        FRAMES.get().push(new Frame(level, player, context.getClickedPos(), context.getClickedFace(),
                context.getClickLocation(), Mode.ITEM_USE, tracked, trackedSnapshot,
                sameStack ? null : invocationStack, selfSnapshot));
    }

    public static void pushDispense(Level level, BlockPos targetPos, Direction hitFace, ItemStack dispensedStack) {
        ItemStack snapshot = dispensedStack.isEmpty() ? null : dispensedStack.copy();
        FRAMES.get().push(new Frame(level, null, targetPos, hitFace, WardedBlocksData.faceCenter(targetPos, hitFace),
                Mode.ITEM_USE, dispensedStack, snapshot, null, null));
    }

    public static void popDispense(Level level) {
        popItemUse(level);
    }

    /**
     * Pushes a guard frame that rejects changes to any warded position while leaving unwarded neighbours free to
     * change (for example during area bone meal, moss spread or sponge absorption). No-op when the level has no wards.
     */
    public static void pushAreaGrowth(Level level) {
        if (!(level instanceof ServerLevel serverLevel) || !WardedBlocksData.hasWards(serverLevel)) {
            return;
        }
        FRAMES.get().push(new Frame(level, null, null, Direction.UP, null, Mode.AREA_GROWTH,
                null, null, null, null));
    }

    public static void popAreaGrowth(Level level) {
        Deque<Frame> frames = FRAMES.get();
        Frame frame = frames.peek();
        if (frame != null && frame.level == level && frame.mode == Mode.AREA_GROWTH) {
            frames.pop();
        }
    }

    /**
     * Pops the item use frame and restores the item stacks if the item tried to change a warded block.
     *
     * @return {@code true} when the interaction was refused and should fail
     */
    public static boolean popItemUse(Level level) {
        Deque<Frame> frames = FRAMES.get();
        Frame frame = frames.peek();
        if (frame == null || frame.level != level || frame.mode != Mode.ITEM_USE) {
            return false;
        }
        frames.pop();
        if (!frame.triggered) {
            return false;
        }
        restore(frame.trackedStack, frame.snapshot);
        restore(frame.invocationStack, frame.invocationSnapshot);
        return true;
    }

    private static void restore(@Nullable ItemStack stack, @Nullable ItemStack snapshot) {
        if (stack == null || snapshot == null) {
            return;
        }
        stack.setCount(snapshot.getCount());
        stack.applyComponents(snapshot.getComponents());
    }

    /**
     * @return whether the block change is allowed by the active guard frame
     */
    public static boolean allowSetBlock(Level level, BlockPos pos, BlockState oldState, BlockState newState) {
        Deque<Frame> frames = FRAMES.get();
        if (frames.isEmpty()) {
            return true;
        }
        Frame frame = frames.peek();
        if (frame.level != level || oldState == newState || !WardedBlocksData.isWarded(level, pos)) {
            return true;
        }
        boolean refuse = frame.mode == Mode.ITEM_USE
                || frame.mode == Mode.AREA_GROWTH
                || oldState.getBlock() != newState.getBlock()
                || newState.isAir()
                || newState.liquid();
        if (!refuse) {
            return true;
        }
        frame.triggered = true;
        boolean isClicked = frame.clickedPos != null && pos.equals(frame.clickedPos);
        Direction face = isClicked ? frame.face : Direction.UP;
        Vec3 hitPoint = isClicked && frame.hitLocation != null
                ? frame.hitLocation
                : WardedBlocksData.faceCenter(pos, face);
        WardedBlockInteractions.showBlocked(level, pos, face, hitPoint, frame.player);
        return false;
    }
}
