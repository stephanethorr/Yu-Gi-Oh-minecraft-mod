package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Lot F d'ABYR joué par le protocole (bots qui ne voient que ce que reçoit le client). */
class AbyrWireFuzzFTest {
    @Test
    void lotF() { Bp01WireFuzzTest.play(150, 4_700_000, "abyr/lot-F", "Gagaga Magician", "Gagaga Girl", "Gagaga Clerk", "Gogogo Golem", "Photon Thrasher", "Photon Crusher", "Galaxy-Eyes Photon Dragon", "Gagaga Cowboy", "Heroic Champion - Excalibur", "Heroic Challenger - Spartan", "Gagagabolt", "Diamond Dire Wolf", "Number 39: Utopia", "Beaver Warrior", "Heavy Storm"); }
}
