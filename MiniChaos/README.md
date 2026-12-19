# Mini Chaos — Forge 1.20.1

**Target:** Minecraft Java 1.20.1 · Forge 47.2.0 · Java 17  
**Mod ID:** `mini_chaos`

Mini Chaos is built around the Chaos Orb and three selectable cinematic abilities:

1. **COSMIC ATOMIC** — 25-second cinematic sequence, custom camera and player choreography, a large area release, original sound set, and optional no-drop terrain removal.
2. **Hollow Purple** — 35-second convergence / singularity / projection / afterimage sequence, layered 3D beam, delayed impact, custom camera, original sound set, and optional no-drop terrain removal.
3. **Gate of Babylon** — eight animated golden portals, four volleys of eight stylized projectile visuals, server-authoritative hit checks, and original sound set.

The mod also includes a placeable **Muichiro Plush** decoration with a custom multi-part model and animated face texture.

## Controls

- Hold the Chaos Orb and right-click to open the ability matrix.
- Select one of the three abilities.
- Left-click to activate the selected ability.
- Only one ability may run per player at a time.

## Cooldowns

- Cosmic Atomic: 90 seconds.
- Hollow Purple: 60 seconds.
- Gate of Babylon: 120 seconds.

Cooldown timestamps are saved in player persistent data, survive reconnects and death cloning, and use the server overworld clock so dimension changes do not reset them.

## Server configuration

A server config file exposes damage values and terrain-destruction toggles. A client config file exposes `ultimate_vfx_quality` (0=low, 1=balanced, 2=high); it adjusts render distance and geometry density without changing gameplay damage.

## Build

Use Java 17 and Gradle 8.8 with ForgeGradle 6. This source archive does not include a Gradle wrapper. The included GitHub Actions workflow installs Gradle 8.8 and runs `gradle build --no-daemon` at the repository root; locally, run the same command with Gradle 8.8 installed.

## Scope

This release intentionally contains only Cosmic Atomic, Hollow Purple, and Gate of Babylon as selectable powers. Other retired powers and their unused code/assets are not part of the project.
