// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.screen.page.PageContext;
import com.klikli_dev.codedefinedgui.api.screen.page.Tab;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.api.widget.TooltipAreaWidget;
import com.klikli_dev.codedefinedgui.api.widget.tab.TabIcon;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.seal.client.SealTextButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Base for the pages of the order board: one per tab. A page builds its widgets when the screen is built, and adds them when it is shown. The
 * screen is rebuilt whenever the server sends a new snapshot, so a page always shows the state it was built from.
 * <p>
 * Every text that can be cut short has a tooltip with the full text, and every button has a tooltip.
 */
abstract class BoardPage implements Tab {

    protected final OrderBoardScreen screen;
    protected final ContentRect bounds;
    protected final StyleContext style;
    private final TabIcon icon;
    private final Component title;
    private final List<AbstractWidget> widgets = new ArrayList<>();

    protected BoardPage(OrderBoardScreen screen, ContentRect bounds, StyleContext style, Component title, GuiSprite icon) {
        this.screen = screen;
        this.bounds = bounds;
        this.style = style;
        this.title = title;
        this.icon = GuiStyles.tabIcon(icon);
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
     * @return the page's content area's coordinates, as absolute screen coordinates
     */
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
     * One line of text in a box, cut to the box's width. The tooltip is the full text.
     */
    protected void text(OrderBoardLayout.Box box, Component text, Component tooltip) {
        this.add(new LabelWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), () -> text)
                .withStyle(this.style)
                .withMaxLines(1));
        this.add(new TooltipAreaWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), tooltip));
    }

    /**
     * A hint of a list or a grid: text that wraps into the lines the box has, two lines for the boxes of {@link OrderBoardLayout#TEXT_HEIGHT} twice.
     * The tooltip is the full text.
     */
    protected void hint(OrderBoardLayout.Box box, Component text) {
        this.add(new LabelWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), () -> text)
                .withStyle(this.style)
                .withMaxLines(box.height() / OrderBoardLayout.TEXT_HEIGHT));
        this.add(new TooltipAreaWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), text));
    }

    /**
     * A panel of the golem's inset sprite, at the box.
     */
    protected void frame(OrderBoardLayout.Box box) {
        this.add(new GuiSpriteWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), GuiStyles.sprite("inset")));
    }

    /**
     * The scroll bar of a view at the box: the bar is drawn at the box's right edge, and the wheel over the box steps the view. The view's first
     * row is the screen's ui state, so {@code onStep} sets it and asks for a rebuild.
     */
    protected void scroll(OrderBoardLayout.Box box, int visible, int total, int first, IntConsumer onStep) {
        BoardScroll bar = this.add(new BoardScroll(this.x(box.x()), this.y(box.y()), box.width(), box.height(), visible, total, first, onStep));
        this.screen.registerScroll(bar);
    }

    /**
     * A text button at the box, with its tooltip.
     */
    protected SealTextButton button(OrderBoardLayout.Box box, Component label, Component tooltip, boolean active, Runnable onPress) {
        SealTextButton button = this.add(new SealTextButton(this.x(box.x()), this.y(box.y()), box.width(), box.height(), label, onPress));
        button.active = active;
        button.setTooltip(Tooltip.create(tooltip));
        return button;
    }

    /**
     * A square icon button at the position, of the size of a slot's icon. The icon sprite is drawn over the button, with the tooltip.
     */
    protected void iconButton(int relativeX, int relativeY, String sprite, Component tooltip, boolean active, Runnable onPress) {
        SealTextButton button = this.add(new SealTextButton(this.x(relativeX), this.y(relativeY), OrderBoardLayout.SLOT, OrderBoardLayout.SLOT,
                Component.empty(), onPress));
        button.active = active;
        button.setTooltip(Tooltip.create(tooltip));
        this.add(new GuiSpriteWidget(this.x(relativeX + 1), this.y(relativeY + 1), 16, 16, GuiStyles.sprite(sprite)));
    }
}
