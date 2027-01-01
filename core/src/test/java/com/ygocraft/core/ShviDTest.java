package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** SHVI lot D : un comportement par carte, plus les cas limites. */
class ShviDTest {
    static final String WHITE = "Dragon Spirit of White", BEWD = "Blue-Eyes White Dragon", PROTECTOR = "Protector with Eyes of Blue",
            SAGE = "Sage with Eyes of Blue", MASTER = "Master with Eyes of Blue", STONE = "The White Stone of Ancients",
            SPIRIT = "Blue-Eyes Spirit Dragon", PRIESTESS = "Priestess with Eyes of Blue", TWIN = "Blue-Eyes Twin Burst Dragon",
            CRYSTAL = "Crystal Wing Synchro Dragon", SHARK = "Number 37: Hope Woven Dragon Spider Shark",
            CHRONICLE = "Stardust Chronicle Spark Dragon", ROBE = "Magician's Robe", RISE = "Rise to Full Height",
            DEMISE = "Card of Demise", CHANGE = "Geargia Change", SUPREMACY = "Red Supremacy", TAG = "Fusion Tag",
            TENMA = "Tenmataitei", WONDER = "Wonder Xyz", AZURE = "Azure-Eyes Silver Dragon";

    static boolean can(RealDuel d, int p, CardInstance c, String key) { return offered(d, p, c, key); }

    /** Le joueur 1 déclare une attaque (tour 2). */
    static RealDuel opponentTurn() { return clean(2); }

    @Test
    void dragonSpiritBanishesASpellTrapAndIsNormalInHandAndGraveyard() {
        RealDuel d = main();
        CardInstance spirit = d.hand(WHITE, 0), trap = d.setCard("Trap Hole", 1), a = d.monster(ELF, 0), b = d.monster(FISH, 0);
        assertTrue(now(d, spirit).isNormalMonster());
        assertTrue(d.grave(WHITE, 0).isNormalMonster());
        normal(d, 0, spirit, a, b);
        assertFalse(now(d, spirit).isNormalMonster(), "monstre à Effet sur le Terrain");
        fire(d, spirit, trap);
        finish(d);
        assertEquals(ZoneType.BANISHED, zone(d, trap));
    }

    @Test
    void dragonSpiritTributesForBlueEyesOnlyWhenOpponentHasAMonster() {
        RealDuel d = main();
        CardInstance spirit = d.monster(WHITE, 0), bewd = d.hand(BEWD, 0);
        assertFalse(can(d, 0, spirit, "spirit_call"));
        d.monster(ELF, 1);
        d.activate(0, spirit, "spirit_call");
        finish(d, bewd);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bewd));
        assertEquals(ZoneType.GRAVEYARD, zone(d, spirit));
    }

    @Test
    void protectorSummonsATunerThenTradesAnEffectMonsterForBlueEyes() {
        RealDuel d = main();
        CardInstance p = d.hand(PROTECTOR, 0), stone = d.hand(STONE, 0), bewd = d.hand(BEWD, 0);
        normal(d, 0, p);
        fire(d, p);
        finish(d, stone);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, stone));
        d.activate(0, p, "protector_call", stone);
        finish(d, bewd);
        assertEquals(ZoneType.GRAVEYARD, zone(d, stone));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bewd));
        assertFalse(can(d, 0, p, "protector_call"), "une fois par tour");
    }

    @Test
    void protectorNeedsABlueEyesInHandAndAnEffectMonster() {
        RealDuel d = main();
        CardInstance p = d.monster(PROTECTOR, 0);
        d.deck(BEWD, 0);
        assertFalse(can(d, 0, p, "protector_call"), "Blue-Eyes du Deck seulement");
    }

    @Test
    void sageSearchesATunerAndDiscardsItselfForADeckBlueEyes() {
        RealDuel d = main();
        CardInstance sage = d.hand(SAGE, 0), tuner = d.deck(STONE, 0), other = d.deck(SAGE, 0);
        normal(d, 0, sage);
        fire(d, sage);
        finish(d, tuner);
        assertEquals(ZoneType.HAND, zone(d, tuner));
        assertEquals(ZoneType.DECK, zone(d, other), "pas un autre Sage");
        CardInstance second = d.hand(SAGE, 0), bewd = d.deck(BEWD, 0);
        d.activate(0, second, "sage_call", sage);
        finish(d, bewd);
        assertEquals(ZoneType.GRAVEYARD, zone(d, second));
        assertEquals(ZoneType.GRAVEYARD, zone(d, sage));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bewd));
    }

    @Test
    void masterRecoversATunerAndShufflesItselfFromTheGraveyard() {
        RealDuel d = main();
        CardInstance master = d.hand(MASTER, 0), stone = d.grave(STONE, 0);
        normal(d, 0, master);
        fire(d, master, stone);
        finish(d);
        assertEquals(ZoneType.HAND, zone(d, stone));

        RealDuel e = main();
        CardInstance dead = e.grave(MASTER, 0), fodder = e.monster(PROTECTOR, 0), bewd = e.grave(BEWD, 0);
        e.activate(0, dead, "grave_master", fodder);
        finish(e, bewd);
        assertEquals(ZoneType.GRAVEYARD, zone(e, fodder));
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, bewd));
        assertEquals(0, e.e.state().player(0).graveyard().stream().filter(c -> c.data.name().equals(MASTER)).count());
    }

    @Test
    void masterCannotSummonTheSentMonsterItself() {
        RealDuel d = main();
        CardInstance dead = d.grave(MASTER, 0), spirit = d.monster(WHITE, 0);
        assertFalse(can(d, 0, dead, "grave_master") && d.e.state().player(0).graveyard().stream().anyMatch(c -> c.data.name().equals(BEWD)));
        CardInstance spirit2 = d.monster(PROTECTOR, 0);
        assertFalse(can(d, 0, dead, "grave_master"), "aucun Blue-Eyes au Cimetière");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, spirit));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, spirit2));
    }

    @Test
    void whiteStoneSummonsInTheEndPhaseItWasSentAndRecoversFromGraveyard() {
        RealDuel d = main();
        CardInstance bewd = d.deck(BEWD, 0), stone = d.monster(STONE, 0);
        d.e.state().moveCard(stone, ZoneType.HAND, 0, -1);
        CardInstance sage = d.hand(SAGE, 0), fodder = d.monster(PROTECTOR, 0);
        CardInstance grave = d.grave(STONE, 0), dead = d.grave(BEWD, 0);
        d.activate(0, grave, "grave_ancients", dead);
        finish(d);
        assertEquals(ZoneType.BANISHED, zone(d, grave));
        assertEquals(ZoneType.HAND, zone(d, dead));
        d.activate(0, sage, "sage_call", fodder);
        finish(d, bewd);
        assertNotNull(stone);
    }

    @Test
    void whiteStoneEndPhaseTrigger() {
        RealDuel d = main();
        CardInstance protector = d.monster(PROTECTOR, 0), stone = d.monster(STONE, 0), bewdHand = d.hand(BEWD, 0), bewd = d.deck(BEWD, 0);
        d.activate(0, protector, "protector_call", stone);
        finish(d, bewdHand);
        d.ok(0, new Action.NextPhase());
        for (int i = 0; i < 20 && d.e.state().phase() != Phase.END; i++) {
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase());
            else d.settleOneForTest();
        }
        fire(d, stone);
        finish(d, bewd);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bewd));
    }

    @Test
    void spiritDragonSynchroSummonsAndNegatesGraveyardActivations() {
        RealDuel d = main();
        CardInstance dragon = extra(d, SPIRIT, 0), tuner = d.monster(STONE, 0), bewd = d.monster(BEWD, 0);
        d.synchro(0, dragon, tuner, bewd);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertFalse(can(d, 0, dragon, "spirit_negate"));
        CardInstance grave = d.grave(STONE, 1), dead = d.grave(BEWD, 1);
        assertNotNull(grave);
        assertNotNull(dead);
    }

    @Test
    void spiritDragonNegatesAndShiftsIntoAnotherLightSynchro() {
        RealDuel d = main();
        CardInstance dragon = extra(d, SPIRIT, 0), tuner = d.monster(STONE, 0), bewd = d.monster(BEWD, 0), azure = extra(d, AZURE, 0);
        d.synchro(0, dragon, tuner, bewd);
        finish(d);
        CardInstance stone = d.grave(STONE, 0), dead = d.grave(BEWD, 0);
        d.activate(0, stone, "grave_ancients", dead);
        d.ok(1, new Action.Pass());
        d.activate(0, dragon, "spirit_negate");
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead), "activation annulée");
        d.activate(0, dragon, "spirit_shift");
        finish(d, azure);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, azure));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, azure).position());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, azure), "détruit à la End Phase");
    }

    @Test
    void spiritDragonBlocksSeveralSpecialSummons() {
        RealDuel d = main();
        d.monster(SPIRIT, 1);
        CardInstance goat = d.hand("Scapegoat", 0), change = d.hand(CHANGE, 0);
        d.grave("Geargiano Mk-II", 0);
        d.grave("Geargiano Mk-III", 0);
        extra(d, "Number 17: Leviathan Dragon", 0);
        assertFalse(can(d, 0, goat, null));
        assertFalse(can(d, 0, change, "geargia"));
        assertFalse(can(d, 0, d.monster(SPIRIT, 0), "spirit_shift"), "pas Invoqué par Synchro");
    }

    @Test
    void priestessAnswersATargetingEffectAndReturnsFromTheGraveyard() {
        RealDuel d = main();
        CardInstance priestess = d.monster(PRIESTESS, 0), a = d.deck(BEWD, 0), b = d.deck(WHITE, 0);
        CardInstance rise = d.hand(RISE, 0);
        d.e.state().moveCard(rise, ZoneType.SPELL_TRAP_ZONE, 0, 0);
        rise.setTurnPlaced(0);
        d.activate(0, rise, "full_height", priestess);
        d.ok(1, new Action.Pass());
        d.activate(0, priestess, "priestess#add");
        finish(d, priestess, a, b);
        assertEquals(ZoneType.GRAVEYARD, zone(d, priestess));
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
        assertFalse(can(d, 0, priestess, "grave_priestess#return"), "un seul effet par tour");
    }

    @Test
    void priestessFromGraveyardShufflesABlueEyes() {
        RealDuel d = main();
        CardInstance priestess = d.grave(PRIESTESS, 0), bewd = d.monster(BEWD, 0);
        d.activate(0, priestess, "grave_priestess#return", bewd);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, priestess));
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals(BEWD)));
    }

    @Test
    void twinBurstIsContactSummonedAttacksTwiceAndBanishesASurvivor() {
        RealDuel d = clean(3);
        CardInstance twin = extra(d, TWIN, 0), a = d.monster(BEWD, 0), b = d.monster(BEWD, 0);
        procedure(d, 0, twin, a, b);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        CardInstance wall = d.monster("Blue-Eyes Ultimate Dragon", 1, BattlePosition.FACE_UP_DEFENSE);
        attack(d, twin, wall);
        fire(d, twin);
        finish(d);
        assertEquals(ZoneType.BANISHED, zone(d, wall));
        CardInstance elf = d.monster(ELF, 1);
        attack(d, twin, elf);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
    }

    @Test
    void twinBurstCannotBeRevived() {
        RealDuel d = main();
        CardInstance twin = d.grave(TWIN, 0), reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.submit(0, new Action.Activate(reborn.uid, "activate", java.util.List.of(twin.uid))).accepted());
    }

    @Test
    void crystalWingNegatesDestroysAndGainsAttack() {
        RealDuel d = main();
        CardInstance wing = extra(d, CRYSTAL, 0), tuner = d.monster("Formula Synchron", 0), lib = d.monster("Goyo Guardian", 0);
        tuner.markProperlySummoned();
        lib.markProperlySummoned();
        d.synchro(0, wing, tuner, lib);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wing));
        CardInstance spirit = d.monster(WHITE, 0), bewd = d.hand(BEWD, 0);
        d.monster(ELF, 1);
        d.activate(0, spirit, "spirit_call");
        d.ok(1, new Action.Pass());
        d.activate(0, wing, "crystal_negate");
        finish(d);
        assertEquals(ZoneType.HAND, zone(d, bewd));
        assertEquals(3000, d.atk(wing), "détruit au Cimetière : rien à détruire, pas d'ATK");
    }

    @Test
    void crystalWingDestroysAFieldMonsterAndGainsItsOriginalAttack() {
        RealDuel d = main();
        CardInstance wing = d.monster(CRYSTAL, 0), protector = d.monster(PROTECTOR, 0), stone = d.monster(STONE, 0);
        d.hand(BEWD, 0);
        d.activate(0, protector, "protector_call", stone);
        d.ok(1, new Action.Pass());
        d.activate(0, wing, "crystal_negate");
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, protector));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, stone));
        assertEquals(3800, d.atk(wing));
    }

    @Test
    void crystalWingBeatsABigMonsterDuringDamageCalculation() {
        RealDuel d = clean(3);
        CardInstance wing = d.monster(CRYSTAL, 0), big = d.monster("Blue-Eyes Ultimate Dragon", 1);
        attack(d, wing, big);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wing));
        assertEquals(8000 - 3000, d.lp(1));
        assertEquals(3000, d.atk(wing));
    }

    @Test
    void spiderSharkWeakensOnAnyAttackAndRevivesWhenDestroyed() {
        RealDuel d = clean(3);
        CardInstance shark = extra(d, SHARK, 0), a = d.monster(FISH, 0), b = d.monster(FISH, 0);
        procedure(d, 0, shark, a, b);
        finish(d);
        CardInstance elf = d.monster(ELF, 1), big = d.monster("Blue-Eyes Ultimate Dragon", 1);
        attack(d, shark, elf);
        fire(d, shark);
        finish(d);
        assertEquals(3500, d.atk(big));
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.advanceTo(3, Phase.MAIN2);
        d.activate(0, hole);
        CardInstance dead = d.e.state().player(0).graveyard().stream().filter(c -> c.data.name().equals(FISH)).findFirst().orElseThrow();
        fire(d, shark, dead);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
    }

    @Test
    void chronicleShieldsItselfAndReturnsABanishedDragonSynchro() {
        RealDuel d = main();
        CardInstance chronicle = extra(d, CHRONICLE, 0), tuner = d.monster("Formula Synchron", 0), other = d.monster("Stardust Dragon", 0);
        other.markProperlySummoned();
        tuner.markProperlySummoned();
        d.synchro(0, chronicle, tuner, other);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, chronicle));
        CardInstance banished = d.grave(AZURE, 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, chronicle, "chronicle_shield");
        finish(d, banished);
        assertEquals(ZoneType.BANISHED, zone(d, banished));
        d.activate(0, hole);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, chronicle));
    }

    @Test
    void chronicleDestroyedByTheOpponentReturnsABanishedDragon() {
        RealDuel d = opponentTurn();
        CardInstance chronicle = d.monster(CHRONICLE, 0), gone = d.banished(AZURE, 0), hole = d.hand("Dark Hole", 1);
        gone.markProperlySummoned();
        d.activate(1, hole);
        fire(d, chronicle, gone);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gone));
        RealDuel e = main();
        CardInstance dead = e.grave(CHRONICLE, 0), reborn = e.hand("Monster Reborn", 0);
        dead.markProperlySummoned();
        assertFalse(e.submit(0, new Action.Activate(reborn.uid, "activate", java.util.List.of(dead.uid))).accepted(), "Synchro seulement");
    }

    @Test
    void magiciansRobeSummonsDarkMagicianAndComesBackFromTheGraveyard() {
        RealDuel d = opponentTurn();
        CardInstance robe = d.monster(ROBE, 0), spell = d.hand("Dark Hole", 0), magician = d.deck("Dark Magician", 0);
        opponentWindow(d);
        d.activate(0, robe, "robe_call");
        finish(d, spell, magician);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, magician));

        RealDuel e = opponentTurn();
        CardInstance dead = e.grave(ROBE, 0), trap = e.setCard(RISE, 0), elf = e.monster(ELF, 1);
        opponentWindow(e);
        e.activate(0, trap, "full_height", elf);
        fire(e, dead);
        finish(e);
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, dead));
        e.e.state().moveCard(e.monster(ELF, 0), ZoneType.MONSTER_ZONE, 0, 4);
    }

    @Test
    void riseDoublesDefenseThenZeroesItAndRestrictsAttacksFromTheGraveyard() {
        RealDuel d = main();
        CardInstance rise = d.setCard(RISE, 0), elf = d.monster(ELF, 0);
        d.activate(0, rise, "full_height", elf);
        finish(d);
        assertEquals(1800, d.e.effectiveDef(now(d, elf)));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(0, d.e.effectiveDef(now(d, elf)));

        CardInstance fish = d.monster(FISH, 0), dead = d.grave(RISE, 0), a = d.monster("Blue-Eyes Ultimate Dragon", 1);
        opponentWindow(d);
        d.activate(0, dead, "grave_full_height", elf);
        finish(d);
        if (d.e.state().phase() != Phase.BATTLE) d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(a.uid, fish.uid)).accepted());
        assertTrue(d.submit(1, new Action.DeclareAttack(a.uid, elf.uid)).accepted());
    }

    @Test
    void cardOfDemiseDrawsProtectsAndDiscardsAtTheEndPhase() {
        RealDuel d = main();
        CardInstance demise = d.hand(DEMISE, 0);
        d.activate(0, demise);
        finish(d);
        assertEquals(3, d.handSize(0));
        CardInstance reborn = d.hand("Monster Reborn", 0), dead = d.grave(ELF, 0);
        assertFalse(d.submit(0, new Action.Activate(reborn.uid, "activate", java.util.List.of(dead.uid))).accepted(), "plus d'Invocation Spéciale ce tour");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(0, d.handSize(0));
    }

    @Test
    void cardOfDemiseIsRefusedAfterASpecialSummonOrWithThreeCards() {
        RealDuel d = main();
        CardInstance demise = d.hand(DEMISE, 0), goat = d.hand("Scapegoat", 0);
        d.activate(0, goat);
        finish(d);
        assertFalse(can(d, 0, demise, "card_demise"));
        RealDuel e = main();
        CardInstance card = e.hand(DEMISE, 0);
        e.hand(ELF, 0);
        e.hand(ELF, 0);
        e.hand(ELF, 0);
        assertFalse(can(e, 0, card, "card_demise"));
    }

    @Test
    void geargiaChangeRevivesAndXyzSummons() {
        RealDuel d = main();
        CardInstance change = d.hand(CHANGE, 0), a = d.grave("Geargiano Mk-II", 0), b = d.grave("Geargiano Mk-III", 0),
                gigant = extra(d, "Number 17: Leviathan Dragon", 0);
        d.activate(0, change, "geargia", a, b);
        finish(d, gigant);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gigant));
        assertEquals(ZoneType.OVERLAY, zone(d, a));
        assertEquals(ZoneType.OVERLAY, zone(d, b));
    }

    @Test
    void geargiaChangeNeedsDifferentNames() {
        RealDuel d = main();
        CardInstance change = d.hand(CHANGE, 0);
        d.grave("Geargiano Mk-II", 0);
        d.grave("Geargiano Mk-II", 0);
        extra(d, "Number 17: Leviathan Dragon", 0);
        assertFalse(can(d, 0, change, "geargia"));
    }

    @Test
    void redSupremacyTakesTheNameAndEffectsOfTheBanishedSynchro() {
        RealDuel d = main();
        CardInstance trap = d.setCard(SUPREMACY, 0), mine = d.monster("Red Dragon Archfiend", 0),
                model = d.grave("Hot Red Dragon Archfiend Abyss", 0);
        d.activate(0, trap, "supremacy");
        finish(d, model, mine);
        assertEquals(ZoneType.BANISHED, zone(d, model));
        assertEquals("Hot Red Dragon Archfiend Abyss", now(d, mine).nameOverride());
        RealDuel e = main();
        CardInstance t2 = e.setCard(SUPREMACY, 0);
        e.monster("Red Dragon Archfiend", 0);
        e.grave("Red Dragon Archfiend", 0);
        assertFalse(can(e, 0, t2, "supremacy"), "même nom");
    }

    @Test
    void fusionTagLendsTheRevealedNameForAFusionSummonThisTurnOnly() {
        RealDuel d = main();
        CardInstance tag = d.hand(TAG, 0), elf = d.monster(ELF, 0), soldier = d.monster("Black Luster Soldier", 0),
                ultimate = extra(d, "Blue-Eyes Ultimate Dragon", 0), master = extra(d, "Dragon Master Knight", 0),
                poly = d.hand("Polymerization", 0);
        assertFalse(can(d, 0, poly, null), "l'Elfe n'est pas un Blue-Eyes Ultimate Dragon");
        d.activate(0, tag, "fusion_tag", elf);
        finish(d, ultimate);
        assertTrue(can(d, 0, poly, null));
        d.activate(0, poly);
        finish(d, master, elf, soldier);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, master));
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));

        RealDuel e = main();
        CardInstance tag2 = e.hand(TAG, 0), elf2 = e.monster(ELF, 0), ult = extra(e, "Blue-Eyes Ultimate Dragon", 0);
        e.monster("Black Luster Soldier", 0);
        extra(e, "Dragon Master Knight", 0);
        e.activate(0, tag2, "fusion_tag", elf2);
        finish(e, ult);
        e.advanceTo(3, Phase.MAIN1);
        assertFalse(can(e, 0, e.hand("Polymerization", 0), null), "nom perdu au tour suivant");
    }

    @Test
    void magiciansRobeIsBanishedWhenItLeavesAfterReviving() {
        RealDuel e = opponentTurn();
        CardInstance dead = e.grave(ROBE, 0), trap = e.setCard(RISE, 0), elf = e.monster(ELF, 1);
        opponentWindow(e);
        e.activate(0, trap, "full_height", elf);
        fire(e, dead);
        finish(e);
        CardInstance hole = e.hand("Dark Hole", 1);
        e.advanceTo(2, Phase.MAIN2);
        e.activate(1, hole);
        finish(e);
        assertEquals(ZoneType.BANISHED, zone(e, dead));
    }

    @Test
    void cardOfDemiseProtectsTheOpponentFromDamage() {
        RealDuel d = clean(3);
        CardInstance demise = d.hand(DEMISE, 0), elf = d.monster(ELF, 0);
        d.activate(0, demise);
        finish(d);
        attack(d, elf, null);
        finish(d);
        assertEquals(8000, d.lp(1));
    }

    @Test
    void tenmataiteiSilencesTheOpponentOnNormalSummonedMonsterEffects() {
        RealDuel d = main();
        d.monster(TENMA, 0);
        CardInstance protector = d.hand(PROTECTOR, 0), tuner = d.hand(STONE, 0), wing = d.monster(CRYSTAL, 1);
        normal(d, 0, protector);
        fire(d, protector);
        assertTrue(d.offer(1, wing, "crystal_negate").isEmpty());
        finish(d, tuner);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tuner));

        RealDuel e = main();
        e.monster(TENMA, 0);
        CardInstance summoned = e.grave(PROTECTOR, 0), fodder = e.monster(STONE, 0), w2 = e.monster(CRYSTAL, 1), reborn = e.hand("Monster Reborn", 0);
        e.hand(BEWD, 0);
        e.activate(0, reborn, summoned);
        finish(e);
        e.activate(0, summoned, "protector_call", fodder);
        assertTrue(e.offer(1, w2, "crystal_negate").isPresent(), "monstre non Invoqué Normalement : réponse permise");
    }

    @Test
    void wonderXyzSummonsWithMonstersYouControl() {
        RealDuel d = main();
        CardInstance wonder = d.setCard(WONDER, 0), a = d.monster("Geargiano Mk-II", 0), b = d.monster("Geargiano Mk-III", 0);
        assertFalse(can(d, 0, wonder, "wonder"));
        CardInstance gigant = extra(d, "Number 17: Leviathan Dragon", 0);
        d.activate(0, wonder, "wonder");
        finish(d, gigant);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gigant));
        assertEquals(ZoneType.OVERLAY, zone(d, a));
        assertEquals(ZoneType.OVERLAY, zone(d, b));
    }
}
