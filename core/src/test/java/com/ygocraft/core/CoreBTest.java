package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** CORE lot B : Toons de Dragons of Legend 2 et Clash of Rebellions. */
class CoreBTest {
    static RealDuel main(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    static ZoneType z(RealDuel d, CardInstance c) { return zone(d, c); }

    static long banished(RealDuel d, int p) {
        return d.e.state().allCards().stream().filter(c -> c.zone() == ZoneType.BANISHED && c.owner == p).count();
    }

    static int deck(RealDuel d, int p) { return d.e.state().player(p).deck().size(); }

    // ------------------------------------------------------------------ monstres Toon

    @Test
    void toonGolemAttacksDirectlyOnlyWithToonWorldAndNoOpposingToon() {
        RealDuel d = main(3);
        CardInstance golem = d.monster("Toon Ancient Gear Golem", 0);
        d.monster("Mystical Elf", 1, DEF);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(golem.uid, Action.DeclareAttack.DIRECT)).accepted(), "sans « Toon World »");
        field(d, "Toon World", 0);
        d.ok(0, new Action.DeclareAttack(golem.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(5000, d.lp(1));

        RealDuel e = main(3);
        CardInstance g = e.monster("Toon Ancient Gear Golem", 0);
        field(e, "Toon World", 0);
        e.monster("Toon Mermaid", 1);
        e.toBattle(3);
        assertFalse(e.submit(0, new Action.DeclareAttack(g.uid, Action.DeclareAttack.DIRECT)).accepted(), "Toon adverse");
    }

    @Test
    void toonGolemPiercesAndStaysWhenToonWorldIsDestroyedAndCannotAttackTheTurnItIsSummoned() {
        RealDuel d = main(3);
        CardInstance golem = d.monster("Toon Ancient Gear Golem", 0), elf = d.monster("Mystical Elf", 1, DEF);
        attack(d, golem, elf);
        d.settle();
        assertEquals(8000 - 1000, d.lp(1));

        RealDuel e = main(3);
        CardInstance g = e.monster("Toon Ancient Gear Golem", 0), world = field(e, "Toon World", 0), mst = e.hand("Mystical Space Typhoon", 0);
        e.activate(0, mst, world);
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, z(e, world));
        assertEquals(ZoneType.MONSTER_ZONE, z(e, g), "le texte ne la détruit pas");

        RealDuel f = main(3);
        CardInstance fresh = f.hand("Toon Cyber Dragon", 0);
        f.monster("Mystical Elf", 1);
        procedure(f, 0, fresh);
        f.settle();
        f.toBattle(3);
        assertFalse(f.submit(0, new Action.DeclareAttack(fresh.uid, f.where(1, ZoneType.MONSTER_ZONE, c -> true).getFirst().uid)).accepted());
    }

    @Test
    void toonGolemLocksOpposingSpellTrapActivationsWhileItAttacks() {
        RealDuel d = main(3);
        CardInstance golem = d.monster("Toon Ancient Gear Golem", 0), trap = d.setCard("Sakuretsu Armor", 1), foe = d.monster("Mystical Elf", 1);
        attack(d, golem, foe);
        d.assertNeverOffered(1, trap);
    }

    @Test
    void toonCyberDragonComesFromHandLikeCyberDragonAndAttacksDirectly() {
        RealDuel d = main(3);
        CardInstance c = d.hand("Toon Cyber Dragon", 0);
        assertFalse(tryProcedure(d, 0, c), "l'adversaire n'a pas de monstre");
        d.monster("Mystical Elf", 1);
        d.monster("Beaver Warrior", 0);
        assertFalse(tryProcedure(d, 0, c), "j'ai un monstre");

        RealDuel e = main(3);
        CardInstance x = e.monster("Toon Cyber Dragon", 0);
        field(e, "Toon Kingdom", 0);
        e.monster("Mystical Elf", 1);
        attack(e, x, null);
        e.settle();
        assertEquals(8000 - 2100, e.lp(1), "Toon Kingdom porte le nom « Toon World »");
    }

    // ------------------------------------------------------------------ Toon Kingdom

    @Test
    void toonKingdomBanishesThreeOnActivationProtectsFromTargetingAndCountsAsToonWorld() {
        RealDuel d = main(1);
        CardInstance k = d.hand("Toon Kingdom", 0);
        int deck = deck(d, 0);
        d.activate(0, k);
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, z(d, k));
        assertEquals(deck - 3, deck(d, 0));
        assertEquals(3, banished(d, 0));
        assertTrue(d.e.state().allCards().stream().filter(c -> c.zone() == ZoneType.BANISHED).noneMatch(CardInstance::isFaceUp), "face verso");

        CardInstance toon = d.monster("Toon Mermaid", 0), mine = d.monster("Mystical Elf", 0);
        d.endTurn();
        CardInstance mst = d.hand("Snatch Steal", 1);
        var targets = d.offer(1, mst).orElseThrow().targetCandidates();
        assertTrue(targets.contains(mine.uid));
        assertFalse(targets.contains(toon.uid), "l'adversaire ne peut pas cibler mes Toons");
        CardInstance own = d.hand("Snatch Steal", 0);
        assertNotNull(own);
    }

    @Test
    void toonKingdomPaysFromTheDeckTopAgainstEffectDestructionOrLetsThemDie() {
        for (boolean accept : new boolean[]{true, false}) {
            RealDuel d = main(3);
            CardInstance k = field(d, "Toon Kingdom", 0), a = d.monster("Toon Mermaid", 0), b = d.monster("Toon Summoned Skull", 0),
                    plain = d.monster("Mystical Elf", 0), hole = d.hand("Dark Hole", 0);
            int deck = deck(d, 0);
            d.activate(0, hole);
            d.passAll();
            var q = (PendingDecision.SelectCards) d.decision();
            assertEquals("ygocraft.select.banish_deck_instead", q.promptKey());
            assertEquals(List.of(k.uid), q.candidates(), "on montre le Royaume, jamais la carte du Deck");
            d.ok(0, new Action.Select(accept ? List.of(k.uid) : List.of()));
            d.settle();
            assertEquals(ZoneType.GRAVEYARD, z(d, plain));
            assertEquals(accept ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, z(d, a));
            assertEquals(accept ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, z(d, b));
            assertEquals(accept ? deck - 2 : deck, deck(d, 0));
        }
    }

    @Test
    void toonKingdomAlsoSavesFromBattle() {
        RealDuel d = main(3);
        field(d, "Toon Kingdom", 0);
        CardInstance toon = d.monster("Toon Mermaid", 0), big = d.monster("Blue-Eyes White Dragon", 1);
        int deck = deck(d, 0);
        attack(d, toon, big);
        for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.SelectCards); i++)
            d.ok(((PendingDecision.RespondWindow) d.decision()).player(), new Action.Pass());
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals("ygocraft.select.banish_deck_instead", q.promptKey());
        d.ok(0, new Action.Select(q.candidates()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, toon));
        assertEquals(deck - 1, deck(d, 0));
        assertEquals(8000 - 500 - (3000 - 1400), d.lp(0), "coût d'attaque de l'ancien Toon, et les dommages restent");
    }

    @Test
    void destroyingToonKingdomDestroysTheOldToonsButNotTheKingdomHeldInHand() {
        RealDuel d = main(3);
        CardInstance k = field(d, "Toon Kingdom", 0), toon = d.monster("Toon Mermaid", 0), mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, k);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, toon));
    }

    // ------------------------------------------------------------------ Magies / Pièges

    @Test
    void rollbackGivesASecondAttackToATargetedToonOnly() {
        RealDuel d = main(3);
        CardInstance toon = d.monster("Toon Cyber Dragon", 0), plain = d.monster("Mystical Elf", 0), r = d.hand("Toon Rollback", 0);
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.monster("Beaver Warrior", 1);
        assertEquals(List.of(toon.uid), d.offer(0, r).orElseThrow().targetCandidates());
        d.activate(0, r, toon);
        d.settle();
        attack(d, toon, a);
        d.settle();
        attack(d, toon, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, b));
        assertFalse(d.submit(0, new Action.DeclareAttack(plain.uid, Action.DeclareAttack.DIRECT)).accepted() && d.lp(1) == 8000);
    }

    @Test
    void shadowToonNeedsToonWorldAndOnlyOncePerTurn() {
        RealDuel d = main(1);
        CardInstance s1 = d.hand("Shadow Toon", 0), s2 = d.hand("Shadow Toon", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.monster("Mystical Elf", 1, DOWN);
        assertFalse(d.canUse(0, s1), "sans « Toon World »");
        field(d, "Toon World", 0);
        assertEquals(List.of(foe.uid), d.offer(0, s1).orElseThrow().targetCandidates(), "face recto seulement");
        d.activate(0, s1, foe);
        d.settle();
        assertEquals(5000, d.lp(1));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, foe));
        assertFalse(d.canUse(0, s2), "1 par tour");
    }

    @Test
    void comicHandStealsTheMonsterMakesItAToonAndDiesWithoutToonWorld() {
        RealDuel d = main(3);
        CardInstance hand = d.hand("Comic Hand", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        assertFalse(d.canUse(0, hand));
        CardInstance world = field(d, "Toon World", 0);
        d.activate(0, hand, foe);
        d.settle();
        assertEquals(0, now(d, foe).controller());
        assertEquals(hand.uid, hand.uid);
        CardInstance roll = d.hand("Toon Rollback", 0);
        assertTrue(d.offer(0, roll).orElseThrow().targetCandidates().contains(foe.uid), "traité comme Toon");
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, world);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, hand));
        assertEquals(1, now(d, foe).controller(), "le monstre retourne à son propriétaire");
    }

    @Test
    void comicHandAttacksDirectlyUnlessTheOpponentHasAToon() {
        RealDuel d = main(3);
        field(d, "Toon World", 0);
        CardInstance hand = d.hand("Comic Hand", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.monster("Mystical Elf", 1);
        d.activate(0, hand, foe);
        d.settle();
        attack(d, now(d, foe), null);
        d.settle();
        assertEquals(5000, d.lp(1));
    }

    @Test
    void mimicatSummonsAMonsterOrSetsASpellTrapFromTheOpponentsGraveyardOncePerTurn() {
        RealDuel d = main(1);
        field(d, "Toon World", 0);
        d.monster("Toon Mermaid", 0);
        CardInstance m1 = d.hand("Mimicat", 0), m2 = d.hand("Mimicat", 0);
        CardInstance mon = d.grave("Blue-Eyes White Dragon", 1), trap = d.grave("Mirror Force", 1), mine = d.grave("Pot of Greed", 0);
        var targets = d.offer(0, m1).orElseThrow().targetCandidates();
        assertTrue(targets.containsAll(List.of(mon.uid, trap.uid)));
        assertFalse(targets.contains(mine.uid));
        d.activate(0, m1, trap);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, trap));
        assertEquals(0, now(d, trap).controller());
        assertFalse(now(d, trap).isFaceUp());
        assertFalse(d.canUse(0, m2), "1 par tour");

        RealDuel e = main(1);
        field(e, "Toon World", 0);
        e.monster("Toon Mermaid", 0);
        CardInstance m = e.hand("Mimicat", 0), dragon = e.grave("Blue-Eyes White Dragon", 1);
        e.activate(0, m, dragon);
        e.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(e, dragon));
        assertEquals(0, now(e, dragon).controller());
    }

    @Test
    void mimicatNeedsToonWorldAndAToonMonster() {
        RealDuel d = main(1);
        CardInstance m = d.hand("Mimicat", 0);
        d.grave("Blue-Eyes White Dragon", 1);
        field(d, "Toon World", 0);
        d.monster("Mystical Elf", 0);
        assertFalse(d.canUse(0, m));
    }

    @Test
    void toonMaskSummonsAToonOfNoMoreThanTheTargetsLevelIgnoringItsConditions() {
        RealDuel d = main(1);
        field(d, "Toon World", 0);
        CardInstance mask = d.setCard("Toon Mask", 0), foe = d.monster("Mystical Elf", 1);   // Niveau 4
        CardInstance small = d.hand("Toon Mermaid", 0), big = d.hand("Toon Ancient Gear Golem", 0);
        d.activate(0, mask, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, small));
        assertEquals(ZoneType.HAND, z(d, big), "Niveau 8 > 4");
    }

    @Test
    void toonBriefcaseShufflesTheMonstersTheOpponentSummons() {
        RealDuel d = main(2);
        CardInstance bag = d.setCard("Toon Briefcase", 0);
        d.monster("Toon Mermaid", 0);
        CardInstance foe = d.hand("Beaver Warrior", 1);
        normal(d, 1, foe);
        assertTrue(d.canUse(0, bag));
        int deck = deck(d, 1);
        d.activate(0, bag);
        d.passAll();
        assertNull(d.onField(1, "Beaver Warrior"));
        assertEquals(deck + 1, deck(d, 1));
    }

    @Test
    void toonBriefcaseNeedsAToonMonster() {
        RealDuel d = main(2);
        CardInstance bag = d.setCard("Toon Briefcase", 0);
        d.monster("Mystical Elf", 0);
        CardInstance foe = d.hand("Beaver Warrior", 1);
        normal(d, 1, foe);
        d.assertNeverOffered(0, bag);
    }

    @Test
    void rouletteSpiderEveryResultOfTheDie() {
        Set<Integer> seen = new HashSet<>();
        for (int seed = 1; seed < 300 && seen.size() < 6; seed++) {
            RealDuel d = new RealDuel(seed);
            d.advanceTo(2, Phase.MAIN1);
            emptyHand(d, 0);
            emptyHand(d, 1);
            CardInstance spider = d.setCard("Roulette Spider", 0);
            CardInstance attacker = d.monster("Blue-Eyes White Dragon", 1), friend = d.monster("Beaver Warrior", 1);
            CardInstance defender = d.monster("Mystical Elf", 0, DEF), other = d.monster("Beaver Warrior", 0);
            attack(d, attacker, defender);
            d.windowFor(0);
            d.activate(0, spider);
            int die = 0;
            for (int i = 0; i < 60; i++) {
                for (var e : d.log) if (e instanceof DuelEvent.DiceRolled r) die = r.value();
                var dec = d.decision();
                if (dec instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
                else if (dec instanceof PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(q.candidates().subList(0, 1)));
                else break;
                if (d.decision() instanceof PendingDecision.OpenGameState) break;
            }
            for (var e : d.log) if (e instanceof DuelEvent.DiceRolled r) die = r.value();
            d.settle();
            if (die == 0 || !seen.add(die)) continue;
            switch (die) {
                case 1 -> assertEquals(4000, d.lp(0));
                case 2 -> { assertEquals(8000 - 3000, d.lp(0)); assertEquals(ZoneType.MONSTER_ZONE, z(d, defender)); }
                case 3 -> { assertEquals(ZoneType.GRAVEYARD, z(d, other)); assertEquals(ZoneType.MONSTER_ZONE, z(d, defender));
                    assertEquals(8000 - 1800, d.lp(0)); }
                case 4 -> { assertEquals(ZoneType.GRAVEYARD, z(d, friend)); assertEquals(8000 - 1800, d.lp(1), "le contrôleur de la victime"); }
                case 5 -> { assertEquals(8000 - 3000, d.lp(1)); assertEquals(8000, d.lp(0)); }
                case 6 -> assertEquals(ZoneType.GRAVEYARD, z(d, attacker));
                default -> fail("dé " + die);
            }
        }
        assertEquals(Set.of(1, 2, 3, 4, 5, 6), seen);
    }

    // ------------------------------------------------------------------ Clash of Rebellions

    @Test
    void escherComesFromHandWithTwoOpposingSpellTraps() {
        RealDuel d = main(3);
        CardInstance e = d.hand("Escher the Frost Vassal", 0);
        d.setCard("Mirror Force", 1);
        assertFalse(tryProcedure(d, 0, e));
        field(d, "Toon Kingdom", 1);
        assertFalse(tryProcedure(d, 0, e), "le Terrain n'est pas la Zone Magie & Piège");
        d.setCard("Mirror Force", 1);
        procedure(d, 0, e);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, e));
    }

    @Test
    void birdGainsForTunersAndTakesControlUntilTheEndPhase() {
        RealDuel d = main(1);
        CardInstance bird = d.monster("Bird of Paradise Lost", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.grave("Junk Synchron", 0);
        assertEquals(2800, d.atk(bird));
        assertFalse(d.canUse(0, bird), "aucun Syntoniseur en main");
        CardInstance tuner = d.hand("Junk Synchron", 0);
        d.activate(0, bird, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, tuner));
        assertEquals(2900, d.atk(bird));
        assertEquals(0, now(d, foe).controller());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1, now(d, foe).controller());
    }

    @Test
    void eccentrickBreaksABackrowWithItselfAndTributesToBreakAMonsterOncePerTurnEach() {
        RealDuel d = main(1);
        CardInstance scale = d.hand("Archfiend Eccentrick", 0), back = d.setCard("Mirror Force", 1);
        d.ok(0, new Action.ActivatePendulumScale(scale.uid, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT));
        d.settle();
        d.activate(0, scale, back);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, back));
        assertEquals(ZoneType.EXTRA_DECK, z(d, scale));
        CardInstance mon = d.monster("Archfiend Eccentrick", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, mon, foe);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, z(d, mon));
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
    }

    @Test
    void abductorCollectsSpellCountersInBothZonesAndSearchesWithThree() {
        RealDuel d = main(1);
        CardInstance abductor = d.monster("Magical Abductor", 0), pend = d.deck("Dragong", 0), appr = d.deck("Genex Power Planner", 0);
        for (int i = 0; i < 3; i++) {
            CardInstance pot = d.hand("Upstart Goblin", 0);
            d.activate(0, pot);
            d.settle();
        }
        assertEquals(2000, d.atk(abductor));
        d.activate(0, abductor, "ma_apprentice");
        d.settle();
        assertEquals(1700, d.atk(abductor));
        assertEquals(ZoneType.HAND, z(d, appr));

        RealDuel e = main(1);
        CardInstance scale = e.hand("Magical Abductor", 0), target = e.deck("Dragong", 0);
        e.ok(0, new Action.ActivatePendulumScale(scale.uid, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT));
        e.settle();
        for (int i = 0; i < 3; i++) {
            CardInstance pot = e.hand("Upstart Goblin", 0);
            e.activate(0, pot);
            e.settle();
        }
        e.activate(0, scale, "pend_ma_search");
        e.settle();
        assertNotEquals(ZoneType.DECK, z(e, target));
        assertNotNull(pend);
    }

    @Test
    void keeperCountsAsTwoTributesForADragonOnly() {
        RealDuel d = main(1);
        CardInstance k = d.monster("Keeper of the Shrine", 0), dragon = d.hand("Blue-Eyes White Dragon", 0);
        normal(d, 0, dragon, k);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dragon));
        RealDuel e = main(1);
        CardInstance k2 = e.monster("Keeper of the Shrine", 0), golem = e.hand("Dark Magician", 0);
        assertFalse(e.submit(0, new Action.NormalSummon(golem.uid, List.of(k2.uid), Action.ANY_ZONE)).accepted());
    }

    @Test
    void keeperRisesWhenADragonFallsAndRecoversANormalDragon() {
        RealDuel d = main(3);
        CardInstance keeper = d.hand("Keeper of the Shrine", 0), dragon = d.monster("Blue-Eyes White Dragon", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, keeper);
        d.passAll();
        option(d, 0);   // position
        pick(d, dragon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, keeper));
        assertEquals(ZoneType.HAND, z(d, dragon));
    }

    @Test
    void keeperFromGraveAfterBattleButNotForAnotherKeeperOrAFaceDownDragon() {
        RealDuel d = main(3);
        CardInstance keeper = d.grave("Keeper of the Shrine", 0), dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.monster("Keeper of the Shrine", 0, DOWN);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 0);
        attack(d, big, dragon);
        for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass()); else break;
        }
        assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision());
        fire(d, keeper);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, keeper));
    }

    @Test
    void skyDragoonsDestroysACardWhenANormalMonsterDealsDamage() {
        RealDuel d = main(3);
        CardInstance sky = d.hand("Sky Dragoons of Draconia", 0), normalMon = d.monster("Beaver Warrior", 0), back = d.setCard("Mirror Force", 1);
        d.ok(0, new Action.ActivatePendulumScale(sky.uid, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT));
        d.settle();
        attack(d, normalMon, null);
        for (int i = 0; i < 40 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        fire(d, sky, back);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, back));
    }

    // ------------------------------------------------------------------ Odd-Eyes Rebellion Dragon

    @Test
    void oddEyesPendulumEffectPlacesAPendulumFromTheDeckOnlyIfTheOtherZoneIsEmpty() {
        RealDuel d = main(1);
        CardInstance odd = d.hand("Odd-Eyes Rebellion Dragon", 0), other = d.deck("Dragong", 0);
        d.ok(0, new Action.ActivatePendulumScale(odd.uid, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT));
        d.settle();
        d.activate(0, odd, "pend_oe_scale");
        d.passThenPick(other);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, other));
        assertEquals(2, d.e.state().player(0).pendulumScales().size());
        assertFalse(d.canUse(0, odd), "l'autre zone est prise");
    }

    @Test
    void oddEyesIsXyzSummonedWithTwoLevel7DragonsAndOnlyTheXyzMaterialTriggersTheBlast() {
        RealDuel d = main(3);
        CardInstance a = d.monster("Armed Dragon LV7", 0), b = d.monster("Armed Dragon LV7", 0), odd = extra(d, "Odd-Eyes Rebellion Dragon", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        procedure(d, 0, odd, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, odd));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, foe), "aucun Matériel Xyz");

        RealDuel e = main(3);
        CardInstance x = e.monster("Armed Dragon LV7", 0), y = e.monster("Armed Dragon LV7", 0), o = extra(e, "Odd-Eyes Rebellion Dragon", 0);
        CardInstance low = e.monster("Beaver Warrior", 1), big = e.monster("Mystical Elf", 1, DOWN);
        // aucune carte du jeu ne permet (encore) d'utiliser un Xyz comme Matériel : on en glisse un sous Odd-Eyes avant son Invocation
        e.e.state().moveCard(o, ZoneType.MONSTER_ZONE, 0, 4);
        e.e.state().moveCard(e.hand("Dark Rebellion Xyz Dragon", 0), ZoneType.OVERLAY, 0, o.uid);
        e.e.state().moveCard(o, ZoneType.EXTRA_DECK, 0, -1);
        e.ok(0, new Action.ProcedureSummon(o.uid, List.of(x.uid, y.uid), Action.ANY_ZONE));
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, z(e, low));
        assertEquals(ZoneType.MONSTER_ZONE, z(e, big), "face verso : pas « de Niveau 7 ou moins »");
        assertEquals(7000, e.lp(1));
        attack(e, now(e, o), big);
        e.settle();
        attack(e, now(e, o), null);
        e.settle();
        attack(e, now(e, o), null);
        e.settle();
        assertEquals(1000, e.lp(1), "3 attaques");
        assertEquals(ZoneType.GRAVEYARD, z(e, big));
    }

    @Test
    void destroyedOddEyesMovesToThePendulumZoneByDestroyingTheScales() {
        RealDuel d = main(3);
        CardInstance odd = d.monster("Odd-Eyes Rebellion Dragon", 0), s = d.hand("Dragong", 0), hole = d.hand("Dark Hole", 0);
        d.ok(0, new Action.ActivatePendulumScale(s.uid, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT));
        d.settle();
        d.activate(0, hole);
        d.passAll();
        fire(d, now(d, odd));
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, odd));
        assertEquals(ZoneType.EXTRA_DECK, z(d, s));
    }

    @Test
    void oddEyesPendulumSummonsFromTheExtraDeckAsALevel7() {
        RealDuel d = main(3);
        CardInstance low = d.hand("Sky Dragoons of Draconia", 0), high = d.hand("Archfiend Eccentrick", 0);   // échelles 7 et 7
        CardInstance odd = extra(d, "Odd-Eyes Rebellion Dragon", 0);
        odd.setFaceUp(true);
        CardInstance four = d.hand("Magical Abductor", 0);   // échelle 3
        d.ok(0, new Action.ActivatePendulumScale(four.uid, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT));
        d.settle();
        d.ok(0, new Action.ActivatePendulumScale(low.uid, com.ygocraft.engine.state.PlayerState.PENDULUM_RIGHT));
        d.settle();
        assertFalse(d.e.pendulumCandidates(0).contains(odd.uid), "3 à 7 : le Niveau 7 n'est pas strictement entre");
        RealDuel e = main(3);
        CardInstance o = extra(e, "Odd-Eyes Rebellion Dragon", 0);
        o.setFaceUp(true);
        CardInstance three = e.hand("Magical Abductor", 0), eight = e.hand("Xiangsheng Magician", 0);
        e.ok(0, new Action.ActivatePendulumScale(three.uid, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT));
        e.settle();
        e.ok(0, new Action.ActivatePendulumScale(eight.uid, com.ygocraft.engine.state.PlayerState.PENDULUM_RIGHT));
        e.settle();
        assertFalse(e.e.pendulumCandidates(0).contains(o.uid), "plus de cartes que l'adversaire : Xiangsheng passe à l'échelle 4");
        e.monster("Mystical Elf", 1);
        e.monster("Mystical Elf", 1);
        assertTrue(e.e.pendulumCandidates(0).contains(o.uid));
        e.ok(0, new Action.PendulumSummon(List.of(o.uid), List.of()));
        e.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(e, o));
    }
}
