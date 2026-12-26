// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import com.klikli_dev.codedefinedgui.premade.filter.list.ListFilterMode;
import com.klikli_dev.principiamagica.content.seal.SealBlockEntity;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealText;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;

/**
 * The server half of a seal's Jade lines. The config is not synced to clients, so the kind, the count and the Items options are sent
 * with the Jade data. {@link SealJadeProvider} draws them. Jade refuses a data provider that is also a component provider, so the two
 * halves are separate classes.
 */
public class SealJadeDataProvider implements IServerDataProvider<BlockAccessor> {
    static final String KIND = "kind";
    static final String FILTERS = "filters";
    static final String COUNT = "count";
    static final String DENY = "deny";
    static final String RESPECT_DATA = "respect_data";

    @Override
    public Identifier getUid() {
        return JadeUids.SEAL;
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof SealBlockEntity seal)) {
            return;
        }

        SealConfig config = seal.config();
        data.putString(KIND, config.kind().name());
        data.putBoolean(FILTERS, config.filters());
        data.putInt(COUNT, SealText.count(config));
        boolean deny = config instanceof SealConfig.ItemsSettings items && items.items().mode() == ListFilterMode.DENY;
        boolean respectData = config instanceof SealConfig.ItemsSettings items && items.items().respectDataComponents();
        data.putBoolean(DENY, deny);
        data.putBoolean(RESPECT_DATA, respectData);
    }
}
