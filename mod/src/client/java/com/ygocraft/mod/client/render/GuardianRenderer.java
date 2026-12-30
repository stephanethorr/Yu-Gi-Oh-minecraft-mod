package com.ygocraft.mod.client.render;

import com.ygocraft.mod.entity.YgoEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;

/** Le Gardien : le modèle des duellistes avec sa tenue ({@code textures/entity/shadow_guardian.png}). */
public final class GuardianRenderer extends DuelistRenderer {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("ygocraft", "textures/entity/shadow_guardian.png");

    public GuardianRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override public Identifier getTextureLocation(State state) { return TEXTURE; }

    public static void init() {
        EntityRendererRegistry.register(YgoEntities.SHADOW_GUARDIAN, GuardianRenderer::new);
    }
}
