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
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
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
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The order board's screen: a tab rail, and one panel with the tab's page. The pages show the snapshot the server last sent, see
 * {@link ClientOrderBoard}; every change is sent to the server as a {@link WorkshopAction}, which the server validates and answers with a new
 * snapshot.
 * <p>
 * A new snapshot rebuilds the shown page on the next client tick, and the screen keeps its state across the rebuild: the tab, the search, the selection,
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
     * How long a refusal stays on the status line, in client ticks.
     */
    private static final long REFUSAL_TICKS = 100;
    /**
     * The server's reason for the last refused action, shown on the status line until the tab or the selection changes, the next action is sent, or
     * {@link #REFUSAL_TICKS} ticks pass.
     */
    private @Nullable Component refusal;
    /**
     * The tick {@link #refusal} was set, or -1 when there is none.
     */
    private long refusalTick = -1;
    /**
     * A waiting note from the Craft page's build, shown on the status line below a refusal, the asleep line or the no-golem line. Reset on each build,
     * and only recorded while the Craft tab is the one shown.
     */
    private @Nullable Component statusNote;
    private @Nullable Component statusNoteTooltip;
    /**
     * An idle status line set by the shown page (e.g. "Open orders: n", "Steps: 2, crafts: 5", "Machines: 1"). Shown only when nothing higher-priority applies.
     */
    private @Nullable Component idleStatus;
    /**
     * The order just sent, remembered so its acceptance closes the selection: the item, the amount, whether it goes to the player, and the ids of
     * the orders that were active when it was sent, so an identical older order does not count as acceptance.
     */
    private record PendingOrder(ItemStack item, int amount, boolean toPlayer, Set<UUID> knownIds) {
    }

    private @Nullable PendingOrder pending;

    public OrderBoardScreen(OrderBoardMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, WIDTH, HEIGHT);
        ClientOrderBoard.takeRequestedTab().ifPresent(this.ui::selectTab);
        ClientOrderBoard.takeDeferredPickRefusal().ifPresent(this::refused);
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
        this.statusNote = null;
        this.statusNoteTooltip = null;
        this.idleStatus = null;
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
            this.wantPreview(ItemStack.EMPTY, 0);
            this.dropUnshown();
            return;
        }

        WorkshopSnapshot board = snapshot.get();
        this.acceptedOrder(board);
        this.pages.add(new CraftPage(this, content, style, board));
        this.pages.add(new StockPage(this, content, style, board));
        this.pages.add(new SettingsPage(this, content, style, board));
        List<Tab> tabs = List.copyOf(this.pages);

        this.tabs = new TabHost(this, panel, tabs, this::selectTab, style);
        this.tabs.select(this.ui.tab);
        // The page just built asked for its preview itself, if it is the Craft tab with a selection. On another tab, or with none
        // selected, cancel any earlier ask, so no preview is sent for a tab that is not shown.
        if (this.ui.tab != OrderBoardUi.CRAFT || this.ui.selected == null) {
            this.wantPreview(ItemStack.EMPTY, 0);
        }
        this.dropUnshown();

        this.statusLine(content, style, board);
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
     * Shows the server's reason for refusing the last action. The reason stays until the tab or the selection changes, the next action is sent, or
     * {@link #REFUSAL_TICKS} ticks pass.
     *
     * @param outcome why the server refused the action
     */
    public void refused(WorkshopBoardActions.Outcome outcome) {
        this.pending = null;
        this.setRefusal(Component.translatable("gui.principiamagica.workshop.board.refused." + outcome.name().toLowerCase(Locale.ROOT)));
        this.requestRebuild();
    }

    /**
     * Shows a short status message from the server (such as the result of moving recipe tablets to shelves) on the status line, using the same
     * lifetime and clearing rules as a refusal.
     *
     * @param message the formatted message to show
     */
    public void showNotice(Component message) {
        this.setRefusal(message);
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

        if (this.refusal != null && this.refusalTick >= 0 && this.ticks - this.refusalTick >= REFUSAL_TICKS) {
            this.clearRefusal();
            this.rebuildPending = true;
        }

        PreviewRequests.Ask ask = this.previews.due(this.ticks);
        if (ask != null) {
            Networking.sendToServer(new MessageWorkshopPreviewRequest(ask.item(), ask.amount()));
        }

        if (this.rebuildPending) {
            this.rebuildPending = false;
            this.rebuild();
        }
    }

    /**
     * The Craft tab asks for the preview of the selected craftable and amount; a change waits a few ticks before it is asked for.
     *
     * @param item   the selected craftable, or empty for none
     * @param amount the amount the order asks for
     */
    void wantPreview(ItemStack item, int amount) {
        this.previews.want(item, amount, this.ticks);
    }

    /**
     * The status line, first match wins: a refusal, the asleep line, no crafting golem loaded, the page's note, then the recipes cut on the Craft
     * tab. Shown where a waiting line goes: the counts are the last known ones, and the orders go on when the workshop loads.
     */
    private void statusLine(ContentRect content, StyleContext style, WorkshopSnapshot board) {
        Component text;
        Component tooltip;
        if (this.refusal != null) {
            text = tooltip = this.refusal;
        } else if (board.info().asleep()) {
            text = tooltip = Component.translatable("gui.principiamagica.workshop.board.asleep");
        } else if (board.info().golems() == 0) {
            text = tooltip = Component.translatable("gui.principiamagica.workshop.board.status.no_golem");
        } else if (this.statusNote != null) {
            text = this.statusNote;
            tooltip = this.statusNoteTooltip;
        } else if (this.idleStatus != null) {
            text = tooltip = this.idleStatus;
        } else if (this.ui.tab == OrderBoardUi.CRAFT && board.craftablesCut() > 0) {
            int shown = board.craftables().size();
            text = tooltip = Component.translatable("gui.principiamagica.workshop.board.craft.cut", shown, shown + board.craftablesCut());
        } else {
            return;
        }
        OrderBoardLayout.Box status = OrderBoardLayout.STATUS;
        this.addGuiWidget(new LabelWidget(content.x() + status.x(), content.y() + status.y(), status.width(), status.height(), () -> text)
                .withStyle(style).withMaxLines(1));
        this.addGuiWidget(new TooltipAreaWidget(content.x() + status.x(), content.y() + status.y(), status.width(), status.height(), tooltip));
    }

    private void setRefusal(Component refusal) {
        this.refusal = refusal;
        this.refusalTick = this.ticks;
    }

    private void clearRefusal() {
        this.refusal = null;
        this.refusalTick = -1;
    }

    /**
     * Records a waiting note from the Craft page for the status line, drawn by {@link #init()} below a refusal, the asleep line or the no-golem
     * line. Only the Craft tab's build records one, so a note never shows on another tab.
     */
    void statusNote(Component text, Component tooltip) {
        if (this.ui.tab == OrderBoardUi.CRAFT || this.ui.tab == OrderBoardUi.STOCK) {
            this.statusNote = text;
            this.statusNoteTooltip = tooltip;
        }
    }

    /**
     * A hint for the status line when the lower area is taken by open orders, see {@link CraftPage#noRecipes}.
     */
    void statusHint(Component text) {
        this.statusNote(text, text);
    }

    /**
     * Records an idle status line for the shown page, displayed only when no refusal, asleep, no-golem or page note applies.
     */
    void idleStatus(Component text) {
        this.idleStatus = text;
    }

    /**
     * Clears the refusal, without a rebuild: the caller rebuilds, and the status line then shows the next line in its order again.
     */
    void refusalCleared() {
        this.clearRefusal();
    }

    /**
     * Remembers an order just sent, so the selection closes when the server's next snapshot shows it.
     *
     * @param knownIds the ids of the orders active when the order is sent
     */
    void pendingOrder(ItemStack item, int amount, boolean toPlayer, Set<UUID> knownIds) {
        this.pending = new PendingOrder(item.copyWithCount(1), amount, toPlayer, Set.copyOf(knownIds));
    }

    /**
     * If a new order matching the pending one is in the snapshot, the server accepted it: close the selection, scroll the queue to its row and
     * forget it. A refusal clears it in {@link #refused}.
     */
    private void acceptedOrder(WorkshopSnapshot board) {
        if (this.pending == null) {
            return;
        }
        Optional<Integer> found = OrderBoardLayout.newOrderIndex(board.active(), this.pending.knownIds(), this.pending.item(),
                this.pending.amount(), this.pending.toPlayer());
        if (found.isPresent()) {
            int records = ClientOrderBoard.records().size();
            int row = OrderBoardLayout.queueRowIndex(records, found.get());
            this.ui.queueScroll = OrderBoardLayout.queueScrollForRow(row, records + board.active().size(), OrderBoardLayout.QUEUE_ROWS);
            this.ui.selected = null;
            this.ui.planOpen = false;
            this.pending = null;
        }
    }

    /**
     * A new snapshot is shown on the next client tick, so the rebuild never runs inside an input event.
     */
    public void snapshotChanged() {
        this.requestRebuild();
    }

    /**
     * The server answered a preview request: the panel shows the answer, if it is for the request the screen shows. If an order was just sent
     * before its preview arrived, the rounded amount the preview names replaces the requested amount, so the accepted order is recognized.
     */
    public void previewChanged() {
        if (this.pending != null) {
            ClientOrderBoard.answer().ifPresent(answer -> {
                if (answer.requested() == this.pending.amount()
                        && ItemStack.isSameItemSameComponents(answer.item(), this.pending.item())) {
                    this.pending = new PendingOrder(this.pending.item(), answer.preview().amount(), this.pending.toPlayer(), this.pending.knownIds());
                }
            });
        }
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
        if (this.ui.search.equals(text)) {
            return;
        }
        this.ui.search = text;
        this.ui.craftScroll = 0;
        this.requestRebuild();
    }

    /**
     * Sends an action to the server, which validates it and answers with the board as it is now.
     */
    void send(WorkshopAction action) {
        this.clearRefusal();
        Networking.sendToServer(new MessageWorkshopAction(action));
    }

    /**
     * A tab the player picks commits the typed amounts first, then asks for a rebuild: the selection below happens before the new page is shown,
     * so the rebuild, on the next tick, is what clears the old tab's scrolls, kept fields and status note and builds the new tab's page
     * alone. The selection of a build picks the tab already selected, so it is not the player's and does neither.
     */
    private void selectTab(int index) {
        if (index != this.ui.tab) {
            this.clearRefusal();
            this.commitAll();
            // The new page is shown right after this callback, so clear the old tab's registrations now; the rebuild then clears and
            // rebuilds them cleanly, and the build of the new page re-registers its own.
            this.scrolls.clear();
            this.ui.selectTab(index);
            this.requestRebuild();
        } else {
            this.ui.selectTab(index);
        }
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
     * The wheel goes to the widget under the mouse first: an amount field or a stock field steps its amount. The container screen does not pass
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
            if (child instanceof StockField field && field.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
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
     * Where a stack dragged from JEI can be dropped: the whole panel of the board, on any tab.
     *
     * @return the panel's area on screen
     */
    public Rect2i craftDropArea() {
        return this.panelArea();
    }

    /**
     * A stack dragged from JEI selects the craftable it makes, on the Craft tab. Nothing is ordered: the player sets the amount and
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
            this.setRefusal(Component.translatable("gui.principiamagica.workshop.board.jei.cannot_make", stack.getHoverName()));
        } else {
            this.clearRefusal();
            this.ui.tab = OrderBoardUi.CRAFT;
            this.ui.selected = craftable.get();
            this.ui.amount = Math.max(1, this.ui.amount);
            this.ui.previewScroll = 0;
            this.ui.planOpen = false;
        }
        this.requestRebuild();
    }
}
