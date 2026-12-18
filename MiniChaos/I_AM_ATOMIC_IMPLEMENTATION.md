# I AM ATOMIC — implementation notes

## Cinematic structure
- Charge: 360 ticks (18 seconds), with a longer three-quarter camera orbit, repeated hand gestures, and a reversible full-body pose.
- Release: 320 ticks (16 seconds), with a white-violet core flash, a sustained 112-block-tall layered energy column, expanding 3D shock fronts, ground fractures, and turbulent plasma shells.
- Afterglow: 200 ticks (10 seconds), with a wide lingering ground ring, fading orbit geometry, and a smooth camera settle.
- The look is an original anime-inspired arcane ascension: overhead halo, floor seal, vertical ritual arrays, three rising energy ribbons, and a dramatic release. It does not reproduce exact frames, dialogue, or audio from the referenced series.

## Character and camera
- Both arms, head, torso, and legs receive a staged temporary pose. The original model-part angles are captured and restored in the renderer Post event.
- The camera transitions from a medium three-quarter hero shot to a wide detonation shot, then settles toward the player before restoring the previous camera entity and camera mode.
- The Chaos Orb is hidden only during the local caster's render pass; arm and sleeve models remain visible.
- Camera, pose, and local VFX state clear on effect end, death, world change, or disconnect.

## Gameplay
- Server-authoritative 100 HP base radial damage with a 48-block radius, distance falloff, and stronger radial/upward knockback.
- Caster and allied entities are excluded. One damage application per target.
- The blast makes a forward-biased shallow crater approximately 70 blocks across, processing up to 80,000 candidate positions in batches of 650 per server tick. Block entities and blocks with negative or extreme hardness are skipped; drops are suppressed to avoid item-entity lag. Terrain destruction respects `/gamerule mobGriefing`.
- Cooldown: 90 seconds. Other existing ability managers and their values were not changed.

## Technical checks
- Renderer and camera sources were compiled against lightweight API-shaped stubs to check Java syntax and local method usage.
- 11 resource JSON files parsed successfully; all five Atomic sound event paths resolve to OGG files.
- Full ForgeGradle build and in-game timing/performance tests remain outstanding; this source package is not a verified JAR.

## Cinematic quality pass (2026-12-18)
- Reworked the local camera rail into an eased sequence: establishing shot, low three-quarter orbit, late-charge detail framing, detonation crane-back, and a descending aftermath hero shot.
- Reworked the player pose timeline so both arms remain visible and move through gather, open-release, recoil, and recovery poses; head, torso, and legs now have coordinated motion.
- Layered the detonation with an additional outer corona shell and two independently expanding 3D wave rings for more readable depth.
- Existing activation timing, damage, radius, cooldown, ability selection, and server authority were not changed in this pass.
- Validation: edited files have balanced delimiters and no Java syntax diagnostics were emitted by javac before dependency-resolution errors. Full ForgeGradle compilation and in-game rendering remain unverified because this environment has no Gradle executable/wrapper or Forge dependency cache.

## High-fidelity VFX pass (2026-12-18)
- Replaced the simple plasma color treatment with five-octave domain-warped noise, ridged energy detail, spiral filaments, plasma veins, and a derivative-based Fresnel rim response.
- Added a layered, tapered vertical energy column with a white-hot inner spine and seven animated helical filaments during the opening of the release.
- Added branching ground-energy fractures that expand with the shock front; increased plasma shell mesh tessellation and tendril density.
- The renderer continues to use the Forge/Minecraft OpenGL shader pipeline and additive blending. This is a high-detail shader-based game effect, not hardware ray tracing; RTX 4070-class hardware is a performance target, not a switch that enables real RT in Forge 1.20.1.
- Validation: Java delimiters are balanced and `javac` emitted no syntax diagnostics for the renderer before stopping at missing Minecraft/Forge dependencies. GLSL was reviewed but could not be compiled by a shader validator in this environment. A full ForgeGradle build and in-game visual/performance test remain outstanding.

## Extended gameplay and cinematic pass (2026-12-18)
- Extended the full sequence to 19 seconds: 8-second charge, 6-second release and 5-second afterglow.
- Matched the camera, character-pose, shader and VFX timelines to the new stage lengths; the release crane-back and energy column now stay on screen longer.
- Increased the blast to 48 HP base damage in an 18-block entity radius with stronger knockback. Damage is applied once per eligible target on the server.
- Added a bounded, forward-biased terrain crater, capped at 520 block changes per cast. Block entities and blocks with negative or extreme hardness are skipped; `/gamerule mobGriefing false` disables terrain changes.
- Build note: source edits and ZIP integrity are checked, but a full ForgeGradle build and in-game balance/performance test are not available in this environment.


## Extended duration and large-area pass

- Cinematic timeline is now 44 seconds: 18 s charge (360 ticks), 16 s expanding release (320 ticks), and 10 s afterglow (200 ticks). Camera, pose choreography, VFX geometry, and client effect timeout use the same phase durations.
- Expansion radius grows to roughly 52 blocks, with a taller 112-block energy column and a wider aftermath ring.
- Damage area is 48 blocks; base damage is 100 HP with distance falloff.
- Terrain carving uses a distance-sorted, shallow ellipsoid up to 38 blocks from its center (about 70 blocks of effective diameter with the candidate cap), capped at 80,000 candidate blocks. Blocks are removed in batches of 650 per server tick over roughly 6.2 seconds to avoid one massive tick spike.
- Block entities and unbreakable / very hard blocks are preserved. The large-area carve does not spawn dropped item entities to avoid flooding the world with tens of thousands of items. It still respects `mobGriefing`.
- Full ForgeGradle/gameplay verification remains required in the user's GitHub Actions environment.
