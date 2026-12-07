// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workplace;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * A boundary glyph carved with the stylus onto a face of a block, the corner of a pending move. A corner can be lifted on a plumb line: its X and Z stay
 * on the carved block's column, only its Y moves by {@code lift}.
 *
 * @param pos  the block the glyph is carved into, the anchor of the plumb line
 * @param face the face of the block the glyph sits on
 * @param lift the Y offset of the corner from the carved block
 */
public record CarvedGlyph(BlockPos pos, Direction face, int lift) {

    /**
     * An unlifted glyph on the carved block.
     */
    public CarvedGlyph(BlockPos pos, Direction face) {
        this(pos, face, 0);
    }

    /**
     * @return the position of the corner, the carved block lifted by {@link #lift}
     */
    public BlockPos corner() {
        return this.pos.offset(0, this.lift, 0);
    }
}
