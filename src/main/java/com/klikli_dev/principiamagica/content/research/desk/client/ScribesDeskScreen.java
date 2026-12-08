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
import com.klikli_dev.principiamagica.content.golem.client.gui.GolemSlotWidgets;
import com.klikli_dev.principiamagica.content.research.decree.Decree;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteData;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteItem;
import com.klikli_dev.principiamagica.content.research.desk.DeskView;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout.Rect;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskMenu;
import com.klikli_dev.principiamagica.content.sight.client.NoSightEye;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The Scribe's Desk screen, laid out like the golem GUI: an upper panel and a separate player inventory panel below it.
 * <p>
 * The screen composes the parts of the desk and routes the input to them, and it owns their lifecycle: the widgets of the panels, the slot
 * frames, the info button and the tutorial. The upper panel has a title band, the decree row ({@link DeskDecreeRow}), and the note slot and
 * the offering panel ({@link DeskOfferingPanel}) beside it. The lower area has the probe column ({@link DeskProbeColumn}, with the legend of the
 * marks), the candidate column ({@link DeskCandidateColumn}) and the readings column ({@link DeskReadingsColumn}). Once the decree is solved, the
 * solved panel ({@link DeskSolvedPanel}) takes the lower area instead. The selected gap and the probe tracking are in {@link DeskState}.
 * <p>
 * Everything the desk asks for goes to the server, which validates it, see {@link ScribesDeskMenu}. The parts only draw what the server sent in
 * the {@link DeskView} and what the note holds.
 */
public class ScribesDeskScreen extends AbstractContainerScreen<ScribesDeskMenu> implements GuiHost, NoSightEye {

    /**
     * The selected gap and the probe tracking. It is declared first, because the parts below read it when they are built.
     */
    private final DeskState state = new DeskState();

    private final DeskDecreeRow decreeRow = new DeskDecreeRow(this.font, this.menu, this.state);
    private final DeskProbeColumn probeColumn = new DeskProbeColumn(this.font, this.state);
    private final DeskCandidateColumn candidateColumn = new DeskCandidateColumn(this.font, this.state);
    private final DeskReadingsColumn readingsColumn = new DeskReadingsColumn(this.font, this.menu, this.state);
    private final DeskOfferingPanel offeringPanel = new DeskOfferingPanel(this.font, this.menu, this.state);
    private final DeskSolvedPanel solvedPanel = new DeskSolvedPanel(this.font);

    /**
     * The vanilla frame of the offering slot, kept so it can be hidden while there is no note.
     */
    private AbstractWidget offeringFrame;

    public ScribesDeskScreen(ScribesDeskMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, ScribesDeskLayout.WIDTH, ScribesDeskLayout.HEIGHT);
    }

    @Override
    protected void init() {
        super.init();

        StyleContext style = GuiStyles.context();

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

    /**
     * Draws the desk's parts in order: the offering panel, then, with a known note and decree, the decree row, the separator, and the lower
     * area, which is the solved panel or the three columns.
     */
    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        DeskPointer pointer = DeskPointer.of(mouseX, mouseY, this.leftPos, this.topPos);
        Optional<DecreeNoteData> data = DecreeNoteItem.data(this.menu.getSlot(0).getItem());
        Optional<Decree> decree = data.flatMap(this::decree);

        this.offeringPanel.draw(graphics, pointer);

        // Without a known note or decree, the hint is a widget, see init, and there is nothing else to draw.
        if (data.isEmpty() || decree.isEmpty()) {
            return;
        }

        this.state.trackProbes(data.get(), this.gameTime());
        this.ensureSelection(data.get());
        this.updateLengths(data.get(), decree.get());

        Set<Integer> hint = this.readingsColumn.hintGaps(pointer);
        this.decreeRow.draw(graphics, pointer, data.get(), hint, this.gameTime());

        DeskSprites.SEPARATOR_H.extractRenderState(graphics, ScribesDeskLayout.SEPARATOR_H.x(), ScribesDeskLayout.SEPARATOR_H.y(),
                ScribesDeskLayout.SEPARATOR_H.width(), ScribesDeskLayout.SEPARATOR_H.height());

        if (data.get().solved()) {
            this.solvedPanel.draw(graphics);
            return;
        }

        this.probeColumn.draw(graphics, pointer, data.get());
        this.candidateColumn.draw(graphics, pointer, data.get(), decree.get());
        this.readingsColumn.draw(graphics, pointer, data.get());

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
        this.decreeRow.updateLength();
        this.probeColumn.updateLength(data);
        this.candidateColumn.updateLength(decree);
        this.readingsColumn.updateLength();
    }

    /**
     * Routes a left click: a scrollbar first, then the offering panel, then the parts of the lower area in the order they are laid out. A click
     * that no part takes goes on to the vanilla screen.
     */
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

        if (this.offeringPanel.click(x, y)) {
            return true;
        }

        Optional<DecreeNoteData> data = DecreeNoteItem.data(this.menu.getSlot(0).getItem());
        if (data.isEmpty() || data.get().solved()) {
            return super.mouseClicked(event, doubleClick);
        }
        this.ensureSelection(data.get());
        this.decree(data.get()).ifPresent(decree -> this.updateLengths(data.get(), decree));

        if (this.decreeRow.click(x, y, data.get())) {
            return true;
        }

        Optional<Decree> decree = this.decree(data.get());
        if (decree.isPresent() && this.candidateColumn.click(x, y, data.get(), decree.get())) {
            return true;
        }

        if (this.readingsColumn.click(x, y)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /**
     * The mouse wheel scrolls the list under the cursor, if there is one: the decree row, the probes, the candidates or the readings.
     */
    private boolean deskMouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double x = mouseX - this.leftPos;
        double y = mouseY - this.topPos;
        for (DeskScrollArea list : this.scrollAreas()) {
            if (list.contains(x, y)) {
                list.wheel(scrollY);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /**
     * The lists of the desk, all scrolled the same way: the decree row, the probes, the candidates and the readings.
     */
    private List<DeskScrollArea> scrollAreas() {
        return List.of(this.decreeRow.scroll(), this.probeColumn.scroll(), this.candidateColumn.scroll(), this.readingsColumn.scroll());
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

    private long gameTime() {
        return this.minecraft == null || this.minecraft.level == null ? 0L : this.minecraft.level.getGameTime();
    }

    /**
     * Keeps the selection of the desk, see {@link DeskState#ensureSelection}. The candidates start again when the selection moves on.
     */
    private void ensureSelection(DecreeNoteData data) {
        if (this.state.ensureSelection(data)) {
            this.candidateColumn.scrollToStart();
        }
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
