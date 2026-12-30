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

/** Duelist Alliance, lot E. */
class DueaECardsTest {
    static final String SCARM = "Scarm, Malebranche of the Burning Abyss", GRAFF = "Graff, Malebranche of the Burning Abyss",
            CIR = "Cir, Malebranche of the Burning Abyss", DANTE = "Dante, Traveler of the Burning Abyss",
            TRAVELER = "The Traveler and the Burning Abyss", SLUGGER = "U.A. Mighty Slugger", ACE = "U.A. Perfect Ace",
            STADIUM = "U.A. Stadium", GAIA = "Gaia, the Polar Knight", VISOR = "Number 58: Burner Visor", PRINCE = "Wightprince",
            NINE = "Batteryman 9-Volt", BALLOONS = "Wonder Balloons", FEAST = "Feast of the Wild LV5", DISPEL = "Chain Dispel",
            SPARK = "Elemental HERO Sparkman", SERVANT = "Skull Servant", LADY = "The Lady in Wight", KING = "King of the Skull Servants";

    private static RealDuel main() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        return d;
    }

    private static void send(RealDuel d, CardInstance c) { d.e.state().moveCard(c, ZoneType.GRAVEYARD, c.owner, -1); }

    /** Envoi réel au Cimetière (Dark Hole), déclencheurs optionnels refusés. */
    private static void wipe(RealDuel d) {
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
    }

    // ------------------------------------------------------------ Malebranche

    @Test
    void malebrancheSummonThemselvesOnlyWithoutSpellTraps() {
        for (String name : new String[] {SCARM, GRAFF, CIR}) {
            RealDuel d = main();
            CardInstance c = d.hand(name, 0);
            CardInstance set = d.setCard("Mirror Force", 0);
            assertFalse(d.canUse(0, c), name + " : une Magie/Piège contrôlée");
            d.e.state().moveCard(set, ZoneType.GRAVEYARD, 0, -1);
            d.activate(0, c);
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, c), name);
        }
    }

    @Test
    void malebrancheDieNextToOtherMonsters() {
        RealDuel d = main();
        CardInstance scarm = d.monster(SCARM, 0), graff = d.monster(GRAFF, 0);
        CardInstance c = d.hand(CIR, 0);
        d.activate(0, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, scarm), "entre « Burning Abyss » : rien");
        CardInstance ox = d.hand("Battle Ox", 0);
        normal(d, 0, ox);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, scarm));
        assertEquals(ZoneType.GRAVEYARD, zone(d, graff));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ox));
    }

    @Test
    void scarmSearchesAtEndPhaseOnlyIfSentThisTurn() {
        RealDuel d = main();
        CardInstance scarm = d.monster(SCARM, 0), sangan = onDeck(d, "Sangan", 0);
        onDeck(d, SCARM, 0);
        wipe(d);
        fire(d, scarm);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, sangan));

        RealDuel later = main();
        CardInstance old = later.grave(SCARM, 0);
        later.endTurn();
        onDeck(later, "Sangan", 0);
        later.endTurn();
        assertFalse(later.canUse(0, old));
        assertEquals(ZoneType.GRAVEYARD, zone(later, old));
        assertEquals(0, later.where(0, ZoneType.HAND, x -> x.data.name().equals("Sangan")).size());
    }

    @Test
    void graffSummonsFromTheDeckAndCirFromTheGraveyard() {
        RealDuel d = main();
        CardInstance graff = d.monster(GRAFF, 0), scarm = onDeck(d, SCARM, 0);
        onDeck(d, GRAFF, 0);
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, graff);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, scarm));

        RealDuel e = main();
        CardInstance cir = e.monster(CIR, 0), buried = e.grave(GRAFF, 0);
        e.grave(CIR, 0);
        CardInstance hole = e.hand("Dark Hole", 0);
        e.activate(0, hole);
        fire(e, cir, buried);
        e.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, buried));
        assertEquals(ZoneType.GRAVEYARD, zone(e, cir));
    }

    @Test
    void onlyOneMalebrancheEffectPerName() {
        RealDuel d = main();
        CardInstance first = d.hand(CIR, 0);
        d.activate(0, first);
        d.settle();
        CardInstance second = d.hand(CIR, 0);
        assertFalse(d.canUse(0, second), "1 effet de « Cir » par tour");
        d.grave(GRAFF, 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == first.uid, "même tour : pas de 2e effet");
    }

    // ------------------------------------------------------------ Dante

    private static CardInstance dante(RealDuel d) {
        CardInstance a = d.monster(SCARM, 0), b = d.monster(GRAFF, 0), x = extra(d, DANTE, 0);
        procedure(d, 0, x, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        return now(d, x);
    }

    @Test
    void danteMillsForAttackAndTurnsToDefenseAfterAttacking() {
        RealDuel d = main();
        CardInstance x = dante(d);
        int deck = d.e.state().player(0).deck().size(), gy = d.graveSize(0);
        d.activate(0, x);
        var mat = (PendingDecision.SelectCards) d.decision();
        d.ok(0, new Action.Select(mat.candidates().subList(0, 1)));
        option(d, 2);                                                    // 3 cartes
        d.settle();
        assertEquals(deck - 3, d.e.state().player(0).deck().size());
        assertEquals(gy + 4, d.graveSize(0));
        assertEquals(2500, d.atk(now(d, x)));
        assertFalse(d.canUse(0, x), "une fois par tour");
        attack(d, x, null);
        d.settle();
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, x).position());
        d.endTurn();
        assertEquals(1000, d.atk(now(d, x)));
    }

    @Test
    void danteRecoversAnotherAbyssCardWhenSentToTheGraveyard() {
        RealDuel d = main();
        CardInstance x = dante(d), trap = d.grave(TRAVELER, 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        fire(d, x, trap);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, trap));
    }

    // ------------------------------------------------------------ The Traveler

    @Test
    void travelerRevivesOnlyThisTurnsAbyssMonstersInDefenseOncePerTurn() {
        RealDuel d = main();
        CardInstance old = d.grave(CIR, 0);
        d.endTurn();
        d.endTurn();
        emptyHand(d, 0);
        CardInstance trap = d.setCard(TRAVELER, 0), other = d.setCard(TRAVELER, 0);
        assertFalse(d.canUse(0, trap), "rien envoyé ce tour");
        CardInstance a = d.monster(SCARM, 0), b = d.monster(GRAFF, 0);
        wipe(d);
        var offered = d.offer(0, trap).orElseThrow();
        assertTrue(offered.targetCandidates().contains(a.uid));
        assertFalse(offered.targetCandidates().contains(old.uid));
        d.activate(0, trap, a, b);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, b).position());
        wipe(d);
        assertFalse(d.canUse(0, other), "1 par tour");
    }

    @Test
    void travelerCannotTargetMoreThanTheFreeZones() {
        RealDuel d = main();
        CardInstance a = d.monster(SCARM, 0), b = d.monster(GRAFF, 0), trap = d.setCard(TRAVELER, 0);
        wipe(d);
        for (int i = 0; i < 4; i++) d.monster("Battle Ox", 0);
        assertFalse(d.submit(0, new Action.Activate(trap.uid, "activate", java.util.List.of(a.uid, b.uid))).accepted());
        d.activate(0, trap, a);
        d.passAll();
    }

    // ------------------------------------------------------------ U.A.

    @Test
    void uaProcedureReturnsAnotherUaOncePerTurnPerName() {
        for (String name : new String[] {SLUGGER, ACE}) {
            String partner = name.equals(SLUGGER) ? ACE : SLUGGER;
            RealDuel d = main();
            CardInstance c = d.hand(name, 0), copy = d.hand(name, 0), same = d.monster(name, 0);
            assertFalse(tryProcedure(d, 0, c, same), "pas « " + name + " » elle-même");
            send(d, same);
            CardInstance mate = d.monster(partner, 0);
            procedure(d, 0, c, mate);
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
            assertEquals(ZoneType.HAND, zone(d, mate));
            CardInstance mate2 = d.monster(partner, 0);
            assertFalse(tryProcedure(d, 0, copy, mate2), "une fois par tour");
        }
    }

    @Test
    void mightySluggerLocksTheOpponentWhileItAttacks() {
        RealDuel d = main();
        CardInstance s = d.monster(SLUGGER, 0), target = d.monster("Battle Ox", 1);
        CardInstance force = d.setCard("Mirror Force", 1);
        CardInstance mine = d.setCard("Mirror Force", 0);
        attack(d, s, target);
        for (int i = 0; i < 30 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(1, force), "aucune carte pendant l'attaque");
            d.ok(w.player(), new Action.Pass());
        }
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, force));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
    }

    @Test
    void perfectAceNegatesAndDestroysOnTheOpponentsTurnOnly() {
        RealDuel d = main();
        CardInstance ace = d.monster(ACE, 0), cost = d.hand("Beaver Warrior", 0);
        CardInstance mine = d.hand("Pot of Greed", 0);
        d.activate(0, mine);
        assertFalse(d.canUse(0, ace), "pas à son propre tour");
        d.settle();
        d.endTurn();
        CardInstance pot = d.hand("Pot of Greed", 1);
        int before = d.handSize(1);
        d.activate(1, pot);
        d.windowFor(0);
        d.activate(0, ace);
        d.passThenPick(now(d, cost));
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot));
        assertEquals(before - 1, d.handSize(1), "rien pioché");
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
    }

    @Test
    void stadiumSearchesOnNormalSummonAndCheersOncePerTurnOnSpecial() {
        RealDuel d = main();
        CardInstance stadium = d.hand(STADIUM, 0);
        d.activate(0, stadium);
        d.settle();
        CardInstance inDeck = onDeck(d, ACE, 0);
        CardInstance ox = d.monster("Battle Ox", 0), tribute = d.monster("Beaver Warrior", 0);
        CardInstance slugger = d.hand(SLUGGER, 0);
        normal(d, 0, slugger, tribute);
        fire(d, stadium);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, inDeck));
        int oxAtk = d.atk(ox);
        procedure(d, 0, now(d, inDeck), slugger);
        d.settle();
        assertEquals(oxAtk + 500, d.atk(ox));
        assertEquals(1500 + 500, d.atk(now(d, inDeck)));
        CardInstance again = now(d, slugger);
        procedure(d, 0, again, now(d, inDeck));
        d.settle();
        assertEquals(oxAtk + 500, d.atk(ox), "une fois par tour");
        send(d, now(d, stadium));
        assertEquals(oxAtk + 500, d.atk(ox), "reste sans le Terrain");
    }

    // ------------------------------------------------------------ Gaia

    @Test
    void gaiaSearchesByTributingAnotherDarkThenSends() {
        RealDuel d = main();
        CardInstance gaia = d.monster(GAIA, 0), spark = onDeck(d, SPARK, 0);
        assertFalse(d.canUse(0, gaia), "aucun autre TÉNÈBRES (ni LUMIÈRE au Cimetière)");
        CardInstance skull = d.monster("Summoned Skull", 0), junk = d.hand("Battle Ox", 0);
        d.activate(0, gaia, "gaia_search");
        pick(d, skull);
        d.passAll();
        pick(d, spark);
        pick(d, junk);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(ZoneType.HAND, zone(d, spark));
        assertEquals(ZoneType.GRAVEYARD, zone(d, junk));
        d.monster("Summoned Skull", 0);
        onDeck(d, SPARK, 0);
        assertFalse(d.offer(0, gaia, "gaia_search").isPresent(), "une fois par tour");
    }

    @Test
    void gaiaBoostLastsUntilTheEndOfTheOpponentsTurn() {
        RealDuel d = main();
        CardInstance gaia = d.monster(GAIA, 0), spark = d.grave(SPARK, 0);
        d.activate(0, gaia, "gaia_boost", gaia);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, spark));
        assertEquals(2100, d.atk(now(d, gaia)));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2100, d.atk(now(d, gaia)));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(1600, d.atk(now(d, gaia)));
    }

    // ------------------------------------------------------------ Burner Visor

    @Test
    void burnerVisorEquipsAttacksDirectlyAndBurns() {
        RealDuel d = main();
        CardInstance a = d.monster("Gemini Elf", 0), b = d.monster("Gemini Elf", 0), visor = extra(d, VISOR, 0);
        CardInstance host = d.monster("Number 39: Utopia", 0);
        procedure(d, 0, visor, a, b);
        d.settle();
        d.monster("Summoned Skull", 1);
        d.activate(0, visor, host);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, visor));
        assertEquals(host.uid, now(d, visor).equippedToUid());
        assertFalse(d.canUse(0, visor), "une seule des deux par tour");
        CardInstance card = d.hand("Beaver Warrior", 0);
        attack(d, host, null);
        fire(d, visor);
        pick(d, card);
        d.settle();
        assertEquals(8000 - 2500 - 500, d.lp(1));
        d.endTurn();
        d.endTurn();
        d.activate(0, now(d, visor));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, visor));
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, visor).position());
    }

    // ------------------------------------------------------------ Wightprince

    @Test
    void wightprinceSendsAServantAndALady() {
        RealDuel d = main();
        CardInstance prince = d.monster(PRINCE, 0), servant = d.hand(SERVANT, 0), lady = onDeck(d, LADY, 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        fire(d, prince);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, servant));
        assertEquals(ZoneType.GRAVEYARD, zone(d, lady));
    }

    @Test
    void wightprinceBanishesTwoServantsAndItselfForTheKing() {
        RealDuel d = main();
        CardInstance prince = d.grave(PRINCE, 0), a = d.grave(SERVANT, 0), king = onDeck(d, KING, 0);
        assertFalse(d.canUse(0, prince), "il faut 2 autres « Skull Servant »");
        CardInstance b = d.grave(LADY, 0);                  // « Skull Servant » au Cimetière
        d.activate(0, prince);
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, prince));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, king));
    }

    // ------------------------------------------------------------ 9-Volt

    @Test
    void nineVoltSearchesDoublesAndDiesAtItsEndPhase() {
        RealDuel d = main();
        CardInstance aa = onDeck(d, "Batteryman AA", 0), volt = d.hand(NINE, 0);
        normal(d, 0, volt);
        fire(d, volt);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, aa));
        assertEquals(2000, d.atk(now(d, volt)));
        assertEquals(2000, d.e.effectiveDef(now(d, volt)));
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, volt));
    }

    // ------------------------------------------------------------ Wonder Balloons

    @Test
    void wonderBalloonsCountersWeakenOpponentMonsters() {
        RealDuel d = main();
        CardInstance balloons = field(d, BALLOONS, 0), a = d.hand("Beaver Warrior", 0), b = d.hand("Battle Ox", 0);
        CardInstance foe = d.monster("Summoned Skull", 1), mine = d.monster("Battle Ox", 0);
        d.activate(0, balloons);
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(2500 - 600, d.atk(foe));
        assertEquals(1700, d.atk(mine));
        d.hand("Beaver Warrior", 0);
        assertFalse(d.canUse(0, balloons), "une fois par tour");
    }

    // ------------------------------------------------------------ Feast of the Wild LV5

    @Test
    void feastSummonsTwoLevelFiveWarriorsNegatedAndUnableToAttack() {
        RealDuel d = main();
        CardInstance inHand = d.hand(SLUGGER, 0), inGrave = d.grave(ACE, 0), feast = d.hand(FEAST, 0);
        d.activate(0, feast);
        pick(d, inHand, inGrave);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, inHand));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, inGrave));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(inHand.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertTrue(Dt07bCTest.negated(d, now(d, inGrave)));
    }

    // ------------------------------------------------------------ Chain Dispel

    @Test
    void chainDispelDestroysTheCopiesInTheActivatorsDeck() {
        RealDuel d = main();
        CardInstance dispel = d.setCard(DISPEL, 1), pot = d.hand("Pot of Greed", 0);
        CardInstance copy = onDeck(d, "Pot of Greed", 0), other = onDeck(d, "Dark Hole", 0);
        d.activate(0, pot);
        d.windowFor(1);
        d.activate(1, dispel);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, copy));
        assertEquals(ZoneType.DECK, zone(d, other));
    }

    @Test
    void chainDispelDoesNotAnswerMonsterEffects() {
        RealDuel d = main();
        CardInstance dispel = d.setCard(DISPEL, 1), cir = d.hand(CIR, 0);
        d.activate(0, cir);
        d.assertNeverOffered(1, dispel);
    }

    // ------------------------------------------------------------ cas limites

    @Test
    void sluggerAlsoStopsMonsterEffectsFromTheHand() {
        RealDuel d = main();
        CardInstance s = d.monster(SLUGGER, 0), kuriboh = d.hand("Kuriboh", 1);
        attack(d, s, null);
        for (int i = 0; i < 30 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(1, kuriboh));
            d.ok(w.player(), new Action.Pass());
        }
        d.settle();
        assertEquals(8000 - 2300, d.lp(1));
    }

    @Test
    void danteCannotPayIfTheDeckCannotBeSentToTheGraveyard() {
        RealDuel d = main();
        CardInstance x = dante(d);
        d.monster("Dimension Fortress Weapon", 1);
        assertFalse(d.canUse(0, x));
    }

    @Test
    void noSendingCostWhenTheCardWouldBeBanished() {
        for (String seal : new String[] {"Macro Cosmos", "Dimensional Fissure"}) {
            RealDuel d = main();
            CardInstance x = dante(d);
            field(d, seal, 1);
            assertFalse(d.canUse(0, x), "Dante sous " + seal);
        }
        RealDuel d = main();
        CardInstance balloons = field(d, BALLOONS, 0);
        CardInstance monster = d.hand("Battle Ox", 0), spell = d.hand("Dark Hole", 0);
        field(d, "Dimensional Fissure", 1);
        d.activate(0, balloons);
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(java.util.List.of(spell.uid), q.candidates(), "le monstre serait banni");
        assertNotEquals(monster.uid, spell.uid);
        RealDuel e = main();
        CardInstance b = field(e, BALLOONS, 0);
        e.hand("Dark Hole", 0);
        field(e, "Macro Cosmos", 1);
        assertFalse(e.canUse(0, b), "Wonder Balloons sous Macro Cosmos");
    }

    @Test
    void burnerVisorNotProperlySummonedCannotUnequip() {       // EDOPro : limite de réanimation aussi en Zone Magie/Piège
        RealDuel d = main();
        CardInstance host = d.monster("Number 39: Utopia", 0), visor = d.monster(VISOR, 0);
        d.activate(0, visor, host);
        d.settle();
        d.endTurn();
        d.endTurn();
        assertFalse(d.canUse(0, now(d, visor)));
    }

    // ------------------------------------------------------------ coûts « envoyer au Cimetière » des autres extensions

    @Test
    void handWrittenSendCostsNeedTheGraveyard() {
        for (String seal : new String[] {null, "Macro Cosmos", "Dimensional Fissure"}) {
            RealDuel d = main();
            CardInstance armed = d.monster("Armed Dragon LV5", 0), charge = d.hand("Charge of the Light Brigade", 0);
            d.hand("Summoned Skull", 0);
            d.monster("Battle Ox", 1);
            onDeck(d, "Lumina, Lightsworn Summoner", 0);
            if (seal != null) field(d, seal, 1);
            boolean payable = seal == null;
            assertEquals(payable, d.canUse(0, armed), "Armed Dragon LV5 (monstre de la main envoyé) sous " + seal);
            assertEquals(payable, d.canUse(0, charge), "Charge of the Light Brigade (3 cartes du Deck) sous " + seal);
        }
    }

    @Test
    void aMonsterSendingItselfCannotUnderDimensionalFissure() {   // Armed Dragon LV3 à la Standby Phase
        for (boolean sealed : new boolean[] {false, true}) {
            RealDuel d = main();
            CardInstance lv3 = d.monster("Armed Dragon LV3", 0);
            onDeck(d, "Armed Dragon LV5", 0);
            d.endTurn();
            if (sealed) field(d, "Dimensional Fissure", 1);
            boolean offered = false;
            for (int i = 0; i < 100 && d.e.state().turnNumber() < 5 || d.e.state().phase() == Phase.STANDBY && i < 120; i++) {
                var x = d.decision();
                if (x instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == lv3.uid) { offered = true; break; }
                if (x instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
                else d.settleOneForTest();
                if (d.e.state().turnNumber() == 5 && d.e.state().phase() == Phase.MAIN1) break;
            }
            assertEquals(!sealed, offered);
        }
    }
}
