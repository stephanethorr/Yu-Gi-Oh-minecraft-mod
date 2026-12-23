package com.ygocraft.core;

import com.ygocraft.core.duel.BotDifficulty;
import com.ygocraft.core.duel.DuelBot;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Invocation Synchro (règles du moteur) et les cartes de 5DS1. */
class SynchroTest {
    private static RealDuel main() { return SpecialBatchATest.main(); }

    private static CardInstance extra(RealDuel d, String name) { return d.e.state().createCard(RealDuel.card(name), 0, ZoneType.EXTRA_DECK); }

    private static Action.ProcedureSummon summonOf(CardInstance synchro, CardInstance... mats) {
        return new Action.ProcedureSummon(synchro.uid, Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE);
    }

    /** Synchro Invoqué en Attaque (fenêtre de réponse encore ouverte : {@code settle} ensuite). */
    private static void synchro(RealDuel d, CardInstance s, CardInstance... mats) {
        d.ok(0, summonOf(s, mats));
        d.ok(0, new Action.Select(List.of(0)));
    }

    private static void refused(RealDuel d, CardInstance s, CardInstance... mats) {
        assertFalse(d.submit(0, summonOf(s, mats)).accepted());
    }

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    @Test
    void synchroSummonSendsMaterialsAndCountsAsSynchro() {
        RealDuel d = main();
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth");
        CardInstance tuner = d.monster("Frequency Magician", 0), beaver = d.monster("Beaver Warrior", 0);
        synchro(d, gaia, tuner, beaver);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gaia));
        assertEquals(ZoneType.GRAVEYARD, zone(d, tuner));
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver));
        assertTrue(d.events(DuelEvent.Summoned.class).stream().anyMatch(s -> s.type() == SummonType.SYNCHRO));
        assertTrue(d.e.state().card(gaia.uid).properlySummoned());
    }

    @Test
    void materialsMustBeOneTunerPlusNonTunersWithTheExactLevel() {
        RealDuel d = main();
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth");
        CardInstance tuner = d.monster("Frequency Magician", 0), beaver = d.monster("Beaver Warrior", 0),
                water = d.monster("Water Spirit", 0), tune = d.monster("Tune Warrior", 0);
        refused(d, gaia, tuner);                                 // 1 seul matériel
        refused(d, gaia, beaver, beaver);                        // doublon
        refused(d, gaia, tuner, water, tune);                    // 3 Syntoniseurs
        refused(d, gaia, tune, water);                           // 2 Syntoniseurs
        refused(d, gaia, water, beaver);                         // somme 5
        d.ok(0, summonOf(gaia, tuner, beaver));                  // 2 + 4 = 6
    }

    @Test
    void faceDownAndOpponentMonstersAreNotMaterials() {
        RealDuel d = main();
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth");
        CardInstance tuner = d.monster("Frequency Magician", 0);
        refused(d, gaia, tuner, d.monster("Beaver Warrior", 0, BattlePosition.FACE_DOWN_DEFENSE));
        refused(d, gaia, tuner, d.monster("Beaver Warrior", 1));
    }

    @Test
    void onlyInYourOpenMainPhase() {
        RealDuel d = new RealDuel();
        d.toBattle(3);
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth");
        refused(d, gaia, d.monster("Frequency Magician", 0), d.monster("Beaver Warrior", 0));
        assertTrue(d.e.synchroOptions(0).isEmpty());
    }

    @Test
    void junkWarriorNeedsJunkSynchronAndGainsTheAtkOfSmallMonsters() {
        RealDuel d = main();
        CardInstance warrior = extra(d, "Junk Warrior");
        CardInstance speed = d.monster("Speed Warrior", 0);
        refused(d, warrior, d.monster("Tune Warrior", 0), speed);       // 3 + 2 mais pas Junk Synchron
        CardInstance junk = d.monster("Junk Synchron", 0), chick = d.monster("Sonic Chick", 0);
        synchro(d, warrior, junk, speed);
        d.settle();
        assertEquals(2300 + 300, d.atk(warrior));                       // Sonic Chick (Niveau 1, 300 ATK) reste
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, chick));
    }

    @Test
    void solemnJudgmentCanStillNegateASynchroWithAMandatoryTrigger() {
        RealDuel d = main();
        CardInstance warrior = extra(d, "Junk Warrior");
        CardInstance junk = d.monster("Junk Synchron", 0), speed = d.monster("Speed Warrior", 0);
        d.monster("Sonic Chick", 0);
        CardInstance solemn = d.setCard("Solemn Judgment", 1);
        synchro(d, warrior, junk, speed);
        d.activate(1, solemn);                                          // avant le déclencheur de Junk Warrior
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, warrior));
        assertEquals(4000, d.lp(1));
    }

    @Test
    void theTriggerWaitsAndResolvesWhenTheSummonIsNotNegated() {
        RealDuel d = main();
        CardInstance warrior = extra(d, "Junk Warrior");
        CardInstance junk = d.monster("Junk Synchron", 0), speed = d.monster("Speed Warrior", 0);
        d.monster("Sonic Chick", 0);
        d.setCard("Solemn Judgment", 1);
        synchro(d, warrior, junk, speed);
        d.passAll();                                                    // Solemn passe
        d.settle();
        assertEquals(2300 + 300, d.atk(warrior));
    }

    @Test
    void aTokenCanBeAMaterialAndDisappears() {
        RealDuel d = main();
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth");
        CardData sheep = CardData.monster(9_999_001L, "Token", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH,
                MonsterRace.BEAST, 4, 0, 0), "");
        CardInstance token = d.e.state().createToken(sheep, 0, d.e.state().player(0).freeMonsterZone());
        token.setPosition(BattlePosition.FACE_UP_ATTACK);
        synchro(d, gaia, d.monster("Frequency Magician", 0), token);
        d.settle();
        assertTrue(d.e.state().player(0).graveyard().stream().noneMatch(c -> c.uid == token.uid));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gaia));
    }

    @Test
    void synchroBoostRaisesTheLevel() {
        RealDuel d = main();
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth");
        CardInstance tune = d.monster("Tune Warrior", 0), speed = d.monster("Speed Warrior", 0);
        refused(d, gaia, tune, speed);                                  // 3 + 2
        d.activate(0, d.hand("Synchro Boost", 0), speed);
        d.settle();
        assertEquals(3, d.e.effectiveLevel(speed));
        d.ok(0, summonOf(gaia, tune, speed));
    }

    @Test
    void miniaturizeLowersLevelAndAtkAndLeavesWithItsMonster() {
        RealDuel d = main();
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth");
        CardInstance tune = d.monster("Tune Warrior", 0), beaver = d.monster("Beaver Warrior", 0);
        CardInstance mini = d.setCard("Miniaturize", 0);
        d.activate(0, mini, beaver);
        d.settle();
        assertEquals(3, d.e.effectiveLevel(beaver));
        assertEquals(200, d.atk(beaver));
        synchro(d, gaia, tune, beaver);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mini));
    }

    @Test
    void worksWithAFullFieldAndTheDefencePosition() {
        RealDuel d = main();
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth");
        CardInstance tuner = d.monster("Frequency Magician", 0), beaver = d.monster("Beaver Warrior", 0);
        for (int i = 0; i < 3; i++) d.monster("Beaver Warrior", 0);
        d.ok(0, summonOf(gaia, tuner, beaver));
        d.ok(0, new Action.Select(List.of(1)));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(gaia.uid).position());
    }

    @Test
    void aNegatedSynchroSummonCannotBeRevived() {
        RealDuel d = main();
        CardInstance warrior = extra(d, "Gaia Knight, the Force of Earth");
        CardInstance judgment = d.setCard("Solemn Judgment", 1);
        synchro(d, warrior, d.monster("Frequency Magician", 0), d.monster("Beaver Warrior", 0));
        d.untilOffered(1, judgment);
        d.activate(1, judgment);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, warrior));
        assertFalse(d.e.state().card(warrior.uid).properlySummoned());
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(warrior.uid)).orElse(false));
    }

    @Test
    void aProperlySummonedSynchroCanBeRevivedButNotOneDroppedInTheGraveyard() {
        RealDuel d = main();
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth"), dropped = d.grave("Gaia Knight, the Force of Earth", 0);
        synchro(d, gaia, d.monster("Frequency Magician", 0), d.monster("Beaver Warrior", 0));
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        var offer = d.offer(0, reborn).orElseThrow();
        assertTrue(offer.targetCandidates().contains(gaia.uid));
        assertFalse(offer.targetCandidates().contains(dropped.uid));
    }

    @Test
    void returningToTheExtraDeckForgetsTheProperSummon() {
        RealDuel d = main();
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth");
        synchro(d, gaia, d.monster("Frequency Magician", 0), d.monster("Beaver Warrior", 0));
        d.settle();
        d.e.state().moveCard(d.e.state().card(gaia.uid), ZoneType.EXTRA_DECK, 0, -1);
        assertFalse(d.e.state().card(gaia.uid).properlySummoned());
    }

    @Test
    void theOpponentNeverSeesTheExtraDeck() {
        RealDuel d = main();
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth");
        assertTrue(d.e.viewFor(1).cards().stream().filter(c -> c.uid() == gaia.uid).allMatch(c -> c.hidden() && c.cardId() == 0));
    }

    @Test
    void botsSynchroSummon() {
        RealDuel d = main();
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth");
        d.monster("Frequency Magician", 0);
        d.monster("Beaver Warrior", 0);
        for (BotDifficulty level : BotDifficulty.values()) {
            Action a = new DuelBot(level, 1).choose(d.e, 0);
            assertEquals(gaia.uid, assertInstanceOf(Action.ProcedureSummon.class, a, level.name()).extraUid());
        }
    }

    // ------------------------------------------------------------------ cartes de 5DS1

    @Test
    void junkSynchronRevivesALevel2InDefenceWithEffectsNegated() {
        RealDuel d = main();
        CardInstance junk = d.hand("Junk Synchron", 0), speed = d.grave("Speed Warrior", 0), beaver = d.grave("Beaver Warrior", 0);
        d.ok(0, new Action.NormalSummon(junk.uid, List.of()));
        PgdBatchDTest.fire(d, junk, "revive", speed);
        d.settle();
        CardInstance back = d.e.state().card(speed.uid);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, back.position());
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver));
        CardInstance gaiaLess = extra(d, "Junk Warrior");
        synchro(d, gaiaLess, junk, back);                              // 3 + 2
    }

    @Test
    void colossalFighterCountsWarriorsAndComesBackAfterBattle() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
        CardInstance colossal = extra(d, "Colossal Fighter");
        d.grave("Speed Warrior", 1);
        synchro(d, colossal, d.monster("Tune Warrior", 0), d.monster("Beaver Warrior", 0), d.monster("Sonic Chick", 0));
        d.settle();
        // Cimetières : Speed et Tune sont Guerriers ; Beaver Warrior (Bête-Guerrier) et Sonic Chick non
        assertEquals(2800 + 200, d.atk(colossal));
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.e.state().card(dragon.uid).addStatModifier(2000, 0);
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.ok(0, new Action.DeclareAttack(colossal.uid, dragon.uid));
        d.toTrigger(colossal);
        d.ok(0, new Action.Activate(colossal.uid, "return", List.of(colossal.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, colossal));
    }

    @Test
    void frequencyMagicianSpendsItsCounterOnce() {
        RealDuel d = main();
        CardInstance magician = d.hand("Frequency Magician", 0);
        d.ok(0, new Action.NormalSummon(magician.uid, List.of()));
        d.settle();
        d.activate(0, magician);
        d.settle();
        assertEquals(1300, d.atk(magician));
        assertFalse(d.canUse(0, magician));
        d.advanceTo(2, com.ygocraft.engine.phase.Phase.MAIN1);
        assertEquals(800, d.atk(magician));
    }

    @Test
    void magnaDragoGrowsWhenItHitsTheOpponent() {
        RealDuel d = new RealDuel();
        d.toBattle(3);
        CardInstance magna = d.monster("Magna Drago", 0);
        d.ok(0, new Action.DeclareAttack(magna.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(1400 + 200, d.atk(magna));
    }

    @Test
    void sonicChickSurvivesBigAttackersOnly() {
        RealDuel d = new RealDuel();
        d.toBattle(3);
        CardInstance beaver = d.monster("Beaver Warrior", 0), axe = d.monster("Summoned Skull", 0);
        CardInstance chick = d.monster("Sonic Chick", 1), other = d.monster("Sonic Chick", 1);
        d.ok(0, new Action.DeclareAttack(axe.uid, chick.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, chick));
        d.ok(0, new Action.DeclareAttack(beaver.uid, other.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void speedWarriorDoublesOnlyTheTurnItIsNormalSummoned() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, com.ygocraft.engine.phase.Phase.MAIN1);
        CardInstance speed = d.hand("Speed Warrior", 0), old = d.monster("Speed Warrior", 0);
        d.ok(0, new Action.NormalSummon(speed.uid, List.of()));
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertFalse(d.canUse(0, old));
        d.activate(0, speed);
        d.settle();
        assertEquals(1800, d.atk(speed));
        assertFalse(d.canUse(0, speed));
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(900, d.atk(speed));
    }

    @Test
    void synchroBlastWaveNeedsASynchroMonster() {
        RealDuel d = main();
        CardInstance wave = d.hand("Synchro Blast Wave", 0), foe = d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, wave));
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth");
        synchro(d, gaia, d.monster("Frequency Magician", 0), d.monster("Beaver Warrior", 0));
        d.settle();
        d.activate(0, wave, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void synchronizedRealmBurnsOnEachSynchroSummon() {
        RealDuel d = main();
        d.activate(0, d.hand("Synchronized Realm", 0));
        d.settle();
        CardInstance gaia = extra(d, "Gaia Knight, the Force of Earth");
        synchro(d, gaia, d.monster("Frequency Magician", 0), d.monster("Beaver Warrior", 0));
        d.settle();
        assertEquals(7500, d.lp(1));
    }

    @Test
    void scrapIronScarecrowNegatesTheAttackAndSetsItselfAgain() {
        RealDuel d = new RealDuel();
        d.toBattle(3);
        CardInstance scarecrow = d.setCard("Scrap-Iron Scarecrow", 1), skull = d.monster("Summoned Skull", 0);
        d.ok(0, new Action.DeclareAttack(skull.uid, Action.DeclareAttack.DIRECT));
        d.untilOffered(1, scarecrow);
        d.activate(1, scarecrow, skull);
        d.settle();
        assertEquals(8000, d.lp(1));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, scarecrow));
        assertFalse(d.e.state().card(scarecrow.uid).isFaceUp());
        assertFalse(d.canUse(1, scarecrow));
    }

    /** Duels aléatoires avec les cartes 5DS1 et des Synchros dans l'Extra Deck. */
    @Test
    void randomPlayersWithSynchrosNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> main = java.util.stream.Stream.of("Junk Synchron", "Frequency Magician", "Water Spirit", "Tune Warrior",
                "Magna Drago", "Speed Warrior", "Sonic Chick", "Beaver Warrior", "Synchro Boost", "Synchro Blast Wave",
                "Synchronized Realm", "Miniaturize", "Scrap-Iron Scarecrow", "Monster Reborn", "Solemn Judgment", "Dark Hole")
                .map(n -> RealDuel.card(n).id()).toList();
        List<Long> extra = java.util.stream.Stream.of("Junk Warrior", "Gaia Knight, the Force of Earth", "Colossal Fighter")
                .flatMap(n -> java.util.Collections.nCopies(3, RealDuel.card(n).id()).stream()).toList();
        FocusFuzzTest.run(150, 2_008_001, rng -> {
            List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(main.get(rng.nextInt(main.size())));
            return new com.ygocraft.engine.DuelDeck(ids, extra);
        });
    }
}
