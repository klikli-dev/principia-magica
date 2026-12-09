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
import com.klikli_dev.principiamagica.content.research.seshta.Seshta;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaCommands;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaGaps;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusData;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusItem;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaProgression;
import com.klikli_dev.principiamagica.datagen.seshta.SeshtaPapyrus;
import com.klikli_dev.principiamagica.datagen.seshta.PrincipiaSeshta;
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
 * The seshta papyruses: the book's first stage of a seshta sells a papyrus for a sugar cane, and solving the seshta completes the stage after it.
 * A papyrus binds to the first player who uses it.
 */
public final class SeshtaPapyrusGameTests {

    private static final Identifier NATRON_ID = PrincipiaSeshta.NATRON.identifier();
    private static final Identifier PAPYRUS_FACT_ID = SeshtaPapyrus.papyrusFact(PrincipiaResearch.SESHTA_NATRON).id();
    private static final Identifier SESHTA_FACT_ID = PrincipiaResearch.SESHTA_NATRON.id();

    private SeshtaPapyrusGameTests() {
    }

    /**
     * Before the entry is read its node is closed, so the papyrus cannot be bought, and no sugar cane is taken. Once the entry is read the papyrus
     * is available.
     */
    public static void papyrusNeedsTheEntryRead(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        giveSugarCanes(player, 1);
        helper.assertTrue(buyPapyrus(helper, player) == ResearchActions.Result.INVALID, "Before the entry is read the papyrus is not available");
        helper.assertTrue(sugarCanes(player) == 1, "A refused papyrus takes no sugar cane");
        helper.assertTrue(papyrusesHeld(player) == 0, "A refused papyrus gives no papyrus");

        readEntry(helper, player);
        helper.assertTrue(buyPapyrus(helper, player) == ResearchActions.Result.PERFORMED, "After the entry is read the papyrus is available");
        helper.succeed();
    }

    /**
     * A papyrus costs one sugar cane and gives one unbound papyrus of the natron seshta. Buying it grants the papyrus fact, which completes the papyrus
     * stage.
     */
    public static void papyrusCostsOneSugarCaneAndGivesOneUnboundPapyrus(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        readEntry(helper, player);
        giveSugarCanes(player, 1);

        helper.assertTrue(buyPapyrus(helper, player) == ResearchActions.Result.PERFORMED, "The papyrus is bought with a sugar cane");
        helper.assertTrue(sugarCanes(player) == 0, "The papyrus costs one sugar cane, got " + sugarCanes(player) + " left");
        helper.assertTrue(papyrusesHeld(player) == 1, "The papyrus gives one papyrus, got " + papyrusesHeld(player));
        helper.assertTrue(unboundPapyruses(player) == 1, "The papyrus is an unbound natron papyrus, got " + unboundPapyruses(player));
        helper.assertTrue(SeshtaPapyrusItem.data(heldPapyruses(player).getFirst()).isEmpty(), "A bought papyrus has no gaps until it is bound");

        var state = ResearchStateManager.get().getStateFor(player);
        ResearchData.NodeStageRule papyrusStage = papyrusStage(helper);
        helper.assertTrue(state.hasFact(PAPYRUS_FACT_ID), "Buying the papyrus grants the papyrus fact");
        helper.assertTrue(state.isStageCompleted(papyrusStage.nodeId(), papyrusStage.stageIndex()), "Buying the papyrus completes the papyrus stage");
        helper.succeed();
    }

    /**
     * A papyrus needs a sugar cane: without one it is unaffordable, and another item does not pay for it.
     */
    public static void papyrusFailsWithoutSugarCane(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        readEntry(helper, player);
        helper.assertTrue(buyPapyrus(helper, player) == ResearchActions.Result.UNAFFORDABLE, "A papyrus without a sugar cane is unaffordable");

        player.getInventory().add(new ItemStack(Items.SAND, 4));
        helper.assertTrue(buyPapyrus(helper, player) == ResearchActions.Result.UNAFFORDABLE, "Sand does not pay for a papyrus");
        helper.assertTrue(papyrusesHeld(player) == 0, "A refused papyrus gives no papyrus, got " + papyrusesHeld(player));
        helper.assertTrue(!ResearchStateManager.get().getStateFor(player).hasFact(PAPYRUS_FACT_ID), "A refused papyrus does not grant the papyrus fact");
        helper.succeed();
    }

    /**
     * The papyrus repeats for every sugar cane: three sugar canes make three papyruses, and a fourth papyrus without a sugar cane is refused.
     */
    public static void papyrusIsRepeatableForEverySugarCane(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        readEntry(helper, player);
        giveSugarCanes(player, 3);

        for (int i = 0; i < 3; i++) {
            helper.assertTrue(buyPapyrus(helper, player) == ResearchActions.Result.PERFORMED, "Papyrus " + (i + 1) + " is bought");
        }
        helper.assertTrue(sugarCanes(player) == 0, "Three papyruses cost three sugar canes, got " + sugarCanes(player) + " left");
        helper.assertTrue(papyrusesHeld(player) == 3, "Three papyruses are held, got " + papyrusesHeld(player));
        helper.assertTrue(unboundPapyruses(player) == 3, "All three papyruses are unbound, got " + unboundPapyruses(player));
        helper.assertTrue(buyPapyrus(helper, player) == ResearchActions.Result.UNAFFORDABLE, "A papyrus without a sugar cane is unaffordable");
        helper.assertTrue(papyrusesHeld(player) == 3, "A refused papyrus gives no papyrus");
        helper.succeed();
    }

    /**
     * A papyrus does not solve the seshta: the seshta stage stays the current stage, and the seshta's fact is not granted, so the natron pages
     * stay closed.
     */
    public static void papyrusDoesNotSolveTheSeshta(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        readEntry(helper, player);
        giveSugarCanes(player, 1);
        helper.assertTrue(buyPapyrus(helper, player) == ResearchActions.Result.PERFORMED, "The papyrus is bought");

        var state = ResearchStateManager.get().getStateFor(player);
        ResearchData.NodeStageRule seshtaStage = stageRequiring(helper, SESHTA_FACT_ID);
        helper.assertTrue(!state.hasFact(SESHTA_FACT_ID), "A papyrus does not grant the seshta's fact");
        helper.assertTrue(state.currentStageIndex(seshtaStage.nodeId()) == seshtaStage.stageIndex(), "The seshta stage is the current stage");
        helper.assertTrue(!state.isStageCompleted(seshtaStage.nodeId(), seshtaStage.stageIndex()), "The seshta stage is not complete");
        helper.succeed();
    }

    /**
     * Solving the papyrus and reading it grants the seshta's fact, which completes the seshta stage.
     */
    public static void solvingCompletesTheSeshtaStage(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        readEntry(helper, player);
        giveSugarCanes(player, 1);
        helper.assertTrue(buyPapyrus(helper, player) == ResearchActions.Result.PERFORMED, "The papyrus is bought");

        helper.assertTrue(SeshtaProgression.read(player, solvedPapyrus(helper)) == SeshtaProgression.ReadResult.GRANTED, "The solved papyrus is read");
        var state = ResearchStateManager.get().getStateFor(player);
        ResearchData.NodeStageRule seshtaStage = stageRequiring(helper, SESHTA_FACT_ID);
        helper.assertTrue(state.hasFact(SESHTA_FACT_ID), "Reading the solved papyrus grants the seshta's fact");
        helper.assertTrue(state.isStageCompleted(seshtaStage.nodeId(), seshtaStage.stageIndex()), "Solving the seshta completes the seshta stage");
        helper.succeed();
    }

    /**
     * A reset takes the seshta's fact and the papyrus fact back. The entry stays open, the player is back at the papyrus stage, and a papyrus can be
     * bought again.
     */
    public static void resetReturnsToThePapyrusStage(GameTestHelper helper) {
        ServerPlayer player = payingPlayer(helper);
        readEntry(helper, player);
        giveSugarCanes(player, 2);
        helper.assertTrue(buyPapyrus(helper, player) == ResearchActions.Result.PERFORMED, "The papyrus is bought before the reset");
        helper.assertTrue(SeshtaProgression.read(player, solvedPapyrus(helper)) == SeshtaProgression.ReadResult.GRANTED, "The solved papyrus is read");

        SeshtaCommands.resetSeshta(player, NATRON_ID, SESHTA_FACT_ID);
        var state = ResearchStateManager.get().getStateFor(player);
        ResearchData.NodeStageRule papyrusStage = papyrusStage(helper);
        helper.assertTrue(!state.hasFact(SESHTA_FACT_ID), "The reset takes the seshta's fact back");
        helper.assertTrue(!state.hasFact(PAPYRUS_FACT_ID), "The reset takes the papyrus fact back");
        helper.assertTrue(state.isNodeUnlocked(papyrusStage.nodeId()), "The entry stays open after the reset");
        helper.assertTrue(state.currentStageIndex(papyrusStage.nodeId()) == papyrusStage.stageIndex(), "The reset returns to the papyrus stage");
        helper.assertTrue(!state.isStageCompleted(papyrusStage.nodeId(), papyrusStage.stageIndex()), "The papyrus stage is not complete after the reset");

        helper.assertTrue(buyPapyrus(helper, player) == ResearchActions.Result.PERFORMED, "After the reset a papyrus can be bought again");
        helper.assertTrue(sugarCanes(player) == 0, "The papyrus after the reset costs a sugar cane, got " + sugarCanes(player) + " left");
        helper.assertTrue(papyrusesHeld(player) == 2, "The papyrus before and after the reset are held, got " + papyrusesHeld(player));
        helper.succeed();
    }

    /**
     * Using an unbound papyrus in hand binds it to the player: its seed and its gaps are the player's, and the papyrus is no longer unbound.
     */
    public static void unboundPapyrusBindsOnFirstUse(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        ItemStack papyrus = SeshtaPapyrusItem.unboundTemplate(NATRON_ID).create();
        player.setItemInHand(InteractionHand.MAIN_HAND, papyrus);

        helper.assertTrue(ItemRegistry.SESHTA_PAPYRUS.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND) != InteractionResult.PASS,
                "Using an unbound papyrus is not a pass");
        ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
        Optional<SeshtaPapyrusData> data = SeshtaPapyrusItem.data(held);
        helper.assertTrue(data.isPresent(), "Using the papyrus binds it");
        helper.assertTrue(data.get().seshta().equals(NATRON_ID), "The bound papyrus is for the natron seshta");
        helper.assertTrue(data.get().seed() == SeshtaGaps.seedFor(player.getUUID(), NATRON_ID), "The bound papyrus has the player's seed");
        helper.assertTrue(data.get().gaps().size() == 5, "The bound papyrus has the natron seshta's five gaps, got " + data.get().gaps().size());
        helper.assertTrue(SeshtaPapyrusItem.unboundSeshta(held).isEmpty(), "A bound papyrus is no longer unbound");
        helper.succeed();
    }

    /**
     * A bound papyrus keeps its seed when it is bound again, and an unbound papyrus of a seshta this world does not know stays unbound.
     */
    public static void bindIsOnceAndNeedsAKnownSeshta(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        ItemStack papyrus = SeshtaPapyrusItem.unboundTemplate(NATRON_ID).create();
        helper.assertTrue(SeshtaPapyrusItem.bind(papyrus, player), "The first bind binds the papyrus");
        SeshtaPapyrusData bound = SeshtaPapyrusItem.data(papyrus).orElseThrow();
        helper.assertTrue(!SeshtaPapyrusItem.bind(papyrus, player), "A bound papyrus is not bound again");
        helper.assertTrue(SeshtaPapyrusItem.data(papyrus).orElseThrow().equals(bound), "A second bind changes nothing");

        ItemStack unknown = SeshtaPapyrusItem.unboundTemplate(PrincipiaMagica.loc("no_such_seshta")).create();
        helper.assertTrue(!SeshtaPapyrusItem.bind(unknown, player), "An unknown seshta does not bind");
        helper.assertTrue(SeshtaPapyrusItem.unboundSeshta(unknown).isPresent(), "An unknown seshta stays unbound");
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
        Identifier node = papyrusStage(helper).nodeId();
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
     * @return the stage of the research data that completes on the papyrus fact.
     */
    private static ResearchData.NodeStageRule papyrusStage(GameTestHelper helper) {
        return stageRequiring(helper, PAPYRUS_FACT_ID);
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
     * Buys a papyrus the way the player does: performs the papyrus's action on the papyrus fact.
     */
    private static ResearchActions.Result buyPapyrus(GameTestHelper helper, ServerPlayer player) {
        return ResearchActions.perform(player, papyrusStage(helper).nodeId(), PAPYRUS_FACT_ID);
    }

    /**
     * @return the natron seshta, solved: every gap filled with the seshta's own principle.
     */
    private static SeshtaPapyrusData solvedPapyrus(GameTestHelper helper) {
        Seshta seshta = helper.getLevel().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.SESHTA)
                .get(PrincipiaSeshta.NATRON).orElseThrow().value();
        SeshtaPapyrusData solved = SeshtaPapyrusData.fresh(NATRON_ID, 7L, SeshtaGaps.positions(seshta, 7L));
        for (int gap : solved.unfilledPositions()) {
            solved = solved.withFilled(gap, seshta.principles().get(gap));
        }
        return solved;
    }

    private static List<ItemStack> heldPapyruses(ServerPlayer player) {
        List<ItemStack> papyruses = new ArrayList<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.getItem() instanceof SeshtaPapyrusItem) {
                papyruses.add(stack);
            }
        }
        return papyruses;
    }

    private static int papyrusesHeld(ServerPlayer player) {
        return heldPapyruses(player).size();
    }

    private static int unboundPapyruses(ServerPlayer player) {
        return (int) heldPapyruses(player).stream().filter(papyrus -> SeshtaPapyrusItem.unboundSeshta(papyrus).equals(Optional.of(NATRON_ID))).count();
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

    private static void giveSugarCanes(ServerPlayer player, int count) {
        player.getInventory().add(new ItemStack(Items.SUGAR_CANE, count));
    }

    private static int sugarCanes(ServerPlayer player) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(Items.SUGAR_CANE)) {
                count += stack.getCount();
            }
        }
        return count;
    }
}
