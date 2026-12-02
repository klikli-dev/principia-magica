// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.hud;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.client.ImprintTabletHud;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.StylusHud;
import com.klikli_dev.principiamagica.content.libation.client.LibationHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * The one crosshair overlay of the mod. It stacks the panels of the held tools and the block panel from one anchor under the crosshair,
 * so no two panels draw over each other. The block panel sits at the anchor, the tool panels stack above it, in the order of
 * {@link #panels}.
 */
public class CrosshairHud {

    private static final int OFFSET_X = 10;
    private static final int OFFSET_Y = 6;
    private static final int GAP = 3;

    public void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(PrincipiaMagica.loc("crosshair_hud"), this::render);
    }

    private void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.options.hideGui || minecraft.screen != null) {
            return;
        }

        int x = minecraft.getWindow().getGuiScaledWidth() / 2 + OFFSET_X;
        int anchorY = minecraft.getWindow().getGuiScaledHeight() / 2 + OFFSET_Y;

        List<InfoRow> block = LibationHud.rows(minecraft, deltaTracker);
        List<List<InfoRow>> tools = panels(minecraft);
        if (block.isEmpty()) {
            // Alone, the tool panels start at the anchor and stack downwards
            int top = anchorY;
            for (List<InfoRow> panel : tools) {
                if (!panel.isEmpty()) {
                    InfoPanel.draw(graphics, minecraft.font, panel, x, top);
                    top += InfoPanel.height(panel) + GAP;
                }
            }
            return;
        }

        InfoPanel.draw(graphics, minecraft.font, block, x, anchorY);
        // With the block panel, the tool panels stack upwards from it, the first one nearest to it
        int bottom = anchorY - GAP;
        for (List<InfoRow> panel : tools) {
            if (!panel.isEmpty()) {
                int top = bottom - InfoPanel.height(panel);
                InfoPanel.draw(graphics, minecraft.font, panel, x, top);
                bottom = top - GAP;
            }
        }
    }

    /**
     * @return the tool panels above the block panel, nearest first: the stylus, then the imprint tablet.
     */
    private static List<List<InfoRow>> panels(Minecraft minecraft) {
        List<List<InfoRow>> panels = new ArrayList<>();
        panels.add(StylusHud.rows(minecraft));
        panels.add(ImprintTabletHud.rows(minecraft));
        return panels;
    }
}
