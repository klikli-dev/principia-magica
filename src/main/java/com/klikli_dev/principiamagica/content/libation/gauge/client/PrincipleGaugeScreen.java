// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.gauge.client;

import com.klikli_dev.codedefinedgui.api.screen.GuiHost;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget.HorizontalAlignment;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget.VerticalAlignment;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.client.gui.SealSearchField;
import com.klikli_dev.principiamagica.client.principle.PrincipleRenderer;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.gauge.GaugeTarget;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeBlockEntity;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeChain;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeEntries;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeLayout;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeMenu;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.sight.client.NoSightEye;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageSetGaugeFilter;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Compact clay-tablet dialog for configuring a Principle Gauge's filter as a single principle or an ordered {@link Chain}.
 * Clicking principles appends them in order (stacking adjacent duplicates); clicking a link in the chain strip removes
 * one unit (left-click) or the whole link (right-click). Clear resets to reading the vessel's fill level regardless of principles.
 */
public class PrincipleGaugeScreen extends AbstractContainerScreen<PrincipleGaugeMenu> implements GuiHost, NoSightEye {

    private static final int HOVER_FILL = 0x33FFFFFF;
    private static final int LEFT_BUTTON = 0;
    private static final int RIGHT_BUTTON = 1;
    private static final int HANDLE_HEIGHT = 12;

    private String search = "";
    private int searchCursor;
    private boolean searchFocused;
    private int scrollOffset;
    private boolean draggingScrollbar;
    private List<Holder.Reference<Principle>> principles = List.of();
    private @Nullable SealSearchField searchField;
    private @Nullable ClearButton clearButton;
    private Chain lastBlockEntityFilter = Chain.EMPTY;
    private boolean blockEntityFilterInitialized;

    public PrincipleGaugeScreen(PrincipleGaugeMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, PrincipleGaugeLayout.WIDTH, PrincipleGaugeLayout.HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        this.dropQueuedKeyClicks();
        this.captureSearch();
        this.refreshPrinciples();
        this.syncFromBlockEntity(true);

        StyleContext style = GuiStyles.context();
        this.addGuiWidget(new GuiSpriteWidget(this.leftPos, this.topPos,
                PrincipleGaugeLayout.PANEL_WIDTH, PrincipleGaugeLayout.PANEL_HEIGHT,
                style.sprite(GuiStyles.part("panel"), GuiStyles.sprite("panel"))));

        this.addGuiWidget(new Canvas(this, this.leftPos, this.topPos,
                PrincipleGaugeLayout.WIDTH, PrincipleGaugeLayout.HEIGHT));

        this.addGuiWidget(new LabelWidget(
                this.leftPos + PrincipleGaugeLayout.TITLE_X,
                this.topPos + PrincipleGaugeLayout.TITLE_Y,
                PrincipleGaugeLayout.TITLE_WIDTH,
                PrincipleGaugeLayout.TITLE_HEIGHT,
                () -> this.title)
                .withStyle(style)
                .withBackground(GuiStyles.sprite("cartouche"))
                .withPadding(4, 0)
                .withAlignment(HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE)
                .withMaxLines(1));

        this.clearButton = this.addGuiWidget(new ClearButton(
                this,
                this.leftPos + PrincipleGaugeLayout.CLEAR_BUTTON_X,
                this.topPos + PrincipleGaugeLayout.CLEAR_BUTTON_Y,
                PrincipleGaugeLayout.CLEAR_BUTTON_WIDTH,
                PrincipleGaugeLayout.CLEAR_BUTTON_HEIGHT,
                Component.translatable("gui.principiamagica.gauge.clear")));
        this.clearButton.setTooltip(Tooltip.create(Component.translatable("gui.principiamagica.gauge.clear_tooltip")));

        SealSearchField field = new SealSearchField(
                this.leftPos + PrincipleGaugeLayout.SEARCH_X,
                this.topPos + PrincipleGaugeLayout.SEARCH_Y,
                PrincipleGaugeLayout.SEARCH_WIDTH,
                PrincipleGaugeLayout.SEARCH_HEIGHT,
                Component.translatable("gui.principiamagica.gauge.search_hint"));
        field.setHint(Component.translatable("gui.principiamagica.gauge.search_hint"));
        field.setValue(this.search);
        field.setCursorPosition(Math.min(this.searchCursor, this.search.length()));
        field.setResponder(this::onSearchChanged);
        this.searchField = this.addGuiWidget(field);

        if (this.searchFocused) {
            this.setFocused(this.searchField);
        }
    }

    private void captureSearch() {
        if (this.searchField == null) {
            return;
        }
        this.search = this.searchField.getValue();
        this.searchCursor = this.searchField.getCursorPosition();
        this.searchFocused = this.getFocused() == this.searchField;
        this.searchField = null;
    }

    private void onSearchChanged(String text) {
        this.search = text;
        this.scrollOffset = 0;
        this.refreshPrinciples();
    }

    private void refreshPrinciples() {
        this.principles = PrincipleGaugeEntries.filtered(this.search, PrincipleGaugeScreen::plainPrincipleName);
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0, this.maxScroll());
    }

    private static String plainPrincipleName(Holder<Principle> holder) {
        return Component.translatable(holder.value().getDescriptionId()).getString();
    }

    private OptionalInt currentSignal() {
        PrincipleGaugeBlockEntity gauge = this.placedGauge();
        return gauge == null ? OptionalInt.empty() : OptionalInt.of(gauge.comparatorSignal());
    }

    private @Nullable PrincipleGaugeBlockEntity placedGauge() {
        if (!(this.menu.target() instanceof GaugeTarget.Placed placed) || this.minecraft == null || this.minecraft.level == null) {
            return null;
        }
        Level level = this.minecraft.level;
        return level.getBlockEntity(placed.pos()) instanceof PrincipleGaugeBlockEntity gauge ? gauge : null;
    }

    private void syncFromBlockEntity(boolean initialize) {
        PrincipleGaugeBlockEntity gauge = this.placedGauge();
        if (gauge == null) {
            return;
        }
        Chain beFilter = gauge.getFilter();
        if (initialize || !this.blockEntityFilterInitialized) {
            this.lastBlockEntityFilter = beFilter;
            this.blockEntityFilterInitialized = true;
            return;
        }
        if (!PrincipleGaugeChain.sameChain(beFilter, this.lastBlockEntityFilter)) {
            this.lastBlockEntityFilter = beFilter;
            this.menu.setClientFilter(beFilter);
        }
    }

    private void sendFilter(Chain filter) {
        Networking.sendToServer(new MessageSetGaugeFilter(filter));
    }

    private int contentHeight() {
        if (this.principles.isEmpty()) {
            return 0;
        }
        int rows = (this.principles.size() + PrincipleGaugeLayout.COLUMNS - 1) / PrincipleGaugeLayout.COLUMNS;
        return PrincipleGaugeLayout.INSET_PAD_Y * 2
                + rows * PrincipleGaugeLayout.CELL_STEP
                - (PrincipleGaugeLayout.CELL_STEP - PrincipleGaugeLayout.CELL_SIZE);
    }

    private int maxScroll() {
        return Math.max(0, this.contentHeight() - PrincipleGaugeLayout.INSET_HEIGHT);
    }

    private int insetX() {
        return this.leftPos + PrincipleGaugeLayout.INSET_X;
    }

    private int insetY() {
        return this.topPos + PrincipleGaugeLayout.INSET_Y;
    }

    private int gridStartX(int maxScroll) {
        return this.insetX() + (maxScroll > 0 ? PrincipleGaugeLayout.INSET_PAD_X_SCROLL : PrincipleGaugeLayout.INSET_PAD_X);
    }

    private int scrollbarX() {
        return this.insetX() + PrincipleGaugeLayout.INSET_WIDTH - PrincipleGaugeLayout.SCROLLBAR_WIDTH - PrincipleGaugeLayout.SCROLLBAR_RIGHT_PAD;
    }

    private int scrollbarY() {
        return this.insetY() + 2;
    }

    private int scrollbarHeight() {
        return PrincipleGaugeLayout.INSET_HEIGHT - 4;
    }

    private int scrollbarHandleY(int maxScroll) {
        int track = this.scrollbarHeight();
        int travel = Math.max(0, track - HANDLE_HEIGHT);
        return this.scrollbarY() + (maxScroll <= 0 ? 0 : Math.round(travel * (this.scrollOffset / (float) maxScroll)));
    }

    private int chainLinkAt(double mouseX, double mouseY, Chain chain) {
        if (chain.isEmpty()) {
            return -1;
        }
        int count = chain.length();
        for (int i = count - 1; i >= 0; i--) {
            PrincipleGaugeLayout.ChainSlot slot = PrincipleGaugeLayout.chainSlot(i, count);
            int sx = this.leftPos + slot.x();
            int sy = this.topPos + slot.y();
            if (mouseX >= sx && mouseX < sx + slot.size()
                    && mouseY >= sy && mouseY < sy + slot.size()) {
                return i;
            }
        }
        return -1;
    }

    private boolean isInsideChainArea(double mouseX, double mouseY) {
        int x = this.leftPos + PrincipleGaugeLayout.CHAIN_X;
        int y = this.topPos + PrincipleGaugeLayout.CHAIN_Y;
        return mouseX >= x && mouseX < x + PrincipleGaugeLayout.CHAIN_WIDTH
                && mouseY >= y && mouseY < y + PrincipleGaugeLayout.CHAIN_HEIGHT;
    }

    private boolean isInsideInset(double mouseX, double mouseY) {
        int x = this.insetX();
        int y = this.insetY();
        return mouseX >= x && mouseX < x + PrincipleGaugeLayout.INSET_WIDTH
                && mouseY >= y && mouseY < y + PrincipleGaugeLayout.INSET_HEIGHT;
    }

    private boolean isInsideClippedInset(double mouseX, double mouseY) {
        int x = this.insetX() + 2;
        int y = this.insetY() + 2;
        return mouseX >= x && mouseX < this.insetX() + PrincipleGaugeLayout.INSET_WIDTH - 2
                && mouseY >= y && mouseY < this.insetY() + PrincipleGaugeLayout.INSET_HEIGHT - 2;
    }

    private Holder.@Nullable Reference<Principle> principleAt(double mouseX, double mouseY) {
        if (!this.isInsideClippedInset(mouseX, mouseY)) {
            return null;
        }
        int maxScroll = this.maxScroll();
        int gridX = this.gridStartX(maxScroll);
        int baseY = this.insetY() + PrincipleGaugeLayout.INSET_PAD_Y - this.scrollOffset;
        for (int i = 0; i < this.principles.size(); i++) {
            int col = i % PrincipleGaugeLayout.COLUMNS;
            int row = i / PrincipleGaugeLayout.COLUMNS;
            int cx = gridX + col * PrincipleGaugeLayout.CELL_STEP;
            int cy = baseY + row * PrincipleGaugeLayout.CELL_STEP;
            if (mouseX >= cx && mouseX < cx + PrincipleGaugeLayout.CELL_SIZE
                    && mouseY >= cy && mouseY < cy + PrincipleGaugeLayout.CELL_SIZE) {
                return this.principles.get(i);
            }
        }
        return null;
    }

    private void updateScrollFromMouse(double mouseY, int maxScroll) {
        int track = this.scrollbarHeight();
        int travel = Math.max(1, track - HANDLE_HEIGHT);
        float fraction = (float) (mouseY - this.scrollbarY() - HANDLE_HEIGHT / 2.0) / travel;
        this.scrollOffset = Mth.clamp(Math.round(fraction * maxScroll), 0, maxScroll);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.minecraft != null && this.minecraft.player != null && !this.menu.stillValid(this.minecraft.player)) {
            this.onClose();
            return;
        }
        this.syncFromBlockEntity(false);
        if (this.clearButton != null) {
            this.clearButton.active = !this.menu.filter().isEmpty();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        Chain chain = this.menu.filter();
        int linkIndex = this.chainLinkAt(event.x(), event.y(), chain);
        if (linkIndex >= 0) {
            if (event.button() == LEFT_BUTTON) {
                this.sendFilter(PrincipleGaugeChain.decrementAt(chain, linkIndex));
                return true;
            }
            if (event.button() == RIGHT_BUTTON) {
                this.sendFilter(PrincipleGaugeChain.removeAt(chain, linkIndex));
                return true;
            }
        }

        if (event.button() == LEFT_BUTTON) {
            int maxScroll = this.maxScroll();
            if (maxScroll > 0) {
                int barX = this.scrollbarX();
                int barY = this.scrollbarY();
                if (event.x() >= barX && event.x() < barX + PrincipleGaugeLayout.SCROLLBAR_WIDTH
                        && event.y() >= barY && event.y() < barY + this.scrollbarHeight()) {
                    this.draggingScrollbar = true;
                    this.updateScrollFromMouse(event.y(), maxScroll);
                    return true;
                }
            }

            Holder.Reference<Principle> clicked = this.principleAt(event.x(), event.y());
            if (clicked != null) {
                PrincipleGaugeChain.append(chain, clicked).ifPresent(this::sendFilter);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (this.draggingScrollbar) {
            this.updateScrollFromMouse(event.y(), this.maxScroll());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.draggingScrollbar) {
            this.draggingScrollbar = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int maxScroll = this.maxScroll();
        if (maxScroll > 0 && this.isInsideInset(mouseX, mouseY) && scrollY != 0) {
            this.scrollOffset = Mth.clamp(
                    this.scrollOffset - (int) Math.signum(scrollY) * PrincipleGaugeLayout.SCROLL_STEP,
                    0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE) {
            this.onClose();
            return true;
        }
        if (this.searchField != null && this.getFocused() == this.searchField && event.key() != InputConstants.KEY_TAB) {
            this.searchField.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    private void dropQueuedKeyClicks() {
        if (this.minecraft == null) {
            return;
        }
        for (KeyMapping mapping : this.minecraft.options.keyMappings) {
            while (mapping.consumeClick()) {
                // Drop queued clicks so opening the screen never replays them on close.
            }
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    private static Component tooltipGrade(Principle principle) {
        return switch (principle.grade()) {
            case PRIMAL -> Component.translatable("gui.principiamagica.gauge.grade.primal");
            case COMPOUND -> principle.polarity().orElse(Principle.Polarity.LIGHT) == Principle.Polarity.DARK
                    ? Component.translatable("gui.principiamagica.gauge.grade.compound_dark")
                    : Component.translatable("gui.principiamagica.gauge.grade.compound_light");
            case EXALTED -> Component.translatable("gui.principiamagica.gauge.grade.exalted");
        };
    }

    private static List<Component> principleTooltip(Holder.Reference<Principle> holder, boolean canAppend) {
        Principle principle = holder.value();
        List<Component> lines = new ArrayList<>();
        lines.add(PrincipleRenderer.displayName(holder));
        lines.add(tooltipGrade(principle).copy().withStyle(ChatFormatting.GRAY));
        if (principle.components().size() >= 2) {
            lines.add(Component.translatable("gui.principiamagica.gauge.components",
                    principle.components().get(0).value().name(),
                    principle.components().get(1).value().name()).withStyle(ChatFormatting.GRAY));
        }
        if (canAppend) {
            lines.add(Component.translatable("gui.principiamagica.gauge.click_add").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            lines.add(Component.translatable("gui.principiamagica.gauge.chain_full").withStyle(ChatFormatting.RED));
        }
        return lines;
    }

    private static List<Component> linkTooltip(Link link) {
        Component title = link.multiplicity() > 1
                ? link.principle().value().name().copy().append(Component.literal(Chain.superscript(link.multiplicity()))
                .withColor(link.principle().value().color()))
                : link.principle().value().name();
        return List.of(
                title,
                Component.translatable("gui.principiamagica.gauge.chain_click_remove").withStyle(ChatFormatting.DARK_GRAY)
        );
    }

    private static final class Canvas extends AbstractWidget {

        private final PrincipleGaugeScreen screen;

        private Canvas(PrincipleGaugeScreen screen, int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty());
            this.screen = screen;
            this.active = false;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            Font font = Minecraft.getInstance().font;
            Chain chain = this.screen.menu.filter();
            this.drawChainStrip(graphics, font, chain, mouseX, mouseY);
            this.drawStatusLine(graphics, font, chain, mouseX, mouseY);
            this.drawPrinciplesInset(graphics, font, chain, mouseX, mouseY);
        }

        private void drawChainStrip(GuiGraphicsExtractor graphics, Font font, Chain chain, int mouseX, int mouseY) {
            int baseX = this.getX() + PrincipleGaugeLayout.CHAIN_X;
            int baseY = this.getY() + PrincipleGaugeLayout.CHAIN_Y;
            if (chain.isEmpty()) {
                String label = font.plainSubstrByWidth(
                        Component.translatable("gui.principiamagica.gauge.reading_fill").getString(),
                        PrincipleGaugeLayout.CHAIN_WIDTH);
                graphics.text(font, label, baseX, baseY + 5, GuiStyles.TEXT_PRIMARY, false);
                if (this.screen.isInsideChainArea(mouseX, mouseY)) {
                    graphics.setTooltipForNextFrame(font,
                            List.of(Component.translatable("gui.principiamagica.gauge.fill_level_hint")),
                            Optional.empty(), mouseX, mouseY);
                }
                return;
            }

            int hoveredIndex = this.screen.chainLinkAt(mouseX, mouseY, chain);
            int count = chain.length();
            for (int i = 0; i < count; i++) {
                Link link = chain.links().get(i);
                PrincipleGaugeLayout.ChainSlot slot = PrincipleGaugeLayout.chainSlot(i, count);
                int sx = this.getX() + slot.x();
                int sy = this.getY() + slot.y();
                boolean hovered = i == hoveredIndex;
                if (slot.halfScale()) {
                    graphics.pose().pushMatrix();
                    graphics.pose().translate(sx, sy);
                    graphics.pose().scale(0.5F, 0.5F);
                    drawChainLink(graphics, font, link, 0, 0, hovered);
                    graphics.pose().popMatrix();
                } else {
                    drawChainLink(graphics, font, link, sx, sy, hovered);
                }
            }

            if (hoveredIndex >= 0) {
                graphics.setTooltipForNextFrame(font, linkTooltip(chain.links().get(hoveredIndex)),
                        Optional.empty(), mouseX, mouseY);
            }
        }

        private static void drawChainLink(GuiGraphicsExtractor graphics, Font font, Link link, int x, int y, boolean hovered) {
            GuiStyles.sprite("slot").extractRenderState(graphics, x, y,
                    PrincipleGaugeLayout.CELL_SIZE, PrincipleGaugeLayout.CELL_SIZE);
            if (hovered) {
                graphics.fill(x + 1, y + 1,
                        x + PrincipleGaugeLayout.CELL_SIZE - 1,
                        y + PrincipleGaugeLayout.CELL_SIZE - 1,
                        HOVER_FILL);
            }
            PrincipleRenderer.renderIcon(graphics, link.principle(), x + 1, y + 1);
            if (link.multiplicity() > 1) {
                String mult = String.valueOf(link.multiplicity());
                graphics.text(font, mult,
                        x + PrincipleGaugeLayout.CELL_SIZE - font.width(mult) - 1,
                        y + PrincipleGaugeLayout.CELL_SIZE - 8,
                        GuiStyles.TEXT_ON_DARK, true);
            }
        }

        private void drawStatusLine(GuiGraphicsExtractor graphics, Font font, Chain chain, int mouseX, int mouseY) {
            int lineY = this.getY() + PrincipleGaugeLayout.STATUS_LINE_Y;
            int leftX = this.getX() + PrincipleGaugeLayout.CONTENT_X;
            int rightEdge = leftX + PrincipleGaugeLayout.CONTENT_WIDTH;

            OptionalInt signal = this.screen.currentSignal();
            String rightText = (signal.isPresent()
                    ? Component.translatable("gui.principiamagica.gauge.signal", signal.getAsInt())
                    : Component.translatable("gui.principiamagica.gauge.held")).getString();
            int rightWidth = font.width(rightText);
            graphics.text(font, rightText, rightEdge - rightWidth, lineY, GuiStyles.TEXT_SECONDARY, false);

            if (chain.isEmpty()) {
                int maxLeftWidth = Math.max(0, PrincipleGaugeLayout.CONTENT_WIDTH - rightWidth - 6);
                String leftText = Component.translatable("gui.principiamagica.gauge.any_principle").getString();
                graphics.text(font, font.plainSubstrByWidth(leftText, maxLeftWidth), leftX, lineY, GuiStyles.TEXT_SECONDARY, false);

                if (mouseX >= leftX && mouseX < leftX + Math.min(font.width(leftText), maxLeftWidth)
                        && mouseY >= lineY && mouseY < lineY + font.lineHeight) {
                    graphics.setTooltipForNextFrame(font,
                            List.of(Component.translatable("gui.principiamagica.gauge.fill_level_hint")),
                            Optional.empty(), mouseX, mouseY);
                }
            }
        }

        private void drawPrinciplesInset(GuiGraphicsExtractor graphics, Font font, Chain chain, int mouseX, int mouseY) {
            int insetX = this.screen.insetX();
            int insetY = this.screen.insetY();
            GuiStyles.sprite("inset").extractRenderState(graphics, insetX, insetY,
                    PrincipleGaugeLayout.INSET_WIDTH, PrincipleGaugeLayout.INSET_HEIGHT);

            if (this.screen.principles.isEmpty()) {
                Component empty = Component.translatable("gui.principiamagica.gauge.no_match");
                int textX = insetX + (PrincipleGaugeLayout.INSET_WIDTH - font.width(empty)) / 2;
                int textY = insetY + (PrincipleGaugeLayout.INSET_HEIGHT - font.lineHeight) / 2;
                graphics.text(font, empty, textX, textY, GuiStyles.INSET_SECONDARY, false);
                return;
            }

            int maxScroll = this.screen.maxScroll();
            this.screen.scrollOffset = Mth.clamp(this.screen.scrollOffset, 0, maxScroll);
            int gridX = this.screen.gridStartX(maxScroll);
            boolean insideClip = this.screen.isInsideClippedInset(mouseX, mouseY);
            Holder.Reference<Principle> hovered = null;

            graphics.enableScissor(insetX + 2, insetY + 2,
                    insetX + PrincipleGaugeLayout.INSET_WIDTH - 2,
                    insetY + PrincipleGaugeLayout.INSET_HEIGHT - 2);

            int baseY = insetY + PrincipleGaugeLayout.INSET_PAD_Y - this.screen.scrollOffset;
            for (int i = 0; i < this.screen.principles.size(); i++) {
                Holder.Reference<Principle> holder = this.screen.principles.get(i);
                int col = i % PrincipleGaugeLayout.COLUMNS;
                int row = i / PrincipleGaugeLayout.COLUMNS;
                int cx = gridX + col * PrincipleGaugeLayout.CELL_STEP;
                int cy = baseY + row * PrincipleGaugeLayout.CELL_STEP;

                GuiStyles.sprite("slot").extractRenderState(graphics, cx, cy,
                        PrincipleGaugeLayout.CELL_SIZE, PrincipleGaugeLayout.CELL_SIZE);

                if (insideClip && mouseX >= cx && mouseX < cx + PrincipleGaugeLayout.CELL_SIZE
                        && mouseY >= cy && mouseY < cy + PrincipleGaugeLayout.CELL_SIZE) {
                    graphics.fill(cx + 1, cy + 1,
                            cx + PrincipleGaugeLayout.CELL_SIZE - 1,
                            cy + PrincipleGaugeLayout.CELL_SIZE - 1,
                            HOVER_FILL);
                    hovered = holder;
                }

                PrincipleRenderer.renderIcon(graphics, holder, cx + 1, cy + 1);
                if (PrincipleGaugeChain.containsPrinciple(chain, holder)) {
                    drawSelection(graphics, cx, cy);
                }
            }

            graphics.disableScissor();

            if (maxScroll > 0) {
                int barX = this.screen.scrollbarX();
                int barY = this.screen.scrollbarY();
                int barHeight = this.screen.scrollbarHeight();
                GuiStyles.sprite("scrollbar_track").extractRenderState(graphics, barX, barY,
                        PrincipleGaugeLayout.SCROLLBAR_WIDTH, barHeight);
                int handleY = this.screen.scrollbarHandleY(maxScroll);
                boolean handleHover = this.screen.draggingScrollbar
                        || (mouseX >= barX && mouseX < barX + PrincipleGaugeLayout.SCROLLBAR_WIDTH
                        && mouseY >= handleY && mouseY < handleY + HANDLE_HEIGHT);
                GuiStyles.sprite(handleHover ? "scrollbar_handle_hover" : "scrollbar_handle")
                        .extractRenderState(graphics, barX, handleY, PrincipleGaugeLayout.SCROLLBAR_WIDTH, HANDLE_HEIGHT);
            }

            if (hovered != null) {
                graphics.setTooltipForNextFrame(font,
                        principleTooltip(hovered, PrincipleGaugeChain.canAppend(chain, hovered)),
                        Optional.empty(), mouseX, mouseY);
            }
        }

        private static void drawSelection(GuiGraphicsExtractor graphics, int x, int y) {
            int size = PrincipleGaugeLayout.CELL_SIZE;
            graphics.fill(x - 1, y - 1, x + size + 1, y, GuiStyles.GOLD);
            graphics.fill(x - 1, y + size, x + size + 1, y + size + 1, GuiStyles.GOLD);
            graphics.fill(x - 1, y, x, y + size, GuiStyles.GOLD);
            graphics.fill(x + size, y, x + size + 1, y + size, GuiStyles.GOLD);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }

    private static final class ClearButton extends AbstractWidget {

        private final PrincipleGaugeScreen screen;

        private ClearButton(PrincipleGaugeScreen screen, int x, int y, int width, int height, Component label) {
            super(x, y, width, height, label);
            this.screen = screen;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            this.active = !this.screen.menu.filter().isEmpty();
            String sprite = !this.active ? "button_disabled" : this.isHovered() ? "button_hover" : "button";
            GuiStyles.sprite(sprite).extractRenderState(graphics, this.getX(), this.getY(), this.getWidth(), this.getHeight());

            Font font = Minecraft.getInstance().font;
            String text = this.getMessage().getString();
            int color = this.active ? GuiStyles.TEXT_PRIMARY : GuiStyles.TEXT_DISABLED;
            graphics.text(font, text, this.getX() + (this.getWidth() - font.width(text)) / 2,
                    this.getY() + (this.getHeight() - font.lineHeight) / 2 + 1, color, false);
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            if (!this.screen.menu.filter().isEmpty()) {
                this.screen.sendFilter(Chain.EMPTY);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }

    @Override
    public int leftPos() {
        return this.leftPos;
    }

    @Override
    public int topPos() {
        return this.topPos;
    }

    @Override
    public int width() {
        return this.width;
    }

    @Override
    public int height() {
        return this.height;
    }

    @Override
    public int imageWidth() {
        return this.imageWidth;
    }

    @Override
    public int imageHeight() {
        return this.imageHeight;
    }

    @Override
    public <T extends AbstractWidget> T addGuiWidget(T widget) {
        return this.addRenderableWidget(widget);
    }

    @Override
    public void removeGuiWidget(AbstractWidget widget) {
        this.removeWidget(widget);
    }
}
