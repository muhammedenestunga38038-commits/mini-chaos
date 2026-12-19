# Hollow Purple — current implementation

## Cinematic sequence
- Total duration: **35 seconds / 700 ticks**. Convergence lasts 14 seconds, Singularity 7 seconds, Projection 7 seconds and Afterimage 7 seconds.
- The caster is held at the activation position and facing during the sequence. Local camera movement, FOV changes and player pose are restored when the effect ends or is interrupted.
- The projection uses a layered 3D beam with a moving compression ring, braided energy filaments and an endpoint corona. The beam grows to 48 blocks; the camera rail now reaches and frames that endpoint on the same delayed-impact beat.
- Impact is delayed 52 ticks after projection starts so the beam has time to reach its full visual length. A 3D shock-ring bloom follows.

## Gameplay
- One server-authoritative hit pass is applied at the impact beat. Eligible hostile living entities in a 48-block forward corridor receive up to 80 HP before edge falloff; caster, allies and spectators are excluded.
- Up to 12,000 candidate terrain positions are checked in batches of 128 per server tick. Eligible blocks are replaced with air without drops. Block entities, unbreakable / very hard blocks, unloaded chunks and out-of-height positions are protected.
- Server config can disable terrain destruction or adjust base damage. Terrain destruction is enabled by default.
- Cooldown: 60 seconds, saved in player persistent data and measured against the server overworld clock.

## Audio and multiplayer
- Uses seven dedicated original synthesized sound effects, with separate charge, pulses, peak, fire, impact, shockwave and fade roles.
- Server owns ability state, damage and terrain changes. Tracking clients receive synchronized visual timelines. The cinematic camera is local to the caster; observers keep their ordinary camera.
- The effects use custom geometry rather than vanilla particles for the main core, beam and impact.

## Verification boundary
Resource and source checks do not replace a Forge 1.20.1 / Java 17 build or an in-game multiplayer / FPS test. Those remain required before calling the ability runtime-verified.
