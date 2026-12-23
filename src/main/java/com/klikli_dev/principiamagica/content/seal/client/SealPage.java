// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.screen.page.PageContext;
import com.klikli_dev.codedefinedgui.api.screen.page.Tab;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.ItemIconWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.api.widget.tab.TabIcon;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Base for the pages of the seal screen, one per mode. A page creates its widgets once, when the screen is built, and adds them to the
 * screen when it is shown. The screen is rebuilt whenever the server sends a new config, so a page always shows the config it was built from.
 * <p>
 * Ghost slots are not widgets: a click on one is handled by {@link SealScreen#mouseClicked}, so the item icon drawn in it never takes clicks.
 */
abstract class SealPage implements Tab {

    /**
     * The side of a ghost slot, in pixels.
     */
    static final int GHOST_SIZE = 18;

    /**
     * A ghost slot: a place a click puts the action's item into. Its position is absolute, on the screen.
     *
     * @param x      the left edge
     * @param y      the top edge
     * @param action the action the click sends, built from the cursor at the time of the click
     */
    record Ghost(int x, int y, Supplier<SealAction> action) {
    }

    protected final SealScreen screen;
    protected final ContentRect bounds;
    protected final StyleContext style;
    private final TabIcon icon;
    private final Component title;
    private final List<AbstractWidget> widgets = new ArrayList<>();
    private final List<Ghost> ghosts = new ArrayList<>();

    protected SealPage(SealScreen screen, ContentRect bounds, StyleContext style, Component title, ItemStack iconStack) {
        this.screen = screen;
        this.bounds = bounds;
        this.style = style;
        this.title = title;
        this.icon = (graphics, x, y) -> graphics.item(iconStack, x, y);
    }

    @Override
    public Component title() {
        return this.title;
    }

    @Override
    public TabIcon icon() {
        return this.icon;
    }

    @Override
    public void show(PageContext context) {
        for (AbstractWidget widget : this.widgets) {
            context.widgets().add(widget);
        }
    }

    /**
     * @return the ghost slots of the page, which a click on puts an item into
     */
    List<Ghost> ghosts() {
        return this.ghosts;
    }

    protected SealConfig config() {
        return this.screen.config();
    }

    protected void send(SealAction action) {
        this.screen.send(action);
    }

    protected int x(int relative) {
        return this.bounds.x() + relative;
    }

    protected int y(int relative) {
        return this.bounds.y() + relative;
    }

    protected <T extends AbstractWidget> T add(T widget) {
        this.widgets.add(widget);
        return widget;
    }

    /**
     * The title line at the top of the page, in the page's own style.
     */
    protected void addTitle(Component text) {
        this.add(new LabelWidget(this.x(0), this.y(0), this.bounds.width(), 10, () -> text)
                .withStyle(this.style)
                .withMaxLines(1));
    }

    /**
     * Adds a ghost slot at the relative position: the slot frame, the icon of the item it holds, and the click target.
     */
    protected void addGhost(int relativeX, int relativeY, Supplier<ItemStack> shown, Supplier<SealAction> action) {
        int x = this.x(relativeX);
        int y = this.y(relativeY);
        this.ghosts.add(new Ghost(x, y, action));
        this.add(new ItemIconWidget(x + 1, y + 1, 16, shown));
    }
}
