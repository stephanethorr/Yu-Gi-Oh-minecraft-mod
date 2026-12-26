package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** REDU lot A (+ Excalibur, CT09) : un test par carte, joué comme le client. */
class ReduATest {

    private static CardInstance mat(RealDuel d, CardInstance xyz, String name) {
        CardInstance m = d.hand(name, xyz.controller());
        d.e.state().moveCard(m, ZoneType.OVERLAY, xyz.controller(), xyz.uid);
        return m;
    }

    private static CardInstance xyzWith(RealDuel d, String name, int p, int units) {
        CardInstance x = d.summonedMonster(name, p);
        for (int i = 0; i < units; i++) mat(d, x, "Beaver Warrior");
        return x;
    }

    private static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    private static boolean tryXyz(RealDuel d, CardInstance x, CardInstance... mats) {
        return d.submit(0, new Action.ProcedureSummon(x.uid, java.util.Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE)).accepted();
    }

    // ------------------------------------------------------------------ Héroïque

    @Test
    void excaliburDoublesOriginalAtkUntilOpponentsEndPhase() {
        var d = turn(3);
        var x = xyzWith(d, "Heroic Champion - Excalibur", 0, 2);
        d.activate(0, x);
        d.settle();
        assertEquals(4000, d.atk(x));
        assertTrue(now(d, x).overlayUnits().isEmpty());
        d.endTurn();
        assertEquals(4000, d.atk(x), "encore pendant le tour adverse");
        d.endTurn();
        assertEquals(2000, d.atk(x));
    }

    @Test
    void excaliburNeedsTwoMaterialsAndIsXyzSummonedWithWarriorsOnly() {
        var d = turn(3);
        var one = xyzWith(d, "Heroic Champion - Excalibur", 0, 1);
        assertFalse(d.canUse(0, one));
        var x = extra(d, "Heroic Champion - Excalibur", 0);
        var a = d.monster("Heroic Challenger - Double Lance", 0);
        var b = d.monster("Gene-Warped Warwolf", 0);
        assertFalse(tryXyz(d, x, a, b), "Warwolf n'est pas Guerrier");
    }

    @Test
    void doubleLanceSummonsAnotherInDefenseFromGraveyard() {
        var d = turn(3);
        emptyHand(d, 0);
        var a = d.hand("Heroic Challenger - Double Lance", 0);
        var g = d.grave("Heroic Challenger - Double Lance", 0);
        normal(d, 0, a);
        fire(d, a);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertEquals(DEF, now(d, g).position());
    }

    @Test
    void doubleLanceIsNoXyzMaterialForNonWarriors() {
        var d = turn(3);
        var a = d.monster("Heroic Challenger - Double Lance", 0);
        var b = d.monster("Heroic Challenger - Double Lance", 0);
        var other = extra(d, "Number 39: Utopia", 0);                     // Guerrier : accepté
        var nonWarrior = extra(d, "Leviair the Sea Dragon", 0);
        var w = d.monster("Gene-Warped Warwolf", 0);
        assertFalse(tryXyz(d, nonWarrior, a, w));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.xyz(RealDuel.card("Number 17: Leviathan Dragon"),
                java.util.List.of(a.data, b.data)));
        assertTrue(com.ygocraft.engine.summon.MaterialRules.xyz(RealDuel.card("Heroic Champion - Excalibur"),
                java.util.List.of(a.data, b.data)));
        assertTrue(tryXyz(d, other, a, b));
    }

    @Test
    void spartanGainsTheOtherHeroicsAtkWhenOpponentAttacks() {
        var d = turn(2);
        var s = d.monster("Heroic Challenger - Spartan", 0);
        var h = d.monster("Heroic Challenger - War Hammer", 0);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        attack(d, foe, s);
        fire(d, s, h);
        d.passAll();
        assertEquals(1600 + 2100, d.atk(s));
        d.settle();
        d.endTurn();
        assertEquals(1600, d.atk(s), "jusqu'à la fin de la Battle Phase");
    }

    @Test
    void warHammerEquipsOnlyOneDestroyedMonster() {
        var d = turn(3);
        var h = d.monster("Heroic Challenger - War Hammer", 0);
        var foe = d.monster("Mystical Elf", 1, ATK);
        attack(d, h, foe);
        fire(d, h);
        d.settle();
        assertEquals(h.uid, now(d, foe).equippedToUid());
        assertEquals(2100 + 800, d.atk(h));
        d.advanceTo(5, Phase.MAIN1);
        var foe2 = d.monster("Mystical Elf", 1, ATK);
        attack(d, h, foe2);
        d.settle();
        assertNull(now(d, foe2).equippedToUid(), "un seul à la fois");
        assertEquals(2100 + 800, d.atk(h));
    }

    @Test
    void swordshieldFromHandProtectsForTheTurn() {
        var d = turn(2);
        emptyHand(d, 0);
        var shield = d.hand("Heroic Challenger - Swordshield", 0);
        var s = d.monster("Heroic Challenger - Spartan", 0);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        attack(d, foe, s);
        d.windowFor(0);
        d.activate(0, shield);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, shield));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void swordshieldNeedsAHeroic() {
        var d = turn(3);
        var shield = d.hand("Heroic Challenger - Swordshield", 0);
        d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, shield));
    }

    @Test
    void heroicChanceDoublesAtkAndForbidsDirectAttacks() {
        var d = turn(3);
        var h = d.monster("Heroic Challenger - Spartan", 0);
        var c1 = d.hand("Heroic Chance", 0);
        var c2 = d.hand("Heroic Chance", 0);
        d.activate(0, c1, h);
        d.passAll();
        assertEquals(3200, d.atk(h));
        assertFalse(d.canUse(0, c2), "une par tour");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(h.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.endTurn();
        assertEquals(1600, d.atk(h));
    }

    @Test
    void retributionSwordSharesDamageAndDestroysTheBattlingMonsterEvenIfTheEquippedDies() {
        var d = turn(2);
        var s = d.monster("Heroic Challenger - Spartan", 0);
        var sword = d.setCard("Heroic Retribution Sword", 0);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        attack(d, foe, s);
        d.windowFor(0);
        d.activate(0, sword, s);
        d.passAll();
        d.settle();
        assertEquals(8000 - 1400, d.lp(0));
        assertEquals(8000 - 1400, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, s));
    }

    // ------------------------------------------------------------------ Chronomal

    @Test
    void mayanMachineCountsAsTwoTributesForMachinesOnly() {
        var d = turn(3);
        emptyHand(d, 0);
        var m = d.monster("Chronomaly Mayan Machine", 0);
        var dragon = d.hand("Blue-Eyes White Dragon", 0);
        assertFalse(tryNormal(d, 0, dragon));
        var machine = d.hand("Superdimensional Robot Galaxy Destroyer", 0);
        var fortress = d.hand("Perfect Machine King", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(dragon.uid, java.util.List.of(m.uid))).accepted());
        normal(d, 0, fortress, m);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fortress));
    }

    @Test
    void colossalHeadTurnsAnAttackerToDefenseOncePerTurn() {
        var d = turn(3);
        var head = d.grave("Chronomaly Colossal Head", 0);
        var second = d.grave("Chronomaly Colossal Head", 0);
        var foe = d.monster("Gene-Warped Warwolf", 1);
        var low = d.monster("Kuriboh", 1);
        var offer = d.offer(0, head).orElseThrow();
        assertFalse(offer.targetCandidates().contains(low.uid), "Niveau 1");
        d.activate(0, head, foe);
        d.passAll();
        option(d, 0);
        assertEquals(DEF, now(d, foe).position());
        assertEquals(ZoneType.BANISHED, zone(d, head));
        d.monster("Gene-Warped Warwolf", 1);
        assertFalse(d.canUse(0, second));
    }

    @Test
    void goldenJetRaisesChronomalyLevels() {
        var d = turn(3);
        var j = d.monster("Chronomaly Golden Jet", 0);
        var moai = d.monster("Chronomaly Moai", 0);
        var other = d.monster("Beaver Warrior", 0);
        d.activate(0, j);
        d.passAll();
        assertEquals(5, level(d, j));
        assertEquals(6, level(d, moai));
        assertEquals(4, level(d, other));
        assertFalse(d.canUse(0, j), "une fois par tour");
        d.endTurn();
        assertEquals(5, level(d, j));
    }

    @Test
    void crystalBonesSummonsItselfAndAnAlly() {
        var d = turn(3);
        emptyHand(d, 0);
        var b = d.hand("Chronomaly Crystal Bones", 0);
        var ally = d.grave("Chronomaly Moai", 0);
        d.grave("Chronomaly Crystal Bones", 0);
        assertFalse(tryProcedure(d, 0, b), "adversaire sans monstre");
        d.monster("Beaver Warrior", 1);
        procedure(d, 0, b);
        fire(d, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ally));
    }

    @Test
    void moaiSummonsItselfInDefense() {
        var d = turn(3);
        var moai = d.hand("Chronomaly Moai", 0);
        assertFalse(tryProcedure(d, 0, moai));
        d.monster("Chronomaly Golden Jet", 0);
        procedure(d, 0, moai);
        d.settle();
        assertEquals(DEF, now(d, moai).position());
    }

    @Test
    void crystalSkullDiscardsToSearchOncePerTurn() {
        var d = turn(3);
        var skull = d.hand("Chronomaly Crystal Skull", 0);
        var skull2 = d.hand("Chronomaly Crystal Skull", 0);
        var moai = d.deck("Chronomaly Moai", 0);
        assertFalse(d.canUse(0, skull), "aucun Chronomaly");
        d.monster("Chronomaly Golden Jet", 0);
        d.activate(0, skull);
        d.passThenPick(moai);
        assertEquals(ZoneType.HAND, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Chronomaly Moai")).get(0).zone());
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertFalse(d.canUse(0, skull2));
    }

    @Test
    void chrononautSurvivesAndReflectsDamage() {
        var d = turn(2);
        var c = xyzWith(d, "Chronomaly Crystal Chrononaut", 0, 2);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        attack(d, foe, c);
        fire(d, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));
        assertEquals(8000, d.lp(0));
        assertEquals(8000 - 900, d.lp(1));
        assertEquals(1, now(d, c).overlayUnits().size());
    }

    @Test
    void machuMechBurnsTheAtkDifferenceAndGainsIt() {
        var d = turn(3);
        var m = xyzWith(d, "Number 33: Chronomaly Machu Mech", 0, 2);
        var foe = d.monster("Gene-Warped Warwolf", 1);
        foe.addStatModifier(-500, 0);
        d.activate(0, m, foe);
        d.settle();
        assertEquals(7500, d.lp(1));
        assertEquals(2400 + 500, d.atk(m));
    }

    @Test
    void technologyBanishesLooksAndRestrictsSpecialSummons() {
        var d = turn(3);
        emptyHand(d, 0);
        var tech = d.hand("Chronomaly Technology", 0);
        var dead = d.grave("Chronomaly Moai", 0);
        var top = d.e.state().player(0).deck();
        var first = top.get(0);
        var second = top.get(1);
        d.activate(0, tech, dead);
        d.passThenPick(second);
        assertEquals(ZoneType.BANISHED, zone(d, dead));
        assertEquals(1, d.handSize(0));
        assertEquals(1, d.graveSize(0) - 1, "la carte non choisie + Technology");
        var lance = d.hand("Heroic Challenger - Double Lance", 0);
        d.grave("Heroic Challenger - Double Lance", 0);
        normal(d, 0, lance);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, c -> true).size(), "pas d'Invocation Spéciale hors Chronomaly");
    }

    @Test
    void technologyImpossibleAfterAnotherSpecialSummon() {
        var d = turn(3);
        d.grave("Chronomaly Moai", 0);
        var tech = d.hand("Chronomaly Technology", 0);
        var bones = d.hand("Photon Caesar", 0);
        var lance = d.hand("Heroic Challenger - Double Lance", 0);
        d.grave("Heroic Challenger - Double Lance", 0);
        assertTrue(d.canUse(0, tech));
        normal(d, 0, lance);
        fire(d, lance);
        d.settle();
        assertFalse(d.canUse(0, tech));
    }

    @Test
    void pyramidEyeTabletBoostsChronomaly() {
        var d = turn(3);
        var j = d.monster("Chronomaly Golden Jet", 0);
        var other = d.monster("Beaver Warrior", 0);
        var t = d.hand("Chronomaly Pyramid Eye Tablet", 0);
        d.activate(0, t);
        d.passAll();
        assertEquals(2100, d.atk(j));
        assertEquals(1200, d.atk(other));
    }

    @Test
    void stonehengeSummonsFromDeckAndLocksPosition() {
        var d = turn(2);
        var j = d.monster("Chronomaly Golden Jet", 0);
        var st = d.setCard("Stonehenge Methods", 0);
        var next = d.deck("Chronomaly Crystal Bones", 0);
        d.deck("Chronomaly Moai", 0);                                       // Niveau 5 : exclu
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        attack(d, foe, j);
        d.untilOffered(0, st);
        d.activate(0, st);
        d.passThenPick(next);
        var summoned = d.onField(0, "Chronomaly Crystal Bones");
        assertNotNull(summoned);
        assertEquals(DEF, summoned.position());
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.ChangePosition(summoned.uid)).accepted());
    }

    // ------------------------------------------------------------------ Xyz

    @Test
    void phoenixBowEquipsUtopiaRayAndBurns() {
        var d = turn(3);
        var ray = d.summonedMonster("Number C39: Utopia Ray", 0);
        var bow = d.hand("ZW - Phoenix Bow", 0);
        var bow2 = d.hand("ZW - Phoenix Bow", 0);
        d.activate(0, bow, ray);
        d.passAll();
        assertEquals(2500 + 1100, d.atk(ray));
        assertFalse(d.canUse(0, bow2), "un seul");
        assertFalse(tryNormal(d, 0, bow2), "ni en monstre pendant qu'un exemplaire est équipé");
        var foe = d.monster("Mystical Elf", 1, ATK);
        attack(d, ray, foe);
        d.settle();
        assertEquals(8000 - (3600 - 800) - 1000, d.lp(1));
    }

    @Test
    void photonCaesarCallsAnotherFromDeck() {
        var d = turn(3);
        var f = d.monster("Beaver Warrior", 0);
        var g = d.monster("Beaver Warrior", 0);
        var c = d.hand("Photon Caesar", 0);
        var inDeck = d.deck("Photon Caesar", 0);
        normal(d, 0, c, f, g);
        fire(d, c);
        pick(d, inDeck);
        option(d, 0);
        d.settle();
        assertEquals(2, d.where(0, ZoneType.MONSTER_ZONE, m -> m.data.name().equals("Photon Caesar")).size());
    }

    @Test
    void galaxyDestroyerWipesBackrowAndBlocksResponses() {
        var d = turn(3);
        var x = xyzWith(d, "Superdimensional Robot Galaxy Destroyer", 0, 3);
        var mst = d.setCard("Mystical Space Typhoon", 1);
        var mirror = d.setCard("Mirror Force", 1);
        d.activate(0, x);
        pick(d, d.e.state().card(x.uid).overlayUnits().get(0));
        assertFalse(d.canUse(1, mst), "pas de Magie/Piège en réponse");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mst));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mirror));
        assertEquals(2, now(d, x).overlayUnits().size());
    }

    @Test
    void atlandisEquipsANumberThenHalvesLifePoints() {
        var d = turn(3);
        emptyHand(d, 0);
        var x = extra(d, "Number 6: Chronomaly Atlandis", 0);
        var u = d.grave("Number 39: Utopia", 0);
        var a = d.monster("Summoned Skull", 0);
        var b = d.monster("Summoned Skull", 0);
        d.ok(0, new Action.ProcedureSummon(x.uid, java.util.List.of(a.uid, b.uid), Action.ANY_ZONE));
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards s; i++) d.ok(s.player(), new Action.Select(java.util.List.of(0)));
        fire(d, x, u);
        d.settle();
        assertEquals(x.uid, now(d, u).equippedToUid());
        assertEquals(2600 + 1250, d.atk(x));
        d.activate(0, x);
        d.settle();
        assertEquals(4000, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, u));
        assertEquals(1, now(d, x).overlayUnits().size());
        d.ok(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void gagagarevengeRevivesDestroysAndRewardsXyzUse() {
        var d = turn(3);
        var mag = d.grave("Gagaga Magician", 0);
        var rev = d.hand("Gagagarevenge", 0);
        d.activate(0, rev, mag);
        d.passAll();
        option(d, 0);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mag));
        var x = extra(d, "Number 39: Utopia", 0);
        var partner = d.monster("Beaver Warrior", 0);
        assertTrue(tryXyz(d, x, mag, partner));
        d.settle();
        assertEquals(2500 + 300, d.atk(x));
    }

    @Test
    void gagagarevengeDestroysItsMonsterWhenItLeaves() {
        var d = turn(3);
        var mag = d.grave("Gagaga Magician", 0);
        var rev = d.hand("Gagagarevenge", 0);
        d.activate(0, rev, mag);
        d.passAll();
        option(d, 0);
        var mst = d.setCard("Mystical Space Typhoon", 0);
        d.activate(0, mst, rev);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mag));
    }

    @Test
    void overlayRegenAttachesItself() {
        var d = turn(3);
        var x = xyzWith(d, "Number 39: Utopia", 0, 1);
        var spell = d.hand("Overlay Regen", 0);
        d.activate(0, spell, x);
        d.passAll();
        assertEquals(ZoneType.OVERLAY, zone(d, spell));
        assertEquals(2, now(d, x).overlayUnits().size());
    }

    @Test
    void galaxyQueensLightSharesTheLevel() {
        var d = turn(3);
        var dm = d.monster("Dark Magician", 0);
        var a = d.monster("Beaver Warrior", 0);
        var c = d.hand("Galaxy Queen's Light", 0);
        d.activate(0, c, dm);
        d.passAll();
        assertEquals(7, level(d, a));
        d.endTurn();
        assertEquals(4, level(d, a));
    }

    @Test
    void gagagarushNegatesDestroysAndBurns() {
        var d = turn(3);
        var mag = d.monster("Gagaga Magician", 0);
        var rush = d.setCard("Gagagarush", 0);
        var kit = d.monster("Wind-Up Kitten", 1);
        d.endTurn();
        var offer = d.offer(1, kit).orElseThrow();
        d.activate(1, kit, mag);
        d.untilOffered(0, rush);
        d.activate(0, rush);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mag));
        assertEquals(ZoneType.GRAVEYARD, zone(d, kit));
        assertEquals(8000 - 800, d.lp(1));
    }

    @Test
    void xyzSoulBoostsAndCanReturnToExtraDeck() {
        var d = turn(3);
        var dead = d.grave("Number 39: Utopia", 1);
        var a = d.monster("Beaver Warrior", 0);
        var soul = d.setCard("Xyz Soul", 0);
        d.activate(0, soul, dead);
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(1200 + 800, d.atk(a));
        assertEquals(1, d.where(1, ZoneType.EXTRA_DECK, c -> c.data.name().equals("Number 39: Utopia")).size());
        d.endTurn();
        assertEquals(1200, d.atk(a));
    }

    @Test
    void doubleLanceIsNoSynchroMaterial() {
        var d = turn(3);
        var tuner = d.monster("Junk Synchron", 0);
        var lance = d.monster("Heroic Challenger - Double Lance", 0);
        var w = d.monster("Gene-Warped Warwolf", 0);
        var rose = extra(d, "Black Rose Dragon", 0);
        assertFalse(tryXyz(d, rose, tuner, lance), "Double Lance refusé en Synchro");
        assertTrue(tryXyz(d, rose, tuner, w));
    }

}
