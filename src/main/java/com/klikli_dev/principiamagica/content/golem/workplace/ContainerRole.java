// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workplace;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * What a linked container is for. The supply, deposit and both roles serve the shared item logistics of the work jobs. The sorted and
 * catch-all roles serve the storage job, which sorts items from catch-alls into sorted containers. A role is only cycled by the jobs
 * that declare it, see {@link #cycleNext}, and the shared logistics ignore the storage roles, as they neither supply nor deposit.
 */
public enum ContainerRole implements StringRepresentable {
    SUPPLY,
    DEPOSIT,
    BOTH,
    SORTED,
    CATCH_ALL,
    INTAKE;

    /**
     * The roles a stylus click cycles through when the job declares no roles of its own: none, supply, deposit, both, removed.
     */
    public static final List<ContainerRole> DEFAULT_CYCLE = List.of(SUPPLY, DEPOSIT, BOTH);

    public static final Codec<ContainerRole> CODEC = StringRepresentable.fromEnum(ContainerRole::values);

    public static final StreamCodec<ByteBuf, ContainerRole> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], ContainerRole::ordinal);

    /**
     * The role a stylus click sets after the current one within the cycle of a job.
     * <ul>
     *     <li>No link, or a link whose role the cycle does not contain: the first role of the cycle.</li>
     *     <li>The last role of the cycle: null, which removes the link.</li>
     *     <li>Any other role of the cycle: the role after it.</li>
     * </ul>
     *
     * @param cycle   the roles of the job, in click order
     * @param current the role of the link, or null if the position is not linked
     * @return the role to set, or null if the click removes the link
     */
    public static @Nullable ContainerRole cycleNext(List<ContainerRole> cycle, @Nullable ContainerRole current) {
        int index = current == null ? -1 : cycle.indexOf(current);
        if (index < 0) {
            return cycle.getFirst();
        }

        return index + 1 < cycle.size() ? cycle.get(index + 1) : null;
    }

    public boolean canSupply() {
        return this == SUPPLY || this == BOTH;
    }

    public boolean canDeposit() {
        return this == DEPOSIT || this == BOTH;
    }

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
