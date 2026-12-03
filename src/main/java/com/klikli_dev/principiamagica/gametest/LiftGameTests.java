// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlockEntity;
import com.klikli_dev.principiamagica.content.libation.lift.FireLiftBlockEntity;
import com.klikli_dev.principiamagica.content.libation.lift.LiftStatus;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.libation.lift.FireRiserBlock;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Gametests of the Fire Lift and its riser column. The lift sits at x 2, z 2, facing north, so its inlet is on the east side at {@link #SOURCE},
 * and its risers stack above it at x 2, z 2. The outlets are channels beside the risers.
 */
public class LiftGameTests {

    private static final BlockPos LIFT = new BlockPos(2, 0, 2);
    /**
     * The channel on the east side of the lift, the inlet of the lift.
     */
    private static final BlockPos SOURCE = new BlockPos(3, 0, 2);

    private static final Chain SILT_ASH = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1));
    private static final Chain SILT = Chain.of(new Link(PrincipleRegistry.SILT, 1));

    /**
     * A channel on the east side of the lift feeds it with 100 mB of Silt A- Ash. The lift pumps it up to the riser at y 3, whose east side
     * is an outlet into a row of channels that ends in an exit. The exit's jar takes all 200 Ka.
     */
    public static void liftDeliversToDownstreamExit(GameTestHelper helper) {
        placeLift(helper);
        placeRisers(helper, 1, 3);
        placeChannelWith(helper, SOURCE, SILT_ASH, 100);
        insertFuel(helper, 8);
        for (int x = 3; x <= 7; x++) {
            placeChannel(helper, new BlockPos(x, 3, 2));
        }
        LibationContainer jar = placeJar(helper, new BlockPos(7, 2, 2));

        helper.runAfterDelay(450, () -> {
            expectKa(helper, jar.libationTank().libation(), SILT_ASH, 200, "the exit downstream of the riser should take all of it");
            expectKa(helper, lift(helper).libationTank().libation(), null, 0, "the lift should be empty");
            expectKa(helper, container(helper, SOURCE).libationTank().libation(), null, 0, "the inlet channel should be empty");
            helper.succeed();
        });
    }

    /**
     * Two outlets at different heights, on the east side of the riser at y 2 and of the riser at y 4. Each feeds an exit jar. The 100 mB
     * alternate between the outlets, so both jars take half of it.
     */
    public static void liftSplitsToOutletsAtDifferentHeights(GameTestHelper helper) {
        placeLift(helper);
        placeRisers(helper, 1, 4);
        placeChannelWith(helper, SOURCE, SILT_ASH, 100);
        insertFuel(helper, 8);
        placeChannel(helper, new BlockPos(3, 2, 2));
        LibationContainer low = placeJar(helper, new BlockPos(3, 1, 2));
        placeChannel(helper, new BlockPos(3, 4, 2));
        LibationContainer high = placeJar(helper, new BlockPos(3, 3, 2));

        helper.runAfterDelay(450, () -> {
            int total = low.libationTank().libation().ka() + high.libationTank().libation().ka();
            helper.assertTrue(total == 200, "All 100 mB should reach the two outlets, got Ka " + total);
            helper.assertTrue(low.libationTank().libation().ka() >= 80 && high.libationTank().libation().ka() >= 80,
                    "Both outlets should take about half, got Ka " + low.libationTank().libation().ka() + " and " + high.libationTank().libation().ka());
            helper.succeed();
        });
    }

    /**
     * The column serves eight risers, and no more. Nine risers are stacked: the outlet on the eighth is served, the one beside the ninth
     * is not and keeps its libation out.
     */
    public static void liftSkipsOutletsAboveEighthRiser(GameTestHelper helper) {
        placeLift(helper);
        placeRisers(helper, 1, 9);
        placeChannelWith(helper, SOURCE, SILT_ASH, 100);
        insertFuel(helper, 8);
        placeChannel(helper, new BlockPos(3, 8, 2));
        LibationContainer served = placeJar(helper, new BlockPos(3, 7, 2));
        placeChannel(helper, new BlockPos(1, 9, 2));
        LibationContainer unserved = placeJar(helper, new BlockPos(1, 8, 2));

        helper.runAfterDelay(450, () -> {
            expectKa(helper, served.libationTank().libation(), SILT_ASH, 200, "the outlet at the eighth riser should be served");
            expectKa(helper, unserved.libationTank().libation(), null, 0, "the outlet beside the ninth riser should not be served");
            helper.succeed();
        });
    }

    /**
     * Above the topmost riser sits a jar, an insert target: the lift delivers into it from below, and the top is open.
     */
    public static void liftTopOutputFillsVesselAbove(GameTestHelper helper) {
        placeLift(helper);
        placeRisers(helper, 1, 2);
        placeChannelWith(helper, SOURCE, SILT_ASH, 100);
        insertFuel(helper, 8);
        LibationContainer above = placeJar(helper, new BlockPos(2, 3, 2));

        helper.runAfterDelay(450, () -> {
            expectKa(helper, above.libationTank().libation(), SILT_ASH, 200, "the vessel above the topmost riser should take all of it");
            helper.succeed();
        });
    }

    /**
     * Without fuel the lift moves nothing, even with libation and an outlet.
     */
    public static void liftWithoutFuelDoesNotMove(GameTestHelper helper) {
        placeLift(helper);
        placeRisers(helper, 1, 1);
        lift(helper).libationTank().fill(Libation.ofVolume(SILT_ASH, 100), false);
        placeChannel(helper, new BlockPos(3, 1, 2));
        LibationContainer jar = placeJar(helper, new BlockPos(3, 0, 2));

        helper.runAfterDelay(250, () -> {
            expectKa(helper, lift(helper).libationTank().libation(), SILT_ASH, 200, "the lift should keep its libation without fuel");
            expectKa(helper, jar.libationTank().libation(), null, 0, "nothing should reach the outlet without fuel");
            helper.succeed();
        });
    }

    /**
     * Fuel is not burnt while the lift is idle: with no libation, the coal stays. Once libation moves, exactly one coal is taken for the
     * moved portions, since one coal burns for far longer than four portions.
     */
    public static void liftFuelBurnsOnlyWhileMoving(GameTestHelper helper) {
        placeLift(helper);
        placeRisers(helper, 1, 1);
        insertFuel(helper, 64);
        placeChannel(helper, new BlockPos(3, 1, 2));
        LibationContainer jar = placeJar(helper, new BlockPos(3, 0, 2));

        helper.runAfterDelay(100, () -> {
            helper.assertTrue(lift(helper).fuelCount() == 64, "Idle fuel should not burn, the firebox holds " + lift(helper).fuelCount());
            lift(helper).libationTank().fill(Libation.ofVolume(SILT_ASH, 100), false);
        });
        helper.runAfterDelay(400, () -> {
            expectKa(helper, jar.libationTank().libation(), SILT_ASH, 200, "the outlet should take the libation");
            helper.assertTrue(lift(helper).fuelCount() == 63, "Moving 100 mB should burn one coal, the firebox holds " + lift(helper).fuelCount());
            helper.succeed();
        });
    }

    /**
     * A redstone signal pauses the lift: nothing moves while it is powered, and it moves again once the signal is gone.
     */
    public static void liftRedstonePausesIt(GameTestHelper helper) {
        placeLift(helper);
        placeRisers(helper, 1, 1);
        insertFuel(helper, 8);
        lift(helper).libationTank().fill(Libation.ofVolume(SILT_ASH, 100), false);
        placeChannel(helper, new BlockPos(3, 1, 2));
        LibationContainer jar = placeJar(helper, new BlockPos(3, 0, 2));
        helper.setBlock(new BlockPos(1, 0, 2), Blocks.REDSTONE_BLOCK);

        helper.runAfterDelay(200, () -> {
            expectKa(helper, lift(helper).libationTank().libation(), SILT_ASH, 200, "a powered lift should keep its libation");
            expectKa(helper, jar.libationTank().libation(), null, 0, "a powered lift should move nothing");
            helper.setBlock(new BlockPos(1, 0, 2), Blocks.AIR);
        });
        helper.runAfterDelay(500, () -> {
            expectKa(helper, jar.libationTank().libation(), SILT_ASH, 200, "the lift should move again once the signal is gone");
            helper.succeed();
        });
    }

    /**
     * The lift holds Silt A- Ash, the inlet channel holds Silt. The lift refuses the other chain, so the channel keeps its Silt and the lift
     * keeps its own.
     */
    public static void liftRefusesOtherChain(GameTestHelper helper) {
        placeLift(helper);
        placeRisers(helper, 1, 1);
        lift(helper).libationTank().fill(Libation.ofVolume(SILT_ASH, 50), false);
        ChannelBlockEntity source = placeChannelWith(helper, SOURCE, SILT, 50);

        helper.runAfterDelay(200, () -> {
            expectKa(helper, source.libationTank().libation(), SILT, 50, "the inlet channel should keep the Silt the lift refuses");
            expectKa(helper, lift(helper).libationTank().libation(), SILT_ASH, 100, "the lift should keep its Silt A- Ash");
            helper.succeed();
        });
    }

    /**
     * The east outlet of the riser at y 1 is a channel at (3,1,2) that is an exit above the inlet channel at (3,0,2): it drains down into
     * the inlet, and the inlet drains into the lift. That loop is skipped, so no libation and no fuel go into it, and the west outlet at y 2
     * takes all 100 mB and burns one coal. Breaking the inlet, without any other change, makes the first outlet served again.
     */
    public static void liftSkipsLoopingOutletAndRecovers(GameTestHelper helper) {
        placeLift(helper);
        placeRisers(helper, 1, 2);
        lift(helper).libationTank().fill(Libation.ofVolume(SILT_ASH, 100), false);
        insertFuel(helper, 64);
        BlockPos loopStart = new BlockPos(3, 1, 2);
        placeChannel(helper, loopStart);
        placeChannel(helper, SOURCE);
        placeChannel(helper, new BlockPos(1, 2, 2));
        LibationContainer jar = placeJar(helper, new BlockPos(1, 1, 2));

        helper.runAfterDelay(250, () -> {
            expectKa(helper, container(helper, loopStart).libationTank().libation(), null, 0, "the looping outlet should get nothing");
            expectKa(helper, jar.libationTank().libation(), SILT_ASH, 200, "the served outlet should take all of it, the lift holds " + lift(helper).libationTank().libation());
            helper.assertTrue(lift(helper).portionsMoved() == 4, "Exactly the 4 portions of the served outlet should move, moved " + lift(helper).portionsMoved());
            helper.assertTrue(lift(helper).fuelCount() == 63, "Only the served portions should burn fuel, the firebox holds " + lift(helper).fuelCount());
            helper.setBlock(SOURCE, Blocks.AIR);
            lift(helper).libationTank().fill(Libation.ofVolume(SILT_ASH, 100), false);
        });
        helper.runAfterDelay(550, () -> {
            helper.assertTrue(container(helper, loopStart).libationTank().libation().ka() > 0,
                    "With the loop cut, the first outlet should be served again, got Ka " + container(helper, loopStart).libationTank().libation().ka());
            helper.succeed();
        });
    }

    /**
     * A lift placed from its item is unlit and faces the player at once, with no fuel and no libation: the state right after the placement is
     * the settled one, so nothing shows lit for a frame.
     */
    public static void liftPlacedFromItemIsUnlitAtOnce(GameTestHelper helper) {
        BlockPos at = new BlockPos(7, 1, 7);
        placeFromItem(helper, liftStack(), at, Direction.SOUTH);
        helper.assertTrue(helper.getBlockState(at).is(BlockRegistry.LIBATION_LIFT.get()), "The lift should be placed");
        helper.assertTrue(!helper.getBlockState(at).getValue(BlockStateProperties.LIT), "A lift with no fuel should be unlit right after placement");
        helper.assertTrue(helper.getBlockState(at).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.NORTH,
                "The firebox should face the player, who looks south");
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(!helper.getBlockState(at).getValue(BlockStateProperties.LIT), "The lift should stay unlit");
            helper.succeed();
        });
    }

    /**
     * A riser placed from its item has its cap and no outlets right after the placement, since nothing is above it and no channel is beside it.
     */
    public static void riserPlacedFromItemIsSettledAtOnce(GameTestHelper helper) {
        BlockPos at = new BlockPos(7, 2, 7);
        placeFromItem(helper, riserStack(), at, Direction.SOUTH);
        helper.assertTrue(helper.getBlockState(at).is(BlockRegistry.LIBATION_RISER.get()), "The riser should be placed");
        helper.assertTrue(helper.getBlockState(at).getValue(FireRiserBlock.CAP), "A riser with nothing above it should be capped right after placement");
        helper.assertTrue(!helper.getBlockState(at).getValue(FireRiserBlock.outletProperty(Direction.EAST)),
                "A riser with no channel beside it should have no outlet right after placement");
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(helper.getBlockState(at).getValue(FireRiserBlock.CAP), "The riser should stay capped");
            helper.succeed();
        });
    }

    /**
     * A riser that claims an outlet to the east, where there is no channel, does not break the column scan of the lift, which reads it on its
     * first tick. The stale outlet is not served, and the riser corrects its state on its own tick.
     */
    public static void liftIgnoresStaleOutletBesideAir(GameTestHelper helper) {
        placeLift(helper);
        // The stale state is set without scheduling the riser's refresh, and the lift is marked to scan its column before its first tick
        BlockPos riser = new BlockPos(2, 1, 2);
        ServerLevel level = helper.getLevel();
        level.setBlock(helper.absolutePos(riser), BlockRegistry.LIBATION_RISER.get().defaultBlockState()
                .setValue(FireRiserBlock.outletProperty(Direction.EAST), true), Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ON_PLACE);
        FireLiftBlockEntity.invalidateColumn(level, helper.absolutePos(LIFT));
        lift(helper).libationTank().fill(Libation.ofVolume(SILT_ASH, 100), false);
        insertFuel(helper, 8);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(lift(helper).outletCount() == 0, "A stale outlet with no channel beside it should not be served");
            level.scheduleTick(helper.absolutePos(riser), BlockRegistry.LIBATION_RISER.get(), 1);
        });
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(!helper.getBlockState(riser).getValue(FireRiserBlock.outletProperty(Direction.EAST)),
                    "The riser should correct its stale outlet");
            helper.succeed();
        });
    }

    /**
     * A lift whose only outlet, the top output, feeds a Wabet Basin that refuses its Silt: the outlet is not served, the status says that no
     * outlet takes libation, nothing moves and no fuel burns.
     */
    public static void liftSkipsRefusingOutlet(GameTestHelper helper) {
        placeLift(helper);
        helper.setBlock(new BlockPos(2, 1, 2), BlockRegistry.LIBATION_RISER.get().defaultBlockState());
        helper.setBlock(new BlockPos(2, 2, 2), BlockRegistry.WABET_BASIN.get().defaultBlockState());
        ServerLevel level = helper.getLevel();
        FireLiftBlockEntity.invalidateColumn(level, helper.absolutePos(LIFT));
        FireLiftBlockEntity lift = lift(helper);
        lift.libationTank().fill(Libation.ofVolume(Chain.of(new Link(PrincipleRegistry.SILT, 1)), 100), false);
        insertFuel(helper, 8);
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(lift.outletCount() == 0, "A refusing outlet should not be served, the lift serves " + lift.outletCount());
            helper.assertTrue(lift.getStatus() == LiftStatus.NO_OUTLET, "The lift should say no outlet takes libation, says " + lift.getStatus());
            helper.assertTrue(lift.getFuel().getCount() == 8 && lift.getBurnRemaining() == 0,
                    "No fuel should burn for a refusing outlet, the firebox holds " + lift.getFuel());
            helper.assertTrue(lift.libationTank().volume() == 100, "Nothing should move to a refusing outlet, the lift holds " + lift.libationTank().libation());
            helper.assertTrue(helper.getBlockEntity(new BlockPos(2, 2, 2), VesselBlockEntity.class).libationTank().isEmpty(),
                    "The refusing basin should take none of the Silt");
            helper.succeed();
        });
    }

    /**
     * Places the item on the top of a stone block below the position, with the player looking in the given direction, as a click does.
     */
    private static void placeFromItem(GameTestHelper helper, ItemStack stack, BlockPos at, Direction looking) {
        helper.setBlock(at.below(), Blocks.STONE);
        Player player = helper.makeMockServerPlayerInLevel();
        player.setYRot(looking.toYRot());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos clicked = helper.absolutePos(at.below());
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(clicked).add(0.0, 0.5, 0.0), Direction.UP, clicked, false)));
    }

    private static ItemStack liftStack() {
        return new ItemStack(ItemRegistry.LIBATION_LIFT.get());
    }

    private static ItemStack riserStack() {
        return new ItemStack(ItemRegistry.LIBATION_RISER.get());
    }

    private static void placeLift(GameTestHelper helper) {
        helper.setBlock(LIFT, BlockRegistry.LIBATION_LIFT.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    private static void placeRisers(GameTestHelper helper, int fromY, int toY) {
        for (int y = fromY; y <= toY; y++) {
            helper.setBlock(new BlockPos(2, y, 2), BlockRegistry.LIBATION_RISER.get().defaultBlockState());
        }
    }

    private static void placeChannel(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegistry.LIBATION_CHANNEL.get().defaultBlockState());
    }

    private static ChannelBlockEntity placeChannelWith(GameTestHelper helper, BlockPos pos, Chain chain, int volume) {
        placeChannel(helper, pos);
        ChannelBlockEntity channel = (ChannelBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        channel.libationTank().fill(Libation.ofVolume(chain, volume), false);
        return channel;
    }

    private static LibationContainer placeJar(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        return container(helper, pos);
    }

    /**
     * Puts coal into the firebox through its item capability, as a hopper would.
     */
    private static void insertFuel(GameTestHelper helper, int count) {
        ResourceHandler<ItemResource> handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(LIFT), Direction.UP);
        helper.assertTrue(handler != null, "The lift should expose its firebox to items");
        try (Transaction transaction = Transaction.open(null)) {
            handler.insert(0, ItemResource.of(new ItemStack(Items.COAL, count)), count, transaction);
            transaction.commit();
        }
    }

    private static FireLiftBlockEntity lift(GameTestHelper helper) {
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(LIFT)) instanceof FireLiftBlockEntity, "A fire lift should be at " + LIFT);
        return (FireLiftBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(LIFT));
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
