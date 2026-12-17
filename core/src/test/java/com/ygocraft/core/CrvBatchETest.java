package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** CRV, lot E : compteurs, Unions, auras, Cimetière, regarder une carte face verso. */
class CrvBatchETest {

    private static final String COUNTER = "shown_counter";

    private static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }
    private static ZoneType zone(RealDuel d, CardInstance c) { return now(d, c).zone(); }
    /** Compteurs visibles (marqueur de la vue d'un joueur). */
    private static int counters(RealDuel d, CardInstance c) {
        return d.e.viewFor(1).markersOf(c.uid).stream().filter(m -> m.key().equals(COUNTER)).mapToInt(m -> m.value()).sum();
    }

    private static void attack(RealDuel d, int p, CardInstance a, CardInstance t) {
        d.ok(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    private static CardInstance banished(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.BANISHED, p, -1);
        return c;
    }

    /** Le déclencheur de {@code c} n'est jamais proposé pendant que le duel se règle. */
    private static void neverTriggers(RealDuel d, CardInstance c) {
        for (int i = 0; i < 200; i++) {
            PendingDecision x = d.decision();
            if (x instanceof PendingDecision.PlaceTrigger t) assertNotEquals(c.uid, t.trigger().uid(), "déclencheur inattendu");
            if (x instanceof PendingDecision.OpenGameState || x instanceof PendingDecision.DuelOver) return;
            d.settleOneForTest();
        }
    }

    @Test
    void crystalCoreLosesACounterPerBattleThenIsDestroyed() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance tribute = d.monster("Beaver Warrior", 0);
        CardInstance core = d.hand("B.E.S. Crystal Core", 0);
        d.ok(0, new Action.NormalSummon(core.uid, List.of(tribute.uid)));
        d.settle();
        assertEquals(3, counters(d, core), "3 compteurs à l'Invocation Normale");
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);       // 2300 > 2100
        d.toBattle(3);
        attack(d, 0, core, gaia);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, core), "indestructible au combat");
        assertEquals(2, counters(d, core));
        for (int turn = 5; turn <= 9; turn += 2) {
            d.toBattle(turn);
            attack(d, 0, core, d.onField(1, "Gaia The Fierce Knight"));
            d.settle();
        }
        assertEquals(ZoneType.GRAVEYARD, zone(d, core), "plus de compteur à retirer : détruit");
    }

    @Test
    void crystalCoreTurnsAnAttackPositionMonsterToDefense() {
        RealDuel d = new RealDuel();
        CardInstance core = d.monster("B.E.S. Crystal Core", 0);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, core, "core_position", gaia);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, gaia).position());
        assertFalse(d.canUse(0, core), "une fois par tour");
    }

    @Test
    void darkCatapulterChargesInDefenseAndTradesGraveCardsForSpellTraps() {
        RealDuel d = new RealDuel();
        CardInstance cat = d.monster("Dark Catapulter", 0, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        int before = counters(d, cat);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(before + 1, counters(d, cat), "+1 à sa Standby Phase en Défense");
        if (before == 0) d.advanceTo(5, Phase.MAIN1);
        assertEquals(2, counters(d, cat), "rien pendant la Standby adverse");
        d.grave("Beaver Warrior", 0);
        d.grave("Beaver Warrior", 0);
        CardInstance t1 = d.setCard("D.D. Trap Hole", 1), t2 = d.setCard("Dimension Wall", 1);
        d.activate(0, cat, "catapult_fire", t1, t2);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, t1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, t2));
        assertEquals(2, d.e.state().player(0).banished().size(), "2 cartes bannies du Cimetière");
        assertEquals(0, counters(d, cat));
        assertFalse(d.canUse(0, cat), "sans compteur : impayable");
    }

    @Test
    void batterymanCBoostsMachinesOnlyWhenAllShareAPosition() {
        RealDuel d = new RealDuel();
        CardInstance robo = d.monster("Robotic Knight", 0);                // 1600/1800, Machine
        CardInstance c1 = d.monster("Batteryman C", 0);
        assertEquals(2100, d.atk(robo));
        CardInstance c2 = d.monster("Batteryman C", 0);
        assertEquals(1600 + 2 * 1000, d.atk(robo), "chaque exemplaire : +500 par Batteryman C (EDOPro)");
        now(d, c2).setPosition(BattlePosition.FACE_UP_DEFENSE);
        assertEquals(1600, d.atk(robo), "positions mélangées : rien");
        now(d, c1).setPosition(BattlePosition.FACE_UP_DEFENSE);
        assertEquals(1800 + 2000, d.e.effectiveDef(now(d, robo)));
        assertEquals(0, d.atk(c1), "Batteryman C n'est pas une Machine");
    }

    @Test
    void tyrannoInfinityCountsBanishedDinosaurs() {
        RealDuel d = new RealDuel();
        CardInstance t = d.monster("Tyranno Infinity", 0);
        assertEquals(0, d.atk(t));
        banished(d, "Uraby", 0);
        banished(d, "Kabazauls", 0);
        banished(d, "Beaver Warrior", 0);
        banished(d, "Uraby", 1);
        assertEquals(2000, d.atk(t));
    }

    @Test
    void giantKozakyDiesWithoutKozakyAndBurnsItsController() {
        RealDuel d = new RealDuel();
        CardInstance kozaky = d.monster("Kozaky", 0);                      // 400
        CardInstance giant = d.monster("Giant Kozaky", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 1);              // 1200
        d.toBattle(2);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, giant));
        attack(d, 1, beaver, kozaky);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, kozaky));
        assertEquals(ZoneType.GRAVEYARD, zone(d, giant));
        assertEquals(8000 - 800 - 2500, d.lp(0));
    }

    @Test
    void doitsuGivesSoitsu2500() {
        RealDuel d = new RealDuel();
        CardInstance soitsu = d.monster("Soitsu", 0);
        CardInstance doitsu = d.monster("Doitsu", 0);
        int base = d.atk(soitsu);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, doitsu, "union_equip", soitsu);
        d.settle();
        assertEquals(base + 2500, d.atk(soitsu));
        assertFalse(d.canUse(0, doitsu), "une fois par tour (équiper ou retirer)");
    }

    @Test
    void ailinLetsLeiLeiChangePositionOncePerTurn() {
        RealDuel d = new RealDuel();
        CardInstance lei = d.monster("Indomitable Fighter Lei Lei", 0);
        CardInstance ailin = d.monster("Protective Soul Ailin", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, ailin, "union_equip", lei);
        d.settle();
        d.activate(0, ailin, "goblin_position");
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, lei).position());
        assertTrue(d.offer(0, ailin, "goblin_position").isEmpty());
    }

    @Test
    void desFrogSummonsOneFrogPerTadpole() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        d.grave("T.A.D.P.O.L.E.", 0);
        d.grave("T.A.D.P.O.L.E.", 0);
        CardInstance f1 = d.deck("Des Frog", 0), f2 = d.deck("Des Frog", 0), f3 = d.hand("Des Frog", 0);
        CardInstance tribute = d.monster("Beaver Warrior", 0);
        CardInstance frog = d.hand("Des Frog", 0);
        d.ok(0, new Action.NormalSummon(frog.uid, List.of(tribute.uid)));
        PgdBatchDTest.fire(d, frog, "frogs");
        d.passAll();
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(2, q.max(), "autant que de T.A.D.P.O.L.E.");
        assertTrue(q.candidates().containsAll(List.of(f1.uid, f2.uid, f3.uid)));
        d.ok(0, new Action.Select(List.of(f1.uid, f3.uid)));
        d.settle();
        assertEquals(3, d.e.state().player(0).monsters().stream().filter(c -> c.data.name().equals("Des Frog")).count());
    }

    @Test
    void desFrogNeedsATributeSummon() {
        RealDuel d = new RealDuel();
        d.grave("T.A.D.P.O.L.E.", 0);
        d.deck("Des Frog", 0);
        CardInstance frog = d.hand("Des Frog", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.e.state().moveCard(frog, ZoneType.MONSTER_ZONE, 0, 0);
        now(d, frog).setPosition(BattlePosition.FACE_UP_ATTACK);
        neverTriggers(d, frog);
    }

    @Test
    void tadpoleSearchesEveryTadpole() {
        RealDuel d = new RealDuel();
        CardInstance tad = d.monster("T.A.D.P.O.L.E.", 0);
        CardInstance a = d.deck("T.A.D.P.O.L.E.", 0), b = d.deck("T.A.D.P.O.L.E.", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        int hand = d.handSize(0);
        attack(d, 1, beaver, tad);
        PgdBatchDTest.fire(d, tad, "tadpoles");
        d.passAll();
        d.ok(0, new Action.Select(List.of(a.uid, b.uid)));
        d.settle();
        assertEquals(hand + 2, d.handSize(0));
    }

    @Test
    void poisonDrawFrogDrawsOnlyIfItWasFaceUp() {
        RealDuel d = new RealDuel();
        CardInstance frog = d.monster("Poison Draw Frog", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        int hand = d.handSize(0);
        attack(d, 1, beaver, frog);
        PgdBatchDTest.fire(d, frog, "draw");
        d.settle();
        assertEquals(hand + 1, d.handSize(0));

        RealDuel d2 = new RealDuel();
        CardInstance hidden = d2.monster("Poison Draw Frog", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance b2 = d2.monster("Beaver Warrior", 1);
        d2.toBattle(2);
        attack(d2, 1, b2, hidden);
        neverTriggers(d2, hidden);
        assertEquals(ZoneType.GRAVEYARD, zone(d2, hidden));
    }

    @Test
    void uforoidRecruitsAWeakMachine() {
        RealDuel d = new RealDuel();
        CardInstance ufo = d.monster("UFOroid", 0);                        // 1200
        CardInstance patroid = d.deck("Patroid", 0);                       // Machine 1200
        d.deck("Gadget Soldier", 0);                                       // Machine 1800 : trop forte
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        attack(d, 1, gaia, ufo);
        PgdBatchDTest.fire(d, ufo, "recruit");
        d.passAll();
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(List.of(patroid.uid), q.candidates());
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, patroid).position());
    }

    @Test
    void ddmDiscardsASpellToReviveABanishedMonster() {
        RealDuel d = new RealDuel();
        CardInstance ddm = d.monster("D.D.M. - Different Dimension Master", 0);
        CardInstance gone = banished(d, "Gaia The Fierce Knight", 0);
        banished(d, "Gaia The Fierce Knight", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, ddm), "sans Magie à défausser");
        CardInstance spell = d.hand("Power Bond", 0);
        d.activate(0, ddm, "ddm", gone);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gone));
        assertFalse(d.canUse(0, ddm), "une fois par tour");
    }

    @Test
    void patroidLooksAtAFaceDownCardWithoutFlippingIt() {
        RealDuel d = new RealDuel();
        CardInstance patroid = d.monster("Patroid", 0);
        CardInstance trap = d.setCard("Dimension Wall", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, patroid, "patrol", trap);
        d.passAll();
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(0, q.player());
        assertEquals(List.of(trap.uid), q.candidates());
        d.settle();
        assertFalse(now(d, trap).isFaceUp(), "reste face verso");
        assertFalse(d.canUse(0, patroid), "une fois par tour");
    }
}
