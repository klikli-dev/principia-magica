// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lamp;

import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.ImbuementStrength;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import com.klikli_dev.principiamagica.content.libation.LibationBlockEntity;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.List;

/**
 * The Glazed Lamp, imbued from a fired clay lamp with a Glaze chain. Its extra principles are kept in the block entity, so a
 * broken lamp drops its item with the imbuement intact, see {@link #collectImplicitComponents}.
 * <p>
 * The effects of the extra principles only run while the lamp is lit, see {@link #tick}:
 * <ul>
 *     <li>Gleam repels hostile mobs, see {@link GleamRepulsion}: {@link #repelRange} blocks with one Gleam, more with two.</li>
 *     <li>Ash is a kiln light: it speeds up the timed alchemy nearby, see {@link KilnBoost}.</li>
 *     <li>A lamp with an Exalted principle (tier 2) and Ash also burns the undead nearby, see {@link LampSunlight}.</li>
 * </ul>
 */
public class GlazedLampBlockEntity extends LibationBlockEntity {

    /**
     * Ticks between two scans for undead, see {@link LampSunlight}. The scan is a box search for mobs, so it does not run every tick.
     */
    public static final int BURN_INTERVAL = 10;

    private Imbuement imbuement = new Imbuement(List.of());

    public GlazedLampBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.GLAZED_LAMP.get(), pos, state);
    }

    public Imbuement imbuement() {
        return this.imbuement;
    }

    /**
     * Sets the extra principles of the lamp and syncs it. Used when the lamp is imbued, and by tests.
     */
    public void setImbuement(Imbuement imbuement) {
        this.imbuement = Imbuement.of(imbuement);
        LibationUtils.sync(this);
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
     * @return the range in blocks in which the lit lamp repels hostile mobs: 8 with one Gleam, 10 with two or more, 0 without Gleam.
     */
    public int repelRange() {
        return GleamRepulsion.range(this.gleamStrength());
    }

    /**
     * @return the type of the lamp, which names it, see {@link LampType}.
     */
    public LampType type() {
        return LampType.of(this.imbuement);
    }

    /**
     * A tier 2 lamp is one whose extra principles contain an Exalted principle. Tier 2 is not made by any recipe yet, so only an
     * imbuement set by command or datapack reaches it.
     *
     * @return true if an extra principle of the lamp is Exalted.
     */
    public boolean isTier2() {
        return isTier2(this.imbuement);
    }

    /**
     * @param imbuement the extra principles of a lamp.
     * @return true if an extra principle of the imbuement is Exalted, see {@link #isTier2()}.
     */
    public static boolean isTier2(Imbuement imbuement) {
        for (Link link : imbuement.links()) {
            if (link.principle().value().grade() == Principle.Grade.EXALTED) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return true if the lit lamp burns the undead in range, like daylight: a tier 2 lamp with Ash.
     */
    public boolean burnsUndead() {
        return this.isTier2() && this.ashStrength() > 0;
    }

    /**
     * The server tick of the lamp. Nothing runs unless the lamp is lit, so an unlit lamp keeps no effect.
     */
    public static void tick(Level level, BlockPos pos, BlockState state, GlazedLampBlockEntity lamp) {
        if (level.isClientSide() || !state.getValue(BlockStateProperties.LIT)) {
            return;
        }
        int range = lamp.repelRange();
        if (range > 0) {
            GleamRepulsion.push(level, pos, range);
        }
        if (lamp.burnsUndead() && Math.floorMod(level.getGameTime() + pos.asLong(), BURN_INTERVAL) == 0) {
            LampSunlight.burn(level, pos, BURN_INTERVAL);
        }
    }

    /**
     * Joins the Ash registry of the level, so the kiln boost of the nearby machines finds the lamp, see {@link KilnBoost}.
     */
    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide()) {
            KilnBoost.register(this.level, this.worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level != null && !this.level.isClientSide()) {
            KilnBoost.unregister(this.level, this.worldPosition);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (this.level != null && !this.level.isClientSide()) {
            KilnBoost.unregister(this.level, this.worldPosition);
        }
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
