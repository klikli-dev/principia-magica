// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jei;

import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardBinding;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardButtonGate;
import com.klikli_dev.principiamagica.content.golem.workshop.board.PortableOrderBoardItem;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.ClientOrderBoard;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.OrderBoardScreen;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import mezz.jei.api.gui.buttons.IButtonState;
import mezz.jei.api.gui.buttons.IIconButtonController;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.inputs.IJeiUserInput;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.advanced.IRecipeButtonControllerFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * The order board's button on a recipe, shown as a plus. It is there while a bound portable board is held, and while a board's screen is open or its recipe
 * view is. Pressing it opens the held board, or shows the open board on
 * the recipe's result, see {@link ClientOrderBoard#request}, and never orders: the player sets the amount and presses the order button. Disabled, with
 * the reason as its tooltip, only when the held board's last snapshot says the workshop cannot make the result; see {@link OrderBoardButtonGate}.
 * <p>
 * Everything here is JEI's API: the class is only loaded by JEI, so the mod runs without JEI.
 */
public final class OrderBoardRecipeButton implements IIconButtonController {

    private final ItemStack result;
    private OrderBoardButtonGate.Shown shown = OrderBoardButtonGate.Shown.HIDDEN;

    private OrderBoardRecipeButton(ItemStack result) {
        this.result = result;
    }

    /**
     * Makes a button for each recipe that has a result, see {@link OrderBoardRecipeButton}.
     */
    public static final class Factory implements IRecipeButtonControllerFactory {

        @Override
        public <T> @Nullable IIconButtonController createButtonController(IRecipeLayoutDrawable<T> recipeLayoutDrawable) {
            Optional<ItemStack> result = recipeLayoutDrawable.getRecipeSlotsView().getSlotViews().stream()
                    .filter(slot -> slot.getRole() == RecipeIngredientRole.OUTPUT)
                    .findFirst()
                    .flatMap(IRecipeSlotView::getDisplayedItemStack);
            return result.map(OrderBoardRecipeButton::new).orElse(null);
        }
    }

    @Override
    public void updateState(IButtonState state) {
        this.shown = this.shown();
        state.setVisible(this.shown != OrderBoardButtonGate.Shown.HIDDEN);
        state.setActive(this.shown != OrderBoardButtonGate.Shown.CANNOT_MAKE);
    }

    /**
     * What the button shows now: whether a bound board is held, and whether the held board's own snapshot refuses the result.
     */
    private OrderBoardButtonGate.Shown shown() {
        // The board's own screen is open, or the recipe view it was opened from: the button shows for the board it shows, as for a held board
        Optional<OrderBoardScreen> board = boardScreen();
        if (board.isPresent()) {
            return this.shownFor(board.get().board());
        }

        LocalPlayer player = Minecraft.getInstance().player;
        Optional<InteractionHand> hand = player == null ? Optional.empty() : heldBoardHand(player);
        if (hand.isEmpty()) {
            return OrderBoardButtonGate.Shown.HIDDEN;
        }

        BoardBinding binding = player.getItemInHand(hand.get()).get(DataComponentRegistry.ORDER_BOARD_BINDING.get());
        return this.shownFor(binding.board());
    }

    /**
     * @return the open board screen, or the board screen JEI's recipe view was opened from: a recipe view replaces the board's screen, and JEI keeps
     *         the screen it came from as its parent
     */
    private static Optional<OrderBoardScreen> boardScreen() {
        Screen screen = Minecraft.getInstance().screen;
        if (screen instanceof OrderBoardScreen board) {
            return Optional.of(board);
        }

        return PrincipiaMagicaJeiPlugin.runtime()
                .flatMap(runtime -> runtime.getRecipesGui().getParentScreen())
                .filter(OrderBoardScreen.class::isInstance)
                .map(OrderBoardScreen.class::cast);
    }

    /**
     * @return what the button shows for the board: the board's last snapshot decides whether the workshop can make the result
     */
    private OrderBoardButtonGate.Shown shownFor(GlobalPos board) {
        boolean snapshotForBoard = ClientOrderBoard.snapshotBoard().filter(board::equals).isPresent();
        boolean craftable = snapshotForBoard
                && ClientOrderBoard.snapshot().flatMap(snapshot -> WorkshopSnapshot.craftable(snapshot, this.result)).isPresent();
        return OrderBoardButtonGate.of(true, snapshotForBoard, craftable);
    }

    @Override
    public void getTooltips(ITooltipBuilder tooltip) {
        Component name = this.result.getHoverName();
        tooltip.add(this.shown == OrderBoardButtonGate.Shown.CANNOT_MAKE
                ? Component.translatable("gui.principiamagica.workshop.board.jei.cannot_make", name)
                : Component.translatable("gui.principiamagica.workshop.board.jei.open", name));
    }

    /**
     * Opens the held board on the result. The click is only consumed when the button is enabled; a simulated input only asks whether it would be.
     */
    @Override
    public boolean onPress(IJeiUserInput input) {
        if (this.shown != OrderBoardButtonGate.Shown.ENABLED) {
            return false;
        }
        if (input.isSimulate()) {
            return true;
        }

        Minecraft minecraft = Minecraft.getInstance();
        Optional<OrderBoardScreen> board = boardScreen();
        if (board.isPresent()) {
            // The board's screen is open, or its recipe view is: the recipe view gives the screen back to the board, and the pick goes to its page.
            // Nothing is used, so nothing is ordered. The board has the snapshot already, and no new one comes for a reopened screen, so the pick is
            // applied now rather than with a snapshot.
            if (minecraft.screen != board.get()) {
                minecraft.setScreen(board.get());
            }
            board.get().pickFromJei(this.result);
            return true;
        }

        LocalPlayer player = minecraft.player;
        Optional<InteractionHand> hand = player == null ? Optional.empty() : heldBoardHand(player);
        if (hand.isEmpty() || minecraft.gameMode == null) {
            return false;
        }

        ClientOrderBoard.request(this.result);
        // The held board's own use opens it on the server, as an empty-hand use does; the pick is applied when the snapshot arrives
        minecraft.gameMode.useItem(player, hand.get());
        return true;
    }

    @Override
    public void drawExtras(GuiGraphicsExtractor guiGraphics, Rect2i buttonArea, int mouseX, int mouseY, float partialTicks) {
        Font font = Minecraft.getInstance().font;
        String plus = "+";
        int x = buttonArea.getX() + (buttonArea.getWidth() - font.width(plus)) / 2;
        int y = buttonArea.getY() + (buttonArea.getHeight() - font.lineHeight) / 2 + 1;
        guiGraphics.text(font, plus, x, y, this.shown == OrderBoardButtonGate.Shown.ENABLED ? 0xFFFFFFFF : 0xFF707070, true);
    }

    /**
     * @return the hand that holds a bound portable board, the main hand first
     */
    private static Optional<InteractionHand> heldBoardHand(LocalPlayer player) {
        if (holdsBoundBoard(player.getMainHandItem())) {
            return Optional.of(InteractionHand.MAIN_HAND);
        }
        if (holdsBoundBoard(player.getOffhandItem())) {
            return Optional.of(InteractionHand.OFF_HAND);
        }
        return Optional.empty();
    }

    private static boolean holdsBoundBoard(ItemStack stack) {
        return stack.getItem() instanceof PortableOrderBoardItem && stack.has(DataComponentRegistry.ORDER_BOARD_BINDING.get());
    }
}
