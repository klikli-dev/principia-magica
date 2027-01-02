// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.hud;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.scarab.client.ScarabHud;
import com.klikli_dev.principiamagica.content.golem.client.ImprintTabletHud;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.StylusHud;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.WorldPickHud;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.WorldPickMode;
import com.klikli_dev.principiamagica.content.golem.workshop.client.GolemWorkshopHud;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.client.OrreryPlacementHud;
import com.klikli_dev.principiamagica.content.libation.client.LibationHud;
import com.klikli_dev.principiamagica.content.stylus.client.PassageAnchorHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * The one crosshair overlay of the mod. It stacks the panels of the held tools and the block panel from one anchor under the crosshair,
 * so no two panels draw over each other, and every panel is kept on the screen. The block panel sits at the anchor. With it, the tool
 * panels stack upwards from it, the first one nearest to it. Alone, they stack downwards from the anchor.
 */
public class CrosshairHud {

    private static final int OFFSET_X = 10;
    private static final int OFFSET_Y = 6;
    private static final int GAP = 3;

    /**
     * The widest a panel may be, in GUI pixels: a longer hint wraps at this width, so it reads without a wide line at any GUI scale.
     */
    private static final int MAX_WIDTH = 200;

    public void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(PrincipiaMagica.loc("crosshair_hud"), this::render);
    }

    private void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.options.hideGui || minecraft.screen != null) {
            return;
        }

        Font font = minecraft.font;
        int screenWidth = minecraft.getWindow().getGuiScaledWidth();
        int anchorX = screenWidth / 2 + OFFSET_X;
        int anchorY = minecraft.getWindow().getGuiScaledHeight() / 2 + OFFSET_Y;
        int maxWidth = Math.min(MAX_WIDTH, screenWidth - 2 * InfoPanel.EDGE_MARGIN);

        List<InfoRow> blockRows;
        if (WorldPickMode.isActive()) {
            blockRows = WorldPickHud.rows();
        } else {
            blockRows = new ArrayList<>(LibationHud.rows(minecraft, deltaTracker));
            // A block is a libation block or a golem automation block, never both, so the panels never appear side by side for one block
            if (blockRows.isEmpty()) {
                blockRows.addAll(GolemWorkshopHud.rows(minecraft));
            }
            if (blockRows.isEmpty()) {
                blockRows.addAll(PassageAnchorHud.rows(minecraft));
            }
        }
        InfoPanel.Layout block = InfoPanel.layout(font, blockRows, maxWidth);
        List<InfoPanel.Layout> tools = new ArrayList<>();
        for (List<InfoRow> rows : List.of(StylusHud.rows(minecraft),
                ImprintTabletHud.rows(minecraft), ScarabHud.rows(minecraft),
                OrreryPlacementHud.rows(minecraft))) {
            InfoPanel.Layout tool = InfoPanel.layout(font, rows, maxWidth);
            if (tool.height() > 0) {
                tools.add(tool);
            }
        }

        if (block.height() == 0) {
            // Alone, the tool panels start at the anchor and stack downwards
            int top = anchorY;
            for (InfoPanel.Layout tool : tools) {
                tool.draw(graphics, InfoPanel.clampX(anchorX, tool.width(), screenWidth), top);
                top += tool.height() + GAP;
            }
            return;
        }

        block.draw(graphics, InfoPanel.clampX(anchorX, block.width(), screenWidth), anchorY);
        // With the block panel, the tool panels stack upwards from it, the first one nearest to it
        int bottom = anchorY - GAP;
        for (InfoPanel.Layout tool : tools) {
            int top = bottom - tool.height();
            tool.draw(graphics, InfoPanel.clampX(anchorX, tool.width(), screenWidth), top);
            bottom = top - GAP;
        }
    }
}
