# I AM ATOMIC — implementation notes

## Cinematic structure
- Charge: 100 ticks (5 seconds), with a restrained three-quarter camera orbit and a reversible full-body pose.
- Release: 46 ticks, with a brief white-violet core flash, expanding 3D shock front, ground ring, vertical energy rays, and spherical ritual rings.
- Afterglow: 56 ticks, with fading broken orbit geometry and a smooth camera settle.
- The look is an original anime-inspired arcane ascension: overhead halo, floor seal, vertical ritual arrays, three rising energy ribbons, and a dramatic release. It does not reproduce exact frames, dialogue, or audio from the referenced series.

## Character and camera
- Both arms, head, torso, and legs receive a staged temporary pose. The original model-part angles are captured and restored in the renderer Post event.
- The camera transitions from a medium three-quarter hero shot to a wide detonation shot, then settles toward the player before restoring the previous camera entity and camera mode.
- The Chaos Orb is hidden only during the local caster's render pass; arm and sleeve models remain visible.
- Camera, pose, and local VFX state clear on effect end, death, world change, or disconnect.

## Gameplay
- Server-authoritative 24 HP base radial damage with 13-block radius and distance falloff.
- Caster and allied entities are excluded. One damage application per target. No terrain alteration.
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
