package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Duelist Revolution, lot E : Draco-Equiste, Golem Dragon, Alligator's Sword Dragon, Shooting Star et Red Nova. */
class DrevEDragonTest {
    @Test
    void golemDragonShieldsTheOtherDragons() {
        RealDuel d = new RealDuel();
        CardInstance golem = d.monster("Golem Dragon", 0, DEF), baby = d.monster("Baby Dragon", 0), skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(skull.uid, baby.uid)).accepted());
        assertFalse(d.submit(1, new Action.DeclareAttack(skull.uid, Action.DeclareAttack.DIRECT)).accepted());
        attack(d, skull, golem);
    }

    @Test
    void alligatorAttacksDirectlyOnlyOverEarthWaterFire() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Alligator's Sword Dragon", 0), earth = d.monster("Beaver Warrior", 1);
        CardInstance dark = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.e.state().moveCard(dark, ZoneType.GRAVEYARD, 1, -1);
        d.ok(0, new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT));
        assertNotNull(earth);
    }

    @Test
    void dracoIsFusionSummonedCopiesAndReflectsEffectDamage() {
        RealDuel d = turn(3);
        CardInstance stardust = d.monster("Stardust Dragon", 0), warrior = d.monster("Junk Synchron", 0);
        CardInstance draco = extra(d, "Dragon Knight Draco-Equiste", 0), poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, draco));
        assertEquals(ZoneType.GRAVEYARD, zone(d, stardust));
        assertEquals(ZoneType.GRAVEYARD, zone(d, warrior));
        d.activate(0, draco, "copy", stardust);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, stardust));
        assertEquals("Stardust Dragon", now(d, draco).nameOverride());
        assertFalse(d.offer(0, draco, "copy").isPresent());
        d.advanceTo(4, Phase.MAIN1);
        assertNull(now(d, draco).nameOverride());
        d.activate(1, d.hand("Hinotama", 1));
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(7500, d.lp(1));
    }

    @Test
    void dracoInDefenseDoesNotReflect() {
        RealDuel d = turn(2);
        d.monster("Dragon Knight Draco-Equiste", 0, DEF);
        d.activate(1, d.hand("Hinotama", 1));
        d.settle();
        assertEquals(7500, d.lp(0));
    }

    @Test
    void shootingStarNeedsASynchroTunerAndStardust() {   // aucun Syntoniseur Synchro dans les données : carte factice
        var tuner = com.ygocraft.engine.card.CardData.monster(1L, "Tuner Synchro", new com.ygocraft.engine.card.MonsterData(
                com.ygocraft.engine.card.MonsterFrame.SYNCHRO, java.util.Set.of(com.ygocraft.engine.card.MonsterAbility.TUNER),
                com.ygocraft.engine.card.Attribute.LIGHT, com.ygocraft.engine.card.MonsterRace.MACHINE, 2, 200, 1500), "");
        var star = RealDuel.card("Shooting Star Dragon");
        var levels = java.util.List.of(2, 8);
        assertTrue(com.ygocraft.engine.summon.MaterialRules.synchro(star, java.util.List.of(tuner, RealDuel.card("Stardust Dragon")), levels));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.synchro(star,
                java.util.List.of(RealDuel.card("Junk Synchron"), RealDuel.card("Stardust Dragon")), levels), "Syntoniseur non Synchro");
        assertFalse(com.ygocraft.engine.summon.MaterialRules.synchro(star, java.util.List.of(tuner, RealDuel.card("Red Dragon Archfiend")), levels));
    }

    @Test
    void shootingStarAttacksOncePerTunerExcavated() {
        RealDuel d = turn(3);
        CardInstance star = d.monster("Shooting Star Dragon", 0);
        d.activate(0, star, "excavate");
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(star.uid, Action.DeclareAttack.DIRECT)).accepted(), "aucun Syntoniseur");
        d = turn(3);
        star = d.monster("Shooting Star Dragon", 0);
        for (CardInstance c : java.util.List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.HAND, 0, -1);
        for (int i = 0; i < 5; i++) d.deck(i < 2 ? "Junk Synchron" : "Beaver Warrior", 0);
        d.activate(0, star, "excavate");
        d.settle();
        d.toBattle(3);
        for (int i = 0; i < 2; i++) {
            d.ok(0, new Action.DeclareAttack(star.uid, Action.DeclareAttack.DIRECT));
            d.settle();
        }
        assertEquals(8000 - 6600, d.lp(1));
        assertFalse(d.submit(0, new Action.DeclareAttack(star.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void shootingStarNegatesADestroyingCard() {
        RealDuel d = turn(3);
        CardInstance star = d.monster("Shooting Star Dragon", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.untilOffered(0, star);
        d.activate(0, star, "shield");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, star));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
    }

    @Test
    void shootingStarDodgesAnAttackAndReturnsAtTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance star = d.monster("Shooting Star Dragon", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        star.markProperlySummoned();
        d.toBattle(2);
        attack(d, big, star);
        d.untilOffered(0, star);
        d.activate(0, star, "dodge", big);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, star));
        assertEquals(8000, d.lp(0));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, star));
    }

    @Test
    void redNovaNeedsTwoTunersAndRedDragonArchfiend() {
        RealDuel d = turn(3);
        CardInstance red = d.monster("Red Dragon Archfiend", 0), a = d.monster("Junk Synchron", 0), b = d.monster("Turbo Synchron", 0);
        CardInstance nova = extra(d, "Red Nova Dragon", 0);
        SynchroTest.synchro(d, nova, red, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, nova));
        assertEquals(3500 + 1000, d.atk(nova));
    }

    @Test
    void redNovaSurvivesOpponentEffectsAndDodges() {
        RealDuel d = turn(2);
        CardInstance nova = d.monster("Red Nova Dragon", 0);
        nova.markProperlySummoned();
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, nova));
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, big, nova);
        d.untilOffered(0, nova);
        d.activate(0, nova, "dodge", big);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, nova));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, nova));
    }
}
