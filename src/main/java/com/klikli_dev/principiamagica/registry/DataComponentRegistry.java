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
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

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
     * The pass state of a vessel when it was broken: processed and the Natron Bed byproduct. Restored with the libation when placed.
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
}
