// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.principiamagica.client.gui.AmountField;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.Plurals;
import com.klikli_dev.principiamagica.content.golem.workshop.board.PlanPreview;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopPreview;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The Craft tab: a searchable, scrolling grid of what the workshop makes, favourites first, each with the stock the workshop counts for it. The
 * order panel beside it shows the selected item: its stock, the amount to order, the order button, and the favourite toggle. Missing
 * ingredients do not block an order: the order waits for them, and the Orders tab says what is missing.
 * <p>
 * An item is one stack with its components: a potion or an enchanted item is a different craftable from the plain item, so the selection, the
 * favourites, the stock and the order all compare the item and its components, see {@link ItemStack#isSameItemSameComponents}.
 * <p>
 * The grid's cells are kept while the search changes, so the search field keeps its focus; a click on a cell requests a rebuild for the panel.
 */
final class CraftPage extends BoardPage {

    private final WorkshopSnapshot snapshot;
    private final List<OrderBoardCell> cells = new ArrayList<>();
    private final List<ItemStack> favourites;

    CraftPage(OrderBoardScreen screen, ContentRect bounds, StyleContext style, WorkshopSnapshot snapshot) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.workshop.board.tab.craft"), GuiStyles.sprite("icon_craft"));
        this.snapshot = snapshot;
        this.favourites = List.copyOf(snapshot.settings().favourites());

        // The tree of a plan takes the whole page
        if (screen.ui().planOpen && this.buildTree()) {
            return;
        }

        this.buildSearch();
        this.cutNotice();
        this.buildGrid();
        this.buildOrderPanel();
        if (this.entries().isEmpty()) {
            this.noRecipes();
        }
        this.refresh();
    }

    /**
     * The tree of the selected craftable's plan, with the button back. While the answer for the amount is on its way, the page says so.
     *
     * @return false when there is no tree to show, so the grid is shown
     */
    private boolean buildTree() {
        ItemStack selected = this.screen.ui().selected;
        if (selected == null || this.craftRow(selected) == null) {
            this.screen.ui().planOpen = false;
            return false;
        }

        int amount = this.screen.ui().amount;
        Optional<WorkshopPreview> preview = this.answered(selected, amount);
        Optional<PlanPreview> plan = preview.flatMap(WorkshopPreview::plan).filter(found -> !found.tree().isEmpty());
        if (preview.isPresent() && plan.isEmpty()) {
            this.screen.ui().planOpen = false;
            return false;
        }

        this.screen.wantPreview(selected, amount);
        this.button(OrderBoardLayout.TREE_BACK, Component.translatable("gui.principiamagica.workshop.board.plan.back"),
                Component.translatable("gui.principiamagica.workshop.board.plan.back.tooltip"), true, () -> {
                    this.screen.ui().planOpen = false;
                    this.screen.requestRebuild();
                });
        if (plan.isEmpty()) {
            Component waiting = Component.translatable("gui.principiamagica.workshop.board.preview.waiting");
            this.text(OrderBoardLayout.TREE_TITLE, waiting, waiting);
            return true;
        }

        PlanViews.tree(this, Component.translatable("gui.principiamagica.workshop.board.plan.title", preview.get().amount(), selected.getHoverName()),
                plan.get());
        this.blocker(plan.get());
        return true;
    }

    /**
     * @return the server's answer for the item and amount, if it has arrived
     */
    private Optional<WorkshopPreview> answered(ItemStack item, int amount) {
        return ClientOrderBoard.answer()
                .filter(answer -> same(answer.item(), item) && answer.requested() == amount)
                .map(ClientOrderBoard.Answer::preview);
    }

    /**
     * The status line of a plan that cannot start now: short, with the full sentence in the tooltip.
     */
    private void blocker(PlanPreview plan) {
        if (plan.blocker() != PlanPreview.Blocker.NONE) {
            this.waits(PlanViews.blocker(plan.blocker()), PlanViews.blockerTooltip(plan.blocker()));
        }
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
        search.setHint(Component.translatable("gui.principiamagica.workshop.board.craft.search.hint"));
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
                    this.y(grid.y() + OrderBoardLayout.gridCellY(row)), OrderBoardLayout.SLOT, this::pick, this::scrollBy));
            this.cells.add(cell);
        }
        int rows = this.rows();
        int first = OrderBoardLayout.clampScroll(this.screen.ui().craftScroll, rows, OrderBoardLayout.GRID_ROWS);
        this.scroll(OrderBoardLayout.GRID_AREA, OrderBoardLayout.GRID_ROWS, rows, first, this::scrollBy);
    }

    /**
     * @return how many rows of the grid the entries fill, for the scroll
     */
    private int rows() {
        return (this.entries().size() + OrderBoardLayout.GRID_COLUMNS - 1) / OrderBoardLayout.GRID_COLUMNS;
    }

    private void buildOrderPanel() {
        OrderBoardLayout.Box panel = OrderBoardLayout.ORDER_PANEL;
        ItemStack selected = this.screen.ui().selected;
        WorkshopSnapshot.CraftRow row = selected == null ? null : this.craftRow(selected);
        this.screen.wantPreview(row == null ? ItemStack.EMPTY : selected, this.screen.ui().amount);
        if (row == null) {
            Component none = Component.translatable("gui.principiamagica.workshop.board.craft.none");
            this.text(new OrderBoardLayout.Box(panel.x(), panel.y(), panel.width(), OrderBoardLayout.TEXT_HEIGHT), none, none);
            return;
        }

        Component name = row.result().getHoverName();
        this.text(new OrderBoardLayout.Box(panel.x(), panel.y(), panel.width(), OrderBoardLayout.TEXT_HEIGHT), name, name);

        Component stockText = this.stockText(row.amount());
        Component stockTooltip = this.snapshot.unreachable() > 0
                ? Component.translatable("gui.principiamagica.workshop.board.craft.stock.partial.tooltip")
                : stockText;
        this.text(new OrderBoardLayout.Box(panel.x(), panel.y() + 12, panel.width(), OrderBoardLayout.TEXT_HEIGHT), stockText, stockTooltip);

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
                () -> this.screen.send(WorkshopAction.placeOrder(selected.copyWithCount(1), this.screen.ui().amount, Optional.empty(),
                        this.screen.ui().toPlayer)));

        boolean favourite = this.isFavourite(selected);
        this.iconButton(panel.x() + panel.width() - OrderBoardLayout.SLOT, panel.y() + 62,
                favourite ? "icon_favourite" : "icon_favourite_off",
                Component.translatable(favourite ? "gui.principiamagica.workshop.board.craft.unfavourite" : "gui.principiamagica.workshop.board.craft.favourite"),
                true, () -> this.screen.send(WorkshopAction.favourite(selected.copyWithCount(1), !favourite)));

        this.text(new OrderBoardLayout.Box(panel.x(), panel.y() + 62, panel.width() - OrderBoardLayout.SLOT - 4, OrderBoardLayout.TEXT_HEIGHT),
                Component.translatable("gui.principiamagica.workshop.board.craft.favourite.label"),
                Component.translatable("gui.principiamagica.workshop.board.craft.favourite.label.tooltip"));

        boolean toPlayer = this.screen.ui().toPlayer;
        this.button(new OrderBoardLayout.Box(panel.x(), panel.y() + 80, panel.width(), OrderBoardLayout.BUTTON_HEIGHT),
                Component.translatable(toPlayer ? "gui.principiamagica.workshop.board.craft.to_player.on"
                        : "gui.principiamagica.workshop.board.craft.to_player.off"),
                Component.translatable("gui.principiamagica.workshop.board.craft.to_player.tooltip"), true, () -> {
                    this.screen.ui().setToPlayer(!this.screen.ui().toPlayer);
                    this.screen.requestRebuild();
                });

        this.preview(selected, amount);
    }

    /**
     * The ingredient preview under the grid: what the selected craftable's crafts make, and the ingredients they need, each with the workshop's
     * stock. It shows the answer to the request for this item and amount; until that answer comes, the line says the ingredients are counted.
     */
    private void preview(ItemStack selected, int amount) {
        OrderBoardLayout.Box head = OrderBoardLayout.PREVIEW_HEAD;
        Optional<WorkshopPreview> answer = this.answered(selected, amount);
        if (answer.isEmpty()) {
            Component waiting = Component.translatable("gui.principiamagica.workshop.board.preview.waiting");
            this.text(head, waiting, waiting);
            return;
        }

        WorkshopPreview preview = answer.get();
        switch (preview.status()) {
            case READY -> {
                // A plan in steps takes the place of the ingredients; a hint alone leaves them
                Optional<PlanPreview> plan = preview.plan().filter(found -> found.blocker() != PlanPreview.Blocker.NEEDS_PARTS);
                if (plan.isPresent()) {
                    PlanViews.summary(this, plan.get());
                    this.blocker(plan.get());
                } else {
                    this.ingredients(preview);
                }
            }
            case NO_CRAFTER -> {
                Component text = Component.translatable("gui.principiamagica.workshop.board.preview.no_crafter");
                this.text(head, text, text);
                this.waits(Component.translatable("gui.principiamagica.workshop.board.preview.no_crafter_wait"));
            }
            case NO_RECIPE -> this.hint(head, "gui.principiamagica.workshop.board.preview.no_recipe");
            case LIMITED -> this.hint(head, "gui.principiamagica.workshop.board.preview.limited");
            case REFUSED -> this.hint(head, "gui.principiamagica.workshop.board.preview.refused");
            case NO_BOARD, NO_WORKSHOP -> this.hint(head, "gui.principiamagica.workshop.board.preview.unavailable");
        }
    }

    private void hint(OrderBoardLayout.Box head, String key) {
        Component text = Component.translatable(key);
        this.text(head, text, text);
    }

    /**
     * The crafts and the ingredients of a ready preview: a line of what the crafts make, then a scrolling grid of the ingredients. An ingredient
     * the workshop lacks is marked in the warning colour, and the status line says the order waits for it, unless a refusal is shown there.
     */
    private void ingredients(WorkshopPreview preview) {
        OrderBoardLayout.Box head = OrderBoardLayout.PREVIEW_HEAD;
        Component summary = Plurals.of("gui.principiamagica.workshop.board.preview.crafts", preview.crafts(), preview.amount());
        this.text(head, summary, Component.translatable("gui.principiamagica.workshop.board.preview.tooltip"));

        List<WorkshopPreview.Row> rows = preview.ingredients();
        int columns = OrderBoardLayout.GRID_COLUMNS;
        int total = (rows.size() + columns - 1) / columns;
        int first = OrderBoardLayout.clampScroll(this.screen.ui().previewScroll, total, OrderBoardLayout.PREVIEW_ROWS);
        this.screen.ui().previewScroll = first;

        OrderBoardLayout.Box area = OrderBoardLayout.PREVIEW_AREA;
        for (int index = 0; index < OrderBoardLayout.PREVIEW_ROWS * columns; index++) {
            int column = index % columns;
            int row = index / columns;
            int entry = first * columns + index;
            IngredientCell cell = this.add(new IngredientCell(this.x(area.x() + OrderBoardLayout.gridCellX(column)),
                    this.y(area.y() + OrderBoardLayout.gridCellY(row)), OrderBoardLayout.SLOT));
            cell.show(entry < rows.size() ? rows.get(entry) : null);
        }
        this.scroll(area, OrderBoardLayout.PREVIEW_ROWS, total, first, step -> {
            this.screen.ui().previewScroll = OrderBoardLayout.clampScroll(this.screen.ui().previewScroll + step, total,
                    OrderBoardLayout.PREVIEW_ROWS);
            this.screen.requestRebuild();
        });

        boolean missing = rows.stream().anyMatch(row -> row.missing() > 0);
        if (!preview.machine().isEmpty() && !preview.marked()) {
            this.waits(Component.translatable("gui.principiamagica.workshop.board.preview.machine_unmarked", preview.machine().getHoverName()));
        } else if (preview.plan().isPresent()) {
            this.blocker(preview.plan().get());
        } else if (missing) {
            this.waits(Component.translatable("gui.principiamagica.workshop.board.preview.missing_wait"));
        }
    }

    /**
     * The line that says the order waits, on the status line; a refusal of the last action keeps the line, so it is not covered.
     */
    private void waits(Component text) {
        this.waits(text, text);
    }

    private void waits(Component text, Component tooltip) {
        if (this.screen.refusal() == null && !this.snapshot.info().asleep()) {
            this.text(OrderBoardLayout.STATUS, text, tooltip);
        }
    }

    /**
     * The stock line: counting until the workshop's first scan is done, never a zero before it; with containers not loaded, at least the number.
     *
     * @param amount the stock the snapshot holds, or -1 while counting
     */
    private Component stockText(int amount) {
        if (amount < 0) {
            return Component.translatable("gui.principiamagica.workshop.board.craft.counting");
        }
        return this.snapshot.unreachable() > 0
                ? Component.translatable("gui.principiamagica.workshop.board.craft.stock.at_least", amount)
                : Component.translatable("gui.principiamagica.workshop.board.craft.stock", amount);
    }

    /**
     * The notice under the search when the grid lists only part of what the workshop makes; the search finds the rest.
     */
    private void cutNotice() {
        int cut = this.snapshot.craftablesCut();
        if (cut <= 0) {
            return;
        }

        int shown = this.snapshot.craftables().size();
        Component notice = Component.translatable("gui.principiamagica.workshop.board.craft.cut", shown, shown + cut);
        this.text(OrderBoardLayout.NOTE, notice, notice);
    }

    /**
     * The amount field of the order panel. It is kept across rebuilds. A typed amount is committed when the typing pauses, on Enter, when the field
     * is left, and before a click elsewhere, so the order and the preview always take the amount the field shows.
     */
    private AmountField amountField(int amount) {
        OrderBoardLayout.Box panel = OrderBoardLayout.ORDER_PANEL;
        AmountField field = new AmountField(this.x(panel.x()), this.y(panel.y() + 40), 40, OrderBoardLayout.BUTTON_HEIGHT,
                OrderBoardUi.MIN_AMOUNT, OrderBoardUi.MAX_AMOUNT, amount, Component.translatable("gui.principiamagica.workshop.board.craft.amount"),
                this.screen::isRebuilding, value -> {
                    this.screen.ui().amount = value;
                    this.screen.requestRebuild();
                });
        field.setTooltip(Tooltip.create(Component.translatable("gui.principiamagica.workshop.board.craft.amount.tooltip")));
        return field;
    }

    /**
     * The hint under the grid when the workshop makes nothing yet, or when the search has no match. An asleep workshop may make things that are not
     * known while it sleeps, so it says that instead of that it makes nothing.
     */
    private void noRecipes() {
        OrderBoardLayout.Box grid = OrderBoardLayout.GRID;
        Component hint;
        if (!this.snapshot.craftables().isEmpty()) {
            hint = Component.translatable("gui.principiamagica.workshop.board.craft.no_match");
        } else if (this.snapshot.info().asleep()) {
            hint = Component.translatable("gui.principiamagica.workshop.board.craft.asleep");
        } else {
            hint = Component.translatable("gui.principiamagica.workshop.board.craft.no_recipes");
        }
        this.hint(new OrderBoardLayout.Box(grid.x(), grid.bottom() + 4, OrderBoardLayout.CONTENT.width(), 2 * OrderBoardLayout.TEXT_HEIGHT), hint);
    }

    /**
     * The craftables the search allows, favourites first, then the rest in the server's order. Bounded by the snapshot.
     */
    List<WorkshopSnapshot.CraftRow> entries() {
        String query = this.screen.ui().search.trim().toLowerCase(Locale.ROOT);
        return this.snapshot.craftables().stream()
                .filter(row -> query.isEmpty() || row.result().getHoverName().getString().toLowerCase(Locale.ROOT).contains(query))
                .sorted(Comparator.comparingInt(row -> this.isFavourite(row.result()) ? 0 : 1))
                .toList();
    }

    /**
     * Shows the entries of the grid, from the scroll, in the cells. Used by the search, the scroll and the first build.
     */
    void refresh() {
        List<WorkshopSnapshot.CraftRow> entries = this.entries();
        ItemStack selected = this.screen.ui().selected;
        int first = OrderBoardLayout.gridFirst(this.screen.ui().craftScroll, entries.size());
        boolean partial = this.snapshot.unreachable() > 0;
        for (int index = 0; index < this.cells.size(); index++) {
            int entry = first + index;
            if (entry < entries.size()) {
                WorkshopSnapshot.CraftRow row = entries.get(entry);
                this.cells.get(index).show(row.result(), row.amount(), partial, same(row.result(), selected), this.isFavourite(row.result()));
            } else {
                this.cells.get(index).show(ItemStack.EMPTY, 0, false, false, false);
            }
        }
    }

    private void pick(ItemStack stack) {
        this.screen.ui().selected = stack.copyWithCount(1);
        this.screen.ui().amount = Math.max(1, this.screen.ui().amount);
        this.screen.ui().previewScroll = 0;
        this.screen.ui().planOpen = false;
        this.screen.requestRebuild();
    }

    /**
     * A wheel step over the grid scrolls it by rows; the board is rebuilt so the cells and the bar show the new rows.
     */
    private void scrollBy(int rows) {
        this.screen.ui().craftScroll = OrderBoardLayout.clampScroll(this.screen.ui().craftScroll + rows, this.rows(), OrderBoardLayout.GRID_ROWS);
        this.screen.requestRebuild();
    }

    private boolean isFavourite(ItemStack stack) {
        return this.favourites.stream().anyMatch(favourite -> same(stack, favourite));
    }

    /**
     * @return whether the two stacks are the same item with the same components; a null stack is never the same
     */
    static boolean same(ItemStack stack, @Nullable ItemStack other) {
        return other != null && ItemStack.isSameItemSameComponents(stack, other);
    }

    private WorkshopSnapshot.CraftRow craftRow(ItemStack item) {
        return this.snapshot.craftables().stream().filter(row -> same(row.result(), item)).findFirst().orElse(null);
    }
}
