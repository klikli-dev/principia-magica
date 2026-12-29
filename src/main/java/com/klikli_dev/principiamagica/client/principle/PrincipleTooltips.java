// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.principle;

import com.klikli_dev.principiamagica.PrincipiaMagicaConstants;
import com.klikli_dev.principiamagica.client.tooltip.StackTooltipItem;
import com.klikli_dev.principiamagica.content.chain.Imbuement;
import com.klikli_dev.principiamagica.content.chain.ImbuementStrength;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.golem.item.AxiomItem;
import com.klikli_dev.principiamagica.content.golem.job.SapEffect;
import com.klikli_dev.principiamagica.content.golem.spec.AxiomEffects;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.ArrayList;
import java.util.List;

/**
 * The dynamic lines of an item tooltip: the extra principles and effect lines of an imbued variant (or the effect
 * lines of an axiom), and the libation stored in block items (vessels, troughs, slabs, phials): the chain, the
 * volume and the Ka. Vanilla only shows the components it knows about, so these lines are added here.
 * <p>
 * An imbued variant lists its extra principles, and for every primal present the effect the variant has for it, under
 * {@code tooltip.principiamagica.<item>.<primal>}; axioms instead say what their extra principles do to a golem. A base
 * variant carries no imbuement and shows nothing extra.
 * <p>
 * The generic offering line (what an item dissolves into) is not part of these lines: the central tooltip handler
 * ({@code TooltipHandler}) owns it and its {@code SHOW_PRINCIPLE_TOOLTIPS} setting. The imbuement, axiom effect and
 * stored libation lines are not controlled by that config.
 * <p>
 * An item that implements {@link StackTooltipItem} may leave out the imbuement and axiom effect lines of its stacks, see
 * {@link StackTooltipItem#showsImbuementLines}. The stored libation line is shown regardless.
 */
public final class PrincipleTooltips {

    private static final List<ResourceKey<Principle>> PRIMALS = List.of(
            ImbuementStrength.SILT, ImbuementStrength.GLEAM, ImbuementStrength.SAP, ImbuementStrength.ASH);

    private PrincipleTooltips() {
    }

    public static void appendDynamicLines(ItemStack stack, List<Component> tooltip) {
        TooltipDisplay display = stack.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT);
        if (display.shows(DataComponentRegistry.IMBUEMENT.get()) && showsImbuementLines(stack)) {
            Imbuement imbuement = stack.get(DataComponentRegistry.IMBUEMENT.get());
            if (imbuement != null) {
                tooltip.addAll(isAxiom(stack.getItem()) ? AxiomEffects.tooltip(imbuement, axiomSapEffect(stack)) : variantTooltip(stack, imbuement));
            }
        }
        if (!display.shows(DataComponentRegistry.STORED_LIBATION.get())) {
            return;
        }
        Libation libation = stack.get(DataComponentRegistry.STORED_LIBATION.get());
        if (libation == null || libation.isEmpty()) {
            return;
        }
        tooltip.add(Component.translatable(PrincipiaMagicaConstants.I18n.Tooltip.LIBATION, libation.chain().text(), libation.volume(), libation.ka()));
    }

    private static boolean showsImbuementLines(ItemStack stack) {
        return !(stack.getItem() instanceof StackTooltipItem item) || item.showsImbuementLines(stack);
    }

    private static boolean isAxiom(Item item) {
        return item instanceof AxiomItem
                || item == ItemRegistry.WET_AXIOM_OF_HARVEST.get()
                || item == ItemRegistry.WET_AXIOM_OF_FELLING.get()
                || item == ItemRegistry.WET_AXIOM_OF_STORAGE.get()
                || item == ItemRegistry.WET_AXIOM_OF_CRAFTING.get();
    }

    /**
     * @return what the Sap of the axiom does, from the job the axiom gives. Wet axioms and unknown axioms count as harvesting.
     */
    private static SapEffect axiomSapEffect(ItemStack stack) {
        if (stack.is(ItemRegistry.WET_AXIOM_OF_STORAGE.get())) {
            return SapEffect.CARRY_STACKS;
        }

        if (stack.is(ItemRegistry.WET_AXIOM_OF_CRAFTING.get())) {
            return SapEffect.NONE;
        }

        return AxiomItem.jobOf(stack).map(job -> job.value().sapEffect()).orElse(SapEffect.DUPLICATE_DROPS);
    }

    /**
     * @return the extra principles of the variant, then for every primal it contains the item's effect line for that primal,
     * where the item has one.
     */
    private static List<Component> variantTooltip(ItemStack stack, Imbuement imbuement) {
        List<Component> lines = new ArrayList<>(imbuement.tooltip());
        String itemName = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        for (ResourceKey<Principle> primal : PRIMALS) {
            if (ImbuementStrength.strength(imbuement, primal) > 0) {
                String key = "tooltip.principiamagica." + itemName + "." + primal.identifier().getPath();
                if (I18n.exists(key)) {
                    lines.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
                }
            }
        }
        return lines;
    }
}
