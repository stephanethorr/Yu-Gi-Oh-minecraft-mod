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

/** Lot 4/6 des fuzz : une classe par JVM de test (CI et local-test --parallel). Aides dans FocusFuzzTest. */
class FocusFuzz4Test extends FocusFuzzTest {
    @Test
    void randomPlayersWithSpellCountersNeverBreakTheEngine() {
        run(Integer.getInteger("ygocraft.fuzz.spellcounter", 100), 600_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 34) ids.add(RealDuel.card(SPELL_COUNTERS[rng.nextInt(SPELL_COUNTERS.length)]).id());
            while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
            return new DuelDeck(ids, List.of());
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
}
