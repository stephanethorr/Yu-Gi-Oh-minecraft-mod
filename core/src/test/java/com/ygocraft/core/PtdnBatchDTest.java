package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PtdnTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

/** PTDN, lot D : les Pièges. */
class PtdnBatchDTest {

    /** Tour 2 : le joueur 1 attaque {@code target} et on s'arrête quand {@code trap} est proposé au joueur 0. */
    private static void attacked(RealDuel d, CardInstance foe, CardInstance target, CardInstance trap) {
        d.toBattle(2);
        attack(d, 1, foe, target);
        d.untilOffered(0, trap);
    }

    @Test
    void rainbowPathNegatesAndSearches() {
        RealDuel d = new RealDuel();
        CardInstance path = d.setCard("Rainbow Path", 0), mine = d.monster("Mystical Elf", 0), foe = d.monster("Dark Horus", 1);
        CardInstance stored = d.hand("Crystal Beast Ruby Carbuncle", 0), dragon = d.deck("Rainbow Dark Dragon", 0);
        d.e.state().moveCard(stored, ZoneType.SPELL_TRAP_ZONE, 0, 1);
        stored.setFaceUp(true);
        attacked(d, foe, mine, path);
        d.activate(0, path, foe);
        pick(d, stored);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(ZoneType.HAND, zone(d, dragon));
    }

    @Test
    void rainbowLifeTurnsDamageIntoLifePoints() {
        RealDuel d = main();
        CardInstance life = d.setCard("Rainbow Life", 0), card = d.hand("Mystical Elf", 0), foe = d.monster("Dark Horus", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) d.settleOneForTest();
        attack(d, 1, foe, null);
        d.untilOffered(0, life);
        d.activate(0, life);
        pick(d, card);
        d.settle();
        assertEquals(8000 + 3000, d.lp(0));
    }

    @Test
    void sinisterSeedsGiveOneTokenPer500() {
        RealDuel d = new RealDuel();
        CardInstance seeds = d.setCard("Sinister Seeds", 0), mine = d.monster("Mystical Elf", 0), foe = d.monster("Summoned Skull", 1);
        attacked(d, foe, mine, seeds);
        d.activate(0, seeds);
        d.settle();
        assertEquals(3, d.e.state().player(0).monsters().size());
    }

    @Test
    void hateBusterDestroysBothAndBurns() {
        RealDuel d = new RealDuel();
        CardInstance buster = d.setCard("Hate Buster", 0), mine = d.monster("Legendary Fiend", 0), foe = d.monster("Dark Horus", 1);
        attacked(d, foe, mine, buster);
        d.activate(0, buster, foe, mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(8000 - 3000, d.lp(1));
    }

    @Test
    void chainMaterialFusesFromTheDeck() {
        RealDuel d = main();
        CardInstance material = d.setCard("Chain Material", 0);
        CardInstance fusion = PtdnBatchCTest.extra(d, "Elemental HERO Flame Wingman", 0);
        CardInstance avian = d.deck("Elemental HERO Avian", 0), burst = d.grave("Elemental HERO Burstinatrix", 0);
        d.activate(0, material);
        d.settle();
        d.activate(0, d.hand("Polymerization", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion));
        assertEquals(ZoneType.BANISHED, zone(d, avian));
        assertEquals(ZoneType.BANISHED, zone(d, burst));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, fusion));
    }

    @Test
    void alchemyCycleZeroesAtkAndDrawsOnBattleDeath() {
        RealDuel d = new RealDuel();
        CardInstance cycle = d.setCard("Alchemy Cycle", 0), mine = d.monster("Dark Horus", 0), foe = d.monster("Mystical Elf", 1);
        attacked(d, foe, mine, cycle);
        int before = d.handSize(0);
        d.activate(0, cycle);
        d.settle();
        assertEquals(before + 1, d.handSize(0));
    }

    @Test
    void cyberneticHiddenTechnologyDestroysTheAttacker() {
        RealDuel d = new RealDuel();
        CardInstance tech = d.setCard("Cybernetic Hidden Technology", 0), dragon = d.monster("Cyber Dragon", 0);
        CardInstance mine = d.monster("Mystical Elf", 0), foe = d.monster("Dark Horus", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, tech);
        d.settle();
        d.toBattle(2);
        attack(d, 1, foe, mine);
        d.untilOffered(0, get(d, tech));
        d.activate(0, get(d, tech), "technology", foe);
        pick(d, dragon);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void greedDrawsTwoUnlessASpellIsRevealed() {
        RealDuel d = main();
        CardInstance greed = d.setCard("Dark Spirit Art - Greed", 0), t = d.monster("Dark Crusader", 0);
        int before = d.handSize(0);
        d.activate(0, greed);
        pick(d, t);
        d.settle();
        assertEquals(before + 2, d.handSize(0));
    }

    @Test
    void darkIllusionNegatesAnEffectTargetingADark() {
        RealDuel d = main();
        CardInstance illusion = d.setCard("Dark Illusion", 0), mine = d.monster("Dark Crusader", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance snatch = d.hand("Snatch Steal", 1);
        d.activate(1, snatch, mine);
        d.activate(0, illusion);
        d.settle();
        assertEquals(0, get(d, mine).controller());
        assertEquals(ZoneType.GRAVEYARD, zone(d, snatch));
    }

    @Test
    void escapeFromTheDarkDimensionReturnsAndRebanishes() {
        RealDuel d = main();
        CardInstance escape = d.setCard("Escape from the Dark Dimension", 0), dark = d.grave("Dark Horus", 0);
        d.e.state().moveCard(dark, ZoneType.BANISHED, 0, -1);
        d.activate(0, escape, dark);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dark));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), get(d, escape));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, dark));
    }

    @Test
    void drasticDropOffMakesTheOpponentDiscardTheDraw() {
        RealDuel d = new RealDuel();
        CardInstance drop = d.setCard("Drastic Drop Off", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.advanceTo(2, Phase.MAIN1);
        int graveBefore = d.graveSize(1);
        d.activate(1, pot);
        d.untilOffered(0, drop);
        d.activate(0, drop);
        d.settle();
        assertEquals(graveBefore + 2, d.graveSize(1), "Pot of Greed et 1 des cartes piochées");
    }

    @Test
    void allOutAttacksForcesSpecialSummonedMonstersToAttack() {
        RealDuel d = main();
        CardInstance all = d.setCard("All-Out Attacks", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance dad = d.hand("Dark Armed Dragon", 0);
        for (int i = 0; i < 3; i++) d.grave("Dark Crusader", 0);
        all.setFaceUp(true);
        assertTrue(procedure(d, dad));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, get(d, dad).position());
    }

    @Test
    void doubleTagTeamSummonsASecondGladiator() {
        RealDuel d = main();
        CardInstance tag = d.setCard("Double Tag Team", 0), darius = d.monster("Gladiator Beast Darius", 0);
        CardInstance first = d.hand("Gladiator Beast Andal", 0), second = d.deck("Gladiator Beast Andal", 0);
        CardInstance revive = d.setCard("Call of the Haunted", 0);
        CardInstance dead = d.grave("Gladiator Beast Andal", 0);
        d.activate(0, revive, dead);
        d.untilOffered(0, tag);
        d.activate(0, tag);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, second);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, second));
    }

    @Test
    void offeringToTheSnakeDeityDestroysThree() {
        RealDuel d = main();
        CardInstance offering = d.setCard("Offering to the Snake Deity", 0), snake = d.monster("Balloon Lizard", 0);
        CardInstance a = d.monster("Mystical Elf", 1), b = d.setCard("Mirror Force", 1);
        d.activate(0, offering, snake, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, snake));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void cryHavocSummonsANormalMonsterAgain() {
        RealDuel d = main();
        CardInstance havoc = d.setCard("Cry Havoc!", 0), fodder = d.grave("Dark Crusader", 0);
        CardInstance first = d.hand("Mystical Elf", 0), second = d.hand("Mystical Elf", 0);
        d.activate(0, havoc);
        d.settle();
        normal(d, first);
        d.settle();
        d.activate(0, get(d, havoc), "havoc");
        pick(d, fodder);
        d.settle();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, second);
        d.settle();
        assertEquals(2, d.e.state().player(0).monsters().size());
    }

    @Test
    void transmigrationBreakBanishesCardsReturningToTheDeck() {
        RealDuel d = main();
        CardInstance brk = d.setCard("Transmigration Break", 0), gy = d.grave("Mystical Elf", 0), card = d.hand("Mystical Elf", 0);
        d.activate(0, brk);
        d.settle();
        d.activate(0, d.hand("A Feather of the Phoenix", 0));
        pick(d, card);
        pick(d, gy);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, gy));
    }

    @Test
    void fineDiscardsTwo() {
        RealDuel d = main();
        CardInstance fine = d.setCard("Fine", 0), a = d.hand("Mystical Elf", 0), b = d.hand("Mystical Elf", 0);
        d.activate(0, fine);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void metalReflectSlimeIsAWallThatCannotAttack() {
        RealDuel d = main();
        CardInstance slime = d.setCard("Metal Reflect Slime", 0);
        d.activate(0, slime);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, slime));
        assertEquals(3000, d.e.effectiveDef(get(d, slime)));
    }

    @Test
    void zomaBurnsTheKillerWhenDestroyedByBattle() {
        RealDuel d = new RealDuel();
        CardInstance zoma = d.setCard("Zoma the Spirit", 0), foe = d.monster("Dark Horus", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, zoma);
        d.settle();
        d.toBattle(2);
        attack(d, 1, foe, get(d, zoma));
        d.settle();
        assertEquals(8000 - 3000, d.lp(1));
    }

    @Test
    void callOfTheEarthboundChoosesTheTarget() {
        RealDuel d = new RealDuel();
        CardInstance call = d.setCard("Call of the Earthbound", 0), weak = d.monster("Mystical Elf", 0), tough = d.monster("Summoned Skull", 0);
        CardInstance foe = d.monster("Dark Horus", 1);
        attacked(d, foe, weak, call);
        d.activate(0, call);
        d.passAll();
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, tough);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, weak));
        assertEquals(ZoneType.GRAVEYARD, zone(d, tough));
    }
}
