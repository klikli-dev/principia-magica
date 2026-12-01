// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Operations;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.Settling;
import com.klikli_dev.principiamagica.content.chain.Technique;
import com.klikli_dev.principiamagica.content.chain.ValueTier;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.spout.VesselTapBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.Optional;

/**
 * Gametests of the techniques: the Alembic reverse, the Wabet Basin and Steeping Jar directed and balanced unions, the Libation Slab
 * top-up and sealing, the byproduct tap, and the copper stylus gestures that cycle techniques and set the filter. The pure chain examples
 * of the techniques come first.
 */
public class TechniqueGameTests {

    private static final BlockPos ORIGIN = new BlockPos(3, 2, 3);
    /**
     * The tap east of the vessel at the origin, with the storage jar below it as the drain target.
     */
    private static final BlockPos TAP = ORIGIN.east();

    // --- pure chain examples ---

    /**
     * Reverse: the last link moves to the front and settles against the link that was first. Ka is kept, the Alembic dissipates 10%.
     * Canonical: {@code Silt · Ash · Loam} (Ka 400 at 100 mB, W 4) becomes {@code Loam · Silt · Ash} before dissipation, and
     * dissipates to Ka 360, 90 mB. {@code Silt · Sap · Silt} (Ka 300) becomes {@code Silt² · Sap} (Ka 270, W 3, 90 mB).
     * A single link cannot reverse.
     */
    public static void reverseExamples(GameTestHelper helper) {
        Libation siltAshLoam = mb(100, l("silt"), l("ash"), l("loam"));
        helper.assertTrue(siltAshLoam.ka() == 400, "Silt · Ash · Loam at 100 mB should be Ka 400, was " + siltAshLoam.ka());
        expectLibation(helper, expectOk(helper, Operations.reverse(siltAshLoam, VesselLimits.T1), "reverse"),
                lib(360, l("loam"), l("silt"), l("ash")), "Silt · Ash · Loam reversed");
        expectLibation(helper, expectOk(helper, Operations.reverse(mb(100, l("silt"), l("sap"), l("silt")), VesselLimits.T1), "reverse"),
                lib(270, l("silt", 2), l("sap")), "Silt · Sap · Silt reversed");
        expectBlocked(helper, Operations.reverse(mb(100, l("silt")), VesselLimits.T1), Outcome.Reason.TOO_FEW_LINKS, "single link reverse");
        helper.succeed();
    }

    /**
     * Directed: unites the first neighbouring pair that makes the filter Compound, not the first unitable pair. {@code Sap · Silt · Ash}
     * with filter Shard (light) gives {@code Sap · Shard}: Ka 300 dissipates 20% to 240, W 3, 80 mB. {@code Silt · Ash · Gleam} with filter
     * Glaze unites Ash and Gleam (the first unitable pair is Silt and Ash), giving {@code Silt · Glaze}, 80 mB. Without a filter, a filter of the
     * other polarity, or no pair for the filter, the operation is blocked.
     */
    public static void directedExamples(GameTestHelper helper) {
        expectLibation(helper, expectOk(helper, Operations.directed(mb(100, l("sap"), l("silt"), l("ash")), Principle.Polarity.LIGHT,
                        PrincipleRegistry.SHARD, VesselLimits.T1), "directed shard"),
                lib(240, l("sap"), l("shard")), "Sap · Silt · Ash directed to Shard");
        expectLibation(helper, expectOk(helper, Operations.directed(mb(100, l("silt"), l("ash"), l("gleam")), Principle.Polarity.LIGHT,
                        PrincipleRegistry.GLAZE, VesselLimits.T1), "directed glaze"),
                lib(240, l("silt"), l("glaze")), "Silt · Ash · Gleam directed to Glaze");
        expectBlocked(helper, Operations.directed(mb(100, l("silt"), l("ash")), Principle.Polarity.LIGHT, null, VesselLimits.T1),
                Outcome.Reason.NO_FILTER, "directed without filter");
        expectBlocked(helper, Operations.directed(mb(100, l("silt"), l("ash")), Principle.Polarity.LIGHT, PrincipleRegistry.BITUMEN,
                VesselLimits.T1), Outcome.Reason.NO_FILTER, "dark filter in the light");
        expectBlocked(helper, Operations.directed(mb(100, l("silt"), l("ash")), Principle.Polarity.LIGHT, PrincipleRegistry.GLAZE,
                VesselLimits.T1), Outcome.Reason.NO_UNITABLE_PAIR, "filter with no pair");
        helper.succeed();
    }

    /**
     * Balanced: unites as usual, but the remnant is drawn off as a separate libation of the same volume. {@code Silt² · Ash} (Ka 300): the
     * main libation keeps {@code V × 2} Ka, the byproduct {@code V × 1}. Both dissipate 20%: {@code Shard} at 80 mB and {@code Silt} at 80 mB.
     * Without a remnant the byproduct is empty.
     */
    public static void balancedExamples(GameTestHelper helper) {
        Operations.Split split = expectOk(helper, Operations.balanced(mb(100, l("silt", 2), l("ash")), Principle.Polarity.LIGHT,
                VesselLimits.T1), "balanced with remnant");
        expectLibation(helper, split.main(), lib(160, l("shard")), "balanced main");
        expectLibation(helper, split.byproduct(), lib(80, l("silt")), "balanced byproduct");

        Operations.Split balanced = expectOk(helper, Operations.balanced(mb(100, l("silt"), l("ash")), Principle.Polarity.LIGHT,
                VesselLimits.T1), "balanced without remnant");
        expectLibation(helper, balanced.main(), lib(160, l("shard")), "balanced without remnant main");
        helper.assertTrue(balanced.byproduct().isEmpty(), "Without a remnant the byproduct should be empty, got " + balanced.byproduct());
        helper.succeed();
    }

    /**
     * Sealing: rotten flesh ({@code Sap · Ash}, Ka 100) dissolves into {@code Sap · Bitumen · Ash} with 100 Ka of Bitumen charge (50 mB, Ka 200,
     * W 4, 50 mB), instead of annulling to nothing. Without enough charge the offering waits.
     */
    public static void sealingExamples(GameTestHelper helper) {
        Libation rottenFlesh = offering(Chain.of(l("sap"), l("ash")), ValueTier.COMMON);
        Settling.Settled result = expectOk(helper, Settling.offer(Libation.EMPTY, rottenFlesh, VesselLimits.T1, Optional.of(100)),
                "sealed rotten flesh");
        expectLibation(helper, result.libation(), lib(200, l("sap"), l("bitumen"), l("ash")), "sealed rotten flesh");
        helper.assertTrue(result.bitumenKa() == 100, "A sealed contact should spend 100 Ka of Bitumen, spent " + result.bitumenKa());

        expectBlocked(helper, Settling.offer(Libation.EMPTY, rottenFlesh, VesselLimits.T1, Optional.of(49)),
                Outcome.Reason.NO_BITUMEN, "rotten flesh with too little Bitumen");
        helper.assertTrue(Settling.offer(Libation.EMPTY, rottenFlesh, VesselLimits.T1, Optional.empty())
                        instanceof Outcome.Ok<Settling.Settled> annulled && annulled.value().libation().isEmpty(),
                "Rotten flesh without sealing should annul to nothing");
        helper.succeed();
    }

    // --- world ---

    /**
     * The Alembic reverses: {@code Silt · Sap · Silt} at 100 mB becomes {@code Silt² · Sap} at 90 mB.
     */
    public static void alembicReversesLastLinkToFront(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.ALEMBIC.get().defaultBlockState());
        VesselBlockEntity alembic = vessel(helper, ORIGIN);
        helper.assertTrue(alembic.setTechnique(Technique.REVERSE), "The Alembic should take the reverse technique");
        alembic.libationTank().fill(Libation.ofVolume(Chain.of(l("silt"), l("sap"), l("silt")), 100), false);

        helper.runAfterDelay(140, () -> {
            expectLibation(helper, alembic.libationTank().libation(), lib(270, l("silt", 2), l("sap")), "reversed in the Alembic");
            helper.succeed();
        });
    }

    /**
     * The Wabet Basin in light, directed to Glaze: Ash and Gleam unite, not Silt and Ash.
     */
    public static void basinDirectedUnitesFilterPair(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        helper.setBlock(ORIGIN.above(), Blocks.GLOWSTONE);
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        basin.setTechnique(Technique.DIRECTED);
        basin.setFilter(PrincipleRegistry.GLAZE);
        basin.libationTank().fill(Libation.ofVolume(Chain.of(l("silt"), l("ash"), l("gleam")), 100), false);

        helper.runAfterDelay(130, () -> {
            expectLibation(helper, basin.libationTank().libation(), lib(240, l("silt"), l("glaze")), "directed in the basin");
            helper.succeed();
        });
    }

    /**
     * The Wabet Basin in light, balanced: the Shard stays in the basin, the Silt remnant leaves as the byproduct, both at 80 mB.
     */
    public static void basinBalancedDrawsRemnant(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        helper.setBlock(ORIGIN.above(), Blocks.GLOWSTONE);
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        basin.setTechnique(Technique.BALANCED);
        basin.libationTank().fill(Libation.ofVolume(Chain.of(l("silt", 2), l("ash")), 100), false);

        helper.runAfterDelay(130, () -> {
            expectLibation(helper, basin.libationTank().libation(), lib(160, l("shard")), "balanced main in the basin");
            expectLibation(helper, basin.getByproduct(), lib(80, l("silt")), "balanced byproduct in the basin");
            helper.succeed();
        });
    }

    /**
     * A leftover is topped up: Silt · Ash poured into the slab stays, and gravel (Silt) dissolved on top of it appends: Silt · Ash · Silt, 366 mB.
     */
    public static void slabTopUpSettlesOffering(GameTestHelper helper) {
        LibationSlabBlockEntity slab = slabWithWater(helper, ORIGIN);
        insertLibation(helper, ORIGIN, Libation.ofVolume(Chain.of(l("silt"), l("ash")), 500));
        helper.assertTrue(slab.getStored().equals(Libation.ofVolume(Chain.of(l("silt"), l("ash")), 500)),
                "The slab should hold the topped up libation, holds " + slab.getStored());
        insertItem(helper, ORIGIN, new ItemStack(Items.GRAVEL));

        helper.runAfterDelay(120, () -> {
            expectLibation(helper, slab.getStored(), lib(1100, l("silt"), l("ash"), l("silt")), "gravel on top of the topped up slab");
            helper.assertTrue(slab.getQueue().isEmpty(), "The gravel should have dissolved, queue is " + slab.getQueue());
            helper.succeed();
        });
    }

    /**
     * Felling route, in the world: Shard 400 mB (Ka 800) poured back into an empty slab, then a sapling (Ka 100) dissolves on top and is
     * appended: {@code Shard · Sap} at Ka 900, 300 mB.
     */
    public static void slabTopUpShardThenSaplingReachesPotencyThree(GameTestHelper helper) {
        LibationSlabBlockEntity slab = slabWithWater(helper, ORIGIN);
        insertLibation(helper, ORIGIN, Libation.ofVolume(Chain.of(l("shard")), 400));
        helper.assertTrue(slab.getStored().equals(Libation.ofVolume(Chain.of(l("shard")), 400)),
                "The empty slab should take the Shard back, holds " + slab.getStored());
        insertItem(helper, ORIGIN, new ItemStack(Items.OAK_SAPLING));

        helper.runAfterDelay(120, () -> {
            expectLibation(helper, slab.getStored(), lib(900, l("shard"), l("sap")), "Shard then sapling in the slab");
            helper.assertTrue(slab.getStored().ka() == 900, "Shard · Sap should be Ka 900, was " + slab.getStored().ka());
            helper.assertTrue(slab.getQueue().isEmpty(), "The sapling should have dissolved, queue is " + slab.getQueue());
            helper.succeed();
        });
    }

    /**
     * Sealing: Bitumen charge goes into the charge tank, and rotten flesh dissolves into {@code Sap · Bitumen · Ash} at 50 mB, spending 50 mB of charge.
     */
    public static void slabSealsRottenFlesh(GameTestHelper helper) {
        LibationSlabBlockEntity slab = slabWithWater(helper, ORIGIN);
        slab.setTechnique(Technique.SEALING);
        insertLibation(helper, ORIGIN, Libation.ofVolume(Chain.of(l("bitumen")), 100));
        helper.assertTrue(slab.getBitumenCharge().volume() == 100, "Bitumen should go into the charge, charge is " + slab.getBitumenCharge());
        helper.assertTrue(slab.getStored().isEmpty(), "Bitumen should not go into the tank while sealing, tank is " + slab.getStored());
        insertItem(helper, ORIGIN, new ItemStack(Items.ROTTEN_FLESH));

        helper.runAfterDelay(120, () -> {
            expectLibation(helper, slab.getStored(), lib(200, l("sap"), l("bitumen"), l("ash")), "sealed rotten flesh in the slab");
            helper.assertTrue(slab.getBitumenCharge().volume() == 50, "Sealing should spend 50 mB of charge, charge is " + slab.getBitumenCharge());
            helper.succeed();
        });
    }

    /**
     * Without Bitumen charge the rotten flesh waits with the reason. Charge poured in later lets it dissolve.
     */
    public static void slabSealingWaitsWithoutBitumen(GameTestHelper helper) {
        LibationSlabBlockEntity slab = slabWithWater(helper, ORIGIN);
        slab.setTechnique(Technique.SEALING);
        insertItem(helper, ORIGIN, new ItemStack(Items.ROTTEN_FLESH));

        helper.runAfterDelay(60, () -> {
            helper.assertTrue(slab.blockedReason() == Outcome.Reason.NO_BITUMEN,
                    "The rotten flesh should wait for Bitumen, reason is " + slab.blockedReason());
            helper.assertTrue(slab.getQueuedItems() == 1 && slab.getStored().isEmpty(),
                    "The flesh should stay in the queue, queue is " + slab.getQueuedItems());
            insertLibation(helper, ORIGIN, Libation.ofVolume(Chain.of(l("bitumen")), 50));
            helper.runAfterDelay(120, () -> {
                expectLibation(helper, slab.getStored(), lib(200, l("sap"), l("bitumen"), l("ash")), "flesh after Bitumen arrives");
                helper.succeed();
            });
        });
    }

    /**
     * The byproduct tap drains only the byproduct of the Basin: the Silt goes into the storage jar below the tap, the Shard stays in the basin.
     */
    public static void byproductTapDrainsOnlyByproduct(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        helper.setBlock(ORIGIN.above(), Blocks.GLOWSTONE);
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        basin.setTechnique(Technique.BALANCED);
        basin.libationTank().fill(Libation.ofVolume(Chain.of(l("silt", 2), l("ash")), 100), false);
        // The jar goes in first: a neighbour update would close the unpowered valve of a tap placed before it
        helper.setBlock(TAP.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(TAP, tap(true));

        helper.runAfterDelay(400, () -> {
            VesselBlockEntity jar = vessel(helper, TAP.below());
            helper.assertTrue(basin.getByproduct().isEmpty(), "The byproduct tap should drain the byproduct, still holds " + basin.getByproduct());
            expectLibation(helper, jar.libationTank().libation(), lib(80, l("silt")), "byproduct in the storage jar");
            expectLibation(helper, basin.libationTank().libation(), lib(160, l("shard")), "main libation kept in the basin");
            helper.succeed();
        });
    }

    /**
     * Sneaking with the stylus on the Alembic cycles its technique, and on the tap flips its role.
     */
    public static void stylusCyclesTechniqueAndTapRole(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.ALEMBIC.get().defaultBlockState());
        VesselBlockEntity alembic = vessel(helper, ORIGIN);
        Player player = helper.makeMockServerPlayerInLevel();
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        player.setShiftKeyDown(true);

        helper.assertTrue(alembic.technique() == Technique.STANDARD, "The Alembic should start with the standard technique");
        sneakClick(helper, player, stylus, ORIGIN);
        helper.assertTrue(alembic.technique() == Technique.REVERSE, "A sneaking click should cycle to reverse, is " + alembic.technique());
        sneakClick(helper, player, stylus, ORIGIN);
        helper.assertTrue(alembic.technique() == Technique.STANDARD, "A second click should cycle back to standard, is " + alembic.technique());

        helper.setBlock(TAP, tap(false));
        sneakClick(helper, player, stylus, TAP);
        helper.assertTrue(helper.getBlockState(TAP).getValue(VesselTapBlock.BYPRODUCT), "A sneaking click should flip the tap to the byproduct");
        helper.succeed();
    }

    /**
     * Sneaking with an item in the off hand sets the filter of the Basin from the item's first principle: flint gives Silt. The item is not
     * consumed and the technique does not change.
     */
    public static void stylusSetsFilterFromOffhand(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        Player player = helper.makeMockServerPlayerInLevel();
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.FLINT));
        player.setShiftKeyDown(true);

        sneakClick(helper, player, stylus, ORIGIN);
        helper.assertTrue(basin.filter().isPresent() && basin.filter().get().value() == PrincipleRegistry.SILT.value(),
                "The off hand flint should set the filter to Silt, filter is " + basin.filter());
        helper.assertTrue(basin.technique() == Technique.STANDARD, "Setting a filter should not cycle the technique");
        helper.assertTrue(player.getOffhandItem().getCount() == 1, "The filter item should not be consumed");
        helper.succeed();
    }

    // --- helpers ---

    private static Holder<Principle> p(String name) {
        return PrincipiaMagicaRegistries.PRINCIPLE.get(ResourceKey.create(PrincipiaMagicaRegistries.Keys.PRINCIPLE, PrincipiaMagica.loc(name)))
                .orElseThrow(() -> new IllegalStateException("Missing principle " + name));
    }

    private static Link l(String name) {
        return new Link(p(name), 1);
    }

    private static Link l(String name, int multiplicity) {
        return new Link(p(name), multiplicity);
    }

    /**
     * A libation of exactly this Ka, for expectations.
     */
    private static Libation lib(int ka, Link... links) {
        return Libation.fromKa(Chain.of(links), ka);
    }

    /**
     * A libation of this many mB of volume (Ka {@code volume × W}), for inputs written in mB.
     */
    private static Libation mb(int volume, Link... links) {
        return Libation.ofVolume(Chain.of(links), volume);
    }

    private static Libation offering(Chain chain, ValueTier tier) {
        return Libation.fromKa(chain, tier.ka());
    }

    private static void expectLibation(GameTestHelper helper, Libation actual, Libation expected, String what) {
        helper.assertTrue(actual.chain().equals(expected.chain()) && actual.ka() == expected.ka(),
                what + ": expected Ka " + expected.ka() + " of " + expected.chain().text().getString()
                        + " but was Ka " + actual.ka() + " (" + actual.volume() + " mB) of " + actual.chain().text().getString());
    }

    private static <T> T expectOk(GameTestHelper helper, Outcome<T> outcome, String what) {
        if (outcome instanceof Outcome.Ok<T> ok) {
            return ok.value();
        }
        helper.fail(what + " should have succeeded but was blocked: " + ((Outcome.Blocked<T>) outcome).reason());
        return null;
    }

    private static <T> void expectBlocked(GameTestHelper helper, Outcome<T> outcome, Outcome.Reason reason, String what) {
        helper.assertTrue(outcome instanceof Outcome.Blocked<T> blocked && blocked.reason() == reason,
                what + " should be blocked with " + reason + " but was " + outcome);
    }

    private static LibationSlabBlockEntity slabWithWater(GameTestHelper helper, BlockPos pos) {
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
    private static void insertLibation(GameTestHelper helper, BlockPos pos, Libation libation) {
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
    private static void insertItem(GameTestHelper helper, BlockPos pos, ItemStack stack) {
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
     * A vessel tap facing east at the tap position, open, with the given role.
     */
    private static BlockState tap(boolean byproduct) {
        return BlockRegistry.VESSEL_TAP.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST)
                .setValue(BlockStateProperties.OPEN, true)
                .setValue(VesselTapBlock.BYPRODUCT, byproduct);
    }

    /**
     * Clicks the block with the stylus held by the sneaking player, as a use on the block would.
     */
    private static void sneakClick(GameTestHelper helper, Player player, ItemStack stylus, BlockPos pos) {
        BlockPos clicked = helper.absolutePos(pos);
        stylus.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false)));
    }
}
