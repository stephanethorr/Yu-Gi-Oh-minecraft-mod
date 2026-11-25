package com.ygocraft.mod.client;

import com.ygocraft.core.settings.ClientSettings;
import com.ygocraft.mod.YgoCraftMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Réglages du joueur, lus au démarrage depuis {@code config/ygocraft/client.json} (créé avec les valeurs par défaut)
 * et réécrits à chaque changement — en arrière-plan, de façon atomique ({@code .tmp} + déplacement).
 */
public final class ClientConfig {
    private ClientConfig() {}

    private static volatile ClientSettings current = ClientSettings.DEFAULT;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "YGOCraft-client-config");
        t.setDaemon(true);
        return t;
    });

    public static ClientSettings current() { return current; }

    public static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("ygocraft").resolve("client.json"); }

    public static void load() {
        Path f = file();
        try {
            if (Files.exists(f)) current = ClientSettings.parse(Files.readString(f, StandardCharsets.UTF_8));
            else save(ClientSettings.DEFAULT);
        } catch (Exception e) {
            YgoCraftMod.LOG.warn("Cannot read {} ({}), using defaults", f, e.toString());
        }
    }

    public static void save(ClientSettings s) {
        current = s;
        String json = s.toJson();
        IO.execute(() -> {
            Path f = file(), tmp = f.resolveSibling("client.json.tmp");
            try {
                Files.createDirectories(f.getParent());
                Files.writeString(tmp, json, StandardCharsets.UTF_8);
                Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (Exception e) {
                YgoCraftMod.LOG.warn("Cannot save {}: {}", f, e.toString());
            }
        });
    }

    /** Langue des cartes à afficher (réglage, ou langue du jeu si « auto »). */
    public static String cardLanguage() {
        return current.effectiveCardLanguage(Minecraft.getInstance().getLanguageManager().getSelected());
    }
}
