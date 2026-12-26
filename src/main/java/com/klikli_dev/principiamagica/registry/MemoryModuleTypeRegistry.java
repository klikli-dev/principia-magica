// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class MemoryModuleTypeRegistry {
    public static final DeferredRegister<MemoryModuleType<?>> MEMORY_MODULE_TYPES = DeferredRegister.create(Registries.MEMORY_MODULE_TYPE, PrincipiaMagica.MODID);

    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<UUID>> OWNER = MEMORY_MODULE_TYPES.register("owner", () -> new MemoryModuleType<>(Optional.of(UUIDUtil.CODEC)));
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<GlobalPos>> ANCHOR = MEMORY_MODULE_TYPES.register("anchor", () -> new MemoryModuleType<>(Optional.of(GlobalPos.CODEC)));

    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<List<BlockPos>>> WORK_CANDIDATES = MEMORY_MODULE_TYPES.register("work_candidates", () -> new MemoryModuleType<>(Optional.empty()));
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<BlockPos>> WORK_TARGET = MEMORY_MODULE_TYPES.register("work_target", () -> new MemoryModuleType<>(Optional.empty()));
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<Set<BlockPos>>> UNREACHABLE_TARGETS = MEMORY_MODULE_TYPES.register("unreachable_targets", () -> new MemoryModuleType<>(Optional.empty()));
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<Integer>> RESTOCK_COOLDOWN = MEMORY_MODULE_TYPES.register("restock_cooldown", () -> new MemoryModuleType<>(Optional.empty()));
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<Integer>> DEPOSIT_COOLDOWN = MEMORY_MODULE_TYPES.register("deposit_cooldown", () -> new MemoryModuleType<>(Optional.empty()));
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<Integer>> PICKUP_COOLDOWN = MEMORY_MODULE_TYPES.register("pickup_cooldown", () -> new MemoryModuleType<>(Optional.empty()));
    /**
     * A short pause between two storage interactions, so the brain re-evaluates the next haul without a long idle.
     */
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<Integer>> STORAGE_PAUSE = MEMORY_MODULE_TYPES.register("storage_pause", () -> new MemoryModuleType<>(Optional.empty()));
    /**
     * Set when the storage job found nothing to collect, so the catch-all containers are rescanned only now and then.
     */
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<Integer>> STORAGE_COLLECT_COOLDOWN = MEMORY_MODULE_TYPES.register("storage_collect_cooldown", () -> new MemoryModuleType<>(Optional.empty()));
    /**
     * Set when the storage job carries items with no destination, so the sorted and catch-all containers are rescanned only now and then.
     */
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<Integer>> STORAGE_DELIVER_COOLDOWN = MEMORY_MODULE_TYPES.register("storage_deliver_cooldown", () -> new MemoryModuleType<>(Optional.empty()));
    /**
     * Set when the storage job found nothing to take from the intake containers. Separate from the catch-all cooldown, so an idle intake does not hold back the catch-all tidying.
     */
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<Integer>> STORAGE_INTAKE_COOLDOWN = MEMORY_MODULE_TYPES.register("storage_intake_cooldown", () -> new MemoryModuleType<>(Optional.empty()));
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<Map<BlockPos, Integer>>> SAPLING_BONEMEAL_ATTEMPTS = MEMORY_MODULE_TYPES.register("sapling_bonemeal_attempts", () -> new MemoryModuleType<>(Optional.empty()));
    /**
     * Set when the crafting golem found nothing to gather, or could not gather. Each crafting behaviour has its own cooldown, so a stuck behaviour does not hold back the others.
     */
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<Integer>> CRAFT_GATHER_COOLDOWN = MEMORY_MODULE_TYPES.register("craft_gather_cooldown", () -> new MemoryModuleType<>(Optional.empty()));
    /**
     * Set when the crafting golem could not craft right now, e.g. no room in the pouch for the result.
     */
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<Integer>> CRAFT_CRAFT_COOLDOWN = MEMORY_MODULE_TYPES.register("craft_craft_cooldown", () -> new MemoryModuleType<>(Optional.empty()));
    /**
     * Set when the crafting golem found nothing to deliver to, or could not deliver. Only set while a run is in its deliver stage.
     */
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<Integer>> CRAFT_DELIVER_COOLDOWN = MEMORY_MODULE_TYPES.register("craft_deliver_cooldown", () -> new MemoryModuleType<>(Optional.empty()));
    /**
     * Set when the crafting golem found nothing to return its pouch to, so it rescans only now and then.
     */
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<Integer>> CRAFT_RETURN_COOLDOWN = MEMORY_MODULE_TYPES.register("craft_return_cooldown", () -> new MemoryModuleType<>(Optional.empty()));
    /**
     * Set when the crafting golem found nothing to take for a production, or could not take it. It rescans only now and then.
     */
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<Integer>> CRAFT_COLLECT_COOLDOWN = MEMORY_MODULE_TYPES.register("craft_collect_cooldown", () -> new MemoryModuleType<>(Optional.empty()));
    /** Pauses a golem's scans for the silos of a returning production. Its own, so the leftovers' cooldown is not shared. */
    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<Integer>> CRAFT_PRODUCTION_RETURN_COOLDOWN = MEMORY_MODULE_TYPES.register("craft_production_return_cooldown", () -> new MemoryModuleType<>(Optional.empty()));

    public static final DeferredHolder<MemoryModuleType<?>, MemoryModuleType<Integer>> CRAFT_PRODUCTION_WORK_COOLDOWN = MEMORY_MODULE_TYPES.register("craft_production_work_cooldown", () -> new MemoryModuleType<>(Optional.empty()));
}
