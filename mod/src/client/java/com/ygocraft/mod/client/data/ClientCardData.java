package com.ygocraft.mod.client.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Données de cartes pour l'affichage côté client (noms et textes traduits).
 * Étape actuelle : lues depuis les fichiers embarqués dans le .jar du mod (extensions officielles).
 * TODO : extensions venant de datapacks serveur → transfert par paquets fragmentés + cache disque par hash.
 */
public final class ClientCardData {
    private ClientCardData() {}

    /** Infos affichables d'une carte, dans la langue du joueur (repli sur l'anglais). {@code level} = Niveau, Rang ou Note Lien. */
    public record CardInfo(long id, String name, String text, String kind, String subtype, String attribute,
                           String race, int level, int atk, int def, String rarity, boolean pendulum) {
        public boolean isMonster() { return "monster".equals(kind); }
        public boolean isPendulum() { return pendulum; }
        /** Monstre qui ne peut pas être Invoqué Normalement (Extra Deck, Rituel). */
        public boolean needsSpecialProcedure() {
            return isMonster() && java.util.Set.of("fusion", "synchro", "xyz", "link", "ritual").contains(subtype);
        }
    }

    private static Map<Long, JsonObject> raw;
    private static final Map<Long, CardInfo> cache = new HashMap<>();
    private static String cachedLang = "";

    public static synchronized CardInfo get(long id, String languageCode) {
        if (raw == null) load();
        String lang = languageCode.toLowerCase(Locale.ROOT).split("_")[0];
        if (!lang.equals(cachedLang)) { cache.clear(); cachedLang = lang; }
        return cache.computeIfAbsent(id, k -> {
            JsonObject c = raw.get(k);
            return c == null ? null : toInfo(c, lang);
        });
    }

    private static CardInfo toInfo(JsonObject c, String lang) {
        String kind = c.get("kind").getAsString();
        boolean monster = "monster".equals(kind);
        String subtype = monster ? c.get("frame").getAsString()
                : c.has("spell_type") ? c.get("spell_type").getAsString() : c.get("trap_type").getAsString();
        int stars = !monster ? 0 : c.has("rank") ? c.get("rank").getAsInt() : c.has("link_rating") ? c.get("link_rating").getAsInt()
                : c.has("level") ? c.get("level").getAsInt() : 0;
        boolean pendulum = monster && ("pendulum".equals(subtype) || (c.has("abilities")
                && c.getAsJsonArray("abilities").toString().toLowerCase(Locale.ROOT).contains("pendulum")));
        return new CardInfo(c.get("id").getAsLong(), localized(c, "name", lang), localized(c, "text", lang), kind, subtype,
                monster ? c.get("attribute").getAsString() : "", monster ? c.get("race").getAsString() : "",
                stars, monster ? c.get("atk").getAsInt() : 0,
                monster && c.has("def") ? c.get("def").getAsInt() : 0, c.has("rarity") ? c.get("rarity").getAsString() : "common",
                pendulum);
    }

    private static String localized(JsonObject c, String field, String lang) {
        JsonObject o = c.getAsJsonObject(field);
        JsonElement v = o.get(lang);
        if (v == null || v.isJsonNull()) v = o.get("en");
        return v == null || v.isJsonNull() ? "?" : v.getAsString();
    }

    private static void load() {
        raw = new HashMap<>();
        FabricLoader.getInstance().getModContainer("ygocraft")
                .flatMap(m -> m.findPath("data/ygocraft/ygocraft/cards"))
                .ifPresent(dir -> {
                    try (Stream<Path> files = Files.list(dir)) {
                        for (Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                            try (Reader r = Files.newBufferedReader(f)) {
                                for (JsonElement el : JsonParser.parseReader(r).getAsJsonObject().getAsJsonArray("cards")) {
                                    JsonObject c = el.getAsJsonObject();
                                    raw.put(c.get("id").getAsLong(), c);
                                }
                            }
                        }
                    } catch (Exception e) {
                        com.ygocraft.mod.YgoCraftMod.LOG.error("Could not read built-in card data", e);
                    }
                });
    }
}
