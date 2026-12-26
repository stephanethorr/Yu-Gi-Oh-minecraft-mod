package com.ygocraft.core;

import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.Bp01WireKit.turn;
import static org.junit.jupiter.api.Assertions.*;

/** Lot F joué par le protocole : Constellar, Evilswarm, cartes REDU et promos. */
class Bp01WireFTest {
    private static final BattlePosition DOWN = BattlePosition.FACE_DOWN_DEFENSE;

    /** Invocation Normale, déclencheur, choix de la carte {@code pick}, position si demandée. */
    private static void call(Bp01WireKit k, CardInstance c, CardInstance pick) {
        k.normal(c);
        k.trigger(0, c);
        k.pick(0, pick);
        if (k.w.prompt[0].kind() == PromptKind.SELECT) k.option(0, 0);
        k.done();
    }

    private static void searches(String searcher) {
        Bp01WireKit k = turn(1);
        CardInstance s = k.hand(searcher, 0), found = k.deck("Constellar Kaus", 0), spell = k.deck("Constellar Star Chart", 0);
        if (searcher.endsWith("Zubeneschamali")) k.mon("Constellar Kaus", 0);
        k.sync();
        k.send(0, new Action.NormalSummon(s.uid, searcher.endsWith("Zubeneschamali")
                ? List.of(k.w.engine.state().player(0).monsters().getFirst().uid) : List.of(), Action.ANY_ZONE));
        k.trigger(0, s);
        assertTrue(k.question(0).activatable().stream().noneMatch(a -> a.uid() == spell.uid), "monstres seulement");
        k.pick(0, found);
        k.done();
        assertEquals(ZoneType.HAND, k.zone(found));
        assertTrue(k.w.view[1].cards().stream().noneMatch(v -> v.uid() == s.uid && v.hidden()));
    }

    @Test
    void sheratanSearches() { searches("Constellar Sheratan"); }

    @Test
    void zubeneschamaliSearches() { searches("Constellar Zubeneschamali"); }

    @Test
    void aldebaranAlgiediAndVirgoSummonTheirLevelFromTheHand() {
        for (String[] pair : new String[][]{{"Constellar Aldebaran", "Constellar Sheratan"}, {"Constellar Algiedi", "Constellar Kaus"}}) {
            Bp01WireKit k = turn(1);
            CardInstance c = k.hand(pair[0], 0), friend = k.hand(pair[1], 0);
            k.sync();
            call(k, c, friend);
            assertEquals(ZoneType.MONSTER_ZONE, k.zone(friend));
        }
        Bp01WireKit k = turn(1);
        CardInstance virgo = k.hand("Constellar Virgo", 0), friend = k.hand("Constellar Zubeneschamali", 0),
                wrong = k.hand("Constellar Kaus", 0), fodder = k.mon("Beaver Warrior", 0);
        k.sync();
        k.normal(virgo, fodder);
        k.trigger(0, virgo);
        assertTrue(k.question(0).activatable().stream().noneMatch(a -> a.uid() == wrong.uid), "Niveau 5 seulement");
        k.pick(0, friend);
        k.noTrigger(virgo);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, k.now(friend).position());
    }

    @Test
    void nothingIsOfferedWhenTheHandHasNoMatch() {
        Bp01WireKit k = turn(1);
        CardInstance c = k.hand("Constellar Aldebaran", 0);
        k.hand("Constellar Kaus", 0);                          // Niveau 4, pas 3
        k.sync();
        k.normal(c);
        k.noTrigger(c);
    }

    @Test
    void polluxAllowsOneMoreConstellarSummon() {
        Bp01WireKit k = turn(1);
        CardInstance pollux = k.hand("Constellar Pollux", 0), a = k.hand("Constellar Kaus", 0), b = k.hand("Beaver Warrior", 0),
                c = k.hand("Constellar Sheratan", 0);
        k.sync();
        k.normal(pollux);
        k.done();
        k.send(0, new Action.NormalSummon(a.uid, List.of(), Action.ANY_ZONE));
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(a));
        assertFalse(k.w.engine.canNormalSummon(0, k.now(b), List.of(), false));
        assertFalse(k.w.engine.canNormalSummon(0, k.now(c), List.of(), false), "une seule de plus");
    }

    @Test
    void hyadesAndPleiadesDetach() {
        Bp01WireKit k = turn(1);
        CardInstance hyades = k.xyz("Constellar Hyades", 0, "Constellar Sheratan", "Constellar Aldebaran"),
                foe = k.mon("Beaver Warrior", 1);
        k.sync();
        k.act(0, hyades);
        k.pick(0, k.w.engine.state().card(k.question(0).activatable().getFirst().uid()));
        k.done();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, k.now(foe).position());
        assertFalse(k.offered(0, hyades));
    }

    @Test
    void pleiadesIsOfferedInTheOpponentsTurn() {
        Bp01WireKit k = turn(1);
        CardInstance p = k.xyz("Constellar Pleiades", 0, "Constellar Virgo", "Constellar Zubeneschamali");
        CardInstance card = k.set("Mirror Force", 1);
        k.sync();
        k.send(0, new Action.NextPhase());
        k.w.advanceTo(2, "MAIN1");
        k.send(1, new Action.NextPhase());
        if (k.w.prompt[1].kind() == PromptKind.RESPOND) k.send(1, new Action.Pass());
        assertEquals(PromptKind.RESPOND, k.w.prompt[0].kind());
        assertTrue(k.highlighted(0, p).contains(card.uid));
        assertTrue(k.w.seen(0, card.uid).hidden());
        k.act(0, p, card);
        k.pick(0, k.w.engine.state().card(k.question(0).activatable().getFirst().uid()));
        k.done();
        assertEquals(ZoneType.HAND, k.zone(card));
    }

    @Test
    void zahakRevengeTargetsASpecialSummonedBigMonster() {
        Bp01WireKit k = turn(2);
        CardInstance zahak = k.mon("Evilswarm Zahak", 0), skull = k.grave("Summoned Skull", 1), reborn = k.hand("Monster Reborn", 1),
                hole = k.hand("Dark Hole", 1);
        k.mon("Gaia The Fierce Knight", 1);                    // posé, pas Invoqué Spécialement
        k.sync();
        k.act(1, reborn, skull);
        k.done();
        CardInstance breakIt = k.set("Raigeki Break", 1);
        CardInstance fee = k.hand("Beaver Warrior", 1);
        k.sync();
        k.act(1, breakIt, zahak);
        k.pick(1, fee);
        k.trigger(0, zahak, skull);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(skull));
    }

    @Test
    void ketosAndOlanternTributeThemselves() {
        Bp01WireKit k = turn(1);
        CardInstance ketos = k.mon("Evilswarm Ketos", 0), lantern = k.mon("Evilswarm O'lantern", 0);
        CardInstance st = k.set("Mirror Force", 1);
        k.sync();
        assertFalse(k.offered(0, lantern), "aucun monstre face recto adverse");
        CardInstance foe = k.mon("Beaver Warrior", 1);
        k.sync();
        assertEquals(List.of(st.uid), k.highlighted(0, ketos));
        assertEquals(List.of(foe.uid), k.highlighted(0, lantern));
        k.act(0, ketos, st);
        k.done();
        k.act(0, lantern, foe);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(st));
        assertEquals(ZoneType.GRAVEYARD, k.zone(foe));
    }

    @Test
    void mandragoraProcedureWorksOnlyWhenOutnumbered() {
        Bp01WireKit k = turn(1);
        CardInstance m = k.hand("Evilswarm Mandragora", 0);
        k.sync();
        assertFalse(k.w.engine.submit(0, new Action.ProcedureSummon(m.uid, List.of(), Action.ANY_ZONE)).accepted(), "pas plus de monstres en face");
        k.mon("Beaver Warrior", 1);
        k.sync();
        assertTrue(k.procedure(0, m));
        assertFalse(k.procedure(1, m), "marqueur de la main : au propriétaire seul");
        k.send(0, new Action.ProcedureSummon(m.uid, List.of(), Action.ANY_ZONE));
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(m));
    }

    @Test
    void hraesvelgFlipTargetsFaceUpOpposingCards() {
        Bp01WireKit k = turn(3);
        CardInstance h = k.mon("Evilswarm Hraesvelg", 0, DOWN), foe = k.mon("Beaver Warrior", 1), hidden = k.set("Mirror Force", 1);
        k.sync();
        k.send(0, new Action.FlipSummon(h.uid));
        assertEquals(PromptKind.TRIGGER, k.w.prompt[0].kind());
        assertEquals(List.of(foe.uid), k.highlighted(0, h));
        k.act(0, h, foe);
        k.done();
        assertEquals(ZoneType.HAND, k.zone(foe));
    }

    @Test
    void nightmareFlipsTheOpponentsSpecialSummon() {
        Bp01WireKit k = turn(2);
        CardInstance n = k.xyz("Evilswarm Nightmare", 0, "Evilswarm Ketos", "Evilswarm Zahak");
        CardInstance g = k.grave("Beaver Warrior", 1), reborn = k.hand("Monster Reborn", 1);
        k.sync();
        k.act(1, reborn, g);
        k.option(1, 0);
        k.trigger(0, n);
        k.pick(0, k.w.engine.state().card(k.question(0).activatable().getFirst().uid()));
        k.done();
        assertEquals(DOWN, k.now(g).position());
    }

    @Test
    void bahamutStealsAfterDetachAndDiscard() {
        Bp01WireKit k = turn(1);
        CardInstance b = k.xyz("Evilswarm Bahamut", 0, "Evilswarm Ketos", "Evilswarm Zahak"), foe = k.mon("Beaver Warrior", 1);
        k.sync();
        assertFalse(k.offered(0, b));
        CardInstance fodder = k.hand("Evilswarm O'lantern", 0);
        k.sync();
        k.act(0, b, foe);
        k.pick(0, k.w.engine.state().card(k.question(0).activatable().getFirst().uid()));
        k.pick(0, fodder);
        k.done();
        assertEquals(0, k.w.seen(1, foe.uid).controller());
    }

    @Test
    void starChartDrawsOnAConstellarXyzSummon() {
        Bp01WireKit k = turn(1);
        CardInstance chart = k.face("Constellar Star Chart", 0), a = k.mon("Constellar Sheratan", 0), b = k.mon("Constellar Aldebaran", 0),
                x = k.extra("Constellar Hyades", 0);
        k.sync();
        int hand = k.w.engine.state().player(0).hand().size();
        k.send(0, new Action.ProcedureSummon(x.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        if (k.w.prompt[0].kind() == PromptKind.SELECT) k.option(0, 0);
        k.trigger(0, chart);
        k.done();
        assertEquals(hand + 1, k.w.engine.state().player(0).hand().size());
    }

    @Test
    void infectionAsksWhichSwarmToShuffleThenToAdd() {
        Bp01WireKit k = turn(1);
        CardInstance trap = k.face("Infestation Infection", 0);
        k.sync();
        assertFalse(k.offered(0, trap));
        CardInstance give = k.hand("Evilswarm Ketos", 0), take = k.deck("Evilswarm Zahak", 0);
        k.sync();
        k.act(0, trap);
        k.pick(0, give);
        k.pick(0, take);
        k.done();
        assertEquals(ZoneType.HAND, k.zone(take));
        assertFalse(k.offered(0, trap), "une fois par tour");
    }

    @Test
    void kausAsksRaiseOrLowerAndOnlyTwice() {
        Bp01WireKit k = turn(1);
        CardInstance kaus = k.mon("Constellar Kaus", 0), mate = k.mon("Constellar Sheratan", 0);
        k.mon("Beaver Warrior", 0);
        k.sync();
        assertEquals(java.util.Set.of(kaus.uid, mate.uid), java.util.Set.copyOf(k.highlighted(0, kaus)));
        for (int i = 0; i < 2; i++) {
            k.act(0, kaus, mate);
            k.option(0, 0);
            k.done();
        }
        assertEquals(5, k.w.seen(1, mate.uid).level());
        assertFalse(k.offered(0, kaus));
    }

    @Test
    void swordBreakerDeclaresATypeAndDestroysIt() {
        Bp01WireKit k = turn(3);
        CardInstance s = k.xyz("Sword Breaker", 0, "Summoned Skull", "Summoned Skull"), foe = k.mon("Beaver Warrior", 1);
        k.sync();
        k.act(0, s);
        k.pick(0, k.w.engine.state().card(k.question(0).activatable().getFirst().uid()));
        var p = k.question(0);
        int warrior = -1, beast = -1;
        for (int i = 0; i < p.activatable().size(); i++)
            if (p.activatable().get(i).effectKey().equals("opt:ygocraft.race.beast_warrior")) beast = i;
        assertTrue(beast >= 0, p.toString());
        k.option(0, beast);
        k.done();
        k.battle(3);
        k.attack(s, foe);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(foe));
    }

    @Test
    void uniflorNeedsOnlyBeastsInGraveyardAndPicksFromHandOrGraveyard() {
        Bp01WireKit k = turn(1);
        CardInstance u = k.mon("Uniflora, Mystical Beast of the Forest", 0), bad = k.grave("Summoned Skull", 0),
                beast = k.grave("Des Koala", 0);
        k.sync();
        assertFalse(k.offered(0, u));
        k.w.engine.state().moveCard(bad, ZoneType.BANISHED, 0, -1);
        CardInstance inHand = k.hand("Des Koala", 0);
        k.sync();
        k.act(0, u);
        var p = k.question(0);
        assertEquals(java.util.Set.of(beast.uid, inHand.uid), p.activatable().stream().map(a -> a.uid()).collect(java.util.stream.Collectors.toSet()));
        k.pick(0, beast);
        if (k.w.prompt[0].kind() == PromptKind.SELECT) k.option(0, 0);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(beast));
    }

    @Test
    void infernityGeneralIsOfferedFromTheGraveyardWithAnEmptyHand() {
        Bp01WireKit k = turn(1);
        CardInstance g = k.grave("Infernity General", 0), a = k.grave("Infernity Beetle", 0), b = k.grave("Infernity Necromancer", 0);
        CardInstance inHand = k.hand("Infernity General", 0);
        k.sync();
        assertFalse(k.offered(0, g), "main non vide");
        assertFalse(k.offered(0, inHand), "pas depuis la main");
        k.w.engine.state().moveCard(inHand, ZoneType.BANISHED, 0, -1);
        k.sync();
        assertEquals(java.util.Set.of(a.uid, b.uid), java.util.Set.copyOf(k.highlighted(0, g)));
        k.act(0, g, a, b);
        while (k.pass().kind() == PromptKind.SELECT) k.option(0, 0);
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(a));
        assertEquals(ZoneType.BANISHED, k.zone(g));
    }

    @Test
    void imairukaDrawsWhenItMillsAWaterMonster() {
        Bp01WireKit k = turn(2);
        CardInstance i = k.mon("Imairuka", 0), hole = k.hand("Dark Hole", 1), water = k.top("7 Colored Fish", 0),
                next = k.deck("Beaver Warrior", 0);
        k.sync();
        int hand = k.w.engine.state().player(0).hand().size();
        k.act(1, hole);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(water));
        assertEquals(hand + 1, k.w.engine.state().player(0).hand().size());
    }

    @Test
    void gustavMaxInflicts2000() {
        Bp01WireKit k = turn(1);
        CardInstance g = k.xyz("Superdreadnought Rail Cannon Gustav Max", 0, "Summoned Skull", "Summoned Skull");
        k.sync();
        k.act(0, g);
        k.pick(0, k.w.engine.state().card(k.question(0).activatable().getFirst().uid()));
        k.done();
        assertEquals(6000, k.lp(1));
        assertFalse(k.offered(0, g));
    }

    @Test
    void dustKnightFlipSendsAnEarthMonster() {
        Bp01WireKit k = turn(1);
        CardInstance d = k.mon("Dust Knight", 0, DOWN), earth = k.deck("Gaia The Fierce Knight", 0), dark = k.deck("Summoned Skull", 0);
        k.sync();
        k.send(0, new Action.FlipSummon(d.uid));
        var p = k.question(0);
        assertTrue(p.activatable().stream().noneMatch(a -> a.uid() == dark.uid));
        k.pick(0, earth);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(earth));
    }
}
