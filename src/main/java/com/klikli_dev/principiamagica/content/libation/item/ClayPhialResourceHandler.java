// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.item;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.neoforged.neoforge.transfer.ItemAccessResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * {@code ResourceHandler} for a {@link ClayPhialItem} backed by {@link ItemAccess}.
 * Holds a single libation up to {@link ClayPhialItem#CAPACITY} mB.
 * Clearing the {@code STORED_LIBATION} component when empty ensures empty phials stack identically.
 */
public class ClayPhialResourceHandler extends ItemAccessResourceHandler<FluidResource> {

    public ClayPhialResourceHandler(ItemAccess itemAccess) {
        super(itemAccess, 1);
    }

    @Override
    protected FluidResource getResourceFrom(ItemResource accessResource, int index) {
        Libation libation = stored(accessResource);
        return libation.isEmpty() ? FluidResource.EMPTY : FluidRegistry.resourceFor(libation.chain());
    }

    @Override
    protected int getAmountFrom(ItemResource accessResource, int index) {
        return stored(accessResource).volume();
    }

    @Override
    protected @Nullable ItemResource update(ItemResource accessResource, int index, FluidResource newResource, int newAmount) {
        Chain chain = FluidRegistry.chainOf(newResource);
        if (newAmount <= 0 || chain == null) {
            return accessResource.without(DataComponentRegistry.STORED_LIBATION.get());
        }
        return accessResource.with(DataComponentRegistry.STORED_LIBATION.get(), new Libation(chain, newAmount));
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return this.itemAccess.getResource().is(ItemRegistry.CLAY_PHIAL.get()) && FluidRegistry.isLibation(resource);
    }

    @Override
    protected int getCapacity(int index, FluidResource resource) {
        return ClayPhialItem.CAPACITY;
    }

    private static Libation stored(ItemResource accessResource) {
        if (!accessResource.is(ItemRegistry.CLAY_PHIAL.get())) {
            return Libation.EMPTY;
        }
        Libation libation = accessResource.get(DataComponentRegistry.STORED_LIBATION.get());
        return libation == null ? Libation.EMPTY : libation;
    }
}
