// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeBlockEntity;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public class GaugeGameTests {

    private static final BlockPos HOST = new BlockPos(3, 2, 4);
    private static final BlockPos GAUGE = new BlockPos(3, 2, 3);

    /**
     * A filled clay phial sets the filter to the phial chain's first principle, a plain empty-hand click only asks for it, and a
     * sneak empty-hand click clears it. The clicks go through the block the way vanilla dispatches them: an empty hand must come
     * back as TRY_WITH_EMPTY_HAND from the item use, or vanilla never calls the empty-hand use and the clear is swallowed.
     */
    public static void filledPhialSetsFilterSneakEmptyClears(GameTestHelper helper) {
        var gauge = placeGauge(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();

        var set = useOnGauge(helper, player, filledPhial(), false);
        helper.assertTrue(set.consumesAction(), "A filled phial should set the gauge filter");
        helper.assertTrue(gauge.getFilter() != null && gauge.getFilter().value() == PrincipleRegistry.GLEAM.get(),
                "The filter should be the phial chain's first principle (Gleam), got " + gauge.getFilter());

        useOnGauge(helper, player, ItemStack.EMPTY, false);
        helper.assertTrue(gauge.getFilter() != null, "A plain empty-hand click should only ask for the filter, not clear it");

        var cleared = useOnGauge(helper, player, ItemStack.EMPTY, true);
        helper.assertTrue(cleared.consumesAction(), "A sneak empty-hand click should be consumed by the gauge");
        helper.assertTrue(gauge.getFilter() == null, "A sneak empty-hand click should clear the filter");
        helper.succeed();
    }

    /**
     * With an item in the offhand, vanilla suppresses the block use of a sneak-click entirely, so the clear has to come through
     * the right-click-block event instead. Without sneaking the event must leave the filter alone.
     */
    public static void sneakClearWithItemInOffhand(GameTestHelper helper) {
        var gauge = placeGauge(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        useOnGauge(helper, player, filledPhial(), false);
        helper.assertTrue(gauge.getFilter() != null, "The phial should set the filter first");

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STICK));
        player.setShiftKeyDown(false);
        var plain = rightClickEvent(helper, player);
        PrincipleGaugeBlockEntity.onRightClickBlock(plain);
        helper.assertTrue(!plain.isCanceled() && gauge.getFilter() != null, "A plain click should not clear the filter via the event");

        player.setShiftKeyDown(true);
        var sneak = rightClickEvent(helper, player);
        PrincipleGaugeBlockEntity.onRightClickBlock(sneak);
        helper.assertTrue(sneak.isCanceled(), "The sneak clear should consume the click so the offhand item does not also use");
        helper.assertTrue(gauge.getFilter() == null, "The sneak click should clear the filter even with an item in the offhand");
        helper.succeed();
    }

    /**
     * The comparator signal reads the fill level without a filter (half full reads 8 of 15), the filtered principle's share with
     * one (the whole chain is Gleam, so 15), and the fill level again after clearing.
     */
    public static void signalFillLevelAndFilterShare(GameTestHelper helper) {
        var gauge = placeGauge(helper);
        VesselBlockEntity host = (VesselBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(HOST));
        host.libationTank().fill(Libation.ofVolume(Chain.of(new Link(PrincipleRegistry.GLEAM, 1)), 1000), false);
        helper.assertTrue(gauge.comparatorSignal() == 8, "Half full should read 8 without a filter, got " + gauge.comparatorSignal());

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        useOnGauge(helper, player, filledPhial(), false);
        helper.assertTrue(gauge.comparatorSignal() == 15,
                "A chain of only the filtered principle should read 15, got " + gauge.comparatorSignal());

        useOnGauge(helper, player, ItemStack.EMPTY, true);
        helper.assertTrue(gauge.comparatorSignal() == 8, "After clearing the signal should read the fill level again, got " + gauge.comparatorSignal());
        helper.succeed();
    }

    private static PrincipleGaugeBlockEntity placeGauge(GameTestHelper helper) {
        helper.setBlock(HOST, BlockRegistry.NEMSET_JAR.get().defaultBlockState());
        helper.setBlock(GAUGE, BlockRegistry.PRINCIPLE_GAUGE.get().defaultBlockState());
        return (PrincipleGaugeBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(GAUGE));
    }

    private static ItemStack filledPhial() {
        return ClayPhialItem.createFilled(Chain.of(new Link(PrincipleRegistry.GLEAM, 1)), ClayPhialItem.CAPACITY);
    }

    /**
     * Uses the main hand on the gauge the way vanilla dispatches a block click: the item use first, and only an empty-hand try
     * falls through to the empty-hand use.
     */
    private static InteractionResult useOnGauge(GameTestHelper helper, Player player, ItemStack held, boolean sneaking) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.setShiftKeyDown(sneaking);
        BlockPos clicked = helper.absolutePos(GAUGE);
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

    private static PlayerInteractEvent.RightClickBlock rightClickEvent(GameTestHelper helper, Player player) {
        BlockPos clicked = helper.absolutePos(GAUGE);
        var hit = new BlockHitResult(Vec3.atCenterOf(clicked), Direction.NORTH, clicked, false);
        return new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, clicked, hit);
    }
}
