package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Audit 2 : ce que l'écran reçoit pour les procédures d'Invocation depuis la main. */
class Audit2Test {
    private static int pick(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals(DuelView.Marker.PROCEDURE))
                .mapToInt(DuelView.Marker::value).findFirst().orElse(-1);
    }

    @Test
    void everyProcedureCardOfTheListIsOfferedByTheScreen() {
        String[][] cards = {{"Turret Warrior", "1"}, {"Trap Eater", "0"}, {"Red-Eyes Darkness Metal Dragon", "0"},
                {"Blackwing - Gale the Whirlwind", "0"}, {"Blackwing - Bora the Spear", "0"}, {"Goka, the Pyre of Malice", "0"},
                {"Neos Wiseman", "0"}};
        for (String[] card : cards) {
            RealDuel d = new RealDuel();
            d.monster("Beaver Warrior", 0);
            CardInstance c = d.hand(card[0], 0);
            assertEquals(Integer.parseInt(card[1]), pick(d, c), card[0]);
        }
    }
}
