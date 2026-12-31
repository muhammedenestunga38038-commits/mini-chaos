package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.registry.MiniChaosClientConfig;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Procedural 3D Reality Marble environment. Decorative swords are client-rendered;
 * every launched sword is separately simulated and resolved by the server.
 */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class UnlimitedBladeWorksRenderer {
    private static final int SWORD_COUNT = 42;
    // Smaller terrain sampling mesh: still conforms to slopes, but avoids drawing a
    // 25x25 patch and re-querying dozens of block heights every rendered frame.
    private static final int TERRAIN_GRID = 21;
    private static final double TERRAIN_SPACING = 8.5D;
    private static final int TERRAIN_SAMPLES = TERRAIN_GRID * TERRAIN_GRID;
    private static final Map<Integer, TerrainCache> TERRAIN_CACHE = new ConcurrentHashMap<>();

    private static final class TerrainCache {
        final float[] relativeHeights = new float[TERRAIN_SAMPLES];
        final boolean[] valid = new boolean[TERRAIN_SAMPLES];
        int cursor;
        int swordCursor;
        final float[] swordHeights = new float[SWORD_COUNT];
        final boolean[] swordHeightValid = new boolean[SWORD_COUNT];
        long lastSampleTick = Long.MIN_VALUE;
    }


    private static int quality() {
        try { return MiniChaosClientConfig.VFX_QUALITY.get(); }
        catch (RuntimeException ignored) { return 1; }
    }

    private static int detail(int low, int balanced, int high) {
        return switch (quality()) { case 0 -> low; case 2 -> high; default -> balanced; };
    }

    private static double visibleRangeSq() {
        double range = quality() == 0 ? 104.0D : quality() == 2 ? 178.0D : 132.0D;
        return range * range;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        // The shader environment replaces the old sky, gears, ground and horizon; those remain
        // only as the fallback when the shader could not load.
        boolean shaderWorld = com.example.minichaos.client.vfx.VfxPipeline.environmentReady();
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            if (!shaderWorld) renderSkyDome(event);
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Map<Integer, UnlimitedBladeWorksVfx.Effect> effects = UnlimitedBladeWorksVfx.active();
        if (effects.isEmpty()) return;

        Camera camera = event.getCamera();
        Vec3 cameraPos = camera.getPosition();
        double visibleRange = visibleRangeSq();
        int maxEffects = detail(1, 2, 3);
        int visibleEffects = 0;
        for (UnlimitedBladeWorksVfx.Effect effect : effects.values()) {
            double dx = effect.x - cameraPos.x;
            double dy = effect.y - cameraPos.y;
            double dz = effect.z - cameraPos.z;
            if (dx * dx + dy * dy + dz * dz <= visibleRange) {
                visibleEffects++;
                if (visibleEffects >= maxEffects) break;
            }
        }
        if (visibleEffects == 0) return;
        PoseStack pose = event.getPoseStack();
        Tesselator tessellator = Tesselator.getInstance();
        BufferBuilder buffer = tessellator.getBuilder();

        // First pass: a translucent, terrain-conforming dark-red surface. It never edits
        // world blocks and only samples chunks that are already loaded on this client.
        if (!shaderWorld) renderBattlefieldSurface(effects, cameraPos, pose, buffer);
        RealityMarbleSwords.render(effects.values(), cameraPos, pose.last().pose());

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buffer.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        try {
            int rendered = 0;
            for (UnlimitedBladeWorksVfx.Effect effect : effects.values()) {
                double dx = effect.x - cameraPos.x;
                double dy = effect.y - cameraPos.y;
                double dz = effect.z - cameraPos.z;
                if (dx * dx + dy * dy + dz * dz > visibleRange) continue;
                if (rendered >= maxEffects) break;
                drawRealityMarble(buffer, pose, cameraPos, effect);
                rendered++;
            }
            BufferUploader.drawWithShader(buffer.end());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
        }
    }

    /** A true skybox-space hemisphere: warm at the horizon, darker and cooler overhead. */
    private static void renderSkyDome(RenderLevelStageEvent event) {
        UnlimitedBladeWorksVfx.Effect fx = nearest(event.getCamera().getPosition());
        if (fx == null) return;
        float age = fx.ageTicks();
        float alpha = Math.min(smooth(age / 112.0F), 1.0F - smooth((age - 520.0F) / 80.0F));
        if (alpha < 0.002F) return;

        PoseStack pose = event.getPoseStack();
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buffer.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        try {
            Matrix4f matrix = pose.last().pose();
            final int azimuthSteps = detail(36, 52, 72);
            final int elevationSteps = detail(10, 14, 18);
            final double radius = 168.0D;
            for (int row = 0; row < elevationSteps; row++) {
                double e0 = (Math.PI * 0.5D) * row / elevationSteps;
                double e1 = (Math.PI * 0.5D) * (row + 1) / elevationSteps;
                float v = (float)((row + 0.5D) / elevationSteps);
                float red = 0.62F - 0.18F * v;
                float green = 0.20F - 0.075F * v;
                float blue = 0.13F + 0.065F * v;
                float layerAlpha = alpha * (0.48F - 0.24F * v);
                for (int col = 0; col < azimuthSteps; col++) {
                    double a0 = Math.PI * 2.0D * col / azimuthSteps;
                    double a1 = Math.PI * 2.0D * (col + 1) / azimuthSteps;
                    Vec3 p00 = skyPoint(radius, e0, a0);
                    Vec3 p01 = skyPoint(radius, e0, a1);
                    Vec3 p10 = skyPoint(radius, e1, a0);
                    Vec3 p11 = skyPoint(radius, e1, a1);
                    tri(buffer, matrix, p00, p10, p11, red, green, blue, layerAlpha);
                    tri(buffer, matrix, p00, p11, p01, red, green, blue, layerAlpha);
                }
            }
            BufferUploader.drawWithShader(buffer.end());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
        }
    }

    private static Vec3 skyPoint(double radius, double elevation, double azimuth) {
        double horizontal = Math.cos(elevation) * radius;
        return new Vec3(Math.cos(azimuth) * horizontal,
                Math.sin(elevation) * radius, Math.sin(azimuth) * horizontal);
    }

    private static void renderBattlefieldSurface(Map<Integer, UnlimitedBladeWorksVfx.Effect> effects,
                                                  Vec3 camera, PoseStack pose, BufferBuilder buffer) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buffer.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        try {
            int rendered = 0;
            int maxEffects = detail(1, 2, 3);
            for (UnlimitedBladeWorksVfx.Effect fx : effects.values()) {
                double dx = fx.x - camera.x, dy = fx.y - camera.y, dz = fx.z - camera.z;
                if (dx * dx + dy * dy + dz * dz > visibleRangeSq()) continue;
                if (rendered >= maxEffects) break;
                float age = fx.ageTicks();
                float transition = smooth(age / 112.0F);
                float fade = 1.0F - smooth((age - 520.0F) / 80.0F);
                float alpha = Math.min(transition, fade);
                if (alpha <= 0.002F) continue;
                rendered++;
                TerrainCache cache = sampleTerrain(fx, mc);
                pose.pushPose();
                pose.translate(fx.x - camera.x, fx.y - camera.y, fx.z - camera.z);
                Matrix4f matrix = pose.last().pose();
                drawBattlefieldGround(buffer, matrix, cache, alpha);
                pose.popPose();
            }
            BufferUploader.drawWithShader(buffer.end());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }

    private static TerrainCache sampleTerrain(UnlimitedBladeWorksVfx.Effect fx, Minecraft mc) {
        TerrainCache cache = TERRAIN_CACHE.computeIfAbsent(fx.entityId, ignored -> new TerrainCache());
        long gameTime = mc.level.getGameTime();
        if (cache.lastSampleTick != gameTime) {
            cache.lastSampleTick = gameTime;
            // Spread heightmap work over client ticks instead of doing it every frame.
            for (int sample = 0; sample < 48; sample++) {
                int index = cache.cursor++ % TERRAIN_SAMPLES;
                int gx = index % TERRAIN_GRID;
                int gz = index / TERRAIN_GRID;
                double localX = (gx - TERRAIN_GRID / 2) * TERRAIN_SPACING;
                double localZ = (gz - TERRAIN_GRID / 2) * TERRAIN_SPACING;
                int worldX = net.minecraft.util.Mth.floor(fx.x + localX);
                int worldZ = net.minecraft.util.Mth.floor(fx.z + localZ);
                BlockPos samplePos = new BlockPos(worldX, net.minecraft.util.Mth.floor(fx.y), worldZ);
                if (mc.level.hasChunkAt(samplePos)) {
                    int surfaceY = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, worldX, worldZ);
                    cache.relativeHeights[index] = surfaceY - (float)fx.y + 0.045F;
                    cache.valid[index] = true;
                } else {
                    cache.valid[index] = false;
                }
            }
            // Cache the ground height for eight monument swords per tick. The previous
            // renderer performed up to 42 world height queries on every rendered frame.
            for (int sample = 0; sample < 8; sample++) {
                int index = cache.swordCursor++ % SWORD_COUNT;
                double angle = index * 2.399963229728653D;
                double radius = 13.0D + (index % 9) * 7.15D + (index % 4) * 1.2D;
                int worldX = net.minecraft.util.Mth.floor(fx.x + Math.cos(angle) * radius);
                int worldZ = net.minecraft.util.Mth.floor(fx.z + Math.sin(angle) * radius);
                BlockPos samplePos = new BlockPos(worldX, net.minecraft.util.Mth.floor(fx.y), worldZ);
                if (mc.level.hasChunkAt(samplePos)) {
                    cache.swordHeights[index] = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, worldX, worldZ) - (float)fx.y - 0.10F;
                    cache.swordHeightValid[index] = true;
                } else {
                    cache.swordHeightValid[index] = false;
                }
            }
        }
        return cache;
    }

    private static void drawBattlefieldGround(BufferBuilder b, Matrix4f m, TerrainCache cache, float alpha) {
        for (int z = 0; z < TERRAIN_GRID - 1; z++) {
            for (int x = 0; x < TERRAIN_GRID - 1; x++) {
                int i00 = z * TERRAIN_GRID + x;
                int i10 = i00 + 1;
                int i01 = i00 + TERRAIN_GRID;
                int i11 = i01 + 1;
                if (!cache.valid[i00] || !cache.valid[i10] || !cache.valid[i01] || !cache.valid[i11]) continue;
                Vec3 p00 = terrainPoint(x, z, cache.relativeHeights[i00]);
                Vec3 p10 = terrainPoint(x + 1, z, cache.relativeHeights[i10]);
                Vec3 p01 = terrainPoint(x, z + 1, cache.relativeHeights[i01]);
                Vec3 p11 = terrainPoint(x + 1, z + 1, cache.relativeHeights[i11]);
                float radial = (float)Math.sqrt((x - 12) * (x - 12) + (z - 12) * (z - 12)) / 17.0F;
                float warmth = 0.82F + 0.18F * (float)Math.sin((x * 13 + z * 7) * 0.29D);
                float r = (0.105F + 0.028F * (1.0F - radial)) * warmth;
                float g = 0.025F + 0.014F * (1.0F - radial);
                float blue = 0.022F + 0.009F * (1.0F - radial);
                float tileAlpha = alpha * (0.36F - Math.min(0.12F, radial * 0.10F));
                tri(b, m, p00, p01, p11, r, g, blue, tileAlpha);
                tri(b, m, p00, p11, p10, r * 0.82F, g * 0.88F, blue, tileAlpha);
            }
        }

        // Hairline seams form huge irregular metal plates across the transformed ground.
        for (int z = 0; z < TERRAIN_GRID; z++) {
            for (int x = 0; x < TERRAIN_GRID; x++) {
                int index = z * TERRAIN_GRID + x;
                if (!cache.valid[index]) continue;
                Vec3 point = terrainPoint(x, z, cache.relativeHeights[index]);
                if (x + 1 < TERRAIN_GRID && cache.valid[index + 1]) {
                    Vec3 next = terrainPoint(x + 1, z, cache.relativeHeights[index + 1]);
                    segment(b, m, point, next, 0.016D, 0.66F, 0.16F, 0.085F, alpha * 0.24F);
                }
                if (z + 1 < TERRAIN_GRID && cache.valid[index + TERRAIN_GRID]) {
                    Vec3 next = terrainPoint(x, z + 1, cache.relativeHeights[index + TERRAIN_GRID]);
                    segment(b, m, point, next, 0.016D, 0.66F, 0.16F, 0.085F, alpha * 0.24F);
                }
            }
        }

        // Sparse glowing fissures converge toward the horizon, rather than using vanilla particles.
        int fissureRays = detail(7, 10, 14);
        for (int ray = 0; ray < fissureRays; ray++) {
            double angle = ray * Math.PI * 2.0D / fissureRays + 0.13D;
            Vec3 previous = null;
            int fissureSteps = detail(6, 8, 10);
            for (int step = 1; step <= fissureSteps; step++) {
                double radius = 5.0D + step * (73.5D / fissureSteps);
                double lx = Math.cos(angle) * radius;
                double lz = Math.sin(angle) * radius;
                Vec3 current = cachedGroundPoint(lx, lz, cache);
                if (current != null && previous != null) {
                    segment(b, m, previous, current, 0.038D,
                            0.94F, 0.23F + (ray % 3) * 0.035F, 0.10F, alpha * 0.42F);
                }
                previous = current;
            }
        }
    }

    private static Vec3 cachedGroundPoint(double localX, double localZ, TerrainCache cache) {
        int gx = net.minecraft.util.Mth.clamp((int)Math.round(localX / TERRAIN_SPACING + TERRAIN_GRID / 2.0D),
                0, TERRAIN_GRID - 1);
        int gz = net.minecraft.util.Mth.clamp((int)Math.round(localZ / TERRAIN_SPACING + TERRAIN_GRID / 2.0D),
                0, TERRAIN_GRID - 1);
        int index = gz * TERRAIN_GRID + gx;
        if (!cache.valid[index]) return null;
        return terrainPoint(gx, gz, cache.relativeHeights[index]);
    }

    private static Vec3 terrainPoint(int gridX, int gridZ, float height) {
        return new Vec3((gridX - TERRAIN_GRID / 2) * TERRAIN_SPACING,
                height, (gridZ - TERRAIN_GRID / 2) * TERRAIN_SPACING);
    }

    static void removeTerrainCache(int entityId) {
        TERRAIN_CACHE.remove(entityId);
    }

    static void clearTerrainCache() {
        TERRAIN_CACHE.clear();
    }

    private static void drawRealityMarble(BufferBuilder b, PoseStack pose, Vec3 camera,
                                          UnlimitedBladeWorksVfx.Effect fx) {
        float age = fx.ageTicks();
        float opening = smooth(age / 112.0F);
        float closing = 1.0F - smooth((age - 520.0F) / 80.0F);
        float alpha = Math.min(opening, closing);
        if (alpha < 0.002F) return;

        Minecraft mc = Minecraft.getInstance();
        pose.pushPose();
        pose.translate(fx.x - camera.x, fx.y - camera.y, fx.z - camera.z);
        Matrix4f matrix = pose.last().pose();

        if (!com.example.minichaos.client.vfx.VfxPipeline.environmentReady()) {
        // The ground seal is built from several independent rings and radial marks.
        float pulse = 1.0F + 0.025F * (float)Math.sin(age * 0.055F);
        ring(b, matrix, new Vec3(0, 0.045, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1),
                21.0D * pulse, 0.075D, 0.94F, 0.28F, 0.12F, alpha * 0.54F, age * 0.004D);
        ring(b, matrix, new Vec3(0, 0.055, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1),
                29.0D, 0.035D, 1.0F, 0.54F, 0.20F, alpha * 0.32F, -age * 0.0025D);
        ring(b, matrix, new Vec3(0, 0.065, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1),
                38.0D, 0.025D, 0.72F, 0.20F, 0.16F, alpha * 0.24F, age * 0.0017D);
        int radialMarks = detail(12, 18, 24);
        for (int i = 0; i < radialMarks; i++) {
            double angle = i * Math.PI * 2.0D / radialMarks + age * 0.0018D;
            Vec3 radial = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 a = radial.scale(16.0D).add(0, 0.07D, 0);
            Vec3 c = radial.scale(19.5D + (i % 3) * 0.55D).add(0, 0.07D, 0);
            segment(b, matrix, a, c, 0.035D, 1.0F, 0.58F, 0.25F, alpha * 0.48F);
        }

        // Sword impacts are rendered at server-confirmed projectile contact points.

        // A layered red-orange horizon gives the scene depth without a flat screen filter.
        ring(b, matrix, new Vec3(0, 26.0D, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1),
                112.0D, 0.19D, 0.74F, 0.19F, 0.10F, alpha * 0.28F, age * 0.00035D);
        ring(b, matrix, new Vec3(0, 31.0D, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1),
                96.0D, 0.11D, 1.0F, 0.37F, 0.13F, alpha * 0.18F, -age * 0.0002D);
        Vec3 sunCenter = new Vec3(0, 48.0D, -104.0D);
        disk(b, matrix, sunCenter, new Vec3(1, 0, 0), new Vec3(0, 1, 0),
                13.0D + Math.sin(age * 0.018D) * 0.45D, 0.86F, 0.24F, 0.12F, alpha * 0.12F, 0.0D);
        ring(b, matrix, sunCenter, new Vec3(1, 0, 0), new Vec3(0, 1, 0),
                15.8D, 0.22D, 1.0F, 0.48F, 0.18F, alpha * 0.35F, age * 0.003D);

        drawGear(b, matrix, new Vec3(-48.0D, 24.0D, -69.0D), 15.0D, age, alpha, 0.42D);
        drawGear(b, matrix, new Vec3(53.0D, 34.0D, -79.0D), 19.0D, age, alpha, -0.31D);
        drawGear(b, matrix, new Vec3(7.0D, 43.0D, 78.0D), 12.5D, age, alpha, 0.57D);
        drawGear(b, matrix, new Vec3(-86.0D, 38.0D, 18.0D), 10.0D, age, alpha, -0.68D);

        }
        TerrainCache terrainCache = TERRAIN_CACHE.get(fx.entityId);
        drawLaunchedSwords(b, matrix, fx, age, camera);
        drawFloatingRelics(b, matrix, age, alpha);
        drawCentralResonance(b, matrix, age, alpha);

        // The four environmental pylons react to proximity; the caster's halo also
        // responds to actual movement. These are visual/audio exploration cues only.
        Entity caster = mc.level == null ? null : mc.level.getEntity(fx.entityId);
        Vec3 playerOffset = caster == null ? Vec3.ZERO
                : caster.position().subtract(fx.x, fx.y, fx.z);
        double movement = 0.0D;
        if (caster != null) {
            Vec3 velocity = caster.getDeltaMovement();
            movement = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        }
        drawPlayerResonance(b, matrix, playerOffset, movement, age, alpha);
        drawResonancePylons(b, matrix, playerOffset, fx, age, alpha, mc);
        pose.popPose();
    }

    private static void drawSwordField(BufferBuilder b, Matrix4f m, UnlimitedBladeWorksVfx.Effect fx,
                                       float age, float alpha, TerrainCache cache) {
        // A broad, irregular field of individually shaped 3D sword monuments. Each one
        // has a blade cross-section, fuller, guard, wrapped grip and pommel; styles vary.
        int swordCount = SWORD_COUNT;
        Map<Integer, UnlimitedBladeWorksVfx.SwordView> activeSwords = UnlimitedBladeWorksVfx.swords();
        for (int i = 0; i < swordCount; i++) {
            double angle = i * 2.399963229728653D;
            double radius = 13.0D + (i % 9) * 7.15D + (i % 4) * 1.2D;
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;
            double y = cache != null && cache.swordHeightValid[i] ? cache.swordHeights[i] : -0.15D;
            double yaw = angle * 0.47D + (i % 7) * 0.23D;
            double lean = ((i % 9) - 4) * 0.052D;
            drawDecorativeSword(b, m, new Vec3(x, y, z), yaw, lean,
                    5.4D + (i % 6) * 0.82D, i % 7, age,
                    alpha * (0.74F + (i % 5) * 0.045F));
        }

        // One gate per attack blade, anchored where the server spawned it.
        for (UnlimitedBladeWorksVfx.SwordView launched : activeSwords.values()) {
            if (launched.ownerEntityId != fx.entityId || launched.removing()) continue;
            float portalAge = launched.portalAgeTicks();
            if (portalAge < 0.0F || portalAge > 24.0F) continue;
            Vec3 gate = launched.spawnPosition.subtract(fx.x, fx.y, fx.z); // field-local space
            drawGoldenSwordPortal(b, m, gate, launched.currentVelocity().normalize(), portalAge, alpha);
        }
    }

    /** Short-lived, upright 3D gate: aperture, dual gold toroidal rims and rotating runic arcs. */
    private static void drawGoldenSwordPortal(BufferBuilder b, Matrix4f m, Vec3 center,
                                              Vec3 travelDirection, float age, float fieldAlpha) {
        float open = smooth(age / 2.8F);
        float close = 1.0F - smooth((age - 17.0F) / 6.5F);
        float reveal = Math.max(0.0F, Math.min(1.0F, open * close));
        if (reveal <= 0.008F) return;

        Vec3 normal = travelDirection.normalize();
        Vec3 up = new Vec3(0.0D, 1.0D, 0.0D).subtract(normal.scale(normal.y));
        if (up.lengthSqr() < 1.0E-5D) up = new Vec3(1.0D, 0.0D, 0.0D)
                .subtract(normal.scale(normal.x));
        up = up.normalize();
        Vec3 right = up.cross(normal).normalize();
        double pulse = 1.0D + 0.035D * Math.sin(age * 0.8D);
        double rx = (1.02D + 0.12D * open) * pulse;
        double ry = (1.78D + 0.20D * open) * pulse;
        Vec3 front = center.add(normal.scale(0.08D));
        Vec3 back = center.subtract(normal.scale(0.12D));
        float alpha = fieldAlpha * reveal;

        // A deep violet aperture gives the portal readable volume instead of a flat gold ring.
        // Three nested translucent depth planes turn the aperture into a small spatial
        // window rather than a flat purple disc. Counter-rotation creates readable parallax.
        drawEllipticPortalAperture(b, m, back, right, up, rx * 0.88D, ry * 0.88D,
                0.035F, 0.008F, 0.12F, alpha * 0.30F, age * 0.055D);
        drawEllipticPortalAperture(b, m, center.add(normal.scale(0.025D)), right, up,
                rx * 0.68D, ry * 0.70D, 0.075F, 0.018F, 0.22F,
                alpha * 0.28F, -age * 0.082D);
        drawEllipticPortalAperture(b, m, front.add(normal.scale(0.04D)), right, up,
                rx * 0.34D, ry * 0.36D, 0.28F, 0.12F, 0.46F,
                alpha * 0.22F, age * 0.12D);
        drawEllipticPortalTorus(b, m, front, right, up, normal, rx, ry, 0.105D,
                1.0F, 0.66F, 0.22F, alpha * 1.00F, age * 0.035D);
        drawEllipticPortalTorus(b, m, back, right, up, normal, rx * 0.90D, ry * 0.91D, 0.045D,
                0.68F, 0.32F, 0.10F, alpha * 0.80F, -age * 0.045D);
        drawEllipticPortalTorus(b, m, front.add(normal.scale(0.055D)), right, up, normal,
                rx * 0.80D, ry * 0.82D, 0.024D, 1.0F, 0.88F, 0.53F,
                alpha * 0.72F, -age * 0.075D);

        // Four segmented glyph arcs and radial teeth make the frame read as a gate.
        for (int arc = 0; arc < 4; arc++) {
            double start = arc * Math.PI * 0.5D + age * 0.045D;
            double span = Math.PI * 0.37D;
            Vec3 previous = null;
            for (int step = 0; step <= 12; step++) {
                double a = start + span * step / 12.0D;
                Vec3 point = front.add(right.scale(Math.cos(a) * rx * 1.12D))
                        .add(up.scale(Math.sin(a) * ry * 1.12D));
                if (previous != null) segment(b, m, previous, point, 0.035D,
                        1.0F, 0.72F, 0.31F, alpha * 0.72F);
                previous = point;
            }
        }
        for (int rune = 0; rune < 12; rune++) {
            double a = rune * Math.PI * 2.0D / 12.0D + age * 0.035D;
            Vec3 outer = front.add(right.scale(Math.cos(a) * rx * 1.04D))
                    .add(up.scale(Math.sin(a) * ry * 1.04D));
            Vec3 inner = front.add(right.scale(Math.cos(a) * rx * 0.84D))
                    .add(up.scale(Math.sin(a) * ry * 0.84D));
            segment(b, m, inner, outer, 0.023D, 1.0F, 0.91F, 0.62F, alpha * 0.82F);
        }

        // A restrained spiral is visible inside the aperture, while the sword emerges
        // through its centre on the exact server-authored trajectory.
        Vec3 previous = center.add(right.scale(rx * 0.52D));
        for (int step = 1; step <= 28; step++) {
            double u = step / 28.0D;
            double a = age * 0.09D + u * Math.PI * 3.4D;
            double r = (1.0D - u) * Math.min(rx, ry) * 0.66D;
            Vec3 next = center.add(right.scale(Math.cos(a) * r))
                    .add(up.scale(Math.sin(a) * r * 1.35D)).add(normal.scale(0.025D * Math.sin(a * 2.0D)));
            segment(b, m, previous, next, 0.018D, 0.82F, 0.45F, 0.17F, alpha * 0.55F);
            previous = next;
        }
        drawPortalBloom(b, m, center, front, right, up, normal, rx, ry, age, alpha);
    }

    /** Gold aperture bloom and radial seal marks make the sword's departure legible. */
    private static void drawPortalBloom(BufferBuilder b, Matrix4f m, Vec3 center, Vec3 front,
                                        Vec3 right, Vec3 up, Vec3 normal,
                                        double rx, double ry, float age, float alpha) {
        float emergence = 1.0F - smooth((age - 1.2F) / 4.8F);
        float close = smooth((age - 16.5F) / 6.5F);
        float flare = Math.max(0.0F, emergence) * (1.0F - close);
        // Two inner ellipses rotate opposite ways to create depth behind the outer gate rim.
        drawEllipticPortalTorus(b, m, front.add(normal.scale(0.035D)), right, up, normal,
                rx * 0.61D, ry * 0.63D, 0.027D, 1.0F, 0.82F, 0.42F,
                alpha * 0.56F, age * 0.095D);
        drawEllipticPortalTorus(b, m, center.subtract(normal.scale(0.055D)), right, up, normal,
                rx * 0.43D, ry * 0.46D, 0.020D, 0.91F, 0.56F, 0.19F,
                alpha * 0.38F, -age * 0.12D);

        // Rotating rune band: each glyph is three strokes picked from a fixed stroke table.
        double[][] strokes = {{0, -1, 0, 1}, {-1, 1, 1, 1}, {-1, -1, 1, 0}, {1, -1, -1, 0}, {-1, 0, 1, 0}, {-1, -1, -1, 1}, {1, 0, 1, 1}};
        for (int rune = 0; rune < 14; rune++) {
            double a = rune * Math.PI / 7.0D - age * 0.05D;
            Vec3 radial = right.scale(Math.cos(a) * rx).add(up.scale(Math.sin(a) * ry));
            Vec3 tangent = right.scale(-Math.sin(a)).add(up.scale(Math.cos(a)));
            Vec3 middle = center.add(radial.scale(1.19D)).add(normal.scale(0.05D));
            float flicker = 0.65F + 0.35F * (float) Math.sin(age * 0.9D + rune * 2.3D);
            for (int k = 0; k < 3; k++) {
                double[] st = strokes[(rune * 3 + k * 5) % strokes.length];
                Vec3 from = middle.add(tangent.scale(st[0] * 0.065D)).add(radial.normalize().scale(st[1] * 0.095D));
                Vec3 to = middle.add(tangent.scale(st[2] * 0.065D)).add(radial.normalize().scale(st[3] * 0.095D));
                segment(b, m, from, to, 0.012D, 1.0F, 0.80F, 0.36F, alpha * 0.85F * flicker);
            }
        }

        // A short, bright opening flash points down the actual server projectile direction.
        if (flare > 0.01F) {
            Vec3 flashEnd = center.add(normal.scale(0.62D + 0.52D * (1.0D - flare)));
            segment(b, m, center.add(up.scale(0.10D)), flashEnd.add(up.scale(0.10D)),
                    0.060D, 1.0F, 0.92F, 0.67F, alpha * 0.82F * flare);
            segment(b, m, center.subtract(up.scale(0.10D)), flashEnd.subtract(up.scale(0.10D)),
                    0.042D, 1.0F, 0.66F, 0.25F, alpha * 0.70F * flare);
        }

        // Eight inner spokes pulse sequentially; they stay inside the aperture and never
        // become a beam stretching down the projectile's flight path.
        for (int ray = 0; ray < 8; ray++) {
            double a = ray * Math.PI * 0.25D + age * 0.035D;
            double inner = 0.22D + 0.10D * Math.sin(age * 0.72D + ray);
            Vec3 from = center.add(right.scale(Math.cos(a) * rx * inner))
                    .add(up.scale(Math.sin(a) * ry * inner));
            Vec3 to = center.add(right.scale(Math.cos(a) * rx * 0.76D))
                    .add(up.scale(Math.sin(a) * ry * 0.76D)).add(normal.scale(0.035D));
            float rayPulse = 0.52F + 0.48F * (float) Math.sin(age * 0.55D + ray * 1.4D);
            segment(b, m, from, to, 0.018D, 1.0F, 0.79F, 0.34F,
                    alpha * (0.20F + 0.28F * rayPulse));
        }
    }

    private static void drawEllipticPortalAperture(BufferBuilder b, Matrix4f m, Vec3 center,
                                                    Vec3 right, Vec3 up, double rx, double ry,
                                                    float red, float green, float blue,
                                                    float alpha, double phase) {
        int steps = 48;
        for (int i = 0; i < steps; i++) {
            double a0 = Math.PI * 2.0D * i / steps + phase;
            double a1 = Math.PI * 2.0D * (i + 1) / steps + phase;
            Vec3 p0 = center.add(right.scale(Math.cos(a0) * rx)).add(up.scale(Math.sin(a0) * ry));
            Vec3 p1 = center.add(right.scale(Math.cos(a1) * rx)).add(up.scale(Math.sin(a1) * ry));
            tri(b, m, center, p0, p1, red, green, blue, alpha);
        }
    }

    private static void drawEllipticPortalTorus(BufferBuilder b, Matrix4f m, Vec3 center,
                                                 Vec3 right, Vec3 up, Vec3 normal,
                                                 double rx, double ry, double tube,
                                                 float red, float green, float blue,
                                                 float alpha, double phase) {
        int around = detail(32, 48, 64);
        int sides = detail(6, 8, 10);
        for (int i = 0; i < around; i++) {
            double a0 = Math.PI * 2.0D * i / around + phase;
            double a1 = Math.PI * 2.0D * (i + 1) / around + phase;
            Vec3 radial0 = right.scale(Math.cos(a0)).add(up.scale(Math.sin(a0))).normalize();
            Vec3 radial1 = right.scale(Math.cos(a1)).add(up.scale(Math.sin(a1))).normalize();
            Vec3 c0 = center.add(right.scale(Math.cos(a0) * rx)).add(up.scale(Math.sin(a0) * ry));
            Vec3 c1 = center.add(right.scale(Math.cos(a1) * rx)).add(up.scale(Math.sin(a1) * ry));
            for (int j = 0; j < sides; j++) {
                double b0 = Math.PI * 2.0D * j / sides;
                double b1 = Math.PI * 2.0D * (j + 1) / sides;
                Vec3 p00 = c0.add(radial0.scale(Math.cos(b0) * tube)).add(normal.scale(Math.sin(b0) * tube));
                Vec3 p10 = c1.add(radial1.scale(Math.cos(b0) * tube)).add(normal.scale(Math.sin(b0) * tube));
                Vec3 p11 = c1.add(radial1.scale(Math.cos(b1) * tube)).add(normal.scale(Math.sin(b1) * tube));
                Vec3 p01 = c0.add(radial0.scale(Math.cos(b1) * tube)).add(normal.scale(Math.sin(b1) * tube));
                tri(b, m, p00, p10, p11, red, green, blue, alpha);
                tri(b, m, p00, p11, p01, red, green, blue, alpha);
            }
        }
    }

    /** A complete non-interactive sword monument, assembled from shaded 3D facets. */
    private static void drawLaunchedSwords(BufferBuilder b, Matrix4f m,
                                            UnlimitedBladeWorksVfx.Effect fx, float age, Vec3 camera) {
        for (UnlimitedBladeWorksVfx.SwordView sword : UnlimitedBladeWorksVfx.swords().values()) {
            if (sword.ownerEntityId != fx.entityId) continue;
            Vec3 world = sword.currentPosition();
            if (world.distanceToSqr(camera) > visibleRangeSq()) continue;
            Vec3 local = world.subtract(fx.x, fx.y, fx.z);
            float swordAge = sword.ageTicks();
            float alpha = sword.removing()
                    ? 0.98F * (1.0F - smooth(swordAge / 13.0F))
                    : 0.98F * (1.0F - smooth((swordAge - 124.0F) / 16.0F));
            if (alpha <= 0.015F) continue;
            Vec3 direction = sword.currentVelocity().normalize();
            drawFlyingSword(b, m, local, direction, 5.35D, sword.modelStyle, age + swordAge, alpha);
            if (sword.removing()) {
                Vec3 impactRight = direction.cross(Math.abs(direction.y) < 0.92D
                        ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(1.0D, 0.0D, 0.0D)).normalize();
                Vec3 impactUp = direction.cross(impactRight).normalize();
                // energy burst: white-gold core, violet shock ring and shards thrown in all directions
                double burst = 0.25D + swordAge * 0.24D;
                for (int shard = 0; shard < 18; shard++) {
                    double h = 1.0D - 2.0D * (shard + 0.5D) / 18.0D, turn = shard * 2.39996D;
                    double flat = Math.sqrt(1.0D - h * h);
                    Vec3 out = new Vec3(Math.cos(turn) * flat, h, Math.sin(turn) * flat);
                    double reach = burst * (0.8D + (shard % 4) * 0.28D);
                    segment(b, m, local.add(out.scale(reach * 0.55D)), local.add(out.scale(reach)), 0.028D,
                            1.0F, 0.84F, 0.45F, alpha);
                    if (shard % 3 == 0) {
                        segment(b, m, local, local.add(out.scale(Math.max(0.05D, 0.9D - swordAge * 0.08D))), 0.11D,
                                1.0F, 0.97F, 0.9F, alpha * 0.85F);
                    }
                }
                ring(b, m, local, impactRight, impactUp, burst * 1.5D, 0.045D,
                        0.66F, 0.3F, 1.0F, alpha * 0.7F, swordAge * 0.2D);
                double pulse = 0.38D + swordAge * 0.15D;
                ring(b, m, local, impactRight, impactUp, pulse, 0.055D,
                        0.92F, 0.53F, 0.25F, alpha * 0.88F, swordAge * 0.10D);
                ring(b, m, local, impactRight, impactUp, pulse * 0.62D, 0.035D,
                        1.0F, 0.88F, 0.66F, alpha * 0.78F, -swordAge * 0.13D);
                for (int spark = 0; spark < 5; spark++) {
                    double angle = spark * Math.PI * 2.0D / 5.0D + swordAge * 0.19D;
                    Vec3 radial = impactRight.scale(Math.cos(angle)).add(impactUp.scale(Math.sin(angle)));
                    segment(b, m, local.add(radial.scale(0.16D)),
                            local.add(radial.scale(0.72D + swordAge * 0.055D)), 0.035D,
                            1.0F, 0.66F, 0.30F, alpha * 0.72F);
                }
            } else {
                Vec3 trailStart = local.subtract(direction.scale(1.35D));
                Vec3 trailEnd = local.subtract(direction.scale(3.8D));
                segment(b, m, trailStart, trailEnd, 0.075D, 1.0F, 0.55F, 0.20F, alpha * 0.42F);
                segment(b, m, trailStart.add(0.035D, 0.025D, 0.0D), trailEnd,
                        0.025D, 1.0F, 0.86F, 0.68F, alpha * 0.58F);
            }
        }
    }

    private static void drawDecorativeSword(BufferBuilder b, Matrix4f m, Vec3 root, double yaw,
                                            double lean, double length, int style, float age, float alpha) {
        Vec3 right = new Vec3(Math.cos(yaw), 0.0D, Math.sin(yaw)).normalize();
        Vec3 up = new Vec3(lean, 1.0D, -lean * 0.62D).normalize();
        Vec3 front = up.cross(right).normalize();
        drawSwordGeometry(b, m, root, right, up, front, length, style, age, alpha);
    }

    private static void drawFlyingSword(BufferBuilder b, Matrix4f m, Vec3 root, Vec3 direction,
                                        double length, int style, float age, float alpha) {
        // Projectile position is the leading blade tip. The hilt and pommel trail behind it;
        // the previous orientation pointed the handle into the flight direction (handle-first).
        Vec3 up = direction.normalize().scale(-1.0D);
        Vec3 reference = Math.abs(up.y) < 0.92D ? new Vec3(0.0D, 1.0D, 0.0D)
                : new Vec3(1.0D, 0.0D, 0.0D);
        Vec3 baseRight = up.cross(reference).normalize();
        Vec3 baseFront = up.cross(baseRight).normalize();
        // A restrained axial spin makes the launched weapon read as a flying blade,
        // while its long axis remains aligned with the server-authored trajectory.
        double spin = age * 0.11D + style * 0.37D;
        Vec3 right = baseRight.scale(Math.cos(spin)).add(baseFront.scale(Math.sin(spin))).normalize();
        Vec3 front = up.cross(right).normalize();
        drawSwordGeometry(b, m, root, right, up, front, length, style, age, alpha);
    }

    /** Detailed reusable 3D blade, fuller, guard, ferrules, wrapped grip and pommel. */
    private static void drawSwordGeometry(BufferBuilder b, Matrix4f m, Vec3 root,
                                          Vec3 right, Vec3 up, Vec3 front,
                                          double length, int style, float age, float alpha) {
        double scale = 0.82D + (style % 4) * 0.10D;
        double bladeLen = length * 0.70D;
        double thickness = 0.055D + (style % 3) * 0.012D;
        double widthScale = switch (style) {
            case 1 -> 1.42D;
            case 2 -> 0.72D;
            case 3 -> 1.18D;
            case 4 -> 0.90D;
            case 5 -> 1.30D;
            default -> 1.0D;
        };
        double[] h = {0.035D, 0.18D, 0.56D, 0.70D};
        double[] w = {0.012D, 0.145D * scale * widthScale,
                (style == 3 ? 0.22D : 0.105D) * scale * widthScale,
                0.065D * scale * widthScale};
        Vec3[] previous = null;
        for (int station = 0; station < h.length; station++) {
            double curve = style == 4 ? Math.sin(h[station] * Math.PI) * 0.19D : 0.0D;
            Vec3 center = root.add(up.scale(bladeLen * h[station])).add(right.scale(curve));
            Vec3[] section = new Vec3[]{
                    center.add(right.scale(w[station])).add(front.scale(thickness)),
                    center.subtract(right.scale(w[station])).add(front.scale(thickness)),
                    center.subtract(right.scale(w[station])).subtract(front.scale(thickness)),
                    center.add(right.scale(w[station])).subtract(front.scale(thickness))
            };
            if (previous != null) {
                for (int side = 0; side < 4; side++) {
                    int next = (side + 1) & 3;
                    float[][] metal = {
                            {0.65F, 0.68F, 0.72F}, {0.30F, 0.34F, 0.40F},
                            {0.20F, 0.24F, 0.30F}, {0.48F, 0.51F, 0.56F}
                    };
                    float shade = (style % 2 == 0 ? 1.0F : 0.84F) * (side == 0 ? 1.0F : 0.78F);
                    float[] color = metal[(side + style) % metal.length];
                    tri(b, m, previous[side], section[side], section[next],
                            color[0] * shade, color[1] * shade, color[2] * shade, alpha * 0.94F);
                    tri(b, m, previous[side], section[next], previous[next],
                            color[0] * shade * 0.78F, color[1] * shade * 0.78F,
                            color[2] * shade * 0.78F, alpha * 0.94F);
                }
            }
            previous = section;
        }

        // Raised central fuller and alternating etched strips catch the warm sky light.
        Vec3 fullerStart = root.add(up.scale(bladeLen * 0.18D)).add(front.scale(thickness + 0.012D));
        Vec3 fullerEnd = root.add(up.scale(bladeLen * 0.64D)).add(front.scale(thickness + 0.012D));
        segment(b, m, fullerStart, fullerEnd, 0.018D + (style % 3) * 0.006D,
                style % 2 == 0 ? 0.92F : 0.70F, 0.43F, 0.24F, alpha * 0.80F);
        if (style == 5) {
            segment(b, m, fullerStart.add(right.scale(0.06D)), fullerEnd.add(right.scale(0.06D)),
                    0.012D, 0.30F, 0.38F, 0.48F, alpha * 0.72F);
        }

        // Guard: silhouette changes by style instead of reusing one flat crossbar.
        double guardY = bladeLen * 0.72D;
        Vec3 guardCenter = root.add(up.scale(guardY));
        double guardWidth = (style == 1 || style == 5 ? 0.78D : 0.55D) * scale;
        drawOrientedBox(b, m, guardCenter, right, front, up,
                guardWidth, 0.13D, 0.105D, 0.44F, 0.28F, 0.20F, alpha * 0.96F);
        for (int end = -1; end <= 1; end += 2) {
            Vec3 guardTip = guardCenter.add(right.scale(guardWidth * 0.88D * end));
            drawOrientedBox(b, m, guardTip, right, front, up,
                    0.13D, 0.16D, 0.12D, 0.76F, 0.43F, 0.25F, alpha * 0.90F);
        }
        if (style == 2 || style == 6) {
            drawOrientedBox(b, m, guardCenter.add(front.scale(0.16D)), right, front, up,
                    guardWidth * 0.72D, 0.065D, 0.06D, 0.27F, 0.31F, 0.39F, alpha * 0.92F);
        }

        // Wrapped grip, three raised ferrules and a faceted pommel.
        Vec3 gripCenter = root.add(up.scale(bladeLen * 0.88D));
        drawOrientedBox(b, m, gripCenter, right, front, up,
                0.105D, 0.095D, length * 0.105D,
                0.20F, 0.17F, 0.16F, alpha * 0.96F);
        for (int wrap = 0; wrap < 4; wrap++) {
            Vec3 wrapCenter = gripCenter.add(up.scale((wrap - 1.5D) * length * 0.047D));
            ring(b, m, wrapCenter, right, front, 0.115D, 0.020D,
                    0.78F, 0.43F, 0.26F, alpha * 0.90F, wrap * 0.35D + age * 0.0004D);
        }
        Vec3 pommel = root.add(up.scale(length * 1.02D));
        drawOrientedBox(b, m, pommel, right, front, up,
                0.15D, 0.15D, 0.16D, 0.53F, 0.34F, 0.26F, alpha * 0.98F);
        ring(b, m, pommel.add(up.scale(0.12D)), right, front,
                0.12D, 0.035D, 1.0F, 0.56F, 0.30F, alpha * 0.88F, age * 0.002D);
    }

    private static Vec3[] squareCorners(Vec3 root, Vec3 right, Vec3 front, Vec3 up,
                                        double height, double halfWidth) {
        Vec3 center = root.add(up.scale(height));
        return new Vec3[]{
                center.add(right.scale(halfWidth)).add(front.scale(halfWidth)),
                center.add(right.scale(-halfWidth)).add(front.scale(halfWidth)),
                center.add(right.scale(-halfWidth)).add(front.scale(-halfWidth)),
                center.add(right.scale(halfWidth)).add(front.scale(-halfWidth))
        };
    }

    private static void drawFloatingRelics(BufferBuilder b, Matrix4f m, float age, float alpha) {
        for (int i = 0; i < detail(5, 7, 9); i++) {
            double phase = age * (0.010D + (i % 3) * 0.0015D) + i * Math.PI * 2.0D / 9.0D;
            double radius = 11.5D + (i % 3) * 3.8D;
            Vec3 center = new Vec3(Math.cos(phase) * radius,
                    5.4D + Math.sin(age * 0.025D + i) * 0.72D,
                    Math.sin(phase) * radius);
            Vec3 vertical = new Vec3(Math.sin(phase) * 0.20D, 1.0D, Math.cos(phase) * 0.20D).normalize();
            Vec3 lateral = new Vec3(Math.cos(phase), 0, -Math.sin(phase)).normalize();
            double h = 1.25D + (i % 4) * 0.24D;
            Vec3 tip = center.add(vertical.scale(h));
            Vec3 base = center.subtract(vertical.scale(h * 0.8D));
            Vec3 left = center.add(lateral.scale(0.25D));
            Vec3 right = center.add(lateral.scale(-0.25D));
            tri(b, m, base, left, tip, 0.94F, 0.36F, 0.19F, alpha * 0.48F);
            tri(b, m, tip, right, base, 1.0F, 0.62F, 0.29F, alpha * 0.40F);
            ring(b, m, center, lateral, vertical, 0.36D, 0.025D,
                    1.0F, 0.48F, 0.22F, alpha * 0.45F, -phase);
        }
    }

    /** A movement-responsive visual halo follows the caster through the field. */
    private static void drawPlayerResonance(BufferBuilder b, Matrix4f m, Vec3 playerOffset,
                                            double movement, float age, float alpha) {
        double radius = 1.35D + Math.min(0.85D, movement * 5.0D) + 0.10D * Math.sin(age * 0.11D);
        Vec3 center = new Vec3(playerOffset.x, playerOffset.y + 0.10D, playerOffset.z);
        float glow = alpha * (0.38F + (float)Math.min(0.34D, movement * 1.8D));
        ring(b, m, center, new Vec3(1, 0, 0), new Vec3(0, 0, 1), radius,
                0.045D, 1.0F, 0.56F, 0.28F, glow, age * 0.025D);
        ring(b, m, center.add(0, 0.035D, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1),
                radius * 1.72D, 0.022D, 0.72F, 0.26F, 0.22F, glow * 0.65F, -age * 0.012D);
        for (int i = 0; i < detail(3, 4, 6); i++) {
            double angle = age * 0.035D + i * Math.PI / 3.0D;
            Vec3 p = center.add(Math.cos(angle) * radius * 1.38D, 0.22D + Math.sin(age * 0.05D + i) * 0.09D,
                    Math.sin(angle) * radius * 1.38D);
            Vec3 side = new Vec3(-Math.sin(angle), 0, Math.cos(angle)).scale(0.11D);
            Vec3 top = p.add(0, 0.28D, 0);
            tri(b, m, p.add(side), p.subtract(side), top, 1.0F, 0.66F, 0.38F, glow * 0.82F);
        }
    }

    /** Four ambient pylons brighten when the player explores close to them. */
    private static void drawResonancePylons(BufferBuilder b, Matrix4f m, Vec3 playerOffset,
                                            UnlimitedBladeWorksVfx.Effect fx, float age, float alpha,
                                            Minecraft mc) {
        double[][] positions = {{-27, -18}, {29, -23}, {-33, 25}, {26, 31}};
        for (int i = 0; i < positions.length; i++) {
            double x = positions[i][0];
            double z = positions[i][1];
            double y = -0.2D;
            if (mc.level != null) {
                int bx = (int)Math.floor(fx.x + x);
                int bz = (int)Math.floor(fx.z + z);
                BlockPos sample = BlockPos.containing(fx.x + x, fx.y, fx.z + z);
                if (mc.level.hasChunkAt(sample)) {
                    y = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) - fx.y - 0.02D;
                }
            }
            Vec3 p = new Vec3(x, y, z);
            double dx = p.x - playerOffset.x;
            double dz = p.z - playerOffset.z;
            double distance = Math.sqrt(dx * dx + dz * dz);
            float proximity = 1.0F - smooth((float)((distance - 3.0D) / 8.0D));
            float intensity = alpha * (0.36F + proximity * 0.64F);
            double height = 2.8D + (i % 2) * 0.65D;
            drawResonanceSpire(b, m, p, i * 0.77D, height, i + 1, age, intensity);
            ring(b, m, p.add(0, 0.12D, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1),
                    1.0D + proximity * 0.42D, 0.055D, 1.0F, 0.48F, 0.25F,
                    intensity * 0.82F, age * 0.012D + i);
        }
    }

    private static void drawResonanceSpire(BufferBuilder b, Matrix4f m, Vec3 root, double yaw,
                                           double height, int style, float age, float alpha) {
        Vec3 right = new Vec3(Math.cos(yaw), 0.0D, Math.sin(yaw)).normalize();
        Vec3 up = new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 front = up.cross(right).normalize();
        Vec3[] base = squareCorners(root, right, front, up, 0.0D, 0.34D);
        Vec3[] middle = squareCorners(root, right, front, up, height * 0.54D, 0.23D);
        Vec3[] crown = squareCorners(root, right, front, up, height * 0.84D, 0.13D);
        Vec3 peak = root.add(up.scale(height));
        float r = style % 2 == 0 ? 0.58F : 0.44F;
        float g = style % 2 == 0 ? 0.29F : 0.34F;
        float blue = 0.25F + (style % 3) * 0.035F;
        for (int side = 0; side < 4; side++) {
            int next = (side + 1) & 3;
            float shade = side % 2 == 0 ? 1.0F : 0.72F;
            tri(b, m, base[side], middle[side], middle[next], r * shade, g * shade,
                    blue * shade, alpha * 0.88F);
            tri(b, m, base[side], middle[next], base[next], r * 0.72F, g * 0.72F,
                    blue * 0.76F, alpha * 0.88F);
            tri(b, m, middle[side], crown[side], peak, 0.78F, 0.42F, 0.25F, alpha * 0.92F);
            tri(b, m, middle[side], peak, middle[next], 0.27F, 0.29F, 0.36F, alpha * 0.88F);
        }
        Vec3 band = root.add(up.scale(height * 0.37D));
        ring(b, m, band, right, front, 0.29D, 0.045D,
                1.0F, 0.47F, 0.22F, alpha * 0.85F, age * 0.0012D + style);
        ring(b, m, root.add(up.scale(height * 0.76D)), right, front, 0.17D, 0.032D,
                1.0F, 0.61F, 0.32F, alpha * 0.74F, -age * 0.001D);
    }

    private static void drawCentralResonance(BufferBuilder b, Matrix4f m, float age, float alpha) {
        for (int layer = 0; layer < 3; layer++) {
            double radius = 2.2D + layer * 1.35D;
            Vec3 previous = new Vec3(Math.cos(age * 0.018D + layer) * radius, 0.8D + layer * 0.65D,
                    Math.sin(age * 0.018D + layer) * radius);
            int spiralSteps = detail(24, 36, 48);
            for (int step = 1; step <= spiralSteps; step++) {
                double u = step / (double)spiralSteps;
                double angle = age * (0.018D + layer * 0.004D) + u * Math.PI * 4.0D + layer * 2.1D;
                Vec3 next = new Vec3(Math.cos(angle) * radius * (1.0D - 0.18D * u),
                        0.8D + layer * 0.65D + u * (4.5D + layer),
                        Math.sin(angle) * radius * (1.0D - 0.18D * u));
                segment(b, m, previous, next, 0.027D - layer * 0.004D,
                        1.0F, 0.47F + layer * 0.08F, 0.20F, alpha * (0.36F - layer * 0.07F));
                previous = next;
            }
        }
    }

    private static void drawGear(BufferBuilder b, Matrix4f m, Vec3 center, double radius,
                                 float age, float alpha, double speed) {
        Vec3 toward = new Vec3(-center.x, 0.0D, -center.z);
        if (toward.lengthSqr() < 0.001D) toward = new Vec3(0, 0, 1);
        Vec3 right = new Vec3(-toward.z, 0, toward.x).normalize();
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 normal = right.cross(up).normalize();
        double spin = age * speed * 0.012D;
        Vec3 front = center.add(normal.scale(0.43D));
        Vec3 back = center.subtract(normal.scale(0.43D));

        // Thick front/rear rims and a bronze inner race make the gear volumetric,
        // rather than a single flat ring drawn against the sky.
        ring(b, m, front, right, up, radius, 0.30D, 0.36F, 0.20F, 0.18F, alpha * 0.78F, spin);
        ring(b, m, back, right, up, radius, 0.30D, 0.25F, 0.15F, 0.15F, alpha * 0.72F, spin);
        ring(b, m, front, right, up, radius * 0.84D, 0.11D, 0.94F, 0.39F, 0.20F, alpha * 0.84F, -spin * 1.17D);
        ring(b, m, back, right, up, radius * 0.84D, 0.11D, 0.62F, 0.28F, 0.20F, alpha * 0.68F, -spin * 1.17D);
        ring(b, m, front, right, up, radius * 0.54D, 0.14D, 0.52F, 0.26F, 0.23F, alpha * 0.68F, spin * 0.68D);
        ring(b, m, front, right, up, radius * 0.23D, 0.10D, 1.0F, 0.61F, 0.31F, alpha * 0.74F, -spin * 1.8D);

        int spokeCount = detail(4, 6, 8);
        for (int spoke = 0; spoke < spokeCount; spoke++) {
            double a = spin + spoke * Math.PI * 2.0D / spokeCount;
            Vec3 radial = right.scale(Math.cos(a)).add(up.scale(Math.sin(a))).normalize();
            Vec3 tangent = right.scale(-Math.sin(a)).add(up.scale(Math.cos(a))).normalize();
            Vec3 spokeCenter = center.add(radial.scale(radius * 0.48D));
            drawOrientedBox(b, m, spokeCenter, radial, tangent, normal,
                    radius * 0.31D, radius * 0.075D, 0.30D,
                    0.50F, 0.27F, 0.22F, alpha * 0.78F);
        }

        int toothCount = detail(16, 24, 32);
        for (int tooth = 0; tooth < toothCount; tooth++) {
            double a = spin + tooth * Math.PI * 2.0D / toothCount;
            Vec3 radial = right.scale(Math.cos(a)).add(up.scale(Math.sin(a))).normalize();
            Vec3 tangent = right.scale(-Math.sin(a)).add(up.scale(Math.cos(a))).normalize();
            Vec3 toothCenter = center.add(radial.scale(radius * 1.055D));
            drawOrientedBox(b, m, toothCenter, radial, tangent, normal,
                    radius * 0.105D, radius * 0.060D, 0.46D,
                    0.91F, 0.43F, 0.25F, alpha * 0.88F);
        }

        drawOrientedBox(b, m, front, right, up, normal,
                radius * 0.19D, radius * 0.19D, 0.52D,
                0.72F, 0.37F, 0.26F, alpha * 0.86F);
        ring(b, m, front.add(normal.scale(0.18D)), right, up,
                radius * 0.12D, 0.08D, 1.0F, 0.69F, 0.38F, alpha * 0.88F, spin * 2.0D);
    }

    /** Draws a genuinely thick, oriented cuboid from three local basis vectors. */
    private static void drawOrientedBox(BufferBuilder b, Matrix4f m, Vec3 center,
                                        Vec3 axisA, Vec3 axisB, Vec3 axisC,
                                        double halfA, double halfB, double halfC,
                                        float red, float green, float blue, float alpha) {
        Vec3 a = axisA.normalize().scale(halfA);
        Vec3 bb = axisB.normalize().scale(halfB);
        Vec3 c = axisC.normalize().scale(halfC);
        Vec3[] v = new Vec3[8];
        v[0] = center.subtract(a).subtract(bb).subtract(c);
        v[1] = center.add(a).subtract(bb).subtract(c);
        v[2] = center.add(a).add(bb).subtract(c);
        v[3] = center.subtract(a).add(bb).subtract(c);
        v[4] = center.subtract(a).subtract(bb).add(c);
        v[5] = center.add(a).subtract(bb).add(c);
        v[6] = center.add(a).add(bb).add(c);
        v[7] = center.subtract(a).add(bb).add(c);
        int[][] faces = {{0,2,1, 0,3,2}, {4,5,6, 4,6,7},
                {0,4,7, 0,7,3}, {1,2,6, 1,6,5},
                {0,1,5, 0,5,4}, {3,7,6, 3,6,2}};
        for (int face = 0; face < faces.length; face++) {
            float shade = face == 0 || face == 1 ? 0.92F : (face % 2 == 0 ? 0.72F : 1.0F);
            int[] f = faces[face];
            tri(b, m, v[f[0]], v[f[1]], v[f[2]], red * shade, green * shade, blue * shade, alpha);
            tri(b, m, v[f[3]], v[f[4]], v[f[5]], red * shade, green * shade, blue * shade, alpha);
        }
    }

    @SubscribeEvent
    public static void fogColor(ViewportEvent.ComputeFogColor event) {
        UnlimitedBladeWorksVfx.Effect fx = nearest(event.getCamera().getPosition());
        if (fx == null) return;
        float age = fx.ageTicks();
        float in = smooth(age / 110.0F);
        float out = 1.0F - smooth((age - 520.0F) / 80.0F);
        float strength = Math.min(in, out) * 0.66F;
        float targetR = 0.50F;
        float targetG = 0.19F + 0.035F * (float)Math.sin(age * 0.013D);
        float targetB = 0.15F;
        event.setRed(event.getRed() * (1.0F - strength) + targetR * strength);
        event.setGreen(event.getGreen() * (1.0F - strength) + targetG * strength);
        event.setBlue(event.getBlue() * (1.0F - strength) + targetB * strength);
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        UnlimitedBladeWorksVfx.Effect fx = UnlimitedBladeWorksVfx.active().get(mc.player.getId());
        if (fx == null) return;
        float age = fx.ageTicks();
        float openingPulse = 0.035F * (1.0F - smooth(age / 90.0F));
        float closingPulse = 0.025F * smooth((age - 520.0F) / 80.0F);
        event.setFOV(event.getFOV() * (1.0F - openingPulse + closingPulse));
    }

    @SubscribeEvent
    public static void cameraMotion(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        UnlimitedBladeWorksVfx.Effect fx = UnlimitedBladeWorksVfx.active().get(mc.player.getId());
        if (fx == null) return;
        float age = fx.ageTicks();
        float intro = 0.34F * (1.0F - smooth(age / 32.0F));
        float ambient = 0.045F * (float)Math.sin(age * 0.035D);
        float outro = 0.22F * smooth((age - 520.0F) / 80.0F);
        event.setRoll(event.getRoll() + intro + ambient - outro);
    }

    private static UnlimitedBladeWorksVfx.Effect nearest(Vec3 camera) {
        UnlimitedBladeWorksVfx.Effect nearest = null;
        double best = visibleRangeSq();
        for (UnlimitedBladeWorksVfx.Effect fx : UnlimitedBladeWorksVfx.active().values()) {
            double distance = camera.distanceToSqr(fx.x, fx.y, fx.z);
            if (distance < best) { best = distance; nearest = fx; }
        }
        return nearest;
    }

    private static void ring(BufferBuilder b, Matrix4f m, Vec3 center, Vec3 right, Vec3 up,
                             double radius, double width, float red, float green, float blue,
                             float alpha, double phase) {
        int steps = detail(32, 48, 64);
        for (int i = 0; i < steps; i++) {
            double a0 = Math.PI * 2.0D * i / steps + phase;
            double a1 = Math.PI * 2.0D * (i + 1) / steps + phase;
            Vec3 o0 = center.add(right.scale(Math.cos(a0) * (radius + width)))
                    .add(up.scale(Math.sin(a0) * (radius + width)));
            Vec3 i0 = center.add(right.scale(Math.cos(a0) * (radius - width)))
                    .add(up.scale(Math.sin(a0) * (radius - width)));
            Vec3 o1 = center.add(right.scale(Math.cos(a1) * (radius + width)))
                    .add(up.scale(Math.sin(a1) * (radius + width)));
            Vec3 i1 = center.add(right.scale(Math.cos(a1) * (radius - width)))
                    .add(up.scale(Math.sin(a1) * (radius - width)));
            tri(b, m, o0, i0, i1, red, green, blue, alpha);
            tri(b, m, o0, i1, o1, red, green, blue, alpha);
        }
    }

    private static void disk(BufferBuilder b, Matrix4f m, Vec3 center, Vec3 right, Vec3 up,
                             double radius, float red, float green, float blue, float alpha, double phase) {
        int steps = 48;
        for (int i = 0; i < steps; i++) {
            double a0 = Math.PI * 2.0D * i / steps + phase;
            double a1 = Math.PI * 2.0D * (i + 1) / steps + phase;
            Vec3 p0 = center.add(right.scale(Math.cos(a0) * radius)).add(up.scale(Math.sin(a0) * radius));
            Vec3 p1 = center.add(right.scale(Math.cos(a1) * radius)).add(up.scale(Math.sin(a1) * radius));
            tri(b, m, center, p0, p1, red, green, blue, alpha);
        }
    }

    private static void segment(BufferBuilder b, Matrix4f m, Vec3 start, Vec3 end, double width,
                                float red, float green, float blue, float alpha) {
        Vec3 direction = end.subtract(start);
        if (direction.lengthSqr() < 1.0E-8D) return;
        Vec3 side = direction.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1.0E-7D) side = direction.cross(new Vec3(1, 0, 0));
        side = side.normalize().scale(width);
        tri(b, m, start.add(side), start.subtract(side), end.add(side), red, green, blue, alpha);
        tri(b, m, start.subtract(side), end.subtract(side), end.add(side), red, green, blue, alpha);
    }

    private static void tri(BufferBuilder b, Matrix4f m, Vec3 a, Vec3 c, Vec3 d,
                            float red, float green, float blue, float alpha) {
        vertex(b, m, a, red, green, blue, alpha);
        vertex(b, m, c, red, green, blue, alpha);
        vertex(b, m, d, red, green, blue, alpha);
    }

    private static void vertex(BufferBuilder b, Matrix4f m, Vec3 p,
                               float red, float green, float blue, float alpha) {
        b.vertex(m, (float)p.x, (float)p.y, (float)p.z).color(red, green, blue, alpha).endVertex();
    }

    private static float smooth(float value) {
        float t = Math.max(0.0F, Math.min(1.0F, value));
        return t * t * (3.0F - 2.0F * t);
    }

    private UnlimitedBladeWorksRenderer() {}
}
