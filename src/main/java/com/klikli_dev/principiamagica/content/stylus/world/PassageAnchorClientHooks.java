// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Common-side indirection allowing {@link PassageAnchorBlock} to open the client-side anchor edit screen without
 * referencing client classes on the dedicated server. Installed in {@code PrincipiaMagicaClient}.
 */
public final class PassageAnchorClientHooks {

    private static volatile @Nullable Consumer<BlockPos> openEditScreen;

    private PassageAnchorClientHooks() {
    }

    public static void install(Consumer<BlockPos> handler) {
        openEditScreen = handler;
    }

    public static void openEditScreen(BlockPos pos) {
        Consumer<BlockPos> handler = openEditScreen;
        if (handler != null) {
            handler.accept(pos);
        }
    }
}
