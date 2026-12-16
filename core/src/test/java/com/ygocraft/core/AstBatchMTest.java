package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** AST, lot M — Weapon Change, Blessings of the Nile, Light of Judgment, Dora of Fate. */
class AstBatchMTest {

    static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    // ---------- Weapon Change
    @Test
    void weaponChangeSwitchesAtkAndDefUntilTheEndOfTheOpponentsNextTurn() {
        RealDuel d = new RealDuel();
        CardInstance wc = AstBatchITest.faceUp(d, "Weapon Change", 0), gaia = d.monster("Gaia The Fierce Knight", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.toTrigger(wc);                                                              // Standby Phase du tour 3
        PgdBatchDTest.fire(d, wc, "swap", gaia);
        d.passAll();
        assertEquals(7300, d.lp(0), "700 PV payés");
        assertEquals(2100, d.e.effectiveAtk(gaia));
        assertEquals(2300, d.e.effectiveDef(gaia));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2100, d.e.effectiveAtk(gaia), "toujours échangés pendant le tour adverse");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(2300, d.e.effectiveAtk(gaia), "rétablis ensuite");
        assertEquals(2100, d.e.effectiveDef(gaia));
    }

    @Test
    void weaponChangeOnlyTargetsWarriorsAndMachines() {
        RealDuel d = new RealDuel();
        CardInstance wc = AstBatchITest.faceUp(d, "Weapon Change", 0);
        d.monster("Feral Imp", 0);                                                   // Fiend
        d.advanceTo(1, Phase.MAIN1);
        assertEquals(java.util.Optional.empty(), d.offer(0, wc, "swap"));
        assertFalse(d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.PlaceTrigger);
    }

    // ---------- Blessings of the Nile
    @Test
    void blessingsGivesLifePointsOnceWhenTheOpponentMakesYouDiscard() {
        RealDuel d = new RealDuel();
        AstBatchITest.faceUp(d, "Blessings of the Nile", 0);
        CardInstance boss = d.hand("Mazera DeVille", 1), zera = d.monster("Warrior of Zera", 1);
        AstBatchJTest.fieldSpell(d, "Pandemonium", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(d.where(0, ZoneType.HAND, c -> true).size() >= 3);
        int before = d.lp(0);
        assertTrue(AstBatchJTest.procedure(d, 1, boss, zera));
        d.settle();
        assertEquals(before + 1000, d.lp(0), "une seule fois pour les 3 cartes défaussées ensemble");
    }

    @Test
    void blessingsIgnoresYourOwnDiscards() {
        RealDuel d = new RealDuel();
        AstBatchITest.faceUp(d, "Blessings of the Nile", 0);
        CardInstance king = d.hand("King of the Swamp", 0);
        d.deck("Polymerization", 0);
        d.advanceTo(1, Phase.MAIN1);
        int before = d.lp(0);
        d.activate(0, king);
        d.settle();
        assertEquals(before, d.lp(0));
    }

    // ---------- Light of Judgment
    @Test
    void lightOfJudgmentNeedsTheSanctuaryAndALightMonster() {
        RealDuel d = new RealDuel();
        CardInstance lj = d.setCard("Light of Judgment", 0);
        d.hand("Petit Angel", 0);
        d.monster("Feral Imp", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, lj), "sans The Sanctuary in the Sky");
        AstBatchJTest.fieldSpell(d, "The Sanctuary in the Sky", 1);                   // « on the field » : n'importe quel côté
        assertTrue(d.canUse(0, lj));
        d.where(0, ZoneType.HAND, c -> c.data.name().equals("Petit Angel")).forEach(c -> d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1));
        assertFalse(d.canUse(0, lj), "plus de monstre LIGHT en main");
    }

    @Test
    void lightOfJudgmentDiscardsFromTheOpponentsHand() {
        RealDuel d = new RealDuel();
        CardInstance lj = d.setCard("Light of Judgment", 0), angel = d.hand("Petit Angel", 0);
        AstBatchJTest.fieldSpell(d, "The Sanctuary in the Sky", 0);
        d.monster("Feral Imp", 1);
        d.advanceTo(1, Phase.MAIN1);
        int hand = d.where(1, ZoneType.HAND, c -> true).size();
        d.activate(0, lj);
        d.settle();                                                                   // coût, puis 1re option : la main
        assertEquals(ZoneType.GRAVEYARD, now(d, angel).zone());
        assertEquals(hand - 1, d.where(1, ZoneType.HAND, c -> true).size());
    }

    @Test
    void lightOfJudgmentCanSendAFieldCardInstead() {
        RealDuel d = new RealDuel();
        CardInstance lj = d.setCard("Light of Judgment", 0), angel = d.hand("Petit Angel", 0);
        AstBatchJTest.fieldSpell(d, "The Sanctuary in the Sky", 0);
        CardInstance imp = d.monster("Feral Imp", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, lj);
        d.ok(0, new Action.Select(List.of(angel.uid)));                               // coût
        d.passAll();
        d.ok(0, new Action.Select(List.of(1)));                                       // option : une carte du Terrain
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, imp).zone());
    }

    // ---------- Dora of Fate
    @Test
    void doraOfFateDamagesWhenYouNormalSummonAMonsterOneLevelLowerNextTurn() {
        RealDuel d = new RealDuel();
        CardInstance dora = d.setCard("Dora of Fate", 0), imp = d.monster("Feral Imp", 1);        // Niveau 4
        CardInstance angel = d.hand("Petit Angel", 0);                                            // Niveau 3
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, dora), "seulement pendant le tour adverse");
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(imp.uid, Action.DeclareAttack.DIRECT));
        d.activate(0, dora, imp);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(angel.uid, List.of()));
        d.settle();
        assertEquals(8000 - 4 * 500, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, now(d, dora).zone(), "une seule fois");
    }

    @Test
    void doraOfFateIgnoresOtherLevelsAndExpiresAfterYourNextTurn() {
        RealDuel d = new RealDuel();
        CardInstance dora = d.setCard("Dora of Fate", 0), imp = d.monster("Feral Imp", 1);
        CardInstance beaver = d.hand("Beaver Warrior", 0);                                        // Niveau 4 : pas 3
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(imp.uid, Action.DeclareAttack.DIRECT));
        d.activate(0, dora, imp);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(beaver.uid, List.of()));
        d.settle();
        assertEquals(8000, d.lp(1));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, now(d, dora).zone(), "expirée à la fin de votre tour");
    }
}
