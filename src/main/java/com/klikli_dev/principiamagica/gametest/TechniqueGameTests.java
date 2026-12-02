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
import com.klikli_dev.principiamagica.content.chain.Technique;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.LibationFlow;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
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

/**
 * Gametests of the techniques: the balanced union of the Wabet Basin, the Libation Slab top-up, the tap, and the copper stylus gesture
 * that cycles the technique. The pure chain examples of the techniques come first.
 */
public class TechniqueGameTests {

    private static final BlockPos ORIGIN = new BlockPos(3, 2, 3);
    /**
     * The tap east of the vessel at the origin, with the storage jar below it as the drain target.
     */
    private static final BlockPos TAP = ORIGIN.east();

    // --- pure chain examples ---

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

    // --- world ---

    /**
     * The Wabet Basin in light, balanced: the Shard stays in the basin, the Silt remnant leaves as the byproduct, 80 mB, and settles into
     * the dregs jar below the basin.
     */
    public static void basinBalancedDrawsRemnant(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        helper.setBlock(ORIGIN.above(), Blocks.GLOWSTONE);
        helper.setBlock(ORIGIN.below(), BlockRegistry.DREGS_JAR.get().defaultBlockState());
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        VesselBlockEntity jar = vessel(helper, ORIGIN.below());
        LightSettle.then(helper, ORIGIN.above(), LibationFlow.FULL_LIGHT, () -> {
            basin.setTechnique(Technique.BALANCED);
            basin.libationTank().fill(Libation.ofVolume(Chain.of(l("silt", 2), l("ash")), 100), false);

            helper.runAfterDelay(130, () -> {
                expectLibation(helper, basin.libationTank().libation(), lib(160, l("shard")), "balanced main in the basin");
                expectLibation(helper, jar.libationTank().libation(), lib(80, l("silt")), "balanced byproduct in the dregs jar");
                helper.succeed();
            });
        });
    }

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
     * A tap drains the libation of the Basin into the storage jar below the tap. The Basin is not lit, so it keeps its contents
     * until the tap has drained them all.
     */
    public static void tapDrainsMainLibation(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        basin.libationTank().fill(Libation.ofVolume(Chain.of(l("silt"), l("ash")), 100), false);
        // The jar goes in first: a neighbour update would close the unpowered valve of a tap placed before it
        helper.setBlock(TAP.below(), BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        helper.setBlock(TAP, tap());

        helper.runAfterDelay(400, () -> {
            VesselBlockEntity jar = vessel(helper, TAP.below());
            helper.assertTrue(basin.libationTank().isEmpty(), "The tap should drain the basin, still holds " + basin.libationTank().libation());
            expectLibation(helper, jar.libationTank().libation(), lib(200, l("silt"), l("ash")), "drained libation in the storage jar");
            helper.succeed();
        });
    }

    /**
     * Sneaking with the stylus on the Wabet Basin cycles its technique between standard and balanced, and an item in the off hand does
     * nothing to it.
     */
    public static void stylusCyclesTechnique(GameTestHelper helper) {
        helper.setBlock(ORIGIN, BlockRegistry.WABET_BASIN.get().defaultBlockState());
        VesselBlockEntity basin = vessel(helper, ORIGIN);
        Player player = helper.makeMockServerPlayerInLevel();
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.FLINT));
        player.setShiftKeyDown(true);

        helper.assertTrue(basin.technique() == Technique.STANDARD, "The basin should start with the standard technique");
        sneakClick(helper, player, stylus, ORIGIN);
        helper.assertTrue(basin.technique() == Technique.BALANCED, "A sneaking click should cycle to balanced, is " + basin.technique());
        sneakClick(helper, player, stylus, ORIGIN);
        helper.assertTrue(basin.technique() == Technique.STANDARD, "A second click should cycle back to standard, is " + basin.technique());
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

    /**
     * Clicks the block with the stylus held by the sneaking player, as a use on the block would.
     */
    private static void sneakClick(GameTestHelper helper, Player player, ItemStack stylus, BlockPos pos) {
        BlockPos clicked = helper.absolutePos(pos);
        stylus.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false)));
    }
}
