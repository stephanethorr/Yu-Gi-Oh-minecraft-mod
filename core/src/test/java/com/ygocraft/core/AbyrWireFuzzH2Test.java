package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Lot H d'ABYR (2e moitié des parties, pour équilibrer la CI) joué par le protocole (bots qui ne voient que ce que reçoit le client). */
class AbyrWireFuzzH2Test {
    @Test
    void lotH() { Bp01WireFuzzTest.play(75, 6_700_075, "abyr/lot-H", "Snowman Eater", "Flamvell Firedog", "D.D. Esper Star Sparrow", "Phoenix Beast Gairuda", "Beast-Warrior Puma", "Blackwing - Bora the Spear", "Blackwing - Gale the Whirlwind", "Number 39: Utopia", "Gagaga Magician", "Polymerization", "Ninja Grandmaster Hanzo", "Great Maju Garzett", "Beaver Warrior", "Mystical Refpanel", "Terraforming"); }
}
