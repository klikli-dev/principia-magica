// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfGeometry;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.client.TabletShelfLayout;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Gametests of the tablet shelf's sync and of where its tablets are drawn: the contents survive the update tag the clients get, and a tablet
 * fills its slot, face to the viewer, on every facing.
 */
public class TabletShelfGameTests {

    private static final float EPSILON = 1.0E-4F;
    /**
     * Half the thickness of a generated item's picture in its model: the extrusion runs from z 7.5 to 8.5 of 16 model pixels.
     */
    private static final float GENERATED_DEPTH_BLOCKS = 1.0F / 16.0F;

    /**
     * The slots survive the update tag: three tablets put in through {@link TabletShelfBlockEntity#addTablet} and one through
     * {@link TabletShelfBlockEntity#setItem} load back into the same slots, with the same components, and the rest stay empty. The update
     * packet is present, so a change is sent to the clients.
     */
    public static void shelfUpdateTagRoundTripsSlotContents(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        WorkshopLinkGameTests.placeShelf(helper, pos);
        TabletShelfBlockEntity shelf = (TabletShelfBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));

        ItemStack stick = CraftingGameTests.tablet(helper, null, Items.OAK_PLANKS, null, null, null, null, null, null, null);
        ItemStack slab = CraftingGameTests.tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null, null, null);
        ItemStack plate = CraftingGameTests.tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null, null, null, null);
        ItemStack table = CraftingGameTests.tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null);
        helper.assertTrue(shelf.addTablet(stick) && shelf.addTablet(slab) && shelf.addTablet(plate), "The shelf takes three tablets");
        shelf.setItem(4, table);
        helper.assertTrue(shelf.tabletCount() == 4, "The shelf holds four tablets, it holds " + shelf.tabletCount());
        helper.assertTrue(shelf.getUpdatePacket() != null, "A changed shelf should send an update packet");

        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag tag = shelf.getUpdateTag(registries);
        TabletShelfBlockEntity loaded = new TabletShelfBlockEntity(shelf.getBlockPos(), shelf.getBlockState());
        loaded.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));

        ItemStack[] expected = {stick, slab, plate, ItemStack.EMPTY, table, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
        for (int slot = 0; slot < TabletShelfBlockEntity.SLOTS; slot++) {
            helper.assertTrue(ItemStack.isSameItemSameComponents(loaded.getItem(slot), expected[slot]),
                    "Slot " + slot + " should load back as " + expected[slot] + ", it is " + loaded.getItem(slot));
        }
        helper.assertTrue(loaded.tabletCount() == 4, "The loaded shelf holds four tablets, it holds " + loaded.tabletCount());
        helper.succeed();
    }

    /**
     * Swapping one tablet for another keeps the count, so the block state does not change: the swap still sends an update, or the clients
     * would keep drawing the old tablet. {@link TabletShelfBlockEntity#setItem} sends through {@link TabletShelfBlock#updateCount}, which
     * reports whether it sent, so a second call on the same count proves the same-count path sends too.
     */
    public static void shelfSameCountSwapSendsUpdate(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        WorkshopLinkGameTests.placeShelf(helper, pos);
        BlockPos absolute = helper.absolutePos(pos);
        TabletShelfBlockEntity shelf = (TabletShelfBlockEntity) helper.getLevel().getBlockEntity(absolute);

        ItemStack stick = CraftingGameTests.tablet(helper, null, Items.OAK_PLANKS, null, null, null, null, null, null, null);
        ItemStack slab = CraftingGameTests.tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, null, null, null, null, null, null);
        helper.assertTrue(shelf.addTablet(stick), "The shelf takes a tablet");
        helper.assertTrue(shelf.tabletCount() == 1, "The shelf holds one tablet, it holds " + shelf.tabletCount());
        helper.assertTrue(TabletShelfBlock.updateCount(helper.getLevel(), absolute, shelf), "A count change sends an update");

        shelf.setItem(0, slab);
        helper.assertTrue(shelf.tabletCount() == 1, "The swap keeps the count at one, it is " + shelf.tabletCount());
        helper.assertTrue(ItemStack.isSameItemSameComponents(shelf.getItem(0), slab), "The slot holds the new tablet, it holds " + shelf.getItem(0));
        helper.assertTrue(TabletShelfBlock.updateCount(helper.getLevel(), absolute, shelf), "A same-count swap still sends an update");
        helper.succeed();
    }

    /**
     * A generated tablet, scaled by {@link TabletShelfLayout#scale}, is 3.6 pixels on a side and 0.225 pixels deep, and it sits in its slot
     * clear of the shelf's edges and of its neighbours, on every facing.
     */
    public static void shelfTabletsFillTheirSlots(GameTestHelper helper) {
        float scale = TabletShelfGeometry.scale(1.0F);
        helper.assertTrue(near(scale, TabletShelfGeometry.SIZE / 16.0F), "A picture of one block should be scaled to " + TabletShelfGeometry.SIZE
                + " pixels, the scale is " + scale);
        helper.assertTrue(near(TabletShelfGeometry.depthPixels(GENERATED_DEPTH_BLOCKS, 1.0F), 0.225F),
                "A generated item should be 0.225 pixels deep at its slot size, it is "
                        + TabletShelfGeometry.depthPixels(GENERATED_DEPTH_BLOCKS, 1.0F));

        for (int slot = 0; slot < TabletShelfBlockEntity.SLOTS; slot++) {
            float x = TabletShelfGeometry.slotX(slot);
            float y = TabletShelfGeometry.slotY(slot);
            helper.assertTrue(x - TabletShelfGeometry.SIZE / 2 >= 1.8F - EPSILON && x + TabletShelfGeometry.SIZE / 2 <= 14.2F + EPSILON
                            && y - TabletShelfGeometry.SIZE / 2 >= 1.0F - EPSILON && y + TabletShelfGeometry.SIZE / 2 <= 14.6F + EPSILON,
                    "Slot " + slot + " should fit inside x 1.8 to 14.2 and y 1.0 to 14.6, it spans x " + (x - TabletShelfGeometry.SIZE / 2)
                            + " to " + (x + TabletShelfGeometry.SIZE / 2) + " and y " + (y - TabletShelfGeometry.SIZE / 2) + " to "
                            + (y + TabletShelfGeometry.SIZE / 2));
        }
        helper.assertTrue(near(TabletShelfGeometry.slotX(0) - TabletShelfGeometry.slotX(1) - TabletShelfGeometry.SIZE, 0.8F),
                "Neighbouring slots should keep a gap of 0.8 pixels in x");
        helper.assertTrue(near(TabletShelfGeometry.slotY(0) - TabletShelfGeometry.slotY(3) - TabletShelfGeometry.SIZE, 1.4F),
                "Neighbouring slots should keep a gap of 1.4 pixels in y");
        helper.succeed();
    }

    /**
     * A tablet is upright, its face to the viewer and not mirrored, on every facing, and it stays 0.1875 blocks in front of the block's
     * centre along the facing, at the old tablet models' z.
     */
    public static void shelfTabletsFaceOutOnEveryFacing(GameTestHelper helper) {
        float scale = TabletShelfGeometry.scale(1.0F);
        float depth = TabletShelfGeometry.depthPixels(GENERATED_DEPTH_BLOCKS, 1.0F);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (int slot = 0; slot < TabletShelfBlockEntity.SLOTS; slot++) {
                checkFacing(helper, facing, slot, scale, depth);
            }
        }
        helper.succeed();
    }

    private static void checkFacing(GameTestHelper helper, Direction facing, int slot, float scale, float depth) {
        PoseStack stack = new PoseStack();
        TabletShelfLayout.place(stack, facing, TabletShelfGeometry.slotX(slot), TabletShelfGeometry.slotY(slot), TabletShelfGeometry.CENTRE_Z, scale,
                0.0F, 0.0F, 0.0F);
        Matrix4f pose = stack.last().pose();
        Vector3f centre = point(pose, 0.0F, 0.0F, 0.0F);
        Vector3f topLeft = point(pose, -0.5F, 0.5F, 0.0F);
        Vector3f topRight = point(pose, 0.5F, 0.5F, 0.0F);
        Vector3f bottomRight = point(pose, 0.5F, -0.5F, 0.0F);
        String name = facing.getName() + ", slot " + slot;
        float edge = TabletShelfGeometry.SIZE / 16.0F;
        helper.assertTrue(near(topLeft.distance(topRight), edge) && near(topRight.distance(bottomRight), edge),
                name + ": the picture should be " + TabletShelfGeometry.SIZE + " pixels on each side, its edges are "
                        + topLeft.distance(topRight) * 16.0F + " and " + topRight.distance(bottomRight) * 16.0F + " pixels");
        Vector3f front = point(pose, 0.5F, 0.5F, -GENERATED_DEPTH_BLOCKS / 2.0F);
        Vector3f back = point(pose, 0.5F, 0.5F, GENERATED_DEPTH_BLOCKS / 2.0F);
        helper.assertTrue(near(front.distance(back) * 16.0F, depth),
                name + ": the picture should be " + depth + " pixels deep, it is " + front.distance(back) * 16.0F);
        Vector3f out = new Vector3f(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        Vector3f pictureFront = new Vector3f(0.0F, 0.0F, 1.0F).mul(stack.last().normal());
        helper.assertTrue(pictureFront.distance(out) < 1.0E-3F,
                name + ": the picture's front should face out, its normal is " + pictureFront + ", expected " + out);
        Vector3f xAxis = point(pose, 1.0F, 0.0F, 0.0F).sub(centre);
        Vector3f yAxis = point(pose, 0.0F, 1.0F, 0.0F).sub(centre);
        Vector3f cross = xAxis.cross(yAxis, new Vector3f()).normalize();
        helper.assertTrue(cross.dot(pictureFront) > 0.999F, name + ": the picture should not be mirrored");
        float expectedDepth = -(TabletShelfGeometry.CENTRE_Z / 16.0F - 0.5F);
        float offset = new Vector3f(centre).sub(0.5F, 0.5F, 0.5F).dot(out);
        helper.assertTrue(near(offset, expectedDepth),
                name + ": the picture should be " + expectedDepth + " blocks from the block's centre along its facing, it is " + offset);
    }

    private static Vector3f point(Matrix4f pose, float x, float y, float z) {
        return new Vector3f(x, y, z).mulPosition(pose);
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < EPSILON;
    }
}
