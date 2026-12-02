// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Offering;
import com.klikli_dev.principiamagica.content.chain.Technique;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Optional;

/**
 * Stylus gestures on machines, for a sneaking click that is not claimed by the golem on the stylus (see {@link StylusItem#useOn}):
 * <ul>
 *     <li>vessel with techniques, sneaking: cycles its technique, e.g. the Alembic between distillation and reverse</li>
 *     <li>vessel that runs the Directed technique, sneaking with an item in the off hand: sets the filter from the item's first
 *     principle, the item is not consumed</li>
 * </ul>
 * Machines without techniques (the Natron Bed, the Storage Jar) are not handled, so the click keeps its golem meaning.
 */
final class StylusTechniqueInteraction {

    private StylusTechniqueInteraction() {
    }

    /**
     * @param hand the hand that used the stylus. The off hand item is only a filter for the main hand, a stylus used from the off hand
     *             is itself in the off hand and cycles the technique.
     * @return whether the click was a technique gesture on a machine, and was handled
     */
    static boolean interact(ServerLevel level, ServerPlayer player, BlockPos pos, InteractionHand hand) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof VesselBlockEntity vessel && vessel.properties().hasTechniques()) {
            ItemStack offhand = player.getOffhandItem();
            if (hand == InteractionHand.MAIN_HAND && !offhand.isEmpty() && vessel.properties().techniques().contains(Technique.DIRECTED)) {
                return setFilter(level, player, pos, vessel, offhand);
            }
            boolean progressed = vessel.hasPassProgress();
            Technique technique = vessel.cycleTechnique();
            // The technique change resets the pass progress, the message says so when there was progress to lose
            return cycle(level, player, pos, technique, progressed);
        }
        return false;
    }

    private static boolean cycle(ServerLevel level, ServerPlayer player, BlockPos pos, Technique technique, boolean progressed) {
        level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
        Component name = Component.translatable("technique.principiamagica." + technique.key());
        player.sendOverlayMessage(Component.translatable(progressed
                ? "message.principiamagica.stylus.technique_set_reset"
                : "message.principiamagica.stylus.technique_set", name));
        return true;
    }

    private static boolean setFilter(ServerLevel level, ServerPlayer player, BlockPos pos, VesselBlockEntity vessel, ItemStack offhand) {
        Optional<Holder<Principle>> principle = filterOf(offhand);
        if (principle.isEmpty()) {
            level.playSound(null, pos, SoundRegistry.STYLUS_FAIL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.no_filter_item"));
            return true;
        }

        vessel.setFilter(principle.get());
        level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
        player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.filter_set",
                principle.get().value().name()));
        return true;
    }

    /**
     * The filter an item gives: the first principle of its offering, or of the libation in a clay phial.
     *
     * @return the principle, empty if the item holds no principle.
     */
    static Optional<Holder<Principle>> filterOf(ItemStack stack) {
        Chain chain;
        if (stack.getItem() instanceof ClayPhialItem) {
            Libation libation = stack.get(DataComponentRegistry.STORED_LIBATION.get());
            chain = libation == null ? null : libation.chain();
        } else {
            chain = Offerings.get(stack).map(Offering::chain).orElse(null);
        }
        if (chain == null || chain.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(chain.links().getFirst().principle());
    }
}
