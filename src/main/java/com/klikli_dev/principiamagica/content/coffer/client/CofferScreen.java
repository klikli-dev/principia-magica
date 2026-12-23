// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.coffer.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.BuiltinGuiParts;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget.HorizontalAlignment;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget.VerticalAlignment;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.coffer.CofferLayout;
import com.klikli_dev.principiamagica.content.coffer.CofferMenu;
import com.klikli_dev.principiamagica.content.coffer.CofferTier;
import com.klikli_dev.principiamagica.content.golem.client.gui.GolemSlotWidgets;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * The coffer screen, in the golem GUI's style: a panel with the coffer's name in a cartouche, the coffer's slots, and the player inventory on
 * its own panel below. The composition is {@link CofferLayout#width} by {@link CofferLayout#height} for the tier, and the screen centres it.
 */
public class CofferScreen extends AbstractContainerScreen<CofferMenu> {

    public CofferScreen(CofferMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, CofferLayout.width(menu.tier()), CofferLayout.height(menu.tier()));
    }

    @Override
    protected void init() {
        super.init();
        CofferTier tier = this.menu.tier();
        StyleContext style = GuiStyles.context();
        ContentRect screen = new ContentRect(this.leftPos, this.topPos, this.imageWidth, this.imageHeight);

        this.addRenderableWidget(new GuiSpriteWidget(screen.x(), screen.y(), screen.width(), screen.height(), this.sprite(style, "panel")));

        // The player inventory has its own panel, the frame around its slots.
        int inventoryX = this.leftPos + CofferLayout.playerX(tier) - 6;
        int inventoryY = this.topPos + CofferLayout.playerY(tier) - 6;
        int inventoryWidth = CofferLayout.PLAYER_COLUMNS * CofferLayout.SLOT_SIZE + 12;
        int inventoryHeight = CofferLayout.hotbarY(tier) + CofferLayout.SLOT_SIZE + 6 - (CofferLayout.playerY(tier) - 6);
        this.addRenderableWidget(new GuiSpriteWidget(inventoryX, inventoryY, inventoryWidth, inventoryHeight,
                style.sprite(BuiltinGuiParts.PLAYER_INVENTORY_BACKGROUND, GuiStyles.sprite("inventory_panel"))));

        // The name cartouche: the coffer's name, centred on the cartouche sprite.
        this.addRenderableWidget(new LabelWidget(this.leftPos + CofferLayout.MARGIN, this.topPos + CofferLayout.CARTOUCHE_Y,
                this.imageWidth - 2 * CofferLayout.MARGIN, CofferLayout.CARTOUCHE_HEIGHT, () -> this.title)
                .withStyle(style)
                .withBackground(this.sprite(style, "cartouche"))
                .withPadding(CofferLayout.MARGIN, 0)
                .withAlignment(HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE)
                .withMaxLines(1));

        GuiSprite slot = style.sprite(BuiltinGuiParts.PLAYER_SLOT, GuiStyles.sprite("slot"));
        for (Slot menuSlot : this.menu.slots) {
            this.addRenderableWidget(GolemSlotWidgets.background(screen, menuSlot, slot, -1, -1));
        }
    }

    /**
     * Draws no vanilla labels. The coffer's name is in the cartouche, and the inventory has its own panel.
     */
    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    private GuiSprite sprite(StyleContext style, String name) {
        return style.sprite(GuiStyles.part(name), GuiStyles.sprite(name));
    }
}
