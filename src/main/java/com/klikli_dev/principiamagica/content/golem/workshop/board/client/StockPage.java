// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.TooltipAreaWidget;
import com.klikli_dev.principiamagica.client.gui.AmountField;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.client.gui.SealSearchField;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.StockTarget;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.content.seal.client.SealInfoIcon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The Stock tab: manages workshop-wide keep-in-stock targets.
 * Shows an overview list with add button, editable target amount, status, and remove button.
 * Clicking the add button opens a searchable craftable picker reusing the Craft tab's grid and {@link AmountField}.
 * Only the workshop's owner may add, change, or remove targets.
 */
final class StockPage extends BoardPage {

    private final WorkshopSnapshot snapshot;
    private final List<WorkshopSnapshot.StandingRow> rows;
    private final List<List<ItemStack>> conflicts;
    private final List<OrderBoardCell> pickerCells = new ArrayList<>();

    StockPage(OrderBoardScreen screen, ContentRect bounds, StyleContext style, WorkshopSnapshot snapshot) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.workshop.board.tab.stock"), GuiStyles.sprite("icon_standing"));
        this.snapshot = snapshot;
        this.rows = snapshot.standing();
        this.conflicts = snapshot.stockConflicts();
    }

    @Override
    void build() {
        if (this.screen.ui().stockPickerOpen) {
            this.buildPicker();
            return;
        }

        Component head = Component.translatable("gui.principiamagica.workshop.board.stock.head", this.rows.size());
        this.cartouche(OrderBoardLayout.STOCK_HEAD, head, Component.translatable("gui.principiamagica.workshop.board.stock.head.tooltip"));

        boolean owner = ClientOrderBoard.owner();
        Component addTip = owner
                ? Component.translatable("gui.principiamagica.workshop.board.stock.add.tooltip")
                : Component.translatable("gui.principiamagica.workshop.board.refused.not_owner");
        this.iconButton(OrderBoardLayout.STOCK_ADD_BUTTON, "icon_craft", addTip, owner, () -> {
            this.screen.ui().stockPickerOpen = true;
            this.screen.ui().stockSelected = null;
            this.screen.requestRebuild();
        });

        OrderBoardLayout.Box info = OrderBoardLayout.STOCK_INFO;
        Component infoTip = this.conflicts.isEmpty()
                ? Component.translatable("gui.principiamagica.workshop.board.stock.info")
                : Component.empty()
                        .append(Component.translatable("gui.principiamagica.workshop.board.stock.info"))
                        .append("\n\n")
                        .append(this.conflictWarning());
        this.add(new SealInfoIcon(this.x(info.x()), this.y(info.y()), info.width(), info.height(), infoTip));

        if (!this.conflicts.isEmpty()) {
            Component warning = this.conflictWarning();
            this.screen.statusNote(warning, warning);
        }

        if (this.rows.isEmpty()) {
            this.centredHint(OrderBoardLayout.STOCK_EMPTY, Component.translatable("gui.principiamagica.workshop.board.stock.empty.1"));
            this.centredHint(OrderBoardLayout.STOCK_EMPTY_2, Component.translatable("gui.principiamagica.workshop.board.stock.empty.2"));
            return;
        }

        int first = OrderBoardLayout.clampScroll(this.screen.ui().stockScroll, this.rows.size(), OrderBoardLayout.STOCK_ROWS);
        this.screen.ui().stockScroll = first;
        OrderBoardLayout.Box inset = OrderBoardLayout.STOCK_INSET;
        OrderBoardLayout.Box list = OrderBoardLayout.STOCK_LIST;
        this.frame(inset);
        for (int row = 0; row < OrderBoardLayout.STOCK_ROWS && first + row < this.rows.size(); row++) {
            this.row(this.rows.get(first + row), list.x(), list.y() + row * OrderBoardLayout.ROW_HEIGHT);
        }
        this.scroll(OrderBoardLayout.STOCK_AREA, OrderBoardLayout.STOCK_ROWS, this.rows.size(), first, step -> {
            this.screen.ui().stockScroll = OrderBoardLayout.clampScroll(this.screen.ui().stockScroll + step, this.rows.size(),
                    OrderBoardLayout.STOCK_ROWS);
            this.screen.requestRebuild();
        });
    }

    private void buildPicker() {
        Component backTip = Component.translatable("gui.principiamagica.workshop.board.stock.picker.back.tooltip");
        this.iconButton(OrderBoardLayout.HEADER_BACK, "icon_back", backTip, true, () -> {
            this.screen.ui().stockPickerOpen = false;
            this.screen.ui().stockSelected = null;
            this.screen.requestRebuild();
        });

        OrderBoardLayout.Box cartouche = OrderBoardLayout.STOCK_PICK_SEARCH_CARTOUCHE;
        this.add(new GuiSpriteWidget(this.x(cartouche.x()), this.y(cartouche.y()), cartouche.width(), cartouche.height(),
                GuiStyles.sprite("cartouche")));
        OrderBoardLayout.Box searchBox = OrderBoardLayout.STOCK_PICK_SEARCH;
        SealSearchField search = this.screen.keep("stock.search", this.x(searchBox.x()), this.y(searchBox.y()),
                searchBox.width(), searchBox.height(), () -> this.pickerSearchField(searchBox));
        if (!search.getValue().equals(this.screen.ui().stockSearch)) {
            search.setValue(this.screen.ui().stockSearch);
        }
        this.add(search);

        OrderBoardLayout.Box grid = OrderBoardLayout.GRID;
        this.frame(grid);
        this.pickerCells.clear();
        for (int index = 0; index < OrderBoardLayout.gridCapacity(); index++) {
            int column = index % OrderBoardLayout.GRID_COLUMNS;
            int row = index / OrderBoardLayout.GRID_COLUMNS;
            OrderBoardCell cell = this.add(new OrderBoardCell(this.x(grid.x() + OrderBoardLayout.gridCellX(column)),
                    this.y(grid.y() + OrderBoardLayout.gridCellY(row)), OrderBoardLayout.SLOT, this::pickItem, this::scrollPickerBy));
            this.pickerCells.add(cell);
        }

        List<WorkshopSnapshot.CraftRow> entries = this.pickerEntries();
        int pickerRows = (entries.size() + OrderBoardLayout.GRID_COLUMNS - 1) / OrderBoardLayout.GRID_COLUMNS;
        int first = OrderBoardLayout.clampScroll(this.screen.ui().stockPickerScroll, pickerRows, OrderBoardLayout.GRID_ROWS);
        this.screen.ui().stockPickerScroll = first;
        this.scrollAt(OrderBoardLayout.GRID_AREA, OrderBoardLayout.GRID_BAR, OrderBoardLayout.GRID_ROWS, pickerRows, first, this::scrollPickerBy);

        ItemStack selected = this.screen.ui().stockSelected;
        int gridFirst = OrderBoardLayout.gridFirst(first, entries.size());
        for (int index = 0; index < this.pickerCells.size(); index++) {
            int entry = gridFirst + index;
            if (entry < entries.size()) {
                WorkshopSnapshot.CraftRow craft = entries.get(entry);
                this.pickerCells.get(index).show(craft.result(), craft.amount(), this.snapshot.unreachable() > 0,
                        CraftPage.same(craft.result(), selected), this.isFavourite(craft.result()));
            } else {
                this.pickerCells.get(index).show(ItemStack.EMPTY, 0, false, false, false);
            }
        }

        if (selected != null) {
            this.buildPickerSelected(selected);
        } else {
            Component hint = entries.isEmpty()
                    ? Component.translatable("gui.principiamagica.workshop.board.craft.no_match")
                    : Component.translatable("gui.principiamagica.workshop.board.stock.picker.hint");
            this.centredHint(OrderBoardLayout.CRAFT_HINT, hint);
        }
    }

    private void buildPickerSelected(ItemStack selected) {
        OrderBoardLayout.Box icon = OrderBoardLayout.SELECTED_ICON;
        this.add(new ItemIcon(this.x(icon.x()), this.y(icon.y()), OrderBoardLayout.SLOT, selected));
        Component name = selected.getHoverName();
        this.text(OrderBoardLayout.SELECTED_NAME, name, name);

        Optional<WorkshopSnapshot.StandingRow> existing = this.rows.stream()
                .filter(row -> ItemStack.isSameItemSameComponents(row.kind(), selected))
                .findFirst();
        Component info = existing.isPresent()
                ? Component.translatable("gui.principiamagica.workshop.board.stock.picker.existing", existing.get().amount())
                : Component.translatable("gui.principiamagica.workshop.board.stock.picker.new");
        this.text(OrderBoardLayout.SELECTED_STOCK, info, info, GuiStyles.TEXT_SECONDARY);

        this.iconButton(OrderBoardLayout.CLOSE_BUTTON, "icon_cancel",
                Component.translatable("gui.principiamagica.workshop.board.craft.close.tooltip"), true, () -> {
                    this.screen.ui().stockSelected = null;
                    this.screen.requestRebuild();
                });

        int amount = this.screen.ui().stockAddAmount;
        OrderBoardLayout.Box amountBox = OrderBoardLayout.SELECTED_AMOUNT;
        this.add(this.screen.keep("stock.add.amount", this.x(amountBox.x()), this.y(amountBox.y()), amountBox.width(), amountBox.height(),
                () -> this.addAmountField(amountBox, amount)));

        Component label = Component.translatable(existing.isPresent()
                ? "gui.principiamagica.workshop.board.stock.picker.update"
                : "gui.principiamagica.workshop.board.stock.picker.add");
        this.button(OrderBoardLayout.ORDER_BUTTON, label,
                Component.translatable("gui.principiamagica.workshop.board.stock.picker.add.tooltip"),
                ClientOrderBoard.owner() && amount >= 1,
                () -> {
                    this.screen.send(WorkshopAction.stockTarget(selected.copyWithCount(1), this.screen.ui().stockAddAmount));
                    this.screen.ui().stockPickerOpen = false;
                    this.screen.ui().stockSelected = null;
                    this.screen.requestRebuild();
                });
    }

    private AmountField addAmountField(OrderBoardLayout.Box box, int amount) {
        AmountField field = new AmountField(this.x(box.x()), this.y(box.y()), box.width(), box.height(),
                1, StockTarget.MAX_AMOUNT, amount, Component.translatable("gui.principiamagica.workshop.board.stock.field"),
                this.screen::isRebuilding, value -> {
                    this.screen.ui().stockAddAmount = value;
                    this.screen.requestRebuild();
                });
        field.setTooltip(Tooltip.create(Component.translatable("gui.principiamagica.workshop.board.stock.picker.amount.tooltip")));
        return field;
    }

    private SealSearchField pickerSearchField(OrderBoardLayout.Box box) {
        SealSearchField search = new SealSearchField(this.x(box.x()), this.y(box.y()), box.width(), box.height(),
                Component.translatable("gui.principiamagica.workshop.board.craft.search"));
        search.setBordered(false);
        search.setTextColor(GuiStyles.TEXT_PRIMARY);
        search.setTextShadow(false);
        search.setHint(Component.translatable("gui.principiamagica.workshop.board.craft.search.hint").withColor(GuiStyles.TEXT_SECONDARY));
        search.setValue(this.screen.ui().stockSearch);
        search.setTooltip(Tooltip.create(Component.translatable("gui.principiamagica.workshop.board.craft.search.tooltip")));
        search.setResponder(text -> {
            if (!this.screen.ui().stockSearch.equals(text)) {
                this.screen.ui().stockSearch = text;
                this.screen.ui().stockPickerScroll = 0;
                this.screen.requestRebuild();
            }
        });
        return search;
    }

    private List<WorkshopSnapshot.CraftRow> pickerEntries() {
        String query = this.screen.ui().stockSearch.trim().toLowerCase(Locale.ROOT);
        return this.snapshot.craftables().stream()
                .filter(row -> query.isEmpty() || row.result().getHoverName().getString().toLowerCase(Locale.ROOT).contains(query))
                .sorted(Comparator.comparingInt(row -> this.isFavourite(row.result()) ? 0 : 1))
                .toList();
    }

    private boolean isFavourite(ItemStack stack) {
        return this.snapshot.settings().favourites().stream().anyMatch(fav -> CraftPage.same(stack, fav));
    }

    private void pickItem(ItemStack stack) {
        if (CraftPage.same(stack, this.screen.ui().stockSelected)) {
            this.screen.ui().stockSelected = null;
            this.screen.requestRebuild();
            return;
        }
        this.screen.ui().stockSelected = stack.copyWithCount(1);
        int existing = this.rows.stream()
                .filter(row -> ItemStack.isSameItemSameComponents(row.kind(), stack))
                .mapToInt(WorkshopSnapshot.StandingRow::amount)
                .findFirst()
                .orElse(16);
        this.screen.ui().stockAddAmount = existing;
        this.screen.requestRebuild();
    }

    private void scrollPickerBy(int rows) {
        int pickerRows = (this.pickerEntries().size() + OrderBoardLayout.GRID_COLUMNS - 1) / OrderBoardLayout.GRID_COLUMNS;
        this.screen.ui().stockPickerScroll = OrderBoardLayout.clampScroll(this.screen.ui().stockPickerScroll + rows, pickerRows,
                OrderBoardLayout.GRID_ROWS);
        this.screen.requestRebuild();
    }

    private void row(WorkshopSnapshot.StandingRow row, int x, int y) {
        OrderBoardLayout.Box icon = OrderBoardLayout.stockIcon();
        this.add(new ItemIcon(this.x(x + icon.x()), this.y(y + icon.y()), OrderBoardLayout.SLOT, row.kind()));
        Component name = row.kind().getHoverName();

        Component stateLabel = this.statusLabel(row);
        int stateColor = switch (row.status()) {
            case PAUSED, NO_RECIPE, NO_DESTINATION, FULL -> GuiStyles.INSET_PROBLEM;
            default -> row.conflict() ? GuiStyles.INSET_PROBLEM : GuiStyles.INSET_SECONDARY;
        };

        Component rowTip = this.rowTooltip(row);
        OrderBoardLayout.Box nameBox = OrderBoardLayout.stockName();
        OrderBoardLayout.Box stateBox = OrderBoardLayout.stockState();
        this.textNoTooltip(new OrderBoardLayout.Box(x + nameBox.x(), y + nameBox.y(), nameBox.width(), nameBox.height()), name,
                row.conflict() ? GuiStyles.INSET_PROBLEM : GuiStyles.LIST_COLOR);
        this.textNoTooltip(new OrderBoardLayout.Box(x + stateBox.x(), y + stateBox.y(), stateBox.width(), stateBox.height()), stateLabel,
                stateColor);
        this.add(new TooltipAreaWidget(this.x(x), this.y(y), OrderBoardLayout.stockField().x(), OrderBoardLayout.ROW_HEIGHT, rowTip));

        OrderBoardLayout.Box field = OrderBoardLayout.stockField();
        int fieldX = this.x(x + field.x());
        int fieldY = this.y(y + field.y());
        String key = "stock " + row.kind().getItem().toString() + " " + row.kind().getComponents().hashCode();
        StockField amount = this.add(this.screen.keep(key, fieldX, fieldY, field.width(), field.height(),
                () -> this.stockField(fieldX, fieldY, row)));
        amount.show(row.amount());
        amount.active = ClientOrderBoard.owner();
        amount.setTooltip(Tooltip.create(this.fieldTooltip()));

        OrderBoardLayout.Box remove = OrderBoardLayout.stockRemove();
        boolean owner = ClientOrderBoard.owner();
        Component removeTip = owner
                ? Component.translatable("gui.principiamagica.workshop.board.stock.remove.tooltip")
                : Component.translatable("gui.principiamagica.workshop.board.refused.not_owner");
        this.iconButton(new OrderBoardLayout.Box(x + remove.x(), y + remove.y(), remove.width(), remove.height()),
                "icon_cancel", removeTip, owner, () -> this.screen.send(WorkshopAction.stockTarget(row.kind().copyWithCount(1), 0)));
    }

    private Component statusLabel(WorkshopSnapshot.StandingRow row) {
        Component base = switch (row.status()) {
            case PAUSED -> Component.translatable("gui.principiamagica.workshop.board.stock.status.paused");
            case NO_RECIPE -> Component.translatable("gui.principiamagica.workshop.board.stock.status.no_recipe");
            case NO_DESTINATION -> Component.translatable("gui.principiamagica.workshop.board.stock.status.no_destination");
            case FULL -> Component.translatable("gui.principiamagica.workshop.board.stock.status.full", row.current(), row.amount());
            case CRAFTING -> row.making().isPresent()
                    ? makingLabel(row.making().get())
                    : Component.translatable("gui.principiamagica.workshop.board.stock.status.crafting", row.current(), row.amount());
            case ENOUGH -> Component.translatable("gui.principiamagica.workshop.board.stock.status.enough", row.current(), row.amount());
            case MISSING -> Component.translatable("gui.principiamagica.workshop.board.stock.status.missing",
                    Math.max(0, row.amount() - row.current()), row.current(), row.amount());
        };
        if (row.conflict()) {
            return Component.translatable("gui.principiamagica.workshop.board.stock.status.conflict", base);
        }
        return base;
    }

    private Component rowTooltip(WorkshopSnapshot.StandingRow row) {
        Component tip = Component.empty().append(row.kind().getHoverName());
        if (row.current() < 0) {
            tip = tip.copy().append("\n").append(Component.translatable("gui.principiamagica.workshop.board.stock.status.paused.tooltip"));
        } else {
            tip = tip.copy().append("\n").append(Component.translatable("gui.principiamagica.workshop.board.stock.amount.tooltip",
                    row.current(), row.amount()));
            if (row.onWay() > 0) {
                tip = tip.copy().append("\n").append(Component.translatable("gui.principiamagica.workshop.board.stock.on_way", row.onWay()));
            }
        }
        if (row.status() == WorkshopSnapshot.StandingRow.Status.NO_RECIPE) {
            tip = tip.copy().append("\n").append(Component.translatable("gui.principiamagica.workshop.board.stock.status.no_recipe.tooltip"));
        }
        if (row.status() == WorkshopSnapshot.StandingRow.Status.NO_DESTINATION) {
            tip = tip.copy().append("\n").append(Component.translatable("gui.principiamagica.workshop.board.stock.status.no_destination.tooltip"));
        }
        if (row.status() == WorkshopSnapshot.StandingRow.Status.FULL) {
            tip = tip.copy().append("\n").append(Component.translatable("gui.principiamagica.workshop.board.stock.status.full.tooltip"));
        }
        if (row.making().isPresent()) {
            tip = tip.copy().append("\n").append(makingSentence(row.making().get()));
        }
        if (row.conflict()) {
            tip = tip.copy().append("\n").append(this.conflictWarning());
        }
        return tip;
    }

    private Component conflictWarning() {
        String names = this.conflicts.stream()
                .map(group -> group.stream().map(stack -> stack.getHoverName().getString()).collect(Collectors.joining(", ")))
                .collect(Collectors.joining("; "));
        return Component.translatable("gui.principiamagica.workshop.board.stock.conflict", names);
    }

    private static Component makingLabel(WorkshopSnapshot.StandingRow.Making making) {
        int count = making.progress().collected();
        int total = making.progress().needed();
        return switch (making.state()) {
            case COLLECTING, CRAFTING -> QueuePage.countedLabel(making.state(), count, total);
            default -> Component.translatable(QueuePage.shortKey(OrderAccounting.State.RETURNING), count);
        };
    }

    private static Component makingSentence(WorkshopSnapshot.StandingRow.Making making) {
        int count = making.progress().collected();
        int total = making.progress().needed();
        return switch (making.state()) {
            case COLLECTING -> Component.translatable("message.principiamagica.workshop.order.collecting_of", count, total);
            case CRAFTING -> Component.translatable("message.principiamagica.workshop.order.crafting_of", count, total);
            default -> Component.translatable(total > 0 ? "message.principiamagica.workshop.order.returning_full"
                    : "message.principiamagica.workshop.order.returning", count);
        };
    }

    private StockField stockField(int x, int y, WorkshopSnapshot.StandingRow row) {
        ItemStack kind = row.kind().copyWithCount(1);
        OrderBoardLayout.Box field = OrderBoardLayout.stockField();
        return new StockField(Minecraft.getInstance().font, x, y, field.width(), field.height(),
                Component.translatable("gui.principiamagica.workshop.board.stock.field"), StockTarget.MAX_AMOUNT, row.amount(),
                this.screen::isRebuilding, typed -> this.commit(kind, typed));
    }

    private void commit(ItemStack kind, int typed) {
        Optional<WorkshopSnapshot.StandingRow> now = ClientOrderBoard.snapshot().flatMap(board -> board.standing().stream()
                .filter(target -> ItemStack.isSameItemSameComponents(target.kind(), kind)).findFirst());
        if (now.isEmpty() || !ClientOrderBoard.owner() || now.get().amount() == typed) {
            return;
        }
        this.screen.send(WorkshopAction.stockTarget(kind, typed));
    }

    private Component fieldTooltip() {
        if (!ClientOrderBoard.owner()) {
            return Component.translatable("gui.principiamagica.workshop.board.refused.not_owner");
        }
        return Component.translatable("gui.principiamagica.workshop.board.stock.field.tooltip");
    }
}
