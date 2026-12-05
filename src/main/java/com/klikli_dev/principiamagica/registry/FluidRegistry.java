// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.libation.LibationFluid;
import com.klikli_dev.principiamagica.content.libation.LibationFluidType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import org.jspecify.annotations.Nullable;

public class FluidRegistry {

    public static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, PrincipiaMagica.MODID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, PrincipiaMagica.MODID);

    /**
     * The one fluid of all libations. Its identity is the {@link DataComponentRegistry#CHAIN chain} data component, the amount is the volume.
     */
    public static final DeferredHolder<FluidType, LibationFluidType> LIBATION_TYPE = FLUID_TYPES.register("libation", () -> new LibationFluidType(
            FluidType.Properties.create()
                    .descriptionId("fluid." + PrincipiaMagica.MODID + ".libation")));

    public static final DeferredHolder<Fluid, LibationFluid> LIBATION = FLUIDS.register("libation", () -> new LibationFluid(LIBATION_TYPE));

    /**
     * @return the resource of a libation of the chain. The amount is not part of the resource, use it with the volume.
     */
    public static FluidResource resourceFor(Chain chain) {
        return FluidResource.of(LIBATION.get()).with(DataComponentRegistry.CHAIN, chain);
    }

    /**
     * @return true if the resource is a libation, i.e. the libation fluid with a chain.
     */
    public static boolean isLibation(FluidResource resource) {
        return chainOf(resource) != null;
    }

    /**
     * @return the chain of the libation resource, or null if the resource is not a libation.
     */
    public static @Nullable Chain chainOf(FluidResource resource) {
        if (resource.isEmpty() || resource.getFluid() != LIBATION.get()) {
            return null;
        }
        return resource.getComponents().get(DataComponentRegistry.CHAIN.get());
    }
}
