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
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.client.gui.GolemSlotWidgets;
import com.klikli_dev.principiamagica.content.golem.menu.GolemMenuLayout;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealDisplay;
import com.klikli_dev.principiamagica.content.seal.SealMenu;
import com.klikli_dev.principiamagica.content.seal.SealMode;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageSealAction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The settings screen of a clay seal. A vertical tab rail selects the mode: Contents, Items or Attributes. The panel shows the page of the
 * mode, and the player inventory is its own panel below, the same as on the golem screen.
 * <p>
 * Every edit is sent to the server as a {@link SealAction}, and the screen is rebuilt when the server sends the new config. The screen is also
 * rebuilt when the seal's display changes, so the Contents page stays live while the container is open.
 */
public class SealScreen extends AbstractContainerScreen<SealMenu> implements GuiHost {

    public static final int WIDTH = GolemMenuLayout.WIDTH;
    public static final int HEIGHT = GolemMenuLayout.HEIGHT;

    private @Nullable TabHost tabs;
    private final List<SealPage> pages = new ArrayList<>();
    private SealDisplay builtDisplay = SealDisplay.EMPTY;

    public SealScreen(SealMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, WIDTH, HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        this.pages.clear();
        this.builtDisplay = this.display();

        ContentRect screen = new ContentRect(this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
        ContentRect panel = new ContentRect(this.leftPos + GolemMenuLayout.PANEL_X, this.topPos + GolemMenuLayout.PANEL_Y,
                GolemMenuLayout.PANEL_WIDTH, GolemMenuLayout.PANEL_HEIGHT);
        ContentRect inventory = new ContentRect(this.leftPos + GolemMenuLayout.INVENTORY_PANEL_X, this.topPos + GolemMenuLayout.INVENTORY_PANEL_Y,
                GolemMenuLayout.INVENTORY_PANEL_WIDTH, GolemMenuLayout.INVENTORY_PANEL_HEIGHT);
        ContentRect content = GolemMenuLayout.content(panel);

        StyleContext style = GuiStyles.context();
        this.addGuiWidget(new GuiSpriteWidget(panel.x(), panel.y(), panel.width(), panel.height(), sprite(style, "panel")));
        this.addGuiWidget(new GuiSpriteWidget(inventory.x(), inventory.y(), inventory.width(), inventory.height(),
                style.sprite(BuiltinGuiParts.PLAYER_INVENTORY_BACKGROUND, GuiStyles.sprite("inventory_panel"))));

        WidgetGroup playerSlots = new WidgetGroup(this);
        GuiSprite slot = style.sprite(BuiltinGuiParts.PLAYER_SLOT, GuiStyles.sprite("slot"));
        for (Slot playerSlot : this.menu.slots) {
            playerSlots.add(GolemSlotWidgets.background(screen, playerSlot, slot, -1, -1));
        }

        this.pages.add(new SealContentsPage(this, content, style));
        this.pages.add(new SealItemsPage(this, content, style));
        this.pages.add(new SealAttributesPage(this, content, style));
        List<Tab> tabs = List.copyOf(this.pages);

        this.tabs = new TabHost(this, panel, tabs, index -> this.selectMode(SealMode.values()[index]), style);
        this.tabs.select(this.menu.config().mode().ordinal());
    }

    /**
     * The seal's display changes with its container, so the page is rebuilt when it does. Other changes come with a new config.
     */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (!this.display().equals(this.builtDisplay)) {
            this.rebuildWidgets();
        }
    }

    /**
     * Rebuilds the screen for a new config from the server.
     */
    public void onConfigChanged() {
        this.rebuildWidgets();
    }

    /**
     * Asks the server to set the mode. The mode is kept per page, so switching keeps every page's settings.
     */
    private void selectMode(SealMode mode) {
        if (this.menu.config().mode() == mode) {
            return;
        }

        this.send(new SealAction(SealAction.Kind.MODE, 0, mode.ordinal(), ItemStack.EMPTY));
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
     * @return a copy of the cursor's item, the item a ghost slot takes
     */
    ItemStack cursorStack() {
        return this.menu.getCarried().copy();
    }

    /**
     * @return the display of the seal as the client has it, or empty while the seal is not in the level
     */
    SealDisplay display() {
        BlockEntity blockEntity = this.minecraft == null || this.minecraft.level == null ? null : this.minecraft.level.getBlockEntity(this.menu.pos());
        return blockEntity instanceof SealBlockEntity seal ? seal.display() : SealDisplay.EMPTY;
    }

    /**
     * A click on a ghost slot of the shown page sends its action. Every other click is handled as usual.
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && this.tabs != null) {
            int index = this.tabs.selected();
            if (index >= 0 && index < this.pages.size()) {
                for (SealPage.Ghost ghost : this.pages.get(index).ghosts()) {
                    if (event.x() >= ghost.x() && event.x() < ghost.x() + SealPage.GHOST_SIZE
                            && event.y() >= ghost.y() && event.y() < ghost.y() + SealPage.GHOST_SIZE) {
                        this.send(ghost.action().get());
                        return true;
                    }
                }
            }
        }

        return super.mouseClicked(event, doubleClick);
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
