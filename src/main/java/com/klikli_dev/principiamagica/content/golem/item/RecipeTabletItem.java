// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipes;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopParts;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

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
     * Writes the machine form on the tablet, replacing its crafting form: a tablet holds one form. A recipe that is not a draft or valid, see
     * {@link MachineRecipes#isDraft}, is not written and the tablet stays as it was. A draft is written: it lacks only its inputs or output.
     *
     * @return true if the recipe was written
     */
    public static boolean writeMachine(ItemStack stack, MachineRecipe recipe) {
        if (!MachineRecipes.isDraft(recipe)) {
            return false;
        }

        stack.remove(DataComponentRegistry.RECIPE_TABLET.get());
        stack.set(DataComponentRegistry.RECIPE_MACHINE.get(), recipe);
        return true;
    }

    /**
     * What a machine form holds: a form that a golem can use, or a draft that still lacks an input or the output.
     */
    public enum MachineStatus {
        /** The form is complete: it makes its output from its inputs. */
        MAKES,
        /** The form is a draft: it lacks its inputs or its output. */
        INCOMPLETE
    }

    /**
     * @return the status of the tablet's machine form, see {@link MachineStatus}. Empty if the tablet holds no machine form.
     */
    public static Optional<MachineStatus> machineStatusOf(ItemStack stack) {
        return machineOf(stack).map(recipe -> MachineRecipes.problem(recipe).isEmpty() ? MachineStatus.MAKES : MachineStatus.INCOMPLETE);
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
     * The one rule for a tablet used on a block, on the client and on the server: the block takes the use, and the tablet writes its machine, only with a
     * Stylus in the inventory and a block that can be a machine, see {@link WorkshopParts#canBeMachine}. Any other block passes. Vanilla sends the plain
     * use of the item, which opens the tablet, only after the block passes, so both sides must answer alike: a client that answered success here would
     * never open the tablet on the ground, and the server would never see the use.
     *
     * @return true if the tablet's use takes the block, see {@link #useOn} and {@link #onRightClickBlock}
     */
    public static boolean takesBlockUse(Player player, Level level, BlockPos pos) {
        return RecipeTabletMenu.hasStylus(player.getInventory()) && WorkshopParts.canBeMachine(level, pos);
    }

    /**
     * Using a tablet on a machine block writes that block as the tablet's machine, and a sneak also ties the machine to that very block, see
     * {@link MachineTabletEdits#pointAt}. The use takes the block only where {@link #takesBlockUse} says so; anywhere else it passes, and the plain use
     * of the tablet opens it. The client answers the same as the server and writes nothing: the server does the write.
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player contextPlayer = context.getPlayer();
        BlockPos pos = context.getClickedPos();
        if (contextPlayer == null || !takesBlockUse(contextPlayer, context.getLevel(), pos)) {
            return InteractionResult.PASS;
        }
        if (!(context.getLevel() instanceof ServerLevel level) || !(contextPlayer instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }

        ItemStack stack = context.getItemInHand();
        Optional<MachineRecipe> current = machineOf(stack);
        Optional<MachineRecipe> next = MachineTabletEdits.pointAt(level, current, pos, player.isShiftKeyDown());
        if (next.isPresent() && !next.equals(current)) {
            RecipeTabletMenu.writeOne(player, stack, held -> {
                held.remove(DataComponentRegistry.RECIPE_TABLET.get());
                held.set(DataComponentRegistry.RECIPE_MACHINE.get(), next.get());
            });
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Stops the block's own use, such as a furnace opening, where {@link #takesBlockUse} takes the tablet's use: the tablet writes the machine instead,
     * see {@link #useOn}. The tablet shelf and every other block keep their own use. Runs on both sides with the same rule.
     */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getItemStack().getItem() instanceof RecipeTabletItem)) {
            return;
        }

        if (takesBlockUse(event.getEntity(), event.getLevel(), event.getPos())) {
            event.setUseBlock(TriState.FALSE);
        }
    }

    /**
     * Shows what the tablet makes, or that it is blank, and how to write it.
     */
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        Optional<MachineRecipe> machine = machineOf(stack);
        if (machine.isPresent()) {
            appendMachineHover(machine.get(), adder);
            adder.accept(Component.translatable("tooltip.principiamagica.recipe_tablet.hint_write").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }

        TabletRecipe recipe = recipeOf(stack);
        switch (statusOf(recipe)) {
            case BLANK -> adder.accept(Component.translatable("tooltip.principiamagica.recipe_tablet.blank").withStyle(ChatFormatting.GRAY));
            case MAKES_NOTHING -> adder.accept(Component.translatable("tooltip.principiamagica.recipe_tablet.makes_nothing").withStyle(ChatFormatting.GRAY));
            case MAKES -> adder.accept(Component.translatable("tooltip.principiamagica.recipe_tablet.makes", recipe.result().getHoverName(),
                    recipe.result().getCount()).withStyle(ChatFormatting.GRAY));
        }
        adder.accept(Component.translatable("tooltip.principiamagica.recipe_tablet.hint_write").withStyle(ChatFormatting.DARK_GRAY));
    }

    /**
     * Shows the machine form's machine, and either what it makes or what it still lacks, see {@link MachineTabletHints}.
     */
    private static void appendMachineHover(MachineRecipe recipe, Consumer<Component> adder) {
        Component machine = Component.translatable(BuiltInRegistries.BLOCK.getValue(recipe.block()).getDescriptionId());
        Optional<MachineRecipes.Problem> problem = MachineRecipes.problem(recipe);
        if (problem.isEmpty()) {
            adder.accept(Component.translatable("tooltip.principiamagica.recipe_tablet.machine.makes", machine, recipe.result().getHoverName(),
                    recipe.result().getCount()).withStyle(ChatFormatting.GRAY));
        } else {
            adder.accept(Component.translatable("tooltip.principiamagica.recipe_tablet.machine.incomplete", machine,
                    Component.translatable(MachineTabletHints.keyOf(problem.get()))).withStyle(ChatFormatting.GRAY));
        }
    }
}
