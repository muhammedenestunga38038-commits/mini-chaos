# Mini Chaos

Minecraft Forge 1.20.1 mod targeting Java 17. Mod ID: `mini_chaos`.

## Chaos Orb controls

- Right-click the Chaos Orb to open the custom cosmic ability menu.
- The active menu contains **I AM ATOMIC** and two empty future slots. The older attack managers remain in the source but are not selectable from this menu.
- Choose a card to arm the power, close the menu, then left-click in the world to cast it.
- Ability cooldowns are server-authoritative custom timers shown inside the menu only. The Orb does not use Minecraft's item cooldown overlay, so right-click can reopen the menu at any time.

## Meteor Rain

Meteor Rain launches three staggered, individually animated 3D meteors. Each meteor has a custom falling sound, volumetric crystal core, multi-strand energy tail, and a separate radial impact effect. Meteors take 64 ticks (3.2 seconds) to fall, accelerate as they descend, and always resolve their target Y from the terrain heightmap rather than from the pitch/sky-ray coordinate. When the player aims nearly vertically upward, the strike fan projects forward along the player's yaw instead of collapsing to the player's position. Damage and terrain changes are calculated only by the server.

## Celestial Judgment

Celestial Judgment is server-authoritative. The client renders the portal, multipart 3D dragon mesh, camera sequence, beam, staged impact and shockwave. The dragon mesh is a reference-inspired black/violet flying wyrm with broad bat wings, a curved neck, horned skull, glowing eyes, layered armor, four clawed limbs and a long spined tail. The in-game mesh contains 133 material/animation groups, 252,213 vertices and 84,071 triangles; it is decoded once and cached. Wings, neck, head, jaw, tail and all four legs have separate animation pivots. Remote cinematic dragons use reduced static-detail LOD. During the caster's own cinematic view, first-person hand passes are cancelled and the third-person fallback hides both arms/sleeves and held items only for the render pass; exact hand stacks and model visibility are restored after rendering or by a client-tick failsafe. Other players still see the caster normally.

The Ultimate uses a 5-second awakening, 3D dragon arrival, cosmic charge, a 36-block beam, a three-beat impact scene and a final departure. The impact scene lasts 62 ticks to give its visual waves time to expand. Its cooldown is 45 seconds and is managed outside Minecraft's item-cooldown overlay. The beam visibly descends from the dragon's muzzle to the server-resolved ground impact point; the exact ground height is synchronized to clients so sloped terrain does not make the blast float.

### Damage and terrain model

Damage is collected server-side across four beats and committed with one `hurt()` call per target after the shockwave: 150 beam + 100 first impact + 150 major blast + 100 shockwave, capped at 500 HP per target. Targets that only intersect some stages receive only those stage budgets. The caster and allied entities are excluded. The major blast now performs a real, bounded server-side terrain crater (up to 300 block changes, up to four layers deep) and leaves the mod's Chaos-Scorched Stone around the rim/floor. It obeys `/gamerule mobGriefing`; block entities, portal/command blocks, bedrock, obsidian and high-hardness blocks are protected. Block drops are suppressed for this large scripted blast to avoid item-entity lag. All tuning constants are grouped near the top of `UltimateManager.java`.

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


## Dragon model source

The editable OBJ/MTL and GLB exports, rig-pivot reference, build source and multi-angle previews are included in `model_source/`. The runtime uses the optimized `celestial_judgment_dragon.mesh.gz` asset and its articulated groups in `DragonMesh.java`. The exported GLB/OBJ are static bind-pose sources; runtime movement is applied by the Java pivot renderer.


## New ability: Eclipse Howl

Eclipse Howl is a separate dragon attack selected from the Chaos Orb menu. It is not a beam: the dragon gathers a void breath, then releases three forward-travelling pressure fronts. The final front creates rising reality fissures and launches hostile entities away. Server damage is accumulated and applied once per target, capped at 160 HP. The ability has its own 60-second cooldown and original OGG sound cues.


## Eclipse Howl

Eclipse Howl is the second dragon attack and is deliberately distinct from Celestial Judgment's beam.
It uses an inhale/roar sequence followed by three travelling ground-pressure fronts and a final reality rupture.
Each front damages a target at most once; damage is accumulated server-side and applied once after the final front.
Maximum damage is 160 HP (35 + 45 + 80), with a 60-second cooldown. The attack uses its own five original sound events.

## Chaos Orb 3D Renderer

The Chaos Orb uses a Forge `BlockEntityWithoutLevelRenderer` (BEWLR) instead of a flat/generated item sprite. Its baked item model intentionally uses `minecraft:builtin/entity`; this is required so `BakedModel#isCustomRenderer()` routes GUI, hand, fixed and dropped-item rendering through `ChaosOrbRenderer`.

The renderer draws a UV sphere with the animated-looking obsidian/amethyst crystal surface, a layered luminous core, two rotating volumetric energy rings, crawling surface filaments, shell shards and orbiting crystal fragments. Geometry is generated at render time and uses two lightweight detail levels (GUI/fixed versus hand/ground). The display transforms remain in `assets/mini_chaos/models/item/chaos_orb.json`.


## Cinematic presentation update
See `CINEMATIC_PRESENTATION_UPDATE.md` for the camera and scene review. This update preserves ability mechanics and focuses on camera interpolation and subtle per-shot camera-rail motion.


## I AM ATOMIC

I AM ATOMIC is the only active card in the current ability matrix. Select it, close the menu, and left-click while holding the Chaos Orb. The current sequence lasts 44 seconds: an 18-second charge, a 16-second expanding release, and a 10-second afterglow. Its presentation uses an overhead halo, layered floor seal, rotating vertical ritual rings, rising energy ribbons, a 112-block-tall white-violet energy column, branching ground fractures, expanding 3D shock fronts, and a wider aftermath ring. The camera, gestures, player pose and visual timeline use the same phase lengths.

Gameplay tuning: 100 HP base damage with a 48-block entity radius and a 90-second cooldown. The server-authoritative blast excludes the caster and allies and applies radial knockback. It carves a forward-biased, shallow crater approximately 70 blocks across by processing up to 80,000 candidate positions in batches of 650 per server tick. Actual removed blocks depend on terrain, loaded chunks, air spaces and protected blocks. Block entities, unbreakable blocks and very hard blocks are preserved. To enable terrain destruction, `/gamerule mobGriefing` must be `true`. Drops are suppressed for this large scripted crater to prevent tens of thousands of item entities from slowing the world.
