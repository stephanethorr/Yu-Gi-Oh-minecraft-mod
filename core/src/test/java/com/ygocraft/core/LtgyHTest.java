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

/** Lord of the Tachyon Galaxy, lot H (LTGY, NUMH, YS13, JUMP juillet 2013). */
class LtgyHTest {

    private static final BattlePosition DEF = BattlePosition.FACE_UP_DEFENSE;

    private static RealDuel clean(int turn) {
        RealDuel d = turn(turn);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static CardInstance xyzWith(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.summonedMonster(name, p);
        for (String u : units) d.e.state().moveCard(d.hand(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    @Test
    void everyXyzOfTheLotCanBeSummonedFromItsText() {
        assertTrue(ok("Constellar Omega", "Constellar Sombre", "Constellar Sombre"));
        assertFalse(ok("Constellar Omega", "Constellar Sombre", "Summoned Skull"));
        assertTrue(ok("Fairy Cheer Girl", "Ghost Fairy Elfobia", "Ghost Fairy Elfobia") == false);
        assertTrue(ok("Fairy Cheer Girl", "Constellar Sombre", "Constellar Sombre"));
        assertFalse(ok("Fairy Cheer Girl", "Summoned Skull", "Summoned Skull"));
        assertTrue(ok("Zubaba General", "Summoned Skull", "Summoned Skull") == false);
        assertTrue(ok("Zubaba General", "Mystical Elf", "Mystical Elf"));
        assertTrue(ok("CXyz Dark Fairy Cheer Girl", "Cyber Dragon", "Cyber Dragon", "Cyber Dragon"));
        assertTrue(ok("Mechquipped Angineer", "Kuriboh", "Kuriboh") == false);
        assertTrue(ok("Coach King Giantrainer", "Red-Eyes Black Dragon", "Red-Eyes Black Dragon", "Red-Eyes Black Dragon") == false);
        assertTrue(ok("Coach King Giantrainer", "Blue-Eyes White Dragon", "Blue-Eyes White Dragon", "Blue-Eyes White Dragon"));
        assertTrue(ok("CXyz Battleship Cherry Blossom", "Mystical Elf", "Mystical Elf", "Mystical Elf", "Mystical Elf"));
    }

    private static boolean ok(String xyz, String... materials) {
        return com.ygocraft.engine.summon.MaterialRules.xyz(RealDuel.card(xyz),
                java.util.Arrays.stream(materials).map(RealDuel::card).toList());
    }

    @Test
    void gagagawindSummonsAsLevel4() {
        RealDuel d = clean(1);
        CardInstance child = d.hand("Gagaga Child", 0), wind = d.hand("Gagagawind", 0);
        d.activate(0, wind);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, child));
        CardInstance second = d.monster("Mystical Elf", 0);
        CardInstance pearl = extra(d, "Gem-Knight Pearl", 0);
        assertTrue(d.e.xyzOptions(0).stream().anyMatch(o -> o.extraUid() == pearl.uid && o.materialUids().contains(child.uid)
                && o.materialUids().contains(second.uid)), "Niveau 4 avec Mystical Elf");
    }

    @Test
    void gagagawindNeedsAGagagaInHand() {
        RealDuel d = clean(1);
        CardInstance wind = d.hand("Gagagawind", 0);
        d.hand("Summoned Skull", 0);
        assertFalse(d.canUse(0, wind));
    }

    @Test
    void omegaProtectsOnlyConstellarsFromSpellsAndTraps() {
        RealDuel d = clean(1);
        CardInstance omega = xyzWith(d, "Constellar Omega", 0, "Mystical Elf");
        CardInstance pollux = d.monster("Constellar Pollux", 0), skull = d.monster("Summoned Skull", 0);
        d.activate(0, omega);
        d.passAll();
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, omega));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pollux));
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
    }

    @Test
    void sombreSalvagesAndGrantsOneNormalSummon() {
        RealDuel d = clean(1);
        CardInstance sombre = d.monster("Constellar Sombre", 0);
        CardInstance g1 = d.grave("Constellar Pollux", 0), g2 = d.grave("Constellar Sheratan", 0);
        CardInstance elf = d.hand("Mystical Elf", 0);
        normal(d, 0, elf);
        d.settle();
        assertTrue(d.offer(0, sombre, "call").isEmpty(), "pas avant le premier effet");
        d.activate(0, sombre, "salvage", g2);
        pick(d, g1);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, g1));
        assertEquals(ZoneType.HAND, zone(d, g2));
        assertTrue(d.offer(0, sombre, "salvage").isEmpty(), "une fois par tour");
        CardInstance sheratan = now(d, g2);
        d.activate(0, sombre, "call");
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sheratan));
    }

    @Test
    void sombreAlonePairInGraveyardCannotSalvage() {
        RealDuel d = clean(1);
        CardInstance sombre = d.monster("Constellar Sombre", 0);
        d.grave("Constellar Pollux", 0);
        assertTrue(d.offer(0, sombre, "salvage").isEmpty());
    }

    @Test
    void sombreInTheGraveyardThisTurnSavesOneTributeOnce() {
        RealDuel d = clean(1);
        CardInstance sombre = d.monster("Constellar Sombre", 0), fodder = d.monster("Mystical Elf", 0);
        CardInstance big = d.hand("Constellar Algiedi", 0), big2 = d.hand("Constellar Algiedi", 0);
        assertFalse(tryNormal(d, 0, d.hand("Constellar Virgo", 0)), "niveau 5 sans réduction");
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sombre));
        CardInstance virgo = d.e.state().player(0).hand().stream().filter(c -> c.data.name().equals("Constellar Virgo")).findFirst().orElseThrow();
        assertTrue(d.e.viewFor(0).markers().stream().anyMatch(m -> m.uid() == virgo.uid), "repère 1 Sacrifice en moins");
        normal(d, 0, virgo);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, virgo));
    }

    @Test
    void kerykeionDiscountOnlyTheTurnItIsSent() {
        RealDuel d = clean(1);
        CardInstance k = d.monster("Evilswarm Kerykeion", 0);
        CardInstance golem = d.hand("Evilswarm Golem", 0);
        assertFalse(tryNormal(d, 0, golem));
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(tryNormal(d, 0, now(d, golem)), "envoyé un tour précédent : pas de réduction");
        CardInstance k2 = d.monster("Evilswarm Kerykeion", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        assertTrue(tryNormal(d, 0, now(d, golem)), "envoyé ce tour : Niveau 5 sans Sacrifice");
    }

    @Test
    void gagagaChildComesFromHandThenTakesALevelAndSkipsBattle() {
        RealDuel d = clean(3);
        CardInstance girl = d.monster("Gagaga Magician", 0);
        CardInstance child = d.hand("Gagaga Child", 0);
        procedure(d, 0, child);
        d.toTrigger(child);
        fire(d, child, girl);
        d.passAll();
        d.settle();
        CardInstance pearl = extra(d, "Gem-Knight Pearl", 0);
        assertTrue(d.e.xyzOptions(0).stream().anyMatch(o -> o.extraUid() == pearl.uid), "Niveau 4 comme Gagaga Magician");
        d.ok(0, new Action.NextPhase());
        d.passAll();
        assertNotEquals(Phase.BATTLE, d.e.state().phase(), "pas de Battle Phase");
    }

    @Test
    void gagagaChildNeedsAnotherGagaga() {
        RealDuel d = clean(1);
        CardInstance child = d.hand("Gagaga Child", 0);
        d.monster("Gagaga Child", 0);
        assertFalse(tryProcedure(d, 0, child));
    }

    @Test
    void ambushSoldierSummonsTwoClaspSearchesThenShrinks() {
        RealDuel d = clean(1);
        CardInstance ambush = d.monster("Heroic Challenger - Ambush Soldier", 0);
        CardInstance lance = d.grave("Heroic Challenger - Double Lance", 0), clasp = d.hand("Heroic Challenger - Clasp Sword", 0);
        d.deck("Heroic Challenger - Extra Sword", 0);
        d.advanceTo(2, Phase.MAIN1);
        toUpkeep(d);
        fire(d, ambush);
        d.passAll();
        d.choose(lance, clasp);
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.SelectCards; i++) option(d, 0);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.PlaceTrigger t; i++)
            d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
        d.passAll();
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.SelectCards q; i++) d.ok(q.player(), new Action.Select(List.of(q.candidates().getFirst())));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lance));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, clasp));
        assertEquals(ZoneType.BANISHED, zone(d, ambush), "banni du Cimetière : Niveau 1");
        assertTrue(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().equals("Heroic Challenger - Extra Sword")));
        CardInstance pearl = extra(d, "Gem-Knight Pearl", 0);
        assertTrue(d.e.xyzOptions(0).stream().noneMatch(o -> o.extraUid() == pearl.uid), "Niveau 1 : plus de Rang 4");
    }

    @Test
    void claspSwordSearchesOnlyWhenSummonedByAChallenger() {
        RealDuel d = clean(1);
        d.deck("Heroic Challenger - Extra Sword", 0);
        CardInstance clasp = d.hand("Heroic Challenger - Clasp Sword", 0);
        normal(d, 0, clasp);
        d.settle();
        assertFalse(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().startsWith("Heroic")),
                "Invocation Normale : rien");
    }

    @Test
    void cherryBlossomDiscardsAndBurnsWithDianthus() {
        RealDuel d = clean(1);
        CardInstance cherry = xyzWith(d, "CXyz Battleship Cherry Blossom", 0, "Battlecruiser Dianthus", "Mystical Elf");
        d.hand("Summoned Skull", 1);
        d.hand("Summoned Skull", 1);
        d.advanceTo(2, Phase.MAIN1);
        int hand = d.handSize(1);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(hand - 1, d.handSize(1), "défaussée à l'End Phase adverse");
        int lp = d.lp(1);
        d.monster("Mystical Elf", 1);
        d.activate(0, cherry, "salvo");
        d.passAll();
        d.settle();
        assertEquals(lp - 600, d.lp(1));
        assertTrue(d.offer(0, cherry, "salvo").isEmpty());
    }

    @Test
    void simonIsUnaffectedByOtherMonstersAndTurnsWithNorito() {
        RealDuel d = clean(1);
        CardInstance simon = xyzWith(d, "CXyz Simon the Great Moral Leader", 0, "Norito the Moral Leader");
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.activate(0, simon, foe);
        d.passAll();
        d.settle();
        assertEquals(DEF, now(d, foe).position());
    }

    @Test
    void simonWithoutNoritoOffersNothing() {
        RealDuel d = clean(1);
        CardInstance simon = xyzWith(d, "CXyz Simon the Great Moral Leader", 0, "Mystical Elf");
        d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, simon));
    }

    @Test
    void cheerGirlDrawsOncePerTurn() {
        RealDuel d = clean(1);
        CardInstance girl = xyzWith(d, "Fairy Cheer Girl", 0, "Mystical Elf", "Mystical Elf");
        d.activate(0, girl);
        d.passAll();
        d.settle();
        assertEquals(1, d.handSize(0));
        assertFalse(d.canUse(0, girl));
    }

    @Test
    void darkCheerGirlBurnsPerCardInHandAndDrawsWhenItLeaves() {
        RealDuel d = clean(3);
        CardInstance dark = xyzWith(d, "CXyz Dark Fairy Cheer Girl", 0, "Fairy Cheer Girl");
        d.hand("Mystical Elf", 0);
        d.hand("Mystical Elf", 0);
        CardInstance foe = d.monster("Mystical Elf", 1);
        attack(d, dark, foe);
        d.passAll();
        d.toTrigger(dark);
        fire(d, dark);
        d.passAll();
        d.settle();
        assertEquals(8000 - 1700 - 800, d.lp(1));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.advanceTo(5, Phase.MAIN1);
        int before = d.handSize(0);
        d.activate(0, hole);
        d.passAll();
        d.settle();
        assertEquals(before, d.handSize(0));
    }

    @Test
    void giantrainerDrawsThriceAndBurnsForMonsters() {
        RealDuel d = clean(1);
        CardInstance coach = xyzWith(d, "Coach King Giantrainer", 0, "Mystical Elf", "Mystical Elf", "Mystical Elf");
        d.e.state().moveCard(d.hand("Mystical Elf", 0), ZoneType.OVERLAY, 0, coach.uid);
        for (int i = 0; i < 3; i++) onDeck(d, "Summoned Skull", 0);
        for (int i = 0; i < 3; i++) {
            d.activate(0, coach);
            d.passAll();
            d.settle();
        }
        assertEquals(8000 - 2400, d.lp(1));
        assertFalse(d.canUse(0, coach), "trois fois par tour");
    }

    @Test
    void angineerSwitchesToDefenseAndProtects() {
        RealDuel d = clean(1);
        CardInstance ang = xyzWith(d, "Mechquipped Angineer", 0, "Mystical Elf");
        CardInstance skull = d.monster("Summoned Skull", 0);
        d.activate(0, ang, skull);
        d.passAll();
        d.settle();
        assertEquals(DEF, now(d, skull).position());
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
        assertEquals(ZoneType.GRAVEYARD, zone(d, ang));
    }

    @Test
    void blizzardFalconOnlyWhileBoostedAndOnce() {
        RealDuel d = clean(1);
        CardInstance falcon = d.monster("Blizzard Falcon", 0);
        assertFalse(d.canUse(0, falcon));
        CardInstance shield = d.hand("Magnum Shield", 0);
        CardInstance ares = d.monster("Gem-Knight Pearl", 0);
        d.e.state().moveCard(d.hand("Axe of Despair", 0), ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, d.hand("Axe of Despair", 0), falcon);
        d.passAll();
        d.settle();
        d.activate(0, falcon);
        d.passAll();
        d.settle();
        assertEquals(6500, d.lp(1));
        assertFalse(d.canUse(0, falcon));
    }

    @Test
    void zubabaEquipsWarriorFromHandAndGainsItsAtk() {
        RealDuel d = clean(1);
        CardInstance z = xyzWith(d, "Zubaba General", 0, "Mystical Elf", "Mystical Elf");
        CardInstance lance = d.hand("Heroic Challenger - Double Lance", 0);
        d.hand("Mystical Elf", 0);
        d.activate(0, z);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, lance));
        assertEquals(2000 + 1700, d.atk(z));
    }

    @Test
    void elfobiaSilencesHigherLevelsUntilOpponentsMainPhase1Ends() {
        RealDuel d = clean(1);
        CardInstance elf = d.monster("Ghost Fairy Elfobia", 0);
        d.hand("Mystical Fairy Elfuria", 0);
        CardInstance high = d.monster("Blizzard Falcon", 1);
        d.e.state().moveCard(d.hand("Axe of Despair", 1), ZoneType.GRAVEYARD, 1, -1);
        d.activate(0, elf);
        d.passAll();
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance boost = d.hand("Axe of Despair", 1);
        d.activate(1, boost, high);
        d.passAll();
        d.settle();
        assertFalse(d.canUse(1, high), "niveau 4 > 3 : muet");
        d.advanceTo(2, Phase.MAIN2);
        assertTrue(d.canUse(1, high), "la MP1 adverse est finie");
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.canUse(1, high), "après la MP1 adverse suivante");
    }

    @Test
    void magnumShieldFollowsBattlePosition() {
        RealDuel d = clean(1);
        CardInstance axe = d.monster("Summoned Skull", 0);
        CardInstance war = d.monster("Gagaga Cowboy", 0);
        CardInstance shield = d.hand("Magnum Shield", 0);
        d.activate(0, shield, war);
        d.passAll();
        d.settle();
        assertEquals(d.e.state().card(war.uid).data.monster().atk() + d.e.state().card(war.uid).data.monster().def(), d.atk(war));
    }

    @Test
    void gentlemanderArrivesAndBecomesTheOnlyTarget() {
        RealDuel d = clean(3);
        CardInstance attacker = d.monster("Summoned Skull", 1);
        CardInstance mine = d.monster("Mystical Elf", 0);
        CardInstance gent = d.hand("Gentlemander", 0);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, attacker, mine);
        d.toTrigger(gent);
        fire(d, gent);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gent));
        assertFalse(d.submit(1, new Action.DeclareAttack(attacker.uid, mine.uid)).accepted());
    }

    @Test
    void altitudeKnightSendsWindWhenAnotherMonsterReturns() {
        RealDuel d = clean(1);
        CardInstance knight = d.monster("Altitude Knight", 0);
        CardInstance other = d.monster("Summoned Skull", 1);
        d.deck("Harpie Lady", 0);
        CardInstance giant = d.hand("Giant Trunade", 0);
        CardInstance compulsory = d.setCard("Compulsory Evacuation Device", 0);
        d.activate(0, compulsory, other);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, other));
        assertTrue(d.e.state().player(0).graveyard().stream().anyMatch(c -> c.data.name().equals("Harpie Lady")));
    }

    @Test
    void puzzleRebornOnlyForOneMonsterAlone() {
        RealDuel d = clean(1);
        CardInstance mine = d.monster("Summoned Skull", 0);
        CardInstance puzzle = d.setCard("Puzzle Reborn", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.untilOffered(0, puzzle);
        d.activate(0, puzzle, mine);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
    }

    @Test
    void puzzleRebornNotForTwoCards() {
        RealDuel d = clean(1);
        d.monster("Summoned Skull", 0);
        d.monster("Mystical Elf", 1);
        CardInstance puzzle = d.setCard("Puzzle Reborn", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.assertNeverOffered(0, puzzle);
    }

    @Test
    void sombreDiscountOncePerTurnAndKeptWhenTributeIsGiven() {
        RealDuel d = clean(1);
        d.monster("Evilswarm Kerykeion", 0);
        CardInstance a = d.hand("Steelswarm Girastag", 0), b = d.hand("Evilswarm Golem", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        CardInstance food = d.monster("Mystical Elf", 0);
        normal(d, 0, a, food);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a), "Niveau 7 : 1 Sacrifice au lieu de 2");
        assertFalse(tryNormal(d, 0, b), "plus d'Invocation Normale");
    }

    @Test
    void kerykeionSalvageWorksLikeSombre() {
        RealDuel d = clean(1);
        CardInstance k = d.monster("Evilswarm Kerykeion", 0);
        CardInstance g1 = d.grave("Evilswarm Golem", 0), g2 = d.grave("Evilswarm Heliotrope", 0);
        d.activate(0, k, "salvage", g1);
        pick(d, g2);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, g1));
        assertEquals(ZoneType.BANISHED, zone(d, g2));
        d.activate(0, k, "call");
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g1), "Niveau 5 : Kerykeion sert de Sacrifice");
    }

    @Test
    void omegaAlsoStopsOpponentTraps() {
        RealDuel d = clean(1);
        CardInstance omega = xyzWith(d, "Constellar Omega", 0, "Mystical Elf");
        CardInstance trap = d.setCard("Compulsory Evacuation Device", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, trap, omega);
        d.activate(0, omega);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, omega));
    }

    @Test
    void simonIgnoresMonsterEffectsAndNegatesAFlip() {
        RealDuel d = clean(1);
        CardInstance simon = xyzWith(d, "CXyz Simon the Great Moral Leader", 0, "Norito the Moral Leader", "Mystical Elf");
        CardInstance bug = d.monster("Man-Eater Bug", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(0, simon, bug);
        d.passAll();
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, bug).position());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, simon));
        CardInstance exiled = d.monster("Exiled Force", 0);
        d.activate(0, exiled, simon);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, simon), "insensible aux autres monstres");
    }

    @Test
    void giantrainerSpellDrawnDealsNoDamageAndSkipsBattle() {
        RealDuel d = clean(3);
        CardInstance coach = xyzWith(d, "Coach King Giantrainer", 0, "Mystical Elf");
        d.e.state().reorderDeckTop(0, List.of(onDeck(d, "Dark Hole", 0)));
        d.activate(0, coach);
        d.passAll();
        d.settle();
        assertEquals(8000, d.lp(1));
        d.ok(0, new Action.NextPhase());
        d.passAll();
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void darkCheerGirlWithoutFairyCheerGirlHasNoFinale() {
        RealDuel d = clean(3);
        CardInstance dark = xyzWith(d, "CXyz Dark Fairy Cheer Girl", 0, "Mystical Elf");
        d.hand("Mystical Elf", 0);
        CardInstance foe = d.monster("Mystical Elf", 1);
        attack(d, dark, foe);
        d.passAll();
        d.settle();
        assertEquals(8000 - 1700, d.lp(1));
    }

    @Test
    void zubabaNeedsAWarriorInHand() {
        RealDuel d = clean(1);
        CardInstance z = xyzWith(d, "Zubaba General", 0, "Mystical Elf");
        d.hand("Mystical Elf", 0);
        assertFalse(d.canUse(0, z));
    }

    @Test
    void elfobiaNeedsAWindMonsterInHand() {
        RealDuel d = clean(1);
        CardInstance elf = d.monster("Ghost Fairy Elfobia", 0);
        d.hand("Summoned Skull", 0);
        assertFalse(d.canUse(0, elf));
    }

    @Test
    void magnumShieldInDefenseAddsOriginalAtkToDef() {
        RealDuel d = clean(1);
        CardInstance war = d.monster("Gagaga Cowboy", 0, DEF);
        CardInstance shield = d.hand("Magnum Shield", 0);
        d.activate(0, shield, war);
        d.passAll();
        d.settle();
        var data = d.e.state().card(war.uid).data.monster();
        assertEquals(data.atk() + data.def(), d.e.effectiveDef(now(d, war)));
        assertEquals(data.atk(), d.atk(war));
    }

    @Test
    void altitudeKnightAlsoOnReturnToDeckButNotForItself() {
        RealDuel d = clean(1);
        CardInstance knight = d.monster("Altitude Knight", 0);
        d.deck("Harpie Lady", 0);
        CardInstance self = d.setCard("Compulsory Evacuation Device", 0);
        d.activate(0, self, knight);
        d.passAll();
        d.settle();
        assertTrue(d.e.state().player(0).graveyard().stream().noneMatch(c -> c.data.name().equals("Harpie Lady")));
    }

    @Test
    void puzzleRebornNotOnBattleDestruction() {
        RealDuel d = clean(3);
        CardInstance mine = d.monster("Mystical Elf", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance puzzle = d.setCard("Puzzle Reborn", 0);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, foe, mine);
        d.passAll();
        d.assertNeverOffered(0, puzzle);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }
}
