// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import net.minecraft.resources.Identifier;
import snownee.jade.addon.universal.FluidStorageProvider;
import snownee.jade.api.Accessor;
import snownee.jade.api.view.ClientViewGroup;
import snownee.jade.api.view.FluidView;
import snownee.jade.api.view.IClientExtensionProvider;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ViewGroup;

import java.util.List;

/**
 * Jade's generic fluid row of the libation containers, hidden while our own information shows the libation (see {@link JadeCoverage}).
 * <p>
 * Jade sends the fluid rows of the first server extension provider, sorted by ascending priority, that returns a non-null list. The
 * universal provider has priority 9999. This provider comes first at 1000 and sends the same data as the universal provider, so the
 * server is not affected by the config. The client then drops the rows if our information covers them, and otherwise passes them on to
 * the universal provider, so the rows come back when neither the block HUD nor the Jade info is on.
 */
public class HiddenFluidStorage implements IServerExtensionProvider<FluidView.Data>, IClientExtensionProvider<FluidView.Data, FluidView> {

    /**
     * Below the 9999 of Jade's universal fluid storage, so this provider is asked first.
     */
    public static final int PRIORITY = 1000;

    public static final HiddenFluidStorage INSTANCE = new HiddenFluidStorage();

    @Override
    public Identifier getUid() {
        return JadeUids.HIDDEN_FLUID_STORAGE;
    }

    @Override
    public int getDefaultPriority() {
        return PRIORITY;
    }

    @Override
    public boolean shouldRequestData(Accessor<?> accessor) {
        return FluidStorageProvider.Extension.INSTANCE.shouldRequestData(accessor);
    }

    @Override
    public List<ViewGroup<FluidView.Data>> getGroups(Accessor<?> accessor) {
        return FluidStorageProvider.Extension.INSTANCE.getGroups(accessor);
    }

    @Override
    public List<ClientViewGroup<FluidView>> getClientGroups(Accessor<?> accessor, List<ViewGroup<FluidView.Data>> groups) {
        if (JadeCoverage.coversFluid(accessor)) {
            return List.of();
        }
        return FluidStorageProvider.Extension.INSTANCE.getClientGroups(accessor, groups);
    }
}
