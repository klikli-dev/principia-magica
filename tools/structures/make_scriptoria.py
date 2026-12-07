# SPDX-FileCopyrightText: 2026 klikli-dev
#
# SPDX-License-Identifier: MIT

"""Writes the buried scriptoria structure template (7x5x7, StructureTemplate format, gzip NBT).

By default it writes src/main/resources/data/principiamagica/structure/buried_scriptoria.nbt in this repository. See README.md.

Layout, local coordinates (x, y, z), origin at the template corner. The jigsaw places the origin 5 blocks below the
surface, so local y=4 is the surface layer: the terrain stays there, except for the pillar marker.

  y=4  surface layer: only the weathered pillar marker at (3, 4, 3); everything else is left to the terrain
  y=3  roof: sand, with some gravel. It is one block below the surface. Sand and gravel become suspicious blocks through
       the processor list, so the roof is the dig-in point.
  y=1-2  room: sandstone walls on the perimeter, air inside, a scribe's desk, two bookshelves, a chest
  y=0  floor: smooth sandstone, with two clay patches
"""
import sys
from pathlib import Path

from nbt_tool import write_gzip_root, read_gzip_root, TAG_COMPOUND, TAG_INT, TAG_LIST, TAG_STRING, TAG_END

REPO_ROOT = Path(__file__).resolve().parents[2]
DEFAULT_OUT = REPO_ROOT / "src" / "main" / "resources" / "data" / "principiamagica" / "structure" / "buried_scriptoria.nbt"

DATA_VERSION = 4790  # the data version of 26.1.2, from version.json of the game

SIZE = (7, 5, 7)
PALETTE = [
    "minecraft:air",
    "minecraft:smooth_sandstone",
    "minecraft:sandstone",
    "minecraft:chiseled_sandstone",
    "minecraft:bookshelf",
    "principiamagica:scribes_desk",
    "minecraft:chest",
    "minecraft:clay",
    "minecraft:sand",
    "minecraft:gravel",
]
IDX = {name: i for i, name in enumerate(PALETTE)}

DESK = (3, 1, 1)
SHELVES = [(1, 1, 2), (1, 1, 4)]
CHEST = (5, 1, 5)
MARKER = (3, 4, 3)
CLAY = [(1, 0, 5), (5, 0, 1)]


def block_at(x, y, z):
    """The state name at a position, or None for the terrain (the template leaves it alone)."""
    perimeter = x in (0, 6) or z in (0, 6)
    if y == 0:
        return "minecraft:clay" if (x, z) in [(1, 5), (5, 1)] else "minecraft:smooth_sandstone"
    if y in (1, 2):
        if perimeter:
            return "minecraft:chiseled_sandstone" if (y == 2 and (x + z) % 4 == 0) else "minecraft:sandstone"
        if (x, y, z) == DESK:
            return "principiamagica:scribes_desk"
        if (x, y, z) in SHELVES:
            return "minecraft:bookshelf"
        if (x, y, z) == CHEST:
            return "minecraft:chest"
        return "minecraft:air"
    if y == 3:
        return "minecraft:gravel" if (2 * x + 3 * z) % 7 == 0 else "minecraft:sand"
    if y == 4:
        return "minecraft:chiseled_sandstone" if (x, y, z) == MARKER else None
    return None


def int_list(values):
    return (TAG_LIST, (TAG_INT, values))


def block_entries():
    blocks = []
    for y in range(SIZE[1]):
        for x in range(SIZE[0]):
            for z in range(SIZE[2]):
                name = block_at(x, y, z)
                if name is None:
                    continue
                entry = {
                    "pos": int_list([x, y, z]),
                    "state": (TAG_INT, IDX[name]),
                }
                if name == "minecraft:chest":
                    entry["nbt"] = (TAG_COMPOUND, {
                        "LootTable": (TAG_STRING, "minecraft:chests/desert_pyramid"),
                    })
                blocks.append(entry)
    return blocks


def palette_entries():
    return [{"Name": (TAG_STRING, name)} for name in PALETTE]


def ascii_layers():
    glyph = {
        "minecraft:air": ".", "minecraft:smooth_sandstone": "_", "minecraft:sandstone": "#",
        "minecraft:chiseled_sandstone": "c", "minecraft:bookshelf": "b", "principiamagica:scribes_desk": "D",
        "minecraft:chest": "C", "minecraft:clay": "k", "minecraft:sand": "s", "minecraft:gravel": "g", None: " ",
    }
    lines = []
    for y in reversed(range(SIZE[1])):
        lines.append(f"y={y}")
        for z in range(SIZE[2]):
            lines.append("  " + "".join(glyph[block_at(x, y, z)] for x in range(SIZE[0])))
    return "\n".join(lines)


def main():
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_OUT
    root = {
        "DataVersion": (TAG_INT, DATA_VERSION),
        "size": int_list(list(SIZE)),
        "palette": (TAG_LIST, (TAG_COMPOUND, palette_entries())),
        "blocks": (TAG_LIST, (TAG_COMPOUND, block_entries())),
        "entities": (TAG_LIST, (TAG_END, [])),
    }
    write_gzip_root(out, root)
    print(ascii_layers())
    back = read_gzip_root(out)
    print("wrote", out)
    print("size", back["size"][1], "palette", len(back["palette"][1]), "blocks", len(back["blocks"][1]))


if __name__ == "__main__":
    main()
