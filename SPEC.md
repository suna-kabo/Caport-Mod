# Caport v2.0.0 Specification

## 1. Overview & Platforms
- **Version:** `2.0.0` (continuing from `1.3.0`; `1.2.0` remains the first official release—do not revert older releases).
- **Platforms (built in sync per vertical slice):**
  - Minecraft Java **1.8.9** (Forge `11.15.1.2318`, Java 8)
  - Minecraft Java **26.3** (Fabric Loader `0.19.5+`, Fabric API `0.162.0+26.3`, Java 25)
- **Shared Core:** `src/main/java/io/github/suunxh/housingteleporthelper/core/` houses platform-independent targeting, pressure-plate selection, practice state/physics, and safety logic tested via `core-tests.gradle`.
- **Release & Documentation Policy:** Release descriptions contain changelogs only; installation requirements, usage, commands, and risk notes remain in `README.md` for non-technical readers.

---

## 2. Connection Notice & First-Time Onboarding
- **Once-per-server-connection notice:** Show `"Caport loaded"` (concise, once per server/singleplayer connection). Changing lobbies, worlds, or dimensions within the same server connection must **not** re-trigger this message.
- **First-time user onboarding (persisted in config):** On the player's first join after installing/upgrading, show a concise chat message explaining:
  - `/caport` opens the Caport configuration menu.
  - `/caport help` lists all Caport commands and their basic functions.
  - Keybinds can be customized in the standard Minecraft **Options → Controls** menu.

---

## 3. Direct Teleportation & Keybinds
- **Direct TP only:**
  - Remove the Manual confirmation mode, Enter-to-confirm chat preparation flow, `/caport manual`, `/caport direct ...` authorization/hypixel-risk subcommands, and precaution/warning hint messages.
  - Pressing a teleport keybind directly sends `/tp` (respecting cooldown, with no extra cooldown reminder chat spam).
- **Keybinds (all configurable in standard Minecraft Controls):**
  - `H` — **TP onto block:** Teleport onto the standing/climbing surface of the aimed block.
  - `J` — **TP into block:** Teleport into the aimed block's cell (`RAW` voxel space, independent of standing-on-top logic).
  - `Z` — **Pressure Plate TP:** Prioritize pressure plates aligned with the player's crosshair / view direction; fall back to the nearest pressure plate within the configured cone and range if none are aimed at.
  - `I` — **Local Practice Mode toggle**
  - `O` — **Real-World Practice Mode toggle**
  - **Config Menu keybind** — **Unbound by default** (`0` / `UNKNOWN`).
- **Raycast Range & Cooldown:**
  - Longer default target raycast range: **128 blocks** (configurable in Config Menu, up to 256).
  - Keep or shorten the shared direct `/tp` cooldown (currently 4 ticks / 0.2s, configurable) without emitting cooldown reminder chat messages.

---

## 4. Client Commands
All `/caport` commands are handled strictly client-side and **never** forwarded to the server:
- `/caport` — Opens the Caport Config Menu.
- `/caport help` — Displays all Caport commands and their basic functions in client chat.

---

## 5. Config Menu & Configurable HUD
- **Entry points:**
  1. `/caport` command
  2. Unbound-by-default Config Menu keybind
  3. A **Caport** button placed alongside the standard Minecraft **Esc Pause Menu**
- **Configurable settings (persisted in config):**
  - **Emerald slot** (default hotbar slot `1–9`, e.g. `1`)
  - **Red Dye slot** (default hotbar slot `1–9`, e.g. `2`)
  - **HUD position** (drag-and-drop repositionable directly in Config/HUD edit mode)
  - **HUD colors** (bright, distinct configurable colors for `Local Practice` and `Real Practice`)
  - **Target raycast max range** (default `128`, configurable)
  - **TP cooldown ticks** (default `<= 4`, configurable)
  - **Include yaw/pitch in `/tp`** (toggle + server syntax support check during implementation)
- **Mode indicator behavior:**
  - Entering or exiting either practice mode sends a clear chat message.
  - Active practice mode renders a bright HUD label using **Title Case** (`Local Practice` or `Real Practice`, never ALL CAPS).

---

## 6. Real-World Practice Mode (`O` key)
- **Single checkpoint slot (1 slot):** Initialized empty or to current position on entry (or updated via Emerald); persists only within the active session/mode or as configured.
- **Client-Side Virtual Hotbar Overlay:**
  - Displays a virtual **Emerald** (Save Checkpoint) and virtual **Red Dye** (Return to Checkpoint) at the configured hotbar slots without touching the real server inventory or sending `HeldItemChange`.
  - **Right-click on Emerald slot:** Intercepted locally (**0 packets**); records the real player's `(X, Y, Z, yaw, pitch)`.
  - **Right-click on Red Dye slot:** Intercepted locally (cancels native `UseItem` / `BlockPlace` packet); sends a standard `/tp` command (with yaw/pitch if enabled and supported) to return the real player to the saved checkpoint.
- **Exit (`O` key):** Restores the normal hotbar display and native click behavior.

---

## 7. Local Practice Mode (`I` key)
- **Single checkpoint slot (1 slot):** Initialized to the player's position and look direction at the moment Local Practice Mode is entered. **No auto-reset** on fall.
- **Local Simulated Player:**
  - Runs in the same Minecraft instance without reconnecting or reloading the world.
  - Simulates vanilla player physics (bounding box `0.6 x 1.8`, gravity, jumping, movement, sprint, sneak, and block collisions) against currently loaded chunks.
  - **Unloaded chunks must NOT be treated as air** (block collision / movement stops at unloaded chunk boundaries).
  - Camera and keyboard/mouse inputs are routed exclusively to the simulated player; normal attack/block-interact actions are blocked from reaching the server.
  - **Virtual Emerald & Red Dye (0 packets):**
    - Right-click Emerald: saves simulated player's `(X, Y, Z, yaw, pitch)` locally.
    - Right-click Red Dye: resets simulated player's position, rotation, and velocity back to the saved point locally (**no `/tp` packet**).
  - **Local `H` / `J` / `Z`:** While in Local Practice Mode, `H`, `J`, and `Z` move the **local simulated player** directly (**0 `/tp` packets** sent to server).
- **Real Player Continuity & Safe Auto-Exit:**
  - The real player remains connected and stationary on the server with normal vanilla keep-alive / position sync and continues receiving server packets normally (never suppress server corrections or freeze/blink packets).
  - **Auto-exit triggers:** Server teleport, world/dimension change, player death, or disconnect must cleanly exit Local Practice Mode and restore camera, mouse, keyboard states, and hotbar.
  - **Non-triggers:** Minor server pushes/knockback or non-fatal damage do **not** emit warnings and do **not** exit Local Practice Mode.
  - On exit (`I` key or auto-exit), return camera and control to the real player at the **real player's latest server state**—never force old coordinates onto the real player.

---

## 8. Hypixel & Watchdog Packet-Safety Invariants
- **Zero anomalous packets in Practice Modes:**
  - Local Practice Mode sends **0** movement, rotation, attack, interaction, use-item, block-place, or held-item-change packets for the simulated player.
  - Real-World Practice Mode's virtual Emerald/Red Dye clicks are cancelled locally and never send `UseItem`, `BlockPlace`, or fake `HeldItemChange` packets; Red Dye return sends only a standard `/tp` chat command.
  - Client `/caport` commands are never sent to the server.
- **Honest Risk Disclaimer:** No third-party client mod can guarantee 100% immunity from Hypixel/Watchdog bans; automated `/tp` commands are client-side chat macros and remain use-at-your-own-risk. Local simulation physics may also differ slightly from server physics (e.g., Housing launch pads, custom effects, lag, or server corrections).
