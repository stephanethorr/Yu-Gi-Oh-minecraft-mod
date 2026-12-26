package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Synchros, Golems et Syntoniseurs de TDGS et de ses petits produits : un test par carte. */
class TdgsMonsterTest {
    private static RealDuel synchroDuel() { return turn(1); }

    @Test
    void avengingKnightParshathNeedsALightNonTunerAndPierces() {
        RealDuel d = synchroDuel();
        CardInstance knight = extra(d, "Avenging Knight Parshath", 0);
        CardInstance tuner = d.monster("Junk Synchron", 0), dark = d.monster("Jinzo", 0);
        assertFalse(tryProcedure(d, 0, knight, tuner, d.monster("La Jinn the Mystical Genie of the Lamp", 0)), "le non-Syntoniseur doit être LUMIÈRE");
        CardInstance light = d.monster("Airknight Parshath", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        procedure(d, 0, knight, tuner, light);
        d.settle();
        d.activate(0, knight, "turn", foe);
        d.settle();
        assertEquals(DEF, now(d, foe).position());
    }

    @Test
    void goyoGuardianNeedsAnEarthTunerAndArrestsItsVictim() {
        RealDuel d = turn(3);
        CardInstance goyo = extra(d, "Goyo Guardian", 0);
        CardInstance dark = d.monster("Dark Resonator", 0), beaver = d.monster("Beaver Warrior", 0);
        assertFalse(tryProcedure(d, 0, goyo, dark, beaver), "Syntoniseur TÉNÈBRES refusé");
        CardInstance g = d.monster("Goyo Guardian", 0), foe = d.monster("Celtic Guardian", 1);
        attack(d, g, foe);
        fire(d, g);
        d.settle();
        assertEquals(0, now(d, foe).controller());
        assertEquals(DEF, now(d, foe).position());
    }

    @Test
    void redDragonArchfiendBurstsDefendersAndPurgesIdleAllies() {
        RealDuel d = turn(3);
        CardInstance dragon = d.monster("Red Dragon Archfiend", 0), idle = d.monster("Beaver Warrior", 0);
        CardInstance wall = d.monster("Mystical Elf", 1, DEF), other = d.monster("Celtic Guardian", 1, DEF);
        attack(d, dragon, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, other), "tous les Défenseurs adverses");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, idle));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
    }

    @Test
    void stardustDragonTributesItselfAndComesBack() {
        RealDuel d = turn(2);
        CardInstance star = d.monster("Stardust Dragon", 0);
        star.markProperlySummoned();
        CardInstance fissure = d.hand("Fissure", 1);
        d.activate(1, fissure);
        d.activate(0, star);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, star));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fissure));
        fire(d, star);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, star));
    }

    @Test
    void nitroWarriorGainsAfterASpellAndAttacksAgain() {
        RealDuel d = turn(3);
        CardInstance nitro = d.monster("Nitro Warrior", 0);
        CardInstance foe = d.monster("Summoned Skull", 1), wall = d.monster("Mystical Elf", 1, DEF);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        attack(d, nitro, foe);                                   // 2800 + 1000 contre 2500
        fire(d, nitro, wall);
        d.settle();
        assertEquals(8000 - 1300, d.lp(1));
        assertEquals(ATK, now(d, wall).position());
        CardInstance other = d.monster("Beaver Warrior", 1);
        assertFalse(d.submit(0, new Action.DeclareAttack(nitro.uid, other.uid)).accepted(), "2e attaque : ce monstre seulement");
        assertTrue(d.submit(0, new Action.DeclareAttack(nitro.uid, wall.uid)).accepted());
    }

    @Test
    void magicalAndroidGains600PerPsychic() {
        RealDuel d = turn(1);
        d.monster("Magical Android", 0);
        d.monster("Krebons", 0);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(8000 + 1200, d.lp(0));
    }

    @Test
    void thoughtRulerArchfiendDrainsAndWardsItsPsychics() {
        RealDuel d = turn(2);
        CardInstance ruler = d.monster("Thought Ruler Archfiend", 0);
        CardInstance moon = d.hand("Book of Moon", 1);
        d.activate(1, moon, ruler);
        d.activate(0, ruler);
        d.settle();
        assertEquals(8000 - 1000, d.lp(0));
        assertTrue(now(d, ruler).isFaceUp());
        d.advanceTo(3, Phase.MAIN1);
        attack(d, ruler, d.monster("Beaver Warrior", 1));
        d.settle();
        assertEquals(7000 + 1200, d.lp(0));
    }

    @Test
    void volticKongMillsOnePerLightMonster() {
        RealDuel d = turn(3);
        CardInstance kong = d.monster("Voltic Kong", 0);
        d.monster("Mystical Elf", 0);
        int before = d.graveSize(1);
        attack(d, kong, null);
        d.settle();
        assertEquals(before + 2, d.graveSize(1));
    }

    @Test
    void dragonicKnightJumpsOutOfTheHand() {
        RealDuel d = turn(3);
        CardInstance mine = d.monster("Beaver Warrior", 0), knight = d.hand("Dragonic Knight", 0);
        CardInstance exiled = d.hand("Exiled Force", 1);
        normal(d, 0, d.hand("Celtic Guardian", 0));
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        normal(d, 1, exiled);
        d.passAll();
        d.activate(1, exiled, mine);
        d.activate(0, knight);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    @Test
    void turboBoosterComesAfterANormalSummonAndKillsTheFighter() {
        RealDuel d = turn(3);
        CardInstance booster = d.hand("Turbo Booster", 0);
        assertFalse(tryProcedure(d, 0, booster), "pas d'Invocation Normale ce tour");
        CardInstance beaver = d.hand("Beaver Warrior", 0);
        CardInstance wall = d.monster("Mystical Elf", 1, DEF);
        normal(d, 0, beaver);
        d.settle();
        procedure(d, 0, booster);
        d.settle();
        attack(d, beaver, wall);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.activate(0, booster, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
    }

    @Test
    void nitroSynchronDrawsForANitroSynchro() {
        RealDuel d = synchroDuel();
        CardInstance nitro = d.monster("Nitro Synchron", 0);
        CardInstance warrior = extra(d, "Nitro Warrior", 0);
        int hand = d.handSize(0);
        CardInstance ally = d.monster("Airknight Parshath", 0);
        procedure(d, 0, warrior, nitro, ally);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void quillboltHedgehogReturnsWithATunerAndIsBanishedWhenItLeaves() {
        RealDuel d = turn(1);
        CardInstance hog = d.grave("Quillbolt Hedgehog", 0);
        assertFalse(d.canUse(0, hog));
        d.monster("Junk Synchron", 0);
        d.activate(0, hog);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hog));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Fissure", 1));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, hog));
    }

    @Test
    void ghostGardnaRedirectsAndCurses() {
        RealDuel d = turn(2);
        CardInstance gardna = d.monster("Ghost Gardna", 0), ally = d.monster("Mystical Elf", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, skull, ally);
        fire(d, gardna);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gardna));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ally));
        assertEquals(1500, d.atk(skull));
    }

    @Test
    void shieldWarriorProtectsFromTheGraveyard() {
        RealDuel d = turn(2);
        CardInstance warrior = d.grave("Shield Warrior", 0), ally = d.monster("Beaver Warrior", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, skull, ally);
        d.untilOffered(0, warrior);
        d.activate(0, warrior);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, warrior));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ally));
        assertEquals(8000 - 1300, d.lp(0));
    }

    @Test
    void sinisterSprocketBreaksASpellTrap() {
        RealDuel d = synchroDuel();
        CardInstance sprocket = d.monster("Sinister Sprocket", 0), beast = d.monster("Beast of the Pharaoh", 0);
        CardInstance field = d.hand("Umi", 0);
        d.activate(0, field);
        d.settle();
        CardInstance synchro = extra(d, "Red Dragon Archfiend", 0);
        CardInstance third = d.monster("Celtic Guardian", 0);
        procedure(d, 0, synchro, sprocket, third, beast);
        fire(d, sprocket, field);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, field));
    }

    @Test
    void darkResonatorSurvivesTheFirstBattle() {
        RealDuel d = turn(2);
        CardInstance res = d.monster("Dark Resonator", 0);
        attack(d, d.monster("Summoned Skull", 1), res);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, res));
    }

    @Test
    void twinShieldDefenderHalvesAnAttacker() {
        RealDuel d = turn(2);
        CardInstance shield = d.monster("Twin-Shield Defender", 0), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, shield);
        fire(d, shield, skull);
        d.settle();
        assertEquals(1250, d.atk(skull));
    }

    @Test
    void jutteFighterPinsAnAttacker() {
        RealDuel d = turn(1);
        CardInstance jutte = d.monster("Jutte Fighter", 0), foe = d.monster("Summoned Skull", 1);
        d.activate(0, jutte, foe);
        d.settle();
        assertEquals(DEF, now(d, foe).position());
        assertFalse(d.canUse(0, jutte));
    }

    @Test
    void handcuffsDragonClingsToItsKillerAndReturns() {
        RealDuel d = turn(2);
        CardInstance cuffs = d.monster("Handcuffs Dragon", 0), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, cuffs);
        fire(d, cuffs);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, cuffs));
        assertEquals(700, d.atk(skull));
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Fissure", 0));
        fire(d, cuffs);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cuffs));
    }

    @Test
    void montageDragonSumsTheSentLevels() {
        RealDuel d = turn(1);
        CardInstance montage = d.hand("Montage Dragon", 0);
        CardInstance a = d.hand("Summoned Skull", 0), b = d.hand("Celtic Guardian", 0), c = d.hand("Mystical Elf", 0);
        assertFalse(tryNormal(d, 0, montage));
        procedure(d, 0, montage, a, b, c);
        d.settle();
        assertEquals(300 * (6 + 4 + 4), d.atk(montage));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
    }

    @Test
    void gonogoCurlsItsOpponent() {
        RealDuel d = turn(2);
        CardInstance gonogo = d.monster("Gonogo", 0, DEF), foe = d.monster("Beaver Warrior", 1);
        attack(d, foe, gonogo);
        d.settle();
        assertEquals(DOWN, now(d, foe).position());
    }

    @Test
    void mindMasterCallsAPsychicFromTheDeck() {
        RealDuel d = turn(1);
        CardInstance master = d.monster("Mind Master", 0), krebons = d.monster("Krebons", 0);
        onDeck(d, "Psychic Commander", 0);
        d.activate(0, master);
        d.settle();
        assertEquals(7200, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, krebons));
        assertNotNull(d.onField(0, "Psychic Commander"));
    }

    @Test
    void doctorCraniumSearchesWhenDestroyedByBattle() {
        RealDuel d = turn(2);
        CardInstance cranium = d.monster("Doctor Cranium", 0);
        CardInstance found = onDeck(d, "Krebons", 0);
        attack(d, d.monster("Summoned Skull", 1), cranium);
        fire(d, cranium);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    @Test
    void krebonsPaysToStopAnAttack() {
        RealDuel d = turn(2);
        CardInstance krebons = d.monster("Krebons", 0), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, krebons);
        fire(d, krebons);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, krebons));
        assertEquals(7200, d.lp(0));
    }

    @Test
    void mindProtectorWallsWeakNonPsychicsAndCosts500() {
        RealDuel d = turn(1);
        d.monster("Mind Protector", 0);
        CardInstance weak = d.monster("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(weak.uid, d.onField(0, "Mind Protector").uid)).accepted());
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(7500, d.lp(0));
    }

    @Test
    void psychicCommanderWeakensTheBattlingMonster() {
        RealDuel d = turn(2);
        CardInstance commander = d.monster("Psychic Commander", 0), skull = d.monster("Celtic Guardian", 1);
        attack(d, skull, commander);                              // 1400 contre 1400 - 500
        d.untilOffered(0, commander);
        d.activate(0, commander);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.SelectCards s; i++) d.ok(s.player(), new Action.Select(List.of(s.candidates().getLast())));
        assertEquals(7500, d.lp(0), "500 LP payés à l'activation, avant la résolution");
        d.settle();
        assertTrue(d.atk(skull) < 1400 || zone(d, skull) == ZoneType.GRAVEYARD);
    }

    @Test
    void psychicSnailLetsAnotherPsychicAttackTwice() {
        RealDuel d = turn(3);
        CardInstance snail = d.monster("Psychic Snail", 0), ally = d.monster("Krebons", 0);
        d.activate(0, snail, ally);
        d.settle();
        attack(d, ally, null);
        d.settle();
        attack(d, ally, null);
        d.settle();
        assertEquals(8000 - 2400, d.lp(1));
        assertFalse(d.submit(0, new Action.DeclareAttack(snail.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void telekineticShockerPays500ToSaveAPsychic() {
        RealDuel d = turn(2);
        CardInstance shocker = d.monster("Telekinetic Shocker", 0), ally = d.monster("Krebons", 0);
        d.activate(1, d.hand("Fissure", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ally));
        assertEquals(ZoneType.GRAVEYARD, zone(d, shocker));
        assertEquals(7500, d.lp(0));
    }

    @Test
    void destructotronBlastsASetCardAndDiesAlone() {
        RealDuel d = turn(1);
        CardInstance robot = d.monster("Destructotron", 0), trap = d.setCard("Mirror Force", 1);
        d.activate(0, robot, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, robot));
    }

    @Test
    void equesteRecallsWhenSummonedByAGladiatorBeast() {
        RealDuel d = turn(3);
        CardInstance laquari = d.monster("Gladiator Beast Laquari", 0), old = d.grave("Gladiator Beast Bestiari", 0);
        CardInstance equeste = onDeck(d, "Gladiator Beast Equeste", 0);
        attack(d, laquari, d.monster("Beaver Warrior", 1));
        d.settle();
        d.ok(0, new Action.NextPhase());
        fire(d, laquari);
        pick(d, equeste);
        fire(d, equeste, old);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, old));
    }

    @Test
    void jenisBurnsAfterALightswornMill() {
        RealDuel d = turn(1);
        CardInstance foe = d.monster("Beaver Warrior", 1), ryko = d.monster("Ryko, Lightsworn Hunter", 0, DOWN);
        d.monster("Jenis, Lightsworn Mender", 0);
        int deck = d.e.state().player(0).deck().size();
        d.ok(0, new Action.FlipSummon(ryko.uid));
        fire(d, ryko);
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards s; i++)
            d.ok(s.player(), new Action.Select(s.candidates().contains(foe.uid) ? List.of(foe.uid) : s.candidates().subList(0, 1)));
        d.settle();
        assertEquals(deck - 3, d.e.state().player(0).deck().size(), "Ryko a envoyé 3 cartes");
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(7500, d.lp(1));
        assertEquals(8500, d.lp(0));
    }

    @Test
    void dharcCharmsADarkMonster() {
        RealDuel d = turn(1);
        CardInstance dharc = d.monster("Dharc the Dark Charmer", 0, DOWN), skull = d.monster("Summoned Skull", 1);
        d.ok(0, new Action.FlipSummon(dharc.uid));
        d.settle();
        assertEquals(0, now(d, skull).controller());
    }

    @Test
    void mechaBunnyZapsAndClonesItself() {
        RealDuel d = turn(2);
        CardInstance bunny = d.monster("Mecha Bunny", 0, DOWN), skull = d.monster("Summoned Skull", 1);
        CardInstance other = onDeck(d, "Mecha Bunny", 0);
        attack(d, skull, bunny);
        fire(d, bunny, skull);
        fire(d, bunny);
        d.settle();
        assertEquals(7500, d.lp(1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    @Test
    void oysterMeisterLeavesAToken() {
        RealDuel d = turn(2);
        d.monster("Oyster Meister", 0);
        d.activate(1, d.hand("Fissure", 1));
        d.settle();
        assertNotNull(d.onField(0, "Oyster Token"));
    }

    @Test
    void twinBarrelDragonTossesForItsTarget() {
        int destroyed = 0;
        for (int seed = 0; seed < 20; seed++) {
            RealDuel d = new RealDuel(seed);
            d.advanceTo(1, Phase.MAIN1);
            CardInstance foe = d.monster("Beaver Warrior", 1), twin = d.hand("Twin-Barrel Dragon", 0);
            normal(d, 0, twin);
            d.settle();
            if (zone(d, foe) == ZoneType.GRAVEYARD) destroyed++;
        }
        assertTrue(destroyed > 0 && destroyed < 20, "pile ou face : " + destroyed);
    }

    @Test
    void izanagiBanishesASpiritFromHandAndKeepsSpirits() {
        RealDuel d = turn(1);
        CardInstance izanagi = d.hand("Izanagi", 0), spirit = d.hand("Izanami", 0);
        procedure(d, 0, izanagi, spirit);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, izanagi));
        assertEquals(ZoneType.BANISHED, zone(d, spirit));
    }

    @Test
    void kunoichiPunishesItsNewController() {
        RealDuel d = turn(1);
        CardInstance kunoichi = d.monster("Kunoichi", 1);
        d.activate(0, d.hand("Change of Heart", 0), kunoichi);
        d.hand("Beaver Warrior", 0);
        int hand = d.handSize(0);
        d.settle();
        assertEquals(hand - 1, d.handSize(0));
    }

    @Test
    void beastOfThePharaohRaisesAZombie() {
        RealDuel d = synchroDuel();
        CardInstance beast = d.monster("Beast of the Pharaoh", 0), tuner = d.monster("Nitro Synchron", 0);
        CardInstance zombie = d.grave("Pyramid Turtle", 0);
        CardInstance android = extra(d, "Magical Android", 0);
        procedure(d, 0, android, tuner, beast);
        fire(d, beast, zombie);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zombie));
    }

    @Test
    void darkHunterChangesWithDarkMonsters() {
        RealDuel d = turn(1);
        CardInstance hunter = d.monster("Dark Hunter", 0);
        int base = hunter.data.monster().atk();
        assertEquals(base - 400, d.atk(hunter));
        d.grave("Summoned Skull", 0);
        d.grave("Summoned Skull", 0);
        assertEquals(base + 400, d.atk(hunter));
        for (int i = 0; i < 3; i++) d.grave("Summoned Skull", 0);
        CardInstance down = d.monster("Beaver Warrior", 1, DOWN);
        d.activate(0, hunter);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, down));
    }

    @Test
    void kinkaByoRevivesALevelOneAndReturnsHome() {
        RealDuel d = turn(1);
        CardInstance cat = d.hand("Kinka-byo", 0), low = d.grave("Kuriboh", 0);
        normal(d, 0, cat);
        fire(d, cat, low);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, low));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, cat));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, low));
    }

    @Test
    void yamatoNeedsABanishedSpiritAndReturns() {
        RealDuel d = turn(1);
        CardInstance yamato = d.hand("Yamato-no-Kami", 0);
        assertFalse(tryNormal(d, 0, yamato));
        CardInstance spirit = d.grave("Izanami", 0);
        procedure(d, 0, yamato, spirit);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, spirit));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, yamato));
    }

    @Test
    void silentStriderAndNoisyGnatChangeLevels() {
        RealDuel d = turn(1);
        CardInstance skull = d.monster("Summoned Skull", 0), strider = d.hand("Silent Strider", 0), gnat = d.hand("Noisy Gnat", 0);
        CardInstance elf = d.monster("Mystical Elf", 0);
        d.activate(0, strider, skull);
        d.settle();
        d.activate(0, gnat, elf);
        d.settle();
        CardInstance synchro = extra(d, "Magical Android", 0);
        assertEquals(ZoneType.GRAVEYARD, zone(d, strider));
        assertEquals(ZoneType.GRAVEYARD, zone(d, gnat));
        CardInstance fighter = d.monster("Junk Synchron", 0);       // 3 + 5 (Skull réduit) ≠ 5, mais Elfe 5 + rien
        assertFalse(tryProcedure(d, 0, synchro, fighter, elf), "Elfe désormais Niveau 5 : 3 + 5 ≠ 5");
    }

    @Test
    void smallAndMediumPieceGolemsCallEachOther() {
        RealDuel d = turn(1);
        d.monster("Big Piece Golem", 0);
        CardInstance small = d.hand("Small Piece Golem", 0), medium = onDeck(d, "Medium Piece Golem", 0);
        normal(d, 0, small);
        fire(d, small);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, medium));
    }

    @Test
    void mediumPieceGolemCallsTheSmallOne() {
        RealDuel d = turn(1);
        d.monster("Big Piece Golem", 0);
        CardInstance medium = d.hand("Medium Piece Golem", 0), small = onDeck(d, "Small Piece Golem", 0);
        normal(d, 0, medium);
        fire(d, medium);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
    }

    @Test
    void bigPieceGolemNeedsNoTributeAgainstAnOpposingBoard() {
        RealDuel d = turn(1);
        CardInstance big = d.hand("Big Piece Golem", 0);
        assertFalse(tryNormal(d, 0, big));
        d.monster("Beaver Warrior", 1);
        normal(d, 0, big);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
    }

    @Test
    void multiplePieceGolemSplitsAfterFighting() {
        RealDuel d = turn(3);
        CardInstance big = d.monster("Big Piece Golem", 0), medium = d.monster("Medium Piece Golem", 0);
        CardInstance golem = extra(d, "Multiple Piece Golem", 0), poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        d.settle();
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards s; i++) d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, golem));
        attack(d, golem, null);
        d.settle();
        d.ok(0, new Action.NextPhase());
        fire(d, golem);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, golem));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, medium));
    }

    @Test
    void cyberSharkSkipsItsTributeWithWater() {
        RealDuel d = turn(1);
        CardInstance shark = d.hand("Cyber Shark", 0);
        assertFalse(tryNormal(d, 0, shark));
        d.monster("7 Colored Fish", 0);
        normal(d, 0, shark);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, shark));
    }

    @Test
    void counselorLilyBoostsTheSynchro() {
        RealDuel d = synchroDuel();
        CardInstance lily = d.monster("Counselor Lily", 0), hog = d.monster("Quillbolt Hedgehog", 0);
        CardInstance android = extra(d, "Magical Android", 0);
        procedure(d, 0, android, lily, hog);
        fire(d, lily);
        d.settle();
        assertEquals(7500, d.lp(0));
        assertEquals(2400 + 1000, d.atk(android));
    }

    @Test
    void heraldOfOrangeLightStopsAMonsterEffect() {
        RealDuel d = turn(2);
        CardInstance mine = d.monster("Beaver Warrior", 0), herald = d.hand("Herald of Orange Light", 0), fairy = d.hand("Shining Angel", 0);
        CardInstance exiled = d.hand("Exiled Force", 1);
        normal(d, 1, exiled);
        d.passAll();
        d.activate(1, exiled, mine);
        d.activate(0, herald);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fairy));
    }

    @Test
    void izanamiRecallsASpirit() {
        RealDuel d = turn(1);
        CardInstance izanami = d.hand("Izanami", 0), old = d.grave("Yamato-no-Kami", 0), fodder = d.hand("Beaver Warrior", 0);
        normal(d, 0, izanami);
        fire(d, izanami, old);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, old));
    }

    @Test
    void maidenOfMacabreGrowsWithKills() {
        RealDuel d = turn(3);
        CardInstance maiden = d.monster("Maiden of Macabre", 0);
        int base = d.atk(maiden);
        attack(d, maiden, d.monster("Mystical Elf", 1));
        d.settle();
        assertEquals(base + 200, d.atk(maiden));
    }

    @Test
    void handOfTheSixSamuraiStrikes() {
        RealDuel d = turn(1);
        CardInstance hand = d.monster("Hand of the Six Samurai", 0), foe = d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, hand));
        CardInstance ally = d.monster("The Six Samurai - Zanji", 0);
        d.activate(0, hand, foe);
        pick(d, ally);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void grappleBlockerPinsAndCharges() {
        RealDuel d = turn(1);
        CardInstance foe = d.monster("Summoned Skull", 1), blocker = d.hand("Grapple Blocker", 0);
        normal(d, 0, blocker);
        fire(d, blocker, foe);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, blocker.uid)).accepted());
    }

    @Test
    void theTrickyDiscardsToArrive() {
        RealDuel d = turn(1);
        CardInstance tricky = d.hand("The Tricky", 0), fodder = d.hand("Beaver Warrior", 0);
        procedure(d, 0, tricky, fodder);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tricky));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
    }

    @Test
    void splendidVenusWeakensNonFairies() {
        RealDuel d = turn(1);
        CardInstance venus = d.monster("Splendid Venus", 0), skull = d.monster("Summoned Skull", 1);
        assertEquals(2000, d.atk(skull));
        assertEquals(2800, d.atk(venus));
    }

    @Test
    void fiendishEngineOmegaMakesTokensAndBurnsOut() {
        RealDuel d = turn(1);
        CardInstance engine = d.monster("Fiendish Engine Omega", 0);
        d.advanceTo(2, Phase.MAIN1);
        assertNotNull(d.onField(0, "Engine Token"));
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, engine);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, engine));
    }

    @Test
    void coldEnchanterPlacesIce() {
        RealDuel d = turn(1);
        CardInstance cold = d.monster("Cold Enchanter", 0), foe = d.monster("Beaver Warrior", 1);
        d.hand("Kuriboh", 0);
        int base = d.atk(cold);
        d.activate(0, cold, foe);
        d.settle();
        assertEquals(base + 300, d.atk(cold));
    }

    @Test
    void iceMasterTributesWaterAndShatters() {
        RealDuel d = turn(1);
        CardInstance master = d.hand("Ice Master", 0), a = d.monster("7 Colored Fish", 0), b = d.monster("7 Colored Fish", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        procedure(d, 0, master, a, b);
        d.settle();
        d.activate(0, master, "freeze", foe);
        d.settle();
        d.activate(0, master, "shatter");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, master));
    }

    @Test
    void toyMagicianSetAsASpellComesBack() {
        RealDuel d = turn(1);
        CardInstance toy = d.hand("Toy Magician", 0);
        d.ok(0, new Action.SetSpellTrap(toy.uid));
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), toy);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, toy));
        assertTrue(d.events(com.ygocraft.engine.event.DuelEvent.CardDestroyed.class).stream().anyMatch(x -> x.uid() == toy.uid), "détruite");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, toy));
    }

    @Test
    void lonefireBlossomCallsAPlant() {
        RealDuel d = turn(1);
        CardInstance bloom = d.monster("Lonefire Blossom", 0), plant = onDeck(d, "Lonefire Blossom", 0);
        d.activate(0, bloom);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, plant));
    }
}
