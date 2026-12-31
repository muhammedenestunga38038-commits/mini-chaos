# Mini Chaos — Forge 1.20.1

**Target:** Minecraft Java 1.20.1 · Forge 47.2.0 · Java 17  
**Mod ID:** `mini_chaos`

Mini Chaos is built around the Chaos Orb and three selectable ultimate slots:

1. **COSMIC ATOMIC** — a 25-second cinematic sequence, custom camera and player choreography, large-area release, original sound set, and optional no-drop terrain removal.
2. **Hollow Purple** — a 35-second convergence / singularity / projection / afterimage sequence, layered 3D beam, delayed impact, custom camera, original sound set, and optional no-drop terrain removal.
3. **Unlimited Blade Works — Reality Marble** — a 30-second environment transformation with a crimson-orange sky dome, layered horizon, 42 individually shaped 3D sword monuments with blade facets, guards, grips and pommels, giant volumetric rotating gears, a terrain-conforming translucent dark-red battlefield surface with plate seams and glowing fissures, a ground sigil, four proximity-responsive resonance spires, an eased local camera rail, and four original sound cues. Approaching each spire once triggers a quiet resonance chime. It is a non-damaging visual/exploration field; it does not spawn projectiles, target entities, change blocks, or apply damage.

The mod also includes the placeable **Muichiro Plush** decoration with a custom multi-part model and animated face texture.

## Controls

- Hold the Chaos Orb and right-click to open the ability matrix.
- Select one of the three ultimate slots.
- Left-click to activate the selected ability.
- Only one ultimate may run per player at a time.
- During Reality Marble, player movement and rotation remain under the player's control.

## Cooldowns

- Cosmic Atomic: 90 seconds.
- Hollow Purple: 60 seconds.
- Unlimited Blade Works: 120 seconds.

Cooldown timestamps are saved in player persistent data, survive reconnects and death cloning, and use the server overworld clock so dimension changes do not reset them.

## Server configuration

The server config exposes Cosmic Atomic and Hollow Purple damage values and terrain-destruction toggles. Reality Marble has no damage value and cannot inherit the retired Gate of Babylon damage setting.

## Build

Use Java 17 and Gradle 8.8 with ForgeGradle 6. This source archive does not include a Gradle wrapper or a GitHub Actions workflow. Locally, run `gradle build --no-daemon` with Gradle 8.8 installed; for CI, add a workflow that installs Java 17 and Gradle 8.8 before running the same command.

## Scope and current-source note

The previous Gate of Babylon selector entry, server manager, hit logic, portal/projectile renderer, camera, packets, config value, translations, and sound assets have been removed. Its former third selector slot is now Unlimited Blade Works. The selector in this source archive contains **three ultimate slots**; the archive does not contain ten registered selectable abilities, so no empty placeholder slots were added. The other two ultimate systems, Chaos Orb registrations, plush block, and recipes were left in place.

Reality Marble is rendered as a synchronized client-side scene around the activation point inside the current Minecraft dimension; it is not a separate registered dimension. Its dark-red battlefield surface visually conforms to sampled loaded terrain heightmaps, but does not replace or edit world blocks. GPU rendering and multiplayer appearance still require in-game validation.
