// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.client.hud.InfoPanel;
import com.klikli_dev.principiamagica.client.hud.InfoRow;
import com.klikli_dev.principiamagica.client.hud.VerticalSelector;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.item.StylusShaft;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensKind;
import com.klikli_dev.principiamagica.network.messages.MessageCycleStylusLens;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Compact Casting Stylus HUD in the shared InfoPanel style: borderless translucent background, shadowed text and the
 * same bar track. Shows both Solar (gold) and Lunar (silver-blue) light bars with the active mode brighter and the
 * inactive one dimmed, plus one line with the active lens' icon and name (or the plain no-lens state).
 * <p>
 * The main panel keeps a fixed size and position computed by {@link CastingStylusHudLayout} from {@link ClientConfig}.
 * While the Lens Key is held, the three-slot lens selector opens as a separate panel directly above (or below when
 * anchored at the top) without moving the light bars or lens row.
 */
public final class CastingStylusHud {

    private static final long MODE_FLASH_NANOS = 350_000_000L;
    private static final float SELECTOR_FADE_SECONDS = 0.14F;

    private static float selectorProgress;
    private static long lastFrameNanos;
    private static long modeFlashStartNanos = -MODE_FLASH_NANOS * 2;
    private static @Nullable StylusLightMode lastMode;

    private CastingStylusHud() {
    }

    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(PrincipiaMagica.loc("casting_stylus_hud"), CastingStylusHud::render);
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.options.hideGui || minecraft.screen != null) {
            resetState();
            return;
        }

        long now = System.nanoTime();
        float dt = lastFrameNanos == 0L ? 0.0F : Math.clamp((now - lastFrameNanos) / 1_000_000_000.0F, 0.0F, 0.1F);
        lastFrameNanos = now;

        ItemStack stylus = CastingStylusData.heldStylus(player);
        if (stylus == null) {
            resetState();
            return;
        }

        StylusShaft shaft = CastingStylusData.shaft(stylus);
        StylusLightMode activeMode = CastingStylusData.activeMode(stylus);
        if (lastMode != activeMode) {
            if (lastMode != null) {
                modeFlashStartNanos = now;
            }
            lastMode = activeMode;
        }
        float modeFlash = Math.clamp(1.0F - (now - modeFlashStartNanos) / (float) MODE_FLASH_NANOS, 0.0F, 1.0F);

        boolean lensSelectorHeld = CastingStylusInput.isLensKeyDown();
        selectorProgress = advance(selectorProgress, lensSelectorHeld ? 1.0F : 0.0F, dt);
        float selectorEase = smoothstep(selectorProgress);
        boolean showLens = selectorEase > 0.001F;

        Font font = minecraft.font;
        int screenWidth = minecraft.getWindow().getGuiScaledWidth();
        int screenHeight = minecraft.getWindow().getGuiScaledHeight();
        CastingStylusHudLayout.Anchor anchor = ClientConfig.STYLUS_HUD_ANCHOR.get().toLayoutAnchor();
        int offsetX = ClientConfig.STYLUS_HUD_X.get();
        int offsetY = ClientConfig.STYLUS_HUD_Y.get();
        boolean hintsEnabled = ClientConfig.STYLUS_ACTION_HINTS.get();
        boolean hintsMerged = ClientConfig.STYLUS_ACTION_HINTS_MERGED.get();
        CastingStylusHudLayout.Anchor hintsAnchor = ClientConfig.STYLUS_ACTION_HINTS_ANCHOR.get().toLayoutAnchor();
        int hintsOffsetX = ClientConfig.STYLUS_ACTION_HINTS_X.get();
        int hintsOffsetY = ClientConfig.STYLUS_ACTION_HINTS_Y.get();

        int hintsMaxWidth = hintsMerged
                ? Math.max(InfoPanel.PADDING * 2 + 8,
                Math.min(CastingStylusHudLayout.MERGED_PANEL_WIDTH, screenWidth - 2 * CastingStylusHudLayout.EDGE_MARGIN))
                : CastingStylusHudLayout.separateHintsMaxWidth(screenWidth, screenHeight,
                anchor, offsetX, offsetY, hintsAnchor, hintsOffsetX, hintsOffsetY);
        int hintsTextWidth = Math.max(hintsMaxWidth - 2 * InfoPanel.PADDING, 1);
        List<InfoRow> hintRows = hintsEnabled
                ? CastingStylusActionRows.rows(minecraft, font, hintsTextWidth)
                : List.of();
        InfoPanel.Layout hintsLayout = InfoPanel.layout(font, hintRows, hintsMaxWidth);

        CastingStylusHudLayout.Layout layout = CastingStylusHudLayout.compute(
                screenWidth, screenHeight, anchor, offsetX, offsetY, selectorEase,
                hintsEnabled, hintsMerged, hintsAnchor, hintsOffsetX, hintsOffsetY,
                hintsLayout.width(), hintsLayout.height());
        CastingStylusHudLayout.Rect main = layout.mainPanel();
        int innerX = main.x() + CastingStylusHudLayout.PADDING;
        int innerWidth = main.width() - 2 * CastingStylusHudLayout.PADDING;

        InfoPanel.drawBackground(graphics, main.x(), main.y(), main.width(), main.height());
        drawLightBar(graphics, font, innerX, layout.solarTextY(), layout.solarBarY(), innerWidth,
                StylusLightMode.SOLAR, CastingStylusData.solarLight(stylus), shaft.maxLight(StylusLightMode.SOLAR),
                activeMode == StylusLightMode.SOLAR, modeFlash);
        drawLightBar(graphics, font, innerX, layout.lunarTextY(), layout.lunarBarY(), innerWidth,
                StylusLightMode.LUNAR, CastingStylusData.lunarLight(stylus), shaft.maxLight(StylusLightMode.LUNAR),
                activeMode == StylusLightMode.LUNAR, modeFlash);
        drawLensLine(graphics, font, innerX, layout.lensRowY(), innerWidth, stylus);

        drawMergedHints(graphics, layout, innerX, innerWidth, hintsLayout);
        drawSeparateHints(graphics, layout, hintsLayout);

        CastingStylusHudLayout.Rect popup = layout.selectorPanel();
        if (showLens && popup.height() > 0) {
            InfoPanel.drawBackground(graphics, popup.x(), popup.y(), popup.width(), popup.height());
            int popupInnerX = popup.x() + CastingStylusHudLayout.PADDING;
            int popupInnerWidth = Math.max(8, popup.width() - 2 * CastingStylusHudLayout.PADDING);
            int popupInnerY = layout.selectorAbove()
                    ? popup.bottom() - CastingStylusHudLayout.PADDING - CastingStylusHudLayout.SELECTOR_CONTENT_HEIGHT
                    : popup.y() + CastingStylusHudLayout.PADDING;
            graphics.enableScissor(popup.x(), popup.y(), popup.right(), popup.bottom());
            drawLensSelector(graphics, font, popupInnerX, popupInnerY, popupInnerWidth, selectorEase, player, stylus);
            graphics.disableScissor();
        }
    }

    private static void drawMergedHints(GuiGraphicsExtractor graphics, CastingStylusHudLayout.Layout layout,
                                        int innerX, int innerWidth, InfoPanel.Layout hintsLayout) {
        CastingStylusHudLayout.Rect area = layout.mergedHintsArea();
        if (area.isEmpty()) {
            return;
        }
        int dividerY = layout.lensRowY() + CastingStylusHudLayout.LENS_ROW_HEIGHT
                + CastingStylusHudLayout.HINTS_DIVIDER_GAP / 2;
        graphics.fill(innerX, dividerY, innerX + innerWidth, dividerY + 1,
                CastingStylusHudLayout.HINTS_DIVIDER_COLOR);
        if (hintsLayout.height() <= 0) {
            return;
        }
        graphics.enableScissor(area.x(), area.y(), area.right(), area.bottom());
        hintsLayout.drawRows(graphics, area.x() - InfoPanel.PADDING, area.y() - InfoPanel.PADDING);
        graphics.disableScissor();
    }

    private static void drawSeparateHints(GuiGraphicsExtractor graphics, CastingStylusHudLayout.Layout layout,
                                          InfoPanel.Layout hintsLayout) {
        CastingStylusHudLayout.Rect hints = layout.hintsPanel();
        if (hints.isEmpty() || hintsLayout.height() <= 0) {
            return;
        }
        graphics.fill(hints.x(), hints.y(), hints.right(), hints.bottom(),
                CastingStylusHudLayout.HINTS_BACKGROUND_COLOR);
        hintsLayout.drawRows(graphics, hints.x(), hints.y());
    }

    private static void drawLensSelector(GuiGraphicsExtractor graphics, Font font, int x, int y, int width,
                                         float ease, Player player, ItemStack stylus) {
        StylusLensKind activeLens = CastingStylusData.activeLens(stylus).orElse(null);
        List<StylusLensKind> kinds = MessageCycleStylusLens.buildEntries(player, stylus);
        List<VerticalSelector.Entry> entries = new ArrayList<>(kinds.size() + 1);
        int selectedIndex;
        if (activeLens == null) {
            entries.add(VerticalSelector.Entry.of(ItemStack.EMPTY, CastingStylusData.NO_LENS));
            selectedIndex = 0;
        } else {
            selectedIndex = kinds.indexOf(activeLens);
        }
        for (StylusLensKind kind : kinds) {
            entries.add(VerticalSelector.Entry.of(lensIcon(kind), kind.displayName()));
        }
        if (activeLens != null && selectedIndex < 0) {
            selectedIndex = 0;
        }
        VerticalSelector.Window window = VerticalSelector.window(entries, selectedIndex);
        VerticalSelector.draw(graphics, font, x, y, width, ease, window, InfoRow.TEXT_COLOR);
    }

    private static void drawLightBar(GuiGraphicsExtractor graphics, Font font, int x, int textY, int barY, int width,
                                     StylusLightMode mode, int amount, int max, boolean active, float modeFlash) {
        int textColor = active ? InfoRow.TEXT_COLOR : InfoRow.NEUTRAL_COLOR;
        String text = font.plainSubstrByWidth(mode.displayName().getString() + " " + amount + " / " + max, width);
        InfoPanel.drawText(graphics, font, text, x, textY, textColor);

        int base = ARGB.opaque(mode.color());
        int fillColor;
        if (active) {
            fillColor = modeFlash > 0.0F
                    ? mixColor(base, ARGB.opaque(mode.highlightColor()), modeFlash * 0.85F)
                    : base;
        } else {
            fillColor = scaleRgb(base, 0.45F);
        }
        float fraction = max <= 0 ? 0.0F : (float) amount / max;
        InfoPanel.drawBar(graphics, x, barY, width, CastingStylusHudLayout.BAR_HEIGHT, fraction, fillColor);
        if (active && modeFlash > 0.0F) {
            int flashY = barY - 1;
            int flashColor = (Math.round(modeFlash * 0.6F * 255.0F) << 24) | (base & 0x00FFFFFF);
            graphics.fill(x, flashY, x + width, flashY + 1, flashColor);
        }
    }

    private static void drawLensLine(GuiGraphicsExtractor graphics, Font font, int x, int y, int width,
                                     ItemStack stylus) {
        StylusLensKind lens = CastingStylusData.activeLens(stylus).orElse(null);
        int textX = x;
        if (lens != null) {
            ItemStack icon = lensIcon(lens);
            if (!icon.isEmpty()) {
                graphics.item(icon, x, y);
                textX += InfoPanel.ICON_SIZE + InfoPanel.ICON_GAP;
            }
        }
        int textWidth = Math.max(8, x + width - textX);
        Component name = lens == null ? CastingStylusData.NO_LENS : lens.displayName();
        String text = ellipsize(font, name.getString(), textWidth);
        int textY = y + (CastingStylusHudLayout.LENS_ROW_HEIGHT - CastingStylusHudLayout.LINE_HEIGHT) / 2;
        int color = lens == null ? InfoRow.NEUTRAL_COLOR : InfoRow.TEXT_COLOR;
        InfoPanel.drawText(graphics, font, text, textX, textY, color);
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

    private static ItemStack lensIcon(StylusLensKind kind) {
        Item item = BuiltInRegistries.ITEM.getValue(kind.id());
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static float advance(float progress, float target, float dt) {
        float delta = Math.signum(target - progress) * (dt / SELECTOR_FADE_SECONDS);
        if (target > progress) {
            return Math.min(target, progress + Math.max(delta, 0.0F));
        }
        if (target < progress) {
            return Math.max(target, progress + Math.min(delta, 0.0F));
        }
        return progress;
    }

    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        resetState();
    }

    public static void onClone(ClientPlayerNetworkEvent.Clone event) {
        resetState();
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        resetState();
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            resetState();
        }
    }

    private static void resetState() {
        selectorProgress = 0.0F;
        lastFrameNanos = 0L;
        lastMode = null;
        modeFlashStartNanos = -MODE_FLASH_NANOS * 2;
    }

    private static float smoothstep(float value) {
        float clamped = Math.clamp(value, 0.0F, 1.0F);
        return clamped * clamped * (3.0F - 2.0F * clamped);
    }

    private static int mixColor(int from, int to, float t) {
        float clamped = Math.clamp(t, 0.0F, 1.0F);
        int a = Math.round(ARGB.alpha(from) * (1.0F - clamped) + ARGB.alpha(to) * clamped);
        int r = Math.round(ARGB.red(from) * (1.0F - clamped) + ARGB.red(to) * clamped);
        int g = Math.round(ARGB.green(from) * (1.0F - clamped) + ARGB.green(to) * clamped);
        int b = Math.round(ARGB.blue(from) * (1.0F - clamped) + ARGB.blue(to) * clamped);
        return ARGB.color(a, r, g, b);
    }

    private static int scaleRgb(int color, float factor) {
        return ARGB.color(ARGB.alpha(color),
                Math.round(ARGB.red(color) * factor),
                Math.round(ARGB.green(color) * factor),
                Math.round(ARGB.blue(color) * factor));
    }
}
