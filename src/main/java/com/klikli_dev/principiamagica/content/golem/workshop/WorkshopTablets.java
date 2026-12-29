// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.content.golem.job.crafting.WorkshopRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardSnapshots;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Moves written recipe tablets held by a workshop's loaded crafting golems into free slots of its loaded linked tablet shelves.
 * <p>
 * Golems are processed in stable member join order; shelves in part order, slot order. A tablet whose recipe is already on a loaded shelf (or was
 * moved earlier in the same call) stays in its golem and is counted as skipped, using the same equality as {@link WorkshopRecipes#pool}. Unloaded
 * golems and unloaded shelves are skipped and never loaded. Each tablet move is atomic: the copy is placed in the shelf before the golem's slot is
 * cleared, preserving all data components and leaving any running craft untouched. Caches are invalidated once for the whole call.
 */
public final class WorkshopTablets {

    /**
     * The outcome counts of moving tablets from golems to shelves.
     *
     * @param moved           how many tablets were moved onto shelves
     * @param total           how many loaded crafting golems held a movable written tablet
     * @param skipped         how many tablets stayed on their golems because their recipe was already on a loaded shelf (or moved earlier)
     * @param unloadedGolems  how many member golems were not loaded and skipped
     * @param unloadedShelves how many linked shelves were in unloaded chunks and skipped
     * @param full            whether at least one non-duplicate tablet could not fit because all loaded shelves were full
     * @param noShelf         whether the workshop has no linked shelf at all
     */
    public record MoveResult(int moved, int total, int skipped, int unloadedGolems, int unloadedShelves, boolean full, boolean noShelf) {
        public static final StreamCodec<RegistryFriendlyByteBuf, MoveResult> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, MoveResult::moved,
                ByteBufCodecs.VAR_INT, MoveResult::total,
                ByteBufCodecs.VAR_INT, MoveResult::skipped,
                ByteBufCodecs.VAR_INT, MoveResult::unloadedGolems,
                ByteBufCodecs.VAR_INT, MoveResult::unloadedShelves,
                ByteBufCodecs.BOOL, MoveResult::full,
                ByteBufCodecs.BOOL, MoveResult::noShelf,
                MoveResult::new);
    }

    private WorkshopTablets() {
    }

    /**
     * @return whether any loaded crafting golem of the workshop holds a written recipe tablet that a shelf accepts
     */
    public static boolean anyGolemHasTablet(ServerLevel level, Workshop workshop) {
        for (GolemEntity golem : OrderAccounting.craftingGolems(level, workshop)) {
            if (TabletShelfBlockEntity.holdsRecipe(golem.getTablet())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Moves written tablets from loaded member crafting golems into free slots of loaded linked tablet shelves.
     *
     * @param level    the workshop's level
     * @param workshop the workshop
     * @return the counts describing what happened
     */
    public static MoveResult moveToShelves(ServerLevel level, Workshop workshop) {
        boolean hasAnyShelfPart = false;
        int unloadedShelves = 0;
        List<TabletShelfBlockEntity> loadedShelves = new ArrayList<>();
        for (WorkshopPart part : workshop.parts()) {
            if (part.kind() != PartKind.SHELF) {
                continue;
            }
            hasAnyShelfPart = true;
            if (!level.isLoaded(part.pos())) {
                unloadedShelves++;
                continue;
            }
            if (level.getBlockEntity(part.pos()) instanceof TabletShelfBlockEntity shelf) {
                loadedShelves.add(shelf);
            }
        }

        Workshops data = Workshops.of(level);
        int unloadedGolems = 0;
        List<GolemEntity> loadedCrafters = new ArrayList<>();
        for (UUID member : data.members(workshop.id())) {
            if (level.getEntity(member) instanceof GolemEntity golem) {
                if (!level.isLoaded(golem.blockPosition())) {
                    unloadedGolems++;
                    continue;
                }
                if (golem.getJob().filter(job -> job instanceof CraftingJob).isPresent()) {
                    loadedCrafters.add(golem);
                }
            } else {
                Optional<BlockPos> spot = data.lastSeen(workshop.id(), member);
                if (spot.isPresent() && !level.isLoaded(spot.get())) {
                    unloadedGolems++;
                }
            }
        }

        if (!hasAnyShelfPart) {
            return new MoveResult(0, 0, 0, unloadedGolems, 0, false, true);
        }

        // Seed the duplicate set with the resolved recipes already on loaded shelves, matching WorkshopRecipes.pool equality.
        Set<WorkshopRecipe> onShelves = new HashSet<>();
        for (TabletShelfBlockEntity shelf : loadedShelves) {
            for (WorkshopRecipe recipe : shelf.written()) {
                onShelves.add(WorkshopRecipes.resolvedOf(level, recipe).orElse(recipe));
            }
        }

        int total = 0;
        int moved = 0;
        int skipped = 0;
        boolean full = false;
        Set<TabletShelfBlockEntity> dirtyShelves = new LinkedHashSet<>();

        for (GolemEntity golem : loadedCrafters) {
            ItemStack tablet = golem.getTablet();
            if (!TabletShelfBlockEntity.holdsRecipe(tablet)) {
                continue;
            }

            total++;
            Optional<WorkshopRecipe> written = WorkshopRecipes.writtenOn(golem);
            if (written.isEmpty()) {
                continue;
            }
            WorkshopRecipe key = WorkshopRecipes.resolvedOf(level, written.get()).orElse(written.get());
            if (onShelves.contains(key)) {
                skipped++;
                continue;
            }

            boolean placed = false;
            for (TabletShelfBlockEntity shelf : loadedShelves) {
                for (int slot = 0; slot < TabletShelfBlockEntity.SLOTS; slot++) {
                    if (shelf.getItem(slot).isEmpty()) {
                        ItemStack copy = tablet.copyWithCount(1);
                        if (shelf.putTabletSilent(slot, copy) && !shelf.getItem(slot).isEmpty()) {
                            // Clear only after confirming the shelf holds the copy, without ending any active craft run.
                            golem.setTablet(ItemStack.EMPTY, false);
                            onShelves.add(key);
                            dirtyShelves.add(shelf);
                            moved++;
                            placed = true;
                            break;
                        }
                    }
                }
                if (placed) {
                    break;
                }
            }

            if (!placed && !loadedShelves.isEmpty()) {
                full = true;
            }
        }

        if (moved > 0) {
            for (TabletShelfBlockEntity shelf : dirtyShelves) {
                shelf.finishBatchChange();
            }
            WorkshopRecipes.invalidate(workshop.id());
            data.wake(workshop.id());
            BoardSnapshots.invalidate(workshop.id());
        }

        return new MoveResult(moved, total, skipped, unloadedGolems, unloadedShelves, full, false);
    }

    /**
     * Formats a {@link MoveResult} as one short, clear player-facing message, appending only the clauses that apply.
     */
    public static Component formatResult(MoveResult result) {
        MutableComponent message;
        if (result.noShelf()) {
            message = Component.translatable("gui.principiamagica.workshop.board.settings.move_recipes.result.no_shelf");
        } else if (result.total() == 0) {
            message = Component.translatable("gui.principiamagica.workshop.board.settings.move_recipes.result.none");
        } else {
            message = Component.translatable("gui.principiamagica.workshop.board.settings.move_recipes.result.moved",
                    result.moved(), result.total());
            if (result.full()) {
                message.append(" ").append(Component.translatable("gui.principiamagica.workshop.board.settings.move_recipes.result.full"));
            }
            if (result.skipped() > 0) {
                message.append(" ").append(Component.translatable("gui.principiamagica.workshop.board.settings.move_recipes.result.skipped",
                        result.skipped()));
            }
        }

        if (result.unloadedGolems() > 0) {
            String key = result.unloadedGolems() == 1
                    ? "gui.principiamagica.workshop.board.settings.move_recipes.result.unloaded.one"
                    : "gui.principiamagica.workshop.board.settings.move_recipes.result.unloaded.other";
            message.append(" ").append(Component.translatable(key, result.unloadedGolems()));
        }

        if (result.unloadedShelves() > 0) {
            String key = result.unloadedShelves() == 1
                    ? "gui.principiamagica.workshop.board.settings.move_recipes.result.unloaded_shelves.one"
                    : "gui.principiamagica.workshop.board.settings.move_recipes.result.unloaded_shelves.other";
            message.append(" ").append(Component.translatable(key, result.unloadedShelves()));
        }

        return message;
    }
}
