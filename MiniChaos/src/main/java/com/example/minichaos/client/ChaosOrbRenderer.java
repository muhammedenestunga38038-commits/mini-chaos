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

/**
 * Dynamic 3D Chaos Orb renderer.
 * Uses a textured UV sphere, a luminous inner core, two animated torus rings,
 * surface energy filaments and orbiting crystal shards. No external renderer library is required.
 */
public final class ChaosOrbRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation SHELL_TEXTURE =
            new ResourceLocation("mini_chaos", "textures/item/chaos_orb_crystal.png");

    private static final ResourceLocation CORE_WHITE =
            new ResourceLocation("mini_chaos", "textures/misc/orb_core_white.png");
    private static final ResourceLocation DETAIL_WHITE =
            new ResourceLocation("mini_chaos", "textures/misc/orb_detail_white.png");
    private static final int LIGHT = 0xF000F0;
    private static final int OVERLAY = 0;

    public ChaosOrbRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet models) {
        super(dispatcher, models);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext,
                             PoseStack poseStack, MultiBufferSource buffers,
                             int packedLight, int packedOverlay) {
        Minecraft minecraft = Minecraft.getInstance();
        double clock = minecraft.level == null
                ? System.nanoTime() * 1.0E-9 * 20.0
                : minecraft.level.getGameTime() + minecraft.getFrameTime();
        float time = (float) clock;
        float pulse = 0.92F + 0.08F * (float) Math.sin(time * 0.11F);
        float bob = (float) Math.sin(time * 0.075F) * 0.012F;

        poseStack.pushPose();
        // BEWLR geometry is authored in a centered 0..1 item coordinate system.
        poseStack.translate(0.5D, 0.5D + bob, 0.5D);

        // Give the inventory icon a slightly larger presentation while retaining the
        // hand/ground scales supplied by the item's display transforms.
        if (displayContext == ItemDisplayContext.GUI || displayContext == ItemDisplayContext.FIXED) {
            poseStack.scale(1.08F, 1.08F, 1.08F);
        } else if (displayContext == ItemDisplayContext.GROUND) {
            poseStack.scale(0.92F, 0.92F, 0.92F);
        }

        // Cosmic Atomic temporarily transforms the held Chaos Orb into Shadow's
        // signature dark-violet sword silhouette. The server-synced AtomicVfx
        // timeline makes the form visible to every client rendering the caster.
        if (isAtomicSwordForm(stack, minecraft)) {
            drawAtomicSword(poseStack, buffers, time, packedLight, packedOverlay);
            poseStack.popPose();
            return;
        }

        poseStack.mulPose(Axis.YP.rotationDegrees(time * 1.15F));
        poseStack.mulPose(Axis.XP.rotationDegrees((float) Math.sin(time * 0.027F) * 4.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees((float) Math.cos(time * 0.031F) * 2.5F));

        // Deep glowing heart first, so it shows subtly through the translucent crystal shell.
        boolean guiQuality = displayContext == ItemDisplayContext.GUI || displayContext == ItemDisplayContext.FIXED;
        VertexConsumer coreGlow = buffers.getBuffer(RenderType.entityTranslucentEmissive(CORE_WHITE));
        drawColorSphere(coreGlow, poseStack, 0.205F, 12, 22,
                new int[]{42, 8, 115}, new int[]{174, 45, 255}, pulse);
        drawColorSphere(coreGlow, poseStack, 0.125F, 10, 18,
                new int[]{120, 35, 235}, new int[]{255, 112, 255}, pulse);
        drawColorSphere(coreGlow, poseStack, 0.064F, 8, 16,
                new int[]{210, 150, 255}, new int[]{255, 246, 255}, pulse);

        // Main crystal shell: real sphere mesh, not a flat item sprite or stacked cuboids.
        VertexConsumer shell = buffers.getBuffer(RenderType.entityTranslucentEmissive(SHELL_TEXTURE));
        drawTexturedSphere(shell, poseStack, 0.355F,
                guiQuality ? 24 : 19, guiQuality ? 40 : 32,
                packedLight, packedOverlay, 226, time);

        // All foreground details use a separate render batch so the shell cannot cover the rings.
        VertexConsumer details = buffers.getBuffer(RenderType.entityTranslucentEmissive(DETAIL_WHITE));
        drawSurfaceShards(details, poseStack, time);

        // Two independently rotating, volumetric energy rings.
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(time * 2.1F));
        drawTorus(details, poseStack, 0.455F, 0.0105F, guiQuality ? 64 : 48, guiQuality ? 8 : 6, time, 0);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(67.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(-time * 1.65F + 42.0F));
        drawTorus(details, poseStack, 0.495F, 0.0080F, guiQuality ? 64 : 48, guiQuality ? 7 : 5, time, 1);
        poseStack.popPose();

        // Three pulsing filaments crawl over the orb surface like living lightning veins.
        drawSurfaceFilaments(details, poseStack, time);

        // Six small crystals orbit outside the rings at different heights and speeds.
        drawOrbitingCrystals(details, poseStack, time);

        // A few tiny energy motes add depth without creating a particle-system load.
        drawOrbitMotes(details, poseStack, time);

        poseStack.popPose();
    }

    private static boolean isAtomicSwordForm(ItemStack stack, Minecraft minecraft) {
        if (minecraft.level == null || stack.isEmpty()) return false;
        // Selected in the menu (or just cast): the local player's orb is already the sword.
        if (ClientAbilityState.isAtomicReady() && minecraft.player != null
                && minecraft.player.getMainHandItem() == stack) return true;
        for (java.util.Map.Entry<Integer, AtomicVfx.Effect> entry : AtomicVfx.active().entrySet()) {
            net.minecraft.world.entity.Entity entity = minecraft.level.getEntity(entry.getKey());
            if (entity instanceof net.minecraft.world.entity.player.Player player
                    && (player.getMainHandItem() == stack || player.getOffhandItem() == stack)) {
                return true;
            }
        }
        return false;
    }

    /** Curved diamond-section blade, winged guard, wrapped grip and energy that climbs the fuller. */
    private static void drawAtomicSword(PoseStack pose, MultiBufferSource buffers, float time,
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
                    26, 14, 58, 255, light, overlay);
            // bright cutting edges
            for (int side = -1; side <= 1; side += 2) {
                edge(out, pose, side * ws[i], ys[i], side * ws[i + 1], ys[i + 1], 0.007F, 130, 185, 255, glow, overlay);
            }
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

    private static void drawTexturedSphere(VertexConsumer out, PoseStack pose, float radius,
                                           int latitudes, int longitudes, int light, int overlay,
                                           int alpha, float time) {
        Matrix4f matrix = pose.last().pose();
        Matrix3f normalMatrix = pose.last().normal();
        float scroll = (time * 0.0018F) % 1.0F;
        for (int lat = 0; lat < latitudes; lat++) {
            float v0 = lat / (float) latitudes;
            float v1 = (lat + 1) / (float) latitudes;
            float phi0 = (float) (-Math.PI * 0.5 + Math.PI * v0);
            float phi1 = (float) (-Math.PI * 0.5 + Math.PI * v1);
            for (int lon = 0; lon < longitudes; lon++) {
                float u0 = lon / (float) longitudes;
                float u1 = (lon + 1) / (float) longitudes;
                float theta0 = (float) (Math.PI * 2.0 * u0);
                float theta1 = (float) (Math.PI * 2.0 * u1);
                emitSphereVertex(out, matrix, normalMatrix, radius, phi0, theta0, (u0 + scroll) % 1.0F, 1.0F - v0, light, overlay, alpha);
                emitSphereVertex(out, matrix, normalMatrix, radius, phi1, theta0, (u0 + scroll) % 1.0F, 1.0F - v1, light, overlay, alpha);
                emitSphereVertex(out, matrix, normalMatrix, radius, phi1, theta1, (u1 + scroll) % 1.0F, 1.0F - v1, light, overlay, alpha);
                emitSphereVertex(out, matrix, normalMatrix, radius, phi0, theta1, (u1 + scroll) % 1.0F, 1.0F - v0, light, overlay, alpha);
            }
        }
    }

    private static void emitSphereVertex(VertexConsumer out, Matrix4f matrix, Matrix3f normalMatrix,
                                         float radius, float latitude, float longitude,
                                         float u, float v, int light, int overlay, int alpha) {
        float nx = (float) (Math.cos(latitude) * Math.sin(longitude));
        float ny = (float) Math.sin(latitude);
        float nz = (float) (Math.cos(latitude) * Math.cos(longitude));
        out.vertex(matrix, nx * radius, ny * radius, nz * radius)
                .color(255, 255, 255, alpha)
                .uv(u, v)
                .overlayCoords(overlay)
                .uv2(light)
                .normal(normalMatrix, nx, ny, nz)
                .endVertex();
    }

    private static void drawColorSphere(VertexConsumer out, PoseStack pose, float radius,
                                        int latitudes, int longitudes, int[] inner, int[] outer, float pulse) {
        Matrix4f matrix = pose.last().pose();
        for (int lat = 0; lat < latitudes; lat++) {
            float v0 = lat / (float) latitudes;
            float v1 = (lat + 1) / (float) latitudes;
            float p0 = (float) (-Math.PI * 0.5 + Math.PI * v0);
            float p1 = (float) (-Math.PI * 0.5 + Math.PI * v1);
            for (int lon = 0; lon < longitudes; lon++) {
                float t0 = (float) (Math.PI * 2.0 * lon / longitudes);
                float t1 = (float) (Math.PI * 2.0 * (lon + 1) / longitudes);
                emitColoredSphereVertex(out, matrix, radius, p0, t0, inner, outer, pulse);
                emitColoredSphereVertex(out, matrix, radius, p1, t0, inner, outer, pulse);
                emitColoredSphereVertex(out, matrix, radius, p1, t1, inner, outer, pulse);
                emitColoredSphereVertex(out, matrix, radius, p0, t1, inner, outer, pulse);
            }
        }
    }

    private static void emitColoredSphereVertex(VertexConsumer out, Matrix4f matrix, float radius,
                                                float latitude, float longitude, int[] inner, int[] outer,
                                                float pulse) {
        float nx = (float) (Math.cos(latitude) * Math.sin(longitude));
        float ny = (float) Math.sin(latitude);
        float nz = (float) (Math.cos(latitude) * Math.cos(longitude));
        float blend = 0.30F + 0.70F * (float) Math.pow(Math.max(0.0F, 1.0F - Math.abs(ny)), 1.8);
        int r = mix(inner[0], outer[0], blend);
        int g = mix(inner[1], outer[1], blend);
        int b = mix(inner[2], outer[2], blend);
        int alpha = (int) (225.0F * pulse);
        out.vertex(matrix, nx * radius, ny * radius, nz * radius)
                .color(r, g, b, alpha).uv(0.5F, 0.5F).overlayCoords(OVERLAY)
                .uv2(LIGHT).normal(nx, ny, nz).endVertex();
    }

    private static void drawTorus(VertexConsumer out, PoseStack pose, float majorRadius, float tubeRadius,
                                  int segments, int tubeSegments, float time, int style) {
        Matrix4f matrix = pose.last().pose();
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (Math.PI * 2.0 * i / segments);
            float a1 = (float) (Math.PI * 2.0 * (i + 1) / segments);
            for (int j = 0; j < tubeSegments; j++) {
                float b0 = (float) (Math.PI * 2.0 * j / tubeSegments);
                float b1 = (float) (Math.PI * 2.0 * (j + 1) / tubeSegments);
                float[] p0 = torusPoint(majorRadius, tubeRadius, a0, b0);
                float[] p1 = torusPoint(majorRadius, tubeRadius, a1, b0);
                float[] p2 = torusPoint(majorRadius, tubeRadius, a1, b1);
                float[] p3 = torusPoint(majorRadius, tubeRadius, a0, b1);
                float pulse = 0.72F + 0.28F * (float) Math.sin(time * 0.12F + i * 0.16F + style);
                int[] color = style == 0
                        ? new int[]{145, 50, 255}
                        : new int[]{205, 92, 255};
                int alpha = (int) (210 * pulse);
                quad(out, matrix, p0, p1, p2, p3, color[0], color[1], color[2], alpha);
            }
        }
    }

    private static float[] torusPoint(float major, float tube, float angle, float around) {
        float ca = (float) Math.cos(angle);
        float sa = (float) Math.sin(angle);
        float cb = (float) Math.cos(around);
        float sb = (float) Math.sin(around);
        float radial = major + tube * cb;
        return new float[]{radial * ca, tube * sb, radial * sa};
    }

    private static void drawSurfaceShards(VertexConsumer out, PoseStack pose, float time) {
        Matrix4f matrix = pose.last().pose();
        final int count = 14;
        for (int i = 0; i < count; i++) {
            // Fibonacci distribution keeps the faceted shell balanced from every view.
            double y = 1.0 - 2.0 * (i + 0.5) / count;
            double ring = Math.sqrt(Math.max(0.0, 1.0 - y * y));
            double angle = i * 2.399963229728653;
            float nx = (float) (Math.cos(angle) * ring);
            float ny = (float) y;
            float nz = (float) (Math.sin(angle) * ring);
            float spin = (float) Math.sin(time * 0.06F + i * 1.7F) * 0.035F;
            float cx = nx * 0.336F;
            float cy = ny * 0.336F;
            float cz = nz * 0.336F;
            float tx = -nz;
            float ty = 0.0F;
            float tz = nx;
            float tl = (float) Math.sqrt(tx * tx + tz * tz);
            if (tl < 0.001F) { tx = 1.0F; tz = 0.0F; tl = 1.0F; }
            tx /= tl;
            tz /= tl;
            float bx = ny * tz;
            float by = nz * tx - nx * tz;
            float bz = -ny * tx;
            float width = 0.036F + (i % 3) * 0.006F;
            float height = 0.060F + (i % 4) * 0.009F + spin;
            float[] tip = {cx + nx * height, cy + ny * height, cz + nz * height};
            float[] a = {cx + tx * width, cy + ty * width, cz + tz * width};
            float[] b = {cx - tx * width + bx * width * 0.35F,
                    cy - ty * width + by * width * 0.35F,
                    cz - tz * width + bz * width * 0.35F};
            float[] c = {cx - bx * width, cy - by * width, cz - bz * width};
            int shade = i % 3;
            int r = shade == 0 ? 92 : shade == 1 ? 132 : 168;
            int g = shade == 0 ? 28 : shade == 1 ? 42 : 62;
            int bl = shade == 0 ? 190 : shade == 1 ? 238 : 255;
            triangle(out, matrix, tip, a, b, r, g, bl, 245);
            triangle(out, matrix, tip, b, c, r + 22, g + 12, Math.min(255, bl + 8), 238);
            triangle(out, matrix, tip, c, a, Math.max(0, r - 26), g, bl, 242);
        }
    }

    private static void drawSurfaceFilaments(VertexConsumer out, PoseStack pose, float time) {
        Matrix4f matrix = pose.last().pose();
        for (int strand = 0; strand < 4; strand++) {
            float phase = time * (0.035F + strand * 0.004F) + strand * 1.57F;
            float previousX = 0, previousY = 0, previousZ = 0;
            float previousSideX = 0, previousSideY = 0, previousSideZ = 0;
            for (int i = 0; i <= 44; i++) {
                float f = i / 44.0F;
                float lon = phase + f * (float) (Math.PI * 2.0 * 1.45);
                float lat = (float) Math.sin(f * Math.PI * 2.0 + strand * 1.15F) * 0.78F;
                float radius = 0.360F;
                float x = (float) (Math.cos(lat) * Math.sin(lon)) * radius;
                float y = (float) Math.sin(lat) * radius;
                float z = (float) (Math.cos(lat) * Math.cos(lon)) * radius;
                float sideX = (float) Math.cos(lon) * 0.006F;
                float sideY = (float) Math.cos(f * Math.PI * 2.0 + strand) * 0.003F;
                float sideZ = (float) -Math.sin(lon) * 0.006F;
                if (i > 0) {
                    float[] p0 = {previousX - previousSideX, previousY - previousSideY, previousZ - previousSideZ};
                    float[] p1 = {previousX + previousSideX, previousY + previousSideY, previousZ + previousSideZ};
                    float[] p2 = {x + sideX, y + sideY, z + sideZ};
                    float[] p3 = {x - sideX, y - sideY, z - sideZ};
                    float pulse = 0.72F + 0.28F * (float) Math.sin(time * 0.20F + i * 0.35F + strand);
                    int white = (int) (175 + pulse * 80);
                    quad(out, matrix, p0, p1, p2, p3,
                            150 + strand * 18, 48 + strand * 8, white, (int) (215 * pulse));
                }
                previousX = x; previousY = y; previousZ = z;
                previousSideX = sideX; previousSideY = sideY; previousSideZ = sideZ;
            }
        }
    }

    private static void drawOrbitingCrystals(VertexConsumer out, PoseStack pose, float time) {
        Matrix4f matrix = pose.last().pose();
        for (int i = 0; i < 6; i++) {
            float angle = time * (0.035F + (i % 2) * 0.012F) + i * (float) (Math.PI * 2.0 / 6.0);
            float y = (float) Math.sin(angle * 1.7F + i) * 0.25F;
            float radius = 0.475F + (float) Math.sin(time * 0.09F + i) * 0.018F;
            float x = (float) Math.cos(angle) * radius;
            float z = (float) Math.sin(angle) * radius;
            float size = 0.026F + (i % 3) * 0.006F;
            float[] tip = {x * 1.10F, y + size * 2.5F, z * 1.10F};
            float[] bottom = {x * 0.94F, y - size * 1.5F, z * 0.94F};
            float[] a = {x + size, y, z};
            float[] b = {x, y, z + size};
            float[] c = {x - size, y, z};
            float[] d = {x, y, z - size};
            int pulse = (int) (190 + 65 * (0.5 + 0.5 * Math.sin(time * 0.13F + i)));
            triangle(out, matrix, tip, a, b, 185, 104, 255, pulse);
            triangle(out, matrix, tip, b, c, 126, 52, 245, pulse);
            triangle(out, matrix, tip, c, d, 215, 150, 255, pulse);
            triangle(out, matrix, tip, d, a, 145, 68, 255, pulse);
            triangle(out, matrix, bottom, b, a, 68, 20, 135, pulse);
            triangle(out, matrix, bottom, c, b, 88, 30, 170, pulse);
            triangle(out, matrix, bottom, d, c, 72, 24, 150, pulse);
            triangle(out, matrix, bottom, a, d, 105, 48, 192, pulse);
        }
    }

    private static void drawOrbitMotes(VertexConsumer out, PoseStack pose, float time) {
        Matrix4f matrix = pose.last().pose();
        for (int i = 0; i < 10; i++) {
            float a = time * 0.058F + i * 0.6283185F;
            float radius = 0.405F + (i % 3) * 0.035F;
            float x = (float) Math.cos(a) * radius;
            float z = (float) Math.sin(a) * radius;
            float y = (float) Math.sin(a * 1.7F + i) * 0.40F;
            float s = 0.006F + (i % 2) * 0.003F;
            float[] p = {x, y + s, z};
            float[] q = {x + s, y, z};
            float[] r = {x, y, z + s};
            float[] t = {x - s, y, z};
            float[] u = {x, y, z - s};
            triangle(out, matrix, p, q, r, 205, 145, 255, 220);
            triangle(out, matrix, p, r, t, 160, 72, 255, 210);
            triangle(out, matrix, p, t, u, 230, 188, 255, 225);
            triangle(out, matrix, p, u, q, 178, 94, 255, 210);
        }
    }

    private static void triangle(VertexConsumer out, Matrix4f matrix, float[] a, float[] b, float[] c,
                                 int r, int g, int blue, int alpha) {
        // The emissive item-detail pass uses quads; the repeated vertex closes this triangle.
        vertex(out, matrix, a, r, g, blue, alpha);
        vertex(out, matrix, b, r, g, blue, alpha);
        vertex(out, matrix, c, r, g, blue, alpha);
        vertex(out, matrix, c, r, g, blue, alpha);
    }

    private static void quad(VertexConsumer out, Matrix4f matrix, float[] a, float[] b,
                             float[] c, float[] d, int r, int g, int blue, int alpha) {
        vertex(out, matrix, a, r, g, blue, alpha);
        vertex(out, matrix, b, r, g, blue, alpha);
        vertex(out, matrix, c, r, g, blue, alpha);
        vertex(out, matrix, d, r, g, blue, alpha);
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, float[] point,
                               int r, int g, int blue, int alpha) {
        float nx = point[0];
        float ny = point[1];
        float nz = point[2];
        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length > 1.0E-5F) { nx /= length; ny /= length; nz /= length; }
        else { nx = 0.0F; ny = 1.0F; nz = 0.0F; }
        out.vertex(matrix, point[0], point[1], point[2])
                .color(clamp(r), clamp(g), clamp(blue), clamp(alpha))
                .uv(0.5F, 0.5F).overlayCoords(OVERLAY).uv2(LIGHT)
                .normal(nx, ny, nz).endVertex();
    }

    private static int mix(int a, int b, float f) {
        return clamp((int) (a + (b - a) * f));
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }
}
