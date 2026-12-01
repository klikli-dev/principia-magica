// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlockEntity;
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
    /**
     * A spot for a channel placed from a broken channel's item.
     */
    private static final BlockPos PLACED = new BlockPos(6, 3, 3);
    /**
     * Placement layout of the placement tests: the upstream channel, the one in front of it, the staircase step below the front, and a
     * parallel channel beside the upstream one.
     */
    private static final BlockPos UPSTREAM = new BlockPos(3, 3, 3);
    private static final BlockPos DOWNSTREAM = new BlockPos(4, 3, 3);
    private static final BlockPos STAIR_NEXT = new BlockPos(4, 2, 3);
    private static final BlockPos SIDE = new BlockPos(3, 3, 4);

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
        Libation phialContents = Libation.ofVolume(Chain.of(new Link(PrincipleRegistry.SILT, 1)), 50);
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
     * A channel that has flowed keeps its drain colour across a save, and is empty after it. The colour is what the drip shows.
     */
    public static void channelKeepsDrainColourAcrossSave(GameTestHelper helper) {
        ChannelBlockEntity channel = filledChannel(helper);
        helper.setBlock(NEXT, BlockRegistry.STORAGE_JAR.get().defaultBlockState());

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(channel.getLibation().isEmpty(), "The channel should have flowed on, holds " + channel.getLibation());
            int colour = channel.getDrainColor();
            helper.assertTrue(colour == SILT_ASH.color(), "The channel should remember the colour it drained, was " + colour);

            HolderLookup.Provider registries = helper.getLevel().registryAccess();
            ChannelBlockEntity loaded = new ChannelBlockEntity(channel.getBlockPos(), channel.getBlockState());
            loaded.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, channel.getUpdateTag(registries)));
            helper.assertTrue(loaded.getDrainColor() == colour, "The drain colour should survive a save, got " + loaded.getDrainColor());
            helper.assertTrue(loaded.getLibation().isEmpty(), "An empty channel should load empty, got " + loaded.getLibation());
            helper.succeed();
        });
    }

    /**
     * A broken channel keeps its contents in its item, and placing the item again restores them. The placed channel does not flow them on
     * while there is nothing below it.
     */
    public static void channelBreakKeepsContents(GameTestHelper helper) {
        ChannelBlockEntity channel = filledChannel(helper);
        Libation before = channel.getLibation();
        DataComponentMap components = channel.collectComponents();
        ItemStack item = new ItemStack(ItemRegistry.LIBATION_CHANNEL.get());
        item.applyComponents(components);

        helper.setBlock(CHANNEL, Blocks.AIR);
        helper.setBlock(PLACED, BlockRegistry.LIBATION_CHANNEL.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        ChannelBlockEntity placed = (ChannelBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(PLACED));
        placed.applyComponentsFromItemStack(item);

        helper.assertTrue(placed.getLibation().equals(before), "The placed channel should hold the broken channel's libation, holds " + placed.getLibation());
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(placed.getLibation().equals(before), "The placed channel should keep its libation, holds " + placed.getLibation());
            helper.succeed();
        });
    }

    /**
     * A channel at {@link #CHANNEL} facing north, holding 100 mB of Silt A- Ash, with nothing below it that takes libation.
     */
    private static ChannelBlockEntity filledChannel(GameTestHelper helper) {
        helper.setBlock(NEXT, Blocks.AIR);
        placeChannel(helper, CHANNEL, Direction.NORTH);
        ChannelBlockEntity channel = (ChannelBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(CHANNEL));
        channel.libationTank().fill(Libation.ofVolume(SILT_ASH, 100), false);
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
     * Two channels in a row facing each other's back: the downstream channel placed later is refused, its spout would reach into the
     * upstream channel's cell and the models would overlap.
     */
    public static void channelRefusedBackToFrontWhenDownstreamPlacedLater(GameTestHelper helper) {
        Player player = helper.makeMockServerPlayerInLevel();
        InteractionResult upstream = placeChannelItem(helper, player, UPSTREAM, Direction.EAST);
        helper.assertTrue(upstream.consumesAction() && helper.getBlockState(UPSTREAM).is(BlockRegistry.LIBATION_CHANNEL.get()),
                "The upstream channel should place, got " + upstream);

        ItemStack stack = new ItemStack(ItemRegistry.LIBATION_CHANNEL.get());
        InteractionResult downstream = placeChannelItem(helper, player, DOWNSTREAM, Direction.EAST, stack);
        helper.assertTrue(!downstream.consumesAction() && helper.getBlockState(DOWNSTREAM).isAir(),
                "A channel whose back meets the upstream channel's spout should be refused, got " + downstream);
        helper.assertTrue(stack.getCount() == 1, "A refused channel should not use up the item, count " + stack.getCount());
        helper.succeed();
    }

    /**
     * The same overlap the other way round: the downstream channel is there first, and the upstream channel placed in front of its back is
     * refused.
     */
    public static void channelRefusedBackToFrontWhenUpstreamPlacedLater(GameTestHelper helper) {
        Player player = helper.makeMockServerPlayerInLevel();
        InteractionResult downstream = placeChannelItem(helper, player, DOWNSTREAM, Direction.EAST);
        helper.assertTrue(downstream.consumesAction() && helper.getBlockState(DOWNSTREAM).is(BlockRegistry.LIBATION_CHANNEL.get()),
                "The downstream channel should place, got " + downstream);

        ItemStack stack = new ItemStack(ItemRegistry.LIBATION_CHANNEL.get());
        InteractionResult upstream = placeChannelItem(helper, player, UPSTREAM, Direction.EAST, stack);
        helper.assertTrue(!upstream.consumesAction() && helper.getBlockState(UPSTREAM).isAir(),
                "A channel whose spout reaches the downstream channel should be refused, got " + upstream);
        helper.assertTrue(stack.getCount() == 1, "A refused channel should not use up the item, count " + stack.getCount());
        helper.succeed();
    }

    /**
     * Two channels facing each other: both spouts would reach into the other channel, so the second one placed is refused.
     */
    public static void channelRefusedHeadToHead(GameTestHelper helper) {
        Player player = helper.makeMockServerPlayerInLevel();
        InteractionResult first = placeChannelItem(helper, player, UPSTREAM, Direction.EAST);
        helper.assertTrue(first.consumesAction(), "The first channel should place, got " + first);

        ItemStack stack = new ItemStack(ItemRegistry.LIBATION_CHANNEL.get());
        InteractionResult facing = placeChannelItem(helper, player, DOWNSTREAM, Direction.WEST, stack);
        helper.assertTrue(!facing.consumesAction() && helper.getBlockState(DOWNSTREAM).isAir(),
                "A channel facing the first one head to head should be refused, got " + facing);
        helper.assertTrue(stack.getCount() == 1, "A refused channel should not use up the item, count " + stack.getCount());
        helper.succeed();
    }

    /**
     * The staircase is allowed: the next channel sits one forward and one down, so its spout lands in the channel below, not beside it.
     */
    public static void channelStaircaseAllowed(GameTestHelper helper) {
        Player player = helper.makeMockServerPlayerInLevel();
        InteractionResult upstream = placeChannelItem(helper, player, UPSTREAM, Direction.EAST);
        helper.assertTrue(upstream.consumesAction(), "The upstream channel should place, got " + upstream);
        helper.assertTrue(helper.getBlockState(UPSTREAM).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.EAST,
                "A channel should flow away from the player, facing " + helper.getBlockState(UPSTREAM).getValue(BlockStateProperties.HORIZONTAL_FACING));
        InteractionResult next = placeChannelItem(helper, player, STAIR_NEXT, Direction.EAST);
        helper.assertTrue(next.consumesAction() && helper.getBlockState(STAIR_NEXT).is(BlockRegistry.LIBATION_CHANNEL.get()),
                "The next channel one forward and down should place, got " + next);
        helper.succeed();
    }

    /**
     * Parallel channels side by side are allowed: neither spout reaches the other channel.
     */
    public static void channelSideBySideAllowed(GameTestHelper helper) {
        Player player = helper.makeMockServerPlayerInLevel();
        InteractionResult first = placeChannelItem(helper, player, UPSTREAM, Direction.EAST);
        helper.assertTrue(first.consumesAction(), "The first channel should place, got " + first);
        InteractionResult second = placeChannelItem(helper, player, SIDE, Direction.EAST);
        helper.assertTrue(second.consumesAction() && helper.getBlockState(SIDE).is(BlockRegistry.LIBATION_CHANNEL.get()),
                "A parallel channel beside the first should place, got " + second);
        helper.succeed();
    }

    /**
     * Places a channel item on the top of the block below pos, as a click does, with the player facing the flow direction.
     */
    private static InteractionResult placeChannelItem(GameTestHelper helper, Player player, BlockPos pos, Direction facing) {
        return placeChannelItem(helper, player, pos, facing, new ItemStack(ItemRegistry.LIBATION_CHANNEL.get()));
    }

    private static InteractionResult placeChannelItem(GameTestHelper helper, Player player, BlockPos pos, Direction facing, ItemStack stack) {
        helper.setBlock(pos.below(), Blocks.STONE);
        player.setYRot(facing.toYRot());
        BlockPos clicked = helper.absolutePos(pos.below());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(clicked).add(0.0, 0.5, 0.0), Direction.UP, clicked, false)));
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
