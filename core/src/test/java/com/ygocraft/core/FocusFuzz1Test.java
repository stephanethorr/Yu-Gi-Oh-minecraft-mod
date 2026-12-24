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

/** Lot 1/6 des fuzz : une classe par JVM de test (CI et local-test --parallel). Aides dans FocusFuzzTest. */
class FocusFuzz1Test extends FocusFuzzTest {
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
}
