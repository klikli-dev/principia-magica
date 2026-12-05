// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.client;

import com.klikli_dev.principiamagica.client.hud.InfoRow;
import com.klikli_dev.principiamagica.content.KeyCombo;
import com.klikli_dev.principiamagica.content.Plurals;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.ImprintTabletItem;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;

import java.util.ArrayList;
import java.util.List;

/**
 * Crosshair HUD while an imprint tablet is held: shows the clipboard, and what a crouch-right-click does. Over one of the
 * player's own golems this is copy, or paste if the clipboard holds a workplace. Hidden with F1 and while a screen is open.
 */
public class ImprintTabletHud {

    private static final int NEUTRAL_COLOR = InfoRow.NEUTRAL_COLOR;

    /**
     * @return the rows of the imprint tablet panel: the clipboard, then the hints. Empty if no tablet is held.
     */
    public static List<InfoRow> rows(Minecraft minecraft) {
        Player player = minecraft.player;
        if (player == null || minecraft.level == null) {
            return List.of();
        }

        ItemStack tablet = heldTablet(player);
        if (tablet == null) {
            return List.of();
        }

        Workplace clipboard = tablet.get(DataComponentRegistry.IMPRINT_CLIPBOARD.get());
        Component clipboardText = clipboard == null
                ? Component.translatable("hud.principiamagica.imprint_tablet.clipboard_empty")
                : Component.translatable("hud.principiamagica.imprint_tablet.clipboard", Plurals.of(Plurals.FOOTPRINTS, clipboard.footprints().size()), Plurals.of(Plurals.CONTAINER_LINKS, clipboard.links().size()));

        List<InfoRow> rows = new ArrayList<>();
        rows.add(InfoRow.colored(clipboardText, NEUTRAL_COLOR));
        for (Component hint : hints(minecraft, player, clipboard != null)) {
            rows.add(InfoRow.plain(hint));
        }
        return rows;
    }

    private static List<Component> hints(Minecraft minecraft, Player player, boolean hasClipboard) {
        List<Component> hints = new ArrayList<>();
        if (minecraft.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof GolemEntity golem
                && player.getUUID().equals(golem.getOwnerUUID())) {
            hints.add(Component.translatable(hasClipboard
                    ? "hud.principiamagica.imprint_tablet.hint.paste"
                    : "hud.principiamagica.imprint_tablet.hint.copy", KeyCombo.RIGHT_CLICK.component()));
        }
        if (hasClipboard) {
            hints.add(Component.translatable("hud.principiamagica.imprint_tablet.hint.clear", KeyCombo.CROUCH_RIGHT_CLICK.component()));
        }
        return hints;
    }

    /**
     * @return the imprint tablet the player holds in either hand, if any
     */
    private static ItemStack heldTablet(Player player) {
        if (player.getMainHandItem().getItem() instanceof ImprintTabletItem) {
            return player.getMainHandItem();
        }
        if (player.getOffhandItem().getItem() instanceof ImprintTabletItem) {
            return player.getOffhandItem();
        }
        return null;
    }
}
