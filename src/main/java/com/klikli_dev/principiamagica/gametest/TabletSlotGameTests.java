// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletMenu;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.menu.GolemMenu;
import com.klikli_dev.principiamagica.content.golem.menu.GolemMenuTab;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Checks that no click on a tablet slot duplicates or loses a Recipe Tablet. Every path is one click, or a few, on the golem's tablet slots or on
 * the locked slot of the Recipe Tablet screen. The tablets the player can reach stay constant: the inventory, the cursor, the tablets dropped
 * next to the player, and the golem's tablet. A golem's run ends when its tablet is taken out or replaced, and only then.
 * <p>
 * Each path starts from a fresh player and golem, so one path cannot leave state for the next. The paths are run in one test, and every failing
 * path is reported together.
 */
public class TabletSlotGameTests {

    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final int PLAYER_HOTBAR_1 = 1;

    /**
     * A golem path: the tablet the golem starts with, what the test sets up, and the clicks.
     */
    private record GolemPath(String name, Function<GameTestHelper, ItemStack> golemTablet, Consumer<GolemFixture> arrange, Consumer<GolemFixture> act) {
    }

    /**
     * A locked-slot path: what the test sets up, and the clicks. The tablet in the screen's slot is an oak tablet.
     */
    private record LockedPath(String name, Consumer<LockedFixture> arrange, Consumer<LockedFixture> act) {
    }

    /**
     * The state of a golem path: the player, the golem and its menu.
     */
    private record GolemFixture(GameTestHelper helper, ServerPlayer player, GolemEntity golem, GolemMenu menu) {

        int tabletId() {
            return this.menu.slots.indexOf(this.menu.tabletSlot());
        }

        int inventoryId(int index) {
            return TabletSlotGameTests.inventoryId(this.menu, this.player, index);
        }

        void click(int slot, int button, ContainerInput input) {
            this.menu.clicked(slot, button, input, this.player);
        }

        void tab(GolemMenuTab tab) {
            this.menu.clickMenuButton(this.player, tab.ordinal());
        }
    }

    /**
     * The state of a locked-slot path: the player and the Recipe Tablet screen, whose tablet is in the player's inventory slot 0.
     */
    private record LockedFixture(GameTestHelper helper, ServerPlayer player, RecipeTabletMenu menu) {

        int lockedId() {
            return this.inventoryId(0);
        }

        int inventoryId(int index) {
            return TabletSlotGameTests.inventoryId(this.menu, this.player, index);
        }

        void click(int slot, int button, ContainerInput input) {
            this.menu.clicked(slot, button, input, this.player);
        }
    }

    /**
     * The menu slot of the player's inventory slot, found by its container and index.
     */
    private static int inventoryId(AbstractContainerMenu menu, ServerPlayer player, int index) {
        Inventory inventory = player.getInventory();
        for (int id = 0; id < menu.slots.size(); id++) {
            Slot slot = menu.slots.get(id);
            if (slot.container == inventory && slot.getContainerSlot() == index) {
                return id;
            }
        }
        throw new IllegalStateException("The menu has no slot for inventory index " + index);
    }

    /**
     * @return the number of Recipe Tablets stacked in the stack
     */
    private static int tablets(ItemStack stack) {
        return stack.is(ItemRegistry.RECIPE_TABLET.get()) ? stack.getCount() : 0;
    }

    /**
     * Every Recipe Tablet the player can reach: the inventory, the cursor, the tablets dropped next to the player, and the golem's tablet if there
     * is a golem. The area is the player's, so the drops of one path do not reach another.
     */
    private static int reachable(ServerPlayer player, AbstractContainerMenu menu, GolemEntity golem) {
        int total = 0;
        Inventory inventory = player.getInventory();
        for (int index = 0; index < inventory.getContainerSize(); index++) {
            total += tablets(inventory.getItem(index));
        }
        total += tablets(menu.getCarried());
        if (golem != null) {
            total += tablets(golem.getTablet());
        }
        for (ItemEntity entity : dropsNear(player)) {
            total += tablets(entity.getItem());
        }
        return total;
    }

    private static List<ItemEntity> dropsNear(ServerPlayer player) {
        return player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(6));
    }

    private static void clearDropsNear(ServerPlayer player) {
        for (ItemEntity entity : dropsNear(player)) {
            entity.discard();
        }
    }

    private static ItemStack oak(GameTestHelper helper) {
        return CraftingGameTests.tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null);
    }

    private static ItemStack torch(GameTestHelper helper) {
        return CraftingGameTests.torchTablet(helper);
    }

    private static ItemStack oakStack(GameTestHelper helper, int count) {
        return oak(helper).copyWithCount(count);
    }

    private static List<GolemPath> golemPaths() {
        List<GolemPath> paths = new ArrayList<>();
        Function<GameTestHelper, ItemStack> none = helper -> ItemStack.EMPTY;
        Function<GameTestHelper, ItemStack> torch = TabletSlotGameTests::torch;
        Function<GameTestHelper, ItemStack> oak = TabletSlotGameTests::oak;
        Consumer<GolemFixture> nothing = fixture -> {
        };

        paths.add(new GolemPath("take out, left click", torch, nothing, f -> f.click(f.tabletId(), 0, ContainerInput.PICKUP)));
        paths.add(new GolemPath("take out, right click", torch, nothing, f -> f.click(f.tabletId(), 1, ContainerInput.PICKUP)));
        paths.add(new GolemPath("place one of sixteen into the empty slot", none,
                f -> f.menu.setCarried(oakStack(f.helper, 16)),
                f -> f.click(f.tabletId(), 0, ContainerInput.PICKUP)));
        paths.add(new GolemPath("swap the cursor's tablet for the golem's", torch,
                f -> f.menu.setCarried(oakStack(f.helper, 1)),
                f -> f.click(f.tabletId(), 0, ContainerInput.PICKUP)));
        paths.add(new GolemPath("shift-click out of the crafting job tab's slot", torch, nothing,
                f -> f.click(f.tabletId(), 0, ContainerInput.QUICK_MOVE)));
        paths.add(new GolemPath("click the tablet slot while the golem tab is open", torch,
                f -> f.tab(GolemMenuTab.GOLEM),
                f -> {
                    f.click(f.tabletId(), 0, ContainerInput.PICKUP);
                    f.click(f.tabletId(), 0, ContainerInput.QUICK_MOVE);
                }));
        paths.add(new GolemPath("shift-click in from the inventory while the golem tab is open", none,
                f -> {
                    f.player.getInventory().setItem(0, oak(f.helper));
                    f.tab(GolemMenuTab.GOLEM);
                },
                f -> f.click(f.inventoryId(0), 0, ContainerInput.QUICK_MOVE)));
        paths.add(new GolemPath("shift-click in from the inventory", none,
                f -> f.player.getInventory().setItem(0, oak(f.helper)),
                f -> f.click(f.inventoryId(0), 0, ContainerInput.QUICK_MOVE)));
        paths.add(new GolemPath("swap with an empty hotbar slot", torch, nothing,
                f -> f.click(f.tabletId(), PLAYER_HOTBAR_1, ContainerInput.SWAP)));
        paths.add(new GolemPath("swap with a hotbar tablet", torch,
                f -> f.player.getInventory().setItem(2, oak(f.helper)),
                f -> f.click(f.tabletId(), 2, ContainerInput.SWAP)));
        paths.add(new GolemPath("swap with a hotbar stack of three", torch,
                f -> f.player.getInventory().setItem(3, oakStack(f.helper, 3)),
                f -> f.click(f.tabletId(), 3, ContainerInput.SWAP)));
        paths.add(new GolemPath("swap with an unrelated hotbar item", torch,
                f -> f.player.getInventory().setItem(4, new ItemStack(Items.COBBLESTONE)),
                f -> f.click(f.tabletId(), 4, ContainerInput.SWAP)));
        paths.add(new GolemPath("swap with a tablet in the offhand", torch,
                f -> f.player.getInventory().setItem(40, oak(f.helper)),
                f -> f.click(f.tabletId(), 40, ContainerInput.SWAP)));
        paths.add(new GolemPath("swap with an empty offhand", torch, nothing,
                f -> f.click(f.tabletId(), 40, ContainerInput.SWAP)));
        paths.add(new GolemPath("throw one", torch, nothing,
                f -> f.click(f.tabletId(), 0, ContainerInput.THROW)));
        paths.add(new GolemPath("throw the stack with ctrl", torch, nothing,
                f -> f.click(f.tabletId(), 1, ContainerInput.THROW)));
        paths.add(new GolemPath("drag sixteen across the empty slot", none,
                f -> f.menu.setCarried(oakStack(f.helper, 16)),
                f -> {
                    f.click(-999, 0, ContainerInput.QUICK_CRAFT);
                    f.click(f.tabletId(), 1, ContainerInput.QUICK_CRAFT);
                    f.click(-999, 2, ContainerInput.QUICK_CRAFT);
                }));
        paths.add(new GolemPath("double-click collects the golem's matching tablet", oak,
                f -> {
                    f.menu.setCarried(oakStack(f.helper, 1));
                    f.player.getInventory().setItem(0, oak(f.helper));
                },
                f -> f.click(f.tabletId(), 0, ContainerInput.PICKUP_ALL)));
        paths.add(new GolemPath("double-click elsewhere collects the golem's matching tablet", oak,
                f -> f.menu.setCarried(oakStack(f.helper, 1)),
                f -> f.click(f.inventoryId(5), 0, ContainerInput.PICKUP_ALL)));
        paths.add(new GolemPath("clone in survival", torch,
                f -> f.player.setGameMode(GameType.SURVIVAL),
                f -> f.click(f.tabletId(), 2, ContainerInput.CLONE)));
        paths.add(new GolemPath("shift-click out with a full inventory", torch,
                f -> {
                    for (int index = 0; index < f.player.getInventory().getContainerSize(); index++) {
                        f.player.getInventory().setItem(index, new ItemStack(Items.COBBLESTONE));
                    }
                },
                f -> f.click(f.tabletId(), 0, ContainerInput.QUICK_MOVE)));
        paths.add(new GolemPath("shift-click in while the golem holds one", torch,
                f -> f.player.getInventory().setItem(0, oak(f.helper)),
                f -> f.click(f.inventoryId(0), 0, ContainerInput.QUICK_MOVE)));
        return paths;
    }

    private static List<LockedPath> lockedPaths() {
        List<LockedPath> paths = new ArrayList<>();
        Consumer<LockedFixture> nothing = fixture -> {
        };

        paths.add(new LockedPath("pick up the locked tablet", nothing, f -> f.click(f.lockedId(), 0, ContainerInput.PICKUP)));
        paths.add(new LockedPath("shift-click the locked tablet", nothing, f -> f.click(f.lockedId(), 0, ContainerInput.QUICK_MOVE)));
        paths.add(new LockedPath("swap the locked tablet with an empty hotbar slot", nothing,
                f -> f.click(f.lockedId(), PLAYER_HOTBAR_1, ContainerInput.SWAP)));
        paths.add(new LockedPath("swap another slot with the locked tablet's slot",
                f -> f.player.getInventory().setItem(1, new ItemStack(Items.COBBLESTONE)),
                f -> f.click(f.inventoryId(1), 0, ContainerInput.SWAP)));
        paths.add(new LockedPath("throw one of the locked tablet", nothing,
                f -> f.click(f.lockedId(), 0, ContainerInput.THROW)));
        paths.add(new LockedPath("throw the locked tablet's stack with ctrl", nothing,
                f -> f.click(f.lockedId(), 1, ContainerInput.THROW)));
        paths.add(new LockedPath("drag across the locked tablet",
                f -> f.menu.setCarried(oakStack(f.helper, 4)),
                f -> {
                    f.click(-999, 0, ContainerInput.QUICK_CRAFT);
                    f.click(f.lockedId(), 1, ContainerInput.QUICK_CRAFT);
                    f.click(-999, 2, ContainerInput.QUICK_CRAFT);
                }));
        paths.add(new LockedPath("double-click elsewhere collects the locked tablet",
                f -> f.menu.setCarried(oakStack(f.helper, 1)),
                f -> f.click(f.inventoryId(5), 0, ContainerInput.PICKUP_ALL)));
        paths.add(new LockedPath("clone the locked tablet in survival",
                f -> f.player.setGameMode(GameType.SURVIVAL),
                f -> f.click(f.lockedId(), 2, ContainerInput.CLONE)));
        return paths;
    }

    /**
     * Runs every golem path. The tablets the player can reach stay constant, and the golem's run ends exactly when its tablet is taken out or
     * replaced.
     */
    public static void golemTabletSlotConservesTablets(GameTestHelper helper) {
        List<String> failures = new ArrayList<>();
        for (GolemPath path : golemPaths()) {
            ServerPlayer player = MockPlayers.serverPlayer(helper);
            GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), path.golemTablet().apply(helper));
            golem.setOwnerUUID(player.getUUID());
            player.setPos(golem.getX(), golem.getY(), golem.getZ());
            golem.setCraftRun(new CraftRun(CraftStage.GATHER, new CraftPurpose.Stock(helper.absolutePos(BlockPos.ZERO)), TabletRecipe.withResult(new ItemStack(Items.TORCH, 4)), 1));
            GolemMenu menu = new GolemMenu(0, player.getInventory(), golem.getId());
            GolemFixture fixture = new GolemFixture(helper, player, golem, menu);
            fixture.tab(GolemMenuTab.JOB);
            clearDropsNear(player);

            path.arrange().accept(fixture);
            int before = reachable(player, menu, golem);
            ItemStack tabletBefore = golem.getTablet();
            path.act().accept(fixture);
            int after = reachable(player, menu, golem);

            boolean changed = !ItemStack.isSameItemSameComponents(tabletBefore, golem.getTablet());
            if (before < 1) {
                failures.add(path.name() + ": the set-up has no tablet to count");
            } else if (before != after) {
                failures.add(path.name() + ": " + before + " tablets before, " + after + " after (cursor " + menu.getCarried().getCount()
                        + ", golem " + golem.getTablet().getCount() + ")");
            }
            if (changed == (golem.getCraftRun() != null)) {
                failures.add(path.name() + ": the golem's run should " + (changed ? "end" : "continue") + " when its tablet "
                        + (changed ? "changes" : "stays"));
            }

            clearDropsNear(player);
            player.discard();
            golem.discard();
        }
        helper.assertTrue(failures.isEmpty(), "Golem tablet slot paths that lose or duplicate a tablet, or end the run wrongly:\n" + String.join("\n", failures));
        helper.succeed();
    }

    /**
     * Runs every locked-slot path. The tablets the player can reach stay constant, whatever the click does to the locked tablet.
     */
    public static void lockedTabletSlotConservesTablets(GameTestHelper helper) {
        List<String> failures = new ArrayList<>();
        for (LockedPath path : lockedPaths()) {
            ServerPlayer player = MockPlayers.serverPlayer(helper);
            player.getInventory().setItem(0, torch(helper));
            RecipeTabletMenu menu = new RecipeTabletMenu(0, player.getInventory(), 0);
            BlockPos at = helper.absolutePos(GOLEM_POS);
            player.setPos(at.getX(), at.getY(), at.getZ());
            LockedFixture fixture = new LockedFixture(helper, player, menu);
            clearDropsNear(player);

            path.arrange().accept(fixture);
            int before = reachable(player, menu, null);
            path.act().accept(fixture);
            int after = reachable(player, menu, null);

            if (before < 1) {
                failures.add(path.name() + ": the set-up has no tablet to count");
            } else if (before != after) {
                failures.add(path.name() + ": " + before + " tablets before, " + after + " after");
            }

            clearDropsNear(player);
            player.discard();
        }
        helper.assertTrue(failures.isEmpty(), "Locked tablet slot paths that lose or duplicate a tablet:\n" + String.join("\n", failures));
        helper.succeed();
    }
}
