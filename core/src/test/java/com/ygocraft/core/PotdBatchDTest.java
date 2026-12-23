package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PotdBatchATest.*;
import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.extra;
import static com.ygocraft.core.SoiBatchATest.zone;
import static org.junit.jupiter.api.Assertions.*;

/** POTD, lot C : Chimeratech Overdragon, Future Fusion, Mausoleum, Dark Panther, Common Soul, Royal Writ, Rallis. */
class PotdBatchDTest {

    @Test
    void darkPantherCopiesNameAndEffectsUntilTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance p = d.monster("Neo-Spacian Dark Panther", 0), dol = d.monster("Neo-Spacian Aqua Dolphin", 1);
        d.hand("Dark Hole", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, p, dol);
        d.settle();
        assertEquals("Neo-Spacian Aqua Dolphin", d.e.state().card(p.uid).data.name());
        assertEquals(1000, d.atk(p), "ses propres stats");
        assertTrue(d.e.activatable(0).stream().anyMatch(a -> a.uid() == p.uid && a.effectKey().equals("dolphin")));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals("Neo-Spacian Dark Panther", d.e.state().card(p.uid).data.name());
    }

    @Test
    void rallisGrowsThenLeavesUntilTheNextBattlePhase() {
        RealDuel d = new RealDuel();
        CardInstance bird = d.monster("Rallis the Star Bird", 0), four = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        attack(d, 0, bird, four);
        d.settle();
        assertEquals(8000 - (800 + 800 - 1200), d.lp(1));
        assertEquals(ZoneType.BANISHED, zone(d, bird));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, bird));
        d.toBattle(5);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bird));
        assertEquals(800, d.atk(bird));
    }

    @Test
    void overdragonCountsItsMaterials() {
        RealDuel d = new RealDuel();
        CardInstance dragon = extra(d, "Chimeratech Overdragon", 0), poly = d.hand("Polymerization", 0);
        CardInstance cyber = d.hand("Cyber Dragon", 0), a = d.hand("Mechanical Snail", 0), b = d.monster("Mechanical Snail", 0);
        CardInstance trap = d.setCard("Trap Hole", 0);
        CardInstance x = d.monster("Elemental HERO Avian", 1), y = d.monster("Elemental HERO Avian", 1), z = d.monster("Elemental HERO Avian", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, poly);
        answer(d, "ygocraft.select.fusion_materials", cyber.uid, a.uid);
        answer(d, "ygocraft.select.more_materials", b.uid);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(2400, d.atk(dragon));
        d.toBattle(3);
        for (CardInstance m : List.of(x, y, z)) { attack(d, 0, dragon, m); d.settle(); }
        assertTrue(attackRefused(d, 0, dragon, null));
        for (CardInstance m : List.of(x, y, z)) assertEquals(ZoneType.GRAVEYARD, zone(d, m));
    }

    @Test
    void futureFusionSendsThenSummonsAndSharesItsFate() {
        RealDuel d = new RealDuel();
        CardInstance future = d.hand("Future Fusion", 0), wing = extra(d, "Elemental HERO Flame Wingman", 0);
        CardInstance av = d.deck("Elemental HERO Avian", 0), bu = d.deck("Elemental HERO Burstinatrix", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, future);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, av));
        assertEquals(ZoneType.GRAVEYARD, zone(d, bu));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, wing));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wing));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), future);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wing));
    }

    @Test
    void commonSoulLendsANeoSpacian() {
        RealDuel d = new RealDuel();
        CardInstance soul = d.hand("Common Soul", 0), dol = d.hand("Neo-Spacian Aqua Dolphin", 0), t = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, soul, t);
        d.settle();
        assertEquals(1, d.e.state().card(dol.uid).controller());
        assertEquals(1200 + 600, d.atk(t));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), soul);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, dol));
        assertEquals(0, d.e.state().card(dol.uid).controller());
    }

    @Test
    void mausoleumReplacesTributesWithLifePoints() {
        RealDuel d = new RealDuel();
        CardInstance tomb = d.hand("Mausoleum of the Emperor", 1), skull = d.hand("Summoned Skull", 0), low = d.hand("Beaver Warrior", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, tomb);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.e.activatable(0).stream().noneMatch(a -> a.effectKey().equals("mausoleum_two")), "aucun monstre à 2 Sacrifices");
        d.activate(0, tomb);
        d.settle();
        assertEquals(7000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
        assertFalse(d.submit(0, new Action.NormalSummon(low.uid, List.of())).accepted(), "c'est l'Invocation Normale du tour");
    }

    @Test
    void royalWritHurtsOneOfTheTwoPlayers() {
        for (boolean used : new boolean[]{true, false}) {
            RealDuel d = new RealDuel();
            CardInstance writ = d.setCard("Royal Writ of Taxation", 0);
            d.advanceTo(3, Phase.MAIN1);
            for (CardInstance c : List.copyOf(d.e.state().player(1).hand())) d.e.state().moveCard(c, ZoneType.GRAVEYARD, 1, -1);
            for (CardInstance c : List.copyOf(d.e.state().player(1).deck())) d.e.state().moveCard(c, ZoneType.GRAVEYARD, 1, -1);
            for (int i = 0; i < 4; i++) d.deck("Beaver Warrior", 1);
            CardInstance beaver = d.hand("Beaver Warrior", 1);
            d.untilOffered(0, writ);
            d.activate(0, writ);
            d.settle();
            d.advanceTo(4, Phase.MAIN1);
            if (used) d.ok(1, new Action.NormalSummon(beaver.uid, List.of()));
            d.settle();
            assertEquals(used ? 7000 : 8000, d.lp(0));
            d.advanceTo(6, Phase.MAIN1);
            assertEquals(used ? 7000 : 8000, d.lp(0));
            assertEquals(used ? 8000 : 7000, d.lp(1));
        }
    }
}
