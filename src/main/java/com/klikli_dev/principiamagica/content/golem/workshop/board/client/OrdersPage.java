// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Orders tab: the open orders in priority order, then the finished ones. Each row says what the order is doing, and what is missing when it
 * waits; the tooltip gives the missing items. An open order can be cancelled, or moved to the top, which the golems take first.
 */
final class OrdersPage extends BoardPage {

    private final List<WorkshopSnapshot.OrderRow> rows = new ArrayList<>();
    private final int openCount;

    OrdersPage(OrderBoardScreen screen, ContentRect bounds, StyleContext style, WorkshopSnapshot snapshot) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.workshop.board.tab.orders"), GuiStyles.sprite("icon_orders"));
        this.rows.addAll(snapshot.active());
        this.rows.addAll(snapshot.finished());
        this.openCount = snapshot.active().size();

        OrderBoardLayout.Box list = OrderBoardLayout.LIST;
        if (this.rows.isEmpty()) {
            Component none = Component.translatable("gui.principiamagica.workshop.board.orders.none");
            this.text(new OrderBoardLayout.Box(list.x(), list.y(), list.width(), OrderBoardLayout.TEXT_HEIGHT), none, none);
            return;
        }

        int first = OrderBoardLayout.clampScroll(this.screen.ui().orderScroll, this.rows.size(), OrderBoardLayout.LIST_ROWS);
        this.screen.ui().orderScroll = first;
        this.frame(list);
        for (int row = 0; row < OrderBoardLayout.LIST_ROWS && first + row < this.rows.size(); row++) {
            this.row(first + row, list.y() + row * OrderBoardLayout.ROW_HEIGHT);
        }
        this.scroll(OrderBoardLayout.LIST_AREA, OrderBoardLayout.LIST_ROWS, this.rows.size(), first, step -> {
            this.screen.ui().orderScroll = OrderBoardLayout.clampScroll(this.screen.ui().orderScroll + step, this.rows.size(),
                    OrderBoardLayout.LIST_ROWS);
            this.screen.requestRebuild();
        });
    }

    private void row(int index, int y) {
        WorkshopSnapshot.OrderRow order = this.rows.get(index);
        boolean open = index < this.openCount;
        int width = OrderBoardLayout.LIST.width();

        Component name = Component.translatable("gui.principiamagica.workshop.board.orders.row", order.result().getHoverName(), order.delivered(),
                order.amount());
        this.text(OrderBoardLayout.at(OrderBoardLayout.orderName(), y), name, name);

        // the cell shows a short label that always fits; the full sentence and the missing items are in the tooltip
        Component full = open
                ? Component.translatable(OrderAccounting.reasonKey(order.state()))
                : Component.translatable("message.principiamagica.workshop.order.finished");
        Component label = Component.translatable(open ? shortKey(order.state()) : "gui.principiamagica.workshop.board.orders.short.finished");
        this.text(OrderBoardLayout.at(OrderBoardLayout.orderState(width), y), label, this.tooltip(order, full));

        if (open) {
            OrderBoardLayout.Box cancel = OrderBoardLayout.orderCancel(width);
            this.iconButton(cancel.x(), y + cancel.y(), "icon_cancel", Component.translatable("gui.principiamagica.workshop.board.orders.cancel"),
                    true, () -> this.screen.send(WorkshopAction.cancelOrder(order.id())));
            if (index > 0) {
                OrderBoardLayout.Box top = OrderBoardLayout.orderMoveTop(width);
                this.iconButton(top.x(), y + top.y(), "icon_move_top", Component.translatable("gui.principiamagica.workshop.board.orders.move_top"),
                        true, () -> this.screen.send(WorkshopAction.moveToTop(order.id())));
            }
        }
    }

    /**
     * @return the translation key of the short label of the state, see the lang keys of the orders' short labels
     */
    static String shortKey(OrderAccounting.State state) {
        return "gui.principiamagica.workshop.board.orders.short." + state.name().toLowerCase(Locale.ROOT);
    }

    /**
     * The state and the missing items, one per line, as the row's tooltip, so a cut state text still shows all of it.
     */
    private static Component tooltip(WorkshopSnapshot.OrderRow order, Component state) {
        MutableComponent full = state.copy();
        for (ItemStack missing : order.missing()) {
            full.append(Component.literal("\n")).append(Component.translatable("gui.principiamagica.workshop.board.orders.missing",
                    missing.getHoverName(), missing.getCount()));
        }
        return full;
    }
}
