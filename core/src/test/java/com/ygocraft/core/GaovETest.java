package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.OrcsEKit.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** GAOV lot E (+ PRC1 / J1004), les cartes une par une. */
class GaovETest {
    private static List<CardInstance> tokens(RealDuel d) {
        return d.e.state().player(0).monsters().stream().filter(c -> c.data.name().equals("Photon Token")).toList();
    }

    // ------------------------------------------------------------------ Photon Wyvern

    @Test
    void wyvernDestroysAllSetCardsOfTheOpponentOnly() {
        RealDuel d = main();
        CardInstance wyvern = d.hand("Photon Wyvern", 0), mine = d.setCard("Dark Hole", 0);
        CardInstance theirs = d.setCard("Dark Hole", 1), faceDown = d.monster("Beaver Warrior", 1, BattlePosition.FACE_DOWN_DEFENSE),
                faceUp = d.monster("Gogogo Giant", 1);
        normal(d, 0, wyvern, d.monster("Beaver Warrior", 0), d.monster("Beaver Warrior", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.GRAVEYARD, zone(d, faceDown));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, faceUp));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
    }

    @Test
    void wyvernFlipSummonAlsoWorks() {
        RealDuel d = main();
        CardInstance wyvern = d.monster("Photon Wyvern", 0, BattlePosition.FACE_DOWN_DEFENSE), theirs = d.setCard("Dark Hole", 1);
        d.ok(0, new Action.FlipSummon(wyvern.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
    }

    // ------------------------------------------------------------------ Photon Sanctuary

    @Test
    void sanctuaryMakesTwoTokensThatCannotAttackAndOnlyAllowsLight() {
        RealDuel d = main();
        CardInstance s = d.hand("Photon Sanctuary", 0), dark = d.hand("Gagaga Girl", 0), light = d.hand("Photon Crusher", 0);
        d.activate(0, s);
        d.settle();
        assertEquals(2, tokens(d).size());
        assertEquals(2000, d.atk(tokens(d).getFirst()));
        assertFalse(tokens(d).getFirst().position().isAttack());
        assertFalse(tryNormal(d, 0, dark), "pas de monstre non LUMIÈRE ce tour");
        assertTrue(tryNormal(d, 0, light));
        d.advanceTo(3, Phase.MAIN1);
        CardInstance token = tokens(d).getFirst();
        d.ok(0, new Action.ChangePosition(token.uid));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(token.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void sanctuaryIsRefusedAfterANonLightSummon() {
        RealDuel d = main();
        CardInstance s = d.hand("Photon Sanctuary", 0);
        normal(d, 0, d.hand("Gagaga Girl", 0));
        d.settle();
        d.assertNeverOffered(0, s);
    }

    @Test
    void sanctuaryNeedsTwoFreeZones() {
        RealDuel d = main();
        CardInstance s = d.hand("Photon Sanctuary", 0);
        for (int i = 0; i < 4; i++) d.monster("Beaver Warrior", 0);
        d.assertNeverOffered(0, s);
    }

    // ------------------------------------------------------------------ Photon Current

    @Test
    void currentAddsTheAttackersAtkToALightDragon() {
        RealDuel d = main();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance dragon = d.monster("Photon Lizard", 0), current = d.setCard("Photon Current", 0);
        CardInstance giant = d.monster("Gogogo Giant", 1);
        d.toBattle(2);
        attack(d, giant, dragon);
        d.windowFor(0);
        d.activate(0, current);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, giant));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertEquals(900, d.atk(dragon), "le bonus s'arrête à la fin de la Damage Step");
        assertEquals(8000 - 0, d.lp(0));
        assertEquals(8000 - 900, d.lp(1));
    }

    @Test
    void currentNeedsALightDragon() {
        RealDuel d = main();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance w = d.monster("Photon Crusher", 0), current = d.setCard("Photon Current", 0);
        d.toBattle(2);
        attack(d, d.monster("Gogogo Giant", 1), w);
        assertFalse(d.canUse(0, current));
    }

    // ------------------------------------------------------------------ Acid Golem

    private static CardInstance golem(RealDuel d, int units) { return xyz(d, "Number 30: Acid Golem of Destruction", 0, units); }

    @Test
    void golemAsksToDetachOrPayInEachStandby() {
        RealDuel d = main();
        CardInstance g = golem(d, 1);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1, units(d, g), "seulement à VOTRE Standby Phase");
        toUpkeep(d);
        untilQuestion(d);
        option(d, 0);
        d.settle();
        assertEquals(0, units(d, g));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void golemsOwnerChoosesWhichMaterialToDetach() {
        RealDuel d = main();
        CardInstance g = golem(d, 2);
        d.advanceTo(2, Phase.MAIN1);
        toUpkeep(d);
        untilQuestion(d);
        option(d, 0);
        var q = (com.ygocraft.engine.decision.PendingDecision.SelectCards) d.decision();
        assertEquals("ygocraft.select.detach_effect", q.promptKey());
        assertEquals(2, q.candidates().size());
        int second = q.candidates().get(1);
        d.ok(0, new Action.Select(java.util.List.of(second)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(second).zone());
        assertEquals(1, units(d, g));
    }

    @Test
    void golemCanTakeTheDamageAndCostsNothingElse() {
        RealDuel d = main();
        CardInstance g = golem(d, 1);
        d.advanceTo(2, Phase.MAIN1);
        toUpkeep(d);
        untilQuestion(d);
        option(d, 1);
        d.settle();
        assertEquals(1, units(d, g));
        assertEquals(6000, d.lp(0));
    }

    @Test
    void golemWithoutMaterialsBurnsAndCannotAttack() {
        RealDuel d = main();
        CardInstance g = golem(d, 0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(6000, d.lp(0));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(g.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void golemLocksYourSpecialSummons() {
        RealDuel d = main();
        golem(d, 1);
        CardInstance thrasher = d.hand("Photon Thrasher", 0);
        d.monster("Beaver Warrior", 0);
        d.e.state().moveCard(d.onField(0, "Beaver Warrior"), ZoneType.GRAVEYARD, 0, -1);
        CardInstance sanctuary = d.hand("Photon Sanctuary", 0);
        d.activate(0, sanctuary);
        d.settle();
        assertTrue(tokens(d).isEmpty(), "aucune Invocation Spéciale, Jetons compris");
        assertFalse(tryProcedure(d, 0, thrasher));
    }

    // ------------------------------------------------------------------ Gagaga Gardna

    @Test
    void gardnaComesOutOnADirectAttack() {
        RealDuel d = main();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance g = d.hand("Gagaga Gardna", 0);
        d.toBattle(2);
        attack(d, d.monster("Gogogo Giant", 1), null);
        fire(d, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
    }

    @Test
    void gardnaDiscardsToSurviveThatBattle() {
        RealDuel d = main();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance g = d.monster("Gagaga Gardna", 0), a = d.monster("Photon Wyvern", 1);
        d.toBattle(2);
        attack(d, a, g);
        int hand = d.handSize(0);
        fire(d, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertEquals(hand - 1, d.handSize(0));
    }

    @Test
    void gardnaDiesIfYouDoNotDiscard() {
        RealDuel d = main();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance g = d.monster("Gagaga Gardna", 0);
        d.toBattle(2);
        attack(d, d.monster("Photon Wyvern", 1), g);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
    }

    // ------------------------------------------------------------------ Neo Galaxy-Eyes

    private static CardInstance neo(RealDuel d, String material) {
        CardInstance n = extra(d, "Neo Galaxy-Eyes Photon Dragon", 0);
        summonXyz(d, 0, n, d.monster(material, 0), d.monster("Galaxy-Eyes Photon Dragon", 0), d.monster("Galaxy-Eyes Photon Dragon", 0));
        d.settle();
        return n;
    }

    @Test
    void neoNegatesTheOtherFaceUpCardsWhenSummonedWithGalaxyEyes() {
        RealDuel d = main();
        CardInstance tiger = d.monster("Photon Sabre Tiger", 1);
        assertEquals(1200, d.atk(tiger));
        neo(d, "Galaxy-Eyes Photon Dragon");
        assertEquals(2000, d.atk(tiger), "-800 annulé");
    }

    @Test
    void neoDoesNotNegateCardsThatArriveLater() {
        RealDuel d = main();
        neo(d, "Galaxy-Eyes Photon Dragon");
        assertEquals(1200, d.atk(d.monster("Photon Sabre Tiger", 1)));
    }

    @Test
    void neoDetachesEveryOpposingMaterialAndAttacksThatManyTimes() {
        RealDuel d = main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance n = neo(d, "Galaxy-Eyes Photon Dragon");
        CardInstance foe = xyz(d, "Number 39: Utopia", 1, 2);
        CardInstance other = xyz(d, "Number 25: Force Focus", 1, 1);
        d.activate(0, n);
        d.settleOneForTest();
        d.settle();
        assertEquals(0, units(d, foe));
        assertEquals(0, units(d, other));
        assertEquals(4500 + 1500, d.atk(n));
        d.toBattle(3);
        d.e.state().setLifePoints(1, 20000);
        for (CardInstance c : List.copyOf(d.e.state().player(1).monsters())) d.e.state().moveCard(c, ZoneType.GRAVEYARD, 1, -1);
        for (int i = 0; i < 3; i++) {
            attack(d, n, null);
            d.settle();
        }
        assertEquals(20000 - 3 * 6000, d.lp(1));
        assertFalse(d.submit(0, new Action.DeclareAttack(n.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    // ------------------------------------------------------------------ Shark Drake

    @Test
    void sharkDrakeRevivesItsVictimOnTheOpponentsSideAndAttacksAgain() {
        RealDuel d = main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance shark = xyz(d, "Number 32: Shark Drake", 0, 1), victim = d.monster("Gogogo Golem", 1);
        d.toBattle(3);
        attack(d, shark, victim);
        fire(d, shark);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, victim));
        assertEquals(1, d.e.state().card(victim.uid).controller());
        assertEquals(800, d.atk(victim));
        attack(d, shark, victim);
        d.settle();
        assertEquals(8000 - 1000 - 2000, d.lp(1));
    }

    @Test
    void sharkDrakeNeedsAMaterial() {
        RealDuel d = main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance shark = xyz(d, "Number 32: Shark Drake", 0, 0), victim = d.monster("Gogogo Golem", 1);
        d.toBattle(3);
        attack(d, shark, victim);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, victim));
    }

    // ------------------------------------------------------------------ Photon Strike Bounzer

    @Test
    void bounzerNegatesAnOpposingMonsterEffectAndBurns() {
        RealDuel d = main();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance b = xyz(d, "Photon Strike Bounzer", 0, 2), lizard = d.monster("Photon Lizard", 1);
        d.deck("Photon Crusher", 1);
        d.activate(1, lizard);
        d.windowFor(0);
        d.activate(0, b);
        d.settle();
        assertEquals(1, units(d, b));
        assertEquals(7000, d.lp(1));
        assertEquals(1, d.e.state().player(1).deck().stream().filter(c -> c.data.name().equals("Photon Crusher")).count());
    }

    @Test
    void bounzerIgnoresYourOwnMonsterEffects() {
        RealDuel d = main();
        CardInstance b = xyz(d, "Photon Strike Bounzer", 0, 2), lizard = d.monster("Photon Lizard", 0);
        d.deck("Photon Crusher", 0);
        d.activate(0, lizard);
        assertFalse(d.canUse(0, b));
    }

    // ------------------------------------------------------------------ Papilloperative

    @Test
    void papilloperativeForcesADefenderIntoAttackAndWeakensIt() {
        RealDuel d = main();
        CardInstance p = xyz(d, "Photon Papilloperative", 0, 2);
        CardInstance wall = d.monster("Gogogo Golem", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.monster("Beaver Warrior", 1);
        d.activate(0, p, wall);
        d.settle();
        assertTrue(now(d, wall).position().isAttack());
        assertEquals(1200, d.atk(wall));
        assertEquals(1, units(d, p));
    }

    // ------------------------------------------------------------------ Force Focus

    @Test
    void forceFocusNegatesAHighLevelEffectMonsterUntilTheEndOfTurn() {
        RealDuel d = main();
        CardInstance f = xyz(d, "Number 25: Force Focus", 0, 2);
        CardInstance low = d.monster("Photon Sabre Tiger", 1), big = d.monster("Photon Wyvern", 1), golem = d.monster("Gogogo Golem", 1);
        CardInstance girl = d.monster("Gagaga Girl", 1);
        var offered = d.offer(0, f).orElseThrow().targetCandidates();
        assertTrue(offered.contains(big.uid));
        assertFalse(offered.contains(low.uid) || offered.contains(golem.uid) || offered.contains(girl.uid));
        d.activate(0, f, big);
        d.settle();
        assertEquals(1, units(d, f));
    }

    // ------------------------------------------------------------------ Big Eye

    @Test
    void bigEyeStealsAMonsterAndCannotAttackThatTurn() {
        RealDuel d = main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance eye = xyz(d, "Number 11: Big Eye", 0, 2), prey = d.monster("Gogogo Golem", 1);
        d.activate(0, eye, prey);
        d.settle();
        assertEquals(0, d.e.state().card(prey.uid).controller());
        assertEquals(1, units(d, eye));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(eye.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.ok(0, new Action.DeclareAttack(prey.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(0, d.e.state().card(prey.uid).controller(), "contrôle définitif");
        d.toBattle(5);
        d.ok(0, new Action.DeclareAttack(eye.uid, Action.DeclareAttack.DIRECT));
    }

    // ------------------------------------------------------------------ Lucky Straight

    private static CardInstance straight(RealDuel d) { return xyz(d, "Number 7: Lucky Straight", 0, 3); }

    @Test
    void luckyStraightRollsItsAttackUntilTheOpponentsEndPhase() {
        boolean seven = false, other = false;
        for (long seed = 0; seed < 60 && !(seven && other); seed++) {
            RealDuel d = new RealDuel(seed);
            d.advanceTo(1, Phase.MAIN1);
            CardInstance s = straight(d);
            d.activate(0, s);
            d.settleOneForTest();
            var rolls = d.events(com.ygocraft.engine.event.DuelEvent.DiceRolled.class);
            if (rolls.size() < 2) { d.passAll(); rolls = d.events(com.ygocraft.engine.event.DuelEvent.DiceRolled.class); }
            d.passAll();
            rolls = d.events(com.ygocraft.engine.event.DuelEvent.DiceRolled.class);
            int a = rolls.get(rolls.size() - 2).value(), b = rolls.getLast().value();
            if (a + b == 7) {
                seven = true;
                assertInstanceOf(PendingDecision.SelectCards.class, d.decision(), "choix d'un des trois effets");
            } else other = true;
            d.settle();
            if (a + b != 7) {
                assertEquals(Math.max(a, b) * 700, d.atk(s));
                d.advanceTo(2, Phase.MAIN1);
                assertEquals(Math.max(a, b) * 700, d.atk(s));
                d.advanceTo(3, Phase.MAIN1);
                assertEquals(700, d.atk(s));
            }
        }
        assertTrue(seven && other, "les deux cas ont été vus");
    }

    @Test
    void luckyStraightJackpotOptions() {
        int seen = 0;
        for (long seed = 0; seed < 200 && seen < 7; seed++) {
            for (int option = 0; option < 3; option++) {
                if ((seen & 1 << option) != 0) continue;
                RealDuel d = new RealDuel(seed);
                d.advanceTo(1, Phase.MAIN1);
                CardInstance s = straight(d), foe = d.monster("Gogogo Golem", 1), revived = d.grave("Gogogo Giant", 0);
                d.activate(0, s);
                d.settleOneForTest();
                d.passAll();
                var rolls = d.events(com.ygocraft.engine.event.DuelEvent.DiceRolled.class);
                if (rolls.getLast().value() + rolls.get(rolls.size() - 2).value() != 7) break;
                int hand = d.handSize(0);
                option(d, option);
                if (option == 1) pick(d, revived);
                d.settle();
                switch (option) {
                    case 0 -> { assertEquals(ZoneType.GRAVEYARD, zone(d, foe)); assertEquals(ZoneType.MONSTER_ZONE, zone(d, s)); }
                    case 1 -> assertEquals(ZoneType.MONSTER_ZONE, zone(d, revived));
                    default -> { assertEquals(hand + 1, d.handSize(0)); assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe)); }
                }
                seen |= 1 << option;
            }
        }
        assertEquals(7, seen, "les trois effets ont été essayés");
    }
}
