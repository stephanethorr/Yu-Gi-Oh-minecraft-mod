package com.ygocraft.core;

import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.SubmitResult;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.TreeMap;
import static org.junit.jupiter.api.Assertions.*;

/** Lot 6/6 des fuzz : une classe par JVM de test (CI et local-test --parallel). Aides dans FocusFuzzTest. */
class FocusFuzz6Test extends FocusFuzzTest {
    @Test
    void randomPlayersWithMfcBatchEMonstersNeverBreakTheEngine() {
        run(Integer.getInteger("ygocraft.fuzz.mfce", 100), 700_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 34) ids.add(RealDuel.card(MFC_BATCH_E[rng.nextInt(MFC_BATCH_E.length)]).id());
            while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
            return new DuelDeck(ids, List.of(RealDuel.card("Flame Swordsman").id(), RealDuel.card("Gaia the Dragon Champion").id()));
        });
    }

    /** Decks faits uniquement des cartes déjà scriptées de Power of the Duelist (24r), avec de quoi les Invoquer. */
    /** STON : decks tirés dans les cartes de l'extension et leurs partenaires (Fusions contact comprises). */
    @Test
    void randomPlayersWithStonCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> all = new ArrayList<>(com.ygocraft.cards.ston.StonScripts.SCRIPTED);
        all.removeIf(id -> RealDuel.catalog().all().stream().anyMatch(c -> c.id() == id && c.isExtraDeck()));
        for (String helper : List.of("Elemental HERO Neos", "Neo-Spacian Grand Mole", "The Six Samurai - Zanji", "Blue-Eyes White Dragon",
                "Beaver Warrior", "Solemn Judgment", "Mystical Space Typhoon", "Dark Hole", "Senju of the Thousand Hands",
                "The Sanctuary in the Sky", "Airknight Parshath", "Mystical Elf")) all.add(RealDuel.card(helper).id());
        List<Long> extra = RealDuel.catalog().all().stream().filter(c -> c.isExtraDeck() && c.name().matches("Elemental HERO .*Neos"))
                .map(c -> c.id()).limit(15).toList();
        run(Integer.getInteger("ygocraft.fuzz.ston", 200), 1_103_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, extra);
        });
    }

    /** Decks faits uniquement des cartes de Force of the Breaker, avec de quoi les activer. */
    @Test
    void randomPlayersWithFotbCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> all = new ArrayList<>(com.ygocraft.cards.fotb.FotbScripts.SCRIPTED);
        for (String helper : List.of("Crystal Beast Ruby Carbuncle", "Crystal Beacon", "Volcanic Shell", "Solemn Judgment", "Mystical Space Typhoon",
                "The Six Samurai - Zanji", "Alien Grey", "Cyber Dragon")) all.add(RealDuel.card(helper).id());
        run(Integer.getInteger("ygocraft.fuzz.fotb", 150), 1_004_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, List.of());
        });
    }

    /** Decks faits des cartes de Phantom Darkness, avec de quoi les activer. */
    @Test
    void randomPlayersWithPtdnCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> all = new ArrayList<>(com.ygocraft.cards.ptdn.PtdnScripts.SCRIPTED);
        for (String helper : List.of("Cyber Dragon", "Polymerization", "Crystal Beast Ruby Carbuncle", "Pandemonium", "Elemental HERO Neos",
                "Neo-Spacian Air Hummingbird", "Neo-Spacian Aqua Dolphin", "Solemn Judgment", "Mystical Space Typhoon")) all.add(RealDuel.card(helper).id());
        List<Long> extra = List.of(RealDuel.card("Elemental HERO Storm Neos").id(), RealDuel.card("Rainbow Neos").id(), RealDuel.card("Cyber Twin Dragon").id(),
                RealDuel.card("Elemental HERO Flame Wingman").id());
        run(Integer.getInteger("ygocraft.fuzz.ptdn", 150), 1_104_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(all.get(rng.nextInt(all.size())));
            return new DuelDeck(ids, extra);
        });
    }

    @Test
    void randomPlayersWithTaevCardsOnlyNeverBreakTheEngine() {
        RealDuel.scripts();
        List<Long> all = new ArrayList<>(com.ygocraft.cards.taev.TaevScripts.SCRIPTED);
        for (String helper : List.of("Neo Space", "Neo-Spacian Aqua Dolphin", "Neo-Spacian Flare Scarab", "Neo-Spacian Grand Mole",
                "Elemental HERO Neos", "Elemental HERO Sparkman", "Flint", "Solemn Judgment", "Mystical Space Typhoon", "Raigeki", "Monster Reborn",
                "Marshmallon", "Gemini Imps", "Shield Crush", "Black Magic Ritual", "Magician of Black Chaos",
                "Dark Magic Curtain", "Dark Magician", "Get Your Game On!", "Legacy of Yata-Garasu", "Return Zombie", "Marshmallon Glasses"))
            all.add(RealDuel.card(helper).id());
        run(Integer.getInteger("ygocraft.fuzz.taev", 150), 1_102_001, rng -> {
            List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
            while (ids.size() < 40) {
                long id = all.get(rng.nextInt(all.size()));
                (RealDuel.catalog().find(id).orElseThrow().isExtraDeck() ? extra : ids).add(id);
            }
            return new DuelDeck(ids, extra.size() > 15 ? extra.subList(0, 15) : extra);
        });
    }
}
