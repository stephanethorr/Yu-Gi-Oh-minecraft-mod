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

/** Crimson Crisis, lot H. */
class CrmsHTest {

    /** Répond à la question à options (ou de montant) par son indice, après les fenêtres. */
    static void option(RealDuel d, int index) {
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        var s = (PendingDecision.SelectCards) d.decision();
        d.ok(s.player(), new Action.Select(List.of(index)));
    }

    static void emptyHand(RealDuel d, int p) {
        for (CardInstance c : List.copyOf(d.e.state().player(p).hand())) d.e.state().moveCard(c, ZoneType.DECK, p, -1);
    }

    static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(d.e.state().card(c.uid)); }

    /** Attaque du joueur du tour : fenêtre ouverte, sans la passer. */
    static void declare(RealDuel d, CardInstance a, CardInstance t) {
        d.ok(d.e.state().turnPlayer(), new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    @Test
    void starBlastLowersTheLevelOfAHandMonsterSoItCanBeSummonedWithoutTribute() {
        RealDuel d = turn(1);
        CardInstance blast = d.hand("Star Blast", 0), skull = d.hand("Summoned Skull", 0);   // Niveau 6
        d.activate(0, blast);
        option(d, 1);                                   // 1000 LP : -2
        assertEquals(7000, d.lp(0));
        pick(d, skull);
        d.settle();
        assertEquals(4, level(d, skull));
        normal(d, 0, skull);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
        assertEquals(4, level(d, skull), "toujours réduit une fois Invoqué");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(6, level(d, skull));
    }

    @Test
    void starBlastNeedsAReducibleMonsterAndEnoughLp() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance blast = d.hand("Star Blast", 0);
        d.hand("Mokey Mokey", 0);                        // Niveau 1
        assertFalse(d.canUse(0, blast));
        CardInstance skull = d.monster("Summoned Skull", 0);
        d.e.state().setLifePoints(0, 500);
        assertFalse(d.canUse(0, blast), "il faut garder des LP");
        d.e.state().setLifePoints(0, 600);
        assertTrue(d.canUse(0, blast));
        assertEquals(ZoneType.MONSTER_ZONE, skull.zone());
    }

    @Test
    void spiritForceNullifiesBattleDamageAndRecoversAWarriorTuner() {
        RealDuel d = turn(2);
        CardInstance force = d.setCard("Spirit Force", 0), rose = d.grave("Rose, Warrior of Revenge", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, skull, null);
        d.untilOffered(0, force);
        d.activate(0, force);
        pick(d, rose);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.HAND, zone(d, rose));
    }

    @Test
    void spiritForceWorksWithoutATargetInTheGraveyardButNotOnYourTurn() {
        RealDuel d = turn(3);
        CardInstance force = d.setCard("Spirit Force", 0);
        CardInstance skull = d.monster("Summoned Skull", 0), bewd = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, skull, bewd);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, force), "pas pendant votre tour");
            d.ok(w.player(), new Action.Pass());
        }
        RealDuel d2 = turn(2);
        CardInstance force2 = d2.setCard("Spirit Force", 0);
        attack(d2, d2.monster("Summoned Skull", 1), null);
        d2.untilOffered(0, force2);
        d2.activate(0, force2);
        d2.settle();
        assertEquals(8000, d2.lp(0));
    }

    @Test
    void descendingLostStarRevivesASynchroWeakened() {
        RealDuel d = turn(1);
        CardInstance star = d.setCard("Descending Lost Star", 0);
        CardInstance dust = extra(d, "Stardust Dragon", 0);
        d.e.state().moveCard(dust, ZoneType.GRAVEYARD, 0, -1);
        dust.markProperlySummoned();
        d.activate(0, star, dust);
        d.settle();
        CardInstance s = now(d, dust);
        assertEquals(ZoneType.MONSTER_ZONE, s.zone());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, s.position());
        assertEquals(7, level(d, s));
        assertEquals(0, d.e.effectiveDef(s));
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.ChangePosition(s.uid)).accepted(), "position figée");
        assertEquals(7, level(d, s), "durable");
        assertEquals(0, d.e.effectiveDef(s));
    }

    @Test
    void descendingLostStarRefusesAnImproperSynchro() {
        RealDuel d = turn(1);
        CardInstance star = d.setCard("Descending Lost Star", 0);
        CardInstance dust = extra(d, "Stardust Dragon", 0);
        d.e.state().moveCard(dust, ZoneType.GRAVEYARD, 0, -1);
        assertFalse(d.canUse(0, star), "jamais Invoqué Synchro");
    }

    @Test
    void shiningSilverForceNegatesADamageTrapAndWipesFaceUpCards() {
        RealDuel d = turn(2);
        CardInstance silver = d.setCard("Shining Silver Force", 0);
        CardInstance desserts = d.setCard("Just Desserts", 1);
        CardInstance continuous = d.setCard("Skill Drain", 1), facedown = d.setCard("Jar of Greed", 1);
        continuous.setFaceUp(true);
        d.monster("Mokey Mokey", 0);
        d.activate(1, desserts);
        d.activate(0, silver);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, desserts));
        assertEquals(ZoneType.GRAVEYARD, zone(d, continuous));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, facedown), "la face verso reste");
    }

    @Test
    void shiningSilverForceIgnoresHarmlessTrapsAndSpells() {
        RealDuel d = turn(2);
        CardInstance silver = d.setCard("Shining Silver Force", 0);
        CardInstance jar = d.setCard("Jar of Greed", 1);
        d.activate(1, jar);
        assertFalse(d.canUse(0, silver));
        d.settle();
        CardInstance sparks = d.hand("Sparks", 1);
        d.activate(1, sparks);
        assertFalse(d.canUse(0, silver), "une Magie");
    }

    @Test
    void halfOrNothingLetsTheOpponentHalveTheirAtk() {
        RealDuel d = turn(2);
        CardInstance half = d.setCard("Half or Nothing", 0), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, null);
        d.activate(0, half);
        option(d, 0);
        d.settle();
        assertEquals(1250, d.atk(skull));
        assertEquals(8000 - 1250, d.lp(0), "l'attaque continue à l'ATK réduite");
        d.advanceTo(2, Phase.MAIN2);
        assertEquals(2500, d.atk(skull), "jusqu'à la fin de la Battle Phase");
    }

    @Test
    void halfOrNothingCanEndTheBattlePhaseAndNeedsTheOpponentsBattlePhase() {
        RealDuel d = turn(1);
        CardInstance half = d.setCard("Half or Nothing", 0);
        assertFalse(d.canUse(0, half), "Main Phase");
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.canUse(0, half));
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, skull, null);
        d.activate(0, half);
        option(d, 1);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void nightmareArchfiendsGivesThreeTokensThatBurnTheirController() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Nightmare Archfiends", 0), mokey = d.monster("Mokey Mokey", 0);
        CardInstance bewd = d.monster("Blue-Eyes White Dragon", 0);
        d.activate(0, trap);
        pick(d, mokey);
        d.settle();
        List<CardInstance> tokens = d.where(1, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Nightmare Archfiend Token"));
        assertEquals(3, tokens.size());
        assertEquals(BattlePosition.FACE_UP_ATTACK, tokens.getFirst().position());
        d.toBattle(3);
        attack(d, bewd, tokens.getFirst());
        d.settle();
        assertEquals(8000 - 1000 - 800, d.lp(1));
    }

    @Test
    void nightmareArchfiendsNeedsThreeFreeZones() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Nightmare Archfiends", 0);
        d.monster("Mokey Mokey", 0);
        for (int i = 0; i < 3; i++) d.monster("Mokey Mokey", 1);
        assertFalse(d.canUse(0, trap));
    }

    @Test
    void ebonArrowPiercesAndBurnsTheOriginalDef() {
        RealDuel d = turn(3);
        CardInstance arrow = d.setCard("Ebon Arrow", 0), skull = d.monster("Summoned Skull", 0);
        CardInstance mokey = d.monster("Mokey Mokey", 1, BattlePosition.FACE_UP_DEFENSE);   // DEF 100
        d.activate(0, arrow, skull);
        d.settle();
        assertEquals(2000, d.atk(skull));
        d.toBattle(3);
        attack(d, skull, mokey);
        d.settle();
        assertEquals(8000 - (2000 - 100) - 100, d.lp(1));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2500, d.atk(skull));
    }

    @Test
    void ebonArrowDoesNotBurnForOtherMonstersKills() {
        RealDuel d = turn(3);
        CardInstance arrow = d.setCard("Ebon Arrow", 0), skull = d.monster("Summoned Skull", 0);
        CardInstance other = d.monster("Gene-Warped Warwolf", 0), mokey = d.monster("Mokey Mokey", 1, BattlePosition.FACE_UP_DEFENSE);
        d.activate(0, arrow, skull);
        d.settle();
        d.toBattle(3);
        attack(d, other, mokey);
        d.settle();
        assertEquals(8000, d.lp(1));
    }

    @Test
    void fakeExplosionProtectsBothMonstersAndSummonsTheReactor() {
        RealDuel d = turn(2);
        CardInstance fake = d.setCard("Fake Explosion", 0), reactor = d.hand("Summon Reactor SK", 0);
        CardInstance mine = d.monster("Mokey Mokey", 0), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, mine);
        d.activate(0, fake);
        d.passAll();
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.passAll();
        pick(d, reactor);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(8000 - 2200, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, reactor));
    }

    @Test
    void fakeExplosionOnlyProtectsThatBattleAndWorksWithoutAReactor() {
        RealDuel d = turn(2);
        CardInstance fake = d.setCard("Fake Explosion", 0), mine = d.monster("Mokey Mokey", 0);
        CardInstance skull = d.monster("Summoned Skull", 1), wolf = d.monster("Gene-Warped Warwolf", 1);
        attack(d, skull, mine);
        d.activate(0, fake);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        attack(d, wolf, mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    @Test
    void synchroChangeSwapsSynchrosOfTheSameLevelWithEffectsNegated() {
        RealDuel d = turn(1);
        CardInstance change = d.hand("Synchro Change", 0);
        CardInstance dust = d.monster("Stardust Dragon", 0);
        CardInstance red = extra(d, "Red Dragon Archfiend", 0);
        extra(d, "Junk Warrior", 0);
        d.activate(0, change);
        pick(d, dust);
        pick(d, red);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, dust));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, red));
        assertTrue(d.e.state().card(red.uid).isFaceUp());
    }

    @Test
    void synchroChangeNeedsAMatchingLevel() {
        RealDuel d = turn(1);
        CardInstance change = d.hand("Synchro Change", 0);
        d.monster("Stardust Dragon", 0);
        extra(d, "Junk Warrior", 0);
        assertFalse(d.canUse(0, change));
    }

    /** Stardust Dragon dont les effets sont annulés : il ne répond pas à une destruction et est détruit. */
    static void assertStardustNegated(RealDuel d, CardInstance dust) {
        CardInstance hole = d.hand("Dark Hole", d.e.state().turnPlayer());
        d.activate(d.e.state().turnPlayer(), hole);
        assertFalse(d.canUse(now(d, dust).controller(), now(d, dust)), "effets annulés");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dust));
    }

    @Test
    void descendingLostStarNegatesTheEffects() {
        RealDuel d = turn(1);
        CardInstance star = d.setCard("Descending Lost Star", 0);
        CardInstance dust = RgbtHTest.buried(d, "Stardust Dragon", 0);
        d.activate(0, star, dust);
        d.settle();
        assertStardustNegated(d, dust);
    }

    @Test
    void synchroChangeNegatesTheNewSynchro() {
        RealDuel d = turn(1);
        CardInstance change = d.hand("Synchro Change", 0), old = d.monster("Red Dragon Archfiend", 0);
        CardInstance dust = extra(d, "Stardust Dragon", 0);
        d.activate(0, change);
        pick(d, old);
        pick(d, dust);
        option(d, 0);
        d.settle();
        assertStardustNegated(d, dust);
    }
}
