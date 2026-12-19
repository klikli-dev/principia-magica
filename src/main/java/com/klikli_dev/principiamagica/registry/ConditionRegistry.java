// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.kernel.OreKernelConditions;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class ConditionRegistry {
    public static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS = DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, PrincipiaMagica.MODID);

    public static final DeferredHolder<MapCodec<? extends ICondition>, MapCodec<OreKernelConditions.TagsIntersect>> TAGS_INTERSECT = CONDITIONS.register("tags_intersect",
            () -> OreKernelConditions.TagsIntersect.CODEC);

    public static final DeferredHolder<MapCodec<? extends ICondition>, MapCodec<OreKernelConditions.TagDifference>> TAG_DIFFERENCE = CONDITIONS.register("tag_difference",
            () -> OreKernelConditions.TagDifference.CODEC);
}
