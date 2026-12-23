// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.client.gui;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.ItemIconWidget;
import com.klikli_dev.codedefinedgui.api.widget.ScrollListWidget;
import com.klikli_dev.codedefinedgui.api.widget.TooltipAreaWidget;
import com.klikli_dev.codedefinedgui.api.widget.WrappedTextWidget;
import com.klikli_dev.codedefinedgui.api.widget.tab.TabIcon;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.client.gui.ToggleRow;
import com.klikli_dev.principiamagica.content.Plurals;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.LinkRenderer;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.AxiomItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.content.golem.menu.GolemMenu;
import com.klikli_dev.principiamagica.content.golem.job.JobOption;
import com.klikli_dev.principiamagica.content.golem.spec.AxiomEffects;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageClearContainerLinks;
import com.klikli_dev.principiamagica.network.messages.MessageLeaveSharedStorage;
import com.klikli_dev.principiamagica.network.messages.MessageSetJobOption;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The job tab: the axiom and the job's name, then the body of the job. A job with a zone shows its options as switches in a scrollable list,
 * and a summary strip at the bottom. The storage job has no options and no zone: its body is one scrollable list of its containers, grouped
 * into intake, sorted and catch-all, each group headed by its mode icon. Its unlink button and, for a shared member, the shared count and the
 * leave button sit in the header beside the title, not in a strip. The tab is only enabled while the golem has an axiom.
 * <p>
 * The zone strip shows the work zones, then for deposit and for supply a role icon with the containers of that role next to it, and the button
 * that unlinked all containers. The role icon's tooltip is the summary of its containers. Each container is its block icon, hovered for its
 * name, role, position and missing state. With more than four containers, the fourth cell shows a "+" and its tooltip lists the rest.
 */
final class JobTab extends GolemTab {

    static final int ROW_HEIGHT = 16;
    private static final int LIST_X = 10;
    private static final int LIST_Y = 44;
    private static final int LIST_WIDTH = 184;
    private static final int LIST_HEIGHT = 48;
    /**
     * The storage body fills the tab from under the header down to y 120, the bottom of the zone strip, as a zoned job's body does. The inset is
     * 79px, from y 42 to 120. The list sits 2px in from its top and bottom: 75px of rows, four and a half rows visible.
     */
    private static final int STORAGE_INSET_HEIGHT = 79;
    private static final int STORAGE_LIST_HEIGHT = 75;
    private static final int ROW_ICON_X = 14;
    private static final int ROW_TEXT_X = 34;
    private static final int GROUP_TEXT_X = 22;
    private static final int ROW_TEXT_GAP = 4;
    private static final int LABEL_MARGIN = 4;
    /**
     * The storage groups in the order they are listed, the same order as the stylus cycles them.
     */
    private static final List<ContainerRole> STORAGE_ROLES = List.of(ContainerRole.INTAKE, ContainerRole.SORTED, ContainerRole.CATCH_ALL);

    /**
     * The summary strip, relative to the tab, x 8 to 196 and y 99 to 121. Icons sit at y 102, the 2x2 cells of 8px containers next to them.
     */
    private static final int STRIP_Y = 99;
    private static final int STRIP_HEIGHT = 22;
    private static final int ICON_Y = 102;
    private static final int ICON_SIZE = 16;
    private static final int ZONE_X = 12;
    private static final int ZONE_LABEL_X = 31;
    private static final int ZONE_LABEL_WIDTH = 40;
    private static final int DEPOSIT_X = 76;
    private static final int DEPOSIT_CELLS_X = 94;
    private static final int SUPPLY_X = 120;
    private static final int SUPPLY_CELLS_X = 138;
    private static final int CELL_SIZE = 8;
    private static final int CELL_STEP = 9;
    private static final int CELL_COUNT = 4;
    /**
     * Single row of cells, vertically centred on the 16px icon (its centre is at y 110). Two rows start at y 102, the second one 9px lower.
     */
    private static final int CELL_SINGLE_Y = 106;
    private static final int CELL_ROW_TOP = 102;
    private static final int CELL_ROW_STEP = 9;
    private static final int CLEAR_BUTTON_X = 176;
    private static final int CLEAR_BUTTON_Y = 102;
    private static final int CLEAR_BUTTON_SIZE = 17;
    /**
     * The unlink icon keeps the proportion it had on the 15px button, 11 to 15, so it is 12px on the 17px button.
     * Its visible pixels are x 1 to 15 and y 0 to 15 of its 16px canvas, measured from the texture.
     */
    private static final int CLEAR_ICON_SIZE = Math.round(CLEAR_BUTTON_SIZE * 11 / 15F);
    private static final int CLEAR_ICON_INK_LEFT = 1;
    private static final int CLEAR_ICON_INK_TOP = 0;
    private static final int CLEAR_ICON_INK_RIGHT = 15;
    private static final int CLEAR_ICON_INK_BOTTOM = 15;

    /**
     * The storage header's controls sit in one row of 17px, from y 24 to 40, just above the inset. The clear button is right aligned with the
     * inset's right edge, x 196. The leave button and the shared count sit 2px to its left, for a shared member, and the title stops before them.
     * The whole row moves together, so the leave button stays level with the clear button.
     */
    private static final int HEADER_CONTROL_Y = 24;
    private static final int STORAGE_CLEAR_X = 8 + 188 - CLEAR_BUTTON_SIZE;
    private static final int STORAGE_LEAVE_X = STORAGE_CLEAR_X - 2 - CLEAR_BUTTON_SIZE;
    private static final int STORAGE_SHARED_X = STORAGE_LEAVE_X - 2 - ZONE_LABEL_WIDTH;
    private static final int TITLE_X = 28;
    private static final int TITLE_WIDTH = 160;
    private static final int TITLE_GAP = 2;
    /**
     * The crafting job's tablet slot, relative to the tab, in the header row beside the title. Its item is at x 172, its sprite reaches x 191.
     */
    private static final int JOB_TABLET_X = 172;

    /**
     * The vanilla font's visible rows inside a line, measured from the font texture. Digits and brackets use rows 0 to 6 of their 8px cell,
     * the "+" uses rows 1 to 5. A text widget draws its line from its top edge.
     */
    private static final int TEXT_INK_TOP = 0;
    private static final int TEXT_INK_HEIGHT = 7;
    private static final int PLUS_INK_TOP = 1;
    private static final int PLUS_INK_HEIGHT = 5;
    /**
     * The zone label's line top, so its visible digits are centred on the strip.
     */
    private static final int ZONE_LABEL_Y = centredTextY(STRIP_Y, STRIP_HEIGHT, TEXT_INK_TOP, TEXT_INK_HEIGHT);
    /**
     * The shared count wraps to two lines of 9px. Its visible rows run from the first line's row 0 to the second line's row 6, 16 rows in all,
     * centred on the 17px header control.
     */
    private static final int SHARED_LABEL_Y = centredTextY(HEADER_CONTROL_Y, CLEAR_BUTTON_SIZE, TEXT_INK_TOP, WrappedTextWidget.LINE_HEIGHT + TEXT_INK_HEIGHT);

    /**
     * @return the line top at which the visible pixels of a font text of the given height are centred in the box
     */
    private static int centredTextY(int boxY, int boxHeight, int inkTop, int inkHeight) {
        return boxY + (boxHeight - inkHeight) / 2 - inkTop;
    }

    private static final int HEADING_COLOR = 0xFFEBAC26;
    private static final int LIST_COLOR = 0xFFF6E2B8;
    private static final int EXPLANATION_COLOR = 0xFFB0A89A;
    private static final int HINT_COLOR = 0xFF3FA59A;
    private static final int MISSING_COLOR = 0xFFFF5555;

    private final StyleContext style = GuiStyles.context();
    /**
     * The tab's left and top edges on screen, where the widgets' tab-relative positions start.
     */
    private int left;
    private int top;
    private WrappedTextWidget jobTitleText;
    private GuiSpriteWidget optionInset;
    private GuiSpriteWidget divider;
    private ScrollListWidget<JobOption> optionList;
    private TooltipAreaWidget axiomEffects;
    private GuiSpriteWidget zoneStripInset;
    private GuiSpriteWidget zoneIcon;
    private WrappedTextWidget zoneLabel;
    private TooltipAreaWidget zoneHint;
    private final ContainerCells deposit = new ContainerCells(ContainerRole::canDeposit, DEPOSIT_X, DEPOSIT_CELLS_X, "icon_deposit",
            "gui.principiamagica.golem.deposit.title", "gui.principiamagica.golem.deposit.description");
    private final ContainerCells supply = new ContainerCells(ContainerRole::canSupply, SUPPLY_X, SUPPLY_CELLS_X, "icon_supply",
            "gui.principiamagica.golem.supply.title", "gui.principiamagica.golem.supply.description");
    /**
     * The storage job's containers, grouped by role. It has no options, so its list takes the whole body of the tab.
     */
    private GuiSpriteWidget storageInset;
    private ScrollListWidget<StorageRow> containerList;
    private ScaledIconButtonWidget clearLinksButton;
    /**
     * The shared storage row. A storage job has no zone, so its header shows the member count and a leave button, beside the clear button.
     */
    private WrappedTextWidget sharedLabel;
    private TooltipAreaWidget sharedHint;
    private ScaledIconButtonWidget leaveSharedButton;
    /**
     * The Recipe Tablet of the crafting job, in the header right of the title. Shown for the crafting job only.
     */
    private final GolemMenu menu;
    private final ContentRect screen;
    private GuiSpriteWidget tabletBackground;
    private TooltipAreaWidget tabletHint;

    JobTab(Supplier<GolemView> viewSupplier, GolemMenu menu, ContentRect screen) {
        super(viewSupplier);
        this.menu = menu;
        this.screen = screen;
    }

    @Override
    public Component title() {
        return Component.translatable("gui.principiamagica.golem.tab.job");
    }

    @Override
    public TabIcon icon() {
        TabIcon item = (graphics, x, y) -> {
            ItemStack stack = this.axiomStack();
            graphics.item(stack.isEmpty() ? new ItemStack(ItemRegistry.AXIOM_OF_HARVEST.get()) : stack, x, y);
        };
        return GuiStyles.tabIcon(item);
    }

    @Override
    protected void build(ContentRect bounds) {
        this.left = bounds.x();
        this.top = bounds.y();
        this.add(new ItemIconWidget(bounds.x() + 8, bounds.y() + 26, ItemIconWidget.SIZE, this::axiomStack));
        this.axiomEffects = this.add(new TooltipAreaWidget(bounds.x() + 8, bounds.y() + 26, ICON_SIZE, ICON_SIZE, Component.empty()));
        this.jobTitleText = this.add(new WrappedTextWidget(bounds.x() + TITLE_X, bounds.y() + 30, TITLE_WIDTH, this::jobTitle)
                .withStyle(this.style).withMaxLines(1));

        this.optionInset = this.add(new GuiSpriteWidget(bounds.x() + 8, bounds.y() + 42, 188, 52, this.sprite("inset")));
        this.optionList = this.add(new ScrollListWidget<JobOption>(bounds.x() + LIST_X, bounds.y() + LIST_Y, LIST_WIDTH, LIST_HEIGHT, ROW_HEIGHT,
                this::renderOption, this::toggleOption)
                .withStyle(this.style)
                .withTooltips(option -> Component.translatable(option.descriptionKey()))
                .withNarration(option -> CommonComponents.optionNameValue(Component.translatable(option.translationKey()),
                        CommonComponents.optionStatus(this.isOn(option)))));

        this.divider = this.add(new GuiSpriteWidget(bounds.x() + 8, bounds.y() + 95, 188, 3, this.sprite("divider")));

        this.storageInset = this.add(new GuiSpriteWidget(bounds.x() + 8, bounds.y() + 42, 188, STORAGE_INSET_HEIGHT, this.sprite("inset")));
        this.containerList = this.add(new ScrollListWidget<StorageRow>(bounds.x() + LIST_X, bounds.y() + LIST_Y, LIST_WIDTH, STORAGE_LIST_HEIGHT, ROW_HEIGHT,
                this::renderStorageRow, row -> {
                })
                .withStyle(this.style)
                .withTooltips(this::storageRowTooltip)
                .withNarration(this::storageRowLabel));

        this.zoneStripInset = this.add(new GuiSpriteWidget(bounds.x() + 8, bounds.y() + STRIP_Y, 188, STRIP_HEIGHT, this.sprite("inset")));

        this.zoneIcon = this.add(new GuiSpriteWidget(bounds.x() + ZONE_X, bounds.y() + ICON_Y, ICON_SIZE, ICON_SIZE, this.sprite("icon_zone")));
        this.zoneLabel = this.add(new WrappedTextWidget(bounds.x() + ZONE_LABEL_X, bounds.y() + ZONE_LABEL_Y, ZONE_LABEL_WIDTH, this::zoneText).withStyle(this.style).withMaxLines(1));
        this.zoneHint = this.add(new TooltipAreaWidget(bounds.x() + 8, bounds.y() + STRIP_Y, 60, STRIP_HEIGHT, Component.empty()));

        this.deposit.build(bounds);
        this.supply.build(bounds);

        MutableComponent clearTooltip = Component.empty()
                .append(Component.translatable("gui.principiamagica.golem.clear_links.title").withStyle(Style.EMPTY.withColor(HEADING_COLOR).withBold(true)))
                .append(line(Component.translatable("gui.principiamagica.golem.clear_links.description"), Style.EMPTY.withColor(EXPLANATION_COLOR)));
        this.clearLinksButton = this.add(new ScaledIconButtonWidget(bounds.x() + CLEAR_BUTTON_X, bounds.y() + CLEAR_BUTTON_Y,
                CLEAR_BUTTON_SIZE, GuiStyles.sprite("icon_unlink"), CLEAR_ICON_SIZE,
                CLEAR_ICON_INK_LEFT, CLEAR_ICON_INK_TOP, CLEAR_ICON_INK_RIGHT, CLEAR_ICON_INK_BOTTOM, clearTooltip, this::clearLinks));
        this.clearLinksButton.withStyle(this.style);

        // "Shared by 10" is wider than the label, so it wraps into "Shared" and "by 10", two lines that fit the 40px width.
        // A storage job has no zone, so its shared row sits in its header, left of the clear button.
        this.sharedLabel = this.add(new WrappedTextWidget(bounds.x() + STORAGE_SHARED_X, bounds.y() + SHARED_LABEL_Y, ZONE_LABEL_WIDTH, this::sharedText)
                .withStyle(this.style));
        this.sharedHint = this.add(new TooltipAreaWidget(bounds.x() + STORAGE_SHARED_X, bounds.y() + HEADER_CONTROL_Y, ZONE_LABEL_WIDTH,
                CLEAR_BUTTON_SIZE, Component.empty()));
        MutableComponent leaveTooltip = Component.empty()
                .append(Component.translatable("gui.principiamagica.golem.shared.leave.title").withStyle(Style.EMPTY.withColor(HEADING_COLOR).withBold(true)))
                .append(line(Component.translatable("gui.principiamagica.golem.shared.leave.description"), Style.EMPTY.withColor(EXPLANATION_COLOR)));
        this.leaveSharedButton = this.add(new ScaledIconButtonWidget(bounds.x() + STORAGE_LEAVE_X, bounds.y() + HEADER_CONTROL_Y,
                CLEAR_BUTTON_SIZE, GuiStyles.sprite("icon_unlink"), CLEAR_ICON_SIZE,
                CLEAR_ICON_INK_LEFT, CLEAR_ICON_INK_TOP, CLEAR_ICON_INK_RIGHT, CLEAR_ICON_INK_BOTTOM, leaveTooltip, this::leaveSharedStorage));
        this.leaveSharedButton.withStyle(this.style);

        Slot tablet = this.menu.jobTabletSlot();
        this.tabletBackground = this.add(GolemSlotWidgets.background(this.screen, tablet, this.sprite("slot"), -1, -1));
        this.tabletHint = this.add(GolemSlotWidgets.hint(this.screen, tablet, Component.translatable("gui.principiamagica.golem.job_tablet.tooltip")));
    }

    @Override
    public void tick() {
        List<JobOption> options = this.view().job().map(job -> job.value().options()).orElse(List.of());
        this.optionList.setEntries(options);
        this.optionList.tick();

        List<ContainerLink> links = this.view().workplace().links();
        this.clearLinksButton.active = !links.isEmpty();

        boolean hasAxiom = this.view().job().isPresent();
        this.axiomEffects.visible = hasAxiom;
        if (hasAxiom) {
            this.axiomEffects.setText(this.effectsText());
        }

        // A job without a zone (storage) has no options and no zone: its containers take the body. Its clear button and shared row sit in the header.
        boolean zoned = this.view().job().map(job -> job.value().hasZone()).orElse(true);
        this.optionInset.visible = zoned;
        this.optionList.visible = zoned;
        this.divider.visible = zoned;
        this.zoneStripInset.visible = zoned;
        this.storageInset.visible = !zoned;
        this.containerList.visible = !zoned;
        this.clearLinksButton.setX(this.left + (zoned ? CLEAR_BUTTON_X : STORAGE_CLEAR_X));
        this.clearLinksButton.setY(this.top + (zoned ? CLEAR_BUTTON_Y : HEADER_CONTROL_Y));
        this.zoneIcon.visible = zoned;
        this.zoneLabel.visible = zoned;
        this.zoneHint.visible = zoned;
        if (zoned) {
            int zones = this.view().workplace().footprints().size();
            this.zoneHint.setText(hint(Plurals.of("gui.principiamagica.golem.zones.title", zones),
                    "gui.principiamagica.golem.zones.description", null));
        }

        if (!zoned) {
            this.containerList.setEntries(storageRows(links));
            this.containerList.tick();
        }

        // A member of a shared storage shows its member count and the leave button in the header, left of the clear button
        boolean shared = !zoned && this.view().sharedStorage().isPresent();
        this.sharedLabel.visible = shared;
        this.sharedHint.visible = shared;
        this.leaveSharedButton.visible = shared;
        this.leaveSharedButton.active = shared;
        if (shared) {
            this.sharedHint.setText(sharedTooltip());
        }

        // The title stops before the controls at its right: the shared count and leave button if shared, else the clear button
        // The crafting job's tablet sits in the header, so the title stops before it
        boolean crafting = this.view().job().map(job -> job.value() instanceof CraftingJob).orElse(false);
        this.tabletBackground.visible = crafting;
        this.tabletHint.visible = crafting;
        int titleWidth = zoned ? (crafting ? JOB_TABLET_X - TITLE_GAP - TITLE_X : TITLE_WIDTH)
                : ((shared ? STORAGE_SHARED_X : STORAGE_CLEAR_X) - TITLE_GAP - TITLE_X);
        this.jobTitleText.setWidth(titleWidth);

        this.deposit.tick(links, zoned);
        this.supply.tick(links, zoned);
    }

    private ItemStack axiomStack() {
        GolemEntity golem = this.view().golem();
        Imbuement imbuement = golem != null ? golem.getSpec().imbuement().orElse(null) : null;
        return this.view().job().map(job -> AxiomItem.createStack(job, imbuement)).orElse(ItemStack.EMPTY);
    }

    /**
     * @return the job's name
     */
    private Component jobTitle() {
        return GolemGuiText.jobName(this.view());
    }

    /**
     * @return the effect lines of the axiom, one per line, see {@link AxiomEffects#tooltip}
     */
    private Component effectsText() {
        GolemEntity golem = this.view().golem();
        if (golem == null) {
            return Component.empty();
        }

        MutableComponent text = Component.empty();
        for (Component line : AxiomEffects.tooltip(golem.getSpec().effectiveImbuement(), AxiomEffects.sapEffect(golem.getSpec()))) {
            if (!text.getSiblings().isEmpty()) {
                text.append(Component.literal("\n"));
            }
            text.append(line);
        }
        return text;
    }

    private boolean isOn(JobOption option) {
        return this.view().workplace().options().get(option);
    }

    private void toggleOption(JobOption option) {
        Networking.sendToServer(new MessageSetJobOption(this.golemId(), option.key(), !this.isOn(option)));
    }

    /**
     * @return the member count of the shared storage, e.g. "Shared by 3", counting the golem itself
     */
    private Component sharedText() {
        return Component.translatable("gui.principiamagica.golem.shared.count", this.view().sharedMembers().size());
    }

    private Component sharedTooltip() {
        return Component.empty()
                .append(Component.translatable("gui.principiamagica.golem.shared.title").withStyle(Style.EMPTY.withColor(HEADING_COLOR).withBold(true)))
                .append(line(Component.translatable("gui.principiamagica.golem.shared.description"), Style.EMPTY.withColor(EXPLANATION_COLOR)));
    }

    /**
     * Asks the server to disconnect this golem from its shared storage. The golem keeps the links it had.
     */
    private void leaveSharedStorage() {
        Networking.sendToServer(new MessageLeaveSharedStorage(this.golemId()));
    }

    /**
     * Asks the server to remove all container links. The server syncs the workplace back, which updates the strip.
     */
    private void clearLinks() {
        Networking.sendToServer(new MessageClearContainerLinks(this.golemId()));
    }

    /**
     * Draws the option's name on the left and its switch on the right. The name is cut before the switch, never behind it.
     */
    private void renderOption(GuiGraphicsExtractor graphics, JobOption option, int index, int x, int y, int width, int height, boolean hovered, int textColor) {
        ToggleRow.draw(graphics, this.style, Component.translatable(option.translationKey()), this.isOn(option), x, y, width, height, hovered, textColor);
    }

    private Component zoneText() {
        return Plurals.of("gui.principiamagica.golem.zones", this.view().workplace().footprints().size());
    }

    /**
     * @return how many of the containers of a role get a cell: all of them, or the first three when there are more than the four cells hold
     */
    private static int shownCount(int count) {
        return count > CELL_COUNT ? CELL_COUNT - 1 : count;
    }

    /**
     * @return the block icon of the container: its block item, or a barrier if it is missing or has no item
     */
    private ItemStack stackOf(ContainerLink link) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return ItemStack.EMPTY;
        }

        if (LinkRenderer.isMissing(level, link.pos())) {
            return new ItemStack(Items.BARRIER);
        }

        ItemStack stack = new ItemStack(level.getBlockState(link.pos()).getBlock().asItem());
        return stack.isEmpty() ? new ItemStack(Items.BARRIER) : stack;
    }

    /**
     * @return the tooltip of one container: its block name, role, position, and the Stylus hint. A missing container is named in red.
     */
    private Component slotTooltip(ContainerLink link) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return Component.empty();
        }

        boolean missing = LinkRenderer.isMissing(level, link.pos());
        Component name = missing
                ? Component.translatable("gui.principiamagica.golem.missing_container")
                : level.getBlockState(link.pos()).getBlock().getName();
        MutableComponent tooltip = Component.empty().append(name.copy().withStyle(Style.EMPTY.withColor(missing ? MISSING_COLOR : HEADING_COLOR).withBold(true)));
        tooltip.append(line(Component.translatable("golem_role.principiamagica." + link.role().getSerializedName()), Style.EMPTY.withColor(LIST_COLOR)));
        tooltip.append(line(Component.translatable("gui.principiamagica.golem.task_at", GolemGuiText.formatPos(link.pos())), Style.EMPTY.withColor(EXPLANATION_COLOR)));
        return tooltip.append(line(Component.translatable("gui.principiamagica.golem.workplace.tooltip"), Style.EMPTY.withColor(HINT_COLOR).withItalic(true)));
    }

    /**
     * @return the names of the containers with their positions, a missing container in red
     */
    private static List<Component> containerNames(List<ContainerLink> links, Level level) {
        List<Component> names = new ArrayList<>();
        for (ContainerLink link : links) {
            boolean missing = LinkRenderer.isMissing(level, link.pos());
            Component name = missing
                    ? Component.translatable("gui.principiamagica.golem.missing_container").withStyle(Style.EMPTY.withColor(MISSING_COLOR))
                    : level.getBlockState(link.pos()).getBlock().getName();
            MutableComponent at = Component.translatable("gui.principiamagica.golem.task_at", GolemGuiText.formatPos(link.pos()));
            names.add(name.copy().append(" ").append(at.withStyle(Style.EMPTY.withColor(missing ? MISSING_COLOR : EXPLANATION_COLOR))));
        }

        return names;
    }

    /**
     * The tooltip of the overflow cell: how many more containers there are, and the ones it does not show.
     */
    private static Component moreTooltip(List<Component> names) {
        MutableComponent tooltip = Component.empty().append(Component.translatable("gui.principiamagica.golem.containers.more", names.size())
                .withStyle(Style.EMPTY.withColor(HEADING_COLOR).withBold(true)));
        for (Component name : names) {
            tooltip.append(line(Component.literal("• ").append(name), Style.EMPTY.withColor(LIST_COLOR)));
        }

        return tooltip.append(line(Component.translatable("gui.principiamagica.golem.workplace.tooltip"), Style.EMPTY.withColor(HINT_COLOR).withItalic(true)));
    }

    /**
     * The tooltip of a part of the strip: a gold heading, the containers as a list if the part lists them, a grey line on what the part
     * means, and the Stylus hint in italic.
     *
     * @param title the heading, e.g. "Work zones: 2"
     * @param descriptionKey the lang key of what the part means
     * @param names the containers, or null if the part does not list containers
     */
    private static Component hint(Component title, String descriptionKey, List<Component> names) {
        MutableComponent tooltip = Component.empty().append(title.copy().withStyle(Style.EMPTY.withColor(HEADING_COLOR).withBold(true)));
        if (names != null) {
            if (names.isEmpty()) {
                tooltip.append(line(Component.translatable("gui.principiamagica.golem.none_linked"), Style.EMPTY.withColor(EXPLANATION_COLOR)));
            }

            for (Component name : names) {
                tooltip.append(line(Component.literal("• ").append(name), Style.EMPTY.withColor(LIST_COLOR)));
            }
        }

        return tooltip
                .append(line(Component.translatable(descriptionKey), Style.EMPTY.withColor(EXPLANATION_COLOR)))
                .append(line(Component.translatable("gui.principiamagica.golem.workplace.tooltip"), Style.EMPTY.withColor(HINT_COLOR).withItalic(true)));
    }

    /**
     * @return a new line of the tooltip with the text in the style
     */
    private static MutableComponent line(Component text, Style style) {
        return Component.literal("\n").append(text.copy().withStyle(style));
    }

    /**
     * The storage list's rows: a group heading, a container of a group, or the line that a group has no container.
     * The heading and the line carry the group's role; a container row carries its link, a heading the number of containers in its group.
     */
    private record StorageRow(RowKind kind, ContainerRole role, ContainerLink link, int count) {
    }

    private enum RowKind {
        HEADER,
        CONTAINER,
        EMPTY
    }

    /**
     * @return the storage rows in group order: each group's heading, then its containers, or its empty line if it has none
     */
    private static List<StorageRow> storageRows(List<ContainerLink> links) {
        List<StorageRow> rows = new ArrayList<>();
        for (ContainerRole role : STORAGE_ROLES) {
            List<ContainerLink> matching = links.stream().filter(link -> link.role() == role).toList();
            rows.add(new StorageRow(RowKind.HEADER, role, null, matching.size()));
            if (matching.isEmpty()) {
                rows.add(new StorageRow(RowKind.EMPTY, role, null, 0));
            }

            for (ContainerLink link : matching) {
                rows.add(new StorageRow(RowKind.CONTAINER, role, link, 0));
            }
        }

        return rows;
    }

    /**
     * @return the lang key of a group's title or description, e.g. "gui.principiamagica.golem.intake.title"
     */
    private static String groupKey(ContainerRole role, String part) {
        return "gui.principiamagica.golem." + role.getSerializedName() + "." + part;
    }

    /**
     * @return the group's mode icon, the same icon the stylus and the world use for it
     */
    private GuiSprite modeSprite(ContainerRole role) {
        return this.sprite("icon_" + role.getSerializedName());
    }

    /**
     * Draws a heading as its mode icon and "Intake (2)", a container as its block icon, name and position with the name in red if it is missing,
     * and an empty group as "None linked".
     */
    private void renderStorageRow(GuiGraphicsExtractor graphics, StorageRow row, int index, int x, int y, int width, int height, boolean hovered, int textColor) {
        Font font = Minecraft.getInstance().font;
        int textY = y + (height - TEXT_INK_HEIGHT) / 2 - TEXT_INK_TOP;
        int right = x + width - LABEL_MARGIN;
        switch (row.kind()) {
            case HEADER -> {
                this.modeSprite(row.role()).extractRenderState(graphics, x + 2, y);
                String title = Component.translatable(groupKey(row.role(), "title")).getString() + " (" + row.count() + ")";
                graphics.text(font, font.plainSubstrByWidth(title, right - (x + GROUP_TEXT_X)), x + GROUP_TEXT_X, textY, HEADING_COLOR, false);
            }
            case CONTAINER -> {
                graphics.item(this.stackOf(row.link()), x + ROW_ICON_X, y);
                Level level = Minecraft.getInstance().level;
                if (level == null) {
                    return;
                }

                boolean missing = LinkRenderer.isMissing(level, row.link().pos());
                String name = missing
                        ? Component.translatable("gui.principiamagica.golem.missing_container").getString()
                        : level.getBlockState(row.link().pos()).getBlock().getName().getString();
                String shown = font.plainSubstrByWidth(name, right - (x + ROW_TEXT_X));
                graphics.text(font, shown, x + ROW_TEXT_X, textY, missing ? MISSING_COLOR : LIST_COLOR, false);

                int posX = x + ROW_TEXT_X + font.width(shown) + ROW_TEXT_GAP;
                String pos = font.plainSubstrByWidth(GolemGuiText.formatPos(row.link().pos()), right - posX);
                if (!pos.isEmpty()) {
                    graphics.text(font, pos, posX, textY, EXPLANATION_COLOR, false);
                }
            }
            case EMPTY -> graphics.text(font, Component.translatable("gui.principiamagica.golem.none_linked").getString(), x + ROW_TEXT_X, textY,
                    EXPLANATION_COLOR, false);
        }
    }

    /**
     * @return a heading's group description with the Stylus hint, or a container's tooltip
     */
    private Component storageRowTooltip(StorageRow row) {
        if (row.kind() == RowKind.CONTAINER) {
            return this.slotTooltip(row.link());
        }

        return hint(Component.translatable(groupKey(row.role(), "title")), groupKey(row.role(), "description"), null);
    }

    /**
     * @return the text a screen reader gets for the row
     */
    private Component storageRowLabel(StorageRow row) {
        return switch (row.kind()) {
            case HEADER -> Component.translatable(groupKey(row.role(), "title"));
            case CONTAINER -> {
                Level level = Minecraft.getInstance().level;
                yield level == null ? Component.empty() : containerNames(List.of(row.link()), level).getFirst();
            }
            case EMPTY -> Component.translatable("gui.principiamagica.golem.none_linked");
        };
    }

    private GuiSprite sprite(String name) {
        return this.style.sprite(GuiStyles.part(name), GuiStyles.sprite(name));
    }

    /**
     * The containers of one role: the role icon with its summary, and a 2x2 grid of block icons next to it. Up to four containers get a cell;
     * with more, the fourth cell is a "+" that lists the rest. One or two containers sit in a single row, three or four in two rows.
     */
    private final class ContainerCells {

        private final Predicate<ContainerRole> role;
        private final int glyphX;
        private final int gridX;
        private final String iconName;
        private final String titleKey;
        private final String descriptionKey;
        private final ItemIconWidget[] icons = new ItemIconWidget[CELL_COUNT];
        private final TooltipAreaWidget[] hovers = new TooltipAreaWidget[CELL_COUNT];
        private GuiSpriteWidget glyph;
        private TooltipAreaWidget glyphHint;
        private WrappedTextWidget plus;
        private int originX;
        private int originY;

        ContainerCells(Predicate<ContainerRole> role, int glyphX, int gridX, String iconName, String titleKey, String descriptionKey) {
            this.role = role;
            this.glyphX = glyphX;
            this.gridX = gridX;
            this.iconName = iconName;
            this.titleKey = titleKey;
            this.descriptionKey = descriptionKey;
        }

        void build(ContentRect bounds) {
            this.originX = bounds.x();
            this.originY = bounds.y();

            this.glyph = JobTab.this.add(new GuiSpriteWidget(this.originX + this.glyphX, this.originY + ICON_Y, ICON_SIZE, ICON_SIZE, JobTab.this.sprite(this.iconName)));
            this.glyphHint = JobTab.this.add(new TooltipAreaWidget(this.originX + this.glyphX, this.originY + STRIP_Y, ICON_SIZE, STRIP_HEIGHT, Component.empty()));

            for (int i = 0; i < CELL_COUNT; i++) {
                int index = i;
                this.icons[i] = JobTab.this.add(new ItemIconWidget(0, 0, CELL_SIZE, () -> this.stackAt(index)));
                this.hovers[i] = JobTab.this.add(new TooltipAreaWidget(0, 0, CELL_SIZE, CELL_SIZE, Component.empty()));
            }
            this.plus = JobTab.this.add(new WrappedTextWidget(0, 0, CELL_SIZE, () -> Component.literal("+")).withStyle(JobTab.this.style).withMaxLines(1));

            this.layout(0);
        }

        /**
         * @return the containers of this role, in the order they were linked
         */
        private List<ContainerLink> matching(List<ContainerLink> links) {
            return links.stream().filter(link -> this.role.test(link.role())).toList();
        }

        private ItemStack stackAt(int index) {
            List<ContainerLink> matching = this.matching(JobTab.this.view().workplace().links());
            if (index >= shownCount(matching.size()) || index >= matching.size()) {
                return ItemStack.EMPTY;
            }

            return JobTab.this.stackOf(matching.get(index));
        }

        /**
         * Places the cells for the given number of containers of this role.
         */
        private void layout(int count) {
            boolean singleRow = count <= 2;
            for (int i = 0; i < CELL_COUNT; i++) {
                int x = this.originX + this.gridX + (i % 2) * CELL_STEP;
                int y = this.originY + (singleRow ? CELL_SINGLE_Y : CELL_ROW_TOP + (i / 2) * CELL_ROW_STEP);
                this.icons[i].setX(x);
                this.icons[i].setY(y);
                this.hovers[i].setX(x);
                this.hovers[i].setY(y);
                if (i == CELL_COUNT - 1) {
                    this.plus.setX(x);
                    this.plus.setY(centredTextY(y, CELL_SIZE, PLUS_INK_TOP, PLUS_INK_HEIGHT));
                }
            }
        }

        void tick(List<ContainerLink> links, boolean enabled) {
            this.glyph.visible = enabled;
            this.glyphHint.visible = enabled;
            if (!enabled) {
                for (int i = 0; i < CELL_COUNT; i++) {
                    this.icons[i].visible = false;
                    this.hovers[i].visible = false;
                }
                this.plus.visible = false;
                return;
            }

            if (this.level() == null) {
                return;
            }

            List<ContainerLink> matching = this.matching(links);
            int count = matching.size();
            int shown = shownCount(count);
            boolean overflowing = count > CELL_COUNT;
            this.layout(count);

            for (int i = 0; i < CELL_COUNT; i++) {
                boolean icon = i < shown;
                boolean more = overflowing && i == CELL_COUNT - 1;
                this.icons[i].visible = icon;
                this.hovers[i].visible = icon || more;
                if (icon) {
                    this.hovers[i].setText(JobTab.this.slotTooltip(matching.get(i)));
                } else if (more) {
                    this.hovers[i].setText(moreTooltip(containerNames(matching.subList(shown, count), this.level())));
                }
            }
            this.plus.visible = overflowing;

            this.glyphHint.setText(hint(Component.translatable(this.titleKey), this.descriptionKey,
                    containerNames(matching, this.level())));
        }

        private Level level() {
            return Minecraft.getInstance().level;
        }
    }

}
