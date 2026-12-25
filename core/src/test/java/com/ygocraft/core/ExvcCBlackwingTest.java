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

/** EXVC / DP11, lot C : les « Blackwing » et leurs Pièges. */
class ExvcCBlackwingTest {
    private static final String BORA = "Blackwing - Bora the Spear", GALE = "Blackwing - Gale the Whirlwind";

    @Test
    void hillenReturnsWithASmallBlackwingAfterABigDirectHit() {
        RealDuel d = turn(4);
        CardInstance hillen = d.grave("Blackwing - Hillen the Tengu-wind", 0), gale = d.grave(GALE, 0);
        CardInstance rda = d.monster("Red Dragon Archfiend", 1);
        attack(d, rda, null);
        d.toTrigger(hillen);
        fire(d, hillen, gale);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hillen));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gale));
        assertTrue(d.e.state().card(gale.uid).isFaceUp());
    }

    @Test
    void hillenNeedsTwoThousandDirectDamageAndOnlyOncePerDuel() {
        RealDuel d = turn(4);
        CardInstance hillen = d.grave("Blackwing - Hillen the Tengu-wind", 0);
        d.grave(GALE, 0);
        CardInstance small = d.monster("Gemini Elf", 1);
        attack(d, small, null);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hillen), "1900 < 2000");

        RealDuel twice = turn(4);
        CardInstance h = twice.grave("Blackwing - Hillen the Tengu-wind", 0), g = twice.grave(GALE, 0);
        CardInstance rda = twice.monster("Red Dragon Archfiend", 1);
        attack(twice, rda, null);
        twice.toTrigger(h);
        fire(twice, h, g);
        twice.settle();
        twice.e.state().moveCard(twice.e.state().card(h.uid), ZoneType.GRAVEYARD, 0, -1);
        twice.e.state().moveCard(twice.e.state().card(g.uid), ZoneType.GRAVEYARD, 0, -1);
        twice.advanceTo(6, Phase.MAIN1);
        attack(twice, rda, null);
        twice.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(twice, h), "une fois par Duel");
    }

    @Test
    void kogarashiIsSummonedWhenABlackwingIsDestroyedByAnEffect() {
        RealDuel d = turn(3);
        CardInstance koga = d.hand("Blackwing - Kogarashi the Wanderer", 0), bora = d.monster(BORA, 0), fissure = d.hand("Smashing Ground", 0);
        d.monster(GALE, 1, ATK);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bora));
        assertEquals(ZoneType.HAND, zone(d, koga), "déclencheur optionnel refusé par settle");

        RealDuel yes = turn(3);
        CardInstance k = yes.hand("Blackwing - Kogarashi the Wanderer", 0);
        yes.monster(BORA, 0);
        CardInstance h = yes.hand("Dark Hole", 0);
        yes.activate(0, h);
        fire(yes, k);
        yes.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(yes, k));
        assertNotNull(fissure);
    }

    @Test
    void kogarashiIgnoresBattleDestructionAndNonBlackwings() {
        RealDuel d = turn(4);
        CardInstance koga = d.hand("Blackwing - Kogarashi the Wanderer", 0), bora = d.monster(BORA, 0);
        CardInstance rda = d.monster("Red Dragon Archfiend", 1);
        attack(d, rda, bora);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bora));
        assertEquals(ZoneType.HAND, zone(d, koga));
    }

    @Test
    void kogarashiAsMaterialSilencesTheOpponentOnTheSynchroSummon() {
        RealDuel d = turn(3);
        CardInstance koga = d.monster("Blackwing - Kogarashi the Wanderer", 0), bug = d.monster("Man-Eater Bug", 0);
        CardInstance trap = d.setCard("Torrential Tribute", 1), star = extra(d, "Stardust Dragon", 0);
        SynchroTest.synchro(d, star, koga, bug);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(1, trap), "l'adversaire ne peut rien activer");
            d.ok(w.player(), new Action.Pass());
        }
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, star));

        RealDuel plain = turn(3);
        CardInstance six = plain.monster("Summoned Skull", 0), t = plain.monster("Plaguespreader Zombie", 0);
        CardInstance tt = plain.setCard("Torrential Tribute", 1);
        CardInstance s = extra(plain, "Stardust Dragon", 0);
        SynchroTest.synchro(plain, s, t, six);
        plain.untilOffered(1, tt);
    }

    @Test
    void jinDestroysAWeakerDefenderAtTheStartOfTheDamageStep() {
        RealDuel d = turn(3);
        CardInstance jin = d.monster("Blackwing - Jin the Rain Shadow", 0), kuri = d.monster("Kuriboh", 1, DEF);
        attack(d, jin, kuri);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, kuri));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, jin));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void jinSparesStrongerOrFaceDownMonsters() {
        RealDuel d = turn(3);
        CardInstance jin = d.monster("Blackwing - Jin the Rain Shadow", 0), rda = d.monster("Red Dragon Archfiend", 1, DEF);
        attack(d, jin, rda);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rda));

        RealDuel down = turn(3);
        CardInstance j = down.monster("Blackwing - Jin the Rain Shadow", 0), set = down.monster("Kuriboh", 1, DOWN);
        attack(down, j, set);
        down.settle();
        // le Kuriboh face verso (DEF 200 ≤ 600) n'était pas face recto au début du Damage Step : combat normal
        assertEquals(ZoneType.GRAVEYARD, zone(down, set));
    }

    @Test
    void kochiSpecialSummonedCannotBeSynchroMaterialButNormalSummonedCan() {
        RealDuel d = turn(3);
        CardInstance kochi = d.grave("Blackwing - Kochi the Daybreak", 0), elf = d.monster("Gemini Elf", 0);
        d.activate(0, d.hand("Monster Reborn", 0), kochi);
        d.settle();
        CardInstance star = extra(d, "Stardust Dragon", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(star, d.e.state().card(kochi.uid), elf)).accepted());

        RealDuel n = turn(3);
        CardInstance k = n.hand("Blackwing - Kochi the Daybreak", 0), g = n.monster("Gemini Elf", 0);
        normal(n, 0, k);
        n.settle();
        SynchroTest.synchro(n, extra(n, "Stardust Dragon", 0), n.e.state().card(k.uid), g);
    }

    @Test
    void jetstreamSavesABlackwingDuringDamageCalculation() {
        RealDuel d = turn(4);
        CardInstance jet = d.hand("Blackwing - Jetstream the Blue Sky", 0), bora = d.monster(BORA, 0);
        CardInstance rda = d.monster("Red Dragon Archfiend", 1);
        attack(d, rda, bora);
        d.untilOffered(0, jet);
        d.activate(0, jet);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bora));
        assertEquals(ZoneType.GRAVEYARD, zone(d, jet));
        assertEquals(8000 - 1300, d.lp(0), "les dommages restent");
    }

    @Test
    void jetstreamIsNotOfferedForOtherMonsters() {
        RealDuel d = turn(4);
        CardInstance jet = d.hand("Blackwing - Jetstream the Blue Sky", 0), elf = d.monster("Gemini Elf", 0);
        CardInstance rda = d.monster("Red Dragon Archfiend", 1);
        attack(d, rda, elf);
        d.assertNeverOffered(0, jet);
    }

    @Test
    void zephyrosReturnsAFaceUpCardAndDealsDamageOncePerDuel() {
        RealDuel d = turn(3);
        CardInstance z = d.grave("Blackwing - Zephyros the Elite", 0), elf = d.monster("Gemini Elf", 0);
        d.activate(0, z);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, elf));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, z));
        assertEquals(7600, d.lp(0));
        d.e.state().moveCard(d.e.state().card(z.uid), ZoneType.GRAVEYARD, 0, -1);
        d.monster("Gemini Elf", 0);
        assertFalse(d.canUse(0, z), "une fois par Duel");
    }

    @Test
    void zephyrosNeedsAFaceUpCardAndAMonsterWhenTheFieldIsFull() {
        RealDuel d = turn(3);
        CardInstance z = d.grave("Blackwing - Zephyros the Elite", 0);
        assertFalse(d.canUse(0, z));
        for (int i = 0; i < 5; i++) d.monster("Beaver Warrior", 0);
        CardInstance spell = field(d, "Messenger of Peace", 0);
        var offer = d.offer(0, z).orElseThrow();
        d.activate(0, z);
        var q = (PendingDecision.SelectCards) d.decision();
        assertFalse(q.candidates().contains(spell.uid), "terrain plein : il faut renvoyer un monstre");
        assertNotNull(offer);
    }

    @Test
    void blackFeatherBeaconAnswersEffectDamage() {
        RealDuel d = turn(4);
        CardInstance beacon = d.setCard("Black Feather Beacon", 0), gale = d.hand(GALE, 0);
        d.hand("Blackwing - Kogarashi the Wanderer", 0);
        CardInstance hino = d.hand("Hinotama", 1);
        assertFalse(d.canUse(0, beacon));
        d.activate(1, hino);
        d.untilOffered(0, beacon);
        d.activate(0, beacon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gale));
    }

    @Test
    void blackReturnBouncesAFoeAndGainsItsAttack() {
        RealDuel d = turn(3);
        CardInstance ret = d.setCard("Black Return", 0), gale = d.grave(GALE, 0), elf = d.monster("Gemini Elf", 1);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, gale);
        d.untilOffered(0, ret);
        d.activate(0, ret, elf);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, elf));
        assertEquals(8000 + 1900, d.lp(0));
    }

    @Test
    void blackReturnIgnoresNormalSummonsAndOtherMonsters() {
        RealDuel d = turn(3);
        CardInstance ret = d.setCard("Black Return", 0), gale = d.hand(GALE, 0);
        d.monster("Gemini Elf", 1);
        normal(d, 0, gale);
        d.assertNeverOffered(0, ret);

        RealDuel other = turn(3);
        CardInstance r2 = other.setCard("Black Return", 0), elf = other.grave("Gemini Elf", 0);
        other.monster("Sangan", 1);
        other.activate(0, other.hand("Monster Reborn", 0), elf);
        other.settle();
        assertFalse(other.canUse(0, r2));
        assertNotNull(List.of(r2));
    }
}
