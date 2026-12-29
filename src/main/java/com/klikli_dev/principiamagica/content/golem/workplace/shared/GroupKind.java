// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workplace.shared;

import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * The kind of a link group. Golems share container links only with golems of their own kind, as the kinds give the links different roles: storage
 * golems sort between their containers, crafting golems take from supply and put into deposit containers.
 */
public enum GroupKind implements StringRepresentable {
    STORAGE,
    CRAFTING;

    public static final Codec<GroupKind> CODEC = StringRepresentable.fromEnum(GroupKind::values);

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /**
     * Crafting golems once used the storage roles. Those links are read as the role that does what they did: sorted and catch-all containers gave and
     * took items, an intake only gave them.
     *
     * @return the links a golem of this kind reads from the saved ones: changed for crafting golems, the same for storage golems
     */
    public List<ContainerLink> upgrade(List<ContainerLink> links) {
        if (this != CRAFTING) {
            return links;
        }

        return links.stream().map(link -> switch (link.role()) {
            case SORTED, CATCH_ALL -> new ContainerLink(link.pos(), link.side(), ContainerRole.BOTH);
            case INTAKE -> new ContainerLink(link.pos(), link.side(), ContainerRole.SUPPLY);
            default -> link;
        }).toList();
    }

    /**
     * @return the id of the group the golems of this kind move to when they leave a mixed group of the old kind: the same for all of them, however
     * far apart they load
     */
    public UUID splitOf(UUID group) {
        return UUID.nameUUIDFromBytes((group + "/" + this.getSerializedName()).getBytes(StandardCharsets.UTF_8));
    }
}
