// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.api.widget.ScrollListWidget;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterState;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.client.gui.ToggleRow;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The Items page: the library's list filter. Its entries are the grid of slots, {@link SealLayout#GRID_CAPACITY} as in the library's filter. A
 * dropped item sets its slot, and a click on a filled slot with an empty cursor clears it, as the library's ghost slots do.
 * <p>
 * Two switches below the grid set the options: Exclude these items, which is the library's deny mode, and Match item data, which is its respect
 * of the items' data. The switches are the golem's on/off rows, as its job options are. Every change is sent to the server, which validates it.
 */
final class SealItemsPage extends SealPage {

    /**
     * A switch row: its name, its state, its tooltip, and what a click does.
     */
    private record Option(Component label, boolean on, Component tooltip, Runnable toggle) {
    }

    SealItemsPage(SealScreen screen, ContentRect bounds, StyleContext style) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.seal.tab.items"), GuiStyles.sprite("icon_items"));
        ListFilterState items = this.config().items();

        this.addTitle(Component.translatable("gui.principiamagica.seal.items.title"), SealLayout.TITLE_WIDTH);
        this.addGrid(SealConfig.itemSlots(items));
        this.addOptions(items);
        this.add(new LabelWidget(this.x(SealLayout.ITEMS_HINT.x()), this.y(SealLayout.ITEMS_HINT.y()), SealLayout.ITEMS_HINT.width(),
                SealLayout.ITEMS_HINT.height(), () -> Component.translatable("gui.principiamagica.seal.items.hint"))
                .withStyle(this.style)
                .withMaxLines(2));
    }

    /**
     * The two switches, in the golem's option list: a row for the mode, and a row for the data. A row is on when its option is.
     */
    private void addOptions(ListFilterState items) {
        boolean deny = items.mode() == ListFilterMode.DENY;
        boolean respect = items.respectDataComponents();
        List<Option> options = List.of(
                new Option(Component.translatable("gui.principiamagica.seal.items.exclude"), deny,
                        Component.empty()
                                .append(Component.translatable("gui.principiamagica.seal.items.exclude.tooltip.off"))
                                .append(Component.literal("\n"))
                                .append(Component.translatable("gui.principiamagica.seal.items.exclude.tooltip.on")),
                        () -> this.send(new SealAction(SealAction.Kind.ITEMS_MODE, 0,
                                (deny ? ListFilterMode.ALLOW : ListFilterMode.DENY).ordinal(), ItemStack.EMPTY))),
                new Option(Component.translatable("gui.principiamagica.seal.items.match_data"), respect,
                        Component.empty()
                                .append(Component.translatable("gui.principiamagica.seal.items.match_data.tooltip.off"))
                                .append(Component.literal("\n"))
                                .append(Component.translatable("gui.principiamagica.seal.items.match_data.tooltip.on")),
                        () -> this.send(new SealAction(SealAction.Kind.RESPECT_DATA, 0, respect ? 0 : 1, ItemStack.EMPTY))));

        this.addFrame(SealLayout.OPTIONS_INSET);
        SealLayout.Box list = SealLayout.OPTIONS_LIST;
        ScrollListWidget<Option> widget = this.add(new ScrollListWidget<Option>(this.x(list.x()), this.y(list.y()), list.width(), list.height(),
                SealLayout.OPTION_ROW_HEIGHT,
                (graphics, option, row, x, y, width, height, hovered, textColor) -> ToggleRow.draw(graphics, this.style, option.label(), option.on(),
                        x, y, width, height, hovered, textColor),
                option -> option.toggle().run())
                .withStyle(this.style)
                .withTooltips(Option::tooltip)
                .withNarration(option -> CommonComponents.optionNameValue(option.label(), CommonComponents.optionStatus(option.on()))));
        widget.setEntries(options);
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
