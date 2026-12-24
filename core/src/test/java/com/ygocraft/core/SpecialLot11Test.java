package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** SDZW, DLG1, GX06, YAP1, CP08 : un test par carte. */
class SpecialLot11Test {

    @Test
    void redEyesZombieDragonNeedsOneZombieAndRaisesItsVictim() {
        RealDuel d = turn(3);
        CardInstance dragon = d.hand("Red-Eyes Zombie Dragon", 0), beaver = d.monster("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(dragon.uid, List.of(beaver.uid))).accepted());
        CardInstance mummy = d.monster("Regenerating Mummy", 0);
        CardInstance prey = d.monster("Regenerating Mummy", 1);
        normal(d, 0, dragon, mummy);
        d.settle();
        attack(d, dragon, prey);
        fire(d, dragon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, prey));
        assertEquals(0, now(d, prey).controller());
    }

    @Test
    void goKuEnSummonedWithoutTributeRustsAtTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance goku = d.hand("Malevolent Mech - Goku En", 0);
        normal(d, 0, goku);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, goku));
        assertEquals(8000 - 2400, d.lp(0));
    }

    @Test
    void goKuEnStaysWhenAnotherZombieIsOnTheFieldAndCannotBeSetForFree() {
        RealDuel d = turn(3);
        d.monster("Regenerating Mummy", 1);
        CardInstance goku = d.hand("Malevolent Mech - Goku En", 0);
        assertFalse(d.submit(0, new Action.SetMonster(goku.uid, List.of())).accepted());
        normal(d, 0, goku);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, goku));
    }

    @Test
    void paladinRevivesAZombieDestroyedByBattle() {
        RealDuel d = turn(3);
        CardInstance paladin = d.monster("Paladin of the Cursed Dragon", 0), prey = d.monster("Regenerating Mummy", 1);
        CardInstance discarded = d.grave("Regenerating Mummy", 1);
        assertFalse(d.canUse(0, paladin));
        attack(d, paladin, prey);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertFalse(d.offer(0, paladin).orElseThrow().targetCandidates().contains(discarded.uid));
        d.activate(0, paladin, now(d, prey));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, prey));
        assertEquals(0, now(d, prey).controller());
    }

    @Test
    void zombieWorldTurnsEveryMonsterIntoAZombieAndBlocksOtherTributeSummons() {
        RealDuel d = turn(3);
        CardInstance beaver = d.monster("Beaver Warrior", 0), dead = d.grave("Silver Fang", 1);
        CardInstance skull = d.hand("Summoned Skull", 0), world = d.hand("Zombie World", 0);
        d.activate(0, world);
        d.settle();
        assertEquals(MonsterRace.ZOMBIE, d.e.currentRace(beaver));
        assertEquals(MonsterRace.ZOMBIE, d.e.currentRace(now(d, dead)));
        assertFalse(d.submit(0, new Action.NormalSummon(skull.uid, List.of(beaver.uid))).accepted());
        CardInstance dragon = d.hand("Red-Eyes Zombie Dragon", 0);
        normal(d, 0, dragon, beaver);                                  // un Zombie, et le Sacrifié est devenu Zombie
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
    }

    @Test
    void spellShatteringArrowDestroysFaceUpSpellsAndBurns() {
        RealDuel d = turn(3);
        CardInstance world = d.setCard("Zombie World", 1), hidden = d.setCard("Dark Hole", 1);
        world.setFaceUp(true);
        CardInstance arrow = d.hand("Spell Shattering Arrow", 0);
        d.activate(0, arrow);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, world));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, hidden));
        assertEquals(7500, d.lp(1));
    }

    @Test
    void imperialIronWallStopsBanishingAndDissolvesRedirections() {
        RealDuel d = turn(3);
        d.setCard("Imperial Iron Wall", 1).setFaceUp(true);
        CardInstance beaver = d.monster("Beaver Warrior", 1);
        CardInstance seed = d.grave("Silver Fang", 0);
        CardInstance wyvern = d.grave("Red-Eyes Wyvern", 0);
        d.grave("Red-Eyes Black Dragon", 0);
        d.setCard("Dimensional Prison", 1);
        d.toBattle(3);
        CardInstance attacker = d.monster("Gravity Behemoth", 0);
        attack(d, attacker, beaver);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, seed));
        d.advanceTo(4, Phase.MAIN1);                                    // le coût « bannir » de Wyvern est impayable
        assertEquals(ZoneType.GRAVEYARD, zone(d, wyvern));
    }

    @Test
    void gorzAnswersBattleDamageWithATokenOfTheSameStats() {
        RealDuel d = turn(3);
        CardInstance gorz = d.hand("Gorz the Emissary of Darkness", 1), fang = d.monster("Silver Fang", 0);
        attack(d, fang, null);
        fire(d, gorz);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gorz));
        CardInstance token = d.onField(1, "Emissary of Darkness Token");
        assertNotNull(token);
        assertEquals(1200, d.atk(token));
        assertEquals(1200, d.e.effectiveDef(token));
    }

    @Test
    void gorzReturnsEffectDamage() {
        RealDuel d = turn(3);
        CardInstance gorz = d.hand("Gorz the Emissary of Darkness", 1), arrow = d.hand("Spell Shattering Arrow", 0);
        d.setCard("Zombie World", 1).setFaceUp(true);
        d.activate(0, arrow);
        fire(d, gorz);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gorz));
        assertEquals(7500, d.lp(0));
    }

    @Test
    void gallisBurnsAndArrivesOrDies() {
        RealDuel d = turn(3);
        CardInstance gallis = d.hand("Gallis the Star Beast", 0);
        d.activate(0, gallis);                                         // le Deck de remplissage : Beaver Warrior, Niveau 4
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gallis));
        assertEquals(7200, d.lp(1));
    }

    @Test
    void redEyesWyvernRevivesARedEyesAtYourEndPhase() {
        RealDuel d = turn(3);
        CardInstance wyvern = d.grave("Red-Eyes Wyvern", 0), dragon = d.grave("Red-Eyes Black Dragon", 0);
        fire(d, wyvern);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, wyvern));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
    }

    @Test
    void darknessDestroyerAttacksTwiceAndPierces() {
        RealDuel d = turn(3);
        CardInstance destroyer = d.monster("Darkness Destroyer", 0);
        CardInstance a = d.monster("Silver Fang", 1, DEF), b = d.monster("Silver Fang", 1, DEF);
        attack(d, destroyer, a);
        d.settle();
        attack(d, destroyer, b);
        d.settle();
        assertEquals(8000 - 2 * (2300 - 800), d.lp(1));
        CardInstance buried = d.grave("Darkness Destroyer", 0), reborn = d.hand("Monster Reborn", 0);
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertFalse(d.offer(0, reborn).map(x -> x.targetCandidates().contains(buried.uid)).orElse(false));
    }

    @Test
    void shibaWarriorTaroSurvivesBattleAndFleesWhenACardIsDestroyed() {
        RealDuel d = turn(3);
        CardInstance taro = d.monster("Shiba-Warrior Taro", 0, DEF), beaver = d.monster("Beaver Warrior", 1);
        CardInstance hole = d.hand("Smashing Ground", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver));
        assertEquals(ZoneType.HAND, zone(d, taro));
    }

    @Test
    void gravityBehemothNeedsNoTributeOnAnEmptyFieldAndSmashesFields() {
        RealDuel d = turn(3);
        CardInstance behemoth = d.hand("Gravity Behemoth", 0);
        normal(d, 0, behemoth);
        d.settle();
        assertFalse(d.canUse(0, behemoth));
        CardInstance world = d.setCard("Zombie World", 1);
        d.e.state().moveCard(world, ZoneType.FIELD_ZONE, 1, -1);
        world.setFaceUp(true);
        d.activate(0, now(d, behemoth));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, world));
        d.ok(0, new Action.NextPhase());
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        assertFalse(d.submit(0, new Action.DeclareAttack(behemoth.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> all = java.util.stream.Stream.of("Red-Eyes Zombie Dragon", "Malevolent Mech - Goku En", "Paladin of the Cursed Dragon",
                "Zombie World", "Spell Shattering Arrow", "Imperial Iron Wall", "Gorz the Emissary of Darkness", "Gallis the Star Beast",
                "Red-Eyes Wyvern", "Darkness Destroyer", "Shiba-Warrior Taro", "Gravity Behemoth", "Red-Eyes Black Dragon",
                "Regenerating Mummy", "Silver Fang", "Beaver Warrior", "Dark Hole", "Monster Reborn", "Smashing Ground",
                "Dimensional Prison", "Macro Cosmos", "DNA Surgery", "Soul Release", "Call of the Haunted", "Mystical Space Typhoon")
                .map(n -> RealDuel.card(n).id()).toList();
        FocusFuzzTest.run(150, 2_024_011, rng -> {
            List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new com.ygocraft.engine.DuelDeck(ids, List.of());
        });
    }
}
