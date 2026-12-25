package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** ORCS lot B : les Ninja. */
class OrcsBNinjaTest {

    private static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    @Test
    void flameRaisesAndAirLowersTheLevel() {
        RealDuel d = turn(1);
        CardInstance hanzo = d.monster("Strike Ninja", 0);
        CardInstance flame = d.hand("Flame Armor Ninja", 0);
        normal(d, 0, flame);
        fire(d, flame, hanzo);
        d.passAll();
        assertEquals(5, level(d, hanzo));
        d.endTurn();
        assertEquals(5, level(d, hanzo), "reste après le tour");
        d.advanceTo(3, Phase.MAIN1);
        CardInstance air = d.hand("Air Armor Ninja", 0);
        normal(d, 0, air);
        fire(d, air, hanzo);
        d.passAll();
        assertEquals(4, level(d, hanzo));
    }

    @Test
    void airWorksOnItselfAndRefusesNonNinja() {
        RealDuel d = turn(1);
        CardInstance other = d.monster("Celtic Guardian", 0);
        CardInstance air = d.hand("Air Armor Ninja", 0);
        normal(d, 0, air);
        d.toTrigger(air);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(other.uid), "pas un Ninja");
        d.ok(0, new Action.Activate(air.uid, t.trigger().effectKey(), java.util.List.of(air.uid)));
        d.passAll();
        assertEquals(3, level(d, air));
    }

    @Test
    void aquaNegatesADirectAttackFromTheGraveyard() {
        RealDuel d = turn(2);
        CardInstance attacker = d.monster("Celtic Guardian", 1);
        CardInstance aqua = d.grave("Aqua Armor Ninja", 0);
        d.grave("Strike Ninja", 0);
        attack(d, attacker, null);
        fire(d, aqua, attacker);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.BANISHED, zone(d, aqua));
    }

    @Test
    void aquaNeedsAnotherNinjaAndADirectAttack() {
        RealDuel d = turn(2);
        CardInstance attacker = d.monster("Celtic Guardian", 1);
        d.grave("Aqua Armor Ninja", 0);
        attack(d, attacker, null);
        d.settle();
        assertEquals(8000 - 1400, d.lp(0), "aucun autre Ninja au Cimetière");
        RealDuel d2 = turn(2);
        CardInstance a2 = d2.monster("Celtic Guardian", 1);
        CardInstance wall = d2.monster("Mystical Elf", 0);
        CardInstance aqua = d2.grave("Aqua Armor Ninja", 0);
        d2.grave("Strike Ninja", 0);
        attack(d2, a2, wall);
        d2.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d2, aqua), "attaque non directe");
    }

    @Test
    void earthSummonsItselfOnlyIntoAnEmptyFieldAgainstAMonster() {
        RealDuel d = turn(1);
        CardInstance earth = d.hand("Earth Armor Ninja", 0);
        assertFalse(tryProcedure(d, 0, earth), "l'adversaire n'a pas de monstre");
        d.monster("Celtic Guardian", 1);
        CardInstance mine = d.monster("Mystical Elf", 0);
        assertFalse(tryProcedure(d, 0, earth), "j'ai un monstre");
        d.e.state().moveCard(mine, ZoneType.GRAVEYARD, 0, -1);
        procedure(d, 0, earth);
        d.settle();
        assertNotNull(d.onField(0, "Earth Armor Ninja"));
    }

    @Test
    void hanzoSearchesArtOnNormalSummon() {
        RealDuel d = turn(1);
        CardInstance art = d.deck("Ninjitsu Art of Duplication", 0);
        d.deck("Strike Ninja", 0);
        CardInstance hanzo = d.hand("Ninja Grandmaster Hanzo", 0);
        normal(d, 0, hanzo);
        fire(d, hanzo);
        pick(d, art);
        assertEquals(ZoneType.HAND, zone(d, art));
    }

    @Test
    void hanzoSearchesNinjaOnSpecialAndFlipButNotItself() {
        RealDuel d = turn(1);
        CardInstance other = d.deck("Ninja Grandmaster Hanzo", 0);
        CardInstance sasuke = d.deck("Strike Ninja", 0);
        CardInstance hanzo = d.monster("Ninja Grandmaster Hanzo", 0, DOWN);
        d.ok(0, new Action.FlipSummon(hanzo.uid));
        fire(d, hanzo);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertFalse(q.candidates().contains(other.uid), "pas lui-même");
        d.ok(0, new Action.Select(java.util.List.of(sasuke.uid)));
        assertEquals(ZoneType.HAND, zone(d, sasuke));
    }

    @Test
    void ebisuBouncesOneSpellTrapPerNinjaAndLetsGoeGoeAttackDirectly() {
        RealDuel d = turn(3);
        d.monster("Celtic Guardian", 1);
        CardInstance s1 = d.setCard("Mirror Force", 1), s2 = d.setCard("Trap Hole", 1), s3 = d.setCard("Dark Hole", 1);
        CardInstance ebisu = d.monster("Masked Ninja Ebisu", 0);
        CardInstance goe = d.monster("Goe Goe the Gallant Ninja", 0);
        d.activate(0, ebisu);
        d.passThenPick(s1, s2);
        assertEquals(ZoneType.HAND, zone(d, s1));
        assertEquals(ZoneType.HAND, zone(d, s2));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, s3), "2 Ninja = 2 cartes");
        attack(d, goe, null);
        d.settle();
        assertEquals(8000 - 1500, d.lp(1));
    }

    @Test
    void ebisuNeedsAnotherNinjaAndAnOpposingSpellTrap() {
        RealDuel d = turn(1);
        CardInstance ebisu = d.monster("Masked Ninja Ebisu", 0);
        d.setCard("Trap Hole", 1);
        assertFalse(d.canUse(0, ebisu), "seul Ebisu");
        d.monster("Strike Ninja", 0);
        assertTrue(d.canUse(0, ebisu));
        d.e.state().moveCard(d.e.state().player(1).spellTraps().getFirst(), ZoneType.GRAVEYARD, 1, -1);
        assertFalse(d.canUse(0, ebisu), "rien à renvoyer");
    }

    @Test
    void goldenSendsATrapAndSummonsFaceDown() {
        RealDuel d = turn(1);
        CardInstance golden = d.monster("Upstart Golden Ninja", 0);
        CardInstance white = d.deck("White Ninja", 0);
        emptyHand(d, 0);
        assertFalse(d.canUse(0, golden), "pas de Piège en main");
        CardInstance trap = d.hand("Trap Hole", 0);
        d.activate(0, golden);
        pick(d, trap);
        d.passAll();
        pick(d, white);
        option(d, 1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertFalse(now(d, white).isFaceUp());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, white));
        assertFalse(d.canUse(0, golden), "une fois par tour");
    }

    @Test
    void bladeGivesASecondAttack() {
        RealDuel d = turn(3);
        CardInstance blade = extra(d, "Blade Armor Ninja", 0);
        CardInstance a = d.monster("Strike Ninja", 0), b = d.monster("Celtic Guardian", 0);
        procedure(d, 0, blade, a, b);
        d.settle();
        assertNotNull(d.onField(0, "Blade Armor Ninja"), "2 Guerriers de Niveau 4");
        d.activate(0, blade, blade);
        pick(d, now(d, blade).overlayUnits().getFirst());
        d.passAll();
        attack(d, blade, null);
        d.settle();
        d.ok(0, new Action.DeclareAttack(blade.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 4400, d.lp(1));
        assertFalse(d.submit(0, new Action.DeclareAttack(blade.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void number12ShieldsNinjasForTheTurnEvenOnTheOpponentsTurn() {
        RealDuel d = turn(1);
        CardInstance n12 = extra(d, "Number 12: Crimson Shadow Armor Ninja", 0);
        CardInstance a = d.monster("Earth Armor Ninja", 0);
        CardInstance c = d.monster("Earth Armor Ninja", 0);
        procedure(d, 0, n12, a, c);
        d.settle();
        CardInstance strike = d.monster("Strike Ninja", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.windowFor(0);
        d.activate(0, now(d, n12));
        pick(d, now(d, n12).overlayUnits().getFirst());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, strike), "Dark Hole ne détruit pas les Ninja");
        assertNotNull(d.onField(0, "Number 12: Crimson Shadow Armor Ninja"));
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, attacker, strike);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, strike), "ni le combat");
        assertEquals(8000 - 1300, d.lp(0), "les dommages restent");
    }
}
