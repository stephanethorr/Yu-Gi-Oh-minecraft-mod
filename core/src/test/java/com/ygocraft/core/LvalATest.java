package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Legacy of the Valiant, lot A. */
class LvalATest {

    private static final List<String> GHOSTS = List.of("Ghostrick Jackfrost", "Ghostrick Mary", "Ghostrick Nekomusume",
            "Ghostrick Skeleton", "Ghostrick Mummy", "Ghostrick Yeti");

    private static RealDuel start(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static CardInstance xyz(RealDuel d, String name, int p, int units) {
        CardInstance x = d.monster(name, p);
        x.markProperlySummoned();
        for (int i = 0; i < units; i++) d.e.state().moveCard(d.hand("Kuriboh", p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    @Test void ghostricksNeedAGhostrickToBeNormalSummonedAndHideOncePerTurn() {
        for (String name : GHOSTS) {
            RealDuel d = start(3);
            assertFalse(tryNormal(d, 0, d.hand(name, 0)), name);
            RealDuel d2 = start(3);
            d2.monster("Ghostrick Stein", 0);
            assertTrue(tryNormal(d2, 0, d2.hand(name, 0)), name);
            RealDuel d3 = start(3);
            CardInstance c = d3.monster(name, 0);
            d3.activate(0, c, "hide");
            d3.settle();
            assertFalse(now(d3, c).isFaceUp(), name);
        }
    }

    @Test void jackfrostTurnsTheDirectAttackerDownAndComesOutSet() {
        RealDuel d = start(2);
        CardInstance frost = d.hand("Ghostrick Jackfrost", 0), foe = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        fire(d, frost);
        d.settle();
        assertFalse(now(d, foe).isFaceUp());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, frost));
        assertFalse(now(d, frost).isFaceUp());
        assertEquals(8000, d.lp(0));
    }

    @Test void jackfrostDoesNotAnswerAnAttackOnAMonster() {
        RealDuel d = start(2);
        CardInstance frost = d.hand("Ghostrick Jackfrost", 0), mine = d.monster("Beaver Warrior", 0),
                foe = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, mine.uid));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, frost));
    }

    @Test void marySummonsASetGhostrickFromTheDeckWhenYouTakeDamage() {
        RealDuel d = start(2);
        CardInstance mary = d.hand("Ghostrick Mary", 0), stein = d.deck("Ghostrick Stein", 0), foe = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        fire(d, mary);
        pick(d, stein);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mary));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, stein));
        assertFalse(now(d, stein).isFaceUp());
    }

    @Test void maryAlsoAnswersEffectDamageButOnlyOncePerTurn() {
        RealDuel d = start(3);
        CardInstance mary = d.hand("Ghostrick Mary", 1), mary2 = d.hand("Ghostrick Mary", 1);
        d.deck("Ghostrick Stein", 1);
        d.deck("Ghostrick Witch", 1);
        CardInstance burn = d.hand("Hinotama", 0), burn2 = d.hand("Hinotama", 0);
        d.activate(0, burn);
        fire(d, mary);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mary));
        d.activate(0, burn2);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, mary2));
    }

    @Test void nekomusumeTurnsALevel4SummonFaceDownOnlyWithAnotherGhostrick() {
        RealDuel d = start(3);
        d.monster("Ghostrick Nekomusume", 1);
        CardInstance alone = d.hand("Beaver Warrior", 0);
        normal(d, 0, alone);
        d.settle();
        assertTrue(now(d, alone).isFaceUp(), "aucun autre Ghostrick");
        RealDuel d2 = start(3);
        d2.monster("Ghostrick Nekomusume", 1);
        d2.monster("Ghostrick Stein", 1);
        CardInstance beaver = d2.hand("Beaver Warrior", 0);
        normal(d2, 0, beaver);
        d2.settle();
        assertFalse(now(d2, beaver).isFaceUp());
    }

    @Test void nekomusumeIgnoresSmallMonsters() {
        RealDuel d = start(3);
        d.monster("Ghostrick Nekomusume", 1);
        d.monster("Ghostrick Stein", 1);
        CardInstance small = d.hand("Kuriboh", 0);
        normal(d, 0, small);
        d.settle();
        assertTrue(now(d, small).isFaceUp());
    }

    @Test void skeletonBanishesFaceDownUpToTheNumberOfGhostricks() {
        RealDuel d = start(3);
        d.monster("Ghostrick Stein", 0);
        CardInstance skel = d.monster("Ghostrick Skeleton", 0, DOWN);
        skel.setTurnPlaced(0);
        int deck = d.e.state().player(1).deck().size(), banished = d.e.state().player(1).banished().size();
        d.ok(0, new Action.FlipSummon(skel.uid));
        d.toTrigger(skel);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(skel.uid, t.trigger().effectKey(), List.of()));
        option(d, 1);
        d.settle();
        assertEquals(deck - 2, d.e.state().player(1).deck().size());
        assertEquals(banished + 2, d.e.state().player(1).banished().size());
        assertTrue(d.e.state().player(1).banished().stream().noneMatch(CardInstance::isFaceUp));
    }

    @Test void mummyGivesOneExtraGhostrickNormalSummonAndOnlyDarkSpecialSummons() {
        RealDuel d = start(3);
        d.monster("Ghostrick Mummy", 0);
        CardInstance a = d.hand("Beaver Warrior", 0), b = d.hand("Ghostrick Stein", 0), c = d.hand("Ghostrick Witch", 0);
        normal(d, 0, a);
        d.settle();
        assertTrue(tryNormal(d, 0, b));
        d.settle();
        assertFalse(tryNormal(d, 0, c), "une seule en plus");
        CardInstance reborn = d.hand("Monster Reborn", 0), light = d.grave("Shining Angel", 0), dark = d.grave("Summoned Skull", 0);
        var a2 = d.offer(0, reborn).orElseThrow();
        assertFalse(a2.targetCandidates().contains(light.uid));
        assertTrue(a2.targetCandidates().contains(dark.uid));
    }

    @Test void yetiProtectsAGhostrickWhenFlipped() {
        RealDuel d = start(3);
        CardInstance stein = d.monster("Ghostrick Stein", 0), yeti = d.monster("Ghostrick Yeti", 0, DOWN);
        yeti.setTurnPlaced(0);
        d.ok(0, new Action.FlipSummon(yeti.uid));
        fire(d, yeti, stein);
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, stein));
        assertEquals(ZoneType.GRAVEYARD, zone(d, yeti));
    }

    @Test void dullahanGainsPerGhostrickHalvesAndRecovers() {
        RealDuel d = start(3);
        CardInstance dull = xyz(d, "Ghostrick Dullahan", 0, 2), skull = d.monster("Summoned Skull", 1),
                stein = d.grave("Ghostrick Stein", 0);
        d.monster("Ghostrick Witch", 0);
        assertEquals(1400, d.atk(dull));
        d.activate(0, dull, "behead", skull);
        d.settle();
        assertEquals(1250, d.atk(skull));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2500, d.atk(skull));
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        fire(d, dull, stein);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, stein));
    }

    @Test void museumStopsOthersAllowsDirectAndFlipsTheDamager() {
        RealDuel d = start(3);
        field(d, "Ghostrick Museum", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0), ghost = d.monster("Ghostrick Stein", 0),
                hidden = d.monster("Summoned Skull", 1, DOWN);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(beaver.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertFalse(d.submit(0, new Action.DeclareAttack(ghost.uid, hidden.uid)).accepted());
        d.ok(0, new Action.DeclareAttack(ghost.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 1600, d.lp(1));
        assertFalse(now(d, ghost).isFaceUp());
    }

    @Test void goRoundSwapsPositionsOnlyOncePerTurnInBattlePhase() {
        RealDuel d = start(3);
        CardInstance round = field(d, "Ghostrick-Go-Round", 0), ghost = d.monster("Ghostrick Stein", 0),
                foeDown = d.monster("Summoned Skull", 1, DOWN);
        assertFalse(d.canUse(0, round), "Main Phase");
        d.toBattle(3);
        d.activate(0, round, "spin#hide", ghost);
        pick(d, foeDown);
        d.settle();
        assertFalse(now(d, ghost).isFaceUp());
        assertTrue(now(d, foeDown).isFaceUp());
        assertFalse(d.canUse(0, round), "un seul des deux effets par tour");
    }

    @Test void goRoundFlipsAGhostrickUpAndSetsAFoe() {
        RealDuel d = start(3);
        CardInstance round = field(d, "Ghostrick-Go-Round", 0), ghost = d.monster("Ghostrick Stein", 0, DOWN),
                foe = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        d.activate(0, round, "spin#show", ghost);
        d.settle();
        assertTrue(now(d, ghost).isFaceUp());
        assertFalse(now(d, foe).isFaceUp());
    }

    @Test void rainbowKuribohEquipsTheAttackerAndStopsTheAttack() {
        RealDuel d = start(2);
        CardInstance kuri = d.hand("Rainbow Kuriboh", 0), foe = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        fire(d, kuri, foe);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, kuri));
        assertEquals(8000, d.lp(0));
    }

    @Test void rainbowKuribohReturnsFromTheGraveAndIsBanished() {
        RealDuel d = start(2);
        CardInstance kuri = d.grave("Rainbow Kuriboh", 0), foe = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        fire(d, kuri);
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 1);
        d.advanceTo(2, Phase.MAIN2);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, kuri));
    }

    @Test void powerToolDrawsWhenEquippedAndStealsAnEquip() {
        RealDuel d = start(3);
        CardInstance tool = d.monster("Power Tool Mecha Dragon", 0), mine = d.monster("Beaver Warrior", 0);
        int hand = d.handSize(0);
        CardInstance axe = d.hand("Axe of Despair", 0);
        d.activate(0, axe, tool);
        d.toTrigger(tool);
        fire(d, tool);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
        CardInstance axe2 = d.equip("Axe of Despair", 0, mine);
        d.activate(0, tool, "fetch", axe2);
        d.settle();
        assertEquals(tool.uid, axe2.equippedToUid());
    }

    @Test void excitonDestroysEverythingElseAndStopsDamage() {
        RealDuel d = start(3);
        CardInstance ex = xyz(d, "Evilswarm Exciton Knight", 0, 2), a = d.monster("Beaver Warrior", 0),
                b = d.monster("Summoned Skull", 1), set = d.setCard("Mirror Force", 1);
        d.hand("Kuriboh", 1);
        d.hand("Kuriboh", 1);
        d.activate(0, ex, "exciton");
        d.settle();
        for (CardInstance c : List.of(a, b, set)) assertEquals(ZoneType.GRAVEYARD, zone(d, c));
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(ex.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000, d.lp(1));
    }

    @Test void excitonNeedsAnOpponentWithMoreCards() {
        RealDuel d = start(3);
        CardInstance ex = xyz(d, "Evilswarm Exciton Knight", 0, 2);
        d.monster("Beaver Warrior", 0);
        d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, ex));
    }

    @Test void obedienceSchooledSummonsThreeNegatedBeastsAndDestroysThem() {
        RealDuel d = start(3);
        CardInstance spell = d.hand("Obedience Schooled", 0);
        List<CardInstance> pups = List.of(d.deck("Nimble Momonga", 0), d.deck("Key Mouse", 0), d.deck("Blade Rabbit", 0));
        d.activate(0, spell);
        d.settle();
        long onField = d.e.state().player(0).monsters().size();
        assertEquals(3, onField);
        CardInstance skull = d.grave("Summoned Skull", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(x -> x.targetCandidates().contains(skull.uid)).orElse(false));
        d.advanceTo(4, Phase.MAIN1);
        for (CardInstance c : pups) assertEquals(ZoneType.GRAVEYARD, zone(d, c), c.data.name());
    }

    @Test void darkrageMillsAfterDamageAndGainsAtkWithAMonster() {
        RealDuel d = start(2);
        CardInstance rage = d.monster("Blackfeather Darkrage Dragon", 0);
        for (int i = 0; i < 5; i++) d.deck("Kuriboh", 0);
        d.monster("Beaver Warrior", 1);
        CardInstance burn = d.hand("Hinotama", 1);
        int grave = d.graveSize(0);
        d.activate(1, burn);
        d.toTrigger(rage);
        fire(d, rage);
        option(d, 2);
        d.settle();
        assertEquals(grave + 3, d.graveSize(0));
        assertEquals(3200, d.atk(rage));
    }

    @Test void ingunarBouncesAllAndTheOpponentCannotRespond() {
        RealDuel d = start(3);
        CardInstance ing = xyz(d, "Fairy Knight Ingunar", 0, 3), a = d.monster("Beaver Warrior", 0),
                b = d.monster("Summoned Skull", 1), trap = d.setCard("Mirror Force", 1), typhoon = d.setCard("Mystical Space Typhoon", 1);
        d.activate(0, ing, "sweep");
        assertFalse(d.canUse(1, typhoon), "aucune réponse adverse");
        d.settle();
        for (CardInstance c : List.of(a, b, trap, typhoon)) assertEquals(ZoneType.HAND, zone(d, c));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ing));
        assertEquals(1, d.e.state().card(ing.uid).overlayUnits().size());
    }

    @Test void monarchsAwakenNegatesAndShieldsATributeSummonedMonster() {
        RealDuel d = start(3);
        CardInstance fodder = d.monster("Beaver Warrior", 0), skull = d.hand("Summoned Skull", 0),
                awaken = d.setCard("The Monarchs Awaken", 0);
        normal(d, 0, skull, fodder);
        d.settle();
        d.activate(0, awaken, skull);
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
    }

    @Test void monarchsAwakenNeedsAnEmptyExtraDeck() {
        RealDuel d = start(3);
        CardInstance fodder = d.monster("Beaver Warrior", 0), skull = d.hand("Summoned Skull", 0),
                awaken = d.setCard("The Monarchs Awaken", 0);
        extra(d, "Ghostrick Dullahan", 0);
        normal(d, 0, skull, fodder);
        d.settle();
        assertFalse(d.canUse(0, awaken));
    }

    @Test void swordsmanDestroysTheAttackedMonsterAtTheFifthEndPhase() {
        RealDuel d = start(3);
        CardInstance sword = d.monster("Swordsman from a Distant Land", 0), foe = d.monster("Summoned Skull", 1, DEF);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(sword.uid, foe.uid));
        d.settle();
        d.advanceTo(7, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "4 End Phases : encore là");
        d.advanceTo(8, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test void darkArtistDefIsHalvedOnlyAgainstLight() {
        for (var attacker : List.of("Shining Angel", "Beaver Warrior")) {
            RealDuel d = start(2);
            CardInstance artist = d.monster("Dark Artist", 0, DEF), foe = d.monster(attacker, 1);
            d.toBattle(2);
            d.ok(1, new Action.DeclareAttack(foe.uid, artist.uid));
            d.settle();
            assertEquals(attacker.equals("Shining Angel") ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, zone(d, artist), attacker);
        }
    }

    @Test void darkStringsPlacesCounters() {
        RealDuel d = start(3);
        CardInstance num = xyz(d, "Number C40: Gimmick Puppet of Dark Strings", 0, 3), foe = d.monster("Summoned Skull", 1);
        d.activate(0, num, "strings");
        d.settle();
        assertTrue(d.e.viewFor(0).markersOf(foe.uid).stream().anyMatch(m -> m.key().equals("shown_string")));
    }

    @Test void humptyDumptySummonsAPuppetFromTheHandOncePerTurn() {
        RealDuel d = start(3);
        CardInstance humpty = d.hand("Gimmick Puppet Humpty Dumpty", 0), other = d.hand("Gimmick Puppet Scissor Arms", 0);
        normal(d, 0, humpty);
        fire(d, humpty);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    @Test void darkStringsDestroysStringedMonstersWhenSpecialSummonedDrawsAndBurns() {
        RealDuel d = start(3);
        CardInstance num = xyz(d, "Number C40: Gimmick Puppet of Dark Strings", 0, 3), foe = d.monster("Summoned Skull", 1),
                safe = d.monster("Beaver Warrior", 0);
        d.activate(0, num, "strings");
        d.settle();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.e.state().moveCard(num, ZoneType.GRAVEYARD, 0, -1);
        int hand = d.handSize(0);
        d.activate(0, reborn, now(d, num));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, safe));
        assertEquals(hand, d.handSize(0), "Reborn parti, une carte piochée");
        assertEquals(8000 - 2500, d.lp(1));
    }

    @Test void monarchsAwakenReallyNegatesTheMonster() {
        RealDuel d = start(3);
        CardInstance a = d.monster("Beaver Warrior", 0),
                tyrant = d.hand("Mobius the Frost Monarch", 0), awaken = d.setCard("The Monarchs Awaken", 0);
        normal(d, 0, tyrant, a);
        d.settle();
        d.activate(0, awaken, tyrant);
        d.settle();
        CardInstance moon = d.hand("Book of Moon", 0);
        d.activate(0, moon, tyrant);
        d.settle();
        assertTrue(now(d, tyrant).isFaceUp(), "insensible à Book of Moon");
    }

    @Test void nekomusumeAlsoAnswersASpecialSummon() {
        RealDuel d = start(3);
        d.monster("Ghostrick Nekomusume", 1);
        d.monster("Ghostrick Stein", 1);
        CardInstance skull = d.grave("Summoned Skull", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, skull);
        d.settle();
        assertFalse(now(d, skull).isFaceUp());
    }

    @Test void dullahanIsXyzSummonedWithTwoLevel1Monsters() {
        RealDuel d = start(3);
        CardInstance dull = extra(d, "Ghostrick Dullahan", 0), a = d.monster("Kuriboh", 0), b = d.monster("Kuriboh", 0);
        procedure(d, 0, dull, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dull));
    }
}
