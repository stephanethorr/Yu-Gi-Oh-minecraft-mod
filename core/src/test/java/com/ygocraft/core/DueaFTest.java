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

/** Duelist Alliance et ses produits, lot F. */
class DueaFTest {

    private static RealDuel start(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static int lp(RealDuel d, int p) { return d.e.state().player(p).lifePoints(); }

    private static int atk(RealDuel d, CardInstance c) { return d.e.effectiveAtk(now(d, c)); }

    private static int def(RealDuel d, CardInstance c) { return d.e.effectiveDef(now(d, c)); }

    private static CardInstance extra(RealDuel d, String name, int p) {
        return d.e.state().createCard(RealDuel.card(name), p, ZoneType.EXTRA_DECK);
    }

    // ------------------------------------------------------------------ YS14

    @Test
    void goldenDragonTributesThenReturns() {
        RealDuel d = start(3);
        CardInstance golden = d.monster("Golden Dragon Summoner", 0);
        assertFalse(d.canUse(0, golden), "seul : la cible ne resterait pas");
        CardInstance fodder = d.monster("Kuriboh", 0), foe = d.monster("Celtic Guardian", 1);
        d.activate(0, golden);
        pick(d, fodder);
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards; i++) pick(d, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertEquals(ZoneType.HAND, zone(d, foe));
        d.monster("Kuriboh", 0);
        d.monster("Celtic Guardian", 1);
        assertFalse(d.canUse(0, golden), "une fois par tour");
    }

    @Test
    void blueDragonSearchesANormalMonsterWhenSentFromTheField() {
        RealDuel d = start(3);
        CardInstance blue = d.monster("Blue Dragon Summoner", 0);
        CardInstance wanted = d.deck("Celtic Guardian", 0);
        d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        attack(d, blue, d.onField(1, "Blue-Eyes White Dragon"));
        fire(d, blue);
        pick(d, wanted);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, wanted));
    }

    @Test
    void redSparrowOnlyWhenTheOpponentAttackedIt() {
        RealDuel d = start(4);
        CardInstance sparrow = d.monster("Red Sparrow Summoner", 0);
        CardInstance wanted = d.deck("Science Soldier", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(4);
        attack(d, dragon, sparrow);
        fire(d, sparrow);
        pick(d, wanted);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wanted));
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, wanted).position());
    }

    @Test
    void redSparrowDoesNotTriggerWhenItAttacked() {
        RealDuel d = start(3);
        CardInstance sparrow = d.monster("Red Sparrow Summoner", 0);
        d.deck("Science Soldier", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        attack(d, sparrow, dragon);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, sparrow));
        assertNull(d.onField(0, "Science Soldier"));
    }

    @Test
    void whiteTigerSummonsANormalAndBoostsEverything() {
        RealDuel d = start(3);
        CardInstance tiger = d.hand("White Tiger Summoner", 0), wanted = d.hand("Celtic Guardian", 0);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        normal(d, 0, tiger);
        fire(d, tiger);
        pick(d, wanted);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wanted));
        assertEquals(1000 + 100, atk(d, tiger));
        assertEquals(1400 + 100, atk(d, wanted));
        assertEquals(1200 + 100, def(d, wanted));
        assertEquals(1400, atk(d, foe));
    }

    @Test
    void greenTurtleFlipDestroys() {
        RealDuel d = start(4);
        CardInstance turtle = d.monster("Green Turtle Summoner", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance attacker = d.monster("Celtic Guardian", 1);
        d.toBattle(4);
        attack(d, attacker, turtle);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, attacker));
    }

    // ------------------------------------------------------------------ Superheavy Samurai

    @Test
    void blueBrawlerChangesPositionAndSurvivesBattle() {
        RealDuel d = start(3);
        CardInstance brawler = d.hand("Superheavy Samurai Blue Brawler", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        normal(d, 0, brawler);
        fire(d, brawler);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, brawler).position());
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        attack(d, dragon, brawler);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, brawler));
    }

    @Test
    void swordsmanZeroesTheOpposingMonsterAfterDamageCalculation() {
        RealDuel d = start(3);
        CardInstance sword = d.monster("Superheavy Samurai Swordsman", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance brawler = d.monster("Superheavy Samurai Blue Brawler", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        attack(d, brawler, dragon);
        d.settle();
        assertEquals(0, atk(d, dragon));
        assertEquals(0, def(d, dragon));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sword));
    }

    @Test
    void benkeiLetsSamuraiAttackInDefenseWithTheirDef() {
        RealDuel d = start(3);
        CardInstance benkei = d.monster("Superheavy Samurai Big Benkei", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance other = d.monster("Celtic Guardian", 0, BattlePosition.FACE_UP_DEFENSE);
        d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(other.uid, d.onField(1, "Blue-Eyes White Dragon").uid)).accepted());
        attack(d, benkei, d.onField(1, "Blue-Eyes White Dragon"));
        d.settle();
        assertEquals(8000 - (3500 - 3000), lp(d, 1));
        assertNull(d.onField(1, "Blue-Eyes White Dragon"));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, benkei).position());
    }

    @Test
    void soulfireEquipsFromHandAndFieldAndSetsLevelFive() {
        RealDuel d = start(3);
        CardInstance brawler = d.monster("Superheavy Samurai Blue Brawler", 0);
        CardInstance suit = d.hand("Superheavy Samurai Soulfire Suit", 0);
        d.activate(0, suit, brawler);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, suit));
        assertEquals(5, d.e.effectiveLevel(now(d, brawler)));
        CardInstance second = d.monster("Superheavy Samurai Soulfire Suit", 0);
        d.activate(0, second, brawler);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, second));
    }

    @Test
    void soulfireDiscardGuardsADefenseSamurai() {
        RealDuel d = start(4);
        CardInstance brawler = d.monster("Superheavy Samurai Swordsman", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance suit = d.hand("Superheavy Samurai Soulfire Suit", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(4);
        attack(d, dragon, brawler);
        d.untilOffered(0, suit);
        d.activate(0, suit, brawler);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, suit));
        assertEquals(1800 - 800, def(d, brawler));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, brawler));
        d.endTurn();
        assertEquals(1800, def(d, brawler));
    }

    // ------------------------------------------------------------------ Guerriers

    @Test
    void battleguardKingGainsOneAttackPerTributedWarrior() {
        RealDuel d = start(3);
        CardInstance king = d.monster("Battleguard King", 0);
        CardInstance a = d.monster("Celtic Guardian", 0), b = d.monster("Celtic Guardian", 0);
        d.activate(0, king);
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        d.toBattle(3);
        for (int i = 0; i < 3; i++) { attack(d, king, null); d.settle(); }
        assertEquals(8000 - 9000 < 0 ? 0 : 8000 - 9000, Math.max(0, lp(d, 1)));
    }

    @Test
    void battleguardRageBoostsReturnsVictimsAndDiesWithItsMonster() {
        RealDuel d = start(3);
        CardInstance warrior = d.monster("Celtic Guardian", 0);
        CardInstance rage = d.setCard("Battleguard Rage", 0);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        d.activate(0, rage, warrior);
        d.settle();
        assertEquals(2400, atk(d, warrior));
        d.toBattle(3);
        attack(d, warrior, foe);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, foe));
        CardInstance tornado = d.hand("Raigeki", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, tornado);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, rage));
    }

    @Test
    void battleguardHowlingBurnsAndBounces() {
        RealDuel d = start(4);
        CardInstance warrior = d.monster("Celtic Guardian", 0);
        CardInstance howl = d.setCard("Battleguard Howling", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(4);
        attack(d, dragon, warrior);
        d.untilOffered(0, howl);
        d.activate(0, howl, dragon);
        d.settle();
        assertEquals(8000 - 3000, lp(d, 1));
        assertEquals(ZoneType.HAND, zone(d, dragon));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, warrior));
    }

    // ------------------------------------------------------------------ Deskbot, Stegocyber

    @Test
    void deskbot001GrowsAndReturnsWhenTwoMachinesArrive() {
        RealDuel d = start(3);
        CardInstance bot = d.monster("Deskbot 001", 0);
        assertEquals(500 + 500, atk(d, bot));
        CardInstance dead = d.grave("Deskbot 001", 0), larva = d.monster("Cyber Larva", 0);
        d.deck("Cyber Larva", 0);
        d.deck("Cyber Larva", 0);
        CardInstance dup = d.hand("Machine Duplication", 0);
        d.activate(0, dup, larva);
        d.passAll();
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.SelectCards s; i++)
            d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.max())));
        fire(d, dead);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
    }

    @Test
    void deskbot002SearchesAndBoostsOtherMachines() {
        RealDuel d = start(3);
        CardInstance one = d.monster("Deskbot 001", 0);
        CardInstance two = d.grave("Deskbot 002", 0), wanted = d.deck("Deskbot 001", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, two);
        d.passAll();
        fire(d, two);
        pick(d, wanted);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, wanted));
        assertEquals(500 + 500 * 2 + 500, atk(d, one));
        assertEquals(500, atk(d, two));
    }

    @Test
    void stegocyberBlocksDamageAndIsBanishedWhenItLeaves() {
        RealDuel d = start(4);
        CardInstance stego = d.grave("Stegocyber", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(4);
        attack(d, dragon, null);
        d.untilOffered(0, stego);
        d.activate(0, stego);
        d.settle();
        assertEquals(7000, lp(d, 0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, stego));
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, d.hand("Raigeki", 0));
        d.settle();
        CardInstance second = d.hand("Raigeki", 1);
        d.advanceTo(6, Phase.MAIN1);
        d.activate(1, second);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, stego));
    }

    // ------------------------------------------------------------------ Magies et Pièges

    @Test
    void dracocensionSummonsAWyrmWhoseVictimsAreShuffled() {
        RealDuel d = start(3);
        CardInstance spell = d.hand("Dracocension", 0);
        CardInstance dragon = d.monster("Alexandrite Dragon", 0);
        CardInstance wyrm = d.deck("Suanni, Fire of the Yang Zing", 0);
        CardInstance foe = d.monster("Kuriboh", 1);
        d.activate(0, spell);
        d.settle();
        d.activate(0, spell);
        pick(d, dragon);
        pick(d, wyrm);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wyrm));
        assertFalse(d.canUse(0, spell), "une fois par tour");
        d.toBattle(3);
        attack(d, wyrm, foe);
        d.settle();
        assertEquals(1, d.e.state().player(1).deck().stream().filter(c -> c.data.name().equals("Kuriboh")).count());
    }

    @Test
    void spyRevealsOneExtraDeckCard() {
        RealDuel d = start(3);
        extra(d, "Elemental HERO Great Tornado", 1);
        CardInstance spy = d.hand("Spy-C-Spy", 0);
        normal(d, 0, spy);
        d.settle();
        assertEquals(2200, atk(d, spy));

        RealDuel e = start(3);
        extra(e, "Barox", 1);
        CardInstance other = e.hand("Spy-C-Spy", 0);
        normal(e, 0, other);
        e.settle();
        assertEquals(8000 + 1380, lp(e, 0));
        assertEquals(1200, atk(e, other));
    }

    @Test
    void chaosSeedNeedsBothAttributes() {
        RealDuel d = start(3);
        CardInstance seed = d.hand("Chaos Seed", 0), lost = d.banished("Dark Blade", 0);
        d.monster("Moon Envoy", 0);
        assertFalse(d.canUse(0, seed));
        d.monster("Kuriboh", 0);
        d.activate(0, seed, lost);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, lost));
        d.banished("Dark Blade", 0);
        assertFalse(d.canUse(0, d.hand("Chaos Seed", 0)));
    }

    @Test
    void faceOffNegatesDuringTheDamageStep() {
        RealDuel d = start(4);
        CardInstance attacker = d.monster("Moon Envoy", 1);
        CardInstance kuriboh = d.hand("Kuriboh", 0);
        CardInstance off = d.setCard("Face-Off", 1);
        d.toBattle(4);
        attack(d, attacker, null);
        d.untilOffered(0, kuriboh);
        d.activate(0, kuriboh);
        d.untilOffered(1, off);
        d.activate(1, off);
        d.settle();
        assertEquals(8000 - 1100, lp(d, 0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, kuriboh));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void goldenDragonMayTributeItself() {
        RealDuel d = start(3);
        CardInstance golden = d.monster("Golden Dragon Summoner", 0), foe = d.monster("Celtic Guardian", 1);
        d.activate(0, golden);
        pick(d, golden);
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards; i++) pick(d, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, golden));
        assertEquals(ZoneType.HAND, zone(d, foe));
    }

    @Test
    void blueDragonDoesNothingWhenDiscarded() {
        RealDuel d = start(3);
        d.deck("Celtic Guardian", 0);
        CardInstance blue = d.hand("Blue Dragon Summoner", 0);
        d.e.state().moveCard(blue, ZoneType.GRAVEYARD, 0, -1);
        d.settle();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void dracocensionNeedsAWyrmOfTheSameLevel() {
        RealDuel d = start(3);
        CardInstance spell = field(d, "Dracocension", 0);
        d.monster("Alexandrite Dragon", 0);
        d.deck("Bi'an, Earth of the Yang Zing", 0);
        assertFalse(d.canUse(0, spell));
    }

    @Test
    void howlingAnswersAnOpposingMonsterEffect() {
        RealDuel d = start(4);
        CardInstance warrior = d.monster("Celtic Guardian", 0);
        CardInstance howl = d.setCard("Battleguard Howling", 0);
        CardInstance golden = d.monster("Golden Dragon Summoner", 1), dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(1, golden);
        pick(d, golden);
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.SelectCards; i++) pick(d, warrior);
        d.untilOffered(0, howl);
        d.activate(0, howl, dragon);
        d.settle();
        assertEquals(8000 - 3000, lp(d, 1));
        assertEquals(ZoneType.HAND, zone(d, dragon));
    }

    @Test
    void benkeiNegatedNoDefenseAttack() {
        RealDuel d = start(3);
        CardInstance benkei = d.monster("Superheavy Samurai Big Benkei", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        field(d, "Skill Drain", 1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(benkei.uid, foe.uid)).accepted());
    }

    @Test
    void soulfireGuardOnlyProtectsDefensePosition() {
        RealDuel d = start(3);
        CardInstance brawler = d.monster("Superheavy Samurai Blue Brawler", 0);
        CardInstance suit = d.hand("Superheavy Samurai Soulfire Suit", 0);
        assertFalse(d.offer(0, suit, "samurai_guard").isPresent());
        assertTrue(d.offer(0, suit, "equip_hand").isPresent());
    }

    @Test
    void equippedSoulfireGoesToTheGraveyardWithItsSamurai() {
        RealDuel d = start(3);
        CardInstance brawler = d.monster("Superheavy Samurai Blue Brawler", 0);
        CardInstance suit = d.hand("Superheavy Samurai Soulfire Suit", 0);
        d.activate(0, suit, brawler);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, suit));
    }

    @Test
    void deskbot001NeedsTwoMachinesAtOnce() {
        RealDuel d = start(3);
        CardInstance dead = d.grave("Deskbot 001", 0), reborn = d.hand("Monster Reborn", 0), larva = d.grave("Cyber Larva", 0);
        d.activate(0, reborn, larva);
        d.settle();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead));
    }

    @Test
    void stegocyberNotOfferedOnOwnAttack() {
        RealDuel d = start(3);
        CardInstance stego = d.grave("Stegocyber", 0);
        CardInstance mine = d.monster("Celtic Guardian", 0);
        d.toBattle(3);
        attack(d, mine, null);
        for (int i = 0; i < 6; i++) {
            assertFalse(d.canUse(0, stego));
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass()); else break;
        }
    }

    @Test
    void faceOffNotOfferedOutsideTheDamageStep() {
        RealDuel d = start(3);
        CardInstance off = d.setCard("Face-Off", 1);
        d.monster("Celtic Guardian", 1);
        d.activate(0, d.hand("Raigeki", 0));
        assertFalse(d.canUse(1, off));
    }

    @Test
    void spyWithAnEmptyExtraDeckDoesNothing() {
        RealDuel d = start(3);
        CardInstance spy = d.hand("Spy-C-Spy", 0);
        normal(d, 0, spy);
        d.settle();
        assertEquals(1200, atk(d, spy));
        assertEquals(8000, lp(d, 0));
    }

    @Test
    void deskbot001IgnoresTwoSeparateChainLinks() {
        RealDuel d = start(3);
        CardInstance dead = d.grave("Deskbot 001", 0), a = d.grave("Cyber Larva", 0), b = d.grave("Cyber Larva", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0), call = d.setCard("Call of the Haunted", 0);
        d.activate(0, reborn, a);
        d.untilOffered(0, call);
        d.activate(0, call, b);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger p && p.trigger().uid() == dead.uid, "pas en même temps");
    }
}
