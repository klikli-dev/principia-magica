// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageJob;
import com.klikli_dev.principiamagica.content.golem.menu.GolemCommands;
import com.klikli_dev.principiamagica.content.golem.menu.GolemMenu;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkReservations;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedMembership;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorageActions;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of shared storage between storage golems: joining and leaving with the stylus, live edits through any member, merging, the
 * refusals, death and pick-up of a member, save and load, axiom removal, unknown storages, exact counts with two members, the imprint tablet,
 * the stylus removing a link, the member list and its deletion, the menu sync, the leave button, the dimension check, and the reservations
 * of a dead golem.
 */
public class SharedStorageGameTests {

    private static final BlockPos A_POS = new BlockPos(0, 2, 0);
    private static final BlockPos B_POS = new BlockPos(0, 2, 2);
    private static final BlockPos C_POS = new BlockPos(0, 2, 4);
    private static final BlockPos CATCH_ALL_POS = new BlockPos(2, 2, 0);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final BlockPos OTHER_POS = new BlockPos(6, 2, 0);
    private static final BlockPos PLACE_POS = new BlockPos(6, 1, 6);

    /**
     * Two storage golems, A with links and B without, join: both share one storage with the links of A, and B has no links of its own left
     * to lose. The storage is the one A's links went to.
     */
    public static void sharedJoinStoresLinksOnBoth(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);

        InteractionResult result = SharedStorageActions.toggle(player, a, b);
        helper.assertTrue(result == InteractionResult.SUCCESS, "Joining should succeed, got " + result);
        helper.assertTrue(a.sharedStorage().isPresent() && a.sharedStorage().equals(b.sharedStorage()),
                "Both golems should share one storage, got " + a.sharedStorage() + " and " + b.sharedStorage());
        helper.assertTrue(links(helper, b).size() == 2, "B should see the two links of A, sees " + links(helper, b));
        helper.succeed();
    }

    /**
     * An edit through either member applies to both: a link added through A is seen by B and a link removed through B is gone for A.
     */
    public static void sharedEditThroughEitherMemberAppliesToBoth(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);
        SharedStorageActions.toggle(player, a, b);

        a.updateWorkplace(workplace -> workplace.withLinks(List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED))));
        helper.assertTrue(links(helper, b).size() == 2, "B should see the link A added, sees " + links(helper, b));

        b.updateWorkplace(workplace -> workplace.withLinks(List.of(link(helper, SORTED_POS, ContainerRole.SORTED))));
        helper.assertTrue(links(helper, a).size() == 1 && links(helper, a).get(0).role() == ContainerRole.SORTED,
                "A should see the link B left, sees " + links(helper, a));
        helper.succeed();
    }

    /**
     * A third golem joins through any member, not only the first one: it sees the storage and its own links are merged in.
     */
    public static void sharedThirdGolemJoinsThroughAnyMember(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);
        GolemEntity c = storageGolem(helper, C_POS, List.of(link(helper, OTHER_POS, ContainerRole.SORTED)), player);
        SharedStorageActions.toggle(player, a, b);

        InteractionResult result = SharedStorageActions.toggle(player, b, c);
        helper.assertTrue(result == InteractionResult.SUCCESS, "The third golem should join through B, got " + result);
        helper.assertTrue(c.sharedStorage().equals(a.sharedStorage()), "C should share the storage of A and B");
        helper.assertTrue(links(helper, a).size() == 2, "The storage should now hold A's and C's links, has " + links(helper, a));
        helper.succeed();
    }

    /**
     * A golem that shares with the selected one and is clicked again disconnects. It keeps its own copy of the links, and the storage's later
     * edits do not reach it.
     */
    public static void sharedDisconnectKeepsACopy(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);
        SharedStorageActions.toggle(player, a, b);

        InteractionResult result = SharedStorageActions.toggle(player, a, b);
        helper.assertTrue(result == InteractionResult.SUCCESS, "Disconnecting should succeed, got " + result);
        helper.assertTrue(b.sharedStorage().isEmpty(), "B should no longer share a storage");
        helper.assertTrue(links(helper, b).size() == 2, "B should keep the two links the storage had, keeps " + links(helper, b));

        a.updateWorkplace(workplace -> workplace.withLinks(List.of()));
        helper.assertTrue(links(helper, b).size() == 2, "A's later edit should not reach B, B has " + links(helper, b));
        helper.succeed();
    }

    /**
     * When both golems have links, the storage keeps the joining golem's links and the first golem's mode for a container both link. The
     * other container of the joining golem is added.
     */
    public static void sharedMergeKeepsTheSelectedModes(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, SORTED_POS, ContainerRole.SORTED)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(link(helper, SORTED_POS, ContainerRole.CATCH_ALL), link(helper, OTHER_POS, ContainerRole.CATCH_ALL)), player);

        SharedStorageActions.toggle(player, a, b);
        List<ContainerLink> merged = links(helper, a);
        helper.assertTrue(merged.size() == 2, "The merged storage should hold 2 containers, holds " + merged);
        helper.assertTrue(merged.stream().anyMatch(link -> link.pos().equals(helper.absolutePos(SORTED_POS)) && link.role() == ContainerRole.SORTED),
                "The shared container should keep A's mode, got " + merged);
        helper.assertTrue(merged.stream().anyMatch(link -> link.pos().equals(helper.absolutePos(OTHER_POS)) && link.role() == ContainerRole.CATCH_ALL),
                "B's other container should be added, got " + merged);
        helper.succeed();
    }

    /**
     * A golem without the storage job cannot share: the click is refused and nothing changes.
     */
    public static void sharedRefusesGolemWithoutStorage(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL)), player);
        GolemEntity plain = helper.spawn(EntityTypeRegistry.GOLEM.get(), B_POS);
        plain.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD));
        plain.setOwnerUUID(player.getUUID());

        InteractionResult result = SharedStorageActions.toggle(player, a, plain);
        helper.assertTrue(result == InteractionResult.FAIL, "A golem without storage should be refused, got " + result);
        helper.assertTrue(plain.sharedStorage().isEmpty() && a.sharedStorage().isEmpty(), "Refusing should change no sharing");
        helper.succeed();
    }

    /**
     * Death of one member leaves the storage and the other member as they were.
     */
    public static void sharedDeathOfOneMemberLeavesOthers(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);
        SharedStorageActions.toggle(player, a, b);
        UUID storage = a.sharedStorage().orElseThrow();

        b.kill(helper.getLevel());
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(a.isAlive() && a.sharedStorage().equals(Optional.of(storage)), "A should stay a member after B dies");
            helper.assertTrue(links(helper, a).size() == 2, "The storage should keep its links after B dies, has " + links(helper, a));
            helper.succeed();
        });
    }

    /**
     * A member picked up with the stylus and placed again is still a member, with the same storage, and the storage lists the new golem
     * instead of the old id.
     */
    public static void sharedPickUpAndPlaceKeepsMembership(GameTestHelper helper) {
        buildFloor(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);
        SharedStorageActions.toggle(player, a, b);
        UUID storage = b.sharedStorage().orElseThrow();
        UUID oldId = b.getUUID();

        helper.assertTrue(StylusItem.pickUp(player, b), "The member should be picked up");
        ItemStack golemItem = golemItemInInventory(player);
        helper.assertTrue(!golemItem.isEmpty(), "The picked up golem should be in the inventory");
        SharedMembership membership = golemItem.get(DataComponentRegistry.GOLEM_SHARED_STORAGE.get());
        helper.assertTrue(membership != null && storage.equals(membership.storage()) && oldId.equals(membership.member()),
                "The item should keep the storage id and the old member id, has " + membership);

        GolemEntity placed = placeGolemItem(helper, player, golemItem);
        helper.assertTrue(placed != null, "The item should place one golem");
        helper.assertTrue(placed != null && storage.equals(placed.sharedStorage().orElse(null)), "The placed golem should be a member of the storage again");
        helper.assertTrue(members(helper, storage).contains(placed.getUUID()) && !members(helper, storage).contains(oldId),
                "The storage should list the new golem, not the old id, lists " + members(helper, storage));
        helper.succeed();
    }

    /**
     * Membership and the storage survive save and load.
     */
    public static void sharedSaveLoadKeepsMembership(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);
        SharedStorageActions.toggle(player, a, b);

        ServerLevel level = helper.getLevel();
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        b.saveWithoutId(output);
        GolemEntity loaded = EntityTypeRegistry.GOLEM.get().create(level, EntitySpawnReason.LOAD);
        helper.assertTrue(loaded != null, "Golem entity should be creatable for loading");
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult()));

        helper.assertTrue(loaded.sharedStorage().equals(a.sharedStorage()), "The loaded golem should still be a member, is " + loaded.sharedStorage());
        helper.assertTrue(links(helper, loaded).size() == 2, "The loaded member should see the storage, sees " + links(helper, loaded));
        helper.succeed();
    }

    /**
     * Removing the axiom keeps the membership and the links, and putting the axiom back reconnects the golem to the storage.
     */
    public static void sharedAxiomRemovalKeepsMembership(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);
        SharedStorageActions.toggle(player, a, b);
        UUID storage = b.sharedStorage().orElseThrow();

        ItemStack axiom = b.takeJob();
        helper.assertTrue(!axiom.isEmpty(), "Taking the job should return the axiom");
        helper.assertTrue(storage.equals(b.sharedStorage().orElse(null)), "Removing the axiom should keep the membership");
        helper.assertTrue(links(helper, b).size() == 2, "Without the job the golem keeps its own copy of the links, has " + links(helper, b));

        b.installJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(StorageJob.KEY).orElseThrow(), null, null);
        helper.assertTrue(b.usesSharedLinks(), "The storage job should share links again");
        helper.assertTrue(links(helper, b).size() == 2, "The reinstalled member should see the storage, sees " + links(helper, b));
        helper.succeed();
    }

    /**
     * A golem whose storage is unknown falls back to its own last known links, and reading them does not fail.
     */
    public static void sharedUnknownStorageFallsBackToCopy(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity golem = storageGolem(helper, A_POS, List.of(), player);
        List<ContainerLink> lastKnown = List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL));
        golem.attachSharedStorage(UUID.randomUUID(), lastKnown);

        helper.assertTrue(links(helper, golem).equals(lastKnown), "An unknown storage should fall back to the last known links, got " + links(helper, golem));
        helper.succeed();
    }

    /**
     * Two members empty one catch-all chest into one sorted chest: every item ends in the sorted chest exactly once, with exact counts.
     */
    public static void sharedTwoMembersEmptyOneCatchAll(GameTestHelper helper) {
        buildFloor(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.setBlock(CATCH_ALL_POS, Blocks.CHEST);
        helper.setBlock(SORTED_POS, Blocks.CHEST);
        Container catchAll = ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(CATCH_ALL_POS));
        catchAll.setItem(0, new ItemStack(Items.COBBLESTONE, 20));
        ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(SORTED_POS)).setItem(0, new ItemStack(Items.COBBLESTONE, 1));

        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);
        SharedStorageActions.toggle(player, a, b);

        helper.succeedWhen(() -> {
            int sorted = count(helper, SORTED_POS, Items.COBBLESTONE);
            int carried = carried(a) + carried(b);
            helper.assertTrue(sorted == 21 && count(helper, CATCH_ALL_POS, Items.COBBLESTONE) == 0 && carried == 0,
                    "21 cobblestone should be sorted exactly once, sorted " + sorted + ", carried " + carried + ", catch-all " + count(helper, CATCH_ALL_POS, Items.COBBLESTONE));
        });
    }

    /**
     * Pasting an imprint onto a member gives it an independent storage: it disconnects first, and the storage it left is unchanged.
     */
    public static void sharedImprintPasteDisconnects(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);
        SharedStorageActions.toggle(player, a, b);

        ItemStack imprint = new ItemStack(ItemRegistry.IMPRINT_TABLET.get());
        imprint.set(DataComponentRegistry.IMPRINT_CLIPBOARD.get(), Workplace.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, imprint);
        ItemRegistry.IMPRINT_TABLET.get().interactLivingEntity(imprint, player, b, InteractionHand.MAIN_HAND);

        helper.assertTrue(b.sharedStorage().isEmpty(), "Pasting onto B should disconnect it first");
        helper.assertTrue(links(helper, a).size() == 2, "The storage that B left should keep its links, has " + links(helper, a));
        helper.succeed();
    }

    /**
     * A stylus that selects a storage golem removes a link it has to a chest, and the other member sees it removed.
     */
    public static void sharedStylusSneakRemovesStorageLink(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);
        BlockPos chest = helper.absolutePos(SORTED_POS);
        helper.setBlock(SORTED_POS, Blocks.CHEST);
        a.updateWorkplace(workplace -> workplace.withLinks(List.of(new ContainerLink(chest, Direction.EAST, ContainerRole.SORTED))));
        SharedStorageActions.toggle(player, a, b);
        helper.assertTrue(links(helper, b).size() == 1, "B should see the chest link before removing it");

        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        stylus.set(DataComponentRegistry.STYLUS_SELECTION.get(), b.getUUID());
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(2, 2, 2))));
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);

        helper.assertTrue(StylusItem.targetLink(player, b, chest, Direction.EAST, true), "Sneak-targeting the linked chest should remove the link");
        helper.assertTrue(links(helper, a).isEmpty() && links(helper, b).isEmpty(), "Both members should see the link removed");
        helper.succeed();
    }

    /**
     * The member count follows joining, leaving, death, a pick-up and placing the golem again. A picked up golem is still listed until it is
     * placed, when the new golem replaces its old id.
     */
    public static void sharedMemberCountFollowsJoinLeaveDeathAndPlacement(GameTestHelper helper) {
        buildFloor(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);
        GolemEntity c = storageGolem(helper, C_POS, List.of(), player);
        SharedStorageActions.toggle(player, a, b);
        UUID storage = a.sharedStorage().orElseThrow();
        helper.assertTrue(members(helper, storage).size() == 2, "Two joined golems should be two members, are " + members(helper, storage));

        SharedStorageActions.toggle(player, a, c);
        helper.assertTrue(members(helper, storage).size() == 3, "A third join should make three members, are " + members(helper, storage));

        b.leaveSharedStorage();
        helper.assertTrue(members(helper, storage).size() == 2 && !members(helper, storage).contains(b.getUUID()),
                "A leaving golem should be removed from the members, are " + members(helper, storage));

        UUID cId = c.getUUID();
        c.kill(helper.getLevel());
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(!members(helper, storage).contains(cId) && members(helper, storage).size() == 1,
                    "A dead member should be removed, are " + members(helper, storage));

            helper.assertTrue(StylusItem.pickUp(player, a), "The last member should be picked up");
            helper.assertTrue(members(helper, storage).size() == 1, "A picked up member should stay listed, are " + members(helper, storage));

            GolemEntity placed = placeGolemItem(helper, player, golemItemInInventory(player));
            helper.assertTrue(placed != null, "The picked up golem should place again");
            helper.assertTrue(placed != null && members(helper, storage).equals(List.of(placed.getUUID())),
                    "After placing, only the new golem should be listed, are " + members(helper, storage));
            helper.succeed();
        });
    }

    /**
     * When the last member leaves, the storage is deleted. Also when the last member dies.
     */
    public static void sharedEmptyStorageIsDeleted(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);
        SharedStorageActions.toggle(player, a, b);
        UUID storage = a.sharedStorage().orElseThrow();
        SharedStorages data = SharedStorages.of(helper.getLevel());

        b.leaveSharedStorage();
        helper.assertTrue(data.contains(storage), "The storage should stay while A is a member");

        a.leaveSharedStorage();
        helper.assertTrue(!data.contains(storage), "The storage should be deleted with its last member");
        helper.assertTrue(links(helper, a).size() == 1, "The golem that left keeps its own copy of the links, has " + links(helper, a));

        // Death of the last member deletes the storage as well
        GolemEntity c = storageGolem(helper, C_POS, List.of(link(helper, OTHER_POS, ContainerRole.SORTED)), player);
        GolemEntity d = storageGolem(helper, new BlockPos(2, 2, 4), List.of(), player);
        SharedStorageActions.toggle(player, c, d);
        UUID second = c.sharedStorage().orElseThrow();
        d.leaveSharedStorage();
        c.kill(helper.getLevel());
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(!data.contains(second), "The storage should be deleted when its last member dies");
            helper.succeed();
        });
    }

    /**
     * A placed golem whose storage was deleted while its item was picked up falls back to its own copy of the links, and is not a member.
     */
    public static void sharedPlacedAfterDeleteFallsBackToCopy(GameTestHelper helper) {
        buildFloor(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);
        SharedStorageActions.toggle(player, a, b);
        UUID storage = a.sharedStorage().orElseThrow();

        helper.assertTrue(StylusItem.pickUp(player, a), "The member should be picked up");
        SharedStorages.of(helper.getLevel()).removeMember(storage, b.getUUID());
        SharedStorages.of(helper.getLevel()).removeMember(storage, a.getUUID());
        helper.assertTrue(!SharedStorages.of(helper.getLevel()).contains(storage), "The storage should be gone");

        GolemEntity placed = placeGolemItem(helper, player, golemItemInInventory(player));
        helper.assertTrue(placed != null, "The item should place one golem");
        helper.assertTrue(placed != null && placed.sharedStorage().isEmpty(), "A deleted storage should not be joined");
        helper.assertTrue(placed != null && links(helper, placed).size() == 1, "The placed golem should keep its own links, has " + (placed == null ? "none" : links(helper, placed)));
        helper.succeed();
    }

    /**
     * The menu of a member is synced after an edit through another member: the snapshot changes, so a sync is needed, and nothing changes
     * after that until the next edit.
     */
    public static void sharedMenuDataUpdatesAfterEditThroughOtherMember(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);
        SharedStorageActions.toggle(player, a, b);
        ServerLevel level = helper.getLevel();

        GolemMenu.SharedSnapshot sent = GolemMenu.sharedSnapshot(a, level);
        helper.assertTrue(!GolemMenu.sharedSyncNeeded(sent, GolemMenu.sharedSnapshot(a, level)), "Nothing changed, so no sync should be needed");

        b.updateWorkplace(workplace -> workplace.withLinks(List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED))));
        GolemMenu.SharedSnapshot now = GolemMenu.sharedSnapshot(a, level);
        helper.assertTrue(GolemMenu.sharedSyncNeeded(sent, now), "An edit through B should make A's menu sync");
        helper.assertTrue(!GolemMenu.sharedSyncNeeded(now, GolemMenu.sharedSnapshot(a, level)), "After the sync nothing changed again");

        helper.assertTrue(links(helper, a).size() == 2, "A's menu data should show the links B added, shows " + links(helper, a));
        helper.succeed();
    }

    /**
     * The job tab's leave button: the golem found for the player disconnects, keeps its links, and the storage keeps the other member.
     */
    public static void sharedLeaveButtonAction(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);
        SharedStorageActions.toggle(player, a, b);
        UUID storage = a.sharedStorage().orElseThrow();
        player.setPos(Vec3.atCenterOf(helper.absolutePos(B_POS)));

        Optional<GolemEntity> found = GolemCommands.findOwnedGolem(player, b.getId());
        helper.assertTrue(found.isPresent(), "The owned member should be found for the button");
        helper.assertTrue(found.isPresent() && GolemCommands.leaveSharedStorage(player, found.get()), "The button should leave");
        helper.assertTrue(b.sharedStorage().isEmpty(), "B should no longer be a member");
        helper.assertTrue(links(helper, b).size() == 2, "B should keep its links, has " + links(helper, b));
        helper.assertTrue(members(helper, storage).equals(List.of(a.getUUID())), "Only A should be listed, is " + members(helper, storage));
        helper.succeed();
    }

    /**
     * The links of a member whose links belong to another dimension are inactive: it reads no links and cannot change them, and the stored
     * links stay. A check on the golem's dimension is used, since the test has only one dimension.
     */
    public static void sharedOtherDimensionMemberDoesNotTouchContainers(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ServerLevel level = helper.getLevel();
        GolemEntity a = storageGolem(helper, A_POS, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED)), player);
        GolemEntity b = storageGolem(helper, B_POS, List.of(), player);
        SharedStorageActions.toggle(player, a, b);
        UUID storage = a.sharedStorage().orElseThrow();

        // The storage's links belong to the nether, so the member in the overworld has inactive links
        b.setLinkDimension(Level.NETHER);
        helper.assertTrue(!b.linksActive(), "Links of another dimension should be inactive");
        helper.assertTrue(links(helper, b).isEmpty(), "Inactive links should read as none, read " + links(helper, b));

        b.updateWorkplace(current -> current.withLinks(List.of()));
        helper.assertTrue(SharedStorages.of(level).links(storage).orElse(List.of()).size() == 2, "An inactive member must not change the storage's links");
        helper.assertTrue(b.linkDimension() != null && b.linkDimension().equals(Level.NETHER), "The links keep their dimension");

        // A golem with links of its own: the same rule, without a storage
        GolemEntity plain = storageGolem(helper, C_POS, List.of(link(helper, OTHER_POS, ContainerRole.SORTED)), player);
        plain.setLinkDimension(Level.NETHER);
        helper.assertTrue(!plain.linksActive() && links(helper, plain).isEmpty(), "An unshared golem's links should be inactive in another dimension");
        plain.updateWorkplace(current -> current.withLinks(List.of()));
        helper.assertTrue(plain.resolvedWorkplace(level).orElseThrow().links().size() == 1, "An unshared golem keeps its links while they are inactive");

        // Links back in their own dimension are active again
        plain.setLinkDimension(level.dimension());
        helper.assertTrue(plain.linksActive() && links(helper, plain).size() == 1, "Links in their own dimension should be active");
        helper.succeed();
    }

    /**
     * A reservation of a golem that died expires within its time: the container is reserved until then, and free afterwards.
     */
    public static void reservationOfDeadGolemExpires(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), A_POS);
        BlockPos container = helper.absolutePos(CATCH_ALL_POS);
        UUID other = UUID.randomUUID();
        helper.assertTrue(WorkReservations.tryReserve(level, container, golem.getUUID(), 40), "The golem should reserve the container");

        golem.kill(level);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(WorkReservations.isReservedByOther(level, container, other), "The reservation should hold while it is valid");
        });
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(!WorkReservations.isReservedByOther(level, container, other), "A reservation of a dead golem should expire");
            helper.succeed();
        });
    }

    /**
     * The saved form of the storages encodes and decodes with its codec, keeping links, members and dimension.
     */
    public static void sharedStorageCodecRoundTrip(GameTestHelper helper) {
        SharedStorages data = new SharedStorages();
        UUID storage = UUID.randomUUID();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        List<ContainerLink> links = List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL), link(helper, SORTED_POS, ContainerRole.SORTED));
        data.create(storage, Level.NETHER, links, first);
        data.addMember(storage, second);

        Tag encoded = SharedStorages.CODEC.encodeStart(NbtOps.INSTANCE, data).result().orElseThrow();
        SharedStorages decoded = SharedStorages.CODEC.parse(NbtOps.INSTANCE, encoded).result().orElseThrow();

        helper.assertTrue(decoded.links(storage).orElse(List.of()).equals(links), "The links should survive a codec round trip, are " + decoded.links(storage));
        helper.assertTrue(decoded.members(storage).size() == 2 && decoded.members(storage).containsAll(List.of(first, second)),
                "The members should survive a codec round trip, are " + decoded.members(storage));
        helper.assertTrue(Level.NETHER.equals(decoded.dimension(storage).orElse(null)), "The dimension should survive a codec round trip");
        helper.succeed();
    }

    /**
     * Data saved without a member list or dimension, as before they existed, loads: the storage is kept with no members, in the overworld.
     */
    public static void sharedStorageCodecLoadsOldFormat(GameTestHelper helper) {
        SharedStorages data = new SharedStorages();
        UUID storage = UUID.randomUUID();
        data.create(storage, Level.NETHER, List.of(link(helper, CATCH_ALL_POS, ContainerRole.CATCH_ALL)), UUID.randomUUID());
        Tag encoded = SharedStorages.CODEC.encodeStart(NbtOps.INSTANCE, data).result().orElseThrow();
        for (Tag entry : ((ListTag) encoded)) {
            CompoundTag compound = (CompoundTag) entry;
            compound.remove("members");
            compound.remove("dimension");
        }

        SharedStorages loaded = SharedStorages.CODEC.parse(NbtOps.INSTANCE, encoded).result().orElseThrow();
        helper.assertTrue(loaded.contains(storage), "The old storage should still load");
        helper.assertTrue(loaded.members(storage).isEmpty(), "An old storage has no members, has " + loaded.members(storage));
        helper.assertTrue(Level.OVERWORLD.equals(loaded.dimension(storage).orElse(null)), "An old storage is in the overworld");
        helper.assertTrue(loaded.links(storage).orElse(List.of()).size() == 1, "The old storage keeps its links");
        helper.succeed();
    }

    // Helpers

    private static void buildFloor(GameTestHelper helper) {
        for (int x = 0; x <= 7; x++) {
            for (int z = 0; z <= 7; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    private static ContainerLink link(GameTestHelper helper, BlockPos rel, ContainerRole role) {
        return new ContainerLink(helper.absolutePos(rel), Direction.UP, role);
    }

    /**
     * A storage golem owned by the player, with the given links on its own copy.
     */
    private static GolemEntity storageGolem(GameTestHelper helper, BlockPos rel, List<ContainerLink> links, ServerPlayer owner) {
        ServerLevel level = helper.getLevel();
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), rel);
        golem.setSpec(GolemSpec.of(GolemMaterialRegistry.WOOD).withJob(PrincipiaMagicaRegistries.GOLEM_JOB.get(StorageJob.KEY).orElseThrow(), null));
        golem.setOwnerUUID(owner.getUUID());
        golem.setAnchor(GlobalPos.of(level.dimension(), helper.absolutePos(rel)));
        golem.updateWorkplace(workplace -> workplace.withLinks(links).markInitialized());
        return golem;
    }

    /**
     * @return the container links the golem works with: the storage's for a member, its own otherwise
     */
    private static List<ContainerLink> links(GameTestHelper helper, GolemEntity golem) {
        return golem.getWorkplace(helper.getLevel()).orElseThrow().links();
    }

    private static List<UUID> members(GameTestHelper helper, UUID storage) {
        return SharedStorages.of(helper.getLevel()).members(storage);
    }

    private static ItemStack golemItemInInventory(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(ItemRegistry.GOLEM.get())) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * Places the golem item on the floor and returns the placed golem, or null if none was placed.
     */
    private static GolemEntity placeGolemItem(GameTestHelper helper, ServerPlayer player, ItemStack golemItem) {
        if (golemItem.isEmpty()) {
            return null;
        }

        BlockPos clicked = helper.absolutePos(PLACE_POS);
        player.setItemInHand(InteractionHand.MAIN_HAND, golemItem);
        golemItem.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(clicked), Direction.UP, clicked, false)));

        List<GolemEntity> placed = helper.getLevel().getEntitiesOfClass(GolemEntity.class, new AABB(clicked.above()).inflate(2));
        return placed.size() == 1 ? placed.getFirst() : null;
    }

    private static int count(GameTestHelper helper, BlockPos rel, net.minecraft.world.item.Item item) {
        Container container = ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(rel));
        int count = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (container.getItem(slot).is(item)) {
                count += container.getItem(slot).getCount();
            }
        }
        return count;
    }

    private static int carried(GolemEntity golem) {
        int count = 0;
        for (int slot = 0; slot < golem.carrySlotCount(); slot++) {
            ItemStack stack = golem.getCarriedSlot(slot);
            if (stack.is(Items.COBBLESTONE)) {
                count += stack.getCount();
            }
        }
        return count;
    }
}
