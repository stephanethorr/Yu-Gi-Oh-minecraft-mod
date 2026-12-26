package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Lot G d'ABYR (2e moitié des parties, pour équilibrer la CI) joué par le protocole (bots qui ne voient que ce que reçoit le client). */
class AbyrWireFuzzG2Test {
    @Test
    void lotG() { Bp01WireFuzzTest.play(75, 5_700_075, "abyr/lot-G", "Noble Knight Gawayn", "Noble Knight Artorigus", "Noble Arms - Gallatin", "Gishki Vision", "Gishki Aquamirror", "Gem-Knight Fusion", "Gem-Knight Garnet", "Gem-Knight Sapphire", "Polymerization", "Snowman Eater", "Slushy", "Faith Bird", "Skull Red Bird", "Beaver Warrior", "Cyber Dragon"); }
}
