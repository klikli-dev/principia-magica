// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.item.MachineTabletHints;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletLayout;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipes;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;
import java.util.Map;

/**
 * The machine form of the Recipe Tablet screen: its elements fit the screen and do not overlap, and every English label of the form fits its box with
 * the default font's real glyph widths, as {@link SealFontGameTests} measures the seal. A label fits when it takes the lines its box has.
 */
public class RecipeTabletMachineLayoutGameTests {

    private static final int SLOT = RecipeTabletLayout.SLOT;
    private static final int TEXT_INSET = 4;
    private static final int NOTE_WIDTH = RecipeTabletLayout.MACHINE_NOTE_WIDTH;

    /**
     * The tabs, the machine cell and its tie, the nine inputs, the amount row, the output, the time limit and the note are on the screen, in their own
     * rows, and the inventory stays below them.
     */
    public static void machineFormFitsItsBoxes(GameTestHelper helper) {
        helper.assertTrue(RecipeTabletLayout.MACHINE_TAB_X + RecipeTabletLayout.TAB_WIDTH <= RecipeTabletLayout.WIDTH, "The machine tab is on the screen");
        helper.assertTrue(RecipeTabletLayout.TABS_Y + RecipeTabletLayout.TAB_HEIGHT <= RecipeTabletLayout.MACHINE_Y, "The tabs end above the machine cell");

        helper.assertTrue(RecipeTabletLayout.MACHINE_X + SLOT <= RecipeTabletLayout.NAME_X, "The machine cell is left of its name");
        helper.assertTrue(RecipeTabletLayout.MACHINE_Y + SLOT <= RecipeTabletLayout.INPUT_Y, "The machine cell ends above the inputs");
        helper.assertTrue(RecipeTabletLayout.NAME_Y + RecipeTabletLayout.LINE_HEIGHT <= RecipeTabletLayout.TIE_Y, "The name is above the tie line");
        helper.assertTrue(RecipeTabletLayout.TIE_Y + RecipeTabletLayout.LINE_HEIGHT <= RecipeTabletLayout.INPUT_Y, "The tie line ends above the inputs");
        helper.assertTrue(RecipeTabletLayout.TIE_BUTTON_X + RecipeTabletLayout.TIE_BUTTON_SIZE <= RecipeTabletLayout.WIDTH, "The untie button is on the screen");
        helper.assertTrue(RecipeTabletLayout.TIE_BUTTON_X >= RecipeTabletLayout.NAME_X + 2 * SLOT, "The tie button keeps clear of the name");

        for (int index = 0; index < RecipeTabletLayout.INPUTS; index++) {
            helper.assertTrue(RecipeTabletLayout.inputX(index) + SLOT <= RecipeTabletLayout.WIDTH, "Input " + index + " is on the screen");
            helper.assertTrue(RecipeTabletLayout.inputX(index) + RecipeTabletLayout.INPUT_PITCH <= RecipeTabletLayout.inputX(index + 1)
                    || index == RecipeTabletLayout.INPUTS - 1, "Input " + index + " does not overlap the next");
        }
        int lastInput = RecipeTabletLayout.inputX(RecipeTabletLayout.INPUTS - 1) + SLOT;
        helper.assertTrue(lastInput <= RecipeTabletLayout.TIME_X + RecipeTabletLayout.TIME_WIDTH,
                "The row of inputs ends inside the right edge the other elements keep, it ends at " + lastInput);
        helper.assertTrue(RecipeTabletLayout.INPUT_Y + SLOT <= RecipeTabletLayout.AMOUNT_Y, "The inputs end above the amount row");

        helper.assertTrue(RecipeTabletLayout.MINUS_X + RecipeTabletLayout.AMOUNT_BUTTON <= RecipeTabletLayout.COUNT_X, "The minus button is left of the count");
        helper.assertTrue(RecipeTabletLayout.COUNT_X + RecipeTabletLayout.COUNT_WIDTH <= RecipeTabletLayout.PLUS_X, "The count is left of the plus button");
        helper.assertTrue(RecipeTabletLayout.PLUS_X + RecipeTabletLayout.AMOUNT_BUTTON <= RecipeTabletLayout.SELECTED_X,
                "The plus button is left of the selection label");
        helper.assertTrue(RecipeTabletLayout.SELECTED_X + RecipeTabletLayout.SELECTED_WIDTH <= RecipeTabletLayout.WIDTH,
                "The selection label is on the screen");

        helper.assertTrue(RecipeTabletLayout.AMOUNT_Y + RecipeTabletLayout.AMOUNT_BUTTON <= RecipeTabletLayout.OUTPUT_Y, "The amount row ends above the output");
        helper.assertTrue(RecipeTabletLayout.OUTPUT_Y + SLOT <= RecipeTabletLayout.TIME_Y, "The output ends above the time limit");
        helper.assertTrue(RecipeTabletLayout.OUTPUT_TEXT_X + RecipeTabletLayout.OUTPUT_TEXT_WIDTH <= RecipeTabletLayout.WIDTH,
                "The output label is on the screen");
        helper.assertTrue(RecipeTabletLayout.TIME_X + RecipeTabletLayout.TIME_WIDTH <= RecipeTabletLayout.WIDTH, "The time limit is on the screen");
        helper.assertTrue(RecipeTabletLayout.TIME_Y + RecipeTabletLayout.TIME_HEIGHT <= RecipeTabletLayout.MACHINE_NOTE_Y,
                "The time limit ends above the note");

        helper.assertTrue(RecipeTabletLayout.MACHINE_NOTE_Y + RecipeTabletLayout.MACHINE_NOTE_LINES * RecipeTabletLayout.LINE_HEIGHT
                <= RecipeTabletLayout.MAIN_Y - 6, "The machine note ends above the inventory panel");
        helper.assertTrue(RecipeTabletLayout.MACHINE_NOTE_X + NOTE_WIDTH <= RecipeTabletLayout.WIDTH, "The machine note is on the screen");
        helper.assertTrue(RecipeTabletLayout.HOTBAR_Y + SLOT + 4 <= RecipeTabletLayout.HEIGHT, "The hotbar and its panel are on the screen");
        helper.succeed();
    }

    /**
     * Every English label of the machine form fits its box: one line in a one-line box, and the lines of a note in its box's lines. A dynamic label is
     * measured with the arguments it is drawn with.
     */
    public static void machineLabelsFitTheirBoxesInEnglish(GameTestHelper helper) {
        int[] advances = SealFontGameTests.advances(helper);
        Map<String, String> lang = SealFontGameTests.lang(helper);

        int nameBox = RecipeTabletLayout.TIE_BUTTON_X - RecipeTabletLayout.NAME_X - TEXT_INSET;
        int timeBox = RecipeTabletLayout.TIME_WIDTH - 2 * TEXT_INSET;
        int selectBox = RecipeTabletLayout.WIDTH - RecipeTabletLayout.SELECTED_X - TEXT_INSET;
        int note = NOTE_WIDTH;

        // One-line labels: the tabs, the machine's name and tie, the time limit, the selection, the output label and the untie button
        List<Check> lines = List.of(
                new Check("gui.principiamagica.recipe_tablet.tab.crafting", List.of(), RecipeTabletLayout.TAB_WIDTH - TEXT_INSET, 1, "tab: crafting"),
                new Check("gui.principiamagica.recipe_tablet.tab.machine", List.of(), RecipeTabletLayout.TAB_WIDTH - TEXT_INSET, 1, "tab: machine"),
                new Check("gui.principiamagica.recipe_tablet.machine.pick", List.of(), nameBox, 1, "name: pick a machine"),
                new Check("gui.principiamagica.recipe_tablet.machine.any", List.of(), nameBox, 1, "tie: any machine"),
                new Check("gui.principiamagica.recipe_tablet.machine.tied", List.of("-1234", "64", "-5678"), nameBox, 1, "tie: at a position"),
                new Check("gui.principiamagica.recipe_tablet.machine.time",
                        List.of(lang.getOrDefault("gui.principiamagica.recipe_tablet.machine.time.default", "none")),
                        timeBox, 1, "time: no limit"),
                new Check("gui.principiamagica.recipe_tablet.machine.time", List.of("1800 s"), timeBox, 1, "time: seconds"),
                new Check("gui.principiamagica.recipe_tablet.machine.time.default", List.of(), timeBox, 1, "time: the default word"),
                new Check("gui.principiamagica.recipe_tablet.machine.time.seconds", List.of("1800"), timeBox, 1, "time: the seconds word"),
                new Check("gui.principiamagica.recipe_tablet.machine.select", List.of(), selectBox, 2, "selection: none"),
                new Check("gui.principiamagica.recipe_tablet.machine.input_label", List.of("9"), selectBox, 1, "selection: input"),
                new Check("gui.principiamagica.recipe_tablet.machine.output_label", List.of(), RecipeTabletLayout.OUTPUT_TEXT_WIDTH, 1,
                        "output label"),
                new Check("gui.principiamagica.recipe_tablet.machine.output_label", List.of(), selectBox, 1, "selection: output"));

        for (Check check : lines) {
            check(helper, advances, lang, check);
        }

        // Notes: the machine note is two lines in its box; each problem's words fit in the 'still missing' sentence
        check(helper, advances, lang, new Check("gui.principiamagica.recipe_tablet.machine.hint.mismatch", List.of("Furnace", "Glass"), note,
                RecipeTabletLayout.MACHINE_NOTE_LINES, "hint: output differs"));
        check(helper, advances, lang, new Check("gui.principiamagica.recipe_tablet.machine.needs_stylus", List.of(), note,
                RecipeTabletLayout.MACHINE_NOTE_LINES, "note: needs a Stylus"));
        check(helper, advances, lang, new Check("gui.principiamagica.recipe_tablet.machine.problem.no_machine", List.of(), note,
                RecipeTabletLayout.MACHINE_NOTE_LINES, "note: no machine"));
        for (MachineRecipes.Problem problem : MachineRecipes.Problem.values()) {
            String key = MachineTabletHints.keyOf(problem);
            check(helper, advances, lang, new Check("gui.principiamagica.recipe_tablet.machine.missing", List.of(key),
                    note, RecipeTabletLayout.MACHINE_NOTE_LINES, "note: still missing " + problem));
        }

        check(helper, advances, lang, new Check("gui.principiamagica.recipe_tablet.machine.problem.no_inputs", List.of(), note,
                RecipeTabletLayout.MACHINE_NOTE_LINES, "missing: no inputs"));
        helper.succeed();
    }

    /**
     * A label to check: its key, the arguments of its format, the width it is drawn in, the number of lines it may take, and where it is drawn.
     */
    private record Check(String key, List<String> args, int width, int lines, String where) {
    }

    private static void check(GameTestHelper helper, int[] advances, Map<String, String> lang, Check check) {
        String format = lang.get(check.key());
        helper.assertTrue(format != null, "The label " + check.key() + " is in the language file");
        if (format == null) {
            return;
        }

        List<String> args = check.args();
        if (check.key().endsWith(".missing")) {
            // The sentence names a problem by its key: the problem's own words are drawn in its place
            args = List.of(lang.getOrDefault(args.get(0), args.get(0)));
        }

        String text = SealFontGameTests.format(format, args);
        int used = SealFontGameTests.lines(advances, text, check.width());
        helper.assertTrue(used <= check.lines(), check.where() + " takes " + used + " lines in " + check.width() + " pixels, it has "
                + check.lines() + ": " + text);
    }
}
