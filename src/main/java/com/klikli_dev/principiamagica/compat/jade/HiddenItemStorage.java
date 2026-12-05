// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import snownee.jade.addon.universal.ItemStorageProvider;
import snownee.jade.api.Accessor;
import snownee.jade.api.view.ClientViewGroup;
import snownee.jade.api.view.IClientExtensionProvider;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ItemView;
import snownee.jade.api.view.ViewGroup;

import java.util.List;

/**
 * Jade's generic item rows of the imbuing trough, hidden while our own information shows its items (see {@link JadeCoverage}). The same
 * delegation as {@link HiddenFluidStorage}: the server sends the rows of Jade's universal item storage, the client drops them where our
 * information covers them.
 */
public class HiddenItemStorage implements IServerExtensionProvider<ItemStack>, IClientExtensionProvider<ItemStack, ItemView> {

    /**
     * Below the 9999 of Jade's universal item storage, so this provider is asked first.
     */
    public static final int PRIORITY = 1000;

    public static final HiddenItemStorage INSTANCE = new HiddenItemStorage();

    @Override
    public Identifier getUid() {
        return JadeUids.HIDDEN_ITEM_STORAGE;
    }

    @Override
    public int getDefaultPriority() {
        return PRIORITY;
    }

    @Override
    public boolean shouldRequestData(Accessor<?> accessor) {
        return ItemStorageProvider.Extension.INSTANCE.shouldRequestData(accessor);
    }

    @Override
    public List<ViewGroup<ItemStack>> getGroups(Accessor<?> accessor) {
        return ItemStorageProvider.Extension.INSTANCE.getGroups(accessor);
    }

    @Override
    public List<ClientViewGroup<ItemView>> getClientGroups(Accessor<?> accessor, List<ViewGroup<ItemStack>> groups) {
        if (JadeCoverage.coversItems(accessor)) {
            return List.of();
        }
        return ItemStorageProvider.Extension.INSTANCE.getClientGroups(accessor, groups);
    }
}
