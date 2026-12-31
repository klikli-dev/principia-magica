// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.codedefinedgui.api.widget.TooltipAreaWidget;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.Plurals;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderStateText;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;

/**
 * The queue on the Craft tab, when nothing is selected: first the waiting items the player may take, then the open orders in priority order,
 * inside an inset with 3 rows of 18. Each row shows the item icon (with an 8x8 {@code icon_to_player} badge when delivered to the player),
 * name and progress on line 1, short state on line 2 ({@link GuiStyles#INSET_PROBLEM} when the player must act), and one combined tooltip.
 */
final class QueuePage {

    private static final String KEY = "gui.principiamagica.workshop.board.queue.";

    private QueuePage() {
    }

    static void build(CraftPage page, WorkshopSnapshot snapshot) {
        List<WorkshopSnapshot.RecordRow> records = ClientOrderBoard.records();
        List<WorkshopSnapshot.OrderRow> orders = snapshot.active();
        int total = records.size() + orders.size();
        if (total == 0) {
            Component first = Component.translatable(KEY + "empty");
            Component second = Component.translatable(KEY + "empty.pick");
            page.centred(OrderBoardLayout.QUEUE_EMPTY, first, first, GuiStyles.TEXT_SECONDARY);
            page.centred(OrderBoardLayout.QUEUE_EMPTY_2, second, second, GuiStyles.TEXT_SECONDARY);
            return;
        }

        page.screen.idleStatus(Component.translatable(KEY + "heading", orders.size()));

        int first = OrderBoardLayout.clampScroll(page.screen.ui().queueScroll, total, OrderBoardLayout.QUEUE_ROWS);
        page.screen.ui().queueScroll = first;
        OrderBoardLayout.Box inset = OrderBoardLayout.QUEUE_INSET;
        OrderBoardLayout.Box list = OrderBoardLayout.QUEUE_LIST;
        page.frame(inset);
        for (int row = 0; row < OrderBoardLayout.QUEUE_ROWS && first + row < total; row++) {
            int index = first + row;
            int y = list.y() + row * OrderBoardLayout.ROW_HEIGHT;
            if (index < records.size()) {
                recordRow(page, records.get(index), list.x(), y);
            } else {
                orderRow(page, orders.get(index - records.size()), index - records.size(), list.x(), y);
            }
        }
        page.scroll(OrderBoardLayout.QUEUE_AREA, OrderBoardLayout.QUEUE_ROWS, total, first, step -> {
            page.screen.ui().queueScroll = OrderBoardLayout.clampScroll(page.screen.ui().queueScroll + step, total,
                    OrderBoardLayout.QUEUE_ROWS);
            page.screen.requestRebuild();
        });
    }

    private static void orderRow(CraftPage page, WorkshopSnapshot.OrderRow order, int orderIndex, int x, int y) {
        OrderBoardLayout.Box icon = OrderBoardLayout.queueIcon();
        page.add(new ItemIcon(page.x(x + icon.x()), page.y(y + icon.y()), OrderBoardLayout.SLOT, order.result(),
                order.toPlayer() ? "icon_to_player" : null));

        Component name = Component.translatable(KEY + "row", order.result().getHoverName(), order.delivered(), order.amount());
        Component full = longLabel(order);
        Component state = shortLabel(order);
        int stateColor = needsPlayer(order.state()) ? GuiStyles.INSET_PROBLEM : GuiStyles.INSET_SECONDARY;

        MutableComponent rowTip = name.copy();
        if (order.toPlayer()) {
            rowTip.append(Component.literal("\n")).append(Component.translatable(KEY + "mark.player.tooltip"));
        }
        rowTip.append(Component.literal("\n")).append(tooltip(order, full));

        OrderBoardLayout.Box nameBox = OrderBoardLayout.queueName();
        OrderBoardLayout.Box stateBox = OrderBoardLayout.queueState();
        page.textNoTooltip(new OrderBoardLayout.Box(x + nameBox.x(), y + nameBox.y(), nameBox.width(), nameBox.height()), name,
                GuiStyles.LIST_COLOR);
        page.textNoTooltip(new OrderBoardLayout.Box(x + stateBox.x(), y + stateBox.y(), stateBox.width(), stateBox.height()), state,
                stateColor);
        int tipWidth = order.cancelled() ? OrderBoardLayout.QUEUE_LIST.width() : OrderBoardLayout.queueMoveTop().x();
        page.add(new TooltipAreaWidget(page.x(x), page.y(y), tipWidth, OrderBoardLayout.ROW_HEIGHT, rowTip));

        if (!order.cancelled()) {
            OrderBoardLayout.Box cancel = OrderBoardLayout.queueCancel();
            page.iconButton(x + cancel.x(), y + cancel.y(), OrderBoardLayout.ICON_BUTTON, "icon_cancel",
                    Component.translatable(KEY + "cancel"), true, () -> page.screen.send(WorkshopAction.cancelOrder(order.id())));
            if (orderIndex > 0) {
                OrderBoardLayout.Box top = OrderBoardLayout.queueMoveTop();
                page.iconButton(x + top.x(), y + top.y(), OrderBoardLayout.ICON_BUTTON, "icon_move_top",
                        Component.translatable(KEY + "move_top"), true, () -> page.screen.send(WorkshopAction.moveToTop(order.id())));
            }
        }
    }

    private static void recordRow(CraftPage page, WorkshopSnapshot.RecordRow record, int x, int y) {
        OrderBoardLayout.Box icon = OrderBoardLayout.queueIcon();
        ItemStack first = record.stacks().isEmpty() ? ItemStack.EMPTY : record.stacks().get(0);
        page.add(new ItemIcon(page.x(x + icon.x()), page.y(y + icon.y()), OrderBoardLayout.SLOT, first));
        int count = record.stacks().stream().mapToInt(ItemStack::getCount).sum();
        Component name = Component.translatable(KEY + "record", first.getHoverName(), count);
        Component label = Component.translatable(KEY + "short.waiting_pickup");

        OrderBoardLayout.Box nameBox = OrderBoardLayout.queueName();
        OrderBoardLayout.Box stateBox = OrderBoardLayout.queueState();
        page.textNoTooltip(new OrderBoardLayout.Box(x + nameBox.x(), y + nameBox.y(), nameBox.width(), nameBox.height()), name,
                GuiStyles.LIST_COLOR);
        page.textNoTooltip(new OrderBoardLayout.Box(x + stateBox.x(), y + stateBox.y(), stateBox.width(), stateBox.height()), label,
                GuiStyles.HEADING_COLOR);
        Component tip = name.copy().append(Component.literal("\n")).append(label);
        page.add(new TooltipAreaWidget(page.x(x), page.y(y), OrderBoardLayout.queueTake().x(), OrderBoardLayout.ROW_HEIGHT, tip));

        OrderBoardLayout.Box take = OrderBoardLayout.queueTake();
        page.iconButton(x + take.x(), y + take.y(), OrderBoardLayout.ICON_BUTTON, "icon_supply",
                Component.translatable(KEY + "take.tooltip"), true, () -> page.screen.send(WorkshopAction.takeRecord(record.id())));
    }

    /**
     * @return whether the order state requires player attention and should be highlighted in {@link GuiStyles#INSET_PROBLEM}
     */
    static boolean needsPlayer(OrderAccounting.State state) {
        return switch (state) {
            case NO_GOLEM, NO_STORAGE, NO_RECIPE, NO_TARGET, NO_ACCEPTOR, UNREACHABLE, NO_ROOM, WAITING_INGREDIENTS,
                 NO_MACHINE, NEEDS_MAT, NEEDS_ARCHIVE, WAITING_ARCHIVE_SPACE, PLAN_TOO_LARGE,
                 UNREACHABLE_MAT, UNREACHABLE_MACHINE, UNREACHABLE_ARCHIVE, UNREACHABLE_CONTAINER, ASLEEP -> true;
            default -> false;
        };
    }

    /**
     * @return the translation key of the short label of the state
     */
    static String shortKey(OrderAccounting.State state) {
        return KEY + "short." + state.name().toLowerCase(Locale.ROOT);
    }

    /**
     * @return the short label of a production that collects or crafts: "Collecting x/y" or "Crafting x/y"
     */
    static Component countedLabel(OrderAccounting.State state, int count, int total) {
        String key = state == OrderAccounting.State.CRAFTING ? KEY + "short.crafting_of" : KEY + "short.collecting_of";
        return Component.translatable(key, count, total);
    }

    /**
     * @return the short label of an open order: a production shows its progress, "Collecting x/y", or what it waits for, "n missing";
     * other orders show the label of their state
     */
    static Component shortLabel(WorkshopSnapshot.OrderRow order) {
        return OrderStateText.shortLabel(order.state(), order.progress().isPresent(),
                order.progress().map(WorkshopSnapshot.OrderRow.Progress::collected).orElse(0),
                order.progress().map(WorkshopSnapshot.OrderRow.Progress::needed).orElse(0), missingCount(order));
    }

    /**
     * @return the full sentence of an open order, which the row's tooltip shows: the progress of a production, or the state's sentence
     */
    static Component longLabel(WorkshopSnapshot.OrderRow order) {
        if (order.progress().isPresent() && order.state() == OrderAccounting.State.COLLECTING) {
            return Component.translatable("message.principiamagica.workshop.order.collecting_of", order.progress().get().collected(),
                    order.progress().get().needed());
        }
        if (order.progress().isPresent() && order.state() == OrderAccounting.State.WAITING_INGREDIENTS) {
            return Plurals.of("message.principiamagica.workshop.order.waiting_items", missingCount(order));
        }
        if (order.progress().isPresent() && order.state() == OrderAccounting.State.CRAFTING) {
            return Component.translatable("message.principiamagica.workshop.order.crafting_of", order.progress().get().collected(),
                    order.progress().get().needed());
        }
        if (order.progress().isPresent() && order.state() == OrderAccounting.State.RETURNING) {
            int returning = order.progress().get().collected();
            return order.progress().get().needed() > 0
                    ? Component.translatable("message.principiamagica.workshop.order.returning_full", returning, order.progress().get().needed())
                    : Component.translatable("message.principiamagica.workshop.order.returning", returning);
        }
        return Component.translatable(OrderAccounting.reasonKey(order.state()));
    }

    static int missingCount(WorkshopSnapshot.OrderRow order) {
        return order.missing().stream().mapToInt(ItemStack::getCount).sum();
    }

    /**
     * The state and the missing items, one per line, as the row's tooltip, so a cut state text still shows all of it.
     */
    static Component tooltip(WorkshopSnapshot.OrderRow order, Component state) {
        MutableComponent full = state.copy();
        for (ItemStack missing : order.missing()) {
            full.append(Component.literal("\n")).append(Component.translatable(KEY + "missing", missing.getHoverName(), missing.getCount()));
        }
        return full;
    }
}
