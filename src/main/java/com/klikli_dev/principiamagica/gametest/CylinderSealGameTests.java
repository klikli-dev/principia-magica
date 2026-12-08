// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.archaeology.relic.FindProfiles;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicFind;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayload;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayloadType;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayloads;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.CylinderSeal;
import com.klikli_dev.principiamagica.content.archaeology.seal.Attunement;
import com.klikli_dev.principiamagica.content.archaeology.seal.CylinderSealData;
import com.klikli_dev.principiamagica.content.archaeology.seal.CylinderSealItem;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.decree.Decree;
import com.klikli_dev.principiamagica.content.research.decree.DecreeGaps;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteData;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteItem;
import com.klikli_dev.principiamagica.content.research.desk.DeskActions;
import com.klikli_dev.principiamagica.datagen.decree.PrincipiaDecrees;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The cylinder seals: one charge probes every open gap of the note, crosses out what it rules out, is refused when it rules out nothing new,
 * and crumbles after its last charge.
 */
public final class CylinderSealGameTests {

    private CylinderSealGameTests() {
    }

    /**
     * A seal probes every open gap at once. Each eligible candidate of each gap that gives the other answer to the attunement is crossed out,
     * and nothing else is. The gap's own principle is never crossed out, and one charge is spent.
     */
    public static void sealCrossesOutInconsistentCandidates(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack note = RelicGameTests.natronNote(player);
        DecreeNoteData before = DecreeNoteItem.data(note).orElseThrow();
        Decree decree = RelicGameTests.natron(helper);

        SimpleContainer noteSlot = new SimpleContainer(1);
        noteSlot.setItem(0, note);
        SimpleContainer sealSlot = new SimpleContainer(1);
        sealSlot.setItem(0, CylinderSealItem.create(Attunement.SILT));

        helper.assertTrue(DeskActions.seal(player, noteSlot, sealSlot), "A seal with charges should probe the note");
        DecreeNoteData after = DecreeNoteItem.data(noteSlot.getItem(0)).orElseThrow();

        int crossed = 0;
        for (int gap : before.unfilledPositions()) {
            Holder<Principle> own = decree.principles().get(gap);
            boolean answer = Attunement.SILT.holds(own);
            List<Identifier> crossedOut = after.gap(gap).orElseThrow().crossedOut();
            helper.assertTrue(!crossedOut.contains(own.unwrapKey().orElseThrow().identifier()),
                    "The gap's own principle should never be crossed out");
            for (Identifier id : crossedOut) {
                helper.assertTrue(Attunement.SILT.holds(principle(id)) != answer,
                        "A crossed out candidate must give the other answer, got " + id + " at gap " + gap);
                crossed++;
            }
            for (Holder.Reference<Principle> candidate : PrincipiaMagicaRegistries.PRINCIPLE.listElements().toList()) {
                if (!Decree.isEligible(decree.tier(), candidate) || Attunement.SILT.holds(candidate) == answer) {
                    continue;
                }
                Identifier id = candidate.unwrapKey().orElseThrow().identifier();
                helper.assertTrue(crossedOut.contains(id), "The seal should cross out " + id + " at gap " + gap);
            }
        }
        helper.assertTrue(crossed > 0, "A seal should rule out some candidate of the natron note");
        helper.assertTrue(CylinderSealItem.data(sealSlot.getItem(0)).orElseThrow().charges() == CylinderSealData.MAX_CHARGES - 1,
                "One probe should spend one charge");
        helper.succeed();
    }

    /**
     * A seal that rules out nothing new is refused, and keeps its charge and the note unchanged.
     */
    public static void sealRefusesWhenNothingNewToCross(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack note = RelicGameTests.natronNote(player);

        SimpleContainer noteSlot = new SimpleContainer(1);
        noteSlot.setItem(0, note);
        SimpleContainer sealSlot = new SimpleContainer(1);
        sealSlot.setItem(0, CylinderSealItem.create(Attunement.SILT));

        helper.assertTrue(DeskActions.seal(player, noteSlot, sealSlot), "The first probe should cross out candidates");
        DecreeNoteData afterFirst = DecreeNoteItem.data(noteSlot.getItem(0)).orElseThrow();

        helper.assertTrue(!DeskActions.seal(player, noteSlot, sealSlot), "A second probe with the same attunement rules out nothing new");
        helper.assertTrue(DecreeNoteItem.data(noteSlot.getItem(0)).orElseThrow().equals(afterFirst), "A refused probe leaves the note alone");
        helper.assertTrue(CylinderSealItem.data(sealSlot.getItem(0)).orElseThrow().charges() == CylinderSealData.MAX_CHARGES - 1,
                "A refused probe keeps its charge");
        helper.succeed();
    }

    /**
     * The last charge crumbles the seal: the impression still crosses out its candidates, and the seal is gone from the slot. A seal with
     * charges left stays in the slot.
     */
    public static void sealCrumblesAfterItsLastCharge(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack note = RelicGameTests.natronNote(player);
        DecreeNoteData before = DecreeNoteItem.data(note).orElseThrow();

        SimpleContainer noteSlot = new SimpleContainer(1);
        noteSlot.setItem(0, note);
        SimpleContainer sealSlot = new SimpleContainer(1);
        sealSlot.setItem(0, CylinderSealItem.create(Attunement.SILT, 1));

        helper.assertTrue(DeskActions.seal(player, noteSlot, sealSlot), "The last charge should probe the note");
        helper.assertTrue(!DecreeNoteItem.data(noteSlot.getItem(0)).orElseThrow().equals(before), "The last charge should cross out candidates");
        helper.assertTrue(sealSlot.getItem(0).isEmpty(), "A seal should crumble after its last charge, got " + sealSlot.getItem(0));
        helper.succeed();
    }

    /**
     * A seal without charges is refused and is shown as spent at the desk. A seal crumbles after its last charge, so this only holds for a
     * stack with no charges left.
     */
    public static void spentSealIsRefused(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack note = RelicGameTests.natronNote(player);
        DecreeNoteData before = DecreeNoteItem.data(note).orElseThrow();

        SimpleContainer noteSlot = new SimpleContainer(1);
        noteSlot.setItem(0, note);
        ItemStack spent = CylinderSealItem.create(Attunement.SILT, 0);
        SimpleContainer sealSlot = new SimpleContainer(1);
        sealSlot.setItem(0, spent);

        helper.assertTrue(DeskActions.modeOf(spent) == DeskActions.Mode.IDLE_SPENT_SEAL, "A spent seal should be shown as spent");
        helper.assertTrue(!DeskActions.seal(player, noteSlot, sealSlot), "A spent seal should be refused");
        helper.assertTrue(DecreeNoteItem.data(noteSlot.getItem(0)).orElseThrow().equals(before), "A refused seal leaves the note alone");
        helper.succeed();
    }

    /**
     * Every attunement round-trips through the payload codec, and the payload unwraps into a seal with all its charges.
     */
    public static void cylinderSealPayloadsRoundTrip(GameTestHelper helper) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        for (Attunement attunement : Attunement.values()) {
            RelicPayload payload = new CylinderSeal(attunement);
            Tag encoded = RelicPayloads.CODEC.encodeStart(ops, payload).getOrThrow();
            RelicPayload decoded = RelicPayloads.CODEC.parse(ops, encoded).getOrThrow();
            helper.assertTrue(decoded.equals(payload), "The seal payload should round-trip, got " + decoded + " for " + payload);

            CylinderSealData data = CylinderSealItem.data(payload.unwrap()).orElseThrow();
            helper.assertTrue(data.attunement() == attunement, "The unwrapped seal keeps its attunement, got " + data.attunement());
            helper.assertTrue(data.charges() == CylinderSealData.MAX_CHARGES, "A found seal has all its charges, got " + data.charges());
        }
        helper.succeed();
    }

    /**
     * A seal rolls whether or not a decree is open: every attunement is a candidate, with or without open gaps. A family the site focuses on
     * weighs more than the others.
     */
    public static void cylinderSealPoolIsOpenAndFollowsFocus(GameTestHelper helper) {
        Decree decree = RelicGameTests.natron(helper);
        Identifier id = PrincipiaDecrees.NATRON.identifier();
        long seed = 1L;
        List<Holder<Principle>> principles = decree.principles();

        RelicFind.OpenDecree withGaps = new RelicFind.OpenDecree(id, decree, seed, principles, DecreeGaps.positions(decree, seed));
        RelicFind.OpenDecree noGaps = new RelicFind.OpenDecree(id, decree, seed, principles, List.of());

        RelicFind noDecree = new RelicFind(Set.of(), Set.of(), List.of(), FindProfiles.TRAIL);
        helper.assertTrue(CylinderSeal.pool(noDecree).candidates().size() == Attunement.values().length,
                "A seal rolls with no decree open, got " + CylinderSeal.pool(noDecree).candidates().size() + " candidates");

        RelicFind closed = new RelicFind(Set.of(), Set.of(), List.of(noGaps), FindProfiles.TRAIL);
        helper.assertTrue(CylinderSeal.pool(closed).candidates().size() == Attunement.values().length,
                "A seal rolls with an open decree that has no gap, got " + CylinderSeal.pool(closed).candidates().size() + " candidates");

        RelicFind open = new RelicFind(Set.of(), Set.of(), List.of(withGaps), FindProfiles.TRAIL);
        RelicPayloadType.Pool pool = CylinderSeal.pool(open);
        helper.assertTrue(pool.weight() == CylinderSeal.TYPE_WEIGHT, "The seal type should weigh its base weight, got " + pool.weight());
        helper.assertTrue(pool.candidates().size() == Attunement.values().length, "Each attunement is a candidate, got " + pool.candidates().size());

        // The trail focuses on loam, sap, silt, shard and mire, so silt weighs up by the focus boost and gleam does not.
        double silt = weightOf(pool, Attunement.SILT, helper);
        double gleam = weightOf(pool, Attunement.GLEAM, helper);
        helper.assertTrue(silt == 1.0 + FindProfiles.TRAIL.focusBoost(), "The focused family should weigh up, got " + silt);
        helper.assertTrue(gleam == 1.0, "An unfocused family should keep its weight, got " + gleam);
        helper.succeed();
    }

    /**
     * @return the principle with the identifier, failing the test if it is unknown.
     */
    private static Holder<Principle> principle(Identifier id) {
        return PrincipiaMagicaRegistries.PRINCIPLE.get(ResourceKey.create(PrincipiaMagicaRegistries.Keys.PRINCIPLE, id)).orElseThrow();
    }

    /**
     * @return the weight of the candidate of the pool that rolls the attunement.
     */
    private static double weightOf(RelicPayloadType.Pool pool, Attunement attunement, GameTestHelper helper) {
        List<Double> weights = new ArrayList<>();
        for (RelicPayloadType.Candidate candidate : pool.candidates()) {
            RelicPayload payload = candidate.make().apply(RandomSource.create(1L));
            if (payload instanceof CylinderSeal seal && seal.attunement() == attunement) {
                weights.add(candidate.weight());
            }
        }
        helper.assertTrue(weights.size() == 1, "Each attunement should be one candidate, got " + weights.size() + " for " + attunement);
        return weights.get(0);
    }
}
