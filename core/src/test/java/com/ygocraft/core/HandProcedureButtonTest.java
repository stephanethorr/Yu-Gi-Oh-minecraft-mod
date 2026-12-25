package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Bug : l'écran devinait le bouton « Invocation Spéciale » d'après le texte et le ratait (« from your hand » sans
 * parenthèses, Sacrifice d'une carte nommée, procédure depuis le Cimetière). Le serveur le signale désormais.
 */
class HandProcedureButtonTest {
    private static boolean marked(RealDuel d, int viewer, CardInstance c) {
        return d.e.viewFor(viewer).markersOf(c.uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.HAND_PROCEDURE));
    }

    @Test
    void serverFlagsEveryHandProcedure() {
        for (String name : new String[]{"Boost Warrior", "Naturia Hydrangea", "Mirror Ladybug", "Reed Butterfly", "Neo Flamvell Origin",
                "Creation Resonator", "Power Giant", "Blackwing - Aurora the Northern Lights", "Big One Warrior", "D.D. Sprite",
                "Guldfaxe of the Nordic Beasts", "Legendary Six Samurai - Kizan", "Blackwing - Brisote the Tailwind", "Cranium Fish",
                "Helios Duo Megistus", "Woodland Archer", "D.D. Unicorn Knight"}) {
            RealDuel d = new RealDuel();
            CardInstance c = d.hand(name, 0);
            assertTrue(marked(d, 0, c), name);
            assertFalse(marked(d, 1, c), "main cachée : " + name);
        }
    }

    @Test
    void graphaInTheGraveyardAndOrdinaryMonsters() {
        RealDuel d = new RealDuel();
        assertTrue(marked(d, 0, d.grave("Grapha, Dragon Lord of Dark World", 0)));
        assertFalse(marked(d, 0, d.grave("Boost Warrior", 0)));
        assertFalse(marked(d, 0, d.hand("Summoned Skull", 0)));
    }
}
