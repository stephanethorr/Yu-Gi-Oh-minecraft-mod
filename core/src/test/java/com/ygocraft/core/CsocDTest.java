package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** CSOC, lot D : un test par carte. */
class CsocDTest {
    private static void synchroSummon(RealDuel d, CardInstance s, CardInstance... mats) { procedure(d, 0, s, mats); }

    @Test
    void healingWaveGeneratorGainsLevelTimes100() {
        RealDuel d = turn(1);
        CardInstance gen = d.monster("Healing Wave Generator", 0), beaver = d.monster("Beaver Warrior", 0);
        d.activate(0, gen, beaver);
        d.settle();
        assertEquals(8400, d.lp(0));
        assertFalse(d.canUse(0, gen), "une fois par tour");
    }

    @Test
    void turboSynchronTurnsTheTargetAndSummonsFromHandAfterDamage() {
        RealDuel d = turn(3);
        CardInstance turbo = d.monster("Turbo Synchron", 0), foe = d.monster("Beaver Warrior", 1), small = d.hand("Sangan", 0);
        attack(d, turbo, foe);
        fire(d, turbo);
        d.passAll();
        assertFalse(now(d, foe).position().isAttack());
        fire(d, turbo);
        d.passAll();
        pick(d, small);
        d.settle();
        assertEquals(8000 - 1400, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
    }

    @Test
    void madArchfiendPiercesAndTurnsToDefenseWhenAttacked() {
        RealDuel d = turn(3);
        CardInstance mad = d.monster("Mad Archfiend", 0), wall = d.monster("Beaver Warrior", 1, DEF);
        attack(d, mad, wall);
        d.settle();
        assertEquals(7700, d.lp(1));
        d.advanceTo(4, Phase.MAIN1);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        attack(d, foe, mad);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mad), "passe en Défense (DEF 0)");
        assertEquals(8000, d.lp(0));
    }

    @Test
    void zombieMammothDiesWithoutZombieInGraveyardAndBurnsItsController() {
        RealDuel d = turn(1);
        d.grave("Pyramid Turtle", 0);
        CardInstance safe = d.monster("Zombie Mammoth", 0), foe = d.monster("Zombie Mammoth", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, safe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(8000 - 1900, d.lp(1));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void plaguespreaderComesBackFromGraveyardAndIsBanishedWhenItLeaves() {
        RealDuel d = turn(1);
        CardInstance z = d.grave("Plaguespreader Zombie", 0), back = d.hand("Sangan", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, z);
        pick(d, back);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, z));
        assertEquals("Sangan", d.e.state().player(0).deck().getFirst().data.name(), "carte de la main sur le Deck");
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, z));
    }

    @Test
    void goblinDecoySquadDrawsThenRestsInDefense() {
        RealDuel d = turn(3);
        CardInstance goblin = d.monster("Goblin Decoy Squad", 0);
        int hand = d.handSize(0);
        attack(d, goblin, null);
        fire(d, goblin);
        d.passAll();
        assertEquals(hand + 1, d.handSize(0));
        d.advanceTo(3, Phase.MAIN2);
        assertFalse(now(d, goblin).position().isAttack());
        assertFalse(d.submit(0, new Action.ChangePosition(goblin.uid)).accepted());
    }

    @Test
    void comradeSwordsmanBoostsYourWarriors() {
        RealDuel d = turn(1);
        CardInstance comrade = d.monster("Comrade Swordsman of Landstar", 0), goblin = d.monster("Goblin Decoy Squad", 0),
                other = d.monster("Goblin Decoy Squad", 1);
        assertEquals(900, d.atk(comrade));
        assertEquals(1400, d.atk(goblin));
        assertEquals(1000, d.atk(other));
    }

    @Test
    void hanewataPreventsEffectDamageThisTurn() {
        RealDuel d = turn(2);
        CardInstance wata = d.hand("Hanewata", 0), ookazi = d.hand("Ookazi", 1);
        d.activate(1, ookazi);
        d.activate(0, wata);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wata));
    }

    @Test
    void whiteStoneSearchesBlueEyesWhenSentToGraveyard() {
        RealDuel d = turn(1);
        CardInstance stone = d.monster("The White Stone of Legend", 0), dragon = d.deck("Blue-Eyes White Dragon", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, stone));
        assertEquals(ZoneType.HAND, zone(d, dragon));
    }

    @Test
    void tigerDragonDestroysSetCardsWhenTributeSummonedWithADragon() {
        RealDuel d = turn(1);
        CardInstance baby = d.monster("Baby Dragon", 0), tiger = d.hand("Tiger Dragon", 0),
                a = d.setCard("Mirror Force", 1), b = d.setCard("Trap Hole", 1);
        normal(d, 0, tiger, baby);
        fire(d, tiger, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void jadeKnightProtectsWeakMachinesFromTraps() {
        RealDuel d = turn(3);
        CardInstance jade = d.monster("Jade Knight", 0), beaver = d.monster("Beaver Warrior", 0), force = d.setCard("Mirror Force", 1);
        attack(d, jade, null);
        d.activate(1, force);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, jade));
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver));
    }

    @Test
    void jadeKnightSearchesALightMachineWhenDestroyedByBattle() {
        RealDuel d = turn(3);
        CardInstance jade = d.monster("Jade Knight", 0), foe = d.monster("Summoned Skull", 1), found = d.deck("Jade Knight", 0);
        attack(d, jade, foe);
        fire(d, jade);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
    }

    @Test
    void doomkaiserNeedsZombiesRevivesOneAndTakesItAway() {
        RealDuel d = turn(1);
        d.grave("Pyramid Turtle", 0);
        CardInstance doom = extra(d, "Doomkaiser Dragon", 0), plague = d.monster("Plaguespreader Zombie", 0),
                beaver = d.monster("Beaver Warrior", 0), mammoth = d.monster("Zombie Mammoth", 0),
                stolen = d.grave("Pyramid Turtle", 1), big = d.hand("Summoned Skull", 0);
        assertFalse(tryProcedure(d, 0, doom, plague, beaver), "non-Syntoniseur Zombie exigé");
        synchroSummon(d, doom, plague, mammoth);
        fire(d, doom, stolen);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, stolen));
        assertEquals(0, now(d, stolen).controller());
        normal(d, 0, big, doom);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, stolen));
    }

    @Test
    void revivedKingHaDesNegatesEffectsOfBattleVictims() {
        RealDuel d = turn(3);
        d.grave("Pyramid Turtle", 0);
        CardInstance king = extra(d, "Revived King Ha Des", 0), plague = d.monster("Plaguespreader Zombie", 0),
                mammoth = d.monster("Zombie Mammoth", 0), sangan = d.monster("Sangan", 1);
        synchroSummon(d, king, plague, mammoth);
        d.settle();
        int hand = d.handSize(1);
        attack(d, king, sangan);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sangan));
        assertEquals(hand, d.handSize(1));
    }

    @Test
    void everlivingCannonBurnsOncePerTurnWhenAZombieIsSpecialSummoned() {
        RealDuel d = turn(1);
        CardInstance cannon = d.hand("Everliving Underworld Cannon", 0), a = d.grave("Plaguespreader Zombie", 0),
                b = d.grave("Plaguespreader Zombie", 0), x = d.hand("Sangan", 0), y = d.hand("Sangan", 0);
        d.activate(0, cannon);
        d.settle();
        d.activate(0, a);
        pick(d, x);
        d.settle();
        assertEquals(7200, d.lp(1));
        d.activate(0, b);
        pick(d, y);
        d.settle();
        assertEquals(7200, d.lp(1));
    }

    @Test
    void urgentTuningSynchroSummonsDuringTheBattlePhase() {
        RealDuel d = turn(3);
        CardInstance tuning = d.setCard("Urgent Tuning", 0), gaia = extra(d, "Gaia Knight, the Force of Earth", 0),
                tuner = d.monster("Frequency Magician", 0), beaver = d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, tuning), "Battle Phase seulement");
        d.toBattle(3);
        d.activate(0, tuning);
        d.passAll();
        pick(d, gaia);
        pick(d, tuner);
        pick(d, beaver);
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gaia));
        assertEquals(ZoneType.GRAVEYARD, zone(d, tuner));
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver));
    }

    @Test
    void synchroStrikeGains500PerMaterialUntilEndPhase() {
        RealDuel d = turn(1);
        CardInstance strike = d.setCard("Synchro Strike", 0), gaia = extra(d, "Gaia Knight, the Force of Earth", 0),
                tuner = d.monster("Frequency Magician", 0), beaver = d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, strike), "pas de monstre Synchro");
        synchroSummon(d, gaia, tuner, beaver);
        d.settle();
        int atk = d.atk(gaia);
        d.activate(0, strike, gaia);
        d.settle();
        assertEquals(atk + 1000, d.atk(gaia));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(atk, d.atk(gaia));
    }

    @Test
    void lineageOfDestructionGivesASecondAttackAfterKillingADefender() {
        RealDuel d = turn(3);
        CardInstance lineage = d.setCard("Lineage of Destruction", 0), dragon = d.monster("Blue-Eyes White Dragon", 0),
                wall = d.monster("Beaver Warrior", 1, DEF), other = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        assertFalse(d.canUse(0, lineage));
        attack(d, dragon, wall);
        d.settle();
        d.activate(0, lineage, dragon);
        d.settle();
        attack(d, dragon, other);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void revivalGiftRevivesANegatedTunerAndGivesTwoTokens() {
        RealDuel d = turn(1);
        CardInstance gift = d.setCard("Revival Gift", 0), comrade = d.grave("Comrade Swordsman of Landstar", 0);
        d.activate(0, gift, comrade);
        d.passAll();
        for (int i = 0; i < 2; i++) d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, comrade));
        assertEquals(500, d.atk(comrade), "effet annulé");
        assertEquals(2, d.e.state().player(1).monsters().stream().filter(c -> c.data.name().equals("Gift Fiend Token")).count());
    }

    /** Fuzz des bots sur des decks faits des cartes du lot, avec des Syntoniseurs et des Synchros pour atteindre les Invocations. */
    @Test
    void botsPlayTheBatch() {
        String[] cards = {"Healing Wave Generator", "Turbo Synchron", "Mad Archfiend", "Zombie Mammoth", "Plaguespreader Zombie",
                "Goblin Decoy Squad", "Comrade Swordsman of Landstar", "Hanewata", "The White Stone of Legend", "Tiger Dragon",
                "Jade Knight", "Everliving Underworld Cannon", "Urgent Tuning", "Synchro Strike", "Lineage of Destruction",
                "Revival Gift", "Pyramid Turtle", "Blue-Eyes White Dragon", "Dark Hole", "Ookazi"};
        String[] extra = {"Doomkaiser Dragon", "Revived King Ha Des", "Gaia Knight, the Force of Earth"};
        FocusFuzzTest.run(80, 940_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(extra).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
