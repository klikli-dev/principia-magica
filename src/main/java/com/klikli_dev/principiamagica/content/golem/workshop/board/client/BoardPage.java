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
import com.klikli_dev.principiamagica.client.gui.ScaledIconButtonWidget;
import com.klikli_dev.principiamagica.content.seal.client.SealTextButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Base for the pages of the order board: one per tab. A page builds its widgets only when it is shown, in {@link #build()}, and the constructor only
 * stores its fields: the screen constructs every page, but builds only the page of the tab that is shown, so a hidden page registers no scroll, asks
 * for no preview. The screen is rebuilt whenever the server sends a new snapshot, so a page always shows the state it was built
 * from.
 * <p>
 * Uses the golem's cartouche headers, dark insets with list colours, and scaled icon buttons. Every text that can be cut short has a tooltip with
 * the full text, and every button has a tooltip.
 */
abstract class BoardPage implements Tab {

    final OrderBoardScreen screen;
    final ContentRect bounds;
    final StyleContext style;
    private final TabIcon icon;
    private final Component title;
    private final List<AbstractWidget> widgets = new ArrayList<>();
    private boolean built;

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
        if (!this.built) {
            this.built = true;
            this.build();
        }
        for (AbstractWidget widget : this.widgets) {
            context.widgets().add(widget);
        }
    }

    /**
     * Builds the page's widgets into {@link #widgets}, once, when the page is first shown. The constructor only stores its fields, so a page that
     * is never shown builds nothing.
     */
    abstract void build();

    /**
     * @return the page's content area's coordinates, as absolute screen coordinates
     */
    int x(int relative) {
        return this.bounds.x() + relative;
    }

    int y(int relative) {
        return this.bounds.y() + relative;
    }

    <T extends AbstractWidget> T add(T widget) {
        this.widgets.add(widget);
        return widget;
    }

    /**
     * Whether a tooltip that repeats the label is needed: a tooltip that is not the same text as the label is always needed, and a repeating tooltip
     * is needed only when the text does not fit its box in the lines shown, one line by width or wrapped by the lines the box has.
     */
    private boolean needsTooltip(OrderBoardLayout.Box box, Component text, Component tooltip, int maxLines) {
        if (!tooltip.getString().equals(text.getString())) {
            return true;
        }
        var font = Minecraft.getInstance().font;
        return maxLines <= 1 ? font.width(text) > box.width() : font.split(text, box.width()).size() > maxLines;
    }

    /**
     * One line of text in a box, cut to the box's width, with the full text in a tooltip when needed.
     */
    void text(OrderBoardLayout.Box box, Component text, Component tooltip) {
        this.text(box, text, tooltip, GuiStyles.TEXT_PRIMARY);
    }

    void text(OrderBoardLayout.Box box, Component text, Component tooltip, int color) {
        this.add(new LabelWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), () -> text)
                .withStyle(this.style)
                .withColor(color)
                .withMaxLines(1));
        if (needsTooltip(box, text, tooltip, 1)) {
            this.add(new TooltipAreaWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), tooltip));
        }
    }

    /**
     * One line of text in a box with the given colour, cut to the box's width, with no tooltip of its own (for rows that share one row tooltip).
     */
    void textNoTooltip(OrderBoardLayout.Box box, Component text, int color) {
        this.add(new LabelWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), () -> text)
                .withStyle(this.style)
                .withColor(color)
                .withMaxLines(1));
    }

    /**
     * Draws a cartouche header sprite with the title centred inside 6 px horizontal padding, adding a tooltip when cut or distinct.
     */
    void cartouche(OrderBoardLayout.Box box, Component title, Component tooltip) {
        this.add(new LabelWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), () -> title)
                .withStyle(this.style)
                .withBackground(GuiStyles.sprite("cartouche"))
                .withPadding(6, 0)
                .withAlignment(LabelWidget.HorizontalAlignment.CENTER, LabelWidget.VerticalAlignment.MIDDLE)
                .withMaxLines(1));
        OrderBoardLayout.Box inner = new OrderBoardLayout.Box(box.x() + 6, box.y(), Math.max(0, box.width() - 12), box.height());
        if (needsTooltip(inner, title, tooltip, 1)) {
            this.add(new TooltipAreaWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), tooltip));
        }
    }

    /**
     * Draws the standard subpage header: a 16x16 back icon button on the left and a cartouche title beside it.
     */
    void backHeader(OrderBoardLayout.Box backBox, OrderBoardLayout.Box titleBox, Component title, Component titleTooltip,
                    Component backTooltip, Runnable onBack) {
        this.iconButton(backBox, "icon_back", backTooltip, true, onBack);
        this.cartouche(titleBox, title, titleTooltip);
    }

    /**
     * One line of text, centred horizontally and vertically in the box, with its tooltip when cut or distinct.
     */
    void centred(OrderBoardLayout.Box box, Component text, Component tooltip) {
        this.centred(box, text, tooltip, GuiStyles.TEXT_PRIMARY);
    }

    void centred(OrderBoardLayout.Box box, Component text, Component tooltip, int color) {
        this.add(new LabelWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), () -> text)
                .withStyle(this.style)
                .withColor(color)
                .withAlignment(LabelWidget.HorizontalAlignment.CENTER, LabelWidget.VerticalAlignment.MIDDLE)
                .withMaxLines(1));
        if (needsTooltip(box, text, tooltip, 1)) {
            this.add(new TooltipAreaWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), tooltip));
        }
    }

    /**
     * A hint of a list or a grid: text that wraps into the lines the box has, with the full text in a tooltip when cut.
     */
    void hint(OrderBoardLayout.Box box, Component text) {
        int maxLines = Math.max(1, box.height() / OrderBoardLayout.TEXT_HEIGHT);
        this.add(new LabelWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), () -> text)
                .withStyle(this.style)
                .withMaxLines(maxLines));
        if (needsTooltip(box, text, text, maxLines)) {
            this.add(new TooltipAreaWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), text));
        }
    }

    /**
     * A hint centred horizontally and vertically in its box, wrapping into the lines the box has, with the full text in a tooltip when cut.
     */
    void centredHint(OrderBoardLayout.Box box, Component text) {
        int maxLines = Math.max(1, box.height() / OrderBoardLayout.TEXT_HEIGHT);
        this.add(new LabelWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), () -> text)
                .withStyle(this.style)
                .withAlignment(LabelWidget.HorizontalAlignment.CENTER, LabelWidget.VerticalAlignment.MIDDLE)
                .withMaxLines(maxLines));
        if (needsTooltip(box, text, text, maxLines)) {
            this.add(new TooltipAreaWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), text));
        }
    }

    /**
     * A panel of the golem's inset sprite, at the box.
     */
    void frame(OrderBoardLayout.Box box) {
        this.add(new GuiSpriteWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), GuiStyles.sprite("inset")));
    }

    /**
     * The scroll bar of a view at the inset box: the bar is drawn at the inner right edge, and the wheel over the box steps the view.
     */
    void scroll(OrderBoardLayout.Box box, int visible, int total, int first, IntConsumer onStep) {
        BoardScroll bar = this.add(new BoardScroll(this.x(box.x()), this.y(box.y()), box.width(), box.height(), visible, total, first, onStep));
        this.screen.registerScroll(bar);
    }

    /**
     * Registers a scroll bar whose wheel area ({@code wheelBox}) differs from its drawn track ({@code barBox}), used by the 10-column craft grid.
     */
    void scrollAt(OrderBoardLayout.Box wheelBox, OrderBoardLayout.Box barBox, int visible, int total, int first, IntConsumer onStep) {
        BoardScroll bar = this.add(new BoardScroll(this.x(wheelBox.x()), this.y(wheelBox.y()), wheelBox.width(), wheelBox.height(),
                this.x(barBox.x()), this.y(barBox.y()), barBox.height(), visible, total, first, onStep));
        this.screen.registerScroll(bar);
    }

    /**
     * A text button at the box, with its tooltip.
     */
    SealTextButton button(OrderBoardLayout.Box box, Component label, Component tooltip, boolean active, Runnable onPress) {
        SealTextButton button = this.add(new SealTextButton(this.x(box.x()), this.y(box.y()), box.width(), box.height(), label, onPress));
        button.active = active;
        button.setTooltip(Tooltip.create(tooltip));
        return button;
    }

    /**
     * A square icon button in the golem's button look: 12px icon in a 16x16 button, 14px icon in an 18x18 button.
     */
    ScaledIconButtonWidget iconButton(OrderBoardLayout.Box box, String sprite, Component tooltip, boolean active, Runnable onPress) {
        int size = box.width();
        int iconSize = size <= 16 ? 12 : 14;
        ScaledIconButtonWidget button = this.add(new ScaledIconButtonWidget(this.x(box.x()), this.y(box.y()), size,
                GuiStyles.sprite(sprite), iconSize, tooltip, onPress));
        button.withStyle(this.style);
        button.active = active;
        return button;
    }

    ScaledIconButtonWidget iconButton(int relativeX, int relativeY, int size, String sprite, Component tooltip, boolean active, Runnable onPress) {
        return this.iconButton(new OrderBoardLayout.Box(relativeX, relativeY, size, size), sprite, tooltip, active, onPress);
    }
}
