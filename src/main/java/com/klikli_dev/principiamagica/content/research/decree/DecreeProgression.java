// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.decree;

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
 * Reads a solved decree note, and takes the grant back for debugging. The decree's fact is granted to the player, which unlocks the book
 * entry that requires it.
 * <p>
 * The fact is granted directly, not through a research hook. A hook per decree would have to be written in code, so a new decree in the
 * datapack would need a code change too. The fact in the decree data is the single source of the grant.
 */
public final class DecreeProgression {

    private DecreeProgression() {
    }

    /**
     * What reading a note did, so the player always learns the outcome, see {@link DecreeNoteItem}.
     */
    public enum ReadResult {
        /**
         * The decree's fact was granted now.
         */
        GRANTED,
        /**
         * The fact was granted by an earlier read. Nothing changed.
         */
        ALREADY_KNOWN,
        /**
         * The note has open gaps. Nothing is granted.
         */
        NOT_SOLVED,
        /**
         * The note names a decree that does not exist in this world. Nothing is granted.
         */
        UNKNOWN_DECREE
    }

    /**
     * Grants the fact of the solved decree of the note, and syncs the research state to the player. The fact is checked before it is
     * granted, so an earlier read is reported as {@link ReadResult#ALREADY_KNOWN}, not as a silent no-op.
     *
     * @return what the read did.
     */
    public static ReadResult read(ServerPlayer player, DecreeNoteData data) {
        if (!data.solved()) {
            return ReadResult.NOT_SOLVED;
        }
        Optional<Holder.Reference<Decree>> decree = player.level().registryAccess()
                .lookupOrThrow(PrincipiaMagicaRegistries.Keys.DECREE)
                .get(ResourceKey.create(PrincipiaMagicaRegistries.Keys.DECREE, data.decree()));
        if (decree.isEmpty()) {
            return ReadResult.UNKNOWN_DECREE;
        }
        Identifier fact = decree.get().value().fact();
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
     * Lets the book sell the decree's note again. The note fact is taken back, and the stage that completes on it becomes the current stage
     * again, so the player is back at the note stage and can buy another note. The research state is re-evaluated, so the entry it is read
     * from is open at that stage.
     * <p>
     * Call this before {@link #revoke} of the decree's fact: the note stage is rewound while the decree's fact is still held, so no stage
     * completes on the way.
     */
    public static void resetNoteStages(ServerPlayer player, Identifier decree) {
        ResearchStateManager manager = ResearchStateManager.get();
        PlayerResearchState state = manager.getStateFor(player);
        ResearchServices.hooks().applyStateChange(player, () -> {
            for (ResearchData.NodeStageRule rule : ResearchDataManager.get().data().stageRulesByLocation().values()) {
                if (!givesNote(rule, decree)) {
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
     * @return true if the stage completes on a fact whose action gives a note of the decree, see {@link DecreeNotes}.
     */
    public static boolean givesNote(ResearchData.NodeStageRule rule, Identifier decree) {
        for (Identifier fact : rule.requiredFactIds()) {
            Optional<ResearchAction> action = ResearchActions.actionFor(fact);
            if (action.isPresent() && effectsGiveNote(action.get().effects(), decree)) {
                return true;
            }
        }
        return false;
    }

    private static boolean effectsGiveNote(List<ResearchEffect> effects, Identifier decree) {
        for (ResearchEffect effect : effects) {
            if (effect instanceof GiveItemEffect give) {
                for (Map.Entry<DataComponentType<?>, Optional<?>> entry : give.stack().components().entrySet()) {
                    if (entry.getKey() == DataComponentRegistry.UNBOUND_DECREE.get() && entry.getValue().filter(decree::equals).isPresent()) {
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
