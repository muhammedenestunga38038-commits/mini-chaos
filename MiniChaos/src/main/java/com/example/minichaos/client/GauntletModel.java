package com.example.minichaos.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Armoured cosmic gauntlet built from the generated box list; quads are computed once. */
final class GauntletModel {
    private static final ResourceLocation WHITE = new ResourceLocation("mini_chaos", "textures/misc/orb_core_white.png");
    private static final int FULL_BRIGHT = 0xF000F0;

    private record Quad(float[] corners, float nx, float ny, float nz, int r, int g, int b, int kind) {}
    private record Ring(float y, float radius, float tube, float tilt, float spin) {}

    static final GauntletModel GAUNTLET = new GauntletModel("gauntlet");
    static final GauntletModel PHOENIX_SWORD = new GauntletModel("phoenix_sword");

    private final String name;
    private List<Quad> quads;
    private final List<Ring> RINGS = new ArrayList<>();

    private GauntletModel(String name) {
        this.name = name;
    }

    private void load() {
        if (quads != null) return;
        quads = new ArrayList<>();
        ResourceLocation id = new ResourceLocation("mini_chaos", "geometry/" + name + ".json");
        try (Reader reader = Minecraft.getInstance().getResourceManager().getResourceOrThrow(id).openAsReader()) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            Map<String, JsonElement> palette = root.getAsJsonObject("palette").asMap();
            for (JsonElement element : root.getAsJsonArray("boxes")) addBox(element.getAsJsonObject(), palette);
            for (JsonElement element : root.getAsJsonArray("rings")) {
                JsonObject o = element.getAsJsonObject();
                RINGS.add(new Ring(o.get("y").getAsFloat(), o.get("radius").getAsFloat(), o.get("tube").getAsFloat(),
                        o.get("tilt").getAsFloat(), o.get("spin").getAsFloat()));
            }
        } catch (Exception ex) {
            LogUtils.getLogger().error("Unable to load the gauntlet geometry", ex);
        }
    }

    private void addBox(JsonObject o, Map<String, JsonElement> palette) {
        JsonArray b = o.getAsJsonArray("b"), p = o.getAsJsonArray("p");
        JsonArray colour = palette.get(o.get("c").getAsString()).getAsJsonArray();
        float rz = (float) Math.toRadians(o.get("rz").getAsFloat()), rx = (float) Math.toRadians(o.get("rx").getAsFloat());
        Vector3f pivot = new Vector3f(p.get(0).getAsFloat(), p.get(1).getAsFloat(), p.get(2).getAsFloat());
        Vector3f[] c = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            c[i] = new Vector3f(b.get((i & 4) == 0 ? 0 : 3).getAsFloat(), b.get((i & 2) == 0 ? 1 : 4).getAsFloat(),
                    b.get((i & 1) == 0 ? 2 : 5).getAsFloat()).sub(pivot).rotateZ(rz).rotateX(rx).add(pivot);
        }
        int[][] faces = {{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};
        for (int[] f : faces) {
            float[] corners = new float[12];
            for (int k = 0; k < 4; k++) {
                corners[k * 3] = c[f[k]].x;
                corners[k * 3 + 1] = c[f[k]].y;
                corners[k * 3 + 2] = c[f[k]].z;
            }
            Vector3f normal = new Vector3f(c[f[1]]).sub(c[f[0]]).cross(new Vector3f(c[f[3]]).sub(c[f[0]])).normalize();
            quads.add(new Quad(corners, normal.x, normal.y, normal.z, colour.get(0).getAsInt(),
                    colour.get(1).getAsInt(), colour.get(2).getAsInt(), colour.get(3).getAsInt()));
        }
    }

    /**
     * Draws in pixel units around the end of the arm (+y towards the fingers, -x outwards on the right).
     *
     * @param coreRgb colour of the palm core and energy accents for the selected technique
     */
    void render(PoseStack pose, MultiBufferSource buffers, int light, boolean left, int coreRgb, float time) {
        load();
        pose.pushPose();
        pose.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float mirror = left ? -1.0F : 1.0F;
        int cr = coreRgb >> 16 & 255, cg = coreRgb >> 8 & 255, cb = coreRgb & 255;

        VertexConsumer armour = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        for (Quad q : quads) {
            if (q.kind == 0) quad(armour, m, n, q, mirror, q.r, q.g, q.b, light);
        }
        VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        float pulse = 0.85F + 0.15F * (float) Math.sin(time * 0.14F);
        for (Quad q : quads) {
            if (q.kind == 1) {
                quad(glow, m, n, q, mirror, (int) (q.r * pulse), (int) (q.g * pulse), (int) (q.b * pulse), FULL_BRIGHT);
            } else if (q.kind == 2) {
                quad(glow, m, n, q, mirror, (cr + 255) / 2, (cg + 255) / 2, (cb + 255) / 2, FULL_BRIGHT);
            }
        }
        for (Ring ring : RINGS) ring(glow, m, n, ring, mirror, time, (cr + 190) / 2, (cg + 140) / 2, (cb + 255) / 2);
        pose.popPose();
    }

    private static void quad(VertexConsumer out, Matrix4f m, Matrix3f n, Quad q, float mirror,
                             int r, int g, int b, int light) {
        for (int k = 0; k < 4; k++) {
            out.vertex(m, q.corners[k * 3] * mirror, q.corners[k * 3 + 1], q.corners[k * 3 + 2])
                    .color(r, g, b, 255).uv((k == 1 || k == 2) ? 1.0F : 0.0F, k >= 2 ? 1.0F : 0.0F)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                    .normal(n, q.nx * mirror, q.ny, q.nz).endVertex();
        }
    }

    private static void ring(VertexConsumer out, Matrix4f m, Matrix3f n, Ring ring, float mirror, float time,
                             int r, int g, int b) {
        float tilt = (float) Math.toRadians(ring.tilt + Math.sin(time * 0.05F) * 5.0F);
        float spin = time * ring.spin * 0.02F;
        int segments = 36;
        Vector3f p = new Vector3f();
        for (int i = 0; i < segments; i++) {
            float a0 = spin + i * 6.2832F / segments, a1 = spin + (i + 1) * 6.2832F / segments;
            float[][] corners = {{a0, -ring.tube}, {a1, -ring.tube}, {a1, ring.tube}, {a0, ring.tube}};
            // a brighter arc travels round the ring
            int alpha = 150 + (int) (105 * Math.max(0.0D, Math.cos(i * 6.2832F / segments)));
            for (float[] c : corners) {
                p.set((float) Math.cos(c[0]) * ring.radius, c[1], (float) Math.sin(c[0]) * ring.radius).rotateZ(tilt);
                out.vertex(m, p.x * mirror, p.y + ring.y, p.z).color(r, g, b, alpha).uv(0.0F, 0.0F)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(FULL_BRIGHT).normal(n, 0.0F, 1.0F, 0.0F)
                        .endVertex();
            }
        }
    }

    /** Ring of light that travels along a weapon while it materialises or dissolves (pixel units). */
    static void halo(PoseStack pose, MultiBufferSource buffers, float y, float radius, int rgb, float time) {
        pose.pushPose();
        pose.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        VertexConsumer glow = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        ring(glow, pose.last().pose(), pose.last().normal(), new Ring(y, radius, 0.28F, 0.0F, 9.0F), 1.0F, time,
                rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255);
        ring(glow, pose.last().pose(), pose.last().normal(), new Ring(y - 1.1F, radius * 0.7F, 0.14F, 20.0F, -12.0F),
                1.0F, time, 255, 240, 220);
        pose.popPose();
    }
}
