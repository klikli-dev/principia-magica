// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.LenientLists;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipes;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Loads hand-written NBT in the exact shape the older codecs wrote, not NBT built by the current codecs: the saved workshop with old furnace side
 * presets and fuel targets, old batches with the saved state and progress counters, old digests without interruption notices, an old recipe tablet
 * with its time limit, and an old lone golem's own batch. The saves are read through the codec the saved data uses and through the entity load path.
 */
public class MachineLegacySaveGameTests {

    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos CHEST_POS = new BlockPos(4, 2, 0);
    private static final BlockPos FURNACE_POS = new BlockPos(6, 2, 0);

    private static int[] uuidInts(UUID id) {
        long most = id.getMostSignificantBits();
        long least = id.getLeastSignificantBits();
        return new int[]{(int) (most >> 32), (int) most, (int) (least >> 32), (int) least};
    }

    private static void putUuid(CompoundTag tag, String key, UUID id) {
        tag.putIntArray(key, uuidInts(id));
    }

    private static void putPos(CompoundTag tag, String key, BlockPos pos) {
        tag.putIntArray(key, new int[]{pos.getX(), pos.getY(), pos.getZ()});
    }

    private static CompoundTag globalPos(ServerLevel level, BlockPos pos) {
        CompoundTag tag = new CompoundTag();
        tag.putString("dimension", level.dimension().identifier().toString());
        putPos(tag, "pos", pos);
        return tag;
    }

    private static CompoundTag stack(Item item, int count) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", BuiltInRegistries.ITEM.getKey(item).toString());
        tag.putInt("count", count);
        return tag;
    }

    private static CompoundTag machineRecipe(String block, Item input, Item output, Optional<Integer> timeLimit) {
        CompoundTag recipe = new CompoundTag();
        recipe.putString("block", block);
        ListTag inputs = new ListTag();
        CompoundTag entry = new CompoundTag();
        entry.put("item", stack(input, 1));
        entry.putInt("count", 1);
        inputs.add(entry);
        recipe.put("inputs", inputs);
        recipe.put("output", stack(output, 1));
        timeLimit.ifPresent(seconds -> recipe.putInt("time_limit", seconds));
        return recipe;
    }

    /**
     * A machine batch as the old codec wrote it, with its saved state ordinal and progress counters. The forge purpose is the old map form, the
     * state is the old enum ordinal: 0 running, 1 stuck.
     */
    private static CompoundTag oldBatch(UUID workshop, ServerLevel level, BlockPos machine, BlockPos container, String block, Item input,
                                        Item output, int timeLimit, int crafts, int collected, long loadedTicks, long progressAt, int state) {
        CompoundTag batch = new CompoundTag();
        putUuid(batch, "workshop", workshop);
        batch.put("machine", globalPos(level, machine));
        CompoundTag purpose = new CompoundTag();
        putPos(purpose, "container", container);
        purpose.putInt("start", 0);
        purpose.putBoolean("self", false);
        batch.put("purpose", purpose);
        batch.put("recipe", machineRecipe(block, input, output, Optional.of(timeLimit)));
        batch.putInt("crafts", crafts);
        batch.putInt("collected", collected);
        batch.putLong("loaded_ticks", loadedTicks);
        batch.putLong("progress_at", progressAt);
        batch.putInt("state", state);
        batch.putInt("seen", 0);
        return batch;
    }

    /**
     * A machine part as the old codec wrote it: the vanilla furnace preset put ingredients on top, results on the bottom and fuel on every horizontal
     * side, and the machine could carry a fuel target.
     */
    private static CompoundTag oldFurnacePart(BlockPos pos) {
        CompoundTag machine = new CompoundTag();
        machine.putString("block", "minecraft:furnace");
        CompoundTag sides = new CompoundTag();
        sides.putString("up", "input");
        sides.putString("down", "output");
        sides.putString("north", "fuel");
        sides.putString("south", "fuel");
        sides.putString("east", "fuel");
        sides.putString("west", "fuel");
        machine.put("sides", sides);
        CompoundTag fuel = new CompoundTag();
        fuel.putString("item", "minecraft:coal");
        fuel.putInt("amount", 4);
        machine.put("fuel", fuel);
        CompoundTag part = new CompoundTag();
        putPos(part, "pos", pos);
        part.putString("kind", "machine");
        part.put("machine", machine);
        return part;
    }

    private static CompoundTag oldWorkshop(UUID id, ServerLevel level, BlockPos board, List<BlockPos> chests, List<UUID> members,
                                           List<BlockPos> machinePositions) {
        CompoundTag workshop = new CompoundTag();
        putUuid(workshop, "id", id);
        workshop.put("board", globalPos(level, board));
        ListTag links = new ListTag();
        for (BlockPos chest : chests) {
            CompoundTag link = new CompoundTag();
            putPos(link, "pos", chest);
            link.putString("side", "up");
            link.putString("role", "both");
            links.add(link);
        }
        workshop.put("links", links);
        ListTag memberList = new ListTag();
        for (UUID member : members) {
            memberList.add(new IntArrayTag(uuidInts(member)));
        }
        workshop.put("members", memberList);
        ListTag parts = new ListTag();
        for (BlockPos machine : machinePositions) {
            parts.add(oldFurnacePart(machine));
        }
        workshop.put("parts", parts);
        workshop.put("orders", new ListTag());
        workshop.put("stock_order", new ListTag());
        workshop.put("stock_targets", new ListTag());
        workshop.put("finished", new ListTag());
        CompoundTag settings = new CompoundTag();
        settings.putBoolean("orders_first", true);
        settings.put("favourites", new ListTag());
        workshop.put("settings", settings);
        workshop.putInt("research", 0);
        workshop.putBoolean("had_silo", false);
        return workshop;
    }

    private static CompoundTag oldRoot(ServerLevel level, List<CompoundTag> workshops, List<CompoundTag> batches) {
        CompoundTag root = new CompoundTag();
        ListTag workshopList = new ListTag();
        workshops.forEach(workshopList::add);
        root.put("workshops", workshopList);
        ListTag batchList = new ListTag();
        batches.forEach(batchList::add);
        root.put("batches", batchList);
        root.put("craftables", new ListTag());
        root.put("digests", new ListTag());
        root.put("records", new ListTag());
        root.put("productions", new ListTag());
        root.put("claims", new ListTag());
        root.put("spots", new ListTag());
        root.put("used_board_tokens", new ListTag());
        root.put("migrated_storages", new ListTag());
        return root;
    }

    /**
     * A hand-written old save with an old workshop, an old furnace preset, an old stuck batch and an old running batch with a time limit and old
     * progress counters, plus one unreadable batch, and an old digest without interruption notices. The machine keeps its input and output marks, the
     * fuel sides become ANY, the fuel target is ignored; only the unreadable batch drops; the stuck batch starts its timer anew while the running batch
     * keeps its progress and is not interrupted at once on load.
     */
    public static void oldWorkshopSaveLoadsAndShowsOldFormats(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID workshopId = UUID.randomUUID();
        UUID memberId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chest = helper.absolutePos(CHEST_POS);
        BlockPos furnace = helper.absolutePos(FURNACE_POS);
        BlockPos farFurnace = helper.absolutePos(new BlockPos(6, 2, 2));
        CompoundTag workshop = oldWorkshop(workshopId, level, board, List.of(chest), List.of(memberId), List.of(furnace));
        ListTag batches = new ListTag();
        batches.add(oldBatch(workshopId, level, furnace, chest, "minecraft:furnace", Items.SAND, Items.GLASS, 5, 1, 0, 400L, 0L, 1));
        batches.add(oldBatch(workshopId, level, farFurnace, chest, "minecraft:furnace", Items.SAND, Items.GLASS, 5, 2, 0, 60L, 0L, 0));
        CompoundTag broken = oldBatch(workshopId, level, farFurnace.north(), chest, "minecraft:furnace", Items.SAND, Items.GLASS, 5, 1, 0, 0L, 0L, 0);
        ((CompoundTag) ((CompoundTag) ((ListTag) ((CompoundTag) broken.get("recipe")).get("inputs")).get(0)).get("item")).putString("id", "nosuchmod:gone");
        batches.add(broken);
        CompoundTag root = oldRoot(level, List.of(workshop), List.of());
        root.put("batches", batches);
        ListTag digests = new ListTag();
        CompoundTag digest = new CompoundTag();
        putUuid(digest, "player", playerId);
        CompoundTag counts = new CompoundTag();
        counts.putInt("done", 2);
        counts.putInt("stuck", 1);
        counts.putInt("pickup", 0);
        counts.putInt("gaveUp", 0);
        counts.put("chest", new IntArrayTag(new int[]{0, 0, 0}));
        digest.put("digest", counts);
        digests.add(digest);
        root.put("digests", digests);

        int droppedBefore = LenientLists.dropped();
        Workshops loaded = Workshops.CODEC.parse(NbtOps.INSTANCE, root).getOrThrow();
        Workshop found = loaded.get(workshopId).orElseThrow(() -> new IllegalStateException("The old workshop must load"));
        helper.assertTrue(found.board().equals(Optional.of(GlobalPos.of(level.dimension(), board))), "The old board loads, it is " + found.board());
        Machine machine = found.partAt(furnace).flatMap(WorkshopPart::machine).orElseThrow();
        helper.assertTrue(machine.sideOf(Direction.UP) == MachineSide.INPUT && machine.sideOf(Direction.DOWN) == MachineSide.OUTPUT,
                "The old furnace input and output marks are kept, they are " + machine.sides());
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.assertTrue(machine.sideOf(side) == MachineSide.ANY, "The old fuel mark on " + side + " becomes ANY, it is " + machine.sideOf(side));
        }
        helper.assertTrue(machine.sides().size() == 2, "Only the input and output marks remain, there are " + machine.sides().size());
        helper.assertTrue(loaded.batchAt(GlobalPos.of(level.dimension(), furnace)).map(batch -> batch.loadedTicks() == 0L && batch.progressAt() == 0L
                && batch.recipe().timeLimit().equals(Optional.of(5))).orElse(false), "The old stuck batch loads waiting with a fresh timer and its limit");
        MachineBatch running = loaded.batchAt(GlobalPos.of(level.dimension(), farFurnace)).orElseThrow();
        helper.assertTrue(running.loadedTicks() == 60L && running.progressAt() == 0L && !MachineBatches.limitExceeded(running),
                "The old running batch keeps its progress and is not interrupted at once on load, it is " + running);
        helper.assertTrue(loaded.batchAt(GlobalPos.of(level.dimension(), farFurnace.north())).isEmpty(), "The unreadable batch is dropped alone");
        helper.assertTrue(LenientLists.dropped() - droppedBefore == 1, "Only the unreadable batch is counted as dropped, count "
                + (LenientLists.dropped() - droppedBefore));
        Optional<Workshops.Digest> loadedDigest = loaded.takeDigest(playerId);
        helper.assertTrue(loadedDigest.isPresent() && loadedDigest.get().done() == 2 && loadedDigest.get().stuck() == 1
                && loadedDigest.get().interrupted().isEmpty(), "The old digest without interruption notices loads, it is " + loadedDigest);
        helper.succeed();
    }

    /**
     * An old recipe tablet item with its time limit reads and writes through the item component codec. The NBT literal is the old component form,
     * not one built by the current codec.
     */
    public static void oldTabletItemKeepsItsTimeLimit(GameTestHelper helper) {
        CompoundTag tablet = new CompoundTag();
        tablet.putString("id", "principiamagica:recipe_tablet");
        tablet.putInt("count", 1);
        CompoundTag components = new CompoundTag();
        components.put("principiamagica:recipe_machine", machineRecipe("minecraft:furnace", Items.SAND, Items.GLASS, Optional.of(30)));
        tablet.put("components", components);
        ItemStack stack = ItemStack.CODEC.parse(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), tablet).getOrThrow();
        MachineRecipe recipe = RecipeTabletItem.machineOf(stack).orElseThrow(() -> new IllegalStateException("The old tablet component must load"));
        helper.assertTrue(recipe.timeLimit().equals(Optional.of(30)), "The old tablet's time limit loads, it is " + recipe.timeLimit());
        helper.assertTrue(MachineRecipes.problem(recipe).isEmpty(), "The old tablet recipe is valid");
        helper.succeed();
    }

    /**
     * An old workshop save with the furnace preset marks drives a real charcoal order: logs go into the furnace's top input and never into the fuel
     * slot, and the fuel coal is left alone by the golems. The workshop is read from the old NBT root through the saved data codec, then the live
     * golem works with it.
     */
    public static void oldFurnacePresetMarksKeepLogsOutOfFuelSlot(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.CHARCOAL}, 0), new ItemStack(Items.OAK_LOG, 4));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        MachineRecipe charcoal = new MachineRecipe(Identifier.fromNamespaceAndPath("minecraft", "furnace"),
                List.of(new MachineRecipe.Input(new ItemStack(Items.OAK_LOG), 1)), new ItemStack(Items.CHARCOAL), Optional.empty(), Optional.empty());
        GolemEntity golem = WorkshopNoFuelGameTests.golemWith(helper, WorkshopNoFuelGameTests.GOLEM_POS, links, charcoal);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopMachineGameTests.placeFurnace(helper, FURNACE_POS);
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) level.getBlockEntity(helper.absolutePos(FURNACE_POS));
        furnace.setItem(1, new ItemStack(Items.COAL, 1));

        UUID workshopId = UUID.randomUUID();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos chest = helper.absolutePos(CHEST_POS);
        BlockPos machinePos = helper.absolutePos(FURNACE_POS);
        CompoundTag workshopTag = oldWorkshop(workshopId, level, board, List.of(chest), List.of(golem.getUUID()), List.of(machinePos));
        putUuid(workshopTag, "owner", player.getUUID());
        CompoundTag root = oldRoot(level, List.of(workshopTag), List.of());
        Workshops loaded = Workshops.CODEC.parse(NbtOps.INSTANCE, root).getOrThrow();
        Workshops.of(level).put(loaded.get(workshopId).orElseThrow());
        golem.attachWorkshop(workshopId);

        UUID order = WorkshopOrders.place(level, workshopId, new ItemStack(Items.CHARCOAL), 4, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();
        helper.onEachTick(() -> {
            AbstractFurnaceBlockEntity found = (AbstractFurnaceBlockEntity) level.getBlockEntity(machinePos);
            helper.assertTrue(!found.getItem(1).is(Items.OAK_LOG), "No log goes into the fuel slot, it holds " + found.getItem(1));
            helper.assertTrue(!found.getItem(0).is(Items.COAL) && !found.getItem(2).is(Items.COAL),
                    "The coal stays in the fuel slot or is burnt, the furnace holds " + found.getItem(0) + " / " + found.getItem(1) + " / " + found.getItem(2));
            int logs = CraftingGameTests.countIn(helper, CHEST_POS, Items.OAK_LOG) + CraftingGameTests.countPouch(golem, Items.OAK_LOG)
                    + (found.getItem(0).is(Items.OAK_LOG) ? found.getItem(0).getCount() : 0)
                    + (found.getItem(2).is(Items.OAK_LOG) ? found.getItem(2).getCount() : 0);
            int charcoalFound = CraftingGameTests.countIn(helper, CHEST_POS, Items.CHARCOAL) + CraftingGameTests.countPouch(golem, Items.CHARCOAL)
                    + (found.getItem(0).is(Items.CHARCOAL) ? found.getItem(0).getCount() : 0)
                    + (found.getItem(2).is(Items.CHARCOAL) ? found.getItem(2).getCount() : 0)
                    + player.getInventory().countItem(Items.CHARCOAL);
            helper.assertTrue(logs + charcoalFound == 4, "Logs and charcoal add up to four: " + logs + " logs, " + charcoalFound + " charcoal");
        });
        helper.runAfterDelay(1600, () -> {
            Workshop current = Workshops.of(level).get(workshopId).orElseThrow();
            Order found = current.order(order).or(() -> current.finishedOrder(order)).orElseThrow();
            helper.assertTrue(found.finished(), "The charcoal order finishes with the old furnace marks, it is " + found);
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.CHARCOAL) == 4, "Four charcoal are delivered, the chest holds "
                    + CraftingGameTests.countIn(helper, CHEST_POS, Items.CHARCOAL));
            helper.succeed();
        });
    }

    /**
     * An old lone golem with a stuck own batch and a workstation that differs from the batch's machine, or whose machine is gone, releases the batch
     * on its first reconcile after loading. The old batch is hand-written NBT with the old state field; the entity loads through the real entity load
     * path.
     */
    public static void oldOwnBatchReleasesWhenMachineDiffersOrIsGone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StorageGameTests.buildFloor(helper);
        ItemStack tablet = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        helper.assertTrue(RecipeTabletItem.writeMachine(tablet, new MachineRecipe(
                Identifier.fromNamespaceAndPath("minecraft", "furnace"),
                List.of(new MachineRecipe.Input(new ItemStack(Items.RAW_IRON), 1)), new ItemStack(Items.IRON_INGOT), Optional.empty(), Optional.empty())),
                "The lone golem's tablet is written");
        GolemEntity original = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), tablet);
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        original.saveWithoutId(output);
        CompoundTag saved = output.buildResult();
        saved.remove("OwnBatch");
        double x = original.getX();
        double y = original.getY();
        double z = original.getZ();
        original.discard();

        BlockPos batchMachine = helper.absolutePos(FURNACE_POS);
        BlockPos differingStation = helper.absolutePos(new BlockPos(0, 2, 2));
        CompoundTag differs = saved.copy();
        putPos(differs, "Workstation", differingStation);
        differs.put("OwnBatch", oldBatch(original.getUUID(), level, batchMachine, differingStation, "minecraft:furnace", Items.RAW_IRON, Items.IRON_INGOT, 5, 1, 0, 400L, 0L, 1));
        GolemEntity loadedDiffers = EntityTypeRegistry.GOLEM.get().create(level, EntitySpawnReason.LOAD);
        helper.assertTrue(loadedDiffers != null, "The golem is created for loading");
        loadedDiffers.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), differs));
        helper.assertTrue(loadedDiffers.getOwnBatch() != null, "The old own batch loads");
        helper.assertTrue(loadedDiffers.getOwnBatch().loadedTicks() == 0L && loadedDiffers.getOwnBatch().progressAt() == 0L,
                "The old stuck own batch starts its timer anew, it is " + loadedDiffers.getOwnBatch());
        loadedDiffers.snapTo(x, y, z, original.getYRot(), original.getXRot());
        level.addFreshEntity(loadedDiffers);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(loadedDiffers.getOwnBatch() == null, "An own batch whose workstation differs is released on reconcile");
            helper.assertTrue(!MachineBatches.ownBatchByOther(level, GlobalPos.of(level.dimension(), batchMachine), UUID.randomUUID()),
                    "The released machine is free");
            loadedDiffers.discard();
            CompoundTag gone = saved.copy();
            putPos(gone, "Workstation", batchMachine);
            gone.put("OwnBatch", oldBatch(original.getUUID(), level, batchMachine, differingStation, "minecraft:furnace", Items.RAW_IRON, Items.IRON_INGOT, 5, 1, 0, 400L, 0L, 1));
            GolemEntity loadedGone = EntityTypeRegistry.GOLEM.get().create(level, EntitySpawnReason.LOAD);
            helper.assertTrue(loadedGone != null, "The golem is created for loading");
            loadedGone.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), gone));
            helper.assertTrue(loadedGone.getOwnBatch() != null, "The old own batch with a gone machine loads");
            loadedGone.snapTo(x, y, z, original.getYRot(), original.getXRot());
            level.addFreshEntity(loadedGone);
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(loadedGone.getOwnBatch() == null, "An own batch whose machine is gone is released on reconcile");
                helper.assertTrue(!MachineBatches.ownBatchByOther(level, GlobalPos.of(level.dimension(), batchMachine), UUID.randomUUID()),
                        "The gone machine's claim is gone");
                helper.succeed();
            });
        });
    }
}
