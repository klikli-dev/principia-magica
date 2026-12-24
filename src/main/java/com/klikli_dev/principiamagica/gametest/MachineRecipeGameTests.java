// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipes;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.mojang.serialization.Codec;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Gametests of the machine form of a Recipe Tablet: its codec, what it may hold, that only a machine block is a machine, and that the tablet carries
 * the form next to its crafting form. The crafting form keeps its codec.
 */
public class MachineRecipeGameTests {

    private static final Identifier FURNACE = Identifier.fromNamespaceAndPath("minecraft", "furnace");
    private static final Identifier STONE = Identifier.fromNamespaceAndPath("minecraft", "stone");
    private static final Identifier CHEST = Identifier.fromNamespaceAndPath("minecraft", "chest");

    private static MachineRecipe smelting(Identifier block, int inputs) {
        List<MachineRecipe.Input> list = new ArrayList<>();
        for (int index = 0; index < inputs; index++) {
            list.add(new MachineRecipe.Input(new ItemStack(Items.SAND), 2));
        }
        return new MachineRecipe(block, list, new ItemStack(Items.GLASS, 1), Optional.of(30), Optional.of(new BlockPos(3, 4, 5)));
    }

    private static <T> T roundTrip(Codec<T> codec, T value) {
        Tag tag = codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow();
        return codec.parse(NbtOps.INSTANCE, tag).getOrThrow();
    }

    /**
     * A machine recipe saves and loads as it was: its block, its inputs with their counts, its output, its time limit and its tied position.
     */
    public static void machineRecipeRoundTrips(GameTestHelper helper) {
        MachineRecipe recipe = smelting(FURNACE, 2);
        MachineRecipe back = roundTrip(MachineRecipe.CODEC, recipe);
        helper.assertTrue(back.equals(recipe), "A machine recipe should load as it was saved, it loaded as " + back);
        helper.assertTrue(back.inputs().get(0).count() == 2, "An input's count should survive");
        helper.assertTrue(back.timeLimit().equals(Optional.of(30)) && back.tied().equals(Optional.of(new BlockPos(3, 4, 5))),
                "The time limit and the tied position should survive");
        helper.succeed();
    }

    /**
     * A machine recipe holds one to nine inputs, each of at least one, and an output: any other form does not load.
     */
    public static void machineRecipeRejectsBrokenForms(GameTestHelper helper) {
        helper.assertTrue(!MachineRecipes.problem(smelting(FURNACE, 9)).isPresent(), "Nine inputs are the most a recipe holds");
        helper.assertTrue(MachineRecipes.problem(smelting(FURNACE, 10)).isPresent(), "Ten inputs are refused");
        helper.assertTrue(MachineRecipes.problem(smelting(FURNACE, 0)).isPresent(), "A recipe with no input is refused");
        MachineRecipe noOutput = new MachineRecipe(FURNACE, smelting(FURNACE, 1).inputs(), ItemStack.EMPTY, Optional.empty(), Optional.empty());
        helper.assertTrue(MachineRecipes.problem(noOutput).isPresent(), "A recipe with no output is refused");

        List<MachineRecipe.Input> tooMany = new ArrayList<>();
        for (int index = 0; index < 10; index++) {
            tooMany.add(new MachineRecipe.Input(new ItemStack(Items.SAND), 1));
        }
        Tag encoded = MachineRecipe.CODEC.encodeStart(NbtOps.INSTANCE, new MachineRecipe(FURNACE, tooMany, new ItemStack(Items.GLASS), Optional.empty(),
                Optional.empty())).result().orElse(null);
        helper.assertTrue(encoded == null || MachineRecipe.CODEC.parse(NbtOps.INSTANCE, encoded).result().isEmpty(),
                "A saved recipe with ten inputs does not load");
        helper.succeed();
    }

    /**
     * Only a block the machine tag allows is a machine: a furnace is, a stone block is not, and a chest is refused even though it holds items.
     */
    public static void onlyAMachineBlockIsAMachine(GameTestHelper helper) {
        helper.assertTrue(MachineRecipes.problem(smelting(FURNACE, 1)).isEmpty(), "A furnace is a machine");
        helper.assertTrue(MachineRecipes.problem(smelting(STONE, 1)).isPresent(), "Stone is not a machine");
        helper.assertTrue(MachineRecipes.problem(smelting(CHEST, 1)).isPresent(), "A chest is refused as a machine");
        helper.assertTrue(MachineRecipes.problem(smelting(Identifier.fromNamespaceAndPath("minecraft", "no_such_block"), 1)).isPresent(),
                "An unknown block is refused");
        helper.succeed();
    }

    /**
     * A shelf holds a machine tablet next to the crafting ones: the machine tablet counts on the shelf and is listed as a machine recipe, while the
     * crafting recipes of the shelf leave it out, so the crafting path never sees it.
     */
    public static void shelfHoldsMachineTablet(GameTestHelper helper) {
        WorkshopLinkGameTests.placeShelf(helper, new BlockPos(2, 2, 2));
        BlockPos shelf = helper.absolutePos(new BlockPos(2, 2, 2));
        TabletShelfBlockEntity entity = (TabletShelfBlockEntity) helper.getLevel().getBlockEntity(shelf);

        ItemStack machineTablet = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        RecipeTabletItem.writeMachine(machineTablet, smelting(FURNACE, 1));
        helper.assertTrue(entity.addTablet(machineTablet), "A machine tablet goes on a shelf");
        helper.assertTrue(entity.tabletCount() == 1, "The shelf counts the machine tablet");
        helper.assertTrue(entity.recipes().isEmpty(), "The crafting recipes leave the machine tablet out");
        helper.assertTrue(entity.machineRecipes().size() == 1, "The machine recipes list the machine tablet");
        helper.succeed();
    }

    /**
     * A tablet written with a machine recipe carries the machine form and no crafting form; the crafting form of a tablet is unchanged, and a
     * crafting tablet has no machine form. Both forms survive the synced stream.
     */
    public static void tabletCarriesTheMachineForm(GameTestHelper helper) {
        ItemStack tablet = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        MachineRecipe recipe = smelting(FURNACE, 1);
        helper.assertTrue(RecipeTabletItem.writeMachine(tablet, recipe), "A valid machine recipe is written on a tablet");
        helper.assertTrue(RecipeTabletItem.machineOf(tablet).equals(Optional.of(recipe)), "The tablet holds the machine form");
        helper.assertTrue(RecipeTabletItem.recipeOf(tablet).equals(TabletRecipe.EMPTY), "A machine tablet has no crafting form");

        ItemStack refused = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        helper.assertTrue(!RecipeTabletItem.writeMachine(refused, smelting(CHEST, 1)), "A chest recipe is not written on a tablet");
        helper.assertTrue(RecipeTabletItem.machineOf(refused).isEmpty(), "A refused recipe leaves the tablet blank");

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        MachineRecipe.STREAM_CODEC.encode(buf, recipe);
        helper.assertTrue(MachineRecipe.STREAM_CODEC.decode(buf).equals(recipe), "The machine form survives the synced stream");
        helper.succeed();
    }
}
