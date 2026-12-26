// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.pathing.PathingShapes;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathComputationType;

import java.util.Set;
import java.util.TreeSet;

/**
 * Checks the pathing of the mod's blocks against vanilla mobs. A block whose collision is taller than a mob can step onto must not be
 * pathable on land, otherwise vanilla pathing treats it as open ground.
 */
public class PathingGameTests {

    /**
     * Every state of every mod block whose collision is taller than a step must be unpathable on land. The check covers all registered
     * blocks and all their states, so new blocks are caught without a test of their own.
     */
    public static void tallModBlocksAreNotPathable(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        Set<String> blocks = new TreeSet<>();
        int states = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(PrincipiaMagica.MODID)) {
                continue;
            }

            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (PathingShapes.isTallerThanStep(state, helper.getLevel(), pos, PathingShapes.STEP_HEIGHT)
                        && state.isPathfindable(PathComputationType.LAND)) {
                    blocks.add(BuiltInRegistries.BLOCK.getKey(block).getPath());
                    states++;
                }
            }
        }

        helper.assertTrue(blocks.isEmpty(), "Mod blocks taller than a step that mobs can path over, " + states + " states in " + blocks.size()
                + " blocks: " + blocks);
        helper.succeed();
    }

    /**
     * A vanilla zombie walks to the far side of a lotus vase. The vase stands on the straight line between them. The path may go around
     * it or jump onto its rim, the way mobs jump onto a chest, but it must never stand in the vase's cell.
     */
    public static void vanillaMobPathsAroundLotusVase(GameTestHelper helper) {
        for (int x = 0; x <= 12; x++) {
            for (int z = 0; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }

        helper.setBlock(new BlockPos(6, 2, 4), BlockRegistry.LOTUS_VASE.get());
        Mob zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(2, 2, 4));
        BlockPos vase = helper.absolutePos(new BlockPos(6, 2, 4));
        BlockPos goal = helper.absolutePos(new BlockPos(10, 2, 4));
        helper.runAfterDelay(20, () -> {
            Path path = zombie.getNavigation().createPath(goal, 0);
            boolean reaches = path != null && path.canReach();
            boolean standsInVase = false;
            for (int n = 0; path != null && n < path.getNodeCount(); n++) {
                Node node = path.getNode(n);
                standsInVase |= node.x == vase.getX() && node.y == vase.getY() && node.z == vase.getZ();
            }

            helper.assertTrue(reaches && !standsInVase, "A zombie should reach the far side without standing in the lotus vase, reaches " + reaches
                    + ", stands in the vase " + standsInVase);
            helper.succeed();
        });
    }
}
