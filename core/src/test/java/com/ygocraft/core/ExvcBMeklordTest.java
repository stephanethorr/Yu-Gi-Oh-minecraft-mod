package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Extreme Victory, lot B : les Meklord. */
class ExvcBMeklordTest {
    static final String WISEL = "Meklord Army of Wisel", SKIEL_A = "Meklord Army of Skiel", GRANEL_A = "Meklord Army of Granel",
            ASTERISK = "Meklord Astro Dragon Asterisk", MEKANIKLE = "Meklord Astro Mekanikle", GRANEL = "Meklord Emperor Granel",
            SKIEL = "Meklord Emperor Skiel", FORTRESS = "Meklord Fortress", SYNCHRO = "Goyo Guardian";

    // ------------------------------------------------------------------ Armées

    @Test
    void wiselGainsPerOtherMeklordOnBothSidesAndPierces() {
        RealDuel d = turn(3);
        CardInstance wisel = d.monster(WISEL, 0);
        assertEquals(1800, d.atk(wisel));
        CardInstance skiel = d.monster(SKIEL_A, 0);
        d.monster(GRANEL_A, 1);
        assertEquals(2000, d.atk(wisel));                                  // +100 × 2, pas lui-même
        assertEquals(1600, d.atk(skiel));                                  // Skiel : +200 × 2
        CardInstance wall = d.monster("Giant Soldier of Stone", 1, DEF);   // DEF 2000
        d.e.state().moveCard(d.onField(1, GRANEL_A), ZoneType.DECK, 1, -1);
        assertEquals(1900, d.atk(wisel));
        CardInstance big = d.monster("Summoned Skull", 0);
        attack(d, big, wall);
        d.settle();
        assertEquals(8000, d.lp(1));                                       // pas un Meklord : pas perçant
    }

    @Test
    void wiselGrantsPiercingToAnotherMeklordAttackingDefense() {
        RealDuel d = turn(3);
        CardInstance wisel = d.monster(WISEL, 0);
        CardInstance granel = d.monster(GRANEL_A, 0);                      // 1700 avec Wisel
        CardInstance wall = d.monster("Battle Ox", 1, DEF);                // DEF 1000
        attack(d, granel, wall);
        fire(d, wisel);
        d.settle();
        assertEquals(8000 - 700, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wisel));
    }

    @Test
    void skielRecruitsAMeklordArmyWhenKilledByBattle() {
        RealDuel d = turn(3);
        CardInstance skiel = d.monster(SKIEL_A, 0);
        onDeck(d, GRANEL_A, 0);
        d.endTurn();
        CardInstance ox = d.monster("Summoned Skull", 1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(ox.uid, skiel.uid));
        fire(d, skiel);
        d.passAll();
        d.settle();
        assertNotNull(d.onField(0, GRANEL_A));
    }

    @Test
    void granelArmyHalvesTheAtkOfAnOpponentMonsterUntilEndOfTurn() {
        RealDuel d = turn(3);
        CardInstance skull = d.monster("Summoned Skull", 1);
        CardInstance granel = d.hand(GRANEL_A, 0);
        normal(d, 0, granel);
        fire(d, granel, skull);
        d.settle();
        assertEquals(1250, d.atk(skull));
        d.endTurn();
        assertEquals(2500, d.atk(skull));
    }

    // ------------------------------------------------------------------ Astérisque

    @Test
    void asteriskNeedsThreeMeklordsThenAbsorbsAndBurnsSynchroSummons() {
        RealDuel d = turn(3);
        CardInstance asterisk = d.hand(ASTERISK, 0);
        CardInstance a = d.monster(WISEL, 0), b = d.monster(SKIEL_A, 0);
        assertFalse(tryNormal(d, 0, asterisk));
        assertFalse(tryProcedure(d, 0, asterisk));
        CardInstance c = d.monster(GRANEL_A, 0);
        procedure(d, 0, asterisk);
        fire(d, asterisk, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(1800 + 1200, d.atk(asterisk));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
    }

    @Test
    void asteriskBurnsThePlayerWhoSynchroSummons() {
        RealDuel d = turn(3);
        d.monster(ASTERISK, 0);
        CardInstance tuner = d.monster("Junk Synchron", 0), fodder = d.monster("Speed Warrior", 0);
        CardInstance junk = extra(d, "Junk Warrior", 0);
        SynchroTest.synchro(d, junk, tuner, fodder);
        d.settle();
        assertEquals(7000, d.lp(0));
        assertEquals(8000, d.lp(1));
    }

    // ------------------------------------------------------------------ Mekanikle

    private static CardInstance mekanikle(RealDuel d) {
        CardInstance m = d.hand(MEKANIKLE, 0);
        procedure(d, 0, m, d.hand(WISEL, 0), d.hand(SKIEL_A, 0), d.hand(GRANEL_A, 0));
        d.passAll();
        return now(d, m);
    }

    @Test
    void mekanikleSendsThreeMeklordsFromHandEquipsASynchroAndBurnsWithIt() {
        RealDuel d = turn(3);
        CardInstance m = mekanikle(d);
        assertEquals(ZoneType.MONSTER_ZONE, m.zone());
        assertEquals(3, d.graveSize(0));
        CardInstance goyo = d.monster(SYNCHRO, 1);
        d.activate(0, m, "absorb_synchro", goyo);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, goyo));
        assertEquals(4000 + 2800, d.atk(m));
        assertFalse(d.offer(0, m, "absorb_synchro").isPresent(), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        toUpkeep(d);                                                       // Standby du tour 5
        fire(d, m);
        pick(d, goyo);
        d.passAll();
        assertEquals(8000 - 2800, d.lp(1));
        assertEquals(4000, d.atk(m));
        d.advanceTo(5, Phase.MAIN1);
        d.ok(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase(), "pas de Battle Phase ce tour");
    }

    @Test
    void mekanikleRefusesOtherWaysAndTwoMaterials() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance m = d.hand(MEKANIKLE, 0);
        d.hand(WISEL, 0);
        d.hand(SKIEL_A, 0);
        assertFalse(tryNormal(d, 0, m));
        assertFalse(tryProcedure(d, 0, m));
        d.grave(MEKANIKLE, 0);
        d.hand("Monster Reborn", 0);
        CardInstance reborn = d.e.state().player(0).hand().getLast();
        assertTrue(!d.canUse(0, reborn) || d.offer(0, reborn).get().targetCandidates().isEmpty(), "jamais ressuscité");
    }

    // ------------------------------------------------------------------ Empereurs

    private static CardInstance emperor(RealDuel d, String name) {
        CardInstance ox = d.monster("Battle Ox", 0);
        CardInstance card = d.hand(name, 0);
        d.endTurn();
        CardInstance smash = d.setCard("Smashing Ground", 1);
        d.activate(1, smash);
        fire(d, card);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ox));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, card));
        return now(d, card);
    }

    @Test
    void granelArrivesWhenAMonsterIsDestroyedByAnEffectAndScalesWithLifePoints() {
        RealDuel d = turn(3);
        CardInstance g = emperor(d, GRANEL);
        assertEquals(4000, d.atk(g));
        setLifePoints(d, 0, 3000);
        assertEquals(1500, d.atk(g));
        assertFalse(tryNormal(d, 0, d.hand(GRANEL, 0)));
    }

    @Test
    void granelEquipsASynchroAndCanSummonItBackInDefense() {
        RealDuel d = turn(3);
        CardInstance g = emperor(d, GRANEL);
        d.endTurn();
        CardInstance goyo = d.monster(SYNCHRO, 1);
        goyo.markProperlySummoned();
        d.activate(0, g, "absorb_synchro", goyo);
        d.passAll();
        assertEquals(4000 + 2800, d.atk(g));
        d.activate(0, g, "release", goyo);
        d.passAll();
        CardInstance back = now(d, goyo);
        assertEquals(ZoneType.MONSTER_ZONE, back.zone());
        assertEquals(0, back.controller());
        assertEquals(DEF, back.position());
        assertEquals(4000, d.atk(g));
    }

    @Test
    void equippedSynchroGoesToTheGraveyardWhenTheEmperorLeaves() {
        RealDuel d = turn(3);
        CardInstance g = emperor(d, GRANEL);
        d.endTurn();
        CardInstance goyo = d.monster(SYNCHRO, 1);
        d.activate(0, g, "absorb_synchro", goyo);
        d.passAll();
        d.activate(0, d.setCard("Dark Hole", 0));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, goyo));
        assertEquals(1, d.where(1, ZoneType.GRAVEYARD, c -> c.data.name().equals(SYNCHRO)).size(), "chez son propriétaire");
    }

    @Test
    void skielStopsOtherAttackersAndSendsAnEquippedMonsterToAttackDirectly() {
        RealDuel d = turn(3);
        CardInstance s = emperor(d, SKIEL);
        d.endTurn();
        CardInstance other = d.monster("Gemini Elf", 0);
        CardInstance goyo = d.monster(SYNCHRO, 1), wall = d.monster("Giant Soldier of Stone", 1);
        assertFalse(d.offer(0, s, "dive").isPresent(), "rien d'équipé");
        d.activate(0, s, "absorb_synchro", goyo);
        d.passAll();
        assertEquals(5000, d.atk(s));
        d.activate(0, s, "dive");
        pick(d, goyo);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, goyo));
        assertEquals(2200, d.atk(s));
        d.toBattle(d.e.state().turnNumber());
        assertFalse(d.submit(0, new Action.DeclareAttack(other.uid, wall.uid)).accepted(), "les autres n'attaquent pas");
        d.ok(0, new Action.DeclareAttack(s.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 2200, d.lp(1));
    }

    @Test
    void emperorIsNotCalledByBattleDestruction() {
        RealDuel d = turn(3);
        CardInstance ox = d.monster("Battle Ox", 0);
        CardInstance card = d.hand(SKIEL, 0);
        d.endTurn();
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(skull.uid, ox.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ox));
        assertEquals(ZoneType.HAND, zone(d, card));
    }

    // ------------------------------------------------------------------ Forteresse

    @Test
    void fortressShieldsEmperorsFromSynchroMonsterTargetingOnly() {
        RealDuel d = turn(3);
        CardInstance emperor = d.monster(SKIEL, 0), army = d.monster(WISEL, 0);
        field(d, FORTRESS, 0);
        d.endTurn();
        CardInstance brio = d.monster("Junk Archer", 1);
        var offer = d.offer(1, brio).orElseThrow();
        assertFalse(offer.targetCandidates().contains(emperor.uid));
        assertTrue(offer.targetCandidates().contains(army.uid));
    }

    @Test
    void fortressSearchesAnEmperorWhenDestroyed() {
        RealDuel d = turn(3);
        CardInstance fortress = field(d, FORTRESS, 0);
        onDeck(d, GRANEL, 0);
        CardInstance mst = d.setCard("Mystical Space Typhoon", 0);
        d.activate(0, mst, fortress);
        fire(d, fortress);
        d.passAll();
        d.settle();
        assertEquals(1, d.where(0, ZoneType.HAND, c -> c.data.name().equals(GRANEL)).size());
    }
}
