# Testing caport

Run both platform builds before publishing a change. Each build runs the shared
targeting, pressure-plate, command, and configuration tests.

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

In a local test world, check that H prepares a block teleport and Z finds a
pressure plate. Manual mode should open the command for review; Enter sends it
and Escape cancels it. Direct mode sends immediately, so use a local world for
this check.
