package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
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

/** REDU lot C : Madolche, Geargia, et cartes diverses. */
class ReduCTest {

    private static boolean inDeck(RealDuel d, int p, String name) {
        return d.e.state().player(p).deck().stream().anyMatch(c -> c.data.name().equals(name));
    }

    private static boolean inHand(RealDuel d, int p, String name) {
        return d.e.state().player(p).hand().stream().anyMatch(c -> c.data.name().equals(name));
    }

    private static boolean inGrave(RealDuel d, int p, String name) {
        return d.e.state().player(p).graveyard().stream().anyMatch(c -> c.data.name().equals(name));
    }

    /** L'adversaire (tour 2) joue Dark Hole ; tout est réglé. */
    private static void darkHole(RealDuel d) {
        d.activate(1, d.hand("Dark Hole", 1));
    }

    private static void settleAll(RealDuel d) { d.settle(); }

    // ---- Madolche : retour au Deck ----

    @Test
    void everyMadolcheMonsterGoesBackToTheDeckWhenTheOpponentDestroysIt() {
        for (String name : List.of("Madolche Mewfeuille", "Madolche Baaple", "Madolche Chouxvalier", "Madolche Magileine",
                "Madolche Butlerusk", "Madolche Puddingcess")) {
            RealDuel d = turn(2);
            d.monster(name, 0);
            darkHole(d);
            settleAll(d);
            assertTrue(inDeck(d, 0, name), name + " dans le Deck");
            assertFalse(inGrave(d, 0, name), name);
        }
    }

    @Test
    void madolcheDestroyedByItsOwnOwnerStaysInTheGraveyard() {
        RealDuel d = turn(1);
        d.monster("Madolche Mewfeuille", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertTrue(inGrave(d, 0, "Madolche Mewfeuille"));
    }

    @Test
    void madolcheDestroyedInBattleByTheOpponentGoesBack() {
        RealDuel d = turn(3);
        CardInstance m = d.monster("Madolche Mewfeuille", 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, m, big);
        d.settle();
        assertTrue(inDeck(d, 0, "Madolche Mewfeuille"));
    }

    @Test
    void chateauLetsTheOwnerTakeItToTheHandInstead() {
        RealDuel d = turn(2);
        field(d, "Madolche Chateau", 0);
        d.monster("Madolche Magileine", 0);
        darkHole(d);
        d.passAll();
        var q = untilQuestion(d);
        assertEquals(List.of("ygocraft.option.to_deck", "ygocraft.option.to_hand"), q.optionKeys());
        d.ok(q.player(), new Action.Select(List.of(1)));
        d.settle();
        assertTrue(inHand(d, 0, "Madolche Magileine"));
    }

    @Test
    void chateauShufflesGraveyardMadolcheAndBoostsThoseOnTheField() {
        RealDuel d = turn(1);
        d.grave("Madolche Baaple", 0);
        d.grave("Geargiarsenal", 0);
        CardInstance mine = d.monster("Madolche Mewfeuille", 0);
        CardInstance other = d.monster("Beaver Warrior", 0);
        CardInstance theirs = d.monster("Madolche Butlerusk", 1);
        d.activate(0, d.hand("Madolche Chateau", 0));
        d.settle();
        assertTrue(inDeck(d, 0, "Madolche Baaple"));
        assertTrue(inGrave(d, 0, "Geargiarsenal"));
        assertEquals(1000, d.atk(mine));
        assertEquals(800, d.e.effectiveDef(mine));
        assertEquals(1200, d.atk(other));
        assertEquals(2000, d.atk(theirs), "tous les Madolche du Terrain");
    }

    // ---- Madolche : effets ----

    @Test
    void mewfeuilleSummonsAMadolcheFromTheHand() {
        RealDuel d = turn(1);
        CardInstance m = d.hand("Madolche Mewfeuille", 0);
        CardInstance baaple = d.hand("Madolche Baaple", 0);
        normal(d, 0, m);
        fire(d, m);
        d.passAll();
        pick(d, baaple);
        option(d, 0);
        assertNotNull(d.onField(0, "Madolche Baaple"));
    }

    @Test
    void magileineSearchesOnNormalSummonAndOnFlipSummon() {
        for (boolean flip : new boolean[]{false, true}) {
            RealDuel d = turn(1);
            CardInstance want = d.deck("Madolche Puddingcess", 0);
            CardInstance m = flip ? d.monster("Madolche Magileine", 0, DOWN) : d.hand("Madolche Magileine", 0);
            if (flip) d.ok(0, new Action.FlipSummon(m.uid)); else normal(d, 0, m);
            fire(d, m);
            d.passThenPick(want);
            assertTrue(inHand(d, 0, "Madolche Puddingcess"));
        }
    }

    @Test
    void butleruskNeedsAnotherMadolcheToAddAFieldSpell() {
        RealDuel d = turn(1);
        CardInstance chateau = d.deck("Madolche Chateau", 0);
        CardInstance alone = d.hand("Madolche Butlerusk", 0);
        normal(d, 0, alone);
        d.settle();
        assertFalse(inHand(d, 0, "Madolche Chateau"), "seul : pas d'effet");

        d = turn(1);
        chateau = d.deck("Madolche Chateau", 0);
        d.monster("Madolche Mewfeuille", 0);
        CardInstance b = d.hand("Madolche Butlerusk", 0);
        normal(d, 0, b);
        fire(d, b);
        d.passThenPick(chateau);
        assertTrue(inHand(d, 0, "Madolche Chateau"));
    }

    @Test
    void baapleTurnsBothMonstersToDefenseAndLocksThem() {
        RealDuel d = turn(1);
        CardInstance baaple = d.monster("Madolche Baaple", 0);
        CardInstance mew = d.monster("Madolche Mewfeuille", 0);
        CardInstance theirs = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, baaple, mew, theirs);
        d.settle();
        assertEquals(DEF, now(d, mew).position());
        assertEquals(DEF, now(d, theirs).position());
        assertFalse(d.canUse(0, baaple), "une fois par tour");
        d.endTurn();
        assertFalse(d.submit(1, new Action.ChangePosition(theirs.uid)).accepted(), "verrouillé au tour adverse");
        d.advanceTo(4, Phase.MAIN1);
        d.ok(1, new Action.ChangePosition(theirs.uid));
    }

    @Test
    void chouxvalierProtectsOtherMadolcheFromAttacks() {
        RealDuel d = turn(3);
        CardInstance choux = d.monster("Madolche Chouxvalier", 1);
        CardInstance mew = d.monster("Madolche Mewfeuille", 1);
        CardInstance mine = d.monster("Blue-Eyes White Dragon", 0);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(mine.uid, mew.uid)).accepted());
        assertFalse(d.submit(0, new Action.DeclareAttack(mine.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.ok(0, new Action.DeclareAttack(mine.uid, choux.uid));
    }

    @Test
    void puddingcessGainsStatsWithoutGraveyardMonstersAndDestroysAfterBattle() {
        RealDuel d = turn(3);
        CardInstance p = d.monster("Madolche Puddingcess", 0);
        assertEquals(1800, d.atk(p));
        CardInstance g = d.grave("Beaver Warrior", 0);
        assertEquals(1000, d.atk(p));
        d.e.state().moveCard(g, ZoneType.DECK, 0, -1);
        CardInstance wall = d.monster("Beaver Warrior", 1, DEF);
        CardInstance back = d.setCard("Mirror Force", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(p.uid, wall.uid));
        // Mirror Force n'est pas activée : on passe
        for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == p.uid); i++) d.settleOneForTest();
        fire(d, p, back);
        d.settle();
        assertFalse(back.zone() == ZoneType.SPELL_TRAP_ZONE);
    }

    @Test
    void puddingcessUnderSkillDrainStaysNegatedAfterDyingInBattle() {
        RealDuel d = turn(3);
        CardInstance drain = d.setCard("Skill Drain", 1), p = d.monster("Madolche Puddingcess", 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1), back = d.setCard("Mirror Force", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, drain);
        d.settle();
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(big.uid, p.uid));
        for (int i = 0; i < 60 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == p.uid && t.trigger().effectKey().equals("flambe"))
                fire(d, p, big);
            else d.settleOneForTest();
        }
        assertEquals(ZoneType.MONSTER_ZONE, big.zone(), "annulée : rien n'est détruit");
    }

    @Test
    void puddingcessDoesNothingOnADirectAttack() {
        RealDuel d = turn(3);
        CardInstance p = d.monster("Madolche Puddingcess", 0);
        d.setCard("Mirror Force", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(p.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 1800, d.lp(1));
    }

    @Test
    void lessonShufflesBoostsAndShufflesAnother() {
        RealDuel d = turn(1);
        CardInstance t = d.grave("Madolche Baaple", 0);
        CardInstance other = d.grave("Beaver Warrior", 0);
        CardInstance m = d.monster("Madolche Mewfeuille", 0);
        CardInstance trap = d.setCard("Madolche Lesson", 0);
        d.activate(0, trap, t);
        d.passThenPick(other);
        d.settle();
        assertTrue(inDeck(d, 0, "Madolche Baaple"));
        assertFalse(inGrave(d, 0, "Beaver Warrior"));
        assertEquals(1300, d.atk(m));
        assertEquals(1100, d.e.effectiveDef(m));
    }

    @Test
    void waltzBurnsAfterEachBattleOfAMadolche() {
        RealDuel d = turn(3);
        CardInstance waltz = field(d, "Madolche Waltz", 0);
        CardInstance m = d.monster("Madolche Butlerusk", 0);
        attack(d, m, null);
        d.settle();
        assertEquals(8000 - 1500 - 300, d.lp(1));
        d = turn(3);
        field(d, "Madolche Waltz", 1);
        CardInstance wall = d.monster("Madolche Mewfeuille", 1, DEF);
        attack(d, d.monster("Blue-Eyes White Dragon", 0), wall);
        d.settle();
        assertEquals(8000 - 300, d.lp(0), "attaqué (et détruit) : compte aussi");
    }

    @Test
    void waltzIgnoresOtherMonsters() {
        RealDuel d = turn(3);
        field(d, "Madolche Waltz", 0);
        attack(d, d.monster("Beaver Warrior", 0), null);
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));
    }

    @Test
    void teaBreakNegatesAndReturnsToHandThenDestroysWithPuddingcess() {
        RealDuel d = turn(2);
        d.monster("Madolche Puddingcess", 0);
        CardInstance tea = d.setCard("Madolche Tea Break", 0);
        CardInstance victim = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.windowFor(0);
        d.activate(0, tea);
        d.passThenPick(victim);
        d.settle();
        assertTrue(inHand(d, 1, "Dark Hole"));
        assertNotNull(d.onField(0, "Madolche Puddingcess"));
        assertTrue(inGrave(d, 1, "Blue-Eyes White Dragon"));
    }

    @Test
    void teaBreakNeedsAGraveyardWithoutMonsters() {
        RealDuel d = turn(2);
        d.grave("Beaver Warrior", 0);
        d.monster("Beaver Warrior", 0);
        CardInstance tea = d.setCard("Madolche Tea Break", 0);
        d.activate(1, d.hand("Dark Hole", 1));
        d.windowFor(0);
        assertFalse(d.canUse(0, tea));
    }

    // ---- Geargia ----

    @Test
    void geargianoSummonsFromHandOrGraveyardInDefense() {
        for (boolean grave : new boolean[]{false, true}) {
            RealDuel d = turn(1);
            CardInstance want = grave ? d.grave("Geargiarmor", 0) : d.hand("Geargiarmor", 0);
            CardInstance g = d.hand("Geargiano Mk-II", 0);
            normal(d, 0, g);
            fire(d, g);
            d.passThenPick(want);
            assertNotNull(d.onField(0, "Geargiarmor"));
            assertEquals(DEF, d.onField(0, "Geargiarmor").position());
        }
    }

    @Test
    void geargiacceleratorProcedureInDefenseAndSalvage() {
        RealDuel d = turn(1);
        CardInstance acc = d.hand("Geargiaccelerator", 0);
        assertFalse(tryProcedure(d, 0, acc), "sans Geargia");
        d.monster("Geargiarsenal", 0);
        procedure(d, 0, acc);
        d.settle();
        assertEquals(DEF, now(d, acc).position());
        CardInstance back = d.grave("Geargiarmor", 0);
        d.grave("Geargiaccelerator", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, acc, back);
        d.settle();
        assertTrue(inHand(d, 0, "Geargiarmor"));
    }

    @Test
    void arsenalGainsPerGeargiaAndTributesItselfToRecruit() {
        RealDuel d = turn(1);
        CardInstance a = d.monster("Geargiarsenal", 0);
        assertEquals(1700, d.atk(a));
        d.monster("Geargiarmor", 0);
        assertEquals(1900, d.atk(a));
        d.deck("Geargiarsenal", 0);
        assertFalse(d.canUse(0, a), "pas un autre Arsenal");
        CardInstance mk = d.deck("Geargiano Mk-II", 0);
        d.activate(0, a);
        d.passThenPick(mk);
        d.settle();
        assertTrue(inGrave(d, 0, "Geargiarsenal"));
        assertEquals(DEF, d.onField(0, "Geargiano Mk-II").position());
    }

    @Test
    void geargiarmorFoldsAndSearchesWhenFlipped() {
        RealDuel d = turn(1);
        CardInstance armor = d.monster("Geargiarmor", 0);
        CardInstance want = d.deck("Geargiano Mk-II", 0);
        d.activate(0, armor);
        d.settle();
        assertFalse(now(d, armor).isFaceUp());
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(armor.uid));
        fire(d, armor);
        d.passThenPick(want);
        assertTrue(inHand(d, 0, "Geargiano Mk-II"));
    }

    @Test
    void gearGigantXIsXyzSummonedSearchesAndReanimates() {
        RealDuel d = turn(1);
        CardInstance a = d.monster("Geargiaccelerator", 0);
        CardInstance b = d.monster("Geargiarsenal", 0);
        CardInstance x = extra(d, "Gear Gigant X", 0);
        CardInstance small = d.grave("Geargiano Mk-II", 0);
        d.ok(0, new Action.ProcedureSummon(x.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        CardInstance gigant = d.onField(0, "Gear Gigant X");
        assertNotNull(gigant);
        d.activate(0, gigant);
        d.passThenPick(a, small);
        d.settle();
        assertTrue(inHand(d, 0, "Geargiano Mk-II"));
        CardInstance again = d.grave("Geargiano Mk-II", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        fire(d, gigant, again);
        d.settle();
        assertNotNull(d.onField(0, "Geargiano Mk-II"));
    }

    // ---- divers ----

    @Test
    void revivalGolemMilledOffersSummonOrHand() {
        for (int option : new int[]{0, 1}) {
            RealDuel d = turn(1);
            d.e.state().moveCard(d.deck("Revival Golem", 0), ZoneType.DECK, 0, 0);
            CardInstance golem = d.e.state().player(0).deck().getFirst();
            assertEquals("Revival Golem", golem.data.name());
            CardInstance feed = d.setCard("Needlebug Nest", 0);
            d.activate(0, feed);
            d.passAll();
            assertTrue(inGrave(d, 0, "Revival Golem"), "envoyée : " + d.e.state().card(golem.uid).zone() + " " + d.decision());
            d.toTrigger(golem);
            var t = (PendingDecision.PlaceTrigger) d.decision();
            d.ok(0, new Action.Activate(golem.uid, t.trigger().effectKey(), List.of()));
            var q = untilQuestion(d);
            assertEquals(List.of("ygocraft.option.to_hand", "ygocraft.option.summon"), q.optionKeys());
            d.ok(0, new Action.Select(List.of(option)));
            d.settle();
            if (option == 0) assertTrue(inHand(d, 0, "Revival Golem"));
            else assertNotNull(d.onField(0, "Revival Golem"));
        }
    }

    @Test
    void backupWarriorOnlyFromHandWithTwoDefenseMonsters() {
        RealDuel d = turn(1);
        CardInstance w = d.hand("Backup Warrior", 0);
        assertFalse(tryNormal(d, 0, w));
        d.monster("Beaver Warrior", 0, DEF);
        assertFalse(tryProcedure(d, 0, w), "un seul");
        d.monster("Beaver Warrior", 0, DOWN);
        procedure(d, 0, w);
        d.settle();
        assertNotNull(d.onField(0, "Backup Warrior"));
        CardInstance tuner = d.monster("Junk Synchron", 0);
        CardInstance synchro = extra(d, "Junk Warrior", 0);
        assertTrue(d.e.synchroOptions(0).isEmpty(), "pas de Synchro ce tour : " + tuner + synchro);
    }

    @Test
    void backupWarriorRefusesAttackPositionAndAfterSynchro() {
        RealDuel d = turn(1);
        CardInstance w = d.hand("Backup Warrior", 0);
        d.monster("Beaver Warrior", 0, DEF);
        d.monster("Beaver Warrior", 0);
        assertFalse(tryProcedure(d, 0, w));
    }

    @Test
    void needlesDestroysAWeakerAttackerOnlyInDefense() {
        RealDuel d = turn(3);
        CardInstance n = d.monster("Three Thousand Needles", 1, DOWN);
        CardInstance weak = d.monster("Beaver Warrior", 0);
        attack(d, weak, n);
        d.settle();
        assertTrue(inGrave(d, 0, "Beaver Warrior"));

        d = turn(3);
        n = d.monster("Three Thousand Needles", 1);
        CardInstance strong = d.monster("Blue-Eyes Ultimate Dragon", 0);
        attack(d, strong, n);
        d.settle();
        assertTrue(inGrave(d, 1, "Three Thousand Needles"), "en Attaque : aucun effet");
        assertNotNull(d.onField(0, "Blue-Eyes Ultimate Dragon"));
    }

    @Test
    void voidTrapHoleDestroysASpecialSummonedBigMonster() {
        RealDuel d = turn(2);
        CardInstance hole = d.setCard("Void Trap Hole", 0);
        CardInstance big = d.grave("Blue-Eyes White Dragon", 1);
        d.activate(1, d.hand("Monster Reborn", 1), big);
        d.untilOffered(0, hole);
        d.activate(0, hole);
        d.settle();
        assertTrue(inGrave(d, 1, "Blue-Eyes White Dragon"));
        assertTrue(inGrave(d, 0, "Void Trap Hole"));
    }

    @Test
    void voidTrapHoleIgnoresSmallMonsters() {
        RealDuel d = turn(2);
        CardInstance hole = d.setCard("Void Trap Hole", 0);
        CardInstance small = d.grave("Beaver Warrior", 1);
        d.activate(1, d.hand("Monster Reborn", 1), small);
        d.assertNeverOffered(0, hole);
    }

    @Test
    void escapeDeviceMakesEachPlayerShuffleOneMonster() {
        RealDuel d = turn(1);
        CardInstance dev = d.setCard("Compulsory Escape Device", 0);
        CardInstance mine = d.monster("Madolche Mewfeuille", 0);
        assertFalse(d.canUse(0, dev), "l'adversaire n'a pas de monstre");
        CardInstance theirs = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, dev);
        d.passThenPick(mine, theirs);
        d.settle();
        assertTrue(inDeck(d, 0, "Madolche Mewfeuille"));
        assertTrue(inDeck(d, 1, "Blue-Eyes White Dragon"));
    }

    @Test
    void puddingcessDestroyedInThatBattleStillUsesItsEffect() {
        RealDuel d = turn(3);
        CardInstance p = d.monster("Madolche Puddingcess", 0);
        CardInstance big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, p, big);
        PgdBatchDTest.fire(d, p, "flambe", big);
        d.settle();
        assertTrue(inGrave(d, 1, "Blue-Eyes White Dragon"));
        assertTrue(inDeck(d, 0, "Madolche Puddingcess"));
    }

    @Test
    void revivalGolemOnlyOncePerTurn() {
        RealDuel d = turn(1);
        for (int i = 0; i < 2; i++) d.e.state().moveCard(d.deck("Revival Golem", 0), ZoneType.DECK, 0, 0);
        d.activate(0, d.setCard("Needlebug Nest", 0));
        int offers = 0;
        for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t) {
                offers++;
                d.ok(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
            } else d.settleOneForTest();
        }
        assertEquals(1, offers);
    }

    @Test
    void backupWarriorCanBeRevivedAfterAProperSummon() {
        RealDuel d = turn(1);
        CardInstance fresh = d.grave("Backup Warrior", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.monster("Beaver Warrior", 0, DEF);
        d.monster("Beaver Warrior", 0, DEF);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(fresh.uid)).orElse(false), "jamais Invoqué");
        CardInstance w = d.hand("Backup Warrior", 0);
        procedure(d, 0, w);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        d.activate(0, reborn, now(d, w));
        d.settle();
        assertNotNull(d.onField(0, "Backup Warrior"));
    }

    @Test
    void fuzz() {
        FocusFuzzTest.run(400, 88_000, rng -> {
            var names = new java.util.ArrayList<>(List.of("Madolche Mewfeuille", "Madolche Baaple", "Madolche Chouxvalier",
                    "Madolche Magileine", "Madolche Butlerusk", "Madolche Puddingcess", "Geargiano Mk-II", "Geargiaccelerator",
                    "Geargiarsenal", "Geargiarmor", "Madolche Chateau", "Madolche Lesson", "Madolche Waltz", "Madolche Tea Break",
                    "Revival Golem", "Backup Warrior", "Three Thousand Needles", "Void Trap Hole", "Compulsory Escape Device",
                    "Dark Hole", "Monster Reborn", "Needlebug Nest"));
            var deck = new java.util.ArrayList<Long>();
            for (int i = 0; i < 40; i++) deck.add(RealDuel.card(names.get(rng.nextInt(names.size()))).id());
            return new DuelDeck(deck, java.util.Collections.nCopies(3, RealDuel.card("Gear Gigant X").id()));
        });
    }

    @Test
    void aStolenPuddingcessDestroyedUnderTheOpponentStaysInTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance p = d.monster("Madolche Puddingcess", 0);
        d.e.state().moveCard(p, ZoneType.MONSTER_ZONE, 1, d.e.state().player(1).freeMonsterZone());
        d.activate(0, d.hand("Smashing Ground", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, p.zone(), "elle n'était pas en votre possession");
    }

}
