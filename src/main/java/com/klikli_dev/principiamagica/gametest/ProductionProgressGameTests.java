// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Span;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The progress of a production: the finished crafts of each step and the golems' work on the crafts. Both round-trip through the saved form, and a
 * progress that breaks the rules of the plan is refused, so a damaged save drops the production alone.
 */
public final class ProductionProgressGameTests {

    private static final UUID ORDER = new UUID(9, 1);
    private static final UUID WORKSHOP = new UUID(9, 2);
    private static final UUID STORAGE = new UUID(9, 3);
    private static final UUID GOLEM = new UUID(9, 4);
    private static final UUID OTHER_GOLEM = new UUID(9, 5);
    private static final BlockPos MAT = new BlockPos(3, 2, 5);
    private static final BlockPos OTHER_MAT = new BlockPos(3, 2, 7);
    private static final BlockPos SILO = new BlockPos(3, 2, 3);

    private ProductionProgressGameTests() {
    }

    /**
     * A production crafting the planks plan: one craft of the one step, with the given progress. Only a collecting production keeps a collected count:
     * the log is collected then, and the crafting stages hold the log in the silos, not in the record.
     */
    private static Production crafting(Production.Stage stage, List<Span> finished, List<Work> working) {
        List<Amount> collected = stage == Production.Stage.COLLECTING ? List.of(new Amount(new ItemStack(Items.OAK_LOG), 1)) : List.of();
        return new Production(ORDER, WORKSHOP, STORAGE, ProductionRecordGameTests.planksPlan(), stage, List.of(SILO), collected, List.of(), finished,
                working);
    }

    /**
     * A work that holds one craft of the step, and has made none.
     */
    private static Work claim(UUID golem, BlockPos mat, int start, int crafts) {
        return new Work(golem, mat, 0, start, 0, crafts, List.of());
    }

    /**
     * A production with finished crafts and a work round-trips through the saved form with every field kept.
     */
    public static void progressCodecRoundTrips(GameTestHelper helper) {
        Production production = crafting(Production.Stage.CRAFTING, List.of(), List.of(claim(GOLEM, MAT, 0, 1)));
        Tag saved = Production.CODEC.encodeStart(NbtOps.INSTANCE, production).getOrThrow();
        Production back = Production.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(back.working().equals(production.working()), "The work comes back, got " + back.working());
        helper.assertTrue(back.finished().isEmpty(), "No craft is finished yet, got " + back.finished());

        Production done = crafting(Production.Stage.CRAFTING, List.of(new Span(0, 0, 1)), List.of());
        Tag savedDone = Production.CODEC.encodeStart(NbtOps.INSTANCE, done).getOrThrow();
        Production backDone = Production.CODEC.parse(NbtOps.INSTANCE, savedDone).getOrThrow();
        helper.assertTrue(backDone.finishedOf(0) == 1 && backDone.allFinished(), "The finished craft comes back, got " + backDone.finished());
        helper.succeed();
    }

    /**
     * A progress that breaks the plan's rules is refused: a craft finished twice, a work on a finished craft, two works on one craft, a work held by
     * one golem twice, a work while collecting, and a span beyond the step's crafts.
     */
    public static void progressKeepsItsRules(GameTestHelper helper) {
        helper.assertTrue(problemOf(crafting(Production.Stage.CRAFTING, List.of(new Span(0, 0, 1)), List.of(claim(GOLEM, MAT, 0, 1)))).isPresent(),
                "A work may not take a finished craft");
        helper.assertTrue(problemOf(crafting(Production.Stage.CRAFTING, List.of(new Span(0, 0, 1), new Span(0, 0, 1)), List.of())).isPresent(),
                "A craft is not finished twice");
        helper.assertTrue(problemOf(crafting(Production.Stage.CRAFTING, List.of(), List.of(claim(GOLEM, MAT, 0, 1), claim(OTHER_GOLEM, OTHER_MAT, 0, 1))))
                .isPresent(), "Two works may not take the same craft");
        helper.assertTrue(problemOf(crafting(Production.Stage.CRAFTING, List.of(), List.of(claim(GOLEM, MAT, 0, 1), claim(GOLEM, OTHER_MAT, 1, 1))))
                .isPresent(), "A golem holds one work");
        helper.assertTrue(problemOf(crafting(Production.Stage.CRAFTING, List.of(), List.of(claim(GOLEM, MAT, 0, 1), claim(OTHER_GOLEM, MAT, 1, 1))))
                .isPresent(), "A mat is held by one golem");
        helper.assertTrue(problemOf(crafting(Production.Stage.COLLECTING, List.of(), List.of(claim(GOLEM, MAT, 0, 1)))).isPresent(),
                "Only a crafting production has work");
        helper.assertTrue(problemOf(crafting(Production.Stage.CRAFTING, List.of(new Span(0, 0, 2)), List.of())).isPresent(),
                "A span may not pass the step's crafts");
        helper.assertTrue(problemOf(new Production(ORDER, WORKSHOP, STORAGE, ProductionRecordGameTests.planksPlan(), Production.Stage.CRAFTING,
                List.of(SILO), List.of(new Amount(new ItemStack(Items.OAK_LOG), 1)), List.of(), List.of(), List.of())).isPresent(),
                "A crafting production collects nothing: the silos hold the truth");
        helper.assertTrue(problemOf(crafting(Production.Stage.CRAFTING, List.of(new Span(0, 0, 1)), List.of())).isEmpty(),
                "A finished craft of the step is fine");
        helper.succeed();
    }

    private static Optional<String> problemOf(Production production) {
        return production.problem();
    }
}
