// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterState;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The Items page: the library's list filter. Its options are the allow or deny mode and whether entries respect the items' data, each a radio
 * pair. Below them is the grid of entries, {@link SealLayout#GRID_CAPACITY} slots as in the library's filter. A dropped item sets its slot, and a
 * click on a filled slot with an empty cursor clears it, as the library's ghost slots do. Every change is sent to the server, which validates it.
 */
final class SealItemsPage extends SealPage {

    SealItemsPage(SealScreen screen, ContentRect bounds, StyleContext style) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.seal.tab.items"), GuiStyles.sprite("icon_items"));
        ListFilterState items = this.config().items();

        this.addTitle(Component.translatable("gui.principiamagica.seal.items.title"), SealLayout.TITLE_WIDTH);
        this.addOptions(items);
        this.addGrid(SealConfig.itemSlots(items));
        this.add(new LabelWidget(this.x(SealLayout.ITEMS_HINT.x()), this.y(SealLayout.ITEMS_HINT.y()), SealLayout.ITEMS_HINT.width(),
                SealLayout.ITEMS_HINT.height(), () -> Component.translatable("gui.principiamagica.seal.items.hint"))
                .withStyle(this.style));
    }

    /**
     * The allow and deny pair, and the respect and ignore pair. The selected option is marked, and a click sets its option.
     */
    private void addOptions(ListFilterState items) {
        boolean deny = items.mode() == ListFilterMode.DENY;
        this.addOption(SealLayout.ITEMS_ALLOW, "gui.principiamagica.seal.items.allow", "gui.principiamagica.seal.items.allow.tooltip", !deny,
                () -> this.send(new SealAction(SealAction.Kind.ITEMS_MODE, 0, ListFilterMode.ALLOW.ordinal(), ItemStack.EMPTY)));
        this.addOption(SealLayout.ITEMS_DENY, "gui.principiamagica.seal.items.deny", "gui.principiamagica.seal.items.deny.tooltip", deny,
                () -> this.send(new SealAction(SealAction.Kind.ITEMS_MODE, 0, ListFilterMode.DENY.ordinal(), ItemStack.EMPTY)));

        boolean respect = items.respectDataComponents();
        this.addOption(SealLayout.ITEMS_RESPECT, "gui.principiamagica.seal.items.respect_data", "gui.principiamagica.seal.items.respect_data.tooltip",
                respect, () -> this.send(new SealAction(SealAction.Kind.RESPECT_DATA, 0, 1, ItemStack.EMPTY)));
        this.addOption(SealLayout.ITEMS_IGNORE, "gui.principiamagica.seal.items.ignore_data", "gui.principiamagica.seal.items.ignore_data.tooltip",
                !respect, () -> this.send(new SealAction(SealAction.Kind.RESPECT_DATA, 0, 0, ItemStack.EMPTY)));
    }

    /**
     * One option of a radio pair: a text button, with the selected one framed by the selection sprite.
     */
    private void addOption(SealLayout.Box box, String label, String tooltip, boolean selected, Runnable onPress) {
        this.textButton(box, Component.translatable(label), Component.translatable(tooltip), true, onPress);
        if (selected) {
            this.add(new GuiSpriteWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), GuiStyles.sprite("button_selected")));
        }
    }

    /**
     * The entry grid: each slot shows its item. A drop sets the slot, and a click with an empty cursor clears a filled slot.
     */
    private void addGrid(List<ItemStack> slots) {
        this.addFrame(SealLayout.GRID_INSET);

        for (int index = 0; index < SealLayout.GRID_CAPACITY; index++) {
            int slot = index;
            int cellX = SealLayout.gridCellX(index);
            int cellY = SealLayout.gridCellY(index);
            Runnable clear = slots.get(index).isEmpty() ? null
                    : () -> this.send(new SealAction(SealAction.Kind.SET_ITEM, slot, 0, ItemStack.EMPTY));
            this.addSlot(this.cell(cellX, cellY, stack -> new SealAction(SealAction.Kind.SET_ITEM, slot, 0, stack), clear), () -> slots.get(slot));
        }
    }
}
