package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.GlasHelp.*;
import static org.junit.jupiter.api.Assertions.*;

/** GLAS : les « Cloudian ». */
class GlasCloudianTest {
    @Test
    void cloudiansResistBattleButBreakInDefense() {
        for (String name : new String[]{"Cloudian - Acid Cloud", "Cloudian - Cirrostratus", "Cloudian - Altus", "Cloudian - Turbulence",
                "Cloudian - Nimbusman", "Cloudian - Eye of the Typhoon"}) {
            RealDuel d = new RealDuel();
            CardInstance mine = d.monster(name, 0);
            CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
            d.toBattle(3);
            attack(d, 0, mine, foe);
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine), name + " survit au combat");
            CardInstance posed = d.monster(name, 0, BattlePosition.FACE_UP_DEFENSE);
            d.advanceTo(4, com.ygocraft.engine.phase.Phase.MAIN1);
            assertEquals(ZoneType.GRAVEYARD, zone(d, posed), name + " face recto en Défense : détruit");
        }
    }

    @Test
    void acidAndCirrostratusGatherFogAndDestroy() {
        RealDuel d = new RealDuel();
        CardInstance other = d.monster("Cloudian - Smoke Ball", 0);
        CardInstance acid = d.hand("Cloudian - Acid Cloud", 0);
        CardInstance trap = d.setCard("No Entry!!", 1);
        d.advanceTo(1, com.ygocraft.engine.phase.Phase.MAIN1);
        summon(d, 0, acid);
        d.settle();
        assertEquals(2, fog(d, acid), "2 Cloudian sur le Terrain");
        d.activate(0, acid, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(0, fog(d, acid));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));

        RealDuel c = new RealDuel();
        c.monster("Cloudian - Smoke Ball", 0);
        CardInstance cirro = c.hand("Cloudian - Cirrostratus", 0), foe = c.monster("Blue-Eyes White Dragon", 1);
        c.advanceTo(1, com.ygocraft.engine.phase.Phase.MAIN1);
        summon(c, 0, cirro);
        c.settle();
        c.activate(0, cirro, foe);
        c.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(c, foe));
    }

    @Test
    void altusSpendsFogFromAnywhereToMakeTheOpponentDiscard() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Cloudian - Smoke Ball", 0), b = d.monster("Cloudian - Ghost Fog", 0);
        CardInstance altus = d.hand("Cloudian - Altus", 0);
        d.advanceTo(1, com.ygocraft.engine.phase.Phase.MAIN1);
        summon(d, 0, altus);
        d.settle();
        assertEquals(3, fog(d, altus));
        int hand = d.handSize(1);
        d.activate(0, altus);
        d.settle();
        assertEquals(hand - 1, d.handSize(1));
        assertEquals(0, fog(d, altus));
    }

    @Test
    void turbulenceCallsASmokeBall() {
        RealDuel d = new RealDuel();
        CardInstance t = d.hand("Cloudian - Turbulence", 0);
        CardInstance ball = d.grave("Cloudian - Smoke Ball", 1);
        d.advanceTo(1, com.ygocraft.engine.phase.Phase.MAIN1);
        summon(d, 0, t);
        d.settle();
        d.activate(0, t);
        d.settle();
        assertNotNull(d.where(1, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Cloudian - Smoke Ball")).stream().findFirst().orElse(null));
        assertEquals(0, ball.controller(), "chez celui qui l'invoque");
    }

    @Test
    void nimbusmanAcceptsAnyNumberOfWaterTributesAndGrows() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Cloudian - Smoke Ball", 0), b = d.monster("Cloudian - Ghost Fog", 0);
        CardInstance n = d.hand("Cloudian - Nimbusman", 0);
        d.advanceTo(1, com.ygocraft.engine.phase.Phase.MAIN1);
        summon(d, 0, n, a, b);
        d.settle();
        assertEquals(2, fog(d, n));
        assertEquals(2000, d.atk(n));
    }

    @Test
    void sheepCloudLeavesTwoTokensThatOnlyPayForCloudians() {
        RealDuel d = new RealDuel();
        CardInstance sheep = d.monster("Cloudian - Sheep Cloud", 1);
        CardInstance att = d.monster("Blue-Eyes White Dragon", 0);
        d.toBattle(3);
        attack(d, 0, att, sheep);
        var tokens = d.e.state().player(1).monsters();
        assertEquals(2, tokens.size());
        d.advanceTo(4, com.ygocraft.engine.phase.Phase.MAIN1);
        CardInstance big = d.hand("Gil Garth", 1), dino = d.hand("Gladiator Beast Spartacus", 1);
        assertFalse(d.submit(1, new Action.NormalSummon(dino.uid, java.util.List.of(tokens.getFirst().uid), Action.ANY_ZONE)).accepted(), "pas un Cloudian");
        CardInstance cloudy = d.hand("Cloudian - Nimbusman", 1);
        summon(d, 1, cloudy, tokens.getFirst());
    }

    @Test
    void poisonCloudKillsItsKiller() {
        RealDuel d = new RealDuel();
        CardInstance poison = d.monster("Cloudian - Poison Cloud", 1), att = d.monster("Blue-Eyes White Dragon", 0);
        d.toBattle(3);
        int lp = d.lp(0);
        attack(d, 0, att, poison);
        assertEquals(ZoneType.GRAVEYARD, zone(d, att));
        assertEquals(lp - 800, d.lp(0));
    }

    @Test
    void ghostFogDistributesFogAndStopsBattleDamage() {
        RealDuel d = new RealDuel();
        CardInstance ghost = d.monster("Cloudian - Ghost Fog", 1), att = d.monster("Cloudian - Smoke Ball", 0);
        CardInstance witness = d.monster("Beaver Warrior", 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 0);
        d.toBattle(3);
        int lp = d.lp(1);
        attack(d, 0, big, ghost);
        assertEquals(lp, d.lp(1), "aucun dommage de combat");
        assertEquals(8, d.e.state().monstersOnField().stream().mapToInt(c -> fog(d, c)).sum(), "niveau du destructeur");
    }

    @Test
    void typhoonTurnsNonCloudiansWhenItAttacks() {
        RealDuel d = new RealDuel();
        CardInstance t = d.monster("Cloudian - Eye of the Typhoon", 0), foe = d.monster("Gladiator Beast Alexander", 1);
        d.e.state().card(foe.uid).addStatModifier(0, 3000);
        CardInstance ball = d.monster("Cloudian - Smoke Ball", 0);
        d.toBattle(3);
        attack(d, 0, t, foe);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.e.state().card(foe.uid).position());
        assertEquals(BattlePosition.FACE_UP_ATTACK, d.e.state().card(ball.uid).position());
    }

    @Test
    void summonCloudBringsACloudianAndDiesIfFromTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance cloud = d.hand("Summon Cloud", 0);
        CardInstance ball = d.grave("Cloudian - Smoke Ball", 0);
        d.advanceTo(1, com.ygocraft.engine.phase.Phase.MAIN1);
        d.activate(0, cloud);
        d.settle();
        d.activate(0, cloud);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ball));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cloud));
    }

    @Test
    void diamondDustCycloneDrawsOneCardPerFourCounters() {
        RealDuel d = new RealDuel();
        CardInstance n = d.hand("Cloudian - Nimbusman", 0);
        CardInstance squall = d.hand("Cloudian Squall", 0), dust = d.setCard("Diamond-Dust Cyclone", 0);
        CardInstance target = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(1, com.ygocraft.engine.phase.Phase.MAIN1);
        d.activate(0, squall);
        d.settle();
        for (int turn = 3; turn <= 9; turn += 2) d.advanceTo(turn, com.ygocraft.engine.phase.Phase.MAIN1);
        assertEquals(4, fog(d, target), "un compteur à chacune de vos Standby Phases");
        int hand = d.handSize(0);
        d.activate(0, dust, target);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void luckyCloudDrawsTwoAfterTwoSameNameCloudians() {
        RealDuel d = new RealDuel();
        CardInstance lucky = d.hand("Lucky Cloud", 0);
        CardInstance a = d.hand("Cloudian - Smoke Ball", 0), b = d.hand("Cloudian - Smoke Ball", 0);
        d.advanceTo(1, com.ygocraft.engine.phase.Phase.MAIN1);
        summon(d, 0, a);
        d.settle();
        CardInstance ss = d.hand("Summon Cloud", 0);
        d.activate(0, lucky);
        d.settle();
        d.activate(0, ss);
        d.settle();
        d.e.state().moveCard(a, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, ss);
        d.settle();
        int deck = d.e.state().player(0).deck().size();
        d.advanceTo(2, com.ygocraft.engine.phase.Phase.MAIN1);
        assertEquals(deck - 2, d.e.state().player(0).deck().size(), "2 « Smoke Ball » Invoquées ce tour : 2 cartes");
    }

    @Test
    void fogControlTributesACloudianToPlaceThree() {
        RealDuel d = new RealDuel();
        CardInstance ball = d.monster("Cloudian - Smoke Ball", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance fc = d.setCard("Fog Control", 0);
        d.advanceTo(1, com.ygocraft.engine.phase.Phase.MAIN1);
        d.activate(0, fc, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ball));
        assertEquals(3, fog(d, foe));
    }

    @Test
    void updraftBurnsForEachCounter() {
        RealDuel d = new RealDuel();
        CardInstance ball = d.monster("Cloudian - Smoke Ball", 0);
        CardInstance fc = d.setCard("Fog Control", 0), up = d.setCard("Updraft", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(1, com.ygocraft.engine.phase.Phase.MAIN1);
        d.activate(0, fc, foe);
        d.settle();
        int lp = d.lp(1);
        d.activate(0, up);
        d.settle();
        assertEquals(lp - 900, d.lp(1));
        assertEquals(0, fog(d, foe));
    }

    @Test
    void rainStormAndNaturalDisaster() {
        RealDuel d = new RealDuel();
        CardInstance turb = d.monster("Cloudian - Turbulence", 0);
        d.e.state().card(turb.uid).addStatModifier(1000, 0);
        CardInstance storm = d.setCard("Rain Storm", 0), nd = d.setCard("Natural Disaster", 0);
        CardInstance set = d.setCard("No Entry!!", 1), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(1, com.ygocraft.engine.phase.Phase.MAIN1);
        d.activate(0, nd);
        d.settle();
        d.activate(0, storm, "storm#small", set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(800 + 1000 - 1000, d.atk(turb));
    }

    @Test
    void cirrostratusStrikeWithNaturalDisasterBurns() {
        RealDuel d = new RealDuel();
        d.monster("Cloudian - Smoke Ball", 0);
        CardInstance cirro = d.hand("Cloudian - Cirrostratus", 0), nd = d.setCard("Natural Disaster", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.advanceTo(1, com.ygocraft.engine.phase.Phase.MAIN1);
        d.activate(0, nd);
        d.settle();
        summon(d, 0, cirro);
        d.settle();
        int lp = d.lp(1);
        d.activate(0, cirro, foe);
        d.settle();
        assertEquals(lp - 500, d.lp(1));
    }
}
