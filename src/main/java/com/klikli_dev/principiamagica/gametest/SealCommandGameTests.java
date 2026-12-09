// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.archaeology.seal.Attunement;
import com.klikli_dev.principiamagica.content.archaeology.seal.CylinderSealData;
import com.klikli_dev.principiamagica.content.archaeology.seal.CylinderSealItem;
import com.klikli_dev.principiamagica.content.archaeology.seal.SealCommands;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.item.ItemStack;

/**
 * The seal debug command: the give. The command's logic is called directly, see {@link SealCommands}.
 */
public class SealCommandGameTests {

    /**
     * A given seal is attuned to the attunement it was given, and holds the charges it was given, and it is in the inventory.
     */
    public static void giveSealIsAttunedWithItsCharges(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        ItemStack given = SealCommands.giveSeal(player, Attunement.LIGHT, 2);
        CylinderSealData data = CylinderSealItem.data(given).orElseThrow();
        helper.assertTrue(data.attunement() == Attunement.LIGHT, "The seal should be attuned to light, got " + data.attunement());
        helper.assertTrue(data.charges() == 2, "The seal should hold two charges, got " + data.charges());
        boolean inInventory = false;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            inInventory |= player.getInventory().getItem(slot).is(ItemRegistry.CYLINDER_SEAL.get());
        }
        helper.assertTrue(inInventory, "The seal should be in the inventory");
        helper.succeed();
    }

    /**
     * The command runs through the server's dispatcher: the attunement and the charges are read, and the seal goes to the runner.
     */
    public static void commandGivesSealThroughTheTree(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        CommandSourceStack source = player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER);
        helper.getLevel().getServer().getCommands().performPrefixedCommand(source, "principiamagica seal give sap 2");
        ItemStack seal = null;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(ItemRegistry.CYLINDER_SEAL.get())) {
                seal = player.getInventory().getItem(slot);
            }
        }
        helper.assertTrue(seal != null, "The seal give command should give a seal to the runner");
        CylinderSealData data = CylinderSealItem.data(seal).orElseThrow();
        helper.assertTrue(data.attunement() == Attunement.SAP && data.charges() == 2,
                "The command should attune the seal to sap with two charges, got " + data);
        helper.succeed();
    }

    /**
     * A seal given with all its charges holds the maximum.
     */
    public static void giveSealDefaultsToAllCharges(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        CylinderSealData full = CylinderSealItem.data(SealCommands.giveSeal(player, Attunement.SILT, CylinderSealData.MAX_CHARGES)).orElseThrow();
        helper.assertTrue(full.charges() == CylinderSealData.MAX_CHARGES, "A seal with all its charges holds the maximum, got " + full.charges());
        helper.succeed();
    }

    /**
     * A seal crumbles after its last charge, so the command starts at one charge: zero charges is refused, and no seal is given.
     */
    public static void commandRefusesZeroCharges(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        CommandSourceStack source = player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER);
        helper.getLevel().getServer().getCommands().performPrefixedCommand(source, "principiamagica seal give sap 0");
        helper.assertTrue(countSeals(player) == 0, "The seal give command should refuse zero charges, but gave " + countSeals(player) + " seals");
        helper.succeed();
    }

    private static int countSeals(ServerPlayer player) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(ItemRegistry.CYLINDER_SEAL.get())) {
                count++;
            }
        }
        return count;
    }
}
