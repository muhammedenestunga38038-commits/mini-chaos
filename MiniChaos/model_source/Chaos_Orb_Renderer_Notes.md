# Chaos Orb 3D Renderer Notes

- In-game renderer: `src/main/java/com/example/minichaos/client/ChaosOrbRenderer.java`
- Item hook: `src/main/java/com/example/minichaos/item/ChaosOrbItem.java`
- BEWLR model marker: `src/main/resources/assets/mini_chaos/models/item/chaos_orb.json`
- Main crystal surface: `src/main/resources/assets/mini_chaos/textures/item/chaos_orb_crystal.png`
- White emissive vertex textures: `textures/misc/orb_core_white.png` and `textures/misc/orb_detail_white.png`

The mesh is procedural and dynamically animated. It is not a 2D billboard and does not require an external model-loading mod or shader pack. Two ring meshes rotate on different axes; the shell UV scroll, core pulse, surface filaments, orbital shards and motes animate independently.
