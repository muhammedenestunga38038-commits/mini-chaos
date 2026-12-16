# Mini Chaos

Minecraft Java 1.20.1 / Forge 47.2.0 / Java 17.

## Existing Chaos Orb
The original item registry, creative tab and five right-click abilities remain in place.
The orb retains its three-second normal-use cooldown and the existing harmless visual abilities.

## Added: Chaos Breaker
- Press **R** while holding the Chaos Orb in the main hand.
- 5-second server-validated charge; switching away from the orb cancels the charge.
- 45-second cooldown.
- Cosmic manifestation, 8-block gravity pull, collapse, 12-damage explosion, and aftermath phases.
- The owner is excluded from pull and explosion damage.
- Phase state is broadcast to clients; a lightweight client-side geometric renderer draws animated
  orbital rings and a wireframe energy sphere. A small HUD phase label is shown for the caster.
- The orb crafting recipe uses ender pearls, amethyst shards and a diamond.

## Build
Use JDK 17 and Gradle 8.8:
`gradle build --no-daemon`

GitHub Actions workflow: `.github/workflows/build.yml`.
Artifact: `mini_chaos-1.0.jar`.

## Verification status
The project source and CI workflow are provided. A ForgeGradle build and in-game client/server
test have not been run in this environment. The renderer and networking therefore require CI
compilation and a Minecraft test session before being treated as verified.
