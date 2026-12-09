// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.modonomicon.research.ResearchServices;
import com.klikli_dev.modonomicon.research.state.ResearchStateManager;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicCommands;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicFind;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayload;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayloads;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.CylinderSeal;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.TeachingOstracon;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.WeatheredSeshta;
import com.klikli_dev.principiamagica.datagen.research.PrincipiaResearch;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.RelicPayloadTypeRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * The relic debug commands: the give and the give_revealed. The commands' logic is called directly, see {@link RelicCommands}.
 */
public class RelicCommandGameTests {

    /**
     * A give of an ostracon type reaches a fresh player: the relic goes into the inventory and holds the payload of the type.
     */
    public static void giveRelicHoldsATeachingOstraconForAFreshPlayer(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Optional<ItemStack> given = RelicCommands.giveRelic(player, RelicPayloadTypeRegistry.TEACHING_OSTRACON.get(), RandomSource.create(1L));
        helper.assertTrue(given.isPresent(), "A fresh player can be given a teaching relic");
        helper.assertTrue(given.get().is(ItemRegistry.ENCRUSTED_RELIC.get()), "The give makes an encrusted relic, got " + given.get());
        helper.assertTrue(RelicPayloads.of(given.get()).orElseThrow() instanceof TeachingOstracon, "The relic should hold a teaching ostracon");
        helper.assertTrue(holds(player, ItemRegistry.ENCRUSTED_RELIC.get()), "The relic should be in the inventory");
        helper.succeed();
    }

    /**
     * A seshta type has no candidate for a player with no open seshta, so the give gives nothing and leaves the inventory alone. A seal has
     * candidates with no seshta open, so its give gives a relic.
     */
    public static void giveRelicOfAnEmptyTypeGivesNothing(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        RandomSource random = RandomSource.create(2L);
        helper.assertTrue(RelicCommands.giveRelic(player, RelicPayloadTypeRegistry.WEATHERED_SESHTA.get(), random).isEmpty(),
                "A weathered tablet needs an open seshta");
        helper.assertTrue(RelicCommands.giveRelic(player, RelicPayloadTypeRegistry.COMPLETE_SESHTA.get(), random).isEmpty(),
                "A complete tablet needs an open seshta");
        helper.assertTrue(!holds(player, ItemRegistry.ENCRUSTED_RELIC.get()), "An empty give should leave the inventory alone");
        helper.succeed();
    }

    /**
     * A seal needs no open seshta: the give of the seal type holds a relic that unwraps into a seal.
     */
    public static void giveRelicOfASealNeedsNoOpenSeshta(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Optional<ItemStack> given = RelicCommands.giveRelic(player, RelicPayloadTypeRegistry.CYLINDER_SEAL.get(), RandomSource.create(2L));
        helper.assertTrue(given.isPresent(), "A fresh player can be given an encrusted relic of a seal");
        helper.assertTrue(RelicPayloads.of(given.get()).orElseThrow() instanceof CylinderSeal, "The relic should hold a cylinder seal");
        helper.succeed();
    }

    /**
     * Once the player has an open seshta, the seshta tablet type has candidates, and the give holds a weathered tablet.
     */
    public static void giveRelicOfASeshtaTypeNeedsAnOpenSeshta(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        grant(player, RelicFind.papyrusFactOf(PrincipiaResearch.SESHTA_NATRON.id()));
        Optional<ItemStack> given = RelicCommands.giveRelic(player, RelicPayloadTypeRegistry.WEATHERED_SESHTA.get(), RandomSource.create(3L));
        helper.assertTrue(given.isPresent(), "A taken up seshta gives a weathered tablet");
        RelicPayload payload = RelicPayloads.of(given.get()).orElseThrow();
        helper.assertTrue(payload instanceof WeatheredSeshta, "The relic should hold a weathered tablet, got " + payload);
        helper.succeed();
    }

    /**
     * A random give rolls any type, as a find does, so a fresh player always gets a relic from it.
     */
    public static void giveRandomAlwaysGivesARelic(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        RandomSource random = RandomSource.create(4L);
        for (int attempt = 0; attempt < 20; attempt++) {
            helper.assertTrue(RelicCommands.giveRelic(player, null, random).isPresent(), "A random give always gives a relic");
        }
        helper.succeed();
    }

    /**
     * A give is a find, so it grants the fact that unlocks the Encrusted Relics entry.
     */
    public static void giveRelicDiscoversTheRelic(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        helper.assertTrue(!ResearchServices.state().getStateFor(player).hasFact(RelicFind.DRYING_SLAB_VIEWED_FACT),
                "A new player has not found a relic");
        RelicCommands.giveRelic(player, null, RandomSource.create(5L));
        helper.assertTrue(ResearchServices.state().getStateFor(player).hasFact(RelicFind.DRYING_SLAB_VIEWED_FACT),
                "A given relic unlocks the Encrusted Relics entry");
        helper.succeed();
    }

    /**
     * The give_revealed gives the unwrapped payload: a teaching ostracon, not a relic.
     */
    public static void giveRevealedGivesTheUnwrappedPayload(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        Optional<ItemStack> given = RelicCommands.giveRevealed(player, RelicPayloadTypeRegistry.TEACHING_OSTRACON.get(), RandomSource.create(6L));
        helper.assertTrue(given.isPresent(), "A fresh player can be given a revealed teaching ostracon");
        helper.assertTrue(given.get().is(ItemRegistry.TEACHING_OSTRACON.get()), "A revealed relic is the ostracon itself, got " + given.get());
        helper.assertTrue(holds(player, ItemRegistry.TEACHING_OSTRACON.get()), "The ostracon should be in the inventory");
        helper.succeed();
    }

    /**
     * A revealed give of a type with no candidate gives nothing, as the relic give does.
     */
    public static void giveRevealedOfAnEmptyTypeGivesNothing(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        helper.assertTrue(RelicCommands.giveRevealed(player, RelicPayloadTypeRegistry.WEATHERED_SESHTA.get(), RandomSource.create(7L)).isEmpty(),
                "A revealed weathered tablet needs an open seshta");
        helper.succeed();
    }

    /**
     * The command runs through the server's dispatcher: the give of a type, with no player named, gives the relic to the player who runs it.
     * A type that does not exist gives nothing.
     */
    public static void commandGivesRelicThroughTheTree(GameTestHelper helper) {
        ServerPlayer player = ReadingsGameTests.survivalPlayer(helper);
        CommandSourceStack source = player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER);
        helper.getLevel().getServer().getCommands().performPrefixedCommand(source, "principiamagica relic give teaching_ostracon");
        helper.assertTrue(holds(player, ItemRegistry.ENCRUSTED_RELIC.get()), "The relic give command should give the relic to the runner");

        player.getInventory().clearContent();
        helper.getLevel().getServer().getCommands().performPrefixedCommand(source, "principiamagica relic give_revealed nonsense");
        helper.assertTrue(!holds(player, ItemRegistry.TEACHING_OSTRACON.get()), "An unknown type should give nothing");
        helper.succeed();
    }

    /**
     * @return true if the inventory of the player holds a stack of the item.
     */
    private static boolean holds(ServerPlayer player, Item item) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(item)) {
                return true;
            }
        }
        return false;
    }

    private static void grant(ServerPlayer player, Identifier fact) {
        ResearchServices.hooks().applyStateChange(player, () -> ResearchStateManager.get().grantFact(player, fact));
    }
}
