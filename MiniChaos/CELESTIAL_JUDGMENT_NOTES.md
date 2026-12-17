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
