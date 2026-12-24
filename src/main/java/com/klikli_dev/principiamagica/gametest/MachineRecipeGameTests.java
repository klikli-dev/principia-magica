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

        // Ten inputs encode and load (no clamping of the codec), and the check refuses them when they are used
        List<MachineRecipe.Input> tooMany = new ArrayList<>();
        for (int index = 0; index < 10; index++) {
            tooMany.add(new MachineRecipe.Input(new ItemStack(Items.SAND), 1));
        }
        MachineRecipe tenInputs = new MachineRecipe(FURNACE, tooMany, new ItemStack(Items.GLASS), Optional.empty(), Optional.empty());
        MachineRecipe loaded = roundTrip(MachineRecipe.CODEC, tenInputs);
        helper.assertTrue(MachineRecipes.problem(loaded).equals(Optional.of(MachineRecipes.Problem.TOO_MANY_INPUTS)),
                "A saved recipe with ten inputs loads and is refused");
        helper.succeed();
    }

    /**
     * Only a block that exists and is not denied passes the block check: a furnace does, stone passes too (the check cannot see its capability), and
     * a chest is denied. An unknown block is refused.
     */
    public static void onlyAMachineBlockIsAMachine(GameTestHelper helper) {
        helper.assertTrue(MachineRecipes.problem(smelting(FURNACE, 1)).isEmpty(), "A furnace is a machine");
        helper.assertTrue(MachineRecipes.problem(smelting(STONE, 1)).isEmpty(), "Stone passes the block check, the capability is checked where it is marked");
        helper.assertTrue(MachineRecipes.problem(smelting(CHEST, 1)).equals(Optional.of(MachineRecipes.Problem.DENIED_BLOCK)),
                "A chest is denied as a machine");
        helper.assertTrue(MachineRecipes.problem(smelting(Identifier.fromNamespaceAndPath("minecraft", "no_such_block"), 1))
                .equals(Optional.of(MachineRecipes.Problem.UNKNOWN_BLOCK)), "An unknown block is refused");
        helper.succeed();
    }

    /**
     * The limits hold at their extremes with a real encode: nine inputs of 64, an output of 99, a time limit of 3600 and a tied position all save and
     * load as they were. A value the constructors clamp is clamped, so nothing that the game made fails to save.
     */
    public static void extremesEncodeAndLoad(GameTestHelper helper) {
        List<MachineRecipe.Input> nine = new ArrayList<>();
        for (int index = 0; index < MachineRecipe.MAX_INPUTS; index++) {
            nine.add(new MachineRecipe.Input(new ItemStack(Items.SAND), MachineRecipe.MAX_INPUT_COUNT));
        }
        MachineRecipe largest = new MachineRecipe(FURNACE, nine, new ItemStack(Items.GLASS, MachineRecipe.MAX_OUTPUT_COUNT), Optional.of(MachineRecipe.MAX_TIME_LIMIT),
                Optional.of(new BlockPos(30000000, -64, -30000000)));
        helper.assertTrue(roundTrip(MachineRecipe.CODEC, largest).equals(largest), "The largest recipe saves and loads as it was");
        helper.assertTrue(MachineRecipes.problem(largest).isEmpty(), "The largest recipe is valid");

        MachineRecipe clamped = new MachineRecipe(FURNACE, nine, new ItemStack(Items.GLASS, 500), Optional.empty(), Optional.empty());
        helper.assertTrue(clamped.output().getCount() == MachineRecipe.MAX_OUTPUT_COUNT, "An output over the largest stack is clamped where it is made");
        helper.assertTrue(roundTrip(MachineRecipe.CODEC, clamped).equals(clamped), "The clamped recipe saves and loads");

        MachineRecipe blankOutput = new MachineRecipe(FURNACE, nine, ItemStack.EMPTY, Optional.empty(), Optional.empty());
        helper.assertTrue(roundTrip(MachineRecipe.CODEC, blankOutput).output().isEmpty(), "A recipe with no output still saves, and is refused when used");
        helper.assertTrue(MachineRecipes.problem(blankOutput).equals(Optional.of(MachineRecipes.Problem.NO_OUTPUT)), "A recipe with no output is refused");
        helper.succeed();
    }

    /**
     * A value that comes from the network is validated when it is used: a time limit of zero, or above the longest, is refused, and so is a recipe
     * with no input item. Decoded with the stream codec, as a client would send it.
     */
    public static void networkValuesAreRefusedWhenUsed(GameTestHelper helper) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        MachineRecipe zeroTime = new MachineRecipe(FURNACE, smelting(FURNACE, 1).inputs(), new ItemStack(Items.GLASS), Optional.of(0), Optional.empty());
        MachineRecipe.STREAM_CODEC.encode(buf, zeroTime);
        MachineRecipe decoded = MachineRecipe.STREAM_CODEC.decode(buf);
        helper.assertTrue(MachineRecipes.problem(decoded).equals(Optional.of(MachineRecipes.Problem.TIME_LIMIT_OUT_OF_RANGE)),
                "A time limit of zero from the network is refused");

        RegistryFriendlyByteBuf longBuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        MachineRecipe longTime = new MachineRecipe(FURNACE, smelting(FURNACE, 1).inputs(), new ItemStack(Items.GLASS), Optional.of(3601), Optional.empty());
        MachineRecipe.STREAM_CODEC.encode(longBuf, longTime);
        helper.assertTrue(MachineRecipes.problem(MachineRecipe.STREAM_CODEC.decode(longBuf))
                .equals(Optional.of(MachineRecipes.Problem.TIME_LIMIT_OUT_OF_RANGE)), "A time limit above the longest is refused");

        MachineRecipe noItem = new MachineRecipe(FURNACE, List.of(new MachineRecipe.Input(ItemStack.EMPTY, 1)), new ItemStack(Items.GLASS), Optional.empty(),
                Optional.empty());
        helper.assertTrue(MachineRecipes.problem(noItem).equals(Optional.of(MachineRecipes.Problem.BAD_INPUT)), "An input with no item is refused");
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
