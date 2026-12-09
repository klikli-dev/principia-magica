// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.readings.client.ClientReadings;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusData;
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
 * The readings column of the Scribe's Desk, on the right of the lower area: the unspent readings the player knows that fit the seshta
 * somewhere. Readings that fit at the selected gap come first, are drawn normal and are clickable: a click reads one into the selected gap
 * and spends it. Readings that fit only elsewhere are dimmed and not clickable, their tooltip names the gaps they fit at. Hovering a
 * clickable reading hints the open gaps it would fill.
 */
final class DeskReadingsColumn {

    /**
     * The dim over a reading that fits only elsewhere: a translucent shade over its row and icons, so it reads as unusable at the selected
     * gap without a sprite of its own.
     */
    private static final int DIMMED = 0x80000000;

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
     * The positions of the open gaps that the hovered reading would fill, empty if no reading is hovered, or the hovered reading fits only
     * elsewhere and a click would fill nothing.
     */
    Set<Integer> hintGaps(DeskPointer pointer) {
        int index = this.hoveredIndex(pointer);
        if (index < 0) {
            return Set.of();
        }
        return Set.copyOf(this.readings().get(index).filledBy(this.state.selectedGap()));
    }

    /**
     * Draws the readings column: the header, then the readings. The hovered reading is drawn with its hover look.
     */
    void draw(GuiGraphicsExtractor graphics, DeskPointer pointer, SeshtaPapyrusData data) {
        Rect header = ScribesDeskLayout.HEADER_READINGS;
        DeskDrawing.header(graphics, this.font, header, Component.translatable("gui.principiamagica.scribes_desk.readings"));
        if (pointer.over(header)) {
            graphics.setTooltipForNextFrame(this.font, List.of(Component.translatable("tooltip.principiamagica.scribes_desk.readings")),
                    Optional.empty(), pointer.mouseX(), pointer.mouseY());
        }

        List<DeskView.Fitting> readings = this.readings();
        if (readings.isEmpty()) {
            DeskDrawing.hint(graphics, this.font, Component.translatable("gui.principiamagica.scribes_desk.readings_empty"), ScribesDeskLayout.READINGS_COLUMN);
            return;
        }
        Rect area = this.scroll.area();

        int hovered = this.hoveredIndex(pointer);
        this.scroll.clip(graphics);
        for (int index = 0; index < readings.size(); index++) {
            DeskView.Fitting fitting = readings.get(index);
            boolean usable = fitting.fillsAt(this.state.selectedGap());
            Chain chain = fitting.chain();
            int x = area.x();
            int y = area.y() + this.scroll.itemPosition(index);
            (usable && index == hovered ? DeskSprites.READINGS_ROW_HOVER : DeskSprites.READINGS_ROW_FIT).extractRenderState(graphics, x, y,
                    ScribesDeskLayout.READING_ROW_WIDTH, ScribesDeskLayout.READING_ROW_HEIGHT);
            List<Link> links = chain.links();
            int shown = Math.min(links.size(), ScribesDeskLayout.READING_ICON_MAX);
            for (int icon = 0; icon < shown; icon++) {
                DeskDrawing.principleSmall(graphics, links.get(icon).principle(),
                        x + ScribesDeskLayout.READING_ICON_LEFT + icon * ScribesDeskLayout.READING_ICON_STEP,
                        y + ScribesDeskLayout.READING_ICON_TOP, ScribesDeskLayout.READING_ICON);
            }
            if (links.size() > shown) {
                graphics.text(this.font, "+", x + ScribesDeskLayout.READING_ICON_LEFT + shown * ScribesDeskLayout.READING_ICON_STEP,
                        y + 3, usable ? GuiStyles.TEXT_SECONDARY : GuiStyles.TEXT_DISABLED, false);
            }
            if (!usable) {
                graphics.fill(x, y, x + ScribesDeskLayout.READING_ROW_WIDTH, y + ScribesDeskLayout.READING_ROW_HEIGHT, DIMMED);
            }
            if (index == hovered) {
                graphics.setTooltipForNextFrame(this.font, this.readingTooltip(fitting, data), Optional.empty(), pointer.mouseX(), pointer.mouseY());
            }
        }
        this.scroll.unclip(graphics);
        this.scroll.drawBar(graphics, pointer.x(), pointer.y());
    }

    /**
     * A click on a reading that fits at the selected gap reads it into that gap, on the server. The click must be on the row itself, not in
     * the gap between two rows. A dimmed reading, one that fits only elsewhere, takes the click and does nothing: it is not usable until
     * one of its gaps is selected.
     *
     * @return true if the click reads a reading or lands on a dimmed one, false if it does not, so the click goes on.
     */
    boolean click(double x, double y) {
        if (!this.scroll.contains(x, y) || x >= ScribesDeskLayout.READINGS_AREA.x() + ScribesDeskLayout.READING_ROW_WIDTH || !this.onReadingRow(y)) {
            return false;
        }
        List<DeskView.Fitting> readings = this.readings();
        int index = this.scroll.indexAt(x, y);
        if (index >= 0 && index < readings.size()) {
            DeskView.Fitting fitting = readings.get(index);
            if (fitting.fillsAt(this.state.selectedGap())) {
                Networking.sendToServer(MessageScribesDeskAction.read(fitting.chain(), this.state.selectedGap()));
            }
            return true;
        }
        return false;
    }

    /**
     * The index of the reading under the pointer, -1 if the pointer is not on a reading row. The row hover and the gap hint both use it, so
     * they always agree.
     */
    private int hoveredIndex(DeskPointer pointer) {
        if (!this.scroll.contains(pointer.x(), pointer.y()) || !this.onReadingRow(pointer.y())) {
            return -1;
        }
        int index = this.scroll.indexAt(pointer.x(), pointer.y());
        return index >= 0 && index < this.readings().size() ? index : -1;
    }

    /**
     * @return true if the screen y lies on a reading row, not in the gap between two rows. Only valid inside the readings area.
     */
    private boolean onReadingRow(double y) {
        int along = (int) (y - this.scroll.area().y()) + this.scroll.offset();
        return along % ScribesDeskLayout.ROW_PITCH < ScribesDeskLayout.READING_ROW_HEIGHT;
    }

    /**
     * The readings that fit the seshta now, as the server listed them, with the ones that fit at the selected gap first: a click can only
     * use those, so they lead the list. The sort is stable, so the server's order is kept within each group. A spent reading is never
     * listed, and a reading is spent by the papyrus that used it, once, for every papyrus.
     */
    private List<DeskView.Fitting> readings() {
        int selected = this.state.selectedGap();
        List<DeskView.Fitting> readings = new ArrayList<>(this.menu.view().fitting());
        readings.sort((a, b) -> Boolean.compare(b.fillsAt(selected), a.fillsAt(selected)));
        return readings;
    }

    /**
     * The item names of a reading's sources, for the readings tooltip, then what a click does with it: the gaps it fills at the selected
     * gap, or, for a reading that fits only elsewhere, the gaps it fits at instead.
     */
    private List<Component> readingTooltip(DeskView.Fitting fitting, SeshtaPapyrusData data) {
        List<Component> lines = new ArrayList<>(ClientReadings.sourcesOf(fitting.chain()));
        if (lines.isEmpty()) {
            lines.add(fitting.chain().text());
        }
        List<Integer> filled = fitting.filledBy(this.state.selectedGap());
        if (!filled.isEmpty()) {
            // A click fills one place only: the place covering the selected gap.
            List<Integer> numbers = filled.stream()
                    .map(position -> data.gaps().indexOf(data.gap(position).orElseThrow()) + 1).toList();
            lines.add(Component.translatable(numbers.size() == 1 ? "tooltip.principiamagica.scribes_desk.fills_one"
                    : "tooltip.principiamagica.scribes_desk.fills_many", joinNumbers(numbers)));
        } else {
            List<Integer> numbers = fitting.placements().stream()
                    .flatMap(List::stream)
                    .distinct()
                    .sorted()
                    .map(position -> data.gaps().indexOf(data.gap(position).orElseThrow()) + 1).toList();
            lines.add(Component.translatable("tooltip.principiamagica.scribes_desk.fits_elsewhere", joinNumbers(numbers)));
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
