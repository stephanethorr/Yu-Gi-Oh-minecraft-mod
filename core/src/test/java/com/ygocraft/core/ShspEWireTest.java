package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Ce que l'écran reçoit pour les cartes du lot E de SHSP : boutons, cibles surlignées, procédures, questions. */
class ShspEWireTest {
    private static boolean blocked(Bp01WireKit k, CardInstance c) {
        return k.w.view[0].markersOf(c.uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE_BLOCKED));
    }

    @Test
    void handProceduresAreMarkedAndGreyedWhenImpossible() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance water = k.hand("Mythic Water Dragon", 0), white = k.hand("White Dragon Wyverburster", 0),
                black = k.hand("Black Dragon Collapserpent", 0);
        k.sync();
        for (CardInstance c : List.of(water, white, black)) {
            assertTrue(k.procedure(0, c), () -> "bouton d'Invocation " + k.now(c));
            assertTrue(blocked(k, c), () -> "grisé " + k.now(c));
        }
        k.mon("Mythic Tree Dragon", 0);
        k.grave("Dark Magician", 0);
        k.sync();
        assertFalse(blocked(k, water));
        assertFalse(blocked(k, white));
        assertTrue(blocked(k, black), "pas de LUMIÈRE");
        assertTrue(k.w.view[1].markersOf(white.uid).isEmpty(), "rien pour l'adversaire");
    }

    @Test
    void kalgriffinButtonsFromHandAndField() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance inHand = k.hand("Mecha Phantom Beast Kalgriffin", 0), onField = k.mon("Mecha Phantom Beast Kalgriffin", 0);
        CardInstance food = k.hand("Mecha Phantom Beast Hamstrat", 0);
        k.sync();
        assertFalse(k.offered(0, inHand), "un seul monstre à Sacrifier");
        assertTrue(k.offered(0, onField, "drone"));
        CardInstance other = k.mon("Mecha Phantom Beast Hamstrat", 0);
        k.sync();
        assertTrue(k.offered(0, inHand, "takeoff"));
        k.act(0, inHand, "takeoff");
        k.pick(0, onField, other);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(inHand));
    }

    @Test
    void dragluonThreeButtonsAndOnlyDragonsHighlighted() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance luon = k.xyz("Number 46: Dragluon", 0, "Dark Magician");
        CardInstance dragon = k.mon("Mythic Tree Dragon", 1);
        k.mon("Dark Magician", 1);
        k.hand("Blue-Eyes White Dragon", 0);
        k.sync();
        for (String key : List.of("call", "seize", "roar")) assertTrue(k.offered(0, luon, key), key);
        var seize = k.w.prompt[0].activatable().stream().filter(a -> a.uid() == luon.uid && a.effectKey().equals("seize")).findFirst().orElseThrow();
        assertEquals(List.of(dragon.uid), seize.targetCandidates());
        k.act(0, luon, "seize", dragon);
        k.done();
        assertEquals(0, k.now(dragon).controller());
    }

    @Test
    void targetsOfTheMainPhaseEffects() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance tree = k.mon("Mythic Tree Dragon", 0), water = k.mon("Mythic Water Dragon", 0);
        CardInstance shark = k.xyz("Number 47: Nightmare Shark", 0, "Dark Magician");
        CardInstance king = k.xyz("Number C65: King Overfiend", 0, "Dark Magician");
        CardInstance foe = k.mon("Summoned Skull", 1), dead = k.grave("Sangan", 1);
        CardInstance hawk = k.mon("Mecha Phantom Beast Sabre Hawk", 0);
        CardInstance rise = k.mon("Risebell the Star Psycher", 1);
        k.sync();
        assertTrue(k.highlighted(0, tree).equals(List.of(water.uid)));
        assertTrue(k.highlighted(0, king).containsAll(List.of(foe.uid, rise.uid)));
        assertFalse(k.highlighted(0, king).contains(water.uid));
        assertEquals(java.util.Set.of(water.uid, shark.uid), java.util.Set.copyOf(k.highlighted(0, shark)), "les monstres EAU");
        assertFalse(k.offered(0, hawk), "pas de Jeton, pas de bouton");
        assertFalse(k.offered(0, dead));
    }

    @Test
    void triggersAndQuestionsReachTheRightPlayer() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance storm = k.xyz("Number C96: Dark Storm", 0, "Number 96: Dark Mist");
        CardInstance foe = k.mon("Blue-Eyes White Dragon", 1);
        k.sync();
        k.battle(3);
        k.attack(storm, foe);
        k.trigger(0, storm);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(foe));
    }

    @Test
    void aratamaTriggerAsksOnlyItsController() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance a = k.hand("Aratama", 0), spirit = k.deck("Yata-Garasu", 0);
        k.sync();
        k.normal(a);
        k.trigger(0, a);
        k.pick(0, spirit);
        k.done();
        assertEquals(ZoneType.HAND, k.zone(spirit));
    }

    @Test
    void overlayBoostAndKagemushaTokenOnScreen() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance trap = k.set("Numbers Overlay Boost", 0), num = k.xyz("Number 65: Djinn Buster", 0);
        CardInstance rac = k.xyz("Number 64: Ronin Raccoon Sandayu", 0, "Dark Magician");
        CardInstance a = k.hand("Dark Magician", 0), b = k.hand("Sangan", 0);
        k.sync();
        assertEquals(List.of(num.uid), k.highlighted(0, trap), "le Raccoon a un Matériel");
        k.act(0, trap, num);
        k.pick(0, a, b);
        k.done();
        assertEquals(2, k.now(num).overlayUnits().size());
        k.act(0, rac);
        k.done();
        CardInstance token = k.w.engine.state().player(0).monsters().stream().filter(CardInstance::isToken).findFirst().orElseThrow();
        assertEquals(1300, k.atk(token), "la plus haute ATK du Terrain");
    }
}
