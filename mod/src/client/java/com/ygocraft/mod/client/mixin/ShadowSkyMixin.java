package com.ygocraft.mod.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.ygocraft.mod.shadow.ShadowRealm;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.MoonPhase;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ciel du Royaume des ombres : un grand croissant, une lune rouge, un soleil éteint et deux planètes à anneaux,
 * dessinés comme des astres (textures {@code textures/environment/celestial/shadow_*.png}). Décor seulement.
 */
@Mixin(SkyRenderer.class)
public abstract class ShadowSkyMixin {
    @Shadow @Final private TextureAtlas celestialsAtlas;
    @Shadow @Final private RenderSystem.AutoStorageIndexBuffer quadIndices;

    @Shadow private static GpuBuffer buildCelestialQuad(String name, TextureAtlasSprite sprite) { throw new AssertionError(); }
    @Shadow private Matrix4f applyCelestialBodyTransform(PoseStack pose, float height, float size) { throw new AssertionError(); }
    @Shadow private void drawCelestialBody(java.util.function.Supplier<String> name, RenderPass pass, GpuBufferSlice uniforms,
                                           GpuBuffer indices, GpuBuffer vertices, int baseVertex) { throw new AssertionError(); }

    /** Astre : texture, azimut et hauteur au-dessus de l'horizon (degrés), demi-taille. */
    @Unique private static final Object[][] YGOCRAFT$BODIES = {
            {"shadow_crescent", 20f, 34f, 22f},
            {"shadow_red_moon", 75f, 18f, 8f},
            {"shadow_dead_sun", 165f, 26f, 16f},
            {"shadow_ringed", 255f, 30f, 26f},
            {"shadow_ringed_small", 320f, 52f, 11f},
    };
    @Unique private GpuBuffer[] ygocraft$quads;
    @Unique private boolean ygocraft$inRealm;

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void ygocraft$extract(ClientLevel level, float partialTick, Camera camera, SkyRenderState state, CallbackInfo ci) {
        ygocraft$inRealm = level.dimension().equals(ShadowRealm.DIMENSION);
    }

    @Inject(method = "renderSunMoonAndStars", at = @At("TAIL"))
    private void ygocraft$render(RenderPass pass, PoseStack pose, float sun, float moon, float stars, MoonPhase phase,
                                 float rain, float starBrightness, CallbackInfo ci) {
        if (!ygocraft$inRealm) return;
        if (ygocraft$quads == null) {
            ygocraft$quads = new GpuBuffer[YGOCRAFT$BODIES.length];
            for (int i = 0; i < ygocraft$quads.length; i++) {
                String name = (String) YGOCRAFT$BODIES[i][0];
                ygocraft$quads[i] = buildCelestialQuad(name,
                        celestialsAtlas.getSprite(Identifier.fromNamespaceAndPath("ygocraft", name)));
            }
        }
        for (int i = 0; i < ygocraft$quads.length; i++) {
            Object[] body = YGOCRAFT$BODIES[i];
            pose.pushPose();
            pose.rotateDegrees(Axis.YP, (float) body[1]);
            pose.rotateDegrees(Axis.XP, 90f - (float) body[2]);
            Matrix4f matrix = applyCelestialBodyTransform(pose, 100f, (float) body[3]);
            GpuBufferSlice uniforms = RenderSystem.getDynamicUniforms().writeTransform(matrix, new Vector4f(1, 1, 1, 1));
            String name = (String) body[0];
            drawCelestialBody(() -> name, pass, uniforms, quadIndices.getBuffer(6), ygocraft$quads[i], 0);
            pose.popPose();
        }
    }
}
