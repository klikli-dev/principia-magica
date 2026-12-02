// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import net.minecraft.resources.Identifier;
import snownee.jade.api.Accessor;
import snownee.jade.api.view.ClientViewGroup;
import snownee.jade.api.view.FluidView;
import snownee.jade.api.view.IClientExtensionProvider;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ViewGroup;

import java.util.List;

/**
 * Jade's universal fluid storage would show the libation of a libation host a second time, as a generic fluid. Jade takes the
 * fluid rows of the first server extension provider, sorted by priority, that returns a non-null list, and it sorts ascending: the
 * universal provider has priority 9999 and is only the fallback. This provider answers for the libation hosts with an empty list at
 * a lower priority, so the generic fluid rows are never sent. The libation provider shows the libation instead.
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
    public List<ViewGroup<FluidView.Data>> getGroups(Accessor<?> accessor) {
        return List.of();
    }

    @Override
    public List<ClientViewGroup<FluidView>> getClientGroups(Accessor<?> accessor, List<ViewGroup<FluidView.Data>> groups) {
        return List.of();
    }
}
