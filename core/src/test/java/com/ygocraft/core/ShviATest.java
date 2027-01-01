package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** SHVI lot A (et les cartes YS16 / MIL1 / PGL3 du lot). */
class ShviATest {
    private static final int L = PlayerState.PENDULUM_LEFT, R = PlayerState.PENDULUM_RIGHT;

    private static void attack(RealDuel d, CardInstance a, CardInstance target) {
        d.ok(d.e.state().turnPlayer(), new Action.DeclareAttack(a.uid, target == null ? Action.DeclareAttack.DIRECT : target.uid));
    }

    private static ZoneType z(RealDuel d, CardInstance c) { return zone(d, c); }

    // ------------------------------------------------------------------ Pendules

    @Test
    void sellshellRevivesAScaleWhenAPalDiesAndBoostsPendulums() {
        RealDuel d = clean(1);
        CardInstance crab = asScale(d, 0, "Performapal Sellshell Crab", L), other = asScale(d, 0, "Performapal Parrotrio", R);
        CardInstance pal = d.monster("Performapal Longphone Bull", 0), foe = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        attack(d, pal, foe);
        d.trigger(crab, other);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, other));

        RealDuel b = clean(1);
        CardInstance shell = b.monster("Performapal Sellshell Crab", 0), unicorn = b.monster("Performapal Odd-Eyes Unicorn", 0);
        b.monster("Performapal Longphone Bull", 0);
        CardInstance vanilla = b.monster("Beaver Warrior", 0);
        assertFalse(b.offer(0, shell, "crab_boost").orElseThrow().targetCandidates().contains(vanilla.uid));
        b.activate(0, shell, "crab_boost", unicorn);
        b.passAll();
        assertEquals(100 + 900, b.atk(unicorn));
        assertFalse(b.offer(0, shell, "crab_boost").isPresent(), "une fois par tour");
        b.endTurn();
        assertEquals(100, b.atk(unicorn));
    }

    @Test
    void lightPhoenixReplacesItsPartnerOnADirectAttackAndTributesToBoost() {
        RealDuel d = clean(1);
        CardInstance ph = asScale(d, 0, "Performapal Odd-Eyes Light Phoenix", L), other = asScale(d, 0, "Performapal Parrotrio", R);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        attack(d, foe, null);
        d.trigger(ph);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, ph));
        assertNotEquals(ZoneType.SPELL_TRAP_ZONE, z(d, other));

        RealDuel b = clean(1);
        CardInstance q = b.monster("Performapal Odd-Eyes Light Phoenix", 0), pal = b.monster("Performapal Longphone Bull", 0);
        b.activate(0, q, "phoenix_boost", pal);
        b.passAll();
        assertEquals(ZoneType.EXTRA_DECK, z(b, q));
        assertEquals(2600, b.atk(pal));
        b.endTurn();
        assertEquals(1600, b.atk(pal));
    }

    @Test
    void unicornAddsOriginalAtkOnceAndHealsOnSummon() {
        RealDuel d = clean(1);
        CardInstance uni = asScale(d, 0, "Performapal Odd-Eyes Unicorn", L);
        CardInstance odd = d.monster("Odd-Eyes Pendulum Dragon", 0), bull = d.monster("Performapal Longphone Bull", 0);
        d.toBattle(3);
        attack(d, odd, null);
        d.trigger(uni, bull);
        d.resolveChain();
        assertEquals(2500 + 1600, d.atk(odd));
        d.passAll();
        d.endTurn();
        assertEquals(2500, d.atk(odd));

        RealDuel h = clean(1);
        CardInstance gone = h.grave("Performapal Longphone Bull", 0), u = h.hand("Performapal Odd-Eyes Unicorn", 0);
        int before = h.lp(0);
        normal(h, 0, u);
        h.trigger(u, gone);
        h.passAll();
        assertEquals(before + 1600, h.lp(0));
    }

    @Test
    void firefluxNegatesTheAttackAndMutesSpellTrapsWhileAPalAttacks() {
        RealDuel d = clean(1);
        CardInstance fire = asScale(d, 0, "Performapal Fireflux", L), food = d.monster("Performapal Longphone Bull", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        attack(d, foe, food);
        d.trigger(fire);
        d.choose(food);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, z(d, food));
        assertNotEquals(Phase.BATTLE, d.e.state().phase());

        RealDuel b = clean(1);
        b.monster("Performapal Fireflux", 0);
        CardInstance pal = b.monster("Performapal Longphone Bull", 0), other = b.monster("Beaver Warrior", 0);
        CardInstance trap = b.setCard("Mirror Force", 1);
        b.toBattle(3);
        attack(b, pal, null);
        assertFalse(b.canUse(1, trap), "Piège bloqué pendant l'attaque d'un Performapal");
        b.passAll();
        attack(b, other, null);
        b.windowFor(1);
        assertTrue(b.canUse(1, trap), "un autre monstre ne bloque rien");
    }

    @Test
    void sleightHandTributesANonPendulumPalAndDestroys() {
        RealDuel d = clean(1);
        CardInstance s = d.hand("Performapal Sleight Hand Magician", 0), pend = d.monster("Performapal Parrotrio", 0);
        assertThrows(AssertionError.class, () -> procedure(d, 0, s, pend));
        CardInstance bull = d.monster("Performapal Longphone Bull", 0);
        procedure(d, 0, s, bull);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, s));
        assertEquals(ZoneType.GRAVEYARD, z(d, bull));
        CardInstance cost = d.hand("Kuriboh", 0), foe = d.monster("Summoned Skull", 1);
        d.activate(0, s, "sleight_break", foe);
        d.choose(cost);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
        assertFalse(d.offer(0, s, "sleight_break").isPresent());
    }

    @Test
    void kingBearRecoversABigMonsterInTheEndPhaseOfTheTurnItWasActivated() {
        RealDuel d = clean(1);
        CardInstance big = d.grave("Blue-Eyes White Dragon", 0), bear = asScale(d, 0, "Performapal King Bear", L);
        d.ok(0, new Action.NextPhase());
        d.trigger(bear);
        d.choose(big);
        d.passAll();
        assertEquals(ZoneType.HAND, z(d, big));
        assertNotEquals(ZoneType.SPELL_TRAP_ZONE, z(d, bear));
    }

    @Test
    void kingBearResistsSpellsAndGrowsOnlyInYourBattlePhase() {
        RealDuel d = clean(1);
        CardInstance bear = d.monster("Performapal King Bear", 0), hole = d.hand("Dark Hole", 0);
        d.monster("Performapal Longphone Bull", 0);
        assertEquals(2200, d.atk(bear));
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, bear));
        d.toBattle(3);
        assertEquals(2300, d.atk(bear));
    }

    @Test
    void swincobraMillsAttacksDirectlyThenTurnsToDefense() {
        RealDuel d = clean(1);
        CardInstance scaleCobra = asScale(d, 0, "Performapal Swincobra", L), cobra = d.monster("Performapal Swincobra", 0);
        d.monster("Summoned Skull", 1);
        d.toBattle(3);
        int deck = d.e.state().player(1).deck().size();
        attack(d, cobra, null);
        d.trigger(scaleCobra);
        d.passAll();
        assertEquals(deck - 1, d.e.state().player(1).deck().size());
        d.endTurn();
        assertTrue(now(d, cobra).position().isDefense());
    }

    @Test
    void momoncarpetHalvesDamageAndDiesAlone() {
        RealDuel d = clean(1);
        CardInstance carpet = asScale(d, 0, "Performapal Momoncarpet", L);
        d.settle();
        assertNotEquals(ZoneType.SPELL_TRAP_ZONE, z(d, carpet), "seul : détruit");

        RealDuel b = clean(1);
        asScale(b, 0, "Performapal Parrotrio", L);
        CardInstance c2 = asScale(b, 0, "Performapal Momoncarpet", R), foe = b.monster("Summoned Skull", 1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(b, c2));
        b.toBattle(2);
        int before = b.lp(0);
        attack(b, foe, null);
        b.passAll();
        assertEquals(before - 1250, b.lp(0));
    }

    @Test
    void momoncarpetFlipsToDestroyASetCardAndHidesWhenSpecialSummoned() {
        RealDuel d = clean(1);
        CardInstance carpet = d.monster("Performapal Momoncarpet", 0, BattlePosition.FACE_DOWN_DEFENSE), set = d.setCard("Mirror Force", 1);
        d.endTurn();
        d.endTurn();
        d.ok(0, new Action.FlipSummon(carpet.uid));
        d.trigger(carpet, set);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, z(d, set));

        RealDuel s = clean(1);
        CardInstance c = s.grave("Performapal Momoncarpet", 0), reborn = s.hand("Monster Reborn", 0);
        s.activate(0, reborn, c);
        s.trigger(c);
        s.passAll();
        assertFalse(now(s, c).isFaceUp());
    }

    @Test
    void parrotrioChangesScaleWithAPartnerAndRecruitsWhenDestroyed() {
        RealDuel d = clean(1);
        CardInstance parrot = asScale(d, 0, "Performapal Parrotrio", L);
        assertFalse(d.offer(0, parrot, "pend_parrot").isPresent());
        asScale(d, 0, "Performapal Fireflux", R);
        d.activate(0, parrot, "pend_parrot");
        d.passAll();
        assertEquals(7, d.e.pendulumScale(parrot.uid));

        RealDuel b = clean(1);
        CardInstance bird = b.monster("Performapal Parrotrio", 0), foe = b.monster("Summoned Skull", 1);
        CardInstance bull = onDeck(b, "Performapal Longphone Bull", 0);
        b.toBattle(3);
        attack(b, bird, foe);
        b.trigger(bird);
        b.choose(bull);
        b.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(b, bull));
    }

    @Test
    void longphoneSearchesANonPendulumPalOnSpecialSummonOnly() {
        RealDuel d = clean(1);
        CardInstance bull = d.grave("Performapal Longphone Bull", 0), want = onDeck(d, "Performapal Teeter Totter Hopper", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, bull);
        d.trigger(bull);
        d.choose(want);
        d.passAll();
        assertEquals(ZoneType.HAND, z(d, want));
    }

    @Test
    void hopperSwapsWithAGravePalAndComesBackWhenAPalIsDiscarded() {
        RealDuel d = clean(1);
        CardInstance hop = d.monster("Performapal Teeter Totter Hopper", 0), uni = d.grave("Performapal Odd-Eyes Unicorn", 0);
        d.ok(0, new Action.NextPhase());
        d.passAll();
        d.toTrigger(hop);
        assertEquals(1, d.e.state().player(0).monsters().size());
        d.trigger(hop, uni);
        d.passAll();
        assertEquals(ZoneType.HAND, z(d, uni));
        assertEquals(ZoneType.GRAVEYARD, z(d, hop));

        RealDuel b = clean(1);
        CardInstance g = b.grave("Performapal Teeter Totter Hopper", 0), food = b.hand("Performapal Longphone Bull", 0);
        CardInstance s = b.monster("Performapal Sleight Hand Magician", 0), foe = b.monster("Summoned Skull", 1);
        b.activate(0, s, "sleight_break", foe);
        b.choose(food);
        b.trigger(g);
        b.passAll();
        b.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(b, g));
    }

    @Test
    void dramaticTheaterBoostsPerTypeAndCallsAnOddEyes() {
        RealDuel d = clean(1);
        CardInstance th = d.hand("Performapal Dramatic Theater", 0);
        d.activate(0, th);
        d.passAll();
        CardInstance a = d.monster("Performapal Longphone Bull", 0);            // Bête
        d.monster("Performapal Fireflux", 0);                                   // Insecte
        d.monster("Performapal Parrotrio", 0);                                  // Bête Ailée
        assertEquals(1600 + 600, d.atk(a));
        assertFalse(d.offer(0, th, "theater_call").isPresent());
        CardInstance odd = onDeck(d, "Odd-Eyes Pendulum Dragon", 0);
        d.monster("Performapal Swincobra", 0);                                  // Reptile
        d.activate(0, th, "theater_call");
        d.passAll();
        d.choose(odd);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, z(d, odd));
    }

    @Test
    void showDownFlipsUpToTheNumberOfFaceUpSpells() {
        RealDuel e = clean(1);
        CardInstance t = e.setCard("Performapal Show Down", 0);
        CardInstance x = e.monster("Beaver Warrior", 1), y = e.monster("Summoned Skull", 1);
        asScale(e, 0, "Performapal Parrotrio", L);
        e.endTurn();
        e.endTurn();
        var o = e.offer(0, t).orElseThrow();
        assertFalse(e.submit(0, new Action.Activate(t.uid, o.effectKey(), java.util.List.of(x.uid, y.uid))).accepted(), "1 Magie = 1 cible");
        e.activate(0, t, x);
        e.passAll();
        assertFalse(now(e, x).isFaceUp());
        assertTrue(now(e, y).isFaceUp());
    }

    // ------------------------------------------------------------------ autres

    @Test
    void smileWorldCountsEveryMonsterAndBoostsFaceUpOnes() {
        RealDuel d = clean(1);
        CardInstance s = d.hand("Smile World", 0), a = d.monster("Beaver Warrior", 0);
        d.monster("Summoned Skull", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(0, s);
        d.passAll();
        assertEquals(1200 + 200, d.atk(a));
        d.endTurn();
        assertEquals(1200, d.atk(a));
    }

    @Test
    void ghostReaperBanishesEveryCopyFromTheOpposingExtraDeck() {
        RealDuel d = clean(1);
        CardInstance g = d.hand("Ghost Reaper & Winter Cherries", 0);
        CardInstance mine = extra(d, "Stardust Dragon", 0);
        CardInstance a = extra(d, "Stardust Dragon", 1), b = extra(d, "Stardust Dragon", 1), keep = extra(d, "Goyo Guardian", 1);
        assertFalse(d.canUse(0, g), "pas plus de monstres en face");
        d.monster("Beaver Warrior", 1);
        d.activate(0, g);
        d.passAll();
        d.choose(mine);
        d.choose();
        d.settle();
        assertEquals(ZoneType.BANISHED, z(d, a));
        assertEquals(ZoneType.BANISHED, z(d, b));
        assertEquals(ZoneType.EXTRA_DECK, z(d, keep));
        assertEquals(ZoneType.EXTRA_DECK, z(d, mine));
        assertEquals(ZoneType.GRAVEYARD, z(d, g));
    }

    @Test
    void holdingArmsLocksItsTargetAndCannotBeDestroyedMeanwhile() {
        RealDuel d = clean(1);
        CardInstance arms = d.hand("Holding Arms", 0), foe = d.monster("Summoned Skull", 1);
        normal(d, 0, arms);
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, z(d, foe), "le monstre ciblé n'est pas protégé");
        assertEquals(ZoneType.MONSTER_ZONE, z(d, arms), "Holding Arms résiste tant qu'il est là (destructions simultanées)");
        CardInstance hole2 = d.hand("Dark Hole", 0);
        d.activate(0, hole2);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, z(d, arms), "sans cible, il est destructible");

        RealDuel b = clean(1);
        CardInstance h = b.hand("Holding Arms", 0), s = b.monster("Summoned Skull", 1);
        normal(b, 0, h);
        b.settle();
        b.endTurn();
        b.ok(1, new Action.NextPhase());
        b.passAll();
        assertFalse(b.submit(1, new Action.DeclareAttack(s.uid, h.uid)).accepted());
    }

    @Test
    void tsukumoSlashAddsTheLifeDifferenceDuringDamageCalculation() {
        RealDuel d = clean(1);
        CardInstance slash = d.hand("Tsukumo Slash", 0), a = d.monster("Beaver Warrior", 0), foe = d.monster("Summoned Skull", 1);
        CardInstance typhoon = d.setCard("Mystical Space Typhoon", 0), judgment = d.setCard("Solemn Judgment", 1);
        d.e.state().setLifePoints(0, 2000);
        d.toBattle(3);
        int mine = d.lp(0), theirs = d.lp(1);
        attack(d, a, foe);
        for (int i = 0; i < 10 && !d.canUse(0, slash); i++) {
            assertNotEquals(com.ygocraft.engine.phase.DamageStepTiming.CALCULATION, d.e.state().damageTiming());
            d.ok(((com.ygocraft.engine.decision.PendingDecision.RespondWindow) d.decision()).player(), new Action.Pass());
        }
        assertEquals(com.ygocraft.engine.phase.DamageStepTiming.CALCULATION, d.e.state().damageTiming());
        assertFalse(d.canUse(0, typhoon), "pendant le calcul : rien d'autre qu'un effet « during damage calculation »");
        d.activate(0, slash);
        d.windowFor(1);
        assertTrue(d.canUse(1, judgment), "un Contre-Piège peut répondre");
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
        assertEquals(theirs - (1200 + (theirs - mine) - 2500), d.lp(1));
        assertEquals(1200, d.atk(a));
    }

    @Test
    void frostBlastDestroysSetCardsFromHandAndGraveyard() {
        RealDuel d = clean(1);
        CardInstance blast = d.hand("Frost Blast of the Monarchs", 0), set = d.setCard("Mirror Force", 1);
        d.monster("Summoned Skull", 0);
        assertFalse(d.canUse(0, blast), "DEF 1200");
        d.monster("Caius the Shadow Monarch", 0);
        d.activate(0, blast, set);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, z(d, set));
        CardInstance set2 = d.setCard("Mirror Force", 1);
        assertFalse(d.offer(0, blast, "grave_frost").isPresent(), "aucune autre Magie/Piège Monarch");
        CardInstance other = d.grave("The Monarchs Stormforth", 0);
        d.activate(0, blast, "grave_frost", set2);
        d.choose(other);
        d.passAll();
        assertEquals(ZoneType.BANISHED, z(d, blast));
        assertEquals(ZoneType.BANISHED, z(d, other));
        assertEquals(ZoneType.GRAVEYARD, z(d, set2));
    }

    @Test
    void dicelopsDiscardsAccordingToTheDie() {
        Set<String> seen = new HashSet<>();
        for (long seed = 1; seed < 80 && seen.size() < 3; seed++) {
            RealDuel d = new RealDuel(seed);
            d.advanceTo(1, Phase.MAIN1);
            emptyHand(d, 0);
            emptyHand(d, 1);
            CardInstance dice = d.monster("Dicelops", 0);
            d.hand("Kuriboh", 0);
            d.hand("Kuriboh", 0);
            d.hand("Kuriboh", 1);
            d.activate(0, dice);
            d.passAll();
            if (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards) d.settle();
            int die = d.log.stream().filter(e -> e instanceof DuelEvent.DiceRolled).map(e -> ((DuelEvent.DiceRolled) e).value()).findFirst().orElseThrow();
            int mine = d.handSize(0), theirs = d.handSize(1);
            if (die == 1) { assertEquals(2, mine); assertEquals(0, theirs); seen.add("1"); }
            else if (die == 6) { assertEquals(0, mine); assertEquals(1, theirs); seen.add("6"); }
            else { assertEquals(1, mine); assertEquals(1, theirs); seen.add("2-5"); }
        }
        assertEquals(3, seen.size());
    }

    @Test
    void unwaveringBondNegatesAPendulumEffectAndBanishesIt() {
        RealDuel d = clean(1);
        CardInstance bond = d.setCard("Unwavering Bond", 1);
        asScale(d, 0, "Performapal Fireflux", R);
        CardInstance parrot = asScale(d, 0, "Performapal Parrotrio", L);
        d.activate(0, parrot, "pend_parrot");
        d.windowFor(1);
        d.activate(1, bond);
        d.passAll();
        assertEquals(ZoneType.BANISHED, z(d, parrot));

        RealDuel m = clean(1);
        CardInstance b2 = m.setCard("Unwavering Bond", 1), crab = m.monster("Performapal Sellshell Crab", 0);
        m.activate(0, crab, "crab_boost", crab);
        m.windowFor(1);
        m.activate(1, b2);
        m.passAll();
        assertEquals(ZoneType.BANISHED, z(m, crab));
    }

    @Test
    void hopperStaysWhenItReachesTheGraveyardTogetherWithTheOtherPal() {
        RealDuel d = clean(1);
        CardInstance cd = d.hand("Card Destruction", 0), hop = d.hand("Performapal Teeter Totter Hopper", 0);
        d.hand("Performapal Longphone Bull", 0);
        d.activate(0, cd);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, hop));
    }

    @Test
    void dramaticTheaterNeedsExactlyFourPalTypes() {
        RealDuel d = clean(1);
        CardInstance th = d.hand("Performapal Dramatic Theater", 0);
        d.activate(0, th);
        d.passAll();
        onDeck(d, "Odd-Eyes Pendulum Dragon", 0);
        for (String n : new String[]{"Performapal Longphone Bull", "Performapal Fireflux", "Performapal Parrotrio",
                "Performapal Swincobra"}) d.monster(n, 0);
        assertTrue(d.offer(0, th, "theater_call").isPresent());
        d.monster("Performapal Sleight Hand Magician", 0);                       // 5e Type (Magicien)
        assertFalse(d.offer(0, th, "theater_call").isPresent());
    }
}
