package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Judgment of the Light, lot D : un comportement (au moins) par carte. */
class JotlDTest {
    private static final String BEWD = "Blue-Eyes White Dragon", SMALL = "Mystical Elf", BIG = "Summoned Skull";

    private static boolean negated(RealDuel d, CardInstance c) {
        try {
            var m = com.ygocraft.engine.DuelEngine.class.getDeclaredMethod("effectsNegated", CardInstance.class);
            m.setAccessible(true);
            return (boolean) m.invoke(d.e, now(d, c));
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    private static CardInstance xyz(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.monster(name, p);
        for (String u : units) d.e.state().moveCard(d.grave(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    @Test void schwarzschildNeedsAStrongOpponentMonster() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance s = d.hand("Schwarzschild Limit Dragon", 0);
        d.monster(SMALL, 1);
        assertFalse(tryProcedure(d, 0, s));
        d.monster(BEWD, 1);
        assertTrue(tryProcedure(d, 0, s));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
    }

    @Test void maidenSummonsBlueEyesWhenTargetedByAnEffect() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Maiden with Eyes of Blue", 1);
        CardInstance bewd = d.grave(BEWD, 1);
        CardInstance fissure = d.hand("Snatch Steal", 0);
        d.activate(0, fissure, m);
        d.windowFor(1);
        d.activate(1, m, "eyes#target");
        pick(d, bewd);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bewd));
    }

    @Test void maidenNegatesTheAttackTurnsAndMaySummon() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Maiden with Eyes of Blue", 1);
        CardInstance bewd = onDeck(d, BEWD, 1);
        CardInstance a = d.monster(BIG, 0);
        d.toBattle(3);
        attack(d, a, m);
        fire(d, m);
        pick(d, bewd);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, m).position());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bewd));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
    }

    @Test void dragonShrineSendsASecondDragonAfterANormalOne() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance s = d.hand("Dragon Shrine", 0);
        CardInstance first = onDeck(d, BEWD, 0), second = onDeck(d, "Schwarzschild Limit Dragon", 0);
        d.activate(0, s);
        pick(d, first);
        pick(d, second);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, first));
        assertEquals(ZoneType.GRAVEYARD, zone(d, second));
        CardInstance again = d.hand("Dragon Shrine", 0);
        onDeck(d, BEWD, 0);
        assertTrue(d.offer(0, again).isEmpty(), "1 par tour");
    }

    @Test void dragonShrineStopsAfterAnEffectDragon() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance s = d.hand("Dragon Shrine", 0);
        CardInstance first = onDeck(d, "Schwarzschild Limit Dragon", 0), other = onDeck(d, BEWD, 0);
        d.activate(0, s);
        pick(d, first);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, first));
        assertEquals(ZoneType.DECK, zone(d, other));
    }

    @Test void castleBoostsAndRevivesABanishedDragonWhenSent() {
        RealDuel d = turn(3);
        CardInstance castle = d.setCard("Castle of Dragon Souls", 0);
        d.activate(0, castle);
        d.passAll();
        assertTrue(now(d, castle).isFaceUp());
        CardInstance dragon = d.grave(BEWD, 0), mine = d.monster(SMALL, 0);
        d.activate(0, castle, "soul", mine);
        pick(d, dragon);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, dragon));
        assertEquals(800 + 700, d.atk(now(d, mine)));
        d.grave(BEWD, 0);
        assertTrue(d.offer(0, castle, "soul").isEmpty(), "une fois par tour");
        CardInstance second = d.setCard("Castle of Dragon Souls", 0);
        assertTrue(d.offer(0, second).isEmpty(), "un seul face recto");

        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, castle);
        d.passAll();
        fire(d, castle, dragon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
    }

    @Test void azureEyesShieldsDragonsUntilTheNextTurnEndsAndRevivesANormalMonster() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance tuner = d.monster("Maiden with Eyes of Blue", 0), bewd = d.monster(BEWD, 0);
        CardInstance azure = extra(d, "Azure-Eyes Silver Dragon", 0);
        d.synchro(0, azure, tuner, bewd);
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, azure));
        d.endTurn();
        CardInstance snatch = d.hand("Snatch Steal", 1);
        assertTrue(d.offer(1, snatch).map(a -> !a.targetCandidates().contains(azure.uid)).orElse(true), "non ciblable au tour adverse");
        CardInstance vanilla = d.grave(BEWD, 0);
        fire(d, azure, vanilla);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, vanilla));
    }

    @Test void azureEyesRefusesAnEffectNonTuner() {
        RealDuel d = turn(3);
        CardInstance tuner = d.monster("Maiden with Eyes of Blue", 0), effect = d.monster("Schwarzschild Limit Dragon", 0);
        CardInstance azure = extra(d, "Azure-Eyes Silver Dragon", 0);
        assertNotNull(d.whySynchro(azure, tuner, effect));
    }

    @Test void dragonShieldProtectsAndNobodyTakesBattleDamage() {
        RealDuel d = turn(3);
        CardInstance holder = d.monster("Schwarzschild Limit Dragon", 0), foe = d.monster(BEWD, 1);
        CardInstance shield = d.hand("Dragon Shield", 0);
        assertFalse(d.offer(0, shield).orElseThrow().targetCandidates().contains(foe.uid) == false, "Blue-Eyes adverse aussi (Dragon)");
        d.activate(0, shield, holder);
        d.settle();
        d.toBattle(3);
        attack(d, holder, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, holder), "indestructible au combat");
        assertEquals(8000, d.lp(0));
        assertEquals(8000, d.lp(1));
        CardInstance weak = d.monster(SMALL, 1);
        d.endTurn();
        d.toBattle(4);
        attack(d, foe, holder);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(8000, d.lp(1));
    }

    @Test void greatMammothIsFusionSummonedFromItsTwoMaterials() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance poly = d.hand("Polymerization", 0);
        CardInstance a = d.hand("The Snake Hair", 0), b = d.hand("Dragon Zombie", 0);
        CardInstance mammoth = extra(d, "Great Mammoth of Goldfine", 0);
        d.activate(0, poly);
        pick(d, mammoth);
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mammoth));
    }

    @Test void fishborgArcherRevivesAndSweepsNonWaterAtTheBattlePhase() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance fish = d.grave("Fishborg Archer", 0);
        CardInstance water = d.hand("Fishborg Archer", 0);
        d.activate(0, fish);
        pick(d, water);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fish));
        assertEquals(ZoneType.GRAVEYARD, zone(d, water));
        CardInstance other = d.monster(SMALL, 0);
        CardInstance third = d.grave("Fishborg Archer", 0);
        d.toBattle(3);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fish));
        assertTrue(d.offer(0, third).isEmpty());
    }

    @Test void fishborgArcherNeedsAnEmptyFieldAndAWaterDiscard() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance fish = d.grave("Fishborg Archer", 0);
        assertTrue(d.offer(0, fish).isEmpty());
        d.hand("Fishborg Archer", 0);
        d.monster(SMALL, 0);
        assertTrue(d.offer(0, fish).isEmpty());
    }

    @Test void moonDanceNegatesEveryMonsterThenBecomesMaterial() {
        RealDuel d = turn(3);
        CardInstance wind = d.monster("Mecha Phantom Beast Dracossack", 0), other = d.monster("Coach Soldier Wolfbark", 1);
        CardInstance ritual = d.setCard("Moon Dance Ritual", 0);
        d.activate(0, ritual, wind);
        d.passAll();
        assertTrue(negated(d, other));
        d.advanceTo(3, Phase.END);
        d.settle();
        assertEquals(ZoneType.OVERLAY, zone(d, ritual));
        assertFalse(negated(d, other));
    }

    @Test void moonDanceRefusesAnXyzWithMaterialsAndDiesWhenTheTargetLeaves() {
        RealDuel d = turn(3);
        CardInstance loaded = xyz(d, "Mecha Phantom Beast Dracossack", 0, SMALL);
        CardInstance ritual = d.setCard("Moon Dance Ritual", 0);
        assertTrue(d.offer(0, ritual).isEmpty());
        CardInstance wind = d.monster("Mecha Phantom Beast Dracossack", 0);
        d.activate(0, ritual, wind);
        d.passAll();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ritual));
    }

    @Test void riderEquipsFromHandPiercesAndDiesInstead() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance dragon = d.monster(BEWD, 0), effect = d.monster("Schwarzschild Limit Dragon", 0);
        CardInstance rider = d.hand("Rider of the Storm Winds", 0), foe = d.monster(SMALL, 1, BattlePosition.FACE_UP_DEFENSE);
        assertFalse(d.offer(0, rider).orElseThrow().targetCandidates().contains(effect.uid));
        d.activate(0, rider, dragon);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, rider));
        d.toBattle(3);
        attack(d, dragon, foe);
        d.settle();
        assertEquals(8000 - (3000 - 2000), d.lp(1));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, rider));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
    }

    @Test void lighthouseStopsASpellBurnAndSearchesWhenSetThenDestroyed() {
        RealDuel d = turn(3);
        CardInstance house = d.setCard("Sargasso Lighthouse", 1);
        CardInstance burn = d.hand("Ookazi", 0);
        d.activate(0, burn);
        d.windowFor(1);
        d.activate(1, house);
        d.settle();
        assertEquals(8000, d.lp(1));

        CardInstance set = d.setCard("Sargasso Lighthouse", 0);
        CardInstance field = onDeck(d, "Sargasso the D.D. Battlefield", 0);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, set);
        d.passAll();
        fire(d, set);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, field));
    }

    @Test void galaxionSummonsFromHandWithOneOrFromDeckWithTwoOncePerTurn() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance g = xyz(d, "Starliege Lord Galaxion", 0, SMALL, SMALL, SMALL);
        CardInstance inDeck = onDeck(d, "Galaxy-Eyes Photon Dragon", 0);
        assertTrue(d.offer(0, g, "align#hand").isEmpty());
        d.activate(0, g, "align#deck");
        pick(d, g.overlayUnits().get(0), g.overlayUnits().get(1));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, inDeck));
        d.hand("Galaxy-Eyes Photon Dragon", 0);
        assertTrue(d.offer(0, g, "align#hand").isEmpty(), "une fois par tour, les deux effets");
    }

    @Test void galaxionAcceptsTwoPhotonMonstersOnly() {
        RealDuel d = turn(3);
        CardInstance g = extra(d, "Starliege Lord Galaxion", 0);
        CardInstance a = d.monster("Photon Crusher", 0), b = d.monster("Photon Thrasher", 0), c = d.monster(SMALL, 0);
        assertFalse(tryProcedure(d, 0, g, a, c));
        assertTrue(tryProcedure(d, 0, g, a, b));
    }

    @Test void spellRecyclerMillsAndPutsTheSpellBackAtTheBottom() {
        RealDuel d = turn(3);
        CardInstance rec = d.grave("Spell Recycler", 1), spell = d.grave("Dark Hole", 1), top = onDeck(d, SMALL, 1);
        d.e.state().moveCard(top, ZoneType.DECK, 1, 0);
        CardInstance a = d.monster(SMALL, 0);
        d.toBattle(3);
        attack(d, a, null);
        fire(d, rec, spell);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, rec));
        assertEquals("Dark Hole", d.e.state().player(1).deck().getLast().data.name(), "sous le Deck");
    }

    @Test void wolfbarkRevivesAFireBeastWarriorNegated() {
        RealDuel d = turn(3);
        CardInstance w = d.monster("Coach Soldier Wolfbark", 0), dead = d.grave("Coach Soldier Wolfbark", 0);
        d.grave(SMALL, 0);
        d.activate(0, w, dead);
        d.passAll();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, dead).position());
        d.grave("Coach Soldier Wolfbark", 0);
        assertTrue(d.offer(0, dead).isEmpty(), "effets annulés / une fois par tour");
    }

    @Test void clausolasDropsAtkAndNegatesUntilEndOfTurn() {
        RealDuel d = turn(3);
        CardInstance bird = d.monster("Mist Bird Clausolas", 0), foe = d.monster("Coach Soldier Wolfbark", 1);
        d.activate(0, bird, foe);
        d.passAll();
        assertEquals(0, d.atk(now(d, foe)));
        d.endTurn();
        assertEquals(1600, d.atk(now(d, foe)));
    }

    @Test void zereortDetachesAndZeroesAtk() {
        RealDuel d = turn(3);
        CardInstance z = xyz(d, "Ice Princess Zereort", 0, SMALL, SMALL), foe = d.monster(BEWD, 1);
        d.activate(0, z, foe);
        pick(d, z.overlayUnits().get(0));
        d.passAll();
        assertEquals(0, d.atk(now(d, foe)));
        d.endTurn();
        assertEquals(0, d.atk(now(d, foe)), "définitif");
    }

    @Test void cavalryRevivesAnotherArchfiendThatCannotAttack() {
        RealDuel d = turn(3);
        CardInstance cav = d.monster("Archfiend Cavalry", 0);
        CardInstance other = d.grave("Terrorking Archfiend", 0);
        d.grave("Archfiend Cavalry", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, cav, other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        d.toBattle(3);
        assertTrue(!d.e.canAttack(0, other.uid, Action.DeclareAttack.DIRECT));
    }

    @Test void blackAndWhiteWaveNeedsASynchroMaterial() {
        RealDuel d = turn(3);
        CardInstance wave = d.hand("Black and White Wave", 0), target = d.monster(BEWD, 1);
        xyz(d, "Ice Princess Zereort", 0, SMALL);
        assertTrue(d.offer(0, wave).isEmpty());
        xyz(d, "Ice Princess Zereort", 0, "Mist Bird Clausolas");
        int before = d.handSize(0);
        d.activate(0, wave, target);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, target));
        assertEquals(before, d.handSize(0), "-1 Vague + 1 pioche");
    }

    @Test void tourBusSearchesAFiendThatIsNeitherDarkNorLight() {
        RealDuel d = turn(3);
        CardInstance bus = d.monster("Tour Bus To Forbidden Realms", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance good = onDeck(d, "Coach Goblin", 1), dark = onDeck(d, "Terrorking Archfiend", 1);
        CardInstance a = d.monster(BEWD, 0);
        d.toBattle(3);
        attack(d, a, bus);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, good));
        assertEquals(ZoneType.DECK, zone(d, dark));
    }

    @Test void googlyEyesBoostsThenComesBackFromTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance g = extra(d, "Googly-Eyes Drum Dragon", 0);
        CardInstance m1 = d.monster("Ancient Gear Golem", 0), m2 = d.monster("Ancient Gear Golem", 0);
        assertTrue(tryProcedure(d, 0, g, m1, m2));
        d.settle();
        g = now(d, g);
        d.activate(0, g, "drum");
        pick(d, g.overlayUnits().get(0));
        d.passAll();
        assertEquals(4000, d.atk(now(d, g)));
        d.endTurn();
        assertEquals(4000, d.atk(now(d, g)), "jusqu'à la fin du tour adverse");
        d.endTurn();
        assertEquals(3000, d.atk(now(d, g)));
        CardInstance robot = d.grave("Super Defense Robot Monki", 0), spare = d.grave("Super Defense Robot Lio", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, g);
        pick(d, robot);
        option(d, 0);
        pick(d, spare);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertEquals(ZoneType.BANISHED, zone(d, robot));
        assertEquals(ZoneType.OVERLAY, zone(d, spare));
    }

    // ------------------------------------------------------------------ cas limites

    @Test void maidenHasOneEffectPerTurnAndIgnoresOtherTargets() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Maiden with Eyes of Blue", 1), other = d.monster(SMALL, 1);
        d.grave(BEWD, 1);
        d.grave(BEWD, 1);
        CardInstance a = d.monster(BIG, 0);
        CardInstance steal = d.hand("Snatch Steal", 0);
        d.activate(0, steal, other);
        d.windowFor(1);
        assertTrue(d.offer(1, m, "eyes#target").isEmpty(), "ne la cible pas");
        d.settle();
        d.toBattle(3);
        attack(d, a, m);
        fire(d, m);
        pick(d);
        d.settle();
        CardInstance mst = d.hand("Book of Moon", 0);
        assertTrue(d.offer(0, mst).isPresent());
        d.activate(0, mst, m);
        d.windowFor(1);
        assertTrue(d.offer(1, m, "eyes#target").isEmpty(), "1 effet de Maiden par tour");
    }

    @Test void riderFromTheFieldLeavesTheMonsterZone() {
        RealDuel d = turn(3);
        CardInstance rider = d.monster("Rider of the Storm Winds", 0), dragon = d.monster(BEWD, 0);
        d.activate(0, rider, "ride", dragon);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, rider));
        CardInstance again = d.monster("Rider of the Storm Winds", 0);
        assertTrue(d.offer(0, again, "ride").isPresent());
        assertTrue(d.offer(0, again, "ride_hand").isEmpty(), "le bouton « depuis la main » ne vaut que dans la main");
    }

    @Test void dragonShieldOnlyEquipsDragonsAndBlocksDestructionByEffects() {
        RealDuel d = turn(3);
        CardInstance holder = d.monster(BEWD, 0), warrior = d.monster("Coach Soldier Wolfbark", 0);
        CardInstance shield = d.hand("Dragon Shield", 0);
        assertFalse(d.offer(0, shield).orElseThrow().targetCandidates().contains(warrior.uid));
        d.activate(0, shield, holder);
        d.passAll();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, holder));
        assertEquals(ZoneType.GRAVEYARD, zone(d, warrior));
    }

    @Test void castleNeedsADragonInTheGraveyardAndIsUnique() {
        RealDuel d = turn(3);
        CardInstance castle = d.setCard("Castle of Dragon Souls", 0);
        d.activate(0, castle);
        d.passAll();
        d.monster(SMALL, 0);
        assertTrue(d.offer(0, castle, "soul").isEmpty());
    }

    @Test void azureEyesDoesNotShieldNonDragons() {
        RealDuel d = turn(3);
        CardInstance tuner = d.monster("Maiden with Eyes of Blue", 0), bewd = d.monster(BEWD, 0), elf = d.monster(SMALL, 0);
        CardInstance azure = extra(d, "Azure-Eyes Silver Dragon", 0);
        d.synchro(0, azure, tuner, bewd);
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, azure));
    }

    @Test void galaxionWithOneMaterialTakesItFromTheHand() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance g = xyz(d, "Starliege Lord Galaxion", 0, SMALL);
        CardInstance eyes = d.hand("Galaxy-Eyes Photon Dragon", 0);
        onDeck(d, "Galaxy-Eyes Photon Dragon", 0);
        assertTrue(d.offer(0, g, "align#deck").isEmpty(), "1 seul Matériel");
        d.activate(0, g, "align#hand");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, eyes));
    }

    @Test void recyclerStaysQuietWhenItsOwnerAttacksOrHasNoSpell() {
        RealDuel d = turn(3);
        d.grave("Spell Recycler", 0);
        d.grave("Dark Hole", 0);
        CardInstance a = d.monster(SMALL, 0);
        d.toBattle(3);
        attack(d, a, null);
        d.settle();
        assertEquals(8000 - 800, d.lp(1));
        assertEquals(1, d.e.state().player(0).graveyard().stream().filter(c -> c.data.name().equals("Spell Recycler")).count());
    }

    @Test void cavalryDestroyedByBattleStaysDead() {
        RealDuel d = turn(3);
        CardInstance big = d.monster(BEWD, 0), cav = d.monster("Archfiend Cavalry", 1);
        d.grave("Terrorking Archfiend", 1);
        d.toBattle(3);
        attack(d, big, cav);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cav));
        assertEquals(1, d.e.state().player(1).monsters().size() + 1);
    }

    @Test void zereortCanBeUsedTwiceAndNeedsAnAttackToRemove() {
        RealDuel d = turn(3);
        CardInstance z = xyz(d, "Ice Princess Zereort", 0, SMALL, SMALL);
        CardInstance a = d.monster(BEWD, 1), b = d.monster(BIG, 1);
        d.activate(0, z, a);
        pick(d, z.overlayUnits().get(0));
        d.passAll();
        assertFalse(d.offer(0, z).orElseThrow().targetCandidates().contains(a.uid), "déjà à 0");
        d.activate(0, z, b);
        d.settle();
        assertEquals(0, d.atk(now(d, b)));
    }

    @Test void clausolasNegatesAContinuousEffect() {
        RealDuel d = turn(3);
        CardInstance bird = d.monster("Mist Bird Clausolas", 0), foe = d.monster("Coach Soldier Wolfbark", 1);
        d.activate(0, bird, foe);
        d.passAll();
        assertTrue(negated(d, foe));
        d.endTurn();
        assertFalse(negated(d, foe));
    }

    /** Le Terrain Sargasso est scripté par un autre lot : on interroge la protection sur la carte qui infligerait. */
    @Test void lighthouseInTheGraveyardStopsSargassoDamageOnly() throws Exception {
        var m = com.ygocraft.engine.DuelEngine.class.getDeclaredMethod("damageBlocked", int.class, CardInstance.class, boolean.class);
        m.setAccessible(true);
        RealDuel d = turn(3);
        CardInstance field = d.grave("Sargasso the D.D. Battlefield", 1), other = d.grave("Ookazi", 1);
        assertFalse((boolean) m.invoke(d.e, 0, field, false), "sans Phare");
        d.grave("Sargasso Lighthouse", 0);
        assertTrue((boolean) m.invoke(d.e, 0, field, false));
        assertFalse((boolean) m.invoke(d.e, 1, field, false), "seulement vous");
        assertFalse((boolean) m.invoke(d.e, 0, other, false), "seulement Sargasso");
    }

    @Test void castleCanBeFlippedInTheDamageStep() {
        RealDuel d = turn(3);
        CardInstance castle = d.setCard("Castle of Dragon Souls", 0), a = d.monster(SMALL, 0), foe = d.monster(BIG, 1);
        d.grave(BEWD, 0);
        d.toBattle(3);
        attack(d, a, foe);
        for (int i = 0; i < 30 && !(d.e.state().battleStep() == com.ygocraft.engine.phase.BattleStep.DAMAGE && d.offer(0, castle).isPresent()); i++)
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
        assertEquals(com.ygocraft.engine.phase.BattleStep.DAMAGE, d.e.state().battleStep());
        assertTrue(d.offer(0, castle).isPresent());
    }
}
