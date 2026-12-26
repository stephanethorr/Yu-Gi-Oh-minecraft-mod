package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

/** Duels de bots au hasard avec les cartes du lot G (ABYR, CBLZ, DT07b) et ce qui les déclenche. */
class AbyrGFuzzTest {
    private static final String[] ICE = {"Snowman Creator", "Snowdust Giant", "Snowdust Dragon", "Snow Dragon", "Cold Enchanter", "Ice Master",
            "Aqua Madoor", "Tongyo", "Gishki Reliever", "7 Colored Fish", "Slushy", "Tripod Fish", "Rage of the Deep Sea", "Bubble Bringer",
            "Levia-Dragon - Daedalus", "Monster Reborn", "Dark Hole", "Tribute to the Doomed", "Forbidden Dress", "Achacha Chanbara", "Ookazi",
            "Giant Soldier of Steel", "Giant Soldier of Stone", "Mogmole", "Memory of an Adversary"};
    private static final String[] KNIGHTS = {"Noble Knight Artorigus", "Noble Knight Gawayn", "Noble Knight Medraut", "Noble Knight Joan",
            "Ignoble Knight of Black Laundsallyn", "Noble Arms - Caliburn", "Noble Arms - Arfeudutyr", "Noble Arms - Gallatin",
            "Valkyrian Knight", "Mystical Elf", "Judge Man", "Celtic Guardian", "Mystical Space Typhoon", "Trap Hole", "Dark Hole",
            "Spell Wall", "Aqua Madoor", "Xyz Tribalrivals", "Dimension Gate", "Garbage Lord", "Infernity Archer", "Raigeki"};
    private static final String[] GEMS = {"Gem-Knight Lazuli", "Gem-Knight Garnet", "Gem-Knight Sapphire", "Gem-Knight Tourmaline",
            "Gem-Knight Fusion", "Mystical Elf", "Gishki Natalia", "Gishki Psychelone", "Gishki Zielgigas", "Gishki Aquamirror",
            "Gishki Reliever", "Blazing Inpachi", "Polymerization", "Faith Bird", "Skull Red Bird", "Dark Hole", "Trap Hole",
            "Xyz Tribalrivals", "Dimension Gate", "Monster Reborn", "Achacha Chanbara", "Ookazi"};
    private static final List<String> EXTRA_ICE = List.of("Snowdust Giant", "Giant Soldier of Steel");
    private static final List<String> EXTRA_KNIGHTS = List.of("Artorigus, King of the Noble Knights", "Infernal Flame Vixen");
    private static final List<String> EXTRA_GEMS = List.of("Gem-Knight Seraphinite", "Gem-Knight Master Diamond", "Gem-Knight Prismaura",
            "Gem-Knight Ruby", "Crimson Sunbird", "Infernal Flame Vixen", "Snowdust Giant");

    private static DuelDeck deck(SplittableRandom rng, String[] cards, List<String> extra) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
        return new DuelDeck(ids, extra.stream().flatMap(n -> Arrays.stream(new String[]{n, n})).map(n -> RealDuel.card(n).id()).toList());
    }

    @Test
    void iceAndSea() { FocusFuzzTest.run(150, 910_001, rng -> deck(rng, ICE, EXTRA_ICE)); }

    @Test
    void knights() { FocusFuzzTest.run(150, 920_001, rng -> deck(rng, KNIGHTS, EXTRA_KNIGHTS)); }

    @Test
    void gemsAndGishki() { FocusFuzzTest.run(150, 930_001, rng -> deck(rng, GEMS, EXTRA_GEMS)); }
}
