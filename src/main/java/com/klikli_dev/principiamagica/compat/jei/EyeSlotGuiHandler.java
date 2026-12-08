// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.content.sight.client.EyeScreenMode;
import com.klikli_dev.principiamagica.content.sight.client.EyeSlotPlacement;
import mezz.jei.api.gui.handlers.IGlobalGuiHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;

import java.util.Collection;
import java.util.List;

/**
 * Keeps JEI's item list off the eye slot of the Sight on container screens. The rect is the one the eye is drawn and clicked at.
 * <p>
 * Registered as a global handler, because the eye is shown on every container screen while the Sight lasts, and JEI asks for the extra areas
 * of the screen it is drawn next to.
 */
public class EyeSlotGuiHandler implements IGlobalGuiHandler {

    @Override
    public Collection<Rect2i> getGuiExtraAreas() {
        Screen screen = Minecraft.getInstance().screen;
        if (screen == null || !EyeScreenMode.hasEye(screen)) {
            return List.of();
        }

        EyeSlotPlacement.Place place = EyeSlotPlacement.place((AbstractContainerScreen<?>) screen);
        return List.of(new Rect2i(place.x(), place.y(), EyeSlotPlacement.FRAME_SIZE, EyeSlotPlacement.FRAME_SIZE));
    }
}
