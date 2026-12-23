// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterMode;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealEdits;
import com.klikli_dev.principiamagica.content.seal.SealEntry;
import com.klikli_dev.principiamagica.content.seal.SealMenu;
import com.klikli_dev.principiamagica.content.seal.SealMode;
import com.klikli_dev.principiamagica.content.seal.SealText;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Tests of the seal's settings: the edits the screen sends are applied on the server, invalid edits change nothing, and the stylus opens the
 * settings or acts on the container behind the seal.
 */
public class SealSettingsGameTests {
    private static final BlockPos CHEST_POS = new BlockPos(4, 2, 0);
    private static final BlockPos SEAL_POS = new BlockPos(5, 2, 0);

    private static void sealOnChest(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        helper.setBlock(CHEST_POS, Blocks.CHEST);
        SealGameTests.seal(helper, SEAL_POS, Direction.EAST, SealConfig.DEFAULT);
    }

    /**
     * Puts the player the given distance from the seal, on the z side.
     */
    private static void standNear(GameTestHelper helper, ServerPlayer player, double distance) {
        Vec3 pos = Vec3.atCenterOf(helper.absolutePos(SEAL_POS)).add(0, 0, distance);
        player.setPos(pos.x, pos.y, pos.z);
    }

    /**
     * The menu the server opens for the seal, over the seal's current config.
     */
    private static SealMenu menuFor(GameTestHelper helper, ServerPlayer player) {
        SealBlockEntity seal = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class);
        return new SealMenu(0, player.getInventory(), helper.absolutePos(SEAL_POS), seal.config(), seal);
    }

    private static SealConfig current(GameTestHelper helper) {
        return helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).config();
    }

    private static SealAction action(SealAction.Kind kind, int index, int value, ItemStack stack) {
        return new SealAction(kind, index, value, stack);
    }

    private static SealAction addItem(Item item) {
        return action(SealAction.Kind.ADD_ITEM, 0, 0, new ItemStack(item));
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
     * Every invalid edit is refused and changes nothing: unknown modes, no-op kinds, empty or duplicate items, a seventh entry, rules without a reference.
     */
    public static void sealMenuRejectsInvalidEdits(GameTestHelper helper) {
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        standNear(helper, player, 2);
        SealMenu menu = menuFor(helper, player);

        menu.apply(player, action(SealAction.Kind.MODE, 0, 9, ItemStack.EMPTY));
        helper.assertTrue(current(helper).mode() == SealMode.CONTENTS, "An unknown mode should be refused");

        menu.apply(player, action(SealAction.Kind.NONE, 0, 0, ItemStack.EMPTY));
        menu.apply(player, action(SealAction.Kind.ADD_ITEM, 0, 0, ItemStack.EMPTY));
        menu.apply(player, action(SealAction.Kind.REMOVE_ENTRY, 3, 0, ItemStack.EMPTY));
        helper.assertTrue(current(helper).entries().isEmpty(), "No-op, empty and out-of-range edits should change nothing");

        menu.apply(player, addItem(Items.COBBLESTONE));
        menu.apply(player, addItem(Items.COBBLESTONE));
        helper.assertTrue(current(helper).entries().size() == 1, "A duplicate item should be refused");

        menu.apply(player, addItem(Items.DIRT));
        menu.apply(player, addItem(Items.STONE));
        menu.apply(player, addItem(Items.SAND));
        menu.apply(player, addItem(Items.GRAVEL));
        helper.assertTrue(current(helper).entries().size() == SealConfig.MAX_ENTRIES, "Five entries should fit");
        menu.apply(player, addItem(Items.CLAY_BALL));
        helper.assertTrue(current(helper).entries().size() == SealConfig.MAX_ENTRIES, "A sixth entry should be refused");

        menu.apply(player, action(SealAction.Kind.ADD_TAG_RULE, 0, 0, ItemStack.EMPTY));
        helper.assertTrue(current(helper).attributes().rules().isEmpty(), "A tag rule without a reference item should be refused");

        menu.apply(player, action(SealAction.Kind.ATTRIBUTE_MODE, 0, 7, ItemStack.EMPTY));
        helper.assertTrue(current(helper).attributes().mode() == AttributeFilterMode.MATCH_ANY, "An unknown attribute mode should be refused");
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

        menu.apply(player, action(SealAction.Kind.MODE, 0, SealMode.ITEMS.ordinal(), ItemStack.EMPTY));
        helper.assertTrue(current(helper).mode() == SealMode.CONTENTS, "A player far from the seal should not change it");
        helper.succeed();
    }

    /**
     * A tag entry takes the first tag of its item, and its icon can be moved to the other items of the tag. Toggling back gives the item again.
     */
    public static void sealMenuTagEntriesFollowTheirItem(GameTestHelper helper) {
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        standNear(helper, player, 2);
        SealMenu menu = menuFor(helper, player);
        TagKey<Item> firstTag = SealEdits.referenceTags(new ItemStack(Items.OAK_PLANKS)).get(0);

        menu.apply(player, action(SealAction.Kind.ADD_ITEM, 0, 0, new ItemStack(Items.OAK_PLANKS)));
        menu.apply(player, action(SealAction.Kind.TOGGLE_TAG, 0, 0, ItemStack.EMPTY));
        SealEntry tagged = current(helper).entries().get(0);
        helper.assertTrue(tagged.tag().isPresent() && tagged.tag().get().equals(firstTag), "Toggling an item should make a tag entry of its first tag");

        menu.apply(player, action(SealAction.Kind.NEXT_TAG_ICON, 0, 0, ItemStack.EMPTY));
        SealEntry moved = current(helper).entries().get(0);
        helper.assertTrue(moved.tag().isPresent() && moved.tag().get().equals(firstTag), "Moving the icon should keep the tag");
        helper.assertTrue(!moved.stack().is(Items.OAK_PLANKS), "Moving the icon should show another item of the tag");

        menu.apply(player, action(SealAction.Kind.TOGGLE_TAG, 0, 0, ItemStack.EMPTY));
        SealEntry item = current(helper).entries().get(0);
        helper.assertTrue(item.tag().isEmpty() && item.stack().is(moved.stack().getItem()), "Toggling a tag entry should give back its icon as an item");

        menu.apply(player, action(SealAction.Kind.NEXT_TAG_ICON, 0, 0, ItemStack.EMPTY));
        helper.assertTrue(current(helper).entries().get(0).tag().isEmpty(), "The icon of an item entry should not move");
        helper.succeed();
    }

    /**
     * The Attributes rules follow the reference item's tags: a rule uses one of them, an unknown index is refused, a rule is kept once, and
     * can be inverted, removed and the match mode set.
     */
    public static void sealMenuAttributeRulesFollowReference(GameTestHelper helper) {
        sealOnChest(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        standNear(helper, player, 2);
        SealMenu menu = menuFor(helper, player);

        menu.apply(player, action(SealAction.Kind.SET_REFERENCE, 0, 0, new ItemStack(Items.OAK_PLANKS)));
        helper.assertTrue(current(helper).attributes().referenceStack().is(Items.OAK_PLANKS), "The reference should be the planks");

        List<TagKey<Item>> tags = SealEdits.referenceTags(new ItemStack(Items.OAK_PLANKS));
        int planks = tags.indexOf(ItemTags.PLANKS);
        helper.assertTrue(planks >= 0, "Oak planks should be in the planks tag");

        menu.apply(player, action(SealAction.Kind.ADD_TAG_RULE, 0, 999, ItemStack.EMPTY));
        helper.assertTrue(current(helper).attributes().rules().isEmpty(), "A rule for an unknown tag index should be refused");

        menu.apply(player, action(SealAction.Kind.ADD_TAG_RULE, 0, planks, ItemStack.EMPTY));
        menu.apply(player, action(SealAction.Kind.ADD_TAG_RULE, 0, planks, ItemStack.EMPTY));
        helper.assertTrue(current(helper).attributes().rules().size() == 1, "A rule should be kept once");

        menu.apply(player, action(SealAction.Kind.INVERT_RULE, 0, 0, ItemStack.EMPTY));
        helper.assertTrue(current(helper).attributes().rules().get(0).inverted(), "The rule should be inverted");

        menu.apply(player, action(SealAction.Kind.ATTRIBUTE_MODE, 0, AttributeFilterMode.DENY.ordinal(), ItemStack.EMPTY));
        helper.assertTrue(current(helper).attributes().mode() == AttributeFilterMode.DENY, "The attribute mode should be set");

        menu.apply(player, action(SealAction.Kind.REMOVE_RULE, 0, 0, ItemStack.EMPTY));
        helper.assertTrue(current(helper).attributes().rules().isEmpty(), "The rule should be removed");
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

        helper.assertTrue(SealText.lines(SealConfig.DEFAULT.withMode(SealMode.ITEMS)).size() == 1
                        && keyOf(SealText.lines(SealConfig.DEFAULT.withMode(SealMode.ITEMS)).get(0)).equals("tooltip.principiamagica.clay_seal.contents"),
                "Items without entries should fall back to the contents line");
        helper.assertTrue(keyOf(SealText.lines(SealConfig.DEFAULT.withMode(SealMode.ATTRIBUTES)).get(0)).equals("tooltip.principiamagica.clay_seal.contents"),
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
}
