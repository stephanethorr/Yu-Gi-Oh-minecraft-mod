package com.ygocraft.mod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ygocraft.mod.block.ShadowBeacon;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;

/** Le rayon de la balise du jeu, en violet, au-dessus de {@link ShadowBeacon}. */
public final class ShadowBeaconRenderer implements BlockEntityRenderer<ShadowBeacon.Entity, ShadowBeaconRenderer.State> {
    private static final int COLOR = 0xFF9B30FF;

    public static final class State extends BlockEntityRenderState {
        float time;
    }

    public static void init() {
        BlockEntityRenderers.register(ShadowBeacon.TYPE, ctx -> new ShadowBeaconRenderer());
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(ShadowBeacon.Entity be, State state, float partialTick, Vec3 camera,
                                   ModelFeatureRenderer.CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, camera, breaking);
        state.time = be.getLevel() == null ? 0 : Math.floorMod(be.getLevel().getGameTime(), 40) + partialTick;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera) {
        BeaconRenderer.submitBeaconBeam(pose, nodes, BeaconRenderer.BEAM_LOCATION, 1f, state.time, 1,
                BeaconRenderer.MAX_RENDER_Y, COLOR, BeaconRenderer.SOLID_BEAM_RADIUS, BeaconRenderer.BEAM_GLOW_RADIUS);
    }

    @Override
    public boolean shouldRenderOffScreen() { return true; }

    @Override
    public int getViewDistance() { return 256; }

    /** Vu de loin quelle que soit la hauteur, comme la balise du jeu. */
    @Override
    public boolean shouldRender(ShadowBeacon.Entity be, Vec3 camera) {
        return Vec3.atCenterOf(be.getBlockPos()).multiply(1, 0, 1).closerThan(camera.multiply(1, 0, 1), getViewDistance());
    }
}
