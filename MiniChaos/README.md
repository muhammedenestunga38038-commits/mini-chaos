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
