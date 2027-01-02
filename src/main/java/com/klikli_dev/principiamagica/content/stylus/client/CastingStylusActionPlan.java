// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensKind;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure, client-independent decision table mapping a Casting Stylus' active lens, mode and targeting context
 * to the ordered list of crosshair action rows. Always ends with the compact {@link Action#CONTROLS} row.
 */
public final class CastingStylusActionPlan {

    private CastingStylusActionPlan() {
    }

    /**
     * State of the block currently under the crosshair, only needed for the Warding Lunar seal/unseal hint.
     */
    public enum TargetBlock {
        NONE,
        SEALABLE,
        SEALED
    }

    /**
     * @param hasLight          whether the active mode's tank holds enough light for the primary lens action (or creative).
     * @param hasSelfHealLight  whether Solar light is sufficient for Mending's instant self-heal (or creative).
     * @param canSip            whether the crosshair aims at a usable lamp or pure libation container with tank room.
     * @param block             whether the crosshair block can be sealed or is already sealed (used by Warding Lunar).
     * @param hasAimedAnchor whether the player is currently aiming at a Travel Anchor within direct range.
     */
    public record Context(
            boolean hasLight,
            boolean hasSelfHealLight,
            boolean canSip,
            TargetBlock block,
            boolean hasAimedAnchor
    ) {
        public static Context basic(boolean hasLight) {
            return new Context(hasLight, hasLight, false, TargetBlock.NONE, false);
        }
    }

    public enum Action {
        NO_LENS,
        MINE_SMELT,
        MINE_SILK,
        FIRE_LANCE,
        FIRE_CRESCENTS,
        MEND,
        HEAL_SELF,
        WITHER,
        GROW_PLANTS,
        HARVEST_CROPS,
        PLACE_MOTE,
        PLACE_MOTE_AIR,
        REVEAL_PULSE,
        ANCHOR_STEP,
        ANCHOR_CHOOSE,
        BLINK,
        BLINDING_FLARE,
        SEAL_BLOCK,
        UNSEAL_BLOCK,
        SIP_LIGHT,
        CONTROLS
    }

    public record Row(Action action, boolean insufficientLight) {
        public static Row ok(Action action) {
            return new Row(action, false);
        }

        public static Row action(Action action, boolean hasLight) {
            return new Row(action, !hasLight);
        }
    }

    /**
     * Builds the crosshair action rows for the given lens, mode and context.
     * When {@link Context#canSip()} is true, {@link Action#SIP_LIGHT} is shown and any lens action bound to
     * {@code Crouch + Right Click} is omitted because sipping takes priority in {@code CastingStylusActions.useOn}.
     */
    public static List<Row> plan(@Nullable StylusLensKind lens, StylusLightMode mode, Context context) {
        List<Row> rows = new ArrayList<>(4);
        boolean sip = context.canSip();

        if (lens == null) {
            rows.add(Row.ok(Action.NO_LENS));
        } else {
            switch (lens) {
                case CLEAVING -> rows.add(Row.action(
                        mode == StylusLightMode.SOLAR ? Action.MINE_SMELT : Action.MINE_SILK,
                        context.hasLight()));
                case SEARING -> rows.add(Row.action(
                        mode == StylusLightMode.SOLAR ? Action.FIRE_LANCE : Action.FIRE_CRESCENTS,
                        context.hasLight()));
                case MENDING -> {
                    if (mode == StylusLightMode.SOLAR) {
                        rows.add(Row.action(Action.MEND, context.hasLight()));
                        if (!sip) {
                            rows.add(Row.action(Action.HEAL_SELF, context.hasSelfHealLight()));
                        }
                    } else {
                        rows.add(Row.action(Action.WITHER, context.hasLight()));
                    }
                }
                case VERDURE -> rows.add(Row.action(
                        mode == StylusLightMode.SOLAR ? Action.GROW_PLANTS : Action.HARVEST_CROPS,
                        context.hasLight()));
                case ILLUMINATION -> {
                    if (mode == StylusLightMode.SOLAR) {
                        rows.add(Row.action(Action.PLACE_MOTE, context.hasLight()));
                        if (!sip) {
                            rows.add(Row.action(Action.PLACE_MOTE_AIR, context.hasLight()));
                        }
                    } else {
                        rows.add(Row.action(Action.REVEAL_PULSE, context.hasLight()));
                    }
                }
                case PASSAGE -> {
                    if (mode == StylusLightMode.SOLAR) {
                        if (context.hasAimedAnchor()) {
                            rows.add(Row.action(Action.ANCHOR_STEP, context.hasLight()));
                        }
                        if (!sip) {
                            rows.add(Row.ok(Action.ANCHOR_CHOOSE));
                        }
                    } else {
                        rows.add(Row.action(Action.BLINK, context.hasLight()));
                    }
                }
                case WARDING -> {
                    if (mode == StylusLightMode.SOLAR) {
                        rows.add(Row.action(Action.BLINDING_FLARE, context.hasLight()));
                    } else if (context.block() == TargetBlock.SEALED) {
                        rows.add(Row.ok(Action.UNSEAL_BLOCK));
                    } else if (context.block() == TargetBlock.SEALABLE) {
                        rows.add(Row.action(Action.SEAL_BLOCK, context.hasLight()));
                    }
                }
            }
        }

        if (sip) {
            rows.add(Row.ok(Action.SIP_LIGHT));
        }
        rows.add(Row.ok(Action.CONTROLS));
        return rows;
    }
}
