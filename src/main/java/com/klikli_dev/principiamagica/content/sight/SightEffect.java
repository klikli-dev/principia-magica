// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * The Sight: while it lasts, the player reads the principles within things. Gained from crude kohl and kohl makeup, see
 * {@code MobEffectRegistry.SIGHT}.
 * <p>
 * The client notices when the effect is gained or lost, see {@link ClientSight}.
 */
public class SightEffect extends MobEffect {

    /**
     * A pale kohl blue.
     */
    public static final int COLOR = 0x6F9CC9;

    /**
     * How long crude kohl gives the Sight: one minute.
     */
    public static final int CRUDE_KOHL_DURATION_TICKS = 60 * 20;

    /**
     * How long kohl makeup gives the Sight at potency one: three minutes. Each further potency level adds the same again.
     */
    public static final int KOHL_MAKEUP_DURATION_PER_POTENCY_TICKS = 3 * 60 * 20;

    public SightEffect() {
        super(MobEffectCategory.BENEFICIAL, COLOR);
    }

    /**
     * @return how long kohl makeup of the potency gives the Sight, in ticks.
     */
    public static int kohlMakeupDuration(int potency) {
        return KOHL_MAKEUP_DURATION_PER_POTENCY_TICKS * potency;
    }
}
