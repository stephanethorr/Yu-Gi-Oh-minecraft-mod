package com.ygocraft.core.biome;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.core.duel.BotDecks;
import com.ygocraft.core.rules.Banlist;
import com.ygocraft.core.rules.UnlockPolicy;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.effect.CardScriptRegistry;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * Table « lieu → thèmes et cartes » des duellistes errants ({@code data/<ns>/ygocraft/biomes/*.json}, format dans
 * {@code docs/FORMATS.md}). Toutes les règles de tous les datapacks s'additionnent ; parmi celles qui conviennent au
 * lieu, les plus prioritaires sont tirées au sort.
 */
public final class BiomeRules {
    private BiomeRules() {}

    /** Lieu d'un duel. {@code biomeTags} sans « # » ; identifiants complets (« minecraft:ocean »). */
    public record Place(String biome, Set<String> biomeTags, String dimension, boolean night) {}

    /**
     * @param biomes    identifiants ou « #tags » (un seul suffit) ; vide = tout biome
     * @param dimension null = toute dimension ; @param night null = jour et nuit
     * @param themes    « attribute:X », « race:X » ou « archetype:Nom »
     * @param cards     cartes précises ajoutées à celles qu'on peut gagner
     */
    public record Rule(String id, int priority, List<String> biomes, String dimension, Boolean night,
                       List<String> themes, List<Long> cards) {
        public boolean matches(Place p) {
            return (dimension == null || dimension.equals(p.dimension()))
                    && (night == null || night == p.night())
                    && (biomes.isEmpty() || biomes.stream().anyMatch(b -> b.startsWith("#")
                            ? p.biomeTags().contains(b.substring(1)) : b.equals(p.biome())));
        }
    }

    /** La règle et le thème retenus pour un duel. */
    public record Pick(Rule rule, String theme) {}

    public static List<Rule> parse(Reader json) {
        List<Rule> out = new ArrayList<>();
        for (JsonElement e : JsonParser.parseReader(json).getAsJsonObject().getAsJsonArray("rules")) {
            JsonObject o = e.getAsJsonObject();
            List<String> themes = strings(o, "themes");
            if (themes.isEmpty() || themes.stream().anyMatch(t -> !t.matches("(attribute|race|archetype):.+")))
                throw new IllegalArgumentException("thèmes invalides : " + themes);
            out.add(new Rule(o.get("id").getAsString(), o.has("priority") ? o.get("priority").getAsInt() : 0,
                    strings(o, "biomes"), o.has("dimension") ? o.get("dimension").getAsString() : null,
                    o.has("night") ? o.get("night").getAsBoolean() : null, themes,
                    strings(o, "cards").stream().map(Long::parseLong).toList()));
        }
        return out;
    }

    private static List<String> strings(JsonObject o, String key) {
        List<String> out = new ArrayList<>();
        if (o.has(key)) o.getAsJsonArray(key).forEach(x -> out.add(x.getAsString()));
        return List.copyOf(out);
    }

    /** @return null si aucune règle ne convient */
    public static Pick pick(List<Rule> rules, Place place, RandomGenerator rng) {
        List<Rule> ok = rules.stream().filter(r -> r.matches(place)).toList();
        if (ok.isEmpty()) return null;
        int best = ok.stream().mapToInt(Rule::priority).max().getAsInt();
        List<Rule> top = ok.stream().filter(r -> r.priority() == best).toList();
        Rule r = top.get(rng.nextInt(top.size()));
        return new Pick(r, r.themes().get(rng.nextInt(r.themes().size())));
    }

    /**
     * Carte gagnée : un monstre du thème en commune ou rare, ou une carte citée par la règle (toute rareté) ; toujours
     * jouable, débloquée à la date du serveur et non interdite. @return null s'il n'y en a aucune
     */
    public static Long reward(Pick pick, CardCatalog catalog, CardScriptRegistry scripts, UnlockPolicy unlock,
                              Banlist banlist, RandomGenerator rng) {
        List<Long> pool = new ArrayList<>();
        for (CardData c : catalog.all()) {
            boolean listed = pick.rule().cards().contains(c.id());
            if (!listed && !BotDecks.matches(c, pick.theme())) continue;
            if (!c.isNormalMonster() && c.needsScript() && !scripts.has(c.id())) continue;
            if (banlist.maxCopies(c.id(), 3) == 0 || !unlock.isCardUnlocked(c.id(), catalog)) continue;
            if (listed || catalog.printings(c.id()).stream().anyMatch(p -> modest(p, catalog, unlock))) pool.add(c.id());
        }
        return pool.isEmpty() ? null : pool.get(rng.nextInt(pool.size()));
    }

    private static boolean modest(CardPrinting p, CardCatalog catalog, UnlockPolicy unlock) {
        return (p.rarity().equals("common") || p.rarity().equals("rare"))
                && catalog.set(p.setCode()).map(unlock::isSetUnlocked).orElse(false);
    }
}
