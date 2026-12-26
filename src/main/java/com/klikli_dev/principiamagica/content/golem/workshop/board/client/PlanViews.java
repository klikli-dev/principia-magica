// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.content.golem.workshop.board.PlanPreview;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * The two views of a production's plan on the Craft tab: the summary under the grid, and the tree of every step, which takes the whole page.
 */
final class PlanViews {

    private static final String KEY = "gui.principiamagica.workshop.board.plan.";

    private PlanViews() {
    }

    /**
     * @return the short line that says why the plan cannot start now
     */
    static Component blocker(PlanPreview.Blocker blocker) {
        return Component.translatable(KEY + "blocker." + blocker.name().toLowerCase(Locale.ROOT));
    }

    /**
     * @return the full sentence of {@link #blocker}, with what to do
     */
    static Component blockerTooltip(PlanPreview.Blocker blocker) {
        return Component.translatable(KEY + "blocker." + blocker.name().toLowerCase(Locale.ROOT) + ".tooltip");
    }

    /**
     * The summary of the plan, in place of the ingredients: the steps and crafts, what comes from stock, what is made first, what is missing, and the
     * silo space. The button opens the tree.
     */
    static void summary(BoardPage page, PlanPreview plan) {
        Component head = Component.translatable(KEY + "head", plan.steps(), plan.crafts());
        page.text(OrderBoardLayout.PLAN_HEAD, head, Component.translatable(KEY + "head.tooltip"));
        page.button(OrderBoardLayout.PLAN_BUTTON, Component.translatable(KEY + "button"), Component.translatable(KEY + "button.tooltip"),
                !plan.tree().isEmpty(), () -> {
                    page.screen.ui().planOpen = true;
                    page.screen.ui().planScroll = 0;
                    page.screen.requestRebuild();
                });

        group(page, OrderBoardLayout.PLAN_STOCK, "stock", plan.stock(), entry -> cell(entry.stack(), entry.count(),
                IngredientCell.ENOUGH, "cell.stock"));
        group(page, OrderBoardLayout.PLAN_MAKE, "make", plan.make(), make -> cell(make.stack(), make.count(),
                IngredientCell.ENOUGH, make.machine() ? "cell.machine" : "cell.hand"));
        group(page, OrderBoardLayout.PLAN_MISSING, "missing", plan.missing(), entry -> cell(entry.stack(), entry.count(),
                IngredientCell.MISSING, "cell.missing"));

        silo(page, OrderBoardLayout.PLAN_SILO, plan);
    }

    /**
     * An item of a group, before it has its place.
     */
    private record Item(ItemStack stack, String count, int colour, Component tooltip) {
    }

    private static Item cell(ItemStack stack, int count, int colour, String tooltip) {
        return new Item(stack, Integer.toString(count), colour, Component.translatable(KEY + tooltip, stack.getHoverName(), count));
    }

    /**
     * One labelled group of the summary: as many cells as its box holds. When there are more items, the last cell counts them and names them in its
     * tooltip.
     */
    private static <T> void group(BoardPage page, OrderBoardLayout.Box box, String name, List<T> entries, Function<T, Item> item) {
        if (entries.isEmpty()) {
            return;
        }

        Component label = Component.translatable(KEY + name);
        page.text(new OrderBoardLayout.Box(box.x(), box.y(), box.width(), OrderBoardLayout.TEXT_HEIGHT), label, label);

        int places = box.width() / OrderBoardLayout.SLOT;
        int shown = entries.size() > places ? places - 1 : entries.size();
        int y = page.y(box.bottom() - OrderBoardLayout.SLOT);
        for (int index = 0; index < shown; index++) {
            Item made = item.apply(entries.get(index));
            page.add(new PlanCell(page.x(box.x() + index * OrderBoardLayout.SLOT), y, made.stack(), made.count(), made.colour(), made.tooltip()));
        }
        if (shown < entries.size()) {
            MutableComponent rest = Component.empty();
            for (int index = shown; index < entries.size(); index++) {
                if (index > shown) {
                    rest.append(Component.literal("\n"));
                }
                rest.append(item.apply(entries.get(index)).tooltip());
            }
            page.add(new PlanCell(page.x(box.x() + shown * OrderBoardLayout.SLOT), y, ItemStack.EMPTY, "+" + (entries.size() - shown),
                    IngredientCell.ENOUGH, rest));
        }
    }

    private static void silo(BoardPage page, OrderBoardLayout.Box box, PlanPreview plan) {
        if (plan.siloNeeded() <= 0) {
            return;
        }
        Component silo = Component.translatable(KEY + "silo", plan.siloNeeded(), plan.siloFree());
        page.text(box, silo, Component.translatable(KEY + "silo.tooltip"));
    }

    /**
     * The tree of the plan, one indented row for each item, with how it comes to be.
     *
     * @param title the line above the rows
     */
    static void tree(BoardPage page, Component title, PlanPreview plan) {
        page.text(OrderBoardLayout.TREE_TITLE, title, title);

        List<PlanPreview.Node> nodes = plan.tree();
        // One more row says that the tree has more than it shows
        int total = nodes.size() + (plan.cut() ? 1 : 0);
        int first = OrderBoardLayout.clampScroll(page.screen.ui().planScroll, total, OrderBoardLayout.TREE_ROWS);
        page.screen.ui().planScroll = first;

        for (int row = 0; row < OrderBoardLayout.TREE_ROWS && first + row < total; row++) {
            int entry = first + row;
            int top = row * OrderBoardLayout.ROW_HEIGHT;
            if (entry >= nodes.size()) {
                Component cut = Component.translatable(KEY + "cut");
                page.text(OrderBoardLayout.at(OrderBoardLayout.treeName(0), top), cut, cut);
                continue;
            }
            row(page, nodes.get(entry), top);
        }
        page.scroll(OrderBoardLayout.TREE_AREA, OrderBoardLayout.TREE_ROWS, total, first, step -> {
            page.screen.ui().planScroll = OrderBoardLayout.clampScroll(page.screen.ui().planScroll + step, total, OrderBoardLayout.TREE_ROWS);
            page.screen.requestRebuild();
        });

        silo(page, OrderBoardLayout.TREE_SILO, plan);
    }

    private static void row(BoardPage page, PlanPreview.Node node, int top) {
        String how = node.how().name().toLowerCase(Locale.ROOT);
        Component name = Component.translatable(KEY + "row", node.count(), node.stack().getHoverName());
        Component howText = Component.translatable(KEY + "how." + how);
        if (node.how() == PlanPreview.How.MISSING) {
            howText = howText.copy().withColor(IngredientCell.MISSING);
        }
        Component howTooltip = Component.translatable(KEY + "how." + how + ".tooltip");

        page.add(new PlanCell(page.x(OrderBoardLayout.treeIcon(node.indent())), page.y(OrderBoardLayout.TREE_LIST.y() + top), node.stack(), "",
                IngredientCell.ENOUGH, name.copy().append(Component.literal("\n")).append(howTooltip)));
        page.text(OrderBoardLayout.at(OrderBoardLayout.treeName(node.indent()), top), name, name);
        page.text(OrderBoardLayout.at(OrderBoardLayout.treeHow(), top), howText, howTooltip);
    }
}
