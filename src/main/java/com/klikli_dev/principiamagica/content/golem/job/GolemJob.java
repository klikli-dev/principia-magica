// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job;

import com.google.common.collect.ImmutableList;
import com.klikli_dev.principiamagica.content.golem.ai.JobBehaviours;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.GroupKind;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import net.minecraft.server.level.ServerLevel;
import com.mojang.datafixers.util.Pair;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

public interface GolemJob {

    String getDescriptionId();

    default Component getName() {
        return Component.translatable(this.getDescriptionId());
    }

    /**
     * Options this job declares. Shown in the golem GUI and stored per workplace.
     */
    default List<JobOption> options() {
        return List.of();
    }

    /**
     * The container roles a stylus click cycles through for this job, in click order. A link of another role is not used by the job, and
     * the next click moves it into this cycle, see {@link ContainerRole#cycleNext}.
     */
    default List<ContainerRole> linkRoles() {
        return ContainerRole.DEFAULT_CYCLE;
    }

    /**
     * Whether the job works in a zone of footprints. A job without one (storage) gets no default zone and never reports a missing zone.
     */
    default boolean hasZone() {
        return true;
    }

    /**
     * Whether the shared item logistics (deposit, restock, put away, stray pickup) run for this job. A job that replaces them with its own
     * behaviours (storage) returns false, and then only its {@link #createJobBehaviours()} run.
     */
    default boolean sharesLogistics() {
        return true;
    }

    /**
     * The kind of link group a golem of this job shares its container links in: its links are then read from and written to its shared storage,
     * when it is a member of one. Empty for the jobs that keep their own links, even when the golem is a member.
     */
    default Optional<GroupKind> groupKind() {
        return Optional.empty();
    }

    /**
     * What the Sap of the job's axiom does, see {@link SapEffect}.
     */
    default SapEffect sapEffect() {
        return SapEffect.DUPLICATE_DROPS;
    }

    /**
     * How far below the footprint's working level the job works, e.g. the soil under a crop.
     */
    int below();

    /**
     * How far above the footprint's working level the job works, e.g. crops and tall plants.
     */
    int above();

    /**
     * Tag the golem's main hand tool must match for the job to work. Empty if no tool is needed.
     */
    default Optional<TagKey<Item>> requiredTool() {
        return Optional.empty();
    }

    /**
     * Tag of the items the golem accepts as its tool. Broader than {@link #requiredTool()} for jobs where a tool is useful but not needed.
     */
    default Optional<TagKey<Item>> toolTag() {
        return this.requiredTool();
    }

    /**
     * @return true if the stack is a tool this job can use, see {@link #toolTag()}
     */
    default boolean isTool(ItemStack stack) {
        return this.toolTag().map(tag -> stack.is(tag)).orElse(false);
    }

    /**
     * How many of this item the golem keeps in its inventory. Items beyond this are deposited.
     * Items with a value above zero are also restocked from SUPPLY containers when lacking.
     */
    default int keepAmount(GolemEntity golem, ItemStack stack) {
        return 0;
    }

    /**
     * Whether the job has a target that a supply item would serve right now, e.g. a free spot to plant a seed on or a sapling to apply bone
     * meal to. The golem only restocks an item the job can use, so it does not fetch supplies it cannot place.
     */
    default boolean wantsSupply(ServerLevel level, GolemEntity golem, Workplace workplace, ItemStack template) {
        return true;
    }

    /**
     * A setup problem specific to the job, e.g. the storage job without any storage container. Empty if the job is set up.
     * Checked after the zone and tool checks.
     */
    default Optional<GolemStatus> setupProblem(ServerLevel level, GolemEntity golem) {
        return Optional.empty();
    }

    WorkTargetFinder targetFinder();

    /**
     * Job-specific behaviours, which run at the job priority after the shared deposit/restock behaviours.
     */
    List<BehaviorControl<? super GolemEntity>> createJobBehaviours();

    default ImmutableList<Pair<Integer, BehaviorControl<? super GolemEntity>>> createWorkBehaviours() {
        return JobBehaviours.compose(this);
    }
}
