package com.ygocraft.tools;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.core.catalog.CardJsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Importeur d'extensions (hors jeu) : interroge l'API publique YGOPRODeck v7 et écrit les fichiers de datapack
 * {@code cards/<set>.json}, {@code sets/<set>.json}, {@code boosters/<set>_classic.json} au format du mod.
 *
 * <pre>
 *   gradle :tools:run --args="--set MRD"
 *   gradle :tools:run --args="--set MRD --langs fr,de --out mod/src/main/resources/data/ygocraft/ygocraft"
 *   gradle :tools:run --args="--set SDK --special fixed"                       # contenu fixe
 *   gradle :tools:run --args="--set TP1 --special 3"                            # 3 cartes tirées par paquet
 *   gradle :tools:run --args="--set JMP --code JMP2 --name \"Shonen Jump Vol. 2, …\" --special 1"
 * </pre>
 * Prix par défaut : contenu fixe 1000, pochette d'une carte (promo) 150, pack de tournoi 80 ; {@code --price} pour un autre.
 * {@code --special} : produit spécial ({@code boosters/<code>_special.json}) ; {@code --code} : code unique dans le mod quand
 * plusieurs produits partagent celui de l'API (préciser alors {@code --name}).
 * Nom et date de sortie sont lus dans {@code cardsets.php} (sinon {@code --name "…" --date yyyy-MM-dd}).
 * Chaque carte produite est relue par {@link CardJsonParser} : un fichier invalide n'est jamais écrit.
 * Les scripts des cartes à effet restent à écrire en Java (le fichier liste celles qui en ont besoin).
 */
public final class SetImporter {
    private SetImporter() {}

    static final String API = "https://db.ygoprodeck.com/api/v7/";
    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static void main(String[] args) throws Exception {
        Map<String, String> opt = options(args);
        String code = opt.get("set");
        if (code == null) {
            System.err.println("Usage : --set CODE [--name \"Nom anglais\"] [--date yyyy-MM-dd] [--langs fr,de] [--out dossier]");
            System.exit(2);
        }
        code = code.toUpperCase(Locale.ROOT);
        Path out = Path.of(opt.getOrDefault("out", "mod/src/main/resources/data/ygocraft/ygocraft"));
        List<String> langs = List.of(opt.getOrDefault("langs", "fr").split(","));
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();

        String name = opt.get("name"), date = opt.get("date"), image = "";
        if (name == null || date == null || opt.containsKey("special")) {
            for (JsonElement e : JsonParser.parseString(get(http, API + "cardsets.php")).getAsJsonArray()) {
                JsonObject s = e.getAsJsonObject();
                if (name != null ? name.equals(s.get("set_name").getAsString()) : code.equalsIgnoreCase(s.get("set_code").getAsString())) {
                    if (name == null) name = s.get("set_name").getAsString();
                    if (date == null && s.has("tcg_date")) date = s.get("tcg_date").getAsString();
                    if (s.has("set_image")) image = s.get("set_image").getAsString();
                    break;
                }
            }
        }
        if (name == null) throw new IllegalArgumentException("Extension inconnue de l'API : " + code + " (préciser --name)");
        if (date == null) date = LocalDate.now().toString();

        String base = API + "cardinfo.php?cardset=" + URLEncoder.encode(name, StandardCharsets.UTF_8);
        JsonArray english = data(get(http, base));
        Map<String, JsonArray> localized = new LinkedHashMap<>();
        for (String l : langs) {
            if (l.isBlank() || l.equals("en")) continue;
            try {
                localized.put(l, data(get(http, base + "&language=" + l)));
            } catch (IOException e) {
                System.err.println("Langue " + l + " indisponible : " + e.getMessage());
            }
        }

        // matériels de Fusion venant d'autres extensions : on cherche leur ID par nom exact
        Map<String, Long> outside = new LinkedHashMap<>();
        for (String material : YgoprodeckConverter.missingMaterialNames(english)) {
            try {
                JsonArray found = data(get(http, API + "cardinfo.php?name=" + URLEncoder.encode(material, StandardCharsets.UTF_8)));
                if (!found.isEmpty()) outside.put(material, found.get(0).getAsJsonObject().get("id").getAsLong());
            } catch (IOException | RuntimeException e) {
                System.err.println("Matériel introuvable : " + material);
            }
        }

        code = opt.getOrDefault("code", code).toUpperCase(Locale.ROOT);   // « DT05B » : produit dont le code de l'API est déjà pris
        YgoprodeckConverter.Result r = YgoprodeckConverter.convert(code, name, date, english, localized, outside,
                "YGOPRODeck API v7 (db.ygoprodeck.com), importe le " + LocalDate.now());
        String booster = "_classic";
        if (opt.containsKey("special")) {
            String n = opt.get("special");
            r = YgoprodeckConverter.special(r, code, n.equals("fixed") ? 0 : Integer.parseInt(n), Long.parseLong(opt.getOrDefault("price", n.equals("fixed") ? "1000" : n.equals("1") ? "150" : "80")), image);
            booster = "_special";
        }
        reuseKnownCards(r, out.resolve("cards"), code.toLowerCase(Locale.ROOT) + ".json");
        int scripted = validate(r.cardsFile());
        String lower = code.toLowerCase(Locale.ROOT);
        write(out.resolve("cards").resolve(lower + ".json"), r.cardsFile());
        write(out.resolve("sets").resolve(lower + ".json"), r.setFile());
        write(out.resolve("boosters").resolve(lower + booster + ".json"), r.boosterFile());
        r.warnings().forEach(w -> System.out.println("  ! " + w));
        System.out.printf("%s (%s) : %d cartes écrites dans %s ; %d cartes à effet à scripter en Java.%n",
                name, code, r.cardsFile().getAsJsonArray("cards").size(), out, scripted);
    }

    /**
     * Réimpression : une carte dont le nom existe déjà dans une autre extension reprend sa fiche (même ID, même texte),
     * seuls {@code set_number} et {@code rarity} restent ceux du produit. Sinon une illustration alternative crée un doublon.
     */
    static void reuseKnownCards(YgoprodeckConverter.Result r, Path cardsDir, String ownFile) throws IOException {
        Map<String, JsonObject> known = new LinkedHashMap<>();
        try (var files = Files.list(cardsDir)) {
            for (Path f : files.filter(f -> f.toString().endsWith(".json") && !f.getFileName().toString().equals(ownFile)).sorted().toList())
                for (JsonElement e : JsonParser.parseString(Files.readString(f)).getAsJsonObject().getAsJsonArray("cards"))
                    known.putIfAbsent(e.getAsJsonObject().getAsJsonObject("name").get("en").getAsString(), e.getAsJsonObject());
        }
        JsonArray cards = r.cardsFile().getAsJsonArray("cards");
        for (int i = 0; i < cards.size(); i++) {
            JsonObject mine = cards.get(i).getAsJsonObject(), old = known.get(mine.getAsJsonObject("name").get("en").getAsString());
            if (old == null) continue;
            JsonObject copy = old.deepCopy();
            // l'API peut renvoyer le numéro d'une autre illustration sans dire si le produit l'a imprimée : à vérifier à la main
            if (!mine.get("id").equals(copy.get("id")) && !copy.has("alias"))
                r.warnings().add("illustration à vérifier : " + mine.getAsJsonObject("name").get("en").getAsString()
                        + " (API " + mine.get("id") + ", mod " + copy.get("id") + ") ; autre image imprimée : nouvelle entrée avec alias");
            copy.add("set_number", mine.get("set_number"));
            copy.add("rarity", mine.get("rarity"));
            for (JsonObject file : List.of(r.boosterFile(), r.setFile()))
                if (file.has("cover_card") && file.get("cover_card").getAsLong() == mine.get("id").getAsLong()) file.add("cover_card", copy.get("id"));
            cards.set(i, copy);
        }
    }
    
    /** Relit chaque carte avec le parseur du mod ; renvoie le nombre de cartes à effet (à scripter). */
    static int validate(JsonObject cardsFile) {
        int effects = 0;
        for (JsonElement e : cardsFile.getAsJsonArray("cards")) {
            var card = CardJsonParser.parseCard(e.getAsJsonObject());      // lève une exception si invalide
            if (!card.isNormalMonster()) effects++;
        }
        return effects;
    }

    static JsonArray data(String body) {
        JsonObject o = JsonParser.parseString(body).getAsJsonObject();
        if (!o.has("data")) throw new IllegalStateException("Réponse sans 'data' : " + body.substring(0, Math.min(200, body.length())));
        return o.getAsJsonArray("data");
    }

    static String get(HttpClient http, String url) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60))
                .header("User-Agent", "YGOCraft-set-importer").GET().build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() != 200) throw new IOException("HTTP " + res.statusCode() + " pour " + url);
        Thread.sleep(100);                                                   // reste poli avec l'API publique
        return res.body();
    }

    static void write(Path file, JsonObject json) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, PRETTY.toJson(json) + "\n", StandardCharsets.UTF_8);
    }

    static Map<String, String> options(String[] args) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < args.length; i += 2) m.put(args[i].replaceFirst("^--", ""), args[i + 1]);
        return m;
    }
}
