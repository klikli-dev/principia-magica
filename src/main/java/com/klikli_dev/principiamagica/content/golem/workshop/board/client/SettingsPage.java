// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Settings tab: where the orders are delivered, whether the orders come before the stock targets, and what the workshop is connected to.
 * <p>
 * The delivery place is chosen from a list: automatic, then each container linked to the workshop, with its block, its position and its role. A
 * container that is not loaded is listed but cannot be chosen. Only the workshop's owner changes the settings: for anyone else the settings are
 * inactive, and their tooltips say why.
 */
final class SettingsPage extends BoardPage {

    /**
     * One row of the delivery chooser: the place it would set, and how the row shows it.
     *
     * @param place  the container, or empty for automatic delivery
     * @param icon   the container's block, or empty for automatic
     * @param text   the row's text
     * @param loaded whether the container is loaded, so it can take orders now
     */
    private record Choice(Optional<BlockPos> place, ItemStack icon, Component text, boolean loaded) {
    }

    private final WorkshopSnapshot snapshot;

    SettingsPage(OrderBoardScreen screen, ContentRect bounds, StyleContext style, WorkshopSnapshot snapshot) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.workshop.board.tab.settings"), GuiStyles.sprite("icon_settings"));
        this.snapshot = snapshot;

        if (this.screen.ui().chooser) {
            this.chooser();
            return;
        }

        this.delivery();
        this.priority();
        this.info();
    }

    /**
     * The delivery place, which opens the chooser. Only the owner may open it, and only while the workshop has a container to deliver to, or the
     * automatic place is not the one set.
     */
    private void delivery() {
        Optional<BlockPos> current = this.snapshot.settings().delivery();
        Component label = current.isEmpty()
                ? Component.translatable("gui.principiamagica.workshop.board.settings.delivery.automatic")
                : Component.translatable("gui.principiamagica.workshop.board.settings.delivery.at", current.get().getX(), current.get().getY(),
                current.get().getZ());
        boolean linked = !this.snapshot.info().linked().isEmpty();
        Component tooltip = !ClientOrderBoard.owner()
                ? Component.translatable("gui.principiamagica.workshop.board.refused.not_owner")
                : linked
                ? Component.translatable("gui.principiamagica.workshop.board.settings.delivery.tooltip")
                : Component.translatable("gui.principiamagica.workshop.board.settings.delivery.none");
        this.button(OrderBoardLayout.settingsRow(0), Component.translatable("gui.principiamagica.workshop.board.settings.delivery", label), tooltip,
                ClientOrderBoard.owner() && linked, () -> {
                    this.screen.ui().chooser = true;
                    this.screen.ui().chooserScroll = 0;
                    this.screen.requestRebuild();
                });
    }

    /**
     * The delivery chooser: automatic first, then the linked containers, scrolling, with a choose button for each row and a back button under the
     * list. A row that the workshop cannot deliver to now is listed as not loaded, and its button is inactive.
     */
    private void chooser() {
        List<Choice> choices = this.choices();
        int first = OrderBoardLayout.clampScroll(this.screen.ui().chooserScroll, choices.size(), OrderBoardLayout.LIST_ROWS);
        this.screen.ui().chooserScroll = first;

        OrderBoardLayout.Box list = OrderBoardLayout.LIST;
        this.frame(list);
        int width = list.width();
        OrderBoardLayout.Box choose = new OrderBoardLayout.Box(width - 44, 2, 44, OrderBoardLayout.BUTTON_HEIGHT);
        for (int row = 0; row < OrderBoardLayout.LIST_ROWS && first + row < choices.size(); row++) {
            Choice choice = choices.get(first + row);
            int y = list.y() + row * OrderBoardLayout.ROW_HEIGHT;
            this.add(new ItemIcon(this.x(2), this.y(y), OrderBoardLayout.SLOT, choice.icon()));
            this.text(new OrderBoardLayout.Box(OrderBoardLayout.SLOT + 6, y + OrderBoardLayout.ROW_TEXT_Y, width - OrderBoardLayout.SLOT - 56,
                    OrderBoardLayout.TEXT_HEIGHT), choice.text(), choice.text());
            Component label = Component.translatable("gui.principiamagica.workshop.board.settings.choose");
            Component tooltip = !ClientOrderBoard.owner()
                    ? Component.translatable("gui.principiamagica.workshop.board.refused.not_owner")
                    : choice.loaded()
                    ? Component.translatable("gui.principiamagica.workshop.board.settings.choose.tooltip")
                    : Component.translatable("gui.principiamagica.workshop.board.settings.choose.unloaded");
            boolean active = ClientOrderBoard.owner() && choice.loaded();
            this.button(new OrderBoardLayout.Box(choose.x(), y + choose.y(), choose.width(), choose.height()), label, tooltip, active, () -> {
                this.screen.send(WorkshopAction.delivery(choice.place()));
                this.screen.ui().chooser = false;
                this.screen.requestRebuild();
            });
        }
        this.scroll(OrderBoardLayout.LIST_AREA, OrderBoardLayout.LIST_ROWS, choices.size(), first, step -> {
            this.screen.ui().chooserScroll = OrderBoardLayout.clampScroll(this.screen.ui().chooserScroll + step, choices.size(),
                    OrderBoardLayout.LIST_ROWS);
            this.screen.requestRebuild();
        });

        Component back = Component.translatable("gui.principiamagica.workshop.board.settings.back");
        this.button(new OrderBoardLayout.Box(0, OrderBoardLayout.LIST_AREA.bottom() + 4, list.width(), OrderBoardLayout.BUTTON_HEIGHT), back,
                Component.translatable("gui.principiamagica.workshop.board.settings.back.tooltip"), true, () -> {
                    this.screen.ui().chooser = false;
                    this.screen.requestRebuild();
                });
    }

    /**
     * The rows of the chooser: automatic first, then each linked container of the snapshot, in the snapshot's order.
     */
    private List<Choice> choices() {
        List<Choice> choices = new ArrayList<>();
        choices.add(new Choice(Optional.empty(), ItemStack.EMPTY,
                Component.translatable("gui.principiamagica.workshop.board.settings.choose.automatic"), true));
        for (WorkshopSnapshot.LinkRow link : this.snapshot.info().linked()) {
            BlockPos at = link.pos();
            Component role = Component.translatable(roleKey(link.role()));
            Component text = Component.translatable(
                    link.loaded() ? "gui.principiamagica.workshop.board.settings.choose.link" : "gui.principiamagica.workshop.board.settings.choose.link.unloaded",
                    link.icon().getHoverName(), at.getX(), at.getY(), at.getZ(), role);
            choices.add(new Choice(Optional.of(at), link.icon(), text, link.loaded()));
        }
        return choices;
    }

    private static String roleKey(ContainerRole role) {
        return "hud.principiamagica.stylus.role." + role.getSerializedName();
    }

    /**
     * The priority: orders first, or the stock targets first. The chosen one is framed. Only the owner may change it.
     */
    private void priority() {
        OrderBoardLayout.Box row = OrderBoardLayout.settingsRow(1);
        int half = row.width() / 2 - 2;
        OrderBoardLayout.Box left = new OrderBoardLayout.Box(row.x(), row.y(), half, row.height());
        OrderBoardLayout.Box right = new OrderBoardLayout.Box(row.x() + half + 4, row.y(), half, row.height());
        boolean ordersFirst = this.snapshot.settings().ordersFirst();
        boolean owner = ClientOrderBoard.owner();
        Component notOwner = Component.translatable("gui.principiamagica.workshop.board.refused.not_owner");

        this.button(left, Component.translatable("gui.principiamagica.workshop.board.settings.orders_first"),
                owner ? Component.translatable("gui.principiamagica.workshop.board.settings.orders_first.tooltip") : notOwner, owner,
                () -> this.screen.send(WorkshopAction.ordersFirst(true)));
        this.button(right, Component.translatable("gui.principiamagica.workshop.board.settings.stock_first"),
                owner ? Component.translatable("gui.principiamagica.workshop.board.settings.stock_first.tooltip") : notOwner, owner,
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
