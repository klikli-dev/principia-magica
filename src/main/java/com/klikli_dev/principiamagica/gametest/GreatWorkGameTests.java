// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.meridian.block.LensStandBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.LibationPrismBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlock;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianObeliskBlock;
import com.klikli_dev.principiamagica.content.meridian.block.RelayMirrorBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.optics.MeridianBalance;
import com.klikli_dev.principiamagica.content.meridian.optics.MeridianFault;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticAim;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalNetwork;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalTrace;
import com.klikli_dev.principiamagica.content.meridian.recipe.MeridianRecipe;
import com.klikli_dev.principiamagica.content.meridian.recipe.MeridianStep;
import com.klikli_dev.principiamagica.content.meridian.recipe.SkyRequirement;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Gametests for PRINCIPIA-101: Electrum Aperture Dais upgrade, Electrum Obelisks, low-loss Electrum Relay Mirrors,
 * T3 Electrum Libation Prisms, stack-capable Projection with byproducts, 6-step Great Work rite,
 * and SOLAR_AND_LUNAR sky gating.
 */
public class GreatWorkGameTests {

    private static Link link(Holder<Principle> principle, int mult) {
        return new Link(principle, mult);
    }

    private static void placeObeliskStack(GameTestHelper helper, BlockPos basePos) {
        for (int y = 0; y < 3; y++) {
            helper.setBlock(basePos.above(y), BlockRegistry.ELECTRUM_OBELISK.get().defaultBlockState()
                    .setValue(MeridianObeliskBlock.FORM, y == 0 ? MeridianObeliskBlock.Form.BASE
                            : (y == 2 ? MeridianObeliskBlock.Form.CAP : MeridianObeliskBlock.Form.SHAFT)));
        }
    }

    /**
     * Places a 4-branch converging SOLAR_AND_LUNAR optical layout for Projection (Iron -> Gold):
     * - West Solar (y=0): ALABASTER + Glowstone Dust
     * - North Solar (y=0): FAIENCE + Quartz
     * - East Lunar (y=0): MARROW + Coal
     * - South Lunar (y=2): BRINE + Lapis Lazuli
     */
    private static void placeRoofedCollector(GameTestHelper helper, BlockPos pos, OpticAim aim, boolean solar) {
        helper.setBlock(pos.above(), Blocks.STONE);
        if (solar) {
            MeridianTestLayouts.placeSunfireLamp(helper, pos.north());
        } else {
            MeridianTestLayouts.placeMoonveilLamp(helper, pos.north());
        }
        MeridianTestLayouts.placeCollector(helper, pos, aim);
    }

    private static void placeAimedMirror(GameTestHelper helper, BlockPos mirrorPos, BlockPos daisPos) {
        Vec3 from = Vec3.atLowerCornerOf(helper.absolutePos(mirrorPos)).add(0.5, 0.85, 0.5);
        Vec3 to = Vec3.atLowerCornerOf(helper.absolutePos(daisPos)).add(0.5, 1.35, 0.5);
        MeridianTestLayouts.placeMirror(helper, mirrorPos, OpticAim.aimAt(from, to, false));
    }

    private static List<LibationPrismBlockEntity> placeFourBranchLayout(GameTestHelper helper, BlockPos daisPos, boolean allSolar) {
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get().defaultBlockState().setValue(MeridianDaisBlock.GREAT_WORK, true));
        placeObeliskStack(helper, daisPos.offset(5, 0, 5));
        placeObeliskStack(helper, daisPos.offset(-5, 0, -5));
        MeridianTestLayouts.placeLitCenser(helper, daisPos.offset(-4, 0, 4));
        MeridianTestLayouts.placeLitCenser(helper, daisPos.offset(4, 0, -4));

        // Arm 1 (West, Solar): z=2 -> mirror(-2,0,2) N -> mirror(-2,0,0) E -> dais
        placeRoofedCollector(helper, daisPos.offset(-8, 0, 2), MeridianTestLayouts.EAST, true);
        LibationPrismBlockEntity p1 = MeridianTestLayouts.placePrism(helper, daisPos.offset(-6, 0, 2), MeridianTestLayouts.EAST,
                Chain.of(link(PrincipleRegistry.ALABASTER, 1)), 2000);
        MeridianTestLayouts.placeLens(helper, daisPos.offset(-4, 0, 2), MeridianTestLayouts.EAST, Items.GLOWSTONE_DUST.getDefaultInstance());
        MeridianTestLayouts.placeMirror(helper, daisPos.offset(-2, 0, 2), MeridianTestLayouts.NORTH);
        MeridianTestLayouts.placeMirror(helper, daisPos.offset(-2, 0, 0), MeridianTestLayouts.EAST);

        // Arm 2 (North, Solar): x=2 -> mirror(2,0,-2) W -> mirror(0,0,-2) S -> dais
        placeRoofedCollector(helper, daisPos.offset(2, 0, -8), MeridianTestLayouts.SOUTH, true);
        LibationPrismBlockEntity p2 = MeridianTestLayouts.placePrism(helper, daisPos.offset(2, 0, -6), MeridianTestLayouts.SOUTH,
                Chain.of(link(PrincipleRegistry.FAIENCE, 1)), 2000);
        MeridianTestLayouts.placeLens(helper, daisPos.offset(2, 0, -4), MeridianTestLayouts.SOUTH, Items.QUARTZ.getDefaultInstance());
        MeridianTestLayouts.placeMirror(helper, daisPos.offset(2, 0, -2), MeridianTestLayouts.WEST);
        MeridianTestLayouts.placeMirror(helper, daisPos.offset(0, 0, -2), MeridianTestLayouts.SOUTH);

        // Arm 3 (East, Lunar or Solar): z=2 -> mirror(2,0,2) N -> mirror(2,0,0) W -> dais
        placeRoofedCollector(helper, daisPos.offset(8, 0, 2), MeridianTestLayouts.WEST, allSolar);
        LibationPrismBlockEntity p3 = MeridianTestLayouts.placePrism(helper, daisPos.offset(6, 0, 2), MeridianTestLayouts.WEST,
                Chain.of(link(PrincipleRegistry.MARROW, 1)), 2000);
        MeridianTestLayouts.placeLens(helper, daisPos.offset(4, 0, 2), MeridianTestLayouts.WEST, Items.COAL.getDefaultInstance());
        MeridianTestLayouts.placeMirror(helper, daisPos.offset(2, 0, 2), MeridianTestLayouts.NORTH);
        MeridianTestLayouts.placeMirror(helper, daisPos.offset(2, 0, 0), MeridianTestLayouts.WEST);

        // Arm 4 (South, y=+2, Lunar or Solar): mirror(0,2,2) auto-aimed down-North at dais
        BlockPos sBase = daisPos.offset(0, 2, 0);
        placeRoofedCollector(helper, sBase.offset(0, 0, 8), MeridianTestLayouts.NORTH, allSolar);
        LibationPrismBlockEntity p4 = MeridianTestLayouts.placePrism(helper, sBase.offset(0, 0, 6), MeridianTestLayouts.NORTH,
                Chain.of(link(PrincipleRegistry.BRINE, 1)), 2000);
        MeridianTestLayouts.placeLens(helper, sBase.offset(0, 0, 4), MeridianTestLayouts.NORTH, Items.LAPIS_LAZULI.getDefaultInstance());
        placeAimedMirror(helper, sBase.offset(0, 0, 2), daisPos);
        return List.of(p1, p2, p3, p4);
    }

    static void awaitNoSky(GameTestHelper helper, List<BlockPos> collectorPositions, Runnable then) {
        awaitNoSky(helper, collectorPositions, then, 0);
    }

    private static void awaitNoSky(GameTestHelper helper, List<BlockPos> collectorPositions, Runnable then, int waited) {
        boolean allRoofed = true;
        for (BlockPos pos : collectorPositions) {
            if (helper.getLevel().canSeeSky(helper.absolutePos(pos).above())) {
                allRoofed = false;
                break;
            }
        }
        if (allRoofed) {
            then.run();
            return;
        }
        if (waited >= LightSettle.MAX_WAIT_TICKS) {
            helper.fail("Sky light above roofed collectors did not settle after " + waited + " ticks");
            return;
        }
        helper.runAfterDelay(1, () -> awaitNoSky(helper, collectorPositions, then, waited + 1));
    }

    private static List<BlockPos> fourBranchCollectors(BlockPos daisPos) {
        return List.of(
                daisPos.offset(-8, 0, 2),
                daisPos.offset(2, 0, -8),
                daisPos.offset(8, 0, 2),
                daisPos.offset(0, 2, 8)
        );
    }

    private static List<BlockPos> sixBranchCollectors(BlockPos daisPos) {
        return List.of(
                daisPos.offset(-8, 0, 2),
                daisPos.offset(2, 0, -8),
                daisPos.offset(8, 0, 2),
                daisPos.offset(0, 2, 8),
                daisPos.offset(-8, 2, 0),
                daisPos.offset(8, 2, 0)
        );
    }

    public static void electrumApertureUpgradesAndGates(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = new BlockPos(10, 2, 10);
        placeFourBranchLayout(helper, daisPos, false);
        // Revert Dais to non-upgraded first
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get().defaultBlockState().setValue(MeridianDaisBlock.GREAT_WORK, false));
        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(Items.IRON_INGOT, 2));

        awaitNoSky(helper, fourBranchCollectors(daisPos), () -> {
            dais.surveyNow(level);
            helper.assertTrue(!dais.isGreatWork(), "Dais should start without Electrum Aperture");
            helper.assertTrue(dais.faults().contains(MeridianFault.REQUIRES_ELECTRUM_APERTURE),
                    "Unupgraded Dais should report REQUIRES_ELECTRUM_APERTURE, got " + dais.faults());
            helper.assertTrue(!dais.tryActivate(level, null), "Great Work recipe must not start without Electrum Aperture");

            // Install Electrum Aperture via useItemOn
            ServerPlayer player = MockPlayers.serverPlayer(helper);
            player.setGameMode(GameType.SURVIVAL);
            ItemStack aperture = new ItemStack(ItemRegistry.ELECTRUM_APERTURE.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, aperture);
            dais.useItemOn(aperture, player, InteractionHand.MAIN_HAND);

            helper.assertTrue(dais.isGreatWork(), "Dais should be upgraded after applying Electrum Aperture");
            helper.assertTrue(aperture.isEmpty(), "Electrum Aperture should be consumed on install");
            helper.assertTrue(!dais.faults().contains(MeridianFault.REQUIRES_ELECTRUM_APERTURE),
                    "Fault should clear after installing Electrum Aperture, got " + dais.faults());
            helper.assertTrue(dais.canStart(), "Upgraded Dais should be ready to start Projection");
            helper.succeed();
        });
    }

    public static void electrumObelisksBoostBalance(GameTestHelper helper) {
        BlockPos daisPos = new BlockPos(8, 2, 8);
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get());
        MeridianBalance base = MeridianBalance.evaluate(helper.getLevel(), helper.absolutePos(daisPos), OpticalNetwork.EMPTY, 0);

        placeObeliskStack(helper, daisPos.offset(3, 0, 0));
        placeObeliskStack(helper, daisPos.offset(-3, 0, 0));
        MeridianBalance boosted = MeridianBalance.evaluate(helper.getLevel(), helper.absolutePos(daisPos), OpticalNetwork.EMPTY, 0);

        helper.assertTrue(boosted.electrumObeliskPairs() == 1, "Expected 1 Electrum Obelisk pair, got " + boosted.electrumObeliskPairs());
        helper.assertTrue(boosted.maat() == base.maat() + 4.0F,
                "Expected +4.0 Ma'at from Electrum pair, base=" + base.maat() + " boosted=" + boosted.maat());
        helper.assertTrue(boosted.speedMultiplier() > base.speedMultiplier(), "Expected higher speedMultiplier");
        helper.assertTrue(boosted.kaMultiplier() < base.kaMultiplier(), "Expected lower kaMultiplier");
        helper.succeed();
    }

    public static void electrumRelayMirrorLowLoss(GameTestHelper helper) {
        BlockPos daisPos = new BlockPos(10, 2, 4);
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get());
        BlockPos collectorPos = daisPos.offset(-6, 0, 0);
        BlockPos mirrorPos = daisPos.offset(-3, 0, 0);
        MeridianTestLayouts.placeSunfireLamp(helper, collectorPos.north());
        MeridianTestLayouts.placeCollector(helper, collectorPos, MeridianTestLayouts.EAST);

        helper.setBlock(mirrorPos, BlockRegistry.RELAY_MIRROR.get());
        RelayMirrorBlockEntity standard = helper.getBlockEntity(mirrorPos, RelayMirrorBlockEntity.class);
        standard.setAim(MeridianTestLayouts.EAST);
        OpticalNetwork stdNet = OpticalTrace.survey(helper.getLevel(), helper.absolutePos(daisPos));
        float stdIntensity = stdNet.branches().getFirst().finalIntensity();

        helper.setBlock(mirrorPos, BlockRegistry.ELECTRUM_RELAY_MIRROR.get());
        RelayMirrorBlockEntity electrum = helper.getBlockEntity(mirrorPos, RelayMirrorBlockEntity.class);
        electrum.setAim(MeridianTestLayouts.EAST);
        OpticalNetwork elecNet = OpticalTrace.survey(helper.getLevel(), helper.absolutePos(daisPos));
        float elecIntensity = elecNet.branches().getFirst().finalIntensity();

        helper.assertTrue(elecIntensity > stdIntensity,
                "Electrum Relay Mirror should lose less light than standard mirror: electrum=" + elecIntensity + " standard=" + stdIntensity);
        helper.succeed();
    }

    public static void electrumLibationPrismHoldsT3Limits(GameTestHelper helper) {
        Chain t3Chain = Chain.of(
                link(PrincipleRegistry.SILT, 8),
                link(PrincipleRegistry.ASH, 1),
                link(PrincipleRegistry.SAP, 1),
                link(PrincipleRegistry.GLEAM, 1),
                link(PrincipleRegistry.GLAZE, 1),
                link(PrincipleRegistry.KOHL, 1),
                link(PrincipleRegistry.SHARD, 1),
                link(PrincipleRegistry.LOAM, 1));
        Libation big = Libation.ofVolume(t3Chain, 32000);

        BlockPos stdPos = new BlockPos(2, 2, 2);
        BlockPos elecPos = new BlockPos(4, 2, 2);
        helper.setBlock(stdPos, BlockRegistry.LIBATION_PRISM.get());
        helper.setBlock(elecPos, BlockRegistry.ELECTRUM_LIBATION_PRISM.get());

        LibationPrismBlockEntity stdPrism = helper.getBlockEntity(stdPos, LibationPrismBlockEntity.class);
        LibationPrismBlockEntity elecPrism = helper.getBlockEntity(elecPos, LibationPrismBlockEntity.class);

        helper.assertTrue(stdPrism.libationTank().fill(big, false).isEmpty(),
                "Standard T2 Libation Prism must refuse T3 8-link x8 32000mB chain");
        helper.assertTrue(elecPrism.libationTank().fill(big, false).volume() == 32000,
                "Electrum T3 Libation Prism must accept full 32000mB T3 chain");
        helper.succeed();
    }

    public static void stackProjectionAndByproduct(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = new BlockPos(10, 2, 10);
        List<LibationPrismBlockEntity> prisms = placeFourBranchLayout(helper, daisPos, false);
        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        // 5 Iron Ingots -> batch 2 (consumes 4, leaves 1 leftover Iron Ingot), outputs 2 Gold Ingots + 2 Iron Nuggets.
        dais.setItem(new ItemStack(Items.IRON_INGOT, 5));

        awaitNoSky(helper, fourBranchCollectors(daisPos), () -> {
            dais.surveyNow(level);
            helper.assertTrue(dais.tryActivate(level, null), "Expected stack projection_iron_to_gold to start");

            helper.runAfterDelay(460, () -> {
                ItemStack out = dais.getItem();
                helper.assertTrue(out.is(Items.GOLD_INGOT) && out.getCount() == 2,
                        "Expected 2x Gold Ingot on Dais, got " + out);
                BlockPos abs = helper.absolutePos(daisPos);
                List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(3.0));
                int ironLeftover = drops.stream().filter(e -> e.getItem().is(Items.IRON_INGOT)).mapToInt(e -> e.getItem().getCount()).sum();
                int nuggets = drops.stream().filter(e -> e.getItem().is(Items.IRON_NUGGET)).mapToInt(e -> e.getItem().getCount()).sum();
                helper.assertTrue(ironLeftover == 1, "Expected 1 leftover Iron Ingot dropped, got " + ironLeftover);
                helper.assertTrue(nuggets == 2, "Expected 2 Iron Nugget byproducts dropped, got " + nuggets);
                helper.assertTrue(!prisms.isEmpty(), "Prisms should exist");
                helper.succeed();
            });
        });
    }

    public static void sixStepGreatWorkRite(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = new BlockPos(10, 2, 10);
        placeFourBranchLayout(helper, daisPos, false);
        // Add second Electrum Obelisk pair for minElectrumObelisks = 2
        placeObeliskStack(helper, daisPos.offset(5, 0, -5));
        placeObeliskStack(helper, daisPos.offset(-5, 0, 5));
        // Replace Arm 1 lens item with Electrum Ingot, Arm 2 lens with Lapis, Arm 3 lens with Amethyst, Arm 4 lens with Obsidian
        helper.getBlockEntity(daisPos.offset(-4, 0, 2), LensStandBlockEntity.class)
                .setItem(ItemRegistry.ELECTRUM_INGOT.get().getDefaultInstance());
        helper.getBlockEntity(daisPos.offset(2, 0, -4), LensStandBlockEntity.class)
                .setItem(Items.LAPIS_LAZULI.getDefaultInstance());
        helper.getBlockEntity(daisPos.offset(4, 0, 2), LensStandBlockEntity.class)
                .setItem(Items.AMETHYST_SHARD.getDefaultInstance());
        helper.getBlockEntity(daisPos.offset(0, 2, 6), LibationPrismBlockEntity.class)
                .libationTank().set(Libation.ofVolume(Chain.of(link(PrincipleRegistry.VEIL, 1)), 2000));
        helper.getBlockEntity(daisPos.offset(0, 2, 4), LensStandBlockEntity.class)
                .setItem(Items.OBSIDIAN.getDefaultInstance());

        // Branch 5 (Solar, y=2 West): KYPHI + Glowstone Dust
        BlockPos wBase = daisPos.offset(0, 2, 0);
        placeRoofedCollector(helper, wBase.offset(-8, 0, 0), MeridianTestLayouts.EAST, true);
        MeridianTestLayouts.placePrism(helper, wBase.offset(-6, 0, 0), MeridianTestLayouts.EAST,
                Chain.of(link(PrincipleRegistry.KYPHI, 1)), 2000);
        MeridianTestLayouts.placeLens(helper, wBase.offset(-4, 0, 0), MeridianTestLayouts.EAST, Items.GLOWSTONE_DUST.getDefaultInstance());
        placeAimedMirror(helper, wBase.offset(-2, 0, 0), daisPos);

        // Branch 6 (Solar, y=2 East): STELE + Quartz
        placeRoofedCollector(helper, wBase.offset(8, 0, 0), MeridianTestLayouts.WEST, true);
        MeridianTestLayouts.placePrism(helper, wBase.offset(6, 0, 0), MeridianTestLayouts.WEST,
                Chain.of(link(PrincipleRegistry.STELE, 1)), 2000);
        MeridianTestLayouts.placeLens(helper, wBase.offset(4, 0, 0), MeridianTestLayouts.WEST, Items.QUARTZ.getDefaultInstance());
        placeAimedMirror(helper, wBase.offset(2, 0, 0), daisPos);

        // No shipped recipe has six steps anymore, so this test registers an ephemeral six-step T3 recipe for its run only.
        MeridianRecipe testRecipe = new MeridianRecipe(
                Ingredient.of(ItemRegistry.AXIOM_TABLET.get()),
                List.of(
                        new MeridianStep(Chain.of(link(PrincipleRegistry.ALABASTER, 1)),
                                200, List.of(Ingredient.of(ItemRegistry.ELECTRUM_INGOT.get())), 0.40F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.FAIENCE, 1)),
                                200, List.of(Ingredient.of(Items.LAPIS_LAZULI)), 0.40F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.KYPHI, 1)),
                                200, List.of(Ingredient.of(Items.GLOWSTONE_DUST)), 0.40F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.STELE, 1)),
                                200, List.of(Ingredient.of(Items.QUARTZ)), 0.40F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.MARROW, 1)),
                                200, List.of(Ingredient.of(Items.AMETHYST_SHARD)), 0.40F),
                        new MeridianStep(Chain.of(link(PrincipleRegistry.VEIL, 1)),
                                200, List.of(Ingredient.of(Items.OBSIDIAN)), 0.40F)
                ),
                SkyRequirement.SOLAR_AND_LUNAR, 12, 140,
                Optional.of(new ItemStackTemplate(ItemRegistry.AEGIS_OF_MAAT.get(), 1)), Optional.empty(),
                1, false, Optional.empty(), true, 2);
        injectTestRecipe(helper, testRecipe);

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(ItemRegistry.AXIOM_TABLET.get()));
        awaitNoSky(helper, sixBranchCollectors(daisPos), () -> {
            dais.surveyNow(level);
            helper.assertTrue(dais.tryActivate(level, null), "Expected 6-step Great Work rite to start, faults=" + dais.faults());

            helper.runAfterDelay(820, () -> {
                ItemStack out = dais.getItem();
                helper.assertTrue(out.is(ItemRegistry.AEGIS_OF_MAAT.get()),
                        "Expected Aegis of Ma'at output, got " + out);
                helper.succeed();
            });
        });
    }

    /**
     * Adds a recipe to the server's recipe manager for this test only, restoring the original map when the test ends.
     */
    private static void injectTestRecipe(GameTestHelper helper, MeridianRecipe recipe) {
        RecipeManager manager = helper.getLevel().getServer().getRecipeManager();
        RecipeMap original = manager.recipeMap();
        ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc("meridian/test_six_step_rite"));
        List<RecipeHolder<?>> holders = new ArrayList<>(original.values());
        holders.add(new RecipeHolder<>(key, recipe));
        replaceRecipeMap(manager, RecipeMap.create(holders));
        MockPlayers.onTestEnd(helper, () -> replaceRecipeMap(manager, original));
    }

    private static void replaceRecipeMap(RecipeManager manager, RecipeMap recipeMap) {
        try {
            Field field = RecipeManager.class.getDeclaredField("recipes");
            field.setAccessible(true);
            field.set(manager, recipeMap);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("RecipeManager does not expose its recipe map", exception);
        }
    }

    public static void solarAndLunarRejectsSolarOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = new BlockPos(10, 2, 10);
        placeFourBranchLayout(helper, daisPos, true);
        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(Items.IRON_INGOT, 2));
        awaitNoSky(helper, fourBranchCollectors(daisPos), () -> {
            dais.surveyNow(level);
            helper.assertTrue(!dais.canStart(), "SOLAR_AND_LUNAR recipe must not be ready on all-Solar beams");
            helper.assertTrue(!dais.tryActivate(level, null), "SOLAR_AND_LUNAR recipe must refuse an all-Solar setup");
            helper.succeed();
        });
    }
}
