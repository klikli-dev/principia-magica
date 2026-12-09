// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.seshta;

import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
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
 * A seshta papyrus: the progress of solving one seshta, see {@link SeshtaPapyrusData}. The book hands papyruses out, see {@link #unboundTemplate}:
 * such a papyrus is unbound and binds to the first player who uses it, see {@link #bind}. Papyruses are filled at the Scribe's Desk, and read here
 * once solved.
 * <p>
 * Reading a solved papyrus grants the seshta fact and keeps the papyrus: the fact is granted once, and the papyrus stays as the record of the
 * solution.
 */
public class SeshtaPapyrusItem extends Item {

    public SeshtaPapyrusItem(Properties properties) {
        super(properties);
    }

    /**
     * @return a papyrus stack holding the data.
     */
    public static ItemStack create(SeshtaPapyrusData data) {
        return create(data, null);
    }

    /**
     * @param name the custom name of the stack, or null for the item's own name. The relic tablets carry their names this way.
     * @return a papyrus stack holding the data, under the given name.
     */
    public static ItemStack create(SeshtaPapyrusData data, Component name) {
        ItemStack stack = new ItemStack(ItemRegistry.SESHTA_PAPYRUS.get());
        stack.set(DataComponentRegistry.SESHTA_PAPYRUS.get(), data);
        if (name != null) {
            stack.set(DataComponents.CUSTOM_NAME, name);
        }
        return stack;
    }

    @Override
    public Component getName(ItemStack stack) {
        Component custom = stack.get(DataComponents.CUSTOM_NAME);
        return custom != null ? custom : super.getName(stack);
    }

    /**
     * @return the papyrus data of the stack, empty if the stack is not a papyrus or is not bound yet.
     */
    public static Optional<SeshtaPapyrusData> data(ItemStack stack) {
        return Optional.ofNullable(stack.get(DataComponentRegistry.SESHTA_PAPYRUS.get()));
    }

    /**
     * The stack a book effect hands out: an unbound papyrus of the seshta. Its seed and gaps come with the player who binds it, see {@link #bind}.
     *
     * @return the template of the stack.
     */
    public static ItemStackTemplate unboundTemplate(Identifier seshta) {
        return new ItemStackTemplate(ItemRegistry.SESHTA_PAPYRUS.get(),
                DataComponentPatch.builder().set(DataComponentRegistry.UNBOUND_SESHTA.get(), seshta).build());
    }

    /**
     * @return the seshta of a papyrus that is not bound yet, empty if the stack is bound or is not a papyrus.
     */
    public static Optional<Identifier> unboundSeshta(ItemStack stack) {
        return Optional.ofNullable(stack.get(DataComponentRegistry.UNBOUND_SESHTA.get()));
    }

    /**
     * Binds an unbound papyrus to the player: the papyrus gets the player's seed, and with it the player's gaps, see {@link SeshtaGaps#seedFor}. A
     * bound papyrus, or a papyrus of a seshta this world does not know, stays as it is.
     *
     * @return true if the papyrus was bound now.
     */
    public static boolean bind(ItemStack stack, ServerPlayer player) {
        Optional<Identifier> id = unboundSeshta(stack);
        if (id.isEmpty()) {
            return false;
        }
        Optional<Seshta> seshta = player.level().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.SESHTA)
                .get(ResourceKey.create(PrincipiaMagicaRegistries.Keys.SESHTA, id.get())).map(Holder.Reference::value);
        if (seshta.isEmpty()) {
            return false;
        }
        long seed = SeshtaGaps.seedFor(player.getUUID(), id.get());
        stack.set(DataComponentRegistry.SESHTA_PAPYRUS.get(), SeshtaPapyrusData.fresh(id.get(), seed, SeshtaGaps.positions(seshta.get(), seed)));
        stack.remove(DataComponentRegistry.UNBOUND_SESHTA.get());
        return true;
    }

    /**
     * Reads the papyrus in the hand. An unbound papyrus binds to the player first. The server reads it and tells the player the outcome, see
     * {@link SeshtaProgression.ReadResult}: a new unlock with a sound, or a message for each case that unlocks nothing. A solved papyrus is a
     * success, so the hand swings either way.
     */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            bind(stack, serverPlayer);
        }
        Optional<SeshtaPapyrusData> data = data(stack);
        if (data.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            SeshtaProgression.ReadResult result = SeshtaProgression.read(serverPlayer, data.get());
            feedback(serverPlayer, data.get(), result);
            return result == SeshtaProgression.ReadResult.NOT_SOLVED ? InteractionResult.FAIL : InteractionResult.SUCCESS;
        }
        return data.get().solved() ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    private static void feedback(ServerPlayer player, SeshtaPapyrusData data, SeshtaProgression.ReadResult result) {
        switch (result) {
            case GRANTED -> {
                player.sendOverlayMessage(Component.translatable("message.principiamagica.seshta_papyrus.unlocked",
                        Component.translatable(Util.makeDescriptionId("seshta", data.seshta()))));
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                        SoundSource.PLAYERS);
            }
            case ALREADY_KNOWN -> player.sendOverlayMessage(Component.translatable("message.principiamagica.seshta_papyrus.already_known"));
            case NOT_SOLVED -> player.sendOverlayMessage(Component.translatable("message.principiamagica.seshta_papyrus.unsolved"));
            case UNKNOWN_SESHTA -> player.sendOverlayMessage(Component.translatable("message.principiamagica.seshta_papyrus.unknown_seshta"));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        unboundSeshta(stack).ifPresent(seshta -> {
            adder.accept(Component.translatable("tooltip.principiamagica.seshta_papyrus.subject",
                    Component.translatable(Util.makeDescriptionId("seshta", seshta))).withStyle(ChatFormatting.GRAY));
            adder.accept(Component.translatable("tooltip.principiamagica.seshta_papyrus.unbound").withStyle(ChatFormatting.GRAY));
        });
        data(stack).ifPresent(data -> {
            adder.accept(Component.translatable("tooltip.principiamagica.seshta_papyrus.subject",
                    Component.translatable(Util.makeDescriptionId("seshta", data.seshta()))).withStyle(ChatFormatting.GRAY));
            int total = data.gaps().size();
            long filled = data.gaps().stream().filter(SeshtaPapyrusData.Gap::isFilled).count();
            adder.accept(Component.translatable("tooltip.principiamagica.seshta_papyrus.progress", filled, total).withStyle(ChatFormatting.GRAY));
            if (data.solved()) {
                adder.accept(Component.translatable("tooltip.principiamagica.seshta_papyrus.solved").withStyle(ChatFormatting.GOLD));
            }
        });
    }
}
