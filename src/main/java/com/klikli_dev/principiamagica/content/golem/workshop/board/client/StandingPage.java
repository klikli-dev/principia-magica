// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Optional;

/**
 * The Standing tab: every keep-in-stock target of the workshop's seals, with the stock its container holds, and the target itself, which the
 * amount field edits. The amount is sent when it is committed, with the amount the server holds at that moment, see {@link StandingField}.
 * <p>
 * While the workshop makes a target in several steps, its row shows what the production does instead of the stock, which moves to the tooltip.
 * There is no cancel button: changing the target ends the production.
 * <p>
 * A container that is not loaded says so, and its target cannot be edited from here. Only the workshop's owner may change a target: for anyone
 * else the field is inactive, and its tooltip says why.
 */
final class StandingPage extends BoardPage {

    private final List<WorkshopSnapshot.StandingRow> rows;

    StandingPage(OrderBoardScreen screen, ContentRect bounds, StyleContext style, WorkshopSnapshot snapshot) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.workshop.board.tab.standing"), GuiStyles.sprite("icon_standing"));
        this.rows = snapshot.standing();

        OrderBoardLayout.Box list = OrderBoardLayout.LIST;
        if (this.rows.isEmpty()) {
            Component none = Component.translatable("gui.principiamagica.workshop.board.standing.none");
            this.hint(new OrderBoardLayout.Box(list.x(), list.y(), list.width(), 2 * OrderBoardLayout.TEXT_HEIGHT), none);
            return;
        }

        int first = OrderBoardLayout.clampScroll(this.screen.ui().standingScroll, this.rows.size(), OrderBoardLayout.LIST_ROWS);
        this.screen.ui().standingScroll = first;
        this.frame(list);
        for (int row = 0; row < OrderBoardLayout.LIST_ROWS && first + row < this.rows.size(); row++) {
            this.row(this.rows.get(first + row), list.y() + row * OrderBoardLayout.ROW_HEIGHT);
        }
        this.scroll(OrderBoardLayout.LIST_AREA, OrderBoardLayout.LIST_ROWS, this.rows.size(), first, step -> {
            this.screen.ui().standingScroll = OrderBoardLayout.clampScroll(this.screen.ui().standingScroll + step, this.rows.size(),
                    OrderBoardLayout.LIST_ROWS);
            this.screen.requestRebuild();
        });
    }

    private void row(WorkshopSnapshot.StandingRow row, int y) {
        Component name = row.kind().getHoverName();
        BlockPos at = row.container();
        Component where = Component.translatable("gui.principiamagica.workshop.board.standing.where", at.getX(), at.getY(), at.getZ());
        this.text(OrderBoardLayout.at(row.making().isPresent() ? OrderBoardLayout.standingNameMaking() : OrderBoardLayout.standingName(), y), name,
                where);

        Component stock = row.current() < 0
                ? Component.translatable("gui.principiamagica.workshop.board.standing.unreachable")
                : Component.translatable("gui.principiamagica.workshop.board.standing.stock", row.current(), row.amount());
        Component stockTooltip = row.current() < 0
                ? Component.translatable("gui.principiamagica.workshop.board.standing.unreachable.tooltip", where)
                : Component.translatable("gui.principiamagica.workshop.board.standing.stock.tooltip", row.current(), row.amount(), where);
        if (row.making().isPresent()) {
            WorkshopSnapshot.StandingRow.Making making = row.making().get();
            this.text(OrderBoardLayout.at(OrderBoardLayout.standingMaking(), y), makingLabel(making),
                    Component.empty().append(stockTooltip).append("\n").append(makingSentence(making)));
        } else {
            this.text(OrderBoardLayout.at(OrderBoardLayout.standingStock(), y), stock, stockTooltip);
        }

        OrderBoardLayout.Box field = OrderBoardLayout.standingField();
        int x = this.x(field.x());
        int fieldY = this.y(y + field.y());
        String key = "standing " + row.seal().asLong() + " " + row.index();
        StandingField amount = this.add(this.screen.keep(key, x, fieldY, field.width(), field.height(), () -> this.standingField(x, fieldY, row)));
        amount.show(row.amount());
        amount.active = ClientOrderBoard.owner() && row.current() >= 0;
        amount.setTooltip(Tooltip.create(this.fieldTooltip(row)));
    }

    /**
     * @return the short label of a production, in the words of the orders' rows: "Collecting x of y", "Crafting x of y" or "Returning n"
     */
    private static Component makingLabel(WorkshopSnapshot.StandingRow.Making making) {
        int count = making.progress().collected();
        int total = making.progress().needed();
        return switch (making.state()) {
            case COLLECTING -> Component.translatable(OrdersPage.shortKey(making.state())).append(" ")
                    .append(Component.translatable(OrdersPage.COLLECTING_OF_SHORT, count, total));
            case CRAFTING -> Component.translatable(OrdersPage.shortKey(making.state())).append(" ")
                    .append(Component.translatable(OrdersPage.CRAFTING_OF_SHORT, count, total));
            default -> Component.translatable(OrdersPage.RETURNING_SHORT, count);
        };
    }

    /**
     * @return the full sentence of a production, for the tooltip. A returning one whose storage is full says so
     */
    private static Component makingSentence(WorkshopSnapshot.StandingRow.Making making) {
        int count = making.progress().collected();
        int total = making.progress().needed();
        return switch (making.state()) {
            case COLLECTING -> Component.translatable(OrdersPage.COLLECTING_OF, count, total);
            case CRAFTING -> Component.translatable(OrdersPage.CRAFTING_OF, count, total);
            default -> Component.translatable(total > 0 ? OrdersPage.RETURNING_FULL : OrdersPage.RETURNING, count);
        };
    }

    /**
     * The field of a target. Its commit looks the target up again, so the amount it sends is the amount the server holds at the time.
     */
    private StandingField standingField(int x, int y, WorkshopSnapshot.StandingRow row) {
        BlockPos seal = row.seal();
        int index = row.index();
        OrderBoardLayout.Box field = OrderBoardLayout.standingField();
        return new StandingField(Minecraft.getInstance().font, x, y, field.width(), field.height(),
                Component.translatable("gui.principiamagica.workshop.board.standing.field"), SealConfig.MAX_STOCK, row.amount(),
                this.screen::isRebuilding, typed -> this.commit(seal, index, typed));
    }

    /**
     * Sends a typed amount for the target, if the server still has the target, the container is loaded, the player owns the workshop, and the amount
     * differs from the one the server holds now. The server checks the amount the player saw, which is the one it holds now.
     */
    private void commit(BlockPos seal, int index, int typed) {
        Optional<WorkshopSnapshot.StandingRow> now = ClientOrderBoard.snapshot().flatMap(board -> board.standing().stream()
                .filter(target -> target.seal().equals(seal) && target.index() == index).findFirst());
        if (now.isEmpty() || now.get().current() < 0 || !ClientOrderBoard.owner() || now.get().amount() == typed) {
            return;
        }

        WorkshopSnapshot.StandingRow target = now.get();
        this.screen.send(WorkshopAction.standingAmount(seal, index, target.kind(), target.amount(), typed));
    }

    /**
     * The tooltip of the field: what it does, why it is inactive when it is, and that 0 removes the target.
     */
    private Component fieldTooltip(WorkshopSnapshot.StandingRow row) {
        if (!ClientOrderBoard.owner()) {
            return Component.translatable("gui.principiamagica.workshop.board.refused.not_owner");
        }

        if (row.current() < 0) {
            return Component.translatable("gui.principiamagica.workshop.board.standing.unreachable.tooltip", row.container().toShortString());
        }

        return Component.translatable("gui.principiamagica.workshop.board.standing.field.tooltip");
    }
}
