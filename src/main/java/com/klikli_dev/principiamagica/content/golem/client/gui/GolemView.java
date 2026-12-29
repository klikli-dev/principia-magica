// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.client.gui;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemMode;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.job.GolemJob;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingChecklist;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MissingItem;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A snapshot of the golem state the golem GUI shows. The screen rebuilds it every tick; pages and tabs read it on demand.
 *
 * @param golemId the entity id of the golem
 * @param golem the golem entity on the client, or null if it is not loaded
 * @param workplaceKnown whether the server has sent the workplace for this golem. Detail pages only pop
 *                       because data is missing if this is true, so the empty placeholder is never mistaken for data
 * @param workplace the workplace, or {@link Workplace#EMPTY} if not known yet
 * @param mode the current mode
 * @param job the job's axiom, if an axiom is inserted
 * @param status the current status of the golem
 * @param sharedStorage the shared storage of the golem, if it is a member
 * @param sharedMembers the ids of all members of the shared storage, including the golem. Empty if the golem is not a member
 * @param missing       one example item of the ingredient the golem is short of, empty otherwise. Named by the missing-ingredient status
 * @param missingAmount how many more of {@code missing} the next craft needs, or 0 if unknown
 * @param missingItems  all ingredients the next craft is short of, with exact missing amounts
 * @param crafting      the result of the golem's tablet, empty without one. Named by the missing-ingredient status
 * @param inWorkshop    whether the golem belongs to an order board workshop
 * @param checklist     the crafting golem's setup checklist, or empty for non-crafting golems
 */
public record GolemView(
        int golemId,
        @Nullable GolemEntity golem,
        boolean workplaceKnown,
        Workplace workplace,
        GolemMode mode,
        Optional<Holder<GolemJob>> job,
        GolemStatus status,
        Optional<UUID> sharedStorage,
        List<UUID> sharedMembers,
        ItemStack missing,
        int missingAmount,
        List<MissingItem> missingItems,
        ItemStack crafting,
        boolean inWorkshop,
        Optional<CraftingChecklist> checklist
) {
}
