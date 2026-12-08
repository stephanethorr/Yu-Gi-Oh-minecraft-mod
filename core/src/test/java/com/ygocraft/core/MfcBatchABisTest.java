package com.ygocraft.core;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.LodBatchBTest.question;
import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PgdBatchATest.faceUpSpell;
import static com.ygocraft.core.PgdBatchATest.hand;
import static com.ygocraft.core.PgdBatchCTest.attack;
import static org.junit.jupiter.api.Assertions.*;

/** MFC, lot A' (24f-2-bis) — Kaiser Colosseum, Double Spell, Diffusion Wave-Motion, avec les vraies données ({@link RealDuel}). */
class MfcBatchABisTest {

    // ================================================================== Kaiser Colosseum

    @Test
    void kaiserColosseumKeepsTheOpponentAtYourMonsterCount() {
        RealDuel d = new RealDuel();
        d.monster("Celtic Guardian", 0);
        d.grave("Mystical Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        faceUpSpell(d, "Kaiser Colosseum", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance elf = d.hand("Gemini Elf", 1);
        d.ok(1, new Action.NormalSummon(elf.uid, List.of()));          // 1 monstre, comme vous : permis
        d.settle();
        assertEquals(-1, d.e.state().player(1).freeMonsterZone(), "un 2e monstre dépasserait le vôtre");
        assertTrue(d.offer(1, d.hand("Monster Reborn", 1)).isEmpty(), "plus de zone pour une Invocation Spéciale");
        // le contrôleur de la carte, lui, n'est pas limité
        assertTrue(d.e.state().player(0).freeMonsterZone() >= 0);
    }

    @Test
    void kaiserColosseumLeavesExistingMonstersAndCountsTributes() {
        RealDuel d = new RealDuel();
        d.monster("Celtic Guardian", 0);
        d.monster("Mystical Elf", 0);
        CardInstance a = d.monster("Beaver Warrior", 1);
        d.monster("Gemini Elf", 1);
        d.monster("Celtic Guardian", 1);
        d.advanceTo(1, Phase.MAIN1);
        faceUpSpell(d, "Kaiser Colosseum", 0);
        assertEquals(3, d.e.state().player(1).monsters().size(), "les monstres déjà là restent");
        d.advanceTo(2, Phase.MAIN1);
        CardInstance skull = d.hand("Summoned Skull", 1);
        var r = d.submit(1, new Action.NormalSummon(skull.uid, List.of(a.uid)));
        assertFalse(r.accepted(), "3 − 1 Sacrifice + 1 = 3 > 2 : refusé");
        assertEquals(DuelEngine.E_NO_ZONE, r.errorKey());
        assertEquals(ZoneType.MONSTER_ZONE, a.zone(), "rien n'est Sacrifié");
    }

    @Test
    void kaiserColosseumAllowsATributeSummonThatStaysWithinTheLimit() {
        RealDuel d = new RealDuel();
        d.monster("Celtic Guardian", 0);
        d.monster("Mystical Elf", 0);
        CardInstance a = d.monster("Beaver Warrior", 1);
        d.monster("Gemini Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        faceUpSpell(d, "Kaiser Colosseum", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance skull = d.hand("Summoned Skull", 1);
        d.ok(1, new Action.NormalSummon(skull.uid, List.of(a.uid)));   // 2 − 1 + 1 = 2 ≤ 2
        assertEquals(ZoneType.MONSTER_ZONE, skull.zone());
    }

    @Test
    void kaiserColosseumDoesNothingWhileItsControllerHasNoMonster() {
        RealDuel d = new RealDuel();
        d.monster("Gemini Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        faceUpSpell(d, "Kaiser Colosseum", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance elf = d.hand("Celtic Guardian", 1);
        d.ok(1, new Action.NormalSummon(elf.uid, List.of()));
        assertEquals(2, d.e.state().player(1).monsters().size());
    }

    // ================================================================== Double Spell

    @Test
    void doubleSpellResolvesPotOfGreedAsYourOwn() {
        RealDuel d = new RealDuel();
        CardInstance pot = d.grave("Pot of Greed", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance fodder = d.hand("Dark Hole", 0);
        CardInstance ds = d.hand("Double Spell", 0);
        int before = hand(d, 0);
        d.activate(0, ds, pot);
        pick(d, fodder);                                                   // coût : défausser 1 Magie
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, fodder.zone());
        assertEquals(before - 2 + 2, hand(d, 0), "Double Spell et la Magie défaussée sortent, 2 cartes piochées");
        assertEquals(ZoneType.GRAVEYARD, pot.zone(), "retournée au Cimetière de son propriétaire");
        assertEquals(1, pot.owner);
        assertEquals(1, d.events(DuelEvent.ChainLinkAdded.class).size(), "pas de nouvelle chaîne pour l'effet copié");
    }

    @Test
    void doubleSpellRevivesAMonsterOnYourSideWithMonsterReborn() {
        RealDuel d = new RealDuel();
        CardInstance reborn = d.grave("Monster Reborn", 1);
        CardInstance skull = d.grave("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.hand("Dark Hole", 0);
        CardInstance ds = d.hand("Double Spell", 0);
        d.activate(0, ds, reborn);
        d.settle();                                                       // défausse, cible (1re), position
        assertEquals(ZoneType.MONSTER_ZONE, skull.zone());
        assertEquals(0, skull.controller(), "Invoqué de votre côté");
        assertEquals(ZoneType.GRAVEYARD, reborn.zone());
    }

    @Test
    void doubleSpellEquipsACopiedEquipSpellThatGoesBackToItsOwner() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Celtic Guardian", 0);
        CardInstance axe = d.grave("Axe of Despair", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance fodder = d.hand("Dark Hole", 0);
        CardInstance ds = d.hand("Double Spell", 0);
        d.activate(0, ds, axe);
        pick(d, fodder);
        d.passAll();
        assertEquals("ygocraft.select.copied_targets", question(d).promptKey());
        pick(d, mine);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, axe.zone(), "placée sur votre Terrain");
        assertEquals(0, axe.controller());
        assertEquals(1400 + 1000, d.e.effectiveAtk(mine));
        d.activate(0, d.hand("Dark Hole", 0));                            // le monstre part : l'Équipement aussi
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, mine.zone());
        assertEquals(ZoneType.GRAVEYARD, axe.zone());
        assertTrue(d.e.state().player(1).graveyard().contains(axe), "Cimetière de son propriétaire");
    }

    @Test
    void doubleSpellLetsYouChooseTheEffectOfPoisonOfTheOldMan() {
        RealDuel d = new RealDuel();
        CardInstance poison = d.grave("Poison of the Old Man", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance fodder = d.hand("Dark Hole", 0);
        d.activate(0, d.hand("Double Spell", 0), poison);
        pick(d, fodder);
        d.passAll();
        PendingDecision.SelectCards which = question(d);
        assertEquals(List.of("ygocraft.ui.action.activate.heal", "ygocraft.ui.action.activate.burn"), which.optionKeys());
        d.ok(0, new Action.Select(List.of(1)));
        d.settle();
        assertEquals(8000 - 800, d.lp(1));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void doubleSpellPaysTheCostOfTheCopiedSpellWhenItResolves() {
        RealDuel d = new RealDuel();
        CardInstance core = d.grave("Dark Core", 1);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance fodder = d.hand("Dark Hole", 0);
        CardInstance extra = d.hand("Mystical Elf", 0);
        d.activate(0, d.hand("Double Spell", 0), core);
        pick(d, fodder);
        d.passAll();
        pick(d, foe);                                                      // cible de Dark Core
        assertEquals("ygocraft.select.discard_cost", question(d).promptKey());
        pick(d, extra);                                                    // son coût : défausser 1 carte
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, extra.zone());
        assertEquals(ZoneType.BANISHED, foe.zone());
        assertEquals(ZoneType.GRAVEYARD, core.zone());
    }

    @Test
    void doubleSpellNeedsAnotherSpellToDiscardAndAUsableTarget() {
        RealDuel d = new RealDuel();
        CardInstance pot = d.grave("Pot of Greed", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance ds = d.hand("Double Spell", 0);
        d.hand("Celtic Guardian", 0);
        assertTrue(d.offer(0, ds).isEmpty(), "aucune Magie à défausser");
        d.hand("Dark Hole", 0);
        assertTrue(d.offer(0, ds).isPresent());
        d.e.state().moveCard(pot, ZoneType.BANISHED, 1, -1);
        d.grave("Celtic Guardian", 1);
        assertTrue(d.offer(0, ds).isEmpty(), "aucune Magie dans le Cimetière adverse");
    }

    // ================================================================== Diffusion Wave-Motion

    @Test
    void diffusionWaveMotionMakesTheSpellcasterAttackEveryMonster() {
        RealDuel d = new RealDuel();
        CardInstance dm = d.monster("Dark Magician", 0);
        CardInstance elf = d.monster("Gemini Elf", 0);
        CardInstance a = d.monster("Celtic Guardian", 1);
        CardInstance b = d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Diffusion Wave-Motion", 0), dm);
        d.settle();
        assertEquals(8000 - 1000, d.lp(0));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(elf.uid, a.uid)).accepted(), "les autres monstres ne peuvent pas attaquer");
        attack(d, 0, dm, a);
        d.ok(0, new Action.NextPhase());                                   // il reste un monstre : l'attaque est imposée
        PendingDecision.SelectCards q = question(d);
        assertEquals("ygocraft.select.must_attack", q.promptKey());
        assertEquals(List.of(b.uid), q.candidates());
        pick(d, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, a.zone());
        assertEquals(ZoneType.GRAVEYARD, b.zone());
        d.ok(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase(), "plus de cible : la Battle Phase se termine");
    }

    @Test
    void diffusionWaveMotionNegatesTheEffectsOfTheMonstersItDestroys() {
        RealDuel d = new RealDuel();
        CardInstance dm = d.monster("Dark Magician", 0);
        CardInstance sangan = d.monster("Sangan", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Diffusion Wave-Motion", 0), dm);
        d.settle();
        d.toBattle(3);
        int before = hand(d, 1);
        attack(d, 0, dm, sangan);
        assertEquals(ZoneType.GRAVEYARD, sangan.zone());
        assertEquals(before, hand(d, 1), "l'effet de Sangan ne s'active pas");
    }

    @Test
    void diffusionWaveMotionNeedsAnOpposingMonsterAndAHighLevelSpellcaster() {
        RealDuel d = new RealDuel();
        d.monster("Gemini Elf", 0);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance dwm = d.hand("Diffusion Wave-Motion", 0);
        d.monster("Celtic Guardian", 1);
        assertTrue(d.offer(0, dwm).isEmpty(), "pas de Magicien de Niveau 7 ou plus");
        d.monster("Dark Magician", 0);
        assertTrue(d.offer(0, dwm).isPresent());
        d.e.state().moveCard(d.e.state().player(1).monsters().getFirst(), ZoneType.GRAVEYARD, 1, -1);
        assertTrue(d.offer(0, dwm).isEmpty(), "l'adversaire ne contrôle aucun monstre");
    }
}
