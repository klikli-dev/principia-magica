// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeBlockEntity;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeChain;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeEntries;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeLayout;
import com.klikli_dev.principiamagica.content.libation.gauge.PrincipleGaugeMenu;
import com.klikli_dev.principiamagica.content.libation.item.ClayPhialItem;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.network.messages.MessageSetGaugeFilter;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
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

import java.util.List;

public class GaugeGameTests {

    private static final BlockPos HOST = new BlockPos(3, 2, 4);
    private static final BlockPos GAUGE = new BlockPos(3, 2, 3);

    /**
     * A filled clay phial sets the filter to the phial's full chain, and a sneak empty-hand click clears it.
     * The clicks go through the block the way vanilla dispatches them: an empty hand must come back as
     * TRY_WITH_EMPTY_HAND from the item use, or vanilla never calls the empty-hand use and the clear is swallowed.
     */
    public static void filledPhialSetsFilterSneakEmptyClears(GameTestHelper helper) {
        var gauge = placeGauge(helper);
        ServerPlayer player = MockPlayers.serverPlayer(helper);

        Chain chain = Chain.of(new Link(PrincipleRegistry.SILT, 2), new Link(PrincipleRegistry.ASH, 1));
        var set = useOnGauge(helper, player, ClayPhialItem.createFilled(chain, ClayPhialItem.CAPACITY), false);
        helper.assertTrue(set.consumesAction(), "A filled phial should set the gauge filter");
        helper.assertTrue(PrincipleGaugeChain.sameChain(gauge.getFilter(), chain),
                "The filter should match the phial's full chain, got " + gauge.getFilter());

        var cleared = useOnGauge(helper, player, ItemStack.EMPTY, true);
        helper.assertTrue(cleared.consumesAction(), "A sneak empty-hand click should be consumed by the gauge");
        helper.assertTrue(gauge.getFilter().isEmpty(), "A sneak empty-hand click should clear the filter");
        helper.succeed();
    }

    /**
     * With an item in the offhand, vanilla suppresses the block use of a sneak-click entirely, so the clear has to come through
     * the right-click-block event instead. Without sneaking the event must leave the filter alone.
     */
    public static void sneakClearWithItemInOffhand(GameTestHelper helper) {
        var gauge = placeGauge(helper);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        useOnGauge(helper, player, filledPhial(), false);
        helper.assertTrue(!gauge.getFilter().isEmpty(), "The phial should set the filter first");

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STICK));
        player.setShiftKeyDown(false);
        var plain = rightClickEvent(helper, player);
        PrincipleGaugeBlockEntity.onRightClickBlock(plain);
        helper.assertTrue(!plain.isCanceled() && !gauge.getFilter().isEmpty(),
                "A plain click should not clear the filter via the event");

        player.setShiftKeyDown(true);
        var sneak = rightClickEvent(helper, player);
        PrincipleGaugeBlockEntity.onRightClickBlock(sneak);
        helper.assertTrue(sneak.isCanceled(), "The sneak clear should consume the click so the offhand item does not also use");
        helper.assertTrue(gauge.getFilter().isEmpty(), "The sneak click should clear the filter even with an item in the offhand");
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

        ServerPlayer player = MockPlayers.serverPlayer(helper);
        useOnGauge(helper, player, filledPhial(), false);
        helper.assertTrue(gauge.comparatorSignal() == 15,
                "A chain of only the filtered principle should read 15, got " + gauge.comparatorSignal());

        useOnGauge(helper, player, ItemStack.EMPTY, true);
        helper.assertTrue(gauge.comparatorSignal() == 8, "After clearing the signal should read the fill level again, got " + gauge.comparatorSignal());
        helper.succeed();
    }

    /**
     * Plain empty-hand right-click on a placed gauge opens the picker menu. Single-principle filters report weight share;
     * multi-link/multiplicity chain filters require an exact match (15 on match, 0 otherwise). Clearing restores fill level,
     * and moving out of reach invalidates the menu and refuses further edits.
     */
    public static void emptyHandOpensMenuAndSetsOrClearsFilter(GameTestHelper helper) {
        var gauge = placeGauge(helper);
        VesselBlockEntity host = (VesselBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(HOST));
        Chain gleam = Chain.of(new Link(PrincipleRegistry.GLEAM, 1));
        Chain silt2Ash = Chain.of(new Link(PrincipleRegistry.SILT, 2), new Link(PrincipleRegistry.ASH, 1));
        Chain ashSilt2 = Chain.of(new Link(PrincipleRegistry.ASH, 1), new Link(PrincipleRegistry.SILT, 2));
        Chain siltAsh = Chain.of(new Link(PrincipleRegistry.SILT, 1), new Link(PrincipleRegistry.ASH, 1));
        host.libationTank().fill(Libation.ofVolume(gleam, 1000), false);

        ServerPlayer player = MockPlayers.serverPlayer(helper);
        BlockPos gaugePos = helper.absolutePos(GAUGE);
        player.setPos(gaugePos.getX() + 0.5, gaugePos.getY(), gaugePos.getZ() + 0.5);

        var opened = useOnGauge(helper, player, ItemStack.EMPTY, false);
        helper.assertTrue(opened.consumesAction(), "Plain empty-hand click should open the gauge menu");
        helper.assertTrue(player.containerMenu instanceof PrincipleGaugeMenu,
                "Expected PrincipleGaugeMenu, got " + player.containerMenu);

        PrincipleGaugeMenu menu = (PrincipleGaugeMenu) player.containerMenu;
        new MessageSetGaugeFilter(gleam).onServerReceived(helper.getLevel().getServer(), player);
        helper.assertTrue(PrincipleGaugeChain.sameChain(gauge.getFilter(), gleam),
                "Menu should set gauge filter to Gleam");
        helper.assertTrue(gauge.comparatorSignal() == 15,
                "Filtered Gleam gauge should read 15, got " + gauge.comparatorSignal());

        new MessageSetGaugeFilter(silt2Ash).onServerReceived(helper.getLevel().getServer(), player);
        helper.assertTrue(gauge.comparatorSignal() == 0, "Different chain should read 0 for multi-link filter");

        host.libationTank().set(Libation.ofVolume(silt2Ash, 1000));
        helper.assertTrue(gauge.comparatorSignal() == 15, "Exact chain match should read 15");

        host.libationTank().set(Libation.ofVolume(ashSilt2, 1000));
        helper.assertTrue(gauge.comparatorSignal() == 0, "Reversed chain order should read 0");

        host.libationTank().set(Libation.ofVolume(siltAsh, 1000));
        helper.assertTrue(gauge.comparatorSignal() == 0, "Wrong multiplicity should read 0");

        new MessageSetGaugeFilter(Chain.EMPTY).onServerReceived(helper.getLevel().getServer(), player);
        helper.assertTrue(gauge.getFilter().isEmpty(), "Empty chain should clear the gauge filter");
        helper.assertTrue(gauge.comparatorSignal() == 8,
                "Cleared gauge should read fill level 8, got " + gauge.comparatorSignal());

        player.setPos(gaugePos.getX() + 20.0, gaugePos.getY(), gaugePos.getZ() + 20.0);
        helper.assertTrue(!menu.stillValid(player), "Menu should be invalid when player is out of reach");
        new MessageSetGaugeFilter(gleam).onServerReceived(helper.getLevel().getServer(), player);
        helper.assertTrue(gauge.getFilter().isEmpty(), "Out-of-reach menu should refuse edits");
        helper.succeed();
    }

    /**
     * Sneak-using a Principle Gauge item opens the picker menu, stores the selected chain filter in GAUGE_FILTER,
     * and removes the component when cleared back to fill level so default gauges can stack again.
     */
    public static void heldItemOpensMenuAndStoresFilter(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        ItemStack stack = new ItemStack(ItemRegistry.PRINCIPLE_GAUGE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setShiftKeyDown(true);

        InteractionResult result = stack.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(result.consumesAction(), "Sneak-using a held gauge should consume the action");
        helper.assertTrue(player.containerMenu instanceof PrincipleGaugeMenu,
                "Expected PrincipleGaugeMenu for held gauge, got " + player.containerMenu);

        Chain filter = Chain.of(new Link(PrincipleRegistry.LOAM, 1), new Link(PrincipleRegistry.ASH, 2));
        new MessageSetGaugeFilter(filter).onServerReceived(helper.getLevel().getServer(), player);
        Chain stored = stack.get(DataComponentRegistry.GAUGE_FILTER.get());
        helper.assertTrue(stored != null && PrincipleGaugeChain.sameChain(stored, filter),
                "Held gauge should store Loam · Ash² in GAUGE_FILTER, got " + stored);

        new MessageSetGaugeFilter(Chain.EMPTY).onServerReceived(helper.getLevel().getServer(), player);
        helper.assertTrue(!stack.has(DataComponentRegistry.GAUGE_FILTER.get()),
                "Clearing held gauge filter should remove GAUGE_FILTER component");
        helper.succeed();
    }

    /**
     * PrincipleGaugeEntries returns one flat ordered list (Primal -> Compound -> Exalted) with search filtering,
     * and PrincipleGaugeChain appends, stacks, decrements, removes, and enforces limits properly.
     */
    public static void principleGroupingAndSearchFilter(GameTestHelper helper) {
        List<Holder.Reference<Principle>> all = PrincipleGaugeEntries.filtered("",
                h -> h.unwrapKey().orElseThrow().identifier().getPath());
        helper.assertTrue(all.size() == 20, "Expected 20 principles in flat list, got " + all.size());
        helper.assertTrue(all.get(0).value().grade() == Principle.Grade.PRIMAL, "First principle should be Primal");
        helper.assertTrue(all.get(4).value().grade() == Principle.Grade.COMPOUND, "5th principle should be Compound");
        helper.assertTrue(all.get(12).value().grade() == Principle.Grade.EXALTED, "13th principle should be Exalted");

        List<Holder.Reference<Principle>> gleam = PrincipleGaugeEntries.filtered("gleam",
                h -> h.unwrapKey().orElseThrow().identifier().getPath());
        helper.assertTrue(gleam.size() == 1 && gleam.getFirst().value() == PrincipleRegistry.GLEAM.get(),
                "Expected only Gleam when searching 'gleam', got " + gleam);

        List<Holder.Reference<Principle>> none = PrincipleGaugeEntries.filtered("zzz_none",
                h -> h.unwrapKey().orElseThrow().identifier().getPath());
        helper.assertTrue(none.isEmpty(), "Expected empty result for unmatched search query");

        // Chain builder rules
        Chain c = Chain.EMPTY;
        c = PrincipleGaugeChain.append(c, PrincipleRegistry.SILT).orElseThrow();
        c = PrincipleGaugeChain.append(c, PrincipleRegistry.SILT).orElseThrow();
        c = PrincipleGaugeChain.append(c, PrincipleRegistry.ASH).orElseThrow();
        c = PrincipleGaugeChain.append(c, PrincipleRegistry.SILT).orElseThrow();
        helper.assertTrue(PrincipleGaugeChain.sameChain(c, Chain.of(
                new Link(PrincipleRegistry.SILT, 2),
                new Link(PrincipleRegistry.ASH, 1),
                new Link(PrincipleRegistry.SILT, 1))),
                "Expected Silt² · Ash · Silt, got " + c);

        Chain removedMiddle = PrincipleGaugeChain.removeAt(c, 1);
        helper.assertTrue(PrincipleGaugeChain.sameChain(removedMiddle, Chain.of(
                new Link(PrincipleRegistry.SILT, 3))),
                "Removing middle Ash should merge adjacent Silt links into Silt³, got " + removedMiddle);

        Chain decremented = PrincipleGaugeChain.decrementAt(removedMiddle, 0);
        helper.assertTrue(PrincipleGaugeChain.sameChain(decremented, Chain.of(
                new Link(PrincipleRegistry.SILT, 2))),
                "Decrementing Silt³ should yield Silt², got " + decremented);

        Chain maxMult = Chain.of(new Link(PrincipleRegistry.SILT, PrincipleGaugeChain.MAX_MULTIPLICITY));
        helper.assertTrue(PrincipleGaugeChain.append(maxMult, PrincipleRegistry.SILT).isEmpty(),
                "Should refuse exceeding MAX_MULTIPLICITY");

        Chain maxLinks = Chain.EMPTY;
        for (int i = 0; i < PrincipleGaugeChain.MAX_LINKS; i++) {
            maxLinks = PrincipleGaugeChain.append(maxLinks, (i % 2 == 0) ? PrincipleRegistry.SILT : PrincipleRegistry.ASH).orElseThrow();
        }
        helper.assertTrue(maxLinks.length() == 24, "Expected 24 links at MAX_LINKS, got " + maxLinks.length());
        helper.assertTrue(PrincipleGaugeChain.append(maxLinks, PrincipleRegistry.GLEAM).isEmpty(),
                "Should refuse exceeding MAX_LINKS");

        PrincipleGaugeLayout.ChainSlot full5 = PrincipleGaugeLayout.chainSlot(5, 6);
        helper.assertTrue(!full5.halfScale() && full5.size() == 18
                && full5.x() == PrincipleGaugeLayout.CHAIN_X + 5 * 19
                && full5.y() == PrincipleGaugeLayout.CHAIN_Y,
                "6-link chain slot 5 should be full size, got " + full5);

        PrincipleGaugeLayout.ChainSlot half6 = PrincipleGaugeLayout.chainSlot(6, 7);
        helper.assertTrue(half6.halfScale() && half6.size() == 9
                && half6.x() == PrincipleGaugeLayout.CHAIN_X + 6 * 10
                && half6.y() == PrincipleGaugeLayout.CHAIN_Y + 5,
                "7-link chain slot 6 should be half size centered in one row, got " + half6);

        PrincipleGaugeLayout.ChainSlot half11 = PrincipleGaugeLayout.chainSlot(11, 12);
        helper.assertTrue(half11.halfScale() && half11.size() == 9
                && half11.x() == PrincipleGaugeLayout.CHAIN_X + 11 * 10
                && half11.y() == PrincipleGaugeLayout.CHAIN_Y + 5,
                "12-link chain slot 11 should stay on single half-size row, got " + half11);

        PrincipleGaugeLayout.ChainSlot row2First = PrincipleGaugeLayout.chainSlot(12, 13);
        PrincipleGaugeLayout.ChainSlot row1First = PrincipleGaugeLayout.chainSlot(0, 13);
        helper.assertTrue(row1First.halfScale() && row1First.y() == PrincipleGaugeLayout.CHAIN_Y
                && row2First.halfScale() && row2First.size() == 9
                && row2First.x() == PrincipleGaugeLayout.CHAIN_X
                && row2First.y() == PrincipleGaugeLayout.CHAIN_Y + 10,
                "13-link chain should wrap slot 12 onto second half-size row, got " + row2First);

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
