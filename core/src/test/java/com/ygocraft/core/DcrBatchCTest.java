package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATest.equip;
import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PgdBatchBTest.until;
import static com.ygocraft.core.PgdBatchDTest.fire;
import static org.junit.jupiter.api.Assertions.*;

/** DCR, 24g-4a — monstres FLIP, Guardians et Little-Winguard, avec les vraies données ({@link RealDuel}). */
class DcrBatchCTest {

    /** Ne garde que {@code keep} dans la main de {@code p} (les autres cartes retournent dans le Deck). */
    static void handOnly(RealDuel d, int p, CardInstance... keep) {
        List<CardInstance> k = List.of(keep);
        for (CardInstance c : d.e.state().player(p).hand()) if (!k.contains(c)) d.e.state().moveCard(c, ZoneType.DECK, p, -1);
    }

    // ================================================================== condition des Guardians (moteur)

    @Test
    void guardianCannotBeSummonedWithoutItsEquipButCanBeSet() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance elma = d.hand("Guardian Elma", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(elma.uid, List.of(), Action.ANY_ZONE)).accepted(), "pas de Butterfly Dagger");
        d.ok(0, new Action.SetMonster(elma.uid, List.of(), Action.ANY_ZONE));
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.FlipSummon(elma.uid)).accepted(), "pas d'Invocation Flip non plus");
    }

    @Test
    void guardianCannotBeSpecialSummonedByAnEffectWithoutItsEquip() {
        RealDuel d = new RealDuel();
        d.grave("Guardian Elma", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, d.hand("Monster Reborn", 0)), "seule cible : Guardian Elma, qui ne peut pas être Invoquée");
    }

    @Test
    void guardianEquipMustBeYoursAndFaceUp() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Celtic Guardian", 1);
        d.advanceTo(2, Phase.MAIN1);
        equip(d, "Butterfly Dagger - Elma", 1, foe);
        d.advanceTo(3, Phase.MAIN1);
        CardInstance elma = d.hand("Guardian Elma", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(elma.uid, List.of(), Action.ANY_ZONE)).accepted(), "la Dague de l'adversaire ne compte pas");
    }

    @Test
    void guardianElmaEquipsAnEquipSpellFromYourGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        CardInstance axe = d.grave("Gravity Axe - Grarl", 0);
        d.advanceTo(1, Phase.MAIN1);
        equip(d, "Butterfly Dagger - Elma", 0, celtic);
        CardInstance elma = d.hand("Guardian Elma", 0);
        d.ok(0, new Action.NormalSummon(elma.uid, List.of(), Action.ANY_ZONE));
        fire(d, elma, "equip", axe);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, axe.zone());
        assertEquals(1300 + 500, d.e.effectiveAtk(elma), "Gravity Axe : +500");
    }

    @Test
    void guardianCealSendsItsEquipToDestroyAMonster() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        equip(d, "Shooting Star Bow - Ceal", 0, celtic);
        CardInstance ceal = d.hand("Guardian Ceal", 0);
        d.ok(0, new Action.NormalSummon(ceal.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        CardInstance axe = equip(d, "Gravity Axe - Grarl", 0, ceal);
        d.activate(0, ceal, "ceal", foe);
        pick(d, axe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, axe.zone(), "coût");
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
    }

    @Test
    void guardianGrarlSpecialSummonsItselfWhenItIsYourOnlyCard() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance grarl = d.hand("Guardian Grarl", 0);
        handOnly(d, 0, grarl);
        assertFalse(d.submit(0, new Action.ProcedureSummon(grarl.uid, List.of(), Action.ANY_ZONE)).accepted(), "pas de Gravity Axe");
        CardInstance axe = d.hand("Gravity Axe - Grarl", 0);
        d.activate(0, axe, celtic);
        d.settle();
        CardInstance extra = d.hand("Beaver Warrior", 0);
        assertFalse(d.submit(0, new Action.ProcedureSummon(grarl.uid, List.of(), Action.ANY_ZONE)).accepted(), "2 cartes en main");
        d.e.state().moveCard(extra, ZoneType.DECK, 0, -1);
        d.ok(0, new Action.ProcedureSummon(grarl.uid, List.of(), Action.ANY_ZONE));
        assertEquals(ZoneType.MONSTER_ZONE, grarl.zone());
        assertFalse(d.e.state().player(0).normalSummonUsed());
    }

    @Test
    void guardianBaouGainsAtkAndNegatesItsVictims() {
        RealDuel d = new RealDuel();
        CardInstance baou = d.monster("Guardian Baou", 0);
        CardInstance witch = d.monster("Sangan", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        int hand = d.e.state().player(1).hand().size();
        d.ok(0, new Action.DeclareAttack(baou.uid, witch.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, witch.zone());
        assertEquals(800 + 1000, d.e.effectiveAtk(baou));
        assertEquals(hand, d.e.state().player(1).hand().size(), "effet de Sangan annulé");
    }

    @Test
    void guardianKayestCannotBeAttackedNorHitBySpells() {
        RealDuel d = new RealDuel();
        CardInstance kayest = d.monster("Guardian Kay'est", 1);
        CardInstance elf = d.monster("Gemini Elf", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, kayest.zone(), "insensible aux Magies");
        CardInstance attacker = d.monster("Gemini Elf", 0);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(attacker.uid, kayest.uid)).accepted());
        d.ok(0, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 1900, d.lp(1), "l'attaque directe reste possible");
        assertEquals(ZoneType.GRAVEYARD, elf.zone(), "Dark Hole a détruit les autres monstres");
    }

    @Test
    void guardianTryceRevivesItsTributeWhenDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        CardInstance tribute = d.monster("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        equip(d, "Twin Swords of Flashing Light - Tryce", 0, celtic);
        CardInstance tryce = d.hand("Guardian Tryce", 0);
        d.ok(0, new Action.NormalSummon(tryce.uid, List.of(tribute.uid), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, tribute.zone());
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, tryce.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, tryce.zone());
        assertEquals(ZoneType.MONSTER_ZONE, tribute.zone(), "le monstre Sacrifié revient");
    }

    // ================================================================== FLIP

    @Test
    void arsenalSummonerSearchesAGuardianButNotTheExcludedOnes() {
        RealDuel d = new RealDuel();
        CardInstance arsenal = d.monster("Arsenal Summoner", 0, BattlePosition.FACE_DOWN_DEFENSE);
        arsenal.setTurnPlaced(0);
        CardInstance elma = d.deck("Guardian Elma", 0);
        CardInstance celtic = d.deck("Celtic Guardian", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(arsenal.uid));
        PendingDecision.SelectCards q = until(d, "ygocraft.select.search_deck");
        assertTrue(q.candidates().contains(elma.uid));
        assertFalse(q.candidates().contains(celtic.uid), "Celtic Guardian est exclu");
        d.ok(0, new Action.Select(List.of(elma.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, elma.zone());
    }

    @Test
    void desFeralImpShufflesAGraveyardCardIntoTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance imp = d.monster("Des Feral Imp", 0, BattlePosition.FACE_DOWN_DEFENSE);
        imp.setTurnPlaced(0);
        CardInstance pot = d.grave("Pot of Greed", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(imp.uid));
        fire(d, imp, "flip", pot);
        d.settle();
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Pot of Greed")));
        assertTrue(d.e.state().player(0).graveyard().stream().noneMatch(c -> c.data.name().equals("Pot of Greed")));
    }

    @Test
    void ironBlacksmithKotetsuSearchesAnEquipSpell() {
        RealDuel d = new RealDuel();
        CardInstance kotetsu = d.monster("Iron Blacksmith Kotetsu", 0, BattlePosition.FACE_DOWN_DEFENSE);
        kotetsu.setTurnPlaced(0);
        CardInstance axe = d.deck("Gravity Axe - Grarl", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(kotetsu.uid));
        PendingDecision.SelectCards q = until(d, "ygocraft.select.search_deck");
        assertTrue(q.candidates().stream().allMatch(u -> d.e.state().card(u).data.name().contains("-")
                || d.e.state().card(u).data.spellType() == com.ygocraft.engine.card.SpellType.EQUIP), "seulement des Magies d'Équipement");
        d.ok(0, new Action.Select(List.of(axe.uid)));
        d.settle();
        assertEquals(ZoneType.HAND, axe.zone());
    }

    // ================================================================== Little-Winguard

    @Test
    void littleWinguardChangesPositionOncePerTurnDuringYourEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance wing = d.monster("Little-Winguard", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, wing), "seulement pendant l'End Phase");
        d.advanceTo(1, Phase.END);
        d.activate(0, wing);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, wing.position());
        assertFalse(d.canUse(0, wing), "une fois par tour");
    }
}
