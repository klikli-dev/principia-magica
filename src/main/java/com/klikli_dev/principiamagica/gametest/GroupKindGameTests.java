// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageJob;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.GroupKind;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorageActions;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the kinds of link groups: storage golems and crafting golems never share links, and a change of axiom leaves the group.
 */
public class GroupKindGameTests {
    private static final BlockPos FIRST_GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos SECOND_GOLEM_POS = new BlockPos(0, 2, 2);
    private static final BlockPos A_POS = new BlockPos(2, 2, 0);
    private static final BlockPos B_POS = new BlockPos(4, 2, 0);
    private static final BlockPos C_POS = new BlockPos(6, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);

    /**
     * A storage golem and a crafting golem link the same chest with their own roles. The stylus refuses to share them, and the board refuses the
     * storage golem.
     */
    public static void storageAndCraftingGolemsDoNotShare(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, A_POS);
        List<ContainerLink> craftingLinks = List.of(CraftingGameTests.link(helper, A_POS, ContainerRole.SUPPLY));
        List<ContainerLink> storageLinks = List.of(CraftingGameTests.link(helper, A_POS, ContainerRole.CATCH_ALL));
        GolemEntity crafter = CraftingGameTests.craftingGolem(helper, FIRST_GOLEM_POS, craftingLinks, CraftingGameTests.torchTablet(helper));
        GolemEntity sorter = storageGolem(helper, SECOND_GOLEM_POS, storageLinks);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, crafter, sorter);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);

        helper.assertTrue(SharedStorageActions.toggle(player, crafter, sorter) == InteractionResult.FAIL, "A crafter takes no storage golem in");
        helper.assertTrue(SharedStorageActions.toggle(player, sorter, crafter) == InteractionResult.FAIL, "A storage golem takes no crafter in");
        WorkshopBoards.ConnectResult result = WorkshopBoards.connect(player, level, helper.absolutePos(BOARD_POS), sorter);
        helper.assertTrue(result == WorkshopBoards.ConnectResult.NOT_CRAFTER, "The board refuses the storage golem, got " + result);
        helper.assertTrue(crafter.sharedStorage().isEmpty() && sorter.sharedStorage().isEmpty(), "Neither golem is in a group");
        helper.assertTrue(links(helper, crafter).equals(craftingLinks) && links(helper, sorter).equals(storageLinks), "Each keeps its own links");
        helper.succeed();
    }

    /**
     * Manual grouping is refused for crafting golems, and a board crafting golem that changes to the storage axiom leaves the workshop and keeps no
     * link of a crafting role.
     */
    public static void axiomChangeLeavesTheGroup(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, A_POS);
        List<ContainerLink> craftingLinks = List.of(CraftingGameTests.link(helper, A_POS, ContainerRole.BOTH));
        GolemEntity first = CraftingGameTests.craftingGolem(helper, FIRST_GOLEM_POS, craftingLinks, CraftingGameTests.torchTablet(helper));
        GolemEntity second = CraftingGameTests.craftingGolem(helper, SECOND_GOLEM_POS, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, first, second);
        helper.assertTrue(SharedStorageActions.toggle(player, first, second) != InteractionResult.SUCCESS, "Crafting golems cannot share manually");

        UUID workshopId = UUID.randomUUID();
        Workshops.of(level).put(Workshop.empty(workshopId).withLinks(craftingLinks));
        first.attachWorkshop(workshopId);
        second.attachWorkshop(workshopId);

        second.installJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(StorageJob.KEY).orElseThrow(), null, null);

        helper.assertTrue(second.workshop().isEmpty(), "The golem with the storage axiom leaves the workshop");
        helper.assertTrue(links(helper, second).isEmpty(), "It keeps no link of a role it does not know, it has " + links(helper, second));
        helper.assertTrue(links(helper, first).equals(craftingLinks), "The workshop keeps its links, it has " + links(helper, first));
        helper.assertTrue(Workshops.of(level).members(workshopId).equals(List.of(first.getUUID())), "Only the crafter is a member");
        helper.succeed();
    }

            private static GolemEntity storageGolem(GameTestHelper helper, BlockPos rel, List<ContainerLink> links) {
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, rel, List.of(), ItemStack.EMPTY);
        golem.installJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(StorageJob.KEY).orElseThrow(), null, null);
        golem.updateWorkplace(workplace -> workplace.withLinks(links).markInitialized());
        return golem;
    }

    private static List<ContainerLink> links(GameTestHelper helper, GolemEntity golem) {
        return golem.getWorkplace(helper.getLevel()).orElseThrow().links();
    }
}
