package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Fuzz de bots sur les cartes du lot F (JOTL). */
class JotlFFuzzTest {
    private static final String[] CARDS = {"Harpie Lady Phoenix Formation", "Harpie Dancer", "Blue Flame Swordsman", "Umbral Horror Will o' the Wisp",
            "Archfiend Emperor, the First Lord of Horror", "Fire King Avatar Yaksha", "Super Defense Robot Lio", "Super Defense Robot Monki",
            "Archfiend Palabyrinth", "Yellow Duston", "Single Purchase", "Archfiend Heiress", "Umbral Horror Unform", "Interceptomato",
            "Armageddon Designator", "Cheepcheepcheep", "Harpie Lady", "Harpie Lady Sisters", "Elegant Egotist", "Orbital 7",
            "Umbral Horror Ghoul", "Archfiend Soldier", "Fire King Avatar Barong", "Quickdraw Synchron", "Junk Synchron", "Monster Reborn",
            "Dark Hole", "Raigeki", "Mystical Space Typhoon", "Ookazi", "Mirror Force", "Luster Dragon", "Command Knight"};
    private static final String[] EXTRA = {"Vulcan the Divine", "Underworld Fighter Balmung", "Armades, Keeper of Boundaries", "Gem-Knight Pearl"};

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 930_017, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            java.util.Map<Long, Integer> copies = new java.util.HashMap<>();
            while (ids.size() < 40) {
                long id = RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id();
                if (copies.merge(id, 1, Integer::sum) <= 3) ids.add(id);
            }
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
