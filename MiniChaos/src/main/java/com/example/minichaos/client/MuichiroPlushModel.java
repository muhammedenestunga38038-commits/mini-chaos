package com.example.minichaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.slf4j.Logger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Runtime mesh model for the Muichiro plush.
 * Geometry is authored as a real, editable OBJ mesh with UV coordinates, normals,
 * material groups and independent pivots; this class only loads and poses that asset.
 */
public final class MuichiroPlushModel {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation OBJ = new ResourceLocation("mini_chaos", "models/entity/muichiro_plush.obj");
    private static final String TEX = "textures/entity/";
    private static volatile MuichiroPlushModel cached;

    private static final Map<String, ResourceLocation> MATERIALS;
    static {
        Map<String, ResourceLocation> map = new LinkedHashMap<>();
        map.put("plush", texture("muichiro_plush_atlas.png"));
        map.put("face", texture("muichiro_plush_face_open.png"));
        map.put("lid", texture("muichiro_plush_face_lid.png"));
        map.put("fuzz", texture("muichiro_plush_fuzz.png"));
        map.put("hair", texture("muichiro_plush_hair.png"));
        map.put("hairfuzz", texture("muichiro_plush_hairfuzz.png"));
        MATERIALS = Collections.unmodifiableMap(map);
    }

    private final List<MeshPart> parts;

    private MuichiroPlushModel(List<MeshPart> parts) {
        this.parts = List.copyOf(parts);
    }

    public static MuichiroPlushModel get() {
        MuichiroPlushModel current = cached;
        if (current != null) return current;
        synchronized (MuichiroPlushModel.class) {
            if (cached == null) cached = load();
            return cached;
        }
    }

    private static MuichiroPlushModel load() {
        List<float[]> positions = new ArrayList<>();
        List<Float> shades = new ArrayList<>(); // baked contact shadow per vertex
        List<float[]> uvs = new ArrayList<>();
        List<float[]> normals = new ArrayList<>();
        Map<String, PartBuilder> builders = new LinkedHashMap<>();
        PartBuilder current = null;

        try {
            Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(OBJ);
            if (resource.isEmpty()) throw new IOException("Missing plush OBJ resource: " + OBJ);
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty()) continue;
                    if (line.startsWith("# pivot ")) {
                        if (current == null) continue;
                        String[] t = line.split("\\s+");
                        if (t.length >= 6) {
                            current.pivotX = Float.parseFloat(t[3]);
                            current.pivotY = Float.parseFloat(t[4]);
                            current.pivotZ = Float.parseFloat(t[5]);
                        }
                    } else if (line.startsWith("o ") || line.startsWith("g ")) {
                        String name = line.substring(2).trim();
                        current = builders.computeIfAbsent(name, PartBuilder::new);
                    } else if (line.startsWith("v ")) {
                        String[] t = line.split("\\s+");
                        positions.add(new float[]{Float.parseFloat(t[1]), Float.parseFloat(t[2]), Float.parseFloat(t[3])});
                        shades.add(t.length >= 5 ? Float.parseFloat(t[4]) : 1.0F);
                    } else if (line.startsWith("vt ")) {
                        String[] t = line.split("\\s+");
                        // OBJ puts V=0 at the bottom; Minecraft textures put it at the top.
                        uvs.add(new float[]{Float.parseFloat(t[1]), 1.0F - Float.parseFloat(t[2])});
                    } else if (line.startsWith("vn ")) {
                        String[] t = line.split("\\s+");
                        normals.add(new float[]{Float.parseFloat(t[1]), Float.parseFloat(t[2]), Float.parseFloat(t[3])});
                    } else if (line.startsWith("usemtl ")) {
                        if (current != null) current.material = line.substring(7).trim();
                    } else if (line.startsWith("f ")) {
                        if (current == null) throw new IOException("OBJ face has no object/group");
                        String[] refs = line.substring(2).trim().split("\\s+");
                        if (refs.length < 3) continue;
                        ObjVertex[] face = new ObjVertex[refs.length];
                        for (int i = 0; i < refs.length; i++) {
                            String[] idx = refs[i].split("/");
                            int pi = resolveIndex(idx[0], positions.size());
                            int ti = idx.length > 1 && !idx[1].isEmpty() ? resolveIndex(idx[1], uvs.size()) : -1;
                            int ni = idx.length > 2 && !idx[2].isEmpty() ? resolveIndex(idx[2], normals.size()) : -1;
                            float[] p = positions.get(pi);
                            float[] uv = ti >= 0 ? uvs.get(ti) : new float[]{0, 0};
                            float[] n = ni >= 0 ? normals.get(ni) : new float[]{0, 1, 0};
                            face[i] = new ObjVertex(p[0], p[1], p[2], uv[0], uv[1], n[0], n[1], n[2], shades.get(pi));
                        }
                        // Entity render types draw QUADS: a triangle repeats its last corner.
                        for (int i = 1; i < face.length - 1; i += 2) {
                            current.vertices.add(face[0]);
                            current.vertices.add(face[i]);
                            current.vertices.add(face[i + 1]);
                            current.vertices.add(face[Math.min(i + 2, face.length - 1)]);
                        }
                    }
                }
            }
        } catch (Exception ex) {
            LOGGER.error("Unable to load the Muichiro plush OBJ model", ex);
            return new MuichiroPlushModel(List.of());
        }

        List<MeshPart> result = new ArrayList<>();
        for (PartBuilder b : builders.values()) {
            if (b.vertices.isEmpty()) continue;
            if (!MATERIALS.containsKey(b.material)) {
                LOGGER.warn("Unknown Muichiro plush OBJ material '{}' on part '{}'; using plush atlas", b.material, b.name);
                b.material = "plush";
            }
            result.add(new MeshPart(b.name, b.material, b.pivotX, b.pivotY, b.pivotZ, List.copyOf(b.vertices)));
        }
        LOGGER.info("Loaded Muichiro plush OBJ: {} articulated mesh parts, {} quads",
                result.size(), result.stream().mapToInt(p -> p.vertices.size() / 4).sum());
        return new MuichiroPlushModel(result);
    }

    private static int resolveIndex(String raw, int count) {
        int index = Integer.parseInt(raw);
        return index < 0 ? count + index : index - 1;
    }

    public boolean isLoaded() {
        return !parts.isEmpty();
    }

    public void render(PoseStack pose, MultiBufferSource buffers, int packedLight,
                       float blink, boolean smile, float age, boolean fuzz) {
        if (parts.isEmpty()) return;
        // Eyelids are eight pre-shaped frames that hug the face; only the current one is drawn.
        int frame = Math.round(Math.max(0.0F, Math.min(1.0F, blink)) * 8.0F);
        String lid = "head_lid_" + frame;
        for (MeshPart part : parts) {
            // The fibre shell is only worth drawing up close.
            if (!fuzz && part.material.endsWith("fuzz")) continue;
            if (part.name.startsWith("head_lid_")
                    && !(part.name.equals(lid) || part.name.equals(lid + "_lash"))) continue;
            pose.pushPose();
            applyPartPose(pose, part, age);
            ResourceLocation materialTexture = textureFor(part.material, smile);
            RenderType renderType = PlushRenderTypes.get(materialTexture);
            VertexConsumer out = buffers.getBuffer(renderType);
            Matrix4f matrix = pose.last().pose();
            Matrix3f normalMatrix = pose.last().normal();
            for (ObjVertex v : part.vertices) {
                out.vertex(matrix, v.x / 16.0F, v.y / 16.0F, v.z / 16.0F)
                        .color(v.shade, v.shade, v.shade, 1.0F)
                        .uv(v.u, v.v)
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(packedLight)
                        .normal(normalMatrix, v.nx, v.ny, v.nz)
                        .endVertex();
            }
            pose.popPose();
        }
    }

    private static void applyPartPose(PoseStack pose, MeshPart part, float age) {
        String n = part.name;
        float breath = (float) Math.sin(age * 0.075F);
        if (n.startsWith("head")) {
            // Face, hair and bunny clip share one motion so they never drift apart.
            pose.translate(0.0F, 6.5F / 16.0F, 0.0F);
            pose.mulPose(Axis.YP.rotation((float) Math.sin(age * 0.017F) * 0.030F));
            pose.mulPose(Axis.XP.rotation((float) Math.sin(age * 0.021F) * 0.012F));
            pose.translate(0.0F, -6.5F / 16.0F, 0.0F);
            if (n.startsWith("head_sway_")) {
                float side = part.pivotX > 0.0F ? 1.0F : -1.0F;
                rotateAround(pose, part.pivotX, part.pivotY, part.pivotZ,
                        side * (float) Math.sin(age * 0.041F) * 0.008F);
            }
        } else if (n.startsWith("arm_")) {
            float side = n.startsWith("arm_l") ? 1.0F : -1.0F;
            rotateAround(pose, side * 2.5F, 5.7F, -0.2F, side * breath * 0.010F);
        } else if (n.startsWith("body")) {
            pose.mulPose(Axis.XP.rotation(breath * 0.004F));
        }
    }

    private static void rotateAround(PoseStack pose, float x, float y, float z, float zRadians) {
        pose.translate(x / 16.0F, y / 16.0F, z / 16.0F);
        pose.mulPose(Axis.ZP.rotation(zRadians));
        pose.translate(-x / 16.0F, -y / 16.0F, -z / 16.0F);
    }

    private static ResourceLocation textureFor(String material, boolean smile) {
        if (smile && "face".equals(material)) return texture("muichiro_plush_face_smile.png");
        return MATERIALS.getOrDefault(material, MATERIALS.get("plush"));
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation("mini_chaos", TEX + name);
    }

    private static final class PartBuilder {
        final String name;
        String material = "plush";
        float pivotX, pivotY, pivotZ;
        final List<ObjVertex> vertices = new ArrayList<>();
        PartBuilder(String name) { this.name = name; }
    }

    private record ObjVertex(float x, float y, float z, float u, float v, float nx, float ny, float nz, float shade) { }
    private record MeshPart(String name, String material, float pivotX, float pivotY, float pivotZ,
                            List<ObjVertex> vertices) { }
}
