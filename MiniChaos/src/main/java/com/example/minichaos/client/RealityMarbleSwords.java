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
                    float up = smooth((age - 50.0F - i) / 36.0F) * (1.0F - smooth((age - 556.0F) / 36.0F));
                    if (up <= 0.001F) continue;
                    Vec3 base = new Vec3(wx, floor - (1.0F - up) * s.length, wz).subtract(camera);
                    sword(buffer, matrix, base, s);
                }
            }
        } finally {
            BufferUploader.drawWithShader(buffer.end());
            RenderSystem.enableCull();
        }
    }

    // Local space: y runs from the buried tip (0) to the pommel.
    private static void sword(BufferBuilder b, Matrix4f m, Vec3 base, Planted s) {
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
            prism(b, m, base, turn, t0 * blade - sink, t1 * blade - sink, bend0, bend1, half0, half1, 0.028F, steel, 1.0F);
        }

        float guard = blade - sink, reach = w * (s.style == 2 ? 3.6F : s.style == 4 ? 2.0F : 2.8F);
        for (int side = -1; side <= 1; side += 2) {
            float bendUp = switch (s.style) { case 1 -> 0.16F; case 2 -> -0.14F; case 5 -> 0.26F; default -> 0.0F; };
            bar(b, m, base, turn, 0.0F, guard, side * reach, guard + bendUp, 0.06F, trim);
            if (s.style == 6) bar(b, m, base, turn, side * reach, guard, side * reach * 0.7F, guard - 0.25F, 0.04F, trim);
        }
        if (s.style == 4) { // cup guard
            prism(b, m, base, turn, guard - 0.14F, guard + 0.02F, 0, 0, 0.19F, 0.07F, 0.12F, trim, 0.0F);
        }
        float top = guard + s.length * 0.21F;
        prism(b, m, base, turn, guard, top, 0, 0, 0.045F, 0.04F, 0.045F, grip, 0.0F);
        for (int wrap = 1; wrap < 4; wrap++) {
            float y = guard + (top - guard) * wrap / 4.0F;
            prism(b, m, base, turn, y, y + 0.035F, 0, 0, 0.058F, 0.058F, 0.058F, trim, 0.0F);
        }
        prism(b, m, base, turn, top, top + 0.09F, 0, 0, 0.035F, 0.11F, 0.07F, trim, 0.0F);
        prism(b, m, base, turn, top + 0.09F, top + 0.2F, 0, 0, 0.11F, 0.0F, 0.07F, trim, 0.0F);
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
    private static void prism(BufferBuilder b, Matrix4f m, Vec3 base, Matrix3f turn, float y0, float y1,
                              float bend0, float bend1, float w0, float w1, float depth, float[] colour, float metal) {
        float[][] low = {{bend0 - w0, y0, 0}, {bend0, y0, depth}, {bend0 + w0, y0, 0}, {bend0, y0, -depth}};
        float[][] high = {{bend1 - w1, y1, 0}, {bend1, y1, depth}, {bend1 + w1, y1, 0}, {bend1, y1, -depth}};
        float nx = depth, nz = Math.max(0.02F, (w0 + w1) * 0.5F);
        float[][] normals = {{-nx, 0, nz}, {nx, 0, nz}, {nx, 0, -nz}, {-nx, 0, -nz}};
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            face(b, m, base, turn, new float[][]{low[i], low[j], high[j], high[i]}, normals[i], colour, metal);
        }
    }

    private static void bar(BufferBuilder b, Matrix4f m, Vec3 base, Matrix3f turn, float x0, float y0,
                            float x1, float y1, float half, float[] colour) {
        for (int side = -1; side <= 1; side += 2) {
            float z = side * half;
            face(b, m, base, turn, new float[][]{{x0, y0 - half, z}, {x1, y1 - half * 0.6F, z},
                    {x1, y1 + half * 0.6F, z}, {x0, y0 + half, z}}, new float[]{0, 0, side}, colour, 0.3F);
        }
        face(b, m, base, turn, new float[][]{{x0, y0 + half, half}, {x1, y1 + half * 0.6F, half},
                {x1, y1 + half * 0.6F, -half}, {x0, y0 + half, -half}}, new float[]{0, 1, 0}, colour, 0.3F);
    }

    private static void face(BufferBuilder b, Matrix4f m, Vec3 base, Matrix3f turn, float[][] q, float[] n,
                             float[] colour, float metal) {
        Vector3f normal = new Vector3f(n[0], n[1], n[2]).normalize().mul(turn);
        Vector3f point = new Vector3f();
        for (float[] corner : q) {
            point.set(corner[0], corner[1], corner[2]).mul(turn).add((float) base.x, (float) base.y, (float) base.z);
            Vector3f view = new Vector3f(point).negate().normalize();
            if (normal.dot(view) < 0) normal.negate();
            // Low warm sun, red sky rim and a tight highlight: reads as worn steel.
            float diffuse = Math.max(0.0F, normal.x * -0.47F + normal.y * 0.56F + normal.z * -0.68F);
            float nl = 2.0F * diffuse;
            float rx = nl * normal.x + 0.47F, ry = nl * normal.y - 0.56F, rz = nl * normal.z + 0.68F;
            float spec = (float) Math.pow(Math.max(0.0F, rx * view.x + ry * view.y + rz * view.z), 24.0D) * (0.3F + metal);
            float rim = (float) Math.pow(1.0F - Math.abs(normal.dot(view)), 3.0D) * 0.45F * (0.4F + metal);
            float light = 0.24F + 0.62F * diffuse;
            float fog = 1.0F - (float) Math.exp(-point.length() / 150.0F);
            float r = mix(colour[0] * light + spec * 0.95F + rim * 0.95F, 0.55F, fog);
            float g = mix(colour[1] * light + spec * 0.72F + rim * 0.38F, 0.21F, fog);
            float bl = mix(colour[2] * light + spec * 0.5F + rim * 0.12F, 0.09F, fog);
            b.vertex(m, point.x, point.y, point.z).color(Math.min(1.0F, r), Math.min(1.0F, g), Math.min(1.0F, bl), 1.0F)
                    .endVertex();
        }
    }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }

    private static float smooth(float x) {
        float t = Math.max(0.0F, Math.min(1.0F, x));
        return t * t * (3.0F - 2.0F * t);
    }

    private RealityMarbleSwords() {}
}
