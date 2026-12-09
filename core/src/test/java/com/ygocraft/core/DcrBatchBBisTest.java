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

import static com.ygocraft.core.MfcBatchATerTest.windowFor;
import static com.ygocraft.core.MfcBatchATest.pick;
import static org.junit.jupiter.api.Assertions.*;

/** DCR, 24g-3-bis — les autres Pièges, avec les vraies données ({@link RealDuel}). */
class DcrBatchBBisTest {

    // ================================================================== Piège Continu

    @Test
    void skillDrainNegatesFaceUpMonsterEffectsButTheyCanStillBeActivated() {
        RealDuel d = new RealDuel(5);
        d.monster("Spell Canceller", 1);
        CardInstance zorc = d.monster("Dark Master - Zorc", 0);
        CardInstance drain = d.setCard("Skill Drain", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, d.hand("Pot of Greed", 0)), "Spell Canceller empêche les Magies");
        d.activate(0, drain);
        d.settle();
        assertEquals(7000, d.lp(0), "1000 LP payés");
        assertTrue(d.canUse(0, d.e.state().player(0).hand().stream().filter(c -> c.data.name().equals("Pot of Greed")).findFirst().orElseThrow()),
                "effet de Spell Canceller annulé");
        assertTrue(d.canUse(0, zorc), "l'effet d'un monstre peut encore être activé");
        d.activate(0, zorc);
        d.settle();
        assertTrue(d.events(DuelEvent.DiceRolled.class).isEmpty(), "... mais il est annulé à la résolution");
    }

    @Test
    void jinzoWinsOverSkillDrain() {
        RealDuel d = new RealDuel();
        CardInstance drain = d.setCard("Skill Drain", 0);
        CardInstance reroll = d.setCard("Dice Re-Roll", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, drain);
        d.settle();
        assertTrue(d.canUse(0, reroll));
        d.monster("Jinzo", 1);
        assertFalse(d.canUse(0, reroll), "Skill Drain n'annule pas Jinzo : les Pièges restent bloqués");
    }

    // ================================================================== Pièges Normaux

    @Test
    void ojamaTrioGivesTheOpponentThreeTokensThatCannotBeTributedAndHurtWhenDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance trio = d.setCard("Ojama Trio", 0);
        CardInstance elf = d.monster("Gemini Elf", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, trio);
        d.settle();
        List<CardInstance> tokens = d.e.state().player(1).monsters();
        assertEquals(3, tokens.size());
        assertTrue(tokens.stream().allMatch(t -> t.isToken() && t.position() == BattlePosition.FACE_UP_DEFENSE));
        d.advanceTo(2, Phase.MAIN1);
        CardInstance skull = d.hand("Summoned Skull", 1);
        assertFalse(d.submit(1, new Action.NormalSummon(skull.uid, List.of(tokens.get(0).uid, tokens.get(1).uid))).accepted(),
                "pas de Sacrifice pour une Invocation Sacrifice");
        d.toBattle(3);
        CardInstance victim = d.e.state().player(1).monsters().getFirst();
        d.ok(0, new Action.DeclareAttack(elf.uid, victim.uid));
        d.settle();
        assertEquals(2, d.e.state().player(1).monsters().size(), "Jeton détruit");
        assertEquals(8000 - 300, d.lp(1), "son contrôleur subit 300");
        assertEquals(8000, d.lp(0));
    }

    @Test
    void ojamaTrioNeedsThreeFreeZonesOnTheOpponentsField() {
        RealDuel d = new RealDuel();
        CardInstance trio = d.setCard("Ojama Trio", 0);
        d.monster("Beaver Warrior", 1);
        d.monster("Celtic Guardian", 1);
        d.monster("Mystical Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, trio).isEmpty(), "2 zones libres seulement");
    }

    @Test
    void staunchDefenderMakesTheOpponentAttackOnlyTheSelectedMonster() {
        RealDuel d = new RealDuel();
        CardInstance wall = d.monster("Mystical Elf", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance other = d.monster("Petit Angel", 0);
        CardInstance staunch = d.setCard("Staunch Defender", 0);
        CardInstance a = d.monster("Gemini Elf", 1);
        CardInstance b = d.monster("Celtic Guardian", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, staunch).isEmpty(), "seulement quand l'adversaire déclare une attaque");
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(a.uid, other.uid));
        windowFor(d, 0);
        d.activate(0, staunch, wall);
        d.settle();
        assertFalse(d.submit(1, new Action.DeclareAttack(b.uid, other.uid)).accepted(), "seul le monstre choisi peut être attaqué");
        d.ok(1, new Action.NextPhase());
        PendingDecision.SelectCards must = assertInstanceOf(PendingDecision.SelectCards.class, d.decision(),
                "tous ses monstres face recto doivent attaquer");
        assertEquals(List.of(wall.uid), must.candidates(), "seul le monstre choisi peut être attaqué");
    }

    @Test
    void darkScorpionCombinationLetsTheFiveAttackDirectlyFor400() {
        RealDuel d = new RealDuel();
        CardInstance zaloog = d.monster("Don Zaloog", 0);
        d.monster("Dark Scorpion - Cliff the Trap Remover", 0);
        d.monster("Dark Scorpion - Chick the Yellow", 0);
        d.monster("Dark Scorpion - Gorg the Strong", 0);
        CardInstance combo = d.setCard("Dark Scorpion Combination", 0);
        d.monster("Summoned Skull", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.offer(0, combo).isEmpty(), "il manque Meanae");
        d.monster("Dark Scorpion - Meanae the Thorn", 0);
        d.activate(0, combo);
        d.settle();
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(zaloog.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 400, d.lp(1), "attaque directe malgré Summoned Skull, 400 dommages");
    }

    @Test
    void diceReRollLetsYouHaveTheDieRerolledOncePerTurn() {
        RealDuel d = new RealDuel(9);
        CardInstance zorc = d.monster("Dark Master - Zorc", 0);
        CardInstance reroll = d.setCard("Dice Re-Roll", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, reroll);
        d.settle();
        d.activate(0, zorc);
        d.passAll();
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals("ygocraft.select.dice_reroll", q.promptKey());
        assertEquals(0, q.player());
        assertTrue(q.optionKeys().getFirst().matches("ygocraft\\.option\\.dice_keep_[1-6]"), q.optionKeys().toString());
        d.ok(0, new Action.Select(List.of(q.candidates().get(1))));         // relancer
        d.settle();
        assertEquals(1, d.events(DuelEvent.DiceRolled.class).size(), "seulement le résultat final");
    }

    @Test
    void archfiendsRoarRevivesAnArchfiendThatCannotBeTributedAndDiesAtEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance soldier = d.grave("Archfiend Soldier", 0);
        d.grave("Beaver Warrior", 0);
        CardInstance roar = d.setCard("Archfiend's Roar", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, roar, soldier);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, soldier.zone());
        assertEquals(7500, d.lp(0), "500 LP payés");
        CardInstance skull = d.hand("Summoned Skull", 0);
        d.monster("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(skull.uid, List.of(soldier.uid, d.e.state().player(0).monsters().get(1).uid))).accepted(),
                "ne peut pas être Sacrifié");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, soldier.zone(), "détruit pendant l'End Phase");
    }

    // ================================================================== Contre-Pièges

    @Test
    void spellVanishingNegatesTheSpellAndSendsItsCopiesFromHandAndDeck() {
        RealDuel d = new RealDuel();
        CardInstance vanish = d.setCard("Spell Vanishing", 0);
        CardInstance c1 = d.hand("Beaver Warrior", 0), c2 = d.hand("Celtic Guardian", 0);
        CardInstance pot = d.hand("Pot of Greed", 1);
        CardInstance inHand = d.hand("Pot of Greed", 1);
        CardInstance inDeck = d.deck("Pot of Greed", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, pot);
        windowFor(d, 0);
        d.activate(0, vanish);
        pick(d, c1, c2);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, pot.zone(), "activation annulée, Magie détruite");
        assertEquals(ZoneType.GRAVEYARD, inHand.zone());
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(inDeck.uid) == null ? ZoneType.GRAVEYARD : inDeck.zone());
        assertTrue(d.e.state().player(1).deck().stream().noneMatch(c -> c.data.name().equals("Pot of Greed")));
        assertEquals(ZoneType.GRAVEYARD, c1.zone());
    }

    @Test
    void judgmentOfAnubisAnswersADestroyingSpellAndBurnsAMonstersAtk() {
        RealDuel d = new RealDuel();
        CardInstance anubis = d.setCard("Judgment of Anubis", 0);
        CardInstance swords = d.setCard("Spell Vanishing", 0);
        CardInstance cost = d.hand("Beaver Warrior", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, pot);
        windowFor(d, 0);
        assertFalse(d.canUse(0, anubis), "Pot of Greed ne détruit rien");
        d.passAll();
        d.settle();
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        d.activate(1, mst, swords);
        windowFor(d, 0);
        d.activate(0, anubis);
        pick(d, cost);
        d.passAll();
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals("ygocraft.select.anubis_destroy", q.promptKey());
        pick(d, skull);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, mst.zone());
        assertTrue(swords.zone().isOnField(), "Mystical Space Typhoon annulé");
        assertEquals(ZoneType.GRAVEYARD, skull.zone());
        assertEquals(8000 - 2500, d.lp(1), "dommages = ATK du monstre détruit");
    }

    @Test
    void judgmentOfAnubisIgnoresBurningLandWithoutAFieldSpell() {
        RealDuel d = new RealDuel();
        CardInstance anubis = d.setCard("Judgment of Anubis", 0);
        d.hand("Beaver Warrior", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Burning Land", 1));
        windowFor(d, 0);
        assertFalse(d.canUse(0, anubis), "aucune Magie de Terrain à détruire");
        d.passAll();
        d.settle();
        d.activate(1, d.hand("Mountain", 1));
        d.settle();
        d.activate(1, d.hand("Burning Land", 1));
        windowFor(d, 0);
        assertTrue(d.canUse(0, anubis), "Mountain serait détruite");
    }
}
