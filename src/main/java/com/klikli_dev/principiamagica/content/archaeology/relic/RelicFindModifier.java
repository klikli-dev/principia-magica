// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic;

import com.klikli_dev.principiamagica.registry.ArchaeologyLootRegistry;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BrushItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

import java.util.Optional;

/**
 * The state-aware find of the brushing loot: on a brushed archaeology block, a player who started the mod may excavate an encrusted relic
 * instead of the vanilla find. The relic's payload is rolled from the player's state, see {@link RelicFinds}, at excavation.
 * <p>
 * The modifier replaces the find of the table only when the roll hits. A brushed block gives one item, so the relic takes its place, and
 * otherwise the vanilla loot stays as it is. Nothing is added before the player started the mod, see {@link RelicFind#started}.
 * <p>
 * One modifier is added per archaeology table (desert, ocean, trail), each with a {@code neoforge:loot_table_id} condition. Its
 * {@code profile} names the {@link FindProfile}, so a location pool sets its own chance and type weights by naming another profile.
 *
 * @param profile the id of the find profile, see {@link FindProfiles}. Defaults to the default profile.
 */
public class RelicFindModifier extends LootModifier {

    public static final MapCodec<RelicFindModifier> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance)
            .and(Identifier.CODEC.optionalFieldOf("profile", FindProfiles.DEFAULT_ID).forGetter(RelicFindModifier::profile))
            .apply(instance, RelicFindModifier::new));

    private final Identifier profile;

    public RelicFindModifier(LootItemCondition[] conditions, int priority, Identifier profile) {
        super(conditions, priority);
        this.profile = profile;
    }

    /**
     * @return the id of the find profile of the modifier.
     */
    public Identifier profile() {
        return this.profile;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        if (!(context.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof ServerPlayer player)) {
            return generatedLoot;
        }
        if (!(context.getOptionalParameter(LootContextParams.TOOL) instanceof ItemStack tool) || !(tool.getItem() instanceof BrushItem)) {
            return generatedLoot;
        }

        Optional<RelicPayload> payload = RelicFinds.roll(player, FindProfiles.get(this.profile), context.getRandom());
        if (payload.isEmpty()) {
            return generatedLoot;
        }
        // A brushed block gives one item, so the relic takes the place of the vanilla find.
        generatedLoot.clear();
        generatedLoot.add(EncrustedRelicItem.create(payload.get()));
        return generatedLoot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return ArchaeologyLootRegistry.RELIC_FIND.get();
    }
}
