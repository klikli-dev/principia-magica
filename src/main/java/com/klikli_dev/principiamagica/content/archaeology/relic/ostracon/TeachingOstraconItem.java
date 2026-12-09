// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic.ostracon;

import com.klikli_dev.principiamagica.content.readings.Readings;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * A teaching ostracon: a scribe's exercise. Read it in the hand to learn the chain of its item, see {@link Readings#read}. A learned
 * chain is a permanent free reading at the Scribe's Desk. The ostracon is used up when the chain is new; a known chain is refused and the
 * ostracon is kept.
 * <p>
 * The tooltip does not name the item, the reading reveals it.
 */
public class TeachingOstraconItem extends Item {

    public static final int STACK_SIZE = 16;

    public TeachingOstraconItem(Properties properties) {
        super(properties);
    }

    /**
     * @return an ostracon that records the item with the id when read.
     */
    public static ItemStack create(Identifier item) {
        ItemStack stack = new ItemStack(ItemRegistry.TEACHING_OSTRACON.get());
        stack.set(DataComponentRegistry.OSTRACON_ITEM.get(), item);
        return stack;
    }

    /**
     * @return the id of the item the ostracon records, empty if the stack carries none.
     */
    public static Optional<Identifier> item(ItemStack stack) {
        return Optional.ofNullable(stack.get(DataComponentRegistry.OSTRACON_ITEM.get()));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Optional<Identifier> id = item(stack);
        if (id.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        Optional<Item> target = BuiltInRegistries.ITEM.getOptional(id.get());
        if (target.isEmpty()) {
            return InteractionResult.FAIL;
        }

        Readings.ReadResult result = Readings.read(serverPlayer, new ItemStack(target.get()));
        switch (result) {
            case NEW -> {
                if (!player.isCreative()) {
                    stack.shrink(1);
                }
                serverPlayer.sendOverlayMessage(Readings.newReadingMessage(target.get(), "message.principiamagica.ostracon.teaches", "message.principiamagica.ostracon.teaches_kin"));
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS);
                return InteractionResult.SUCCESS;
            }
            case ALREADY_KNOWN -> {
                serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.ostracon.already_read"));
                return InteractionResult.FAIL;
            }
            case PROFANE -> {
                serverPlayer.sendOverlayMessage(Component.translatable("hud.principiamagica.nothing_to_read"));
                return InteractionResult.FAIL;
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        adder.accept(Component.translatable("tooltip.principiamagica.teaching_ostracon").withStyle(ChatFormatting.GRAY));
    }
}
