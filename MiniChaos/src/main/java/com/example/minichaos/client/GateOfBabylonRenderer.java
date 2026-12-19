package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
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
        java.util.List<GateOfBabylonVfx.Impact> impacts = GateOfBabylonVfx.impacts();
        if (all.isEmpty() && impacts.isEmpty()) return;
        Camera camera = event.getCamera();
        Vec3 cameraPos = camera.getPosition();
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
            // Full visual fidelity is used for every nearby caster; no nearest-two or quality-tier culling.
            for (GateOfBabylonVfx.Effect fx : all.values()) {
                double dx = fx.x - cameraPos.x, dy = fx.y - cameraPos.y, dz = fx.z - cameraPos.z;
                if (dx * dx + dy * dy + dz * dz <= RANGE_SQ) drawEffect(b, pose, cameraPos, fx);
            }
            for (GateOfBabylonVfx.Impact impact : impacts) {
                double dx = impact.x - cameraPos.x, dy = impact.y - cameraPos.y, dz = impact.z - cameraPos.z;
                if (dx * dx + dy * dy + dz * dz <= RANGE_SQ) drawImpact(b, pose, cameraPos, impact);
            }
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
        double yaw = Math.toRadians(fx.yaw), pitch = Math.toRadians(fx.pitch);
        Vec3 forward = new Vec3(-Math.sin(yaw)*Math.cos(pitch), -Math.sin(pitch),
                Math.cos(yaw)*Math.cos(pitch)).normalize();
        Vec3 right = new Vec3(Math.cos(yaw), 0, Math.sin(yaw)).normalize();
        Vec3 up = forward.cross(right).normalize();
        pose.pushPose();
        pose.translate(fx.x - cameraPos.x, fx.y - cameraPos.y, fx.z - cameraPos.z);
        Matrix4f matrix = pose.last().pose();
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
            drawGate(b, matrix, center, gateRight, gateUp, gateForward, radius, age, alpha * opening, i);
        }
        // A few long parallax filaments tie the 32-gate golden treasury together.
        {
            for (int i = 0; i < 9; i++) {
                double phase = age * .010 + i * Math.PI * 2.0 / 9.0;
                Vec3 a = right.scale(Math.cos(phase) * 5.95).add(up.scale(2.9 + Math.sin(phase) * 2.25)).subtract(forward.scale(2.0));
                Vec3 d = right.scale(Math.cos(phase + .34) * 5.95).add(up.scale(2.9 + Math.sin(phase + .34) * 2.25)).subtract(forward.scale(2.0));
                line(b, matrix, a, d, .012, 1.0F, .70F, .24F, alpha * .20F);
            }
        }
        drawVolley(b, matrix, forward, right, up, age, alpha);
        pose.popPose();
    }

    private static void drawVolley(BufferBuilder b, Matrix4f m, Vec3 forward, Vec3 right, Vec3 up, float age, float alpha) {
        Vec3 worldOrigin = Vec3.ZERO;
        for (int wave = 0; wave < GateProjectileLayout.VOLLEY_COUNT; wave++) {
            float launch = GateProjectileLayout.FIRST_VOLLEY_TICK
                    + wave * GateProjectileLayout.VOLLEY_INTERVAL_TICKS;
            float local = age - launch;
            if (local < 0.0F || local > GateProjectileLayout.PROJECTILE_TRAVEL_TICKS) continue;
            float fade = 1.0F - smooth((local - 22.0F) / 7.0F);
            for (int i = 0; i < GateProjectileLayout.PROJECTILE_COUNT; i++) {
                Vec3 tip = GateProjectileLayout.projectilePosition(worldOrigin, forward, right, up, wave, i, local);
                Vec3 flight = GateProjectileLayout.projectileDirection(worldOrigin, forward, right, up, wave, i, local);
                double swordLength = GateProjectileLayout.projectileLength(wave, i);
                Vec3 tail = tip.subtract(flight.scale(swordLength));

                // Each blade continuously rolls around its curved flight direction.
                Vec3 side = right.subtract(flight.scale(right.dot(flight)));
                if (side.lengthSqr() < 1.0E-6D) side = up.cross(flight);
                side = side.normalize();
                Vec3 bladeUp = flight.cross(side).normalize();
                double spin = age * .235D + i * 1.71D + wave * .82D;
                Vec3 rolledSide = side.scale(Math.cos(spin)).add(bladeUp.scale(Math.sin(spin))).normalize();

                float bladeAlpha = alpha * fade;
                drawWeapon(b, m, tail, tip, flight, rolledSide, GateProjectileLayout.weaponType(wave, i), bladeAlpha, age);
                // Five layered temporal echoes create a tapered, luminous wake behind every weapon.
                for (int streak = 1; streak <= 5; streak++) {
                    double ago = .7D + streak * 1.15D;
                    Vec3 trailTip = GateProjectileLayout.projectilePosition(worldOrigin, forward, right, up,
                            wave, i, local - ago);
                    Vec3 trailTail = trailTip.subtract(flight.scale(.34D + streak * .12D));
                    float trailAlpha = bladeAlpha * (.48F / streak);
                    segment(b, m, trailTail, trailTip, .043D - streak * .006D,
                            1.0F, .78F - streak * .035F, .28F + streak * .055F, trailAlpha);
                }
                Vec3 launchRune = tail.lerp(tip, .18D);
                ringSteps(b, m, launchRune, rolledSide, flight, .16D + .025D * Math.sin(age + i),
                        .012D, 1.0F, .88F, .48F, bladeAlpha * .40F, spin, 16);
                sphereProxy(b, m, tip, .075D, bladeAlpha * .88F);
            }
        }
    }
    /** Distinct treasure-arsenal silhouettes: sword, spear, arrow and dimensional lance. */
    private static void drawWeapon(BufferBuilder b, Matrix4f m, Vec3 tail, Vec3 tip,
                                   Vec3 forward, Vec3 right, int type, float alpha, float age) {
        Vec3 bladeBase = tail.lerp(tip, .28D);
        Vec3 shoulder = tail.lerp(tip, .70D);
        Vec3 weaponUp = forward.cross(right).normalize();
        switch (type) {
            case 0 -> drawRoyalSword(b, m, tail, tip, forward, right, alpha);
            case 1 -> { // Royal spear: faceted leaf head, long shaft, collar bands and rear stabilizers.
                Vec3 headBase = tip.subtract(forward.scale(.48D));
                Vec3 headLeft = headBase.add(right.scale(-.18D));
                Vec3 headRight = headBase.add(right.scale(.18D));
                Vec3 headSpine = headBase.add(right.scale(0.0D)).add(forward.scale(.025D));
                Vec3 headCrest = headBase.add(weaponUp.scale(.12D));
                Vec3 lowerCrest = headBase.add(weaponUp.scale(-.10D));
                tri(b, m, headLeft, headCrest, tip, 1.0F, .91F, .60F, alpha);
                tri(b, m, headCrest, headRight, tip, 1.0F, .64F, .17F, alpha);
                tri(b, m, headLeft, lowerCrest, headBase.add(forward.scale(-.11D)), .76F, .36F, .08F, alpha*.76F);
                tri(b, m, lowerCrest, headRight, headBase.add(forward.scale(-.11D)), .86F, .48F, .10F, alpha*.82F);
                line(b, m, headCrest, tip, .022D, 1.0F, .98F, .79F, alpha);
                tri(b, m, headBase.add(right.scale(-.19D)), headBase.add(right.scale(-.38D)).add(forward.scale(-.27D)),
                        headBase.add(forward.scale(-.10D)), .86F, .39F, .08F, alpha*.82F);
                tri(b, m, headBase.add(right.scale(.19D)), headBase.add(right.scale(.38D)).add(forward.scale(-.27D)),
                        headBase.add(forward.scale(-.10D)), .98F, .59F, .15F, alpha*.82F);
                rod(b, m, tail, headBase, .061D, right, .82F, .42F, .09F, alpha*.96F);
                line(b, m, tail, headBase, .022D, 1.0F, .95F, .66F, alpha);
                for (int band=0; band<4; band++) {
                    Vec3 wrap=tail.lerp(headBase,.20D+band*.16D);
                    line(b,m,wrap.add(right.scale(-.085D)),wrap.add(right.scale(.085D)),
                            .024D,1.0F,.77F,.29F,alpha*.88F);
                }
                Vec3 fin=tail.lerp(tip,.17D);
                tri(b,m,fin.add(right.scale(-.28D)),fin.add(right.scale(-.07D)),fin.subtract(forward.scale(.30D)),.82F,.35F,.08F,alpha*.82F);
                tri(b,m,fin.add(right.scale(.28D)),fin.add(right.scale(.07D)),fin.subtract(forward.scale(.30D)),.95F,.53F,.12F,alpha*.82F);
                sphereProxy(b,m,headBase,.075D,alpha*.75F);
            }
            case 2 -> { // Piercing arrow: diamond point, faceted socket, shaft and three separate fletches.
                Vec3 headBase = tip.subtract(forward.scale(.42D));
                Vec3 top = headBase.add(weaponUp.scale(.15D));
                Vec3 bottom = headBase.add(weaponUp.scale(-.15D));
                Vec3 left = headBase.add(right.scale(-.19D));
                Vec3 rightPoint = headBase.add(right.scale(.19D));
                tri(b,m,top,left,tip,1.0F,.91F,.57F,alpha);
                tri(b,m,left,bottom,tip,.87F,.48F,.10F,alpha*.94F);
                tri(b,m,bottom,rightPoint,tip,1.0F,.75F,.25F,alpha);
                tri(b,m,rightPoint,top,tip,1.0F,.95F,.68F,alpha);
                rod(b,m,tail,headBase,.047D,right,.89F,.49F,.10F,alpha);
                line(b,m,tail,headBase,.018D,1.0F,.91F,.58F,alpha);
                Vec3 fletch=tail.add(forward.scale(.18D));
                tri(b,m,fletch.add(right.scale(-.20D)),fletch,fletch.subtract(forward.scale(.38D)),.82F,.30F,.07F,alpha*.88F);
                tri(b,m,fletch.add(right.scale(.20D)),fletch,fletch.subtract(forward.scale(.38D)),.98F,.56F,.12F,alpha*.88F);
                tri(b,m,fletch.add(new Vec3(0,.16D,0)),fletch,fletch.subtract(forward.scale(.34D)),.74F,.36F,.12F,alpha*.80F);
                sphereProxy(b,m,headBase,.052D,alpha*.72F);
            }
            default -> { // Dimensional lance: broad royal cutting plane, luminous spine and rotating collars.
                Vec3 wideA = tail.add(right.scale(-.27D));
                Vec3 wideB = tail.add(right.scale(.27D));
                Vec3 shoulderA = tail.lerp(tip,.42D).add(right.scale(-.16D));
                Vec3 shoulderB = tail.lerp(tip,.42D).add(right.scale(.16D));
                tri(b,m,wideA,wideB,tip,.94F,.58F,.14F,alpha*.78F);
                tri(b,m,wideA,tip,shoulderA,1.0F,.88F,.42F,alpha);
                tri(b,m,wideB,shoulderB,tip,1.0F,.70F,.22F,alpha*.92F);
                tri(b,m,shoulderA,shoulderB,tip,.62F,.34F,.92F,alpha*.74F);
                line(b,m,tail,tip,.052D,.96F,.95F,.72F,alpha);
                // The lance has a raised central ridge and a second bevel so it reads as a solid relic.
                Vec3 ridgeA=tail.lerp(tip,.31D).add(weaponUp.scale(.105D));
                Vec3 ridgeB=tail.lerp(tip,.70D).add(weaponUp.scale(.072D));
                line(b,m,ridgeA,ridgeB,.020D,1.0F,.92F,.66F,alpha);
                tri(b,m,wideA,shoulderA,tail.lerp(tip,.16D).add(weaponUp.scale(.18D)),
                        .78F,.39F,.11F,alpha*.82F);
                tri(b,m,wideB,tail.lerp(tip,.16D).add(weaponUp.scale(.18D)),shoulderB,
                        .98F,.70F,.25F,alpha*.82F);
                Vec3 collar=tail.lerp(tip,.34D);
                for(int band=0;band<3;band++){
                    double q=age*.18+band*Math.PI*2.0/3.0;
                    Vec3 a=collar.add(right.scale(Math.cos(q)*.28D)).add(weaponUp.scale(Math.sin(q)*.11D));
                    Vec3 d=collar.add(right.scale(Math.cos(q+1.4)*.28D)).add(weaponUp.scale(Math.sin(q+1.4)*.11D));
                    line(b,m,a,d,.038D,.56F,.78F,1.0F,alpha*.92F);
                }
                sphereProxy(b,m,tip.subtract(forward.scale(.28D)),.11D,alpha*.84F);
            }
        }
        // Every weapon carries a cut royal jewel and a true volumetric spine highlight.
        Vec3 jewel = tail.lerp(tip, 0.20D);
        drawGem(b, m, jewel, forward, right, forward.cross(right).normalize(),
                type == 2 ? .085D : .14D, alpha);
        Vec3 glint = jewel.add(forward.scale(.045D));
        sphereProxy(b, m, glint, type == 2 ? .045D : .065D, alpha * .78F);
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
        rod(b, m, tail.lerp(tip, 0.23D), bladeBase, 0.067D, right, 0.25F, 0.13F, 0.075F, alpha);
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

    /** Eight-sided gold shaft with a subtle bevel; unlike a ribbon this has visible volume from all sides. */
    private static void rod(BufferBuilder b, Matrix4f m, Vec3 start, Vec3 end, double radius, Vec3 upHint,
                            float r, float g, float blue, float alpha) {
        Vec3 axis = end.subtract(start);
        if (axis.lengthSqr() < 1.0E-8D) return;
        axis = axis.normalize();
        Vec3 side = axis.cross(upHint);
        if (side.lengthSqr() < 1.0E-7D) side = axis.cross(new Vec3(1,0,0));
        side = side.normalize();
        Vec3 up = axis.cross(side).normalize();
        final int sides = 8;
        for (int i = 0; i < sides; i++) {
            double a0 = Math.PI * 2.0D * i / sides;
            double a1 = Math.PI * 2.0D * (i + 1) / sides;
            Vec3 p0 = start.add(side.scale(Math.cos(a0)*radius)).add(up.scale(Math.sin(a0)*radius));
            Vec3 p1 = start.add(side.scale(Math.cos(a1)*radius)).add(up.scale(Math.sin(a1)*radius));
            Vec3 q0 = end.add(side.scale(Math.cos(a0)*radius*.68D)).add(up.scale(Math.sin(a0)*radius*.68D));
            Vec3 q1 = end.add(side.scale(Math.cos(a1)*radius*.68D)).add(up.scale(Math.sin(a1)*radius*.68D));
            tri(b,m,p0,q0,q1,r,g,blue,alpha);
            tri(b,m,p0,q1,p1,r*.82F,g*.82F,blue*.82F,alpha);
        }
    }

    /** Small octahedral jewel with alternating warm-gold and pale facets. */
    private static void drawGem(BufferBuilder b, Matrix4f m, Vec3 c, Vec3 axis, Vec3 right, Vec3 up,
                                double size, float alpha) {
        Vec3 n = axis.normalize();
        Vec3 u = right.subtract(n.scale(right.dot(n)));
        if (u.lengthSqr() < 1.0E-7D) u = up.cross(n);
        u = u.normalize();
        Vec3 v = n.cross(u).normalize();
        Vec3 top = c.add(n.scale(size*1.45D));
        Vec3 bottom = c.subtract(n.scale(size*1.10D));
        Vec3[] ring = new Vec3[4];
        for (int i=0;i<4;i++) {
            double a = Math.PI*.25D + i*Math.PI*.5D;
            ring[i] = c.add(u.scale(Math.cos(a)*size)).add(v.scale(Math.sin(a)*size));
        }
        for (int i=0;i<4;i++) {
            int next=(i+1)%4;
            tri(b,m,top,ring[i],ring[next],1.0F,.92F,.60F,alpha);
            tri(b,m,bottom,ring[next],ring[i],.92F,.50F,.12F,alpha*.92F);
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
        Vec3 rear = c.subtract(forward.scale(.11));
        Vec3 mid = c.subtract(forward.scale(.035));
        Vec3 front = c.add(forward.scale(.055));
        double rotation = age * (.018 + (index % 3) * .002) * (index % 2 == 0 ? 1.0 : -1.0);
        float pulse = 1.0F + .065F * (float)Math.sin(age * .105F + index * .37F);
        // A visible depth stack: dark recessed aperture, molten inner lens, and raised three-part gold rim.
        diskSteps(b, m, rear, right, up, r * .87, .045F, .020F, .045F, alpha * .62F, rotation, 48);
        diskSteps(b, m, mid, right, up, r * .62, .12F, .045F, .13F, alpha * .28F, -rotation * 1.7, 48);
        ringSteps(b, m, rear, right, up, r * 1.10, .030, .52F, .24F, .065F, alpha * .72F, -rotation, 48);
        ringSteps(b, m, mid, right, up, r * .94, .042, 1.0F, .62F, .13F, alpha * .96F, rotation * 1.25, 56);
        ringSteps(b, m, front, right, up, r * .78 * pulse, .026, 1.0F, .91F, .53F, alpha, -rotation * 1.55, 56);
        ringSteps(b, m, front, right, up, r * .54, .014, .68F, .84F, 1.0F, alpha * .68F, rotation * 2.3, 48);
        diskSteps(b, m, front, right, up, r * .25, .92F, .65F, .25F, alpha * .16F, rotation * 2.8, 36);

        // A pair of contra-rotating spiral currents creates a visible dimensional tunnel inside each gate.
        for (int spiral = 0; spiral < 2; spiral++) {
            Vec3 previous = rear.add(forward.scale(.012));
            for (int step = 1; step <= 36; step++) {
                double u = step / 36.0;
                double a = rotation * (spiral == 0 ? 1.0 : -1.35) + index * .31
                        + u * Math.PI * (spiral == 0 ? 5.0 : 4.0) + spiral * Math.PI;
                double radius = r * (.10 + .66 * u);
                Vec3 next = rear.add(forward.scale(.02 + .12 * u))
                        .add(right.scale(Math.cos(a) * radius)).add(up.scale(Math.sin(a) * radius));
                segment(b, m, previous, next, .012 + .008 * u,
                        spiral == 0 ? 1.0F : .36F, spiral == 0 ? .72F : .72F,
                        spiral == 0 ? .24F : 1.0F, alpha * (.56F - .22F * (float)u));
                previous = next;
            }
        }
        // Twelve raised rim teeth and four anchor runes give the portal a crafted royal frame.
        for (int k = 0; k < 12; k++) {
            double a = Math.PI * 2.0 * k / 12.0 + rotation * .22;
            Vec3 p0 = front.add(right.scale(Math.cos(a) * r * .88)).add(up.scale(Math.sin(a) * r * .88));
            Vec3 p1 = front.add(right.scale(Math.cos(a) * r * 1.17)).add(up.scale(Math.sin(a) * r * 1.17));
            line(b, m, p0, p1, .014, 1.0F, .79F, .32F, alpha * .72F);
        }
        for (int k = 0; k < 4; k++) {
            double a = Math.PI * .5 * k + rotation * .38;
            Vec3 p = front.add(right.scale(Math.cos(a) * r * .60)).add(up.scale(Math.sin(a) * r * .60));
            Vec3 pA = p.add(right.scale(.075 * r)), pB = p.add(up.scale(.12 * r));
            Vec3 pC = p.add(right.scale(-.075 * r)), pD = p.add(up.scale(-.12 * r));
            tri(b, m, pA, pB, pC, 1.0F, .88F, .47F, alpha * .86F);
            tri(b, m, pA, pC, pD, 1.0F, .88F, .47F, alpha * .86F);
        }
        // Fine filaments arc across the lens, animated independently from the outer ring.
        for (int thread = 0; thread < 3; thread++) {
            double phase = rotation * (thread + 1.0) + index * .7;
            Vec3 prev = rear.add(forward.scale(.10));
            for (int k = 1; k <= 18; k++) {
                double u = k / 18.0, a = phase + u * Math.PI * 2.0;
                Vec3 next = rear.add(forward.scale(.105))
                        .add(right.scale(Math.cos(a) * r * (.18 + .36 * Math.sin(u * Math.PI))))
                        .add(up.scale(Math.sin(a) * r * (.18 + .36 * Math.sin(u * Math.PI))));
                segment(b, m, prev, next, .008, .92F, .74F, 1.0F, alpha * .34F);
                prev = next;
            }
        }
    }

    private static void drawImpact(BufferBuilder b, PoseStack pose, Vec3 cameraPos, GateOfBabylonVfx.Impact impact) {
        float age = impact.ageTicks();
        if (age < 0.0F || age > 34.0F) return;
        float fade = 1.0F - smooth(age / 34.0F);
        double radius = .35D + age * .19D;
        Vec3 center = new Vec3(impact.x - cameraPos.x, impact.y - cameraPos.y, impact.z - cameraPos.z);
        pose.pushPose();
        pose.translate(0.0D, 0.0D, 0.0D);
        Matrix4f matrix = pose.last().pose();
        Vec3 right = new Vec3(1, 0, 0), up = new Vec3(0, 1, 0), normal = new Vec3(0, 0, 1);
        float[][] palette = {{1.0F,.76F,.28F},{1.0F,.91F,.58F},{.62F,.82F,1.0F},{.88F,.56F,1.0F}};
        float[] color = palette[Math.floorMod(impact.weaponType, palette.length)];
        ringSteps(b, matrix, center, right, up, radius, .055, color[0], color[1], color[2], .78F * fade, age * .11, 56);
        ringSteps(b, matrix, center.add(0,0,-.06), right, up, radius * .62, .035, 1.0F, .94F, .72F, .62F * fade, -age * .15, 48);
        ringSteps(b, matrix, center.add(0,0,.06), right, up, radius * 1.28, .018, color[0], color[1], color[2], .38F * fade, age * .08, 44);
        for (int ray = 0; ray < 12; ray++) {
            double a = ray * Math.PI / 6.0 + age * .035;
            Vec3 direction = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            Vec3 a0 = center.add(direction.scale(radius * .30));
            Vec3 a1 = center.add(direction.scale(radius * (1.05 + .22 * Math.sin(age * .16 + ray))));
            segment(b, matrix, a0, a1, .035, color[0], color[1], color[2], .68F * fade);
        }
        for (int shard = 0; shard < 6; shard++) {
            double a = shard * Math.PI / 3.0 - age * .045;
            Vec3 radial = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            Vec3 p0 = center.add(radial.scale(radius * .72));
            Vec3 p1 = center.add(radial.scale(radius * 1.15)).add(normal.scale(.18 * Math.sin(age * .2 + shard)));
            Vec3 p2 = p1.add(radial.cross(normal).scale(.13));
            tri(b, matrix, p0, p1, p2, 1.0F, .88F, .52F, .62F * fade);
        }
        pose.popPose();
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
