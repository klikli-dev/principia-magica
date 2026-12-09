// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk.client;

import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusData;
import com.klikli_dev.principiamagica.content.research.seshta.Mark;
import com.klikli_dev.principiamagica.content.research.desk.DeskView;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout.Rect;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskMenu;
import com.klikli_dev.principiamagica.client.principle.PrincipleRenderer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The seshta row of the Scribe's Desk: a cartouche per position of the seshta, the revealed principle or a question mark. Under each open gap
 * is its best mark so far. The row scrolls sideways when the seshta is longer than the row. A click on an open gap selects it, see
 * {@link DeskState}, and its tooltip says what the gap is and what could fill it.
 */
final class DeskSeshtaRow {

    private static final int FLASH_COLOR = 0x66FFFFFF;

    private final Font font;
    private final ScribesDeskMenu menu;
    private final DeskState state;
    private final DeskScrollArea scroll = new DeskScrollArea(ScribesDeskLayout.SESHTA, true, ScribesDeskLayout.CARTOUCHE_STEP,
            ScribesDeskLayout.SESHTA_SCROLLBAR);

    DeskSeshtaRow(Font font, ScribesDeskMenu menu, DeskState state) {
        this.font = font;
        this.menu = menu;
        this.state = state;
    }

    DeskScrollArea scroll() {
        return this.scroll;
    }

    /**
     * Sets the length of the seshta row for this frame: one cartouche step per position, the last cartouche ends the row.
     */
    void updateLength() {
        DeskView view = this.menu.view();
        this.scroll.length(Math.max(0, view.length() * ScribesDeskLayout.CARTOUCHE_STEP - (ScribesDeskLayout.CARTOUCHE_STEP - ScribesDeskLayout.CARTOUCHE_SIZE)));
    }

    /**
     * Draws the seshta row. The cartouches of the gaps a hovered reading would fill are outlined: only readings that fit at the selected
     * gap hint, a dimmed reading that fits only elsewhere outlines nothing. A gap under the mouse has its tooltip.
     *
     * @param hint the open gaps the hovered reading would fill
     * @param now  the game time, for the flashing gaps
     */
    void draw(GuiGraphicsExtractor graphics, DeskPointer pointer, SeshtaPapyrusData data, Set<Integer> hint, long now) {
        DeskView view = this.menu.view();
        Rect area = this.scroll.area();

        this.scroll.clip(graphics);
        for (int position = 0; position < view.length(); position++) {
            int x = area.x() + this.scroll.itemPosition(position);
            int y = ScribesDeskLayout.CARTOUCHE_Y;
            int size = ScribesDeskLayout.CARTOUCHE_SIZE;
            boolean revealed = view.revealed().get(position).isPresent();

            // The base sprite is always drawn first. cartouche_selected is only an overlay with a transparent interior, so it goes on top.
            GuiSprite base = revealed ? DeskSprites.CARTOUCHE : DeskSprites.CARTOUCHE_GAP;
            base.extractRenderState(graphics, x, y, size, size);

            Optional<Holder<Principle>> principle = view.revealed().get(position);
            if (principle.isPresent()) {
                DeskDrawing.principleInCartouche(graphics, principle.get(), x + 3, y + 3);
            } else {
                DeskDrawing.centred(graphics, this.font, Component.literal("?"), y + 7, GuiStyles.TEXT_SECONDARY, x + 11);
            }

            if (this.state.isFlashing(position, now)) {
                graphics.fill(x, y, x + size, y + size, FLASH_COLOR);
            }
            // The hint goes under the selected overlay, which has a transparent interior and sits one pixel inside the hint's outline.
            if (hint.contains(position) && !revealed) {
                DeskSprites.CARTOUCHE_HINT.extractRenderState(graphics, x, y, size, size);
            }
            if (position == this.state.selectedGap() && !revealed) {
                DeskSprites.CARTOUCHE_SELECTED.extractRenderState(graphics, x, y, size, size);
            }

            if (!revealed) {
                this.drawGlyphBelow(graphics, data, position, x);
            }
        }
        this.scroll.unclip(graphics);
        this.scroll.drawBar(graphics, pointer.x(), pointer.y());

        if (this.scroll.contains(pointer.x(), pointer.y())) {
            int position = this.scroll.indexAt(pointer.x(), pointer.y());
            if (position >= 0 && position < view.length() && data.gap(position).isPresent() && !data.gap(position).get().isFilled()) {
                graphics.setTooltipForNextFrame(this.font, this.gapTooltip(data, position), Optional.empty(), pointer.mouseX(), pointer.mouseY());
            }
        }
    }

    /**
     * A click on an open gap selects it, or deselects it when it is the selected gap. Selecting a gap brings its cartouche into view, it scrolls
     * the least amount needed.
     *
     * @return true if the click is on an open gap, false if it is not, so the click goes on to the other columns.
     */
    boolean click(double x, double y, SeshtaPapyrusData data) {
        if (!this.scroll.contains(x, y)) {
            return false;
        }
        int position = this.scroll.indexAt(x, y);
        if (position >= 0 && position < this.menu.view().length() && data.gap(position).isPresent() && !data.gap(position).get().isFilled()) {
            this.state.toggleGap(position);
            if (this.state.selectedGap() >= 0) {
                this.scroll.reveal(position * ScribesDeskLayout.CARTOUCHE_STEP, ScribesDeskLayout.CARTOUCHE_SIZE);
            }
            return true;
        }
        return false;
    }

    /**
     * Draws the mark under an open gap's cartouche: the gap's best mark so far. Nothing is drawn while no probe has marked the gap.
     */
    private void drawGlyphBelow(GuiGraphicsExtractor graphics, SeshtaPapyrusData data, int position, int x) {
        if (data.gap(position).isEmpty() || data.gap(position).get().isFilled()) {
            return;
        }
        int glyphX = x + (ScribesDeskLayout.CARTOUCHE_SIZE - ScribesDeskLayout.GLYPH_SIZE) / 2;
        int glyphY = ScribesDeskLayout.GLYPH_Y;
        data.bestMark(position).ifPresent(value -> DeskSprites.mark(value).extractRenderState(graphics, glyphX, glyphY,
                ScribesDeskLayout.GLYPH_SIZE, ScribesDeskLayout.GLYPH_SIZE));
    }

    /**
     * The tooltip of an open gap's cartouche: its best mark and the probes that achieved it, and a hint about what fills it. The hint shows
     * the known links around the gap and "?" for the others, and never the gap's own principle.
     */
    private List<Component> gapTooltip(SeshtaPapyrusData data, int position) {
        List<Component> lines = new ArrayList<>();
        Optional<Mark> best = data.bestMark(position);
        if (best.isPresent()) {
            lines.add(Component.translatable("tooltip.principiamagica.scribes_desk.best_mark", DeskText.markLabel(best.get())));
            List<Component> achieved = new ArrayList<>();
            for (SeshtaPapyrusData.Probe probe : data.probes()) {
                if (probe.markAt(position).filter(mark -> mark == best.get()).isPresent()) {
                    achieved.add(DeskText.sourceName(probe));
                }
            }
            lines.add(Component.translatable("tooltip.principiamagica.scribes_desk.achieved_by",
                    achieved.stream().map(Component::getString).distinct().collect(Collectors.joining(", "))));
        } else {
            lines.add(Component.translatable("tooltip.principiamagica.scribes_desk.no_probe_for_gap"));
        }
        lines.add(Component.translatable("tooltip.principiamagica.scribes_desk.hint", this.neighbourhood(position)));
        return lines;
    }

    /**
     * The known links around a position, two each side: the principle name where it is revealed, "?" where it is not. The ends of the
     * seshta are marked as "(start)" and "(end)".
     */
    private String neighbourhood(int position) {
        DeskView view = this.menu.view();
        int length = view.length();
        List<String> parts = new ArrayList<>();
        for (int other = Math.max(0, position - 2); other <= Math.min(length - 1, position + 2); other++) {
            Optional<Holder<Principle>> known = other == position ? Optional.empty() : view.revealed().get(other);
            parts.add(known.map(holder -> PrincipleRenderer.displayName(holder).getString()).orElse("?"));
        }
        String text = String.join(" · ", parts);
        if (position - 2 < 0) {
            text = Component.translatable("gui.principiamagica.scribes_desk.edge_start").getString() + " " + text;
        }
        if (position + 2 >= length) {
            text = text + " " + Component.translatable("gui.principiamagica.scribes_desk.edge_end").getString();
        }
        return text;
    }
}
