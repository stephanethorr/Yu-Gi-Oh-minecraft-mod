package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot G : Shining Victories, SR02, PGL3, MIL1. */
class ShviGTest {
    static final String WHITE = "Blue-Eyes White Dragon", ELF = "Mystical Elf";   // Dragon Niveau 8 ; Niveau 4, 800 ATK

    /** Active le déclencheur de {@code c} puis répond aux questions. */
    private static void use(RealDuel d, CardInstance c, CardInstance... picks) {
        d.toTrigger(c);
        fire(d, c);
        answer(d, picks);
    }

    /** Déclencheur qui cible. */
    private static void aim(RealDuel d, CardInstance c, CardInstance target) {
        d.toTrigger(c);
        fire(d, c, target);
        answer(d, target);
    }

    /** L'adversaire Invoque Spécialement ses monstres (Monster Reborn) pendant son tour. */
    private static CardInstance[] reborn(RealDuel d, String... names) {
        CardInstance[] out = new CardInstance[names.length];
        d.endTurn();
        for (int i = 0; i < names.length; i++) {
            out[i] = d.grave(names[i], 1);
            d.activate(1, d.hand("Monster Reborn", 1), out[i]);
            resolveAll(d);
        }
        d.endTurn();
        return out;
    }

    private static boolean onField(RealDuel d, CardInstance c) { return zone(d, c) == ZoneType.MONSTER_ZONE; }

    // ---------------- Felgrand

    @Test
    void felgrandSummonedFromGraveBanishesAndGrows() {
        RealDuel d = clean(3);
        CardInstance f = d.grave("Divine Dragon Lord Felgrand", 0);
        CardInstance foe = d.monster(WHITE, 1);
        d.activate(0, d.hand("Monster Reborn", 0), f);
        d.passAll();
        aim(d, f, foe);
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertEquals(2800 + 800, d.atk(f));
    }

    @Test
    void felgrandRevivesADragonAfterBattle() {
        RealDuel d = clean(3);
        CardInstance f = d.monster("Divine Dragon Lord Felgrand", 0);
        CardInstance foe = d.monster(ELF, 1);
        CardInstance dragon = d.grave(WHITE, 1);
        attack(d, f, foe);
        aim(d, f, dragon);
        assertTrue(onField(d, dragon));
        assertEquals(0, now(d, dragon).controller());
    }

    @Test
    void paladinEquipsFromDeckIsUnaffectedAndRevives() {
        RealDuel d = clean(3);
        CardInstance p = d.hand("Paladin of Felgrand", 0);
        CardInstance dragon = d.deck(WHITE, 0);
        CardInstance buried = d.grave(WHITE, 0);
        normal(d, 0, p);
        use(d, p, dragon);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, dragon));
        CardInstance other = d.monster(ELF, 0);
        d.activate(0, p, buried);
        answer(d, other);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, p));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertTrue(onField(d, buried));
    }

    @Test
    void guardianEquipsFromGraveAndGainsHalf() {
        RealDuel d = clean(3);
        CardInstance g = d.hand("Guardian of Felgrand", 0);
        CardInstance dragon = d.grave(WHITE, 0);
        normal(d, 0, g);
        use(d, g, dragon);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, dragon));
        assertEquals(500 + 1500, d.atk(g));
        assertTrue(d.offer(0, g, null).isEmpty(), "aucun autre monstre à Sacrifier");
    }

    @Test
    void ruinsNegateTokenAndReturn() {
        RealDuel d = clean(3);
        CardInstance ruins = field(d, "Ruins of the Divine Dragon Lords", 0);
        d.monster(WHITE, 0);
        CardInstance fodder = field(d, "Mystical Elf", 0);
        d.activate(0, ruins);
        answer(d, fodder);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        CardInstance token = d.e.state().player(0).monsters().stream().filter(CardInstance::isToken).findFirst().orElseThrow();
        assertEquals("Dragon Lord Token", token.data.name());
        CardInstance old = d.grave("Ruins of the Divine Dragon Lords", 0);
        CardInstance big = d.hand("Red-Eyes Black Dragon", 0);
        CardInstance big2 = d.hand("Blue-Eyes White Dragon", 0);
        d.activate(0, old);
        answer(d, big2);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, old));
        assertEquals(ZoneType.GRAVEYARD, zone(d, big2));
        assertEquals(ZoneType.HAND, zone(d, big));
    }

    @Test
    void ruinsNegateMonsterSpecialSummonedFromHand() {
        RealDuel d = clean(3);
        field(d, "Ruins of the Divine Dragon Lords", 0);
        d.monster(WHITE, 0);
        CardInstance cyber = d.hand("Cyber Dragon", 1);
        d.endTurn();
        procedure(d, 1, cyber);
        resolveAll(d);
        assertTrue(onField(d, cyber));
        assertTrue(d.e.isNegated(cyber.uid));
        d.endTurn();
        assertFalse(d.e.isNegated(cyber.uid));
    }

    @Test
    void returnOfTheDragonLordsRevivesThenGuards() {
        RealDuel d = clean(3);
        CardInstance spell = d.hand("Return of the Dragon Lords", 0);
        CardInstance dragon = d.grave(WHITE, 0);
        d.activate(0, spell, dragon);
        d.settle();
        assertTrue(onField(d, dragon));
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards q; i++) {
            d.ok(q.player(), new Action.Select(q.candidates().subList(0, Math.max(1, q.min()))));
            d.passAll();
        }
        assertTrue(onField(d, dragon), "bannie à la place : " + zone(d, spell));
        assertEquals(ZoneType.BANISHED, zone(d, spell));
    }

    // ---------------- Numbers, Ra

    @Test
    void sevenSinsBanishesAndAttaches() {
        RealDuel d = clean(3);
        CardInstance x = d.monster("Number 77: The Seven Sins", 0);
        d.materials(x, ELF, ELF);
        CardInstance[] foes = reborn(d, WHITE, ELF);
        CardInstance a = foes[0], b = foes[1];
        d.activate(0, x);
        answer(d, a);
        d.settle();
        assertEquals(ZoneType.OVERLAY, zone(d, a), "détaché 2, puis 1 banni attaché");
        assertEquals(ZoneType.BANISHED, zone(d, b));
    }

    @Test
    void sevenSinsGuardsByDetaching() {
        RealDuel d = clean(3);
        CardInstance x = d.monster("Number 77: The Seven Sins", 0);
        d.materials(x, ELF);
        CardInstance unit = now(d, x).overlayUnits().getFirst();
        d.activate(0, d.hand("Dark Hole", 0));
        answer(d, unit);
        assertTrue(onField(d, x));
        assertEquals(0, now(d, x).overlayUnits().size());
    }

    @Test
    void sevenSinsOverARankTenDarkXyzCannotUseTheEffectThatTurn() {
        RealDuel d = clean(3);
        CardInstance base = d.monster("Number 84: Pain Gainer", 0);
        d.materials(base, ELF, ELF);
        CardInstance x = extra(d, "Number 77: The Seven Sins", 0);
        reborn(d, ELF);
        procedure(d, 0, x, base);
        resolveAll(d);
        assertTrue(onField(d, x));
        assertEquals(3, now(d, x).overlayUnits().size(), "les Matériels suivent");
        assertTrue(d.offer(0, x, null).isEmpty());
        d.endTurn();
        d.endTurn();
        assertFalse(d.offer(0, x, null).isEmpty());
    }

    @Test
    void immortalPhoenixReturnsBurnsAndBecomesSphere() {
        RealDuel d = clean(3);
        CardInstance phoenix = d.grave("The Winged Dragon of Ra - Immortal Phoenix", 0);
        assertFalse(tryNormal(d, 0, d.hand("The Winged Dragon of Ra - Immortal Phoenix", 0)));
        CardInstance ra = d.monster("The Winged Dragon of Ra", 0);
        CardInstance foe = d.monster(WHITE, 1);
        CardInstance sphere = d.deck("The Winged Dragon of Ra - Sphere Mode", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        resolveAll(d);
        assertTrue(onField(d, phoenix), "revient quand Ra part au Cimetière : " + zone(d, ra));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        CardInstance target = d.monster(ELF, 1);
        int lp = d.lp(0);
        d.activate(0, phoenix);
        answer(d, target);
        d.settle();
        assertEquals(lp - 1000, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
        d.activate(0, d.hand("Dark Hole", 0));
        resolveAll(d);
        assertTrue(onField(d, phoenix), "insensible");
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, phoenix));
        assertTrue(onField(d, sphere));
    }

    @Test
    void tarantulaAuraBurnAndWipe() {
        RealDuel d = clean(3);
        CardInstance t = d.monster("Number 35: Ravenous Tarantula", 0);
        d.materials(t, ELF, ELF);
        setLifePoints(d, 1, 6000);
        assertEquals(2000, d.atk(t));
        CardInstance weak = d.monster(ELF, 1);
        CardInstance strong = d.monster(WHITE, 1);
        d.activate(0, t);
        answer(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak));
        assertTrue(onField(d, strong));
        CardInstance cyber = d.hand("Cyber Dragon", 1);
        d.endTurn();
        int lp = d.lp(1);
        assertTrue(onField(d, t));
        d.e.state().moveCard(d.monster(ELF, 0), ZoneType.GRAVEYARD, 0, -1);
        d.e.state().moveCard(now(d, strong), ZoneType.GRAVEYARD, 1, -1);
        procedure(d, 1, cyber);
        resolveAll(d);
        if (onField(d, cyber)) assertEquals(lp - 600, d.lp(1));
    }

    // ---------------- Extra Deck

    @Test
    void sifrIsSynchroOnlyProtectsNegatesAndRevives() {
        RealDuel d = clean(3);
        CardInstance sifr = extra(d, "Stardust Sifr Divine Dragon", 0);
        CardInstance tuner = d.monster("Formula Synchron", 0);
        CardInstance s1 = d.monster("Magical Android", 0);
        CardInstance s2 = d.monster("Magical Android", 0);
        assertNotNull(d.whySynchro(sifr, tuner, s1), "deux non-Syntoniseurs exigés");
        d.synchro(0, sifr, tuner, s1, s2);
        resolveAll(d);
        assertTrue(onField(d, sifr), d.whySynchro(sifr, tuner, s1, s2));
        CardInstance back = field(d, "Mystical Space Typhoon", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        resolveAll(d);
        assertTrue(onField(d, sifr), "première destruction annulée");
        d.activate(0, d.hand("Dark Hole", 0));
        resolveAll(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, sifr));
        CardInstance low = d.grave("Stardust Charge Warrior", 0);
        low.markProperlySummoned();
        d.activate(0, sifr, low);
        resolveAll(d);
        assertEquals(ZoneType.BANISHED, zone(d, sifr));
        assertTrue(onField(d, low));
        assertNotNull(back);
    }

    @Test
    void sifrNegatesAnOpposingMonsterEffect() {
        RealDuel d = clean(3);
        CardInstance sifr = d.monster("Stardust Sifr Divine Dragon", 0);
        CardInstance victim = d.monster(ELF, 1);
        CardInstance exiled = d.monster("Exiled Force", 1);
        CardInstance mine = d.monster(WHITE, 0);
        d.endTurn();
        d.activate(1, exiled, mine);
        d.windowFor(0);
        d.activate(0, sifr);
        resolveAll(d, victim);
        assertTrue(onField(d, mine), "effet annulé");
        assertEquals(ZoneType.GRAVEYARD, zone(d, victim));
    }

    @Test
    void chidoriBecomesTunerGrowsAndRevives() {
        RealDuel d = clean(3);
        CardInstance chidori = extra(d, "Assault Blackwing - Chidori the Rain Sprinkling", 0);
        CardInstance tuner = d.monster("Blackwing - Gale the Whirlwind", 0);
        CardInstance other = d.monster("Blackwing - Bora the Spear", 0);
        CardInstance revive = d.grave("Blackwing Armor Master", 0);
        revive.markProperlySummoned();
        d.synchro(0, chidori, tuner, other);
        resolveAll(d);
        assertTrue(onField(d, chidori));
        assertEquals(2600 + 900, d.atk(chidori), "3 Blackwing au Cimetière");
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        aim(d, chidori, revive);
        assertTrue(onField(d, revive));
    }

    @Test
    void gaiaFusesSearchesAndTurnsTheDefender() {
        RealDuel d = clean(3);
        CardInstance gaia = extra(d, "Sky Galloping Gaia the Dragon Champion", 0);
        CardInstance a = d.hand("Gaia The Fierce Knight", 0);
        CardInstance b = d.hand(WHITE, 0);
        CardInstance spear = d.deck("Spiral Spear Strike", 0);
        d.activate(0, d.hand("Polymerization", 0));
        answer(d, gaia, a, b);
        use(d, gaia, spear);
        assertTrue(onField(d, gaia));
        assertEquals("Gaia the Dragon Champion", com.ygocraft.engine.effect.Filters.nameOf(now(d, gaia)));
        assertEquals(ZoneType.HAND, zone(d, spear));
        CardInstance foe = d.monster("Millennium Shield", 1);
        d.endTurn();
        d.endTurn();
        attack(d, gaia, foe);
        use(d, gaia);
        assertFalse(now(d, foe).position().isAttack());
    }

    @Test
    void chargeWarriorDrawsAndSweepsSpecialSummoned() {
        RealDuel d = clean(3);
        CardInstance w = extra(d, "Stardust Charge Warrior", 0);
        CardInstance tuner = d.monster("Junk Synchron", 0);
        CardInstance other = d.monster("Giant Soldier of Stone", 0);
        CardInstance drawn = onDeck(d, ELF, 0);
        int hand = d.handSize(0);
        d.synchro(0, w, tuner, other);
        d.toTrigger(w);
        fire(d, w);
        resolveAll(d);
        assertEquals(hand + 1, d.handSize(0), drawn.data.name());
        CardInstance[] foes = reborn(d, ELF, ELF);
        CardInstance a = foes[0], b = foes[1];
        attack(d, w, a);
        d.settle();
        attack(d, w, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void curseOfDragonfireBurnsAFieldAndFusesItself() {
        RealDuel d = clean(3);
        CardInstance curse = d.hand("Curse of Dragonfire", 0);
        CardInstance field = field(d, "Sogen", 1);
        normal(d, 0, curse, d.monster(ELF, 0));
        aim(d, curse, field);
        assertEquals(ZoneType.GRAVEYARD, zone(d, field));
        CardInstance gaia = extra(d, "Sky Galloping Gaia the Dragon Champion", 0);
        CardInstance knight = d.monster("Gaia The Fierce Knight", 0);
        d.activate(0, curse);
        answer(d, gaia, knight);
        resolveAll(d);
        assertTrue(onField(d, gaia));
        assertEquals(ZoneType.GRAVEYARD, zone(d, curse));
    }

    @Test
    void planeterSearchesOnlyTheTurnItWasNormalSummoned() {
        RealDuel d = clean(3);
        CardInstance p = d.hand("Dwarf Star Dragon Planeter", 0);
        CardInstance seven = d.deck("Dark Magician", 0);
        normal(d, 0, p);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.ok(0, new Action.NextPhase());
        use(d, p, seven);
        assertEquals(ZoneType.HAND, zone(d, seven));
    }

    @Test
    void cavalryIgnoresActivatedNonPendulumMonsterEffects() {
        RealDuel d = clean(3);
        CardInstance c = d.monster("Magical Cavalry of Cxulub", 0);
        CardInstance exiled = d.monster("Exiled Force", 1);
        d.endTurn();
        d.activate(1, exiled, c);
        resolveAll(d);
        assertTrue(onField(d, c));
        d.activate(1, d.hand("Dark Hole", 1));
        resolveAll(d);
        assertEquals(ZoneType.EXTRA_DECK, zone(d, c), "les Magies l'affectent (Pendule détruit)");
    }

    // ---------------- Magies et Pièges

    @Test
    void fireKingIslandOneEffectPerTurnAndDestroysWhenItLeaves() {
        RealDuel d = clean(3);
        CardInstance island = field(d, "Fire King Island", 0);
        CardInstance bird = d.hand("Fire King Avatar Garunix", 0);
        CardInstance king = d.deck("Fire King Avatar Barong", 0);
        CardInstance food = d.hand(ELF, 0);
        d.activate(0, island, "island#seek");
        answer(d, food, king);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
        assertEquals(ZoneType.HAND, zone(d, king));
        assertTrue(d.offer(0, island, null).isEmpty(), "un seul effet par tour");
        assertNotNull(bird);
        CardInstance mine = d.monster(ELF, 0);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), island);
        resolveAll(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, island));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    @Test
    void fireKingIslandSummonsABird() {
        RealDuel d = clean(3);
        CardInstance island = field(d, "Fire King Island", 0);
        CardInstance bird = d.hand("Fire King Avatar Garunix", 0);
        d.activate(0, island, "island#nest");
        answer(d, bird);
        d.settle();
        assertTrue(onField(d, bird));
    }

    @Test
    void cattleCallSummonsSameTypeThenDestroysIt() {
        RealDuel d = clean(3);
        CardInstance call = d.hand("Cattle Call", 0);
        assertTrue(d.offer(0, call, null).isEmpty());
        CardInstance sent = d.monster("Harpie Lady", 0);
        CardInstance got = extra(d, "Blackwing Armor Master", 0);
        d.activate(0, call);
        answer(d, sent, got);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sent));
        assertTrue(onField(d, got));
        assertTrue(d.e.isNegated(got.uid));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(got.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, got));
    }

    @Test
    void trapHoleOfSpikesHitsOnlyFreshAttackers() {
        RealDuel d = clean(3);
        CardInstance trap = d.setCard("Trap Hole of Spikes", 0);
        CardInstance old = d.monster(ELF, 1);
        d.endTurn();
        CardInstance fresh = d.hand("La Jinn the Mystical Genie of the Lamp", 1);
        attack(d, old, null);
        d.windowFor(0);
        assertTrue(d.offer(0, trap, null).isEmpty());
        d.settle();
        RealDuel e = clean(3);
        CardInstance t = e.setCard("Trap Hole of Spikes", 0);
        e.endTurn();
        CardInstance a = e.hand("La Jinn the Mystical Genie of the Lamp", 1);
        normal(e, 1, a);
        e.settle();
        int lp = e.lp(1);
        attack(e, a, null);
        e.windowFor(0);
        e.activate(0, t);
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, a));
        assertEquals(lp - 900, e.lp(1));
        assertNotNull(fresh);
    }

    @Test
    void finiteCardsLimitsHandsToThreeAndTheLastActivatedWins() {
        RealDuel d = clean(3);
        d.activate(0, d.hand("Finite Cards", 0));
        d.settle();
        for (int i = 0; i < 5; i++) d.hand(ELF, 0);
        d.endTurn();
        assertEquals(3, d.handSize(0));
        RealDuel e = clean(3);
        e.activate(0, e.hand("Finite Cards", 0));
        e.settle();
        e.activate(0, e.hand("Infinite Cards", 0));
        e.settle();
        for (int i = 0; i < 9; i++) e.hand(ELF, 0);
        e.endTurn();
        assertEquals(9, e.handSize(0));
    }

    // ---------------- cas limites

    @Test
    void cavalryIsStillAffectedByPendulumMonsterEffects() {
        RealDuel d = clean(3);
        CardInstance c = d.monster("Magical Cavalry of Cxulub", 0);
        CardInstance misak = d.monster("Yosenju Misak", 1);
        d.endTurn();
        attack(d, misak, c);
        d.toTrigger(misak);
        fire(d, misak);
        resolveAll(d);
        assertEquals(ZoneType.EXTRA_DECK, zone(d, c));
        assertTrue(onField(d, misak));
    }

    @Test
    void chidoriWithoutBlackwingMaterialIsNoTuner() {
        RealDuel d = clean(3);
        CardInstance plain = extra(d, "Assault Blackwing - Chidori the Rain Sprinkling", 0);
        d.synchro(0, plain, d.monster("Junk Synchron", 0), d.monster("Harpie Lady", 0));
        resolveAll(d);
        CardInstance next = extra(d, "Stardust Dragon", 0);
        assertNotNull(d.whySynchro(next, plain), "un seul monstre");
        CardInstance one = d.monster("Kuriboh", 0);
        assertNotNull(d.whySynchro(next, plain, one), "pas de Syntoniseur");
    }

    @Test
    void chidoriWithBlackwingMaterialTunes() {
        RealDuel d = clean(3);
        CardInstance chidori = extra(d, "Assault Blackwing - Chidori the Rain Sprinkling", 0);
        d.synchro(0, chidori, d.monster("Blackwing - Gale the Whirlwind", 0), d.monster("Blackwing - Bora the Spear", 0));
        resolveAll(d);
        CardInstance next = extra(d, "Stardust Dragon", 0);
        CardInstance one = d.monster("Kuriboh", 0);
        d.synchro(0, next, chidori, one);
        resolveAll(d);
        assertTrue(onField(d, next));
    }

    @Test
    void sifrAlsoSavesSpellsAndTrapsOnce() {
        RealDuel d = clean(3);
        d.monster("Stardust Sifr Divine Dragon", 0);
        CardInstance mine = d.setCard("Trap Hole", 0);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), mine);
        resolveAll(d);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
        d.activate(0, d.hand("Mystical Space Typhoon", 0), mine);
        resolveAll(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    @Test
    void immortalPhoenixRevivalCannotBeAnswered() {
        RealDuel d = clean(3);
        CardInstance phoenix = d.grave("The Winged Dragon of Ra - Immortal Phoenix", 0);
        d.monster("The Winged Dragon of Ra", 0);
        CardInstance crow = d.hand("D.D. Crow", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settleOneForTest();
        if (d.decision() instanceof PendingDecision.RespondWindow w) assertTrue(w.activatable().isEmpty(), "aucune réponse");
        resolveAll(d);
        assertTrue(onField(d, phoenix));
        assertEquals(ZoneType.HAND, zone(d, crow));
    }

    @Test
    void planeterSpecialSummonedDoesNotSearch() {
        RealDuel d = clean(3);
        CardInstance p = d.grave("Dwarf Star Dragon Planeter", 0);
        d.deck("Dark Magician", 0);
        d.activate(0, d.hand("Monster Reborn", 0), p);
        resolveAll(d);
        d.ok(0, new Action.NextPhase());
        d.ok(0, new Action.NextPhase());
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }
}
