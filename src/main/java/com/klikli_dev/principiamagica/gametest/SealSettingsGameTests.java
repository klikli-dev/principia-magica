// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeCandidate;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterState;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeRule;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.ItemAttributeType;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.ItemAttributes;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealEdits;
import com.klikli_dev.principiamagica.content.seal.SealEntry;
import com.klikli_dev.principiamagica.content.seal.SealMenu;
import com.klikli_dev.principiamagica.content.seal.SealMode;
import com.klikli_dev.principiamagica.content.seal.SealTarget;
import com.klikli_dev.principiamagica.content.seal.SealText;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Tests of the seal's settings: the edits the screen sends are applied on the server, invalid edits change nothing, the tag and icon choices
 * are checked against the item and its tag, attribute rules are the library's own, the limits hold, and configs saved earlier still load.
 */
public class SealSettingsGameTests {
    private static final BlockPos CHEST_POS = new BlockPos(4, 2, 0);
    private static final BlockPos SEAL_POS = new BlockPos(5, 2, 0);

    /**
     * Nineteen distinct items, one more than the entry limit.
     */
    private static final List<Item> DISTINCT_ITEMS = List.of(Items.COBBLESTONE, Items.DIRT, Items.STONE, Items.SAND, Items.GRAVEL, Items.CLAY_BALL,
            Items.OAK_PLANKS, Items.SPRUCE_PLANKS, Items.BIRCH_PLANKS, Items.IRON_INGOT, Items.GOLD_INGOT, Items.COAL, Items.DIAMOND,
            Items.EMERALD, Items.REDSTONE, Items.LAPIS_LAZULI, Items.QUARTZ, Items.BRICK, Items.SLIME_BALL);

    static void sealOnChest(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        helper.setBlock(CHEST_POS, Blocks.CHEST);
        SealGameTests.seal(helper, SEAL_POS, Direction.EAST, SealConfig.DEFAULT);
    }

    /**
     * Puts the player the given distance from the seal, on the z side.
     */
    static void standNear(GameTestHelper helper, ServerPlayer player, double distance) {
        Vec3 pos = Vec3.atCenterOf(helper.absolutePos(SEAL_POS)).add(0, 0, distance);
        player.setPos(pos.x, pos.y, pos.z);
    }

    /**
     * The menu the server opens for the seal, over the seal's current config.
     */
    static SealMenu menuFor(GameTestHelper helper, ServerPlayer player) {
        SealBlockEntity seal = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class);
        return new SealMenu(0, player.getInventory(), new SealTarget.Placed(helper.absolutePos(SEAL_POS)), seal.config(), seal);
    }

    /**
     * A clay seal item of four in the inventory slot, and the menu its settings open in: the held seal's menu, over the item's config.
     */
    static ItemStack heldSeal(ServerPlayer player, int slot) {
        player.getInventory().setItem(slot, new ItemStack(ItemRegistry.CLAY_SEAL.get(), 4));
        return player.getInventory().getItem(slot);
    }

    static SealMenu heldMenuFor(ServerPlayer player, int slot) {
        SealConfig config = player.getInventory().getItem(slot).getOrDefault(DataComponentRegistry.SEAL_CONFIG.get(), SealConfig.DEFAULT);
        return new SealMenu(0, player.getInventory(), new SealTarget.Held(slot), config, null);
    }

    static SealConfig heldConfig(ServerPlayer player, int slot) {
        return player.getInventory().getItem(slot).getOrDefault(DataComponentRegistry.SEAL_CONFIG.get(), SealConfig.DEFAULT);
    }

    /**
     * The menu slot of an inventory slot, or -1 if the menu does not show it.
     */
    static int menuSlotOf(SealMenu menu, ServerPlayer player, int inventorySlot) {
        for (int id = 0; id < menu.slots.size(); id++) {
            Slot slot = menu.slots.get(id);
            if (slot.container == player.getInventory() && slot.getContainerSlot() == inventorySlot) {
                return id;
            }
        }
        return -1;
    }

    /**
     * Edits of a seal item in the hand apply to the item, for the whole stack, and the stack keeps its count.
     */
    public static void sealHeldEditsWriteTheItem(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack stack = heldSeal(player, 0);
        SealMenu menu = heldMenuFor(player, 0);

        menu.apply(player, addItem(Items.COBBLESTONE));
        helper.assertTrue(heldConfig(player, 0).entries().size() == 1 && heldConfig(player, 0).entries().get(0).stack().is(Items.COBBLESTONE),
                "The held seal's edit should be stored on the item, it has " + heldConfig(player, 0));
        helper.assertTrue(player.getInventory().getItem(0).getCount() == 4, "The edit should keep the stack's count");
        helper.assertTrue(menu.config().entries().size() == 1, "The menu should show the new config");
        helper.assertTrue(stack.has(DataComponentRegistry.SEAL_CONFIG.get()), "The stack in the slot should carry the config");
        helper.succeed();
    }

    /**
     * A held seal's configuration is carried onto the seal when it is placed by the item's own use, the way the item places in the game.
     */
    public static void sealHeldConfigCarriedOntoPlacement(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        helper.setBlock(CHEST_POS, Blocks.CHEST);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack stack = heldSeal(player, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        heldMenuFor(player, 0).apply(player, addItem(Items.DIRT));
        SealConfig config = heldConfig(player, 0);

        BlockPos chest = helper.absolutePos(CHEST_POS);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(chest), Direction.EAST, chest, false);
        InteractionResult result = player.getItemInHand(InteractionHand.MAIN_HAND).useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, player.getItemInHand(InteractionHand.MAIN_HAND), hit));
        helper.assertTrue(result.consumesAction(), "Placing the held seal should succeed, the result is " + result);
        helper.assertTrue(helper.getBlockState(SEAL_POS).is(BlockRegistry.CLAY_SEAL.get()), "The seal should be placed beside the chest");
        helper.assertTrue(config.equals(helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).config()),
                "The placed seal should take the held seal's configuration, it has " + helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).config());
        helper.succeed();
    }

    /**
     * A held seal whose config is back to the default loses its component, so it stacks with fresh seals again.
     */
    public static void sealHeldDefaultStacksAgain(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        heldSeal(player, 0);
        SealMenu menu = heldMenuFor(player, 0);

        menu.apply(player, action(SealAction.Kind.MODE, 0, SealMode.ITEMS.ordinal(), ItemStack.EMPTY));
        menu.apply(player, addItem(Items.COBBLESTONE));
        helper.assertTrue(player.getInventory().getItem(0).has(DataComponentRegistry.SEAL_CONFIG.get()), "A configured seal should carry its config");

        menu.apply(player, action(SealAction.Kind.REMOVE_ENTRY, 0, 0, ItemStack.EMPTY));
        ItemStack stack = player.getInventory().getItem(0);
        helper.assertTrue(!stack.has(DataComponentRegistry.SEAL_CONFIG.get()), "A default config should be removed from the item, the item has " + stack.getComponents());
        helper.assertTrue(ItemStack.isSameItemSameComponents(stack, new ItemStack(ItemRegistry.CLAY_SEAL.get())), "The item should be a plain seal again");
        helper.assertTrue(stack.getMaxStackSize() > 1, "A plain seal should stack");
        helper.succeed();
    }

    /**
     * Once the held seal is gone from its slot, the menu is no longer valid and its edits change nothing, even to a stack that was put there after.
     */
    public static void sealHeldClosesWhenStackIsGone(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack stack = heldSeal(player, 0);
        SealMenu menu = heldMenuFor(player, 0);
        helper.assertTrue(menu.stillValid(player), "The menu should be valid while the seal is in its slot");

        player.getInventory().setItem(0, ItemStack.EMPTY);
        helper.assertTrue(!menu.stillValid(player), "The menu should be invalid once the seal left its slot");
        menu.apply(player, addItem(Items.COBBLESTONE));
        helper.assertTrue(!stack.has(DataComponentRegistry.SEAL_CONFIG.get()), "An edit should not reach the seal that left the slot");
        helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "An edit should not put a seal back into the slot");
        helper.succeed();
    }

    /**
     * The held seal's slot is locked while its settings are open: no pickup, throw, copy of a creative player, or swap with its hotbar slot moves it.
     */
    public static void sealHeldSlotIsLocked(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack stack = heldSeal(player, 0);
        SealMenu menu = heldMenuFor(player, 0);
        int locked = menuSlotOf(menu, player, 0);
        helper.assertTrue(locked >= 0, "The menu should show the held seal's slot");

        menu.clicked(locked, 0, ContainerInput.PICKUP, player);
        helper.assertTrue(menu.getCarried().isEmpty() && player.getInventory().getItem(0) == stack, "A pickup should not take the held seal");

        menu.clicked(locked, 0, ContainerInput.THROW, player);
        helper.assertTrue(player.getInventory().getItem(0).getCount() == 4, "A throw should not drop the held seal");

        player.getAbilities().instabuild = true;
        try {
            menu.clicked(locked, 0, ContainerInput.CLONE, player);
        } finally {
            player.getAbilities().instabuild = false;
        }
        helper.assertTrue(menu.getCarried().isEmpty(), "A creative copy should not duplicate the held seal");

        menu.clicked(menuSlotOf(menu, player, 9), 0, ContainerInput.SWAP, player);
        helper.assertTrue(player.getInventory().getItem(0) == stack, "A swap with the held seal's hotbar slot should not move it");
        helper.succeed();
    }

    /**
     * A seal in the offhand is not shown in the menu, but its swap key is still a swap with the locked slot: the swap is refused.
     */
    public static void sealHeldOffhandSwapIsRefused(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getInventory().setItem(Inventory.SLOT_OFFHAND, new ItemStack(ItemRegistry.CLAY_SEAL.get(), 4));
        ItemStack offhand = player.getInventory().getItem(Inventory.SLOT_OFFHAND);
        SealMenu menu = new SealMenu(0, player.getInventory(), new SealTarget.Held(Inventory.SLOT_OFFHAND), SealConfig.DEFAULT, null);

        menu.clicked(menuSlotOf(menu, player, 9), Inventory.SLOT_OFFHAND, ContainerInput.SWAP, player);
        helper.assertTrue(player.getInventory().getItem(Inventory.SLOT_OFFHAND) == offhand, "A swap with the offhand should not move the held seal");
        helper.assertTrue(player.getInventory().getItem(9).isEmpty(), "The refused swap should not move anything else");
        helper.succeed();
    }

    /**
     * A plain use of the seal in the hand is passed on, and opens nothing. The crouched use opens the settings through a menu packet, which the
     * mock player cannot receive, so that open is checked in game.
     */
    public static void sealHeldPlainUseIsPassed(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack stack = heldSeal(player, 0);
        player.getInventory().setSelectedSlot(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);

        InteractionResult plain = stack.getItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(plain == InteractionResult.PASS && !(player.containerMenu instanceof SealMenu), "A plain use of the held seal should pass, it is " + plain);
        helper.succeed();
    }

    /**
     * A held seal's settings reopen with the config the item carries, so the menu shows the item's own settings.
     */
    public static void sealHeldMenuShowsItsOwnConfig(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        heldSeal(player, 0);
        heldMenuFor(player, 0).apply(player, action(SealAction.Kind.MODE, 0, SealMode.ITEMS.ordinal(), ItemStack.EMPTY));
        SealMenu reopened = heldMenuFor(player, 0);
        helper.assertTrue(reopened.config().mode() == SealMode.ITEMS, "The reopened menu should show the item's mode, it is " + reopened.config().mode());
        helper.succeed();
    }

    static SealConfig current(GameTestHelper helper) {
        return helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).config();
    }

    private static SealAction action(SealAction.Kind kind, int index, int value, ItemStack stack) {
        return new SealAction(kind, index, value, stack);
    }

    private static SealAction addItem(Item item) {
        return action(SealAction.Kind.ADD_ITEM, 0, 0, new ItemStack(item));
    }

    private static SealAction addRule(AttributeRule rule) {
        return new SealAction(SealAction.Kind.ADD_RULE, 0, 0, ItemStack.EMPTY, Optional.of(rule));
    }

    private static List<AttributeCandidate> libraryCandidates(ItemStack reference, GameTestHelper helper) {
        List<AttributeCandidate> candidates = new ArrayList<>();
        for (ItemAttributeType type : ItemAttributes.all()) {
            candidates.addAll(type.collectCandidates(reference, helper.getLevel()));
        }
        return candidates;
    }

    /**
     * A payload naming another tag than the candidate's: the same type, a forged id.
     */
    private static CustomData forgedPayload() {
        CompoundTag payload = new CompoundTag();
        payload.putString("id", "minecraft:logs");
        return CustomData.of(payload);
    }

    /**
     * Edits from the screen are applied on the server, and the seal keeps them.
     */
    public static void sealMenuEditsApplyOnServer(GameTestHelper helper) {
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        standNear(helper, player, 2);
        SealMenu menu = menuFor(helper, player);

        menu.apply(player, action(SealAction.Kind.MODE, 0, SealMode.ITEMS.ordinal(), ItemStack.EMPTY));
        helper.assertTrue(current(helper).mode() == SealMode.ITEMS, "The mode edit should set the mode, it is " + current(helper).mode());

        menu.apply(player, addItem(Items.COBBLESTONE));
        helper.assertTrue(current(helper).entries().size() == 1, "The item edit should add one entry");
        helper.assertTrue(current(helper).entries().get(0).stack().is(Items.COBBLESTONE), "The entry should be cobblestone");

        menu.apply(player, action(SealAction.Kind.RESPECT_COMPONENTS, 0, 0, ItemStack.EMPTY));
        helper.assertTrue(current(helper).respectComponents(), "The components edit should turn the component option on");

        menu.apply(player, action(SealAction.Kind.REMOVE_ENTRY, 0, 0, ItemStack.EMPTY));
        helper.assertTrue(current(helper).entries().isEmpty(), "The remove edit should remove the entry");
        helper.succeed();
    }

    /**
     * Invalid edits are refused and change nothing: unknown modes and attribute modes, no-op kinds, empty or duplicate items, a rule without a
     * reference, and out-of-range indices.
     */
    public static void sealMenuRejectsInvalidEdits(GameTestHelper helper) {
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        standNear(helper, player, 2);
        SealMenu menu = menuFor(helper, player);

        menu.apply(player, action(SealAction.Kind.MODE, 0, 9, ItemStack.EMPTY));
        helper.assertTrue(current(helper).mode() == SealMode.ITEMS, "An unknown mode should be refused");

        menu.apply(player, action(SealAction.Kind.NONE, 0, 0, ItemStack.EMPTY));
        menu.apply(player, action(SealAction.Kind.ADD_ITEM, 0, 0, ItemStack.EMPTY));
        menu.apply(player, action(SealAction.Kind.REMOVE_ENTRY, 3, 0, ItemStack.EMPTY));
        helper.assertTrue(current(helper).entries().isEmpty(), "No-op, empty and out-of-range edits should change nothing");

        menu.apply(player, addItem(Items.COBBLESTONE));
        menu.apply(player, addItem(Items.COBBLESTONE));
        helper.assertTrue(current(helper).entries().size() == 1, "A duplicate item should be refused");

        menu.apply(player, action(SealAction.Kind.ATTRIBUTE_MODE, 0, 7, ItemStack.EMPTY));
        helper.assertTrue(current(helper).attributes().mode() == AttributeFilterMode.MATCH_ANY, "An unknown attribute mode should be refused");

        menu.apply(player, addRule(libraryCandidates(new ItemStack(Items.OAK_PLANKS), helper).get(0).rule()));
        helper.assertTrue(current(helper).attributes().rules().isEmpty(), "A rule without a reference item should be refused");
        helper.succeed();
    }

    /**
     * The entry limit: eighteen items fit, a nineteenth is refused.
     */
    public static void sealMenuEntryLimitIsEighteen(GameTestHelper helper) {
        helper.assertTrue(SealConfig.MAX_ENTRIES == 18, "The seal should keep eighteen entries, MAX_ENTRIES is " + SealConfig.MAX_ENTRIES);
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        standNear(helper, player, 2);
        SealMenu menu = menuFor(helper, player);

        for (Item item : DISTINCT_ITEMS) {
            menu.apply(player, addItem(item));
        }
        helper.assertTrue(current(helper).entries().size() == SealConfig.MAX_ENTRIES,
                "Eighteen distinct items should fit, the seal holds " + current(helper).entries().size());
        helper.succeed();
    }

    /**
     * A player far from the seal cannot change its settings, even with the menu open.
     */
    public static void sealMenuRefusesFarPlayer(GameTestHelper helper) {
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        standNear(helper, player, 20);
        SealMenu menu = menuFor(helper, player);

        menu.apply(player, action(SealAction.Kind.MODE, 0, SealMode.ATTRIBUTES.ordinal(), ItemStack.EMPTY));
        helper.assertTrue(current(helper).mode() == SealMode.ITEMS, "A player far from the seal should not change it");
        helper.succeed();
    }

    /**
     * An item becomes a tag entry of its first tag. The player then picks any other tag of the item, and a tag the item does not have is refused.
     * Toggling back gives the item.
     */
    public static void sealMenuTagChoice(GameTestHelper helper) {
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        standNear(helper, player, 2);
        SealMenu menu = menuFor(helper, player);
        List<TagKey<Item>> tags = SealEdits.referenceTags(new ItemStack(Items.OAK_PLANKS));
        TagKey<Item> planks = ItemTags.PLANKS;
        helper.assertTrue(tags.contains(planks), "Oak planks should be in the planks tag");

        menu.apply(player, addItem(Items.OAK_PLANKS));
        menu.apply(player, action(SealAction.Kind.TOGGLE_TAG, 0, 0, ItemStack.EMPTY));
        SealEntry tagged = current(helper).entries().get(0);
        helper.assertTrue(tagged.tag().isPresent() && tagged.tag().get().equals(tags.get(0)), "Toggling should take the item's first tag");

        menu.apply(player, action(SealAction.Kind.SET_ENTRY_TAG, 0, tags.indexOf(planks), ItemStack.EMPTY));
        helper.assertTrue(current(helper).entries().get(0).tag().orElseThrow().equals(planks), "The player should be able to pick the planks tag");

        menu.apply(player, action(SealAction.Kind.SET_ENTRY_TAG, 0, 999, ItemStack.EMPTY));
        helper.assertTrue(current(helper).entries().get(0).tag().orElseThrow().equals(planks), "A tag index out of range should be refused");

        menu.apply(player, action(SealAction.Kind.TOGGLE_TAG, 0, 0, ItemStack.EMPTY));
        helper.assertTrue(current(helper).entries().get(0).tag().isEmpty(), "Toggling a tag entry should give back an item entry");
        menu.apply(player, action(SealAction.Kind.SET_ENTRY_TAG, 0, tags.indexOf(planks), ItemStack.EMPTY));
        helper.assertTrue(current(helper).entries().get(0).tag().isEmpty(), "A tag cannot be set on an item entry");
        helper.succeed();
    }

    /**
     * The icon of a tag entry must be an item of its tag. Other items, empty stacks, and icons of item entries are refused.
     */
    public static void sealMenuIconMustBelongToTag(GameTestHelper helper) {
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        standNear(helper, player, 2);
        SealMenu menu = menuFor(helper, player);

        menu.apply(player, addItem(Items.OAK_PLANKS));
        menu.apply(player, action(SealAction.Kind.SET_ICON, 0, 0, new ItemStack(Items.SPRUCE_PLANKS)));
        helper.assertTrue(current(helper).entries().get(0).tag().isEmpty(), "An icon on an item entry should be refused");

        menu.apply(player, action(SealAction.Kind.TOGGLE_TAG, 0, 0, ItemStack.EMPTY));
        menu.apply(player, action(SealAction.Kind.SET_ENTRY_TAG, 0, SealEdits.referenceTags(new ItemStack(Items.OAK_PLANKS)).indexOf(ItemTags.PLANKS), ItemStack.EMPTY));
        helper.assertTrue(current(helper).entries().get(0).tag().orElseThrow().equals(ItemTags.PLANKS), "The planks tag should be chosen before the icon is picked");
        menu.apply(player, action(SealAction.Kind.SET_ICON, 0, 0, new ItemStack(Items.COBBLESTONE)));
        helper.assertTrue(current(helper).entries().get(0).stack().is(Items.OAK_PLANKS), "Cobblestone is not in the planks tag and should be refused");

        menu.apply(player, action(SealAction.Kind.SET_ICON, 0, 0, ItemStack.EMPTY));
        helper.assertTrue(current(helper).entries().get(0).stack().is(Items.OAK_PLANKS), "An empty icon should be refused");

        menu.apply(player, action(SealAction.Kind.SET_ICON, 0, 0, new ItemStack(Items.BIRCH_PLANKS)));
        helper.assertTrue(current(helper).entries().get(0).stack().is(Items.BIRCH_PLANKS), "Birch planks are in the planks tag and should be accepted");
        helper.assertTrue(current(helper).entries().get(0).tag().orElseThrow().equals(ItemTags.PLANKS), "Choosing an icon should keep the tag");

        List<Item> members = SealEdits.tagItems(ItemTags.PLANKS);
        helper.assertTrue(members.size() > 1 && members.contains(Items.BIRCH_PLANKS), "The icon picker should list the planks tag's items");
        helper.succeed();
    }

    /**
     * Attribute rules are the library's own candidates for the reference item. A candidate of a type other than tags is accepted, a forged
     * payload or type is refused, a rule is kept once, and the inverted flag is kept.
     */
    public static void sealMenuAttributeRulesAreTheLibrarysOwn(GameTestHelper helper) {
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        standNear(helper, player, 2);
        SealMenu menu = menuFor(helper, player);

        menu.apply(player, action(SealAction.Kind.SET_REFERENCE, 0, 0, new ItemStack(Items.OAK_PLANKS)));
        helper.assertTrue(current(helper).attributes().referenceStack().is(Items.OAK_PLANKS), "The reference should be the planks");

        List<AttributeCandidate> candidates = libraryCandidates(new ItemStack(Items.OAK_PLANKS), helper);
        AttributeCandidate tag = candidates.stream().filter(candidate -> candidate.rule().typeId().getPath().equals("in_tag")).findFirst().orElseThrow();
        AttributeCandidate other = candidates.stream().filter(candidate -> !candidate.rule().typeId().getPath().equals("in_tag")).findFirst()
                .orElseThrow(() -> new IllegalStateException("The library should offer a non-tag attribute for oak planks"));

        menu.apply(player, addRule(tag.rule()));
        helper.assertTrue(current(helper).attributes().rules().size() == 1, "A library tag candidate should be accepted");

        menu.apply(player, addRule(other.rule()));
        helper.assertTrue(current(helper).attributes().rules().size() == 2, "A library candidate of another type should be accepted");

        menu.apply(player, addRule(tag.rule()));
        helper.assertTrue(current(helper).attributes().rules().size() == 2, "A rule should be kept once");

        AttributeRule forgedPayload = new AttributeRule(tag.rule().typeId(), forgedPayload(), false);
        menu.apply(player, addRule(forgedPayload));
        AttributeRule unknownType = new AttributeRule(Identifier.fromNamespaceAndPath("codedefinedgui", "nope"), tag.rule().payload(), false);
        menu.apply(player, addRule(unknownType));
        helper.assertTrue(current(helper).attributes().rules().size() == 2, "A forged payload or an unknown type should be refused");

        menu.apply(player, action(SealAction.Kind.INVERT_RULE, 1, 0, ItemStack.EMPTY));
        helper.assertTrue(current(helper).attributes().rules().get(1).inverted(), "The rule should be inverted");

        AttributeRule invertedTag = new AttributeRule(tag.rule().typeId(), tag.rule().payload(), true);
        menu.apply(player, addRule(invertedTag));
        helper.assertTrue(current(helper).attributes().rules().size() == 3 && current(helper).attributes().rules().get(2).inverted(),
                "A library candidate may be added inverted");

        menu.apply(player, action(SealAction.Kind.REMOVE_RULE, 0, 0, ItemStack.EMPTY));
        helper.assertTrue(current(helper).attributes().rules().size() == 2, "The rule should be removed");
        helper.succeed();
    }

    /**
     * The rule limit is the seal's own, sixteen, and a seventeenth rule is refused. The candidates are used both plain and inverted.
     */
    public static void sealMenuRuleLimitIsSixteen(GameTestHelper helper) {
        helper.assertTrue(SealConfig.MAX_RULES == 16, "The seal should keep sixteen rules, MAX_RULES is " + SealConfig.MAX_RULES);
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        standNear(helper, player, 2);
        SealMenu menu = menuFor(helper, player);
        ItemStack reference = new ItemStack(Items.DIAMOND_SWORD);
        menu.apply(player, action(SealAction.Kind.SET_REFERENCE, 0, 0, reference.copy()));

        List<AttributeCandidate> candidates = libraryCandidates(reference, helper);
        int offered = candidates.size() * 2;
        helper.assertTrue(offered > SealConfig.MAX_RULES, "The library should offer more rules than the limit, it offers " + offered + " with plain and inverted");
        for (AttributeCandidate candidate : candidates) {
            menu.apply(player, addRule(candidate.rule()));
            menu.apply(player, addRule(new AttributeRule(candidate.rule().typeId(), candidate.rule().payload(), true)));
        }
        helper.assertTrue(current(helper).attributes().rules().size() == SealConfig.MAX_RULES,
                "The seal should stop at sixteen rules, it holds " + current(helper).attributes().rules().size());
        helper.succeed();
    }
    /**
     * Configs saved before the limits, the icon picker and the library's attribute types grew still load: entries with their tags, the
     * components option, the mode, and a config with no attributes field at all.
     */
    public static void oldConfigsStillLoad(GameTestHelper helper) {
        CompoundTag legacy = new CompoundTag();
        legacy.putString("mode", "items");
        legacy.putBoolean("respect_components", true);
        ListTag entries = new ListTag();
        CompoundTag item = new CompoundTag();
        item.put("stack", ItemStack.CODEC.encodeStart(NbtOps.INSTANCE, new ItemStack(Items.COBBLESTONE)).getOrThrow());
        entries.add(item);
        CompoundTag tagged = new CompoundTag();
        tagged.put("stack", ItemStack.CODEC.encodeStart(NbtOps.INSTANCE, new ItemStack(Items.OAK_PLANKS)).getOrThrow());
        tagged.putString("tag", "minecraft:planks");
        entries.add(tagged);
        legacy.put("entries", entries);

        SealConfig config = SealConfig.CODEC.parse(NbtOps.INSTANCE, legacy).getOrThrow();
        helper.assertTrue(config.mode() == SealMode.ITEMS, "The saved mode should load, it is " + config.mode());
        helper.assertTrue(config.respectComponents(), "The saved components option should load");
        helper.assertTrue(config.entries().size() == 2, "Both saved entries should load, there are " + config.entries().size());
        helper.assertTrue(config.entries().get(1).tag().orElseThrow().equals(ItemTags.PLANKS), "The saved tag should load");
        helper.assertTrue(config.attributes().rules().isEmpty() && config.attributes().mode() == AttributeFilterMode.MATCH_ANY,
                "A config without attributes should load with no rules");

        SealConfig bare = SealConfig.CODEC.parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow();
        helper.assertTrue(bare.mode() == SealMode.ITEMS && bare.entries().isEmpty(), "An empty saved config should load as the default");
        helper.succeed();
    }

    /**
     * A stylus click on a seal with a golem selected acts on the container behind the seal: it links the chest to the golem.
     */
    public static void stylusOnSealWithGolemActsOnContainer(GameTestHelper helper) {
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        standNear(helper, player, 2);

        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setPos(player.getX(), player.getY(), player.getZ());
        golem.setOwnerUUID(player.getUUID());

        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        stylus.set(DataComponentRegistry.STYLUS_SELECTION.get(), golem.getUUID());
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);

        BlockPos abs = helper.absolutePos(SEAL_POS);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.EAST, abs, false);
        ItemRegistry.COPPER_STYLUS.get().useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stylus, hit));

        BlockPos chest = helper.absolutePos(CHEST_POS);
        Workplace workplace = golem.getWorkplace(helper.getLevel()).orElse(Workplace.EMPTY);
        helper.assertTrue(workplace.links().stream().anyMatch(link -> link.pos().equals(chest)),
                "With a golem selected, the click should link the chest behind the seal, links are " + workplace.links());
        helper.assertTrue(!(player.containerMenu instanceof SealMenu), "With a golem selected, the click should not open the seal's settings");
        helper.succeed();
    }

    /**
     * A stylus click on a seal with a golem selected is refused when protection cancels the right-click at the container: the click fails, and the
     * chest gets no link.
     */
    public static void stylusRedirectDeniedByProtectionLinksNothing(GameTestHelper helper) {
        SealClickGameTests.ProtectionProbe.install();
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        standNear(helper, player, 2);

        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        golem.setPos(player.getX(), player.getY(), player.getZ());
        golem.setOwnerUUID(player.getUUID());

        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        stylus.set(DataComponentRegistry.STYLUS_SELECTION.get(), golem.getUUID());
        player.setItemInHand(InteractionHand.MAIN_HAND, stylus);

        BlockPos abs = helper.absolutePos(SEAL_POS);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.EAST, abs, false);
        BlockPos chest = helper.absolutePos(CHEST_POS);
        SealClickGameTests.ProtectionProbe.denied = chest;
        try {
            InteractionResult result = ItemRegistry.COPPER_STYLUS.get().useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stylus, hit));
            helper.assertTrue(result == InteractionResult.FAIL, "A denied redirect should fail, the result is " + result);
        } finally {
            SealClickGameTests.ProtectionProbe.denied = null;
        }

        Workplace workplace = golem.getWorkplace(helper.getLevel()).orElse(Workplace.EMPTY);
        helper.assertTrue(workplace.links().stream().noneMatch(link -> link.pos().equals(chest)),
                "A denied redirect should not link the chest, links are " + workplace.links());
        helper.succeed();
    }
    private static String keyOf(Component line) {
        return ((TranslatableContents) line.getContents()).getKey();
    }

    /**
     * The tooltip says what the seal does: Contents by default, the entry count for Items, the rule count for Attributes, and the component
     * option when it is on. A mode without entries or rules falls back to Contents, which is what the seal does.
     */
    public static void sealTooltipShowsConfiguration(GameTestHelper helper) {
        List<Component> contents = SealText.lines(SealConfig.DEFAULT);
        helper.assertTrue(contents.size() == 1 && keyOf(contents.get(0)).equals("tooltip.principiamagica.clay_seal.contents"),
                "A default seal should say it shows its contents, lines are " + contents);

        helper.assertTrue(keyOf(SealText.lines(SealConfig.DEFAULT.withMode(SealMode.ITEMS)).get(0))
                        .equals("tooltip.principiamagica.clay_seal.contents"),
                "Items without entries should fall back to the contents line");
        helper.assertTrue(keyOf(SealText.lines(SealConfig.DEFAULT.withMode(SealMode.ATTRIBUTES)).get(0))
                        .equals("tooltip.principiamagica.clay_seal.contents"),
                "Attributes without rules should fall back to the contents line");

        SealConfig items = SealGameTests.itemsConfig(Items.COBBLESTONE, Items.DIRT);
        List<Component> itemLines = SealText.lines(items);
        helper.assertTrue(itemLines.size() == 1 && keyOf(itemLines.get(0)).equals("tooltip.principiamagica.clay_seal.items"),
                "Items with entries should say so, lines are " + itemLines);
        helper.assertTrue(((TranslatableContents) itemLines.get(0).getContents()).getArgs()[0].equals(2), "The items line should count two entries");

        List<Component> exactLines = SealText.lines(items.withRespectComponents(true));
        helper.assertTrue(exactLines.size() == 2 && keyOf(exactLines.get(1)).equals("tooltip.principiamagica.clay_seal.exact"),
                "The component option should add its line, lines are " + exactLines);
        helper.succeed();
    }

    /**
     * The open data is the target, then the config: the server writes it for a held seal and for a placed one, and the menu reads it back on the
     * client. Reading it back gives the same target and the same config, so the screen opens with what the server had, and the buffer holds nothing
     * else.
     */
    public static void sealOpenDataRoundTrips(GameTestHelper helper) {
        SealConfig config = new SealConfig(SealMode.ATTRIBUTES,
                List.of(new SealEntry(new ItemStack(Items.IRON_INGOT), Optional.empty())), false,
                new AttributeFilterState(new ItemStack(Items.OAK_PLANKS), AttributeFilterMode.MATCH_ANY, List.of()),
                new ItemStack(Items.OAK_PLANKS));
        List<SealTarget> targets = List.of(new SealTarget.Held(4), new SealTarget.Placed(new BlockPos(12, 64, -7)));

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        for (SealTarget target : targets) {
            SealTarget.STREAM_CODEC.encode(buf, target);
            SealConfig.STREAM_CODEC.encode(buf, config);
        }

        for (SealTarget target : targets) {
            helper.assertTrue(SealTarget.STREAM_CODEC.decode(buf).equals(target), "The target should read back as it was written: " + target);
            SealConfig read = SealConfig.STREAM_CODEC.decode(buf);
            helper.assertTrue(read.equals(config), "The config should read back equal to what was written, for " + target);
            helper.assertTrue(read.hashCode() == config.hashCode(), "Equal configs should hash alike, for " + target);
        }
        helper.assertTrue(buf.readableBytes() == 0, "The open data should be read to its end, " + buf.readableBytes() + " bytes are left");
        helper.succeed();
    }
}
