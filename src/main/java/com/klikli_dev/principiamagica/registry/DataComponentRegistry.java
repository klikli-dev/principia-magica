// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStorage;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.golem.workplace.PendingGlyph;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselPass;
import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.UUID;

public class DataComponentRegistry {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, PrincipiaMagica.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GolemSpec>> GOLEM_SPEC = DATA_COMPONENTS.registerComponentType("golem_spec", builder -> builder
            .persistent(GolemSpec.CODEC)
            .networkSynchronized(GolemSpec.STREAM_CODEC)
            .cacheEncoding()
    );

    /**
     * Absolute workplace (world positions with dimension-stamped footprints) of a golem picked up with the stylus.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Workplace>> GOLEM_WORKPLACE = DATA_COMPONENTS.registerComponentType("golem_workplace", builder -> builder
            .persistent(Workplace.CODEC)
            .networkSynchronized(Workplace.STREAM_CODEC)
    );

    /**
     * Inventory and equipment of a golem that died or was picked up, restored when the golem is placed again.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GolemStorage>> GOLEM_STORAGE = DATA_COMPONENTS.registerComponentType("golem_storage", builder -> builder
            .persistent(GolemStorage.CODEC)
            .networkSynchronized(GolemStorage.STREAM_CODEC)
    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> STYLUS_SELECTION = DATA_COMPONENTS.registerComponentType("stylus_selection", builder -> builder
            .persistent(UUIDUtil.CODEC)
            .networkSynchronized(UUIDUtil.STREAM_CODEC)
    );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PendingGlyph>> STYLUS_PENDING_GLYPH = DATA_COMPONENTS.registerComponentType("stylus_pending_glyph", builder -> builder
            .persistent(PendingGlyph.CODEC)
            .networkSynchronized(PendingGlyph.STREAM_CODEC)
    );

    /**
     * Relative workplace copied from a golem with the imprint tablet (positions relative to the source golem's anchor).
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Workplace>> IMPRINT_CLIPBOARD = DATA_COMPONENTS.registerComponentType("imprint_clipboard", builder -> builder
            .persistent(Workplace.CODEC)
            .networkSynchronized(Workplace.STREAM_CODEC)
    );

    /**
     * The principle structure of a libation. Identifies the libation fluid resources: only libations of the identical chain merge.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Chain>> CHAIN = DATA_COMPONENTS.registerComponentType("chain", builder -> builder
            .persistent(Chain.CODEC)
            .networkSynchronized(Chain.STREAM_CODEC)
    );

    /**
     * The imbuement of an item made at the Imbuing Trough: its potency and modifiers. Copied through drying, read by golems.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Imbuement>> IMBUEMENT = DATA_COMPONENTS.registerComponentType("imbuement", builder -> builder
            .persistent(Imbuement.CODEC)
            .networkSynchronized(Imbuement.STREAM_CODEC)
    );

    /**
     * The pass state of a vessel when it was broken: processed, technique and filter. Restored with the libation when placed.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<VesselPass>> STORED_PASS = DATA_COMPONENTS.registerComponentType("stored_pass", builder -> builder
            .persistent(VesselPass.CODEC)
            .networkSynchronized(VesselPass.STREAM_CODEC)
    );

    /**
     * The libation held by a vessel (vessel, slab, trough, Wabet Basin, Steeping Jar) when it was broken, restored when the item is placed.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Libation>> STORED_LIBATION = DATA_COMPONENTS.registerComponentType("stored_libation", builder -> builder
            .persistent(Libation.CODEC)
            .networkSynchronized(Libation.STREAM_CODEC)
    );

    /**
     * The pending pour of a Nemset Jar when it was broken. Kept apart from the stored libation: it is restored as a pending pour when the
     * item is placed, and joined through the normal, limit-checked path then. The pour timer is not kept, like the progress of a pass.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Libation>> STORED_POUR = DATA_COMPONENTS.registerComponentType("stored_pour", builder -> builder
            .persistent(Libation.CODEC)
            .networkSynchronized(Libation.STREAM_CODEC)
    );

    /**
     * The water in mB of a libation slab when it was broken, restored when the item is placed.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STORED_WATER = DATA_COMPONENTS.registerComponentType("stored_water", builder -> builder
            .persistent(Codec.INT)
            .networkSynchronized(ByteBufCodecs.VAR_INT)
    );

    /**
     * The queued stacks of a libation slab when it was broken, front first. Restored when the item is placed.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<ItemStack>>> STORED_QUEUE = DATA_COMPONENTS.registerComponentType("stored_queue", builder -> builder
            .persistent(ItemStack.CODEC.listOf())
            .networkSynchronized(ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()))
    );
}
