// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.scriptoria.BuriedScriptoria;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The find profiles of the archaeology sites. The datagen writes each one inline into the loot modifier of its table, see
 * {@code PrincipiaMagicaGlobalLootModifierProvider}, so a datapack can tune a site by editing its modifier JSON.
 * <p>
 * Each site has a principle focus and a research focus, from the design notes. The principle focus is the list of principles in the
 * profile. The research focus is the payload types that lean toward the readings the site is known for, in the type weights.
 * <ul>
 *     <li>Desert wells and pyramids: Silt, Ash, Gleam. Libation and purification: Natron, Wabet Basin, Drying Slab, Glaze and Shard
 *     readings. Formula ostraca lean that way.</li>
 *     <li>Warm and cold ocean ruins: Sap, Silt, Mire, Bitumen. Dissolution and dark union: Steeping Jar, Alembic, Natron Bed, and the T2
 *     Cistern leads Brine, Sinew and Veil. Formula ostraca lean that way.</li>
 *     <li>Trail ruins: Loam, Sap, Silt. Golems and practical craft: Quickened Clay, Axioms (Loam, Shard, Mire cores), Kudurru and the
 *     Scribe's Desk chains. Weathered decree tablets, formula ostraca and cylinder seals (the clay of the craft) lean that way.</li>
 *     <li>Buried scriptoria: mixed and exalted principles (Alabaster, Stele, Veil). T2 and T3 decrees and predecessor lore: the weathered
 *     tablets, the complete decrees and the cylinder seals lean up. The rarest site, with the highest chance.</li>
 * </ul>
 * A table that has no profile gets {@link FindProfile#DEFAULT}.
 */
public final class FindProfiles {

    private FindProfiles() {
    }

    public static final FindProfile DESERT = new FindProfile(
            0.35,
            Map.of(PrincipiaMagica.loc("formula_ostracon"), 1.5),
            List.of(
                    PrincipiaMagica.loc("silt"),
                    PrincipiaMagica.loc("ash"),
                    PrincipiaMagica.loc("gleam"),
                    PrincipiaMagica.loc("shard"),
                    PrincipiaMagica.loc("glaze")),
            1.0);

    public static final FindProfile OCEAN = new FindProfile(
            0.3,
            Map.of(PrincipiaMagica.loc("formula_ostracon"), 1.25),
            List.of(
                    PrincipiaMagica.loc("sap"),
                    PrincipiaMagica.loc("silt"),
                    PrincipiaMagica.loc("mire"),
                    PrincipiaMagica.loc("bitumen"),
                    PrincipiaMagica.loc("brine"),
                    PrincipiaMagica.loc("sinew"),
                    PrincipiaMagica.loc("veil")),
            1.0);

    public static final FindProfile TRAIL = new FindProfile(
            0.4,
            Map.of(
                    PrincipiaMagica.loc("weathered_decree"), 1.5,
                    PrincipiaMagica.loc("formula_ostracon"), 1.25,
                    PrincipiaMagica.loc("cylinder_seal"), 1.25),
            List.of(
                    PrincipiaMagica.loc("loam"),
                    PrincipiaMagica.loc("sap"),
                    PrincipiaMagica.loc("silt"),
                    PrincipiaMagica.loc("shard"),
                    PrincipiaMagica.loc("mire")),
            1.0);

    /**
     * The buried scriptoria, the rarest site. The research focus is the decrees: weathered tablets and complete decrees weigh up, and the
     * exalted principles of the focus (Alabaster, Stele, Veil) raise the ostraca that carry them.
     */
    public static final FindProfile SCRIPTORIA = new FindProfile(
            0.5,
            Map.of(
                    PrincipiaMagica.loc("weathered_decree"), 2.0,
                    PrincipiaMagica.loc("complete_decree"), 1.5,
                    PrincipiaMagica.loc("cylinder_seal"), 2.0),
            List.of(
                    PrincipiaMagica.loc("alabaster"),
                    PrincipiaMagica.loc("stele"),
                    PrincipiaMagica.loc("veil")),
            1.0);

    /**
     * The archaeology tables that brushing draws from, each with the find profile of its site. The loot modifiers are written from this map by
     * datagen, see {@code PrincipiaMagicaGlobalLootModifierProvider}. The Sight reads it too, to lean the preview of a suspicious block toward
     * the site it lies in, see {@link #forTable}.
     */
    public static final Map<Identifier, FindProfile> BY_TABLE = Map.of(
            Identifier.withDefaultNamespace("archaeology/desert_well"), DESERT,
            Identifier.withDefaultNamespace("archaeology/desert_pyramid"), DESERT,
            Identifier.withDefaultNamespace("archaeology/ocean_ruin_cold"), OCEAN,
            Identifier.withDefaultNamespace("archaeology/ocean_ruin_warm"), OCEAN,
            Identifier.withDefaultNamespace("archaeology/trail_ruins_common"), TRAIL,
            Identifier.withDefaultNamespace("archaeology/trail_ruins_rare"), TRAIL,
            BuriedScriptoria.LOOT_TABLE.identifier(), SCRIPTORIA);

    /**
     * @return the find profile of the site whose archaeology table has the id, empty for a table that is not a site.
     */
    public static Optional<FindProfile> forTable(Identifier table) {
        return Optional.ofNullable(BY_TABLE.get(table));
    }
}
