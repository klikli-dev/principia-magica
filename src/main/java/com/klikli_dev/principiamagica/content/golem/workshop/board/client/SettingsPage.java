// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.principiamagica.client.gui.ChoiceSwitch;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;

/**
 * The Settings tab: cartouche header, top inset with deliver, pickup and priority rows, and a 3-row inset list of clickable workshop machines.
 * Also hosts the machine detail page. Choosing a delivery or pickup chest enters world pick mode, see {@link WorldPickMode}.
 * <p>
 * Only the workshop's owner changes settings; clearing a batch is allowed for anyone who may cancel an order, after a confirming click.
 */
final class SettingsPage extends BoardPage {

    private final WorkshopSnapshot snapshot;

    SettingsPage(OrderBoardScreen screen, ContentRect bounds, StyleContext style, WorkshopSnapshot snapshot) {
        super(screen, bounds, style, Component.translatable("gui.principiamagica.workshop.board.tab.settings"), GuiStyles.sprite("icon_settings"));
        this.snapshot = snapshot;
    }

    @Override
    void build() {
        if (this.screen.ui().machine != null) {
            this.machine();
            return;
        }

        this.normalSettings();
    }

    private void normalSettings() {
        Component title = Component.translatable("gui.principiamagica.workshop.board.tab.settings");
        this.cartouche(OrderBoardLayout.SETTINGS_TITLE, title, title);
        this.moveRecipesButton();
        this.frame(OrderBoardLayout.SETTINGS_INSET);
        this.delivery();
        this.pickup();
        this.priority();
        this.machineList();
    }

    private void moveRecipesButton() {
        boolean owner = ClientOrderBoard.owner();
        boolean hasShelf = this.snapshot.info().counts().shelves() > 0;
        boolean hasTablet = this.snapshot.info().golemHasTablet();
        Component label = Component.translatable("gui.principiamagica.workshop.board.settings.move_recipes");
        Component tooltip = !owner ? Component.translatable("gui.principiamagica.workshop.board.refused.not_owner")
                : !hasShelf ? Component.translatable("gui.principiamagica.workshop.board.settings.move_recipes.no_shelf")
                : !hasTablet ? Component.translatable("gui.principiamagica.workshop.board.settings.move_recipes.none")
                : Component.translatable("gui.principiamagica.workshop.board.settings.move_recipes.tooltip");
        this.button(OrderBoardLayout.MOVE_RECIPES_BUTTON, label, tooltip, owner && hasShelf && hasTablet,
                () -> this.screen.send(WorkshopAction.moveTabletsToShelf()));
    }

    /**
     * @return rounded distance in blocks from the order board to {@code pos}
     */
    private int distanceFromBoard(BlockPos pos) {
        return (int) Math.round(Math.sqrt(pos.distSqr(this.screen.board().pos())));
    }

    private Optional<WorkshopSnapshot.LinkRow> linked(BlockPos pos) {
        return this.snapshot.info().linked().stream().filter(link -> link.pos().equals(pos)).findFirst();
    }

    /**
     * Renders either the delivery or pickup row: label, optional chest icon and short value ("Chest, 6 m"), pick button, and reset button when set.
     * Unset rows show "Automatic" / "Same chest" with no icon or reset button. Gone or unloaded chests use {@link GuiStyles#INSET_PROBLEM}.
     */
    private void placeRow(boolean pickup, Optional<BlockPos> current, OrderBoardLayout.Box labelBox, OrderBoardLayout.Box iconBox,
                          OrderBoardLayout.Box valueBox, OrderBoardLayout.Box unsetBox, OrderBoardLayout.Box pickBox, OrderBoardLayout.Box resetBox) {
        boolean owner = ClientOrderBoard.owner();
        boolean hasLinks = !this.snapshot.info().linked().isEmpty();
        Component notOwner = Component.translatable("gui.principiamagica.workshop.board.refused.not_owner");
        Component labelText = Component.translatable(pickup
                ? "gui.principiamagica.workshop.board.settings.pickup.short_label"
                : "gui.principiamagica.workshop.board.settings.delivery.label");
        Component baseTooltip = !owner ? notOwner
                : hasLinks
                ? Component.translatable(pickup
                ? "gui.principiamagica.workshop.board.settings.pickup.tooltip"
                : "gui.principiamagica.workshop.board.settings.delivery.tooltip")
                : Component.translatable("gui.principiamagica.workshop.board.settings.delivery.none");

        this.text(labelBox, labelText, baseTooltip, GuiStyles.LIST_COLOR);

        if (current.isEmpty()) {
            Component unset = Component.translatable(pickup
                    ? "gui.principiamagica.workshop.board.settings.pickup.short_same"
                    : "gui.principiamagica.workshop.board.settings.delivery.automatic");
            this.text(unsetBox, unset, baseTooltip, GuiStyles.LIST_COLOR);
        } else {
            BlockPos at = current.get();
            Optional<WorkshopSnapshot.LinkRow> found = this.linked(at);
            int dist = this.distanceFromBoard(at);
            if (found.isPresent()) {
                WorkshopSnapshot.LinkRow link = found.get();
                this.add(new ItemIcon(this.x(iconBox.x()), this.y(iconBox.y()), iconBox.width(), link.icon()));
                Component shortVal = Component.translatable("gui.principiamagica.workshop.board.settings.place.short",
                        link.icon().getHoverName(), dist);
                Component fullTip = Component.translatable(
                        link.loaded() ? "gui.principiamagica.workshop.board.settings.place.tooltip"
                                : "gui.principiamagica.workshop.board.settings.place.tooltip.unloaded",
                        link.icon().getHoverName(), at.getX(), at.getY(), at.getZ(), dist);
                int color = link.loaded() ? GuiStyles.LIST_COLOR : GuiStyles.INSET_PROBLEM;
                this.text(valueBox, shortVal, fullTip, color);
            } else {
                this.add(new ItemIcon(this.x(iconBox.x()), this.y(iconBox.y()), iconBox.width(), new ItemStack(Items.BARRIER)));
                Component shortVal = Component.translatable("gui.principiamagica.workshop.board.settings.place.missing", dist);
                Component fullTip = Component.translatable("gui.principiamagica.workshop.board.settings.place.tooltip.missing",
                        at.getX(), at.getY(), at.getZ(), dist);
                this.text(valueBox, shortVal, fullTip, GuiStyles.INSET_PROBLEM);
            }
            Component resetTip = owner ? Component.translatable(pickup
                    ? "gui.principiamagica.workshop.board.settings.pickup.reset.tooltip"
                    : "gui.principiamagica.workshop.board.settings.delivery.reset.tooltip") : notOwner;
            this.iconButton(resetBox, "icon_cancel", resetTip, owner, () -> this.screen.send(pickup
                    ? WorkshopAction.pickupChest(Optional.empty())
                    : WorkshopAction.delivery(Optional.empty())));
        }

        Component pickTip = !owner ? notOwner
                : hasLinks
                ? Component.translatable(pickup
                ? "gui.principiamagica.workshop.board.settings.pickup.pick.tooltip"
                : "gui.principiamagica.workshop.board.settings.delivery.pick.tooltip")
                : Component.translatable("gui.principiamagica.workshop.board.settings.delivery.none");
        this.iconButton(pickBox, "icon_pick", pickTip, owner && hasLinks, () -> WorldPickMode.start(this.screen, this.snapshot, pickup));
    }

    private void delivery() {
        this.placeRow(false, this.snapshot.settings().delivery(),
                OrderBoardLayout.DELIVERY_LABEL, OrderBoardLayout.DELIVERY_ICON,
                OrderBoardLayout.DELIVERY_VALUE, OrderBoardLayout.DELIVERY_VALUE_UNSET,
                OrderBoardLayout.DELIVERY_PICK, OrderBoardLayout.DELIVERY_RESET);
    }

    private void pickup() {
        this.placeRow(true, this.snapshot.settings().pickup(),
                OrderBoardLayout.PICKUP_LABEL, OrderBoardLayout.PICKUP_ICON,
                OrderBoardLayout.PICKUP_VALUE, OrderBoardLayout.PICKUP_VALUE_UNSET,
                OrderBoardLayout.PICKUP_PICK, OrderBoardLayout.PICKUP_RESET);
    }

    private void priority() {
        boolean ordersFirst = this.snapshot.settings().ordersFirst();
        boolean owner = ClientOrderBoard.owner();
        Component notOwner = Component.translatable("gui.principiamagica.workshop.board.refused.not_owner");
        Component label = Component.translatable(ordersFirst
                ? "gui.principiamagica.workshop.board.settings.priority.orders_first"
                : "gui.principiamagica.workshop.board.settings.priority.stock_first");
        Component tip = !owner ? notOwner
                : Component.translatable(ordersFirst
                ? "gui.principiamagica.workshop.board.settings.priority.orders_first.tooltip"
                : "gui.principiamagica.workshop.board.settings.priority.stock_first.tooltip");
        this.text(OrderBoardLayout.PRIORITY_LABEL, label, tip, GuiStyles.LIST_COLOR);

        OrderBoardLayout.Box sw = OrderBoardLayout.PRIORITY_SWITCH;
        this.add(new ChoiceSwitch(this.x(sw.x()), this.y(sw.y()),
                GuiStyles.sprite("icon_orders"), GuiStyles.sprite("icon_standing"),
                !ordersFirst, owner,
                Component.translatable("gui.principiamagica.workshop.board.settings.priority.label"),
                tip,
                stockFirst -> this.screen.send(WorkshopAction.ordersFirst(!stockFirst))));
    }

    private void machineList() {
        List<WorkshopSnapshot.MachineRow> rows = this.snapshot.info().machines();
        this.screen.idleStatus(Component.translatable("gui.principiamagica.workshop.board.settings.machines", rows.size()));
        if (rows.isEmpty()) {
            this.centredHint(OrderBoardLayout.MACHINE_EMPTY, Component.translatable("gui.principiamagica.workshop.board.machines.empty"));
            return;
        }
        int first = OrderBoardLayout.clampScroll(this.screen.ui().machinesScroll, rows.size(), OrderBoardLayout.MACHINE_ROWS);
        this.screen.ui().machinesScroll = first;
        OrderBoardLayout.Box list = OrderBoardLayout.MACHINE_LIST;
        this.frame(OrderBoardLayout.MACHINE_FRAME);
        int width = list.width();
        for (int row = 0; row < OrderBoardLayout.MACHINE_ROWS && first + row < rows.size(); row++) {
            WorkshopSnapshot.MachineRow machine = rows.get(first + row);
            int y = list.y() + row * OrderBoardLayout.ROW_HEIGHT;
            Component tooltip = Component.translatable("gui.principiamagica.workshop.board.machines.row.tooltip", machineLine(machine),
                    Component.translatable("gui.principiamagica.workshop.board.machine.state", stateName(machine)), batchLine(machine));
            this.add(new MachineRowButton(this.x(list.x()), this.y(y), width, OrderBoardLayout.ROW_HEIGHT, tooltip, () -> {
                this.screen.ui().machine = machine.pos();
                this.screen.ui().clearAsk = false;
                this.screen.requestRebuild();
            }));
            OrderBoardLayout.Box icon = OrderBoardLayout.listRowIcon();
            this.add(new ItemIcon(this.x(list.x() + icon.x()), this.y(y + icon.y()), OrderBoardLayout.SLOT, machine.block()));
            OrderBoardLayout.Box firstLine = OrderBoardLayout.listRowText(width);
            this.textNoTooltip(new OrderBoardLayout.Box(list.x() + firstLine.x(), y + firstLine.y(), firstLine.width(), firstLine.height()),
                    batchShort(machine), GuiStyles.LIST_COLOR);
            OrderBoardLayout.Box secondLine = OrderBoardLayout.listRowText2(width);
            this.textNoTooltip(new OrderBoardLayout.Box(list.x() + secondLine.x(), y + secondLine.y(), secondLine.width(), secondLine.height()),
                    stateName(machine), GuiStyles.INSET_SECONDARY);
        }
        this.scroll(OrderBoardLayout.MACHINE_LIST_AREA, OrderBoardLayout.MACHINE_ROWS, rows.size(), first, step -> {
            this.screen.ui().machinesScroll = OrderBoardLayout.clampScroll(this.screen.ui().machinesScroll + step, rows.size(),
                    OrderBoardLayout.MACHINE_ROWS);
            this.screen.requestRebuild();
        });
    }

    private void machine() {
        Optional<WorkshopSnapshot.MachineRow> found = this.snapshot.info().machines().stream()
                .filter(row -> row.pos().equals(this.screen.ui().machine)).findFirst();
        if (found.isEmpty()) {
            this.screen.ui().machine = null;
            this.screen.ui().clearAsk = false;
            this.normalSettings();
            return;
        }

        WorkshopSnapshot.MachineRow machine = found.get();
        this.backHeader(OrderBoardLayout.MACHINE_BACK, OrderBoardLayout.MACHINE_NAME,
                machine.block().getHoverName(), machineName(machine),
                Component.translatable("gui.principiamagica.workshop.board.machine.back.tooltip"), () -> {
                    this.screen.ui().machine = null;
                    this.screen.ui().clearAsk = false;
                    this.screen.requestRebuild();
                });

        this.frame(OrderBoardLayout.MACHINE_INFO_INSET);
        Component state = Component.translatable("gui.principiamagica.workshop.board.machine.state", stateName(machine));
        this.text(OrderBoardLayout.MACHINE_STATE, state, state, GuiStyles.LIST_COLOR);
        Component batch = batchLine(machine);
        this.text(OrderBoardLayout.MACHINE_BATCH, batch, batch, GuiStyles.LIST_COLOR);

        this.frame(OrderBoardLayout.MACHINE_SIDES_INSET);
        this.sides(machine);
        this.clearBatch(machine);
    }

    private void clearBatch(WorkshopSnapshot.MachineRow machine) {
        if (machine.batch().isEmpty()) {
            return;
        }

        boolean asked = this.screen.ui().clearAsk;
        Component label = Component.translatable(asked ? "gui.principiamagica.workshop.board.machine.clear.confirm"
                : "gui.principiamagica.workshop.board.machine.clear");
        Component tooltip = Component.translatable(asked ? "gui.principiamagica.workshop.board.machine.clear.confirm.tooltip"
                : "gui.principiamagica.workshop.board.machine.clear.tooltip");
        this.button(OrderBoardLayout.MACHINE_CLEAR, label, tooltip, true, () -> {
            if (!this.screen.ui().clearAsk) {
                this.screen.ui().clearAsk = true;
                this.screen.requestRebuild();
                return;
            }
            this.screen.ui().clearAsk = false;
            this.screen.send(WorkshopAction.clearMachine(machine.pos()));
            this.screen.requestRebuild();
        });
        if (asked) {
            this.button(OrderBoardLayout.MACHINE_CLEAR_KEEP,
                    Component.translatable("gui.principiamagica.workshop.board.machine.clear.keep"),
                    Component.translatable("gui.principiamagica.workshop.board.machine.clear.keep.tooltip"), true, () -> {
                        this.screen.ui().clearAsk = false;
                        this.screen.requestRebuild();
                    });
            this.screen.idleStatus(Component.translatable("gui.principiamagica.workshop.board.machine.clear.confirm_short"));
        }
    }

    /**
     * @return the machine's state as the list and the view show it: not loaded, making, or idle
     */
    static Component stateName(WorkshopSnapshot.MachineRow machine) {
        if (!machine.loaded()) {
            return Component.translatable("gui.principiamagica.workshop.board.machine.state.unloaded");
        }
        if (machine.batch().isPresent()) {
            return Component.translatable("gui.principiamagica.workshop.board.machine.state.making");
        }
        return Component.translatable("gui.principiamagica.workshop.board.machine.state.idle");
    }

    /**
     * @return the machine's block name and position, used as the cartouche tooltip
     */
    static Component machineName(WorkshopSnapshot.MachineRow machine) {
        BlockPos at = machine.pos();
        return Component.translatable("gui.principiamagica.workshop.board.machine.name", machine.block().getHoverName(), at.getX(), at.getY(), at.getZ());
    }

    static Component machineLine(WorkshopSnapshot.MachineRow machine) {
        BlockPos at = machine.pos();
        return Component.translatable("gui.principiamagica.workshop.board.machines.line", machine.block().getHoverName(), at.getX(), at.getY(), at.getZ());
    }

    /**
     * @return the batch in the machine: what it makes and how many are done, or that none runs
     */
    static Component batchLine(WorkshopSnapshot.MachineRow machine) {
        Optional<WorkshopSnapshot.BatchRow> batch = machine.batch();
        if (batch.isEmpty()) {
            return Component.translatable("gui.principiamagica.workshop.board.machine.batch.none");
        }
        WorkshopSnapshot.BatchRow found = batch.get();
        int total = found.crafts() * found.result().getCount();
        return Component.translatable("gui.principiamagica.workshop.board.machine.batch", found.result().getHoverName(), found.collected(), total);
    }

    /**
     * @return the batch of a list row, short enough for the row's first line: "Making Glass, 3 of 8", or that none runs
     */
    static Component batchShort(WorkshopSnapshot.MachineRow machine) {
        Optional<WorkshopSnapshot.BatchRow> batch = machine.batch();
        if (batch.isEmpty()) {
            return Component.translatable("gui.principiamagica.workshop.board.machine.row.batch.none");
        }
        WorkshopSnapshot.BatchRow found = batch.get();
        int total = found.crafts() * found.result().getCount();
        return Component.translatable("gui.principiamagica.workshop.board.machine.row.batch", found.result().getHoverName(), found.collected(), total);
    }

    private void sides(WorkshopSnapshot.MachineRow machine) {
        List<WorkshopSnapshot.SideRow> sides = machine.sides();
        for (int index = 0; index < sides.size(); index++) {
            WorkshopSnapshot.SideRow side = sides.get(index);
            int x = OrderBoardLayout.SIDES_X + (index % 2) * (OrderBoardLayout.SIDES_COL_WIDTH + 2);
            int y = OrderBoardLayout.SIDES_Y + (index / 2) * OrderBoardLayout.SIDE_ROW_HEIGHT;
            this.add(new SideSymbol(this.x(x), this.y(y + 1), side.mode()));
            Component text = Component.translatable("gui.principiamagica.workshop.board.machine.side", MachineSide.faceName(side.side()),
                    side.mode().displayName());
            this.text(new OrderBoardLayout.Box(x + OrderBoardLayout.SIDE_TEXT_X, y,
                    OrderBoardLayout.SIDES_COL_WIDTH - OrderBoardLayout.SIDE_TEXT_X, OrderBoardLayout.TEXT_HEIGHT), text, text, GuiStyles.LIST_COLOR);
        }
    }

    /**
     * Transparent full-row button that draws {@link GuiStyles#ROW_HIGHLIGHT} on hover and provides the row's single combined tooltip.
     */
    private static final class MachineRowButton extends AbstractWidget {

        private final Runnable onPress;

        private MachineRowButton(int x, int y, int width, int height, Component tooltip, Runnable onPress) {
            super(x, y, width, height, tooltip);
            this.onPress = onPress;
            this.setTooltip(Tooltip.create(tooltip));
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            if (this.isMouseOver(mouseX, mouseY)) {
                graphics.fill(this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + this.getHeight(), GuiStyles.ROW_HIGHLIGHT);
            }
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            this.onPress.run();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            output.add(NarratedElementType.TITLE, this.getMessage());
            this.defaultButtonNarrationText(output);
        }
    }

    /**
     * A side's symbol, drawn as the machine face draws its role: square for any, V for input, caret for output,
     * in the role's colour, see {@link WorkshopRenderer#roleColour}.
     */
    private static final class SideSymbol extends AbstractWidget {

        private final MachineSide mode;

        private SideSymbol(int x, int y, MachineSide mode) {
            super(x, y, OrderBoardLayout.SIDE_SYMBOL, OrderBoardLayout.SIDE_SYMBOL, Component.empty());
            this.mode = mode;
            this.active = false;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int colour = 0xFF000000 | WorkshopRenderer.roleColour(this.mode);
            int x = this.getX();
            int y = this.getY();
            switch (this.mode) {
                case ANY -> graphics.fill(x, y, x + OrderBoardLayout.SIDE_SYMBOL, y + OrderBoardLayout.SIDE_SYMBOL, colour);
                case INPUT -> {
                    for (int row = 0; row < 4; row++) {
                        graphics.fill(x + row, y + row, x + OrderBoardLayout.SIDE_SYMBOL - row, y + row + 1, colour);
                    }
                }
                case OUTPUT -> {
                    for (int row = 0; row < 4; row++) {
                        graphics.fill(x + 3 - row, y + row, x + 4 + row, y + row + 1, colour);
                    }
                }
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }
}
