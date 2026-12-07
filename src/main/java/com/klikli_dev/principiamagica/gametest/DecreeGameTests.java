// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.datagen.decree.PrincipiaDecrees;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.research.decree.Decree;
import com.klikli_dev.principiamagica.content.research.decree.DecreeGaps;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteData;
import com.klikli_dev.principiamagica.content.research.decree.Mark;
import com.klikli_dev.principiamagica.content.research.decree.Marks;
import com.klikli_dev.principiamagica.content.research.decree.SequenceFit;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.JsonOps;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Pure logic of decrees: gap seeding, marks, sequence fit and validation.
 */
public class DecreeGameTests {

    /**
     * Expanded: 0 silt, 1 ash, 2 gleam (linking), 3 loam, 4 sap, 5 ash (linking), 6 ash.
     */
    private static final Decree SAMPLE = new Decree(
            PrincipiaMagica.loc("test_subject"),
            List.of(
                    new Link(PrincipleRegistry.SILT, 1),
                    new Link(PrincipleRegistry.ASH, 1),
                    new Link(PrincipleRegistry.GLEAM, 1),
                    new Link(PrincipleRegistry.LOAM, 1),
                    new Link(PrincipleRegistry.SAP, 1),
                    new Link(PrincipleRegistry.ASH, 2)
            ),
            List.of(2, 5),
            2,
            Decree.Tier.T1,
            PrincipiaMagica.loc("test_fact")
    );

    private static final UUID PLAYER_A = new UUID(1L, 2L);
    private static final UUID PLAYER_B = new UUID(3L, 4L);

    public static void decreeGapsFillTheCountOnEligiblePositions(GameTestHelper helper) {
        for (long seed = 0; seed < 50; seed++) {
            List<Integer> gaps = DecreeGaps.positions(SAMPLE, seed);
            helper.assertTrue(gaps.size() == 2, "Seed " + seed + " gave " + gaps.size() + " gaps, expected 2");
            helper.assertTrue(new HashSet<>(gaps).size() == gaps.size(), "Seed " + seed + " repeated a gap: " + gaps);
            helper.assertTrue(gaps.get(0) < gaps.get(1), "Gaps must be sorted: " + gaps);
            helper.assertTrue(gaps.get(0) >= 0 && gaps.get(1) < SAMPLE.principles().size(), "Gaps must be inside: " + gaps);
        }
        helper.succeed();
    }

    public static void decreeGapsAreDeterministicPerSeed(GameTestHelper helper) {
        for (long seed = 0; seed < 20; seed++) {
            helper.assertTrue(DecreeGaps.positions(SAMPLE, seed).equals(DecreeGaps.positions(SAMPLE, seed)),
                    "Seed " + seed + " gave different gaps on two calls");
        }
        helper.succeed();
    }

    public static void decreeGapsFavourLinkingPositions(GameTestHelper helper) {
        int[] hits = new int[SAMPLE.principles().size()];
        for (long seed = 0; seed < 1000; seed++) {
            for (int index : DecreeGaps.positions(SAMPLE, seed)) {
                hits[index]++;
            }
        }
        double linkingAverage = (hits[2] + hits[5]) / 2.0;
        double otherAverage = (hits[0] + hits[1] + hits[3] + hits[4] + hits[6]) / 5.0;
        helper.assertTrue(linkingAverage > otherAverage * 2,
                "Linking positions should be gaps far more often: linking " + linkingAverage + ", other " + otherAverage);
        helper.succeed();
    }

    public static void decreeGapsSkipExaltedAtT1(GameTestHelper helper) {
        Decree decree = new Decree(
                PrincipiaMagica.loc("test_subject"),
                List.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.STELE, 1),
                        new Link(PrincipleRegistry.GLEAM, 1), new Link(PrincipleRegistry.ASH, 1)),
                List.of(),
                3,
                Decree.Tier.T1,
                PrincipiaMagica.loc("test_fact")
        );
        for (long seed = 0; seed < 20; seed++) {
            helper.assertTrue(DecreeGaps.positions(decree, seed).equals(List.of(0, 2, 3)),
                    "Exalted stele must never be a gap at T1, got " + DecreeGaps.positions(decree, seed));
        }
        helper.succeed();
    }

    /**
     * Two gaps with the same answer could be solved by one reading, so the gaps get distinct answers when the decree allows it. When every
     * position shares an answer, the gaps are still picked.
     */
    public static void decreeGapsAvoidSharedAnswers(GameTestHelper helper) {
        Decree natronShaped = new Decree(PrincipiaMagica.loc("test_subject"),
                List.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1), new Link(PrincipleRegistry.GLEAM, 1),
                        new Link(PrincipleRegistry.SAP, 1), new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.SAP, 1)),
                List.of(3), 2, Decree.Tier.T1, PrincipiaMagica.loc("test_fact"));
        for (long seed = 0; seed < 200; seed++) {
            List<Integer> gaps = DecreeGaps.positions(natronShaped, seed);
            var principles = natronShaped.principles();
            helper.assertTrue(!Marks.of(principles.get(gaps.get(0)), principles.get(gaps.get(1))).equals(Mark.EXACT),
                    "Seed " + seed + " put two gaps on the same answer: " + gaps);
        }

        Decree allSap = new Decree(PrincipiaMagica.loc("test_subject"),
                List.of(new Link(PrincipleRegistry.SAP, 3)), List.of(), 2,
                Decree.Tier.T1, PrincipiaMagica.loc("test_fact"));
        helper.assertTrue(DecreeGaps.positions(allSap, 1).size() == 2, "Gaps are still picked when every answer is the same");
        helper.succeed();
    }

    public static void decreeSeedDiffersPerPlayer(GameTestHelper helper) {
        var decree = PrincipiaMagica.loc("natron");
        helper.assertTrue(DecreeGaps.seedFor(PLAYER_A, decree) != DecreeGaps.seedFor(PLAYER_B, decree),
                "Two players must get different seeds for the same decree");
        helper.assertTrue(DecreeGaps.seedFor(PLAYER_A, decree) != DecreeGaps.seedFor(PLAYER_A, PrincipiaMagica.loc("other")),
                "One player must get different seeds for different decrees");
        helper.succeed();
    }

    public static void marksExactTwinKinNone(GameTestHelper helper) {
        helper.assertTrue(Marks.of(PrincipleRegistry.SILT, PrincipleRegistry.SILT) == Mark.EXACT, "Silt against silt is exact");
        helper.assertTrue(Marks.of(PrincipleRegistry.MIRE, PrincipleRegistry.LOAM) == Mark.TWIN, "Mire against loam is a twin");
        helper.assertTrue(Marks.of(PrincipleRegistry.LOAM, PrincipleRegistry.MIRE) == Mark.TWIN, "Loam against mire is a twin");
        helper.assertTrue(Marks.of(PrincipleRegistry.LOAM, PrincipleRegistry.SILT) == Mark.KIN, "Loam against silt is kin");
        helper.assertTrue(Marks.of(PrincipleRegistry.SILT, PrincipleRegistry.LOAM) == Mark.KIN, "Silt against loam is kin");
        helper.assertTrue(Marks.of(PrincipleRegistry.GLEAM, PrincipleRegistry.LOAM) == Mark.NONE, "Gleam against loam shares nothing");
        helper.assertTrue(Marks.of(PrincipleRegistry.SILT, PrincipleRegistry.GLEAM) == Mark.NONE, "Silt against gleam shares nothing");
        helper.succeed();
    }

    public static void marksBestIsStrongestOverProbes(GameTestHelper helper) {
        helper.assertTrue(Marks.best(List.of(PrincipleRegistry.GLEAM, PrincipleRegistry.LOAM), PrincipleRegistry.SILT) == Mark.KIN,
                "Loam shares silt, which makes the best mark kin");
        helper.assertTrue(Marks.best(List.of(PrincipleRegistry.GLEAM, PrincipleRegistry.MIRE), PrincipleRegistry.LOAM) == Mark.TWIN,
                "Mire is the twin of loam");
        helper.assertTrue(Marks.best(List.of(PrincipleRegistry.LOAM, PrincipleRegistry.SILT), PrincipleRegistry.SILT) == Mark.EXACT,
                "Silt is exact");
        helper.assertTrue(Marks.best(List.of(), PrincipleRegistry.SILT) == Mark.NONE, "No probes means no mark");
        helper.succeed();
    }

    public static void fitSingleLinkFillsItsAnswer(GameTestHelper helper) {
        var sequence = SAMPLE.principles();
        var fits = SequenceFit.fits(List.of(PrincipleRegistry.GLEAM), sequence, Set.of(2));
        helper.assertTrue(fits.size() == 1 && fits.getFirst().offset() == 2, "Gleam fits gap 2 only, got " + fits);
        helper.assertTrue(SequenceFit.fillable(List.of(PrincipleRegistry.SAP), sequence, Set.of(2)).isEmpty(),
                "Sap does not fit gap 2, which holds gleam");
        helper.succeed();
    }

    public static void fitNeedsAnUnfilledGap(GameTestHelper helper) {
        var sequence = SAMPLE.principles();
        helper.assertTrue(SequenceFit.fits(List.of(PrincipleRegistry.ASH), sequence, Set.of(2)).isEmpty(),
                "Ash matches known positions only when gap 2 is the one unfilled");
        helper.assertTrue(SequenceFit.fits(List.of(PrincipleRegistry.GLEAM), sequence, Set.of()).isEmpty(),
                "A fit with no unfilled gap fills nothing and is not a fit");
        helper.succeed();
    }

    public static void fitMustLieInsideTheDecree(GameTestHelper helper) {
        var sequence = SAMPLE.principles();
        // The decree ends with ash, ash. Three ash would overhang the end.
        helper.assertTrue(SequenceFit.fits(List.of(PrincipleRegistry.ASH, PrincipleRegistry.ASH, PrincipleRegistry.ASH), sequence,
                Set.of(6)).isEmpty(), "A chain that overhangs the decree must not fit");
        helper.assertTrue(SequenceFit.fillable(List.of(PrincipleRegistry.ASH, PrincipleRegistry.ASH), sequence, Set.of(6)).equals(Set.of(6)),
                "Ash ash at the end fits inside and fills the last gap");
        helper.succeed();
    }

    public static void fitEnumeratesEveryPlacement(GameTestHelper helper) {
        var sequence = SAMPLE.principles();
        var fits = SequenceFit.fits(List.of(PrincipleRegistry.ASH), sequence, Set.of(1, 5));
        helper.assertTrue(fits.size() == 2, "Ash fits at offsets 1, 5 and 6, but only 1 and 5 cover a gap, got " + fits);
        helper.assertTrue(SequenceFit.fillable(List.of(PrincipleRegistry.ASH), sequence, Set.of(1, 5)).equals(Set.of(1, 5)),
                "Every fitting placement fills its gap");
        helper.succeed();
    }

    public static void fitMultiplicityCountsConsecutiveLinks(GameTestHelper helper) {
        var sequence = SAMPLE.principles();
        var chain = Decree.expand(List.of(new Link(PrincipleRegistry.ASH, 2)));
        helper.assertTrue(chain.size() == 2, "Ash squared expands to two links");
        helper.assertTrue(SequenceFit.fillable(chain, sequence, Set.of(5, 6)).equals(Set.of(5, 6)),
                "Ash squared fits the last two positions");
        helper.assertTrue(SequenceFit.fillable(chain, sequence, Set.of(1)).isEmpty(),
                "Ash squared needs two ash in a row, the decree only has them at the end");
        helper.succeed();
    }

    /**
     * A click fills one placement: the one covering the selected gap, else the leftmost. A chain that fits at several places keeps all of
     * them as placements, so the desk can show which one a click fills.
     */
    public static void fitChoosesOnePlacement(GameTestHelper helper) {
        List<List<Integer>> placements = List.of(List.of(0), List.of(2), List.of(4));
        helper.assertTrue(SequenceFit.choose(placements, 2) == 1, "The placement covering the selected gap wins");
        helper.assertTrue(SequenceFit.choose(placements, -1) == 0, "Without a selected gap the leftmost placement wins");
        helper.assertTrue(SequenceFit.choose(placements, 9) == 0, "A selected gap no placement covers falls back to the leftmost");
        helper.assertTrue(SequenceFit.choose(List.of(), 2) == -1, "No placement chooses nothing");
        helper.assertTrue(SequenceFit.choose(List.of(List.of(1, 2), List.of(2)), 2) == 0, "The first placement covering the gap wins");

        var sequence = Decree.expand(List.of(new Link(PrincipleRegistry.ASH, 1), new Link(PrincipleRegistry.SILT, 1),
                new Link(PrincipleRegistry.ASH, 1), new Link(PrincipleRegistry.GLEAM, 1), new Link(PrincipleRegistry.ASH, 1)));
        var fits = SequenceFit.fits(List.of(PrincipleRegistry.ASH), sequence, Set.of(0, 2, 4));
        helper.assertTrue(fits.size() == 3, "A single ash fits at three places, got " + fits.size());
        helper.assertTrue(SequenceFit.choose(SequenceFit.placementsOf(fits), 4) == 2, "A click on the gap at four fills the place at four");
        helper.assertTrue(SequenceFit.choose(SequenceFit.placementsOf(fits), -1) == 0, "A click without a gap fills the leftmost place");
        helper.succeed();
    }

    public static void fitRejectsMismatch(GameTestHelper helper) {
        var sequence = SAMPLE.principles();
        helper.assertTrue(SequenceFit.fits(List.of(PrincipleRegistry.SILT, PrincipleRegistry.GLEAM), sequence, Set.of(2)).isEmpty(),
                "Silt gleam is not in the decree");
        helper.assertTrue(SequenceFit.fits(List.of(), sequence, Set.of(2)).isEmpty(), "An empty chain never fits");
        helper.succeed();
    }

    public static void decreeNoteFillsAndSolves(GameTestHelper helper) {
        var id = PrincipiaMagica.loc("test_subject");
        DecreeNoteData note = DecreeNoteData.fresh(id, 7L, List.of(2, 5));
        helper.assertTrue(!note.solved() && note.unfilledPositions().equals(Set.of(2, 5)), "A fresh note has every gap open");

        note = note.withFilled(2, PrincipleRegistry.GLEAM);
        helper.assertTrue(!note.solved() && note.unfilledPositions().equals(Set.of(5)), "One filled gap leaves the other open");

        note = note.withFilled(2, PrincipleRegistry.SILT);
        helper.assertTrue(note.gap(2).orElseThrow().filled().orElseThrow().equals(PrincipleRegistry.GLEAM),
                "A filled gap keeps its first principle");

        note = note.withFilled(5, PrincipleRegistry.ASH);
        helper.assertTrue(note.solved(), "All gaps filled solves the note");
        helper.succeed();
    }

    public static void decreeNoteKeepsEveryProbeRowWithItsGap(GameTestHelper helper) {
        var id = PrincipiaMagica.loc("test_subject");
        var item = Either.<Identifier, Chain>left(PrincipiaMagica.loc("sand"));
        DecreeNoteData note = DecreeNoteData.fresh(id, 7L, List.of(2, 5))
                .withProbe(item, 2, Mark.KIN)
                .withProbe(item, 5, Mark.NONE)
                .withProbe(item, 2, Mark.EXACT);
        helper.assertTrue(note.probes().size() == 3, "Every probe is its own row, even for the same item and gap");
        helper.assertTrue(note.probes().getFirst().position() == 2 && note.probes().getFirst().mark() == Mark.KIN,
                "A row keeps the gap it was made on and its mark");
        helper.assertTrue(note.probes().get(1).markAt(2).isEmpty(), "A row has no mark for any other gap");
        helper.assertTrue(note.probesAt(2).size() == 2 && note.probesAt(2).getFirst().mark() == Mark.EXACT,
                "The probes of a gap are listed newest first");
        helper.assertTrue(note.probesAt(5).size() == 1, "A gap lists only its own probes");
        helper.assertTrue(note.bestMark(2).orElseThrow() == Mark.EXACT, "The best mark of a gap is the strongest of its rows");
        helper.assertTrue(note.bestMark(5).orElseThrow() == Mark.NONE, "A gap with only a none mark has the none best mark");

        DecreeNoteData crossed = note.withCandidate(2, PrincipiaMagica.loc("gleam"), true).withCandidate(2, PrincipiaMagica.loc("gleam"), true);
        helper.assertTrue(crossed.gap(2).orElseThrow().crossedOut().size() == 1, "A candidate is crossed out once");
        helper.assertTrue(crossed.withCandidate(2, PrincipiaMagica.loc("gleam"), false).gap(2).orElseThrow().crossedOut().isEmpty(),
                "Crossing out can be undone");
        helper.succeed();
    }

    /**
     * Without an explicit count a decree hides every eligible position but its tier's anchors: one at T1, two at T2 and T3. At least one gap
     * always results. An explicit count is kept, and validated against the eligible positions.
     */
    public static void decreeDefaultGapsHideEveryPositionButTheAnchors(GameTestHelper helper) {
        List<Link> sequence = List.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.SAP, 1),
                new Link(PrincipleRegistry.GLEAM, 1), new Link(PrincipleRegistry.LOAM, 1), new Link(PrincipleRegistry.MIRE, 1),
                new Link(PrincipleRegistry.SILT, 1));
        helper.assertTrue(Decree.expand(sequence).size() == 6, "The sample sequence has six positions");
        helper.assertTrue(Decree.defaultGaps(Decree.Tier.T1, sequence) == 5, "T1 keeps one anchor: 6 - 1 = 5 gaps");
        helper.assertTrue(Decree.defaultGaps(Decree.Tier.T2, sequence) == 4, "T2 keeps two anchors: 6 - 2 = 4 gaps");
        helper.assertTrue(Decree.defaultGaps(Decree.Tier.T3, sequence) == 4, "T3 keeps two anchors: 6 - 2 = 4 gaps");
        helper.assertTrue(Decree.defaultGaps(Decree.Tier.T2, List.of(new Link(PrincipleRegistry.SILT, 1))) == 1,
                "A sequence with fewer positions than anchors keeps one gap");

        Identifier id = PrincipiaMagica.loc("test_default_gaps");
        Identifier fact = PrincipiaMagica.loc("test_fact");
        for (Decree.Tier tier : Decree.Tier.values()) {
            Decree decree = Decree.withDefaultGaps(id, sequence, List.of(), tier, fact);
            helper.assertTrue(DecreeGaps.positions(decree, 7L).size() == decree.gaps(), "The default count of " + tier + " is picked");
            helper.assertTrue(Decree.validate(decree).result().isPresent(), "The default of " + tier + " is a valid decree");
            helper.assertTrue(6 - decree.gaps() == tier.anchors(), "The anchors of " + tier + " stay visible");
        }

        Decree explicit = new Decree(id, sequence, List.of(), 3, Decree.Tier.T2, fact);
        helper.assertTrue(Decree.validate(explicit).result().isPresent(), "An explicit count of three is valid");
        helper.assertTrue(Decree.validate(new Decree(id, sequence, List.of(), 7, Decree.Tier.T1, fact))
                .error().isPresent(), "More gaps than eligible positions is refused");
        helper.assertTrue(Decree.validate(new Decree(id, sequence, List.of(), 0, Decree.Tier.T1, fact))
                .error().isPresent(), "A decree with no gap is refused");
        helper.succeed();
    }

    /**
     * The anchors of the default are the positions the gap picks leave, and the linking weight keeps the linking positions hidden: the natron
     * decree's linking position is a gap in most seeds, so the visible anchor is almost always a plain position.
     */
    /**
     * @return the natron decree, as the datapack loaded it.
     */
    private static Decree natron(GameTestHelper helper) {
        return helper.getLevel().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.DECREE)
                .get(PrincipiaDecrees.NATRON).orElseThrow().value();
    }

    public static void decreeDefaultAnchorsAreMostlyNonLinking(GameTestHelper helper) {
        Decree natron = natron(helper);
        int linkingGaps = 0;
        for (long seed = 0; seed < 20; seed++) {
            if (DecreeGaps.positions(natron, seed).contains(natron.linking().getFirst())) {
                linkingGaps++;
            }
        }
        helper.assertTrue(linkingGaps >= 15, "The linking position is a gap in most seeds, got " + linkingGaps + " of 20");
        helper.succeed();
    }

    public static void decreeValidationRejectsImpossibleDecrees(GameTestHelper helper) {
        helper.assertTrue(Decree.validate(SAMPLE).result().isPresent(), "The sample decree is valid");

        Decree tooManyGaps = new Decree(PrincipiaMagica.loc("test_subject"),
                List.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.STELE, 1)), List.of(), 2,
                Decree.Tier.T1, PrincipiaMagica.loc("test_fact"));
        helper.assertTrue(Decree.validate(tooManyGaps).result().isEmpty(),
                "Two gaps cannot fit when only one position is eligible at T1");

        Decree badLinking = new Decree(PrincipiaMagica.loc("test_subject"),
                List.of(new Link(PrincipleRegistry.SILT, 1)), List.of(4), 0,
                Decree.Tier.T1, PrincipiaMagica.loc("test_fact"));
        helper.assertTrue(Decree.validate(badLinking).result().isEmpty(), "Linking index outside the sequence is refused");
        helper.succeed();
    }

    public static void networkCodecDecodesKnownPackWithoutGaps(GameTestHelper helper) {
        RegistryOps<JsonElement> ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        Decree natron = natron(helper);
        JsonObject datapackJson = Decree.CODEC.encodeStart(ops, natron).getOrThrow().getAsJsonObject();
        helper.assertTrue(!datapackJson.has("gaps"), "Default-gap decree should omit gaps in datapack JSON");

        Decree decoded = Decree.NETWORK_CODEC.parse(ops, datapackJson).getOrThrow();
        helper.assertTrue(decoded.gaps() == natron.gaps(), "Network codec should compute default gaps, expected " + natron.gaps() + " got " + decoded.gaps());
        helper.assertTrue(decoded.sequence().isEmpty(), "Client network decree must keep sequence empty");

        JsonObject wireJson = Decree.NETWORK_CODEC.encodeStart(ops, natron).getOrThrow().getAsJsonObject();
        helper.assertTrue(!wireJson.has("sequence"), "Network codec must not serialize hidden sequence");
        helper.assertTrue(wireJson.get("gaps").getAsInt() == natron.gaps(), "Network codec should serialize explicit gaps");
        helper.succeed();
    }
}
