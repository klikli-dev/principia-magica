// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Gametests of the libation channel: it flows one block forward and one down into the block there, and holds what it cannot pass on.
 * <p>
 * The layout is a storage jar as the host, a vessel tap on its east side, and the channel below the tap, facing north. The tap is placed
 * last, as a neighbour update would close its unpowered valve.
 */
public class ChannelGameTests {

    private static final BlockPos HOST = new BlockPos(3, 4, 3);
    private static final BlockPos TAP = new BlockPos(4, 4, 3);
    private static final BlockPos CHANNEL = new BlockPos(4, 3, 3);
    /**
     * One block forward (north) and one down from the channel at {@link #CHANNEL}.
     */
    private static final BlockPos NEXT = new BlockPos(4, 2, 2);
    /**
     * One block forward and one down from {@link #NEXT}, for the chain of two channels.
     */
    private static final BlockPos FAR = new BlockPos(4, 1, 1);

    private static final Chain SILT_ASH = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1));

    /**
     * The host holds 100 mB of Silt A- Ash (Ka 200). The tap drains it into the channel, which flows it one forward and down into the
     * storage jar at {@link #NEXT}. Every Ka arrives there and nothing is left behind.
     */
    public static void channelDeliversOneForwardAndDown(GameTestHelper helper) {
        LibationContainer host = placeJar(helper, HOST);
        host.libationTank().fill(Libation.ofVolume(SILT_ASH, 100), false);
        placeJar(helper, NEXT);
        placeChannel(helper, CHANNEL, Direction.NORTH);
        placeTap(helper);

        helper.runAfterDelay(300, () -> {
            expectKa(helper, host.libationTank().libation(), null, 0, "the host should be drained");
            expectKa(helper, container(helper, CHANNEL).libationTank().libation(), null, 0, "the channel should pass everything on");
            expectKa(helper, container(helper, NEXT).libationTank().libation(), SILT_ASH, 200, "the storage jar one forward and down");
            helper.succeed();
        });
    }

    /**
     * Two channels form a descending staircase: the tap feeds the first, which feeds the second, which feeds the storage jar at
     * {@link #FAR}. The contents arrive exactly and both channels end empty.
     */
    public static void channelChainDescends(GameTestHelper helper) {
        LibationContainer host = placeJar(helper, HOST);
        host.libationTank().fill(Libation.ofVolume(SILT_ASH, 100), false);
        placeJar(helper, FAR);
        placeChannel(helper, NEXT, Direction.NORTH);
        placeChannel(helper, CHANNEL, Direction.NORTH);
        placeTap(helper);

        helper.runAfterDelay(400, () -> {
            expectKa(helper, host.libationTank().libation(), null, 0, "the host should be drained");
            expectKa(helper, container(helper, CHANNEL).libationTank().libation(), null, 0, "the first channel should pass everything on");
            expectKa(helper, container(helper, NEXT).libationTank().libation(), null, 0, "the second channel should pass everything on");
            expectKa(helper, container(helper, FAR).libationTank().libation(), SILT_ASH, 200, "the storage jar at the bottom of the staircase");
            helper.succeed();
        });
    }

    /**
     * The storage jar below refuses the chain it does not hold: it holds Silt, the channel carries Silt A- Ash. The channel keeps the
     * whole 100 mB, and the storage jar keeps its Silt.
     */
    public static void channelHoldsWhenReceiverRefuses(GameTestHelper helper) {
        LibationContainer host = placeJar(helper, HOST);
        host.libationTank().fill(Libation.ofVolume(SILT_ASH, 100), false);
        LibationContainer receiver = placeJar(helper, NEXT);
        receiver.libationTank().fill(Libation.ofVolume(Chain.of(new Link(PrincipleRegistry.SILT, 1)), 100), false);
        placeChannel(helper, CHANNEL, Direction.NORTH);
        placeTap(helper);

        helper.runAfterDelay(300, () -> {
            expectKa(helper, host.libationTank().libation(), null, 0, "the host should be drained into the channel");
            expectKa(helper, container(helper, CHANNEL).libationTank().libation(), SILT_ASH, 200, "the channel should hold what it cannot pass on");
            expectKa(helper, receiver.libationTank().libation(), Chain.of(new Link(PrincipleRegistry.SILT, 1)), 100, "the receiver should keep its Silt");
            helper.succeed();
        });
    }

    /**
     * A channel that holds Silt refuses the Silt A- Ash of the tap: the host keeps it. The channel's Silt cannot pass on either, the
     * receiver below holds Ash.
     */
    public static void channelRefusesOtherChainAndHolds(GameTestHelper helper) {
        LibationContainer host = placeJar(helper, HOST);
        host.libationTank().fill(Libation.ofVolume(SILT_ASH, 100), false);
        LibationContainer receiver = placeJar(helper, NEXT);
        receiver.libationTank().fill(Libation.ofVolume(Chain.of(new Link(PrincipleRegistry.ASH, 1)), 100), false);
        placeChannel(helper, CHANNEL, Direction.NORTH);
        container(helper, CHANNEL).libationTank().fill(Libation.ofVolume(Chain.of(new Link(PrincipleRegistry.SILT, 1)), 100), false);
        placeTap(helper);

        helper.runAfterDelay(200, () -> {
            expectKa(helper, host.libationTank().libation(), SILT_ASH, 200, "the host should keep the Silt A- Ash the channel refuses");
            expectKa(helper, container(helper, CHANNEL).libationTank().libation(), Chain.of(new Link(PrincipleRegistry.SILT, 1)), 100, "the channel should keep its Silt");
            expectKa(helper, receiver.libationTank().libation(), Chain.of(new Link(PrincipleRegistry.ASH, 1)), 100, "the receiver should keep its Ash");
            helper.succeed();
        });
    }

    private static LibationContainer placeJar(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        return container(helper, pos);
    }

    private static void placeChannel(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, BlockRegistry.LIBATION_CHANNEL.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
    }

    /**
     * The vessel tap on the east side of the host, open. Placed last, after the channel and the jars below it.
     */
    private static void placeTap(GameTestHelper helper) {
        BlockState tap = BlockRegistry.VESSEL_TAP.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST)
                .setValue(BlockStateProperties.OPEN, true);
        helper.setBlock(TAP, tap);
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
