package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Lot E d'ABYR joué par le protocole (bots qui ne voient que ce que reçoit le client). */
class AbyrWireFuzzETest {
    @Test
    void lotE() { Bp01WireFuzzTest.play(150, 3_700_000, "abyr/lot-E", "Heraldic Beast Aberconway", "Heraldic Beast Eale", "Heraldic Beast Leo", "Heraldic Beast Basilisk", "Heraldry Reborn", "Advanced Heraldry Art", "Number 9: Dyson Sphere", "Number 8: Heraldic King Genom-Heritage", "Number 50: Blackship of Corn", "Number 61: Volcasaurus", "Number 19: Freezadon", "ZW - Leo Arms", "Number 39: Utopia", "Beaver Warrior"); }
}
