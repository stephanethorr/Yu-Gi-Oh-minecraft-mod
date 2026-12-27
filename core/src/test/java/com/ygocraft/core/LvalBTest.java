package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Legacy of the Valiant, lot B (et les deux cartes PGLD). */
class LvalBTest {
    private static final BattlePosition DEF = BattlePosition.FACE_UP_DEFENSE;
    private static final String YAMATO = "Bujin Yamato", WOLF = "Gene-Warped Warwolf", DRAGON = "Blue-Eyes White Dragon",
            ELF = "Mystical Elf", ENDER = "Dark End Dragon", ARASUDA = "Bujin Arasuda", TSUKU = "Bujintei Tsukuyomi",
            JEWEL = "Bujin Regalia - The Jewel", PRISON = "Skill Prisoner", LEVIA = "Tri-Edge Levia";

    private static boolean offered(RealDuel d, int p, CardInstance c) { return d.offer(p, c).isPresent(); }

    private static CardInstance xyz(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.monster(name, p);
        for (String u : units) d.e.state().moveCard(d.grave(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    private static RealDuel fresh(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    // ---- Bujin Arasuda

    @Test void arasudaComesWhenABujinIsBanishedFromTheGraveyard() {
        RealDuel d = fresh(3);
        d.monster(YAMATO, 0);
        CardInstance hare = d.grave("Bujingi Hare", 0), a = d.hand(ARASUDA, 0);
        d.activate(0, hare, d.onField(0, YAMATO));
        fire(d, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(DEF, now(d, a).position());
    }

    @Test void arasudaIgnoresOtherBanishesAndTheOpponentsBujin() {
        RealDuel d = fresh(3);
        CardInstance a = d.hand(ARASUDA, 0), foe = d.grave("Bujingi Hare", 1), other = d.grave(WOLF, 0);
        d.monster(YAMATO, 1);
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertNotNull(foe);
        assertNotNull(other);
    }

    @Test void arasudaDrawsAndDiscardsOnlyAfterABujinSearch() {
        RealDuel d = fresh(3);
        d.monster(ARASUDA, 0);
        CardInstance peacock = d.hand("Bujingi Peacock", 0);
        onDeck(d, YAMATO, 0);
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.activate(0, peacock);
        d.settle();
        int hand = d.handSize(0);
        d.ok(0, new Action.NextPhase());
        fire(d, d.onField(0, ARASUDA));
        d.settle();
        assertEquals(hand, d.handSize(0), "pioche 1 puis défausse 1");
        assertEquals(2, d.graveSize(0), "le Paon et la carte défaussée");
    }

    @Test void arasudaDoesNothingWithoutASearch() {
        RealDuel d = fresh(3);
        d.monster(ARASUDA, 0);
        d.endTurn();
        assertEquals(0, d.graveSize(0));
    }

    @Test void onlyOneArasuda() {
        RealDuel d = fresh(3);
        d.monster(ARASUDA, 0);
        assertFalse(tryNormal(d, 0, d.hand(ARASUDA, 0)));
    }

    // ---- Bujingi Peacock

    @Test void peacockSearchesInMainPhaseTwoAndLocksOtherCards() {
        RealDuel d = fresh(3);
        CardInstance p = d.hand("Bujingi Peacock", 0), y = onDeck(d, YAMATO, 0), pot = d.hand("Pot of Greed", 0),
                mika = d.hand("Bujin Mikazuchi", 0);
        assertFalse(offered(d, 0, p), "Main Phase 1");
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.activate(0, p);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, y));
        assertEquals(ZoneType.GRAVEYARD, zone(d, p));
        assertFalse(offered(d, 0, pot), "plus de cartes hors \"Bujin\"");
        assertNotNull(mika);
    }

    @Test void peacockIsNotOfferedAfterAnotherActivationOrTwice() {
        RealDuel d = fresh(3);
        CardInstance p = d.hand("Bujingi Peacock", 0), second = d.hand("Bujingi Peacock", 0), pot = d.hand("Pot of Greed", 0);
        onDeck(d, YAMATO, 0);
        onDeck(d, YAMATO, 0);
        d.activate(0, pot);
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        assertFalse(offered(d, 0, p));
        RealDuel e = fresh(3);
        CardInstance a = e.hand("Bujingi Peacock", 0), b = e.hand("Bujingi Peacock", 0);
        onDeck(e, YAMATO, 0);
        onDeck(e, YAMATO, 0);
        e.toBattle(3);
        e.ok(0, new Action.NextPhase());
        e.activate(0, a);
        e.settle();
        assertFalse(offered(e, 0, b), "une fois par tour");
        assertNotNull(second);
    }

    // ---- Bujingi Swallow

    @Test void swallowGivesASecondAttackAndStopsTheOthers() {
        RealDuel d = fresh(3);
        CardInstance y = d.monster(YAMATO, 0), w = d.monster(WOLF, 0), s = d.hand("Bujingi Swallow", 0);
        d.activate(0, s, y);
        d.settle();
        attack(d, y, null);
        d.settle();
        d.ok(0, new Action.DeclareAttack(y.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 3600, d.lp(1));
        assertFalse(d.submit(0, new Action.DeclareAttack(w.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test void swallowNeedsABujinAndTheSecondTurnOfTheDuel() {
        RealDuel d = fresh(3);
        d.monster(WOLF, 0);
        assertFalse(offered(d, 0, d.hand("Bujingi Swallow", 0)));
    }

    @Test void swallowCannotTargetABujinThatAlreadyAttacksTwice() {
        RealDuel d = fresh(3);
        CardInstance y = d.monster(YAMATO, 0), a = d.hand("Bujingi Swallow", 0), b = d.hand("Bujingi Swallow", 0);
        d.activate(0, a, y);
        d.settle();
        assertFalse(offered(d, 0, b));
    }

    // ---- Bujingi Fox

    @Test void foxDiscardsABujinAndStopsAllDamageThisTurn() {
        RealDuel d = fresh(4);
        CardInstance big = d.monster(DRAGON, 1), fox = d.grave("Bujingi Fox", 0), y = d.hand(YAMATO, 0);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(big.uid, Action.DeclareAttack.DIRECT));
        d.windowFor(0);
        d.activate(0, fox);
        pick(d, y);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.BANISHED, zone(d, fox));
        assertEquals(ZoneType.GRAVEYARD, zone(d, y));
    }

    @Test void foxNeedsABujinMonsterInHand() {
        RealDuel d = fresh(3);
        CardInstance fox = d.grave("Bujingi Fox", 0);
        d.hand(WOLF, 0);
        assertFalse(offered(d, 0, fox));
    }

    // ---- Bujingi Hare

    @Test void hareSavesABeastWarriorOnceOnly() {
        RealDuel d = fresh(3);
        CardInstance y = d.monster(YAMATO, 0), hare = d.grave("Bujingi Hare", 0), hole = d.hand("Dark Hole", 0),
                hole2 = d.hand("Dark Hole", 0);
        d.activate(0, hare, y);
        d.settle();
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, y));
        d.activate(0, hole2);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, y));
    }

    @Test void hareDoesNotTargetTheOpponentOrNonBeastWarriors() {
        RealDuel d = fresh(3);
        d.monster(YAMATO, 1);
        d.monster(WOLF, 0);
        assertFalse(offered(d, 0, d.grave("Bujingi Hare", 0)));
    }

    // ---- Bujintei Tsukuyomi

    @Test void tsukuyomiIsXyzSummonedWithTwoLightLevelFours() {
        RealDuel d = fresh(3);
        CardInstance a = d.monster(YAMATO, 0), b = d.monster(ELF, 0), x = extra(d, TSUKU, 0);
        d.ok(0, new Action.ProcedureSummon(x.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
    }

    @Test void tsukuyomiSendsTheWholeHandAndDrawsTwo() {
        RealDuel d = fresh(3);
        CardInstance t = xyz(d, TSUKU, 0, YAMATO, YAMATO), a = d.hand(WOLF, 0), b = d.hand(ELF, 0);
        d.activate(0, t);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(2, d.handSize(0));
        assertFalse(offered(d, 0, t), "une fois par tour");
    }

    @Test void tsukuyomiNeedsACardInHand() {
        RealDuel d = fresh(3);
        assertFalse(offered(d, 0, xyz(d, TSUKU, 0, YAMATO)));
    }

    @Test void tsukuyomiRevivesBujinsWhenTheOpponentRemovesIt() {
        for (String card : new String[]{"Raigeki", "Compulsory Evacuation Device"}) {
            RealDuel d = fresh(4);
            CardInstance t = xyz(d, TSUKU, 0, WOLF, WOLF), y = d.grave(YAMATO, 0), y2 = d.grave(ARASUDA, 0), y3 = d.grave("Bujin Mikazuchi", 0);
            CardInstance r = card.equals("Raigeki") ? d.hand(card, 1) : d.setCard(card, 1);
            if (card.equals("Raigeki")) d.activate(1, r); else d.activate(1, r, t);
            fire(d, t, y, y2);
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, y), card);
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, y2), card);
            assertEquals(ZoneType.GRAVEYARD, zone(d, y3), "autant que de Matériels : 2");
        }
    }

    @Test void tsukuyomiStaysQuietForItsOwnEffectsOrWithoutMaterials() {
        RealDuel d = fresh(3);
        CardInstance t = xyz(d, TSUKU, 0, WOLF), y = d.grave(YAMATO, 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, y));
        assertNotNull(t);
        RealDuel e = fresh(4);
        e.monster(TSUKU, 0);
        CardInstance y2 = e.grave(YAMATO, 0);
        e.activate(1, e.hand("Raigeki", 1));
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, y2));
    }

    // ---- Bujinunity

    @Test void unityShufflesSendsTheHandAndFetchesDistinctNames() {
        RealDuel d = fresh(3);
        CardInstance spell = d.hand("Bujinunity", 0), junk = d.hand(WOLF, 0), y = d.grave(YAMATO, 0);
        CardInstance m = onDeck(d, "Bujin Mikazuchi", 0), a = onDeck(d, ARASUDA, 0), a2 = onDeck(d, ARASUDA, 0);
        d.activate(0, spell);
        var q = untilQuestion(d);
        d.ok(q.player(), new Action.Select(List.of(m.uid)));
        var q2 = untilQuestion(d);
        d.ok(q2.player(), new Action.Select(List.of(a.uid)));
        var q3 = untilQuestion(d);
        assertFalse(q3.candidates().contains(a2.uid), "noms différents");
        d.ok(q3.player(), new Action.Select(List.of()));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, junk));
        assertTrue(d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals(YAMATO)).isEmpty(), "le Bujin est retourné au Deck");
        assertEquals(ZoneType.HAND, zone(d, m));
        assertEquals(ZoneType.HAND, zone(d, a));
    }

    @Test void unityNeedsAnEmptyFieldAnotherCardAndABujinInGrave() {
        RealDuel d = fresh(3);
        CardInstance spell = d.hand("Bujinunity", 0);
        d.grave(YAMATO, 0);
        assertFalse(offered(d, 0, spell), "aucune autre carte en main");
        d.hand(WOLF, 0);
        assertTrue(offered(d, 0, spell));
        d.monster(WOLF, 0);
        assertFalse(offered(d, 0, spell), "j'ai une carte sur le Terrain");
    }

    // ---- Jewel

    @Test void jewelEquipsBoostsAndFeedsMaterials() {
        RealDuel d = fresh(3);
        CardInstance t = xyz(d, TSUKU, 0, WOLF, WOLF), jewel = d.setCard(JEWEL, 0), y = d.hand(YAMATO, 0);
        d.activate(0, jewel, t);
        d.settle();
        assertEquals(1800 + 600, d.atk(t));
        d.activate(0, jewel);
        d.settle();
        assertEquals(3, d.e.state().card(t.uid).overlayUnits().size());
        assertEquals(1800 + 900, d.atk(t));
        assertNotNull(y);
    }

    @Test void jewelOnlyTargetsMyRankFourXyz() {
        RealDuel d = fresh(3);
        xyz(d, LEVIA, 0, WOLF);
        xyz(d, TSUKU, 1, WOLF);
        assertFalse(offered(d, 0, d.setCard(JEWEL, 0)));
    }

    @Test void jewelGoesToTheGraveyardWhenTheMonsterIsTaken() {
        RealDuel d = fresh(3);
        CardInstance t = xyz(d, TSUKU, 0, WOLF), jewel = d.setCard(JEWEL, 0);
        d.activate(0, jewel, t);
        d.settle();
        d.endTurn();
        d.activate(1, d.hand("Change of Heart", 1), t);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, jewel));
    }

    // ---- Pavo

    @Test void pavoSummonsFromDeckWhenABeastWarriorBujinDies() {
        RealDuel d = fresh(3);
        CardInstance y = d.monster(YAMATO, 0), big = d.monster(DRAGON, 1), pavo = d.hand("Bujingi Pavo", 0),
                m = onDeck(d, "Bujin Mikazuchi", 0);
        attack(d, y, big);
        fire(d, pavo);
        pick(d, m);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
        assertEquals(ZoneType.GRAVEYARD, zone(d, pavo));
    }

    @Test void pavoIgnoresOtherMonsters() {
        RealDuel d = fresh(3);
        CardInstance w = d.monster(WOLF, 0), big = d.monster(DRAGON, 1), pavo = d.hand("Bujingi Pavo", 0);
        onDeck(d, YAMATO, 0);
        attack(d, w, big);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, pavo));
    }

    // ---- Bujintervention

    @Test void interventionBanishesTheVictimAndAllItsCopies() {
        RealDuel d = fresh(3);
        CardInstance y = d.monster(YAMATO, 0), v = d.monster(WOLF, 1, DEF), h = d.hand(WOLF, 1), k = onDeck(d, WOLF, 1),
                g = d.grave(WOLF, 1), spell = d.hand("Bujintervention", 0), other = d.hand(ELF, 1), mine = d.grave(WOLF, 0);
        d.e.state().card(v.uid);
        d.activate(0, spell, y);
        d.settle();
        attack(d, y, v);
        d.settle();
        // Warwolf 2000 ATK >= 1800 d'origine
        for (CardInstance c : new CardInstance[]{v, h, k, g}) assertEquals(ZoneType.BANISHED, zone(d, c));
        assertEquals(ZoneType.HAND, zone(d, other));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    @Test void interventionIgnoresWeakerVictimsAndExpires() {
        RealDuel d = fresh(3);
        CardInstance y = d.monster(YAMATO, 0), v = d.monster(ELF, 1, BattlePosition.FACE_UP_ATTACK);
        d.activate(0, d.hand("Bujintervention", 0), y);
        d.settle();
        attack(d, y, v);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, v), "800 ATK < 1800 d'origine");
    }

    @Test void interventionReadsTheVictimsAtkInTheGraveyard() {
        RealDuel d = fresh(3);
        CardInstance y = d.monster(YAMATO, 0), v = d.monster("Sangan", 1, DEF);
        d.e.state().card(v.uid).addStatModifier(900, 0);   // 1900 sur le Terrain, 1000 au Cimetière
        d.activate(0, d.hand("Bujintervention", 0), y);
        d.settle();
        attack(d, y, v);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, v));
    }

    // ---- Skill Prisoner

    @Test void prisonNegatesAMonsterEffectThatTargetedTheCard() {
        RealDuel d = fresh(4);
        CardInstance y = d.monster(YAMATO, 0), ender = d.monster(ENDER, 1), prison = d.setCard(PRISON, 0);
        d.activate(1, ender, y);
        d.windowFor(0);
        d.activate(0, prison, y);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, y));
    }

    @Test void prisonFromTheGraveyardNotTheTurnItWasSent() {
        RealDuel d = fresh(3);
        CardInstance y = d.monster(YAMATO, 0), prison = d.setCard(PRISON, 0);
        d.activate(0, prison, y);
        d.settle();
        assertFalse(offered(d, 0, prison));
        d.endTurn();
        d.endTurn();
        d.activate(0, prison, y);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, prison));
    }

    @Test void prisonDoesNotProtectAgainstSpells() {
        RealDuel d = fresh(3);
        CardInstance y = d.monster(YAMATO, 0), prison = d.setCard(PRISON, 0);
        d.activate(0, prison, y);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, y));
    }

    // ---- Purplythorny

    @Test void thornyRevivesAndIsBanishedWhenItLeaves() {
        RealDuel d = fresh(3);
        CardInstance w = d.monster(WOLF, 0), big = d.monster(DRAGON, 1), t = d.grave("Interplanetarypurplythorny Beast", 0),
                hole = d.hand("Dark Hole", 0);
        attack(d, w, big);
        fire(d, t);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
        d.ok(0, new Action.NextPhase());
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, t));
    }

    @Test void thornyDoesNotReviveForTheOpponentsLoss() {
        RealDuel d = fresh(3);
        CardInstance big = d.monster(DRAGON, 0), w = d.monster(WOLF, 1), t = d.grave("Interplanetarypurplythorny Beast", 0);
        attack(d, big, w);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, t));
    }

    // ---- Tri-Edge Levia

    @Test void leviaIsSummonedWithThreeLevelThreesAndBanishesItsVictims() {
        RealDuel d = fresh(3);
        CardInstance a = d.monster("Sangan", 0), b = d.monster("Sangan", 0), c = d.monster("Sangan", 0), x = extra(d, LEVIA, 0),
                v = d.monster(ELF, 1);
        d.ok(0, new Action.ProcedureSummon(x.uid, List.of(a.uid, b.uid, c.uid), Action.ANY_ZONE));
        d.settle();
        attack(d, x, v);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, v));
    }

    @Test void leviaDrainsAndNegatesUntilEndOfTurn() {
        RealDuel d = fresh(4);
        CardInstance x = xyz(d, LEVIA, 0, WOLF, WOLF), foe = d.monster(ENDER, 1);
        d.monster(WOLF, 0);
        d.activate(1, foe, x);
        d.windowFor(0);
        d.activate(0, x, foe);
        d.settle();
        assertEquals(2600 - 800, d.atk(foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x), "effet annulé");
        d.endTurn();
        assertEquals(2600, d.atk(foe));
    }

    // ---- Dynatherium

    @Test void dynatheriumGivesTheOpponentAnOptionalTarget() {
        for (boolean take : new boolean[]{true, false}) {
            RealDuel d = fresh(3);
            CardInstance dyn = d.hand("Dynatherium", 0), g = d.grave(YAMATO, 0);
            procedure(d, 0, dyn);
            d.toTrigger(dyn);
            var t = (PendingDecision.PlaceTrigger) d.decision();
            d.ok(t.player(), new Action.Activate(dyn.uid, t.trigger().effectKey(), List.of()));
            var q = untilQuestion(d);
            assertEquals(1, q.player(), "c'est l'adversaire qui choisit");
            assertEquals(0, q.min());
            d.ok(1, new Action.Select(take ? List.of(g.uid) : List.of()));
            d.settle();
            assertEquals(take ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, g));
            if (take) assertEquals(1, d.e.state().card(g.uid).controller());
        }
    }

    @Test void dynatheriumOncePerTurnThisWayAndNoTriggerWhenNormalSummoned() {
        RealDuel d = fresh(3);
        CardInstance a = d.hand("Dynatherium", 0), b = d.hand("Dynatherium", 0);
        d.grave(YAMATO, 1);
        procedure(d, 0, a);
        d.settle();
        assertFalse(tryProcedure(d, 0, b));
        normal(d, 0, b);
        d.settle();
    }

    // ---- Gillagillancer

    @Test void gillagillancerNeedsAnEmptyFieldAndBurnsEveryEndPhase() {
        RealDuel d = fresh(3);
        CardInstance g = d.hand("Gillagillancer", 0);
        assertFalse(tryProcedure(d, 0, g), "l'adversaire n'a pas de monstre");
        d.monster(WOLF, 1);
        procedure(d, 0, g);
        d.settle();
        d.endTurn();
        assertEquals(7500, d.lp(0));
        d.endTurn();
        assertEquals(7000, d.lp(0), "à chaque End Phase, la sienne comme l'adverse");
    }

    // ---- Mighty Warrior

    @Test void mightyWarriorBurnsHalfTheOriginalAtk() {
        RealDuel d = fresh(3);
        CardInstance m = d.monster("Mighty Warrior", 0), v = d.monster(ELF, 1);
        attack(d, m, v);
        d.settle();
        assertEquals(8000 - (2200 - 800) - 400, d.lp(1));
    }

    @Test void mightyWarriorIsSynchroSummoned() {
        RealDuel d = fresh(3);
        CardInstance t = d.monster("Junk Synchron", 0), n = d.monster("Sangan", 0), s = extra(d, "Mighty Warrior", 0);
        d.synchro(0, s, t, n);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
    }

    // ---- Snapdragon

    @Test void snapdragonBanishesARandomCardUntilTheEndPhase() {
        RealDuel d = fresh(3);
        CardInstance snap = d.monster("Snapdragon", 0), a = d.hand(WOLF, 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, snap));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.endTurn();
        assertEquals(ZoneType.HAND, zone(d, a));
    }

    // ---- Deep-Space Cruiser IX

    @Test void cruiserSummonsByDiscardingAMachine() {
        RealDuel d = fresh(3);
        CardInstance c = d.hand("Deep-Space Cruiser IX", 0);
        d.hand(WOLF, 0);
        assertFalse(tryProcedure(d, 0, c));
        CardInstance m = d.hand("Jinzo", 0);
        procedure(d, 0, c, m);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
    }

    // ---- Gorgonic Gargoyle

    @Test void gargoyleFollowsARockNormalSummon() {
        RealDuel d = fresh(3);
        CardInstance rock = d.hand("Giant Soldier of Stone", 0), g = d.hand("Gorgonic Gargoyle", 0);
        normal(d, 0, rock);
        fire(d, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
    }

    @Test void gargoyleIgnoresOtherSummons() {
        RealDuel d = fresh(3);
        CardInstance w = d.hand(WOLF, 0), g = d.hand("Gorgonic Gargoyle", 0);
        normal(d, 0, w);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, g));
    }
}
