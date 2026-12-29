// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

/**
 * Gametests of the shared machine access path: the fixed face order for any sides, chosen by capability validity rather than by what is in the slots
 * now, marked sides overriding the order, several ingredients on different faces, and machines that offer no capability on their top or bottom face.
 */
public class MachineAccessGameTests {

    private static final Identifier BLOCK = Identifier.fromNamespaceAndPath("minecraft", "furnace");

    /**
     * A capability handler over fixed slots: validity follows the predicate, and extract simulates what the kind would be taken out without changing
     * anything.
     */
    private static final class Slots implements ResourceHandler<ItemResource> {
        private final List<ItemStack> stacks = new ArrayList<>();
        private final BiPredicate<Integer, ItemStack> valid;

        private Slots(BiPredicate<Integer, ItemStack> valid, ItemStack... initial) {
            this.valid = valid;
            this.stacks.addAll(List.of(initial));
        }

        @Override
        public int size() {
            return this.stacks.size();
        }

        @Override
        public ItemResource getResource(int index) {
            return ItemResource.of(this.stacks.get(index));
        }

        @Override
        public long getAmountAsLong(int index) {
            return this.stacks.get(index).getCount();
        }

        @Override
        public long getCapacityAsLong(int index, ItemResource resource) {
            return 64;
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return this.valid.test(index, resource.toStack());
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            ItemStack stack = this.stacks.get(index);
            return ItemStack.isSameItemSameComponents(stack, resource.toStack()) ? Math.min(amount, stack.getCount()) : 0;
        }
    }

    /**
     * Without marks, input takes the top face first and output the bottom face first, although every face would take or give the item.
     */
    public static void faceOrderPicksTopForInputAndBottomForOutput(GameTestHelper helper) {
        Map<Direction, ResourceHandler<ItemResource>> capabilities = new EnumMap<>(Direction.class);
        ResourceHandler<ItemResource> top = new Slots((slot, stack) -> true, new ItemStack(Items.GLASS, 1));
        ResourceHandler<ItemResource> side = new Slots((slot, stack) -> true, new ItemStack(Items.GLASS, 1));
        ResourceHandler<ItemResource> bottom = new Slots((slot, stack) -> true, new ItemStack(Items.GLASS, 1));
        capabilities.put(Direction.UP, top);
        capabilities.put(Direction.NORTH, side);
        capabilities.put(Direction.DOWN, bottom);

        List<ResourceHandler<ItemResource>> input = MachineAccess.inputHandlers(capabilities::get, Machine.of(BLOCK),
                new ItemStack(Items.OAK_LOG));
        helper.assertTrue(input.size() == 1 && input.getFirst() == top, "Input without marks uses the top face first, it used " + input);
        List<ResourceHandler<ItemResource>> output = MachineAccess.outputHandlers(capabilities::get, Machine.of(BLOCK),
                new ItemStack(Items.GLASS));
        helper.assertTrue(output.size() == 1 && output.getFirst() == bottom, "Output without marks uses the bottom face first, it used " + output);
        helper.succeed();
    }

    /**
     * A face that is valid for the item but full now is still the chosen face: the choice is by validity, not by what an insert would take now, so
     * the ingredient does not spill into another face.
     */
    public static void fullChosenFaceDoesNotSpillToAnotherFace(GameTestHelper helper) {
        Map<Direction, ResourceHandler<ItemResource>> capabilities = new EnumMap<>(Direction.class);
        ResourceHandler<ItemResource> fullTop = new Slots((slot, stack) -> true, new ItemStack(Items.OAK_LOG, 64));
        ResourceHandler<ItemResource> side = new Slots((slot, stack) -> true, new ItemStack(Items.OAK_LOG, 1));
        capabilities.put(Direction.UP, fullTop);
        capabilities.put(Direction.NORTH, side);

        List<ResourceHandler<ItemResource>> input = MachineAccess.inputHandlers(capabilities::get, Machine.of(BLOCK),
                new ItemStack(Items.OAK_LOG));
        helper.assertTrue(input.size() == 1 && input.getFirst() == fullTop,
                "A full face that is valid is chosen alone and does not spill to the side face, it used " + input);
        helper.succeed();
    }

    /**
     * Marked faces override the face order for both roles: input uses the marked input face instead of the top, output the marked output face
     * instead of the bottom.
     */
    public static void markedSidesOverrideTheFaceOrder(GameTestHelper helper) {
        Map<Direction, ResourceHandler<ItemResource>> capabilities = new EnumMap<>(Direction.class);
        ResourceHandler<ItemResource> top = new Slots((slot, stack) -> true, new ItemStack(Items.OAK_LOG, 1));
        ResourceHandler<ItemResource> east = new Slots((slot, stack) -> true, new ItemStack(Items.OAK_LOG, 1));
        ResourceHandler<ItemResource> bottom = new Slots((slot, stack) -> true, new ItemStack(Items.GLASS, 1));
        ResourceHandler<ItemResource> west = new Slots((slot, stack) -> true, new ItemStack(Items.GLASS, 1));
        capabilities.put(Direction.UP, top);
        capabilities.put(Direction.EAST, east);
        capabilities.put(Direction.DOWN, bottom);
        capabilities.put(Direction.WEST, west);
        Machine marked = new Machine(BLOCK, Map.of(Direction.EAST, MachineSide.INPUT, Direction.WEST, MachineSide.OUTPUT));

        List<ResourceHandler<ItemResource>> input = MachineAccess.inputHandlers(capabilities::get, marked, new ItemStack(Items.OAK_LOG));
        helper.assertTrue(input.size() == 1 && input.getFirst() == east, "The marked input side overrides the top, it used " + input);
        List<ResourceHandler<ItemResource>> output = MachineAccess.outputHandlers(capabilities::get, marked, new ItemStack(Items.GLASS));
        helper.assertTrue(output.size() == 1 && output.getFirst() == west, "The marked output side overrides the bottom, it used " + output);
        helper.succeed();
    }

    /**
     * Several ingredients may need different faces: each kind picks the first face valid for it, so one goes through the north face and the other
     * through the east face, and a kind no face accepts gets no handler.
     */
    public static void differentIngredientsUseDifferentFaces(GameTestHelper helper) {
        Map<Direction, ResourceHandler<ItemResource>> capabilities = new EnumMap<>(Direction.class);
        ResourceHandler<ItemResource> north = new Slots((slot, stack) -> stack.is(Items.SAND), new ItemStack(Items.SAND, 1));
        ResourceHandler<ItemResource> east = new Slots((slot, stack) -> stack.is(Items.COAL), new ItemStack(Items.COAL, 1));
        capabilities.put(Direction.NORTH, north);
        capabilities.put(Direction.EAST, east);
        Machine data = Machine.of(BLOCK);

        List<ResourceHandler<ItemResource>> sand = MachineAccess.inputHandlers(capabilities::get, data, new ItemStack(Items.SAND));
        List<ResourceHandler<ItemResource>> coal = MachineAccess.inputHandlers(capabilities::get, data, new ItemStack(Items.COAL));
        List<ResourceHandler<ItemResource>> diamond = MachineAccess.inputHandlers(capabilities::get, data, new ItemStack(Items.DIAMOND));
        helper.assertTrue(sand.size() == 1 && sand.getFirst() == north, "Sand uses the north face, it used " + sand);
        helper.assertTrue(coal.size() == 1 && coal.getFirst() == east, "Coal uses the east face, it used " + coal);
        helper.assertTrue(diamond.isEmpty(), "No face accepts a diamond, it got " + diamond);
        helper.succeed();
    }

    /**
     * Without marks, output uses the first face in the output order that has an item handler, even when it is empty now: a side face that holds
     * the result kind is not tried instead, so the empty bottom face offers nothing.
     */
    public static void emptyBottomFaceDoesNotFallThroughToSide(GameTestHelper helper) {
        Map<Direction, ResourceHandler<ItemResource>> capabilities = new EnumMap<>(Direction.class);
        ResourceHandler<ItemResource> bottom = new Slots((slot, stack) -> true, ItemStack.EMPTY);
        ResourceHandler<ItemResource> side = new Slots((slot, stack) -> true, new ItemStack(Items.GLASS, 1));
        capabilities.put(Direction.DOWN, bottom);
        capabilities.put(Direction.NORTH, side);

        List<ResourceHandler<ItemResource>> output = MachineAccess.outputHandlers(capabilities::get, Machine.of(BLOCK),
                new ItemStack(Items.GLASS));
        helper.assertTrue(output.size() == 1 && output.getFirst() == bottom,
                "Output without marks uses the empty bottom face alone and does not fall through to the side, it used " + output);
        ResourceHandler<ItemResource> chosen = output.getFirst();
        boolean offersResult = false;
        for (int slot = 0; slot < chosen.size(); slot++) {
            offersResult |= ItemStack.isSameItemSameComponents(chosen.getResource(slot).toStack(), new ItemStack(Items.GLASS));
        }
        helper.assertTrue(!offersResult, "The empty bottom face offers no result now, the side glass is not tried");
        helper.succeed();
    }

    /**
     * A machine that offers its capability only on a side face is used through that face: with no top or bottom capability, input and output both
     * find the side face.
     */
    public static void machineWithOnlySideFacesWorks(GameTestHelper helper) {
        Map<Direction, ResourceHandler<ItemResource>> capabilities = new EnumMap<>(Direction.class);
        ResourceHandler<ItemResource> side = new Slots((slot, stack) -> true, new ItemStack(Items.GLASS, 1));
        capabilities.put(Direction.EAST, side);
        Machine data = Machine.of(BLOCK);

        List<ResourceHandler<ItemResource>> input = MachineAccess.inputHandlers(capabilities::get, data, new ItemStack(Items.OAK_LOG));
        List<ResourceHandler<ItemResource>> output = MachineAccess.outputHandlers(capabilities::get, data, new ItemStack(Items.GLASS));
        helper.assertTrue(input.size() == 1 && input.getFirst() == side, "Input finds the only side face, it used " + input);
        helper.assertTrue(output.size() == 1 && output.getFirst() == side, "Output finds the only side face, it used " + output);
        helper.succeed();
    }
}
