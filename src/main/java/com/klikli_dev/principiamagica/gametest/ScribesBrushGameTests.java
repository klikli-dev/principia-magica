// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.archaeology.brush.ScribesBrushItem;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BrushItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Gametests for the scribe's brush: it is a brush, it finishes a suspicious block in {@link ScribesBrushItem#TICKS_PER_BLOCK} ticks,
 * and it does not change how the vanilla brush's cooldown works.
 */
public class ScribesBrushGameTests {

    private static final BlockPos ORIGIN = new BlockPos(3, 2, 3);

    /**
     * Brushes on a suspicious block are dusted up to this state by the block, see the block's brush count.
     */
    private static final int DUSTED_AFTER_ONE_BRUSH = 1;
    private static final int DUSTED_AFTER_THREE_BRUSHES = 2;

    /**
     * Places suspicious sand on a stone floor. Suspicious sand is a falling block, so without the floor it falls away before it is brushed.
     */
    private static void placeSuspiciousSand(GameTestHelper helper) {
        helper.setBlock(ORIGIN.below(), Blocks.STONE);
        helper.setBlock(ORIGIN, Blocks.SUSPICIOUS_SAND);
    }

    public static void isABrush(GameTestHelper helper) {
        ItemStack brush = new ItemStack(ItemRegistry.SCRIBES_BRUSH.get());
        helper.assertTrue(brush.getItem() instanceof BrushItem, "The scribe's brush should be a BrushItem, so brush checks still apply to it");
        helper.assertTrue(brush.getMaxDamage() == ScribesBrushItem.DURABILITY, "The scribe's brush should have durability " + ScribesBrushItem.DURABILITY + ", got " + brush.getMaxDamage());
        helper.succeed();
    }

    public static void strokesFinishBlockInThirtyTicks(GameTestHelper helper) {
        placeSuspiciousSand(helper);
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(ORIGIN);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack brush = new ItemStack(ItemRegistry.SCRIBES_BRUSH.get());

        // One stroke every STROKE_INTERVAL_TICKS, as the item does while it is used.
        for (int stroke = 1; stroke <= ScribesBrushItem.STROKES_TO_COMPLETE; stroke++) {
            helper.runAfterDelay((long) ScribesBrushItem.STROKE_INTERVAL_TICKS * stroke,
                    () -> ScribesBrushItem.stroke(level, player, pos, Direction.UP, brush));
        }

        // Before the last stroke the block is still suspicious.
        helper.runAfterDelay(ScribesBrushItem.TICKS_PER_BLOCK - 1, () ->
                helper.assertTrue(helper.getBlockState(ORIGIN).is(Blocks.SUSPICIOUS_SAND),
                        "The block should still be suspicious one tick before the last stroke"));

        helper.runAfterDelay(ScribesBrushItem.TICKS_PER_BLOCK + 1, () -> {
            helper.assertTrue(helper.getBlockState(ORIGIN).is(Blocks.SAND),
                    "The block should be sand after " + ScribesBrushItem.STROKES_TO_COMPLETE + " strokes, got " + helper.getBlockState(ORIGIN));
            helper.succeed();
        });
    }

    public static void strokesIgnoreTheBlockCooldown(GameTestHelper helper) {
        placeSuspiciousSand(helper);
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(ORIGIN);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack brush = new ItemStack(ItemRegistry.SCRIBES_BRUSH.get());

        // Three strokes in the same tick: the block's cooldown would refuse the second and third brush.
        for (int i = 0; i < 3; i++) {
            ScribesBrushItem.stroke(level, player, pos, Direction.UP, brush);
        }

        int dusted = helper.getBlockState(ORIGIN).getValue(BlockStateProperties.DUSTED);
        helper.assertTrue(dusted == DUSTED_AFTER_THREE_BRUSHES,
                "Three strokes should count three brushes, so the block should be dusted to " + DUSTED_AFTER_THREE_BRUSHES + ", got " + dusted);
        helper.succeed();
    }

    public static void vanillaBrushKeepsItsCooldown(GameTestHelper helper) {
        placeSuspiciousSand(helper);
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(ORIGIN);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack vanilla = new ItemStack(Items.BRUSH);

        helper.assertTrue(level.getBlockEntity(pos) instanceof BrushableBlockEntity, "The suspicious sand should have a brushable block entity");
        BrushableBlockEntity brushable = (BrushableBlockEntity) level.getBlockEntity(pos);

        // The vanilla brush is refused by the cooldown in the same tick, so only the first brush counts.
        long gameTime = level.getGameTime();
        for (int i = 0; i < 3; i++) {
            brushable.brush(gameTime, level, player, Direction.UP, vanilla);
        }

        int dusted = helper.getBlockState(ORIGIN).getValue(BlockStateProperties.DUSTED);
        helper.assertTrue(dusted == DUSTED_AFTER_ONE_BRUSH,
                "Three vanilla brushes in one tick should count one brush, so the block should be dusted to " + DUSTED_AFTER_ONE_BRUSH + ", got " + dusted);
        helper.succeed();
    }

    /**
     * Drives the item's own use ticks, as the game does while the brush is held on the block, and checks that the block only
     * changes on the last tick of a block.
     */
    public static void useTicksFinishBlockInThirtyTicks(GameTestHelper helper) {
        placeSuspiciousSand(helper);
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(ORIGIN);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        // Stand above the block and look straight down at it. The hit test reads the view at the previous rotation too,
        // so both are set, as they are after a tick of looking down.
        player.setPos(pos.getX() + 0.5, pos.getY() + 2.0, pos.getZ() + 0.5);
        player.setXRot(90.0F);
        player.xRotO = 90.0F;

        ItemStack brush = new ItemStack(ItemRegistry.SCRIBES_BRUSH.get());
        ScribesBrushItem item = (ScribesBrushItem) brush.getItem();
        int useDuration = item.getUseDuration(brush, player);

        for (int elapsed = 1; elapsed <= ScribesBrushItem.TICKS_PER_BLOCK; elapsed++) {
            // The item computes the ticks elapsed as useDuration - ticksRemaining + 1.
            int ticksRemaining = useDuration - elapsed + 1;
            item.onUseTick(level, player, brush, ticksRemaining);
            if (elapsed < ScribesBrushItem.TICKS_PER_BLOCK) {
                helper.assertTrue(helper.getBlockState(ORIGIN).is(Blocks.SUSPICIOUS_SAND),
                        "The block should still be suspicious after " + elapsed + " ticks of use");
            }
        }

        helper.assertTrue(helper.getBlockState(ORIGIN).is(Blocks.SAND),
                "The block should be sand after " + ScribesBrushItem.TICKS_PER_BLOCK + " ticks of use, got " + helper.getBlockState(ORIGIN));
        helper.succeed();
    }

    public static void strokeOnBlockWithoutEntityDoesNothing(GameTestHelper helper) {
        helper.setBlock(ORIGIN, Blocks.STONE);
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(ORIGIN);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack brush = new ItemStack(ItemRegistry.SCRIBES_BRUSH.get());

        boolean finished = ScribesBrushItem.stroke(level, player, pos, Direction.UP, brush);
        helper.assertTrue(!finished, "A stroke on a block without a brushable entity should not finish anything");
        helper.assertTrue(helper.getBlockState(ORIGIN).is(Blocks.STONE), "A stroke should leave a block without a brushable entity alone");
        helper.succeed();
    }
}
