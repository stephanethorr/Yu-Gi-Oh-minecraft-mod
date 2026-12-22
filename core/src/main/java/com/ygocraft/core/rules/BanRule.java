package com.ygocraft.core.rules;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.CardKind;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * Une règle de {@code banlist.ban_rules} : interdit les cartes qui remplissent TOUS ses critères
 * (« race: dragon » + « atk_min: 2000 » = les Dragons de 2000 ATK ou plus). Une liste de valeurs = l'une d'elles.
 */
public record BanRule(List<Predicate<CardData>> criteria) {

    public BanRule { criteria = List.copyOf(criteria); }

    public boolean matches(CardData card) { return criteria.stream().allMatch(c -> c.test(card)); }

    /**
     * Règle lue d'un objet JSON (clés commençant par « _ » ignorées). Critère ou valeur inconnus, ou règle vide :
     * avertissement et {@code null} — une faute de frappe ne doit jamais interdire plus de cartes que prévu.
     */
    public static BanRule parse(JsonObject o, List<String> warnings) {
        List<Predicate<CardData>> criteria = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            String key = e.getKey();
            if (key.startsWith("_")) continue;
            try {
                criteria.add(criterion(key, e.getValue()));
            } catch (RuntimeException bad) {
                warnings.add("banlist.ban_rules : « " + key + " »: " + e.getValue() + " non compris, règle ignorée : " + o);
                return null;
            }
        }
        if (criteria.isEmpty()) {
            warnings.add("banlist.ban_rules : règle sans critère ignorée : " + o);
            return null;
        }
        return new BanRule(criteria);
    }

    private static Predicate<CardData> criterion(String key, JsonElement v) {
        return switch (key) {
            case "kind" -> oneOf(v, s -> CardKind.valueOf(upper(s)), (c, set) -> set.contains(c.kind()));
            case "frame" -> oneOf(v, s -> MonsterFrame.valueOf(upper(s)), (c, set) -> c.isMonster()
                    && (set.contains(c.monster().frame()) || set.contains(MonsterFrame.PENDULUM) && c.monster().isPendulum()));
            case "ability" -> oneOf(v, s -> MonsterAbility.valueOf(upper(s)),
                    (c, set) -> c.isMonster() && set.stream().anyMatch(c.monster()::has));
            case "attribute" -> oneOf(v, s -> Attribute.valueOf(upper(s)), (c, set) -> c.isMonster() && set.contains(c.monster().attribute()));
            case "race" -> oneOf(v, MonsterRace::parse, (c, set) -> c.isMonster() && set.contains(c.monster().race()));
            case "spell_type" -> oneOf(v, s -> SpellType.valueOf(upper(s)), (c, set) -> c.isSpell() && set.contains(c.spellType()));
            case "trap_type" -> oneOf(v, s -> TrapType.valueOf(upper(s)), (c, set) -> c.isTrap() && set.contains(c.trapType()));
            case "name_contains" -> oneOf(v, s -> s.toLowerCase(Locale.ROOT),
                    (c, set) -> set.stream().anyMatch(c.name().toLowerCase(Locale.ROOT)::contains));
            case "ids" -> oneOf(v, Long::parseLong, (c, set) -> set.contains(c.id()));
            // ATK / DEF « ? » (-1) ne correspondent à aucune borne ; un Xyz / Lien n'a pas de Niveau, un Lien pas de DEF
            case "atk_min" -> stat(v, m -> m.atk(), true);
            case "atk_max" -> stat(v, m -> m.atk(), false);
            case "def_min" -> stat(v, m -> m.isLink() ? -1 : m.def(), true);
            case "def_max" -> stat(v, m -> m.isLink() ? -1 : m.def(), false);
            case "level_min" -> stat(v, m -> m.hasLevel() ? m.level() : -1, true);
            case "level_max" -> stat(v, m -> m.hasLevel() ? m.level() : -1, false);
            case "rank_min" -> stat(v, m -> m.isXyz() ? m.rank() : -1, true);
            case "rank_max" -> stat(v, m -> m.isXyz() ? m.rank() : -1, false);
            case "link_min" -> stat(v, m -> m.isLink() ? m.linkRating() : -1, true);
            case "link_max" -> stat(v, m -> m.isLink() ? m.linkRating() : -1, false);
            default -> throw new IllegalArgumentException(key);
        };
    }

    private static String upper(String s) { return s.toUpperCase(Locale.ROOT); }

    private static <T> Predicate<CardData> oneOf(JsonElement v, Function<String, T> read,
                                                 java.util.function.BiPredicate<CardData, Set<T>> test) {
        Set<T> set = new HashSet<>();
        if (v.isJsonArray()) v.getAsJsonArray().forEach(x -> set.add(read.apply(x.getAsString())));
        else set.add(read.apply(v.getAsString()));
        if (set.isEmpty() || set.contains(null)) throw new IllegalArgumentException("empty");
        return c -> test.test(c, set);
    }

    private static Predicate<CardData> stat(JsonElement v, ToIntFunction<MonsterData> read, boolean min) {
        int bound = v.getAsBigDecimal().intValueExact();
        return c -> {
            if (!c.isMonster()) return false;
            int value = read.applyAsInt(c.monster());
            return value >= 0 && (min ? value >= bound : value <= bound);
        };
    }
}
