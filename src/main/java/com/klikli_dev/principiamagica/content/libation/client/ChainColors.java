// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Link;
import net.minecraft.world.level.Level;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Client-side animated colour of a {@link Chain}. A chain of several principles cycles through the colours of its links, see {@link ChainColorCurve}.
 * <p>
 * Use {@link Chain#representativeColor()} for anything that is stored or sent by the server, and this class for anything that is only rendered.
 */
public final class ChainColors {

    private static final int CACHE_SIZE = 64;

    private static final Map<Chain, ChainColorCurve> CURVES = new LruCache();

    private ChainColors() {
    }

    /**
     * @return the animated colour of the chain at the given time in ticks, as RGB without alpha. The empty chain is {@link Chain#DEFAULT_COLOR}.
     */
    public static int colorAt(Chain chain, double time) {
        if (chain.isEmpty()) {
            return Chain.DEFAULT_COLOR;
        }
        return curve(chain).colorAt(time);
    }

    /**
     * @return the animated colour of the chain at the current game time of the level, see {@link #time(Level, float)}.
     */
    public static int colorAt(Chain chain, Level level, float partialTick) {
        return colorAt(chain, time(level, partialTick));
    }

    /**
     * Locates a time within the cycle of the chain. Only meaningful for chains with at least one link, the empty chain reports link 0 at progress 0.
     *
     * @return the current link and the progress through its dwell, see {@link ChainColorCurve.Position}.
     */
    public static ChainColorCurve.Position positionAt(Chain chain, double time) {
        if (chain.isEmpty()) {
            return new ChainColorCurve.Position(0, 0.0);
        }
        return curve(chain).positionAt(time);
    }

    /**
     * @return the cycle of the chain, cached. Must not be called for the empty chain.
     */
    public static ChainColorCurve curve(Chain chain) {
        return CURVES.computeIfAbsent(chain, ChainColors::createCurve);
    }

    /**
     * @return the time in ticks of the level, including the partial tick, as used for all animated chain colours.
     */
    public static double time(Level level, float partialTick) {
        return level.getGameTime() + partialTick;
    }

    private static ChainColorCurve createCurve(Chain chain) {
        List<Link> links = chain.links();
        String[] ids = new String[links.size()];
        int[] multiplicities = new int[links.size()];
        int[] colors = new int[links.size()];
        for (int index = 0; index < links.size(); index++) {
            Link link = links.get(index);
            ids[index] = link.principle().getRegisteredName();
            multiplicities[index] = link.multiplicity();
            colors[index] = link.principle().value().color();
        }
        return ChainColorCurve.of(ids, multiplicities, colors);
    }

    /**
     * A bounded, access-ordered map (least recently used entries are evicted). All access is synchronized, so it is safe to use from the render thread
     * and from particle or HUD code alike. The curves are small, so the lock is held only briefly.
     */
    private static final class LruCache extends LinkedHashMap<Chain, ChainColorCurve> {
        private static final long serialVersionUID = 1L;

        LruCache() {
            super(CACHE_SIZE, 0.75F, true);
        }

        @Override
        protected boolean removeEldestEntry(Map.Entry<Chain, ChainColorCurve> eldest) {
            return this.size() > CACHE_SIZE;
        }

        @Override
        public synchronized ChainColorCurve computeIfAbsent(Chain key, Function<? super Chain, ? extends ChainColorCurve> function) {
            return super.computeIfAbsent(key, function);
        }
    }
}
