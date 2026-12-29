// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStorage;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftClaim;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPouch;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterState;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

/**
 * Round trips of the saved forms this branch adds: every value that the game can reach must encode, and must decode to the same value. The
 * values are the ones that encode only in some states: empty stacks, the largest counts, and values past a range limit.
 */
public final class CodecGameTests {

    private CodecGameTests() {
    }

    private static <T> T roundTrip(Codec<T> codec, T value) {
        Tag tag = codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow();
        return codec.parse(NbtOps.INSTANCE, tag).getOrThrow();
    }

    /**
     * @return the compound a literal of NBT text reads as, for fixtures written as the game saved them
     */
    static CompoundTag parseNbt(String text) {
        try {
            return TagParser.parseCompoundFully(text);
        } catch (CommandSyntaxException error) {
            throw new IllegalStateException("The fixture is not NBT: " + text, error);
        }
    }

    private static boolean sameStack(ItemStack a, ItemStack b) {
        return a.isEmpty() && b.isEmpty() || ItemStack.isSameItemSameComponents(a, b) && a.getCount() == b.getCount();
    }

    private static ResourceKey<Recipe<?>> someRecipe() {
        return ResourceKey.create(Registries.RECIPE, PrincipiaMagica.loc("round_trip_recipe"));
    }

    /**
     * A shared storage with a crafting claim: the claim must save and load with its member, container, item and remaining amount. Map keys are
     * strings in saved data, and the claim map used an int-array key, so this failed every save with a claim.
     */
    public static void sharedStorageWithClaimRoundTrips(GameTestHelper helper) {
        UUID storage = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        BlockPos container = new BlockPos(4, 5, 6);
        SharedStorages data = new SharedStorages();
        data.create(storage, Level.OVERWORLD, List.of(new ContainerLink(container, Direction.NORTH, ContainerRole.SORTED)), member);
        data.setClaim(storage, member, new CraftClaim(new CraftPurpose.Stock(container), new ItemStack(Items.TORCH), 12));

        SharedStorages back = roundTrip(SharedStorages.CODEC, data);
        CraftClaim claim = back.claims(storage).get(member);
        helper.assertTrue(claim != null, "The claim should survive the save");
        helper.assertTrue(claim.container().equals(container), "The claim's container should survive, it is " + claim.container());
        helper.assertTrue(claim.result().is(Items.TORCH), "The claim's item should survive, it is " + claim.result());
        helper.assertTrue(claim.remaining() == 12, "The claim's remaining amount should survive, it is " + claim.remaining());
        helper.assertTrue(back.members(storage).contains(member), "The member should survive the save");
        helper.succeed();
    }

    /**
     * A claim saved by PRINCIPIA-4, as the codec wrote it before claims had a purpose: the container alone. The NBT is the literal the old codec
     * produced. It loads as a stock claim of that container.
     */
    public static void craftClaimLoadsPrincipia4Form(GameTestHelper helper) {
        CompoundTag legacy = parseNbt("{container:[I;1,2,3],remaining:12,result:{count:1,id:\"minecraft:torch\"}}");
        CraftClaim back = CraftClaim.CODEC.parse(NbtOps.INSTANCE, legacy).getOrThrow();
        helper.assertTrue(back.purpose().equals(new CraftPurpose.Stock(new BlockPos(1, 2, 3))), "The container should load as a stock purpose, it is " + back.purpose());
        helper.assertTrue(back.remaining() == 12 && back.result().is(Items.TORCH), "The remaining amount and the item should load, it is " + back);
        helper.assertTrue(back.container().equals(new BlockPos(1, 2, 3)), "The container accessor should name the container, it is " + back.container());
        helper.succeed();
    }

    /**
     * An order's purpose and claim round trip with their id, and the extreme positions and amounts. The order's purpose is the map form, with the
     * order's id in it.
     */
    public static void orderPurposeAndClaimRoundTrip(GameTestHelper helper) {
        UUID order = UUID.randomUUID();
        BlockPos container = new BlockPos(-30000000, -64, 30000000);
        CraftPurpose purpose = new CraftPurpose.Order(order, container);
        Tag written = CraftPurpose.CODEC.encodeStart(NbtOps.INSTANCE, purpose).getOrThrow();
        helper.assertTrue(written instanceof CompoundTag map && map.contains("order"), "An order purpose should be written with its id, it is " + written);
        helper.assertTrue(CraftPurpose.CODEC.parse(NbtOps.INSTANCE, written).getOrThrow().equals(purpose), "The order purpose should load the same");

        CraftClaim claim = new CraftClaim(purpose, new ItemStack(Items.TORCH, 64), CraftClaim.MAX_REMAINING);
        CraftClaim back = roundTrip(CraftClaim.CODEC, claim);
        helper.assertTrue(back.purpose().equals(purpose), "The claim's order should survive, it is " + back.purpose());
        helper.assertTrue(back.container().equals(container), "The claim's container should survive");
        helper.assertTrue(back.remaining() == CraftClaim.MAX_REMAINING && back.result().is(Items.TORCH), "The claim's amount and item should survive, it is " + back);
        helper.succeed();
    }

    /**
     * A claim without a result (blank) encodes: the item codec must accept the empty stack.
     */
    public static void craftClaimWithEmptyResultRoundTrips(GameTestHelper helper) {
        CraftClaim back = roundTrip(CraftClaim.CODEC, new CraftClaim(new CraftPurpose.Stock(new BlockPos(1, 2, 3)), ItemStack.EMPTY, 0));
        helper.assertTrue(back.result().isEmpty(), "An empty result should load empty, it is " + back.result());
        helper.assertTrue(back.remaining() == 0, "The remaining amount should load as zero");
        helper.succeed();
    }

    /**
     * A remaining amount past the saved range must still save: the claim keeps the largest amount the saved form holds.
     */
    public static void craftClaimRemainingBeyondRangeRoundTrips(GameTestHelper helper) {
        CraftClaim back = roundTrip(CraftClaim.CODEC, new CraftClaim(new CraftPurpose.Stock(new BlockPos(1, 2, 3)), new ItemStack(Items.TORCH), 100_000));
        helper.assertTrue(back.remaining() == CraftClaim.MAX_REMAINING,
                "A large remaining amount should save as the largest one, it is " + back.remaining());
        helper.succeed();
    }

    /**
     * A pouch with full and partly full slots, and empty ones.
     */
    public static void craftPouchRoundTrips(GameTestHelper helper) {
        CraftPouch pouch = new CraftPouch();
        pouch.insert(new ItemStack(Items.IRON_INGOT, 64));
        pouch.insert(new ItemStack(Items.STICK, 5));
        CraftPouch back = roundTrip(CraftPouch.CODEC, pouch);
        for (int slot = 0; slot < CraftPouch.SIZE; slot++) {
            helper.assertTrue(sameStack(back.get(slot), pouch.get(slot)),
                    "Slot " + slot + " should survive, it is " + back.get(slot) + " instead of " + pouch.get(slot));
        }
        helper.succeed();
    }

    /**
     * A run with the largest batch, a stock purpose and a stack of the largest size.
     */
    public static void craftRunRoundTrips(GameTestHelper helper) {
        CraftRun run = new CraftRun(CraftStage.CRAFT, new CraftPurpose.Stock(new BlockPos(7, 8, 9)), TabletRecipe.withResult(new ItemStack(Items.TORCH, 4)), 64);
        CraftRun back = roundTrip(CraftRun.CODEC, run);
        helper.assertTrue(back.crafts() == 64 && back.stage() == CraftStage.CRAFT, "The run's stage and crafts should survive, it is " + back);
        helper.assertTrue(sameStack(back.result(), run.result()), "The run's result should survive, it is " + back.result());
        helper.assertTrue(back.purpose().container().equals(run.purpose().container()), "The run's container should survive");
        helper.succeed();
    }

    /**
     * A run saved by PRINCIPIA-4, as the codec wrote it before runs carried their tablet: the result alone and the bare position of the purpose.
     * The NBT is the literal the old codec produced, not one made by the new codec. It loads with the result as its tablet's result and a blank
     * pattern, until the golem fixes the pattern up from its own tablet.
     */
    public static void craftRunLoadsPrincipia4Form(GameTestHelper helper) {
        CompoundTag legacy = parseNbt("{crafts:64,purpose:[I;7,8,9],result:{count:4,id:\"minecraft:torch\"},stage:1}");
        CraftRun back = CraftRun.CODEC.parse(NbtOps.INSTANCE, legacy).getOrThrow();
        helper.assertTrue(back.stage() == CraftStage.CRAFT && back.crafts() == 64, "The stage and crafts of a PRINCIPIA-4 run should load, it is " + back);
        helper.assertTrue(back.purpose().container().equals(new BlockPos(7, 8, 9)), "The bare purpose position should load, it is " + back.purpose());
        helper.assertTrue(sameStack(back.result(), new ItemStack(Items.TORCH, 4)), "The result should load, it is " + back.result());
        helper.assertTrue(back.tablet().orElseThrow().isBlankPattern() && back.tablet().orElseThrow().recipe().isEmpty(),
                "The tablet should load blank until the golem fixes it up, it is " + back.tablet());

        Tag written = CraftRun.CODEC.encodeStart(NbtOps.INSTANCE, back).getOrThrow();
        helper.assertTrue(written instanceof CompoundTag map && map.contains("tablet") && map.contains("purpose"),
                "A loaded run should be written in the tablet form, it is " + written);
        helper.succeed();
    }

    /**
     * The purpose writes the map form, and the bare position still loads as the same purpose.
     */
    public static void craftPurposeKeepsItsContainer(GameTestHelper helper) {
        CraftPurpose purpose = new CraftPurpose.Stock(new BlockPos(-30000000, -64, 30000000));
        Tag written = CraftPurpose.CODEC.encodeStart(NbtOps.INSTANCE, purpose).getOrThrow();
        helper.assertTrue(written instanceof CompoundTag, "The purpose should be written as a map, it is " + written);
        CraftPurpose back = CraftPurpose.CODEC.parse(NbtOps.INSTANCE, written).getOrThrow();
        helper.assertTrue(back.equals(purpose), "The map form should load the same purpose, it is " + back);

        CraftPurpose bare = CraftPurpose.CODEC.parse(NbtOps.INSTANCE, NbtOps.INSTANCE.createIntList(IntStream.of(1, 2, 3))).getOrThrow();
        helper.assertTrue(bare.container().equals(new BlockPos(1, 2, 3)), "The bare position should load as the purpose, it is " + bare);
        helper.succeed();
    }

    /**
     * A run with no crafts left, extreme positions and the largest stack of a tablet's result, with a tablet whose pattern and recipe are set.
     */
    public static void craftRunRoundTripsExtremes(GameTestHelper helper) {
        List<ItemStack> pattern = new ArrayList<>();
        for (int cell = 0; cell < TabletRecipe.SIZE; cell++) {
            pattern.add(cell == 4 ? new ItemStack(Items.STICK) : ItemStack.EMPTY);
        }
        TabletRecipe tablet = new TabletRecipe(pattern, Optional.of(someRecipe()), new ItemStack(Items.TORCH, 64));
        CraftRun run = new CraftRun(CraftStage.DELIVER, new CraftPurpose.Stock(new BlockPos(-30000000, 320, 30000000)), tablet, 0);
        CraftRun back = roundTrip(CraftRun.CODEC, run);
        helper.assertTrue(back.equals(run), "An extreme run should survive, it is " + back);
        helper.assertTrue(back.result().getCount() == 64, "The largest result should survive, it is " + back.result());
        helper.succeed();
    }

    /**
     * A blank tablet, and a tablet with a full pattern whose cells include empty ones and an item of the largest count.
     */
    public static void tabletRecipeRoundTrips(GameTestHelper helper) {
        TabletRecipe blank = roundTrip(TabletRecipe.CODEC, TabletRecipe.EMPTY);
        helper.assertTrue(blank.pattern().stream().allMatch(ItemStack::isEmpty) && blank.recipe().isEmpty(), "A blank tablet should stay blank");

        List<ItemStack> pattern = new ArrayList<>();
        for (int cell = 0; cell < TabletRecipe.SIZE; cell++) {
            pattern.add(cell % 2 == 0 ? new ItemStack(Items.COAL) : ItemStack.EMPTY);
        }
        TabletRecipe written = new TabletRecipe(pattern, Optional.of(someRecipe()), new ItemStack(Items.TORCH, 4));
        TabletRecipe back = roundTrip(TabletRecipe.CODEC, written);
        helper.assertTrue(back.recipe().equals(written.recipe()), "The recipe key should survive");
        for (int cell = 0; cell < TabletRecipe.SIZE; cell++) {
            helper.assertTrue(sameStack(back.pattern().get(cell), pattern.get(cell)), "Cell " + cell + " should survive");
        }
        helper.assertTrue(sameStack(back.result(), written.result()), "The result should survive");
        helper.succeed();
    }

    /**
     * A golem's storage with a blank tablet, an empty pouch and no run: the common state of a golem without a job.
     */
    public static void golemStorageWithBlankTabletRoundTrips(GameTestHelper helper) {
        GolemStorage storage = new GolemStorage(ItemStack.EMPTY, ItemStack.EMPTY, List.of(), ItemStack.EMPTY, new CraftPouch(), Optional.empty());
        GolemStorage back = roundTrip(GolemStorage.CODEC, storage);
        helper.assertTrue(back.tablet().isEmpty() && back.run().isEmpty(), "A blank tablet and no run should survive");
        helper.succeed();
    }

    /**
     * A seal saved with a legacy stock field loads cleanly, ignoring the stock field while preserving its item filter.
     */
    public static void sealConfigWithStockRoundTrips(GameTestHelper helper) {
        ItemContainerContents entries = ItemContainerContents.fromItems(List.of(new ItemStack(Items.TORCH), ItemStack.EMPTY));
        SealConfig.ItemsSettings config = SealConfig.ItemsSettings.EMPTY
                .withItems(new ListFilterState(entries, ListFilterMode.ALLOW, false));
        CompoundTag saved = (CompoundTag) SealConfig.ItemsSettings.CODEC.encodeStart(NbtOps.INSTANCE, config).getOrThrow();
        ListTag legacyStock = new ListTag();
        legacyStock.add(IntTag.valueOf(64));
        saved.put("stock", legacyStock);
        SealConfig.ItemsSettings back = SealConfig.ItemsSettings.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(back.filters(), "The filter should still load when legacy stock data is present");
        helper.assertTrue(ItemStack.isSameItem(SealConfig.itemSlots(back.items()).getFirst(), new ItemStack(Items.TORCH)),
                "The item filter entry should survive loading");
        helper.succeed();
    }
}
