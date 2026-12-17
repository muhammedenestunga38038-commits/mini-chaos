# Celestial Judgment implementation notes

- The Awakening, Arrival, Cosmic Charge, Beam, Impact, and Final stages remain server-timed.
- The player is frozen at the activation position and facing; the client-only virtual camera provides cinematic shots.
- The dragon is a cached multipart 3D mesh. Wings, head, tail, and jaw are independently transformed; the body has a subtle breathing motion.
- Distant/remote dragons omit alternating small static armor groups while retaining the main silhouette and animated parts.
- The beam and impact use custom position/color geometry; no vanilla world explosion is created.
- Damage is accumulated by target UUID and applied once after the last shockwave. Maximum possible accumulated damage is 500 HP.
- Self-damage and damage to allied entities are excluded.
- The 62-tick impact duration is mirrored in the client HUD and camera easing.

The source package can be checked for JSON, mesh, sound and source integrity independently. A full ForgeGradle build and in-game multiplayer/performance test still need to be run in a Java 17 Forge development environment.


## Grounded beam and physical impact update

- Meteor fall time is synchronized at 64 ticks (3.2 seconds), with 18-tick stagger between impacts.
- Sky aiming uses the player's horizontal facing vector and a forward ground projection; each target column resolves its Y from `MOTION_BLOCKING_NO_LEAVES` and a solid-surface fallback scan.
- The Celestial Judgment beam now slopes from the dragon's muzzle to a server-resolved ground impact coordinate. The exact impact Y is sent in the visual packet so the client beam, crater and shockwave align on uneven terrain.
- The major Ultimate blast breaks a bounded number of ordinary blocks and leaves Chaos-Scorched Stone; it respects `mobGriefing`, protects block entities and technical/high-resistance blocks, and suppresses block drops to prevent item-entity lag.

## Eclipse Howl — secondary dragon attack

- Ability matrix now has three active cards: Meteor Rain, Celestial Judgment and Eclipse Howl.
- Eclipse Howl uses server stages 6–9: void inhale, first pressure front, second pressure front and final reality rupture.
- Three directional wave corridors accumulate 35 + 45 + 80 damage (160 maximum per target), then apply one server-side hit and strong knockback. Allied entities and the caster are excluded.
- The roar has separate original inhale/first/second/final OGG cues.
- Client VFX use forward-facing ground arcs and short vertical reality fissures; camera rails and HUD phase markers are local to each viewer.
- Cooldown: 60 seconds. The attack is mutually exclusive with Meteor Rain and Celestial Judgment while active.
