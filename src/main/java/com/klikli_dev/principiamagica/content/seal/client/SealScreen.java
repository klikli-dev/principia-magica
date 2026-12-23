// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.screen.GuiHost;
import com.klikli_dev.codedefinedgui.api.screen.WidgetGroup;
import com.klikli_dev.codedefinedgui.api.screen.page.Tab;
import com.klikli_dev.codedefinedgui.api.screen.page.TabHost;
import com.klikli_dev.codedefinedgui.api.style.BuiltinGuiParts;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.ScrollListWidget;
import com.mojang.blaze3d.platform.InputConstants;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.client.gui.GolemSlotWidgets;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealDisplay;
import com.klikli_dev.principiamagica.content.seal.SealMenu;
import com.klikli_dev.principiamagica.content.seal.SealMode;
import com.klikli_dev.principiamagica.content.seal.SealTarget;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageSealAction;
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
 * The settings screen of a clay seal, in the golem GUI's look: a tab rail on the left, the mode's page in its own panel, and the player inventory
 * in the golem's inventory panel below. Every edit is sent to the server as a {@link SealAction}, and the screen is rebuilt when the server
 * sends the new config. The screen is also rebuilt when the seal's display changes, so the Contents page stays live.
 * <p>
 * The screen keeps its own state, the {@link Ui}: the selected tab, the selected entry, the open tag chooser or icon picker, the pages and the
 * scroll positions. The state survives every rebuild.
 */
public class SealScreen extends AbstractContainerScreen<SealMenu> implements GuiHost {

    public static final int WIDTH = SealLayout.WIDTH;
    public static final int HEIGHT = SealLayout.HEIGHT;
    /**
     * The time the display chooser's matching may spend per tick, in nanoseconds.
     */
    private static final long MATCH_BUDGET_NANOS = 2_000_000L;

    /**
     * What the player has open on the screen, kept across rebuilds. Client side only.
     */
    static final class Ui {
        /**
         * The selected tab, the mode's ordinal.
         */
        int tab;
        /**
         * The selected entry of the Items grid, or -1.
         */
        int selected = -1;
        /**
         * Whether the tag chooser is open for the selected entry.
         */
        boolean tagChooser;
        /**
         * Whether the icon picker is open for the selected entry.
         */
        boolean iconPicker;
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
         * The number of rules the Attributes list last showed. A rule added since then is scrolled into view.
         */
        int seenRules;
    }

    /**
     * The scrolling lists and grids of the pages, kept across rebuilds with their scroll, see {@link SealScrollKeeper}.
     */
    enum Scrolling {
        RULES, CANDIDATES, TAGS, PICKER, CHOOSER
    }

    private final Ui ui = new Ui();
    private final SealScrollKeeper<Scrolling> keptScrolls = new SealScrollKeeper<>();
    private @Nullable TabHost tabs;
    private final List<SealPage> pages = new ArrayList<>();
    private SealDisplay builtDisplay = SealDisplay.EMPTY;
    /**
     * The matching of the candidates against the current rules, kept while the rules stay the same. Null until the chooser opens.
     */
    private SealCandidates.@Nullable Job matchJob;
    /**
     * The grid of the open display chooser, which the matching refreshes. Null while the chooser is closed.
     */
    private @Nullable SealItemGrid chooserGrid;

    public SealScreen(SealMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, WIDTH, HEIGHT);
        this.ui.tab = menu.config().mode() == SealMode.ATTRIBUTES ? 1 : 0;
        this.ui.seenRules = menu.config().attributes().rules().size();
    }

    @Override
    protected void init() {
        super.init();
        this.pages.clear();
        this.chooserGrid = null;
        this.builtDisplay = this.display();

        int entries = this.menu.config().entries().size();
        if (this.ui.selected >= entries) {
            this.ui.selected = -1;
        }

        Level level = this.level();
        if (this.ui.displayChooser && level != null && !this.config().attributes().rules().isEmpty()) {
            this.matchJob = SealCandidates.jobFor(this.matchJob, this.config().attributes(), level);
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

        this.pages.add(new SealItemsPage(this, content, style));
        this.pages.add(new SealAttributesPage(this, content, style));
        List<Tab> tabs = List.copyOf(this.pages);

        this.tabs = new TabHost(this, panel, tabs, this::selectTab, style);
        this.tabs.select(this.ui.tab);
    }

    /**
     * The seal's display changes with its container, so the page is rebuilt when it does. Other changes come with a new config. The screen closes
     * when its seal is gone: a held seal that left the slot, or a placed seal that is broken or too far away.
     */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.minecraft != null && this.minecraft.player != null && !this.menu.stillValid(this.minecraft.player)) {
            this.onClose();
            return;
        }

        if (!this.display().equals(this.builtDisplay)) {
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
        }
    }

    /**
     * @return the matches the chooser shows: none without rules, otherwise those whose name contains the search
     */
    List<ItemStack> chooserEntries() {
        if (this.matchJob == null || this.config().attributes().rules().isEmpty()) {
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
     * @return the chooser's hint: why nothing can be picked, or nothing while items are shown
     */
    Component chooserHint() {
        if (this.held()) {
            return Component.translatable("gui.principiamagica.seal.display.hint.held");
        }

        if (this.config().attributes().rules().isEmpty()) {
            return Component.translatable("gui.principiamagica.seal.display.hint.no_rules");
        }

        if (this.matchJob != null && !this.matchJob.done()) {
            return Component.translatable("gui.principiamagica.seal.display.hint.matching");
        }

        if (this.chooserEntries().isEmpty()) {
            return Component.translatable("gui.principiamagica.seal.display.hint.no_match");
        }

        return Component.empty();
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
     * A tab click: the mode becomes the tab's mode, as before, and the tab's view resets to its default.
     */
    private void selectTab(int index) {
        this.ui.tab = index;
        this.ui.tagChooser = false;
        this.ui.iconPicker = false;
        this.ui.displayChooser = false;
        SealMode mode = index == 0 ? SealMode.ITEMS : SealMode.ATTRIBUTES;
        if (this.menu.config().mode() != mode) {
            this.send(new SealAction(SealAction.Kind.MODE, 0, mode.ordinal(), ItemStack.EMPTY));
        }
    }

    /**
     * Selects an entry of the Items grid, and closes the views of the previous selection.
     */
    void select(int index) {
        this.update(state -> {
            state.selected = index;
            state.tagChooser = false;
            state.iconPicker = false;
            state.displayChooser = false;
        });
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
     * @return whether the settings are those of a seal in the player's inventory, not of a placed one
     */
    boolean held() {
        return this.menu.target() instanceof SealTarget.Held;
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
        if (this.tabs == null || this.tabs.selected() < 0 || this.tabs.selected() >= this.pages.size()) {
            return List.of();
        }

        return this.pages.get(this.tabs.selected()).cells();
    }

    /**
     * A click on a cell: with an item on the cursor, an empty cell takes it; otherwise the cell's selection runs. Every other click is handled as
     * usual.
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            for (SealPage.Cell cell : this.cells()) {
                if (event.x() >= cell.x() && event.x() < cell.x() + SealLayout.SLOT
                        && event.y() >= cell.y() && event.y() < cell.y() + SealLayout.SLOT) {
                    ItemStack cursor = this.cursorStack();
                    if (cell.drop() != null && !cursor.isEmpty()) {
                        this.send(cell.drop().apply(cursor));
                    } else if (cell.select() != null) {
                        cell.select().run();
                    }
                    return true;
                }
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    /**
     * Escape goes back one page first: the tag chooser and the icon picker close to the entry's panel. Only when no page is open does it close
     * the screen.
     */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE && (this.ui.tagChooser || this.ui.iconPicker || this.ui.displayChooser)) {
            this.update(state -> {
                state.tagChooser = false;
                state.iconPicker = false;
                state.displayChooser = false;
            });
            return true;
        }

        return super.keyPressed(event);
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
