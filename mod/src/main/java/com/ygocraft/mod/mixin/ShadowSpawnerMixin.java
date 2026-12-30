package com.ygocraft.mod.mixin;

import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.shadow.ShadowRealm;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BaseSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** {@code shadow_realm.monsters = false} : les générateurs du royaume restent en place mais ne produisent rien. */
@Mixin(BaseSpawner.class)
public class ShadowSpawnerMixin {
    @Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
    private void ygocraft$quiet(ServerLevel level, BlockPos pos, CallbackInfo ci) {
        if (level.dimension().equals(ShadowRealm.DIMENSION) && !ServerConfigLoader.get().shadow().monsters()) ci.cancel();
    }
}
