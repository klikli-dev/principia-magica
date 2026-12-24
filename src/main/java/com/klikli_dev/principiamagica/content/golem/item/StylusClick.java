// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.golem.job.GolemJob;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * What a stylus click on a block does, decided from the stylus state and the block alone. The server click handling and the stylus HUD
 * both use it, so the hints always describe the click that happens. Pure, so it can be unit tested.
 */
public final class StylusClick {

    public enum Outcome {
        /** Sets or finishes the pending work-area corner, or places a corner. */
        PLACE_CORNER,
        /** Cycles the container link of the block: none, supply, deposit, both, removed. */
        CYCLE_LINK,
        /** Removes the container link of the block. */
        REMOVE_LINK,
        /** Does nothing: a sneak click on a plain block. Erasing is done on the corner glyph or the boundary box, see MessageEraseZone. */
        NONE
    }

    /**
     * What the crosshair hint says about an order board or a workshop part, the same click as {@link StylusItem#useOn} and
     * {@link StylusWorkshopInteraction} resolves.
     */
    public enum TargetHint {
        /** No golem selected: the click on a board selects its workshop if it has one, every other click on it or on a part fails. */
        SELECT_GOLEM,
        /** No golem selected, a board with a workshop: the click selects the workshop. */
        SELECT_WORKSHOP,
        /** No golem selected, the board's workshop is the stylus's selection: the click clears it. */
        CLEAR_WORKSHOP,
        /** A golem selected on a board: the click connects its group to the board, or disconnects it. */
        CONNECT_BOARD,
        /** A golem selected on a part: the click links the part to the golem's workshop, or unlinks it. */
        TOGGLE_PART,
        /** No golem selected, the stylus's workshop selected on a part: the click links the part to that workshop, or unlinks it. */
        TOGGLE_PART_OF_WORKSHOP
    }

    private StylusClick() {
    }

    /**
     * @param golemSelected whether a golem is selected on the stylus
     * @param hasWorkshop   whether the board has a workshop
     * @param selectedHere  whether the stylus has the board's workshop selected
     * @return the hint of an order board
     */
    public static TargetHint boardHint(boolean golemSelected, boolean hasWorkshop, boolean selectedHere) {
        if (golemSelected) {
            return TargetHint.CONNECT_BOARD;
        }
        if (!hasWorkshop) {
            return TargetHint.SELECT_GOLEM;
        }
        return selectedHere ? TargetHint.CLEAR_WORKSHOP : TargetHint.SELECT_WORKSHOP;
    }

    /**
     * @param golemSelected    whether a golem is selected on the stylus; a golem's workshop wins over the selected workshop
     * @param workshopSelected whether the stylus has a workshop selected
     * @return the hint of a workshop part: with neither a golem nor a workshop the click says the part is not in one, so the hint asks for a golem
     */
    public static TargetHint partHint(boolean golemSelected, boolean workshopSelected) {
        if (golemSelected) {
            return TargetHint.TOGGLE_PART;
        }
        return workshopSelected ? TargetHint.TOGGLE_PART_OF_WORKSHOP : TargetHint.SELECT_GOLEM;
    }

    /**
     * @param pending   whether the stylus holds a pending corner in this dimension
     * @param sneaking  whether the player is sneaking
     * @param container whether the block is a container, or a linked position whose container is gone
     */
    public static Outcome blockOutcome(boolean pending, boolean sneaking, boolean container) {
        if (pending && !sneaking) {
            return Outcome.PLACE_CORNER;
        }

        if (container && sneaking) {
            return Outcome.REMOVE_LINK;
        }

        if (container) {
            return Outcome.CYCLE_LINK;
        }

        if (sneaking) {
            return Outcome.NONE;
        }

        return Outcome.PLACE_CORNER;
    }

    /**
     * @param job the job of the golem, empty without one
     * @return the roles a stylus click cycles through for the job, the default cycle without a job
     */
    public static List<ContainerRole> linkRoles(Optional<GolemJob> job) {
        return job.map(GolemJob::linkRoles).orElse(ContainerRole.DEFAULT_CYCLE);
    }

    /**
     * @param current the role of the link, or null if the position is not linked
     * @param roles   the roles the golem's job cycles through, see {@link #linkRoles}
     * @return the role a plain click sets next, mirroring {@code StylusActions.cycleLink}, or null if the click unlinks
     */
    public static @Nullable ContainerRole nextRole(@Nullable ContainerRole current, List<ContainerRole> roles) {
        return ContainerRole.cycleNext(roles, current);
    }
}
