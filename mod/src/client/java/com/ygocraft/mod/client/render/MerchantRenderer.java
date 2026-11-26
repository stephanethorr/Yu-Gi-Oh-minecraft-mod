package com.ygocraft.mod.client.render;

import com.ygocraft.mod.entity.MerchantEntity;
import com.ygocraft.mod.entity.YgoEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

/**
 * Marchand de boosters : modèle humanoïde de joueur (couche de base) avec une tenue de marchand originale
 * ({@code textures/entity/merchant.png}, générée par {@code tools/EntityArt}).
 */
public class MerchantRenderer extends HumanoidMobRenderer<MerchantEntity, HumanoidRenderState, HumanoidModel<HumanoidRenderState>> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("ygocraft", "textures/entity/merchant.png");

    public MerchantRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
    }

    @Override public HumanoidRenderState createRenderState() { return new HumanoidRenderState(); }

    @Override public Identifier getTextureLocation(HumanoidRenderState state) { return TEXTURE; }

    public static void init() {
        EntityRendererRegistry.register(YgoEntities.MERCHANT, MerchantRenderer::new);
    }
}
