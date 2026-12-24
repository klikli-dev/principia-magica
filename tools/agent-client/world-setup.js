// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

// Gets the agent client into a throwaway creative flat world by script: opens it if it exists, else creates it.
// Run it with the minecraft-mcp execute tool (file: this path). It returns at once: poll world-status.js until worldLoaded.
// The dimensions function is a Java MethodHandle proxy, because the game calls it on a worker thread where GraalJS may not run.
const levelId = 'agent-flat-test';
const mc = Client.getMinecraft();
const outcome = mcp.mainThread(() => {
  const ClassApi = Java.type('java.lang.Class');
  const storage = mc.getLevelSource();
  const flows = mc.createWorldOpenFlows();
  if (storage.levelExists(levelId)) {
    flows.openWorld(levelId, () => {});
    return 'opening existing ' + levelId;
  }
  const loader = mc.getClass().getClassLoader();
  const presetsClass = ClassApi.forName('net.minecraft.world.level.levelgen.presets.WorldPresets', false, loader);
  const flatMethod = Java.from(presetsClass.getDeclaredMethods()).find(m => String(m.getName()) === 'createFlatWorldDimensions');
  const handle = Java.type('java.lang.invoke.MethodHandles').lookup().unreflect(flatMethod);
  const functionClass = ClassApi.forName('java.util.function.Function', false, null);
  const dimensionsFn = Java.type('java.lang.invoke.MethodHandleProxies').asInterfaceInstance(functionClass, handle);

  const GameType = Java.type('net.minecraft.world.level.GameType');
  const Difficulty = Java.type('net.minecraft.world.Difficulty');
  const LevelSettings = Java.type('net.minecraft.world.level.LevelSettings');
  const DifficultySettings = Java.type('net.minecraft.world.level.LevelSettings$DifficultySettings');
  const WorldOptions = Java.type('net.minecraft.world.level.levelgen.WorldOptions');
  const WorldDataConfiguration = Java.type('net.minecraft.world.level.WorldDataConfiguration');
  const settings = new LevelSettings(levelId, GameType.CREATIVE, new DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
  const options = new WorldOptions(20260424, false, false);
  flows.createFreshLevel(levelId, settings, options, dimensionsFn, null);
  return 'creating ' + levelId;
});
console.log(outcome);
