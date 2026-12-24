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

/** Lot 2/6 des fuzz : une classe par JVM de test (CI et local-test --parallel). Aides dans FocusFuzzTest. */
class FocusFuzz2Test extends FocusFuzzTest {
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

    /** Même chose avec des decks tirés parmi TOUTES les cartes des extensions (Extra Deck compris). */
    @Test
    void randomPlayersWithEveryCardNeverBreakTheEngine() {
        run(Integer.getInteger("ygocraft.fuzz.all", 300), 100_001,
                rng -> com.ygocraft.core.duel.TestDecks.random(RealDuel.catalog(), RealDuel.scripts(), rng));
    }
}
