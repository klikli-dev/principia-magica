// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.trough;

import com.klikli_dev.principiamagica.content.principle.recipe.CrystallisationByproduct;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * The view of the Imbuing Trough that pipes, hoppers and players insert through. Items go into the input slot, only if an imbuing
 * recipe takes them. Only the finished items in the output and byproduct slots can be extracted, the input is never extracted from the outside.
 */
public class ImbuingTroughItemHandler extends DelegatingResourceHandler<ItemResource> {

    public static final int INPUT = 0;
    public static final int OUTPUT = 1;
    /**
     * The second item of a crystallisation with a byproduct, see {@link CrystallisationByproduct}.
     */
    public static final int BYPRODUCT = 2;

    public ImbuingTroughItemHandler(ResourceHandler<ItemResource> delegate) {
        super(delegate);
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
        return index == INPUT ? super.insert(index, resource, amount, transaction) : 0;
    }

    @Override
    public int insert(ItemResource resource, int amount, TransactionContext transaction) {
        return this.insert(INPUT, resource, amount, transaction);
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        return index == OUTPUT || index == BYPRODUCT ? super.extract(index, resource, amount, transaction) : 0;
    }

    @Override
    public int extract(ItemResource resource, int amount, TransactionContext transaction) {
        return this.extract(OUTPUT, resource, amount, transaction);
    }
}
