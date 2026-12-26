// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.codedefinedgui.CodeDefinedGui;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterState;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeRule;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterMode;
import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterState;
import com.klikli_dev.principiamagica.content.seal.SealBlock;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealDisplay;
import com.klikli_dev.principiamagica.content.seal.SealKind;
import com.klikli_dev.principiamagica.content.seal.SealItem;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Tests of the clay seal as a block: placement, support loss, the configuration kept on the item, clicks forwarded to the container
 * behind it, the matching rules of each mode, the display, and the codecs.
 */
public class SealBlockGameTests {
    private static final BlockPos CHEST_POS = new BlockPos(4, 2, 0);
    private static final BlockPos SEAL_POS = new BlockPos(5, 2, 0);

    /**
     * A seal on the east side of the chest at CHEST_POS, configured with the config.
     */
    private static void sealOnChest(GameTestHelper helper, SealConfig config) {
        StorageGameTests.buildFloor(helper);
        helper.setBlock(CHEST_POS, Blocks.CHEST);
        SealGameTests.seal(helper, SEAL_POS, Direction.EAST, config);
    }

    private static SealConfig.ItemsSettings items(Item... items) {
        return SealGameTests.itemsConfig(items);
    }

    /**
     * An Items configuration in allow mode with one entry per stack, the entries matched as the library's list filter matches them.
     */
    private static SealConfig.ItemsSettings itemsOf(ItemStack... stacks) {
        return SealConfig.ItemsSettings.EMPTY
                .withItems(new ListFilterState(ItemContainerContents.fromItems(List.of(stacks)), ListFilterMode.ALLOW, false));
    }

    /**
     * The configuration with the Items filter's respect option set.
     */
    private static SealConfig.ItemsSettings respecting(SealConfig.ItemsSettings config, boolean respect) {
        ListFilterState items = config.items();
        return config.withItems(new ListFilterState(items.entries(), items.mode(), respect));
    }

    /**
     * Breaking the chest takes the seal with it: the seal only stands while its support has an item handler.
     */
    public static void sealPopsOffWhenSupportLosesHandler(GameTestHelper helper) {
        sealOnChest(helper, SealConfig.ItemsSettings.EMPTY);
        helper.setBlock(CHEST_POS, Blocks.AIR);

        helper.runAfterDelay(2, () -> {
            helper.assertTrue(!helper.getBlockState(SEAL_POS).is(BlockRegistry.CLAY_SEAL.get()), "The seal should pop off when its chest is gone");
            helper.succeed();
        });
    }

    /**
     * Breaking a configured seal drops it with its configuration on the item.
     */
    public static void sealBreakKeepsConfigOnItem(GameTestHelper helper) {
        SealConfig config = items(Items.COBBLESTONE, Items.DIRT);
        sealOnChest(helper, config);
        BlockState state = helper.getBlockState(SEAL_POS);
        SealBlockEntity seal = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class);

        List<ItemStack> drops = Block.getDrops(state, helper.getLevel(), helper.absolutePos(SEAL_POS), seal, null, ItemStack.EMPTY);
        helper.assertTrue(drops.size() == 1 && drops.get(0).is(ItemRegistry.CLAY_SEAL.get()), "A seal should drop one clay seal, got " + drops);
        helper.assertTrue(config.equals(drops.get(0).get(SealItem.componentOf(SealKind.ITEMS))), "The dropped seal should keep its configuration");
        helper.succeed();
    }

    /**
     * A default seal drops without a configuration, so it is the same item as a new seal and stacks with it.
     */
    public static void sealDefaultDropStacks(GameTestHelper helper) {
        sealOnChest(helper, SealConfig.ItemsSettings.EMPTY);
        BlockState state = helper.getBlockState(SEAL_POS);
        SealBlockEntity seal = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class);

        List<ItemStack> drops = Block.getDrops(state, helper.getLevel(), helper.absolutePos(SEAL_POS), seal, null, ItemStack.EMPTY);
        ItemStack drop = drops.get(0);
        helper.assertTrue(!drop.has(SealItem.componentOf(SealKind.ITEMS)), "A default seal should carry no configuration");
        helper.assertTrue(ItemStack.isSameItemSameComponents(drop, new ItemStack(ItemRegistry.CLAY_SEAL.get())), "A default seal should be the plain seal item");
        helper.assertTrue(drop.getMaxStackSize() > 1, "A seal should stack");
        helper.succeed();
    }

    /**
     * A seal placed from an item takes the configuration of the item.
     */
    public static void sealPlacementRestoresConfig(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        helper.setBlock(CHEST_POS, Blocks.CHEST);
        SealConfig config = respecting(items(Items.DIRT), true);
        ItemStack stack = new ItemStack(ItemRegistry.CLAY_SEAL.get());
        stack.set(SealItem.componentOf(SealKind.ITEMS), config);

        helper.setBlock(SEAL_POS, BlockRegistry.CLAY_SEAL.get().defaultBlockState().setValue(SealBlock.MORE, false));
        helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).applyComponentsFromItemStack(stack);
        helper.assertTrue(config.equals(helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).config()), "The placed seal should take the item's configuration");
        helper.succeed();
    }

    /**
     * A click on a seal next to a single chest opens the chest, as a click on the chest does.
     */
    public static void sealClickOpensSingleChest(GameTestHelper helper) {
        sealOnChest(helper, SealConfig.ItemsSettings.EMPTY);
        ServerPlayer player = MockPlayers.serverPlayer(helper);

        clickSeal(helper, player, SEAL_POS, Direction.EAST);
        helper.assertTrue(player.containerMenu instanceof ChestMenu, "A click on the seal should open the chest behind it, menu is " + player.containerMenu);
        helper.succeed();
    }

    /**
     * A seal on one half of a double chest opens the whole double chest.
     */
    public static void sealClickOpensDoubleChest(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.doubleChest(helper);
        SealGameTests.seal(helper, new BlockPos(2, 2, 3), Direction.NORTH, SealConfig.ItemsSettings.EMPTY);
        ServerPlayer player = MockPlayers.serverPlayer(helper);

        clickSeal(helper, player, new BlockPos(2, 2, 3), Direction.NORTH);
        helper.assertTrue(player.containerMenu instanceof ChestMenu, "A click on a seal of a double chest should open the chest, menu is " + player.containerMenu);
        helper.succeed();
    }

    /**
     * The use of the seal, as a player's click on its face, forwarded to the block behind it.
     */
    private static void clickSeal(GameTestHelper helper, ServerPlayer player, BlockPos rel, Direction face) {
        BlockPos abs = helper.absolutePos(rel);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), face, abs, false);
        helper.getLevel().getBlockState(abs).useWithoutItem(helper.getLevel(), player, hit);
    }

    /**
     * An Items entry matches its item alone when the data is ignored, and the item with its data too when the data is respected.
     */
    public static void sealComponentOptionIsRespected(GameTestHelper helper) {
        ItemStack named = new ItemStack(Items.IRON_SWORD);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Bob"));
        SealConfig.ItemsSettings strict = respecting(itemsOf(named), true);
        SealConfig.ItemsSettings loose = respecting(strict, false);
        ItemStack plain = new ItemStack(Items.IRON_SWORD);

        helper.assertTrue(strict.matches(named, helper.getLevel()), "The named sword matches the named entry");
        helper.assertTrue(!strict.matches(plain, helper.getLevel()), "With data respected, a plain sword does not match the named entry");
        helper.assertTrue(loose.matches(plain, helper.getLevel()), "With data ignored, any sword matches");
        helper.succeed();
    }

    /**
     * Items in deny mode admit what the entries do not match: with planks listed, dirt is admitted and planks are not.
     */
    public static void sealItemsDenyAdmitsOnlyListed(GameTestHelper helper) {
        SealConfig deny = SealConfig.ItemsSettings.EMPTY.withItems(new ListFilterState(
                ItemContainerContents.fromItems(List.of(new ItemStack(Items.OAK_PLANKS))), ListFilterMode.DENY, false));

        helper.assertTrue(deny.filters(), "A deny with an entry filters");
        helper.assertTrue(!deny.matches(new ItemStack(Items.OAK_PLANKS), helper.getLevel()), "Listed planks are denied");
        helper.assertTrue(deny.matches(new ItemStack(Items.DIRT), helper.getLevel()), "Unlisted dirt is not denied");
        helper.succeed();
    }

    /**
     * Deny admits what the rule does not match: with a deny on planks, dirt is admitted and planks are not.
     */
    public static void sealDenyAdmitsOnlyUnlisted(GameTestHelper helper) {
        CompoundTag payload = new CompoundTag();
        payload.putString("id", "minecraft:planks");
        AttributeRule planks = new AttributeRule(Identifier.fromNamespaceAndPath(CodeDefinedGui.MODID, "in_tag"), CustomData.of(payload), false);
        SealConfig deny = SealConfig.AttributeSettings.EMPTY
                .withAttributes(new AttributeFilterState(ItemStack.EMPTY, AttributeFilterMode.DENY, List.of(planks)));

        helper.assertTrue(deny.filters(), "A deny with a rule filters");
        helper.assertTrue(!deny.matches(new ItemStack(Items.OAK_PLANKS), helper.getLevel()), "Planks are denied");
        helper.assertTrue(deny.matches(new ItemStack(Items.DIRT), helper.getLevel()), "Dirt is not denied");
        helper.succeed();
    }

    /**
     * A selected filter without entries or rules does not filter: the seal shows its container's contents.
     */
    public static void sealUnconfiguredModesCountAsContents(GameTestHelper helper) {
        SealConfig items = SealConfig.ItemsSettings.EMPTY;
        SealConfig attributes = SealConfig.AttributeSettings.EMPTY;
        helper.assertTrue(!items.filters(), "Items without entries should not filter");
        helper.assertTrue(!attributes.filters(), "Attributes without rules should not filter");
        helper.assertTrue(!items.matches(new ItemStack(Items.DIRT), helper.getLevel()), "An unconfigured seal matches nothing");
        helper.succeed();
    }

    /**
     * Contents mode shows the first two kinds the chest holds, and the more mark for a third.
     */
    public static void sealDisplayShowsFirstKindsOfContents(GameTestHelper helper) {
        sealOnChest(helper, SealConfig.ItemsSettings.EMPTY);
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.COBBLESTONE, 1), new ItemStack(Items.DIRT, 1), new ItemStack(Items.SAND, 1));

        helper.runAfterDelay(2, () -> {
            helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).refreshDisplay();
            SealDisplay display = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).display();
            helper.assertTrue(display.icons().size() == 2 && display.more(), "Contents should show two kinds and the more mark, got " + display);
            helper.assertTrue(display.icons().get(0).is(Items.COBBLESTONE) && display.icons().get(1).is(Items.DIRT), "The first kinds in slot order should show");
            helper.assertTrue(helper.getBlockState(SEAL_POS).getValue(SealBlock.MORE), "The more mark should be shown on the seal");
            helper.succeed();
        });
    }

    /**
     * Items mode shows its entries: three entries show two icons and the more mark, and one entry shows one icon without it.
     */
    public static void sealDisplayFollowsEntries(GameTestHelper helper) {
        sealOnChest(helper, items(Items.STONE, Items.DIRT, Items.SAND));

        helper.runAfterDelay(2, () -> {
            SealBlockEntity seal = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class);
            helper.assertTrue(seal.display().icons().size() == 2 && seal.display().more(), "Three entries should show two icons and the more mark, got " + seal.display());
            helper.assertTrue(helper.getBlockState(SEAL_POS).getValue(SealBlock.MORE), "The more mark should be part of the block state");

            seal.setConfig(items(Items.STONE));
            helper.assertTrue(seal.display().icons().size() == 1 && !seal.display().more(), "One entry should show one icon, got " + seal.display());
            helper.assertTrue(!helper.getBlockState(SEAL_POS).getValue(SealBlock.MORE), "The more mark should go away with the display");
            helper.succeed();
        });
    }

    /**
     * An Items configuration in deny mode with one entry per stack: the seal filters out the listed items.
     */
    private static SealConfig.ItemsSettings deniedItemsOf(ItemStack... stacks) {
        return SealConfig.ItemsSettings.EMPTY
                .withItems(new ListFilterState(ItemContainerContents.fromItems(List.of(stacks)), ListFilterMode.DENY, false));
    }

    /**
     * An Attributes configuration in deny mode with a rule for planks.
     */
    private static SealConfig.AttributeSettings deniedPlanks() {
        CompoundTag payload = new CompoundTag();
        payload.putString("id", "minecraft:planks");
        AttributeRule planks = new AttributeRule(Identifier.fromNamespaceAndPath(CodeDefinedGui.MODID, "in_tag"), CustomData.of(payload), false);
        return SealConfig.AttributeSettings.EMPTY
                .withAttributes(new AttributeFilterState(ItemStack.EMPTY, AttributeFilterMode.DENY, List.of(planks)));
    }

    /**
     * The inverted badge shows while the items filter denies its entries, and goes when the filter is switched to allow.
     */
    public static void sealInvertedBadgeFollowsDenyMode(GameTestHelper helper) {
        sealOnChest(helper, deniedItemsOf(new ItemStack(Items.STONE)));

        helper.runAfterDelay(2, () -> {
            SealBlockEntity seal = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class);
            helper.assertTrue(seal.display().inverted(), "A deny with entries should be inverted, got " + seal.display());
            helper.assertTrue(helper.getBlockState(SEAL_POS).getValue(SealBlock.INVERTED), "The badge should be part of the block state");

            seal.setConfig(items(Items.STONE));
            helper.assertTrue(!seal.display().inverted(), "An allow should not be inverted, got " + seal.display());
            helper.assertTrue(!helper.getBlockState(SEAL_POS).getValue(SealBlock.INVERTED), "The badge should go when the filter allows");

            seal.setConfig(deniedItemsOf(new ItemStack(Items.STONE)));
            helper.assertTrue(helper.getBlockState(SEAL_POS).getValue(SealBlock.INVERTED), "The badge should come back with the deny");
            helper.succeed();
        });
    }

    /**
     * No badge for a deny without entries, which filters nothing. The attribute seal has no badge at all: its block has no inverted state, even
     * in deny mode.
     */
    public static void sealInvertedBadgeNotForEmptyOrAttributes(GameTestHelper helper) {
        sealOnChest(helper, deniedItemsOf());

        helper.runAfterDelay(2, () -> {
            SealBlockEntity seal = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class);
            helper.assertTrue(!seal.display().inverted() && !helper.getBlockState(SEAL_POS).getValue(SealBlock.INVERTED),
                    "An empty deny should not show the badge, got " + seal.display());
            helper.succeed();
        });
    }

    /**
     * An attribute seal in deny mode shows no badge, and its block has no inverted state to show one with.
     */
    public static void sealAttributeSealHasNoBadge(GameTestHelper helper) {
        sealOnChest(helper, deniedPlanks());

        helper.runAfterDelay(2, () -> {
            SealBlockEntity seal = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class);
            helper.assertTrue(!seal.display().inverted(), "The attribute filter should not show the badge, got " + seal.display());
            helper.assertTrue(!helper.getBlockState(SEAL_POS).hasProperty(SealBlock.INVERTED),
                    "The attribute seal's block should have no inverted state");
            helper.succeed();
        });
    }

    /**
     * The more mark and the badge change in one update. After a change that leaves the state as it should be, a refresh has nothing to update.
     */
    public static void sealMoreAndBadgeChangeInOneUpdate(GameTestHelper helper) {
        sealOnChest(helper, deniedItemsOf(new ItemStack(Items.STONE), new ItemStack(Items.DIRT), new ItemStack(Items.SAND)));

        helper.runAfterDelay(2, () -> {
            SealBlockEntity seal = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class);
            BlockState before = helper.getBlockState(SEAL_POS);
            helper.assertTrue(before.getValue(SealBlock.MORE) && before.getValue(SealBlock.INVERTED), "Three denied entries should show both marks");

            seal.setConfig(deniedItemsOf(new ItemStack(Items.STONE)));
            helper.assertTrue(helper.getBlockState(SEAL_POS).equals(before.setValue(SealBlock.MORE, false)),
                    "One denied entry should clear the more mark and keep the badge, got " + helper.getBlockState(SEAL_POS));
            helper.assertTrue(!seal.refreshDisplay(), "A refresh after the change should have nothing to update");
            helper.succeed();
        });
    }

    /**
     * A seal placed before the badge existed has a display that does not change, but no badge. The next refresh sets it.
     */
    public static void sealBadgeIsSetOnUnchangedDisplay(GameTestHelper helper) {
        sealOnChest(helper, deniedItemsOf(new ItemStack(Items.STONE)));

        helper.runAfterDelay(2, () -> {
            helper.setBlock(SEAL_POS, helper.getBlockState(SEAL_POS).setValue(SealBlock.INVERTED, false));
            helper.assertTrue(!helper.getBlockState(SEAL_POS).getValue(SealBlock.INVERTED), "The setup should clear the badge");

            SealBlockEntity seal = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class);
            helper.assertTrue(!seal.refreshDisplay(), "The display did not change, so the refresh should report no change");
            helper.assertTrue(helper.getBlockState(SEAL_POS).getValue(SealBlock.INVERTED), "The refresh should set the badge on an unchanged display");
            helper.succeed();
        });
    }

    /**
     * The display follows the container within one refresh interval, without any notification from the container.
     */
    public static void sealDisplayFollowsContainerChanges(GameTestHelper helper) {
        sealOnChest(helper, SealConfig.ItemsSettings.EMPTY);
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.DIRT, 1));

        helper.runAfterDelay(2, () -> {
            helper.assertTrue(helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).display().icons().get(0).is(Items.DIRT), "The seal should show the dirt first");
            helper.getBlockEntity(CHEST_POS, ChestBlockEntity.class).setItem(0, new ItemStack(Items.COBBLESTONE, 1));
            helper.runAfterDelay(SealBlockEntity.REFRESH_INTERVAL_TICKS + 1, () -> {
                SealDisplay display = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).display();
                helper.assertTrue(display.icons().size() == 1 && display.icons().get(0).is(Items.COBBLESTONE),
                        "The display should follow the chest within one interval, got " + display);
                helper.succeed();
            });
        });
    }

    /**
     * The clients get only the display of a seal, not its configuration.
     */
    public static void sealUpdateTagCarriesOnlyDisplay(GameTestHelper helper) {
        sealOnChest(helper, items(Items.DIRT));
        CompoundTag tag = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).getUpdateTag(helper.getLevel().registryAccess());
        helper.assertTrue(tag.contains("display"), "The update tag should carry the display");
        helper.assertTrue(!tag.contains("config"), "The update tag should not carry the configuration");
        helper.succeed();
    }

    /**
     * The chunk gets the display in the update tag even when it is empty. An empty tag is not sent with the chunk, so the key must stay.
     */
    public static void sealUpdateTagIsNeverEmpty(GameTestHelper helper) {
        sealOnChest(helper, SealConfig.ItemsSettings.EMPTY);
        CompoundTag tag = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).getUpdateTag(helper.getLevel().registryAccess());
        helper.assertTrue(!tag.isEmpty() && tag.contains("display"), "An empty display should still be in the update tag, got " + tag);
        helper.succeed();
    }

    /**
     * The block entity data packet of a seal carries only the display: its position, and a tag with the display alone.
     */
    public static void sealUpdatePacketCarriesOnlyDisplay(GameTestHelper helper) {
        sealOnChest(helper, items(Items.STONE, Items.DIRT, Items.SAND));
        var packet = updatePacket(helper);
        helper.assertTrue(packet.getPos().equals(helper.absolutePos(SEAL_POS)), "The packet should be for the seal, got " + packet.getPos());
        CompoundTag tag = packet.getTag();
        helper.assertTrue(tag.keySet().size() == 1 && tag.contains("display"), "The packet should carry the display alone, got " + tag);

        SealDisplay shown = clientSeal(helper, tag).display();
        helper.assertTrue(shown.icons().size() == 2 && shown.more(), "The client should show two icons and the more mark, got " + shown);
        helper.succeed();
    }

    /**
     * The clients follow the display of a seal: a new kind in the container, and a new configuration, both reach the client's copy.
     */
    public static void sealUpdatePacketFollowsNewKindAndConfig(GameTestHelper helper) {
        sealOnChest(helper, SealConfig.ItemsSettings.EMPTY);
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.DIRT, 1));

        helper.runAfterDelay(2, () -> {
            helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).refreshDisplay();
            SealBlockEntity client = clientSeal(helper, updatePacket(helper).getTag());
            helper.assertTrue(client.display().icons().get(0).is(Items.DIRT), "The client should show the dirt of the chest, got " + client.display());

            helper.getBlockEntity(CHEST_POS, ChestBlockEntity.class).setItem(0, new ItemStack(Items.COBBLESTONE, 1));
            helper.runAfterDelay(SealBlockEntity.REFRESH_INTERVAL_TICKS + 1, () -> {
                applyUpdate(helper, client, updatePacket(helper).getTag());
                helper.assertTrue(client.display().icons().size() == 1 && client.display().icons().get(0).is(Items.COBBLESTONE),
                        "The client should follow the new kind within one interval, got " + client.display());

                helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).setConfig(items(Items.STONE));
                applyUpdate(helper, client, updatePacket(helper).getTag());
                helper.assertTrue(client.display().icons().size() == 1 && client.display().icons().get(0).is(Items.STONE),
                        "The client should follow a new configuration at once, got " + client.display());
                helper.succeed();
            });
        });
    }

    /**
     * When the container empties, the client's copy of the display clears, the empty display is sent and loaded over the old one.
     */
    public static void sealUpdatePacketClearsWhenEmptied(GameTestHelper helper) {
        sealOnChest(helper, SealConfig.ItemsSettings.EMPTY);
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.DIRT, 1));

        helper.runAfterDelay(2, () -> {
            helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).refreshDisplay();
            SealBlockEntity client = clientSeal(helper, updatePacket(helper).getTag());
            helper.assertTrue(client.display().icons().size() == 1, "The client should show the dirt first, got " + client.display());

            helper.getBlockEntity(CHEST_POS, ChestBlockEntity.class).clearContent();
            helper.runAfterDelay(SealBlockEntity.REFRESH_INTERVAL_TICKS + 1, () -> {
                CompoundTag empty = updatePacket(helper).getTag();
                helper.assertTrue(empty.contains("display"), "The emptied display should still be sent, got " + empty);
                applyUpdate(helper, client, empty);
                helper.assertTrue(client.display().icons().isEmpty() && !client.display().more(), "The client should clear its display, got " + client.display());
                helper.succeed();
            });
        });
    }

    /**
     * Refreshing reports a change only when the display changed: a count change sends nothing, a new kind and an emptied chest send.
     */
    public static void sealRefreshSendsOnlyDisplayChanges(GameTestHelper helper) {
        sealOnChest(helper, SealConfig.ItemsSettings.EMPTY);
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.DIRT, 1));

        helper.runAfterDelay(2, () -> {
            SealBlockEntity seal = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class);
            ChestBlockEntity chest = helper.getBlockEntity(CHEST_POS, ChestBlockEntity.class);
            seal.refreshDisplay();

            chest.setItem(0, new ItemStack(Items.DIRT, 5));
            helper.assertTrue(!seal.refreshDisplay(), "A count change should send nothing");
            chest.setItem(0, new ItemStack(Items.COBBLESTONE, 1));
            helper.assertTrue(seal.refreshDisplay(), "A new kind should send the display");
            helper.assertTrue(!seal.refreshDisplay(), "The same display again should send nothing");
            chest.clearContent();
            helper.assertTrue(seal.refreshDisplay(), "An emptied container should send the display");
            helper.succeed();
        });
    }

    /**
     * The seal's block entity data packet, which must be there for the clients to get the display.
     */
    private static ClientboundBlockEntityDataPacket updatePacket(GameTestHelper helper) {
        var packet = helper.getBlockEntity(SEAL_POS, SealBlockEntity.class).getUpdatePacket();
        helper.assertTrue(packet instanceof ClientboundBlockEntityDataPacket, "The seal should send a block entity data packet, got " + packet);
        return (ClientboundBlockEntityDataPacket) packet;
    }

    /**
     * A new seal as a client has it before any update: loaded from the same way the client loads a packet or a chunk.
     */
    private static SealBlockEntity clientSeal(GameTestHelper helper, CompoundTag tag) {
        SealBlockEntity client = new SealBlockEntity(helper.absolutePos(SEAL_POS), BlockRegistry.CLAY_SEAL.get().defaultBlockState());
        applyUpdate(helper, client, tag);
        return client;
    }

    /**
     * Loads a tag into a client's seal, the way the client applies a block entity data packet.
     */
    private static void applyUpdate(GameTestHelper helper, SealBlockEntity client, CompoundTag tag) {
        client.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
    }

    /**
     * The configuration round-trips through its save codec and its network codec, with entries, the deny mode and the data option.
     */
    public static void sealConfigCodecRoundTrip(GameTestHelper helper) {
        ItemStack named = new ItemStack(Items.IRON_SWORD);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Bob"));
        SealConfig config = SealConfig.ItemsSettings.EMPTY.withItems(new ListFilterState(
                ItemContainerContents.fromItems(List.of(named, new ItemStack(Items.OAK_PLANKS))), ListFilterMode.DENY, true));

        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Tag saved = SealConfig.codecOf(SealKind.ITEMS).encodeStart(ops, config).getOrThrow();
        assertSameConfig(helper, config, SealConfig.codecOf(SealKind.ITEMS).parse(ops, saved).getOrThrow(), "saved");

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        SealConfig.STREAM_CODEC.encode(buf, config);
        assertSameConfig(helper, config, SealConfig.STREAM_CODEC.decode(buf), "synced");
        helper.succeed();
    }

    /**
     * Compares a read-back configuration part by part, so a failure names the part that differs.
     */
    private static void assertSameConfig(GameTestHelper helper, SealConfig written, SealConfig read, String label) {
        helper.assertTrue(read.kind() == written.kind(), label + ": the kind should read back");
        if (written instanceof SealConfig.ItemsSettings writtenItems && read instanceof SealConfig.ItemsSettings readItems) {
            helper.assertTrue(readItems.items().mode() == writtenItems.items().mode()
                    && readItems.items().respectDataComponents() == writtenItems.items().respectDataComponents(), label + ": the items options should read back");
            List<ItemStack> expectedSlots = SealConfig.itemSlots(writtenItems.items());
            List<ItemStack> actualSlots = SealConfig.itemSlots(readItems.items());
            for (int index = 0; index < expectedSlots.size(); index++) {
                ItemStack expected = expectedSlots.get(index);
                ItemStack actual = actualSlots.get(index);
                helper.assertTrue(ItemStack.isSameItemSameComponents(expected, actual),
                        label + ": slot " + index + " should read back the same item, wrote " + expected + ", read " + actual);
            }
        }
        helper.assertTrue(read.equals(written), label + ": the configuration should read back equal, read " + read + " wrote " + written);
    }
}
