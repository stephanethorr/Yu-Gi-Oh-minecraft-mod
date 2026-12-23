package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Jump Vol. 6, Limited Edition 1, CP05, DP06 et DP07 : un test par carte à script. */
class SpecialBatchLot06Test {
    private static RealDuel main() { return SpecialBatchATest.main(); }

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    private static void pickAndSettle(RealDuel d) { d.passAll(); d.settle(); }

    private static CardInstance extra(RealDuel d, String name) {
        return d.e.state().createCard(RealDuel.card(name), 0, ZoneType.EXTRA_DECK);
    }

    private static List<CardInstance> named(RealDuel d, String name, int p, ZoneType z) {
        return d.where(p, z, c -> c.data.name().equals(name));
    }

    private static List<CardInstance> tokens(RealDuel d, String name) {
        return d.e.state().allCards().stream().filter(c -> c.data.name().equals(name) && c.zone() == ZoneType.MONSTER_ZONE).toList();
    }

    private static void select(RealDuel d, int... uids) {
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(q.player(), new Action.Select(java.util.Arrays.stream(uids).boxed().toList()));
    }

    /** Passe les fenêtres jusqu'à la prochaine question. */
    private static void toQuestion(RealDuel d) { RdsBatchETest.toQuestion(d); }

    @Test
    void dreadrootHalvesTheOthersAndNeedsThreeTributes() {
        RealDuel d = main();
        CardInstance root = d.hand("The Wicked Dreadroot", 0);
        CardInstance a = d.monster("Summoned Skull", 0), b = d.monster("Beaver Warrior", 0);
        CardInstance wall = d.monster("Giant Soldier of Stone", 1);
        assertFalse(d.submit(0, new Action.NormalSummon(root.uid, List.of(a.uid, b.uid), Action.ANY_ZONE)).accepted());
        CardInstance c = d.monster("Kuriboh", 0);
        d.ok(0, new Action.NormalSummon(root.uid, List.of(a.uid, b.uid, c.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(4000, d.atk(root));
        assertEquals(650, d.atk(wall));
        assertEquals(1000, d.e.effectiveDef(d.e.state().card(wall.uid)));
        d.grave("The Wicked Dreadroot", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).map(o -> o.targetCandidates().stream()
                .noneMatch(u -> d.e.state().card(u).data.name().equals("The Wicked Dreadroot"))).orElse(true));
    }

    @Test
    void vanDalgyonComesOutWhenYourCounterTrapNegatesASpell() {
        RealDuel d = main();
        CardInstance dragon = d.hand("Van'Dalgyon the Dark Dragon Lord", 0);
        CardInstance judgment = d.setCard("Solemn Judgment", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.monster("Beaver Warrior", 1);
        CardInstance hole = d.hand("Dark Hole", 1);
        int lp = d.lp(1);
        d.activate(1, hole);
        d.activate(0, judgment);
        PgdBatchDTest.fire(d, dragon, "arrive");
        pickAndSettle(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertEquals(lp - 1500, d.lp(1));
    }

    @Test
    void blastSphereExplodesAtTheNextStandby() {
        RealDuel d = main();
        CardInstance sphere = d.monster("Blast Sphere", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, sphere.uid));
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, sphere));
        int lp = d.lp(1);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(lp - 2500, d.lp(1));
    }

    @Test
    void copycatTakesTheOriginalStats() {
        RealDuel d = main();
        d.monster("Summoned Skull", 1);
        CardInstance cat = d.hand("Copycat", 0);
        d.ok(0, new Action.NormalSummon(cat.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        assertEquals(2500, d.atk(cat));
        assertEquals(1200, d.e.effectiveDef(d.e.state().card(cat.uid)));
    }

    @Test
    void relieveMonsterSwapsForALevelFourFromTheHand() {
        RealDuel d = main();
        CardInstance mine = d.monster("Kuriboh", 0);
        CardInstance trap = d.setCard("Relieve Monster", 0);
        CardInstance four = d.hand("Gemini Elf", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, mine.uid));
        d.untilOffered(0, trap);
        d.activate(0, trap, mine);
        toQuestion(d);
        select(d, four.uid);
        pickAndSettle(d);
        assertEquals(ZoneType.HAND, zone(d, mine));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, four));
    }

    @Test
    void cloningCopiesTheSummonedMonsterAndDiesWithIt() {
        RealDuel d = main();
        CardInstance trap = d.setCard("Cloning", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance elf = d.hand("Gemini Elf", 1);
        d.ok(1, new Action.NormalSummon(elf.uid, List.of(), Action.ANY_ZONE));
        d.untilOffered(0, trap);
        d.activate(0, trap, elf);
        pickAndSettle(d);
        CardInstance clone = tokens(d, "Clone Token").getFirst();
        assertEquals(1900, d.atk(clone));
        assertEquals(0, clone.controller());
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        pickAndSettle(d);
        assertTrue(tokens(d, "Clone Token").isEmpty());
    }

    @Test
    void sanctuaryTokenReflectsDamageAndCostsUpkeep() {
        RealDuel d = main();
        d.activate(0, d.hand("Fiend's Sanctuary", 0));
        toQuestion(d);
        PgdBatchATest.option(d, "ygocraft.option.attack");
        d.settle();
        CardInstance token = tokens(d, "Metal Fiend Token").getFirst();
        d.advanceTo(2, Phase.MAIN1);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        int lp0 = d.lp(0), lp1 = d.lp(1);
        d.ok(1, new Action.DeclareAttack(skull.uid, token.uid));
        d.settle();
        assertEquals(lp0, d.lp(0));
        assertEquals(lp1 - 2500, d.lp(1));
    }

    @Test
    void sanctuaryTokenIsPaidOrDestroyedAtYourStandby() {
        RealDuel d = main();
        d.activate(0, d.hand("Fiend's Sanctuary", 0));
        toQuestion(d);
        PgdBatchATest.option(d, "ygocraft.option.attack");
        d.settle();
        int lp = d.lp(0);
        d.advanceTo(3, Phase.MAIN1);                                  // settle() prend le 1er choix : payer
        assertEquals(lp - 1000, d.lp(0));
        assertEquals(1, tokens(d, "Metal Fiend Token").size());
    }

    @Test
    void prodigyComesFromTheHandAndDrawsWhenTributedForAHero() {
        RealDuel d = main();
        CardInstance prodigy = d.hand("Evil HERO Infernal Prodigy", 0);
        d.ok(0, new Action.ProcedureSummon(prodigy.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, prodigy));
        CardInstance hero = d.hand("Elemental HERO Bladedge", 0);
        CardInstance other = d.monster("Beaver Warrior", 0);
        d.ok(0, new Action.NormalSummon(hero.uid, List.of(prodigy.uid, other.uid), Action.ANY_ZONE));
        d.settle();
        int hand = d.handSize(0);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void armorBreakerDestroysACardWhenItsBearerHits() {
        RealDuel d = main();
        CardInstance breaker = d.monster("Armor Breaker", 0);
        CardInstance warrior = d.monster("Elemental HERO Sparkman", 0);
        CardInstance trap = d.setCard("Trap Hole", 1);
        d.activate(0, breaker, "union_equip", warrior);
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(warrior.uid, Action.DeclareAttack.DIRECT));
        PgdBatchDTest.fire(d, breaker, "break", trap);
        pickAndSettle(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void wildCycloneLocksTrapsAndSweepsFaceDownCards() {
        RealDuel d = main();
        CardInstance cyclone = d.monster("Evil HERO Wild Cyclone", 0);
        CardInstance trap = d.setCard("Trap Hole", 1);
        CardInstance wall = d.setCard("Waboku", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(cyclone.uid, Action.DeclareAttack.DIRECT));
        assertFalse(d.canUse(1, wall));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
    }

    @Test
    void infernalSniperBurnsInDefenseAndResistsSpells() {
        RealDuel d = main();
        CardInstance sniper = d.monster("Evil HERO Infernal Sniper", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        pickAndSettle(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sniper));
        int lp = d.lp(1);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(lp - 1000, d.lp(1));
    }

    @Test
    void maliciousFiendForcesTheOpponentToAttackIt() {
        RealDuel d = main();
        CardInstance fiend = d.monster("Evil HERO Malicious Fiend", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance sleeper = d.monster("Giant Soldier of Stone", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance other = d.monster("Beaver Warrior", 0);
        d.toBattle(2);
        assertEquals(BattlePosition.FACE_UP_ATTACK, d.e.state().card(sleeper.uid).position());
        assertFalse(d.submit(1, new Action.DeclareAttack(sleeper.uid, other.uid)).accepted(), "doit attaquer le Démon");
        d.ok(1, new Action.NextPhase());
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(List.of(fiend.uid), q.candidates(), "doit attaquer le Démon");
    }

    @Test
    void darkCallingBanishesTheMaterialsAndPolymerizationCannot() {
        RealDuel d = main();
        CardInstance sniper = extra(d, "Evil HERO Infernal Sniper");
        CardInstance clay = d.hand("Elemental HERO Clayman", 0);
        CardInstance burst = d.grave("Elemental HERO Burstinatrix", 0);
        assertFalse(MaterialRules.fusionPossible(sniper.data, List.of(clay.data, burst.data)), "Polymerization refusée");
        CardInstance calling = d.hand("Dark Calling", 0);
        d.activate(0, calling);
        pickAndSettle(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sniper));
        assertEquals(ZoneType.BANISHED, zone(d, clay));
        assertEquals(ZoneType.BANISHED, zone(d, burst));
    }

    @Test
    void maliciousFiendTakesAnyFiendOfLevelSixOrMore() {
        var fiend = RealDuel.card("Evil HERO Malicious Fiend");
        var skull = RealDuel.card("Summoned Skull");
        var edge = com.ygocraft.engine.card.CardData.monster(58554959L, "Evil HERO Malicious Edge", skull.monster(), "");
        assertTrue(MaterialRules.fusion(fiend, List.of(edge, skull)));
        assertFalse(MaterialRules.fusion(fiend, List.of(edge, RealDuel.card("Kuriboh"))), "Niveau 1");
        assertFalse(MaterialRules.fusion(fiend, List.of(skull, skull)), "sans Malicious Edge");
    }

    @Test
    void revokeFusionBorrowsAMaterialUntilTheEndPhase() {
        RealDuel d = main();
        CardInstance wingman = extra(d, "Elemental HERO Flame Wingman");
        CardInstance avian = d.hand("Elemental HERO Avian", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        CardInstance revoke = d.hand("Revoke Fusion", 0);
        d.activate(0, revoke);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, poly));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wingman));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, avian));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, avian));
    }

    @Test
    void herosRuleStopsAnEffectTargetingTheGraveyard() {
        RealDuel d = main();
        CardInstance rule = d.setCard("Hero's Rule 2", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance skull = d.grave("Summoned Skull", 1);
        CardInstance reborn = d.hand("Monster Reborn", 1);
        d.activate(1, reborn, skull);
        d.activate(0, rule);
        pickAndSettle(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
    }

    @Test
    void graveSquirmerTakesACardWithIt() {
        RealDuel d = main();
        CardInstance worm = d.monster("Grave Squirmer", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance trap = d.setCard("Trap Hole", 1);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, worm.uid));
        PgdBatchDTest.fire(d, worm, "squirm", skull);
        pickAndSettle(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
    }

    @Test
    void grinderGolemGoesAcrossAndLeavesTwoTokens() {
        RealDuel d = main();
        CardInstance golem = d.hand("Grinder Golem", 0);
        d.ok(0, new Action.ProcedureSummon(golem.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        assertEquals(1, d.e.state().card(golem.uid).controller());
        List<CardInstance> made = tokens(d, "Grinder Token");
        assertEquals(2, made.size());
        assertTrue(made.stream().allMatch(t -> t.controller() == 0));
        CardInstance beaver = d.hand("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(beaver.uid, List.of(), Action.ANY_ZONE)).accepted());
    }

    @Test
    void skyblasterMakesTokensThenBurnsAndHoldsThem() {
        RealDuel d = main();
        d.monster("Beaver Warrior", 0);
        CardInstance caster = d.hand("Phantom Skyblaster", 0);
        d.ok(0, new Action.NormalSummon(caster.uid, List.of(), Action.ANY_ZONE));
        PgdBatchDTest.fire(d, caster, "flock");
        toQuestion(d);
        PgdBatchATest.option(d, "ygocraft.option.count_2");
        d.settle();
        assertEquals(2, tokens(d, "Skyblaster Token").size());
        int lp = d.lp(1);
        d.advanceTo(2, Phase.MAIN1);
        d.toTrigger(caster);
        PgdBatchDTest.fire(d, caster, "salvo");
        pickAndSettle(d);
        assertEquals(lp - 900, d.lp(1));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(caster.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void handDestructionMakesBothPlayersCycleTwoCards() {
        RealDuel d = main();
        CardInstance card = d.hand("Hand Destruction", 0);
        int mine = d.handSize(0) - 1, theirs = d.handSize(1), grave = d.graveSize(1);
        d.activate(0, card);
        pickAndSettle(d);
        assertEquals(mine, d.handSize(0));
        assertEquals(theirs, d.handSize(1));
        assertEquals(grave + 2, d.graveSize(1));
    }

    @Test
    void crystalReleaseBoostsAndStoresAnotherBeast() {
        RealDuel d = main();
        CardInstance tiger = d.monster("Crystal Beast Topaz Tiger", 0);
        CardInstance cat = d.deck("Crystal Beast Amethyst Cat", 0);
        CardInstance release = d.hand("Crystal Release", 0);
        d.activate(0, release, tiger);
        d.settle();
        assertEquals(2400, d.atk(tiger));
        CardInstance typhoon = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, typhoon, release);
        PgdBatchDTest.fire(d, release, "release");
        pickAndSettle(d);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, cat));
    }

    @Test
    void crystalTreeCountsThenHarvests() {
        RealDuel d = main();
        CardInstance tree = d.hand("Crystal Tree", 0);
        d.activate(0, tree);
        d.settle();
        CardInstance tiger = d.monster("Crystal Beast Topaz Tiger", 0);
        CardInstance cat = d.deck("Crystal Beast Amethyst Cat", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, tiger), "rangé en Magie Continue : 1 compteur");
        d.activate(0, tree, "harvest");
        pickAndSettle(d);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, cat));
        assertEquals(ZoneType.GRAVEYARD, zone(d, tree));
    }

    @Test
    void counterGemBringsBeastsBackUntilTheEndPhase() {
        RealDuel d = main();
        CardInstance tiger = d.grave("Crystal Beast Topaz Tiger", 0), cat = d.grave("Crystal Beast Amethyst Cat", 0);
        CardInstance other = d.setCard("Trap Hole", 0);
        CardInstance gem = d.setCard("Counter Gem", 0);
        d.activate(0, gem);
        pickAndSettle(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, tiger));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, cat));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, tiger));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cat));
    }

    @Test
    void crystalPairReplacesTheFallenBeastAndStopsBattleDamage() {
        RealDuel d = main();
        CardInstance tiger = d.monster("Crystal Beast Topaz Tiger", 0);
        CardInstance pair = d.setCard("Crystal Pair", 0);
        CardInstance cat = d.deck("Crystal Beast Amethyst Cat", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance skull = d.monster("Summoned Skull", 1), elf = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, tiger.uid));
        d.untilOffered(0, pair);
        d.activate(0, pair);
        pickAndSettle(d);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, cat));
        int lp = d.lp(0);
        d.ok(1, new Action.DeclareAttack(elf.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(lp, d.lp(0));
    }

    /** Duels au hasard avec les cartes du lot et ce qui les déclenche. */
    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"The Wicked Dreadroot", "Van'Dalgyon the Dark Dragon Lord", "Blast Sphere", "Copycat", "Relieve Monster", "Cloning",
                "Fiend's Sanctuary", "Evil HERO Infernal Prodigy", "Armor Breaker", "Dark Calling", "Revoke Fusion", "Hero's Rule 2",
                "Grave Squirmer", "Grinder Golem", "Phantom Skyblaster", "Hand Destruction", "Crystal Release", "Crystal Tree",
                "Counter Gem", "Crystal Pair", "Crystal Beast Topaz Tiger", "Crystal Beast Amethyst Cat", "Elemental HERO Avian",
                "Elemental HERO Clayman", "Elemental HERO Burstinatrix", "Elemental HERO Wildheart", "Polymerization", "Solemn Judgment",
                "Dark Hole", "Monster Reborn", "Gemini Elf", "Summoned Skull"};
        FocusFuzzTest.run(120, 806_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new DuelDeck(ids, List.of(RealDuel.card("Evil HERO Wild Cyclone").id(), RealDuel.card("Evil HERO Infernal Sniper").id(),
                    RealDuel.card("Evil HERO Malicious Fiend").id(), RealDuel.card("Elemental HERO Flame Wingman").id()));
        });
    }
}
