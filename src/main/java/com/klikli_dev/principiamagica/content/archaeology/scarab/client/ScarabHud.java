// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scarab.client;

import com.klikli_dev.principiamagica.client.hud.InfoRow;
import com.klikli_dev.principiamagica.content.KeyCombo;
import com.klikli_dev.principiamagica.content.archaeology.scarab.ScarabData;
import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabItem;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Crosshair HUD panel shown while a Seeking Scarab is held.
 */
public final class ScarabHud {

    private static final int GLEAM_BAR_COLOR = 0xFFEEC348;

    private ScarabHud() {
    }

    public static List<InfoRow> rows(Minecraft minecraft) {
        Player player = minecraft.player;
        if (player == null || minecraft.level == null) {
            return List.of();
        }

        ItemStack scarab = SeekingScarabItem.heldScarab(player);
        if (scarab == null) {
            return List.of();
        }

        ScarabData data = SeekingScarabItem.getData(scarab);
        List<InfoRow> rows = new ArrayList<>();
        rows.add(InfoRow.plain(data.target().displayName()).marked(0xFF000000 | data.target().tintColor()));
        rows.add(InfoRow.withBar(
                Component.translatable("hud.principiamagica.seeking_scarab.charges", data.charges(), ScarabData.MAX_CHARGES),
                data.charges() / (float) ScarabData.MAX_CHARGES,
                GLEAM_BAR_COLOR
        ));
        if (data.isEmpty() && !player.getAbilities().instabuild) {
            rows.add(InfoRow.colored(Component.translatable("hud.principiamagica.seeking_scarab.hint.recharge"), InfoRow.PROBLEM_COLOR));
        } else {
            rows.add(InfoRow.colored(
                    Component.translatable("hud.principiamagica.seeking_scarab.hint.release", KeyCombo.RIGHT_CLICK.component()),
                    InfoRow.NEUTRAL_COLOR
            ));
        }
        rows.add(InfoRow.colored(
                Component.translatable("hud.principiamagica.seeking_scarab.hint.cycle", KeyCombo.CROUCH_SCROLL.component()),
                InfoRow.NEUTRAL_COLOR
        ));
        return rows;
    }
}
