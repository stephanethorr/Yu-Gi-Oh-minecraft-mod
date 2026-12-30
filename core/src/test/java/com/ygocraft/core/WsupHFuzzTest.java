package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots sur les cartes du lot H de WSUP (et CROS, DPBC, J1505), avec leurs archétypes, Jetons et matériels. */
class WsupHFuzzTest {

    private static final List<String> MAIN = List.of("Madolche Chouxvalier", "Madolche Puddingcess", "Madolche Messengelato",
            "Deskbot 004", "Deskbot 001", "Deskbot 003", "Harpie Harpist", "Harpie Lady 1", "Harpie Channeler",
            "Sea Dragoons of Draconia", "Ghost Ogre & Snow Rabbit", "Monster Rebone", "Pendulum Rising", "Primitive Butterfly",
            "Half Unbreak", "Mecha Phantom Beast Blue Impala", "Mecha Phantom Beast Coltwing", "Mecha Phantom Beast Hamstrat",
            "Elemental HERO Blazeman", "Elemental HERO Clayman", "Polymerization", "Ghostrick Lantern", "Ghostrick Break", "BOXer",
            "Jolt Counter", "Battlin' Boxer Glassjaw", "Planckton", "The Winged Dragon of Ra - Sphere Mode", "The Winged Dragon of Ra",
            "Legion the Fiend Jester", "Dark Magician", "Breaker the Magical Warrior", "Quickdraw Synchron", "Turret Warrior",
            "Summoned Skull", "Mystical Elf", "Dark Hole", "Mystical Space Typhoon", "Monster Reborn");

    private static final List<String> EXTRA = List.of("Ultimaya Tzolkin", "Mecha Phantom Beast Jaculuslan", "Clear Wing Synchro Dragon",
            "Stardust Dragon", "Madolche Puddingcess Chocolat-a-la-Mode", "Madolche Queen Tiaramisu", "Ghostrick Angel of Mischief",
            "Ghostrick Alucard", "Gem-Knight Pearl", "Gaia Knight, the Force of Earth");

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> main = new ArrayList<>();
        for (String n : MAIN) { main.add(RealDuel.card(n).id()); main.add(RealDuel.card(n).id()); }
        while (main.size() > 40) main.remove(rng.nextInt(main.size()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) extra.add(RealDuel.card(n).id());
        return new DuelDeck(main, extra);
    }

    @Test
    void botsPlayTheLotWithoutErrors() {
        FocusFuzzTest.run(250, 101_000L, WsupHFuzzTest::deck);
    }
}
