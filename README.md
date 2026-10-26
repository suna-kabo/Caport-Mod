<h1 align="center">caport</h1>

<p align="center">
  A small teleport helper for Minecraft Java.<br>
  <strong>H</strong> targets a block · <strong>Z</strong> finds a pressure plate
</p>

<p align="center">
  <img alt="Minecraft Java 1.8.9 and 26.3" src="https://img.shields.io/badge/Minecraft_Java-1.8.9_%7C_26.3-4C9A70?style=flat-square">
  <img alt="Forge and Fabric" src="https://img.shields.io/badge/Loaders-Forge_%7C_Fabric-6C55A3?style=flat-square">
  <img alt="Latest version 1.3.0" src="https://img.shields.io/badge/Latest-1.3.0-3977B8?style=flat-square">
</p>

**1.2.0 was caport’s first official release.** Choose the download that matches your Minecraft version and mod loader. The two JARs are different.

## Download

| Minecraft | You need | Get caport |
| --- | --- | --- |
| **1.8.9** | Forge **11.15.1.2318**, Java 8 | [Forge downloads](https://github.com/suna-kabo/Caport-Mod/releases?q=forge-1.8.9) |
| **26.3** | Fabric Loader **0.19.5+**, Fabric API **0.162.0+26.3**, Java 25 | [Fabric downloads](https://github.com/suna-kabo/Caport-Mod/releases?q=fabric-26.3) |

Use the newest release for your version. The release contains the caport JAR and its checksum.

## Install on Windows

1. Install Forge or Fabric for your Minecraft version and start that game profile once.
2. Download the matching caport JAR from the table above. For Fabric, download Fabric API too.
3. Press **Win+R**, enter `%appdata%\.minecraft`, and press Enter. Open the `mods` folder, or create it if it does not exist.
4. Copy the JAR file or files into `mods`, then start the matching Minecraft profile.

If you use a launcher with a separate game folder, open that profile’s `mods` folder instead. Keep only one caport JAR in each folder. Install caport on the client; no server installation is needed.

## Use caport

- **H** prepares a teleport to the block you are looking at.
- **Z** prepares a teleport to a nearby pressure plate.
- In the default **Manual** mode, press **Enter** to send the prepared command or **Escape** to cancel it.
- Change the keys in **Options → Controls → caport**. Minecraft saves keybinds for you.

To teleport without the extra Enter key, enable Direct mode with a command:

| Command | What it does |
| --- | --- |
| `/caport status` | Shows your current mode and cooldown. |
| `/caport manual` | Turns on Enter-to-confirm mode. |
| `/caport direct` | Turns on Direct mode in singleplayer. |
| `/caport direct authorized` | Turns on Direct mode for this private server. |
| `/caport direct hypixel-risk` | Turns on Direct mode for the current Hypixel server, including Housing. |

Your settings are saved between game sessions. The first time you use Manual mode, caport shows a one-time chat hint about Direct mode. H and Z share a short cooldown in Direct mode. Holding a key does not repeat the teleport.

## Good to know

The server must allow `/tp`; it can reject or change a requested destination. Direct mode sends the command immediately. Server rules vary, and no mod can promise a particular server decision. **Use at your own risk.**

Block and pressure-plate searches use information already loaded by your game. The searches do not send extra scan or movement packets. Sending a teleport command does send its requested coordinates to the server.

## Saved settings

Keybinds are saved by Minecraft. Other caport settings are saved in your game’s `config` folder:

- Forge: `housingteleporthelper.cfg`
- Fabric: `caport.properties`

The existing Forge filename is kept so older installations retain their settings.

## License

Caport's source code is available under the [MIT License](LICENSE). The bundled
Gradle wrapper files keep their original terms; see [third-party notices](THIRD_PARTY_NOTICES.md).
