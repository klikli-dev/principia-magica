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
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;

import java.util.List;

/**
 * The Standing tab: every keep-in-stock target of the workshop's seals, with the stock its container holds, and the target itself, which the
 * amount field edits. A container that is not loaded says so, and its target cannot be edited from here, as the server refuses it.
 */
final class StandingPage extends BoardPage {

    private static final int NAME_WIDTH = 116;
    private static final int STOCK_WIDTH = 74;
    private static final int FIELD_WIDTH = 40;

    private final List<WorkshopSnapshot.StandingRow> rows;

    StandingPage(OrderBoardScreen screen, ContentRect bounds, StyleContext style, WorkshopSnapshot snapshot) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.workshop.board.tab.standing"), GuiStyles.sprite("icon_standing"));
        this.rows = snapshot.standing();

        OrderBoardLayout.Box list = OrderBoardLayout.LIST;
        if (this.rows.isEmpty()) {
            Component none = Component.translatable("gui.principiamagica.workshop.board.standing.none");
            this.text(new OrderBoardLayout.Box(list.x(), list.y(), list.width(), OrderBoardLayout.TEXT_HEIGHT), none, none);
            return;
        }

        int first = OrderBoardLayout.clampScroll(this.screen.ui().standingScroll, this.rows.size(), OrderBoardLayout.LIST_ROWS);
        this.screen.ui().standingScroll = first;
        this.frame(list);
        for (int row = 0; row < OrderBoardLayout.LIST_ROWS && first + row < this.rows.size(); row++) {
            this.row(this.rows.get(first + row), list.y() + row * OrderBoardLayout.ROW_HEIGHT);
        }
    }

    private void row(WorkshopSnapshot.StandingRow row, int y) {
        Component name = row.kind().getHoverName();
        BlockPos at = row.container();
        Component where = Component.translatable("gui.principiamagica.workshop.board.standing.where", at.getX(), at.getY(), at.getZ());
        this.text(new OrderBoardLayout.Box(2, y + 3, NAME_WIDTH, OrderBoardLayout.TEXT_HEIGHT), name, where);

        Component stock = row.current() < 0
                ? Component.translatable("gui.principiamagica.workshop.board.standing.unreachable")
                : Component.translatable("gui.principiamagica.workshop.board.standing.stock", row.current(), row.amount());
        Component stockTooltip = row.current() < 0
                ? Component.translatable("gui.principiamagica.workshop.board.standing.unreachable.tooltip", where)
                : Component.translatable("gui.principiamagica.workshop.board.standing.stock.tooltip", row.current(), row.amount(), where);
        this.text(new OrderBoardLayout.Box(NAME_WIDTH + 4, y + 3, STOCK_WIDTH, OrderBoardLayout.TEXT_HEIGHT), stock, stockTooltip);

        int fieldX = NAME_WIDTH + 4 + STOCK_WIDTH + 4;
        AmountField field = this.add(new AmountField(this.x(fieldX), this.y(y + 1), FIELD_WIDTH, OrderBoardLayout.BUTTON_HEIGHT,
                SealConfig.MAX_STOCK, row.amount(), Component.translatable("gui.principiamagica.workshop.board.standing.field"),
                value -> this.screen.send(WorkshopAction.standingAmount(row.seal(), row.index(), row.kind(), row.amount(), value))));
        field.setTooltip(Tooltip.create(Component.translatable("gui.principiamagica.workshop.board.standing.field.tooltip")));
    }
}
