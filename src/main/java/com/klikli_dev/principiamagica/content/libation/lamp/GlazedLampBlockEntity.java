// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lamp;

import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.ImbuementStrength;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.List;

/**
 * The Glazed Lamp, imbued from a fired clay lamp with a Glaze chain. Its extra principles are kept in the block entity, so a
 * broken lamp drops its item with the imbuement intact, see {@link #collectImplicitComponents}. Gleam in the extra principles
 * raises the light, Ash turns the lamp into a kiln light for nearby Drying Slabs, see {@link #lightLevel} and
 * {@link com.klikli_dev.principiamagica.content.libation.drying.DryingSlabBlockEntity}.
 */
public class GlazedLampBlockEntity extends LibationBlockEntity {

    private Imbuement imbuement = new Imbuement(List.of());

    public GlazedLampBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.GLAZED_LAMP.get(), pos, state);
    }

    public Imbuement imbuement() {
        return this.imbuement;
    }

    /**
     * @return the Gleam strength of the extra principles.
     */
    public int gleamStrength() {
        return ImbuementStrength.strength(this.imbuement, ImbuementStrength.GLEAM);
    }

    /**
     * @return the Ash strength of the extra principles: the kiln strength of the lamp.
     */
    public int ashStrength() {
        return ImbuementStrength.strength(this.imbuement, ImbuementStrength.ASH);
    }

    /**
     * @return the light level of the lamp: 12 plus one per Gleam, capped at 15.
     */
    public static int lightLevel(Imbuement imbuement) {
        return Math.min(15, 12 + ImbuementStrength.strength(imbuement, ImbuementStrength.GLEAM));
    }

    /**
     * @return the light level of this lamp from its extra principles.
     */
    public int lightLevel() {
        return lightLevel(this.imbuement);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        this.imbuement = Imbuement.of(components.get(DataComponentRegistry.IMBUEMENT.get()));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        if (!this.imbuement.links().isEmpty()) {
            components.set(DataComponentRegistry.IMBUEMENT.get(), this.imbuement);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.imbuement = Imbuement.of(input.read("imbuement", Imbuement.CODEC).orElse(null));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!this.imbuement.links().isEmpty()) {
            output.store("imbuement", Imbuement.CODEC, this.imbuement);
        }
    }
}
