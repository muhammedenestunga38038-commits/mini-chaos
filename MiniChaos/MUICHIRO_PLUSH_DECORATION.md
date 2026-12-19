# Muyi Plush — seated chibi renderer update

- In-world plush is now rendered by a dedicated BlockEntityRenderer using independent body, head, hair, face, arms and accessory parts.
- The silhouette is intentionally simple: oversized rounded chibi head, compact uniform torso, folded legs, hands together, long navy side locks and turquoise tips.
- Idle bob, small head tilt, paired blink cycles and a brief smile are calculated client-side from world time; no server tick loop is added.
- The old overlapping JSON-cuboid display is replaced by a restrained inventory silhouette; the world appearance comes from the animated renderer.
- Both old crafting recipes are removed. Registered items, block placement, block loot and Creative tab entries are retained.
