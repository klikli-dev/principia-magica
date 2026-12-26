// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.Plurals;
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
 * The Orders tab: the open orders in priority order, then the finished ones, then the waiting records the player may take. Each order row says what
 * the order is doing, and what is missing when it waits; the tooltip has the full sentence. A record row says what waits, with a take button.
 */
final class OrdersPage extends BoardPage {
    /** The numbers of a production that collects: "x of y", the items its silos hold and the items it needs, see {@link #countedLabel}. */
    static final String COLLECTING_OF_SHORT = "gui.principiamagica.workshop.board.orders.short.collecting_of";
    /** The numbers of a crafting production: "x of y", the crafts finished and the crafts of the production, see {@link #countedLabel}. */
    static final String CRAFTING_OF_SHORT = "gui.principiamagica.workshop.board.orders.short.crafting_of";
    /** The sentence of a crafting production, in the row's tooltip. */
    static final String CRAFTING_OF = "message.principiamagica.workshop.order.crafting_of";
    /** The short label of a production that waits for items in its storage, counted by {@link Plurals}. */
    static final String WAITING_ITEMS_SHORT = "gui.principiamagica.workshop.board.orders.short.waiting_items";
    /** The sentence of a production that collects, in the row's tooltip. */
    static final String COLLECTING_OF = "message.principiamagica.workshop.order.collecting_of";
    /** The sentence of a production that waits for items, in the row's tooltip, counted by {@link Plurals}. */
    static final String WAITING_ITEMS = "message.principiamagica.workshop.order.waiting_items";
    /** The short label of a returning production: "Returning n", its items still to return. */
    static final String RETURNING_SHORT = "gui.principiamagica.workshop.board.orders.short.returning";
    /** The short label of a returning production whose storage has no room for some of its items. */
    static final String RETURNING_FULL_SHORT = "gui.principiamagica.workshop.board.orders.short.returning_full";
    /** The sentence of a returning production, in the row's tooltip. */
    static final String RETURNING = "message.principiamagica.workshop.order.returning";
    /** The sentence of a returning production whose storage is full, in the row's tooltip. */
    static final String RETURNING_FULL = "message.principiamagica.workshop.order.returning_full";


    private final List<WorkshopSnapshot.OrderRow> rows = new ArrayList<>();
    private final List<WorkshopSnapshot.RecordRow> records = new ArrayList<>();
    private final int openCount;

    OrdersPage(OrderBoardScreen screen, ContentRect bounds, StyleContext style, WorkshopSnapshot snapshot) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.workshop.board.tab.orders"), GuiStyles.sprite("icon_orders"));
        this.rows.addAll(snapshot.active());
        this.rows.addAll(snapshot.finished());
        this.openCount = snapshot.active().size();
        this.records.addAll(ClientOrderBoard.records());

        // the orders come first in the list, then the records: a row's index below the orders' count is a record
        int total = this.total();
        OrderBoardLayout.Box list = OrderBoardLayout.LIST;
        if (total == 0) {
            Component none = Component.translatable("gui.principiamagica.workshop.board.orders.none");
            this.text(new OrderBoardLayout.Box(list.x(), list.y(), list.width(), OrderBoardLayout.TEXT_HEIGHT), none, none);
            return;
        }

        int first = OrderBoardLayout.clampScroll(this.screen.ui().orderScroll, total, OrderBoardLayout.LIST_ROWS);
        this.screen.ui().orderScroll = first;
        this.frame(list);
        for (int row = 0; row < OrderBoardLayout.LIST_ROWS && first + row < total; row++) {
            this.row(first + row, list.y() + row * OrderBoardLayout.ROW_HEIGHT);
        }
        this.scroll(OrderBoardLayout.LIST_AREA, OrderBoardLayout.LIST_ROWS, total, first, step -> {
            this.screen.ui().orderScroll = OrderBoardLayout.clampScroll(this.screen.ui().orderScroll + step, total,
                    OrderBoardLayout.LIST_ROWS);
            this.screen.requestRebuild();
        });
    }

    private int total() {
        return this.rows.size() + this.records.size();
    }

    private void row(int index, int y) {
        if (index >= this.rows.size()) {
            this.recordRow(this.records.get(index - this.rows.size()), y);
            return;
        }

        WorkshopSnapshot.OrderRow order = this.rows.get(index);
        boolean open = index < this.openCount;
        int width = OrderBoardLayout.LIST.width();

        Component name = Component.translatable("gui.principiamagica.workshop.board.orders.row", order.result().getHoverName(), order.delivered(),
                order.amount());
        // A production that counts takes a wider state column
        boolean making = open && order.progress().isPresent()
                && (order.state() == OrderAccounting.State.COLLECTING || order.state() == OrderAccounting.State.CRAFTING);
        this.text(OrderBoardLayout.at(making ? OrderBoardLayout.orderNameMaking(width, order.toPlayer()) : OrderBoardLayout.orderName(), y), name,
                name);

        // the cell shows a short label that always fits; the full sentence and the missing items are in the tooltip
        Component full = open ? longLabel(order) : Component.translatable("message.principiamagica.workshop.order.finished");
        Component label = open ? shortLabel(order) : Component.translatable("gui.principiamagica.workshop.board.orders.short.finished");
        this.text(OrderBoardLayout.at(making ? OrderBoardLayout.orderMaking(width, order.toPlayer()) : OrderBoardLayout.orderState(width), y), label,
                this.tooltip(order, full));

        // an order to the player says so in the row, the tooltip says what it means
        if (order.toPlayer()) {
            Component you = Component.translatable("gui.principiamagica.workshop.board.orders.mark.player");
            this.text(OrderBoardLayout.at(OrderBoardLayout.orderMark(width), y), you,
                    Component.translatable("gui.principiamagica.workshop.board.orders.mark.player.tooltip"));
        }

        // A cancelled order's row has no order behind it: its buttons would do nothing
        if (open && !order.cancelled()) {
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
     * A waiting record: the first item and how many items wait in all, and a take button at the row's right edge.
     */
    private void recordRow(WorkshopSnapshot.RecordRow record, int y) {
        int width = OrderBoardLayout.LIST.width();
        ItemStack first = record.stacks().isEmpty() ? ItemStack.EMPTY : record.stacks().get(0);
        int count = record.stacks().stream().mapToInt(ItemStack::getCount).sum();

        Component name = Component.translatable("gui.principiamagica.workshop.board.orders.record", first.getHoverName(), count);
        this.text(OrderBoardLayout.at(OrderBoardLayout.orderName(), y), name, name);

        Component label = Component.translatable("gui.principiamagica.workshop.board.orders.short.waiting_pickup");
        this.text(OrderBoardLayout.at(OrderBoardLayout.orderState(width), y), label, label);

        Component take = Component.translatable("gui.principiamagica.workshop.board.orders.take");
        this.button(new OrderBoardLayout.Box(width - OrderBoardLayout.TAKE_WIDTH, y + OrderBoardLayout.ROW_FIELD_Y, OrderBoardLayout.TAKE_WIDTH,
                OrderBoardLayout.BUTTON_HEIGHT), take,
                Component.translatable("gui.principiamagica.workshop.board.orders.take.tooltip"), true,
                () -> this.screen.send(WorkshopAction.takeRecord(record.id())));
    }

    /**
     * @return the translation key of the short label of the state, see the lang keys of the orders' short labels
     */
    static String shortKey(OrderAccounting.State state) {
        return "gui.principiamagica.workshop.board.orders.short." + state.name().toLowerCase(Locale.ROOT);
    }

    /**
     * @return the short label of a production that collects or crafts: the word of the state and its numbers, "Crafting x of y"
     */
    static Component countedLabel(OrderAccounting.State state, int count, int total) {
        String numbers = state == OrderAccounting.State.CRAFTING ? CRAFTING_OF_SHORT : COLLECTING_OF_SHORT;
        return Component.translatable(shortKey(state)).append(" ").append(Component.translatable(numbers, count, total));
    }

    /**
     * @return the short label of an open order: a production shows its progress, "Collecting x of y", or what it waits for, "Waiting for n items";
     * other orders show the label of their state
     */
    private static Component shortLabel(WorkshopSnapshot.OrderRow order) {
        if (order.progress().isPresent()
                && (order.state() == OrderAccounting.State.COLLECTING || order.state() == OrderAccounting.State.CRAFTING)) {
            return countedLabel(order.state(), order.progress().get().collected(), order.progress().get().needed());
        }
        if (order.progress().isPresent() && order.state() == OrderAccounting.State.WAITING_INGREDIENTS) {
            return Component.translatable(WAITING_ITEMS_SHORT, missingCount(order));
        }
        if (order.progress().isPresent() && order.state() == OrderAccounting.State.RETURNING) {
            int returning = order.progress().get().collected();
            return order.progress().get().needed() > 0
                    ? Component.translatable(RETURNING_FULL_SHORT, returning)
                    : Component.translatable(RETURNING_SHORT, returning);
        }
        return Component.translatable(shortKey(order.state()));
    }

    /**
     * @return the full sentence of an open order, which the row's tooltip shows: the progress of a production, or the state's sentence
     */
    private static Component longLabel(WorkshopSnapshot.OrderRow order) {
        if (order.progress().isPresent() && order.state() == OrderAccounting.State.COLLECTING) {
            return Component.translatable(COLLECTING_OF, order.progress().get().collected(), order.progress().get().needed());
        }
        if (order.progress().isPresent() && order.state() == OrderAccounting.State.WAITING_INGREDIENTS) {
            return Plurals.of(WAITING_ITEMS, missingCount(order));
        }
        if (order.progress().isPresent() && order.state() == OrderAccounting.State.CRAFTING) {
            return Component.translatable(CRAFTING_OF, order.progress().get().collected(), order.progress().get().needed());
        }
        if (order.progress().isPresent() && order.state() == OrderAccounting.State.RETURNING) {
            int returning = order.progress().get().collected();
            return order.progress().get().needed() > 0
                    ? Component.translatable(RETURNING_FULL, returning, order.progress().get().needed())
                    : Component.translatable(RETURNING, returning);
        }
        return Component.translatable(OrderAccounting.reasonKey(order.state()));
    }

    private static int missingCount(WorkshopSnapshot.OrderRow order) {
        return order.missing().stream().mapToInt(ItemStack::getCount).sum();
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
