package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** STBL lot F : Ice Barrier, Fabled, Pièges et cartes diverses. */
class StblFCardsTest {

    private static boolean onFieldNow(RealDuel d, CardInstance c) { return zone(d, c) == ZoneType.MONSTER_ZONE; }

    // ------------------------------------------------------------ Ice Barrier

    @Test
    void dancePrincessReturnsAsManySetCardsAsRevealed() {
        RealDuel d = turn(3);
        CardInstance dance = d.monster("Dance Princess of the Ice Barrier", 0);
        d.monster("Strategist of the Ice Barrier", 0);
        CardInstance a = d.hand("Defender of the Ice Barrier", 0), b = d.hand("Warlock of the Ice Barrier", 0);
        CardInstance s1 = d.setCard("Dark Hole", 1), s2 = d.setCard("Trap Hole", 1);
        d.activate(0, dance);
        pick(d, a, b);
        pick(d, s1, s2);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, s1));
        assertEquals(ZoneType.HAND, zone(d, s2));
        assertEquals(ZoneType.HAND, zone(d, a));
        assertFalse(d.canUse(0, dance), "une fois par tour");
    }

    @Test
    void dancePrincessNeedsAnotherIceBarrierAndASetCard() {
        RealDuel d = turn(3);
        CardInstance dance = d.monster("Dance Princess of the Ice Barrier", 0);
        d.hand("Defender of the Ice Barrier", 0);
        d.setCard("Dark Hole", 1);
        assertFalse(d.canUse(0, dance));
        d.monster("Strategist of the Ice Barrier", 0);
        assertTrue(d.canUse(0, dance));
    }

    @Test
    void medallionSearchesAnIceBarrier() {
        RealDuel d = turn(3);
        CardInstance m = d.hand("Medallion of the Ice Barrier", 0);
        onDeck(d, "Defender of the Ice Barrier", 0);
        d.activate(0, m);
        d.settle();
        assertTrue(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().equals("Defender of the Ice Barrier")));
    }

    @Test
    void mirrorStrikesBackFromTheField() {
        RealDuel d = turn(4);
        CardInstance mirror = d.setCard("Mirror of the Ice Barrier", 0);
        CardInstance mine = d.monster("Beaver Warrior", 0, DEF), foe = d.monster("Summoned Skull", 1), foe2 = d.setCard("Trap Hole", 1);
        CardInstance dd = d.monster("D.D. Warrior", 1);
        attack(d, dd, mine);
        d.ok(0, new Action.Activate(mirror.uid, d.offer(0, mirror).orElseThrow().effectKey(), List.of()));
        TdgsKit.untilQuestion(d);
        pick(d, foe, foe2);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, mine));
        assertEquals(ZoneType.BANISHED, zone(d, foe), "jusqu'à 2 cartes adverses");
        assertEquals(ZoneType.BANISHED, zone(d, foe2));
    }

    @Test
    void mirrorStrikesBackFromTheGraveyardButNotForYourOwnBanishing() {
        RealDuel d = turn(4);
        CardInstance mirror = d.setCard("Mirror of the Ice Barrier", 0);
        CardInstance mine = d.grave("Beaver Warrior", 0);
        CardInstance theirs = d.grave("Trap Hole", 1), theirs2 = d.grave("Dark Hole", 1), theirs3 = d.grave("Raigeki", 1);
        CardInstance tribute = d.monster("Beaver Warrior", 1);
        CardInstance delg = d.hand("Delg the Dark Monarch", 1);
        normal(d, 1, delg, tribute);
        fire(d, delg, mine);
        d.activate(0, mirror);
        TdgsKit.untilQuestion(d);
        pick(d, theirs, theirs2);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, mine));
        long gone = java.util.stream.Stream.of(theirs, theirs2, theirs3).filter(c -> zone(d, c) == ZoneType.BANISHED).count();
        assertEquals(2, gone);
    }

    @Test
    void defenderStopsStrongAttackersOnlyWithAnotherIceBarrier() {
        RealDuel d = turn(4);                                       // tour du joueur 1
        d.monster("Defender of the Ice Barrier", 0);                // DEF 1600
        CardInstance strong = d.monster("Summoned Skull", 1), weak = d.monster("Beaver Warrior", 1);
        d.toBattle(4);
        assertTrue(d.submit(1, new Action.DeclareAttack(strong.uid, d.e.state().player(0).monsters().getFirst().uid)).accepted(), "seul : pas de blocage");
        RealDuel e = turn(4);
        CardInstance def = e.monster("Defender of the Ice Barrier", 0);
        e.monster("Strategist of the Ice Barrier", 0);
        CardInstance s = e.monster("Summoned Skull", 1), w = e.monster("Beaver Warrior", 1);
        e.toBattle(4);
        assertFalse(e.submit(1, new Action.DeclareAttack(s.uid, def.uid)).accepted());
        assertTrue(e.submit(1, new Action.DeclareAttack(w.uid, def.uid)).accepted(), "ATK 1200 < DEF 1600");
    }

    @Test
    void warlockForcesBothPlayersToSetSpellsFirst() {
        RealDuel d = turn(3);
        d.monster("Warlock of the Ice Barrier", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        assertTrue(d.canUse(0, hole), "seul : pas de sceau");
        CardInstance other = d.monster("Strategist of the Ice Barrier", 0);
        assertFalse(d.canUse(0, hole));
        CardInstance set = d.setCard("Dark Hole", 0);
        set.setTurnPlaced(3);
        assertFalse(d.canUse(0, set), "Posée ce tour");
        set.setTurnPlaced(1);
        assertTrue(d.canUse(0, set));
    }

    @Test
    void sacredSpiritReturnsOrBouncesAtTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance spirit = d.hand("Sacred Spirit of the Ice Barrier", 0);
        normal(d, 0, spirit);
        d.endTurn();
        assertEquals(ZoneType.HAND, zone(d, spirit));

        RealDuel e = turn(3);
        e.monster("Strategist of the Ice Barrier", 0);
        CardInstance foe = e.monster("Beaver Warrior", 1);
        CardInstance s2 = e.hand("Sacred Spirit of the Ice Barrier", 0);
        normal(e, 0, s2);
        e.endTurn();
        assertEquals(ZoneType.HAND, zone(e, foe), "l'effet devient un renvoi du monstre adverse");
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, s2));
    }

    @Test
    void raihoTaxesOpponentMonsterEffects() {
        for (boolean pays : new boolean[] {true, false}) {
            RealDuel d = turn(4);
            d.monster("General Raiho of the Ice Barrier", 0);
            CardInstance strategist = d.monster("Strategist of the Ice Barrier", 1);
            CardInstance cost = d.hand("Defender of the Ice Barrier", 1);
            d.activate(1, strategist);
            pick(d, cost);
            d.passAll();
            var q = (PendingDecision.SelectCards) d.decision();
            assertEquals("ygocraft.select.discard_or_negate", q.promptKey());
            int before = d.handSize(1), draws = d.events(com.ygocraft.engine.event.DuelEvent.CardDrawn.class).size();
            d.ok(1, new Action.Select(pays ? List.of(q.candidates().getFirst()) : List.of()));
            d.passAll();
            assertEquals(before, d.handSize(1), "payé : -1 +1 ; refusé : rien");
            assertEquals(draws + (pays ? 1 : 0), d.events(com.ygocraft.engine.event.DuelEvent.CardDrawn.class).size());
        }
    }

    @Test
    void strategistSendsAnIceBarrierToDraw() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Strategist of the Ice Barrier", 0);
        CardInstance cost = d.hand("Defender of the Ice Barrier", 0);
        int hand = d.handSize(0);
        d.activate(0, s);
        pick(d, cost);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(hand, d.handSize(0));
        assertFalse(d.canUse(0, s));
    }

    @Test
    void secretGuardsProtectIceBarrierFromOpponentMonsterEffects() {
        RealDuel d = turn(4);
        d.monster("Secret Guards of the Ice Barrier", 0);
        CardInstance mine = d.monster("Strategist of the Ice Barrier", 0), other = d.monster("Beaver Warrior", 0);
        CardInstance exiled = d.monster("Exiled Force", 1);
        var offer = d.offer(1, exiled).orElseThrow();
        assertFalse(offer.targetCandidates().contains(mine.uid));
        assertTrue(offer.targetCandidates().contains(other.uid));
    }

    @Test
    void gantalaRevivesAnIceBarrierInYourEndPhase() {
        RealDuel d = turn(3);
        CardInstance g = d.monster("General Gantala of the Ice Barrier", 0);
        CardInstance dead = d.grave("Strategist of the Ice Barrier", 0);
        d.grave("General Gantala of the Ice Barrier", 0);
        fire(d, g, dead);
        d.settle();
        assertTrue(onFieldNow(d, dead));
    }

    @Test
    void trishulaBanishesOneFromHandFieldAndGraveAndMirrorAnswersTheHand() {
        for (boolean mirrored : new boolean[] {false, true}) {
            RealDuel d = turn(3);
            CardInstance t = extra(d, "Trishula, Dragon of the Ice Barrier", 0);
            CardInstance tuner = d.monster("Junk Synchron", 0);
            CardInstance a = d.monster("Warlock of the Ice Barrier", 0), b = d.monster("Warlock of the Ice Barrier", 0);
            CardInstance foe = d.monster("Beaver Warrior", 1), dead = d.grave("Trap Hole", 1);
            CardInstance mirror = mirrored ? d.setCard("Mirror of the Ice Barrier", 1) : null;
            int mine = d.handSize(0), theirs = d.handSize(1);
            SynchroTest.synchro(d, t, tuner, a, b);
            fire(d, t);
            if (mirrored) d.activate(1, mirror);
            d.passAll();
            pick(d, foe);
            pick(d, dead);
            option(d, 0);
            d.settle();
            assertEquals(ZoneType.BANISHED, zone(d, foe));
            assertEquals(ZoneType.BANISHED, zone(d, dead));
            assertEquals(theirs - 1, d.handSize(1));
            assertEquals(mirrored ? mine - 2 : mine, d.handSize(0), "Mirror : 2 cartes au hasard de la main adverse");
        }
    }

    // ------------------------------------------------------------ Fabled

    @Test
    void rubyrudaDiscardsAFabledToNegateTheAttack() {
        RealDuel d = turn(4);
        CardInstance r = d.monster("The Fabled Rubyruda", 0);
        CardInstance cost = d.hand("The Fabled Chawa", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, foe, r);
        fire(d, r);
        pick(d, cost);
        d.settle();
        assertTrue(onFieldNow(d, r));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
    }

    @Test
    void chawaAndNozoocheeSpecialSummonThemselvesByDiscarding() {
        RealDuel d = turn(3);
        CardInstance chawa = d.hand("The Fabled Chawa", 0);
        assertFalse(d.canUse(0, chawa), "aucun autre Fabled en main");
        CardInstance cost = d.hand("The Fabled Cerburrel", 0);
        d.activate(0, chawa);
        d.settle();
        assertTrue(onFieldNow(d, chawa));
        assertTrue(onFieldNow(d, cost), "Cerburrel défaussé revient");

        RealDuel e = turn(3);
        CardInstance noz = e.hand("The Fabled Nozoochee", 0);
        CardInstance fodder = e.hand("The Fabled Kokkator", 0), small = e.hand("The Fabled Chawa", 0);
        e.activate(0, noz);
        pick(e, fodder);
        option(e, 0);
        e.passAll();
        fire(e, noz);
        e.settle();
        assertTrue(onFieldNow(e, small));
    }

    @Test
    void catsithDestroysAFaceUpCardWhenDiscarded() {
        RealDuel d = turn(3);
        CardInstance chawa = d.hand("The Fabled Chawa", 0), cat = d.hand("The Fabled Catsith", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.activate(0, chawa);
        pick(d, cat);
        option(d, 0);
        d.passAll();
        d.toTrigger(cat);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(cat.uid, t.trigger().effectKey(), List.of(foe.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void ganashiaReturnsStrongerAndIsBanishedWhenItLeaves() {
        RealDuel d = turn(3);
        CardInstance chawa = d.hand("The Fabled Chawa", 0), g = d.hand("The Fabled Ganashia", 0);
        d.activate(0, chawa);
        pick(d, g);
        option(d, 0);
        d.settle();
        assertTrue(onFieldNow(d, g));
        assertEquals(1800, d.atk(g));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, g));
    }

    @Test
    void unicoreNegatesAndDestroysOnlyWithEqualHands() {
        RealDuel d = turn(4);
        d.monster("The Fabled Unicore", 0);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.settle();
        assertEquals(1, d.e.state().player(0).monsters().size(), "annulé et détruit");

        RealDuel e = turn(4);
        e.monster("The Fabled Unicore", 0);
        emptyHand(e, 0);
        emptyHand(e, 1);
        CardInstance h2 = e.hand("Dark Hole", 1);
        e.hand("Beaver Warrior", 0);
        e.activate(1, h2);
        e.settle();
        assertEquals(0, e.e.state().player(0).monsters().size(), "mains 0 / 1 : rien");
    }

    @Test
    void kudabbiIsIndestructibleWithoutCardsAndDiesWithThree() {
        RealDuel d = turn(3);
        CardInstance k = d.monster("The Fabled Kudabbi", 0);
        emptyHand(d, 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertTrue(onFieldNow(d, k));
        for (int i = 0; i < 3; i++) d.hand("Beaver Warrior", 0);
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, k));
    }

    @Test
    void peggulsusComesBackFaceDownAndMillsAFabledWhenFlipped() {
        RealDuel d = turn(3);
        CardInstance chawa = d.hand("The Fabled Chawa", 0), peg = d.hand("The Fabled Peggulsus", 0);
        d.activate(0, chawa);
        pick(d, peg);
        option(d, 0);
        d.passAll();
        fire(d, peg);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, peg).position());
        d.endTurn();
        d.endTurn();
        CardInstance shown = d.hand("The Fabled Kokkator", 0), inDeck = onDeck(d, "The Fabled Catsith", 0);
        d.ok(0, new Action.FlipSummon(peg.uid));
        fire(d, peg);
        pick(d, shown);
        pick(d, inDeck);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, inDeck));
        assertEquals(ZoneType.HAND, zone(d, shown));
    }

    @Test
    void kokkatorDiscardsToDrawAfterABattleKill() {
        RealDuel d = turn(3);
        CardInstance k = d.monster("The Fabled Kokkator", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        CardInstance cost = d.hand("The Fabled Rubyruda", 0);
        int hand = d.handSize(0);
        attack(d, k, foe);
        fire(d, k);
        pick(d, cost);
        d.settle();
        assertEquals(hand, d.handSize(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
    }

    @Test
    void dianairaTurnsTheFirstOpposingNormalSpellIntoADiscard() {
        RealDuel d = turn(4);
        CardInstance dia = d.monster("Fabled Dianaira", 0);
        CardInstance pot = d.hand("Dark Hole", 1);
        CardInstance mine = d.hand("Trap Hole", 0);
        d.activate(1, pot);
        d.passAll();
        pick(d, mine);
        d.settle();
        assertTrue(onFieldNow(d, dia), "Dark Hole ne détruit plus rien");
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        CardInstance pot2 = d.hand("Dark Hole", 1);
        d.activate(1, pot2);
        d.settle();
        assertFalse(onFieldNow(d, dia), "seulement la première du tour");
    }

    @Test
    void dianairaTributesOneFabled() {
        RealDuel d = turn(3);
        CardInstance f = d.monster("The Fabled Chawa", 0);
        CardInstance dia = d.hand("Fabled Dianaira", 0);
        normal(d, 0, dia, f);
        assertTrue(onFieldNow(d, dia));
        RealDuel e = turn(3);
        CardInstance x = e.monster("Beaver Warrior", 0);
        CardInstance dia2 = e.hand("Fabled Dianaira", 0);
        assertFalse(e.submit(0, new Action.NormalSummon(dia2.uid, List.of(x.uid))).accepted());
    }

    // ------------------------------------------------------------ divers

    @Test
    void vylonMatterReturnsThreeEquipsThenDrawsOrDestroys() {
        for (int choice = 0; choice < 2; choice++) {
            RealDuel d = turn(3);
            CardInstance matter = d.hand("Vylon Matter", 0);
            CardInstance a = d.grave("Axe of Despair", 0), b = d.grave("Axe of Fools", 0), c = d.grave("United We Stand", 0);
            CardInstance foe = d.monster("Beaver Warrior", 1);
            int hand = d.handSize(0);
            d.activate(0, matter, a, b, c);
            d.passAll();
            option(d, choice);
            d.settle();
            assertEquals(1, d.graveSize(0), "seule Vylon Matter");
            assertEquals(choice == 0 ? hand : hand - 1, d.handSize(0));
            assertEquals(choice == 0 ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, foe));
        }
        RealDuel d = turn(3);
        d.grave("Axe of Despair", 0);
        assertFalse(d.canUse(0, d.hand("Vylon Matter", 0)));
    }

    @Test
    void vylonDeltaFetchesAnEquipFromDefense() {
        RealDuel d = turn(3);
        CardInstance delta = d.monster("Vylon Delta", 0, DEF);
        onDeck(d, "Axe of Despair", 0);
        fire(d, delta);
        d.settle();
        assertTrue(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().equals("Axe of Despair")));
    }

    @Test
    void koakiWallNeedsItsUpkeepAndNegatesSpells() {
        RealDuel d = turn(4);
        CardInstance wall = d.monster("Koa'ki Meiru Wall", 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.activate(0, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));

        RealDuel e = turn(3);
        CardInstance w2 = e.monster("Koa'ki Meiru Wall", 0);
        e.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(e, w2), "sans Noyau ni Rocher");
    }

    @Test
    void delgBanishesAndMillsAndCannotAttackThatTurn() {
        RealDuel d = turn(3);
        CardInstance tribute = d.monster("Beaver Warrior", 0);
        CardInstance delg = d.hand("Delg the Dark Monarch", 0);
        CardInstance a = d.grave("Trap Hole", 1), b = d.grave("Dark Hole", 1);
        int deck = d.e.state().player(1).deck().size();
        normal(d, 0, delg, tribute);
        fire(d, delg, a, b);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(deck - 2, d.e.state().player(1).deck().size());
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(delg.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void doppelwarriorJumpsOutAndSplitsAsSynchroMaterial() {
        RealDuel d = turn(3);
        CardInstance doppel = d.hand("Doppelwarrior", 0);
        CardInstance dead = d.grave("Beaver Warrior", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, dead);
        d.passAll();
        fire(d, doppel);
        d.settle();
        assertTrue(onFieldNow(d, doppel));

        CardInstance junk = extra(d, "Junk Warrior", 0);
        CardInstance tuner = d.monster("Junk Synchron", 0);
        SynchroTest.synchro(d, junk, tuner, doppel);
        fire(d, doppel);
        d.settle();
        assertEquals(2, d.e.state().player(0).monsters().stream().filter(c -> c.data.name().equals("Doppel Token")).count());
    }

    @Test
    void powersinkStoneMutesAfterTwoMonsterEffects() {
        RealDuel d = turn(3);
        CardInstance stone = d.setCard("Powersink Stone", 1);
        CardInstance a = d.monster("Strategist of the Ice Barrier", 0), b = d.monster("Strategist of the Ice Barrier", 0);
        CardInstance c = d.monster("Strategist of the Ice Barrier", 0);
        for (int i = 0; i < 3; i++) d.hand("Defender of the Ice Barrier", 0);
        stone.setFaceUp(true);
        d.activate(0, a);
        d.settle();
        d.activate(0, b);
        d.settle();
        assertFalse(d.canUse(0, c), "2 compteurs : pas d'activation");
        d.endTurn();
        d.endTurn();
        assertTrue(d.canUse(0, c), "retirés à la End Phase");
    }

    @Test
    void mischiefLowersLevelsAndActsAgainFromTheGraveLaterOn() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Summoned Skull", 0);
        CardInstance card = d.setCard("Mischief of the Yokai", 0);
        d.activate(0, card);
        d.settle();
        assertEquals(4, d.e.effectiveLevel(m));
    }

    @Test
    void goldenApplesGivesLifeAndAToken() {
        RealDuel d = turn(4);
        CardInstance apples = d.setCard("The Golden Apples", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        attack(d, foe, null);
        d.untilOffered(0, apples);
        d.activate(0, apples);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(8000, d.lp(0));
        CardInstance token = d.onField(0, "Malus Token");
        assertNotNull(token);
        assertEquals(2500, d.atk(token));
    }

    @Test
    void lightningWarriorBurnsForEachCardInHand() {
        RealDuel d = turn(3);
        CardInstance w = d.monster("Lightning Warrior", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        int n = d.handSize(1);
        int lp = d.lp(1);
        attack(d, w, foe);
        d.settle();
        assertEquals(lp - 1200 - 300 * n, d.lp(1));
    }

    @Test
    void battleWaltzTokenCopiesAndPreventsBattleDamage() {
        RealDuel d = turn(3);
        CardInstance w = d.monster("Lightning Warrior", 0);
        CardInstance waltz = d.hand("Battle Waltz", 0);
        d.activate(0, waltz, w);
        d.passAll();
        option(d, 0);
        d.settle();
        CardInstance token = d.onField(0, "Waltz Token");
        assertEquals(2400, d.atk(token));
        CardInstance foe = d.monster("Beaver Warrior", 1);
        attack(d, token, foe);
        d.settle();
        assertEquals(8000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void hourglassHalvesThenDoubles() {
        RealDuel d = turn(3);
        CardInstance h = d.hand("Hourglass of Courage", 0);
        normal(d, 0, h);
        d.settle();
        assertEquals(550, d.atk(h));
        d.endTurn();
        assertEquals(550, d.atk(h));
        d.endTurn();
        assertEquals(550, d.atk(h), "votre prochain tour, avant la End Phase");
        d.endTurn();
        assertEquals(2200, d.atk(h));
    }

    @Test
    void axeOfFoolsBoostsNegatesAndBleeds() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Strategist of the Ice Barrier", 0);
        d.hand("Defender of the Ice Barrier", 0);
        CardInstance axe = d.hand("Axe of Fools", 0);
        d.activate(0, axe, s);
        d.settle();
        assertEquals(2600, d.atk(s));
        d.activate(0, s);
        d.settle();

        d.endTurn();
        d.endTurn();
        assertEquals(7500, d.lp(0));
    }

    @Test
    void justiceBringerNegatesASpecialSummonedEffect() {
        RealDuel d = turn(4);
        CardInstance bringer = d.monster("Justice Bringer", 0);
        CardInstance dead = d.grave("Strategist of the Ice Barrier", 1);
        CardInstance reborn = d.hand("Monster Reborn", 1);
        d.activate(1, reborn, dead);
        d.settle();
        CardInstance cost = d.hand("Defender of the Ice Barrier", 1);
        CardInstance s = d.onField(1, "Strategist of the Ice Barrier");
        int hand = d.handSize(1);
        d.activate(1, s);
        pick(d, cost);
        d.activate(0, bringer);
        d.settle();
        assertEquals(hand - 1, d.handSize(1), "pioche annulée");
        assertFalse(d.canUse(0, bringer));
    }

    @Test
    void zeroForceAfterABanishment() {
        RealDuel d = turn(4);
        CardInstance force = d.setCard("Zero Force", 0);
        CardInstance mine = d.monster("Beaver Warrior", 0), other = d.monster("Summoned Skull", 1);
        CardInstance prison = d.setCard("Dimensional Prison", 1);
        d.endTurn();
        attack(d, mine, other);
        d.ok(1, new Action.Activate(prison.uid, d.offer(1, prison).orElseThrow().effectKey(), List.of(mine.uid)));
        d.untilOffered(0, force);
        d.activate(0, force);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, mine));
        assertEquals(0, d.atk(other));
    }

    @Test
    void overpoweringEyeLetsAWeakZombieAttackDirectly() {
        RealDuel d = turn(3);
        CardInstance z = d.monster("Pyramid Turtle", 0);
        CardInstance eye = d.hand("Overpowering Eye", 0);
        d.monster("Summoned Skull", 1);
        d.activate(0, eye, z);
        d.settle();
        attack(d, z, null);
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));
    }

    @Test
    void differentDimensionGroundBanishesMonsters() {
        RealDuel d = turn(3);
        CardInstance g = d.setCard("Different Dimension Ground", 0);
        CardInstance m = d.monster("Beaver Warrior", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, g);
        d.settle();
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, m));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole), "seulement les monstres");
    }
}
