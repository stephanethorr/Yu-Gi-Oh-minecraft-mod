package com.ygocraft.tools;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Conversion PURE (sans réseau, testée) des réponses de l'API publique YGOPRODeck v7 ({@code cardinfo.php}) vers les
 * fichiers du mod (docs/FORMATS.md) : {@code cards/<set>.json}, {@code sets/<set>.json}, {@code boosters/<set>_classic.json}.
 *
 * <p>Une carte peut apparaître plusieurs fois dans une même extension (raretés différentes) : on garde la plus rare
 * pour le numéro de set. Les cartes hors catégories jouables (Jetons, Skills) sont ignorées et signalées.</p>
 */
public final class YgoprodeckConverter {
    private YgoprodeckConverter() {}

    /** Ce que l'importeur doit écrire, plus les avertissements à afficher. */
    public record Result(JsonObject cardsFile, JsonObject setFile, JsonObject boosterFile, List<String> warnings) {}

    /** Ordre des raretés, de la plus commune à la plus rare (pour choisir l'impression conservée). */
    static final List<String> RARITY_ORDER = List.of("common", "short_print", "rare", "super_rare", "ultra_rare",
            "ultimate_rare", "secret_rare", "ghost_rare", "starlight_rare");

    /**
     * @param setCode     code de l'extension (ex. "MRD")
     * @param setName     nom anglais exact, tel que l'API le connaît (ex. "Metal Raiders")
     * @param releaseDate date de sortie TCG (yyyy-MM-dd)
     * @param english     tableau {@code data} de cardinfo.php?cardset=…
     * @param localized   tableaux {@code data} d'autres langues, par code ("fr" → …), même extension
     * @param source      mention de la source et de la date d'import
     */
    public static Result convert(String setCode, String setName, String releaseDate, JsonArray english,
                                 Map<String, JsonArray> localized, String source) {
        return convert(setCode, setName, releaseDate, english, localized, Map.of(), source);
    }

    /**
     * @param outsideIds IDs de cartes d'AUTRES extensions, par nom anglais exact (matériels de Fusion hors set)
     */
    public static Result convert(String setCode, String setName, String releaseDate, JsonArray english,
                                 Map<String, JsonArray> localized, Map<String, Long> outsideIds, String source) {
        List<String> warnings = new ArrayList<>();
        Map<Long, Map<String, JsonObject>> byLang = new HashMap<>();
        for (Map.Entry<String, JsonArray> l : localized.entrySet())
            for (JsonElement e : l.getValue()) {
                JsonObject c = e.getAsJsonObject();
                byLang.computeIfAbsent(c.get("id").getAsLong(), k -> new HashMap<>()).put(l.getKey(), c);
            }

        Map<String, Long> idByName = new HashMap<>(outsideIds);
        for (JsonElement e : english) idByName.put(e.getAsJsonObject().get("name").getAsString(), e.getAsJsonObject().get("id").getAsLong());

        List<JsonObject> cards = new ArrayList<>();
        for (JsonElement e : english) {
            JsonObject api = e.getAsJsonObject();
            String frame = str(api, "frameType", "");
            if (frame.equals("token") || frame.equals("skill")) {
                warnings.add("ignorée (" + frame + ") : " + api.get("name").getAsString());
                continue;
            }
            JsonObject printing = printing(api, setName, setCode, warnings);
            if (printing == null) continue;
            cards.add(card(api, printing, byLang.getOrDefault(api.get("id").getAsLong(), Map.of()), idByName, warnings));
        }
        cards.sort(Comparator.comparing(c -> c.get("set_number").getAsString()));

        JsonObject cardsFile = new JsonObject();
        cardsFile.addProperty("format", 1);
        cardsFile.addProperty("set", setCode);
        cardsFile.addProperty("source", source);
        JsonArray arr = new JsonArray();
        cards.forEach(arr::add);
        cardsFile.add("cards", arr);

        long cover = cards.stream().max(Comparator.comparingInt(c -> RARITY_ORDER.indexOf(c.get("rarity").getAsString())))
                .map(c -> c.get("id").getAsLong()).orElse(0L);
        String lower = setCode.toLowerCase(Locale.ROOT);
        JsonObject setFile = new JsonObject();
        setFile.addProperty("format", 1);
        setFile.addProperty("code", setCode);
        JsonObject name = new JsonObject();
        name.addProperty("en", setName);
        setFile.add("name", name);
        setFile.addProperty("release_date", releaseDate);
        setFile.addProperty("region", "TCG");
        setFile.addProperty("category", "classic");
        setFile.addProperty("card_count", cards.size());
        setFile.addProperty("cards", "ygocraft:cards/" + lower + ".json");
        JsonArray boosters = new JsonArray();
        boosters.add("ygocraft:" + lower + "_classic");
        setFile.add("boosters", boosters);
        setFile.addProperty("cover_card", cover);

        return new Result(cardsFile, setFile, booster(setCode, setName, cover, cards), warnings);
    }


    /** Noms entre guillemets des matériels de Fusion absents de l'extension (à chercher ailleurs dans l'API). */
    public static java.util.Set<String> missingMaterialNames(JsonArray english) {
        java.util.Set<String> inSet = new java.util.HashSet<>(), out = new java.util.TreeSet<>();
        for (JsonElement e : english) inSet.add(e.getAsJsonObject().get("name").getAsString());
        for (JsonElement e : english) {
            JsonObject c = e.getAsJsonObject();
            if (!str(c, "frameType", "").startsWith("fusion")) continue;
            Matcher m = Pattern.compile("\"([^\"]+)\"").matcher(str(c, "desc", "").split("\\r?\\n|\\.")[0]);
            while (m.find()) if (!inSet.contains(m.group(1))) out.add(m.group(1));
        }
        return out;
    }
    // ------------------------------------------------------------------ carte

    static JsonObject card(JsonObject api, JsonObject printing, Map<String, JsonObject> langs,
                           Map<String, Long> idByName, List<String> warnings) {
        long id = api.get("id").getAsLong();
        String frame = str(api, "frameType", "effect");
        JsonObject out = new JsonObject();
        out.addProperty("id", id);
        out.addProperty("set_number", printing.get("set_code").getAsString());
        out.addProperty("rarity", known(rarity(printing.get("set_rarity").getAsString())));
        out.add("name", localized(api, langs, "name"));
        if (frame.equals("spell") || frame.equals("trap")) {
            out.addProperty("kind", frame);
            out.addProperty(frame.equals("spell") ? "spell_type" : "trap_type", snake(str(api, "race", "Normal")));
        } else {
            out.addProperty("kind", "monster");
            boolean pendulum = frame.endsWith("_pendulum");
            String base = pendulum ? frame.substring(0, frame.indexOf("_pendulum")) : frame;
            if (pendulum && base.equals("normal")) base = "pendulum";
            if (pendulum && base.equals("effect")) base = "pendulum";
            out.addProperty("frame", base);
            if (base.equals("fusion")) {
                List<Long> mats = fusionMaterials(str(api, "desc", ""), idByName);
                if (mats.size() >= 2) out.add("materials", longs(mats));
                else warnings.add("Fusion sans matériels nommés reconnus (script requis) : " + api.get("name").getAsString());
            }
            out.add("abilities", abilities(api, pendulum && !base.equals("pendulum")));
            out.addProperty("attribute", str(api, "attribute", "DARK").toUpperCase(Locale.ROOT));
            out.addProperty("race", snake(str(api, "race", "warrior")));
            if (base.equals("xyz")) out.addProperty("rank", integer(api, "level", 0));
            else if (base.equals("link")) {
                out.addProperty("link_rating", integer(api, "linkval", 0));
                JsonArray arrows = new JsonArray();
                if (api.has("linkmarkers")) for (JsonElement m : api.getAsJsonArray("linkmarkers")) arrows.add(snake(m.getAsString()));
                out.add("link_arrows", arrows);
            } else out.addProperty("level", integer(api, "level", 0));
            if (pendulum) out.addProperty("scale", integer(api, "scale", 0));
            out.addProperty("atk", integer(api, "atk", -1));
            if (!base.equals("link")) out.addProperty("def", integer(api, "def", -1));
        }
        out.add("text", localized(api, langs, "desc"));
        JsonObject image = new JsonObject();
        image.addProperty("id", id);
        out.add("image", image);
        return out;
    }

    /** Capacités de la ligne de type : Flip, Toon, Spirit, Union, Gemini, Tuner (+ Pendule sur un cadre Extra Deck). */
    static JsonArray abilities(JsonObject api, boolean extraDeckPendulum) {
        JsonArray out = new JsonArray();
        List<String> typeline = new ArrayList<>();
        if (api.has("typeline")) for (JsonElement t : api.getAsJsonArray("typeline")) typeline.add(t.getAsString());
        else typeline.addAll(List.of(str(api, "type", "").split(" ")));
        for (String a : List.of("Flip", "Toon", "Spirit", "Union", "Gemini", "Tuner"))
            if (typeline.contains(a)) out.add(a.toLowerCase(Locale.ROOT));
        if (extraDeckPendulum) out.add("pendulum");
        return out;
    }

    /** Matériels nommés : noms entre guillemets dans la première ligne du texte (« "A" + "B" »). */
    static List<Long> fusionMaterials(String desc, Map<String, Long> idByName) {
        String first = desc.split("\\r?\\n|\\.")[0];
        List<Long> out = new ArrayList<>();
        Matcher m = Pattern.compile("\"([^\"]+)\"").matcher(first);
        while (m.find()) {
            Long id = idByName.get(m.group(1));
            if (id == null) return List.of();          // matériel hors de l'extension : laissé au script
            out.add(id);
        }
        return out;
    }

    /** Ultimate / Ghost / Starlight : versions de luxe d'une carte déjà imprimée autrement (SOD) ; gardées seulement si seules. */
    static int rank(String rarity) {
        return Set.of("ultimate_rare", "ghost_rare", "starlight_rare").contains(rarity) ? -1 : RARITY_ORDER.indexOf(rarity);
    }

    /** Impression de la carte dans CETTE extension (la plus rare si plusieurs). */
    static JsonObject printing(JsonObject api, String setName, String setCode, List<String> warnings) {
        JsonObject best = null;
        List<JsonObject> all = new ArrayList<>(), named = new ArrayList<>();
        if (api.has("card_sets")) for (JsonElement e : api.getAsJsonArray("card_sets")) {
            JsonObject p = e.getAsJsonObject();
            if (setName.equalsIgnoreCase(str(p, "set_name", ""))) named.add(p);
            else if (str(p, "set_code", "").startsWith(setCode + "-")) all.add(p);
        }
        for (JsonObject p : named.isEmpty() ? all : named) {          // le nom d'abord : un code peut servir à plusieurs produits (JMP, SP1)
            if (best == null || rank(rarity(str(p, "set_rarity", "Common"))) > rank(rarity(str(best, "set_rarity", "Common")))) best = p;
        }
        if (best == null) warnings.add("pas d'impression dans " + setCode + " : " + api.get("name").getAsString());
        return best;
    }

    /** Rareté absente de la table du mod (Ultimate, Prismatic Secret, Parallel…) → la plus proche qui y est. */
    static String known(String rarity) {
        if (Set.of("common", "short_print", "super_short_print", "rare", "super_rare", "ultra_rare", "secret_rare").contains(rarity)) return rarity;
        for (String r : List.of("secret", "ultra", "super")) if (rarity.contains(r)) return r + "_rare";
        return rarity.contains("ultimate") || rarity.contains("ghost") || rarity.contains("starlight") ? "ultra_rare"
                : rarity.contains("rare") ? "rare" : "common";
    }

    /** "Super Rare" → super_rare ; "Short Print" → short_print. */
    static String rarity(String api) { return snake(api); }

    static String snake(String s) {
        return s.trim().toLowerCase(Locale.ROOT).replace("-", "_").replace(" ", "_");
    }

    private static JsonObject localized(JsonObject api, Map<String, JsonObject> langs, String field) {
        JsonObject o = new JsonObject();
        o.addProperty("en", str(api, field, ""));
        Map<String, JsonObject> sorted = new LinkedHashMap<>();
        langs.keySet().stream().sorted().forEach(k -> sorted.put(k, langs.get(k)));
        for (Map.Entry<String, JsonObject> l : sorted.entrySet()) {
            String v = str(l.getValue(), field, "");
            if (!v.isEmpty()) o.addProperty(l.getKey(), v);
        }
        return o;
    }

    /**
     * Transforme le résultat d'un import en produit spécial (onglet « Spéciales ») : catégorie {@code special}, code unique
     * dans le mod, fichier {@code boosters/<code>_special.json}.
     *
     * @param code    code du mod (différent de celui de l'API si plusieurs produits le partagent)
     * @param perPack cartes tirées par paquet (tournoi : 3, pochette surprise de promos : 1) ; 0 = contenu fixe (toute la liste)
     * @param image   URL de l'image du paquet, vide = paquet dessiné par le client
     */
    public static Result special(Result r, String code, int perPack, long price, String image) {
        String lower = code.toLowerCase(Locale.ROOT);
        r.cardsFile().addProperty("set", code);
        r.setFile().addProperty("code", code);
        r.setFile().addProperty("category", "special");
        r.setFile().addProperty("cards", "ygocraft:cards/" + lower + ".json");
        JsonArray ids = new JsonArray();
        ids.add("ygocraft:" + lower + "_special");
        r.setFile().add("boosters", ids);
        JsonObject b = r.boosterFile();
        b.add("name", r.setFile().get("name").deepCopy());
        b.addProperty("category", "special");
        b.addProperty("price", price);
        JsonArray sets = new JsonArray();
        sets.add(code);
        b.add("sets", sets);
        JsonArray slots = new JsonArray();
        if (perPack > 0) {
            Set<String> present = new java.util.HashSet<>();
            for (JsonElement c : r.cardsFile().getAsJsonArray("cards")) present.add(c.getAsJsonObject().get("rarity").getAsString());
            if (present.remove("short_print") | present.remove("super_short_print")) present.add("common");
            boolean commons = perPack > 1 && present.size() > 1 && present.remove("common");
            if (commons) slots.add(slot(perPack - 1, Map.of("common", 1)));
            Map<String, Integer> weights = new LinkedHashMap<>();
            Map<String, Integer> all = new LinkedHashMap<>();
            all.put("common", 26);
            all.put("rare", 26);
            all.put("super_rare", 6);
            all.put("ultra_rare", 3);
            all.put("secret_rare", 1);
            all.forEach((k, v) -> { if (present.contains(k)) weights.put(k, v); });
            slots.add(slot(commons ? 1 : perPack, weights));
        }
        b.add("slots", slots);
        if (image.isEmpty()) b.remove("image_url"); else b.addProperty("image_url", image);
        return r;
    }

    private static JsonObject slot(int count, Map<String, Integer> weights) {
        JsonObject s = new JsonObject();
        s.addProperty("count", count);
        JsonObject w = new JsonObject();
        weights.forEach(w::addProperty);
        s.add("weights", w);
        return s;
    }

    /** Booster classique : 8 communes + 1 rare ou mieux (poids 26/6/3/1 selon les raretés présentes). */
    static JsonObject booster(String setCode, String setName, long cover, List<JsonObject> cards) {
        JsonObject b = new JsonObject();
        b.addProperty("format", 1);
        JsonObject name = new JsonObject();
        name.addProperty("en", setName + " — Booster");
        b.add("name", name);
        b.addProperty("category", "classic");
        b.addProperty("price", 100);
        JsonArray sets = new JsonArray();
        sets.add(setCode);
        b.add("sets", sets);
        b.addProperty("rarity_table", "ygocraft:tcg_standard");
        JsonArray slots = new JsonArray();
        JsonObject commons = new JsonObject();
        commons.addProperty("count", 8);
        JsonObject cw = new JsonObject();
        cw.addProperty("common", 1);
        commons.add("weights", cw);
        slots.add(commons);
        JsonObject rare = new JsonObject();
        rare.addProperty("count", 1);
        JsonObject rw = new JsonObject();
        Map<String, Integer> weights = new LinkedHashMap<>();
        weights.put("rare", 26);
        weights.put("super_rare", 6);
        weights.put("ultra_rare", 3);
        weights.put("secret_rare", 1);
        for (Map.Entry<String, Integer> w : weights.entrySet())
            if (cards.stream().anyMatch(c -> c.get("rarity").getAsString().equals(w.getKey()))) rw.addProperty(w.getKey(), w.getValue());
        rare.add("weights", rw);
        slots.add(rare);
        b.add("slots", slots);
        b.addProperty("cover_card", cover);
        b.addProperty("image_url", "https://images.ygoprodeck.com/images/sets/" + setCode + ".jpg");   // image du paquet
        return b;
    }

    private static JsonArray longs(List<Long> v) {
        JsonArray a = new JsonArray();
        v.forEach(a::add);
        return a;
    }

    private static String str(JsonObject o, String k, String d) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : d;
    }

    private static int integer(JsonObject o, String k, int d) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsInt() : d;
    }
}
