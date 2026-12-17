package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATest.pick;
import static org.junit.jupiter.api.Assertions.*;

/** FET, lot B : monstres à effet simples. */
class FetBatchBTest {
    private static final int DIRECT = Action.DeclareAttack.DIRECT;

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    @Test
    void granmargDestroysASetCardWhenTributeSummoned() {
        RealDuel d = new RealDuel();
        CardInstance granmarg = d.hand("Granmarg the Rock Monarch", 0), t = d.monster("Dark Gray", 0);
        CardInstance trap = d.setCard("Threatening Roar", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(granmarg.uid, List.of(t.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void golemSentryHidesThenBouncesWhenFlipSummoned() {
        RealDuel d = new RealDuel();
        CardInstance golem = d.monster("Golem Sentry", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, golem, "hide");
        d.settle();
        assertFalse(d.e.state().card(golem.uid).isFaceUp());
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(golem.uid));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, elf));
    }

    @Test
    void abareUshioniHurtsOneOfThePlayers() {
        RealDuel d = new RealDuel();
        CardInstance ushioni = d.monster("Abare Ushioni", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, ushioni);
        d.settle();
        assertEquals(15000, d.lp(0) + d.lp(1));
        assertFalse(d.canUse(0, ushioni), "une fois par tour");
    }

    @Test
    void shadowslayerAttacksDirectlyOnlyIfAllFoesDefend() {
        RealDuel d = new RealDuel();
        CardInstance slayer = d.monster("Shadowslayer", 0);
        CardInstance elf = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(slayer.uid, DIRECT));
        d.settle();
        assertEquals(8000 - 1400, d.lp(1));

        RealDuel d2 = new RealDuel();
        CardInstance s2 = d2.monster("Shadowslayer", 0);
        d2.monster("Mystical Elf", 1);
        d2.toBattle(3);
        assertFalse(d2.submit(0, new Action.DeclareAttack(s2.uid, DIRECT)).accepted());
        assertNotNull(elf);
    }

    @Test
    void bigTuskedMammothStopsFreshlySummonedAttackers() {
        RealDuel d = new RealDuel();
        d.monster("Big-Tusked Mammoth", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance beaver = d.hand("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NormalSummon(beaver.uid, List.of()));
        d.settle();
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(beaver.uid, DIRECT)).accepted());
    }

    @Test
    void catnippedKittyHidesBehindBeastsAndZeroesDefense() {
        RealDuel d = new RealDuel();
        CardInstance kitty = d.monster("Catnipped Kitty", 0);
        d.monster("Silver Fang", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, kitty, "def0", elf);
        d.settle();
        assertEquals(0, d.e.effectiveDef(d.e.state().card(elf.uid)));
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(elf.uid, kitty.uid)).accepted(), "pas attaquable");
        assertEquals(2000, d.e.effectiveDef(d.e.state().card(elf.uid)), "jusqu'à la fin du tour");
    }

    @Test
    void chironDiscardsASpellToDestroyASpellTrap() {
        RealDuel d = new RealDuel();
        CardInstance chiron = d.monster("Chiron the Mage", 0);
        d.hand("Meteor of Destruction", 0);
        CardInstance trap = d.setCard("Threatening Roar", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, chiron, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void mechaDogMarronHurtsBothPlayersWhenDestroyedByBattle() {
        RealDuel d = new RealDuel();
        d.monster("Mecha-Dog Marron", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 1);
        CardInstance marron = d.where(0, ZoneType.MONSTER_ZONE, c -> true).getFirst();
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(beaver.uid, marron.uid));
        d.settle();
        assertEquals(8000 - 200 - 1000, d.lp(0));
        assertEquals(7000, d.lp(1));
    }

    @Test
    void mechaDogMarronHurtsTheOpponentWhenDestroyedByAnEffect() {
        RealDuel d = new RealDuel();
        CardInstance marron = d.monster("Mecha-Dog Marron", 0);
        CardInstance ghq = d.setCard("Assault on GHQ", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, ghq, marron);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(7000, d.lp(1));
    }

    @Test
    void hyenaCallsItsPackWhenDestroyedByBattle() {
        RealDuel d = new RealDuel();
        CardInstance hyena = d.monster("Hyena", 0);
        CardInstance h1 = d.deck("Hyena", 0), h2 = d.deck("Hyena", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(beaver.uid, hyena.uid));
        PgdBatchDTest.fire(d, hyena, "hyena");
        d.passAll();
        pick(d, h1, h2);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, h1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, h2));
    }

    @Test
    void bladeRabbitDestroysAMonsterWhenSwitchedToDefense() {
        RealDuel d = new RealDuel();
        CardInstance rabbit = d.monster("Blade Rabbit", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.ChangePosition(rabbit.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
    }

    @Test
    void kangarooChampPutsItsBattleOpponentInDefense() {
        RealDuel d = new RealDuel();
        CardInstance roo = d.monster("Kangaroo Champ", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance kitty = d.monster("Catnipped Kitty", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(kitty.uid, roo.uid));
        d.settle();
        assertTrue(d.e.state().card(kitty.uid).position().isDefense());
    }

    @Test
    void elementValkyrieGains500WithAFireMonster() {
        RealDuel d = new RealDuel();
        CardInstance v = d.monster("Element Valkyrie", 0);
        assertEquals(1500, d.atk(v));
        d.monster("Flame Manipulator", 1);
        assertEquals(2000, d.atk(v));
    }

    @Test
    void elementDoomAttacksAgainWithAWindMonster() {
        RealDuel d = new RealDuel();
        CardInstance doom = d.monster("Element Doom", 0);
        d.monster("Harpie Lady", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance gray = d.monster("Dark Gray", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(doom.uid, gray.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gray));
        d.ok(0, new Action.DeclareAttack(doom.uid, DIRECT));
        d.settle();
        assertEquals(8000 - 700 - 1500, d.lp(1));
    }
}
