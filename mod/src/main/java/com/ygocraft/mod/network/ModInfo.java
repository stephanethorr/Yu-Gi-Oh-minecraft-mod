package com.ygocraft.mod.network;

import com.ygocraft.mod.YgoCraftMod;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

/** Version du mod et du protocole réseau, lues dans fabric.mod.json (valeur personnalisée {@code ygocraft:protocol}). */
public final class ModInfo {
    private ModInfo() {}

    public static String version() {
        return FabricLoader.getInstance().getModContainer(YgoCraftMod.MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?");
    }

    public static int protocol() {
        return FabricLoader.getInstance().getModContainer(YgoCraftMod.MOD_ID)
                .map(ModContainer::getMetadata)
                .filter(m -> m.containsCustomValue("ygocraft:protocol"))
                .map(m -> m.getCustomValue("ygocraft:protocol").getAsNumber().intValue())
                .orElse(-1);
    }
}
