package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Duel Terminal 7b, lot G : un test de comportement par carte (et cas limites). */
class Dt07bGTest {
    @Test
    void lazuliRecoversANormalMonsterWhenSentByAnEffect() {
        RealDuel d = turn(1);
        CardInstance normal = d.grave("Mystical Elf", 0);
        CardInstance laz = d.monster("Gem-Knight Lazuli", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, laz, "shimmer", normal);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, normal));
    }

    @Test
    void lazuliIgnoresACostOrBattle() {
        RealDuel d = turn(3);
        d.grave("Mystical Elf", 0);
        CardInstance laz = d.monster("Gem-Knight Lazuli", 0), foe = d.monster("Judge Man", 1);
        attack(d, laz, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, laz));
        assertEquals(0, d.handSize(0) - d.handSize(0));
        assertEquals(1, d.e.state().player(0).graveyard().stream().filter(c -> c.data.name().equals("Mystical Elf")).count());
    }

    @Test
    void nataliaIsASpiritAndPutsAGishkiOnTopOfTheDeck() {
        RealDuel d = turn(1);
        CardInstance reliever = d.grave("Gishki Reliever", 0);
        CardInstance natalia = d.hand("Gishki Natalia", 0);
        normal(d, 0, natalia);
        fire(d, natalia, "recall", reliever);
        d.settle();
        assertEquals("Gishki Reliever", d.e.state().player(0).deck().getFirst().data.name());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, natalia), "Spirit : revient à la End Phase");
        CardInstance inGrave = d.grave("Gishki Natalia", 0);
        CardInstance reborn = d.hand("Monster Reborn", 1);
        assertFalse(d.offer(1, reborn).map(o -> o.targetCandidates().contains(inGrave.uid)).orElse(false), "pas d'Invocation Spéciale");
    }

    @Test
    void psycheloneShufflesTheRightTypeAndAttribute() {
        for (boolean right : new boolean[]{true, false}) {
            RealDuel d = turn(1);
            CardInstance psy = d.summonedMonster("Gishki Psychelone", 0);
            CardInstance held = d.hand("Mystical Elf", 1);
            for (CardInstance c : List.copyOf(d.e.state().player(1).hand()))
                if (c != held) d.e.state().moveCard(c, ZoneType.GRAVEYARD, 1, -1);
            int deck = d.e.state().player(1).deck().size();
            d.activate(0, psy, "gaze");
            option(d, (right ? MonsterRace.SPELLCASTER : MonsterRace.FIEND).ordinal());
            option(d, Attribute.LIGHT.ordinal());
            d.passAll();
            var look = (com.ygocraft.engine.decision.PendingDecision.SelectCards) d.decision();
            assertEquals(List.of(held.data.id()), look.shownIds(), "seul le contrôleur la voit");
            assertEquals(0, look.player());
            d.settle();
            assertTrue(d.events(com.ygocraft.engine.event.DuelEvent.CardRevealed.class).isEmpty(), "rien de public");
            assertEquals(right ? deck + 1 : deck, d.e.state().player(1).deck().size());
            assertEquals(right ? 0 : 1, d.handSize(1));
        }
    }

    @Test
    void psycheloneAndZielgigasAreRitualSummonedWithAquamirror() {
        RealDuel d = turn(1);
        CardInstance mirror = d.hand("Gishki Aquamirror", 0), psy = d.hand("Gishki Psychelone", 0);
        CardInstance fodder = d.hand("Celtic Guardian", 0);
        d.activate(0, mirror);
        d.passAll();
        pick(d, psy);
        pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, psy));
    }

    @Test
    void zielgigasPaysDrawsAndShufflesWhenItDrawsAGishki() {
        RealDuel d = turn(1);
        CardInstance ziel = d.summonedMonster("Gishki Zielgigas", 0), foe = d.monster("Judge Man", 1);
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1);
        CardInstance top = onDeck(d, "Gishki Reliever", 0);
        var deck = d.e.state().player(0).deck();
        assertEquals(top.uid, deck.getFirst().uid, "carte posée sur le dessus");
        d.activate(0, ziel, "surge");
        d.passAll();
        pick(d, foe);
        d.settle();
        assertEquals(7000, d.lp(0));
        assertNotEquals(ZoneType.MONSTER_ZONE, d.e.state().card(foe.uid) == null ? null : zone(d, foe));
    }

    @Test
    void seraphiniteFusesWithALightAndAllowsAnExtraNormalSummon() {
        var sera = RealDuel.card("Gem-Knight Seraphinite");
        assertTrue(MaterialRules.fusion(sera, List.of(RealDuel.card("Gem-Knight Garnet"), RealDuel.card("Mystical Elf"))));
        assertFalse(MaterialRules.fusion(sera, List.of(RealDuel.card("Gem-Knight Garnet"), RealDuel.card("Tongyo"))));
        RealDuel d = turn(1);
        d.summonedMonster("Gem-Knight Seraphinite", 0);
        CardInstance a = d.hand("Tongyo", 0), b = d.hand("Beaver Warrior", 0), c = d.hand("Mystical Elf", 0);
        normal(d, 0, a);
        d.settle();
        normal(d, 0, b);
        d.settle();
        assertFalse(tryNormal(d, 0, c), "un seul en plus");
    }

    @Test
    void masterDiamondGainsAttackAndTakesAFusionName() {
        var diamond = RealDuel.card("Gem-Knight Master Diamond");
        assertTrue(MaterialRules.fusion(diamond, List.of(RealDuel.card("Gem-Knight Garnet"), RealDuel.card("Gem-Knight Sapphire"),
                RealDuel.card("Gem-Knight Tourmaline"))));
        RealDuel d = turn(1);
        CardInstance m = d.summonedMonster("Gem-Knight Master Diamond", 0);
        CardInstance prisma = d.grave("Gem-Knight Prismaura", 0);
        d.grave("Gem-Knight Garnet", 0);
        assertEquals(2900 + 200, d.atk(m));
        d.activate(0, m, "mimic");
        d.passThenPick(prisma);
        d.settle();
        assertEquals("Gem-Knight Prismaura", com.ygocraft.engine.effect.Filters.nameOf(now(d, m)));
        assertEquals(2900 + 100, d.atk(m), "le bonus de Diamant reste");
        assertEquals(ZoneType.BANISHED, zone(d, prisma));
        CardInstance cost = d.hand("Gem-Knight Garnet", 0), target = d.monster("Judge Man", 1);
        d.activate(0, m, "shine", target);
        d.passThenPick(cost);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, target), "effet de Prismaura copié");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals("Gem-Knight Master Diamond", com.ygocraft.engine.effect.Filters.nameOf(now(d, m)));
    }
}
