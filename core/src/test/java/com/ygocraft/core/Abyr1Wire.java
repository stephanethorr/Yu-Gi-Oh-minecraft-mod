package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.card.CardData;

import java.util.ArrayList;
import java.util.List;

/** Decks des fuzz joueur ABYR lots A à D : les cartes d'un ou deux lots, leurs partenaires et des cartes communes. */
final class Abyr1Wire {
    private static final String[] COMMON = {"Dark Hole", "Mystical Space Typhoon", "Raigeki Break", "Monster Reborn", "Book of Moon", "Mirror Force", "Pot of Greed", "Mystic Tomato", "Ring of Destruction", "Snatch Steal"};

    private static String help(char lot) {
        return switch (lot) {
            case 'A' -> "Root Water;7 Colored Fish;Deep Sea Diva;Umi;Giant Soldier of Stone";
            case 'B' -> "Spellbook of Secrets;Spellbook of Power;Spellbook of Life;Spellbook of Wisdom;Madolche Magileine;Madolche Chateau;Madolche Baaple;Gagaga Magician";
            case 'C' -> "Constellar Algiedi;Constellar Pollux;Constellar Kaus;Evilswarm Heliotrope;Evilswarm Mandragora;Evilswarm Ketos;Summoned Skull;Gemini Elf";
            default -> "Brotherhood of the Fire Fist - Hawk;Fire Formation - Tenki;Hazy Flame Cerbereus;Flamvell Firedog;Little Chimera";
        };
    }

    static void play(int duels, long seed, String lots) {
        List<CardData> cards = new ArrayList<>(), extra = new ArrayList<>(), main = new ArrayList<>();
        List<String> help = new ArrayList<>();
        for (char l : lots.toCharArray()) {
            cards.addAll(Bp01WireFuzzTest.lot("abyr/lot-" + l));
            help.addAll(List.of(help(l).split(";")));
        }
        for (CardData c : cards) (c.isExtraDeck() ? extra : main).add(c);
        Bp01WireFuzzTest.fuzz(duels, seed, rng -> {
            List<Long> m = new ArrayList<>(), x = new ArrayList<>();
            while (m.size() < 40) {
                int r = rng.nextInt(10);
                CardData c = r < 6 ? main.get(rng.nextInt(main.size())) : RealDuel.card(r < 8 ? help.get(rng.nextInt(help.size())) : COMMON[rng.nextInt(COMMON.length)]);
                if (!c.isExtraDeck()) m.add(c.id());
            }
            int from = extra.isEmpty() ? 0 : rng.nextInt(extra.size());
            while (!extra.isEmpty() && x.size() < 15) x.add(extra.get((from + x.size()) % extra.size()).id());
            return new DuelDeck(m, x);
        });
    }
}
