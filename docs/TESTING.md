# Testing caport

Run both platform builds before publishing a change (`.\verify.ps1` on Windows). Each build runs the shared
targeting, pressure-plate, practice-mode, command, and configuration tests.

## Forge 1.8.9

Use Java 8. From the repository root, prepare the Forge workspace and build:

```sh
./gradlew setupDecompWorkspace getAssetIndex -x getAssets --max-workers=2
python3 tools/fetch-assets.py
./gradlew setupDecompWorkspace build --max-workers=2
```

Test results are written under `build/test-results/`.

## Fabric 26.3

Use Java 25:

```sh
./fabric-26.3/gradlew -p fabric-26.3 build --max-workers=2
```

Test results are written under `fabric-26.3/build/test-results/`. The automated
workflow also starts a development client and checks that it reaches the title
screen.

## Quick in-game check

In a local test world:

- **H** directly sends `/tp` onto the aimed block; **J** sends `/tp` into the aimed block.
- **Z** prioritizes the aimed pressure plate and falls back to the nearest plate in front of you.
- `/caport` or the **Caport** button in the Pause Menu opens the Config & HUD editor; `/caport help` lists commands.
- **O** toggles **Real Practice** (virtual Emerald saves position, Red Dye runs `/tp` back).
- **I** toggles **Local Practice** (simulated local movement, virtual Emerald/Red Dye and H/J/Z act locally with 0 server `/tp` or movement packets).
