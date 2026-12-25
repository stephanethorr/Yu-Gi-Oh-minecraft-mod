package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Extreme Victory, lot B : monstres Junk / Morphtronic / Karakuri / Scrap. */
class ExvcBCardsTest {
    static final String KOMACHI = "Karakuri Komachi mdl 224 \"Ninishi\"", NINJA = "Karakuri Ninja mdl 7749 \"Nanashick\"",
            NISAMU = "Karakuri Soldier mdl 236 \"Nisamu\"", STAPLEN = "Morphtronic Staplen", LANTRON = "Morphtronic Lantron";

    @Test
    void junkServantNeedsAJunkMonster() {
        RealDuel d = turn(3);
        CardInstance servant = d.hand("Junk Servant", 0);
        assertFalse(tryProcedure(d, 0, servant));
        d.monster("Junk Synchron", 1);
        assertFalse(tryProcedure(d, 0, servant), "le sien");
        d.monster("Junk Synchron", 0);
        procedure(d, 0, servant);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, servant));
        normal(d, 0, d.hand("Battle Ox", 0));
    }

    @Test
    void unknownSynchronOncePerDuelAndOnlyWhenAlone() {
        RealDuel d = turn(3);
        CardInstance a = d.hand("Unknown Synchron", 0), b = d.hand("Unknown Synchron", 0);
        assertFalse(tryProcedure(d, 0, a), "l'adversaire n'a pas de monstre");
        d.monster("Battle Ox", 1);
        procedure(d, 0, a);
        d.settle();
        assertFalse(tryProcedure(d, 0, b), "monstre contrôlé");
        d.e.state().moveCard(now(d, a), ZoneType.GRAVEYARD, 0, -1);
        assertFalse(tryProcedure(d, 0, b), "une fois par duel");
        normal(d, 0, b);                                                  // l'Invocation Normale reste permise
    }

    @Test
    void lantronInAttackReflectsOpponentEffectDamage() {
        RealDuel d = turn(3);
        d.monster(LANTRON, 0);
        d.endTurn();
        d.activate(1, d.setCard("Hinotama", 1));
        d.passAll();
        assertEquals(8000, d.lp(0));
        assertEquals(7500, d.lp(1));
    }

    @Test
    void lantronDefeatedInDefenseStopsBattleDamageForTheTurn() {
        RealDuel d = turn(3);
        CardInstance lantron = d.monster(LANTRON, 0, DEF);
        d.monster("Battle Ox", 0);
        d.endTurn();
        CardInstance skull = d.monster("Summoned Skull", 1), elf = d.monster("Gemini Elf", 1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(skull.uid, lantron.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, lantron));
        CardInstance ox = d.onField(0, "Battle Ox");
        d.ok(1, new Action.DeclareAttack(elf.uid, ox.uid));
        d.settle();
        assertEquals(8000, d.lp(0));
    }

    @Test
    void staplenInAttackForcesAttacksOnItAndWeakensItsKiller() {
        RealDuel d = turn(3);
        CardInstance staplen = d.monster(STAPLEN, 0), other = d.monster("Kuriboh", 0);
        d.endTurn();
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(skull.uid, other.uid)).accepted());
        d.ok(1, new Action.DeclareAttack(skull.uid, staplen.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, staplen));
        assertEquals(2200, d.atk(skull));
    }

    @Test
    void staplenInDefenseSurvivesThenFlipsTheAttacker() {
        RealDuel d = turn(3);
        CardInstance staplen = d.monster(STAPLEN, 0, DEF);
        d.endTurn();
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(skull.uid, staplen.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, staplen));
        assertEquals(DEF, now(d, skull).position());
        assertEquals(ATK, now(d, staplen).position());
        assertEquals(8000, d.lp(0));
    }

    @Test
    void komachiGivesOneExtraKarakuriSummonAndChangesPositionWhenAttacked() {
        RealDuel d = turn(3);
        d.monster(KOMACHI, 0);
        d.monster(KOMACHI, 0);
        normal(d, 0, d.hand("Battle Ox", 0));
        d.settle();
        CardInstance a = d.hand(NISAMU, 0), b = d.hand(NISAMU, 0), elf = d.hand("Gemini Elf", 0);
        assertFalse(tryNormal(d, 0, elf), "Karakuri seulement");
        normal(d, 0, a);
        d.settle();
        assertFalse(tryNormal(d, 0, b), "une seule en plus, même avec deux Ninishi");
        d.endTurn();
        CardInstance ox = d.monster("Battle Ox", 1);
        d.toBattle(4);
        CardInstance komachi = d.onField(0, KOMACHI);
        int before = d.lp(1);
        d.ok(1, new Action.DeclareAttack(ox.uid, komachi.uid));
        d.settle();
        assertEquals(DEF, now(d, komachi).position());
        assertEquals(before - 200, d.lp(1));
    }

    @Test
    void ninjaDrawsForEachDefenseKarakuri() {
        RealDuel d = turn(3);
        d.monster(NISAMU, 0, DEF);
        d.monster(KOMACHI, 0, DEF);
        d.monster("Battle Ox", 1, DEF);
        d.monster("Kuriboh", 0);
        CardInstance ninja = d.hand(NINJA, 0);
        int hand = d.handSize(0);
        normal(d, 0, ninja, d.onField(0, "Kuriboh"));
        fire(d, ninja);
        d.settle();
        assertEquals(hand - 1 + 2, d.handSize(0));
        assertTrue(RealDuel.scripts().effectsOf(RealDuel.card(NINJA).id()).size() > 1);
    }

    @Test
    void scrapKongDestroysItselfAndRecoversAnotherScrap() {
        RealDuel d = turn(3);
        CardInstance soldier = d.grave("Scrap Beast", 0);
        d.grave("Scrap Kong", 0);
        CardInstance kong = d.hand("Scrap Kong", 0);
        normal(d, 0, kong);
        d.settleOneForTest();                                            // destruction obligatoire
        fire(d, kong, soldier);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, kong));
        assertEquals(ZoneType.HAND, zone(d, soldier));
    }

    @Test
    void orthrosDestroysAScrapWhenSummonedItsWayAndRecovers() {
        RealDuel d = turn(3);
        CardInstance orthros = d.hand("Scrap Orthros", 0);
        assertFalse(tryProcedure(d, 0, orthros));
        assertFalse(tryNormal(d, 0, orthros));
        CardInstance beast = d.monster("Scrap Beast", 0);
        procedure(d, 0, orthros);
        fire(d, orthros, beast);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, beast));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, orthros));
    }

    @Test
    void orthrosMayTargetItselfAndCannotRecoverItself() {
        RealDuel d = turn(3);
        CardInstance orthros = d.hand("Scrap Orthros", 0);
        d.monster("Scrap Beast", 0);
        CardInstance other = d.grave("Scrap Searcher", 0);
        procedure(d, 0, orthros);
        fire(d, orthros, now(d, orthros));
        fire(d, now(d, orthros), other);
        d.settle();                                                       // refuse l'effet optionnel de Searcher
        assertEquals(ZoneType.HAND, zone(d, other));
        assertEquals(ZoneType.GRAVEYARD, zone(d, orthros));
    }

    @Test
    void junkBerserkerBanishesJunkToDrainAndDestroysDefenseMonsters() {
        RealDuel d = turn(3);
        CardInstance berserker = d.monster("Junk Berserker", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, berserker));
        CardInstance junk = d.grave("Junk Synchron", 0);
        d.activate(0, berserker, skull);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, junk));
        assertEquals(2500 - 1300, d.atk(skull));
        d.endTurn();
        assertEquals(1200, d.atk(skull), "permanent");
        d.endTurn();
        CardInstance wall = d.monster("Giant Soldier of Stone", 1, DOWN);
        wall.setFaceUp(false);
        attack(d, berserker, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
        assertEquals(8000, d.lp(1));
    }
}
