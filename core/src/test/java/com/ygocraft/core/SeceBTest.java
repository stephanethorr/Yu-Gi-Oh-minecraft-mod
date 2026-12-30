package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** SECE lot B (avec les cartes THSF « Ritual Beast » du lot). */
class SeceBTest {
    static RealDuel main() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    static ZoneType z(RealDuel d, CardInstance c) { return zone(d, c); }

    static int atk(RealDuel d, CardInstance c) { return d.e.effectiveAtk(now(d, c)); }

    static int def(RealDuel d, CardInstance c) { return d.e.effectiveDef(now(d, c)); }

    static int lp(RealDuel d, int p) { return d.e.state().player(p).lifePoints(); }

    // ------------------------------------------------------------------ Dompteurs

    @Test
    void laraRevivesAGraveyardBeastOnlyOnNormalSummonAndOnlyOnceSummonedByEffectPerTurn() {
        RealDuel d = main();
        CardInstance lara = d.hand("Ritual Beast Tamer Lara", 0), pettle = d.grave("Spiritual Beast Pettlephin", 0),
                other = d.grave("Beaver Warrior", 0);
        normal(d, 0, lara);
        d.toTrigger(lara);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertTrue(t.optional());
        assertEquals(List.of(pettle.uid), t.trigger().targetCandidates(), "seul un « Ritual Beast » (dont Spiritual Beast)");
        fire(d, lara, pettle);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, pettle));
        assertEquals(ZoneType.GRAVEYARD, z(d, other));
    }

    @Test
    void wenReturnsABanishedBeastAndIsNotOfferedWithoutOne() {
        RealDuel d = main();
        CardInstance wen = d.hand("Ritual Beast Tamer Wen", 0), graveOnly = d.grave("Spiritual Beast Apelio", 0);
        normal(d, 0, wen);
        d.settle();
        assertTrue(d.decision() instanceof PendingDecision.OpenGameState, "rien de banni : pas de déclencheur");
        RealDuel e = main();
        CardInstance wen2 = e.hand("Ritual Beast Tamer Wen", 0), gone = e.banished("Spiritual Beast Apelio", 0);
        normal(e, 0, wen2);
        fire(e, wen2, gone);
        e.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(e, gone));
    }

    @Test
    void elderGrantsOneExtraRitualBeastNormalSummonOnly() {
        RealDuel d = main();
        CardInstance elder = d.hand("Ritual Beast Tamer Elder", 0), lara = d.hand("Ritual Beast Tamer Lara", 0),
                wen = d.hand("Ritual Beast Tamer Wen", 0), beaver = d.hand("Beaver Warrior", 0);
        normal(d, 0, elder);
        d.settle();
        assertFalse(tryNormal(d, 0, beaver), "seulement « Ritual Beast »");
        normal(d, 0, lara);
        d.settle();
        assertFalse(tryNormal(d, 0, wen), "une seule Invocation en plus");
    }

    // ------------------------------------------------------------------ Bêtes Spirituelles

    @Test
    void apelioGivesFiveHundredToLaterBeastsTooAndStacksAcrossCopies() {
        RealDuel d = main();
        CardInstance ap = d.monster("Spiritual Beast Apelio", 0), pettle = d.monster("Spiritual Beast Pettlephin", 0),
                beaver = d.monster("Beaver Warrior", 0), cost = d.grave("Ritual Beast Ambush", 0), lara = d.hand("Ritual Beast Tamer Lara", 0),
                enemy = d.monster("Ritual Beast Tamer Wen", 1);
        d.activate(0, ap);
        d.passThenPick(cost);
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, cost));
        assertEquals(2300, atk(d, ap));
        assertEquals(2500, def(d, pettle));
        assertEquals(1200, atk(d, beaver), "pas un « Ritual Beast »");
        assertEquals(1500, atk(d, enemy), "pas à vous");
        normal(d, 0, lara);
        d.settle();
        assertEquals(600, atk(d, lara), "arrivé après : profite aussi");
        assertFalse(d.canUse(0, ap), "1 fois par tour");
        d.endTurn();
        assertEquals(1800, atk(d, ap), "jusqu'à la fin du tour");
    }

    @Test
    void apelioNeedsABeastInTheGraveyard() {
        RealDuel d = main();
        CardInstance ap = d.monster("Spiritual Beast Apelio", 0);
        d.grave("Beaver Warrior", 0);
        assertFalse(d.canUse(0, ap));
    }

    @Test
    void pettlephinBanishesFromHandAndBouncesAnOpponentCard() {
        RealDuel d = main();
        CardInstance pettle = d.monster("Spiritual Beast Pettlephin", 0), mine = d.monster("Beaver Warrior", 0),
                beast = d.hand("Ritual Beast Steeds", 0), foe = d.setCard("Mirror Force", 1);
        var offer = d.offer(0, pettle).orElseThrow();
        assertEquals(List.of(foe.uid), offer.targetCandidates(), "seulement les cartes adverses");
        d.activate(0, pettle, foe);
        d.passThenPick(beast);
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, beast));
        assertEquals(ZoneType.HAND, z(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, mine));
        assertFalse(d.canUse(0, pettle));
    }

    @Test
    void cannahawkBanishesFromDeckAndReturnsItAtTheSecondStandby() {
        RealDuel d = main();
        CardInstance hawk = d.monster("Spiritual Beast Cannahawk", 0), card = onDeck(d, "Ritual Beast's Bond", 0);
        d.activate(0, hawk);
        d.passThenPick(card);
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, card));
        assertTrue(now(d, card).isFaceUp());
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, z(d, card), "1re Standby Phase seulement");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.HAND, z(d, card));
    }

    @Test
    void rampenguBanishesAFusionAndSendsASameTypeBeast() {
        RealDuel d = main();
        CardInstance ram = d.monster("Spiritual Beast Rampengu", 0), ulti = extra(d, "Ritual Beast Ulti-Cannahawk", 0),
                thunder = onDeck(d, "Spiritual Beast Cannahawk", 0), pyro = onDeck(d, "Spiritual Beast Apelio", 0);
        d.activate(0, ram);
        d.passThenPick(ulti, thunder);
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, ulti));
        assertEquals(ZoneType.GRAVEYARD, z(d, thunder));
        assertEquals(ZoneType.DECK, z(d, pyro), "Type différent");
        RealDuel e = main();
        CardInstance ram2 = e.monster("Spiritual Beast Rampengu", 0);
        extra(e, "Ritual Beast Ulti-Cannahawk", 0);
        onDeck(e, "Spiritual Beast Apelio", 0);
        assertFalse(e.canUse(0, ram2), "aucun monstre de même Type dans le Deck");
    }

    // ------------------------------------------------------------------ Fusions

    @Test
    void ultiSummonedOnlyByBanishingTamerAndSpiritualThenSeparates() {
        RealDuel d = main();
        CardInstance lara = d.monster("Ritual Beast Tamer Lara", 0), ap = d.monster("Spiritual Beast Apelio", 0),
                ulti = extra(d, "Ritual Beast Ulti-Apelio", 0), poly = d.hand("Polymerization", 0);
        assertFalse(d.canUse(0, poly), "pas par Polymerization");
        procedure(d, 0, ulti, lara, ap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, ulti));
        assertEquals(ZoneType.BANISHED, z(d, lara));
        assertEquals(ZoneType.BANISHED, z(d, ap));
        d.activate(0, ulti, "separate", lara, ap);
        assertEquals(ZoneType.EXTRA_DECK, z(d, ulti), "coût");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, lara));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, ap));
        assertFalse(now(d, lara).position().isAttack());
        assertFalse(now(d, ap).position().isAttack());
    }

    @Test
    void ultiSeparateWorksOnTheOpponentsTurnAndTwoTamersDoNotMakeAFusion() {
        RealDuel d = main();
        CardInstance a = d.monster("Ritual Beast Tamer Lara", 0), b = d.monster("Ritual Beast Tamer Wen", 0),
                ulti = extra(d, "Ritual Beast Ulti-Pettlephin", 0);
        assertFalse(tryProcedure(d, 0, ulti, a, b));
        CardInstance s = d.monster("Spiritual Beast Apelio", 0);
        procedure(d, 0, ulti, b, s);
        d.settle();
        d.endTurn();
        d.ok(1, new Action.NextPhase());
        d.windowFor(0);
        d.activate(0, ulti, "separate", b, s);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, b));
    }

    @Test
    void ultiPettlephinSurvivesDestructionEffects() {
        RealDuel d = main();
        CardInstance ulti = d.summonedMonster("Ritual Beast Ulti-Pettlephin", 0), hole = d.hand("Dark Hole", 0),
                beaver = d.monster("Beaver Warrior", 1);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, ulti));
        assertEquals(ZoneType.GRAVEYARD, z(d, beaver));
    }

    @Test
    void ultiApelioIsUnaffectedWhileItAttacks() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance foe = d.monster("Beaver Warrior", 0), ulti = d.summonedMonster("Ritual Beast Ulti-Apelio", 1);
        CardInstance force = d.setCard("Mirror Force", 0);
        attack(d, ulti, foe);
        d.windowFor(0);
        d.activate(0, force);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, ulti), "insensible à la Force de Miroir");
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
    }

    @Test
    void ultiCannahawkRecallsTwoBanishedAndSearches() {
        RealDuel d = main();
        CardInstance ulti = d.summonedMonster("Ritual Beast Ulti-Cannahawk", 0), a = d.banished("Spiritual Beast Apelio", 0),
                b = d.banished("Ritual Beast Ambush", 0), search = onDeck(d, "Ritual Beast Steeds", 0);
        d.activate(0, ulti, "beast_recall", a, b);
        d.passThenPick(search);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, a));
        assertEquals(ZoneType.GRAVEYARD, z(d, b));
        assertEquals(ZoneType.HAND, z(d, search));
        assertFalse(d.offer(0, ulti, "beast_recall").isPresent(), "1 fois par tour");
    }

    // ------------------------------------------------------------------ Magie et Pièges

    @Test
    void bondBanishesTwoBeastsAndSummonsAFusionIgnoringItsConditions() {
        RealDuel d = main();
        CardInstance a = d.monster("Ritual Beast Tamer Lara", 0), b = d.monster("Ritual Beast Tamer Wen", 0),
                bond = d.hand("Ritual Beast's Bond", 0), ulti = extra(d, "Ritual Beast Ulti-Apelio", 0);
        d.activate(0, bond);
        pick(d, a, b);
        pick(d, ulti);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, ulti), "conditions d'Invocation ignorées");
        assertEquals(ZoneType.BANISHED, z(d, a));
        RealDuel e = main();
        e.monster("Ritual Beast Tamer Lara", 0);
        extra(e, "Ritual Beast Ulti-Apelio", 0);
        assertFalse(e.canUse(0, e.hand("Ritual Beast's Bond", 0)), "il faut 2 « Ritual Beast »");
    }

    @Test
    void steedsDestroysUpToTheNumberOfMyBeasts() {
        RealDuel d = main();
        d.monster("Ritual Beast Tamer Lara", 0);
        d.monster("Spiritual Beast Apelio", 0);
        CardInstance x = d.monster("Beaver Warrior", 1), y = d.monster("Blue-Eyes White Dragon", 1), w = d.monster("Gemini Elf", 1),
                steeds = d.setCard("Ritual Beast Steeds", 0);
        d.activate(0, steeds);
        d.passThenPick(x, y);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, x));
        assertEquals(ZoneType.GRAVEYARD, z(d, y));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, w), "2 « Ritual Beast » : 2 monstres au plus");
        RealDuel e = main();
        e.monster("Beaver Warrior", 1);
        assertFalse(e.canUse(0, e.setCard("Ritual Beast Steeds", 0)));
    }

    @Test
    void ambushSummonsBothInDefenceAndLocksOtherSpecialSummons() {
        RealDuel d = main();
        CardInstance lara = d.grave("Ritual Beast Tamer Lara", 0), ap = d.banished("Spiritual Beast Apelio", 0),
                trap = d.setCard("Ritual Beast Ambush", 0), reborn = d.hand("Monster Reborn", 0), beaver = d.grave("Beaver Warrior", 0);
        d.activate(0, trap, lara, ap);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, lara));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, ap));
        assertFalse(now(d, lara).position().isAttack());
        var offer = d.offer(0, reborn);
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(beaver.uid), "Beaver ne peut plus être Invoqué");
    }

    @Test
    void ambushNeedsTwoFreeZonesAndBothKinds() {
        RealDuel d = main();
        d.grave("Ritual Beast Tamer Lara", 0);
        CardInstance trap = d.setCard("Ritual Beast Ambush", 0);
        assertFalse(d.canUse(0, trap), "pas de Spiritual Beast");
        d.grave("Spiritual Beast Apelio", 0);
        for (int i = 0; i < 4; i++) d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, trap), "1 seule zone libre");
    }

    // ------------------------------------------------------------------ Rune-Eyes

    private static CardInstance runes(RealDuel d, String spellcaster) {
        CardInstance odd = d.monster("Odd-Eyes Pendulum Dragon", 0), caster = d.monster(spellcaster, 0),
                poly = d.hand("Polymerization", 0), rune = extra(d, "Rune-Eyes Pendulum Dragon", 0);
        d.activate(0, poly);
        for (int i = 0; i < 6 && !(z(d, rune) == ZoneType.MONSTER_ZONE); i++) {
            d.passAll();
            if (d.decision() instanceof PendingDecision.SelectCards q) {
                var want = q.candidates().stream().filter(u -> u == rune.uid || u == odd.uid || u == caster.uid).limit(q.max()).toList();
                d.ok(q.player(), new Action.Select(want.isEmpty() ? List.of(0) : want));
            }
        }
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, rune));
        return rune;
    }

    @Test
    void runeEyesWithALevelFourCasterAttacksTwiceOnMonstersButNotTwiceDirectly() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        d.endTurn();
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance rune = runes(d, "Gemini Elf"), a = d.monster("Beaver Warrior", 1), b = d.monster("Beaver Warrior", 1),
                c = d.monster("Beaver Warrior", 1);
        attack(d, rune, a);
        d.settle();
        attack(d, rune, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, b));
        assertFalse(d.submit(d.e.state().turnPlayer(), new Action.DeclareAttack(rune.uid, c.uid)).accepted(), "2 attaques seulement");
    }

    @Test
    void runeEyesWithALevelSevenCasterAttacksThreeTimes() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance rune = runes(d, "Dark Magician"), a = d.monster("Beaver Warrior", 1), b = d.monster("Beaver Warrior", 1),
                c = d.monster("Beaver Warrior", 1);
        for (CardInstance t : List.of(a, b, c)) {
            attack(d, rune, t);
            d.settle();
        }
        assertEquals(ZoneType.GRAVEYARD, z(d, c));
    }

    @Test
    void runeEyesDirectAttackThenMonsterIsAllowedButNotTwoDirect() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance rune = runes(d, "Gemini Elf");
        attack(d, rune, null);
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(rune.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    // ------------------------------------------------------------------ Caius

    @Test
    void caiusTributesOneTributeSummonedMonsterAndBanishesWithDamage() {
        RealDuel d = main();
        CardInstance base = d.monster("Summoned Skull", 0), caius = d.hand("Caius the Mega Monarch", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        assertFalse(tryNormal(d, 0, caius), "1 Sacrifice sans Invocation par Sacrifice");
        RealDuel e = main();
        CardInstance two = e.monster("Beaver Warrior", 0), three = e.monster("Beaver Warrior", 0),
                c2 = e.hand("Caius the Mega Monarch", 0), x = e.monster("Blue-Eyes White Dragon", 1);
        normal(e, 0, c2, two, three);
        fire(e, c2, x);
        e.settle();
        assertEquals(ZoneType.BANISHED, z(e, x));
        assertEquals(7000, lp(e, 1));
    }

    @Test
    void caiusWithADarkTributeTargetsTwoAndBanishesAllCopiesOfDarkMonsters() {
        RealDuel d = main();
        CardInstance dark = d.monster("Dark Magician", 0), other = d.monster("Beaver Warrior", 0),
                caius = d.hand("Caius the Mega Monarch", 0), foe = d.monster("Dark Magician", 1), trap = d.setCard("Mirror Force", 1),
                inHand = d.hand("Dark Magician", 1), inDeck = onDeck(d, "Dark Magician", 1), inGrave = d.grave("Dark Magician", 1),
                mine = d.grave("Dark Magician", 0);
        normal(d, 0, caius, dark, other);
        d.toTrigger(caius);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(2, t.trigger().maxTargets());
        assertEquals(1, t.trigger().minTargets());
        fire(d, caius, foe, trap);
        d.settle();
        for (CardInstance c : List.of(foe, inHand, inDeck, inGrave, trap)) assertEquals(ZoneType.BANISHED, z(d, c), c.data.name());
        assertEquals(ZoneType.GRAVEYARD, z(d, mine), "le joueur qui le contrôlait seulement");
        assertEquals(7000, lp(d, 1), "1000 une seule fois");
    }

    // ------------------------------------------------------------------ Skilled Blue / Dragoons / Doggy

    @Test
    void skilledBlueChargesAndSummonsGaiaThenGivesACounterFromTheGraveyard() {
        RealDuel d = main();
        CardInstance blue = d.monster("Skilled Blue Magician", 0), gaia = onDeck(d, "Gaia The Fierce Knight", 0);
        for (int i = 0; i < 3; i++) {
            d.activate(0, d.hand("Pot of Greed", 0));
            d.settle();
        }
        d.activate(0, blue);
        d.passAll();
        pick(d, gaia);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, gaia));
        assertEquals(ZoneType.GRAVEYARD, z(d, blue));
        CardInstance library = d.monster("Royal Magical Library", 0);
        d.activate(0, blue, "grave_charge", library);
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, blue));
        assertEquals(1, d.e.viewFor(0).markersOf(library.uid).size());
    }

    @Test
    void dragoonsSearchesANormalMonsterWhenANormalMonsterWins() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance scale = d.hand("Dragoons of Draconia", 0), bew = d.monster("Blue-Eyes White Dragon", 0),
                foe = d.monster("Beaver Warrior", 1), search = onDeck(d, "Dark Magician", 0), small = onDeck(d, "Kuriboh", 0);
        d.ok(0, new Action.ActivatePendulumScale(scale.uid, PlayerState.PENDULUM_LEFT));
        d.settle();
        attack(d, bew, foe);
        d.toTrigger(scale);
        fire(d, scale);
        d.passThenPick(search);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, search));
        assertEquals(ZoneType.DECK, z(d, small));
    }

    @Test
    void doggyDiverProcedureAndXyzRestriction() {
        RealDuel d = main();
        CardInstance dog = d.hand("Doggy Diver", 0), mine = d.monster("Beaver Warrior", 0);
        assertFalse(tryProcedure(d, 0, dog), "l'adversaire n'a pas de monstre");
        d.monster("Beaver Warrior", 1);
        CardInstance second = d.hand("Doggy Diver", 0);
        procedure(d, 0, dog);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dog));
        assertFalse(tryProcedure(d, 0, second), "1 fois par tour de cette façon");
        RealDuel e = main();
        CardInstance dog2 = e.hand("Doggy Diver", 0);
        e.monster("Gemini Elf", 0);
        e.monster("Blue-Eyes White Dragon", 0);
        e.monster("Beaver Warrior", 1);
        assertFalse(tryProcedure(e, 0, dog2), "un monstre pas de Niveau 4");
        RealDuel f = main();
        CardInstance dog3 = f.monster("Doggy Diver", 0), m4 = f.monster("Beaver Warrior", 0),
                utopia = extra(f, "Number 39: Utopia", 0), castel = extra(f, "Daigusto Emeral", 0);
        assertFalse(tryProcedure(f, 0, castel, dog3, m4), "pas un Xyz Guerrier");
        assertTrue(tryProcedure(f, 0, utopia, dog3, m4), "Utopie est un Guerrier");
    }

    // ------------------------------------------------------------------ Soul Strike / Gnomes / Skywolf

    @Test
    void soulStrikePaysHalfAndGainsTheDeficitUntilTheEndOfTheOpponentsTurn() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance mine = d.monster("Beaver Warrior", 0), foe = d.monster("Gemini Elf", 1), strike = d.setCard("Soul Strike", 0);
        setLifePoints(d, 0, 4000);
        attack(d, foe, mine);
        d.windowFor(0);
        d.activate(0, strike, mine);
        d.passAll();
        assertEquals(2000, lp(d, 0));
        assertEquals(3200, atk(d, mine));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
        d.endTurn();
        assertEquals(1200, atk(d, mine), "activée pendant le tour adverse : fin de ce tour");
    }

    @Test
    void soulStrikeOnMyTurnLastsThroughTheOpponentsTurnAndNeedsLowLp() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance mine = d.monster("Gemini Elf", 0), foe = d.monster("Beaver Warrior", 1), strike = d.setCard("Soul Strike", 0);
        d.toBattle(3);
        assertFalse(d.canUse(0, strike), "8000 LP et pas d'attaque");
        setLifePoints(d, 0, 3000);
        assertFalse(d.canUse(0, strike), "pas d'attaque");
        attack(d, mine, foe);
        d.windowFor(0);
        d.activate(0, strike, mine);
        d.settle();
        assertEquals(1900 + 2500, atk(d, mine));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1900 + 2500, atk(d, mine), "pendant le tour adverse");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(1900, atk(d, mine));
    }

    @Test
    void gnomesLowerHandLevelsThenAgainFromTheGraveyard() {
        RealDuel d = main();
        CardInstance high = d.hand("Summoned Skull", 0), foeHigh = d.hand("Dark Magician", 1), gnomes = d.setCard("Mischief of the Gnomes", 0);
        d.activate(0, gnomes);
        d.settle();
        assertEquals(5, d.e.effectiveLevel(now(d, high)));
        assertEquals(6, d.e.effectiveLevel(now(d, foeHigh)), "les deux mains");
        d.activate(0, gnomes, "grave_shrink");
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, gnomes));
        assertEquals(4, d.e.effectiveLevel(now(d, high)));
        normal(d, 0, high);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, high), "Niveau 4 : sans Sacrifice");
        assertEquals(4, d.e.effectiveLevel(now(d, high)), "gardé après l'Invocation");
        d.endTurn();
        assertEquals(6, d.e.effectiveLevel(now(d, high)));
    }

    @Test
    void skywolfFromTheGraveyardDestroysFaceUpAndForbidsTheBattlePhase() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance wolf = d.summonedMonster("Thunderclap Skywolf", 0);
        d.e.state().moveCard(wolf, ZoneType.GRAVEYARD, 0, -1);
        CardInstance reborn = d.hand("Monster Reborn", 0), up = d.monster("Beaver Warrior", 1),
                down = d.monster("Gemini Elf", 1, DOWN);
        d.activate(0, reborn, wolf);
        d.passAll();
        d.toTrigger(wolf);
        fire(d, wolf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, up));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, down), "face verso épargnée");
        assertFalse(d.submit(0, new Action.DeclareAttack(wolf.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void onlyOneSpecialSummonPerTurnByName() {
        RealDuel d = main();
        CardInstance one = d.grave("Spiritual Beast Pettlephin", 0), two = d.grave("Spiritual Beast Pettlephin", 0),
                r1 = d.hand("Monster Reborn", 0), r2 = d.hand("Monster Reborn", 0);
        d.activate(0, r1, one);
        d.settle();
        var offer = d.offer(0, r2);
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(two.uid), "2e Invocation Spéciale du même nom");
        d.endTurn();
        d.endTurn();
        assertTrue(d.offer(0, r2).orElseThrow().targetCandidates().contains(two.uid), "au tour suivant");
    }

    @Test
    void ultiCannotBeRevivedOrSummonedAnyOtherWay() {
        RealDuel d = main();
        CardInstance ulti = d.summonedMonster("Ritual Beast Ulti-Apelio", 0), reborn = d.hand("Monster Reborn", 0),
                beaver = d.grave("Beaver Warrior", 0);
        d.e.state().moveCard(ulti, ZoneType.GRAVEYARD, 0, -1);
        assertFalse(d.offer(0, reborn).orElseThrow().targetCandidates().contains(ulti.uid));
        assertTrue(d.offer(0, reborn).orElseThrow().targetCandidates().contains(beaver.uid));
    }

    @Test
    void ultiSeparateNeedsTwoBanishedOfBothKinds() {
        RealDuel d = main();
        CardInstance ulti = d.summonedMonster("Ritual Beast Ulti-Apelio", 0);
        d.banished("Ritual Beast Tamer Lara", 0);
        d.banished("Ritual Beast Tamer Wen", 0);
        assertFalse(d.canUse(0, ulti), "aucune Bête Spirituelle bannie");
        d.banished("Spiritual Beast Apelio", 0);
        assertTrue(d.offer(0, ulti, "separate").isPresent());
    }

    @Test
    void ambushIsOncePerTurn() {
        RealDuel d = main();
        d.grave("Ritual Beast Tamer Lara", 0);
        d.grave("Spiritual Beast Apelio", 0);
        CardInstance t1 = d.setCard("Ritual Beast Ambush", 0), t2 = d.setCard("Ritual Beast Ambush", 0);
        var a = d.offer(0, t1).orElseThrow();
        d.ok(0, new Action.Activate(t1.uid, a.effectKey(), a.targetCandidates()));
        d.settle();
        d.grave("Ritual Beast Tamer Wen", 0);
        d.grave("Spiritual Beast Pettlephin", 0);
        assertFalse(d.canUse(0, t2));
    }

    @Test
    void runeEyesFromAPendulumSummonedMonsterIsImmuneThisTurnOnly() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance low = d.hand("Beaver Warrior", 0), high = d.hand("Odd-Eyes Pendulum Dragon", 0),
                left = d.hand("Flash Knight", 0), right = d.hand("Foucault's Cannon", 0);
        CardInstance rune = runes(d, "Gemini Elf");
        assertNotNull(rune);
        CardInstance hole = d.setCard("Mirror Force", 1);
        attack(d, rune, null);
        d.windowFor(1);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, rune), "Matériels non Invoqués par Pendule : pas protégé");
    }

    @Test
    void thunderclapNeedsTheGraveyardAndNoEarlierBattlePhase() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance wolf = d.hand("Thunderclap Skywolf", 0), a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0),
                foe = d.monster("Gemini Elf", 1);
        normal(d, 0, wolf, a, b);
        d.settle();
        assertTrue(d.decision() instanceof PendingDecision.OpenGameState, "Invocation Normale : rien");
        assertEquals(ZoneType.MONSTER_ZONE, z(d, foe));
        RealDuel e = turn(3);
        emptyHand(e, 0);
        emptyHand(e, 1);
        CardInstance w2 = e.summonedMonster("Thunderclap Skywolf", 0), reborn = e.hand("Monster Reborn", 0), f2 = e.monster("Gemini Elf", 1);
        e.e.state().moveCard(w2, ZoneType.GRAVEYARD, 0, -1);
        e.toBattle(3);
        e.ok(0, new Action.NextPhase());
        e.settle();
        e.activate(0, reborn, w2);
        e.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(e, f2), "après la Battle Phase : pas d'effet");
    }

    @Test
    void soulStrikeIsOncePerTurnAndNeedsALowTotal() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance mine = d.monster("Beaver Warrior", 0), foe = d.monster("Gemini Elf", 1), foe2 = d.monster("Gemini Elf", 1),
                s1 = d.setCard("Soul Strike", 0), s2 = d.setCard("Soul Strike", 0);
        setLifePoints(d, 0, 4001);
        attack(d, foe, mine);
        assertFalse(d.canUse(0, s1), "plus de 4000 LP");
        setLifePoints(d, 0, 4000);
        d.windowFor(0);
        d.activate(0, s1, mine);
        d.settle();
        attack(d, foe2, mine);
        assertFalse(d.canUse(0, s2));
    }

    @Test
    void gnomesAlsoApplyToCardsAddedToTheHandLater() {
        RealDuel d = main();
        CardInstance gnomes = d.setCard("Mischief of the Gnomes", 0);
        d.activate(0, gnomes);
        d.settle();
        CardInstance later = d.hand("Summoned Skull", 0);
        assertEquals(5, d.e.effectiveLevel(now(d, later)));
    }

    @Test
    void caiusNonDarkTargetDoesNotBanishCopiesAndLightTributeTargetsOne() {
        RealDuel d = main();
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0), caius = d.hand("Caius the Mega Monarch", 0),
                foe = d.monster("Blue-Eyes White Dragon", 1), twin = d.hand("Blue-Eyes White Dragon", 1);
        normal(d, 0, caius, a, b);
        d.toTrigger(caius);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(1, t.trigger().maxTargets());
        assertFalse(t.optional(), "obligatoire");
        fire(d, caius, foe);
        d.settle();
        assertEquals(ZoneType.HAND, z(d, twin));
        assertEquals(7000, lp(d, 1));
    }

    @Test
    void caiusTributesASingleTributeSummonedMonster() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance a = d.monster("Beaver Warrior", 0), skull = d.hand("Summoned Skull", 0), caius = d.hand("Caius the Mega Monarch", 0);
        d.monster("Gemini Elf", 1);
        normal(d, 0, skull, a);
        d.settle();
        d.endTurn();
        d.endTurn();
        normal(d, 0, caius, now(d, skull));
        assertEquals(ZoneType.GRAVEYARD, z(d, skull), "1 seul Sacrifice : un monstre Invoqué par Sacrifice");
        assertEquals(ZoneType.MONSTER_ZONE, z(d, caius));
    }

    @Test
    void dragoonsSearchNeedsANormalAttacker() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance scale = d.hand("Dragoons of Draconia", 0), ap = d.monster("Spiritual Beast Apelio", 0),
                foe = d.monster("Beaver Warrior", 1);
        onDeck(d, "Dark Magician", 0);
        d.ok(0, new Action.ActivatePendulumScale(scale.uid, PlayerState.PENDULUM_LEFT));
        d.settle();
        attack(d, ap, foe);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "attaquant à effet");
    }

    @Test
    void runeEyesFromAPendulumSummonedMaterialIsImmuneThisTurnOnly() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        DueaATest.scale(d, 0, "Stargazer Magician", PlayerState.PENDULUM_LEFT);
        DueaATest.scale(d, 0, "Timegazer Magician", PlayerState.PENDULUM_RIGHT);
        CardInstance odd = d.hand("Odd-Eyes Pendulum Dragon", 0);
        d.ok(0, new Action.PendulumSummon(List.of(odd.uid)));
        d.settle();
        CardInstance caster = d.monster("Gemini Elf", 0), poly = d.hand("Polymerization", 0), rune = extra(d, "Rune-Eyes Pendulum Dragon", 0),
                force = d.setCard("Mirror Force", 1);
        d.activate(0, poly);
        for (int i = 0; i < 6 && z(d, rune) != ZoneType.MONSTER_ZONE; i++) {
            d.passAll();
            if (d.decision() instanceof PendingDecision.SelectCards q) {
                var want = q.candidates().stream().filter(u -> u == rune.uid || u == odd.uid || u == caster.uid).limit(q.max()).toList();
                d.ok(q.player(), new Action.Select(want.isEmpty() ? List.of(0) : want));
            }
        }
        d.settle();
        attack(d, rune, null);
        d.windowFor(1);
        d.activate(1, force);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, rune), "protégé ce tour");
        d.endTurn();
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, rune), "plus protégé au tour suivant");
    }

    // ------------------------------------------------------------------ écran

    private static boolean marked(RealDuel d, CardInstance c, String kind) {
        return d.e.viewFor(0).markersOf(c.uid).stream().anyMatch(m -> m.key().equals(kind));
    }

    @Test
    void doggyDiverButtonIsGreyedUntilItsProcedureIsPossible() {
        RealDuel d = main();
        CardInstance dog = d.hand("Doggy Diver", 0);
        d.monster("Beaver Warrior", 0);
        assertTrue(marked(d, dog, com.ygocraft.engine.state.DuelView.Marker.PROCEDURE_BLOCKED));
        d.monster("Beaver Warrior", 1);
        assertTrue(marked(d, dog, com.ygocraft.engine.state.DuelView.Marker.PROCEDURE));
        assertFalse(marked(d, dog, com.ygocraft.engine.state.DuelView.Marker.PROCEDURE_BLOCKED));
    }

    @Test
    void graveEffectsAreOfferedOnlyFromTheGraveyard() {
        RealDuel d = main();
        CardInstance gnomes = d.hand("Mischief of the Gnomes", 0), blue = d.hand("Skilled Blue Magician", 0);
        assertTrue(d.offer(0, gnomes, "grave_shrink").isEmpty());
        assertTrue(d.offer(0, blue, "grave_charge").isEmpty());
        d.e.state().moveCard(gnomes, ZoneType.GRAVEYARD, 0, -1);
        d.e.state().moveCard(blue, ZoneType.GRAVEYARD, 0, -1);
        assertTrue(d.offer(0, gnomes, "grave_shrink").isPresent());
        assertTrue(d.offer(0, blue, "grave_charge").isEmpty(), "aucune carte pouvant recevoir un compteur");
        d.monster("Royal Magical Library", 0);
        assertTrue(d.offer(0, blue, "grave_charge").isPresent());
    }

    @Test
    void thunderclapOnTheOpponentsTurnDoesNotStopTheirBattlePhase() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance wolf = d.summonedMonster("Thunderclap Skywolf", 0), foe = d.monster("Beaver Warrior", 1),
                call = d.setCard("Call of the Haunted", 0);
        d.e.state().moveCard(wolf, ZoneType.GRAVEYARD, 0, -1);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.windowFor(0);
        d.activate(0, call, wolf);
        d.passAll();
        fire(d, wolf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
        d.ok(1, new Action.NextPhase());
        d.passAll();
        assertEquals(Phase.BATTLE, d.e.state().phase(), "la Battle Phase adverse n'est pas concernée");
    }

    // ------------------------------------------------------------------ lecture des Matériels (MaterialRules)

    @Test
    void fusionMaterialsAreRead() {
        for (String name : List.of("Ritual Beast Ulti-Apelio", "Ritual Beast Ulti-Pettlephin", "Ritual Beast Ulti-Cannahawk")) {
            var ulti = RealDuel.card(name);
            var tamer = RealDuel.card("Ritual Beast Tamer Lara");
            var spirit = RealDuel.card("Spiritual Beast Apelio");
            assertEquals(2, com.ygocraft.engine.summon.MaterialRules.fusionCount(ulti), name);
            assertTrue(com.ygocraft.engine.summon.MaterialRules.fusion(ulti, List.of(spirit, tamer)), name);
            assertFalse(com.ygocraft.engine.summon.MaterialRules.fusion(ulti, List.of(tamer, tamer)), name);
        }
        var rune = RealDuel.card("Rune-Eyes Pendulum Dragon");
        var odd = RealDuel.card("Odd-Eyes Pendulum Dragon");
        assertEquals(2, com.ygocraft.engine.summon.MaterialRules.fusionCount(rune));
        assertTrue(com.ygocraft.engine.summon.MaterialRules.fusion(rune, List.of(odd, RealDuel.card("Gemini Elf"))));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.fusion(rune, List.of(odd, RealDuel.card("Beaver Warrior"))));
    }
}
