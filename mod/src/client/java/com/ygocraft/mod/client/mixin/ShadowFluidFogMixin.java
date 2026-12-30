package com.ygocraft.mod.client.mixin;

import com.ygocraft.mod.shadow.ShadowFluids;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.environment.WaterFogEnvironment;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sous le sang et l'eau noire, la brume prend leur couleur et non le bleu de l'eau. */
@Mixin(WaterFogEnvironment.class)
public class ShadowFluidFogMixin {
    @Inject(method = "getBaseColor", at = @At("HEAD"), cancellable = true)
    private void ygocraft$shadowColor(ClientLevel level, Camera camera, int renderDistance, float partialTick,
                                      CallbackInfoReturnable<Vector3fc> cir) {
        var fluid = level.getFluidState(camera.blockPosition()).getType();
        if (ShadowFluids.BLOOD.source.isSame(fluid)) cir.setReturnValue(new Vector3f(0.22f, 0.01f, 0.02f));
        else if (ShadowFluids.BLACK_WATER.source.isSame(fluid)) cir.setReturnValue(new Vector3f(0.015f, 0.015f, 0.02f));
    }
}
