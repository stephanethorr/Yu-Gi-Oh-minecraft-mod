package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** SJCS 2008, DPCT, SDDE, JUMP avril-mai 2008 : un test par carte et par interaction. */
class SpecialBatchLot08Test {
    private static RealDuel main() { return SpecialBatchATest.main(); }

    private static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    private static ZoneType zone(RealDuel d, CardInstance c) { return now(d, c).zone(); }

    private static CardInstance extra(RealDuel d, String name, int p) {
        return d.e.state().createCard(RealDuel.card(name), p, ZoneType.EXTRA_DECK);
    }

    /** Répond à la question de sélection en cours par ces cartes. */
    private static void pick(RealDuel d, CardInstance... c) {
        var x = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(x.player(), new Action.Select(Arrays.stream(c).map(m -> m.uid).toList()));
    }

    /** Passe les fenêtres et place les déclencheurs obligatoires jusqu'à la question de sélection. */
    private static void toQuestion(RealDuel d) {
        for (int i = 0; i < 50 && !(d.decision() instanceof PendingDecision.SelectCards); i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else if (d.decision() instanceof PendingDecision.PlaceTrigger t)
                d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
            else break;
        }
    }

    // ---------------------------------------------------------------- Doomcaliber Knight

    @Test
    void doomcaliberTributesItselfToNegateAndDestroy() {
        RealDuel d = main();
        CardInstance knight = d.monster("Doomcaliber Knight", 1);
        CardInstance ejector = d.monster("Card Ejector", 0);
        CardInstance prey = d.grave("Beaver Warrior", 1);
        d.activate(0, ejector, prey);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, knight), "Sacrifié (obligatoire)");
        assertEquals(ZoneType.GRAVEYARD, zone(d, ejector), "annulé et détruit");
        assertEquals(ZoneType.GRAVEYARD, zone(d, prey), "effet annulé : pas bannie");
    }

    @Test
    void doomcaliberIgnoresSpellsAndCannotBeRevived() {
        RealDuel d = main();
        CardInstance knight = d.monster("Doomcaliber Knight", 1);
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
        d.grave("Doomcaliber Knight", 0);
        assertFalse(d.canUse(0, d.hand("Monster Reborn", 0)) && d.offer(0, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Monster Reborn")).getFirst())
                .orElseThrow().targetCandidates().stream().anyMatch(u -> d.e.state().card(u).owner == 0), "non Invocable Spécialement");
    }

    // ---------------------------------------------------------------- Card Ejector

    @Test
    void cardEjectorBanishesOnceATurn() {
        RealDuel d = main();
        CardInstance ejector = d.monster("Card Ejector", 0);
        CardInstance a = d.grave("Beaver Warrior", 1), b = d.grave("Pot of Greed", 1);
        d.activate(0, ejector, b);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertFalse(d.canUse(0, ejector), "une fois par tour");
    }

    // ---------------------------------------------------------------- Elemental HERO Prisma

    @Test
    void prismaTakesTheNameOfTheSentMaterialUntilEndOfTurn() {
        RealDuel d = main();
        CardInstance prisma = d.monster("Elemental HERO Prisma", 0);
        CardInstance wingman = extra(d, "Elemental HERO Flame Wingman", 0);
        CardInstance avian = d.deck("Elemental HERO Avian", 0);
        d.activate(0, prisma);
        d.passAll();
        pick(d, wingman);
        pick(d, avian);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, avian));
        assertEquals("Elemental HERO Avian", com.ygocraft.engine.effect.Filters.nameOf(now(d, prisma)));
        assertFalse(com.ygocraft.engine.effect.Filters.hasName(now(d, prisma), "Elemental HERO Prisma"));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals("Elemental HERO Prisma", com.ygocraft.engine.effect.Filters.nameOf(now(d, prisma)));
    }

    @Test
    void prismaNeedsAFusionWithAMaterialInTheDeck() {
        RealDuel d = main();
        CardInstance prisma = d.monster("Elemental HERO Prisma", 0);
        assertFalse(d.canUse(0, prisma));
        extra(d, "Elemental HERO Flame Wingman", 0);
        assertFalse(d.canUse(0, prisma), "aucun Matériel dans le Deck");
    }

    // ---------------------------------------------------------------- Caius et Samsara Kaiser

    private static CardInstance tributeSummonCaius(RealDuel d, CardInstance tribute, CardInstance target) {
        CardInstance caius = d.hand("Caius the Shadow Monarch", 0);
        d.ok(0, new Action.NormalSummon(caius.uid, List.of(tribute.uid)));
        PgdBatchDTest.fire(d, caius, "caius", target);
        d.settle();
        return caius;
    }

    @Test
    void caiusBanishesAndBurnsForDarkOnly() {
        RealDuel d = main();
        CardInstance dark = d.monster("Sangan", 1);
        int lp = d.lp(1);
        tributeSummonCaius(d, d.monster("Beaver Warrior", 0), dark);
        assertEquals(ZoneType.BANISHED, zone(d, dark));
        assertEquals(lp - 1000, d.lp(1));

        RealDuel e = main();
        CardInstance earth = e.monster("Beaver Warrior", 1);
        int before = e.lp(1);
        tributeSummonCaius(e, e.monster("Beaver Warrior", 0), earth);
        assertEquals(ZoneType.BANISHED, zone(e, earth));
        assertEquals(before, e.lp(1));
    }

    @Test
    void caiusCanBanishASpellWithoutDamage() {
        RealDuel d = main();
        CardInstance set = d.setCard("Pot of Greed", 1);
        int lp = d.lp(1);
        tributeSummonCaius(d, d.monster("Beaver Warrior", 0), set);
        assertEquals(ZoneType.BANISHED, zone(d, set));
        assertEquals(lp, d.lp(1));
    }

    @Test
    void samsaraKaiserReturnsWhenTributed() {
        RealDuel d = main();
        CardInstance kaiser = d.monster("Samsara Kaiser", 0);
        CardInstance victim = d.monster("Beaver Warrior", 1);
        tributeSummonCaius(d, kaiser, victim);
        assertEquals(ZoneType.HAND, zone(d, kaiser));
    }

    // ---------------------------------------------------------------- Dimensional Alchemist

    @Test
    void alchemistBanishesTheTopCardAndRecoversAMonsterWhenDestroyed() {
        RealDuel d = main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance alchemist = d.monster("Dimensional Alchemist", 0);
        CardInstance top = d.e.state().player(0).deck().getFirst();
        d.activate(0, alchemist);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, top));
        assertEquals(1800, d.atk(alchemist));
        CardInstance wall = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(alchemist.uid, wall.uid));
        PgdBatchDTest.fire(d, alchemist, "recover", top);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, top));
    }

    // ---------------------------------------------------------------- Exodius

    private static final List<String> PIECES = List.of("Exodia the Forbidden One", "Right Arm of the Forbidden One",
            "Left Arm of the Forbidden One", "Right Leg of the Forbidden One", "Left Leg of the Forbidden One");

    private static CardInstance summonExodius(RealDuel d) {
        CardInstance x = d.hand("Exodius the Ultimate Forbidden Lord", 0);
        d.ok(0, new Action.ProcedureSummon(x.uid, List.of(), 0));
        d.settle();
        return x;
    }

    @Test
    void exodiusShufflesTheGraveyardThenSendsAndGainsAtk() {
        RealDuel d = main();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance old = d.grave("Summoned Skull", 0), spell = d.grave("Pot of Greed", 0);
        CardInstance x = summonExodius(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
        assertTrue(d.where(0, ZoneType.DECK, c -> c.data.name().equals("Summoned Skull")).size() == 1, "mélangé dans le Deck");
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell));
        CardInstance normal = d.hand("Beaver Warrior", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(x.uid, Action.DeclareAttack.DIRECT));
        toQuestion(d);
        pick(d, normal);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, normal));
        assertEquals(1000, d.atk(x));
    }

    @Test
    void exodiusNeedsAMonsterToShuffle() {
        RealDuel d = main();
        CardInstance x = d.hand("Exodius the Ultimate Forbidden Lord", 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(x.uid, List.of(), 0)).accepted());
        assertFalse(d.submit(0, new Action.NormalSummon(x.uid, List.of())).accepted());
    }

    @Test
    void exodiusWinsWithTheFiveForbiddenCardsAndIsBanishedWhenLeaving() {
        RealDuel d = main();
        d.advanceTo(3, Phase.MAIN1);
        d.grave("Beaver Warrior", 0);
        CardInstance x = summonExodius(d);
        for (String name : PIECES) {
            CardInstance piece = d.deck(name, 0);
            d.toBattle(d.e.state().turnNumber());
            d.ok(0, new Action.DeclareAttack(x.uid, Action.DeclareAttack.DIRECT));
            toQuestion(d);
            pick(d, piece);
            if (d.e.state().isOver()) break;
            d.settle();
            d.advanceTo(d.e.state().turnNumber() + 2, Phase.MAIN1);
        }
        assertTrue(d.e.state().isOver());
        assertEquals(0, d.e.state().winner());
    }

    @Test
    void exodiusIsBanishedInsteadOfLeavingTheField() {
        RealDuel d = main();
        d.grave("Beaver Warrior", 0);
        CardInstance x = summonExodius(d);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, x));
    }

    // ---------------------------------------------------------------- Cyber Dinosaur

    @Test
    void cyberDinosaurAnswersAHandSpecialSummon() {
        RealDuel d = main();
        d.monster("Beaver Warrior", 1);
        CardInstance dino = d.hand("Cyber Dinosaur", 1);
        CardInstance dragon = d.hand("Cyber Dragon", 0);
        d.ok(0, new Action.ProcedureSummon(dragon.uid, List.of(), 0));
        d.ok(0, new Action.Select(List.of(0)));                                  // position d'Attaque
        PgdBatchDTest.fire(d, dino, "pounce");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dino));
    }

    @Test
    void cyberDinosaurIgnoresRevivals() {
        RealDuel d = main();
        CardInstance dino = d.hand("Cyber Dinosaur", 1);
        CardInstance dead = d.grave("Beaver Warrior", 0);
        d.activate(0, d.hand("Monster Reborn", 0), dead);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, dino));
    }

    // ---------------------------------------------------------------- D.D.R.

    @Test
    void ddrBringsBackABanishedMonsterAndDestroysItWhenItLeaves() {
        RealDuel d = main();
        CardInstance gone = d.grave("Summoned Skull", 0);
        CardInstance fodder = d.hand("Beaver Warrior", 0);
        CardInstance ejector = d.monster("Card Ejector", 1);
        d.e.state().moveCard(gone, ZoneType.BANISHED, 0, -1);
        assertNotNull(ejector);
        CardInstance ddr = d.hand("D.D.R. - Different Dimension Reincarnation", 0);
        d.activate(0, ddr, gone);
        pick(d, fodder);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, gone));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), ddr);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gone));
    }

    // ---------------------------------------------------------------- By Order of the Emperor

    @Test
    void byOrderNegatesANormalSummonEffectAndItsPlayerDraws() {
        RealDuel d = main();
        CardInstance order = d.setCard("By Order of the Emperor", 1);
        CardInstance breaker = d.hand("Breaker the Magical Warrior", 0);
        d.ok(0, new Action.NormalSummon(breaker.uid, List.of()));
        PgdBatchDTest.fire(d, breaker, "breaker_charge");
        int hand = d.handSize(0);
        d.untilOffered(1, order);
        d.activate(1, order, "decree");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, breaker), "annulé, pas détruit");
        assertEquals(1600, d.atk(breaker), "pas de compteur");
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void byOrderDoesNotAnswerAnIgnitionEffect() {
        RealDuel d = main();
        CardInstance order = d.setCard("By Order of the Emperor", 1);
        order.setFaceUp(true);
        CardInstance ejector = d.monster("Card Ejector", 0);
        d.activate(0, ejector, d.grave("Beaver Warrior", 1));
        assertFalse(d.canUse(1, order));
    }

    // ---------------------------------------------------------------- fuzz

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Doomcaliber Knight", "Card Ejector", "Elemental HERO Prisma", "Caius the Shadow Monarch", "Dimensional Alchemist",
                "Samsara Kaiser", "Exodius the Ultimate Forbidden Lord", "Cyber Dinosaur", "D.D.R. - Different Dimension Reincarnation",
                "By Order of the Emperor", "Cyber Dragon", "Breaker the Magical Warrior", "Monster Reborn", "Dark Hole",
                "Mystical Space Typhoon", "Card Destruction", "Sangan", "Elemental HERO Avian", "Macro Cosmos", "Trap Hole"};
        FocusFuzzTest.run(120, 800_008, rng -> {
            java.util.List<Long> main = new java.util.ArrayList<>();
            for (String n : cards) { main.add(RealDuel.card(n).id()); main.add(RealDuel.card(n).id()); }
            java.util.Collections.shuffle(main, rng);
            return new com.ygocraft.engine.DuelDeck(main, List.of(RealDuel.card("Elemental HERO Flame Wingman").id()));
        });
    }
}
