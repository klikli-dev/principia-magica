// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight;

import com.klikli_dev.principiamagica.content.archaeology.relic.FindProfile;
import com.klikli_dev.principiamagica.content.archaeology.relic.FindProfiles;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicFind;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.decree.Mark;
import com.klikli_dev.principiamagica.content.research.decree.Marks;
import com.klikli_dev.principiamagica.registry.MobEffectRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Sight's preview of a suspicious block, before it is brushed: what the find leans toward. The lean is the principle of the site's focus that
 * best answers an open gap of the player's decrees, and the {@link Mark} of that answer. With no open gap, it is the first principle of the focus,
 * with no mark.
 * <p>
 * The loot of a block is rolled only when it is brushed, so the preview does not roll it. It reads the site the block lies in, from its loot table,
 * and leans toward the site's focus, see {@link FindProfiles#BY_TABLE}. So brushing is unchanged. A preview is only given to a player who has
 * the Sight, is within reach, and points at a suspicious block of a known site.
 */
public final class SightPreview {

    private SightPreview() {
    }

    /**
     * What the preview of a block says: the principle the find leans toward, and how it relates to the open gaps of the player.
     *
     * @param principle the id of the principle, from the focus of the site.
     * @param mark      how the principle relates to the strongest open gap; {@link Mark#NONE} without an open gap.
     */
    public record Lean(Identifier principle, Mark mark) {

        private static final StreamCodec<ByteBuf, Mark> MARK_CODEC = ByteBufCodecs.idMapper(i -> Mark.values()[i], Enum::ordinal);

        public static final StreamCodec<ByteBuf, Lean> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC, Lean::principle,
                MARK_CODEC, Lean::mark,
                Lean::new
        );
    }

    /**
     * Reads the preview of the block at the position for the player.
     *
     * @return the lean of the block, empty if the player is refused: no Sight, out of reach, not a suspicious block, or not a block of a known site.
     */
    public static Optional<Lean> read(ServerPlayer player, BlockPos pos) {
        if (!player.hasEffect(MobEffectRegistry.SIGHT)) {
            return Optional.empty();
        }
        if (!player.isWithinBlockInteractionRange(pos, SightReading.REACH_MARGIN)) {
            return Optional.empty();
        }
        if (!(player.level() instanceof ServerLevel level) || !SightGlintRule.isSuspicious(level.getBlockState(pos))) {
            return Optional.empty();
        }
        if (!(level.getBlockEntity(pos) instanceof BrushableBlockEntity brushable) || brushable.lootTable == null) {
            return Optional.empty();
        }
        Optional<FindProfile> profile = FindProfiles.forTable(brushable.lootTable.identifier());
        if (profile.isEmpty()) {
            return Optional.empty();
        }

        List<Holder<Principle>> focus = resolve(level.registryAccess(), profile.get().focus());
        return lean(focus, openGapAnswers(player, profile.get()));
    }

    /**
     * The lean toward a focus, given the answers of the open gaps. The principle with the strongest mark against any answer wins; ties keep the
     * earlier principle of the focus.
     *
     * @param focus   the principles of the site focus, in the order of the profile.
     * @param answers the principles at the open gaps of the player's decrees. Empty if the player has no open gap.
     * @return the lean, or empty if the focus is empty.
     */
    public static Optional<Lean> lean(List<Holder<Principle>> focus, List<Holder<Principle>> answers) {
        if (focus.isEmpty()) {
            return Optional.empty();
        }

        Holder<Principle> best = focus.getFirst();
        Mark bestMark = Mark.NONE;
        for (Holder<Principle> principle : focus) {
            Mark mark = Mark.NONE;
            for (Holder<Principle> answer : answers) {
                Mark candidate = Marks.of(principle, answer);
                if (candidate.isStrongerThan(mark)) {
                    mark = candidate;
                }
            }
            if (mark.isStrongerThan(bestMark)) {
                best = principle;
                bestMark = mark;
            }
        }

        Mark leanMark = bestMark;
        return best.unwrapKey().map(key -> new Lean(key.identifier(), leanMark));
    }

    /**
     * @return the principles at the open gaps of the player's decrees. Empty if the player has not started the mod, see {@link RelicFind#of}.
     */
    private static List<Holder<Principle>> openGapAnswers(ServerPlayer player, FindProfile profile) {
        List<Holder<Principle>> answers = new ArrayList<>();
        RelicFind.of(player, profile).ifPresent(find -> {
            for (RelicFind.OpenDecree open : find.openDecrees()) {
                for (int gap : open.gaps()) {
                    answers.add(open.principles().get(gap));
                }
            }
        });
        return answers;
    }

    /**
     * @return the principles of the ids that are registered, in order. An id that is not registered is skipped.
     */
    public static List<Holder<Principle>> resolve(HolderLookup.Provider registries, List<Identifier> ids) {
        HolderLookup.RegistryLookup<Principle> lookup = registries.lookupOrThrow(PrincipiaMagicaRegistries.Keys.PRINCIPLE);
        List<Holder<Principle>> principles = new ArrayList<>();
        for (Identifier id : ids) {
            lookup.get(ResourceKey.create(PrincipiaMagicaRegistries.Keys.PRINCIPLE, id)).ifPresent(principles::add);
        }
        return principles;
    }
}
