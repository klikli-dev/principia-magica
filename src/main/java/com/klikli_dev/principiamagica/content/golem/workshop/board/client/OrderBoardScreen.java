// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.screen.GuiHost;
import com.klikli_dev.codedefinedgui.api.screen.page.Tab;
import com.klikli_dev.codedefinedgui.api.screen.page.TabHost;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.api.widget.TooltipAreaWidget;
import com.klikli_dev.principiamagica.client.gui.AmountField;
import com.klikli_dev.principiamagica.client.gui.AmountInput;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardMenu;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopAction;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopPreviewRequest;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The order board's screen: a tab rail, and one panel with the tab's page. The pages show the snapshot the server last sent, see
 * {@link ClientOrderBoard}; every change is sent to the server as a {@link WorkshopAction}, which the server validates and answers with a new
 * snapshot.
 * <p>
 * A new snapshot rebuilds the pages on the next client tick, and the screen keeps its state across the rebuild: the tab, the search, the selection,
 * the scrolls, and the input fields. An input field is kept as the same widget while it stays in its place (see {@link #keep}), so its text, cursor
 * and focus survive; the focus is restored after the rebuild, because a rebuild clears it.
 * <p>
 * The screen closes when the menu is no longer valid: the board is gone, or the player walks out of reach.
 */
public class OrderBoardScreen extends AbstractContainerScreen<OrderBoardMenu> implements GuiHost {

    public static final int WIDTH = OrderBoardLayout.WIDTH;
    public static final int HEIGHT = OrderBoardLayout.HEIGHT;

    private final OrderBoardUi ui = new OrderBoardUi();
    private final List<BoardPage> pages = new ArrayList<>();
    private @Nullable TabHost tabs;
    private @Nullable FuelDrop fuelDrop;
    /**
     * The input widgets kept across rebuilds, by their key, see {@link #keep}.
     */
    private final Map<String, AbstractWidget> kept = new HashMap<>();
    /**
     * The keys the current build shows; the kept widgets with other keys are dropped at the end of the build.
     */
    private final Set<String> shown = new HashSet<>();
    /**
     * The scroll bars of the current build, which take the mouse wheel over their boxes.
     */
    private final List<BoardScroll> scrolls = new ArrayList<>();
    private boolean rebuildPending;
    /** Whether a fuel was on the cursor when the page was built, see {@link #carriesFuel()}. */
    private boolean carriedFuelAtBuild;
    /**
     * When the ingredient preview is asked for, see {@link PreviewRequests}.
     */
    private final PreviewRequests previews = new PreviewRequests();
    /**
     * Whether the widgets are being rebuilt now, so a focus change is the rebuild's and not the player's.
     */
    private boolean rebuilding;
    /**
     * The client's tick count, counted by the screen, which the pauses of the fields are measured in.
     */
    private long ticks;
    /**
     * The server's reason for the last refused action, shown until the next action is sent.
     */
    private @Nullable Component refusal;

    public OrderBoardScreen(OrderBoardMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, WIDTH, HEIGHT);
    }

    /**
     * @return the board this screen shows, with its dimension
     */
    public GlobalPos board() {
        return GlobalPos.of(this.minecraft.level.dimension(), this.menu.boardPos());
    }

    @Override
    protected void init() {
        super.init();
        this.pages.clear();
        this.tabs = null;
        this.fuelDrop = null;
        this.carriedFuelAtBuild = this.carriesFuel();
        this.shown.clear();
        this.scrolls.clear();

        ContentRect panel = new ContentRect(this.leftPos + OrderBoardLayout.PANEL_X, this.topPos + OrderBoardLayout.PANEL_Y,
                OrderBoardLayout.PANEL_WIDTH, OrderBoardLayout.PANEL_HEIGHT);
        ContentRect content = new ContentRect(panel.x() + OrderBoardLayout.CONTENT.x(), panel.y() + OrderBoardLayout.CONTENT.y(),
                OrderBoardLayout.CONTENT.width(), OrderBoardLayout.CONTENT.height());
        StyleContext style = GuiStyles.context();
        this.addGuiWidget(new GuiSpriteWidget(panel.x(), panel.y(), panel.width(), panel.height(), GuiStyles.sprite("panel")));

        Optional<WorkshopSnapshot> snapshot = ClientOrderBoard.snapshot();
        if (snapshot.isEmpty()) {
            Component none = Component.translatable("gui.principiamagica.workshop.board.none");
            this.addGuiWidget(new LabelWidget(content.x(), content.y(), content.width(), OrderBoardLayout.TEXT_HEIGHT * 2, () -> none)
                    .withStyle(style));
            this.dropUnshown();
            return;
        }

        WorkshopSnapshot board = snapshot.get();
        this.pages.add(new CraftPage(this, content, style, board));
        this.pages.add(new OrdersPage(this, content, style, board));
        this.pages.add(new StandingPage(this, content, style, board));
        this.pages.add(new SettingsPage(this, content, style, board));
        List<Tab> tabs = List.copyOf(this.pages);

        this.tabs = new TabHost(this, panel, tabs, this::selectTab, style);
        this.tabs.select(this.ui.tab);
        this.dropUnshown();

        if (this.refusal != null) {
            Component reason = this.refusal;
            OrderBoardLayout.Box status = OrderBoardLayout.STATUS;
            this.addGuiWidget(new LabelWidget(content.x() + status.x(), content.y() + status.y(), status.width(), status.height(), () -> reason)
                    .withStyle(style).withMaxLines(1));
            this.addGuiWidget(new TooltipAreaWidget(content.x() + status.x(), content.y() + status.y(), status.width(), status.height(), reason));
        } else if (board.info().asleep()) {
            // Shown where a refusal or a waiting line goes: the counts are the last known ones, and the orders go on when the workshop loads
            Component asleep = Component.translatable("gui.principiamagica.workshop.board.asleep");
            OrderBoardLayout.Box status = OrderBoardLayout.STATUS;
            this.addGuiWidget(new LabelWidget(content.x() + status.x(), content.y() + status.y(), status.width(), status.height(), () -> asleep)
                    .withStyle(style).withMaxLines(1));
            this.addGuiWidget(new TooltipAreaWidget(content.x() + status.x(), content.y() + status.y(), status.width(), status.height(), asleep));
        }
    }

    /**
     * Adds the scroll bar of a page's view, so that the mouse wheel over it scrolls the view.
     *
     * @param scroll the bar, which the page adds as a widget too
     */
    void registerScroll(BoardScroll scroll) {
        this.scrolls.add(scroll);
    }

    /**
     * Returns the input widget kept under the key if it is still at the place, otherwise a new one from the supplier, which is kept under the key.
     * A kept widget that moved is replaced; the one it replaces is dropped. The page adds the widget it gets.
     *
     * @param key    the widget's key, unique on the screen
     * @param x      the absolute left edge
     * @param y      the absolute top edge
     * @param width  the width
     * @param height the height
     * @param create makes the widget when there is none at the place
     * @param <T>    the widget's type
     * @return the kept widget, or the new one
     */
    @SuppressWarnings("unchecked")
    <T extends AbstractWidget> T keep(String key, int x, int y, int width, int height, Supplier<T> create) {
        this.shown.add(key);
        AbstractWidget existing = this.kept.get(key);
        if (existing != null && existing.getX() == x && existing.getY() == y && existing.getWidth() == width && existing.getHeight() == height) {
            return (T) existing;
        }

        if (existing instanceof AmountInput input) {
            input.commitPending();
        }
        T created = create.get();
        this.kept.put(key, created);
        return created;
    }

    /**
     * Drops the kept widgets that this build did not show, so a field of a row that is gone does not stay around. An amount field that is dropped
     * commits its typed amount first: the player typed it, and leaving the row is leaving the field.
     */
    private void dropUnshown() {
        for (Map.Entry<String, AbstractWidget> entry : this.kept.entrySet()) {
            if (!this.shown.contains(entry.getKey()) && entry.getValue() instanceof AmountInput input) {
                input.commitPending();
            }
        }
        this.kept.keySet().retainAll(this.shown);
    }

    /**
     * Commits the typed amounts of every amount field: called when the screen closes or the tab changes, so nothing typed is lost.
     */
    void commitAll() {
        for (AbstractWidget widget : this.kept.values()) {
            if (widget instanceof AmountInput input) {
                input.commitPending();
            }
        }
    }

    /**
     * @return whether the widgets are being rebuilt now
     */
    boolean isRebuilding() {
        return this.rebuilding;
    }

    /**
     * Shows the server's reason for refusing the last action. The reason stays until the next action is sent.
     *
     * @param outcome why the server refused the action
     */
    public void refused(WorkshopBoardActions.Outcome outcome) {
        this.refusal = Component.translatable("gui.principiamagica.workshop.board.refused." + outcome.name().toLowerCase(Locale.ROOT));
        this.requestRebuild();
    }

    /**
     * The menu ends with the board: the screen closes when the board is gone or the player is out of reach.
     */
    @Override
    protected void containerTick() {
        super.containerTick();
        this.ticks++;
        for (AbstractWidget widget : this.kept.values()) {
            if (widget instanceof AmountInput input) {
                input.tick(this.ticks);
            }
        }

        if (this.minecraft != null && this.minecraft.player != null && !this.menu.stillValid(this.minecraft.player)) {
            this.onClose();
            return;
        }

        PreviewRequests.Ask ask = this.previews.due(this.ticks);
        if (ask != null) {
            Networking.sendToServer(new MessageWorkshopPreviewRequest(ask.item(), ask.amount()));
        }

        // the fuel cells' tooltips and active state depend on the item on the cursor, so picking up or putting down a fuel rebuilds the page
        if (this.carriedFuelAtBuild != this.carriesFuel()) {
            this.rebuildPending = true;
        }

        if (this.rebuildPending) {
            this.rebuildPending = false;
            this.rebuild();
        }
    }

    /**
     * @return whether the item on the cursor is a fuel
     */
    boolean carriesFuel() {
        Minecraft minecraft = Minecraft.getInstance();
        ItemStack carried = this.getMenu().getCarried();
        return !carried.isEmpty() && minecraft.level != null && minecraft.level.fuelValues().isFuel(carried);
    }

    /**
     * The order panel asks for the preview of the selected craftable and amount; a change waits a few ticks before it is asked for.
     *
     * @param item   the selected craftable, or empty for none
     * @param amount the amount the order asks for
     */
    void wantPreview(ItemStack item, int amount) {
        this.previews.want(item, amount, this.ticks);
    }

    /**
     * @return the server's reason for the last refused action, shown on the status line, or null for none
     */
    @Nullable Component refusal() {
        return this.refusal;
    }

    /**
     * A new snapshot is shown on the next client tick, so the rebuild never runs inside an input event.
     */
    public void snapshotChanged() {
        this.requestRebuild();
    }

    /**
     * The server answered a preview request: the panel shows the answer, if it is for the request the screen shows.
     */
    public void previewChanged() {
        this.requestRebuild();
    }

    /**
     * Asks for a rebuild on the next client tick.
     */
    void requestRebuild() {
        this.rebuildPending = true;
    }

    /**
     * Rebuilds the widgets of the screen, keeping its state. The focus is kept: a rebuild clears it, so the focused widget gets it back.
     */
    void rebuild() {
        AbstractWidget focused = this.getFocused() instanceof AbstractWidget widget ? widget : null;
        this.rebuilding = true;
        try {
            this.rebuildWidgets();
        } finally {
            this.rebuilding = false;
        }
        if (focused != null && this.kept.containsValue(focused)) {
            this.setInitialFocus(focused);
        }
    }

    /**
     * @return the state of the screen, kept across rebuilds
     */
    OrderBoardUi ui() {
        return this.ui;
    }

    /**
     * The search text changed: the grid shows the matches from its first row. The board is rebuilt, which keeps the search field, so its text and
     * focus stay.
     *
     * @param text the search text
     */
    void search(String text) {
        this.ui.search = text;
        this.ui.craftScroll = 0;
        this.requestRebuild();
    }

    /**
     * Sends an action to the server, which validates it and answers with the board as it is now.
     */
    void send(WorkshopAction action) {
        this.refusal = null;
        Networking.sendToServer(new MessageWorkshopAction(action));
    }

    /**
     * A tab the player picks commits the typed amounts first. The first selection of a build is not the player's, so it commits nothing.
     */
    private void selectTab(int index) {
        if (!this.rebuilding) {
            this.commitAll();
        }
        this.ui.selectTab(index);
    }

    /**
     * The menu closes with the screen: the typed amounts are committed first, see {@link #commitAll}.
     */
    @Override
    public void onClose() {
        this.commitAll();
        super.onClose();
    }

    @Override
    public int leftPos() {
        return this.leftPos;
    }

    @Override
    public int topPos() {
        return this.topPos;
    }

    @Override
    public int width() {
        return this.width;
    }

    @Override
    public int height() {
        return this.height;
    }

    @Override
    public int imageWidth() {
        return this.imageWidth;
    }

    @Override
    public int imageHeight() {
        return this.imageHeight;
    }

    @Override
    public <T extends AbstractWidget> T addGuiWidget(T widget) {
        return this.addRenderableWidget(widget);
    }

    @Override
    public void removeGuiWidget(AbstractWidget widget) {
        this.removeWidget(widget);
    }

    /**
     * A click commits the typed amounts of the other fields first. A button takes the click before the focus moves away from a field, so the button
     * would otherwise read the amount the field held before the typing: the order would not be the amount the field shows.
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (AbstractWidget widget : this.kept.values()) {
            if (widget instanceof AmountInput input && !widget.isMouseOver(event.x(), event.y())) {
                input.commitPending();
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /**
     * The wheel goes to the widget under the mouse first: an amount field or a standing field steps its amount. The container screen does not pass
     * the wheel on to its children itself, so this has to be done here, as on the seal screen. A list or the grid that the mouse is over takes it otherwise.
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            return true;
        }

        for (GuiEventListener child : this.children()) {
            if (child instanceof AmountField field && field.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
                return true;
            }
            if (child instanceof StandingField field && field.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
                return true;
            }
        }

        for (BoardScroll scroll : this.scrolls) {
            if (scroll.wheel(mouseX, mouseY, scrollY)) {
                return true;
            }
        }
        return false;
    }

    /**
     * While a text field of the board has the focus (the Craft tab's search), every key but Escape and Tab goes to that field, so the inventory key
     * and the other game keys do not close the screen or act. Escape still closes the screen, and Tab moves the focus, as on the seal screen.
     */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.getFocused() instanceof EditBox field && event.key() != InputConstants.KEY_ESCAPE && event.key() != InputConstants.KEY_TAB) {
            field.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    /**
     * The screen has no labels of its own: the tab names the page, and the title is not drawn beside the panel.
     */
    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    /**
     * Where a fuel dragged from JEI goes: the fuel cell of the machine on screen, its area, the machine, and the target it keeps.
     *
     * @param area    the cell's area on screen
     * @param machine the machine's position
     * @param target  the amount the fuel keeps as its target, at least one
     */
    public record FuelDrop(Rect2i area, BlockPos machine, int target) {
    }

    /**
     * Sets the fuel cell a JEI drag can drop on. The machine view sets it on each build, and the build clears it, so a drop only reaches the machine shown.
     */
    public void setFuelDrop(Rect2i area, BlockPos machine, int target) {
        this.fuelDrop = new FuelDrop(area, machine, target);
    }

    /**
     * @return the fuel cell a JEI drag can drop on now, or null when no machine's fuel is shown
     */
    public @Nullable FuelDrop fuelDrop() {
        return this.fuelDrop;
    }

    /**
     * Sets the shown machine's fuel to one of the stack's item, as a drop on the fuel cell does. The server checks the item and the owner.
     */
    public void dropFuel(ItemStack stack) {
        FuelDrop drop = this.fuelDrop;
        if (drop == null || stack.isEmpty()) {
            return;
        }
        this.send(WorkshopAction.machineFuel(drop.machine(), stack.copyWithCount(1), drop.target()));
    }

    /**
     * The panel, which JEI's recipe overlays must not cover.
     */
    public List<Rect2i> jeiExtraAreas() {
        return List.of(this.panelArea());
    }

    private Rect2i panelArea() {
        return new Rect2i(this.leftPos + OrderBoardLayout.PANEL_X, this.topPos + OrderBoardLayout.PANEL_Y,
                OrderBoardLayout.PANEL_WIDTH, OrderBoardLayout.PANEL_HEIGHT);
    }

    /**
     * Where a stack dragged from JEI, that is not a fuel, can be dropped: the whole panel of the board, on any tab.
     *
     * @return the panel's area on screen
     */
    public Rect2i craftDropArea() {
        return this.panelArea();
    }

    /**
     * A stack dragged from JEI selects the craftable it makes, on the Craft tab, in the order panel. Nothing is ordered: the player sets the amount and
     * presses the order button, as with a click. A stack the workshop does not make is said so on the status line, and selects nothing.
     *
     * @param stack the stack dragged in
     */
    public void pickFromJei(ItemStack stack) {
        Optional<WorkshopSnapshot> board = ClientOrderBoard.snapshot();
        if (board.isEmpty() || stack.isEmpty()) {
            return;
        }

        Optional<ItemStack> craftable = WorkshopSnapshot.craftable(board.get(), stack);
        if (craftable.isEmpty()) {
            this.refusal = Component.translatable("gui.principiamagica.workshop.board.jei.cannot_make", stack.getHoverName());
        } else {
            this.refusal = null;
            this.ui.tab = OrderBoardUi.CRAFT;
            this.ui.selected = craftable.get();
            this.ui.amount = Math.max(1, this.ui.amount);
            this.ui.previewScroll = 0;
            this.ui.planOpen = false;
        }
        this.requestRebuild();
    }
}
