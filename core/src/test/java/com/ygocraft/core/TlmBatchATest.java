package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.AstBatchJTest.procedure;
import static com.ygocraft.core.FetBatchATest.windowFor;
import static org.junit.jupiter.api.Assertions.*;

/** TLM, lot A : cartes sur primitives existantes. */
class TlmBatchATest {

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static void attack(RealDuel d, CardInstance attacker, CardInstance target) {
        d.ok(0, new Action.DeclareAttack(attacker.uid, target == null ? Action.DeclareAttack.DIRECT : target.uid));
        d.settle();
    }

    @Test
    void mineGolemBurnsTheAttackerWhenDestroyedByBattle() {
        RealDuel d = new RealDuel();
        CardInstance dm = d.monster("Dark Magician", 0);
        CardInstance golem = d.monster("Mine Golem", 1);
        d.toBattle(3);
        attack(d, dm, golem);
        assertEquals(ZoneType.GRAVEYARD, zone(d, golem));
        assertEquals(7500, d.lp(0));
        assertEquals(6500, d.lp(1));
    }

    @Test
    void monkFighterTakesNoBattleDamage() {
        RealDuel d = new RealDuel();
        CardInstance dm = d.monster("Dark Magician", 0);
        CardInstance monk = d.monster("Monk Fighter", 1);
        d.toBattle(3);
        attack(d, dm, monk);
        assertEquals(ZoneType.GRAVEYARD, zone(d, monk));
        assertEquals(8000, d.lp(1));
    }

    @Test
    void desWombatStopsEffectDamage() {
        RealDuel d = new RealDuel();
        d.monster("Des Wombat", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Hinotama", 0));
        d.settle();
        assertEquals(8000, d.lp(1));
    }

    @Test
    void wingedKuribohStopsBattleDamageForTheRestOfTheTurn() {
        RealDuel d = new RealDuel();
        CardInstance dm = d.monster("Dark Magician", 0), elf = d.monster("Mystical Elf", 0);
        CardInstance kuriboh = d.monster("Winged Kuriboh", 1);
        d.toBattle(3);
        attack(d, dm, kuriboh);                       // 2500 - 300 : subis avant le déclencheur
        assertEquals(5800, d.lp(1));
        attack(d, elf, null);
        assertEquals(5800, d.lp(1));
    }

    @Test
    void minefieldEruptionBurnsPerGolemThenDestroysThem() {
        RealDuel d = new RealDuel();
        CardInstance g1 = d.monster("Mine Golem", 0), g2 = d.monster("Mine Golem", 0);
        d.monster("Mine Golem", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.setCard("Minefield Eruption", 0));
        d.settle();
        assertEquals(6000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, g1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, g2));
        assertEquals(1, d.e.state().player(0).monsters().size(), "la Mine Golem face verso reste");
    }

    @Test
    void rockBombardmentMillsARockThenBurns() {
        RealDuel d = new RealDuel();
        CardInstance rock = d.deck("Mine Golem", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.setCard("Rock Bombardment", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, rock));
        assertEquals(7500, d.lp(1));
    }

    @Test
    void batteryChargerRevivesABatteryman() {
        RealDuel d = new RealDuel();
        CardInstance aa = d.grave("Batteryman AA", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Battery Charger", 0), aa);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, aa));
        assertEquals(7500, d.lp(0));
    }

    @Test
    void batteryChargerNeedsABatteryman() {
        RealDuel d = new RealDuel();
        d.grave("Mine Golem", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, d.hand("Battery Charger", 0)));
    }

    @Test
    void whiteNinjaDestroysADefensePositionMonster() {
        RealDuel d = new RealDuel();
        CardInstance ninja = d.monster("White Ninja", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance wall = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance dm = d.monster("Dark Magician", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(ninja.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dm), "monstre en Attaque : pas une cible");
    }

    @Test
    void royalSurrenderNegatesAContinuousTrap() {
        RealDuel d = new RealDuel();
        CardInstance surrender = d.setCard("Royal Surrender", 1);
        CardInstance jar = d.setCard("Dragon Capture Jar", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, jar);
        windowFor(d, 1);
        d.activate(1, surrender);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, jar));
    }

    @Test
    void spellStoppingStatuteNegatesAContinuousSpellButNotANormalOne() {
        RealDuel d = new RealDuel();
        CardInstance statute = d.setCard("Spell-Stopping Statute", 1);
        CardInstance toll = d.hand("Toll", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Hinotama", 0));
        windowFor(d, 1);
        assertFalse(d.canUse(1, statute), "Hinotama n'est pas Continue");
        d.settle();
        d.activate(0, toll);
        windowFor(d, 1);
        d.activate(1, statute);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, toll));
    }

    @Test
    void masterMonkIsSummonedOnlyByTributingMonkFighterAndAttacksTwice() {
        RealDuel d = new RealDuel();
        CardInstance master = d.hand("Master Monk", 0);
        CardInstance golem = d.monster("Mine Golem", 0), monk = d.monster("Monk Fighter", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NormalSummon(master.uid, java.util.List.of(golem.uid), Action.ANY_ZONE)).accepted());
        assertFalse(procedure(d, master, golem));
        assertTrue(procedure(d, master, monk));
        d.settle();
        d.ok(0, new Action.NextPhase());
        attack(d, master, null);
        attack(d, master, null);
        assertEquals(8000 - 2 * 1900, d.lp(1));
    }

    @Test
    void hieracosphinxProtectsFaceDownDefenders() {
        RealDuel d = new RealDuel();
        CardInstance dm = d.monster("Dark Magician", 0);
        d.monster("Hieracosphinx", 1);
        CardInstance hidden = d.monster("Mine Golem", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(dm.uid, hidden.uid)).accepted());
        assertFalse(d.submit(0, new Action.DeclareAttack(dm.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void millenniumScorpionGains500PerBattleKill() {
        RealDuel d = new RealDuel();
        CardInstance scorpion = d.monster("Millennium Scorpion", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.toBattle(3);
        attack(d, scorpion, elf);
        assertEquals(2500, d.atk(scorpion));
    }

    @Test
    void moaiFlipsItselfFaceDownOncePerTurn() {
        RealDuel d = new RealDuel();
        CardInstance moai = d.monster("Moai Interceptor Cannons", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, moai, "hide");
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, d.e.state().card(moai.uid).position());
    }

    @Test
    void medusaWormDestroysWhenFlipSummoned() {
        RealDuel d = new RealDuel();
        CardInstance worm = d.monster("Medusa Worm", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance foe = d.monster("Dark Magician", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(worm.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void guardianStatueBouncesWhenFlipSummoned() {
        RealDuel d = new RealDuel();
        CardInstance statue = d.monster("Guardian Statue", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance foe = d.monster("Dark Magician", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(statue.uid));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, foe));
    }
}
