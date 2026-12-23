package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.SubmitResult;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.PgdBatchDTest.neverOffered;
import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.zone;
import static com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK;
import static com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE;
import static org.junit.jupiter.api.Assertions.*;

/** POTD, lot A, monstres. */
class PotdBatchATest {
    static final String HERO = "Destiny HERO - ";

    static CardInstance faceUp(RealDuel d, String name, int p) {
        CardInstance c = d.setCard(name, p);
        c.setFaceUp(true);
        return c;
    }

    static SubmitResult procedure(RealDuel d, int p, CardInstance c, CardInstance... mats) {
        return d.submit(p, new Action.ProcedureSummon(c.uid, Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE));
    }

    /** Passe tout jusqu'à ce choix, puis répond avec ces cartes. */
    static void answer(RealDuel d, String prompt, Integer... uids) {
        for (int i = 0; i < 60; i++) {
            if (d.decision() instanceof PendingDecision.SelectCards s && s.promptKey().equals(prompt)) {
                d.ok(s.player(), new Action.Select(List.of(uids)));
                return;
            }
            d.settleOneForTest();
        }
        fail("choix jamais demandé : " + prompt);
    }

    static com.ygocraft.engine.state.BattlePosition position(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).position(); }

    static boolean attackRefused(RealDuel d, int p, CardInstance a, CardInstance t) {
        return !d.submit(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid)).accepted();
    }

    @Test
    void doubleDudeAttacksTwiceThenLeavesTwoTokens() {
        RealDuel d = new RealDuel();
        CardInstance dude = d.monster(HERO + "Double Dude", 0), hole = d.hand("Dark Hole", 1);
        d.toBattle(3);
        attack(d, 0, dude, null);
        d.settle();
        attack(d, 0, dude, null);
        d.settle();
        assertEquals(6000, d.lp(1));
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dude));
        d.toTrigger(dude);
        assertEquals(5, d.e.state().turnNumber());
        fire(d, dude, "double");
        d.settle();
        assertEquals(2, d.e.state().player(0).monsters().stream().filter(c -> c.data.name().equals("Double Dude Token")).count());
        d.advanceTo(7, Phase.MAIN1);
        assertEquals(2, d.e.state().player(0).monsters().size(), "une seule fois : détruit avant la Standby Phase précédente");
    }

    @Test
    void defenderMakesTheOpponentDrawOnlyInDefense() {
        RealDuel d = new RealDuel();
        CardInstance def = d.monster(HERO + "Defender", 0, FACE_UP_DEFENSE);
        int before = d.handSize(1);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(before + 2, d.handSize(1), "pioche normale + Defender");
        def.setPosition(FACE_UP_ATTACK);
        int again = d.e.state().player(1).deck().size();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(again - 1, d.e.state().player(1).deck().size());
    }

    @Test
    void dogmaNeedsADestinyHeroAndHalvesOnce() {
        RealDuel d = new RealDuel();
        CardInstance dogma = d.hand(HERO + "Dogma", 0), a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0),
                c = d.monster("Beaver Warrior", 0), hero = d.monster(HERO + "Defender", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(procedure(d, 0, dogma, a, b, c).accepted());
        assertTrue(procedure(d, 0, dogma, a, b, hero).accepted());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(4000, d.lp(1));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(4000, d.lp(1));
    }

    @Test
    void bladeMasterBoostsFromTheHandInTheOpponentsBattlePhase() {
        RealDuel d = new RealDuel();
        CardInstance blade = d.hand(HERO + "Blade Master", 0), dude = d.monster(HERO + "Double Dude", 0), atk = d.monster("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.canUse(0, blade));
        d.toBattle(2);
        attack(d, 1, atk, dude);
        d.untilOffered(0, blade);
        d.activate(0, blade);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, blade));
        assertEquals(ZoneType.GRAVEYARD, zone(d, atk), "1800 contre 1200");
        assertEquals(8000 - 600, d.lp(1));
    }

    @Test
    void fearMongerRevivesAnotherDestinyHero() {
        RealDuel d = new RealDuel();
        CardInstance fear = d.monster(HERO + "Fear Monger", 0), other = d.grave(HERO + "Defender", 0), atk = d.monster("Beaver Warrior", 1);
        CardInstance twin = d.grave(HERO + "Fear Monger", 0);
        d.toBattle(2);
        attack(d, 1, atk, fear);
        d.toTrigger(fear);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(List.of(other.uid), t.trigger().targetCandidates());
        fire(d, fear, "fear", other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        assertEquals(ZoneType.GRAVEYARD, zone(d, twin));
    }

    @Test
    void dasherTributesRestsAndSummonsADrawnMonsterOnce() {
        RealDuel d = new RealDuel();
        CardInstance dash = d.monster(HERO + "Dasher", 0), food = d.monster("Beaver Warrior", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, dash);
        answer(d, "ygocraft.select.tribute", food.uid);
        d.settle();
        assertEquals(3100, d.atk(dash));
        d.toBattle(3);
        attack(d, 0, dash, null);
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(FACE_UP_DEFENSE, position(d, dash));

        RealDuel d2 = new RealDuel();
        CardInstance g = d2.grave(HERO + "Dasher", 0);
        d2.toTrigger(g);
        assertEquals(3, d2.e.state().turnNumber());
        fire(d2, g, "dasher");
        d2.settle();
        assertEquals(1, d2.e.state().player(0).monsters().size());
        d2.advanceTo(5, Phase.MAIN1);
        assertEquals(1, d2.log.stream().filter(e -> e instanceof com.ygocraft.engine.event.DuelEvent.ChainLinkAdded a && a.uid() == g.uid).count());
    }

    @Test
    void submarineroidDealsItsOriginalAtkDirectly() {
        RealDuel d = new RealDuel();
        CardInstance sub = d.monster("Submarineroid", 0);
        d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Axe of Despair", 0), sub);
        d.settle();
        assertEquals(1800, d.atk(sub));
        d.toBattle(3);
        attack(d, 0, sub, null);
        fire(d, sub, "dive");
        d.settle();
        assertEquals(8000 - 800, d.lp(1));
        assertEquals(FACE_UP_DEFENSE, position(d, sub));
    }

    @Test
    void rescueroidReturnsARoidAndAmbulanceroidSummonsIt() {
        RealDuel d = new RealDuel();
        CardInstance rescue = d.monster("Rescueroid", 0), amb = d.monster("Ambulanceroid", 0), sub = d.monster("Submarineroid", 0),
                atk = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        attack(d, 1, atk, sub);
        fire(d, rescue, "rescue");
        fire(d, amb, "ambulance");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sub));
    }

    @Test
    void rescueroidIgnoresOtherMonsters() {
        RealDuel d = new RealDuel();
        CardInstance rescue = d.monster("Rescueroid", 0), av = d.monster("Elemental HERO Avian", 0), atk = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        attack(d, 1, atk, av);
        neverOffered(d, rescue, "rescue");
        assertEquals(ZoneType.GRAVEYARD, zone(d, av));
    }

    @Test
    void decoyroidIsTheOnlyFaceUpTarget() {
        RealDuel d = new RealDuel();
        CardInstance decoy = d.monster("Decoyroid", 0), av = d.monster("Elemental HERO Avian", 0), atk = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        assertTrue(attackRefused(d, 1, atk, av));
        attack(d, 1, atk, decoy);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, decoy));
    }

    @Test
    void ambulanceRescueroidRevivesInDefense() {
        RealDuel d = new RealDuel();
        CardInstance big = d.monster("Ambulance Rescueroid", 0), av = d.monster("Elemental HERO Avian", 0), atk = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        attack(d, 1, atk, av);
        fire(d, big, "rescue");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, av));
        assertEquals(FACE_UP_DEFENSE, position(d, av));
    }

    @Test
    void jumboDrillAndBitelonPierce() {
        for (var x : List.of(List.of("Super Vehicroid Jumbo Drill", "3000"), List.of("Bitelon", "2400"))) {
            RealDuel d = new RealDuel();
            CardInstance a = d.monster(x.get(0), 1), wall = d.monster("Beaver Warrior", 0, FACE_UP_DEFENSE);
            d.toBattle(2);
            attack(d, 1, a, wall);
            d.settle();
            assertEquals(8000 - Integer.parseInt(x.get(1)) + 1500, d.lp(0), x.get(0));
        }
    }

    @Test
    void flareScarabCountsOpposingSpellsAndTraps() {
        RealDuel d = new RealDuel();
        CardInstance s = d.monster("Neo-Spacian Flare Scarab", 0);
        d.setCard("Trap Hole", 1);
        faceUp(d, "Dark City", 0);
        d.setCard("Trap Hole", 1);
        assertEquals(500 + 800, d.atk(s));
    }

    @Test
    void blackPteraReturnsUnlessDestroyedByBattle() {
        RealDuel d = new RealDuel();
        CardInstance p = d.monster("Black Ptera", 0), hole = d.hand("Dark Hole", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, p));
        RealDuel d2 = new RealDuel();
        CardInstance q = d2.monster("Black Ptera", 0), atk = d2.monster("Beaver Warrior", 1);
        d2.toBattle(2);
        attack(d2, 1, atk, q);
        d2.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d2, q));
    }

    @Test
    void blackStegoTurnsToDefenseWhenAttacked() {
        RealDuel d = new RealDuel();
        CardInstance s = d.monster("Black Stego", 0), atk = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        attack(d, 1, atk, s);
        d.settle();
        assertEquals(FACE_UP_DEFENSE, position(d, s));
        assertEquals(8000 - 800, d.lp(1), "1200 contre 2000 DEF");
    }

    @Test
    void ultimateTyrannoGoesFirstAndAttacksEveryMonster() {
        RealDuel d = new RealDuel();
        CardInstance t = d.monster("Ultimate Tyranno", 0), other = d.monster("Beaver Warrior", 0);
        CardInstance a = d.monster("Elemental HERO Avian", 1), b = d.monster("Elemental HERO Avian", 1);
        d.toBattle(3);
        assertTrue(attackRefused(d, 0, other, a));
        attack(d, 0, t, a);
        d.settle();
        assertTrue(attackRefused(d, 0, other, b));
        attack(d, 0, t, b);
        d.settle();
        assertEquals(8000 - 4000, d.lp(1));
        attack(d, 0, other, null);
        d.settle();
        assertEquals(8000 - 4000 - 1200, d.lp(1), "le Tyranno ne peut plus attaquer : les autres le peuvent");
    }

    @Test
    void miracleJurassicEggCountsAndHatches() {
        RealDuel d = new RealDuel();
        CardInstance egg = d.monster("Miracle Jurassic Egg", 0), t1 = d.monster("Uraby", 0), t2 = d.monster("Uraby", 0),
                four = d.deck("Black Stego", 0), big = d.deck("Ultimate Tyranno", 0);
        CardInstance a1 = d.monster("Summoned Skull", 1), a2 = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        for (CardInstance[] x : new CardInstance[][]{{a1, t1}, {a2, t2}}) {
            attack(d, 1, x[0], x[1]);
            d.settle();
        }
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, egg);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        assertEquals(List.of(four.uid), ((PendingDecision.SelectCards) d.decision()).candidates(), "4 compteurs : Niveau 4 au plus");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, four));
        assertEquals(ZoneType.DECK, zone(d, big));
        assertEquals(ZoneType.GRAVEYARD, zone(d, egg));
    }

    @Test
    void miracleJurassicEggCannotBeBanished() {
        RealDuel d = new RealDuel();
        CardInstance egg = d.monster("Miracle Jurassic Egg", 0), other = d.monster("Beaver Warrior", 0);
        CardInstance bomb = d.hand("Dark Core", 1);
        d.hand("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, bomb, egg);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, egg));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    @Test
    void babycerasaurusRecruitsWhenDestroyedByAnEffect() {
        RealDuel d = new RealDuel();
        CardInstance baby = d.monster("Babycerasaurus", 0), four = d.deck("Black Stego", 0), hole = d.hand("Dark Hole", 0);
        d.deck("Ultimate Tyranno", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, baby));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, four));
    }
}
