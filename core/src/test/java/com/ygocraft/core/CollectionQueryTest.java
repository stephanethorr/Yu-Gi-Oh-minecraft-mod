package com.ygocraft.core;

import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.core.profile.CollectionQuery;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolCodec;
import org.junit.jupiter.api.Test;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.CardKind;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CollectionQueryTest {

    /** Tri par date de sortie, et « desc » : le nom d'abord, puis les cartes dont seul le texte contient le mot. */
    @Test
    void sortsByReleaseDateAndSearchesTheText() {
        InMemoryCardCatalog all = RealDuel.catalog();
        Map<Long, Integer> owned = new HashMap<>();
        for (String set : List.of("LOB", "MRD")) all.printingsInSet(set).forEach(p -> owned.put(p.cardId(), 1));

        for (boolean newestFirst : new boolean[]{false, true}) {
            var dates = cards(owned, all, CollectionQuery.Filter.ALL.withSort(CollectionQuery.SortKey.DATE, newestFirst)).stream()
                    .map(c -> all.printings(c.art()).stream().map(p -> all.set(p.setCode()).orElseThrow().releaseDate())
                            .min(java.util.Comparator.naturalOrder()).orElseThrow()).toList();
            var sorted = new java.util.ArrayList<>(dates);
            sorted.sort(newestFirst ? java.util.Comparator.reverseOrder() : java.util.Comparator.naturalOrder());
            assertEquals(sorted, dates);
            assertTrue(dates.stream().distinct().count() > 1);
        }

        CollectionQuery.Filter name = CollectionQuery.Filter.ALL.withSearch("dragon");
        CollectionQuery.Filter text = name.withMore(CollectionQuery.More.NONE.withInText(true));
        int byName = CollectionQuery.query(owned, all, name, 0).matching();
        var found = cards(owned, all, text);
        assertTrue(found.size() > byName, "le texte ajoute des cartes");
        for (int i = 0; i < found.size(); i++)
            assertEquals(i < byName, text.nameMatches(found.get(i), all), "les noms d'abord : " + found.get(i).name());
    }

    @Test
    void filtersSortsAndPaginatesTheRealSet() throws Exception {
        InMemoryCardCatalog lob = LobDataAndBotTest.loadLob();
        Map<Long, Integer> all = new HashMap<>();
        lob.printingsInSet("LOB").forEach(p -> all.put(p.cardId(), 2));

        CollectionQuery.Page first = CollectionQuery.query(all, lob, CollectionQuery.Filter.ALL, 0);
        assertEquals(126, first.matching());
        assertEquals(4, first.pageCount(), "126 cartes / 40 par page");
        assertEquals(40, first.entries().size());
        assertEquals(252, first.totalCards());
        assertTrue(lob.get(first.entries().getFirst().cardId()).isMonster(), "les monstres d'abord");

        CollectionQuery.Page last = CollectionQuery.query(all, lob, CollectionQuery.Filter.ALL, 99);
        assertEquals(3, last.page(), "page hors limites ramenée à la dernière");
        assertEquals(6, last.entries().size());

        CollectionQuery.Page dragons = CollectionQuery.query(all, lob, CollectionQuery.Filter.of("dragon", "monster"), 0);
        assertTrue(dragons.matching() >= 3);
        assertTrue(dragons.entries().stream().allMatch(e -> lob.get(e.cardId()).name().toLowerCase().contains("dragon")));

        CollectionQuery.Page traps = CollectionQuery.query(all, lob, CollectionQuery.Filter.of("", "trap"), 0);
        assertEquals(3, traps.matching(), "LOB contient 3 Pièges");
    }


    @Test
    void advancedCriteriaAtkDefFrameAbilitySetRarityAndDuplicates() throws Exception {
        InMemoryCardCatalog lob = LobDataAndBotTest.loadLob();
        Map<Long, Integer> all = new HashMap<>();
        lob.printingsInSet("LOB").forEach(p -> all.put(p.cardId(), 1));
        all.put(89631139L, 3);                                        // Blue-Eyes White Dragon ×3
        CollectionQuery.Filter none = CollectionQuery.Filter.ALL;
        CollectionQuery.More m = CollectionQuery.More.NONE;

        List<CardData> strong = cards(all, lob, none.withMore(m.withAtk(2500, -1)));
        assertFalse(strong.isEmpty());
        assertTrue(strong.stream().allMatch(c -> c.isMonster() && c.monster().atk() >= 2500), "ATK min exclut aussi Magies/Pièges");
        List<CardData> band = cards(all, lob, none.withMore(m.withAtk(1000, 1500).withDef(-1, 1000)));
        assertTrue(band.stream().allMatch(c -> c.monster().atk() >= 1000 && c.monster().atk() <= 1500 && c.monster().def() <= 1000));
        assertTrue(cards(all, lob, none.withMore(m.withAtk(5000, 4000))).isEmpty(), "bornes incohérentes : rien");

        int normal = count(all, lob, none.withMore(m.withFrames(Set.of(MonsterFrame.NORMAL))));
        int effect = count(all, lob, none.withMore(m.withFrames(Set.of(MonsterFrame.EFFECT))));
        int fusion = count(all, lob, none.withMore(m.withFrames(Set.of(MonsterFrame.FUSION))));
        assertTrue(normal > 0 && effect > 0 && fusion > 0);
        assertEquals(normal + effect, count(all, lob, none.withMore(m.withFrames(Set.of(MonsterFrame.NORMAL, MonsterFrame.EFFECT)))));
        assertEquals(0, count(all, lob, none.withMore(m.withFrames(Set.of(MonsterFrame.SYNCHRO)))), "proposé même sans carte");
        assertEquals(0, count(all, lob, none.withMore(m.withLinkRatings(Set.of(2)))));
        assertEquals(0, count(all, lob, none.withMore(m.withScales(Set.of(4)))));
        assertTrue(count(all, lob, none.withMore(m.withAbilities(Set.of(MonsterAbility.FLIP)))) >= 0);

        assertEquals(126, count(all, lob, none.withMore(m.withSets(Set.of("LOB")))));
        assertEquals(0, count(all, lob, none.withMore(m.withSets(Set.of("MRD")))));
        int ultra = count(all, lob, none.withMore(m.withRarities(Set.of("ultra_rare"))));
        assertTrue(ultra > 0 && ultra < 126);
        assertEquals(List.of(89631139L), cards(all, lob, none.withMore(m.withMinCopies(3))).stream().map(CardData::id).toList());

        CollectionQuery.Page p = CollectionQuery.query(all, lob, none, 0);
        assertEquals(Set.of("LOB"), p.availableSets());
        assertTrue(p.availableRarities().contains("ultra_rare"));

        // le filtre complet survit au protocole
        CollectionQuery.Filter full = none.withSearch("x").withMore(new CollectionQuery.More(100, 2000, 0, 3000,
                Set.of(MonsterFrame.EFFECT, MonsterFrame.LINK), Set.of(MonsterAbility.TUNER), Set.of(1, 8), Set.of(0, 13),
                Set.of("LOB"), Set.of("rare"), 2, true));
        var req = new Message.CollectionRequest(1, full);
        assertEquals(req, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(req)));
        assertEquals(1, none.withMore(m.withAtk(100, -1)).activeCriteria());
    }
    @Test
    void criteriaCombineWithOrInsideAndAndAcross() throws Exception {
        InMemoryCardCatalog lob = LobDataAndBotTest.loadLob();
        Map<Long, Integer> all = new HashMap<>();
        lob.printingsInSet("LOB").forEach(p -> all.put(p.cardId(), 1));
        CollectionQuery.Filter none = CollectionQuery.Filter.ALL;

        // OU à l'intérieur d'un critère : Niv. 3 ou 4 = Niv. 3 + Niv. 4
        int l3 = count(all, lob, none.withLevels(Set.of(3)));
        int l4 = count(all, lob, none.withLevels(Set.of(4)));
        assertTrue(l3 > 0 && l4 > 0);
        assertEquals(l3 + l4, count(all, lob, none.withLevels(Set.of(3, 4))));

        // ET entre critères : TÉNÈBRES et Dragon
        CollectionQuery.Filter darkDragons = none.withAttributes(Set.of(Attribute.DARK)).withRaces(Set.of(MonsterRace.DRAGON));
        List<CardData> dd = cards(all, lob, darkDragons);
        assertFalse(dd.isEmpty());
        assertTrue(dd.stream().allMatch(c -> c.monster().attribute() == Attribute.DARK && c.monster().race() == MonsterRace.DRAGON));
        assertTrue(count(all, lob, darkDragons) < count(all, lob, none.withRaces(Set.of(MonsterRace.DRAGON))));
        // + recherche par nom en plus
        assertTrue(cards(all, lob, darkDragons.withSearch("red-eyes")).stream().allMatch(c -> c.name().toLowerCase().contains("red-eyes")));

        // un critère de monstre exclut les Magies/Pièges ; un sous-type de Magie/Piège exclut les monstres
        assertTrue(cards(all, lob, none.withAttributes(Set.of(Attribute.LIGHT))).stream().allMatch(CardData::isMonster));
        List<CardData> equipOrCounter = cards(all, lob, none.withSpellTypes(Set.of(SpellType.EQUIP)).withTrapTypes(Set.of(TrapType.NORMAL)));
        assertFalse(equipOrCounter.isEmpty());
        assertTrue(equipOrCounter.stream().allMatch(c -> c.isSpell() ? c.spellType() == SpellType.EQUIP : c.isTrap() && c.trapType() == TrapType.NORMAL));
        assertEquals(count(all, lob, none.withSpellTypes(Set.of(SpellType.EQUIP))) + count(all, lob, none.withTrapTypes(Set.of(TrapType.NORMAL))),
                equipOrCounter.size());
        // critères contradictoires : Pièges ET attribut → rien
        assertEquals(0, count(all, lob, none.withKinds(Set.of(CardKind.TRAP)).withAttributes(Set.of(Attribute.DARK))));
        // plusieurs types de carte
        assertEquals(count(all, lob, CollectionQuery.Filter.of("", "spell")) + count(all, lob, CollectionQuery.Filter.of("", "trap")),
                count(all, lob, none.withKinds(Set.of(CardKind.SPELL, CardKind.TRAP))));
        assertEquals(3, none.withKinds(Set.of(CardKind.SPELL)).withLevels(Set.of(1)).withSpellTypes(Set.of(SpellType.EQUIP)).activeCriteria());

        // facettes disponibles : calculées sur toute la collection, pas sur le résultat filtré
        CollectionQuery.Page p = CollectionQuery.query(all, lob, darkDragons, 0);
        assertTrue(p.availableAttributes().containsAll(Set.of(Attribute.DARK, Attribute.LIGHT, Attribute.EARTH)));
        assertTrue(p.availableRaces().contains(MonsterRace.WARRIOR));
        assertFalse(p.availableRaces().contains(MonsterRace.CYBERSE), "aucun Cyberse dans le LOB");
        assertTrue(p.availableLevels().contains(8));
    }

    @Test
    void sortsByEveryKeyInBothDirections() throws Exception {
        InMemoryCardCatalog lob = LobDataAndBotTest.loadLob();
        Map<Long, Integer> all = new HashMap<>();
        int[] i = {0};
        lob.printingsInSet("LOB").forEach(p -> all.put(p.cardId(), 1 + (i[0]++ % 3)));
        CollectionQuery.Filter none = CollectionQuery.Filter.ALL;

        for (boolean desc : new boolean[]{false, true}) {
            for (CollectionQuery.SortKey key : List.of(CollectionQuery.SortKey.ATK, CollectionQuery.SortKey.DEF, CollectionQuery.SortKey.LEVEL)) {
                List<CardData> sorted = cards(all, lob, none.withSort(key, desc));
                assertEquals(126, sorted.size());
                int firstNonMonster = (int) sorted.stream().takeWhile(CardData::isMonster).count();
                assertTrue(sorted.subList(firstNonMonster, sorted.size()).stream().noneMatch(CardData::isMonster),
                        key + " : Magies/Pièges toujours à la fin");
                for (int k = 1; k < firstNonMonster; k++) {
                    int a = stat(sorted.get(k - 1), key), b = stat(sorted.get(k), key);
                    assertTrue(desc ? a >= b : a <= b, key + (desc ? " décroissant" : " croissant") + " : " + a + " puis " + b);
                }
            }
            List<CardData> byCount = cards(all, lob, none.withSort(CollectionQuery.SortKey.COUNT, desc));
            for (int k = 1; k < byCount.size(); k++) {
                int a = all.get(byCount.get(k - 1).id()), b = all.get(byCount.get(k).id());
                assertTrue(desc ? a >= b : a <= b);
            }
            List<CardData> byName = cards(all, lob, none.withSort(CollectionQuery.SortKey.NAME, desc));
            for (int k = 1; k < byName.size(); k++) {
                int c = String.CASE_INSENSITIVE_ORDER.compare(byName.get(k - 1).name(), byName.get(k).name());
                assertTrue(desc ? c >= 0 : c <= 0);
            }
            List<CardData> byType = cards(all, lob, none.withSort(CollectionQuery.SortKey.TYPE, desc));
            assertEquals(desc, byType.getFirst().isTrap(), "type décroissant : Pièges d'abord");
        }
        // le plus fort ATK du LOB en tête du tri décroissant
        CardData strongest = cards(all, lob, none.withSort(CollectionQuery.SortKey.ATK, true)).getFirst();
        assertEquals(3000, strongest.monster().atk());
    }

    @Test
    void fullFilterSurvivesTheCodecAndUnknownBitsAreIgnored() {
        CollectionQuery.Filter f = new CollectionQuery.Filter("Dragon", Set.of(CardKind.MONSTER, CardKind.SPELL),
                Set.of(Attribute.DARK, Attribute.WIND), Set.of(1, 7, 12), Set.of(MonsterRace.ZOMBIE, MonsterRace.AQUA),
                Set.of(SpellType.FIELD), Set.of(TrapType.COUNTER), CollectionQuery.SortKey.DEF, true);
        Message.CollectionRequest req = new Message.CollectionRequest(3, f);
        assertEquals(req, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(req)));

        assertEquals(Set.of(CardKind.TRAP), ProtocolCodec.enumSet((1L << 2) | (1L << 40), CardKind.class));
        assertEquals(Set.of(0, 13), ProtocolCodec.levels((1L) | (1L << 13) | (1L << 20)));
        assertEquals(CollectionQuery.MAX_SEARCH, new CollectionQuery.Filter("x".repeat(500), null, null, null, null, null, null, null, false)
                .search().length(), "recherche bornée");
    }

    private static List<CardData> cards(Map<Long, Integer> all, InMemoryCardCatalog lob, CollectionQuery.Filter f) {
        List<CardData> out = new ArrayList<>();
        CollectionQuery.Page p = CollectionQuery.query(all, lob, f, 0);
        for (int page = 0; page < p.pageCount(); page++)
            CollectionQuery.query(all, lob, f, page).entries().forEach(e -> out.add(lob.get(e.cardId())));
        return out;
    }

    private static int count(Map<Long, Integer> all, InMemoryCardCatalog lob, CollectionQuery.Filter f) {
        return CollectionQuery.query(all, lob, f, 0).matching();
    }

    private static int stat(CardData c, CollectionQuery.SortKey key) {
        return switch (key) {
            case ATK -> c.monster().atk();
            case DEF -> c.monster().def();
            default -> c.monster().level();
        };
    }

    @Test
    void collectionMessagesSurviveTheCodec() {
        Message.CollectionPage page = new Message.CollectionPage(true, 1, 4, 126, 252, 126, 500,
                CollectionQuery.Filter.of("dra", "monster").withSort(CollectionQuery.SortKey.ATK, true),
                Set.of(Attribute.DARK, Attribute.LIGHT), Set.of(MonsterRace.DRAGON), Set.of(4, 8),
                List.of(new Message.CollectionEntry(89631139L, 3)));
        assertEquals(page, ProtocolCodec.decode(ProtocolCodec.encode(page)));
        Message.CollectionRequest req = new Message.CollectionRequest(2, CollectionQuery.Filter.of("blue", "all"));
        assertEquals(req, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(req)));
    }

    /** Le Classeur demande autant de cartes que sa grille en montre : borné par le serveur, transmis par le réseau. */
    @Test
    void theScreenChoosesThePageSizeWithinBounds() {
        var req = new com.ygocraft.core.protocol.Message.CollectionRequest(1, com.ygocraft.core.profile.CollectionQuery.Filter.ALL, 77);
        assertEquals(req, com.ygocraft.core.protocol.ProtocolCodec.decode(com.ygocraft.core.protocol.ProtocolCodec.encode(req)));
        var catalog = RealDuel.catalog();
        var owned = new java.util.HashMap<Long, Integer>();
        catalog.all().stream().limit(200).forEach(c -> owned.put(c.id(), 1));
        var all = com.ygocraft.core.profile.CollectionQuery.Filter.ALL;
        for (int[] c : new int[][]{{77, 77}, {1, 40}, {100_000, 120}}) {
            var page = com.ygocraft.core.profile.CollectionQuery.query(owned, catalog, all, 0, c[0]);
            assertEquals(c[1], page.entries().size());
            assertEquals((page.matching() + c[1] - 1) / c[1], page.pageCount());
        }
    }
}
