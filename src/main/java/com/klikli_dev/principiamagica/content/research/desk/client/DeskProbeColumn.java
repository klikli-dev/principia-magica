// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusData;
import com.klikli_dev.principiamagica.content.research.seshta.Mark;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout.Rect;
import com.mojang.datafixers.util.Either;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * The probe column of the Scribe's Desk, on the left of the lower area: the legend of the marks on its header line, and below it the probes of
 * the selected gap, newest first. A row is the source (the item, or the chain of a libation), the glyph of the probe's mark and the mark's word.
 * The rows scroll down. The row under the mouse is highlighted and has a tooltip, and so does each legend glyph.
 */
final class DeskProbeColumn {

    /**
     * The x of the mark glyph and of the mark's word in a probe row, relative to the probe list's left edge.
     */
    private static final int PROBE_MARK_X = 18;
    private static final int PROBE_WORD_X = 31;

    private final Font font;
    private final DeskState state;
    private final DeskScrollArea scroll = new DeskScrollArea(ScribesDeskLayout.PROBE_AREA, false, ScribesDeskLayout.ROW_PITCH,
            ScribesDeskLayout.verticalBar(ScribesDeskLayout.PROBE_AREA));

    DeskProbeColumn(Font font, DeskState state) {
        this.font = font;
        this.state = state;
    }

    DeskScrollArea scroll() {
        return this.scroll;
    }

    /**
     * Sets the length of the probe list for this frame, so that hit tests and drawing agree.
     */
    void updateLength(SeshtaPapyrusData data) {
        this.scroll.length(this.shown(data).size() * ScribesDeskLayout.ROW_PITCH);
    }

    /**
     * Draws the probe column: the legend, the header, then one row per probe, newest first. The column is only drawn with an open seshta, so
     * the legend hides with the rest once the seshta is solved.
     */
    void draw(GuiGraphicsExtractor graphics, DeskPointer pointer, SeshtaPapyrusData data) {
        this.drawLegend(graphics, pointer);
        DeskDrawing.header(graphics, this.font, ScribesDeskLayout.HEADER_PROBES, Component.translatable("gui.principiamagica.scribes_desk.probes"));

        List<SeshtaPapyrusData.Probe> probes = this.shown(data);
        if (probes.isEmpty()) {
            String key = this.state.selectedGap() < 0 ? "gui.principiamagica.scribes_desk.select_gap_probes" : "gui.principiamagica.scribes_desk.no_probes";
            DeskDrawing.hint(graphics, this.font, Component.translatable(key), ScribesDeskLayout.PROBE_COLUMN);
            return;
        }

        if (this.state.takeProbeFollow()) {
            this.scroll.scrollToStart();
        }
        Rect area = this.scroll.area();
        int hovered = this.rowAt(pointer, probes.size());

        this.scroll.clip(graphics);
        for (int index = 0; index < probes.size(); index++) {
            SeshtaPapyrusData.Probe probe = probes.get(index);
            int y = area.y() + this.scroll.itemPosition(index);
            if (index == hovered) {
                Rect row = ScribesDeskLayout.probeRow(y);
                graphics.fill(row.x(), row.y(), row.right(), row.bottom(), GuiStyles.ROW_HIGHLIGHT);
            }
            this.drawSource(graphics, probe, area.x() + 1, y);
            DeskSprites.mark(probe.mark()).extractRenderState(graphics, area.x() + PROBE_MARK_X, y + 3, ScribesDeskLayout.GLYPH_SIZE,
                    ScribesDeskLayout.GLYPH_SIZE);
            graphics.text(this.font, DeskText.markLabel(probe.mark()), area.x() + PROBE_WORD_X, y + 4, GuiStyles.TEXT_PRIMARY, false);
        }
        this.scroll.unclip(graphics);
        this.scroll.drawBar(graphics, pointer.x(), pointer.y());

        if (hovered >= 0) {
            graphics.setTooltipForNextFrame(this.font, this.probeTooltip(probes.get(hovered)), Optional.empty(), pointer.mouseX(), pointer.mouseY());
        }
    }

    /**
     * Draws the glyph of each mark with its tooltip. The glyphs are right aligned on the header line.
     */
    private void drawLegend(GuiGraphicsExtractor graphics, DeskPointer pointer) {
        int x = ScribesDeskLayout.LEGEND.x();
        int y = ScribesDeskLayout.LEGEND.y();
        for (Mark mark : Mark.values()) {
            DeskSprites.mark(mark).extractRenderState(graphics, x, y, ScribesDeskLayout.GLYPH_SIZE, ScribesDeskLayout.GLYPH_SIZE);
            if (pointer.over(new Rect(x, y, ScribesDeskLayout.GLYPH_SIZE, ScribesDeskLayout.GLYPH_SIZE))) {
                graphics.setTooltipForNextFrame(this.font,
                        List.of(DeskText.markTooltip(mark), Component.translatable("tooltip.principiamagica.scribes_desk.mark_shared")),
                        Optional.empty(), pointer.mouseX(), pointer.mouseY());
            }
            x += ScribesDeskLayout.LEGEND_STEP;
        }
    }

    /**
     * @return the probes the list shows: the probes made on the selected gap, newest first. Without a selected gap, none.
     */
    private List<SeshtaPapyrusData.Probe> shown(SeshtaPapyrusData data) {
        return this.state.selectedGap() < 0 ? List.of() : data.probesAt(this.state.selectedGap());
    }

    /**
     * @return the index in the shown probes of the row under the pointer, -1 if the pointer is not on a row.
     */
    private int rowAt(DeskPointer pointer, int count) {
        if (!this.scroll.contains(pointer.x(), pointer.y())) {
            return -1;
        }
        int index = this.scroll.indexAt(pointer.x(), pointer.y());
        return index >= 0 && index < count ? index : -1;
    }

    /**
     * Draws the source of a probe row in the 12 pixel icon slot: the item, or the first principle of the chain of a poured libation. Both
     * fill the same slot at the same position. A longer chain is listed in the probe's tooltip, not drawn, since a "+N" would collide with
     * the mark glyph that follows the slot.
     */
    private void drawSource(GuiGraphicsExtractor graphics, SeshtaPapyrusData.Probe probe, int x, int y) {
        int size = ScribesDeskLayout.PROBE_ICON;
        int left = x + 2;
        int top = y + (ScribesDeskLayout.ROW_PITCH - size) / 2;
        Either<Identifier, Chain> source = probe.source();
        if (source.left().isPresent()) {
            BuiltInRegistries.ITEM.getOptional(source.left().get()).ifPresent(item -> DeskDrawing.itemSmall(graphics, new ItemStack(item), left, top, size));
        } else {
            List<Link> links = source.right().orElse(Chain.EMPTY).links();
            if (!links.isEmpty()) {
                DeskDrawing.principleSmall(graphics, links.getFirst().principle(), left, top, size);
            }
        }
    }

    /**
     * The tooltip of a probe row, three lines. The first names the principles of the probe's source, in the chain's colours and order, as
     * "Principles:", or as "Principle:" for a single one. The second says what the mark means for them, in the singular for a single one.
     * The third, in grey, says that marks never say where a chain fits.
     */
    private List<Component> probeTooltip(SeshtaPapyrusData.Probe probe) {
        Chain principles = this.probePrinciples(probe);
        boolean single = principles.links().stream().map(Link::principle).distinct().count() == 1;
        Component heading = Component.translatable(single ? "tooltip.principiamagica.scribes_desk.probe.principle"
                : "tooltip.principiamagica.scribes_desk.probe.principles", principles.text());
        Component mark = Component.translatable("tooltip.principiamagica.scribes_desk.probe_mark." + probe.mark().getSerializedName() + (single ? ".one" : ".many"));
        return List.of(heading, mark, Component.translatable("tooltip.principiamagica.scribes_desk.probe.papyrus").withStyle(ChatFormatting.GRAY));
    }

    /**
     * The principles of a probe's source, as a chain. An item's principles are its offering chain, which the player knows once the item is
     * probed. A poured libation's are its chain.
     */
    private Chain probePrinciples(SeshtaPapyrusData.Probe probe) {
        if (probe.source().right().isPresent()) {
            return probe.source().right().get();
        }
        return BuiltInRegistries.ITEM.getOptional(probe.source().left().orElseThrow())
                .flatMap(Offerings::get)
                .map(offering -> offering.chain())
                .orElse(Chain.EMPTY);
    }
}
