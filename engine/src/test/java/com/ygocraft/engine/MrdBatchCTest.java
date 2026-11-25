package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Metal Raiders, lot C : coûts avec choix, pièces, effets depuis la main, Contre-Pièges (vrais IDs). */
class MrdBatchCTest {
    static CardData eff(long id, String name, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.EARTH, MonsterRace.AQUA, 4, atk, def), "");
    }

    static final CardData CATAPULT = eff(95727991L, "Catapult Turtle", 1000, 2000);
    static final CardData TIME_WIZARD = eff(71625222L, "Time Wizard", 500, 400);
    static final CardData KURIBOH = eff(40640057L, "Kuriboh", 300, 200);
    static final CardData SANGA = eff(25955164L, "Sanga of the Thunder", 2600, 2200);
    static final CardData BIG = CardData.monster(5L, "Big", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.LIGHT,
            MonsterRace.DRAGON, 7, 2000, 2000), "");
    static final CardData SOLEMN = CardData.trap(41420027L, "Solemn Judgment", TrapType.COUNTER, "");
    static final CardData JAMMER = CardData.trap(77414722L, "Magic Jammer", TrapType.COUNTER, "");
    static final CardData DARK_HOLE = CardData.spell(53129443L, "Dark Hole", SpellType.NORMAL, "");

    static DuelEngine engine(long seed) {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(CATAPULT, TIME_WIZARD, KURIBOH, SANGA, BIG, SOLEMN, JAMMER, DARK_HOLE, BEAVER_WARRIOR),
                s, DuelConfig.STANDARD, seed);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static CardInstance setTrap(DuelEngine e, CardData d, int p, int seq) {
        CardInstance c = put(e, d, p, ZoneType.SPELL_TRAP_ZONE, seq);
        c.setFaceUp(false);
        return c;
    }

    @Test
    void catapultTurtleAsksWhichMonsterToTributeThenUsesItsAtk() {
        DuelEngine e = engine(1);
        CardInstance turtle = put(e, CATAPULT, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance beaver = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 1);
        ok(e.submit(0, new Action.Activate(turtle.uid, "catapult", List.of())));
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision(), "coût : quel monstre sacrifier ?");
        assertEquals("ygocraft.select.tribute", q.promptKey());
        assertEquals(ZoneType.MONSTER_ZONE, beaver.zone(), "rien n'est payé avant le choix");
        ok(e.submit(0, new Action.Select(List.of(beaver.uid))));
        assertEquals(ZoneType.GRAVEYARD, beaver.zone(), "sacrifié comme coût, à l'activation");
        settle(e);
        assertEquals(8000 - 600, e.state().player(1).lifePoints(), "moitié de 1200 ATK");
        assertFalse(e.activatable(0).stream().anyMatch(a -> a.uid() == turtle.uid), "une fois par tour");
    }

    @Test
    void magicJammerNegatesDarkHoleAndSolemnNegatesASummon() {
        DuelEngine e = engine(1);
        CardInstance mine = put(e, BEAVER_WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance jammer = setTrap(e, JAMMER, 1, 0);
        CardInstance discard = e.state().player(1).hand().getFirst();
        CardInstance hole = e.state().createCard(DARK_HOLE, 0, ZoneType.HAND);
        ok(e.submit(0, new Action.Activate(hole.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Activate(jammer.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Select(List.of(discard.uid))));          // coût : défausser 1 carte
        assertEquals(ZoneType.GRAVEYARD, discard.zone());
        settle(e);
        assertEquals(ZoneType.MONSTER_ZONE, mine.zone(), "Dark Hole annulée : rien n'est détruit");
        assertEquals(ZoneType.GRAVEYARD, hole.zone(), "et Dark Hole est détruite");

        DuelEngine f = engine(1);
        CardInstance solemn = setTrap(f, SOLEMN, 1, 0);
        CardInstance summoned = f.state().player(0).hand().getFirst();
        ok(f.submit(0, new Action.NormalSummon(summoned.uid, List.of())));
        ok(f.submit(1, new Action.Activate(solemn.uid, "activate", List.of())));
        assertEquals(4000, f.state().player(1).lifePoints(), "coût : la moitié des LP");
        settle(f);
        assertEquals(ZoneType.GRAVEYARD, summoned.zone(), "Invocation annulée : le monstre est détruit");
        assertTrue(f.state().player(0).normalSummonUsed(), "l'Invocation Normale reste utilisée");
    }

    @Test
    void kuribohAndSangaDuringDamageCalculation() {
        DuelEngine e = engine(1);
        CardInstance attacker = put(e, BIG, 0, ZoneType.MONSTER_ZONE, 0);
        toBattle(e);
        CardInstance kuriboh = e.state().createCard(KURIBOH, 1, ZoneType.HAND);   // après les tours (limite de main)
        ok(e.submit(0, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT)));
        for (int i = 0; i < 20; i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.RespondWindow w && w.player() == 1
                    && w.activatable().stream().anyMatch(a -> a.uid() == kuriboh.uid)) {
                ok(e.submit(1, new Action.Activate(kuriboh.uid, "kuriboh", List.of())));
            } else if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else break;
        }
        assertEquals(ZoneType.GRAVEYARD, kuriboh.zone(), "Kuriboh défaussé pendant le calcul des dommages");
        assertEquals(8000, e.state().player(1).lifePoints(), "aucun dommage de combat");

        DuelEngine f = engine(1);
        CardInstance big = put(f, BIG, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance sanga = put(f, SANGA, 1, ZoneType.MONSTER_ZONE, 0);
        sanga.setPosition(BattlePosition.FACE_UP_DEFENSE);
        toBattle(f);
        ok(f.submit(0, new Action.DeclareAttack(big.uid, sanga.uid)));
        for (int i = 0; i < 20; i++) {
            PendingDecision d = f.pendingDecision();
            if (d instanceof PendingDecision.RespondWindow w && w.player() == 1
                    && w.activatable().stream().anyMatch(a -> a.uid() == sanga.uid)) {
                ok(f.submit(1, new Action.Activate(sanga.uid, "guardian", List.of(big.uid))));
            } else if (d instanceof PendingDecision.RespondWindow w) ok(f.submit(w.player(), new Action.Pass()));
            else break;
        }
        assertEquals(8000 - 2200, f.state().player(0).lifePoints(), "ATK 0 contre 2200 DEF : 2200 dommages pour l'attaquant");
        assertEquals(ZoneType.MONSTER_ZONE, big.zone());
        assertEquals(2000, f.effectiveAtk(big), "l'ATK revient à la fin du calcul des dommages");
    }

    @Test
    void timeWizardCoinToss() {
        DuelEngine e = engine(3);
        CardInstance wizard = put(e, TIME_WIZARD, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance opp = put(e, BIG, 1, ZoneType.MONSTER_ZONE, 0);
        ok(e.submit(0, new Action.Activate(wizard.uid, "wizard", List.of())));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
        PendingDecision.SelectCards call = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision(), "annonce Pile / Face");
        assertEquals("ygocraft.select.coin_call", call.promptKey());
        SubmitResult r = e.submit(0, new Action.Select(List.of(0)));        // annonce : Pile (heads)
        ok(r);
        DuelEvent.CoinTossed coin = r.events().stream().filter(ev -> ev instanceof DuelEvent.CoinTossed)
                .map(ev -> (DuelEvent.CoinTossed) ev).findFirst().orElseThrow();
        if (coin.heads()) {
            assertEquals(ZoneType.GRAVEYARD, opp.zone(), "gagné : monstres adverses détruits");
        } else {
            assertEquals(ZoneType.GRAVEYARD, wizard.zone(), "perdu : ses propres monstres détruits");
            assertEquals(8000 - 250, e.state().player(0).lifePoints(), "moitié de 500 ATK");
        }
    }
}
