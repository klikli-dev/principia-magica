// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.principiamagica.client.gui.AmountField;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The Craft tab: a searchable, scrolling grid of what the workshop makes, favourites first, each with the stock the workshop counts for it. The
 * order panel beside it shows the selected item: its stock, the amount to order, the order button, and the favourite toggle. Missing
 * ingredients do not block an order: the order waits for them, and the Orders tab says what is missing.
 * <p>
 * The grid's cells are kept while the search changes, so the search field keeps its focus; a click on a cell rebuilds the page for the panel.
 */
final class CraftPage extends BoardPage {

    private final WorkshopSnapshot snapshot;
    private final List<OrderBoardCell> cells = new ArrayList<>();
    private final Set<Item> favourites;

    CraftPage(OrderBoardScreen screen, ContentRect bounds, StyleContext style, WorkshopSnapshot snapshot) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.workshop.board.tab.craft"), GuiStyles.sprite("icon_craft"));
        this.snapshot = snapshot;
        this.favourites = snapshot.settings().favourites().stream().map(ItemStack::getItem).collect(Collectors.toUnmodifiableSet());

        this.buildSearch();
        this.buildGrid();
        this.buildOrderPanel();
        if (this.entries().isEmpty()) {
            this.noRecipes();
        }
        this.refresh();
    }

    /**
     * The search field is kept across rebuilds, so the text, the cursor and the focus stay while the snapshot changes.
     */
    private void buildSearch() {
        OrderBoardLayout.Box box = OrderBoardLayout.SEARCH;
        this.add(this.screen.keep("craft.search", this.x(box.x()), this.y(box.y()), box.width(), box.height(), () -> this.searchField(box)));
    }

    private EditBox searchField(OrderBoardLayout.Box box) {
        EditBox search = new EditBox(Minecraft.getInstance().font, this.x(box.x()), this.y(box.y()), box.width(), box.height(),
                Component.translatable("gui.principiamagica.workshop.board.craft.search"));
        search.setValue(this.screen.ui().search);
        search.setTooltip(Tooltip.create(Component.translatable("gui.principiamagica.workshop.board.craft.search.tooltip")));
        search.setResponder(text -> this.screen.search(text));
        return search;
    }

    /**
     * The grid's cells, one for each visible slot. A click selects the item; the wheel scrolls the grid by rows.
     */
    private void buildGrid() {
        OrderBoardLayout.Box grid = OrderBoardLayout.GRID;
        this.frame(grid);
        for (int index = 0; index < OrderBoardLayout.gridCapacity(); index++) {
            int column = index % OrderBoardLayout.GRID_COLUMNS;
            int row = index / OrderBoardLayout.GRID_COLUMNS;
            OrderBoardCell cell = this.add(new OrderBoardCell(this.x(grid.x() + OrderBoardLayout.gridCellX(column)),
                    this.y(grid.y() + OrderBoardLayout.gridCellY(row)), OrderBoardLayout.SLOT, this::pick, this::scroll));
            this.cells.add(cell);
        }
    }

    private void buildOrderPanel() {
        OrderBoardLayout.Box panel = OrderBoardLayout.ORDER_PANEL;
        Item selected = this.screen.ui().selected;
        ItemStack row = selected == null ? null : this.stockRow(selected);
        if (row == null) {
            Component none = Component.translatable("gui.principiamagica.workshop.board.craft.none");
            this.text(new OrderBoardLayout.Box(panel.x(), panel.y(), panel.width(), OrderBoardLayout.TEXT_HEIGHT), none, none);
            return;
        }

        Component name = row.getHoverName();
        this.text(new OrderBoardLayout.Box(panel.x(), panel.y(), panel.width(), OrderBoardLayout.TEXT_HEIGHT), name, name);

        int stock = this.stockOf(selected);
        Component stockText = Component.translatable("gui.principiamagica.workshop.board.craft.stock", stock);
        this.text(new OrderBoardLayout.Box(panel.x(), panel.y() + 12, panel.width(), OrderBoardLayout.TEXT_HEIGHT), stockText, stockText);

        if (this.snapshot.unreachable() > 0) {
            Component unreachable = Component.translatable("gui.principiamagica.workshop.board.craft.unreachable", this.snapshot.unreachable());
            this.text(new OrderBoardLayout.Box(panel.x(), panel.y() + 24, panel.width(), OrderBoardLayout.TEXT_HEIGHT), unreachable,
                    Component.translatable("gui.principiamagica.workshop.board.craft.unreachable.tooltip"));
        }

        int amount = this.screen.ui().amount;
        this.add(this.screen.keep("craft.amount", this.x(panel.x()), this.y(panel.y() + 40), 40, OrderBoardLayout.BUTTON_HEIGHT,
                () -> this.amountField(amount)));

        this.button(new OrderBoardLayout.Box(panel.x() + 44, panel.y() + 40, panel.width() - 44, OrderBoardLayout.BUTTON_HEIGHT),
                Component.translatable("gui.principiamagica.workshop.board.craft.order"),
                Component.translatable("gui.principiamagica.workshop.board.craft.order.tooltip"), amount >= 1,
                () -> this.screen.send(WorkshopAction.placeOrder(new ItemStack(selected), this.screen.ui().amount, Optional.empty())));

        boolean favourite = this.favourites.contains(selected);
        this.iconButton(panel.x() + panel.width() - OrderBoardLayout.SLOT, panel.y() + 62,
                favourite ? "icon_favourite" : "icon_favourite_off",
                Component.translatable(favourite ? "gui.principiamagica.workshop.board.craft.unfavourite" : "gui.principiamagica.workshop.board.craft.favourite"),
                true, () -> this.screen.send(WorkshopAction.favourite(new ItemStack(selected), !favourite)));

        this.text(new OrderBoardLayout.Box(panel.x(), panel.y() + 62, panel.width() - OrderBoardLayout.SLOT - 4, OrderBoardLayout.TEXT_HEIGHT),
                Component.translatable("gui.principiamagica.workshop.board.craft.favourite.label"),
                Component.translatable("gui.principiamagica.workshop.board.craft.favourite.label.tooltip"));
    }

    /**
     * The hint under the grid when the workshop makes nothing yet, or when the search has no match.
     */
    private void noRecipes() {
        OrderBoardLayout.Box grid = OrderBoardLayout.GRID;
        Component hint = this.snapshot.craftables().isEmpty()
                ? Component.translatable("gui.principiamagica.workshop.board.craft.no_recipes")
                : Component.translatable("gui.principiamagica.workshop.board.craft.no_match");
        this.text(new OrderBoardLayout.Box(grid.x(), grid.bottom() + 2, OrderBoardLayout.CONTENT.width(), OrderBoardLayout.TEXT_HEIGHT), hint, hint);
    }

    /**
     * The craftables the search allows, favourites first, then the rest in the server's order. Bounded by the snapshot.
     */
    List<WorkshopSnapshot.CraftRow> entries() {
        String query = this.screen.ui().search.trim().toLowerCase(Locale.ROOT);
        return this.snapshot.craftables().stream()
                .filter(row -> query.isEmpty() || row.result().getHoverName().getString().toLowerCase(Locale.ROOT).contains(query))
                .sorted(Comparator.comparingInt(row -> this.favourites.contains(row.result().getItem()) ? 0 : 1))
                .toList();
    }

    /**
     * Shows the entries of the grid, from the scroll, in the cells. Used by the search, the scroll and the first build.
     */
    void refresh() {
        List<WorkshopSnapshot.CraftRow> entries = this.entries();
        Item selected = this.screen.ui().selected;
        int first = OrderBoardLayout.gridFirst(this.screen.ui().craftScroll, entries.size());
        for (int index = 0; index < this.cells.size(); index++) {
            int entry = first + index;
            if (entry < entries.size()) {
                WorkshopSnapshot.CraftRow row = entries.get(entry);
                Item item = row.result().getItem();
                this.cells.get(index).show(row.result(), row.amount(), item == selected, this.favourites.contains(item));
            } else {
                this.cells.get(index).show(ItemStack.EMPTY, 0, false, false);
            }
        }
    }

    /**
     * The amount field of the order panel. It is kept across rebuilds; a typed amount is set when the field is left or Enter is pressed.
     */
    private AmountField amountField(int amount) {
        AmountField field = new AmountField(this.x(OrderBoardLayout.ORDER_PANEL.x()), this.y(OrderBoardLayout.ORDER_PANEL.y() + 40), 40,
                OrderBoardLayout.BUTTON_HEIGHT, OrderBoardUi.MAX_AMOUNT, amount, Component.translatable("gui.principiamagica.workshop.board.craft.amount"),
                value -> this.screen.ui().amount = Math.max(1, value));
        field.setTooltip(Tooltip.create(Component.translatable("gui.principiamagica.workshop.board.craft.amount.tooltip")));
        return field;
    }

    private void pick(ItemStack stack) {
        this.screen.ui().selected = stack.getItem();
        this.screen.ui().amount = Math.max(1, this.screen.ui().amount);
        this.screen.requestRebuild();
    }

    private void scroll(int rows) {
        int total = (this.entries().size() + OrderBoardLayout.GRID_COLUMNS - 1) / OrderBoardLayout.GRID_COLUMNS;
        this.screen.ui().craftScroll = OrderBoardLayout.clampScroll(this.screen.ui().craftScroll + rows, total, OrderBoardLayout.GRID_ROWS);
        this.refresh();
    }

    private ItemStack stockRow(Item item) {
        return this.snapshot.craftables().stream().map(WorkshopSnapshot.CraftRow::result).filter(stack -> stack.getItem() == item)
                .findFirst().orElse(null);
    }

    private int stockOf(Item item) {
        return this.snapshot.craftables().stream().filter(row -> row.result().getItem() == item).mapToInt(WorkshopSnapshot.CraftRow::amount)
                .findFirst().orElse(0);
    }
}
