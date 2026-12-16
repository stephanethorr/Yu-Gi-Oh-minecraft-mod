package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** AST, lot E — Pièges Continus et Armor Break. */
class AstBatchETest {

    private static CardInstance faceUpTrap(RealDuel d, String name, int p) {
        CardInstance c = d.setCard(name, p);
        d.activate(p, c);
        d.settle();
        assertTrue(c.zone().isOnField() && c.isFaceUp(), name);
        return c;
    }

    @Test
    void backfireBurnsWhenAFaceUpFireMonsterOfYoursIsDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance fire = d.monster("Flame Dancer", 0), earth = d.monster("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        faceUpTrap(d, "Backfire", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, fire.zone());
        assertEquals(ZoneType.GRAVEYARD, earth.zone());
        assertEquals(8000 - 500, d.lp(1), "un seul monstre FIRE : 500");
    }

    @Test
    void backfireIgnoresTheOpponentsFireMonsters() {
        RealDuel d = new RealDuel();
        d.monster("Flame Dancer", 1);
        d.advanceTo(1, Phase.MAIN1);
        faceUpTrap(d, "Backfire", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(8000, d.lp(1));
    }

    @Test
    void wallOfRevealingLightLocksWeakAttackersForThePaidAmount() {
        RealDuel d = new RealDuel();
        CardInstance weak = d.monster("Gemini Elf", 1), strong = d.monster("Summoned Skull", 1);
        d.monster("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance wall = d.setCard("Wall of Revealing Light", 0);
        d.activate(0, wall);
        PgdBatchATest.option(d, "ygocraft.option.lp_2000");
        d.settle();
        assertEquals(8000 - 2000, d.lp(0));
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(weak.uid, d.e.state().player(0).monsters().getFirst().uid)).accepted(), "ATK 1900 ≤ 2000");
        assertTrue(d.submit(1, new Action.DeclareAttack(strong.uid, d.e.state().player(0).monsters().getFirst().uid)).accepted(), "ATK 2500 > 2000");
    }

    @Test
    void judgmentOfTheDesertLocksOnlyMonstersFlippedAfterIt() {
        RealDuel d = new RealDuel();
        CardInstance flipped = d.monster("Beaver Warrior", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance before = d.monster("Gemini Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        faceUpTrap(d, "Judgment of the Desert", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.FlipSummon(flipped.uid));
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertFalse(d.submit(1, new Action.ChangePosition(flipped.uid)).accepted(), "retourné après l'activation : position figée");
        assertTrue(d.submit(1, new Action.ChangePosition(before.uid)).accepted());
    }

    @Test
    void desCounterblowDestroysADirectAttacker() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        faceUpTrap(d, "Des Counterblow", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 2500, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
    }

    @Test
    void labyrinthOfNightmareFlipsTheTurnPlayersPositionsEachEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Summoned Skull", 0), foe = d.monster("Dark Magician", 1);
        d.advanceTo(1, Phase.MAIN1);
        faceUpTrap(d, "Labyrinth of Nightmare", 0);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, mine.position(), "End Phase du joueur 0");
        assertEquals(BattlePosition.FACE_UP_ATTACK, foe.position());
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, foe.position(), "End Phase du joueur 1");
        assertEquals(BattlePosition.FACE_UP_DEFENSE, mine.position());
    }

    @Test
    void soulResurrectionSummonsInDefenseAndIsLinkedBothWays() {
        RealDuel d = new RealDuel();
        CardInstance dead = d.grave("Gemini Elf", 0), skull = d.grave("Summoned Skull", 0);
        d.grave("Kuriboh", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance res = d.setCard("Soul Resurrection", 0);
        d.activate(0, res, dead);
        d.settle();
        CardInstance back = d.e.state().player(0).monsters().getFirst();
        assertEquals("Gemini Elf", back.data.name());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, back.position());
        d.activate(0, d.hand("Raigeki", 1) == null ? null : d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, res.zone(), "le monstre détruit entraîne la carte");
        assertNotNull(skull);
    }

    @Test
    void soulResurrectionLeavingTheFieldDestroysTheMonster() {
        RealDuel d = new RealDuel();
        CardInstance dead = d.grave("Gemini Elf", 0);
        CardInstance foeRemove = d.hand("Remove Trap", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance res = d.setCard("Soul Resurrection", 0);
        d.activate(0, res, dead);
        d.settle();
        CardInstance back = d.e.state().player(0).monsters().getFirst();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, foeRemove, res);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, res.zone());
        assertEquals(ZoneType.GRAVEYARD, back.zone());
    }

    @Test
    void armorBreakNegatesAndDestroysAnEquipSpell() {
        RealDuel d = new RealDuel();
        CardInstance target = d.monster("Beaver Warrior", 1);
        CardInstance equip = d.hand("Mystical Moon", 1);
        CardInstance armor = d.setCard("Armor Break", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, equip, target);
        d.activate(0, armor);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, equip.zone());
        assertEquals(1200, d.e.effectiveAtk(target), "pas de bonus");
    }
}
