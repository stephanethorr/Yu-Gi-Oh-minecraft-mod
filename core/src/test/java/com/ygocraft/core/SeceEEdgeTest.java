package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Cas limites des cartes du lot E de SECE. */
class SeceEEdgeTest {
    private static final BattlePosition SET = BattlePosition.FACE_DOWN_DEFENSE;
    private static final String BIG = "Blue-Eyes White Dragon", ANY = "Beaver Warrior", ANTRA = "Infernoid Antra",
            SEITSEMAS = "Infernoid Seitsemas", FARFA = "Farfa, Malebranche of the Burning Abyss";

    private static void w(RealDuel d, int p) { if (d.decision() instanceof PendingDecision.RespondWindow) d.windowFor(p); }

    private static void stock(RealDuel d) { for (int i = 0; i < 6; i++) { onDeck(d, ANY, 0); onDeck(d, ANY, 1); } }

    @Test void seerDoesNotSaveFromBattle() {
        RealDuel d = turn(4);
        CardInstance v = d.monster(ANTRA, 0);
        CardInstance seer = d.grave("Void Seer", 0);
        CardInstance foe = d.monster(BIG, 1);
        d.toBattle(4);
        attack(d, foe, v);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, v));
        assertEquals(ZoneType.GRAVEYARD, zone(d, seer));
    }

    @Test void expansionTokenOnlyInYourStandbyAndOpponentCannotTargetLowOnes() {
        RealDuel d = turn(3);
        stock(d);
        CardInstance f = field(d, "Void Expansion", 0);
        CardInstance low = d.monster(ANTRA, 0), high = d.monster(SEITSEMAS, 0);
        CardInstance smash = d.hand("Raigeki Break", 1);
        CardInstance set = d.setCard("Raigeki Break", 1);
        d.hand(ANY, 1);
        d.advanceTo(4, Phase.MAIN1);
        assertNull(d.onField(0, "Infernoid Token"), "pas de Jeton en Standby adverse");
        var offered = d.offer(1, set).orElseThrow().targetCandidates();
        assertFalse(offered.contains(low.uid));
        assertTrue(offered.contains(high.uid));
    }

    @Test void launchStaysIdleInTheOpponentStandby() {
        RealDuel d = turn(3);
        stock(d);
        field(d, "Void Launch", 0);
        CardInstance a = onDeck(d, ANTRA, 0);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.DECK, zone(d, a));
    }

    @Test void abyssFaceDownMonsterAlsoDestroys() {
        RealDuel d = turn(3);
        CardInstance f = d.monster(FARFA, 0);
        CardInstance m = d.hand(ANY, 0);
        d.ok(0, new Action.NormalSummon(m.uid, java.util.List.of()));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, f));
    }

    @Test void goodAndEvilCannotBeUsedTheTurnItWasSent() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.hand("Cagna, Malebranche of the Burning Abyss", 0);
        onDeck(d, FARFA, 0);
        CardInstance s = d.hand("Good & Evil in the Burning Abyss", 0);
        d.hand(ANY, 0);
        CardInstance foe = d.monster(ANY, 1);
        d.activate(0, d.setCard("Raigeki Break", 0), foe);
        d.toQuestion();
        pick(d, s);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, s));
        assertFalse(d.offer(0, s).isPresent());
    }

    @Test void playmakerNotOfferedWhenItAttacksItself() {
        RealDuel d = turn(3);
        CardInstance p = d.monster("U.A. Playmaker", 0);
        CardInstance foe = d.monster(ANY, 1);
        d.toBattle(3);
        attack(d, p, foe);
        d.settle();
        assertEquals(2600, d.atk(p));
    }

    @Test void turnoverLetsTheOpponentSummonFromTheirDeckAndOncePerTurn() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.monster("U.A. Goalkeeper", 0);
        d.monster("U.A. Midfielder", 0);
        d.monster(ANY, 1);
        CardInstance x = onDeck(d, "U.A. Playmaker", 0);
        onDeck(d, "U.A. Blockbacker", 0);
        CardInstance theirs = onDeck(d, BIG, 1);
        CardInstance s = d.hand("U.A. Turnover Tactics", 0), s2 = d.hand("U.A. Turnover Tactics", 0);
        d.activate(0, s);
        for (int i = 0; i < 20; i++) {
            d.passAll();
            if (!(d.decision() instanceof PendingDecision.SelectCards q)) break;
            var want = q.candidates().stream().filter(u -> u == x.uid || u == theirs.uid).toList();
            if (q.promptKey().endsWith("position")) option(d, 0);
            else d.ok(q.player(), new Action.Select(want.subList(0, Math.min(want.size(), q.max()))));
        }
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, theirs));
        assertFalse(d.canUse(0, s2), "1 seule activation par tour");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(x.uid, theirs.uid)).accepted(), "ne peut pas attaquer");
    }

    @Test void unpossessedNeedsADifferentAttribute() {
        RealDuel d = turn(3);
        CardInstance u = field(d, "Unpossessed", 0);
        CardInstance wynn = d.monster("Wynn the Wind Charmer", 0);
        onDeck(d, "Wynn the Wind Charmer", 0);
        d.hand(ANY, 0);
        d.activate(0, d.setCard("Raigeki Break", 0), wynn);
        d.settle();
        assertNull(d.onField(0, "Wynn the Wind Charmer"));
    }

    @Test void wildMonsterBlocksSpecialSummonsAndBattleDamage() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.monster(ANY, 1);
        CardInstance big = d.hand("Infernoid Onuncu", 0), dragon = d.hand("Cyber Dragon", 0);
        d.activate(0, d.hand("A Wild Monster Appears!", 0));
        d.settle();
        assertFalse(tryProcedure(d, 0, dragon));
        int lp = d.lp(1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(big.uid, d.onField(1, ANY).uid));
        d.settle();
        assertEquals(lp, d.lp(1));
    }

    @Test void uniZombieEachEffectOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance z = d.monster("Uni-Zombie", 0);
        d.hand(ANY, 0);
        d.hand(ANY, 0);
        d.activate(0, z, "zombie_discard", z);
        d.settle();
        assertFalse(d.offer(0, z, "zombie_discard").isPresent());
    }

    @Test void gottomsNeedsAnXSaberSynchro() {
        RealDuel d = turn(3);
        d.monster("X-Saber Galahad", 0);
        d.grave("X-Saber Airbellum", 0);
        d.grave("X-Saber Galahad", 0);
        d.assertNeverOffered(0, d.hand("Gottoms' Second Call", 0));
    }

    @Test void overloadIgnoresItsOwnSummonsAndRevealsARock() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance o = d.monster("Koa'ki Meiru Overload", 0);
        CardInstance rock = d.hand("Koa'ki Meiru Overload", 0);
        CardInstance m = d.hand(ANY, 0);
        normal(d, 0, m);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
        stock(d);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, o), "révèle un Rocher");
        assertEquals(ZoneType.HAND, zone(d, rock));
    }

    @Test void deskbotCallExcludes003AndIsOnlyOnNormalSummon() {
        RealDuel d = turn(3);
        onDeck(d, "Deskbot 003", 0);
        CardInstance c = d.hand("Deskbot 003", 0);
        normal(d, 0, c);
        d.settle();
        assertEquals(1, d.e.state().player(0).monsters().size());
    }

    @Test void potOfRichesIsUnavailableAfterASpecialSummon() {
        RealDuel d = turn(3);
        for (int i = 0; i < 3; i++) d.grave("Performapal Partnaga", 0);
        d.monster(ANY, 1);
        CardInstance dragon = d.hand("Cyber Dragon", 0);
        emptyHand(d, 0);
        dragon = d.hand("Cyber Dragon", 0);
        procedure(d, 0, dragon);
        d.settle();
        d.assertNeverOffered(0, d.hand("Pot of Riches", 0));
    }

    @Test void marmitingNeedsACardToShuffle() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance cap = d.hand("Marmiting Captain", 0);
        normal(d, 0, cap);
        d.settle();
        assertEquals(0, d.handSize(0));
    }

    @Test void rodLordAlsoBlocksTheOpponentButNotTraps() {
        RealDuel d = turn(4);
        d.monster("Lightning Rod Lord", 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        CardInstance trap = d.setCard("Jar of Greed", 1);
        assertFalse(d.canUse(1, hole));
        assertTrue(d.canUse(1, trap));
    }

    @Test void eyeSummonedInfernoidKeepsItsEffectsNegatedOnlyThisTurn() {
        RealDuel d = turn(3);
        stock(d);
        CardInstance eye = d.setCard("Eye of the Void", 0);
        CardInstance m = d.hand(SEITSEMAS, 0);
        d.activate(0, eye);
        d.settle();
        assertTrue(d.e.isNegated(m.uid));
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(d.e.isNegated(m.uid));
    }

    @Test void wildMonsterIsNotNegatedByYourSkillDrain() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.monster(ANY, 1);
        CardInstance big = d.hand(SEITSEMAS, 0);
        d.activate(0, d.hand("A Wild Monster Appears!", 0));
        d.settle();
        field(d, "Skill Drain", 0);
        assertFalse(d.e.isNegated(big.uid));
    }

    @Test void overloadNegatesAFlipSummon() {
        RealDuel d = turn(4);
        CardInstance o = d.monster("Koa'ki Meiru Overload", 0);
        CardInstance m = d.monster(ANY, 1, SET);
        d.ok(1, new Action.FlipSummon(m.uid));
        w(d, 0);
        d.activate(0, o);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
    }
}
