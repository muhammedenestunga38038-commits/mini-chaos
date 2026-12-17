# Celestial Judgment – Cosmic Dragon model source

This folder contains the editable source exports and previews for the runtime dragon mesh used by Mini Chaos (Forge 1.20.1 / Java 17).

## Files

- `Celestial_Judgment_Reference_Dragon.obj` + `.mtl`: editable static bind-pose mesh and material palette.
- `Celestial_Judgment_Reference_Dragon.glb`: GLB export with separate mesh nodes grouped by runtime animation part/material. It is a static bind pose, not a baked animated clip.
- `DragonRig.json`: runtime pivot reference for the independently transformed parts.
- `build_dragon_model.py`: reproducible Python source that rebuilds the compressed runtime mesh and the editable exports from the baseline mesh.
- `preview.png`, `head_detail.png`, `wingspan.png`, `side_profile.png`, `multiview.png`: current model previews.

## Runtime model

The game loads `assets/mini_chaos/models/entity/celestial_judgment_dragon.mesh.gz` through `DragonMesh.java`. The binary format remains `CJDM v2`; per-group animation-part IDs remain 0–10. The current mesh contains 133 material/animation groups, 252,213 vertices and 84,071 triangles. `DragonMesh.java` accepts up to 512 groups.

Animation part IDs:

- `0`: torso armor and dorsal plates
- `1`, `2`: left and right wings
- `3`: neck mane and throat armor
- `4`: tail
- `5`: lower jaw
- `6`, `7`: front legs
- `8`, `9`: hind legs
- `10`: skull, muzzle, eyes, horns and upper teeth

The runtime uses procedural pivot transforms for these groups. The GLB/OBJ files preserve the grouped static pose; they are intended for further authoring in Blender or Blockbench and do not contain a complete Blender armature or pre-baked animation clips.

## Rebuild

The generator requires Python 3 and NumPy. GLB export additionally uses `trimesh`. Run `python build_dragon_model.py` from a copy of the mod project root after placing the original `celestial_judgment_dragon.mesh.gz` at its normal resource path. It overwrites that resource with the generated model and regenerates the OBJ/MTL/GLB exports.
