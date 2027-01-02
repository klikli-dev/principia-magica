// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Common-side indirection that lets {@link SunMoteBlockEntity} report client-side presence without referencing any
 * client-only class, so the dedicated server never loads the particle tracker. The client installs its listener in
 * {@code PrincipiaMagicaClient}.
 */
public final class SunMoteClientHooks {

    public interface Listener {
        void onMoteAdded(Level level, BlockPos pos);

        void onMoteRemoved(Level level, BlockPos pos);
    }

    private static volatile @Nullable Listener listener;

    private SunMoteClientHooks() {
    }

    public static void install(Listener newListener) {
        listener = newListener;
    }

    public static void onMoteAdded(Level level, BlockPos pos) {
        Listener current = listener;
        if (current != null && level.isClientSide()) {
            current.onMoteAdded(level, pos);
        }
    }

    public static void onMoteRemoved(Level level, BlockPos pos) {
        Listener current = listener;
        if (current != null && level.isClientSide()) {
            current.onMoteRemoved(level, pos);
        }
    }
}
