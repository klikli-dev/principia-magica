// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.screen.GuiHost;
import com.klikli_dev.codedefinedgui.api.style.BuiltinGuiParts;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget.HorizontalAlignment;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget.VerticalAlignment;
import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.client.principle.PrincipleRenderer;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.golem.client.gui.GolemSlotWidgets;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.lexicon.client.ClientLexicon;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.decree.Decree;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteData;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteItem;
import com.klikli_dev.principiamagica.content.research.decree.Mark;
import com.klikli_dev.principiamagica.content.research.desk.DeskActions;
import com.klikli_dev.principiamagica.content.research.desk.DeskView;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout.Rect;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskMenu;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageScribesDeskAction;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.mojang.datafixers.util.Either;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import com.klikli_dev.principiamagica.content.sight.client.NoSightEye;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The Scribe's Desk screen, laid out like the golem GUI: an upper panel and a separate player inventory panel below it.
 * <p>
 * The upper panel has a title band, the decree row of cartouches (a scroll area), and the note, offering and action slots beside it, with
 * the legend of the mark glyphs under them. Under each open cartouche is its best mark so far.
 * <p>
 * The lower area has three columns. The probe list on the left shows the probes of the selected gap, newest first, each with its source and
 * its mark, and the legend of the marks on its header line. The middle column is the candidate grid of the selected gap, selected by clicking its cartouche. The readings on the right are
 * highlighted when they fit, and hovering one outlines the gaps it would fill.
 * <p>
 * Everything the screen asks for goes to the server, which validates it, see {@link ScribesDeskMenu}. The screen only draws what the server
 * sent in the {@link DeskView} and what the note holds.
 */
public class ScribesDeskScreen extends AbstractContainerScreen<ScribesDeskMenu> implements GuiHost, NoSightEye {

    /**
     * How long a gap stays flashed after it received a mark, in game ticks.
     */
    private static final int FLASH_TICKS = 14;
    private static final int FLASH_COLOR = 0x66FFFFFF;
    /**
     * The x of the mark glyph and of the mark's word in a probe row, relative to the probe list's left edge.
     */
    private static final int PROBE_MARK_X = 18;
    private static final int PROBE_WORD_X = 31;
    private static final int HINT_COLOR = 0xFF2BB6A8;
    private static final int DIM_COLOR = 0x88E3B384;

    private final DeskScrollArea decreeScroll = new DeskScrollArea(ScribesDeskLayout.DECREE, true, ScribesDeskLayout.CARTOUCHE_STEP,
            ScribesDeskLayout.DECREE_SCROLLBAR);
    private final DeskScrollArea probeScroll = new DeskScrollArea(ScribesDeskLayout.PROBE_AREA, false, ScribesDeskLayout.ROW_PITCH,
            ScribesDeskLayout.verticalBar(ScribesDeskLayout.PROBE_AREA));
    private final DeskScrollArea candidateScroll = new DeskScrollArea(ScribesDeskLayout.CANDIDATE_AREA, false, ScribesDeskLayout.ROW_PITCH,
            ScribesDeskLayout.verticalBar(ScribesDeskLayout.CANDIDATE_AREA));
    private final DeskScrollArea readingsScroll = new DeskScrollArea(ScribesDeskLayout.READINGS_AREA, false, ScribesDeskLayout.ROW_PITCH,
            ScribesDeskLayout.verticalBar(ScribesDeskLayout.READINGS_AREA));

    private GuiSprite inset;
    private GuiSprite button;
    private GuiSprite buttonHover;
    private GuiSprite buttonDisabled;

    /**
     * The position of the selected gap, -1 if none is selected.
     */
    private int selectedGap = -1;

    /**
     * True until the first note is seen: then the first open gap is selected, as the desk opens with it selected.
     */
    private boolean awaitingDefaultGap = true;

    /**
     * The number of probes last seen, -1 before the first frame. A new probe flashes its gap and shows at the top of the list.
     */
    private int seenProbes = -1;
    private boolean probeFollow = false;

    /**
     * The vanilla frame of the offering slot, kept so it can be hidden while there is no note.
     */
    private AbstractWidget offeringFrame;
    private final Map<Integer, Long> flashUntil = new HashMap<>();

    public ScribesDeskScreen(ScribesDeskMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, ScribesDeskLayout.WIDTH, ScribesDeskLayout.HEIGHT);
    }

    @Override
    protected void init() {
        super.init();

        StyleContext style = GuiStyles.context();
        this.inset = this.sprite(style, "inset");
        this.button = this.sprite(style, "button");
        this.buttonHover = this.sprite(style, "button_hover");
        this.buttonDisabled = this.sprite(style, "button_disabled");

        // The upper panel and the inventory panel, as in the golem GUI: two panels with a gap between them.
        this.addGuiWidget(new GuiSpriteWidget(this.leftPos, this.topPos, ScribesDeskLayout.PANEL_WIDTH, ScribesDeskLayout.PANEL_HEIGHT,
                this.sprite(style, "panel")));
        Rect inventory = ScribesDeskLayout.INVENTORY_PANEL;
        this.addGuiWidget(new GuiSpriteWidget(this.leftPos + inventory.x(), this.topPos + inventory.y(), inventory.width(), inventory.height(),
                style.sprite(BuiltinGuiParts.PLAYER_INVENTORY_BACKGROUND, GuiStyles.sprite("inventory_panel"))));

        // The title band: the decree's name, or the desk's, centred on the band like the golem's name on its cartouche.
        Rect title = ScribesDeskLayout.TITLE;
        this.addGuiWidget(new LabelWidget(this.leftPos + title.x(), this.topPos + title.y(), title.width(), title.height(), this::deskName)
                .withStyle(style)
                .withBackground(DeskSprites.TITLE_BAND)
                .withPadding(4, 0)
                .withAlignment(HorizontalAlignment.CENTER, VerticalAlignment.MIDDLE)
                .withMaxLines(1));

        // The hint of an empty note slot, beside the note's frame and centred on it, so the text sits in the middle of the frame. It is empty
        // while there is a note.
        Rect hint = ScribesDeskLayout.NOTE_HINT;
        this.addGuiWidget(new LabelWidget(this.leftPos + hint.x(), this.topPos + hint.y(), hint.width(), hint.height(), this::noteHint)
                .withStyle(style)
                .withAlignment(HorizontalAlignment.LEFT, VerticalAlignment.MIDDLE));

        // Slot frames for every menu slot, with the golem helper: the frame sprite is drawn one pixel before the item position.
        ContentRect screen = new ContentRect(this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
        GuiSprite slot = style.sprite(BuiltinGuiParts.PLAYER_SLOT, GuiStyles.sprite("slot"));
        // The note has its own frame, drawn as a widget so the item is drawn over it. Slot 0 is the note, the others get the vanilla frame.
        Rect note = ScribesDeskLayout.DECREE_NOTE;
        this.addGuiWidget(new GuiSpriteWidget(this.leftPos + note.x(), this.topPos + note.y(), note.width(), note.height(),
                DeskSprites.SLOT_DECREE));
        for (int index = 1; index < this.menu.slots.size(); index++) {
            AbstractWidget frame = this.addGuiWidget(GolemSlotWidgets.background(screen, this.menu.getSlot(index), slot, -1, -1));
            if (index == 1) {
                // Slot 1 is the offering slot, its frame follows the note, see extractRenderState.
                this.offeringFrame = frame;
            }
        }

        // The info button opens the tutorial as a GUI layer, see ScribesDeskTutorialScreen.
        Rect info = ScribesDeskLayout.INFO_BUTTON;
        this.addGuiWidget(new DeskButton(ScribesDeskLayout.translate(info, this.leftPos, this.topPos), DeskSprites.INFO_BUTTON,
                DeskSprites.INFO_BUTTON_HOVER, DeskSprites.INFO_BUTTON, null, this::openTutorial)
                .withTooltip(Component.translatable("tooltip.principiamagica.scribes_desk.tutorial")));

        // The tutorial opens by itself the first time a desk is opened, then the flag keeps it closed.
        if (!ClientConfig.SCRIBES_DESK_TUTORIAL_SEEN.get()) {
            ClientConfig.SCRIBES_DESK_TUTORIAL_SEEN.set(true);
            ClientConfig.SPEC.save();
            this.openTutorial();
        }
    }

    /**
     * Pushes the tutorial as a GUI layer over the desk. The desk stays open underneath, with its menu.
     */
    private void openTutorial() {
        this.minecraft.pushGuiLayer(new ScribesDeskTutorialScreen(this.leftPos, this.topPos));
    }

    /**
     * Draws the screen. The offering frame is only there with a note, like the offering slot itself.
     */
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.offeringFrame != null) {
            this.offeringFrame.visible = this.menu.hasNote();
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return this.deskMouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int mx = mouseX - this.leftPos;
        int my = mouseY - this.topPos;
        Optional<DecreeNoteData> data = DecreeNoteItem.data(this.menu.getSlot(0).getItem());
        Optional<Decree> decree = data.flatMap(this::decree);

        this.drawOffering(graphics, mx, my, mouseX, mouseY);

        // Without a known note or decree, the hint is a widget, see init, and there is nothing else to draw.
        if (data.isEmpty() || decree.isEmpty()) {
            return;
        }

        this.trackProbes(data.get());
        this.ensureSelection(data.get());
        this.updateLengths(data.get(), decree.get());

        Set<Integer> hint = this.hintGaps(mx, my);

        this.drawDecree(graphics, data.get(), hint, mouseX, mouseY);

        Rect separator = ScribesDeskLayout.SEPARATOR_H;
        DeskSprites.SEPARATOR_H.extractRenderState(graphics, separator.x(), separator.y(), separator.width(), separator.height());

        if (data.get().solved()) {
            this.drawSolved(graphics);
            return;
        }

        this.drawProbeColumn(graphics, data.get(), mouseX, mouseY);
        this.drawCandidateColumn(graphics, data.get(), decree.get(), mouseX, mouseY);
        this.drawReadingsColumn(graphics, data.get(), mouseX, mouseY);

        Rect probeSeparator = ScribesDeskLayout.SEPARATOR_PROBES;
        DeskSprites.SEPARATOR_V.extractRenderState(graphics, probeSeparator.x(), probeSeparator.y(), probeSeparator.width(), probeSeparator.height());
        Rect readingsSeparator = ScribesDeskLayout.SEPARATOR_READINGS;
        DeskSprites.SEPARATOR_V.extractRenderState(graphics, readingsSeparator.x(), readingsSeparator.y(), readingsSeparator.width(),
                readingsSeparator.height());
    }

    /**
     * Sets the length of every scroll area for this frame, so that hit tests and drawing agree.
     */
    private void updateLengths(DecreeNoteData data, Decree decree) {
        DeskView view = this.menu.view();
        this.decreeScroll.length(Math.max(0, view.length() * ScribesDeskLayout.CARTOUCHE_STEP - (ScribesDeskLayout.CARTOUCHE_STEP - ScribesDeskLayout.CARTOUCHE_SIZE)));
        this.probeScroll.length(this.shownProbes(data).size() * ScribesDeskLayout.ROW_PITCH);
        int columns = ScribesDeskLayout.CANDIDATE_COLUMNS;
        this.candidateScroll.length(((eligible(decree.tier()).size() + columns - 1) / columns) * ScribesDeskLayout.ROW_PITCH);
        this.readingsScroll.length(this.sortedReadings().size() * ScribesDeskLayout.ROW_PITCH);
    }

    /**
     * Draws the decree row: a cartouche per position, the revealed principle or a question mark. Under each open gap, its best mark so far.
     * The cartouches of the gaps a hovered reading would fill are outlined.
     */
    private void drawDecree(GuiGraphicsExtractor graphics, DecreeNoteData data, Set<Integer> hint, int mouseX, int mouseY) {
        DeskView view = this.menu.view();
        long now = this.gameTime();
        Rect area = this.decreeScroll.area();

        this.decreeScroll.clip(graphics);
        for (int position = 0; position < view.length(); position++) {
            int x = area.x() + this.decreeScroll.itemPosition(position);
            int y = ScribesDeskLayout.CARTOUCHE_Y;
            int size = ScribesDeskLayout.CARTOUCHE_SIZE;
            boolean revealed = view.revealed().get(position).isPresent();

            // The base sprite is always drawn first. cartouche_selected is only an overlay with a transparent interior, so it goes on top.
            GuiSprite base = revealed ? DeskSprites.CARTOUCHE : DeskSprites.CARTOUCHE_GAP;
            base.extractRenderState(graphics, x, y, size, size);

            Optional<Holder<Principle>> principle = view.revealed().get(position);
            if (principle.isPresent()) {
                drawPrincipleInCartouche(graphics, principle.get(), x + 3, y + 3);
            } else {
                this.drawCentred(graphics, Component.literal("?"), y + 7, GuiStyles.TEXT_SECONDARY, x + 11);
            }

            if (this.isFlashing(position, now)) {
                graphics.fill(x, y, x + size, y + size, FLASH_COLOR);
            }
            if (position == this.selectedGap && !revealed) {
                DeskSprites.CARTOUCHE_SELECTED.extractRenderState(graphics, x, y, size, size);
            }
            if (hint.contains(position) && !revealed) {
                outline(graphics, x, y, size, HINT_COLOR);
            }

            if (!revealed) {
                this.drawGlyphBelow(graphics, data, position, x);
            }
        }
        this.decreeScroll.unclip(graphics);
        this.decreeScroll.drawBar(graphics, mouseX - this.leftPos, mouseY - this.topPos);

        if (this.decreeScroll.contains(mouseX - this.leftPos, mouseY - this.topPos)) {
            int position = this.decreeScroll.indexAt(mouseX - this.leftPos, mouseY - this.topPos);
            if (position >= 0 && position < view.length() && data.gap(position).isPresent() && !data.gap(position).get().isFilled()) {
                graphics.setTooltipForNextFrame(this.font, this.gapTooltip(data, position), Optional.empty(), mouseX, mouseY);
            }
        }
    }

    /**
     * Draws the mark under an open gap's cartouche: the gap's best mark so far. Nothing is drawn while no probe has marked the gap.
     */
    private void drawGlyphBelow(GuiGraphicsExtractor graphics, DecreeNoteData data, int position, int x) {
        if (data.gap(position).isEmpty() || data.gap(position).get().isFilled()) {
            return;
        }
        int glyphX = x + (ScribesDeskLayout.CARTOUCHE_SIZE - ScribesDeskLayout.GLYPH_SIZE) / 2;
        int glyphY = ScribesDeskLayout.GLYPH_Y;
        data.bestMark(position).ifPresent(value -> DeskSprites.mark(value).extractRenderState(graphics, glyphX, glyphY,
                ScribesDeskLayout.GLYPH_SIZE, ScribesDeskLayout.GLYPH_SIZE));
    }

    /**
     * @return the probes the list shows: the probes made on the selected gap, newest first. Without a selected gap, none.
     */
    private List<DecreeNoteData.Probe> shownProbes(DecreeNoteData data) {
        return this.selectedGap < 0 ? List.of() : data.probesAt(this.selectedGap);
    }

    /**
     * Draws the probe list of the selected gap: its header, then one row per probe, newest first. A row is the source (the item, or the
     * chain of a libation), the glyph of the probe's mark, and the mark's word. The row under the mouse is highlighted and has a tooltip.
     */
    private void drawProbeColumn(GuiGraphicsExtractor graphics, DecreeNoteData data, int mouseX, int mouseY) {
        // The legend heads the probe column, so it is part of the probe content: it is hidden with the rest once the decree is solved.
        this.drawLegend(graphics, mouseX, mouseY);

        Rect header = ScribesDeskLayout.HEADER_PROBES;
        graphics.text(this.font, Component.translatable("gui.principiamagica.scribes_desk.probes"), header.x(), header.y() + 1,
                GuiStyles.TEXT_PRIMARY, false);

        List<DecreeNoteData.Probe> probes = this.shownProbes(data);
        if (probes.isEmpty()) {
            String key = this.selectedGap < 0 ? "gui.principiamagica.scribes_desk.select_gap_probes" : "gui.principiamagica.scribes_desk.no_probes";
            this.drawHint(graphics, Component.translatable(key), ScribesDeskLayout.PROBE_COLUMN);
            return;
        }

        if (this.probeFollow) {
            this.probeScroll.scrollToStart();
            this.probeFollow = false;
        }
        Rect area = this.probeScroll.area();
        int hovered = this.probeIndexAt(mouseX - this.leftPos, mouseY - this.topPos, probes.size());

        this.probeScroll.clip(graphics);
        for (int index = 0; index < probes.size(); index++) {
            DecreeNoteData.Probe probe = probes.get(index);
            int y = area.y() + this.probeScroll.itemPosition(index);
            if (index == hovered) {
                Rect row = ScribesDeskLayout.probeRow(y);
                graphics.fill(row.x(), row.y(), row.right(), row.bottom(), GuiStyles.ROW_HIGHLIGHT);
            }
            this.drawSource(graphics, probe, area.x() + 1, y);
            DeskSprites.mark(probe.mark()).extractRenderState(graphics, area.x() + PROBE_MARK_X, y + 3, ScribesDeskLayout.GLYPH_SIZE,
                    ScribesDeskLayout.GLYPH_SIZE);
            graphics.text(this.font, markLabel(probe.mark()), area.x() + PROBE_WORD_X, y + 4, GuiStyles.TEXT_PRIMARY, false);
        }
        this.probeScroll.unclip(graphics);
        this.probeScroll.drawBar(graphics, mouseX - this.leftPos, mouseY - this.topPos);

        if (hovered >= 0) {
            graphics.setTooltipForNextFrame(this.font, this.probeTooltip(probes.get(hovered)), Optional.empty(), mouseX, mouseY);
        }
    }

    /**
     * @return the index in the shown probes of the row under the point, -1 if the point is not on a row.
     */
    private int probeIndexAt(double mx, double my, int count) {
        if (!this.probeScroll.contains(mx, my)) {
            return -1;
        }
        int index = this.probeScroll.indexAt(mx, my);
        return index >= 0 && index < count ? index : -1;
    }

    /**
     * Draws the source of a probe row in the 12 pixel icon slot: the item, or the first principle of the chain of a poured libation. Both
     * fill the same slot at the same position. A longer chain is listed in the probe's tooltip, not drawn, since a "+N" would collide with
     * the mark glyph that follows the slot.
     */
    private void drawSource(GuiGraphicsExtractor graphics, DecreeNoteData.Probe probe, int x, int y) {
        int size = ScribesDeskLayout.PROBE_ICON;
        int left = x + 2;
        int top = y + (ScribesDeskLayout.ROW_PITCH - size) / 2;
        Either<Identifier, Chain> source = probe.source();
        if (source.left().isPresent()) {
            BuiltInRegistries.ITEM.getOptional(source.left().get()).ifPresent(item -> drawItemSmall(graphics, new ItemStack(item), left, top, size));
        } else {
            List<Link> links = source.right().orElse(Chain.EMPTY).links();
            if (!links.isEmpty()) {
                drawPrincipleSmall(graphics, links.getFirst().principle(), left, top, size);
            }
        }
    }

    /**
     * Draws an item scaled to the size, with its top left corner at the position, the same way as {@link #drawPrincipleSmall}.
     */
    private static void drawItemSmall(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y, int size) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(size / 16F, size / 16F);
        graphics.item(stack, 0, 0);
        graphics.pose().popMatrix();
    }

    /**
     * Draws the candidate column: the header with the selected gap, then the grid of eligible principles. With every gap filled, the column
     * says so, wrapped inside its width.
     */
    private void drawCandidateColumn(GuiGraphicsExtractor graphics, DecreeNoteData data, Decree decree, int mouseX, int mouseY) {
        if (this.selectedGap < 0) {
            // With open gaps, the column asks for one. With none left, it says the decree is complete.
            String key = data.unfilledPositions().isEmpty() ? "gui.principiamagica.scribes_desk.all_filled" : "gui.principiamagica.scribes_desk.select_gap";
            this.drawHint(graphics, Component.translatable(key), ScribesDeskLayout.CANDIDATE_COLUMN);
            return;
        }
        DecreeNoteData.Gap gap = data.gap(this.selectedGap).orElseThrow();
        Rect header = ScribesDeskLayout.HEADER_CANDIDATES;
        graphics.text(this.font, Component.translatable("gui.principiamagica.scribes_desk.candidates"), header.x(), header.y() + 1,
                GuiStyles.TEXT_PRIMARY, false);

        if (isOver(mouseX - this.leftPos, mouseY - this.topPos, header.x(), header.y(), header.width(), header.height())) {
            graphics.setTooltipForNextFrame(this.font, List.of(Component.translatable("tooltip.principiamagica.scribes_desk.candidates")),
                    Optional.empty(), mouseX, mouseY);
        }

        List<Holder.Reference<Principle>> candidates = eligible(decree.tier());
        Rect area = this.candidateScroll.area();
        this.candidateScroll.clip(graphics);
        for (int index = 0; index < candidates.size(); index++) {
            Holder.Reference<Principle> candidate = candidates.get(index);
            int x = area.x() + (index % ScribesDeskLayout.CANDIDATE_COLUMNS) * ScribesDeskLayout.CANDIDATE_STEP_X;
            int y = area.y() + this.candidateScroll.itemPosition(index / ScribesDeskLayout.CANDIDATE_COLUMNS);
            PrincipleRenderer.renderIcon(graphics, candidate, x, y);
            boolean ruledOut = isRuledOut(gap, candidate);
            if (ruledOut) {
                DeskSprites.RULED_OUT.extractRenderState(graphics, x, y, 16, 16);
            }
            if (this.candidateScroll.contains(mouseX - this.leftPos, mouseY - this.topPos)
                    && isOver(mouseX - this.leftPos, mouseY - this.topPos, x, y, 16, 16)) {
                Component name = PrincipleRenderer.displayName(candidate);
                Component tooltip = ruledOut
                        ? Component.translatable("tooltip.principiamagica.scribes_desk.restore", name)
                        : Component.translatable("tooltip.principiamagica.scribes_desk.rule_out", name);
                graphics.setTooltipForNextFrame(this.font, List.of(tooltip), Optional.empty(), mouseX, mouseY);
            }
        }
        this.candidateScroll.unclip(graphics);
        this.candidateScroll.drawBar(graphics, mouseX - this.leftPos, mouseY - this.topPos);
    }

    /**
     * Draws the readings column: the header, then the readings, fitting ones first and highlighted.
     */
    private void drawReadingsColumn(GuiGraphicsExtractor graphics, DecreeNoteData data, int mouseX, int mouseY) {
        Rect header = ScribesDeskLayout.HEADER_READINGS;
        graphics.text(this.font, Component.translatable("gui.principiamagica.scribes_desk.readings"), header.x(), header.y() + 1,
                GuiStyles.TEXT_PRIMARY, false);
        if (isOver(mouseX - this.leftPos, mouseY - this.topPos, header.x(), header.y(), header.width(), header.height())) {
            graphics.setTooltipForNextFrame(this.font, List.of(Component.translatable("tooltip.principiamagica.scribes_desk.readings")),
                    Optional.empty(), mouseX, mouseY);
        }

        List<Chain> readings = this.sortedReadings();
        if (readings.isEmpty()) {
            this.drawHint(graphics, Component.translatable("gui.principiamagica.scribes_desk.readings_empty"), ScribesDeskLayout.READINGS_COLUMN);
            return;
        }
        Rect area = this.readingsScroll.area();
        DeskView view = this.menu.view();

        this.readingsScroll.clip(graphics);
        for (int index = 0; index < readings.size(); index++) {
            Chain chain = readings.get(index);
            int x = area.x();
            int y = area.y() + this.readingsScroll.itemPosition(index);
            boolean fits = view.fittingOf(chain).isPresent();
            (fits ? DeskSprites.READINGS_ROW_FIT : DeskSprites.READINGS_ROW).extractRenderState(graphics, x, y, ScribesDeskLayout.READING_ROW_WIDTH,
                    ScribesDeskLayout.READING_ROW_HEIGHT);
            List<Link> links = chain.links();
            int shown = Math.min(links.size(), ScribesDeskLayout.READING_ICON_MAX);
            for (int icon = 0; icon < shown; icon++) {
                drawPrincipleSmall(graphics, links.get(icon).principle(), x + ScribesDeskLayout.READING_ICON_LEFT + icon * ScribesDeskLayout.READING_ICON_STEP,
                        y + ScribesDeskLayout.READING_ICON_TOP, ScribesDeskLayout.READING_ICON);
            }
            if (links.size() > shown) {
                graphics.text(this.font, "+", x + ScribesDeskLayout.READING_ICON_LEFT + shown * ScribesDeskLayout.READING_ICON_STEP,
                        y + 3, GuiStyles.TEXT_SECONDARY, false);
            }
            if (this.readingsScroll.contains(mouseX - this.leftPos, mouseY - this.topPos)
                    && isOver(mouseX - this.leftPos, mouseY - this.topPos, x, y, ScribesDeskLayout.READING_ROW_WIDTH, ScribesDeskLayout.READING_ROW_HEIGHT)) {
                graphics.setTooltipForNextFrame(this.font, this.readingTooltip(chain, view, data), Optional.empty(), mouseX, mouseY);
            }
        }
        this.readingsScroll.unclip(graphics);
        this.readingsScroll.drawBar(graphics, mouseX - this.leftPos, mouseY - this.topPos);
    }

    /**
     * Draws the legend of the mark glyphs, right aligned on the probe header line, with a tooltip on each glyph.
     */
    private void drawLegend(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x = ScribesDeskLayout.LEGEND.x();
        int y = ScribesDeskLayout.LEGEND.y();
        for (Mark mark : Mark.values()) {
            DeskSprites.mark(mark).extractRenderState(graphics, x, y, ScribesDeskLayout.GLYPH_SIZE, ScribesDeskLayout.GLYPH_SIZE);
            if (isOver(mouseX - this.leftPos, mouseY - this.topPos, x, y, ScribesDeskLayout.GLYPH_SIZE, ScribesDeskLayout.GLYPH_SIZE)) {
                graphics.setTooltipForNextFrame(this.font,
                        List.of(markTooltip(mark), Component.translatable("tooltip.principiamagica.scribes_desk.mark_shared")),
                        Optional.empty(), mouseX, mouseY);
            }
            x += ScribesDeskLayout.LEGEND_STEP;
        }
    }

    /**
     * Draws the offering slot's ghost when it is empty, and the action button beside it: the icon of the action, with its tooltip.
     */
    private void drawOffering(GuiGraphicsExtractor graphics, int mx, int my, int mouseX, int mouseY) {
        // The empty note slot shows its ghost at the item position, the same origin an item in the slot is drawn at.
        if (this.menu.getSlot(0).getItem().isEmpty()) {
            DeskSprites.SLOT_DECREE_GHOST.extractRenderState(graphics, ScribesDeskLayout.NOTE_X, ScribesDeskLayout.NOTE_Y, 16, 16);
        }

        // Without a note the offering slot, its ghost and the action button are not there.
        if (!this.menu.hasNote()) {
            return;
        }

        ItemStack offering = this.menu.offering();
        if (offering.isEmpty()) {
            DeskSprites.SLOT_OFFERING.extractRenderState(graphics, ScribesDeskLayout.OFFERING_X, ScribesDeskLayout.OFFERING_Y, 16, 16);
        }

        DeskActions.Mode mode = DeskActions.modeOf(offering);
        boolean idle = isIdle(mode);
        // A probe needs the selected gap, so the button is disabled without one, and says why. A seal probes every open gap, so it needs none.
        boolean noGap = this.selectedGap < 0 && mode != DeskActions.Mode.SEAL;
        int x = ScribesDeskLayout.ACTION_X;
        int y = ScribesDeskLayout.ACTION_Y;
        int size = ScribesDeskLayout.ACTION_SIZE;
        boolean hovered = isOver(mx, my, x, y, size, size);
        GuiSprite background = idle || noGap ? this.buttonDisabled : hovered ? this.buttonHover : this.button;
        background.extractRenderState(graphics, x, y, size, size);
        icon(mode).extractRenderState(graphics, x + 2, y + 2, 16, 16);

        if (hovered) {
            Component tooltip = !idle && noGap ? Component.translatable("tooltip.principiamagica.scribes_desk.select_gap") : actionTooltip(mode, offering);
            graphics.setTooltipForNextFrame(this.font, List.of(tooltip), Optional.empty(), mouseX, mouseY);
        }
    }

    /**
     * Draws the solved panel: the stamp centred in the lower area, and its two lines centred against the stamp. The lines are centred in
     * their rectangle with the font's own line height, so a different font metric still centres them.
     */
    private void drawSolved(GuiGraphicsExtractor graphics) {
        Rect stamp = ScribesDeskLayout.STAMP;
        DeskSprites.SOLVED_STAMP.extractRenderState(graphics, stamp.x(), stamp.y(), stamp.width(), stamp.height());

        Rect text = ScribesDeskLayout.SOLVED_TEXT;
        int blockHeight = 2 * this.font.lineHeight + ScribesDeskLayout.SOLVED_LINE_GAP;
        int y = text.y() + (text.height() - blockHeight) / 2;
        int secondY = y + this.font.lineHeight + ScribesDeskLayout.SOLVED_LINE_GAP;
        graphics.text(this.font, Component.translatable("gui.principiamagica.scribes_desk.solved"), text.x(), y, GuiStyles.TEXT_PRIMARY, false);
        graphics.text(this.font, Component.translatable("gui.principiamagica.scribes_desk.solved_hint"), text.x(), secondY, GuiStyles.TEXT_SECONDARY,
                false);
    }

    /**
     * Draws an empty-state hint of a lower column. Every hint of the lower columns comes through here, so they share the colour, the wrapping,
     * the top left alignment and the position, see {@link ScribesDeskLayout#hintArea}. The text is clipped to the hint's area.
     */
    private void drawHint(GuiGraphicsExtractor graphics, Component text, Rect column) {
        Rect area = ScribesDeskLayout.hintArea(column);
        List<FormattedCharSequence> lines = this.font.split(text, area.width());
        graphics.enableScissor(area.x(), area.y(), area.right(), area.bottom());
        for (int line = 0; line < lines.size(); line++) {
            graphics.text(this.font, lines.get(line), area.x(), area.y() + line * ScribesDeskLayout.HINT_LINE_HEIGHT, GuiStyles.TEXT_SECONDARY, false);
        }
        graphics.disableScissor();
    }

    /**
     * The tooltip of an open gap's cartouche: its best mark and the probes that achieved it, and a hint about what fills it. The hint shows
     * the known links around the gap and "?" for the others, and never the gap's own principle.
     */
    private List<Component> gapTooltip(DecreeNoteData data, int position) {
        List<Component> lines = new ArrayList<>();
        Optional<Mark> best = data.bestMark(position);
        if (best.isPresent()) {
            lines.add(Component.translatable("tooltip.principiamagica.scribes_desk.best_mark", markLabel(best.get())));
            List<Component> achieved = new ArrayList<>();
            for (DecreeNoteData.Probe probe : data.probes()) {
                if (probe.markAt(position).filter(mark -> mark == best.get()).isPresent()) {
                    achieved.add(this.sourceName(probe));
                }
            }
            lines.add(Component.translatable("tooltip.principiamagica.scribes_desk.achieved_by",
                    achieved.stream().map(Component::getString).distinct().collect(Collectors.joining(", "))));
        } else {
            lines.add(Component.translatable("tooltip.principiamagica.scribes_desk.no_probe_for_gap"));
        }
        lines.add(Component.translatable("tooltip.principiamagica.scribes_desk.hint", this.neighbourhood(position)));
        return lines;
    }

    /**
     * The known links around a position, two each side: the principle name where it is revealed, "?" where it is not. The ends of the
     * decree are marked as "(start)" and "(end)".
     */
    private String neighbourhood(int position) {
        DeskView view = this.menu.view();
        int length = view.length();
        List<String> parts = new ArrayList<>();
        for (int other = Math.max(0, position - 2); other <= Math.min(length - 1, position + 2); other++) {
            Optional<Holder<Principle>> known = other == position ? Optional.empty() : view.revealed().get(other);
            parts.add(known.map(holder -> PrincipleRenderer.displayName(holder).getString()).orElse("?"));
        }
        String text = String.join(" · ", parts);
        if (position - 2 < 0) {
            text = Component.translatable("gui.principiamagica.scribes_desk.edge_start").getString() + " " + text;
        }
        if (position + 2 >= length) {
            text = text + " " + Component.translatable("gui.principiamagica.scribes_desk.edge_end").getString();
        }
        return text;
    }

    /**
     * The positions of the open gaps that the hovered reading would fill, empty if no reading is hovered or it does not fit.
     */
    private Set<Integer> hintGaps(int mx, int my) {
        if (!this.readingsScroll.contains(mx, my) || !this.onReadingRow(my)) {
            return Set.of();
        }
        int index = this.readingsScroll.indexAt(mx, my);
        List<Chain> readings = this.sortedReadings();
        if (index < 0 || index >= readings.size()) {
            return Set.of();
        }
        return this.menu.view().fittingOf(readings.get(index)).map(fit -> Set.copyOf(fit.filledBy(this.selectedGap))).orElse(Set.of());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) {
            return super.mouseClicked(event, doubleClick);
        }
        double x = event.x() - this.leftPos;
        double y = event.y() - this.topPos;

        // The scrollbars come first: a press on a bar grabs its thumb or pages its list, and never reaches the items beside it.
        if (this.pressScrollBar(x, y)) {
            return true;
        }

        if (isOver(x, y, ScribesDeskLayout.ACTION_X, ScribesDeskLayout.ACTION_Y, ScribesDeskLayout.ACTION_SIZE, ScribesDeskLayout.ACTION_SIZE)) {
            DeskActions.Mode mode = DeskActions.modeOf(this.menu.offering());
            if (this.menu.hasNote() && !isIdle(mode) && (this.selectedGap >= 0 || mode == DeskActions.Mode.SEAL)) {
                Networking.sendToServer(MessageScribesDeskAction.act(this.selectedGap));
            }
            return true;
        }

        Optional<DecreeNoteData> data = DecreeNoteItem.data(this.menu.getSlot(0).getItem());
        if (data.isEmpty() || data.get().solved()) {
            return super.mouseClicked(event, doubleClick);
        }
        this.ensureSelection(data.get());
        this.decree(data.get()).ifPresent(decree -> this.updateLengths(data.get(), decree));

        if (this.decreeScroll.contains(x, y)) {
            int position = this.decreeScroll.indexAt(x, y);
            if (position >= 0 && position < this.menu.view().length() && data.get().gap(position).isPresent()
                    && !data.get().gap(position).get().isFilled()) {
                // A click on the selected gap deselects it. Selecting a gap brings its cartouche into view, it scrolls the least amount needed.
                this.selectedGap = this.selectedGap == position ? -1 : position;
                if (this.selectedGap >= 0) {
                    this.decreeScroll.reveal(position * ScribesDeskLayout.CARTOUCHE_STEP, ScribesDeskLayout.CARTOUCHE_SIZE);
                }
                return true;
            }
        }

        Optional<Decree> decree = this.decree(data.get());
        if (decree.isPresent() && this.selectedGap >= 0 && this.candidateScroll.contains(x, y)) {
            int columns = ScribesDeskLayout.CANDIDATE_COLUMNS;
            Rect area = this.candidateScroll.area();
            int row = this.candidateScroll.indexAt(x, y);
            int column = (int) (x - area.x()) / ScribesDeskLayout.CANDIDATE_STEP_X;
            int inCell = (int) (x - area.x()) % ScribesDeskLayout.CANDIDATE_STEP_X;
            int index = row * columns + column;
            List<Holder.Reference<Principle>> candidates = eligible(decree.get().tier());
            if (row >= 0 && column < columns && inCell < ScribesDeskLayout.CANDIDATE_CELL && index < candidates.size()) {
                DecreeNoteData.Gap gap = data.get().gap(this.selectedGap).orElseThrow();
                Identifier id = candidates.get(index).unwrapKey().orElseThrow().identifier();
                Networking.sendToServer(MessageScribesDeskAction.candidate(this.selectedGap, id, !isRuledOut(gap, candidates.get(index))));
                return true;
            }
        }

        if (this.readingsScroll.contains(x, y) && x < ScribesDeskLayout.READINGS_AREA.x() + ScribesDeskLayout.READING_ROW_WIDTH && this.onReadingRow(y)) {
            List<Chain> readings = this.sortedReadings();
            int index = this.readingsScroll.indexAt(x, y);
            if (index >= 0 && index < readings.size() && this.menu.view().fittingOf(readings.get(index)).isPresent()) {
                Networking.sendToServer(MessageScribesDeskAction.read(readings.get(index), this.selectedGap));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /**
     * The mouse wheel scrolls the list under the cursor, if there is one: the decree row, the probes, the candidates or the readings.
     */
    private boolean deskMouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double x = mouseX - this.leftPos;
        double y = mouseY - this.topPos;
        if (this.probeScroll.contains(x, y)) {
            this.probeScroll.wheel(scrollY);
            return true;
        }
        for (DeskScrollArea list : List.of(this.decreeScroll, this.candidateScroll, this.readingsScroll)) {
            if (list.contains(x, y)) {
                list.wheel(scrollY);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /**
     * @return true if the screen y lies on a reading row, not in the gap between two rows. Only valid inside the readings area.
     */
    private boolean onReadingRow(double y) {
        int along = (int) (y - this.readingsScroll.area().y()) + this.readingsScroll.offset();
        return along % ScribesDeskLayout.ROW_PITCH < ScribesDeskLayout.READING_ROW_HEIGHT;
    }

    /**
     * The lists of the desk, all scrolled the same way: the decree row, the probes, the candidates and the readings.
     */
    private List<DeskScrollArea> scrollAreas() {
        return List.of(this.decreeScroll, this.probeScroll, this.candidateScroll, this.readingsScroll);
    }

    /**
     * Presses a scrollbar of a list that overflows: grabs its thumb or pages it. Only with a note, since only then are the lists drawn.
     *
     * @return true if a scrollbar took the press.
     */
    private boolean pressScrollBar(double x, double y) {
        if (DecreeNoteItem.data(this.menu.getSlot(0).getItem()).isEmpty()) {
            return false;
        }
        for (DeskScrollArea list : this.scrollAreas()) {
            if (list.press(x, y)) {
                return true;
            }
        }
        return false;
    }

    /**
     * A drag moves the thumb of a list that was pressed. Other drags reach the screen as usual.
     */
    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        double x = event.x() - this.leftPos;
        double y = event.y() - this.topPos;
        boolean dragging = false;
        for (DeskScrollArea list : this.scrollAreas()) {
            list.drag(x, y);
            dragging |= list.dragging();
        }
        return dragging || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        for (DeskScrollArea list : this.scrollAreas()) {
            list.release();
        }
        return super.mouseReleased(event);
    }


    /**
     * Notices new probes: the gaps they marked flash, and the table shows its newest row. The first frame only records the count.
     */
    private void trackProbes(DecreeNoteData data) {
        int count = data.probes().size();
        long now = this.gameTime();
        if (this.seenProbes >= 0 && count > this.seenProbes) {
            this.probeFollow = true;
            DecreeNoteData.Probe newest = data.probes().getLast();
            this.flashUntil.put(newest.position(), now + FLASH_TICKS);
        }
        this.seenProbes = count;
    }

    private boolean isFlashing(int position, long now) {
        return this.flashUntil.getOrDefault(position, 0L) > now;
    }

    private long gameTime() {
        return this.minecraft == null || this.minecraft.level == null ? 0L : this.minecraft.level.getGameTime();
    }

    /**
     * The first open gap is selected when the desk opens. After that the player decides: a click on the selected gap deselects it, and it
     * stays deselected. A selected gap that gets filled hands the selection to the next open gap, if there is one.
     */
    private void ensureSelection(DecreeNoteData data) {
        List<Integer> open = data.unfilledPositions().stream().sorted().toList();
        if (this.awaitingDefaultGap) {
            this.awaitingDefaultGap = false;
            this.selectedGap = open.isEmpty() ? -1 : open.getFirst();
        } else if (this.selectedGap >= 0 && !open.contains(this.selectedGap)) {
            this.selectedGap = open.isEmpty() ? -1 : open.getFirst();
            this.candidateScroll.scrollToStart();
        }
    }

    /**
     * The principles of a probe's source, as a chain. An item's principles are its offering chain, which the player knows once the item is
     * probed. A poured libation's are its chain.
     */
    private Chain probePrinciples(DecreeNoteData.Probe probe) {
        if (probe.source().right().isPresent()) {
            return probe.source().right().get();
        }
        return BuiltInRegistries.ITEM.getOptional(probe.source().left().orElseThrow())
                .flatMap(Offerings::get)
                .map(offering -> offering.chain())
                .orElse(Chain.EMPTY);
    }

    /**
     * The tooltip of a probe row, three lines. The first names the principles of the probe's source, in the chain's colours and order, as
     * "Principles:", or as "Principle:" for a single one. The second says what the mark means for them, in the singular for a single one.
     * The third, in grey, says that marks never say where a chain fits.
     */
    private List<Component> probeTooltip(DecreeNoteData.Probe probe) {
        Chain principles = this.probePrinciples(probe);
        boolean single = principles.links().stream().map(Link::principle).distinct().count() == 1;
        Component heading = Component.translatable(single ? "tooltip.principiamagica.scribes_desk.probe.principle"
                : "tooltip.principiamagica.scribes_desk.probe.principles", principles.text());
        Component mark = Component.translatable("tooltip.principiamagica.scribes_desk.probe_mark." + probe.mark().getSerializedName() + (single ? ".one" : ".many"));
        return List.of(heading, mark, Component.translatable("tooltip.principiamagica.scribes_desk.probe.note").withStyle(ChatFormatting.GRAY));
    }

    /**
     * The name of a probe's source: the item, or the chain of a poured libation.
     */
    private Component sourceName(DecreeNoteData.Probe probe) {
        Either<Identifier, Chain> source = probe.source();
        if (source.left().isPresent()) {
            Identifier id = source.left().get();
            return BuiltInRegistries.ITEM.getOptional(id)
                    .<Component>map(item -> new ItemStack(item).getHoverName())
                    .orElse(Component.literal(id.toString()));
        }
        return source.right().map(chain -> (Component) chain.text()).orElse(Component.empty());
    }

    /**
     * The item names of a chain's sources, for the readings tooltip, then what the reading fills.
     */
    private List<Component> readingTooltip(Chain chain, DeskView view, DecreeNoteData data) {
        List<Component> lines = new ArrayList<>(ClientLexicon.sourcesOf(chain));
        if (lines.isEmpty()) {
            lines.add(chain.text());
        }
        // Only fitting readings are listed, so each one fills at least one open gap.
        Optional<DeskView.Fitting> fitting = view.fittingOf(chain);
        if (fitting.isPresent()) {
            // A click fills one place only: the place covering the selected gap, or else the leftmost one.
            List<Integer> numbers = fitting.get().filledBy(this.selectedGap).stream()
                    .map(position -> data.gaps().indexOf(data.gap(position).orElseThrow()) + 1).toList();
            lines.add(Component.translatable(numbers.size() == 1 ? "tooltip.principiamagica.scribes_desk.fills_one"
                    : "tooltip.principiamagica.scribes_desk.fills_many", joinNumbers(numbers)));
        }
        return lines;
    }

    /**
     * The readings that fit the decree now, in the order the server listed them. A reading that does not fit cannot fit this decree later
     * either, so the list only shows the fitting ones: a used reading leaves it once its gaps are filled. The readings stay in the Lexicon.
     */
    private List<Chain> sortedReadings() {
        DeskView view = this.menu.view();
        List<Chain> sorted = new ArrayList<>();
        for (DeskView.Fitting fitting : view.fitting()) {
            sorted.add(fitting.chain());
        }
        return sorted;
    }

    /**
     * The title of the desk: the decree's name with a note, the desk's own name without.
     */
    private Component deskName() {
        Optional<DecreeNoteData> data = DecreeNoteItem.data(this.menu.getSlot(0).getItem());
        return data.isPresent()
                ? Component.translatable(Util.makeDescriptionId("decree", data.get().decree()))
                : Component.translatable("block.principiamagica.scribes_desk");
    }

    /**
     * The hint of the empty note slot: shown while there is no note, or the note's decree is unknown. Empty otherwise.
     */
    private Component noteHint() {
        Optional<DecreeNoteData> data = DecreeNoteItem.data(this.menu.getSlot(0).getItem());
        boolean empty = data.isEmpty() || this.decree(data.get()).isEmpty();
        return empty ? Component.translatable("gui.principiamagica.scribes_desk.no_note") : Component.empty();
    }

    private Optional<Decree> decree(DecreeNoteData data) {
        if (this.minecraft == null || this.minecraft.level == null) {
            return Optional.empty();
        }
        return this.minecraft.level.registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.DECREE)
                .get(ResourceKey.create(PrincipiaMagicaRegistries.Keys.DECREE, data.decree()))
                .map(Holder.Reference::value);
    }

    private static List<Holder.Reference<Principle>> eligible(Decree.Tier tier) {
        List<Holder.Reference<Principle>> eligible = new ArrayList<>();
        PrincipiaMagicaRegistries.PRINCIPLE.listElements()
                .filter(holder -> Decree.isEligible(tier, holder))
                .forEach(eligible::add);
        return eligible;
    }

    private static boolean isRuledOut(DecreeNoteData.Gap gap, Holder<Principle> principle) {
        Optional<Identifier> id = principle.unwrapKey().map(key -> key.identifier());
        return id.isPresent() && gap.crossedOut().contains(id.get());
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
            case POUR -> Component.translatable("tooltip.principiamagica.scribes_desk.pour", ClayPhialItem.getStored(offering).chain().text());
            case IDLE_EMPTY -> Component.translatable("tooltip.principiamagica.scribes_desk.idle_empty");
            case IDLE_PROFANE -> Component.translatable("tooltip.principiamagica.scribes_desk.idle_profane", offering.getHoverName());
            case IDLE_EMPTY_PHIAL -> Component.translatable("tooltip.principiamagica.scribes_desk.idle_empty_phial");
            case SEAL -> Component.translatable("tooltip.principiamagica.scribes_desk.seal");
            case IDLE_SPENT_SEAL -> Component.translatable("tooltip.principiamagica.scribes_desk.idle_spent_seal");
        };
    }

    private static Component markTooltip(Mark mark) {
        return Component.translatable("tooltip.principiamagica.scribes_desk.mark." + mark.getSerializedName());
    }

    /**
     * Draws a principle icon scaled to the size, with its top left corner at the position. The pose scale keeps the icon's pixels.
     */
    private static void drawPrincipleSmall(GuiGraphicsExtractor graphics, Holder<Principle> principle, int x, int y, int size) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(size / (float) PrincipleRenderer.ICON_SIZE, size / (float) PrincipleRenderer.ICON_SIZE);
        PrincipleRenderer.renderIcon(graphics, principle, 0, 0);
        graphics.pose().popMatrix();
    }


    /**
     * Draws a principle icon inside a cartouche, shifted half a pixel to the right. The principle icon art sits half a pixel left within its
     * own 16x16 canvas, so the icon at its integer position looks off-centre. The shift compensates for the principle icon sizes, and applies
     * to the icon draw only: the frame, the mark and the ruled-out overlay stay where they are.
     */
    private static void drawPrincipleInCartouche(GuiGraphicsExtractor graphics, Holder<Principle> principle, int x, int y) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(0.5F, 0.0F);
        PrincipleRenderer.renderIcon(graphics, principle, x, y);
        graphics.pose().popMatrix();
    }

    private static void outline(GuiGraphicsExtractor graphics, int x, int y, int size, int color) {
        outline(graphics, x, y, size, size, color);
    }

    private static void outline(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x - 1, y - 1, x + width + 1, y, color);
        graphics.fill(x - 1, y + height, x + width + 1, y + height + 1, color);
        graphics.fill(x - 1, y, x, y + height, color);
        graphics.fill(x + width, y, x + width + 1, y + height, color);
    }

    private void drawCentred(GuiGraphicsExtractor graphics, Component text, int y, int color, int centreX) {
        graphics.text(this.font, text, centreX - this.font.width(text) / 2, y, color, false);
    }

    private static Component joinNumbers(List<Integer> numbers) {
        StringBuilder builder = new StringBuilder();
        for (int index = 0; index < numbers.size(); index++) {
            if (index > 0) {
                builder.append(index == numbers.size() - 1 ? " and " : ", ");
            }
            builder.append(numbers.get(index));
        }
        return Component.literal(builder.toString());
    }

    private static boolean isOver(double x, double y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    /**
     * The name of a mark, as shown beside its glyph in the legend of the tutorial and in the tooltips.
     */
    static Component markLabel(Mark mark) {
        return Component.translatable("mark.principiamagica." + mark.getSerializedName());
    }

    private GuiSprite sprite(StyleContext style, String name) {
        return style.sprite(GuiStyles.part(name), GuiStyles.sprite(name));
    }

    public <T extends AbstractWidget> T addGuiWidget(T widget) {
        return this.addRenderableWidget(widget);
    }

    public void removeGuiWidget(AbstractWidget widget) {
        this.removeWidget(widget);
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
}
