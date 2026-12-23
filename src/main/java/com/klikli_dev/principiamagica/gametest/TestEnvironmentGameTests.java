// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.mojang.serialization.DataResult;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;

import java.util.ArrayList;
import java.util.List;

/**
 * Gametests of the test environments the mod registers.
 */
public class TestEnvironmentGameTests {

    /**
     * Every test environment of the mod encodes with the direct codec of test environments. The server does this for every environment when
     * it joins a world, so a definition whose codec is not registered fails the join. The gametest server does not sync registries to a
     * client, so the other tests never reach this codec path.
     */
    public static void everyEnvironmentEncodes(GameTestHelper helper) {
        RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());
        List<Holder.Reference<TestEnvironmentDefinition<?>>> environments = helper.getLevel().registryAccess()
                .lookupOrThrow(Registries.TEST_ENVIRONMENT)
                .listElements()
                .filter(entry -> entry.key().identifier().getNamespace().equals(PrincipiaMagica.MODID))
                .toList();
        helper.assertTrue(!environments.isEmpty(), "The mod should register test environments");

        List<String> failures = new ArrayList<>();
        for (Holder.Reference<TestEnvironmentDefinition<?>> entry : environments) {
            DataResult<Tag> encoded = TestEnvironmentDefinition.DIRECT_CODEC.encodeStart(ops, entry.value());
            encoded.resultOrPartial(error -> failures.add(entry.key().identifier() + ": " + error));
        }
        helper.assertTrue(failures.isEmpty(), "Test environments should encode, " + failures.size() + " of " + environments.size()
                + " failed: " + failures);
        helper.succeed();
    }
}
