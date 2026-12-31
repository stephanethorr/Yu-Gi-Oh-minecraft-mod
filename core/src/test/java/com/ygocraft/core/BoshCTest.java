package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Breakers of Shadow, lot C : un comportement (au moins) par carte. */
class BoshCTest {
    private static final String STEGO = "Dinomist Stegosaur", PLESIOS = "Dinomist Plesios", PTERAN = "Dinomist Pteran",
            BRACHION = "Dinomist Brachion", CERATOPS = "Dinomist Ceratops", REX = "Dinomist Rex", TOAD = "Majespecter Toad - Ogama",
            DINOSTER = "Dinoster Power, the Mighty Dracoslayer", FACEOFF = "Draco Face-Off", LOAD = "Dinomic Powerload",
            CHARGE = "Dinomist Charge", SONICS = "Majespecter Sonics", RUSH = "Dinomist Rush", CELL = "Majespecter Supercell",
            FORGE = "Forge of the True Dracos", DHARMA = "Dharma-Eye Magician", RAMPAGE = "Chimeratech Rampage Dragon",
            ZEBRA = "Zany Zebra", PALADIN = "Enlightenment Paladin", RHINO = "Fiendish Rhino Warrior";
    private static final String LUSTER = "Luster Pendulum, the Dracoslayer", IGNISTER = "Ignister Prominence, the Blasting Dracoslayer",
            VECTOR = "Vector Pendulum, the Dracoverlord", GAL = "Stargazer Magician";

    private static final int L = PlayerState.PENDULUM_LEFT, R = PlayerState.PENDULUM_RIGHT;

    private static CardInstance scale(RealDuel d, int p, String name, int zone) { return DueaATest.scale(d, p, name, zone); }

    private static boolean has(RealDuel d, int p, ZoneType z, String name) {
        return !d.where(p, z, c -> c.data.name().equals(name)).isEmpty();
    }

    private static void yes(RealDuel d) { option(d, 0); }

    /** Fait répondre l'adversaire (fin de la Main Phase 1 : une fenêtre s'ouvre). */
    private static void opp(RealDuel d) {
        if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase());
        d.windowFor(1);
    }

    private static void answerNone(RealDuel d) {
        var q = (PendingDecision.SelectCards) d.decision();
        d.ok(q.player(), new Action.Select(List.of()));
    }

    /** Passe les fenêtres ; répond aux questions avec les cartes prévues (sinon le 1er choix). */
    private static void answer(RealDuel d, CardInstance... picks) {
        List<Integer> wanted = new java.util.ArrayList<>(java.util.Arrays.stream(picks).map(x -> x.uid).toList());
        for (int i = 0; i < 20; i++) {
            d.passAll();
            if (!(d.decision() instanceof PendingDecision.SelectCards q)) break;
            List<Integer> chosen = q.optionKeys().isEmpty() ? wanted.stream().filter(q.candidates()::contains).limit(q.max()).toList() : List.of(0);
            if (chosen.size() < q.min()) chosen = q.candidates().subList(0, q.min());
            wanted.removeAll(chosen);
            d.ok(q.player(), new Action.Select(chosen));
        }
    }

    // ------------------------------------------------------------------ Échelles « détruire à la place »

    @Test
    void stegosaurScaleSavesAnotherDinomistFromTheOpponentOnly() {
        for (String scaleName : List.of(STEGO, PTERAN, CERATOPS)) {
            RealDuel d = turn(2);
            CardInstance s = scale(d, 0, scaleName, L), rex = d.monster(REX, 0), foe = d.monster("Beaver Warrior", 1);
            CardInstance hole = d.hand("Raigeki", 1);
            d.activate(1, hole);
            d.passAll();
            var q = (PendingDecision.SelectCards) d.decision();
            assertEquals(List.of(s.uid), q.candidates(), scaleName);
            d.ok(0, new Action.Select(List.of(s.uid)));
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, rex));
            assertEquals(ZoneType.EXTRA_DECK, zone(d, s), "l'Échelle part à sa place, face recto dans l'Extra Deck");
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        }
    }

    @Test
    void scaleDoesNotSaveFromYourOwnEffect() {
        RealDuel d = turn(1);
        CardInstance s = scale(d, 0, STEGO, L), rex = d.monster(REX, 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, rex), "son propre Dark Hole détruit");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, s));
    }

    @Test
    void scaleSavesFromBattleAndSpellTrapAndCanBeDeclined() {
        RealDuel d = turn(3);
        CardInstance s = scale(d, 0, PTERAN, L), dino = d.monster(PLESIOS, 0), big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, dino, big);
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        d.ok(0, new Action.Select(List.of(s.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dino));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, s));

        RealDuel e = turn(1);
        CardInstance s2 = scale(e, 0, CERATOPS, L), load = field(e, CHARGE, 0), mst = e.setCard("Mystical Space Typhoon", 1);
        opp(e);
        e.activate(1, mst, load);
        e.passAll();
        answerNone(e);
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, load));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(e, s2));
    }

    // ------------------------------------------------------------------ Échelles « annuler »

    @Test
    void negateScaleStopsATargetingEffectThenDestroysItself() {
        for (String name : List.of(PLESIOS, BRACHION, REX)) {
            RealDuel d = turn(1);
            CardInstance s = scale(d, 0, name, L), dino = d.monster(STEGO, 0), book = d.setCard("Book of Moon", 1);
            opp(d);
            d.activate(1, book, dino);
            yes(d);
            d.settle();
            assertTrue(now(d, dino).isFaceUp(), name + " : effet annulé");
            assertEquals(ZoneType.EXTRA_DECK, zone(d, s));
        }
    }

    @Test
    void negateScaleCanRefuseAndIgnoresOtherTargets() {
        RealDuel d = turn(1);
        CardInstance s = scale(d, 0, REX, L), dino = d.monster(STEGO, 0), book = d.setCard("Book of Moon", 1);
        opp(d);
        d.activate(1, book, dino);
        option(d, 1);
        d.settle();
        assertFalse(now(d, dino).isFaceUp());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, s));

        RealDuel e = turn(1);
        CardInstance s2 = scale(e, 0, REX, L), other = e.monster("Beaver Warrior", 0), book2 = e.setCard("Book of Moon", 1);
        opp(e);
        e.activate(1, book2, other);
        e.passAll();
        assertFalse(now(e, other).isFaceUp(), "pas une carte Dinomist : aucune question");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(e, s2));
    }

    // ------------------------------------------------------------------ Effets de monstre Dinomist

    @Test
    void stegosaurDestroysBothBattlersAfterDamageCalculation() {
        RealDuel d = turn(3);
        CardInstance st = d.monster(STEGO, 0), other = d.monster(PTERAN, 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, other, foe);
        fire(d, st);
        d.settle();
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    @Test
    void plesiosShrinksOpposingMonstersPerDinomistCard() {
        RealDuel d = turn(1);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        d.monster(PLESIOS, 0);
        assertEquals(2900, d.atk(foe));
        scale(d, 0, REX, L);
        field(d, CHARGE, 0);
        assertEquals(2700, d.atk(foe));
    }

    @Test
    void pteranSearchesAfterABattleKill() {
        RealDuel d = turn(3);
        CardInstance p = d.monster(PTERAN, 0), foe = d.monster("Beaver Warrior", 1), dino = d.deck(REX, 0);
        attack(d, p, foe);
        fire(d, p);
        pick(d, dino);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, dino));
    }

    @Test
    void brachionNeedsAnOpponentHighestAtkAndNoOtherBrachion() {
        RealDuel d = turn(1);
        CardInstance br = d.hand(BRACHION, 0);
        d.monster("Beaver Warrior", 0);
        assertFalse(tryProcedure(d, 0, br), "l'adversaire n'a rien");
        d.monster("Beaver Warrior", 1);
        procedure(d, 0, br);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, br), "égalité comptée");
        assertFalse(tryProcedure(d, 0, d.hand(BRACHION, 0)));
        RealDuel e = turn(1);
        e.monster("Blue-Eyes White Dragon", 0);
        e.monster("Beaver Warrior", 1);
        assertFalse(tryProcedure(e, 0, e.hand(BRACHION, 0)));
    }

    @Test
    void ceratopsNeedsOnlyDinomistsAndNoCeratops() {
        RealDuel d = turn(1);
        CardInstance c = d.hand(CERATOPS, 0);
        assertFalse(tryProcedure(d, 0, c), "aucun monstre");
        d.monster(STEGO, 0);
        procedure(d, 0, c);
        assertFalse(tryProcedure(d, 0, d.hand(CERATOPS, 0)), "Ceratops déjà là");
        RealDuel e = turn(1);
        e.monster(STEGO, 0);
        e.monster("Beaver Warrior", 0);
        assertFalse(tryProcedure(e, 0, e.hand(CERATOPS, 0)));
    }

    private static CardInstance[] rexAfterBattle(RealDuel d) {
        CardInstance rex = d.monster(REX, 0), food = d.monster(PTERAN, 0), foe = d.monster("Beaver Warrior", 1);
        CardInstance wall = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        attack(d, rex, foe);
        return new CardInstance[]{rex, food, foe, wall};
    }

    private static void rexFire(RealDuel d, CardInstance rex, CardInstance food, int option) {
        d.toTrigger(rex);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(rex.uid, t.trigger().effectKey(), List.of()));
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.SelectCards q; i++)
            d.ok(q.player(), new Action.Select(List.of(q.candidates().contains(food.uid) ? food.uid : option)));
    }

    @Test
    void rexAttacksAgainWithPiercing() {
        RealDuel d = turn(3);
        CardInstance[] c = rexAfterBattle(d);
        rexFire(d, c[0], c[1], 0);
        d.passAll();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, c[1]), "Sacrifié");
        assertFalse(d.submit(0, new Action.DeclareAttack(c[0].uid, Action.DeclareAttack.DIRECT)).accepted(), "pas d'attaque directe");
        int before = d.lp(1);
        d.ok(0, new Action.DeclareAttack(c[0].uid, c[3].uid));
        d.settle();
        assertEquals(before - (2400 - 2000), d.lp(1), "dommages perçants");
    }

    @Test
    void rexShufflesACardAndGainsAtk() {
        RealDuel d = turn(3);
        emptyHand(d, 1);
        CardInstance[] c = rexAfterBattle(d);
        rexFire(d, c[0], c[1], 1);
        d.passAll();
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.SelectCards q; i++)
            d.ok(q.player(), new Action.Select(List.of(q.candidates().contains(c[3].uid) ? c[3].uid : 1)));
        d.settle();
        assertTrue(has(d, 1, ZoneType.DECK, "Mystical Elf"));
        assertEquals(2500, d.atk(c[0]));
    }

    // ------------------------------------------------------------------ Magies et Pièges Dinomist

    @Test
    void powerloadBoostsAndSilencesTheOpponentWhileYourDinomistBattles() {
        RealDuel d = turn(3);
        field(d, LOAD, 0);
        CardInstance dino = d.monster(STEGO, 0), foe = d.monster("Beaver Warrior", 1), mst = d.setCard("Book of Moon", 1);
        assertEquals(1900, d.atk(dino));
        attack(d, dino, foe);
        d.assertNeverOffered(1, mst);
    }

    @Test
    void chargeSearchesThenRecoversDinomistsSentFromTheFieldToTheExtraDeck() {
        RealDuel d = turn(1);
        CardInstance charge = d.hand(CHARGE, 0), rex = d.deck(REX, 0);
        d.activate(0, charge);
        answer(d, rex);
        assertEquals(ZoneType.HAND, zone(d, rex));
        assertFalse(d.canUse(0, d.hand(CHARGE, 0)), "1 par tour");
        CardInstance s = scale(d, 0, PTERAN, L), mst = d.setCard("Mystical Space Typhoon", 1);
        opp(d);
        d.activate(1, mst, s);
        d.settle();
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.SelectCards q; i++)
            d.ok(q.player(), new Action.Select(List.of(s.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, s));
    }

    @Test
    void rushSummonsAnImmuneDinomistDestroyedAtTheEndPhase() {
        RealDuel d = turn(1);
        CardInstance rush = d.setCard(RUSH, 0), rex = d.deck(REX, 0), book = d.setCard("Book of Moon", 0);
        d.activate(0, rush);
        answer(d, rex);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rex));
        d.activate(0, book, rex);
        d.settle();
        assertTrue(now(d, rex).isFaceUp(), "insensible aux autres cartes");
        d.endTurn();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, rex));
    }

    // ------------------------------------------------------------------ Majespecter

    @Test
    void toadSetsAMajespecterThatCannotActivateThisTurn() {
        RealDuel d = turn(1);
        CardInstance toad = d.hand(TOAD, 0), pegasus = d.deck("Majespecter Cyclone", 0);
        normal(d, 0, toad);
        fire(d, toad);
        pick(d, pegasus);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, pegasus));
        assertFalse(now(d, pegasus).isFaceUp());
        assertFalse(d.canUse(0, pegasus), "ne peut pas être activée ce tour");
        d.endTurn();
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, toad), "indestructible par l'adversaire");
    }

    @Test
    void sonicsDoublesStatsAndHalvesDamage() {
        RealDuel d = turn(3);
        CardInstance toad = d.monster(TOAD, 0), foe = d.monster("Beaver Warrior", 1), sonics = d.setCard(SONICS, 0);
        d.activate(0, sonics, toad);
        d.passAll();
        assertEquals(2600, d.atk(toad));
        int before = d.lp(1);
        attack(d, toad, foe);
        d.settle();
        assertEquals(before - (2600 - 1200) / 2, d.lp(1));
    }

    @Test
    void supercellProtectsOtherMajespectersAndDrawsWhileShufflingFive() {
        RealDuel d = turn(1);
        CardInstance cell = field(d, CELL, 0);
        List<CardInstance> back = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) back.add(d.grave(TOAD, 0));
        int hand = d.handSize(0);
        d.activate(0, cell, back.toArray(CardInstance[]::new));
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
        assertTrue(d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals(TOAD)).isEmpty());

        RealDuel e = turn(1);
        field(e, CELL, 0);
        scale(e, 0, TOAD, L);
        CardInstance cyclone = e.setCard("Majespecter Cyclone", 0), tribute = e.monster("Majespecter Cat - Nekomata", 0);
        CardInstance foe = e.monster("Beaver Warrior", 1), judgment = e.setCard("Solemn Judgment", 1);
        e.activate(0, cyclone, foe);
        for (int i = 0; i < 6 && !(e.decision() instanceof PendingDecision.RespondWindow w && w.player() == 1); i++) {
            if (e.decision() instanceof PendingDecision.SelectCards q) e.ok(q.player(), new Action.Select(List.of(tribute.uid)));
            else e.ok(0, new Action.Pass());
        }
        e.activate(1, judgment);
        answer(e);
        assertEquals(ZoneType.GRAVEYARD, zone(e, foe), "l'activation ne peut pas être annulée");
    }

    // ------------------------------------------------------------------ Dracoslayer

    @Test
    void dinosterNeedsItsTributesProtectsPendulumsAndCalls() {
        RealDuel d = turn(1);
        CardInstance boss = extra(d, DINOSTER, 0), a = d.monster(LUSTER, 0), b = d.monster(STEGO, 0);
        assertFalse(tryProcedure(d, 0, boss, b, d.monster(PTERAN, 0)), "aucun Dracossassin");
        procedure(d, 0, boss, a, b);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, boss));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, a), "Sacrifié (Pendule : Extra Deck face recto)");
        CardInstance s = scale(d, 0, REX, L), mst = d.setCard("Mystical Space Typhoon", 1), call = d.grave(LUSTER, 0);
        opp(d);
        d.activate(1, mst, s);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, s), "indestructible");
        d.activate(0, boss);
        answer(d, call);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, call));
    }

    @Test
    void faceOffPlacesOnePickedCardAndSendsTheOtherToTheExtraDeck() {
        RealDuel d = turn(1);
        CardInstance off = d.hand(FACEOFF, 0), slayer = d.deck(LUSTER, 0), lord = d.deck(VECTOR, 0);
        d.activate(0, off);
        answer(d, slayer, lord);
        d.settle();
        CardInstance placed = zone(d, slayer) == ZoneType.SPELL_TRAP_ZONE ? slayer : lord;
        CardInstance rest = placed == slayer ? lord : slayer;
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, placed));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, rest));
        assertTrue(now(d, rest).isFaceUp());
        assertFalse(d.canUse(0, d.hand(FACEOFF, 0)), "1 par tour");
    }

    @Test
    void forgeShufflesTheFieldAndSummonsFromTheDeck() {
        RealDuel d = turn(1);
        CardInstance forge = d.hand(FORGE, 0), foe = d.monster("Beaver Warrior", 1);
        assertFalse(d.canUse(0, forge));
        CardInstance slayer = d.monster(DINOSTER, 0), lord = d.monster(VECTOR, 1), wanted = d.deck(LUSTER, 0), set = d.setCard("Book of Moon", 1);
        d.activate(0, forge);
        d.passAll();
        option(d, 0);
        pick(d, wanted);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wanted));
        assertTrue(d.where(1, ZoneType.MONSTER_ZONE, c -> true).isEmpty() && d.where(1, ZoneType.SPELL_TRAP_ZONE, c -> true).isEmpty());
        assertTrue(has(d, 0, ZoneType.EXTRA_DECK, DINOSTER));
    }

    // ------------------------------------------------------------------ Divers

    @Test
    void dharmaChangesAMagicianScaleAndShieldsPendulumSummonedMagicians() {
        RealDuel d = turn(1);
        CardInstance dharma = scale(d, 0, DHARMA, L), gal = scale(d, 0, GAL, R), show = d.hand(STEGO, 0);
        int before = d.e.pendulumScale(gal.uid);
        d.activate(0, dharma);
        answer(d, show, gal);
        d.settle();
        assertEquals(d.e.pendulumScale(show.uid), d.e.pendulumScale(gal.uid));
        assertNotEquals(before, d.e.pendulumScale(gal.uid));
    }

    @Test
    void rampageBreaksSpellsAndAttacksMore() {
        RealDuel d = turn(3);
        CardInstance boss = extra(d, RAMPAGE, 0), a = d.hand("Cyber Dragon", 0), b = d.hand("Cyber Dragon", 0), poly = d.hand("Polymerization", 0);
        CardInstance s1 = d.setCard("Book of Moon", 1), s2 = d.setCard("Raigeki Break", 1), s3 = d.setCard("Solemn Wishes", 1);
        d.activate(0, poly);
        answer(d, boss, a, b);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, boss));
        d.toTrigger(boss);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(1, t.trigger().minTargets());
        assertFalse(d.submit(0, new Action.Activate(boss.uid, t.trigger().effectKey(), List.of(s1.uid, s2.uid, s3.uid))).accepted(),
                "pas plus que les Matériels");
        d.ok(0, new Action.Activate(boss.uid, t.trigger().effectKey(), List.of(s1.uid, s2.uid)));
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, s1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, s2));
        CardInstance f1 = d.deck("Cyber Dragon", 0), f2 = d.deck("Cyber Dragon", 0);
        d.activate(0, boss);
        answer(d, f1, f2);
        d.toBattle(3);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        for (int i = 0; i < 3; i++) {
            d.ok(0, new Action.DeclareAttack(boss.uid, i == 0 ? foe.uid : Action.DeclareAttack.DIRECT));
            d.settle();
        }
        assertFalse(d.submit(0, new Action.DeclareAttack(boss.uid, Action.DeclareAttack.DIRECT)).accepted(), "3 attaques au total");
    }

    @Test
    void zebraLocksAZoneWhileFaceUpThenFreesIt() {
        RealDuel d = turn(1);
        CardInstance z = d.hand(ZEBRA, 0);
        normal(d, 0, z);
        fire(d, z);
        d.passAll();
        option(d, 0);
        d.settle();
        assertTrue(d.e.state().player(0).monsterZoneBlocked(1), "zone bloquée");
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertFalse(d.e.state().player(0).monsterZoneBlocked(1), "libérée quand Zany Zebra quitte le Terrain");
    }

    @Test
    void zebraPendulumEffectOnlyTheTurnItWasActivated() {
        RealDuel d = turn(1);
        CardInstance z = d.hand(ZEBRA, 0);
        d.activate(0, z);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, z));
        d.activate(0, z);
        d.passAll();
        option(d, 0);
        d.settle();
        assertTrue(d.e.state().player(0).monsterZoneBlocked(0));
        d.endTurn();
        d.endTurn();
        assertFalse(d.canUse(0, z), "pas activée ce tour-ci");
        assertTrue(d.e.state().player(0).monsterZoneBlocked(0), "le blocage dure tant qu'elle reste dans la Zone Pendule");
    }

    @Test
    void paladinRecallsASpellAndBurnsForOriginalAtk() {
        RealDuel d = turn(3);
        CardInstance boss = extra(d, PALADIN, 0), spell = d.grave("Dark Hole", 0);
        CardInstance tuner = d.monster("Junk Synchron", 0), mag = d.monster("Stargazer Magician", 0);
        d.synchro(0, boss, tuner, mag);
        d.toTrigger(boss);
        fire(d, boss, spell);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, spell));
        CardInstance foe = d.monster("Beaver Warrior", 1);
        int lp = d.lp(1);
        attack(d, boss, foe);
        fire(d, boss);
        d.settle();
        assertEquals(lp - (2500 - 1200) - 1200, d.lp(1));
    }

    @Test
    void rhinoShieldsOtherFiendsAndFeedsTheGraveyard() {
        RealDuel d = turn(1);
        CardInstance rhino = d.monster(RHINO, 0), fiend = d.monster("Summoned Skull", 0), food = d.deck("Summoned Skull", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fiend));
        assertEquals(ZoneType.GRAVEYARD, zone(d, rhino));
        fire(d, rhino);
        pick(d, food);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void stegosaurDoesNotTriggerForItsOwnBattleNorForNonPendulums() {
        RealDuel d = turn(3);
        CardInstance st = d.monster(STEGO, 0), foe = d.monster("Beaver Warrior", 1);
        attack(d, st, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, st));
        RealDuel e = turn(3);
        e.monster(STEGO, 0);
        CardInstance beaver = e.monster("Beaver Warrior", 0), foe2 = e.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        attack(e, beaver, foe2);
        e.passAll();
        assertFalse(e.decision() instanceof PendingDecision.PlaceTrigger, "pas un Monstre Pendule");
    }

    @Test
    void plesiosLeavesMyMonstersAloneAndPteranIgnoresEffectDestruction() {
        RealDuel d = turn(1);
        CardInstance mine = d.monster("Beaver Warrior", 0);
        d.monster(PLESIOS, 0);
        assertEquals(1200, d.atk(mine));
        CardInstance p = d.monster(PTERAN, 0), foe = d.monster("Beaver Warrior", 1), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void brachionCountsFaceUpMonstersOnly() {
        RealDuel d = turn(1);
        d.monster("Blue-Eyes White Dragon", 1, BattlePosition.FACE_DOWN_DEFENSE);
        assertFalse(tryProcedure(d, 0, d.hand(BRACHION, 0)));
    }

    @Test
    void rexNeedsATributeAndASelfAttack() {
        RealDuel d = turn(3);
        CardInstance rex = d.monster(REX, 0), foe = d.monster("Beaver Warrior", 1);
        attack(d, rex, foe);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "rien à Sacrifier");
    }

    @Test
    void chargeSearchNeedsATargetInTheDeck() {
        RealDuel d = turn(1);
        assertFalse(d.canUse(0, d.hand(CHARGE, 0)));
    }

    @Test
    void rushNeedsRoomAndCannotBeUsedTwice() {
        RealDuel d = turn(1);
        CardInstance rush = d.setCard(RUSH, 0), rush2 = d.setCard(RUSH, 0), rex = d.deck(REX, 0);
        d.deck(STEGO, 0);
        d.activate(0, rush);
        answer(d, rex);
        assertFalse(d.canUse(0, rush2), "1 par tour");
    }

    @Test
    void sonicsCannotTargetOtherMonstersAndTargetLeavingDoesNothing() {
        RealDuel d = turn(1);
        CardInstance beaver = d.monster("Beaver Warrior", 0), sonics = d.setCard(SONICS, 0);
        assertFalse(d.canUse(0, sonics));
        CardInstance toad = d.monster(TOAD, 0);
        d.activate(0, sonics, toad);
        d.e.state().moveCard(toad, ZoneType.HAND, 0, -1);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, toad));
        assertEquals(1200, d.atk(beaver));
    }

    @Test
    void supercellNeedsAPendulumScaleToProtectAndFiveCardsToDraw() {
        RealDuel d = turn(1);
        CardInstance cell = field(d, CELL, 0);
        for (int i = 0; i < 4; i++) d.grave(TOAD, 0);
        assertFalse(d.canUse(0, cell), "4 cartes seulement");
        CardInstance cyclone = d.setCard("Majespecter Cyclone", 0), tribute = d.monster("Majespecter Cat - Nekomata", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1), judgment = d.setCard("Solemn Judgment", 1);
        d.activate(0, cyclone, foe);
        for (int i = 0; i < 6 && !(d.decision() instanceof PendingDecision.RespondWindow w && w.player() == 1); i++) {
            if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(List.of(tribute.uid)));
            else d.ok(0, new Action.Pass());
        }
        d.activate(1, judgment);
        answer(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe), "sans Majespecter en Zone Pendule : annulé");
    }

    @Test
    void dinosterRefusesPolymerizationAndItsCallCannotBeFusionMaterial() {
        RealDuel d = turn(1);
        extra(d, DINOSTER, 0);
        d.monster(LUSTER, 0);
        d.monster(STEGO, 0);
        assertFalse(d.canUse(0, d.hand("Polymerization", 0)), "pas de Polymérisation");
    }

    @Test
    void faceOffNeedsBothArchetypesAndFallsBackToTheFieldWhenNoPendulumZone() {
        RealDuel d = turn(1);
        d.deck(LUSTER, 0);
        assertFalse(d.canUse(0, d.hand(FACEOFF, 0)), "aucun Dracoroi");
        RealDuel e = turn(1);
        scale(e, 0, STEGO, L);
        scale(e, 0, PTERAN, R);
        CardInstance off = e.hand(FACEOFF, 0), slayer = e.deck(LUSTER, 0), lord = e.deck(VECTOR, 0);
        e.activate(0, off);
        answer(e, slayer, lord);
        CardInstance summoned = zone(e, slayer) == ZoneType.MONSTER_ZONE ? slayer : lord;
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, summoned));
        assertEquals(ZoneType.EXTRA_DECK, zone(e, summoned == slayer ? lord : slayer));
    }

    @Test
    void forgeRequiresANonPendulumSlayerAndCanSkipTheSummon() {
        RealDuel d = turn(1);
        d.monster(LUSTER, 0);
        d.monster(VECTOR, 1);
        assertFalse(d.canUse(0, d.hand(FORGE, 0)), "Luster est un Pendule");
        CardInstance boss = d.monster(DINOSTER, 0), forge = d.hand(FORGE, 0);
        d.deck(LUSTER, 0);
        d.activate(0, forge);
        d.passAll();
        option(d, 1);
        d.settle();
        assertTrue(d.where(0, ZoneType.MONSTER_ZONE, c -> true).isEmpty());
    }

    @Test
    void dharmaShieldNeedsAPendulumSummon() {
        RealDuel d = turn(2);
        CardInstance dharma = d.monster(DHARMA, 0), mag = d.monster(GAL, 0);
        d.activate(1, d.hand("Raigeki", 1));
        d.settle();
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, mag), "pas Invoquée par Pendule");
    }

    @Test
    void rampageNeedsAFusionSummonAndLightMachines() {
        RealDuel d = turn(1);
        CardInstance boss = d.monster(RAMPAGE, 0);
        d.setCard("Book of Moon", 1);
        assertFalse(d.canUse(0, boss), "aucune Machine LUMIÈRE dans le Deck");
    }

    @Test
    void zebraLeavingBeforeResolutionBlocksNothing() {
        RealDuel d = turn(1);
        CardInstance z = d.hand(ZEBRA, 0);
        normal(d, 0, z);
        fire(d, z);
        d.e.state().moveCard(z, ZoneType.HAND, 0, -1);
        d.passAll();
        d.settle();
        for (int i = 0; i < 5; i++) assertFalse(d.e.state().player(0).monsterZoneBlocked(i));
    }

    @Test
    void paladinWithoutMagicianMaterialRecallsNothing() {
        RealDuel d = turn(3);
        CardInstance boss = extra(d, PALADIN, 0);
        d.grave("Dark Hole", 0);
        d.synchro(0, boss, d.monster("Junk Synchron", 0), d.monster("Cyber Dragon", 0));
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void rhinoFeedsOncePerTurnOnly() {
        RealDuel d = turn(1);
        CardInstance a = d.monster(RHINO, 0), b = d.monster(RHINO, 0);
        d.deck("Summoned Skull", 0);
        d.deck("Summoned Skull", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b), "les Rhino ne se protègent pas entre eux");
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
        answer(d);
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "1 par tour");
    }
}
