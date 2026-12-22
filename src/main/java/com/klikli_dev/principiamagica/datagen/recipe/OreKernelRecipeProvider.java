// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.kernel.OreKernelConditions;
import com.klikli_dev.principiamagica.content.kernel.OreKernelSmeltingRecipe;
import com.klikli_dev.principiamagica.content.kernel.OreKernels;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.ConditionRegistry;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import com.klikli_dev.principiamagica.registry.RecipeSerializerRegistry;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * The recipes of the ore kernels, written as JSON rather than as codec objects. Their seeds, ingots and ores are tags of other mods for most
 * metals, and the seeds are unions and intersections of tags, which the datagen cannot build from its own tag lookup. Each recipe carries
 * {@code neoforge:conditions} entries, so it only loads when it can match: its raw or ore tag and its ingot tag are not empty, and a seed holds
 * an item of its tags, see {@link OreKernelConditions}. A metal without its mod's tags therefore has no recipe that fails to load.
 * <p>
 * Crystallisation takes the seed of a kernel from the Imbuing Trough, see {@link #crystallisations}. Smelting and blasting turn one kernel into
 * one ingot of its metal, see {@link OreKernelSmeltingRecipe}.
 */
public class OreKernelRecipeProvider implements DataProvider {

    /**
     * Gold, silver and platinum are precious: they give more experience when smelted.
     */
    private static final Set<String> PRECIOUS_METALS = Set.of("gold", "silver", "platinum");

    /**
     * The key that names a custom ingredient type. Ingredients are dispatched on it, unlike holder sets which use {@code type}.
     */
    private static final String INGREDIENT_TYPE = "neoforge:ingredient_type";

    private static final int SMELTING_TIME = 200;
    private static final int BLASTING_TIME = 100;

    /**
     * The crystallisation time at full light for the base Ka of a metal, the time scales with the Ka it takes.
     */
    private static final int CRYSTALLISATION_TIME = 400;
    private static final int MIN_CRYSTALLISATION_TIME = 200;

    /**
     * The Ka of a seed in halves of the base Ka of its metal: raw ore and ore take the base Ka, dense ore three and a half times it, and sparse
     * ore half of it.
     */
    private static final int BASE_KA_HALVES = 2;
    private static final int DENSE_KA_HALVES = 7;
    private static final int SPARSE_KA_HALVES = 1;

    /**
     * The kernels made per seed: raw ore gives two, ore two, dense ore seven and sparse ore one.
     */
    private static final int RAW_KERNELS = 2;
    private static final int ORE_KERNELS = 2;
    private static final int DENSE_KERNELS = 7;
    private static final int SPARSE_KERNELS = 1;

    /**
     * The chance of the byproduct: raw ore gives it less often than ore.
     */
    private static final float RAW_CHANCE = 0.10F;
    private static final float ORE_CHANCE = 0.25F;

    private final PackOutput.PathProvider pathProvider;
    private final CompletableFuture<HolderLookup.Provider> lookupProvider;

    public OreKernelRecipeProvider(PackOutput packOutput, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        this.pathProvider = packOutput.createPathProvider(PackOutput.Target.DATA_PACK, "recipe");
        this.lookupProvider = lookupProvider;
    }

    @Override
    public String getName() {
        return "Ore Kernel Recipes/" + PrincipiaMagica.MODID;
    }

    @Override
    public CompletableFuture<?> run(CachedOutput output) {
        return this.lookupProvider.thenCompose(provider -> {
            RegistryOps<JsonElement> ops = provider.createSerializationContext(JsonOps.INSTANCE);
            Map<Identifier, JsonObject> recipes = this.buildRecipes(ops);
            CompletableFuture<?>[] futures = recipes.entrySet().stream()
                    .map(entry -> DataProvider.saveStable(output, entry.getValue(), this.pathProvider.json(entry.getKey())))
                    .toArray(CompletableFuture[]::new);
            return CompletableFuture.allOf(futures);
        });
    }

    private Map<Identifier, JsonObject> buildRecipes(RegistryOps<JsonElement> ops) {
        Map<Identifier, JsonObject> recipes = new LinkedHashMap<>();
        for (Kernel kernel : kernels()) {
            this.crystallisations(recipes, ops, kernel);
            String name = OreKernels.itemName(kernel.metal());
            recipes.put(PrincipiaMagica.loc("smelting/" + name),
                    this.cooking(RecipeSerializerRegistry.ORE_KERNEL_SMELTING.getId(), kernel.metal(), SMELTING_TIME));
            recipes.put(PrincipiaMagica.loc("blasting/" + name),
                    this.cooking(RecipeSerializerRegistry.ORE_KERNEL_BLASTING.getId(), kernel.metal(), BLASTING_TIME));
        }
        return recipes;
    }

    /**
     * The four crystallisations of a kernel: from raw ore, from ore that is neither dense nor sparse, and from dense and from sparse ore. The
     * rates are NeoForge's tags. Each seed comes with the load conditions that its tags hold items, so a seed that matches nothing never loads.
     */
    private void crystallisations(Map<Identifier, JsonObject> recipes, RegistryOps<JsonElement> ops, Kernel kernel) {
        String metal = kernel.metal().name();
        String name = OreKernels.itemName(kernel.metal());
        JsonElement chain = Chain.CODEC.encodeStart(ops, kernel.chain()).getOrThrow();
        String result = PrincipiaMagica.loc(name).toString();
        JsonObject rawByproduct = this.byproduct(kernel, RAW_CHANCE);
        JsonObject oreByproduct = this.byproduct(kernel, ORE_CHANCE);
        String raw = "raw_materials/" + metal;
        String ores = "ores/" + metal;

        recipes.put(PrincipiaMagica.loc("crystallisation/" + name + "_from_raw"),
                this.crystallisation(chain, new JsonPrimitive("#c:" + raw), kernel.baseKa(), BASE_KA_HALVES, RAW_KERNELS,
                        result, rawByproduct, List.of(notEmpty(raw))));

        recipes.put(PrincipiaMagica.loc("crystallisation/" + name + "_from_ore"),
                this.crystallisation(chain, this.singularOre(metal), kernel.baseKa(), BASE_KA_HALVES, ORE_KERNELS,
                        result, oreByproduct, List.of(notEmpty(ores), tagDifference(ores, "ore_rates/dense", "ore_rates/sparse"))));

        recipes.put(PrincipiaMagica.loc("crystallisation/" + name + "_from_dense_ore"),
                this.crystallisation(chain, this.intersection(metal, "ore_rates/dense"), kernel.baseKa(), DENSE_KA_HALVES, DENSE_KERNELS,
                        result, oreByproduct, List.of(notEmpty(ores), tagsIntersect(ores, "ore_rates/dense"))));

        recipes.put(PrincipiaMagica.loc("crystallisation/" + name + "_from_sparse_ore"),
                this.crystallisation(chain, this.intersection(metal, "ore_rates/sparse"), kernel.baseKa(), SPARSE_KA_HALVES, SPARSE_KERNELS,
                        result, oreByproduct, List.of(notEmpty(ores), tagsIntersect(ores, "ore_rates/sparse"))));
    }

    /**
     * @param chain      the chain of the crystallisation, see {@link Chain}.
     * @param seed       the seed ingredient.
     * @param baseKa     the base Ka of the metal.
     * @param kaHalves   the Ka the crystallisation takes, in halves of the base Ka.
     * @param count      the kernels made.
     * @param result     the id of the kernel.
     * @param byproduct  the byproduct, or null for a recipe without one.
     * @param conditions the load conditions, see {@link #setConditions}.
     */
    private JsonObject crystallisation(JsonElement chain, JsonElement seed, int baseKa, int kaHalves, int count, String result,
                                       JsonObject byproduct, List<JsonObject> conditions) {
        JsonObject recipe = new JsonObject();
        recipe.addProperty("type", RecipeSerializerRegistry.CRYSTALLISATION.getId().toString());
        recipe.add("chain", chain);
        recipe.add("seed", seed);
        int ka = baseKa * kaHalves / BASE_KA_HALVES;
        recipe.addProperty("ka", ka);
        JsonObject resultStack = new JsonObject();
        resultStack.addProperty("id", result);
        resultStack.addProperty("count", count);
        recipe.add("result", resultStack);
        // The time scales with the Ka over the base Ka, with the base time for the base Ka.
        recipe.addProperty("time", Math.max(MIN_CRYSTALLISATION_TIME, CRYSTALLISATION_TIME * ka / baseKa));
        if (byproduct != null) {
            recipe.add("byproduct", byproduct);
        }
        setConditions(recipe, conditions);
        return recipe;
    }

    /**
     * @return the byproduct of the kernel: the kernels of its candidate metals, or null if the kernel has no candidates.
     */
    private JsonObject byproduct(Kernel kernel, float chance) {
        if (kernel.byproducts().isEmpty()) {
            return null;
        }
        JsonArray candidates = new JsonArray();
        for (String candidate : kernel.byproducts()) {
            candidates.add(PrincipiaMagica.loc("ore_kernel_" + candidate).toString());
        }
        JsonObject byproduct = new JsonObject();
        byproduct.add("candidates", candidates);
        byproduct.addProperty("chance", chance);
        return byproduct;
    }

    /**
     * @return the cooking recipe of the kernel of the metal, whose result is the ingot tag of the metal, see {@link OreKernelSmeltingRecipe}.
     */
    private JsonObject cooking(Identifier type, OreKernels.Metal metal, int time) {
        JsonObject recipe = new JsonObject();
        recipe.addProperty("type", type.toString());
        recipe.addProperty("ingredient", PrincipiaMagica.loc(OreKernels.itemName(metal)).toString());
        recipe.addProperty("ingot", "#c:ingots/" + metal.name());
        recipe.addProperty("experience", PRECIOUS_METALS.contains(metal.name()) ? 1.0F : 0.7F);
        recipe.addProperty("cookingtime", time);
        setConditions(recipe, List.of(notEmpty("ingots/" + metal.name())));
        return recipe;
    }

    /**
     * The ore of the metal that is neither dense nor sparse: the ore tag minus the union of both rate tags.
     */
    private JsonObject singularOre(String metal) {
        JsonArray rates = new JsonArray();
        rates.add("#c:ore_rates/dense");
        rates.add("#c:ore_rates/sparse");
        JsonObject union = new JsonObject();
        union.addProperty(INGREDIENT_TYPE, "neoforge:compound");
        union.add("children", rates);

        JsonObject difference = new JsonObject();
        difference.addProperty(INGREDIENT_TYPE, "neoforge:difference");
        difference.addProperty("base", "#c:ores/" + metal);
        difference.add("subtracted", union);
        return difference;
    }

    /**
     * The ore of the metal that is also in the rate tag: the dense or the sparse ore of the metal. For a metal without ore in that rate the
     * recipe does not load, see {@link OreKernelConditions.TagsIntersect}.
     */
    private JsonObject intersection(String metal, String rate) {
        JsonArray children = new JsonArray();
        children.add("#c:ores/" + metal);
        children.add("#c:" + rate);
        JsonObject intersection = new JsonObject();
        intersection.addProperty(INGREDIENT_TYPE, "neoforge:intersection");
        intersection.add("children", children);
        return intersection;
    }

    /**
     * Sets the load conditions of the recipe. All must hold for it to load.
     */
    private static void setConditions(JsonObject recipe, List<JsonObject> conditions) {
        JsonArray array = new JsonArray();
        conditions.forEach(array::add);
        recipe.add("neoforge:conditions", array);
    }

    /**
     * @return the condition that the tag, given without its {@code c:} namespace, is not empty.
     */
    private static JsonObject notEmpty(String tagPath) {
        JsonObject tagEmpty = new JsonObject();
        tagEmpty.addProperty("type", "neoforge:tag_empty");
        tagEmpty.addProperty("tag", "c:" + tagPath);
        JsonObject not = new JsonObject();
        not.addProperty("type", "neoforge:not");
        not.add("value", tagEmpty);
        return not;
    }

    /**
     * @return the condition that some item is in both tags, see {@link OreKernelConditions.TagsIntersect}.
     */
    private static JsonObject tagsIntersect(String a, String b) {
        JsonObject condition = new JsonObject();
        condition.addProperty("type", ConditionRegistry.TAGS_INTERSECT.getId().toString());
        condition.addProperty("a", "c:" + a);
        condition.addProperty("b", "c:" + b);
        return condition;
    }

    /**
     * @return the condition that some item is in the base tag and in none of the subtracted tags, see {@link OreKernelConditions.TagDifference}.
     */
    private static JsonObject tagDifference(String base, String... subtracted) {
        JsonArray tags = new JsonArray();
        for (String tag : subtracted) {
            tags.add("c:" + tag);
        }
        JsonObject condition = new JsonObject();
        condition.addProperty("type", ConditionRegistry.TAG_DIFFERENCE.getId().toString());
        condition.addProperty("base", "c:" + base);
        condition.add("subtracted", tags);
        return condition;
    }

    private static OreKernels.Metal metal(String name) {
        return OreKernels.METALS.stream().filter(metal -> metal.name().equals(name)).findFirst().orElseThrow();
    }

    /**
     * The crystallisation data of a kernel: its metal, the chain its seeds crystallise in, the base Ka of the metal, and the metals of its
     * byproduct candidates in order of preference.
     */
    private record Kernel(OreKernels.Metal metal, Chain chain, int baseKa, List<String> byproducts) {
    }

    /**
     * The kernels of all metals. The base metals refine in the light union of Silt and Ash, shard. Copper refines in Loam and Ash, and gold in Glaze
     * and Gleam. Silver and platinum refine in Glaze and Gleam too, but their base Ka is 1000, twice that of the others. Each byproduct is a kernel
     * of another metal that the refining can yield.
     */
    private static List<Kernel> kernels() {
        Chain shard = Chain.of(link(PrincipleRegistry.SHARD, 1));
        Chain loamAsh = Chain.of(link(PrincipleRegistry.LOAM, 1), link(PrincipleRegistry.ASH, 1));
        Chain glazeGleam = Chain.of(link(PrincipleRegistry.GLAZE, 1), link(PrincipleRegistry.GLEAM, 1));
        List<Kernel> kernels = new ArrayList<>();
        kernels.add(new Kernel(metal("iron"), shard, 500, List.of("nickel", "copper", "osmium")));
        kernels.add(new Kernel(metal("copper"), loamAsh, 500, List.of("gold")));
        kernels.add(new Kernel(metal("gold"), glazeGleam, 500, List.of("silver", "copper")));
        kernels.add(new Kernel(metal("tin"), shard, 500, List.of("iron")));
        kernels.add(new Kernel(metal("lead"), shard, 500, List.of("silver")));
        kernels.add(new Kernel(metal("silver"), glazeGleam, 1000, List.of("lead")));
        kernels.add(new Kernel(metal("nickel"), shard, 500, List.of("platinum", "iron")));
        kernels.add(new Kernel(metal("zinc"), shard, 500, List.of("lead")));
        // Iridium is not shipped, so osmium has no byproduct.
        kernels.add(new Kernel(metal("osmium"), shard, 500, List.of()));
        kernels.add(new Kernel(metal("uranium"), shard, 500, List.of("lead")));
        kernels.add(new Kernel(metal("aluminum"), shard, 500, List.of("iron")));
        kernels.add(new Kernel(metal("platinum"), glazeGleam, 1000, List.of("nickel")));
        return kernels;
    }

    private static Link link(Holder<Principle> principle, int multiplicity) {
        return new Link(principle, multiplicity);
    }
}
