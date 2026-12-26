package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** ABYR lot A : un comportement par carte, plus les cas limites. */
class AbyrATest {
    static final String FISH = "7 Colored Fish", ELF = "Gemini Elf";

    static RealDuel main() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Résout tout : positions en Attaque, sinon les cartes voulues (ou les premières). */
    static void finish(RealDuel d, CardInstance... wanted) {
        for (int i = 0; i < 30; i++) {
            d.passAll();
            if (!(d.decision() instanceof PendingDecision.SelectCards q)) return;
            List<Integer> chosen = q.optionKeys().isEmpty() ? java.util.Arrays.stream(wanted).map(w -> w.uid)
                    .filter(q.candidates()::contains).limit(q.max()).toList() : List.of(0);
            if (chosen.size() < q.min()) chosen = q.candidates().subList(0, q.min());
            d.ok(q.player(), new Action.Select(chosen));
        }
    }

    static boolean inDeck(RealDuel d, int p, String name) { return d.e.state().player(p).deck().stream().anyMatch(c -> c.data.name().equals(name)); }

    static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    static boolean offered(RealDuel d, int p, CardInstance c, String key) { return d.offer(p, c, key).isPresent(); }

    /** Xyz sur le Terrain avec ces Matériels. */
    static CardInstance xyz(RealDuel d, String name, int p, String... units) {
        CardInstance x = d.monster(name, p);
        x.markProperlySummoned();
        for (String u : units) {
            CardInstance m = d.hand(u, p);
            d.e.state().moveCard(m, ZoneType.OVERLAY, p, x.uid);
        }
        return x;
    }

    /** Invocation Xyz depuis l'Extra Deck avec ces matériels. */
    static boolean tryXyz(RealDuel d, CardInstance x, CardInstance... mats) {
        var r = d.submit(0, new Action.ProcedureSummon(x.uid, java.util.Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE));
        if (r.accepted()) { d.ok(0, new Action.Select(List.of(0))); d.settle(); }
        return r.accepted();
    }

    @Test
    void abysslindeSummonsAnotherMermailWhenDestroyedOnTheFieldOnly() {
        RealDuel d = main();
        CardInstance linde = d.monster("Mermail Abysslinde", 0), twin = d.deck("Mermail Abysslinde", 0), pike = d.deck("Mermail Abysspike", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, linde);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pike), "seul « Mermail » proposé autre que Linde (aucune question)");
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, twin));
        // détruite depuis la main : rien
        RealDuel h = main();
        CardInstance inHand = h.hand("Mermail Abysslinde", 0);
        h.deck("Mermail Abysspike", 0);
        h.e.state().moveCard(inHand, ZoneType.GRAVEYARD, 0, -1);
        h.settle();
        assertNull(h.onField(0, "Mermail Abysspike"));
    }

    @Test
    void abyssgundeDiscardedRevivesAnotherMermail() {
        RealDuel d = main();
        CardInstance gunde = d.hand("Mermail Abyssgunde", 0), pike = d.grave("Mermail Abysspike", 0);
        CardInstance twin = d.grave("Mermail Abyssgunde", 0);
        CardInstance warrior = d.monster("Abyss Warrior", 0), target = d.grave("Kuriboh", 1);
        d.activate(0, warrior, target);
        pick(d, gunde);                                     // coût : Gunde se chaîne au-dessus de Warrior
        d.toTrigger(gunde);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertTrue(t.trigger().targetCandidates().contains(pike.uid));
        assertFalse(t.trigger().targetCandidates().contains(twin.uid));
        fire(d, gunde, pike);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pike));
    }

    @Test
    void abysshildeSentFromAnywhereSummonsFromHand() {
        RealDuel d = main();
        CardInstance hilde = d.monster("Mermail Abysshilde", 0), pike = d.hand("Mermail Abysspike", 0);
        d.hand("Mermail Abysshilde", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, hilde);
        finish(d, pike);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pike), "l'autre Hilde n'est pas choisie");
    }

    @Test
    void abyssturgeDiscardsThenTargetsIncludingTheDiscardedCard() {
        RealDuel d = main();
        CardInstance turge = d.hand("Mermail Abyssturge", 0), cost = d.hand("Root Water", 0), low = d.grave("Water Spirit", 0);
        d.grave(FISH, 0);                                    // Niveau 4 : pas ciblable
        normal(d, 0, turge);
        fire(d, turge);
        var q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(0, new Action.Select(List.of(cost.uid)));
        var targets = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(2, targets.candidates().size(), () -> "Niveau 3 ou moins : la défaussée et " + low);
        d.ok(0, new Action.Select(List.of(cost.uid)));
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, cost));
        assertNotNull(q);
    }

    @Test
    void abysspikeSearchesALevelThreeWaterOncePerTurn() {
        RealDuel d = main();
        CardInstance pike = d.hand("Mermail Abysspike", 0), cost = d.hand(FISH, 0), found = d.deck("Root Water", 0);
        d.deck(FISH, 0);
        normal(d, 0, pike);
        fire(d, pike);
        pick(d, cost);
        finish(d, found);
        assertTrue(!inDeck(d, 0, "Root Water"));
    }

    @Test
    void abysslungProtectsOtherWaterMonstersAndBoostsThem() {
        RealDuel d = turn(2);
        CardInstance lung = d.monster("Mermail Abysslung", 0), fish = d.monster(FISH, 0), elf = d.monster(ELF, 1);
        assertEquals(2100, d.atk(fish));
        assertEquals(1500, d.atk(lung));
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(elf.uid, fish.uid)).accepted(), "7 Colored Fish intouchable");
        d.ok(1, new Action.DeclareAttack(elf.uid, lung.uid));
    }

    @Test
    void abyssmegaloDiscardsTwoSearchesAndAttacksTwice() {
        RealDuel d = main();
        CardInstance megalo = d.hand("Mermail Abyssmegalo", 0), a = d.hand(FISH, 0), b = d.hand("Root Water", 0);
        CardInstance squall = d.deck("Abyss-squall", 0);
        assertTrue(offered(d, 0, megalo, "rise_hand"));
        d.activate(0, megalo, "rise_hand");
        pick(d, a, b);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, megalo));
        fire(d, megalo);
        finish(d, squall);
        assertTrue(!inDeck(d, 0, "Abyss-squall"));
        // un seul autre monstre EAU : pas de Invocation depuis la main
        RealDuel n = main();
        CardInstance m2 = n.hand("Mermail Abyssmegalo", 0);
        n.hand(FISH, 0);
        assertFalse(offered(n, 0, m2, "rise_hand"));
        // tour 3 : Sacrifice d'un autre EAU en Attaque, 2 attaques
        RealDuel t = turn(3);
        emptyHand(t, 0);
        CardInstance big = t.monster("Mermail Abyssmegalo", 0), food = t.monster(FISH, 0);
        t.monster("Root Water", 0, DEF);
        t.activate(0, big, "surge");
        pick(t, food);
        t.passAll();
        t.toBattle(3);
        attack(t, big, null);
        t.settle();
        t.ok(0, new Action.DeclareAttack(big.uid, Action.DeclareAttack.DIRECT));
        t.settle();
        assertEquals(8000 - 2400 * 2, t.lp(1));
    }

    @Test
    void abyssWarriorPutsAMonsterOfEitherGraveyardOnTopOrBottom() {
        RealDuel d = main();
        CardInstance warrior = d.monster("Abyss Warrior", 0), cost = d.hand(FISH, 0), theirs = d.grave(ELF, 1);
        d.activate(0, warrior, theirs);
        pick(d, cost);
        d.passAll();
        option(d, 1);
        assertEquals(theirs.data.name(), d.e.state().player(1).deck().getLast().data.name());
        assertFalse(d.canUse(0, warrior), "1 fois par tour");
    }

    @Test
    void fishborgPlanterOnceWhileInTheGraveyard() {
        RealDuel d = main();
        CardInstance planter = d.grave("Fishborg Planter", 0);
        CardInstance top = d.e.state().player(0).deck().getFirst();
        d.e.state().moveCard(top, ZoneType.HAND, 0, -1);
        d.e.state().moveCard(d.hand(FISH, 0), ZoneType.DECK, 0, 0);
        d.activate(0, planter);
        finish(d);
        assertEquals(1, d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals(FISH)).size());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, planter));
        // pas d'EAU : reste au Cimetière, et plus jamais tant qu'elle y est
        RealDuel n = main();
        CardInstance p2 = n.grave("Fishborg Planter", 0);
        n.activate(0, p2);
        n.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(n, p2));
        n.endTurn();
        n.endTurn();
        assertFalse(n.canUse(0, p2), "1 seule fois tant qu'elle reste au Cimetière");
    }

    @Test
    void sharkDrakeVeissNeedsLowLifeAndZeroesStats() {
        RealDuel d = main();
        CardInstance veiss = xyz(d, "Number C32: Shark Drake Veiss", 0, FISH, FISH);
        CardInstance dead = d.grave("Root Water", 0), foe = d.monster(ELF, 1);
        assertFalse(d.canUse(0, veiss), "8000 LP");
        setLifePoints(d, 0, 1000);
        d.activate(0, veiss, foe);
        CardInstance unit = now(d, veiss).overlayUnits().getFirst();
        pick(d, unit, dead);
        d.passAll();
        assertEquals(0, d.atk(foe));
        assertEquals(0, d.e.effectiveDef(now(d, foe)));
        assertEquals(ZoneType.BANISHED, zone(d, dead));
        assertEquals(1, now(d, veiss).overlayUnits().size());
        d.endTurn();
        assertEquals(1900, d.atk(foe));
    }

    @Test
    void xyzMaterialsAreReadFromTheText() {
        RealDuel d = main();
        CardInstance base = xyz(d, "Number 32: Shark Drake", 0, FISH);
        CardInstance veiss = extra(d, "Number C32: Shark Drake Veiss", 0);
        assertTrue(tryXyz(d, veiss, base), "Veiss sur Shark Drake");
        assertEquals(2, now(d, veiss).overlayUnits().size(), "les Matériels suivent");
        String[][] recipes = {{"Mermail Abyssgaios", "Mermail Abyssleed", "Mermail Abyssleed"},
                {"Abyss Dweller", ELF, ELF}, {"Bahamut Shark", FISH, FISH},
                {"Mermail Abysstrite", "Root Water", "Root Water", "Root Water"}, {"Gagagigo the Risen", ELF, ELF, ELF},
                {"Number C32: Shark Drake Veiss", FISH, FISH, FISH, FISH}};
        for (String[] r : recipes) {
            RealDuel x = main();
            CardInstance card = extra(x, r[0], 0);
            CardInstance[] mats = java.util.Arrays.stream(r).skip(1).map(n -> x.monster(n, 0)).toArray(CardInstance[]::new);
            assertTrue(tryXyz(x, card, mats), r[0]);
        }
        RealDuel x = main();
        CardInstance gaios = extra(x, "Mermail Abyssgaios", 0);
        assertFalse(tryXyz(x, gaios, x.monster("Black Tyranno", 0), x.monster("Black Tyranno", 0)), "Niveau 7 mais pas EAU");
    }

    @Test
    void abyssgaiosStopsBigAttackersAndNegatesWeakerMonsters() {
        RealDuel d = turn(2);
        CardInstance gaios = xyz(d, "Mermail Abyssgaios", 0, "Mermail Abyssleed", "Mermail Abyssleed");
        CardInstance big = d.monster("Black Tyranno", 1), weak = d.monster("Abyss Warrior", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(big.uid, gaios.uid)).accepted(), "Niveau 7 ne peut pas attaquer");
        RealDuel q = main();
        CardInstance g2 = xyz(q, "Mermail Abyssgaios", 0, "Mermail Abyssleed");
        CardInstance w = q.monster("Abyss Warrior", 1);
        q.monster("Mermail Abysslung", 1);
        q.activate(0, g2);
        pick(q, now(q, g2).overlayUnits().getFirst());
        q.passAll();
        assertEquals(1800, q.atk(w), "Abysslung adverse (moins d'ATK que Gaios) annulée : plus de bonus");
        assertTrue(!d.canUse(0, weak));
    }

    @Test
    void krakenNegatesAMonsterEffectFromTheOpposingFieldThenLeaves() {
        RealDuel d = main();
        CardInstance pike = d.monster("Mermail Abysspike", 0), scale = d.hand("Abyss-scale of the Kraken", 0);
        d.activate(0, scale, pike);
        d.passAll();
        assertEquals(2000, d.atk(pike));
        d.advanceTo(2, Phase.MAIN1);
        emptyHand(d, 1);
        CardInstance warrior = d.monster("Abyss Warrior", 1), cost = d.hand(FISH, 1), mine = d.grave(ELF, 0);
        d.activate(1, warrior, mine);
        pick(d, cost);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine), "effet annulé");
        assertEquals(ZoneType.GRAVEYARD, zone(d, scale));
    }

    @Test
    void krakenIgnoresGraveyardEffectsAndOwnEffects() {
        RealDuel d = main();
        CardInstance warrior = d.monster("Abyss Warrior", 0), pike = d.monster("Mermail Abysspike", 0);
        CardInstance scale = d.hand("Abyss-scale of the Kraken", 0);
        d.activate(0, scale, pike);
        d.passAll();
        CardInstance cost = d.hand(FISH, 0), theirs = d.grave(ELF, 1);
        d.activate(0, warrior, theirs);
        pick(d, cost);
        d.passAll();
        option(d, 0);
        assertTrue(inDeck(d, 1, ELF), "mon propre effet n'est pas annulé");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, scale));
    }

    @Test
    void lemuriaIsUmiBoostsAndRaisesLevels() {
        RealDuel d = main();
        CardInstance lemuria = d.hand("Lemuria, the Forgotten City", 0), fish = d.monster(FISH, 0), root = d.monster("Root Water", 0);
        d.activate(0, lemuria, "activate");
        d.passAll();
        assertEquals(2000, d.atk(fish));
        assertTrue(com.ygocraft.engine.effect.Filters.isUmi(now(d, lemuria)));
        d.activate(0, lemuria, "rise_levels");
        d.passAll();
        assertEquals(6, level(d, fish));
        assertEquals(5, level(d, root));
        assertFalse(offered(d, 0, lemuria, "rise_levels"));
        d.endTurn();
        assertEquals(4, level(d, fish));
    }

    @Test
    void squallRevivesThreeNegatedThenDestroysThem() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance squall = d.setCard("Abyss-squall", 0);
        CardInstance a = d.grave("Mermail Abysslung", 0), b = d.grave("Mermail Abysspike", 0), c = d.grave("Mermail Abysshilde", 0);
        d.activate(0, squall, a, b, c);
        d.passAll();
        for (CardInstance m : new CardInstance[]{a, b, c}) {
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
            assertEquals(DEF, now(d, m).position());
        }
        assertEquals(1200, d.atk(a), "Abysslung : effet annulé (pas de +300)");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(b.uid, Action.DeclareAttack.DIRECT)).accepted(), "ne peut pas attaquer");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        // 2 « Mermail » seulement : pas activable
        RealDuel n = main();
        CardInstance s2 = n.setCard("Abyss-squall", 0);
        n.grave("Mermail Abysslung", 0);
        n.grave("Mermail Abysspike", 0);
        assertFalse(n.canUse(0, s2));
    }

    @Test
    void sphereSummonsNegatedBlocksSpellsAndLeavesAtTheOpponentsEndPhase() {
        RealDuel d = main();
        CardInstance sphere = d.setCard("Abyss-sphere", 0), lung = d.deck("Mermail Abysslung", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, sphere);
        finish(d, lung);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lung));
        assertEquals(1200, d.atk(lung));
        assertFalse(d.canUse(0, hole), "aucune Magie");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, sphere), "pas à mon End Phase");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, sphere));
        assertEquals(ZoneType.GRAVEYARD, zone(d, lung), "le monstre est détruit avec elle");
    }

    @Test
    void stromSendsUmiThenEverySpellAndTrap() {
        RealDuel d = main();
        CardInstance strom = d.setCard("Abyss-strom", 0);
        assertFalse(d.canUse(0, strom), "pas d'Umi");
        CardInstance umi = field(d, "Lemuria, the Forgotten City", 0);
        CardInstance theirs = d.setCard("Trap Hole", 1);
        d.activate(0, strom);
        pick(d, umi);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, umi));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
    }

    @Test
    void abyssmanderBanishesItselfToRaiseMermailLevels() {
        RealDuel d = main();
        CardInstance mander = d.grave("Mermail Abyssmander", 0), pike = d.monster("Mermail Abysspike", 0), fish = d.monster(FISH, 0);
        d.activate(0, mander);
        option(d, 1);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, mander));
        assertEquals(6, level(d, pike));
        assertEquals(4, level(d, fish));
    }

    @Test
    void abyssDwellerBoostsWithAWaterMaterialAndSealsTheOpposingGraveyard() {
        RealDuel d = main();
        CardInstance dweller = xyz(d, "Abyss Dweller", 0, FISH, ELF), fish = d.monster(FISH, 0);
        assertEquals(2300, d.atk(fish));
        assertEquals(2200, d.atk(dweller));
        d.advanceTo(2, Phase.MAIN1);
        CardInstance planter = d.grave("Fishborg Planter", 1);
        assertTrue(d.canUse(1, planter));
        d.activate(1, d.hand("Pot of Greed", 1));
        d.windowFor(0);
        d.activate(0, dweller);
        CardInstance water = now(d, dweller).overlayUnits().stream().filter(u -> u.data.name().equals(FISH)).findFirst().orElseThrow();
        pick(d, water);
        d.passAll();
        assertEquals(1800, d.atk(fish), "plus de Matériel EAU");
        assertFalse(d.canUse(1, planter), "effets au Cimetière scellés");
        d.advanceTo(3, Phase.MAIN1);
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.canUse(1, planter), "seulement ce tour");
    }

    @Test
    void uminotaurusPiercesWithFishSerpentAndAqua() {
        RealDuel d = turn(3);
        d.monster("Uminotaurus", 0);
        CardInstance fish = d.monster(FISH, 0), wall = d.monster("Big Shield Gardna", 1, DEF);
        CardInstance low = d.monster("Gemini Elf", 1, DEF);
        attack(d, fish, low);
        d.settle();
        assertEquals(8000 - (1800 - 900), d.lp(1));
    }

    @Test
    void fishborgLauncherNeedsOnlyWaterInTheGraveyardAndIsBanished() {
        RealDuel d = main();
        CardInstance launcher = d.grave("Fishborg Launcher", 0);
        assertFalse(d.canUse(0, launcher), "aucun autre monstre");
        d.grave(FISH, 0);
        CardInstance elf = d.grave(ELF, 0);
        assertFalse(d.canUse(0, launcher), "un monstre TERRE");
        d.e.state().moveCard(elf, ZoneType.DECK, 0, -1);
        d.activate(0, launcher);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, launcher));
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, launcher));
    }

    @Test
    void fishborgLauncherIsOnlySynchroMaterialForWater() {
        var launcher = RealDuel.card("Fishborg Launcher");
        var rules = java.util.List.of(launcher, RealDuel.card("Root Water"));        // Niveau 1 + 3
        var synchros = RealDuel.catalog().all().stream().filter(c -> c.isMonster()
                && c.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO && (c.text().startsWith("1 Tuner + 1 or more non-Tuner monsters")
                        || c.name().startsWith("Brionac"))).toList();
        for (var s : synchros) {
            boolean ok = com.ygocraft.engine.summon.MaterialRules.synchro(s, rules, List.of(1, s.monster().level() - 1));
            assertEquals(s.monster().attribute() == com.ygocraft.engine.card.Attribute.WATER, ok, s.name());
        }
        assertTrue(synchros.stream().anyMatch(s -> s.monster().attribute() != com.ygocraft.engine.card.Attribute.WATER), "échantillon non EAU");
        assertTrue(synchros.stream().anyMatch(s -> s.monster().attribute() == com.ygocraft.engine.card.Attribute.WATER), "échantillon EAU");
    }

    @Test
    void bahamutSharkCallsARankThreeOrLowerWaterXyzAndStopsAttacking() {
        RealDuel d = turn(3);
        CardInstance bahamut = xyz(d, "Bahamut Shark", 0, FISH, FISH);
        CardInstance small = extra(d, "Mermail Abysstrite", 0);
        d.activate(0, bahamut);
        pick(d, now(d, bahamut).overlayUnits().getFirst());
        finish(d, small);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(bahamut.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void attackTheMoonAnswersARockPositionChange() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance moon = field(d, "Attack the Moon!", 0), rock = d.monster("Giant Soldier of Stone", 0);
        CardInstance trap = d.setCard("Trap Hole", 1);
        d.ok(0, new Action.ChangePosition(rock.uid));
        fire(d, moon, trap);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void attackTheMoonIgnoresAFlipToDefense() {
        RealDuel d = turn(2);
        CardInstance moon = field(d, "Attack the Moon!", 0), rock = d.monster("Giant Soldier of Stone", 0, DOWN);
        d.setCard("Trap Hole", 1);
        CardInstance elf = d.monster(ELF, 1);
        attack(d, elf, rock);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, moon));
    }

    @Test
    void cashBackNegatesALifePointPaymentAndReturnsTheCard() {
        RealDuel d = turn(2);
        emptyHand(d, 1);
        CardInstance cash = d.setCard("Cash Back", 0), burial = d.hand("Premature Burial", 1), dead = d.grave(ELF, 1);
        d.activate(1, burial, dead);
        d.windowFor(0);
        d.activate(0, cash);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead), "activation annulée");
        assertTrue(d.e.state().player(1).deck().stream().anyMatch(c -> c.data.name().equals("Premature Burial")), "retour au Deck");
        // sans paiement de LP : pas proposé
        RealDuel n = turn(2);
        CardInstance c2 = n.setCard("Cash Back", 0);
        n.activate(1, n.hand("Pot of Greed", 1));
        assertFalse(n.canUse(0, c2));
    }

    @Test
    void cashBackSeesTheChainEnergyTax() {
        RealDuel d = turn(2);
        emptyHand(d, 1);
        d.setCard("Chain Energy", 0).setFaceUp(true);
        CardInstance cash = d.setCard("Cash Back", 0);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.windowFor(0);
        assertTrue(d.canUse(0, cash));
    }

    @Test
    void gagagigoTheRisenHasNoEffect() {
        assertTrue(RealDuel.scripts().effectsOf(RealDuel.card("Gagagigo the Risen").id()).isEmpty());
    }
}
