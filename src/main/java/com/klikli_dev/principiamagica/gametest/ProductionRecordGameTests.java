// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.UUID;

/**
 * The saved form of the productions: a production round-trips, an old save without productions loads, a damaged production is dropped alone, and the
 * operations on a saved production keep its rules: collected items never pass the plan, and an ended production with items waits to be returned.
 */
public final class ProductionRecordGameTests {

    private static final UUID ORDER = new UUID(7, 1);
    private static final UUID OTHER_ORDER = new UUID(7, 2);
    private static final UUID WORKSHOP = new UUID(7, 3);
    private static final UUID STORAGE = new UUID(7, 4);
    private static final UUID UNKNOWN_WORKSHOP = new UUID(7, 5);
    private static final BlockPos SILO = new BlockPos(3, 2, 3);

    private ProductionRecordGameTests() {
    }

    /**
     * A complete plan of four oak planks from two oak logs: one log is taken, one log is left over.
     */
    static ProductionPlan planksPlan() {
        ProductionPlan plan = ProductionPlannerGameTests.plan(List.of(new ItemStack(Items.OAK_LOG, 2)), ProductionPlannerGameTests.woodAndTorch(),
                Items.OAK_PLANKS, 4, 1).plan();
        if (plan.outcome() != ProductionPlan.Outcome.COMPLETE) {
            throw new IllegalStateException("The planks plan is complete: " + plan);
        }
        return plan;
    }

    static Production production(UUID order, UUID workshop) {
        return new Production(order, workshop, STORAGE, planksPlan(), Production.Stage.COLLECTING, List.of(SILO), List.of());
    }

    /**
     * A production round-trips through its codec with every field kept.
     */
    public static void productionCodecRoundTrips(GameTestHelper helper) {
        Production production = new Production(ORDER, WORKSHOP, STORAGE, planksPlan(), Production.Stage.COLLECTING, List.of(SILO),
                List.of(new Amount(new ItemStack(Items.OAK_LOG), 1)));
        Tag saved = Production.CODEC.encodeStart(NbtOps.INSTANCE, production).getOrThrow();
        Production back = Production.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();

        helper.assertTrue(back.order().equals(ORDER) && back.workshop().equals(WORKSHOP) && back.storage().equals(STORAGE),
                "The ids come back, got " + back);
        helper.assertTrue(back.stage() == Production.Stage.COLLECTING, "The stage comes back, got " + back.stage());
        helper.assertTrue(back.silos().equals(List.of(SILO)), "The silo comes back, got " + back.silos());
        helper.assertTrue(back.plan().amount() == 4 && back.plan().steps().size() == 1, "The plan comes back, got " + back.plan());
        helper.assertTrue(back.collectedOf(new ItemStack(Items.OAK_LOG)) == 1 && back.rawOf(new ItemStack(Items.OAK_LOG)) == 1,
                "One of one log is collected, got " + back.collected());
        helper.succeed();
    }

    /**
     * A save written before productions existed is the plain list of workshops, and it loads with no productions. A compound without the productions
     * key loads too.
     */
    public static void oldSaveLoadsWithoutProductions(GameTestHelper helper) {
        Workshop workshop = Workshop.empty(WORKSHOP);
        Tag plain = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, workshopsOf(workshop)).getOrThrow();
        helper.assertTrue(plain instanceof ListTag, "A save without productions is the plain list, got " + plain.getClass().getSimpleName());
        Workshops loadedPlain = Workshops.CODEC.parse(NbtOps.INSTANCE, plain).getOrThrow();
        helper.assertTrue(loadedPlain.productions().isEmpty() && loadedPlain.get(WORKSHOP).isPresent(), "The plain save loads with no productions");

        Tag list = Workshop.CODEC.listOf().encodeStart(NbtOps.INSTANCE, List.of(workshop)).getOrThrow();
        CompoundTag compound = new CompoundTag();
        compound.put("workshops", list);
        Workshops loaded = Workshops.CODEC.parse(NbtOps.INSTANCE, compound).getOrThrow();
        helper.assertTrue(loaded.productions().isEmpty() && loaded.get(WORKSHOP).isPresent(), "A compound without productions loads");
        helper.succeed();
    }

    /**
     * Of the saved productions, a damaged one is dropped alone: the collected items above the plan, and a production of a workshop that is not in the
     * save. The good one loads.
     */
    public static void damagedProductionIsDroppedAlone(GameTestHelper helper) {
        Workshops data = workshopsOf(Workshop.empty(WORKSHOP));
        data.putProduction(production(ORDER, WORKSHOP));
        Production overCollected = production(OTHER_ORDER, WORKSHOP).withCollected(List.of(new Amount(new ItemStack(Items.OAK_LOG), 2)));
        data.putProduction(overCollected);
        data.putProduction(production(new UUID(7, 6), UNKNOWN_WORKSHOP));

        Tag saved = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        Workshops loaded = Workshops.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(loaded.productions().size() == 1, "Only the good production loads, got " + loaded.productions().size());
        helper.assertTrue(loaded.production(ORDER).isPresent(), "The good production is kept");
        helper.assertTrue(loaded.production(OTHER_ORDER).isEmpty(), "A production collecting more than its plan is dropped");
        helper.succeed();
    }

    /**
     * Collecting counts only what the plan takes, a second collect gets nothing, and a production that holds items ends into RETURNING, while an empty
     * one leaves. The workshop and the productions are removed again, since the saved data is shared with the other scenes.
     */
    public static void collectStopsAtThePlanAndEndKeepsItems(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Workshops data = Workshops.of(level);
        data.put(Workshop.empty(WORKSHOP));
        // A loaded position, so the productions know that their silos hold nothing: an unloaded silo may hold items
        List<BlockPos> silos = List.of(helper.absolutePos(SILO));
        data.putProduction(production(ORDER, WORKSHOP).withSilos(silos));
        data.putProduction(production(OTHER_ORDER, WORKSHOP).withSilos(silos));
        try {
            helper.assertTrue(Productions.collect(level, ORDER, new ItemStack(Items.OAK_LOG), 5) == 1, "The plan takes one log, five are offered");
            helper.assertTrue(Productions.collect(level, ORDER, new ItemStack(Items.OAK_LOG), 5) == 0, "A second collect takes nothing");
            // The one log is all the plan takes: the production crafts from its silos now, and the record no longer counts the log
            Production crafting = Productions.of(level, ORDER).orElseThrow();
            helper.assertTrue(crafting.stage() == Production.Stage.CRAFTING, "The plan's log is in, so the production crafts, got " + crafting.stage());
            helper.assertTrue(crafting.collectedOf(new ItemStack(Items.OAK_LOG)) == 0, "The record holds no collected count from crafting on");
            helper.assertTrue(Productions.outstanding(crafting).isEmpty(), "Nothing is left to collect");

            // A production whose silos hold nothing leaves when it ends; one with items in its silos returns them, see ProductionOrderRowGameTests
            Productions.end(level, ORDER);
            helper.assertTrue(Productions.of(level, ORDER).isEmpty(), "An ended production with no items in its silos leaves");

            Productions.end(level, OTHER_ORDER);
            helper.assertTrue(Productions.of(level, OTHER_ORDER).isEmpty(), "An empty production leaves");
        } finally {
            data.removeProduction(ORDER);
            data.removeProduction(OTHER_ORDER);
            data.remove(WORKSHOP);
        }
        helper.succeed();
    }

    private static Workshops workshopsOf(Workshop workshop) {
        Workshops data = new Workshops();
        data.put(workshop);
        return data;
    }
}
