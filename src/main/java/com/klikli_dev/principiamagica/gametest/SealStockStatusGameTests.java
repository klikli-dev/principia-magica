// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageJob;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.GroupKind;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealMenu;
import com.klikli_dev.principiamagica.content.seal.SealStockStatus;
import com.klikli_dev.principiamagica.content.seal.SealTarget;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.UUID;

/**
 * Gametest of whether a seal can keep items in stock where it is: only on a container a crafting golem deposits into.
 */
public class SealStockStatusGameTests {
    private static final BlockPos CHEST_POS = new BlockPos(2, 2, 0);
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos SORTER_POS = new BlockPos(0, 2, 2);
    private static final BlockPos SEAL_POS = new BlockPos(3, 2, 0);

    public static void statusFollowsTheCraftingGolems(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StorageGameTests.buildFloor(helper);
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[0]));
        BlockPos chest = helper.absolutePos(CHEST_POS);
        assertStatus(helper, chest, SealStockStatus.NO_CRAFTER, "Nobody has linked the chest");

        GolemEntity sorter = CraftingGameTests.craftingGolem(helper, SORTER_POS, List.of(), ItemStack.EMPTY);
        sorter.installJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(StorageJob.KEY).orElseThrow(), null, null);
        sorter.updateWorkplace(workplace -> workplace.withLinks(List.of(link(helper, ContainerRole.CATCH_ALL))).markInitialized());
        assertStatus(helper, chest, SealStockStatus.NO_CRAFTER, "A storage golem keeps no stock");

        GolemEntity crafter = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(link(helper, ContainerRole.SUPPLY)), ItemStack.EMPTY);
        assertStatus(helper, chest, SealStockStatus.SUPPLY_ONLY, "Crafting golems only take from it");

        ServerPlayer player = MockPlayers.serverPlayer(helper);
        SealBlockEntity seal = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class);
        SealMenu menu = new SealMenu(0, player.getInventory(), new SealTarget.Placed(helper.absolutePos(SEAL_POS)), seal.config(), seal);
        helper.assertTrue(menu.stockStatus() == SealStockStatus.SUPPLY_ONLY, "The menu opens with the status, got " + menu.stockStatus());
        for (ContainerRole role : new ContainerRole[]{ContainerRole.BOTH, ContainerRole.DEPOSIT}) {
            crafter.updateWorkplace(workplace -> workplace.withLinks(List.of(link(helper, role))));
            assertStatus(helper, chest, SealStockStatus.READY, "A crafting golem deposits with " + role);
        }
        for (int tick = 0; tick < 20; tick++) {
            menu.broadcastChanges();
        }
        helper.assertTrue(menu.stockStatus() == SealStockStatus.READY, "The open menu follows within a second, got " + menu.stockStatus());

        SealMenu held = new SealMenu(0, player.getInventory(), new SealTarget.Held(Inventory.SLOT_OFFHAND),
                SealConfig.ItemsSettings.EMPTY, null);
        helper.assertTrue(held.stockStatus() == SealStockStatus.NOT_PLACED, "A seal in the hand is not placed, got " + held.stockStatus());

        // A group keeps the links of golems that are not loaded
        crafter.markPickedUp();
        crafter.discard();
        assertStatus(helper, chest, SealStockStatus.NO_CRAFTER, "The golem is gone");
        UUID group = UUID.randomUUID();
        SharedStorages data = SharedStorages.of(level);
        data.create(group, level.dimension(), List.of(link(helper, ContainerRole.BOTH)), UUID.randomUUID());
        data.setKind(group, GroupKind.CRAFTING);
        assertStatus(helper, chest, SealStockStatus.READY, "A group of crafting golems has linked it");
        data.setLinks(group, List.of());
        helper.succeed();
    }

    private static ContainerLink link(GameTestHelper helper, ContainerRole role) {
        return CraftingGameTests.link(helper, CHEST_POS, role);
    }

    private static void assertStatus(GameTestHelper helper, BlockPos chest, SealStockStatus expected, String why) {
        SealStockStatus status = SealStockStatus.of(helper.getLevel(), chest);
        helper.assertTrue(status == expected, why + ": expected " + expected + ", got " + status);
    }
}
