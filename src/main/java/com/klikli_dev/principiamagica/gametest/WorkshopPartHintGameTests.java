// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Gametests of what a scribal orrery and a work mat say on the action bar when a player uses them.
 */
public class WorkshopPartHintGameTests {
    private static final BlockPos UNLINKED_POS = new BlockPos(2, 2, 4);

    /**
     * A linked desk tells its depth and places, a linked mat what it is for, and a part that is not linked says so. A held item that does nothing on
     * the part still gets the hint and keeps its own use, a held block is only placed.
     */
    public static void deskAndMatSayWhatTheyDo(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper);
        BlockPos mat = ProductionStartGameTests.matPos();
        BlockPos desk = ProductionStartGameTests.deskPos(0);
        helper.setBlock(mat.below(), Blocks.STONE);
        helper.setBlock(desk.below(), Blocks.STONE);
        ProductionStartGameTests.linkMat(helper, scene);
        ProductionStartGameTests.linkDesk(helper, scene, desk);
        List<Component> heard = new ArrayList<>();
        ServerPlayer player = listener(helper, heard);

        InteractionResult result = use(helper, player, ItemStack.EMPTY, desk);
        helper.assertTrue(result.consumesAction(), "An empty hand uses the orrery");
        assertLast(helper, heard, 1, "message.principiamagica.workshop.part.orrery",
                Productions.depthOf(scene.level(), scene.workshop()), Productions.placesOf(scene.level(), scene.workshop()), 0, 0, 0);
        use(helper, player, ItemStack.EMPTY, mat);
        assertLast(helper, heard, 2, "message.principiamagica.workshop.part.mat");
        result = use(helper, player, new ItemStack(Items.STICK), mat);
        helper.assertTrue(!result.consumesAction(), "A stick keeps its own use");
        assertLast(helper, heard, 3, "message.principiamagica.workshop.part.mat");

        helper.setBlock(UNLINKED_POS, BlockRegistry.SCRIBAL_ORRERY.get());
        use(helper, player, ItemStack.EMPTY, UNLINKED_POS);
        assertLast(helper, heard, 4, "message.principiamagica.workshop.part.not_linked");
        helper.setBlock(UNLINKED_POS, BlockRegistry.WORK_MAT.get());
        use(helper, player, ItemStack.EMPTY, UNLINKED_POS);
        assertLast(helper, heard, 5, "message.principiamagica.workshop.part.not_linked");

        use(helper, player, new ItemStack(Items.STONE), UNLINKED_POS);
        helper.assertTrue(heard.size() == 5, "A held block gets no hint, heard " + heard.size());
        helper.assertBlockPresent(Blocks.STONE, UNLINKED_POS.above());
        helper.succeed();
    }

    private static InteractionResult use(GameTestHelper helper, ServerPlayer player, ItemStack held, BlockPos rel) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        BlockPos pos = helper.absolutePos(rel);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        return player.gameMode.useItemOn(player, helper.getLevel(), held, InteractionHand.MAIN_HAND, hit);
    }

    private static void assertLast(GameTestHelper helper, List<Component> heard, int count, String key, Object... args) {
        helper.assertTrue(heard.size() == count, "One hint per use, heard " + heard);
        TranslatableContents contents = (TranslatableContents) heard.getLast().getContents();
        helper.assertTrue(contents.getKey().equals(key) && Arrays.equals(contents.getArgs(), args), "Expected " + key + ", got " + heard.getLast());
    }

    /**
     * A player that is not in the level and only notes what the action bar would show.
     */
    private static ServerPlayer listener(GameTestHelper helper, List<Component> heard) {
        return new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), new GameProfile(UUID.randomUUID(), "test-listener"),
                ClientInformation.createDefault()) {
            @Override
            public void sendOverlayMessage(Component message) {
                heard.add(message);
            }
        };
    }
}
