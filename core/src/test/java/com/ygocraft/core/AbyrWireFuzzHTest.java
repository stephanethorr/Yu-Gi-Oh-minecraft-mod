package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Lot H d'ABYR joué par le protocole (bots qui ne voient que ce que reçoit le client). */
class AbyrWireFuzzHTest {
    @Test
    void lotH() { Bp01WireFuzzTest.play(150, 6_700_000, "abyr/lot-H", "Snowman Eater", "Flamvell Firedog", "D.D. Esper Star Sparrow", "Phoenix Beast Gairuda", "Beast-Warrior Puma", "Blackwing - Bora the Spear", "Blackwing - Gale the Whirlwind", "Number 39: Utopia", "Gagaga Magician", "Polymerization", "Ninja Grandmaster Hanzo", "Great Maju Garzett", "Beaver Warrior", "Mystical Refpanel", "Terraforming"); }
}
