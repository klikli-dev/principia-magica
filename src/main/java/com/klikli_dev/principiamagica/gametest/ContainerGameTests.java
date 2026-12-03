// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.libation.spout.TapMode;
import com.klikli_dev.principiamagica.content.libation.spout.VesselTapBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselPass;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.GameType;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Gametests of the containers that take libation in and out of the world: the Libation Slab takes only identical chains and is topped up
 * by its queue, and the vessel tap drains a vessel into the block below it.
 */
public class ContainerGameTests {

    private static final BlockPos ORIGIN = new BlockPos(3, 2, 3);
    /**
     * The tap east of the vessel at the origin, with the storage jar below it as the drain target.
     */
    private static final BlockPos TAP = ORIGIN.east();

    /**
     * The slab takes only the identical chain: Silt · Ash is stored, and gravel (Silt) waits in the queue with the reason that the slab holds
     * a different libation. The stored libation does not change.
     */
    public static void slabRefusesDifferentLibation(GameTestHelper helper) {
        LibationSlabBlockEntity slab = slabWithWater(helper, ORIGIN);
        Libation stored = Libation.ofVolume(Chain.of(l("silt"), l("ash")), 500);
        insertLibation(helper, ORIGIN, stored);
        insertItem(helper, ORIGIN, new ItemStack(Items.GRAVEL));

        helper.runAfterDelay(120, () -> {
            expectLibation(helper, slab.getStored(), stored, "the slab after gravel waits on top of Silt · Ash");
            helper.assertTrue(slab.getQueue().size() == 1, "The gravel should wait in the queue, queue is " + slab.getQueue());
            helper.assertTrue(slab.blockedReason() == Outcome.Reason.DIFFERENT_LIBATION,
                    "The slab should say it holds a different libation, reason is " + slab.blockedReason());
            helper.succeed();
        });
    }

    /**
     * The slab takes the identical chain: Shard poured in, and more Shard poured on top, adds up to the Ka of both, the chain stays Shard.
     */
    public static void slabTakesIdenticalChainAndAddsKa(GameTestHelper helper) {
        LibationSlabBlockEntity slab = slabWithWater(helper, ORIGIN);
        insertLibation(helper, ORIGIN, Libation.ofVolume(Chain.of(l("shard")), 400));
        insertLibation(helper, ORIGIN, Libation.ofVolume(Chain.of(l("shard")), 200));

        helper.runAfterDelay(2, () -> {
            helper.assertTrue(slab.getStored().equals(Libation.ofVolume(Chain.of(l("shard")), 600)),
                    "Shard on Shard should add the Ka and keep the chain, holds " + slab.getStored());
            helper.succeed();
        });
    }

    /**
     * A results tap holds raw input back: the unlit Basin cannot process a single Silt, and the tap keeps it in the basin.
     */
    public static void resultsTapHoldsRawInput(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        basin.libationTank().fill(Libation.ofVolume(Chain.of(l("silt")), 100), false);
        helper.setBlock(TAP.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(TAP, tap(TapMode.RESULTS));

        helper.runAfterDelay(60, () -> {
            helper.assertTrue(basin.libationTank().libation().volume() == 100,
                    "A results tap should hold the raw Silt in the basin, holds " + basin.libationTank().libation());
            helper.assertTrue(vessel(helper, TAP.below()).libationTank().isEmpty(), "No raw input should reach the storage jar");
            helper.succeed();
        });
    }

    /**
     * An all-libation tap passes unprocessable input through: the same single Silt drains into the storage jar.
     */
    public static void allTapPassesUnprocessableInput(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        basin.libationTank().fill(Libation.ofVolume(Chain.of(l("silt")), 100), false);
        helper.setBlock(TAP.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(TAP, tap(TapMode.ALL));

        helper.runAfterDelay(100, () -> {
            helper.assertTrue(basin.libationTank().libation().volume() < 100, "An all-libation tap should drain the raw Silt");
            helper.assertTrue(!vessel(helper, TAP.below()).libationTank().isEmpty(), "The storage jar should receive the raw Silt");
            helper.succeed();
        });
    }

    /**
     * A results tap drains the result of a pass once it is processed: the lit Basin unites Silt and Ash into Shard, 80 mB, and the tap
     * empties the basin into the jar below.
     */
    public static void resultsTapDrainsResult(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        helper.setBlock(ORIGIN.above(), Blocks.GLOWSTONE);
        helper.setBlock(TAP.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(TAP, tap(TapMode.RESULTS));
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        LightSettle.then(helper, ORIGIN.above(), LibationFlow.FULL_LIGHT, () -> {
            basin.libationTank().fill(Libation.ofVolume(Chain.of(l("silt"), l("ash")), 100), false);

            helper.runAfterDelay(200, () -> {
                helper.assertTrue(basin.libationTank().isEmpty(), "The processed basin should drain, still holds " + basin.libationTank().libation());
                expectLibation(helper, vessel(helper, TAP.below()).libationTank().libation(), lib(160, l("shard")),
                        "the result of the pass in the storage jar");
                helper.succeed();
            });
        });
    }

    /**
     * The Steeping Jar mid-cure does not drain, even through an all-libation tap: the dark union of Silt and Ash takes 220 ticks, and the
     * jar keeps its contents until the pass completes.
     */
    public static void steepingJarMidCureDoesNotDrain(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.STEEPING_JAR.get().defaultBlockState());
        VesselBlockEntity jar = vessel(helper, ORIGIN);
        jar.libationTank().fill(Libation.ofVolume(Chain.of(l("silt"), l("ash")), 100), false);
        helper.setBlock(TAP.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(TAP, tap(TapMode.ALL));

        helper.runAfterDelay(100, () -> {
            helper.assertTrue(!jar.isProcessed(), "The steeping jar should still be curing at tick 100");
            helper.assertTrue(jar.libationTank().libation().volume() == 100,
                    "A curing steeping jar should not drain, holds " + jar.libationTank().libation());
            helper.assertTrue(vessel(helper, TAP.below()).libationTank().isEmpty(), "No libation should reach the storage jar mid-cure");
            helper.succeed();
        });
    }

    /**
     * Sneaking with the stylus on the tap of a processing vessel switches its mode, results only and all libation, back and forth. The tap
     * of a storage jar has no mode, so the same click leaves its mode alone.
     */
    public static void stylusSwitchesTapMode(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        helper.setBlock(TAP.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(TAP, tap(TapMode.RESULTS));
        // A storage jar with its tap, on the row north of the basin
        BlockPos storage = ORIGIN.north();
        helper.setBlock(storage, BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(storage.east(), tap(TapMode.RESULTS));

        Player player = helper.makeMockServerPlayerInLevel();
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        player.setShiftKeyDown(true);

        sneakClick(helper, player, stylus, TAP);
        helper.assertTrue(tapMode(helper, TAP) == TapMode.ALL, "A sneaking click should switch the tap to all libation, is " + tapMode(helper, TAP));
        sneakClick(helper, player, stylus, TAP);
        helper.assertTrue(tapMode(helper, TAP) == TapMode.RESULTS, "A second click should switch back to results only, is " + tapMode(helper, TAP));

        sneakClick(helper, player, stylus, storage.east());
        helper.assertTrue(tapMode(helper, storage.east()) == TapMode.RESULTS, "The tap of a storage jar has no mode and should not change");
        helper.succeed();
    }

    /**
     * Saves from before the techniques and the filter were removed still load: a Wabet Basin saved with the removed Directed technique and
     * a filter keeps its processed state, the Alembic saved with the removed Reverse technique loads too, and the stored pass of a broken
     * vessel reads the processed state with the old fields ignored.
     */
    public static void oldVesselSavesLoad(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        CompoundTag saved = new CompoundTag();
        saved.putBoolean("processed", true);
        saved.putString("technique", "DIRECTED");
        saved.putString("filter", "principiamagica:shard");
        basin.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved));
        helper.assertTrue(basin.isProcessed(), "A processed basin should load processed from an old save");

        helper.setBlock(ORIGIN.north(), BlockRegistry.ALEMBIC.get().defaultBlockState());
        VesselBlockEntity alembic = vessel(helper, ORIGIN.north());
        CompoundTag oldAlembic = new CompoundTag();
        oldAlembic.putString("technique", "REVERSE");
        alembic.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), oldAlembic));
        helper.assertTrue(!alembic.isProcessed(), "The Alembic should load unprocessed from its old save");

        CompoundTag oldPass = new CompoundTag();
        oldPass.putBoolean("processed", true);
        oldPass.putString("technique", "DIRECTED");
        VesselPass pass = VesselPass.CODEC.parse(NbtOps.INSTANCE, oldPass).result().orElseThrow(
                () -> new IllegalStateException("A stored pass with a removed technique should still parse"));
        helper.assertTrue(pass.processed(), "The stored pass should keep its processed state, was " + pass);
        helper.succeed();
    }

    /**
     * An empty clay phial is refused by the Steeping Jar mid-cure: the jar is curing the dark union of Silt and Ash, so the phial takes
     * nothing, the jar keeps its libation, and the click fails instead of passing through.
     */
    public static void phialRefusedMidPass(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.STEEPING_JAR.get().defaultBlockState());
        VesselBlockEntity jar = vessel(helper, ORIGIN);
        jar.libationTank().fill(Libation.ofVolume(Chain.of(l("silt"), l("ash")), 100), false);

        helper.runAfterDelay(20, () -> {
            helper.assertTrue(jar.drainHold(TapMode.RESULTS) == VesselBlockEntity.DrainHold.PASS_IN_PROGRESS,
                    "The steeping jar should be mid-cure, the drain gate says " + jar.drainHold(TapMode.RESULTS));
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.CLAY_PHIAL.get()));
            InteractionResult result = useHeld(helper, player, ORIGIN);
            helper.assertTrue(result == InteractionResult.FAIL, "A refused phial should fail, got " + result);
            helper.assertTrue(ClayPhialItem.isEmpty(player.getMainHandItem()), "The refused phial should stay empty");
            helper.assertTrue(jar.libationTank().libation().volume() == 100,
                    "The mid-cure jar should keep its libation, holds " + jar.libationTank().libation());
            helper.succeed();
        });
    }

    /**
     * An empty clay phial is refused by the unlit Basin on its raw Silt: nothing can process it, so the libation waits in the basin, and the
     * phial stays empty. The same gate as a results tap.
     */
    public static void phialRefusedOnRawInput(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        basin.libationTank().fill(Libation.ofVolume(Chain.of(l("silt")), 100), false);

        helper.runAfterDelay(20, () -> {
            helper.assertTrue(basin.drainHold(TapMode.RESULTS) == VesselBlockEntity.DrainHold.AWAITING_RESULT,
                    "The unlit basin should hold raw Silt, the drain gate says " + basin.drainHold(TapMode.RESULTS));
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.CLAY_PHIAL.get()));
            InteractionResult result = useHeld(helper, player, ORIGIN);
            helper.assertTrue(result == InteractionResult.FAIL, "A phial refused on raw input should fail, got " + result);
            helper.assertTrue(ClayPhialItem.isEmpty(player.getMainHandItem()), "The phial should take no raw input");
            helper.assertTrue(basin.libationTank().libation().volume() == 100,
                    "The basin should keep its raw Silt, holds " + basin.libationTank().libation());
            helper.succeed();
        });
    }

    /**
     * An empty clay phial takes the result of a pass: the lit Basin unites Silt and Ash into 160 mB of Shard, and the phial takes all of it
     * and the basin is emptied.
     */
    public static void phialTakesResult(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        helper.setBlock(ORIGIN.above(), Blocks.GLOWSTONE);
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        LightSettle.then(helper, ORIGIN.above(), LibationFlow.FULL_LIGHT, () -> {
            basin.libationTank().fill(Libation.ofVolume(Chain.of(l("silt"), l("ash")), 100), false);

            helper.runAfterDelay(200, () -> {
                helper.assertTrue(basin.isProcessed(), "The lit basin should have processed its Silt and Ash");
                Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.CLAY_PHIAL.get()));
                InteractionResult result = useHeld(helper, player, ORIGIN);
                helper.assertTrue(result == InteractionResult.SUCCESS, "A phial should take the result, got " + result);
                expectLibation(helper, ClayPhialItem.getStored(player.getMainHandItem()), lib(160, l("shard")),
                        "the result in the phial");
                helper.assertTrue(basin.libationTank().isEmpty(), "The basin should be emptied, still holds " + basin.libationTank().libation());
                helper.succeed();
            });
        });
    }

    // --- helpers ---

    /**
     * Uses the item in the main hand of the player on the block at pos, the way a click does, on its north face.
     */
    private static InteractionResult useHeld(GameTestHelper helper, Player player, BlockPos pos) {
        BlockPos absolute = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.NORTH, absolute, false);
        return player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    private static Holder<Principle> p(String name) {
        return PrincipiaMagicaRegistries.PRINCIPLE.get(ResourceKey.create(PrincipiaMagicaRegistries.Keys.PRINCIPLE, PrincipiaMagica.loc(name)))
                .orElseThrow(() -> new IllegalStateException("Missing principle " + name));
    }

    private static Link l(String name) {
        return new Link(p(name), 1);
    }

    /**
     * A libation of exactly this Ka, for expectations.
     */
    private static Libation lib(int ka, Link... links) {
        return Libation.fromKa(Chain.of(links), ka);
    }

    private static void expectLibation(GameTestHelper helper, Libation actual, Libation expected, String what) {
        helper.assertTrue(actual.chain().equals(expected.chain()) && actual.ka() == expected.ka(),
                what + ": expected Ka " + expected.ka() + " of " + expected.chain().text().getString()
                        + " but was Ka " + actual.ka() + " (" + actual.volume() + " mB) of " + actual.chain().text().getString());
    }

    static LibationSlabBlockEntity slabWithWater(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        LibationSlabBlockEntity slab = (LibationSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        Player player = helper.makeMockServerPlayerInLevel();
        ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        player.setItemInHand(InteractionHand.MAIN_HAND, bucket);
        slab.useItemOn(bucket, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(slab.getWater() > 0, "A water bucket should fill the slab");
        return slab;
    }

    /**
     * Pours the libation into the slab through its fluid capability, the way a spout, tap or phial does.
     */
    static void insertLibation(GameTestHelper helper, BlockPos pos, Libation libation) {
        ResourceHandler<FluidResource> handler = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(handler != null, "The slab should expose a fluid capability");
        try (Transaction tx = Transaction.open(null)) {
            int accepted = handler.insert(FluidRegistry.resourceFor(libation.chain()), libation.volume(), tx);
            helper.assertTrue(accepted == libation.volume(), "The slab should take " + libation.volume() + " mB, took " + accepted);
            tx.commit();
        }
    }

    /**
     * Inserts the stack through the item capability of the slab, the way a hopper or pipe does.
     */
    static void insertItem(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        ResourceHandler<ItemResource> handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(handler != null, "The slab should expose an item capability");
        try (Transaction tx = Transaction.open(null)) {
            int accepted = handler.insert(ItemResource.of(stack), stack.getCount(), tx);
            helper.assertTrue(accepted == stack.getCount(), "The slab should queue " + stack + ", accepted " + accepted);
            tx.commit();
        }
    }

    private static VesselBlockEntity vessel(GameTestHelper helper, BlockPos pos) {
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof VesselBlockEntity,
                "A vessel block entity should be at " + pos);
        return (VesselBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    private static TapMode tapMode(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(VesselTapBlock.MODE);
    }

    /**
     * Clicks the block with the stylus held by the sneaking player, as a use on the block would.
     */
    private static void sneakClick(GameTestHelper helper, Player player, ItemStack stylus, BlockPos pos) {
        BlockPos clicked = helper.absolutePos(pos);
        stylus.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false)));
    }

    /**
     * A vessel tap facing east at the tap position, open, in the given mode.
     */
    private static BlockState tap(TapMode mode) {
        return BlockRegistry.VESSEL_TAP.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST)
                .setValue(BlockStateProperties.OPEN, true)
                .setValue(VesselTapBlock.MODE, mode);
    }
}
