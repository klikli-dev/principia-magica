// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.modonomicon.research.ResearchServices;
import com.klikli_dev.modonomicon.research.data.ResearchData;
import com.klikli_dev.modonomicon.research.data.ResearchDataManager;
import com.klikli_dev.modonomicon.research.state.ResearchStateManager;
import com.klikli_dev.principiamagica.content.readings.Readings;
import com.klikli_dev.principiamagica.content.readings.ReadingsCommands;
import com.klikli_dev.principiamagica.content.research.decree.Decree;
import com.klikli_dev.principiamagica.content.research.decree.DecreeCommands;
import com.klikli_dev.principiamagica.content.research.decree.DecreeGaps;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteData;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteItem;
import com.klikli_dev.principiamagica.content.research.decree.DecreeProgression;
import com.klikli_dev.principiamagica.datagen.decree.DecreeNotes;
import com.klikli_dev.principiamagica.datagen.decree.PrincipiaDecrees;
import com.klikli_dev.principiamagica.datagen.research.PrincipiaResearch;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The decree debug commands: the give and the reset, and the full readings reset. The commands' logic is called directly.
 */
public class DecreeCommandGameTests {

    private static final Identifier NATRON_ID = PrincipiaDecrees.NATRON.identifier();

    private static Decree natron(GameTestHelper helper) {
        return helper.getLevel().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.DECREE)
                .get(PrincipiaDecrees.NATRON).orElseThrow().value();
    }

    /**
     * @return the natron notes in the inventory of the player.
     */
    private static List<DecreeNoteData> natronNotes(ServerPlayer player) {
        List<DecreeNoteData> notes = new ArrayList<>();
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            Optional<DecreeNoteData> data = DecreeNoteItem.data(inventory.getItem(slot));
            if (data.isPresent() && data.get().decree().equals(NATRON_ID)) {
                notes.add(data.get());
            }
        }
        return notes;
    }

    /**
     * The nodes that the natron fact gates: the nodes with a stage that requires it.
     */
    private static List<Identifier> nodesGatedBy(Identifier fact) {
        List<Identifier> nodes = new ArrayList<>();
        for (ResearchData.NodeStageRule rule : ResearchDataManager.get().data().nodeStageRules()) {
            if (rule.requiredFactIds().contains(fact)) {
                nodes.add(rule.nodeId());
            }
        }
        return nodes;
    }

    public static void giveGivesAFreshUnsolvedNote(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Decree decree = natron(helper);
        long seed = DecreeGaps.seedFor(player.getUUID(), NATRON_ID);
        DecreeCommands.giveNote(player, decree, NATRON_ID, seed);

        List<DecreeNoteData> notes = natronNotes(player);
        helper.assertTrue(notes.size() == 1, "The give command gives one natron note, got " + notes.size());
        DecreeNoteData note = notes.getFirst();
        helper.assertTrue(!note.solved(), "A given note is unsolved");
        helper.assertTrue(note.seed() == seed, "A given note uses the player's seed");
        helper.assertTrue(note.gaps().size() == decree.gaps(), "A given note has the decree's gaps");
        helper.assertTrue(note.gaps().stream().noneMatch(DecreeNoteData.Gap::isFilled), "A given note has no filled gap");
        helper.succeed();
    }

    public static void giveRandomUsesAnotherSeed(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Decree decree = natron(helper);
        long normal = DecreeGaps.seedFor(player.getUUID(), NATRON_ID);
        long random = normal ^ 0x5DEECE66DL;
        DecreeCommands.giveNote(player, decree, NATRON_ID, random);
        helper.assertTrue(natronNotes(player).getFirst().seed() == random, "A random give uses the seed it was given");
        helper.assertTrue(random != normal, "The random seed differs from the player's seed");
        helper.succeed();
    }

    /**
     * A reset takes the decree's fact back and rewinds the gated book entry to its note stage. The entry stays open, since it is still read,
     * so a note can be bought again.
     */
    public static void resetRevokesTheFactAndRewindsTheEntry(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Decree decree = natron(helper);

        List<Identifier> gated = nodesGatedBy(PrincipiaResearch.DECREE_NATRON.id());
        helper.assertTrue(!gated.isEmpty(), "The natron fact gates a research node");
        Identifier node = gated.getFirst();

        // Play the entry through as the book does: the entry is read, the note is bought, and the solved note is read.
        for (Identifier fact : requiredFacts(node)) {
            grant(player, fact);
        }
        grant(player, DecreeNotes.noteFact(PrincipiaResearch.DECREE_NATRON).id());
        DecreeNoteData solved = DecreeNoteData.fresh(NATRON_ID, 7L, DecreeGaps.positions(decree, 7L));
        for (int gap : solved.unfilledPositions()) {
            solved = solved.withFilled(gap, decree.principles().get(gap));
        }
        helper.assertTrue(DecreeProgression.read(player, solved) == DecreeProgression.ReadResult.GRANTED, "The solved note is read");
        helper.assertTrue(ResearchServices.state().getStateFor(player).hasFact(PrincipiaResearch.DECREE_NATRON.id()),
                "Reading the note grants the fact");

        DecreeCommands.resetDecree(player, NATRON_ID, PrincipiaResearch.DECREE_NATRON.id());
        var state = ResearchServices.state().getStateFor(player);
        helper.assertTrue(!state.hasFact(PrincipiaResearch.DECREE_NATRON.id()), "Reset revokes the natron fact");
        helper.assertTrue(!state.hasFact(DecreeNotes.noteFact(PrincipiaResearch.DECREE_NATRON).id()), "Reset revokes the note fact");
        helper.assertTrue(state.isNodeUnlocked(node), "Reset keeps the entry open, it is still read");
        helper.assertTrue(state.currentStageIndex(node) == stageRequiring(DecreeNotes.noteFact(PrincipiaResearch.DECREE_NATRON).id()).stageIndex(),
                "Reset returns the entry to its note stage");
        helper.succeed();
    }

    /**
     * Grants a fact the way the book does, see {@code DecreeNoteGameTests}.
     */
    private static void grant(ServerPlayer player, Identifier fact) {
        ResearchServices.hooks().applyStateChange(player, () -> ResearchStateManager.get().grantFact(player, fact));
    }

    /**
     * @return the facts the node requires, which the book grants when the player reads the entry.
     */
    private static List<Identifier> requiredFacts(Identifier node) {
        for (ResearchData.NodeRule rule : ResearchDataManager.get().data().nodeRules()) {
            if (rule.nodeId().equals(node)) {
                return rule.requiredFactIds();
            }
        }
        throw new IllegalStateException("No node rule for " + node);
    }

    /**
     * @return the stage of the research data that completes on the fact.
     */
    private static ResearchData.NodeStageRule stageRequiring(Identifier fact) {
        for (ResearchData.NodeStageRule rule : ResearchDataManager.get().data().stageRulesByLocation().values()) {
            if (rule.requiredFactIds().contains(fact)) {
                return rule;
            }
        }
        throw new IllegalStateException("No stage requires " + fact);
    }

    public static void readingsResetClearsReadingsAndDecrees(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Readings.add(player, Items.SAND);
        helper.assertTrue(Readings.isRead(player, Items.SAND), "The sand is read before the reset");
        ResearchStateManager.get().grantFact(player, PrincipiaResearch.DECREE_NATRON.id());
        helper.assertTrue(ResearchServices.state().getStateFor(player).hasFact(PrincipiaResearch.DECREE_NATRON.id()),
                "The fact is held before the reset");

        ReadingsCommands.resetFully(player);

        helper.assertTrue(!Readings.isRead(player, Items.SAND), "The readings reset clears the readings");
        helper.assertTrue(!ResearchServices.state().getStateFor(player).hasFact(PrincipiaResearch.DECREE_NATRON.id()),
                "The readings reset leaves no decree fact");
        helper.succeed();
    }
}
