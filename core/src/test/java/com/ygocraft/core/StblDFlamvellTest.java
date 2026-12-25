package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.StblDWattTest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** STBL / DT04 / YDT1 / JMPS6, lot D : Neo Flamvell, Closed Forest, Tokkosho, Troposphere, Koa'ki Ring. */
class StblDFlamvellTest {
    static void graves(RealDuel d, int p, int n) {
        for (int i = 0; i < n; i++) d.grave("Fissure", p);
    }

    @Test
    void originNeedsAnotherFlamvellAndASmallEnemyGraveyard() {
        RealDuel d = main();
        CardInstance origin = d.hand("Neo Flamvell Origin", 0);
        assertFalse(tryProcedure(d, 0, origin));
        d.monster("Neo Flamvell Origin", 0);
        assertFalse(tryProcedure(d, 0, origin), "un autre Origin ne compte pas");
        d.monster("Flamvell Poun", 0);
        graves(d, 1, 4);
        assertFalse(tryProcedure(d, 0, origin), "4 cartes adverses");
        d.e.state().moveCard(d.e.state().player(1).graveyard().getFirst(), ZoneType.BANISHED, 1, -1);
        procedure(d, 0, origin);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, origin));
    }

    @Test
    void hedgehogBanishesWhenItDiesInBattle() {
        RealDuel d = main();
        CardInstance hog = d.monster("Neo Flamvell Hedgehog", 0), elf = d.monster("Gemini Elf", 1),
                prey = d.grave("Fissure", 1);
        attack(d, hog, elf);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, prey));
    }

    @Test
    void hedgehogRecoversALowDefFireWhenDestroyedByAnEffect() {
        RealDuel d = main();
        CardInstance hog = d.monster("Neo Flamvell Hedgehog", 0), poun = d.grave("Flamvell Poun", 0),
                hole = d.hand("Dark Hole", 0);
        d.grave("Neo Flamvell Hedgehog", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, poun));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hog));
    }

    @Test
    void shamanBanishesAndBurnsWithoutEnemySpells() {
        RealDuel d = main();
        CardInstance shaman = d.monster("Neo Flamvell Shaman", 0), foe = d.monster("Watthopper", 1),
                prey = d.grave("Gemini Elf", 1);
        d.grave("Flamvell Poun", 0);
        d.grave("Flamvell Poun", 0);
        d.grave("Flamvell Poun", 0);
        attack(d, shaman, foe);
        d.settle();
        assertEquals(1700 + 500, damage(d, 1));
        assertTrue(zone(d, prey) == ZoneType.BANISHED || zone(d, foe) == ZoneType.BANISHED);
    }

    @Test
    void shamanDoesNotBurnWhenTheEnemyHasASpellAndNeedsThreeFlamvells() {
        RealDuel d = main();
        CardInstance shaman = d.monster("Neo Flamvell Shaman", 0), foe = d.monster("Watthopper", 1);
        d.grave("Fissure", 1);
        d.grave("Flamvell Poun", 0);
        d.grave("Flamvell Poun", 0);
        attack(d, shaman, foe);
        d.settle();
        assertEquals(1700, damage(d, 1), "2 Flamvell seulement : pas d'effet");
        assertEquals(2, d.graveSize(1));
        CardInstance again = d.monster("Neo Flamvell Shaman", 0), other = d.monster("Watthopper", 1);
        d.grave("Flamvell Poun", 0);
        d.ok(0, new Action.DeclareAttack(again.uid, other.uid));
        d.settle();
        assertEquals(3400, damage(d, 1), "Magie au Cimetière adverse : pas de 500");
    }

    @Test
    void garudaBanishesDuringYourEndPhaseWithAnotherFlamvell() {
        RealDuel d = main();
        d.monster("Neo Flamvell Garuda", 0);
        CardInstance prey = d.grave("Fissure", 1);
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, prey), "seule : rien");
        d.endTurn();
        d.monster("Flamvell Poun", 0);
        d.endTurn();
        assertEquals(ZoneType.BANISHED, zone(d, prey));
    }

    @Test
    void sabreFollowsTheEnemyGraveyard() {
        RealDuel d = main();
        CardInstance sabre = d.monster("Neo Flamvell Sabre", 0);
        assertEquals(2100, d.atk(sabre));
        graves(d, 1, 4);
        assertEquals(2100, d.atk(sabre));
        graves(d, 1, 1);
        assertEquals(1500, d.atk(sabre));
        graves(d, 1, 3);
        assertEquals(1200, d.atk(sabre));
    }

    @Test
    void deityBanishesUpToTheEnemyHandSize() {
        RealDuel d = main();
        CardInstance baby = d.monster("Flamvell Baby", 0), commando = d.monster("Flamvell Commando", 0);
        d.hand("Fissure", 1);
        d.hand("Fissure", 1);
        graves(d, 1, 3);
        CardInstance deity = extra(d, "Ancient Flamvell Deity", 0);
        SynchroTest.synchro(d, deity, baby, commando);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(2, q.max());
        d.ok(0, new Action.Select(q.candidates().subList(0, 2)));
        d.settle();
        assertEquals(2900, d.atk(deity));
        assertEquals(1, d.graveSize(1));
    }

    @Test
    void closedForestBoostsBeastsAndBlocksFieldSpells() {
        RealDuel d = main();
        CardInstance forest = field(d, "Closed Forest", 0), dog = d.monster("Flamvell Firedog", 0),
                foe = d.monster("Flamvell Firedog", 1), castle = d.hand("Wattcastle", 0);
        d.grave("Gemini Elf", 0);
        d.grave("Gemini Elf", 0);
        d.grave("Fissure", 0);
        assertEquals(2100, d.atk(dog));
        assertEquals(1900, d.atk(foe));
        assertFalse(d.canUse(0, castle));
        CardInstance typhoon = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, typhoon, forest);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, forest));
        assertFalse(d.canUse(0, castle), "le tour de sa destruction");
        d.endTurn();
        d.endTurn();
        assertTrue(d.canUse(0, castle));
    }

    @Test
    void tokkoshoBanishesUpToTwoMonsters() {
        RealDuel d = main();
        CardInstance elf = d.monster("Gemini Elf", 0), sword = d.hand("Tokkosho of Ghost Destroying", 0);
        CardInstance a = d.grave("Wattfox", 1), b = d.grave("Wattkid", 1), spell = d.grave("Fissure", 1);
        d.activate(0, sword, elf);
        d.settle();
        attack(d, elf, null);
        fire(d, sword, a, b);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell));
    }

    @Test
    void troposphereNeedsWingedBeastTributesAndIgnoresTraps() {
        RealDuel d = main();
        CardInstance tropo = d.hand("Troposphere", 0), elf = d.monster("Gemini Elf", 0), elf2 = d.monster("Gemini Elf", 0),
                h1 = d.monster("Harpie Lady", 0), h2 = d.monster("Harpie Lady 1", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(tropo.uid, List.of(elf.uid))).accepted());
        normal(d, 0, tropo, h1);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tropo));
        CardInstance mirror = d.setCard("Mirror Force", 1);
        attack(d, tropo, null);
        d.activate(1, mirror);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tropo));
    }

    @Test
    void koakiRingRevealsACoreAndHurtsBoth() {
        RealDuel d = main();
        CardInstance ring = d.hand("Koa'ki Ring", 0), elf = d.monster("Gemini Elf", 1);
        assertFalse(d.canUse(0, ring), "pas d'Iron Core en main");
        CardInstance core = d.hand("Iron Core of Koa'ki Meiru", 0);
        d.activate(0, ring, elf);
        StblDGenexTest.pickIfAsked(d, core);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
        assertEquals(ZoneType.HAND, zone(d, core));
        assertEquals(1000, damage(d, 0));
        assertEquals(1000, damage(d, 1));
    }

    /** Bug trouvé par le fuzz d'équipe : Tyler the Great Warrior plantait en détruisant un Piège-Monstre. */
    @Test
    void tylerSurvivesDestroyingATrapMonster() {
        RealDuel d = main();
        CardInstance tyler = d.monster("Tyler the Great Warrior", 0), apophis = d.setCard("Embodiment of Apophis", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, apophis);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        attack(d, tyler, apophis);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, apophis));
    }
}
