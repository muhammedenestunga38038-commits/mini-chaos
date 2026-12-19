package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.registry.MiniChaosClientConfig;
import com.example.minichaos.ability.GateProjectileLayout;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import java.util.Map;

/** Hand-built 3D gold dimensional portals and animated golden weapon volleys. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GateOfBabylonRenderer {
    private static final double RANGE_SQ = 96.0 * 96.0;
    private static final double[] GATE_RADII = {.78D, .94D, 1.28D, .94D, .78D, .76D, 1.02D, .76D};

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Map<Integer, GateOfBabylonVfx.Effect> all = GateOfBabylonVfx.active();
        if (all.isEmpty()) return;
        Camera camera = event.getCamera();
        Vec3 cameraPos = camera.getPosition();
        GateOfBabylonVfx.Effect nearest = null;
        GateOfBabylonVfx.Effect secondNearest = null;
        double nearestDistanceSq = Double.POSITIVE_INFINITY;
        double secondDistanceSq = Double.POSITIVE_INFINITY;
        // Select the same two nearest portals as before, but without per-frame lists or sorting.
        int quality = MiniChaosClientConfig.VFX_QUALITY.get();
        double renderRange = quality == 0 ? 64.0D : quality == 1 ? 80.0D : 96.0D;
        double maxRenderDistanceSq = renderRange * renderRange;
        for (GateOfBabylonVfx.Effect fx : all.values()) {
            double dx = fx.x - cameraPos.x;
            double dy = fx.y - cameraPos.y;
            double dz = fx.z - cameraPos.z;
            double distanceSq = dx * dx + dy * dy + dz * dz;
            if (distanceSq > maxRenderDistanceSq) continue;
            if (distanceSq < nearestDistanceSq) {
                secondNearest = nearest;
                secondDistanceSq = nearestDistanceSq;
                nearest = fx;
                nearestDistanceSq = distanceSq;
            } else if (distanceSq < secondDistanceSq) {
                secondNearest = fx;
                secondDistanceSq = distanceSq;
            }
        }
        if (nearest == null) return;

        PoseStack pose = event.getPoseStack();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder b = tess.getBuilder();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        b.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        try {
            drawEffect(b, pose, cameraPos, nearest);
            if (secondNearest != null && quality > 0) drawEffect(b, pose, cameraPos, secondNearest);
            BufferUploader.drawWithShader(b.end());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
        }
    }

    private static void drawEffect(BufferBuilder b, PoseStack pose, Vec3 cameraPos,
                                   GateOfBabylonVfx.Effect fx) {
        float age = fx.ageTicks();
        float fadeIn = smooth(age / 18.0F);
        float fadeOut = 1.0F - smooth((age - 282.0F) / 32.0F);
        float alpha = Math.max(0.0F, Math.min(fadeIn, fadeOut));
        if (alpha <= .005F) return;
        double yaw = Math.toRadians(fx.yaw);
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)).normalize();
        Vec3 right = new Vec3(Math.cos(yaw), 0, Math.sin(yaw)).normalize();
        Vec3 up = new Vec3(0, 1, 0);
        pose.pushPose();
        pose.translate(fx.x - cameraPos.x, fx.y - cameraPos.y, fx.z - cameraPos.z);
        Matrix4f matrix = pose.last().pose();
        for (int i = 0; i < GateProjectileLayout.PORTAL_COUNT; i++) {
            // Each aperture unfolds a fraction after the previous one, from the centre outward.
            float stagger = (i == 2 || i == 6) ? 0.0F : (i < 5 ? Math.abs(i - 2) : Math.abs(i - 6) + 1) * 2.2F;
            float opening = smooth((age - stagger) / 20.0F);
            if (opening <= .002F) continue;
            Vec3 center = right.scale(GateProjectileLayout.portalX(i) * opening)
                    .add(up.scale(GateProjectileLayout.portalY(i) * (0.72 + 0.28 * opening)))
                    .subtract(forward.scale(GateProjectileLayout.portalDepth(i)));
            float pulse = 1.0F + .025F * (float)Math.sin(age * .11F + i * .7F);
            float radius = (float)GATE_RADII[i] * pulse * (0.72F + 0.28F * opening);
            drawGate(b, matrix, center, right, up, forward, radius, age, alpha * opening, i);
        }
        // Fine golden orbit arcs connect the portal constellation without filling the screen.
        for (int i = 0; i < 5; i++) {
            double phase = age * .012 + i * Math.PI * .4;
            Vec3 a = right.scale(Math.cos(phase) * 4.7).add(up.scale(2.8 + Math.sin(phase) * .5)).subtract(forward.scale(2.4));
            Vec3 d = right.scale(Math.cos(phase + .72) * 4.7).add(up.scale(2.8 + Math.sin(phase + .72) * .5)).subtract(forward.scale(2.4));
            line(b, matrix, a, d, .018, 1.0F, .69F, .22F, alpha * .30F);
        }
        drawVolley(b, matrix, forward, right, age, alpha);
        pose.popPose();
    }

    private static void drawVolley(BufferBuilder b, Matrix4f m, Vec3 forward, Vec3 right, float age, float alpha) {
        for (int wave = 0; wave < GateProjectileLayout.VOLLEY_COUNT; wave++) {
            float launch = GateProjectileLayout.FIRST_VOLLEY_TICK
                    + wave * GateProjectileLayout.VOLLEY_INTERVAL_TICKS;
            float local = age - launch;
            if (local < 0.0F || local > GateProjectileLayout.PROJECTILE_TRAVEL_TICKS) continue;
            float travel = (float) GateProjectileLayout.travelDistance(local);
            float fade = 1.0F - smooth((local - 19.0F) / 6.0F);
            for (int i = 0; i < GateProjectileLayout.PROJECTILE_COUNT; i++) {
                int portal = GateProjectileLayout.projectilePortal(i);
                Vec3 origin = right.scale(GateProjectileLayout.portalX(portal))
                        .add(0.0D, GateProjectileLayout.portalY(portal) * .72D, 0.0D)
                        .subtract(forward.scale(GateProjectileLayout.portalDepth(portal)));
                double lane = GateProjectileLayout.projectileLaneOffset(i);
                Vec3 tip = origin.add(forward.scale(GateProjectileLayout.PROJECTILE_START_OFFSET + travel))
                        .add(right.scale(lane));
                Vec3 tail = tip.subtract(forward.scale(GateProjectileLayout.projectileLength(wave, i)));
                drawWeapon(b, m, tail, tip, forward, right, GateProjectileLayout.weaponType(wave, i),
                        alpha * fade);
                sphereProxy(b, m, tip, .085D, alpha * fade);
            }
        }
    }
    /** Distinct treasure-arsenal silhouettes: sword, spear, arrow and dimensional lance. */
    private static void drawWeapon(BufferBuilder b, Matrix4f m, Vec3 tail, Vec3 tip,
                                   Vec3 forward, Vec3 right, int type, float alpha) {
        Vec3 bladeBase = tail.lerp(tip, .28D);
        Vec3 shoulder = tail.lerp(tip, .70D);
        switch (type) {
            case 0 -> drawRoyalSword(b, m, tail, tip, forward, right, alpha);
            case 1 -> { // Long spear with a faceted head and stabilizing fins.
                Vec3 shaftStart = tip.subtract(forward.scale(.24D));
                tri(b, m, shoulder.add(right.scale(-.12D)), shoulder.add(right.scale(.12D)), tip,
                        1.0F, .83F, .34F, alpha);
                line(b, m, tail, tip, .055D, .94F, .58F, .12F, alpha * .92F);
                Vec3 fin = tail.lerp(tip, .22D);
                tri(b, m, fin.add(right.scale(-.23D)), fin.add(right.scale(.23D)), fin.add(forward.scale(.30D)),
                        .92F, .50F, .10F, alpha * .78F);
                line(b, m, shaftStart, tip, .022D, 1.0F, .96F, .66F, alpha);
            }
            case 2 -> { // Arrow-like bolt with a visible shaft and split fletching.
                Vec3 headBase = tip.subtract(forward.scale(.36D));
                tri(b, m, headBase.add(right.scale(-.24D)), headBase.add(right.scale(.24D)), tip,
                        1.0F, .88F, .48F, alpha);
                line(b, m, tail, headBase, .035D, .92F, .56F, .13F, alpha);
                Vec3 fletch = tail.add(forward.scale(.16D));
                tri(b, m, fletch.add(right.scale(-.20D)), fletch, fletch.subtract(forward.scale(.30D)),
                        .78F, .32F, .08F, alpha * .82F);
                tri(b, m, fletch.add(right.scale(.20D)), fletch, fletch.subtract(forward.scale(.30D)),
                        .78F, .32F, .08F, alpha * .82F);
            }
            default -> { // Space-lance: layered energy blade and a rotating dimensional collar.
                Vec3 wideA = tail.add(right.scale(-.20D));
                Vec3 wideB = tail.add(right.scale(.20D));
                tri(b, m, wideA, wideB, tip, .94F, .58F, .14F, alpha * .78F);
                tri(b, m, wideA, tip, tail.lerp(tip, .62D), 1.0F, .88F, .42F, alpha);
                line(b, m, tail, tip, .045D, .96F, .95F, .72F, alpha);
                Vec3 collar = tail.lerp(tip, .34D);
                line(b, m, collar.add(right.scale(-.30D)), collar.add(right.scale(.30D)),
                        .045D, .56F, .78F, 1.0F, alpha * .90F);
                sphereProxy(b, m, tip.subtract(forward.scale(.28D)), .095D, alpha * .75F);
            }
        }
    }


    /** Faceted three-dimensional royal sword: bevelled blade, spine, crossguard, grip and pommel. */
    private static void drawRoyalSword(BufferBuilder b, Matrix4f m, Vec3 tail, Vec3 tip,
                                       Vec3 forward, Vec3 right, float alpha) {
        Vec3 up = new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 bladeBase = tail.lerp(tip, 0.29D);
        Vec3 shoulder = tail.lerp(tip, 0.73D);
        Vec3 top = bladeBase.add(up.scale(0.055D));
        Vec3 rightEdge = bladeBase.add(right.scale(0.19D));
        Vec3 bottom = bladeBase.add(up.scale(-0.055D));
        Vec3 leftEdge = bladeBase.add(right.scale(-0.19D));
        // Four bevelled faces converge on the point, giving the sword visible 3D thickness.
        tri(b, m, top, rightEdge, tip, 1.0F, 0.78F, 0.27F, alpha);
        tri(b, m, rightEdge, bottom, tip, 0.88F, 0.42F, 0.09F, alpha * 0.92F);
        tri(b, m, bottom, leftEdge, tip, 0.93F, 0.59F, 0.15F, alpha * 0.94F);
        tri(b, m, leftEdge, top, tip, 1.0F, 0.88F, 0.48F, alpha);
        line(b, m, shoulder.add(up.scale(0.035D)), tip, 0.018D, 1.0F, 0.98F, 0.76F, alpha);
        line(b, m, tail.lerp(tip, 0.23D), bladeBase, 0.067D, 0.25F, 0.13F, 0.075F, alpha);
        Vec3 guard = tail.lerp(tip, 0.27D);
        line(b, m, guard.add(right.scale(-0.34D)), guard.add(right.scale(0.34D)),
                0.072D, 1.0F, 0.84F, 0.36F, alpha);
        line(b, m, guard.add(right.scale(-0.27D)).add(up.scale(0.045D)),
                guard.add(right.scale(-0.36D)).add(up.scale(0.13D)), 0.035D, 0.96F, 0.65F, 0.18F, alpha);
        line(b, m, guard.add(right.scale(0.27D)).add(up.scale(0.045D)),
                guard.add(right.scale(0.36D)).add(up.scale(0.13D)), 0.035D, 0.96F, 0.65F, 0.18F, alpha);
        Vec3 pommel = tail.subtract(forward.scale(0.06D));
        sphereProxy(b, m, pommel, 0.105D, alpha * 0.92F);
        // Fine gold bands on the grip make the hilt read clearly at Minecraft scale.
        for (int band = 0; band < 3; band++) {
            Vec3 centre = tail.lerp(guard, 0.22D + band * 0.19D);
            line(b, m, centre.add(right.scale(-0.085D)), centre.add(right.scale(0.085D)),
                    0.022D, 1.0F, 0.78F, 0.30F, alpha * 0.90F);
        }
    }

    private static void sphereProxy(BufferBuilder b, Matrix4f m, Vec3 c, double r, float a) {
        Vec3 x = new Vec3(r, 0, 0), y = new Vec3(0, r, 0), z = new Vec3(0, 0, r);
        tri(b, m, c.add(x), c.add(y), c.add(z), 1.0F, .95F, .68F, a);
        tri(b, m, c.add(x.scale(-1)), c.add(y), c.add(z), 1.0F, .78F, .28F, a);
        tri(b, m, c.add(x), c.add(y.scale(-1)), c.add(z), 1.0F, .78F, .28F, a);
        tri(b, m, c.add(x), c.add(y), c.add(z.scale(-1)), 1.0F, .78F, .28F, a);
    }

    private static void drawGate(BufferBuilder b, Matrix4f m, Vec3 c, Vec3 right, Vec3 up, Vec3 forward,
                                float r, float age, float alpha, int index) {
        // Front, middle and rear bevels sit on separate depth planes to make each portal read as 3D.
        Vec3 rear = c.subtract(forward.scale(.085));
        Vec3 front = c.add(forward.scale(.075));
        ring(b, m, rear, right, up, r * 1.08, .045, .66F, .34F, .10F, alpha * .52F, -age * .010 - index);
        ring(b, m, c, right, up, r, .075, 1.0F, .70F, .22F, alpha * .96F, age * .018 + index);
        ring(b, m, front, right, up, r * .88, .026, 1.0F, .91F, .49F, alpha * .78F, -age * .012 - index);
        ring(b, m, front, right, up, r * 1.13, .018, .72F, .40F, .12F, alpha * .52F, age * .009 + index * .3);
        // A tinted lens is layered behind the luminous front rim.
        disk(b, m, rear, right, up, r * .82, .47F, .22F, .035F, alpha * .30F, age * .01 + index);
        ring(b, m, front, right, up, r * .68, .014, 1.0F, .80F, .34F, alpha * .44F,
                age * -.026 + index * .7);

        // Twelve long and twelve short radial etchings create a denser engraved bezel.
        for (int k = 0; k < 24; k++) {
            double a = Math.PI * 2.0 * k / 24.0 + age * .004 * (index % 2 == 0 ? 1 : -1);
            double inner = (k % 2 == 0) ? .88 : .94;
            double outer = (k % 2 == 0) ? 1.08 : 1.025;
            Vec3 p0 = front.add(right.scale(Math.cos(a) * r * inner)).add(up.scale(Math.sin(a) * r * inner));
            Vec3 p1 = front.add(right.scale(Math.cos(a) * r * outer)).add(up.scale(Math.sin(a) * r * outer));
            line(b, m, p0, p1, k % 3 == 0 ? .032 : .019, 1.0F, .78F, .32F,
                    alpha * (k % 3 == 0 ? .82F : .52F));
        }
        // Four orbiting diamond sigils rotate independently around the inner aperture.
        for (int k = 0; k < 4; k++) {
            double a = Math.PI * .5 * k + age * .006;
            Vec3 p = front.add(right.scale(Math.cos(a) * r * .66)).add(up.scale(Math.sin(a) * r * .66));
            Vec3 pA = p.add(right.scale(.075 * r)), pB = p.add(up.scale(.12 * r));
            Vec3 pC = p.add(right.scale(-.075 * r)), pD = p.add(up.scale(-.12 * r));
            tri(b, m, pA, pB, pC, 1.0F, .78F, .34F, alpha * .62F);
            tri(b, m, pA, pC, pD, 1.0F, .78F, .34F, alpha * .62F);
        }
        // Two counter-rotating iris rings make the dark aperture feel active rather than flat.
        float irisPulse = 1.0F + .035F * (float)Math.sin(age * .065F + index);
        ring(b, m, front, right, up, r * (.53F * irisPulse), .018,
                1.0F, .84F, .42F, alpha * .66F, -age * .028 + index);
        ring(b, m, rear, right, up, r * .38, .012,
                .92F, .56F, .16F, alpha * .40F, age * .021 - index);
    }

    private static void ring(BufferBuilder b, Matrix4f m, Vec3 c, Vec3 right, Vec3 up,
                             double radius, double width, float cr, float cg, float cb, float a, double phase) {
        int steps = 64;
        for (int i = 0; i < steps; i++) {
            double q0 = Math.PI * 2 * i / steps + phase, q1 = Math.PI * 2 * (i + 1) / steps + phase;
            Vec3 o0 = c.add(right.scale(Math.cos(q0) * (radius + width))).add(up.scale(Math.sin(q0) * (radius + width)));
            Vec3 i0 = c.add(right.scale(Math.cos(q0) * (radius - width))).add(up.scale(Math.sin(q0) * (radius - width)));
            Vec3 o1 = c.add(right.scale(Math.cos(q1) * (radius + width))).add(up.scale(Math.sin(q1) * (radius + width)));
            Vec3 i1 = c.add(right.scale(Math.cos(q1) * (radius - width))).add(up.scale(Math.sin(q1) * (radius - width)));
            tri(b, m, o0, i0, i1, cr, cg, cb, a); tri(b, m, o0, i1, o1, cr, cg, cb, a);
        }
    }
    private static void disk(BufferBuilder b, Matrix4f m, Vec3 c, Vec3 right, Vec3 up,
                             double radius, float cr, float cg, float cb, float a, double phase) {
        int steps = 48;
        for (int i = 0; i < steps; i++) {
            double q0 = Math.PI * 2 * i / steps + phase, q1 = Math.PI * 2 * (i + 1) / steps + phase;
            Vec3 p0 = c.add(right.scale(Math.cos(q0) * radius)).add(up.scale(Math.sin(q0) * radius));
            Vec3 p1 = c.add(right.scale(Math.cos(q1) * radius)).add(up.scale(Math.sin(q1) * radius));
            tri(b, m, c, p0, p1, cr, cg, cb, a);
        }
    }
    private static void line(BufferBuilder b, Matrix4f m, Vec3 a, Vec3 d, double w, float r, float g, float bl, float alpha) {
        Vec3 side = d.subtract(a).cross(new Vec3(0, 0, 1));
        if (side.lengthSqr() < 1.0E-7) side = d.subtract(a).cross(new Vec3(1, 0, 0));
        side = side.normalize().scale(w);
        Vec3 a0 = a.add(side), a1 = a.subtract(side), d0 = d.add(side), d1 = d.subtract(side);
        tri(b, m, a0, a1, d1, r, g, bl, alpha); tri(b, m, a0, d1, d0, r, g, bl, alpha);
    }
    private static void tri(BufferBuilder b, Matrix4f m, Vec3 a, Vec3 d, Vec3 c, float r, float g, float bl, float alpha) {
        vertex(b, m, a, r, g, bl, alpha); vertex(b, m, d, r, g, bl, alpha); vertex(b, m, c, r, g, bl, alpha);
    }
    private static void vertex(BufferBuilder b, Matrix4f m, Vec3 p, float r, float g, float bl, float a) {
        b.vertex(m, (float)p.x, (float)p.y, (float)p.z).color(r, g, bl, a).endVertex();
    }
    private static float smooth(float v) { v = Math.max(0, Math.min(1, v)); return v * v * (3 - 2 * v); }
    private GateOfBabylonRenderer() {}
}
