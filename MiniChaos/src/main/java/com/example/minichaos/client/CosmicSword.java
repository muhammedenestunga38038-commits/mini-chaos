package com.example.minichaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Deep-space blade drawn around its own origin: grip centred at y = -0.265, tip at +0.6. */
public final class CosmicSword {
    private static final ResourceLocation CORE_WHITE =
            new ResourceLocation("mini_chaos", "textures/misc/orb_core_white.png");

    /** Curved diamond-section blade, winged guard, wrapped grip and energy that climbs the fuller. */
    static void draw(PoseStack pose, MultiBufferSource buffers, float time,
                                        int light, int overlay) {
        pose.mulPose(Axis.ZP.rotationDegrees(-8.0F + (float)Math.sin(time * 0.035F) * 1.2F));
        pose.mulPose(Axis.YP.rotationDegrees(-18.0F));
        pose.scale(0.92F, 0.92F, 0.92F);
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentEmissive(CORE_WHITE));
        int glow = 15728880;
        float pulse = 0.5F + 0.5F * (float)Math.sin(time * 0.12F);

        float[] ys = {-0.095F, -0.03F, 0.08F, 0.20F, 0.31F, 0.40F, 0.48F, 0.54F, 0.60F};
        float[] ws = {0.082F, 0.060F, 0.054F, 0.060F, 0.072F, 0.070F, 0.052F, 0.030F, 0.001F};
        for (int i = 0; i < ys.length - 1; i++) {
            bladeSection(out, pose, ys[i], ys[i + 1], ws[i], ws[i + 1], 0.020F, i == 7 ? 0.002F : 0.019F,
                    10 + (int)(30 * (i / 7.0F)), 6 + i, 30 + i * 9, 255, light, overlay);
            // bright cutting edges
            for (int side = -1; side <= 1; side += 2) {
                edge(out, pose, side * ws[i], ys[i], side * ws[i + 1], ys[i + 1], 0.007F, 130, 185, 255, glow, overlay);
            }
        }
        // stars set deep in the metal, twinkling on both faces
        for (int i = 0; i < 26; i++) {
            float y = -0.06F + ((i * 0.6180339F) % 1.0F) * 0.56F;
            float x = (((i * 0.7548777F) % 1.0F) - 0.5F) * 0.085F;
            float twinkle = 0.5F + 0.5F * (float)Math.sin(time * 0.17F + i * 2.1F);
            float r = 0.0022F + 0.0030F * twinkle * (i % 4 == 0 ? 1.6F : 1.0F);
            drawSwordBox(out, pose, x - r, x + r, -0.023F, 0.023F, y - r, y + r,
                    0.0F, 0.0F, 215, 225, 255, (int)(130 + 120 * twinkle), glow, overlay);
        }

        // white-violet fuller with pulses of energy travelling towards the tip
        bladeSection(out, pose, -0.07F, 0.50F, 0.011F, 0.002F, 0.024F, 0.021F, 186, 120, 255, 255, glow, overlay);
        for (int i = 0; i < 4; i++) {
            float p = (time * 0.022F + i * 0.25F) % 1.0F;
            float y = -0.07F + p * 0.55F, s = (float)Math.sin(p * Math.PI);
            bladeSection(out, pose, y - 0.022F, y, 0.002F, 0.024F * s, 0.022F, 0.030F, 240, 225, 255, 230, glow, overlay);
            bladeSection(out, pose, y, y + 0.022F, 0.024F * s, 0.002F, 0.030F, 0.022F, 240, 225, 255, 230, glow, overlay);
        }

        // swept, winged guard around a glowing star core
        for (int side = -1; side <= 1; side += 2) {
            edge(out, pose, side * 0.03F, -0.115F, side * 0.15F, -0.105F, 0.026F, 44, 28, 92, light, overlay);
            edge(out, pose, side * 0.15F, -0.105F, side * 0.215F, -0.045F, 0.018F, 60, 40, 130, light, overlay);
            edge(out, pose, side * 0.215F, -0.045F, side * 0.225F, 0.025F, 0.008F, 150, 200, 255, glow, overlay);
            edge(out, pose, side * 0.06F, -0.128F, side * 0.14F, -0.165F, 0.010F, 150, 90, 240, glow, overlay);
        }
        float core = 0.030F + 0.006F * pulse;
        drawSwordBox(out, pose, -core, core, -0.045F, 0.045F, -0.115F - core, -0.115F + core,
                0.0F, 0.0F, 215, 190, 255, 255, glow, overlay);

        // grip with alternating wraps, faceted pommel gem
        drawSwordBox(out, pose, -0.030F, 0.030F, -0.028F, 0.028F, -0.385F, -0.145F,
                0.0F, 0.0F, 18, 12, 36, 255, light, overlay);
        for (int i = 0; i < 6; i++) {
            float y = -0.37F + i * 0.038F, lean = (i % 2 == 0) ? 0.018F : -0.018F;
            edge(out, pose, -0.032F, y - lean, 0.032F, y + lean, 0.006F, 96, 60, 180, light, overlay);
        }
        bladeSection(out, pose, -0.475F, -0.43F, 0.004F, 0.060F, 0.004F, 0.045F, 70, 45, 140, 255, light, overlay);
        bladeSection(out, pose, -0.43F, -0.385F, 0.060F, 0.030F, 0.045F, 0.030F, 120, 190, 255, 255, glow, overlay);

        // cosmic motes orbiting the blade
        for (int i = 0; i < 9; i++) {
            float a = time * 0.07F + i * 2.4F, y = -0.05F + ((i * 0.113F + time * 0.004F) % 0.62F);
            float x = (float)Math.cos(a) * 0.12F, z = (float)Math.sin(a) * 0.12F, r = 0.006F + 0.004F * (i % 3);
            drawSwordBox(out, pose, x - r, x + r, z - r, z + r, y - r, y + r,
                    0.0F, 0.0F, 190, 215, 255, 220, glow, overlay);
        }
    }

    private static void bladeSection(VertexConsumer out, PoseStack pose, float y0, float y1, float w0, float w1,
                                     float t0, float t1, int r, int g, int b, int a, int light, int overlay) {
        float[][] low = {{-w0, y0, 0}, {0, y0, t0}, {w0, y0, 0}, {0, y0, -t0}};
        float[][] high = {{-w1, y1, 0}, {0, y1, t1}, {w1, y1, 0}, {0, y1, -t1}};
        float[][] normals = {{-0.5F, 0, 0.87F}, {0.5F, 0, 0.87F}, {0.5F, 0, -0.87F}, {-0.5F, 0, -0.87F}};
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            swordQuad(out, pose, new float[][]{low[i], low[j], high[j], high[i]}, normals[i], r, g, b, a, light, overlay);
        }
    }

    /** Thick ribbon between two points in the sword's flat plane, visible from both faces. */
    private static void edge(VertexConsumer out, PoseStack pose, float x0, float y0, float x1, float y1, float half,
                             int r, int g, int b, int light, int overlay) {
        float dx = x1 - x0, dy = y1 - y0, length = (float)Math.sqrt(dx * dx + dy * dy);
        if (length < 1.0E-5F) return;
        float px = -dy / length * half, py = dx / length * half;
        for (int side = -1; side <= 1; side += 2) {
            float z = side * Math.max(0.006F, half);
            swordQuad(out, pose, new float[][]{{x0 - px, y0 - py, z}, {x1 - px, y1 - py, z},
                    {x1 + px, y1 + py, z}, {x0 + px, y0 + py, z}}, new float[]{0, 0, side}, r, g, b, 255, light, overlay);
        }
    }

    private static void swordQuad(VertexConsumer out, PoseStack pose, float[][] q, float[] n,
                                  int r, int g, int b, int a, int light, int overlay) {
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        for (int k = 0; k < 4; k++) {
            out.vertex(matrix, q[k][0], q[k][1], q[k][2]).color(r, g, b, a)
                    .uv((k == 1 || k == 2) ? 1 : 0, k >= 2 ? 1 : 0).overlayCoords(overlay).uv2(light)
                    .normal(normal, n[0], n[1], n[2]).endVertex();
        }
    }

    private static void drawSwordBox(VertexConsumer out, PoseStack pose,
                                     float x0, float x1, float z0, float z1,
                                     float y0, float y1, float hx, float hz,
                                     int r, int g, int b, int a, int light, int overlay) {
        float[][] v = {{x0,y0,z0},{x1,y0,z0},{x1,y1,z0},{x0,y1,z0},
                {x0,y0,z1},{x1,y0,z1},{x1,y1,z1},{x0,y1,z1}};
        int[][] faces = {{0,1,2,3},{5,4,7,6},{4,0,3,7},{1,5,6,2},{3,2,6,7},{4,5,1,0}};
        float[][] normals = {{0,0,-1},{0,0,1},{-1,0,0},{1,0,0},{0,1,0},{0,-1,0}};
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        for (int f=0; f<faces.length; f++) {
            for (int j=0; j<4; j++) {
                float[] q=v[faces[f][j]];
                out.vertex(matrix,q[0],q[1],q[2]).color(r,g,b,a)
                        .uv((j==1||j==2)?1:0,(j>=2)?1:0).overlayCoords(overlay).uv2(light)
                        .normal(normal,normals[f][0],normals[f][1],normals[f][2]).endVertex();
            }
        }
    }

    private CosmicSword() {}
}
