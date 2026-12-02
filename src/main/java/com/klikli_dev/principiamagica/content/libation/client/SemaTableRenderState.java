// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.sema.VaseFeed;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * The liquid of the Sema Table, and the flows in its channels while its cycle runs.
 */
public class SemaTableRenderState extends LiquidRenderState {

    /**
     * The channels that carry libation into the table right now. Empty unless the cycle runs, see {@link SemaTableRenderer}.
     */
    public final List<Flow> flows = new ArrayList<>();

    /**
     * A channel that flows: its side of the table, the vase that feeds it and the colour of the libation in the vase.
     */
    public record Flow(Direction side, VaseFeed feed, int color) {
    }
}
