package com.ygocraft.core.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.core.rules.Banlist;
import com.ygocraft.core.rules.DeckRules;

import java.io.Reader;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Lecture tolérante de {@code server.json} : tout champ absent prend sa valeur par défaut, et chaque
 * valeur invalide est signalée dans {@link Result#warnings()} (affichées dans la console) sans bloquer
 * le démarrage. Un fichier illisible (JSON cassé) lève une exception : le serveur garde alors l'ancienne config.
 */
public final class ServerConfigParser {
    private ServerConfigParser() {}

    public record Result(ServerConfig config, List<String> warnings) {}

    public static Result parse(Reader reader) { return parse(reader, Banlist.NONE); }

    /**
     * {@code recommended} : liste conseillée livrée avec le mod, ajoutée aux listes du fichier sauf si
     * {@code banlist.use_recommended} vaut false (absent = true : un serveur existant reçoit les mises à jour).
     */
    public static Result parse(Reader reader, Banlist recommended) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        List<String> w = new ArrayList<>();

        JsonObject u = obj(root, "unlock");
        JsonObject prog = obj(u, "progressive");
        String mode = str(u, "mode", "fixed");
        if (!mode.equals("fixed") && !mode.equals("progressive")) {
            w.add("unlock.mode '" + mode + "' inconnu (fixed|progressive) : 'fixed' utilisé");
            mode = "fixed";
        }
        ServerConfig.Unlock unlock = new ServerConfig.Unlock(mode,
                // ancien réglage start_format_date : la date de départ du mode progressif est maintenant current_date
                date(mode.equals("progressive") && prog.has("start_format_date") ? prog : u,
                        mode.equals("progressive") && prog.has("start_format_date") ? "start_format_date" : "current_date",
                        LocalDate.of(2002, 3, 8), w),
                date(prog, "start_real_date", LocalDate.now(), w),
                positive(prog, "days_per_step", 14, w), positive(prog, "step_months", 3, w),
                strings(u, "force_unlock"), strings(u, "force_lock"));

        JsonObject b = obj(root, "banlist");
        Banlist banlist = new Banlist(ids(b, "forbidden", w), ids(b, "limited", w), ids(b, "semi_limited", w));
        if (bool(b, "use_recommended", true)) banlist = banlist.merge(recommended);

        List<com.ygocraft.core.rules.BanRule> banRules = new ArrayList<>();
        JsonElement rulesJson = b.get("ban_rules");
        if (rulesJson != null) {
            if (!rulesJson.isJsonArray()) w.add("banlist.ban_rules doit être une liste [ {…}, {…} ] : ignoré");
            else for (JsonElement r : rulesJson.getAsJsonArray()) {
                if (!r.isJsonObject()) { w.add("banlist.ban_rules : chaque règle est un objet {…} : " + r); continue; }
                var rule = com.ygocraft.core.rules.BanRule.parse(r.getAsJsonObject(), w);
                if (rule != null) banRules.add(rule);
            }
        }

        var bannedTypes = java.util.EnumSet.noneOf(com.ygocraft.engine.card.MonsterFrame.class);
        for (String type : strings(b, "banned_types")) {
            var frame = ServerConfig.BANNABLE_TYPES.stream().filter(x -> x.name().equalsIgnoreCase(type)).findFirst();
            if (frame.isPresent()) bannedTypes.add(frame.get());
            else w.add("banlist.banned_types : type inconnu '" + type + "' (ritual, fusion, synchro, xyz, pendulum, link)");
        }

        JsonObject d = obj(root, "deck_rules");
        DeckRules rules = new DeckRules(positive(d, "min_main", 40, w), positive(d, "max_main", 60, w),
                nonNegative(d, "max_extra", 15, w), nonNegative(d, "max_side", 15, w), positive(d, "max_copies", 3, w),
                bool(d, "require_unlocked_cards", true));
        if (rules.minMain() > rules.maxMain()) w.add("deck_rules.min_main > max_main");

        JsonObject e = obj(root, "economy");
        JsonObject currency = obj(e, "currency_name");
        ServerConfig.Economy economy = new ServerConfig.Economy(str(currency, "fr", "Points de Duel"),
                str(currency, "en", "Duel Points"), nonNegative(e, "starting_balance", 500, w),
                nonNegative(e, "welcome_boosters", 3, w), nonNegative(e, "win_reward", 100, w),
                nonNegative(e, "loss_reward", 30, w), nonNegative(e, "daily_login_reward", 50, w),
                positive(e, "max_balance", 1_000_000, w), moneyBags(obj(e, "money_bags"), w));

        JsonObject bo = obj(root, "boosters");
        List<String> categories = new ArrayList<>(strings(bo, "allowed_categories"));
        if (categories.isEmpty()) categories.add("classic");
        ServerConfig.Boosters boosters = new ServerConfig.Boosters(bool(bo, "shop_enabled", true), List.copyOf(categories),
                strings(bo, "disabled"), chance(bo, "chest_booster_chance", 0.55, w));

        JsonObject du = obj(root, "duel");
        int range = positive(du, "duel_disk_max_range", 15, w);
        if (range < 10 || range > 20) {
            w.add("duel.duel_disk_max_range doit être entre 10 et 20 : " + range + " ramené dans l'intervalle");
            range = Math.clamp(range, 10, 20);
        }
        ServerConfig.Duel duel = new ServerConfig.Duel(positive(du, "starting_lp", 8000, w), positive(du, "starting_hand", 5, w),
                positive(du, "turn_timeout_seconds", 180, w), positive(du, "response_timeout_seconds", 30, w),
                range, positive(du, "leave_grace_seconds", 10, w), positive(du, "spectator_range", 32, w),
                bool(du, "auto_pass_no_response", true), bool(du, "allow_loaner_decks", true),
                positive(du, "reconnect_grace_seconds", 60, w));

        JsonObject im = obj(root, "images");
        ServerConfig.Images images = new ServerConfig.Images(
                str(im, "full", "https://images.ygoprodeck.com/images/cards_cropped/{id}.jpg"),
                str(im, "small", "https://images.ygoprodeck.com/images/cards_small/{id}.jpg"),
                positive(im, "max_requests_per_second", 10, w), bool(im, "server_fallback", true));
        for (String url : List.of(images.full(), images.small()))
            if (!url.contains("{id}")) w.add("images : l'URL '" + url + "' ne contient pas {id}");

        String download = str(obj(root, "client_requirement"), "download_url",
                "https://github.com/stephanethorr/Yu-Gi-Oh-minecraft-mod/releases");

        return new Result(new ServerConfig(unlock, banlist, bool(b, "enforce_in_duels", true), List.copyOf(banRules), rules, economy,
                boosters, duel, images, download, bool(obj(root, "client_requirement"), "required", true), duelists(obj(root, "duelists"), w), bannedTypes,
                daily(obj(root, "daily"), w), shadow(obj(root, "shadow_realm"), w)),
                List.copyOf(w));
    }

    /** {@code duelists} : duellistes errants (villages : 2 à 4, partout : plafond par zone). */
    private static com.ygocraft.core.duelist.DuelistSpawnRules.Settings duelists(JsonObject o, List<String> w) {
        var d = com.ygocraft.core.duelist.DuelistSpawnRules.Settings.DEFAULTS;
        int min = nonNegative(o, "village_min", d.villageMin(), w), max = nonNegative(o, "village_max", d.villageMax(), w);
        if (min > 4 || max > 4) w.add("duelists : 4 duellistes au plus par village (valeur ramenée à 4)");
        if (min > max) w.add("duelists.village_min > village_max : village_max = village_min");
        var s = new com.ygocraft.core.duelist.DuelistSpawnRules.Settings(bool(o, "enabled", d.enabled()), min, max,
                nonNegative(o, "wild_cap_per_zone", d.wildCapPerZone(), w), positive(o, "zone_radius", d.zoneRadius(), w),
                positive(o, "wild_interval_seconds", d.wildIntervalSeconds(), w), chance(o, "wild_chance", d.wildChance(), w),
                positive(o, "despawn_distance", d.despawnDistance(), w), nonNegative(o, "reward_daily_cap", d.rewardDailyCap(), w));
        return s;
    }

    /** {@code daily} : défis quotidiens. */
    private static com.ygocraft.core.daily.DailyQuests.Settings daily(JsonObject o, List<String> w) {
        var d = com.ygocraft.core.daily.DailyQuests.Settings.DEFAULTS;
        return new com.ygocraft.core.daily.DailyQuests.Settings(bool(o, "enabled", d.enabled()), nonNegative(o, "count", d.count(), w),
                nonNegative(o, "reward", (int) d.reward(), w), nonNegative(o, "min_turns", d.minTurns(), w));
    }
    /** {@code shadow_realm} : royaume des ombres (envoi après un duel perdu et moyens d'en sortir). */
    private static com.ygocraft.core.shadow.ShadowRules.Settings shadow(JsonObject o, List<String> w) {
        var d = com.ygocraft.core.shadow.ShadowRules.Settings.DEFAULTS;
        return new com.ygocraft.core.shadow.ShadowRules.Settings(bool(o, "enabled", d.enabled()),
                bool(o, "guardian_exit", d.guardianExit()), bool(o, "timed_exit", d.timedExit()),
                positive(o, "timed_exit_minutes", d.timedExitMinutes(), w),
                bool(o, "duelists", d.duelists()), bool(o, "monsters", d.monsters()),
                bool(o, "fragment_exit", d.fragmentExit()), positive(o, "fragments_needed", d.fragments(), w));
    }

    // ------------------------------------------------------------------ lecture tolérante

    private static JsonObject obj(JsonObject o, String key) {
        JsonElement e = o == null ? null : o.get(key);
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
    }

    private static String str(JsonObject o, String key, String def) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : def;
    }



    /** {@code economy.money_bags} : {"small": {"chance": 0.2, "min": 25, "max": 50}, …} ; absent → valeurs par défaut. */
    private static List<ServerConfig.MoneyBag> moneyBags(JsonObject o, List<String> w) {
        List<ServerConfig.MoneyBag> out = new ArrayList<>();
        for (ServerConfig.MoneyBag d : ServerConfig.MoneyBag.DEFAULTS) {
            JsonObject b = obj(o, d.size());
            out.add(new ServerConfig.MoneyBag(d.size(), chance(b, "chance", d.chance(), w),
                    nonNegative(b, "min", (int) d.min(), w), nonNegative(b, "max", (int) d.max(), w)));
        }
        return out;
    }
    /** Probabilité entre 0 et 1 (valeur hors limites ramenée dans l'intervalle, avec avertissement). */
    private static double chance(JsonObject o, String key, double def, List<String> w) {
        if (o == null || !o.has(key)) return def;
        try {
            double v = o.get(key).getAsDouble();
            if (v < 0 || v > 1 || Double.isNaN(v)) {
                w.add(key + " doit être entre 0 et 1 : " + v + " ramené dans l'intervalle");
                return Double.isNaN(v) ? def : Math.max(0, Math.min(1, v));
            }
            return v;
        } catch (RuntimeException e) {
            w.add(key + " invalide : " + o.get(key) + " (" + def + " utilisé)");
            return def;
        }
    }
    private static boolean bool(JsonObject o, String key, boolean def) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsBoolean() : def;
    }

    private static int positive(JsonObject o, String key, int def, List<String> w) {
        long v = number(o, key, def, w);
        if (v <= 0) { w.add(key + " doit être > 0 : " + def + " utilisé"); return def; }
        return (int) Math.min(v, Integer.MAX_VALUE);
    }

    private static int nonNegative(JsonObject o, String key, int def, List<String> w) {
        long v = number(o, key, def, w);
        if (v < 0) { w.add(key + " doit être >= 0 : " + def + " utilisé"); return def; }
        return (int) Math.min(v, Integer.MAX_VALUE);
    }

    private static long number(JsonObject o, String key, long def, List<String> w) {
        JsonElement e = o.get(key);
        if (e == null) return def;
        try {
            return e.getAsLong();
        } catch (RuntimeException ex) {
            w.add(key + " n'est pas un nombre : " + def + " utilisé");
            return def;
        }
    }

    private static LocalDate date(JsonObject o, String key, LocalDate def, List<String> w) {
        JsonElement e = o.get(key);
        if (e == null) return def;
        try {
            return LocalDate.parse(e.getAsString());
        } catch (RuntimeException ex) {
            w.add(key + " : date invalide '" + e + "' (format AAAA-MM-JJ) : " + def + " utilisé");
            return def;
        }
    }

    private static Set<String> strings(JsonObject o, String key) {
        Set<String> out = new LinkedHashSet<>();
        JsonElement e = o.get(key);
        if (e != null && e.isJsonArray()) for (JsonElement x : e.getAsJsonArray()) out.add(x.getAsString().trim());
        return Set.copyOf(out);
    }

    /** Liste d'un datapack ({@code data/<ns>/ygocraft/banlists/*.json}) : {@code forbidden}, {@code limited}, {@code semi_limited}. */
    public static Banlist parseBanlist(Reader reader, List<String> warnings) {
        JsonObject o = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
        return new Banlist(ids(o, "forbidden", warnings), ids(o, "limited", warnings), ids(o, "semi_limited", warnings));
    }

    private static Set<Long> ids(JsonObject o, String key, List<String> w) {
        Set<Long> out = new LinkedHashSet<>();
        JsonElement e = o.get(key);
        if (e != null && e.isJsonArray()) {
            for (JsonElement x : (JsonArray) e) {
                try {
                    out.add(x.getAsLong());
                } catch (RuntimeException ex) {
                    w.add("banlist." + key + " : ID de carte invalide " + x);
                }
            }
        }
        return Set.copyOf(out);
    }
}
