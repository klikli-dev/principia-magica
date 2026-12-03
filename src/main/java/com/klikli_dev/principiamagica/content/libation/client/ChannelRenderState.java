// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.LiquidArea;

import java.util.ArrayList;
import java.util.List;

/**
 * The liquid of a libation channel: the core and the arm of each connected side, and the walls where a connected neighbour's surface is lower,
 * see {@link com.klikli_dev.principiamagica.content.libation.channel.ChannelBlockEntity#liquidSections}.
 */
public class ChannelRenderState extends LiquidRenderState {
    public List<LiquidArea> sections = List.of();
    public final List<LiquidRenderer.Wall> walls = new ArrayList<>();
}
