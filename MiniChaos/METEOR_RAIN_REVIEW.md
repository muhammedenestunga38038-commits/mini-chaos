# Meteor Rain — 9/10 Quality Pass

## Aim behavior

- Meteor Rain now requires an actual server-side crosshair hit: either a collidable block or a living entity.
- A sky/air miss no longer invents a forward ground target; the ability cancels with a localized instruction.
- The closest valid entity hit is compared with the block hit so an entity in front of a wall wins.
- Target coordinates are captured once at activation and replicated. Rotating the camera afterwards cannot retarget the attack.
- The centre meteor strikes the locked point. The two flanking impacts remain compact and are calculated from the captured horizontal right vector.
- Ground targets use each impact column's local surface height. Elevated block/entity hits preserve the selected height, avoiding an unrelated fall to the terrain below.
- Unloaded target columns are rejected rather than causing a fallback impact elsewhere.

## Flight and telegraph

- Descent lasts 76 ticks (3.8 seconds), with 20 ticks between launches.
- Launch points are higher and slightly behind the fixed targets.
- Client flight uses a curved entry with an accelerating final descent, but its endpoint remains exactly the server-locked target.
- A pulsing target reticle, runic rings and vertical beacons show the three impact points before arrival.
- Nearby meteors render with full detail; distant meteors use a reduced mesh/segment LOD.

## Meteor visual quality

- Replaced the smooth-orb-only outer silhouette with a deterministic, faceted irregular asteroid shell.
- Added a pointed forward-facing obsidian prow, molten violet core, white-hot centre, layered crust plates, branching fissures, crystal splinters and braided ion trails.
- Impact now has a short flash, four expanding energy rings, outward-running radial fractures, ballistic rock fragments and short vertical energy plumes.
- Impact visual lifetime extended to 54 ticks.

## Gameplay

- Impact radius: 7.0 blocks.
- Base damage: 60 HP with distance falloff.
- Knockback, slow and glow effects remain server-side.
- Terrain changes remain server-authoritative, bounded, protected-block aware and controlled by mobGriefing.
- Targeting/damage/terrain changes are calculated on the server; the client only renders replicated coordinates.

## Audio

- Added a dedicated target-lock cue.
- Reworked the fall sound to a 4.1-second layered descent matching the projectile flight.
- Reworked the impact sound with a sharp transient, low-frequency boom, debris crackle and reverberant tail.
- Sounds are original generated audio assets, 44.1 kHz stereo OGG.

## Verification

- Java syntax parsed with `-source 17`: 29 files, 0 parse errors.
- All JSON resources parsed.
- All 21 sound events resolve to an OGG file.
- Meteor event, sound registry and localized aim messages checked.
- Full ForgeGradle compilation and in-game/FPS testing remain unverified because Gradle/Forge dependencies are not available in this workspace.

Source-level design target: approximately 9/10. This is not a measured in-game quality rating; visual readability, target selection feel, multiplayer timing and mid-range-device FPS still need a Minecraft test.
