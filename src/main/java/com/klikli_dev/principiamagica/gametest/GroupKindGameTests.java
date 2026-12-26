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
 * Gametests of the kinds of link groups: storage golems and crafting golems never share links, a change of axiom leaves the group, and a group
 * saved before the kinds existed is read as its golems read it.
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
     * A crafter that gets the storage axiom leaves its group and keeps no link of a crafting role. The group keeps its links.
     */
    public static void axiomChangeLeavesTheGroup(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, A_POS);
        List<ContainerLink> craftingLinks = List.of(CraftingGameTests.link(helper, A_POS, ContainerRole.BOTH));
        GolemEntity first = CraftingGameTests.craftingGolem(helper, FIRST_GOLEM_POS, craftingLinks, CraftingGameTests.torchTablet(helper));
        GolemEntity second = CraftingGameTests.craftingGolem(helper, SECOND_GOLEM_POS, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, first, second);
        helper.assertTrue(SharedStorageActions.toggle(player, first, second) == InteractionResult.SUCCESS, "Two crafters share");
        UUID group = first.sharedStorage().orElseThrow();
        helper.assertTrue(SharedStorages.of(level).kind(group).equals(Optional.of(GroupKind.CRAFTING)), "The group is a crafting group");

        second.installJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(StorageJob.KEY).orElseThrow(), null, null);

        helper.assertTrue(second.sharedStorage().isEmpty(), "The golem with the storage axiom leaves the group");
        helper.assertTrue(links(helper, second).isEmpty(), "It keeps no link of a role it does not know, it has " + links(helper, second));
        helper.assertTrue(links(helper, first).equals(craftingLinks), "The group keeps its links, it has " + links(helper, first));
        helper.assertTrue(SharedStorages.of(level).members(group).equals(List.of(first.getUUID())), "Only the crafter is a member");
        helper.succeed();
    }

    /**
     * A mixed group saved before the kinds existed, used by a workshop: the workshop keeps the crafting golem, whose links are read as supply,
     * deposit and both, and the storage golem moves to a group of its own with its links as they were.
     */
    public static void oldMixedGroupSplits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StorageGameTests.buildFloor(helper);
        for (BlockPos pos : List.of(A_POS, B_POS, C_POS)) {
            StorageGameTests.chest(helper, pos);
        }
        List<ContainerLink> old = List.of(CraftingGameTests.link(helper, A_POS, ContainerRole.SORTED),
                CraftingGameTests.link(helper, B_POS, ContainerRole.CATCH_ALL), CraftingGameTests.link(helper, C_POS, ContainerRole.INTAKE));
        GolemEntity crafter = CraftingGameTests.craftingGolem(helper, FIRST_GOLEM_POS, old, CraftingGameTests.torchTablet(helper));
        GolemEntity sorter = storageGolem(helper, SECOND_GOLEM_POS, old);

        UUID group = UUID.randomUUID();
        SharedStorages data = SharedStorages.of(level);
        data.create(group, level.dimension(), old, crafter.getUUID());
        data.addMember(group, sorter.getUUID());
        Workshop workshop = Workshop.empty(UUID.randomUUID()).withStorage(Optional.of(group));
        Workshops.of(level).put(workshop);
        GolemEntity loadedSorter = reloadAsMember(helper, sorter, group);
        GolemEntity loadedCrafter = reloadAsMember(helper, crafter, group);

        List<ContainerLink> upgraded = List.of(CraftingGameTests.link(helper, A_POS, ContainerRole.BOTH),
                CraftingGameTests.link(helper, B_POS, ContainerRole.BOTH), CraftingGameTests.link(helper, C_POS, ContainerRole.SUPPLY));
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(loadedCrafter.sharedStorage().equals(Optional.of(group)), "The crafter stays in the group");
            helper.assertTrue(links(helper, loadedCrafter).equals(upgraded), "Its links have the new roles, they are " + links(helper, loadedCrafter));
            UUID split = GroupKind.STORAGE.splitOf(group);
            helper.assertTrue(loadedSorter.sharedStorage().equals(Optional.of(split)), "The storage golem moves on, it is in " + loadedSorter.sharedStorage());
            helper.assertTrue(links(helper, loadedSorter).equals(old), "It keeps its links, it has " + links(helper, loadedSorter));
            helper.assertTrue(data.members(group).equals(List.of(loadedCrafter.getUUID())), "The group lists the crafter only");
            helper.assertTrue(data.members(split).equals(List.of(loadedSorter.getUUID())), "The new group lists the storage golem only");
            helper.assertTrue(data.kind(split).equals(Optional.of(GroupKind.STORAGE)), "The new group is a storage group");
            helper.assertTrue(Workshops.of(level).get(workshop.id()).orElseThrow().storage().equals(Optional.of(group)), "The workshop stays");

            SharedStorages decoded = SharedStorages.CODEC.parse(NbtOps.INSTANCE,
                    SharedStorages.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow()).getOrThrow();
            helper.assertTrue(decoded.kind(group).equals(Optional.of(GroupKind.CRAFTING)), "The kind is saved");
            Workshops.of(level).remove(workshop.id());
            helper.succeed();
        });
    }

    /**
     * Saves the golem as a member of the group, as a save from before the kinds existed holds it, and loads it again.
     */
    private static GolemEntity reloadAsMember(GameTestHelper helper, GolemEntity golem, UUID group) {
        ServerLevel level = helper.getLevel();
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        golem.saveWithoutId(output);
        CompoundTag saved = output.buildResult();
        saved.store("SharedStorage", UUIDUtil.CODEC, group);
        saved.store("SharedMember", UUIDUtil.CODEC, golem.getUUID());
        Vec3 pos = golem.position();
        golem.markPickedUp();
        golem.discard();
        GolemEntity loaded = EntityTypeRegistry.GOLEM.get().create(level, EntitySpawnReason.LOAD);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
        loaded.snapTo(pos.x, pos.y, pos.z, golem.getYRot(), 0.0F);
        level.addFreshEntity(loaded);
        return loaded;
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
