package com.ygocraft.core.profile;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.core.deck.Deck;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Format disque d'un profil (versionné). L'encodage se fait sous le verrou du profil (instantané
 * cohérent), l'écriture disque ensuite hors thread serveur.
 *
 * <pre>
 * { "format": 1, "uuid": "...", "wallet": 500, "starter_granted": true, "active_deck": "d1",
 *   "collection": { "89631139": 2, ... },
 *   "decks": [ { "id": "d1", "name": "Dragons", "main": [...], "extra": [...], "side": [...] } ] }
 * </pre>
 */
public final class ProfileCodec {
    private ProfileCodec() {}

    public static final int FORMAT = 1;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static String encode(PlayerProfile p) {
        p.lock().lock();
        try {
            JsonObject root = new JsonObject();
            root.addProperty("format", FORMAT);
            root.addProperty("uuid", p.uuid().toString());
            root.addProperty("wallet", p.wallet());
            root.addProperty("starter_granted", p.starterGranted());
            if (p.lastDailyRewardDay() != Long.MIN_VALUE) root.addProperty("last_daily_reward_day", p.lastDailyRewardDay());
            if (p.botRewardDay() != Long.MIN_VALUE) {
                root.addProperty("bot_reward_day", p.botRewardDay());
                root.addProperty("bot_rewards_today", p.botRewardsToday());
            }
            if (p.dailyDay() != Long.MIN_VALUE) {                    // défis quotidiens
                JsonObject daily = new JsonObject();
                p.dailyProgress().forEach(daily::addProperty);
                root.addProperty("daily_day", p.dailyDay());
                root.add("daily_progress", daily);
            }
            if (p.activeDeckId() != null) root.addProperty("active_deck", p.activeDeckId());
            if (p.careerCleared() > 0) root.addProperty("career", p.careerCleared());
            JsonObject mil = new JsonObject();                       // objets du Millénium (absent des anciens profils)
            for (var st : com.ygocraft.core.millennium.Millennium.Stat.values())
                if (p.millenniumStat(st) > 0) mil.addProperty(st.name().toLowerCase(java.util.Locale.ROOT), p.millenniumStat(st));
            mil.addProperty("claimed", p.millenniumClaimed());
            mil.addProperty("equipped", p.millenniumEquipped());
            mil.addProperty("hidden", p.millenniumHidden());
            mil.addProperty("charged", p.millenniumCharged());
            mil.addProperty("order", p.millenniumOrder());
            root.add("millennium", mil);
            JsonObject coll = new JsonObject();
            p.collectionView().entrySet().stream().sorted(Map.Entry.comparingByKey())
                    .forEach(e -> coll.addProperty(Long.toString(e.getKey()), e.getValue()));
            root.add("collection", coll);
            JsonArray decks = new JsonArray();
            for (Deck d : p.decks().values()) {
                JsonObject o = new JsonObject();
                o.addProperty("id", d.id());
                o.addProperty("name", d.name());
                o.add("main", ids(d.main()));
                o.add("extra", ids(d.extra()));
                o.add("side", ids(d.side()));
                if (d.coverCardId() != 0) o.addProperty("cover", d.coverCardId());
                decks.add(o);
            }
            root.add("decks", decks);
            if (!p.grants().isEmpty()) {                             // absents des anciens profils
                JsonArray grants = new JsonArray();
                p.grants().forEach(grants::add);
                root.add("grants", grants);
            }
            if (!p.boostersOwed().isEmpty()) {
                JsonObject owed = new JsonObject();
                p.boostersOwed().forEach(owed::addProperty);
                root.add("boosters_owed", owed);
            }
            return GSON.toJson(root);
        } finally {
            p.lock().unlock();
        }
    }

    public static PlayerProfile decode(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        int format = root.get("format").getAsInt();
        if (format != FORMAT) throw new IllegalArgumentException("Unsupported profile format " + format);
        PlayerProfile p = new PlayerProfile(UUID.fromString(root.get("uuid").getAsString()));
        p.setWallet(root.get("wallet").getAsLong());
        if (root.has("starter_granted") && root.get("starter_granted").getAsBoolean()) p.markStarterGranted();
        if (root.has("last_daily_reward_day")) p.setLastDailyRewardDay(root.get("last_daily_reward_day").getAsLong());
        if (root.has("bot_reward_day")) p.setBotRewards(root.get("bot_reward_day").getAsLong(),
                root.has("bot_rewards_today") ? root.get("bot_rewards_today").getAsInt() : 0);
        if (root.has("daily_day") && root.has("daily_progress"))
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("daily_progress").entrySet())
                p.setDailyProgress(root.get("daily_day").getAsLong(), e.getKey(), e.getValue().getAsInt());
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("collection").entrySet()) {
            int n = e.getValue().getAsInt();
            if (n > 0) p.addCards(Long.parseLong(e.getKey()), n);
        }
        for (JsonElement el : root.getAsJsonArray("decks")) {
            JsonObject o = el.getAsJsonObject();
            p.putDeck(new Deck(o.get("id").getAsString(), o.get("name").getAsString(),
                    longs(o.getAsJsonArray("main")), longs(o.getAsJsonArray("extra")), longs(o.getAsJsonArray("side")),
                    o.has("cover") ? o.get("cover").getAsLong() : 0L));
        }
        if (root.has("active_deck")) p.setActiveDeck(root.get("active_deck").getAsString());
        if (root.has("millennium")) {
            JsonObject mil = root.getAsJsonObject("millennium");
            var stats = com.ygocraft.core.millennium.Millennium.Stat.values();
            long[] values = new long[stats.length];
            for (var st : stats) {
                String k = st.name().toLowerCase(java.util.Locale.ROOT);
                if (mil.has(k)) values[st.ordinal()] = Math.max(0, mil.get(k).getAsLong());
            }
            p.addMillenniumStats(values);
            if (mil.has("order")) p.setMillenniumOrder(mil.get("order").getAsInt());
            if (mil.has("charged")) p.setMillenniumCharged(mil.get("charged").getAsInt());
            p.setMillenniumMasks(mil.has("claimed") ? mil.get("claimed").getAsInt() : 0,
                    mil.has("equipped") ? mil.get("equipped").getAsInt() : 0, mil.has("hidden") ? mil.get("hidden").getAsInt() : 0);
        }
        if (root.has("grants")) for (JsonElement g : root.getAsJsonArray("grants")) p.addGrant(g.getAsString());
        if (root.has("boosters_owed"))
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("boosters_owed").entrySet())
                if (e.getValue().getAsInt() > 0) p.addBoostersOwed(e.getKey(), e.getValue().getAsInt());
        if (root.has("career")) p.setCareerCleared(root.get("career").getAsInt());
        p.clearDirty();
        return p;
    }

    private static JsonArray ids(List<Long> ids) {
        JsonArray a = new JsonArray();
        ids.forEach(a::add);
        return a;
    }

    private static List<Long> longs(JsonArray a) {
        List<Long> out = new ArrayList<>(a.size());
        for (JsonElement e : a) out.add(e.getAsLong());
        return out;
    }
}
