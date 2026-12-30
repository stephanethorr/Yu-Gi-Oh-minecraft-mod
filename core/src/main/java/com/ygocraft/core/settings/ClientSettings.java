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
 * @param customBack        utiliser son image de dos perso (fichier config/ygocraft/card_back.png ou URL), visible par soi seul
 * @param customBackUrl     URL https de l'image perso (vide = le fichier local)
 * @param pixelArt          illustrations des cartes pixellisées « style Minecraft » (activé par défaut)
 * @param effects           sons et animations (ouverture de boosters, fin de duel) ; activé par défaut
 * @param transparentDuel   fond du duel transparent (le monde reste visible derrière le terrain) ; non par défaut
 * @param holograms         monstres des duels en hologramme dans le monde ; activé par défaut
 * @param companions        monstres compagnons qui suivent les joueurs hors duel ; activé par défaut
 * @param millenniumTab     onglet des emplacements du Millénium visible dans l'inventaire (bouton œil) ; oui par défaut
 */
public record ClientSettings(boolean responsePrompts, boolean highlightPlayable, boolean autoPassWhenNone,
                             String cardLanguage, int imageCacheMb, String sleeve, boolean customBack, String customBackUrl,
                             boolean pixelArt, boolean effects, boolean transparentDuel, boolean millenniumTab, boolean holograms, boolean companions) {

    public static final String AUTO = "auto";
    /** Langues proposées dans l'écran de réglages (les données de carte retombent sur l'anglais si besoin). */
    public static final List<String> LANGUAGES = List.of(AUTO, "fr", "en", "de", "it", "es", "pt");
    public static final ClientSettings DEFAULT = new ClientSettings(true, true, true, AUTO, 1024, Sleeves.CLASSIC, true, "", true, true, false, true, true, true);

    public ClientSettings(boolean responsePrompts, boolean highlightPlayable, boolean autoPassWhenNone, String cardLanguage, int imageCacheMb,
                          String sleeve) {
        this(responsePrompts, highlightPlayable, autoPassWhenNone, cardLanguage, imageCacheMb, sleeve, true, "", true, true, false, true, true, true);
    }

    public ClientSettings(boolean responsePrompts, boolean highlightPlayable, boolean autoPassWhenNone, String cardLanguage, int imageCacheMb) {
        this(responsePrompts, highlightPlayable, autoPassWhenNone, cardLanguage, imageCacheMb, Sleeves.CLASSIC, true, "", true, true, false, true, true, true);
    }

    public ClientSettings {
        cardLanguage = cardLanguage == null || cardLanguage.isBlank() ? AUTO : cardLanguage.toLowerCase(Locale.ROOT);
        imageCacheMb = Math.max(64, Math.min(16384, imageCacheMb));
        sleeve = Sleeves.clean(sleeve);
        customBackUrl = cleanUrl(customBackUrl);
    }

    /** Langue à utiliser pour les cartes, d'après la langue du jeu ("fr_fr" → "fr"). */
    public String effectiveCardLanguage(String gameLanguage) {
        if (!AUTO.equals(cardLanguage)) return cardLanguage;
        String g = gameLanguage == null ? "en" : gameLanguage.toLowerCase(Locale.ROOT);
        int sep = g.indexOf('_');
        return sep > 0 ? g.substring(0, sep) : g;
    }

    public ClientSettings withResponsePrompts(boolean v) { return new ClientSettings(v, highlightPlayable, autoPassWhenNone, cardLanguage, imageCacheMb, sleeve, customBack, customBackUrl, pixelArt, effects, transparentDuel, millenniumTab, holograms, companions); }
    public ClientSettings withHighlightPlayable(boolean v) { return new ClientSettings(responsePrompts, v, autoPassWhenNone, cardLanguage, imageCacheMb, sleeve, customBack, customBackUrl, pixelArt, effects, transparentDuel, millenniumTab, holograms, companions); }
    public ClientSettings withAutoPassWhenNone(boolean v) { return new ClientSettings(responsePrompts, highlightPlayable, v, cardLanguage, imageCacheMb, sleeve, customBack, customBackUrl, pixelArt, effects, transparentDuel, millenniumTab, holograms, companions); }
    public ClientSettings withCardLanguage(String v) { return new ClientSettings(responsePrompts, highlightPlayable, autoPassWhenNone, v, imageCacheMb, sleeve, customBack, customBackUrl, pixelArt, effects, transparentDuel, millenniumTab, holograms, companions); }
    public ClientSettings withSleeve(String v) { return new ClientSettings(responsePrompts, highlightPlayable, autoPassWhenNone, cardLanguage, imageCacheMb, v, customBack, customBackUrl, pixelArt, effects, transparentDuel, millenniumTab, holograms, companions); }
    public ClientSettings withCustomBack(boolean v) { return new ClientSettings(responsePrompts, highlightPlayable, autoPassWhenNone, cardLanguage, imageCacheMb, sleeve, v, customBackUrl, pixelArt, effects, transparentDuel, millenniumTab, holograms, companions); }
    public ClientSettings withCustomBackUrl(String v) { return new ClientSettings(responsePrompts, highlightPlayable, autoPassWhenNone, cardLanguage, imageCacheMb, sleeve, customBack, v, pixelArt, effects, transparentDuel, millenniumTab, holograms, companions); }

    public ClientSettings withTransparentDuel(boolean v) { return new ClientSettings(responsePrompts, highlightPlayable, autoPassWhenNone, cardLanguage, imageCacheMb, sleeve, customBack, customBackUrl, pixelArt, effects, v, millenniumTab, holograms, companions); }

    public ClientSettings withEffects(boolean v) { return new ClientSettings(responsePrompts, highlightPlayable, autoPassWhenNone, cardLanguage, imageCacheMb, sleeve, customBack, customBackUrl, pixelArt, v, transparentDuel, millenniumTab, holograms, companions); }

    public ClientSettings withMillenniumTab(boolean v) { return new ClientSettings(responsePrompts, highlightPlayable, autoPassWhenNone, cardLanguage, imageCacheMb, sleeve, customBack, customBackUrl, pixelArt, effects, transparentDuel, v, holograms, companions); }

    public ClientSettings withPixelArt(boolean v) { return new ClientSettings(responsePrompts, highlightPlayable, autoPassWhenNone, cardLanguage, imageCacheMb, sleeve, customBack, customBackUrl, v, effects, transparentDuel, millenniumTab, holograms, companions); }

    public ClientSettings withHolograms(boolean v) { return new ClientSettings(responsePrompts, highlightPlayable, autoPassWhenNone, cardLanguage, imageCacheMb, sleeve, customBack, customBackUrl, pixelArt, effects, transparentDuel, millenniumTab, v, companions); }

    public ClientSettings withCompanions(boolean v) { return new ClientSettings(responsePrompts, highlightPlayable, autoPassWhenNone, cardLanguage, imageCacheMb, sleeve, customBack, customBackUrl, pixelArt, effects, transparentDuel, millenniumTab, holograms, v); }

    /** URL d'image acceptée : https uniquement, 512 caractères au plus, sans espaces ; sinon vide. */
    public static String cleanUrl(String url) {
        if (url == null) return "";
        String u = url.trim();
        return u.startsWith("https://") && u.length() <= 512 && !u.contains(" ") ? u : "";
    }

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
                str(o, "sleeve", DEFAULT.sleeve),
                bool(o, "custom_back", DEFAULT.customBack),
                str(o, "custom_back_url", DEFAULT.customBackUrl),
                bool(o, "pixel_art", DEFAULT.pixelArt),
                bool(o, "effects", DEFAULT.effects),
                bool(o, "transparent_duel", DEFAULT.transparentDuel),
                bool(o, "millennium_tab", DEFAULT.millenniumTab),
                bool(o, "holograms", DEFAULT.holograms),
                bool(o, "companions", DEFAULT.companions));
    }

    public String toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("response_prompts", responsePrompts);
        o.addProperty("highlight_playable", highlightPlayable);
        o.addProperty("auto_pass_when_none", autoPassWhenNone);
        o.addProperty("card_language", cardLanguage);
        o.addProperty("image_cache_mb", imageCacheMb);
        o.addProperty("sleeve", sleeve);
        o.addProperty("custom_back", customBack);
        o.addProperty("custom_back_url", customBackUrl);
        o.addProperty("pixel_art", pixelArt);
        o.addProperty("effects", effects);
        o.addProperty("transparent_duel", transparentDuel);
        o.addProperty("millennium_tab", millenniumTab);
        o.addProperty("holograms", holograms);
        o.addProperty("companions", companions);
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
