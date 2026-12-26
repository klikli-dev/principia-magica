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
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterState;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealMenu;
import com.klikli_dev.principiamagica.content.seal.SealKind;
import com.klikli_dev.principiamagica.content.seal.SealItem;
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
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Tests of the seal's settings: the edits the screen sends are applied on the server, invalid edits change nothing, attribute rules are the
 * library's own, and the limits hold.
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
        SealGameTests.seal(helper, SEAL_POS, Direction.EAST, SealConfig.ItemsSettings.EMPTY);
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
        SealConfig config = player.getInventory().getItem(slot).getOrDefault(SealItem.componentOf(SealKind.ITEMS), SealConfig.ItemsSettings.EMPTY);
        return new SealMenu(0, player.getInventory(), new SealTarget.Held(slot), config, null);
    }

    static SealConfig heldConfig(ServerPlayer player, int slot) {
        return player.getInventory().getItem(slot).getOrDefault(SealItem.componentOf(SealKind.ITEMS), SealConfig.ItemsSettings.EMPTY);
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
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        ItemStack stack = heldSeal(player, 0);
        SealMenu menu = heldMenuFor(player, 0);

        menu.apply(player, addItem(0, Items.COBBLESTONE));
        helper.assertTrue(entryCount(heldConfig(player, 0)) == 1 && slot(heldConfig(player, 0), 0).is(Items.COBBLESTONE),
                "The held seal's edit should be stored on the item, it has " + heldConfig(player, 0));
        helper.assertTrue(player.getInventory().getItem(0).getCount() == 4, "The edit should keep the stack's count");
        helper.assertTrue(entryCount(menu.config()) == 1, "The menu should show the new config");
        helper.assertTrue(stack.has(SealItem.componentOf(SealKind.ITEMS)), "The stack in the slot should carry the config");
        helper.succeed();
    }

    /**
     * A held seal's configuration is carried onto the seal when it is placed by the item's own use, the way the item places in the game.
     */
    public static void sealHeldConfigCarriedOntoPlacement(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        helper.setBlock(CHEST_POS, Blocks.CHEST);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        ItemStack stack = heldSeal(player, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        heldMenuFor(player, 0).apply(player, addItem(0, Items.DIRT));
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
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        heldSeal(player, 0);
        SealMenu menu = heldMenuFor(player, 0);

        menu.apply(player, addItem(0, Items.COBBLESTONE));
        helper.assertTrue(player.getInventory().getItem(0).has(SealItem.componentOf(SealKind.ITEMS)), "A configured seal should carry its config");

        menu.apply(player, action(SealAction.Kind.SET_ITEM, 0, 0, ItemStack.EMPTY));
        ItemStack stack = player.getInventory().getItem(0);
        helper.assertTrue(!stack.has(SealItem.componentOf(SealKind.ITEMS)), "A default config should be removed from the item, the item has " + stack.getComponents());
        helper.assertTrue(ItemStack.isSameItemSameComponents(stack, new ItemStack(ItemRegistry.CLAY_SEAL.get())), "The item should be a plain seal again");
        helper.assertTrue(stack.getMaxStackSize() > 1, "A plain seal should stack");
        helper.succeed();
    }

    /**
     * Once the held seal is gone from its slot, the menu is no longer valid and its edits change nothing, even to a stack that was put there after.
     */
    public static void sealHeldClosesWhenStackIsGone(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        ItemStack stack = heldSeal(player, 0);
        SealMenu menu = heldMenuFor(player, 0);
        helper.assertTrue(menu.stillValid(player), "The menu should be valid while the seal is in its slot");

        player.getInventory().setItem(0, ItemStack.EMPTY);
        helper.assertTrue(!menu.stillValid(player), "The menu should be invalid once the seal left its slot");
        menu.apply(player, addItem(0, Items.COBBLESTONE));
        helper.assertTrue(!stack.has(SealItem.componentOf(SealKind.ITEMS)), "An edit should not reach the seal that left the slot");
        helper.assertTrue(player.getInventory().getItem(0).isEmpty(), "An edit should not put a seal back into the slot");
        helper.succeed();
    }

    /**
     * The held seal's slot is locked while its settings are open: no pickup, throw, copy of a creative player, or swap with its hotbar slot moves it.
     */
    public static void sealHeldSlotIsLocked(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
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
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        player.getInventory().setItem(Inventory.SLOT_OFFHAND, new ItemStack(ItemRegistry.CLAY_SEAL.get(), 4));
        ItemStack offhand = player.getInventory().getItem(Inventory.SLOT_OFFHAND);
        SealMenu menu = new SealMenu(0, player.getInventory(), new SealTarget.Held(Inventory.SLOT_OFFHAND), SealConfig.ItemsSettings.EMPTY, null);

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
        ServerPlayer player = MockPlayers.serverPlayer(helper);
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
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        heldSeal(player, 0);
        heldMenuFor(player, 0).apply(player, addItem(0, Items.STONE));
        SealMenu reopened = heldMenuFor(player, 0);
        helper.assertTrue(reopened.config() instanceof SealConfig.ItemsSettings && entryCount(reopened.config()) == 1,
                "The reopened menu should show the item's own entries, it has " + reopened.config());
        helper.succeed();
    }

    /**
     * The Items settings of an item seal's config.
     */
    public static SealConfig.ItemsSettings itemsOf(SealConfig config) {
        return (SealConfig.ItemsSettings) config;
    }

    /**
     * The attribute settings of an attribute seal's config.
     */
    public static SealConfig.AttributeSettings attributesOf(SealConfig config) {
        return (SealConfig.AttributeSettings) config;
    }

    /**
     * An attribute seal on the chest, with no settings: the attribute kind's block, see {@link SealGameTests#seal}.
     */
    static void sealAttributesOnChest(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        helper.setBlock(CHEST_POS, Blocks.CHEST);
        SealGameTests.seal(helper, SEAL_POS, Direction.EAST, SealConfig.AttributeSettings.EMPTY);
    }

    static SealConfig current(GameTestHelper helper) {
        return helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).config();
    }

    private static SealAction action(SealAction.Kind kind, int index, int value, ItemStack stack) {
        return new SealAction(kind, index, value, stack);
    }

    private static SealAction addItem(int index, Item item) {
        return action(SealAction.Kind.SET_ITEM, index, 0, new ItemStack(item));
    }

    /**
     * @return the number of entry slots of the config that hold an item
     */
    static int entryCount(SealConfig config) {
        if (!(config instanceof SealConfig.ItemsSettings items)) {
            return 0;
        }
        return (int) SealConfig.itemSlots(items.items()).stream().filter(stack -> !stack.isEmpty()).count();
    }

    /**
     * @return the item of the entry slot at the index, empty if the slot is empty or the config has no Items filter
     */
    static ItemStack slot(SealConfig config, int index) {
        if (!(config instanceof SealConfig.ItemsSettings items)) {
            return ItemStack.EMPTY;
        }
        return SealConfig.itemSlots(items.items()).get(index);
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
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        standNear(helper, player, 2);
        SealMenu menu = menuFor(helper, player);

        menu.apply(player, addItem(0, Items.COBBLESTONE));
        helper.assertTrue(entryCount(current(helper)) == 1, "The item edit should add one entry");
        helper.assertTrue(slot(current(helper), 0).is(Items.COBBLESTONE), "The entry should be cobblestone");

        menu.apply(player, action(SealAction.Kind.RESPECT_DATA, 0, 1, ItemStack.EMPTY));
        helper.assertTrue(itemsOf(current(helper)).items().respectDataComponents(), "The components edit should turn the component option on");

        menu.apply(player, action(SealAction.Kind.SET_ITEM, 0, 0, ItemStack.EMPTY));
        helper.assertTrue(entryCount(current(helper)) == 0, "The remove edit should remove the entry");
        helper.succeed();
    }

    /**
     * Invalid edits are refused and change nothing: unknown modes and attribute modes, no-op kinds, empty or duplicate items, a rule without a
     * reference, and out-of-range indices.
     */
    public static void sealMenuRejectsInvalidEdits(GameTestHelper helper) {
        sealOnChest(helper);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        standNear(helper, player, 2);
        SealMenu menu = menuFor(helper, player);

        menu.apply(player, action(SealAction.Kind.ATTRIBUTE_MODE, 0, 9, ItemStack.EMPTY));
        helper.assertTrue(current(helper) instanceof SealConfig.ItemsSettings && entryCount(current(helper)) == 0, "An attribute edit on an item seal should be refused");

        menu.apply(player, action(SealAction.Kind.NONE, 0, 0, ItemStack.EMPTY));
        menu.apply(player, action(SealAction.Kind.SET_ITEM, 0, 0, ItemStack.EMPTY));
        menu.apply(player, action(SealAction.Kind.SET_ITEM, SealConfig.MAX_ENTRIES, 0, new ItemStack(Items.COBBLESTONE)));
        helper.assertTrue(entryCount(current(helper)) == 0, "No-op, empty and out-of-range edits should change nothing");

        menu.apply(player, addItem(0, Items.COBBLESTONE));
        menu.apply(player, addItem(1, Items.COBBLESTONE));
        helper.assertTrue(entryCount(current(helper)) == 2, "A slot may hold an item another slot holds, as the library's filter allows");

        menu.apply(player, addRule(libraryCandidates(new ItemStack(Items.OAK_PLANKS), helper).get(0).rule()));
        helper.assertTrue(current(helper) instanceof SealConfig.ItemsSettings && entryCount(current(helper)) == 2, "An attribute rule on an item seal should be refused");
        helper.succeed();
    }

    /**
     * An attribute seal refuses the item seal's edits, and its own invalid edits: an unknown attribute mode, and a rule without a reference item.
     */
    public static void sealMenuRejectsInvalidAttributeEdits(GameTestHelper helper) {
        sealAttributesOnChest(helper);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        standNear(helper, player, 2);
        SealMenu menu = menuFor(helper, player);

        menu.apply(player, addItem(0, Items.COBBLESTONE));
        helper.assertTrue(current(helper) instanceof SealConfig.AttributeSettings && entryCount(current(helper)) == 0,
                "An item edit on an attribute seal should be refused");

        menu.apply(player, action(SealAction.Kind.ATTRIBUTE_MODE, 0, 7, ItemStack.EMPTY));
        helper.assertTrue(attributesOf(current(helper)).attributes().mode() == AttributeFilterMode.MATCH_ANY, "An unknown attribute mode should be refused");

        menu.apply(player, addRule(libraryCandidates(new ItemStack(Items.OAK_PLANKS), helper).get(0).rule()));
        helper.assertTrue(attributesOf(current(helper)).attributes().rules().isEmpty(), "A rule without a reference item should be refused");
        helper.succeed();
    }

    /**
     * The entry limit: eighteen items fit, a nineteenth is refused.
     */
    public static void sealMenuEntryLimitIsEighteen(GameTestHelper helper) {
        helper.assertTrue(SealConfig.MAX_ENTRIES == 18, "The seal should keep eighteen entries, MAX_ENTRIES is " + SealConfig.MAX_ENTRIES);
        sealOnChest(helper);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        standNear(helper, player, 2);
        SealMenu menu = menuFor(helper, player);

        for (int index = 0; index < DISTINCT_ITEMS.size(); index++) {
            menu.apply(player, addItem(index, DISTINCT_ITEMS.get(index)));
        }
        helper.assertTrue(entryCount(current(helper)) == SealConfig.MAX_ENTRIES,
                "Eighteen distinct items should fit, the seal holds " + entryCount(current(helper)));
        menu.apply(player, addItem(SealConfig.MAX_ENTRIES, Items.STONE));
        helper.assertTrue(entryCount(current(helper)) == SealConfig.MAX_ENTRIES, "A slot past the eighteenth should be refused");
        helper.succeed();
    }

    /**
     * A player far from the seal cannot change its settings, even with the menu open.
     */
    public static void sealMenuRefusesFarPlayer(GameTestHelper helper) {
        sealOnChest(helper);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        standNear(helper, player, 20);
        SealMenu menu = menuFor(helper, player);

        menu.apply(player, addItem(0, Items.STONE));
        helper.assertTrue(entryCount(current(helper)) == 0, "A player far from the seal should not change it");
        helper.succeed();
    }

    /**
     * Attribute rules are the library's own candidates for the reference item. A candidate of a type other than tags is accepted, a forged
     * payload or type is refused, a rule is kept once, and the inverted flag is kept.
     */
    public static void sealMenuAttributeRulesAreTheLibrarysOwn(GameTestHelper helper) {
        sealAttributesOnChest(helper);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        standNear(helper, player, 2);
        SealMenu menu = menuFor(helper, player);

        menu.apply(player, action(SealAction.Kind.SET_REFERENCE, 0, 0, new ItemStack(Items.OAK_PLANKS)));
        helper.assertTrue(attributesOf(current(helper)).attributes().referenceStack().is(Items.OAK_PLANKS), "The reference should be the planks");

        List<AttributeCandidate> candidates = libraryCandidates(new ItemStack(Items.OAK_PLANKS), helper);
        AttributeCandidate tag = candidates.stream().filter(candidate -> candidate.rule().typeId().getPath().equals("in_tag")).findFirst().orElseThrow();
        AttributeCandidate other = candidates.stream().filter(candidate -> !candidate.rule().typeId().getPath().equals("in_tag")).findFirst()
                .orElseThrow(() -> new IllegalStateException("The library should offer a non-tag attribute for oak planks"));

        menu.apply(player, addRule(tag.rule()));
        helper.assertTrue(attributesOf(current(helper)).attributes().rules().size() == 1, "A library tag candidate should be accepted");

        menu.apply(player, addRule(other.rule()));
        helper.assertTrue(attributesOf(current(helper)).attributes().rules().size() == 2, "A library candidate of another type should be accepted");

        menu.apply(player, addRule(tag.rule()));
        helper.assertTrue(attributesOf(current(helper)).attributes().rules().size() == 2, "A rule should be kept once");

        AttributeRule forgedPayload = new AttributeRule(tag.rule().typeId(), forgedPayload(), false);
        menu.apply(player, addRule(forgedPayload));
        AttributeRule unknownType = new AttributeRule(Identifier.fromNamespaceAndPath("codedefinedgui", "nope"), tag.rule().payload(), false);
        menu.apply(player, addRule(unknownType));
        helper.assertTrue(attributesOf(current(helper)).attributes().rules().size() == 2, "A forged payload or an unknown type should be refused");

        menu.apply(player, action(SealAction.Kind.INVERT_RULE, 1, 0, ItemStack.EMPTY));
        helper.assertTrue(attributesOf(current(helper)).attributes().rules().get(1).inverted(), "The rule should be inverted");

        AttributeRule invertedTag = new AttributeRule(tag.rule().typeId(), tag.rule().payload(), true);
        menu.apply(player, addRule(invertedTag));
        helper.assertTrue(attributesOf(current(helper)).attributes().rules().size() == 3 && attributesOf(current(helper)).attributes().rules().get(2).inverted(),
                "A library candidate may be added inverted");

        menu.apply(player, action(SealAction.Kind.REMOVE_RULE, 0, 0, ItemStack.EMPTY));
        helper.assertTrue(attributesOf(current(helper)).attributes().rules().size() == 2, "The rule should be removed");
        helper.succeed();
    }

    /**
     * The rule limit is the seal's own, sixteen, and a seventeenth rule is refused. The candidates are used both plain and inverted.
     */
    public static void sealMenuRuleLimitIsSixteen(GameTestHelper helper) {
        helper.assertTrue(SealConfig.MAX_RULES == 16, "The seal should keep sixteen rules, MAX_RULES is " + SealConfig.MAX_RULES);
        sealAttributesOnChest(helper);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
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
        helper.assertTrue(attributesOf(current(helper)).attributes().rules().size() == SealConfig.MAX_RULES,
                "The seal should stop at sixteen rules, it holds " + attributesOf(current(helper)).attributes().rules().size());
        helper.succeed();
    }
    /**
     * A stylus click on a seal with a golem selected acts on the container behind the seal: it links the chest to the golem.
     */
    public static void stylusOnSealWithGolemActsOnContainer(GameTestHelper helper) {
        sealOnChest(helper);
        ServerPlayer player = MockPlayers.serverPlayer(helper);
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
        ServerPlayer player = MockPlayers.serverPlayer(helper);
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
        // The item's tooltip: an item is not placed, so its contents line says the container shows once it is placed.
        List<Component> contents = SealText.lines(SealConfig.ItemsSettings.EMPTY);
        helper.assertTrue(contents.size() == 1 && keyOf(contents.get(0)).equals("tooltip.principiamagica.clay_seal.contents.held"),
                "A default seal item should say it shows its contents once placed, lines are " + contents);

        helper.assertTrue(keyOf(SealText.lines(SealConfig.ItemsSettings.EMPTY).get(0))
                        .equals("tooltip.principiamagica.clay_seal.contents.held"),
                "Items without entries should fall back to the contents line");
        helper.assertTrue(keyOf(SealText.lines(SealConfig.AttributeSettings.EMPTY).get(0))
                        .equals("tooltip.principiamagica.clay_attribute_seal.contents.held"),
                "Attributes without rules should fall back to the contents line");

        // Jade's line for a placed seal, which shows its container now.
        helper.assertTrue(keyOf(SealText.lines(false, SealKind.ITEMS, 0, false, false, true).get(0))
                        .equals("tooltip.principiamagica.clay_seal.contents"),
                "A placed seal without filters should say it shows its contents");

        SealConfig.ItemsSettings items = SealGameTests.itemsConfig(Items.COBBLESTONE, Items.DIRT);
        List<Component> itemLines = SealText.lines(items);
        helper.assertTrue(itemLines.size() == 1 && keyOf(itemLines.get(0)).equals("tooltip.principiamagica.clay_seal.items"),
                "Items with entries should say so, lines are " + itemLines);
        helper.assertTrue(((TranslatableContents) itemLines.get(0).getContents()).getArgs()[0].equals(2), "The items line should count two entries");

        SealConfig respect = items.withItems(new ListFilterState(items.items().entries(), ListFilterMode.ALLOW, true));
        List<Component> respectLines = SealText.lines(respect);
        helper.assertTrue(respectLines.size() == 2 && keyOf(respectLines.get(1)).equals("tooltip.principiamagica.clay_seal.respect_data"),
                "The data option should add its line, lines are " + respectLines);

        SealConfig deny = items.withItems(new ListFilterState(items.items().entries(), ListFilterMode.DENY, false));
        List<Component> denyLines = SealText.lines(deny);
        helper.assertTrue(denyLines.size() == 1 && keyOf(denyLines.get(0)).equals("tooltip.principiamagica.clay_seal.items.deny"),
                "A deny filter should say so, lines are " + denyLines);
        helper.succeed();
    }

    /**
     * The open data is the target, then the config: the server writes it for a held seal and for a placed one, and the menu reads it back on the
     * client. Reading it back gives the same target and the same config, so the screen opens with what the server had, and the buffer holds nothing
     * else.
     */
    public static void sealOpenDataRoundTrips(GameTestHelper helper) {
        SealConfig items = new SealConfig.ItemsSettings(new ListFilterState(
                ItemContainerContents.fromItems(List.of(new ItemStack(Items.IRON_INGOT))), ListFilterMode.DENY, true));
        SealConfig attributes = new SealConfig.AttributeSettings(
                new AttributeFilterState(new ItemStack(Items.OAK_PLANKS), AttributeFilterMode.MATCH_ANY, List.of()),
                new ItemStack(Items.OAK_PLANKS));
        List<SealTarget> targets = List.of(new SealTarget.Held(4), new SealTarget.Placed(new BlockPos(12, 64, -7)));

        for (SealConfig config : List.of(items, attributes)) {
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            for (SealTarget target : targets) {
                SealTarget.STREAM_CODEC.encode(buf, target);
                SealConfig.STREAM_CODEC.encode(buf, config);
            }

            for (SealTarget target : targets) {
                helper.assertTrue(SealTarget.STREAM_CODEC.decode(buf).equals(target), "The target should read back as it was written: " + target);
                SealConfig read = SealConfig.STREAM_CODEC.decode(buf);
                helper.assertTrue(read.kind() == config.kind(), "The config should read back with its kind, for " + config);
                helper.assertTrue(read.equals(config), "The config should read back equal to what was written, for " + target);
                helper.assertTrue(read.hashCode() == config.hashCode(), "Equal configs should hash alike, for " + target);
            }
            helper.assertTrue(buf.readableBytes() == 0, "The open data should be read to its end, " + buf.readableBytes() + " bytes are left");
        }
        helper.succeed();
    }
}
