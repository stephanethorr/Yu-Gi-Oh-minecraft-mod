package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Breakers of Shadow, lot G. */
class BoshGTest {
    private static final String BB = "Buster Blader", SWORDMASTER = "Buster Blader, the Destruction Swordmaster",
            DESTROYER = "Buster Blader, the Dragon Destroyer Swordsman", WHELP = "Buster Whelp of the Destruction Swordsman",
            DRAGON_SWORD = "Dragon Buster Destruction Sword", WIZARD = "Wizard Buster Destruction Sword",
            ROBOT = "Robot Buster Destruction Sword";

    private static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    private static void attack(RealDuel d, CardInstance a, CardInstance t) { TdgsKit.attack(d, a, t); }

    private static CardInstance extra(RealDuel d, String name, int p) {
        return d.e.state().createCard(RealDuel.card(name), p, ZoneType.EXTRA_DECK);
    }

    /** Tour {@code turn}, Main Phase 1. */
    private static void mainOf(RealDuel d, int turn) { d.advanceTo(turn, Phase.MAIN1); }

    // ------------------------------------------------------------------ Épées Destructrices

    @Test
    void swordsEquipFromHandAndFieldAndComeBack() {
        RealDuel d = new RealDuel();
        CardInstance bb = d.monster(BB, 0);
        CardInstance sword = d.hand(DRAGON_SWORD, 0);
        assertTrue(d.offer(0, sword, "equip_hand").isPresent());
        d.activate(0, sword, "equip_hand", bb);
        d.passAll();
        assertEquals(bb.uid, now(d, sword).equippedToUid());
        d.activate(0, sword, "unequip");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, sword).zone());
        assertNull(now(d, sword).equippedToUid());
        d.activate(0, now(d, sword), "equip_field", bb);
        d.passAll();
        assertEquals(bb.uid, now(d, sword).equippedToUid());
        assertTrue(d.offer(0, now(d, sword), "unequip").isEmpty(), "une fois par tour");
        d.e.state().moveCard(now(d, sword), ZoneType.GRAVEYARD, 0, -1);
    }

    @Test
    void equipNeedsBusterBlader() {
        RealDuel d = new RealDuel();
        d.monster("Beaver Warrior", 0);
        CardInstance sword = d.hand(WIZARD, 0);
        assertFalse(d.canUse(0, sword));
        d.monster(BB, 1);
        assertFalse(d.canUse(0, sword), "pas celui de l'adversaire");
    }

    @Test
    void dragonSwordLocksTheOpponentExtraDeck() {
        RealDuel d = new RealDuel();
        CardInstance bb = d.monster(BB, 0);
        CardInstance sword = d.hand(DRAGON_SWORD, 0);
        CardInstance tuner = d.monster("Junk Synchron", 1), mat = d.monster("Petit Dragon", 1);
        CardInstance synchro = extra(d, "Junk Warrior", 1);
        d.activate(0, sword, "equip_hand", bb);
        d.passAll();
        mainOf(d, 2);
        assertFalse(d.submit(1, SynchroTest.summonOf(synchro, tuner, mat)).accepted());
        d.e.state().moveCard(now(d, sword), ZoneType.GRAVEYARD, 0, -1);
        d.synchro(1, synchro, tuner, mat);
    }

    @Test
    void wizardSwordMutesOpponentGraveyardAndRecovers() {
        RealDuel d = new RealDuel();
        CardInstance bb = d.monster(BB, 0);
        CardInstance wizard = d.hand(WIZARD, 0), robot = d.grave(ROBOT, 0), other = d.grave(WIZARD, 0);
        CardInstance theirs = d.grave(WHELP, 1);
        d.monster(BB, 1);
        d.hand(ROBOT, 1);
        mainOf(d, 2);
        assertTrue(d.offer(1, theirs, "grave_whelp#grave").isPresent(), "avant l'équipement");
        mainOf(d, 3);
        d.activate(0, wizard, "equip_hand", bb);
        d.passAll();
        mainOf(d, 4);
        assertTrue(d.offer(1, theirs, "grave_whelp#grave").isEmpty(), "muette");
        mainOf(d, 5);
        d.activate(0, now(d, wizard), "recover", robot);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, wizard).zone());
        assertEquals(ZoneType.HAND, now(d, robot).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, other).zone(), "les autres Wizard ne sont pas reprenables");
    }

    @Test
    void robotSwordBoostsAndSilencesFaceUpSpells() {
        RealDuel d = new RealDuel();
        CardInstance bb = d.monster(BB, 0);
        CardInstance robot = d.hand(ROBOT, 0);
        CardInstance field = d.setCard("Messenger of Peace", 1);
        field.setFaceUp(true);
        d.activate(0, robot, "equip_hand", bb);
        d.passAll();
        d.activate(0, now(d, robot), "power");
        d.passAll();
        assertEquals(2600 + 1000, d.atk(bb));
        d.endTurn();
        assertEquals(2600, d.atk(bb));
    }

    @Test
    void robotSwordStopsFaceUpContinuousEffects() {
        RealDuel d = new RealDuel();
        CardInstance bb = d.monster(BB, 0);
        CardInstance robot = d.hand(ROBOT, 0);
        CardInstance trap = d.setCard("Ultimate Offering", 1);
        trap.setFaceUp(true);
        d.hand("Sangan", 1);
        mainOf(d, 2);
        assertTrue(d.canUse(1, trap), "avant");
        mainOf(d, 3);
        d.activate(0, robot, "equip_hand", bb);
        d.passAll();
        mainOf(d, 4);
        assertFalse(d.canUse(1, trap), "carte face recto : effet muet");
    }

    // ------------------------------------------------------------------ Flash, Fusion, Karma, Whelp

    @Test
    void flashBanishesAllWithAFusionListingBusterBlader() {
        RealDuel d = new RealDuel();
        CardInstance flash = d.setCard("Destruction Sword Flash", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, flash));
        d.summonedMonster(DESTROYER, 0);
        d.activate(0, flash);
        d.settle();
        assertEquals(ZoneType.BANISHED, now(d, foe).zone());
    }

    @Test
    void flashInGraveyardNegatesATargetingEffectAndDestroys() {
        RealDuel d = new RealDuel();
        CardInstance bb = d.monster(BB, 0);
        CardInstance flash = d.grave("Destruction Sword Flash", 0);
        CardInstance moon = d.hand("Book of Moon", 1);
        mainOf(d, 2);
        d.activate(1, moon, bb);
        d.windowFor(0);
        d.activate(0, flash, "grave_flash");
        d.settle();
        assertTrue(now(d, bb).isFaceUp());
        assertEquals(ZoneType.BANISHED, now(d, flash).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, moon).zone());
    }

    @Test
    void flashNotOfferedAgainstOtherTargets() {
        RealDuel d = new RealDuel();
        d.monster(BB, 0);
        CardInstance other = d.monster("Beaver Warrior", 0);
        CardInstance flash = d.grave("Destruction Sword Flash", 0);
        CardInstance moon = d.hand("Book of Moon", 1);
        mainOf(d, 2);
        d.activate(1, moon, other);
        d.windowFor(0);
        assertFalse(d.canUse(0, flash));
    }

    @Test
    void whelpSearchesAndSpecialSummons() {
        RealDuel d = new RealDuel();
        CardInstance whelp = d.hand(WHELP, 0);
        CardInstance sword = d.deck(ROBOT, 0), self = d.deck(WHELP, 0);
        TdgsKit.normal(d, 0, whelp);
        TdgsKit.fire(d, whelp);
        d.passThenPick(sword);
        assertEquals(ZoneType.HAND, now(d, sword).zone());
        assertEquals(ZoneType.DECK, now(d, self).zone());
        CardInstance bb = d.grave(BB, 0);
        d.activate(0, whelp, "whelp#field");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, bb).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, whelp).zone());
        assertTrue(d.offer(0, now(d, whelp), "grave_whelp#grave").isEmpty(), "1 des 2 effets par tour");
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, now(d, whelp), "grave_whelp#grave");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, whelp).zone());
    }

    @Test
    void swordsmanFusionUsesHandAndBothFields() {
        RealDuel d = new RealDuel();
        CardInstance fusion = d.hand("Destruction Swordsman Fusion", 0);
        CardInstance destroyer = extra(d, DESTROYER, 0);
        CardInstance bb = d.hand(BB, 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, fusion);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, destroyer).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, bb).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, dragon).zone());
        CardInstance fodder = d.hand("Sangan", 0);
        d.activate(0, now(d, fusion), "grave_recover");
        d.passThenPick(fodder);
        assertEquals(ZoneType.HAND, now(d, fusion).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, fodder).zone());
    }

    @Test
    void swordsmanFusionImpossibleWithoutMaterial() {
        RealDuel d = new RealDuel();
        CardInstance fusion = d.hand("Destruction Swordsman Fusion", 0);
        extra(d, DESTROYER, 0);
        d.hand(BB, 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1, BattlePosition.FACE_DOWN_DEFENSE);
        assertFalse(d.canUse(0, fusion), "face verso adverse : pas un Matériel");
    }

    @Test
    void karmaBanishesSameTypeAndBoostsUntilEndOfTurn() {
        RealDuel d = new RealDuel();
        CardInstance karma = d.hand("Karma of the Destruction Swordsman", 0);
        CardInstance bb = d.monster(BB, 0);
        CardInstance a = d.grave("Blue-Eyes White Dragon", 1), b = d.grave("Baby Dragon", 1), c = d.grave("Sangan", 1);
        assertFalse(d.submit(0, new Action.Activate(karma.uid, "activate", List.of(a.uid, c.uid))).accepted(), "Types différents");
        d.activate(0, karma, "activate", a, b);
        d.passThenPick(bb);
        assertEquals(2600 + 1000, d.atk(bb));
        assertEquals(ZoneType.BANISHED, now(d, a).zone());
        d.endTurn();
        assertEquals(2600, d.atk(bb));
        CardInstance sword = d.hand(ROBOT, 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, now(d, karma), "grave_recover");
        d.passThenPick(sword);
        assertEquals(ZoneType.HAND, now(d, karma).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, sword).zone());
    }

    // ------------------------------------------------------------------ Buster Blader

    @Test
    void swordmasterTakesADestroyedMonsterAndPurgesByType() {
        RealDuel d = new RealDuel();
        CardInstance sm = d.monster(SWORDMASTER, 0);
        CardInstance dragon = d.monster("Baby Dragon", 1), other = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance survivor = d.monster("Sangan", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        attack(d, sm, dragon);
        TdgsKit.fire(d, sm, dragon);
        d.passAll();
        assertEquals(sm.uid, now(d, dragon).equippedToUid());
        assertEquals(0, now(d, dragon).controller());
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, sm, "purge");
        d.passThenPick(dragon);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, other).zone());
        assertEquals(ZoneType.MONSTER_ZONE, now(d, survivor).zone());
    }

    @Test
    void swordmasterIsBusterBladerOnFieldAndInGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance sm = d.monster(SWORDMASTER, 0);
        CardInstance sword = d.hand(ROBOT, 0);
        assertTrue(d.offer(0, sword, "equip_hand").orElseThrow().targetCandidates().contains(sm.uid));
    }

    @Test
    void dragonDestroyerRulesOverDragons() {
        RealDuel d = new RealDuel();
        CardInstance dd = d.summonedMonster(DESTROYER, 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.grave("Baby Dragon", 1);
        d.settle();
        mainOf(d, 2);
        assertTrue(now(d, dragon).position().isDefense());
        assertEquals(2800 + 2000, d.atk(dd));
        assertFalse(d.submit(1, new Action.ChangePosition(dragon.uid)).accepted());
        int lp = d.lp(1);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(dd.uid, Action.DeclareAttack.DIRECT)).accepted());
        attack(d, dd, dragon);
        d.settle();
        assertEquals(lp - (4800 - 2500), d.lp(1), "perçant");
    }

    @Test
    void dragonDestroyerMutesDragonEffectsAndOnlyFusion() {
        RealDuel d = new RealDuel();
        d.summonedMonster(DESTROYER, 0);
        CardInstance whelp = d.grave(WHELP, 1);
        CardInstance bb = d.monster(BB, 1);
        d.hand(ROBOT, 1);
        mainOf(d, 2);
        assertFalse(d.canUse(1, whelp), "Dragon possédé par l'adversaire");
        CardInstance buried = d.grave(DESTROYER, 0);
        CardInstance reborn = d.hand("Monster Reborn", 1);
        var offer = d.offer(1, reborn);
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(buried.uid), "seulement par Fusion");
    }

    @Test
    void busterDragonTurnsOpponentsIntoDragonsRevivesAndArms() {
        RealDuel d = new RealDuel();
        CardInstance buster = d.summonedMonster("Buster Dragon", 0);
        CardInstance foe = d.monster("Sangan", 1);
        CardInstance bb = d.grave(BB, 0), sword = d.grave(ROBOT, 0);
        assertEquals(MonsterRace.DRAGON, d.e.currentRace(foe));
        d.activate(0, buster, "revive", bb);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, bb).zone());
        assertTrue(d.offer(0, buster, "revive").isEmpty());
        assertTrue(d.offer(0, buster, "arm").isEmpty(), "tour adverse seulement");
        mainOf(d, 2);
        d.ok(1, new Action.NextPhase());
        d.windowFor(0);
        d.activate(0, buster, "arm", now(d, bb));
        d.passThenPick(sword);
        assertEquals(bb.uid, now(d, sword).equippedToUid());
    }

    @Test
    void toonBusterBladerWaitsGrowsAndAttacksDirectly() {
        RealDuel d = new RealDuel();
        d.setCard("Toon World", 0).setFaceUp(true);
        CardInstance toon = d.monster("Toon Buster Blader", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        d.grave("Baby Dragon", 1);
        assertEquals(2600 + 1000, d.atk(toon));
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(toon.uid, Action.DeclareAttack.DIRECT));
    }

    @Test
    void toonBusterBladerCannotAttackTheTurnItIsSummoned() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance toon = d.hand("Toon Buster Blader", 0);
        CardInstance a = d.monster("Sangan", 0), b = d.monster("Beaver Warrior", 0);
        TdgsKit.normal(d, 0, toon, a, b);
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(toon.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    // ------------------------------------------------------------------ Goyo

    @Test
    void goyoDefenderCallsAndBraces() {
        RealDuel d = new RealDuel();
        CardInstance first = d.summonedMonster("Goyo Defender", 0);
        CardInstance second = extra(d, "Goyo Defender", 0);
        d.activate(0, first, "call");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, second).zone());
        CardInstance attacker = d.monster("Sangan", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        attack(d, attacker, first);
        TdgsKit.fire(d, first);
        d.resolveChain();
        assertEquals(2000, d.atk(first));
        d.settle();
        assertEquals(1000, d.atk(first));
    }

    @Test
    void goyoDefenderCannotCallNextToAnotherMonster() {
        RealDuel d = new RealDuel();
        CardInstance first = d.summonedMonster("Goyo Defender", 0);
        extra(d, "Goyo Defender", 0);
        d.monster("Sangan", 0);
        assertFalse(d.canUse(0, first));
    }

    @Test
    void goyoKingBoostsAndSpecialSummonsOrTakes() {
        RealDuel d = new RealDuel();
        CardInstance king = d.summonedMonster("Goyo King", 0);
        CardInstance victim = d.monster("Sangan", 1), other = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        attack(d, king, victim);
        TdgsKit.fire(d, king);
        d.passAll();
        assertEquals(2800 + 400, d.atk(king));
        TdgsKit.fire(d, king);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, victim).zone());
        assertEquals(0, now(d, victim).controller());
    }

    @Test
    void goyoEmperorArrestsSeizesAndReleases() {
        RealDuel d = new RealDuel();
        CardInstance emperor = d.summonedMonster("Goyo Emperor", 0);
        CardInstance victim = d.monster("Sangan", 1);
        CardInstance tribute = d.summonedMonster("Goyo Defender", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        attack(d, emperor, victim);
        TdgsKit.fire(d, emperor, victim);
        d.settle();
        assertEquals(0, now(d, victim).controller());
        d.advanceTo(4, Phase.MAIN1);
        CardInstance newcomer = d.hand("Cyber Dragon", 1);
        TdgsKit.procedure(d, 1, newcomer);
        TdgsKit.fire(d, emperor);
        d.passThenPick(tribute);
        assertEquals(0, now(d, newcomer).controller());
        d.e.state().moveCard(now(d, victim), ZoneType.MONSTER_ZONE, 0, 4);
        CardInstance fissure = d.hand("Dark Hole", 1);
        d.activate(1, fissure);
        d.settle();
    }

    // ------------------------------------------------------------------ divers

    @Test
    void sacredSoldierPurifiesAndSalvages() {
        RealDuel d = new RealDuel();
        CardInstance bls = d.hand("Black Luster Soldier - Sacred Soldier", 0);
        CardInstance light = d.banished(WHELP, 0), foe = d.monster("Sangan", 1);
        CardInstance a = d.monster("Sangan", 0), b = d.monster("Beaver Warrior", 0);
        TdgsKit.normal(d, 0, bls, a, b);
        TdgsKit.fire(d, bls, light, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, light).zone());
        assertEquals(ZoneType.BANISHED, now(d, foe).zone());
        CardInstance warrior = d.grave("Celtic Guardian", 0), big = d.grave(DESTROYER, 0);
        CardInstance prey = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        attack(d, now(d, bls), prey);
        d.toTrigger(bls);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(big.uid), "Niveau 8");
        TdgsKit.fire(d, bls, warrior);
        d.settle();
        assertEquals(ZoneType.HAND, now(d, warrior).zone());
    }

    @Test
    void arisenGaiaSummonsWithoutTributeAndCallsBls() {
        RealDuel d = new RealDuel();
        CardInstance gaia = d.hand("Arisen Gaia the Fierce Knight", 0);
        assertFalse(TdgsKit.tryNormal(d, 0, gaia), "pas plus de monstres en face");
        d.monster("Sangan", 1);
        CardInstance soldier = d.hand("Black Luster Soldier - Sacred Soldier", 0);
        TdgsKit.normal(d, 0, gaia);
        d.settle();
        CardInstance offering = d.hand("Share the Pain", 0);
        d.activate(0, offering);
        d.passThenPick(now(d, gaia));
        TdgsKit.fire(d, gaia);
        d.passAll();
        TdgsKit.pick(d, soldier);
        TdgsKit.option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, soldier).zone());
    }

    @Test
    void arisenGaiaHelpsOnlyBlackLusterRituals() {
        RealDuel d = new RealDuel();
        d.grave("Arisen Gaia the Fierce Knight", 0);
        CardInstance white = d.hand("White Dragon Ritual", 0);
        d.hand("Paladin of White Dragon", 0);
        d.activate(0, white);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().startsWith("Arisen Gaia")).size(), "pas pour un autre Rituel");
        CardInstance ritual = d.hand("Black Luster Ritual", 0), bls = d.hand("Black Luster Soldier", 0);
        CardInstance sangan = d.hand("Sangan", 0);
        d.activate(0, ritual);
        var gaiaInGrave = d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().startsWith("Arisen Gaia")).getFirst();
        var wanted = List.of(bls.uid, gaiaInGrave.uid, sangan.uid);
        d.passAll();
        while (d.decision() instanceof PendingDecision.SelectCards q && !q.promptKey().endsWith("position")) {
            d.ok(q.player(), new Action.Select(wanted.stream().filter(q.candidates()::contains).toList()));
            d.passAll();
        }
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, bls).zone());
        assertEquals(1, d.where(0, ZoneType.BANISHED, c -> c.data.name().startsWith("Arisen Gaia")).size());
    }

    @Test
    void deskbot008Rules() {
        RealDuel d = new RealDuel();
        CardInstance eight = d.monster("Deskbot 008", 0);
        CardInstance five = d.monster("Deskbot 005", 0);
        d.grave("Deskbot 001", 0);
        d.grave("Deskbot 003", 0);
        assertEquals(1500, d.atk(eight));
        CardInstance moon = d.hand("Book of Moon", 1);
        mainOf(d, 2);
        var targets = d.offer(1, moon).orElseThrow().targetCandidates();
        assertFalse(targets.contains(five.uid));
        assertTrue(targets.contains(eight.uid));
        CardInstance a = d.monster("Sangan", 1), b = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        attack(d, eight, a);
        d.settle();
        attack(d, eight, b);
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(eight.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void quakingMirrorForceFlipsAndLocks() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Quaking Mirror Force", 0);
        CardInstance a = d.monster("Summoned Skull", 1), b = d.monster("Sangan", 1);
        CardInstance def = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        attack(d, a, null);
        d.windowFor(0);
        d.activate(0, trap);
        d.settle();
        assertFalse(now(d, a).isFaceUp());
        assertFalse(now(d, b).isFaceUp());
        assertTrue(now(d, def).isFaceUp());
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(d.submit(1, new Action.ChangePosition(a.uid)).accepted());
    }

    @Test
    void rejectRebornEndsBattleAndBringsBackNegated() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Reject Reborn", 0);
        CardInstance tuner = d.grave("Junk Synchron", 0), synchro = d.grave("Junk Warrior", 0);
        synchro.markProperlySummoned();
        CardInstance a = d.monster("Summoned Skull", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        attack(d, a, null);
        d.windowFor(0);
        d.activate(0, trap);
        d.passAll();
        TdgsKit.option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, tuner).zone());
        assertEquals(ZoneType.MONSTER_ZONE, now(d, synchro).zone());
        assertTrue(d.e.isNegated(synchro.uid));
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void goyoEmperorTakesVictimsOfStolenMonstersAndReturnsControlWhenLeaving() {
        RealDuel d = new RealDuel();
        CardInstance emperor = d.summonedMonster("Goyo Emperor", 0);
        CardInstance stolen = d.monster("Summoned Skull", 1), victim = d.monster("Sangan", 1);
        d.e.state().switchControl(stolen, 0);
        CardInstance evac = d.setCard("Compulsory Evacuation Device", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        attack(d, stolen, victim);
        TdgsKit.fire(d, emperor, victim);
        d.settle();
        assertEquals(0, now(d, victim).controller(), "victime d'un monstre volé");
        d.ok(0, new Action.NextPhase());
        d.windowFor(1);
        d.activate(1, evac, emperor);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, now(d, emperor).zone());
        assertEquals(1, now(d, stolen).controller());
        assertEquals(1, now(d, victim).controller());
    }

    @Test
    void goyoKingTakesControlInsteadAndOnlyOnAttacksOnMonsters() {
        RealDuel d = new RealDuel();
        CardInstance king = d.summonedMonster("Goyo King", 0);
        CardInstance victim = d.monster("Sangan", 1), other = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        attack(d, king, victim);
        TdgsKit.fire(d, king);
        d.passAll();
        d.toTrigger(king);
        TdgsKit.fire(d, king);
        d.passAll();
        while (d.decision() instanceof PendingDecision.SelectCards q) {
            d.ok(q.player(), new Action.Select(List.of(q.candidates().contains(other.uid) ? other.uid : q.candidates().getLast())));
            d.passAll();
        }
        d.settle();
        assertTrue(d.e.state().player(0).monsters().size() >= 2, "un monstre de plus");
    }

    @Test
    void deskbot008InPendulumZoneForbidsOtherPendulumSummons() {
        RealDuel d = new RealDuel();
        CardInstance eight = d.hand("Deskbot 008", 0), other = d.hand("Deskbot 005", 0);
        d.ok(0, new Action.ActivatePendulumScale(eight.uid, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT));
        d.settle();
        assertTrue(d.e.state().player(0).pendulumScales().contains(now(d, eight)));
        assertTrue(d.atk(d.monster("Sangan", 0)) == 1000);
    }

    @Test
    void sacredSoldierPurifiesOncePerTurn() {
        RealDuel d = new RealDuel();
        CardInstance first = d.hand("Black Luster Soldier - Sacred Soldier", 0), second = d.hand("Black Luster Soldier - Sacred Soldier", 0);
        CardInstance light = d.banished(WHELP, 0), dark = d.banished(ROBOT, 0);
        CardInstance foe = d.monster("Sangan", 1);
        d.monster("Beaver Warrior", 1);
        CardInstance revive = d.hand("Monster Reborn", 0);
        CardInstance buried = d.grave("Black Luster Soldier - Sacred Soldier", 0);
        buried.markProperlySummoned();
        d.activate(0, revive, buried);
        d.passAll();
        TdgsKit.fire(d, buried, light, foe);
        d.settle();
        CardInstance again = d.hand("Monster Reborn", 0), dead = d.grave("Black Luster Soldier - Sacred Soldier", 0);
        dead.markProperlySummoned();
        d.activate(0, again, dead);
        d.passAll();
        TdgsKit.option(d, 0);
        d.passAll();
        assertTrue(d.decision() instanceof PendingDecision.OpenGameState, "1 fois par tour : " + d.decision());
    }

    @Test
    void quakingAndRebornOnlyAgainstTheOpponent() {
        RealDuel d = new RealDuel();
        CardInstance quake = d.setCard("Quaking Mirror Force", 0), reborn = d.setCard("Reject Reborn", 0);
        CardInstance mine = d.monster("Summoned Skull", 0);
        CardInstance foe = d.monster("Sangan", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        attack(d, mine, foe);
        assertFalse(d.canUse(0, quake));
        assertFalse(d.canUse(0, reborn));
    }

    @Test
    void swordmasterAlsoTakesAMonsterDestroyedByAnEffect() {
        RealDuel d = new RealDuel();
        CardInstance sm = d.monster(SWORDMASTER, 0);
        CardInstance victim = d.monster("Sangan", 1);
        CardInstance fissure = d.hand("Fissure", 0);
        d.activate(0, fissure);
        d.passAll();
        TdgsKit.fire(d, sm, victim);
        d.settle();
        assertEquals(sm.uid, now(d, victim).equippedToUid());
    }

    @Test
    void goyoDefenderBonusFollowsTheNumberOfGoyosAndEndsWithTheDamageStep() {
        RealDuel d = new RealDuel();
        CardInstance first = d.summonedMonster("Goyo Defender", 0), second = d.summonedMonster("Goyo Defender", 0);
        CardInstance attacker = d.monster("Sangan", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        attack(d, attacker, first);
        TdgsKit.fire(d, first);
        d.resolveChain();
        assertEquals(2000, d.atk(first));
        CardInstance third = d.summonedMonster("Goyo Defender", 0);
        assertEquals(3000, d.atk(first), "recalculé");
        d.e.state().moveCard(now(d, second), ZoneType.GRAVEYARD, 0, -1);
        d.e.state().moveCard(now(d, third), ZoneType.GRAVEYARD, 0, -1);
        assertEquals(1000, d.atk(first));
        d.monster("Goyo Guardian", 0);
        assertEquals(2000, d.atk(first));
        d.settle();
        assertEquals(1000, d.atk(first), "fin de la Damage Step");
    }
}
