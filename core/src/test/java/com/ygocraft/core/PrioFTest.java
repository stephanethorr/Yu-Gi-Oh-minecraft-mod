package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** PRIO et SDLI, lot F : un comportement par carte, plus les cas limites. */
class PrioFTest {
    static final String MINERVA = "Minerva, Lightsworn Maiden", RAIDEN = "Raiden, Hand of the Lightsworn", SANCTUARY = "Lightsworn Sanctuary",
            MICHAEL = "Michael, the Arch-Lightsworn", LUMINA = "Lumina, Lightsworn Summoner", JAIN = "Jain, Lightsworn Paladin",
            GAROTH = "Garoth, Lightsworn Warrior", RYKO = "Ryko, Lightsworn Hunter", SAGE = "ZS - Vanish Sage",
            CAIRN = "Cairngorgon, Antiluminescent Knight", HYDRA = "Hazy Flame Hydra", GRIFFIN = "Hazy Flame Griffin",
            FORT = "Phantom Fortress Enterblathnir", THUNDER = "Blizzard Thunderbird", MAJESTY = "Majesty's Fiend",
            ELF = "Gemini Elf", BOOK = "Book of Moon", SERPENT = "Galaxy Serpent", DRAGON = "Blue-Eyes White Dragon";

    static CardInstance top(RealDuel d, String name, int p) {
        return d.e.state().moveCard(d.hand(name, p), ZoneType.DECK, p, 0);
    }

    @Test
    void minervaSearchesADragonNoStrongerThanTheDistinctLightswornNames() {
        RealDuel d = main();
        CardInstance minerva = d.hand(MINERVA, 0), serpent = d.deck(SERPENT, 0), big = d.deck(DRAGON, 0);
        d.grave(GAROTH, 0);
        d.grave(RYKO, 0);
        d.grave(RYKO, 0);                                        // même nom : compte une fois
        normal(d, 0, minerva);
        fire(d, minerva);
        finish(d, serpent);
        assertEquals(ZoneType.HAND, zone(d, serpent));
        assertNotEquals(ZoneType.HAND, zone(d, big));
    }

    @Test
    void minervaMillsOneWhenSentFromHandAndTwoAtYourEndPhase() {
        RealDuel d = main();
        CardInstance minerva = d.hand(MINERVA, 0), rescue = field(d, SANCTUARY, 0);
        d.grave(GAROTH, 0);
        CardInstance back = d.e.state().player(0).graveyard().getFirst();
        d.activate(0, rescue, "rescue");
        finish(d, minerva, back);
        assertEquals(ZoneType.GRAVEYARD, zone(d, minerva));
        assertTrue(d.e.state().player(0).graveyard().size() >= 2, "1 carte envoyée du Deck");
        RealDuel e = main();
        e.monster(MINERVA, 0);
        int before = e.e.state().player(0).graveyard().size();
        e.endTurn();
        assertEquals(before + 2, e.e.state().player(0).graveyard().size());
    }

    @Test
    void raidenMillsTwoAndGainsAtkOnlyForALightswornUntilTheOpponentsTurnEnds() {
        RealDuel d = main();
        CardInstance raiden = d.monster(RAIDEN, 0);
        top(d, ELF, 0);
        top(d, GAROTH, 0);
        d.activate(0, raiden, "raid");
        finish(d);
        assertEquals(1900, d.atk(now(d, raiden)));
        assertFalse(offered(d, 0, raiden, "raid"));
        d.endTurn();
        assertEquals(1900, d.atk(now(d, raiden)), "jusqu'à la fin du tour adverse");
        d.endTurn();
        assertEquals(1700, d.atk(now(d, raiden)));
    }

    @Test
    void sanctuaryRecoversAnotherLightswornAndCountsMills() {
        RealDuel d = main();
        CardInstance sanctuary = field(d, SANCTUARY, 0), sent = d.hand(GAROTH, 0), back = d.grave(JAIN, 0);
        d.activate(0, sanctuary, "rescue");
        finish(d, sent, back);
        assertEquals(ZoneType.HAND, zone(d, back));
        assertEquals(ZoneType.GRAVEYARD, zone(d, sent));
        assertFalse(offered(d, 0, sanctuary, "rescue"));
    }

    @Test
    void michaelBanishesForLifePointsAndShufflesLightswornsWhenDestroyed() {
        RealDuel d = main();
        CardInstance tuner = d.monster(MINERVA, 0), jain = d.monster(JAIN, 0), michael = extra(d, MICHAEL, 0), foe = d.monster(ELF, 1);
        d.synchro(0, michael, tuner, jain);
        d.settle();
        int lp = d.lp(0);
        d.activate(0, michael, "exile", foe);
        finish(d);
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertEquals(lp - 1000, d.lp(0));
        CardInstance ryko = d.grave(RYKO, 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        fire(d, michael, ryko);
        finish(d);
        assertTrue(inDeck(d, 0, RYKO));
        assertEquals(lp - 1000 + 300, d.lp(0));
    }

    @Test
    void majestyStopsMonsterEffectsOnBothSidesAndCannotBeSpecialSummoned() {
        RealDuel d = main();
        CardInstance raiden = d.monster(RAIDEN, 0), majesty = d.grave(MAJESTY, 0), reborn = d.hand("Monster Reborn", 0);
        assertTrue(offered(d, 0, raiden, "raid"));
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(majesty.uid)).orElse(false));
        d.monster(MAJESTY, 1);
        assertFalse(offered(d, 0, raiden, "raid"), "aucun effet de monstre");
    }

    @Test
    void hydraRestrictsSpecialSummonsToFireAndCannotBeTargetedByOpponent() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance hydra = d.monster(HYDRA, 0), book = d.hand(BOOK, 1);
        assertFalse(d.offer(1, book).map(a -> a.targetCandidates().contains(hydra.uid)).orElse(false));
        RealDuel e = main();
        e.monster(HYDRA, 0);
        CardInstance water = e.grave(ELF, 0), reborn = e.hand("Monster Reborn", 0);
        assertFalse(e.offer(0, reborn).map(a -> a.targetCandidates().contains(water.uid)).orElse(false), "non FEU");
    }

    @Test
    void hydraGivesTheXyzAnAttachEffect() {
        RealDuel d = main();
        CardInstance a = d.monster(HYDRA, 0), b = d.monster(GRIFFIN, 0), fuel = d.grave(GRIFFIN, 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(extra(d, "Photon Strike Bounzer", 0).uid, List.of(a.uid, b.uid), Action.ANY_ZONE))
                .accepted(), "Xyz non FEU interdit tant que Hydra est là");
        CardInstance x = extra(d, "Hazy Flame Basiltrice", 0);
        var r = d.submit(0, new Action.ProcedureSummon(x.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        assertTrue(r.accepted(), r.errorKey());
        d.ok(0, new Action.Select(List.of(0)));
        fire(d, x, fuel);
        finish(d);
        assertEquals(ZoneType.OVERLAY, zone(d, fuel));
    }

    @Test
    void fortressOffersItsFourEffectsOncePerTurnAndBanishes() {
        RealDuel d = main();
        CardInstance fort = xyz(d, FORT, 0, "Gaia The Fierce Knight", "Gaia The Fierce Knight"), foe = d.monster(ELF, 1);
        CardInstance theirs = d.grave("Pot of Greed", 1);
        d.hand("Raigeki", 1);
        for (String k : List.of("fort#field", "fort#hand", "fort#grave", "fort#deck")) assertTrue(offered(d, 0, fort, k), k);
        d.activate(0, fort, "fort#field");
        finish(d, foe);
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertFalse(offered(d, 0, fort, "fort#grave"), "une fois par tour pour les quatre");
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
    }

    @Test
    void fortressBanishesTheTopCardFaceUpAndARandomHandCard() {
        for (String k : List.of("fort#deck", "fort#hand")) {
            RealDuel d = main();
            CardInstance fort = xyz(d, FORT, 0, "Gaia The Fierce Knight", "Gaia The Fierce Knight"), card = d.hand("Raigeki", 1);
            CardInstance first = d.e.state().player(1).deck().getFirst();
            d.activate(0, fort, k);
            finish(d);
            assertEquals(ZoneType.BANISHED, zone(d, k.equals("fort#deck") ? first : card), k);
        }
    }

    @Test
    void thunderbirdSummonsFromHandAndGraveThenReturns() {
        RealDuel d = main();
        CardInstance bird = d.monster(THUNDER, 0), falcon = d.hand("Blizzard Falcon", 0), wing = d.grave("Aurora Wing", 0), junk = d.hand(ELF, 0);
        d.activate(0, bird, "blizzard");
        d.choose(junk);
        finish(d, falcon, wing);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, falcon));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wing));
        assertEquals(ZoneType.HAND, zone(d, bird));
    }

    @Test
    void thunderbirdNeedsATargetInTheGraveyardAndKeepsItsOnlyHandBird() {
        RealDuel d = main();
        CardInstance bird = d.monster(THUNDER, 0);
        d.hand("Blizzard Falcon", 0);
        assertFalse(offered(d, 0, bird, "blizzard"), "pas d'autre carte à défausser ni de cible au Cimetière");
    }

    @Test
    void sageDrawsOnlyWithAUtopia() {
        RealDuel d = main();
        CardInstance sage = d.monster(SAGE, 0);
        assertFalse(offered(d, 0, sage, "vanish#draw"));
        d.monster("Number 39: Utopia", 0);
        d.activate(0, sage, "vanish#draw");
        finish(d);
        assertEquals(1, d.handSize(0));
    }

    @Test
    void sageRecallsABanishedMonsterAndBanishesAFoe() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance sage = d.monster(SAGE, 0), attacker = d.monster(ELF, 0), foe = d.monster(ELF, 1), prison = d.setCard("Dimensional Prison", 1);
        attack(d, attacker, foe);
        for (int i = 0; i < 20 && !d.canUse(1, prison); i++) d.settleOneForTest();
        d.activate(1, prison, attacker);
        fire(d, sage, attacker);
        finish(d, foe);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, attacker));
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertEquals(ZoneType.BANISHED, zone(d, sage));
    }

    @Test
    void cairngorgonRedirectsASingleTargetEffect() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance cairn = xyz(d, CAIRN, 0, "Gaia The Fierce Knight", "Gaia The Fierce Knight"), ally = d.monster(ELF, 0);
        CardInstance book = d.hand(BOOK, 1), mine = d.monster(ELF, 1);
        d.activate(1, book, ally);
        d.activate(0, cairn, "redirect", mine);
        finish(d);
        assertTrue(now(d, ally).isFaceUp());
        assertFalse(now(d, mine).isFaceUp());
    }

    private static int before;

    /** Sanctuary après {@code n} effets de Raiden (environ 3 Compteurs par effet, moins de 4 avec n = 1), Garoth et Jain, puis Dark Hole ; {@code answer} = 0 (oui) ou 1 (non). */
    private static RealDuel darkHoleWithCounters(int n, int answer, int[] asked) {
        RealDuel d = main();
        CardInstance sanctuary = field(d, SANCTUARY, 0);
        d.monster(GAROTH, 0);
        d.monster(JAIN, 0);
        d.e.state().player(0);
        setCounters(d, sanctuary, n);
        before = counters(d);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        while (d.decision() instanceof PendingDecision.SelectCards q) {
            asked[0]++;
            d.ok(q.player(), new Action.Select(List.of(q.optionKeys().isEmpty() ? q.candidates().getFirst() : answer)));
            d.passAll();
        }
        return d;
    }

    /** Compteurs obtenus pour de vrai, par les envois du Deck de Raiden et les tours qui suivent. */
    private static void setCounters(RealDuel d, CardInstance sanctuary, int n) {
        for (int i = 0; i < n; i++) {
            CardInstance raiden = d.monster(RAIDEN, 0);
            d.activate(0, raiden, "raid");
            finish(d);
            d.e.state().moveCard(raiden, ZoneType.BANISHED, 0, -1);
            d.endTurn();
            d.endTurn();
        }
    }

    private static long alive(RealDuel d) {
        return d.e.state().player(0).monsters().stream().filter(c -> c.data.name().equals(GAROTH) || c.data.name().equals(JAIN)).count();
    }

    private static int counters(RealDuel d) {
        return d.e.viewFor(0).markers().stream().filter(m -> m.key().equals("shown_shine")).mapToInt(m -> m.value()).sum();
    }

    @Test
    void sanctuarySavesBothWithOneQuestionAndFourCounters() {
        int[] asked = {0};
        RealDuel d = darkHoleWithCounters(3, 0, asked);
        assertEquals(1, asked[0], "une seule décision");
        assertEquals(2, alive(d));
        assertEquals(before - 4, counters(d), "2 par carte sauvée");
    }

    @Test
    void sanctuaryWithoutEnoughCountersForAllSavesNothingAndAsksNothing() {
        int[] asked = {0};
        RealDuel d = darkHoleWithCounters(1, 0, asked);
        assertEquals(0, asked[0]);
        assertEquals(0, alive(d));
    }

    @Test
    void sanctuaryRefusedLosesBothAndKeepsNoSurvivor() {
        int[] asked = {0};
        RealDuel d = darkHoleWithCounters(2, 1, asked);
        assertEquals(1, asked[0]);
        assertEquals(0, alive(d));
    }

    @Test
    void majestyStopsGraveyardMonsterEffectsAndFlips() {
        RealDuel d = main();
        d.monster(MAJESTY, 1);
        CardInstance steam = d.grave("Blackwing - Steam the Cloak", 0), flip = d.monster(RYKO, 0, DOWN);
        d.monster(ELF, 0);
        assertFalse(offered(d, 0, steam, "grave_steam"));
        d.ok(0, new Action.FlipSummon(flip.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, flip));
        assertTrue(d.e.state().player(0).graveyard().stream().noneMatch(c -> c.uid != steam.uid), "le FLIP de Ryko ne meule pas");
    }

    @Test
    void cairngorgonNotOfferedWithoutMaterialOrWithoutOtherTarget() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance cairn = d.monster(CAIRN, 0), book = d.hand(BOOK, 1);
        d.activate(1, book, cairn);
        assertFalse(d.canUse(0, cairn), "aucun Matériel");
    }
}
