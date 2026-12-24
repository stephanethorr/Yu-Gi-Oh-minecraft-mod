package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** CSOC, lot E : un test par carte. */
class CsocETest {
    private static void cast(RealDuel d, CardInstance c, CardInstance... targets) {
        d.activate(0, c, targets);
        d.settle();
    }

    @Test
    void cardRotatorTurnsEveryOpposingMonster() {
        RealDuel d = turn(1);
        CardInstance a = d.monster("Summoned Skull", 1), b = d.monster("Mystical Elf", 1, DEF), c = d.monster("Skull Servant", 1, DOWN);
        cast(d, d.hand("Card Rotator", 0));
        assertEquals(DEF, now(d, a).position());
        assertEquals(ATK, now(d, b).position());
        assertEquals(ATK, now(d, c).position());
        assertTrue(d.graveSize(0) >= 2);
    }

    @Test
    void factoryBanishesMorphtronicsForAtk() {
        RealDuel d = turn(1);
        CardInstance m = d.monster("Mechanicalchaser", 0), a = d.grave("Morphtronic Celfon", 0), b = d.grave("Morphtronic Boomboxen", 0);
        cast(d, d.hand("Factory of 100 Machines", 0), m);
        assertEquals(1850 + 400, d.atk(m));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1850, d.atk(m));
    }

    @Test
    void secretVillageLocksSpellsByWhoHasASpellcaster() {
        RealDuel d = turn(1);
        CardInstance village = d.hand("Secret Village of the Spellcasters", 0), pot = d.hand("Pot of Greed", 0);
        cast(d, village);
        assertFalse(d.canUse(0, pot), "aucun Magicien : pas de Magie pour moi");
        d.monster("Mystical Elf", 0);
        assertTrue(d.canUse(0, pot));
        CardInstance theirs = d.hand("Pot of Greed", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.canUse(1, theirs), "seul moi ai un Magicien");
        d.monster("Mystical Elf", 1);
        assertTrue(d.canUse(1, theirs));
    }

    @Test
    void omegaGogglesPeeksAndHoldsTheAttacker() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Beaver Warrior", 0), goggles = d.hand("Omega Goggles", 0);
        d.monster("Skull Servant", 1);
        cast(d, goggles, m);
        d.activate(0, goggles);
        d.settle();
        assertFalse(d.canUse(0, goggles), "une fois par tour");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(m.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void battleManiaForcesTheOpponentToAttack() {
        RealDuel d = turn(1);
        CardInstance mania = d.setCard("Battle Mania", 0), m = d.monster("Mystical Elf", 1, DEF);
        d.untilOffered(0, mania);
        assertEquals(Phase.STANDBY, d.e.state().phase());
        d.activate(0, mania);
        d.settle();
        assertEquals(ATK, now(d, m).position());
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.submit(1, new Action.ChangePosition(m.uid)).accepted());
        d.toBattle(2);
        d.ok(1, new Action.NextPhase());                               // finir la Battle Phase impose l'attaque
        d.settle();
        assertEquals(8000 - 800, d.lp(0));
    }

    @Test
    void confusionChaffMakesTheTwoDirectAttackersFight() {
        RealDuel d = turn(2);
        CardInstance chaff = d.setCard("Confusion Chaff", 0), small = d.monster("Skull Servant", 1), big = d.monster("Summoned Skull", 1);
        attack(d, small, null);
        d.settle();
        assertEquals(8000 - 300, d.lp(0));
        attack(d, big, null);
        d.untilOffered(0, chaff);
        d.activate(0, chaff);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, small));
        assertEquals(8000 - 300, d.lp(0));
        assertEquals(8000 - 2200, d.lp(1));
    }

    @Test
    void pridefulRoarPaysTheDifference() {
        RealDuel d = turn(2);
        CardInstance roar = d.setCard("Prideful Roar", 0), mine = d.monster("Beaver Warrior", 0), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, mine);
        d.untilOffered(0, roar);
        d.activate(0, roar);
        d.settle();
        assertEquals(8000 - 1300, d.lp(0));
        assertEquals(8000 - 300, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
    }

    @Test
    void imperialTombAnswersAStolenZombie() {
        RealDuel d = turn(1);
        CardInstance tomb = d.setCard("Trap of the Imperial Tomb", 0), zombie = d.grave("Skull Servant", 1);
        CardInstance a = d.monster("Mystical Elf", 1), b = d.monster("Summoned Skull", 1);
        d.activate(0, d.hand("Monster Reborn", 0), zombie);
        d.untilOffered(0, tomb);
        d.activate(0, tomb, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void dnaCheckupDrawsForTheRightPlayer() {
        RealDuel d = turn(1);
        CardInstance checkup = d.setCard("DNA Checkup", 0), hidden = d.monster("Beaver Warrior", 0, DOWN);
        int mine = d.handSize(0), theirs = d.handSize(1);
        cast(d, checkup, hidden);                                      // 1ers choix : ni l'un ni l'autre n'est TERRE
        assertEquals(mine + 2, d.handSize(0));
        assertEquals(theirs, d.handSize(1));
    }

    @Test
    void gozenMatchKeepsOneAttribute() {
        RealDuel d = turn(1);
        CardInstance elf = d.monster("Mystical Elf", 0), skull = d.monster("Summoned Skull", 0);
        CardInstance gozen = d.setCard("Gozen Match", 0);
        d.activate(0, gozen);
        d.passAll();
        pick(d, skull);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
        assertFalse(tryNormal(d, 0, d.hand("Beaver Warrior", 0)), "autre Attribut");
    }

    @Test
    void giantTrapHoleClearsAfterADoubleSummon() {
        RealDuel d = turn(1);
        CardInstance hole = d.setCard("Giant Trap Hole", 1), sheep = d.hand("Scapegoat", 0);
        d.activate(0, sheep);
        d.untilOffered(1, hole);
        d.activate(1, hole);
        d.settle();
        assertTrue(d.e.state().monstersOnField().isEmpty());
    }

    @Test
    void treacherousTrapHoleNeedsATrapFreeGraveyard() {
        RealDuel d = turn(1);
        CardInstance hole = d.setCard("Treacherous Trap Hole", 0), a = d.monster("Mystical Elf", 1), b = d.monster("Summoned Skull", 1);
        CardInstance trap = d.grave("Trap Hole", 0);
        assertFalse(d.canUse(0, hole));
        d.e.state().moveCard(trap, ZoneType.BANISHED, 0, -1);
        cast(d, hole, a, b);
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void timeMachineBringsTheMonsterBackWhereItWas() {
        RealDuel d = turn(2);
        CardInstance machine = d.setCard("Time Machine", 0), mine = d.monster("Mystical Elf", 0), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, mine);
        d.untilOffered(0, machine);
        d.activate(0, machine);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(0, now(d, mine).controller());
        assertEquals(ATK, now(d, mine).position());
    }

    @Test
    void virusCannonMillsOneSpellPerTribute() {
        RealDuel d = turn(1);
        CardInstance cannon = d.setCard("Virus Cannon", 0), a = d.monster("Mystical Elf", 0), b = d.monster("Beaver Warrior", 0);
        CardInstance s1 = onDeck(d, "Pot of Greed", 1), s2 = onDeck(d, "Raigeki", 1), s3 = onDeck(d, "Dark Hole", 1);
        d.activate(0, cannon);
        pick(d, a, b);
        d.settle();
        assertEquals(2, d.graveSize(1));
        assertEquals(ZoneType.DECK, zone(d, s3));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertNotNull(s1);
        assertNotNull(s2);
    }

    @Test
    void wallOfIvyTokenBurnsItsController() {
        RealDuel d = turn(2);
        CardInstance ivy = d.monster("Wall of Ivy", 0, DOWN), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, ivy);
        d.settle();
        CardInstance token = d.e.state().player(1).monsters().stream().filter(CardInstance::isToken).findFirst().orElseThrow();
        d.advanceTo(3, Phase.MAIN1);
        cast(d, d.hand("Raigeki", 0));
        assertEquals(8000 - 300, d.lp(1));
        assertFalse(d.e.state().player(1).monsters().contains(token));
    }

    @Test
    void seedOfFlameRevivesAPlantAndPlantsAToken() {
        RealDuel d = turn(1);
        CardInstance seed = d.monster("Seed of Flame", 0), plant = d.grave("Wall of Ivy", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, seed, plant);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, plant));
        assertEquals(1, d.e.state().player(1).monsters().stream().filter(CardInstance::isToken).count());
    }

    @Test
    void cactusFighterGivesANeedleToken() {
        RealDuel d = turn(3);
        CardInstance cactus = d.monster("Cactus Fighter", 0), foe = d.monster("Skull Servant", 1);
        attack(d, cactus, foe);
        d.settle();
        CardInstance token = d.e.state().player(1).monsters().stream().filter(CardInstance::isToken).findFirst().orElseThrow();
        assertEquals(DEF, token.position());
        assertEquals(500, d.atk(token));
    }

    @Test
    void randomPlayersUseLotE() {
        List<Long> ids = java.util.stream.Stream.of("Card Rotator", "Factory of 100 Machines", "Secret Village of the Spellcasters",
                "Omega Goggles", "Battle Mania", "Confusion Chaff", "Prideful Roar", "Trap of the Imperial Tomb", "DNA Checkup",
                "Gozen Match", "Giant Trap Hole", "Treacherous Trap Hole", "Time Machine", "Virus Cannon", "Wall of Ivy",
                "Seed of Flame", "Cactus Fighter", "Morphtronic Boomboxen", "Mechanicalchaser", "Skilled Dark Magician",
                "Skull Servant", "Monster Reborn", "Scapegoat", "Summoned Skull").map(n -> RealDuel.card(n).id()).toList();
        FocusFuzzTest.run(Integer.getInteger("ygocraft.fuzz.csoce", 200), 910_001, rng -> {
            List<Long> main = new ArrayList<>();
            while (main.size() < 40) main.add(ids.get(rng.nextInt(ids.size())));
            return new DuelDeck(main, List.of());
        });
    }
}
