package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** BOSH lot D : un comportement par carte, plus les cas limites. */
class BoshDTest {
    static final String SWORD = "Shiranui Spectralsword", SMITH = "Shiranui Smith", MASTER = "Shiranui Spiritmaster",
            SAMURAI = "Shiranui Samurai", SAGA6 = "Shiranui Samuraisaga", SAGA8 = "Shiranui Shogunsaga";

    static ZoneType z(RealDuel d, CardInstance c) { return zone(d, c); }

    static boolean offers(RealDuel d, int p, CardInstance c, String key) { return d.offer(p, c, key).isPresent(); }

    static void banish(RealDuel d, CardInstance by, CardInstance target) { d.activate(0, by, target); finish(d); }

    @Test
    void spectralswordMakesAZombieSynchroFromTheGraveyard() {
        RealDuel d = main();
        CardInstance sword = d.grave(SWORD, 0), reaper = d.grave("Ryu Kokki", 0);
        CardInstance saga = extra(d, SAGA8, 0);
        d.activate(0, sword, reaper);
        finish(d, saga);
        assertEquals(ZoneType.BANISHED, z(d, sword));
        assertEquals(ZoneType.BANISHED, z(d, reaper));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, saga), "2 + 6 = 8");
    }

    @Test
    void spectralswordNeedsAMatchingSynchroAndNotTheTurnItWasSent() {
        RealDuel d = main();
        CardInstance sword = d.grave(SWORD, 0);
        d.grave("Spirit Reaper", 0);                      // 2 + 3 = 5 : aucun Synchro
        extra(d, SAGA6, 0);
        assertFalse(d.canUse(0, sword));
        CardInstance fresh = d.monster(SWORD, 0);
        d.grave("Pyramid Turtle", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, fresh));
        assertFalse(d.canUse(0, fresh), "pas le tour où elle est envoyée");
    }

    @Test
    void smithSearchesWhenUsedAsSynchroMaterialAndProtectsWhenBanished() {
        RealDuel d = main();
        CardInstance smith = d.monster(SMITH, 0), tuner = d.monster("Plaguespreader Zombie", 0);
        CardInstance saga = extra(d, SAGA6, 0);
        CardInstance found = d.deck(SAMURAI, 0);
        d.synchro(0, saga, smith, tuner);
        d.trigger(smith);
        finish(d, found);
        assertEquals(ZoneType.HAND, z(d, found));
    }

    @Test
    void smithBanishedProtectsZombiesFromBattleThisTurn() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance smith = d.grave(SMITH, 0), turtle = d.monster("Pyramid Turtle", 0);
        CardInstance charon = d.grave("Uni-Zombie", 0), sword = d.grave(SWORD, 0);
        extra(d, SAGA8, 0);
        CardInstance disappear = d.hand("Soul Release", 0);
        CardInstance big = d.monster("Gemini Elf", 1);
        d.activate(0, disappear, smith);
        d.passAll();
        d.trigger(smith);
        finish(d);
        d.toBattle(3);
        attack(d, turtle, big);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, turtle), "Zombie protégé du combat");
    }

    @Test
    void spiritmasterRevivesAndBanishesTheSummonAndDestroysWhenBanished() {
        RealDuel d = main();
        CardInstance master = d.hand(MASTER, 0), smith = d.grave(SMITH, 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        normal(d, 0, master);
        d.passAll();
        d.trigger(master);
        finish(d, smith);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, smith));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        finish(d);
        assertEquals(ZoneType.BANISHED, z(d, smith), "banni quand il quitte le Terrain");
    }

    @Test
    void spiritmasterBanishedDestroysAFaceUpCard() {
        RealDuel d = main();
        CardInstance master = d.grave(MASTER, 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance disappear = d.hand("Soul Release", 0);
        d.activate(0, disappear, master);
        d.passAll();
        d.trigger(master, foe);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
    }

    @Test
    void samuraiGainsAtkAndBanishesTheMonsterItBattled() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance samurai = d.monster(SAMURAI, 0), cost = d.grave("Pyramid Turtle", 0);
        CardInstance elf = d.monster("Gemini Elf", 1);                     // 1900 : le Samurai à 2400 le détruit au combat
        d.activate(0, samurai);
        finish(d, cost);
        assertEquals(2400, d.atk(samurai));
        assertEquals(ZoneType.BANISHED, z(d, cost));
        assertFalse(d.canUse(0, samurai), "1 fois par tour");
        d.toBattle(3);
        attack(d, samurai, elf);
        finish(d);
        assertEquals(ZoneType.BANISHED, z(d, elf), "banni au lieu d'être envoyé au Cimetière");
        d.endTurn();
        assertEquals(1800, d.atk(samurai));
    }

    @Test
    void samuraiBanishesEvenAStrongerAttackerAndIsUsableInTheDamageStep() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance samurai = d.monster(SAMURAI, 0), big = d.monster("Ryu Kokki", 1);   // 2400 vs 1800 + 600
        CardInstance cost = d.grave("Pyramid Turtle", 0);
        d.activate(0, samurai);
        finish(d, cost);
        d.toBattle(3);
        attack(d, samurai, big);
        finish(d);
        assertEquals(ZoneType.BANISHED, z(d, big));
    }

    @Test
    void samuraiBanishedReturnsAShiranuiButNotAnotherSamurai() {
        RealDuel d = main();
        CardInstance samurai = d.grave(SAMURAI, 0), smith = d.grave(SMITH, 0), other = d.grave(SAMURAI, 0);
        CardInstance disappear = d.hand("Soul Release", 0);
        d.activate(0, disappear, samurai);
        d.passAll();
        d.toTrigger(samurai);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertNotEquals(SubmitOk.OK, SubmitOk.of(d, new Action.Activate(samurai.uid, t.trigger().effectKey(), List.of(other.uid))));
        d.ok(0, new Action.Activate(samurai.uid, t.trigger().effectKey(), List.of(smith.uid)));
        finish(d);
        assertEquals(ZoneType.HAND, z(d, smith));
    }

    enum SubmitOk { OK, KO;
        static SubmitOk of(RealDuel d, Action a) { return d.submit(0, a).accepted() ? OK : KO; }
    }

    @Test
    void samuraisagaShufflesABanishedZombieToSwitchWeakerAttackers() {
        RealDuel d = main();
        CardInstance saga = d.summonedMonster(SAGA6, 0), ban = d.banished("Pyramid Turtle", 0);   // 1200
        CardInstance small = d.monster("Sangan", 1), big = d.monster("Gemini Elf", 1);
        d.activate(0, saga, ban);
        finish(d);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, small).position());
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, big).position());
        assertTrue(inDeck(d, 0, "Pyramid Turtle"));
        d.banished("Pyramid Turtle", 0);
        assertFalse(d.canUse(0, saga), "1 fois par tour");
    }

    @Test
    void samuraisagaNeedsAWeakerAttacker() {
        RealDuel d = main();
        CardInstance saga = d.summonedMonster(SAGA6, 0);
        d.banished("Spirit Reaper", 0);                               // 300
        d.monster("Gemini Elf", 1);
        assertFalse(d.canUse(0, saga));
    }

    @Test
    void samuraisagaBanishedWeakensAMonster() {
        RealDuel d = main();
        CardInstance saga = d.summonedMonster(SAGA6, 0), elf = d.monster("Gemini Elf", 1);
                CardInstance rm = d.setCard("Bottomless Trap Hole", 1);
        d.e.state().moveCard(saga, ZoneType.GRAVEYARD, 0, -1);
        CardInstance dis = d.hand("Soul Release", 0);
        d.activate(0, dis, saga);
        d.passAll();
        d.trigger(saga, elf);
        finish(d);
        assertEquals(1400, d.atk(elf));
    }

    @Test
    void shogunsagaBoostsByOriginalAtkAndReturnsAZeroDefZombie() {
        RealDuel d = main();
        CardInstance sword = d.grave(SWORD, 0), kokki = d.grave("Ryu Kokki", 0), saga = extra(d, SAGA8, 0);
        CardInstance fuel = d.grave("Pyramid Turtle", 0), lost = d.banished(SMITH, 0);
        d.activate(0, sword, kokki);
        finish(d, saga);
        d.trigger(saga);
        finish(d, fuel);
        assertEquals(3000 + 1200, d.atk(saga));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.trigger(saga, lost);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, lost));
    }

    @Test
    void synthesisSendsACardThenRevivesEvenTheCardJustSent() {
        RealDuel d = main();
        CardInstance field = d.hand("Shiranui Style Synthesis", 0);
        d.activate(0, field);
        finish(d);
        CardInstance smith = d.hand(SMITH, 0);
        d.grave(MASTER, 0);                                    // il faut déjà une cible (EDOPro)
        d.activate(0, field, "synth_revive");
        finish(d, smith);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, smith), "envoyée par le coût puis ciblée");
        d.hand(SWORD, 0);
        assertFalse(d.canUse(0, field), "monstre contrôlé et 1 effet par tour");
    }

    @Test
    void synthesisReturnsABanishedZeroDefZombieAndOnlyOneActivationPerTurn() {
        RealDuel d = main();
        CardInstance field = d.hand("Shiranui Style Synthesis", 0), second = d.hand("Shiranui Style Synthesis", 0);
        CardInstance lost = d.banished(SMITH, 0);
        d.activate(0, field);
        finish(d);
        assertFalse(d.canUse(0, second));
        CardInstance junk = d.hand("Sangan", 0);
        d.activate(0, field, "synth_return");
        finish(d, junk, lost);
        assertEquals(ZoneType.GRAVEYARD, z(d, lost));
        assertFalse(offers(d, 0, field, "synth_revive"));
    }

    @Test
    void swallowSlashTributesDestroysTwoAndBanishesAShiranui() {
        RealDuel d = main();
        CardInstance slash = d.setCard("Shiranui Style Swallow's Slash", 0), zombie = d.monster("Pyramid Turtle", 0);
        CardInstance a = d.monster("Gemini Elf", 1), b = d.setCard("Mirror Force", 1);
        CardInstance fromDeck = d.deck(SMITH, 0);
        d.activate(0, slash);
        finish(d, zombie, a, b);
        assertEquals(ZoneType.GRAVEYARD, z(d, zombie));
        assertEquals(ZoneType.GRAVEYARD, z(d, a));
        assertEquals(ZoneType.GRAVEYARD, z(d, b));
        assertEquals(ZoneType.BANISHED, z(d, fromDeck));
    }

    @Test
    void swallowSlashNeedsAShiranuiInTheDeckAndTwoTargets() {
        RealDuel d = main();
        CardInstance slash = d.setCard("Shiranui Style Swallow's Slash", 0);
        d.monster("Pyramid Turtle", 0);
        d.monster("Gemini Elf", 1);
        d.deck(SMITH, 0);
        assertFalse(d.canUse(0, slash), "une seule cible hors Sacrifice");
    }

    @Test
    void tincanJumpsIntoAKozmoAndRevealsInTheEndPhase() {
        RealDuel d = main();
        CardInstance tin = d.monster("Kozmo Tincan", 0), big = d.hand("Kozmo Farmgirl", 0);
        d.activate(0, tin, "tin_jump");
        finish(d, big);
        assertEquals(ZoneType.BANISHED, z(d, tin));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, big));
    }

    @Test
    void tincanEndPhaseRevealsThreeAndOpponentGetsOneAtRandom() {
        RealDuel d = main();
        CardInstance tin = d.monster("Kozmo Tincan", 0);
        d.deck("Kozmo Farmgirl", 0);
        d.deck("Kozmo Goodwitch", 0);
        d.deck("Kozmo Sliprider", 0);
        d.trigger(tin);
        finish(d);
        assertEquals(7500, d.lp(0));
        assertEquals(1, d.handSize(0));
        assertEquals(2, d.graveSize(0));
    }

    @Test
    void soartroopersJumpAndRevivesAPsychicKozmo() {
        RealDuel d = main();
        CardInstance soar = d.monster("Kozmo Soartroopers", 0), dead = d.grave("Kozmo Farmgirl", 0);
        d.activate(0, soar, "soar_revive", dead);
        finish(d);
        assertEquals(7000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dead));
    }

    @Test
    void deltaShuttleShrinksByLevelAndLeavesAKozmoBehind() {
        RealDuel d = main();
        CardInstance delta = d.monster("Kozmo Delta Shuttle", 0), elf = d.monster("Gemini Elf", 1);
        CardInstance milled = d.deck("Kozmo Dark Destroyer", 0);                  // Niveau 8
        d.activate(0, delta, elf);
        finish(d, milled);
        assertEquals(ZoneType.GRAVEYARD, z(d, milled));
        assertEquals(1100, d.atk(elf));
        CardInstance recruit = d.deck("Kozmo Farmgirl", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.trigger(delta);
        finish(d, recruit);
        assertEquals(ZoneType.BANISHED, z(d, delta));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, recruit));
    }

    @Test
    void eclipserNegatesATrapAndCannotBeTargetedByTheOpponent() {
        RealDuel d = main();
        CardInstance eclipser = d.summonedMonster("Kozmo Dark Eclipser", 0), cost = d.grave("Kozmo Farmgirl", 0);
        CardInstance trap = d.setCard("Compulsory Evacuation Device", 1);
        d.monster("Sangan", 0);
        d.endTurn();
        d.activate(1, trap, "activate", d.onField(0, "Sangan"));
        d.windowFor(0);
        d.activate(0, eclipser);
        finish(d, cost);
        assertEquals(ZoneType.GRAVEYARD, z(d, trap));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, eclipser));
        assertEquals(ZoneType.BANISHED, z(d, cost));
    }

    @Test
    void eclipserDestroyedSearchesALevelEightOrLower() {
        RealDuel d = main();
        CardInstance eclipser = d.summonedMonster("Kozmo Dark Eclipser", 0), found = d.deck("Kozmo Farmgirl", 0);
        d.deck("Kozmo Dark Eclipser", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.trigger(eclipser);
        finish(d, found);
        assertEquals(ZoneType.HAND, z(d, found));
        assertEquals(ZoneType.BANISHED, z(d, eclipser));
    }

    @Test
    void kozmojoDestroysYourKozmoThenBanishesAnOpposingCard() {
        RealDuel d = main();
        CardInstance jo = d.setCard("Kozmojo", 0), kozmo = d.monster("Kozmo Farmgirl", 0);
        CardInstance inGrave = d.grave("Gemini Elf", 1), jo2 = d.setCard("Kozmojo", 0);
        d.activate(0, jo, kozmo);
        finish(d, inGrave);
        assertEquals(ZoneType.GRAVEYARD, z(d, kozmo));
        assertEquals(ZoneType.BANISHED, z(d, inGrave));
        d.monster("Kozmo Farmgirl", 0);
        assertFalse(d.canUse(0, jo2), "1 Kozmojo par tour");
    }

    @Test
    void gadarlaGoesToTheOpponentAndHalvesTheOthers() {
        RealDuel d = main();
        CardInstance water = d.hand("Kyoutou Waterfront", 0);
        d.activate(0, water);
        d.settle();
        for (int i = 0; i < 3; i++) d.monster("Beaver Warrior", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        finish(d);
        CardInstance elf = d.monster("Gemini Elf", 0), kaiju = d.summonedMonster("Gadarla, the Mystery Dust Kaiju", 0);
        d.activate(0, kaiju);
        finish(d);
        assertEquals(950, d.atk(elf));
        assertEquals(2700, d.atk(kaiju));
        assertFalse(d.canUse(0, kaiju), "plus de Compteurs");
    }

    @Test
    void jizukiruNegatesASingleTargetEffectAndMayDestroy() {
        RealDuel d = main();
        CardInstance water = d.hand("Kyoutou Waterfront", 0);
        d.activate(0, water);
        d.settle();
        for (int i = 0; i < 3; i++) d.monster("Beaver Warrior", 1);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        finish(d);
        CardInstance elf = d.monster("Gemini Elf", 0), victim = d.monster("Sangan", 1);
        CardInstance jizu = d.summonedMonster("Jizukiru, the Star Destroying Kaiju", 0);
        CardInstance trap = d.setCard("Compulsory Evacuation Device", 1);
        d.endTurn();
        d.activate(1, trap, "activate", elf);
        d.windowFor(0);
        d.activate(0, jizu);
        finish(d, victim);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, elf), "effet annulé");
        assertEquals(ZoneType.GRAVEYARD, z(d, victim));
    }

    @Test
    void interruptedSlumberReplacesTheBoardWithTwoKaijuAndSearchesLater() {
        RealDuel d = main();
        CardInstance elf = d.monster("Gemini Elf", 0), foe = d.monster("Sangan", 1);
        CardInstance mine = d.deck("Dogoran, the Mad Flame Kaiju", 0), theirs = d.deck("Gameciel, the Sea Turtle Kaiju", 0);
        CardInstance slumber = d.hand("Interrupted Kaiju Slumber", 0);
        d.activate(0, slumber);
        finish(d, mine, theirs);
        assertEquals(ZoneType.GRAVEYARD, z(d, elf));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, mine));
        assertEquals(0, now(d, mine).controller());
        assertEquals(1, now(d, theirs).controller());
        assertFalse(d.canUse(0, slumber), "pas le tour où elle est envoyée");
        d.endTurn();
        d.endTurn();
        d.deck("Kumongous, the Sticky String Kaiju", 0);
        assertTrue(d.canUse(0, slumber));
    }

    @Test
    void dragonpitDestroysABackrowWithAnotherMagicianScale() {
        RealDuel d = main();
        CardInstance pit = d.hand("Dragonpit Magician", 0), other = d.hand("Stargazer Magician", 0);
        CardInstance fodder = d.hand("Timegazer Magician", 0), trap = d.setCard("Mirror Force", 1);
        d.activate(0, pit);
        finish(d);
        d.activate(0, other);
        finish(d);
        d.activate(0, pit, trap);
        finish(d, fodder);
        assertEquals(ZoneType.GRAVEYARD, z(d, trap));
    }

    @Test
    void ariadneWaivesCounterTrapCosts() {
        RealDuel d = main();
        CardInstance ariadne = d.hand("Guiding Ariadne", 0);
        d.activate(0, ariadne);
        finish(d);
        CardInstance judgment = d.setCard("Solemn Judgment", 0), jammer = d.setCard("Magic Jammer", 0);
        CardInstance spell = d.hand("Monster Reborn", 1);
        d.grave("Gemini Elf", 1);
        d.endTurn();
        emptyHand(d, 0);
        d.activate(1, spell, d.e.state().player(1).graveyard().getFirst());
        d.windowFor(0);
        d.activate(0, jammer);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, spell), "annulée sans rien défausser");
        CardInstance again = d.hand("Pot of Greed", 1);
        d.activate(1, again);
        d.windowFor(0);
        d.activate(0, judgment);
        finish(d);
        assertEquals(8000, d.lp(0), "aucun LP payé");
    }

    @Test
    void ariadneDestroyedOffersOneOfThreeCounterTraps() {
        RealDuel d = main();
        CardInstance ariadne = d.monster("Guiding Ariadne", 0);
        CardInstance a = d.deck("Solemn Judgment", 0), b = d.deck("Magic Jammer", 0), c = d.deck("Divine Wrath", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.trigger(ariadne);
        finish(d, a, b, c);
        assertEquals(1, d.handSize(0));
    }

    @Test
    void dragonsBindBlocksSummonsWithAtkUpToThatMonsters() {
        RealDuel d = main();
        CardInstance bind = d.setCard("Dragon's Bind", 0), dragon = d.monster("Blackland Fire Dragon", 0);   // 1500
        d.activate(0, bind, dragon);
        finish(d);
        CardInstance small = d.grave("Sangan", 0), big = d.grave("Gemini Elf", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, "activate", big);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, big), "1900 > 1500");
        CardInstance reborn2 = d.hand("Premature Burial", 0);
        assertNotEquals(SubmitOk.OK, SubmitOk.of(d, new Action.Activate(reborn2.uid, "activate", List.of(small.uid))));
        CardInstance wave = d.hand("Dark Hole", 0);
        d.activate(0, wave);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, bind), "détruite avec le monstre");
    }

    @Test
    void electromagneticTurtleEndsTheBattlePhaseOncePerDuel() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance turtle = d.grave("Electromagnetic Turtle", 0), foe = d.monster("Gemini Elf", 1);
        assertFalse(d.canUse(0, turtle), "Main Phase");
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        d.windowFor(0);
        d.activate(0, turtle);
        finish(d);
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.BANISHED, z(d, turtle));
        CardInstance other = d.grave("Electromagnetic Turtle", 0);
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        assertFalse(d.canUse(0, other), "1 fois par Duel");
    }

    @Test
    void zombieSynchrosRefuseOtherRaces() {
        RealDuel d = main();
        CardInstance saga = extra(d, SAGA6, 0);
        CardInstance tuner = d.monster("Plaguespreader Zombie", 0), turtle = d.monster("Pyramid Turtle", 0), elf = d.monster("Gemini Elf", 0);
        assertNotNull(d.whySynchro(saga, tuner, elf), "non-Syntoniseur non Zombie");
        CardInstance junk = d.monster("Junk Synchron", 0);
        assertNotNull(d.whySynchro(saga, junk, turtle), "Syntoniseur non Zombie");
    }

    @Test
    void samuraiUsedDuringTheDamageStepStillBanishes() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance samurai = d.monster(SAMURAI, 0), elf = d.monster("Gemini Elf", 1);
        d.grave("Pyramid Turtle", 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(samurai.uid, elf.uid));
        for (int i = 0; i < 8 && d.e.state().damageTiming() == null; i++) d.ok(d.decision().player(), new Action.Pass());
        d.activate(0, samurai);
        finish(d);
        assertEquals(ZoneType.BANISHED, z(d, elf));
    }

    @Test
    void onlyOneShiranuiSagaSpecialSummonPerTurn() {
        RealDuel d = main();
        CardInstance first = extra(d, SAGA8, 0), second = extra(d, SAGA8, 0);
        d.grave(SWORD, 0);
        CardInstance s1 = d.e.state().player(0).graveyard().getFirst();
        CardInstance k1 = d.grave("Ryu Kokki", 0), s2 = d.grave(SWORD, 0);
        d.grave("Ryu Kokki", 0);
        d.activate(0, s1, k1);
        finish(d, first);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, first));
        assertFalse(d.canUse(0, s2), "Spectralsword 1 fois par tour et Shogunsaga 1 fois par tour");
    }

    @Test
    void ariadneLetsAPoorPlayerActivateAndDoesNotHelpTheOpponent() {
        RealDuel d = main();
        CardInstance ariadne = d.hand("Guiding Ariadne", 0);
        d.activate(0, ariadne);
        finish(d);
        setLifePoints(d, 0, 100);
        CardInstance warning = d.setCard("Solemn Warning", 0);
        CardInstance theirs = d.setCard("Seven Tools of the Bandit", 1);
        setLifePoints(d, 1, 500);
        d.endTurn();
        CardInstance elf = d.hand("Gemini Elf", 1);
        normal(d, 1, elf);
        d.windowFor(0);
        assertTrue(d.canUse(0, warning), "pas besoin de 2000 LP");
        d.activate(0, warning);
        d.windowFor(1);
        assertFalse(d.canUse(1, theirs), "l'adversaire paie toujours");
        finish(d);
        assertEquals(100, d.lp(0));
    }

    @Test
    void jizukiruIgnoresEffectsWithTwoTargets() {
        RealDuel d = main();
        CardInstance water = d.hand("Kyoutou Waterfront", 0);
        d.activate(0, water);
        d.settle();
        for (int i = 0; i < 3; i++) d.monster("Beaver Warrior", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        finish(d);
        CardInstance a = d.monster("Gemini Elf", 0), b = d.monster("Sangan", 0);
        CardInstance jizu = d.summonedMonster("Jizukiru, the Star Destroying Kaiju", 0);
        CardInstance slash = d.setCard("Shiranui Style Swallow's Slash", 1);
        d.monster("Pyramid Turtle", 1);
        d.deck(SMITH, 1);
        d.endTurn();
        d.activate(1, slash, "activate");
        finish(d, d.onField(1, "Pyramid Turtle"), a, b);
        assertEquals(ZoneType.GRAVEYARD, z(d, a));
    }

    @Test
    void dragonsBindIsDestroyedWhenTheDragonReturnsToTheHand() {
        RealDuel d = main();
        CardInstance bind = d.setCard("Dragon's Bind", 0), dragon = d.monster("Blackland Fire Dragon", 0);
        d.activate(0, bind, dragon);
        finish(d);
        d.activate(0, d.setCard("Compulsory Evacuation Device", 0), dragon);
        finish(d);
        assertEquals(ZoneType.HAND, z(d, dragon));
        assertEquals(ZoneType.GRAVEYARD, z(d, bind));
    }
}
