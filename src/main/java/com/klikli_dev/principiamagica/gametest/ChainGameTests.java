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
import com.klikli_dev.principiamagica.content.chain.Offering;
import com.klikli_dev.principiamagica.content.chain.Operations;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.Settling;
import com.klikli_dev.principiamagica.content.chain.ValueTier;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.principle.Principles;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * Pure chain math, in exact Ka: settling, operations, imbuing helpers and the principle rules, checked against the examples of the
 * design notes and the vault routes. Volumes are derived ({@code volume = Ka / W}, rounded down) and checked alongside the Ka.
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

    /**
     * A libation of exactly this Ka.
     */
    private static Libation lib(int ka, Link... links) {
        return Libation.fromKa(Chain.of(links), ka);
    }

    /**
     * A libation of this many mB of volume, i.e. {@code volume × W} Ka.
     */
    private static Libation mb(int volume, Link... links) {
        return Libation.ofVolume(Chain.of(links), volume);
    }

    private static void expectLibation(GameTestHelper helper, Libation actual, Libation expected, String what) {
        helper.assertTrue(actual.chain().equals(expected.chain()) && actual.ka() == expected.ka(),
                what + ": expected Ka " + expected.ka() + " (" + expected.volume() + " mB) of the expected chain but was Ka "
                        + actual.ka() + " (" + actual.volume() + " mB) of " + actual.chain().text().getString());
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
     * What an item dissolves into: the tier Ka, water yield 1.
     */
    private static Libation offering(Chain chain, ValueTier tier) {
        return new Offering(chain, tier).dissolve();
    }

    // --- settling ---

    /**
     * Examples of the Libation Slab where the offering settles cleanly: append and stack. Opposed principles sit side by side and keep
     * their Ka. Ka is exact, the volume is Ka / W.
     */
    public static void settlingVaultExamples(GameTestHelper helper) {
        Libation siltAsh = lib(2000, l("silt"), l("ash"));

        // Silt · Ash 1000 mB (Ka 2000) + 250 mB Loam (Ka 500) -> Silt · Ash · Loam, Ka 2500, W 4, 625 mB
        Libation loam = mb(250, l("loam"));
        expectLibation(helper, settle(helper, siltAsh, loam, "loam offering"),
                lib(2500, l("silt"), l("ash"), l("loam")), "Silt · Ash + Loam");
        helper.assertTrue(settle(helper, siltAsh, loam, "loam offering").volume() == 625, "Silt · Ash + Loam should be 625 mB");

        // Silt · Ash 1000 mB + coal (Ash, Ka 250) -> Silt · Ash², Ka 2250, W 3, 750 mB
        Libation coal = offering(Chain.of(l("ash")), ValueTier.BASIC);
        Libation stacked = settle(helper, siltAsh, coal, "coal offering");
        expectLibation(helper, stacked, lib(2250, l("silt"), l("ash", 2)), "Silt · Ash + coal");
        helper.assertTrue(stacked.volume() == 750, "Silt · Ash² should be 750 mB, was " + stacked.volume());

        // Silt 1000 mB (Ka 1000) + flint (Silt · Ash, Ka 250) -> Silt² · Ash, Ka 1250, W 3, 416 mB (remainder 2 Ka)
        Libation silt = lib(1000, l("silt"));
        Libation flint = offering(Chain.of(l("silt"), l("ash")), ValueTier.BASIC);
        Libation siltFlint = settle(helper, silt, flint, "flint offering on Silt");
        expectLibation(helper, siltFlint, lib(1250, l("silt", 2), l("ash")), "Silt + flint");
        helper.assertTrue(siltFlint.volume() == 416, "Silt² · Ash should be 416 mB, was " + siltFlint.volume());

        // flint × 2 -> Silt · Ash, Ka 500 (250 mB): the first flint from empty, the second merges with the identical chain
        Libation flintOnce = settle(helper, Libation.EMPTY, flint, "first flint");
        expectLibation(helper, flintOnce, lib(250, l("silt"), l("ash")), "first flint");
        expectLibation(helper, settle(helper, flintOnce, flint, "second flint"),
                lib(500, l("silt"), l("ash")), "flint × 2");

        // Silt · Sap² (Ka 300, 100 mB) + coal (Ka 250) -> Silt · Sap² · Ash, Ka 550, W 4, 137 mB: the Ash sits after the Sap²
        Libation siltSapSquared = lib(300, l("silt"), l("sap", 2));
        Libation coalOnSiltSapSquared = settle(helper, siltSapSquared, coal, "coal on Silt · Sap²");
        expectLibation(helper, coalOnSiltSapSquared, lib(550, l("silt"), l("sap", 2), l("ash")), "Silt · Sap² + coal");
        helper.assertTrue(coalOnSiltSapSquared.volume() == 137,
                "Silt · Sap² · Ash should be 137 mB, was " + coalOnSiltSapSquared.volume());

        // rotten flesh (Sap · Ash, Ka 100, 50 mB) keeps its chain: alone it is Sap · Ash, on Silt · Ash it sits after the Ash
        Libation rottenFlesh = offering(Chain.of(l("sap"), l("ash")), ValueTier.COMMON);
        helper.assertTrue(rottenFlesh.volume() == 50, "rotten flesh should dissolve into 50 mB, was " + rottenFlesh.volume());
        expectLibation(helper, settle(helper, Libation.EMPTY, rottenFlesh, "rotten flesh"),
                lib(100, l("sap"), l("ash")), "rotten flesh alone");
        expectLibation(helper, settle(helper, siltAsh, rottenFlesh, "rotten flesh on Silt · Ash"),
                lib(2100, l("silt"), l("ash"), l("sap"), l("ash")), "rotten flesh on Silt · Ash");

        helper.succeed();
    }

    /**
     * Coal after a Sap at the end of the chain: Silt · Ash · Sap at Ka 600 (200 mB) + coal (Ka 250) -> Silt · Ash · Sap · Ash, Ka 850,
     * W 4, 212 mB. The Ash does not meet the Sap as a pair that annuls, it sits after it.
     */
    public static void settlingCoalAppendsAfterSap(GameTestHelper helper) {
        Libation siltAshSap = lib(600, l("silt"), l("ash"), l("sap"));
        Libation coal = offering(Chain.of(l("ash")), ValueTier.BASIC);
        Libation result = settle(helper, siltAshSap, coal, "coal on Silt · Ash · Sap");
        expectLibation(helper, result, lib(850, l("silt"), l("ash"), l("sap"), l("ash")), "Silt · Ash · Sap + coal");
        helper.assertTrue(result.volume() == 212, "Silt · Ash · Sap · Ash should be 212 mB, was " + result.volume());
        helper.succeed();
    }

    /**
     * Opposed principles sit side by side. Flint once ({@code Silt · Ash}, Ka 250) with a sapling (Sap, Ka 100): the Ash and the Sap
     * stay as they are. Silt · Ash · Sap at Ka 350, W 3, 116 mB.
     */
    public static void settlingFlintThenSaplingSitSideBySide(GameTestHelper helper) {
        Libation flintOnce = settle(helper, Libation.EMPTY, offering(Chain.of(l("silt"), l("ash")), ValueTier.BASIC), "first flint");
        Libation sapling = offering(Chain.of(l("sap")), ValueTier.COMMON);
        Libation result = settle(helper, flintOnce, sapling, "sapling on flint");
        expectLibation(helper, result, lib(350, l("silt"), l("ash"), l("sap")), "flint then sapling");
        helper.assertTrue(result.volume() == 116, "Silt · Ash · Sap should be 116 mB, was " + result.volume());
        helper.succeed();
    }

    /**
     * Dirt twice ({@code Silt · Sap}, Ka 200, 100 mB) with coal ({@code Ash}, Ka 250): the Ash sits after the Sap. Silt · Sap · Ash at
     * Ka 450, W 3, 150 mB.
     */
    public static void settlingDirtTwiceThenCoalAppends(GameTestHelper helper) {
        Libation dirt = offering(Chain.of(l("silt"), l("sap")), ValueTier.COMMON);
        Libation dirtTwice = settle(helper, settle(helper, Libation.EMPTY, dirt, "first dirt"), dirt, "second dirt");
        helper.assertTrue(dirtTwice.volume() == 100 && dirtTwice.ka() == 200,
                "Dirt twice should be 100 mB at Ka 200, was " + dirtTwice.volume() + " mB at Ka " + dirtTwice.ka());
        Libation coal = offering(Chain.of(l("ash")), ValueTier.BASIC);
        Libation result = settle(helper, dirtTwice, coal, "coal on dirt twice");
        expectLibation(helper, result, lib(450, l("silt"), l("sap"), l("ash")), "dirt × 2 + coal");
        helper.assertTrue(result.volume() == 150, "Silt · Sap · Ash should be 150 mB, was " + result.volume());
        helper.succeed();
    }

    /**
     * The alembic on an oak log: {@code Sap · Silt · Ash} at Ka 300 (100 mB, W 3) distils to {@code Silt · Ash · Sap}. The moved Sap
     * takes its share of 100 Ka, the rest keeps Silt · Ash at Ka 200, and 5% dissipates: Ka 285, 95 mB. No principle is lost.
     */
    public static void distillOakLogKeepsEveryPrinciple(GameTestHelper helper) {
        Libation oakLog = lib(300, l("sap"), l("silt"), l("ash"));
        Libation distilled = expectOk(helper, Operations.distill(oakLog, VesselLimits.T1), "distillation of an oak log");
        expectLibation(helper, distilled, lib(285, l("silt"), l("ash"), l("sap")), "oak log distilled");
        helper.assertTrue(distilled.volume() == 95, "the distilled oak log should be 95 mB, was " + distilled.volume());
        helper.succeed();
    }

    /**
     * Opposed compounds stay side by side when joined, and the light basin cannot unite them: Loam · Glaze is refused with no unitable
     * pair, because union only unites primals.
     */
    public static void unionKeepsOppositeCompounds(GameTestHelper helper) {
        Libation loamGlaze = settle(helper, mb(250, l("loam")), mb(250, l("glaze")), "glaze on loam");
        expectLibation(helper, loamGlaze, lib(1000, l("loam"), l("glaze")), "Loam then Glaze");
        helper.assertTrue(Operations.union(loamGlaze, Principle.Polarity.LIGHT, VesselLimits.T1) instanceof Outcome.Blocked<Libation> blocked
                        && blocked.reason() == Outcome.Reason.NO_UNITABLE_PAIR,
                "Loam · Glaze should have no unitable pair for the light basin");
        helper.succeed();
    }

    /**
     * Felling, charcoal × 2: {@code Ash · Silt · Sap}, Ka 250 per charcoal (W 3, 83 mB with 1 Ka left over). Two merge to Ka 500 (166 mB).
     * The Basin (light) unites Silt and Ash into Shard and dissipates 20%: {@code Shard · Sap} at Ka 400. Imbuing takes potency 1 for
     * 250 Ka and leaves Ka 150.
     */
    public static void routeCharcoalTwiceBasinImbuing(GameTestHelper helper) {
        Libation charcoal = offering(Chain.of(l("ash"), l("silt"), l("sap")), ValueTier.BASIC);
        expectLibation(helper, charcoal, lib(250, l("ash"), l("silt"), l("sap")), "one charcoal");
        helper.assertTrue(charcoal.volume() == 83, "one charcoal should be 83 mB, was " + charcoal.volume());
        Libation twice = settle(helper, settle(helper, Libation.EMPTY, charcoal, "first charcoal"), charcoal, "second charcoal");
        expectLibation(helper, twice, lib(500, l("ash"), l("silt"), l("sap")), "charcoal × 2");

        Libation basin = expectOk(helper, Operations.union(twice, Principle.Polarity.LIGHT, VesselLimits.T1), "basin union");
        expectLibation(helper, basin, lib(400, l("shard"), l("sap")), "charcoal × 2 in the basin");

        int potency = Imbuing.potency(basin.ka(), 250, Imbuing.T1_MAX_POTENCY);
        helper.assertTrue(potency == 1, "Ka 400 should reach potency 1, was " + potency);
        Libation left = basin.consumeKa(potency * 250);
        expectLibation(helper, left, lib(150, l("shard"), l("sap")), "after imbuing potency 1");
        helper.assertTrue(left.volume() == 50, "150 Ka should be 50 mB, was " + left.volume());
        helper.succeed();
    }

    /**
     * Felling, oak log × 2: {@code Sap · Silt · Ash}, Ka 250 each, Ka 500 for two. The basin unites the first pair, Sap and Silt, into
     * Loam, then 20% dissipates: {@code Loam · Ash} at Ka 400. The Alembic moves the Loam to the end: {@code Ash · Loam} at Ka 380 after
     * 5%. Imbuing takes potency 1 and leaves Ka 130.
     */
    public static void routeOakLogTwiceUnionAlembicImbuing(GameTestHelper helper) {
        Libation log = offering(Chain.of(l("sap"), l("silt"), l("ash")), ValueTier.BASIC);
        Libation twice = settle(helper, settle(helper, Libation.EMPTY, log, "first log"), log, "second log");
        expectLibation(helper, twice, lib(500, l("sap"), l("silt"), l("ash")), "oak log × 2");

        Libation basin = expectOk(helper, Operations.union(twice, Principle.Polarity.LIGHT, VesselLimits.T1), "union basin");
        expectLibation(helper, basin, lib(400, l("loam"), l("ash")), "oak log × 2 united");

        Libation alembic = expectOk(helper, Operations.distill(basin, VesselLimits.T1), "alembic");
        expectLibation(helper, alembic, lib(380, l("ash"), l("loam")), "Loam · Ash distilled");

        int potency = Imbuing.potency(alembic.ka(), 250, Imbuing.T1_MAX_POTENCY);
        helper.assertTrue(potency == 1, "Ka 380 should reach potency 1, was " + potency);
        Libation left = alembic.consumeKa(potency * 250);
        expectLibation(helper, left, lib(130, l("ash"), l("loam")), "after imbuing potency 1");
        helper.succeed();
    }

    /**
     * Felling, flint × 4 then sapling: four flints are Silt · Ash at Ka 1000 (500 mB). The Basin unites them into Shard at Ka 800 (400 mB).
     * Poured back into an empty slab, the Shard takes a sapling on top (Ka 100), which is appended: {@code Shard · Sap} at Ka 900, 300 mB.
     * Imbuing reaches potency 3 and leaves Ka 150.
     */
    public static void routeFlintFourTimesBasinSaplingImbuing(GameTestHelper helper) {
        Libation flint = offering(Chain.of(l("silt"), l("ash")), ValueTier.BASIC);
        Libation four = flint;
        for (int i = 1; i < 4; i++) {
            four = settle(helper, four, flint, "flint " + (i + 1));
        }
        expectLibation(helper, four, lib(1000, l("silt"), l("ash")), "flint × 4");

        Libation basin = expectOk(helper, Operations.union(four, Principle.Polarity.LIGHT, VesselLimits.T1), "basin union");
        expectLibation(helper, basin, lib(800, l("shard")), "flint × 4 in the basin");

        Libation slab = settle(helper, Libation.EMPTY, basin, "shard poured into the empty slab");
        Libation sapling = offering(Chain.of(l("sap")), ValueTier.COMMON);
        Libation result = settle(helper, slab, sapling, "sapling on shard");
        expectLibation(helper, result, lib(900, l("shard"), l("sap")), "shard then sapling");
        helper.assertTrue(result.volume() == 300, "Shard · Sap should be 300 mB, was " + result.volume());

        int potency = Imbuing.potency(result.ka(), 250, Imbuing.T1_MAX_POTENCY);
        helper.assertTrue(potency == 3, "Ka 900 should reach potency 3, was " + potency);
        Libation left = result.consumeKa(potency * 250);
        expectLibation(helper, left, lib(150, l("shard"), l("sap")), "after imbuing potency 3");
        helper.succeed();
    }

    /**
     * Adjacent links of the same principle settle like the stacked multiplicity: Silt · Silt · Ash is Silt² · Ash at the same Ka.
     */
    public static void settlingAdjacentLinksStack(GameTestHelper helper) {
        Libation unstacked = lib(3000, l("silt"), l("silt"), l("ash"));
        Libation stacked = lib(3000, l("silt", 2), l("ash"));
        Libation expected = lib(3000, l("silt", 2), l("ash"));
        expectLibation(helper, settle(helper, Libation.EMPTY, unstacked, "unstacked Silt"), expected, "Silt · Silt · Ash");
        expectLibation(helper, settle(helper, Libation.EMPTY, stacked, "stacked Silt"), expected, "Silt² · Ash");
        helper.succeed();
    }

    /**
     * Vessel limits refuse offerings whose result exceeds the links, the multiplicity or the volume.
     */
    public static void settlingLimitsBlockOffers(GameTestHelper helper) {
        Libation fourLinks = mb(100, l("silt"), l("ash"), l("loam"), l("shard"));
        expectBlocked(helper, Settling.offer(fourLinks, mb(100, l("gleam")), VesselLimits.T1), Outcome.Reason.TOO_MANY_LINKS,
                "fifth link");

        Libation silt3 = mb(100, l("silt", 3));
        expectBlocked(helper, Settling.offer(silt3, mb(100, l("silt")), VesselLimits.T1), Outcome.Reason.TOO_HIGH_MULTIPLICITY,
                "fourth Silt");

        // identical chains merge: 1900 + 200 = 2100 mB is above the 2000 mB limit, measured on the derived volume
        expectBlocked(helper, Settling.offer(mb(1900, l("silt")), mb(200, l("silt")), VesselLimits.T1), Outcome.Reason.TOO_MUCH_VOLUME,
                "merge above the volume limit");

        helper.succeed();
    }

    // --- operations ---

    /**
     * Union: Silt² · Ash with light (Ka 300) becomes Silt · Shard, dissipating 20%: Ka 240, W 3, so 80 mB.
     */
    public static void unionExamples(GameTestHelper helper) {
        Libation silt2Ash = lib(300, l("silt", 2), l("ash"));
        expectLibation(helper, expectOk(helper, Operations.union(silt2Ash, Principle.Polarity.LIGHT, VesselLimits.T1), "light union"),
                lib(240, l("silt"), l("shard")), "Silt² · Ash light union");

        // dark union of Silt · Ash (Ka 200) is Bitumen (weight 2): Ka 160 after 20%, 80 mB
        Libation dark = expectOk(helper, Operations.union(lib(200, l("silt"), l("ash")), Principle.Polarity.DARK, VesselLimits.T1), "dark union");
        expectLibation(helper, dark, lib(160, l("bitumen")), "Silt · Ash dark union");
        helper.assertTrue(dark.volume() == 80, "Bitumen should be 80 mB, was " + dark.volume());

        // Silt opposes Gleam: no union, and no union for compounds
        expectBlocked(helper, Operations.union(mb(100, l("silt"), l("gleam")), Principle.Polarity.LIGHT, VesselLimits.T1),
                Outcome.Reason.NO_UNITABLE_PAIR, "opposed pair");
        expectBlocked(helper, Operations.union(mb(100, l("loam"), l("silt")), Principle.Polarity.LIGHT, VesselLimits.T1),
                Outcome.Reason.NO_UNITABLE_PAIR, "compound at the front");

        helper.succeed();
    }

    /**
     * Distillation: Ash · Silt (Ka 2000) becomes Silt · Ash, dissipating 5%: Ka 1900, W 2, so 950 mB.
     */
    public static void distillationExamples(GameTestHelper helper) {
        expectLibation(helper, expectOk(helper, Operations.distill(lib(2000, l("ash"), l("silt")), VesselLimits.T1), "distillation"),
                lib(1900, l("silt"), l("ash")), "Ash · Silt distillation");
        expectBlocked(helper, Operations.distill(mb(100, l("silt")), VesselLimits.T1), Outcome.Reason.TOO_FEW_LINKS,
                "single link distillation");
        helper.succeed();
    }

    /**
     * Purification: Silt · Ash² (Ka 300, W 3) becomes Silt · Ash (main) and Ash (byproduct). The byproduct takes 1 × 300 / 3 = 100 Ka, the
     * main keeps 200. Each dissipates 10%: main Ka 180 (W 2, 90 mB), byproduct Ka 90 (90 mB).
     */
    public static void purificationExamples(GameTestHelper helper) {
        Outcome<Operations.Split> outcome = Operations.purify(lib(300, l("silt"), l("ash", 2)), VesselLimits.T1);
        Operations.Split purified = expectOk(helper, outcome, "purification");
        expectLibation(helper, purified.main(), lib(180, l("silt"), l("ash")), "purified main chain");
        expectLibation(helper, purified.byproduct(), lib(90, l("ash")), "purified byproduct");

        expectBlocked(helper, Operations.purify(mb(100, l("ash")), VesselLimits.T1), Outcome.Reason.MAIN_WOULD_EMPTY,
                "single unit purification");
        helper.succeed();
    }

    /**
     * The Ka of a dissipation rounds down, and the volume follows from the Ka. 333 Ka at 20% is 266 Ka (floor of 266.4).
     */
    public static void dissipationRoundsKaDown(GameTestHelper helper) {
        helper.assertTrue(Operations.dissipateKa(333, 20) == 266, "333 Ka at 20% should be 266 Ka");
        Libation dissolved = lib(333, l("silt"), l("ash"));
        helper.assertTrue(dissolved.dissipate(20).ka() == 266, "dissipate must floor the Ka");
        helper.assertTrue(dissolved.dissipate(20).volume() == 133, "266 Ka at weight 2 is 133 mB");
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

        // Consumption is exactly the Ka it costs: Ka 400 (Silt · Ash, 200 mB) minus 250 Ka is Ka 150, 75 mB
        expectLibation(helper, lib(400, l("silt"), l("ash")).consumeKa(250), lib(150, l("silt"), l("ash")), "consumption");
        helper.succeed();
    }

    // --- Ka and volume rules ---

    /**
     * A partial move of n mB takes n × W Ka and always leaves at least one mB behind. A move of the whole volume takes all the Ka,
     * including the sub-mB remainder. Less than one mB of Ka is empty.
     */
    public static void partialAndFullPortionsRule(GameTestHelper helper) {
        // Silt · Ash (W 2) at Ka 501: volume 250, remainder 1
        Libation libation = lib(501, l("silt"), l("ash"));
        helper.assertTrue(libation.volume() == 250 && libation.remainderKa() == 1, "Ka 501 at W 2 is 250 mB with 1 Ka left over");

        Libation partial = libation.portion(100);
        expectLibation(helper, partial, lib(200, l("silt"), l("ash")), "partial 100 mB takes 200 Ka");
        expectLibation(helper, libation.minus(partial), lib(301, l("silt"), l("ash")), "the rest keeps its remainder");
        helper.assertTrue(libation.minus(partial).volume() == 150, "150 mB should be left after a partial 100 mB");

        Libation whole = libation.portion(250);
        helper.assertTrue(whole.ka() == 501, "a move of the whole volume takes all Ka, the remainder included, was " + whole.ka());
        helper.assertTrue(libation.portion(999).ka() == 501, "a move beyond the volume takes all Ka");
        helper.assertTrue(libation.minus(whole).isEmpty(), "nothing is left after the whole move");

        // Less than one mB of Ka is empty: a libation of Ka 1 at W 2 does not exist
        helper.assertTrue(lib(1, l("silt"), l("ash")).isEmpty(), "Ka 1 at W 2 is less than one mB and empty");
        helper.assertTrue(lib(3, l("silt"), l("ash")).volume() == 1, "Ka 3 at W 2 is one mB with a remainder");

        // accepting into a container: all of the offer when it fits, otherwise a partial portion that leaves a mB behind
        // 100 mB held, capacity 150: 50 mB of room, the offer is 100 mB
        Libation room = Libation.accepted(lib(200, l("silt"), l("ash")), mb(100, l("silt"), l("ash")), 150);
        expectLibation(helper, room, mb(50, l("silt"), l("ash")), "a container with 50 mB of room takes 50 mB");
        Libation fits = Libation.accepted(Libation.EMPTY, lib(501, l("silt"), l("ash")), 250);
        expectLibation(helper, fits, lib(501, l("silt"), l("ash")), "an empty container takes the whole Ka of an offer that fits");
        Libation mismatch = Libation.accepted(lib(200, l("silt"), l("ash")), mb(10, l("sap")), 250);
        helper.assertTrue(mismatch.isEmpty(), "a different chain is refused");
        Libation oneMb = Libation.accepted(Libation.EMPTY, mb(1, l("silt"), l("ash")), 0);
        helper.assertTrue(oneMb.isEmpty(), "nothing is accepted without room");
        helper.succeed();
    }

    // --- codecs ---

    public static void chainCodecShorthandAndRoundTrip(GameTestHelper helper) {
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess());
        JsonElement json = JsonParser.parseString("[\"principiamagica:silt\", {\"principle\": \"principiamagica:ash\", \"multiplicity\": 2}, {\"principle\": \"principiamagica:sap\"}]");
        Chain decoded = Chain.CODEC.parse(ops, json).getOrThrow();
        helper.assertTrue(decoded.equals(Chain.of(l("silt"), l("ash", 2), l("sap"))), "shorthand and object forms should decode, got " + decoded);

        Libation libation = lib(751, l("silt"), l("ash", 2));
        Libation roundTrip = Libation.CODEC.parse(ops, Libation.CODEC.encodeStart(ops, libation).getOrThrow()).getOrThrow();
        helper.assertTrue(roundTrip.equals(libation), "a libation should survive a codec round trip, Ka included");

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

        // Gleam and Sap union in either order: the leaves offering Gleam Sap Silt unions its first pair into Unguent in the dark.
        helper.assertTrue(Principles.union(p("gleam"), p("sap"), Principle.Polarity.DARK).map(h -> Principles.isSame(h, p("unguent"))).orElse(false),
                "Gleam + Sap dark is Unguent");
        helper.assertTrue(Principles.union(p("sap"), p("gleam"), Principle.Polarity.DARK).map(h -> Principles.isSame(h, p("unguent"))).orElse(false),
                "Sap + Gleam dark is Unguent too: the union is order independent");
        helper.assertTrue(Principles.union(p("sap"), p("gleam"), Principle.Polarity.LIGHT).map(h -> Principles.isSame(h, p("myrrh"))).orElse(false),
                "Sap + Gleam light is Myrrh");
        helper.succeed();
    }

    // --- filled phials ---

    /**
     * The filled phial of each principle, as the creative tab and the JEI cheat give it: a full phial of a single link, with Ka equal to
     * its capacity times the weight of the principle, so the libation is valid.
     */
    public static void filledPhialPerPrinciple(GameTestHelper helper) {
        for (Holder.Reference<Principle> holder : PrincipiaMagicaRegistries.PRINCIPLE.listElements().toList()) {
            ItemStack stack = ClayPhialItem.createFilled(holder);
            Libation stored = ClayPhialItem.getStored(stack);
            String name = holder.key().identifier().getPath();

            helper.assertTrue(stack.is(ItemRegistry.CLAY_PHIAL.get()), name + ": the filled phial is a Clay Phial");
            helper.assertTrue(stored.chain().links().size() == 1 && Principles.isSame(stored.chain().links().getFirst().principle(), holder),
                    name + ": the phial holds a single link of the principle");
            helper.assertTrue(ClayPhialItem.isFull(stack) && stored.volume() == ClayPhialItem.CAPACITY,
                    name + ": the phial is full at its capacity");
            helper.assertTrue(stored.ka() == ClayPhialItem.CAPACITY * holder.value().weight(),
                    name + ": Ka is the capacity times the weight, but was " + stored.ka());
        }
        helper.succeed();
    }

    /**
     * Joining a principle onto a phial, as the JEI cheat give does: the principle is appended, stacked or refused by the limits,
     * the same as a Sema Table join of 250 mB. The phial that is joined onto is not changed.
     */
    public static void filledPhialJoinsPrinciples(GameTestHelper helper) {
        ItemStack silt = ClayPhialItem.createFilled(p("silt"));

        // Silt then Loam: Ka 250 + 500 over W 3 is 250 mB, the phial stays full
        ItemStack appended = joinedPhial(helper, silt, p("loam"), "append Loam");
        expectLibation(helper, ClayPhialItem.getStored(appended), lib(750, l("silt"), l("loam")), "Silt then Loam");

        // Silt then Silt stacks to Silt x2 at the same 250 mB
        expectLibation(helper, ClayPhialItem.getStored(joinedPhial(helper, silt, p("silt"), "stack Silt")), lib(500, l("silt", 2)),
                "Silt then Silt");

        // Silt x2 at 250 mB meets Gleam: Silt² · Gleam, Ka 750, W 3, 250 mB. The Gleam sits after the Silt
        ItemStack silt2 = ClayPhialItem.createFilled(Chain.of(l("silt", 2)), ClayPhialItem.CAPACITY);
        expectLibation(helper, ClayPhialItem.getStored(joinedPhial(helper, silt2, p("gleam"), "Gleam after Silt x2")),
                lib(750, l("silt", 2), l("gleam")), "Silt x2 then Gleam");

        // Silt meets Gleam at equal volumes: the opposites sit side by side, Ka 500 over W 2, 250 mB
        expectLibation(helper, ClayPhialItem.getStored(joinedPhial(helper, silt, p("gleam"), "Gleam after Silt")),
                lib(500, l("silt"), l("gleam")), "Silt then Gleam");

        // A fifth link and a fourth Silt are refused by the T1 limits
        ItemStack fourLinks = ClayPhialItem.createFilled(Chain.of(l("silt"), l("ash"), l("loam"), l("shard")), ClayPhialItem.CAPACITY);
        helper.assertTrue(ClayPhialItem.withAppended(fourLinks, p("gleam")).isEmpty(), "a fifth link is blocked by the limits");
        ItemStack silt3 = ClayPhialItem.createFilled(Chain.of(l("silt", 3)), ClayPhialItem.CAPACITY);
        helper.assertTrue(ClayPhialItem.withAppended(silt3, p("silt")).isEmpty(), "a fourth Silt is blocked by the limits");

        // A phial that holds nothing takes the principle as a fresh phial
        expectLibation(helper, ClayPhialItem.getStored(joinedPhial(helper, new ItemStack(ItemRegistry.CLAY_PHIAL.get()), p("silt"), "empty")),
                lib(250, l("silt")), "empty phial then Silt");

        // The phial joined onto keeps its libation
        expectLibation(helper, ClayPhialItem.getStored(silt), lib(250, l("silt")), "the joined phial is unchanged");
        helper.succeed();
    }

    /**
     * @return the phial joined with the principle, failing the test if the join is blocked.
     */
    private static ItemStack joinedPhial(GameTestHelper helper, ItemStack phial, Holder<Principle> principle, String what) {
        Optional<ItemStack> joined = ClayPhialItem.withAppended(phial, principle);
        if (joined.isEmpty()) {
            helper.fail(what + " should not be blocked");
        }
        return joined.orElse(ItemStack.EMPTY);
    }
}
