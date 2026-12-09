// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.seshta;

import com.klikli_dev.modonomicon.bookstate.BookVisualStateManager;
import com.klikli_dev.modonomicon.research.ResearchServices;
import com.klikli_dev.modonomicon.research.action.ResearchAction;
import com.klikli_dev.modonomicon.research.action.ResearchActions;
import com.klikli_dev.modonomicon.research.data.ResearchData;
import com.klikli_dev.modonomicon.research.data.ResearchDataManager;
import com.klikli_dev.modonomicon.research.data.ResearchNodeDefinition;
import com.klikli_dev.modonomicon.research.effect.GiveItemEffect;
import com.klikli_dev.modonomicon.research.effect.ResearchEffect;
import com.klikli_dev.modonomicon.research.state.PlayerResearchState;
import com.klikli_dev.modonomicon.research.state.ResearchStateManager;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Reads a solved seshta papyrus, and takes the grant back for debugging. The seshta's fact is granted to the player, which unlocks the book
 * entry that requires it.
 * <p>
 * The fact is granted directly, not through a research hook. A hook per seshta would have to be written in code, so a new seshta in the
 * datapack would need a code change too. The fact in the seshta data is the single source of the grant.
 */
public final class SeshtaProgression {

    private SeshtaProgression() {
    }

    /**
     * What reading a papyrus did, so the player always learns the outcome, see {@link SeshtaPapyrusItem}.
     */
    public enum ReadResult {
        /**
         * The seshta's fact was granted now.
         */
        GRANTED,
        /**
         * The fact was granted by an earlier read. Nothing changed.
         */
        ALREADY_KNOWN,
        /**
         * The papyrus has open gaps. Nothing is granted.
         */
        NOT_SOLVED,
        /**
         * The papyrus names a seshta that does not exist in this world. Nothing is granted.
         */
        UNKNOWN_SESHTA
    }

    /**
     * Grants the fact of the solved seshta of the papyrus, and syncs the research state to the player. The fact is checked before it is
     * granted, so an earlier read is reported as {@link ReadResult#ALREADY_KNOWN}, not as a silent no-op.
     *
     * @return what the read did.
     */
    public static ReadResult read(ServerPlayer player, SeshtaPapyrusData data) {
        if (!data.solved()) {
            return ReadResult.NOT_SOLVED;
        }
        Optional<Holder.Reference<Seshta>> seshta = player.level().registryAccess()
                .lookupOrThrow(PrincipiaMagicaRegistries.Keys.SESHTA)
                .get(ResourceKey.create(PrincipiaMagicaRegistries.Keys.SESHTA, data.seshta()));
        if (seshta.isEmpty()) {
            return ReadResult.UNKNOWN_SESHTA;
        }
        Identifier fact = seshta.get().value().fact();
        ReadResult result = ResearchServices.state().getStateFor(player).hasFact(fact) ? ReadResult.ALREADY_KNOWN : ReadResult.GRANTED;
        if (result == ReadResult.GRANTED) {
            ResearchServices.hooks().applyStateChange(player, () -> ResearchStateManager.get().grantFact(player, fact));
        }
        ResearchStateManager.get().syncFor(player);
        BookVisualStateManager.get().syncFor(player);
        return result;
    }

    /**
     * Takes the fact back and locks what it unlocked, for debugging: the nodes that require the fact, and the nodes that depend on those
     * through a stage. Their stage progress starts over. The lock is a research state change, so a node whose entry is still read unlocks
     * again at its first stage, and the nodes that stay gated remain closed. Then the research state is synced.
     *
     * @return true if the fact was held and is now revoked.
     */
    public static boolean revoke(ServerPlayer player, Identifier fact) {
        ResearchStateManager manager = ResearchStateManager.get();
        PlayerResearchState state = manager.getStateFor(player);
        ResearchData data = ResearchDataManager.get().data();
        boolean revoked = manager.revokeFact(player, fact);

        Set<Identifier> locked = new HashSet<>();
        for (ResearchData.NodeRule rule : data.nodeRules()) {
            if (rule.requiredFactIds().contains(fact)) {
                locked.add(rule.nodeId());
            }
        }
        for (ResearchData.NodeStageRule rule : data.nodeStageRules()) {
            if (rule.requiredFactIds().contains(fact)) {
                locked.add(rule.nodeId());
            }
        }
        boolean grew = true;
        while (grew) {
            grew = false;
            for (ResearchData.NodeRule rule : data.nodeRules()) {
                if (!locked.contains(rule.nodeId()) && dependsOn(rule, locked)) {
                    locked.add(rule.nodeId());
                    grew = true;
                }
            }
        }

        ResearchServices.hooks().applyStateChange(player, () -> {
            for (Identifier node : locked) {
                state.lockNode(node);
                state.setNodeStageIndex(node, 0);
            }
            return true;
        });
        manager.saveData.setDirty();
        manager.syncFor(player);
        BookVisualStateManager.get().syncFor(player);
        return revoked;
    }

    /**
     * Lets the book sell the seshta's papyrus again. The papyrus fact is taken back, and the stage that completes on it becomes the current stage
     * again, so the player is back at the papyrus stage and can buy another papyrus. The research state is re-evaluated, so the entry it is read
     * from is open at that stage.
     * <p>
     * Call this before {@link #revoke} of the seshta's fact: the papyrus stage is rewound while the seshta's fact is still held, so no stage
     * completes on the way.
     */
    public static void resetPapyrusStages(ServerPlayer player, Identifier seshta) {
        ResearchStateManager manager = ResearchStateManager.get();
        PlayerResearchState state = manager.getStateFor(player);
        ResearchServices.hooks().applyStateChange(player, () -> {
            for (ResearchData.NodeStageRule rule : ResearchDataManager.get().data().stageRulesByLocation().values()) {
                if (!givesPapyrus(rule, seshta)) {
                    continue;
                }
                for (Identifier fact : rule.requiredFactIds()) {
                    manager.revokeFact(player, fact);
                }
                // The node's stage index is 1-based, the stage rule's index is 0-based, see PlayerResearchState.
                state.setNodeStageIndex(rule.nodeId(), rule.stageIndex() + 1);
            }
            return true;
        });
        manager.saveData.setDirty();
        manager.syncFor(player);
        BookVisualStateManager.get().syncFor(player);
    }

    /**
     * @return true if the stage completes on a fact whose action gives a papyrus of the seshta, see {@link SeshtaPapyrus}.
     */
    public static boolean givesPapyrus(ResearchData.NodeStageRule rule, Identifier seshta) {
        for (Identifier fact : rule.requiredFactIds()) {
            Optional<ResearchAction> action = ResearchActions.actionFor(fact);
            if (action.isPresent() && effectsGivePapyrus(action.get().effects(), seshta)) {
                return true;
            }
        }
        return false;
    }

    private static boolean effectsGivePapyrus(List<ResearchEffect> effects, Identifier seshta) {
        for (ResearchEffect effect : effects) {
            if (effect instanceof GiveItemEffect give) {
                for (Map.Entry<DataComponentType<?>, Optional<?>> entry : give.stack().components().entrySet()) {
                    if (entry.getKey() == DataComponentRegistry.UNBOUND_SESHTA.get() && entry.getValue().filter(seshta::equals).isPresent()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean dependsOn(ResearchData.NodeRule rule, Set<Identifier> nodes) {
        for (ResearchNodeDefinition.StageDependency dependency : rule.requiredStageDependencies()) {
            if (nodes.contains(dependency.nodeId())) {
                return true;
            }
        }
        return false;
    }
}
