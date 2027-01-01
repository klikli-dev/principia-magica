// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.modonomicon.api.datagen.GeneratedResearchPaths;
import com.klikli_dev.modonomicon.bookstate.BookServices;
import com.klikli_dev.modonomicon.data.BookDataManager;
import com.klikli_dev.modonomicon.research.ResearchServices;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Operations;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.item.book.PrincipiaItem;
import com.klikli_dev.principiamagica.content.libation.vessel.BeamVesselBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.FermentingVatBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianDaisBlockEntity;
import com.klikli_dev.principiamagica.content.meridian.optics.MeridianBalance;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalNetwork;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.datagen.book.meridian.MeridianCategoryProvider;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * Gametests for PRINCIPIA-100: exalted union/reconciliation, fermentation, beam-driven Lustral/Abzu basins,
 * Fermenting Vat Isfet emission, T2 alabaster vessels with the uncapped Sema Table, and Meridian book gating.
 */
public class RefinementGameTests {

    private static Link link(Holder<Principle> principle, int mult) {
        return new Link(principle, mult);
    }

    private static void assertExalted(GameTestHelper helper, Holder<Principle> a, Holder<Principle> b,
                                      Principle.Polarity polarity, Holder<Principle> expected) {
        Libation input = Libation.ofVolume(Chain.of(link(a, 1), link(b, 1)), 200);
        Outcome<Libation> outcome = Operations.exaltedUnion(input, polarity, VesselLimits.T2);
        helper.assertTrue(outcome instanceof Outcome.Ok<Libation>,
                "Expected exalted union " + a.getRegisteredName() + "+" + b.getRegisteredName() + " to succeed, got " + outcome);
        Libation result = ((Outcome.Ok<Libation>) outcome).value();
        helper.assertTrue(result.chain().links().size() == 1
                        && result.chain().links().getFirst().principle().equals(expected),
                "Expected " + expected.getRegisteredName() + ", got " + result.chain());
    }

    public static void lightExaltedUnions(GameTestHelper helper) {
        assertExalted(helper, PrincipleRegistry.SILT, PrincipleRegistry.GLEAM, Principle.Polarity.LIGHT, PrincipleRegistry.ALABASTER);
        assertExalted(helper, PrincipleRegistry.GLAZE, PrincipleRegistry.GLEAM, Principle.Polarity.LIGHT, PrincipleRegistry.FAIENCE);
        assertExalted(helper, PrincipleRegistry.MYRRH, PrincipleRegistry.GLEAM, Principle.Polarity.LIGHT, PrincipleRegistry.KYPHI);
        assertExalted(helper, PrincipleRegistry.SHARD, PrincipleRegistry.SILT, Principle.Polarity.LIGHT, PrincipleRegistry.STELE);
        helper.succeed();
    }

    public static void darkExaltedUnions(GameTestHelper helper) {
        assertExalted(helper, PrincipleRegistry.SAP, PrincipleRegistry.ASH, Principle.Polarity.DARK, PrincipleRegistry.MARROW);
        assertExalted(helper, PrincipleRegistry.UNGUENT, PrincipleRegistry.SAP, Principle.Polarity.DARK, PrincipleRegistry.SINEW);
        assertExalted(helper, PrincipleRegistry.BITUMEN, PrincipleRegistry.ASH, Principle.Polarity.DARK, PrincipleRegistry.BRINE);
        assertExalted(helper, PrincipleRegistry.KOHL, PrincipleRegistry.ASH, Principle.Polarity.DARK, PrincipleRegistry.VEIL);
        helper.succeed();
    }

    public static void fermentationFlipsFirstLink(GameTestHelper helper) {
        // Silt's opposite is Gleam; Ash stays as tail link.
        Libation input = Libation.ofVolume(Chain.of(link(PrincipleRegistry.SILT, 1), link(PrincipleRegistry.ASH, 1)), 200);
        Outcome<Libation> outcome = Operations.ferment(input, VesselLimits.T2);
        helper.assertTrue(outcome instanceof Outcome.Ok<Libation>, "Fermentation of Silt·Ash should succeed, got " + outcome);
        Libation result = ((Outcome.Ok<Libation>) outcome).value();
        helper.assertTrue(result.chain().links().getFirst().principle().equals(PrincipleRegistry.GLEAM),
                "Expected first link Silt to flip to Gleam, got " + result.chain());

        // Exalted principle has no opposite -> NO_OPPOSITE.
        Libation exalted = Libation.ofVolume(Chain.of(link(PrincipleRegistry.ALABASTER, 1)), 200);
        Outcome<Libation> blocked = Operations.ferment(exalted, VesselLimits.T2);
        helper.assertTrue(blocked instanceof Outcome.Blocked<Libation> b && b.reason() == Outcome.Reason.NO_OPPOSITE,
                "Expected NO_OPPOSITE for Alabaster, got " + blocked);
        helper.succeed();
    }

    public static void lustralBasinNeedsSolarBeam(GameTestHelper helper) {
        BlockPos basinPos = new BlockPos(6, 2, 6);
        helper.setBlock(basinPos, BlockRegistry.LUSTRAL_BASIN.get());
        BeamVesselBlockEntity basin = helper.getBlockEntity(basinPos, BeamVesselBlockEntity.class);
        basin.libationTank().set(Libation.ofVolume(Chain.of(link(PrincipleRegistry.SILT, 1), link(PrincipleRegistry.GLEAM, 1)), 200));

        // 1. No beam at all -> paused with NO_SOLAR_BEAM
        basin.surveyBeam(helper.getLevel());
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(basin.blockedReason() == Outcome.Reason.NO_SOLAR_BEAM,
                    "Lustral Basin without beam should report NO_SOLAR_BEAM, got " + basin.blockedReason());

            // 2. Lunar beam alone (roofed so daytime sky doesn't override indoor lamp) -> still blocked with NO_SOLAR_BEAM
            BlockPos collectorPos = basinPos.offset(-4, 0, 0);
            helper.setBlock(collectorPos.above(), Blocks.STONE);
            MeridianTestLayouts.placeMoonveilLamp(helper, collectorPos.north());
            MeridianTestLayouts.placeCollector(helper, collectorPos, MeridianTestLayouts.EAST);
            GreatWorkGameTests.awaitNoSky(helper, List.of(collectorPos), () -> {
                basin.surveyBeam(helper.getLevel());
                helper.assertTrue(!basin.isBeamPowered() && basin.blockedReason() == Outcome.Reason.NO_SOLAR_BEAM,
                        "Lustral Basin under Lunar beam must stay blocked, got powered=" + basin.isBeamPowered() + " reason=" + basin.blockedReason());

                // 3. Swap to Solar beam -> processes Silt+Gleam -> Alabaster
                helper.setBlock(collectorPos.north(), Blocks.AIR);
                MeridianTestLayouts.placeSunfireLamp(helper, collectorPos.north());
                basin.surveyBeam(helper.getLevel());
                helper.assertTrue(basin.isBeamPowered(), "Lustral Basin should be powered by Solar beam");
                helper.runAfterDelay(260, () -> {
                    helper.assertTrue(basin.isProcessed(), "Lustral Basin should finish processing");
                    helper.assertTrue(basin.getLibation().chain().links().getFirst().principle().equals(PrincipleRegistry.ALABASTER),
                            "Expected Alabaster output, got " + basin.getLibation().chain());
                    helper.succeed();
                });
            });
        });
    }

    public static void abzuBasinNeedsLunarBeam(GameTestHelper helper) {
        BlockPos basinPos = new BlockPos(6, 2, 6);
        helper.setBlock(basinPos, BlockRegistry.ABZU_BASIN.get());
        BeamVesselBlockEntity basin = helper.getBlockEntity(basinPos, BeamVesselBlockEntity.class);
        basin.libationTank().set(Libation.ofVolume(Chain.of(link(PrincipleRegistry.SAP, 1), link(PrincipleRegistry.ASH, 1)), 200));

        // 1. No beam -> NO_LUNAR_BEAM
        basin.surveyBeam(helper.getLevel());
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(basin.blockedReason() == Outcome.Reason.NO_LUNAR_BEAM,
                    "Abzu Basin without beam should report NO_LUNAR_BEAM, got " + basin.blockedReason());

            // 2. Solar beam (roofed so indoor lamp determines sky kind) -> still blocked
            BlockPos collectorPos = basinPos.offset(-4, 0, 0);
            helper.setBlock(collectorPos.above(), Blocks.STONE);
            MeridianTestLayouts.placeSunfireLamp(helper, collectorPos.north());
            MeridianTestLayouts.placeCollector(helper, collectorPos, MeridianTestLayouts.EAST);
            GreatWorkGameTests.awaitNoSky(helper, List.of(collectorPos), () -> {
                basin.surveyBeam(helper.getLevel());
                helper.assertTrue(!basin.isBeamPowered() && basin.blockedReason() == Outcome.Reason.NO_LUNAR_BEAM,
                        "Abzu Basin under Solar beam must stay blocked, got powered=" + basin.isBeamPowered() + " reason=" + basin.blockedReason());

                // 3. Lunar beam -> processes Sap+Ash -> Marrow
                helper.setBlock(collectorPos.north(), Blocks.AIR);
                MeridianTestLayouts.placeMoonveilLamp(helper, collectorPos.north());
                basin.surveyBeam(helper.getLevel());
                helper.assertTrue(basin.isBeamPowered(), "Abzu Basin should be powered by Lunar beam");
                helper.runAfterDelay(300, () -> {
                    helper.assertTrue(basin.isProcessed(), "Abzu Basin should finish processing");
                    helper.assertTrue(basin.getLibation().chain().links().getFirst().principle().equals(PrincipleRegistry.MARROW),
                            "Expected Marrow output, got " + basin.getLibation().chain());
                    helper.succeed();
                });
            });
        });
    }

    public static void fermentingVatEmitsIsfet(GameTestHelper helper) {
        BlockPos daisPos = new BlockPos(4, 2, 4);
        BlockPos vatPos = new BlockPos(6, 2, 4);
        helper.setBlock(daisPos, BlockRegistry.MERIDIAN_DAIS.get());
        helper.setBlock(vatPos, BlockRegistry.FERMENTING_VAT.get());
        MeridianDaisBlockEntity dais = helper.getBlockEntity(daisPos, MeridianDaisBlockEntity.class);
        FermentingVatBlockEntity vat = helper.getBlockEntity(vatPos, FermentingVatBlockEntity.class);

        MeridianBalance before = MeridianBalance.evaluate(helper.getLevel(), helper.absolutePos(daisPos), OpticalNetwork.EMPTY, 0);
        vat.libationTank().set(Libation.ofVolume(Chain.of(link(PrincipleRegistry.SILT, 1)), 100));

        helper.runAfterDelay(260, () -> {
            helper.assertTrue(vat.isProcessed(), "Fermenting Vat should finish fermenting");
            helper.assertTrue(vat.isEmittingIsfet(), "Fermenting Vat should emit Isfet residue after completing");
            MeridianBalance after = MeridianBalance.evaluate(helper.getLevel(), helper.absolutePos(daisPos), OpticalNetwork.EMPTY, 0);
            helper.assertTrue(after.polarityIsfet() >= before.polarityIsfet() + 2.0F,
                    "Expected emitting Fermenting Vat to add +2.0 polarityIsfet, before=" + before.polarityIsfet() + " after=" + after.polarityIsfet());
            helper.assertTrue(dais != null, "Dais should remain present");
            helper.succeed();
        });
    }

    public static void t2VesselsHoldFullT2Chains(GameTestHelper helper) {
        Chain sixLinks = Chain.of(
                link(PrincipleRegistry.SILT, 5),
                link(PrincipleRegistry.ASH, 1),
                link(PrincipleRegistry.SAP, 1),
                link(PrincipleRegistry.GLEAM, 1),
                link(PrincipleRegistry.GLAZE, 1),
                link(PrincipleRegistry.KOHL, 1));
        Libation big = Libation.ofVolume(sixLinks, 8000);

        BlockPos amphoraPos = new BlockPos(2, 2, 2);
        BlockPos lotusPos = new BlockPos(3, 2, 2);
        BlockPos papyrusPos = new BlockPos(4, 2, 2);
        helper.setBlock(amphoraPos, BlockRegistry.ALABASTER_AMPHORA.get());
        helper.setBlock(lotusPos, BlockRegistry.ALABASTER_LOTUS_VASE.get());
        helper.setBlock(papyrusPos, BlockRegistry.ALABASTER_PAPYRUS_VASE.get());

        for (BlockPos pos : new BlockPos[]{amphoraPos, lotusPos, papyrusPos}) {
            VesselBlockEntity be = helper.getBlockEntity(pos, VesselBlockEntity.class);
            Libation accepted = be.libationTank().fill(big, false);
            helper.assertTrue(accepted.volume() == 8000,
                    "T2 vessel at " + pos + " should accept 6-link x5 8000mB chain, accepted " + accepted.volume());
        }
        helper.succeed();
    }

    public static void meridianBookGatedOnBrass(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        var book = BookDataManager.get().getBook(PrincipiaItem.PRINCIPIA);
        helper.assertTrue(book != null, "Modonomicon book principia is missing");
        var category = book.getCategory(PrincipiaMagica.loc(MeridianCategoryProvider.CATEGORY_ID));
        helper.assertTrue(category != null, "Meridian category is missing");

        helper.assertTrue(!BookServices.visibility().isVisible(player, category),
                "Meridian category should be hidden initially");

        Identifier slabNode = Identifier.fromNamespaceAndPath(PrincipiaMagica.MODID,
                GeneratedResearchPaths.entryResearchNode("principia", PrincipiaMagica.loc("first_principles/discovering_libation")));
        ResearchServices.state().setNodeStage(player, slabNode, 2);
        helper.assertTrue(!BookServices.visibility().isVisible(player, category),
                "Meridian category must stay hidden after only discovering_libation");

        Identifier brassNode = Identifier.fromNamespaceAndPath(PrincipiaMagica.MODID,
                GeneratedResearchPaths.entryResearchNode("principia", PrincipiaMagica.loc("khemia/brass")));
        ResearchServices.state().setNodeStage(player, brassNode, 2);
        helper.assertTrue(BookServices.visibility().isVisible(player, category),
                "Meridian category should open once khemia/brass stage is completed");
        helper.succeed();
    }
}
