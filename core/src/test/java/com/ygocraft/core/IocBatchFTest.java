package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** IOC, 24h-7 — Pièges. */
class IocBatchFTest {

    private static CardInstance faceUpTrap(RealDuel d, String name, int p) {
        CardInstance t = d.setCard(name, p);
        d.activate(p, t);
        d.settle();
        assertTrue(t.isFaceUp(), name);
        return t;
    }

    private static void cast(RealDuel d, int p, String name) {
        d.activate(p, d.hand(name, p));
        d.settle();
    }

    // ------------------------------------------------------------------ continus

    @Test
    void towerOfBabelBlowsUpOnTheFourthSpellAndHurtsItsCaster() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance tower = faceUpTrap(d, "Tower of Babel", 0);
        for (int i = 0; i < 3; i++) cast(d, 0, "Red Medicine");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, tower.zone());
        assertEquals(8000 + 1500, d.lp(0));
        cast(d, 0, "Red Medicine");
        assertEquals(ZoneType.GRAVEYARD, tower.zone());
        assertEquals(8000 + 2000 - 3000, d.lp(0), "3000 au joueur qui a activé la 4e Magie");
    }

    @Test
    void curseOfDarknessHurtsWhoeverCastsASpell() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        faceUpTrap(d, "Curse of Darkness", 0);
        cast(d, 0, "Red Medicine");
        assertEquals(8000 + 500 - 1000, d.lp(0));
    }

    @Test
    void begoneKnaveReturnsTheMonsterThatDealtBattleDamage() {
        RealDuel d = new RealDuel();
        CardInstance fighter = d.monster("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        faceUpTrap(d, "Begone, Knave!", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(fighter.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(ZoneType.HAND, fighter.zone());
    }

    @Test
    void robbinZombieMillsTheTopCardOfTheOpponentsDeck() {
        RealDuel d = new RealDuel();
        CardInstance fighter = d.monster("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        faceUpTrap(d, "Robbin' Zombie", 0);
        d.advanceTo(3, Phase.MAIN1);
        int grave = d.e.state().player(1).graveyard().size(), deck = d.e.state().player(1).deck().size();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(fighter.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(grave + 1, d.e.state().player(1).graveyard().size());
        assertEquals(deck - 1, d.e.state().player(1).deck().size());
    }

    @Test
    void dnaTransplantAsksForAnAttributeAndStaysOnTheField() {
        RealDuel d = new RealDuel();
        d.monster("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance dna = d.setCard("DNA Transplant", 0);
        d.activate(0, dna);
        d.passAll();
        PgdBatchATest.option(d, "ygocraft.attribute.dark");
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, dna.zone());
        assertTrue(dna.isFaceUp());
    }

    // ------------------------------------------------------------------ Contre-Pièges

    @Test
    void cursedSealNegatesASpellAndLocksItsNameForTheRestOfTheDuel() {
        RealDuel d = new RealDuel();
        d.hand("Dark Hole", 0);                              // la Magie à défausser
        CardInstance seal = d.setCard("Cursed Seal of the Forbidden Spell", 0);
        CardInstance pot = d.hand("Red Medicine", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, pot);
        d.activate(0, seal);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, pot.zone());
        assertEquals(8000, d.lp(1), "activation annulée");
        assertFalse(d.canUse(1, d.hand("Red Medicine", 1)), "ce nom est verrouillé pour l'adversaire");
    }

    @Test
    void trapJammerNegatesATrapActivatedDuringTheBattlePhase() {
        RealDuel d = new RealDuel();
        CardInstance fighter = d.monster("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance mirror = d.setCard("Mirror Force", 1);
        CardInstance jammer = d.setCard("Trap Jammer", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(fighter.uid, Action.DeclareAttack.DIRECT));
        d.activate(1, mirror);
        d.activate(0, jammer);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, mirror.zone());
        assertEquals(ZoneType.MONSTER_ZONE, fighter.zone(), "Mirror Force annulée");
    }

    // ------------------------------------------------------------------ normaux

    @Test
    void bigBurnBanishesEveryGraveyardMonsterWhenOneIsTargeted() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.grave("Summoned Skull", 0), theirs = d.grave("Big Koala", 1);
        CardInstance burn = d.setCard("Big Burn", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Monster Reborn", 1), mine);
        d.activate(0, burn);
        d.settle();
        assertEquals(ZoneType.BANISHED, mine.zone());
        assertEquals(ZoneType.BANISHED, theirs.zone());
    }

    @Test
    void blastingTheRuinsNeedsThirtyCardsInTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance ruins = d.setCard("Blasting the Ruins", 0);
        d.advanceTo(1, Phase.MAIN1);
        for (int i = 0; i < 29; i++) d.grave("Beaver Warrior", 0);
        assertFalse(d.canUse(0, ruins));
        d.grave("Beaver Warrior", 0);
        d.activate(0, ruins);
        d.settle();
        assertEquals(8000 - 3000, d.lp(1));
    }

    @Test
    void chainDisappearanceBanishesAWeakSummonAndItsCopiesInTheHandAndDeck() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Chain Disappearance", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance moth = d.hand("Petit Moth", 1), copyHand = d.hand("Petit Moth", 1), copyDeck = d.deck("Petit Moth", 1);
        d.ok(1, new Action.NormalSummon(moth.uid, List.of()));
        d.activate(0, trap);
        d.settle();
        for (CardInstance c : List.of(moth, copyHand, copyDeck)) assertEquals(ZoneType.BANISHED, c.zone(), c.toString());
    }

    @Test
    void zeroGravityFlipsEveryFacedUpPosition() {
        RealDuel d = new RealDuel();
        CardInstance atk = d.monster("Summoned Skull", 0), def = d.monster("Big Koala", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.setCard("Zero Gravity", 0));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, atk.position());
        assertEquals(BattlePosition.FACE_UP_ATTACK, def.position());
    }

    @Test
    void darkMirrorForceBanishesTheDefendersOfTheAttacker() {
        RealDuel d = new RealDuel();
        CardInstance attacker = d.monster("Beaver Warrior", 1);
        CardInstance wall = d.monster("Big Koala", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance trap = d.setCard("Dark Mirror Force", 0);
        d.monster("Summoned Skull", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(attacker.uid, d.where(0, ZoneType.MONSTER_ZONE, c -> true).getFirst().uid));
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.BANISHED, wall.zone());
    }

    @Test
    void energyDrainGivesTwoHundredPerCardInTheOpponentsHand() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        int atk = d.e.effectiveAtk(mine), hand = d.e.state().player(1).hand().size();
        d.activate(0, d.setCard("Energy Drain", 0), mine);
        d.settle();
        assertEquals(atk + 200 * hand, d.e.effectiveAtk(mine));
    }

    @Test
    void destructionRingTradesAMonsterForThousandDamageEach() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.setCard("Destruction Ring", 0), mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, mine.zone());
        assertEquals(8000 - 1000, d.lp(0));
        assertEquals(8000 - 1000, d.lp(1));
    }

    @Test
    void compulsoryEvacuationDeviceBouncesAnyMonster() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.setCard("Compulsory Evacuation Device", 0), foe);
        d.settle();
        assertEquals(ZoneType.HAND, foe.zone());
    }

    @Test
    void fiendsHandMirrorSwitchesTheTargetOfAnOpposingSpell() {
        RealDuel d = new RealDuel();
        CardInstance a = d.setCard("Trap Hole", 0), b = d.setCard("Trap Hole", 0);
        CardInstance mirror = d.setCard("Fiend's Hand Mirror", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), a);
        d.activate(0, mirror);
        d.passAll();
        d.ok(0, new Action.Select(List.of(b.uid)));
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, a.zone(), "la cible d'origine est épargnée");
        assertEquals(ZoneType.GRAVEYARD, b.zone());
    }

    @Test
    void aHeroEmergesSummonsOrDiscardsTheOnlyCardInMyHand() {
        RealDuel d = new RealDuel();
        CardInstance attacker = d.monster("Beaver Warrior", 1);
        d.monster("Beaver Warrior", 0);
        CardInstance trap = d.setCard("A Hero Emerges", 0);
        CardInstance hero = d.hand("Summoned Skull", 0);
        d.advanceTo(2, Phase.MAIN1);
        for (CardInstance c : List.copyOf(d.e.state().player(0).hand())) if (c != hero) d.e.state().moveCard(c, ZoneType.DECK, 0, 0);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(attacker.uid, d.where(0, ZoneType.MONSTER_ZONE, c -> true).getFirst().uid));
        d.activate(0, trap);
        d.passAll();
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Summoned Skull")).size(), "invoquée depuis la main");
    }

    @Test
    void selfDestructButtonNeedsASevenThousandLifePointGap() {
        RealDuel d = new RealDuel();
        CardInstance button = d.setCard("Self-Destruct Button", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, button));
        d.e.state().setLifePoints(0, 1000);
        d.activate(0, button);
        d.settle();
        assertInstanceOf(PendingDecision.DuelOver.class, d.decision());
        assertEquals(2, ((PendingDecision.DuelOver) d.decision()).winner(), "match nul");
    }

    @Test
    void spatialCollapseCapsEachFieldAtFiveCards() {
        RealDuel d = new RealDuel();
        for (int i = 0; i < 4; i++) d.monster("Beaver Warrior", 0);
        CardInstance extra = d.hand("Gemini Elf", 0);
        CardInstance collapse = d.setCard("Spatial Collapse", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.canUse(0, collapse), "5 cartes chacun ou moins");
        d.activate(0, collapse);
        d.settle();
        assertFalse(d.submit(0, new Action.NormalSummon(extra.uid, List.of())).accepted(), "6e carte refusée");
    }
}
