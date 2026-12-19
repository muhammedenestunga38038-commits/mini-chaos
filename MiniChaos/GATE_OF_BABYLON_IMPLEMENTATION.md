# Gate of Babylon — current implementation

## Current behavior
- Ability slot 3 (zero-based ID 2) in the Chaos Orb selection matrix.
- Duration: 12 seconds. Cooldown: 45 seconds.
- Eight gold dimensional portals form an animated fan behind and above the caster.
- Four coordinated volleys launch eight stylized golden energy-weapon shapes from the gates.
- The server checks eight corresponding narrow projectile lanes per volley and applies one configurable hit per target per salvo. A shared layout class supplies portal positions, lane offsets and projectile travel timing to both client geometry and server hit checks, preventing visual / collision drift. Allies, the caster, spectators and PvP-disabled server players are excluded.
- Activation and end state are synchronized to tracking clients. The caster can move; the portal formation stays anchored to the activation position.

## Visual design
- Centre-out staggered portal opening.
- Layered front / middle / rear aperture rims, radial etchings, rotating inner rings, and animated sigils.
- Golden projectile bodies with bright cores travel forward in four waves.
- Dedicated original sounds cover opening, volleys and closing.

## Remaining limitations
- Projectile visuals are lightweight custom geometry, not individual high-detail weapon models with unique silhouettes or full projectile entities.
- Damage uses narrow path checks matched to the visible portal lanes; it is not a full rigid-body projectile simulation or block-occlusion solver.
- No terrain is modified by Gate of Babylon.
- Sounds are original synthesized game effects, not copied anime recordings.

## Verification
The source and resource references can be statically checked. ForgeGradle compilation and live multiplayer / visual / FPS tests still require a Java 17 + Gradle 8.8 Minecraft development environment.
