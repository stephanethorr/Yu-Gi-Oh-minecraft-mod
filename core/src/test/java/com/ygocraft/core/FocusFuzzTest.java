package com.ygocraft.core;

import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.SubmitResult;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Duels « joueur imprévisible » : à chaque décision, un choix AU HASARD parmi tout ce qu'un joueur peut faire dans
 * l'interface (effets proposés avec des cibles surlignées au hasard, Invocations, Poses, attaques, passer…), avec des
 * decks remplis de cartes ciblées. Invariants vérifiés à chaque pas :
 * <ul>
 *   <li>un effet PROPOSÉ au joueur (activatable / déclencheur), activé avec des cibles surlignées, est accepté ;</li>
 *   <li>aucune exception du moteur, aucun blocage (le duel avance) ;</li>
 *   <li>les choix demandés sont faisables (assez de candidats) ;</li>
 *   <li>information cachée : la vue d'un joueur ne montre jamais une carte de la main adverse ou face verso adverse ;</li>
 *   <li>aucune carte ne disparaît (hors Jetons).</li>
 * </ul>
 */
class FocusFuzzTest {
    static final int DUELS = Integer.getInteger("ygocraft.fuzz", 150);

    /** Cartes signalées + cartes qui interagissent avec elles. */
    static final String[] FOCUS = {
            "Spirit Elimination", "The Emperor's Holiday", "Fairy Guardian", "Jam Defender", "Blind Destruction",
            "Ekibyo Drakmord", "Bait Doll", "Revival Jam", "Axe of Despair", "Mask of the Accursed", "Mask of Brutality",
            "United We Stand", "Mystical Space Typhoon", "Messenger of Peace", "Magic Jammer", "Pot of Greed", "Jar of Greed",
            "Trap Hole", "Dust Tornado", "Dark Necrofear", "Bazoo the Soul-Eater", "The Rock Spirit", "Skull Lair",
            "Heavy Storm", "Fissure", "Monster Reborn", "Call of the Haunted", "Imperial Order", "Jinzo", "Magic Cylinder",
            "Fairy Box", "Torrential Tribute", "Snatch Steal", "Change of Heart", "Mirror Force"};
    static final String[] FILLER = {"Beaver Warrior", "Mystic Horseman", "Gaia The Fierce Knight", "Gemini Elf", "Kuriboh", "Sangan"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 28) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, List.of());
    }

    @Test
    void randomPlayersNeverBreakTheEngine() {
        run(DUELS, 1, FocusFuzzTest::deck);
    }

    /** Duels en 2 contre 2 (Tag Duel OCG) avec toutes les cartes : mêmes invariants, information cachée comprise. */
    @Test
    void randomTagDuelsNeverBreakTheEngine() {
        run(Integer.getInteger("ygocraft.fuzz.tag", 150), 300_001,
                rng -> com.ygocraft.core.duel.TestDecks.random(RealDuel.catalog(), RealDuel.scripts(), rng), true);
    }

    /** Decks faits des cartes de Legacy of Darkness (Spirits, Pièges, Magies LOD) + quelques cartes de remplissage. */
    @Test
    void randomPlayersWithLodCardsNeverBreakTheEngine() {
        RealDuel.scripts();                                                    // enregistre les scripts LOD
        List<Long> lod = List.copyOf(com.ygocraft.cards.lod.LodScripts.SCRIPTED);
        assertTrue(lod.size() > 80, "cartes LOD : " + lod.size());
        run(Integer.getInteger("ygocraft.fuzz.lod", 150), 200_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 32) ids.add(lod.get(rng.nextInt(lod.size())));
            while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
            return new DuelDeck(ids, List.of());
        });
    }

    /** Decks faits des cartes de Pharaonic Guardian (Gravekeeper's, Necrovalley, FLIP, Pièges PGD) + remplissage. */
    @Test
    void randomPlayersWithPgdCardsNeverBreakTheEngine() {
        RealDuel.scripts();                                                    // enregistre les scripts PGD
        List<Long> pgd = List.copyOf(com.ygocraft.cards.pgd.PgdScripts.SCRIPTED);
        assertTrue(pgd.size() >= 100, "cartes PGD : " + pgd.size());
        run(Integer.getInteger("ygocraft.fuzz.pgd", 150), 400_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 32) ids.add(pgd.get(rng.nextInt(pgd.size())));
            while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
            return new DuelDeck(ids, List.of());
        });
    }

    /** Monstres Union de MFC et leurs partenaires (s'équiper, se libérer, destruction à la place) + Dark Hole, Mystical Space Typhoon, Union Rider, Frontline Base, Formation Union, Combination Attack. */
    static final String[] UNIONS = {"X-Head Cannon", "Y-Dragon Head", "Z-Metal Tank", "Dark Blade", "Kiryu", "Pitch-Dark Dragon",
            "Burning Beast", "Freezing Beast", "Decayed Commander", "Zombie Tiger", "Giant Orc", "Second Goblin", "Vampiric Orchis",
            "Des Dendle", "Aitsu", "Koitsu", "Dark Hole", "Mystical Space Typhoon", "Union Rider", "Frontline Base",
            "Formation Union", "Combination Attack"};

    @Test
    void randomPlayersWithUnionMonstersNeverBreakTheEngine() {
        run(Integer.getInteger("ygocraft.fuzz.union", 100), 500_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 34) ids.add(RealDuel.card(UNIONS[rng.nextInt(UNIONS.length)]).id());
            while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
            return new DuelDeck(ids, List.of());
        });
    }

    /** Cartes à compteurs de Magie de MFC (24f-5) + des Magies pour les charger. */
    static final String[] SPELL_COUNTERS = {"Skilled White Magician", "Skilled Dark Magician", "Apprentice Magician",
            "Breaker the Magical Warrior", "Royal Magical Library", "Magical Marionette", "Magical Plant Mandragola", "Armor Exe",
            "Mega Ton Magical Cannon", "Pitch-Black Power Stone", "Anti-Spell", "Exhausting Spell", "Miracle Restoring",
            "Dark Magician", "Buster Blader", "Hinotama", "Pot of Greed", "Dark Hole", "Mystical Space Typhoon"};

    @Test
    void randomPlayersWithSpellCountersNeverBreakTheEngine() {
        run(Integer.getInteger("ygocraft.fuzz.spellcounter", 100), 600_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 34) ids.add(RealDuel.card(SPELL_COUNTERS[rng.nextInt(SPELL_COUNTERS.length)]).id());
            while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
            return new DuelDeck(ids, List.of());
        });
    }

    /** Monstres du lot E de MFC (24f-6 / 24f-6-bis) + Dark Hole, Raigeki Break, des Fusions pour Magical Scientist. */
    static final String[] MFC_BATCH_E = {"Dark Magician Girl", "Decayed Commander", "Zombie Tiger", "Giant Orc", "D.D. Crazy Beast",
            "Spell Canceller", "Old Vindictive Magician", "Des Koala", "Dark Cat with White Tail", "Amazoness Paladin",
            "Amazoness Tiger", "Amazoness Blowpiper", "Ultimate Obedient Fiend", "Tribe-Infecting Virus", "Magical Merchant",
            "Dimension Jar", "Great Phantom Thief", "Pixie Knight", "Dark Scorpion - Cliff the Trap Remover", "Neko Mane King",
            "Chaos Command Magician", "Cat's Ear Tribe", "Magical Scientist", "Helping Robo for Combat", "Amazoness Fighter",
            "Amazoness Swords Woman", "Roulette Barrel", "Dark Hole", "Raigeki Break"};

    @Test
    void randomPlayersWithMfcBatchEMonstersNeverBreakTheEngine() {
        run(Integer.getInteger("ygocraft.fuzz.mfce", 100), 700_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 34) ids.add(RealDuel.card(MFC_BATCH_E[rng.nextInt(MFC_BATCH_E.length)]).id());
            while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
            return new DuelDeck(ids, List.of(RealDuel.card("Flame Swordsman").id(), RealDuel.card("Gaia the Dragon Champion").id()));
        });
    }

    /** Decks faits uniquement de cartes de Dark Crisis (24g-6), Extra Deck compris. */
    @Test
    void randomPlayersWithDcrCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();                                       // enregistre les scripts (remplit SCRIPTED)
        var all = List.copyOf(com.ygocraft.cards.dcr.DcrScripts.SCRIPTED);
        run(Integer.getInteger("ygocraft.fuzz.dcr", 150), 800_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, List.of(RealDuel.card("Flame Swordsman").id(), RealDuel.card("Gaia the Dragon Champion").id()));
        });
    }

    /** Decks faits uniquement de cartes de Invasion of Chaos (24h-6), Extra Deck compris. */
    @Test
    void randomPlayersWithIocCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();                                       // enregistre les scripts (remplit SCRIPTED)
        var all = List.copyOf(com.ygocraft.cards.ioc.IocScripts.SCRIPTED);
        run(Integer.getInteger("ygocraft.fuzz.ioc", 150), 900_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, List.of(RealDuel.card("Flame Swordsman").id(), RealDuel.card("Gaia the Dragon Champion").id()));
        });
    }

    /** Decks faits uniquement de cartes d'Ancient Sanctuary (24i), Extra Deck compris. */
    @Test
    void randomPlayersWithAstCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();                                       // enregistre les scripts (remplit SCRIPTED)
        var all = List.copyOf(com.ygocraft.cards.ast.AstScripts.SCRIPTED);
        run(Integer.getInteger("ygocraft.fuzz.ast", 150), 950_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, List.of(RealDuel.card("Flame Swordsman").id(), RealDuel.card("Gaia the Dragon Champion").id()));
        });
    }

    /** Decks faits uniquement des cartes déjà scriptées de Soul of the Duelist (24j). */
    @Test
    void randomPlayersWithSodCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        var all = List.copyOf(com.ygocraft.cards.sod.SodScripts.SCRIPTED);
        run(Integer.getInteger("ygocraft.fuzz.sod", 150), 960_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, List.of(RealDuel.card("Flame Swordsman").id(), RealDuel.card("Gaia the Dragon Champion").id()));
        });
    }

    /** Decks faits uniquement des cartes déjà scriptées de Rise of Destiny (24k). */
    @Test
    void randomPlayersWithRdsCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        var all = List.copyOf(com.ygocraft.cards.rds.RdsScripts.SCRIPTED);
        run(Integer.getInteger("ygocraft.fuzz.rds", 150), 970_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, List.of(RealDuel.card("Flame Swordsman").id(), RealDuel.card("Gaia the Dragon Champion").id()));
        });
    }

    /** Decks faits uniquement des cartes déjà scriptées de Flaming Eternity (24l). */
    @Test
    void randomPlayersWithFetCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        var all = List.copyOf(com.ygocraft.cards.fet.FetScripts.SCRIPTED);
        run(Integer.getInteger("ygocraft.fuzz.fet", 150), 980_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, List.of(RealDuel.card("Flame Swordsman").id(), RealDuel.card("Gaia the Dragon Champion").id()));
        });
    }

    /** Decks faits uniquement des cartes déjà scriptées de The Lost Millennium (24m). */
    @Test
    void randomPlayersWithTlmCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        var all = List.copyOf(com.ygocraft.cards.tlm.TlmScripts.SCRIPTED);
        run(Integer.getInteger("ygocraft.fuzz.tlm", 150), 990_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, List.of(RealDuel.card("Flame Swordsman").id(), RealDuel.card("Gaia the Dragon Champion").id()));
        });
    }

    /** Decks faits uniquement des cartes déjà scriptées de Cybernetic Revolution (24n). */
    @Test
    void randomPlayersWithCrvCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        var all = List.copyOf(com.ygocraft.cards.crv.CrvScripts.SCRIPTED);
        run(Integer.getInteger("ygocraft.fuzz.crv", 150), 995_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, List.of(RealDuel.card("Flame Swordsman").id(), RealDuel.card("Gaia the Dragon Champion").id(),
                    RealDuel.card("Cyber Twin Dragon").id(), RealDuel.card("Cyber End Dragon").id()));
        });
    }

    /** Decks faits uniquement des cartes à effet des produits spéciaux (SDK, SDY…). */
    @Test
    void randomPlayersWithSpecialCardsOnlyNeverBreakTheEngine() {
        var catalog = RealDuel.catalog();
        var all = catalog.sets().stream().filter(s -> s.category().equals("special")).flatMap(s -> catalog.printingsInSet(s.code()).stream())
                .map(p -> p.cardId()).distinct().filter(id -> !catalog.find(id).orElseThrow().isExtraDeck()).toList();
        run(Integer.getInteger("ygocraft.fuzz.special", 150), 997_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, List.of());
        });
    }

    /** Decks faits uniquement des cartes déjà scriptées de Elemental Energy (24o), Fusions comprises. */
    @Test
    void randomPlayersWithEenCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        var all = List.copyOf(com.ygocraft.cards.een.EenScripts.SCRIPTED);
        List<Long> materials = java.util.stream.Stream.of("Polymerization", "Elemental HERO Avian", "Elemental HERO Burstinatrix", "Elemental HERO Clayman",
                "Elemental HERO Bubbleman", "Elemental HERO Sparkman", "Queen's Knight", "V-Tiger Jet", "X-Head Cannon", "Y-Dragon Head",
                "Z-Metal Tank", "Blade Skater", "Aussa the Earth Charmer", "Hiita the Fire Charmer").map(n -> RealDuel.card(n).id()).toList();
        List<Long> extra = RealDuel.catalog().all().stream().filter(c -> c.isExtraDeck() && RealDuel.scripts().has(c.id())
                && c.name().matches("VW.*|Cyber Blader|Elemental HERO.*|XYZ.*")).map(c -> c.id()).limit(15).toList();
        run(Integer.getInteger("ygocraft.fuzz.een", 150), 996_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(rng.nextInt(3) == 0 ? materials.get(rng.nextInt(materials.size())) : all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, extra);
        });
    }

    /** Decks faits uniquement des cartes déjà scriptées de Shadow of Infinity (24p), avec de quoi les Invoquer. */
    @Test
    void randomPlayersWithSoiCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> all = new ArrayList<>(com.ygocraft.cards.soi.SoiScripts.SCRIPTED);
        for (String helper : List.of("Cyber Dragon", "Des Frog", "Polymerization", "Ojama Trio", "White Magician Pikeru",
                "Elemental HERO Bubbleman", "Metamorphosis", "Ancient Gear Golem", "Ancient Gear Soldier")) all.add(RealDuel.card(helper).id());
        run(Integer.getInteger("ygocraft.fuzz.soi", 150), 1_001_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, List.of(RealDuel.card("Flame Swordsman").id(), RealDuel.card("Cyber Twin Dragon").id(),
                    RealDuel.card("D.3.S. Frog").id()));
        });
    }

    /** Decks faits uniquement des cartes déjà scriptées de Enemy of Justice (24q), avec de quoi les Invoquer. */
    @Test
    void randomPlayersWithEojCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> all = new ArrayList<>(com.ygocraft.cards.eoj.EojScripts.SCRIPTED);
        for (String helper : List.of("Polymerization", "Elemental HERO Avian", "Elemental HERO Burstinatrix", "Elemental HERO Sparkman",
                "Elemental HERO Bubbleman", "Elemental HERO Wildheart", "King of the Swamp", "Batteryman C", "Batteryman AA",
                "Harpie Lady", "Solemn Judgment")) all.add(RealDuel.card(helper).id());
        List<Long> extra = RealDuel.catalog().all().stream().filter(c -> c.isExtraDeck() && RealDuel.scripts().has(c.id())
                && c.name().matches("Elemental HERO.*(Enforcer|Mariner|Wingman|Shaman)")).map(c -> c.id()).limit(15).toList();
        run(Integer.getInteger("ygocraft.fuzz.eoj", 150), 1_002_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, extra);
        });
    }

    /** Decks faits uniquement des cartes déjà scriptées de Power of the Duelist (24r), avec de quoi les Invoquer. */
    /** STON : decks tirés dans les cartes de l'extension et leurs partenaires (Fusions contact comprises). */
    @Test
    void randomPlayersWithStonCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> all = new ArrayList<>(com.ygocraft.cards.ston.StonScripts.SCRIPTED);
        all.removeIf(id -> RealDuel.catalog().all().stream().anyMatch(c -> c.id() == id && c.isExtraDeck()));
        for (String helper : List.of("Elemental HERO Neos", "Neo-Spacian Grand Mole", "The Six Samurai - Zanji", "Blue-Eyes White Dragon",
                "Beaver Warrior", "Solemn Judgment", "Mystical Space Typhoon", "Dark Hole", "Senju of the Thousand Hands",
                "The Sanctuary in the Sky", "Airknight Parshath", "Mystical Elf")) all.add(RealDuel.card(helper).id());
        List<Long> extra = RealDuel.catalog().all().stream().filter(c -> c.isExtraDeck() && c.name().matches("Elemental HERO .*Neos"))
                .map(c -> c.id()).limit(15).toList();
        run(Integer.getInteger("ygocraft.fuzz.ston", 200), 1_103_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, extra);
        });
    }

    @Test
    void randomPlayersWithPotdCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> all = new ArrayList<>(com.ygocraft.cards.potd.PotdScripts.SCRIPTED);
        for (String helper : List.of("Polymerization", "Elemental HERO Neos", "Steamroid", "Drillroid", "Cyber Dragon", "Solemn Judgment",
                "Mystical Space Typhoon", "Elemental HERO Sparkman", "King of the Swamp")) all.add(RealDuel.card(helper).id());
        List<Long> extra = RealDuel.catalog().all().stream().filter(c -> c.isExtraDeck() && RealDuel.scripts().has(c.id())
                && c.name().matches(".*(Neos|Overdragon|Rescueroid|Jumbo Drill)|Cyber Twin Dragon|Steam Gyroid")).map(c -> c.id()).limit(15).toList();
        run(Integer.getInteger("ygocraft.fuzz.potd", 150), 1_003_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, extra);
        });
    }

    /** Decks faits uniquement des cartes de Cyberdark Impact, avec des Dragons et des chaînes. */
    @Test
    void randomPlayersWithCdipCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> all = new ArrayList<>(com.ygocraft.cards.cdip.CdipScripts.SCRIPTED);
        for (String helper : List.of("Justi-Break", "Polymerization", "Petit Dragon", "Kuriboh", "Beaver Warrior", "Change of Heart", "Dark Hole",
                "Solemn Judgment", "Mystical Space Typhoon", "Embodiment of Apophis", "Monster Reborn", "Soul Release"))
            all.add(RealDuel.card(helper).id());
        List<Long> extra = java.util.stream.Stream.of("Cyberdark Dragon", "Cyber Ogre 2", "Flame Swordsman").map(n -> RealDuel.card(n).id()).toList();
        run(Integer.getInteger("ygocraft.fuzz.cdip", 200), 1_103_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, extra);
        });
    }

    /** Decks faits uniquement des cartes de Force of the Breaker, avec de quoi les activer. */
    @Test
    void randomPlayersWithFotbCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> all = new ArrayList<>(com.ygocraft.cards.fotb.FotbScripts.SCRIPTED);
        for (String helper : List.of("Crystal Beast Ruby Carbuncle", "Crystal Beacon", "Volcanic Shell", "Solemn Judgment", "Mystical Space Typhoon",
                "The Six Samurai - Zanji", "Alien Grey", "Cyber Dragon")) all.add(RealDuel.card(helper).id());
        run(Integer.getInteger("ygocraft.fuzz.fotb", 150), 1_004_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, List.of());
        });
    }

    /** Decks faits des cartes de Phantom Darkness, avec de quoi les activer. */
    @Test
    void randomPlayersWithPtdnCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> all = new ArrayList<>(com.ygocraft.cards.ptdn.PtdnScripts.SCRIPTED);
        for (String helper : List.of("Cyber Dragon", "Polymerization", "Crystal Beast Ruby Carbuncle", "Pandemonium", "Elemental HERO Neos",
                "Neo-Spacian Air Hummingbird", "Neo-Spacian Aqua Dolphin", "Solemn Judgment", "Mystical Space Typhoon")) all.add(RealDuel.card(helper).id());
        List<Long> extra = List.of(RealDuel.card("Elemental HERO Storm Neos").id(), RealDuel.card("Rainbow Neos").id(), RealDuel.card("Cyber Twin Dragon").id(),
                RealDuel.card("Elemental HERO Flame Wingman").id());
        run(Integer.getInteger("ygocraft.fuzz.ptdn", 150), 1_104_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, extra);
        });
    }

    @Test
    void randomPlayersWithTaevCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> all = new ArrayList<>(com.ygocraft.cards.taev.TaevScripts.SCRIPTED);
        for (String helper : List.of("Neo Space", "Neo-Spacian Aqua Dolphin", "Neo-Spacian Flare Scarab", "Neo-Spacian Grand Mole",
                "Elemental HERO Neos", "Elemental HERO Sparkman", "Flint", "Solemn Judgment", "Mystical Space Typhoon", "Raigeki", "Monster Reborn",
                "Marshmallon", "Gemini Imps", "Shield Crush", "Black Magic Ritual", "Magician of Black Chaos",
                "Dark Magic Curtain", "Dark Magician", "Get Your Game On!", "Legacy of Yata-Garasu", "Return Zombie", "Marshmallon Glasses"))
            all.add(RealDuel.card(helper).id());
        run(Integer.getInteger("ygocraft.fuzz.taev", 150), 1_102_001, rng -> {
            List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
            while (ids.size() < 40) {
                long id = all.get(rng.nextInt(all.size()));
                (RealDuel.catalog().find(id).orElseThrow().isExtraDeck() ? extra : ids).add(id);
            }
            return new DuelDeck(ids, extra.size() > 15 ? extra.subList(0, 15) : extra);
        });
    }

    /** Decks faits uniquement des cartes de Light of Destruction, avec de quoi les activer. */
    @Test
    void randomPlayersWithLodtCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> all = new ArrayList<>(com.ygocraft.cards.lodt.LodtScripts.SCRIPTED);
        for (String helper : List.of("Jinzo", "Ancient Gear Golem", "Batteryman AA", "Solemn Judgment", "Mystical Space Typhoon", "Skull Servant",
                "Treeborn Frog", "Helios Duo Megistus", "Elemental HERO Avian", "Neo-Spacian Aqua Dolphin", "Call of the Haunted")) all.add(RealDuel.card(helper).id());
        run(Integer.getInteger("ygocraft.fuzz.lodt", 150), 1_005_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, List.of());
        });
    }

    /** Même chose avec des decks tirés parmi TOUTES les cartes des extensions (Extra Deck compris). */
    @Test
    void randomPlayersWithEveryCardNeverBreakTheEngine() {
        run(Integer.getInteger("ygocraft.fuzz.all", 300), 100_001,
                rng -> com.ygocraft.core.duel.TestDecks.random(RealDuel.catalog(), RealDuel.scripts(), rng));
    }

    static void run(int duels, long firstSeed, java.util.function.Function<SplittableRandom, DuelDeck> decks) {
        run(duels, firstSeed, decks, false);
    }

    static void run(int duels, long firstSeed, java.util.function.Function<SplittableRandom, DuelDeck> decks, boolean tag) {
        firstSeed += Long.getLong("ygocraft.fuzz.skip", 0);                       // découper un long fuzz en morceaux lancés en parallèle
        Map<String, Integer> refused = new TreeMap<>();
        List<String> problems = new ArrayList<>();
        int finished = 0;
        for (long seed = firstSeed; seed < firstSeed + duels; seed++) {
            SplittableRandom rng = new SplittableRandom(seed * 7919);
            DuelEngine e = new DuelEngine(RealDuel.catalog(), RealDuel.scripts(), DuelConfig.STANDARD, seed);
            if (tag) e.startTag(List.of(decks.apply(rng), decks.apply(rng)), List.of(decks.apply(rng), decks.apply(rng)), (int) (seed % 2));
            else e.start(decks.apply(rng), decks.apply(rng), (int) (seed % 2));
            int total = e.state().allCards().size();
            int steps = 0, stuck = 0;
            try {
                while (!e.state().isOver() && steps < 3000) {
                    steps++;
                    PendingDecision d = e.pendingDecision();
                    checkDecision(e, d, seed, problems);
                    checkHidden(e, seed, problems);
                    long tokens = e.state().allCards().stream().filter(CardInstance::isToken).count();
                    if (e.state().allCards().size() - tokens != total)
                        problems.add("seed " + seed + " : cartes perdues " + (e.state().allCards().size() - tokens) + "/" + total);
                    boolean progressed = randomMove(e, d, rng, refused, seed);
                    if (!progressed && ++stuck > 50) { problems.add("seed " + seed + " : bloqué sur " + d); break; }
                    if (progressed) stuck = 0;
                }
            } catch (RuntimeException ex) {
                problems.add("seed " + seed + " pas " + steps + " : " + ex + " @ "
                        + java.util.Arrays.stream(ex.getStackTrace()).limit(8).map(Object::toString).toList() + " " + java.util.Arrays.stream(ex.getStackTrace()).limit(5).toList());
            }
            if (e.state().isOver()) finished++;
            if (problems.size() > 40) break;
        }
        System.out.println("activations acceptées : " + USED);
        StringBuilder sb = new StringBuilder();
        refused.forEach((k, v) -> sb.append("\n  refus d'un effet proposé ×").append(v).append(" : ").append(k));
        problems.stream().distinct().limit(40).forEach(p -> sb.append("\n  ").append(p));
        UNDECLARED_SPECIAL.forEach(x -> sb.append("\n  Invocation Spéciale non déclarée (specialSummons()) : ").append(x));
        UNDECLARED_DAMAGE.forEach(x -> sb.append("\n  dommages non déclarés (inflictsDamage()) : ").append(x));
        UNDECLARED_DISCARD.forEach(x -> sb.append("\n  défausse non déclarée (makesDiscard()) : ").append(x));
        UNDECLARED_MONSTER_DESTRUCTION.forEach(x -> sb.append("\n  destruction de monstre non déclarée (threatensMonsters()) : ").append(x));
        UNDECLARED_SPELLTRAP_DESTRUCTION.forEach(x -> sb.append("\n  destruction de Magie/Piège non déclarée (destroysSpellTraps()) : ").append(x));
        UNDECLARED_DRAW.forEach(x -> sb.append("\n  pioche non déclarée (drawsCards()) : ").append(x));
        assertTrue(UNDECLARED_DRAW.isEmpty() && UNDECLARED_SPELLTRAP_DESTRUCTION.isEmpty() && refused.isEmpty() && problems.isEmpty() && UNDECLARED_SPECIAL.isEmpty() && UNDECLARED_DAMAGE.isEmpty() && UNDECLARED_DISCARD.isEmpty()
                        && UNDECLARED_MONSTER_DESTRUCTION.isEmpty(),
                "problèmes trouvés :" + sb);
        assertTrue(finished >= duels * 0.6, "duels terminés : " + finished + "/" + duels);
    }

    static void checkDecision(DuelEngine e, PendingDecision d, long seed, List<String> problems) {
        switch (d) {
            case PendingDecision.SelectCards x -> {
                if (x.candidates().size() < x.min() || x.min() > x.max())
                    problems.add("seed " + seed + " : choix impossible " + x);
            }
            case PendingDecision.PlaceTrigger t -> {
                if (t.trigger().targetCandidates().size() < t.trigger().minTargets())
                    problems.add("seed " + seed + " : déclencheur sans assez de cibles " + name(e, t.trigger().uid()));
            }
            default -> {}
        }
    }

    /** Une carte de la main adverse ou face verso adverse ne doit jamais être montrée (sauf main révélée par un effet). */
    static void checkHidden(DuelEngine e, long seed, List<String> problems) {
        for (int viewer = 0; viewer < 2; viewer++) {
            for (CardView v : e.viewFor(viewer).cards()) {
                CardInstance c = e.state().card(v.uid());
                if (c == null || v.cardId() == CardView.HIDDEN || c.controller() == viewer) continue;
                boolean secret = c.zone() == ZoneType.HAND || c.zone() == ZoneType.DECK
                        || (c.zone().isOnField() && !c.isFaceUp()) || (c.zone() == ZoneType.BANISHED && !c.isFaceUp());
                boolean deckTopShown = c.zone() == ZoneType.DECK && (e.state().decksFaceUp() || c.isFaceUp())   // Convulsion of Nature, Parasite Paracide
                        && e.state().player(c.controller()).deckOf(c.seat()).getFirst() == c;   // 2v2 : le Deck de chaque Duelliste
                if (secret && c.zone() != ZoneType.HAND && !deckTopShown)
                    problems.add("seed " + seed + " : carte cachée visible par " + viewer + " : " + c + " en " + c.zone());
            }
        }
    }

    static String name(DuelEngine e, int uid) {
        CardInstance c = e.state().card(uid);
        return c == null ? "#" + uid : c.data.name();
    }

    static <T> List<T> pick(List<T> from, int min, int max, SplittableRandom rng) {
        List<T> copy = new ArrayList<>(from);
        Collections.shuffle(copy, new java.util.Random(rng.nextLong()));
        int hi = Math.min(max, copy.size());
        int n = hi <= min ? min : min + rng.nextInt(hi - min + 1);
        return new ArrayList<>(copy.subList(0, Math.min(n, copy.size())));
    }

    /** Joue un coup au hasard. @return true si une action a été acceptée */
    static boolean randomMove(DuelEngine e, PendingDecision d, SplittableRandom rng, Map<String, Integer> refused, long seed) {
        int p = d.player();
        switch (d) {
            case PendingDecision.SelectCards x -> {
                return accept(e, p, new Action.Select(pick(x.candidates(), x.min(), x.max(), rng)));
            }
            case PendingDecision.DiscardExcess x -> {
                return accept(e, p, new Action.Discard(pick(x.handUids(), x.count(), x.count(), rng)));
            }
            case PendingDecision.PlaceTrigger t -> {
                if (t.optional() && rng.nextInt(4) == 0) return accept(e, p, new Action.Pass());
                return offered(e, p, t.trigger(), rng, refused, seed);
            }
            case PendingDecision.RespondWindow w -> {
                if (!w.activatable().isEmpty() && rng.nextInt(3) == 0)
                    return offered(e, p, w.activatable().get(rng.nextInt(w.activatable().size())), rng, refused, seed);
                return accept(e, p, new Action.Pass());
            }
            case PendingDecision.OpenGameState o -> {
                List<Action> moves = new ArrayList<>();
                List<ActivatableEffect> acts = o.activatable();
                if (!acts.isEmpty() && rng.nextInt(3) > 0)
                    return offered(e, p, acts.get(rng.nextInt(acts.size())), rng, refused, seed);
                List<Action.ProcedureSummon> synchros = e.synchroOptions(p);
                if (!synchros.isEmpty() && rng.nextBoolean() && accept(e, p, synchros.get(rng.nextInt(synchros.size())))) return true;
                List<CardInstance> mine = e.state().player(p).monsters();
                for (CardInstance h : e.state().player(p).hand()) {
                    if (h.data.isMonster()) {
                        int lvl = h.data.monster().level();
                        int need = lvl >= 7 ? 2 : lvl >= 5 ? 1 : 0;
                        List<Integer> tributes = pick(mine.stream().map(c -> c.uid).toList(), need, need, rng);
                        moves.add(new Action.NormalSummon(h.uid, tributes));
                        moves.add(new Action.SetMonster(h.uid, tributes));
                        moves.add(new Action.ProcedureSummon(h.uid, List.of(), Action.ANY_ZONE));
                    } else moves.add(new Action.SetSpellTrap(h.uid));
                }
                if (e.state().player(p).deck().stream().anyMatch(c -> c.data.name().startsWith("Familiar-Possessed")))
                    moves.add(new Action.ProcedureSummon(Action.ProcedureSummon.FROM_DECK, List.of(), Action.ANY_ZONE));
                for (CardInstance m : mine) {
                    if (m.position() == BattlePosition.FACE_DOWN_DEFENSE) moves.add(new Action.FlipSummon(m.uid));
                    else moves.add(new Action.ChangePosition(m.uid));
                    if (e.state().phase() == Phase.BATTLE) {
                        moves.add(new Action.DeclareAttack(m.uid, Action.DeclareAttack.DIRECT));
                        for (CardInstance t : e.state().player(1 - p).monsters()) moves.add(new Action.DeclareAttack(m.uid, t.uid));
                    }
                }
                Collections.shuffle(moves, new java.util.Random(rng.nextLong()));
                for (Action a : moves.subList(0, Math.min(4, moves.size())))
                    if (rng.nextInt(2) == 0 && accept(e, p, a)) return true;
                return accept(e, p, new Action.NextPhase());
            }
            default -> { return false; }
        }
    }

    static boolean accept(DuelEngine e, int p, Action a) {
        SubmitResult r = sub(e, p, a);
        return r.accepted();
    }

    static final Map<String, Integer> USED = new TreeMap<>();

    /**
     * Invariant de catégorie : un maillon dont la résolution Invoque Spécialement doit être déclaré
     * {@code specialSummons()} (sinon Royal Oppression ne pourrait pas l'annuler).
     */
    static final java.util.Set<String> UNDECLARED_SPECIAL = new java.util.TreeSet<>();
    private static final Map<Integer, Object[]> LINKS = new java.util.HashMap<>();   // n° de maillon → {uid, clé}
    private static boolean summonedDuringResolution;

    /**
     * Invariant de catégorie : un effet de monstre ou l'activation d'une Magie / d'un Piège qui inflige des dommages
     * doit être déclaré {@code inflictsDamage(…)} (ou {@code recoversLp(…)} si c'est un gain de LP inversé par Bad Reaction
     * to Simochi ; sinon Barrel Behind the Door / Trap of Board Eraser ne le verraient pas).
     */
    static final java.util.Set<String> UNDECLARED_DAMAGE = new java.util.TreeSet<>();
    private static final java.util.Set<Integer> DAMAGE_SOURCES = new java.util.HashSet<>();   // uid des sources de dommages d'effet

    /**
     * Invariant de catégorie : un maillon dont la résolution fait défausser une carte doit être déclaré
     * {@code makesDiscard()} (sinon Gravekeeper's Watcher ne pourrait pas l'annuler). Une défausse payée comme coût n'arrive
     * jamais dans la même action que la résolution d'un maillon.
     */
    static final java.util.Set<String> UNDECLARED_DISCARD = new java.util.TreeSet<>();

    /** Invariant de catégorie : un maillon dont la résolution fait piocher doit être déclaré {@code drawsCards()} (Muko). */
    static final java.util.Set<String> UNDECLARED_DRAW = new java.util.TreeSet<>();

    /**
     * Invariant de catégorie : un maillon dont la résolution détruit un monstre du Terrain doit être déclaré
     * {@code threatensMonsters(…)} (sinon My Body as a Shield ne pourrait pas l'annuler). Ne comptent pas les monstres
     * détruits par leur propre règle (Spirit Reaper ciblé, Thunder Nyan Nyan…), qui n'est pas l'effet du maillon.
     */
    static final java.util.Set<String> UNDECLARED_MONSTER_DESTRUCTION = new java.util.TreeSet<>();

    /**
     * Invariant de catégorie : un maillon dont la résolution détruit une Magie / un Piège du Terrain (Magies seulement : c'est ce que Judgment of Anubis surveille ; autre que sa propre
     * source, un Équipement ou une Union : détruits par règle quand le monstre part) doit être déclaré
     * {@code destroysSpellTraps(…)} (sinon Judgment of Anubis ne pourrait pas l'annuler).
     */
    static final java.util.Set<String> UNDECLARED_SPELLTRAP_DESTRUCTION = new java.util.TreeSet<>();

    /** Ce monstre est détruit par sa propre règle (DESTROYED_UNLESS, DESTROYED_AFTER_TARGETED), pas par l'effet du maillon. */
    private static boolean destroyedByOwnRule(CardInstance c) {
        var script = c == null ? null : RealDuel.scripts().get(c.data.id());
        return script != null && script.effects().stream().anyMatch(d -> d.restriction() != null
                && (d.restriction().kind() == com.ygocraft.engine.effect.EffectParts.RestrictionKind.DESTROYED_UNLESS
                || d.restriction().kind() == com.ygocraft.engine.effect.EffectParts.RestrictionKind.DESTROYED_AFTER_TARGETED));
    }

    static SubmitResult sub(DuelEngine e, int p, Action a) {
        if (e.state().chain().isEmpty()) {                       // (aussi : uid d'un duel précédent terminé en pleine chaîne)
            summonedDuringResolution = false;
            DAMAGE_SOURCES.clear();
        }
        SubmitResult r = e.submit(p, a);
        if (!r.accepted()) return r;
        boolean discarded = false;                               // défausse pendant cette action, avant la fin d'un maillon
        boolean drew = false;                                    // pioche pendant cette action, idem
        boolean monsterDestroyed = false;                        // monstre du Terrain détruit par un effet, idem
        java.util.Set<Integer> spellTrapsDestroyed = new java.util.HashSet<>();   // Magies / Pièges du Terrain détruits, idem
        java.util.Set<Integer> destroyedNow = new java.util.HashSet<>();
        java.util.Set<Integer> negated = new java.util.HashSet<>();    // maillons annulés : la destruction de leur source est la punition (dé d'Archfiend), pas leur effet
        for (var ev : r.events()) {
            if (ev instanceof com.ygocraft.engine.event.DuelEvent.CardDiscarded) discarded = true;
            if (ev instanceof com.ygocraft.engine.event.DuelEvent.CardDrawn) drew = true;
            if (ev instanceof com.ygocraft.engine.event.DuelEvent.ChainLinkAdded) drew = false;   // pioche normale avant la chaîne
            if (ev instanceof com.ygocraft.engine.event.DuelEvent.ActivationNegated n) negated.add(n.chainLink());
            if (ev instanceof com.ygocraft.engine.event.DuelEvent.CardDestroyed x && !x.byBattle()) destroyedNow.add(x.uid());
            if (ev instanceof com.ygocraft.engine.event.DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE
                    && destroyedNow.remove(m.uid()) && !destroyedByOwnRule(e.state().card(m.uid()))
                    && !(e.state().card(m.uid()) instanceof CardInstance d && d.data.isTrap())) monsterDestroyed = true;   // Piège-Monstre : déduit de threatensTraps par le moteur
            if (ev instanceof com.ygocraft.engine.event.DuelEvent.CardMoved m && m.from() == ZoneType.SPELL_TRAP_ZONE && destroyedNow.contains(m.uid())) {
                CardInstance st = e.state().card(m.uid());
                if (st != null && (st.data.isTrap() || st.data.isSpell() && st.data.spellType() != com.ygocraft.engine.card.SpellType.EQUIP)) spellTrapsDestroyed.add(m.uid());
            }
            if (ev instanceof com.ygocraft.engine.event.DuelEvent.ChainLinkResolved x) {
                Object[] link = LINKS.get(x.number());
                spellTrapsDestroyed.remove(x.uid());
                for (int n : negated) { Object[] nl = LINKS.get(n); if (nl != null) spellTrapsDestroyed.remove((int) nl[0]); }   // carte annulée puis détruite (My Body as a Shield, Magic Jammer…)                 // la carte qui se détruit elle-même (fin de Swords of Revealing Light…)
                if (!spellTrapsDestroyed.isEmpty() && link != null && e.state().card(x.uid()) != null && e.state().card(x.uid()).data.isSpell() && !x.fizzled() && !negated.contains(x.number()) && !declares(e, link, x, d -> d.destroysSpellTraps() != null, false))
                    UNDECLARED_SPELLTRAP_DESTRUCTION.add(name(e, x.uid()) + " [" + link[1] + "]");
                spellTrapsDestroyed.clear();
                if (monsterDestroyed && link != null && !x.fizzled() && !negated.contains(x.number()) && !declares(e, link, x, d -> d.monsterThreat() != null, false))
                    UNDECLARED_MONSTER_DESTRUCTION.add(name(e, x.uid()) + " [" + link[1] + "]");
                monsterDestroyed = false;
                destroyedNow.clear();
            }
            if (ev instanceof com.ygocraft.engine.event.DuelEvent.ChainLinkResolved x) {
                Object[] link = LINKS.get(x.number());
                // une pioche défaussée par Muko est une défausse de ce maillon
                Object[] above = LINKS.get(x.number() + 1);                 // Dark Deal a remplacé l'effet de cette Magie par une défausse
                boolean dealt = above != null && name(e, (int) above[0]).equals("Dark Deal");
                boolean summonCost = link != null && "offering".equals(link[1]);   // Ultimate Offering : Invocation dont le coût défausse (Infernal Incinerator)
                if (discarded && link != null && !x.fizzled() && !dealt && !summonCost
                        && e.state().allCards().stream().noneMatch(c -> c.data.id() == 97811903L && c.zone().isOnField())   // Clear Vice : défausse de remplacement
                        && !declares(e, link, x, d -> d.makesDiscard() || d.drawsCards(), true))
                    UNDECLARED_DISCARD.add(name(e, x.uid()) + " [" + link[1] + "]");
                discarded = false;
                if (drew && link != null && !x.fizzled() && !declares(e, link, x, d -> d.drawsCards(), false))
                    UNDECLARED_DRAW.add(name(e, x.uid()) + " [" + link[1] + "]");
                drew = false;
            }
            switch (ev) {
                case com.ygocraft.engine.event.DuelEvent.ChainLinkAdded x -> LINKS.put(x.number(), new Object[]{x.uid(), x.effectKey()});
                case com.ygocraft.engine.event.DuelEvent.Summoned x when x.type().isSpecial() -> summonedDuringResolution = true;
                case com.ygocraft.engine.event.DuelEvent.EffectDamage x -> DAMAGE_SOURCES.add(x.sourceUid());
                case com.ygocraft.engine.event.DuelEvent.ChainLinkResolved x -> {
                    Object[] link = LINKS.get(x.number());
                    if (summonedDuringResolution && link != null && !x.fizzled() && !declares(e, link, x, d -> d.specialSummons(), false))
                        UNDECLARED_SPECIAL.add(name(e, x.uid()) + " [" + link[1] + "]");
                    if (link != null && !x.fizzled() && DAMAGE_SOURCES.contains(x.uid())) {
                        var card = e.state().card(x.uid());
                        var script = card == null ? null : RealDuel.scripts().get(card.data.id());
                        var def = script == null ? null : script.effect((String) link[1]);
                        // monstre, activation d'une Magie / d'un Piège, ou Magie copiée par Double Spell (autre carte)
                        boolean counts = card != null && (card.data.isMonster() || x.uid() != (int) link[0]
                                || (def != null && def.type() == com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION));
                        if (counts && !declares(e, link, x, d -> d.damageThreat() != null || d.recoveryThreat() != null, false))
                            UNDECLARED_DAMAGE.add(card.data.name() + " [" + link[1] + "]");
                    }
                    DAMAGE_SOURCES.clear();
                    summonedDuringResolution = false;
                }
                default -> { }
            }
        }
        return r;
    }

    /**
     * Le maillon qui vient de se résoudre déclare-t-il cette catégorie ? Si c'est une Magie copiée par Double Spell (même
     * numéro de maillon, autre carte), l'un des effets d'activation de la Magie copiée doit la déclarer — ou, si
     * {@code costCounts}, avoir un coût (payé alors pendant la résolution : Dark Core, Double Spell copiés).
     */
    static boolean declares(DuelEngine e, Object[] link, com.ygocraft.engine.event.DuelEvent.ChainLinkResolved x,
                            java.util.function.Predicate<com.ygocraft.engine.effect.EffectDefinition> category, boolean costCounts) {
        CardInstance card = e.state().card(x.uid());
        var script = card == null ? null : RealDuel.scripts().get(card.data.id());
        if (script == null) return true;
        // même carte, même si son uid a changé entre-temps
        if (e.state().card((int) link[0]) == card) { var def = script.effect((String) link[1]); return def == null || category.test(def); }
        return script.effects().stream().filter(d -> d.type() == com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION)
                .anyMatch(d -> category.test(d) || (costCounts && d.cost() != com.ygocraft.engine.effect.EffectParts.Cost.NONE));
    }

    static boolean offered(DuelEngine e, int p, ActivatableEffect a, SplittableRandom rng, Map<String, Integer> refused, long seed) {
        List<Integer> targets = pick(a.targetCandidates(), a.minTargets(), a.maxTargets(), rng);
        String who = name(e, a.uid()) + " [" + a.effectKey() + "]";
        SubmitResult r = sub(e, p, new Action.Activate(a.uid(), a.effectKey(), targets));
        // ensemble de cibles avec une règle (Two-Pronged Attack : 2 à vous + 1 adverse ; Book of Life : 1 de chaque
        // Cimetière) : un autre choix doit marcher (tirages au hasard : assez d'essais si un Cimetière est bien plus rempli)
        for (int i = 0; i < 300 && !r.accepted() && com.ygocraft.engine.DuelEngine.E_BAD_TARGETS.equals(r.errorKey()); i++) {
            targets = pick(a.targetCandidates(), a.minTargets(), a.maxTargets(), rng);
            r = sub(e, p, new Action.Activate(a.uid(), a.effectKey(), targets));
        }
        if (r.accepted()) { USED.merge(who, 1, Integer::sum); return true; }
        refused.merge(who + " → " + r.errorKey(), 1, Integer::sum);
        if (refused.size() < 3) System.out.println("refus seed " + seed + " : " + who + " cibles " + targets.stream().map(u -> name(e, u)).toList()
                + " → " + r.errorKey() + " ; phase " + e.state().phase() + " tour " + e.state().turnNumber());
        // ne pas bloquer le duel : on passe / change de phase
        if (sub(e, p, new Action.Pass()).accepted()) return true;
        return sub(e, p, new Action.NextPhase()).accepted();
    }
}
