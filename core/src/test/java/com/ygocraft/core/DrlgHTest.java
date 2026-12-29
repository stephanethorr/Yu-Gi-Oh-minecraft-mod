package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Dragons of Legend, lot H (et Special Schedule). */
class DrlgHTest {

    private static final BattlePosition DEF = BattlePosition.FACE_UP_DEFENSE;

    static RealDuel clean(int turn) {
        RealDuel d = turn(turn);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    @Test
    void magicHandSendsSearchedCardAndBurnsOnlyOnce() {
        RealDuel d = clean(1);
        CardInstance magic = d.monster("Magic Hand", 1);
        CardInstance rota = d.hand("Reinforcement of the Army", 0);
        CardInstance warrior = onDeck(d, "Marauding Captain", 0);
        d.activate(0, rota);
        d.passAll();
        pick(d, warrior);
        fire(d, magic);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, warrior));
        assertEquals(7200, d.lp(0));
        CardInstance rota2 = d.hand("Reinforcement of the Army", 0);
        CardInstance warrior2 = onDeck(d, "Marauding Captain", 0);
        d.activate(0, rota2);
        d.passAll();
        pick(d, warrior2);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, warrior2), "une seule fois tant qu'elle est face recto");
        assertEquals(7200, d.lp(0));
    }

    @Test
    void magicHandIgnoresDrawsAndOwnSearches() {
        RealDuel d = clean(1);
        CardInstance magic = d.monster("Magic Hand", 0);
        CardInstance rota = d.hand("Reinforcement of the Army", 0);
        onDeck(d, "Marauding Captain", 0);
        d.activate(0, rota);
        d.passAll();
        pick(d, d.e.state().player(0).deck().stream().filter(c -> c.data.name().equals("Marauding Captain")).findFirst().orElseThrow());
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(8000, d.lp(1));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void fireHandDestroysThenSummonsIceHandFromDeck() {
        RealDuel d = clean(2);
        CardInstance fire = d.monster("Fire Hand", 0);
        CardInstance foe = d.monster("Summoned Skull", 1), other = d.monster("Mystical Elf", 1);
        CardInstance ice = onDeck(d, "Ice Hand", 0);
        attack(d, foe, fire);
        fire(d, fire, other);
        d.passAll();
        pick(d, ice);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fire));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ice));
    }

    @Test
    void fireHandCanDeclineTheSummonAndIgnoresOwnDestruction() {
        RealDuel d = clean(2);
        CardInstance fire = d.monster("Fire Hand", 0);
        d.monster("Summoned Skull", 1);
        CardInstance ice = onDeck(d, "Ice Hand", 0);
        CardInstance skull = d.e.state().player(1).monsters().getFirst();
        attack(d, skull, fire);
        fire(d, fire, skull);
        d.passAll();
        pick(d);
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, ice));
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        RealDuel o = clean(1);
        CardInstance mine = o.monster("Fire Hand", 0);
        o.monster("Summoned Skull", 1);
        o.activate(0, o.hand("Dark Hole", 0));
        o.passAll();
        assertFalse(o.decision() instanceof PendingDecision.PlaceTrigger, "détruit par mon propre effet");
    }

    @Test
    void iceHandDestroysASetBackrowByEffectAndCanBeCanceledIfNoBackrow() {
        RealDuel d = clean(2);
        CardInstance ice = d.monster("Ice Hand", 0);
        CardInstance trap = d.setCard("Mirror Force", 1);
        CardInstance fire = onDeck(d, "Fire Hand", 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.passAll();
        fire(d, ice, trap);
        d.passAll();
        pick(d, fire);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fire));
    }

    @Test
    void prominenceHandNeedsAHandMonster() {
        RealDuel d = clean(1);
        CardInstance pro = d.hand("Prominence Hand", 0);
        assertFalse(tryProcedure(d, 0, pro));
        d.monster("Ice Hand", 0);
        procedure(d, 0, pro);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pro));
    }

    @Test
    void berserkerSoulExcavatesUntilNonMonsterAndKeepsItOnTop() {
        RealDuel d = clean(3);
        CardInstance attacker = d.monster("Mystical Elf", 0);
        CardInstance soul = d.hand("Berserker Soul", 0), extra = d.hand("Dark Hole", 0);
        CardInstance spell = onDeck(d, "Raigeki Break", 0);
        CardInstance m2 = onDeck(d, "Summoned Skull", 0), m1 = onDeck(d, "Mystical Elf", 0);
        d.e.state().reorderDeckTop(0, java.util.List.of(m1, m2, spell));
        attack(d, attacker, null);
        for (int i = 0; i < 20 && !d.canUse(0, soul); i++) d.settleOneForTest();
        d.activate(0, soul);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, extra));
        assertEquals(ZoneType.GRAVEYARD, zone(d, m1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, m2));
        assertEquals(ZoneType.DECK, zone(d, spell));
        assertEquals(spell.uid, d.e.state().player(0).deck().getFirst().uid);
        assertEquals(8000 - 800 - 1000, d.lp(1));
    }

    @Test
    void berserkerSoulNeedsAHandAndSmallDirectDamage() {
        RealDuel d = clean(3);
        CardInstance attacker = d.monster("Summoned Skull", 0);
        CardInstance soul = d.hand("Berserker Soul", 0);
        d.hand("Dark Hole", 0);
        attack(d, attacker, null);
        for (int i = 0; i < 6; i++) if (!d.canUse(0, soul) && !(d.decision() instanceof PendingDecision.OpenGameState)) d.settleOneForTest();
        assertFalse(d.canUse(0, soul), "2500 dégâts : trop");
    }

    @Test
    void sabatielSearchesAFusionSpellPayingHalf() {
        RealDuel d = clean(1);
        CardInstance stone = d.hand("Sabatiel - The Philosopher's Stone", 0);
        CardInstance poly = onDeck(d, "Polymerization", 0);
        assertFalse(d.canUse(0, stone), "pas de Winged Kuriboh au Cimetière");
        d.grave("Winged Kuriboh", 0);
        d.activate(0, stone);
        d.passAll();
        pick(d, poly);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, poly));
        assertEquals(4000, d.lp(0));
    }

    @Test
    void sabatielInGraveyardBanishesThreeAndAddsTheHighestAtk() {
        RealDuel d = clean(1);
        CardInstance elf = d.monster("Mystical Elf", 0), skull = d.monster("Summoned Skull", 1);
        CardInstance a = d.grave("Sabatiel - The Philosopher's Stone", 0), b = d.grave("Sabatiel - The Philosopher's Stone", 0);
        assertFalse(d.canUse(0, a), "il en faut trois");
        CardInstance c = d.grave("Sabatiel - The Philosopher's Stone", 0);
        d.activate(0, a, elf);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
        assertEquals(ZoneType.BANISHED, zone(d, c));
        assertEquals(800 + 2500, d.atk(elf));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(800, d.atk(elf));
    }

    @Test
    void shadowImpulseBringsAnotherSynchroOfSameLevelAndType() {
        RealDuel d = clean(1);
        CardInstance dead = d.summonedMonster("Magical Android", 0);
        CardInstance impulse = d.setCard("Shadow Impulse", 0);
        d.e.state().createCard(RealDuel.card("Magical Android"), 0, ZoneType.EXTRA_DECK);
        CardInstance other = extra(d, "Daigusto Gulldos", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.untilOffered(0, impulse);
        d.activate(0, impulse, dead);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    @Test
    void battleFusionAddsOpposingAtkUntilEndOfDamageStep() {
        RealDuel d = clean(2);
        CardInstance fusion = d.monster("Flame Swordsman", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance trick = d.setCard("Battle Fusion", 0);
        attack(d, foe, fusion);
        d.activate(0, trick);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fusion));
        assertEquals(8000 - (1800 + 2500 - 2500), d.lp(1));
        assertEquals(1800, d.atk(fusion));
    }

    @Test
    void trolleyGivesEightHundredToTheXyzSummonedWithIt() {
        RealDuel d = clean(1);
        CardInstance a = d.summonedMonster("Express Train Trolley Olley", 0), b = d.summonedMonster("Express Train Trolley Olley", 0);
        CardInstance x = extra(d, "Gem-Knight Pearl", 0);
        xyz(d, x, a, b);
        d.settle();
        assertEquals(2600 + 1600, d.atk(x));
    }

    static void xyz(RealDuel d, CardInstance x, CardInstance... mats) {
        d.ok(0, new Action.ProcedureSummon(x.uid, java.util.Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE));
        if (d.decision() instanceof PendingDecision.SelectCards s && s.min() == 1 && s.max() == 1) d.ok(0, new Action.Select(java.util.List.of(0)));
    }

    @Test
    void lionheartedHalvesOnlyDuringItsAttack() {
        RealDuel d = clean(3);
        CardInstance lion = d.monster("Lionhearted Locomotive", 0);
        CardInstance foe = d.monster("Mystical Elf", 1);
        attack(d, lion, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(8000 - (1200 - 800), d.lp(1));
        assertEquals(2400, d.atk(lion));
    }

    @Test
    void specialScheduleSummonsBigMachineAndRecoversLevel10WhenSetCardIsSent() {
        RealDuel d = clean(1);
        CardInstance big = d.grave("Ancient Gear Gadjiltron Dragon", 0);
        CardInstance card = d.hand("Special Schedule", 0);
        d.activate(0, card, big);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
        assertTrue(now(d, big).position().isDefense());
        RealDuel o = clean(1);
        CardInstance set = o.setCard("Special Schedule", 0);
        CardInstance ten = o.grave("Malefic Cyber End Dragon", 0);
        CardInstance ten2 = o.grave("Machina Force", 0);
        o.activate(0, o.hand("Heavy Storm", 0));
        o.passAll();
        o.toTrigger(set);
        fire(o, set, ten2);
        o.passAll();
        o.settle();
        assertEquals(ZoneType.HAND, zone(o, ten2));
        assertEquals(ZoneType.GRAVEYARD, zone(o, ten));
    }

    @Test
    void magicHandCanStillBeUsedAfterLeavingAndReturningToTheField() {
        RealDuel d = clean(1);
        CardInstance rota = d.hand("Reinforcement of the Army", 0);
        CardInstance warrior = onDeck(d, "Marauding Captain", 0);
        d.activate(0, rota);
        d.passAll();
        pick(d, warrior);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, warrior), "rien sans Magic Hand face recto");
        d.monster("Magic Hand", 1, DEF);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, warrior), "pas de déclenchement après coup");
    }

    @Test
    void berserkerSoulStopsAtEightExcavations() {
        RealDuel d = clean(3);
        CardInstance attacker = d.monster("Mystical Elf", 0);
        CardInstance soul = d.hand("Berserker Soul", 0);
        d.hand("Dark Hole", 0);
        java.util.List<CardInstance> top = new java.util.ArrayList<>();
        for (int i = 0; i < 10; i++) top.add(onDeck(d, "Mystical Elf", 0));
        d.e.state().reorderDeckTop(0, top);
        attack(d, attacker, null);
        for (int i = 0; i < 20 && !d.canUse(0, soul); i++) d.settleOneForTest();
        d.activate(0, soul);
        d.passAll();
        d.settle();
        assertEquals(8000 - 800 - 8 * 500, d.lp(1));
        assertEquals(ZoneType.DECK, zone(d, top.get(8)));
    }

    @Test
    void shadowImpulseNeedsAMatchingSynchro() {
        RealDuel d = clean(1);
        d.summonedMonster("Magical Android", 0);
        CardInstance impulse = d.setCard("Shadow Impulse", 0);
        extra(d, "Magical Android", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Dark Hole", 1));
        d.passAll();
        assertFalse(d.canUse(0, impulse), "même nom : refusé");
    }

    @Test
    void magicHandDoesNotAnswerASearchDuringTheDamageStep() {
        RealDuel d = clean(3);
        d.monster("Magic Hand", 1);
        CardInstance attacker = d.monster("Summoned Skull", 1);
        CardInstance sangan = d.monster("Sangan", 0);
        CardInstance found = onDeck(d, "Mystical Elf", 0);
        d.advanceTo(4, Phase.MAIN1);
        attack(d, attacker, sangan);
        fire(d, sangan);
        d.passAll();
        pick(d, found);
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger, "Magic Hand proposée en Damage Step");
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, found));
        assertEquals(ZoneType.GRAVEYARD, zone(d, sangan));
    }

    /** Valeur pendant la Damage Step, lue à la fenêtre « avant le calcul ». */
    private static int atkInDamageStep(RealDuel d, CardInstance lion) {
        d.passAll();
        return d.atk(lion);
    }

    @Test
    void lionheartedHalvesOverEarlierBoostsButKeepsLaterOnesAndEquips() {
        RealDuel d = clean(3);
        CardInstance lion = d.monster("Lionhearted Locomotive", 0);
        CardInstance foe = d.monster("Mystical Elf", 1);
        d.activate(0, d.hand("Rush Recklessly", 0), lion);
        d.passAll();
        d.settle();
        assertEquals(3100, d.atk(lion));
        attack(d, lion, foe);
        d.settle();
        assertEquals(8000 - (1200 - 800), d.lp(1), "Rush Recklessly effacé par « devient »");
        assertEquals(2400, d.atk(lion), "et il ne revient pas après la Damage Step");
        RealDuel o = clean(3);
        CardInstance l2 = o.monster("Lionhearted Locomotive", 0);
        CardInstance axe = o.hand("Axe of Despair", 0);
        o.activate(0, axe, l2);
        o.passAll();
        o.settle();
        CardInstance f2 = o.monster("Mystical Elf", 1);
        attack(o, l2, f2);
        o.settle();
        assertEquals(8000 - (1200 - 800), o.lp(1), "l'Équipement antérieur est écrasé");
        assertEquals(3400, o.atk(l2), "puis revient");
    }

    @Test
    void lionheartedAddsAuraAndBoostGainedAfterTheHalving() {
        RealDuel d = clean(3);
        CardInstance lion = d.monster("Lionhearted Locomotive", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance rush = d.hand("Rush Recklessly", 0);
        attack(d, lion, foe);
        for (int i = 0; i < 20 && d.atk(lion) != 1200; i++) d.settleOneForTest();
        assertEquals(1200, d.atk(lion));
        d.activate(0, rush, lion);
        d.passAll();
        d.settle();
        assertEquals(8000 - (2500 - 1900), d.lp(0), "1200 + 700");
    }
}
