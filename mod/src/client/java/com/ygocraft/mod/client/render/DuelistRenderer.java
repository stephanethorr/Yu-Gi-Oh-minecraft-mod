package com.ygocraft.mod.client.render;

import com.ygocraft.core.duelist.DuelistRoster;
import com.ygocraft.mod.entity.DuelistEntity;
import com.ygocraft.mod.entity.YgoEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

/**
 * Duelliste errant : modèle humanoïde de joueur, tenue de son personnage ({@code textures/entity/duelist_<id>.png},
 * générées par {@code tools/EntityArt}). Le personnage vient de l'UUID de l'entité, connu du client.
 */
public class DuelistRenderer extends HumanoidMobRenderer<DuelistEntity, DuelistRenderer.State, HumanoidModel<DuelistRenderer.State>> {

    /** État de rendu : la texture du personnage. */
    public static class State extends HumanoidRenderState {
        Identifier texture = texture(DuelistRoster.ALL.getFirst());
    }

    public DuelistRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
    }

    static Identifier texture(com.ygocraft.core.duelist.DuelistPersona p) {
        return Identifier.fromNamespaceAndPath("ygocraft", p.texturePath());
    }

    @Override public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(DuelistEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.texture = texture(entity.persona());
        if (entity.level().dimension().equals(com.ygocraft.mod.shadow.ShadowRealm.DIMENSION))   // là-bas : veste noire
            state.texture = state.texture.withPath(path -> path.replace(".png", "_shadow.png"));
    }

    @Override public Identifier getTextureLocation(State state) { return state.texture; }

    public static void init() {
        EntityRendererRegistry.register(YgoEntities.DUELIST, DuelistRenderer::new);
    }
}
