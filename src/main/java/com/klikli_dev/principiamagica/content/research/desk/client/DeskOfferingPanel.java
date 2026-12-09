// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk.client;

import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.research.desk.DeskActions;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout.Rect;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskMenu;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusData;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusItem;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageScribesDeskAction;
import net.minecraft.client.gui.Font;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * The offering panel of the Scribe's Desk: the ghost of the papyrus slot while it is empty, the offering slot's ghost, and the action button beside
 * the offering slot. The button shows the action the offering decides on, see {@link DeskActions}, with the exact consequence as its tooltip,
 * or why it is idle. A click on the button sends the action to the server.
 */
final class DeskOfferingPanel {

    private static final Rect ACTION = new Rect(ScribesDeskLayout.ACTION_X, ScribesDeskLayout.ACTION_Y, ScribesDeskLayout.ACTION_SIZE,
            ScribesDeskLayout.ACTION_SIZE);

    private final Font font;
    private final ScribesDeskMenu menu;
    private final DeskState state;
    private final GuiSprite button;
    private final GuiSprite buttonHover;
    private final GuiSprite buttonDisabled;

    DeskOfferingPanel(Font font, ScribesDeskMenu menu, DeskState state) {
        this.font = font;
        this.menu = menu;
        this.state = state;
        StyleContext style = GuiStyles.context();
        this.button = DeskSprites.fromStyle(style, "button");
        this.buttonHover = DeskSprites.fromStyle(style, "button_hover");
        this.buttonDisabled = DeskSprites.fromStyle(style, "button_disabled");
    }

    /**
     * Draws the papyrus's ghost while the papyrus slot is empty, and with a papyrus, the offering slot's ghost and the action button, with its tooltip.
     * The offering slot is only there with a papyrus, like the offering frame, see the screen.
     */
    void draw(GuiGraphicsExtractor graphics, DeskPointer pointer) {
        // The empty papyrus slot shows its ghost at the item position, the same origin an item in the slot is drawn at.
        if (this.menu.getSlot(0).getItem().isEmpty()) {
            DeskSprites.SLOT_SESHTA_GHOST.extractRenderState(graphics, ScribesDeskLayout.PAPYRUS_X, ScribesDeskLayout.PAPYRUS_Y, 16, 16);
        }

        // Without a papyrus the offering slot, its ghost and the action button are not there.
        if (!this.menu.hasPapyrus()) {
            return;
        }

        ItemStack offering = this.menu.offering();
        if (offering.isEmpty()) {
            DeskSprites.SLOT_OFFERING.extractRenderState(graphics, ScribesDeskLayout.OFFERING_X, ScribesDeskLayout.OFFERING_Y, 16, 16);
        }

        DeskActions.Mode mode = DeskActions.modeOf(offering);
        boolean idle = isIdle(mode);
        // A probe needs the selected gap, so the button is disabled without one, and says why. A seal probes every open gap, so it needs none.
        boolean noGap = this.state.selectedGap() < 0 && mode != DeskActions.Mode.SEAL;
        // A repeat probe is refused on the server and consumes nothing, so the button shows disabled and says so here too.
        boolean repeat = !idle && !noGap && this.alreadyProbed(offering, mode);
        boolean hovered = pointer.over(ACTION);
        GuiSprite background = idle || noGap || repeat ? this.buttonDisabled : hovered ? this.buttonHover : this.button;
        background.extractRenderState(graphics, ACTION.x(), ACTION.y(), ACTION.width(), ACTION.height());
        icon(mode).extractRenderState(graphics, ACTION.x() + 2, ACTION.y() + 2, 16, 16);

        if (hovered) {
            Component tooltip = repeat ? repeatTooltip(mode, offering)
                    : !idle && noGap ? Component.translatable("tooltip.principiamagica.scribes_desk.select_gap") : actionTooltip(mode, offering);
            graphics.setTooltipForNextFrame(this.font, List.of(tooltip), Optional.empty(), pointer.mouseX(), pointer.mouseY());
        }
    }

    /**
     * A click on the action button performs its action: the offering is sacrificed, poured or sealed on the server, if the button is active.
     *
     * @return true if the click is on the action button, whether or not it is active.
     */
    boolean click(double x, double y) {
        if (!ScribesDeskLayout.contains(ACTION, x, y)) {
            return false;
        }
        DeskActions.Mode mode = DeskActions.modeOf(this.menu.offering());
        if (this.menu.hasPapyrus() && !isIdle(mode) && (this.state.selectedGap() >= 0 || mode == DeskActions.Mode.SEAL)
                && !this.alreadyProbed(this.menu.offering(), mode)) {
            Networking.sendToServer(MessageScribesDeskAction.act(this.state.selectedGap()));
        }
        return true;
    }

    /**
     * @return true if the offering would only repeat a probe already made on the selected gap, see {@link DeskActions#alreadyProbed}. The
     *         client computes it to disable the button; the server refuses the repeat either way.
     */
    private boolean alreadyProbed(ItemStack offering, DeskActions.Mode mode) {
        int gap = this.state.selectedGap();
        if (gap < 0) {
            return false;
        }
        Optional<SeshtaPapyrusData> data = SeshtaPapyrusItem.data(this.menu.getSlot(0).getItem());
        if (data.isEmpty()) {
            return false;
        }
        return switch (mode) {
            case SACRIFICE -> Offerings.get(offering)
                    .map(principle -> DeskActions.alreadyProbed(data.get(), gap, BuiltInRegistries.ITEM.getKey(offering.getItem()), principle.chain()))
                    .orElse(false);
            // A pour that fits at the gap fills it, even over a sacrifice probe of the same principles, and the client cannot see the fit:
            // it only disables a pour a pour already probed. The server refuses the rest, see DeskActions.alreadyProbed.
            case POUR -> DeskActions.pouredChain(offering)
                    .map(chain -> DeskActions.alreadyPouredOn(data.get(), gap, chain))
                    .orElse(false);
            default -> false;
        };
    }

    private static Component repeatTooltip(DeskActions.Mode mode, ItemStack offering) {
        return mode == DeskActions.Mode.POUR
                ? Component.translatable("tooltip.principiamagica.scribes_desk.already_tried_chain")
                : Component.translatable("tooltip.principiamagica.scribes_desk.already_tried", offering.getHoverName());
    }

    private static boolean isIdle(DeskActions.Mode mode) {
        return mode != DeskActions.Mode.SACRIFICE && mode != DeskActions.Mode.POUR && mode != DeskActions.Mode.SEAL;
    }

    private static GuiSprite icon(DeskActions.Mode mode) {
        return switch (mode) {
            case SACRIFICE -> DeskSprites.ACTION_SACRIFICE;
            case POUR -> DeskSprites.ACTION_POUR;
            case SEAL -> DeskSprites.ACTION_SEAL;
            default -> DeskSprites.ACTION_IDLE;
        };
    }

    /**
     * The tooltip of the action button: the exact consequence of the action, or why it is idle.
     */
    private static Component actionTooltip(DeskActions.Mode mode, ItemStack offering) {
        return switch (mode) {
            case SACRIFICE -> Component.translatable("tooltip.principiamagica.scribes_desk.sacrifice", offering.getHoverName());
            case POUR -> Component.translatable("tooltip.principiamagica.scribes_desk.pour",
                    DeskActions.pouredChain(offering).map(Chain::text).orElse(Chain.EMPTY.text()));
            case IDLE_EMPTY -> Component.translatable("tooltip.principiamagica.scribes_desk.idle_empty");
            case IDLE_PROFANE -> Component.translatable("tooltip.principiamagica.scribes_desk.idle_profane", offering.getHoverName());
            case IDLE_EMPTY_PHIAL -> Component.translatable("tooltip.principiamagica.scribes_desk.idle_empty_phial");
            case SEAL -> Component.translatable("tooltip.principiamagica.scribes_desk.seal");
            case IDLE_SPENT_SEAL -> Component.translatable("tooltip.principiamagica.scribes_desk.idle_spent_seal");
        };
    }
}
