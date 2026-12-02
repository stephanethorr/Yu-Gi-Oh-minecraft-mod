package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchATest.hand;
import static com.ygocraft.core.PgdBatchATest.option;
import static com.ygocraft.core.PgdBatchBTest.until;
import static org.junit.jupiter.api.Assertions.*;

/** PGD, lot C (24e-4) — 8 monstres FLIP et 17 monstres à effet, avec les vraies données ({@link RealDuel}). */
class PgdBatchCTest {

    /** Monstre Posé face verso un tour précédent : P{@code p} l'Invoque par Flip (Main Phase en cours). */
    static CardInstance flipSummon(RealDuel d, int p, String name) {
        CardInstance m = d.monster(name, p, BattlePosition.FACE_DOWN_DEFENSE);
        d.ok(p, new Action.FlipSummon(m.uid));
        return m;
    }

    /** P{@code p} attaque {@code target} (ou directement) avec {@code attacker}, puis tout est réglé. */
    static void attack(RealDuel d, int p, CardInstance attacker, CardInstance target) {
        d.ok(p, new Action.DeclareAttack(attacker.uid, target == null ? Action.DeclareAttack.DIRECT : target.uid));
        d.settle();
    }

    // ================================================================== FLIP

    @Test
    void jowlsTakesAMonsterUntilTheEndOfTurnAndLetsItAttackDirectly() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance foe = d.monster("Gemini Elf", 1);
        d.monster("Celtic Guardian", 1);
        CardInstance jowls = flipSummon(d, 0, "Jowls of Dark Demise");
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, d.decision());
        d.ok(0, new Action.Activate(jowls.uid, "flip", List.of(foe.uid)));
        d.settle();
        assertEquals(0, foe.controller());
        d.toBattle(3);
        attack(d, 0, foe, null);
        assertEquals(8000 - 1900, d.lp(1), "attaque directe malgré le monstre adverse");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, foe.controller(), "rendu à la fin du tour");
        assertNotNull(t);
    }

    @Test
    void poisonMummyBurnsOnFlip() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        flipSummon(d, 0, "Poison Mummy");
        d.settle();
        assertEquals(8000 - 500, d.lp(1));
    }

    @Test
    void diceJarHurtsTheLowerRollAndRerollsTies() {
        for (long seed = 1; seed <= 15; seed++) {
            RealDuel d = new RealDuel(seed);
            d.advanceTo(3, Phase.MAIN1);
            flipSummon(d, 0, "Dice Jar");
            d.settle();
            List<DuelEvent.DiceRolled> rolls = d.events(DuelEvent.DiceRolled.class);
            assertEquals(0, rolls.size() % 2);
            for (int i = 0; i < rolls.size() - 2; i += 2) assertEquals(rolls.get(i).value(), rolls.get(i + 1).value(), "égalité relancée");
            DuelEvent.DiceRolled mine = rolls.get(rolls.size() - 2), theirs = rolls.getLast();
            assertEquals(0, mine.player());
            assertEquals(1, theirs.player(), "chaque joueur lance son dé");
            int win = Math.max(mine.value(), theirs.value());
            int damage = win == 6 ? 6000 : win * 500;
            if (mine.value() < theirs.value()) assertEquals(8000 - damage, d.lp(0));
            else assertEquals(8000 - damage, d.lp(1));
        }
    }

    @Test
    void gravekeepersSpySummonsAGravekeeperWith1500OrLessAtk() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance chief = d.deck("Gravekeeper's Chief", 0);           // 1900 ATK : non
        CardInstance guard = d.deck("Gravekeeper's Guard", 0);           // 1000 ATK : oui
        flipSummon(d, 0, "Gravekeeper's Spy");
        PendingDecision.SelectCards pick = until(d, "ygocraft.select.special_summon");
        assertEquals(1, pick.candidates().size(), "seulement Gravekeeper's Guard");
        d.settle();
        assertTrue(d.e.state().player(0).monsters().stream().anyMatch(m -> m.data.id() == guard.data.id()));
        assertTrue(d.e.state().player(0).monsters().stream().noneMatch(m -> m.data.id() == chief.data.id()));
    }

    @Test
    void gravekeepersGuardBouncesATarget() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance guard = flipSummon(d, 0, "Gravekeeper's Guard");
        d.ok(0, new Action.Activate(guard.uid, "flip", List.of(foe.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, foe.zone());
    }

    @Test
    void catOfIllOmenPutsATrapOnTopOrInHandUnderNecrovalley() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        d.deck("Trap Hole", 0);
        flipSummon(d, 0, "A Cat of Ill Omen");
        d.settle();
        assertEquals("Trap Hole", d.e.state().player(0).deck().getFirst().data.name(), "sur le dessus du Deck");

        RealDuel v = new RealDuel();
        v.activate(0, v.hand("Necrovalley", 0));
        v.settle();
        v.advanceTo(3, Phase.MAIN1);
        v.deck("Trap Hole", 0);
        int before = hand(v, 0);
        flipSummon(v, 0, "A Cat of Ill Omen");
        until(v, "ygocraft.select.top_or_hand");
        option(v, "ygocraft.option.to_hand");
        v.settle();
        assertEquals(before + 1, hand(v, 0));
        assertTrue(v.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().equals("Trap Hole")));
    }

    @Test
    void owlOfLuckPutsAFieldSpellOnTop() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        d.deck("Umi", 0);
        flipSummon(d, 0, "An Owl of Luck");
        d.settle();
        assertEquals("Umi", d.e.state().player(0).deck().getFirst().data.name());
    }

    @Test
    void cobraJarTokenBurnsWhenDestroyedByBattle() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        flipSummon(d, 0, "Cobra Jar");
        d.settle();
        CardInstance token = d.e.state().player(0).monsters().stream().filter(CardInstance::isToken).findFirst().orElseThrow();
        assertEquals("Poisonous Snake Token", token.data.name());
        assertEquals(1200, d.e.effectiveAtk(token));
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(4);
        attack(d, 1, skull, token);
        assertEquals(8000 - 500, d.lp(1), "500 à l'adversaire quand le Jeton est détruit au combat");
    }

    // ================================================================== monstres à effet

    @Test
    void kingTigerWanghuDestroysWeakSummons() {
        RealDuel d = new RealDuel();
        d.monster("King Tiger Wanghu", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance small = d.hand("Celtic Guardian", 1);              // 1400
        d.ok(1, new Action.NormalSummon(small.uid, List.of()));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, small.zone());
        d.advanceTo(4, Phase.MAIN1);
        CardInstance big = d.hand("Gemini Elf", 1);                     // 1900
        d.ok(1, new Action.NormalSummon(big.uid, List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, big.zone());
        CardInstance set = d.hand("Beaver Warrior", 1);
        d.advanceTo(6, Phase.MAIN1);
        d.ok(1, new Action.SetMonster(set.uid, List.of(), -1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, set.zone(), "une Pose n'est pas une Invocation");
    }

    @Test
    void birdfaceSearchesAHarpieLadyWhenDestroyedByBattle() {
        RealDuel d = new RealDuel();
        CardInstance bird = d.monster("Birdface", 0);
        d.deck("Harpie Lady", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, bird.uid));
        for (int i = 0; i < 40; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == bird.uid) {
                d.ok(0, new Action.Activate(bird.uid, "search", List.of()));
                break;
            }
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else fail("déclencheur attendu : " + d.decision());
        }
        d.settle();
        assertTrue(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().equals("Harpie Lady")));
    }

    @Test
    void kryuelDestroysTheChosenMonsterOnARightCall() {
        int destroyedAtLeastOnce = 0, sparedAtLeastOnce = 0;
        for (long seed = 1; seed <= 12; seed++) {
            RealDuel d = new RealDuel(seed);
            CardInstance kryuel = d.monster("Kryuel", 0);
            CardInstance skull = d.monster("Summoned Skull", 1);
            CardInstance other = d.monster("Gemini Elf", 1);
            d.toBattle(2);
            attack(d, 1, skull, kryuel);
            assertEquals(ZoneType.GRAVEYARD, kryuel.zone());
            if (skull.zone() == ZoneType.GRAVEYARD || other.zone() == ZoneType.GRAVEYARD) destroyedAtLeastOnce++;
            else sparedAtLeastOnce++;
            assertFalse(skull.zone() == ZoneType.GRAVEYARD && other.zone() == ZoneType.GRAVEYARD, "1 seul monstre");
        }
        assertTrue(destroyedAtLeastOnce > 0 && sparedAtLeastOnce > 0, "pile ou face");
    }

    @Test
    void arsenalBugIsWeakAloneAndStrongWithAnotherInsect() {
        RealDuel d = new RealDuel();
        CardInstance bug = d.monster("Arsenal Bug", 0);
        assertEquals(1000, d.e.effectiveAtk(bug));
        assertEquals(1000, d.e.effectiveDef(bug));
        d.monster("Basic Insect", 0);
        assertEquals(2000, d.e.effectiveAtk(bug));
        assertEquals(2000, d.e.effectiveDef(bug));
    }

    @Test
    void timeaterMakesTheOpponentSkipMainPhase1() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance timeater = d.monster("Timeater", 0);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        d.toBattle(3);
        attack(d, 0, timeater, foe);
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        d.advanceTo(3, Phase.MAIN2);
        d.ok(0, new Action.NextPhase());
        for (int i = 0; i < 40 && d.e.state().turnNumber() == 3; i++) d.settle();
        for (int i = 0; i < 40 && !(d.e.state().phase() == Phase.BATTLE || d.e.state().phase() == Phase.MAIN1); i++) {
            PendingDecision x = d.decision();
            if (x instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else if (x instanceof PendingDecision.OpenGameState) break;
            else d.settle();
        }
        assertEquals(4, d.e.state().turnNumber());
        assertEquals(Phase.BATTLE, d.e.state().phase(), "Main Phase 1 sautée : directement la Battle Phase");
    }

    @Test
    void servantOfCatabolismAttacksDirectly() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance servant = d.monster("Servant of Catabolism", 0);
        d.monster("Gemini Elf", 1);
        d.toBattle(3);
        attack(d, 0, servant, null);
        assertEquals(8000 - 700, d.lp(1));
    }

    @Test
    void goraTurtleStopsAttacksFrom1900Atk() {
        RealDuel d = new RealDuel();
        d.monster("Gora Turtle", 0);
        CardInstance elf = d.monster("Gemini Elf", 1);
        CardInstance celtic = d.monster("Celtic Guardian", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(elf.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertFalse(d.submit(1, new Action.DeclareAttack(elf.uid, d.e.state().player(0).monsters().getFirst().uid)).accepted());
        assertTrue(d.submit(1, new Action.DeclareAttack(celtic.uid, d.e.state().player(0).monsters().getFirst().uid)).accepted(), "1400 : oui");
    }

    @Test
    void sasukeSamuraiDestroysAFaceDownDefenderAtTheStartOfTheDamageStep() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance sasuke = d.monster("Sasuke Samurai", 0);
        CardInstance wall = d.monster("Labyrinth Wall", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.toBattle(3);
        attack(d, 0, sasuke, wall);
        assertEquals(ZoneType.GRAVEYARD, wall.zone());
        assertEquals(ZoneType.MONSTER_ZONE, sasuke.zone(), "pas de calcul des dommages : Sasuke survit");
        assertEquals(8000, d.lp(0));
    }

    @Test
    void darkDustSpiritClearsTheFieldAndReturnsAtTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Celtic Guardian", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance hidden = d.monster("Beaver Warrior", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.monster("Beaver Warrior", 0);
        CardInstance spirit = d.hand("Dark Dust Spirit", 0);
        d.ok(0, new Action.NormalSummon(spirit.uid, List.of(mine.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
        assertEquals(ZoneType.MONSTER_ZONE, hidden.zone(), "face verso : épargné");
        assertEquals(ZoneType.MONSTER_ZONE, spirit.zone());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.HAND, spirit.zone(), "Spirit : retour en main");
    }

    @Test
    void royalKeeperGoesFaceDownAndGains300WhenFlipped() {
        RealDuel d = new RealDuel();
        CardInstance keeper = d.monster("Royal Keeper", 0);
        d.activate(0, keeper, "set");
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, keeper.position());
        assertTrue(d.offer(0, keeper).isEmpty(), "une fois par tour");
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(keeper.uid));
        d.settle();
        assertEquals(1600 + 300, d.e.effectiveAtk(keeper));
        assertEquals(1700 + 300, d.e.effectiveDef(keeper));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1600, d.e.effectiveAtk(keeper));
    }

    @Test
    void royalKeeperAttackedFaceDownGetsItsBonusOnlyAfterDamageCalculation() {
        RealDuel d = new RealDuel();
        CardInstance keeper = d.monster("Royal Keeper", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance attacker = d.monster("Gemini Elf", 1);              // 1900 ATK contre 1700 DEF
        d.toBattle(2);
        attack(d, 1, attacker, keeper);
        assertEquals(ZoneType.GRAVEYARD, keeper.zone(), "le bonus vient après le calcul : 1900 > 1700");
    }

    @Test
    void swarmOfScarabsDestroysAMonsterWhenFlipSummoned() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance scarabs = flipSummon(d, 0, "Swarm of Scarabs");
        d.ok(0, new Action.Activate(scarabs.uid, "scarabs", List.of(foe.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
    }

    @Test
    void swarmOfScarabsFlippedByAnAttackDoesNothing() {
        RealDuel d = new RealDuel();
        CardInstance scarabs = d.monster("Swarm of Scarabs", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance attacker = d.monster("Gemini Elf", 1);
        CardInstance bystander = d.monster("Celtic Guardian", 1);
        d.toBattle(2);
        attack(d, 1, attacker, scarabs);
        assertEquals(ZoneType.MONSTER_ZONE, bystander.zone(), "seulement une Invocation Flip");
    }

    @Test
    void swarmOfLocustsDestroysASpellTrapWhenFlipSummoned() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance trap = d.setCard("Trap Hole", 1);
        CardInstance locusts = flipSummon(d, 0, "Swarm of Locusts");
        d.ok(0, new Action.Activate(locusts.uid, "locusts", List.of(trap.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, trap.zone());
    }

    @Test
    void giantAxeMummyDestroysAWeakerAttackerWhileFaceDown() {
        RealDuel d = new RealDuel();
        CardInstance mummy = d.monster("Giant Axe Mummy", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance attacker = d.monster("Gemini Elf", 1);                // 1900 < 2000 DEF
        d.toBattle(2);
        attack(d, 1, attacker, mummy);
        assertEquals(ZoneType.GRAVEYARD, attacker.zone());
        assertEquals(ZoneType.MONSTER_ZONE, mummy.zone());
        assertEquals(8000 - 100, d.lp(1), "les dommages de combat restent");
    }

    @Test
    void giantAxeMummyFaceUpDoesNotDestroyTheAttacker() {
        RealDuel d = new RealDuel();
        CardInstance mummy = d.monster("Giant Axe Mummy", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance attacker = d.monster("Gemini Elf", 1);
        d.toBattle(2);
        attack(d, 1, attacker, mummy);
        assertEquals(ZoneType.MONSTER_ZONE, attacker.zone());
    }

    @Test
    void eightClawsScorpionHits2400AgainstAFaceDownMonster() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance claws = d.monster("8-Claws Scorpion", 0);
        CardInstance wall = d.monster("Gemini Elf", 1, BattlePosition.FACE_DOWN_DEFENSE);   // 900 DEF
        d.toBattle(3);
        attack(d, 0, claws, wall);
        assertEquals(ZoneType.GRAVEYARD, wall.zone(), "2400 pendant le calcul");
        assertEquals(300, d.e.effectiveAtk(claws), "puis 300 de nouveau");
    }

    @Test
    void guardianSphinxBouncesEveryOpposingMonsterWhenFlipSummoned() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance a = d.monster("Gemini Elf", 1), b = d.monster("Celtic Guardian", 1, BattlePosition.FACE_DOWN_DEFENSE);
        flipSummon(d, 0, "Guardian Sphinx");
        d.settle();
        assertEquals(ZoneType.HAND, a.zone());
        assertEquals(ZoneType.HAND, b.zone());
    }

    @Test
    void pyramidTurtleCallsAZombieWith2000OrLessDef() {
        RealDuel d = new RealDuel();
        CardInstance turtle = d.monster("Pyramid Turtle", 0);
        d.deck("Armored Zombie", 0);                                     // DEF 0
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, turtle.uid));
        for (int i = 0; i < 40; i++) {
            if (d.decision() instanceof PendingDecision.PlaceTrigger t && t.trigger().uid() == turtle.uid) {
                d.ok(0, new Action.Activate(turtle.uid, "recruit", List.of()));
                break;
            }
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else fail("déclencheur attendu : " + d.decision());
        }
        d.settle();
        assertTrue(d.e.state().player(0).monsters().stream().anyMatch(m -> m.data.name().equals("Armored Zombie")));
    }

    @Test
    void darkScorpionBurglarsMakesTheOpponentMillASpell() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        CardInstance burglars = d.monster("Dark Scorpion Burglars", 0);
        d.deck("Pot of Greed", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(burglars.uid, Action.DeclareAttack.DIRECT));
        PendingDecision.SelectCards pick = until(d, "ygocraft.select.burglars");
        assertEquals(1, pick.player(), "l'adversaire choisit");
        d.settle();
        assertTrue(d.e.state().player(1).graveyard().stream().anyMatch(c -> c.data.name().equals("Pot of Greed")));
    }
}
