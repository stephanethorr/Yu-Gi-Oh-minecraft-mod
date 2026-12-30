package com.ygocraft.mod.client.render;

import com.ygocraft.mod.shadow.ShadowFluids;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;

/** Textures de l'eau noire et du sang. */
public final class ShadowFluidModels {
    private ShadowFluidModels() {}

    public static void init() {
        for (var liquid : new ShadowFluids.Liquid[]{ShadowFluids.BLACK_WATER, ShadowFluids.BLOOD}) {
            Material still = sprite(liquid.name + "_still"), flow = sprite(liquid.name + "_flow");
            FluidRenderingRegistry.register(liquid.source, liquid.flowing, new FluidModel.Unbaked(still, flow, flow, null));
        }
    }

    private static Material sprite(String name) { return new Material(Identifier.fromNamespaceAndPath("ygocraft", "block/" + name)); }
}
