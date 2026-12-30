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

/** Duelist Alliance, lot H : un test de comportement par carte, et les cas limites. */
class DueaHTest {
    private static final String BLS = "Black Luster Soldier - Envoy of the Evening Twilight";

    // ------------------------------------------------------------ Black Luster Soldier

    @Test
    void eveningTwilightNeedsEqualLightAndDarkAndBanishesAllOfOne() {
        RealDuel d = turn(3);
        CardInstance bls = d.hand(BLS, 0);
        CardInstance l = d.grave("Mystical Elf", 0), dk = d.grave("Summoned Skull", 0), dk2 = d.grave("Dark Magician", 0);
        assertFalse(tryProcedure(d, 0, bls, l), "2 TÉNÈBRES pour 1 LUMIÈRE : impossible");
        d.grave("Blue-Eyes White Dragon", 0);
        procedure(d, 0, bls, dk, dk2);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bls));
        assertEquals(ZoneType.BANISHED, zone(d, dk2));
        assertEquals(ZoneType.GRAVEYARD, zone(d, l));
    }

    @Test
    void eveningTwilightLightEffectBanishesAMonsterAndSkipsBattlePhase() {
        RealDuel d = turn(3);
        CardInstance bls = d.hand(BLS, 0);
        CardInstance l = d.grave("Mystical Elf", 0);
        d.grave("Summoned Skull", 0);
        CardInstance victim = d.monster("Celtic Guardian", 1);
        procedure(d, 0, bls, l);
        fire(d, bls, victim);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, victim));
        assertFalse(d.submit(0, new Action.NextPhase()).accepted() && d.e.state().phase() == Phase.BATTLE, "pas de Battle Phase");
    }

    @Test
    void eveningTwilightDarkEffectBanishesARandomHandCardUntilTheOpponentsEndPhase() {
        RealDuel d = turn(3);
        CardInstance bls = d.hand(BLS, 0);
        d.grave("Mystical Elf", 0);
        CardInstance dk = d.grave("Summoned Skull", 0);
        CardInstance held = d.hand("Celtic Guardian", 1);
        int before = d.handSize(1);
        procedure(d, 0, bls, dk);
        fire(d, bls);
        d.passAll();
        assertEquals(before - 1, d.handSize(1));
        CardInstance gone = d.where(1, ZoneType.BANISHED, c -> true).getFirst();
        assertFalse(gone.isFaceUp(), "face verso");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, gone));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, gone));
    }

    // ------------------------------------------------------------ Saffira / Hymn of Light

    @Test
    void saffiraRitualThenEndPhaseEffect() {
        RealDuel d = turn(3);
        CardInstance hymn = d.hand("Hymn of Light", 0), saffira = d.hand("Saffira, Queen of Dragons", 0);
        CardInstance big = d.hand("Summoned Skull", 0);
        d.hand("Celtic Guardian", 1);
        d.activate(0, hymn);
        pick(d, saffira);
        pick(d, big);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, saffira));
        d.toTrigger(saffira);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(saffira.uid, t.trigger().effectKey(), List.of()));
        assertTrue(d.decision() instanceof PendingDecision.SelectCards, "choix de l'effet");
        d.ok(0, new Action.Select(List.of(1)));
        d.settle();
        assertEquals(1, d.graveSize(1), "1 carte adverse défaussée au hasard");
    }

    @Test
    void saffiraTriggersWhenALightMonsterGoesFromDeckToGraveyard() {
        RealDuel d = turn(3);
        CardInstance saffira = d.summonedMonster("Saffira, Queen of Dragons", 0);
        CardInstance light = d.deck("Mystical Elf", 0);
        CardInstance foolish = d.hand("Foolish Burial", 0);
        d.activate(0, foolish);
        d.passThenPick(light);
        d.toTrigger(saffira);
    }

    @Test
    void saffiraStaysQuietWithoutCondition() {
        RealDuel d = turn(3);
        CardInstance saffira = d.summonedMonster("Saffira, Queen of Dragons", 0);
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.offer(0, saffira).isEmpty());
    }

    @Test
    void hymnOfLightIsBanishedInsteadOfDestroyingARitualMonster() {
        RealDuel d = turn(3);
        CardInstance saffira = d.summonedMonster("Saffira, Queen of Dragons", 0);
        CardInstance hymn = d.grave("Hymn of Light", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passThenPick(hymn);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, saffira));
        assertEquals(ZoneType.BANISHED, zone(d, hymn));
    }

    @Test
    void oneHymnSavesEveryRitualMonsterDestroyedTogether() {
        RealDuel d = turn(3);
        CardInstance a = d.summonedMonster("Saffira, Queen of Dragons", 0), b = d.summonedMonster("Saffira, Queen of Dragons", 0);
        CardInstance other = d.monster("Celtic Guardian", 0);
        CardInstance hymn = d.grave("Hymn of Light", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passThenPick(hymn);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void hymnOfLightCanBeDeclinedAndProtectsBattle() {
        RealDuel d = turn(3);
        CardInstance saffira = d.summonedMonster("Saffira, Queen of Dragons", 1);
        CardInstance hymn = d.grave("Hymn of Light", 1);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 0);
        attack(d, big, saffira);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++)
            d.ok(((PendingDecision.RespondWindow) d.decision()).player(), new Action.Pass());
        d.ok(1, new Action.Select(List.of(hymn.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, saffira));
        assertEquals(ZoneType.BANISHED, zone(d, hymn));
    }

    // ------------------------------------------------------------ Exchange of Night and Day

    @Test
    void exchangeSwapsAWarriorForTheOtherAttributeWithTheSameLevelOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Exchange of Night and Day", 0);
        CardInstance light = d.hand("Celtic Guardian", 0);          // TERRE : pas un Guerrier LUMIÈRE
        CardInstance sent = d.hand("Gaia, the Mid-Knight Sun", 0);   // LUMIÈRE Guerrier Niveau 4
        CardInstance found = d.deck("Dark Grepher", 0);              // TÉNÈBRES Guerrier Niveau 4
        d.activate(0, trap, "exchange#activate");
        d.passThenPick(sent, found);
        assertEquals(ZoneType.GRAVEYARD, zone(d, sent));
        assertEquals(ZoneType.HAND, zone(d, found));
        assertTrue(d.offer(0, trap).isEmpty(), "une fois par tour");
        assertEquals(ZoneType.HAND, zone(d, light));
    }

    @Test
    void exchangeUsedOnActivationBlocksTheFieldEffectEvenWithAnotherPair() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Exchange of Night and Day", 0);
        CardInstance sent = d.hand("Gaia, the Mid-Knight Sun", 0), other = d.hand("Dark Grepher", 0);
        CardInstance found = d.deck("Dark Grepher", 0);
        d.deck("Gaia, the Mid-Knight Sun", 0);
        d.activate(0, trap, "exchange#activate");
        pick(d, sent);
        pick(d, found);
        d.settle();
        assertTrue(d.offer(0, trap).isEmpty());
        assertEquals(ZoneType.HAND, zone(d, other));
    }

    @Test
    void eveningTwilightEffectIsNotOfferedInMainPhaseTwo() {
        RealDuel d = turn(3);
        CardInstance bls = d.hand(BLS, 0);
        CardInstance l = d.grave("Mystical Elf", 0);
        d.grave("Summoned Skull", 0);
        d.monster("Celtic Guardian", 1);
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.passAll();
        procedure(d, 0, bls, l);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bls));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, d.onField(1, "Celtic Guardian")));
    }

    // ------------------------------------------------------------ Gaia, the Mid-Knight Sun

    @Test
    void midKnightSunSearchesAndWeakens() {
        RealDuel d = turn(3);
        CardInstance gaia = d.monster("Gaia, the Mid-Knight Sun", 0);
        CardInstance tribute = d.monster("Mystical Elf", 0);
        CardInstance found = d.deck("Dark Grepher", 0);
        CardInstance dk = d.grave("Summoned Skull", 0);
        CardInstance victim = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, gaia, "mid_search");
        pick(d, tribute);
        pick(d, found);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, tribute));
        assertTrue(zone(d, found) == ZoneType.HAND || zone(d, found) == ZoneType.GRAVEYARD);
        d.activate(0, gaia, "mid_weaken", victim);
        d.passThenPick(dk);
        d.settle();
        assertEquals(2500, d.atk(victim));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2500, d.atk(victim), "jusqu'à la fin du tour adverse");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(3000, d.atk(victim));
    }

    // ------------------------------------------------------------ Breaker the Dark Magical Warrior

    @Test
    void darkBreakerGetsTwoCountersOnNormalSummonAndBreaksOneBackrow() {
        RealDuel d = turn(3);
        CardInstance breaker = d.hand("Breaker the Dark Magical Warrior", 0);
        CardInstance a = d.monster("Celtic Guardian", 0), back = d.setCard("Mirror Force", 1);
        normal(d, 0, breaker, a);
        d.settle();
        assertEquals(2400, d.atk(breaker));
        d.activate(0, breaker, back);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, back));
        assertEquals(2000, d.atk(breaker));
        assertTrue(d.offer(0, breaker).isEmpty(), "une fois par tour");
    }

    // ------------------------------------------------------------ Dogu

    @Test
    void doguSearchesAMonsterWithAnUnusedLevelInTheEndPhase() {
        RealDuel d = turn(4);                                        // tour adverse : le joueur 1 détruit
        CardInstance dogu = d.monster("Dogu", 0);
        CardInstance elf = d.deck("Mystical Elf", 0);                // Niveau 4 : pris par Dogu au Cimetière
        CardInstance wanted = d.deck("Summoned Skull", 0);           // Niveau 6
        CardInstance fissure = d.hand("Fissure", 1);
        d.activate(1, fissure);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dogu));
        d.toTrigger(dogu);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(dogu.uid, t.trigger().effectKey(), List.of()));
        d.passThenPick(wanted);
        assertEquals(ZoneType.HAND, zone(d, wanted));
        assertEquals(ZoneType.DECK, zone(d, elf));
    }

    @Test
    void doguDoesNothingWhenDestroyedByItsOwner() {
        RealDuel d = turn(3);
        CardInstance dogu = d.monster("Dogu", 0);
        d.deck("Summoned Skull", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, dogu));
        assertEquals(0, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Summoned Skull")).size());
    }

    // ------------------------------------------------------------ Artifact Chakram

    @Test
    void chakramComesFromHandWhenABackrowWouldBeDestroyed() {
        RealDuel d = turn(4);
        CardInstance chakram = d.hand("Artifact Chakram", 0);
        CardInstance saved = d.setCard("Mirror Force", 0), target = d.setCard("Trap Hole", 0);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        d.activate(1, mst, target);
        d.activate(0, chakram);
        pick(d, saved);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, saved));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, chakram));
    }

    @Test
    void chakramSetAsASpellReturnsWhenDestroyedOnTheOpponentsTurn() {
        RealDuel d = turn(4);
        CardInstance chakram = d.setCard("Artifact Chakram", 0);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), chakram);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, chakram));
    }

    @Test
    void chakramStaysInHandAgainstAMonsterEffectOnly() {
        RealDuel d = turn(4);
        CardInstance chakram = d.hand("Artifact Chakram", 0);
        d.setCard("Mirror Force", 0);
        d.monster("Celtic Guardian", 0);
        d.activate(1, d.hand("Fissure", 1));
        assertTrue(d.offer(0, chakram).isEmpty());
    }

    // ------------------------------------------------------------ Ascension Sky Dragon

    @Test
    void ascensionSkyDragonGainsAtkAndRevivesItsMaterialsNegated() {
        RealDuel d = turn(3);
        CardInstance asd = extra(d, "Ascension Sky Dragon", 0);
        CardInstance tuner = d.monster("Junk Synchron", 0), big = d.monster("Dark Magician", 0);
        d.hand("Kuriboh", 0);
        d.hand("Kuriboh", 0);
        int cards = d.handSize(0);
        d.synchro(0, asd, tuner, big);
        d.settle();
        assertEquals(800 * cards, d.atk(asd));
        d.endTurn();
        d.activate(1, d.hand("Raigeki", 1));
        d.passAll();
        d.toTrigger(asd);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(asd.uid, t.trigger().effectKey(), List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tuner));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
    }

    // ------------------------------------------------------------ Samsara, Dragon of Rebirth

    @Test
    void samsaraRevivesAMonsterFromEitherGraveyardWhenDestroyedByTheOpponent() {
        RealDuel d = turn(4);
        CardInstance samsara = d.summonedMonster("Samsara, Dragon of Rebirth", 0);
        CardInstance theirs = d.grave("Blue-Eyes White Dragon", 1);
        d.activate(1, d.hand("Raigeki", 1));
        d.passAll();
        fire(d, samsara, theirs);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, theirs));
        assertEquals(0, now(d, theirs).controller());
    }

    @Test
    void samsaraDoesNothingWhenItsOwnerDestroysIt() {
        RealDuel d = turn(3);
        d.summonedMonster("Samsara, Dragon of Rebirth", 0);
        d.grave("Blue-Eyes White Dragon", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(0, d.where(0, ZoneType.MONSTER_ZONE, c -> true).size());
    }

    @Test
    void samsaraTriggersWhenDestroyedByBattle() {
        RealDuel d = turn(3);
        CardInstance samsara = d.summonedMonster("Samsara, Dragon of Rebirth", 1);
        samsara.setPosition(ATK);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance mine = d.grave("Summoned Skull", 1);
        attack(d, big, samsara);
        fire(d, samsara, mine);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
    }

    // ------------------------------------------------------------ Magical Spring

    @Test
    void magicalSpringDrawsDiscardsAndProtectsTheOpponentsBackrow() {
        RealDuel d = turn(3);
        CardInstance spring = d.hand("Magical Spring", 0);
        CardInstance foe = d.setCard("Trap Hole", 1);
        foe.setFaceUp(true);
        for (int i = 0; i < 4; i++) d.deck("Kuriboh", 0);
        int before = d.handSize(0);
        d.activate(0, spring);
        d.passAll();
        d.settle();
        assertEquals(before - 1, d.handSize(0), "pioche 1, défausse 1 (Magical Spring compte)");
        d.activate(0, d.hand("Mystical Space Typhoon", 0), foe);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, foe), "indestructible");
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), foe);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "la protection est finie");
    }

    @Test
    void magicalSpringNeedsAFaceUpOpponentSpellTrap() {
        RealDuel d = turn(3);
        CardInstance spring = d.hand("Magical Spring", 0);
        d.setCard("Trap Hole", 1);
        assertTrue(d.offer(0, spring).isEmpty());
    }

    // ------------------------------------------------------------ Card Advance

    @Test
    void cardAdvanceReordersTheTopAndAllowsOneExtraTributeSummon() {
        RealDuel d = turn(3);
        CardInstance advance = d.hand("Card Advance", 0);
        CardInstance small = d.hand("Celtic Guardian", 0), small2 = d.hand("Mystical Elf", 0), big = d.hand("Summoned Skull", 0);
        normal(d, 0, small);
        d.settle();
        d.activate(0, advance);
        d.passAll();
        CardInstance first = d.e.state().player(0).deck().get(0), second = d.e.state().player(0).deck().get(1);
        option(d, 1);                          // regarder 2 cartes
        pick(d, second, first);
        d.settle();
        List<CardInstance> deck = d.e.state().player(0).deck();
        assertEquals(second.uid, deck.get(0).uid);
        assertFalse(tryNormal(d, 0, small2), "seulement par Sacrifice");
        normal(d, 0, big, small);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
        d.settle();
        assertTrue(d.offer(0, d.hand("Card Advance", 0)).isEmpty(), "une fois par tour");
    }

    // ------------------------------------------------------------ Typhoon

    @Test
    void typhoonDestroysFaceUpBackrowAndCanComeFromHand() {
        RealDuel d = turn(3);
        CardInstance typhoon = d.hand("Typhoon", 0);
        CardInstance a = d.setCard("Trap Hole", 1), b = d.setCard("Mirror Force", 1);
        a.setFaceUp(true);
        d.activate(0, typhoon, a);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
    }

    @Test
    void typhoonCannotComeFromHandIfYouControlASpellTrap() {
        RealDuel d = turn(3);
        CardInstance typhoon = d.hand("Typhoon", 0);
        d.setCard("Mirror Force", 0);
        CardInstance a = d.setCard("Trap Hole", 1);
        d.setCard("Trap Hole", 1);
        a.setFaceUp(true);
        assertTrue(d.offer(0, typhoon).isEmpty());
    }

    // ------------------------------------------------------------ Bashing Shield

    @Test
    void bashingShieldOnlyOnNormalSummonedMonstersAndStopsBattleDamage() {
        RealDuel d = turn(3);
        CardInstance shield = d.hand("Bashing Shield", 0);
        CardInstance special = d.monster("Summoned Skull", 0);
        CardInstance elf = d.hand("Mystical Elf", 0);
        normal(d, 0, elf);
        d.settle();
        var offer = d.offer(0, shield).orElseThrow();
        assertEquals(List.of(elf.uid), offer.targetCandidates());
        d.activate(0, shield, elf);
        d.settle();
        assertEquals(1800, d.atk(elf));
        CardInstance wall = d.monster("Blue-Eyes White Dragon", 1);
        int lp = d.lp(0);
        attack(d, elf, wall);
        d.settle();
        assertEquals(lp, d.lp(0), "aucun dommage de combat");
    }

    // ------------------------------------------------------------ Quantum Cat

    @Test
    void quantumCatDeclaresTypeAndAttributeAndBecomesANormalMonster() {
        RealDuel d = turn(3);
        CardInstance cat = d.setCard("Quantum Cat", 0);
        d.activate(0, cat);
        d.ok(0, new Action.Select(List.of(com.ygocraft.engine.card.MonsterRace.DRAGON.ordinal())));
        d.ok(0, new Action.Select(List.of(com.ygocraft.engine.card.Attribute.FIRE.ordinal())));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cat));
        assertEquals(2200, d.e.effectiveDef(now(d, cat)));
    }

    // ------------------------------------------------------------ Ghosts From the Past

    @Test
    void ghostsFromThePastZeroesAttackUntilEndOfTurn() {
        RealDuel d = turn(3);
        CardInstance ghosts = d.setCard("Ghosts From the Past", 0);
        CardInstance g1 = d.grave("Kuriboh", 0), g2 = d.grave("Mystical Elf", 0);
        CardInstance victim = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, ghosts, victim);
        d.passThenPick(g1, g2);
        d.settle();
        assertEquals(0, d.atk(victim));
        assertEquals(ZoneType.BANISHED, zone(d, g1));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(3000, d.atk(victim));
    }

    // ------------------------------------------------------------ Spirit Elimination / destructions de masse

    @Test
    void underSpiritEliminationTheFieldMonstersAreBanishedInstead() {
        RealDuel d = turn(3);
        CardInstance bls = d.hand(BLS, 0);
        d.grave("Mystical Elf", 0);
        d.grave("Summoned Skull", 0);
        CardInstance dk = d.monster("Dark Magician", 0), dk2 = d.monster("Dark Grepher", 0), light = d.monster("Mystical Elf", 0);
        CardInstance victim = d.monster("Celtic Guardian", 1);
        d.activate(0, d.hand("Spirit Elimination", 0));
        d.passAll();
        procedure(d, 0, bls, dk, dk2);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bls));
        assertEquals(ZoneType.BANISHED, zone(d, dk2));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, light));
        assertEquals(2, d.where(0, ZoneType.GRAVEYARD, c -> c.data.isMonster()).size(), "le Cimetière reste");
        d.toTrigger(bls);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals("twilight_dark", t.trigger().effectKey());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, victim));
    }

    @Test
    void underSpiritEliminationThereMustBeAsManyFieldMonstersAsInTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance bls = d.hand(BLS, 0);
        d.grave("Mystical Elf", 0);
        d.grave("Celtic Guardian", 0);
        d.grave("Mystical Elf", 0);
        d.grave("Summoned Skull", 0);
        d.grave("Dark Magician", 0);
        CardInstance dk = d.monster("Dark Magician", 0);
        d.activate(0, d.hand("Spirit Elimination", 0));
        d.passAll();
        assertFalse(tryProcedure(d, 0, bls, dk), "1 monstre pour 2 au Cimetière");
    }

    @Test
    void chakramIgnoresADestructionOfFaceUpCardsWhenYoursAreSet() {
        RealDuel d = turn(4);
        CardInstance chakram = d.hand("Artifact Chakram", 0);
        d.setCard("Mirror Force", 0);
        d.hand("Kuriboh", 1);
        d.activate(1, d.hand("Malice Dispersion", 1));
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards x; i++)
            d.ok(x.player(), new Action.Select(x.candidates().subList(0, x.min())));
        assertTrue(d.offer(0, chakram).isEmpty(), "Pièges Continus face recto seulement");
    }

    @Test
    void chakramAnswersDeltaCrowWhichDestroysSetCards() {
        RealDuel d = turn(4);
        CardInstance chakram = d.hand("Artifact Chakram", 0);
        d.setCard("Mirror Force", 0);
        d.monster("Blackwing - Shura the Blue Flame", 1);
        d.activate(1, d.setCard("Delta Crow - Anti Reverse", 1));
        assertTrue(d.offer(0, chakram).isPresent());
    }
}
