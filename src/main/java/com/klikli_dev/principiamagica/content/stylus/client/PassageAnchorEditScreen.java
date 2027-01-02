// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget.HorizontalAlignment;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget.VerticalAlignment;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.client.gui.SealSearchField;
import com.klikli_dev.principiamagica.client.gui.StyledTextButton;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorColor;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorEditLayout;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorEditLayout.Box;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorIcon;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchors;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageUpdatePassageAnchor;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

import java.util.OptionalInt;

/**
 * Editor screen for a Travel Anchor's custom name, icon and colour. Opened by plain right-click on the anchor block.
 * Fits inside 320x240 scaled, does not pause the game, saves on Done/Enter (when colour input is valid), discards on
 * Escape/Cancel, and closes automatically if the anchor is removed or the player moves out of reach.
 */
public class PassageAnchorEditScreen extends Screen {

    private static final int ICON_TINT_DEFAULT = 0xFFF6E2B8;
    private static final int HIGHLIGHT_BG = 0x44EBAC26;
    private static final int HIGHLIGHT_BORDER = GuiStyles.GOLD;
    private static final int HOVER_BG = 0x26F6E2B8;
    private static final int ERROR_BORDER = GuiStyles.MISSING_COLOR;
    private static final int HEX_INVALID_TEXT = 0xFFFF6666;
    private static final int HEX_VALID_TEXT = GuiStyles.TEXT_ON_DARK;

    private final BlockPos anchorPos;
    private String nameText;
    private PassageAnchorIcon selectedIcon;
    private int selectedColor;
    private String hexText;
    private boolean hexValid = true;
    private boolean updatingHexField;
    private int leftPos;
    private int topPos;
    private @Nullable SealSearchField nameField;
    private @Nullable SealSearchField hexField;
    private @Nullable StyledTextButton doneButton;
    private @Nullable StyledTextButton resetColorButton;
    private boolean initializedFocus;

    public PassageAnchorEditScreen(BlockPos anchorPos) {
        super(Component.translatable("gui.principiamagica.anchor_edit.title"));
        this.anchorPos = anchorPos.immutable();
        this.nameText = ClientPassageAnchors.name(this.anchorPos);
        this.selectedIcon = ClientPassageAnchors.iconEnum(this.anchorPos);
        this.selectedColor = ClientPassageAnchors.color(this.anchorPos);
        this.hexText = PassageAnchorColor.formatHex(this.selectedColor);
    }

    public static void open(BlockPos pos) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof PassageAnchorEditScreen) {
            return;
        }
        minecraft.setScreen(new PassageAnchorEditScreen(pos));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - PassageAnchorEditLayout.PANEL_WIDTH) / 2;
        this.topPos = (this.height - PassageAnchorEditLayout.PANEL_HEIGHT) / 2;

        StyleContext style = GuiStyles.context();
        GuiSprite panelSprite = style.sprite(GuiStyles.part("panel"), GuiStyles.sprite("panel"));
        GuiSprite insetSprite = style.sprite(GuiStyles.part("inset"), GuiStyles.sprite("inset"));
        GuiSprite cartoucheSprite = style.sprite(GuiStyles.part("cartouche"), GuiStyles.sprite("cartouche"));

        Box panel = PassageAnchorEditLayout.panel();
        this.addRenderableWidget(new GuiSpriteWidget(
                this.leftPos + panel.x(), this.topPos + panel.y(), panel.width(), panel.height(), panelSprite));

        // Centred title on the mod's cartouche background
        Box titleBox = PassageAnchorEditLayout.titleBand();
        this.addRenderableWidget(new LabelWidget(
                this.leftPos + titleBox.x(), this.topPos + titleBox.y(), titleBox.width(), titleBox.height(),
                () -> this.title)
                .withStyle(style)
                .withBackground(cartoucheSprite)
                .withPadding(PassageAnchorEditLayout.TITLE_TEXT_PADDING, 0)
                .withAlignment(HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE)
                .withMaxLines(1));

        // Name field
        Box nameBox = PassageAnchorEditLayout.nameField();
        SealSearchField field = new SealSearchField(
                this.leftPos + nameBox.x(), this.topPos + nameBox.y(), nameBox.width(), nameBox.height(),
                Component.translatable("gui.principiamagica.anchor_edit.name"));
        field.setHint(PassageAnchors.displayName(this.anchorPos, ""));
        field.setMaxLength(PassageAnchors.MAX_NAME_LENGTH);
        field.setValue(this.nameText);
        field.setResponder(value -> this.nameText = value);
        if (!this.initializedFocus) {
            field.moveCursorToEnd(false);
            field.setHighlightPos(0);
            this.initializedFocus = true;
        }
        this.nameField = this.addRenderableWidget(field);

        // Preview inset
        Box previewBox = PassageAnchorEditLayout.previewInset();
        this.addRenderableWidget(new GuiSpriteWidget(
                this.leftPos + previewBox.x(), this.topPos + previewBox.y(), previewBox.width(), previewBox.height(),
                insetSprite));

        // Icon grid inset
        Box gridInset = PassageAnchorEditLayout.iconGridInset();
        this.addRenderableWidget(new GuiSpriteWidget(
                this.leftPos + gridInset.x(), this.topPos + gridInset.y(), gridInset.width(), gridInset.height(),
                insetSprite));

        // Colour inset
        Box colorInset = PassageAnchorEditLayout.colorInset();
        this.addRenderableWidget(new GuiSpriteWidget(
                this.leftPos + colorInset.x(), this.topPos + colorInset.y(), colorInset.width(), colorInset.height(),
                insetSprite));

        // Hex input field
        Box hexBox = PassageAnchorEditLayout.hexField();
        SealSearchField hex = new SealSearchField(
                this.leftPos + hexBox.x(), this.topPos + hexBox.y(), hexBox.width(), hexBox.height(),
                Component.translatable("gui.principiamagica.anchor_edit.color"));
        hex.setHint(Component.literal(PassageAnchorColor.formatHex(PassageAnchorColor.DEFAULT)));
        hex.setMaxLength(7);
        hex.setValue(this.hexText);
        hex.setResponder(this::onHexChanged);
        this.hexField = this.addRenderableWidget(hex);

        // Default colour reset button
        Box resetBox = PassageAnchorEditLayout.resetColorButton();
        this.resetColorButton = this.addRenderableWidget(new StyledTextButton(
                this.leftPos + resetBox.x(), this.topPos + resetBox.y(), resetBox.width(), resetBox.height(),
                Component.translatable("gui.principiamagica.anchor_edit.color.default"),
                () -> this.selectColor(PassageAnchorColor.DEFAULT)));
        this.resetColorButton.setTooltip(Tooltip.create(
                Component.translatable("gui.principiamagica.anchor_edit.color.default_tooltip")));

        // Done / Cancel buttons in the Principia GUI style
        Box doneBox = PassageAnchorEditLayout.doneButton();
        Box cancelBox = PassageAnchorEditLayout.cancelButton();
        this.doneButton = this.addRenderableWidget(new StyledTextButton(
                this.leftPos + doneBox.x(), this.topPos + doneBox.y(), doneBox.width(), doneBox.height(),
                CommonComponents.GUI_DONE, this::saveAndClose));
        this.addRenderableWidget(new StyledTextButton(
                this.leftPos + cancelBox.x(), this.topPos + cancelBox.y(), cancelBox.width(), cancelBox.height(),
                CommonComponents.GUI_CANCEL, this::onClose));

        this.updateColorControls();
        this.setInitialFocus(this.nameField);
        this.setFocused(this.nameField);
    }

    private void onHexChanged(String value) {
        this.hexText = value;
        if (this.updatingHexField) {
            return;
        }
        OptionalInt parsed = PassageAnchorColor.parseHex(value);
        if (parsed.isPresent()) {
            this.selectedColor = parsed.getAsInt();
            this.hexValid = true;
        } else {
            this.hexValid = false;
        }
        this.updateColorControls();
    }

    private void selectColor(int rgb) {
        this.selectedColor = PassageAnchorColor.normalize(rgb);
        this.hexText = PassageAnchorColor.formatHex(this.selectedColor);
        this.hexValid = true;
        if (this.hexField != null) {
            this.updatingHexField = true;
            try {
                this.hexField.setValue(this.hexText);
            } finally {
                this.updatingHexField = false;
            }
        }
        this.updateColorControls();
    }

    private void updateColorControls() {
        if (this.hexField != null) {
            this.hexField.setTextColor(this.hexValid ? HEX_VALID_TEXT : HEX_INVALID_TEXT);
            this.hexField.setTooltip(this.hexValid ? null : Tooltip.create(
                    Component.translatable("gui.principiamagica.anchor_edit.color.invalid")));
        }
        if (this.doneButton != null) {
            this.doneButton.active = this.hexValid;
            this.doneButton.setTooltip(this.hexValid ? null : Tooltip.create(
                    Component.translatable("gui.principiamagica.anchor_edit.color.invalid")));
        }
        if (this.resetColorButton != null) {
            this.resetColorButton.active = !this.hexValid || !PassageAnchorColor.isDefault(this.selectedColor);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.isStillValid()) {
            this.onClose();
        }
    }

    private boolean isStillValid() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null) {
            return false;
        }
        if (!level.isLoaded(this.anchorPos) || !level.getBlockState(this.anchorPos).is(BlockRegistry.TRAVEL_ANCHOR.get())) {
            return false;
        }
        return player.isWithinBlockInteractionRange(this.anchorPos, 1.0);
    }

    private void saveAndClose() {
        if (!this.hexValid) {
            return;
        }
        String sanitized = PassageAnchors.sanitizeName(this.nameText);
        Networking.sendToServer(new MessageUpdatePassageAnchor(
                this.anchorPos, sanitized, this.selectedIcon.id(), this.selectedColor));
        this.onClose();
    }

    private @Nullable PassageAnchorIcon iconAt(double mouseX, double mouseY) {
        double localX = mouseX - this.leftPos;
        double localY = mouseY - this.topPos;
        Box grid = PassageAnchorEditLayout.iconGrid();
        if (!grid.contains(localX, localY)) {
            return null;
        }
        int col = (int) ((localX - grid.x()) / PassageAnchorEditLayout.CELL_SIZE);
        int row = (int) ((localY - grid.y()) / PassageAnchorEditLayout.CELL_SIZE);
        int index = row * PassageAnchorEditLayout.GRID_COLS + col;
        PassageAnchorIcon[] values = PassageAnchorIcon.values();
        return index >= 0 && index < values.length ? values[index] : null;
    }

    private @Nullable DyeColor dyeAt(double mouseX, double mouseY) {
        double localX = mouseX - this.leftPos;
        double localY = mouseY - this.topPos;
        DyeColor[] dyes = DyeColor.values();
        for (int i = 0; i < dyes.length; i++) {
            if (PassageAnchorEditLayout.dyeSwatch(i).contains(localX, localY)) {
                return dyes[i];
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            PassageAnchorIcon clickedIcon = this.iconAt(event.x(), event.y());
            if (clickedIcon != null) {
                this.selectedIcon = clickedIcon;
                if (this.nameField != null) {
                    this.setFocused(this.nameField);
                }
                return true;
            }
            DyeColor clickedDye = this.dyeAt(event.x(), event.y());
            if (clickedDye != null) {
                this.selectColor(PassageAnchorColor.ofDye(clickedDye));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_ESCAPE) {
            this.onClose();
            return true;
        }
        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            if (this.hexValid && this.getFocused() != this.resetColorButton) {
                this.saveAndClose();
                return true;
            }
        }
        if (this.nameField != null && this.getFocused() == this.nameField) {
            this.nameField.keyPressed(event);
            return true;
        }
        if (this.hexField != null && this.getFocused() == this.hexField) {
            this.hexField.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x55000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        Font font = this.font;

        this.renderPreview(graphics, font);
        PassageAnchorIcon hoveredIcon = this.renderIconGrid(graphics, mouseX, mouseY);
        DyeColor hoveredDye = this.renderColorSection(graphics, mouseX, mouseY);

        if (hoveredIcon != null) {
            graphics.setTooltipForNextFrame(font, hoveredIcon.displayName(), mouseX, mouseY);
        } else if (hoveredDye != null) {
            graphics.setTooltipForNextFrame(font, PassageAnchorColor.dyeName(hoveredDye), mouseX, mouseY);
        }
    }

    private void renderPreview(GuiGraphicsExtractor graphics, Font font) {
        Box preview = PassageAnchorEditLayout.previewInset();
        int px = this.leftPos + preview.x();
        int py = this.topPos + preview.y();

        int badgeSize = PassageAnchorEditLayout.PREVIEW_BADGE_SIZE;
        int badgeX = px + 4;
        int badgeY = py + (preview.height() - badgeSize) / 2;
        int badgeBg = PassageAnchorColor.badgeBackground(this.selectedColor);
        int badgeBorder = PassageAnchorColor.contrastBorder(this.selectedColor);
        drawBorderedBox(graphics, badgeX, badgeY, badgeSize, badgeSize, badgeBg, badgeBorder);

        int iconOffset = (badgeSize - PassageAnchorEditLayout.ICON_SIZE) / 2;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, this.selectedIcon.sprite(),
                badgeX + iconOffset, badgeY + iconOffset,
                PassageAnchorEditLayout.ICON_SIZE, PassageAnchorEditLayout.ICON_SIZE,
                ARGB.opaque(this.selectedColor));

        Component previewName = PassageAnchors.displayName(this.anchorPos, PassageAnchors.sanitizeName(this.nameText));
        int textX = badgeX + badgeSize + 6;
        int maxTextWidth = Math.max(8, px + preview.width() - 6 - textX);
        String shown = ellipsize(font, previewName.getString(), maxTextWidth);
        graphics.text(font, shown, textX, py + (preview.height() - font.lineHeight) / 2,
                GuiStyles.TEXT_PRIMARY, false);
    }

    private @Nullable PassageAnchorIcon renderIconGrid(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        PassageAnchorIcon[] icons = PassageAnchorIcon.values();
        PassageAnchorIcon hovered = this.iconAt(mouseX, mouseY);
        int selectedTint = ARGB.opaque(this.selectedColor);
        int iconPad = (PassageAnchorEditLayout.CELL_SIZE - PassageAnchorEditLayout.ICON_SIZE) / 2;
        for (int i = 0; i < icons.length; i++) {
            PassageAnchorIcon icon = icons[i];
            Box cell = PassageAnchorEditLayout.iconCell(i);
            int cellX = this.leftPos + cell.x();
            int cellY = this.topPos + cell.y();
            boolean selected = icon == this.selectedIcon;
            if (selected) {
                int bg = PassageAnchorColor.badgeBackground(this.selectedColor);
                drawBorderedBox(graphics, cellX, cellY, cell.width(), cell.height(), bg, HIGHLIGHT_BORDER);
            } else if (icon == hovered) {
                graphics.fill(cellX, cellY, cellX + cell.width(), cellY + cell.height(), HOVER_BG);
            }
            int tint = selected ? selectedTint : ICON_TINT_DEFAULT;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, icon.sprite(),
                    cellX + iconPad, cellY + iconPad,
                    PassageAnchorEditLayout.ICON_SIZE, PassageAnchorEditLayout.ICON_SIZE, tint);
        }
        return hovered;
    }

    private @Nullable DyeColor renderColorSection(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Error outline around invalid hex field
        if (!this.hexValid) {
            Box hexBox = PassageAnchorEditLayout.hexField();
            drawOutline(graphics, this.leftPos + hexBox.x() - 1, this.topPos + hexBox.y() - 1,
                    hexBox.width() + 2, hexBox.height() + 2, ERROR_BORDER);
        }

        // Live preview swatch next to the hex field
        Box swatchBox = PassageAnchorEditLayout.colorPreviewSwatch();
        int sx = this.leftPos + swatchBox.x();
        int sy = this.topPos + swatchBox.y();
        int swatchBorder = this.hexValid ? PassageAnchorColor.contrastBorder(this.selectedColor) : ERROR_BORDER;
        drawBorderedBox(graphics, sx, sy, swatchBox.width(), swatchBox.height(),
                ARGB.opaque(this.selectedColor), swatchBorder);

        // 16 vanilla DyeColor swatches
        DyeColor[] dyes = DyeColor.values();
        DyeColor hoveredDye = this.dyeAt(mouseX, mouseY);
        DyeColor matchedDye = this.hexValid ? PassageAnchorColor.matchingDye(this.selectedColor) : null;
        for (int i = 0; i < dyes.length; i++) {
            DyeColor dye = dyes[i];
            Box box = PassageAnchorEditLayout.dyeSwatch(i);
            int x = this.leftPos + box.x();
            int y = this.topPos + box.y();
            int rgb = PassageAnchorColor.ofDye(dye);
            boolean selected = dye == matchedDye;
            int border;
            if (selected) {
                border = HIGHLIGHT_BORDER;
            } else if (dye == hoveredDye) {
                border = 0xFFFFFFFF;
            } else {
                border = 0x881A0E0A;
            }
            drawBorderedBox(graphics, x, y, box.width(), box.height(), ARGB.opaque(rgb), border);
        }
        return hoveredDye;
    }

    private static void drawBorderedBox(GuiGraphicsExtractor graphics, int x, int y, int w, int h,
                                        int fill, int border) {
        graphics.fill(x, y, x + w, y + h, fill);
        drawOutline(graphics, x, y, w, h, border);
    }

    private static void drawOutline(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y, x + 1, y + h, color);
        graphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static String ellipsize(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "\u2026";
        int ellipsisWidth = font.width(ellipsis);
        if (maxWidth <= ellipsisWidth) {
            return font.plainSubstrByWidth(ellipsis, maxWidth);
        }
        return font.plainSubstrByWidth(text, maxWidth - ellipsisWidth) + ellipsis;
    }
}
