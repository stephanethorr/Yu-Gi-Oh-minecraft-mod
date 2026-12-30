package com.ygocraft.mod.config;

import com.ygocraft.core.config.ServerConfig;
import com.ygocraft.core.config.ServerConfigParser;
import com.ygocraft.mod.YgoCraftMod;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;

import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.concurrent.CompletableFuture;

/**
 * Charge {@code config/ygocraft/server.json} (créé à partir du modèle par défaut s'il n'existe pas).
 * Valeurs invalides → avertissements dans la console + valeur par défaut. JSON illisible → la config
 * précédente reste active. {@code /ygo reloadconfig} relit le fichier hors du thread serveur.
 */
public final class ServerConfigLoader {
    private ServerConfigLoader() {}

    private static final String DEFAULT_RESOURCE = "/ygocraft/server.default.json";
    /** Liste conseillée (raisons : docs/banlists/), ajoutée à celle de server.json sauf si banlist.use_recommended = false. */
    private static final com.ygocraft.core.rules.Banlist RECOMMENDED = readResource("/ygocraft/banlist.recommended.json").banlist();
    private static volatile ServerConfig current = parseDefault();

    /** Config active, les listes des datapacks ({@code ygocraft/banlists}) ajoutées à celle de server.json. */
    public static ServerConfig get() {
        ServerConfig base = current;
        var extra = com.ygocraft.mod.data.CardDataReloader.data().banlist();
        if (extra.isEmpty()) return base;
        Merged m = merged;
        if (m == null || m.base != base || m.extra != extra)
            merged = m = new Merged(base, extra, base.withBanlist(base.banlist().merge(extra), base.enforceBanlistInDuels()));
        return m.result;
    }

    private record Merged(ServerConfig base, com.ygocraft.core.rules.Banlist extra, ServerConfig result) {}
    private static volatile Merged merged;

    /**
     * Remplace la config active en mémoire (sans toucher au fichier) : API pour d'autres mods et tests du vrai
     * client. Thread serveur ; prévenir ensuite les joueurs si la liste de cartes a changé ({@code BanlistSync}).
     */
    public static void set(ServerConfig config) { current = java.util.Objects.requireNonNull(config); }

    /**
     * Règle de déblocage du jour : celle de la config, plus les extensions pas encore finies (une carte à effet sans
     * script) toujours verrouillées, même si la date ou {@code force_unlock} les débloqueraient.
     */
    public static com.ygocraft.core.rules.UnlockPolicy unlockPolicy() {
        return com.ygocraft.core.rules.SetCompleteness.lockIncomplete(current.unlock().policy(java.time.LocalDate.now()),
                com.ygocraft.mod.data.CardDataReloader.incompleteSets());
    }

    public static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("ygocraft").resolve("server.json"); }

    /** Modèle livré avec le mod (valeurs par défaut). */
    public static com.google.gson.JsonObject defaultJson() {
        try (InputStream in = ServerConfigLoader.class.getResourceAsStream(DEFAULT_RESOURCE)) {
            return com.google.gson.JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void init() {
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            if (success) refreshPlayers(server);                // un datapack a pu changer les cartes interdites
        });
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            try {
                current = load();
            } catch (Exception e) {
                YgoCraftMod.LOG.error("Invalid {} — default configuration used: {}", path(), e.getMessage());
            }
        });
    }

    /** Relit la config hors du thread serveur ; {@code onDone} reçoit la clé du message à afficher. */
    public static void reloadAsync(MinecraftServer server, java.util.function.Consumer<String> onDone) {
        CompletableFuture.supplyAsync(ServerConfigLoader::load).whenComplete((cfg, err) -> server.execute(() -> {
            if (err != null) {
                YgoCraftMod.LOG.error("Could not reload {}: {}", path(), err.getMessage());
                onDone.accept("ygocraft.config.error.reload");
            } else {
                current = cfg;
                onDone.accept("ygocraft.config.reloaded");
                // nouvelle liste de cartes interdites / limitées : prévenir les joueurs dont le deck actif ne passe plus
                refreshPlayers(server);
            }
        }));
    }

    private static void refreshPlayers(MinecraftServer server) {
        for (var player : server.getPlayerList().getPlayers()) {
            com.ygocraft.mod.collection.BanlistSync.send(player);      // icônes du Classeur à jour
            com.ygocraft.mod.collection.BanlistNotice.check(player);
        }
    }

    private static ServerConfig load() {
        Path file = path();
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                try (InputStream in = ServerConfigLoader.class.getResourceAsStream(DEFAULT_RESOURCE)) {
                    Files.copy(in, file);
                }
                YgoCraftMod.LOG.info("Created default YGOCraft config at {}", file);
            }
            com.ygocraft.core.config.ConfigEditor.upgradeFile(file);
            ServerConfigParser.Result r;
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                r = ServerConfigParser.parse(reader, RECOMMENDED);
            }
            r.warnings().forEach(w -> YgoCraftMod.LOG.warn("server.json : {}", w));
            ServerConfig c = r.config();
            YgoCraftMod.LOG.info("YGOCraft config loaded: format date {} ({}), {} forbidden / {} limited cards, LP {}",
                    c.unlock().formatDate(LocalDate.now()), c.unlock().mode(), c.banlist().forbidden().size(),
                    c.banlist().limited().size(), c.duel().startingLp());
            return c;
        } catch (Exception e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
    }

    private static ServerConfig parseDefault() { return readResource(DEFAULT_RESOURCE); }

    private static ServerConfig readResource(String name) {
        try (InputStream in = ServerConfigLoader.class.getResourceAsStream(name)) {
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return ServerConfigParser.parse(new StringReader(json), RECOMMENDED == null ? com.ygocraft.core.rules.Banlist.NONE : RECOMMENDED).config();
        } catch (Exception e) {
            throw new IllegalStateException("Missing built-in resource " + name, e);
        }
    }
}
