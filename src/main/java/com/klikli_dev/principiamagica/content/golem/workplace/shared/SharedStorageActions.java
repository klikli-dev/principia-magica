// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workplace.shared;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Sharing storage between golems with the stylus. A sneak-click on a golem while another one is selected makes it a member of the selected
 * golem's shared storage, or disconnects it when it already is a member of that storage. There is no leader: each member is equal, and a
 * member that dies, is picked up or is removed leaves the others untouched.
 */
public final class SharedStorageActions {

    private SharedStorageActions() {
    }

    /**
     * Joins the target to the selected golem's storage, or disconnects the target if both already share one.
     *
     * @return the result for the stylus click: success if the click changed the sharing, a failure with the reason shown otherwise
     */
    public static InteractionResult toggle(ServerPlayer player, GolemEntity selected, GolemEntity target) {
        if (!player.getUUID().equals(selected.getOwnerUUID())) {
            return refuse(player, target, "message.principiamagica.stylus.not_owner");
        }

        if (selected.sharedStorage().isPresent() && selected.sharedStorage().equals(target.sharedStorage())) {
            target.leaveSharedStorage();
            feedback(player, selected, target, SoundRegistry.STYLUS_DESELECT.get(), "message.principiamagica.stylus.shared_left");
            return InteractionResult.SUCCESS;
        }

        if (!selected.level().dimension().equals(target.level().dimension())) {
            return refuse(player, target, "message.principiamagica.stylus.shared_other_dimension");
        }

        if (!selected.linksActive() || !target.linksActive()) {
            return refuse(player, target, "message.principiamagica.stylus.links_other_dimension");
        }

        if (!selected.usesSharedLinks() || !target.usesSharedLinks()) {
            return refuse(player, target, "message.principiamagica.stylus.shared_not_storage");
        }

        if (!selected.groupKind().equals(target.groupKind())) {
            return refuse(player, target, "message.principiamagica.stylus.shared_other_kind");
        }

        // A board's workshop keeps its board: two groups that each have one never merge, and a group without one joins the board's
        if (selected.level() instanceof ServerLevel level) {
            boolean selectedHasBoard = WorkshopBoards.boardWorkshopOf(level, selected).isPresent();
            boolean targetHasBoard = WorkshopBoards.boardWorkshopOf(level, target).isPresent();
            if (selectedHasBoard && targetHasBoard) {
                return refuse(player, target, "message.principiamagica.workshop.two_boards");
            }
            if (targetHasBoard) {
                join(player, target, selected);
                return InteractionResult.SUCCESS;
            }
        }

        join(player, selected, target);
        return InteractionResult.SUCCESS;
    }

    /**
     * Joins the target to the storage of the selected golem. A selected golem without a storage starts one from its links.
     */
    private static void join(ServerPlayer player, GolemEntity selected, GolemEntity target) {
        ServerLevel level = (ServerLevel) selected.level();
        SharedStorages data = SharedStorages.of(level);
        UUID storage = selected.sharedStorage().orElseGet(UUID::randomUUID);

        if (!data.contains(storage)) {
            data.create(storage, level.dimension(), selected.resolvedWorkplace(level).orElse(Workplace.EMPTY).links(), selected.getUUID());
        }

        // A target in another storage leaves it first, and keeps the links that storage had as its own
        target.leaveSharedStorage();
        List<ContainerLink> storageLinks = data.links(storage).orElse(List.of());
        List<ContainerLink> merged = merge(storageLinks, target.resolvedWorkplace(level).orElse(Workplace.EMPTY).links());

        data.setLinks(storage, merged);
        selected.attachSharedStorage(storage, merged);
        target.attachSharedStorage(storage, merged);

        feedback(player, selected, target, SoundRegistry.STYLUS_SELECT.get(), "message.principiamagica.stylus.shared_joined");
    }

    /**
     * The links of the winning list, then the links of the other list whose container is not already linked. A container is one position, so
     * when both lists link it, the winning list's link stays, which keeps its mode.
     */
    public static List<ContainerLink> merge(List<ContainerLink> winning, List<ContainerLink> other) {
        List<ContainerLink> merged = new ArrayList<>(winning);
        Set<BlockPos> linked = new HashSet<>();
        winning.forEach(link -> linked.add(link.pos()));
        for (ContainerLink link : other) {
            if (linked.add(link.pos())) {
                merged.add(link);
            }
        }
        return List.copyOf(merged);
    }

    private static InteractionResult refuse(ServerPlayer player, GolemEntity golem, String message) {
        golem.level().playSound(null, golem.blockPosition(), SoundRegistry.STYLUS_FAIL.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        player.sendOverlayMessage(Component.translatable(message));
        return InteractionResult.FAIL;
    }

    private static void feedback(ServerPlayer player, GolemEntity selected, GolemEntity target, SoundEvent sound, String message) {
        target.level().playSound(null, target.blockPosition(), sound, SoundSource.PLAYERS, 1.0F, 1.0F);
        player.sendOverlayMessage(Component.translatable(message));
        StylusItem.syncWorkplace(player, selected);
        StylusItem.syncWorkplace(player, target);
    }
}
