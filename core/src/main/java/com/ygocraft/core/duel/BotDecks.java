package com.ygocraft.core.duel;

import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.core.catalog.CardSetInfo;
import com.ygocraft.core.rules.Banlist;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.summon.SummonRules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

/**
 * Decks des duellistes bots, de qualité croissante avec le niveau (étape 23c) — seulement des cartes jouables (Monstres
 * Normaux ou cartes scriptées) des extensions autorisées, 40 cartes, 3 exemplaires au plus :
 * <ul>
 *   <li>{@link BotDifficulty#BEGINNER} : aléatoire FAIBLE (monstres de 1500 ATK ou moins, quelques Magies/Pièges) ;</li>
 *   <li>{@link BotDifficulty#CONFIRMED} : aléatoire ({@link TestDecks}) ;</li>
 *   <li>{@link BotDifficulty#EXPERT} : deck à THÈME (un Attribut ou un Type de monstre), les meilleurs monstres du
 *       thème, quelques monstres à Sacrifice, Magies/Pièges ;</li>
 *   <li>{@link BotDifficulty#MASTER} : deck à thème construit, 3 exemplaires des meilleurs monstres et les cartes
 *       incontournables disponibles (1 exemplaire chacune) ;</li>
 *   <li>{@link BotDifficulty#LEGEND} : sans thème, les plus forts monstres et les meilleures destructions et pioches
 *       disponibles, dans les limites de la banlist.</li>
 * </ul>
 */
public final class BotDecks {
    private BotDecks() {}

    /** Incontournables de l'époque (s'ils sont disponibles sur le serveur) : Raigeki, Dark Hole, Monster Reborn… */
    static final List<Long> STAPLES = List.of(12580477L, 53129443L, 83764718L, 55144522L, 44095762L, 4206964L,
            66788016L, 4031928L, 72302403L, 19613556L, 70368879L);

    /** Thème d'un deck : un archétype, un Attribut ou un Type de monstre (« archetype:Harpie », « race:DRAGON »). */
    public record Built(DuelDeck deck, String theme) {}

    public static Built build(CardCatalog catalog, CardScriptRegistry scripts, RandomGenerator rng,
                              Predicate<CardSetInfo> setFilter, BotDifficulty level) {
        return build(catalog, scripts, rng, setFilter, level, Banlist.NONE);
    }

    /** @param banlist banlist du serveur : interdites absentes, limitées en 1 exemplaire, semi-limitées en 2 */
    public static Built build(CardCatalog catalog, CardScriptRegistry scripts, RandomGenerator rng,
                              Predicate<CardSetInfo> setFilter, BotDifficulty level, Banlist banlist) {
        List<CardData> all = pool(catalog, scripts, setFilter);
        Map<String, Integer> limits = catalog.nameLimits(banlist);
        List<CardData> legal = all.stream().filter(c -> limits.getOrDefault(CardCatalog.limitName(c), 3) > 0).toList();
        List<CardData> pool = legal.size() >= 14 ? legal : all;
        // shortcut: banlist qui ne laisse presque rien = ignorée, plutôt que de planter
        Map<String, Integer> applied = pool == legal ? limits : Map.of();
        return switch (level) {
            case BEGINNER -> new Built(weak(pool, rng, applied), null);
            case CONFIRMED -> new Built(TestDecks.random(catalog, scripts, rng, setFilter, banlist), null);
            case EXPERT -> themed(pool, rng, false, applied, null);
            case MASTER -> {
                Built a = archetype(pool, rng, applied);
                yield a != null ? a : themed(pool, rng, true, applied, null);  // aucun archétype débloqué : thème construit
            }
            case LEGEND -> new Built(strongest(pool, rng, applied), null);
        };
    }

    /**
     * Deck dont les monstres suivent le thème imposé (« attribute:WATER », « race:FISH », « archetype:Harpie »), à tous
     * les niveaux ; thème trop pauvre dans les extensions débloquées (moins de 7 petits monstres) → deck ordinaire.
     */
    public static Built build(CardCatalog catalog, CardScriptRegistry scripts, RandomGenerator rng,
                              Predicate<CardSetInfo> setFilter, BotDifficulty level, Banlist banlist, String theme) {
        Map<String, Integer> limits = catalog.nameLimits(banlist);
        List<CardData> mine = pool(catalog, scripts, setFilter).stream()
                .filter(c -> limits.getOrDefault(CardCatalog.limitName(c), 3) > 0)
                .filter(c -> !c.isMonster() || mainMonster(c) && matches(c, theme)).toList();
        if (lowLevel(mine.stream().filter(CardData::isMonster).toList()) < 7)
            return build(catalog, scripts, rng, setFilter, level, banlist);
        if (level == BotDifficulty.BEGINNER) return new Built(weak(mine, rng, limits), theme);
        return themed(mine, rng, level.atLeast(BotDifficulty.MASTER), limits, theme);
    }

    /** Magies / Pièges les plus forts que les bots savent jouer, du meilleur au moins bon (s'ils sont disponibles). */
    static final List<Long> POWER = List.of(12580477L, 83764718L, 55144522L, 79571449L, 18144506L, 19613556L, 45986603L,
            4031928L, 53129443L, 44095762L, 53582587L, 5318639L, 29401950L, 84749824L, 97169186L, 56120475L, 70342110L,
            66788016L, 69162969L, 83555666L, 4206964L, 94192409L, 87910978L, 70828912L, 97077563L, 44763025L, 41420027L,
            62279055L, 60082869L, 72302403L);

    /** Monarques : 1 Sacrifice, et leur Invocation détruit ou bannit. */
    private static final List<Long> MONARCHS = List.of(9748752L, 73125233L, 51945556L, 4929256L, 26205777L);

    private static final List<String> DRAWBACKS = List.of("cannot attack", "cannot be normal summoned", "destroy this card",
            "you must", "pay ", "you take", "change this card to defense", "changed to defense", "cannot declare",
            "your opponent draws", "end phase", "tribute this card", "you cannot", "cannot inflict");

    /** ATK, moins un malus pour un texte qui bride le monstre. */
    private static int power(CardData c) {
        String t = c.isNormalMonster() || c.text() == null ? "" : c.text().toLowerCase(java.util.Locale.ROOT);
        return c.monster().atk() - (DRAWBACKS.stream().anyMatch(t::contains) ? 900 : 0);
    }

    /** shortcut: pas d'Extra Deck (Synchro / Xyz demandent des matériels choisis) ; à ajouter si la Légende doit en jouer. */
    private static DuelDeck strongest(List<CardData> pool, RandomGenerator rng, Map<String, Integer> banlist) {
        Map<Long, CardData> byId = new HashMap<>();
        pool.forEach(c -> byId.put(c.id(), c));
        Comparator<CardData> byPower = Comparator.comparingInt(BotDecks::power).reversed();
        List<CardData> low = pool.stream().filter(c -> mainMonster(c) && c.monster().level() <= 4).sorted(byPower).toList();
        Fill f = new Fill(banlist);
        for (long id : MONARCHS) if (byId.containsKey(id) && f.size() < 5) for (int k = 0; k < 2; k++) f.add(byId.get(id), 2);
        if (f.size() < 4) f.best(pool.stream().filter(c -> mainMonster(c) && c.monster().level() >= 5 && c.monster().level() <= 6)
                .sorted(byPower).toList(), 4, 2);
        f.best(low, f.size() + 18, 3);
        for (long id : POWER) if (byId.containsKey(id)) for (int k = 0; k < 2; k++) f.add(byId.get(id), 2);
        f.best(low, 40, 3);
        return f.deck(pool, rng);
    }

    /** Ce monstre relève-t-il du thème ? */
    public static boolean matches(CardData c, String theme) {
        if (!c.isMonster()) return false;
        int i = theme.indexOf(':');
        String kind = theme.substring(0, Math.max(i, 0)), value = theme.substring(i + 1);
        return switch (kind) {
            case "attribute" -> value.equals(String.valueOf(c.monster().attribute()));
            case "race" -> value.equals(String.valueOf(c.monster().race()));
            case "archetype" -> c.name().contains(value);
            default -> false;
        };
    }

    public static List<CardData> pool(CardCatalog catalog, CardScriptRegistry scripts, Predicate<CardSetInfo> setFilter) {
        Map<Long, CardData> out = new LinkedHashMap<>();
        for (CardSetInfo set : catalog.sets()) {
            if (!setFilter.test(set)) continue;
            for (CardPrinting p : catalog.printingsInSet(set.code())) {
                CardData c = catalog.get(p.cardId());
                if (c != null && !c.isExtraDeck() && (c.isNormalMonster() || scripts.has(c.id()))) out.putIfAbsent(c.id(), c);
            }
        }
        if (out.size() < 14) throw new IllegalStateException("Not enough playable cards for a bot deck: " + out.size());
        return List.copyOf(out.values());
    }

    private static boolean mainMonster(CardData c) {
        return c.isMonster() && SummonRules.canBeNormalSummoned(c);
    }

    /** Débutant : surtout des petits monstres, peu de Magies/Pièges. */
    private static DuelDeck weak(List<CardData> pool, RandomGenerator rng, Map<String, Integer> banlist) {
        List<CardData> small = pool.stream().filter(c -> mainMonster(c) && c.monster().level() <= 4 && c.monster().atk() <= 1500).toList();
        List<CardData> other = pool.stream().filter(c -> !c.isMonster()).toList();
        if (small.size() < 12) small = pool.stream().filter(BotDecks::mainMonster).toList();
        Fill f = new Fill(banlist);
        f.random(other, 6, rng);
        f.random(small, 40, rng);
        return f.deck(pool, rng);
    }

    /** Archétypes (mot du nom des cartes) que les Maîtres savent monter ; d'autres s'ajoutent ici. */
    static final List<String> ARCHETYPES = List.of("Amazoness", "Harpie", "Gravekeeper's", "Elemental HERO", "Destiny HERO",
            "Dark World", "Lightsworn", "Ancient Gear", "Six Samurai", "Gladiator Beast", "Volcanic", "Archfiend", "Cyber",
            "Morphtronic", "Cloudian", "Crystal Beast");

    /** Monstres différents de l'archétype qu'il faut avoir débloqués pour le jouer. */
    private static final int MIN_MEMBERS = 7;

    /** Cette carte fait partie de l'archétype (son nom) ou le sert (son texte le cite). */
    static boolean belongs(CardData c, String archetype) {
        return c.name().contains(archetype) || c.text() != null && c.text().contains("\"" + archetype);
    }

    /**
     * Maître : un deck d'archétype au hasard parmi ceux que les extensions débloquées permettent : les monstres du nom
     * (petits en 3 exemplaires, gros en 1), leurs Magies / Pièges, les incontournables, puis de quoi tenir le Terrain.
     * Null s'il n'y en a aucun.
     */
    private static Built archetype(List<CardData> pool, RandomGenerator rng, Map<String, Integer> banlist) {
        List<String> ready = ARCHETYPES.stream().filter(a -> pool.stream()
                .filter(c -> mainMonster(c) && c.name().contains(a)).count() >= MIN_MEMBERS).toList();
        if (ready.isEmpty()) return null;
        String name = ready.get(rng.nextInt(ready.size()));
        Comparator<CardData> byAtk = Comparator.comparingInt((CardData c) -> c.monster().atk()).reversed();
        List<CardData> mine = pool.stream().filter(c -> mainMonster(c) && c.name().contains(name)).sorted(byAtk).toList();
        Fill f = new Fill(banlist);
        f.best(mine.stream().filter(c -> c.monster().level() >= 5).toList(), 4, 1);
        f.best(mine.stream().filter(c -> c.monster().level() <= 4).toList(), 22, 3);
        for (CardData c : pool) if (!c.isMonster() && belongs(c, name)) for (int k = 0; k < 2 && f.size() < 30; k++) f.add(c, 2);
        for (long id : STAPLES) pool.stream().filter(c -> c.id() == id && f.size() < 36).findFirst().ifPresent(c -> f.add(c, 1));
        f.best(pool.stream().filter(c -> mainMonster(c) && c.monster().level() <= 4).sorted(byAtk).toList(), 34, 2);
        f.random(pool.stream().filter(c -> !c.isMonster()).toList(), 40, rng);
        return new Built(f.deck(pool, rng), "archetype:" + name);
    }

    /** Expert / Maître : un thème (Attribut ou Type) assez fourni, ses meilleurs monstres. */
    private static Built themed(List<CardData> pool, RandomGenerator rng, boolean master, Map<String, Integer> banlist, String forced) {
        Map<String, List<CardData>> themes = new LinkedHashMap<>();
        for (CardData c : pool) {
            if (!mainMonster(c) || c.monster().level() > 8) continue;
            themes.computeIfAbsent("attribute:" + c.monster().attribute(), k -> new ArrayList<>()).add(c);
            themes.computeIfAbsent("race:" + c.monster().race(), k -> new ArrayList<>()).add(c);
        }
        List<String> rich = themes.entrySet().stream().filter(e -> lowLevel(e.getValue()) >= 7).map(Map.Entry::getKey).toList();
        if (rich.isEmpty()) rich = List.of(themes.entrySet().stream().max(Comparator.comparingInt(e -> e.getValue().size())).orElseThrow().getKey());
        String theme = forced != null ? forced : rich.get(rng.nextInt(rich.size()));
        Comparator<CardData> byAtk = Comparator.comparingInt((CardData c) -> c.monster().atk()).reversed();
        List<CardData> mine = forced == null ? themes.get(theme)
                : pool.stream().filter(c -> mainMonster(c) && c.monster().level() <= 8).toList();   // pool déjà filtré
        List<CardData> low = mine.stream().filter(c -> c.monster().level() <= 4).sorted(byAtk).toList();
        List<CardData> high = mine.stream().filter(c -> c.monster().level() >= 5).sorted(byAtk).toList();
        List<CardData> spells = pool.stream().filter(c -> !c.isMonster()).toList();
        Fill f = new Fill(banlist);
        if (master) {
            for (long id : STAPLES) pool.stream().filter(c -> c.id() == id).findFirst().ifPresent(c -> f.add(c, 1));
            f.best(high, 4, 2);
            f.best(low, 22 + f.size(), 3);
            f.random(spells, 40, rng);
        } else {
            f.best(high, 3, 1);
            f.best(low, 18, 2);
            f.random(spells, 28, rng);
            f.random(low, 40, rng);
        }
        return new Built(f.deck(pool, rng), theme);
    }

    private static int lowLevel(List<CardData> l) { return (int) l.stream().filter(c -> c.monster().level() <= 4).count(); }

    /** Remplissage d'un deck en respectant 3 exemplaires au plus. */
    private static final class Fill {
        final List<Long> main = new ArrayList<>();
        final Map<String, Integer> copies = new HashMap<>();
        final Map<String, Integer> limits;

        Fill(Map<String, Integer> limits) { this.limits = limits; }

        int size() { return main.size(); }

        boolean add(CardData c, int max) {
            String name = CardCatalog.limitName(c);
            if (main.size() >= 40 || copies.getOrDefault(name, 0) >= Math.min(limits.getOrDefault(name, 3), max)) return false;
            copies.merge(name, 1, Integer::sum);
            main.add(c.id());
            return true;
        }

        /** Les meilleures cartes de la liste ({@code each} exemplaires) jusqu'à {@code upTo} cartes au total. */
        void best(List<CardData> sorted, int upTo, int each) {
            for (CardData c : sorted) for (int k = 0; k < each && main.size() < upTo; k++) add(c, each);
        }

        /** Tirages au hasard dans la liste jusqu'à {@code upTo} cartes au total. */
        void random(List<CardData> list, int upTo, RandomGenerator rng) {
            if (list.isEmpty()) return;
            for (int tries = 0; main.size() < upTo && tries < 2000; tries++) add(list.get(rng.nextInt(list.size())), 3);
        }

        DuelDeck deck(List<CardData> pool, RandomGenerator rng) {
            random(pool, 40, rng);                                       // complète si le thème est trop court
            return new DuelDeck(List.copyOf(main), List.of());
        }
    }

    /** Moyenne d'ATK des monstres d'un deck (mesure de « qualité », pour les tests). */
    public static double averageMonsterAtk(DuelDeck deck, Function<Long, CardData> cards) {
        return deck.main().stream().map(cards).filter(CardData::isMonster).mapToInt(c -> c.monster().atk()).average().orElse(0);
    }
}
