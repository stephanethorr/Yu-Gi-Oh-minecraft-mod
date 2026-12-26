package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** ABYR / CBLZ lot E : un test au moins par carte, joué comme le client. */
class AbyrETest {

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

    private static int units(RealDuel d, CardInstance c) { return now(d, c).overlayUnits().size(); }

    private static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    private static void direct(RealDuel d, CardInstance attacker) { attack(d, attacker, null); d.settle(); }

    // ------------------------------------------------------------------ Héraldique

    @Test
    void aberconwayBanishesItsTwinToRecallAHeraldicBeast() {
        var d = turn(3);
        var a = d.grave("Heraldic Beast Aberconway", 0);
        assertFalse(d.canUse(0, a), "sans jumeau");
        var b = d.grave("Heraldic Beast Aberconway", 0);
        var leo = d.grave("Heraldic Beast Leo", 0);
        d.activate(0, a);
        d.passThenPick(leo);
        assertEquals(ZoneType.BANISHED, zone(d, b));
        assertEquals(ZoneType.HAND, zone(d, leo));
        d.grave("Heraldic Beast Aberconway", 0);
        assertFalse(d.canUse(0, a), "une fois par tour");
    }

    @Test
    void bernersFalconMakesHighLevelsFour() {
        var d = turn(3);
        emptyHand(d, 0);
        var big = d.monster("Blue-Eyes White Dragon", 0);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        var f = d.hand("Heraldic Beast Berners Falcon", 0);
        normal(d, 0, f);
        fire(d, f);
        d.settle();
        assertEquals(4, level(d, big));
        assertEquals(8, level(d, foe));
    }

    @Test
    void basiliskDestroysTheMonsterItBattlesAfterDamage() {
        var d = turn(3);
        var b = d.monster("Heraldic Beast Basilisk", 0);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, b, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "même si la Basilisk meurt au combat");
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void basiliskAlsoDestroysAFaceDownDefenderThatSurvived() {
        var d = turn(3);
        var b = d.monster("Heraldic Beast Basilisk", 0);
        var foe = d.monster("Blue-Eyes White Dragon", 1, DOWN);
        attack(d, b, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    @Test
    void ealeNeedsTwoHeraldicBeasts() {
        var d = turn(3);
        var eale = d.hand("Heraldic Beast Eale", 0);
        d.monster("Heraldic Beast Leo", 0);
        assertFalse(tryProcedure(d, 0, eale));
        d.monster("Heraldic Beast Basilisk", 0);
        procedure(d, 0, eale);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, eale));
    }

    @Test
    void twinHeadedEagleAttachesTwoHeraldicToAnEmptyXyz() {
        var d = turn(3);
        var eagle = d.grave("Heraldic Beast Twin-Headed Eagle", 0);
        var full = xyzWith(d, "Number 8: Heraldic King Genom-Heritage", 0, 1);
        var a = d.grave("Heraldic Beast Leo", 0);
        var b = d.grave("Heraldic Beast Basilisk", 0);
        assertFalse(d.canUse(0, eagle), "l'Xyz a encore un Matériel");
        var empty = xyzWith(d, "Number 61: Volcasaurus", 0, 0);
        d.activate(0, eagle, empty, a, b);
        d.settle();
        assertEquals(2, units(d, empty));
        assertEquals(ZoneType.BANISHED, zone(d, eagle));
        assertEquals(1, units(d, full));
    }

    @Test
    void unicornRevivesAPsychicXyzWithEffectsNegated() {
        var d = turn(3);
        var u = d.grave("Heraldic Beast Unicorn", 0);
        var x = d.grave("Number 8: Heraldic King Genom-Heritage", 0);
        x.markProperlySummoned();
        d.activate(0, u, x);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
                assertEquals(ZoneType.BANISHED, zone(d, u));
        d.monster("Blue-Eyes White Dragon", 1);
        assertFalse(d.canUse(0, x), "ni Matériel, ni effet : annulé");
    }

    @Test
    void leoDestroysItselfAtEndPhaseAfterNormalSummonAndSearchesWhenSent() {
        var d = turn(3);
        emptyHand(d, 0);
        var leo = d.hand("Heraldic Beast Leo", 0);
        var found = d.deck("Heraldic Beast Eale", 0);
        normal(d, 0, leo);
        d.settle();
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, leo));
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    @Test
    void leoSpecialSummonedStaysAtEndPhase() {
        var d = turn(3);
        var leo = d.monster("Heraldic Beast Leo", 0);
        d.endTurn();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, leo));
    }

    @Test
    void heraldryRebornRevivesAHeraldicBeast() {
        var d = turn(3);
        var s = d.hand("Heraldry Reborn", 0);
        assertFalse(d.canUse(0, s));
        var g = d.grave("Heraldic Beast Leo", 0);
        d.activate(0, s, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
    }

    @Test
    void heraldryChangeSummonsFromHandAndEndsTheBattlePhase() {
        var d = turn(2);
        var trap = d.setCard("Heraldry Change", 0);
        var h = d.hand("Heraldic Beast Leo", 0);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, foe, null);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, h));
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
        assertEquals(8000, d.lp(0));
    }

    @Test
    void advancedHeraldryArtRevivesTwoThenXyzSummons() {
        var d = turn(3);
        var art = d.hand("Advanced Heraldry Art", 0);
        var a = d.grave("Heraldic Beast Leo", 0);
        var b = d.grave("Heraldic Beast Basilisk", 0);
        assertFalse(d.canUse(0, art), "pas de Xyz dans l'Extra Deck");
        var king = extra(d, "Number 8: Heraldic King Genom-Heritage", 0);
        d.activate(0, art, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, king));
        assertEquals(2, units(d, king));
        assertEquals(ZoneType.OVERLAY, zone(d, a));
    }

    // ------------------------------------------------------------------ Numbers

    @Test
    void dysonSphereNegatesAttacksWhileItHasMaterials() {
        var d = turn(2);
        var dy = xyzWith(d, "Number 9: Dyson Sphere", 0, 1);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, foe, dy);
        d.untilOffered(0, dy);
        d.activate(0, dy, "sphere");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dy));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void dysonSphereAbsorbsTwoMonstersWhenItHasNoMaterial() {
        var d = turn(2);
        var dy = xyzWith(d, "Number 9: Dyson Sphere", 0, 0);
        var a = d.grave("Beaver Warrior", 0);
        var b = d.grave("Mystical Elf", 0);
        var foe = d.monster("Summoned Skull", 1);
        attack(d, foe, dy);
        fire(d, dy, a, b);
        d.passAll();
        assertEquals(2, units(d, dy));
    }

    @Test
    void dysonSphereAttacksDirectlyOnlyAgainstStrongerMonsters() {
        var d = turn(3);
        var dy = xyzWith(d, "Number 9: Dyson Sphere", 0, 1);
        d.monster("Mystical Elf", 1);
        assertFalse(d.canUse(0, dy), "aucun monstre plus fort");
        d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, dy, "pierce");
        d.settle();
        direct(d, dy);
        assertEquals(8000 - 2800, d.lp(1));
    }

    @Test
    void genomHeritageCopiesNameAtkAndEffectsUntilTheEndPhase() {
        var d = turn(3);
        var king = xyzWith(d, "Number 8: Heraldic King Genom-Heritage", 0, 0);
        var foe = xyzWith(d, "Number 61: Volcasaurus", 1, 1);
        d.activate(0, king, foe);
        d.settle();
        assertEquals("Number 61: Volcasaurus", now(d, king).data.name());
        assertEquals(2500, d.atk(king));
        assertEquals(0, d.atk(foe));
        d.endTurn();
        assertEquals("Number 8: Heraldic King Genom-Heritage", now(d, king).data.name());
        assertEquals(2400, d.atk(king));
    }

    @Test
    void blackshipSendsAWeakerMonsterAndBurnsButCannotAttack() {
        var d = turn(3);
        var ship = xyzWith(d, "Number 50: Blackship of Corn", 0, 1);
        d.monster("Blue-Eyes White Dragon", 1);
        assertFalse(d.canUse(0, ship), "ATK supérieure : pas de cible");
        var small = d.monster("Mystical Elf", 1);
        d.activate(0, ship, small);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, small));
        assertEquals(7000, d.lp(1));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(ship.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void stringsPutsCountersThenDestroysAtOpponentsEndPhase() {
        var d = turn(3);
        var s = xyzWith(d, "Number 40: Gimmick Puppet of Strings", 0, 1);
        var mine = d.monster("Mystical Elf", 0);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, s);
        d.settle();
        assertTrue(d.e.viewFor(0).markersOf(foe.uid).stream().anyMatch(m -> m.key().equals("shown_string")));
        d.endTurn();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "pas à ma propre End Phase");
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
        assertEquals(7000, d.lp(1));
    }

    @Test
    void volcasaurusDestroysAndBurnsForOriginalAtkButNoDirectAttack() {
        var d = turn(3);
        var v = xyzWith(d, "Number 61: Volcasaurus", 0, 1);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, v, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(5000, d.lp(1));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(v.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void freezadonPaysADetachForAnotherXyzOncePerTurn() {
        var d = turn(3);
        var f = xyzWith(d, "Number 19: Freezadon", 0, 2);
        var v = xyzWith(d, "Number 61: Volcasaurus", 0, 0);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, v, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(1, units(d, f));
        var ship = xyzWith(d, "Number 50: Blackship of Corn", 0, 0);
        d.monster("Mystical Elf", 1);
        assertFalse(d.canUse(0, ship), "Freezadon déjà utilisé ce tour");
    }

    @Test
    void freezadonReplacesAtMostOneMaterial() {
        var d = turn(3);
        xyzWith(d, "Number 19: Freezadon", 0, 2);
        var x = xyzWith(d, "Heroic Champion - Excalibur", 0, 0);
        assertFalse(d.canUse(0, x), "2 à détacher, Freezadon n'en remplace qu'un");
        mat(d, x, "Beaver Warrior");
        d.activate(0, x);
        d.settle();
        assertEquals(0, units(d, x));
    }

    @Test
    void goldRatDrawsThenShufflesOneCard() {
        var d = turn(3);
        var rat = xyzWith(d, "Number 56: Gold Rat", 0, 1);
        int hand = d.handSize(0), deck = d.e.state().player(0).deck().size();
        d.activate(0, rat);
        d.settle();
        assertEquals(hand, d.handSize(0));
        assertEquals(deck, d.e.state().player(0).deck().size());
        assertEquals(0, units(d, rat));
    }

    @Test
    void puppetLeoWinsAtThreeDestinyCounters() {
        var d = turn(3);
        var leo = xyzWith(d, "Number 88: Gimmick Puppet of Leo", 0, 3);
        for (int t = 0; t < 3; t++) {
            d.activate(0, leo);
            d.settle();
            if (t < 2) {
                assertEquals(3 + 2 * t, d.e.state().turnNumber());
                d.endTurn();
                d.endTurn();
            }
        }
        assertTrue(d.e.state().isOver());
        assertEquals(0, d.e.state().winner());
    }

    @Test
    void puppetLeoNeedsAnEmptySpellTrapZoneAndSkipsTheBattlePhase() {
        var d = turn(3);
        var leo = xyzWith(d, "Number 88: Gimmick Puppet of Leo", 0, 1);
        var trap = d.setCard("Heraldry Change", 0);
        assertFalse(d.canUse(0, leo));
        d.e.state().moveCard(trap, ZoneType.HAND, 0, -1);
        d.activate(0, leo);
        d.settle();
        d.ok(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void heartEarthGrowsAndUsesMaterialsInsteadOfDying() {
        var d = turn(2);
        var h = xyzWith(d, "Number 53: Heart-eartH", 0, 1);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, foe, h);
        d.settle();
        assertEquals(100 + 3000, d.atk(h));
    }

    @Test
    void heartEarthDestroyedEmptyByAnEffectBecomesTheDragon() {
        var d = turn(3);
        var h = xyzWith(d, "Number 53: Heart-eartH", 0, 0);
        var dragon = extra(d, "Number 92: Heart-eartH Dragon", 0);
        var hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, h);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertEquals(1, units(d, dragon));
        assertEquals(ZoneType.OVERLAY, zone(d, h));
    }

    @Test
    void heartEarthDragonBanishesFreshCardsAtOpponentsEndPhase() {
        var d = turn(2);
        var dragon = xyzWith(d, "Number 92: Heart-eartH Dragon", 0, 1);
        var old = d.monster("Mystical Elf", 1);
        emptyHand(d, 1);
        var fresh = d.hand("Beaver Warrior", 1);
        var set = d.hand("Heraldry Change", 1);
        normal(d, 1, fresh);
        d.settle();
        d.ok(1, new Action.SetSpellTrap(set.uid));
        d.toTrigger(dragon);
        fire(d, dragon);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, fresh));
        assertEquals(ZoneType.BANISHED, zone(d, set));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, old));
        assertEquals(0, units(d, dragon));
    }

    @Test
    void heartEarthDragonReflectsAndComesBackStronger() {
        var d = turn(3);
        var dragon = xyzWith(d, "Number 92: Heart-eartH Dragon", 0, 1);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, dragon, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertEquals(8000, d.lp(0));
        assertEquals(5000, d.lp(1));
        d.advanceTo(5, Phase.MAIN1);
        d.banished("Mystical Elf", 1);
        d.banished("Mystical Elf", 0);
        var hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, dragon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertEquals(2000, d.atk(dragon));
    }

    // ------------------------------------------------------------------ ZW

    @Test
    void lightningBladeEquipsFromHandAndProtectsZwAndUtopia() {
        var d = turn(3);
        var u = xyzWith(d, "Number 39: Utopia", 0, 1);
        var z = d.hand("ZW - Lightning Blade", 0);
        d.activate(0, z, u);
        d.settle();
        assertEquals(u.uid, now(d, z).equippedToUid());
        assertEquals(2500 + 1200, d.atk(u));
        var z2 = d.hand("ZW - Lightning Blade", 0);
        assertFalse(d.canUse(0, z2), "1 seul face recto");
        d.endTurn();
        var mst = d.hand("Mystical Space Typhoon", 1);
        d.activate(1, mst, z);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, z), "ZW indestructible par les effets adverses");
        var hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, u), "l'Équipement est détruit à sa place");
        assertEquals(ZoneType.GRAVEYARD, zone(d, z));
    }

    @Test
    void tornadoBringerEquipsFromFieldAndShieldsFromBattle() {
        var d = turn(3);
        var u = xyzWith(d, "Number 39: Utopia", 0, 1);
        var z = d.monster("ZW - Tornado Bringer", 0);
        d.activate(0, z, u);
        d.settle();
        assertEquals(u.uid, now(d, z).equippedToUid());
        assertEquals(3800, d.atk(u));
        var copy = d.hand("ZW - Tornado Bringer", 0);
        assertFalse(tryNormal(d, 0, copy), "1 seul face recto");
        d.endTurn();
        var sw = d.hand("Change of Heart", 1);
        assertFalse(d.offer(1, sw).map(o -> o.targetCandidates().contains(u.uid)).orElse(false), "non ciblable par l'adversaire");
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        var bigger = d.monster("Blue-Eyes Ultimate Dragon", 1);
        attack(d, bigger, u);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, u));
        assertEquals(ZoneType.GRAVEYARD, zone(d, z));
        assertNotNull(foe);
    }

    @Test
    void ultimateShieldRecoversABanishedXyzThenEquips() {
        var d = turn(3);
        emptyHand(d, 0);
        var x = d.banished("Number 39: Utopia", 0);
        x.markProperlySummoned();
        var z = d.hand("ZW - Ultimate Shield", 0);
        normal(d, 0, z);
        fire(d, z, x);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        assertEquals(DEF, now(d, x).position());
        d.activate(0, z, x);
        d.settle();
        assertEquals(x.uid, now(d, z).equippedToUid());
        assertEquals(2000 + 2000, d.e.effectiveDef(now(d, x)));
    }

    @Test
    void leoArmsSearchesEquipsAndGrantsASecondAttack() {
        var d = turn(3);
        var arms = xyzWith(d, "ZW - Leo Arms", 0, 1);
        var found = d.deck("ZW - Lightning Blade", 0);
        d.activate(0, arms, "search");
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
        var u = xyzWith(d, "Number 39: Utopia", 0, 0);
        d.activate(0, arms, "equip", u);
        d.settle();
        assertEquals(2500 + 3000, d.atk(u));
        var a = d.monster("Mystical Elf", 1);
        var b = d.monster("Beaver Warrior", 1);
        assertFalse(d.canUse(0, arms));
        attack(d, u, a);
        d.settle();
        d.untilOffered(0, arms);
        d.activate(0, arms, "twice");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, arms));
        assertEquals(2500, d.atk(u));
        assertFalse(d.submit(0, new Action.DeclareAttack(u.uid, Action.DeclareAttack.DIRECT)).accepted());
        attack(d, u, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void leoArmsCannotAttackDirectly() {
        var d = turn(3);
        var arms = xyzWith(d, "ZW - Leo Arms", 0, 0);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(arms.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    // ------------------------------------------------------------------ autres

    @Test
    void elfuriaRestrictsXyzMaterialLevels() {
        var d = turn(3);
        emptyHand(d, 0);
        var e = d.monster("Mystical Fairy Elfuria", 0);
        assertFalse(d.canUse(0, e), "pas de VENT en main");
        d.hand("Heraldic Beast Aberconway", 0);                 // VENT Niveau 4
        d.activate(0, e);
        d.settle();
        var y = extra(d, "Number 56: Gold Rat", 0);
        var w = List.of(d.monster("Kuriboh", 0), d.monster("Kuriboh", 0), d.monster("Kuriboh", 0));
        assertFalse(tryProcedure(d, 0, y, w.get(0), w.get(1), w.get(2)), "Niveau 1 différent de 4");
        var a = d.monster("Heraldic Beast Leo", 0);
        w.forEach(k -> d.e.state().moveCard(k, ZoneType.GRAVEYARD, 0, -1));
        var b = d.monster("Heraldic Beast Basilisk", 0);
        var x = extra(d, "Number 8: Heraldic King Genom-Heritage", 0);
        procedure(d, 0, x, a, b);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
    }

    @Test
    void elfuriaLimitEndsAfterTheOpponentsTurn() {
        var d = turn(3);
        emptyHand(d, 0);
        var e = d.monster("Mystical Fairy Elfuria", 0);
        d.hand("Heraldic Beast Aberconway", 0);
        d.activate(0, e);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        var y = extra(d, "Number 56: Gold Rat", 0);
        var w = List.of(d.monster("Kuriboh", 0), d.monster("Kuriboh", 0), d.monster("Kuriboh", 0));
        assertTrue(tryProcedure(d, 0, y, w.get(0), w.get(1), w.get(2)));
    }

    @Test
    void bagwormStealsAMachineUntilMyNextEndPhaseAndWeakensItsDestroyer() {
        var d = turn(2);
        var worm = d.monster("Electromagnetic Bagworm", 0, DOWN);
        var machine = d.monster("Mechanicalchaser", 1);
        var foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, foe, worm);
        d.settle();
        assertEquals(0, now(d, machine).controller());
        assertEquals(2500, d.atk(foe));
        assertEquals(2000, d.e.effectiveDef(now(d, foe)));
        d.endTurn();
        assertEquals(0, now(d, machine).controller(), "encore à moi pendant mon tour");
        d.endTurn();
        assertEquals(1, now(d, machine).controller());
    }

    @Test
    void trionReturnsAtTheEndPhaseOnlyAfterATributeSummon() {
        var d = turn(3);
        emptyHand(d, 0);
        var trion = d.monster("Triple Star Trion", 0);
        var big = d.hand("Summoned Skull", 0);
        normal(d, 0, big, trion);
        d.settle();
        d.toTrigger(trion);
        fire(d, trion);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, trion));
    }

    @Test
    void trionDoesNotReturnWhenSentAnotherWay() {
        var d = turn(3);
        var trion = d.monster("Triple Star Trion", 0);
        var hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trion));
    }

    @Test
    void amaryleaseRemovesOneTributeOnce() {
        var d = turn(3);
        emptyHand(d, 0);
        var am = d.grave("Amarylease", 0);
        var mid = d.hand("Summoned Skull", 0);
        var mid2 = d.hand("Summoned Skull", 0);
        assertFalse(tryNormal(d, 0, mid));
        d.activate(0, am);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, am));
        assertTrue(d.e.viewFor(0).markersOf(mid.uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.ONE_FEWER_TRIBUTE)));
        normal(d, 0, mid);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mid));
        d.settle();
        d.endTurn();
        d.endTurn();
        assertFalse(tryNormal(d, 0, mid2));
    }

    @Test
    void diceNiedReturnsSpecialSummonsWithTheRolledLevel() {
        var d = turn(2);
        var dice = field(d, "Dice-nied", 0);
        var reborn = d.hand("Monster Reborn", 1);
        var g = d.grave("Beaver Warrior", 1);
        d.activate(1, reborn, g);
        d.settle();
        // le dé est lancé : le monstre (Niveau 4) revient en main seulement sur un 4
        assertEquals(1, d.events(com.ygocraft.engine.event.DuelEvent.DiceRolled.class).size());
        int die = d.events(com.ygocraft.engine.event.DuelEvent.DiceRolled.class).getFirst().value();
        assertEquals(die == 4 ? ZoneType.HAND : ZoneType.MONSTER_ZONE, zone(d, g));
    }

    @Test
    void diceNiedIgnoresMySummons() {
        var d = turn(3);
        field(d, "Dice-nied", 0);
        var reborn = d.hand("Monster Reborn", 0);
        var g = d.grave("Beaver Warrior", 0);
        d.activate(0, reborn, g);
        d.settle();
        assertTrue(d.events(com.ygocraft.engine.event.DuelEvent.DiceRolled.class).isEmpty());
    }

    @Test
    void shoreKnightSendsAWaterMonsterWhenItsPositionChanges() {
        var d = turn(3);
        var k = d.monster("Shore Knight", 0);
        var w = d.deck("Shore Knight", 0);
        d.ok(0, new Action.ChangePosition(k.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, w));
    }

    @Test
    void ayeIronGainsAtkOnceButCannotAttack() {
        var d = turn(3);
        var a = d.monster("Aye-Iron", 0);
        d.activate(0, a);
        d.settle();
        assertEquals(2000, d.atk(a));
        assertFalse(d.canUse(0, a));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void magicDeflectorNegatesEquipAndQuickPlayButNotNormalSpells() {
        var d = turn(3);
        var m = d.monster("Mystical Elf", 0);
        var axe = d.equip("Axe of Despair", 0, m);
        assertEquals(1800, d.atk(m));
        var trap = d.setCard("Magic Deflector", 1);
        var target = d.setCard("Heraldry Change", 1);
        d.ok(0, new Action.NextPhase());
        d.untilOffered(1, trap);
        d.activate(1, trap);
        d.settle();
        assertEquals(800, d.atk(m));
        var mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, target);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, target), "Jeu-Rapide annulé");
        d.ok(0, new Action.NextPhase());
        d.settle();
        var hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, m), "Magie Normale non annulée");
        assertNotNull(axe);
    }

    @Test
    void mysticalSandIsFusionSummonedFromItsMaterials() {
        var d = turn(3);
        var a = d.monster("Giant Soldier of Stone", 0);
        var b = d.monster("Ancient Elf", 0);
        var sand = extra(d, "Mystical Sand", 0);
        var poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sand));
        assertNotNull(a);
        assertNotNull(b);
    }
}
