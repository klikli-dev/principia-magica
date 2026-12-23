// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Readable names of tags for the seal's lists. A tag shows its translation when one exists under {@code tag.<namespace>.<path>}, otherwise its
 * path made readable. The namespace is shown after the name unless it is minecraft or c, the common tags. The full id is always the tooltip.
 */
final class SealTags {

    private SealTags() {
    }

    /**
     * @return the tag's name for a list: its translation, or its readable path with the namespace when it is not minecraft or c
     */
    static Component name(Identifier id) {
        return Component.literal(text(id));
    }

    /**
     * @return the name as plain text, see {@link #name}
     */
    static String text(Identifier id) {
        String key = "tag." + id.getNamespace() + "." + id.getPath().replace('/', '.');
        if (I18n.exists(key)) {
            return I18n.get(key);
        }

        String readable = readablePath(id.getPath());
        boolean common = id.getNamespace().equals("minecraft") || id.getNamespace().equals("c");
        return common ? readable : readable + " (" + id.getNamespace() + ")";
    }

    /**
     * @return the path's words capitalised, with a slash between the parts of a path: {@code ingots/iron} reads {@code Ingots / Iron}
     */
    static String readablePath(String path) {
        StringBuilder out = new StringBuilder();
        for (String part : path.split("/")) {
            if (part.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(" / ");
            }
            for (String word : part.split("_")) {
                if (word.isEmpty()) {
                    continue;
                }
                if (!out.isEmpty() && out.charAt(out.length() - 1) != ' ' && out.charAt(out.length() - 1) != '/') {
                    out.append(' ');
                }
                out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
        }
        return out.toString();
    }
}
