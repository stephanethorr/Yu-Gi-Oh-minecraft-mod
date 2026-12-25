package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Generation Force, lot B. */
class GenfBCardsTest {

    @Test
    void gemElephantBouncesItselfAndHardensInBattle() {
        RealDuel d = turn(1);
        CardInstance elephant = d.monster("Gem-Elephant", 0);
        d.activate(0, elephant, "bounce");
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, elephant));

        RealDuel d2 = turn(2);
        CardInstance wall = d2.monster("Gem-Elephant", 0, DEF), vanilla = d2.hand("Beaver Warrior", 0);
        assertTrue(d2.offer(0, wall, "harden").isEmpty(), "hors calcul des dommages");
        attack(d2, d2.monster("Gene-Warped Warwolf", 1), wall);
        d2.untilOffered(0, wall);
        d2.activate(0, wall, "harden");
        d2.passThenPick(vanilla);
        d2.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d2, wall));
        assertEquals(2900, d2.e.effectiveDef(now(d2, wall)));
        assertEquals(ZoneType.GRAVEYARD, zone(d2, vanilla));
    }

    @Test
    void lavalCannoneerTwicePerTurn() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance cannon = d.monster("Laval Magma Cannoneer", 0);
        for (int i = 0; i < 3; i++) d.hand("Laval Miller", 0);
        int lp = d.lp(1);
        for (int i = 0; i < 2; i++) {
            d.activate(0, cannon, "cannon");
            d.settle();
        }
        assertEquals(lp - 1000, d.lp(1));
        assertTrue(d.offer(0, cannon, "cannon").isEmpty(), "2 fois au plus");
    }

    @Test
    void lavalCannoneerNeedsAFireMonsterInHand() {
        RealDuel d = turn(1);
        assertTrue(d.offer(0, d.monster("Laval Magma Cannoneer", 0), "cannon").isEmpty());
    }

    @Test
    void gishkiDivinerAddsOnlyTheDeclaredCard() {
        for (boolean right : new boolean[]{true, false}) {
            RealDuel d = turn(1);
            CardInstance diviner = d.monster("Gishki Diviner", 0);
            CardInstance top = d.e.state().player(0).deck().getFirst();
            d.activate(0, diviner, "divine");
            d.passAll();
            PgdBatchATest.card(d, right ? top.data.name() : "Raigeki");
            d.settle();
            assertEquals(right ? ZoneType.HAND : ZoneType.DECK, zone(d, top));
            if (!right) assertSame(top, d.e.state().player(0).deck().getFirst());
            assertTrue(d.offer(0, diviner, "divine").isEmpty());
        }
    }

    @Test
    void gustoCodorRecruitsAWindPsychic() {
        RealDuel d = turn(3);
        CardInstance codor = d.monster("Gusto Codor", 0), prey = d.monster("Gem-Elephant", 1);
        CardInstance winda = onDeck(d, "Winda, Priestess of Gusto", 0);
        onDeck(d, "Gusto Gulldo", 0);
        attack(d, codor, prey);
        d.toTrigger(codor);
        fire(d, codor);
        pick(d, winda);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, winda));
    }

    @Test
    void vylonFilamentSilencesOnAttackAndSearchesWhenSent() {
        RealDuel d = turn(3);
        CardInstance vylon = d.monster("Vylon Vanguard", 0), filament = d.hand("Vylon Filament", 0);
        d.activate(0, filament, vylon);
        d.settle();
        CardInstance trap = d.setCard("Mirror Force", 1), spell = onDeck(d, "Vylon Material", 0);
        attack(d, vylon, null);
        assertTrue(d.offer(1, trap).isEmpty(), "aucune Magie/Piège pendant l'attaque");
        d.settle();
        assertTrue(d.lp(1) < 8000);
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        d.activate(1, mst, filament);
        d.passAll();
        fire(d, filament);
        d.passThenPick(spell);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, spell));
    }

    @Test
    void vylonFilamentOnlyOnVylon() {
        RealDuel d = turn(1);
        d.monster("Beaver Warrior", 0);
        assertTrue(d.offer(0, d.hand("Vylon Filament", 0)).isEmpty());
    }

    @Test
    void whirlflameCountersATrapThenComesBack() {
        RealDuel d = turn(3);
        CardInstance attacker = d.monster("Gene-Warped Warwolf", 0), flame = d.setCard("Burgeoning Whirlflame", 0);
        CardInstance laval = d.hand("Laval Miller", 0), force = d.setCard("Mirror Force", 1);
        attack(d, attacker, null);
        d.untilOffered(1, force);
        d.activate(1, force);
        d.untilOffered(0, flame);
        d.activate(0, flame);
        d.passThenPick(laval);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, force));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, attacker));
        assertEquals(ZoneType.GRAVEYARD, zone(d, laval));
        d.endTurn();
        CardInstance f1 = d.grave("Laval Miller", 1), a = d.grave("Laval Warrior", 0);
        d.grave("Laval Miller", 0);
        assertNotNull(f1);
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, flame, "grave_rekindle");
        d.passThenPick(a, laval);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, flame));
        assertEquals(ZoneType.BANISHED, zone(d, a));
    }

    @Test
    void steelswarmRoachNegatesALevelFiveSpecialSummonOnly() {
        RealDuel d = turn(1);
        CardInstance roach = extra(d, "Steelswarm Roach", 1);
        d.e.state().moveCard(roach, ZoneType.MONSTER_ZONE, 1, 4);
        roach.setPosition(com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK);
        roach.setFaceUp(true);
        d.e.state().moveCard(d.monster("Beaver Warrior", 1), ZoneType.OVERLAY, 1, roach.uid);
        CardInstance dragon = d.hand("Cyber Dragon", 0);
        d.monster("Beaver Warrior", 1);
        procedure(d, 0, dragon);
        d.untilOffered(1, roach);
        d.activate(1, roach, "deny");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
        assertTrue(now(d, roach).overlayUnits().isEmpty());
    }

    @Test
    void steelswarmRoachIgnoresNormalAndSmallSummons() {
        RealDuel d = turn(1);
        CardInstance roach = extra(d, "Steelswarm Roach", 1);
        d.e.state().moveCard(roach, ZoneType.MONSTER_ZONE, 1, 4);
        roach.setPosition(com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK);
        roach.setFaceUp(true);
        d.e.state().moveCard(d.monster("Beaver Warrior", 1), ZoneType.OVERLAY, 1, roach.uid);
        d.assertNeverOffered(1, roach);
        normal(d, 0, d.hand("Beaver Warrior", 0));
        assertTrue(d.offer(1, roach, "deny").isEmpty());
    }
}
