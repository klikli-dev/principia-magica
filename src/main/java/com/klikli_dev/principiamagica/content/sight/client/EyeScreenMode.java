// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.sight.ClientSight;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead;
import com.klikli_dev.principiamagica.network.messages.MessageSightRead.Target.SlotTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * The eye on container screens: an eye slot beside the hotbar row of the menu turns the eye mode on and off. In eye mode the cursor is the
 * eye, holding it on a slot with a stack reads the stack, and the clicks of the slots are suppressed. The item tooltip is replaced by the chain
 * or the hint under the cursor.
 * <p>
 * The creative inventory is left out: creative players know every chain, see {@link ClientSight}.
 * <p>
 * The button is drawn and clicked here, not added as a widget, so it appears and disappears with the Sight while the screen is open.
 */
public final class EyeScreenMode {

    /**
     * The eye button is the eye slot of the hotbar, the same sprite and the same highlight as the eye beside the hotbar in the world.
     */
    private static final Identifier EYE_SLOT = PrincipiaMagica.loc("sight/eye_slot");
    private static final Identifier SELECTION = Identifier.withDefaultNamespace("hud/hotbar_selection");
    private static final int FRAME_SIZE = 22;
    private static final int INTERIOR_OFFSET = 3;

    /**
     * The container indices of the first and the last hotbar slot of the player's inventory.
     */
    private static final int HOTBAR_FIRST = 0;
    private static final int HOTBAR_LAST = 8;
    private static final int HOVER_COLOR = 0x80FFFFFF;

    /**
     * Where the eye frame goes from the item of the hotbar slot it sits beside: 26 pixels right of the rightmost slot, and 32 left of the first
     * slot. Both leave the same 7 pixel gap to the edge of the hotbar as the eye in the world.
     */
    private static final int BESIDE_RIGHT = 26;
    private static final int BESIDE_LEFT = 32;

    /**
     * Without a hotbar in the menu, the eye goes beside the top left of the GUI.
     */
    private static final int FALLBACK_GAP = 2;

    private static final int LEFT_BUTTON = 0;

    /**
     * The eye cursor on container screens, half the size of the eye in the world.
     */
    private static final float CURSOR_SCALE = 0.5F;

    private static final EyeProgress PROGRESS = new EyeProgress();

    private static boolean active;
    private static Component label;

    /**
     * Set when a press was consumed, until its release has been consumed too.
     */
    private static boolean swallowRelease;

    private EyeScreenMode() {
    }

    /**
     * Leaves the eye mode, the Sight ended, the screen closed or the client logged out.
     */
    public static void reset() {
        active = false;
        swallowRelease = false;
        PROGRESS.reset();
        label = null;
    }

    /**
     * @return true if the screen gets the eye slot: a container screen that is not the creative inventory and does not opt out with
     * {@link NoSightEye}, while the Sight lasts.
     */
    private static boolean hasEye(Screen screen) {
        return ClientSight.isActive()
                && screen instanceof AbstractContainerScreen<?>
                && !(screen instanceof CreativeModeInventoryScreen)
                && !(screen instanceof NoSightEye);
    }

    /**
     * The top left corner of the eye frame, in screen coordinates.
     */
    private record Place(int x, int y) {
    }

    /**
     * The eye sits beside the hotbar row of the menu: the slots of the player's inventory with container index 0 to 8. It is aligned with the row,
     * right of its rightmost slot. If the right side would leave the screen, it goes left of the first slot. Without a hotbar in the menu it goes
     * beside the top left of the GUI.
     */
    private static Place place(AbstractContainerScreen<?> screen) {
        Slot first = null;
        Slot last = null;
        Player player = Minecraft.getInstance().player;
        if (player != null) {
            AbstractContainerMenu menu = screen.getMenu();
            for (Slot slot : menu.slots) {
                if (slot.container == player.getInventory()) {
                    if (slot.getContainerSlot() == HOTBAR_FIRST) {
                        first = slot;
                    } else if (slot.getContainerSlot() == HOTBAR_LAST) {
                        last = slot;
                    }
                }
            }
        }
        if (first == null || last == null) {
            return new Place(screen.leftPos - FALLBACK_GAP - FRAME_SIZE, screen.topPos);
        }

        int x = screen.leftPos + last.x + BESIDE_RIGHT;
        if (x + FRAME_SIZE > screen.width) {
            x = screen.leftPos + first.x - BESIDE_LEFT;
        }
        x = Math.clamp(x, 0, screen.width - FRAME_SIZE);
        return new Place(x, screen.topPos + last.y - INTERIOR_OFFSET);
    }

    private static boolean isOverButton(AbstractContainerScreen<?> screen, int mouseX, int mouseY) {
        Place place = place(screen);
        return mouseX >= place.x() && mouseX < place.x() + FRAME_SIZE && mouseY >= place.y() && mouseY < place.y() + FRAME_SIZE;
    }

    /**
     * The eye frame is drawn in the foreground of the screen, before the deferred tooltips are flushed, so the tooltip of an item covers it. The
     * cursor is drawn after everything, see {@link #onRender}.
     */
    public static void onForeground(ScreenEvent.Render.Foreground event) {
        Screen screen = event.getScreen();
        if (!hasEye(screen)) {
            return;
        }

        AbstractContainerScreen<?> container = (AbstractContainerScreen<?>) screen;
        GuiGraphicsExtractor graphics = event.getGuiGraphics();
        Place place = place(container);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, EYE_SLOT, place.x(), place.y(), FRAME_SIZE, FRAME_SIZE);
        if (isOverButton(container, event.getMouseX(), event.getMouseY())) {
            // The hover of a vanilla slot: a translucent white over the 16 pixel interior
            graphics.fill(RenderPipelines.GUI, place.x() + INTERIOR_OFFSET, place.y() + INTERIOR_OFFSET, place.x() + INTERIOR_OFFSET + 16, place.y() + INTERIOR_OFFSET + 16, HOVER_COLOR);
        }
        if (active) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SELECTION, place.x() - 1, place.y() - 1, 24, 23);
        }
    }

    /**
     * The eye cursor is drawn after the deferred tooltips, so it stays on top of everything.
     */
    public static void onRender(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!active || !hasEye(screen)) {
            return;
        }

        Font font = Minecraft.getInstance().font;
        EyeCursor.draw(event.getGuiGraphics(), font, event.getMouseX(), event.getMouseY(), CURSOR_SCALE, PROGRESS.fraction(), label);
    }

    /**
     * In eye mode any click leaves the mode and is consumed, on a slot or not, inside the GUI or not. The click on the button toggles as usual, so
     * it leaves the mode too. Outside eye mode, the left click on the button enters it, and no other click reaches the screen.
     */
    public static void onMouseButtonPressed(ScreenEvent.MouseButtonPressed.Pre event) {
        Screen screen = event.getScreen();
        if (!hasEye(screen)) {
            return;
        }

        AbstractContainerScreen<?> container = (AbstractContainerScreen<?>) screen;
        boolean overButton = isOverButton(container, (int) event.getMouseX(), (int) event.getMouseY());
        boolean consume = active || overButton;
        if (active) {
            reset();
        } else if (overButton && event.getButton() == LEFT_BUTTON) {
            toggle();
        }
        if (consume) {
            event.setCanceled(true);
            swallowRelease = true;
        }
    }

    /**
     * The release of a consumed press is consumed too, so the slot under the mouse never sees a half click.
     */
    public static void onMouseButtonReleased(ScreenEvent.MouseButtonReleased.Pre event) {
        if (swallowRelease && hasEye(event.getScreen())) {
            event.setCanceled(true);
            swallowRelease = false;
        }
    }

    public static void onMouseDragged(ScreenEvent.MouseDragged.Pre event) {
        if (swallowRelease && hasEye(event.getScreen())) {
            event.setCanceled(true);
        }
    }

    /**
     * The item tooltip is replaced by the chain or the hint, drawn with the cursor.
     */
    public static void onGatherTooltip(RenderTooltipEvent.GatherComponents event) {
        if (active && hasEye(Minecraft.getInstance().screen)) {
            event.setCanceled(true);
        }
    }

    public static void onClosing(ScreenEvent.Closing event) {
        reset();
    }

    private static void toggle() {
        active = !active;
        PROGRESS.reset();
        label = null;
    }

    /**
     * Reads the slot under the cursor: the gaze fills the ring on a slot with an unknown stack, and the read is sent once it is full.
     */
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        Screen screen = minecraft.screen;
        if (!active || !hasEye(screen)) {
            PROGRESS.reset();
            label = null;
            return;
        }

        AbstractContainerScreen<?> container = (AbstractContainerScreen<?>) screen;
        Slot slot = container.hoveredSlot;
        ItemStack stack = slot == null ? ItemStack.EMPTY : slot.getItem();
        if (stack.isEmpty()) {
            PROGRESS.reset();
            label = null;
            return;
        }

        label = EyeReader.label(stack);
        if (!EyeReader.needsReading(stack)) {
            PROGRESS.reset();
            return;
        }
        if (PROGRESS.tick(slot)) {
            AbstractContainerMenu menu = container.getMenu();
            int index = menu.slots.indexOf(slot);
            Networking.sendToServer(new MessageSightRead(new SlotTarget(menu.containerId, index)));
        }
    }
}
