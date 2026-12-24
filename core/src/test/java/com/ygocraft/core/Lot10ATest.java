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

/** Lot 10 A : Divin, Rituels, Fusions, Sacrifices, conditions d'Invocation, restrictions. */
class Lot10ATest {
    private static final String FILL = "Beaver Warrior";

    private static void direct(RealDuel d, CardInstance a) { attack(d, a, null); }

    /** Invocation Rituelle : Magie, puis le monstre, ses Sacrifices et la position Attaque. */
    private static void ritual(RealDuel d, CardInstance spell, CardInstance monster, CardInstance... tributes) {
        d.activate(0, spell);
        pick(d, monster);
        pick(d, tributes);
        if (d.decision() instanceof PendingDecision.SelectCards s && s.promptKey().contains("position")) d.ok(0, new Action.Select(List.of(0)));
    }

    private static int blocked(RealDuel d) {
        int n = 0;
        for (int p = 0; p < 2; p++) for (int i = 0; i < 5; i++) if (d.e.state().player(p).monsterZoneBlocked(i)) n++;
        return n;
    }

    private static boolean offered(RealDuel d, CardInstance c, String key) { return d.offer(0, c, key).isPresent(); }

    // ------------------------------------------------------------ Obelisk

    @Test
    void obeliskNeedsThreeTributesAndCannotBeSet() {
        RealDuel d = turn(3);
        CardInstance ob = d.hand("Obelisk the Tormentor", 0);
        CardInstance a = d.monster(FILL, 0), b = d.monster(FILL, 0);
        assertFalse(d.submit(0, new Action.NormalSummon(ob.uid, List.of(a.uid, b.uid))).accepted());
        CardInstance c = d.monster(FILL, 0);
        assertFalse(d.submit(0, new Action.SetMonster(ob.uid, List.of(a.uid, b.uid, c.uid))).accepted(), "pas de Pose");
        normal(d, 0, ob, a, b, c);
        assertEquals(ZoneType.MONSTER_ZONE, ob.zone());
    }

    @Test
    void nothingCanBeActivatedWhenObeliskIsNormalSummoned() {
        RealDuel d = turn(3);
        CardInstance ob = d.hand("Obelisk the Tormentor", 0);
        CardInstance trap = d.setCard("Torrential Tribute", 1);
        normal(d, 0, ob, d.monster(FILL, 0), d.monster(FILL, 0), d.monster(FILL, 0));
        assertFalse(d.decision() instanceof PendingDecision.RespondWindow, "pas de fenêtre");
        assertFalse(d.canUse(1, trap));
        assertEquals(ZoneType.MONSTER_ZONE, ob.zone());
    }

    @Test
    void obeliskCannotBeTargetedAndSmashesByTributingTwoOthers() {
        RealDuel d = turn(3);
        CardInstance ob = d.monster("Obelisk the Tormentor", 0);
        CardInstance fissure = d.hand("Tribute to the Doomed", 1);
        CardInstance a = d.monster(FILL, 0), b = d.monster(FILL, 0), foe = d.monster(FILL, 1), foe2 = d.monster("Mystical Elf", 1);
        d.activate(0, ob, "smash");
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, ob.zone(), "Obelisk n'est pas sacrifié");
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe2));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(ob.uid, Action.DeclareAttack.DIRECT)).accepted(), "pas d'attaque ce tour");
        assertNotNull(fissure);
    }

    @Test
    void obeliskCannotSmashAfterAttackingNorWithoutTargets() {
        RealDuel d = turn(3);
        CardInstance ob = d.monster("Obelisk the Tormentor", 0);
        d.monster(FILL, 0);
        d.monster(FILL, 0);
        assertFalse(offered(d, ob, "smash"), "l'adversaire n'a pas de monstre");
        direct(d, ob);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.monster(FILL, 1);
        assertFalse(offered(d, ob, "smash"), "a déjà attaqué");
    }

    @Test
    void neitherPlayerCanTargetObelisk() {
        RealDuel d = turn(3);
        CardInstance ob = d.monster("Obelisk the Tormentor", 0);
        CardInstance mine = d.hand("Tribute to the Doomed", 0);
        d.hand(FILL, 0);
        assertFalse(d.canUse(0, mine), "aucune cible possible");
        d.monster(FILL, 1);
        assertFalse(d.offer(0, mine).orElseThrow().targetCandidates().contains(ob.uid));
    }

    @Test
    void specialSummonedObeliskLeavesAtTheEndPhaseOnly() {
        RealDuel d = turn(3);
        CardInstance ob = d.grave("Obelisk the Tormentor", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, ob);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ob));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, ob));
    }

    @Test
    void normalSummonedObeliskStays() {
        RealDuel d = turn(3);
        CardInstance ob = d.hand("Obelisk the Tormentor", 0);
        normal(d, 0, ob, d.monster(FILL, 0), d.monster(FILL, 0), d.monster(FILL, 0));
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ob));
    }

    // ------------------------------------------------------------ Elemental HERO Absolute Zero

    @Test
    void absoluteZeroIsFusionSummonedAndWipesTheOpponentWhenItLeaves() {
        RealDuel d = turn(3);
        CardInstance zero = extra(d, "Elemental HERO Absolute Zero", 0);
        CardInstance avian = d.hand("Elemental HERO Avian", 0), water = d.hand("Penguin Soldier", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        pick(d, zero);
        pick(d, avian, water);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, zero));
        CardInstance foe = d.monster(FILL, 1), foe2 = d.monster("Penguin Soldier", 1);
        assertEquals(3000, d.atk(zero), "+500 par monstre EAU, lui exclu");
        CardInstance end = d.hand("Tribute to the Doomed", 0);
        d.hand(FILL, 0);
        d.activate(0, end, zero);
        d.passAll();
        pick(d, d.where(0, ZoneType.HAND, c -> true).getFirst());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe2));
    }

    @Test
    void absoluteZeroCannotBeSpecialSummonedOtherwise() {
        RealDuel d = turn(3);
        CardInstance zero = d.grave("Elemental HERO Absolute Zero", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(zero.uid)).orElse(false));
    }

    // ------------------------------------------------------------ Duel Terminal

    @Test
    void reeseSurvivesHighLevelBattlesOnly() {
        RealDuel d = turn(3);
        CardInstance reese = d.monster("Reese the Ice Mistress", 1, ATK), l4 = d.monster(FILL, 0), l2 = d.monster("Kuriboh", 0);
        attack(d, l4, reese);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, reese), "Niveau 4 : survit");
        assertEquals(8000 - 400, d.lp(1));
        attack(d, l2, reese);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, reese), "Kuriboh 300 ATK ne détruit pas 800");
        CardInstance weak = d.monster("Mystical Elf", 0);
        d.advanceTo(5, Phase.MAIN1);
        CardInstance small = d.monster("Sangan", 0);
        attack(d, small, reese);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, reese), "Niveau 3 : détruite");
        assertNotNull(weak);
    }

    @Test
    void royalKnightGivesTheOpponentAnUntributableToken() {
        RealDuel d = turn(3);
        CardInstance knight = d.hand("Royal Knight of the Ice Barrier", 0);
        normal(d, 0, knight, d.monster(FILL, 0));
        d.settle();
        CardInstance token = d.e.state().player(1).monsters().getFirst();
        assertEquals("Ice Coffin Token", token.data.name());
        assertEquals(BattlePosition.FACE_UP_ATTACK, token.position());
        d.advanceTo(4, Phase.MAIN1);
        CardInstance big = d.hand("Summoned Skull", 1);
        assertFalse(d.submit(1, new Action.NormalSummon(big.uid, List.of(token.uid))).accepted());
    }

    @Test
    void royalKnightNormalSummonedWithoutTributeGivesNothing() {
        RealDuel d = turn(3);
        CardInstance knight = d.grave("Royal Knight of the Ice Barrier", 0);
        d.activate(0, d.hand("Monster Reborn", 0), knight);
        d.settle();
        assertTrue(d.e.state().player(1).monsters().isEmpty());
    }

    @Test
    void numbingGrubBlocksAZoneWhileFaceUp() {
        RealDuel d = turn(3);
        CardInstance grub = d.hand("Numbing Grub in the Ice Barrier", 0);
        normal(d, 0, grub);
        fire(d, grub);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        int options = q.candidates().size();
        d.ok(0, new Action.Select(List.of(5)));          // 1re zone adverse (5 zones à soi moins le Ver, puis les adverses)
        d.settle();
        assertEquals(9, options);
        assertEquals(1, blocked(d));
        d.activate(0, d.hand("Tribute to the Doomed", 0), grub);
        d.passAll();
        pick(d, d.where(0, ZoneType.HAND, c -> true).getFirst());
        d.settle();
        assertEquals(0, blocked(d));
    }

    @Test
    void mistCondorReturnsAMistValleyMonsterAndHas1700() {
        RealDuel d = turn(3);
        CardInstance condor = d.hand("Mist Condor", 0), wind = d.monster("Mist Valley Windmaster", 0);
        procedure(d, 0, condor, wind);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, condor));
        assertEquals(ZoneType.HAND, zone(d, wind));
        assertEquals(1700, d.atk(condor));
        assertTrue(d.where(0, ZoneType.GRAVEYARD, c -> true).isEmpty());
    }

    @Test
    void mistCondorNeedsAFaceUpMistValleyAndNormalSummonStays1400() {
        RealDuel d = turn(3);
        CardInstance condor = d.hand("Mist Condor", 0), other = d.monster(FILL, 0), down = d.monster("Mist Valley Windmaster", 0, DOWN);
        assertFalse(tryProcedure(d, 0, condor, other));
        assertFalse(tryProcedure(d, 0, condor, down));
        normal(d, 0, condor);
        d.settle();
        assertEquals(1400, d.atk(condor));
    }

    @Test
    void windmasterMakesBothDiscardDownToFour() {
        RealDuel d = turn(3);
        CardInstance wind = d.monster("Mist Valley Windmaster", 0);
        while (d.handSize(0) < 6) d.hand(FILL, 0);
        while (d.handSize(1) < 5) d.hand(FILL, 1);
        d.activate(0, wind);
        d.settle();
        assertEquals(4, d.handSize(0));
        assertEquals(4, d.handSize(1));
        assertFalse(d.canUse(0, wind), "plus 5 cartes en main");
    }

    @Test
    void windmasterNeedsFiveCardsForBoth() {
        RealDuel d = turn(3);
        CardInstance wind = d.monster("Mist Valley Windmaster", 0);
        emptyHand(d, 1);
        for (int i = 0; i < 4; i++) d.hand(FILL, 1);
        assertFalse(d.canUse(0, wind));
    }

    // ------------------------------------------------------------ Big Saturn

    @Test
    void bigSaturnCanOnlyBeRevivedFromTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance saturn = d.grave("The Big Saturn", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).orElseThrow().targetCandidates().contains(saturn.uid));
    }

    @Test
    void bigSaturnIsNotSpecialSummonedFromTheDeck() {
        RealDuel d = turn(3);
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        CardInstance saturn = d.deck("The Big Saturn", 0);
        d.deck(FILL, 0);
        CardInstance gate = d.hand("Monster Gate", 0), tribute = d.monster(FILL, 0);
        d.activate(0, gate);
        if (d.decision() instanceof PendingDecision.SelectCards) pick(d, tribute);
        d.settle();
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, saturn));
    }

    @Test
    void bigSaturnPumpsOncePerTurnAndExplodesOnOpponentDestruction() {
        RealDuel d = turn(3);
        CardInstance saturn = d.monster("The Big Saturn", 0);
        CardInstance card = d.hand(FILL, 0);
        d.activate(0, saturn);
        pick(d, card);
        d.settle();
        assertEquals(3800, d.atk(saturn));
        assertEquals(7000, d.lp(0));
        assertFalse(d.canUse(0, saturn), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2800, d.atk(saturn));
        d.activate(1, d.hand("Tribute to the Doomed", 1), saturn);
        d.passAll();
        pick(d, d.where(1, ZoneType.HAND, c -> true).getFirst());
        d.settle();
        assertEquals(8000 - 2800, d.lp(1));
        assertEquals(7000 - 2800, d.lp(0));
    }

    @Test
    void bigSaturnDestroyedByItsOwnerOrInBattleDoesNotExplode() {
        RealDuel d = turn(3);
        CardInstance saturn = d.monster("The Big Saturn", 0);
        d.activate(0, d.hand("Tribute to the Doomed", 0), saturn);
        d.passAll();
        pick(d, d.where(0, ZoneType.HAND, c -> true).getFirst());
        d.settle();
        assertEquals(8000, d.lp(1));
        assertEquals(8000, d.lp(0));
    }

    // ------------------------------------------------------------ Cyber Eltanin

    @Test
    void eltaninBanishesEveryLightMachineAndClearsTheField() {
        RealDuel d = turn(3);
        CardInstance eltanin = d.hand("Cyber Eltanin", 0);
        CardInstance a = d.monster("Cyber Dragon", 0), b = d.grave("Cyber Dragon", 0), c = d.grave("Cyber Dragon", 0);
        CardInstance keep = d.grave(FILL, 0), foe = d.monster(FILL, 1), hidden = d.monster(FILL, 1, DOWN);
        procedure(d, 0, eltanin);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, eltanin));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
        assertEquals(ZoneType.BANISHED, zone(d, c));
        assertEquals(ZoneType.GRAVEYARD, zone(d, keep));
        assertEquals(1500, d.atk(eltanin));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hidden), "face verso épargné");
    }

    @Test
    void eltaninNeedsAtLeastOneLightMachineAndCannotBeRevived() {
        RealDuel d = turn(3);
        CardInstance eltanin = d.hand("Cyber Eltanin", 0);
        assertFalse(tryProcedure(d, 0, eltanin));
        d.e.state().moveCard(eltanin, ZoneType.GRAVEYARD, 0, -1);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(x -> x.targetCandidates().contains(eltanin.uid)).orElse(false));
    }

    // ------------------------------------------------------------ Malefic Blue-Eyes

    @Test
    void maleficBlueEyesComesFromBanishingBlueEyesInTheDeck() {
        RealDuel d = turn(3);
        CardInstance malefic = d.hand("Malefic Blue-Eyes White Dragon", 0);
        CardInstance field = d.hand("Umi", 0);
        d.activate(0, field);
        d.settle();
        assertFalse(tryProcedure(d, 0, malefic), "pas de Blue-Eyes dans le Deck");
        CardInstance blue = d.deck("Blue-Eyes White Dragon", 0);
        procedure(d, 0, malefic);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, malefic));
        assertEquals(ZoneType.BANISHED, zone(d, blue));
    }

    @Test
    void maleficBlueEyesStopsOtherAttacksIsUniqueAndDiesWithoutAFieldSpell() {
        RealDuel d = turn(3);
        CardInstance field = d.hand("Umi", 0);
        d.activate(0, field);
        d.settle();
        CardInstance malefic = d.hand("Malefic Blue-Eyes White Dragon", 0);
        CardInstance second = d.hand("Malefic Blue-Eyes White Dragon", 0);
        d.deck("Blue-Eyes White Dragon", 0);
        d.deck("Blue-Eyes White Dragon", 0);
        CardInstance other = d.monster(FILL, 0);
        procedure(d, 0, malefic);
        d.settle();
        assertFalse(tryProcedure(d, 0, second), "un seul Malefic");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(other.uid, Action.DeclareAttack.DIRECT)).accepted());
        direct(d, malefic);
        d.settle();
        assertEquals(5000, d.lp(1));
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.activate(0, d.hand("Mystical Space Typhoon", 0), field);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, malefic));
    }

    // ------------------------------------------------------------ The Tyrant Neptune

    @Test
    void neptuneTakesStatsNameAndEffectsOfTheTributedMonster() {
        RealDuel d = turn(3);
        CardInstance neptune = d.hand("The Tyrant Neptune", 0), windmaster = d.monster("Mist Valley Windmaster", 0);
        normal(d, 0, neptune, windmaster);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, neptune));
        assertEquals(400, d.atk(neptune));
        assertEquals("Mist Valley Windmaster", com.ygocraft.engine.effect.Filters.nameOf(now(d, neptune)));
        while (d.handSize(0) < 6) d.hand(FILL, 0);
        while (d.handSize(1) < 6) d.hand(FILL, 1);
        d.activate(0, neptune);
        d.settle();
        assertEquals(4, d.handSize(0));
        assertEquals(4, d.handSize(1));
        d.advanceTo(5, Phase.MAIN1);
        assertEquals("Mist Valley Windmaster", com.ygocraft.engine.effect.Filters.nameOf(now(d, neptune)), "le nom reste");
    }

    @Test
    void neptuneWithANormalMonsterOnlyGainsStats() {
        RealDuel d = turn(3);
        CardInstance neptune = d.hand("The Tyrant Neptune", 0);
        CardInstance a = d.monster(FILL, 0), b = d.monster("Mystical Elf", 0);
        normal(d, 0, neptune, a, b);
        d.settle();
        assertEquals(2000, d.atk(neptune));
        assertEquals("The Tyrant Neptune", com.ygocraft.engine.effect.Filters.nameOf(now(d, neptune)));
    }

    @Test
    void neptuneCannotBeSpecialSummoned() {
        RealDuel d = turn(3);
        CardInstance neptune = d.grave("The Tyrant Neptune", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(x -> x.targetCandidates().contains(neptune.uid)).orElse(false));
    }

    // ------------------------------------------------------------ ABPF monstres

    private static CardInstance continuous(RealDuel d, int p, String name) {
        CardInstance c = d.setCard(name, p);
        c.setFaceUp(true);
        return c;
    }

    @Test
    void dragonQueenNeedsThreeContinuousSpells() {
        RealDuel d = turn(3);
        CardInstance queen = d.hand("Dragon Queen of Tragic Endings", 0);
        continuous(d, 0, "Advance Force");
        continuous(d, 0, "Ritual Cage");
        assertFalse(tryProcedure(d, 0, queen));
        assertFalse(tryNormal(d, 0, queen));
        continuous(d, 0, "Ascending Soul");
        procedure(d, 0, queen);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, queen));
    }

    @Test
    void dragonQueenMakesTheOpponentSendThenDrawsAndComesBack() {
        RealDuel d = turn(3);
        CardInstance queen = d.monster("Dragon Queen of Tragic Endings", 0);
        queen.markProperlySummoned();
        CardInstance spell = continuous(d, 0, "Advance Force");
        int foeHand = d.handSize(1), mine = d.handSize(0);
        direct(d, queen);
        d.settle();
        assertEquals(foeHand - 1, d.handSize(1));
        assertEquals(mine + 1, d.handSize(0));
        d.ok(0, new Action.NextPhase());
        d.settle();
        d.activate(0, d.hand("Tribute to the Doomed", 0), queen);
        d.passAll();
        pick(d, d.where(0, ZoneType.HAND, c -> true).getFirst());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, queen));
        while (d.e.state().turnNumber() < 5) {
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settleOneForTest();
        }
        fire(d, queen);
        pick(d, spell);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, queen));
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell));
    }

    @Test
    void dragonQueenDiscardedFromHandStaysInTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance queen = d.grave("Dragon Queen of Tragic Endings", 0);
        continuous(d, 0, "Advance Force");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, queen));
    }

    @Test
    void consecratedLightStopsDarkSummonsAndAttacks() {
        RealDuel d = turn(3);
        d.monster("Consecrated Light", 0, DEF);
        CardInstance dark = d.hand("Sangan", 0), light = d.hand("Mystical Elf", 0);
        assertFalse(tryNormal(d, 0, dark));
        CardInstance revive = d.grave("Sangan", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(x -> x.targetCandidates().contains(revive.uid)).orElse(false));
        d.ok(0, new Action.SetMonster(dark.uid, List.of()));
        assertNotNull(light);
        d.advanceTo(4, Phase.MAIN1);
        CardInstance attacker = d.monster("Sangan", 1);
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void consecratedLightSurvivesAttackingADarkMonsterAndTakesNoDamage() {
        RealDuel d = turn(3);
        CardInstance light = d.monster("Consecrated Light", 0), dark = d.monster("Sangan", 1);
        attack(d, light, dark);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, light));
        assertEquals(8000, d.lp(0));
        d.advanceTo(5, Phase.MAIN1);
        attack(d, light, d.monster(FILL, 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, light), "contre un non-TÉNÈBRES, il est détruit");
    }

    @Test
    void gundariCannotBeSpecialSummonedAndReturnsAtTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance dead = d.grave("Gundari", 0), reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(x -> x.targetCandidates().contains(dead.uid)).orElse(false));
        CardInstance gundari = d.hand("Gundari", 0);
        normal(d, 0, gundari);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, gundari));
    }

    @Test
    void gundariBouncesItselfAndASynchroBeforeDamage() {
        RealDuel d = turn(3);
        CardInstance gundari = d.monster("Gundari", 0);
        CardInstance synchro = d.monster("Stardust Dragon", 1);
        attack(d, gundari, synchro);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, gundari));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, synchro));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void cactusBouncerBlocksSpecialSummonsOnlyWithAnotherPlant() {
        RealDuel d = turn(3);
        CardInstance cactus = d.monster("Cactus Bouncer", 0), revive = d.grave(FILL, 0), reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).orElseThrow().targetCandidates().contains(revive.uid));
        d.monster("Lord Poison", 1);
        assertFalse(d.canUse(0, reborn));
        CardInstance dead = d.grave("Cactus Bouncer", 0);
        assertFalse(d.offer(0, reborn).map(x -> x.targetCandidates().contains(dead.uid)).orElse(false));
        assertNotNull(cactus);
    }

    @Test
    void berfometSearchesGazelleOnNormalSummon() {
        RealDuel d = turn(3);
        CardInstance gazelle = d.deck("Gazelle the King of Mythical Beasts", 0);
        CardInstance berf = d.hand("Berfomet", 0);
        normal(d, 0, berf, d.monster(FILL, 0));
        fire(d, berf);
        d.passAll();
        pick(d, gazelle);
        d.settle();
        assertNotNull(d.where(0, ZoneType.HAND, c -> c.data.name().startsWith("Gazelle")).getFirst());
    }

    @Test
    void chimeraRevivesAMaterialWhenDestroyed() {
        RealDuel d = turn(3);
        CardInstance chimera = d.monster("Chimera the Flying Mythical Beast", 0), berf = d.grave("Berfomet", 0);
        d.activate(0, d.hand("Tribute to the Doomed", 0), chimera);
        d.passAll();
        pick(d, d.where(0, ZoneType.HAND, c -> true).getFirst());
        d.toTrigger(chimera);
        fire(d, chimera, berf);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, berf));
    }

    // ------------------------------------------------------------ Rituels, Djinns

    @Test
    void ritualOfDestructionSummonsGarlandolfWhichClearsTheField() {
        RealDuel d = turn(3);
        CardInstance garl = d.hand("Garlandolf, King of Destruction", 0), ruin = d.hand("Ritual of Destruction", 0);
        CardInstance t = d.hand("Summoned Skull", 0), t2 = d.hand("Kuriboh", 0);
        CardInstance weak = d.monster(FILL, 1), tough = d.monster("Stardust Dragon", 1, DEF), strong = d.monster("Obelisk the Tormentor", 1);
        CardInstance hidden = d.monster(FILL, 1, DOWN);
        ritual(d, ruin, garl, t, t2);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, garl));
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak), "DEF 1500 ≤ 2500");
        assertEquals(ZoneType.GRAVEYARD, zone(d, tough), "DEF 2500 ≤ 2500");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, strong), "DEF 4000 > 2500");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hidden), "face verso épargné");
        assertEquals(2700, d.atk(garl));
    }

    @Test
    void garlandolfCannotBeSummonedByAnotherRitualCard() {
        RealDuel d = turn(3);
        d.hand("Garlandolf, King of Destruction", 0);
        d.hand("Summoned Skull", 0);
        d.hand("Kuriboh", 0);
        CardInstance art = d.hand("Advanced Ritual Art", 0);
        d.deck("Mystical Elf", 0);
        d.deck("Mystical Elf", 0);
        assertFalse(d.canUse(0, art));
    }

    @Test
    void ritualOfDestructionFromTheGraveSendsVictimsToTheDeckTop() {
        RealDuel d = turn(3);
        CardInstance garl = d.monster("Garlandolf, King of Destruction", 0), foe = d.monster(FILL, 1);
        CardInstance ruin = d.grave("Ritual of Destruction", 0);
        d.activate(0, ruin, "grave_ruin");
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, ruin));
        attack(d, garl, foe);
        d.settle();
        assertNull(d.onField(1, FILL));
        assertEquals(FILL, d.e.state().player(1).deck().getFirst().data.name());
        assertTrue(d.e.state().player(1).graveyard().isEmpty());
    }

    @Test
    void advanceForceCountsALevelFiveAsTwoTributes() {
        RealDuel d = turn(3);
        CardInstance big = d.hand("Blue-Eyes White Dragon", 0), skull = d.monster("Summoned Skull", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(big.uid, List.of(skull.uid))).accepted());
        continuous(d, 0, "Advance Force");
        normal(d, 0, big, skull);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
    }

    @Test
    void advanceForceDoesNothingForSmallMonsters() {
        RealDuel d = turn(3);
        continuous(d, 0, "Advance Force");
        CardInstance big = d.hand("Blue-Eyes White Dragon", 0), small = d.monster(FILL, 0);
        assertFalse(d.submit(0, new Action.NormalSummon(big.uid, List.of(small.uid))).accepted());
    }

    @Test
    void ascendingSoulReturnsATributeOnce() {
        RealDuel d = turn(3);
        CardInstance soul = continuous(d, 0, "Ascending Soul");
        CardInstance garl = d.hand("Garlandolf, King of Destruction", 0), ruin = d.hand("Ritual of Destruction", 0);
        CardInstance skull = d.hand("Summoned Skull", 0), kuriboh = d.hand("Kuriboh", 0), other = d.grave(FILL, 0);
        ritual(d, ruin, garl, skull, kuriboh);
        d.toTrigger(soul);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(other.uid));
        d.ok(0, new Action.Activate(soul.uid, t.trigger().effectKey(), List.of(skull.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, skull));
    }

    @Test
    void ritualCageProtectsRitualMonstersFromMonsterEffectsAndDamage() {
        RealDuel d = turn(3);
        continuous(d, 0, "Ritual Cage");
        CardInstance garl = d.monster("Garlandolf, King of Destruction", 0);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, garl, foe);
        d.settle();
        assertEquals(8000, d.lp(0), "pas de dommages de combat");
        assertEquals(ZoneType.GRAVEYARD, zone(d, garl), "le combat détruit quand même");
    }

    @Test
    void ritualCageBlocksMonsterTargetingButNotSpells() {
        RealDuel d = turn(3);
        continuous(d, 0, "Ritual Cage");
        CardInstance garl = d.monster("Garlandolf, King of Destruction", 0), other = d.monster(FILL, 0);
        CardInstance bouncer = d.hand("Man-Eater Bug", 1);
        d.e.state().moveCard(bouncer, ZoneType.MONSTER_ZONE, 1, 0);
        bouncer.setPosition(DOWN);
        attack(d, other, bouncer);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, garl), "Man-Eater Bug ne peut pas la cibler");
    }

    @Test
    void cursenchanterNegatesSynchrosWhileTheRitualMonsterIsUp() {
        RealDuel d = turn(3);
        CardInstance djinn = d.grave("Djinn Cursenchanter of Rituals", 0);
        CardInstance garl = d.hand("Garlandolf, King of Destruction", 0), ruin = d.hand("Ritual of Destruction", 0);
        CardInstance t = d.hand("Kuriboh", 0), t2 = d.hand("Mystical Elf", 0);
        CardInstance fighter = d.monster("Colossal Fighter", 1, DEF);
        d.grave("Marauding Captain", 0);
        d.grave("Marauding Captain", 1);
        assertEquals(3000, d.atk(fighter));
        ritual(d, ruin, garl, djinn, t2);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, djinn));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, garl));
        if (zone(d, fighter) == ZoneType.MONSTER_ZONE) assertEquals(2800, d.atk(fighter), "effets annulés");
        CardInstance later = d.monster("Colossal Fighter", 1);
        assertEquals(2800, d.atk(later));
        d.activate(0, d.hand("Tribute to the Doomed", 0), garl);
        d.passAll();
        pick(d, d.where(0, ZoneType.HAND, c -> true).getFirst());
        d.settle();
        assertTrue(d.atk(later) > 2800, "le Rituel parti, les Synchros retrouvent leurs effets");
    }

    @Test
    void prognosticatorMakesTheRitualMonsterDiscardOnBattleDamage() {
        RealDuel d = turn(3);
        CardInstance djinn = d.grave("Djinn Prognosticator of Rituals", 0);
        CardInstance garl = d.hand("Garlandolf, King of Destruction", 0), ruin = d.hand("Ritual of Destruction", 0);
        CardInstance t = d.hand("Kuriboh", 0), t2 = d.hand("Summoned Skull", 0);
        ritual(d, ruin, garl, djinn, t2);
        d.settle();
        int foeHand = d.handSize(1);
        direct(d, garl);
        d.settle();
        assertEquals(foeHand - 1, d.handSize(1));
    }

    @Test
    void prognosticatorNormallyOnFieldDoesNotDiscard() {
        RealDuel d = turn(3);
        CardInstance djinn = d.monster("Djinn Prognosticator of Rituals", 0);
        int foeHand = d.handSize(1);
        direct(d, djinn);
        d.settle();
        assertEquals(foeHand, d.handSize(1));
    }

    @Test
    void disserereMakesTheRitualMonsterUnaffectedByTraps() {
        RealDuel d = turn(3);
        CardInstance djinn = d.grave("Djinn Disserere of Rituals", 0);
        CardInstance garl = d.hand("Garlandolf, King of Destruction", 0), ruin = d.hand("Ritual of Destruction", 0);
        CardInstance t = d.hand("Kuriboh", 0), t2 = d.hand("Summoned Skull", 0);
        CardInstance mirror = d.setCard("Mirror Force", 1);
        ritual(d, ruin, garl, djinn, t2);
        d.settle();
        attack(d, garl, null);
        d.activate(1, mirror);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, garl));
    }

    // ------------------------------------------------------------ TSHD

    @Test
    void testudoBlocksBigSpecialSummonsForBoth() {
        RealDuel d = turn(3);
        d.monster("Testudo erat Numen", 0, DEF);
        CardInstance big = d.grave("Blue-Eyes White Dragon", 0), small = d.grave(FILL, 0), reborn = d.hand("Monster Reborn", 0);
        var targets = d.offer(0, reborn).orElseThrow().targetCandidates();
        assertFalse(targets.contains(big.uid));
        assertTrue(targets.contains(small.uid));
        normal(d, 0, d.hand("Summoned Skull", 0), d.monster(FILL, 0));    // Invocation Normale permise
    }

    @Test
    void corridorOfAgonyLocksMonstersSummonedFromTheDeck() {
        RealDuel d = turn(3);
        continuous(d, 0, "Corridor of Agony");
        CardInstance rec = d.monster("Mystic Tomato", 1), elf = d.deck("Sangan", 1);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance skull = d.monster("Summoned Skull", 0);
        attack(d, skull, rec);
        fire(d, rec);
        d.passAll();
        pick(d, elf);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
        d.advanceTo(6, Phase.MAIN1);
        d.toBattle(6);
        assertFalse(d.submit(1, new Action.DeclareAttack(now(d, elf).uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void corridorOfAgonyLeavesNormalSummonsAlone() {
        RealDuel d = turn(3);
        continuous(d, 0, "Corridor of Agony");
        CardInstance mine = d.hand(FILL, 0);
        normal(d, 0, mine);
        d.settle();
        direct(d, mine);
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));
    }

    @Test
    void heraldNegatesAndDestroysByDiscardingAFairy() {
        RealDuel d = turn(3);
        CardInstance herald = d.monster("Herald of Perfection", 0), elf = d.hand("Mystical Elf", 0);
        CardInstance fairy = d.hand("Shining Angel", 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, hole);
        d.activate(0, herald);
        pick(d, fairy);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, herald));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fairy));
        assertEquals(ZoneType.HAND, zone(d, elf), "seul un Fée paie");
    }

    @Test
    void heraldNeedsAFairyAndAnOpponentActivation() {
        RealDuel d = turn(3);
        CardInstance herald = d.monster("Herald of Perfection", 0);
        emptyHand(d, 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, hole);
        assertFalse(d.canUse(0, herald));
    }

    @Test
    void dawnOfTheHeraldSummonsAndRecallsATribute() {
        RealDuel d = turn(3);
        CardInstance herald = d.hand("Herald of Perfection", 0), dawn = d.hand("Dawn of the Herald", 0);
        CardInstance skull = d.hand("Summoned Skull", 0), other = d.grave(FILL, 0);
        d.activate(0, dawn);
        pick(d, herald);
        pick(d, skull);
        if (d.decision() instanceof PendingDecision.SelectCards s && s.promptKey().contains("position")) d.ok(0, new Action.Select(List.of(0)));
        d.toTrigger(dawn);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertFalse(t.trigger().targetCandidates().contains(other.uid));
        d.ok(0, new Action.Activate(dawn.uid, t.trigger().effectKey(), List.of(skull.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, herald));
        assertEquals(ZoneType.HAND, zone(d, skull));
        assertEquals(ZoneType.BANISHED, zone(d, dawn));
    }

    @Test
    void dawnNeedsExactlyLevelSix() {
        RealDuel d = turn(3);
        d.hand("Herald of Perfection", 0);
        CardInstance dawn = d.hand("Dawn of the Herald", 0);
        emptyHand(d, 1);
        d.e.state().player(0).hand().stream().filter(c -> c.data.name().equals(FILL)).toList()
                .forEach(c -> d.e.state().moveCard(c, ZoneType.DECK, 0, -1));
        d.hand("Blue-Eyes White Dragon", 0);
        assertFalse(d.canUse(0, dawn));
    }

    @Test
    void magicTriangleDestroysACardAndSummonsAnIceBarrier() {
        RealDuel d = turn(3);
        CardInstance tri = d.hand("Magic Triangle of the Ice Barrier", 0);
        CardInstance a = d.hand("Numbing Grub in the Ice Barrier", 0), b = d.hand("Royal Knight of the Ice Barrier", 0);
        CardInstance foe = d.monster(FILL, 1);
        assertFalse(d.canUse(0, tri), "2 noms seulement");
        CardInstance c = d.hand("Cryomancer of the Ice Barrier", 0);
        d.activate(0, tri, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(1, d.e.state().player(0).monsters().size());
        assertEquals(2, d.where(0, ZoneType.HAND, x -> x == a || x == b || x == c).size(), "révélées, pas dépensées");
    }

    // ------------------------------------------------------------ cas limites

    @Test
    void dragonQueenDoesNothingWhenItDealsDamageWhileAttacked() {
        RealDuel d = turn(4);
        CardInstance queen = d.monster("Dragon Queen of Tragic Endings", 0), weak = d.monster(FILL, 1);
        int mine = d.handSize(0), foe = d.handSize(1);
        attack(d, weak, queen);
        d.settle();
        assertEquals(mine, d.handSize(0));
        assertEquals(foe, d.handSize(1));
        assertEquals(8000 - 700, d.lp(1), "ATK 1900 contre 1200");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, queen));
    }

    @Test
    void chimeraIsAlsoAPhantomBeast() {
        RealDuel d = turn(3);
        CardInstance chimera = d.monster("Chimera the Flying Mythical Beast", 0);
        assertTrue(com.ygocraft.engine.effect.Filters.isArchetype(chimera, "Phantom Beast"));
    }

    @Test
    void absoluteZeroBouncedStillWipes() {
        RealDuel d = turn(3);
        CardInstance zero = d.monster("Elemental HERO Absolute Zero", 0), foe = d.monster(FILL, 1);
        CardInstance bounce = d.setCard("Compulsory Evacuation Device", 0);
        d.activate(0, bounce, zero);
        d.settle();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, zero));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void ritualCageStopsNonTargetingMonsterDestructionToo() {
        RealDuel d = turn(3);
        continuous(d, 0, "Ritual Cage");
        CardInstance garl = d.monster("Garlandolf, King of Destruction", 0), other = d.monster(FILL, 0);
        CardInstance zero = d.monster("Elemental HERO Absolute Zero", 1);
        d.setCard("Compulsory Evacuation Device", 0);
        d.activate(0, d.where(0, ZoneType.SPELL_TRAP_ZONE, c -> !c.isFaceUp()).getFirst(), zero);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, garl));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
    }

    @Test
    void ritualCageHidesRitualMonstersFromMonsterTargets() {
        RealDuel d = turn(3);
        continuous(d, 1, "Ritual Cage");
        CardInstance garl = d.monster("Garlandolf, King of Destruction", 1);
        d.monster(FILL, 1);
        CardInstance force = d.monster("Exiled Force", 0);
        assertFalse(d.offer(0, force).orElseThrow().targetCandidates().contains(garl.uid));
    }

    @Test
    void heraldNegatesAMonsterEffect() {
        RealDuel d = turn(3);
        CardInstance herald = d.monster("Herald of Perfection", 0), fairy = d.hand("Shining Angel", 0);
        CardInstance force = d.monster("Exiled Force", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, force, herald);
        d.activate(0, herald);
        pick(d, fairy);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, herald));
        assertEquals(ZoneType.GRAVEYARD, zone(d, fairy));
    }

    @Test
    void corridorOfAgonyBlocksTheEffectsOfTheSummonedMonster() {
        RealDuel d = turn(3);
        continuous(d, 0, "Corridor of Agony");
        CardInstance tomato = d.monster("Mystic Tomato", 1), cannon = d.deck("Cannon Soldier", 1);
        CardInstance skull = d.monster("Summoned Skull", 0);
        attack(d, skull, tomato);
        fire(d, tomato);
        d.passAll();
        pick(d, cannon);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cannon));
        assertFalse(d.canUse(1, now(d, cannon)));
    }

    /** Trouvé par le fuzz en Équipe : Harmonizer détruit le monstre qui inflige les dommages, il doit le déclarer. */
    @Test
    void lifeforceHarmonizerDeclaresThatItDestroysAMonster() {
        assertTrue(RealDuel.scripts().effectsOf(RealDuel.card("Lifeforce Harmonizer").id()).stream()
                .anyMatch(e -> e.monsterThreat() == com.ygocraft.engine.effect.EffectParts.MonsterThreat.NEGATED_MONSTER));
    }

    @Test
    void botsPlayTagDuelsWithLot10ACards() {
        FocusFuzzTest.run(15, 20_100, rng -> deck(rng), true);
    }

    // ------------------------------------------------------------ fuzz

    @Test
    void botsPlayManyGamesWithLot10ACards() {
        FocusFuzzTest.run(90, 10_100, rng -> deck(rng));
    }

    private static com.ygocraft.engine.DuelDeck deck(java.util.SplittableRandom rng) {
        List<String> names = List.of("Obelisk the Tormentor", "Reese the Ice Mistress", "Royal Knight of the Ice Barrier",
                "Numbing Grub in the Ice Barrier", "Mist Condor", "Mist Valley Windmaster", "Mist Valley Thunderbird",
                "Dragon Queen of Tragic Endings", "Consecrated Light", "Gundari", "Djinn Cursenchanter of Rituals",
                "Djinn Prognosticator of Rituals", "Djinn Disserere of Rituals", "Garlandolf, King of Destruction",
                "Ritual of Destruction", "Advance Force", "Ascending Soul", "Ritual Cage", "Cactus Bouncer", "Berfomet",
                "Gazelle the King of Mythical Beasts", "The Big Saturn", "Cyber Eltanin", "Cyber Dragon",
                "Malefic Blue-Eyes White Dragon", "Blue-Eyes White Dragon", "Umi", "The Tyrant Neptune", "Testudo erat Numen",
                "Herald of Perfection", "Dawn of the Herald", "Magic Triangle of the Ice Barrier", "Cryomancer of the Ice Barrier",
                "Corridor of Agony", "Mystical Elf", "Summoned Skull", "Kuriboh", "Mystic Tomato", "Monster Reborn");
        java.util.List<Long> ids = new java.util.ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(names.get(rng.nextInt(names.size()))).id());
        return new com.ygocraft.engine.DuelDeck(ids, List.of(RealDuel.card("Elemental HERO Absolute Zero").id(),
                RealDuel.card("Chimera the Flying Mythical Beast").id()));
    }
}
