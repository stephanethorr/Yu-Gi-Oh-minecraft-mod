package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.zone;
import static com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK;
import static org.junit.jupiter.api.Assertions.*;

/** CDIP, lot D : colonnes, compteurs, Magies et Pièges. */
class CdipBatchDTest {
    /** Monstre face recto en Attaque dans une zone précise. */
    private static CardInstance at(RealDuel d, String name, int p, int seq) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.MONSTER_ZONE, p, seq);
        c.setPosition(FACE_UP_ATTACK);
        c.setTurnPlaced(0);
        return c;
    }

    private static CardInstance stAt(RealDuel d, String name, int p, int seq) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.SPELL_TRAP_ZONE, p, seq);
        c.setFaceUp(false);
        c.setTurnPlaced(0);
        return c;
    }

    private static int seq(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).sequence(); }

    @Test
    void rampagingRhynosMovesAndHitsItsColumnHarder() {
        RealDuel d = new RealDuel();
        CardInstance rhino = at(d, "Rampaging Rhynos", 0, 0), foe = at(d, "Kuriboh", 1, 3);
        d.toBattle(3);
        attack(d, 0, rhino, foe);
        d.settle();
        assertEquals(8000 - (1500 - 300), d.lp(1), "colonnes différentes");
        CardInstance face = at(d, "Kuriboh", 1, 3);
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, rhino, "move");
        d.settle();
        assertEquals(1, seq(d, rhino));
        d.toBattle(5);
        attack(d, 0, rhino, face);
        d.settle();
        assertEquals(8000 - 1200 - (2000 - 300), d.lp(1), "même colonne (1 ↔ 3) : +500");
    }

    @Test
    void stormShooterBouncesItsColumnOncePerTurn() {
        RealDuel d = new RealDuel();
        CardInstance shooter = at(d, "Storm Shooter", 0, 1), facing = at(d, "Kuriboh", 1, 3);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, shooter, "bounce");
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, facing));
        assertFalse(d.canUse(0, shooter), "1 effet par tour");
    }

    @Test
    void alienInfiltratorAttacksDirectlyFromAnEmptyColumn() {
        RealDuel d = new RealDuel();
        CardInstance alien = at(d, "Alien Infiltrator", 0, 2);
        at(d, "Blue-Eyes White Dragon", 1, 2);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, alien, "move");
        PendingDecision x = d.decision();
        for (int i = 0; i < 6 && !(x instanceof PendingDecision.SelectCards); i++) { d.settleOneForTest(); x = d.decision(); }
        d.ok(0, new Action.Select(List.of(1)));
        d.settle();
        assertEquals(3, seq(d, alien), "droite");
        d.toBattle(3);
        attack(d, 0, alien, null);
        d.settle();
        assertEquals(7200, d.lp(1));
    }

    @Test
    void senetSwitchMovesOneOfYourMonsters() {
        RealDuel d = new RealDuel();
        CardInstance m = at(d, "Kuriboh", 0, 0), senet = d.hand("Senet Switch", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, senet);
        d.settle();
        d.activate(0, d.e.state().card(senet.uid), "senet");
        d.settle();
        assertEquals(1, seq(d, m));
    }

    @Test
    void blastingFuseNeedsAFullColumn() {
        RealDuel d = new RealDuel();
        CardInstance fuse = stAt(d, "Blasting Fuse", 0, 0), mine = at(d, "Kuriboh", 0, 0), foe = at(d, "Kuriboh", 1, 4);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, fuse));
        CardInstance st = stAt(d, "Trap Hole", 1, 4);
        d.ok(0, new Action.NextPhase());
        d.untilOffered(0, fuse);
        d.activate(0, fuse);
        d.settle();
        for (CardInstance c : new CardInstance[]{mine, foe, st, fuse}) assertEquals(ZoneType.GRAVEYARD, zone(d, c), c.data.name());
    }

    @Test
    void straightFlushNeedsFiveOpposingSpellTraps() {
        RealDuel d = new RealDuel();
        CardInstance flush = d.setCard("Straight Flush", 0);
        for (int i = 0; i < 4; i++) d.setCard("Trap Hole", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, flush));
        d.setCard("Trap Hole", 1);
        d.ok(0, new Action.NextPhase());
        d.untilOffered(0, flush);
        d.activate(0, flush);
        d.settle();
        assertTrue(d.e.state().player(1).spellTraps().isEmpty());
    }

    @Test
    void flashOfTheForbiddenSpellNeedsAFullOpposingField() {
        RealDuel d = new RealDuel();
        CardInstance flash = d.hand("Flash of the Forbidden Spell", 0);
        for (int i = 0; i < 4; i++) d.monster("Kuriboh", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, flash));
        d.monster("Kuriboh", 1);
        d.activate(0, flash);
        d.settle();
        assertTrue(d.e.state().player(1).monsters().isEmpty());
    }

    private static int aCounters(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().endsWith("a_counter")).mapToInt(m -> m.value()).sum();
    }

    @Test
    void corruptionCellPlacesAnACounterAlienMarsNegatesAndCleanerRemoves() {
        RealDuel d = new RealDuel();
        CardInstance cell = d.hand("Corruption Cell \"A\"", 0), cleaner = d.hand("Counter Cleaner", 0);
        CardInstance foe = d.monster("Man Beast of Ares", 1), trigger = d.setCard("Chain Healing", 1);
        d.monster("Alien Mars", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, cell, foe);
        d.activate(1, trigger);
        d.settle();
        assertEquals(1, aCounters(d, foe));
        assertEquals(500, d.atk(foe), "Man Beast annulé par Alien Mars : la chaîne de 2 ne lui donne rien");
        d.activate(0, cleaner);
        d.settle();
        assertEquals(0, aCounters(d, foe));
        assertEquals(7500, d.lp(0));
    }

    @Test
    void ritualForegoneSummonsThenDestroys() {
        RealDuel d = new RealDuel();
        CardInstance card = d.hand("Ritual Foregone", 0), rit = d.hand("Relinquished", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, card);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rit));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(rit.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, rit));
        assertEquals(7000, d.lp(0));
    }

    @Test
    void instantFusionSummonsALowLevelFusion() {
        RealDuel d = new RealDuel();
        CardInstance card = d.hand("Instant Fusion", 0), flame = SoiBatchATest.extra(d, "Flame Swordsman", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, card);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, flame));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, flame));
    }

    @Test
    void linearAcceleratorCannonBurnsAndLocksSpells() {
        RealDuel d = new RealDuel();
        CardInstance cannon = d.hand("Linear Accelerator Cannon", 0), other = d.hand("Pot of Greed", 0);
        d.monster("Blue-Eyes White Dragon", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, cannon);
        d.settle();
        assertEquals(6500, d.lp(1));
        assertFalse(d.canUse(0, other));
    }

    @Test
    void levelDownReturnsAndRevivesTheLowerLevel() {
        RealDuel d = new RealDuel();
        CardInstance down = d.hand("Level Down!?", 0), lv6 = d.monster("Dark Lucius LV6", 0), lv4 = d.grave("Dark Lucius LV4", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, down, lv6);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lv4));
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Dark Lucius LV6")));
    }

    @Test
    void degenerateCircuitBanishesReturnedMonstersAndCostsLp() {
        RealDuel d = new RealDuel();
        CardInstance circuit = d.hand("Degenerate Circuit", 0), shooter = at(d, "Storm Shooter", 0, 1), facing = at(d, "Kuriboh", 1, 3);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, circuit);
        d.settle();
        d.activate(0, shooter, "bounce");
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, facing));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(7500, d.lp(0));
    }

    @Test
    void justiBreakSparesAttackingNormalMonsters() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Beaver Warrior", 0), foe = d.monster("Kuriboh", 1), trap = d.setCard("Justi-Break", 0);
        d.toBattle(2);
        attack(d, 1, foe, mine);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void dimensionalInversionBringsBackWhatTheOpponentBanished() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Kuriboh", 0), trap = d.setCard("Dimensional Inversion", 0), release = d.hand("Soul Release", 1);
        d.e.state().moveCard(mine, ZoneType.GRAVEYARD, 0, -1);
        CardInstance dead = d.e.state().card(mine.uid);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, release, dead);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
    }

    @Test
    void trojanBlastDestroysTheStolenMonster() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Blue-Eyes White Dragon", 0), trap = d.setCard("Trojan Blast", 0), steal = d.hand("Change of Heart", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, steal, mine);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(5000, d.lp(1));
    }

    @Test
    void cyberShadowGardnaCopiesTheAttackerThenSetsItselfAgain() {
        RealDuel d = new RealDuel();
        CardInstance gardna = d.setCard("Cyber Shadow Gardna", 0), foe = d.monster("Mystical Elf", 1);
        CardInstance summon = d.hand("Kuriboh", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NormalSummon(summon.uid, List.of(), Action.ANY_ZONE));
        d.untilOffered(0, gardna);
        d.activate(0, gardna);
        d.passAll();
        PgdBatchATest.option(d, "ygocraft.option.defense");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gardna));
        d.ok(1, new Action.NextPhase());
        for (int i = 0; i < 6 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) d.settleOneForTest();
        attack(d, 1, foe, d.e.state().card(gardna.uid));
        d.settle();
        assertEquals(800, d.atk(gardna));
        assertEquals(2000, d.e.effectiveDef(d.e.state().card(gardna.uid)));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gardna), "DEF copiée > ATK : pas détruit");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, gardna));
    }

    @Test
    void blackHornOfHeavenNegatesASingleSpecialSummon() {
        RealDuel d = new RealDuel();
        CardInstance horn = d.setCard("Black Horn of Heaven", 0), dragon = d.hand("Cyber Dragon", 1);
        d.monster("Kuriboh", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.ProcedureSummon(dragon.uid, List.of(), Action.ANY_ZONE));
        d.untilOffered(0, horn);
        d.activate(0, horn);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
        assertTrue(d.e.state().player(1).monsters().isEmpty());
    }
}
