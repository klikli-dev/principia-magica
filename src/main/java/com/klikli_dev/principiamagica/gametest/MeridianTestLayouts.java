// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.lamp.GlazedLampBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialCollectorBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.LensStandBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.LibationPrismBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.RelayMirrorBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.SplitterPrismBlock;
import com.klikli_dev.principiamagica.content.meridian.block.SplitterPrismBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticAim;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;

/**
 * Shared valid Meridian layouts for gametests: every optic is at least one empty block from the next and each ingredient
 * is followed by a real direction-changing bend. Used by the demo layouts and the ray rule tests so the geometry rules
 * are exercised by all meridian gametests.
 */
public final class MeridianTestLayouts {

    public static final OpticAim NORTH = new OpticAim(0, 3, false);
    public static final OpticAim NE = new OpticAim(2, 3, false);
    public static final OpticAim EAST = new OpticAim(4, 3, false);
    public static final OpticAim SOUTH = new OpticAim(8, 3, false);
    public static final OpticAim WEST = new OpticAim(12, 3, false);

    public static final Chain GLAZE = Chain.of(new Link(PrincipleRegistry.GLAZE, 1));
    public static final Chain SHARD = Chain.of(new Link(PrincipleRegistry.SHARD, 1));
    public static final Chain SILT_GLEAM = Chain.of(
            new Link(PrincipleRegistry.SILT, 1),
            new Link(PrincipleRegistry.GLEAM, 1));

    private MeridianTestLayouts() {
    }

    public record SinglePhaseLine(
            CelestialCollectorBlockEntity collector,
            LibationPrismBlockEntity prism,
            LensStandBlockEntity firstLens,
            LensStandBlockEntity secondLens
    ) {
    }

    public record TwoPhaseBranches(
            LibationPrismBlockEntity glazePrism,
            LensStandBlockEntity glassLens,
            LensStandBlockEntity brassLens,
            LibationPrismBlockEntity shardPrism,
            LensStandBlockEntity quartzLens
    ) {
    }

    /**
     * Demo layout (a): one Solar or Lunar collector, one Libation Prism, two ingredient Lens Stands, and a Relay Mirror
     * bend after each ingredient before the dais. Relative to the dais at y=0:
     * collector (-8, 0, 4), prism (-6, 0, 4), lens1 (-4, 0, 4), mirror1 (-2, 0, 4), lens2 (-2, 0, 2),
     * mirror2 (-2, 0, 0), dais (0, 0, 0). Fits well inside the 16x16 gametest structure and a 25x25 platform.
     */
    public static SinglePhaseLine placeSinglePhaseLine(
            GameTestHelper helper,
            BlockPos daisPos,
            boolean solar,
            Chain chain,
            ItemStack firstItem,
            ItemStack secondItem
    ) {
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get());

        BlockPos collectorPos = daisPos.offset(-8, 0, 4);
        BlockPos prismPos = daisPos.offset(-6, 0, 4);
        BlockPos firstLensPos = daisPos.offset(-4, 0, 4);
        BlockPos firstMirrorPos = daisPos.offset(-2, 0, 4);
        BlockPos secondLensPos = daisPos.offset(-2, 0, 2);
        BlockPos secondMirrorPos = daisPos.offset(-2, 0, 0);

        if (solar) {
            placeSunfireLamp(helper, collectorPos.north());
        } else {
            placeMoonveilLamp(helper, collectorPos.north());
        }
        placeCollector(helper, collectorPos, EAST);
        LibationPrismBlockEntity prism = placePrism(helper, prismPos, EAST, chain, 500);
        LensStandBlockEntity firstLens = placeLens(helper, firstLensPos, EAST, firstItem);
        placeMirror(helper, firstMirrorPos, NORTH);
        LensStandBlockEntity secondLens = placeLens(helper, secondLensPos, NORTH, secondItem);
        placeMirror(helper, secondMirrorPos, EAST);
        placeLitCenser(helper, daisPos.offset(2, 0, -2));
        return new SinglePhaseLine(helper.getBlockEntity(collectorPos, CelestialCollectorBlockEntity.class),
                prism, firstLens, secondLens);
    }

    /**
     * Places the two independent branches of demo layout (b) around the dais, without their collectors or splitter.
     * Relative to the dais:
     * <ul>
     *     <li>Glaze branch: prism (0,0,-6), lens GLASS (-2,0,-6), mirror (-4,0,-6) turning South, lens BRASS
     *     (-4,0,-4), mirror (-4,0,0) turning East to the dais. Two mirrors, the minimum for two ingredients.</li>
     *     <li>Shard branch: prism (2,0,-4), lens QUARTZ (2,0,-2), mirror (2,0,0) turning West to the dais. One
     *     mirror, the minimum for one ingredient.</li>
     * </ul>
     */
    public static TwoPhaseBranches placeTwoPhaseBranches(GameTestHelper helper, BlockPos daisPos) {
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get());

        // Glaze branch with two ingredients and a bend after each one.
        LibationPrismBlockEntity glazePrism = placePrism(helper, daisPos.offset(0, 0, -6), WEST, GLAZE, 500);
        LensStandBlockEntity glassLens = placeLens(helper, daisPos.offset(-2, 0, -6), WEST, Items.GLASS.getDefaultInstance());
        placeMirror(helper, daisPos.offset(-4, 0, -6), SOUTH);
        LensStandBlockEntity brassLens = placeLens(helper, daisPos.offset(-4, 0, -4), SOUTH,
                ItemRegistry.BRASS_INGOT.get().getDefaultInstance());
        placeMirror(helper, daisPos.offset(-4, 0, 0), EAST);

        // Shard branch with one ingredient and a bend after it.
        LibationPrismBlockEntity shardPrism = placePrism(helper, daisPos.offset(2, 0, -4), SOUTH, SHARD, 500);
        LensStandBlockEntity quartzLens = placeLens(helper, daisPos.offset(2, 0, -2), SOUTH, Items.QUARTZ.getDefaultInstance());
        placeMirror(helper, daisPos.offset(2, 0, 0), WEST);

        // Three lit censers keep Ma'at above the recipe's base Isfet so no random Isfet event can disturb a test.
        placeLitCenser(helper, daisPos.offset(-3, 0, 2));
        placeLitCenser(helper, daisPos.offset(3, 0, 1));
        placeLitCenser(helper, daisPos.offset(4, 0, -1));

        return new TwoPhaseBranches(glazePrism, glassLens, brassLens, shardPrism, quartzLens);
    }

    /**
     * Demo layout (b): one Solar collector at (-2, 0, -4) aimed East into a Splitter Prism at (0, 0, -4) aimed NE.
     * The splitter's North branch feeds the Glaze prism and its East branch feeds the Shard prism. Fits a 25x25
     * platform and the 16x16 gametest structure when the dais is placed near its centre.
     */
    public static TwoPhaseBranches placeSplitterTwoPhaseLayout(GameTestHelper helper, BlockPos daisPos) {
        TwoPhaseBranches branches = placeTwoPhaseBranches(helper, daisPos);
        BlockPos collectorPos = daisPos.offset(-2, 0, -4);
        placeSunfireLamp(helper, collectorPos.north());
        placeCollector(helper, collectorPos, EAST);
        placeSplitter(helper, daisPos.offset(0, 0, -4), NE, false);
        return branches;
    }

    /**
     * Same two branches fed by two separate Solar collectors. The Shard branch's collector is scanned before the
     * Glaze branch's collector, so matching must assign recipe steps independently of ray order.
     */
    public static TwoPhaseBranches placeSeparateCollectorTwoPhaseLayout(GameTestHelper helper, BlockPos daisPos) {
        TwoPhaseBranches branches = placeTwoPhaseBranches(helper, daisPos);
        // Glaze branch prism is at (0, 0, -6); feed it from the East so this collector is scanned second.
        BlockPos glazeCollectorPos = daisPos.offset(2, 0, -6);
        placeSunfireLamp(helper, glazeCollectorPos.north());
        placeCollector(helper, glazeCollectorPos, WEST);
        // Shard branch prism is at (2, 0, -4); feed it from the West so this collector is scanned first.
        BlockPos shardCollectorPos = daisPos.offset(0, 0, -4);
        placeSunfireLamp(helper, shardCollectorPos.north());
        placeCollector(helper, shardCollectorPos, EAST);
        return branches;
    }

    public static CelestialCollectorBlockEntity placeCollector(GameTestHelper helper, BlockPos pos, OpticAim aim) {
        helper.setBlock(pos, BlockRegistry.CELESTIAL_COLLECTOR.get());
        CelestialCollectorBlockEntity collector = helper.getBlockEntity(pos, CelestialCollectorBlockEntity.class);
        collector.setAim(aim);
        return collector;
    }

    public static LibationPrismBlockEntity placePrism(GameTestHelper helper, BlockPos pos, OpticAim aim, Chain chain, int volume) {
        helper.setBlock(pos, BlockRegistry.LIBATION_PRISM.get());
        LibationPrismBlockEntity prism = helper.getBlockEntity(pos, LibationPrismBlockEntity.class);
        prism.setAim(aim);
        prism.libationTank().set(Libation.ofVolume(chain, volume));
        return prism;
    }

    public static LensStandBlockEntity placeLens(GameTestHelper helper, BlockPos pos, OpticAim aim, ItemStack stack) {
        helper.setBlock(pos, BlockRegistry.LENS_STAND.get());
        LensStandBlockEntity lens = helper.getBlockEntity(pos, LensStandBlockEntity.class);
        lens.setAim(aim);
        if (!stack.isEmpty()) {
            lens.setItem(stack.copyWithCount(1));
        }
        return lens;
    }

    public static RelayMirrorBlockEntity placeMirror(GameTestHelper helper, BlockPos pos, OpticAim aim) {
        helper.setBlock(pos, BlockRegistry.RELAY_MIRROR.get());
        RelayMirrorBlockEntity mirror = helper.getBlockEntity(pos, RelayMirrorBlockEntity.class);
        mirror.setAim(aim);
        return mirror;
    }

    public static SplitterPrismBlockEntity placeSplitter(GameTestHelper helper, BlockPos pos, OpticAim aim, boolean combiner) {
        BlockState state = BlockRegistry.SPLITTER_PRISM.get().defaultBlockState()
                .setValue(SplitterPrismBlock.COMBINER, combiner);
        helper.setBlock(pos, state);
        SplitterPrismBlockEntity splitter = helper.getBlockEntity(pos, SplitterPrismBlockEntity.class);
        splitter.setAim(aim);
        return splitter;
    }

    public static void placeLitCenser(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegistry.CENSER.get().defaultBlockState()
                .setValue(BlockStateProperties.LIT, true));
    }

    public static void placeSunfireLamp(GameTestHelper helper, BlockPos pos) {
        ItemStack stack = new ItemStack(ItemRegistry.GLAZED_LAMP.get());
        stack.set(DataComponentRegistry.IMBUEMENT.get(), new Imbuement(List.of(
                new Link(PrincipleRegistry.FAIENCE, 1),
                new Link(PrincipleRegistry.ASH, 1))));
        helper.setBlock(pos, BlockRegistry.GLAZED_LAMP.get().defaultBlockState().setValue(BlockStateProperties.LIT, true));
        if (helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof GlazedLampBlockEntity lamp) {
            lamp.setImbuement(stack.get(DataComponentRegistry.IMBUEMENT.get()));
        }
    }

    public static void placeMoonveilLamp(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegistry.MOONVEIL_LAMP.get().defaultBlockState().setValue(BlockStateProperties.LIT, true));
    }
}
