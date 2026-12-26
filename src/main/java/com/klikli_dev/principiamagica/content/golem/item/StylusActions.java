// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.PendingGlyph;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkFootprint;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Pure workplace edits used by the golem stylus. No world access, so they can be unit tested as gametests.
 */
public final class StylusActions {

    public enum EditFailure {
        CORNER_OCCUPIED,
        TOO_LARGE,
        OUT_OF_BOUNDS,
        NOT_FOUND
    }

    public record EditResult(@Nullable Workplace workplace, @Nullable EditFailure failure) {
        public static EditResult ok(Workplace workplace) {
            return new EditResult(workplace, null);
        }

        public static EditResult fail(EditFailure failure) {
            return new EditResult(null, failure);
        }

        public boolean isSuccess() {
            return this.workplace != null;
        }

        public Optional<Workplace> toOptional() {
            return Optional.ofNullable(this.workplace);
        }
    }

    private StylusActions() {
    }

    /**
     * Cycles the link at pos through the roles of the job: none -> first role -> ... -> last role -> removed. A link whose role the job
     * does not cycle moves to the first role, see {@link ContainerRole#cycleNext}.
     *
     * @param side  the side a new link queries, ignored for existing links, so it may be null when cycling an existing one
     * @param roles the roles of the job, in click order
     */
    public static Workplace cycleLink(Workplace workplace, BlockPos pos, @Nullable Direction side, List<ContainerRole> roles) {
        List<ContainerLink> links = new ArrayList<>(workplace.links());
        for (int i = 0; i < links.size(); i++) {
            ContainerLink link = links.get(i);
            if (!link.pos().equals(pos)) {
                continue;
            }

            ContainerRole next = ContainerRole.cycleNext(roles, link.role());
            if (next == null) {
                links.remove(i);
            } else {
                links.set(i, link.withRole(next));
            }
            return workplace.withLinks(links).markInitialized();
        }

        if (side == null) {
            throw new IllegalArgumentException("A new container link needs a side");
        }

        links.add(new ContainerLink(pos, side, ContainerRole.cycleNext(roles, null)));
        return workplace.withLinks(links).markInitialized();
    }

    /**
     * Removes the link at pos regardless of its role.
     *
     * @return the workplace without the link, or empty if no link is at pos
     */
    public static Optional<Workplace> removeLink(Workplace workplace, BlockPos pos) {
        List<ContainerLink> links = workplace.links().stream()
                .filter(link -> !link.pos().equals(pos))
                .toList();
        if (links.size() == workplace.links().size()) {
            return Optional.empty();
        }

        return Optional.of(workplace.withLinks(links).markInitialized());
    }

    /**
     * Drops the links whose position is marked stale by the predicate, e.g. because the container there was broken.
     *
     * @return the workplace without the stale links, or the same workplace if none was stale
     */
    public static Workplace pruneLinks(Workplace workplace, Predicate<BlockPos> stale) {
        List<ContainerLink> links = workplace.links().stream()
                .filter(link -> !stale.test(link.pos()))
                .toList();
        if (links.size() == workplace.links().size()) {
            return workplace;
        }

        return workplace.withLinks(links).markInitialized();
    }

    /**
     * Places a box footprint spanned between any two block corners, enforcing world height bounds and maximum dimensions.
     */
    public static EditResult placeFootprint(Workplace workplace, BlockPos firstCorner, BlockPos secondCorner) {
        return placeFootprint(workplace, WorkFootprint.ofBox(firstCorner, secondCorner));
    }

    public static EditResult placeFootprint(Workplace workplace, ResourceKey<Level> dimension, BlockPos firstCorner, BlockPos secondCorner) {
        return placeFootprint(workplace, WorkFootprint.ofBox(firstCorner, secondCorner, dimension));
    }

    private static EditResult placeFootprint(Workplace workplace, WorkFootprint footprint) {
        if (footprint.isOutOfBounds()) {
            return EditResult.fail(EditFailure.OUT_OF_BOUNDS);
        }

        if (footprint.isTooLarge()) {
            return EditResult.fail(EditFailure.TOO_LARGE);
        }

        if (workplace.cornerBlockCollides(footprint, -1)) {
            return EditResult.fail(EditFailure.CORNER_OCCUPIED);
        }

        List<WorkFootprint> footprints = new ArrayList<>(workplace.footprints());
        footprints.add(footprint);
        return EditResult.ok(workplace.withFootprints(footprints).markInitialized());
    }

    /**
     * Restores a previously removed footprint together with the item memory that was dropped when it was picked up.
     * Memory entries that do not lie inside the restored footprint are dropped.
     */
    public static Workplace restoreFootprint(Workplace workplace, WorkFootprint footprint, Map<BlockPos, Holder<Item>> memory) {
        List<WorkFootprint> footprints = new ArrayList<>(workplace.footprints());
        footprints.add(footprint);
        return workplace.withFootprints(footprints).withRestoredMemory(memory).markInitialized();
    }

    /**
     * Resizes the footprint at {@code footprintIndex} vertically by moving one of its 8 corners.
     */
    public static EditResult resizeCornerY(Workplace workplace, int footprintIndex, int cornerIndex, int delta) {
        if (footprintIndex < 0 || footprintIndex >= workplace.footprints().size() || !WorkFootprint.isValidCorner(cornerIndex)) {
            return EditResult.fail(EditFailure.NOT_FOUND);
        }

        WorkFootprint footprint = workplace.footprints().get(footprintIndex);
        WorkFootprint updated = footprint.resizeCornerY(cornerIndex, delta);
        if (updated.isOutOfBounds()) {
            return EditResult.fail(EditFailure.OUT_OF_BOUNDS);
        }

        if (updated.isTooLarge()) {
            return EditResult.fail(EditFailure.TOO_LARGE);
        }

        if (workplace.cornerBlockCollides(updated, footprintIndex)) {
            return EditResult.fail(EditFailure.CORNER_OCCUPIED);
        }

        List<WorkFootprint> footprints = new ArrayList<>(workplace.footprints());
        footprints.set(footprintIndex, updated);
        return EditResult.ok(workplace.withFootprints(footprints).markInitialized());
    }

    public record PickUpResult(Workplace workplace, PendingGlyph pending) {
    }

    /**
     * Picks up one of the 8 corners of the footprint at {@code footprintIndex}, removing the footprint and returning
     * a pending state anchored at the opposite diagonal corner with {@code original} preserved for cancellation.
     */
    public static Optional<PickUpResult> pickUpCorner(Workplace workplace, ResourceKey<Level> dimension, int footprintIndex, int cornerIndex) {
        if (footprintIndex < 0 || footprintIndex >= workplace.footprints().size() || !WorkFootprint.isValidCorner(cornerIndex)) {
            return Optional.empty();
        }

        WorkFootprint original = workplace.footprints().get(footprintIndex);
        BlockPos fixedCorner = original.cornerBlock(WorkFootprint.oppositeCorner(cornerIndex));
        int initialGhostLift = WorkFootprint.isTopCorner(cornerIndex) ? (original.maxY() - original.minY()) : 0;

        List<WorkFootprint> footprints = new ArrayList<>(workplace.footprints());
        footprints.remove(footprintIndex);
        Workplace updated = workplace.withFootprints(footprints).markInitialized();

        // The memory inside the picked up footprint is dropped by withFootprints, keep it on the pending move
        Map<BlockPos, Holder<Item>> droppedMemory = new HashMap<>();
        workplace.itemMemory().forEach((pos, item) -> {
            if (!updated.itemMemory().containsKey(pos)) {
                droppedMemory.put(pos, item);
            }
        });

        PendingGlyph pending = PendingGlyph.moving(GlobalPos.of(dimension, fixedCorner), initialGhostLift, original, droppedMemory);
        return Optional.of(new PickUpResult(updated, pending));
    }

    /**
     * Places the moved footprint of a pending corner move, spanned between the fixed corner and secondCorner. The item memory
     * that was dropped when the corner was picked up is restored where it still lies inside the new footprint.
     */
    public static EditResult completeMove(Workplace workplace, PendingGlyph pending, ResourceKey<Level> dimension, BlockPos secondCorner) {
        EditResult result = placeFootprint(workplace, dimension, pending.pos().pos(), secondCorner);
        if (!result.isSuccess()) {
            return result;
        }

        return EditResult.ok(result.workplace().withRestoredMemory(pending.originalMemory()));
    }

    /**
     * Erases the footprint at the given index.
     */
    public static Optional<Workplace> removeFootprint(Workplace workplace, int index) {
        if (index < 0 || index >= workplace.footprints().size()) {
            return Optional.empty();
        }

        List<WorkFootprint> footprints = new ArrayList<>(workplace.footprints());
        footprints.remove(index);
        return Optional.of(workplace.withFootprints(footprints).markInitialized());
    }

    public static Workplace paste(Workplace target, Workplace relativeClipboard, BlockPos anchor, ResourceKey<Level> dimension) {
        Workplace placed = toAbsoluteForDimension(relativeClipboard, anchor, dimension);
        List<WorkFootprint> footprints = new ArrayList<>(target.footprints().stream()
                .filter(footprint -> !footprint.isInDimension(dimension))
                .toList());
        footprints.addAll(placed.footprints());
        return target.withFootprints(footprints).withLinks(placed.links()).markInitialized();
    }

    /**
     * Converts a workplace to positions relative to the anchor. Item memory is dropped, as it is absolute per position.
     */
    public static Workplace toRelative(Workplace workplace, BlockPos anchor) {
        return shift(workplace, -anchor.getX(), -anchor.getY(), -anchor.getZ(), true);
    }

    public static Workplace toRelative(Workplace workplace, BlockPos anchor, ResourceKey<Level> dimension) {
        return stampDimension(shift(workplace, -anchor.getX(), -anchor.getY(), -anchor.getZ(), true), dimension);
    }

    /**
     * Stamps any dimension-less footprints with {@code dimension} without shifting any coordinates.
     */
    public static Workplace stampDimension(Workplace workplace, ResourceKey<Level> dimension) {
        List<WorkFootprint> stamped = workplace.footprints().stream()
                .map(footprint -> footprint.dimension().isEmpty() ? footprint.withDimension(dimension) : footprint)
                .toList();
        return workplace.withFootprints(stamped);
    }

    /**
     * Places a relative workplace at the given anchor in {@code targetDimension}, dropping any footprints from other
     * dimensions. If any footprint was dropped for a dimension mismatch, container links are also cleared and
     * {@code initialized} is reset when no footprints remain, preventing cross-dimension weirdness.
     */
    public static Workplace toAbsoluteForDimension(Workplace relative, BlockPos anchor, ResourceKey<Level> targetDimension) {
        return forDimension(shift(relative, anchor.getX(), anchor.getY(), anchor.getZ(), false), targetDimension);
    }

    /**
     * Filters a workplace for {@code targetDimension} without shifting coordinates, dropping any footprints from other
     * dimensions. If any footprint was dropped for a dimension mismatch, container links and item memory are also
     * cleared and {@code initialized} is reset when no footprints remain, preventing cross-dimension weirdness.
     */
    public static Workplace forDimension(Workplace workplace, ResourceKey<Level> targetDimension) {
        boolean droppedOtherDimension = workplace.footprints().stream()
                .anyMatch(footprint -> !footprint.isInDimension(targetDimension));
        List<WorkFootprint> matching = workplace.footprints().stream()
                .filter(footprint -> footprint.isInDimension(targetDimension))
                .map(footprint -> footprint.dimension().isEmpty() ? footprint.withDimension(targetDimension) : footprint)
                .toList();
        if (droppedOtherDimension) {
            boolean initialized = !matching.isEmpty() && workplace.initialized();
            return new Workplace(matching, List.of(), workplace.options(), Map.of(), initialized);
        }

        return new Workplace(matching, workplace.links(), workplace.options(), workplace.itemMemory(), workplace.initialized());
    }

    private static Workplace shift(Workplace workplace, int dx, int dy, int dz, boolean clearMemory) {
        List<WorkFootprint> footprints = workplace.footprints().stream()
                .map(footprint -> footprint.offset(dx, dy, dz))
                .toList();
        List<ContainerLink> links = workplace.links().stream()
                .map(link -> new ContainerLink(link.pos().offset(dx, dy, dz), link.side(), link.role()))
                .toList();

        Map<BlockPos, Holder<Item>> memory = clearMemory ? Map.of() : workplace.itemMemory();

        return new Workplace(footprints, links, workplace.options(), memory, workplace.initialized());
    }
}
