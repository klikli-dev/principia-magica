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
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselPass;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

    // --- helpers ---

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

    /**
     * A vessel tap facing east at the tap position, open.
     */
    private static BlockState tap() {
        return BlockRegistry.VESSEL_TAP.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST)
                .setValue(BlockStateProperties.OPEN, true);
    }
}
