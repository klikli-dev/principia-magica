// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.spec.GolemSpec;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import com.klikli_dev.principiamagica.content.libation.vessel.NemsetJarBlock;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Crafting table recipes. Golems are a single item carrying a {@link GolemSpec} component, so each material gets its
 * own recipe whose result carries the component.
 */
public class ShapedRecipeProvider implements DataProvider {
    private static final String RECIPE_TYPE = "minecraft:crafting_shaped";

    private final PackOutput.PathProvider pathProvider;
    private final CompletableFuture<HolderLookup.Provider> lookupProvider;

    private RegistryOps<JsonElement> registryOps;
    private HolderGetter<Item> items;

    public ShapedRecipeProvider(PackOutput packOutput, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        this.pathProvider = packOutput.createPathProvider(PackOutput.Target.DATA_PACK, "recipe");
        this.lookupProvider = lookupProvider;
    }

    @Override
    public String getName() {
        return "Recipes/" + PrincipiaMagica.MODID;
    }

    @Override
    public CompletableFuture<?> run(CachedOutput output) {
        return this.lookupProvider.thenCompose(provider -> {
            this.registryOps = provider.createSerializationContext(JsonOps.INSTANCE);
            this.items = provider.lookupOrThrow(Registries.ITEM);

            Map<Identifier, JsonObject> recipes = new LinkedHashMap<>();
            this.buildRecipes(RecipeDataWriter.collector(recipes));
            return RecipeDataWriter.save(output, this.pathProvider, recipes, Function.identity());
        });
    }

    private void buildRecipes(BiConsumer<Identifier, JsonObject> consumer) {
        this.woodGolemRecipe(consumer);

        this.shaped(consumer, ItemRegistry.BRASS_BLOCK.get(),
                List.of("III", "III", "III"),
                Map.of('I', ItemRegistry.BRASS_INGOT.get()));

        this.shaped(consumer, ItemRegistry.COPPER_STYLUS.get(),
                List.of("  C", " S ", "S  "),
                Map.of('C', Items.COPPER_INGOT, 'S', Items.STICK));

        // The vanilla brush shape, with brass for the copper and a feather for the bristles.
        this.shaped(consumer, ItemRegistry.SCRIBES_BRUSH.get(),
                List.of(" F ", " B ", " S "),
                Map.of('F', Items.FEATHER, 'B', ItemRegistry.BRASS_INGOT.get(), 'S', Items.STICK));

        this.shaped(consumer, ItemRegistry.LIBATION_SLAB.get(),
                List.of("TTT", "BBB"),
                Map.of('T', Items.SMOOTH_SANDSTONE_SLAB, 'B', Items.SANDSTONE));

        this.shaped(consumer, ItemRegistry.LIBATION_SPOUT.get(),
                List.of("TT", "BN"),
                Map.of('T', Items.SMOOTH_SANDSTONE_SLAB, 'B', Items.SANDSTONE, 'N', Items.COPPER_NUGGET));

        this.shaped(consumer, ItemRegistry.VESSEL_TAP.get(),
                List.of("CC", " C"),
                Map.of('C', ItemRegistry.BRASS_INGOT.get()));

        this.shaped(consumer, ItemRegistry.IMBUING_TROUGH.get(),
                List.of("B B", "BBB"),
                Map.of('B', Items.BRICK));

        this.shaped(consumer, ItemRegistry.WABET_BASIN.get(),
                List.of("SNS", "SCS"),
                Map.of('S', Items.SANDSTONE, 'N', ItemRegistry.NATRON.get(), 'C', Items.COPPER_INGOT));

        this.shaped(consumer, ItemRegistry.STEEPING_JAR.get(),
                List.of("BWB", "BCB", "BBB"),
                Map.of('B', Items.BRICK, 'W', Items.STRING, 'C', Items.COPPER_INGOT));

        // Only an empty clay phial: a filled one would be consumed with its principles.
        this.recipe(consumer, PrincipiaMagica.loc("alembic"), ItemRegistry.ALEMBIC.get(), 1, DataComponentPatch.EMPTY,
                List.of("CPC", "T T"),
                Map.of('C', Ingredient.of(Items.COPPER_INGOT),
                        'P', DataComponentIngredient.of(false, DataComponentPatch.builder().remove(DataComponentRegistry.STORED_LIBATION.get()).build(), ItemRegistry.CLAY_PHIAL.get()),
                        'T', Ingredient.of(Items.TERRACOTTA)));

        // Paper for the papyrus, brick for the clay, sticks for the legs
        this.shaped(consumer, ItemRegistry.SCRIBES_DESK.get(),
                List.of("PPP", "BBB", "S S"),
                Map.of('P', Items.PAPER, 'B', Items.BRICK, 'S', Items.STICK));

        this.shaped(consumer, ItemRegistry.NATRON_BED.get(),
                List.of("NNN", "SSS"),
                Map.of('N', ItemRegistry.NATRON.get(), 'S', Items.SMOOTH_STONE_SLAB));

        this.shaped(consumer, ItemRegistry.STORAGE_JAR.get(),
                List.of("TTT", "T T", "TTT"),
                Map.of('T', Items.TERRACOTTA));

        // A ring of fired clay around a plank centre. The ring is eight bricks, so no jar recipe matches it.
        // The board is gated by iron, the shelf is planks only
        this.shapedIngredients(consumer, ItemRegistry.ORDER_BOARD.get(),
                List.of("PPP", "PIP", "PPP"),
                Map.of('P', Ingredient.of(this.items.getOrThrow(ItemTags.PLANKS)), 'I', Ingredient.of(Items.IRON_INGOT)));

        // The handheld board: the board's planks and iron, as a ring, so it is gated by the same iron
        this.shapedIngredients(consumer, ItemRegistry.PORTABLE_ORDER_BOARD.get(),
                List.of("PIP", "I I", "PIP"),
                Map.of('P', Ingredient.of(this.items.getOrThrow(ItemTags.PLANKS)), 'I', Ingredient.of(Items.IRON_INGOT)));

        this.shapedIngredients(consumer, ItemRegistry.TABLET_SHELF.get(),
                List.of("PPP", " P ", "PPP"),
                Map.of('P', Ingredient.of(this.items.getOrThrow(ItemTags.PLANKS))));

        this.shapedIngredients(consumer, ItemRegistry.CLAY_COFFER.get(),
                List.of("BBB", "BPB", "BBB"),
                Map.of('B', Ingredient.of(Items.BRICK), 'P', Ingredient.of(this.items.getOrThrow(ItemTags.PLANKS))));

        // The Slate Archive: clay and brick based slates in batches, affordable at the golem stage, and the index with copper and lapis.
        this.recipe(consumer, PrincipiaMagica.loc("archive_slate"), ItemRegistry.ARCHIVE_SLATE.get(), 4, DataComponentPatch.EMPTY,
                List.of("BC", "CB"),
                Map.of('B', Ingredient.of(Items.BRICK), 'C', Ingredient.of(Items.CLAY_BALL)));

        this.shaped(consumer, ItemRegistry.ARCHIVE_INDEX.get(),
                List.of(" L ", "BCB", "BBB"),
                Map.of('L', Items.LAPIS_LAZULI, 'B', Items.BRICK, 'C', Items.COPPER_INGOT));

        // The clay slate library: fired clay bricks, copper and lapis. Brass belongs to the later metal refining, after the golem workshop stage,
        // so the early mechanism uses copper instead of brass.
        this.shaped(consumer, ItemRegistry.SCRIBAL_ORRERY.get(),
                List.of(" L ", "BCB", "BBB"),
                Map.of('L', Items.LAPIS_LAZULI, 'B', Items.BRICK, 'C', Items.COPPER_INGOT));

        // The water clock uses fired clay bricks, copper and lapis, with a water bucket that leaves the bucket behind.
        this.shaped(consumer, ItemRegistry.WATER_CLOCK.get(),
                List.of("BCB", "BLB", " W "),
                Map.of('B', Items.BRICK, 'C', Items.COPPER_INGOT, 'L', Items.LAPIS_LAZULI, 'W', Items.WATER_BUCKET));

        this.shaped(consumer, ItemRegistry.ASTROLABE_RING.get(),
                List.of("C C", " L ", "C C"),
                Map.of('C', Items.COPPER_INGOT, 'L', Items.LAPIS_LAZULI));

        // Cheap decoration, several at a time: deepslate pillars and carved stone reliefs.
        this.recipe(consumer, PrincipiaMagica.loc("slate_pillar"), ItemRegistry.SLATE_PILLAR.get(), 4, DataComponentPatch.EMPTY,
                List.of("DD", "DD"),
                Map.of('D', Ingredient.of(Items.DEEPSLATE)));

        this.recipe(consumer, PrincipiaMagica.loc("slate_relief"), ItemRegistry.SLATE_RELIEF.get(), 4, DataComponentPatch.EMPTY,
                List.of("SS", "SS"),
                Map.of('S', Ingredient.of(Items.STONE_BRICKS)));

        // Four stone bricks in a square lay one stretch of courtyard paving
        this.shaped(consumer, ItemRegistry.COURTYARD_PAVING.get(),
                List.of("SS", "SS"),
                Map.of('S', Items.STONE_BRICKS));

        // Woven wheat, four stalks in a square: a mat for one golem to stand on
        this.shaped(consumer, ItemRegistry.WORK_MAT.get(),
                List.of("WW", "WW"),
                Map.of('W', Items.WHEAT));

        this.shaped(consumer, ItemRegistry.DREGS_JAR.get(),
                List.of("TCT", "T T", "TTT"),
                Map.of('T', Items.TERRACOTTA, 'C', Items.COAL));

        this.recipe(consumer, PrincipiaMagica.loc("nemset_jar"), ItemRegistry.NEMSET_JAR.get(), 1, DataComponentPatch.EMPTY,
                List.of("LTL", "TST", "LPL"),
                Map.of('T', Ingredient.of(Items.TERRACOTTA),
                        'L', Ingredient.of(this.items.getOrThrow(NemsetJarBlock.CORNERS)),
                        'S', Ingredient.of(ItemRegistry.LIBATION_SLAB.get()),
                        'P', Ingredient.of(ItemRegistry.PITCH.get())));

        this.recipe(consumer, PrincipiaMagica.loc("lotus_vase"), ItemRegistry.LOTUS_VASE.get(), 1, DataComponentPatch.EMPTY,
                List.of("B B", "TTT", " T "),
                Map.of('B', Ingredient.of(this.items.getOrThrow(Tags.Items.DYES_BLUE)),
                        'T', Ingredient.of(Items.TERRACOTTA)));

        this.shaped(consumer, ItemRegistry.PAPYRUS_VASE.get(),
                List.of(" S ", " T ", "TTT"),
                Map.of('S', Items.SUGAR_CANE, 'T', Items.TERRACOTTA));

        this.shaped(consumer, ItemRegistry.SEMA_TABLE.get(),
                List.of("C C", "CLC", "SSS"),
                Map.of('C', Items.COPPER_INGOT, 'L', ItemRegistry.LIBATION_SLAB.get(), 'S', Items.SANDSTONE));

        this.recipe(consumer, PrincipiaMagica.loc("libation_channel"), ItemRegistry.LIBATION_CHANNEL.get(), 4, DataComponentPatch.EMPTY,
                List.of("BBB", "B B"),
                Map.of('B', Ingredient.of(Items.BRICK)));

        this.shaped(consumer, ItemRegistry.LIBATION_LIFT.get(),
                List.of("C C", "CFC", "BPB"),
                Map.of('C', ItemRegistry.BRASS_INGOT.get(), 'F', Items.FURNACE, 'B', Items.BRICK, 'P', ItemRegistry.PITCH.get()));

        this.shaped(consumer, ItemRegistry.LIBATION_RISER.get(),
                List.of(" C ", " P ", " B "),
                Map.of('C', ItemRegistry.BRASS_INGOT.get(), 'P', ItemRegistry.PITCH.get(), 'B', Items.BRICK));

        this.shaped(consumer, ItemRegistry.DRYING_SLAB.get(),
                List.of("CCC", "SSS"),
                Map.of('C', Items.SUGAR_CANE, 'S', Items.SANDSTONE_SLAB));

        this.recipe(consumer, PrincipiaMagica.loc("unfired_clay_phial"), ItemRegistry.UNFIRED_CLAY_PHIAL.get(), 8, DataComponentPatch.EMPTY,
                List.of("CCC", " C "),
                Map.of('C', Ingredient.of(Items.CLAY_BALL)));

        this.shaped(consumer, ItemRegistry.SEEKING_SCARAB.get(),
                List.of(" B ", "LNL", " B "),
                Map.of('B', ItemRegistry.BRASS_INGOT.get(), 'L', Items.LAPIS_LAZULI, 'N', ItemRegistry.NATRON.get()));

        this.shaped(consumer, ItemRegistry.UNFIRED_CLAY_LAMP.get(),
                List.of(" C ", "CCC"),
                Map.of('C', Items.CLAY_BALL));

        // Fired clay body like the libation apparatus (trough, steeping jar, channel), on brass nugget feet
        this.shaped(consumer, ItemRegistry.CENSER.get(),
                List.of("B B", " B ", "NNN"),
                Map.of('B', Items.BRICK, 'N', ItemRegistry.BRASS_NUGGET.get()));

        this.shaped(consumer, ItemRegistry.PRINCIPLE_GAUGE.get(),
                List.of(" N ", "RGR", " N "),
                Map.of('N', ItemRegistry.BRASS_NUGGET.get(), 'R', Items.REDSTONE, 'G', Items.GLASS_PANE));

        // Meridian Dais & Celestial Optics
        this.shaped(consumer, ItemRegistry.MERIDIAN_DAIS.get(),
                List.of("BGB", "SCS", "DDD"),
                Map.of('B', ItemRegistry.BRASS_INGOT.get(), 'G', Items.GOLD_INGOT, 'S', Items.SANDSTONE, 'C', ItemRegistry.NATRON.get(), 'D', Items.SMOOTH_BASALT));

        this.shaped(consumer, ItemRegistry.CELESTIAL_COLLECTOR.get(),
                List.of("GGG", "SBS", " D "),
                Map.of('G', Items.GLASS, 'S', Items.SANDSTONE, 'B', ItemRegistry.BRASS_INGOT.get(), 'D', Items.SMOOTH_BASALT));

        this.shaped(consumer, ItemRegistry.RELAY_MIRROR.get(),
                List.of(" G ", "BSB", " S "),
                Map.of('G', Items.GLASS_PANE, 'B', ItemRegistry.BRASS_INGOT.get(), 'S', Items.SANDSTONE));

        this.shaped(consumer, ItemRegistry.LENS_STAND.get(),
                List.of(" B ", "BGB", " S "),
                Map.of('B', ItemRegistry.BRASS_INGOT.get(), 'G', Items.GLASS_PANE, 'S', Items.SANDSTONE));

        this.shaped(consumer, ItemRegistry.LIBATION_PRISM.get(),
                List.of(" Q ", "GNG", "SBS"),
                Map.of('Q', Items.QUARTZ, 'G', Items.GLASS, 'N', ItemRegistry.NATRON.get(), 'S', Items.SANDSTONE, 'B', ItemRegistry.BRASS_INGOT.get()));

        // Casting Stylus starter parts, Blank Lens, and Lens Pouch (PRINCIPIA-97)
        this.shaped(consumer, ItemRegistry.BRASS_COLLET.get(),
                List.of(" B ", "BGB", " B "),
                Map.of('B', ItemRegistry.BRASS_INGOT.get(), 'G', Items.GLASS_PANE));

        this.shaped(consumer, ItemRegistry.PITCH_WRAPPED_GRIP.get(),
                List.of("LP ", " S ", " PL"),
                Map.of('L', Items.LEATHER, 'P', ItemRegistry.PITCH.get(), 'S', Items.STICK));

        this.shaped(consumer, ItemRegistry.BLANK_LENS.get(),
                List.of(" N ", "NQN", " N "),
                Map.of('N', ItemRegistry.BRASS_NUGGET.get(), 'Q', Items.QUARTZ));

        this.shaped(consumer, ItemRegistry.LENS_POUCH.get(),
                List.of(" S ", "LBL", " L "),
                Map.of('S', Items.STRING, 'L', Items.LEATHER, 'B', ItemRegistry.BRASS_INGOT.get()));
    }

    private void woodGolemRecipe(BiConsumer<Identifier, JsonObject> consumer) {
        DataComponentPatch patch = DataComponentPatch.builder()
                .set(DataComponentRegistry.GOLEM_SPEC.get(), GolemSpec.of(GolemMaterialRegistry.WOOD))
                .build();

        this.recipe(consumer, PrincipiaMagica.loc("golem/wood"), ItemRegistry.GOLEM.get(), 1, patch,
                List.of(" L ", "QLQ", "PSP"),
                Map.of(
                        'L', Ingredient.of(this.items.getOrThrow(ItemTags.LOGS)),
                        'Q', Ingredient.of(ItemRegistry.QUICKENED_CLAY.get()),
                        'P', Ingredient.of(this.items.getOrThrow(ItemTags.PLANKS)),
                        'S', Ingredient.of(ItemRegistry.COPPER_STYLUS.get())));
    }

    private void shaped(BiConsumer<Identifier, JsonObject> consumer, ItemLike result, List<String> pattern, Map<Character, ItemLike> keys) {
        Map<Character, Ingredient> ingredients = new LinkedHashMap<>();
        keys.forEach((key, item) -> ingredients.put(key, Ingredient.of(item)));
        this.shapedIngredients(consumer, result, pattern, ingredients);
    }

    private void shapedIngredients(BiConsumer<Identifier, JsonObject> consumer, ItemLike result, List<String> pattern, Map<Character, Ingredient> ingredients) {
        this.recipe(consumer, PrincipiaMagica.loc(this.itemPath(result)), result, 1, DataComponentPatch.EMPTY, pattern, ingredients);
    }

    private void recipe(BiConsumer<Identifier, JsonObject> consumer, Identifier id, ItemLike result, int count, DataComponentPatch patch, List<String> pattern, Map<Character, Ingredient> keys) {
        JsonObject json = new JsonObject();
        json.addProperty("type", RECIPE_TYPE);
        json.addProperty("category", "misc");
        json.add("result", ItemStackTemplate.CODEC.encodeStart(this.registryOps, new ItemStackTemplate(result.asItem().builtInRegistryHolder(), count, patch)).getOrThrow());

        JsonArray patternArray = new JsonArray();
        pattern.forEach(patternArray::add);
        json.add("pattern", patternArray);

        JsonObject keyObject = new JsonObject();
        keys.forEach((key, ingredient) -> keyObject.add(String.valueOf(key), Ingredient.CODEC.encodeStart(this.registryOps, ingredient).getOrThrow()));
        json.add("key", keyObject);

        consumer.accept(id, json);
    }

    private String itemPath(ItemLike item) {
        return BuiltInRegistries.ITEM.getKey(item.asItem()).getPath();
    }
}
