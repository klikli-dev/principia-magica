// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterState;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStorage;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanner;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPouch;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipes;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageJob;
import com.klikli_dev.principiamagica.content.golem.menu.GolemMenu;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealEdits;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.mojang.serialization.DataResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Gametests of the crafting golem: keeping items in stock with one or two containers, tags and bucket remainders, sharing a storage without
 * overproducing, surplus that must settle, every stuck reason, the state through pickup, death, tablet swap and axiom removal, save and load in
 * each run stage, storage and crafting golems together, and old data that still decodes.
 * <p>
 * Stock targets are set in code: a sorted chest gets a Clay Seal with an Items entry and an amount, see {@link #sortedChest}.
 */
public class CraftingGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos SECOND_GOLEM_POS = new BlockPos(0, 2, 2);
    private static final BlockPos CATCH_ALL_POS = new BlockPos(2, 2, 0);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    /**
     * The long wait for a batch of crafts, with walks and the sitting crafts.
     */
    private static final int LONG_WAIT_TICKS = 4000;

    // --- helpers ---

    /**
     * A Clay Seal on the east side of the chest at rel, with the Items configuration. The chest itself is placed by {@link StorageGameTests#chest}.
     */
    static void sortedChest(GameTestHelper helper, BlockPos rel, SealConfig config, ItemStack... stacks) {
        StorageGameTests.chest(helper, rel, stacks);
        SealGameTests.seal(helper, rel.east(), Direction.EAST, config);
    }

    /**
     * An Items configuration that keeps the items in stock: an allow list of the items, with the amount of each entry in the same order.
     */
    static SealConfig.ItemsSettings stock(Item[] items, int... amounts) {
        List<ItemStack> stacks = Arrays.stream(items).map(ItemStack::new).toList();
        SealConfig.ItemsSettings config = SealConfig.ItemsSettings.EMPTY
                .withItems(new ListFilterState(ItemContainerContents.fromItems(stacks), ListFilterMode.ALLOW, false));
        for (int index = 0; index < amounts.length; index++) {
            config = config.withStock(index, amounts[index]);
        }
        return config;
    }

    /**
     * A written Recipe Tablet with the pattern of nine cells, row by row, null for an empty cell. The recipe is resolved on the server like a
     * player's writing would be.
     */
    static ItemStack tablet(GameTestHelper helper, Item... cells) {
        List<ItemStack> pattern = new ArrayList<>();
        for (Item cell : cells) {
            pattern.add(cell == null ? ItemStack.EMPTY : new ItemStack(cell));
        }
        TabletRecipe resolved = TabletRecipes.resolve(helper.getLevel(), new TabletRecipe(pattern, Optional.empty(), ItemStack.EMPTY));
        return writtenTablet(resolved);
    }

    static ItemStack writtenTablet(TabletRecipe recipe) {
        ItemStack stack = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        stack.set(DataComponentRegistry.RECIPE_TABLET.get(), recipe);
        return stack;
    }

    /**
     * The tablet for one torch: a coal on top of a stick, which makes four torches.
     */
    static ItemStack torchTablet(GameTestHelper helper) {
        return tablet(helper, null, Items.COAL, null, null, Items.STICK, null, null, null, null);
    }

    static GolemEntity craftingGolem(GameTestHelper helper, BlockPos rel, List<ContainerLink> links, ItemStack tablet) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), rel);
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD).withJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(CraftingJob.KEY).orElseThrow(), null));
        golem.setOwnerUUID(UUID.randomUUID());
        golem.setAnchor(GlobalPos.of(level.dimension(), helper.absolutePos(rel)));
        golem.updateWorkplace(workplace -> workplace.withLinks(links).markInitialized());
        golem.setTablet(tablet);
        return golem;
    }

    static ContainerLink link(GameTestHelper helper, BlockPos rel, ContainerRole role) {
        return StorageGameTests.link(helper, rel, role);
    }

    /**
     * The items of the kind across the container at rel, see {@link StorageGameTests#countIn}.
     */
    static int countIn(GameTestHelper helper, BlockPos rel, Item item) {
        return StorageGameTests.countIn(helper, rel, item);
    }

    static int countPouch(GolemEntity golem, Item item) {
        return golem.getPouch().count(stack -> stack.is(item));
    }

    static int countDropped(GameTestHelper helper, AABB area, Item item) {
        int count = 0;
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, area)) {
            if (entity.getItem().is(item)) {
                count += entity.getItem().getCount();
            }
        }
        return count;
    }

    /**
     * Items in the containers and the pouch, the sum that is conserved while a golem moves items: with a torch made from one coal and one stick
     * giving four torches, see the conservation tests.
     */
    static void fillPouch(GolemEntity golem, Item item, int count) {
        golem.getPouch().insert(new ItemStack(item, count));
    }

    // --- stock with one or two containers ---

    /**
     * One golem and one chest: the chest holds the coal and the sticks and is also the stock container of the torches. The golem makes the
     * torches until the chest keeps 64.
     */
    public static void keepTorchesOneGolemOneChest(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.TORCH}, 64),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH)), torchTablet(helper));

        helper.succeedWhen(() -> helper.assertTrue(countIn(helper, SORTED_POS, Items.TORCH) == 64,
                "The chest should keep 64 torches, has " + countIn(helper, SORTED_POS, Items.TORCH)));
    }

    /**
     * One golem, a stock chest and a second chest that holds the ingredients. The ingredients come from the second chest.
     */
    public static void keepTorchesOneGolemTwoChests(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.TORCH}, 64));
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH), link(helper, CATCH_ALL_POS, ContainerRole.BOTH)),
                torchTablet(helper));

        helper.succeedWhen(() -> helper.assertTrue(countIn(helper, SORTED_POS, Items.TORCH) == 64,
                "The stock chest should keep 64 torches, has " + countIn(helper, SORTED_POS, Items.TORCH)));
    }

    /**
     * A tag ingredient: the crafting table takes any planks, so spruce planks make it.
     */
    public static void tagIngredientAcceptsAnyPlanks(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.CRAFTING_TABLE}, 1));
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.SPRUCE_PLANKS, 4));
        ItemStack table = tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null);
        craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH), link(helper, CATCH_ALL_POS, ContainerRole.BOTH)), table);

        helper.succeedWhen(() -> helper.assertTrue(countIn(helper, SORTED_POS, Items.CRAFTING_TABLE) == 1,
                "The stock chest should hold one crafting table, has " + countIn(helper, SORTED_POS, Items.CRAFTING_TABLE)));
    }

    /**
     * A cake takes three milk buckets, and leaves three empty buckets. One sorted chest is the only container: its seal admits only cake, so the
     * buckets are not admitted by it. The leftovers still go into the single chest, the last resort, rather than staying in the pouch.
     */
    public static void bucketRemaindersReturnToStorage(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        // Milk buckets do not stack, so each one takes its own slot
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.CAKE}, 1),
                new ItemStack(Items.MILK_BUCKET), new ItemStack(Items.MILK_BUCKET), new ItemStack(Items.MILK_BUCKET),
                new ItemStack(Items.SUGAR, 2), new ItemStack(Items.EGG, 1), new ItemStack(Items.WHEAT, 3));
        ItemStack cake = tablet(helper, Items.MILK_BUCKET, Items.MILK_BUCKET, Items.MILK_BUCKET,
                Items.SUGAR, Items.EGG, Items.SUGAR, Items.WHEAT, Items.WHEAT, Items.WHEAT);
        // The seal of the stock chest does not admit buckets, so they go to the supply chest, never into the sealed one
        StorageGameTests.chest(helper, CATCH_ALL_POS);
        craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH), link(helper, CATCH_ALL_POS, ContainerRole.SUPPLY)), cake);

        helper.succeedWhen(() -> {
            helper.assertTrue(countIn(helper, SORTED_POS, Items.CAKE) == 1, "The stock chest should hold the cake, has " + countIn(helper, SORTED_POS, Items.CAKE));
            helper.assertTrue(countIn(helper, CATCH_ALL_POS, Items.BUCKET) == 3,
                    "The three empty buckets should go into the supply chest, it has " + countIn(helper, CATCH_ALL_POS, Items.BUCKET));
            helper.assertTrue(countIn(helper, SORTED_POS, Items.BUCKET) == 0, "The sealed chest takes no bucket");
        });
    }

    // --- sharing and surplus ---

    /**
     * Two golems share a storage and both feed the same stock: 64 torches in the end, from 16 crafts, not more. Each craft takes one coal and
     * one stick, so the ingredients left show the crafts made.
     */
    public static void twoSharingGolemsNeverOvershoot(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.TORCH}, 64));
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COAL, 40), new ItemStack(Items.STICK, 40));
        List<ContainerLink> links = List.of(link(helper, SORTED_POS, ContainerRole.BOTH), link(helper, CATCH_ALL_POS, ContainerRole.BOTH));
        GolemEntity first = craftingGolem(helper, GOLEM_POS, links, torchTablet(helper));
        GolemEntity second = craftingGolem(helper, SECOND_GOLEM_POS, links, torchTablet(helper));
        UUID storage = UUID.randomUUID();
        SharedStorages.of(helper.getLevel()).create(storage, helper.getLevel().dimension(), links, first.getUUID());
        first.attachSharedStorage(storage, links);
        second.attachSharedStorage(storage, links);

        helper.runAfterDelay(LONG_WAIT_TICKS, () -> {
            helper.assertTrue(countIn(helper, SORTED_POS, Items.TORCH) == 64,
                    "Two golems should make exactly 64 torches, the chest has " + countIn(helper, SORTED_POS, Items.TORCH));
            helper.assertTrue(countIn(helper, CATCH_ALL_POS, Items.COAL) == 24,
                    "Exactly 16 coal should be used, the coal left is " + countIn(helper, CATCH_ALL_POS, Items.COAL));
            helper.succeed();
        });
    }

    /**
     * A chest with 13 ingots and a stock of 4 ingots and 1 block: one block takes 9 ingots, and the 4 left are the stock. Nothing more is made.
     */
    public static void surplusIngotBlockSettles(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.IRON_INGOT, Items.IRON_BLOCK}, 4, 1), new ItemStack(Items.IRON_INGOT, 13));
        craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH)), tablet(helper,
                Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT,
                Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT));

        helper.runAfterDelay(LONG_WAIT_TICKS, () -> {
            helper.assertTrue(countIn(helper, SORTED_POS, Items.IRON_BLOCK) == 1 && countIn(helper, SORTED_POS, Items.IRON_INGOT) == 4,
                    "The chest should settle at 1 block and 4 ingots, it has " + countIn(helper, SORTED_POS, Items.IRON_BLOCK) + " blocks and "
                            + countIn(helper, SORTED_POS, Items.IRON_INGOT) + " ingots");
            helper.succeed();
        });
    }

    /**
     * 12 ingots with the same stock: a block would need 9 ingots, which would take the ingots below their stock. No block is made, and the ingots
     * the golem gathered go back.
     */
    public static void surplusNeverTakesBelowStock(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.IRON_INGOT, Items.IRON_BLOCK}, 4, 1), new ItemStack(Items.IRON_INGOT, 12));
        craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH)), tablet(helper,
                Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT,
                Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT));

        helper.runAfterDelay(LONG_WAIT_TICKS, () -> {
            helper.assertTrue(countIn(helper, SORTED_POS, Items.IRON_BLOCK) == 0 && countIn(helper, SORTED_POS, Items.IRON_INGOT) == 12,
                    "Nothing should be taken below the stock: 12 ingots and no block, it has " + countIn(helper, SORTED_POS, Items.IRON_INGOT)
                            + " ingots and " + countIn(helper, SORTED_POS, Items.IRON_BLOCK) + " blocks");
            helper.succeed();
        });
    }

    /**
     * A stock target only counts in a sorted container with an allow list: a deny list keeps nothing, so no craft is made.
     */
    public static void denyListKeepsNothing(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        SealConfig deny = SealConfig.ItemsSettings.EMPTY
                .withItems(new ListFilterState(ItemContainerContents.fromItems(List.of(new ItemStack(Items.TORCH))), ListFilterMode.DENY, false))
                .withStock(0, 64);
        sortedChest(helper, SORTED_POS, deny, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH)), torchTablet(helper));

        helper.succeedWhen(() -> helper.assertTrue(golem.getStatus() == GolemStatus.NO_TARGET,
                "A deny list should report nothing kept in stock, got " + golem.getStatus()));
    }

    /**
     * A stock target on a catch-all container is only a label: the golem keeps nothing there, so it reports nothing kept in stock.
     */
    public static void supplyTargetIsIgnored(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        SealGameTests.seal(helper, CATCH_ALL_POS.east(), Direction.EAST, stock(new Item[]{Items.TORCH}, 64));
        StorageGameTests.chest(helper, SORTED_POS);
        GolemEntity golem = craftingGolem(helper, GOLEM_POS,
                List.of(link(helper, CATCH_ALL_POS, ContainerRole.SUPPLY), link(helper, SORTED_POS, ContainerRole.DEPOSIT)), torchTablet(helper));

        helper.succeedWhen(() -> helper.assertTrue(golem.getStatus() == GolemStatus.NO_TARGET,
                "A supply container keeps nothing in stock, got " + golem.getStatus()));
    }

    // --- stuck reasons ---

    public static void stuckNoRecipe(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.TORCH}, 64), new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH)), ItemStack.EMPTY);

        helper.succeedWhen(() -> helper.assertTrue(golem.getStatus() == GolemStatus.NO_RECIPE, "A blank tablet should report no recipe, got " + golem.getStatus()));
    }

    public static void stuckRecipeGone(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.TORCH}, 64), new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        ResourceKey<Recipe<?>> missing = ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc("no_such_recipe"));
        ItemStack tablet = writtenTablet(new TabletRecipe(torchTablet(helper).get(DataComponentRegistry.RECIPE_TABLET.get()).pattern(),
                Optional.of(missing), new ItemStack(Items.TORCH, 4)));
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH)), tablet);

        helper.succeedWhen(() -> helper.assertTrue(golem.getStatus() == GolemStatus.RECIPE_GONE, "A tablet with a gone recipe should report it, got " + golem.getStatus()));
    }

    public static void stuckNoTarget(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.BOTH)), torchTablet(helper));

        helper.succeedWhen(() -> helper.assertTrue(golem.getStatus() == GolemStatus.NO_TARGET, "No stock target should report it, got " + golem.getStatus()));
    }

    public static void stuckMissingIngredient(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.TORCH}, 64), new ItemStack(Items.STICK, 16));
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH)), torchTablet(helper));

        helper.succeedWhen(() -> helper.assertTrue(golem.getStatus() == GolemStatus.MISSING_INGREDIENT,
                "A missing coal should be reported, got " + golem.getStatus()));
    }

    /**
     * A golem short of an ingredient names it: the item its tablet's cell holds, here the coal of the torch recipe. It names what it crafts too.
     * Both are synced, so the GUI and the HUD on the client show them.
     */
    public static void stuckMissingIngredientNamesTheItem(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.TORCH}, 64), new ItemStack(Items.STICK, 16));
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH)), torchTablet(helper));

        helper.succeedWhen(() -> {
            helper.assertTrue(golem.getStatus() == GolemStatus.MISSING_INGREDIENT, "The golem should be short of an ingredient, got " + golem.getStatus());
            helper.assertTrue(golem.getMissing().is(Items.COAL), "The golem should name the coal it is short of, it names " + golem.getMissing());
            helper.assertTrue(golem.getTabletResult().is(Items.TORCH), "The golem should name what it crafts, it names " + golem.getTabletResult());
        });
    }

    /**
     * The tablet's result is synced with the tablet: the torch while the golem holds a torch tablet, nothing once the tablet is gone.
     */
    public static void tabletResultFollowsTheTablet(GameTestHelper helper) {
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(), torchTablet(helper));
        helper.assertTrue(golem.getTabletResult().is(Items.TORCH), "A torch tablet should sync the torch, it syncs " + golem.getTabletResult());
        golem.setTablet(ItemStack.EMPTY);
        helper.assertTrue(golem.getTabletResult().isEmpty(), "Without a tablet nothing should be synced, it syncs " + golem.getTabletResult());
        helper.succeed();
    }

    /**
     * The missing-ingredient description carries the item and the result as its arguments. Without an item it is the plain description.
     */
    public static void missingIngredientDescriptionNamesItems(GameTestHelper helper) {
        Component named = GolemStatus.MISSING_INGREDIENT.description(new ItemStack(Items.COAL), new ItemStack(Items.TORCH));
        helper.assertTrue(named.getContents() instanceof TranslatableContents contents && contents.getKey().endsWith(".named_for")
                        && contents.getArgs().length == 2,
                "A missing item with a result should use the named description with two arguments, it is " + named.getContents());
        Component bare = GolemStatus.MISSING_INGREDIENT.description(new ItemStack(Items.COAL), ItemStack.EMPTY);
        helper.assertTrue(bare.getContents() instanceof TranslatableContents bareContents && bareContents.getKey().endsWith(".named"),
                "A missing item without a result should use the named description, it is " + bare.getContents());
        Component plain = GolemStatus.MISSING_INGREDIENT.description(ItemStack.EMPTY, ItemStack.EMPTY);
        helper.assertTrue(plain.getContents() instanceof TranslatableContents plainContents && plainContents.getKey().endsWith(".description"),
                "Without an item the plain description should show, it is " + plain.getContents());
        helper.succeed();
    }

    public static void stuckNoRoom(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        // A full stock chest: every slot holds stone, which the sorted chest does not admit, so no torch fits
        ItemStack[] full = new ItemStack[27];
        Arrays.fill(full, new ItemStack(Items.STONE, 64));
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.TORCH}, 64), full);
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH), link(helper, CATCH_ALL_POS, ContainerRole.BOTH)),
                torchTablet(helper));

        helper.succeedWhen(() -> helper.assertTrue(golem.getStatus() == GolemStatus.NO_ROOM, "A full stock chest should report no room, got " + golem.getStatus()));
    }

    /**
     * A run that is crafting loses its stock container. The run ends, the status says the container is unreachable, and the ingredients in the
     * pouch go back to the storage: nothing is lost.
     */
    public static void containerBrokenMidRunConserves(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.TORCH}, 64));
        StorageGameTests.chest(helper, CATCH_ALL_POS);
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH), link(helper, CATCH_ALL_POS, ContainerRole.BOTH)),
                torchTablet(helper));
        fillPouch(golem, Items.COAL, 2);
        fillPouch(golem, Items.STICK, 2);
        golem.setCraftRun(new CraftRun(CraftStage.CRAFT, new CraftPurpose.Stock(helper.absolutePos(SORTED_POS)), TabletRecipe.withResult(new ItemStack(Items.TORCH, 4)), 2));
        helper.setBlock(SORTED_POS, Blocks.AIR);

        // The status is checked on the tick the run ends: later the leftovers walk back and the status may change again
        boolean[] reported = {false};
        helper.onEachTick(() -> {
            if (golem.getCraftRun() == null && golem.getStatus() == GolemStatus.CONTAINER_UNREACHABLE) {
                reported[0] = true;
            }
        });
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(reported[0], "The run should end and report the container unreachable, got " + golem.getStatus());
            helper.assertTrue(golem.getCraftRun() == null, "The run should end when its container is gone");
            helper.assertTrue(countIn(helper, CATCH_ALL_POS, Items.COAL) == 2 && countIn(helper, CATCH_ALL_POS, Items.STICK) == 2,
                    "The ingredients should go back to the storage: coal " + countIn(helper, CATCH_ALL_POS, Items.COAL) + ", sticks "
                            + countIn(helper, CATCH_ALL_POS, Items.STICK));
            helper.assertTrue(golem.getPouch().isEmpty(), "The pouch should be empty after the return");
            helper.succeed();
        });
    }

    // --- stock next to storage ---

    /**
     * A storage golem and a crafting golem on the same chests: the stock of 16 torches is kept, and the storage golem does not carry any of it out.
     */
    public static void storageGolemDoesNotCarryStockOut(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.TORCH}, 16), new ItemStack(Items.TORCH, 16));
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.DIRT, 4));
        StorageGameTests.spawnStorage(helper, SECOND_GOLEM_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.BOTH),
                link(helper, SORTED_POS, ContainerRole.BOTH)), 0);
        craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH)), torchTablet(helper));

        helper.runAfterDelay(800, () -> {
            helper.assertTrue(countIn(helper, SORTED_POS, Items.TORCH) == 16,
                    "The stock of 16 torches should stay in the chest, it has " + countIn(helper, SORTED_POS, Items.TORCH));
            helper.succeed();
        });
    }

    // --- state through save, pickup, death, swap and axiom removal ---

    /**
     * The run and its pouch come back the same after a save and load, in each stage of the run.
     */
    public static void saveLoadKeepsRunInEveryStage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (CraftStage stage : CraftStage.values()) {
            GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(), torchTablet(helper));
            fillPouch(golem, Items.COAL, 3);
            fillPouch(golem, Items.TORCH, 8);
            CraftRun run = new CraftRun(stage, new CraftPurpose.Stock(helper.absolutePos(SORTED_POS)), TabletRecipe.withResult(new ItemStack(Items.TORCH, 4)), 5);
            golem.setCraftRun(run);

            TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            golem.saveWithoutId(output);
            GolemEntity loaded = helper.spawn(EntityTypeRegistry.GOLEM.get(), SECOND_GOLEM_POS);
            loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult()));

            helper.assertTrue(run.equals(loaded.getCraftRun()), "The run in stage " + stage + " should load the same, saved " + run + ", got " + loaded.getCraftRun());
            helper.assertTrue(ItemStack.listMatches(golem.getPouch().stacks(), loaded.getPouch().stacks()), "The pouch should load the same in stage " + stage);
            helper.assertTrue(ItemStack.matches(golem.getTablet(), loaded.getTablet()), "The tablet should load the same in stage " + stage + ", saved " + golem.getTablet() + ", got " + loaded.getTablet());
            loaded.discard();
            golem.discard();
        }
        helper.succeed();
    }

    /**
     * A picked up golem's state goes into the golem item and comes back on placement, through the codec as well.
     */
    public static void pickupRestoreCarriesState(GameTestHelper helper) {
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(), torchTablet(helper));
        fillPouch(golem, Items.COAL, 3);
        CraftRun run = new CraftRun(CraftStage.GATHER, new CraftPurpose.Stock(helper.absolutePos(SORTED_POS)), TabletRecipe.withResult(new ItemStack(Items.TORCH, 4)), 2);
        golem.setCraftRun(run);

        GolemStorage storage = GolemStorage.capture(golem);
        DataResult<Tag> encoded = GolemStorage.CODEC.encodeStart(NbtOps.INSTANCE, storage);
        GolemStorage decoded = GolemStorage.CODEC.parse(NbtOps.INSTANCE, encoded.getOrThrow()).getOrThrow();
        GolemEntity placed = craftingGolem(helper, SECOND_GOLEM_POS, List.of(), ItemStack.EMPTY);
        decoded.restoreTo(placed);

        helper.assertTrue(ItemStack.matches(golem.getTablet(), placed.getTablet()), "The tablet should come back on placement, saved " + golem.getTablet() + ", got " + placed.getTablet());
        helper.assertTrue(ItemStack.listMatches(golem.getPouch().stacks(), placed.getPouch().stacks()), "The pouch should come back on placement");
        helper.assertTrue(run.equals(placed.getCraftRun()), "The run should come back on placement, got " + placed.getCraftRun());
        helper.succeed();
    }

    /**
     * Death drops the tablet and the pouch, and the run ends.
     */
    public static void deathDropsTabletAndPouch(GameTestHelper helper) {
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(), torchTablet(helper));
        fillPouch(golem, Items.COAL, 3);
        fillPouch(golem, Items.STICK, 2);
        golem.setCraftRun(new CraftRun(CraftStage.CRAFT, new CraftPurpose.Stock(helper.absolutePos(SORTED_POS)), TabletRecipe.withResult(new ItemStack(Items.TORCH, 4)), 2));
        AABB area = new AABB(helper.absolutePos(GOLEM_POS)).inflate(4);

        golem.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1000.0F);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(countDropped(helper, area, ItemRegistry.RECIPE_TABLET.get()) == 1, "Death should drop the tablet");
            helper.assertTrue(countDropped(helper, area, Items.COAL) == 3 && countDropped(helper, area, Items.STICK) == 2,
                    "Death should drop the pouch, coal " + countDropped(helper, area, Items.COAL) + ", sticks " + countDropped(helper, area, Items.STICK));
            helper.succeed();
        });
    }

    /**
     * Right-clicking with another tablet swaps it in at once. The pouch stays with the golem: the leftovers walk back to the storage before the
     * golem starts a new run, and the old tablet goes back to the player.
     */
    public static void tabletSwapKeepsPouchUntilWalkedBack(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, CATCH_ALL_POS);
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.BOTH)), torchTablet(helper));
        fillPouch(golem, Items.COAL, 2);
        golem.setCraftRun(new CraftRun(CraftStage.GATHER, new CraftPurpose.Stock(helper.absolutePos(SORTED_POS)), TabletRecipe.withResult(new ItemStack(Items.TORCH, 4)), 1));
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        golem.setOwnerUUID(player.getUUID());
        ItemStack newTablet = tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null);
        player.setItemInHand(InteractionHand.MAIN_HAND, newTablet);

        InteractionResult result = golem.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(result == InteractionResult.SUCCESS, "The swap should succeed, got " + result);
        helper.assertTrue(golem.getCraftRun() == null, "The run should end with the old tablet");
        helper.assertTrue(countPouch(golem, Items.COAL) == 2, "The pouch should keep its coal until the golem walks it back");
        helper.assertTrue(player.getInventory().countItem(ItemRegistry.RECIPE_TABLET.get()) == 1, "The old tablet should go back to the player");
        helper.assertTrue(RecipeTabletItem.recipeOf(golem.getTablet()).pattern().stream().anyMatch(stack -> stack.is(Items.OAK_PLANKS)),
                "The golem should hold the new tablet");
        // The golem walks on for the rest of the test: the player must leave the level, or the golem's arm swings reach its fake connection.
        player.discard();
        helper.succeedWhen(() -> helper.assertTrue(countIn(helper, CATCH_ALL_POS, Items.COAL) == 2 && golem.getPouch().isEmpty(),
                "The leftover coal should walk back to the storage, the chest has " + countIn(helper, CATCH_ALL_POS, Items.COAL)));
    }

    /**
     * A swap is accepted without any storage: the pouch stays with the golem, the golem takes the new tablet, and the player gets the old one.
     */
    public static void tabletSwapAcceptedWithoutStorage(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(), torchTablet(helper));
        fillPouch(golem, Items.COAL, 2);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        golem.setOwnerUUID(player.getUUID());
        ItemStack newTablet = tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null);
        player.setItemInHand(InteractionHand.MAIN_HAND, newTablet);

        InteractionResult result = golem.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(result == InteractionResult.SUCCESS, "The swap should be accepted without storage, got " + result);
        helper.assertTrue(countPouch(golem, Items.COAL) == 2, "The pouch should stay with the golem");
        helper.assertTrue(RecipeTabletItem.recipeOf(golem.getTablet()).pattern().stream().anyMatch(stack -> stack.is(Items.OAK_PLANKS)),
                "The golem should hold the new tablet");
        helper.assertTrue(player.getInventory().countItem(ItemRegistry.RECIPE_TABLET.get()) == 1, "The old tablet should go back to the player");
        player.discard();
        helper.succeed();
    }

    /**
     * Removing the axiom ends the run. The pouch is dropped at the golem, since nothing walks it back any more: the two coal are on the ground, and
     * none is lost. The tablet stays on the golem, where the menu lets the player take it.
     */
    public static void axiomRemovalEndsRunDropsThePouch(GameTestHelper helper) {
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(), torchTablet(helper));
        fillPouch(golem, Items.COAL, 2);
        golem.setCraftRun(new CraftRun(CraftStage.CRAFT, new CraftPurpose.Stock(helper.absolutePos(SORTED_POS)), TabletRecipe.withResult(new ItemStack(Items.TORCH, 4)), 3));

        ItemStack axiom = golem.takeJob();
        helper.assertTrue(!axiom.isEmpty(), "Removing the axiom should return it");
        helper.assertTrue(golem.getCraftRun() == null, "The run should end without its job");
        helper.assertTrue(countPouch(golem, Items.COAL) == 0, "The pouch should be dropped, it holds " + countPouch(golem, Items.COAL) + " coal");
        int onGround = 0;
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(golem.blockPosition()).inflate(3))) {
            if (entity.getItem().is(Items.COAL)) {
                onGround += entity.getItem().getCount();
            }
        }
        helper.assertTrue(onGround == 2, "The two coal should be on the ground by the golem, found " + onGround);
        helper.assertTrue(golem.getTablet().is(ItemRegistry.RECIPE_TABLET.get()), "The tablet should stay on the golem");
        helper.succeed();
    }

    /**
     * A shared member's claim is kept while its run is open, and released when the run ends or the golem leaves the storage.
     */
    public static void claimsFollowTheRunAndTheMembership(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        List<ContainerLink> links = List.of(link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity first = craftingGolem(helper, GOLEM_POS, links, torchTablet(helper));
        GolemEntity second = craftingGolem(helper, SECOND_GOLEM_POS, links, torchTablet(helper));
        UUID storage = UUID.randomUUID();
        SharedStorages.of(helper.getLevel()).create(storage, helper.getLevel().dimension(), links, first.getUUID());
        first.attachSharedStorage(storage, links);
        second.attachSharedStorage(storage, links);

        first.setCraftRun(new CraftRun(CraftStage.GATHER, new CraftPurpose.Stock(helper.absolutePos(SORTED_POS)), TabletRecipe.withResult(new ItemStack(Items.TORCH, 4)), 2));
        helper.assertTrue(SharedStorages.of(helper.getLevel()).claims(storage).containsKey(first.getUUID()), "The open run should hold a claim");
        first.endCraftRun();
        helper.assertTrue(!SharedStorages.of(helper.getLevel()).claims(storage).containsKey(first.getUUID()), "The ended run should release its claim");
        first.setCraftRun(new CraftRun(CraftStage.GATHER, new CraftPurpose.Stock(helper.absolutePos(SORTED_POS)), TabletRecipe.withResult(new ItemStack(Items.TORCH, 4)), 2));
        first.leaveSharedStorage();
        helper.assertTrue(!SharedStorages.of(helper.getLevel()).claims(storage).containsKey(first.getUUID()), "Leaving the storage should release the claim");
        helper.succeed();
    }

    // --- old data and bounds ---

    /**
     * Saved golem items from before the tablet, the pouch and the run decode with empty ones, and a saved run with a crafts count beyond the
     * bound does not decode.
     */
    public static void oldGolemStorageDecodes(GameTestHelper helper) {
        ItemStack hand = new ItemStack(Items.WHEAT, 3);
        GolemStorage original = new GolemStorage(hand, ItemStack.EMPTY, List.of(), ItemStack.EMPTY, new CraftPouch(), Optional.empty());
        Tag encoded = GolemStorage.CODEC.encodeStart(NbtOps.INSTANCE, original).getOrThrow();
        CompoundTag old = ((CompoundTag) encoded).copy();
        old.remove("tablet");
        old.remove("pouch");
        old.remove("run");

        GolemStorage decoded = GolemStorage.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
        helper.assertTrue(ItemStack.matches(decoded.hand(), hand), "The hand should decode from an old golem item");
        helper.assertTrue(decoded.tablet().isEmpty() && decoded.pouch().isEmpty() && decoded.run().isEmpty(), "The new fields should default to empty");

        CompoundTag badRun = ((CompoundTag) encoded).copy();
        CompoundTag run = new CompoundTag();
        run.put("stage", GolemStorage.CODEC.encodeStart(NbtOps.INSTANCE, original).getOrThrow());
        badRun.put("run", run);
        helper.assertTrue(GolemStorage.CODEC.parse(NbtOps.INSTANCE, badRun).result().isEmpty(), "A broken run should not decode");
        helper.succeed();
    }

    /**
     * A shared storage saved before claims existed decodes without claims.
     */
    public static void oldSharedStorageDecodesWithoutClaims(GameTestHelper helper) {
        SharedStorages data = new SharedStorages();
        UUID storage = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        data.create(storage, helper.getLevel().dimension(), List.of(), member);
        ListTag encoded = (ListTag) SharedStorages.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        for (Tag entry : encoded) {
            ((CompoundTag) entry).remove("claims");
        }

        SharedStorages decoded = SharedStorages.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        helper.assertTrue(decoded.claims(storage).isEmpty(), "A storage saved without claims should have none");
        helper.assertTrue(decoded.members(storage).contains(member), "The member should still be listed");
        helper.succeed();
    }

    /**
     * A saved stock list of any length and value decodes into eighteen entries, each between zero and the stock limit.
     */
    public static void stockListIsBoundedOnDecode(GameTestHelper helper) {
        SealConfig.ItemsSettings config = stock(new Item[]{Items.TORCH}, 64);
        CompoundTag tag = (CompoundTag) SealConfig.ItemsSettings.CODEC.encodeStart(NbtOps.INSTANCE, config).getOrThrow();
        ListTag stocks = new ListTag();
        stocks.add(IntTag.valueOf(-5));
        stocks.add(IntTag.valueOf(999_999));
        for (int index = 0; index < 40; index++) {
            stocks.add(IntTag.valueOf(7));
        }
        tag.put("stock", stocks);

        SealConfig.ItemsSettings decoded = SealConfig.ItemsSettings.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        helper.assertTrue(decoded.stock().size() == SealConfig.MAX_ENTRIES, "The stock list should be bounded, has " + decoded.stock().size());
        helper.assertTrue(decoded.stockAt(0) == 0, "A negative amount should clamp to zero");
        helper.assertTrue(decoded.stockAt(1) == SealConfig.MAX_STOCK, "A huge amount should clamp to the stock limit");
        helper.succeed();
    }

    /**
     * An entry that takes another item loses its stock target; an entry that gets the same item keeps it; clearing one entry leaves the others.
     */
    public static void stockFollowsItsEntry(GameTestHelper helper) {
        SealConfig.ItemsSettings config = stock(new Item[]{Items.IRON_INGOT, Items.IRON_BLOCK}, 4, 1);
        var level = helper.getLevel();

        SealConfig.ItemsSettings retyped = (SealConfig.ItemsSettings) SealEdits.apply(config, new SealAction(SealAction.Kind.SET_ITEM, 0, 0, new ItemStack(Items.GOLD_INGOT), Optional.empty()), level).orElseThrow();
        helper.assertTrue(retyped.stockAt(0) == 0 && retyped.stockAt(1) == 1, "Retyping an entry should clear only its target");

        SealConfig.ItemsSettings same = (SealConfig.ItemsSettings) SealEdits.apply(config, new SealAction(SealAction.Kind.SET_ITEM, 0, 0, new ItemStack(Items.IRON_INGOT), Optional.empty()), level).orElseThrow();
        helper.assertTrue(same.stockAt(0) == 4, "Setting the same item should keep the target");

        SealConfig.ItemsSettings cleared = (SealConfig.ItemsSettings) SealEdits.apply(config, new SealAction(SealAction.Kind.SET_ITEM, 1, 0, ItemStack.EMPTY, Optional.empty()), level).orElseThrow();
        helper.assertTrue(cleared.stockAt(1) == 0 && cleared.stockAt(0) == 4, "Clearing an entry should clear only its target");
        helper.succeed();
    }

    /**
     * The pouch keeps nine slots and merges equal stacks: 80 coal fit in two stacks of 40, and nothing is lost on insert.
     */
    public static void pouchMergesAndHoldsNineStacks(GameTestHelper helper) {
        CraftPouch pouch = new CraftPouch();
        pouch.insert(new ItemStack(Items.COAL, 40));
        pouch.insert(new ItemStack(Items.COAL, 40));
        helper.assertTrue(pouch.count(stack -> stack.is(Items.COAL)) == 80, "The pouch should hold 80 coal, has " + pouch.count(stack -> stack.is(Items.COAL)));
        helper.assertTrue(pouch.stacks().size() == CraftPouch.SIZE, "The pouch should always have nine slots");
        helper.succeed();
    }

    // --- stock targets that a single batch cannot hold ---

    static ItemStack cakeTablet(GameTestHelper helper) {
        return tablet(helper, Items.MILK_BUCKET, Items.MILK_BUCKET, Items.MILK_BUCKET, Items.SUGAR, Items.EGG, Items.SUGAR, Items.WHEAT, Items.WHEAT,
                Items.WHEAT);
    }

    /**
     * Four cakes from a stock target of four. A batch of four needs twelve milk buckets, which cannot fit the nine slots of the pouch. The golem
     * must plan smaller batches and still keeps four cakes in stock.
     */
    public static void cakeStockOfFourFinishes(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.CAKE}, 4));
        List<ItemStack> ingredients = new ArrayList<>();
        for (int index = 0; index < 12; index++) {
            ingredients.add(new ItemStack(Items.MILK_BUCKET));
        }
        ingredients.add(new ItemStack(Items.SUGAR, 8));
        ingredients.add(new ItemStack(Items.EGG, 4));
        ingredients.add(new ItemStack(Items.WHEAT, 12));
        StorageGameTests.chest(helper, CATCH_ALL_POS, ingredients.toArray(ItemStack[]::new));
        craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH), link(helper, CATCH_ALL_POS, ContainerRole.BOTH)),
                cakeTablet(helper));

        helper.succeedWhen(() -> helper.assertTrue(countIn(helper, SORTED_POS, Items.CAKE) == 4,
                "The stock chest should keep 4 cakes, has " + countIn(helper, SORTED_POS, Items.CAKE)));
    }

    /**
     * 64 iron blocks from 576 ingots. A batch of eight blocks is planned in the pouch, and the blocks are delivered batch by batch.
     */
    public static void ironBlockStockOfSixtyFourFinishes(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.IRON_BLOCK}, 64));
        ItemStack[] ingots = new ItemStack[9];
        Arrays.fill(ingots, new ItemStack(Items.IRON_INGOT, 64));
        StorageGameTests.chest(helper, CATCH_ALL_POS, ingots);
        craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH), link(helper, CATCH_ALL_POS, ContainerRole.BOTH)),
                tablet(helper, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT,
                        Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT));

        helper.succeedWhen(() -> helper.assertTrue(countIn(helper, SORTED_POS, Items.IRON_BLOCK) == 64,
                "The stock chest should keep 64 iron blocks, has " + countIn(helper, SORTED_POS, Items.IRON_BLOCK)));
    }

    // --- walking and reservations ---

    /**
     * Sticks but no coal: a torch cannot be made, so nothing is worth fetching. The golem's pouch stays empty on every tick, the sticks stay in
     * the chest, and the golem keeps reporting the missing ingredient.
     */
    public static void noWalkingWithoutCoal(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.TORCH}, 64));
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.STICK, 16));
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH), link(helper, CATCH_ALL_POS, ContainerRole.BOTH)),
                torchTablet(helper));
        helper.onEachTick(() -> {
            if (!golem.getPouch().isEmpty()) {
                helper.fail("Without coal the golem should fetch nothing, its pouch holds " + golem.getPouch().stacks());
            }
        });

        helper.runAfterDelay(400, () -> {
            helper.assertTrue(golem.getStatus() == GolemStatus.MISSING_INGREDIENT, "A missing coal should stay reported, got " + golem.getStatus());
            helper.assertTrue(countIn(helper, CATCH_ALL_POS, Items.STICK) == 16, "The sticks should stay in the chest, has " + countIn(helper, CATCH_ALL_POS, Items.STICK));
            helper.succeed();
        });
    }

    /**
     * A crafting golem sits at the stock chest while it crafts. A second golem that joins the shared storage then still starts its own run: the
     * chest is not reserved for the whole craft.
     */
    public static void craftingGolemAtChestDoesNotBlockSecond(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.TORCH}, 64));
        StorageGameTests.chest(helper, CATCH_ALL_POS, new ItemStack(Items.COAL, 40), new ItemStack(Items.STICK, 40));
        List<ContainerLink> links = List.of(link(helper, SORTED_POS, ContainerRole.BOTH), link(helper, CATCH_ALL_POS, ContainerRole.BOTH));
        GolemEntity first = craftingGolem(helper, GOLEM_POS, links, torchTablet(helper));
        UUID storage = UUID.randomUUID();
        SharedStorages.of(helper.getLevel()).create(storage, helper.getLevel().dimension(), links, first.getUUID());
        first.attachSharedStorage(storage, links);

        // The second golem joins once the first one sits at the chest crafting
        GolemEntity[] second = {null};
        helper.onEachTick(() -> {
            if (second[0] == null && first.getCraftRun() != null && first.getCraftRun().stage() == CraftStage.CRAFT) {
                second[0] = craftingGolem(helper, SECOND_GOLEM_POS, links, torchTablet(helper));
                second[0].attachSharedStorage(storage, links);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(second[0] != null, "The first golem should reach its craft stage at the chest");
            helper.assertTrue(second[0].getCraftRun() != null,
                    "A second golem should start a run while the first crafts at the chest, its status is " + second[0].getStatus());
        });
    }

    // --- the pick of one craft ---

    /**
     * Two cells: the first takes a planks or a stick, the second only a planks. The pool holds one planks and one stick. A greedy pick gives the
     * planks to the first cell and leaves the second empty-handed, so the pick has to backtrack and give the stick to the first cell.
     */
    public static void pickBacktracksOverlappingCells(GameTestHelper helper) {
        List<ItemStack> pool = new ArrayList<>(List.of(new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.STICK)));
        Predicate<ItemStack> either = stack -> stack.is(Items.OAK_PLANKS) || stack.is(Items.STICK);
        Predicate<ItemStack> planks = stack -> stack.is(Items.OAK_PLANKS);
        List<Optional<Predicate<ItemStack>>> cells = List.of(Optional.of(either), Optional.of(planks));
        CraftPlanner.Crafting crafting = picks -> picks.get(0).is(Items.STICK) && picks.get(1).is(Items.OAK_PLANKS)
                ? Optional.of(List.of(new ItemStack(Items.ARROW)))
                : Optional.empty();

        Optional<CraftPlanner.Craft> craft = CraftPlanner.pick(pool, cells, crafting);
        helper.assertTrue(craft.isPresent(), "The stick should go to the first cell and the planks to the second, the pick found nothing");
        helper.assertTrue(pool.stream().allMatch(ItemStack::isEmpty), "Both picked items should leave the pool, it still holds " + pool);
        helper.succeed();
    }

    /**
     * A pool that a craft has taken no items from stays as it was: a pick that finds no set of picks changes nothing, so a blocked craft can wait.
     */
    public static void pickFailureLeavesPoolUnchanged(GameTestHelper helper) {
        List<ItemStack> pool = new ArrayList<>(List.of(new ItemStack(Items.STICK, 2)));
        Predicate<ItemStack> stick = stack -> stack.is(Items.STICK);
        CraftPlanner.Crafting never = picks -> Optional.empty();

        helper.assertTrue(CraftPlanner.pick(pool, List.of(Optional.of(stick)), never).isEmpty(), "A rejected craft should not be picked");
        helper.assertTrue(pool.get(0).getCount() == 2, "A rejected craft should leave the pool as it was, it holds " + pool.get(0).getCount());
        helper.succeed();
    }

    /**
     * Picks whose craft makes a different count than the run's result are no craft. The pool keeps its items and the pick reports nothing, so the
     * golem waits as missing an ingredient and the tablet's recipe still resolves. The real craft check is used, with the torch recipe: coal and a
     * stick make four torches, and the same picks against a result of eight torches must not pass.
     */
    public static void countMismatchPickIsMissingNotGone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CraftingRecipe torch = (CraftingRecipe) level.getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath("minecraft", "torch"))).orElseThrow().value();
        List<Optional<Predicate<ItemStack>>> cells = List.of(Optional.of(stack -> stack.is(Items.COAL)), Optional.empty(), Optional.empty(),
                Optional.of(stack -> stack.is(Items.STICK)), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());

        List<ItemStack> fourTorches = new ArrayList<>(List.of(new ItemStack(Items.COAL), new ItemStack(Items.STICK)));
        helper.assertTrue(CraftPlanner.pick(fourTorches, cells, CraftPlanning.crafting(level, torch, new ItemStack(Items.TORCH, 4))).isPresent(),
                "Coal and a stick should make the four torches of the recipe");

        List<ItemStack> eightTorches = new ArrayList<>(List.of(new ItemStack(Items.COAL), new ItemStack(Items.STICK)));
        helper.assertTrue(CraftPlanner.pick(eightTorches, cells, CraftPlanning.crafting(level, torch, new ItemStack(Items.TORCH, 8))).isEmpty(),
                "Picks that make four torches should not pass for a result of eight");
        helper.assertTrue(eightTorches.size() == 2 && eightTorches.stream().allMatch(stack -> stack.getCount() == 1),
                "A rejected pick should leave the pool as it was, it holds " + eightTorches);
        helper.succeed();
    }

    /**
     * A special recipe takes a cell's item with its components only: a plain leather helmet fills the cell, a named one does not. The recipe is
     * the first special crafting recipe the game has, found in the recipe manager, so it is one the crafting grid really resolves.
     */
    public static void specialRecipeCellMatchesComponents(GameTestHelper helper) {
        CraftingRecipe special = helper.getLevel().getServer().getRecipeManager().getRecipes().stream()
                .map(holder -> holder.value())
                .filter(recipe -> recipe instanceof CraftingRecipe crafting && crafting.isSpecial())
                .map(recipe -> (CraftingRecipe) recipe)
                .findFirst().orElseThrow(() -> new IllegalStateException("The game should have a special crafting recipe"));
        ItemStack plain = new ItemStack(Items.LEATHER_HELMET);
        ItemStack named = new ItemStack(Items.LEATHER_HELMET);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Named"));

        List<ItemStack> pattern = new ArrayList<>(List.of(plain));
        for (int cell = 1; cell < 9; cell++) {
            pattern.add(ItemStack.EMPTY);
        }
        List<Optional<Predicate<ItemStack>>> cells = TabletRecipes.cellPredicates(special, pattern);
        helper.assertTrue(cells.get(0).isPresent(), "A filled cell should have a predicate");
        Predicate<ItemStack> cell = cells.get(0).get();
        helper.assertTrue(cell.test(plain), "A plain helmet should fill the cell of a plain helmet");
        helper.assertTrue(!cell.test(named), "A named helmet should not fill the cell of a plain helmet");
        helper.assertTrue(cells.get(1).isEmpty(), "An empty cell should have no predicate");
        helper.succeed();
    }

    /**
     * The run's own results are no ingredients: the pool of a craft leaves them out, whether they are in the pouch or not.
     */
    public static void poolLeavesOutTheRunsResults(GameTestHelper helper) {
        ItemStack arrows = new ItemStack(Items.ARROW);
        List<ItemStack> pool = CraftPlanner.pool(List.of(new ItemStack(Items.ARROW, 4), new ItemStack(Items.STICK, 2)), arrows);
        helper.assertTrue(pool.size() == 1 && pool.get(0).is(Items.STICK) && pool.get(0).getCount() == 2,
                "Only the sticks should be in the pool, it holds " + pool);
        helper.succeed();
    }

    /**
     * Taking the tablet out with the golem tab's slot: the tablet goes to the cursor, the golem holds none, the run ends, and the pouch stays with
     * the golem, the same as a swap by right-click.
     */
    public static void tabletSlotTakesTheTabletOutAndEndsTheRun(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(), torchTablet(helper));
        fillPouch(golem, Items.COAL, 2);
        golem.setCraftRun(new CraftRun(CraftStage.GATHER, new CraftPurpose.Stock(helper.absolutePos(SORTED_POS)), TabletRecipe.withResult(new ItemStack(Items.TORCH, 4)), 1));
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        golem.setOwnerUUID(player.getUUID());
        player.setPos(golem.getX(), golem.getY(), golem.getZ());
        GolemMenu menu = new GolemMenu(0, player.getInventory(), golem.getId());

        menu.clicked(menu.slots.indexOf(menu.tabletSlot()), 0, ContainerInput.PICKUP, player);
        helper.assertTrue(RecipeTabletItem.isWritten(menu.getCarried()), "The tablet should be on the cursor, it is " + menu.getCarried());
        helper.assertTrue(golem.getTablet().isEmpty(), "The golem should hold no tablet");
        helper.assertTrue(golem.getCraftRun() == null, "Taking the tablet out should end the run");
        helper.assertTrue(countPouch(golem, Items.COAL) == 2, "The pouch should stay with the golem");
        player.discard();
        helper.succeed();
    }

    /**
     * Putting a tablet in over the golem's tablet: the old tablet goes to the cursor and the new one is the golem's. The two tablets are both kept.
     */
    public static void tabletSlotPutInReplacesWithoutDuplicating(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(), torchTablet(helper));
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        golem.setOwnerUUID(player.getUUID());
        player.setPos(golem.getX(), golem.getY(), golem.getZ());
        GolemMenu menu = new GolemMenu(0, player.getInventory(), golem.getId());
        ItemStack newTablet = tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null);
        menu.setCarried(newTablet);

        menu.clicked(menu.slots.indexOf(menu.tabletSlot()), 0, ContainerInput.PICKUP, player);
        helper.assertTrue(RecipeTabletItem.recipeOf(golem.getTablet()).pattern().stream().anyMatch(stack -> stack.is(Items.OAK_PLANKS)),
                "The golem should hold the new tablet");
        helper.assertTrue(RecipeTabletItem.recipeOf(menu.getCarried()).pattern().stream().anyMatch(stack -> stack.is(Items.COAL)),
                "The cursor should hold the old tablet, it holds " + menu.getCarried());
        helper.assertTrue(menu.getCarried().getCount() == 1, "Exactly one old tablet should be on the cursor");
        player.discard();
        helper.succeed();
    }

    /**
     * Without the crafting axiom the tablet is still there to take out: the golem tab's slot is shown, the job tab's is not, and the tablet comes
     * out on the cursor.
     */
    public static void tabletRetrievableWithoutCraftingAxiom(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(), torchTablet(helper));
        golem.takeJob();
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        golem.setOwnerUUID(player.getUUID());
        player.setPos(golem.getX(), golem.getY(), golem.getZ());
        GolemMenu menu = new GolemMenu(0, player.getInventory(), golem.getId());

        helper.assertTrue(!menu.jobTabletSlot().isActive(), "The job tab's tablet slot should not show without the crafting axiom");
        helper.assertTrue(menu.tabletSlot().isActive(), "The golem tab's tablet slot should show without an axiom");
        menu.clicked(menu.slots.indexOf(menu.tabletSlot()), 0, ContainerInput.PICKUP, player);
        helper.assertTrue(RecipeTabletItem.isWritten(menu.getCarried()), "The tablet should come out on the cursor, it is " + menu.getCarried());
        helper.assertTrue(golem.getTablet().isEmpty(), "The golem should hold no tablet");
        player.discard();
        helper.succeed();
    }

    // --- unloaded and gone containers ---

    /**
     * The decision for a run's stock container. A container in an unloaded chunk pauses the run, since it may still be there. An unlinked one, a
     * broken one or one that is no longer sorted ends it. A sorted one that is there keeps the run going. A gametest cannot unload a chunk, so
     * the pause is checked on the decision itself.
     */
    public static void stockStateDistinguishesPausedFromGone(GameTestHelper helper) {
        helper.assertTrue(CraftPlanning.classify(true, true, true) == CraftPlanning.TargetState.PRESENT, "A sorted loaded container should keep the run");
        helper.assertTrue(CraftPlanning.classify(true, false, true) == CraftPlanning.TargetState.PAUSED, "An unloaded container should pause the run");
        helper.assertTrue(CraftPlanning.classify(true, false, false) == CraftPlanning.TargetState.PAUSED, "An unloaded container should pause the run even unseen");
        helper.assertTrue(CraftPlanning.classify(true, true, false) == CraftPlanning.TargetState.GONE, "A broken or unsorted container should end the run");
        helper.assertTrue(CraftPlanning.classify(false, true, true) == CraftPlanning.TargetState.GONE, "An unlinked container should end the run");
        helper.assertTrue(CraftPlanning.classify(false, false, false) == CraftPlanning.TargetState.GONE, "An unlinked container should end the run unloaded");
        helper.succeed();
    }

    // --- delivery and the container gone ---

    /**
     * A finished batch whose stock container is gone: the run ends and the golem reports the container unreachable, it does not end silently.
     */
    public static void deliverWithoutContainerReportsUnreachable(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        sortedChest(helper, SORTED_POS, stock(new Item[]{Items.TORCH}, 64));
        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(link(helper, SORTED_POS, ContainerRole.BOTH)), torchTablet(helper));
        fillPouch(golem, Items.TORCH, 4);
        golem.setCraftRun(new CraftRun(CraftStage.DELIVER, new CraftPurpose.Stock(helper.absolutePos(SORTED_POS)), TabletRecipe.withResult(new ItemStack(Items.TORCH, 4)), 0));
        helper.setBlock(SORTED_POS, Blocks.AIR);

        helper.succeedWhen(() -> {
            helper.assertTrue(golem.getCraftRun() == null, "The run should end when its container is gone");
            helper.assertTrue(golem.getStatus() == GolemStatus.CONTAINER_UNREACHABLE,
                    "The golem should report the container unreachable, got " + golem.getStatus());
        });
    }

    /**
     * A PRINCIPIA-4 run, read with a blank pattern, takes the pattern of the golem's own tablet when that tablet still makes the run's result. A
     * run whose result the golem's tablet does not make ends, and so does a run of a golem with no written tablet.
     */
    public static void legacyRunTakesItsPatternFromTheGolem(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        CraftRun legacy = CraftRun.CODEC.parse(NbtOps.INSTANCE, CodecGameTests.parseNbt(
                "{crafts:2,purpose:[I;1,2,3],result:{count:4,id:\"minecraft:torch\"},stage:0}")).getOrThrow();
        helper.assertTrue(legacy.tablet().orElseThrow().isBlankPattern(), "A PRINCIPIA-4 run reads with a blank pattern, it is " + legacy.tablet());

        GolemEntity golem = craftingGolem(helper, GOLEM_POS, List.of(), torchTablet(helper));
        golem.setCraftRun(legacy);
        PrincipiaMagicaRegistries.GOLEM_JOB.get(CraftingJob.KEY).orElseThrow().value().setupProblem(helper.getLevel(), golem);
        CraftRun repaired = golem.getCraftRun();
        helper.assertTrue(repaired != null && !repaired.tablet().orElseThrow().isBlankPattern() && repaired.tablet().orElseThrow().recipe().isPresent(),
                "The legacy run should take the golem's pattern, it is " + repaired);
        helper.assertTrue(repaired != null && repaired.result().is(Items.TORCH) && repaired.crafts() == 2,
                "The legacy run keeps its result and crafts, it is " + repaired);

        GolemEntity blank = craftingGolem(helper, SECOND_GOLEM_POS, List.of(), new ItemStack(ItemRegistry.RECIPE_TABLET.get()));
        blank.setCraftRun(legacy);
        PrincipiaMagicaRegistries.GOLEM_JOB.get(CraftingJob.KEY).orElseThrow().value().setupProblem(helper.getLevel(), blank);
        helper.assertTrue(blank.getCraftRun() == null, "A legacy run of a golem without a written tablet should end");
        helper.succeed();
    }

}
