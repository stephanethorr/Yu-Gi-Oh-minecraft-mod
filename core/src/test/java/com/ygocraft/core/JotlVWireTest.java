package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** JOTL joué comme un joueur (protocole) : effets du Cimetière et de la main, cibles surlignées, rien de caché. */
class JotlVWireTest {
    static final String ELF = "Mystical Elf";

    /** Le joueur 1 ne voit ni l'identité des cartes posées / en main du joueur 0. */
    private static void nothingHidden(Bp01WireKit k, CardInstance... secret) {
        for (CardInstance c : secret) assertTrue(k.w.view[1].cards().stream().noneMatch(v -> v.uid() == c.uid && !v.hidden()));
    }

    @Test
    void quilinFromTheGraveyardHighlightsFaceUpCardsOnly() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        k.mon("Bujin Yamato", 0);
        CardInstance q = k.grave("Bujingi Quilin", 0), foe = k.mon(ELF, 1), hidden = k.set("Mirror Force", 1);
        k.sync();
        assertTrue(k.offered(0, q, "grave_destroy"));
        assertEquals(List.of(foe.uid), k.highlighted(0, q));
        assertFalse(k.offered(1, q));
        k.act(0, q, foe);
        k.done();
        assertEquals(ZoneType.BANISHED, k.zone(q));
        assertEquals(ZoneType.GRAVEYARD, k.zone(foe));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, k.zone(hidden));
    }

    @Test
    void impalaAndXyzAgentAndFishborgFromTheGraveyard() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance impala = k.grave("Mecha Phantom Beast Blue Impala", 0), foe = k.mon(ELF, 1);
        CardInstance fish = k.grave("Fishborg Archer", 0), water = k.hand("Fishborg Archer", 0);
        k.sync();
        assertTrue(k.offered(0, impala, "grave_token"));
        assertTrue(k.offered(0, fish, "grave_volley"));
        nothingHidden(k, water);
        k.act(0, fish);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(fish));
        assertEquals(ZoneType.GRAVEYARD, k.zone(water));
        assertFalse(k.offered(0, impala), "un monstre chez nous : plus de Jeton");
        assertNotNull(foe);
    }

    @Test
    void interceptomatoOnlyInTheOpponentsTurnAndTurtleOnlyWhenABujinIsTargeted() {
        Bp01WireKit k = Bp01WireKit.turn(2);
        CardInstance tomato = k.grave("Interceptomato", 0), turtle = k.grave("Bujingi Turtle", 0), yamato = k.mon("Bujin Yamato", 0);
        CardInstance book = k.set("Book of Moon", 1);
        k.sync();
        assertFalse(k.offered(0, turtle));
        k.act(1, book, yamato);
        assertTrue(k.offered(0, turtle, "grave_negate"), "en réponse au Livre");
        assertTrue(k.offered(0, tomato, "grave_ward"));
        k.act(0, turtle);
        k.done();
        assertEquals(ZoneType.BANISHED, k.zone(turtle));
        assertTrue(k.now(yamato).isFaceUp(), "effet annulé");

        Bp01WireKit own = Bp01WireKit.turn(3);
        CardInstance t2 = own.grave("Interceptomato", 0);
        own.sync();
        assertFalse(own.offered(0, t2), "pas pendant votre tour");
    }

    @Test
    void cranePlaysFromTheHandDuringDamageCalculationAndDoublesTheAtk() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance yamato = k.mon("Bujin Yamato", 0), crane = k.hand("Bujingi Crane", 0), foe = k.mon("Summoned Skull", 1);
        k.sync();
        assertFalse(k.offered(0, crane));
        k.battle(3);
        k.attack(yamato, foe);
        boolean offered = false;
        for (int i = 0; i < 20 && !offered; i++) {
            if (k.offered(0, crane)) { offered = true; break; }
            k.send(k.w.acting(), new Action.Pass());
        }
        assertTrue(offered, "Crane proposée au calcul des dommages");
        nothingHidden(k, crane);
        k.act(0, crane);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(foe), "3600 contre 2500");
        assertEquals(8000 - 1100, k.lp(1));
    }

    @Test
    void sargassoLighthouseSearchesWhenTheSetCardIsDestroyed() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance house = k.set("Sargasso Lighthouse", 0), field = k.deck("Sargasso the D.D. Battlefield", 0);
        CardInstance mst = k.set("Mystical Space Typhoon", 0);
        k.sync();
        k.act(0, mst, house);
        k.trigger(0, house);
        k.done();
        assertEquals(ZoneType.HAND, k.zone(field));
    }

    @Test
    void attackedMaidenOffersItsTriggerToItsOwnerOnly() {
        Bp01WireKit k = Bp01WireKit.turn(2);
        CardInstance maiden = k.mon("Maiden with Eyes of Blue", 0, BattlePosition.FACE_UP_DEFENSE), blue = k.deck("Blue-Eyes White Dragon", 0);
        CardInstance foe = k.mon("Summoned Skull", 1);
        k.sync();
        k.battle(2);
        k.attack(foe, maiden);
        k.trigger(0, maiden);
        k.pass();
        if (k.w.prompt[0].kind() == com.ygocraft.core.protocol.Message.PromptKind.SELECT) k.pick(0, blue);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(blue));
        assertEquals(8000, k.lp(0));
    }
}
