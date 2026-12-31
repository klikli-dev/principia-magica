// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.workshop.board.PlanPreview;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The two views of a production's plan on the Craft tab: the compact 9-cell ingredient strip under the selected item, and the full-page tree.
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
     * One entry in the 9-cell ingredient strip.
     */
    private record StripItem(ItemStack stack, String count, int colour, boolean crafted, Component tooltip) {
    }

    /**
     * Renders the plan as a single 9-cell strip: missing first (red number), crafts first (icon_craft 8x8 upper-left), from stock.
     * More than 9 entries: the 9th cell shows "+n" with tooltip listing the rest. Plan button (icon_orders) sits at (170,121,18,18).
     */
    static void summary(BoardPage page, PlanPreview plan) {
        List<StripItem> items = new ArrayList<>();
        for (PlanPreview.Entry entry : plan.missing()) {
            Component tip = withDeposit(Component.translatable(KEY + "cell.missing", entry.stack().getHoverName(), entry.count()),
                    entry.inDeposit());
            items.add(new StripItem(entry.stack(), Integer.toString(entry.count()), IngredientCell.MISSING, false, tip));
        }
        for (PlanPreview.Make make : plan.make()) {
            String key = make.machine() ? "cell.machine" : "cell.hand";
            Component tip = Component.translatable(KEY + key, make.stack().getHoverName(), make.count());
            items.add(new StripItem(make.stack(), Integer.toString(make.count()), IngredientCell.ENOUGH, true, tip));
        }
        for (PlanPreview.Entry entry : plan.stock()) {
            Component tip = Component.translatable(KEY + "cell.stock", entry.stack().getHoverName(), entry.count());
            items.add(new StripItem(entry.stack(), Integer.toString(entry.count()), IngredientCell.ENOUGH, false, tip));
        }

        OrderBoardLayout.Box strip = OrderBoardLayout.INGREDIENT_FRAME;
        page.frame(strip);
        int total = items.size();
        int shown = OrderBoardLayout.shownIngredients(total);
        int overflow = OrderBoardLayout.overflowIngredients(total);
        for (int index = 0; index < OrderBoardLayout.INGREDIENT_CELLS; index++) {
            IngredientCell cell = page.add(new IngredientCell(
                    page.x(strip.x() + OrderBoardLayout.ingredientCellX(index)),
                    page.y(strip.y() + OrderBoardLayout.ingredientCellY()),
                    OrderBoardLayout.SLOT));
            if (index < shown) {
                StripItem item = items.get(index);
                cell.show(item.stack(), item.count(), item.colour(), item.crafted(), item.tooltip());
            } else if (overflow > 0 && index == OrderBoardLayout.INGREDIENT_CELLS - 1) {
                MutableComponent rest = Component.empty();
                for (int i = shown; i < total; i++) {
                    if (i > shown) {
                        rest.append(Component.literal("\n"));
                    }
                    rest.append(items.get(i).tooltip());
                }
                cell.show(ItemStack.EMPTY, "+" + overflow, IngredientCell.ENOUGH, false, rest);
            } else {
                cell.show(null);
            }
        }

        if (!plan.tree().isEmpty()) {
            MutableComponent tip = Component.empty()
                    .append(Component.translatable(KEY + "steps_crafts", plan.steps(), plan.crafts()));
            if (plan.slotsNeeded() > 0) {
                tip.append(Component.literal("\n")).append(Component.translatable(KEY + "archive", plan.slotsNeeded(), plan.slotsFree()));
            }
            tip.append(Component.literal("\n")).append(Component.translatable(KEY + "button.tooltip"));
            page.iconButton(OrderBoardLayout.PLAN_BUTTON, "icon_orders", tip, true, () -> {
                page.screen.ui().planOpen = true;
                page.screen.ui().planScroll = 0;
                page.screen.requestRebuild();
            });
        }
    }

    /**
     * @return the tooltip, with one more line when some of the item lies in deposit-only chests, which the golems never take from
     */
    private static Component withDeposit(Component tooltip, int inDeposit) {
        return inDeposit > 0 ? tooltip.copy().append(Component.literal("\n")).append(
                Component.translatable("gui.principiamagica.workshop.board.preview.in_deposit", inDeposit))
                : tooltip;
    }

    private static void archive(BoardPage page, OrderBoardLayout.Box box, PlanPreview plan) {
        if (plan.slotsNeeded() <= 0) {
            return;
        }
        Component line = Component.translatable(KEY + "archive", plan.slotsNeeded(), plan.slotsFree());
        page.text(box, line, Component.translatable(KEY + "archive.tooltip"), GuiStyles.TEXT_SECONDARY);
    }

    /**
     * The tree of the plan inside an inset: 6 rows, indent 6 per level (capped at 6 levels), icon, name & count line 1, how line 2.
     *
     * @param title the cartouche title above the inset
     */
    static void tree(BoardPage page, Component title, PlanPreview plan) {
        page.cartouche(OrderBoardLayout.TREE_TITLE, title, title);

        OrderBoardLayout.Box inset = OrderBoardLayout.TREE_INSET;
        OrderBoardLayout.Box list = OrderBoardLayout.TREE_LIST;
        page.frame(inset);

        List<PlanPreview.Node> nodes = plan.tree();
        int total = nodes.size() + (plan.cut() ? 1 : 0);
        int first = OrderBoardLayout.clampScroll(page.screen.ui().planScroll, total, OrderBoardLayout.TREE_ROWS);
        page.screen.ui().planScroll = first;

        for (int row = 0; row < OrderBoardLayout.TREE_ROWS && first + row < total; row++) {
            int entry = first + row;
            int top = row * OrderBoardLayout.ROW_HEIGHT;
            if (entry >= nodes.size()) {
                Component cut = Component.translatable(KEY + "cut");
                page.text(OrderBoardLayout.at(new OrderBoardLayout.Box(list.x(), list.y(), list.width(), OrderBoardLayout.TEXT_HEIGHT), top),
                        cut, cut, GuiStyles.INSET_SECONDARY);
                continue;
            }
            row(page, nodes.get(entry), top);
        }
        page.scroll(OrderBoardLayout.TREE_AREA, OrderBoardLayout.TREE_ROWS, total, first, step -> {
            page.screen.ui().planScroll = OrderBoardLayout.clampScroll(page.screen.ui().planScroll + step, total, OrderBoardLayout.TREE_ROWS);
            page.screen.requestRebuild();
        });

        archive(page, OrderBoardLayout.TREE_ARCHIVE, plan);
    }

    private static void row(BoardPage page, PlanPreview.Node node, int top) {
        String how = node.how().name().toLowerCase(Locale.ROOT);
        Component name = Component.translatable(KEY + "row", node.count(), node.stack().getHoverName());
        Component howText = Component.translatable(KEY + "how." + how);
        int howColor = node.how() == PlanPreview.How.MISSING ? GuiStyles.INSET_PROBLEM : GuiStyles.INSET_SECONDARY;
        Component howTooltip = Component.translatable(KEY + "how." + how + ".tooltip");

        Component tooltip = withDeposit(name.copy().append(Component.literal("\n")).append(howTooltip),
                node.how() == PlanPreview.How.MISSING ? node.inDeposit() : 0);
        int iconX = OrderBoardLayout.TREE_LIST.x() + OrderBoardLayout.treeIcon(node.indent());
        int rowY = OrderBoardLayout.TREE_LIST.y() + top;
        page.add(new PlanCell(page.x(iconX), page.y(rowY), node.stack(), "", IngredientCell.ENOUGH, tooltip));
        page.text(OrderBoardLayout.at(OrderBoardLayout.treeName(node.indent()), top), name, tooltip, GuiStyles.LIST_COLOR);
        page.text(OrderBoardLayout.at(OrderBoardLayout.treeHow(node.indent()), top), howText, tooltip, howColor);
    }
}
