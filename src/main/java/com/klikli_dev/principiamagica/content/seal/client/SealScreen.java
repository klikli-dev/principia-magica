// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.screen.GuiHost;
import com.klikli_dev.codedefinedgui.api.screen.WidgetGroup;
import com.klikli_dev.codedefinedgui.api.style.BuiltinGuiParts;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.ScrollListWidget;
import com.klikli_dev.principiamagica.client.gui.AmountField;
import com.klikli_dev.principiamagica.client.gui.AmountInput;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.client.gui.GolemSlotWidgets;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealConfig.AttributeSettings;
import com.klikli_dev.principiamagica.content.seal.SealKind;
import com.klikli_dev.principiamagica.content.seal.SealDisplay;
import com.klikli_dev.principiamagica.content.seal.SealMenu;
import com.klikli_dev.principiamagica.content.seal.SealStockStatus;
import com.klikli_dev.principiamagica.content.seal.SealTarget;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageSealAction;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.Function;

/**
 * The settings screen of a clay seal, in the golem GUI's look: the seal's page in its panel, centred, and the player inventory in the golem's
 * inventory panel below it. Every edit is sent to the server as a {@link SealAction}, and the screen is rebuilt when the server
 * sends the new config. The screen is also rebuilt when the seal's display changes, so the display chooser stays live.
 * <p>
 * The screen keeps its own state, the {@link Ui}: the open display chooser, the page and the scroll positions. The state
 * survives every rebuild.
 */
public class SealScreen extends AbstractContainerScreen<SealMenu> implements GuiHost {

    public static final int WIDTH = SealLayout.WIDTH;
    public static final int HEIGHT = SealLayout.HEIGHT;
    /**
     * The time the display chooser's matching may spend per tick, in nanoseconds.
     */
    private static final long MATCH_BUDGET_NANOS = 2_000_000L;
    private static final int LEFT_BUTTON = 0;
    private static final int RIGHT_BUTTON = 1;

    /**
     * What the player has open on the screen, kept across rebuilds. Client side only.
     */
    static final class Ui {
        /**
         * The selected candidate of the Attributes list, or -1.
         */
        int candidate = -1;
        /**
         * The selected rule of the Attributes list, or -1.
         */
        int rule = -1;
        /**
         * Whether the display chooser is open on the Attributes page.
         */
        boolean displayChooser;
        /**
         * The text of the display chooser's search.
         */
        String search = "";
        /**
         * The cursor of the search field, kept across rebuilds. A large value puts it at the end of the text.
         */
        int searchCursor;
        /**
         * Whether the search field had the focus, so the rebuilt chooser gives it back. A click on an item focuses the grid, which counts too.
         */
        boolean searchFocused;
        /**
         * The number of rules the Attributes list last showed. A rule added since then is scrolled into view.
         */
        int seenRules;
        /**
         * The Items entry whose keep-in-stock amount the row under the grid shows, or -1 for none. A right click on a filled entry selects it.
         */
        int stockEntry = -1;
    }

    /**
     * The scrolling lists and grids of the pages, kept across rebuilds with their scroll, see {@link SealScrollKeeper}.
     */
    enum Scrolling {
        RULES, CANDIDATES, CHOOSER
    }

    private final Ui ui = new Ui();
    private final SealScrollKeeper<Scrolling> keptScrolls = new SealScrollKeeper<>();
    private @Nullable SealPage page;
    private SealDisplay builtDisplay = SealDisplay.EMPTY;
    private SealStockStatus builtStockStatus = SealStockStatus.NO_CRAFTER;
    /**
     * The matching of the candidates against the current rules, kept while the rules stay the same. Null until the chooser opens.
     */
    private SealCandidates.@Nullable Job matchJob;
    /**
     * The grid of the open display chooser, which the matching refreshes. Null while the chooser is closed.
     */
    private @Nullable SealItemGrid chooserGrid;
    /**
     * The search field of the open chooser. Null while the chooser is closed, and the field is new with every build of the chooser.
     */
    private @Nullable SealSearchField searchField;

    public SealScreen(SealMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, WIDTH, HEIGHT);
        this.ui.seenRules = menu.config() instanceof AttributeSettings attributes ? attributes.attributes().rules().size() : 0;
    }

    @Override
    protected void init() {
        super.init();
        this.dropQueuedKeyClicks();
        this.captureSearch();
        this.chooserGrid = null;
        this.builtDisplay = this.display();
        this.builtStockStatus = this.stockStatus();

        Level level = this.level();
        if (this.ui.displayChooser && level != null && this.attributeConfig() != null && !this.attributeConfig().attributes().rules().isEmpty()) {
            this.matchJob = SealCandidates.jobFor(this.matchJob, this.attributeConfig().attributes(), level);
        }

        ContentRect screen = new ContentRect(this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
        ContentRect panel = new ContentRect(this.leftPos + SealLayout.PANEL_X, this.topPos + SealLayout.PANEL_Y,
                SealLayout.PANEL_WIDTH, SealLayout.PANEL_HEIGHT);
        ContentRect inventory = new ContentRect(this.leftPos + SealLayout.INVENTORY_PANEL_X, this.topPos + SealLayout.INVENTORY_PANEL_Y,
                SealLayout.INVENTORY_PANEL_WIDTH, SealLayout.INVENTORY_PANEL_HEIGHT);
        ContentRect content = new ContentRect(panel.x() + SealLayout.CONTENT.x(), panel.y() + SealLayout.CONTENT.y(),
                SealLayout.CONTENT.width(), SealLayout.CONTENT.height());

        StyleContext style = GuiStyles.context();
        this.addGuiWidget(new GuiSpriteWidget(panel.x(), panel.y(), panel.width(), panel.height(), sprite(style, "panel")));
        this.addGuiWidget(new GuiSpriteWidget(inventory.x(), inventory.y(), inventory.width(), inventory.height(),
                style.sprite(BuiltinGuiParts.PLAYER_INVENTORY_BACKGROUND, GuiStyles.sprite("inventory_panel"))));

        WidgetGroup playerSlots = new WidgetGroup(this);
        GuiSprite slot = style.sprite(BuiltinGuiParts.PLAYER_SLOT, GuiStyles.sprite("slot"));
        for (Slot playerSlot : this.menu.slots) {
            playerSlots.add(GolemSlotWidgets.background(screen, playerSlot, slot, -1, -1));
        }

        // The seal has one page, of its kind: an item seal's entries, or an attribute seal's rules.
        this.page = this.menu.config() instanceof AttributeSettings
                ? new SealAttributesPage(this, content, style) : new SealItemsPage(this, content, style);
        for (AbstractWidget widget : this.page.widgets()) {
            this.addGuiWidget(widget);
        }
        if (this.ui.displayChooser && this.ui.searchFocused && this.searchField != null) {
            this.setFocused(this.searchField);
        }
    }

    /**
     * Keeps the open chooser's search before the screen is rebuilt: its text, its cursor and whether it had the focus. The grid counts as the
     * field's focus, since a click on an item focuses the grid, and the field takes the focus back after the rebuild.
     */
    private void captureSearch() {
        if (this.searchField == null) {
            return;
        }

        this.ui.search = this.searchField.getValue();
        this.ui.searchCursor = this.searchField.getCursorPosition();
        this.ui.searchFocused = this.getFocused() == this.searchField || this.getFocused() == this.chooserGrid;
        this.searchField = null;
    }

    /**
     * Sets the search field of the chooser that is being built, so it can keep its focus and cursor.
     */
    void setSearchField(SealSearchField field) {
        this.searchField = field;
    }

    /**
     * @return whether the seal is in the player's hand, which has no container until the seal is placed
     */
    boolean isHeld() {
        return this.menu.target() instanceof SealTarget.Held;
    }

    /**
     * @return whether the seal can keep items in stock where it is, as the server last said
     */
    SealStockStatus stockStatus() {
        return this.menu.stockStatus();
    }

    /**
     * Opens the display chooser with its search focused, at the end of the search text.
     */
    void openDisplayChooser() {
        this.update(state -> {
            state.displayChooser = true;
            state.searchFocused = true;
            state.searchCursor = Integer.MAX_VALUE;
        });
    }

    /**
     * The seal's display changes with its container, and whether it keeps stock with the golems' links, so the page is rebuilt when either does.
     * Other changes come with a new config. The screen closes
     * when its seal is gone: a held seal that left the slot, or a placed seal that is broken or too far away.
     */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.minecraft != null && this.minecraft.player != null && !this.menu.stillValid(this.minecraft.player)) {
            this.onClose();
            return;
        }

        if (!this.display().equals(this.builtDisplay) || this.stockStatus() != this.builtStockStatus) {
            this.rebuildWidgets();
        }

        this.advanceMatching();
        this.keptScrolls.tick();
    }

    /**
     * Checks the next candidates of an open display chooser, within a small time budget, so the matching never stalls a tick. The grid is
     * refreshed when the matches change, and when the matching finishes.
     */
    private void advanceMatching() {
        if (!this.ui.displayChooser || this.matchJob == null || this.matchJob.done()) {
            return;
        }

        int before = this.matchJob.matched().size();
        this.matchJob.advance(MATCH_BUDGET_NANOS);
        if (this.matchJob.matched().size() != before || this.matchJob.done()) {
            this.refreshChooser();
        }
    }

    /**
     * Gives the open chooser's grid the matches the search allows.
     */
    private void refreshChooser() {
        if (this.chooserGrid != null) {
            this.chooserGrid.setEntries(this.chooserEntries());
            this.chooserGrid.setMessage(this.chooserMessage());
        }
    }

    /**
     * @return the matches the chooser shows: none without rules, otherwise those whose name contains the search
     */
    List<ItemStack> chooserEntries() {
        if (this.matchJob == null || !this.hasRules()) {
            return List.of();
        }

        return SealCandidates.filter(this.matchJob.matched(), this.ui.search);
    }

    /**
     * Refreshes the chooser's grid for the search text. The page is not rebuilt, so the search field keeps its focus.
     */
    void searchChanged(String text) {
        this.ui.search = text;
        this.refreshChooser();
    }

    /**
     * The message the chooser's grid shows while it has no items to show. It decides by the matches, not by the search: a search that filters
     * every match out shows nothing, since the matches exist.
     *
     * @return why there is nothing to pick, or null when the matches exist
     */
    @Nullable Component chooserMessage() {
        boolean hasMatches = this.matchJob != null && !this.matchJob.matched().isEmpty();
        boolean finished = this.matchJob != null && this.matchJob.done();
        return switch (SealChooserMessage.of(this.hasRules(), hasMatches, finished)) {
            case NONE -> null;
            case NO_RULES -> Component.translatable("gui.principiamagica.seal.display.hint.no_rules");
            case CHECKING -> Component.translatable("gui.principiamagica.seal.display.hint.matching");
            case NO_MATCH -> Component.translatable("gui.principiamagica.seal.display.hint.no_match");
        };
    }

    /**
     * @param grid the grid of the open chooser, so the matching can refresh it
     */
    void setChooserGrid(SealItemGrid grid) {
        this.chooserGrid = grid;
    }

    /**
     * @return the scrolling widget kept under the key while it stays at the place, see {@link SealScrollKeeper#get}
     */
    <W extends AbstractWidget> W keepScrolling(Scrolling key, int x, int y, Supplier<W> create) {
        return this.keptScrolls.get(key, x, y, create);
    }

    /**
     * Drops the scrolling widget kept under the key, for a sub-page that closed, so it starts at the top the next time it opens.
     */
    void forgetScrolling(Scrolling key) {
        this.keptScrolls.forget(key);
    }

    /**
     * @return the item the seal shows as its display choice, if the choice passes the rules now; empty otherwise
     */
    Optional<ItemStack> pickedDisplay() {
        Level level = this.level();
        return level == null ? Optional.empty() : this.config().pickedDisplay(level);
    }

    /**
     * Rebuilds the screen for a new config from the server.
     */
    public void onConfigChanged() {
        this.rebuildWidgets();
    }

    /**
     * Changes the screen's state and rebuilds the page for it.
     */
    void update(Consumer<Ui> change) {
        change.accept(this.ui);
        this.rebuildWidgets();
    }

    /**
     * Sends an edit to the server. The server validates it and answers with the new config.
     */
    void send(SealAction action) {
        Networking.sendToServer(new MessageSealAction(action));
    }

    SealConfig config() {
        return this.menu.config();
    }

    /**
     * @return the config as an attribute seal's, or null for an item seal
     */
    AttributeSettings attributeConfig() {
        return this.menu.config() instanceof AttributeSettings attributes ? attributes : null;
    }

    /**
     * @return true if the seal is an attribute seal with rules, so the chooser has something to match
     */
    private boolean hasRules() {
        return this.attributeConfig() != null && !this.attributeConfig().attributes().rules().isEmpty();
    }

    Ui ui() {
        return this.ui;
    }

    /**
     * @return the level the client is in, which the library's candidates need for the registries
     */
    Level level() {
        return this.minecraft == null ? null : this.minecraft.level;
    }

    /**
     * @return a copy of the cursor's item, the item a dropped slot takes
     */
    ItemStack cursorStack() {
        return this.menu.getCarried().copy();
    }

    /**
     * @return the display of the seal as the client has it, or empty while a placed seal is not in the level. A held seal has no container, so its
     * display is what its config shows without one.
     */
    SealDisplay display() {
        if (this.menu.target() instanceof SealTarget.Placed placed) {
            BlockEntity blockEntity = this.minecraft == null || this.minecraft.level == null ? null : this.minecraft.level.getBlockEntity(placed.pos());
            return blockEntity instanceof SealBlockEntity seal ? seal.display() : SealDisplay.EMPTY;
        }

        return SealDisplay.of(this.menu.config(), this.level(), null);
    }

    /**
     * An area of the screen that takes a dropped item: a slot cell that takes items, and the edit the drop becomes.
     *
     * @param area the area of the cell, in screen coordinates
     * @param drop the edit the dropped item becomes
     */
    public record DropTarget(Rect2i area, Function<ItemStack, SealAction> drop) {
    }

    /**
     * @return the areas of the shown page that take a dropped item, for JEI's ghost drag. The drop goes to the server like a click with an item.
     */
    public List<DropTarget> dropTargets() {
        return this.cells().stream()
                .filter(cell -> cell.drop() != null)
                .map(cell -> new DropTarget(new Rect2i(cell.x(), cell.y(), SealLayout.SLOT, SealLayout.SLOT), cell.drop()))
                .toList();
    }

    /**
     * Sends a dropped item for a drop target, as the screen sends a click with an item on the cursor.
     */
    public void drop(DropTarget target, ItemStack stack) {
        this.send(target.drop().apply(stack.copy()));
    }

    /**
     * The slot cells of the shown page. JEI drops its ingredients on the cells that take items.
     */
    List<SealPage.Cell> cells() {
        return this.page == null ? List.of() : this.page.cells();
    }

    /**
     * Commits the typed amounts of the amount fields the click is not on. A button, a tab or a cell takes the click before the focus moves away
     * from a field, so it would otherwise act on the amount the field held before the typing.
     */
    private void commitAmountsBesides(MouseButtonEvent event) {
        for (GuiEventListener child : this.children()) {
            if (child instanceof AmountInput input && !child.isMouseOver(event.x(), event.y())) {
                input.commitPending();
            }
        }
    }

    /**
     * Closing the screen, with Escape or the inventory key, commits the typed amounts first, so nothing typed is lost.
     */
    @Override
    public void onClose() {
        for (GuiEventListener child : this.children()) {
            if (child instanceof AmountInput input) {
                input.commitPending();
            }
        }
        super.onClose();
    }

    /**
     * A click on a cell: with an item on the cursor, an empty cell takes it; otherwise the cell's selection runs. Every other click is handled as
     * usual.
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        this.commitAmountsBesides(event);
        for (SealPage.Cell cell : this.cells()) {
            if (!cellContains(cell, event)) {
                continue;
            }

            if (event.button() == LEFT_BUTTON) {
                ItemStack cursor = this.cursorStack();
                if (cell.drop() != null && !cursor.isEmpty()) {
                    this.send(cell.drop().apply(cursor));
                } else if (cell.select() != null) {
                    cell.select().run();
                }
                return true;
            }

            if (event.button() == RIGHT_BUTTON && cell.alternate() != null) {
                cell.alternate().run();
                return true;
            }
        }

        boolean handled = super.mouseClicked(event, doubleClick);
        if (handled && this.ui.displayChooser && this.searchField != null && this.chooserGrid != null && this.chooserGrid.isMouseOver(event.x(), event.y())) {
            // A click on the grid focuses the grid, so the search field takes the focus back: typing goes on in the search.
            this.setFocused(this.searchField);
        }
        return handled;
    }

    private static boolean cellContains(SealPage.Cell cell, MouseButtonEvent event) {
        return event.x() >= cell.x() && event.x() < cell.x() + SealLayout.SLOT
                && event.y() >= cell.y() && event.y() < cell.y() + SealLayout.SLOT;
    }

    /**
     * The key goes where {@link SealKeyRouting} sends it. While the search has the focus, it takes every key but Escape and Tab, so the
     * inventory, chat, command and drop keys never act. Escape goes back one page first: the display chooser closes to the Attributes page.
     * Only when no page is open does Escape close the screen.
     */
    @Override
    public boolean keyPressed(KeyEvent event) {
        boolean searchFocused = this.searchField != null && this.getFocused() == this.searchField;
        return switch (SealKeyRouting.route(event.key(), this.ui.displayChooser, searchFocused)) {
            case CLOSE_CHOOSER -> {
                this.update(state -> state.displayChooser = false);
                yield true;
            }
            case SEARCH -> {
                this.searchField.keyPressed(event);
                yield true;
            }
            case DEFAULT -> super.keyPressed(event);
        };
    }

    /**
     * Drops the key presses that were queued before the screen opened. A key pressed in the moment the screen opens would otherwise stay queued
     * as a click on its key mapping, and run when the screen closes: the chat, for example. The screen takes the presses it gets itself, so nothing
     * queued while it is open is lost.
     */
    private void dropQueuedKeyClicks() {
        if (this.minecraft == null) {
            return;
        }

        for (KeyMapping mapping : this.minecraft.options.keyMappings) {
            while (mapping.consumeClick()) {
                // Each queued click is dropped.
            }
        }
    }

    /**
     * The wheel scrolls the list or grid under it: a scroll list, or an item grid. Other scrolls are handled as usual.
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        for (GuiEventListener child : this.children()) {
            if (child instanceof ScrollListWidget<?> list && list.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
                return true;
            }
            if (child instanceof SealItemGrid grid && grid.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
                return true;
            }
            if (child instanceof AmountField field && field.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
                return true;
            }
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /**
     * Draws no vanilla labels: the pages draw their own titles, and the inventory has its own panel.
     */
    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    private GuiSprite sprite(StyleContext style, String name) {
        return style.sprite(GuiStyles.part(name), GuiStyles.sprite(name));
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
}
