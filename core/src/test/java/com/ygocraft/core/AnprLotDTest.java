package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** ANPR → TF04, lot D : un ou plusieurs tests par carte. */
class AnprLotDTest {
    private static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    /** Comme {@link TdgsKit#fire}, avec la clé de l'effet. */
    private static void fire(RealDuel d, CardInstance c, String key, CardInstance... targets) { PgdBatchDTest.fire(d, c, key, targets); }

    private static void synchro(RealDuel d, int p, CardInstance s, CardInstance... mats) {
        d.ok(p, SynchroTest.summonOf(s, mats));
        d.ok(p, new Action.Select(List.of(0)));
    }

    private static boolean trySynchro(RealDuel d, int p, CardInstance s, CardInstance... mats) {
        return d.submit(p, SynchroTest.summonOf(s, mats)).accepted();
    }

    // ------------------------------------------------------------------ Demoiselles de Fortune

    @Test
    void ladyStatsFollowTheLevelAndGrowOnlyInYourStandbyUpToTwelve() {
        String[] names = {"Fortune Lady Light", "Fortune Lady Fire", "Fortune Lady Wind", "Fortune Lady Water", "Fortune Lady Dark", "Fortune Lady Earth"};
        int[] printed = {1, 2, 3, 4, 5, 6}, factor = {200, 200, 300, 300, 400, 400};
        for (int i = 0; i < names.length; i++) {
            RealDuel d = turn(1);
            CardInstance lady = d.monster(names[i], 0);
            assertEquals(printed[i] * factor[i], d.atk(lady), names[i]);
            assertEquals(printed[i] * factor[i], d.e.effectiveDef(now(d, lady)), names[i]);
            d.advanceTo(2, Phase.MAIN1);                       // Standby de l'adversaire : rien
            assertEquals(printed[i], level(d, lady), names[i]);
            d.advanceTo(3, Phase.MAIN1);
            assertEquals(printed[i] + 1, level(d, lady), names[i]);
            assertEquals((printed[i] + 1) * factor[i], d.atk(lady), names[i]);
        }
        RealDuel d = turn(1);
        CardInstance earth = d.monster("Fortune Lady Earth", 0);
        d.advanceTo(17, Phase.MAIN1);
        assertEquals(12, level(d, earth));
        assertEquals(4800, d.atk(earth));
    }

    @Test
    void ladyEarthBurnsEachTimeItsLevelGoesUp() {
        RealDuel d = turn(1);
        CardInstance earth = d.monster("Fortune Lady Earth", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(7600, d.lp(1));
        CardInstance time = d.hand("Time Passage", 0);
        d.activate(0, time, earth);
        d.settle();
        assertEquals(10, level(d, earth));
        assertEquals(7200, d.lp(1));
        d.advanceTo(4, Phase.MAIN1);                           // le Niveau redescend : pas de dommages
        assertEquals(7, level(d, earth));
        assertEquals(7200, d.lp(1));
    }

    @Test
    void timePassageRaisesByThreeUntilTheEndPhaseAndNeedsYourLady() {
        RealDuel d = turn(1);
        CardInstance time = d.hand("Time Passage", 0), theirs = d.monster("Fortune Lady Fire", 1);
        assertFalse(d.canUse(0, time));
        CardInstance fire = d.monster("Fortune Lady Fire", 0);
        d.activate(0, time, fire);
        d.settle();
        assertEquals(5, level(d, fire));
        assertEquals(1000, d.atk(fire));
        assertEquals(2, level(d, theirs));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(2, level(d, fire));
    }

    @Test
    void ladyWindDestroysAsManyOpponentSpellTrapsAsYourLadies() {
        RealDuel d = turn(1);
        d.monster("Fortune Lady Fire", 0);
        CardInstance wind = d.hand("Fortune Lady Wind", 0);
        CardInstance a = d.setCard("Trap Hole", 1), b = d.setCard("Trap Hole", 1), c = d.setCard("Trap Hole", 1);
        normal(d, 0, wind);
        fire(d, wind, "gust");
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, c));
    }

    @Test
    void ladyWindHasNothingToDestroyWithoutOpponentSpellTraps() {
        RealDuel d = turn(1);
        CardInstance wind = d.hand("Fortune Lady Wind", 0), own = d.setCard("Trap Hole", 0);
        normal(d, 0, wind);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, own));
    }

    @Test
    void ladyWaterDrawsTwoOnlyWhenSpecialSummonedNextToAnotherLady() {
        for (String ally : new String[]{"Fortune Lady Fire", "Fortune Lady Water", null}) {
            RealDuel d = turn(1);
            if (ally != null) d.monster(ally, 0);
            CardInstance water = d.grave("Fortune Lady Water", 0), reborn = d.hand("Monster Reborn", 0);
            int hand = d.handSize(0);
            d.activate(0, reborn, water);
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, water));
            assertEquals(hand - 1 + ("Fortune Lady Fire".equals(ally) ? 2 : 0), d.handSize(0), String.valueOf(ally));
        }
    }

    @Test
    void ladyWaterNormalSummonedDoesNotDraw() {
        RealDuel d = turn(1);
        d.monster("Fortune Lady Fire", 0);
        CardInstance water = d.hand("Fortune Lady Water", 0);
        int hand = d.handSize(0);
        normal(d, 0, water);
        d.settle();
        assertEquals(hand - 1, d.handSize(0));
    }

    @Test
    void ladyLightFetchesFromTheDeckAndFireThenBurns() {
        RealDuel d = turn(1);
        CardInstance light = d.monster("Fortune Lady Light", 1), fireLady = onDeck(d, "Fortune Lady Fire", 1);
        CardInstance mine = d.monster("Beaver Warrior", 0), raigeki = d.hand("Raigeki", 0);
        d.activate(0, raigeki);
        fire(d, light, "legacy");
        pick(d, fireLady);
        option(d, 0);                                          // Position d'Attaque
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fireLady));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(8000 - 1200, d.lp(0));
    }

    @Test
    void ladyFireSummonedInDefenseOrByAnotherCardDoesNotBurn() {
        RealDuel d = turn(1);
        CardInstance fireLady = d.grave("Fortune Lady Fire", 0), reborn = d.hand("Monster Reborn", 0), foe = d.monster("Beaver Warrior", 1);
        d.activate(0, reborn, fireLady);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        assertEquals(8000, d.lp(1));
    }

    @Test
    void ladyLightDestroyedByBattleOrFaceDownFetchesNothing() {
        RealDuel d = turn(1);
        CardInstance light = d.monster("Fortune Lady Light", 1), next = onDeck(d, "Fortune Lady Fire", 1);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        d.toBattle(3);
        attack(d, beaver, light);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, light));
        assertEquals(ZoneType.DECK, zone(d, next));

        d = turn(1);
        CardInstance down = d.monster("Fortune Lady Light", 1, DOWN), other = onDeck(d, "Fortune Lady Fire", 1);
        d.activate(0, d.hand("Raigeki", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, down));
        assertEquals(ZoneType.DECK, zone(d, other));
    }

    @Test
    void ladyDarkRevivesAfterALadyKillsByBattle() {
        RealDuel d = turn(1);
        CardInstance dark = d.monster("Fortune Lady Dark", 0), dead = d.grave("Fortune Lady Water", 0), foe = d.monster("Beaver Warrior", 1);
        d.toBattle(3);                                         // Niveau 6 → 2400
        attack(d, dark, foe);
        fire(d, dark, "requiem", dead);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
    }

    @Test
    void ladyDarkIgnoresAKillByAnotherMonster() {
        RealDuel d = turn(1);
        d.monster("Fortune Lady Dark", 0);
        CardInstance dead = d.grave("Fortune Lady Water", 0), foe = d.monster("Beaver Warrior", 1), big = d.monster("Summoned Skull", 0);
        d.toBattle(3);
        attack(d, big, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead));
    }

    @Test
    void solitaireLowersALadyByThreeAndDestroys() {
        RealDuel d = turn(1);
        CardInstance magician = d.monster("Solitaire Magician", 0), water = d.monster("Fortune Lady Water", 0), foe = d.monster("Summoned Skull", 1);
        d.activate(0, magician, water, foe);
        d.settle();
        assertEquals(1, level(d, water));
        assertEquals(300, d.atk(water));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertFalse(d.canUse(0, magician), "une fois par tour");
    }

    @Test
    void solitaireNeedsALadyOfLevelFourOrMore() {
        RealDuel d = turn(1);
        CardInstance magician = d.monster("Solitaire Magician", 0);
        d.monster("Fortune Lady Wind", 0);
        d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, magician));
    }

    @Test
    void fortunesFutureReturnsABanishedLadyAndDrawsTwo() {
        RealDuel d = turn(1);
        CardInstance future = d.hand("Fortune's Future", 0);
        assertFalse(d.canUse(0, future));
        CardInstance lady = d.grave("Fortune Lady Fire", 0);
        d.e.state().moveCard(lady, ZoneType.BANISHED, 0, -1);
        int hand = d.handSize(0);
        d.activate(0, future, lady);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, lady));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void bendingDestinyNegatesASpellAndGivesItBackAtTheEndPhase() {
        RealDuel d = turn(1);
        d.monster("Fortune Lady Fire", 1);
        CardInstance bending = d.setCard("Bending Destiny", 1), raigeki = d.hand("Raigeki", 0);
        d.activate(0, raigeki);
        d.activate(1, bending);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, raigeki));
        assertNotNull(d.onField(1, "Fortune Lady Fire"));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, raigeki));
    }

    @Test
    void bendingDestinyStopsANormalSummon() {
        RealDuel d = turn(1);
        d.monster("Fortune Lady Fire", 1);
        CardInstance bending = d.setCard("Bending Destiny", 1), beaver = d.hand("Beaver Warrior", 0);
        normal(d, 0, beaver);
        d.untilOffered(1, bending);
        d.activate(1, bending);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, beaver));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, beaver));
    }

    @Test
    void bendingDestinyNeedsOnlyFortuneLadiesFaceUp() {
        RealDuel d = turn(1);
        d.monster("Fortune Lady Fire", 1);
        d.monster("Beaver Warrior", 1);
        CardInstance bending = d.setCard("Bending Destiny", 1), raigeki = d.hand("Raigeki", 0);
        d.activate(0, raigeki);
        assertFalse(d.canUse(1, bending));
    }

    @Test
    void inheritedFortuneSummonsTwoLadiesAtYourNextStandby() {
        RealDuel d = turn(1);
        CardInstance dying = d.monster("Fortune Lady Fire", 0), trap = d.setCard("Inherited Fortune", 0);
        CardInstance a = d.hand("Fortune Lady Water", 0), b = d.hand("Fortune Lady Dark", 0);
        assertFalse(d.canUse(0, trap), "rien n'a été détruit");
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dying));
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        d.advanceTo(2, Phase.MAIN1);                           // Standby adverse : rien
        assertEquals(ZoneType.HAND, zone(d, a));
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.SelectCards); i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
        }
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    // ------------------------------------------------------------------ Mer Sombre, Turbo, Majestueux

    @Test
    void darkseaRescueDrawsWhenUsedForASynchroSummon() {
        RealDuel d = turn(1);
        CardInstance rescue = d.monster("Darksea Rescue", 0), tuner = d.monster("Junk Synchron", 0), warrior = extra(d, "Junk Warrior", 0);
        CardInstance second = d.monster("Sonic Chick", 0);
        int hand = d.handSize(0);
        synchro(d, 0, warrior, tuner, rescue, second);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void darkseaFloatDrawsOnlyWhenDestroyedByAnEffect() {
        RealDuel d = turn(1);
        d.monster("Darksea Float", 1);
        int hand = d.handSize(1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(hand + 1, d.handSize(1));

        d = turn(1);
        CardInstance fl = d.monster("Darksea Float", 1), beaver = d.monster("Beaver Warrior", 0);
        d.toBattle(3);
        int before = d.handSize(1);
        attack(d, beaver, fl);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fl));
        assertEquals(before, d.handSize(1));
    }

    @Test
    void darknessNeosphereComesOutOnAnAttackAndReturnsYourTraps() {
        RealDuel d = turn(1);
        CardInstance fiendOnField = d.monster("Summoned Skull", 1), sphere = d.hand("Darkness Neosphere", 1);
        assertFalse(tryNormal(d, 1, sphere));
        CardInstance attacker = d.monster("Summoned Skull", 0), other = d.hand("Feral Imp", 1);
        d.toBattle(3);
        attack(d, attacker, fiendOnField);
        d.activate(1, sphere);
        pick(d, fiendOnField, other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sphere));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fiendOnField));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        // indestructible au combat
        d.advanceTo(4, Phase.MAIN1);
        CardInstance trap = d.setCard("Call of the Haunted", 1);
        now(d, trap).setFaceUp(true);
        d.activate(1, sphere, "recall");
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, trap));
    }

    @Test
    void darknessNeosphereSurvivesBattle() {
        RealDuel d = turn(1);
        CardInstance sphere = d.monster("Darkness Neosphere", 0), big = d.monster("Blue-Eyes Ultimate Dragon", 1);
        d.toBattle(3);
        attack(d, sphere, big);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sphere));
        assertEquals(7500, d.lp(0));
    }

    @Test
    void darkSpiderRaisesAnInsectByTwoUntilTheEndPhase() {
        RealDuel d = turn(1);
        CardInstance spider = d.monster("Dark Spider", 0), beaver = d.monster("Beaver Warrior", 0);
        CardInstance insect = d.monster("Howling Insect", 0);
        int printed = level(d, insect);
        d.activate(0, spider, insect);
        d.settle();
        assertEquals(printed + 2, level(d, insect));
        assertFalse(d.canUse(0, spider));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(printed, level(d, insect));
        assertNotNull(beaver);
    }

    @Test
    void darkSimorghSummonsFromHandAndGraveAndIsAlsoWind() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance simorgh = d.hand("Dark Simorgh", 0), dark = d.grave("Summoned Skull", 0), wind = d.grave("Harpie Lady", 0);
        d.activate(0, simorgh, "from_hand");
        pick(d, dark, wind);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, simorgh));
        assertEquals(ZoneType.BANISHED, zone(d, dark));
        assertEquals(ZoneType.BANISHED, zone(d, wind));

        d = turn(1);
        emptyHand(d, 0);
        CardInstance buried = d.grave("Dark Simorgh", 0), h1 = d.hand("Summoned Skull", 0), h2 = d.hand("Harpie Lady", 0);
        d.activate(0, buried, "grave_summon");
        pick(d, h1, h2);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, buried));
        assertEquals(ZoneType.BANISHED, zone(d, h1));
    }

    @Test
    void darkSimorghNeedsOneDarkAndOneWind() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance simorgh = d.hand("Dark Simorgh", 0);
        d.grave("Summoned Skull", 0);
        d.grave("Feral Imp", 0);
        assertFalse(d.canUse(0, simorgh));
    }

    @Test
    void darkSimorghForbidsTheOpponentFromSetting() {
        RealDuel d = turn(1);
        d.monster("Dark Simorgh", 1);
        CardInstance trap = d.hand("Trap Hole", 0), monster = d.hand("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.SetSpellTrap(trap.uid, Action.ANY_ZONE)).accepted());
        assertFalse(d.submit(0, new Action.SetMonster(monster.uid, List.of())).accepted());
        normal(d, 0, monster);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance own = d.hand("Trap Hole", 1);
        assertTrue(d.submit(1, new Action.SetSpellTrap(own.uid, Action.ANY_ZONE)).accepted());
    }

    @Test
    void majesticDragonOnlySynchroSummonsMajesticMonsters() {
        RealDuel d = turn(1);
        CardInstance majestic = d.monster("Majestic Dragon", 0), stardust = d.monster("Stardust Dragon", 0);
        CardInstance other = d.monster("Sonic Chick", 0), junk = d.monster("Sonic Chick", 0);
        CardInstance star = extra(d, "Majestic Star Dragon", 0), librarian = extra(d, "Junk Warrior", 0);
        assertFalse(trySynchro(d, 0, librarian, majestic, other, junk));
        assertFalse(trySynchro(d, 0, star, majestic, stardust));
        d.ok(0, SynchroTest.summonOf(star, majestic, stardust, other));
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, star));
    }

    private static CardInstance majesticStar(RealDuel d, int p) {
        CardInstance star = d.monster("Majestic Star Dragon", p);
        star.markProperlySummoned();
        return star;
    }

    @Test
    void majesticStarNegatesAndWipesTheOpponent() {
        RealDuel d = turn(1);
        CardInstance star = majesticStar(d, 1), mine = d.monster("Beaver Warrior", 0), backrow = d.setCard("Trap Hole", 0);
        CardInstance raigeki = d.hand("Raigeki", 0);
        d.activate(0, raigeki);
        d.activate(1, star, "negate");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, star));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, backrow));
    }

    @Test
    void majesticStarNegatesAnOpposingMonsterAndBorrowsOneEffectOnce() {
        RealDuel d = turn(1);
        CardInstance star = majesticStar(d, 0), cannon = d.monster("Turbo Cannon", 1), victim = d.monster("Beaver Warrior", 1);
        d.activate(0, star, "mimic", cannon);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(d.canUse(1, cannon), "ses effets reviennent au tour suivant");
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, star, "mimic", cannon);
        d.settle();
        assertFalse(d.canUse(0, star) && d.offer(0, star, "mimic").isPresent());
        d.activate(0, star, "borrowed_fire", victim);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, victim));
        assertEquals(8000 - 600, d.lp(1));
        assertFalse(d.offer(0, star, "borrowed_fire").isPresent(), "une seule fois ce tour");
    }

    @Test
    void majesticStarBecomesStardustAgainAtTheEndPhase() {
        RealDuel d = turn(1);
        CardInstance star = majesticStar(d, 0), stardust = d.hand("Stardust Dragon", 0);
        stardust.markProperlySummoned();
        d.e.state().moveCard(stardust, ZoneType.GRAVEYARD, 0, -1);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.EXTRA_DECK, zone(d, star));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, stardust));
    }

    @Test
    void turboRocketSurvivesAttackingAndBurnsHalfTheTargetsAtk() {
        RealDuel d = turn(1);
        CardInstance rocket = d.monster("Turbo Rocket", 0), skull = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        attack(d, rocket, skull);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rocket));
        assertEquals(8000 - 2500, d.lp(0));
        assertEquals(8000 - 1250, d.lp(1));
    }

    @Test
    void turboRocketIsDestroyedWhenAttackedAndBurnsNothing() {
        RealDuel d = turn(1);
        CardInstance rocket = d.monster("Turbo Rocket", 1), beaver = d.monster("Beaver Warrior", 0);
        d.toBattle(3);
        attack(d, beaver, rocket);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, rocket));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void turboCannonNeedsTurboRocketAndShootsHalfTheAtk() {
        RealDuel d = turn(1);
        CardInstance cannon = extra(d, "Turbo Cannon", 0), rocket = d.monster("Turbo Rocket", 0), chick = d.monster("Sonic Chick", 0);
        synchro(d, 0, cannon, rocket, chick);
        d.settle();
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.activate(0, cannon, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(8000 - 1250, d.lp(1));
        assertFalse(d.canUse(0, cannon));
    }

    // ------------------------------------------------------------------ autres

    @Test
    void slipOfFortuneNegatesTheAttackAndBanishesTheTargetUntilTheNextStandby() {
        RealDuel d = turn(1);
        CardInstance slip = d.setCard("Slip of Fortune", 1), target = d.monster("Beaver Warrior", 1), attacker = d.monster("Summoned Skull", 0);
        d.toBattle(3);
        attack(d, attacker, target);
        d.activate(1, slip);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, target));
        assertEquals(8000, d.lp(1));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, target));
    }

    @Test
    void slipOfFortuneIsNotUsableOnADirectAttack() {
        RealDuel d = turn(1);
        CardInstance slip = d.setCard("Slip of Fortune", 1), attacker = d.monster("Summoned Skull", 0);
        d.toBattle(3);
        attack(d, attacker, null);
        assertFalse(d.canUse(1, slip));
    }

    @Test
    void spiritBurnerTurnsItsMonsterToDefenseOncePerTurn() {
        RealDuel d = turn(1);
        CardInstance burner = d.hand("Spirit Burner", 0), foe = d.monster("Beaver Warrior", 1);
        d.activate(0, burner, foe);
        d.settle();
        d.activate(0, burner, "cool");
        d.settle();
        assertEquals(DEF, now(d, foe).position());
        now(d, foe).setPosition(ATK);
        assertFalse(d.canUse(0, burner), "une fois par tour");
        assertEquals(8000, d.lp(1));
    }

    @Test
    void spiritBurnerBurnsWhenItsMonsterGoesBackToTheHandThenReplacesTheDraw() {
        RealDuel d = turn(1);
        CardInstance burner = d.hand("Spirit Burner", 0), foe = d.monster("Beaver Warrior", 1);
        d.activate(0, burner, foe);
        d.settle();
        CardInstance device = d.setCard("Compulsory Evacuation Device", 0);
        d.activate(0, device, foe);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, burner));
        assertEquals(8000 - 600, d.lp(1));
        d.advanceTo(2, Phase.MAIN1);                           // pioche adverse : rien à reprendre
        d.toTrigger(burner);                                   // votre Draw Phase
        d.ok(0, new Action.Activate(burner.uid, "grave_recover", List.of()));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, burner));
    }

    @Test
    void spiritualForestSavesOnlyTheFirstPlantOrBeastEachTurn() {
        RealDuel d = turn(1);
        d.monster("Summoned Skull", 0);
        d.monster("Summoned Skull", 0);
        CardInstance forest = d.setCard("Spiritual Forest", 1), a = d.monster("Silver Fang", 1), b = d.monster("Silver Fang", 1);
        now(d, forest).setFaceUp(true);
        List<CardInstance> skulls = d.where(0, ZoneType.MONSTER_ZONE, c -> true);
        d.toBattle(3);
        attack(d, skulls.get(0), a);
        d.settle();
        attack(d, skulls.get(1), b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void shireGrowsWithDistinctLightswornAndMillsAtYourEndPhases() {
        RealDuel d = turn(1);
        CardInstance shire = d.monster("Shire, Lightsworn Spirit", 0);
        assertEquals(400, d.atk(shire));
        d.grave("Lumina, Lightsworn Summoner", 0);
        d.grave("Lumina, Lightsworn Summoner", 0);
        d.grave("Ryko, Lightsworn Hunter", 0);
        assertEquals(1000, d.atk(shire));
        int grave = d.graveSize(0);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(grave + 2, d.graveSize(0));
        d.advanceTo(3, Phase.MAIN1);                           // End Phase adverse : rien
        assertEquals(grave + 2, d.graveSize(0));
    }

    @Test
    void jesterLordCountsSpellTrapCardsOnlyWhileAlone() {
        RealDuel d = turn(1);
        CardInstance jester = d.monster("Jester Lord", 0);
        d.setCard("Trap Hole", 0);
        d.setCard("Trap Hole", 1);
        d.setCard("Trap Hole", 1);
        assertEquals(3000, d.atk(jester));
        d.monster("Beaver Warrior", 1);
        assertEquals(0, d.atk(jester));
    }

    @Test
    void crimsonApeGainsLifeOnceForMonstersDestroyedTogether() {
        RealDuel d = turn(1);
        d.monster("Ancient Crimson Ape", 0, DEF);
        d.monster("Beaver Warrior", 0);
        d.monster("Beaver Warrior", 0);
        CardInstance beaver = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, beaver, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Beaver Warrior")).get(0));
        d.settle();
        assertEquals(8000 - 1300 + 1000, d.lp(0));
    }

    @Test
    void crimsonApeIgnoresTheOpponentsMonsters() {
        RealDuel d = turn(1);
        d.monster("Ancient Crimson Ape", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        attack(d, d.onField(0, "Ancient Crimson Ape"), foe);
        d.settle();
        assertEquals(8000, d.lp(0));
    }

    @Test
    void wrathOfNeosShufflesNeosAndWipesTheField() {
        RealDuel d = turn(1);
        CardInstance neos = d.monster("Elemental HERO Neos", 0), foe = d.monster("Beaver Warrior", 1), trap = d.setCard("Trap Hole", 1);
        CardInstance own = d.setCard("Trap Hole", 0), wrath = d.hand("Wrath of Neos", 0);
        d.activate(0, wrath, neos);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Elemental HERO Neos")).size());
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.GRAVEYARD, zone(d, own));
    }

    @Test
    void scaryMothAllowsOneSpecialSummonPerTurnForEachPlayer() {
        RealDuel d = turn(1);
        d.monster("Scary Moth", 1);
        CardInstance first = d.grave("Summoned Skull", 0), second = d.grave("Beaver Warrior", 0);
        CardInstance a = d.hand("Monster Reborn", 0), b = d.hand("Monster Reborn", 0);
        d.activate(0, a, first);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, first));
        assertFalse(d.canUse(0, b));
        CardInstance procedure = d.hand("Cyber Dragon", 0);
        assertFalse(tryProcedure(d, 0, procedure));
        normal(d, 0, d.hand("Beaver Warrior", 0));                // l'Invocation Normale reste permise
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, b, second);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, second));
    }

    @Test
    void stygianDirgeLowersOnlyTheOpponentsLevels() {
        RealDuel d = turn(1);
        CardInstance dirge = d.setCard("Stygian Dirge", 0), mine = d.monster("Summoned Skull", 0), theirs = d.monster("Summoned Skull", 1);
        d.activate(0, dirge);
        d.settle();
        assertEquals(6, level(d, mine));
        assertEquals(5, level(d, theirs));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void darkSimorghGetsTheWindBoostAsAWindMonsterAndKeepsItsDarkBoost() {
        RealDuel d = turn(1);
        CardInstance simorgh = d.monster("Dark Simorgh", 0), skull = d.monster("Summoned Skull", 0);
        CardInstance wind = d.hand("Rising Air Current", 0);
        d.activate(0, wind);
        d.settle();
        assertEquals(3200, d.atk(simorgh));
        assertEquals(2500, d.atk(skull));
    }

    @Test
    void neosphereCannotBeRevivedNorActivatedOnYourOwnAttack() {
        RealDuel d = turn(1);
        CardInstance buried = d.grave("Darkness Neosphere", 0), reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.canUse(0, reborn));
        CardInstance sphere = d.hand("Darkness Neosphere", 0), imp = d.hand("Feral Imp", 0);
        CardInstance mine = d.monster("Summoned Skull", 0), foe = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        attack(d, mine, foe);
        assertFalse(d.canUse(0, sphere));
        assertNotNull(imp);
        assertNotNull(buried);
    }

    @Test
    void turboCannonNeedsTheRocket() {
        RealDuel d = turn(1);
        CardInstance cannon = extra(d, "Turbo Cannon", 0), tuner = d.monster("Junk Synchron", 0);
        assertFalse(trySynchro(d, 0, cannon, tuner, d.monster("Sonic Chick", 0)));
    }

    @Test
    void scaryMothCountsSimultaneousSummonsOnce() {
        RealDuel d = turn(1);
        d.monster("Scary Moth", 1);
        d.monster("Fortune Lady Fire", 0);
        CardInstance trap = d.setCard("Inherited Fortune", 0);
        CardInstance a = d.hand("Fortune Lady Water", 0), b = d.hand("Fortune Lady Dark", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        d.activate(0, trap);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        for (int i = 0; i < 30 && !(d.decision() instanceof PendingDecision.SelectCards); i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
        }
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    @Test
    void bendingDestinyAlsoStopsATrap() {
        RealDuel d = turn(1);
        d.monster("Fortune Lady Fire", 1);
        CardInstance bending = d.setCard("Bending Destiny", 1);
        CardInstance trap = d.setCard("Trap Hole", 0), water = d.hand("Fortune Lady Water", 1);
        d.advanceTo(2, Phase.MAIN1);
        normal(d, 1, water);
        d.untilOffered(0, trap);
        d.activate(0, trap, water);
        d.activate(1, bending);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, trap));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, water));
    }

    // ------------------------------------------------------------------ fuzz

    static final String[] CARDS = {"Fortune Lady Light", "Fortune Lady Fire", "Fortune Lady Wind", "Fortune Lady Water", "Fortune Lady Dark",
            "Fortune Lady Earth", "Solitaire Magician", "Fortune's Future", "Time Passage", "Bending Destiny", "Inherited Fortune",
            "Slip of Fortune", "Darksea Rescue", "Darksea Float", "Darkness Neosphere", "Dark Spider", "Dark Simorgh", "Majestic Dragon",
            "Turbo Rocket", "Spirit Burner", "Spiritual Forest", "Shire, Lightsworn Spirit", "Jester Lord", "Ancient Crimson Ape",
            "Wrath of Neos", "Scary Moth", "Stygian Dirge", "Elemental HERO Neos", "Stardust Dragon", "Summoned Skull", "Harpie Lady",
            "Howling Insect", "Monster Reborn", "Dark Hole", "Raigeki", "Trap Hole", "Mystical Space Typhoon", "Call of the Haunted",
            "Compulsory Evacuation Device", "Feral Imp", "Junk Synchron", "Sonic Chick", "D.D. Survivor", "Return from the Different Dimension"};

    @Test
    void fuzzBatchD() {
        for (long seed : new long[]{810_000, 820_000, 830_000, 840_000})
            FocusFuzzTest.run(60, seed, rng -> {
                List<Long> ids = new java.util.ArrayList<>();
                while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(rng.nextBoolean() ? CARDS.length : 27)]).id());
                return new com.ygocraft.engine.DuelDeck(ids, List.of(RealDuel.card("Majestic Star Dragon").id(),
                        RealDuel.card("Turbo Cannon").id(), RealDuel.card("Stardust Dragon").id(), RealDuel.card("Junk Warrior").id()));
            });
    }
}
