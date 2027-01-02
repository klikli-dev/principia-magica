// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.pouch;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.BuiltinGuiParts;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget.HorizontalAlignment;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget.VerticalAlignment;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.client.gui.ScaledIconButtonWidget;
import com.klikli_dev.principiamagica.content.golem.client.gui.GolemSlotWidgets;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.content.stylus.pouch.LensPouchMenu.Box;
import com.klikli_dev.principiamagica.network.messages.MessagePouchAutoSlip;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/**
 * Screen for the 9-slot Lens Pouch, styled consistently with {@code CofferScreen}: a title band with the Auto-Slip
 * toggle, the slot row, and a separate player inventory panel below with a gap strip between them.
 */
public class LensPouchScreen extends AbstractContainerScreen<LensPouchMenu> {

    private static final int AUTO_SLIP_ICON_SIZE = 12;

    private ScaledIconButtonWidget autoSlipButton;

    public LensPouchScreen(LensPouchMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, LensPouchMenu.WIDTH, LensPouchMenu.HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        StyleContext style = GuiStyles.context();
        ContentRect screen = new ContentRect(this.leftPos, this.topPos, this.imageWidth, this.imageHeight);

        GuiSprite panelSprite = style.sprite(GuiStyles.part("panel"), GuiStyles.sprite("panel"));
        GuiSprite inventorySprite = style.sprite(BuiltinGuiParts.PLAYER_INVENTORY_BACKGROUND, GuiStyles.sprite("inventory_panel"));
        GuiSprite cartoucheSprite = style.sprite(GuiStyles.part("cartouche"), GuiStyles.sprite("cartouche"));
        GuiSprite slotSprite = style.sprite(BuiltinGuiParts.PLAYER_SLOT, GuiStyles.sprite("slot"));

        Box pouchPanel = LensPouchMenu.pouchPanel();
        Box inventoryPanel = LensPouchMenu.inventoryPanel();
        this.addRenderableWidget(new GuiSpriteWidget(this.leftPos + pouchPanel.x(), this.topPos + pouchPanel.y(),
                pouchPanel.width(), pouchPanel.height(), panelSprite));
        this.addRenderableWidget(new GuiSpriteWidget(this.leftPos + inventoryPanel.x(), this.topPos + inventoryPanel.y(),
                inventoryPanel.width(), inventoryPanel.height(), inventorySprite));

        Box title = LensPouchMenu.titleBand();
        this.addRenderableWidget(new LabelWidget(this.leftPos + title.x(), this.topPos + title.y(), title.width(), title.height(),
                () -> this.title)
                .withStyle(style)
                .withBackground(cartoucheSprite)
                .withPadding(LensPouchMenu.TITLE_TEXT_PADDING, 0)
                .withAlignment(HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE)
                .withMaxLines(1));

        Box button = LensPouchMenu.autoSlipButton();
        boolean autoSlip = LensPouchItem.isAutoSlip(this.menu.pouchStack());
        Component tooltip = autoSlipTooltip(autoSlip);
        this.autoSlipButton = new ScaledIconButtonWidget(
                this.leftPos + button.x(), this.topPos + button.y(), button.width(),
                GuiStyles.sprite("icon_auto_slip"), AUTO_SLIP_ICON_SIZE, 0, 0,
                GuiStyles.sprite("icon_auto_slip").width(), GuiStyles.sprite("icon_auto_slip").height(),
                tooltip, this::toggleAutoSlip);
        this.autoSlipButton.setSelected(autoSlip);
        this.autoSlipButton.withStyle(style);
        this.addRenderableWidget(this.autoSlipButton);

        for (Slot menuSlot : this.menu.slots) {
            this.addRenderableWidget(GolemSlotWidgets.background(screen, menuSlot, slotSprite, -1, -1));
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        boolean autoSlip = LensPouchItem.isAutoSlip(this.menu.pouchStack());
        this.autoSlipButton.setSelected(autoSlip);
        this.autoSlipButton.setTooltip(Tooltip.create(autoSlipTooltip(autoSlip)));
    }

    private void toggleAutoSlip() {
        boolean next = !LensPouchItem.isAutoSlip(this.menu.pouchStack());
        Networking.sendToServer(new MessagePouchAutoSlip(next));
    }

    private static Component autoSlipTooltip(boolean autoSlip) {
        return Component.translatable(autoSlip
                ? "tooltip.principiamagica.lens_pouch.auto_slip_on"
                : "tooltip.principiamagica.lens_pouch.auto_slip_off");
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top) {
        return !LensPouchMenu.contains(mouseX - left, mouseY - top);
    }

    private Rect2i screenRect(Box box) {
        return new Rect2i(this.leftPos + box.x(), this.topPos + box.y(), box.width(), box.height());
    }

    /**
     * The pouch panel, the gap strip and the inventory panel, on the screen, following CofferScreen so JEI overlays
     * keep off all of them.
     */
    public List<Rect2i> jeiExtraAreas() {
        return List.of(
                this.screenRect(LensPouchMenu.pouchPanel()),
                this.screenRect(LensPouchMenu.gapStrip()),
                this.screenRect(LensPouchMenu.inventoryPanel()));
    }
}
