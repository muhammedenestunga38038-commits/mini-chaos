# Muyi Plush — enlarged seated chibi renderer

- The placeable plush uses a dedicated BlockEntityRenderer with separate body, folded legs, torso, arms, large head, long hair locks, turquoise tips, face, flower clips, and uniform details.
- World render scale is increased to 1.85 model units per block unit; an expanded render bounding box prevents the taller model from being frustum-culled.
- The face is a dedicated front-facing 3D decal placed in front of the fringe mesh. Four explicit pixel-art frames cover open eyes, blink, smile, and blink-smile expressions.
- Uniform front art, turquoise flower decals, and separate hair-lock highlight textures are drawn as independent surfaces; the face and clips are not represented by plus-shaped cubes.
- Sitting pose, light idle bob, subtle head tilt, gentle hair sway, random blink timing, and short smile windows are animated client-side from world time.
- Block registration, four-direction facing, placement, loot, and Creative tab entry remain in place. Both removed crafting recipes stay absent.
