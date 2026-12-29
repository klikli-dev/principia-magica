// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.principiamagica.client.gui.AmountField;
import com.klikli_dev.principiamagica.client.gui.ChoiceSwitch;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.client.gui.SealSearchField;
import com.klikli_dev.principiamagica.content.Plurals;
import com.klikli_dev.principiamagica.content.golem.workshop.board.PlanPreview;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopPreview;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The Craft tab: a searchable, scrolling grid of what the workshop makes, favourites first. With nothing selected, the lower area shows the queue
 * of waiting items and open orders. With an item selected, the lower area shows its stock, the amount to order, the destination switch, and its
 * 9-cell ingredient strip.
 * <p>
 * An item is one stack with its components: a potion or an enchanted item is a different craftable from the plain item, so the selection, the
 * favourites, the stock and the order all compare the item and its components, see {@link ItemStack#isSameItemSameComponents}.
 */
final class CraftPage extends BoardPage {

    private final WorkshopSnapshot snapshot;
    private final List<OrderBoardCell> cells = new ArrayList<>();
    private final List<ItemStack> favourites;

    CraftPage(OrderBoardScreen screen, ContentRect bounds, StyleContext style, WorkshopSnapshot snapshot) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.workshop.board.tab.craft"), GuiStyles.sprite("icon_craft"));
        this.snapshot = snapshot;
        this.favourites = List.copyOf(snapshot.settings().favourites());
    }

    @Override
    void build() {
        if (this.screen.ui().planOpen && this.buildTree()) {
            return;
        }

        this.buildSearch();
        this.buildGrid();
        ItemStack selected = this.screen.ui().selected;
        if (selected != null && this.craftRow(selected) != null) {
            this.buildSelected(selected);
        } else {
            this.screen.ui().selected = null;
            if (this.entries().isEmpty()) {
                this.noRecipes();
                if (!this.snapshot.active().isEmpty() || !ClientOrderBoard.records().isEmpty()) {
                    QueuePage.build(this, this.snapshot);
                }
            } else {
                QueuePage.build(this, this.snapshot);
            }
        }
        this.refresh();
    }

    /**
     * The tree of the selected craftable's plan, with the back icon button and cartouche title. While the answer for the amount is on its way,
     * the cartouche says so.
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
        Component backTip = Component.translatable("gui.principiamagica.workshop.board.plan.back.tooltip");
        this.iconButton(OrderBoardLayout.TREE_BACK, "icon_back", backTip, true, () -> {
            this.screen.ui().planOpen = false;
            this.screen.requestRebuild();
        });
        if (plan.isEmpty()) {
            Component waiting = Component.translatable("gui.principiamagica.workshop.board.preview.waiting");
            this.cartouche(OrderBoardLayout.TREE_TITLE, waiting, waiting);
            return true;
        }

        PlanViews.tree(this, Component.translatable("gui.principiamagica.workshop.board.plan.title",
                selected.getHoverName(), preview.get().amount()), plan.get());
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
     * The borderless search field kept inside the cartouche across rebuilds, so its text, cursor and focus survive snapshot updates.
     */
    private void buildSearch() {
        OrderBoardLayout.Box cartouche = OrderBoardLayout.SEARCH_CARTOUCHE;
        this.add(new GuiSpriteWidget(this.x(cartouche.x()), this.y(cartouche.y()), cartouche.width(), cartouche.height(),
                GuiStyles.sprite("cartouche")));
        OrderBoardLayout.Box box = OrderBoardLayout.SEARCH;
        SealSearchField search = this.screen.keep("craft.search", this.x(box.x()), this.y(box.y()), box.width(), box.height(), () -> this.searchField(box));
        if (!search.getValue().equals(this.screen.ui().search)) {
            search.setValue(this.screen.ui().search);
        }
        this.add(search);
    }

    private SealSearchField searchField(OrderBoardLayout.Box box) {
        SealSearchField search = new SealSearchField(this.x(box.x()), this.y(box.y()), box.width(), box.height(),
                Component.translatable("gui.principiamagica.workshop.board.craft.search"));
        search.setBordered(false);
        search.setTextColor(GuiStyles.TEXT_PRIMARY);
        search.setTextShadow(false);
        search.setHint(Component.translatable("gui.principiamagica.workshop.board.craft.search.hint").withColor(GuiStyles.TEXT_SECONDARY));
        search.setValue(this.screen.ui().search);
        search.setTooltip(Tooltip.create(Component.translatable("gui.principiamagica.workshop.board.craft.search.tooltip")));
        search.setResponder(this.screen::search);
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
        this.scrollAt(OrderBoardLayout.GRID_AREA, OrderBoardLayout.GRID_BAR, OrderBoardLayout.GRID_ROWS, rows, first, this::scrollBy);
    }

    /**
     * @return how many rows of the grid the entries fill, for the scroll
     */
    private int rows() {
        return (this.entries().size() + OrderBoardLayout.GRID_COLUMNS - 1) / OrderBoardLayout.GRID_COLUMNS;
    }

    private void buildSelected(ItemStack selected) {
        WorkshopSnapshot.CraftRow row = this.craftRow(selected);
        this.screen.wantPreview(selected, this.screen.ui().amount);

        OrderBoardLayout.Box icon = OrderBoardLayout.SELECTED_ICON;
        this.add(new ItemIcon(this.x(icon.x()), this.y(icon.y()), OrderBoardLayout.SLOT, row.result()));
        Component name = row.result().getHoverName();
        this.text(OrderBoardLayout.SELECTED_NAME, name, name);

        Component stockText = this.stockText(row.amount());
        Component stockTooltip = this.snapshot.unreachable() > 0
                ? Component.translatable("gui.principiamagica.workshop.board.craft.unreachable", this.snapshot.unreachable())
                : stockText;
        this.text(OrderBoardLayout.SELECTED_STOCK, stockText, stockTooltip, GuiStyles.TEXT_SECONDARY);

        boolean favourite = this.isFavourite(selected);
        this.iconButton(OrderBoardLayout.FAVOURITE_BUTTON, favourite ? "icon_favourite" : "icon_favourite_off",
                Component.translatable(favourite ? "gui.principiamagica.workshop.board.craft.unfavourite"
                        : "gui.principiamagica.workshop.board.craft.favourite"),
                true, () -> this.screen.send(WorkshopAction.favourite(selected.copyWithCount(1), !favourite)));
        this.iconButton(OrderBoardLayout.CLOSE_BUTTON, "icon_cancel",
                Component.translatable("gui.principiamagica.workshop.board.craft.close.tooltip"), true, this::closeSelection);

        int amount = this.screen.ui().amount;
        OrderBoardLayout.Box amountBox = OrderBoardLayout.SELECTED_AMOUNT;
        this.add(this.screen.keep("craft.amount", this.x(amountBox.x()), this.y(amountBox.y()), amountBox.width(), amountBox.height(),
                () -> this.amountField(amount)));

        this.button(OrderBoardLayout.ORDER_BUTTON, Component.translatable("gui.principiamagica.workshop.board.craft.order"),
                Component.translatable("gui.principiamagica.workshop.board.craft.order.tooltip"), amount >= 1,
                () -> this.order(selected));

        boolean toPlayer = this.screen.ui().toPlayer;
        OrderBoardLayout.Box sw = OrderBoardLayout.TO_PLAYER_SWITCH;
        Component swTip = Component.translatable(toPlayer
                ? "gui.principiamagica.workshop.board.craft.to_player.on.tooltip"
                : "gui.principiamagica.workshop.board.craft.to_player.off.tooltip");
        this.add(new ChoiceSwitch(this.x(sw.x()), this.y(sw.y()),
                GuiStyles.sprite("icon_delivery"), GuiStyles.sprite("icon_to_player"),
                toPlayer, true,
                Component.translatable("gui.principiamagica.workshop.board.craft.to_player.narration"),
                swTip,
                next -> {
                    this.screen.ui().setToPlayer(next);
                    this.screen.requestRebuild();
                }));

        this.preview(selected, amount);
    }

    /**
     * Sends the order, remembering it so the screen can close the selection when the server accepts it.
     */
    private void order(ItemStack selected) {
        Set<UUID> knownIds = this.snapshot.active().stream().map(WorkshopSnapshot.OrderRow::id).collect(Collectors.toSet());
        int requested = this.screen.ui().amount;
        // The server rounds the requested amount up to whole crafts: remember the rounded amount the preview named, so the
        // accepted order is recognized and the selection closes.
        int pending = this.answered(selected, requested).map(WorkshopPreview::amount).orElse(requested);
        this.screen.pendingOrder(selected, pending, this.screen.ui().toPlayer, knownIds);
        this.screen.send(WorkshopAction.placeOrder(selected.copyWithCount(1), requested, Optional.empty(),
                this.screen.ui().toPlayer));
    }

    private void closeSelection() {
        this.screen.ui().selected = null;
        this.screen.ui().planOpen = false;
        this.screen.refusalCleared();
        this.screen.requestRebuild();
    }

    /**
     * The ingredient preview under the selected item: fills the 9-cell strip (missing first, then in-stock) and records the status line.
     */
    private void preview(ItemStack selected, int amount) {
        Optional<WorkshopPreview> answer = this.answered(selected, amount);
        if (answer.isEmpty()) {
            this.emptyStrip();
            Component waiting = Component.translatable("gui.principiamagica.workshop.board.preview.waiting");
            this.screen.idleStatus(waiting);
            return;
        }

        WorkshopPreview preview = answer.get();
        switch (preview.status()) {
            case READY -> {
                Optional<PlanPreview> plan = preview.plan().filter(found -> found.blocker() != PlanPreview.Blocker.NEEDS_PARTS);
                if (plan.isPresent()) {
                    PlanViews.summary(this, plan.get());
                    this.screen.idleStatus(Component.translatable("gui.principiamagica.workshop.board.plan.steps_crafts",
                            plan.get().steps(), plan.get().crafts()));
                    this.blocker(plan.get());
                } else {
                    this.ingredients(preview);
                }
            }
            case NO_CRAFTER -> {
                this.emptyStrip();
                this.waits(Component.translatable("gui.principiamagica.workshop.board.preview.no_crafter"));
            }
            case NO_RECIPE -> {
                this.emptyStrip();
                this.waits(Component.translatable("gui.principiamagica.workshop.board.preview.no_recipe"));
            }
            case LIMITED -> {
                this.emptyStrip();
                this.waits(Component.translatable("gui.principiamagica.workshop.board.preview.limited"));
            }
            case REFUSED -> {
                this.emptyStrip();
                this.waits(Component.translatable("gui.principiamagica.workshop.board.preview.refused"));
            }
            case NO_BOARD, NO_WORKSHOP -> {
                this.emptyStrip();
                this.waits(Component.translatable("gui.principiamagica.workshop.board.preview.unavailable"));
            }
        }
    }

    private void emptyStrip() {
        OrderBoardLayout.Box strip = OrderBoardLayout.INGREDIENT_FRAME;
        this.frame(strip);
        for (int index = 0; index < OrderBoardLayout.INGREDIENT_CELLS; index++) {
            IngredientCell cell = this.add(new IngredientCell(
                    this.x(strip.x() + OrderBoardLayout.ingredientCellX(index)),
                    this.y(strip.y() + OrderBoardLayout.ingredientCellY()),
                    OrderBoardLayout.SLOT));
            cell.show(null);
        }
    }

    private void ingredients(WorkshopPreview preview) {
        this.screen.idleStatus(Plurals.of("gui.principiamagica.workshop.board.preview.crafts", preview.crafts(), preview.amount()));

        List<WorkshopPreview.Row> ordered = new ArrayList<>();
        for (WorkshopPreview.Row r : preview.ingredients()) {
            if (r.missing() > 0) {
                ordered.add(r);
            }
        }
        for (WorkshopPreview.Row r : preview.ingredients()) {
            if (r.missing() <= 0) {
                ordered.add(r);
            }
        }

        OrderBoardLayout.Box strip = OrderBoardLayout.INGREDIENT_FRAME;
        this.frame(strip);
        int total = ordered.size();
        int shown = OrderBoardLayout.shownIngredients(total);
        int overflow = OrderBoardLayout.overflowIngredients(total);
        for (int index = 0; index < OrderBoardLayout.INGREDIENT_CELLS; index++) {
            IngredientCell cell = this.add(new IngredientCell(
                    this.x(strip.x() + OrderBoardLayout.ingredientCellX(index)),
                    this.y(strip.y() + OrderBoardLayout.ingredientCellY()),
                    OrderBoardLayout.SLOT));
            if (index < shown) {
                cell.show(ordered.get(index));
            } else if (overflow > 0 && index == OrderBoardLayout.INGREDIENT_CELLS - 1) {
                StringBuilder rest = new StringBuilder();
                for (int i = shown; i < total; i++) {
                    if (i > shown) {
                        rest.append("\n");
                    }
                    WorkshopPreview.Row r = ordered.get(i);
                    Component tip = r.missing() > 0
                            ? Component.translatable("gui.principiamagica.workshop.board.preview.ingredient.missing",
                            r.stack().getHoverName(), r.available(), r.needed(), r.missing())
                            : Component.translatable("gui.principiamagica.workshop.board.preview.ingredient",
                            r.stack().getHoverName(), r.available(), r.needed());
                    rest.append(tip.getString());
                }
                cell.show(ItemStack.EMPTY, "+" + overflow, IngredientCell.ENOUGH, false, Component.literal(rest.toString()));
            } else {
                cell.show(null);
            }
        }

        boolean missing = ordered.stream().anyMatch(row -> row.missing() > 0);
        if (!preview.machine().isEmpty() && !preview.marked()) {
            this.waits(Component.translatable("gui.principiamagica.workshop.board.preview.machine_unmarked", preview.machine().getHoverName()));
        } else if (preview.plan().isPresent()) {
            this.blocker(preview.plan().get());
        } else if (missing) {
            this.waits(Component.translatable("gui.principiamagica.workshop.board.preview.missing_wait"));
        }
    }

    private void waits(Component text) {
        this.waits(text, text);
    }

    private void waits(Component text, Component tooltip) {
        this.screen.statusNote(text, tooltip);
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
     * The amount field of the selected item, kept across rebuilds. Commits on pause, Enter, blur, and before a click elsewhere.
     */
    private AmountField amountField(int amount) {
        OrderBoardLayout.Box box = OrderBoardLayout.SELECTED_AMOUNT;
        AmountField field = new AmountField(this.x(box.x()), this.y(box.y()), box.width(), box.height(),
                OrderBoardUi.MIN_AMOUNT, OrderBoardUi.MAX_AMOUNT, amount, Component.translatable("gui.principiamagica.workshop.board.craft.amount"),
                this.screen::isRebuilding, value -> {
                    this.screen.ui().amount = value;
                    this.screen.requestRebuild();
                });
        field.setTooltip(Tooltip.create(Component.translatable("gui.principiamagica.workshop.board.craft.amount.tooltip")));
        return field;
    }

    private void noRecipes() {
        String key;
        if (!this.snapshot.craftables().isEmpty()) {
            key = "gui.principiamagica.workshop.board.craft.no_match";
        } else if (this.snapshot.info().asleep()) {
            key = "gui.principiamagica.workshop.board.craft.asleep";
        } else {
            key = "gui.principiamagica.workshop.board.craft.no_recipes";
        }
        Component hint = Component.translatable(key);
        if (this.snapshot.active().isEmpty() && ClientOrderBoard.records().isEmpty()) {
            this.centredHint(OrderBoardLayout.CRAFT_HINT, hint);
        } else {
            this.screen.statusHint(hint);
        }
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
     * Shows the entries of the grid, from the scroll, in the cells.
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
        if (same(stack, this.screen.ui().selected)) {
            this.closeSelection();
            return;
        }
        this.screen.ui().selected = stack.copyWithCount(1);
        this.screen.ui().amount = Math.max(1, this.screen.ui().amount);
        this.screen.ui().previewScroll = 0;
        this.screen.ui().planOpen = false;
        this.screen.refusalCleared();
        this.screen.requestRebuild();
    }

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
