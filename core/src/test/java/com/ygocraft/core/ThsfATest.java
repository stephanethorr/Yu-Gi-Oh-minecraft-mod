package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** THSF lot A : les Nekroz (Rituels, Sacrifices par effet, Kaleidoscope, Mirror). */
class ThsfATest {
    static RealDuel main() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    /** Répond aux questions en choisissant d'abord les cartes voulues ; les effets optionnels proposés sont activés. */
    static void run(RealDuel d, CardInstance... wanted) {
        for (int i = 0; i < 60; i++) {
            d.passAll();
            var x = d.decision();
            if (x instanceof PendingDecision.SelectCards q) {
                List<Integer> chosen = java.util.Arrays.stream(wanted).map(w -> w.uid).filter(q.candidates()::contains).limit(q.max()).toList();
                if (!q.optionKeys().isEmpty()) chosen = List.of(0);
                if (chosen.size() < q.min()) chosen = q.candidates().subList(0, q.min());
                d.ok(q.player(), new Action.Select(chosen));
            } else if (x instanceof PendingDecision.PlaceTrigger t) {
                var targets = java.util.Arrays.stream(wanted).map(w -> w.uid).filter(t.trigger().targetCandidates()::contains)
                        .limit(t.trigger().maxTargets()).toList();
                if (targets.size() < t.trigger().minTargets()) targets = t.trigger().targetCandidates().subList(0, t.trigger().minTargets());
                d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), targets));
            } else return;
        }
    }

    static ZoneType at(RealDuel d, CardInstance c) { return zone(d, c); }

    static void cast(RealDuel d, CardInstance spell, CardInstance... wanted) {
        d.activate(0, spell);
        run(d, wanted);
    }

    /** Monstre Synchro de l'adversaire (ou du joueur {@code p}) réellement Invoqué depuis l'Extra Deck à son tour. */
    static CardInstance goyo(RealDuel d, int p) {
        CardInstance tuner = d.monster("Krebons", p), other = d.monster("Beaver Warrior", p), goyo = extra(d, "Gaia Knight, the Force of Earth", p);
        d.synchro(p, goyo, tuner, other);
        d.passAll();
        return goyo;
    }

    static RealDuel opponentTurnWithGoyo(CardInstance[] out) {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        out[0] = goyo(d, 1);
        return d;
    }

    static boolean negated(RealDuel d, CardInstance c) {
        try {
            var m = d.e.getClass().getDeclaredMethod("effectsNegated", CardInstance.class);
            m.setAccessible(true);
            return (boolean) m.invoke(d.e, now(d, c));
        } catch (ReflectiveOperationException x) {
            throw new AssertionError(x);
        }
    }

    // ------------------------------------------------------------------ Shurit

    @Test
    void shuritAlonePaysAWholeNekrozRitualAndSearchesAWarriorOne() {
        RealDuel d = main();
        CardInstance cycle = d.hand("Nekroz Cycle", 0), shurit = d.hand("Shurit, Strategist of the Nekroz", 0);
        CardInstance trish = d.hand("Nekroz of Trishula", 0), wanted = d.deck("Nekroz of Brionac", 0), dragon = d.deck("Nekroz of Catastor", 0);
        cast(d, cycle, trish, shurit, wanted);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, trish), "Niveau 9 payé par le seul Shurit (Niveau 3)");
        assertEquals(ZoneType.GRAVEYARD, at(d, shurit));
        assertEquals(ZoneType.HAND, at(d, wanted), "Sacrifié par un effet : Rituel Guerrier ajouté");
        assertEquals(ZoneType.DECK, at(d, dragon), "un Rituel Dragon n'est pas proposé");
    }

    @Test
    void shuritAsACostIsNotTributedByACardEffect() {
        RealDuel d = main();
        CardInstance shurit = d.monster("Shurit, Strategist of the Nekroz", 0), enemy = d.monster("Gemini Elf", 1);
        d.deck("Nekroz of Brionac", 0);
        CardInstance tribute = d.setCard("Enemy Controller", 0);
        d.activate(0, tribute, "controller#control", enemy);
        run(d, shurit);
        assertTrue(d.where(0, ZoneType.HAND, c -> c.data.name().equals("Nekroz of Brionac")).isEmpty(), "coût, pas effet");
    }

    // ------------------------------------------------------------------ Great Sorcerer, Exa

    @Test
    void greatSorcererSearchesOnTributeAndOnlyUsesOneEffectPerTurn() {
        RealDuel d = main();
        CardInstance cycle = d.hand("Nekroz Cycle", 0), sorc = d.monster("Great Sorcerer of the Nekroz", 0);
        CardInstance uni = d.hand("Nekroz of Unicore", 0), found = d.deck("Nekroz of Valkyrus", 0), dump = d.deck("Shurit, Strategist of the Nekroz", 0);
        cast(d, cycle, uni, sorc, found);
        assertEquals(ZoneType.HAND, at(d, found));
        d.e.state().moveCard(sorc, ZoneType.BANISHED, 0, -1);
        d.passAll();
        assertEquals(ZoneType.DECK, at(d, dump));
    }

    @Test
    void greatSorcererBanishedDumpsANekrozButNotItself() {
        RealDuel d = main();
        CardInstance sorc = d.grave("Great Sorcerer of the Nekroz", 0), dump = d.deck("Shurit, Strategist of the Nekroz", 0);
        CardInstance other = d.deck("Great Sorcerer of the Nekroz", 0), seek = d.hand("Nekroz Mirror", 0);
        d.e.state().moveCard(seek, ZoneType.GRAVEYARD, 0, -1);
        CardInstance spell = d.deck("Nekroz Cycle", 0);
        d.activate(0, seek, "grave_nk_seek");
        run(d, sorc, spell, dump);
        assertEquals(ZoneType.BANISHED, at(d, sorc));
        assertEquals(ZoneType.HAND, at(d, spell));
        assertEquals(ZoneType.GRAVEYARD, at(d, dump));
        assertEquals(ZoneType.DECK, at(d, other), "exclu de l'envoi");
    }

    @Test
    void exaSearchesADragonRitualOnTributeThenBanishedRevivesABanishedNekroz() {
        RealDuel d = main();
        CardInstance cycle = d.hand("Nekroz Cycle", 0), exa = d.monster("Exa, Enforcer of the Nekroz", 0);
        CardInstance cata = d.hand("Nekroz of Catastor", 0), found = d.deck("Nekroz of Decisive Armor", 0);
        cast(d, cycle, cata, exa, found);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, cata), "exactement Niveau 5 avec Exa");
        assertEquals(ZoneType.HAND, at(d, found));

        RealDuel e = main();
        CardInstance exa2 = e.grave("Exa, Enforcer of the Nekroz", 0), back = e.banished("Shurit, Strategist of the Nekroz", 0);
        CardInstance rit = e.banished("Nekroz of Unicore", 0), mirror = e.grave("Nekroz Mirror", 0), spell = e.deck("Nekroz Cycle", 0);
        e.activate(0, mirror, "grave_nk_seek");
        run(e, exa2, spell, back);
        assertEquals(ZoneType.MONSTER_ZONE, at(e, back));
        assertEquals(ZoneType.BANISHED, at(e, rit), "un Monstre Rituel ne revient que par Rituel");
    }

    // ------------------------------------------------------------------ Clausolas, Brionac, Unicore, Catastor

    @Test
    void clausolasSearchesAndSealsAnExtraDeckMonster() {
        RealDuel d = main();
        CardInstance inHand = d.hand("Nekroz of Clausolas", 0), spell = d.deck("Nekroz Mirror", 0);
        d.activate(0, inHand, "nk_seek_spell");
        run(d, spell);
        assertEquals(ZoneType.HAND, at(d, spell));
        assertEquals(ZoneType.GRAVEYARD, at(d, inHand));

        CardInstance[] g = new CardInstance[1];
        RealDuel o = opponentTurnWithGoyo(g);
        CardInstance claus = o.monster("Nekroz of Clausolas", 0), normal = o.monster("Gemini Elf", 1);
        o.endTurn();
        var offer = o.offer(0, claus, "nk_seal").orElseThrow();
        assertEquals(List.of(g[0].uid), offer.targetCandidates(), "seulement le monstre de l'Extra Deck");
        o.activate(0, claus, "nk_seal", g[0]);
        o.passAll();
        assertEquals(0, o.atk(g[0]));
        o.endTurn();
        assertEquals(2600, o.atk(g[0]), "jusqu'à la fin du tour");
    }

    @Test
    void brionacSearchesAMonsterAndShufflesExtraDeckMonstersBack() {
        RealDuel d = main();
        CardInstance inHand = d.hand("Nekroz of Brionac", 0), mon = d.deck("Shurit, Strategist of the Nekroz", 0), self = d.deck("Nekroz of Brionac", 0);
        d.activate(0, inHand, "nk_seek_monster");
        run(d, mon);
        assertEquals(ZoneType.HAND, at(d, mon));
        assertEquals(ZoneType.DECK, at(d, self));

        CardInstance[] g = new CardInstance[1];
        RealDuel o = opponentTurnWithGoyo(g);
        o.endTurn();
        CardInstance brio = o.monster("Nekroz of Brionac", 0);
        var offer = o.offer(0, brio, "nk_shuffle").orElseThrow();
        assertEquals(2, offer.maxTargets());
        o.activate(0, brio, "nk_shuffle", g[0]);
        o.passAll();
        assertEquals(ZoneType.EXTRA_DECK, at(o, g[0]));
    }

    @Test
    void unicoreRecoversANekrozAndNegatesExtraDeckMonsters() {
        RealDuel d = main();
        CardInstance uni = d.hand("Nekroz of Unicore", 0), spell = d.grave("Nekroz Cycle", 0), other = d.grave("Nekroz of Unicore", 0);
        assertFalse(d.offer(0, uni, "nk_recover").orElseThrow().targetCandidates().contains(other.uid));
        d.activate(0, uni, "nk_recover", spell);
        d.passAll();
        assertEquals(ZoneType.HAND, at(d, spell));

        CardInstance[] g = new CardInstance[1];
        RealDuel o = opponentTurnWithGoyo(g);
        assertFalse(negated(o, g[0]));
        o.monster("Nekroz of Unicore", 0);
        assertTrue(negated(o, g[0]));
        CardInstance normal = o.monster("Gemini Elf", 1);
        assertFalse(negated(o, normal));
    }

    @Test
    void ritualNekrozNeverComeBackFromTheGraveyard() {
        RealDuel d = main();
        CardInstance cycle = d.hand("Nekroz Cycle", 0), uni = d.hand("Nekroz of Unicore", 0), tribute = d.monster("Beaver Warrior", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0), other = d.grave("Nekroz of Valkyrus", 0);
        cast(d, cycle, uni, tribute);
        d.e.state().moveCard(uni, ZoneType.GRAVEYARD, 0, -1);
        var targets = d.offer(0, reborn).map(a -> a.targetCandidates()).orElse(List.of());
        assertFalse(targets.contains(uni.uid), "même bien Invoqué");
        assertFalse(targets.contains(other.uid));
    }

    @Test
    void catastorDiscardRevivesANekrozAndKillsExtraDeckBattlers() {
        RealDuel d = main();
        CardInstance cata = d.hand("Nekroz of Catastor", 0), dead = d.grave("Exa, Enforcer of the Nekroz", 0), rit = d.grave("Nekroz of Unicore", 0);
        var offer = d.offer(0, cata, "nk_revive").orElseThrow();
        assertEquals(List.of(dead.uid), offer.targetCandidates());
        d.activate(0, cata, "nk_revive", dead);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, dead));

        CardInstance[] g = new CardInstance[1];
        RealDuel o = opponentTurnWithGoyo(g);
        o.endTurn();
        CardInstance attacker = o.monster("Nekroz of Catastor", 0), ally = o.monster("Great Sorcerer of the Nekroz", 0);
        attack(o, ally, now(o, g[0]));
        run(o);
        assertEquals(ZoneType.GRAVEYARD, at(o, g[0]), "détruit au début de la Damage Step");
        assertEquals(ZoneType.MONSTER_ZONE, at(o, ally), "pas de combat");
        assertNotNull(attacker);
    }

    @Test
    void clausolasDoesNothingWhenItsTargetLeftBeforeResolution() {
        CardInstance[] g = new CardInstance[1];
        RealDuel o = opponentTurnWithGoyo(g);
        CardInstance claus = o.monster("Nekroz of Clausolas", 0);
        o.endTurn();
        o.activate(0, claus, "nk_seal", g[0]);
        o.e.state().moveCard(g[0], ZoneType.GRAVEYARD, 1, -1);
        o.passAll();
        assertEquals(ZoneType.GRAVEYARD, at(o, g[0]));
    }

    @Test
    void trishulaSetByReviveNeverOffersTheTripleBanishAndShieldNeedsANekrozTarget() {
        RealDuel d = main();
        d.hand("Gemini Elf", 1);
        d.setCard("Mirror Force", 1);
        d.grave("Kuriboh", 1);
        d.monster("Nekroz of Trishula", 0);
        assertTrue(d.decision() instanceof PendingDecision.OpenGameState, "pas Invoqué par Rituel : aucun déclencheur");
        CardInstance trish = d.hand("Nekroz of Trishula", 0), plain = d.monster("Gemini Elf", 0);
        CardInstance fodder = d.hand("Kuriboh", 1), brk = d.setCard("Raigeki Break", 1);
        d.endTurn();
        d.activate(1, brk, plain);
        d.ok(1, new Action.Select(List.of(fodder.uid)));
        assertFalse(d.canUse(0, trish), "la cible n'est pas un Nekroz");
    }

    @Test
    void valkyrusIsNotOfferedOnYourOwnAttackAndNeedsANekrozInTheGraveyard() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance val = d.hand("Nekroz of Valkyrus", 0);
        attack(d, d.monster("Gemini Elf", 1), null);
        assertFalse(d.offer(0, val).isPresent(), "pas de Nekroz au Cimetière");
    }

    @Test
    void shuritPaysARitualThatOtherTributesCannot() {
        RealDuel o = main();
        CardInstance wire = o.hand("Nekroz Cycle", 0), val = o.hand("Nekroz of Valkyrus", 0), eight = o.monster("Nekroz of Valkyrus", 0);
        assertFalse(o.canUse(0, wire), "Niveau 8 interdit");
        o.monster("Shurit, Strategist of the Nekroz", 0);
        assertTrue(o.canUse(0, wire), "Shurit seul");
    }

    // ------------------------------------------------------------------ Trishula

    @Test
    void trishulaBanishesOneFromHandFieldAndGraveyard() {
        RealDuel d = main();
        CardInstance cycle = d.hand("Nekroz Cycle", 0), trish = d.hand("Nekroz of Trishula", 0), shurit = d.hand("Shurit, Strategist of the Nekroz", 0);
        CardInstance inHand = d.hand("Gemini Elf", 1), field = d.setCard("Mirror Force", 1), dead = d.grave("Kuriboh", 1);
        cast(d, cycle, trish, shurit, field, dead);
        assertEquals(ZoneType.BANISHED, at(d, inHand));
        assertEquals(ZoneType.BANISHED, at(d, field));
        assertEquals(ZoneType.BANISHED, at(d, dead));
    }

    @Test
    void trishulaDoesNothingWithoutAllThree() {
        RealDuel d = main();
        CardInstance cycle = d.hand("Nekroz Cycle", 0), trish = d.hand("Nekroz of Trishula", 0), shurit = d.hand("Shurit, Strategist of the Nekroz", 0);
        CardInstance inHand = d.hand("Gemini Elf", 1), field = d.setCard("Mirror Force", 1);
        cast(d, cycle, trish, shurit, field);
        assertEquals(ZoneType.HAND, at(d, inHand));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, at(d, field));
    }

    @Test
    void trishulaDiscardNegatesAnEffectTargetingANekroz() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance mine = d.monster("Exa, Enforcer of the Nekroz", 0), trish = d.hand("Nekroz of Trishula", 0);
        CardInstance fodder = d.hand("Kuriboh", 1);
        CardInstance brk = d.setCard("Raigeki Break", 1);
        d.activate(1, brk, mine);
        d.ok(d.decision() instanceof PendingDecision.SelectCards q ? q.player() : 1, new Action.Select(List.of(fodder.uid)));
        d.windowFor(0);
        d.activate(0, trish, "nk_shield");
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, at(d, mine), "activation annulée");
        assertEquals(ZoneType.GRAVEYARD, at(d, trish));
        assertEquals(ZoneType.GRAVEYARD, at(d, brk));
    }

    // ------------------------------------------------------------------ Valkyrus, Decisive Armor

    @Test
    void valkyrusHaltsAnAttackAndEndsTheBattlePhase() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance val = d.hand("Nekroz of Valkyrus", 0), food = d.grave("Shurit, Strategist of the Nekroz", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        attack(d, foe, null);
        run(d, food);
        assertEquals(ZoneType.BANISHED, at(d, food));
        assertEquals(ZoneType.GRAVEYARD, at(d, val));
        assertEquals(8000, d.lp(0));
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void valkyrusTributesUpToTwoAndDraws() {
        RealDuel d = main();
        CardInstance val = d.monster("Nekroz of Valkyrus", 0), a = d.hand("Shurit, Strategist of the Nekroz", 0), b = d.monster("Beaver Warrior", 0);
        CardInstance found = d.deck("Nekroz of Brionac", 0);
        d.deck("Gemini Elf", 0);
        d.deck("Kuriboh", 0);
        int hand = d.handSize(0);
        d.activate(0, val, "nk_offer");
        run(d, a, b, found);
        assertEquals(ZoneType.GRAVEYARD, at(d, a));
        assertEquals(ZoneType.GRAVEYARD, at(d, b));
        assertTrue(d.handSize(0) >= hand + 2 - 1 + 1, "2 pioches + la recherche de Shurit");
        assertEquals(ZoneType.HAND, at(d, found));
    }

    @Test
    void decisiveArmorBoostsAndDestroysASetCard() {
        RealDuel d = main();
        CardInstance armor = d.hand("Nekroz of Decisive Armor", 0), nek = d.monster("Exa, Enforcer of the Nekroz", 0);
        d.activate(0, armor, "nk_boost", nek);
        d.passAll();
        assertEquals(3000, d.atk(nek));
        d.endTurn();
        assertEquals(2000, d.atk(nek));

        RealDuel o = main();
        CardInstance field = o.monster("Nekroz of Decisive Armor", 0), set = o.setCard("Mirror Force", 1), shown = o.monster("Gemini Elf", 1);
        var offer = o.offer(0, field, "nk_unseal").orElseThrow();
        assertEquals(List.of(set.uid), offer.targetCandidates(), "seules les cartes Posées");
        o.activate(0, field, "nk_unseal", set);
        o.passAll();
        assertEquals(ZoneType.BANISHED, at(o, set));
        assertNotNull(shown);
    }

    @Test
    void ritualRestrictionsForbidTheNamedTributes() {
        RealDuel d = main();
        CardInstance cycle = d.hand("Nekroz Cycle", 0), val = d.hand("Nekroz of Valkyrus", 0), mine = d.monster("Nekroz of Valkyrus", 0);
        assertFalse(d.canUse(0, cycle), "pas de monstre de Niveau 8 en Sacrifice");
        RealDuel o = main();
        CardInstance c = o.hand("Nekroz Cycle", 0), brio = o.hand("Nekroz of Brionac", 0), other = o.monster("Nekroz of Brionac", 0);
        assertFalse(o.canUse(0, c), "pas avec Brionac");
    }

    // ------------------------------------------------------------------ Magies Rituelles

    @Test
    void mirrorBanishesNekrozFromTheGraveyard() {
        RealDuel d = main();
        CardInstance mirror = d.hand("Nekroz Mirror", 0), uni = d.hand("Nekroz of Unicore", 0), dead = d.grave("Great Sorcerer of the Nekroz", 0);
        cast(d, mirror, uni, dead);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, uni));
        assertEquals(ZoneType.BANISHED, at(d, dead), "banni, pas Sacrifié");
    }

    @Test
    void mirrorAndCycleGraveEffectNeedAnEmptyField() {
        RealDuel d = main();
        CardInstance mirror = d.grave("Nekroz Mirror", 0), nek = d.grave("Shurit, Strategist of the Nekroz", 0);
        CardInstance spell = d.deck("Nekroz Cycle", 0), blocker = d.monster("Gemini Elf", 0);
        assertFalse(d.canUse(0, mirror), "vous contrôlez un monstre");
        d.e.state().moveCard(blocker, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, mirror, "grave_nk_seek");
        run(d, nek, spell);
        assertEquals(ZoneType.BANISHED, at(d, mirror));
        assertEquals(ZoneType.BANISHED, at(d, nek));
        assertEquals(ZoneType.HAND, at(d, spell));
    }

    @Test
    void kaleidoscopeSummonsSeveralRitualsFromOneExtraDeckMonster() {
        RealDuel d = main();
        CardInstance k = d.hand("Nekroz Kaleidoscope", 0), clau = d.hand("Nekroz of Clausolas", 0), uni = d.hand("Nekroz of Unicore", 0);
        CardInstance big = extra(d, "Black Rose Dragon", 0);
        d.deck("Nekroz of Brionac", 0);
        cast(d, k, big, clau, uni);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, clau));
        assertEquals(ZoneType.MONSTER_ZONE, at(d, uni));
        assertEquals(ZoneType.GRAVEYARD, at(d, big), "envoyé, pas Sacrifié");
    }

    @Test
    void kaleidoscopeWithShuritSummonsExactlyOneAndTributesItFromHand() {
        RealDuel d = main();
        CardInstance k = d.hand("Nekroz Kaleidoscope", 0), trish = d.hand("Nekroz of Trishula", 0), shurit = d.hand("Shurit, Strategist of the Nekroz", 0);
        CardInstance found = d.deck("Nekroz of Brionac", 0);
        cast(d, k, shurit, trish, found);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, trish));
        assertEquals(ZoneType.HAND, at(d, found));
    }

    @Test
    void nekrozSpellsAreOncePerTurn() {
        RealDuel d = main();
        CardInstance a = d.hand("Nekroz Cycle", 0), b = d.hand("Nekroz Cycle", 0), uni = d.hand("Nekroz of Unicore", 0), food = d.monster("Beaver Warrior", 0);
        d.hand("Nekroz of Clausolas", 0);
        d.hand("Kuriboh", 0);
        cast(d, a, uni, food);
        assertFalse(d.canUse(0, b));
    }

    @Test
    void cycleRitualSummonsFromTheGraveyard() {
        RealDuel d = main();
        CardInstance cycle = d.hand("Nekroz Cycle", 0), dead = d.grave("Nekroz of Unicore", 0), food = d.monster("Beaver Warrior", 0);
        cast(d, cycle, dead, food);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, dead));
    }
}
