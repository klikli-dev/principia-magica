// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;

/**
 * Active only while the local player holds a Casting Stylus in either hand and no screen is open.
 */
public final class StylusKeyConflictContext implements IKeyConflictContext {

    public static final StylusKeyConflictContext INSTANCE = new StylusKeyConflictContext();

    private StylusKeyConflictContext() {
    }

    @Override
    public boolean isActive() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        return minecraft.screen == null && player != null && CastingStylusData.heldStylus(player) != null;
    }

    @Override
    public boolean conflicts(IKeyConflictContext other) {
        return other == this;
    }
}
