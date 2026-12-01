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
import com.klikli_dev.principiamagica.content.libation.spout.VesselTapBlock;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/**
 * Stylus gestures on machines, for a sneaking click that is not claimed by the golem on the stylus (see {@link StylusItem#useOn}):
 * <ul>
 *     <li>vessel with techniques, sneaking: cycles its technique, e.g. the Alembic between distillation and reverse</li>
 *     <li>vessel that runs the Directed technique, sneaking with an item in the off hand: sets the filter from the item's first
 *     principle, the item is not consumed</li>
 *     <li>Libation Slab, sneaking: cycles between dissolution and sealing</li>
 *     <li>vessel tap, sneaking: flips the tap between the main libation and the byproduct</li>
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
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof VesselTapBlock) {
            return toggleTap(level, player, pos, state);
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof VesselBlockEntity vessel && vessel.properties().hasTechniques()) {
            ItemStack offhand = player.getOffhandItem();
            if (hand == InteractionHand.MAIN_HAND && !offhand.isEmpty() && vessel.properties().techniques().contains(Technique.DIRECTED)) {
                return setFilter(level, player, pos, vessel, offhand);
            }
            return cycle(level, player, pos, vessel.cycleTechnique());
        }
        if (blockEntity instanceof LibationSlabBlockEntity slab) {
            return cycle(level, player, pos, slab.cycleTechnique());
        }
        return false;
    }

    private static boolean toggleTap(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        BlockState toggled = state.cycle(VesselTapBlock.BYPRODUCT);
        level.setBlock(pos, toggled, Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
        String role = toggled.getValue(VesselTapBlock.BYPRODUCT) ? "byproduct" : "main";
        player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.tap_role",
                Component.translatable("tap_role.principiamagica." + role)));
        return true;
    }

    private static boolean cycle(ServerLevel level, ServerPlayer player, BlockPos pos, Technique technique) {
        level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
        player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.technique_set",
                Component.translatable("technique.principiamagica." + technique.key())));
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
