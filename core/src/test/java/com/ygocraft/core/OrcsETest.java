package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.OrcsEKit.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** ORCS lot E, les cartes une par une. */
class OrcsETest {
    // ------------------------------------------------------------------ Gagaga Girl

    private static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(d.e.state().card(c.uid)); }

    @Test
    void gagagaGirlCopiesTheLevelOfGagagaMagician() {
        RealDuel d = main();
        CardInstance girl = d.monster("Gagaga Girl", 0), mage = d.monster("Gagaga Magician", 0);
        d.monster("Gagaga Magician", 1);
        d.activate(0, girl, "copy", mage);
        d.settle();
        assertEquals(4, level(d, girl));
    }

    @Test
    void gagagaGirlNeedsHerOwnGagagaMagician() {
        RealDuel d = main();
        CardInstance girl = d.monster("Gagaga Girl", 0);
        d.monster("Gagaga Magician", 1);
        d.assertNeverOffered(0, girl);
    }

    @Test
    void xyzMadeOnlyOfGagagaGirlAndGagagaZeroesASpecialSummonedMonster() {
        RealDuel d = main();
        CardInstance utopia = extra(d, "Number 39: Utopia", 0);
        CardInstance girl = d.monster("Gagaga Girl", 0), mage = d.monster("Gagaga Magician", 0);
        d.activate(0, girl, "copy", mage);
        d.settle();
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        foe.markProperlySummoned();
        CardInstance specialFoe = specialFoe(d);
        summonXyz(d, 0, utopia, girl, mage);
        fire(d, girl, specialFoe);
        d.settle();
        assertEquals(0, d.atk(specialFoe));
        assertEquals(2000, d.atk(foe), "celui qui n'a pas été Invoqué Spécialement n'est pas choisi");
    }

    /** Un monstre adverse Invoqué Spécialement (Monster Reborn). */
    private static CardInstance specialFoe(RealDuel d) {
        CardInstance g = d.grave("Gogogo Golem", 1);
        CardInstance reborn = d.setCard("Call of the Haunted", 1);
        d.ok(0, new Action.NextPhase());
        d.untilOffered(1, reborn);
        d.activate(1, reborn, g);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        return g;
    }

    @Test
    void gagagaGirlDoesNothingWithANonGagagaMaterial() {
        RealDuel d = main();
        CardInstance utopia = extra(d, "Number 39: Utopia", 0);
        CardInstance girl = d.monster("Gagaga Girl", 0), wolf = d.monster("Gene-Warped Warwolf", 0);
        d.monster("Gagaga Magician", 0);
        d.activate(0, girl, "copy", d.onField(0, "Gagaga Magician"));
        d.settle();
        specialFoe(d);
        summonXyz(d, 0, utopia, girl, wolf);
        d.settle();
        assertEquals(1800, d.atk(d.onField(1, "Gogogo Golem")));
    }

    // ------------------------------------------------------------------ Gogogo Giant

    @Test
    void giantRevivesAGogogoInDefenseAndTurnsToDefense() {
        RealDuel d = main();
        CardInstance giant = d.hand("Gogogo Giant", 0), golem = d.grave("Gogogo Golem", 0);
        d.grave("Beaver Warrior", 0);
        normal(d, 0, giant);
        fire(d, giant, golem);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, golem));
        assertFalse(now(d, golem).position().isAttack());
        assertFalse(now(d, giant).position().isAttack());
    }

    @Test
    void giantWithoutGogogoInGraveStaysInAttack() {
        RealDuel d = main();
        CardInstance giant = d.hand("Gogogo Giant", 0);
        d.grave("Beaver Warrior", 0);
        normal(d, 0, giant);
        d.settle();
        assertTrue(now(d, giant).position().isAttack());
    }

    @Test
    void giantGoesToDefenseAfterTheBattlePhaseInWhichItAttacked() {
        RealDuel d = main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance giant = d.monster("Gogogo Giant", 0);
        d.toBattle(3);
        attack(d, giant, null);
        d.advanceTo(3, Phase.MAIN2);
        assertFalse(now(d, giant).position().isAttack());
    }

    // ------------------------------------------------------------------ Unicorn Spear

    private static CardInstance ray(RealDuel d, int p) { return xyz(d, "Number C39: Utopia Ray", p, 1); }

    @Test
    void unicornSpearEquipsFromHandOnlyToUtopiaRay() {
        RealDuel d = main();
        CardInstance spear = d.hand("ZW - Unicorn Spear", 0);
        xyz(d, "Number 39: Utopia", 0, 2);
        d.assertNeverOffered(0, spear);
        CardInstance r = ray(d, 0);
        d.activate(0, spear, "equip", r);
        d.settle();
        assertEquals(r.uid, now(d, spear).equippedToUid());
        assertEquals(4400, d.atk(r));
        d.assertNeverOffered(0, d.hand("ZW - Unicorn Spear", 0));
    }

    @Test
    void unicornSpearNegatesTheBattlingMonsterDuringTheBattlePhaseOnly() {
        RealDuel d = main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance r = ray(d, 0), tiger = d.monster("Photon Sabre Tiger", 1);
        d.activate(0, d.hand("ZW - Unicorn Spear", 0), "equip", r);
        d.settle();
        assertEquals(1200, d.atk(tiger));
        d.toBattle(3);
        attack(d, r, tiger);
        assertEquals(2000, d.atk(tiger), "son effet -800 est annulé pendant la Battle Phase");
        d.settle();
    }

    // ------------------------------------------------------------------ Photon Lizard

    @Test
    void photonLizardSearchesALowLevelPhotonOncePerTurn() {
        RealDuel d = main();
        CardInstance lizard = d.monster("Photon Lizard", 0), other = d.monster("Photon Lizard", 0);
        CardInstance crusher = d.deck("Photon Crusher", 0);
        d.deck("Photon Wyvern", 0);
        d.activate(0, lizard);
        pick(d, crusher);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, lizard));
        assertNotNull(d.e.state().player(0).hand().stream().filter(c -> c.data.name().equals("Photon Crusher")).findFirst().orElse(null));
        d.deck("Photon Crusher", 0);
        d.assertNeverOffered(0, other);
    }

    @Test
    void photonLizardNeedsATarget() {
        RealDuel d = main();
        CardInstance lizard = d.monster("Photon Lizard", 0);
        d.deck("Photon Wyvern", 0);
        d.assertNeverOffered(0, lizard);
    }

    // ------------------------------------------------------------------ Photon Thrasher

    @Test
    void thrasherSpecialSummonsOnlyWithoutMonsters() {
        RealDuel d = main();
        CardInstance t = d.hand("Photon Thrasher", 0);
        assertFalse(tryNormal(d, 0, t));
        procedure(d, 0, t);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
        CardInstance second = d.hand("Photon Thrasher", 0);
        assertFalse(tryProcedure(d, 0, second));
    }

    @Test
    void thrasherCannotAttackNextToAnotherMonster() {
        RealDuel d = main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance t = d.monster("Photon Thrasher", 0);
        CardInstance other = d.monster("Beaver Warrior", 0);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(t.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.e.state().moveCard(other, ZoneType.GRAVEYARD, 0, -1);
        d.ok(0, new Action.DeclareAttack(t.uid, Action.DeclareAttack.DIRECT));
    }

    // ------------------------------------------------------------------ Photon Crusher / Leo / Circle

    @Test
    void photonCrusherDefendsAfterItsAttack() {
        RealDuel d = main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance c = d.monster("Photon Crusher", 0);
        d.toBattle(3);
        attack(d, c, null);
        d.settle();
        assertFalse(now(d, c).position().isAttack());
    }

    @Test
    void photonLeoShufflesTheOpponentsHandAndRedraws() {
        RealDuel d = main();
        emptyHand(d, 1);
        d.hand("Dark Hole", 1);
        d.hand("Dark Hole", 1);
        CardInstance leo = d.hand("Photon Leo", 0);
        CardInstance a = d.monster("Beaver Warrior", 0);
        normal(d, 0, leo, a);
        fire(d, leo);
        d.settle();
        assertEquals(2, d.handSize(1));
    }

    @Test
    void photonLeoWithAnEmptyOpponentHandDoesNotTrigger() {
        RealDuel d = main();
        emptyHand(d, 1);
        CardInstance leo = d.hand("Photon Leo", 0);
        normal(d, 0, leo, d.monster("Beaver Warrior", 0));
        d.settle();
        assertEquals(0, d.handSize(1));
    }

    @Test
    void photonCircleHalvesItsOwnBattleDamage() {
        RealDuel d = main();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance circle = d.monster("Photon Circle", 0), foe = d.monster("Gogogo Giant", 1);
        d.toBattle(2);
        attack(d, foe, circle);
        d.settle();
        assertEquals(8000 - 500, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, circle));
    }

    // ------------------------------------------------------------------ Wind-Up Rat / Honeybee

    @Test
    void windUpRatDefendsAndRevivesOnceWhileFaceUp() {
        RealDuel d = main();
        CardInstance rat = d.monster("Wind-Up Rat", 0), dog = d.grave("Wind-Up Dog", 0), bat = d.grave("Wind-Up Bat", 0);
        d.grave("Beaver Warrior", 0);
        d.activate(0, rat, dog);
        d.settle();
        assertFalse(now(d, rat).position().isAttack());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dog));
        assertFalse(now(d, dog).position().isAttack());
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.ChangePosition(rat.uid));
        d.assertNeverOffered(0, rat);
        assertEquals(ZoneType.GRAVEYARD, zone(d, bat));
    }

    @Test
    void windUpRatInDefenseCannotActivate() {
        RealDuel d = main();
        CardInstance rat = d.monster("Wind-Up Rat", 0, BattlePosition.FACE_UP_DEFENSE);
        d.grave("Wind-Up Dog", 0);
        d.assertNeverOffered(0, rat);
    }

    @Test
    void honeybeeRecruitsAWindUpWhenDestroyedByBattle() {
        RealDuel d = main();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance bee = d.monster("Wind-Up Honeybee", 0);
        CardInstance knight = d.deck("Wind-Up Knight", 0);
        d.deck("Wind-Up Arsenal Zenmaioh", 0);
        d.toBattle(2);
        attack(d, d.monster("Beaver Warrior", 1), bee);
        fire(d, bee);
        pick(d, knight);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
    }

    // ------------------------------------------------------------------ Twin Photon Lizard

    @Test
    void twinPhotonLizardSplitsBackIntoItsMaterials() {
        RealDuel d = main();
        CardInstance twin = extra(d, "Twin Photon Lizard", 0);
        CardInstance a = d.hand("Photon Crusher", 0), b = d.hand("Photon Circle", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        d.activate(0, twin);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, twin));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    @Test
    void twinPhotonLizardNotFusionSummonedCannotSplit() {
        RealDuel d = main();
        CardInstance twin = d.summonedMonster("Twin Photon Lizard", 0);
        d.grave("Photon Crusher", 0);
        d.grave("Photon Circle", 0);
        d.assertNeverOffered(0, twin);
    }

    // ------------------------------------------------------------------ Utopia Ray

    @Test
    void utopiaRayXyzSummonsOnTopOfUtopiaAndKeepsItsMaterials() {
        RealDuel d = main();
        CardInstance u = xyz(d, "Number 39: Utopia", 0, 2);
        CardInstance r = extra(d, "Number C39: Utopia Ray", 0);
        assertFalse(d.e.xyzOptions(0).isEmpty());
        summonXyz(d, 0, r, u);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, r));
        assertEquals(3, units(d, r), "les 2 Matériels + Utopia");
        assertEquals(ZoneType.OVERLAY, zone(d, u));
    }

    @Test
    void utopiaRayNeedsUtopiaOrThreeLevel4Lights() {
        RealDuel d = main();
        CardInstance r = extra(d, "Number C39: Utopia Ray", 0);
        CardInstance other = xyz(d, "Number 25: Force Focus", 0, 1);
        assertFalse(d.submit(0, new Action.ProcedureSummon(r.uid, List.of(other.uid), Action.ANY_ZONE)).accepted());
    }

    @Test
    void utopiaRayBoostsOnlyAtLowLifePoints() {
        RealDuel d = main();
        CardInstance r = ray(d, 0), foe = d.monster("Gogogo Giant", 1);
        d.assertNeverOffered(0, r);
        setLifePoints(d, 0, 1000);
        d.activate(0, r);
        d.settle();
        assertEquals(3000, d.atk(r));
        assertEquals(1000, d.atk(foe));
        assertEquals(0, units(d, r));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(2500, d.atk(r));
        assertEquals(2000, d.atk(foe));
    }

    // ------------------------------------------------------------------ Dark Mist

    @Test
    void darkMistStealsHalfTheAtkOfTheMonsterItBattles() {
        RealDuel d = main();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance mist = xyz(d, "Number 96: Dark Mist", 0, 2), foe = d.monster("Gogogo Giant", 1);
        d.toBattle(2);
        attack(d, foe, mist);
        fire(d, mist);
        d.settle();
        assertEquals(1, units(d, mist));
        assertEquals(1100, d.atk(mist));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "1100 contre 1000 : la Brume gagne le combat");
    }

    @Test
    void darkMistAttackingDirectlyDoesNotTrigger() {
        RealDuel d = main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance mist = xyz(d, "Number 96: Dark Mist", 0, 2);
        d.toBattle(3);
        attack(d, mist, null);
        d.settle();
        assertEquals(2, units(d, mist));
    }

    // ------------------------------------------------------------------ Zenmaity / Zenmaioh

    @Test
    void zenmaitySummonsAWindUpFromDeckOncePerTurn() {
        RealDuel d = main();
        CardInstance z = xyz(d, "Wind-Up Carrier Zenmaity", 0, 2);
        CardInstance knight = d.deck("Wind-Up Knight", 0);
        d.deck("Wind-Up Dog", 0);
        d.activate(0, z, "deploy");
        d.settleOneForTest();   // le Matériel détaché
        pick(d, knight);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
        assertEquals(1, units(d, z));
        d.assertNeverOffered(0, z);
    }

    @Test
    void zenmaityRecoversAWindUpDestroyedByEffect() {
        RealDuel d = main();
        CardInstance z = xyz(d, "Wind-Up Carrier Zenmaity", 0, 2), dog = d.monster("Wind-Up Dog", 0);
        CardInstance bolt = d.hand("Gagagabolt", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.monster("Gagaga Magician", 1);
        d.activate(1, bolt, dog);
        d.passAll();
        fire(d, z, dog);
        d.settle();
        assertEquals(1, units(d, z));
        assertTrue(d.e.state().player(0).hand().stream().anyMatch(c -> c.uid == dog.uid));
    }

    @Test
    void zenmaityIgnoresBattleDestruction() {
        RealDuel d = main();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance z = xyz(d, "Wind-Up Carrier Zenmaity", 0, 2), bee = d.monster("Wind-Up Kitten", 0);
        d.toBattle(2);
        attack(d, d.monster("Gogogo Giant", 1), bee);
        d.settle();
        assertEquals(2, units(d, z));
        assertEquals(ZoneType.GRAVEYARD, zone(d, bee));
    }

    @Test
    void zenmaiohDestroysTwoSetCards() {
        RealDuel d = main();
        CardInstance z = xyz(d, "Wind-Up Arsenal Zenmaioh", 0, 2);
        CardInstance s = d.setCard("Dark Hole", 1), m = d.monster("Beaver Warrior", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(0, z, s, m);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, s));
        assertEquals(ZoneType.GRAVEYARD, zone(d, m));
    }

    @Test
    void zenmaiohNeedsTwoSetCards() {
        RealDuel d = main();
        CardInstance z = xyz(d, "Wind-Up Arsenal Zenmaioh", 0, 2);
        d.setCard("Dark Hole", 1);
        d.assertNeverOffered(0, z);
    }

    // ------------------------------------------------------------------ Gagagabolt / Galaxy Storm / Weights / Wave / Guard

    @Test
    void gagagaboltNeedsAGagaga() {
        RealDuel d = main();
        CardInstance bolt = d.hand("Gagagabolt", 0), target = d.setCard("Dark Hole", 1);
        d.assertNeverOffered(0, bolt);
        d.monster("Gagaga Girl", 0);
        d.activate(0, bolt, target);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
    }

    @Test
    void galaxyStormDestroysAnEmptyXyzOnly() {
        RealDuel d = main();
        CardInstance storm = d.hand("Galaxy Storm", 0);
        xyz(d, "Number 39: Utopia", 1, 1);
        d.assertNeverOffered(0, storm);
        CardInstance empty = xyz(d, "Number 25: Force Focus", 1, 0);
        d.activate(0, storm, empty);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, empty));
    }

    @Test
    void weightsCopyTheChosenLevelAndDrawIfItWasTheLower() {
        RealDuel d = main();
        CardInstance w = d.hand("Weights & Zenmaisures", 0);
        CardInstance bat = d.monster("Wind-Up Bat", 0), knight = d.monster("Wind-Up Knight", 0);
        int before = d.handSize(0);
        d.activate(0, w, bat, knight);
        pick(d, bat);
        option(d, 0);
        d.settle();
        assertEquals(1, level(d, knight));
        assertEquals(before, d.handSize(0), "la Magie part (-1) puis pioche (+1)");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(4, level(d, knight));
    }

    @Test
    void weightsNeedDifferentLevelsAndNoDrawWhenTheHigherIsChosen() {
        RealDuel d = main();
        CardInstance w = d.hand("Weights & Zenmaisures", 0);
        CardInstance bat = d.monster("Wind-Up Bat", 0);
        d.monster("Wind-Up Honeybee", 0);
        d.assertNeverOffered(0, w);
        CardInstance knight = d.monster("Wind-Up Knight", 0);
        int before = d.handSize(0);
        d.activate(0, w, bat, knight);
        pick(d, knight);
        d.settle();
        assertEquals(4, level(d, bat));
        assertEquals(before - 1, d.handSize(0));
    }

    @Test
    void galaxyWaveBurnsOnEachOfYourXyzSummons() {
        RealDuel d = main();
        d.activate(0, d.hand("Galaxy Wave", 0));
        d.settle();
        CardInstance u = extra(d, "Number 39: Utopia", 0);
        summonXyz(d, 0, u, d.monster("Gene-Warped Warwolf", 0), d.monster("Gene-Warped Warwolf", 0));
        d.settle();
        assertEquals(7500, d.lp(1));
    }

    @Test
    void gagagaguardProtectsYourMonstersThisTurn() {
        RealDuel d = main();
        CardInstance guard = d.setCard("Gagagaguard", 0);
        CardInstance girl = d.monster("Gagaga Girl", 0);
        d.assertNeverOffered(0, guard);
        d.monster("Gagaga Magician", 0);
        d.activate(0, guard);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, girl));
    }

    // ------------------------------------------------------------------ Zenmailstrom

    @Test
    void zenmailstromSummonsFromHandThenATwinFromDeck() {
        RealDuel d = main();
        CardInstance trap = d.setCard("Zenmailstrom", 0), knight = d.monster("Wind-Up Knight", 0);
        CardInstance fromHand = d.hand("Wind-Up Dog", 0), twin = d.deck("Wind-Up Dog", 0);
        d.deck("Wind-Up Bat", 0);
        d.activate(0, trap);
        pick(d, knight);
        for (int i = 0; i < 10; i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else if (d.decision() instanceof PendingDecision.SelectCards q)
                d.ok(q.player(), new Action.Select(List.of(q.candidates().contains(twin.uid) ? twin.uid : q.candidates().getFirst())));
            else break;
        }
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, knight));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fromHand));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin), "le jumeau choisi");
    }

    @Test
    void zenmailstromNeedsA1500WindUpAndAWindUpInHand() {
        RealDuel d = main();
        CardInstance trap = d.setCard("Zenmailstrom", 0);
        d.hand("Wind-Up Dog", 0);
        d.monster("Wind-Up Bat", 0);
        d.assertNeverOffered(0, trap);
    }

    // ------------------------------------------------------------------ Wind-Up Shark

    @Test
    void sharkComesOutWhenAWindUpIsSummonedAndShiftsItsLevel() {
        RealDuel d = main();
        CardInstance shark = d.hand("Wind-Up Shark", 0), dog = d.hand("Wind-Up Dog", 0);
        normal(d, 0, dog);
        fire(d, shark);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, shark));
        d.activate(0, shark, "level_down");
        d.settle();
        assertEquals(3, level(d, shark));
        d.assertNeverOffered(0, shark);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(4, level(d, shark));
    }

    // ------------------------------------------------------------------ Photon Trident

    @Test
    void tridentBoostsPiercesAndDestroysASpellTrap() {
        RealDuel d = main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance crusher = d.monster("Photon Crusher", 0);
        CardInstance wall = d.monster("Photon Lizard", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance trap = d.setCard("Dark Hole", 1), trident = d.hand("Photon Trident", 0);
        d.activate(0, trident, crusher);
        d.settle();
        assertEquals(2700, d.atk(crusher));
        d.toBattle(3);
        attack(d, crusher, wall);
        fire(d, trident, trap);
        d.settle();
        assertEquals(8000 - 1500, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }
}
