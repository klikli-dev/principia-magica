// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.Plurals;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.GolemJob;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.PendingGlyph;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkFootprint;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * A stylus click on a block for the golem selected on the stylus. What it does depends on the block and on sneaking:
 * <ul>
 *     <li>container or linked position, plain: cycles the container link (supply, deposit, both, removed)</li>
 *     <li>container or linked position, sneaking: removes the container link. A linked position whose block is gone counts, so stale links can be removed</li>
 *     <li>other block, sneaking: erases the footprint at the block</li>
 *     <li>other block, plain: sets or finishes the pending work-area corner</li>
 * </ul>
 */
final class StylusBlockInteraction {

    private StylusBlockInteraction() {
    }

    static void interact(ServerLevel level, ServerPlayer player, ItemStack stack, GolemEntity golem, BlockPos pos, Direction face) {
        PendingGlyph pending = stack.get(DataComponentRegistry.STYLUS_PENDING_GLYPH.get());
        boolean hasPending = pending != null && pending.pos().dimension().equals(level.dimension());
        Workplace workplace = golem.getWorkplace(level).orElse(Workplace.EMPTY);
        // A linked position is a container even if its block is gone, so the link can still be cycled or removed
        boolean linked = workplace.links().stream().anyMatch(link -> link.pos().equals(pos));
        boolean container = linked || ContainerAccess.hasItemCapability(level, pos);
        boolean sneaking = player.isShiftKeyDown();

        switch (StylusClick.blockOutcome(hasPending, sneaking, container)) {
            case PLACE_CORNER -> placeCorner(level, player, stack, golem, workplace, pos, face);
            case REMOVE_LINK -> removeLink(level, player, golem, workplace, pos);
            case CYCLE_LINK -> cycleLink(level, player, golem, workplace, pos, face);
            case ERASE_FOOTPRINT -> eraseFootprint(level, player, golem, workplace, pos);
        }

        StylusItem.syncWorkplace(player, golem);
    }

    /**
     * A sneaking click is the golem's, not a machine gesture, if the golem links the position or has a footprint there: those are erased
     * or unlinked by the sneaking click as before.
     *
     * @return whether the golem claims the position
     */
    static boolean claims(ServerLevel level, GolemEntity golem, BlockPos pos) {
        Workplace workplace = golem.getWorkplace(level).orElse(Workplace.EMPTY);
        if (workplace.links().stream().anyMatch(link -> link.pos().equals(pos))) {
            return true;
        }
        int below = golem.getJob().map(GolemJob::below).orElse(WorkFootprint.DEFAULT_BELOW);
        int above = golem.getJob().map(GolemJob::above).orElse(WorkFootprint.DEFAULT_ABOVE);
        return StylusActions.removeFootprintAt(workplace, level.dimension(), pos, below, above).isPresent();
    }

    /**
     * Acts on a container the player targeted, e.g. a container in the air or a block the client resolved. Exactly the click on that
     * position: plain cycles the container link, sneaking removes it. Positions that are neither a container nor linked are refused, as
     * the click would place a corner or erase a footprint instead. The caller has validated the golem, the stylus and the reach.
     *
     * @return whether the click acted on a container
     */
    static boolean targetLink(ServerLevel level, ServerPlayer player, GolemEntity golem, BlockPos pos, Direction face, boolean remove) {
        Workplace workplace = golem.getWorkplace(level).orElse(Workplace.EMPTY);
        boolean linked = workplace.links().stream().anyMatch(link -> link.pos().equals(pos));
        boolean container = linked || ContainerAccess.hasItemCapability(level, pos);
        StylusClick.Outcome outcome = StylusClick.blockOutcome(false, remove, container);
        if (outcome == StylusClick.Outcome.REMOVE_LINK) {
            removeLink(level, player, golem, workplace, pos);
        } else if (outcome == StylusClick.Outcome.CYCLE_LINK) {
            cycleLink(level, player, golem, workplace, pos, face);
        } else {
            return false;
        }

        StylusItem.syncWorkplace(player, golem);
        return true;
    }

    private static void eraseFootprint(ServerLevel level, ServerPlayer player, GolemEntity golem, Workplace workplace, BlockPos pos) {
        int below = golem.getJob().map(GolemJob::below).orElse(WorkFootprint.DEFAULT_BELOW);
        int above = golem.getJob().map(GolemJob::above).orElse(WorkFootprint.DEFAULT_ABOVE);
        Optional<Workplace> updated = StylusActions.removeFootprintAt(workplace, level.dimension(), pos, below, above);
        if (updated.isPresent()) {
            StylusItem.applyWorkplaceEdit(player, golem, updated.get());
            level.playSound(null, pos, SoundRegistry.STYLUS_ERASE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.footprint_erased"));
        } else {
            level.playSound(null, pos, SoundRegistry.STYLUS_FAIL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.nothing_to_remove"));
        }
    }

    private static void removeLink(ServerLevel level, ServerPlayer player, GolemEntity golem, Workplace workplace, BlockPos pos) {
        Optional<Workplace> updated = StylusActions.removeLink(workplace, pos);
        if (updated.isPresent()) {
            golem.updateWorkplace(current -> updated.get());
            golem.getBrain().eraseMemory(MemoryModuleTypeRegistry.RESTOCK_COOLDOWN.value());
            golem.getBrain().eraseMemory(MemoryModuleTypeRegistry.UNREACHABLE_TARGETS.value());
            level.playSound(null, pos, SoundRegistry.STYLUS_UNLINK.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.link_removed"));
        } else {
            level.playSound(null, pos, SoundRegistry.STYLUS_FAIL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.nothing_to_remove"));
        }
    }

    /**
     * Setting a new link drops the links whose container is gone. Stale positions in unloaded chunks are kept, as they cannot be checked.
     */
    private static void cycleLink(ServerLevel level, ServerPlayer player, GolemEntity golem, Workplace workplace, BlockPos pos, @Nullable Direction face) {
        boolean isNewLink = workplace.links().stream().noneMatch(link -> link.pos().equals(pos));
        // A new link queries the clicked face if it exposes the item handler, otherwise another face that does.
        // Existing links keep the side they were linked with, so they need no face.
        Direction side = isNewLink ? ContainerAccess.usableSide(level, pos, face) : null;
        if (isNewLink && side == null) {
            level.playSound(null, pos, SoundRegistry.STYLUS_FAIL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.nothing_to_remove"));
            return;
        }

        Workplace pruned = isNewLink
                ? StylusActions.pruneLinks(workplace, stalePos -> isUnavailable(level, stalePos))
                : workplace;
        int removed = workplace.links().size() - pruned.links().size();

        Workplace updated = StylusActions.cycleLink(pruned, pos, side);
        golem.updateWorkplace(current -> updated);
        golem.getBrain().eraseMemory(MemoryModuleTypeRegistry.RESTOCK_COOLDOWN.value());
        golem.getBrain().eraseMemory(MemoryModuleTypeRegistry.UNREACHABLE_TARGETS.value());
        Optional<ContainerRole> role = updated.links().stream()
                .filter(link -> link.pos().equals(pos))
                .map(ContainerLink::role)
                .findFirst();
        if (role.isPresent()) {
            level.playSound(null, pos, linkSound(role.get()), SoundSource.BLOCKS, 1.0F, 1.0F);
            Component roleName = Component.translatable("golem_role.principiamagica." + role.get().getSerializedName());
            if (removed > 0) {
                player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.link_set_pruned", roleName, Plurals.of(Plurals.UNAVAILABLE_LINKS, removed)));
            } else {
                player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.link_set", roleName));
            }
        } else {
            level.playSound(null, pos, SoundRegistry.STYLUS_UNLINK.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.link_removed"));
        }
    }

    /**
     * The first corner is set on the stylus, the second corner places the footprint between them.
     */
    private static void placeCorner(ServerLevel level, ServerPlayer player, ItemStack stack, GolemEntity golem, Workplace workplace, BlockPos pos, Direction face) {
        if (level.getBlockState(pos).canBeReplaced()) {
            BlockPos below = pos.below();
            if (!level.getBlockState(below).isAir() && !level.getBlockState(below).canBeReplaced()) {
                pos = below;
                face = Direction.UP;
            }
        }

        Optional<PendingGlyph> pending = Optional.ofNullable(stack.get(DataComponentRegistry.STYLUS_PENDING_GLYPH.get()))
                .filter(glyph -> glyph.pos().dimension().equals(level.dimension()));
        if (pending.isEmpty()) {
            level.playSound(null, pos, SoundRegistry.STYLUS_CARVE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            stack.set(DataComponentRegistry.STYLUS_PENDING_GLYPH.get(), PendingGlyph.of(GlobalPos.of(level.dimension(), pos), face));
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.corner_set"));
            return;
        }

        BlockPos secondCorner = pos.offset(0, pending.get().ghostLift(), 0);
        StylusActions.EditResult result = StylusActions.completeMove(workplace, pending.get(), level.dimension(), secondCorner);
        if (result.isSuccess()) {
            boolean wasMove = pending.get().original().isPresent();
            stack.remove(DataComponentRegistry.STYLUS_PENDING_GLYPH.get());
            StylusItem.applyWorkplaceEdit(player, golem, result.workplace());
            level.playSound(null, pos, SoundRegistry.STYLUS_CARVE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable(wasMove
                    ? "message.principiamagica.stylus.corner_moved"
                    : "message.principiamagica.stylus.footprint_carved"));
            return;
        }

        level.playSound(null, pos, SoundRegistry.STYLUS_FAIL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        switch (result.failure()) {
            case CORNER_OCCUPIED -> player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.corner_occupied"));
            case OUT_OF_BOUNDS -> player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.out_of_bounds"));
            case TOO_LARGE, NOT_FOUND -> player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.footprint_too_large",
                    WorkFootprint.MAX_SIZE, WorkFootprint.MAX_SIZE));
            case null -> {}
        }
    }

    /**
     * @return whether the position is loaded and has no item container anymore. Unloaded positions are never judged.
     */
    private static boolean isUnavailable(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && !ContainerAccess.hasItemCapability(level, pos);
    }

    private static SoundEvent linkSound(ContainerRole role) {
        return switch (role) {
            case SUPPLY -> SoundRegistry.STYLUS_LINK_SUPPLY.get();
            case DEPOSIT -> SoundRegistry.STYLUS_LINK_DEPOSIT.get();
            case BOTH -> SoundRegistry.STYLUS_LINK_BOTH.get();
        };
    }
}
