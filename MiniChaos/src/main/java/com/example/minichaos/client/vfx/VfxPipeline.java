package com.example.minichaos.client.vfx;

import com.example.minichaos.MiniChaos;
import com.example.minichaos.registry.MiniChaosClientConfig;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Scene copy -> one HDR pass per visible effect -> bloom -> grade -> main target.
 * Runs before the first-person hand, only while an effect is visible, and restores GL state.
 */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VfxPipeline {
    private static final int BLOOM_LEVELS = 5;
    private static final int MAX_PASSES = 4;
    private static RenderTarget scene;
    private static final RenderTarget[] HDR = new RenderTarget[2];
    private static final RenderTarget[] DOWN = new RenderTarget[BLOOM_LEVELS];
    private static final RenderTarget[] UP = new RenderTarget[BLOOM_LEVELS - 1];

    /** A colour-only RGBA16F target, so energy can exceed white and feed the bloom. */
    private static final class HdrTarget extends TextureTarget {
        HdrTarget(int width, int height) {
            super(width, height, false, Minecraft.ON_OSX);
        }

        @Override
        public void createBuffers(int width, int height, boolean clearError) {
            super.createBuffers(width, height, clearError);
            RenderSystem.bindTexture(getColorTextureId());
            GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA16F, width, height, 0,
                    GL11.GL_RGBA, GL11.GL_FLOAT, null);
            RenderSystem.bindTexture(0);
            setFilterMode(GL11.GL_LINEAR);
        }
    }

    /** True when the Reality Marble environment is drawn by the shader. */
    public static boolean environmentReady() {
        return VfxShaders.postReady() && VfxShaders.blade != null;
    }

    private static long lastUsed;

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        // The environment runs before particles so swords and portals draw on top of it;
        // energy effects run last, over everything except the hand.
        boolean environment = event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS;
        if (!environment && event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !VfxShaders.postReady()) return;

        VfxFrame frame = new VfxFrame(event.getCamera().getPosition());
        if (environment) VfxLayers.environment(frame);
        else VfxLayers.energy(frame);
        if (frame.passes.isEmpty()) {
            // Give the GPU memory back once nothing has used it for a while.
            if (scene != null && System.nanoTime() - lastUsed > 60_000_000_000L) release();
            return;
        }
        lastUsed = System.nanoTime();

        RenderTarget main = mc.getMainRenderTarget();
        // Remember exactly what we touch, so nothing leaks into the next renderer or frame.
        int previous = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST), blend = GL11.glIsEnabled(GL11.GL_BLEND),
                cull = GL11.glIsEnabled(GL11.GL_CULL_FACE), depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        ShaderInstance previousShader = RenderSystem.getShader();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        try {
            apply(event, frame, main, !environment);
        } catch (RuntimeException ex) {
            // A driver or mod conflict must never take the game down; abilities keep working.
            com.mojang.logging.LogUtils.getLogger().error("Mini Chaos post-processing failed; disabled until reload", ex);
            VfxShaders.disablePost();
        } finally {
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, previous);
            RenderSystem.viewport(0, 0, main.viewWidth, main.viewHeight);
            if (depthTest) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
            if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
            RenderSystem.depthMask(depthMask);
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(() -> previousShader);
        }
    }

    private static void apply(RenderLevelStageEvent event, VfxFrame frame, RenderTarget main, boolean useBloom) {
        ensureTargets(main);
        scene.copyDepthFrom(main);
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scene.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height,
                GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);

        Matrix4f viewProjection = new Matrix4f(event.getProjectionMatrix()).mul(event.getPoseStack().last().pose());
        Matrix4f inverse = new Matrix4f(viewProjection).invert();
        float time = (System.nanoTime() % 600_000_000_000L) / 1.0e9F;
        float steps = switch (quality()) { case 0 -> 28.0F; case 2 -> 64.0F; default -> 44.0F; };

        RenderTarget source = scene;
        int index = 0;
        for (VfxFrame.Pass pass : frame.passes.subList(0, Math.min(MAX_PASSES, frame.passes.size()))) {
            ShaderInstance shader = pass.shader();
            shader.setSampler("SceneSampler", source.getColorTextureId());
            shader.setSampler("DepthSampler", scene.getDepthTextureId());
            shader.safeGetUniform("InvViewProj").set(inverse);
            shader.safeGetUniform("ViewProj").set(viewProjection);
            VfxFrame.set(shader, "Time", time);
            VfxFrame.set(shader, "Steps", steps);
            VfxFrame.set(shader, "Aspect", main.width / (float) Math.max(1, main.height));
            VfxFrame.set(shader, "ProjY", event.getProjectionMatrix().m11());
            pass.uniforms().accept(shader);
            draw(shader, HDR[index]);
            source = HDR[index];
            index ^= 1;
        }

        RenderTarget glow = useBloom ? bloom(source) : source;
        ShaderInstance composite = VfxShaders.composite;
        composite.setSampler("HdrSampler", source.getColorTextureId());
        composite.setSampler("BloomSampler", glow.getColorTextureId());
        VfxFrame.set(composite, "BloomStrength", useBloom ? frame.bloom : 0.0F);
        VfxFrame.set(composite, "Saturation", frame.saturation);
        VfxFrame.set(composite, "Contrast", frame.contrast);
        VfxFrame.set(composite, "Vignette", frame.vignette);
        VfxFrame.set(composite, "Aberration", frame.aberration);
        VfxFrame.set(composite, "Flash", Math.min(0.55F, frame.flash)); // never a blank white screen
        composite.safeGetUniform("FlashColor").set(0.82F, 0.72F, 0.95F);
        VfxFrame.set(composite, "Bars", frame.bars);
        draw(composite, main);
    }

    private static RenderTarget bloom(RenderTarget hdr) {
        RenderTarget source = hdr;
        for (int i = 0; i < BLOOM_LEVELS; i++) {
            ShaderInstance shader = VfxShaders.down;
            shader.setSampler("SourceSampler", source.getColorTextureId());
            shader.safeGetUniform("Texel").set(1.0F / source.width, 1.0F / source.height);
            VfxFrame.set(shader, "Threshold", i == 0 ? 1.02F : 0.0F);
            draw(shader, DOWN[i]);
            source = DOWN[i];
        }
        for (int i = BLOOM_LEVELS - 2; i >= 0; i--) {
            ShaderInstance shader = VfxShaders.up;
            shader.setSampler("SourceSampler", source.getColorTextureId());
            shader.setSampler("BaseSampler", DOWN[i].getColorTextureId());
            shader.safeGetUniform("Texel").set(1.0F / source.width, 1.0F / source.height);
            draw(shader, UP[i]);
            source = UP[i];
        }
        return source;
    }

    private static void draw(ShaderInstance shader, RenderTarget target) {
        target.bindWrite(true);
        RenderSystem.setShader(() -> shader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        buffer.vertex(-1.0D, -1.0D, 0.0D).endVertex();
        buffer.vertex(1.0D, -1.0D, 0.0D).endVertex();
        buffer.vertex(1.0D, 1.0D, 0.0D).endVertex();
        buffer.vertex(-1.0D, 1.0D, 0.0D).endVertex();
        BufferUploader.drawWithShader(buffer.end());
    }

    /** Creates the targets on first use and recreates them when the window size changes. */
    private static void ensureTargets(RenderTarget main) {
        int width = main.width, height = main.height;
        if (scene == null || scene.width != width || scene.height != height) {
            release();
            scene = new TextureTarget(width, height, true, Minecraft.ON_OSX);
            scene.setFilterMode(GL11.GL_LINEAR);
            for (int i = 0; i < HDR.length; i++) HDR[i] = new HdrTarget(width, height);
            for (int i = 0; i < BLOOM_LEVELS; i++) {
                int w = Math.max(1, width >> (i + 1)), h = Math.max(1, height >> (i + 1));
                DOWN[i] = new HdrTarget(w, h);
                if (i < UP.length) UP[i] = new HdrTarget(w, h);
            }
        }
        // Depth blits need matching formats when another mod enables the stencil buffer.
        if (main.isStencilEnabled() && !scene.isStencilEnabled()) scene.enableStencil();
    }

    /** Safe to call repeatedly, for example on every tick without a world. */
    public static void release() {
        if (scene == null) return;
        scene.destroyBuffers();
        for (RenderTarget target : HDR) target.destroyBuffers();
        for (RenderTarget target : DOWN) target.destroyBuffers();
        for (RenderTarget target : UP) target.destroyBuffers();
        scene = null;
    }

    private static int quality() {
        try {
            return MiniChaosClientConfig.VFX_QUALITY.get();
        } catch (RuntimeException ignored) {
            return 1;
        }
    }

    private VfxPipeline() {}
}
