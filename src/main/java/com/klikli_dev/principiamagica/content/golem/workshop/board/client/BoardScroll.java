// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

/**
 * The scroll of a list, the craft grid, or the preview: a bar at the right of its box that shows where the view is, and the mouse wheel over
 * the box, which steps the view by one row. The widget is inactive, so it never takes a click: the rows beside it keep theirs. The screen sends
 * the wheel to it, see {@link OrderBoardScreen#mouseScrolled}.
 */
final class BoardScroll extends AbstractWidget {

    private static final int TRACK = 0xFF2B2B2B;
    private static final int THUMB = 0xFFB8A46A;
    private static final int MIN_THUMB = 8;

    private final int visible;
    private final int total;
    private final int first;
    private final IntConsumer onStep;

    /**
     * @param box     the box the wheel acts in; the bar is drawn at the box's right edge, {@link OrderBoardLayout#SCROLL_WIDTH} wide
     * @param visible the rows or entries the view shows at once
     * @param total   the rows or entries there are
     * @param first   the first row or entry the view shows
     * @param onStep  receives +1 for a step down and -1 for a step up
     */
    BoardScroll(int x, int y, int width, int height, int visible, int total, int first, IntConsumer onStep) {
        super(x, y, width, height, Component.empty());
        this.visible = visible;
        this.total = total;
        this.first = first;
        this.onStep = onStep;
        this.active = false;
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

        int barX = this.getX() + this.getWidth() - OrderBoardLayout.SCROLL_WIDTH;
        int top = this.getY();
        int height = this.getHeight();
        graphics.fill(barX, top, barX + OrderBoardLayout.SCROLL_WIDTH, top + height, TRACK);
        int thumb = Math.max(MIN_THUMB, height * this.visible / this.total);
        int travel = height - thumb;
        int maxFirst = this.total - this.visible;
        int thumbTop = top + (maxFirst == 0 ? 0 : travel * Math.min(this.first, maxFirst) / maxFirst);
        graphics.fill(barX + 1, thumbTop, barX + OrderBoardLayout.SCROLL_WIDTH - 1, thumbTop + thumb, THUMB);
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
