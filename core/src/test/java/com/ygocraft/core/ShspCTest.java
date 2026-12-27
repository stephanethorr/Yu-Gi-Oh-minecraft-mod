package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** SHSP lot C : un comportement par carte, plus les cas limites. */
class ShspCTest {
    static final String SPOON = "Malicevorous Spoon", FORK = "Malicevorous Fork", KNIFE = "Malicevorous Knife",
            SORCERER = "Vampire Sorcerer", SHADOW = "Shadow Vampire", GRACE = "Vampire Grace", HUNTER = "Vampire Hunter",
            BRAM = "Crimson Knight Vampire Bram", TAKEOVER = "Vampire Takeover", DUKE = "Vampire Duke",
            KINGDOM = "Vampire Kingdom", GIANT = "Archfiend Giant", COMMANDER = "Archfiend Commander", DUSTON = "Blue Duston",
            SWORDS = "Swords at Dawn", CHOW = "Chow Chow Chan", SIRIUS = "Celestial Wolf Lord, Blue Sirius",
            IGNITION = "Chain Ignition", BURST = "Burst Rebirth", ELF = "Gemini Elf", SKULL = "Summoned Skull", AXE = "Axe of Despair";

    private static boolean negated(RealDuel d, CardInstance c) {
        try {
            var m = com.ygocraft.engine.DuelEngine.class.getDeclaredMethod("effectsNegated", CardInstance.class);
            m.setAccessible(true);
            return (boolean) m.invoke(d.e, now(d, c));
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    @Test
    void spoonRevivesALevel2FiendNegatedWhenAnotherNameArrives() {
        RealDuel d = main();
        CardInstance spoon = d.monster(SPOON, 0), fork = d.hand(FORK, 0), dead = d.grave(KNIFE, 0);
        normal(d, 0, fork);
        fire(d, spoon, dead);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertTrue(negated(d, dead), "effets annulés");
    }

    @Test
    void spoonDoesNotAnswerItsOwnNameNorAnotherArchetype() {
        RealDuel d = main();
        CardInstance spoon = d.monster(SPOON, 0), dead = d.grave(KNIFE, 0), other = d.hand(SPOON, 0);
        normal(d, 0, other);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead));
        assertNotNull(spoon);
    }

    @Test
    void forkComesFromHandSendingAnotherFiend() {
        RealDuel d = main();
        CardInstance fork = d.hand(FORK, 0);
        assertFalse(offered(d, 0, fork, "serve"), "aucun autre Démon en main");
        CardInstance imp = d.hand(KNIFE, 0);
        assertTrue(offered(d, 0, fork, "serve"));
        d.activate(0, fork, "serve");
        finish(d, imp);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fork));
        assertEquals(ZoneType.GRAVEYARD, zone(d, imp));
    }

    @Test
    void knifeRevivesAMalicevorousButNotAnotherKnife() {
        RealDuel d = main();
        CardInstance knife = d.hand(KNIFE, 0), twin = d.grave(KNIFE, 0), fork = d.grave(FORK, 0);
        normal(d, 0, knife);
        fire(d, knife, fork);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fork));
        assertEquals(ZoneType.GRAVEYARD, zone(d, twin));
        assertFalse(negated(d, fork));
    }

    @Test
    void sorcererSearchesWhenAnOpponentEffectSendsItAndNotWhenDiscardedByItself() {
        RealDuel d = main();
        CardInstance mage = d.monster(SORCERER, 0), kingdom = d.deck(KINGDOM, 0), hole = d.hand("Dark Hole", 1);
        d.endTurn();
        d.activate(1, hole);
        d.toTrigger(mage);
        fire(d, mage);
        finish(d, kingdom);
        assertEquals(ZoneType.HAND, zone(d, kingdom));

        RealDuel x = main();
        CardInstance own = x.monster(SORCERER, 0), found = x.deck(KINGDOM, 0), mine = x.hand("Dark Hole", 0);
        x.activate(0, mine);
        x.settle();
        assertEquals(ZoneType.DECK, zone(x, found), "détruit par sa propre carte");
        assertNotNull(own);
    }

    @Test
    void sorcererGraveEffectLetsOneDarkVampireBeSummonedWithoutTribute() {
        RealDuel d = main();
        CardInstance mage = d.grave(SORCERER, 0), duke = d.hand(DUKE, 0), second = d.hand(SHADOW, 0), giant = d.hand(GIANT, 0);
        assertFalse(tryNormal(d, 0, duke), "Niveau 5 : sans l'effet il faut 1 Sacrifice");
        d.activate(0, mage);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, mage));
        assertFalse(tryNormal(d, 0, giant), "seulement un Vampire TÉNÈBRES");
        normal(d, 0, duke);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, duke));
        assertNotNull(second);
    }

    @Test
    void shadowVampireCallsADarkVampireAndOnlyThatOneAttacks() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance elf = d.monster(ELF, 0), shadow = d.hand(SHADOW, 0), duke = d.deck(DUKE, 0), twin = d.deck(SHADOW, 0);
        d.grave(SORCERER, 0);
        d.activate(0, d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals(SORCERER)).getFirst());
        d.settle();
        normal(d, 0, shadow);
        fire(d, shadow);
        finish(d, duke);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, duke));
        assertEquals(ZoneType.DECK, zone(d, twin), "« except Shadow Vampire »");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(elf.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertFalse(d.submit(0, new Action.DeclareAttack(shadow.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertTrue(d.submit(0, new Action.DeclareAttack(duke.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void graceReturnsWhenAZombieEffectSummonsABigZombie() {
        RealDuel d = main();
        CardInstance grace = d.grave(GRACE, 0), shadow = d.hand(SHADOW, 0), duke = d.hand(DUKE, 0);
        CardInstance mage = d.grave(SORCERER, 0);
        d.activate(0, mage);
        d.settle();
        normal(d, 0, shadow);
        fire(d, shadow);
        finish(d, duke);
        fire(d, grace);
        d.ok(0, new Action.Pass());                         // l'effet de type du Duc, proposé en même temps : refusé
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, grace));
        assertEquals(6000, d.lp(0));
    }

    @Test
    void graceDeclaresATypeAndTheOpponentSendsOneCardOfIt() {
        RealDuel d = main();
        CardInstance grace = d.monster(GRACE, 0), trap = d.deck("Mirror Force", 1);
        assertTrue(offered(d, 0, grace, "drain"));
        d.activate(0, grace, "drain");
        option(d, 2);
        finish(d, trap);
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertFalse(offered(d, 0, grace, "drain"), "une fois par tour");
    }

    @Test
    void hunterDestroysADarkMonsterAtTheStartOfTheDamageStep() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance hunter = d.monster(HUNTER, 0), skull = d.monster(SKULL, 1);
        attack(d, hunter, skull);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull), "2500 ATK mais détruit avant le calcul");
        assertEquals(8000, d.lp(0));
    }

    @Test
    void bramStealsFromTheOpposingGraveAndComesBackAtTheNextStandby() {
        RealDuel d = main();
        CardInstance bram = xyz(d, BRAM, 0, DUKE, SHADOW), prize = d.grave(SKULL, 1), elf = d.monster(ELF, 0);
        d.activate(0, bram, "thrall", prize);
        finish(d, now(d, bram).overlayUnits().getFirst());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, prize));
        assertEquals(0, now(d, prize).controller());
        assertFalse(offered(d, 0, bram, "thrall"), "une fois par tour");
        assertNotNull(elf);
        d.endTurn();
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bram));
        d.endTurn();
        d.advanceTo(3, Phase.MAIN1);                       // obligatoire : se déclenche seul à la Standby Phase
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bram));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, bram).position());
    }

    @Test
    void takeoverActivatesKingdomAndReviveInDefense() {
        RealDuel d = main();
        CardInstance trap = d.setCard(TAKEOVER, 0), zombie = d.monster(SORCERER, 0), kingdom = d.deck(KINGDOM, 0),
                dead = d.grave(DUKE, 0);
        d.activate(0, trap);
        finish(d, dead);
        assertEquals(ZoneType.FIELD_ZONE, zone(d, kingdom));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, dead).position());
        assertNotNull(zombie);
    }

    @Test
    void takeoverNeedsOnlyZombiesAndAnEmptyFieldZone() {
        RealDuel d = main();
        CardInstance trap = d.setCard(TAKEOVER, 0);
        d.deck(KINGDOM, 0);
        assertFalse(offered(d, 0, trap, "activate"), "aucun monstre face recto");
        d.monster(SORCERER, 0);
        assertTrue(offered(d, 0, trap, "activate"));
        d.monster(ELF, 0);
        assertFalse(offered(d, 0, trap, "activate"), "un non-Zombie");
    }

    @Test
    void dukeRevivesInDefenseThenDeclaresWhenSpecialSummoned() {
        RealDuel d = main();
        CardInstance mage = d.grave(SORCERER, 0), duke = d.hand(DUKE, 0), dead = d.grave(SHADOW, 0);
        d.activate(0, mage);
        d.settle();
        normal(d, 0, duke);
        fire(d, duke, dead);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, dead).position());

        RealDuel x = main();
        CardInstance two = x.hand(DUKE, 0), dude = x.monster(SORCERER, 0), card = x.deck("Mirror Force", 1);
        normal(x, 0, two, dude);
        x.settle();
        assertEquals(ZoneType.DECK, zone(x, card), "Invocation Normale : pas l'effet de type");
    }

    @Test
    void giantPays500InsteadOnceThenCallsAnArchfiendWhenDestroyedByAnEffect() {
        RealDuel d = main();
        CardInstance giant = d.monster(GIANT, 0), imp = d.hand(COMMANDER, 0), first = d.hand("Dark Hole", 0), second = d.hand("Dark Hole", 0);
        d.activate(0, first);
        d.passAll();
        d.ok(0, new Action.Select(List.of(giant.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, giant));
        assertEquals(7500, d.lp(0));
        d.activate(0, second);
        d.toTrigger(giant);
        fire(d, giant);
        finish(d, imp);
        assertEquals(ZoneType.GRAVEYARD, zone(d, giant), "une seule fois tant qu'elle reste face recto");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, imp));
    }

    @Test
    void giantMayDeclineToPay() {
        RealDuel d = main();
        CardInstance giant = d.monster(GIANT, 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.ok(0, new Action.Select(List.of()));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, giant));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void commanderFromHandDestroysAnArchfiendAndCannotAttackOncePerTurn() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance one = d.hand(COMMANDER, 0), two = d.hand(COMMANDER, 0);
        assertTrue(d.offer(0, one).isEmpty(), "aucune carte « Archfiend »");
        CardInstance giant = d.monster(GIANT, 0);
        procedure(d, 0, one);
        d.toTrigger(one);
        fire(d, one, giant);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, giant));
        assertFalse(tryProcedure(d, 0, two), "une fois par tour de cette façon");
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(one.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void commanderTributeSummonRevivesALevel6ArchfiendInDefense() {
        RealDuel d = main();
        CardInstance boss = d.hand(COMMANDER, 0), fodder = d.monster(ELF, 0), dead = d.grave(GIANT, 0);
        normal(d, 0, boss, fodder);
        fire(d, boss, dead);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, dead).position());
    }

    @Test
    void blueDustonBanishesARandomHandCardFaceDownUntilTheNextStandby() {
        RealDuel d = main();
        CardInstance duston = d.monster(DUSTON, 1), card = d.hand(SKULL, 1), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, duston));
        assertEquals(ZoneType.BANISHED, zone(d, card));
        assertFalse(now(d, card).isFaceUp(), "face verso");
        d.endTurn();
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, card));
    }

    @Test
    void blueDustonCannotBeTributed() {
        RealDuel d = main();
        CardInstance duston = d.monster(DUSTON, 0), big = d.hand(DUKE, 0);
        assertFalse(tryNormal(d, 0, big));
        assertNotNull(duston);
    }

    @Test
    void swordsEquipsFromTheGraveDestroysAtEndPhaseAndBlocksSpecialSummons() {
        RealDuel d = main();
        CardInstance swords = d.hand(SWORDS, 0), axe = d.grave(AXE, 0), elf = d.monster(ELF, 0), fork = d.hand(FORK, 0);
        d.hand(KNIFE, 0);
        d.activate(0, swords, elf, axe);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, axe));
        assertEquals(1900 + 1000, d.atk(elf));
        assertFalse(offered(d, 0, fork, "serve"), "pas d'Invocation Spéciale après");
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, axe));
        assertEquals(1900, d.atk(elf));
    }

    @Test
    void swordsNeedsAnEquipAndAMonsterThatFit() {
        RealDuel d = main();
        CardInstance swords = d.hand(SWORDS, 0);
        d.grave(AXE, 0);
        assertFalse(offered(d, 0, swords, "activate"), "aucun monstre");
    }

    @Test
    void chowChowChanNegatesANormalTrapAnsweringTheAttackOnAMonster() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance attacker = d.monster(ELF, 0), target = d.monster("Celtic Guardian", 1), mirror = d.setCard("Mirror Force", 1),
                chow = d.hand(CHOW, 0);
        attack(d, attacker, target);
        d.activate(1, mirror);
        d.activate(0, chow);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, chow));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mirror));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, attacker));
    }

    @Test
    void chowChowChanStaysOutOfDirectAttacks() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance attacker = d.monster(ELF, 0), mirror = d.setCard("Mirror Force", 1), chow = d.hand(CHOW, 0);
        attack(d, attacker, null);
        d.activate(1, mirror);
        assertFalse(offered(d, 0, chow, "bark"));
    }

    @Test
    void blueSiriusDrains2400WhenDestroyed() {
        RealDuel d = main();
        CardInstance sirius = d.monster(SIRIUS, 0), foe = d.monster(SKULL, 1), hole = d.hand("Raigeki", 1);
        d.endTurn();
        d.activate(1, hole);
        d.toTrigger(sirius);
        fire(d, sirius, foe);
        finish(d);
        assertEquals(100, d.atk(foe));
    }

    @Test
    void chainIgnitionOnlyWhenTheOpponentsOwnEffectDestroysTheirMonster() {
        RealDuel d = main();
        CardInstance ignition = field(d, IGNITION, 0), mine = d.monster(ELF, 0), theirs = d.monster(ELF, 1),
                prey = d.monster(SKULL, 1), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, ignition), "détruits par MON effet : rien");
        assertNotNull(mine);
        assertNotNull(theirs);
        assertNotNull(prey);

        RealDuel x = main();
        CardInstance spark = field(x, IGNITION, 0), victim = x.monster(ELF, 1), keep = x.setCard(BURST, 1), self = x.hand("Raigeki Break", 1),
                fodder = x.hand(SKULL, 1);
        x.endTurn();
        CardInstance trap = x.setCard("Torrential Tribute", 1);
        assertNotNull(trap);
        CardInstance hole2 = x.hand("Dark Hole", 1);
        x.activate(1, hole2);
        x.toTrigger(spark);
        fire(x, spark, keep);
        finish(x);
        assertEquals(ZoneType.GRAVEYARD, zone(x, keep));
        assertNotNull(victim);
    }

    @Test
    void burstRebirthPaysAndSetsTheMonsterFaceDown() {
        RealDuel d = main();
        CardInstance burst = d.setCard(BURST, 0), dead = d.grave(SKULL, 0);
        d.activate(0, burst, dead);
        d.settle();
        assertEquals(6000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dead));
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, dead).position());
    }

    @Test
    void xyzAndFusionMaterialRestrictions() {
        var shadow = RealDuel.card(SHADOW);
        var duke = RealDuel.card(DUKE);
        var bram = RealDuel.card(BRAM);
        assertTrue(MaterialRules.xyz(bram, List.of(shadow, duke)), "Xyz TÉNÈBRES permis");
        assertFalse(MaterialRules.xyz(bram, List.of(RealDuel.card(SKULL), duke)), "seulement des Zombie");
        var light = RealDuel.card("Number 61: Volcasaurus");
        assertFalse(MaterialRules.xyz(light, List.of(shadow, duke)), "Xyz non TÉNÈBRES interdit");
        assertTrue(MaterialRules.neverFusionMaterial(RealDuel.card(DUSTON)));
    }

    @Test
    void sorcererSearchesWhenDestroyedByBattleOrMilledByTheOpponent() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance mage = d.monster(SORCERER, 1), attacker = d.monster(SKULL, 0), found = d.deck(KINGDOM, 1);
        attack(d, attacker, mage);
        d.toTrigger(mage);
        fire(d, mage);
        finish(d, found);
        assertEquals(ZoneType.HAND, zone(d, found));

        RealDuel x = main();
        CardInstance grace = x.monster(GRACE, 0), milled = x.deck(SORCERER, 1), book = x.deck(KINGDOM, 1);
        x.activate(0, grace, "drain");
        option(x, 0);
        x.passAll();
        x.ok(1, new Action.Select(List.of(milled.uid)));
        x.toTrigger(milled);
        fire(x, milled);
        finish(x, book);
        assertEquals(ZoneType.HAND, zone(x, book));
    }

    @Test
    void sorcererOffersOnlyOneSummonWithoutTribute() {
        RealDuel d = main();
        CardInstance mage = d.grave(SORCERER, 0), duke = d.hand(DUKE, 0), shadow = d.hand(SHADOW, 0);
        d.activate(0, mage);
        d.settle();
        normal(d, 0, duke);
        finish(d);
        assertTrue(d.e.viewFor(0).markersOf(shadow.uid).stream().noneMatch(m -> m.key().equals(DuelView.Marker.NO_TRIBUTE)));
    }

    @Test
    void giantStaysDeadWhenDestroyedByBattle() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance giant = d.monster(GIANT, 1), big = d.monster("Blue-Eyes White Dragon", 0), imp = d.hand(COMMANDER, 1);
        attack(d, big, giant);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, giant));
        assertEquals(ZoneType.HAND, zone(d, imp));
        assertEquals(8000 - 600, d.lp(1), "aucun paiement au combat");
    }

    @Test
    void chainIgnitionAlsoAnswersADestroyedToken() {
        RealDuel d = main();
        CardInstance spark = field(d, IGNITION, 0), scape = d.hand("Scapegoat", 1), keep = d.setCard(BURST, 1);
        d.endTurn();
        d.activate(1, scape);
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.toTrigger(spark);
        fire(d, spark, keep);
        finish(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, keep));
    }

    @Test
    void aNegatedCommanderSummonStillUsesTheOncePerTurn() {
        RealDuel d = main();
        CardInstance one = d.hand(COMMANDER, 0), two = d.hand(COMMANDER, 0), judgment = d.setCard("Solemn Judgment", 1);
        d.monster(GIANT, 0);
        procedure(d, 0, one);
        d.activate(1, judgment);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, one));
        assertFalse(tryProcedure(d, 0, two));
    }
}
