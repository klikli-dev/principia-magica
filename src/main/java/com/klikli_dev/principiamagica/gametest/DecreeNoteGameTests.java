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
import com.klikli_dev.principiamagica.content.research.decree.Decree;
import com.klikli_dev.principiamagica.content.research.decree.DecreeCommands;
import com.klikli_dev.principiamagica.content.research.decree.DecreeGaps;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteData;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteItem;
import com.klikli_dev.principiamagica.content.research.decree.DecreeProgression;
import com.klikli_dev.principiamagica.datagen.decree.DecreeNotes;
import com.klikli_dev.principiamagica.datagen.decree.PrincipiaDecrees;
import com.klikli_dev.principiamagica.datagen.research.PrincipiaResearch;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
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
 * The decree notes: the book's first stage of a decree sells a note for a clay ball, and solving the decree completes the stage after it.
 * A note binds to the first player who uses it.
 */
public final class DecreeNoteGameTests {

    private static final Identifier NATRON_ID = PrincipiaDecrees.NATRON.identifier();
    private static final Identifier NOTE_FACT_ID = DecreeNotes.noteFact(PrincipiaResearch.DECREE_NATRON).id();
    private static final Identifier DECREE_FACT_ID = PrincipiaResearch.DECREE_NATRON.id();

    private DecreeNoteGameTests() {
    }

    /**
     * Before the entry is read its node is closed, so the note cannot be bought, and no clay ball is taken. Once the entry is read the note
     * is available.
     */
    public static void noteNeedsTheEntryRead(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        giveClayBalls(player, 1);
        helper.assertTrue(buyNote(helper, player) == ResearchActions.Result.INVALID, "Before the entry is read the note is not available");
        helper.assertTrue(clayBalls(player) == 1, "A refused note takes no clay ball");
        helper.assertTrue(notesHeld(player) == 0, "A refused note gives no note");

        readEntry(helper, player);
        helper.assertTrue(buyNote(helper, player) == ResearchActions.Result.PERFORMED, "After the entry is read the note is available");
        helper.succeed();
    }

    /**
     * A note costs one clay ball and gives one unbound note of the natron decree. Buying it grants the note fact, which completes the note
     * stage.
     */
    public static void noteCostsOneClayBallAndGivesOneUnboundNote(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        readEntry(helper, player);
        giveClayBalls(player, 1);

        helper.assertTrue(buyNote(helper, player) == ResearchActions.Result.PERFORMED, "The note is bought with a clay ball");
        helper.assertTrue(clayBalls(player) == 0, "The note costs one clay ball, got " + clayBalls(player) + " left");
        helper.assertTrue(notesHeld(player) == 1, "The note gives one note, got " + notesHeld(player));
        helper.assertTrue(unboundNotes(player) == 1, "The note is an unbound natron note, got " + unboundNotes(player));
        helper.assertTrue(DecreeNoteItem.data(heldNotes(player).getFirst()).isEmpty(), "A bought note has no gaps until it is bound");

        var state = ResearchStateManager.get().getStateFor(player);
        ResearchData.NodeStageRule noteStage = noteStage(helper);
        helper.assertTrue(state.hasFact(NOTE_FACT_ID), "Buying the note grants the note fact");
        helper.assertTrue(state.isStageCompleted(noteStage.nodeId(), noteStage.stageIndex()), "Buying the note completes the note stage");
        helper.succeed();
    }

    /**
     * A note needs a clay ball: without one it is unaffordable, and another item does not pay for it.
     */
    public static void noteFailsWithoutAClayBall(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        readEntry(helper, player);
        helper.assertTrue(buyNote(helper, player) == ResearchActions.Result.UNAFFORDABLE, "A note without a clay ball is unaffordable");

        player.getInventory().add(new ItemStack(Items.SAND, 4));
        helper.assertTrue(buyNote(helper, player) == ResearchActions.Result.UNAFFORDABLE, "Sand does not pay for a note");
        helper.assertTrue(notesHeld(player) == 0, "A refused note gives no note, got " + notesHeld(player));
        helper.assertTrue(!ResearchStateManager.get().getStateFor(player).hasFact(NOTE_FACT_ID), "A refused note does not grant the note fact");
        helper.succeed();
    }

    /**
     * The note repeats for every clay ball: three clay balls make three notes, and a fourth note without clay is refused.
     */
    public static void noteIsRepeatableForEveryClayBall(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        readEntry(helper, player);
        giveClayBalls(player, 3);

        for (int i = 0; i < 3; i++) {
            helper.assertTrue(buyNote(helper, player) == ResearchActions.Result.PERFORMED, "Note " + (i + 1) + " is bought");
        }
        helper.assertTrue(clayBalls(player) == 0, "Three notes cost three clay balls, got " + clayBalls(player) + " left");
        helper.assertTrue(notesHeld(player) == 3, "Three notes are held, got " + notesHeld(player));
        helper.assertTrue(unboundNotes(player) == 3, "All three notes are unbound, got " + unboundNotes(player));
        helper.assertTrue(buyNote(helper, player) == ResearchActions.Result.UNAFFORDABLE, "A note without a clay ball is unaffordable");
        helper.assertTrue(notesHeld(player) == 3, "A refused note gives no note");
        helper.succeed();
    }

    /**
     * A note does not solve the decree: the decree stage stays the current stage, and the decree's fact is not granted, so the natron pages
     * stay closed.
     */
    public static void noteDoesNotSolveTheDecree(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        readEntry(helper, player);
        giveClayBalls(player, 1);
        helper.assertTrue(buyNote(helper, player) == ResearchActions.Result.PERFORMED, "The note is bought");

        var state = ResearchStateManager.get().getStateFor(player);
        ResearchData.NodeStageRule decreeStage = stageRequiring(helper, DECREE_FACT_ID);
        helper.assertTrue(!state.hasFact(DECREE_FACT_ID), "A note does not grant the decree's fact");
        helper.assertTrue(state.currentStageIndex(decreeStage.nodeId()) == decreeStage.stageIndex(), "The decree stage is the current stage");
        helper.assertTrue(!state.isStageCompleted(decreeStage.nodeId(), decreeStage.stageIndex()), "The decree stage is not complete");
        helper.succeed();
    }

    /**
     * Solving the note and reading it grants the decree's fact, which completes the decree stage.
     */
    public static void solvingCompletesTheDecreeStage(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        readEntry(helper, player);
        giveClayBalls(player, 1);
        helper.assertTrue(buyNote(helper, player) == ResearchActions.Result.PERFORMED, "The note is bought");

        helper.assertTrue(DecreeProgression.read(player, solvedNote(helper)) == DecreeProgression.ReadResult.GRANTED, "The solved note is read");
        var state = ResearchStateManager.get().getStateFor(player);
        ResearchData.NodeStageRule decreeStage = stageRequiring(helper, DECREE_FACT_ID);
        helper.assertTrue(state.hasFact(DECREE_FACT_ID), "Reading the solved note grants the decree's fact");
        helper.assertTrue(state.isStageCompleted(decreeStage.nodeId(), decreeStage.stageIndex()), "Solving the decree completes the decree stage");
        helper.succeed();
    }

    /**
     * A reset takes the decree's fact and the note fact back. The entry stays open, the player is back at the note stage, and a note can be
     * bought again.
     */
    public static void resetReturnsToTheNoteStage(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        readEntry(helper, player);
        giveClayBalls(player, 2);
        helper.assertTrue(buyNote(helper, player) == ResearchActions.Result.PERFORMED, "The note is bought before the reset");
        helper.assertTrue(DecreeProgression.read(player, solvedNote(helper)) == DecreeProgression.ReadResult.GRANTED, "The solved note is read");

        DecreeCommands.resetDecree(player, NATRON_ID, DECREE_FACT_ID);
        var state = ResearchStateManager.get().getStateFor(player);
        ResearchData.NodeStageRule noteStage = noteStage(helper);
        helper.assertTrue(!state.hasFact(DECREE_FACT_ID), "The reset takes the decree's fact back");
        helper.assertTrue(!state.hasFact(NOTE_FACT_ID), "The reset takes the note fact back");
        helper.assertTrue(state.isNodeUnlocked(noteStage.nodeId()), "The entry stays open after the reset");
        helper.assertTrue(state.currentStageIndex(noteStage.nodeId()) == noteStage.stageIndex(), "The reset returns to the note stage");
        helper.assertTrue(!state.isStageCompleted(noteStage.nodeId(), noteStage.stageIndex()), "The note stage is not complete after the reset");

        helper.assertTrue(buyNote(helper, player) == ResearchActions.Result.PERFORMED, "After the reset a note can be bought again");
        helper.assertTrue(clayBalls(player) == 0, "The note after the reset costs a clay ball, got " + clayBalls(player) + " left");
        helper.assertTrue(notesHeld(player) == 2, "The note before and after the reset are held, got " + notesHeld(player));
        helper.succeed();
    }

    /**
     * Using an unbound note in hand binds it to the player: its seed and its gaps are the player's, and the note is no longer unbound.
     */
    public static void unboundNoteBindsOnFirstUse(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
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
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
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
     * Grants a fact the way the book does: as a state change, after which the research is re-evaluated and the stages it completes give
     * their effects. A bare grant only sets the fact.
     */
    private static void grant(ServerPlayer player, Identifier fact) {
        ResearchServices.hooks().applyStateChange(player, () -> ResearchStateManager.get().grantFact(player, fact));
    }

    /**
     * Reads the natron entry as the player does: the entry's node requires the fact of the entry being viewed, granted here.
     */
    private static void readEntry(GameTestHelper helper, ServerPlayer player) {
        Identifier node = noteStage(helper).nodeId();
        for (ResearchData.NodeRule rule : ResearchDataManager.get().data().nodeRules()) {
            if (rule.nodeId().equals(node)) {
                for (Identifier fact : rule.requiredFactIds()) {
                    grant(player, fact);
                }
                return;
            }
        }
        throw new IllegalStateException("No node rule for " + node);
    }

    /**
     * @return the stage of the research data that completes on the note fact.
     */
    private static ResearchData.NodeStageRule noteStage(GameTestHelper helper) {
        return stageRequiring(helper, NOTE_FACT_ID);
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
     * Buys a note the way the player does: performs the note's action on the note fact.
     */
    private static ResearchActions.Result buyNote(GameTestHelper helper, ServerPlayer player) {
        return ResearchActions.perform(player, noteStage(helper).nodeId(), NOTE_FACT_ID);
    }

    /**
     * @return the natron decree, solved: every gap filled with the decree's own principle.
     */
    private static DecreeNoteData solvedNote(GameTestHelper helper) {
        Decree decree = helper.getLevel().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.DECREE)
                .get(PrincipiaDecrees.NATRON).orElseThrow().value();
        DecreeNoteData solved = DecreeNoteData.fresh(NATRON_ID, 7L, DecreeGaps.positions(decree, 7L));
        for (int gap : solved.unfilledPositions()) {
            solved = solved.withFilled(gap, decree.principles().get(gap));
        }
        return solved;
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
     * A survival player that pays the costs of research actions. The test player's abilities allow infinite materials, and Modonomicon
     * waives the costs for such a player, so the abilities are set to survival here.
     */
    private static ServerPlayer payingPlayer(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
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
