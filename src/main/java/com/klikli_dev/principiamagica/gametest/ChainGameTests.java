// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Imbuing;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Operations;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.Settling;
import com.klikli_dev.principiamagica.content.chain.ValueTier;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.principle.Principles;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;

import java.util.List;

/**
 * Pure chain math: settling, operations, imbuing helpers and the principle rules, checked against the examples of the design notes.
 * No world state is needed, the tests only use the principle registry.
 */
public class ChainGameTests {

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

    private static Libation lib(int volume, Link... links) {
        return new Libation(Chain.of(links), volume);
    }

    private static void expectLibation(GameTestHelper helper, Libation actual, Libation expected, String what) {
        helper.assertTrue(actual.chain().equals(expected.chain()) && actual.volume() == expected.volume(),
                what + ": expected " + expected.volume() + " mB of the expected chain, Ka " + expected.ka()
                        + " but was " + actual.volume() + " mB, Ka " + actual.ka());
    }

    private static <T> T expectOk(GameTestHelper helper, Outcome<T> outcome, String what) {
        if (outcome instanceof Outcome.Ok<T> ok) {
            return ok.value();
        }
        helper.fail(what + " should have succeeded but was blocked: " + ((Outcome.Blocked<T>) outcome).reason());
        return null;
    }

    private static <T> void expectBlocked(GameTestHelper helper, Outcome<T> outcome, Outcome.Reason reason, String what) {
        boolean matches = outcome instanceof Outcome.Blocked<T> blocked && blocked.reason() == reason;
        helper.assertTrue(matches, what + " should be blocked with " + reason + " but was " + outcome);
    }

    private static Libation settle(GameTestHelper helper, Libation base, Libation offering, String what) {
        return expectOk(helper, Settling.offer(base, offering, VesselLimits.T1), what).libation();
    }

    /**
     * The libation a dissolved offering makes: the tier Ka divided by the weight of the chain, water yield 1.
     */
    private static Libation offering(Chain chain, ValueTier tier) {
        return Libation.fromKa(chain, tier.ka());
    }

    // --- settling ---

    /**
     * Examples of the Libation Slab where the offering settles cleanly: merge, stack, append and annul, by the opposition rule.
     */
    public static void settlingVaultExamples(GameTestHelper helper) {
        Libation siltAsh = lib(1000, l("silt"), l("ash"));

        // Silt · Ash 1000 mB + 250 mB Loam -> Silt · Ash · Loam 625 mB
        Libation loam = new Libation(Chain.of(l("loam")), 250);
        expectLibation(helper, settle(helper, siltAsh, loam, "loam offering"),
                lib(625, l("silt"), l("ash"), l("loam")), "Silt · Ash + Loam");

        // Silt · Ash 1000 mB + coal (Ash, Ka 250) -> Silt · Ash² 750 mB
        Libation coal = offering(Chain.of(l("ash")), ValueTier.BASIC);
        expectLibation(helper, settle(helper, siltAsh, coal, "coal offering"),
                lib(750, l("silt"), l("ash", 2)), "Silt · Ash + coal");

        // Silt + flint (Silt · Ash, Ka 250) -> Silt² · Ash
        Libation silt = lib(1000, l("silt"));
        Libation flint = offering(Chain.of(l("silt"), l("ash")), ValueTier.BASIC);
        // Ka = 1000 + 250 = 1250, W = 3, so 416 mB
        expectLibation(helper, settle(helper, silt, flint, "flint offering on Silt"),
                lib(416, l("silt", 2), l("ash")), "Silt + flint");

        // flint × 2 -> Silt · Ash 250 mB (Ka 500): the first flint from empty, the second merges
        Libation flintOnce = settle(helper, Libation.EMPTY, flint, "first flint");
        expectLibation(helper, flintOnce, lib(125, l("silt"), l("ash")), "first flint");
        expectLibation(helper, settle(helper, flintOnce, flint, "second flint"),
                lib(250, l("silt"), l("ash")), "flint × 2");

        // Silt · Sap² + coal -> Silt · Sap: the coal annuls one Sap, the rest of the base keeps the base volume
        Libation siltSapSquared = lib(100, l("silt"), l("sap", 2));
        expectLibation(helper, settle(helper, siltSapSquared, coal, "coal on Silt · Sap²"),
                lib(100, l("silt"), l("sap")), "Silt · Sap² + coal");

        // rotten flesh alone (Sap · Ash, Ka 100 = 50 mB) annuls to nothing
        Libation rottenFlesh = offering(Chain.of(l("sap"), l("ash")), ValueTier.COMMON);
        helper.assertTrue(rottenFlesh.volume() == 50, "rotten flesh should dissolve into 50 mB, was " + rottenFlesh.volume());
        helper.assertTrue(settle(helper, Libation.EMPTY, rottenFlesh, "rotten flesh").isEmpty(), "rotten flesh alone should settle to nothing");

        // Ka accounting: the empty result of the rotten flesh leaves the base unchanged
        expectLibation(helper, settle(helper, siltAsh, rottenFlesh, "rotten flesh on Silt · Ash"), siltAsh, "rotten flesh on Silt · Ash");

        helper.succeed();
    }

    /**
     * The annulment of coal into a Sap at the end of the chain: Silt · Ash · Sap 200 mB + coal -> Silt · Ash 200 mB (Ka 400).
     */
    public static void settlingCoalAnnulsSapAtTheEnd(GameTestHelper helper) {
        Libation siltAshSap = lib(200, l("silt"), l("ash"), l("sap"));
        Libation coal = offering(Chain.of(l("ash")), ValueTier.BASIC);
        Libation result = settle(helper, siltAshSap, coal, "coal on Silt · Ash · Sap");
        expectLibation(helper, result, lib(200, l("silt"), l("ash")), "Silt · Ash · Sap + coal");
        helper.assertTrue(result.ka() == 400, "Silt · Ash after the annulment should have Ka 400, was " + result.ka());
        helper.succeed();
    }

    /**
     * The opposition rule is final: opposed principles never touch. Flint once ({@code Silt · Ash}, 125 mB, Ka 250) with a sapling
     * (Sap, Ka 100, 100 mB): the Ash and the Sap annul at the contact, destroying 125 Ka from the base and 100 Ka from the sapling.
     * Only Silt is left, Ka 125, 125 mB.
     */
    public static void settlingFlintThenSaplingAnnulsAsh(GameTestHelper helper) {
        Libation flintOnce = settle(helper, Libation.EMPTY, offering(Chain.of(l("silt"), l("ash")), ValueTier.BASIC), "first flint");
        Libation sapling = offering(Chain.of(l("sap")), ValueTier.COMMON);
        Libation result = settle(helper, flintOnce, sapling, "sapling on flint");
        expectLibation(helper, result, lib(125, l("silt")), "flint then sapling");
        helper.assertTrue(result.ka() == 125, "Silt after the annulment should have Ka 125, was " + result.ka());
        helper.succeed();
    }

    /**
     * Dirt twice ({@code Silt · Sap}, Ka 200, 100 mB) with coal ({@code Ash}, Ka 250): the Sap at the end annuls the coal's Ash. The base
     * loses 100 Ka and the coal 250 Ka, 350 destroyed in all, leaving Silt at Ka 100, 100 mB.
     */
    public static void settlingDirtTwiceThenCoalAnnulsSap(GameTestHelper helper) {
        Libation dirt = offering(Chain.of(l("silt"), l("sap")), ValueTier.COMMON);
        Libation dirtTwice = settle(helper, settle(helper, Libation.EMPTY, dirt, "first dirt"), dirt, "second dirt");
        helper.assertTrue(dirtTwice.volume() == 100 && dirtTwice.ka() == 200,
                "Dirt twice should be 100 mB at Ka 200, was " + dirtTwice.volume() + " mB at Ka " + dirtTwice.ka());
        Libation coal = offering(Chain.of(l("ash")), ValueTier.BASIC);
        Libation result = settle(helper, dirtTwice, coal, "coal on dirt twice");
        expectLibation(helper, result, lib(100, l("silt")), "dirt × 2 + coal");
        helper.assertTrue(result.ka() == 100, "Silt should be left at Ka 100, was " + result.ka());
        helper.succeed();
    }

    /**
     * Felling, charcoal × 2: {@code Ash · Silt · Sap}. Charcoal is 250 Ka at weight 3, so one charcoal is 83 mB (Ka 249) and two merge
     * to 166 mB (Ka 498). The Basin (light) unites Silt and Ash into Shard and dissipates 20%: {@code Shard · Sap}, 132 mB, Ka 396.
     * Imbuing takes potency 1 for 250 Ka, and the volume rounds up to 84 mB, leaving 48 mB (Ka 144).
     * <p>
     * The vault's round numbers (Ka 500, 400 and 150 left) need a weight that divides 250; with weight 3 they are not reachable at
     * integer volume, so these are the exact values of the model.
     */
    public static void routeCharcoalTwiceBasinImbuing(GameTestHelper helper) {
        Libation charcoal = offering(Chain.of(l("ash"), l("silt"), l("sap")), ValueTier.BASIC);
        helper.assertTrue(charcoal.volume() == 83 && charcoal.ka() == 249,
                "One charcoal should be 83 mB at Ka 249, was " + charcoal.volume() + " mB at Ka " + charcoal.ka());
        Libation twice = settle(helper, settle(helper, Libation.EMPTY, charcoal, "first charcoal"), charcoal, "second charcoal");
        expectLibation(helper, twice, lib(166, l("ash"), l("silt"), l("sap")), "charcoal × 2");
        helper.assertTrue(twice.ka() == 498, "Charcoal × 2 should be Ka 498, was " + twice.ka());

        Libation basin = expectOk(helper, Operations.union(twice, Principle.Polarity.LIGHT, VesselLimits.T1), "basin union");
        expectLibation(helper, basin, lib(132, l("shard"), l("sap")), "charcoal × 2 in the basin");
        helper.assertTrue(basin.ka() == 396, "The basin should leave Ka 396, was " + basin.ka());

        int potency = Imbuing.potency(basin.ka(), 250, Imbuing.T1_MAX_POTENCY);
        helper.assertTrue(potency == 1, "Ka 396 should reach potency 1, was " + potency);
        Libation left = basin.consumeKa(potency * 250);
        expectLibation(helper, left, lib(48, l("shard"), l("sap")), "after imbuing potency 1");
        helper.assertTrue(left.ka() == 144, "After imbuing potency 1 the trough should hold Ka 144, was " + left.ka());
        helper.succeed();
    }

    /**
     * Felling, oak log × 2 (directed): {@code Sap · Silt · Ash}. One log is 83 mB (Ka 249), two are 166 mB (Ka 498). The directed basin
     * with filter Shard unites Silt and Ash (the Sap and Silt pair makes Loam, not Shard): {@code Sap · Shard}, 132 mB, Ka 396. The
     * Alembic distills it to {@code Shard · Sap}, 118 mB, Ka 354. Imbuing takes potency 1 and leaves 34 mB (Ka 102).
     */
    public static void routeOakLogTwiceDirectedAlembicImbuing(GameTestHelper helper) {
        Libation log = offering(Chain.of(l("sap"), l("silt"), l("ash")), ValueTier.BASIC);
        Libation twice = settle(helper, settle(helper, Libation.EMPTY, log, "first log"), log, "second log");
        expectLibation(helper, twice, lib(166, l("sap"), l("silt"), l("ash")), "oak log × 2");

        Libation basin = expectOk(helper, Operations.directed(twice, Principle.Polarity.LIGHT, p("shard"), VesselLimits.T1),
                "directed basin");
        expectLibation(helper, basin, lib(132, l("sap"), l("shard")), "oak log × 2 directed to Shard");
        helper.assertTrue(basin.ka() == 396, "The directed basin should leave Ka 396, was " + basin.ka());

        Libation alembic = expectOk(helper, Operations.distill(basin, VesselLimits.T1), "alembic");
        expectLibation(helper, alembic, lib(118, l("shard"), l("sap")), "Sap · Shard distilled");
        helper.assertTrue(alembic.ka() == 354, "The alembic should leave Ka 354, was " + alembic.ka());

        int potency = Imbuing.potency(alembic.ka(), 250, Imbuing.T1_MAX_POTENCY);
        helper.assertTrue(potency == 1, "Ka 354 should reach potency 1, was " + potency);
        Libation left = alembic.consumeKa(potency * 250);
        expectLibation(helper, left, lib(34, l("shard"), l("sap")), "after imbuing potency 1");
        helper.assertTrue(left.ka() == 102, "After imbuing potency 1 the trough should hold Ka 102, was " + left.ka());
        helper.succeed();
    }

    /**
     * Felling, flint × 4 then sapling: four flints are Silt · Ash at Ka 1000 (500 mB). The Basin unites them into Shard at Ka 800 (400 mB).
     * Poured back into an empty slab, the Shard takes a sapling on top (Ka 100, 100 mB), which is appended: {@code Shard · Sap} at Ka 900,
     * 300 mB. Imbuing reaches potency 3 and leaves 150 Ka.
     */
    public static void routeFlintFourTimesBasinSaplingImbuing(GameTestHelper helper) {
        Libation flint = offering(Chain.of(l("silt"), l("ash")), ValueTier.BASIC);
        Libation four = flint;
        for (int i = 1; i < 4; i++) {
            four = settle(helper, four, flint, "flint " + (i + 1));
        }
        expectLibation(helper, four, lib(500, l("silt"), l("ash")), "flint × 4");
        helper.assertTrue(four.ka() == 1000, "Flint × 4 should be Ka 1000, was " + four.ka());

        Libation basin = expectOk(helper, Operations.union(four, Principle.Polarity.LIGHT, VesselLimits.T1), "basin union");
        expectLibation(helper, basin, lib(400, l("shard")), "flint × 4 in the basin");
        helper.assertTrue(basin.ka() == 800, "The basin should leave Ka 800, was " + basin.ka());

        Libation slab = settle(helper, Libation.EMPTY, basin, "shard poured into the empty slab");
        Libation sapling = offering(Chain.of(l("sap")), ValueTier.COMMON);
        Libation result = settle(helper, slab, sapling, "sapling on shard");
        expectLibation(helper, result, lib(300, l("shard"), l("sap")), "shard then sapling");
        helper.assertTrue(result.ka() == 900, "Shard · Sap should be Ka 900, was " + result.ka());

        int potency = Imbuing.potency(result.ka(), 250, Imbuing.T1_MAX_POTENCY);
        helper.assertTrue(potency == 3, "Ka 900 should reach potency 3, was " + potency);
        Libation left = result.consumeKa(potency * 250);
        expectLibation(helper, left, lib(50, l("shard"), l("sap")), "after imbuing potency 3");
        helper.assertTrue(left.ka() == 150, "After imbuing potency 3 the trough should hold Ka 150, was " + left.ka());
        helper.succeed();
    }

    /**
     * Adjacent links of the same principle settle like the stacked multiplicity: Silt · Silt · Ash is Silt² · Ash.
     */
    public static void settlingAdjacentLinksStack(GameTestHelper helper) {
        Libation unstacked = new Libation(Chain.of(l("silt"), l("silt"), l("ash")), 1000);
        Libation stacked = new Libation(Chain.of(l("silt", 2), l("ash")), 1000);
        Libation expected = lib(1000, l("silt", 2), l("ash"));
        expectLibation(helper, settle(helper, Libation.EMPTY, unstacked, "unstacked Silt"), expected, "Silt · Silt · Ash");
        expectLibation(helper, settle(helper, Libation.EMPTY, stacked, "stacked Silt"), expected, "Silt² · Ash");
        helper.succeed();
    }

    /**
     * Vessel limits refuse offerings whose result exceeds the links, the multiplicity or the volume.
     */
    public static void settlingLimitsBlockOffers(GameTestHelper helper) {
        Libation fourLinks = lib(100, l("silt"), l("ash"), l("loam"), l("shard"));
        expectBlocked(helper, Settling.offer(fourLinks, lib(100, l("gleam")), VesselLimits.T1), Outcome.Reason.TOO_MANY_LINKS,
                "fifth link");

        Libation silt3 = lib(100, l("silt", 3));
        expectBlocked(helper, Settling.offer(silt3, lib(100, l("silt")), VesselLimits.T1), Outcome.Reason.TOO_HIGH_MULTIPLICITY,
                "fourth Silt");

        // identical chains merge: 1900 + 200 = 2100 mB is above the 2000 mB limit
        expectBlocked(helper, Settling.offer(lib(1900, l("silt")), lib(200, l("silt")), VesselLimits.T1), Outcome.Reason.TOO_MUCH_VOLUME,
                "merge above the volume limit");

        helper.succeed();
    }

    // --- operations ---

    /**
     * Union: Silt² · Ash with light becomes Silt · Shard, dissipating 20%. Ka 300 -> 240, W 3, so 80 mB.
     */
    public static void unionExamples(GameTestHelper helper) {
        Libation silt2Ash = lib(100, l("silt", 2), l("ash"));
        expectLibation(helper, expectOk(helper, Operations.union(silt2Ash, Principle.Polarity.LIGHT, VesselLimits.T1), "light union"),
                lib(80, l("silt"), l("shard")), "Silt² · Ash light union");

        // dark union of Silt · Ash is Bitumen (weight 2): Ka 200 -> 160, W 2, so 80 mB
        expectLibation(helper, expectOk(helper, Operations.union(lib(100, l("silt"), l("ash")), Principle.Polarity.DARK, VesselLimits.T1), "dark union"),
                lib(80, l("bitumen")), "Silt · Ash dark union");

        // Silt opposes Gleam: no union, and no union for compounds
        expectBlocked(helper, Operations.union(lib(100, l("silt"), l("gleam")), Principle.Polarity.LIGHT, VesselLimits.T1),
                Outcome.Reason.NO_UNITABLE_PAIR, "opposed pair");
        expectBlocked(helper, Operations.union(lib(100, l("loam"), l("silt")), Principle.Polarity.LIGHT, VesselLimits.T1),
                Outcome.Reason.NO_UNITABLE_PAIR, "compound at the front");

        helper.succeed();
    }

    /**
     * Distillation: Ash · Silt becomes Silt · Ash, dissipating 10%. Ka 2000 -> 1800, W 2, so 900 mB.
     */
    public static void distillationExamples(GameTestHelper helper) {
        expectLibation(helper, expectOk(helper, Operations.distill(lib(1000, l("ash"), l("silt")), VesselLimits.T1), "distillation"),
                lib(900, l("silt"), l("ash")), "Ash · Silt distillation");
        expectBlocked(helper, Operations.distill(lib(100, l("silt")), VesselLimits.T1), Outcome.Reason.TOO_FEW_LINKS,
                "single link distillation");
        helper.succeed();
    }

    /**
     * Purification: Silt · Ash² becomes Silt · Ash (main) and Ash (byproduct). Each dissipates 10%: main Ka 200 -> 180, W 2, so 90 mB;
     * byproduct Ka 100 -> 90, so 90 mB.
     */
    public static void purificationExamples(GameTestHelper helper) {
        Outcome<Operations.Split> outcome = Operations.purify(lib(100, l("silt"), l("ash", 2)), VesselLimits.T1);
        Operations.Split purified = expectOk(helper, outcome, "purification");
        expectLibation(helper, purified.main(), lib(90, l("silt"), l("ash")), "purified main chain");
        expectLibation(helper, purified.byproduct(), lib(90, l("ash")), "purified byproduct");

        expectBlocked(helper, Operations.purify(lib(100, l("ash")), VesselLimits.T1), Outcome.Reason.MAIN_WOULD_EMPTY,
                "single unit purification");
        helper.succeed();
    }

    // --- imbuing and consumption ---

    public static void imbuingCoreAndConsumption(GameTestHelper helper) {
        Chain core = Chain.of(l("shard"), l("sap"));
        Chain trough = Chain.of(l("shard"), l("sap"), l("silt"));
        List<Link> modifiers = Imbuing.startsWithCore(trough, core).orElseThrow(
                () -> new IllegalStateException("core should match"));
        helper.assertTrue(modifiers.equals(List.of(l("silt"))), "the modifier after the core should be Silt, was " + modifiers);

        helper.assertTrue(Imbuing.startsWithCore(Chain.of(l("shard"), l("sap", 2)), core).isEmpty(),
                "a different multiplicity of a core link is not the core");
        helper.assertTrue(Imbuing.startsWithCore(Chain.of(l("sap"), l("shard")), core).isEmpty(), "the core must start the chain");

        helper.assertTrue(Imbuing.potency(800, 250, 3) == 3, "800 Ka at 250 per level should reach the cap of 3");
        helper.assertTrue(Imbuing.potency(300, 250, 3) == 1, "300 Ka at 250 per level should reach potency 1");
        helper.assertTrue(Imbuing.potency(200, 250, 3) == 0, "200 Ka at 250 per level should reach nothing");

        // 250 Ka from Silt · Ash (W 2) takes ceil(250 / 2) = 125 mB
        expectLibation(helper, lib(200, l("silt"), l("ash")).consumeKa(250), lib(75, l("silt"), l("ash")), "consumption");
        helper.succeed();
    }

    // --- codecs ---

    public static void chainCodecShorthandAndRoundTrip(GameTestHelper helper) {
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess());
        JsonElement json = JsonParser.parseString("[\"principiamagica:silt\", {\"principle\": \"principiamagica:ash\", \"multiplicity\": 2}, {\"principle\": \"principiamagica:sap\"}]");
        Chain decoded = Chain.CODEC.parse(ops, json).getOrThrow();
        helper.assertTrue(decoded.equals(Chain.of(l("silt"), l("ash", 2), l("sap"))), "shorthand and object forms should decode, got " + decoded);

        Libation libation = lib(250, l("silt"), l("ash", 2));
        Libation roundTrip = Libation.CODEC.parse(ops, Libation.CODEC.encodeStart(ops, libation).getOrThrow()).getOrThrow();
        helper.assertTrue(roundTrip.equals(libation), "a libation should survive a codec round trip");

        helper.assertTrue(Chain.superscript(2).equals("²") && Chain.superscript(3).equals("³"), "superscripts of 2 and 3");
        helper.succeed();
    }

    // --- principle rules ---

    public static void principleRulesAndUnionTable(GameTestHelper helper) {
        helper.assertTrue(Principles.isOpposed(p("silt"), p("gleam")) && Principles.isOpposed(p("sap"), p("ash")), "primal opposites");
        helper.assertTrue(Principles.isOpposed(p("loam"), p("glaze")) && Principles.isOpposed(p("mire"), p("kohl")), "compound opposites");
        helper.assertTrue(!Principles.isOpposed(p("silt"), p("sap")), "Silt and Sap are not opposed");
        helper.assertTrue(p("silt").value().weight() == 1 && p("loam").value().weight() == 2 && p("veil").value().weight() == 3,
                "primal, compound and exalted weights");
        helper.assertTrue(p("alabaster").value().weight() == 2 && p("alabaster").value().grade() == Principle.Grade.EXALTED,
                "Alabaster is an exalted of weight 2");
        helper.assertTrue(p("loam").value().polarity().orElseThrow() == Principle.Polarity.LIGHT
                        && p("mire").value().polarity().orElseThrow() == Principle.Polarity.DARK,
                "polarities of compounds");

        helper.assertTrue(Principles.union(p("silt"), p("sap"), Principle.Polarity.LIGHT).map(h -> Principles.isSame(h, p("loam"))).orElse(false),
                "Silt + Sap light is Loam");
        helper.assertTrue(Principles.union(p("sap"), p("silt"), Principle.Polarity.DARK).map(h -> Principles.isSame(h, p("mire"))).orElse(false),
                "union is order independent");
        helper.assertTrue(Principles.union(p("gleam"), p("ash"), Principle.Polarity.DARK).map(h -> Principles.isSame(h, p("kohl"))).orElse(false),
                "Gleam + Ash dark is Kohl");
        helper.assertTrue(Principles.union(p("silt"), p("ash"), Principle.Polarity.LIGHT).map(h -> Principles.isSame(h, p("shard"))).orElse(false),
                "Silt + Ash light is Shard");
        helper.assertTrue(Principles.union(p("silt"), p("gleam"), Principle.Polarity.LIGHT).isEmpty(), "opposed primals do not union");
        helper.assertTrue(Principles.union(p("silt"), p("silt"), Principle.Polarity.LIGHT).isEmpty(), "a principle does not union with itself");
        helper.succeed();
    }
}
