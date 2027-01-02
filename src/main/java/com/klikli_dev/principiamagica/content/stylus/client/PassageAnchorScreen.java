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
import com.klikli_dev.codedefinedgui.api.widget.ScrollListWidget;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.client.gui.SealSearchField;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorColor;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorData;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorEvents;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorIcon;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorList;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchors;
import com.klikli_dev.principiamagica.content.stylus.world.PassageTeleport;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessagePassageAnchorTeleport;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Compact chooser screen for Travel Anchors, opened with Shift+Right-Click while holding the Lens of Passage in Solar
 * mode or with empty hands while standing on an anchor. Styled with the mod's clay-tablet/faience GUI toolkit.
 */
public class PassageAnchorScreen extends Screen {

    public enum Mode {
        STYLUS,
        STANDALONE
    }

    public static final int PANEL_WIDTH = 200;
    public static final int PANEL_HEIGHT = 196;
    private static final int PANEL_BORDER = 8;
    private static final int PADDING = 12;
    private static final int TITLE_Y = PANEL_BORDER + 4;
    private static final int TITLE_HEIGHT = 16;
    private static final int TITLE_TEXT_PADDING = 6;
    private static final int SEARCH_Y = TITLE_Y + TITLE_HEIGHT + 5;
    private static final int SEARCH_HEIGHT = 14;
    private static final int INSET_Y = SEARCH_Y + SEARCH_HEIGHT + 5;
    private static final int INSET_HEIGHT = PANEL_HEIGHT - INSET_Y - PADDING;
    private static final int LIST_INSET = 2;
    private static final int ROW_HEIGHT = 22;
    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 4;
    private static final int ICON_TINT_DISABLED = 0x889C7F69;
    private static final int HIGHLIGHT_BG = 0x44EBAC26;
    private static final int HIGHLIGHT_BORDER = 0xAAEBAC26;

    private final Mode mode;
    private int leftPos;
    private int topPos;
    private String searchText = "";
    private int highlightedIndex;
    private boolean hasAnyOtherAnchors;
    private int lastRevision = -1;
    private @Nullable Vec3 lastOrigin;
    private int lastLight = -1;
    private @Nullable StylusCollet lastCollet;
    private List<PassageAnchorList.Entry> entries = List.of();
    private @Nullable SealSearchField searchField;
    private @Nullable ScrollListWidget<PassageAnchorList.Entry> listWidget;

    public PassageAnchorScreen(Mode mode) {
        super(Component.translatable("gui.principiamagica.passage.title"));
        this.mode = mode;
    }

    public static void open(Mode mode) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof PassageAnchorScreen) {
            return;
        }
        minecraft.setScreen(new PassageAnchorScreen(mode));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - PANEL_WIDTH) / 2;
        this.topPos = (this.height - PANEL_HEIGHT) / 2;

        StyleContext style = GuiStyles.context();
        GuiSprite cartoucheSprite = style.sprite(GuiStyles.part("cartouche"), GuiStyles.sprite("cartouche"));
        this.addRenderableWidget(new GuiSpriteWidget(this.leftPos, this.topPos, PANEL_WIDTH, PANEL_HEIGHT,
                GuiStyles.sprite("panel")));

        int innerWidth = PANEL_WIDTH - 2 * PADDING;
        int innerX = this.leftPos + PADDING;

        this.addRenderableWidget(new LabelWidget(innerX, this.topPos + TITLE_Y, innerWidth, TITLE_HEIGHT,
                () -> this.title)
                .withStyle(style)
                .withBackground(cartoucheSprite)
                .withPadding(TITLE_TEXT_PADDING, 0)
                .withAlignment(HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE)
                .withMaxLines(1));

        SealSearchField search = new SealSearchField(innerX, this.topPos + SEARCH_Y, innerWidth, SEARCH_HEIGHT,
                Component.translatable("gui.principiamagica.passage.search"));
        search.setHint(Component.translatable("gui.principiamagica.passage.search"));
        search.setMaxLength(PassageAnchors.MAX_NAME_LENGTH);
        search.setValue(this.searchText);
        search.setResponder(this::onSearchChanged);
        this.searchField = this.addRenderableWidget(search);

        int insetY = this.topPos + INSET_Y;
        this.addRenderableWidget(new GuiSpriteWidget(innerX, insetY, innerWidth, INSET_HEIGHT,
                GuiStyles.sprite("inset")));

        int listX = innerX + LIST_INSET;
        int listY = insetY + LIST_INSET;
        int listWidth = innerWidth - 2 * LIST_INSET;
        int listHeight = INSET_HEIGHT - 2 * LIST_INSET;

        this.listWidget = this.addRenderableWidget(new ScrollListWidget<PassageAnchorList.Entry>(
                listX, listY, listWidth, listHeight, ROW_HEIGHT,
                this::drawRow,
                this::onRowClicked)
                .withStyle(style)
                .withTooltips(this::rowTooltip)
                .withNarration(entry -> Component.literal(entry.name())));

        this.refreshEntries(true);
        this.setInitialFocus(this.searchField);
        this.setFocused(this.searchField);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.isStillValid()) {
            this.onClose();
            return;
        }
        if (this.needsRefresh()) {
            this.refreshEntries(false);
        }
    }

    private boolean isStillValid() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null) {
            return false;
        }
        return switch (this.mode) {
            case STYLUS -> PassageAnchors.hasSolarPassage(player);
            case STANDALONE -> PassageAnchorEvents.hasEmptyHands(player) && PassageAnchors.isStandingOnAnchor(level, player);
        };
    }

    private boolean needsRefresh() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return false;
        }
        if (ClientPassageAnchors.revision() != this.lastRevision) {
            return true;
        }
        if (this.lastOrigin == null || player.position().distanceToSqr(this.lastOrigin) > 0.25) {
            return true;
        }
        if (this.mode == Mode.STYLUS) {
            ItemStack stylus = CastingStylusData.heldStylus(player);
            if (stylus == null) {
                return true;
            }
            if (CastingStylusData.solarLight(stylus) != this.lastLight
                    || CastingStylusData.collet(stylus) != this.lastCollet) {
                return true;
            }
        }
        return false;
    }

    private void onSearchChanged(String text) {
        this.searchText = text;
        this.highlightedIndex = 0;
        this.refreshEntries(false);
    }

    private void refreshEntries(boolean resetHighlight) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null || this.listWidget == null) {
            return;
        }

        Vec3 origin = player.position();
        BlockPos exclude = PassageAnchors.standingAnchorPos(level, player);
        List<PassageAnchorData.AnchorEntry> all = ClientPassageAnchors.entries();
        this.hasAnyOtherAnchors = false;
        for (PassageAnchorData.AnchorEntry entry : all) {
            if (exclude == null || !entry.pos().equals(exclude)) {
                this.hasAnyOtherAnchors = true;
                break;
            }
        }

        StylusCollet collet = null;
        int light = 0;
        double maxRange = PassageTeleport.STANDALONE_LIST_RANGE;
        if (this.mode == Mode.STYLUS) {
            ItemStack stylus = CastingStylusData.heldStylus(player);
            if (stylus != null) {
                collet = CastingStylusData.collet(stylus);
                light = CastingStylusData.solarLight(stylus);
                maxRange = PassageTeleport.listRange(collet);
            }
        }

        this.lastRevision = ClientPassageAnchors.revision();
        this.lastOrigin = origin;
        this.lastLight = light;
        this.lastCollet = collet;

        this.entries = PassageAnchorList.build(
                all, origin, exclude, this.searchText, maxRange, collet, light, player.isCreative(),
                anchor -> PassageAnchors.displayName(anchor.pos(), anchor.name()).getString());
        this.listWidget.setEntries(this.entries);

        if (this.entries.isEmpty()) {
            this.highlightedIndex = -1;
        } else if (resetHighlight || this.highlightedIndex < 0) {
            this.highlightedIndex = 0;
        } else {
            this.highlightedIndex = Math.clamp(this.highlightedIndex, 0, this.entries.size() - 1);
        }
    }

    private void onRowClicked(PassageAnchorList.Entry entry) {
        if (!entry.reachable()) {
            return;
        }
        this.teleportTo(entry);
    }

    private void teleportTo(PassageAnchorList.Entry entry) {
        Networking.sendToServer(new MessagePassageAnchorTeleport(entry.pos()));
        this.onClose();
    }

    private void activateHighlighted() {
        if (this.entries.isEmpty()) {
            return;
        }
        int index = this.highlightedIndex >= 0 && this.highlightedIndex < this.entries.size()
                ? this.highlightedIndex
                : 0;
        PassageAnchorList.Entry entry = this.entries.get(index);
        if (entry.reachable()) {
            this.teleportTo(entry);
        }
    }

    private void moveHighlight(int delta) {
        if (this.entries.isEmpty()) {
            return;
        }
        int next = this.highlightedIndex < 0
                ? (delta >= 0 ? 0 : this.entries.size() - 1)
                : Math.clamp(this.highlightedIndex + delta, 0, this.entries.size() - 1);
        this.highlightedIndex = next;
        if (this.listWidget != null) {
            this.listWidget.scrollBy(delta * ROW_HEIGHT);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_ESCAPE) {
            this.onClose();
            return true;
        }
        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            this.activateHighlighted();
            return true;
        }
        if (key == InputConstants.KEY_DOWN) {
            this.moveHighlight(1);
            return true;
        }
        if (key == InputConstants.KEY_UP) {
            this.moveHighlight(-1);
            return true;
        }
        if (this.searchField != null) {
            this.setFocused(this.searchField);
            this.searchField.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.listWidget != null && this.listWidget.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Subtle dimming without pausing or blurring away the world context.
        graphics.fill(0, 0, this.width, this.height, 0x55000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        Font font = this.font;

        if (this.entries.isEmpty()) {
            Component empty = Component.translatable(this.hasAnyOtherAnchors
                    ? "gui.principiamagica.passage.no_matches"
                    : "gui.principiamagica.passage.empty");
            int textWidth = font.width(empty);
            int insetX = this.leftPos + PADDING;
            int insetY = this.topPos + INSET_Y;
            int innerWidth = PANEL_WIDTH - 2 * PADDING;
            graphics.text(font, empty,
                    insetX + (innerWidth - textWidth) / 2,
                    insetY + (INSET_HEIGHT - font.lineHeight) / 2,
                    GuiStyles.INSET_SECONDARY, false);
        }
    }

    private void drawRow(GuiGraphicsExtractor graphics, PassageAnchorList.Entry entry, int index,
                         int x, int y, int width, int height, boolean hovered, int textColor) {
        boolean highlighted = index == this.highlightedIndex;
        if (highlighted) {
            graphics.fill(x, y, x + width, y + height, HIGHLIGHT_BG);
            graphics.fill(x, y, x + width, y + 1, HIGHLIGHT_BORDER);
            graphics.fill(x, y + height - 1, x + width, y + height, HIGHLIGHT_BORDER);
        }

        int iconY = y + (height - ICON_SIZE) / 2;
        int color = entry.color();
        int tint = entry.reachable() ? ARGB.opaque(color) : ICON_TINT_DISABLED;
        if (entry.reachable()) {
            graphics.fill(x, y + 2, x + 2, y + height - 2, ARGB.opaque(color));
            int badgeBg = PassageAnchorColor.badgeBackground(color);
            graphics.fill(x + 3, iconY - 1, x + 3 + ICON_SIZE + 2, iconY + ICON_SIZE + 1, badgeBg);
        }
        Identifier iconSprite = PassageAnchorIcon.fromId(entry.icon()).sprite();
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, iconSprite, x + 4, iconY, ICON_SIZE, ICON_SIZE, tint);

        Font font = this.font;
        int textX = x + 4 + ICON_SIZE + ICON_GAP;
        int rightEdge = x + width - 3;
        int maxTextWidth = Math.max(8, rightEdge - textX);

        int nameColor = entry.reachable() ? GuiStyles.TEXT_PRIMARY : GuiStyles.TEXT_DISABLED;
        int detailColor = entry.reachable() ? GuiStyles.INSET_SECONDARY : GuiStyles.TEXT_DISABLED;

        String name = ellipsize(font, entry.name(), maxTextWidth);
        graphics.text(font, name, textX, y + 2, nameColor, false);

        String dir = Component.translatable("hud.principiamagica.passage.direction."
                + PassageAnchorList.DIRECTION_KEYS[entry.directionIndex()]).getString();
        String dist = Component.translatable("hud.principiamagica.passage.distance", Math.round(entry.distance())).getString();
        String leftDetail = dist + " " + dir;
        graphics.text(font, leftDetail, textX, y + 12, detailColor, false);

        if (this.mode == Mode.STYLUS) {
            String cost = Component.translatable("gui.principiamagica.passage.cost", entry.cost()).getString();
            int costWidth = font.width(cost);
            int costColor = entry.status() == PassageAnchorList.Status.TOO_EXPENSIVE
                    ? GuiStyles.INSET_PROBLEM
                    : detailColor;
            graphics.text(font, cost, rightEdge - costWidth, y + 12, costColor, false);
        }
    }

    private Component rowTooltip(PassageAnchorList.Entry entry) {
        MutableComponent tooltip = Component.literal(entry.name());
        switch (entry.status()) {
            case TOO_FAR -> tooltip.append(Component.literal("\n"))
                    .append(Component.translatable("gui.principiamagica.passage.tooltip.out_of_range")
                            .withStyle(ChatFormatting.RED));
            case TOO_EXPENSIVE -> tooltip.append(Component.literal("\n"))
                    .append(Component.translatable("gui.principiamagica.passage.tooltip.too_expensive", entry.cost())
                            .withStyle(ChatFormatting.RED));
            case REACHABLE -> {
            }
        }
        return tooltip;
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
