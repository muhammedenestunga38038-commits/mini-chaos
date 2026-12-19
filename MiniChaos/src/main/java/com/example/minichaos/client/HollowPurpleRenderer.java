package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.registry.MiniChaosClientConfig;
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
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import java.util.Map;

/** Custom world-space 3D geometry for the Hollow Purple cinematic. */
@Mod.EventBusSubscriber(modid=MiniChaos.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class HollowPurpleRenderer {
    private static int quality() {
        try { return MiniChaosClientConfig.VFX_QUALITY.get(); }
        catch (RuntimeException ignored) { return 1; }
    }
    private static int detail(int low, int balanced, int high) {
        return switch (quality()) { case 0 -> low; case 2 -> high; default -> balanced; };
    }
    private static double rangeSq() {
        double range = detail(90, 128, 160);
        return range * range;
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        Map<Integer,HollowPurpleVfx.Effect> all=HollowPurpleVfx.active();
        if(all.isEmpty())return;
        Camera camera=event.getCamera();
        Vec3 cameraPos=camera.getPosition();
        double rangeSq = rangeSq();
        int maxEffects = detail(1, 2, 3);
        int visibleEffects = 0;
        for (HollowPurpleVfx.Effect fx : all.values()) {
            double dx=fx.x-cameraPos.x, dy=fx.y-cameraPos.y, dz=fx.z-cameraPos.z;
            if (dx*dx+dy*dy+dz*dz <= rangeSq && ++visibleEffects >= maxEffects) break;
        }
        if (visibleEffects == 0) return;
        PoseStack pose=event.getPoseStack();
        Tesselator tess=Tesselator.getInstance();
        BufferBuilder b=tess.getBuilder();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableCull();
        ShaderInstance plasmaShader = HollowPurpleShader.get();
        if (plasmaShader != null) {
            RenderSystem.setShader(() -> plasmaShader);
            if (plasmaShader.getUniform("Time") != null) {
                plasmaShader.getUniform("Time").set((System.nanoTime() % 120_000_000_000L) / 1_000_000_000.0F);
            }
            if (plasmaShader.getUniform("CameraPos") != null) {
                plasmaShader.getUniform("CameraPos").set((float) cameraPos.x, (float) cameraPos.y, (float) cameraPos.z);
            }
        } else {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
        }
        b.begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_COLOR);
        try{
            // Limit simultaneous full geometry passes; the a small simultaneous-cast cap limits CPU mesh generation.
            int rendered = 0;
            for(HollowPurpleVfx.Effect fx:all.values()){
                double dx=fx.x-cameraPos.x,dy=fx.y-cameraPos.y,dz=fx.z-cameraPos.z;
                if(dx*dx+dy*dy+dz*dz<=rangeSq && rendered < maxEffects) {
                    drawEffect(b,pose,cameraPos,fx);
                    rendered++;
                }
            }
            BufferUploader.drawWithShader(b.end());
        }finally{
            RenderSystem.depthMask(true);RenderSystem.enableCull();RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();RenderSystem.disableBlend();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
        }
    }
    private static void drawEffect(BufferBuilder b,PoseStack pose,Vec3 cameraPos,HollowPurpleVfx.Effect fx){
        Vec3 origin=new Vec3(fx.x,fx.y,fx.z);
        float t=fx.ageTicks();
        double yaw=Math.toRadians(fx.yaw), pitch=Math.toRadians(fx.pitch);
        Vec3 forward=new Vec3(-Math.sin(yaw)*Math.cos(pitch),-Math.sin(pitch),Math.cos(yaw)*Math.cos(pitch)).normalize();
        Vec3 right=new Vec3(Math.cos(yaw),0,Math.sin(yaw)).normalize();
        Vec3 up=forward.cross(right).normalize();
        pose.pushPose();
        pose.translate(origin.x-cameraPos.x,origin.y-cameraPos.y,origin.z-cameraPos.z);
        Matrix4f m=pose.last().pose();
        switch (fx.stage) {
            case 0 -> sourceFormation(b, m, t, right, up, forward, true);
            case 1 -> sourceFormation(b, m, t, right, up, forward, false);
            case 2 -> mergeFormation(b, m, t, right, up, forward);
            case 3 -> singularity(b, m, t, right, up, forward);
            case 4 -> projection(b, m, t, right, up, forward, fx.currentProjectileDistance(),
                    fx.projectileStopped, fx.currentImpactAge());
            case 5 -> {
                float impactAge = fx.currentImpactAge();
                impactBurst(b, m, impactAge >= 0.0F ? impactAge : t,
                        right, up, forward, fx.projectileDistance);
            }
            default -> { }
        }
        pose.popPose();
    }
    /** Blue: a distinct attraction sphere, inward-curving filaments and compact orbit shells. */
    private static void sourceFormation(BufferBuilder b, Matrix4f m, float t,
                                        Vec3 right, Vec3 up, Vec3 f, boolean bluePolarity) {
        float polarity = bluePolarity ? 1.0F : -1.0F;
        float pulse = 1.0F + 0.055F * (float)Math.sin(t * 0.18F);
        Vec3 hand = new Vec3(0.0D, 1.48D, 0.0D).add(f.scale(1.82D));
        Vec3 center = hand.add(right.scale(-0.82D * polarity)).add(up.scale(0.12D * Math.sin(t * 0.06D)));
        float cr = bluePolarity ? 0.10F : 1.0F;
        float cg = bluePolarity ? 0.48F : 0.10F;
        float cb = bluePolarity ? 1.0F : 0.18F;
        float alpha = smooth(t / 12.0F);

        sphere(b, m, center, 0.66D * pulse, cr * 0.55F, cg * 0.55F, cb, 0.22F * alpha, 24, 32);
        sphere(b, m, center, 0.47D * pulse, cr, cg, cb, 0.56F * alpha, 22, 30);
        sphere(b, m, center, 0.235D, bluePolarity ? 0.62F : 1.0F,
                bluePolarity ? 0.88F : 0.68F, bluePolarity ? 1.0F : 0.72F, 0.78F * alpha, 18, 24);

        Vec3 planeA = right.scale(Math.cos(t * 0.052D)).add(up.scale(Math.sin(t * 0.052D))).normalize();
        Vec3 planeB = right.scale(Math.cos(-t * 0.041D + 0.8D)).add(up.scale(Math.sin(-t * 0.041D + 0.8D))).normalize();
        torus(b, m, center, 0.64F, 0.035F, f, cr, cg, cb, 0.62F * alpha);
        torus(b, m, center, 0.49F, 0.028F, planeA, cr, cg, cb, 0.58F * alpha);
        torus(b, m, center, 0.34F, 0.021F, planeB, 0.82F, 0.78F, 1.0F, 0.46F * alpha);

        // The lower circular field gives each source its own readable point of origin.
        Vec3 ground = new Vec3(0.0D, 0.10D, 0.0D).add(f.scale(1.38D)).add(right.scale(-0.92D * polarity));
        torus(b, m, ground, 0.82F + 0.10F * (float)Math.sin(t * 0.09F), 0.026F,
                up, cr, cg, cb, 0.34F * alpha);

        int strands = detail(5, 8, 11);
        for (int i = 0; i < strands; i++) {
            double a = t * (bluePolarity ? 0.060D : -0.058D) + i * Math.PI * 2.0D / strands;
            Vec3 outer = center.add(right.scale(Math.cos(a) * 1.05D))
                    .add(up.scale(Math.sin(a) * 0.78D)).add(f.scale(0.16D * Math.sin(a * 2.0D)));
            Vec3 inner = center.add(right.scale(Math.cos(a + 0.78D) * 0.34D))
                    .add(up.scale(Math.sin(a + 0.78D) * 0.28D)).add(f.scale(0.12D));
            arc(b, m, outer, inner, f, 0.018D, cr, cg, cb, 0.56F * alpha);
        }
    }

    /** Blue and Red close from opposite sides and collapse into a single violet-white core. */
    private static void mergeFormation(BufferBuilder b, Matrix4f m, float t,
                                       Vec3 right, Vec3 up, Vec3 f) {
        float merge = smooth(t / 100.0F);
        float sourceFade = 1.0F - smooth((merge - 0.56F) / 0.44F);
        float pulse = 1.0F + 0.045F * (float)Math.sin(t * 0.24F);
        Vec3 hand = new Vec3(0.0D, 1.48D, 0.0D).add(f.scale(1.82D));
        double separation = 0.98D * (1.0D - merge);
        Vec3 blue = hand.add(right.scale(-separation));
        Vec3 red = hand.add(right.scale(separation));
        sphere(b, m, blue, 0.48D * pulse, 0.10F, 0.43F, 1.0F, 0.65F * sourceFade, 20, 28);
        sphere(b, m, red, 0.48D * pulse, 1.0F, 0.10F, 0.20F, 0.65F * sourceFade, 20, 28);
        sphere(b, m, blue, 0.23D, 0.72F, 0.92F, 1.0F, 0.76F * sourceFade, 16, 22);
        sphere(b, m, red, 0.23D, 1.0F, 0.72F, 0.72F, 0.76F * sourceFade, 16, 22);

        float coreAlpha = smooth((merge - 0.34F) / 0.66F);
        Vec3 core = hand.add(f.scale(0.12D));
        sphere(b, m, core, 0.22D + 0.92D * coreAlpha, 0.23F, 0.035F, 0.60F, 0.28F * coreAlpha, 28, 38);
        sphere(b, m, core, 0.16D + 0.61D * coreAlpha, 0.56F, 0.34F, 0.96F, 0.44F * coreAlpha, 26, 36);
        sphere(b, m, core, 0.10D + 0.30D * coreAlpha, 0.88F, 0.82F, 1.0F, 0.64F * coreAlpha, 22, 30);
        sphere(b, m, core, 0.10D + 0.13D * coreAlpha, 1.0F, 0.99F, 1.0F, 0.82F * coreAlpha, 18, 24);

        for (int polarity = 0; polarity < 2; polarity++) {
            Vec3 source = polarity == 0 ? blue : red;
            float r = polarity == 0 ? 0.13F : 1.0F;
            float g = polarity == 0 ? 0.56F : 0.15F;
            float bl = polarity == 0 ? 1.0F : 0.23F;
            for (int strand = 0; strand < detail(3, 5, 7); strand++) {
                Vec3 previous = source;
                int steps = detail(14, 22, 28);
                for (int step = 1; step <= steps; step++) {
                    double u = step / (double)steps;
                    double phase = t * 0.08D + u * Math.PI * 3.0D + strand * Math.PI * 2.0D / 5.0D;
                    Vec3 centre = source.lerp(core, u);
                    Vec3 next = centre.add(right.scale(Math.cos(phase) * (0.18D + 0.42D * (1.0D - u))))
                            .add(up.scale(Math.sin(phase) * (0.16D + 0.34D * (1.0D - u))));
                    segment(b, m, previous, next, 0.022D, r, g, bl, 0.68F * (1.0F - 0.35F * coreAlpha));
                    previous = next;
                }
            }
        }
        if (merge > 0.72F) {
            float flash = smooth((merge - 0.72F) / 0.28F);
            torus(b, m, core, 1.38F, 0.055F, f, 0.72F, 0.50F, 1.0F, 0.58F * flash);
            for (int i = 0; i < 10; i++) {
                double a = i * Math.PI * 2.0D / 10.0D + t * 0.035D;
                Vec3 radial = right.scale(Math.cos(a)).add(up.scale(Math.sin(a))).normalize();
                segment(b, m, core.add(radial.scale(0.55D)), core.add(radial.scale(1.42D)),
                        0.026D, 0.85F, 0.75F, 1.0F, 0.62F * flash);
            }
        }
    }

    /** The completed Hollow Purple orb: dense centre, intersecting 3D rings and surface arcs. */
    private static void singularity(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 up,Vec3 f){
        float pulse=1f+.045f*(float)Math.sin(t*.13f);
        Vec3 c=new Vec3(0,1.48,0).add(f.scale(1.92));
        sphere(b,m,c,1.38*pulse,.12f,.012f,.40f,.13f,34,46);
        sphere(b,m,c,1.10*pulse,.28f,.045f,.68f,.24f,32,44);
        sphere(b,m,c,.82*pulse,.50f,.22f,.92f,.36f,30,40);
        sphere(b,m,c,.55*pulse,.74f,.66f,1f,.52f,26,36);
        sphere(b,m,c,.31*pulse,.93f,.90f,1f,.66f,22,30);
        sphere(b,m,c,.13*pulse,1f,.99f,1f,.88f,18,24);
        int arcs=detail(9,14,20);
        for(int i=0;i<arcs;i++){
            double q=t*.026+i*Math.PI*2.0/arcs;
            Vec3 a=c.add(right.scale(Math.cos(q)*.72)).add(f.scale(Math.sin(q)*.55)).add(up.scale(.28*Math.sin(q*1.9)));
            Vec3 d=c.add(right.scale(Math.cos(q+.76)*1.36)).add(f.scale(Math.sin(q+.76)*.94)).add(up.scale(.42*Math.cos(q*1.3)));
            arc(b,m,a,d,up,.017,.76f,.58f,1f,.52f);
        }
        Vec3 ringA=right.scale(Math.cos(t*.032D)).add(up.scale(Math.sin(t*.032D))).normalize();
        Vec3 ringB=right.scale(Math.cos(-t*.027D+1.1D)).add(up.scale(Math.sin(-t*.027D+1.1D))).normalize();
        torus(b,m,c,1.28F,.052F,f,.70F,.42F,1.0F,.58F);
        torus(b,m,c,1.04F,.042F,ringA,.42F,.62F,1.0F,.52F);
        torus(b,m,c,.78F,.031F,ringB,.84F,.72F,1.0F,.48F);
        torus(b,m,c,.52F,.024F,right,.92F,.82F,1.0F,.42F);
        for(int i=0;i<detail(8,12,16);i++){
            double q=i*Math.PI*2.0/detail(8,12,16)+t*.012D;
            Vec3 from=c.add(right.scale(Math.cos(q)*1.46)).add(up.scale(Math.sin(q)*1.46));
            Vec3 to=c.add(right.scale(Math.cos(q+.42)*.48)).add(up.scale(Math.sin(q+.42)*.48)).add(f.scale(.18));
            segment(b,m,from,to,.024,.82f,.74f,1f,.48f);
        }
    }

    /**
     * A compact moving Hollow Purple sphere. Only a short energy wake follows it; the
     * projectile silhouette never becomes a 66-block-long beam or a screen-filling shell.
     */
    private static void projection(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 up,Vec3 f,
                                   double travelDistance,boolean stopped,float impactAge){
        Vec3 start=new Vec3(0,1.48,0).add(f.scale(1.82));
        Vec3 center=start.add(f.scale(Math.max(3.0D,Math.min(66.0D,travelDistance))));
        float pulse=1.0F+0.035F*(float)Math.sin(t*.29F);
        float reveal=smooth(t/2.5F);

        // Dense layered volume: a dark violet boundary, a luminous lavender shell,
        // and a concentrated near-white core keep the orb readable at range.
        sphere(b,m,center,2.42D*pulse,.14F,.018F,.43F,.14F*reveal,34,44);
        sphere(b,m,center,1.96D*pulse,.31F,.075F,.72F,.20F*reveal,32,42);
        sphere(b,m,center,1.48D*pulse,.52F,.31F,.92F,.27F*reveal,30,40);
        sphere(b,m,center,.98D*pulse,.73F,.62F,1.0F,.34F*reveal,26,36);
        sphere(b,m,center,.52D*pulse,.89F,.84F,1.0F,.43F*reveal,22,30);
        sphere(b,m,center,.205D*pulse,1.0F,.985F,1.0F,.58F*reveal,18,24);

        // Intersecting, independently rotating 3D toroids form the recognizable energy shell.
        Vec3 ringA=right.scale(Math.cos(t*.055D)).add(up.scale(Math.sin(t*.055D))).normalize();
        Vec3 ringB=right.scale(Math.cos(-t*.043D+.9D)).add(up.scale(Math.sin(-t*.043D+.9D))).normalize();
        torus(b,m,center,1.94F,.052F,f,.52F,.28F,1.0F,.48F*reveal);
        torus(b,m,center,1.49F,.040F,ringA,.42F,.58F,1.0F,.43F*reveal);
        torus(b,m,center,1.08F,.032F,ringB,.82F,.70F,1.0F,.46F*reveal);
        torus(b,m,center,.70F,.024F,right,.78F,.60F,1.0F,.38F*reveal);

        // Fine curved arcs sit close to the surface instead of streaming across the world.
        int arcs=detail(5,7,9);
        for(int i=0;i<arcs;i++){
            double a=t*.035D+i*Math.PI*2.0D/arcs;
            Vec3 radial=right.scale(Math.cos(a)).add(up.scale(Math.sin(a))).normalize();
            Vec3 p0=center.add(radial.scale(1.45D)).add(f.scale(.30D*Math.sin(a*2.0D)));
            Vec3 p1=center.add(radial.scale(2.26D)).add(f.scale(.22D*Math.cos(a*1.7D)));
            arc(b,m,p0,p1,f,.014D,.72F,.58F,1.0F,.38F*reveal);
        }
        int innerFilaments=detail(3,4,6);
        for(int i=0;i<innerFilaments;i++){
            double a=t*.07D+i*Math.PI*2.0D/innerFilaments;
            Vec3 a0=center.add(right.scale(Math.cos(a)*1.52D)).add(up.scale(Math.sin(a)*1.52D));
            Vec3 a1=center.add(right.scale(Math.cos(a+1.0D)*.48D))
                    .add(up.scale(Math.sin(a+1.0D)*.48D)).add(f.scale(.25D));
            segment(b,m,a0,a1,.018D,.88F,.78F,1.0F,.42F*reveal);
        }

        // A short attached wake emphasizes motion without creating the long beam-like tail.
        Vec3 wakeStart=center.subtract(f.scale(2.55D));
        taperedTube(b,m,wakeStart,f,0.98D,.34D,.018D,.34F,.12F,.82F,.13F*reveal);
        taperedTube(b,m,wakeStart.add(f.scale(.05D)),f,0.88D,.16D,.008D,.78F,.67F,1.0F,.19F*reveal);
        for(int strand=0;strand<2;strand++){
            Vec3 previous=wakeStart.add(right.scale((strand==0?-1:1)*.12D));
            for(int step=1;step<=10;step++){
                double u=step/10.0D;
                double phase=t*.075D+u*Math.PI*2.25D+strand*Math.PI;
                Vec3 next=wakeStart.add(f.scale(.92D*u))
                        .add(right.scale(Math.cos(phase)*(.045D+.055D*u)))
                        .add(up.scale(Math.sin(phase)*(.035D+.045D*u)));
                segment(b,m,previous,next,.014D,.68F,.55F,1.0F,.30F*reveal);
                previous=next;
            }
        }

        // When the sphere reaches its range or meets a wall, its expanding impact halo
        // blooms at the exact server-reported stop point.
        if(impactAge>=0.0F){
            float fade=1.0F-smooth(impactAge/58.0F);
            float expansion=1.1F+Math.min(7.0F,impactAge*.24F);
            sphere(b,m,center,Math.min(8.6D,expansion*1.12D),.34F,.12F,.86F,.20F*fade,24,32);
            sphere(b,m,center,Math.min(5.2D,expansion*.68D),.68F,.48F,1.0F,.25F*fade,22,30);
            sphere(b,m,center,Math.max(.28D,1.15D-impactAge*.012D),.92F,.86F,1.0F,.54F*fade,18,24);
            torus(b,m,center,(float)Math.min(8.0D,expansion),.075F,f,.77F,.50F,1.0F,.56F*fade);
            torus(b,m,center,(float)Math.min(6.0D,expansion*.76D),.048F,ringA,.48F,.68F,1.0F,.46F*fade);
            int spokes=detail(8,12,16);
            for(int i=0;i<spokes;i++){
                double a=i*Math.PI*2.0D/spokes+impactAge*.013D;
                Vec3 radial=right.scale(Math.cos(a)).add(up.scale(Math.sin(a))).normalize();
                Vec3 from=center.add(radial.scale(.7D));
                Vec3 to=center.add(radial.scale(expansion*(.84D+.12D*Math.sin(i*1.7D))));
                segment(b,m,from,to,.042D,.88F,.70F,1.0F,.48F*fade);
            }
        }
    }

    /** Large but clean purple-white impact: central flash, 3D shells and a ground shock ring. */
    private static void impactBurst(BufferBuilder b,Matrix4f m,float t,Vec3 right,Vec3 up,Vec3 f,
                                    double travelledDistance){
        float fade=1.0F-smooth(t/140.0F);
        float expansion=(float)(1.0D+7.0D*smooth(t/74.0F));
        Vec3 impact=new Vec3(0,1.48,0).add(f.scale(1.82D+Math.max(3.0D,Math.min(66.0D,travelledDistance))));
        float coreFade=1.0F-smooth(t/28.0F);
        sphere(b,m,impact,1.18D-.42D*smooth(t/32.0F),.96F,.91F,1.0F,.76F*fade,24,32);
        sphere(b,m,impact,2.25D*smooth(t/18.0F)+.25D,.48F,.23F,.94F,.28F*fade,26,36);
        sphere(b,m,impact,1.55D*smooth(t/20.0F)+.18D,.75F,.61F,1.0F,.34F*fade,24,34);

        // Three expanding shells make the hit read as a spherical detonation, not a beam end.
        torus(b,m,impact,expansion,.082F,up,.76F,.46F,1.0F,.60F*fade);
        torus(b,m,impact,expansion*.73F,.060F,f,.92F,.76F,1.0F,.52F*fade);
        torus(b,m,impact,expansion*.48F,.045F,right,.48F,.30F,.92F,.48F*fade);
        torus(b,m,impact,expansion*.34F,.032F,up,.94F,.84F,1.0F,.44F*fade);

        int spokes=detail(12,18,24);
        for(int i=0;i<spokes;i++){
            double a=i*Math.PI*2.0D/spokes+t*.008D;
            Vec3 radial=right.scale(Math.cos(a)).add(up.scale(Math.sin(a))).normalize();
            double reach=expansion*(.82D+.12D*Math.sin(i*1.71D));
            Vec3 start=impact.add(radial.scale(.62D));
            Vec3 end=impact.add(radial.scale(reach));
            segment(b,m,start,end,.036D,.90F,.72F,1.0F,.58F*fade);
            if((i&1)==0){
                Vec3 branch=impact.add(radial.scale(reach*.72D)).add(f.scale(.30D*Math.sin(a*3.0D)));
                Vec3 branchEnd=branch.add(radial.scale(.62D)).add(up.scale(.34D*Math.cos(a*2.0D)));
                segment(b,m,branch,branchEnd,.020D,.68F,.52F,1.0F,.42F*fade);
            }
        }
        // A horizontal shock ring is centred at ground height and grows out from the hit.
        Vec3 groundImpact=new Vec3(impact.x, impact.y-1.36D, impact.z);
        torus(b,m,groundImpact,expansion*.86F,.064F,up,.76F,.54F,1.0F,.54F*fade);
        torus(b,m,groundImpact,expansion*.57F,.040F,up,.96F,.84F,1.0F,.42F*fade);

        int shards=detail(7,11,15);
        for(int i=0;i<shards;i++){
            double a=i*Math.PI*2.0D/shards+t*.014D;
            Vec3 radial=right.scale(Math.cos(a)).add(up.scale(Math.sin(a))).normalize();
            double distance=1.2D+Math.min(5.2D,t*.055D);
            Vec3 shard=impact.add(radial.scale(distance)).add(f.scale(.22D*Math.sin(a*2.0D+t*.035D)));
            sphere(b,m,shard,.075D*(1.0D-.35D*smooth(t/100.0F)),.76F,.62F,1.0F,.48F*fade,8,10);
            segment(b,m,shard,shard.add(radial.scale(.35D)),.026D,.86F,.76F,1.0F,.40F*fade);
        }
        sphere(b,m,impact,.30D,.97F,.94F,1.0F,.50F*coreFade,16,22);
    }
    private static void sphere(BufferBuilder b,Matrix4f m,Vec3 c,double r,float cr,float cg,float cb,float alpha,int rings,int sides){
        double meshScale = quality() == 0 ? 0.58D : quality() == 2 ? 1.0D : 0.76D;
        rings = Math.max(7, (int)Math.round(rings * meshScale));
        sides = Math.max(10, (int)Math.round(sides * meshScale));
        for(int y=0;y<rings;y++){double p0=-Math.PI/2+Math.PI*y/rings,p1=-Math.PI/2+Math.PI*(y+1)/rings;
            for(int x=0;x<sides;x++){double q0=2*Math.PI*x/sides,q1=2*Math.PI*(x+1)/sides;
                Vec3 a=sp(c,r,p0,q0),bb=sp(c,r,p1,q0),cc=sp(c,r,p1,q1),d=sp(c,r,p0,q1);
                tri(b,m,a,bb,cc,cr,cg,cb,alpha);tri(b,m,a,cc,d,cr,cg,cb,alpha);
            }}
    }
    private static Vec3 sp(Vec3 c,double r,double p,double q){return c.add(r*Math.cos(p)*Math.cos(q),r*Math.sin(p),r*Math.cos(p)*Math.sin(q));}
    private static void torus(BufferBuilder b,Matrix4f m,Vec3 c,float major,float minor,Vec3 normal,float r,float g,float blue,float alpha){
        Vec3 n=normal.normalize(),u=Math.abs(n.y)<.9?new Vec3(0,1,0).cross(n).normalize():new Vec3(1,0,0);Vec3 v=n.cross(u).normalize();int seg=detail(36,60,88),side=detail(8,10,12);
        for(int i=0;i<seg;i++)for(int j=0;j<side;j++){
            Vec3 a=tor(c,u,v,major,minor,i,j,seg,side),bb=tor(c,u,v,major,minor,i+1,j,seg,side),cc=tor(c,u,v,major,minor,i+1,j+1,seg,side),d=tor(c,u,v,major,minor,i,j+1,seg,side);
            tri(b,m,a,bb,cc,r,g,blue,alpha);tri(b,m,a,cc,d,r,g,blue,alpha);
        }
    }
    private static Vec3 tor(Vec3 c,Vec3 u,Vec3 v,float major,float minor,int i,int j,int seg,int side){double a=2*Math.PI*i/seg,z=2*Math.PI*j/side;return c.add(u.scale((major+minor*Math.cos(z))*Math.cos(a))).add(v.scale((major+minor*Math.cos(z))*Math.sin(a))).add(u.cross(v).scale(minor*Math.sin(z)));}
    private static void taperedTube(BufferBuilder b,Matrix4f m,Vec3 start,Vec3 direction,double length,
                                   double startRadius,double endRadius,float r,float g,float blue,float alpha){
        Vec3 f=direction.normalize(),u=new Vec3(0,1,0).cross(f);
        if(u.lengthSqr()<1e-5)u=new Vec3(1,0,0);
        u=u.normalize();Vec3 v=f.cross(u).normalize();
        final int sections=detail(12,18,24),sides=detail(12,18,24);
        for(int i=0;i<sections;i++){
            double t0=i/(double)sections,t1=(i+1)/(double)sections;
            double radius0=startRadius+(endRadius-startRadius)*smooth((float)t0);
            double radius1=startRadius+(endRadius-startRadius)*smooth((float)t1);
            Vec3 c0=start.add(f.scale(length*t0)),c1=start.add(f.scale(length*t1));
            for(int j=0;j<sides;j++){
                double a0=2*Math.PI*j/sides,a1=2*Math.PI*(j+1)/sides;
                Vec3 p0=c0.add(u.scale(Math.cos(a0)*radius0)).add(v.scale(Math.sin(a0)*radius0));
                Vec3 p1=c0.add(u.scale(Math.cos(a1)*radius0)).add(v.scale(Math.sin(a1)*radius0));
                Vec3 q0=c1.add(u.scale(Math.cos(a0)*radius1)).add(v.scale(Math.sin(a0)*radius1));
                Vec3 q1=c1.add(u.scale(Math.cos(a1)*radius1)).add(v.scale(Math.sin(a1)*radius1));
                tri(b,m,p0,q0,q1,r,g,blue,alpha);tri(b,m,p0,q1,p1,r,g,blue,alpha);
            }
        }
    }
    private static void arc(BufferBuilder b,Matrix4f m,Vec3 a,Vec3 d,Vec3 up,double width,float r,float g,float blue,float alpha){
        Vec3 prev=a;int arcSteps=detail(8,14,24);for(int i=1;i<=arcSteps;i++){double u=i/(double)arcSteps;Vec3 p=a.lerp(d,u).add(up.scale(Math.sin(u*Math.PI)*.28));segment(b,m,prev,p,width,r,g,blue,alpha);prev=p;}
    }
    private static void segment(BufferBuilder b,Matrix4f m,Vec3 a,Vec3 c,double w,float r,float g,float blue,float alpha){Vec3 d=c.subtract(a);if(d.lengthSqr()<1e-8)return;Vec3 side=d.cross(new Vec3(0,1,0));if(side.lengthSqr()<1e-6)side=d.cross(new Vec3(1,0,0));side=side.normalize().scale(w);tri(b,m,a.add(side),a.subtract(side),c.add(side),r,g,blue,alpha);tri(b,m,a.subtract(side),c.subtract(side),c.add(side),r,g,blue,alpha);}
    private static void tri(BufferBuilder b,Matrix4f m,Vec3 a,Vec3 c,Vec3 d,float r,float g,float blue,float alpha){vertex(b,m,a,r,g,blue,alpha);vertex(b,m,c,r,g,blue,alpha);vertex(b,m,d,r,g,blue,alpha);}
    private static void vertex(BufferBuilder b,Matrix4f m,Vec3 p,float r,float g,float blue,float a){b.vertex(m,(float)p.x,(float)p.y,(float)p.z).color(r,g,blue,a).endVertex();}
    private static float smooth(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
    private HollowPurpleRenderer(){}
}
