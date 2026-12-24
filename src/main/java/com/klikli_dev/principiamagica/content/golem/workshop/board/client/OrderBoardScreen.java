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
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardMenu;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopAction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The order board's screen: a tab rail, and one panel with the tab's page. The pages show the snapshot the server last sent, see
 * {@link ClientOrderBoard}; every change is sent to the server as a {@link WorkshopAction}, which the server validates and answers with a new
 * snapshot. The screen is rebuilt when the snapshot changes, and its state, the {@link OrderBoardUi}, survives the rebuild.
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
     * The server's reason for the last refused action, shown until the next action is sent.
     */
    private @Nullable Component refusal;

    public OrderBoardScreen(OrderBoardMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, WIDTH, HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        this.pages.clear();
        this.tabs = null;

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

        if (this.refusal != null) {
            Component reason = this.refusal;
            this.addGuiWidget(new LabelWidget(content.x(), content.y() + content.height() - OrderBoardLayout.TEXT_HEIGHT, content.width(),
                    OrderBoardLayout.TEXT_HEIGHT, () -> reason).withStyle(style));
        }
    }

    /**
     * Shows the server's reason for refusing the last action. The reason stays until the next action is sent.
     *
     * @param outcome why the server refused the action
     */
    public void refused(WorkshopBoardActions.Outcome outcome) {
        this.refusal = Component.translatable("gui.principiamagica.workshop.board.refused." + outcome.name().toLowerCase(Locale.ROOT));
        this.rebuild();
    }

    /**
     * The menu ends with the board: the screen closes when the board is gone or the player is out of reach.
     */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.minecraft != null && this.minecraft.player != null && !this.menu.stillValid(this.minecraft.player)) {
            this.onClose();
        }
    }

    /**
     * Rebuilds the pages for the snapshot the server has just sent. The state survives: the tab, the search, the selection and the scrolls.
     */
    public void snapshotChanged() {
        this.rebuild();
    }

    /**
     * The server answered a preview request: the panel shows the answer, if it is for the request the screen shows.
     */
    public void previewChanged() {
        this.rebuild();
    }

    /**
     * Rebuilds the widgets of the screen, keeping its state.
     */
    void rebuild() {
        this.rebuildWidgets();
    }

    /**
     * @return the state of the screen, kept across rebuilds
     */
    OrderBoardUi ui() {
        return this.ui;
    }

    /**
     * Sends an action to the server, which validates it and answers with the board as it is now.
     */
    void send(WorkshopAction action) {
        this.refusal = null;
        Networking.sendToServer(new MessageWorkshopAction(action));
    }

    private void selectTab(int index) {
        this.ui.selectTab(index);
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
        return List.of(new Rect2i(this.leftPos + OrderBoardLayout.PANEL_X, this.topPos + OrderBoardLayout.PANEL_Y,
                OrderBoardLayout.PANEL_WIDTH, OrderBoardLayout.PANEL_HEIGHT));
    }
}
