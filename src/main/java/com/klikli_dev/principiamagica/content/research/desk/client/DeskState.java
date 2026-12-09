// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk.client;

import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the Scribe's Desk remembers between frames: the selected gap, and the probe tracking. The parts read and change it, the screen routes
 * the input to them. The state holds no drawing and no scroll position.
 */
final class DeskState {

    /**
     * How long a gap stays flashed after it received a mark, in game ticks.
     */
    static final int FLASH_TICKS = 14;

    /**
     * The position of the selected gap, -1 if none is selected.
     */
    private int selectedGap = -1;

    /**
     * True until the first papyrus is seen: then the first open gap is selected, as the desk opens with it selected.
     */
    private boolean awaitingDefaultGap = true;

    /**
     * The number of probes last seen, -1 before the first frame. A new probe flashes its gap and makes the probe list show its newest row.
     */
    private int seenProbes = -1;
    private boolean probeFollow = false;

    /**
     * The game time until which each gap stays flashed.
     */
    private final Map<Integer, Long> flashUntil = new HashMap<>();

    int selectedGap() {
        return this.selectedGap;
    }

    /**
     * A click on a gap selects it, or deselects it when it is the selected gap. The deselection sticks.
     */
    void toggleGap(int position) {
        this.selectedGap = this.selectedGap == position ? -1 : position;
    }

    /**
     * Notices new probes: the gaps they marked flash, and the probe list follows its newest row. The first frame only records the count.
     */
    void trackProbes(SeshtaPapyrusData data, long now) {
        int count = data.probes().size();
        if (this.seenProbes >= 0 && count > this.seenProbes) {
            this.probeFollow = true;
            SeshtaPapyrusData.Probe newest = data.probes().getLast();
            this.flashUntil.put(newest.position(), now + FLASH_TICKS);
        }
        this.seenProbes = count;
    }

    boolean isFlashing(int position, long now) {
        return this.flashUntil.getOrDefault(position, 0L) > now;
    }

    /**
     * @return true once after a new probe, so the probe list shows its newest row. Reading it clears it.
     */
    boolean takeProbeFollow() {
        boolean follow = this.probeFollow;
        this.probeFollow = false;
        return follow;
    }

    /**
     * The first open gap is selected when the desk opens. After that the player decides: a click on the selected gap deselects it, and it
     * stays deselected. A selected gap that gets filled hands the selection to the next open gap, if there is one.
     *
     * @return true if the selection moved on from a filled gap, so the candidates of the new gap should show from their start.
     */
    boolean ensureSelection(SeshtaPapyrusData data) {
        List<Integer> open = data.unfilledPositions().stream().sorted().toList();
        if (this.awaitingDefaultGap) {
            this.awaitingDefaultGap = false;
            this.selectedGap = open.isEmpty() ? -1 : open.getFirst();
        } else if (this.selectedGap >= 0 && !open.contains(this.selectedGap)) {
            this.selectedGap = open.isEmpty() ? -1 : open.getFirst();
            return true;
        }
        return false;
    }
}
