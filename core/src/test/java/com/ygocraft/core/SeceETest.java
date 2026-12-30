package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Comportement des cartes du lot E de SECE. */
class SeceETest {
    private static final BattlePosition DEF = BattlePosition.FACE_UP_DEFENSE, SET = BattlePosition.FACE_DOWN_DEFENSE;
    private static final String BIG = "Blue-Eyes White Dragon", ANY = "Beaver Warrior";
    private static final String ANTRA = "Infernoid Antra", SEITSEMAS = "Infernoid Seitsemas", ONUNCU = "Infernoid Onuncu";

    private static void w(RealDuel d, int p) { if (d.decision() instanceof PendingDecision.RespondWindow) d.windowFor(p); }

    private static boolean has(RealDuel d, int p, ZoneType z, String name) {
        return !d.where(p, z, c -> c.data.name().equals(name)).isEmpty();
    }

    private static CardInstance trap(RealDuel d, String name, int p) {
        CardInstance t = d.setCard(name, p);
        return t;
    }

    // ------------------------------------------------------------------ Void Seer

    @Test void voidSeerShieldsFromOpponentOnly() {
        RealDuel d = turn(3);
        CardInstance v = d.monster(ANTRA, 0);
        CardInstance seer = d.setCard("Void Seer", 0);
        w(d, 0);
        d.activate(0, seer, v);
        d.settle();
        CardInstance fissure = d.hand("Smashing Ground", 1);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, v), "rien de spécial au tour suivant");
    }

    @Test void voidSeerBlocksSmashingGroundThisTurn() {
        RealDuel d = turn(4);
        CardInstance v = d.monster(ANTRA, 0);
        CardInstance seer = d.setCard("Void Seer", 0);
        CardInstance smash = d.hand("Smashing Ground", 1);
        w(d, 1);
        d.activate(1, smash);
        w(d, 0);
        d.activate(0, seer, v);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, v));
    }

    @Test void voidSeerCanNotBeActivatedWithoutInfernoid() {
        RealDuel d = turn(3);
        d.monster(ANY, 0);
        CardInstance seer = d.hand("Void Seer", 0);
        d.assertNeverOffered(0, seer);
    }

    @Test void voidSeerBanishesItselfInsteadOfDestruction() {
        RealDuel d = turn(3);
        CardInstance v = d.monster(ANTRA, 0);
        CardInstance seer = d.grave("Void Seer", 0);
        CardInstance smash = d.hand("Smashing Ground", 0);
        CardInstance foe = d.monster(BIG, 1);
        w(d, 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.toQuestion();
        pick(d, seer);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, v));
        assertEquals(ZoneType.BANISHED, zone(d, seer));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    // ------------------------------------------------------------------ Void Expansion

    @Test void expansionSummonsATokenInYourStandby() {
        RealDuel d = turn(3);
        CardInstance f = field(d, "Void Expansion", 0);
        d.advanceTo(5, Phase.STANDBY);
        d.toTrigger(f);
        fire(d, f);
        d.settle();
        assertNotNull(d.onField(0, "Infernoid Token"));
    }

    @Test void expansionProtectsAllButTheHighestInfernoid() {
        RealDuel d = turn(4);
        field(d, "Void Expansion", 0);
        CardInstance low = d.monster(ANTRA, 0), high = d.monster(SEITSEMAS, 0);
        CardInstance foe = d.monster(BIG, 1);
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, low.uid)).accepted());
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT)).accepted());
        attack(d, foe, high);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, high));
    }

    @Test void expansionLetsInfernoidProcedureBanishFieldMonsters() {
        Assumptions.assumeTrue(RealDuel.scripts().has(RealDuel.card(ONUNCU).id()), "procédures des Infernoid : lot D");
        RealDuel d = turn(3);
        emptyHand(d, 0);
        field(d, "Void Expansion", 0);
        CardInstance a = d.monster(ANTRA, 0);
        CardInstance s = d.grave(SEITSEMAS, 0), t = d.grave(SEITSEMAS, 0);
        CardInstance big = d.hand(ONUNCU, 0);
        procedure(d, 0, big);
        pick(d, a, s, t);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
        assertEquals(ZoneType.BANISHED, zone(d, a));
    }

    // ------------------------------------------------------------------ Eye of the Void

    @Test void eyeSummonsFromHandWithEffectsNegated() {
        RealDuel d = turn(3);
        CardInstance eye = d.setCard("Eye of the Void", 0);
        CardInstance m = d.hand(ONUNCU, 0);
        CardInstance foe = d.monster(BIG, 1);
        w(d, 0);
        d.activate(0, eye);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "Onuncu annulé : ne détruit rien");
    }

    @Test void eyeNeedsAnInfernoidInHand() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance eye = d.setCard("Eye of the Void", 0);
        d.assertNeverOffered(0, eye);
    }

    // ------------------------------------------------------------------ Void Launch

    @Test void launchSendsUpToTwoAndLeavesWithOtherMonsters() {
        RealDuel d = turn(3);
        CardInstance launch = field(d, "Void Launch", 0);
        for (int i = 0; i < 4; i++) { onDeck(d, ANY, 0); onDeck(d, ANY, 1); }
        CardInstance a = onDeck(d, ANTRA, 0), b = onDeck(d, SEITSEMAS, 0);
        d.advanceTo(5, Phase.STANDBY);
        d.toTrigger(launch);
        fire(d, launch);
        d.toQuestion();
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        normal(d, 0, d.hand(ANY, 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, launch));
    }

    // ------------------------------------------------------------------ Burning Abyss

    @Test void farfaSummonsFromHandOnlyWithoutSpellTraps() {
        RealDuel d = turn(3);
        CardInstance f = d.hand("Farfa, Malebranche of the Burning Abyss", 0);
        CardInstance s = d.setCard("Jar of Greed", 0);
        assertFalse(d.canUse(0, f));
        d.e.state().moveCard(s, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, f);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f));
    }

    @Test void abyssMonstersAreDestroyedByANonAbyssAlly() {
        for (String name : new String[] {"Farfa, Malebranche of the Burning Abyss", "Libic, Malebranche of the Burning Abyss",
                "Cagna, Malebranche of the Burning Abyss"}) {
            RealDuel d = turn(3);
            CardInstance m = d.monster(name, 0);
            normal(d, 0, d.hand(ANY, 0));
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, zone(d, m), name);
        }
    }

    @Test void farfaBanishesUntilEndPhase() {
        RealDuel d = turn(3);
        CardInstance f = d.monster("Farfa, Malebranche of the Burning Abyss", 0);
        CardInstance second = d.monster(BIG, 1);
        d.hand(ANY, 0);
        d.activate(0, d.setCard("Raigeki Break", 0), f);
        d.toTrigger(f);
        fire(d, f, second);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, second));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, second));
    }

    @Test void libicRevivesALevel3WithEffectsNegated() {
        RealDuel d = turn(3);
        CardInstance l = d.monster("Libic, Malebranche of the Burning Abyss", 0);
        CardInstance c = d.hand("Cagna, Malebranche of the Burning Abyss", 0);
        w(d, 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.toTrigger(l);
        fire(d, l);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
        assertTrue(d.e.isNegated(c.uid));
    }

    @Test void cagnaSendsAnAbyssSpellFromDeck() {
        RealDuel d = turn(3);
        CardInstance cag = d.monster("Cagna, Malebranche of the Burning Abyss", 0);
        CardInstance s = onDeck(d, "Good & Evil in the Burning Abyss", 0);
        w(d, 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.toTrigger(cag);
        fire(d, cag);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, s));
    }

    @Test void ritualSummonsMalacodaAndItCannotBeRevived() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance spell = d.hand("Good & Evil in the Burning Abyss", 0);
        CardInstance m = d.hand("Malacoda, Netherlord of the Burning Abyss", 0);
        CardInstance t = d.hand(BIG, 0);
        w(d, 0);
        d.activate(0, spell);
        d.toQuestion();
        pick(d, m);
        d.toQuestion();
        pick(d, t);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
        d.e.state().moveCard(m, ZoneType.GRAVEYARD, 0, -1);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).orElseThrow().targetCandidates().contains(m.uid), "jamais ranimable");
    }

    @Test void malacodaDrainsAndSendsWhenItLeaves() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Malacoda, Netherlord of the Burning Abyss", 0);
        CardInstance sent = d.hand("Cagna, Malebranche of the Burning Abyss", 0);
        CardInstance foe = d.monster(BIG, 1);
        w(d, 0);
        d.activate(0, m, foe);
        d.settle();
        assertEquals(1500, d.atk(foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, sent));
        for (int i = 0; i < 4; i++) { onDeck(d, ANY, 0); onDeck(d, ANY, 1); }
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(3000, d.atk(foe));
        w(d, 0);
        d.activate(0, d.setCard("Raigeki Break", 0), m);
        d.toTrigger(m);
        fire(d, m, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test void goodAndEvilSearchesFromGraveNotTheTurnItWasSent() {
        RealDuel d = turn(3);
        CardInstance s = d.grave("Good & Evil in the Burning Abyss", 0);
        CardInstance cost = d.hand("Cagna, Malebranche of the Burning Abyss", 0);
        CardInstance found = onDeck(d, "Farfa, Malebranche of the Burning Abyss", 0);
        w(d, 0);
        d.activate(0, s);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, s));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    // ------------------------------------------------------------------ U.A.

    @Test void uaProcedureReturnsAUaOncePerTurn() {
        for (String name : new String[] {"U.A. Playmaker", "U.A. Blockbacker"}) {
            RealDuel d = turn(3);
            emptyHand(d, 0);
            CardInstance other = d.monster("U.A. Goalkeeper", 0);
            CardInstance c = d.hand(name, 0), twin = d.hand(name, 0);
            procedure(d, 0, c, other);
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, c), name);
            assertEquals(ZoneType.HAND, zone(d, other));
            assertFalse(tryProcedure(d, 0, twin, c), "pas un homonyme, et 1 fois par tour");
        }
    }

    @Test void playmakerGivesEightHundred() {
        RealDuel d = turn(3);
        CardInstance p = d.monster("U.A. Playmaker", 0), a = d.monster("U.A. Goalkeeper", 0);
        CardInstance foe = d.monster(ANY, 1);
        d.toBattle(3);
        int before = d.atk(a);
        attack(d, a, foe);
        d.toTrigger(p);
        fire(d, p);
        d.settle();
        assertEquals(before + 800, d.atk(a));
        assertEquals(1800, d.atk(p));
    }

    @Test void blockbackerChangesPositionsAndNegates() {
        RealDuel d = turn(4);
        CardInstance b = d.monster("U.A. Blockbacker", 0);
        CardInstance cyber = d.hand("Cyber Dragon", 1);
        w(d, 1);
        procedure(d, 1, cyber);
        d.toTrigger(b);
        fire(d, b);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(cyber.uid).position());
        assertTrue(d.e.isNegated(cyber.uid));
    }

    @Test void turnoverShufflesAndSummonsDistinctUa() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance a = d.monster("U.A. Goalkeeper", 0), b = d.monster("U.A. Midfielder", 0);
        CardInstance foe = d.monster(BIG, 1);
        CardInstance x = onDeck(d, "U.A. Playmaker", 0), y = onDeck(d, "U.A. Blockbacker", 0);
        CardInstance s = d.hand("U.A. Turnover Tactics", 0);
        w(d, 0);
        d.activate(0, s);
        d.toQuestion();
        pick(d, x);
        d.toQuestion();
        pick(d, y);
        d.settle();
        long mine = d.e.state().player(0).monsters().size();
        assertEquals(2, mine);
        assertEquals(2, d.e.state().player(0).monsters().stream().map(c -> c.data.name()).distinct().count());
        assertTrue(d.e.state().player(1).monsters().size() <= 1);
    }

    @Test void turnoverNeedsTwoNames() {
        RealDuel d = turn(3);
        d.monster("U.A. Goalkeeper", 0);
        d.monster("U.A. Goalkeeper", 0);
        onDeck(d, "U.A. Playmaker", 0);
        d.assertNeverOffered(0, d.hand("U.A. Turnover Tactics", 0));
    }

    // ------------------------------------------------------------------ Unpossessed

    @Test void unpossessedProtectsCharmersFromBattle() {
        RealDuel d = turn(4);
        field(d, "Unpossessed", 0);
        CardInstance c = d.monster("Aussa the Earth Charmer", 0);
        CardInstance foe = d.monster(BIG, 1);
        d.toBattle(4);
        attack(d, foe, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
    }

    @Test void unpossessedBoostsFamiliarAtDamageCalculationAndRecruits() {
        RealDuel d = turn(3);
        CardInstance u = field(d, "Unpossessed", 0);
        CardInstance f = d.monster("Familiar-Possessed - Aussa", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance recruit = onDeck(d, "Wynn the Wind Charmer", 0);
        d.toBattle(3);
        attack(d, f, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "1850 + 800 > 1900");
        d.advanceTo(3, Phase.MAIN2);
        w(d, 0);
        d.activate(0, d.setCard("Raigeki Break", 0), f);
        d.toTrigger(u);
        fire(d, u);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, recruit));
    }

    // ------------------------------------------------------------------ A Wild Monster Appears!

    @Test void wildMonsterSummonsLocksAndShufflesBack() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.monster(ANY, 1);
        CardInstance w = d.hand("A Wild Monster Appears!", 0);
        CardInstance m = d.hand("Cyber-Stein", 0);
        d.e.state().moveCard(m, ZoneType.GRAVEYARD, 0, -1);
        CardInstance big = d.hand(ONUNCU, 0);
        w(d, 0);
        d.activate(0, w);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
        assertFalse(tryNormal(d, 0, d.hand(ANY, 0)));
        CardInstance foeLp = null;
        w(d, 0);
        CardInstance smash = d.hand("Ookazi", 0);
        int lp = d.lp(1);
        d.activate(0, smash);
        d.settle();
        assertEquals(lp, d.lp(1), "aucun dommage ce tour");
        d.advanceTo(5, Phase.MAIN1);
        assertNull(d.onField(0, ONUNCU));
        assertTrue(has(d, 0, ZoneType.DECK, ONUNCU));
    }

    @Test void wildMonsterIsUnaffectedByYourCards() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.monster(ANY, 1);
        CardInstance big = d.hand(ONUNCU, 0);
        w(d, 0);
        d.activate(0, d.hand("A Wild Monster Appears!", 0));
        d.settle();
        w(d, 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
    }

    @Test void wildMonsterNeedsAnEmptyFieldAndAnOpponentMonster() {
        RealDuel d = turn(3);
        d.hand(ONUNCU, 0);
        d.assertNeverOffered(0, d.hand("A Wild Monster Appears!", 0));
    }

    // ------------------------------------------------------------------ Uni-Zombie

    @Test void uniZombieRaisesLevelByDiscarding() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance z = d.monster("Uni-Zombie", 0);
        CardInstance h = d.hand(ANY, 0);
        d.activate(0, z, "zombie_discard", z);
        d.settle();
        assertEquals(4, d.e.effectiveLevel(d.e.state().card(z.uid)));
        assertEquals(ZoneType.GRAVEYARD, zone(d, h));
    }

    @Test void uniZombieMillsAndOnlyZombiesAttack() {
        RealDuel d = turn(3);
        CardInstance z = d.monster("Uni-Zombie", 0), o = d.monster(ANY, 0);
        CardInstance s = onDeck(d, "Skull Servant", 0);
        d.activate(0, z, "zombie_mill", o);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, s));
        assertEquals(5, d.e.effectiveLevel(d.e.state().card(o.uid)));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(o.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertTrue(d.submit(0, new Action.DeclareAttack(z.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    // ------------------------------------------------------------------ Gottoms' Second Call

    @Test void gottomsRevivesTwoAtZeroAttackAndDestroysThem() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.monster("X-Saber Urbellum", 0);
        CardInstance a = d.grave("X-Saber Airbellum", 0), b = d.grave("X-Saber Galahad", 0);
        CardInstance s = d.hand("Gottoms' Second Call", 0);
        w(d, 0);
        d.activate(0, s, a, b);
        d.settle();
        assertEquals(0, d.atk(a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertFalse(d.submit(0, new Action.NextPhase()).accepted() && d.e.state().phase() == Phase.BATTLE);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    // ------------------------------------------------------------------ Koa'ki Meiru Overload

    @Test void overloadNegatesASummon() {
        RealDuel d = turn(4);
        CardInstance o = d.monster("Koa'ki Meiru Overload", 0);
        CardInstance m = d.hand(ANY, 1);
        normal(d, 1, m);
        w(d, 0);
        d.activate(0, o);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
        assertEquals(ZoneType.GRAVEYARD, zone(d, o));
    }

    @Test void overloadIsDestroyedAtYourEndPhaseWithoutUpkeep() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance o = d.monster("Koa'ki Meiru Overload", 0);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, o));
    }

    // ------------------------------------------------------------------ Deskbot 003

    @Test void deskbotCallsAnotherAndBoosts() {
        RealDuel d = turn(3);
        CardInstance other = onDeck(d, "Deskbot 001", 0);
        CardInstance c = d.hand("Deskbot 003", 0);
        normal(d, 0, c);
        d.toTrigger(c);
        fire(d, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        w(d, 0);
        d.activate(0, c, "desk_boost", c);
        d.settle();
        assertEquals(1500, d.atk(c));
    }

    // ------------------------------------------------------------------ Pot of Riches

    @Test void potOfRichesShufflesThreeDrawsTwoAndBlocksSpecialSummons() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        for (int i = 0; i < 3; i++) d.grave("Performapal Partnaga", 0);
        for (int i = 0; i < 5; i++) onDeck(d, ANY, 0);
        CardInstance pot = d.hand("Pot of Riches", 0), dragon = d.hand("Cyber Dragon", 0);
        d.monster(ANY, 1);
        w(d, 0);
        d.activate(0, pot);
        d.settle();
        assertEquals(3, d.handSize(0));
        assertFalse(tryProcedure(d, 0, dragon));
    }

    // ------------------------------------------------------------------ Marmiting Captain

    @Test void marmitingCaptainShufflesDrawsAndSummons() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance cap = d.hand("Marmiting Captain", 0);
        CardInstance back = d.hand(BIG, 0);
        normal(d, 0, cap);
        d.toTrigger(cap);
        fire(d, cap);
        d.settle();
        assertEquals(1, d.handSize(0) + (d.e.state().player(0).monsters().size() - 1));
    }

    // ------------------------------------------------------------------ Lightning Rod Lord

    @Test void rodLordBlocksSpellsInMainPhase1Only() {
        RealDuel d = turn(3);
        d.monster("Lightning Rod Lord", 0);
        CardInstance own = d.hand("Dark Hole", 0);
        assertFalse(d.canUse(0, own));
        d.toBattle(3);
        d.advanceTo(3, Phase.MAIN2);
        assertTrue(d.canUse(0, own));
    }
}
