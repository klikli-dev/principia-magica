// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.modonomicon.research.ResearchServices;
import com.klikli_dev.modonomicon.research.action.ResearchActions;
import com.klikli_dev.modonomicon.research.data.ResearchData;
import com.klikli_dev.modonomicon.research.data.ResearchDataManager;
import com.klikli_dev.modonomicon.research.state.ResearchStateManager;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.research.decree.DecreeCommands;
import com.klikli_dev.principiamagica.content.research.decree.DecreeGaps;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteData;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteItem;
import com.klikli_dev.principiamagica.content.research.decree.DecreeProgression;
import com.klikli_dev.principiamagica.datagen.decree.DecreeCopies;
import com.klikli_dev.principiamagica.datagen.decree.PrincipiaDecrees;
import com.klikli_dev.principiamagica.datagen.research.PrincipiaResearch;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The book hands out a decree note: a research stage gives an unbound note, which binds to the first player who uses it.
 */
public final class DecreeNoteGameTests {

    private static final Identifier NATRON_ID = PrincipiaDecrees.NATRON.identifier();
    private static final Identifier COPY_FACT_ID = DecreeCopies.copyFact(PrincipiaResearch.DECREE_NATRON).id();

    private DecreeNoteGameTests() {
    }

    /**
     * Completing the stage that gives the note hands the player exactly one unbound note of the natron decree. Completing it again gives
     * nothing.
     */
    public static void bookStageGivesOneUnboundNote(GameTestHelper helper) {
        ServerPlayer player = LexiconGameTests.survivalPlayer(helper);
        ResearchData.NodeStageRule stage = noteStage(helper, NATRON_ID);
        helper.assertTrue(notesHeld(player) == 0, "A new player holds no decree note");

        for (Identifier fact : stage.requiredFactIds()) {
            grant(player, fact);
        }
        helper.assertTrue(notesHeld(player) == 1, "Completing the stage gives one note, got " + notesHeld(player));
        ItemStack note = heldNotes(player).getFirst();
        helper.assertTrue(DecreeNoteItem.unboundDecree(note).equals(Optional.of(NATRON_ID)), "The note is an unbound natron note");
        helper.assertTrue(DecreeNoteItem.data(note).isEmpty(), "A book note has no gaps until it is bound");

        for (Identifier fact : stage.requiredFactIds()) {
            grant(player, fact);
        }
        helper.assertTrue(notesHeld(player) == 1, "The stage gives its note once, got " + notesHeld(player));
        helper.succeed();
    }

    /**
     * Using an unbound note in hand binds it to the player: its seed and its gaps are the player's, and the note is no longer unbound.
     */
    public static void unboundNoteBindsOnFirstUse(GameTestHelper helper) {
        ServerPlayer player = LexiconGameTests.survivalPlayer(helper);
        ItemStack note = DecreeNoteItem.unboundTemplate(NATRON_ID).create();
        player.setItemInHand(InteractionHand.MAIN_HAND, note);

        helper.assertTrue(ItemRegistry.DECREE_NOTE.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND) != InteractionResult.PASS,
                "Using an unbound note is not a pass");
        ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
        Optional<DecreeNoteData> data = DecreeNoteItem.data(held);
        helper.assertTrue(data.isPresent(), "Using the note binds it");
        helper.assertTrue(data.get().decree().equals(NATRON_ID), "The bound note is for the natron decree");
        helper.assertTrue(data.get().seed() == DecreeGaps.seedFor(player.getUUID(), NATRON_ID), "The bound note has the player's seed");
        helper.assertTrue(data.get().gaps().size() == 5, "The bound note has the natron decree's five gaps, got " + data.get().gaps().size());
        helper.assertTrue(DecreeNoteItem.unboundDecree(held).isEmpty(), "A bound note is no longer unbound");
        helper.succeed();
    }

    /**
     * A bound note keeps its seed when it is bound again, and an unbound note of a decree this world does not know stays unbound.
     */
    public static void bindIsOnceAndNeedsAKnownDecree(GameTestHelper helper) {
        ServerPlayer player = LexiconGameTests.survivalPlayer(helper);
        ItemStack note = DecreeNoteItem.unboundTemplate(NATRON_ID).create();
        helper.assertTrue(DecreeNoteItem.bind(note, player), "The first bind binds the note");
        DecreeNoteData bound = DecreeNoteItem.data(note).orElseThrow();
        helper.assertTrue(!DecreeNoteItem.bind(note, player), "A bound note is not bound again");
        helper.assertTrue(DecreeNoteItem.data(note).orElseThrow().equals(bound), "A second bind changes nothing");

        ItemStack unknown = DecreeNoteItem.unboundTemplate(PrincipiaMagica.loc("no_such_decree")).create();
        helper.assertTrue(!DecreeNoteItem.bind(unknown, player), "An unknown decree does not bind");
        helper.assertTrue(DecreeNoteItem.unboundDecree(unknown).isPresent(), "An unknown decree stays unbound");
        helper.succeed();
    }

    /**
     * A reset lets the book hand the note out again: the reset takes the entry's fact back, the stage completes once more, and a second note
     * is given. The first note stays with the player.
     */
    public static void resetLetsTheBookGiveTheNoteAgain(GameTestHelper helper) {
        ServerPlayer player = LexiconGameTests.survivalPlayer(helper);
        ResearchData.NodeStageRule stage = noteStage(helper, NATRON_ID);
        for (Identifier fact : stage.requiredFactIds()) {
            grant(player, fact);
        }
        helper.assertTrue(notesHeld(player) == 1, "The first note is given");

        DecreeCommands.resetDecree(player, NATRON_ID, PrincipiaDecrees.NATRON.identifier());
        for (Identifier fact : stage.requiredFactIds()) {
            helper.assertTrue(!ResearchStateManager.get().getStateFor(player).hasFact(fact), "The reset takes the entry's fact back");
            grant(player, fact);
        }
        helper.assertTrue(notesHeld(player) == 2, "After the reset the book gives a second note, got " + notesHeld(player));
        helper.succeed();
    }

    /**
     * The copy is not available before the book has handed out the first note. The copy fact comes with the note, and the copy stage
     * completes with it, so the copy stage gates nothing.
     */
    public static void copyNeedsTheFirstNote(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        giveClayBalls(player, 1);
        helper.assertTrue(copy(helper, player) == ResearchActions.Result.INVALID, "Before the note the copy is not available");
        helper.assertTrue(clayBalls(player) == 1, "A refused copy takes no clay ball");

        grantNoteStage(helper, player);
        helper.assertTrue(ResearchStateManager.get().getStateFor(player).hasFact(COPY_FACT_ID), "The note stage grants the copy fact");
        ResearchData.NodeStageRule copyStage = stageRequiring(helper, COPY_FACT_ID);
        helper.assertTrue(ResearchStateManager.get().getStateFor(player).isStageCompleted(copyStage.nodeId(), copyStage.stageIndex()),
                "The copy stage completes with the note");
        helper.succeed();
    }

    /**
     * A copy costs one clay ball and gives one more unbound note of the natron decree.
     */
    public static void copyCostsOneClayBallAndGivesOneUnboundNote(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        grantNoteStage(helper, player);
        helper.assertTrue(unboundNotes(player) == 1, "The book gave one unbound note");
        giveClayBalls(player, 1);

        helper.assertTrue(copy(helper, player) == ResearchActions.Result.PERFORMED, "The copy is performed with a clay ball");
        helper.assertTrue(clayBalls(player) == 0, "The copy costs one clay ball, got " + clayBalls(player) + " left");
        helper.assertTrue(notesHeld(player) == 2, "The copy gives one note, got " + notesHeld(player) + " held");
        helper.assertTrue(unboundNotes(player) == 2, "The copy is an unbound natron note, got " + unboundNotes(player) + " unbound");
        helper.succeed();
    }

    /**
     * The copy repeats for every clay ball: three clay balls make three copies, and a fourth copy without clay is refused.
     */
    public static void copyIsRepeatableForEveryClayBall(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        grantNoteStage(helper, player);
        giveClayBalls(player, 3);

        for (int i = 0; i < 3; i++) {
            helper.assertTrue(copy(helper, player) == ResearchActions.Result.PERFORMED, "Copy " + (i + 1) + " is performed");
        }
        helper.assertTrue(clayBalls(player) == 0, "Three copies cost three clay balls, got " + clayBalls(player) + " left");
        helper.assertTrue(notesHeld(player) == 4, "The book note and three copies are held, got " + notesHeld(player));
        helper.assertTrue(copy(helper, player) == ResearchActions.Result.UNAFFORDABLE, "A copy without a clay ball is unaffordable");
        helper.assertTrue(notesHeld(player) == 4, "A refused copy gives no note");
        helper.succeed();
    }

    /**
     * A copy needs a clay ball: without one it is unaffordable, and another item does not pay for it.
     */
    public static void copyFailsWithoutAClayBall(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        grantNoteStage(helper, player);
        helper.assertTrue(copy(helper, player) == ResearchActions.Result.UNAFFORDABLE, "A copy without a clay ball is unaffordable");

        player.getInventory().add(new ItemStack(Items.SAND, 4));
        helper.assertTrue(copy(helper, player) == ResearchActions.Result.UNAFFORDABLE, "Sand does not pay for a copy");
        helper.assertTrue(notesHeld(player) == 1, "A refused copy gives no note, got " + notesHeld(player));
        helper.succeed();
    }

    /**
     * A copy does not solve the decree: the decree stage stays the current stage, and the decree's fact is not granted, so the natron
     * pages stay closed.
     */
    public static void copyKeepsTheDecreeGated(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        grantNoteStage(helper, player);
        giveClayBalls(player, 1);
        helper.assertTrue(copy(helper, player) == ResearchActions.Result.PERFORMED, "The copy is performed");

        var state = ResearchStateManager.get().getStateFor(player);
        ResearchData.NodeStageRule decreeStage = stageRequiring(helper, PrincipiaResearch.DECREE_NATRON.id());
        helper.assertTrue(!state.hasFact(PrincipiaResearch.DECREE_NATRON.id()), "A copy does not grant the decree's fact");
        helper.assertTrue(state.currentStageIndex(decreeStage.nodeId()) == decreeStage.stageIndex(),
                "The decree stage is still the current stage");
        helper.assertTrue(!state.isStageCompleted(decreeStage.nodeId(), decreeStage.stageIndex()), "The decree stage is not complete");
        helper.succeed();
    }

    /**
     * A reset takes the copy back with the note: the copy waits for the book to hand out the note again, and then it is available again.
     */
    public static void resetTakesTheCopyBack(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        grantNoteStage(helper, player);
        giveClayBalls(player, 2);
        helper.assertTrue(copy(helper, player) == ResearchActions.Result.PERFORMED, "The copy is performed before the reset");

        DecreeCommands.resetDecree(player, NATRON_ID, PrincipiaResearch.DECREE_NATRON.id());
        helper.assertTrue(!ResearchStateManager.get().getStateFor(player).hasFact(COPY_FACT_ID), "The reset takes the copy fact back");
        helper.assertTrue(copy(helper, player) == ResearchActions.Result.INVALID, "After the reset the copy waits for the note again");

        grantNoteStage(helper, player);
        helper.assertTrue(copy(helper, player) == ResearchActions.Result.PERFORMED, "The note given again makes the copy available again");
        helper.succeed();
    }

    /**
     * Grants a fact the way the book does: as a state change, after which the research is re-evaluated and the stages it completes give
     * their effects. A bare grant only sets the fact.
     */
    private static void grant(ServerPlayer player, Identifier fact) {
        ResearchServices.hooks().applyStateChange(player, () -> ResearchStateManager.get().grantFact(player, fact));
    }

    /**
     * @return the stage of the research data that hands out a note of the decree.
     */
    private static ResearchData.NodeStageRule noteStage(GameTestHelper helper, Identifier decree) {
        for (ResearchData.NodeStageRule rule : ResearchDataManager.get().data().stageRulesByLocation().values()) {
            if (DecreeProgression.givesNote(rule, decree)) {
                return rule;
            }
        }
        throw new IllegalStateException("No stage gives a note of " + decree);
    }

    private static List<ItemStack> heldNotes(ServerPlayer player) {
        List<ItemStack> notes = new ArrayList<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.getItem() instanceof DecreeNoteItem) {
                notes.add(stack);
            }
        }
        return notes;
    }

    private static int notesHeld(ServerPlayer player) {
        return heldNotes(player).size();
    }

    private static int unboundNotes(ServerPlayer player) {
        return (int) heldNotes(player).stream().filter(note -> DecreeNoteItem.unboundDecree(note).equals(Optional.of(NATRON_ID))).count();
    }

    /**
     * Gives the book's note stage of the natron decree, the way the book does.
     */
    private static void grantNoteStage(GameTestHelper helper, ServerPlayer player) {
        for (Identifier fact : noteStage(helper, NATRON_ID).requiredFactIds()) {
            grant(player, fact);
        }
    }

    /**
     * Performs the natron copy action, as the book does when the player clicks it.
     */
    private static ResearchActions.Result copy(GameTestHelper helper, ServerPlayer player) {
        return ResearchActions.perform(player, noteStage(helper, NATRON_ID).nodeId(), COPY_FACT_ID);
    }

    /**
     * @return the stage of the research data that completes on the fact.
     */
    private static ResearchData.NodeStageRule stageRequiring(GameTestHelper helper, Identifier fact) {
        for (ResearchData.NodeStageRule rule : ResearchDataManager.get().data().stageRulesByLocation().values()) {
            if (rule.requiredFactIds().contains(fact)) {
                return rule;
            }
        }
        throw new IllegalStateException("No stage requires " + fact);
    }

    /**
     * A survival player that pays the costs of research actions. The test player's abilities allow infinite materials, and Modonomicon
     * waives the costs for such a player, so the abilities are set to survival here.
     */
    private static ServerPlayer payingPlayer(GameTestHelper helper) {
        ServerPlayer player = LexiconGameTests.survivalPlayer(helper);
        player.getAbilities().instabuild = false;
        return player;
    }

    private static void giveClayBalls(ServerPlayer player, int count) {
        player.getInventory().add(new ItemStack(Items.CLAY_BALL, count));
    }

    private static int clayBalls(ServerPlayer player) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(Items.CLAY_BALL)) {
                count += stack.getCount();
            }
        }
        return count;
    }
}
