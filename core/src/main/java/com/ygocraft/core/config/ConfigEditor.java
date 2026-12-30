package com.ygocraft.core.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.ygocraft.core.rules.BanRule;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Modification de {@code server.json} en jeu ({@code /ygo config}) : la liste des réglages, leur validation et
 * l'écriture. Le fichier est retouché en place : commentaires ({@code _…}) et clés inconnues sont gardés.
 */
public final class ConfigEditor {
    private ConfigEditor() {}

    public enum Type { BOOL, INT, DECIMAL, DATE, TEXT, URL, CHOICE, TYPES, CATEGORIES, BOOSTERS, UNLOCKS, CARDS, RULES, PRICES;
        public boolean isList() { return ordinal() >= CATEGORIES.ordinal(); }
    }

    /** @param used faux = présent dans le fichier mais pas encore lu par le mod */
    public record Setting(String path, Type type, long min, long max, List<String> choices, boolean used) {
        public String section() {
            String s = path.substring(0, path.indexOf('.'));
            return s.equals("client_requirement") ? "client" : s;
        }
    }

    private static final long ANY = Integer.MAX_VALUE;
    public static final List<Setting> SETTINGS = settings();

    private static List<Setting> settings() {
        List<Setting> s = new ArrayList<>();
        s.add(new Setting("unlock.mode", Type.CHOICE, 0, 0, List.of("fixed", "progressive"), true));
        add(s, Type.DATE, "unlock.current_date");
        num(s, 1, ANY, "unlock.progressive.days_per_step", "unlock.progressive.step_months");
        add(s, Type.UNLOCKS, "unlock.force_unlock", "unlock.force_lock");
        add(s, Type.BOOL, "banlist.use_recommended", "banlist.enforce_in_duels");
        add(s, Type.TYPES, "banlist.banned_types");
        add(s, Type.CARDS, "banlist.forbidden", "banlist.limited", "banlist.semi_limited");
        add(s, Type.RULES, "banlist.ban_rules");
        num(s, 1, ANY, "deck_rules.min_main", "deck_rules.max_main");
        num(s, 0, ANY, "deck_rules.max_extra", "deck_rules.max_side");
        num(s, 1, ANY, "deck_rules.max_copies");
        add(s, Type.BOOL, "deck_rules.require_unlocked_cards");
        add(s, Type.TEXT, "economy.currency_name.fr", "economy.currency_name.en");
        num(s, 0, ANY, "economy.starting_balance", "economy.welcome_boosters", "economy.win_reward",
                "economy.loss_reward", "economy.daily_login_reward");
        num(s, 1, ANY, "economy.max_balance");
        for (var bag : ServerConfig.MoneyBag.DEFAULTS) {
            String p = "economy.money_bags." + bag.size() + ".";
            add(s, Type.DECIMAL, p + "chance");
            num(s, 0, ANY, p + "min", p + "max");
        }
        add(s, Type.BOOL, "boosters.shop_enabled");
        add(s, Type.CATEGORIES, "boosters.allowed_categories");
        add(s, Type.BOOSTERS, "boosters.disabled");
        add(s, Type.DECIMAL, "boosters.chest_booster_chance");
        unused(s, Type.PRICES, "boosters.price_overrides");
        unused(s, Type.BOOL, "trading.enabled");
        unused(s, Type.INT, "trading.max_range_blocks");
        unused(s, Type.INT, "trading.confirm_lock_seconds");
        unused(s, Type.BOOL, "trading.allow_currency");
        num(s, 1, ANY, "duel.starting_lp", "duel.starting_hand", "duel.turn_timeout_seconds", "duel.response_timeout_seconds");
        num(s, 10, 20, "duel.duel_disk_max_range");
        num(s, 1, ANY, "duel.leave_grace_seconds", "duel.spectator_range", "duel.reconnect_grace_seconds");
        add(s, Type.BOOL, "duel.auto_pass_no_response", "duel.allow_loaner_decks");
        add(s, Type.URL, "images.full", "images.small");
        num(s, 1, ANY, "images.max_requests_per_second");
        add(s, Type.BOOL, "images.server_fallback", "duelists.enabled");
        num(s, 0, 4, "duelists.village_min", "duelists.village_max");
        num(s, 0, ANY, "duelists.wild_cap_per_zone", "duelists.reward_daily_cap");
        num(s, 1, ANY, "duelists.zone_radius", "duelists.wild_interval_seconds", "duelists.despawn_distance");
        add(s, Type.DECIMAL, "duelists.wild_chance");
        add(s, Type.BOOL, "daily.enabled");
        num(s, 0, ANY, "daily.count", "daily.reward", "daily.min_turns");
        add(s, Type.BOOL, "shadow_realm.enabled", "shadow_realm.guardian_exit", "shadow_realm.timed_exit",
                "shadow_realm.duelists", "shadow_realm.monsters",
                "shadow_realm.fragment_exit");
        num(s, 1, 64, "shadow_realm.fragments_needed");
        num(s, 1, ANY, "shadow_realm.timed_exit_minutes");
        add(s, Type.BOOL, "client_requirement.required");
        add(s, Type.TEXT, "client_requirement.download_url");
        return List.copyOf(s);
    }

    private static void add(List<Setting> s, Type t, String... paths) {
        for (String p : paths) s.add(new Setting(p, t, 0, ANY, List.of(), true));
    }

    private static void num(List<Setting> s, long min, long max, String... paths) {
        for (String p : paths) s.add(new Setting(p, Type.INT, min, max, List.of(), true));
    }

    private static void unused(List<Setting> s, Type t, String path) { s.add(new Setting(path, t, 0, ANY, List.of(), false)); }

    public static Setting setting(String path) {
        return SETTINGS.stream().filter(s -> s.path().equals(path)).findFirst().orElse(null);
    }

    public static JsonElement get(JsonObject root, String path) {
        JsonElement e = root;
        for (String k : path.split("\\.")) {
            if (e == null || !e.isJsonObject()) return null;
            e = e.getAsJsonObject().get(k);
        }
        return e;
    }

    public static void set(JsonObject root, String path, JsonElement value) {
        String[] keys = path.split("\\.");
        JsonObject o = root;
        for (int i = 0; i < keys.length - 1; i++) {
            JsonElement next = o.get(keys[i]);
            if (next == null || !next.isJsonObject()) o.add(keys[i], next = new JsonObject());
            o = next.getAsJsonObject();
        }
        o.add(keys[keys.length - 1], value);
    }

    public static boolean isValid(Setting s, JsonElement v) {
        if (v == null || v.isJsonNull()) return false;
        try {
            return switch (s.type()) {
                case BOOL -> v.getAsJsonPrimitive().isBoolean();
                case INT -> integer(v, s.min(), s.max());
                case DECIMAL -> v.getAsJsonPrimitive().isNumber() && v.getAsDouble() >= 0 && v.getAsDouble() <= 1;
                case DATE -> LocalDate.parse(text(v)).getYear() > 0;
                case TEXT -> !text(v).isBlank() && text(v).length() <= 500;
                case URL -> text(v).matches("https?://\\S+") && text(v).contains("{id}") && text(v).length() <= 500;
                case CHOICE -> s.choices().contains(text(v));
                case TYPES -> v.getAsJsonArray().asList().stream().allMatch(e -> ServerConfig.BANNABLE_TYPES.stream()
                        .anyMatch(f -> f.name().equalsIgnoreCase(text(e))));
                case CATEGORIES, BOOSTERS, UNLOCKS -> v.getAsJsonArray().asList().stream().allMatch(e -> text(e).matches("[a-z0-9_.:/-]{1,100}|[A-Za-z0-9_-]{1,32}"));
                case CARDS -> v.getAsJsonArray().asList().stream().allMatch(e -> integer(e, 1, ANY));
                case RULES -> v.getAsJsonArray().asList().stream().allMatch(e -> BanRule.parse(e.getAsJsonObject(), new ArrayList<>()) != null);
                case PRICES -> v.getAsJsonObject().entrySet().stream().allMatch(e -> integer(e.getValue(), 0, ANY));
            };
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String text(JsonElement e) {
        if (!e.getAsJsonPrimitive().isString()) throw new IllegalArgumentException("not a string");
        return e.getAsString();
    }

    private static boolean integer(JsonElement e, long min, long max) {
        if (!e.getAsJsonPrimitive().isNumber()) return false;
        long v = e.getAsBigDecimal().longValueExact();
        return v >= min && v <= max;
    }

    /**
     * Chemin du premier réglage refusé, ou {@code null} si tout est bon. {@code current} = le fichier avant
     * modification (pour les couples min / max, complété par {@code defaults}).
     */
    public static String firstInvalid(JsonObject current, JsonObject changes, JsonObject defaults) {
        for (var e : changes.entrySet()) {
            Setting s = setting(e.getKey());
            if (s == null || !isValid(s, e.getValue())) return e.getKey();
        }
        List<String[]> pairs = new ArrayList<>(List.of(new String[]{"deck_rules.min_main", "deck_rules.max_main"},
                new String[]{"duelists.village_min", "duelists.village_max"}));
        for (var bag : ServerConfig.MoneyBag.DEFAULTS)
            pairs.add(new String[]{"economy.money_bags." + bag.size() + ".min", "economy.money_bags." + bag.size() + ".max"});
        for (String[] p : pairs) {
            if (!changes.has(p[0]) && !changes.has(p[1])) continue;
            double[] v = new double[2];
            for (int i = 0; i < 2; i++) {
                JsonElement x = changes.has(p[i]) ? changes.get(p[i]) : get(current, p[i]);
                if (!isValid(setting(p[i]), x)) x = get(defaults, p[i]);
                v[i] = x.getAsDouble();
            }
            if (v[0] > v[1]) return changes.has(p[0]) ? p[0] : p[1];
        }
        return null;
    }

    public enum Status { SAVED, INVALID, CONFLICT, IO_ERROR }

    /** @param detail le réglage refusé, ou le message d'erreur d'écriture */
    public record Result(Status status, String detail) {}

    /** Empreinte du contenu du fichier : permet de voir qu'il a changé depuis l'ouverture de l'écran. */
    public static String version(String content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static final String START = "unlock.progressive.start_real_date";

    private static void write(Path file, JsonObject root) throws IOException {
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(tmp, PRETTY.toJson(root) + "\n", StandardCharsets.UTF_8);
        Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    private static boolean progressive(JsonObject root) {
        JsonElement mode = get(root, "unlock.mode");
        return mode != null && mode.isJsonPrimitive() && mode.getAsString().equals("progressive");
    }

    /**
     * Mode progressif : la date de départ réelle est tenue par le mod (notée si elle manque), et l'ancien
     * {@code start_format_date} passe dans {@code current_date}. Retourne vrai si le fichier a changé.
     */
    static boolean upgrade(JsonObject root, LocalDate today) {
        boolean changed = false;
        JsonElement prog = get(root, "unlock.progressive");
        JsonElement old = get(root, "unlock.progressive.start_format_date");
        if (old != null) {
            if (progressive(root)) set(root, "unlock.current_date", old);
            prog.getAsJsonObject().remove("start_format_date");
            changed = true;
        }
        if (progressive(root) && get(root, START) == null) {
            set(root, START, new JsonPrimitive(today.toString()));
            changed = true;
        }
        return changed;
    }

    /** {@link #upgrade} du fichier, au chargement par le serveur. */
    public static synchronized void upgradeFile(Path file) throws IOException {
        JsonObject root = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        if (upgrade(root, LocalDate.now())) write(file, root);
    }

    /**
     * Les changements sur le fichier lu. Changer le mode ou la date fait repartir la progression d'aujourd'hui ;
     * changer seulement le rythme repart de la date atteinte (la date du jeu ne saute pas).
     */
    public static void apply(JsonObject root, JsonObject changes, LocalDate today) {
        upgrade(root, today);
        boolean restart = changes.has("unlock.mode") || changes.has("unlock.current_date");
        boolean pace = changes.has("unlock.progressive.days_per_step") || changes.has("unlock.progressive.step_months");
        String reached = pace && !restart && progressive(root) ? ServerConfigParser
                .parse(new java.io.StringReader(root.toString())).config().unlock().formatDate(today).toString() : null;
        changes.entrySet().forEach(e -> set(root, e.getKey(), e.getValue()));
        if (reached != null) set(root, "unlock.current_date", new JsonPrimitive(reached));
        if (progressive(root) && (restart || pace || get(root, START) == null))
            set(root, START, new JsonPrimitive(today.toString()));
    }

    /** Applique {@code changes} ({"chemin.du.reglage": valeur}) au fichier. Rien n'est écrit en cas de refus. */
    public static synchronized Result save(Path file, String expectedVersion, JsonObject changes, JsonObject defaults) {
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            if (!version(content).equals(expectedVersion)) return new Result(Status.CONFLICT, "");
            JsonObject root = JsonParser.parseString(content).getAsJsonObject();
            String bad = firstInvalid(root, changes, defaults);
            if (bad != null) return new Result(Status.INVALID, bad);
            apply(root, changes, LocalDate.now());
            write(file, root);
            return new Result(Status.SAVED, "");
        } catch (IOException | RuntimeException e) {
            return new Result(Status.IO_ERROR, String.valueOf(e.getMessage()));
        }
    }
}
