package com.example.minichaos.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.joml.Matrix4f;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

/**
 * Optimized, material-colored mesh for the Celestial Judgment dragon.
 * Geometry is decoded once from a compressed resource, then reused each frame.
 * The mesh contains independently animated wing, head and tail sections.
 */
public final class DragonMesh {
    private static final int MAGIC = 0x434A444D; // CJDM
    private static final int VERSION = 2;
    private static final String RESOURCE = "/assets/mini_chaos/models/entity/celestial_judgment_dragon.mesh.gz";
    private static volatile MeshPart[] cachedParts;
    private static volatile boolean loadAttempted;

    private record MeshPart(int animationPart, float red, float green, float blue, float[] vertices) {}

    public static void preload() {
        getParts();
    }

    public static boolean draw(BufferBuilder buffer, PoseStack pose, int stage, float ticks) {
        return draw(buffer, pose, stage, ticks, false);
    }

    /** Draws a reduced-detail version for distant remote scenes on mid-range hardware. */
    public static boolean draw(BufferBuilder buffer, PoseStack pose, int stage, float ticks,
                               boolean reducedDetail) {
        MeshPart[] parts = getParts();
        if (parts == null || parts.length == 0) return false;

        Matrix4f base = pose.last().pose();
        PoseStack animatedPose = new PoseStack();
        float fold = stage == 1
                ? lerp(38.0F, 0.0F, smooth(ticks / 46.0F))
                : stage == 5 ? lerp(0.0F, 52.0F, smooth(ticks / 70.0F)) : 0.0F;
        float flapAmount = switch (stage) {
            case 1 -> 10.5F;
            case 2 -> 6.8F;
            case 3 -> 4.2F;
            case 4 -> 8.8F;
            case 5 -> 5.2F;
            default -> 3.2F;
        };
        float flapSpeed = stage == 1 || stage == 4 ? 0.155F : 0.105F;

        int partIndex = 0;
        float breathing = (float) Math.sin(ticks * 0.052F) * 0.012F;
        for (MeshPart part : parts) {
            // Keep the large silhouette pieces and animated joints, but omit alternating
            // small static armor/detail groups for distant remote dragons.
            if (reducedDetail && part.animationPart() == 0
                    && part.vertices().length < 28_000 && (partIndex % 3 != 0)) {
                partIndex++;
                continue;
            }
            Matrix4f matrix = base;
            if (part.animationPart() == 0) {
                animatedPose.last().pose().set(base);
                animatedPose.translate(0.0F, 0.18F, 0.0F);
                animatedPose.scale(1.0F + breathing * 0.42F,
                        1.0F + breathing, 1.0F + breathing * 0.42F);
                animatedPose.translate(0.0F, -0.18F, 0.0F);
                matrix = animatedPose.last().pose();
            } else {
                // Reuse one scratch pose stack for all articulated parts in this frame.
                animatedPose.last().pose().set(base);

                switch (part.animationPart()) {
                    case 1, 2 -> {
                        int side = part.animationPart() == 1 ? -1 : 1;
                        float phase = ticks * flapSpeed + (side < 0 ? 0.0F : (float) Math.PI);
                        float cycle = (float) Math.sin(phase);
                        // Downstrokes are strong and quick; upstrokes are softer and slower.
                        float flap = (cycle >= 0.0F ? cycle : cycle * 0.62F) * flapAmount;
                        float secondary = (float) Math.sin(phase * 0.5F + 0.4F) * 2.2F;
                        animatedPose.translate(side * 0.72F, 0.82F, -0.28F);
                        animatedPose.mulPose(Axis.YP.rotationDegrees(side * (fold + secondary)));
                        animatedPose.mulPose(Axis.XP.rotationDegrees(side * flap * 0.22F));
                        animatedPose.mulPose(Axis.ZP.rotationDegrees(side * flap));
                        animatedPose.translate(-side * 0.72F, -0.82F, 0.28F);
                    }
                    case 3 -> {
                        float headPitch = switch (stage) {
                            case 1 -> -13.0F * (1.0F - smooth(ticks / 38.0F));
                            case 2 -> -4.0F + (float) Math.sin(ticks * 0.105F) * 2.8F;
                            case 3 -> -6.0F + 2.0F * smooth(ticks / 12.0F);
                            case 4 -> 4.5F * (1.0F - smooth(ticks / 18.0F));
                            case 5 -> 10.0F * smooth(ticks / 32.0F);
                            default -> 0.0F;
                        };
                        float headYaw = stage == 2 ? (float) Math.sin(ticks * 0.045F) * 3.0F : 0.0F;
                        animatedPose.translate(0.0F, 0.78F, 2.08F);
                        animatedPose.mulPose(Axis.YP.rotationDegrees(headYaw));
                        animatedPose.mulPose(Axis.XP.rotationDegrees(headPitch));
                        animatedPose.translate(0.0F, -0.78F, -2.08F);
                    }
                    case 4 -> {
                        float tailYaw = (float) (Math.sin(ticks * 0.072F) * 8.5F
                                + Math.sin(ticks * 0.031F + 0.8F) * 4.0F) * (stage == 5 ? 1.35F : 1.0F);
                        animatedPose.translate(0.0F, 0.32F, -2.18F);
                        animatedPose.mulPose(Axis.YP.rotationDegrees(tailYaw));
                        animatedPose.translate(0.0F, -0.32F, 2.18F);
                    }
                    case 5 -> {
                        float jawOpen = switch (stage) {
                            case 1 -> 13.0F * smooth((ticks - 12.0F) / 10.0F)
                                    * (1.0F - smooth((ticks - 38.0F) / 9.0F));
                            case 2 -> 12.0F + (float) Math.sin(ticks * 0.10F) * 2.0F;
                            case 3 -> 7.0F;
                            case 4 -> 3.0F;
                            case 5 -> 10.0F * (1.0F - smooth(ticks / 28.0F));
                            default -> 0.0F;
                        };
                        animatedPose.translate(0.0F, 0.94F, 2.72F);
                        animatedPose.mulPose(Axis.XP.rotationDegrees(jawOpen));
                        animatedPose.translate(0.0F, -0.94F, -2.72F);
                    }
                    default -> { }
                }
                matrix = animatedPose.last().pose();
            }

            float[] vertices = part.vertices();
            for (int i = 0; i < vertices.length; i += 4) {
                float shade = vertices[i + 3];
                buffer.vertex(matrix, vertices[i], vertices[i + 1], vertices[i + 2])
                        .color(Math.min(1.0F, part.red() * shade),
                                Math.min(1.0F, part.green() * shade),
                                Math.min(1.0F, part.blue() * shade), 1.0F)
                        .endVertex();
            }
            partIndex++;
        }
        return true;
    }

    private static MeshPart[] getParts() {
        MeshPart[] ready = cachedParts;
        if (ready != null) return ready;
        if (loadAttempted) return null;
        synchronized (DragonMesh.class) {
            if (cachedParts != null) return cachedParts;
            if (loadAttempted) return null;
            loadAttempted = true;
            try (InputStream raw = DragonMesh.class.getResourceAsStream(RESOURCE)) {
                if (raw == null) throw new IOException("Missing dragon mesh resource: " + RESOURCE);
                try (DataInputStream in = new DataInputStream(new GZIPInputStream(raw))) {
                    int magic = in.readInt();
                    int version = in.readInt();
                    int groupCount = in.readInt();
                    if (magic != MAGIC || version != VERSION || groupCount < 1 || groupCount > 256) {
                        throw new IOException("Invalid Celestial Judgment mesh header");
                    }
                    List<MeshPart> loaded = new ArrayList<>(groupCount);
                    for (int g = 0; g < groupCount; g++) {
                        int part = in.readUnsignedByte();
                        float red = in.readFloat();
                        float green = in.readFloat();
                        float blue = in.readFloat();
                        int vertexCount = in.readInt();
                        if (part > 5 || vertexCount < 3 || vertexCount > 1_000_000 || vertexCount % 3 != 0) {
                            throw new IOException("Invalid Celestial Judgment mesh part " + g);
                        }
                        float[] vertices = new float[vertexCount * 4];
                        for (int i = 0; i < vertices.length; i++) vertices[i] = in.readFloat();
                        loaded.add(new MeshPart(part, red, green, blue, vertices));
                    }
                    cachedParts = loaded.toArray(MeshPart[]::new);
                    return cachedParts;
                }
            } catch (Exception exception) {
                System.err.println("[Mini Chaos] Could not load Celestial Judgment dragon mesh: " + exception.getMessage());
                return null;
            }
        }
    }

    private static float smooth(float value) {
        float t = Math.max(0.0F, Math.min(1.0F, value));
        return t * t * (3.0F - 2.0F * t);
    }

    private static float lerp(float from, float to, float amount) {
        return from + (to - from) * Math.max(0.0F, Math.min(1.0F, amount));
    }

    private DragonMesh() {}
}
