package com.ygocraft.core;

import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Cartes de LTGY jouées depuis le client : ce que les bots n'activent presque jamais. */
class LtgyPlayWireTest {

    /** Bouton d'Invocation actif : le repère seul, sans celui qui le grise. */
    private static boolean usable(Bp01WireKit k, CardInstance c) {
        return k.procedure(0, c) && k.w.view[0].markersOf(c.uid).stream().noneMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE_BLOCKED));
    }

    private static void procedureSummon(Bp01WireKit k, CardInstance c, CardInstance... materials) {
        assertTrue(usable(k, c), "marqueur d'Invocation sur " + k.now(c));
        k.send(0, new Action.ProcedureSummon(c.uid, java.util.Arrays.stream(materials).map(m -> m.uid).toList(), Action.ANY_ZONE));
    }

    private static String state(Bp01WireKit k) {
        return k.w.prompt[k.w.acting()].toString();
    }

    @Test
    void handProceduresShowOnlyWhenTheirConditionHolds() {
        for (String[] t : new String[][]{{"Panther Shark", "Eagle Shark"}, {"Eagle Shark", "Panther Shark"}, {"Caligo Claw Crow", "Sangan"},
                {"Battlin' Boxer Sparrer", "Battlin' Boxer Headgeared"}, {"Radius, the Half-Moon Dragon", "+Gem-Knight Pearl"},
                {"Mimimic", "+Gem-Knight Pearl"}, {"Bite Bug", "+Gem-Knight Pearl"}}) {
            Bp01WireKit k = Bp01WireKit.turn(3);
            CardInstance c = k.hand(t[0], 0);
            k.sync();
            assertFalse(usable(k, c), () -> t[0] + " sans sa condition " + k.w.view[0].markersOf(c.uid) + k.w.engine.state().player(0).monsters() + k.w.engine.state().player(1).monsters() + k.zone(c));
            if (t[1].startsWith("+")) k.xyz(t[1].substring(1), 1, "Mystical Elf");
            else k.mon(t[1], 0);
            if (t[0].equals("Mimimic")) k.mon("Man-Eater Bug", 0);
            if (t[0].equals("Mimimic")) k.mon("Gagaga Girl", 0);
            k.sync();
            assertTrue(usable(k, c), t[0] + " avec sa condition");
        }
    }

    @Test
    void coyoteNeedsAFormationAndNoMonster() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance c = k.hand("Brotherhood of the Fire Fist - Coyote", 0);
        k.sync();
        assertFalse(usable(k, c));
        k.face("Fire Formation - Kaiyo", 0);
        k.sync();
        procedureSummon(k, c);
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(c));
    }

    @Test
    void sharkrakenAsksWhichWaterMonsterToTribute() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance c = k.hand("Sharkraken", 0), water = k.mon("7 Colored Fish", 0);
        k.mon("Summoned Skull", 0);
        k.sync();
        assertTrue(usable(k, c), state(k));
    }

    @Test
    void nightmareTributesAnXyzThenOffersTheSecondNightmare() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance c = k.hand("Gimmick Puppet Nightmare", 0), other = k.grave("Gimmick Puppet Nightmare", 0);
        CardInstance x = k.xyz("Gem-Knight Pearl", 0, "Mystical Elf");
        k.sync();
        procedureSummon(k, c, x);
        k.pass();
        k.option(0, 0);                 // position
        k.trigger(0, c);
        k.pick(0, other);
        k.pass();
        if (k.w.prompt[0].kind() == PromptKind.SELECT) k.option(0, 0);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(c), state(k));
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(other), state(k));
    }

    @Test
    void chakraRitualAsksMaterials() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance parsec = k.hand("Parsec, the Interstellar Dragon", 0);
        CardInstance geargia = k.set("Geargiagear", 0);
        CardInstance ritual = k.hand("Resurrection of Chakra", 0), chakra = k.hand("Chakra", 0);
        CardInstance t = k.hand("Summoned Skull", 0), u = k.hand("Mystical Elf", 0);
        k.deck("Geargiano", 0);
        k.deck("Geargiano", 0);
        k.sync();
        assertTrue(k.offered(0, ritual), "rituel");
        k.act(0, ritual);
        k.pass();
        k.pick(0, chakra);
        k.pick(0, t, u);
        k.pass();
        for (int i = 0; i < 4 && k.w.prompt[0].kind() == PromptKind.SELECT; i++) k.option(0, 0);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(chakra), state(k));
        assertEquals(ZoneType.GRAVEYARD, k.zone(t));
        assertEquals(ZoneType.GRAVEYARD, k.zone(u));
        assertTrue(k.w.view[0].markersOf(parsec.uid).stream().noneMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE)));
    }

    @Test
    void geargiagearSummonsTwoAtLevelFour() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance g = k.set("Geargiagear", 0);
        CardInstance a = k.deck("Geargiano", 0), b = k.deck("Geargiano", 0);
        k.sync();
        k.act(0, g);
        k.pass();
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(a), state(k));
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(b));
        assertEquals(4, k.w.seen(0, a.uid).level());
    }

    @Test
    void bigWhaleSummonsThreeWaterMonstersWithEffectsNegated() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance whale = k.hand("Big Whale", 0), trib = k.mon("Mystical Elf", 0), trib2 = k.mon("Mystical Elf", 0);
        CardInstance a = k.deck("King of the Swamp", 0), b = k.deck("Starfish", 0), c = k.deck("Mermail Abyssocea", 0);
        k.sync();
        k.normal(whale, trib, trib2);
        k.trigger(0, whale);
        k.pick(0, a, b, c);
        for (int i = 0; i < 5 && k.w.prompt[0].kind() == PromptKind.SELECT; i++) k.option(0, 0);
        k.pass();
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(whale));
        for (CardInstance x : List.of(a, b, c)) assertEquals(ZoneType.MONSTER_ZONE, k.zone(x), state(k));
    }

    @Test
    void kerykeionSalvagesThenOffersTheExtraNormalSummon() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance ker = k.mon("Evilswarm Kerykeion", 0);
        CardInstance cost = k.grave("Evilswarm Heliotrope", 0), back = k.grave("Evilswarm Golem", 0);
        k.sync();
        k.act(0, ker, back);
        k.pick(0, cost);
        k.pass();
        k.done();
        assertEquals(ZoneType.BANISHED, k.zone(cost), state(k));
        assertEquals(ZoneType.HAND, k.zone(back), state(k));
        assertTrue(k.offered(0, ker), "le 2e effet : Invoquer Normalement un « lswarm »");
    }

    @Test
    void blizzardFalconBurnsOnlyWhilePumped() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance falcon = k.mon("Blizzard Falcon", 0), axe = k.hand("Axe of Despair", 0);
        k.sync();
        assertFalse(k.offered(0, falcon));
        k.act(0, axe, falcon);
        k.pass();
        k.done();
        assertTrue(k.offered(0, falcon), state(k));
        k.act(0, falcon);
        k.pass();
        k.done();
        assertEquals(6500, k.lp(1));
        assertFalse(k.offered(0, falcon));
    }

    @Test
    void alexandraReturnsEveryMonsterAndBurnsBothPlayers() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance queen = k.xyz("Photon Alexandra Queen", 0, "Mystical Elf");
        CardInstance mine = k.mon("Sangan", 0), a = k.mon("Summoned Skull", 1), b = k.mon("Man-Eater Bug", 1);
        k.sync();
        k.act(0, queen);
        k.pass();
        k.done();
        assertEquals(ZoneType.HAND, k.zone(a), state(k));
        assertEquals(ZoneType.HAND, k.zone(mine));
        assertEquals(ZoneType.EXTRA_DECK, k.zone(queen));
        assertEquals(8000 - 600, k.lp(1));              // ses 2 monstres
        assertEquals(8000 - 300, k.lp(0));              // Sangan ; la Reine retourne à l'Extra Deck
    }

    @Test
    void ultimatrainerDrawsRevealsAndBurns() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance t = k.xyz("CXyz Coach Lord Ultimatrainer", 0, "Coach King Giantrainer");
        CardInstance top = k.top("Summoned Skull", 0);
        k.sync();
        k.act(0, t);
        k.pass();
        k.done();
        assertEquals(ZoneType.HAND, k.zone(top), state(k));
        assertEquals(7200, k.lp(1));
    }

    @Test
    void harpieChannelerDiscardsAndSummonsFromDeck() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance ch = k.mon("Harpie Channeler", 0), cost = k.hand("Harpie Lady", 0), dk = k.deck("Harpie Queen", 0);
        k.sync();
        assertTrue(k.offered(0, ch), state(k));
        k.act(0, ch);
        k.pick(0, cost);
        k.pass();
        k.pick(0, dk);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(dk), state(k));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, k.now(dk).position());
    }

    @Test
    void tridonBringsPoseidraAndWeakensTheOpponent() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance tridon = k.mon("Legendary Atlantean Tridon", 0);
        CardInstance foe = k.mon("Summoned Skull", 1), pos = k.hand("Poseidra, the Atlantean Dragon", 0);
        k.sync();
        assertFalse(k.offered(0, tridon), "il faut un autre Serpent de Mer");
        CardInstance serpent = k.mon("Mermail Abyssleed", 0);
        k.sync();
        k.act(0, tridon);
        for (int i = 0; i < 4; i++) {
            k.pass();
            if (k.w.prompt[0].kind() != PromptKind.SELECT) break;
            if (k.w.prompt[0].activatable().getFirst().effectKey().startsWith("opt:")) k.option(0, 0);
            else k.pick(0, k.zone(serpent) == ZoneType.MONSTER_ZONE ? serpent : pos);
        }
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(pos), state(k));
        assertEquals(ZoneType.GRAVEYARD, k.zone(serpent));
        assertEquals(2200, k.w.seen(0, foe.uid).atk());
    }

    @Test
    void wheelOfMiraclesAndGigasAreHiddenWithoutTheirCondition() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance miracle = k.set("Spellbook of Miracles", 0);
        CardInstance gigas = k.grave("Gogogo Gigas", 0);
        k.sync();
        assertFalse(k.offered(0, miracle), "rien à cibler");
        assertFalse(k.offered(0, gigas), "Gigas ne se réveille que sur une Invocation Spéciale « Gogogo »");
        CardInstance xyz = k.xyz("Norito the Moral Leader", 0);
        k.w.engine.state().moveCard(xyz, ZoneType.GRAVEYARD, 0, -1);
        k.sync();
        assertFalse(k.offered(0, miracle), "il faut aussi au moins 1 Magie « Spellbook » bannie");
        CardInstance book = k.w.setup.grave("Spellbook of Secrets", 0);
        k.w.engine.state().moveCard(book, ZoneType.BANISHED, 0, -1);
        k.sync();
        k.act(0, miracle, xyz, book);
        k.pass();
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(xyz), state(k));
    }

    @Test
    void noritoNegatesTheOpponentsSpell() {
        Bp01WireKit k = Bp01WireKit.turn(1);
        CardInstance norito = k.xyz("Norito the Moral Leader", 1, "Mystical Elf");
        CardInstance hole = k.hand("Dark Hole", 0);
        k.sync();
        k.act(0, hole);
        assertTrue(k.offered(1, norito), state(k));
        k.act(1, norito);
        k.pass();
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(norito), state(k));
    }
}
