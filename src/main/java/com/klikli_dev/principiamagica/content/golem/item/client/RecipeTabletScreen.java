// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.item.MachineTabletAction;
import com.klikli_dev.principiamagica.content.golem.item.MachineTabletHints;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletLayout;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletMenu;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletTransfer;
import com.klikli_dev.principiamagica.content.golem.item.TabletAction;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipes;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageMachineTabletAction;
import com.klikli_dev.principiamagica.network.messages.MessageTabletAction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * The Recipe Tablet screen, in two forms, switched with the tabs at the top.
 * <p>
 * The Crafting form is a ghost 3x3 grid that holds one item per cell, the recipe's result as a preview, and a clear button. The Machine form is a
 * machine cell with its tie, a row of up to nine input cells with their counts, the output cell, a time limit button and the notes. Both forms sit
 * below the tabs, with the player's inventory below them, so an item can be picked up and clicked onto a cell.
 * <p>
 * The cells are not slots. A click with an item on the cursor sets the cell to one of that item; an empty hand, or a right click, clears it. The item on
 * the cursor is never used up. Every edit is sent as a {@link TabletAction} or a {@link MachineTabletAction}, and the server checks the Stylus and
 * writes the form. The amount of an input or the output changes by the scroll wheel, or by the plus and minus buttons for the selected cell, which is
 * the last cell set or scrolled, or else the last input.
 * <p>
 * Without a Stylus in the inventory the screen is read-only: the buttons are disabled with their reason, and a note explains that a Stylus writes the
 * tablet.
 */
public class RecipeTabletScreen extends AbstractContainerScreen<RecipeTabletMenu> {

    public static final int WIDTH = RecipeTabletLayout.WIDTH;
    public static final int HEIGHT = RecipeTabletLayout.HEIGHT;

    /**
     * The two forms of the tablet, see the class comment.
     */
    public enum Form {
        CRAFTING,
        MACHINE
    }

    /**
     * The machine cell, as the target of a click or a selection; the inputs are 0 to {@link RecipeTabletLayout#INPUTS} minus one, and the output is
     * {@link #OUTPUT_CELL}.
     */
    public static final int MACHINE_CELL = -1;
    public static final int OUTPUT_CELL = RecipeTabletLayout.INPUTS;

    private static final int NO_SELECTION = -2;

    /**
     * The time limits the time button cycles through, in seconds, zero for no time limit.
     */
    private static final int[] TIME_LIMITS = {0, 30, 60, 120, 300, 600, 1800};

    private Form form = Form.CRAFTING;
    private int selected = NO_SELECTION;

    private @Nullable StyledButton clear;
    private @Nullable StyledButton craftingTab;
    private @Nullable StyledButton machineTab;
    private @Nullable StyledButton minus;
    private @Nullable StyledButton plus;
    private @Nullable StyledButton time;
    private @Nullable StyledButton untie;
    private final Cell[] cells = new Cell[TabletRecipe.SIZE];
    private final Cell[] inputs = new Cell[RecipeTabletLayout.INPUTS];
    private @Nullable Cell machineCell;
    private @Nullable Cell outputCell;
    private @Nullable Result result;
    private @Nullable Component note;
    private boolean noteIsHint;

    public RecipeTabletScreen(RecipeTabletMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, WIDTH, HEIGHT);
    }

    /**
     * @return the form the screen shows
     */
    public Form form() {
        return this.form;
    }

    /**
     * @return the crafting cell's area on screen, cells in row order
     */
    public Rect area(int index) {
        return new Rect(this.leftPos + RecipeTabletLayout.cellX(index), this.topPos + RecipeTabletLayout.cellY(index),
                RecipeTabletLayout.SLOT, RecipeTabletLayout.SLOT);
    }

    /**
     * @return the area of a machine target on screen: {@link #MACHINE_CELL}, an input index, or {@link #OUTPUT_CELL}
     */
    public Rect machineArea(int target) {
        if (target == MACHINE_CELL) {
            return new Rect(this.leftPos + RecipeTabletLayout.MACHINE_X, this.topPos + RecipeTabletLayout.MACHINE_Y, RecipeTabletLayout.SLOT,
                    RecipeTabletLayout.SLOT);
        }
        if (target == OUTPUT_CELL) {
            return new Rect(this.leftPos + RecipeTabletLayout.OUTPUT_X, this.topPos + RecipeTabletLayout.OUTPUT_Y, RecipeTabletLayout.SLOT,
                    RecipeTabletLayout.SLOT);
        }
        return new Rect(this.leftPos + RecipeTabletLayout.inputX(target), this.topPos + RecipeTabletLayout.INPUT_Y, RecipeTabletLayout.SLOT,
                RecipeTabletLayout.SLOT);
    }

    /**
     * @return the whole screen's area on screen, for JEI to keep its overlays off
     */
    public Rect bounds() {
        return new Rect(this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
    }

    @Override
    protected void init() {
        super.init();
        this.addRenderableWidget(new Canvas(this, this.leftPos, this.topPos, this.imageWidth, this.imageHeight));
        for (int index = 0; index < this.cells.length; index++) {
            Rect cell = this.area(index);
            this.cells[index] = new Cell(cell.x(), cell.y());
            this.addRenderableWidget(this.cells[index]);
        }
        Rect resultArea = new Rect(this.leftPos + RecipeTabletLayout.RESULT_X, this.topPos + RecipeTabletLayout.RESULT_Y,
                RecipeTabletLayout.SLOT, RecipeTabletLayout.SLOT);
        this.result = this.addRenderableWidget(new Result(resultArea.x(), resultArea.y()));
        this.clear = this.addRenderableWidget(new StyledButton(this.leftPos + RecipeTabletLayout.CLEAR_X, this.topPos + RecipeTabletLayout.CLEAR_Y,
                RecipeTabletLayout.CLEAR_WIDTH, RecipeTabletLayout.CLEAR_HEIGHT, Component.translatable("gui.principiamagica.recipe_tablet.clear"),
                this::clear));

        this.craftingTab = this.addRenderableWidget(new StyledButton(this.leftPos + RecipeTabletLayout.CRAFTING_TAB_X,
                this.topPos + RecipeTabletLayout.TABS_Y, RecipeTabletLayout.TAB_WIDTH, RecipeTabletLayout.TAB_HEIGHT,
                Component.translatable("gui.principiamagica.recipe_tablet.tab.crafting"), () -> this.setForm(Form.CRAFTING), true));
        this.machineTab = this.addRenderableWidget(new StyledButton(this.leftPos + RecipeTabletLayout.MACHINE_TAB_X,
                this.topPos + RecipeTabletLayout.TABS_Y, RecipeTabletLayout.TAB_WIDTH, RecipeTabletLayout.TAB_HEIGHT,
                Component.translatable("gui.principiamagica.recipe_tablet.tab.machine"), () -> this.setForm(Form.MACHINE), true));

        Rect machine = this.machineArea(MACHINE_CELL);
        this.machineCell = this.addRenderableWidget(new Cell(machine.x(), machine.y()));
        for (int index = 0; index < this.inputs.length; index++) {
            Rect input = this.machineArea(index);
            this.inputs[index] = this.addRenderableWidget(new Cell(input.x(), input.y()));
        }
        Rect output = this.machineArea(OUTPUT_CELL);
        this.outputCell = this.addRenderableWidget(new Cell(output.x(), output.y()));

        this.minus = this.addRenderableWidget(new StyledButton(this.leftPos + RecipeTabletLayout.MINUS_X,
                this.topPos + RecipeTabletLayout.AMOUNT_Y, RecipeTabletLayout.AMOUNT_BUTTON, RecipeTabletLayout.AMOUNT_BUTTON,
                Component.literal("-"), () -> this.adjust(-1)));
        this.plus = this.addRenderableWidget(new StyledButton(this.leftPos + RecipeTabletLayout.PLUS_X,
                this.topPos + RecipeTabletLayout.AMOUNT_Y, RecipeTabletLayout.AMOUNT_BUTTON, RecipeTabletLayout.AMOUNT_BUTTON,
                Component.literal("+"), () -> this.adjust(1)));
        this.time = this.addRenderableWidget(new StyledButton(this.leftPos + RecipeTabletLayout.TIME_X, this.topPos + RecipeTabletLayout.TIME_Y,
                RecipeTabletLayout.TIME_WIDTH, RecipeTabletLayout.TIME_HEIGHT, Component.empty(), () -> this.cycleTime(1)));
        this.untie = this.addRenderableWidget(new StyledButton(this.leftPos + RecipeTabletLayout.TIE_BUTTON_X,
                this.topPos + RecipeTabletLayout.TIE_BUTTON_Y, RecipeTabletLayout.TIE_BUTTON_SIZE, RecipeTabletLayout.TIE_BUTTON_SIZE,
                Component.literal("x"), this::untie));
        this.refreshHints();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.minecraft != null && this.minecraft.player != null && !this.menu.stillValid(this.minecraft.player)) {
            this.onClose();
            return;
        }
        this.refreshHints();
    }

    /**
     * Shows one form and hides the other. Switching forms sends nothing: each form keeps what is written on the tablet, see
     * {@link RecipeTabletMenu}.
     */
    private void setForm(Form next) {
        this.form = next;
        this.selected = NO_SELECTION;
        this.refreshHints();
    }

    /**
     * Shows the widgets of the current form, and updates the tooltips, the notes and the buttons from the tablet as it is now.
     */
    private void refreshHints() {
        boolean crafting = this.form == Form.CRAFTING;
        for (Cell cell : this.cells) {
            cell.visible = crafting;
        }
        setVisible(this.result, crafting);
        setVisible(this.clear, crafting);
        setVisible(this.machineCell, !crafting);
        setVisible(this.outputCell, !crafting);
        for (Cell input : this.inputs) {
            input.visible = !crafting;
        }
        setVisible(this.minus, !crafting);
        setVisible(this.plus, !crafting);
        setVisible(this.time, !crafting);
        Optional<MachineRecipe> machine = this.machine();
        setVisible(this.untie, !crafting && machine.isPresent() && machine.get().tied().isPresent());
        if (this.craftingTab != null) {
            this.craftingTab.selected = crafting;
        }
        if (this.machineTab != null) {
            this.machineTab.selected = !crafting;
        }

        if (crafting) {
            this.refreshCrafting();
        } else {
            this.refreshMachine(machine);
        }
    }

    private static void setVisible(@Nullable AbstractWidget widget, boolean visible) {
        if (widget != null) {
            widget.visible = visible;
        }
    }

    private void refreshCrafting() {
        List<ItemStack> pattern = this.menu.pattern();
        for (int index = 0; index < this.cells.length; index++) {
            ItemStack stack = pattern.get(index);
            this.cells[index].setTooltip(stack.isEmpty() ? null : Tooltip.create(stack.getHoverName()));
        }

        ItemStack made = this.result();
        if (this.result != null) {
            this.result.setTooltip(made.isEmpty() ? null : Tooltip.create(Component.translatable("tooltip.principiamagica.recipe_tablet.result",
                    made.getHoverName(), made.getCount())));
        }

        if (this.clear != null) {
            boolean blank = pattern.stream().allMatch(ItemStack::isEmpty);
            Component reason = !this.menu.hasStylus()
                    ? Component.translatable("gui.principiamagica.recipe_tablet.needs_stylus")
                    : blank ? Component.translatable("gui.principiamagica.recipe_tablet.nothing_to_clear") : null;
            this.clear.active = reason == null;
            this.clear.setTooltip(reason == null ? null : Tooltip.create(reason));
        }
    }

    /**
     * Updates the machine form: the cells' tooltips, the time button, the selection, and the note.
     */
    private void refreshMachine(Optional<MachineRecipe> machine) {
        MachineRecipe recipe = machine.orElse(null);
        int size = recipe == null ? 0 : recipe.inputs().size();

        if (this.machineCell != null) {
            this.machineCell.setTooltip(Tooltip.create(recipe == null
                    ? Component.translatable("tooltip.principiamagica.recipe_tablet.machine.cell_empty")
                    : Component.translatable("tooltip.principiamagica.recipe_tablet.machine.cell", this.machineName(recipe))));
        }
        for (int index = 0; index < this.inputs.length; index++) {
            ItemStack stack = recipe == null || index >= size ? ItemStack.EMPTY : recipe.inputs().get(index).item();
            int count = recipe == null || index >= size ? 0 : recipe.inputs().get(index).count();
            this.inputs[index].setTooltip(index > size ? null : Tooltip.create(stack.isEmpty()
                    ? Component.translatable("tooltip.principiamagica.recipe_tablet.machine.input_empty", index + 1)
                    : Component.translatable("tooltip.principiamagica.recipe_tablet.machine.input", index + 1, count, stack.getHoverName())));
        }
        if (this.outputCell != null) {
            ItemStack output = recipe == null ? ItemStack.EMPTY : recipe.output();
            this.outputCell.setTooltip(output.isEmpty()
                    ? Tooltip.create(Component.translatable("tooltip.principiamagica.recipe_tablet.machine.output_empty"))
                    : Tooltip.create(Component.translatable("tooltip.principiamagica.recipe_tablet.machine.output", output.getHoverName(),
                            output.getCount())));
        }

        if (this.time != null) {
            int seconds = recipe == null ? 0 : recipe.timeLimit().orElse(0);
            Component value = seconds == 0 ? Component.translatable("gui.principiamagica.recipe_tablet.machine.time.default")
                    : Component.translatable("gui.principiamagica.recipe_tablet.machine.time.seconds", seconds);
            this.time.setMessage(Component.translatable("gui.principiamagica.recipe_tablet.machine.time", value));
            this.time.active = this.menu.hasStylus() && recipe != null;
            this.time.setTooltip(Tooltip.create(Component.translatable("tooltip.principiamagica.recipe_tablet.machine.time")));
        }
        if (this.untie != null) {
            this.untie.setTooltip(Tooltip.create(Component.translatable("tooltip.principiamagica.recipe_tablet.machine.untie")));
        }

        int target = this.selection(recipe);
        boolean amountShown = target != NO_SELECTION && this.menu.hasStylus();
        if (this.minus != null) {
            this.minus.active = amountShown;
        }
        if (this.plus != null) {
            this.plus.active = amountShown;
        }

        this.noteIsHint = false;
        this.note = this.machineNote(recipe);
    }

    /**
     * @return the target whose amount the buttons change: the selected cell if it holds something, else the last input, else the output, else
     * {@link #NO_SELECTION}
     */
    private int selection(@Nullable MachineRecipe recipe) {
        if (recipe == null) {
            return NO_SELECTION;
        }

        int size = recipe.inputs().size();
        if (this.selected == OUTPUT_CELL && !recipe.output().isEmpty()) {
            return OUTPUT_CELL;
        }
        if (this.selected >= 0 && this.selected < size) {
            return this.selected;
        }
        if (size > 0) {
            return size - 1;
        }
        return recipe.output().isEmpty() ? NO_SELECTION : OUTPUT_CELL;
    }

    /**
     * The note under the machine form: what is missing, or that the form is read-only without a Stylus, or the hint that the output differs from what
     * the vanilla recipe gives. Empty when there is nothing to say.
     */
    private @Nullable Component machineNote(@Nullable MachineRecipe recipe) {
        if (!this.menu.hasStylus()) {
            return Component.translatable("gui.principiamagica.recipe_tablet.machine.needs_stylus");
        }
        if (recipe == null) {
            return Component.translatable(MachineTabletHints.NO_MACHINE_KEY);
        }

        Optional<MachineRecipes.Problem> problem = MachineRecipes.problem(recipe);
        if (problem.isPresent()) {
            return Component.translatable("gui.principiamagica.recipe_tablet.machine.missing",
                    Component.translatable(MachineTabletHints.keyOf(problem.get())));
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return null;
        }
        Optional<ItemStack> vanilla = MachineBatches.vanillaResult(minecraft.level, recipe);
        if (vanilla.isPresent() && !ItemStack.isSameItem(vanilla.get(), recipe.output())) {
            this.noteIsHint = true;
            return Component.translatable(MachineTabletHints.MISMATCH_KEY, this.machineName(recipe), vanilla.get().getHoverName());
        }
        return null;
    }

    /**
     * @return the name of the machine's block, as the item shows it
     */
    private Component machineName(MachineRecipe recipe) {
        return new ItemStack(BuiltInRegistries.BLOCK.getValue(recipe.block()).asItem()).getHoverName();
    }

    /**
     * @return the machine form of the tablet, as it is now, or empty if the tablet holds none
     */
    private Optional<MachineRecipe> machine() {
        return RecipeTabletItem.machineOf(this.menu.tablet());
    }

    /**
     * The screen has no labels of its own: the tabs name the forms, and the title is not drawn under the Crafting tab. The inventory's label is left out
     * too, as on the order board, so the note lines keep their room above the player's inventory.
     */
    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    /**
     * A click on the crafting cells edits them, and a click on a machine target edits the machine form; the rest of the screen works as usual.
     * Clicks on the cells are ignored without a Stylus.
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.form == Form.CRAFTING) {
            for (int index = 0; index < TabletRecipe.SIZE; index++) {
                if (this.area(index).contains(event.x(), event.y())) {
                    if (event.button() == 0) {
                        this.set(index, this.menu.getCarried());
                    } else if (event.button() == 1) {
                        this.set(index, ItemStack.EMPTY);
                    }
                    return true;
                }
            }
        } else {
            for (int target = MACHINE_CELL; target <= OUTPUT_CELL; target++) {
                if (this.machineArea(target).contains(event.x(), event.y())) {
                    this.clickMachine(target, event.button());
                    return true;
                }
            }
            if (this.time != null && this.time.visible && this.time.isMouseOver(event.x(), event.y()) && event.button() == 1) {
                this.cycleTime(-1);
                return true;
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    /**
     * The scroll wheel over an input or the output changes its amount, and selects it.
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.form == Form.MACHINE && scrollY != 0) {
            for (int target = 0; target <= OUTPUT_CELL; target++) {
                if (this.machineArea(target).contains(mouseX, mouseY) && this.machine().isPresent()) {
                    this.selected = target;
                    this.adjust(scrollY > 0 ? 1 : -1);
                    return true;
                }
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /**
     * A click on a machine target. With an item on the cursor it sets the target; with no item, or a right click, it clears the target. A click on an
     * input or the output selects it, see {@link #selection}. A clear of the machine cell removes the machine form, the tie and the inputs with it.
     */
    private void clickMachine(int target, int button) {
        if (!this.menu.hasStylus()) {
            return;
        }

        ItemStack carried = this.menu.getCarried();
        if (button != 0 || carried.isEmpty()) {
            if (target == MACHINE_CELL) {
                send(MachineTabletAction.clearMachine());
            } else if (target == OUTPUT_CELL) {
                send(MachineTabletAction.setOutput(ItemStack.EMPTY));
            } else {
                send(MachineTabletAction.clearInput(target));
            }
            return;
        }

        this.dropMachine(target, carried);
    }

    /**
     * Sets a machine target to one of the stack's item: the machine cell to a block, an input or the output to an item. This is a click with an item on
     * the cursor, and a JEI drag onto the cell; the item on the cursor, or the dragged one, is not used up. The server checks the block and the index.
     *
     * @param target the target, see {@link #machineArea}
     * @param stack  the stack whose item is set
     */
    public void dropMachine(int target, ItemStack stack) {
        if (!this.menu.hasStylus() || this.form != Form.MACHINE || stack.isEmpty()) {
            return;
        }

        if (target == MACHINE_CELL) {
            send(MachineTabletAction.setMachine(stack));
        } else if (target == OUTPUT_CELL) {
            this.selected = OUTPUT_CELL;
            send(MachineTabletAction.setOutput(stack));
        } else {
            this.selected = target;
            send(MachineTabletAction.setInput(target, stack));
        }
    }

    /**
     * @return true if the tablet holds a machine form, as the screen shows it now
     */
    public boolean hasMachine() {
        return this.machine().isPresent();
    }

    /**
     * @return the number of inputs of the machine form, zero if the tablet holds none
     */
    public int inputCount() {
        return this.machine().map(recipe -> recipe.inputs().size()).orElse(0);
    }

    /**
     * Writes the crafting form from a JEI transfer: every cell is set to its item, or cleared, and the Crafting form is shown. Without a Stylus nothing is
     * sent, as for a click.
     *
     * @param grid the nine cells, row by row, see {@link RecipeTabletTransfer#grid}
     */
    public void writeCrafting(List<ItemStack> grid) {
        if (!this.menu.hasStylus()) {
            return;
        }
        for (TabletAction action : RecipeTabletTransfer.craftingActions(grid)) {
            Networking.sendToServer(new MessageTabletAction(action));
        }
        this.setForm(Form.CRAFTING);
    }

    /**
     * Writes the machine form from a JEI transfer: the machine is replaced by the recipe's, and the Machine form is shown. Without a Stylus nothing is
     * sent, as for a click.
     *
     * @param recipe the machine form to write, see {@link RecipeTabletTransfer#machineActions}
     */
    public void writeMachine(MachineRecipe recipe) {
        if (!this.menu.hasStylus()) {
            return;
        }
        for (MachineTabletAction action : RecipeTabletTransfer.machineActions(recipe)) {
            send(action);
        }
        this.setForm(Form.MACHINE);
    }

    /**
     * Changes the amount of the selected input or the output by the delta, within the range a count may take. The server checks it again.
     */
    private void adjust(int delta) {
        Optional<MachineRecipe> machine = this.machine();
        if (!this.menu.hasStylus() || machine.isEmpty()) {
            return;
        }

        MachineRecipe recipe = machine.get();
        int target = this.selection(recipe);
        if (target == OUTPUT_CELL) {
            int count = recipe.output().getCount() + delta;
            if (count >= 1 && count <= MachineRecipe.MAX_OUTPUT_COUNT) {
                send(MachineTabletAction.setOutputCount(count));
            }
        } else if (target >= 0 && target < recipe.inputs().size()) {
            int count = recipe.inputs().get(target).count() + delta;
            if (count >= 1 && count <= MachineRecipe.MAX_INPUT_COUNT) {
                send(MachineTabletAction.setInputCount(target, count));
            }
        }
    }

    /**
     * Moves the time limit to the next (or the previous) preset of {@link #TIME_LIMITS}, which starts at no time limit.
     */
    private void cycleTime(int step) {
        Optional<MachineRecipe> machine = this.machine();
        if (!this.menu.hasStylus() || machine.isEmpty()) {
            return;
        }

        int current = machine.get().timeLimit().orElse(0);
        int index = 0;
        for (int preset = 0; preset < TIME_LIMITS.length; preset++) {
            if (TIME_LIMITS[preset] == current) {
                index = preset;
            }
        }
        int next = Math.floorMod(index + step, TIME_LIMITS.length);
        send(MachineTabletAction.setTimeLimit(TIME_LIMITS[next]));
    }

    private void untie() {
        if (this.menu.hasStylus()) {
            send(MachineTabletAction.clearTie());
        }
    }

    /**
     * Sets the crafting cell to one of the stack's item, from a JEI drag or a click with the item on the cursor. An empty stack clears the cell. The
     * item on the cursor stays there: the edit only copies one of it.
     */
    public void set(int index, ItemStack stack) {
        if (this.form == Form.CRAFTING && this.menu.hasStylus()) {
            Networking.sendToServer(new MessageTabletAction(new TabletAction(TabletAction.Kind.SET_CELL, index, stack)));
        }
    }

    private void clear() {
        if (this.menu.hasStylus()) {
            Networking.sendToServer(new MessageTabletAction(new TabletAction(TabletAction.Kind.CLEAR, 0, ItemStack.EMPTY)));
        }
    }

    private static void send(MachineTabletAction action) {
        Networking.sendToServer(new MessageMachineTabletAction(action));
    }

    /**
     * @return the pattern of the tablet, as it is now
     */
    List<ItemStack> pattern() {
        return this.menu.pattern();
    }

    /**
     * @return the result the tablet makes, or empty if it is blank or makes nothing
     */
    ItemStack result() {
        return RecipeTabletItem.recipeOf(this.menu.tablet()).result();
    }

    /**
     * The note under the form: why the form cannot be written, or what it still lacks, or that it makes nothing. Empty when there is nothing to say.
     */
    @Nullable Component note() {
        if (this.form == Form.MACHINE) {
            return this.note;
        }

        if (!this.menu.hasStylus()) {
            return Component.translatable("gui.principiamagica.recipe_tablet.needs_stylus");
        }

        boolean blank = this.pattern().stream().allMatch(ItemStack::isEmpty);
        if (!blank && this.result().isEmpty()) {
            return Component.translatable("gui.principiamagica.recipe_tablet.makes_nothing");
        }
        return null;
    }

    /**
     * A plain widget that draws the screen's panels, the cells, the result, the machine form and the note. Behind the other widgets.
     */
    private static final class Canvas extends AbstractWidget {

        private final RecipeTabletScreen screen;

        private Canvas(RecipeTabletScreen screen, int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty());
            this.screen = screen;
            this.active = false;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            GuiStyles.sprite("panel").extractRenderState(graphics, this.getX(), this.getY(), this.getWidth(), this.getHeight());
            GuiStyles.sprite("inventory_panel").extractRenderState(graphics, this.getX() + RecipeTabletLayout.PLAYER_X - 4,
                    this.getY() + RecipeTabletLayout.MAIN_Y - 6, RecipeTabletLayout.PLAYER_COLUMNS * RecipeTabletLayout.SLOT + 8,
                    RecipeTabletLayout.HOTBAR_Y + RecipeTabletLayout.SLOT + 4 - (RecipeTabletLayout.MAIN_Y - 6));

            Font font = Minecraft.getInstance().font;
            if (this.screen.form == Form.CRAFTING) {
                this.drawCrafting(graphics, font);
            } else {
                this.drawMachine(graphics, font);
            }

            Component note = this.screen.note();
            if (note != null) {
                // A read-only screen says so in the primary colour; the notes that are hints or that say what is missing are secondary
                int color = this.screen.noteIsHint || this.screen.menu.hasStylus() ? GuiStyles.TEXT_SECONDARY : GuiStyles.TEXT_PRIMARY;
                boolean machine = this.screen.form == Form.MACHINE;
                int noteX = machine ? RecipeTabletLayout.MACHINE_NOTE_X : RecipeTabletLayout.NOTE_X;
                int noteY = machine ? RecipeTabletLayout.MACHINE_NOTE_Y : RecipeTabletLayout.NOTE_Y;
                int noteWidth = machine ? RecipeTabletLayout.MACHINE_NOTE_WIDTH : RecipeTabletLayout.NOTE_WIDTH;
                int noteLines = machine ? RecipeTabletLayout.MACHINE_NOTE_LINES : RecipeTabletLayout.NOTE_LINES;
                List<FormattedCharSequence> lines = font.split(note, noteWidth);
                for (int line = 0; line < Math.min(lines.size(), noteLines); line++) {
                    graphics.text(font, lines.get(line), this.getX() + noteX, this.getY() + noteY + line * RecipeTabletLayout.LINE_HEIGHT,
                            color, false);
                }
            }
        }

        private void drawCrafting(GuiGraphicsExtractor graphics, Font font) {
            List<ItemStack> pattern = this.screen.pattern();
            for (int index = 0; index < TabletRecipe.SIZE; index++) {
                drawSlot(graphics, font, this.getX() + RecipeTabletLayout.cellX(index), this.getY() + RecipeTabletLayout.cellY(index),
                        pattern.get(index), 0);
            }

            graphics.text(font, ">", this.getX() + RecipeTabletLayout.ARROW_X, this.getY() + RecipeTabletLayout.RESULT_Y + 5,
                    GuiStyles.TEXT_PRIMARY, false);
            drawSlot(graphics, font, this.getX() + RecipeTabletLayout.RESULT_X, this.getY() + RecipeTabletLayout.RESULT_Y, this.screen.result(), 0);
        }

        private void drawMachine(GuiGraphicsExtractor graphics, Font font) {
            Optional<MachineRecipe> machine = this.screen.machine();
            MachineRecipe recipe = machine.orElse(null);
            int x = this.getX();
            int y = this.getY();

            ItemStack machineItem = recipe == null ? ItemStack.EMPTY
                    : new ItemStack(BuiltInRegistries.BLOCK.getValue(recipe.block()).asItem());
            drawSlot(graphics, font, x + RecipeTabletLayout.MACHINE_X, y + RecipeTabletLayout.MACHINE_Y, machineItem, 0);

            Component name = recipe == null ? Component.translatable("gui.principiamagica.recipe_tablet.machine.pick")
                    : this.screen.machineName(recipe);
            graphics.text(font, font.plainSubstrByWidth(name.getString(), RecipeTabletLayout.TIE_BUTTON_X - RecipeTabletLayout.NAME_X - 4),
                    x + RecipeTabletLayout.NAME_X, y + RecipeTabletLayout.NAME_Y, GuiStyles.TEXT_PRIMARY, false);
            Component tie = recipe == null ? Component.empty()
                    : recipe.tied().map(pos -> (Component) Component.translatable("gui.principiamagica.recipe_tablet.machine.tied", pos.getX(),
                            pos.getY(), pos.getZ())).orElse(Component.translatable("gui.principiamagica.recipe_tablet.machine.any"));
            graphics.text(font, font.plainSubstrByWidth(tie.getString(), RecipeTabletLayout.TIE_BUTTON_X - RecipeTabletLayout.NAME_X - 4),
                    x + RecipeTabletLayout.NAME_X, y + RecipeTabletLayout.TIE_Y, GuiStyles.TEXT_SECONDARY, false);

            int size = recipe == null ? 0 : recipe.inputs().size();
            for (int index = 0; index < RecipeTabletLayout.INPUTS; index++) {
                ItemStack stack = index < size ? recipe.inputs().get(index).item() : ItemStack.EMPTY;
                int count = index < size ? recipe.inputs().get(index).count() : 0;
                int cellX = x + RecipeTabletLayout.inputX(index);
                int cellY = y + RecipeTabletLayout.INPUT_Y;
                drawSlot(graphics, font, cellX, cellY, index < size ? stack : ItemStack.EMPTY, count);
                if (index == this.screen.selection(recipe)) {
                    drawSelection(graphics, cellX, cellY);
                }
            }

            int target = this.screen.selection(recipe);
            if (target != NO_SELECTION) {
                String count = String.valueOf(target == OUTPUT_CELL ? recipe.output().getCount() : recipe.inputs().get(target).count());
                int countY = y + RecipeTabletLayout.AMOUNT_Y + (RecipeTabletLayout.AMOUNT_BUTTON - font.lineHeight) / 2 + 1;
                graphics.text(font, count, x + RecipeTabletLayout.COUNT_X + (RecipeTabletLayout.COUNT_WIDTH - font.width(count)) / 2, countY,
                        GuiStyles.TEXT_PRIMARY, false);
                Component label = target == OUTPUT_CELL ? Component.translatable("gui.principiamagica.recipe_tablet.machine.output_label")
                        : Component.translatable("gui.principiamagica.recipe_tablet.machine.input_label", target + 1);
                graphics.text(font, font.plainSubstrByWidth(label.getString(), RecipeTabletLayout.SELECTED_WIDTH),
                        x + RecipeTabletLayout.SELECTED_X, countY, GuiStyles.TEXT_PRIMARY, false);
            } else {
                graphics.text(font, Component.translatable("gui.principiamagica.recipe_tablet.machine.select"),
                        x + RecipeTabletLayout.SELECTED_X, y + RecipeTabletLayout.AMOUNT_Y + 3, GuiStyles.TEXT_SECONDARY, false);
            }

            graphics.text(font, Component.translatable("gui.principiamagica.recipe_tablet.machine.output_label"),
                    x + RecipeTabletLayout.OUTPUT_TEXT_X, y + RecipeTabletLayout.OUTPUT_TEXT_Y, GuiStyles.TEXT_PRIMARY, false);
            drawSlot(graphics, font, x + RecipeTabletLayout.OUTPUT_X, y + RecipeTabletLayout.OUTPUT_Y,
                    recipe == null ? ItemStack.EMPTY : recipe.output(), 0);
        }

        /**
         * A slot's background, its item, and the item's count when there is more than one; a count of zero draws no count.
         */
        private static void drawSlot(GuiGraphicsExtractor graphics, Font font, int x, int y, ItemStack stack, int count) {
            GuiStyles.sprite("slot").extractRenderState(graphics, x, y, RecipeTabletLayout.SLOT, RecipeTabletLayout.SLOT);
            int size = RecipeTabletLayout.SLOT;
            graphics.fill(x, y, x + size, y + 1, GuiStyles.TEXT_SECONDARY);
            graphics.fill(x, y + size - 1, x + size, y + size, GuiStyles.TEXT_SECONDARY);
            graphics.fill(x, y, x + 1, y + size, GuiStyles.TEXT_SECONDARY);
            graphics.fill(x + size - 1, y, x + size, y + size, GuiStyles.TEXT_SECONDARY);
            if (!stack.isEmpty()) {
                graphics.item(stack, x + 1, y + 1);
                int shown = count > 0 ? count : stack.getCount();
                if (shown > 1) {
                    String text = String.valueOf(shown);
                    graphics.text(font, text, x + RecipeTabletLayout.SLOT - font.width(text) - 1, y + RecipeTabletLayout.SLOT - 8,
                            GuiStyles.TEXT_ON_DARK, true);
                }
            }
        }

        /**
         * The gold frame of the selected cell.
         */
        private static void drawSelection(GuiGraphicsExtractor graphics, int x, int y) {
            int size = RecipeTabletLayout.SLOT;
            graphics.fill(x - 1, y - 1, x + size + 1, y, GuiStyles.GOLD);
            graphics.fill(x - 1, y + size, x + size + 1, y + size + 1, GuiStyles.GOLD);
            graphics.fill(x - 1, y, x, y + size, GuiStyles.GOLD);
            graphics.fill(x + size, y, x + size + 1, y + size, GuiStyles.GOLD);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }

    /**
     * A button in the golem style: the golem GUI's button sprites, with the text centred on them. The form tabs use the same sprites, and the selected one
     * is drawn lit, not greyed. A disabled button shows the disabled sprite, and its reason is in its tooltip.
     */
    private static final class StyledButton extends AbstractWidget {

        private final Runnable onPress;
        private final boolean tab;
        private boolean selected;

        private StyledButton(int x, int y, int width, int height, Component label, Runnable onPress) {
            this(x, y, width, height, label, onPress, false);
        }

        private StyledButton(int x, int y, int width, int height, Component label, Runnable onPress, boolean tab) {
            super(x, y, width, height, label);
            this.onPress = onPress;
            this.tab = tab;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean hovered = this.isHovered() && this.active;
            String sprite;
            if (!this.active) {
                sprite = "button_disabled";
            } else if (this.tab && this.selected) {
                sprite = "button_selected";
            } else {
                sprite = hovered ? "button_hover" : "button";
            }
            GuiStyles.sprite(sprite).extractRenderState(graphics, this.getX(), this.getY(), this.getWidth(), this.getHeight());

            Font font = Minecraft.getInstance().font;
            String text = this.getMessage().getString();
            int color = this.active ? GuiStyles.TEXT_PRIMARY : GuiStyles.TEXT_DISABLED;
            graphics.text(font, text, this.getX() + (this.getWidth() - font.width(text)) / 2,
                    this.getY() + (this.getHeight() - font.lineHeight) / 2 + 1, color, false);
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            this.onPress.run();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }

    /**
     * A cell: a transparent hover area with the tooltip. Its clicks are taken by the screen first, see {@link #mouseClicked}.
     */
    private static final class Cell extends AbstractWidget {

        private Cell(int x, int y) {
            super(x, y, RecipeTabletLayout.SLOT, RecipeTabletLayout.SLOT, Component.empty());
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }

    /**
     * The result preview's hover area, with the result's tooltip.
     */
    private static final class Result extends AbstractWidget {

        private Result(int x, int y) {
            super(x, y, RecipeTabletLayout.SLOT, RecipeTabletLayout.SLOT, Component.empty());
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }

    /**
     * A rectangle on screen, for the cells and the screen's bounds.
     *
     * @param x      the left edge
     * @param y      the top edge
     * @param width  the width
     * @param height the height
     */
    public record Rect(int x, int y, int width, int height) {

        /**
         * @return true if the point is inside the rectangle, its right and bottom edges excluded
         */
        public boolean contains(double pointX, double pointY) {
            return pointX >= this.x && pointX < this.x + this.width && pointY >= this.y && pointY < this.y + this.height;
        }
    }
}
