// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.decree;

import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * A decree note: the progress of solving one decree, see {@link DecreeNoteData}. The book hands notes out, see {@link #unboundTemplate}:
 * such a note is unbound and binds to the first player who uses it, see {@link #bind}. Notes are filled at the Scribe's Desk, and read here
 * once solved.
 * <p>
 * Reading a solved note grants the decree fact and keeps the note: the fact is granted once, and the note stays as the record of the
 * solution.
 */
public class DecreeNoteItem extends Item {

    public DecreeNoteItem(Properties properties) {
        super(properties);
    }

    /**
     * @return a note stack holding the data.
     */
    public static ItemStack create(DecreeNoteData data) {
        ItemStack stack = new ItemStack(ItemRegistry.DECREE_NOTE.get());
        stack.set(DataComponentRegistry.DECREE_NOTE.get(), data);
        return stack;
    }

    /**
     * @return the note data of the stack, empty if the stack is not a note or is not bound yet.
     */
    public static Optional<DecreeNoteData> data(ItemStack stack) {
        return Optional.ofNullable(stack.get(DataComponentRegistry.DECREE_NOTE.get()));
    }

    /**
     * The stack a book effect hands out: an unbound note of the decree. Its seed and gaps come with the player who binds it, see {@link #bind}.
     *
     * @return the template of the stack.
     */
    public static ItemStackTemplate unboundTemplate(Identifier decree) {
        return new ItemStackTemplate(ItemRegistry.DECREE_NOTE.get(),
                DataComponentPatch.builder().set(DataComponentRegistry.UNBOUND_DECREE.get(), decree).build());
    }

    /**
     * @return the decree of a note that is not bound yet, empty if the stack is bound or is not a note.
     */
    public static Optional<Identifier> unboundDecree(ItemStack stack) {
        return Optional.ofNullable(stack.get(DataComponentRegistry.UNBOUND_DECREE.get()));
    }

    /**
     * Binds an unbound note to the player: the note gets the player's seed, and with it the player's gaps, see {@link DecreeGaps#seedFor}. A
     * bound note, or a note of a decree this world does not know, stays as it is.
     *
     * @return true if the note was bound now.
     */
    public static boolean bind(ItemStack stack, ServerPlayer player) {
        Optional<Identifier> id = unboundDecree(stack);
        if (id.isEmpty()) {
            return false;
        }
        Optional<Decree> decree = player.level().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.DECREE)
                .get(ResourceKey.create(PrincipiaMagicaRegistries.Keys.DECREE, id.get())).map(Holder.Reference::value);
        if (decree.isEmpty()) {
            return false;
        }
        long seed = DecreeGaps.seedFor(player.getUUID(), id.get());
        stack.set(DataComponentRegistry.DECREE_NOTE.get(), DecreeNoteData.fresh(id.get(), seed, DecreeGaps.positions(decree.get(), seed)));
        stack.remove(DataComponentRegistry.UNBOUND_DECREE.get());
        return true;
    }

    /**
     * Reads the note in the hand. An unbound note binds to the player first. The server reads it and tells the player the outcome, see
     * {@link DecreeProgression.ReadResult}: a new unlock with a sound, or a message for each case that unlocks nothing. A solved note is a
     * success, so the hand swings either way.
     */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            bind(stack, serverPlayer);
        }
        Optional<DecreeNoteData> data = data(stack);
        if (data.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            DecreeProgression.ReadResult result = DecreeProgression.read(serverPlayer, data.get());
            feedback(serverPlayer, data.get(), result);
            return result == DecreeProgression.ReadResult.NOT_SOLVED ? InteractionResult.FAIL : InteractionResult.SUCCESS;
        }
        return data.get().solved() ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    private static void feedback(ServerPlayer player, DecreeNoteData data, DecreeProgression.ReadResult result) {
        switch (result) {
            case GRANTED -> {
                player.sendOverlayMessage(Component.translatable("message.principiamagica.decree_note.unlocked",
                        Component.translatable(Util.makeDescriptionId("decree", data.decree()))));
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                        SoundSource.PLAYERS);
            }
            case ALREADY_KNOWN -> player.sendOverlayMessage(Component.translatable("message.principiamagica.decree_note.already_known"));
            case NOT_SOLVED -> player.sendOverlayMessage(Component.translatable("message.principiamagica.decree_note.unsolved"));
            case UNKNOWN_DECREE -> player.sendOverlayMessage(Component.translatable("message.principiamagica.decree_note.unknown_decree"));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        unboundDecree(stack).ifPresent(decree -> {
            adder.accept(Component.translatable("tooltip.principiamagica.decree_note.subject",
                    Component.translatable(Util.makeDescriptionId("decree", decree))).withStyle(ChatFormatting.GRAY));
            adder.accept(Component.translatable("tooltip.principiamagica.decree_note.unbound").withStyle(ChatFormatting.GRAY));
        });
        data(stack).ifPresent(data -> {
            adder.accept(Component.translatable("tooltip.principiamagica.decree_note.subject",
                    Component.translatable(Util.makeDescriptionId("decree", data.decree()))).withStyle(ChatFormatting.GRAY));
            int total = data.gaps().size();
            long filled = data.gaps().stream().filter(DecreeNoteData.Gap::isFilled).count();
            adder.accept(Component.translatable("tooltip.principiamagica.decree_note.progress", filled, total).withStyle(ChatFormatting.GRAY));
            if (data.solved()) {
                adder.accept(Component.translatable("tooltip.principiamagica.decree_note.solved").withStyle(ChatFormatting.GOLD));
            }
        });
    }
}
