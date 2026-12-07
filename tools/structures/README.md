<!--
SPDX-FileCopyrightText: 2026 klikli-dev

SPDX-License-Identifier: MIT
-->

# Structure generators

Scripts that write structure templates for the mod. They are plain Python 3 with no dependencies.

## `make_scriptoria.py`

Writes the template of the buried scriptoria, `src/main/resources/data/principiamagica/structure/buried_scriptoria.nbt`.
The layout and its reasons are described in the script's docstring.

```sh
python tools/structures/make_scriptoria.py
```

The output path is relative to the script, so the command works from any directory. Pass a path to write elsewhere:

```sh
python tools/structures/make_scriptoria.py <out.nbt>
```

The script prints an ASCII view of each layer and reads the file back to check it.

Output is deterministic: the gzip header has no timestamp or file name, so running the script again gives the same bytes. Commit the
regenerated template only when its contents change.

## `nbt_tool.py`

The NBT reader and writer the generators use. Run it on a template to inspect it:

```sh
python tools/structures/nbt_tool.py src/main/resources/data/principiamagica/structure/buried_scriptoria.nbt
```
