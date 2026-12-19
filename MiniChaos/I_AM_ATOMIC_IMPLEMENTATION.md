# I AM ATOMIC — current implementation

## Cinematic sequence
- Total duration is deliberately **44 seconds**: 18 seconds of charge (360 ticks), 16 seconds of expanding release (320 ticks), and 10 seconds of afterglow (200 ticks). This long anime-style build-up is intentional and has not been shortened.
- The camera moves through an establishing shot, a three-quarter orbit, a wide release shot and an aftermath settle.
- Both arms, head, torso and legs receive staged poses. Original model-part transforms are restored after each local render pass.
- The held Chaos Orb is rendered as the custom dark-violet sword during the server-synchronized Atomic timeline, then returns to its orb model at the end.

## Gameplay
- Server-authoritative radial hit pass with a 48-block radius, a 100 HP base damage value and distance falloff. The caster and allied entities are excluded.
- The crater is a shallow, forward-biased ellipsoid with up to 80,000 candidate positions. Its immutable offset list is computed asynchronously during the long charge, avoiding the first-use sort on the activation / detonation tick. Up to 650 candidates are checked per server tick; only loaded chunks are considered.
- Eligible blocks are replaced with air without loot or item drops. Block entities, unbreakable blocks, very hard blocks, unloaded chunks and out-of-height positions are protected.
- The server config can disable terrain destruction or adjust base damage. Terrain destruction is enabled by default to preserve the requested effect.
- Cooldown is 90 seconds and is saved in player persistent data. The cooldown begins when the cast successfully starts; the 44-second cinematic remains unchanged.

## Audio and verification
- Uses five original synthesized sound effects. They are not copies of anime recordings.
- The Forge 1.20.1 / Java 17 source and resources have been statically reviewed. A real ForgeGradle build and in-game camera, sound, damage and performance test are still required.
