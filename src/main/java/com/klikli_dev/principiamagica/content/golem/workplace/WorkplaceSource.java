// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workplace;

import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.mojang.serialization.Codec;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Indirection through which jobs and the golem resolve their workplace.
 * <p>
 * {@link Inline} is the workplace of a golem on its own. {@link Shared} is a storage golem that is a member of a shared storage: its container
 * links are the storage's links, while everything else is its own. {@link Board} is a crafting golem that belongs to a board's workshop: its
 * container links are the workshop's links, and its own copy holds no links. Jobs must only access the workplace via the golem's getWorkplace,
 * which applies the rules of the variant.
 */
public sealed interface WorkplaceSource permits WorkplaceSource.Inline, WorkplaceSource.Shared, WorkplaceSource.Board {

    /**
     * Saves the own workplace. A shared source saves its own copy, the membership is saved separately, see the golem.
     */
    Codec<WorkplaceSource> CODEC = Workplace.CODEC.xmap(Inline::new, WorkplaceSource::own);

    /**
     * @return the workplace as the golem keeps it on its own. For a shared source this is the copy of the last known links.
     */
    Workplace own();

    Optional<Workplace> resolve(ServerLevel level);

    WorkplaceSource update(UnaryOperator<Workplace> operator);

    record Inline(Workplace workplace) implements WorkplaceSource {

        @Override
        public Workplace own() {
            return this.workplace;
        }

        @Override
        public Optional<Workplace> resolve(ServerLevel level) {
            return Optional.of(this.workplace);
        }

        @Override
        public WorkplaceSource update(UnaryOperator<Workplace> operator) {
            return new Inline(operator.apply(this.workplace));
        }
    }

    /**
     * A member of the shared storage with the given id. The workplace is the golem's own copy: its zones, options and memory, and the links
     * it had when it last knew them. Reading the links goes through the storage, and an unknown storage falls back to the copy.
     *
     * @param storage  the id of the shared storage
     * @param workplace the golem's own copy
     */
    record Shared(UUID storage, Workplace workplace) implements WorkplaceSource {

        @Override
        public Workplace own() {
            return this.workplace;
        }

        /**
         * @return the workplace with the links of the storage, or with the copy's links if the storage is unknown
         */
        @Override
        public Optional<Workplace> resolve(ServerLevel level) {
            return Optional.of(this.workplace.withLinks(SharedStorages.of(level).links(this.storage).orElse(this.workplace.links())));
        }

        /**
         * Updates the own copy only. The golem applies edits to the shared links itself, see GolemEntity.updateWorkplace.
         */
        @Override
        public WorkplaceSource update(UnaryOperator<Workplace> operator) {
            return new Shared(this.storage, operator.apply(this.workplace));
        }
    }

    /**
     * A crafting golem attached to a board's workshop. Container links are owned by the workshop; the golem's own copy never holds links.
     * If the workshop is gone (broken while the golem was unloaded), this resolves to empty links.
     *
     * @param workshop  the id of the workshop
     * @param workplace the golem's own copy (zones, options, memory; links always empty)
     */
    record Board(UUID workshop, Workplace workplace) implements WorkplaceSource {

        @Override
        public Workplace own() {
            return this.workplace;
        }

        @Override
        public Optional<Workplace> resolve(ServerLevel level) {
            List<ContainerLink> links = Workshops.of(level).get(this.workshop)
                    .map(Workshop::links)
                    .orElse(List.of());
            return Optional.of(this.workplace.withLinks(links));
        }

        /**
         * Updates the own copy only. The golem applies container link edits to the workshop itself, see GolemEntity.updateWorkplace.
         */
        @Override
        public WorkplaceSource update(UnaryOperator<Workplace> operator) {
            return new Board(this.workshop, operator.apply(this.workplace).withLinks(List.of()));
        }
    }
}
