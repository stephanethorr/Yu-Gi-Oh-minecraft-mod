package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** AST, lot L — Grave Protector, The End of Anubis, Double Coston, The Unhappy Girl, King of the Swamp, The Kick Man, Amplifier. */
class AstBatchLTest {

    static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    // ---------- Grave Protector
    @Test
    void graveProtectorShufflesBattleVictimsOfBothPlayersIntoTheirDecks() {
        RealDuel d = new RealDuel();
        d.monster("Grave Protector", 0);
        CardInstance mine = d.monster("Petit Dragon", 0), skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        int deck = d.where(0, ZoneType.DECK, c -> true).size();
        d.ok(1, new Action.DeclareAttack(skull.uid, mine.uid));
        d.settle();
        assertEquals(deck + 1, d.where(0, ZoneType.DECK, c -> true).size(), "Petit Dragon retourne dans son Deck");
        assertEquals(0, d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("Petit Dragon")).size());
    }

    @Test
    void graveProtectorDoesNotChangeDestructionByEffects() {
        RealDuel d = new RealDuel();
        d.monster("Grave Protector", 0);
        CardInstance mine = d.monster("Petit Dragon", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, mine).zone());
    }

    // ---------- The End of Anubis
    @Test
    void endOfAnubisNegatesEffectsTargetingTheGraveyard() {
        RealDuel d = new RealDuel();
        d.monster("The End of Anubis", 0);
        CardInstance dead = d.grave("Feral Imp", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Monster Reborn", 1), dead);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, dead).zone(), "Monster Reborn annulée");
    }

    @Test
    void withoutAnubisMonsterRebornWorks() {
        RealDuel d = new RealDuel();
        CardInstance dead = d.grave("Feral Imp", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Monster Reborn", 1), dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, dead).zone());
    }

    @Test
    void endOfAnubisNegatesEffectsActivatedInTheGraveyard() {
        RealDuel d = new RealDuel();
        d.monster("The End of Anubis", 0);
        d.where(0, ZoneType.HAND, c -> true).forEach(c -> d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1));
        d.hand("Elephant Statue of Blessing", 0);
        CardInstance boss = d.hand("Mazera DeVille", 1), zera = d.monster("Warrior of Zera", 1);
        AstBatchJTest.fieldSpell(d, "Pandemonium", 1);
        d.advanceTo(2, Phase.MAIN1);
        int before = d.lp(0);
        assertTrue(AstBatchJTest.procedure(d, 1, boss, zera));
        d.settle();
        assertEquals(before, d.lp(0), "l'effet de l'Éléphant, activé au Cimetière, est annulé");
    }

    // ---------- Double Coston
    @Test
    void doubleCostonCountsAsTwoTributesForDarkMonstersOnly() {
        RealDuel d = new RealDuel();
        CardInstance coston = d.monster("Double Coston", 0);
        CardInstance dark = d.hand("Dark Magician", 0), light = d.hand("Blue-Eyes White Dragon", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NormalSummon(light.uid, List.of(coston.uid))).accepted(), "LIGHT : 1 Sacrifice ne suffit pas");
        d.ok(0, new Action.NormalSummon(dark.uid, List.of(coston.uid)));
        assertEquals(ZoneType.MONSTER_ZONE, now(d, dark).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, coston).zone());
    }

    @Test
    void doubleCostonPlusAnotherTributeIsRejectedAsSuperfluous() {
        RealDuel d = new RealDuel();
        CardInstance coston = d.monster("Double Coston", 0), other = d.monster("Feral Imp", 0);
        CardInstance dark = d.hand("Dark Magician", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NormalSummon(dark.uid, List.of(coston.uid, other.uid))).accepted());
    }

    // ---------- The Unhappy Girl
    @Test
    void unhappyGirlSurvivesBattleInAttackPositionAndKeepsItsAttackerFromAttackingOrChangingPosition() {
        RealDuel d = new RealDuel();
        CardInstance girl = d.monster("The Unhappy Girl", 0), skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, girl.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, girl).zone(), "non détruite");
        assertEquals(8000 - (2500 - 300 - 100), d.lp(0) + 0 * 1, "dommages de combat normaux");
        d.advanceTo(3, Phase.MAIN1);
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(d.submit(1, new Action.ChangePosition(skull.uid)).accepted(), "ne peut pas changer de position");
        d.ok(1, new Action.NextPhase());
        d.settle();
        assertFalse(d.submit(1, new Action.DeclareAttack(skull.uid, -1)).accepted(), "ne peut pas attaquer");
    }

    @Test
    void unhappyGirlIsDestroyedNormallyInDefensePosition() {
        RealDuel d = new RealDuel();
        CardInstance girl = d.monster("The Unhappy Girl", 0, BattlePosition.FACE_UP_DEFENSE), skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, girl.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, girl).zone());
    }

    // ---------- King of the Swamp
    @Test
    void kingOfTheSwampDiscardsToSearchPolymerization() {
        RealDuel d = new RealDuel();
        CardInstance king = d.hand("King of the Swamp", 0), poly = d.deck("Polymerization", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, king);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, king).zone());
        assertEquals(ZoneType.HAND, now(d, poly).zone());
    }

    @Test
    void kingOfTheSwampSubstitutesForOneFusionMaterial() {
        RealDuel d = new RealDuel();
        CardInstance poly = d.hand("Polymerization", 0), king = d.hand("King of the Swamp", 0), manip = d.monster("Flame Manipulator", 0);
        CardInstance fusion = d.e.state().createCard(RealDuel.card("Flame Swordsman"), 0, ZoneType.EXTRA_DECK);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, poly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, fusion).zone(), "Flame Swordsman : Flame Manipulator + King of the Swamp");
        assertEquals(ZoneType.GRAVEYARD, now(d, king).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, manip).zone());
    }

    @Test
    void kingOfTheSwampAloneIsNotEnough() {
        RealDuel d = new RealDuel();
        CardInstance poly = d.hand("Polymerization", 0);
        d.hand("King of the Swamp", 0);
        d.e.state().createCard(RealDuel.card("Flame Swordsman"), 0, ZoneType.EXTRA_DECK);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, poly), "au moins un vrai matériel");
    }

    // ---------- The Kick Man
    @Test
    void kickManEquipsAnEquipSpellFromTheGraveyardWhenSpecialSummoned() {
        RealDuel d = new RealDuel();
        CardInstance kick = d.grave("The Kick Man", 0), crystal = d.grave("Violet Crystal", 0), reborn = d.hand("Monster Reborn", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, reborn, kick);
        d.passAll();
        d.ok(0, new Action.Select(List.of(0)));                                       // position : Attaque
        PgdBatchDTest.fire(d, now(d, kick), "equip", crystal);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, now(d, crystal).zone());
        assertEquals(1300 + 300, d.e.effectiveAtk(now(d, kick)));
    }

    // ---------- Amplifier
    @Test
    void amplifierEquipsOnlyToJinzoAndLetsItsControllerKeepTheirTraps() {
        RealDuel d = new RealDuel();
        CardInstance amp = d.hand("Amplifier", 0);
        d.monster("Feral Imp", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, amp), "pas de Jinzo");
        CardInstance jinzo = d.monster("Jinzo", 0);
        CardInstance mine = d.setCard("Dust Tornado", 0), foe = d.setCard("Dust Tornado", 1);
        d.setCard("Mirror Force", 1);
        assertFalse(d.canUse(0, mine), "Jinzo annule les Pièges");
        d.activate(0, amp, jinzo);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, now(d, amp).zone());
        assertTrue(d.canUse(0, mine), "ses propres Pièges ne sont plus annulés");
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.canUse(1, foe), "ceux de l'adversaire le restent");
    }

    @Test
    void amplifierDestroysJinzoWhenItLeavesTheField() {
        RealDuel d = new RealDuel();
        CardInstance amp = d.hand("Amplifier", 0), jinzo = d.monster("Jinzo", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, amp, jinzo);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), now(d, amp));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, amp).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, jinzo).zone());
    }
}
