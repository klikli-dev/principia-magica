// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.Config;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public final class GolemWipeProtectionGameTests {

    private static final BlockPos ORIGIN = new BlockPos(2, 2, 2);
    private static final BlockPos POS_A = new BlockPos(1, 2, 1);
    private static final BlockPos POS_B = new BlockPos(2, 2, 1);
    private static final BlockPos POS_C = new BlockPos(3, 2, 1);

    private GolemWipeProtectionGameTests() {
    }

    public static void broadKillSparesGolems(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = spawnGolem(helper, POS_A);
        float maxHealth = golem.getMaxHealth();

        Pig pig1 = helper.spawn(EntityType.PIG, POS_B);
        runCommand(level, helper.absolutePos(ORIGIN), "kill @e[type=!player,distance=..4]");
        helper.assertTrue(!pig1.isAlive() || pig1.isRemoved(), "Broad /kill @e[type=!player] should kill non-golem entities");
        helper.assertTrue(golem.isAlive() && !golem.isRemoved(), "Broad /kill @e[type=!player] must spare golems");
        helper.assertTrue(golem.getHealth() == maxHealth, "Golem should retain full health after spared broad kill");

        Pig pig2 = helper.spawn(EntityType.PIG, POS_B);
        runCommand(level, helper.absolutePos(ORIGIN), "kill @e[distance=..4]");
        helper.assertTrue(!pig2.isAlive() || pig2.isRemoved(), "Broad /kill @e should kill non-golem entities");
        helper.assertTrue(golem.isAlive() && !golem.isRemoved(), "Broad /kill @e must spare golems");
        helper.assertTrue(golem.getHealth() == maxHealth, "Golem should retain full health after spared /kill @e");

        helper.succeed();
    }

    public static void executeAsBroadKillSparesGolems(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = spawnGolem(helper, POS_A);
        float maxHealth = golem.getMaxHealth();

        Pig pig1 = helper.spawn(EntityType.PIG, POS_B);
        runCommand(level, helper.absolutePos(ORIGIN), "execute as @e[type=!player,distance=..4] run kill @s");
        helper.assertTrue(!pig1.isAlive() || pig1.isRemoved(), "execute as broad kill @s should kill non-golem entities");
        helper.assertTrue(golem.isAlive() && !golem.isRemoved(), "execute as broad kill @s must spare golems");
        helper.assertTrue(golem.getHealth() == maxHealth, "Golem should retain full health after spared execute-as kill @s");

        Pig pig2 = helper.spawn(EntityType.PIG, POS_B);
        runCommand(level, helper.absolutePos(ORIGIN), "execute as @e[type=!player,distance=..4] run kill");
        helper.assertTrue(!pig2.isAlive() || pig2.isRemoved(), "execute as broad bare kill should kill non-golem entities");
        helper.assertTrue(golem.isAlive() && !golem.isRemoved(), "execute as broad bare kill must spare golems");
        helper.assertTrue(golem.getHealth() == maxHealth, "Golem should retain full health after spared execute-as bare kill");

        helper.succeed();
    }

    public static void targetedTypeKillRemovesGolem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem1 = spawnGolem(helper, POS_A);
        runCommand(level, helper.absolutePos(ORIGIN), "kill @e[type=principiamagica:golem,distance=..4]");
        helper.assertTrue(!golem1.isAlive() || golem1.isRemoved(), "Targeted /kill @e[type=principiamagica:golem] should kill the golem");

        GolemEntity golem2 = spawnGolem(helper, POS_B);
        runCommand(level, helper.absolutePos(ORIGIN), "execute as @e[type=principiamagica:golem,distance=..4] run kill @s");
        helper.assertTrue(!golem2.isAlive() || golem2.isRemoved(), "Targeted execute as golem run kill @s should kill the golem");

        helper.succeed();
    }

    public static void targetedUuidAndSingleKillRemovesGolem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GolemEntity golemA = spawnGolem(helper, POS_A);
        GolemEntity golemB = spawnGolem(helper, POS_B);

        runCommand(level, helper.absolutePos(ORIGIN), "kill " + golemA.getStringUUID());
        helper.assertTrue(!golemA.isAlive() || golemA.isRemoved(), "Targeted UUID /kill should kill golem A");
        helper.assertTrue(golemB.isAlive() && !golemB.isRemoved(), "Targeted UUID /kill must spare golem B");

        runCommandAt(level, golemB.position(), "kill @e[limit=1,sort=nearest,distance=..4]");
        helper.assertTrue(!golemB.isAlive() || golemB.isRemoved(), "Single-target /kill @e[limit=1,sort=nearest] should kill golem B");

        helper.succeed();
    }

    public static void targetedNameAndTagKillRemovesGolem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GolemEntity golemA = spawnGolem(helper, POS_A);
        golemA.setCustomName(Component.literal("CullMe"));

        GolemEntity golemB = spawnGolem(helper, POS_B);
        golemB.addTag("bad_golem");

        GolemEntity golemC = spawnGolem(helper, POS_C);

        runCommand(level, helper.absolutePos(ORIGIN), "kill @e[name=\"CullMe\",distance=..4]");
        helper.assertTrue(!golemA.isAlive() || golemA.isRemoved(), "Targeted name /kill should kill golem A");
        helper.assertTrue(golemB.isAlive() && !golemB.isRemoved(), "Targeted name /kill must spare golem B");
        helper.assertTrue(golemC.isAlive() && !golemC.isRemoved(), "Targeted name /kill must spare golem C");

        runCommand(level, helper.absolutePos(ORIGIN), "kill @e[tag=bad_golem,distance=..4]");
        helper.assertTrue(!golemB.isAlive() || golemB.isRemoved(), "Targeted tag /kill should kill golem B");
        helper.assertTrue(golemC.isAlive() && !golemC.isRemoved(), "Targeted tag /kill must spare golem C");

        helper.succeed();
    }

    public static void directKillApiBlockedWhileNormalDamageKills(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = spawnGolem(helper, POS_A);
        float maxHealth = golem.getMaxHealth();

        golem.kill(level);
        helper.assertTrue(golem.isAlive() && !golem.isRemoved(), "Direct golem.kill(level) must be blocked while protection is enabled");
        helper.assertTrue(golem.getHealth() == maxHealth, "Golem should remain at full health after blocked golem.kill(level)");

        golem.hurtServer(level, level.damageSources().generic(), Float.MAX_VALUE);
        helper.assertTrue(!golem.isAlive() || golem.isRemoved(), "Normal generic damage must still kill the golem");

        helper.succeed();
    }

    public static void configDisabledAllowsBroadKill(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = spawnGolem(helper, POS_A);

        try {
            Config.PROTECT_GOLEMS_FROM_WIPES.set(false);
            runCommand(level, helper.absolutePos(ORIGIN), "kill @e[type=!player,distance=..4]");
        } finally {
            Config.PROTECT_GOLEMS_FROM_WIPES.set(true);
        }

        helper.assertTrue(!golem.isAlive() || golem.isRemoved(), "Broad /kill should kill golems when golems.protectGolemsFromWipes is false");
        helper.succeed();
    }

    public static void implementsOwnableEntity(GameTestHelper helper) {
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), POS_A);
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        helper.assertTrue(golem instanceof OwnableEntity, "GolemEntity must implement OwnableEntity");

        OwnableEntity ownable = golem;
        helper.assertTrue(ownable.getOwnerReference() == null, "Unowned golem should have null owner reference");

        ServerPlayer owner = MockPlayers.serverPlayer(helper);
        golem.setOwnerUUID(owner.getUUID());

        EntityReference<LivingEntity> ref = ownable.getOwnerReference();
        helper.assertTrue(ref != null, "Owned golem should return non-null owner reference");
        helper.assertTrue(owner.getUUID().equals(ref.getUUID()), "Owner reference UUID should match owner player UUID");
        helper.assertTrue(ownable.getOwner() == owner, "OwnableEntity.getOwner() should resolve the owner ServerPlayer");

        helper.succeed();
    }

    private static GolemEntity spawnGolem(GameTestHelper helper, BlockPos pos) {
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), pos);
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        golem.setOwnerUUID(UUID.randomUUID());
        return golem;
    }

    private static void runCommand(ServerLevel level, BlockPos origin, String command) {
        runCommandAt(level, Vec3.atCenterOf(origin), command);
    }

    private static void runCommandAt(ServerLevel level, Vec3 pos, String command) {
        CommandSourceStack source = level.getServer().createCommandSourceStack()
                .withLevel(level)
                .withPosition(pos)
                .withSuppressedOutput();
        level.getServer().getCommands().performPrefixedCommand(source, command);
    }
}
