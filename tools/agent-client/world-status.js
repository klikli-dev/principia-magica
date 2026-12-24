// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

// Reports the current screen and whether a level is loaded, without changing anything.
const mc = Client.getMinecraft();
console.log(JSON.stringify({
  version: String(mc.getLaunchedVersion()),
  screen: mc.screen ? String(mc.screen.getClass().getName()) : null,
  worldLoaded: mc.level != null,
  player: mc.player != null,
  playerName: mc.player != null ? String(mc.player.getName().getString()) : null,
  gameMode: mc.gameMode != null ? String(mc.gameMode.getPlayerMode()) : null,
}));
