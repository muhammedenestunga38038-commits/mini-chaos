package com.example.minichaos.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** The 42 foreground swords: seven silhouettes, lit metal, planted in the ground. Purely decorative. */
final class RealityMarbleSwords {
    static final int COUNT = 42;
    private static final Map<Integer, Planted[]> LAYOUTS = new HashMap<>();

    private static final class Planted {
        double x, z;
        double floor = Double.NaN;
        float yaw, leanX, leanZ, length, width, embed;
        int style;
        float[] mesh; // per quad: 4 corners (xyz, blade-base relative), normal, colour, metal
        int size;
    }

    /** Same layout for every viewer: seeded by the caster's entity id, no two blades closer than 4.5. */
    private static Planted[] layout(int casterId) {
        return LAYOUTS.computeIfAbsent(casterId, id -> {
            Random random = new Random(id * 31L + 7L);
            Planted[] swords = new Planted[COUNT];
            int placed = 0;
            while (placed < COUNT) {
                double radius = 6.0D + Math.pow(random.nextDouble(), 0.7D) * 50.0D;
                double angle = random.nextDouble() * Math.PI * 2.0D;
                double x = Math.cos(angle) * radius, z = Math.sin(angle) * radius;
                boolean crowded = false;
                for (int i = 0; i < placed; i++) {
                    if (Math.hypot(swords[i].x - x, swords[i].z - z) < 4.5D) crowded = true;
                }
                if (crowded) continue;
                Planted s = new Planted();
                s.x = x;
                s.z = z;
                s.style = (placed * 3 + random.nextInt(2)) % 7;
                s.yaw = random.nextFloat() * 6.2832F;
                s.leanX = (float) (random.nextGaussian() * 0.17D);
                s.leanZ = (float) (random.nextGaussian() * 0.17D);
                s.length = 1.9F + random.nextFloat() * 1.8F + (s.style == 2 ? 0.8F : 0.0F);
                s.width = 0.11F + random.nextFloat() * 0.06F;
                s.embed = 0.12F + random.nextFloat() * 0.3F;
                swords[placed++] = s;
            }
            return swords;
        });
    }

    static void clear() {
        LAYOUTS.clear();
    }

    static void render(Iterable<UnlimitedBladeWorksVfx.Effect> effects, Vec3 camera, Matrix4f matrix) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return;
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        try {
            for (UnlimitedBladeWorksVfx.Effect fx : effects) {
                float age = fx.ageTicks();
                Planted[] swords = layout(fx.entityId);
                for (int i = 0; i < COUNT; i++) {
                    Planted s = swords[i];
                    double wx = fx.x + s.x, wz = fx.z + s.z;
                    if (Double.isNaN(s.floor) && level.hasChunk((int) Math.floor(wx) >> 4, (int) Math.floor(wz) >> 4)) {
                        double top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                (int) Math.floor(wx), (int) Math.floor(wz));
                        s.floor = Math.abs(top - fx.y) > 12.0D ? fx.y : top;
                    }
                    double floor = Double.isNaN(s.floor) ? fx.y : s.floor;
                    // Rise out of the ground as the Marble unfolds, sink back as it closes.
                    float up = smooth((age - 6.0F - i * 0.4F) / 18.0F) * (1.0F - smooth((age - 556.0F) / 36.0F));
                    if (up <= 0.001F) continue;
                    if (s.mesh == null) sword(s);
                    emit(buffer, matrix, s, new Vec3(wx, floor - (1.0F - up) * s.length, wz).subtract(camera));
                }
            }
        } finally {
            BufferUploader.drawWithShader(buffer.end());
            RenderSystem.enableCull();
        }
    }

    // Local space: y runs from the buried tip (0) to the pommel.
    private static void sword(Planted s) {
        Matrix3f turn = new Matrix3f().rotateZ(s.leanZ).rotateX(s.leanX).rotateY(s.yaw);
        float blade = s.length * 0.74F, sink = blade * s.embed, w = s.width;
        float[] steel = s.style == 3 ? new float[]{0.62F, 0.62F, 0.68F}
                : s.style == 5 ? new float[]{0.30F, 0.28F, 0.32F} : new float[]{0.52F, 0.50F, 0.54F};
        float[] trim = s.style % 2 == 0 ? new float[]{0.72F, 0.52F, 0.22F} : new float[]{0.24F, 0.22F, 0.26F};
        float[] grip = s.style % 3 == 0 ? new float[]{0.30F, 0.06F, 0.05F} : new float[]{0.16F, 0.10F, 0.08F};

        int segments = 8;
        for (int i = 0; i < segments; i++) {
            float t0 = i / (float) segments, t1 = (i + 1) / (float) segments;
            float half0 = width(s.style, t0) * w, half1 = width(s.style, t1) * w;
            float bend0 = s.style == 3 ? (1 - t0) * (1 - t0) * 0.35F : 0.0F;
            float bend1 = s.style == 3 ? (1 - t1) * (1 - t1) * 0.35F : 0.0F;
            prism(s, turn, t0 * blade - sink, t1 * blade - sink, bend0, bend1, half0, half1, 0.028F, steel, 1.0F);
        }

        float guard = blade - sink, reach = w * (s.style == 2 ? 3.6F : s.style == 4 ? 2.0F : 2.8F);
        for (int side = -1; side <= 1; side += 2) {
            float bendUp = switch (s.style) { case 1 -> 0.16F; case 2 -> -0.14F; case 5 -> 0.26F; default -> 0.0F; };
            bar(s, turn, 0.0F, guard, side * reach, guard + bendUp, 0.06F, trim);
            if (s.style == 6) bar(s, turn, side * reach, guard, side * reach * 0.7F, guard - 0.25F, 0.04F, trim);
        }
        if (s.style == 4) { // cup guard
            prism(s, turn, guard - 0.14F, guard + 0.02F, 0, 0, 0.19F, 0.07F, 0.12F, trim, 0.0F);
        }
        float top = guard + s.length * 0.21F;
        prism(s, turn, guard, top, 0, 0, 0.045F, 0.04F, 0.045F, grip, 0.0F);
        for (int wrap = 1; wrap < 4; wrap++) {
            float y = guard + (top - guard) * wrap / 4.0F;
            prism(s, turn, y, y + 0.035F, 0, 0, 0.058F, 0.058F, 0.058F, trim, 0.0F);
        }
        prism(s, turn, top, top + 0.09F, 0, 0, 0.035F, 0.11F, 0.07F, trim, 0.0F);
        prism(s, turn, top + 0.09F, top + 0.2F, 0, 0, 0.11F, 0.0F, 0.07F, trim, 0.0F);
    }

    /** Blade half-width along its length (0 = buried tip, 1 = guard), per silhouette. */
    private static float width(int style, float t) {
        float tip = Math.min(1.0F, t / 0.18F);
        return tip * switch (style) {
            case 1 -> 0.75F + 0.6F * (float) Math.sin(Math.PI * Math.min(1.0F, t * 1.15F)); // leaf
            case 2 -> 1.55F;                                                              // claymore
            case 3 -> 0.7F;                                                               // curved
            case 4 -> 0.42F;                                                              // rapier
            case 5 -> 1.9F - 1.0F * t;                                                    // falchion
            case 6 -> 1.0F + 0.32F * (float) Math.sin(t * 26.0F);                         // flame blade
            default -> 1.0F;
        };
    }

    /** Diamond (blade) or box-like (fittings) section between two heights. */
    private static void prism(Planted s, Matrix3f turn, float y0, float y1,
                              float bend0, float bend1, float w0, float w1, float depth, float[] colour, float metal) {
        float[][] low = {{bend0 - w0, y0, 0}, {bend0, y0, depth}, {bend0 + w0, y0, 0}, {bend0, y0, -depth}};
        float[][] high = {{bend1 - w1, y1, 0}, {bend1, y1, depth}, {bend1 + w1, y1, 0}, {bend1, y1, -depth}};
        float nx = depth, nz = Math.max(0.02F, (w0 + w1) * 0.5F);
        float[][] normals = {{-nx, 0, nz}, {nx, 0, nz}, {nx, 0, -nz}, {-nx, 0, -nz}};
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            face(s, turn, new float[][]{low[i], low[j], high[j], high[i]}, normals[i], colour, metal);
        }
    }

    private static void bar(Planted s, Matrix3f turn, float x0, float y0,
                            float x1, float y1, float half, float[] colour) {
        for (int side = -1; side <= 1; side += 2) {
            float z = side * half;
            face(s, turn, new float[][]{{x0, y0 - half, z}, {x1, y1 - half * 0.6F, z},
                    {x1, y1 + half * 0.6F, z}, {x0, y0 + half, z}}, new float[]{0, 0, side}, colour, 0.3F);
        }
        face(s, turn, new float[][]{{x0, y0 + half, half}, {x1, y1 + half * 0.6F, half},
                {x1, y1 + half * 0.6F, -half}, {x0, y0 + half, -half}}, new float[]{0, 1, 0}, colour, 0.3F);
    }

    private static final int STRIDE = 19;

    private static void face(Planted s, Matrix3f turn, float[][] q, float[] n, float[] colour, float metal) {
        if (s.mesh == null) s.mesh = new float[STRIDE * 64];
        if (s.size + STRIDE > s.mesh.length) s.mesh = java.util.Arrays.copyOf(s.mesh, s.mesh.length * 2);
        Vector3f v = new Vector3f();
        for (float[] corner : q) {
            v.set(corner[0], corner[1], corner[2]).mul(turn);
            s.mesh[s.size++] = v.x;
            s.mesh[s.size++] = v.y;
            s.mesh[s.size++] = v.z;
        }
        v.set(n[0], n[1], n[2]).normalize().mul(turn);
        s.mesh[s.size++] = v.x;
        s.mesh[s.size++] = v.y;
        s.mesh[s.size++] = v.z;
        for (float c : colour) s.mesh[s.size++] = c;
        s.mesh[s.size++] = metal;
    }

    /** Lights each cached quad once per frame (no allocations) and writes its four corners. */
    private static void emit(BufferBuilder b, Matrix4f m, Planted s, Vec3 base) {
        float[] d = s.mesh;
        float bx = (float) base.x, by = (float) base.y, bz = (float) base.z;
        for (int i = 0; i < s.size; i += STRIDE) {
            float cx = bx + (d[i] + d[i + 6]) * 0.5F, cy = by + (d[i + 1] + d[i + 7]) * 0.5F,
                    cz = bz + (d[i + 2] + d[i + 8]) * 0.5F;
            float length = (float) Math.sqrt(cx * cx + cy * cy + cz * cz) + 1.0E-4F;
            float vx = -cx / length, vy = -cy / length, vz = -cz / length;
            float nx = d[i + 12], ny = d[i + 13], nz = d[i + 14], metal = d[i + 18];
            float facing = nx * vx + ny * vy + nz * vz;
            if (facing < 0) {
                nx = -nx;
                ny = -ny;
                nz = -nz;
                facing = -facing;
            }
            // Low warm sun, red sky rim and a tight highlight: reads as worn steel.
            float diffuse = Math.max(0.0F, nx * -0.47F + ny * 0.56F + nz * -0.68F), nl = 2.0F * diffuse;
            float reflect = Math.max(0.0F, (nl * nx + 0.47F) * vx + (nl * ny - 0.56F) * vy + (nl * nz + 0.68F) * vz);
            float r2 = reflect * reflect, r4 = r2 * r2, r8 = r4 * r4;
            float spec = r8 * r8 * r8 * (0.3F + metal);
            float edge = 1.0F - facing, rim = edge * edge * edge * 0.45F * (0.4F + metal);
            float light = 0.24F + 0.62F * diffuse;
            float fog = 1.0F - (float) Math.exp(-length / 150.0F);
            float red = Math.min(1.0F, mix(d[i + 15] * light + spec * 0.95F + rim * 0.95F, 0.55F, fog));
            float green = Math.min(1.0F, mix(d[i + 16] * light + spec * 0.72F + rim * 0.38F, 0.21F, fog));
            float blue = Math.min(1.0F, mix(d[i + 17] * light + spec * 0.5F + rim * 0.12F, 0.09F, fog));
            for (int k = 0; k < 12; k += 3) {
                b.vertex(m, bx + d[i + k], by + d[i + k + 1], bz + d[i + k + 2]).color(red, green, blue, 1.0F).endVertex();
            }
        }
    }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }

    private static float smooth(float x) {
        float t = Math.max(0.0F, Math.min(1.0F, x));
        return t * t * (3.0F - 2.0F * t);
    }

    private RealityMarbleSwords() {}
}
