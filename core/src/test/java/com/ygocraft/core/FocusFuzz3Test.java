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

/** Lot 3/6 des fuzz : une classe par JVM de test (CI et local-test --parallel). Aides dans FocusFuzzTest. */
class FocusFuzz3Test extends FocusFuzzTest {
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
}
