// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.content.KeyCombo;
import com.klikli_dev.principiamagica.content.meridian.block.CelestialLampBlockEntity;
import com.klikli_dev.principiamagica.content.sight.client.EyeSlot;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusRecharge;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorAim;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorEvents;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchors;
import com.klikli_dev.principiamagica.content.stylus.world.PassageTeleport;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageCycleStylusLens;
import com.klikli_dev.principiamagica.network.messages.MessagePassageAnchorUse;
import com.klikli_dev.principiamagica.network.messages.MessageToggleStylusMode;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Client keybinds and input handlers for the Casting Stylus:
 * - Lens Key (default R): hold + Scroll Wheel cycles available lenses.
 * - Mode Key (default unbound, new key name so stale bindings are ignored), OR Shift + Left-Click: toggles Solar/Lunar.
 * - Passage Solar Shift+Right-Click (when not sipping light) or empty-hand Shift+Right-Click while standing on a Travel
 *   Anchor opens {@link PassageAnchorScreen}.
 * Both key mappings are only active while a Casting Stylus is held, the window is focused and no screen is open. If a
 * player binds both to the same key, only the Lens Key acts.
 */
public final class CastingStylusInput {

    public static final KeyMapping KEY_LENS = new KeyMapping(
            "key.principiamagica.stylus_lens_key",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            EyeSlot.CATEGORY
    );

    public static final KeyMapping KEY_TOGGLE_MODE = new KeyMapping(
            "key.principiamagica.stylus_mode_key",
            InputConstants.Type.KEYSYM,
            InputConstants.UNKNOWN.getValue(),
            EyeSlot.CATEGORY
    );

    static {
        KEY_LENS.setKeyConflictContext(StylusKeyConflictContext.INSTANCE);
        KEY_TOGGLE_MODE.setKeyConflictContext(StylusKeyConflictContext.INSTANCE);
    }

    private static final CastingStylusInputState INPUT_STATE = new CastingStylusInputState();

    private CastingStylusInput() {
    }

    public static void reset() {
        INPUT_STATE.reset();
        KEY_LENS.setDown(false);
        KEY_TOGGLE_MODE.setDown(false);
        while (KEY_LENS.consumeClick()) {
            // Drop queued lens clicks from the previous session or dimension.
        }
        while (KEY_TOGGLE_MODE.consumeClick()) {
            // Drop queued toggle clicks from the previous session or dimension.
        }
    }

    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        reset();
    }

    public static void onClone(ClientPlayerNetworkEvent.Clone event) {
        reset();
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            reset();
        }
    }

    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(KEY_LENS);
        event.register(KEY_TOGGLE_MODE);
    }

    /**
     * @return true while the Lens Key is held with a Casting Stylus in hand, window focused and no screen open.
     */
    public static boolean isLensKeyDown() {
        return KEY_LENS.isDown() && isInputActive(Minecraft.getInstance());
    }

    /**
     * @return true if both stylus key mappings are bound to the same non-unknown key.
     */
    public static boolean isModeConflictingWithLens() {
        return !KEY_LENS.isUnbound() && KEY_LENS.same(KEY_TOGGLE_MODE);
    }

    /**
     * @return the current display name of the Lens Key binding.
     */
    public static Component lensKeyDisplayName() {
        return KEY_LENS.getTranslatedKeyMessage();
    }

    /**
     * @return the active mode-switch binding name, falling back to Shift+Left-Click when unbound or shadowed by the
     * Lens Key.
     */
    public static Component modeSwitchDisplayName() {
        if (KEY_TOGGLE_MODE.isUnbound() || isModeConflictingWithLens()) {
            return KeyCombo.CROUCH_LEFT_CLICK.component();
        }
        return KEY_TOGGLE_MODE.getTranslatedKeyMessage();
    }

    private static boolean isInputActive(Minecraft minecraft) {
        return minecraft.isWindowActive()
                && minecraft.screen == null
                && minecraft.player != null
                && minecraft.level != null
                && CastingStylusData.heldStylus(minecraft.player) != null;
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        while (KEY_LENS.consumeClick()) {
            // Lens Key uses isDown(); drain clickCount so it never accumulates.
        }
        int modeClicks = 0;
        while (KEY_TOGGLE_MODE.consumeClick()) {
            modeClicks++;
        }
        boolean toggleMode = INPUT_STATE.tick(
                isInputActive(minecraft),
                KEY_TOGGLE_MODE.isDown(),
                modeClicks,
                isModeConflictingWithLens(),
                minecraft.options.keyAttack.isDown()
        );
        if (toggleMode) {
            Networking.sendToServer(new MessageToggleStylusMode());
        }
    }

    public static void onMouseScrolling(InputEvent.MouseScrollingEvent event) {
        if (event.isCanceled() || event.getScrollDeltaY() == 0.0) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.screen != null) {
            return;
        }
        if (minecraft.player.isShiftKeyDown()) {
            return;
        }
        if (!isInputActive(minecraft) || !KEY_LENS.isDown()) {
            return;
        }

        int delta = event.getScrollDeltaY() > 0 ? -1 : 1;
        event.setCanceled(true);
        Networking.sendToServer(new MessageCycleStylusLens(delta));
    }

    public static void onInteractionKeyMapping(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (event.isCanceled() || player == null || level == null || minecraft.screen != null) {
            return;
        }
        if (event.isUseItem()) {
            if (tryOpenAnchorScreen(minecraft, player, level)) {
                event.setCanceled(true);
                event.setSwingHand(false);
                return;
            }
            if (tryStandaloneRightClick(minecraft, player, level)) {
                event.setCanceled(true);
                event.setSwingHand(false);
            }
            return;
        }
        if (!event.isAttack() || !player.isShiftKeyDown()) {
            return;
        }
        CastingStylusInputState.AttackAction action = INPUT_STATE.onAttack(isInputActive(minecraft), player.isShiftKeyDown());
        if (action == CastingStylusInputState.AttackAction.ALLOW) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        if (action == CastingStylusInputState.AttackAction.TOGGLE_AND_CANCEL) {
            Networking.sendToServer(new MessageToggleStylusMode());
        }
    }

    /**
     * Shift+Right-Click opens the anchor chooser screen when holding Passage Solar (unless sipping/recharging from a
     * usable lamp or vessel takes priority) or when standing on an anchor with empty hands (unless clicking a block with
     * its own use).
     */
    private static boolean tryOpenAnchorScreen(Minecraft minecraft, Player player, ClientLevel level) {
        if (!player.isShiftKeyDown()) {
            return false;
        }
        if (PassageAnchors.hasSolarPassage(player)) {
            ItemStack stylus = CastingStylusData.heldStylus(player);
            if (stylus != null && minecraft.hitResult instanceof BlockHitResult blockHit
                    && blockHit.getType() == HitResult.Type.BLOCK) {
                BlockPos pos = blockHit.getBlockPos();
                if (level.getBlockEntity(pos) instanceof CelestialLampBlockEntity lamp
                        && lamp.lightBuffer() > 0 && CastingStylusData.canAccept(stylus, lamp.lightMode())) {
                    return false;
                }
                if (CastingStylusRecharge.hasValidSipSource(player, stylus, pos)) {
                    return false;
                }
            }
            PassageAnchorScreen.open(PassageAnchorScreen.Mode.STYLUS);
            return true;
        }
        if (PassageAnchorEvents.hasEmptyHands(player) && PassageAnchors.isStandingOnAnchor(level, player)) {
            if (minecraft.hitResult instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK) {
                BlockState clicked = level.getBlockState(blockHit.getBlockPos());
                if (!clicked.is(BlockRegistry.TRAVEL_ANCHOR.get()) && PassageAnchorEvents.blockHasOwnUse(clicked)) {
                    return false;
                }
            }
            PassageAnchorScreen.open(PassageAnchorScreen.Mode.STANDALONE);
            return true;
        }
        return false;
    }

    /**
     * Empty-hand right-click while standing on an anchor: vanilla sends no use packet for an empty hand on air or a
     * distant target, so the client asks the server to run its validated standalone anchor travel. Blocks with their
     * own use keep their right-click, and nothing is sent when there is no aimed anchor.
     */
    private static boolean tryStandaloneRightClick(Minecraft minecraft, Player player, ClientLevel level) {
        if (player.isShiftKeyDown() || !PassageAnchorEvents.hasEmptyHands(player)) {
            return false;
        }
        if (!PassageAnchors.isStandingOnAnchor(level, player)) {
            return false;
        }
        if (minecraft.hitResult instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK) {
            BlockState clicked = level.getBlockState(blockHit.getBlockPos());
            if (clicked.is(BlockRegistry.TRAVEL_ANCHOR.get()) || PassageAnchorEvents.blockHasOwnUse(clicked)) {
                return false;
            }
        }
        BlockPos exclude = PassageAnchors.standingAnchorPos(level, player);
        boolean hasTarget = PassageAnchorAim.pick(player.getEyePosition(), player.getViewVector(1.0F),
                ClientPassageAnchors.all().keySet(), PassageTeleport.STANDALONE_DIRECT_RANGE, exclude) != null;
        if (!hasTarget) {
            return false;
        }
        Networking.sendToServer(new MessagePassageAnchorUse());
        return true;
    }
}
