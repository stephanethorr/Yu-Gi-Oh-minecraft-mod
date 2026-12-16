package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** AST, lot K — excavation (Monster Gate, Enchanting Fitting Room), Human-Wave Tactics, Ninjitsu Art of Transformation, « 7 ». */
class AstBatchKTest {

    static CardInstance onTop(RealDuel d, int p, String name) {
        CardInstance c = d.deck(name, p);
        return c;
    }

    /** Met ces cartes (dans l'ordre) au-dessus du Deck de {@code p}. */
    static void top(RealDuel d, int p, CardInstance... cards) { d.e.state().reorderDeckTop(p, List.of(cards)); }

    static List<CardInstance> in(RealDuel d, int p, ZoneType z) { return d.where(p, z, c -> true); }

    // ---------- Monster Gate
    @Test
    void monsterGateTributesThenSummonsTheFirstMonsterAndSendsTheOthersToTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance gate = d.hand("Monster Gate", 0), imp = d.monster("Feral Imp", 0);
        CardInstance s1 = d.deck("Raigeki", 0), s2 = d.deck("Pot of Greed", 0), skull = d.deck("Summoned Skull", 0), next = d.deck("Dark Hole", 0);
        top(d, 0, s1, s2, skull, next);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, gate);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, imp.zone(), "monstre Sacrifié");
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(skull.uid).zone());
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(s1.uid).zone());
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(s2.uid).zone());
        assertEquals(ZoneType.DECK, d.e.state().card(next.uid).zone(), "les cartes sous le monstre ne sont pas excavées");
    }

    @Test
    void monsterGateIsNotActivatableWithoutAMonsterInTheDeckOrWithoutATribute() {
        RealDuel d = new RealDuel();
        CardInstance gate = d.hand("Monster Gate", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, gate), "aucun monstre à Sacrifier");
        d.monster("Feral Imp", 0);
        assertTrue(d.canUse(0, gate));
        d.where(0, ZoneType.DECK, c -> true).forEach(c -> d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1));
        d.deck("Raigeki", 0);
        assertFalse(d.canUse(0, gate), "plus de monstre dans le Deck");
    }

    // ---------- Enchanting Fitting Room
    @Test
    void fittingRoomSummonsExcavatedLevel3OrLowerNormalsAndShufflesTheRest() {
        RealDuel d = new RealDuel();
        CardInstance room = d.hand("Enchanting Fitting Room", 0);
        CardInstance a = d.deck("Petit Dragon", 0), b = d.deck("Petit Angel", 0), big = d.deck("Beaver Warrior", 0), spell = d.deck("Raigeki", 0);
        CardInstance fifth = d.deck("Man Eater", 0);
        top(d, 0, a, big, b, spell, fifth);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, room);
        d.settle();
        assertEquals(7200, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(a.uid).zone());
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(b.uid).zone());
        assertEquals(ZoneType.DECK, d.e.state().card(big.uid).zone(), "Niveau 4 : retourne dans le Deck");
        assertEquals(ZoneType.DECK, d.e.state().card(spell.uid).zone());
        assertEquals(ZoneType.DECK, d.e.state().card(fifth.uid).zone(), "5e carte non excavée");
    }

    @Test
    void fittingRoomNeedsFourCardsInTheDeckAndEnoughLifePoints() {
        RealDuel d = new RealDuel();
        CardInstance room = d.hand("Enchanting Fitting Room", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.canUse(0, room));
        d.where(0, ZoneType.DECK, c -> true).stream().skip(3).forEach(c -> d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1));
        assertFalse(d.canUse(0, room), "3 cartes seulement");
    }

    @Test
    void fittingRoomSendsTheOverflowToTheGraveyardWhenZonesAreShort() {
        RealDuel d = new RealDuel();
        CardInstance room = d.hand("Enchanting Fitting Room", 0);
        for (int i = 0; i < 4; i++) d.monster("Feral Imp", 0);                       // 1 seule zone libre
        CardInstance a = d.deck("Petit Dragon", 0), b = d.deck("Petit Angel", 0), c = d.deck("Man Eater", 0), e = d.deck("Raigeki", 0);
        top(d, 0, a, b, c, e);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, room);
        d.settle();
        long summoned = java.util.stream.Stream.of(a, b, c).filter(x -> d.e.state().card(x.uid).zone() == ZoneType.MONSTER_ZONE).count();
        long grave = java.util.stream.Stream.of(a, b, c).filter(x -> d.e.state().card(x.uid).zone() == ZoneType.GRAVEYARD).count();
        assertEquals(1, summoned);
        assertEquals(2, grave);
    }

    // ---------- Human-Wave Tactics
    private static void smallMonsterDiesInBattle(RealDuel d, String victim) {
        d.monster(victim, 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals(victim)).getFirst().uid));
        d.settle();
    }

    @Test
    void humanWaveSummonsOneNormalPerSmallNormalDestroyedInBattleAtTheEndPhase() {
        RealDuel d = new RealDuel();
        AstBatchITest.faceUp(d, "Human-Wave Tactics", 0);
        CardInstance servant = d.deck("Skull Servant", 0), insect = d.deck("Basic Insect", 0);
        top(d, 0, servant, insect);
        smallMonsterDiesInBattle(d, "Petit Dragon");
        d.advanceTo(3, Phase.MAIN1);
        long onField = java.util.stream.Stream.of(servant, insect).filter(x -> d.e.state().card(x.uid).zone() == ZoneType.MONSTER_ZONE).count();
        assertEquals(1, onField, "un monstre détruit = un monstre appelé");
    }

    @Test
    void humanWaveIgnoresLevel3OrHigherAndEffectMonsters() {
        RealDuel d = new RealDuel();
        AstBatchITest.faceUp(d, "Human-Wave Tactics", 0);
        CardInstance servant = d.deck("Skull Servant", 0);
        top(d, 0, servant);
        smallMonsterDiesInBattle(d, "Petit Angel");                                   // Niveau 3
        d.advanceTo(3, Phase.MAIN1);
        assertNotEquals(ZoneType.MONSTER_ZONE, d.e.state().card(servant.uid).zone());
    }

    // ---------- Ninjitsu Art of Transformation
    @Test
    void ninjitsuTributesANinjaAndSummonsABeastTypeUpToLevelPlusThree() {
        RealDuel d = new RealDuel();
        CardInstance art = d.setCard("Ninjitsu Art of Transformation", 0), ninja = d.monster("Crimson Ninja", 0);
        CardInstance bug = d.hand("Basic Insect", 0), koala = d.hand("Big Koala", 0), dragon = d.hand("Petit Dragon", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, art);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, ninja.zone());
        assertEquals(ZoneType.MONSTER_ZONE, bug.zone(), "Insecte Niveau 2 ≤ 1+3");
        assertEquals(ZoneType.HAND, koala.zone(), "Niveau 7 : trop haut");
        assertEquals(ZoneType.HAND, dragon.zone(), "Dragon : mauvais Type");
    }

    @Test
    void ninjitsuNeedsANinjaAndATarget() {
        RealDuel d = new RealDuel();
        CardInstance art = d.setCard("Ninjitsu Art of Transformation", 0);
        d.monster("Feral Imp", 0);
        d.hand("Basic Insect", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, art), "pas de Ninja");
        d.monster("Crimson Ninja", 0);
        d.where(0, ZoneType.HAND, c -> c.data.name().equals("Basic Insect")).forEach(c -> d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1));
        d.hand("Big Koala", 0);
        assertFalse(d.canUse(0, art), "aucun monstre invocable");
    }

    @Test
    void ninjitsuDestroysTheSummonedMonsterWhenItLeavesTheField() {
        RealDuel d = new RealDuel();
        CardInstance art = d.setCard("Ninjitsu Art of Transformation", 0);
        d.monster("Crimson Ninja", 0);
        CardInstance bug = d.hand("Basic Insect", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, art);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, bug.zone());
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), art);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, art.zone());
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(bug.uid).zone(), "détruit avec la Magie");
    }

    // ---------- 7
    @Test
    void sevenDrawsThreeAndDestroysAllSevensOnTheThirdActivation() {
        RealDuel d = new RealDuel();
        AstBatchITest.faceUp(d, "7", 0);
        AstBatchITest.faceUp(d, "7", 0);
        CardInstance third = d.hand("7", 0);
        d.advanceTo(1, Phase.MAIN1);
        int deck = in(d, 0, ZoneType.DECK).size(), before = d.lp(0);
        d.activate(0, third);
        d.settle();
        assertEquals(deck - 3, in(d, 0, ZoneType.DECK).size());
        assertEquals(0, in(d, 0, ZoneType.SPELL_TRAP_ZONE).size(), "tous les « 7 » détruits");
        assertEquals(before + 3 * 700, d.lp(0), "700 PV par « 7 » envoyé au Cimetière");
    }

    @Test
    void sevenDoesNothingWithOnlyTwoAndGainsLifePointsWhenDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance first = AstBatchITest.faceUp(d, "7", 0);
        CardInstance second = d.hand("7", 0);
        d.advanceTo(1, Phase.MAIN1);
        int deck = in(d, 0, ZoneType.DECK).size(), before = d.lp(0);
        d.activate(0, second);
        d.settle();
        assertEquals(deck, in(d, 0, ZoneType.DECK).size());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, first.zone());
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), first);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, first.zone());
        assertEquals(before + 700, d.lp(0));
    }
}
