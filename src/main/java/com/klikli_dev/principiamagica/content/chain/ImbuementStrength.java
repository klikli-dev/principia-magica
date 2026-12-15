// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;

/**
 * The strength of a primal principle in an imbuement: how many units of the primal the extra principles contain. A link adds its
 * multiplicity to its primal, a compound link adds its multiplicity to each of its two component primals, and an exalted link
 * adds it to every primal its components reach.
 */
public final class ImbuementStrength {

    public static final ResourceKey<Principle> SILT = PrincipleRegistry.SILT.getKey();
    public static final ResourceKey<Principle> GLEAM = PrincipleRegistry.GLEAM.getKey();
    public static final ResourceKey<Principle> SAP = PrincipleRegistry.SAP.getKey();
    public static final ResourceKey<Principle> ASH = PrincipleRegistry.ASH.getKey();

    private ImbuementStrength() {
    }

    /**
     * @return how many units of the primal the principle contains: 1 for the primal itself, the sum over the components for a compound or exalted principle, 0 if the principle does not contain it
     */
    public static int primalShare(Holder<Principle> principle, ResourceKey<Principle> primal) {
        if (principle.is(primal)) {
            return 1;
        }

        int share = 0;
        for (Holder<Principle> component : principle.value().components()) {
            share += primalShare(component, primal);
        }
        return share;
    }

    /**
     * @return the strength of the primal in the extra principles of the imbuement
     */
    public static int strength(Imbuement imbuement, ResourceKey<Principle> primal) {
        int strength = 0;
        for (Link link : imbuement.links()) {
            strength += link.multiplicity() * primalShare(link.principle(), primal);
        }
        return strength;
    }

    /**
     * @return the strength of the primal in the extra principles of the stack's imbuement, 0 if the stack has no imbuement
     */
    public static int strength(ItemStack stack, ResourceKey<Principle> primal) {
        return strength(Imbuement.of(stack.get(DataComponentRegistry.IMBUEMENT.get())), primal);
    }
}
