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
            drawEffect(b, pose, cameraPos, nearest, quality);
            if (secondNearest != null && quality > 0) drawEffect(b, pose, cameraPos, secondNearest, quality);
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
                                   GateOfBabylonVfx.Effect fx, int quality) {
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
        // Every portal is drawn, but ornament density scales with the selected VFX preset.
        int ornamentLevel = quality <= 0 ? 0 : quality == 1 ? 1 : 2;
        for (int i = 0; i < GateProjectileLayout.PORTAL_COUNT; i++) {
            float stagger = (float) GateProjectileLayout.portalOpenDelay(i);
            float opening = smooth((age - stagger) / 22.0F);
            if (opening <= .002F) continue;
            Vec3 center = right.scale(GateProjectileLayout.portalX(i) * opening)
                    .add(up.scale(GateProjectileLayout.portalY(i) * (0.70D + 0.30D * opening)))
                    .subtract(forward.scale(GateProjectileLayout.portalDepth(i)));
            Vec3 gateForward = GateProjectileLayout.portalForward(i, forward, right, up);
            Vec3 gateRight = GateProjectileLayout.portalRight(i, forward, right, up);
            Vec3 gateUp = GateProjectileLayout.portalUp(i, forward, right, up);
            float pulse = 1.0F + .035F * (float)Math.sin(age * .105F + i * .37F);
            float radius = (float)(GateProjectileLayout.portalRadius(i) * pulse * (0.72F + 0.28F * opening));
            drawGate(b, matrix, center, gateRight, gateUp, gateForward, radius, age, alpha * opening, i, ornamentLevel);
        }
        // A few long parallax filaments tie the dense 150-gate wall together.
        if (ornamentLevel > 0) {
            for (int i = 0; i < 7; i++) {
                double phase = age * .010 + i * Math.PI * 2.0 / 7.0;
                Vec3 a = right.scale(Math.cos(phase) * 5.95).add(up.scale(2.9 + Math.sin(phase) * 2.25)).subtract(forward.scale(2.0));
                Vec3 d = right.scale(Math.cos(phase + .34) * 5.95).add(up.scale(2.9 + Math.sin(phase + .34) * 2.25)).subtract(forward.scale(2.0));
                line(b, matrix, a, d, .012, 1.0F, .70F, .24F, alpha * .20F);
            }
        }
        drawVolley(b, matrix, forward, right, age, alpha);
        pose.popPose();
    }

    private static void drawVolley(BufferBuilder b, Matrix4f m, Vec3 forward, Vec3 right, float age, float alpha) {
        Vec3 worldOrigin = Vec3.ZERO;
        Vec3 worldUp = new Vec3(0.0D, 1.0D, 0.0D);
        for (int wave = 0; wave < GateProjectileLayout.VOLLEY_COUNT; wave++) {
            float launch = GateProjectileLayout.FIRST_VOLLEY_TICK
                    + wave * GateProjectileLayout.VOLLEY_INTERVAL_TICKS;
            float local = age - launch;
            if (local < 0.0F || local > GateProjectileLayout.PROJECTILE_TRAVEL_TICKS) continue;
            float fade = 1.0F - smooth((local - 22.0F) / 7.0F);
            for (int i = 0; i < GateProjectileLayout.PROJECTILE_COUNT; i++) {
                Vec3 tip = GateProjectileLayout.projectilePosition(worldOrigin, forward, right, wave, i, local);
                Vec3 flight = GateProjectileLayout.projectileDirection(worldOrigin, forward, right, wave, i, local);
                double swordLength = GateProjectileLayout.projectileLength(wave, i);
                Vec3 tail = tip.subtract(flight.scale(swordLength));

                // Each blade continuously rolls around its curved flight direction.
                Vec3 side = right.subtract(flight.scale(right.dot(flight)));
                if (side.lengthSqr() < 1.0E-6D) side = worldUp.cross(flight);
                side = side.normalize();
                Vec3 up = flight.cross(side).normalize();
                double spin = age * .235D + i * 1.71D + wave * .82D;
                Vec3 rolledSide = side.scale(Math.cos(spin)).add(up.scale(Math.sin(spin))).normalize();

                float bladeAlpha = alpha * fade;
                drawWeapon(b, m, tail, tip, flight, rolledSide, GateProjectileLayout.weaponType(wave, i), bladeAlpha);
                // Two tapered-looking gold streaks follow the sword instead of a straight static line.
                for (int streak = 1; streak <= 2; streak++) {
                    double ago = 1.0D + streak * 1.8D;
                    Vec3 trailTip = GateProjectileLayout.projectilePosition(worldOrigin, forward, right,
                            wave, i, local - ago);
                    Vec3 trailTail = trailTip.subtract(flight.scale(.46D + streak * .10D));
                    segment(b, m, trailTail, trailTip, .035D - streak * .008D,
                            1.0F, .78F, .28F, bladeAlpha * (.42F / streak));
                }
                sphereProxy(b, m, tip, .075D, bladeAlpha * .88F);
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
        Vec3 up = forward.cross(right).normalize();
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
                                float r, float age, float alpha, int index, int ornamentLevel) {
        Vec3 rear = c.subtract(forward.scale(.035));
        Vec3 front = c.add(forward.scale(.035));
        // Three thin bevels and a dark lens keep every miniature opening legible at 150-gate scale.
        ringSteps(b, m, rear, right, up, r * 1.04, .018, .58F, .30F, .08F, alpha * .48F, -age * .010 - index, 20);
        ringSteps(b, m, front, right, up, r, .026, 1.0F, .70F, .20F, alpha * .92F, age * .014 + index, 24);
        diskSteps(b, m, rear, right, up, r * .80, .38F, .18F, .025F, alpha * .35F, age * .008 + index, 18);
        if (ornamentLevel >= 1) {
            ringSteps(b, m, front, right, up, r * .66, .010, 1.0F, .88F, .46F,
                    alpha * .48F, -age * .022 + index * .4, 20);
            for (int k = 0; k < 8; k++) {
                double a = Math.PI * 2.0 * k / 8.0 + age * .003 * (index % 2 == 0 ? 1 : -1);
                Vec3 p0 = front.add(right.scale(Math.cos(a) * r * .88)).add(up.scale(Math.sin(a) * r * .88));
                Vec3 p1 = front.add(right.scale(Math.cos(a) * r * 1.13)).add(up.scale(Math.sin(a) * r * 1.13));
                line(b, m, p0, p1, .009, 1.0F, .78F, .31F, alpha * .48F);
            }
        }
        if (ornamentLevel >= 2) {
            float pulse = 1.0F + .06F * (float)Math.sin(age * .08F + index);
            ringSteps(b, m, front, right, up, r * (.43F * pulse), .009,
                    1.0F, .93F, .60F, alpha * .62F, age * -.025 + index, 16);
            for (int k = 0; k < 4; k++) {
                double a = Math.PI * .5 * k + age * .006;
                Vec3 p = front.add(right.scale(Math.cos(a) * r * .60)).add(up.scale(Math.sin(a) * r * .60));
                Vec3 pA = p.add(right.scale(.035 * r)), pB = p.add(up.scale(.055 * r));
                Vec3 pC = p.add(right.scale(-.035 * r)), pD = p.add(up.scale(-.055 * r));
                tri(b, m, pA, pB, pC, 1.0F, .80F, .34F, alpha * .56F);
                tri(b, m, pA, pC, pD, 1.0F, .80F, .34F, alpha * .56F);
            }
        }
    }

    private static void ring(BufferBuilder b, Matrix4f m, Vec3 c, Vec3 right, Vec3 up,
                             double radius, double width, float cr, float cg, float cb, float a, double phase) {
        ringSteps(b, m, c, right, up, radius, width, cr, cg, cb, a, phase, 48);
    }
    private static void ringSteps(BufferBuilder b, Matrix4f m, Vec3 c, Vec3 right, Vec3 up,
                                  double radius, double width, float cr, float cg, float cb,
                                  float a, double phase, int steps) {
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
        diskSteps(b, m, c, right, up, radius, cr, cg, cb, a, phase, 32);
    }
    private static void diskSteps(BufferBuilder b, Matrix4f m, Vec3 c, Vec3 right, Vec3 up,
                                 double radius, float cr, float cg, float cb, float a, double phase, int steps) {
        for (int i = 0; i < steps; i++) {
            double q0 = Math.PI * 2 * i / steps + phase, q1 = Math.PI * 2 * (i + 1) / steps + phase;
            Vec3 p0 = c.add(right.scale(Math.cos(q0) * radius)).add(up.scale(Math.sin(q0) * radius));
            Vec3 p1 = c.add(right.scale(Math.cos(q1) * radius)).add(up.scale(Math.sin(q1) * radius));
            tri(b, m, c, p0, p1, cr, cg, cb, a);
        }
    }
    /** Animated sword-trail segment rendered as a camera-facing ribbon. */
    private static void segment(BufferBuilder b, Matrix4f m, Vec3 a, Vec3 c, double w,
                                 float r, float g, float blue, float alpha) {
        Vec3 direction = c.subtract(a);
        if (direction.lengthSqr() < 1.0E-8D) return;
        Vec3 side = direction.cross(new Vec3(0.0D, 1.0D, 0.0D));
        if (side.lengthSqr() < 1.0E-6D) side = direction.cross(new Vec3(1.0D, 0.0D, 0.0D));
        side = side.normalize().scale(w);
        tri(b, m, a.add(side), a.subtract(side), c.add(side), r, g, blue, alpha);
        tri(b, m, a.subtract(side), c.subtract(side), c.add(side), r, g, blue, alpha);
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
