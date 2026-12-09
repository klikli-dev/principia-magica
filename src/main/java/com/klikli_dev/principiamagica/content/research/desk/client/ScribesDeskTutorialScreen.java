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
import com.klikli_dev.principiamagica.content.research.seshta.Mark;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout.Rect;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * The tutorial of the Scribe's Desk, a GUI layer: the desk's info button pushes it with {@code Minecraft.pushGuiLayer}, so the desk stays open
 * underneath, with its menu. The layer is modal: it gets every input while it is open, and it pops itself, back to the desk, on Esc, on its
 * close button and on a right click. The arrows turn the pages.
 * <p>
 * The layer covers the content of the desk's upper panel. {@code originX} and {@code originY} are the desk's screen position, and the
 * layout rectangles are relative to it, see {@link ScribesDeskLayout}. A page whose text is longer than the body scrolls in it, see
 * {@link #drawBody}: the marks page needs more lines than fit above its glyph row.
 */
final class ScribesDeskTutorialScreen extends Screen {

    static final int PAGES = 11;

    /**
     * The page that shows the four mark glyphs, under its body text: the fifth page, "Marks".
     */
    private static final int MARKS_PAGE = 4;
    /**
     * The height reserved at the bottom of the body on the marks page: the glyph row sits this far above the body's bottom edge, so
     * {@link ScribesDeskLayout#GLYPH_SIZE} pixels of glyphs and two pixels to spare below them.
     */
    private static final int MARKS_GLYPH_RESERVE = ScribesDeskLayout.GLYPH_SIZE + 2;
    private static final int LINE_HEIGHT = WrappedTextWidget.LINE_HEIGHT;
    private static final int BACKDROP = 0xE0000000;

    private final int originX;
    private final int originY;
    private int page = 0;
    private DeskButton previous;
    private DeskButton next;
    private DeskScrollArea bodyScroll;
    private List<FormattedCharSequence> bodyLines = List.of();
    private int bodyLinesPage = -1;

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

        // The body text is drawn in extractRenderState, not by a WrappedTextWidget: a wrapped text widget cuts a page that needs more
        // lines than fit with an ellipsis, while a page here scrolls instead, see drawBody.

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

        this.drawBody(graphics, mouseX, mouseY);

        // The marks page shows the four glyphs, so the words of the page have a picture to match.
        if (this.page == MARKS_PAGE) {
            Rect body = this.onScreen(ScribesDeskLayout.TUTORIAL_BODY);
            int x = body.x();
            int y = body.bottom() - MARKS_GLYPH_RESERVE;
            for (Mark mark : List.of(Mark.EXACT, Mark.TWIN, Mark.KIN, Mark.NONE)) {
                DeskSprites.mark(mark).extractRenderState(graphics, x, y, ScribesDeskLayout.GLYPH_SIZE, ScribesDeskLayout.GLYPH_SIZE);
                graphics.text(this.font, DeskText.markLabel(mark), x + 12, y, GuiStyles.TEXT_PRIMARY, false);
                x += 68;
            }
        }
    }

    /**
     * Draws the body text of the page, clipped to the part of the body that shows text and scrolled by the wheel or its scrollbar. The
     * text wraps at the body width minus the scrollbar's reserve, and {@code Font.split} honours the line breaks in the text, see
     * {@link #textViewport} for how many whole lines show. A page that fits has no scrollbar and draws as it always did.
     */
    private void drawBody(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        this.updateBodyScroll();
        if (this.bodyScroll == null) {
            return;
        }
        Rect viewport = this.bodyScroll.area();
        this.bodyScroll.clip(graphics);
        for (int line = 0; line < this.bodyLines.size(); line++) {
            graphics.text(this.font, this.bodyLines.get(line), viewport.x(),
                    viewport.y() - this.bodyScroll.offset() + line * LINE_HEIGHT, GuiStyles.TEXT_SECONDARY, false);
        }
        this.bodyScroll.unclip(graphics);
        this.bodyScroll.drawBar(graphics, mouseX, mouseY);
    }

    /**
     * The rectangle the body text shows in: the whole body, or the body without the glyph row's reserve on the marks page, shrunk to a
     * whole number of lines so no line is cut in half at its bottom edge.
     */
    private Rect textViewport(Rect body) {
        int available = this.page == MARKS_PAGE ? body.height() - MARKS_GLYPH_RESERVE : body.height();
        int lines = Math.max(1, available / LINE_HEIGHT);
        return new Rect(body.x(), body.y(), body.width(), lines * LINE_HEIGHT);
    }

    /**
     * Rewraps the page's text when the page changes and tells the scroll area its length, so hit tests, the scrollbar and drawing agree.
     * The scroll area is rebuilt when its viewport moves, as it does between the marks page and the others, which starts it at the top.
     */
    private void updateBodyScroll() {
        if (this.font == null) {
            return;
        }
        Rect body = this.onScreen(ScribesDeskLayout.TUTORIAL_BODY);
        Rect viewport = this.textViewport(body);
        if (this.bodyScroll == null || !this.bodyScroll.area().equals(viewport)) {
            this.bodyScroll = new DeskScrollArea(viewport, false, LINE_HEIGHT, ScribesDeskLayout.verticalBar(viewport));
            this.bodyLinesPage = -1;
        }
        if (this.bodyLinesPage != this.page) {
            this.bodyLines = this.font.split(this.body(), body.width() - ScribesDeskLayout.BAR_RESERVE);
            this.bodyLinesPage = this.page;
        }
        this.bodyScroll.length(this.bodyLines.size() * LINE_HEIGHT);
    }

    /**
     * The layer is modal: a click that no button takes is swallowed, so nothing under the layer reacts. A right click closes the layer.
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        this.updateBodyScroll();
        if (event.button() == 0 && this.bodyScroll != null && this.bodyScroll.press(event.x(), event.y())) {
            return true;
        }
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() == 1) {
            this.onClose();
        }
        return true;
    }

    /**
     * The wheel scrolls the page's text. The layer is modal, so the wheel is swallowed everywhere: the desk underneath must not scroll
     * its lists while the tutorial is open.
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        this.updateBodyScroll();
        if (this.bodyScroll != null) {
            this.bodyScroll.wheel(scrollY);
        }
        return true;
    }

    /**
     * A drag moves the body text's scrollbar while its thumb is held, as on the desk's lists.
     */
    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        this.updateBodyScroll();
        if (this.bodyScroll == null) {
            return super.mouseDragged(event, dragX, dragY);
        }
        this.bodyScroll.drag(event.x(), event.y());
        return this.bodyScroll.dragging() || super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.bodyScroll != null) {
            this.bodyScroll.release();
        }
        return super.mouseReleased(event);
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
        this.startOfPage();
        this.updateNavigation();
    }

    private void nextPage() {
        this.page++;
        this.startOfPage();
        this.updateNavigation();
    }

    /**
     * Every page starts at its top: the text is scrolled back to the start, and the new page's text is wrapped on the next draw.
     */
    private void startOfPage() {
        if (this.bodyScroll != null) {
            this.bodyScroll.scrollToStart();
        }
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
