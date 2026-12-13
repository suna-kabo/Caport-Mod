<h1 align="center">Caport</h1>

<p align="center">
  A client-side teleport &amp; practice helper for Minecraft Java.<br>
  <strong>H</strong> TP onto block · <strong>J</strong> TP into block · <strong>Z</strong> Pressure plate TP · <strong>I</strong> Local Practice · <strong>O</strong> Real Practice · <strong>K</strong> Freecam
</p>

<p align="center">
  <img alt="Minecraft Java 1.8.9 and 26.3" src="https://img.shields.io/badge/Minecraft_Java-1.8.9_%7C_26.3-4C9A70?style=flat-square">
  <img alt="Forge and Fabric" src="https://img.shields.io/badge/Loaders-Forge_%7C_Fabric-6C55A3?style=flat-square">
  <img alt="Latest version 2.1.1" src="https://img.shields.io/badge/Latest-2.1.1-3977B8?style=flat-square">
</p>

**1.2.0 was Caport’s first official release.** Choose the download that matches your Minecraft version and mod loader. The two JARs are different.

## Download

| Minecraft | You need | Get Caport |
| --- | --- | --- |
| **1.8.9** | Forge **11.15.1.2318**, Java 8 | [Forge downloads](https://github.com/suna-kabo/Caport-Mod/releases?q=forge-1.8.9) |
| **26.3** | Fabric Loader **0.19.5+**, Fabric API **0.162.0+26.3**, Java 25 | [Fabric downloads](https://github.com/suna-kabo/Caport-Mod/releases?q=fabric-26.3) |

Use the newest release for your version. Each release contains the Caport JAR and its checksum.

## Install on Windows

1. Install Forge or Fabric for your Minecraft version and start that game profile once.
2. Download the matching Caport JAR from the table above. For Fabric, download Fabric API too.
3. Press **Win+R**, enter `%appdata%\.minecraft`, and press Enter. Open the `mods` folder, or create it if it does not exist.
4. Copy the JAR file or files into `mods`, then start the matching Minecraft profile.

If you use a launcher with a separate game folder, open that profile’s `mods` folder instead. Keep only one Caport JAR in each folder. Install Caport on the client; no server installation is needed.

## Controls & Usage

All keybinds can be changed in **Options → Controls → caport** (1.8.9) or **Options → Controls → Key Binds → caport** (26.3):

- **H** — **TP Onto Block**: Directly teleports (`/tp`) onto the block you are looking at (up to 128 blocks by default).
- **J** — **TP Into Block**: Directly teleports (`/tp`) inside the space of the block you are looking at.
- **Z** — **Pressure Plate TP**: Teleports to the pressure plate you are aiming at (or falls back to the nearest plate in front of you).
- **I** — **Local Practice Mode**: Simulates a local practice player in the current world without moving your real character or sending movement/teleport packets to the server. Entering automatically selects the Red Dye slot; exiting restores your original hotbar slot.
  - Switch virtual hotbar slots with `1–9` or mouse scroll without modifying your real inventory.
  - Virtual **Emerald** (default slot 1): Right-click to save your local practice checkpoint.
  - Virtual **Red Dye** (default slot 2): Right-click to reset back to your local checkpoint (0 server packets).
  - Virtual **Slimeball** (default slot 3): Right-click to exit Local Practice Mode and return to your real character.
  - **H / J / Z** inside Local Practice Mode move only the local simulated player.
  - Double-tap Space to toggle **Local Flight** (enabled by default; toggleable via keybind, config menu, or `/caport flight`).
  - Press **I** again (or right-click **Slimeball**) to exit and return to your real character.
- **O** — **Real Practice Mode**: Shows a client-side virtual **Emerald** (default slot 1) and **Red Dye** (default slot 2) on your hotbar without modifying your real inventory. Entering automatically selects the Red Dye slot; exiting or switching modes restores your original hotbar slot.
  - Right-click **Emerald** to save your current position.
  - Right-click **Red Dye** to run `/tp` back to your saved position.
  - Press **O** again to exit.
- **K** — **Freecam**: Detaches your camera into NoClip free flight (`0` movement packets) while keeping your real character frozen.
  - Available in normal gameplay and **Real Practice Mode** (unavailable inside **Local Practice Mode**).
  - Adjust **Freecam Speed** (`0.5x`–`3.0x`) in the Caport config menu.
  - **H / J / Z** aim from the Freecam camera; auto-exits on death, world change, or server teleport.
- **Toggle Local Flight** (unbound by default): Set an optional keybind in Controls, toggle it in the config menu, or run `/caport flight`.
- **Open Config Menu** (unbound by default): Set an optional keybind in Controls, click the **Caport** button in **Options** or the **Esc Pause Menu**, or run `/caport`.

## Commands

All `/caport` commands run locally on your client and are never sent to the server:

| Command | What it does |
| --- | --- |
| `/caport` | Opens the Caport settings menu (slots, HUD position & colors, TP range, cooldown, Local Flight, Freecam Speed). |
| `/caport flight [on\|off]` | Toggles or sets creative flight availability in Local Practice Mode (default: ON). |
| `/caport help` | Shows all Caport commands and their basic functions in chat. |

## Good to know

- **Server permissions & risk:** Direct `/tp` commands (`H`, `J`, `Z`, and Real Practice Red Dye) require the server to allow `/tp` (for example, Hypixel Housing with `/tp` permission). Automated `/tp` commands are client-side chat macros, and no mod can guarantee 100% immunity from server rules or anti-cheat checks. **Use at your own risk.**
- **Local Practice accuracy:** Local Practice is a client-side physics simulation over loaded chunks; it may contain bugs and may not always be 100% accurate compared to real server movement. Server-side custom effects, launch pads, moving entities, lag, or unloaded areas can also cause differences between local practice and real jumps.
- **Saved settings & upgrades:** Custom keybinds are saved by Minecraft in `options.txt` and are preserved when upgrading Caport within the same game profile (do not launch without the mod between upgrades, and keep separate game folders for 1.8.9 and 26.3). Other Caport settings are saved in your game’s `config` folder (`housingteleporthelper.cfg` for Forge, `caport.properties` for Fabric).

## License

Caport's source code is available under the [MIT License](LICENSE). The bundled Gradle wrapper files keep their original terms; see [third-party notices](THIRD_PARTY_NOTICES.md).
