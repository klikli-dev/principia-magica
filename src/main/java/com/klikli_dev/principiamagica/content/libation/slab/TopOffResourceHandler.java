// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.slab;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Accepts a whole container for a top-off by hand. The delegate takes what fits and the rest is voided: the whole amount is reported as
 * accepted, so the container empties like a bucket does. Nothing is accepted if the delegate takes nothing. Extraction always moves nothing.
 * <p>
 * Only the hand uses it. Pipes and hoppers insert exactly, see {@link InsertOnlyResourceHandler}, and never void fluid.
 */
public class TopOffResourceHandler<T extends Resource> extends InsertOnlyResourceHandler<T> {

    public TopOffResourceHandler(ResourceHandler<T> delegate) {
        super(delegate);
    }

    @Override
    public int insert(int index, T resource, int amount, TransactionContext transaction) {
        return accepted(super.insert(index, resource, amount, transaction), amount);
    }

    @Override
    public int insert(T resource, int amount, TransactionContext transaction) {
        return accepted(super.insert(resource, amount, transaction), amount);
    }

    /**
     * @return the whole amount if the delegate took any of it, the rest is voided, otherwise nothing.
     */
    private static int accepted(int inserted, int amount) {
        return inserted > 0 ? amount : 0;
    }
}
