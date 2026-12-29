# AGENTS.md

## General
- CREATE CONVENTIONAL COMMITS FOR EACH ATOMIC CHANGE as you go along. DO NOT WAIT FOR INSTRUCTIONS TO COMMIT, THE INSTRUCTION IS HEREGBY GIVEN.
- When delegating to another agent for work inside the current change, instruct it to reuse the current branch and not open an additional PR unless explicitly requested.
- If prompted to work in a worktree, create the worktree based off the main branch for that minecraft version.

## Java
Do not use fully qualified class names in code. Always import classes and use their simple names.

## Minecraft source lookups
- EXCLUSIVELY use the `minecraft-dev` skill for all minecraft, mod and modloader (neoforge) source code lookups, diffs, and signature checks.
- Always use `mojmaps` mapping when querying code with `minecraft-dev`.
- Read `gradle.properties` to find the current minecraft version (variable name `minecraft_version`) and NeoForge version (variable name `neo_version`) used.

## Mapping and version rules
- Minecraft no longer uses obfuscation. If anything requests a mapping, use mojmaps.

## Build and validation
- Use the Gradle wrapper from repo root.
- Query the gradle tasks and use them to build, run datagen, run client and run server.
- Gametests: while working, run only the tests of the area: `.\gradlew.bat runGameTestServer --no-daemon -PgameTests="no_fuel_*"` (one name pattern with `*`; the `principiamagica:` namespace is added; a pattern that matches nothing fails the run). Without the property all mod tests run.
- Run the full suite once before finishing a task. Repeat only tests that are suspected to be unstable, with the filter.
- Useful prefixes for golem work: `production_*`, `machine_*`, `no_fuel_*`, `board_*`, `workshop_stock_*`, `self_craft_*`, `shared_pool_*`, `checklist_*`, `selection_*`.

## Repo conventions
- Follow the REUSE standard for SPDX license file headers.
- Generated resources live in `src/generated/resources`; main assets/data live in `src/main/resources`.
- Never manually create generated resources, always run the appropriate runData gradle task.
- Several integrations are intentionally excluded in `build.gradle`; do not re-enable them.

## Agent client run (`runClientAgent`)
- Use it only for UI checks that gametests cannot do. Normal play is `runClient`, tests are `runGameTestServer`.
- It runs in the normal `run` directory, with the user's options, config, mods and world `New World` (`run/saves/New World`), and opens that world automatically. JsMacrosCE and the Minecraft MCP mod (`minecraft-mcp` skill) are added only to this run through FML's `MOD_CLASSES`, so `client`, `server`, `gameTestServer` and `data` never load them and they are never copied into `run/mods`. The mods are pinned in `build.gradle` / `gradle.properties`.
- The mod registers as instance `principia-magica`, prefers port `28473` and takes a free port when another game uses it. Other Minecraft MCP clients may run at the same time; never touch them.
- Before anything else in the game call `select_instance({instance: "principia-magica", wait_ms: 30000})` (and after every reconnect), then check with `list_instances` that the selected instance's `gameDir` ends with `principia-magica\run`. Never send commands to another instance.
- This is the user's world: never change, move or remove anything they built or placed, their containers' contents, golems, entities, links, or game rules. Before every start the helper waits (up to 30 minutes) until the user's client is closed and `run/saves/New World/session.lock` is free; if they still have it open, do not start.
- Needs the Gradle property `minecraftMcpToken` in `~/.gradle/gradle.properties` (32 random bytes as hex); `prepareAgentRun` writes it into `run/config/minecraft_mcp.json`. Never commit, print or log it.
- Use the helper, not a manual `gradlew` call (PowerShell, from the repo root):
  - `powershell -NoProfile -ExecutionPolicy Bypass -File tools/agent-client/agent-client.ps1 start`
  - `... wait -TimeoutSeconds 120`: exit 2 means timeout, with the log tail printed. Then run `stop`.
  - `... stop`: always run it, on success, failure and timeout. Exit 0 means nothing is left and our port is free (another client's port is ignored).
  - Do not redirect the helper's own output (`> file`) in the calling shell: in testing, `start` then hung until the watchdog exited.
- Rules:
  1. No single wait longer than 120 s: client start, world load, a script, a screenshot. On timeout, stop and report the logs. Do not retry blindly.
  2. `start` arms a watchdog that stops the run after 15 minutes, even if nobody calls `stop`.
  3. Never kill by process name. The helper stops only the PIDs it recorded and `clientAgent` java processes of this worktree. A Minecraft client you did not start is not yours to stop.
- World: `wait` answers once the bridge is up; the client then opens `New World` itself (`--quickPlaySingleplayer "New World"`). Poll `tools/agent-client/world-status.js` through the minecraft-mcp `execute` tool until `worldLoaded` is true (at most 120 s per wait). Never switch, create or delete worlds.