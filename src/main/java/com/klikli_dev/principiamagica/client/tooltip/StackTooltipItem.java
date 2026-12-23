// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.tooltip;

import com.klikli_dev.principiamagica.client.principle.PrincipleTooltips;
import net.minecraft.world.item.ItemStack;

/**
 * An item whose tooltip depends on the stack, not only on the item. The summary line of the stack is the translation key the stack gives,
 * see {@link TooltipHandler}, and the item may leave out the imbuement lines of the stack, see {@link PrincipleTooltips}.
 * <p>
 * An item that does not implement this shows the summary {@code <descriptionId>.tooltip} and the imbuement lines of its stacks.
 */
public interface StackTooltipItem {

    /**
     * @return the translation key of the summary line of the stack, without arguments.
     */
    String summaryKey(ItemStack stack);

    /**
     * @return true if the extra principles of the stack and the effect lines of its primals are shown. The default is true.
     */
    default boolean showsImbuementLines(ItemStack stack) {
        return true;
    }
}
