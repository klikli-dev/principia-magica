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
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlockEntity;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.libation.spout.VesselTapBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselPass;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import java.util.Optional;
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
     * A tap holds raw input back: the unlit Basin cannot process a single Silt, and the tap keeps it in the basin.
     */
    public static void tapHoldsRawInput(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState()); ImbuingGameTests.enclose(helper, ORIGIN);
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        basin.libationTank().fill(Libation.ofVolume(Chain.of(l("silt"), l("ash")), 100), false);
        helper.setBlock(TAP.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(TAP, tap());

        helper.runAfterDelay(60, () -> {
            helper.assertTrue(basin.libationTank().libation().volume() == 100,
                    "A results tap should hold the raw Silt in the basin, holds " + basin.libationTank().libation());
            helper.assertTrue(vessel(helper, TAP.below()).libationTank().isEmpty(), "No raw input should reach the storage jar");
            helper.succeed();
        });
    }

    /**
     * A tap drains the result of a pass once it is processed: the lit Basin unites Silt and Ash into Shard, 80 mB, and the tap
     * empties the basin into the jar below.
     */
    public static void tapDrainsResult(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        helper.setBlock(ORIGIN.above(), Blocks.GLOWSTONE);
        helper.setBlock(TAP.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(TAP, tap());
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
     * The Steeping Jar mid-cure does not drain, even through a vessel tap: the dark union of Silt and Ash takes 220 ticks, and the
     * jar keeps its contents until the pass completes.
     */
    public static void steepingJarMidCureDoesNotDrain(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.STEEPING_JAR.get().defaultBlockState());
        VesselBlockEntity jar = vessel(helper, ORIGIN);
        jar.libationTank().fill(Libation.ofVolume(Chain.of(l("silt"), l("ash")), 100), false);
        helper.setBlock(TAP.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(TAP, tap());

        helper.runAfterDelay(100, () -> {
            helper.assertTrue(!jar.isProcessed(), "The steeping jar should still be curing at tick 100");
            helper.assertTrue(jar.libationTank().libation().volume() == 100,
                    "A curing steeping jar should not drain, holds " + jar.libationTank().libation());
            helper.assertTrue(vessel(helper, TAP.below()).libationTank().isEmpty(), "No libation should reach the storage jar mid-cure");
            helper.succeed();
        });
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
            helper.assertTrue(jar.drainHold() == VesselBlockEntity.DrainHold.PASS_IN_PROGRESS,
                    "The steeping jar should be mid-cure, the drain gate says " + jar.drainHold());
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
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState()); ImbuingGameTests.enclose(helper, ORIGIN);
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        basin.libationTank().fill(Libation.ofVolume(Chain.of(l("silt"), l("ash")), 100), false);

        helper.runAfterDelay(20, () -> {
            helper.assertTrue(basin.drainHold() == VesselBlockEntity.DrainHold.AWAITING_RESULT,
                    "The unlit basin should hold raw Silt, the drain gate says " + basin.drainHold());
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

    /**
     * The Alembic refuses a single link at its door: a distillation needs two links, so the libation can never be processed. A libation of
     * two links is taken.
     */
    public static void alembicRefusesSingleLink(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.ALEMBIC.get().defaultBlockState());
        VesselBlockEntity alembic = vessel(helper, ORIGIN);
        Libation single = Libation.ofVolume(Chain.of(l("silt")), 100);
        helper.assertTrue(alembic.refusal(single).equals(Optional.of(Outcome.Reason.TOO_FEW_LINKS)),
                "The Alembic should refuse a single link as too few links, says " + alembic.refusal(single));
        helper.assertTrue(alembic.libationTank().accepting(single).isEmpty(), "The Alembic should take none of a single link");

        Libation pair = Libation.ofVolume(Chain.of(l("silt"), l("ash")), 100);
        helper.assertTrue(alembic.refusal(pair).isEmpty(), "The Alembic should not refuse two links, says " + alembic.refusal(pair));
        helper.assertTrue(!alembic.libationTank().accepting(pair).isEmpty(), "The Alembic should take two links");
        helper.succeed();
    }

    /**
     * The Wabet Basin refuses a chain with no unitable pair of light: a single Silt can never unite, so the basin takes none of it, while
     * Silt and Ash unite and are taken.
     */
    public static void wabetRefusesChainWithoutPair(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        Libation single = Libation.ofVolume(Chain.of(l("silt")), 100);
        helper.assertTrue(basin.refusal(single).equals(Optional.of(Outcome.Reason.NO_UNITABLE_PAIR)),
                "The basin should refuse a single Silt as no unitable pair, says " + basin.refusal(single));
        helper.assertTrue(basin.libationTank().accepting(single).isEmpty(), "The basin should take none of a single Silt");
        helper.assertTrue(basin.refusal(Libation.ofVolume(Chain.of(l("silt"), l("ash")), 100)).isEmpty(), "Silt and Ash should unite in light");
        helper.succeed();
    }

    /**
     * The Natron Bed refuses a single link of one: the purification would empty the main chain. A single link of two is taken.
     */
    public static void natronBedRefusesSingleLinkOfOne(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.NATRON_BED.get().defaultBlockState());
        VesselBlockEntity bed = vessel(helper, ORIGIN);
        Libation one = Libation.ofVolume(Chain.of(l("silt")), 100);
        helper.assertTrue(bed.refusal(one).equals(Optional.of(Outcome.Reason.MAIN_WOULD_EMPTY)),
                "The bed should refuse a single link of one, says " + bed.refusal(one));
        helper.assertTrue(bed.libationTank().accepting(one).isEmpty(), "The bed should take none of a single link of one");
        Libation two = Libation.ofVolume(Chain.of(lm("silt", 2)), 100);
        helper.assertTrue(bed.refusal(two).isEmpty(), "The bed should not refuse a single link of two, says " + bed.refusal(two));
        helper.assertTrue(!bed.libationTank().accepting(two).isEmpty(), "The bed should take a single link of two");
        helper.succeed();
    }

    /**
     * A clay phial that holds Silt is refused by the Wabet Basin, which cannot unite it: the basin keeps nothing, the phial keeps its Silt,
     * and the click fails.
     */
    public static void phialPourRefusedByVessel(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, ClayPhialItem.createFilled(Chain.of(l("silt")), 100));

        InteractionResult result = useHeld(helper, player, ORIGIN);
        helper.assertTrue(result == InteractionResult.FAIL, "A refused pour should fail, got " + result);
        helper.assertTrue(basin.libationTank().isEmpty(), "The basin should take none of the Silt, holds " + basin.libationTank().libation());
        helper.assertTrue(ClayPhialItem.getStored(player.getMainHandItem()).volume() == 100,
                "The phial should keep its Silt, holds " + ClayPhialItem.getStored(player.getMainHandItem()));
        helper.succeed();
    }

    /**
     * A tap above a Wabet Basin that refuses the Silt holds it: the storage jar keeps its Silt, and the basin takes none of it.
     */
    public static void tapHoldsAtRefusingVessel(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        VesselBlockEntity jar = vessel(helper, ORIGIN);
        jar.libationTank().fill(Libation.ofVolume(Chain.of(l("silt")), 100), false);
        helper.setBlock(TAP.below(), BlockRegistry.WABET_BASIN.get().defaultBlockState());
        helper.setBlock(TAP, tap());

        helper.runAfterDelay(200, () -> {
            helper.assertTrue(jar.libationTank().volume() == 100, "A tap at a refusing basin should hold the jar's Silt, holds " + jar.libationTank().libation());
            helper.assertTrue(vessel(helper, TAP.below()).libationTank().isEmpty(), "The refusing basin should take none of the Silt");
            helper.succeed();
        });
    }

    /**
     * An Alembic holding one link can never distil it: the contents are stuck for a reason no volume clears, so the vessel drains them through
     * its tap into the storage jar below, rather than keeping them.
     */
    public static void stuckContentsDrain(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.ALEMBIC.get().defaultBlockState());
        VesselBlockEntity alembic = vessel(helper, ORIGIN);
        alembic.libationTank().set(Libation.ofVolume(Chain.of(l("silt")), 100));
        helper.setBlock(TAP.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(TAP, tap());

        helper.runAfterDelay(20, () -> {
            helper.assertTrue(alembic.blockedReason() == Outcome.Reason.TOO_FEW_LINKS,
                    "The Alembic should say the one link has too few links, says " + alembic.blockedReason());
            helper.runAfterDelay(200, () -> {
                helper.assertTrue(vessel(helper, TAP.below()).libationTank().volume() > 0,
                        "The stuck Silt should drain into the jar below the tap, the jar holds " + vessel(helper, TAP.below()).libationTank().libation());
                helper.succeed();
            });
        });
    }

    /**
     * A network of channels with two exits: the one above a Wabet Basin refuses the Silt, the other drains into a storage jar. The Silt from the
     * source channel reaches the jar through the network, and the refusing exit stays empty.
     */
    public static void channelNetworkReachesAcceptingExit(GameTestHelper helper) {
        BlockPos dead = ORIGIN;
        BlockPos middle = ORIGIN.east();
        BlockPos link = middle.south();
        BlockPos accepting = link.south();
        BlockPos source = middle.east();
        helper.setBlock(dead.below(), BlockRegistry.WABET_BASIN.get().defaultBlockState());
        helper.setBlock(accepting.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        for (BlockPos channel : new BlockPos[]{dead, middle, link, accepting, source}) {
            helper.setBlock(channel, BlockRegistry.LIBATION_CHANNEL.get().defaultBlockState());
        }
        helper.getBlockEntity(source, ChannelBlockEntity.class).libationTank().fill(Libation.ofVolume(Chain.of(l("silt")), 100), false);

        helper.runAfterDelay(400, () -> {
            helper.assertTrue(vessel(helper, accepting.below()).libationTank().volume() > 0,
                    "The Silt should reach the accepting exit, the jar holds " + vessel(helper, accepting.below()).libationTank().libation());
            helper.assertTrue(helper.getBlockEntity(dead, ChannelBlockEntity.class).libationTank().isEmpty(),
                    "The refusing exit should take none of the Silt");
            helper.assertTrue(vessel(helper, dead.below()).libationTank().isEmpty(), "The refusing basin should take none of the Silt");
            helper.succeed();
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

    private static Link lm(String name, int multiplicity) {
        return new Link(p(name), multiplicity);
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

    /**
     * A vessel tap facing east at the tap position, open.
     */
    private static BlockState tap() {
        return BlockRegistry.VESSEL_TAP.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST)
                .setValue(BlockStateProperties.OPEN, true);
    }
}
