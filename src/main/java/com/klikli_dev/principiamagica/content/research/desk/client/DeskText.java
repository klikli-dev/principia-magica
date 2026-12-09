// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk.client;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusData;
import com.klikli_dev.principiamagica.content.research.seshta.Mark;
import com.mojang.datafixers.util.Either;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * The names the Scribe's Desk shows for its marks and probe sources, shared by the columns and the tooltips that name them.
 */
final class DeskText {

    private DeskText() {
    }

    /**
     * The name of a mark, as shown beside its glyph in the legend of the tutorial and in the tooltips.
     */
    static Component markLabel(Mark mark) {
        return Component.translatable("mark.principiamagica." + mark.getSerializedName());
    }

    /**
     * The explanation of a mark, as the legend's tooltip shows it.
     */
    static Component markTooltip(Mark mark) {
        return Component.translatable("tooltip.principiamagica.scribes_desk.mark." + mark.getSerializedName());
    }

    /**
     * The name of a probe's source: the item, or the chain of a poured libation.
     */
    static Component sourceName(SeshtaPapyrusData.Probe probe) {
        Either<Identifier, Chain> source = probe.source();
        if (source.left().isPresent()) {
            Identifier id = source.left().get();
            return BuiltInRegistries.ITEM.getOptional(id)
                    .<Component>map(item -> new ItemStack(item).getHoverName())
                    .orElse(Component.literal(id.toString()));
        }
        return source.right().map(chain -> (Component) chain.text()).orElse(Component.empty());
    }
}
