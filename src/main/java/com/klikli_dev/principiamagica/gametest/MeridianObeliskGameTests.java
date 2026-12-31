// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.meridian.block.MeridianObeliskBlock;
import com.klikli_dev.principiamagica.content.meridian.block.MeridianObeliskBlock.Form;
import com.klikli_dev.principiamagica.content.meridian.optics.MeridianBalance;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticAim;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalNetwork;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalTrace;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Gametests of the stackable Meridian obelisks: form transitions, breaking splits, stack extension with the item,
 * complete/paired Ma'at balance rules and beam occlusion of the non-full-cube forms.
 */
public class MeridianObeliskGameTests {

    private static final BlockPos DAIS = new BlockPos(6, 2, 6);
    private static final OpticAim EAST_LEVEL = new OpticAim(4, 3, false);

    public static void formsTransitionAtOneTwoThreeAndFiveHigh(GameTestHelper helper) {
        BlockPos base = new BlockPos(2, 2, 2);
        MeridianObeliskBlock block = BlockRegistry.ALABASTER_OBELISK.get();

        helper.setBlock(base, block);
        assertForm(helper, base, block, Form.BLOCK, "1-high");

        helper.setBlock(base.above(), block);
        assertForm(helper, base, block, Form.BLOCK, "2-high bottom");
        assertForm(helper, base.above(), block, Form.BLOCK, "2-high top");

        helper.setBlock(base.above(2), block);
        assertForm(helper, base, block, Form.BASE, "3-high base");
        assertForm(helper, base.above(), block, Form.SHAFT, "3-high middle");
        assertForm(helper, base.above(2), block, Form.CAP, "3-high top");

        helper.setBlock(base.above(3), block);
        helper.setBlock(base.above(4), block);
        assertForm(helper, base, block, Form.BASE, "5-high base");
        assertForm(helper, base.above(), block, Form.SHAFT, "5-high 2");
        assertForm(helper, base.above(2), block, Form.SHAFT, "5-high 3");
        assertForm(helper, base.above(3), block, Form.SHAFT, "5-high 4");
        assertForm(helper, base.above(4), block, Form.CAP, "5-high top");
        helper.succeed();
    }

    public static void breakingMiddleSplitsRuns(GameTestHelper helper) {
        BlockPos base = new BlockPos(2, 2, 2);
        MeridianObeliskBlock block = BlockRegistry.ALABASTER_OBELISK.get();
        buildStack(helper, base, block, 5);
        ServerLevel level = helper.getLevel();

        helper.assertTrue(level.destroyBlock(helper.absolutePos(base.above(2)), false), "The middle block should break");
        assertForm(helper, base, block, Form.BLOCK, "split lower base");
        assertForm(helper, base.above(), block, Form.BLOCK, "split lower top");
        assertForm(helper, base.above(3), block, Form.BLOCK, "split upper base");
        assertForm(helper, base.above(4), block, Form.BLOCK, "split upper top");

        helper.setBlock(base.above(2), block);
        assertForm(helper, base, block, Form.BASE, "rejoined base");
        assertForm(helper, base.above(), block, Form.SHAFT, "rejoined 2");
        assertForm(helper, base.above(2), block, Form.SHAFT, "rejoined 3");
        assertForm(helper, base.above(3), block, Form.SHAFT, "rejoined 4");
        assertForm(helper, base.above(4), block, Form.CAP, "rejoined top");
        helper.succeed();
    }

    public static void stackExtendsWithSameItem(GameTestHelper helper) {
        BlockPos base = new BlockPos(2, 2, 2);
        MeridianObeliskBlock block = BlockRegistry.ALABASTER_OBELISK.get();
        buildStack(helper, base, block, 2);

        ServerPlayer player = MockPlayers.serverPlayer(helper, GameType.SURVIVAL);
        player.getAbilities().instabuild = false;
        ItemStack stack = new ItemStack(ItemRegistry.ALABASTER_OBELISK.get(), 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ServerLevel level = helper.getLevel();

        BlockPos absoluteBase = helper.absolutePos(base);
        BlockHitResult hitSide = new BlockHitResult(Vec3.atCenterOf(absoluteBase), Direction.NORTH, absoluteBase, false);
        InteractionResult result = stack.useOn(new UseOnContext(level, player, InteractionHand.MAIN_HAND, stack, hitSide));
        helper.assertTrue(result.consumesAction(), "Using the obelisk item on a stack should extend it, got " + result);
        helper.assertTrue(stack.getCount() == 3, "One obelisk item should be consumed, left " + stack.getCount());
        assertForm(helper, base, block, Form.BASE, "extended 3 base");
        assertForm(helper, base.above(), block, Form.SHAFT, "extended 3 middle");
        assertForm(helper, base.above(2), block, Form.CAP, "extended 3 top");

        BlockHitResult hitMiddle = new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(base.above())), Direction.NORTH,
                helper.absolutePos(base.above()), false);
        result = stack.useOn(new UseOnContext(level, player, InteractionHand.MAIN_HAND, stack, hitMiddle));
        helper.assertTrue(result.consumesAction(), "Using the item on the middle of the stack should extend the top, got " + result);
        helper.assertTrue(stack.getCount() == 2, "One more obelisk item should be consumed, left " + stack.getCount());
        assertForm(helper, base, block, Form.BASE, "extended 4 base");
        assertForm(helper, base.above(), block, Form.SHAFT, "extended 4 2");
        assertForm(helper, base.above(2), block, Form.SHAFT, "extended 4 3");
        assertForm(helper, base.above(3), block, Form.CAP, "extended 4 top");
        helper.succeed();
    }

    public static void incompleteStacksAreNeutral(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos dais = helper.absolutePos(DAIS);
        MeridianObeliskBlock alabaster = BlockRegistry.ALABASTER_OBELISK.get();
        MeridianObeliskBlock brass = BlockRegistry.BRASS_OBELISK.get();

        buildStack(helper, new BlockPos(4, 2, 4), alabaster, 1);
        buildStack(helper, new BlockPos(8, 2, 8), alabaster, 2);
        buildStack(helper, new BlockPos(4, 2, 8), brass, 2);

        MeridianBalance incomplete = MeridianBalance.evaluate(level, dais, OpticalNetwork.EMPTY, 0);
        helper.assertTrue(incomplete.mirroredObeliskPairs() == 0 && incomplete.unmatchedObelisks() == 0,
                "Incomplete stacks should not count as pairs or unmatched, got pairs " + incomplete.mirroredObeliskPairs()
                        + ", unmatched " + incomplete.unmatchedObelisks());
        helper.assertTrue(incomplete.maat() == 0.0F, "Incomplete stacks should be neutral, got Ma'at " + incomplete.maat());

        helper.setBlock(new BlockPos(4, 3, 4), alabaster);
        helper.setBlock(new BlockPos(4, 4, 4), alabaster);
        MeridianBalance unmatched = MeridianBalance.evaluate(level, dais, OpticalNetwork.EMPTY, 0);
        helper.assertTrue(unmatched.mirroredObeliskPairs() == 0 && unmatched.unmatchedObelisks() == 1,
                "A complete unpaired obelisk should be unmatched, got pairs " + unmatched.mirroredObeliskPairs()
                        + ", unmatched " + unmatched.unmatchedObelisks());
        helper.assertTrue(unmatched.maat() == -1.0F, "An unmatched complete obelisk should cost 1 Ma'at, got " + unmatched.maat());
        helper.succeed();
    }

    public static void pairNeedsEqualHeightAndKind(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos dais = helper.absolutePos(DAIS);
        BlockPos left = new BlockPos(4, 2, 4);
        BlockPos right = new BlockPos(8, 2, 8);
        MeridianObeliskBlock alabaster = BlockRegistry.ALABASTER_OBELISK.get();
        MeridianObeliskBlock brass = BlockRegistry.BRASS_OBELISK.get();

        buildStack(helper, left, alabaster, 3);
        buildStack(helper, right, alabaster, 3);
        MeridianBalance equal = MeridianBalance.evaluate(level, dais, OpticalNetwork.EMPTY, 0);
        helper.assertTrue(equal.mirroredObeliskPairs() == 1 && equal.unmatchedObelisks() == 0 && equal.maat() == 2.0F,
                "Equal alabaster obelisks should pair for 2 Ma'at, got pairs " + equal.mirroredObeliskPairs()
                        + ", unmatched " + equal.unmatchedObelisks() + ", Ma'at " + equal.maat());

        helper.setBlock(right.above(3), alabaster);
        MeridianBalance tallerRight = MeridianBalance.evaluate(level, dais, OpticalNetwork.EMPTY, 0);
        helper.assertTrue(tallerRight.mirroredObeliskPairs() == 0 && tallerRight.unmatchedObelisks() == 1,
                "A height mismatch should not pair, got pairs " + tallerRight.mirroredObeliskPairs()
                        + ", unmatched " + tallerRight.unmatchedObelisks());
        helper.assertTrue(tallerRight.maat() == -1.0F, "A height mismatch should leave one unmatched penalty, got " + tallerRight.maat());

        clearStack(helper, right, 4);
        buildStack(helper, right, brass, 3);
        MeridianBalance differentKind = MeridianBalance.evaluate(level, dais, OpticalNetwork.EMPTY, 0);
        helper.assertTrue(differentKind.mirroredObeliskPairs() == 0 && differentKind.unmatchedObelisks() == 1,
                "A kind mismatch should not pair, got pairs " + differentKind.mirroredObeliskPairs()
                        + ", unmatched " + differentKind.unmatchedObelisks());
        helper.assertTrue(differentKind.maat() == -1.0F, "A kind mismatch should leave one unmatched penalty, got " + differentKind.maat());

        clearStack(helper, left, 3);
        clearStack(helper, right, 3);
        buildStack(helper, left, alabaster, 5);
        buildStack(helper, right, alabaster, 5);
        MeridianBalance tall = MeridianBalance.evaluate(level, dais, OpticalNetwork.EMPTY, 0);
        helper.assertTrue(tall.mirroredObeliskPairs() == 1 && tall.unmatchedObelisks() == 0 && tall.maat() == 2.0F,
                "A 5-high pair should give no extra bonus over 3-high, got pairs " + tall.mirroredObeliskPairs()
                        + ", unmatched " + tall.unmatchedObelisks() + ", Ma'at " + tall.maat());
        helper.succeed();
    }

    public static void formsBlockBeams(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MeridianObeliskBlock block = BlockRegistry.ALABASTER_OBELISK.get();
        BlockPos obstacleBase = new BlockPos(4, 2, 2);
        buildStack(helper, obstacleBase, block, 3);
        assertForm(helper, obstacleBase, block, Form.BASE, "beam base");
        assertForm(helper, obstacleBase.above(), block, Form.SHAFT, "beam shaft");
        assertForm(helper, obstacleBase.above(2), block, Form.CAP, "beam cap");

        for (int i = 0; i < 3; i++) {
            BlockPos start = new BlockPos(2, 2 + i, 2);
            helper.setBlock(start, BlockRegistry.RELAY_MIRROR.get());
            OpticalTrace.PreviewHit hit = OpticalTrace.preview(level, helper.absolutePos(start), EAST_LEVEL);
            BlockPos absObstacle = helper.absolutePos(obstacleBase.above(i));
            BlockState obstacleState = level.getBlockState(absObstacle);
            helper.assertTrue(!obstacleState.getCollisionShape(level, absObstacle).isEmpty() && obstacleState.canOcclude(),
                    "Obstacle shape and canOcclude should be set: " + obstacleState);
            double dx = hit.to().x() - hit.from().x();
            helper.assertTrue(hit.hitNode() == null && dx > 1.5 && dx < 2.0,
                    "The " + (i == 0 ? "base" : i == 1 ? "shaft" : "cap") + " form should block the beam, hit " + hit.to()
                            + " at dx " + dx + " from " + hit.from() + " obstacle " + absObstacle + " state " + obstacleState);
        }
        helper.succeed();
    }

    public static void obeliskItemsUseBlockDescriptionId(GameTestHelper helper) {
        assertBlockDescription(helper, ItemRegistry.ALABASTER_OBELISK.get(), BlockRegistry.ALABASTER_OBELISK.get());
        assertBlockDescription(helper, ItemRegistry.BRASS_OBELISK.get(), BlockRegistry.BRASS_OBELISK.get());
        assertBlockDescription(helper, ItemRegistry.LAPIS_OBELISK.get(), BlockRegistry.LAPIS_OBELISK.get());
        helper.succeed();
    }

    private static void assertBlockDescription(GameTestHelper helper, Item item, Block block) {
        helper.assertTrue(item.getDescriptionId().equals(block.getDescriptionId()),
                "Obelisk item must use its block description id, got " + item.getDescriptionId() + " instead of " + block.getDescriptionId());
        ItemStack stack = new ItemStack(item);
        helper.assertTrue(stack.getHoverName().equals(block.getName()),
                "Obelisk item hover name must resolve to the block name, got " + stack.getHoverName() + " instead of " + block.getName());
    }

    private static void buildStack(GameTestHelper helper, BlockPos base, MeridianObeliskBlock block, int height) {
        for (int i = 0; i < height; i++) {
            helper.setBlock(base.above(i), block);
        }
    }

    private static void clearStack(GameTestHelper helper, BlockPos base, int height) {
        ServerLevel level = helper.getLevel();
        for (int i = height - 1; i >= 0; i--) {
            BlockPos absolute = helper.absolutePos(base.above(i));
            if (!level.getBlockState(absolute).isAir()) {
                level.destroyBlock(absolute, false);
            }
        }
    }

    private static void assertForm(GameTestHelper helper, BlockPos pos, MeridianObeliskBlock block, Form expected, String label) {
        BlockPos absolute = helper.absolutePos(pos);
        BlockState state = helper.getLevel().getBlockState(absolute);
        helper.assertTrue(state.is(block) && state.getValue(MeridianObeliskBlock.FORM) == expected,
                label + " should be " + expected + ", got " + state);
        boolean fullCube = expected == Form.BLOCK;
        helper.assertTrue(state.canOcclude(), label + " should stay occluding for beam tracing, got " + state);
        helper.assertTrue(state.isCollisionShapeFullBlock(helper.getLevel(), absolute) == fullCube,
                label + " full cube mismatch, got " + state);
        helper.assertTrue(state.isSolidRender() == fullCube, label + " solid render mismatch, got " + state);
        helper.assertTrue(state.getOcclusionShape().isEmpty() != fullCube,
                label + " occlusion shape mismatch, got " + state);
        helper.assertTrue(state.propagatesSkylightDown() == !fullCube,
                label + " skylight propagation mismatch, got " + state);
        helper.assertTrue(state.getLightDampening() == (fullCube ? 15 : 0),
                label + " light dampening mismatch, got " + state);
    }
}
