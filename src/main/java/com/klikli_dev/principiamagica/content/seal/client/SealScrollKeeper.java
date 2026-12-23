// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.widget.ScrollListWidget;
import net.minecraft.client.gui.components.AbstractWidget;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Keeps the scrolling lists and grids of the seal screen across rebuilds. The screen rebuilds its widgets on every change, and a new list starts at
 * the top. A kept widget comes back as the same instance while it stays in its place, so it keeps its scroll: the list and the grid take their
 * entries again, which clamps the scroll if the entries got fewer.
 * <p>
 * The library's list does not offer to read or set its scroll, so keeping the instance is the only way to keep it. A widget that moved, such as
 * after a window resize, is replaced, since its place is fixed when it is created.
 * <p>
 * The library moves a list's scroll only on its tick, and the screen ticks no widget of its own, so {@link #tick()} must run every game tick.
 *
 * @param <K> the key a widget is kept under; each key always holds the widget of one type
 */
public final class SealScrollKeeper<K> {

    private final Map<K, AbstractWidget> kept = new HashMap<>();

    /**
     * @return the widget kept under the key if it is still at the place, otherwise a new widget from the supplier, which is kept under the key
     */
    @SuppressWarnings("unchecked")
    public <W extends AbstractWidget> W get(K key, int x, int y, Supplier<W> create) {
        AbstractWidget existing = this.kept.get(key);
        if (existing != null && existing.getX() == x && existing.getY() == y) {
            return (W) existing;
        }

        W created = create.get();
        this.kept.put(key, created);
        return created;
    }

    /**
     * Drops the widget kept under the key, so the next {@link #get} creates a new one.
     */
    public void forget(K key) {
        this.kept.remove(key);
    }

    /**
     * Advances the smooth scroll of the kept lists. Call once per game tick.
     */
    public void tick() {
        for (AbstractWidget widget : this.kept.values()) {
            if (widget instanceof ScrollListWidget<?> list) {
                list.tick();
            }
        }
    }
}
