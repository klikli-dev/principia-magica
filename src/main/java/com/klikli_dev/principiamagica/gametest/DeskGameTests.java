// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.google.gson.JsonElement;
import com.klikli_dev.modonomicon.research.ResearchServices;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.readings.Readings;
import com.klikli_dev.principiamagica.content.readings.ReadingsData;
import com.mojang.serialization.JsonOps;
import com.klikli_dev.principiamagica.content.research.seshta.Seshta;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaGaps;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusData;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusItem;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaProgression;
import com.klikli_dev.principiamagica.content.research.seshta.Mark;
import com.klikli_dev.principiamagica.content.research.seshta.Marks;
import com.klikli_dev.principiamagica.content.research.seshta.SequenceFit;
import com.klikli_dev.principiamagica.content.research.desk.DeskActions;
import com.klikli_dev.principiamagica.content.research.desk.DeskPart;
import com.klikli_dev.principiamagica.content.research.desk.DeskView;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskBlock;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskBlockEntity;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskMenu;
import com.klikli_dev.principiamagica.content.research.desk.ScrollMath;
import com.klikli_dev.principiamagica.datagen.seshta.PrincipiaSeshta;
import com.klikli_dev.principiamagica.datagen.research.PrincipiaResearch;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The Scribe's Desk on the server, with the natron seshta from the datapack. The tests check the outcome against the seshta itself, so
 * they hold for every seed the gaps can get.
 */
public class DeskGameTests {

    private static final Identifier NATRON_ID = PrincipiaSeshta.NATRON.identifier();

    /**
     * The scribe half of the desks the placement tests build. Its offering half lies beside it, see {@link ScribesDeskBlock}.
     */
    private static final BlockPos DESK = new BlockPos(3, 2, 3);

    private static Seshta natron(GameTestHelper helper) {
        return helper.getLevel().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.SESHTA)
                .get(PrincipiaSeshta.NATRON).orElseThrow().value();
    }

    /**
     * @return a fresh natron papyrus for the player, with its gaps picked from the player's seed.
     */
    private static SeshtaPapyrusData freshPapyrus(GameTestHelper helper, ServerPlayer player) {
        long seed = SeshtaGaps.seedFor(player.getUUID(), NATRON_ID);
        return SeshtaPapyrusData.fresh(NATRON_ID, seed, SeshtaGaps.positions(natron(helper), seed));
    }

    /**
     * @return a desk container holding the papyrus, and the papyrus data it was created with.
     */
    private static SimpleContainer deskWith(SeshtaPapyrusData data) {
        SimpleContainer desk = new SimpleContainer(1);
        desk.setItem(0, SeshtaPapyrusItem.create(data));
        return desk;
    }

    private static SeshtaPapyrusData dataOf(SimpleContainer desk) {
        return SeshtaPapyrusItem.data(desk.getItem(0)).orElseThrow();
    }

    public static void natronSeshtaIsRegistered(GameTestHelper helper) {
        Seshta seshta = natron(helper);
        helper.assertTrue(seshta.subject().equals(PrincipiaMagica.loc("libation/natron")), "Subject is the natron entry");
        helper.assertTrue(seshta.fact().equals(PrincipiaResearch.SESHTA_NATRON.id()), "Fact is the natron seshta fact");
        helper.assertTrue(seshta.tier() == Seshta.Tier.T1, "Natron is a T1 seshta");
        helper.assertTrue(seshta.principles().size() == 6, "Natron has 6 links, got " + seshta.principles().size());
        helper.assertTrue(seshta.gaps() == 5, "Natron has the tier's default gaps: five of its six positions, one anchor stays visible");
        helper.assertTrue(seshta.linking().equals(List.of(3)), "Natron links at the sap of the water");
        helper.succeed();
    }

    /**
     * A sacrifice probes the selected gap only: one row, on that gap, with the best mark of the sand for it. The other gaps stay as they were.
     */
    public static void sacrificeProbesTheSelectedGap(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Seshta seshta = natron(helper);
        SeshtaPapyrusData before = freshPapyrus(helper, player);
        SimpleContainer desk = deskWith(before);
        SimpleContainer sacrifice = new SimpleContainer(1);
        sacrifice.setItem(0, new ItemStack(Items.SAND, 2));
        int gap = firstGap(before);

        helper.assertTrue(DeskActions.sacrifice(player, desk, sacrifice, gap), "Sand is sacrificed");
        helper.assertTrue(sacrifice.getItem(0).getCount() == 1, "Exactly one sand is consumed");
        helper.assertTrue(Readings.isRead(player, Items.SAND), "The sand is read by the sacrifice");

        List<Link> sand = Offerings.get(Items.SAND).orElseThrow().chain().links();
        SeshtaPapyrusData data = dataOf(desk);
        helper.assertTrue(data.probes().size() == 1, "One sacrifice is one row of the probe table");
        var row = data.probes().getFirst();
        helper.assertTrue(row.source().left().orElseThrow().equals(Readings.itemId(Items.SAND)), "The row is keyed by the item");
        helper.assertTrue(row.position() == gap, "The row is made on the selected gap");
        var expected = Marks.best(Seshta.expand(sand), seshta.principles().get(gap));
        helper.assertTrue(row.mark() == expected, "The gap takes the best mark of the sand, expected " + expected + ", got " + row.mark());
        helper.assertTrue(data.unfilledPositions().equals(before.unfilledPositions()), "A sacrifice fills no gap");
        helper.assertTrue(!data.solved(), "A sacrifice never solves the papyrus");
        helper.succeed();
    }

    /**
     * A probe is spent on the selected gap, which must be open. Without a gap, on a filled gap, or on a position that is not a gap, the
     * sacrifice is refused and nothing is consumed or logged.
     */
    public static void probeNeedsAnOpenSelectedGap(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Seshta seshta = natron(helper);
        SeshtaPapyrusData open = freshPapyrus(helper, player);
        int gap = firstGap(open);
        SeshtaPapyrusData partlyFilled = open.withFilled(gap, seshta.principles().get(gap));
        SimpleContainer desk = deskWith(partlyFilled);
        SimpleContainer sacrifice = new SimpleContainer(1);
        sacrifice.setItem(0, new ItemStack(Items.SAND, 2));

        helper.assertTrue(!DeskActions.sacrifice(player, desk, sacrifice, -1), "No gap selected: the sacrifice is refused");
        helper.assertTrue(!DeskActions.sacrifice(player, desk, sacrifice, gap), "A filled gap is refused");
        helper.assertTrue(!DeskActions.sacrifice(player, desk, sacrifice, 99), "A position that is no gap is refused");
        helper.assertTrue(sacrifice.getItem(0).getCount() == 2, "A refused sand is not consumed");
        helper.assertTrue(dataOf(desk).equals(partlyFilled), "A refused sacrifice logs nothing");
        helper.succeed();
    }

    /**
     * A none probe rules out, for its gap, exactly the eligible candidates that share a primal with the probe, in the same action. The gap's
     * own principle shares none with the probe, so it stays. A crossed cell can still be restored by hand.
     */
    public static void noneProbeRulesOutRelatedCandidates(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Seshta seshta = natron(helper);
        SeshtaPapyrusData before = everyEligibleGap(seshta);
        SimpleContainer desk = deskWith(before);
        var sand = Seshta.expand(Offerings.get(Items.SAND).orElseThrow().chain().links());
        int gap = -1;
        for (int candidate : before.unfilledPositions()) {
            if (Marks.best(sand, seshta.principles().get(candidate)) == Mark.NONE) {
                gap = candidate;
                break;
            }
        }
        helper.assertTrue(gap >= 0, "The sand gives a none mark to some open gap");

        SimpleContainer sacrifice = new SimpleContainer(1);
        sacrifice.setItem(0, new ItemStack(Items.SAND, 2));
        helper.assertTrue(DeskActions.sacrifice(player, desk, sacrifice, gap), "Sand is sacrificed on the none gap");

        Set<Identifier> sandPrimals = new HashSet<>();
        for (var principle : sand) {
            sandPrimals.addAll(Marks.primals(principle));
        }
        Set<Identifier> expected = new HashSet<>();
        for (var candidate : PrincipiaMagicaRegistries.PRINCIPLE.listElements().toList()) {
            if (Seshta.isEligible(seshta.tier(), candidate) && !Collections.disjoint(Marks.primals(candidate), sandPrimals)) {
                expected.add(candidate.unwrapKey().orElseThrow().identifier());
            }
        }
        helper.assertTrue(!expected.isEmpty(), "The sand shares a primal with some candidate");
        Set<Identifier> crossed = new HashSet<>(dataOf(desk).gap(gap).orElseThrow().crossedOut());
        helper.assertTrue(crossed.equals(expected), "A none probe crosses out exactly the related candidates, expected " + expected + ", got " + crossed);

        Identifier gapPrinciple = seshta.principles().get(gap).unwrapKey().orElseThrow().identifier();
        helper.assertTrue(!crossed.contains(gapPrinciple), "The gap's own principle is never crossed out");

        Identifier restored = expected.iterator().next();
        helper.assertTrue(DeskActions.toggleCandidate(player, desk, gap, restored, false), "A crossed candidate can be restored by hand");
        helper.assertTrue(!dataOf(desk).gap(gap).orElseThrow().crossedOut().contains(restored), "The restored candidate is back");
        helper.succeed();
    }

    /**
     * A probe that shares a primal with its gap, an exact, twin or kin mark, rules out nothing.
     */
    public static void relatedProbeRulesOutNothing(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Seshta seshta = natron(helper);
        SeshtaPapyrusData before = everyEligibleGap(seshta);
        SimpleContainer desk = deskWith(before);
        var sand = Seshta.expand(Offerings.get(Items.SAND).orElseThrow().chain().links());
        int gap = -1;
        for (int candidate : before.unfilledPositions()) {
            if (Marks.best(sand, seshta.principles().get(candidate)) != Mark.NONE) {
                gap = candidate;
                break;
            }
        }
        helper.assertTrue(gap >= 0, "The sand shares a primal with some open gap");

        SimpleContainer sacrifice = new SimpleContainer(1);
        sacrifice.setItem(0, new ItemStack(Items.SAND, 2));
        helper.assertTrue(DeskActions.sacrifice(player, desk, sacrifice, gap), "Sand is sacrificed on the related gap");
        helper.assertTrue(dataOf(desk).gap(gap).orElseThrow().crossedOut().isEmpty(), "A related probe crosses out nothing");
        helper.succeed();
    }

    /**
     * @return the gaps one click fills with the chain: the placement covering the preferred gap. Empty if none covers it, or it does not fit.
     */
    private static Set<Integer> clickFills(Chain chain, Seshta seshta, SeshtaPapyrusData papyrus, int preferredGap) {
        List<SequenceFit.Fit> fits = SequenceFit.fits(Seshta.expand(chain.links()), seshta.principles(), papyrus.unfilledPositions());
        int chosen = SequenceFit.choose(SequenceFit.placementsOf(fits), preferredGap);
        return chosen < 0 ? Set.of() : fits.get(chosen).fills();
    }

    /**
     * A fresh papyrus of the natron seshta with a gap at every position that can be a gap. The gap positions of a seeded papyrus depend on the
     * player, so the tests that look for a gap with a given mark use this papyrus instead.
     */
    private static SeshtaPapyrusData everyEligibleGap(Seshta seshta) {
        List<Integer> positions = new ArrayList<>();
        for (int position = 0; position < seshta.principles().size(); position++) {
            if (Seshta.isEligible(seshta.tier(), seshta.principles().get(position))) {
                positions.add(position);
            }
        }
        return SeshtaPapyrusData.fresh(NATRON_ID, 7L, positions);
    }

    /**
     * @return the first open gap of the papyrus, the one the tests select.
     */
    private static int firstGap(SeshtaPapyrusData data) {
        return data.unfilledPositions().iterator().next();
    }

    /**
     * The one offering slot: a filled phial pours, any other item with principles is sacrificed, and anything else is idle and refused.
     */
    public static void offeringActionIsDecidedByItsContents(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Chain dirt = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.SAP, 1));
        ItemStack filled = ClayPhialItem.createFilled(dirt, 250);
        ItemStack empty = new ItemStack(ItemRegistry.CLAY_PHIAL.get());
        helper.assertTrue(DeskActions.modeOf(filled) == DeskActions.Mode.POUR, "A filled phial pours");
        helper.assertTrue(DeskActions.modeOf(empty) == DeskActions.Mode.IDLE_EMPTY_PHIAL, "An empty phial is idle");
        helper.assertTrue(DeskActions.modeOf(new ItemStack(Items.SAND)) == DeskActions.Mode.SACRIFICE, "Sand is sacrificed");
        helper.assertTrue(DeskActions.modeOf(new ItemStack(Items.DIAMOND)) == DeskActions.Mode.IDLE_PROFANE, "A profane item is idle");
        helper.assertTrue(DeskActions.modeOf(ItemStack.EMPTY) == DeskActions.Mode.IDLE_EMPTY, "An empty slot is idle");

        SeshtaPapyrusData papyrus = freshPapyrus(helper, player);
        SimpleContainer desk = deskWith(papyrus);
        int gap = firstGap(papyrus);
        SimpleContainer offering = new SimpleContainer(1);
        offering.setItem(0, new ItemStack(Items.SAND, 2));
        helper.assertTrue(DeskActions.act(player, desk, offering, gap), "The sand is sacrificed by the one action");
        helper.assertTrue(offering.getItem(0).getCount() == 1, "The sacrifice consumes one sand");

        offering.setItem(0, ClayPhialItem.createFilled(dirt, 250));
        SeshtaPapyrusData beforePour = dataOf(desk);
        helper.assertTrue(DeskActions.act(player, desk, offering, gap), "The filled phial is poured by the one action");
        helper.assertTrue(ClayPhialItem.isEmpty(offering.getItem(0)), "The pour leaves an empty phial");
        helper.assertTrue(!dataOf(desk).equals(beforePour) || beforePour.unfilledPositions().isEmpty(), "The pour changes the papyrus");

        offering.setItem(0, new ItemStack(Items.DIAMOND));
        helper.assertTrue(!DeskActions.act(player, desk, offering, gap), "An idle offering does nothing");
        helper.assertTrue(offering.getItem(0).getCount() == 1, "A refused offering is not consumed");
        helper.succeed();
    }

    public static void sacrificeRefusesProfaneItems(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        SeshtaPapyrusData before = freshPapyrus(helper, player);
        SimpleContainer desk = deskWith(before);
        SimpleContainer sacrifice = new SimpleContainer(1);
        sacrifice.setItem(0, new ItemStack(Items.DIAMOND, 1));

        helper.assertTrue(!DeskActions.sacrifice(player, desk, sacrifice, firstGap(before)), "A profane item is refused");
        helper.assertTrue(sacrifice.getItem(0).getCount() == 1, "A refused item is not consumed");
        helper.assertTrue(dataOf(desk).equals(before), "A refused item logs nothing");
        helper.succeed();
    }

    public static void pourFillsOnFitOrHintsByChain(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Seshta seshta = natron(helper);
        SeshtaPapyrusData before = freshPapyrus(helper, player);
        SimpleContainer desk = deskWith(before);
        Chain dirt = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.SAP, 1));
        SimpleContainer phial = new SimpleContainer(1);
        phial.setItem(0, ClayPhialItem.createFilled(dirt, 250));

        Set<Integer> expectedFills = clickFills(dirt, seshta, before, firstGap(before));
        helper.assertTrue(DeskActions.pour(player, desk, phial, firstGap(before)), "A filled phial is poured");
        helper.assertTrue(ClayPhialItem.isEmpty(phial.getItem(0)) && phial.getItem(0).is(ItemRegistry.CLAY_PHIAL.get()),
                "The phial is spent and stays as an empty phial");

        SeshtaPapyrusData after = dataOf(desk);
        if (!expectedFills.isEmpty()) {
            helper.assertTrue(after.gapPositions().containsAll(expectedFills), "Fitting gaps exist");
            Set<Integer> filled = new HashSet<>();
            for (int gap : after.gapPositions()) {
                if (after.gap(gap).orElseThrow().isFilled()) {
                    filled.add(gap);
                }
            }
            helper.assertTrue(filled.equals(expectedFills), "Exactly the fitting gaps are filled, expected " + expectedFills + ", got " + filled);
            for (int gap : filled) {
                helper.assertTrue(after.gap(gap).orElseThrow().filled().orElseThrow().equals(seshta.principles().get(gap)),
                        "A filled gap holds the seshta principle");
            }
        } else {
            helper.assertTrue(after.probes().size() == 1 && after.probes().getFirst().source().right().isPresent()
                    && after.probes().getFirst().source().right().get().equals(dirt), "A non-fitting pour logs its chain as a row");
            helper.assertTrue(after.probes().getFirst().position() == firstGap(before), "A non-fitting pour probes the selected gap only");
        }
        helper.succeed();
    }

    /**
     * A pour fills only at the selected gap: poured on a gap its chain does not cover, it probes that gap and is spent, even though the
     * chain fits elsewhere. Poured on a covered gap, it fills that placement.
     */
    public static void pourFillsOnlyAtTheSelectedGap(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Seshta seshta = natron(helper);
        SeshtaPapyrusData before = everyEligibleGap(seshta);
        Chain dirt = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.SAP, 1));
        List<SequenceFit.Fit> fits = SequenceFit.fits(Seshta.expand(dirt.links()), seshta.principles(), before.unfilledPositions());
        helper.assertTrue(!fits.isEmpty(), "The dirt chain fits the natron seshta somewhere");
        Set<Integer> covered = new HashSet<>();
        for (SequenceFit.Fit fit : fits) {
            covered.addAll(fit.fills());
        }
        int coveredGap = fits.getFirst().fills().iterator().next();
        int uncoveredGap = -1;
        for (int gap : before.unfilledPositions()) {
            if (!covered.contains(gap)) {
                uncoveredGap = gap;
                break;
            }
        }
        helper.assertTrue(uncoveredGap >= 0, "Some open gap is not covered by the dirt chain");
        SimpleContainer desk = deskWith(before);
        SimpleContainer phial = new SimpleContainer(1);
        phial.setItem(0, ClayPhialItem.createFilled(dirt, 250));

        helper.assertTrue(DeskActions.pour(player, desk, phial, uncoveredGap), "A pour off its fit still pours, as a probe");
        helper.assertTrue(ClayPhialItem.isEmpty(phial.getItem(0)), "The off-fit pour spends the phial");
        SeshtaPapyrusData probed = dataOf(desk);
        helper.assertTrue(probed.probes().size() == 1 && probed.probes().getFirst().position() == uncoveredGap
                        && probed.probes().getFirst().source().right().orElseThrow().equals(dirt),
                "The off-fit pour probes the selected gap by its chain");
        helper.assertTrue(probed.unfilledPositions().equals(before.unfilledPositions()), "The off-fit pour fills nothing, not even where it fits");

        phial.setItem(0, ClayPhialItem.createFilled(dirt, 250));
        Set<Integer> expectedFills = clickFills(dirt, seshta, before, coveredGap);
        helper.assertTrue(DeskActions.pour(player, desk, phial, coveredGap), "A pour on a covered gap pours");
        helper.assertTrue(ClayPhialItem.isEmpty(phial.getItem(0)), "The fitting pour spends the phial");
        SeshtaPapyrusData filled = dataOf(desk);
        Set<Integer> filledGaps = new HashSet<>();
        for (int gap : filled.gapPositions()) {
            if (filled.gap(gap).orElseThrow().isFilled()) {
                filledGaps.add(gap);
            }
        }
        helper.assertTrue(filledGaps.equals(expectedFills), "Exactly the placement at the selected gap is filled, expected " + expectedFills + ", got " + filledGaps);
        helper.succeed();
    }

    /**
     * Pouring the same chain on a gap it already probed, without a fit there, is refused: the phial stays filled and no row is logged.
     */
    public static void repeatPourRefusedWithoutSpending(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Seshta seshta = natron(helper);
        SeshtaPapyrusData before = everyEligibleGap(seshta);
        Chain dirt = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.SAP, 1));
        Set<Integer> covered = new HashSet<>();
        for (SequenceFit.Fit fit : SequenceFit.fits(Seshta.expand(dirt.links()), seshta.principles(), before.unfilledPositions())) {
            covered.addAll(fit.fills());
        }
        int gap = -1;
        for (int candidate : before.unfilledPositions()) {
            if (!covered.contains(candidate)) {
                gap = candidate;
                break;
            }
        }
        helper.assertTrue(gap >= 0, "Some open gap is not covered by the dirt chain");
        SimpleContainer desk = deskWith(before);
        SimpleContainer phial = new SimpleContainer(1);
        phial.setItem(0, ClayPhialItem.createFilled(dirt, 250));
        helper.assertTrue(DeskActions.pour(player, desk, phial, gap), "The first pour probes the gap");
        helper.assertTrue(ClayPhialItem.isEmpty(phial.getItem(0)), "The first pour spends the phial");
        SeshtaPapyrusData afterFirst = dataOf(desk);

        phial.setItem(0, ClayPhialItem.createFilled(dirt, 250));
        helper.assertTrue(!DeskActions.pour(player, desk, phial, gap), "The same chain on the same gap is refused");
        helper.assertTrue(!ClayPhialItem.isEmpty(phial.getItem(0)), "A refused pour does not spend the phial");
        helper.assertTrue(dataOf(desk).equals(afterFirst), "A refused pour logs nothing");
        helper.succeed();
    }

    /**
     * Sacrificing an item whose principles already probed the selected gap is refused without consuming: the same item again, an item with
     * the identical offering chain, and a poured chain with the same principles. The same principles on another gap are fine.
     */
    public static void repeatSacrificeRefusedWithoutConsuming(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Seshta seshta = natron(helper);
        SeshtaPapyrusData before = freshPapyrus(helper, player);
        SimpleContainer desk = deskWith(before);
        int gap = firstGap(before);
        SimpleContainer sacrifice = new SimpleContainer(1);
        sacrifice.setItem(0, new ItemStack(Items.SAND, 2));

        helper.assertTrue(DeskActions.sacrifice(player, desk, sacrifice, gap), "Sand is sacrificed on the gap");
        helper.assertTrue(sacrifice.getItem(0).getCount() == 1, "Exactly one sand is consumed");
        SeshtaPapyrusData afterFirst = dataOf(desk);
        helper.assertTrue(!DeskActions.sacrifice(player, desk, sacrifice, gap), "The same sand on the same gap is refused");
        helper.assertTrue(sacrifice.getItem(0).getCount() == 1, "A refused repeat consumes nothing");
        helper.assertTrue(dataOf(desk).equals(afterFirst), "A refused repeat logs nothing");

        int otherGap = -1;
        for (int candidate : before.unfilledPositions()) {
            if (candidate != gap) {
                otherGap = candidate;
                break;
            }
        }
        sacrifice.setItem(0, new ItemStack(Items.SAND, 1));
        helper.assertTrue(DeskActions.sacrifice(player, desk, sacrifice, otherGap), "The same sand on another gap is sacrificed");
        helper.assertTrue(dataOf(desk).probes().size() == 2, "The other gap gets its own row");

        // An item with the identical offering chain: every log dissolves the same way.
        SeshtaPapyrusData logPapyrus = freshPapyrus(helper, player);
        SimpleContainer logDesk = deskWith(logPapyrus);
        int logGap = firstGap(logPapyrus);
        sacrifice.setItem(0, new ItemStack(Items.OAK_LOG, 2));
        helper.assertTrue(DeskActions.sacrifice(player, logDesk, sacrifice, logGap), "An oak log is sacrificed on the gap");
        sacrifice.setItem(0, new ItemStack(Items.SPRUCE_LOG, 2));
        helper.assertTrue(!DeskActions.sacrifice(player, logDesk, sacrifice, logGap),
                "A spruce log, with the identical chain, is refused on the same gap");
        helper.assertTrue(sacrifice.getItem(0).getCount() == 2, "A refused equivalent consumes nothing");
        helper.assertTrue(dataOf(logDesk).probes().size() == 1, "A refused equivalent logs nothing");

        // A poured chain with the principles a sacrifice already probed on the gap is a repeat too, off its fit.
        Chain sand = Offerings.get(Items.SAND).orElseThrow().chain();
        Set<Integer> sandCovered = new HashSet<>();
        for (SequenceFit.Fit fit : SequenceFit.fits(Seshta.expand(sand.links()), seshta.principles(), before.unfilledPositions())) {
            sandCovered.addAll(fit.fills());
        }
        int pourGap = -1;
        for (int candidate : before.unfilledPositions()) {
            if (!sandCovered.contains(candidate)) {
                pourGap = candidate;
                break;
            }
        }
        helper.assertTrue(pourGap >= 0, "Some open gap is not covered by the sand chain");
        SeshtaPapyrusData pourPapyrus = freshPapyrus(helper, player);
        SimpleContainer pourDesk = deskWith(pourPapyrus);
        sacrifice.setItem(0, new ItemStack(Items.SAND, 1));
        helper.assertTrue(DeskActions.sacrifice(player, pourDesk, sacrifice, pourGap), "Sand probes the gap by sacrifice");
        SimpleContainer phial = new SimpleContainer(1);
        phial.setItem(0, ClayPhialItem.createFilled(sand, 250));
        helper.assertTrue(!DeskActions.pour(player, pourDesk, phial, pourGap),
                "Pouring the same principles on the sacrificed gap is refused");
        helper.assertTrue(!ClayPhialItem.isEmpty(phial.getItem(0)), "A refused cross repeat does not spend the phial");
        helper.assertTrue(dataOf(pourDesk).probes().size() == 1, "A refused cross repeat logs nothing");
        helper.succeed();
    }

    public static void readingFillsOnlyKnownFittingChains(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Seshta seshta = natron(helper);
        Chain dirt = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.SAP, 1));
        SeshtaPapyrusData before = freshPapyrus(helper, player);
        SimpleContainer desk = deskWith(before);

        helper.assertTrue(!DeskActions.read(player, desk, dirt, -1), "A reading the player does not know is refused");
        helper.assertTrue(dataOf(desk).equals(before), "A refused reading changes nothing");
        helper.assertTrue(!Readings.isSpent(player, dirt), "An unknown reading is not spent");

        Readings.add(player, Items.DIRT);
        List<SequenceFit.Fit> fits = SequenceFit.fits(Seshta.expand(dirt.links()), seshta.principles(), before.unfilledPositions());
        helper.assertTrue(!fits.isEmpty(), "The dirt chain fits the natron seshta somewhere");
        Set<Integer> covered = new HashSet<>();
        for (SequenceFit.Fit fit : fits) {
            covered.addAll(fit.fills());
        }
        int coveredGap = fits.getFirst().fills().iterator().next();
        int uncoveredGap = -1;
        for (int gap : before.unfilledPositions()) {
            if (!covered.contains(gap)) {
                uncoveredGap = gap;
                break;
            }
        }
        helper.assertTrue(uncoveredGap >= 0, "Some open gap is not covered by the dirt chain");

        helper.assertTrue(!DeskActions.read(player, desk, dirt, -1), "A known reading without a selected gap is refused");
        helper.assertTrue(dataOf(desk).equals(before), "A reading without a selected gap changes nothing");
        helper.assertTrue(!Readings.isSpent(player, dirt), "A reading refused for want of a gap is not spent");

        helper.assertTrue(!DeskActions.read(player, desk, dirt, uncoveredGap),
                "A known reading that does not cover the selected gap is refused");
        helper.assertTrue(dataOf(desk).equals(before), "A reading at the wrong gap changes nothing");
        helper.assertTrue(!Readings.isSpent(player, dirt), "A reading refused at the wrong gap is not spent");

        Set<Integer> expectedFills = clickFills(dirt, seshta, before, coveredGap);
        helper.assertTrue(!expectedFills.isEmpty(), "The covered gap has a placement");
        helper.assertTrue(DeskActions.read(player, desk, dirt, coveredGap), "A known reading covering the selected gap is used");
        for (int gap : expectedFills) {
            helper.assertTrue(dataOf(desk).gap(gap).orElseThrow().isFilled(), "The placement the click fills is filled");
        }
        long filled = dataOf(desk).gaps().stream().filter(SeshtaPapyrusData.Gap::isFilled).count();
        helper.assertTrue(filled == expectedFills.size(), "One click fills exactly one placement, got " + filled + " gaps");
        helper.assertTrue(Readings.isSpent(player, dirt), "A used reading is spent");

        // Spent for good: another papyrus, another click, the same refusal, and no listing in its view.
        SeshtaPapyrusData second = freshPapyrus(helper, player);
        SimpleContainer secondDesk = deskWith(second);
        helper.assertTrue(!DeskActions.read(player, secondDesk, dirt, coveredGap), "A spent reading is refused on another papyrus");
        helper.assertTrue(dataOf(secondDesk).equals(second), "A spent reading changes nothing");
        DeskView view = DeskActions.view(player, SeshtaPapyrusItem.create(second));
        helper.assertTrue(view.fitting().stream().noneMatch(fitting -> fitting.chain().equals(dirt)),
                "A spent reading is not listed in the desk");

        // Reading the item again does not un-spend it, and the spent chain survives a save.
        Readings.read(player, new ItemStack(Items.DIRT));
        helper.assertTrue(Readings.isSpent(player, dirt), "Re-reading the item does not un-spend its chain");
        JsonElement json = ReadingsData.CODEC.codec().encodeStart(JsonOps.INSTANCE, Readings.data(player)).getOrThrow();
        ReadingsData loaded = ReadingsData.CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow();
        helper.assertTrue(loaded.isSpent(dirt), "A spent chain survives a save");
        helper.succeed();
    }

    public static void candidatesMustBeEligibleAndUnfilled(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        SeshtaPapyrusData before = freshPapyrus(helper, player);
        SimpleContainer desk = deskWith(before);
        int gap = before.unfilledPositions().iterator().next();
        Identifier silt = PrincipiaMagica.loc("silt");

        helper.assertTrue(!DeskActions.toggleCandidate(player, desk, gap, PrincipiaMagica.loc("stele"), true),
                "An exalted principle is not a candidate at T1");
        helper.assertTrue(!DeskActions.toggleCandidate(player, desk, 99, silt, true), "A position that is not a gap is refused");
        helper.assertTrue(DeskActions.toggleCandidate(player, desk, gap, silt, true), "A silt candidate is crossed out");
        helper.assertTrue(dataOf(desk).gap(gap).orElseThrow().crossedOut().contains(silt), "The crossing out is stored on the gap");
        helper.assertTrue(DeskActions.toggleCandidate(player, desk, gap, silt, false), "The crossing out can be undone");
        helper.assertTrue(dataOf(desk).gap(gap).orElseThrow().crossedOut().isEmpty(), "The undo removes the candidate");
        helper.succeed();
    }

    public static void viewNeverRevealsOpenGaps(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Seshta seshta = natron(helper);
        ItemStack papyrus = SeshtaPapyrusItem.create(freshPapyrus(helper, player));
        DeskView view = DeskActions.view(player, papyrus);
        Set<Integer> open = SeshtaPapyrusItem.data(papyrus).orElseThrow().unfilledPositions();

        helper.assertTrue(view.length() == seshta.principles().size(), "The view has the seshta's length");
        for (int position = 0; position < view.length(); position++) {
            if (open.contains(position)) {
                helper.assertTrue(view.revealed().get(position).isEmpty(), "An open gap is hidden at " + position);
            } else {
                helper.assertTrue(view.revealed().get(position).isPresent()
                                && view.revealed().get(position).get().equals(seshta.principles().get(position)),
                        "A known position shows its principle at " + position);
            }
        }
        helper.succeed();
    }

       /**
     * The desk fits 320 by 264 scaled pixels, its panels are separate, and nothing is drawn into a panel border. Every content rectangle of
     * the upper panel lies inside its content inset, every inventory slot frame lies inside the inventory's inset, and every scroll area lies
     * inside the upper content with room for at least four rows. The menu slots are where the layout puts them.
     */
    public static void deskLayoutFitsAndAlignsSlots(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        ScribesDeskMenu menu = new ScribesDeskMenu(0, player.getInventory(), BlockPos.ZERO);
        helper.assertTrue(ScribesDeskLayout.WIDTH <= 320 && ScribesDeskLayout.HEIGHT <= 270,
                "The desk must fit 320x270 scaled pixels, got " + ScribesDeskLayout.WIDTH + "x" + ScribesDeskLayout.HEIGHT);
        helper.assertTrue(ScribesDeskLayout.INVENTORY_PANEL_Y == ScribesDeskLayout.PANEL_HEIGHT + ScribesDeskLayout.PANEL_GAP,
                "The inventory panel sits below the upper panel with the gap");
        helper.assertTrue(ScribesDeskLayout.INVENTORY_PANEL.insideOf(new ScribesDeskLayout.Rect(0, 0, ScribesDeskLayout.WIDTH, ScribesDeskLayout.HEIGHT)),
                "The inventory panel lies inside the screen");
        helper.assertTrue(ScribesDeskLayout.CONTENT.equals(new ScribesDeskLayout.Rect(ScribesDeskLayout.BORDER + ScribesDeskLayout.PADDING,
                        ScribesDeskLayout.BORDER + ScribesDeskLayout.PADDING, ScribesDeskLayout.PANEL_WIDTH - 2 * ScribesDeskLayout.INSET,
                        ScribesDeskLayout.PANEL_HEIGHT - 2 * ScribesDeskLayout.INSET)),
                "The content inset is the border plus the padding on every side");

        var content = ScribesDeskLayout.CONTENT;
        for (var rect : ScribesDeskLayout.contentRects()) {
            helper.assertTrue(rect.insideOf(content), "Content rectangle " + rect + " lies outside the content inset " + content);
        }
        for (var area : ScribesDeskLayout.scrollAreas()) {
            helper.assertTrue(area.insideOf(content), "Scroll area " + area + " lies outside the content inset " + content);
            helper.assertTrue(area.height() >= 4 * ScribesDeskLayout.ROW_PITCH || area.width() >= 4 * ScribesDeskLayout.CARTOUCHE_STEP
                    || area == ScribesDeskLayout.SESHTA, "Scroll area " + area + " shows at least four rows");
        }
        helper.assertTrue(ScribesDeskLayout.SESHTA_SCROLLBAR.insideOf(content), "The seshta scrollbar lies inside the content inset");

        // The lower columns never overlap, so the text and the grids of one column cannot run into the next.
        var columns = ScribesDeskLayout.columns();
        for (int first = 0; first < columns.size(); first++) {
            var a = columns.get(first);
            helper.assertTrue(a.insideOf(content), "Column " + a + " lies outside the content inset " + content);
            for (int second = first + 1; second < columns.size(); second++) {
                var b = columns.get(second);
                boolean apart = a.right() <= b.x() || b.right() <= a.x() || a.bottom() <= b.y() || b.bottom() <= a.y();
                helper.assertTrue(apart, "Columns " + a + " and " + b + " overlap");
            }
        }
        var probeColumn = ScribesDeskLayout.PROBE_COLUMN;
        helper.assertTrue(ScribesDeskLayout.PROBE_AREA.insideOf(probeColumn), "The probe rows lie inside the probe column");
        helper.assertTrue(ScribesDeskLayout.PROBE_AREA.height() == ScribesDeskLayout.LIST_ROWS * ScribesDeskLayout.ROW_PITCH,
                "The probe rows fill exactly " + ScribesDeskLayout.LIST_ROWS + " rows, no partial row at the bottom");
        helper.assertTrue(ScribesDeskLayout.HEADER_PROBES.bottom() <= ScribesDeskLayout.PROBE_AREA.y(), "The header lies above the rows");

        // The info button sits in the top right corner of the upper panel, 2 pixels inside the innermost pixel of the border, on the top and on
        // the right. It is the one rectangle in the padding band, so the corner rectangles are checked against the border, not the content.
        var info = ScribesDeskLayout.INFO_BUTTON;
        var panelInner = new ScribesDeskLayout.Rect(0, 0, ScribesDeskLayout.PANEL_WIDTH, ScribesDeskLayout.PANEL_HEIGHT).inset(ScribesDeskLayout.BORDER);
        helper.assertTrue(info.y() == ScribesDeskLayout.BORDER + ScribesDeskLayout.BORDER_GAP
                        && info.right() == ScribesDeskLayout.PANEL_WIDTH - ScribesDeskLayout.BORDER - ScribesDeskLayout.BORDER_GAP,
                "The info button is " + ScribesDeskLayout.BORDER_GAP + " pixels inside the top and the right border, got " + info);
        for (var rect : ScribesDeskLayout.cornerRects()) {
            helper.assertTrue(rect.insideOf(panelInner), "Corner rectangle " + rect + " lies outside the border " + panelInner);
        }
        helper.assertTrue(info.x() >= ScribesDeskLayout.TITLE.right(), "The info button lies right of the title");

        // The tutorial layer covers the content with its text above its buttons. Every part lies inside the content inset.
        var frame = ScribesDeskLayout.TUTORIAL_FRAME;
        var body = ScribesDeskLayout.TUTORIAL_BODY;
        helper.assertTrue(frame.insideOf(content), "The tutorial frame lies inside the content inset");
        helper.assertTrue(body.insideOf(frame) && body.bottom() <= ScribesDeskLayout.TUTORIAL_PREV.y(),
                "The tutorial text lies inside the frame, above its buttons");
        helper.assertTrue(ScribesDeskLayout.TUTORIAL_PREV.insideOf(frame) && ScribesDeskLayout.TUTORIAL_NEXT.insideOf(frame)
                && ScribesDeskLayout.TUTORIAL_PAGE.insideOf(frame), "The tutorial buttons and page indicator lie inside the frame");
        helper.assertTrue(ScribesDeskLayout.TUTORIAL_PAGE.right() <= ScribesDeskLayout.TUTORIAL_NEXT.x()
                && ScribesDeskLayout.TUTORIAL_PREV.right() <= ScribesDeskLayout.TUTORIAL_PAGE.x(), "The page indicator sits between the buttons");
        helper.assertTrue(ScribesDeskLayout.TUTORIAL_TITLE.insideOf(frame) && ScribesDeskLayout.TUTORIAL_TITLE.bottom() <= body.y(),
                "The overlay's title band lies inside the frame, above the text");

        // The overlay draws and hit tests in screen pixels through one translation, so a button's click area is the rectangle it is drawn in.
        // The centre of a moved button hits it, and the points just outside it miss.
        var next = ScribesDeskLayout.translate(ScribesDeskLayout.TUTORIAL_NEXT, 100, 50);
        helper.assertTrue(next.x() == ScribesDeskLayout.TUTORIAL_NEXT.x() + 100 && next.y() == ScribesDeskLayout.TUTORIAL_NEXT.y() + 50,
                "The screen position moves the button by the origin");
        helper.assertTrue(ScribesDeskLayout.contains(next, next.x() + next.width() / 2.0, next.y() + next.height() / 2.0), "The centre of a button hits it");
        helper.assertTrue(!ScribesDeskLayout.contains(next, next.x() - 1, next.y() + 1), "A point left of a button misses it");
        helper.assertTrue(!ScribesDeskLayout.contains(next, next.right(), next.y()), "The right edge lies outside a button");

        // The hint of an empty papyrus slot lies beside the slot, as tall as the slot's frame, so its one or two lines centre on it.
        var hint = ScribesDeskLayout.PAPYRUS_HINT;
        helper.assertTrue(hint.insideOf(content) && hint.x() >= ScribesDeskLayout.SESHTA_PAPYRUS.right(), "The papyrus hint lies beside the papyrus frame");
        helper.assertTrue(hint.y() == ScribesDeskLayout.SESHTA_PAPYRUS.y() && hint.height() == ScribesDeskLayout.SESHTA_PAPYRUS.height(),
                "The papyrus hint is as tall as the papyrus frame, so it centres on it");
        // A row's frame is drawn inside the row, and the row inside the rows' scissor: the first and the last visible rows, and rows at any
        // scroll position, all keep the frame.
        var rows = ScribesDeskLayout.PROBE_AREA;
        for (int visible = 0; visible < ScribesDeskLayout.LIST_ROWS; visible++) {
            var row = ScribesDeskLayout.probeRow(rows.y() + visible * ScribesDeskLayout.ROW_PITCH);
            helper.assertTrue(row.insideOf(rows), "Visible row " + visible + " lies inside the rows' scissor: " + row);
            helper.assertTrue(row.height() == ScribesDeskLayout.ROW_PITCH && row.right() <= probeColumn.x() + ScribesDeskLayout.contentWidth(probeColumn),
                    "A row is one pitch high and stays left of the scrollbar");
        }
        helper.assertTrue(ScribesDeskLayout.probeRow(rows.y()).y() == rows.y() && ScribesDeskLayout.probeRow(rows.bottom() - ScribesDeskLayout.ROW_PITCH).bottom() == rows.bottom(),
                "The first and last rows fill the top and bottom of the rows");
        int gridRight = ScribesDeskLayout.CANDIDATE_X + (ScribesDeskLayout.CANDIDATE_COLUMNS - 1) * ScribesDeskLayout.CANDIDATE_STEP_X
                + ScribesDeskLayout.CANDIDATE_CELL;
        helper.assertTrue(gridRight <= ScribesDeskLayout.CANDIDATE_AREA.x() + ScribesDeskLayout.contentWidth(ScribesDeskLayout.CANDIDATE_AREA),
                "The candidate grid fits its list, left of the scrollbar");

        // Reading rows: a gap separates two rows, the icons fit inside a row with room above and below, and every row lies in the area.
        helper.assertTrue(ScribesDeskLayout.READING_ROW_HEIGHT + ScribesDeskLayout.READING_ROW_GAP == ScribesDeskLayout.ROW_PITCH,
                "A reading row and its gap make one pitch");
        helper.assertTrue(ScribesDeskLayout.READING_ROW_GAP >= 2, "Two reading rows are separated by at least 2 pixels");
        helper.assertTrue(ScribesDeskLayout.READING_ICON_TOP >= 1
                && ScribesDeskLayout.READING_ICON_TOP + ScribesDeskLayout.READING_ICON <= ScribesDeskLayout.READING_ROW_HEIGHT - 1,
                "The reading icons leave a pixel above and below inside the row");
        var readings = ScribesDeskLayout.READINGS_AREA;
        for (int row = 0; row < readings.height() / ScribesDeskLayout.ROW_PITCH; row++) {
            var rowRect = new ScribesDeskLayout.Rect(readings.x(), readings.y() + row * ScribesDeskLayout.ROW_PITCH,
                    ScribesDeskLayout.READING_ROW_WIDTH, ScribesDeskLayout.READING_ROW_HEIGHT);
            helper.assertTrue(rowRect.insideOf(readings), "Reading row " + row + " lies inside the readings area");
        }
        int lastIconRight = ScribesDeskLayout.READING_ICON_LEFT + (ScribesDeskLayout.READING_ICON_MAX - 1) * ScribesDeskLayout.READING_ICON_STEP
                + ScribesDeskLayout.READING_ICON;
        helper.assertTrue(lastIconRight <= ScribesDeskLayout.READING_ROW_WIDTH, "The reading icons fit inside the row");

        // The scrollbar math, for every list: a 120 pixel list in a 64 pixel viewport on a 60 pixel track has a 32 pixel thumb, and its offsets
        // run to 56.
        int track = 60;
        int viewport = 64;
        int listLength = 120;
        int max = listLength - viewport;
        int thumb = ScrollMath.thumbLength(track, viewport, listLength);
        helper.assertTrue(thumb == 32, "The thumb is the viewport's share of the track, got " + thumb);
        helper.assertTrue(ScrollMath.thumbLength(track, 4, 1000) == ScrollMath.MIN_THUMB, "A thumb is never smaller than the minimum");
        helper.assertTrue(ScrollMath.thumbLength(track, 64, 40) == track, "A list that fits fills the track with its thumb");
        helper.assertTrue(ScrollMath.thumbStart(track, thumb, 0, max) == 0, "The top of the list puts the thumb at the top of the track");
        helper.assertTrue(ScrollMath.thumbStart(track, thumb, max, max) == track - thumb, "The end of the list puts the thumb at the bottom");
        helper.assertTrue(ScrollMath.thumbStart(track, thumb, max * 2, max) == track - thumb, "An offset past the end is clamped to the end");
        for (int offset = 0; offset <= max; offset++) {
            int start = ScrollMath.thumbStart(track, thumb, offset, max);
            int back = ScrollMath.offsetAtThumbStart(track, thumb, start, max);
            helper.assertTrue(Math.abs(back - offset) <= 1, "A thumb position maps back to its offset, offset " + offset + " gave " + back);
        }
        helper.assertTrue(ScrollMath.offsetAtThumbStart(track, thumb, track - thumb, max) == max, "The thumb at the bottom is the end of the list");
        helper.assertTrue(ScrollMath.offsetAtThumbStart(track, thumb, -5, max) == 0, "A thumb above the track is the top of the list");

        // A drag moves the list by the mouse distance times the ratio of the list to the thumb's travel (28 here, so the ratio is 2).
        helper.assertTrue(ScrollMath.dragOffset(10, 20, 25, track, thumb, max) == 20, "A drag of 5 pixels moves the list by 10");
        helper.assertTrue(ScrollMath.dragOffset(10, 20, 1000, track, thumb, max) == max, "A drag past the track stops at the end");
        helper.assertTrue(ScrollMath.dragOffset(10, 20, -1000, track, thumb, max) == 0, "A drag past the top stops at the start");

        // A click on the track pages by one viewport towards the click, and stops at the ends. A click on the thumb grabs it instead.
        helper.assertTrue(ScrollMath.trackRegion(5, 10, thumb) == -1 && ScrollMath.trackRegion(10, 10, thumb) == 0
                && ScrollMath.trackRegion(41, 10, thumb) == 0 && ScrollMath.trackRegion(42, 10, thumb) == 1,
                "A track click is before, on, or after the thumb");
        helper.assertTrue(ScrollMath.pageOffset(0, viewport, max, 1) == max, "A page past the end stops at the end");
        helper.assertTrue(ScrollMath.pageOffset(max, viewport, max, -1) == 0, "A page before the start stops at the start");
        helper.assertTrue(ScrollMath.pageOffset(10, 20, 100, 1) == 30 && ScrollMath.pageOffset(10, 20, 100, -1) == 0,
                "A page moves one viewport in the direction of the click");

        // Every bar sits in the reserve: the probe bar lies right of the probe content, with the 2 pixel gap, inside the probe column.
        var probeBar = ScribesDeskLayout.verticalBar(ScribesDeskLayout.PROBE_AREA);
        helper.assertTrue(probeBar.x() >= ScribesDeskLayout.PROBE_AREA.x() + ScribesDeskLayout.contentWidth(ScribesDeskLayout.PROBE_AREA)
                + ScribesDeskLayout.BAR_GAP && probeBar.right() <= ScribesDeskLayout.PROBE_AREA.right(), "The probe bar sits right of the content, with its gap");
        helper.assertTrue(probeBar.height() == ScribesDeskLayout.PROBE_AREA.height(), "The vertical bar runs the height of its list");

        var inventory = ScribesDeskLayout.INVENTORY_CONTENT;
        for (var rect : ScribesDeskLayout.inventoryRects()) {
            helper.assertTrue(rect.insideOf(inventory), "Inventory slot frame " + rect + " lies outside the inventory inset " + inventory);
        }

        helper.assertTrue(menu.getSlot(0).x == ScribesDeskLayout.PAPYRUS_X && menu.getSlot(0).y == ScribesDeskLayout.PAPYRUS_Y, "Papyrus slot position");

        // Every vertical list keeps its scrollbar out of its content: the content ends a bar and a gap before the list's right edge.
        var probeArea = ScribesDeskLayout.PROBE_AREA;
        helper.assertTrue(ScribesDeskLayout.PROBE_ROW_WIDTH + ScribesDeskLayout.BAR_RESERVE <= probeArea.width(),
                "Probe rows leave room for the probe scrollbar");
        helper.assertTrue(ScribesDeskLayout.READING_ROW_WIDTH + ScribesDeskLayout.BAR_RESERVE <= ScribesDeskLayout.READINGS_AREA.width(),
                "Reading rows leave room for the readings scrollbar");
        helper.assertTrue(gridRight <= ScribesDeskLayout.CANDIDATE_AREA.right() - ScribesDeskLayout.BAR_RESERVE,
                "Candidate cells leave room for the candidates scrollbar");

        // The papyrus has its own frame at the left of the seshta row, its item and ghost inside the frame, and the seshta row clears the
        // offering slot.
        var papyrus = ScribesDeskLayout.SESHTA_PAPYRUS;
        helper.assertTrue(papyrus.insideOf(content), "The papyrus frame lies inside the content inset");
        helper.assertTrue(ScribesDeskLayout.PAPYRUS_X >= papyrus.x() && ScribesDeskLayout.PAPYRUS_X + 16 <= papyrus.right()
                && ScribesDeskLayout.PAPYRUS_Y >= papyrus.y() && ScribesDeskLayout.PAPYRUS_Y + 16 <= papyrus.bottom(), "The papyrus item and its ghost lie inside the frame");
        helper.assertTrue(ScribesDeskLayout.SESHTA.x() >= papyrus.right() && ScribesDeskLayout.SESHTA.right() <= ScribesDeskLayout.OFFERING_X - 4,
                "The seshta row lies between the papyrus frame and the offering slot");

        // The legend sits on the probe header line, right aligned, and clears the header title.
        var legend = ScribesDeskLayout.LEGEND;
        helper.assertTrue(legend.insideOf(ScribesDeskLayout.PROBE_COLUMN) && legend.right() <= probeColumn.x() + ScribesDeskLayout.contentWidth(probeColumn),
                "The legend lies in the probe column, left of its scrollbar");
        helper.assertTrue(legend.y() == ScribesDeskLayout.HEADER_PROBES.y() && legend.x() >= ScribesDeskLayout.HEADER_PROBES.x() + 40,
                "The legend sits on the header line, clear of the title");
        helper.assertTrue(menu.getSlot(1).x == ScribesDeskLayout.OFFERING_X && menu.getSlot(1).y == ScribesDeskLayout.OFFERING_Y,
                "Offering slot position");

        // The solved panel: the stamp is centred in the lower area, and the two lines are centred against the stamp. Odd sizes may be one
        // pixel off, so the centres may differ by one.
        var solvedArea = ScribesDeskLayout.SOLVED_AREA;
        var stamp = ScribesDeskLayout.STAMP;
        var solvedText = ScribesDeskLayout.SOLVED_TEXT;
        helper.assertTrue(solvedArea.y() == ScribesDeskLayout.LOWER_Y && solvedArea.bottom() == ScribesDeskLayout.LOWER_BOTTOM,
                "The solved panel fills the lower area");
        helper.assertTrue(Math.abs((stamp.y() - solvedArea.y()) - (solvedArea.bottom() - stamp.bottom())) <= 1,
                "The stamp is centred vertically in the lower area");
        helper.assertTrue(Math.abs((solvedText.y() + solvedText.height() / 2) - (stamp.y() + stamp.height() / 2)) <= 1,
                "The solved text is centred against the stamp");
        helper.assertTrue(solvedText.height() >= 2 * ScribesDeskLayout.SOLVED_LINE_HEIGHT && solvedText.x() >= stamp.right(),
                "The solved text has two lines and lies right of the stamp");
        helper.assertTrue(solvedText.insideOf(solvedArea) && stamp.insideOf(solvedArea) && solvedArea.insideOf(content),
                "The solved panel lies inside the content");
        helper.assertTrue(menu.getSlot(2).x == ScribesDeskLayout.PLAYER_INVENTORY_X && menu.getSlot(2).y == ScribesDeskLayout.PLAYER_MAIN_Y,
                "First player inventory slot position");
        helper.assertTrue(menu.getSlot(menu.slots.size() - 1).y == ScribesDeskLayout.PLAYER_HOTBAR_Y, "Last hotbar slot position");
        helper.assertTrue(menu.slots.size() == 2 + ScribesDeskLayout.PLAYER_MAIN_ROWS * ScribesDeskLayout.PLAYER_COLUMNS + ScribesDeskLayout.PLAYER_COLUMNS,
                "The menu has the papyrus, the offering slot and the player inventory");
        for (int index = 0; index < 2; index++) {
            var slot = menu.getSlot(index);
            helper.assertTrue(ScribesDeskLayout.slotFrame(slot.x, slot.y).insideOf(content), "Slot " + index + " frame lies inside the upper inset");
        }
        helper.succeed();
    }
    public static void solvedPapyrusReadGrantsTheFact(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Seshta seshta = natron(helper);
        SeshtaPapyrusData open = freshPapyrus(helper, player);
        helper.assertTrue(SeshtaProgression.read(player, open) == SeshtaProgression.ReadResult.NOT_SOLVED, "An unsolved papyrus grants nothing");
        helper.assertTrue(!ResearchServices.state().getStateFor(player).hasFact(PrincipiaResearch.SESHTA_NATRON.id()),
                "The fact stays closed for an open papyrus");

        SeshtaPapyrusData solved = solvedPapyrus(seshta, open);
        helper.assertTrue(solved.solved(), "Filling every gap solves the papyrus");
        helper.assertTrue(SeshtaProgression.read(player, solved) == SeshtaProgression.ReadResult.GRANTED, "A solved papyrus is read");
        helper.assertTrue(ResearchServices.state().getStateFor(player).hasFact(PrincipiaResearch.SESHTA_NATRON.id()),
                "Reading the natron papyrus grants the natron fact");
        helper.succeed();
    }

    /**
     * Reading a solved papyrus twice. The first read grants the fact, the second says it is known, and nothing is granted twice. Using the papyrus
     * in the hand is a success for a solved papyrus, and a failure for an open one, so the hand's use always reports something.
     */
    public static void solvedPapyrusReadTwiceReportsTheKnownFact(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Seshta seshta = natron(helper);
        SeshtaPapyrusData open = freshPapyrus(helper, player);
        SeshtaPapyrusData solved = solvedPapyrus(seshta, open);

        helper.assertTrue(SeshtaProgression.read(player, solved) == SeshtaProgression.ReadResult.GRANTED, "The first read grants the fact");
        helper.assertTrue(SeshtaProgression.read(player, solved) == SeshtaProgression.ReadResult.ALREADY_KNOWN,
                "The second read reports that the fact is known");
        helper.assertTrue(ResearchServices.state().getStateFor(player).hasFact(PrincipiaResearch.SESHTA_NATRON.id()),
                "The fact stays granted after the second read");

        player.setItemInHand(InteractionHand.MAIN_HAND, SeshtaPapyrusItem.create(solved));
        helper.assertTrue(ItemRegistry.SESHTA_PAPYRUS.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS,
                "Using a solved papyrus in the hand succeeds, again");
        player.setItemInHand(InteractionHand.MAIN_HAND, SeshtaPapyrusItem.create(open));
        helper.assertTrue(ItemRegistry.SESHTA_PAPYRUS.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND) == InteractionResult.FAIL,
                "Using an open papyrus in the hand fails");
        helper.succeed();
    }

    /**
     * @return the papyrus with every gap of the open papyrus filled with the seshta's principle.
     */
    private static SeshtaPapyrusData solvedPapyrus(Seshta seshta, SeshtaPapyrusData open) {
        SeshtaPapyrusData solved = open;
        for (int gap : open.unfilledPositions()) {
            solved = solved.withFilled(gap, seshta.principles().get(gap));
        }
        return solved;
    }

    /**
     * The desk's scribe half is at the clicked position, and its offering half lies on the side the facing turns clockwise. Each facing is
     * checked against the side written out here, so the offset convention is pinned.
     */
    public static void scribesDeskPlacesBothHalvesForEveryFacing(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            helper.assertTrue(placeDesk(helper, player, DESK, facing), "The desk is placed facing " + facing);
            Direction side = switch (facing) {
                case NORTH -> Direction.EAST;
                case EAST -> Direction.SOUTH;
                case SOUTH -> Direction.WEST;
                default -> Direction.NORTH;
            };
            BlockPos offering = DESK.relative(side);
            BlockState scribe = helper.getBlockState(DESK);
            BlockState partner = helper.getBlockState(offering);
            helper.assertTrue(scribe.is(BlockRegistry.SCRIBES_DESK.get()) && scribe.getValue(ScribesDeskBlock.PART) == DeskPart.SCRIBE
                    && scribe.getValue(BlockStateProperties.HORIZONTAL_FACING) == facing, "The scribe half is at the clicked position facing " + facing);
            helper.assertTrue(partner.is(BlockRegistry.SCRIBES_DESK.get()) && partner.getValue(ScribesDeskBlock.PART) == DeskPart.OFFERING
                    && partner.getValue(BlockStateProperties.HORIZONTAL_FACING) == facing, "The offering half lies " + side + " of the scribe half for facing "
                    + facing + ", got " + partner);
            helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(DESK)) instanceof ScribesDeskBlockEntity,
                    "The scribe half holds the block entity");
            helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(offering)) == null, "The offering half holds no block entity");
            clearDesk(helper, DESK, side);
        }
        helper.succeed();
    }

    /**
     * The desk is refused when its offering side is not replaceable: nothing is placed, and the blocker stays.
     */
    public static void scribesDeskRefusesPlacementWhenOfferingSideIsBlocked(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        BlockPos offering = DESK.east();
        helper.setBlock(offering, Blocks.STONE);
        helper.assertTrue(!placeDesk(helper, player, DESK, Direction.NORTH), "A desk is refused when its other half is blocked");
        helper.assertTrue(helper.getBlockState(DESK).isAir(), "A refused desk leaves no scribe half");
        helper.assertTrue(helper.getBlockState(offering).is(Blocks.STONE), "The blocking stone stays");
        helper.succeed();
    }

    /**
     * Breaking the offering half removes the scribe half too, and drops exactly one desk item and the papyrus of the scribe half.
     */
    public static void breakingOfferingHalfDropsOneDeskAndThePapyrus(GameTestHelper helper) {
        breakDeskAndCheckDrops(helper, true, false);
    }

    /**
     * Breaking the scribe half removes the offering half too, and drops exactly one desk item and the papyrus.
     */
    public static void breakingScribeHalfDropsOneDeskAndThePapyrus(GameTestHelper helper) {
        breakDeskAndCheckDrops(helper, false, false);
    }

    /**
     * Creative breaks drop nothing: no desk item, and no papyrus.
     */
    public static void creativeBreakDropsNothing(GameTestHelper helper) {
        breakDeskAndCheckDrops(helper, true, true);
    }

    /**
     * Using the offering half opens the menu of the scribe half, which holds the papyrus: the offering half's scribe position is the scribe
     * half's, and the menu of that position holds the papyrus. The menu is built without sending it, the test client cannot take the screen.
     */
    public static void offeringHalfOpensTheScribeMenu(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Direction facing = Direction.NORTH;
        helper.assertTrue(placeDesk(helper, player, DESK, facing), "The desk is placed");
        ScribesDeskBlockEntity desk = helper.getBlockEntity(DESK, ScribesDeskBlockEntity.class);
        desk.setItem(0, SeshtaPapyrusItem.create(freshPapyrus(helper, player)));

        BlockPos offering = helper.absolutePos(DESK.relative(facing.getClockWise()));
        BlockPos scribe = ScribesDeskBlock.scribePos(offering, helper.getLevel().getBlockState(offering));
        helper.assertTrue(scribe.equals(helper.absolutePos(DESK)), "The offering half opens the menu of the scribe half, got " + scribe);

        // The player stands at the desk, the menu is valid only within reach of its block entity.
        player.setPos(Vec3.atCenterOf(helper.absolutePos(DESK)));
        AbstractContainerMenu menu = ScribesDeskBlock.menuProvider(scribe).createMenu(0, player.getInventory(), player);
        helper.assertTrue(menu instanceof ScribesDeskMenu, "The desk menu is a ScribesDeskMenu");
        helper.assertTrue(((ScribesDeskMenu) menu).hasPapyrus(), "The menu holds the scribe half's papyrus");
        helper.assertTrue(((ScribesDeskMenu) menu).stillValid(player), "The menu is valid for the player at the desk");
        helper.succeed();
    }

    /**
     * The desk breaks quickly with an axe or a pickaxe: it is in both mineable tags, and its hardness is the planks' 2.0, so the tool speed
     * applies to it. The desk is not tagged as needing a tool, so it drops by hand as well.
     */
    public static void scribesDeskIsQuickWithAxeAndPickaxe(GameTestHelper helper) {
        BlockState desk = BlockRegistry.SCRIBES_DESK.get().defaultBlockState();
        helper.assertTrue(desk.is(BlockTags.MINEABLE_WITH_AXE), "The desk is mineable with an axe");
        helper.assertTrue(desk.is(BlockTags.MINEABLE_WITH_PICKAXE), "The desk is mineable with a pickaxe");
        helper.assertTrue(!desk.is(BlockTags.NEEDS_STONE_TOOL) && !desk.is(BlockTags.NEEDS_IRON_TOOL) && !desk.is(BlockTags.NEEDS_DIAMOND_TOOL),
                "The desk does not need a tool to drop");
        helper.assertTrue(desk.getDestroySpeed(helper.getLevel(), BlockPos.ZERO) == 2.0F, "The desk's hardness is the planks' 2.0");
        helper.succeed();
    }

    /**
     * Places the desk the way the item does: the scribe half at the position, facing the player, and the offering half beside it.
     *
     * @return false if the desk is refused.
     */
    private static boolean placeDesk(GameTestHelper helper, ServerPlayer player, BlockPos scribe, Direction facing) {
        BlockPos absolute = helper.absolutePos(scribe);
        // The player stands on the facing side, looking at the desk.
        player.setYRot(facing.getOpposite().toYRot());
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
        BlockPlaceContext context = new BlockPlaceContext(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        BlockState state = BlockRegistry.SCRIBES_DESK.get().getStateForPlacement(context);
        if (state == null) {
            return false;
        }
        helper.getLevel().setBlock(absolute, state, 3);
        BlockRegistry.SCRIBES_DESK.get().setPlacedBy(helper.getLevel(), absolute, state, player, new ItemStack(ItemRegistry.SCRIBES_DESK.get()));
        return true;
    }

    private static void clearDesk(GameTestHelper helper, BlockPos scribe, Direction side) {
        helper.setBlock(scribe, Blocks.AIR);
        helper.setBlock(scribe.relative(side), Blocks.AIR);
    }

    /**
     * Places a desk with a papyrus, breaks one half with the survival player's game mode, the way a click does, and checks what is left: both
     * halves are gone, and the drops are one desk item and the papyrus. In creative the papyrus and the item do not drop.
     */
    private static void breakDeskAndCheckDrops(GameTestHelper helper, boolean breakOffering, boolean creative) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        player.getAbilities().instabuild = creative;
        Direction facing = Direction.SOUTH;
        BlockPos offering = DESK.relative(facing.getClockWise());
        helper.assertTrue(placeDesk(helper, player, DESK, facing), "The desk is placed");
        SeshtaPapyrusData papyrus = freshPapyrus(helper, player);
        helper.getBlockEntity(DESK, ScribesDeskBlockEntity.class).setItem(0, SeshtaPapyrusItem.create(papyrus));

        player.gameMode.destroyBlock(helper.absolutePos(breakOffering ? offering : DESK));

        helper.assertTrue(helper.getBlockState(DESK).isAir() && helper.getBlockState(offering).isAir(), "Breaking one half removes both");
        int desks = 0;
        int papyruses = 0;
        for (ItemEntity entity : itemsNear(helper, DESK)) {
            ItemStack stack = entity.getItem();
            if (stack.is(ItemRegistry.SCRIBES_DESK.get())) {
                desks += stack.getCount();
            } else if (stack.is(ItemRegistry.SESHTA_PAPYRUS.get())) {
                papyruses++;
                helper.assertTrue(SeshtaPapyrusItem.data(stack).orElseThrow().equals(papyrus), "The dropped papyrus is the papyrus of the desk");
            }
        }
        int expectedDesks = creative ? 0 : 1;
        int expectedPapyruses = creative ? 0 : 1;
        helper.assertTrue(desks == expectedDesks, "Expected " + expectedDesks + " desk item(s) dropped, got " + desks);
        helper.assertTrue(papyruses == expectedPapyruses, "Expected " + expectedPapyruses + " papyrus(s) dropped, got " + papyruses);
        helper.succeed();
    }

    private static List<ItemEntity> itemsNear(GameTestHelper helper, BlockPos at) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(at)).inflate(4));
    }
}
