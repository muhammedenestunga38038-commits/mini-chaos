# Mini Chaos — Cinematic Presentation Review

## Scope
Presentation-only changes. No new ability was added. Ability names, IDs, damage, cooldowns, targeting, server-side stages, block interaction, and multiplayer authority were left unchanged.

## Reviewed components
- `client/CinematicCamera.java`: local virtual camera, shot composition, FOV easing, shake, and camera restoration.
- `client/CinematicRenderer.java`: existing procedural 3D dragon, gate, beam, impact, and Eclipse pressure-wave geometry.
- `client/DragonMesh.java`: existing cached multipart dragon mesh with independent wing, neck, head/jaw, tail, and limb animation.
- `client/CinematicHud.java`: existing phase label and progress timeline.
- `client/CinematicItemVisibility.java`: first-person hand suppression and third-person held-item suppression while retaining the player model's arms.
- `ultimate/UltimateManager.java` and `ultimate/EclipseHowlManager.java`: existing server-authoritative phase and sound timing reviewed; not changed.

## Changes
- Camera follow and FOV easing now use elapsed real time, reducing dependence on the client tick cadence.
- Each existing phase has restrained camera-rail movement (small dolly/crane/orbit offsets) so shots do not feel completely static.
- Existing close, medium, and wide shot positions remain; the camera interpolates between them rather than snapping.
- Camera restoration still resets the previous camera entity/type and FOV multiplier when the scene ends or the client leaves the world.

## Preserved
- Celestial Judgment and Eclipse Howl stage order and durations.
- Existing damage, cooldown, targeting, and terrain behavior.
- Existing dragon mesh, geometry, resources, sounds, and multiplayer packets.
- Existing hand/item visibility behavior: the held item is hidden locally during the cinematic while the player model and both arms remain renderable.

## Validation
- Source-level review completed for the files listed above.
- ZIP integrity check completed.
- Full ForgeGradle compilation and in-game camera testing were not available in this environment. Do not treat this package as a confirmed successful game build until GitHub Actions or a local ForgeGradle build passes.
