# Mini Chaos

Minecraft Forge 1.20.1 mod targeting Java 17. Mod ID: `mini_chaos`.

## Chaos Orb ability menu

Right-click the Chaos Orb to open the custom cosmic ability menu. Select a power, then left-click in the world to activate it. The five classic Orb powers remain selectable alongside Meteor Rain and Celestial Judgment.

## Celestial Judgment

Celestial Judgment is server-authoritative. The client renders the portal, multipart 3D dragon mesh, camera sequence, beam, staged impact and shockwave. The 3D mesh is decoded once and cached; remote cinematic dragons use reduced static-detail LOD while keeping animated wings, head, tail and jaw.

The Ultimate uses a 5-second awakening, 3D dragon arrival, cosmic charge, a 36-block beam, a three-beat impact scene and a final departure. The impact scene lasts 62 ticks to give its visual waves time to expand.

### Damage model

Damage is collected server-side across four beats and committed with one `hurt()` call per target after the shockwave: 150 beam + 100 first impact + 150 major blast + 100 shockwave, capped at 500 HP per target. Targets that only intersect some stages receive only those stage budgets. The caster and allied entities are excluded. The attack does not create a vanilla world explosion and does not destroy blocks. All tuning constants are grouped near the top of `UltimateManager.java`.

## Build

Use Java 17 and Gradle with the Forge 1.20.1-47.2.0 dependency declared in `build.gradle`. The repository does not include a Gradle wrapper; build with an installed Gradle 8.x environment.
