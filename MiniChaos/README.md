# Mini Chaos

Minecraft Forge 1.20.1 mod targeting Java 17. Mod ID: `mini_chaos`.

## Chaos Orb controls

- Right-click the Chaos Orb to open the custom cosmic ability menu.
- The active menu contains only **Meteor Rain** and **Celestial Judgment**.
- Choose a card to arm the power, close the menu, then left-click in the world to cast it.
- Ability cooldowns are server-authoritative custom timers shown inside the menu only. The Orb does not use Minecraft's item cooldown overlay, so right-click can reopen the menu at any time.

## Meteor Rain

Meteor Rain launches three staggered, individually animated 3D meteors. Each meteor has a custom falling sound, volumetric crystal core, multi-strand energy tail, and a separate radial impact effect. Damage is calculated only by the server.

## Celestial Judgment

Celestial Judgment is server-authoritative. The client renders the portal, multipart 3D dragon mesh, camera sequence, beam, staged impact and shockwave. The 3D mesh is decoded once and cached; remote cinematic dragons use reduced static-detail LOD while keeping animated wings, head, tail and jaw. During the cinematic, both player arms/sleeves and the held Orb remain visible; the render handler restores the model's prior visibility after each render pass.

The Ultimate uses a 5-second awakening, 3D dragon arrival, cosmic charge, a 36-block beam, a three-beat impact scene and a final departure. The impact scene lasts 62 ticks to give its visual waves time to expand. Its cooldown is 45 seconds and is managed outside Minecraft's item-cooldown overlay.

### Damage model

Damage is collected server-side across four beats and committed with one `hurt()` call per target after the shockwave: 150 beam + 100 first impact + 150 major blast + 100 shockwave, capped at 500 HP per target. Targets that only intersect some stages receive only those stage budgets. The caster and allied entities are excluded. The attack does not create a vanilla world explosion and does not destroy blocks. All tuning constants are grouped near the top of `UltimateManager.java`.

## Chaos Orb model

The Orb uses a 31-slice volumetric item model, two orbiting crystalline rings, and a 16-frame high-resolution animated violet surface texture.

## Build

Use Java 17 and Gradle with the Forge 1.20.1-47.2.0 dependency declared in `build.gradle`. The repository does not include a Gradle wrapper; build with an installed Gradle 8.x environment.

## Meteor Rain terrain impact

Meteor Rain now aims from the player's server-side look ray. Three meteors travel diagonally from above/behind toward a fan-shaped set of impact points. Each impact deals up to 55 damage in a 6.2-block radius and creates a bounded 4-block crater patch using the **Chaos-Scorched Stone** block. Block entities and unbreakable/protected blocks are skipped. Terrain modification follows the `mobGriefing` gamerule; set `/gamerule mobGriefing false` to disable meteor terrain changes.


### Meteor Rain update

- Target point is determined from the server player's 32-block look ray.
- Three meteor impacts are distributed in a forward fan around that target.
- Meteor VFX now interpolate from a diagonal launch position toward each impact point, with the energy tail oriented opposite the travel vector.
- Each meteor deals up to 55 damage (falloff toward the edge) within a 6.2-block radius and applies stronger knockback.
- Impacts create a bounded crater patch using the new `mini_chaos:chaos_scorched_stone` block.
- Block entities, fluids, unbreakable blocks, and protected portal/bedrock blocks are skipped. Terrain damage is controlled by `/gamerule mobGriefing`; setting it to `false` disables crater changes.
