package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** ORCS lot F : les cartes DT06 (Laval, Vylon, Gishki, Gusto, Steelswarm, Gem-Knight). */
class OrcsFTest {
    // ------------------------------------------------------------------ aides

    static RealDuel main(int turn) {
        RealDuel d = turn(turn);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Joue une Magie de la main et résout tout (déclencheurs optionnels non réglés). */
    static void cast(RealDuel d, int p, String name, CardInstance... targets) {
        d.activate(p, d.hand(name, p), targets);
        d.passAll();
    }

    static void synchroSummon(RealDuel d, CardInstance s, CardInstance... mats) { d.synchro(0, s, mats); }

    private static ZoneType z(RealDuel d, CardInstance c) { return zone(d, c); }

    private static void equipTo(RealDuel d, CardInstance gone, CardInstance holder) {
        cast(d, 0, "Dark Hole");
        fire(d, gone, holder);
        d.passAll();
    }

    /** Vylon équipé depuis le Cimetière (déclencheur), le porteur survit : détruit par Sacrifice au lieu de Dark Hole. */
    private static CardInstance vylonOn(RealDuel d, String name, CardInstance holder) {
        CardInstance v = d.monster(name, 0);
        CardInstance fee = d.hand("Beaver Warrior", 0);
        d.activate(0, d.setCard("Raigeki Break", 0), v);
        d.passThenPick(fee);
        fire(d, v, holder);
        d.passAll();
        assertEquals(holder.uid, now(d, v).equippedToUid(), name);
        return v;
    }

    // ------------------------------------------------------------------ Laval

    @Test
    void handmaidenSendsAnotherLavalOnlyWithOneAlreadyInTheGraveyard() {
        RealDuel d = main(1);
        CardInstance maid = d.monster("Laval Volcano Handmaiden", 0);
        CardInstance miller = d.deck("Laval Miller", 0);
        d.grave("Laval Warrior", 0);
        cast(d, 0, "Dark Hole");
        fire(d, maid);
        d.passAll();
        choose(d, miller);
        assertEquals(ZoneType.GRAVEYARD, z(d, miller));
    }

    @Test
    void handmaidenNeedsAnotherNameThanHerOwn() {
        RealDuel d = main(1);
        CardInstance maid = d.monster("Laval Volcano Handmaiden", 0);
        d.deck("Laval Miller", 0);
        d.grave("Laval Volcano Handmaiden", 0);
        cast(d, 0, "Dark Hole");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, maid));
        assertEquals(1, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Laval Miller")).size());
    }

    private static void choose(RealDuel d, CardInstance... picks) { d.choose(picks); d.settle(); }

    @Test
    void cannonRecallsABanishedLavalWhenNormalSummoned() {
        RealDuel d = main(1);
        CardInstance lost = d.banished("Laval Warrior", 0);
        d.banished("Gene-Warped Warwolf", 0);
        CardInstance cannon = d.hand("Laval Cannon", 0);
        normal(d, 0, cannon);
        fire(d, cannon, lost);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, lost));
    }

    @Test
    void cannonTriggersOnFlipSummonToo() {
        RealDuel d = main(1);
        CardInstance lost = d.banished("Laval Warrior", 0);
        CardInstance cannon = d.monster("Laval Cannon", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(0, new Action.FlipSummon(cannon.uid));
        fire(d, cannon, lost);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, lost));
    }

    @Test
    void stennonDiscardsOnSynchroAndNegatesACardThatTargetsIt() {
        RealDuel d = main(3);
        CardInstance s = extra(d, "Laval Stennon", 0);
        CardInstance toll = d.hand("Beaver Warrior", 0);
        synchroSummon(d, s, d.monster("Laval Volcano Handmaiden", 0), d.monster("Laval Lancelord", 0));
        d.choose(toll);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, toll));
        CardInstance laval = d.grave("Laval Miller", 0);
        CardInstance axe = d.hand("Axe of Despair", 0);
        d.activate(0, axe, s);
        d.windowFor(0);
        d.activate(0, s, "ward");
        d.passThenPick(laval);
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, laval));
        assertEquals(ZoneType.GRAVEYARD, z(d, axe));
        assertNull(now(d, axe).equippedToUid());
        assertEquals(2700, d.atk(s));
    }

    // ------------------------------------------------------------------ Vylon

    @Test
    void sphereEquipsThenSwapsItselfForAnEquipSpellOfTheGraveyard() {
        RealDuel d = main(1);
        CardInstance holder = d.monster("Gene-Warped Warwolf", 0);
        CardInstance sphere = vylonOn(d, "Vylon Sphere", holder);
        CardInstance axe = d.grave("Axe of Despair", 0);
        assertEquals(7500, d.lp(0));
        d.activate(0, now(d, sphere), "rearm");
        d.passThenPick(axe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, sphere));
        assertEquals(holder.uid, now(d, axe).equippedToUid());
        assertEquals(3000, d.atk(holder));
    }

    @Test
    void sphereCannotBePaidWithoutAFaceUpMonster() {
        RealDuel d = main(1);
        CardInstance sphere = d.monster("Vylon Sphere", 0);
        cast(d, 0, "Dark Hole");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, sphere));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void tetraMayDieInPlaceOfTheEquippedMonster() {
        RealDuel d = main(1);
        CardInstance holder = d.monster("Gene-Warped Warwolf", 0);
        CardInstance tetra = vylonOn(d, "Vylon Tetra", holder);
        cast(d, 0, "Dark Hole");
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.SelectCards q; i++) d.ok(q.player(), new Action.Select(q.candidates().subList(0, 1)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, holder));
        assertEquals(ZoneType.GRAVEYARD, z(d, tetra));
    }

    @Test
    void stellaDestroysTheMonsterTheEquippedOneBattled() {
        RealDuel d = main(3);
        CardInstance holder = d.monster("Beaver Warrior", 0);
        vylonOn(d, "Vylon Stella", holder);
        CardInstance wall = d.monster("Gem-Knight Sapphire", 1, DEF);
        attack(d, holder, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, wall));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, holder));
    }

    @Test
    void prismGives1000OnlyDuringTheDamageStep() {
        RealDuel d = main(3);
        CardInstance holder = d.monster("Beaver Warrior", 0);
        vylonOn(d, "Vylon Prism", holder);
        assertEquals(1200, d.atk(holder));
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        attack(d, holder, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
        assertEquals(1200, d.atk(holder));
        assertEquals(8000 - 200, d.lp(1));
    }

    @Test
    void heptSummonsAnEquippedVylonAndBanishesItWhenItLeaves() {
        RealDuel d = main(1);
        CardInstance holder = d.monster("Beaver Warrior", 0);
        CardInstance sphere = vylonOn(d, "Vylon Sphere", holder);
        CardInstance hept = d.monster("Vylon Hept", 0);
        d.activate(0, hept, now(d, sphere));
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, sphere));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, sphere).position());
        assertFalse(d.canUse(0, hept));
        cast(d, 0, "Dark Hole");
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, sphere));
    }

    @Test
    void alphaTakesItsEquipAndSurvivesDarkHole() {
        RealDuel d = main(1);
        CardInstance s = extra(d, "Vylon Alpha", 0);
        CardInstance material = d.grave("Vylon Material", 0);
        synchroSummon(d, s, d.monster("Vylon Prism", 0), d.monster("Laval Burner", 0));
        fire(d, s, material);
        d.passAll();
        d.settle();
        assertEquals(s.uid, now(d, material).equippedToUid());
        cast(d, 0, "Dark Hole");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, s));
    }

    @Test
    void omegaPurgesNormalSummonedMonstersAndNegatesMonsterEffects() {
        RealDuel d = main(1);
        CardInstance normal = d.monster("Gene-Warped Warwolf", 1);
        CardInstance special = d.grave("Beaver Warrior", 0);
        cast(d, 0, "Monster Reborn", special);
        d.settle();
        CardInstance s = extra(d, "Vylon Omega", 0);
        synchroSummon(d, s, d.monster("Vylon Cube", 0), d.monster("Vylon Stella", 0), d.monster("Vylon Ohm", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, normal));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, s));
        CardInstance cube = d.grave("Vylon Tetra", 0);
        d.activate(0, s, "assemble", cube);
        d.passAll();
        assertEquals(s.uid, now(d, cube).equippedToUid());
        CardInstance snipe = d.monster("Exiled Force", 1);
        d.endTurn();
        d.activate(1, snipe, s);
        d.windowFor(0);
        d.activate(0, s, "negate");
        d.passThenPick(cube);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, s));
        assertEquals(ZoneType.GRAVEYARD, z(d, cube));
    }

    @Test
    void omegaNeedsTwoTunersAndAVylonNonTuner() {
        RealDuel d = main(1);
        CardInstance s = extra(d, "Vylon Omega", 0);
        CardInstance a = d.monster("Vylon Cube", 0), b = d.monster("Vylon Sphere", 0), other = d.monster("Gene-Warped Warwolf", 0);
        CardInstance ohm = d.monster("Vylon Ohm", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(s, a, b, other)).accepted());
        assertFalse(d.submit(0, SynchroTest.summonOf(s, a, ohm)).accepted());
    }

    @Test
    void componentSearchesAVylonSpellWhenSentFromTheField() {
        RealDuel d = main(1);
        CardInstance comp = d.equip("Vylon Component", 0, d.monster("Vylon Ohm", 0));
        CardInstance search = d.deck("Vylon Material", 0);
        cast(d, 0, "Mystical Space Typhoon", comp);
        fire(d, comp);
        d.passAll();
        choose(d, search);
        assertEquals(ZoneType.HAND, z(d, search));
    }

    @Test
    void componentEquipsOnlyVylonAndPierces() {
        RealDuel d = main(3);
        CardInstance warwolf = d.monster("Gene-Warped Warwolf", 0);
        CardInstance comp = d.hand("Vylon Component", 0);
        assertFalse(d.canUse(0, comp));
        CardInstance vylon = d.monster("Vylon Hept", 0);
        d.activate(0, comp, vylon);
        d.passAll();
        CardInstance wall = d.monster("Gene-Warped Warwolf", 1, DEF);
        attack(d, vylon, wall);
        d.settle();
        assertEquals(8000 - (1800 - 100), d.lp(1));
    }

    @Test
    void elementRebuildsTunersThatOnlyServeVylonSynchros() {
        RealDuel d = main(1);
        CardInstance element = d.hand("Vylon Element", 0);
        d.activate(0, element);
        d.passAll();
        CardInstance holder = d.monster("Vylon Ohm", 0);
        CardInstance comp = d.monster("Vylon Hept", 0);
        CardInstance equip = d.equip("Vylon Material", 0, comp);
        CardInstance tuner = d.deck("Vylon Cube", 0);
        cast(d, 0, "Mystical Space Typhoon", equip);
        fire(d, element);
        d.passAll();
        choose(d, tuner);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, tuner));
        CardInstance rose = extra(d, "Black Rose Dragon", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(rose, now(d, tuner), holder)).accepted());
        CardInstance delta = extra(d, "Vylon Sigma", 0);
        synchroSummon(d, delta, now(d, tuner), holder);
    }

    // ------------------------------------------------------------------ Gishki

    @Test
    void relieverReturnsAnotherMonsterOnlyWithAGishkiOnTheField() {
        RealDuel d = main(1);
        CardInstance other = d.monster("Beaver Warrior", 0);
        CardInstance r = d.hand("Gishki Reliever", 0);
        normal(d, 0, r);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, other));

        d = main(1);
        other = d.monster("Beaver Warrior", 0);
        d.monster("Gishki Marker", 0);
        r = d.hand("Gishki Reliever", 0);
        normal(d, 0, r);
        fire(d, r, other);
        d.passAll();
        assertEquals(ZoneType.HAND, z(d, other));
    }

    @Test
    void noelliaSendsRitualSpellsAndGishkiAndSinksTheRest() {
        RealDuel d = main(1);
        d.e.state().player(0).deck().forEach(c -> assertNotNull(c));
        CardInstance n = d.hand("Gishki Noellia", 0);
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        CardInstance ritual = d.deck("Gishki Aquamirror", 0), gishki = d.deck("Gishki Marker", 0),
                a = d.deck("Beaver Warrior", 0), b = d.deck("Gene-Warped Warwolf", 0), c = d.deck("Laval Miller", 0),
                under = d.deck("Axe of Despair", 0);
        normal(d, 0, n);
        fire(d, n);
        d.passAll();
        d.ok(0, new Action.Select(List.of(c.uid, b.uid, a.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, ritual));
        assertEquals(ZoneType.GRAVEYARD, z(d, gishki));
        var deck = d.e.state().player(0).deck().stream().map(x -> x.data.name()).toList();
        assertEquals(List.of("Axe of Despair", "Laval Miller", "Gene-Warped Warwolf", "Beaver Warrior"), deck);
        assertEquals(under.uid, d.e.state().player(0).deck().getFirst().uid);
    }

    @Test
    void tetrogreSendsOneCardOfTheDeclaredTypeFromBothDecksUnlessTheOpponentDiscards() {
        RealDuel d = main(1);
        CardInstance ogre = d.summonedMonster("Evigishki Tetrogre", 0);
        CardInstance mine = d.deck("Dark Hole", 0), theirs = d.deck("Raigeki", 1);
        d.activate(0, ogre);
        option(d, 1);
        d.passAll();
        d.ok(0, new Action.Select(List.of(mine.uid)));
        d.ok(1, new Action.Select(List.of(theirs.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, mine));
        assertEquals(ZoneType.GRAVEYARD, z(d, theirs));

        d = main(1);
        ogre = d.summonedMonster("Evigishki Tetrogre", 0);
        mine = d.deck("Dark Hole", 0);
        CardInstance fee = d.hand("Beaver Warrior", 1);
        d.activate(0, ogre);
        option(d, 1);
        d.passAll();
        d.ok(1, new Action.Select(List.of(1)));
        d.ok(1, new Action.Select(List.of(fee.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, fee));
        assertEquals(ZoneType.DECK, z(d, mine));
    }

    @Test
    void forbiddenArtsTributesMonstersOfBothFieldsAndHalvesTheAtk() {
        RealDuel d = main(3);
        CardInstance ogre = d.hand("Evigishki Tetrogre", 0);
        CardInstance mine = d.monster("Gishki Reliever", 0), theirs = d.monster("Gene-Warped Warwolf", 1);
        CardInstance arts = d.hand("Forbidden Arts of the Gishki", 0);
        d.activate(0, arts);
        d.passAll();
        d.choose(ogre);
        d.choose(mine, theirs);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, ogre));
        assertEquals(ZoneType.GRAVEYARD, z(d, mine));
        assertEquals(ZoneType.GRAVEYARD, z(d, theirs));
        assertEquals(1300, d.atk(ogre));
        d.ok(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void forbiddenArtsNeedsAnExactLevelTotal() {
        RealDuel d = main(1);
        d.hand("Evigishki Tetrogre", 0);
        d.monster("Gene-Warped Warwolf", 0);
        d.monster("Gene-Warped Warwolf", 1);
        CardInstance arts = d.hand("Forbidden Arts of the Gishki", 0);
        assertFalse(d.canUse(0, arts));
    }

    // ------------------------------------------------------------------ Gusto

    @Test
    void squirroSummonsABigGustoWhenDestroyedByAnEffectOnly() {
        RealDuel d = main(1);
        CardInstance squirro = d.monster("Gusto Squirro", 0);
        CardInstance big = d.deck("Windaar, Sage of Gusto", 0);
        d.deck("Gusto Gulldo", 0);
        cast(d, 0, "Dark Hole");
        fire(d, squirro);
        d.passAll();
        choose(d, big);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, big));

        d = main(3);
        squirro = d.monster("Gusto Squirro", 0, ATK);
        d.deck("Windaar, Sage of Gusto", 0);
        attack(d, squirro, d.monster("Beaver Warrior", 1));
        d.settle();
        assertNull(d.onField(0, "Windaar, Sage of Gusto"));
    }

    @Test
    void reezeSwapsControlForACardOnTheBottomOfTheDeck() {
        RealDuel d = main(1);
        CardInstance reeze = d.monster("Reeze, Whirlwind of Gusto", 0);
        CardInstance gusto = d.monster("Gusto Gulldo", 0);
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        CardInstance fee = d.hand("Beaver Warrior", 0);
        d.activate(0, reeze, foe, gusto);
        d.passThenPick(fee);
        assertEquals(1, now(d, gusto).controller());
        assertEquals(0, now(d, foe).controller());
        assertEquals("Beaver Warrior", d.e.state().player(0).deck().getFirst().data.name());
        assertFalse(d.canUse(0, reeze));
    }

    @Test
    void sphreezReflectsGustoBattleDamageAndCannotDieInBattle() {
        RealDuel d = main(3);
        CardInstance s = extra(d, "Daigusto Sphreez", 0);
        CardInstance back = d.grave("Musto, Oracle of Gusto", 0);
        synchroSummon(d, s, d.monster("Gusto Squirro", 0), d.monster("Caam, Serenity of Gusto", 0));
        fire(d, s, back);
        d.passAll();
        assertEquals(ZoneType.HAND, z(d, back));
        CardInstance big = d.monster("Gem-Knight Crystal", 1);
        d.ok(0, new Action.NextPhase());
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        d.ok(1, new Action.DeclareAttack(big.uid, s.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, s));
        assertEquals(8000, d.lp(0));
        assertEquals(8000 - 450, d.lp(1));
    }

    // ------------------------------------------------------------------ Steelswarm

    @Test
    void genomeCountsAsTwoTributesForASteelswarm() {
        RealDuel d = main(1);
        CardInstance genome = d.monster("Steelswarm Genome", 0);
        CardInstance moth = d.hand("Steelswarm Caucastag", 0);
        normal(d, 0, moth, genome);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, moth));

        d = main(1);
        genome = d.monster("Steelswarm Genome", 0);
        CardInstance other = d.hand("Gem-Knight Crystal", 0);
        assertFalse(tryNormal(d, 0, other));
    }

    @Test
    void genomeCountsTwiceAmongTheThreeTributesOfHercules() {
        RealDuel d = main(1);
        CardInstance h = d.hand("Steelswarm Hercules", 0);
        normal(d, 0, h, d.monster("Steelswarm Genome", 0), d.monster("Steelswarm Caller", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, h));
    }

    @Test
    void sentinelStopsBigSpecialSummonedMonsterEffectsInAttackPosition() {
        RealDuel d = main(1);
        CardInstance s = d.monster("Steelswarm Sentinel", 0, ATK);
        CardInstance ogre = d.grave("Evigishki Tetrogre", 0);
        ogre.markProperlySummoned();
        cast(d, 0, "Monster Reborn", ogre);
        d.settle();
        ogre = now(d, ogre);
        assertFalse(d.canUse(0, ogre));
        d.e.state().moveCard(s, ZoneType.GRAVEYARD, 0, -1);
        assertTrue(d.canUse(0, ogre));
    }

    @Test
    void stingFiresWhenDestroyed() {
        RealDuel d = main(1);
        d.monster("Steelswarm Sting", 0);
        CardInstance foe = d.summonedMonster("Evigishki Tetrogre", 1);
        cast(d, 0, "Dark Hole");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
    }

    @Test
    void longhornDestroysAMonsterOnlyIfTributeSummonedWithSteelswarm() {
        RealDuel d = main(1);
        CardInstance plain = d.monster("Steelswarm Longhorn", 0);
        assertFalse(d.canUse(0, plain));
        d = main(1);
        CardInstance a = d.monster("Steelswarm Caller", 0), b = d.monster("Steelswarm Gatekeeper", 0);
        CardInstance lh = d.hand("Steelswarm Longhorn", 0);
        normal(d, 0, lh, a, b);
        d.settle();
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        d.activate(0, lh, foe);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
        assertEquals(7000, d.lp(0));
    }

    @Test
    void herculesNeedsThreeSteelswarmTributesAndWipesTheField() {
        RealDuel d = main(1);
        CardInstance h = d.hand("Steelswarm Hercules", 0);
        CardInstance a = d.monster("Steelswarm Caller", 0), b = d.monster("Steelswarm Gatekeeper", 0),
                c = d.monster("Gene-Warped Warwolf", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(h.uid, List.of(a.uid, b.uid, c.uid))).accepted());
        assertFalse(d.submit(0, new Action.NormalSummon(h.uid, List.of(a.uid, b.uid))).accepted());
        assertFalse(d.submit(0, new Action.SetMonster(h.uid, List.of(a.uid, b.uid, c.uid), Action.ANY_ZONE)).accepted());
        CardInstance third = d.monster("Steelswarm Mantis", 0);
        normal(d, 0, h, a, b, third);
        d.settle();
        CardInstance foe = d.monster("Beaver Warrior", 1);
        CardInstance trap = d.setCard("Mirror Force", 1);
        d.activate(0, h);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, h));
        for (CardInstance gone : new CardInstance[]{foe, trap, c}) assertEquals(ZoneType.GRAVEYARD, z(d, gone));
        assertEquals(4000, d.lp(0));
    }

    @Test
    void ripplesRevivesALowSteelswarmForLp() {
        RealDuel d = main(1);
        CardInstance small = d.grave("Steelswarm Caller", 0), big = d.grave("Steelswarm Mantis", 0);
        CardInstance trap = d.setCard("Infestation Ripples", 0);
        var offer = d.offer(0, trap).orElseThrow();
        assertFalse(offer.targetCandidates().contains(big.uid));
        d.activate(0, trap, small);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, small));
        assertEquals(7500, d.lp(0));
    }

    @Test
    void toolSendsASteelswarmFromTheDeckFor800Atk() {
        RealDuel d = main(1);
        CardInstance mine = d.monster("Steelswarm Caller", 0);
        CardInstance inDeck = d.deck("Steelswarm Cell", 0);
        CardInstance tool = d.setCard("Infestation Tool", 0);
        d.activate(0, tool, mine);
        d.passThenPick(inDeck);
        assertEquals(ZoneType.GRAVEYARD, z(d, inDeck));
        assertEquals(2500, d.atk(mine));
        d.endTurn();
        assertEquals(1700, d.atk(mine));
    }

    // ------------------------------------------------------------------ Gem-Knight

    @Test
    void citrineLocksTheOpponentWhileItAttacks() {
        RealDuel d = main(3);
        CardInstance citrine = d.summonedMonster("Gem-Knight Citrine", 0);
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        CardInstance force = d.setCard("Mirror Force", 1);
        attack(d, citrine, foe);
        d.assertNeverOffered(1, force);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, force));
    }

    @Test
    void citrineAndPrismauraFuseFromArchetypeAndType() {
        RealDuel d = main(1);
        CardInstance citrine = extra(d, "Gem-Knight Citrine", 0);
        CardInstance g = d.monster("Gem-Knight Emerald", 0), pyro = d.hand("Laval Miller", 0);
        CardInstance trap = d.setCard("Pyroxene Fusion", 0);
        d.activate(0, trap);
        d.passAll();
        d.choose(citrine);
        d.choose(g, pyro);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, citrine));
        assertEquals(ZoneType.GRAVEYARD, z(d, g));
        assertEquals(ZoneType.GRAVEYARD, z(d, pyro));
    }

    @Test
    void prismauraSendsAGemKnightToDestroyAFaceUpCard() {
        RealDuel d = main(1);
        CardInstance p = d.summonedMonster("Gem-Knight Prismaura", 0);
        CardInstance fee = d.hand("Gem-Knight Garnet", 0);
        CardInstance foe = d.monster("Gene-Warped Warwolf", 1);
        d.activate(0, p, foe);
        d.passThenPick(fee);
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
        assertEquals(ZoneType.GRAVEYARD, z(d, fee));
        assertFalse(d.canUse(0, p));
    }
}
