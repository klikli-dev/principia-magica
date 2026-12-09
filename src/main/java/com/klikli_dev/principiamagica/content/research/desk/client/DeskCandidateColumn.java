// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk.client;

import com.klikli_dev.principiamagica.client.principle.PrincipleRenderer;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.seshta.Seshta;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusData;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout.Rect;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageScribesDeskAction;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The candidate column of the Scribe's Desk, in the middle of the lower area: the grid of the principles the seshta's tier allows, for the
 * selected gap. A click on a candidate rules it out, or restores it. Ruled out candidates are crossed.
 */
final class DeskCandidateColumn {

    private final Font font;
    private final DeskState state;
    private final DeskScrollArea scroll = new DeskScrollArea(ScribesDeskLayout.CANDIDATE_AREA, false, ScribesDeskLayout.ROW_PITCH,
            ScribesDeskLayout.verticalBar(ScribesDeskLayout.CANDIDATE_AREA));

    DeskCandidateColumn(Font font, DeskState state) {
        this.font = font;
        this.state = state;
    }

    DeskScrollArea scroll() {
        return this.scroll;
    }

    /**
     * Sets the length of the candidate grid for this frame, so that hit tests and drawing agree.
     */
    void updateLength(Seshta seshta) {
        int columns = ScribesDeskLayout.CANDIDATE_COLUMNS;
        this.scroll.length(((eligible(seshta.tier()).size() + columns - 1) / columns) * ScribesDeskLayout.ROW_PITCH);
    }

    /**
     * Starts the grid at its first row, for when the selection moves to another gap.
     */
    void scrollToStart() {
        this.scroll.scrollToStart();
    }

    /**
     * Draws the candidate column: the header with the selected gap, then the grid of eligible principles. With every gap filled, the column
     * says so, wrapped inside its width.
     */
    void draw(GuiGraphicsExtractor graphics, DeskPointer pointer, SeshtaPapyrusData data, Seshta seshta) {
        if (this.state.selectedGap() < 0) {
            // With open gaps, the column asks for one. With none left, it says the seshta is complete.
            String key = data.unfilledPositions().isEmpty() ? "gui.principiamagica.scribes_desk.all_filled" : "gui.principiamagica.scribes_desk.select_gap";
            DeskDrawing.hint(graphics, this.font, Component.translatable(key), ScribesDeskLayout.CANDIDATE_COLUMN);
            return;
        }
        SeshtaPapyrusData.Gap gap = data.gap(this.state.selectedGap()).orElseThrow();
        Rect header = ScribesDeskLayout.HEADER_CANDIDATES;
        DeskDrawing.header(graphics, this.font, header, Component.translatable("gui.principiamagica.scribes_desk.candidates"));

        if (pointer.over(header)) {
            graphics.setTooltipForNextFrame(this.font, List.of(Component.translatable("tooltip.principiamagica.scribes_desk.candidates")),
                    Optional.empty(), pointer.mouseX(), pointer.mouseY());
        }

        List<Holder.Reference<Principle>> candidates = eligible(seshta.tier());
        Rect area = this.scroll.area();
        this.scroll.clip(graphics);
        for (int index = 0; index < candidates.size(); index++) {
            Holder.Reference<Principle> candidate = candidates.get(index);
            int x = area.x() + (index % ScribesDeskLayout.CANDIDATE_COLUMNS) * ScribesDeskLayout.CANDIDATE_STEP_X;
            int y = area.y() + this.scroll.itemPosition(index / ScribesDeskLayout.CANDIDATE_COLUMNS);
            PrincipleRenderer.renderIcon(graphics, candidate, x, y);
            boolean ruledOut = isRuledOut(gap, candidate);
            if (ruledOut) {
                DeskSprites.RULED_OUT.extractRenderState(graphics, x, y, 16, 16);
            }
            if (this.scroll.contains(pointer.x(), pointer.y()) && pointer.over(new Rect(x, y, 16, 16))) {
                Component name = PrincipleRenderer.displayName(candidate);
                Component tooltip = ruledOut
                        ? Component.translatable("tooltip.principiamagica.scribes_desk.restore", name)
                        : Component.translatable("tooltip.principiamagica.scribes_desk.rule_out", name);
                graphics.setTooltipForNextFrame(this.font, List.of(tooltip), Optional.empty(), pointer.mouseX(), pointer.mouseY());
            }
        }
        this.scroll.unclip(graphics);
        this.scroll.drawBar(graphics, pointer.x(), pointer.y());
    }

    /**
     * A click on a candidate cell of the selected gap rules that candidate out, or restores it, on the server.
     *
     * @return true if the click is on a candidate cell, false if it is not, so the click goes on to the other columns.
     */
    boolean click(double x, double y, SeshtaPapyrusData data, Seshta seshta) {
        int gapPosition = this.state.selectedGap();
        if (gapPosition < 0 || !this.scroll.contains(x, y)) {
            return false;
        }
        int columns = ScribesDeskLayout.CANDIDATE_COLUMNS;
        Rect area = this.scroll.area();
        int row = this.scroll.indexAt(x, y);
        int column = (int) (x - area.x()) / ScribesDeskLayout.CANDIDATE_STEP_X;
        int inCell = (int) (x - area.x()) % ScribesDeskLayout.CANDIDATE_STEP_X;
        int index = row * columns + column;
        List<Holder.Reference<Principle>> candidates = eligible(seshta.tier());
        if (row >= 0 && column < columns && inCell < ScribesDeskLayout.CANDIDATE_CELL && index < candidates.size()) {
            SeshtaPapyrusData.Gap gap = data.gap(gapPosition).orElseThrow();
            Identifier id = candidates.get(index).unwrapKey().orElseThrow().identifier();
            Networking.sendToServer(MessageScribesDeskAction.candidate(gapPosition, id, !isRuledOut(gap, candidates.get(index))));
            return true;
        }
        return false;
    }

    private static List<Holder.Reference<Principle>> eligible(Seshta.Tier tier) {
        List<Holder.Reference<Principle>> eligible = new ArrayList<>();
        PrincipiaMagicaRegistries.PRINCIPLE.listElements()
                .filter(holder -> Seshta.isEligible(tier, holder))
                .forEach(eligible::add);
        return eligible;
    }

    private static boolean isRuledOut(SeshtaPapyrusData.Gap gap, Holder<Principle> principle) {
        Optional<Identifier> id = principle.unwrapKey().map(key -> key.identifier());
        return id.isPresent() && gap.crossedOut().contains(id.get());
    }
}
