# I AM ATOMIC — implementation notes

## Added
- Right-click Chaos Orb menu now exposes I AM ATOMIC as the sole selectable ability; the other two cards remain empty future slots.
- Selection and activation remain separate: select the card, close the GUI, then left-click to request activation.
- Server validates main-hand Chaos Orb, selection, cooldown and conflicting active scenes.
- 5-second charge, detonation and 2.4-second fade timeline.
- Server-authoritative 24 HP base radial hit (13-block radius) with distance falloff, one hit per target and outward knockback.
- Owner and allied entities are excluded; terrain is not changed.
- Local cinematic camera, third-person full-body presentation, reversible player pose, 3D expanding geometry, HUD, camera shake/FOV, and five original generated OGG cues.
- Camera and pose state are restored when the effect ends, player dies, disconnects or leaves the world.

## Suggested initial tuning
- Cooldown: 90 seconds.
- Base damage: 24 HP.
- Radius: 13 blocks.
These are isolated in `AbilitySelectionManager` and `AtomicManager` for later balance tests.

## Not yet verified
A full ForgeGradle compile and in-game test are still required. In particular, inspect the RenderPlayerEvent pose timing on Forge 47.2.0 and verify the third-person marker camera against the actual client renderer.
