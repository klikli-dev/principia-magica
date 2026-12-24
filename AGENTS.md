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

## Repo conventions
- Follow the REUSE standard for SPDX license file headers.
- Generated resources live in `src/generated/resources`; main assets/data live in `src/main/resources`.
- Never manually create generated resources, always run the appropriate runData gradle task.
- Several integrations are intentionally excluded in `build.gradle`; do not re-enable them.

## Agent client run (`runClientAgent`)
- Use it only for UI checks that gametests cannot do. Normal play is `runClient`, tests are `runGameTestServer`.
- It runs in `run/agent` with JsMacrosCE and the Minecraft MCP bridge on `127.0.0.1:28473` (`minecraft-mcp` skill). Only this run loads these two mods; they are synced from pinned coordinates in `build.gradle`.
- Needs the Gradle property `minecraftMcpToken` in `~/.gradle/gradle.properties` (32 random bytes as hex). Never commit, print or log it.
- Use the helper, not a manual `gradlew` call (PowerShell, from the repo root):
  - `powershell -NoProfile -ExecutionPolicy Bypass -File tools/agent-client/agent-client.ps1 start`
  - `... wait -TimeoutSeconds 120`: exit 2 means timeout, with the log tail printed. Then run `stop`.
  - `... stop`: always run it, on success, failure and timeout. Exit 0 means nothing is left and port 28473 is free.
  - Do not redirect the helper's own output (`> file`) in the calling shell: in testing, `start` then hung until the watchdog exited.
- Rules:
  1. No single wait longer than 120 s: client start, world load, a script, a screenshot. On timeout, stop and report the logs. Do not retry blindly.
  2. `start` arms a watchdog that stops the run after 15 minutes, even if nobody calls `stop`.
  3. Never kill by process name. The helper stops only the PIDs it recorded and `clientAgent` java processes of this worktree. A Minecraft client you did not start is not yours to stop.
- World: after `wait`, run `tools/agent-client/world-setup.js` through the minecraft-mcp `execute` tool (`file` = that path), then poll `tools/agent-client/world-status.js` until `worldLoaded` is true. It opens the throwaway creative flat world `agent-flat-test` or creates it. Do not delete worlds you did not create.