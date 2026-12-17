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
        MeshPart[] parts = getParts();
        if (parts == null || parts.length == 0) return false;

        Matrix4f base = pose.last().pose();
        float fold = stage == 1
                ? lerp(32.0F, 0.0F, smooth(ticks / 42.0F))
                : stage == 5 ? lerp(0.0F, 44.0F, smooth(ticks / 68.0F)) : 0.0F;
        float flapAmount = stage == 1 ? 8.5F : stage == 2 ? 5.5F : stage == 5 ? 3.5F : 2.8F;
        float flapSpeed = stage == 1 ? 0.20F : 0.115F;

        for (MeshPart part : parts) {
            Matrix4f matrix = base;
            if (part.animationPart() != 0) {
                PoseStack animated = new PoseStack();
                animated.last().pose().set(base);

                switch (part.animationPart()) {
                    case 1, 2 -> {
                        int side = part.animationPart() == 1 ? -1 : 1;
                        float flap = (float) Math.sin(ticks * flapSpeed + (side < 0 ? 0.0 : Math.PI)) * flapAmount;
                        animated.translate(side * 0.72F, 0.82F, -0.28F);
                        // Fold toward the rear during entry/exit, then breathe with a restrained wing beat.
                        animated.mulPose(Axis.YP.rotationDegrees(side * fold));
                        animated.mulPose(Axis.ZP.rotationDegrees(side * flap));
                        animated.translate(-side * 0.72F, -0.82F, 0.28F);
                    }
                    case 3 -> {
                        float headPitch = stage == 1
                                ? -10.0F * (1.0F - smooth(ticks / 34.0F))
                                : stage == 2 ? -2.5F + (float) Math.sin(ticks * 0.13F) * 2.2F
                                : stage == 5 ? 7.0F * smooth(ticks / 30.0F) : 0.0F;
                        animated.translate(0.0F, 0.78F, 2.08F);
                        animated.mulPose(Axis.XP.rotationDegrees(headPitch));
                        animated.translate(0.0F, -0.78F, -2.08F);
                    }
                    case 4 -> {
                        float tailYaw = (float) Math.sin(ticks * 0.075F) * (stage == 5 ? 13.0F : 8.0F);
                        animated.translate(0.0F, 0.32F, -2.18F);
                        animated.mulPose(Axis.YP.rotationDegrees(tailYaw));
                        animated.translate(0.0F, -0.32F, 2.18F);
                    }
                    case 5 -> {
                        float jawOpen = switch (stage) {
                            case 1 -> 13.0F * smooth((ticks - 12.0F) / 10.0F)
                                    * (1.0F - smooth((ticks - 38.0F) / 9.0F));
                            case 2 -> 9.0F + (float) Math.sin(ticks * 0.10F) * 1.5F;
                            case 3 -> 3.0F;
                            case 5 -> 8.0F * (1.0F - smooth(ticks / 25.0F));
                            default -> 0.0F;
                        };
                        animated.translate(0.0F, 0.94F, 2.72F);
                        animated.mulPose(Axis.XP.rotationDegrees(jawOpen));
                        animated.translate(0.0F, -0.94F, -2.72F);
                    }
                    default -> { }
                }
                matrix = animated.last().pose();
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
