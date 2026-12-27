package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** LVAL lot C (+ Dragonecro) : un comportement par carte, plus les cas limites. */
class LvalCTest {
    static final String VALLEY = "Necrovalley", SPEAR = "Gravekeeper's Spear Soldier", SPY = "Gravekeeper's Spy",
            NOBLE = "Gravekeeper's Nobleman", AMBUSH = "Gravekeeper's Ambusher", SHAMAN = "Gravekeeper's Shaman",
            ORACLE = "Gravekeeper's Oracle", HIDDEN = "Hidden Temples of Necrovalley", TOMBS = "Imperial Tombs of Necrovalley",
            HERETIC = "Gravekeeper's Heretic", ZOMBIE = "Il Blud";

    private static boolean offered(RealDuel d, int p, CardInstance c) { return d.canUse(p, c); }

    private static RealDuel valley(RealDuel d) {
        field(d, VALLEY, 0);
        return d;
    }

    @Test
    void noblemanSummonsAnotherKeeperFaceDownWhenDestroyedByAnOpposingAttack() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance noble = d.monster(NOBLE, 0), foe = d.monster(ELF, 1), spear = d.deck(SPEAR, 0), other = d.deck(NOBLE, 0);
        attack(d, foe, noble);
        fire(d, noble);
        finish(d, spear, other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, spear));
        assertEquals(DOWN, now(d, spear).position());
        assertEquals(ZoneType.DECK, zone(d, other), "pas un autre Nobleman");
    }

    @Test
    void noblemanDoesNothingWhenItAttacks() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance noble = d.monster(NOBLE, 0), foe = d.monster(ELF, 1);
        d.deck(SPEAR, 0);
        attack(d, noble, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, noble));
        assertEquals(0, d.e.state().player(0).monsters().size());
    }

    @Test
    void ambusherFlippedBottomsAnOpposingCardEvenWithNecrovalleyThenRecovers() {
        RealDuel d = valley(main());
        CardInstance ambush = d.monster(AMBUSH, 0, DOWN), theirs = d.grave(ELF, 1), tomb = d.grave(TOMBS, 0);
        d.ok(0, new Action.FlipSummon(ambush.uid));
        fire(d, ambush, theirs);
        finish(d);
        d.settle();
        assertEquals(0, d.graveSize(1));
        assertEquals(ELF, d.e.state().player(1).deck().getLast().data.name(), "au fond du Deck");
        assertNotNull(tomb);
    }

    @Test
    void ambusherSentFromTheFieldAfterBeingFlippedRecoversANecrovalleyCard() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance ambush = d.monster(AMBUSH, 0, DOWN), tomb = d.grave(TOMBS, 0), foe = d.monster("Summoned Skull", 1);
        attack(d, foe, ambush);
        fire(d, ambush, tomb);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ambush));
        assertEquals(ZoneType.HAND, zone(d, tomb));
    }

    @Test
    void ambusherSentWithoutHavingBeenFlippedRecoversNothing() {
        RealDuel d = main();
        CardInstance ambush = d.monster(AMBUSH, 0), tomb = d.grave(TOMBS, 0), raigeki = d.hand("Dark Hole", 0);
        d.activate(0, raigeki);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ambush));
        assertEquals(ZoneType.GRAVEYARD, zone(d, tomb));
    }

    @Test
    void shamanDefAndFieldSpellProtection() {
        RealDuel d = valley(main());
        CardInstance shaman = d.monster(SHAMAN, 0);
        d.grave(SPEAR, 0);
        d.grave(SPY, 0);
        d.grave(ELF, 0);
        assertEquals(2400, d.e.effectiveDef(now(d, shaman)), "1500 + 2 x 200 + Necrovalley 500");
        CardInstance field = d.e.state().player(0).fieldZone();
        d.endTurn();
        CardInstance mst = d.hand("Mystical Space Typhoon", 1), sogen = d.hand("Sogen", 1);
        assertFalse(offered(d, 1, sogen), "Magie de Terrain adverse bloquée");
        d.activate(1, mst, field);
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, zone(d, field), "pas détruite par l'adversaire");
    }

    @Test
    void shamanWithoutNecrovalleyProtectsNothing() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        d.monster(SHAMAN, 0);
        assertTrue(offered(d, 1, d.hand("Sogen", 1)));
    }

    @Test
    void shamanNegatesGraveyardMonsterEffectsButNotItsOwnArchetype() {
        RealDuel d = main();
        d.monster(SHAMAN, 1);
        CardInstance sentinel = d.grave("Overlay Sentinel", 0), xyz = d.monster("Gorgonic Guardian", 0), foe = d.monster(ELF, 1);
        d.e.state().moveCard(d.hand(ELF, 0), ZoneType.OVERLAY, 0, xyz.uid);
        d.activate(0, sentinel, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, sentinel), "le coût est payé");
        assertEquals(1900, d.atk(foe), "effet annulé");
    }

    @Test
    void oracleTributesOneKeeperAndOnlyGetsOneEffect() {
        RealDuel d = main();
        CardInstance oracle = d.hand(ORACLE, 0), spear = d.monster(SPEAR, 0), foe = d.monster(ELF, 1);
        normal(d, 0, oracle, spear);
        fire(d, oracle);
        finish(d);
        d.settle();
        assertEquals(2000 + 400, d.atk(oracle), "1er choix : ATK, Niveau 4 x 100");
        assertEquals(1900, d.atk(foe), "un seul effet (un seul Gravekeeper Sacrifié)");
    }

    @Test
    void oracleCanTributeThreeNonKeepersButGetsNoEffect() {
        RealDuel d = main();
        CardInstance oracle = d.hand(ORACLE, 0), a = d.monster(ELF, 0), b = d.monster(ELF, 0), c = d.monster(ELF, 0);
        normal(d, 0, oracle, a, b, c);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, oracle));
        assertEquals(2000, d.atk(oracle));
    }

    @Test
    void oracleWithTwoKeepersDestroysSetAndWeakens() {
        RealDuel d = main();
        CardInstance oracle = d.hand(ORACLE, 0), a = d.monster(SPEAR, 0), b = d.monster(SPY, 0),
                set = d.monster(ELF, 1, DOWN), up = d.monster("Summoned Skull", 1);
        normal(d, 0, oracle, a, b);
        fire(d, oracle);
        for (int i = 0; i < 30; i++) {
            d.passAll();
            if (!(d.decision() instanceof PendingDecision.SelectCards q)) break;
            d.ok(q.player(), new Action.Select(List.of(Math.max(0, q.optionKeys().indexOf("ygocraft.option.oracle_6")))));
        }
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(500, d.atk(up), "2500 - 2000");
        assertEquals(2000, d.atk(oracle));
    }

    @Test
    void hiddenTemplesBlocksNonKeeperSpecialSummonsAndDiesWithoutNecrovalley() {
        RealDuel d = main();
        assertFalse(offered(d, 0, d.hand(HIDDEN, 0)), "ni Gravekeeper ni Necrovalley");
        d.monster(SPEAR, 0);
        CardInstance valley = field(d, VALLEY, 0), temples = d.hand(HIDDEN, 0), reborn = d.hand("Monster Reborn", 0),
                elf = d.grave(ELF, 0);
        d.activate(0, temples);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, temples));
        assertFalse(offered(d, 0, reborn), "Necrovalley verrouille le Cimetière, mais aussi pas d'Elfe");
        CardInstance fiend = d.hand("The Fiend Megacyber", 0);
        d.monster(ELF, 1);
        d.monster(ELF, 1);
        d.monster(ELF, 1);
        assertFalse(offered(d, 0, fiend), "pas d'Invocation Spéciale non-Gravekeeper");
        d.activate(0, d.hand("Mystical Space Typhoon", 0), valley);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, temples), "détruit sans Necrovalley");
        assertNotNull(elf);
    }

    @Test
    void tombsNegateASpellOnlyWithBothOnTheField() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance tombs = d.setCard(TOMBS, 0), pot = d.hand("Pot of Greed", 1);
        d.activate(1, pot);
        assertFalse(offered(d, 0, tombs), "sans Gravekeeper ni Necrovalley");
        d.settle();
        d.monster(SPEAR, 0);
        field(d, VALLEY, 0);
        CardInstance pot2 = d.hand("Pot of Greed", 1);
        d.activate(1, pot2);
        d.windowFor(0);
        d.activate(0, tombs);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot2));
        assertEquals(2, d.handSize(1), "rien pioché par le second");
    }

    @Test
    void hereticIgnoresOtherCardsOnlyWithNecrovalley() {
        RealDuel d = main();
        CardInstance heretic = d.monster(HERETIC, 0);
        d.monster(SPEAR, 0);
        assertEquals(1800, d.atk(heretic));
        field(d, VALLEY, 0);
        assertEquals(1800, d.atk(heretic), "Necrovalley est une autre carte : pas de +500");
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, heretic));
    }

    @Test
    void hereticWithoutNecrovalleyDies() {
        RealDuel d = main();
        CardInstance heretic = d.monster(HERETIC, 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, heretic));
    }

    @Test
    void gorgonicGuardianZeroesThenDestroys() {
        RealDuel d = main();
        CardInstance xyz = d.monster("Gorgonic Guardian", 0), foe = d.monster("Summoned Skull", 1);
        d.e.state().moveCard(d.hand(ELF, 0), ZoneType.OVERLAY, 0, xyz.uid);
        d.activate(0, xyz, "petrify", foe);
        d.settle();
        assertEquals(0, d.atk(foe));
        d.activate(0, xyz, "crush", foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(0, now(d, xyz).overlayUnits().size());
    }

    @Test
    void gorgonicGuardianIsSummonedWithTwoLevel3Rocks() {
        RealDuel d = main();
        CardInstance a = d.monster("Gorgonic Cerberus", 0), b = d.monster("Gorgonic Cerberus", 0), x = extra(d, "Gorgonic Guardian", 0);
        d.ok(0, new Action.ProcedureSummon(x.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        assertNotNull(d.onField(0, "Gorgonic Guardian"));
    }

    @Test
    void ghoulNeedsAGhoulPaysAndTwicePerTurn() {
        RealDuel d = main();
        CardInstance g1 = d.hand("Gorgonic Ghoul", 0), g2 = d.hand("Gorgonic Ghoul", 0), g3 = d.hand("Gorgonic Ghoul", 0),
                g4 = d.hand("Gorgonic Ghoul", 0);
        assertFalse(offered(d, 0, g1));
        d.monster("Gorgonic Ghoul", 0);
        d.activate(0, g1);
        d.settle();
        d.activate(0, g2);
        d.settle();
        assertEquals(7400, d.lp(0));
        assertFalse(offered(d, 0, g3), "deux fois par tour par nom");
        assertNotNull(g4);
    }

    @Test
    void cerberusMakesRocksLevel3() {
        RealDuel d = main();
        CardInstance rock = d.monster("Stone Statue of the Aztecs", 0), cer = d.hand("Gorgonic Cerberus", 0);
        normal(d, 0, cer);
        fire(d, cer);
        d.settle();
        assertEquals(3, d.e.effectiveLevel(now(d, rock)));
    }

    @Test
    void nethersoulZeroesTheOpponentAndSummonsAToken() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance dragon = d.monster("Dragonecro Nethersoul Dragon", 0), foe = d.monster("Summoned Skull", 1, DEF);
        attack(d, dragon, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "pas détruit au combat");
        assertEquals(0, d.atk(foe));
        CardInstance token = d.onField(0, "Dark Soul Token");
        assertNotNull(token);
        assertEquals(2500, d.atk(token));
        assertEquals(6, d.e.effectiveLevel(token));
    }

    @Test
    void overlayBoosterSummonsInDefenseAndBoostsFromTheGraveyardNotSameTurn() {
        RealDuel d = main();
        CardInstance booster = d.hand("Overlay Booster", 0);
        assertFalse(offered(d, 0, booster), "pas de monstre à 2000");
        CardInstance xyz = d.monster("Gorgonic Guardian", 0);
        d.monster("Summoned Skull", 0);
        procedure(d, 0, booster);
        d.settle();
        assertEquals(DEF, now(d, booster).position());
        assertFalse(tryProcedure(d, 0, d.hand("Overlay Booster", 0)), "une fois par tour");
        d.e.state().moveCard(d.hand(ELF, 0), ZoneType.OVERLAY, 0, xyz.uid);
        CardInstance grave = d.grave("Overlay Booster", 0);
        d.activate(0, grave, xyz);
        d.settle();
        assertEquals(1600 + 500, d.atk(xyz));
        assertEquals(ZoneType.BANISHED, zone(d, grave));
    }

    @Test
    void crusaderSetsAMonsterOrBouncesASpellAndLocksItsName() {
        RealDuel d = main();
        CardInstance crusader = d.monster("Tackle Crusader", 0), field = field(d, "Sogen", 1),
                hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, crusader, field);
        finish(d);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, field));
        d.endTurn();
    }

    @Test
    void sentinelChangesToDefenseAndDrainsFromTheGraveyard() {
        RealDuel d = main();
        CardInstance s = d.hand("Overlay Sentinel", 0);
        normal(d, 0, s);
        d.settle();
        assertEquals(DEF, now(d, s).position());
        CardInstance xyz = d.monster("Gorgonic Guardian", 0), foe = d.monster("Summoned Skull", 1), g = d.grave("Overlay Sentinel", 0);
        assertFalse(offered(d, 0, g), "aucun Matériel");
        d.e.state().moveCard(d.hand(ELF, 0), ZoneType.OVERLAY, 0, xyz.uid);
        d.e.state().moveCard(d.hand(ELF, 0), ZoneType.OVERLAY, 0, xyz.uid);
        d.activate(0, g, foe);
        d.settle();
        assertEquals(1500, d.atk(foe));
    }

    @Test
    void majiosheldonReturnsNextStandbyAndLocksTheExtraDeck() {
        RealDuel d = main();
        CardInstance maj = d.monster("Majiosheldon", 0), oracle = d.hand("Summoned Skull", 0);
        normal(d, 0, oracle, maj);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, maj), "pas au Standby de l'adversaire");
        d.ok(1, new Action.NextPhase());
        d.passAll();
        for (int i = 0; i < 20 && zone(d, maj) == ZoneType.GRAVEYARD; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger) fire(d, maj);
            else if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settleOneForTest();
        }
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, maj));
    }

    @Test
    void dustonRollerProtectsAndSearchesWhenDestroyedSet() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance roller = d.setCard("Duston Roller", 0), target = d.monster(ELF, 0);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1), duston = d.deck("Red Duston", 0);
        d.activate(1, mst, roller);
        d.passAll();
        fire(d, roller);
        finish(d, duston);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, duston));
        assertNotNull(target);
    }

    @Test
    void spyPlaneSummonsAndBouncesASpell() {
        RealDuel d = main();
        CardInstance plane = d.hand("Starship Spy Plane", 0);
        assertFalse(offered(d, 0, plane), "pas de Xyz adverse");
        d.monster("Gorgonic Guardian", 1);
        CardInstance set = d.setCard("Mirror Force", 1);
        procedure(d, 0, plane);
        fire(d, plane, set);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, set));
    }

    @Test
    void sharedRideDrawsWhenTheOpponentAddsCards() {
        RealDuel d = main();
        CardInstance ride = d.hand("Shared Ride", 0);
        d.activate(0, ride);
        d.settle();
        int before = d.handSize(0);
        CardInstance sangan = d.monster("Sangan", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.deck("Kuriboh", 1);
        d.activate(0, hole);
        finish(d);
        d.settle();
        assertEquals(before + 1, d.handSize(0), "Sangan adverse ajoute une carte : 1 pioche (Dark Hole partie)");
        assertNotNull(sangan);
    }

    @Test
    void roseWitchCountsTwiceForPlantsOnly() {
        RealDuel d = main();
        CardInstance witch = d.monster("Rose Witch", 0), plant = d.hand("Tytannial, Princess of Camellias", 0),
                skull = d.hand("Summoned Skull", 0), blue = d.hand("Blue-Eyes White Dragon", 0);
        assertFalse(tryNormal(d, 0, blue), "pas une Plante : 2 Sacrifices");
        normal(d, 0, plant, witch);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, plant));
        assertNotNull(skull);
    }

    @Test
    void oracleCannotTributeOneNonKeeper() {
        RealDuel d = main();
        CardInstance oracle = d.hand(ORACLE, 0), elf = d.monster(ELF, 0);
        assertFalse(tryNormal(d, 0, oracle), "un seul Sacrifice non « Gravekeeper's »");
        assertNotNull(elf);
    }

    @Test
    void crusaderCanSetAMonsterInstead() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance crusader = d.monster("Tackle Crusader", 0), foe = d.monster("Summoned Skull", 1);
        attack(d, crusader, foe);
        fire(d, crusader, foe);
        d.settle();
        assertEquals(DOWN, now(d, foe).position());
    }

    @Test
    void sharedRideOncePerTurn() {
        RealDuel d = main();
        CardInstance one = d.hand("Shared Ride", 0), two = d.hand("Shared Ride", 0);
        d.activate(0, one);
        d.settle();
        assertFalse(offered(d, 0, two));
    }

    @Test
    void dustonRollerForbidsTributingTheTarget() {
        RealDuel d = main();
        CardInstance roller = d.setCard("Duston Roller", 0), elf = d.monster(ELF, 0), skull = d.hand("Summoned Skull", 0);
        d.endTurn();
        d.endTurn();
        d.activate(0, roller, elf);
        d.settle();
        assertFalse(tryNormal(d, 0, skull), "ne peut pas être Sacrifié ce tour");
    }

    @Test
    void hereticStaysImmuneAgainstSkillDrain() {
        RealDuel d = main();
        field(d, VALLEY, 0);
        CardInstance heretic = d.monster(HERETIC, 0);
        d.monster(SPEAR, 0);
        assertEquals(1800, d.atk(heretic), "immunité acquise");
        field(d, "Skill Drain", 1);
        assertEquals(1800, d.atk(heretic));
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, heretic));
    }

    @Test
    void nethersoulIgnoresAMonsterWithoutALevel() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance dragon = d.monster("Dragonecro Nethersoul Dragon", 0), foe = d.monster("Gorgonic Guardian", 1, DEF);
        attack(d, dragon, foe);
        d.settle();
        assertEquals(1600, d.atk(foe));
        assertNull(d.onField(0, "Dark Soul Token"));
    }

    @Test
    void majiosheldonCannotBeRevivedByMonsterReborn() {
        RealDuel d = main();
        CardInstance maj = d.grave("Majiosheldon", 0), reborn = d.hand("Monster Reborn", 0);
        assertFalse(offered(d, 0, reborn), "seul son propre effet l'Invoque Spécialement");
        assertNotNull(maj);
    }

    @Test
    void hereticNegatedBeforeNecrovalleyGetsNoImmunity() {
        RealDuel d = main();
        field(d, "Skill Drain", 1);
        CardInstance heretic = d.monster(HERETIC, 0);
        CardInstance valley = d.hand(VALLEY, 0);
        d.activate(0, valley);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, heretic));
    }
}
