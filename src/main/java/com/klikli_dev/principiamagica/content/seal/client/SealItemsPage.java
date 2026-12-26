// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.ScrollListWidget;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterState;
import com.klikli_dev.principiamagica.client.gui.AmountBadge;
import com.klikli_dev.principiamagica.client.gui.AmountField;
import com.klikli_dev.principiamagica.client.gui.ToggleRow;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealKind;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The Items page: the library's list filter. Its entries are the grid of slots, {@link SealLayout#GRID_CAPACITY} as in the library's filter. A
 * dropped item sets its slot, and a click on a filled slot with an empty cursor clears it, as the library's ghost slots do.
 * <p>
 * Two switches below the grid set the options: Invert Filter, which is the library's deny mode, and Match item data, which is its respect
 * of the items' data. The switches are the golem's on/off rows, as its job options are. Every change is sent to the server, which validates it.
 * <p>
 * On an allow list, a right click on a filled entry selects it for its keep-in-stock amount. The row under the switches then shows that amount,
 * and each entry with an amount shows it on its slot. A deny list keeps no stock, so it has no amounts and no row.
 */
final class SealItemsPage extends SealPage {

    /**
     * A switch row: its name, its state, its tooltip, and what a click does.
     */
    private record Option(Component label, boolean on, Component tooltip, Runnable toggle) {
    }

    SealItemsPage(SealScreen screen, ContentRect bounds, StyleContext style) {
        super(screen, bounds, style);
        SealConfig.ItemsSettings settings = (SealConfig.ItemsSettings) this.config();
        ListFilterState items = settings.items();
        boolean allow = items.mode() == ListFilterMode.ALLOW;

        this.addTitle(SealKind.ITEMS.displayName(), SealLayout.TITLE_WIDTH);
        this.addGrid(settings, allow);
        this.addOptions(items);
        if (allow) {
            this.addStockRow(settings);
        }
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
     * The entry grid: each slot shows its item. A drop sets the slot, and a click with an empty cursor clears a filled slot. On an allow list a
     * right click selects a filled slot for its amount, and a slot with an amount shows the amount.
     */
    private void addGrid(SealConfig.ItemsSettings settings, boolean allow) {
        List<ItemStack> slots = SealConfig.itemSlots(settings.items());
        this.addFrame(SealLayout.GRID_INSET);

        for (int index = 0; index < SealLayout.GRID_CAPACITY; index++) {
            int slot = index;
            int cellX = SealLayout.gridCellX(index);
            int cellY = SealLayout.gridCellY(index);
            boolean filled = !slots.get(index).isEmpty();
            Runnable clear = filled ? () -> this.send(new SealAction(SealAction.Kind.SET_ITEM, slot, 0, ItemStack.EMPTY)) : null;
            Runnable select = allow && filled ? () -> this.screen.update(ui -> ui.stockEntry = slot) : null;
            SealPage.Cell cell = this.cell(cellX, cellY, stack -> new SealAction(SealAction.Kind.SET_ITEM, slot, 0, stack), clear, select);
            this.addSlot(cell, () -> slots.get(slot));

            int amount = settings.stockAt(slot);
            if (allow && amount > 0) {
                this.add(new AmountBadge(cell.x(), cell.y(), SealLayout.SLOT, amount));
            }
        }
    }

    /**
     * The keep-in-stock row, in the hint's place, of the entry a right click selected. With no entry selected, the row says how to select one. The
     * amount field sets the amount, and the Clear button sets it to zero.
     */
    private void addStockRow(SealConfig.ItemsSettings settings) {
        List<ItemStack> slots = SealConfig.itemSlots(settings.items());
        int index = this.screen.ui().stockEntry;
        if (index < 0 || index >= slots.size() || slots.get(index).isEmpty()) {
            Component hint = Component.translatable("gui.principiamagica.seal.stock.none");
            this.addText(SealLayout.STOCK_ROW, hint, hint);
            return;
        }

        int amount = settings.stockAt(index);
        Component label = Component.translatable("gui.principiamagica.seal.stock.label", slots.get(index).getHoverName());
        this.addText(SealLayout.STOCK_LABEL, label, label);

        AmountField field = this.add(new AmountField(this.x(SealLayout.STOCK_FIELD.x()), this.y(SealLayout.STOCK_FIELD.y()),
                SealLayout.STOCK_FIELD.width(), SealLayout.STOCK_FIELD.height(), 0, SealConfig.MAX_STOCK, amount,
                Component.translatable("gui.principiamagica.seal.stock.field"), () -> false,
                value -> this.send(new SealAction(SealAction.Kind.SET_STOCK, index, value, ItemStack.EMPTY))));
        field.setTooltip(Tooltip.create(Component.translatable("gui.principiamagica.seal.stock.tooltip")));

        this.textButton(SealLayout.STOCK_CLEAR, Component.translatable("gui.principiamagica.seal.stock.clear"),
                Component.translatable("gui.principiamagica.seal.stock.clear.tooltip"), amount > 0,
                () -> this.send(new SealAction(SealAction.Kind.SET_STOCK, index, 0, ItemStack.EMPTY)));
    }
}
