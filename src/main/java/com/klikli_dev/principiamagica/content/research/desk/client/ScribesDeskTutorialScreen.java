// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk.client;

import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget.HorizontalAlignment;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget.VerticalAlignment;
import com.klikli_dev.codedefinedgui.api.widget.WrappedTextWidget;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.research.decree.Mark;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout.Rect;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * The tutorial of the Scribe's Desk, a GUI layer: the desk's info button pushes it with {@code Minecraft.pushGuiLayer}, so the desk stays open
 * underneath, with its menu. The layer is modal: it gets every input while it is open, and it pops itself, back to the desk, on Esc, on its
 * close button and on a right click. The arrows turn the pages.
 * <p>
 * The layer covers the content of the desk's upper panel. {@code originX} and {@code originY} are the desk's screen position, and the
 * layout rectangles are relative to it, see {@link ScribesDeskLayout}.
 */
final class ScribesDeskTutorialScreen extends Screen {

    static final int PAGES = 5;

    /**
     * The page that shows the four mark glyphs, under its body text.
     */
    private static final int READING_PAGE = 2;
    private static final int BACKDROP = 0xE0000000;

    private final int originX;
    private final int originY;
    private int page = 0;
    private DeskButton previous;
    private DeskButton next;

    ScribesDeskTutorialScreen(int originX, int originY) {
        super(Component.translatable("tooltip.principiamagica.scribes_desk.tutorial"));
        this.originX = originX;
        this.originY = originY;
    }

    @Override
    protected void init() {
        StyleContext style = GuiStyles.context();

        Rect frame = this.onScreen(ScribesDeskLayout.TUTORIAL_FRAME);
        this.addRenderableWidget(new GuiSpriteWidget(frame.x(), frame.y(), frame.width(), frame.height(), DeskSprites.TUTORIAL_FRAME));

        Rect title = this.onScreen(ScribesDeskLayout.TUTORIAL_TITLE);
        this.addRenderableWidget(new LabelWidget(title.x(), title.y(), title.width(), title.height(), this::heading)
                .withStyle(style)
                .withBackground(DeskSprites.TITLE_BAND)
                .withPadding(4, 0)
                .withAlignment(HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE)
                .withMaxLines(1));

        Rect body = this.onScreen(ScribesDeskLayout.TUTORIAL_BODY);
        this.addRenderableWidget(new WrappedTextWidget(body.x(), body.y(), body.width(), this::body)
                .withColor(GuiStyles.TEXT_SECONDARY)
                .withMaxLines(body.height() / WrappedTextWidget.LINE_HEIGHT));

        GuiSprite button = sprite(style, "button");
        GuiSprite buttonHover = sprite(style, "button_hover");
        GuiSprite buttonDisabled = sprite(style, "button_disabled");
        this.previous = this.addRenderableWidget(new DeskButton(this.onScreen(ScribesDeskLayout.TUTORIAL_PREV), button, buttonHover,
                buttonDisabled, "<", this::previousPage));
        this.next = this.addRenderableWidget(new DeskButton(this.onScreen(ScribesDeskLayout.TUTORIAL_NEXT), button, buttonHover,
                buttonDisabled, ">", this::nextPage));
        this.updateNavigation();

        Rect pageRect = this.onScreen(ScribesDeskLayout.TUTORIAL_PAGE);
        this.addRenderableWidget(new LabelWidget(pageRect.x(), pageRect.y(), pageRect.width(), pageRect.height(), this::pageLabel)
                .withColor(GuiStyles.TEXT_SECONDARY)
                .withAlignment(HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE)
                .withMaxLines(1));

        // The close button sits where the desk's info button is, so it looks like the button that opened the tutorial.
        this.addRenderableWidget(new DeskButton(this.onScreen(ScribesDeskLayout.INFO_BUTTON), DeskSprites.CLOSE_BUTTON,
                DeskSprites.CLOSE_BUTTON_HOVER, DeskSprites.CLOSE_BUTTON, null, this::onClose)
                .withTooltip(Component.translatable("tooltip.principiamagica.scribes_desk.tutorial_close")));
    }

    /**
     * The backdrop dims the desk's upper panel only, and the rest of the desk stays as it is. The layer draws no panorama or blur.
     */
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Rect frame = this.onScreen(ScribesDeskLayout.TUTORIAL_FRAME);
        graphics.fill(frame.x(), frame.y(), frame.right(), frame.bottom(), BACKDROP);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        // The reading page shows the four glyphs, so the words of the page have a picture to match.
        if (this.page == READING_PAGE) {
            Rect body = this.onScreen(ScribesDeskLayout.TUTORIAL_BODY);
            int x = body.x();
            int y = body.bottom() - 11;
            for (Mark mark : List.of(Mark.EXACT, Mark.TWIN, Mark.KIN, Mark.NONE)) {
                DeskSprites.mark(mark).extractRenderState(graphics, x, y, ScribesDeskLayout.GLYPH_SIZE, ScribesDeskLayout.GLYPH_SIZE);
                graphics.text(this.font, ScribesDeskScreen.markLabel(mark), x + 12, y, GuiStyles.TEXT_PRIMARY, false);
                x += 68;
            }
        }
    }

    /**
     * The layer is modal: a click that no button takes is swallowed, so nothing under the layer reacts. A right click closes the layer.
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() == 1) {
            this.onClose();
        }
        return true;
    }

    /**
     * Esc, the close button and the right click all close the layer, which returns to the desk underneath.
     */
    @Override
    public void onClose() {
        this.minecraft.popGuiLayer();
    }

    private void previousPage() {
        this.page--;
        this.updateNavigation();
    }

    private void nextPage() {
        this.page++;
        this.updateNavigation();
    }

    /**
     * The arrows are inactive at the ends of the pages.
     */
    private void updateNavigation() {
        this.previous.active = this.page > 0;
        this.next.active = this.page < PAGES - 1;
    }

    private Component heading() {
        return Component.translatable("gui.principiamagica.scribes_desk.tutorial.heading." + (this.page + 1));
    }

    private Component body() {
        return Component.translatable("gui.principiamagica.scribes_desk.tutorial.body." + (this.page + 1));
    }

    private Component pageLabel() {
        return Component.translatable("gui.principiamagica.scribes_desk.tutorial.page", this.page + 1, PAGES);
    }

    private Rect onScreen(Rect rect) {
        return ScribesDeskLayout.translate(rect, this.originX, this.originY);
    }

    private static GuiSprite sprite(StyleContext style, String name) {
        return style.sprite(GuiStyles.part(name), GuiStyles.sprite(name));
    }
}
