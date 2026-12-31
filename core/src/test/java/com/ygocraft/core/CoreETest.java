package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static com.ygocraft.core.ThsfATest.at;
import static com.ygocraft.core.ThsfATest.main;
import static com.ygocraft.core.ThsfATest.run;
import static org.junit.jupiter.api.Assertions.*;

/** CORE lot E. */
class CoreETest {
    private static final int LEFT = PlayerState.PENDULUM_LEFT, RIGHT = PlayerState.PENDULUM_RIGHT;

    static CardInstance scale(RealDuel d, int p, String name, int zone) { return DueaATest.scale(d, p, name, zone); }

    private static boolean inDeck(RealDuel d, int p, String name) {
        return d.e.state().player(p).deck().stream().anyMatch(c -> c.data.name().equals(name));
    }

    private static int atk(RealDuel d, CardInstance c) { return d.e.effectiveAtk(d.e.state().card(c.uid)); }

    // ------------------------------------------------------------------ Magicians

    @Test
    void xiangkeLetsAnXyzBeUsedWithItsRankAsLevel() {
        RealDuel d = main();
        CardInstance cow = d.monster("Gagaga Cowboy", 0), celt = d.monster("Celtic Guardian", 0);
        CardInstance utopia = extra(d, "Number 39: Utopia", 0);
        assertFalse(tryProcedure(d, 0, utopia, cow, celt), "un Xyz n'a pas de Niveau");
        CardInstance x = scale(d, 0, "Xiangke Magician", LEFT);
        d.activate(0, x, "pend_xiang_rank", cow);
        d.passAll();
        assertFalse(d.offer(0, x, "pend_xiang_rank").isPresent(), "une fois par tour");
        d.e.state().moveCard(x, ZoneType.GRAVEYARD, 0, -1);             // « even if this card leaves the field »
        assertTrue(d.e.xyzOptions(0).stream().anyMatch(o -> o.extraUid() == utopia.uid), "le client surligne le Xyz");
        procedure(d, 0, utopia, cow, celt);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, at(d, utopia));
        assertEquals(ZoneType.OVERLAY, at(d, cow));
    }

    @Test
    void xiangkeRankAsLevelEndsWithTheTurnAndNeedsAFaceUpXyz() {
        RealDuel d = main();
        CardInstance x = scale(d, 0, "Xiangke Magician", LEFT);
        assertFalse(d.offer(0, x, "pend_xiang_rank").isPresent(), "aucun Xyz");
        CardInstance cow = d.monster("Gagaga Cowboy", 0);
        d.monster("Gagaga Cowboy", 1);
        var offer = d.offer(0, x, "pend_xiang_rank").orElseThrow();
        assertEquals(List.of(cow.uid), offer.targetCandidates(), "seulement VOS Xyz");
        d.activate(0, x, "pend_xiang_rank", cow);
        d.passAll();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance celt = d.monster("Celtic Guardian", 0);
        assertFalse(tryProcedure(d, 0, extra(d, "Number 39: Utopia", 0), cow, celt));
    }

    @Test
    void xiangkeNegatesALightEffectMonsterForTheTurnEvenOnTheOpponentsTurn() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance x = d.monster("Xiangke Magician", 0), vailo = d.monster("Maha Vailo", 1),
                elf = d.monster("Mystical Elf", 1), sangan = d.monster("Sangan", 1);
        d.ok(1, new Action.NextPhase());
        d.windowFor(0);
        var offer = d.offer(0, x, "xiang_negate").orElseThrow();
        assertTrue(offer.targetCandidates().contains(vailo.uid));
        assertFalse(offer.targetCandidates().contains(elf.uid), "monstre sans effet");
        assertFalse(offer.targetCandidates().contains(sangan.uid), "pas LUMIÈRE");
        d.activate(0, x, "xiang_negate", vailo);
        d.passAll();
        assertTrue(d.e.isNegated(vailo.uid));
        assertFalse(d.offer(0, x, "xiang_negate").isPresent());
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.e.isNegated(vailo.uid));
    }

    @Test
    void xiangkeNegatesAnEffectAlreadyOnTheChain() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance x = d.monster("Xiangke Magician", 0), faith = d.monster("Magician of Faith", 1, DOWN),
                hole = d.grave("Dark Hole", 1);
        d.ok(1, new Action.FlipSummon(faith.uid));
        for (int i = 0; i < 5 && d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.RespondWindow w; i++)
            d.ok(w.player(), new Action.Pass());
        var t = (com.ygocraft.engine.decision.PendingDecision.PlaceTrigger) d.decision();
        d.ok(1, new Action.Activate(faith.uid, t.trigger().effectKey(), List.of(hole.uid)));
        d.windowFor(0);
        d.activate(0, x, "xiang_negate", faith);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, at(d, hole), "effet Flip annulé");
    }

    @Test
    void xiangshengSetsTheRankToTheLevelUntilTheEndOfTheTurn() {
        RealDuel d = main();
        CardInstance s = scale(d, 0, "Xiangsheng Magician", LEFT), cow = d.monster("Gagaga Cowboy", 0);
        d.monster("Celtic Guardian", 0);
        assertFalse(d.offer(0, s, "pend_sheng_rank").isPresent(), "il faut un monstre de Niveau 5 ou plus");
        CardInstance skull = d.monster("Summoned Skull", 0);
        d.activate(0, s, "pend_sheng_rank", cow, skull);
        d.passAll();
        assertEquals(6, now(d, cow).rank());
        assertEquals(6, d.e.viewFor(1).cards().stream().filter(v -> v.uid() == cow.uid).findFirst().orElseThrow().level(), "vu par l'adversaire");
        assertFalse(d.offer(0, s, "pend_sheng_rank").isPresent());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(4, now(d, cow).rank());
    }

    @Test
    void xiangshengScaleIs4WhileYouControlMoreCards() {
        RealDuel d = main();
        CardInstance s = scale(d, 0, "Xiangsheng Magician", LEFT);
        assertEquals(4, d.e.pendulumScale(s.uid), "1 carte contre 0");
        d.monster("Celtic Guardian", 1);
        assertEquals(8, d.e.pendulumScale(s.uid), "à égalité");
        d.monster("Celtic Guardian", 0);
        assertEquals(4, d.e.pendulumScale(s.uid));
    }

    @Test
    void xiangshengCausesNoDamageToTheOpponentAndCopiesAtk() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance s = d.monster("Xiangsheng Magician", 0), skull = d.monster("Summoned Skull", 0),
                kuriboh = d.monster("Kuriboh", 1), foe = d.monster("Gemini Elf", 1);
        var offer = d.offer(0, s, "sheng_atk").orElseThrow();
        assertEquals(List.of(skull.uid), offer.targetCandidates(), "un AUTRE monstre face recto à vous");
        d.activate(0, s, "sheng_atk", skull);
        d.passAll();
        assertEquals(2500, atk(d, s));
        int lp = d.e.state().player(1).lifePoints();
        attack(d, s, kuriboh);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, at(d, kuriboh));
        assertEquals(lp, d.e.state().player(1).lifePoints(), "aucun dommage de combat à l'adversaire");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(500, atk(d, s), "jusqu'à la fin du tour");
        int mine = d.e.state().player(0).lifePoints();
        attack(d, foe, s);
        run(d);
        assertEquals(mine - 1400, d.e.state().player(0).lifePoints(), "vous prenez vos dommages");
    }

    // ------------------------------------------------------------------ Dracoslayers

    @Test
    void lusterSwapsTheOtherScaleForACopyFromTheDeck() {
        RealDuel d = main();
        CardInstance luster = scale(d, 0, "Luster Pendulum, the Dracoslayer", LEFT);
        assertFalse(d.offer(0, luster, "pend_luster_fetch").isPresent(), "pas d'autre Échelle");
        CardInstance other = scale(d, 0, "Igknight Templar", RIGHT);
        assertFalse(d.offer(0, luster, "pend_luster_fetch").isPresent(), "aucun exemplaire dans le Deck");
        CardInstance copy = d.deck("Igknight Templar", 0);
        d.activate(0, luster, "pend_luster_fetch");
        run(d, copy);
        assertEquals(ZoneType.HAND, at(d, copy));
        assertEquals(ZoneType.EXTRA_DECK, at(d, other), "un Pendule détruit va face recto dans l'Extra Deck");
        assertFalse(d.offer(0, luster, "pend_luster_fetch").isPresent());
    }

    @Test
    void lusterIsOnlyMaterialForDracoslayers() {
        RealDuel d = main();
        CardInstance luster = d.monster("Luster Pendulum, the Dracoslayer", 0), celt = d.monster("Celtic Guardian", 0);
        assertFalse(com.ygocraft.engine.summon.MaterialRules.fusionMaterial(RealDuel.card("Five-Headed Dragon"), luster.data), "pas de Fusion");
        assertTrue(com.ygocraft.engine.summon.MaterialRules.fusionMaterial(RealDuel.card("Five-Headed Dragon"), RealDuel.card("Blue-Eyes White Dragon")));
        assertFalse(tryProcedure(d, 0, extra(d, "Stardust Dragon", 0), luster, celt), "pas de Synchro");
        assertFalse(tryProcedure(d, 0, extra(d, "Number 39: Utopia", 0), luster, celt), "pas de Xyz");
        CardInstance templar = d.monster("Igknight Templar", 0), ignister = extra(d, "Ignister Prominence, the Blasting Dracoslayer", 0);
        assertFalse(tryProcedure(d, 0, ignister, luster, celt), "le non-Syntoniseur doit être un Pendule");
        procedure(d, 0, ignister, luster, templar);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, at(d, ignister));
    }

    @Test
    void ignisterDestroysAPendulumAndShufflesACard() {
        RealDuel d = main();
        CardInstance ig = d.monster("Ignister Prominence, the Blasting Dracoslayer", 0);
        assertFalse(d.offer(0, ig, "ignister_burst").isPresent(), "aucun Pendule");
        CardInstance scale = scale(d, 1, "Igknight Templar", LEFT), celt = d.monster("Celtic Guardian", 1),
                mon = d.monster("Igknight Squire", 1);
        var offer = d.offer(0, ig, "ignister_burst").orElseThrow();
        assertTrue(offer.targetCandidates().containsAll(List.of(scale.uid, mon.uid)));
        assertFalse(offer.targetCandidates().contains(celt.uid));
        d.activate(0, ig, "ignister_burst", scale);
        run(d, celt);
        assertEquals(ZoneType.EXTRA_DECK, at(d, scale));
        assertTrue(inDeck(d, 1, "Celtic Guardian"));
        assertFalse(d.offer(0, ig, "ignister_burst").isPresent());
    }

    @Test
    void ignisterSummonsADracoslayerInDefenseThatCannotBeSynchroMaterial() {
        RealDuel d = main();
        CardInstance ig = d.monster("Ignister Prominence, the Blasting Dracoslayer", 0);
        assertFalse(d.offer(0, ig, "ignister_call").isPresent(), "Deck sans Dracoslayer");
        CardInstance luster = d.deck("Luster Pendulum, the Dracoslayer", 0);
        d.activate(0, ig, "ignister_call");
        run(d, luster);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, luster));
        assertFalse(now(d, luster).position().isAttack());
        CardInstance templar = d.monster("Igknight Templar", 0);
        assertFalse(tryProcedure(d, 0, extra(d, "Ignister Prominence, the Blasting Dracoslayer", 0), now(d, luster), templar));
    }

    // ------------------------------------------------------------------ Igknights

    @Test
    void theSixIgknightScalesBreakBothAndFetchAFireWarrior() {
        for (String name : List.of("Igknight Squire", "Igknight Crusader", "Igknight Templar", "Igknight Paladin",
                "Igknight Margrave", "Igknight Gallant")) {
            RealDuel d = main();
            CardInstance a = scale(d, 0, name, LEFT);
            CardInstance found = d.grave("Igknight Lancer", 0);
            assertFalse(d.offer(0, a, "pend_igknight").isPresent(), name + " : pas d'autre Échelle");
            CardInstance wrong = scale(d, 0, "Stargazer Magician", RIGHT);
            assertFalse(d.offer(0, a, "pend_igknight").isPresent(), name + " : l'autre Échelle doit être Igknight");
            d.e.state().moveCard(wrong, ZoneType.GRAVEYARD, 0, -1);
            CardInstance b = scale(d, 0, "Igknight Templar", RIGHT);
            d.activate(0, a, "pend_igknight");
            run(d, found);
            assertEquals(ZoneType.EXTRA_DECK, at(d, a), name);
            assertEquals(ZoneType.EXTRA_DECK, at(d, b), name);
            assertEquals(ZoneType.HAND, at(d, found), name);
        }
    }

    @Test
    void igknightScaleNeedsAFireWarriorInDeckOrGrave() {
        RealDuel d = main();
        CardInstance a = scale(d, 0, "Igknight Squire", LEFT);
        scale(d, 0, "Igknight Templar", RIGHT);
        assertFalse(d.offer(0, a, "pend_igknight").isPresent());
        d.deck("Igknight Gallant", 0);
        assertTrue(d.offer(0, a, "pend_igknight").isPresent());
    }

    @Test
    void lancerAndChampionComeFromTheHandByDestroyingThreeIgknights() {
        for (String boss : List.of("Igknight Lancer", "Igknight Champion")) {
            RealDuel d = main();
            CardInstance b = d.hand(boss, 0), one = d.monster("Igknight Squire", 0), two = scale(d, 0, "Igknight Templar", LEFT);
            assertFalse(d.offer(0, b, "hand_igknight").isPresent(), boss + " : 2 cartes ne suffisent pas");
            CardInstance three = scale(d, 0, "Igknight Paladin", RIGHT);
            d.activate(0, b, "hand_igknight", one, two, three);
            run(d);
            assertEquals(ZoneType.MONSTER_ZONE, at(d, b), boss);
            for (CardInstance c : List.of(one, two, three)) assertEquals(ZoneType.EXTRA_DECK, at(d, c), boss);
        }
    }

    @Test
    void withAFullMonsterZoneOneOfTheThreeMustBeAMonster() {
        RealDuel d = main();
        CardInstance b = d.hand("Igknight Champion", 0), m = d.monster("Igknight Squire", 0);
        for (int i = 0; i < 4; i++) d.monster("Celtic Guardian", 0);
        CardInstance l = scale(d, 0, "Igknight Templar", LEFT), r = scale(d, 0, "Igknight Paladin", RIGHT);
        d.activate(0, b, "hand_igknight", m, l, r);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, b));
    }

    @Test
    void lancerBouncesAnIgknightAndBottomsASpellOrTrapChampionAMonster() {
        for (String boss : List.of("Igknight Lancer", "Igknight Champion")) {
            boolean lancer = boss.endsWith("Lancer");
            RealDuel d = main();
            CardInstance b = d.monster(boss, 0), friend = d.monster("Igknight Squire", 0);
            CardInstance victim = lancer ? d.setCard("Solemn Judgment", 1) : d.monster("Celtic Guardian", 1);
            CardInstance other = lancer ? d.monster("Celtic Guardian", 1) : d.setCard("Solemn Judgment", 1);
            var offer = d.offer(0, b, "bottom_igknight").orElseThrow();
            assertEquals(List.of(friend.uid), offer.targetCandidates(), "un AUTRE Igknight");
            d.activate(0, b, "bottom_igknight", friend);
            run(d, victim);
            assertEquals(ZoneType.HAND, at(d, friend), boss);
            var deck = d.e.state().player(1).deck();
            assertEquals(victim.data.name(), deck.get(deck.size() - 1).data.name(), "au fond du Deck");
            assertEquals(lancer ? ZoneType.MONSTER_ZONE : ZoneType.SPELL_TRAP_ZONE, at(d, other));
            d.monster("Igknight Templar", 0);
            assertFalse(d.offer(0, b, "bottom_igknight").isPresent(), "une fois par tour");
        }
    }

    @Test
    void ignitionPhoenixBoostsBothSidesAndTradesAnIgknight() {
        RealDuel d = main();
        CardInstance mine = d.monster("Igknight Squire", 0), theirs = d.monster("Igknight Templar", 1), celt = d.monster("Celtic Guardian", 0);
        CardInstance fire = d.hand("Ignition Phoenix", 0);
        d.activate(0, fire);
        d.passAll();
        assertEquals(300, atk(d, mine));
        assertEquals(2000, atk(d, theirs));
        assertEquals(2300, d.e.effectiveDef(now(d, mine)));
        assertEquals(1400, atk(d, celt));
        assertFalse(d.offer(0, fire, "phoenix_search").isPresent(), "aucun Igknight dans le Deck");
        CardInstance card = d.deck("Igknight Burst", 0);
        d.activate(0, fire, "phoenix_search", mine);
        run(d, card);
        assertEquals(ZoneType.EXTRA_DECK, at(d, mine));
        assertEquals(ZoneType.HAND, at(d, card), "toute carte « Igknight », Piège compris");
        d.deck("Igknight Squire", 0);
        d.monster("Igknight Paladin", 0);
        assertFalse(d.offer(0, fire, "phoenix_search").isPresent(), "une fois par tour");
    }

    @Test
    void igknightBurstDestroysUpToThreeAndReturnsAsMany() {
        RealDuel d = main();
        CardInstance burst = d.setCard("Igknight Burst", 0);
        CardInstance a = d.monster("Igknight Squire", 0), b = scale(d, 0, "Igknight Templar", LEFT), c = d.monster("Igknight Paladin", 0);
        CardInstance x = d.monster("Celtic Guardian", 1), y = d.setCard("Solemn Judgment", 1);
        d.activate(0, burst, "activate");
        d.passAll();
        d.activate(0, burst, "burst_strike");
        d.passAll();
        var q = (com.ygocraft.engine.decision.PendingDecision.SelectCards) d.decision();
        assertEquals(2, q.max(), "autant que de cartes adverses");
        assertEquals(1, q.min());
        d.ok(0, new Action.Select(List.of(a.uid, b.uid)));
        run(d, x, y);
        assertEquals(ZoneType.HAND, at(d, x));
        assertEquals(ZoneType.HAND, at(d, y));
        assertEquals(ZoneType.MONSTER_ZONE, at(d, c));
        d.monster("Celtic Guardian", 1);
        assertFalse(d.offer(0, burst, "burst_strike").isPresent(), "une fois par tour");
    }

    @Test
    void igknightBurstOnlyInYourOwnMainPhaseAndRecoversFromTheExtraDeck() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance burst = d.setCard("Igknight Burst", 0);
        d.monster("Igknight Squire", 0);
        d.monster("Celtic Guardian", 1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        CardInstance gone = scale(d, 0, "Igknight Templar", LEFT);
        d.e.state().moveCard(gone, ZoneType.EXTRA_DECK, 0, -1);
        gone.setFaceUp(true);
        d.activate(1, mst, burst);                                    // Burst encore face verso : détruit, envoyé au Cimetière
        run(d, gone);
        assertEquals(ZoneType.GRAVEYARD, at(d, burst));
        assertEquals(ZoneType.HAND, at(d, gone));

        RealDuel o = turn(2);
        CardInstance up = field(o, "Igknight Burst", 0);
        o.monster("Igknight Squire", 0);
        o.monster("Celtic Guardian", 1);
        o.ok(1, new Action.NextPhase());
        assertFalse(o.offer(0, up, "burst_strike").isPresent(), "pas au tour adverse");
    }

    // ------------------------------------------------------------------ Performage Trapeze Magician

    private static CardInstance trapeze(RealDuel d) {
        CardInstance t = extra(d, "Performage Trapeze Magician", 0);
        CardInstance a = d.monster("Breaker the Magical Warrior", 0), b = d.monster("Breaker the Magical Warrior", 0);
        procedure(d, 0, t, a, b);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, at(d, t));
        return t;
    }

    @Test
    void trapezeGivesASecondAttackThenDestroysAtTheEndOfTheBattlePhase() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance t = trapeze(d), skull = d.monster("Summoned Skull", 0);
        d.monster("Gemini Elf", 1);
        var offer = d.offer(0, t, "trapeze_again").orElseThrow();
        assertEquals(List.of(skull.uid), offer.targetCandidates(), "monstre en Attaque du joueur actif, autre que lui");
        d.activate(0, t, "trapeze_again", skull);
        run(d);
        assertEquals(1, now(d, t).overlayUnits().size());
        assertFalse(d.offer(0, t, "trapeze_again").isPresent());
        CardInstance foe = d.e.state().player(1).monsters().getFirst();
        attack(d, skull, foe);
        run(d);
        attack(d, skull, null);
        run(d);
        assertEquals(8000 - 600 - 2500, d.e.state().player(1).lifePoints());
        d.ok(0, new Action.NextPhase());
        run(d);
        assertEquals(ZoneType.GRAVEYARD, at(d, skull), "détruit à la fin de la Battle Phase");
    }

    @Test
    void trapezeTargetsTheTurnPlayerOnTheOpponentsTurnButNotOnTheFirstTurn() {
        RealDuel first = main();
        CardInstance t1 = trapeze(first);
        first.monster("Summoned Skull", 0);
        assertFalse(first.offer(0, t1, "trapeze_again").isPresent(), "aucune Battle Phase au 1er tour");

        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance t = d.monster("Performage Trapeze Magician", 0);
        d.e.state().moveCard(d.hand("Celtic Guardian", 0), ZoneType.OVERLAY, 0, t.uid);
        d.monster("Summoned Skull", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1), set = d.setCard("Solemn Judgment", 0);
        d.activate(1, mst, set);
        d.windowFor(0);
        var offer = d.offer(0, t, "trapeze_again").orElseThrow();
        assertEquals(List.of(foe.uid), offer.targetCandidates());
    }

    @Test
    void trapezeShieldsYouFromDamageUpToItsAtk() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        d.monster("Performage Trapeze Magician", 0);
        CardInstance weak = d.monster("Celtic Guardian", 0), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, weak);
        run(d);
        assertEquals(8000, d.e.state().player(0).lifePoints(), "1100 <= 2500");
        CardInstance spark = d.hand("Hinotama", 1);
        d.ok(1, new Action.NextPhase());
        run(d);
        d.activate(1, spark);
        run(d);
        assertEquals(8000, d.e.state().player(0).lifePoints(), "dommages d'effet aussi");
        assertEquals(8000, d.e.state().player(1).lifePoints());

        RealDuel o = turn(2);
        CardInstance small = o.monster("Performage Trapeze Magician", 0, ATK);
        small.addStatModifier(-1000, 0);
        CardInstance kuri = o.monster("Kuriboh", 0);
        attack(o, o.monster("Summoned Skull", 1), kuri);
        run(o);
        assertEquals(8000 - 2200, o.e.state().player(0).lifePoints(), "2200 > 1500");
    }

    @Test
    void trapezeSummonsAPerformageWhenDestroyed() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance t = d.monster("Performage Trapeze Magician", 0), pal = d.deck("Performage Hat Tricker", 0);
        CardInstance bolt = d.hand("Raigeki", 1);
        d.activate(1, bolt);
        run(d, pal);
        assertEquals(ZoneType.GRAVEYARD, at(d, t));
        assertEquals(ZoneType.MONSTER_ZONE, at(d, pal));

        RealDuel own = main();
        CardInstance t2 = own.monster("Performage Trapeze Magician", 0);
        CardInstance pal2 = own.deck("Performage Hat Tricker", 0), hole = own.hand("Dark Hole", 0);
        own.activate(0, hole);
        run(own, pal2);
        assertEquals(ZoneType.GRAVEYARD, at(own, t2));
        assertEquals(ZoneType.DECK, at(own, pal2), "détruit par VOTRE effet : rien");

        RealDuel b = turn(3);
        CardInstance t3 = b.monster("Performage Trapeze Magician", 0), pal3 = b.deck("Performage Hat Tricker", 0),
                big = b.monster("Lightray Daedalus", 1);
        attack(b, t3, big);
        run(b, pal3);
        assertEquals(ZoneType.MONSTER_ZONE, at(b, pal3), "détruit au combat");
    }
}
