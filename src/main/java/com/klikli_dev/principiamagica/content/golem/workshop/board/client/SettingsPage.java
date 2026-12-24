// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Settings tab: where the orders are delivered, whether the orders come before the stock targets, and what the workshop is connected to.
 * Only the workshop's owner changes the settings; the server refuses the change for anyone else, and the screen says so with the tooltips.
 */
final class SettingsPage extends BoardPage {

    private final WorkshopSnapshot snapshot;

    SettingsPage(OrderBoardScreen screen, ContentRect bounds, StyleContext style, WorkshopSnapshot snapshot) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.workshop.board.tab.settings"), GuiStyles.sprite("icon_settings"));
        this.snapshot = snapshot;

        this.delivery();
        this.priority();
        this.info();
    }

    /**
     * The delivery place: automatic, or one of the containers linked to the workshop. Each click moves to the next choice.
     */
    private void delivery() {
        List<Optional<BlockPos>> choices = new ArrayList<>();
        choices.add(Optional.empty());
        this.snapshot.info().linked().forEach(link -> choices.add(Optional.of(link.pos())));

        Optional<BlockPos> current = this.snapshot.settings().delivery();
        int index = Math.max(0, choices.indexOf(current));
        Optional<BlockPos> next = choices.get((index + 1) % choices.size());
        Component label = current.isEmpty()
                ? Component.translatable("gui.principiamagica.workshop.board.settings.delivery.automatic")
                : Component.translatable("gui.principiamagica.workshop.board.settings.delivery.at", current.get().getX(), current.get().getY(),
                current.get().getZ());
        Component tooltip = this.snapshot.info().linked().isEmpty()
                ? Component.translatable("gui.principiamagica.workshop.board.settings.delivery.none")
                : Component.translatable("gui.principiamagica.workshop.board.settings.delivery.tooltip");
        this.button(OrderBoardLayout.settingsRow(0), Component.translatable("gui.principiamagica.workshop.board.settings.delivery", label),
                tooltip, !this.snapshot.info().linked().isEmpty() || current.isPresent(),
                () -> this.screen.send(WorkshopAction.delivery(next)));
    }

    /**
     * The priority: orders first, or the stock targets first. The chosen one is framed.
     */
    private void priority() {
        OrderBoardLayout.Box row = OrderBoardLayout.settingsRow(1);
        int half = row.width() / 2 - 2;
        OrderBoardLayout.Box left = new OrderBoardLayout.Box(row.x(), row.y(), half, row.height());
        OrderBoardLayout.Box right = new OrderBoardLayout.Box(row.x() + half + 4, row.y(), half, row.height());
        boolean ordersFirst = this.snapshot.settings().ordersFirst();

        this.button(left, Component.translatable("gui.principiamagica.workshop.board.settings.orders_first"),
                Component.translatable("gui.principiamagica.workshop.board.settings.orders_first.tooltip"), true,
                () -> this.screen.send(WorkshopAction.ordersFirst(true)));
        this.button(right, Component.translatable("gui.principiamagica.workshop.board.settings.stock_first"),
                Component.translatable("gui.principiamagica.workshop.board.settings.stock_first.tooltip"), true,
                () -> this.screen.send(WorkshopAction.ordersFirst(false)));
        OrderBoardLayout.Box framed = ordersFirst ? left : right;
        this.add(new GuiSpriteWidget(this.x(framed.x()), this.y(framed.y()), framed.width(), framed.height(), GuiStyles.sprite("button_selected")));
    }

    /**
     * What the workshop is connected to: the loaded golems, the shelves, and the linked containers.
     */
    private void info() {
        Component golems = Component.translatable("gui.principiamagica.workshop.board.settings.golems", this.snapshot.info().golems());
        this.text(OrderBoardLayout.settingsRow(2), golems, golems);
        Component shelves = Component.translatable("gui.principiamagica.workshop.board.settings.shelves", this.snapshot.info().shelves());
        this.text(OrderBoardLayout.settingsRow(3), shelves, shelves);
        Component linked = Component.translatable("gui.principiamagica.workshop.board.settings.linked", this.snapshot.info().linked().size());
        this.text(OrderBoardLayout.settingsRow(4), linked, linked);
    }
}
