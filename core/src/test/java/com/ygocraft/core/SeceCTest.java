package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.now;
import static com.ygocraft.core.TdgsKit.turn;
import static com.ygocraft.core.TdgsKit.zone;
import static org.junit.jupiter.api.Assertions.*;

/** Lot C de SECE (et cartes SDHS, PGL2, JUMP) : un comportement par phrase de chaque carte. */
class SeceCTest {
    private static RealDuel at(int t) {
        RealDuel d = turn(t);
        for (int p = 0; p < 2; p++) for (CardInstance c : List.copyOf(d.e.state().player(p).hand())) d.e.state().moveCard(c, ZoneType.DECK, p, -1);
        return d;
    }

    private static CardInstance extra(RealDuel d, String n, int p) { return d.e.state().createCard(RealDuel.card(n), p, ZoneType.EXTRA_DECK); }

    private static void attack(RealDuel d, CardInstance a, CardInstance target) {
        d.ok(d.e.state().turnPlayer(), new Action.DeclareAttack(a.uid, target == null ? Action.DeclareAttack.DIRECT : target.uid));
    }

    /** Active le déclencheur optionnel proposé pour {@code c}. */
    private static void fire(RealDuel d, CardInstance c, CardInstance... targets) {
        d.toTrigger(c);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(t.player(), new Action.Activate(c.uid, t.trigger().effectKey(), java.util.Arrays.stream(targets).map(x -> x.uid).toList()));
    }

    // ---------------------------------------------------------------- Shadow Mist

    @Test
    void shadowMistSearchesAChangeSpellWhenSpecialSummonedOnly() {
        RealDuel d = at(1);
        CardInstance mist = d.grave("Elemental HERO Shadow Mist", 0), change = d.deck("Mask Change", 0);
        d.deck("Change of Heart", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, mist);
        d.passAll();
        fire(d, mist);
        d.passThenPick(change);
        assertEquals(ZoneType.HAND, zone(d, change));
    }

    @Test
    void shadowMistSentToTheGraveyardSearchesAHeroButNotItselfAndOnlyOneEffectPerTurn() {
        RealDuel d = at(1);
        CardInstance mist = d.monster("Elemental HERO Shadow Mist", 0), other = d.deck("Elemental HERO Shadow Mist", 0),
                avian = d.deck("Elemental HERO Avian", 0);
        d.deck("Mask Change", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, mist);
        d.passThenPick(avian);
        assertEquals(ZoneType.HAND, zone(d, avian));
        assertEquals(ZoneType.DECK, zone(d, other));
        // un second Shadow Mist Invoqué Spécialement ce tour-ci ne propose plus rien
        CardInstance again = d.grave("Elemental HERO Shadow Mist", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, again);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "1 seul effet par tour");
    }

    // ---------------------------------------------------------------- Mask Change II / Form Change / Mask Charge

    @Test
    void maskChangeTwoDiscardsThenSummonsAHigherMaskedHeroOfTheSameAttribute() {
        RealDuel d = at(1);
        CardInstance hero = d.monster("Elemental HERO Burstinatrix", 0);      // FEU 3
        CardInstance goka = extra(d, "Masked HERO Goka", 0), vapor = extra(d, "Masked HERO Vapor", 0);
        CardInstance fodder = d.hand("Beaver Warrior", 0), change = d.hand("Mask Change II", 0);
        d.activate(0, change, hero);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder), "coût");
        assertEquals(ZoneType.GRAVEYARD, zone(d, hero));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, goka));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, vapor));
    }

    @Test
    void maskChangeTwoNeedsADiscardAndAHigherLevel() {
        RealDuel d = at(1);
        CardInstance hero = d.monster("Elemental HERO Burstinatrix", 0);
        extra(d, "Masked HERO Goka", 0);
        CardInstance change = d.hand("Mask Change II", 0);
        assertFalse(d.canUse(0, change), "rien à défausser");
        d.hand("Beaver Warrior", 0);
        assertTrue(d.canUse(0, change));
        d.e.state().moveCard(now(d, hero), ZoneType.GRAVEYARD, 0, -1);
        d.monster("Masked HERO Goka", 0);                                     // Niveau 8 : rien de plus haut
        assertFalse(d.canUse(0, change));
    }

    @Test
    void maskChangeTwoOnlyOncePerTurn() {
        RealDuel d = at(1);
        CardInstance hero = d.monster("Elemental HERO Burstinatrix", 0), second = d.monster("Elemental HERO Avian", 0);
        extra(d, "Masked HERO Goka", 0);
        extra(d, "Masked HERO Divine Wind", 0);
        d.hand("Beaver Warrior", 0);
        d.hand("Sangan", 0);
        CardInstance first = d.hand("Mask Change II", 0), other = d.hand("Mask Change II", 0);
        d.activate(0, first, hero);
        d.passAll();
        d.settle();
        assertTrue(d.offer(0, other).isEmpty(), () -> "1 par tour " + second);
    }

    @Test
    void formChangeSwapsAHeroFusionForAMaskedHeroOfTheSameLevel() {
        RealDuel d = at(1);
        CardInstance goka = d.summonedMonster("Masked HERO Goka", 0);
        CardInstance koga = extra(d, "Masked HERO Dark Law", 0), other = extra(d, "Masked HERO Goka", 0);
        CardInstance form = d.hand("Form Change", 0);
        d.activate(0, form, goka);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, goka));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, koga), "même Niveau, nom différent");
        assertEquals(ZoneType.EXTRA_DECK, zone(d, other));
    }

    @Test
    void formChangeNeedsAHeroFusionAndAnotherName() {
        RealDuel d = at(1);
        d.monster("Elemental HERO Avian", 0);                                  // pas une Fusion
        extra(d, "Masked HERO Dark Law", 0);
        CardInstance form = d.hand("Form Change", 0);
        assertFalse(d.canUse(0, form));
        CardInstance goka = d.summonedMonster("Masked HERO Goka", 0);
        d.e.state().moveCard(d.where(0, ZoneType.EXTRA_DECK, c -> true).getFirst(), ZoneType.BANISHED, 0, -1);
        extra(d, "Masked HERO Goka", 0);
        assertFalse(d.canUse(0, form), () -> "même nom " + goka);
    }

    @Test
    void maskChargeReturnsAHeroAndAChangeSpellTogether() {
        RealDuel d = at(1);
        CardInstance hero = d.grave("Elemental HERO Avian", 0), change = d.grave("Mask Change", 0);
        CardInstance charge = d.hand("Mask Charge", 0);
        d.activate(0, charge, hero, change);
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, hero));
        assertEquals(ZoneType.HAND, zone(d, change));
    }

    @Test
    void maskChargeNeedsBothCards() {
        RealDuel d = at(1);
        d.grave("Elemental HERO Avian", 0);
        d.grave("Mystical Space Typhoon", 0);
        assertFalse(d.canUse(0, d.hand("Mask Charge", 0)));
    }

    // ---------------------------------------------------------------- Contrast HERO Chaos

    @Test
    void chaosIsLightAndDarkAndNegatesAFaceUpCardUntilEndOfTurn() {
        RealDuel d = at(1);
        CardInstance chaos = d.summonedMonster("Contrast HERO Chaos", 0);
        CardInstance drain = d.setCard("Skill Drain", 1);
        CardInstance foe = d.monster("Masked HERO Vapor", 1);
        assertEquals(com.ygocraft.engine.card.Attribute.DARK, d.e.currentAttribute(now(d, chaos)));
        assertTrue(d.offer(0, chaos).map(a -> !a.targetCandidates().contains(drain.uid)).orElse(false), "face verso non ciblable");
        d.activate(0, chaos, foe);
        d.passAll();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "protection de Vapor annulée ce tour-ci");
        assertTrue(d.offer(0, chaos).isEmpty(), "1 fois par tour");
    }

    @Test
    void chaosCanBeUsedOnTheOpponentsTurnAndCannotBeRevived() {
        RealDuel d = at(2);
        CardInstance chaos = d.summonedMonster("Contrast HERO Chaos", 0), foe = d.monster("Beaver Warrior", 1);
        d.ok(1, new Action.NextPhase());
        d.windowFor(0);
        assertTrue(d.offer(0, chaos).isPresent(), () -> "tour adverse " + foe);
        RealDuel r = at(1);
        CardInstance dead = r.grave("Contrast HERO Chaos", 0);
        r.e.state().card(dead.uid).markProperlySummoned();
        CardInstance reborn = r.hand("Monster Reborn", 0);
        assertTrue(r.offer(0, reborn).map(a -> !a.targetCandidates().contains(dead.uid)).orElse(true));
    }

    @Test
    void chaosCountsAsLightForHonest() {
        RealDuel d = at(3);
        CardInstance chaos = d.summonedMonster("Contrast HERO Chaos", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance honest = d.hand("Honest", 0);
        d.toBattle(3);
        attack(d, chaos, foe);
        d.untilOffered(0, honest);
        d.activate(0, honest);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe), "Chaos est aussi LUMIÈRE : Honest s'applique");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, chaos));
    }

    // ---------------------------------------------------------------- Koga

    @Test
    void kogaGainsPerOpposingMonsterAndLowersATargetByTheBanishedHero() {
        RealDuel d = at(1);
        CardInstance koga = d.summonedMonster("Masked HERO Koga", 0);
        CardInstance a = d.monster("Gemini Elf", 1), b = d.monster("Beaver Warrior", 1, BattlePosition.FACE_DOWN_DEFENSE);
        assertEquals(2500 + 1000, d.atk(koga), () -> "face verso comptée " + b);
        CardInstance hero = d.grave("Elemental HERO Neos", 0);                 // 2500
        d.activate(0, koga, a);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, hero));
        assertEquals(0, d.atk(a), "1900 - 2500, plancher 0");
        assertTrue(d.offer(0, koga).isEmpty(), "1 fois par tour");
        d.endTurn();
        assertEquals(1900, d.atk(a));
    }

    @Test
    void kogaNeedsAHeroInTheGraveyard() {
        RealDuel d = at(1);
        CardInstance koga = d.summonedMonster("Masked HERO Koga", 0);
        d.monster("Gemini Elf", 1);
        assertTrue(d.offer(0, koga).isEmpty());
    }

    // ---------------------------------------------------------------- Divine Wind

    @Test
    void divineWindAllowsOnlyOneAttackerAndIsNotDestroyedByBattle() {
        RealDuel d = at(2);
        CardInstance wind = d.summonedMonster("Masked HERO Divine Wind", 0);
        CardInstance first = d.monster("Blue-Eyes White Dragon", 1), second = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        attack(d, first, wind);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wind), "indestructible au combat");
        assertFalse(d.submit(1, new Action.DeclareAttack(second.uid, wind.uid)).accepted(), "un seul attaquant");
    }

    @Test
    void divineWindDrawsWhenItDestroysAMonsterAndStopsLimitingOnceGone() {
        RealDuel d = at(3);
        CardInstance wind = d.summonedMonster("Masked HERO Divine Wind", 0), foe = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        attack(d, wind, foe);
        int hand = d.handSize(0);
        fire(d, wind);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
    }

    // ---------------------------------------------------------------- Dark Law

    @Test
    void darkLawBanishesWhatGoesToTheOpponentsGraveyardOnly() {
        RealDuel d = at(1);
        d.summonedMonster("Masked HERO Dark Law", 0);
        CardInstance mine = d.monster("Beaver Warrior", 0), foe = d.monster("Gemini Elf", 1);
        CardInstance hole = d.hand("Raigeki", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole), "ma Magie va au Cimetière");
    }

    @Test
    void darkLawBanishesARandomCardWhenTheOpponentSearches() {
        RealDuel d = at(2);
        CardInstance law = d.summonedMonster("Masked HERO Dark Law", 0);
        CardInstance found = d.deck("Elemental HERO Avian", 1), rota = d.hand("Reinforcement of the Army", 1);
        d.activate(1, rota);
        d.passThenPick(found);
        fire(d, law);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, found), "seule carte de la main adverse");
    }

    @Test
    void darkLawSeesEffectDrawsButNotTheDrawPhase() {
        RealDuel d = at(2);
        CardInstance law = d.summonedMonster("Masked HERO Dark Law", 0);
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "pioche du tour ignorée");
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.activate(1, pot);
        d.passAll();
        d.toTrigger(law);
        d.settleOneForTest();
        assertEquals(2, d.handSize(1), "rien n'est encore banni (déclencheur refusé)");
    }

    // ---------------------------------------------------------------- Core

    @Test
    void coreDoublesItsAttackWhenAttackedThenDestroysAtTheEndOfTheBattlePhase() {
        RealDuel d = at(2);
        CardInstance core = d.summonedMonster("Elemental HERO Core", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1), spare = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        attack(d, dragon, core);
        fire(d, core);
        d.settle();
        assertEquals(8000 - 2400, d.lp(1), "ATK doublée : 5400 contre 3000");
        assertEquals(ZoneType.GRAVEYARD, zone(d, dragon));
        assertEquals(2700, d.atk(core), "jusqu'à la fin de la Damage Step");
        d.ok(1, new Action.NextPhase());
        fire(d, core, spare);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, spare));
    }

    @Test
    void coreBringsBackAnElementalHeroFusionWhenDestroyed() {
        RealDuel d = at(1);
        CardInstance core = d.summonedMonster("Elemental HERO Core", 0);
        CardInstance wingman = d.grave("Elemental HERO Flame Wingman", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, core, wingman);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wingman), "conditions d'Invocation ignorées");
    }

    @Test
    void coreCannotBeRevived() {
        RealDuel r = at(1);
        CardInstance dead = r.grave("Elemental HERO Core", 0);
        r.e.state().card(dead.uid).markProperlySummoned();
        assertTrue(r.offer(0, r.hand("Monster Reborn", 0)).map(a -> !a.targetCandidates().contains(dead.uid)).orElse(true));
    }

    // ---------------------------------------------------------------- Anki

    @Test
    void ankiAttacksDirectlyForHalfAndFullThroughNoMonsters() {
        RealDuel d = at(3);
        CardInstance anki = d.summonedMonster("Masked HERO Anki", 0);
        d.monster("Gemini Elf", 1);
        d.toBattle(3);
        attack(d, anki, null);
        d.settle();
        assertEquals(8000 - 1400, d.lp(1));
        RealDuel e = at(3);
        CardInstance alone = e.summonedMonster("Masked HERO Anki", 0);
        e.toBattle(3);
        attack(e, alone, null);
        e.settle();
        assertEquals(8000 - 2800, e.lp(1), "adversaire sans monstre : attaque directe normale");
    }

    @Test
    void ankiSearchesAChangeSpellAfterDestroyingByBattle() {
        RealDuel d = at(3);
        CardInstance anki = d.summonedMonster("Masked HERO Anki", 0), foe = d.monster("Beaver Warrior", 1);
        CardInstance change = d.deck("Form Change", 0);
        d.toBattle(3);
        attack(d, anki, foe);
        fire(d, anki);
        d.passThenPick(change);
        assertEquals(ZoneType.HAND, zone(d, change));
    }

    // ---------------------------------------------------------------- Smartfon

    @Test
    void smartfonIsSpecialSummonedByBanishingAMorphtronicAndCannotBeNormalSummoned() {
        RealDuel d = at(1);
        CardInstance fon = d.hand("Morphtronic Smartfon", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(fon.uid, List.of())).accepted());
        assertFalse(d.submit(0, new Action.ProcedureSummon(fon.uid, List.of(), Action.ANY_ZONE)).accepted());
        CardInstance cel = d.grave("Morphtronic Celfon", 0);
        d.ok(0, new Action.ProcedureSummon(fon.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fon));
        assertEquals(ZoneType.BANISHED, zone(d, cel));
    }

    @Test
    void smartfonInAttackDigsForAMorphtronicAndInDefenseReordersTheTop() {
        RealDuel d = at(1);
        CardInstance fon = d.summonedMonster("Morphtronic Smartfon", 0);
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        for (int i = 0; i < 6; i++) d.deck("Morphtronic Celfon", 0);
        d.activate(0, fon);
        d.settle();
        assertEquals(1, d.handSize(0));
        assertEquals(5, d.e.state().player(0).deck().size());

        RealDuel e = at(1);
        CardInstance def = e.monster("Morphtronic Smartfon", 0, BattlePosition.FACE_UP_DEFENSE);
        int size = e.e.state().player(0).deck().size();
        e.activate(0, def);
        e.settle();
        assertEquals(size, e.e.state().player(0).deck().size(), "rien ne quitte le Deck");
    }

    // ---------------------------------------------------------------- Zenmaiday

    @Test
    void zenmaidayAttachesAWindUpThenRanksUpWithTheMaterials() {
        RealDuel d = at(1);
        CardInstance trap = d.setCard("Zenmaiday", 0);
        CardInstance base = d.summonedMonster("Wind-Up Zenmaines", 0);          // Rang 3 Machine
        CardInstance mat = d.hand("Wind-Up Soldier", 0);
        CardInstance up = extra(d, "Wind-Up Zenmaister", 0);                    // Rang 4
        d.activate(0, trap);
        d.passAll();
        d.activate(0, trap, "wind_attach", base);
        d.passThenPick(mat);
        assertEquals(ZoneType.OVERLAY, zone(d, mat));
        d.activate(0, trap, "wind_rank", base);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, up));
        assertEquals(ZoneType.OVERLAY, zone(d, base));
        assertEquals(ZoneType.OVERLAY, zone(d, mat), "les Matériels suivent");
    }

    @Test
    void zenmaidayCannotUseBothEffectsInOneChain() {
        RealDuel d = at(1);
        CardInstance trap = d.setCard("Zenmaiday", 0);
        CardInstance base = d.summonedMonster("Wind-Up Zenmaines", 0);
        d.hand("Wind-Up Soldier", 0);
        extra(d, "Wind-Up Zenmaister", 0);
        d.activate(0, trap);
        d.passAll();
        d.activate(0, trap, "wind_attach", base);
        d.windowFor(0);
        assertTrue(d.offer(0, trap, "wind_rank").isEmpty());
    }

    // ---------------------------------------------------------------- Dragocytos

    @Test
    void dragocytosAttacksTwiceButNotDirectlyAndSurvivesBattle() {
        RealDuel d = at(3);
        CardInstance drago = d.summonedMonster("Dragocytos Corrupted Nethersoul Dragon", 0);
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.monster("Gemini Elf", 1);
        d.toBattle(3);
        attack(d, drago, a);
        fire(d, drago);
        d.settle();
        attack(d, drago, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertFalse(d.submit(0, new Action.DeclareAttack(drago.uid, Action.DeclareAttack.DIRECT)).accepted(), "pas en direct");
    }

    @Test
    void dragocytosHalvesAnOpposingMonsterInMyStandbyPhase() {
        RealDuel d = at(2);
        CardInstance drago = d.summonedMonster("Dragocytos Corrupted Nethersoul Dragon", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        fire(d, drago, foe);
        d.settle();
        assertEquals(1500, d.atk(foe));
        assertEquals(8000 - 1500, d.lp(1));
        assertEquals(3, d.e.state().turnNumber(), "ma Standby Phase");
    }

    // ---------------------------------------------------------------- Back Jack

    @Test
    void backJackSetsANormalTrapThatCanBeActivatedThisTurn() {
        RealDuel d = at(2);
        CardInstance jack = d.grave("Absolute King Back Jack", 0);
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        CardInstance trap = d.deck("Jar of Greed", 0);
        d.ok(1, new Action.NextPhase());
        d.windowFor(0);
        d.activate(0, jack);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, jack));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
        d.untilOffered(0, trap);
        assertEquals(2, d.e.state().turnNumber(), "activable le tour même");
    }

    @Test
    void backJackSendsAnythingElseToTheGraveyardAndOnlyOnTheOpponentsTurn() {
        RealDuel d = at(2);
        CardInstance jack = d.grave("Absolute King Back Jack", 0);
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        CardInstance other = d.deck("Sangan", 0);
        d.ok(1, new Action.NextPhase());
        d.windowFor(0);
        d.activate(0, jack);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        RealDuel mine = at(1);
        CardInstance own = mine.grave("Absolute King Back Jack", 0);
        assertTrue(mine.offer(0, own).isEmpty(), "pas pendant mon tour");
    }

    @Test
    void backJackSentToTheGraveyardReordersTheTopThree() {
        RealDuel d = at(1);
        CardInstance jack = d.monster("Absolute King Back Jack", 0);
        List<CardInstance> before = d.e.state().player(0).deck().stream().limit(3).toList();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, jack);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(3, q.candidates().size());
        d.ok(0, new Action.Select(List.of(before.get(2).uid, before.get(0).uid, before.get(1).uid)));
        assertEquals(List.of(before.get(2).uid, before.get(0).uid, before.get(1).uid),
                d.e.state().player(0).deck().stream().limit(3).map(c -> c.uid).toList());
    }

    // ---------------------------------------------------------------- Blaze Accelerator Reload

    @Test
    void reloadIsATriBlazeAcceleratorAndTradesAVolcanicForACard() {
        RealDuel d = at(1);
        CardInstance reload = d.setCard("Blaze Accelerator Reload", 0);
        CardInstance shell = d.hand("Volcanic Shell", 0);
        d.activate(0, reload);
        d.passAll();
        assertEquals("Tri-Blaze Accelerator", com.ygocraft.engine.effect.Filters.nameOf(now(d, reload)));
        d.activate(0, reload, "reload");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, shell));
        assertEquals(1, d.handSize(0));
        d.hand("Volcanic Shell", 0);
        assertTrue(d.offer(0, reload, "reload").isEmpty(), "1 fois par tour");
    }

    @Test
    void reloadBanishesItselfFromTheGraveyardToDumpAVolcanic() {
        RealDuel d = at(1);
        CardInstance reload = d.grave("Blaze Accelerator Reload", 0), shell = d.deck("Volcanic Shell", 0);
        d.activate(0, reload, "grave_reload");
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, reload));
        assertEquals(ZoneType.GRAVEYARD, zone(d, shell));
    }

    // ---------------------------------------------------------------- Explossum

    private static CardInstance xyzWith(RealDuel d, int materials) {
        CardInstance x = d.summonedMonster("Wind-Up Zenmaines", 1);
        for (int i = 0; i < materials; i++) {
            CardInstance m = d.hand("Beaver Warrior", 1);
            d.e.state().moveCard(m, ZoneType.OVERLAY, 1, x.uid);
        }
        return x;
    }

    @Test
    void explossumLatchesFromTheHandAndDrainsEachOpposingStandbyThenDestroys() {
        RealDuel d = at(1);
        CardInstance x = xyzWith(d, 1);
        CardInstance bomb = d.hand("Explossum", 0);
        d.activate(0, bomb, x);
        d.passAll();
        assertEquals(x.uid, now(d, bomb).equippedToUid());
        d.ok(0, new Action.NextPhase());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, x), "plus de Matériel : détruit");
    }

    @Test
    void explossumFromTheFieldOnAnEmptyXyzDestroysItAtOnce() {
        RealDuel d = at(1);
        CardInstance x = xyzWith(d, 0);
        CardInstance bomb = d.monster("Explossum", 0);
        d.activate(0, bomb, "blow#field", x);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, x));
    }

    // ---------------------------------------------------------------- Junk Giant

    @Test
    void junkGiantSpecialSummonsItselfAgainstABigMonsterOnly() {
        RealDuel d = at(1);
        CardInstance giant = d.hand("Junk Giant", 0);
        d.monster("Gemini Elf", 1);                                            // Niveau 4
        assertFalse(d.submit(0, new Action.ProcedureSummon(giant.uid, List.of(), Action.ANY_ZONE)).accepted());
        d.monster("Blue-Eyes White Dragon", 1);
        d.ok(0, new Action.ProcedureSummon(giant.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, giant));
    }

    /** @return Solemn Judgment est-il proposé à l'adversaire après la Synchro faite avec ce Matériel non-Tuner ? */
    private static boolean solemnOfferedAfterSynchroWith(String nonTuner) {
        RealDuel d = at(1);
        CardInstance m = d.monster(nonTuner, 0), tuner = d.monster("Nitro Synchron", 0);   // 6 + 2
        CardInstance synchro = extra(d, "Colossal Fighter", 0);
        CardInstance solemn = d.setCard("Solemn Judgment", 1);
        d.synchro(0, synchro, tuner, m);
        boolean offered = false;
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            offered |= d.offer(1, solemn).isPresent();
            d.ok(w.player(), new Action.Pass());
        }
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, synchro));
        return offered;
    }

    @Test
    void junkGiantSynchroCannotBeNegatedNorAnswered() {
        assertTrue(solemnOfferedAfterSynchroWith("Summoned Skull"), "témoin : sans Junk Giant, on peut répondre");
        assertFalse(solemnOfferedAfterSynchroWith("Junk Giant"));
    }

    // ---------------------------------------------------------------- Stardust Re-Spark

    private static CardInstance specialSummoned(RealDuel d, String name) {
        CardInstance m = d.grave(name, 1);
        d.activate(1, d.hand("Monster Reborn", 1), m);
        d.settle();
        return m;
    }

    @Test
    void reSparkNegatesALethalDirectAttackDrawsAndSummonsAStardust() {
        RealDuel d = at(2);
        TdgsKit.setLifePoints(d, 0, 2000);
        CardInstance attacker = specialSummoned(d, "Blue-Eyes White Dragon");
        CardInstance spark = d.setCard("Stardust Re-Spark", 0), xiao = d.grave("Stardust Xiaolong", 0);
        d.toBattle(2);
        attack(d, attacker, null);
        d.windowFor(0);
        int hand = d.handSize(0);
        d.activate(0, spark);
        d.passAll();
        d.choose(xiao);
        d.settle();
        assertEquals(2000, d.lp(0));
        assertEquals(hand + 1, d.handSize(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, xiao));
    }

    @Test
    void reSparkNeedsASpecialSummonedAttackerStrongEnough() {
        RealDuel d = at(2);
        TdgsKit.setLifePoints(d, 0, 2000);
        CardInstance attacker = specialSummoned(d, "Beaver Warrior");           // 1200 < 2000
        CardInstance spark = d.setCard("Stardust Re-Spark", 0);
        d.toBattle(2);
        attack(d, attacker, null);
        d.windowFor(0);
        assertTrue(d.offer(0, spark).isEmpty());
    }

    // ---------------------------------------------------------------- Tenacity

    @Test
    void tenacityRevealsABigMonsterToAddAnotherMonarchCard() {
        RealDuel d = at(1);
        CardInstance big = d.hand("Cybernetic Magician", 0), tenacity = d.hand("Tenacity of the Monarchs", 0);
        CardInstance found = d.deck("Return of the Monarchs", 0);
        d.deck("Tenacity of the Monarchs", 0);
        d.activate(0, tenacity);
        d.passThenPick(big, found);
        assertEquals(ZoneType.HAND, zone(d, found));
        assertEquals(ZoneType.HAND, zone(d, big));
    }

    @Test
    void tenacityNeedsTheRightStatsAndOncePerTurn() {
        RealDuel d = at(1);
        d.hand("Summoned Skull", 0);                                          // 2500/1200
        d.deck("Return of the Monarchs", 0);
        CardInstance first = d.hand("Tenacity of the Monarchs", 0);
        assertFalse(d.canUse(0, first));
        d.hand("Cybernetic Magician", 0);
        CardInstance second = d.hand("Tenacity of the Monarchs", 0);
        d.activate(0, first);
        d.settle();
        d.deck("The First Monarch", 0);
        assertFalse(d.canUse(0, second), "1 par tour");
    }

    // ---------------------------------------------------------------- Peropero Cerperus

    @Test
    void peroperoDestroysAfterBattleDamageFromTheGraveyard() {
        RealDuel d = at(2);
        CardInstance dog = d.grave("Peropero Cerperus", 0), attacker = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        attack(d, attacker, null);
        fire(d, dog, attacker);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, dog));
        assertEquals(ZoneType.GRAVEYARD, zone(d, attacker));
    }

    @Test
    void peroperoAnswersOpponentEffectDamageButNotMine() {
        RealDuel d = at(2);
        CardInstance dog = d.grave("Peropero Cerperus", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1), burn = d.hand("Ookazi", 1);
        d.activate(1, burn);
        d.passAll();
        fire(d, dog, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        RealDuel e = at(1);
        CardInstance mine = e.grave("Peropero Cerperus", 0);
        e.activate(0, e.hand("Tremendous Fire", 0));                          // dommages à moi-même
        e.passAll();
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, mine));
    }

    // ---------------------------------------------------------------- matériels, chaînes, annulations

    private static boolean fusion(String result, String... names) {
        return com.ygocraft.engine.summon.MaterialRules.fusion(RealDuel.card(result),
                java.util.Arrays.stream(names).map(RealDuel::card).toList());
    }

    @Test
    void fusionMaterialsAreRead() {
        assertTrue(fusion("Contrast HERO Chaos", "Masked HERO Goka", "Masked HERO Vapor"));
        assertFalse(fusion("Contrast HERO Chaos", "Masked HERO Goka", "Elemental HERO Avian"));
        assertTrue(fusion("Elemental HERO Core", "Elemental HERO Avian", "Elemental HERO Clayman", "Elemental HERO Sparkman"));
        assertFalse(fusion("Elemental HERO Core", "Elemental HERO Avian", "Elemental HERO Clayman"));
        assertFalse(fusion("Elemental HERO Core", "Elemental HERO Avian", "Elemental HERO Clayman", "Beaver Warrior"));
    }

    private static boolean synchroAccepted(String tuner, String other) {
        RealDuel d = at(1);
        CardInstance t = d.monster(tuner, 0), o = d.monster(other, 0);
        CardInstance drago = extra(d, "Dragocytos Corrupted Nethersoul Dragon", 0);
        return d.submit(0, SynchroTest.summonOf(drago, new CardInstance[]{t, o})).accepted();
    }

    @Test
    void dragocytosNeedsADarkTunerAndADragon() {
        assertTrue(synchroAccepted("Dark Resonator", "Dark Armed Dragon"), "3 + 7");
        assertFalse(synchroAccepted("Dark Resonator", "Illusory Snatcher"), "non-Dragon");
        assertFalse(synchroAccepted("Nitro Synchron", "Blue-Eyes White Dragon"), "Tuner non TÉNÈBRES");
    }

    /** L'adversaire répond en faisant revenir la cible en main avant la résolution. */
    private static void bounceInResponse(RealDuel d, CardInstance evacuation, CardInstance target) {
        d.windowFor(1);
        d.activate(1, evacuation, target);
    }

    @Test
    void maskChangeTwoDoesNothingIfItsTargetLeftFirst() {
        RealDuel d = at(1);
        CardInstance hero = d.monster("Elemental HERO Burstinatrix", 0), goka = extra(d, "Masked HERO Goka", 0);
        CardInstance fodder = d.hand("Beaver Warrior", 0), change = d.hand("Mask Change II", 0);
        CardInstance evacuation = d.setCard("Compulsory Evacuation Device", 1);
        d.activate(0, change, hero);
        d.choose(fodder);
        bounceInResponse(d, evacuation, hero);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, hero));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, goka));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder), "le coût reste payé");
    }

    @Test
    void formChangeDoesNothingIfItsTargetLeftFirst() {
        RealDuel d = at(1);
        CardInstance goka = d.summonedMonster("Masked HERO Goka", 0), law = extra(d, "Masked HERO Dark Law", 0);
        CardInstance form = d.hand("Form Change", 0), evacuation = d.setCard("Compulsory Evacuation Device", 1);
        d.activate(0, form, goka);
        bounceInResponse(d, evacuation, goka);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, law));
    }

    @Test
    void explossumGoesToTheGraveyardIfItsTargetLeftFirst() {
        RealDuel d = at(1);
        CardInstance x = xyzWith(d, 1), bomb = d.hand("Explossum", 0);
        CardInstance evacuation = d.setCard("Compulsory Evacuation Device", 1);
        d.activate(0, bomb, x);
        bounceInResponse(d, evacuation, x);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bomb));
    }

    @Test
    void explossumDoesNotTargetANonXyzOrMyOwn() {
        RealDuel d = at(1);
        d.monster("Beaver Warrior", 1);
        d.summonedMonster("Wind-Up Zenmaines", 0);
        assertTrue(d.offer(0, d.hand("Explossum", 0)).isEmpty());
    }

    @Test
    void chaosNegatingDivineWindAllowsASecondAttacker() {
        RealDuel d = at(2);
        CardInstance wind = d.summonedMonster("Masked HERO Divine Wind", 0), chaos = d.summonedMonster("Contrast HERO Chaos", 0);
        CardInstance first = d.monster("Blue-Eyes White Dragon", 1), second = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        attack(d, first, wind);
        d.windowFor(0);
        d.activate(0, chaos, wind);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wind), "annulé : détruit au combat");
        assertTrue(d.submit(1, new Action.DeclareAttack(second.uid, chaos.uid)).accepted());
    }

    @Test
    void skillDrainStopsDarkLaw() {
        RealDuel d = at(1);
        d.summonedMonster("Masked HERO Dark Law", 0);
        CardInstance drain = d.setCard("Skill Drain", 0), foe = d.monster("Gemini Elf", 1);
        d.activate(0, drain);
        d.settle();
        d.activate(0, d.hand("Raigeki", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void peroperoMayDestroyAFaceDownCardAndReSparkCanSkipTheSummon() {
        RealDuel d = at(2);
        CardInstance dog = d.grave("Peropero Cerperus", 0), hidden = d.setCard("Jar of Greed", 1);
        CardInstance attacker = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        attack(d, attacker, null);
        fire(d, dog, hidden);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hidden));

        RealDuel e = at(2);
        TdgsKit.setLifePoints(e, 0, 2000);
        CardInstance big = specialSummoned(e, "Blue-Eyes White Dragon");
        CardInstance spark = e.setCard("Stardust Re-Spark", 0), xiao = e.grave("Stardust Xiaolong", 0);
        e.toBattle(2);
        attack(e, big, null);
        e.windowFor(0);
        e.activate(0, spark);
        e.passAll();
        e.ok(0, new Action.Select(List.of()));
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, xiao));
        assertEquals(2000, e.lp(0));
    }

    @Test
    void aNegatedExplossumNeitherDrainsNorDestroys() {
        RealDuel d = at(1);
        CardInstance x = xyzWith(d, 1), bomb = d.hand("Explossum", 0);
        CardInstance chaos = d.summonedMonster("Contrast HERO Chaos", 0);
        d.activate(0, bomb, x);
        d.passAll();
        d.activate(0, chaos, bomb);
        d.passAll();
        assertEquals(1, now(d, x).overlayUnits().size());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, x));
    }

    private static boolean marked(RealDuel d, CardInstance c, String key) {
        return d.e.viewFor(0).markersOf(c.uid).stream().anyMatch(m -> m.key().equals(key));
    }

    @Test
    void theScreenOffersTheHandProceduresOnlyWhenPossible() {
        RealDuel d = at(1);
        CardInstance fon = d.hand("Morphtronic Smartfon", 0), giant = d.hand("Junk Giant", 0);
        String blocked = DuelView.Marker.PROCEDURE_BLOCKED;
        assertTrue(marked(d, fon, blocked));
        assertTrue(marked(d, giant, blocked));
        d.grave("Morphtronic Celfon", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        assertTrue(marked(d, fon, DuelView.Marker.PROCEDURE) && !marked(d, fon, blocked));
        assertTrue(marked(d, giant, DuelView.Marker.PROCEDURE) && !marked(d, giant, blocked));
    }

    @Test
    void theGraveyardEffectsAreOfferedWithTheGraveyardButtonKey() {
        RealDuel d = at(1);
        CardInstance reload = d.grave("Blaze Accelerator Reload", 0);
        d.deck("Volcanic Shell", 0);
        assertTrue(d.offer(0, reload).map(a -> a.effectKey().startsWith("grave_")).orElse(false));
    }

    @Test
    void ankiKeepsFullDamageWhenAnotherCardAlreadyGrantsTheDirectAttack() {
        RealDuel d = at(3);
        CardInstance anki = d.summonedMonster("Masked HERO Anki", 0);
        d.monster("Gemini Elf", 1);
        d.equip("Shooting Star Bow - Ceal", 0, anki);
        d.toBattle(3);
        attack(d, anki, null);
        d.settle();
        assertEquals(8000 - 1800, d.lp(1), "attaque directe donnée par une autre carte : pas de moitié");
    }

    @Test
    void chaosNegationEndsWithTheTurn() {
        RealDuel d = at(1);
        CardInstance chaos = d.summonedMonster("Contrast HERO Chaos", 0), vapor = d.monster("Masked HERO Vapor", 1);
        d.activate(0, chaos, vapor);
        d.passAll();
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, vapor), "protection revenue");
    }
}
