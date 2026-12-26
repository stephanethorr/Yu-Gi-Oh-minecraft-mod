package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Fuzz de bots sur les cartes du lot C (ABYR, DT07b, CBLZ, ZTIN). */
class Dt07bCFuzzTest {
    private static final String[] CONSTELLAR = {"Constellar Siat", "Constellar Rasalhague", "Constellar Leonis", "Constellar Acubens",
            "Constellar Alrescha", "Constellar Antares", "Constellar Algiedi", "Constellar Star Cradle", "Constellar Meteor",
            "Phoenix Beast Gairuda", "Planet Pathfinder", "Yami", "Tin Goldfish", "Bull Blader", "Zubaba Buster", "Kickfire",
            "Bonfire Colossus", "Blazing Inpachi", "March of the Monarchs", "Final Gesture", "One-Shot Wand", "Mystical Elf",
            "The Humble Sentry", "The Big Cattle Drive", "Sky Scout", "Dark Hole", "Smashing Ground", "Monster Reborn", "Beaver Warrior"};
    private static final String[] SWARM = {"Evilswarm Castor", "Evilswarm Obliviwisp", "Evilswarm Azzathoth", "Evilswarm Thunderbird",
            "Evilswarm Salamandra", "Evilswarm Golem", "Evilswarm Coppelia", "Infestation Pandemic", "Infestation Terminus",
            "Ape Magician", "Feral Imp", "Harpie Lady", "Dark Hole", "Raigeki", "Mystical Space Typhoon", "Man-Eater Bug",
            "Constellar Acubens", "Constellar Algiedi", "Kickfire", "Fire Kraken", "Bonfire Colossus", "Beaver Warrior", "Sangan"};
    private static final String[] EXTRA = {"Tin Archduke", "Constellar Praesepe", "Constellar Ptolemy M7", "Evilswarm Thanatos",
            "Evilswarm Ophion", "Evilswarm Ouroboros", "Starliege Paladynamo", "Lightning Chidori"};

    private static void run(String[] cards, int duels, long seed) {
        FocusFuzzTest.run(duels, seed, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
        });
    }

    @Test
    void botsPlayTheConstellarSide() { run(CONSTELLAR, 250, 930_001); }

    @Test
    void botsPlayTheSwarmSide() { run(SWARM, 250, 940_001); }
}
