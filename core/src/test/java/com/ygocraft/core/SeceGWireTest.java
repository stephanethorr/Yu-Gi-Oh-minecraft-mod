package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** SECE lot G vu du client : boutons proposés (main, Terrain, Échelle, Cimetière), cibles qui brillent, questions traduites, rien de caché. */
class SeceGWireTest {
    private static CardInstance grave(Bp01WireKit k, String n, int p) { return k.w.setup.grave(n, p); }

    @Test
    void equipSamuraiFromHandAndFieldWithOnlyMySamuraiLit() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance inHand = k.hand("Superheavy Samurai Soulbeads", 0), onField = k.mon("Superheavy Samurai Soulpiercer", 0);
        CardInstance wearer = k.mon("Superheavy Samurai Swordsman", 0);
        k.mon("Superheavy Samurai Swordsman", 1);
        k.sync();
        assertEquals(java.util.Set.of(onField.uid, wearer.uid), java.util.Set.copyOf(k.highlighted(0, inHand)));
        assertEquals(List.of(wearer.uid), k.highlighted(0, onField), "jamais elle-même ni l'adversaire");
        assertFalse(k.offered(1, inHand));
        assertTrue(k.w.seen(1, inHand.uid).hidden());
        k.act(0, inHand, "equip_hand", wearer);
        k.pass();
        k.act(0, onField, "equip_field", wearer);
        k.pass();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, k.zone(inHand));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, k.zone(onField));
    }

    @Test
    void graveEffectsAreOfferedWithTheirGraveButtonAtTheRightTime() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance ready = grave(k, "Raidraptor - Readiness", 0), flute = grave(k, "Superheavy Samurai Flutist", 0);
        k.sync();
        assertFalse(k.offered(0, ready), "aucun Raidraptor au Cimetière");
        assertFalse(k.offered(0, flute), "rien à annuler");
        grave(k, "Raidraptor - Vanishing Lanius", 0);
        k.sync();
        assertTrue(k.offered(0, ready, "grave_ready"));
        assertFalse(k.offered(1, ready));
        k.act(0, ready);
        k.pass();
        assertEquals(ZoneType.BANISHED, k.zone(ready));
    }

    @Test
    void flutistIsOfferedFromTheGraveInAnswerToATargetingCard() {
        Bp01WireKit k = Bp01WireKit.turn(4);
        CardInstance flute = grave(k, "Superheavy Samurai Flutist", 0), benkei = k.mon("Superheavy Samurai Big Benkei", 0);
        CardInstance book = k.hand("Book of Moon", 1);
        k.sync();
        k.act(1, book, benkei);
        for (int i = 0; i < 4 && k.w.acting() != 0; i++) k.send(k.w.acting(), new Action.Pass());
        assertTrue(k.offered(0, flute, "grave_flute"));
        k.act(0, flute);
        k.pass();
        assertEquals(BattlePosition.FACE_UP_ATTACK, k.now(benkei).position());
    }

    @Test
    void procedureButtonsFollowTheServer() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance trumpet = k.hand("Superheavy Samurai Trumpeter", 0), golem = k.hand("Gogogo Golem - Golden Form", 0);
        CardInstance spell = grave(k, "Dark Hole", 0);
        k.sync();
        assertFalse(k.procedure(0, trumpet) && k.w.view[0].markersOf(trumpet.uid).stream()
                .noneMatch(m -> m.key().equals(com.ygocraft.engine.state.DuelView.Marker.PROCEDURE_BLOCKED)), "une Magie au Cimetière : grisé");
        k.w.engine.state().moveCard(spell, ZoneType.BANISHED, 0, -1);
        k.mon("Gogogo Golem", 0);
        k.sync();
        assertTrue(k.procedure(0, trumpet));
        assertTrue(k.procedure(0, golem));
        assertFalse(k.procedure(1, golem));
    }

    @Test
    void scaleAndFieldEffectsOfThePerformapalsHaveTheirOwnButtons() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance naga = NechDTest.scale(k.w.setup, 0, "Performapal Partnaga"), witch = k.mon("Performapal Trump Witch", 0);
        k.mon("Gemini Elf", 1);
        k.w.setup.deck("Polymerization", 0);
        k.sync();
        assertTrue(k.offered(0, naga, "pend_partnaga"));
        assertEquals(List.of(witch.uid), k.highlighted(0, naga));
        assertTrue(k.offered(0, witch, "trump_search"));
        assertFalse(k.offered(0, witch, "pend_trump"), "effet Pendule : seulement en Zone Pendule");
        k.act(0, naga, witch);
        k.pass();
        assertEquals(700, k.atk(witch), "l'Échelle et la Sorcière : 100 + 600");
    }

    @Test
    void witchPositionQuestionAndFaceDownMonsterStaysSecret() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance witch = k.hand("Dododo Witch", 0), sword = k.hand("Dododo Swordsman", 0);
        k.sync();
        k.send(0, new Action.NormalSummon(witch.uid, List.of()));
        for (int i = 0; i < 6 && !k.offered(0, witch); i++) k.send(k.w.acting(), new Action.Pass());
        k.act(0, witch);
        k.pick(0, sword);
        k.option(0, 1);
        k.pass();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, k.now(sword).position());
        assertFalse(k.w.seen(0, sword.uid).hidden());
        assertTrue(k.w.seen(1, sword.uid).hidden());
    }

    @Test
    void susanowoLightsOnlyOpponentSpellTrapsInTheGraveyard() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance boss = k.w.setup.summonedMonster("Superheavy Samurai Warlord Susanowo", 0);
        CardInstance force = grave(k, "Mirror Force", 1);
        grave(k, "Gemini Elf", 1);
        k.sync();
        assertEquals(List.of(force.uid), k.highlighted(0, boss));
        k.act(0, boss, force);
        k.pass();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, k.zone(force));
        assertFalse(k.w.seen(0, force.uid).hidden());
    }
}
