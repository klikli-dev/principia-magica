// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.LiquidArea;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlockEntity;

import java.util.List;

/**
 * The liquid of a libation channel: the core and the arm of each connected side, see {@link ChannelBlockEntity#liquidSections}.
 */
public class ChannelRenderState extends LiquidRenderState {
    public List<LiquidArea> sections = List.of();
}
