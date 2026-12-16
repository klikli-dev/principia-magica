// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.libation.incense.CenserBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class CenserGameTests {

    private static final BlockPos CENSER = new BlockPos(3, 2, 3);
    private static final int BURN_TICKS = 100;

    /**
     * A doused cone keeps the burn time it has left. Lighting it again burns only that time, not a full burn, so the cone cannot be reused
     * for free.
     */
    public static void dousedConeKeepsRemainingBurn(GameTestHelper helper) {
        var censer = placeCenser(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        useOnCenser(helper, player, new ItemStack(ItemRegistry.INCENSE_CONE.get()), false);
        helper.assertTrue(censer.isBurning(), "A cone should light the censer");

        helper.runAfterDelay(BURN_TICKS, () -> {
            int burned = CenserBlockEntity.BASE_BURN_TICKS - censer.burnTicks();
            helper.assertTrue(burned >= BURN_TICKS - 5, "The cone should burn while lit, burned " + burned);

            useOnCenser(helper, player, ItemStack.EMPTY, false);
            helper.assertTrue(!censer.isBurning(), "An empty-hand click should douse the censer");
            ItemStack cone = coneInInventory(player);
            helper.assertTrue(!cone.isEmpty(), "The doused cone should return to the player");
            int remaining = CenserBlockEntity.remainingTicks(cone);
            helper.assertTrue(remaining > 0 && remaining <= CenserBlockEntity.BASE_BURN_TICKS - BURN_TICKS + 5,
                    "The cone should keep the time it has left, got " + remaining);

            useOnCenser(helper, player, cone.copy(), false);
            helper.assertTrue(censer.isBurning() && censer.burnTicks() == remaining,
                    "Lighting the cone again should burn only what is left (" + remaining + "), burns " + censer.burnTicks());
            helper.succeed();
        });
    }

    /**
     * A shift-click on the burning censer shows its area on the client and changes nothing: the cone keeps burning and stays in the censer.
     */
    public static void sneakClickKeepsTheConeBurning(GameTestHelper helper) {
        var censer = placeCenser(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        useOnCenser(helper, player, new ItemStack(ItemRegistry.INCENSE_CONE.get()), false);
        int burnTicks = censer.burnTicks();

        var sneak = useOnCenser(helper, player, ItemStack.EMPTY, true);
        helper.assertTrue(sneak.consumesAction(), "A shift-click on the censer should be consumed, it shows the area");
        helper.assertTrue(censer.isBurning() && !censer.getCone().isEmpty() && censer.burnTicks() == burnTicks,
                "A shift-click should not douse the censer or take the cone");
        helper.succeed();
    }

    private static CenserBlockEntity placeCenser(GameTestHelper helper) {
        helper.setBlock(CENSER, BlockRegistry.CENSER.get().defaultBlockState());
        return (CenserBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(CENSER));
    }

    /**
     * Uses the main hand on the censer the way vanilla dispatches a block click: the item use first, and only an empty-hand try
     * falls through to the empty-hand use.
     */
    private static InteractionResult useOnCenser(GameTestHelper helper, Player player, ItemStack held, boolean sneaking) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.setShiftKeyDown(sneaking);
        BlockPos clicked = helper.absolutePos(CENSER);
        var hit = new BlockHitResult(Vec3.atCenterOf(clicked), Direction.NORTH, clicked, false);
        var state = helper.getLevel().getBlockState(clicked);
        InteractionResult result = state.useItemOn(player.getItemInHand(InteractionHand.MAIN_HAND), helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        if (result.consumesAction()) {
            return result;
        }
        if (result instanceof InteractionResult.TryEmptyHandInteraction) {
            return state.useWithoutItem(helper.getLevel(), player, hit);
        }
        return result;
    }

    private static ItemStack coneInInventory(Player player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (CenserBlockEntity.isCone(stack)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }
}
