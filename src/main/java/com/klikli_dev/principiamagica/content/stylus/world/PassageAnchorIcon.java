// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The 24 icons selectable for a Travel Anchor, matching {@code textures/gui/sprites/anchor_icon/<id>.png}.
 * Stored as stable string ids in saved data, packets and item components; unknown ids fall back to {@link #ANCHOR}.
 */
public enum PassageAnchorIcon {
    ANCHOR("anchor"),
    HOME("home"),
    BED("bed"),
    MINE("mine"),
    FARM("farm"),
    FOREST("forest"),
    MOUNTAIN("mountain"),
    WATER("water"),
    CAVE("cave"),
    VILLAGE("village"),
    CASTLE("castle"),
    STORAGE("storage"),
    WORKSHOP("workshop"),
    PORTAL("portal"),
    NETHER("nether"),
    END("end"),
    DANGER("danger"),
    COMBAT("combat"),
    TREASURE("treasure"),
    STAR("star"),
    HEART("heart"),
    FLAG("flag"),
    LIBRARY("library"),
    LAB("lab");

    public static final String DEFAULT_ID = ANCHOR.id;
    public static final int MAX_ID_LENGTH = 32;

    private static final Map<String, PassageAnchorIcon> BY_ID = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(PassageAnchorIcon::id, Function.identity()));

    public static final Codec<PassageAnchorIcon> CODEC = Codec.STRING.xmap(
            PassageAnchorIcon::fromId,
            PassageAnchorIcon::id
    );

    public static final StreamCodec<ByteBuf, PassageAnchorIcon> STREAM_CODEC =
            ByteBufCodecs.stringUtf8(MAX_ID_LENGTH).map(PassageAnchorIcon::fromId, PassageAnchorIcon::id);

    private final String id;
    private final String langKey;
    private final Identifier sprite;
    private final Identifier texture;

    PassageAnchorIcon(String id) {
        this.id = id;
        this.langKey = "anchor_icon.principiamagica." + id;
        this.sprite = PrincipiaMagica.loc("anchor_icon/" + id);
        this.texture = PrincipiaMagica.loc("textures/gui/sprites/anchor_icon/" + id + ".png");
    }

    public String id() {
        return this.id;
    }

    public String langKey() {
        return this.langKey;
    }

    public Component displayName() {
        return Component.translatable(this.langKey);
    }

    /**
     * Sprite id for GUI {@code blitSprite} calls (under {@code textures/gui/sprites/}).
     */
    public Identifier sprite() {
        return this.sprite;
    }

    /**
     * Direct texture path for world rendering, sharing the exact same PNG file as {@link #sprite()}.
     */
    public Identifier texture() {
        return this.texture;
    }

    public boolean isDefault() {
        return this == ANCHOR;
    }

    /**
     * @return the matching icon for {@code id}, or {@link #ANCHOR} if null or unknown.
     */
    public static PassageAnchorIcon fromId(@Nullable String id) {
        if (id == null || id.isEmpty()) {
            return ANCHOR;
        }
        return BY_ID.getOrDefault(id, ANCHOR);
    }

    /**
     * @return normalized string id: the id itself if known, else {@link #DEFAULT_ID}.
     */
    public static String normalizeId(@Nullable String id) {
        return fromId(id).id;
    }

    /**
     * @return whether {@code id} names one of the known icons (exact match).
     */
    public static boolean isKnownId(@Nullable String id) {
        return id != null && BY_ID.containsKey(id);
    }
}
