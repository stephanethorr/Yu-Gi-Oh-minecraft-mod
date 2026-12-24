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

/** Lot 5/6 des fuzz : une classe par JVM de test (CI et local-test --parallel). Aides dans FocusFuzzTest. */
class FocusFuzz5Test extends FocusFuzzTest {
    @Test
    void randomPlayersWithUnionMonstersNeverBreakTheEngine() {
        run(Integer.getInteger("ygocraft.fuzz.union", 100), 500_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 34) ids.add(RealDuel.card(UNIONS[rng.nextInt(UNIONS.length)]).id());
            while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
            return new DuelDeck(ids, List.of());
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
}
