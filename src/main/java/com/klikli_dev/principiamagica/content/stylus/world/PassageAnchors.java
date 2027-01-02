// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensKind;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Shared helpers for Travel Anchors: their display name, centre, standing check and the held Passage Solar check.
 */
public final class PassageAnchors {

    /**
     * The longest custom anchor name kept, in characters.
     */
    public static final int MAX_NAME_LENGTH = 32;

    public static final String UNNAMED_KEY = "anchor.principiamagica.unnamed";

    private PassageAnchors() {
    }

    /**
     * @return the centre of the anchor's block, used for ranges, angles and distances.
     */
    public static Vec3 center(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }

    /**
     * @return where a teleported player stands on the anchor: centred on the plinth top.
     */
    public static Vec3 standingCenter(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5, pos.getY() + PassageAnchorBlock.TOP_HEIGHT, pos.getZ() + 0.5);
    }

    /**
     * @return the anchor's custom name if it has one, else the translatable "Anchor (X, Y, Z)" fallback.
     */
    public static Component displayName(BlockPos pos, @Nullable String customName) {
        if (customName != null && !customName.isBlank()) {
            return Component.literal(customName);
        }
        return Component.translatable(UNNAMED_KEY, pos.getX(), pos.getY(), pos.getZ());
    }

    /**
     * Cleans a raw user supplied name: strips formatting and control characters, trims and caps the length.
     */
    public static String sanitizeName(@Nullable String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\u00A7') {
                i++;
                continue;
            }
            if (c < 0x20 || c == 0x7F) {
                continue;
            }
            builder.append(c);
        }
        String name = builder.toString().trim();
        if (name.length() > MAX_NAME_LENGTH) {
            name = name.substring(0, MAX_NAME_LENGTH);
        }
        return name;
    }

    /**
     * @return the anchor the entity stands on, or null if it does not stand on one.
     */
    public static @Nullable BlockPos standingAnchorPos(Level level, Entity entity) {
        BlockPos footPos = BlockPos.containing(entity.getX(), entity.getY() - 0.05, entity.getZ());
        if (!(level.getBlockState(footPos).getBlock() instanceof PassageAnchorBlock)) {
            return null;
        }
        double top = footPos.getY() + PassageAnchorBlock.TOP_HEIGHT;
        if (entity.getY() < top - 0.08 || entity.getY() > top + 0.15) {
            return null;
        }
        return footPos.immutable();
    }

    /**
     * @return whether the entity stands on a Travel Anchor's plinth.
     */
    public static boolean isStandingOnAnchor(Level level, Entity entity) {
        return standingAnchorPos(level, entity) != null;
    }

    /**
     * @return whether the player holds a Casting Stylus with the Lens of Passage in Solar mode (Anchor Step).
     */
    public static boolean hasSolarPassage(Player player) {
        ItemStack stylus = CastingStylusData.heldStylus(player);
        if (stylus == null) {
            return false;
        }
        return CastingStylusData.activeLens(stylus).orElse(null) == StylusLensKind.PASSAGE
                && CastingStylusData.activeMode(stylus) == StylusLightMode.SOLAR;
    }
}
