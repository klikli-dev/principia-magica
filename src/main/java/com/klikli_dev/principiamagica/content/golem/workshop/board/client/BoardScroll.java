// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

/**
 * The scroll of a list or the craft grid: a bar at the right edge of its inset box (using the golem's scrollbar sprites) that shows where the view
 * is, and the mouse wheel over the box, which steps the view by one row. The widget is inactive, so it never takes a click: the rows beside it keep
 * theirs. The screen sends the wheel to it, see {@link OrderBoardScreen#mouseScrolled}.
 */
final class BoardScroll extends AbstractWidget {

    private static final int MIN_THUMB = 12;

    private final int barX;
    private final int barY;
    private final int barHeight;
    private final int visible;
    private final int total;
    private final int first;
    private final IntConsumer onStep;

    /**
     * @param x         the left edge of the wheel hit box
     * @param y         the top edge of the wheel hit box
     * @param width     the width of the wheel hit box
     * @param height    the height of the wheel hit box
     * @param barX      the left edge where the scrollbar sprite is drawn
     * @param barY      the top edge where the scrollbar sprite is drawn
     * @param barHeight the height of the scrollbar track
     * @param visible   the rows or entries the view shows at once
     * @param total     the rows or entries there are
     * @param first     the first row or entry the view shows
     * @param onStep    receives +1 for a step down and -1 for a step up
     */
    BoardScroll(int x, int y, int width, int height, int barX, int barY, int barHeight, int visible, int total, int first, IntConsumer onStep) {
        super(x, y, width, height, Component.empty());
        this.barX = barX;
        this.barY = barY;
        this.barHeight = barHeight;
        this.visible = visible;
        this.total = total;
        this.first = first;
        this.onStep = onStep;
        this.active = false;
    }

    BoardScroll(int x, int y, int width, int height, int visible, int total, int first, IntConsumer onStep) {
        this(x, y, width, height,
                x + width - OrderBoardLayout.INSET_PAD - OrderBoardLayout.SCROLL_WIDTH,
                y + OrderBoardLayout.INSET_PAD,
                height - 2 * OrderBoardLayout.INSET_PAD,
                visible, total, first, onStep);
    }

    /**
     * @return whether the view has more rows than it shows, so it scrolls
     */
    boolean scrolls() {
        return this.total > this.visible;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (!this.scrolls()) {
            return;
        }

        GuiSprite track = GuiStyles.sprite("scrollbar_track");
        track.extractRenderState(graphics, this.barX, this.barY, OrderBoardLayout.SCROLL_WIDTH, this.barHeight);

        int thumb = Math.max(MIN_THUMB, this.barHeight * this.visible / this.total);
        int travel = this.barHeight - thumb;
        int maxFirst = this.total - this.visible;
        int thumbTop = this.barY + (maxFirst == 0 ? 0 : travel * Math.min(this.first, maxFirst) / maxFirst);
        GuiSprite handle = GuiStyles.sprite("scrollbar_handle");
        handle.extractRenderState(graphics, this.barX, thumbTop, OrderBoardLayout.SCROLL_WIDTH, thumb);
    }

    /**
     * The wheel over the box steps the view by one row, up or down.
     */
    boolean wheel(double mouseX, double mouseY, double scrollY) {
        if (scrollY == 0 || !this.scrolls() || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }

        this.onStep.accept(scrollY < 0 ? 1 : -1);
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
