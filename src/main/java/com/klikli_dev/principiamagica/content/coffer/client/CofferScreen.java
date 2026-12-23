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
import com.klikli_dev.principiamagica.content.coffer.CofferLayout.Box;
import com.klikli_dev.principiamagica.content.coffer.CofferMenu;
import com.klikli_dev.principiamagica.content.coffer.CofferTier;
import com.klikli_dev.principiamagica.content.golem.client.gui.GolemSlotWidgets;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/**
 * The coffer screen, in the golem GUI's style: the coffer panel with the coffer's name in a title band above the slot grid, and the player
 * inventory on its own panel below it, with a gap between the two. Every rectangle comes from {@link CofferLayout}, the screen centres the
 * composition.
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

        this.addRenderableWidget(this.panel(CofferLayout.gridPanel(tier), this.sprite(style, "panel")));

        // The player inventory has its own panel, the same as the golem screen's.
        GuiSprite inventorySprite = style.sprite(BuiltinGuiParts.PLAYER_INVENTORY_BACKGROUND, GuiStyles.sprite("inventory_panel"));
        this.addRenderableWidget(this.panel(CofferLayout.inventoryPanel(tier), inventorySprite));

        // The name in the title band, centred on the band and cut with an ellipsis if the name is too long for one line.
        Box title = CofferLayout.titleBand(tier);
        this.addRenderableWidget(new LabelWidget(this.leftPos + title.x(), this.topPos + title.y(), title.width(), title.height(), () -> this.title)
                .withStyle(style)
                .withBackground(this.sprite(style, "cartouche"))
                .withPadding(CofferLayout.TITLE_TEXT_PADDING, 0)
                .withAlignment(HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE)
                .withMaxLines(1));

        GuiSprite slot = style.sprite(BuiltinGuiParts.PLAYER_SLOT, GuiStyles.sprite("slot"));
        for (Slot menuSlot : this.menu.slots) {
            this.addRenderableWidget(GolemSlotWidgets.background(screen, menuSlot, slot, -1, -1));
        }
    }

    /**
     * Draws no vanilla labels. The coffer's name is in the title band, and the inventory has its own panel.
     */
    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    /**
     * A click outside both panels is outside the screen. The gap between the panels is outside too, so the screen's outline is the two panels,
     * not the rectangle that holds them.
     */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top) {
        CofferTier tier = this.menu.tier();
        double x = mouseX - left;
        double y = mouseY - top;
        return !CofferLayout.gridPanel(tier).contains(x, y) && !CofferLayout.inventoryPanel(tier).contains(x, y);
    }

    /**
     * The two panels, on the screen. JEI's recipe overlays keep off both, and the gap between them stays free.
     */
    public List<Rect2i> jeiExtraAreas() {
        CofferTier tier = this.menu.tier();
        return List.of(this.screenRect(CofferLayout.gridPanel(tier)), this.screenRect(CofferLayout.inventoryPanel(tier)));
    }

    private Rect2i screenRect(Box box) {
        return new Rect2i(this.leftPos + box.x(), this.topPos + box.y(), box.width(), box.height());
    }

    /**
     * @return a widget that draws the sprite over a rectangle of the layout, on the screen
     */
    private GuiSpriteWidget panel(Box box, GuiSprite sprite) {
        return new GuiSpriteWidget(this.leftPos + box.x(), this.topPos + box.y(), box.width(), box.height(), sprite);
    }

    private GuiSprite sprite(StyleContext style, String name) {
        return style.sprite(GuiStyles.part(name), GuiStyles.sprite(name));
    }
}
