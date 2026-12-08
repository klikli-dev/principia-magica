// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.lexicon.client.ClientLexicon;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteData;
import com.klikli_dev.principiamagica.content.research.desk.DeskView;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout.Rect;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskMenu;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageScribesDeskAction;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The readings column of the Scribe's Desk, on the right of the lower area: the readings the player knows that fit the decree now, fitting
 * ones first and highlighted. Hovering one outlines the open gaps it would fill, and a click reads it into the selected gap.
 */
final class DeskReadingsColumn {

    private final Font font;
    private final ScribesDeskMenu menu;
    private final DeskState state;
    private final DeskScrollArea scroll = new DeskScrollArea(ScribesDeskLayout.READINGS_AREA, false, ScribesDeskLayout.ROW_PITCH,
            ScribesDeskLayout.verticalBar(ScribesDeskLayout.READINGS_AREA));

    DeskReadingsColumn(Font font, ScribesDeskMenu menu, DeskState state) {
        this.font = font;
        this.menu = menu;
        this.state = state;
    }

    DeskScrollArea scroll() {
        return this.scroll;
    }

    /**
     * Sets the length of the readings list for this frame, so that hit tests and drawing agree.
     */
    void updateLength() {
        this.scroll.length(this.readings().size() * ScribesDeskLayout.ROW_PITCH);
    }

    /**
     * The positions of the open gaps that the hovered reading would fill, empty if no reading is hovered or it does not fit.
     */
    Set<Integer> hintGaps(DeskPointer pointer) {
        if (!this.scroll.contains(pointer.x(), pointer.y()) || !this.onReadingRow(pointer.y())) {
            return Set.of();
        }
        int index = this.scroll.indexAt(pointer.x(), pointer.y());
        List<Chain> readings = this.readings();
        if (index < 0 || index >= readings.size()) {
            return Set.of();
        }
        return this.menu.view().fittingOf(readings.get(index)).map(fit -> Set.copyOf(fit.filledBy(this.state.selectedGap()))).orElse(Set.of());
    }

    /**
     * Draws the readings column: the header, then the readings, fitting ones first and highlighted.
     */
    void draw(GuiGraphicsExtractor graphics, DeskPointer pointer, DecreeNoteData data) {
        Rect header = ScribesDeskLayout.HEADER_READINGS;
        DeskDrawing.header(graphics, this.font, header, Component.translatable("gui.principiamagica.scribes_desk.readings"));
        if (pointer.over(header)) {
            graphics.setTooltipForNextFrame(this.font, List.of(Component.translatable("tooltip.principiamagica.scribes_desk.readings")),
                    Optional.empty(), pointer.mouseX(), pointer.mouseY());
        }

        List<Chain> readings = this.readings();
        if (readings.isEmpty()) {
            DeskDrawing.hint(graphics, this.font, Component.translatable("gui.principiamagica.scribes_desk.readings_empty"), ScribesDeskLayout.READINGS_COLUMN);
            return;
        }
        Rect area = this.scroll.area();
        DeskView view = this.menu.view();

        this.scroll.clip(graphics);
        for (int index = 0; index < readings.size(); index++) {
            Chain chain = readings.get(index);
            int x = area.x();
            int y = area.y() + this.scroll.itemPosition(index);
            boolean fits = view.fittingOf(chain).isPresent();
            (fits ? DeskSprites.READINGS_ROW_FIT : DeskSprites.READINGS_ROW).extractRenderState(graphics, x, y, ScribesDeskLayout.READING_ROW_WIDTH,
                    ScribesDeskLayout.READING_ROW_HEIGHT);
            List<Link> links = chain.links();
            int shown = Math.min(links.size(), ScribesDeskLayout.READING_ICON_MAX);
            for (int icon = 0; icon < shown; icon++) {
                DeskDrawing.principleSmall(graphics, links.get(icon).principle(),
                        x + ScribesDeskLayout.READING_ICON_LEFT + icon * ScribesDeskLayout.READING_ICON_STEP,
                        y + ScribesDeskLayout.READING_ICON_TOP, ScribesDeskLayout.READING_ICON);
            }
            if (links.size() > shown) {
                graphics.text(this.font, "+", x + ScribesDeskLayout.READING_ICON_LEFT + shown * ScribesDeskLayout.READING_ICON_STEP,
                        y + 3, GuiStyles.TEXT_SECONDARY, false);
            }
            if (this.scroll.contains(pointer.x(), pointer.y())
                    && pointer.over(new Rect(x, y, ScribesDeskLayout.READING_ROW_WIDTH, ScribesDeskLayout.READING_ROW_HEIGHT))) {
                graphics.setTooltipForNextFrame(this.font, this.readingTooltip(chain, view, data), Optional.empty(), pointer.mouseX(), pointer.mouseY());
            }
        }
        this.scroll.unclip(graphics);
        this.scroll.drawBar(graphics, pointer.x(), pointer.y());
    }

    /**
     * A click on a fitting reading reads it into the selected gap, on the server. The click must be on the row itself, not in the gap between
     * two rows, and the reading must fit the decree now.
     *
     * @return true if the click reads a reading, false if it does not, so the click goes on.
     */
    boolean click(double x, double y) {
        if (!this.scroll.contains(x, y) || x >= ScribesDeskLayout.READINGS_AREA.x() + ScribesDeskLayout.READING_ROW_WIDTH || !this.onReadingRow(y)) {
            return false;
        }
        List<Chain> readings = this.readings();
        int index = this.scroll.indexAt(x, y);
        if (index >= 0 && index < readings.size() && this.menu.view().fittingOf(readings.get(index)).isPresent()) {
            Networking.sendToServer(MessageScribesDeskAction.read(readings.get(index), this.state.selectedGap()));
            return true;
        }
        return false;
    }

    /**
     * @return true if the screen y lies on a reading row, not in the gap between two rows. Only valid inside the readings area.
     */
    private boolean onReadingRow(double y) {
        int along = (int) (y - this.scroll.area().y()) + this.scroll.offset();
        return along % ScribesDeskLayout.ROW_PITCH < ScribesDeskLayout.READING_ROW_HEIGHT;
    }

    /**
     * The readings that fit the decree now, in the order the server listed them. A reading that does not fit cannot fit this decree later
     * either, so the list only shows the fitting ones: a used reading leaves it once its gaps are filled. The readings stay in the Lexicon.
     */
    private List<Chain> readings() {
        List<Chain> readings = new ArrayList<>();
        for (DeskView.Fitting fitting : this.menu.view().fitting()) {
            readings.add(fitting.chain());
        }
        return readings;
    }

    /**
     * The item names of a chain's sources, for the readings tooltip, then what the reading fills.
     */
    private List<Component> readingTooltip(Chain chain, DeskView view, DecreeNoteData data) {
        List<Component> lines = new ArrayList<>(ClientLexicon.sourcesOf(chain));
        if (lines.isEmpty()) {
            lines.add(chain.text());
        }
        // Only fitting readings are listed, so each one fills at least one open gap.
        Optional<DeskView.Fitting> fitting = view.fittingOf(chain);
        if (fitting.isPresent()) {
            // A click fills one place only: the place covering the selected gap, or else the leftmost one.
            List<Integer> numbers = fitting.get().filledBy(this.state.selectedGap()).stream()
                    .map(position -> data.gaps().indexOf(data.gap(position).orElseThrow()) + 1).toList();
            lines.add(Component.translatable(numbers.size() == 1 ? "tooltip.principiamagica.scribes_desk.fills_one"
                    : "tooltip.principiamagica.scribes_desk.fills_many", joinNumbers(numbers)));
        }
        return lines;
    }

    private static Component joinNumbers(List<Integer> numbers) {
        StringBuilder builder = new StringBuilder();
        for (int index = 0; index < numbers.size(); index++) {
            if (index > 0) {
                builder.append(index == numbers.size() - 1 ? " and " : ", ");
            }
            builder.append(numbers.get(index));
        }
        return Component.literal(builder.toString());
    }
}
