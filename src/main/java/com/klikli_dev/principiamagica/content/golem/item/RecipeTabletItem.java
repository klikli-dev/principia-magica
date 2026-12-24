// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipes;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * A Recipe Tablet: one crafting recipe, written on it with a Stylus, or dragged onto it from JEI. Give it to a crafting golem to make the golem
 * craft the recipe. The recipe itself is kept in the {@link DataComponentRegistry#RECIPE_TABLET} component, see {@link TabletRecipe}.
 * <p>
 * A blank tablet has no component, so blank tablets stack. A written tablet is opened with a right-click, see {@link RecipeTabletMenu}.
 */
public class RecipeTabletItem extends Item {

    public RecipeTabletItem(Properties properties) {
        super(properties);
    }

    /**
     * @return the tablet's recipe, or {@link TabletRecipe#EMPTY} if the tablet is blank
     */
    public static TabletRecipe recipeOf(ItemStack stack) {
        return stack.getOrDefault(DataComponentRegistry.RECIPE_TABLET.get(), TabletRecipe.EMPTY);
    }

    /**
     * @return the tablet's machine form, if it holds one. A tablet with the crafting form, or blank, has none.
     */
    public static Optional<MachineRecipe> machineOf(ItemStack stack) {
        return Optional.ofNullable(stack.get(DataComponentRegistry.RECIPE_MACHINE.get()));
    }

    /**
     * Writes the machine form on the tablet, replacing its crafting form: a tablet holds one form. A recipe that is not valid, see
     * {@link MachineRecipes#problem}, is not written and the tablet stays as it was.
     *
     * @return true if the recipe was written
     */
    public static boolean writeMachine(ItemStack stack, MachineRecipe recipe) {
        if (MachineRecipes.problem(recipe).isPresent()) {
            return false;
        }

        stack.remove(DataComponentRegistry.RECIPE_TABLET.get());
        stack.set(DataComponentRegistry.RECIPE_MACHINE.get(), recipe);
        return true;
    }

    /**
     * What a tablet holds: nothing at all, a pattern that makes nothing, or a result.
     */
    public enum Status {
        BLANK,
        MAKES_NOTHING,
        MAKES
    }

    /**
     * @return the tablet's status: blank if the pattern holds no item, makes nothing if the pattern holds items but no result, else makes
     */
    public static Status statusOf(TabletRecipe recipe) {
        if (recipe.pattern().stream().allMatch(ItemStack::isEmpty)) {
            return Status.BLANK;
        }
        return recipe.result().isEmpty() ? Status.MAKES_NOTHING : Status.MAKES;
    }

    /**
     * @return true if the stack is a tablet with a written recipe, i.e. one that has the component
     */
    public static boolean isWritten(ItemStack stack) {
        return stack.has(DataComponentRegistry.RECIPE_TABLET.get());
    }

    /**
     * A right-click opens the pattern of the tablet in hand, on the server. The tablet's slot is the selected slot for the main hand and the
     * offhand slot for the offhand.
     */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            Inventory inventory = serverPlayer.getInventory();
            int slot = hand == InteractionHand.OFF_HAND ? Inventory.SLOT_OFFHAND : inventory.getSelectedSlot();
            RecipeTabletMenu.openHeld(serverPlayer, slot);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Shows what the tablet makes, or that it is blank, and how to write it.
     */
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        TabletRecipe recipe = recipeOf(stack);
        switch (statusOf(recipe)) {
            case BLANK -> adder.accept(Component.translatable("tooltip.principiamagica.recipe_tablet.blank").withStyle(ChatFormatting.GRAY));
            case MAKES_NOTHING -> adder.accept(Component.translatable("tooltip.principiamagica.recipe_tablet.makes_nothing").withStyle(ChatFormatting.GRAY));
            case MAKES -> adder.accept(Component.translatable("tooltip.principiamagica.recipe_tablet.makes", recipe.result().getHoverName(),
                    recipe.result().getCount()).withStyle(ChatFormatting.GRAY));
        }
        adder.accept(Component.translatable("tooltip.principiamagica.recipe_tablet.hint_write").withStyle(ChatFormatting.DARK_GRAY));
    }
}
