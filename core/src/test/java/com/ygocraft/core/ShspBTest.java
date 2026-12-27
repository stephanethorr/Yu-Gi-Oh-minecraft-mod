package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

class ShspBTest {
    private static final BattlePosition DEF = BattlePosition.FACE_UP_DEFENSE;
    private static final String YAMATO = "Bujin Yamato", MIKA = "Bujin Mikazuchi", WOLF = "Gene-Warped Warwolf", DRAGON = "Blue-Eyes White Dragon",
            KAGU = "Bujintei Kagutsuchi", ELF = "Mystical Elf", FEL = "Divine Dragon Knight Felgrand";

    private static boolean offered(RealDuel d, int p, CardInstance c) { return d.offer(p, c).isPresent(); }

    private static CardInstance xyz(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.monster(name, p);
        for (String u : units) d.e.state().moveCard(d.grave(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    private static boolean inHand(RealDuel d, int p, String name) {
        return d.e.state().player(p).hand().stream().anyMatch(c -> c.data.name().equals(name));
    }

    // ---- Mikazuchi

    @Test void mikazuchiSummonsItselfWhenABujinBeastWarriorFalls() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance y = d.monster(YAMATO, 0), big = d.monster(DRAGON, 1), m = d.hand(MIKA, 0);
        attack(d, y, big);
        fire(d, m);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
    }

    @Test void mikazuchiIgnoresAMonsterThatIsNotABujin() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance w = d.monster(WOLF, 0), big = d.monster(DRAGON, 1), m = d.hand(MIKA, 0);
        attack(d, w, big);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, m));
    }

    @Test void mikazuchiFetchesARegaliaAtTheEndPhaseAfterABujinLeftTheHand() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance m = d.monster(MIKA, 0), ibis = d.hand("Bujingi Ibis", 0), relic = onDeck(d, "Bujin Regalia - The Mirror", 0);
        d.activate(0, ibis, m);
        d.settle();
        d.ok(0, new Action.NextPhase());
        fire(d, m);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, relic));
    }

    @Test void mikazuchiStaysQuietWithoutADiscardedBujin() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.monster(MIKA, 0);
        CardInstance relic = onDeck(d, "Bujin Regalia - The Mirror", 0);
        d.endTurn();
        assertEquals(ZoneType.DECK, zone(d, relic));
    }

    @Test void onlyOneMikazuchiPerPlayer() {
        RealDuel d = turn(3);
        d.monster(MIKA, 0);
        CardInstance second = d.hand(MIKA, 0);
        assertFalse(tryNormal(d, 0, second));
        RealDuel e = turn(3);
        e.monster(MIKA, 1);
        assertTrue(tryNormal(e, 0, e.hand(MIKA, 0)), "celui de l'adversaire ne compte pas");
    }

    // ---- Crow

    @Test void crowNegatesTheAttackAndBurnsHalfTheAttackerAtk() {
        RealDuel d = turn(4);
        CardInstance y = d.monster(YAMATO, 0), big = d.monster(DRAGON, 1), crow = d.hand("Bujingi Crow", 0);
        d.toBattle(4);
        int lp = d.e.state().player(1).lifePoints();
        attack(d, big, y);
        fire(d, crow);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, y));
        assertEquals(ZoneType.GRAVEYARD, zone(d, crow));
        assertEquals(lp - 1500, d.e.state().player(1).lifePoints());
    }

    @Test void crowDoesNotAnswerAnAttackOnAnotherMonster() {
        RealDuel d = turn(4);
        CardInstance w = d.monster(WOLF, 0), big = d.monster(DRAGON, 1), crow = d.hand("Bujingi Crow", 0);
        d.monster(YAMATO, 0);
        d.toBattle(4);
        attack(d, big, w);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, crow));
    }

    // ---- Ibis

    @Test void ibisGrantsPiercingThisTurn() {
        RealDuel d = turn(3);
        CardInstance y = d.monster(YAMATO, 0), elf = d.monster(ELF, 1, DEF), ibis = d.hand("Bujingi Ibis", 0);
        int lp = d.e.state().player(1).lifePoints();
        d.activate(0, ibis, y);
        d.settle();
        attack(d, y, elf);
        d.settle();
        assertEquals(lp, d.e.state().player(1).lifePoints(), "Elfe DEF 2000 > 1800 : rien");
        RealDuel e = turn(3);
        CardInstance y2 = e.monster(YAMATO, 0), wall = e.monster("Giant Soldier of Stone", 1, DEF), ibis2 = e.hand("Bujingi Ibis", 0);
        e.e.state().card(wall.uid);
        CardInstance weak = e.monster("Kuriboh", 1, DEF);
        int before = e.e.state().player(1).lifePoints();
        e.activate(0, ibis2, y2);
        e.settle();
        attack(e, y2, weak);
        e.settle();
        assertEquals(before - (1800 - 200), e.e.state().player(1).lifePoints());
    }

    @Test void ibisNotInMainPhase2() {
        RealDuel d = turn(3);
        d.monster(YAMATO, 0);
        CardInstance ibis = d.hand("Bujingi Ibis", 0);
        d.toBattle(3);
        d.advanceTo(3, Phase.MAIN2);
        assertFalse(offered(d, 0, ibis));
    }

    // ---- Boar

    @Test void boarTurnsAMonsterToDefenseWithZeroDef() {
        RealDuel d = turn(3);
        d.monster(YAMATO, 0);
        CardInstance boar = d.grave("Bujingi Boar", 0), dragon = d.monster(DRAGON, 1);
        d.activate(0, boar, dragon);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, boar));
        assertEquals(DEF, now(d, dragon).position());
        assertEquals(0, d.e.effectiveDef(dragon));
        d.endTurn();
        assertEquals(2500, d.e.effectiveDef(dragon));
    }

    @Test void boarNeedsABujinAndAnAttackPositionTarget() {
        RealDuel d = turn(3);
        CardInstance boar = d.grave("Bujingi Boar", 0);
        d.monster(DRAGON, 1);
        assertFalse(offered(d, 0, boar));
        d.monster(YAMATO, 0);
        assertTrue(offered(d, 0, boar));
        RealDuel e = turn(3);
        e.monster(YAMATO, 0);
        CardInstance b2 = e.grave("Bujingi Boar", 0);
        e.monster(ELF, 1, DEF);
        assertFalse(offered(e, 0, b2));
    }

    // ---- Centipede

    @Test void centipedeDestroysAnOpposingSpellTrapOncePerTurn() {
        RealDuel d = turn(3);
        d.monster(YAMATO, 0);
        CardInstance a = d.grave("Bujingi Centipede", 0), b = d.grave("Bujingi Centipede", 0), trap = d.setCard("Trap Hole", 1);
        d.setCard("Trap Hole", 1);
        d.activate(0, a, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertFalse(offered(d, 0, b));
    }

    // ---- Kagutsuchi

    @Test void kagutsuchiMillsFiveAndGainsAtkForBujins() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.monster(YAMATO, 0);
        CardInstance a = d.monster("Bujin Yamato", 0);
        CardInstance b = d.monster(WOLF, 0);
        d.e.state().moveCard(a, ZoneType.HAND, 0, -1);
        CardInstance k = extra(d, KAGU, 0);
        CardInstance y = d.e.state().player(0).monsters().getFirst();
        for (String n : new String[]{ELF, "Bujingi Ibis", ELF, "Bujingi Boar", ELF}) d.e.state().reorderDeckTop(0, java.util.List.of(onDeck(d, n, 0)));
        d.ok(0, new Action.ProcedureSummon(k.uid, java.util.List.of(y.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(2700, d.e.effectiveAtk(k));
    }

    @Test void kagutsuchiDetachesInsteadOfLosingABujin() {
        RealDuel d = turn(4);
        CardInstance k = xyz(d, KAGU, 0, ELF, ELF), y = d.monster(YAMATO, 0), big = d.monster(DRAGON, 1);
        d.toBattle(4);
        attack(d, big, y);
        pick(d, now(d, k).overlayUnits().getFirst());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, y));
        assertEquals(1, now(d, k).overlayUnits().size());
    }

    // ---- Mirror

    @Test void mirrorForbidsSpellTrapActivationUntilTheEndOfTheOpponentTurn() {
        RealDuel d = turn(3);
        d.monster(YAMATO, 0);
        d.monster(DRAGON, 1);
        d.monster(DRAGON, 1);
        CardInstance mirror = d.hand("Bujin Regalia - The Mirror", 0), mine = d.hand("Dark Hole", 0), theirs = d.hand("Dark Hole", 1);
        d.activate(0, mirror);
        d.settle();
        assertFalse(offered(d, 0, mine));
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(offered(d, 1, theirs));
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(offered(d, 0, mine));
    }

    @Test void mirrorNeedsMoreOpposingMonstersAndTheStartOfMainPhase() {
        RealDuel d = turn(3);
        d.monster(YAMATO, 0);
        d.monster(DRAGON, 1);
        CardInstance mirror = d.hand("Bujin Regalia - The Mirror", 0);
        assertFalse(offered(d, 0, mirror), "autant de monstres");
        d.monster(DRAGON, 1);
        assertTrue(offered(d, 0, mirror));
        CardInstance h = d.hand(ELF, 0);
        normal(d, 0, h);
        d.settle();
        assertFalse(offered(d, 0, mirror), "plus au début");
    }

    // ---- Raven

    @Test void ravenDestroysTheMonsterThatBeatABujin() {
        RealDuel d = turn(3);
        CardInstance y = d.monster(YAMATO, 0), big = d.monster(DRAGON, 1), raven = d.hand("Bujingi Raven", 0);
        attack(d, y, big);
        fire(d, raven);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
    }

    @Test void ravenNotForADestructionByEffect() {
        RealDuel d = turn(3);
        d.monster(YAMATO, 0);
        CardInstance big = d.monster(DRAGON, 1), raven = d.hand("Bujingi Raven", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, raven));
    }

    // ---- Skelesaurus

    @Test void skelesaurusIsANormalZombieUntilGeminiSummoned() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Skelesaurus", 0), foe = d.monster(ELF, 1);
        assertEquals(MonsterRace.ZOMBIE, d.e.currentRace(s));
        normal(d, 0, s);
        d.settle();
        assertEquals(MonsterRace.DINOSAUR, d.e.currentRace(s));
        attack(d, s, foe);
        fire(d, s);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        assertEquals(0, now(d, foe).controller());
        assertEquals(DEF, now(d, foe).position());
        assertEquals(MonsterRace.ZOMBIE, d.e.currentRace(foe));
    }

    @Test void dormantSkelesaurusStealsNothing() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Skelesaurus", 0), foe = d.monster("Kuriboh", 1);
        attack(d, s, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    // ---- Rasetsu

    @Test void rasetsuBouncesAndLocksSpecialSummons() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance r = d.hand("Rasetsu", 0), dragon = d.monster(DRAGON, 1);
        CardInstance spirit = d.hand("Otohime", 0);
        normal(d, 0, r);
        fire(d, r, dragon);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, dragon));
        assertFalse(tryProcedure(d, 0, d.hand("Cyber Dragon", 0)));
        d.endTurn();
        assertEquals(ZoneType.HAND, zone(d, r), "Esprit");
        assertEquals(ZoneType.HAND, zone(d, spirit));
    }

    @Test void rasetsuNeedsAnotherSpiritInHand() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance r = d.hand("Rasetsu", 0);
        d.hand("Rasetsu", 0);
        d.monster(DRAGON, 1);
        normal(d, 0, r);
        d.settle();
        assertEquals(1, d.e.state().player(1).monsters().size());
    }

    // ---- Knight Day Grepher

    @Test void grepherRecoversAnEquipSpellAtTheEndPhase() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance g = d.monster("Knight Day Grepher", 0), axe = d.grave("Axe of Despair", 0);
        d.grave("Dark Hole", 0);
        normal(d, 0, g);
        d.settle();
        d.ok(0, new Action.NextPhase());
        fire(d, g, axe);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, axe));
    }

    @Test void dormantGrepherRecoversNothing() {
        RealDuel d = turn(3);
        d.monster("Knight Day Grepher", 0);
        CardInstance axe = d.grave("Axe of Despair", 0);
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, axe));
    }

    // ---- Vivid Knight

    @Test void vividKnightAnswersAnAttack() {
        RealDuel d = turn(4);
        CardInstance y = d.monster(YAMATO, 0), big = d.monster(DRAGON, 1), v = d.hand("Vivid Knight", 0);
        d.toBattle(4);
        attack(d, big, y);
        fire(d, v);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, y));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, v));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, y));
    }

    @Test void vividKnightAnswersATargetingEffectEvenWithAFullBoard() {
        RealDuel d = turn(4);
        CardInstance y = d.monster(YAMATO, 0);
        for (int i = 0; i < 4; i++) d.monster(ELF, 0);
        CardInstance v = d.hand("Vivid Knight", 0);
        CardInstance book = d.setCard("Book of Moon", 1);
        d.activate(1, book, y);
        d.activate(0, v);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, y));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, v));
    }

    @Test void vividKnightNotForADarkOrOwnTarget() {
        RealDuel d = turn(3);
        CardInstance y = d.monster(WOLF, 0), v = d.hand("Vivid Knight", 0), book = d.setCard("Book of Moon", 0);
        d.activate(0, book, y);
        assertFalse(offered(d, 0, v));
    }

    // ---- Duston Mop

    @Test void mopBlocksTributeFusionSynchroAndXyz() {
        RealDuel d = turn(3);
        CardInstance flame = d.monster("Flame Manipulator", 0), mop = d.hand("Magicalized Duston Mop", 0);
        d.hand("Masaki the Legendary Swordsman", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        extra(d, "Flame Swordsman", 0);
        assertTrue(offered(d, 0, poly));
        d.activate(0, mop, flame);
        d.settle();
        assertFalse(offered(d, 0, poly));
        CardInstance big = d.hand("Summoned Skull", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(big.uid, java.util.List.of(flame.uid))).accepted());
    }

    @Test void mopSearchesADustonOnlyWhenTheOpponentDestroysIt() {
        RealDuel d = turn(3);
        CardInstance elf = d.monster(ELF, 0), mop = d.equip("Magicalized Duston Mop", 0, elf);
        onDeck(d, "Red Duston", 0);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        d.activate(1, mst, mop);
        fire(d, mop);
        d.settle();
        assertTrue(inHand(d, 0, "Red Duston"));
    }

    @Test void mopDestroyedByItsOwnerSearchesNothing() {
        RealDuel d = turn(3);
        CardInstance elf = d.monster(ELF, 0), mop = d.equip("Magicalized Duston Mop", 0, elf), mst = d.hand("Mystical Space Typhoon", 0);
        onDeck(d, "Red Duston", 0);
        d.activate(0, mst, mop);
        d.settle();
        assertFalse(inHand(d, 0, "Red Duston"));
    }

    @Test void mopStopsAContactFusion() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance x = k.mon("X-Head Cannon", 0);
        k.mon("Y-Dragon Head", 0);
        CardInstance xy = k.extra("XY-Dragon Cannon", 0), mop = k.hand("Magicalized Duston Mop", 0);
        k.sync();
        k.act(0, mop, x);
        k.done();
        assertFalse(k.w.engine.submit(0, new Action.ProcedureSummon(xy.uid, java.util.List.of(x.uid), Action.ANY_ZONE)).accepted());
    }

    @Test void onlyOneMop() {
        RealDuel d = turn(3);
        CardInstance elf = d.monster(ELF, 0);
        d.equip("Magicalized Duston Mop", 0, elf);
        assertFalse(offered(d, 0, d.hand("Magicalized Duston Mop", 0)));
    }

    // ---- Felgrand

    @Test void felgrandNegatesAndShieldsItsTarget() {
        RealDuel d = turn(3);
        CardInstance f = xyz(d, FEL, 0, ELF, ELF), foe = d.monster("Stardust Spark Dragon", 1);
        d.activate(0, f, foe);
        d.settle();
        assertFalse(offered(d, 1, foe), "effets annulés");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "intouchable");
        assertEquals(ZoneType.GRAVEYARD, zone(d, f));
        d.endTurn();
    }

    // ---- BIG Win

    @Test void bigWinSetsTheLevelsOrCostsLifePointsOrNothing() {
        boolean[] seen = new boolean[3];
        for (int tries = 0; tries < 80 && !(seen[0] && seen[1] && seen[2]); tries++) {
            RealDuel d = new RealDuel(tries);
            d.advanceTo(3, Phase.MAIN1);
            CardInstance elf = d.monster(ELF, 0), trap = d.setCard("BIG Win!?", 0);
            int lp = d.e.state().player(0).lifePoints();
            d.activate(0, trap);
            option(d, 9);
            d.settle();
            int level = d.e.effectiveLevel(elf), lost = lp - d.e.state().player(0).lifePoints();
            if (level == 10) { seen[0] = true; assertEquals(0, lost); }
            else if (lost == 5000) seen[1] = true;
            else { seen[2] = true; assertEquals(0, lost); assertEquals(4, level); }
        }
        assertTrue(seen[0] && seen[1] && seen[2]);
    }

    // ---- Stardust Spark

    @Test void sparkSavesACardOncePerTurnIncludingSpells() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Stardust Spark Dragon", 0), elf = d.monster(ELF, 0);
        d.activate(0, s, elf);
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 0), again = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
        d.activate(0, again);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
    }

    @Test void sparkProtectsASpellTrap() {
        RealDuel d = turn(3);
        CardInstance s = d.monster("Stardust Spark Dragon", 0), trap = d.setCard("Trap Hole", 0), axe = d.equip("Axe of Despair", 0, s);
        d.activate(0, s, axe);
        d.settle();
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, axe);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, axe));
    }

    // ---- Gagagatag

    @Test void gagagatagBoostsUntilNextStandbyOncePerTurn() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Gagaga Magician", 0), b = d.monster("Gagaga Girl", 0), t = d.hand("Gagagatag", 0);
        CardInstance t2 = d.hand("Gagagatag", 0);
        int base = d.e.effectiveAtk(a);
        d.activate(0, t);
        d.settle();
        assertEquals(base + 1000, d.e.effectiveAtk(a));
        assertFalse(offered(d, 0, t2));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(base + 1000, d.e.effectiveAtk(a));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(base, d.e.effectiveAtk(a));
    }
}
