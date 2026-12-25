// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.mojang.logging.LogUtils;
import net.minecraft.gametest.framework.GameTestHelper;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Checks the crosshair hint of a marked machine's face, the line the stylus shows while a face has a role, for every face and every role the sneak-click
 * can make it: the hint wraps in the crosshair's panel, so it is checked for the number of lines it takes in a narrow panel, with the default font's
 * real glyph widths, as {@link SealFontGameTests} does for the seal.
 * <p>
 * The key's label is the one the player sees for the sneak-click; the test uses its English name, "Shift + Right Click", which is the widest form the
 * hint takes.
 */
public class SideHintFontGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();
    /**
     * The narrowest panel a crosshair hint is drawn in: a hint wraps into this width, and may take at most {@link #MAX_LINES} lines.
     */
    private static final int PANEL_WIDTH = 240;
    private static final int MAX_LINES = 2;
    private static final String KEY = "Shift + Right Click";
    private static final List<String> FACES = List.of("up", "down", "north", "south", "east", "west");
    private static final List<String> ROLES = List.of("any", "input", "fuel", "output");

    /**
     * Every face of a marked machine, with each role and the role the next click makes it, fits the hint's lines in the narrow panel in English.
     */
    public static void machineSideHintWrapsInEnglish(GameTestHelper helper) {
        int[] advances = SealFontGameTests.advances(helper);
        Map<String, String> lang = SealFontGameTests.lang(helper);
        String template = lang.get("hud.principiamagica.machine_side.hint");
        helper.assertTrue(template != null, "The machine side hint has an English text");

        List<String> failures = new ArrayList<>();
        for (String face : FACES) {
            for (int index = 0; index < ROLES.size(); index++) {
                String role = ROLES.get(index);
                String next = ROLES.get((index + 1) % ROLES.size());
                List<String> args = List.of(lang.get("gui.principiamagica.machine_side.face." + face), lang.get("gui.principiamagica.machine_side." + role),
                        KEY, lang.get("gui.principiamagica.machine_side." + next));
                String text = BoardFontGameTests.fill(template, args);
                int lines = SealFontGameTests.lines(advances, text, PANEL_WIDTH);
                LOGGER.info("SIDE HINT {} {} -> {}: '{}' is {} pixels, {} lines in {} pixels", face, role, next, text,
                        SealFontGameTests.width(advances, text), lines, PANEL_WIDTH);
                if (lines > MAX_LINES) {
                    failures.add("'" + text + "' takes " + lines + " lines in " + PANEL_WIDTH + " pixels");
                }
            }
        }

        helper.assertTrue(failures.isEmpty(), "Side hints that take too many lines in English: " + failures);
        helper.succeed();
    }

    /**
     * The hint of a machine block, with the golem selected or with the workshop selected, names both clicks and wraps in the narrow panel.
     */
    public static void machineToggleHintWrapsInEnglish(GameTestHelper helper) {
        int[] advances = SealFontGameTests.advances(helper);
        Map<String, String> lang = SealFontGameTests.lang(helper);
        List<String> failures = new ArrayList<>();
        for (String key : List.of("hud.principiamagica.stylus.hint.toggle_machine")) {
            String template = lang.get(key);
            helper.assertTrue(template != null, "The machine hint " + key + " has an English text");
            String text = BoardFontGameTests.fill(template, List.of("Right Click", "Crouch + Right Click"));
            int lines = SealFontGameTests.lines(advances, text, PANEL_WIDTH);
            LOGGER.info("MACHINE HINT {}: '{}' is {} pixels, {} lines in {} pixels", key, text, SealFontGameTests.width(advances, text), lines, PANEL_WIDTH);
            if (lines > MAX_LINES) {
                failures.add("'" + text + "' takes " + lines + " lines in " + PANEL_WIDTH + " pixels");
            }
        }

        helper.assertTrue(failures.isEmpty(), "Machine hints that take too many lines in English: " + failures);
        helper.succeed();
    }
}
