// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.libation.lamp.GlazedLampBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialCollectorBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.LensStandBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.LibationPrismBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianObeliskBlock;
import com.klikli_dev.principiamagica.content.meridian.block.RelayMirrorBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.optics.MeridianBalance;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticAim;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticHelper;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalNetwork;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalTrace;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Gametests for the Meridian Dais T2/T3 optical crafting system: look-direction aiming & locking,
 * ordered chain-path routing on valid bent layouts, Solar and Lunar lighting, symmetry & obelisk Ma'at balance, and
 * Refraction Slip recovery.
 */
public class MeridianGameTests {

    private static final OpticAim EAST_LEVEL = MeridianTestLayouts.EAST;
    private static final OpticAim WEST_LEVEL = MeridianTestLayouts.WEST;

    public static void opticAimSnapsAndLocks(GameTestHelper helper) {
        OpticAim east = OpticAim.fromLookVector(new Vec3(1.0, 0.0, 0.0));
        helper.assertTrue(east.yawIndex() == 4 && east.pitchIndex() == 3, "East vector should snap to yaw 4, level pitch, got " + east);

        OpticAim up = OpticAim.fromLookVector(new Vec3(0.0, 1.0, 0.0));
        helper.assertTrue(up.pitchIndex() == 6, "Up vector should snap to pitch index 6 (+90 deg), got " + up);

        BlockPos mirrorPos = new BlockPos(2, 2, 2);
        helper.setBlock(mirrorPos, BlockRegistry.RELAY_MIRROR.get());
        RelayMirrorBlockEntity mirror = helper.getBlockEntity(mirrorPos, RelayMirrorBlockEntity.class);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        MockPlayers.adopt(helper, player);
        player.setGameMode(GameType.SURVIVAL);

        player.setYRot(-90.0F);
        player.setXRot(0.0F);
        OpticHelper.handleAimClick(helper.getLevel(), helper.absolutePos(mirrorPos), mirror, player, false);
        helper.assertTrue(mirror.aim().yawIndex() == 4, "Normal click looking East should aim yaw 4, got " + mirror.aim());

        // Sneak-click locks
        OpticHelper.handleAimClick(helper.getLevel(), helper.absolutePos(mirrorPos), mirror, player, true);
        helper.assertTrue(mirror.aim().locked(), "Sneak-click should lock the optic");

        // Normal click while locked does not change heading
        player.setYRot(90.0F);
        OpticHelper.handleAimClick(helper.getLevel(), helper.absolutePos(mirrorPos), mirror, player, false);
        helper.assertTrue(mirror.aim().yawIndex() == 4, "Locked optic should ignore normal aim clicks");

        // Sneak-click unlocks
        OpticHelper.handleAimClick(helper.getLevel(), helper.absolutePos(mirrorPos), mirror, player, true);
        helper.assertTrue(!mirror.aim().locked(), "Second sneak-click should unlock the optic");
        helper.succeed();
    }

    public static void opticEmptyHandKeepsLevelAndPitchSteps(GameTestHelper helper) {
        BlockPos mirrorPos = new BlockPos(2, 2, 2);
        helper.setBlock(mirrorPos, BlockRegistry.RELAY_MIRROR.get());
        RelayMirrorBlockEntity mirror = helper.getBlockEntity(mirrorPos, RelayMirrorBlockEntity.class);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        MockPlayers.adopt(helper, player);
        player.setGameMode(GameType.SURVIVAL);

        // Looking East and downward (-45 deg pitch) should still snap to Level (pitchIndex 3)
        player.setYRot(-90.0F);
        player.setXRot(45.0F);
        OpticHelper.handleAimClick(helper.getLevel(), helper.absolutePos(mirrorPos), mirror, player, false);
        helper.assertTrue(mirror.aim().yawIndex() == 4 && mirror.aim().pitchIndex() == OpticAim.LEVEL_PITCH_INDEX,
                "Empty-hand click looking down-East should aim East at Level pitch, got " + mirror.aim());

        // Step pitch up through +22.5, +45, +90, and clamp at +90
        OpticHelper.handlePitchStep(helper.getLevel(), helper.absolutePos(mirrorPos), mirror, player, 1);
        helper.assertTrue(mirror.aim().pitchIndex() == 4, "First step up should be pitch index 4 (+22.5), got " + mirror.aim());
        OpticHelper.handlePitchStep(helper.getLevel(), helper.absolutePos(mirrorPos), mirror, player, 1);
        helper.assertTrue(mirror.aim().pitchIndex() == 5, "Second step up should be pitch index 5 (+45), got " + mirror.aim());
        OpticHelper.handlePitchStep(helper.getLevel(), helper.absolutePos(mirrorPos), mirror, player, 1);
        helper.assertTrue(mirror.aim().pitchIndex() == 6, "Third step up should be pitch index 6 (+90), got " + mirror.aim());
        OpticHelper.handlePitchStep(helper.getLevel(), helper.absolutePos(mirrorPos), mirror, player, 1);
        helper.assertTrue(mirror.aim().pitchIndex() == 6, "Pitch should clamp at index 6 (+90), got " + mirror.aim());

        // Lock prevents pitch stepping
        OpticHelper.handleAimClick(helper.getLevel(), helper.absolutePos(mirrorPos), mirror, player, true);
        OpticHelper.handlePitchStep(helper.getLevel(), helper.absolutePos(mirrorPos), mirror, player, -1);
        helper.assertTrue(mirror.aim().pitchIndex() == 6, "Locked optic should ignore pitch steps, got " + mirror.aim());

        // Unlock allows stepping down
        OpticHelper.handleAimClick(helper.getLevel(), helper.absolutePos(mirrorPos), mirror, player, true);
        OpticHelper.handlePitchStep(helper.getLevel(), helper.absolutePos(mirrorPos), mirror, player, -1);
        helper.assertTrue(mirror.aim().pitchIndex() == 5, "Unlocked optic should step down to pitch index 5, got " + mirror.aim());
        helper.succeed();
    }

    public static void stylusAutoAimsAtTargetOpticAndDais(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos sourcePos = new BlockPos(2, 2, 2);
        BlockPos highEastPos = new BlockPos(6, 6, 2);
        BlockPos straightUpPos = new BlockPos(2, 6, 2);
        BlockPos daisPos = new BlockPos(6, 2, 2);

        helper.setBlock(sourcePos, BlockRegistry.RELAY_MIRROR.get());
        helper.setBlock(highEastPos, BlockRegistry.RELAY_MIRROR.get());
        helper.setBlock(straightUpPos, BlockRegistry.RELAY_MIRROR.get());
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get());

        RelayMirrorBlockEntity source = helper.getBlockEntity(sourcePos, RelayMirrorBlockEntity.class);
        RelayMirrorBlockEntity highEast = helper.getBlockEntity(highEastPos, RelayMirrorBlockEntity.class);
        RelayMirrorBlockEntity straightUp = helper.getBlockEntity(straightUpPos, RelayMirrorBlockEntity.class);
        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        MockPlayers.adopt(helper, player);
        player.setGameMode(GameType.SURVIVAL);

        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        BlockPos absSource = helper.absolutePos(sourcePos);

        // Select source, then click target 4 blocks East and 4 blocks Up (+45 deg)
        StylusItem.interactOptic(level, player, stylus, absSource, source);
        helper.assertTrue(stylus.has(DataComponentRegistry.STYLUS_OPTIC.get()), "First stylus click should select the optic");
        StylusItem.interactOptic(level, player, stylus, helper.absolutePos(highEastPos), highEast);
        helper.assertTrue(!stylus.has(DataComponentRegistry.STYLUS_OPTIC.get()), "Second stylus click should clear optic selection");
        helper.assertTrue(source.aim().yawIndex() == 4 && source.aim().pitchIndex() == 5,
                "Auto-aim toward (+4,+4,0) should snap to East +45 deg, got " + source.aim());

        // Select source, then click target straight above (+90 deg)
        StylusItem.interactOptic(level, player, stylus, absSource, source);
        StylusItem.interactOptic(level, player, stylus, helper.absolutePos(straightUpPos), straightUp);
        helper.assertTrue(source.aim().pitchIndex() == 6,
                "Auto-aim toward (0,+4,0) should snap to +90 deg, got " + source.aim());

        // Select source, then click Meridian Dais (non-aimable OpticNode) to auto-aim at it
        StylusItem.interactOptic(level, player, stylus, absSource, source);
        StylusItem.interactOptic(level, player, stylus, helper.absolutePos(daisPos), dais);
        helper.assertTrue(!stylus.has(DataComponentRegistry.STYLUS_OPTIC.get()), "Auto-aiming at Dais should clear optic selection");
        helper.assertTrue(source.aim().yawIndex() == 4,
                "Auto-aim toward Dais to the East should face East, got " + source.aim());

        // Clicking the same optic twice deselects without changing aim
        OpticAim before = source.aim();
        StylusItem.interactOptic(level, player, stylus, absSource, source);
        helper.assertTrue(stylus.has(DataComponentRegistry.STYLUS_OPTIC.get()), "Should select source again");
        StylusItem.interactOptic(level, player, stylus, absSource, source);
        helper.assertTrue(!stylus.has(DataComponentRegistry.STYLUS_OPTIC.get()), "Clicking same optic should deselect");
        helper.assertTrue(source.aim().equals(before), "Deselecting should not alter aim");
        helper.succeed();
    }

    public static void chainRoutingSolarCraft(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = new BlockPos(10, 2, 6);
        MeridianTestLayouts.SinglePhaseLine line = MeridianTestLayouts.placeSinglePhaseLine(helper, daisPos, true,
                MeridianTestLayouts.SILT_GLEAM, Items.QUARTZ.getDefaultInstance(), ItemRegistry.NATRON.get().getDefaultInstance());

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(Items.SANDSTONE));
        dais.surveyNow(level);
        helper.assertTrue(dais.canStart(), "An armed dais with a matching recipe must report ready to start");
        LibationPrismBlockEntity prism = line.prism();
        List<Vec3> opticalCenters = List.of(
                line.collector().opticalCenter(),
                prism.opticalCenter(),
                line.firstLens().opticalCenter(),
                helper.getBlockEntity(daisPos.offset(-2, 0, 4), RelayMirrorBlockEntity.class).opticalCenter(),
                line.secondLens().opticalCenter(),
                helper.getBlockEntity(daisPos.offset(-2, 0, 0), RelayMirrorBlockEntity.class).opticalCenter(),
                dais.opticalCenter());
        for (OpticalNetwork.BeamSegment segment : dais.syncedBeams()) {
            boolean reachesCenter = opticalCenters.stream().anyMatch(center -> center.distanceTo(segment.to()) < 1.0E-6);
            helper.assertTrue(reachesCenter, "Beam segment must end at an optical centre, from " + segment.from() + " to " + segment.to());
        }
        boolean started = dais.tryActivate(level, null);
        helper.assertTrue(started, "Expected alabaster_obelisk ritual to start under Solar line");
        helper.assertTrue(!dais.canStart(), "A running dais must not report ready to start");

        int kaBefore = prism.getLibation().ka();

        helper.runAfterDelay(110, () -> {
            ItemStack out = dais.getItem();
            helper.assertTrue(out.is(ItemRegistry.ALABASTER_OBELISK.get()) && out.getCount() == 6,
                    "Expected 6x Alabaster Obelisk output, got " + out);
            helper.assertTrue(prism.getLibation().ka() < kaBefore, "Expected Ka to be consumed from the Libation Prism");
            helper.assertTrue(line.firstLens().getItem().isEmpty(), "First Lens Stand reagent should be consumed");
            helper.assertTrue(line.secondLens().getItem().isEmpty(), "Second Lens Stand reagent should be consumed");
            helper.succeed();
        });
    }

    public static void lunarSetupCraftsSharedRecipeWithDarkDiscount(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = new BlockPos(10, 2, 6);
        MeridianTestLayouts.SinglePhaseLine line = MeridianTestLayouts.placeSinglePhaseLine(helper, daisPos, false,
                MeridianTestLayouts.SILT_GLEAM, Items.QUARTZ.getDefaultInstance(), ItemRegistry.NATRON.get().getDefaultInstance());

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(Items.SANDSTONE));
        boolean started = dais.tryActivate(level, null);
        helper.assertTrue(started, "Expected shared alabaster_obelisk recipe to start under Lunar light");

        LibationPrismBlockEntity prism = line.prism();
        int kaBefore = prism.getLibation().ka();

        helper.runAfterDelay(120, () -> {
            ItemStack out = dais.getItem();
            helper.assertTrue(out.is(ItemRegistry.ALABASTER_OBELISK.get()) && out.getCount() == 6,
                    "Expected Lunar setup to craft 6x Alabaster Obelisk, got " + out);
            helper.assertTrue(prism.getLibation().ka() < kaBefore, "Expected Ka consumption under Lunar light");
            helper.succeed();
        });
    }

    public static void wrongItemOrderRefusesRecipe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = new BlockPos(10, 2, 6);
        // Intentionally swap QUARTZ and NATRON order
        MeridianTestLayouts.placeSinglePhaseLine(helper, daisPos, true,
                MeridianTestLayouts.SILT_GLEAM, ItemRegistry.NATRON.get().getDefaultInstance(), Items.QUARTZ.getDefaultInstance());

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(Items.SANDSTONE));
        dais.surveyNow(level);
        helper.assertTrue(!dais.canStart(), "A dais with the wrong reagent order must not report ready to start");
        boolean started = dais.tryActivate(level, null);
        helper.assertTrue(!started, "Ritual must refuse when Lens Stand reagent items are in the wrong travel order");
        helper.assertTrue(dais.getItem().is(Items.SANDSTONE), "Centerpiece must remain untouched on refusal");
        helper.succeed();
    }

    public static void symmetryAndObelisksImproveMaat(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = new BlockPos(6, 2, 6);
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get());

        // Single asymmetric solar branch
        MeridianTestLayouts.placeSunfireLamp(helper, new BlockPos(1, 2, 5));
        BlockPos c1 = new BlockPos(1, 2, 6);
        helper.setBlock(c1, BlockRegistry.CELESTIAL_COLLECTOR.get());
        helper.getBlockEntity(c1, CelestialCollectorBlockEntity.class).setAim(EAST_LEVEL);

        BlockPos absDais = helper.absolutePos(daisPos);
        OpticalNetwork oneBranch = OpticalTrace.survey(level, absDais);
        MeridianBalance singleBal = MeridianBalance.evaluate(level, absDais, oneBranch, 4);

        // Mirror opposite branch + add mirrored Alabaster, Brass, and Lapis obelisk pairs
        MeridianTestLayouts.placeSunfireLamp(helper, new BlockPos(11, 2, 5));
        BlockPos c2 = new BlockPos(11, 2, 6);
        helper.setBlock(c2, BlockRegistry.CELESTIAL_COLLECTOR.get());
        helper.getBlockEntity(c2, CelestialCollectorBlockEntity.class).setAim(WEST_LEVEL);

        placeObelisk(helper, new BlockPos(4, 2, 4), BlockRegistry.ALABASTER_OBELISK.get());
        placeObelisk(helper, new BlockPos(8, 2, 8), BlockRegistry.ALABASTER_OBELISK.get());
        placeObelisk(helper, new BlockPos(4, 2, 8), BlockRegistry.BRASS_OBELISK.get());
        placeObelisk(helper, new BlockPos(8, 2, 4), BlockRegistry.BRASS_OBELISK.get());
        placeObelisk(helper, new BlockPos(6, 2, 3), BlockRegistry.LAPIS_OBELISK.get());
        placeObelisk(helper, new BlockPos(6, 2, 9), BlockRegistry.LAPIS_OBELISK.get());

        OpticalNetwork symmetricNet = OpticalTrace.survey(level, absDais);
        MeridianBalance symBal = MeridianBalance.evaluate(level, absDais, symmetricNet, 4);

        helper.assertTrue(symBal.maat() > singleBal.maat(),
                "Mirrored branches + Alabaster obelisks should raise Ma'at (" + symBal.maat() + " vs " + singleBal.maat() + ")");
        helper.assertTrue(symBal.speedMultiplier() > singleBal.speedMultiplier(),
                "Mirrored Brass obelisks should raise speed multiplier (" + symBal.speedMultiplier() + " vs " + singleBal.speedMultiplier() + ")");
        helper.assertTrue(symBal.kaMultiplier() < singleBal.kaMultiplier(),
                "Mirrored Lapis obelisks should reduce Ka multiplier (" + symBal.kaMultiplier() + " vs " + singleBal.kaMultiplier() + ")");
        helper.succeed();
    }

    public static void daisBalanceSyncsThroughUpdateTag(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = new BlockPos(10, 2, 6);
        MeridianTestLayouts.placeSinglePhaseLine(helper, daisPos, true,
                MeridianTestLayouts.SILT_GLEAM, Items.QUARTZ.getDefaultInstance(), ItemRegistry.NATRON.get().getDefaultInstance());
        placeObelisk(helper, daisPos.offset(-2, 0, -2), BlockRegistry.ALABASTER_OBELISK.get());
        placeObelisk(helper, daisPos.offset(2, 0, 2), BlockRegistry.ALABASTER_OBELISK.get());

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(Items.SANDSTONE));
        dais.surveyNow(level);
        MeridianBalance serverBalance = dais.balance();
        helper.assertTrue(serverBalance.mirroredObeliskPairs() == 1 && serverBalance.activeCensers() == 1,
                "The layout should have an obelisk pair and a lit censer, got " + serverBalance);
        helper.assertTrue(serverBalance.maat() > 0.0F, "The setup should have a positive Ma'at bonus, got " + serverBalance.maat());

        CompoundTag tag = dais.getUpdateTag(level.registryAccess());
        MeridianDaisBlockEntity client = new MeridianDaisBlockEntity(dais.getBlockPos(), dais.getBlockState());
        client.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));

        helper.assertTrue(client.balance().equals(serverBalance),
                "The client dais should load the server balance " + serverBalance + ", got " + client.balance());
        helper.assertTrue(client.syncedSky() == dais.syncedSky() && client.syncedBeams().equals(dais.syncedBeams()),
                "The update tag should carry the renderer's sky and beams");
        helper.assertTrue(client.status() == dais.status() && client.isfetGauge() == dais.isfetGauge(),
                "The update tag should carry status and Isfet gauge");
        helper.assertTrue(client.canStart() == dais.canStart(), "The update tag should carry start readiness and item");

        CompoundTag withIsfet = tag.copy();
        withIsfet.putFloat("isfet_gauge", 42.0F);
        MeridianDaisBlockEntity wobbleClient = new MeridianDaisBlockEntity(dais.getBlockPos(), dais.getBlockState());
        wobbleClient.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), withIsfet));
        helper.assertTrue(wobbleClient.isfetGauge() == 42.0F,
                "The renderer's Isfet-dependent ring wobble must read the Isfet gauge from the update tag, got " + wobbleClient.isfetGauge());
        helper.succeed();
    }

    public static void refractionSlipStallsAndResumesWhenReaimed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos daisPos = new BlockPos(10, 2, 6);
        MeridianTestLayouts.SinglePhaseLine line = MeridianTestLayouts.placeSinglePhaseLine(helper, daisPos, true,
                MeridianTestLayouts.SILT_GLEAM, Items.QUARTZ.getDefaultInstance(), ItemRegistry.NATRON.get().getDefaultInstance());

        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        dais.setItem(new ItemStack(Items.SANDSTONE));
        helper.assertTrue(dais.tryActivate(level, null), "Expected ritual to start before slip");

        // Slip the first Lens Stand off-axis
        LensStandBlockEntity lens = line.firstLens();
        helper.runAfterDelay(10, () -> {
            lens.setAim(new OpticAim(6, 3, false));
            lens.setSlipped(true);
            dais.surveyNow(level);
        });

        helper.runAfterDelay(20, () -> {
            helper.assertTrue(dais.status() == MeridianDaisBlockEntity.Status.STALLED_MISALIGNED,
                    "Expected ritual to stall with STALLED_MISALIGNED, got " + dais.status());
            // Re-aim back East and clear slipped state
            lens.setAim(EAST_LEVEL);
            lens.setSlipped(false);
            dais.surveyNow(level);
        });

        helper.runAfterDelay(130, () -> {
            ItemStack out = dais.getItem();
            helper.assertTrue(out.is(ItemRegistry.ALABASTER_OBELISK.get()) && out.getCount() == 6,
                    "Expected ritual to resume and finish after re-aiming, got " + out);
            helper.succeed();
        });
    }

    private static void placeObelisk(GameTestHelper helper, BlockPos lowerPos, MeridianObeliskBlock block) {
        for (int i = 0; i < MeridianObeliskBlock.COMPLETE_HEIGHT; i++) {
            helper.setBlock(lowerPos.above(i), block);
        }
    }
}
