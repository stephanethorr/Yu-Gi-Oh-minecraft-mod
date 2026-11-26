package com.ygocraft.core;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.core.duel.BotDifficulty;
import com.ygocraft.core.duel.DuelBot;
import com.ygocraft.core.duel.TestDecks;
import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.SubmitResult;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.effect.CardScriptRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

/** Niveaux de l'IA (étape 23b) : chaque niveau finit ses duels sans bloquer, et les meilleurs battent les plus faibles. */
class BotDifficultyTest {
    static InMemoryCardCatalog catalog;
    static CardScriptRegistry scripts;

    @BeforeAll
    static void load() throws Exception {
        catalog = LobDataAndBotTest.loadSets("lob", "mrd", "mrl");
        scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        com.ygocraft.cards.mrd.MrdScripts.registerAll(scripts);
        com.ygocraft.cards.mrl.MrlScripts.registerAll(scripts);
    }

    /** @return 0 ou 1 = siège gagnant, 2 = nul / inachevé */
    static int play(BotDifficulty l0, BotDifficulty l1, long seed) { return play(l0, l1, seed, (int) (seed % 2)); }

    static int play(BotDifficulty l0, BotDifficulty l1, long seed, int first) {
        SplittableRandom rng = new SplittableRandom(seed);
        DuelEngine engine = new DuelEngine(catalog, scripts, DuelConfig.STANDARD, seed);
        engine.start(TestDecks.random(catalog, scripts, rng), TestDecks.random(catalog, scripts, rng), first);
        DuelBot[] bots = {new DuelBot(l0, seed * 31), new DuelBot(l1, seed * 17)};
        int actions = 0;
        while (!engine.state().isOver() && actions < 8000) {
            int p = engine.pendingDecision().player();
            SubmitResult r = engine.submit(p, bots[p].choose(engine, p));
            if (!r.accepted()) r = engine.submit(p, new Action.NextPhase());
            if (!r.accepted()) r = engine.submit(p, new Action.Pass());
            assertTrue(r.accepted(), l0 + " vs " + l1 + " : le bot ne doit jamais rester bloqué (seed " + seed + ")");
            actions++;
        }
        return engine.state().isOver() ? engine.state().winner() : 2;
    }

    /**
     * Victoires de {@code strong} contre {@code weak} sur {@code n} duels joués par PAIRES miroirs : même graine (mêmes
     * decks, même siège qui commence), sièges échangés. Chaque bot joue donc les deux decks et commence une fois sur
     * deux : seul le niveau de jeu fait la différence.
     */
    static int wins(BotDifficulty strong, BotDifficulty weak, int n, long base) {
        int w = 0;
        for (int i = 0; i < n / 2; i++) {
            long seed = base + i;
            if (play(strong, weak, seed) == 0) w++;
            if (play(weak, strong, seed) == 1) w++;
        }
        return w;
    }

    @Test
    void expertBeatsBeginnerMostOfTheTime() {
        int n = 40, w = wins(BotDifficulty.EXPERT, BotDifficulty.BEGINNER, n, 1000);
        System.out.println("Expert vs Débutant : " + w + "/" + n);
        assertTrue(w >= n * 0.7, "l'Expert doit battre le Débutant la plupart du temps : " + w + "/" + n);
    }

    @Test
    void masterAndConfirmedAlsoBeatBeginner() {
        int n = 30;
        int m = wins(BotDifficulty.MASTER, BotDifficulty.BEGINNER, n, 2000);
        int c = wins(BotDifficulty.CONFIRMED, BotDifficulty.BEGINNER, n, 3000);
        System.out.println("Maître vs Débutant : " + m + "/" + n + " ; Confirmé vs Débutant : " + c + "/" + n);
        assertTrue(m >= n * 0.7, "Maître vs Débutant : " + m + "/" + n);
        assertTrue(c >= n * 0.6, "Confirmé vs Débutant : " + c + "/" + n);
    }

    /** Chaque niveau au-dessus fait au moins jeu égal avec celui d'en dessous (paires miroirs : 50 % = égalité). */
    @Test
    void levelsAreOrdered() {
        int n = 60;
        int ec = wins(BotDifficulty.EXPERT, BotDifficulty.CONFIRMED, n, 4000);
        int me = wins(BotDifficulty.MASTER, BotDifficulty.EXPERT, n, 4000);
        int mirror = wins(BotDifficulty.CONFIRMED, BotDifficulty.CONFIRMED, n, 4000);
        System.out.println("Expert vs Confirmé : " + ec + "/" + n + " ; Maître vs Expert : " + me + "/" + n + " ; miroir : " + mirror + "/" + n);
        assertEquals(n / 2, mirror, "un niveau contre lui-même : égalité parfaite sur des paires miroirs");
        assertTrue(ec > n / 2, "Expert vs Confirmé : " + ec + "/" + n);
        assertTrue(me >= n * 0.45, "Maître vs Expert : " + me + "/" + n);
    }

    @Test
    void everyLevelFinishesItsDuels() {
        for (BotDifficulty a : BotDifficulty.values())
            for (BotDifficulty b : BotDifficulty.values()) {
                int finished = 0;
                for (long seed = 1; seed <= 4; seed++) if (play(a, b, 5000 + seed * 7 + a.ordinal() * 3 + b.ordinal()) != 2) finished++;
                assertTrue(finished >= 3, a + " vs " + b + " : duels inachevés");
            }
    }

    @Test
    void sameSeedSameDuel() {
        StringBuilder a = new StringBuilder(), b = new StringBuilder();
        for (long seed = 4000; seed < 4010; seed++) { a.append(play(BotDifficulty.EXPERT, BotDifficulty.CONFIRMED, seed)); }
        wins(BotDifficulty.EXPERT, BotDifficulty.BEGINNER, 10, 1000);      // d'autres duels entre-temps
        for (long seed = 4000; seed < 4010; seed++) { b.append(play(BotDifficulty.EXPERT, BotDifficulty.CONFIRMED, seed)); }
        System.out.println("déterminisme : " + a + " / " + b);
        assertEquals(a.toString(), b.toString());
    }

    /** Decks aléatoires reproductibles d'un lancement à l'autre : extensions dans l'ordre de sortie, pas dans un ordre de hachage. */
    @Test
    void catalogSetsAreInReleaseOrder() {
        assertEquals(java.util.List.of("LOB", "MRD", "MRL"), catalog.sets().stream().map(s -> s.code()).toList());
    }

    @Test
    void translationKeysAndOrdering() {
        assertEquals("ygocraft.bot.difficulty.master", BotDifficulty.MASTER.translationKey());
        assertTrue(BotDifficulty.MASTER.atLeast(BotDifficulty.EXPERT));
        assertFalse(BotDifficulty.BEGINNER.atLeast(BotDifficulty.CONFIRMED));
    }
}
