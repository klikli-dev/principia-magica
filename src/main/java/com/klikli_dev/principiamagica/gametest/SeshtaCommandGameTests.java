// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.modonomicon.research.ResearchServices;
import com.klikli_dev.modonomicon.research.data.ResearchData;
import com.klikli_dev.modonomicon.research.data.ResearchDataManager;
import com.klikli_dev.modonomicon.research.state.ResearchStateManager;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.readings.Readings;
import com.klikli_dev.principiamagica.content.readings.ReadingsCommands;
import com.klikli_dev.principiamagica.content.research.seshta.Seshta;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaCommands;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaGaps;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusData;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusItem;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaProgression;
import com.klikli_dev.principiamagica.datagen.seshta.SeshtaPapyrus;
import com.klikli_dev.principiamagica.datagen.seshta.PrincipiaSeshta;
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
 * The seshta debug commands: the give and the reset, and the full readings reset. The commands' logic is called directly.
 */
public class SeshtaCommandGameTests {

    private static final Identifier NATRON_ID = PrincipiaSeshta.NATRON.identifier();

    private static Seshta natron(GameTestHelper helper) {
        return helper.getLevel().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.SESHTA)
                .get(PrincipiaSeshta.NATRON).orElseThrow().value();
    }

    /**
     * @return the natron papyruses in the inventory of the player.
     */
    private static List<SeshtaPapyrusData> natronPapyruses(ServerPlayer player) {
        List<SeshtaPapyrusData> papyruses = new ArrayList<>();
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            Optional<SeshtaPapyrusData> data = SeshtaPapyrusItem.data(inventory.getItem(slot));
            if (data.isPresent() && data.get().seshta().equals(NATRON_ID)) {
                papyruses.add(data.get());
            }
        }
        return papyruses;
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

    public static void giveGivesAFreshUnsolvedPapyrus(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Seshta seshta = natron(helper);
        long seed = SeshtaGaps.seedFor(player.getUUID(), NATRON_ID);
        SeshtaCommands.givePapyrus(player, seshta, NATRON_ID, seed);

        List<SeshtaPapyrusData> papyruses = natronPapyruses(player);
        helper.assertTrue(papyruses.size() == 1, "The give command gives one natron papyrus, got " + papyruses.size());
        SeshtaPapyrusData papyrus = papyruses.getFirst();
        helper.assertTrue(!papyrus.solved(), "A given papyrus is unsolved");
        helper.assertTrue(papyrus.seed() == seed, "A given papyrus uses the player's seed");
        helper.assertTrue(papyrus.gaps().size() == seshta.gaps(), "A given papyrus has the seshta's gaps");
        helper.assertTrue(papyrus.gaps().stream().noneMatch(SeshtaPapyrusData.Gap::isFilled), "A given papyrus has no filled gap");
        helper.succeed();
    }

    public static void giveRandomUsesAnotherSeed(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Seshta seshta = natron(helper);
        long normal = SeshtaGaps.seedFor(player.getUUID(), NATRON_ID);
        long random = normal ^ 0x5DEECE66DL;
        SeshtaCommands.givePapyrus(player, seshta, NATRON_ID, random);
        helper.assertTrue(natronPapyruses(player).getFirst().seed() == random, "A random give uses the seed it was given");
        helper.assertTrue(random != normal, "The random seed differs from the player's seed");
        helper.succeed();
    }

    /**
     * A reset takes the seshta's fact back and rewinds the gated book entry to its papyrus stage. The entry stays open, since it is still read,
     * so a papyrus can be bought again.
     */
    public static void resetRevokesTheFactAndRewindsTheEntry(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Seshta seshta = natron(helper);

        List<Identifier> gated = nodesGatedBy(PrincipiaResearch.SESHTA_NATRON.id());
        helper.assertTrue(!gated.isEmpty(), "The natron fact gates a research node");
        Identifier node = gated.getFirst();

        // Play the entry through as the book does: the entry is read, the papyrus is bought, and the solved papyrus is read.
        for (Identifier fact : requiredFacts(node)) {
            grant(player, fact);
        }
        grant(player, SeshtaPapyrus.papyrusFact(PrincipiaResearch.SESHTA_NATRON).id());
        SeshtaPapyrusData solved = SeshtaPapyrusData.fresh(NATRON_ID, 7L, SeshtaGaps.positions(seshta, 7L));
        for (int gap : solved.unfilledPositions()) {
            solved = solved.withFilled(gap, seshta.principles().get(gap));
        }
        helper.assertTrue(SeshtaProgression.read(player, solved) == SeshtaProgression.ReadResult.GRANTED, "The solved papyrus is read");
        helper.assertTrue(ResearchServices.state().getStateFor(player).hasFact(PrincipiaResearch.SESHTA_NATRON.id()),
                "Reading the papyrus grants the fact");

        SeshtaCommands.resetSeshta(player, NATRON_ID, PrincipiaResearch.SESHTA_NATRON.id());
        var state = ResearchServices.state().getStateFor(player);
        helper.assertTrue(!state.hasFact(PrincipiaResearch.SESHTA_NATRON.id()), "Reset revokes the natron fact");
        helper.assertTrue(!state.hasFact(SeshtaPapyrus.papyrusFact(PrincipiaResearch.SESHTA_NATRON).id()), "Reset revokes the papyrus fact");
        helper.assertTrue(state.isNodeUnlocked(node), "Reset keeps the entry open, it is still read");
        helper.assertTrue(state.currentStageIndex(node) == stageRequiring(SeshtaPapyrus.papyrusFact(PrincipiaResearch.SESHTA_NATRON).id()).stageIndex(),
                "Reset returns the entry to its papyrus stage");
        helper.succeed();
    }

    /**
     * Grants a fact the way the book does, see {@code SeshtaPapyrusGameTests}.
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

    public static void readingsResetClearsReadingsAndSeshtas(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Readings.add(player, Items.SAND);
        helper.assertTrue(Readings.isRead(player, Items.SAND), "The sand is read before the reset");
        Chain sand = Offerings.get(Items.SAND).orElseThrow().chain();
        helper.assertTrue(Readings.spend(player, sand), "The sand reading is spent before the reset");
        helper.assertTrue(Readings.isSpent(player, sand), "The sand reading is spent");
        ResearchStateManager.get().grantFact(player, PrincipiaResearch.SESHTA_NATRON.id());
        helper.assertTrue(ResearchServices.state().getStateFor(player).hasFact(PrincipiaResearch.SESHTA_NATRON.id()),
                "The fact is held before the reset");

        ReadingsCommands.resetFully(player);

        helper.assertTrue(!Readings.isRead(player, Items.SAND), "The readings reset clears the readings");
        helper.assertTrue(!Readings.isSpent(player, sand), "The readings reset clears the spent readings too");
        helper.assertTrue(!ResearchServices.state().getStateFor(player).hasFact(PrincipiaResearch.SESHTA_NATRON.id()),
                "The readings reset leaves no seshta fact");
        helper.succeed();
    }
}
