# Validation and in-game checklist

## Original 1.0.0 validation

Validated in the cloud environment on 2026-10-09 with Temurin Java 8u472,
Gradle 2.14.1, pinned ForgeGradle 2.1, and Forge 1.8.9-11.15.1.2318:

- `./gradlew setupDecompWorkspace build --max-workers=2`: **passed** after filling
  the legacy asset cache via verified HTTPS downloads.
- Full test suite: **66 passed, 0 failed, 0 errors, 0 skipped**.
  Target/safety: 18; pressure plate search: 22; commands/keybinds: 24;
  persistent Forge configuration: 2.
- Initial core-only suite: **60 passed** before adding the four command-delivery
  tests; the complete build above exercised the current 64 core tests too.
- `./gradlew runClient`: started on an Xorg dummy display with Mesa software
  rendering, reached the Minecraft 1.8.9 main menu, and Forge reported
  **4 mods loaded and active**, including Housing Teleport Helper (the original 1.0.0 display name, now caport).
- The game generated `run/config/housingteleporthelper.cfg` with manual mode,
  authorization false, and an empty private-server allowlist.
- Both translated bindings appeared in Controls with G/H defaults. In a local
  creative flat world, G aimed at a stone block `(0,5,5)` and opened chat with
  `/tp 0.5 6 5.5`; H found a stone plate `(0,4,8)` and opened chat with
  `/tp 0.5 4 8.5`. Neither action sent a command automatically. Escape cancelled
  G; pressing Enter after H sent one command and the integrated server confirmed
  the teleport to `(0.5,4,8.5)`.
- The reobfuscated installable JAR was produced in `build/libs/`; generated
  outputs are ignored and are not intended for commit.

These are real development-client startup and representative singleplayer
functional checks, not proof of behavior on a multiplayer server. The cloud
machine has no audio device; Minecraft fell back to silent mode. No multiplayer
server permissions or Hypixel authorization have been verified. A first smoke
attempt encountered a class-loading failure after setup replaced the JAR while
the client was running; restarting with the completed artifact resolved it and
both features passed. Stop the client before rebuilding its runtime JAR.
The remaining checks below are not claimed as completed.

## Interactive checks (not yet completed)

- [ ] Install the built JAR in a normal Forge 1.8.9 client; see it in Mods.
- [x] Both actions appear in Controls with G/H defaults and the translated names (original branding).
- [ ] Rebind both keys, including a mouse button; conflicting assignments give
  feedback and perform neither action.
- [ ] Hold G/H: exactly one action. Open chat, type G/H, then close while holding
  the key: no action until a new press. Try pause/inventory screens as well.
- [ ] Aim at a full block, slab, and stair; verify top-center coordinates and
  decimal Y. Test negative X/Z, exactly the configured range, and beyond it.
- [ ] Put a ceiling/wall above the target or target a nonsolid block; no unsafe
  command is prepared. Test the world ceiling and unloaded chunk boundaries.
- [ ] Place each of the four vanilla plate types on ordinary supporting blocks.
  Verify H uses the support surface at plate-block Y, not Y+1.
- [ ] Place plates ahead/behind/outside the cone, above/below, and at/beyond the
  64-block 3D boundary. Test north/south/east/west facings.
- [ ] Use several plates: the nearest safe 3D candidate wins; equal distances use
  angle, then X/Y/Z. An obstructed nearer plate is skipped.
- [ ] Search a dense loaded build; verify responsiveness. Move, open a screen,
  leave the world, and respawn during a pending search; no old command executes.
- [x] Manual mode only opens prefilled chat. Escape cancels; Enter sends one
  ordinary command (verified locally). A server without permission can still
  reject that command.
- [ ] Test integer mode on full blocks/plates and decimal mode on fractional
  surfaces. Low precision/integer rounding must never embed the player or
  silently choose another block; unsupported rounded positions are rejected.
- [ ] With express permission on singleplayer/private testing, enable direct
  mode AND authorization (plus the exact private hostname for multiplayer).
  One press sends one ordinary command. Repeated presses within cooldown do
  not send; no retries occur after command denial.
- [ ] Disable authorization or remove the private host: direct mode falls back
  to manual chat. Recognized Hypixel domains stay blocked until the separate risk opt-in;
  this setting does not provide approval or a ban-free testing guarantee. Test
  the mechanics locally and seek staff confirmation before Hypixel use.
- [ ] Edit the configuration, restart, and verify persistence and invalid-value
  correction. Set feedback false to verify messages are suppressed.

## Reproduce automated checks

```sh
# After the initial Java 8 / Forge setup:
./gradlew build --max-workers=2
./gradlew -b core-tests.gradle test
```

JUnit results: `build/test-results/TEST-*.xml` (full suite) and
`build/core-tests/test-results/TEST-*.xml` (core suite). HTML reports are under
the corresponding `reports/tests/` directories. Use results from the current
command, and do not treat a skipped or zero-test run as a passing suite.

## caport 1.0.1 checks

The displayed mod name, Controls category, message prefix, JAR, and release title
now use `caport`. The existing configuration filename and keybinding identifiers
are retained to preserve user settings. `/caport direct`, `/caport manual`, and
`/caport status` provide client-local persistent mode controls. Private multiplayer
activation requires the `authorized` argument. Hypixel activation requires the
separate explicit `hypixel-risk` argument and warning; it remains blocked by default.

Automated tests additionally cover persisted mode changes, exact host opt-ins,
missing consent, invalid hosts, default Hypixel blocking, the separate Hypixel
risk flag, and revocation through manual mode. No Hypixel account or live-server
automation test has been performed, and no claim of approval or ban-free use is made.

- Full build: **71 passed, 0 failed, 0 errors, 0 skipped** (18 target/safety,
  22 pressure-plate search, 25 commands/keybinds, 6 persistent configuration).
- [x] Forge client started; caport resources and `[caport]` messages verified.
  `/caport status`, `/caport direct`, and `/caport manual` worked in singleplayer.
- [x] After `/caport direct`, G sent exactly one command to `(0.5,6,5.5)` and H
  sent exactly one command to `(0.5,4,8.5)`, with no chat screen or Enter press.
  The integrated server confirmed both teleports. `/caport manual` saved manual
  mode and H opened prefilled chat again; Escape cancelled it.
- [x] Mode persistence, default Hypixel blocking, separate risk opt-in, exact
  allowlisting, missing consent, and manual revocation passed automated checks.
- [ ] Restart a normal installed client to check mode persistence interactively.
- [ ] Test on an expressly permitted private multiplayer server. No live Hypixel
  test was performed; check current rules and seek staff confirmation first.

## caport 1.0.2 checks

Validated on 2026-10-10 with the same Java 8 / Forge toolchain:

- Full build: **74 passed, 0 failed, 0 errors, 0 skipped** (18 target/safety,
  22 pressure-plate search, 26 commands/keybinds, 8 persistent configuration).
- In the local Forge client, the first G action opened `/tp 0.5 6 5.5` in
  manual chat and showed the singleplayer `/caport direct` tip. Escape cancelled
  it. A second G action prepared the same command without repeating the tip.
  Neither preparation sent a teleport command.
- The generated configuration saved `manualModeHintShown=true` and retained
  `MANUAL_CONFIRMATION`. Automated reload checks verified that the hint state
  survives restarts and mode changes, and adding the setting to an older config
  preserves its direct mode, host opt-ins, custom command, and target range.
- Context tests verified the suggested singleplayer, private-server, and Hypixel
  commands, including hostname normalization and a Hypixel-looking unrelated host.
- Minecraft's Controls code saves key changes in `options.txt`; caport keeps its
  existing keybinding identifiers. No live Hypixel testing was performed.

## caport 1.1.0 checks

Validated on 2026-10-13:

- Forge 1.8.9: **86 tests passed**, no failures, errors, or skips (78 shared core
  tests and 8 Forge configuration tests).
- Fabric 26.3: **80 tests passed**, no failures, errors, or skips (the same 78 core
  tests and 2 Fabric configuration tests), using Java 25, Fabric Loader 0.19.5,
  Fabric API 0.162.0+26.3, Fabric Loom 1.18.4, and Gradle 9.7.1.
- Cache tests verify nearest/cone/tie parity, budgeted warming, newly added plates,
  removals, changed clearance, unload/reload, world reset, and negative world Y.
  A warm query on the representative three-plate fixture examines at most two
  eligible plate candidates instead of rescanning all block positions.
- Surface tests cover closed trapdoors at both heights, all four open orientations,
  fences, walls, panes, obstructed narrow surfaces, and modern world height limits.
- Real Forge singleplayer direct-mode checks confirmed G teleports to a closed
  bottom trapdoor at `(0.5,5.1875,5.5)`, an open trapdoor's upper edge at
  `(0.5,6,5.90625)`, a fence and cobblestone wall at `(0.5,6.5,5.5)`, and a glass
  pane at `(0.5,6,5.5)`. The integrated server confirmed one command per action.
- H found a newly placed nearer plate at `(0.5,4,3.5)`, then found the existing
  farther plate at `(0.5,4,8.5)` after the nearer one was removed. Manual mode was
  restored before the test client was closed.
- Fabric startup is gated in CI by actual caport initialization and reaching the
  title screen on a software-rendered Xorg/EGL display. First-launch onboarding
  is handled only under the opt-in smoke-test flag. No Fabric gameplay or live
  Hypixel multiplayer test is claimed by this startup check.

Installation prerequisites and platform-specific JAR names are in the README;
build/toolchain details are in `docs/BUILDING.md`. Server-side permission or
coordinate rejection remains outside the client's control.

## caport 1.2.0 checks

Validated on 2026-10-21:

- Forge 1.8.9: **110 tests passed**, no failures, errors, or skips (102 shared
  core tests and 8 Forge configuration tests), locally and in GitHub Actions.
- Fabric 26.3: **104 tests passed**, no failures, errors, or skips (the same
  core tests and 2 Fabric configuration tests) in GitHub Actions. The Fabric
  development client initialized caport 1.2.0, reached the title screen, and
  shut down cleanly. The startup checker now reads the current build version.
- New regression tests cover exact lily-pad heights after command formatting,
  negative world heights, grass/flower ground selection, all four attached open
  trapdoor orientations with vanilla float player dimensions, closed attached
  trapdoors, ladder/vine destinations without a floor, climbable removal and
  blocked headroom, first-hit embedded wall targeting, stale/unloaded wall
  destinations, unchanged pressure-plate support rules, and delayed/once-only
  world-join notifications.
- A local Forge client/world verified the real native block geometry through
  targeting, command-coordinate formatting, and final revalidation: lily pad
  over water at Y=100.015625; flowers/grass mapping to their ground; attached
  ladder and vine positions; all four open attached trapdoors and closed
  trapdoors at Y=100.1875; the aimed middle block of a solid 3x3 wall; a boat
  occupying a standing destination; and a stone pressure plate. All passed.
  These were client-side fixture/adapter checks, not server acceptance tests
  of embedded/climbable teleports. The temporary harness was kept outside the
  source tree and is not included in release JARs.
- The Forge chat log confirmed the new `[caport] Mod successfully loaded...`
  message on joining the local world. Shared lifecycle tests cover world
  changes, reconnects, and waiting for a player before announcing.
- H/Z are the new block/plate defaults. Existing saved bindings, execution
  settings, single-command delivery, and cooldown behavior remain intact.
- No Fabric gameplay or live Hypixel testing is claimed. Server command
  permissions, destination rejection, and post-teleport physics remain outside
  these checks. Embedded wall destinations intentionally allow collision;
  pressure-plate destinations continue to require support and clearance.

## caport 1.2.1 checks

Validated on 2026-10-21:

- Local Forge 1.8.9 build: **126 tests passed**, no failures, errors, or skips
  (118 shared core tests and 8 Forge configuration tests).
- Local Fabric 26.3 build: **120 tests passed**, no failures, errors, or skips
  (the same core tests and 2 Fabric configuration tests), using Java 25.
- Regression tests cover ladder standing edges with both 1/8- and 3/16-block
  thicknesses in all four orientations against a wall, negative coordinates,
  changed/missing support, blocked headroom, both door halves selecting the same
  top, missing/changed upper door halves, rail/torch support selection, and
  unsupported, obstructed, removed, or rounded cobweb destinations. Existing
  vine, pressure-plate, command delivery, and cooldown tests still pass.
- In a real local Forge client/world, targeting, formatting, and revalidation
  passed for all four attached ladder orientations, both door halves in all
  four facing directions with the door open and closed, regular/powered/
  detector/activator rails, normal/redstone torches, an unsupported cobweb, and
  a vine against a supporting wall.
- A single normal `/tp` command delivered through caport placed the player at
  the ladder's standing edge at `(-1847.5,101,1320.6999)`. The integrated server
  confirmed the teleport and the player remained at that position for 30 ticks.
  The temporary native-test harness stayed outside the repository's source and
  build output directories and is not packaged in release JARs.
- Rail/torch targeting uses the supporting block; cobweb targeting uses the
  aimed web's space with normal vanilla physics. Vines still use climbing space.
  Ladder targets require a clear standing edge; they do not fall back to the
  former vine-style destination when blocked.
- No live Hypixel testing or Fabric gameplay test is claimed. Fabric startup
  continues to be checked separately by the release workflow.

## caport 1.2.2 checks

Validated on 2026-10-21:

- Local Forge build: **128 tests passed**, no failures, errors, or skips.
- Local Fabric build: **122 tests passed**, no failures, errors, or skips.
- Added regression coverage for standing signs selecting their ground and wall
  signs without ground continuing to the solid block behind the sign.
- In a real local Forge world, targeting, command-coordinate formatting, and
  revalidation passed for all 16 standing-sign rotations and all four wall-sign
  facings. Standing signs selected their ground; wall signs without ground
  selected the backing block. The temporary harness is not part of the mod.
- This change extends decoration targeting to sign blocks; it adds no command
  sequence or movement behavior. Fabric startup is checked by the release
  workflow. No Fabric gameplay or live Hypixel testing is claimed.

## caport 1.3.0 checks

Validated on 2026-10-25:

- Local Forge build: **148 tests passed**, no failures, errors, or skips (137
  shared core tests and 11 Forge configuration tests).
- Local Fabric build: **142 tests passed**, no failures, errors, or skips (the
  same core tests and 5 Fabric configuration tests).
- New regressions cover four inverted-stair orientations above a slab, combined
  X/Z clearance offsets, genuine insufficient headroom, negative coordinates,
  arbitrary selection-only blocks, sign attachments with ground below, raw
  fallbacks at range/chunk/height boundaries, removed targets, rounded surface
  fallbacks, and preservation of strict pressure-plate search validation.
- Configuration tests verify the four-tick default, a one-time 20-to-4 upgrade,
  preservation of custom cooldowns and mode, and later edits back to 20. Delivery
  tests verify the shared four-tick block/plate cooldown and one-command delivery.
- A real local Forge world verified all four inverted sandstone-stair directions
  above a bottom slab, with an offset standing position when the center did not
  fit. A single normal `/tp` delivered by caport placed the player at
  `(-1847.8001,100.5,1320.5)`, where they remained standing for 30 ticks.
- Native targeting, preparation, and revalidation also passed for raw requests
  inside an obstructed slab, a sign-covered wall with a floor below the sign, and
  a selection-only stone button. A blocked plate remained invalid for Z search.
  The temporary harness stayed outside the source/build output directories and
  is not packaged in release JARs.
- H automatically prefers a usable surface and falls back to raw coordinates;
  no key or target-mode toggle was added. No Fabric gameplay or live Hypixel
  testing is claimed. The release workflow separately checks Fabric startup.
