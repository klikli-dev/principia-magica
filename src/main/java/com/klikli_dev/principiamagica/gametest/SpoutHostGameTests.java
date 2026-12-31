// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.spout.LibationSpoutBlock;
import com.klikli_dev.principiamagica.content.libation.spout.SpoutHostKind;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlock;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Gametests of the libation spout on its hosts: the slab and the imbuing trough. The trough's spout drains only the leftover libation that
 * its item cannot use, and the spout takes the kind of its host when it is placed and when the host is replaced.
 */
public class SpoutHostGameTests {

    private static final BlockPos ORIGIN = new BlockPos(3, 2, 3);
    /**
     * The spout east of the host, and the storage jar below it, which the spout drains into.
     */
    private static final BlockPos SPOUT = ORIGIN.east();
    private static final BlockPos JAR = SPOUT.below();

    /**
     * A trough with a tablet and Shard and Sap twice, which the tablet cannot use, drains its leftover through an open spout into the jar below.
     */
    public static void spoutDrainsLeftoverFromTrough(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = placeTrough(helper);
        trough.libationTank().fill(Libation.ofVolume(shardSapTwice(), 300), false);
        placeSpout(helper, SpoutHostKind.TROUGH);
        helper.setBlock(JAR, BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        ContainerGameTests.insertItem(helper, ORIGIN, new ItemStack(ItemRegistry.AXIOM_TABLET.get()));

        helper.runAfterDelay(20, () -> {
            helper.assertTrue(trough.holdsOtherLibation(), "The trough should hold leftover libation for its tablet");
            helper.runAfterDelay(300, () -> {
                helper.assertTrue(jar(helper).libationTank().volume() > 0,
                        "The open spout should drain the leftover into the jar, the jar holds " + jar(helper).libationTank().libation());
                helper.assertTrue(trough.libationTank().volume() < 300, "The trough should lose its leftover, holds " + trough.libationTank().libation());
                helper.succeed();
            });
        });
    }

    /**
     * A trough with a tablet and the Shard Sap that the tablet can use keeps its libation: the open spout holds it back, and the jar below
     * stays empty while the tablet imbues.
     */
    public static void spoutHoldsUsableTroughLibation(GameTestHelper helper) {
        ImbuingTroughBlockEntity trough = placeTrough(helper);
        trough.libationTank().fill(Libation.ofVolume(shardSap(), 300), false);
        placeSpout(helper, SpoutHostKind.TROUGH);
        helper.setBlock(JAR, BlockRegistry.STORAGE_JAR.get().defaultBlockState());
        ContainerGameTests.insertItem(helper, ORIGIN, new ItemStack(ItemRegistry.AXIOM_TABLET.get()));

        helper.runAfterDelay(20, () -> {
            helper.assertTrue(!trough.holdsOtherLibation(), "Shard Sap should be usable for the tablet, the trough holds other libation");
            helper.runAfterDelay(300, () -> {
                helper.assertTrue(jar(helper).libationTank().isEmpty(),
                        "A spout should not drain the libation the tablet uses, the jar holds " + jar(helper).libationTank().libation());
                helper.succeed();
            });
        });
    }

    /**
     * The spout takes the kind of its host when it is placed with the item: on a trough it is the trough kind, on a slab the slab kind, and
     * it is open. Broken, it leaves the cell, and placed again it takes the kind of its new host.
     */
    public static void spoutPlacementFollowsHost(GameTestHelper helper) {
        placeTrough(helper);
        placeSpoutByItem(helper, ORIGIN);
        helper.assertBlockProperty(SPOUT, LibationSpoutBlock.HOST, SpoutHostKind.TROUGH);
        helper.assertBlockProperty(SPOUT, BlockStateProperties.OPEN, true);
        helper.assertBlockProperty(SPOUT, BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);

        helper.setBlock(SPOUT, Blocks.AIR.defaultBlockState());
        helper.assertTrue(helper.getBlockState(SPOUT).isAir(), "The broken spout should leave its cell");

        helper.setBlock(ORIGIN, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        placeSpoutByItem(helper, ORIGIN);
        helper.assertBlockProperty(SPOUT, LibationSpoutBlock.HOST, SpoutHostKind.SLAB);
        helper.succeed();
    }

    /**
     * The trough's wall has a notch on each side where a spout stands: a spout on the east and one on the north notch those two sides only,
     * and breaking the east spout closes its notch again while the north one stays.
     */
    public static void troughNotchFollowsSpouts(GameTestHelper helper) {
        placeTrough(helper);
        placeSpoutByItem(helper, ORIGIN, Direction.EAST);
        helper.assertBlockProperty(ORIGIN, ImbuingTroughBlock.SPOUT_EAST, true);
        helper.assertBlockProperty(ORIGIN, ImbuingTroughBlock.SPOUT_NORTH, false);
        helper.assertBlockProperty(ORIGIN, ImbuingTroughBlock.SPOUT_SOUTH, false);
        helper.assertBlockProperty(ORIGIN, ImbuingTroughBlock.SPOUT_WEST, false);

        placeSpoutByItem(helper, ORIGIN, Direction.NORTH);
        helper.assertBlockProperty(ORIGIN, ImbuingTroughBlock.SPOUT_NORTH, true);
        helper.assertBlockProperty(ORIGIN, ImbuingTroughBlock.SPOUT_EAST, true);

        helper.setBlock(SPOUT, Blocks.AIR.defaultBlockState());
        helper.assertBlockProperty(ORIGIN, ImbuingTroughBlock.SPOUT_EAST, false);
        helper.assertBlockProperty(ORIGIN, ImbuingTroughBlock.SPOUT_NORTH, true);
        helper.succeed();
    }

    /**
     * A spout stays on its host when the host is replaced by a slab: its neighbour changes, so it takes the kind of the new host.
     */
    public static void spoutFollowsReplacedHost(GameTestHelper helper) {
        placeTrough(helper);
        placeSpout(helper, SpoutHostKind.TROUGH);

        helper.setBlock(ORIGIN, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        helper.runAfterDelay(2, () -> {
            helper.assertBlockProperty(SPOUT, LibationSpoutBlock.HOST, SpoutHostKind.SLAB);
            helper.succeed();
        });
    }

    // --- helpers ---

    private static ImbuingTroughBlockEntity placeTrough(GameTestHelper helper) {
        ImbuingTroughBlock.place(helper.getLevel(), helper.absolutePos(ORIGIN), Direction.NORTH);
        return helper.getBlockEntity(ORIGIN, ImbuingTroughBlockEntity.class);
    }

    /**
     * An open spout of the kind, facing east onto the host at the origin.
     */
    private static void placeSpout(GameTestHelper helper, SpoutHostKind kind) {
        BlockState spout = BlockRegistry.LIBATION_SPOUT.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST)
                .setValue(BlockStateProperties.OPEN, true)
                .setValue(LibationSpoutBlock.HOST, kind);
        helper.setBlock(SPOUT, spout);
    }

    /**
     * Places the spout item on the east face of the host at pos, the way a player does, so the spout takes its placement state.
     */
    private static void placeSpoutByItem(GameTestHelper helper, BlockPos host) {
        placeSpoutByItem(helper, host, Direction.EAST);
    }

    /**
     * Places the spout item on the face of the host at pos, the way a player does.
     */
    private static void placeSpoutByItem(GameTestHelper helper, BlockPos host, Direction face) {
        LibationGameTests.useItemOnHost(helper, host, face, new ItemStack(ItemRegistry.LIBATION_SPOUT.get()));
    }

    private static VesselBlockEntity jar(GameTestHelper helper) {
        return helper.getBlockEntity(JAR, VesselBlockEntity.class);
    }

    /**
     * Shard and Sap twice: its core is not the Shard and Sap that the tablet's axiom needs.
     */
    private static Chain shardSapTwice() {
        return Chain.of(l("shard"), l("sap", 2));
    }

    /**
     * Shard and Sap, the chain the tablet imbues.
     */
    private static Chain shardSap() {
        return Chain.of(l("shard"), l("sap"));
    }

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
}
