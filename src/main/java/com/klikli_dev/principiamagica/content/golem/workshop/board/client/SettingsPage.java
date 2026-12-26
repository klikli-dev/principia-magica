// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.TooltipAreaWidget;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.content.golem.workshop.client.WorkshopRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Settings tab: where the orders are delivered, whether the orders come before the stock targets, what the workshop is connected to, and its
 * machines.
 * <p>
 * The delivery place is chosen from a list: automatic, then each container linked to the workshop, with its block, its position and its role. A
 * container that is not loaded is listed but cannot be chosen. Only the workshop's owner changes the settings: for anyone else the settings are
 * inactive, and their tooltips say why.
 * <p>
 * The machines row opens the list of the marked machines, each with its state. A machine opens its view: its batch and what is owed, its fuel, its
 * sides as text, and the fuel and the clearing of its batch. The fuel is the owner's, and clearing a batch is for anyone who may cancel an order at
 * the board, after a second click that confirms it.
 */
final class SettingsPage extends BoardPage {

    /**
     * The top of the fuel row of a machine: the fuel cell, then the amount buttons and the remove button, centred on it.
     */
    private static final int FUEL_ROW_Y = 96;

    /**
     * The top of the clear row of a machine, under the fuel row.
     */
    private static final int CLEAR_ROW_Y = 116;

    /**
     * The sides of a machine: two columns of rows from this top, each row as tall as its text.
     */
    private static final int SIDES_Y = 58;
    private static final int SIDE_ROW_HEIGHT = 10;
    private static final int SIDE_SYMBOL = 7;
    private static final int SIDE_TEXT_X = 10;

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
        if (this.screen.ui().machines) {
            if (this.screen.ui().machine != null) {
                this.machine();
            } else {
                this.machineList();
            }
            return;
        }

        this.delivery();
        this.pickup();
        this.priority();
        this.info();
        this.machinesRow();
    }

    /**
     * The pickup chest, which opens the chooser for it: the waiting items are emptied into it. Only the owner may open it, and only while the workshop
     * has a container to pick. Automatic is the delivery place.
     */
    private void pickup() {
        Optional<BlockPos> current = this.snapshot.settings().pickup();
        Component place = current.isEmpty()
                ? Component.translatable("gui.principiamagica.workshop.board.settings.pickup.same")
                : Component.translatable("gui.principiamagica.workshop.board.settings.delivery.at", current.get().getX(), current.get().getY(),
                current.get().getZ());
        boolean linked = !this.snapshot.info().linked().isEmpty();
        Component tooltip = !ClientOrderBoard.owner()
                ? Component.translatable("gui.principiamagica.workshop.board.refused.not_owner")
                : linked
                ? Component.translatable("gui.principiamagica.workshop.board.settings.pickup.tooltip")
                : Component.translatable("gui.principiamagica.workshop.board.settings.delivery.none");
        this.button(OrderBoardLayout.settingsRow(1), Component.translatable("gui.principiamagica.workshop.board.settings.pickup", place), tooltip,
                ClientOrderBoard.owner() && linked, () -> {
                    this.screen.ui().chooser = true;
                    this.screen.ui().chooserPickup = true;
                    this.screen.ui().chooserScroll = 0;
                    this.screen.requestRebuild();
                });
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
                    this.screen.ui().chooserPickup = false;
                    this.screen.ui().chooserScroll = 0;
                    this.screen.requestRebuild();
                });
    }

    /**
     * The delivery chooser: automatic first, then the linked containers, scrolling, with a choose button for each row and a back button under the
     * list. A row that the workshop cannot deliver to now is listed as not loaded, and its button is inactive.
     */
    private void chooser() {
        List<Choice> choices = this.choices(this.screen.ui().chooserPickup);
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
                this.screen.send(this.screen.ui().chooserPickup
                        ? WorkshopAction.pickupChest(choice.place())
                        : WorkshopAction.delivery(choice.place()));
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
    private List<Choice> choices(boolean pickup) {
        List<Choice> choices = new ArrayList<>();
        // The automatic row of the pickup chest is the delivery place: the chest is empty, so the delivery place is used
        choices.add(new Choice(Optional.empty(), ItemStack.EMPTY,
                Component.translatable(pickup
                        ? "gui.principiamagica.workshop.board.settings.choose.pickup_automatic"
                        : "gui.principiamagica.workshop.board.settings.choose.automatic"), true));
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
        OrderBoardLayout.Box row = OrderBoardLayout.settingsRow(2);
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
        this.add(new SelectionFrame(this.x(framed.x()), this.y(framed.y()), framed.width(), framed.height()));
    }

    /**
     * What the workshop is connected to: the loaded golems, the shelves, and the linked containers.
     */
    private void info() {
        Component golems = Component.translatable("gui.principiamagica.workshop.board.settings.golems", this.snapshot.info().golems());
        this.text(OrderBoardLayout.settingsRow(3), golems, golems);
        var counts = this.snapshot.info().counts();
        Component shelves = Component.translatable("gui.principiamagica.workshop.board.settings.shelves",
                counts.shelves(), counts.silos(), counts.mats(), counts.desks());
        this.text(OrderBoardLayout.settingsRow(4), shelves, shelves);
        Component linked = Component.translatable("gui.principiamagica.workshop.board.settings.linked", this.snapshot.info().linked().size());
        this.text(OrderBoardLayout.settingsRow(5), linked, linked);
    }

    /**
     * The machines row: how many machines are marked, and it opens their list.
     */
    private void machinesRow() {
        int count = this.snapshot.info().machines().size();
        Component label = Component.translatable("gui.principiamagica.workshop.board.settings.machines", count);
        Component tooltip = Component.translatable("gui.principiamagica.workshop.board.settings.machines.tooltip");
        this.button(OrderBoardLayout.settingsRow(6), label, tooltip, true, () -> {
            this.screen.ui().machines = true;
            this.screen.ui().machinesScroll = 0;
            this.screen.ui().machine = null;
            this.screen.requestRebuild();
        });
    }

    /**
     * The list of the workshop's machines, in the order of the parts, scrolling, with an open button for each row and a back button under it. With no
     * machine marked, the list says how to mark one.
     */
    private void machineList() {
        List<WorkshopSnapshot.MachineRow> rows = this.snapshot.info().machines();
        OrderBoardLayout.Box list = OrderBoardLayout.LIST;
        if (rows.isEmpty()) {
            this.hint(OrderBoardLayout.LIST_AREA, Component.translatable("gui.principiamagica.workshop.board.machines.empty"));
        } else {
            int first = OrderBoardLayout.clampScroll(this.screen.ui().machinesScroll, rows.size(), OrderBoardLayout.LIST_ROWS);
            this.screen.ui().machinesScroll = first;
            this.frame(list);
            int width = list.width();
            OrderBoardLayout.Box open = new OrderBoardLayout.Box(width - 44, 2, 44, OrderBoardLayout.BUTTON_HEIGHT);
            for (int row = 0; row < OrderBoardLayout.LIST_ROWS && first + row < rows.size(); row++) {
                WorkshopSnapshot.MachineRow machine = rows.get(first + row);
                int y = list.y() + OrderBoardLayout.LIST_TOP + row * OrderBoardLayout.ROW_HEIGHT;
                this.add(new ItemIcon(this.x(2), this.y(y), OrderBoardLayout.SLOT, machine.block()));
                int textWidth = width - OrderBoardLayout.SLOT - 56;
                Component batch = batchShort(machine);
                this.text(new OrderBoardLayout.Box(OrderBoardLayout.SLOT + 6, y, textWidth, OrderBoardLayout.TEXT_HEIGHT), batch, batch);
                Component fuel = fuelShort(machine);
                this.text(new OrderBoardLayout.Box(OrderBoardLayout.SLOT + 6, y + OrderBoardLayout.TEXT_HEIGHT, textWidth,
                        OrderBoardLayout.TEXT_HEIGHT), fuel, fuel);
                Component tooltip = Component.translatable("gui.principiamagica.workshop.board.machines.row.tooltip", machineLine(machine),
                        Component.translatable("gui.principiamagica.workshop.board.machine.state", stateName(machine)), batchLine(machine),
                        fuelLine(machine));
                this.add(new TooltipAreaWidget(this.x(OrderBoardLayout.SLOT + 6), this.y(y), textWidth, OrderBoardLayout.ROW_HEIGHT, tooltip));
                this.button(new OrderBoardLayout.Box(open.x(), y + open.y(), open.width(), open.height()),
                        Component.translatable("gui.principiamagica.workshop.board.machines.open"),
                        Component.translatable("gui.principiamagica.workshop.board.machines.open.tooltip"), true, () -> {
                            this.screen.ui().machine = machine.pos();
                            this.screen.ui().clearAsk = false;
                            this.screen.requestRebuild();
                        });
            }
            this.scroll(OrderBoardLayout.LIST_AREA, OrderBoardLayout.LIST_ROWS, rows.size(), first, step -> {
                this.screen.ui().machinesScroll = OrderBoardLayout.clampScroll(this.screen.ui().machinesScroll + step, rows.size(),
                        OrderBoardLayout.LIST_ROWS);
                this.screen.requestRebuild();
            });
        }

        Component back = Component.translatable("gui.principiamagica.workshop.board.settings.back");
        this.button(new OrderBoardLayout.Box(0, OrderBoardLayout.LIST_AREA.bottom() + 4, list.width(), OrderBoardLayout.BUTTON_HEIGHT), back,
                Component.translatable("gui.principiamagica.workshop.board.settings.back.tooltip"), true, () -> {
                    this.screen.ui().machines = false;
                    this.screen.requestRebuild();
                });
    }

    /**
     * One machine: its block and position, its state, its batch, its fuel, its sides as text, the fuel buttons, the clear of its batch, and back to
     * the list. A machine that is no longer in the workshop shows the list again.
     */
    private void machine() {
        Optional<WorkshopSnapshot.MachineRow> found = this.snapshot.info().machines().stream()
                .filter(row -> row.pos().equals(this.screen.ui().machine)).findFirst();
        if (found.isEmpty()) {
            this.screen.ui().machine = null;
            this.screen.ui().clearAsk = false;
            this.machineList();
            return;
        }

        WorkshopSnapshot.MachineRow machine = found.get();
        int width = OrderBoardLayout.CONTENT.width();
        this.add(new ItemIcon(this.x(0), this.y(0), OrderBoardLayout.SLOT, machine.block()));
        Component name = machineName(machine);
        this.text(new OrderBoardLayout.Box(OrderBoardLayout.SLOT + 6, OrderBoardLayout.ROW_TEXT_Y, width - OrderBoardLayout.SLOT - 6,
                OrderBoardLayout.TEXT_HEIGHT), name, name);
        Component state = Component.translatable("gui.principiamagica.workshop.board.machine.state", stateName(machine));
        this.text(new OrderBoardLayout.Box(0, 22, width, OrderBoardLayout.TEXT_HEIGHT), state, state);
        Component batch = batchLine(machine);
        this.text(new OrderBoardLayout.Box(0, 34, width, OrderBoardLayout.TEXT_HEIGHT), batch, batch);
        Component fuel = fuelLine(machine);
        this.text(new OrderBoardLayout.Box(0, 46, width, OrderBoardLayout.TEXT_HEIGHT), fuel, fuel);
        this.sides(machine, width);
        this.fuelButtons(machine);
        this.clearBatch(machine, width);

        Component back = Component.translatable("gui.principiamagica.workshop.board.settings.back");
        this.button(new OrderBoardLayout.Box(0, 156, width, OrderBoardLayout.BUTTON_HEIGHT), back,
                Component.translatable("gui.principiamagica.workshop.board.machine.back.tooltip"), true, () -> {
                    this.screen.ui().machine = null;
                    this.screen.ui().clearAsk = false;
                    this.screen.requestRebuild();
                });
    }

    /**
     * The fuel buttons at y 82: set the fuel held on the cursor as the target, one less or one more of the target, and remove the target. Only the
     * owner may change the fuel. The target's amount keeps its value when the fuel is set, or starts at one.
     */
    private void fuelButtons(WorkshopSnapshot.MachineRow machine) {
        boolean owner = ClientOrderBoard.owner();
        Component notOwner = Component.translatable("gui.principiamagica.workshop.board.refused.not_owner");
        ItemStack carried = this.screen.getMenu().getCarried();
        Minecraft minecraft = Minecraft.getInstance();
        boolean fuelCarried = !carried.isEmpty() && minecraft.level != null && minecraft.level.fuelValues().isFuel(carried);
        int target = machine.fuelTarget();
        boolean hasFuel = !machine.fuel().isEmpty() && target > 0;
        int y = FUEL_ROW_Y;

        // the fuel cell takes the item on the cursor, or one dragged from JEI, which the screen's ghost handler sends
        Component cellTooltip = !owner ? notOwner
                : fuelCarried ? Component.translatable("gui.principiamagica.workshop.board.machine.fuel.set.tooltip")
                : Component.translatable("gui.principiamagica.workshop.board.machine.fuel.set.needs_fuel");
        ItemStack shown = target > 0 ? machine.fuel() : ItemStack.EMPTY;
        this.add(new FuelCell(this.x(0), this.y(y - 2), shown, owner && fuelCarried,
                () -> this.screen.send(WorkshopAction.machineFuel(machine.pos(), carried.copyWithCount(1), Math.max(1, target)))));
        this.add(new TooltipAreaWidget(this.x(0), this.y(y - 2), OrderBoardLayout.SLOT, OrderBoardLayout.SLOT, cellTooltip));
        if (owner) {
            this.screen.setFuelDrop(new Rect2i(this.x(0), this.y(y - 2), OrderBoardLayout.SLOT, OrderBoardLayout.SLOT), machine.pos(), Math.max(1, target));
        }
        Component cellLabel = Component.translatable("gui.principiamagica.workshop.board.machine.fuel.cell");
        this.text(new OrderBoardLayout.Box(OrderBoardLayout.SLOT + 4, y + 2, 60, OrderBoardLayout.TEXT_HEIGHT), cellLabel, cellTooltip);

        this.button(new OrderBoardLayout.Box(88, y, 16, OrderBoardLayout.BUTTON_HEIGHT), Component.literal("-"),
                !owner ? notOwner : Component.translatable("gui.principiamagica.workshop.board.machine.fuel.less.tooltip"),
                owner && hasFuel && target > 1, () -> this.screen.send(WorkshopAction.machineFuel(machine.pos(), machine.fuel(), target - 1)));
        this.button(new OrderBoardLayout.Box(106, y, 16, OrderBoardLayout.BUTTON_HEIGHT), Component.literal("+"),
                !owner ? notOwner : Component.translatable("gui.principiamagica.workshop.board.machine.fuel.more.tooltip"),
                owner && hasFuel && target < Machine.Fuel.MAX_AMOUNT, () -> this.screen.send(WorkshopAction.machineFuel(machine.pos(), machine.fuel(),
                        target + 1)));

        this.button(new OrderBoardLayout.Box(124, y, 56, OrderBoardLayout.BUTTON_HEIGHT),
                Component.translatable("gui.principiamagica.workshop.board.machine.fuel.remove"),
                !owner ? notOwner : Component.translatable("gui.principiamagica.workshop.board.machine.fuel.remove.tooltip"),
                owner && target > 0, () -> this.screen.send(WorkshopAction.machineFuel(machine.pos(), ItemStack.EMPTY, 0)));
    }

    /**
     * The clear of the machine's batch, at y 102, when a batch runs. The first click asks, and the confirmation says where the items go and what
     * stays; the second click clears it. Anyone who may cancel an order at the board may clear a batch, as the server checks.
     */
    private void clearBatch(WorkshopSnapshot.MachineRow machine, int width) {
        if (machine.batch().isEmpty()) {
            return;
        }

        boolean asked = this.screen.ui().clearAsk;
        Component label = Component.translatable(asked ? "gui.principiamagica.workshop.board.machine.clear.confirm"
                : "gui.principiamagica.workshop.board.machine.clear");
        Component tooltip = Component.translatable(asked ? "gui.principiamagica.workshop.board.machine.clear.confirm.tooltip"
                : "gui.principiamagica.workshop.board.machine.clear.tooltip");
        this.button(new OrderBoardLayout.Box(0, CLEAR_ROW_Y, 96, OrderBoardLayout.BUTTON_HEIGHT), label, tooltip, true, () -> {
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
            this.button(new OrderBoardLayout.Box(100, CLEAR_ROW_Y, 56, OrderBoardLayout.BUTTON_HEIGHT),
                    Component.translatable("gui.principiamagica.workshop.board.machine.clear.keep"),
                    Component.translatable("gui.principiamagica.workshop.board.machine.clear.keep.tooltip"), true, () -> {
                        this.screen.ui().clearAsk = false;
                        this.screen.requestRebuild();
                    });
            Component confirm = Component.translatable("gui.principiamagica.workshop.board.machine.clear.confirm_text");
            this.hint(new OrderBoardLayout.Box(0, 120, width, 3 * OrderBoardLayout.TEXT_HEIGHT), confirm);
        }
    }

    /**
     * @return the machine's state as the list and the view show it: not loaded, stuck, making, out of fuel, or idle
     */
    static Component stateName(WorkshopSnapshot.MachineRow machine) {
        if (!machine.loaded()) {
            return Component.translatable("gui.principiamagica.workshop.board.machine.state.unloaded");
        }
        Optional<WorkshopSnapshot.BatchRow> batch = machine.batch();
        if (batch.isPresent()) {
            if (batch.get().waitingFuel()) {
                return Component.translatable("gui.principiamagica.workshop.board.machine.state.waiting_fuel");
            }
            return Component.translatable(batch.get().state() == MachineBatch.State.STUCK
                    ? "gui.principiamagica.workshop.board.machine.state.stuck"
                    : "gui.principiamagica.workshop.board.machine.state.making");
        }
        if (machine.fuelTarget() > 0 && machine.fuelHeld() == 0) {
            return Component.translatable("gui.principiamagica.workshop.board.machine.state.no_fuel");
        }
        return Component.translatable("gui.principiamagica.workshop.board.machine.state.idle");
    }

    /**
     * @return the machine's block name and position, the first line of the view
     */
    static Component machineName(WorkshopSnapshot.MachineRow machine) {
        BlockPos at = machine.pos();
        return Component.translatable("gui.principiamagica.workshop.board.machine.name", machine.block().getHoverName(), at.getX(), at.getY(), at.getZ());
    }

    /**
     * @return the first line of a list row: the machine's name and its position; the state is the row's second line
     */
    static Component machineLine(WorkshopSnapshot.MachineRow machine) {
        BlockPos at = machine.pos();
        return Component.translatable("gui.principiamagica.workshop.board.machines.line", machine.block().getHoverName(), at.getX(), at.getY(), at.getZ());
    }

    /**
     * @return the batch in the machine: what it makes, how many of it are made so far, out of the total its crafts make; or that none runs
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
     * @return the fuel: the target's fuel with the amount the machine holds of it, or what the fuel slot holds when there is no target, or that none is set
     */
    static Component fuelLine(WorkshopSnapshot.MachineRow machine) {
        Component held = machine.fuelHeld() < 0
                ? Component.translatable("gui.principiamagica.workshop.board.machine.fuel.unloaded")
                : Component.literal(String.valueOf(machine.fuelHeld()));
        if (machine.fuelTarget() > 0) {
            return Component.translatable("gui.principiamagica.workshop.board.machine.fuel", machine.fuel().getHoverName(), held, machine.fuelTarget());
        }
        if (!machine.fuel().isEmpty()) {
            return Component.translatable("gui.principiamagica.workshop.board.machine.fuel.slot", machine.fuel().getHoverName(), held);
        }
        return Component.translatable("gui.principiamagica.workshop.board.machine.fuel.none");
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

    /**
     * @return the fuel of a list row, short enough for the row's second line: "Coal 15/16", or that none is set
     */
    static Component fuelShort(WorkshopSnapshot.MachineRow machine) {
        if (machine.fuelTarget() > 0) {
            return Component.translatable("gui.principiamagica.workshop.board.machine.row.fuel", machine.fuel().getHoverName(),
                    machine.fuelHeld() < 0 ? Component.translatable("gui.principiamagica.workshop.board.machine.fuel.unloaded") : machine.fuelHeld(),
                    machine.fuelTarget());
        }
        if (!machine.fuel().isEmpty()) {
            return Component.translatable("gui.principiamagica.workshop.board.machine.row.fuel.slot", machine.fuel().getHoverName(), machine.fuelHeld());
        }
        return Component.translatable("gui.principiamagica.workshop.board.machine.row.fuel.none");
    }

    /**
     * The sides of a machine as a compact list: two columns of three rows, each side with the symbol its face wears on the machine, and its role. A
     * side with no role shows the square, as its face does.
     */
    private void sides(WorkshopSnapshot.MachineRow machine, int width) {
        int column = width / 2;
        List<WorkshopSnapshot.SideRow> sides = machine.sides();
        for (int index = 0; index < sides.size(); index++) {
            WorkshopSnapshot.SideRow side = sides.get(index);
            int x = (index % 2) * column;
            int y = SIDES_Y + (index / 2) * SIDE_ROW_HEIGHT;
            this.add(new SideSymbol(this.x(x), this.y(y + 1), side.mode()));
            Component text = Component.translatable("gui.principiamagica.workshop.board.machine.side", MachineSide.faceName(side.side()),
                    side.mode().displayName());
            this.text(new OrderBoardLayout.Box(x + SIDE_TEXT_X, y, column - SIDE_TEXT_X - 4, OrderBoardLayout.TEXT_HEIGHT), text, text);
        }
    }

    /**
     * A side's symbol, drawn as the machine face draws its role: a square for a side with no role, a V for input, a diamond for fuel, and a caret for
     * output, in the role's colour, see {@link WorkshopRenderer#roleColour}.
     */
    private static final class SideSymbol extends AbstractWidget {

        private final MachineSide mode;

        private SideSymbol(int x, int y, MachineSide mode) {
            super(x, y, SIDE_SYMBOL, SIDE_SYMBOL, Component.empty());
            this.mode = mode;
            this.active = false;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int colour = 0xFF000000 | WorkshopRenderer.roleColour(this.mode);
            int x = this.getX();
            int y = this.getY();
            switch (this.mode) {
                case ANY -> graphics.fill(x, y, x + SIDE_SYMBOL, y + SIDE_SYMBOL, colour);
                case INPUT -> {
                    for (int row = 0; row < 4; row++) {
                        graphics.fill(x + row, y + row, x + SIDE_SYMBOL - row, y + row + 1, colour);
                    }
                }
                case FUEL -> {
                    for (int row = 0; row < SIDE_SYMBOL; row++) {
                        int half = 3 - Math.abs(row - 3);
                        graphics.fill(x + 3 - half, y + row, x + 4 + half, y + row + 1, colour);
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

    /**
     * The fuel cell of a machine: a slot that shows the machine's fuel target. It takes the item on the cursor when it is active, and a drag from JEI
     * is taken by the order board's ghost handler, see {@link OrderBoardScreen#setFuelDrop}.
     */
    private static final class FuelCell extends AbstractWidget {

        private final ItemStack shown;
        private final Runnable onPress;

        private FuelCell(int x, int y, ItemStack shown, boolean active, Runnable onPress) {
            super(x, y, OrderBoardLayout.SLOT, OrderBoardLayout.SLOT, Component.empty());
            this.shown = shown;
            this.onPress = onPress;
            this.active = active;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int size = OrderBoardLayout.SLOT;
            GuiStyles.sprite("slot").extractRenderState(graphics, this.getX(), this.getY(), size, size);
            if (!this.shown.isEmpty()) {
                graphics.item(this.shown, this.getX() + 1, this.getY() + 1);
            }
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            this.onPress.run();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }
}
