// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlock;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlockEntity;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelSide;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Gametests of the libation channel: channels connect sideways and carry their libation along the connected channels. Only an exit, a
 * channel with a receiver below it, drains out of the network, straight down into the receiver.
 * <p>
 * The layout is a row of channels along x at y 4 and z 8, fed by a vessel tap above the first channel. The tap is on the north side of a
 * storage jar at y 5, facing north, and it is placed last, as a neighbour update would close its unpowered valve.
 */
public class ChannelGameTests {

    private static final int ROW_Y = 4;
    private static final int ROW_Z = 8;

    /**
     * The tap above the first channel of the row at x 0, and the storage jar it drains, on the north side of the tap's host.
     */
    private static final BlockPos TAP = new BlockPos(0, 5, 8);
    private static final BlockPos HOST = new BlockPos(0, 5, 9);
    private static final BlockPos FIRST = new BlockPos(0, 4, 8);
    /**
     * The far end of the row, an exit with a storage jar below it.
     */
    private static final BlockPos FAR_END = new BlockPos(15, 4, 8);
    private static final BlockPos FAR_JAR = new BlockPos(15, 3, 8);
    /**
     * A single channel for the tests that do not need the row.
     */
    private static final BlockPos CHANNEL = new BlockPos(5, 4, 8);
    private static final BlockPos NEIGHBOUR = new BlockPos(6, 4, 8);
    private static final BlockPos PLACED = new BlockPos(7, 4, 8);

    private static final Chain SILT_ASH = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1));
    private static final Chain SILT = Chain.of(new Link(PrincipleRegistry.SILT, 1));

    /**
     * The host holds 2000 mB of Silt A- Ash. The tap feeds the row of 16 channels at 2.5 mB per tick. The row primes by diffusion, so the
     * test samples after 550 ticks, and over the 200 ticks after that the far exit takes 500 mB, Ka 1000. The test asks for 90% of that.
     */
    public static void channelLineCarriesToFarExit(GameTestHelper helper) {
        LibationContainer host = placeJar(helper, HOST);
        host.libationTank().fill(Libation.ofVolume(SILT_ASH, 2000), false);
        placeJar(helper, FAR_JAR);
        placeRow(helper, 0, 15);
        placeTap(helper);

        int[] atPriming = {0};
        helper.runAfterDelay(550, () -> atPriming[0] = container(helper, FAR_JAR).libationTank().libation().ka());
        helper.runAfterDelay(750, () -> {
            int delivered = container(helper, FAR_JAR).libationTank().libation().ka() - atPriming[0];
            helper.assertTrue(delivered >= 900, "The far exit should take 2.5 mB per tick over 200 ticks, Ka 1000, got Ka " + delivered);
            helper.succeed();
        });
    }

    /**
     * The row turns a corner: a leg of channels goes north from the end of the first leg, and its exit is the last channel. The host
     * empties into the corner, and the exit takes all of it. Nothing is left on the slope towards the exit.
     */
    public static void channelCornerCarriesToExit(GameTestHelper helper) {
        LibationContainer host = placeJar(helper, HOST);
        host.libationTank().fill(Libation.ofVolume(SILT_ASH, 300), false);
        BlockPos exit = new BlockPos(8, 4, 3);
        LibationContainer jar = placeJar(helper, exit.below());
        List<BlockPos> corner = new ArrayList<>();
        for (int x = 0; x <= 8; x++) {
            corner.add(new BlockPos(x, ROW_Y, ROW_Z));
        }
        for (int z = 7; z >= 3; z--) {
            corner.add(new BlockPos(8, ROW_Y, z));
        }
        for (BlockPos pos : corner) {
            placeChannel(helper, pos);
        }
        placeTap(helper);

        helper.runAfterDelay(900, () -> {
            expectKa(helper, host.libationTank().libation(), null, 0, "the host should be drained");
            expectKa(helper, jar.libationTank().libation(), SILT_ASH, 600, "the exit at the end of the corner should take all of it");
            for (BlockPos pos : corner) {
                expectKa(helper, container(helper, pos).libationTank().libation(), null, 0, "no channel of the corner should keep libation, at " + pos);
            }
            helper.succeed();
        });
    }

    /**
     * The row ends at a junction, and two exits hang off it: one at the end of the row, one on the north leg. Both take libation, and
     * neither takes much less than half of what arrives.
     */
    public static void channelJunctionSplitsToTwoExits(GameTestHelper helper) {
        LibationContainer host = placeJar(helper, HOST);
        host.libationTank().fill(Libation.ofVolume(SILT_ASH, 1000), false);
        LibationContainer east = placeJar(helper, new BlockPos(9, 3, 8));
        LibationContainer north = placeJar(helper, new BlockPos(8, 3, 7));
        placeRow(helper, 0, 9);
        placeChannel(helper, new BlockPos(8, ROW_Y, 7));
        placeTap(helper);

        helper.runAfterDelay(700, () -> {
            int eastKa = east.libationTank().libation().ka();
            int northKa = north.libationTank().libation().ka();
            int total = eastKa + northKa;
            helper.assertTrue(total >= 800, "The two exits should take at least 400 mB, got Ka " + total);
            helper.assertTrue(4 * Math.min(eastKa, northKa) >= total, "Neither exit should take less than a quarter, got Ka " + eastKa + " and " + northKa);
            helper.succeed();
        });
    }

    /**
     * The player seals the east side of the third channel: the libation stops at the seal. The exit at the far end stays empty, and both
     * sides of the seal read sealed.
     */
    public static void channelSealedSideStopsFlow(GameTestHelper helper) {
        LibationContainer host = placeJar(helper, HOST);
        host.libationTank().fill(Libation.ofVolume(SILT_ASH, 300), false);
        LibationContainer far = placeJar(helper, new BlockPos(7, 3, 8));
        placeRow(helper, 0, 7);
        placeTap(helper);
        Player player = helper.makeMockServerPlayerInLevel();
        helper.runAfterDelay(2, () -> {
            sneakUse(helper, player, new BlockPos(3, ROW_Y, ROW_Z), Direction.EAST);
        });

        helper.runAfterDelay(400, () -> {
            expectKa(helper, far.libationTank().libation(), null, 0, "the exit beyond the seal should stay empty");
            helper.assertTrue(helper.getBlockState(new BlockPos(3, ROW_Y, ROW_Z)).getValue(ChannelBlock.EAST) == ChannelSide.SEALED,
                    "The sealed side should read sealed");
            helper.assertTrue(helper.getBlockState(new BlockPos(4, ROW_Y, ROW_Z)).getValue(ChannelBlock.WEST) == ChannelSide.SEALED,
                    "The side of the neighbour should read sealed too");
            helper.succeed();
        });
    }

    /**
     * Two channels next to each other, one holding Silt A- Ash, the other Silt. Neither is an exit, so nothing moves, and each keeps its
     * own chain.
     */
    public static void channelDifferentChainsDoNotMix(GameTestHelper helper) {
        ChannelBlockEntity first = placeChannelWith(helper, CHANNEL, SILT_ASH, 40);
        ChannelBlockEntity second = placeChannelWith(helper, NEIGHBOUR, SILT, 40);

        helper.runAfterDelay(200, () -> {
            expectKa(helper, first.libationTank().libation(), SILT_ASH, 80, "the first channel should keep its Silt A- Ash");
            expectKa(helper, second.libationTank().libation(), SILT, 40, "the second channel should keep its Silt");
            helper.succeed();
        });
    }

    /**
     * A channel is an exit while a receiver is below it. Placing the storage jar under it makes it an exit, and removing the jar takes
     * that away again, both within a few ticks.
     */
    public static void channelExitFollowsBlockBelow(GameTestHelper helper) {
        placeChannel(helper, CHANNEL);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(!exit(helper, CHANNEL), "A channel with nothing below it should not be an exit");
            placeJar(helper, CHANNEL.below());
        });
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(exit(helper, CHANNEL), "A channel with a jar below it should be an exit");
            helper.setBlock(CHANNEL.below(), Blocks.AIR);
        });
        helper.runAfterDelay(9, () -> {
            helper.assertTrue(!exit(helper, CHANNEL), "A channel should stop being an exit when the block below is removed");
            helper.succeed();
        });
    }

    /**
     * A channel placed from the item connects to a channel beside it, on both sides.
     */
    public static void channelPlacedByItemConnectsSideways(GameTestHelper helper) {
        Player player = helper.makeMockServerPlayerInLevel();
        InteractionResult first = placeChannelItem(helper, player, CHANNEL);
        helper.assertTrue(first.consumesAction() && helper.getBlockState(CHANNEL).is(BlockRegistry.LIBATION_CHANNEL.get()),
                "The first channel should place, got " + first);
        InteractionResult second = placeChannelItem(helper, player, NEIGHBOUR);
        helper.assertTrue(second.consumesAction() && helper.getBlockState(NEIGHBOUR).is(BlockRegistry.LIBATION_CHANNEL.get()),
                "The second channel should place, got " + second);

        helper.runAfterDelay(3, () -> {
            helper.assertTrue(helper.getBlockState(CHANNEL).getValue(ChannelBlock.EAST) == ChannelSide.CONNECTED,
                    "The first channel should connect east to the second");
            helper.assertTrue(helper.getBlockState(NEIGHBOUR).getValue(ChannelBlock.WEST) == ChannelSide.CONNECTED,
                    "The second channel should connect west to the first");
            helper.succeed();
        });
    }

    /**
     * A sealed side is closed by its clay plug: the point in the plug, on the east side, is inside the collision shape only once the side is
     * sealed. The open arm leaves that point free.
     */
    public static void channelSealedSideHasPlug(GameTestHelper helper) {
        placeChannel(helper, CHANNEL);
        placeChannel(helper, NEIGHBOUR);
        Player player = helper.makeMockServerPlayerInLevel();
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(!plugSolid(helper, CHANNEL), "A connected side should leave the plug space free");
            helper.assertTrue(sneakUse(helper, player, CHANNEL, Direction.EAST) == InteractionResult.SUCCESS, "Sneak-use should seal the side");
        });
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(plugSolid(helper, CHANNEL), "A sealed side should be closed by its plug");
            helper.succeed();
        });
    }

    /**
     * Whether the point of the east plug, in the cell of the channel, lies inside the collision shape of the channel.
     */
    private static boolean plugSolid(GameTestHelper helper, BlockPos pos) {
        // The boxes of the shape are in the cell's own coordinates, from 0 to 1
        BlockPos absolute = helper.absolutePos(pos);
        return helper.getBlockState(pos).getShape(helper.getLevel(), absolute).toAabbs().stream().anyMatch(box -> box.contains(0.94, 0.3, 0.5));
    }

    /**
     * Two pairs of channels side by side, the row at z 8 and the row at z 9, with the seam between the rows sealed on both pairs. A run of
     * two pairs keeps the visible seal.
     */
    public static void channelTwoPairSealedRunKeepsSeal(GameTestHelper helper) {
        placeParallelRows(helper, 2, 3);
        Player player = helper.makeMockServerPlayerInLevel();
        helper.runAfterDelay(3, () -> {
            sealSeam(helper, player, 2);
            sealSeam(helper, player, 3);
        });
        helper.runAfterDelay(20, () -> {
            expectSeam(helper, 2, ChannelSide.SEALED, "A run of two pairs should keep the seal");
            expectSeam(helper, 3, ChannelSide.SEALED, "A run of two pairs should keep the seal");
            helper.succeed();
        });
    }

    /**
     * Three pairs of channels with the seam sealed on each. The run of three pairs is drawn as parting walls on all three pairs.
     */
    public static void channelThreePairSealedRunBecomesParted(GameTestHelper helper) {
        placeParallelRows(helper, 2, 4);
        Player player = helper.makeMockServerPlayerInLevel();
        helper.runAfterDelay(3, () -> sealRun(helper, player, 2, 4));
        helper.runAfterDelay(20, () -> {
            expectSeam(helper, 2, ChannelSide.PARTED, "A run of three pairs should part at the first pair");
            expectSeam(helper, 3, ChannelSide.PARTED, "A run of three pairs should part at the middle pair");
            expectSeam(helper, 4, ChannelSide.PARTED, "A run of three pairs should part at the last pair");
            helper.succeed();
        });
    }

    /**
     * Five pairs sealed, all parted. The player opens the middle pair: the two runs left are two pairs each, and they keep the seal. Sealing
     * the middle pair again parts the whole run.
     */
    public static void channelPartedRunRevertsWhenMiddlePairOpens(GameTestHelper helper) {
        placeParallelRows(helper, 2, 6);
        Player player = helper.makeMockServerPlayerInLevel();
        helper.runAfterDelay(3, () -> sealRun(helper, player, 2, 6));
        helper.runAfterDelay(20, () -> {
            expectSeam(helper, 2, ChannelSide.PARTED, "A run of five pairs should be parted at the first pair");
            expectSeam(helper, 4, ChannelSide.PARTED, "A run of five pairs should be parted at the middle pair");
            helper.assertTrue(sneakUse(helper, player, rowA(4), Direction.SOUTH) == InteractionResult.SUCCESS,
                    "Sneak-use on a parted side should open it");
        });
        helper.runAfterDelay(40, () -> {
            expectSeam(helper, 4, ChannelSide.CONNECTED, "The opened middle pair should be connected");
            expectSeam(helper, 2, ChannelSide.SEALED, "The pairs left of the opened pair should keep the seal");
            expectSeam(helper, 3, ChannelSide.SEALED, "The pairs left of the opened pair should keep the seal");
            expectSeam(helper, 5, ChannelSide.SEALED, "The pairs right of the opened pair should keep the seal");
            expectSeam(helper, 6, ChannelSide.SEALED, "The pairs right of the opened pair should keep the seal");
            helper.assertTrue(sneakUse(helper, player, rowA(4), Direction.SOUTH) == InteractionResult.SUCCESS,
                    "Sneak-use on a connected side should seal it again");
        });
        helper.runAfterDelay(60, () -> {
            expectSeam(helper, 2, ChannelSide.PARTED, "Sealing the middle pair again should part the run at the first pair");
            expectSeam(helper, 6, ChannelSide.PARTED, "Sealing the middle pair again should part the run at the last pair");
            helper.succeed();
        });
    }

    /**
     * Three pairs parted. The player opens the last pair: the two pairs left are a run of two, and they keep the visible seal.
     */
    public static void channelPartedRunRevertsWhenEndPairOpens(GameTestHelper helper) {
        placeParallelRows(helper, 2, 4);
        Player player = helper.makeMockServerPlayerInLevel();
        helper.runAfterDelay(3, () -> sealRun(helper, player, 2, 4));
        helper.runAfterDelay(20, () -> {
            expectSeam(helper, 2, ChannelSide.PARTED, "A run of three pairs should be parted");
            helper.assertTrue(sneakUse(helper, player, rowA(4), Direction.SOUTH) == InteractionResult.SUCCESS,
                    "Sneak-use on a parted side should open it");
        });
        helper.runAfterDelay(40, () -> {
            expectSeam(helper, 4, ChannelSide.CONNECTED, "The opened pair should be connected");
            expectSeam(helper, 2, ChannelSide.SEALED, "The two pairs left should keep the visible seal");
            expectSeam(helper, 3, ChannelSide.SEALED, "The two pairs left should keep the visible seal");
            helper.succeed();
        });
    }

    /**
     * Three pairs parted, with libation poured into the row at z 8 on the middle pair. The parted seams hold the libation on its own row:
     * the row at z 9 stays empty.
     */
    public static void channelPartedSideStopsFlow(GameTestHelper helper) {
        placeParallelRows(helper, 2, 4);
        Player player = helper.makeMockServerPlayerInLevel();
        helper.runAfterDelay(3, () -> sealRun(helper, player, 2, 4));
        helper.runAfterDelay(20, () -> {
            expectSeam(helper, 3, ChannelSide.PARTED, "A run of three pairs should be parted before the flow");
            channelAt(helper, rowA(3)).libationTank().fill(Libation.ofVolume(SILT_ASH, 300), false);
        });
        helper.runAfterDelay(220, () -> {
            helper.assertTrue(!channelAt(helper, rowA(3)).libationTank().libation().isEmpty(), "The libation should stay on the row it was poured into");
            expectKa(helper, channelAt(helper, rowB(2)).libationTank().libation(), null, 0, "The parted side should not pass libation at pair 2");
            expectKa(helper, channelAt(helper, rowB(3)).libationTank().libation(), null, 0, "The parted side should not pass libation at pair 3");
            expectKa(helper, channelAt(helper, rowB(4)).libationTank().libation(), null, 0, "The parted side should not pass libation at pair 4");
            helper.succeed();
        });
    }

    /**
     * Places the two rows of channel pairs from x {@code fromX} to {@code toX}: the row at z 8 and the row at z 9, one pair per x. Each row
     * is connected along x, so a seam between them is part of a run of pairs.
     */
    private static void placeParallelRows(GameTestHelper helper, int fromX, int toX) {
        for (int x = fromX; x <= toX; x++) {
            placeChannel(helper, rowA(x));
            placeChannel(helper, rowB(x));
        }
    }

    /**
     * Seals the seam of every pair from x {@code fromX} to {@code toX}, one sneak-use on the row at z 8 for each.
     */
    private static void sealRun(GameTestHelper helper, Player player, int fromX, int toX) {
        for (int x = fromX; x <= toX; x++) {
            sealSeam(helper, player, x);
        }
    }

    private static void sealSeam(GameTestHelper helper, Player player, int x) {
        helper.assertTrue(sneakUse(helper, player, rowA(x), Direction.SOUTH) == InteractionResult.SUCCESS,
                "Sneak-use should seal the seam of pair " + x);
    }

    /**
     * Checks the sides of the seam of the pair at x: the south side of the row at z 8 and the north side of the row at z 9, both.
     */
    private static void expectSeam(GameTestHelper helper, int x, ChannelSide expected, String what) {
        ChannelSide rowASide = helper.getBlockState(rowA(x)).getValue(ChannelBlock.SOUTH);
        ChannelSide rowBSide = helper.getBlockState(rowB(x)).getValue(ChannelBlock.NORTH);
        helper.assertTrue(rowASide == expected && rowBSide == expected,
                what + ", but the seam at x " + x + " reads " + rowASide + " and " + rowBSide + ", expected " + expected);
    }

    private static BlockPos rowA(int x) {
        return new BlockPos(x, ROW_Y, ROW_Z);
    }

    private static BlockPos rowB(int x) {
        return new BlockPos(x, ROW_Y, ROW_Z + 1);
    }

    private static ChannelBlockEntity channelAt(GameTestHelper helper, BlockPos pos) {
        return (ChannelBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    /**
     * A channel set to its default state, with nothing below it, has no exit right away, so it is not drawn with a drain for a frame.
     */
    public static void channelDefaultStateIsSettled(GameTestHelper helper) {
        helper.setBlock(CHANNEL, BlockRegistry.LIBATION_CHANNEL.get().defaultBlockState());
        helper.assertTrue(!helper.getBlockState(CHANNEL).getValue(ChannelBlock.EXIT), "A channel with nothing below should not be an exit at once");
        helper.succeed();
    }

    /**
     * Sneak-use with an empty hand on a connected side seals it, and on both channels at once. Sneaking again reconnects it. A side that is
     * not connected to a channel does nothing.
     */
    public static void channelSneakUseTogglesSide(GameTestHelper helper) {
        placeChannel(helper, CHANNEL);
        placeChannel(helper, NEIGHBOUR);
        Player player = helper.makeMockServerPlayerInLevel();

        helper.runAfterDelay(3, () -> {
            helper.assertTrue(sneakUse(helper, player, CHANNEL, Direction.EAST) == InteractionResult.SUCCESS,
                    "Sneak-use on a connected side should seal it");
            helper.assertTrue(helper.getBlockState(CHANNEL).getValue(ChannelBlock.EAST) == ChannelSide.SEALED
                    && helper.getBlockState(NEIGHBOUR).getValue(ChannelBlock.WEST) == ChannelSide.SEALED, "Both sides should be sealed");
        });
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(helper.getBlockState(CHANNEL).getValue(ChannelBlock.EAST) == ChannelSide.SEALED, "The seal should hold over ticks");
            helper.assertTrue(sneakUse(helper, player, CHANNEL, Direction.EAST) == InteractionResult.SUCCESS,
                    "Sneak-use on a sealed side should reconnect it");
            helper.assertTrue(helper.getBlockState(CHANNEL).getValue(ChannelBlock.EAST) == ChannelSide.CONNECTED
                    && helper.getBlockState(NEIGHBOUR).getValue(ChannelBlock.WEST) == ChannelSide.CONNECTED, "Both sides should be connected");
        });
        helper.runAfterDelay(9, () -> {
            helper.assertTrue(sneakUse(helper, player, CHANNEL, Direction.NORTH) == InteractionResult.PASS,
                    "Sneak-use on a side with no channel should do nothing");
            helper.succeed();
        });
    }

    /**
     * The tap above the first channel drains into it, and the channel is an exit: its storage jar below takes everything, straight down.
     */
    public static void channelTapFeedsExitStraightDown(GameTestHelper helper) {
        LibationContainer host = placeJar(helper, HOST);
        host.libationTank().fill(Libation.ofVolume(SILT_ASH, 100), false);
        LibationContainer below = placeJar(helper, FIRST.below());
        placeChannel(helper, FIRST);
        placeTap(helper);

        helper.runAfterDelay(200, () -> {
            expectKa(helper, host.libationTank().libation(), null, 0, "the host should be drained");
            expectKa(helper, container(helper, FIRST).libationTank().libation(), null, 0, "the exit should pass everything down");
            expectKa(helper, below.libationTank().libation(), SILT_ASH, 200, "the storage jar below the exit");
            helper.succeed();
        });
    }

    /**
     * The storage jar below the channel refuses the chain it does not hold: it holds Silt, the channel carries Silt A- Ash. The channel
     * keeps the whole 100 mB, and the storage jar keeps its Silt.
     */
    public static void channelHoldsWhenReceiverRefuses(GameTestHelper helper) {
        LibationContainer receiver = placeJar(helper, CHANNEL.below());
        receiver.libationTank().fill(Libation.ofVolume(SILT, 100), false);
        ChannelBlockEntity channel = filledChannel(helper);

        helper.runAfterDelay(200, () -> {
            expectKa(helper, channel.libationTank().libation(), SILT_ASH, 200, "the exit should hold what the receiver refuses");
            expectKa(helper, receiver.libationTank().libation(), SILT, 100, "the receiver should keep its Silt");
            helper.succeed();
        });
    }

    /**
     * A channel that holds Silt refuses the Silt A- Ash of the tap: the host keeps it, and the channel keeps its Silt.
     */
    public static void channelRefusesOtherChainAndHolds(GameTestHelper helper) {
        LibationContainer host = placeJar(helper, HOST);
        host.libationTank().fill(Libation.ofVolume(SILT_ASH, 100), false);
        ChannelBlockEntity first = placeChannelWith(helper, FIRST, SILT, 100);
        placeTap(helper);

        helper.runAfterDelay(200, () -> {
            expectKa(helper, host.libationTank().libation(), SILT_ASH, 200, "the host should keep the Silt A- Ash the channel refuses");
            expectKa(helper, first.libationTank().libation(), SILT, 100, "the channel should keep its Silt");
            helper.succeed();
        });
    }

    /**
     * An empty clay phial used on a channel does nothing, in either click: the channel keeps its libation and the phial stays empty.
     */
    public static void channelIgnoresEmptyClayPhial(GameTestHelper helper) {
        ChannelBlockEntity channel = filledChannel(helper);
        Libation before = channel.getLibation();
        Player player = helper.makeMockServerPlayerInLevel();
        ItemStack phial = new ItemStack(ItemRegistry.CLAY_PHIAL.get());

        InteractionResult normal = useHandTool(helper, player, phial, CHANNEL, false);
        InteractionResult sneak = useHandTool(helper, player, phial, CHANNEL, true);
        helper.assertTrue(normal == InteractionResult.PASS && sneak == InteractionResult.PASS,
                "A phial should pass a channel by, got " + normal + " and " + sneak);
        helper.assertTrue(channel.getLibation().equals(before), "The channel should keep its libation, holds " + channel.getLibation());
        helper.assertTrue(phial.isEmpty() || phial.get(DataComponentRegistry.STORED_LIBATION.get()) == null,
                "The phial should stay empty");
        helper.succeed();
    }

    /**
     * A filled clay phial used on a channel does nothing, pouring or topping up: the channel keeps its libation and the phial keeps its own.
     */
    public static void channelIgnoresFilledClayPhial(GameTestHelper helper) {
        ChannelBlockEntity channel = filledChannel(helper);
        Libation before = channel.getLibation();
        Player player = helper.makeMockServerPlayerInLevel();
        Libation phialContents = Libation.ofVolume(SILT, 50);
        ItemStack phial = new ItemStack(ItemRegistry.CLAY_PHIAL.get());
        phial.set(DataComponentRegistry.STORED_LIBATION.get(), phialContents);

        InteractionResult normal = useHandTool(helper, player, phial, CHANNEL, false);
        InteractionResult sneak = useHandTool(helper, player, phial, CHANNEL, true);
        helper.assertTrue(normal == InteractionResult.PASS && sneak == InteractionResult.PASS,
                "A phial should pass a channel by, got " + normal + " and " + sneak);
        helper.assertTrue(channel.getLibation().equals(before), "The channel should keep its libation, holds " + channel.getLibation());
        helper.assertTrue(phialContents.equals(phial.get(DataComponentRegistry.STORED_LIBATION.get())),
                "The phial should keep its libation, holds " + phial.get(DataComponentRegistry.STORED_LIBATION.get()));
        helper.succeed();
    }

    /**
     * The natron sponge used on a channel does nothing: the channel keeps its libation, and the sponge is not used.
     */
    public static void channelIgnoresNatronSponge(GameTestHelper helper) {
        ChannelBlockEntity channel = filledChannel(helper);
        Libation before = channel.getLibation();
        Player player = helper.makeMockServerPlayerInLevel();
        ItemStack sponge = new ItemStack(ItemRegistry.NATRON_SPONGE.get());

        InteractionResult normal = useHandTool(helper, player, sponge, CHANNEL, false);
        InteractionResult sneak = useHandTool(helper, player, sponge, CHANNEL, true);
        helper.assertTrue(normal == InteractionResult.PASS && sneak == InteractionResult.PASS,
                "A sponge should pass a channel by, got " + normal + " and " + sneak);
        helper.assertTrue(channel.getLibation().equals(before), "The sponge should not empty the channel, holds " + channel.getLibation());
        helper.succeed();
    }

    /**
     * The contents of a channel survive saving and loading: the update tag that the clients get, read back into a fresh block entity,
     * holds the same chain and Ka.
     */
    public static void channelSaveRoundTripKeepsContents(GameTestHelper helper) {
        ChannelBlockEntity channel = filledChannel(helper);
        Libation before = channel.getLibation();
        HolderLookup.Provider registries = helper.getLevel().registryAccess();

        CompoundTag tag = channel.getUpdateTag(registries);
        ChannelBlockEntity loaded = new ChannelBlockEntity(channel.getBlockPos(), channel.getBlockState());
        loaded.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));

        helper.assertTrue(loaded.getLibation().equals(before) && loaded.getLibation().ka() == before.ka(),
                "The saved channel should load Ka " + before.ka() + " of " + before.chain().text().getString() + ", got " + loaded.getLibation());
        helper.succeed();
    }

    /**
     * An exit that has flowed keeps the chain it drained across a save, and is empty after it. The chain is what the drip is coloured from.
     */
    public static void channelKeepsDrainColourAcrossSave(GameTestHelper helper) {
        ChannelBlockEntity channel = filledChannel(helper);
        placeJar(helper, CHANNEL.below());

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(channel.getLibation().isEmpty(), "The exit should have flowed on, holds " + channel.getLibation());
            // Compare by the text of the chain: holders loaded from a save are not the same objects as the ones that flowed.
            String drained = channel.getDrainChain().text().getString();
            helper.assertTrue(drained.equals(SILT_ASH.text().getString()), "The channel should remember the chain it drained, was " + drained);

            HolderLookup.Provider registries = helper.getLevel().registryAccess();
            ChannelBlockEntity loaded = new ChannelBlockEntity(channel.getBlockPos(), channel.getBlockState());
            loaded.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, channel.getUpdateTag(registries)));
            helper.assertTrue(loaded.getDrainChain().text().getString().equals(drained), "The drained chain should survive a save, got " + loaded.getDrainChain().text().getString());
            helper.assertTrue(loaded.getLibation().isEmpty(), "An empty channel should load empty, got " + loaded.getLibation());
            helper.succeed();
        });
    }

    /**
     * A broken channel keeps its contents in its item, and placing the item again restores them.
     */
    public static void channelBreakKeepsContents(GameTestHelper helper) {
        ChannelBlockEntity channel = filledChannel(helper);
        Libation before = channel.getLibation();
        DataComponentMap components = channel.collectComponents();
        ItemStack item = new ItemStack(ItemRegistry.LIBATION_CHANNEL.get());
        item.applyComponents(components);

        helper.setBlock(CHANNEL, Blocks.AIR);
        helper.setBlock(PLACED, BlockRegistry.LIBATION_CHANNEL.get().defaultBlockState());
        ChannelBlockEntity placed = (ChannelBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(PLACED));
        placed.applyComponentsFromItemStack(item);

        helper.assertTrue(placed.getLibation().equals(before), "The placed channel should hold the broken channel's libation, holds " + placed.getLibation());
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(placed.getLibation().equals(before), "The placed channel should keep its libation, holds " + placed.getLibation());
            helper.succeed();
        });
    }

    /**
     * A channel at {@link #CHANNEL}, holding 100 mB of Silt A- Ash, with nothing below it that takes libation.
     */
    private static ChannelBlockEntity filledChannel(GameTestHelper helper) {
        return placeChannelWith(helper, CHANNEL, SILT_ASH, 100);
    }

    private static ChannelBlockEntity placeChannelWith(GameTestHelper helper, BlockPos pos, Chain chain, int volume) {
        placeChannel(helper, pos);
        ChannelBlockEntity channel = (ChannelBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        channel.libationTank().fill(Libation.ofVolume(chain, volume), false);
        return channel;
    }

    /**
     * Uses the hand tool in the main hand on the block at pos, as a click on its top face would, normally or sneaking.
     */
    private static InteractionResult useHandTool(GameTestHelper helper, Player player, ItemStack stack, BlockPos pos, boolean sneaking) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setShiftKeyDown(sneaking);
        BlockPos clicked = helper.absolutePos(pos);
        return stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false)));
    }

    /**
     * Sneak-uses the block at pos with an empty hand, on the half of its top face that lies towards the side. The block gets the use
     * the way a click does.
     */
    private static InteractionResult sneakUse(GameTestHelper helper, Player player, BlockPos pos, Direction side) {
        BlockPos absolute = helper.absolutePos(pos);
        Vec3 at = Vec3.atCenterOf(absolute).add(side.getStepX() * 0.4, 0.5, side.getStepZ() * 0.4);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        BlockHitResult hit = new BlockHitResult(at, Direction.UP, absolute, false);
        return helper.getLevel().getBlockState(absolute).useWithoutItem(helper.getLevel(), player, hit);
    }

    /**
     * Places a channel item on the top of a stone block below pos, as a click does.
     */
    private static InteractionResult placeChannelItem(GameTestHelper helper, Player player, BlockPos pos) {
        helper.setBlock(pos.below(), Blocks.STONE);
        BlockPos clicked = helper.absolutePos(pos.below());
        ItemStack stack = new ItemStack(ItemRegistry.LIBATION_CHANNEL.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(clicked).add(0.0, 0.5, 0.0), Direction.UP, clicked, false)));
    }

    private static LibationContainer placeJar(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        return container(helper, pos);
    }

    private static void placeChannel(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegistry.LIBATION_CHANNEL.get().defaultBlockState());
    }

    /**
     * Places the channels of the row from x {@code fromX} to {@code toX}, at the row's y and z.
     */
    private static void placeRow(GameTestHelper helper, int fromX, int toX) {
        for (int x = fromX; x <= toX; x++) {
            placeChannel(helper, new BlockPos(x, ROW_Y, ROW_Z));
        }
    }

    /**
     * The vessel tap above the first channel of the row, facing north onto its host, open. Placed last, after the row and the jars.
     */
    private static void placeTap(GameTestHelper helper) {
        BlockState tap = BlockRegistry.VESSEL_TAP.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(BlockStateProperties.OPEN, true);
        helper.setBlock(TAP, tap);
    }

    /**
     * @return true if the channel at pos is an exit, read from its state.
     */
    private static boolean exit(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(ChannelBlock.EXIT);
    }

    private static LibationContainer container(GameTestHelper helper, BlockPos pos) {
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof LibationContainer,
                "A libation container should be at " + pos);
        return (LibationContainer) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    /**
     * Checks the contents of a container. An empty expectation (null chain) checks that the container is empty.
     */
    private static void expectKa(GameTestHelper helper, Libation actual, Chain chain, int ka, String what) {
        if (chain == null) {
            helper.assertTrue(actual.isEmpty(), what + ", but it holds " + actual);
            return;
        }
        helper.assertTrue(actual.chain().equals(chain) && actual.ka() == ka,
                what + ": expected Ka " + ka + " of " + chain.text().getString() + " but was Ka " + actual.ka() + " of " + actual.chain().text().getString());
    }
}
