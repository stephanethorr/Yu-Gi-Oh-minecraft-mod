package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot A (ANPR, SOVR, Ancien Dragon Féerique…) : un test par carte, cas limites compris. */
class AnprLotATest {
    private static CardInstance field(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.FIELD_ZONE, p, 0);
        c.setFaceUp(true);
        c.setTurnPlaced(0);
        return c;
    }

    private static void select(RealDuel d, CardInstance... cards) { pick(d, cards); }

    private static boolean onField(RealDuel d, CardInstance c) { return zone(d, c).isOnField(); }

    private static void refusedAttack(RealDuel d, CardInstance a, CardInstance t) {
        assertFalse(d.submit(d.e.state().turnPlayer(), new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid)).accepted());
    }

    // ------------------------------------------------------------------ Immortels

    @Test
    void immortalsNeedAFieldSpellAttackDirectlyAndCannotBeAttacked() {
        RealDuel d = turn(3);
        field(d, "Umi", 1);
        CardInstance god = d.monster("Earthbound Immortal Cusillu", 0);
        d.monster("Summoned Skull", 1);
        d.toBattle(3);
        attack(d, god, null);
        d.settle();
        assertEquals(8000 - 2800, d.lp(1));
    }

    @Test
    void immortalWithoutFieldSpellIsDestroyed() {
        RealDuel d = turn(3);
        CardInstance god = d.hand("Earthbound Immortal Chacu Challhua", 0);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0);
        normal(d, 0, god, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, god));
    }

    @Test
    void immortalsCannotBeChosenAsAttackTargets() {
        RealDuel d = turn(2);
        field(d, "Umi", 0);
        CardInstance god = d.monster("Earthbound Immortal Cusillu", 0), big = d.monster("Judgment Dragon", 1);
        d.monster("Beaver Warrior", 0);
        d.toBattle(2);
        refusedAttack(d, big, god);
    }

    @Test
    void cusilluSacrificeIsOptional() {
        for (boolean accept : new boolean[]{true, false}) {
            RealDuel d = turn(3);
            field(d, "Umi", 0);
            CardInstance god = d.monster("Earthbound Immortal Cusillu", 0), fodder = d.monster("Kuriboh", 0);
            CardInstance foe = d.monster("Judgment Dragon", 1);
            d.toBattle(3);
            attack(d, god, foe);
            d.passAll();
            var s = (PendingDecision.SelectCards) d.decision();
            assertEquals("ygocraft.select.tribute_instead", s.promptKey());
            d.ok(0, new Action.Select(accept ? List.of(fodder.uid) : List.of()));
            d.settle();
            if (accept) {
                assertEquals(ZoneType.MONSTER_ZONE, zone(d, god));
                assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
                assertEquals((8000 + 1) / 2, d.lp(1));
            } else {
                assertEquals(ZoneType.GRAVEYARD, zone(d, god));
                assertEquals(ZoneType.MONSTER_ZONE, zone(d, fodder));
                assertEquals(8000, d.lp(1));
            }
            assertEquals(8000 - 200, d.lp(0), "les dommages de combat restent");
        }
    }

    @Test
    void chacuBurnsHalfItsDefAndCannotAttackThatTurn() {
        RealDuel d = turn(3);
        field(d, "Umi", 0);
        CardInstance god = d.monster("Earthbound Immortal Chacu Challhua", 0);
        int def = d.e.effectiveDef(god);
        d.activate(0, god);
        d.settle();
        assertEquals(8000 - def / 2, d.lp(1));
        assertFalse(d.canUse(0, god), "une fois par tour");
        d.toBattle(3);
        refusedAttack(d, god, null);
        d.advanceTo(5, Phase.MAIN1);
        d.toBattle(5);
        attack(d, god, null);
        d.settle();
        d.advanceTo(5, Phase.MAIN2);
        assertFalse(d.canUse(0, god), "a déjà attaqué");
    }

    @Test
    void chacuInDefenseStopsOnlyTheOpponentsBattlePhase() {
        RealDuel d = turn(2);
        field(d, "Umi", 0);
        CardInstance god = d.monster("Earthbound Immortal Chacu Challhua", 0, DEF);
        d.monster("Summoned Skull", 1);
        d.ok(1, new Action.NextPhase());
        d.passAll();
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);                                        // mon propre tour reste libre
        assertEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void revivalMonsterCannotAttackThisTurnThenNeverDealsBattleDamage() {
        RealDuel d = turn(3);
        field(d, "Umi", 0);
        CardInstance god = d.grave("Earthbound Immortal Cusillu", 0), trap = d.setCard("Revival of the Immortals", 0);
        d.activate(0, trap, god);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, god));
        d.toBattle(3);
        refusedAttack(d, god, null);
        d.advanceTo(5, Phase.MAIN1);
        d.toBattle(5);
        attack(d, god, null);
        d.settle();
        assertEquals(8000, d.lp(1), "aucun dommage de combat des attaques avec lui");
    }

    @Test
    void revivalRefusedWhileAnImmortalIsAlreadyThere() {
        RealDuel d = turn(3);
        field(d, "Umi", 0);
        d.monster("Earthbound Immortal Cusillu", 0);
        CardInstance trap = d.setCard("Revival of the Immortals", 0);
        d.grave("Earthbound Immortal Uru", 0);
        assertFalse(d.canUse(0, trap));
    }

    @Test
    void wiraqochaShufflesCardsAndDiscardsFromTheOpponent() {
        RealDuel d = turn(3);
        field(d, "Umi", 1);
        emptyHand(d, 1);
        d.hand("Kuriboh", 1);
        d.hand("Kuriboh", 1);
        CardInstance god = d.hand("Earthbound Immortal Wiraqocha Rasca", 0);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0);
        CardInstance x = d.setCard("Dark Hole", 0), y = d.setCard("Raigeki", 0), z = d.setCard("Umi", 0);
        normal(d, 0, god, a, b);
        d.toTrigger(god);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(2, t.trigger().maxTargets() == 0 ? 0 : 2);
        assertFalse(d.submit(0, new Action.Activate(god.uid, "storm", List.of(x.uid, y.uid, z.uid))).accepted(), "3 cartes pour 2 en main adverse");
        d.ok(0, new Action.Activate(god.uid, "storm", List.of(x.uid, y.uid)));
        d.settle();
        assertEquals(0, d.handSize(1));
        assertEquals(2, d.graveSize(1));
        assertEquals(100 + 2000, d.atk(god));
        assertEquals(1, d.e.state().player(0).spellTraps().size());
    }

    @Test
    void ccarayhuaDestroyedByACardEffectWipesTheField() {
        RealDuel d = turn(3);
        field(d, "Umi", 1);
        CardInstance god = d.monster("Earthbound Immortal Ccarayhua", 0), mine = d.monster("Beaver Warrior", 0);
        CardInstance other = d.monster("Summoned Skull", 1), set = d.setCard("Raigeki", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, god));
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertNull(d.e.state().player(1).fieldZone());
    }

    @Test
    void ccarayhuaDestroyedByItsOwnRuleDoesNotWipe() {
        RealDuel d = turn(3);
        CardInstance umi = field(d, "Umi", 1);
        CardInstance god = d.monster("Earthbound Immortal Ccarayhua", 0);
        CardInstance set = d.setCard("Raigeki", 1);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), umi);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, god));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, set));
    }

    @Test
    void uruStealsAMonsterUntilTheEndPhase() {
        RealDuel d = turn(3);
        field(d, "Umi", 0);
        CardInstance god = d.monster("Earthbound Immortal Uru", 0), fodder = d.monster("Kuriboh", 0), foe = d.monster("Summoned Skull", 1);
        d.activate(0, god, foe);
        select(d, fodder);
        d.settle();
        assertEquals(0, now(d, foe).controller());
        assertEquals(ZoneType.GRAVEYARD, zone(d, fodder));
        assertFalse(d.canUse(0, god), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, now(d, foe).controller());
    }

    @Test
    void uruNeedsAnotherMonsterToTribute() {
        RealDuel d = turn(3);
        field(d, "Umi", 0);
        CardInstance god = d.monster("Earthbound Immortal Uru", 0);
        d.monster("Summoned Skull", 1);
        assertFalse(d.canUse(0, god));
    }

    // ------------------------------------------------------------------ Magies / Pièges des Immortels

    @Test
    void whirlwindNeedsAnImmortalAndSweepsOnlyTheOpponent() {
        RealDuel d = turn(3);
        CardInstance umi = field(d, "Umi", 1);
        CardInstance wind = d.hand("Earthbound Whirlwind", 0), mine = d.setCard("Raigeki", 0), theirs = d.setCard("Dark Hole", 1);
        assertFalse(d.canUse(0, wind));
        d.monster("Earthbound Immortal Uru", 0);
        d.activate(0, wind);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.GRAVEYARD, zone(d, umi));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
    }

    @Test
    void waveNegatesOnlyTheOpponentsCardsWithAnImmortal() {
        for (boolean immortal : new boolean[]{true, false}) {
            RealDuel d = turn(2);
            field(d, "Umi", 0);
            if (immortal) d.monster("Earthbound Immortal Uru", 0);
            CardInstance wave = d.setCard("Earthbound Wave", 0), mine = d.monster("Beaver Warrior", 0), hole = d.hand("Dark Hole", 1);
            d.activate(1, hole);
            assertEquals(immortal, d.canUse(0, wave));
            if (immortal) {
                d.activate(0, wave);
                d.settle();
                assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
                assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
            }
        }
    }

    @Test
    void roarDestroysAWeakerAttackerAndBurnsHalfItsAtk() {
        RealDuel d = turn(2);
        field(d, "Umi", 0);
        d.monster("Earthbound Immortal Uru", 0);
        CardInstance roar = d.setCard("Roar of the Earthbound Immortal", 0);
        roar.setFaceUp(true);
        CardInstance mine = d.monster("Beaver Warrior", 0), foe = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, foe, mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(8000 - 1250, d.lp(1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
    }

    @Test
    void roarActivatedFromFaceDownStrikesAtOnce() {
        RealDuel d = turn(2);
        field(d, "Umi", 0);
        d.monster("Earthbound Immortal Uru", 0);
        CardInstance roar = d.setCard("Roar of the Earthbound Immortal", 0);
        CardInstance mine = d.monster("Beaver Warrior", 0), foe = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, foe, mine);
        d.untilOffered(0, roar);
        d.activate(0, roar, "activate_roar", foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(8000 - 1250, d.lp(1));
    }

    @Test
    void roarNeedsAStrongerImmortal() {
        RealDuel d = turn(2);
        field(d, "Umi", 0);
        CardInstance roar = d.setCard("Roar of the Earthbound Immortal", 0);
        roar.setFaceUp(true);
        d.monster("Earthbound Immortal Uru", 0);
        CardInstance mine = d.monster("Beaver Warrior", 0), foe = d.monster("Judgment Dragon", 1);
        foe.addStatModifier(1000, 0);
        d.toBattle(2);
        attack(d, foe, mine);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    @Test
    void immortalRevivalTakesBackAGodAndAFieldSpell() {
        RealDuel d = turn(3);
        CardInstance spell = d.hand("Earthbound Immortal Revival", 0), cost = d.hand("Kuriboh", 0);
        CardInstance god = d.grave("Earthbound Immortal Uru", 0), umi = d.grave("Umi", 0);
        d.activate(0, spell);
        select(d, cost);
        d.passAll();
        select(d, god, umi);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, god));
        assertEquals(ZoneType.HAND, zone(d, umi));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
    }

    @Test
    void immortalRevivalNeedsBothInTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance spell = d.hand("Earthbound Immortal Revival", 0);
        d.grave("Earthbound Immortal Uru", 0);
        assertFalse(d.canUse(0, spell));
    }

    // ------------------------------------------------------------------ Ancien Dragon Féerique

    @Test
    void ancientFairyDragonSummonsAndSkipsBattle() {
        RealDuel d = turn(3);
        CardInstance dragon = d.monster("Ancient Fairy Dragon", 0);
        emptyHand(d, 0);
        CardInstance little = d.hand("Kuriboh", 0);
        d.activate(0, dragon, "call");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, little));
        d.hand("Kuriboh", 0);
        assertFalse(d.offer(0, dragon, "call").isPresent(), "une fois par tour");
        d.ok(0, new Action.NextPhase());
        d.passAll();
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void ancientFairyDragonSwapsFieldSpells() {
        RealDuel d = turn(3);
        CardInstance dragon = d.monster("Ancient Fairy Dragon", 0), umi = field(d, "Umi", 1);
        CardInstance same = onDeck(d, "Umi", 0), forest = onDeck(d, "Ancient Forest", 0);
        d.activate(0, dragon, "cleanse");
        d.passAll();
        var s = (PendingDecision.SelectCards) d.decision();
        assertEquals(List.of(forest.uid), s.candidates(), "nom différent de la carte détruite");
        d.ok(0, new Action.Select(List.of(forest.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, umi));
        assertEquals(9000, d.lp(0));
        assertEquals(ZoneType.HAND, zone(d, forest));
        assertFalse(d.offer(0, dragon, "cleanse").isPresent());
    }

    @Test
    void ancientFairyDragonNeedsAFieldSpellToDestroyAndAddingIsOptional() {
        RealDuel d = turn(3);
        CardInstance dragon = d.monster("Ancient Fairy Dragon", 0);
        assertFalse(d.offer(0, dragon, "cleanse").isPresent());
        field(d, "Umi", 0);
        CardInstance forest = onDeck(d, "Ancient Forest", 0);
        d.activate(0, dragon, "cleanse");
        d.passAll();
        d.ok(0, new Action.Select(List.of()));
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, forest));
        assertEquals(9000, d.lp(0));
    }

    // ------------------------------------------------------------------ Autres monstres

    @Test
    void aquabizarreRecyclesAFieldSpell() {
        RealDuel d = turn(3);
        CardInstance fish = d.monster("Divine Dragon Aquabizarre", 0);
        CardInstance umi = d.grave("Umi", 0);
        assertFalse(d.canUse(0, fish), "aucun autre monstre EAU");
        CardInstance water = d.monster("Penguin Soldier", 0);
        d.activate(0, fish, umi);
        select(d, water);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, water));
        assertEquals("Umi", d.e.state().player(0).deck().getFirst().data.name());
        assertFalse(d.canUse(0, fish));
    }

    @Test
    void minefieldrillerRecoversAFieldSpellWhenItLeaves() {
        RealDuel d = turn(3);
        CardInstance drill = d.monster("Minefieldriller", 0), umi = d.grave("Umi", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        fire(d, drill, umi);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, umi));
    }

    @Test
    void minefieldrillerDoesNothingWhenFaceDownOrStolen() {
        for (int stolen = 0; stolen < 2; stolen++) {
            RealDuel d = turn(3);
            CardInstance drill = d.monster("Minefieldriller", 0, stolen == 0 ? DOWN : ATK);
            d.grave("Umi", 0);
            d.grave("Umi", 1);
            if (stolen == 1) {                                      // contrôlée par l'adversaire : plus « en sa possession »
                d.e.state().moveCard(drill, ZoneType.MONSTER_ZONE, 1, d.e.state().player(1).freeMonsterZone());
            }
            d.activate(0, d.hand("Dark Hole", 0));
            d.passAll();
            assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
        }
    }

    @Test
    void wiraqochaNeedsACardInTheOpponentsHandAndNormalSummon() {
        RealDuel d = turn(3);
        field(d, "Umi", 1);
        emptyHand(d, 1);
        CardInstance god = d.hand("Earthbound Immortal Wiraqocha Rasca", 0);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0);
        normal(d, 0, god, a, b);
        d.passAll();
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
        assertEquals(100, d.atk(god));
    }

    @Test
    void futureVisionsAlsoTakesTributeSummonsOfTheOpponent() {
        RealDuel d = turn(2);
        field(d, "Future Visions", 0);
        CardInstance k = d.hand("Summoned Skull", 1), fodder = d.monster("Beaver Warrior", 1);
        normal(d, 1, k, fodder);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, k));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, k), "Standby du joueur qui le contrôlait, pas la mienne");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k));
        assertEquals(1, now(d, k).controller());
    }

    @Test
    void aegisAlsoStopsBattleDestructionThisTurn() {
        RealDuel d = turn(2);
        CardInstance aegis = d.setCard("Aegis of the Ocean Dragon Lord", 0), penguin = d.monster("Penguin Soldier", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, skull, penguin);
        d.untilOffered(0, aegis);
        d.activate(0, aegis);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, penguin));
        assertEquals(8000 - 1750, d.lp(0), "les dommages restent");
    }

    @Test
    void clearWorldWindAlsoTaxesSetSpellsButNotTrapsNorTheOtherPlayer() {
        RealDuel d = turn(3);
        field(d, "Clear World", 0);
        d.monster("Lifeforce Harmonizer", 0);
        CardInstance mst = d.setCard("Mystical Space Typhoon", 0), jar = d.setCard("Jar of Greed", 0), theirs = d.setCard("Raigeki", 1);
        d.activate(0, jar);
        d.settle();
        assertEquals(8000, d.lp(0));
        d.activate(0, mst, theirs);
        d.settle();
        assertEquals(7500, d.lp(0));
        d.advanceTo(4, Phase.MAIN1);
    }

    @Test
    void geneticWomanPaysToRecoverABanishedPsychic() {
        RealDuel d = turn(3);
        CardInstance woman = d.monster("Genetic Woman", 0), snail = d.grave("Psychic Snail", 0);
        d.e.state().moveCard(snail, ZoneType.BANISHED, 0, -1);
        snail.setFaceUp(true);
        d.activate(0, woman, snail);
        d.settle();
        assertEquals(7000, d.lp(0));
        assertEquals(ZoneType.HAND, zone(d, snail));
        assertFalse(d.canUse(0, woman));
    }

    @Test
    void rinyanRecyclesALightswornAndDraws() {
        RealDuel d = turn(3);
        CardInstance rinyan = d.hand("Rinyan, Lightsworn Rogue", 0), sworn = d.grave("Lumina, Lightsworn Summoner", 0);
        d.ok(0, new Action.SetMonster(rinyan.uid, List.of()));
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        int hand = d.handSize(0);
        d.ok(0, new Action.FlipSummon(rinyan.uid));
        d.toTrigger(rinyan);
        d.ok(0, new Action.Activate(rinyan.uid, "flip", List.of(sworn.uid)));
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
        assertTrue(d.e.state().player(0).graveyard().isEmpty());
    }

    @Test
    void regulusReturnsAFieldSpellToTheDeck() {
        RealDuel d = turn(3);
        CardInstance lion = d.monster("Regulus", 0), umi = d.grave("Umi", 0);
        d.activate(0, lion, umi);
        d.settle();
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Umi")));
        d.grave("Umi", 0);
        assertFalse(d.canUse(0, lion));
    }

    // ------------------------------------------------------------------ Magies de Terrain

    @Test
    void ancientForestWakesDefendersWithoutFlipAndKillsAttackers() {
        RealDuel d = turn(3);
        CardInstance bug = d.monster("Man-Eater Bug", 1, DOWN), wall = d.monster("Mystical Elf", 0, DEF);
        d.activate(0, d.hand("Ancient Forest", 0));
        d.settle();
        assertEquals(ATK, now(d, bug).position());
        assertEquals(ATK, now(d, wall).position());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wall), "pas d'effet Flip");
        CardInstance a = d.monster("Summoned Skull", 0);
        d.toBattle(3);
        attack(d, a, bug);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a), "pas avant la fin de la Battle Phase");
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
    }

    @Test
    void ancientForestGoneBeforeTheEndOfBattleSparesTheAttacker() {
        RealDuel d = turn(3);
        CardInstance forest = field(d, "Ancient Forest", 0), a = d.monster("Summoned Skull", 0), mst = d.setCard("Mystical Space Typhoon", 0);
        d.toBattle(3);
        attack(d, a, null);
        d.settle();
        d.activate(0, mst, forest);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
    }

    @Test
    void futureVisionsBanishesANormalSummonUntilItsControllersStandby() {
        RealDuel d = turn(3);
        field(d, "Future Visions", 1);
        CardInstance k = d.hand("Beaver Warrior", 0);
        normal(d, 0, k);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, k));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, k), "pas à la Standby adverse");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k));
        assertEquals(ATK, now(d, k).position());
        assertEquals(0, now(d, k).controller());
    }

    @Test
    void futureVisionsIgnoresSetMonsters() {
        RealDuel d = turn(3);
        field(d, "Future Visions", 0);
        CardInstance k = d.hand("Beaver Warrior", 0);
        d.ok(0, new Action.SetMonster(k.uid, List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, k));
    }

    @Test
    void brainResearchLabAllowsASecondPsychicSummonAndCountsIt() {
        for (boolean psychicFirst : new boolean[]{true, false}) {
            RealDuel d = turn(3);
            CardInstance lab = d.hand("Brain Research Lab", 0);
            d.activate(0, lab);
            d.settle();
            CardInstance psy = d.hand("Krebons", 0), other = d.hand("Beaver Warrior", 0), psy2 = d.hand("Krebons", 0);
            normal(d, 0, psychicFirst ? psy : other);
            d.settle();
            normal(d, 0, psychicFirst ? other : psy);
            d.settle();
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, psy));
            assertFalse(tryNormal(d, 0, psy2), "une seule fois par tour");
            CardInstance l = now(d, lab);
            d.activate(0, d.hand("Mystical Space Typhoon", 0), l);
            d.settle();
            assertEquals(7000, d.lp(0), "1 Compteur = 1000 dommages au contrôleur");
        }
    }

    @Test
    void brainResearchLabRefusesASecondNonPsychicSummon() {
        RealDuel d = turn(3);
        field(d, "Brain Research Lab", 0);
        CardInstance a = d.hand("Beaver Warrior", 0), b = d.hand("Kuriboh", 0);
        normal(d, 0, a);
        d.settle();
        assertFalse(tryNormal(d, 0, b));
    }

    @Test
    void brainResearchLabCounterReplacesLpCost() {
        for (boolean useCounter : new boolean[]{true, false}) {
            RealDuel d = turn(3);
            CardInstance lab = field(d, "Brain Research Lab", 0);
            CardInstance woman = d.monster("Genetic Woman", 0), snail = d.grave("Psychic Snail", 0);
            d.e.state().moveCard(snail, ZoneType.BANISHED, 0, -1);
            snail.setFaceUp(true);
            d.activate(0, woman, snail);
            option(d, useCounter ? 0 : 1);
            d.settle();
            assertEquals(useCounter ? 8000 : 7000, d.lp(0));
            assertEquals(ZoneType.HAND, zone(d, snail));
            d.activate(0, d.hand("Mystical Space Typhoon", 0), lab);
            d.settle();
            assertEquals(7000, d.lp(0), "compteur : 1000 au départ du labo ; sinon payés");
        }
    }

    @Test
    void brainResearchLabLetsABrokePlayerUseTheCounterOnly() {
        RealDuel d = turn(3);
        field(d, "Brain Research Lab", 0);
        CardInstance woman = d.monster("Genetic Woman", 0), snail = d.grave("Psychic Snail", 0);
        d.e.state().moveCard(snail, ZoneType.BANISHED, 0, -1);
        snail.setFaceUp(true);
        d.e.state().setLifePoints(0, 500);
        assertTrue(d.canUse(0, woman));
        d.activate(0, woman, snail);
        assertFalse(d.submit(0, new Action.Select(List.of(1))).accepted(), "pas assez de LP pour payer");
        d.activate(0, woman, snail);
        option(d, 0);
        d.settle();
        assertEquals(500, d.lp(0));
    }

    @Test
    void pseudoSpaceBecomesTheBanishedFieldSpellUntilTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance pseudo = field(d, "Pseudo Space", 0), umi = d.grave("Umi", 0), penguin = d.monster("Penguin Soldier", 0);
        int base = d.atk(penguin);
        d.activate(0, pseudo);
        select(d, umi);
        d.settle();
        assertEquals("Umi", now(d, pseudo).data.name());
        assertEquals(base + 200, d.atk(penguin));
        assertEquals(ZoneType.BANISHED, zone(d, umi));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals("Pseudo Space", now(d, pseudo).data.name());
        assertEquals(base, d.atk(penguin));
    }

    @Test
    void spiderWebPinsAttackersInDefense() {
        RealDuel d = turn(3);
        field(d, "Spider Web", 1);
        CardInstance a = d.monster("Summoned Skull", 0), b = d.monster("Mystical Elf", 1);
        d.toBattle(3);
        attack(d, a, b);
        d.settle();
        assertEquals(DEF, now(d, a).position());
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.ChangePosition(a.uid)).accepted(), "jusqu'à la End Phase de son prochain tour");
        d.advanceTo(7, Phase.MAIN1);
        d.ok(0, new Action.ChangePosition(a.uid));
    }

    @Test
    void spiderWebReleasesWhenItLeaves() {
        RealDuel d = turn(3);
        CardInstance web = field(d, "Spider Web", 1), a = d.monster("Summoned Skull", 0);
        d.toBattle(3);
        attack(d, a, null);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), web);
        d.settle();
        d.ok(0, new Action.ChangePosition(a.uid));
    }

    @Test
    void savageColosseumPaysAttackersForcesThemAndCullsIdlers() {
        RealDuel d = turn(3);
        field(d, "Savage Colosseum", 0);
        CardInstance a = d.monster("Summoned Skull", 0), idle = d.monster("Beaver Warrior", 0, DEF), lazy = d.monster("Kuriboh", 1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.NextPhase()).accepted() && d.e.state().phase() != Phase.BATTLE, "doit attaquer");
        if (d.e.state().phase() == Phase.BATTLE && d.decision() instanceof PendingDecision.OpenGameState) attack(d, a, lazy);
        d.settle();
        assertEquals(8300, d.lp(0));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, idle), "en Défense : épargné");
    }

    @Test
    void savageColosseumDestroysAttackPositionMonstersThatDidNotAttack() {
        RealDuel d = turn(1);                                   // pas de Battle Phase au premier tour
        field(d, "Savage Colosseum", 0);
        CardInstance idle = d.monster("Summoned Skull", 0), theirs = d.monster("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, idle));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, theirs), "seuls les monstres du joueur du tour");
    }

    @Test
    void clearWorldChargesUpkeepOrDiesAndAppliesAttributes() {
        for (int choice = 0; choice < 2; choice++) {
            RealDuel d = turn(3);
            CardInstance world = field(d, "Clear World", 0);
            for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.SelectCards); i++)
                if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
                else if (d.decision() instanceof PendingDecision.PlaceTrigger t)
                    d.ok(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
                else d.ok(0, new Action.NextPhase());
            option(d, choice);
            d.settle();
            assertEquals(choice == 0 ? 7500 : 8000, d.lp(0));
            assertEquals(choice == 0 ? ZoneType.FIELD_ZONE : ZoneType.GRAVEYARD, zone(d, world));
        }
    }

    @Test
    void clearWorldLightRevealsHandsAndDarkStopsAttacks() {
        RealDuel d = turn(3);
        field(d, "Clear World", 1);
        d.monster("Mystical Elf", 1);
        CardInstance shown = d.hand("Kuriboh", 1);
        assertTrue(d.e.viewFor(0).cards().stream().anyMatch(c -> c.uid() == shown.uid && !c.hidden()), "LUMIÈRE : main révélée");
        CardInstance skull = d.monster("Summoned Skull", 0);
        d.toBattle(3);
        attack(d, skull, d.e.state().player(1).monsters().getFirst());
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        d.monster("Kuriboh", 0);
        d.toBattle(5);
        refusedAttack(d, skull, null);
    }

    @Test
    void clearWorldEarthDestroysADefenderAtStandby() {
        RealDuel d = turn(2);
        field(d, "Clear World", 1);
        CardInstance rock = d.monster("Beaver Warrior", 0, DEF);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, rock));
    }

    @Test
    void clearWorldWaterDiscardsAndFireBurnsAtTheEndPhaseOfTheirController() {
        RealDuel d = turn(2);
        field(d, "Clear World", 0);
        d.monster("Penguin Soldier", 1);
        d.monster("Flame Swordsman", 1);
        d.hand("Kuriboh", 1);
        int hand = d.handSize(1);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(hand - 1, d.handSize(1));
        assertEquals(7000, d.lp(1));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void clearWorldWindTaxesSpells() {
        RealDuel d = turn(3);
        field(d, "Clear World", 1);
        d.monster("Lifeforce Harmonizer", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.e.state().setLifePoints(0, 500);
        assertFalse(d.canUse(0, hole), "500 LP : impossible de payer");
        d.e.state().setLifePoints(0, 2000);
        d.activate(0, hole);
        d.settle();
        assertEquals(1500, d.lp(0));
    }

    // ------------------------------------------------------------------ Autres Magies / Pièges

    @Test
    void aegisProtectsSmallWaterMonstersUntilTheEndPhase() {
        RealDuel d = turn(3);
        CardInstance aegis = d.setCard("Aegis of the Ocean Dragon Lord", 0), penguin = d.monster("Penguin Soldier", 0), big = d.monster("Divine Dragon Aquabizarre", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.activate(0, aegis);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, penguin));
        assertEquals(ZoneType.GRAVEYARD, zone(d, big), "Niveau 5");
        d.toBattle(3);
        d.advanceTo(4, Phase.MAIN1);
        d.monster("Summoned Skull", 1);
        d.toBattle(4);
        attack(d, d.e.state().player(1).monsters().getFirst(), penguin);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, penguin), "le tour est fini");
    }

    @Test
    void rekindlingBringsAllTwoHundredDefFireMonstersThenBanishes() {
        RealDuel d = turn(3);
        CardInstance a = d.grave("Fox Fire", 0), b = d.grave("Raging Flame Sprite", 0), no = d.grave("UFO Turtle", 0);
        d.activate(0, d.hand("Rekindling", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(ZoneType.GRAVEYARD, zone(d, no));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
    }

    @Test
    void psychicSoulTributesForLifePoints() {
        RealDuel d = turn(3);
        CardInstance soul = d.setCard("Psychic Soul", 0);
        assertFalse(d.canUse(0, soul));
        CardInstance snail = d.monster("Psychic Snail", 0);
        d.activate(0, soul);
        select(d, snail);
        d.settle();
        assertEquals(8000 + 1200, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, snail));
    }

    @Test
    void ancientLeafNeedsNineThousandLp() {
        RealDuel d = turn(3);
        CardInstance leaf = d.hand("Ancient Leaf", 0);
        assertFalse(d.canUse(0, leaf));
        d.e.state().setLifePoints(0, 9000);
        int hand = d.handSize(0);
        d.activate(0, leaf);
        d.settle();
        assertEquals(7000, d.lp(0));
        assertEquals(hand - 1 + 2, d.handSize(0));
    }

    @Test
    void shinePalaceEquipsOnlyLight() {
        RealDuel d = turn(3);
        CardInstance palace = d.hand("Shine Palace", 0), dark = d.monster("Summoned Skull", 0), light = d.monster("Mystical Elf", 0);
        var offer = d.offer(0, palace).orElseThrow();
        assertFalse(offer.targetCandidates().contains(dark.uid));
        d.activate(0, palace, light);
        d.settle();
        assertEquals(800 + 700, d.atk(light));
    }

    /** Duels au hasard avec les cartes du lot et ce qui les déclenche. */
    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Earthbound Immortal Cusillu", "Earthbound Immortal Chacu Challhua", "Earthbound Immortal Wiraqocha Rasca",
                "Earthbound Immortal Ccarayhua", "Earthbound Immortal Uru", "Revival of the Immortals", "Earthbound Whirlwind", "Earthbound Wave",
                "Roar of the Earthbound Immortal", "Earthbound Immortal Revival", "Ancient Fairy Dragon", "Divine Dragon Aquabizarre",
                "Minefieldriller", "Ancient Forest", "Future Visions", "Brain Research Lab", "Pseudo Space", "Regulus", "Spider Web",
                "Savage Colosseum", "Clear World", "Genetic Woman", "Rinyan, Lightsworn Rogue", "Aegis of the Ocean Dragon Lord", "Rekindling",
                "Psychic Soul", "Ancient Leaf", "Shine Palace", "Krebons", "Psychic Snail", "Umi", "Mystical Space Typhoon", "Dark Hole",
                "Fox Fire", "Penguin Soldier", "Beaver Warrior", "Lumina, Lightsworn Summoner", "Kuriboh"};
        for (int series = 0; series < 2; series++) {
            FocusFuzzTest.run(120, 810_001 + series * 1000, rng -> {
                List<Long> ids = new ArrayList<>();
                while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
                return new DuelDeck(ids, List.of(RealDuel.card("Ancient Fairy Dragon").id()));
            });
        }
    }
}
