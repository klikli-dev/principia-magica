// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import com.klikli_dev.principiamagica.client.hud.InfoRow;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import snownee.jade.api.ITooltip;
import snownee.jade.api.ui.JadeUI;

import java.util.List;

/**
 * Writes {@link InfoRow rows} into a Jade tooltip, the Jade counterpart of {@link com.klikli_dev.principiamagica.client.hud.InfoPanel}.
 * The rows are the same ones the crosshair HUD draws, so the tooltip shows the same content.
 */
public final class JadeRows {

    private JadeRows() {
    }

    public static void add(ITooltip tooltip, List<InfoRow> rows) {
        for (InfoRow row : rows) {
            Component text = colored(row);
            if (row.hasItem()) {
                tooltip.add(JadeUI.smallItem(row.item()));
                tooltip.append(text);
            } else {
                tooltip.add(text);
            }
            if (row.hasBar()) {
                tooltip.add(new BarElement(row.barFraction(), row.barColor()));
            }
        }
    }

    private static Component colored(InfoRow row) {
        if (row.color() == InfoRow.TEXT_COLOR) {
            return row.text();
        }
        MutableComponent text = row.text().copy();
        return text.withColor(row.color() & 0xFFFFFF);
    }
}
