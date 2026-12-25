package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Audit 7 : bugs trouvés en jouant (un test par bug, comme à l'écran). */
class Audit7Test {

    @Test
    void masterHyperionCanBeTributeSummonedAndAlsoSpecialSummonedByBanishing() {
        RealDuel d = turn(3);
        var hyperion = d.hand("Master Hyperion", 0);
        normal(d, 0, hyperion, d.monster("Beaver Warrior", 0), d.monster("Beaver Warrior", 0));
        d.settle();
        assertNotNull(d.onField(0, "Master Hyperion"));

        RealDuel d2 = turn(3);
        var other = d2.hand("Master Hyperion", 0);
        var agent = d2.grave("The Agent of Mystery - Earth", 0);
        procedure(d2, 0, other);
        d2.settle();
        assertNotNull(d2.onField(0, "Master Hyperion"));
        assertEquals(ZoneType.BANISHED, zone(d2, agent));
    }

    /** L'écran fait choisir le monstre ({@code ClientCardData.picksTributes}) : le serveur refuse une liste vide. */
    @Test
    void dragunityArmsAcceptTheButtonsOfTheScreen() {
        for (String name : List.of("Dragunity Arma Leyvaten", "Dragunity Arma Mystletainn")) {
            boolean grave = name.endsWith("Leyvaten");
            RealDuel d = turn(3);
            var arma = grave ? d.grave(name, 0) : d.hand(name, 0);
            var dux = d.monster("Dragunity Dux", 0);
            if (grave) StblCTest.equipped(d, "Dragunity Phalanx", dux);   // « équipé d'une carte Dragunity »
            procedure(d, 0, arma, dux);
            d.settle();
            assertNotNull(d.onField(0, name), name);
        }
    }

    /** Détruite en chaîne, Power-Up Adapter n'équipe plus (elle laissait un équipement fantôme qui plantait le duel). */
    @Test
    void powerUpAdapterDestroyedInChainEquipsNothing() {
        RealDuel d = turn(3);
        var lantron = d.monster("Morphtronic Lantron", 0);
        var beaver = d.monster("Beaver Warrior", 0);
        var adapter = d.setCard("Power-Up Adapter", 0);
        var typhoon = d.setCard("Mystical Space Typhoon", 1);
        d.activate(0, adapter, lantron);
        d.windowFor(1);
        d.activate(1, typhoon, adapter);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, adapter));
        assertNull(now(d, adapter).equippedToUid());
        assertEquals(d.atk(beaver), RealDuel.card("Beaver Warrior").monster().atk());
    }
}
