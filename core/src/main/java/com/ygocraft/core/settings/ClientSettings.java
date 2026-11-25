package com.ygocraft.core.settings;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.List;
import java.util.Locale;

/**
 * Réglages propres à chaque joueur ({@code config/ygocraft/client.json}). Purement visuels : ils ne changent JAMAIS
 * les règles appliquées par le serveur.
 *
 * @param responsePrompts   afficher l'invite « Voulez-vous répondre ? [Choisir une carte] / [Passer] »
 * @param highlightPlayable faire briller les cartes activables / cibles légales
 * @param autoPassWhenNone  passer automatiquement si rien n'est activable (après un délai aléatoire, pour ne pas
 *                          révéler à l'adversaire qu'on n'a rien)
 * @param cardLanguage      langue des noms / textes des cartes : {@code auto} (= langue du jeu) ou un code ("fr", "en"…)
 * @param imageCacheMb      quota disque du cache d'illustrations
 * @param sleeve            pochette (dos des cartes) prédéfinie, visible par l'adversaire (voir {@link Sleeves})
 */
public record ClientSettings(boolean responsePrompts, boolean highlightPlayable, boolean autoPassWhenNone,
                             String cardLanguage, int imageCacheMb, String sleeve) {

    public static final String AUTO = "auto";
    /** Langues proposées dans l'écran de réglages (les données de carte retombent sur l'anglais si besoin). */
    public static final List<String> LANGUAGES = List.of(AUTO, "fr", "en", "de", "it", "es", "pt");
    public static final ClientSettings DEFAULT = new ClientSettings(true, true, true, AUTO, 1024, Sleeves.CLASSIC);

    public ClientSettings(boolean responsePrompts, boolean highlightPlayable, boolean autoPassWhenNone, String cardLanguage, int imageCacheMb) {
        this(responsePrompts, highlightPlayable, autoPassWhenNone, cardLanguage, imageCacheMb, Sleeves.CLASSIC);
    }

    public ClientSettings {
        cardLanguage = cardLanguage == null || cardLanguage.isBlank() ? AUTO : cardLanguage.toLowerCase(Locale.ROOT);
        imageCacheMb = Math.max(64, Math.min(16384, imageCacheMb));
        sleeve = Sleeves.clean(sleeve);
    }

    /** Langue à utiliser pour les cartes, d'après la langue du jeu ("fr_fr" → "fr"). */
    public String effectiveCardLanguage(String gameLanguage) {
        if (!AUTO.equals(cardLanguage)) return cardLanguage;
        String g = gameLanguage == null ? "en" : gameLanguage.toLowerCase(Locale.ROOT);
        int sep = g.indexOf('_');
        return sep > 0 ? g.substring(0, sep) : g;
    }

    public ClientSettings withResponsePrompts(boolean v) { return new ClientSettings(v, highlightPlayable, autoPassWhenNone, cardLanguage, imageCacheMb, sleeve); }
    public ClientSettings withHighlightPlayable(boolean v) { return new ClientSettings(responsePrompts, v, autoPassWhenNone, cardLanguage, imageCacheMb, sleeve); }
    public ClientSettings withAutoPassWhenNone(boolean v) { return new ClientSettings(responsePrompts, highlightPlayable, v, cardLanguage, imageCacheMb, sleeve); }
    public ClientSettings withCardLanguage(String v) { return new ClientSettings(responsePrompts, highlightPlayable, autoPassWhenNone, v, imageCacheMb, sleeve); }
    public ClientSettings withSleeve(String v) { return new ClientSettings(responsePrompts, highlightPlayable, autoPassWhenNone, cardLanguage, imageCacheMb, v); }

    /** Langue suivante dans {@link #LANGUAGES} (bouton qui fait défiler les choix). */
    public ClientSettings nextCardLanguage() {
        int i = LANGUAGES.indexOf(cardLanguage);
        return withCardLanguage(LANGUAGES.get((i + 1) % LANGUAGES.size()));
    }

    // ------------------------------------------------------------------ JSON (lecture tolérante)

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Lit le fichier ; champ manquant, de mauvais type ou JSON invalide → valeur par défaut (jamais d'exception). */
    public static ClientSettings parse(String json) {
        JsonObject o;
        try {
            JsonElement e = JsonParser.parseString(json == null ? "" : json);
            if (!e.isJsonObject()) return DEFAULT;
            o = e.getAsJsonObject();
        } catch (RuntimeException e) {
            return DEFAULT;
        }
        return new ClientSettings(bool(o, "response_prompts", DEFAULT.responsePrompts),
                bool(o, "highlight_playable", DEFAULT.highlightPlayable),
                bool(o, "auto_pass_when_none", DEFAULT.autoPassWhenNone),
                str(o, "card_language", DEFAULT.cardLanguage),
                integer(o, "image_cache_mb", DEFAULT.imageCacheMb),
                str(o, "sleeve", DEFAULT.sleeve));
    }

    public String toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("response_prompts", responsePrompts);
        o.addProperty("highlight_playable", highlightPlayable);
        o.addProperty("auto_pass_when_none", autoPassWhenNone);
        o.addProperty("card_language", cardLanguage);
        o.addProperty("image_cache_mb", imageCacheMb);
        o.addProperty("sleeve", sleeve);
        return GSON.toJson(o);
    }

    private static boolean bool(JsonObject o, String k, boolean d) {
        JsonElement e = o.get(k);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() ? e.getAsBoolean() : d;
    }

    private static String str(JsonObject o, String k, String d) {
        try { return o.has(k) ? o.get(k).getAsString() : d; } catch (RuntimeException e) { return d; }
    }

    private static int integer(JsonObject o, String k, int d) {
        try { return o.has(k) ? o.get(k).getAsInt() : d; } catch (RuntimeException e) { return d; }
    }
}
