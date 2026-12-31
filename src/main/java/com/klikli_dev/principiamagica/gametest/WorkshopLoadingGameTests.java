// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.LenientLists;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftClaim;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSettings;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of loading saves with unreadable entries: an entry that does not load is dropped alone, with one log line, and the rest of its list, its
 * workshop or storage, and all other workshops and storages still load. The saves are encoded for real and then edited to name what a removed mod
 * would leave behind.
 */
public class WorkshopLoadingGameTests {

    private static final String UNKNOWN = "nosuchmod:gone";

    private static CompoundTag find(ListTag entries, Tag id) {
        for (Tag entry : entries) {
            if (((CompoundTag) entry).get("id").equals(id)) {
                return (CompoundTag) entry;
            }
        }
        throw new IllegalStateException("No saved entry has the id");
    }

    private static CompoundTag firstOf(CompoundTag owner, String list) {
        return (CompoundTag) ((ListTag) owner.get(list)).get(0);
    }

    /**
     * A save with a workshop holding an unknown order item, an unknown finished order item, an unknown part kind, and an unknown favourite; the workshop
     * keeps its other parts, orders and favourites. The second workshop is whole; the third has an id that cannot be read, and is dropped alone.
     * Nothing else of the save changes.
     */
    public static void workshopsDropOnlyTheUnreadableEntries(GameTestHelper helper) {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID third = UUID.randomUUID();
        WorkshopPart shelfA = new WorkshopPart(new BlockPos(1, 2, 3), PartKind.SHELF);
        WorkshopPart shelfB = new WorkshopPart(new BlockPos(5, 2, 3), PartKind.SHELF);
        Order kept = new Order(UUID.randomUUID(), new ItemStack(Items.GLASS), 2, 0, Optional.empty(), Optional.empty(), 0L, false);
        Order lost = new Order(UUID.randomUUID(), new ItemStack(Items.STONE), 2, 0, Optional.empty(), Optional.empty(), 0L, false);
        Order finished = new Order(UUID.randomUUID(), new ItemStack(Items.STONE), 1, 1, Optional.empty(), Optional.empty(), 0L, false);
        WorkshopSettings settings = new WorkshopSettings(Optional.empty(), true, List.of(new ItemStack(Items.GLASS), new ItemStack(Items.STONE)), Optional.empty());
        Workshop one = new Workshop(first, Optional.empty(), List.of(), List.of(), List.of(shelfA, shelfB), List.of(lost, kept), Optional.empty(), List.of(),
                List.of(finished), settings, Optional.empty(), 0, false);

        Workshops data = new Workshops();
        data.put(one);
        data.put(Workshop.empty(second));
        data.put(Workshop.empty(third));
        CompoundTag root = (CompoundTag) Workshops.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        ListTag workshops = (ListTag) root.get("workshops");

        CompoundTag firstSaved = (CompoundTag) workshops.get(0);
        ((CompoundTag) ((ListTag) firstSaved.get("parts")).get(1)).put("kind", StringTag.valueOf("nosuchkind"));
        ((CompoundTag) ((CompoundTag) ((ListTag) firstSaved.get("orders")).get(0)).get("result")).put("id", StringTag.valueOf(UNKNOWN));
        ((CompoundTag) ((CompoundTag) ((ListTag) firstSaved.get("finished")).get(0)).get("result")).put("id", StringTag.valueOf(UNKNOWN));
        CompoundTag savedSettings = (CompoundTag) firstSaved.get("settings");
        ((CompoundTag) ((ListTag) savedSettings.get("favourites")).get(1)).put("id", StringTag.valueOf(UNKNOWN));
        ((CompoundTag) workshops.get(2)).put("id", StringTag.valueOf("not-a-uuid"));

        int before = LenientLists.dropped();
        Workshops back = Workshops.CODEC.parse(NbtOps.INSTANCE, root).getOrThrow();

        helper.assertTrue(back.all().size() == 2, "Two workshops load, the unreadable one is dropped: " + back.all().size());
        Workshop loaded = back.get(first).orElseThrow(() -> new IllegalStateException("The first workshop must load"));
        helper.assertTrue(loaded.parts().equals(List.of(shelfA)), "Only the part of an unknown kind is dropped");
        helper.assertTrue(loaded.orders().equals(List.of(kept)), "Only the order of an unknown item is dropped");
        helper.assertTrue(loaded.finished().isEmpty(), "Only the finished order of an unknown item is dropped");
        helper.assertTrue(loaded.settings().favourites().size() == 1
                        && ItemStack.isSameItemSameComponents(loaded.settings().favourites().get(0), new ItemStack(Items.GLASS)),
                "Only the favourite of an unknown item is dropped");
        helper.assertTrue(back.get(second).isPresent(), "The workshop after a damaged one still loads");
        helper.assertTrue(LenientLists.dropped() - before == 5, "Each dropped entry is counted once: " + (LenientLists.dropped() - before));
        helper.succeed();
    }

    /**
     * A save of storages: one storage with a link and a claim that do not load keeps its other link, and loses only the claim; one storage whose id
     * cannot be read is dropped alone; a whole storage is kept as it was.
     */
    public static void sharedStoragesDropOnlyTheUnreadableEntries(GameTestHelper helper) {
        UUID storageA = UUID.randomUUID();
        UUID storageB = UUID.randomUUID();
        UUID storageC = UUID.randomUUID();
        UUID memberA = UUID.randomUUID();
        UUID memberB = UUID.randomUUID();
        UUID memberC = UUID.randomUUID();
        ContainerLink linkOne = new ContainerLink(new BlockPos(1, 2, 3), Direction.UP, ContainerRole.BOTH);
        ContainerLink linkTwo = new ContainerLink(new BlockPos(4, 2, 3), Direction.UP, ContainerRole.BOTH);
        ResourceKey<Level> overworld = Level.OVERWORLD;

        SharedStorages data = new SharedStorages();
        data.create(storageA, overworld, List.of(linkOne, linkTwo), memberA);
        data.setClaim(storageA, memberA, new CraftClaim(new CraftPurpose.Stock(new BlockPos(1, 2, 3)), new ItemStack(Items.GLASS), 3));
        data.create(storageB, overworld, List.of(linkOne), memberB);
        data.create(storageC, overworld, List.of(linkTwo), memberC);

        ListTag root = (ListTag) SharedStorages.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        Tag idA = UUIDUtil.CODEC.encodeStart(NbtOps.INSTANCE, storageA).getOrThrow();
        Tag idB = UUIDUtil.CODEC.encodeStart(NbtOps.INSTANCE, storageB).getOrThrow();

        CompoundTag entryA = find(root, idA);
        ((CompoundTag) ((ListTag) entryA.get("links")).get(1)).put("role", StringTag.valueOf("nonsense"));
        ((CompoundTag) ((CompoundTag) firstOf(entryA, "claims")).get("claim")).put("result", StringTag.valueOf(UNKNOWN));
        find(root, idB).put("id", StringTag.valueOf("not-a-uuid"));

        int before = LenientLists.dropped();
        Codec<SharedStorages> codec = SharedStorages.CODEC;
        SharedStorages back = codec.parse(NbtOps.INSTANCE, root).getOrThrow();

        helper.assertTrue(back.contains(storageA), "The damaged storage still loads");
        helper.assertTrue(back.links(storageA).orElseThrow().equals(List.of(linkOne)), "Only the link that does not load is dropped");
        helper.assertTrue(back.claims(storageA).isEmpty(), "Only the claim that does not load is dropped");
        helper.assertTrue(!back.contains(storageB), "A storage whose id cannot be read is dropped alone");
        helper.assertTrue(back.links(storageC).orElseThrow().equals(List.of(linkTwo)), "The storage after the damaged ones still loads");
        helper.assertTrue(LenientLists.dropped() - before == 3, "Each dropped entry is counted once: " + (LenientLists.dropped() - before));
        helper.succeed();
    }
}
