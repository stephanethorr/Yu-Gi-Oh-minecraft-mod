package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.DrevCTest.start;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Duelist Revolution lot C : Ally of Justice et Liberty at Last! */
class DrevCAllyTest {
    @Test
    void cycloneReturnsAsManySpellTrapsAsFaceUpTuners() {
        RealDuel d = start(1);
        CardInstance cc = d.monster("Ally of Justice Cyclone Creator", 0), other = d.monster("Fabled Raven", 1),
                a = d.setCard("Mirror Force", 1), b = d.setCard("Jar of Greed", 1), c = d.setCard("Jar of Greed", 0), cost = d.hand("Beaver Warrior", 0);
        var offer = d.offer(0, cc).orElseThrow();
        assertEquals(3, offer.targetCandidates().size());
        assertFalse(d.submit(0, new Action.Activate(cc.uid, offer.effectKey(), java.util.List.of(a.uid))).accepted(), "2 Syntoniseurs : 2 cartes");
        d.activate(0, cc, a, c);
        pick(d, cost);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, c));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, b));
    }

    @Test
    void nullfierNegatesALightMonsterAfterDamageCalculation() {
        RealDuel d = start(3);
        CardInstance nul = d.monster("Ally of Justice Nullfier", 0), beaver = d.monster("Beaver Warrior", 0),
                marsh = d.monster("Marshmallon", 1, DEF);
        attack(d, nul, marsh);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, marsh), "son effet s'applique encore pendant ce calcul");
        attack(d, beaver, marsh);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, marsh), "annulé : détruit au combat");
    }

    @Test
    void nullfierNegatesTheMonsterItDestroys() {
        RealDuel d = start(3);
        CardInstance nul = d.monster("Ally of Justice Nullfier", 0), angel = d.monster("Shining Angel", 1);
        onDeck(d, "Shining Angel", 1);
        attack(d, nul, angel);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, angel));
        assertNull(d.onField(1, "Shining Angel"), "pas de recrutement");
    }

    @Test
    void searcherTurnsAFaceDownMonsterToAttackWithoutFlip() {
        RealDuel d = start(1);
        CardInstance searcher = d.monster("Ally of Justice Searcher", 0), bug = d.monster("Man-Eater Bug", 1, DOWN);
        assertFalse(d.canUse(0, searcher));
        CardInstance cost = d.hand("Beaver Warrior", 0);
        d.activate(0, searcher, bug);
        pick(d, cost);
        d.settle();
        assertEquals(ATK, now(d, bug).position());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, searcher), "effet FLIP non activé");
        assertFalse(d.canUse(0, searcher));
    }

    @Test
    void enemyCatcherTakesASetMonsterUntilTheEndPhase() {
        RealDuel d = start(1);
        CardInstance catcher = d.hand("Ally of Justice Enemy Catcher", 0), t1 = d.monster("Beaver Warrior", 0),
                set = d.monster("Man-Eater Bug", 1, DOWN);
        d.monster("Mystical Elf", 1);
        normal(d, 0, catcher, t1);
        fire(d, catcher, set);
        d.settle();
        assertEquals(0, now(d, set).controller());
        assertEquals(DOWN, now(d, set).position());
        d.endTurn();
        assertEquals(1, now(d, set).controller());
    }

    @Test
    void thunderArmorPiercesForAttackingAlliesAndCannotBeSpecialSummoned() {
        RealDuel d = start(3);
        CardInstance armor = d.monster("Ally of Justice Thunder Armor", 0), searcher = d.monster("Ally of Justice Searcher", 0),
                beaver = d.monster("Beaver Warrior", 0), a = d.monster("Beaver Warrior", 1, DEF), b = d.monster("Kuriboh", 1, DEF);
        attack(d, searcher, b);
        d.settle();
        assertEquals(8000 - (1400 - 200), d.lp(1));
        CardInstance revive = d.grave("Ally of Justice Thunder Armor", 0), mr = d.hand("Monster Reborn", 0);
        d.advanceTo(3, Phase.MAIN2);
        assertFalse(d.offer(0, mr).map(o -> o.targetCandidates().contains(revive.uid)).orElse(false));
    }

    @Test
    void cosmicGatewayNeedsTwoOpponentMonstersIncludingALight() {
        RealDuel d = start(1);
        CardInstance gate = d.hand("Ally of Justice Cosmic Gateway", 0);
        d.monster("Mystical Elf", 1);
        assertFalse(tryProcedure(d, 0, gate));
        d.monster("Beaver Warrior", 1);
        procedure(d, 0, gate);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gate));
    }

    @Test
    void cosmicGatewayNeedsALightMonster() {
        RealDuel d = start(1);
        CardInstance gate = d.hand("Ally of Justice Cosmic Gateway", 0);
        d.monster("Beaver Warrior", 1);
        d.monster("Beaver Warrior", 1);
        assertFalse(tryProcedure(d, 0, gate));
    }

    @Test
    void fieldMarshalDrawsForKillingAFaceDownMonsterOnly() {
        RealDuel d = start(3);
        CardInstance m = d.monster("Ally of Justice Field Marshal", 0), set = d.monster("Beaver Warrior", 1, DOWN), up = d.monster("Kuriboh", 1);
        attack(d, m, set);
        d.settle();
        assertEquals(1, d.handSize(0));
        d.advanceTo(5, Phase.MAIN1);
        int before = d.handSize(0);
        attack(d, m, up);
        d.settle();
        assertEquals(before, d.handSize(0));
    }

    @Test
    void fieldMarshalCannotBeRevived() {
        RealDuel d = start(1);
        CardInstance m = d.grave("Ally of Justice Field Marshal", 0), mr = d.hand("Monster Reborn", 0);
        d.e.state().card(m.uid).markProperlySummoned();
        assertFalse(d.offer(0, mr).map(o -> o.targetCandidates().contains(m.uid)).orElse(false));
    }

    @Test
    void reverseBreakDiesWithALightMonsterAndBreaksSetOnes() {
        RealDuel d = start(3);
        CardInstance rb = d.monster("Ally of Justice Reverse Break", 0), bug = d.monster("Man-Eater Bug", 1, DOWN);
        attack(d, rb, bug);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bug));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rb), "détruit avant d'être retourné : pas d'effet FLIP");
        d.monster("Mystical Elf", 1);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, rb));
    }

    @Test
    void unlimiterDoublesTheOriginalAtkUntilTheEndPhase() {
        RealDuel d = start(1);
        CardInstance un = d.monster("Ally of Justice Unlimiter", 0), searcher = d.monster("Ally of Justice Searcher", 0);
        d.activate(0, un, searcher);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, un));
        assertEquals(2800, d.atk(searcher));
        d.endTurn();
        assertEquals(1400, d.atk(searcher));
    }

    @Test
    void omniWeaponDrawsAndMaySummonADarkMonster() {
        RealDuel d = start(3);
        CardInstance omni = d.monster("Ally of Justice Omni-Weapon", 0), light = d.monster("Mystical Elf", 1);
        onDeck(d, "Ally of Justice Searcher", 0);
        d.e.state().moveCard(d.e.state().player(0).deck().getLast(), ZoneType.DECK, 0, 0);
        attack(d, omni, light);
        fire(d, omni);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(0, new Action.Select(q.candidates()));
        d.settle();
        assertNotNull(d.onField(0, "Ally of Justice Searcher"));
    }

    @Test
    void omniWeaponIgnoresANonLightKill() {
        RealDuel d = start(3);
        CardInstance omni = d.monster("Ally of Justice Omni-Weapon", 0), dark = d.monster("Kuriboh", 1);
        attack(d, omni, dark);
        d.settle();
        assertEquals(0, d.handSize(0));
    }

    @Test
    void quarantineStopsBothPlayersFromSpecialSummoningLight() {
        RealDuel d = start(1);
        CardInstance q = d.monster("Ally of Justice Quarantine", 0), elf = d.grave("Mystical Elf", 0),
                beaver = d.grave("Beaver Warrior", 0), mr = d.hand("Monster Reborn", 0);
        var targets = d.offer(0, mr).orElseThrow().targetCandidates();
        assertFalse(targets.contains(elf.uid));
        assertTrue(targets.contains(beaver.uid));
        d.e.state().moveCard(q, ZoneType.GRAVEYARD, 0, -1);
        assertTrue(d.offer(0, mr).orElseThrow().targetCandidates().contains(elf.uid));
    }

    @Test
    void cycleReaderDiscardsItselfToBanishLightMonstersEvenOnTheOpponentsTurn() {
        RealDuel d = start(2);
        CardInstance cr = d.hand("Ally of Justice Cycle Reader", 0), a = d.grave("Mystical Elf", 1), b = d.grave("Mystical Elf", 1),
                beaver = d.grave("Beaver Warrior", 1);
        d.ok(1, new Action.NextPhase());
        d.untilOffered(0, cr);
        var offer = d.offer(0, cr).orElseThrow();
        assertFalse(offer.targetCandidates().contains(beaver.uid));
        d.activate(0, cr, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cr));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
    }

    @Test
    void decisiveArmorDestroysASetCard() {
        RealDuel d = start(1);
        CardInstance armor = d.monster("Ally of Justice Decisive Armor", 0), trap = d.setCard("Mirror Force", 1);
        assertFalse(d.canUse(0, armor), "aucun LUMIÈRE face recto");
        d.monster("Mystical Elf", 1);
        d.activate(0, armor, "armor#set", trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertFalse(d.canUse(0, armor), "une fois par tour, un seul effet");
    }

    @Test
    void decisiveArmorWipesSpellTraps() {
        RealDuel d = start(1);
        CardInstance armor = d.monster("Ally of Justice Decisive Armor", 0), a = d.setCard("Mirror Force", 1), b = d.setCard("Jar of Greed", 1),
                mine = d.setCard("Jar of Greed", 0), cost = d.hand("Beaver Warrior", 0);
        d.monster("Mystical Elf", 1);
        d.activate(0, armor, "armor#wipe");
        pick(d, cost);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
    }

    @Test
    void decisiveArmorBurnsForTheLightMonstersOfTheHand() {
        RealDuel d = start(1);
        CardInstance armor = d.monster("Ally of Justice Decisive Armor", 0), mine = d.hand("Beaver Warrior", 0),
                light = d.hand("Shining Angel", 1), dark = d.hand("Kuriboh", 1);
        d.monster("Mystical Elf", 1);
        d.activate(0, armor, "armor#hand");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, light));
        assertEquals(ZoneType.HAND, zone(d, dark));
        assertEquals(8000 - 1400, d.lp(1));
    }

    @Test
    void libertyShufflesTwoFaceUpMonstersBackAfterABattleLoss() {
        RealDuel d = start(2);
        CardInstance liberty = d.setCard("Liberty at Last!", 0), mine = d.monster("Kuriboh", 0),
                a = d.monster("Beaver Warrior", 1), b = d.monster("Mystical Elf", 1);
        d.ok(1, new Action.NextPhase());
        d.ok(1, new Action.DeclareAttack(a.uid, mine.uid));
        d.untilOffered(0, liberty);
        d.activate(0, liberty, a, b);
        d.settle();
        assertNull(d.onField(1, "Beaver Warrior"));
        assertNull(d.onField(1, "Mystical Elf"));
        assertTrue(d.e.state().player(1).deck().stream().anyMatch(c -> c.data.name().equals("Mystical Elf")));
    }
}
