// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

/**
 * Pure state machine for Casting Stylus key and Shift+Left-Click input.
 * Has no Minecraft client dependencies so every transition can be exercised directly by tests.
 */
public final class CastingStylusInputState {

    public enum AttackAction {
        ALLOW,
        TOGGLE_AND_CANCEL,
        CANCEL_ONLY
    }

    private boolean modeWasDown;
    private boolean shiftAttackTriggered;

    public void reset() {
        this.modeWasDown = false;
        this.shiftAttackTriggered = false;
    }

    /**
     * Advances key state for one client tick. Callers must drain all queued clicks from the mode mapping before
     * calling this method (even while inactive) so backlogged clicks never fire later.
     *
     * @param active      whether input is eligible (window focused, no screen, player holds a Casting Stylus)
     * @param modeDown    current {@code isDown()} state of the Mode Key
     * @param modeClicks  number of drained clicks from the Mode Key since the previous tick
     * @param sameBinding whether both keys are bound to the same non-unknown key (Lens Key wins)
     * @param attackDown  current {@code isDown()} state of the attack binding
     * @return true if the active mode should toggle this tick
     */
    public boolean tick(boolean active, boolean modeDown, int modeClicks,
                        boolean sameBinding, boolean attackDown) {
        if (!attackDown) {
            this.shiftAttackTriggered = false;
        }
        if (!active) {
            this.modeWasDown = modeDown;
            this.shiftAttackTriggered = false;
            return false;
        }

        boolean toggleMode = false;
        if (!sameBinding) {
            boolean rising = modeDown && !this.modeWasDown;
            boolean quickTap = modeClicks > 0 && !this.modeWasDown;
            toggleMode = rising || quickTap;
        }
        this.modeWasDown = modeDown;

        return toggleMode;
    }

    /**
     * Decides how to handle an attack interaction event. A held Shift+Left-Click toggles once on the initial press
     * and stays canceled on subsequent {@code continueAttack} ticks so it neither flickers nor breaks blocks.
     */
    public AttackAction onAttack(boolean active, boolean shiftDown) {
        if (!active || !shiftDown) {
            return AttackAction.ALLOW;
        }
        if (!this.shiftAttackTriggered) {
            this.shiftAttackTriggered = true;
            return AttackAction.TOGGLE_AND_CANCEL;
        }
        return AttackAction.CANCEL_ONLY;
    }
}
