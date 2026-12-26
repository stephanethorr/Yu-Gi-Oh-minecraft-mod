package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot B : les monstres « Nordic » et les autres monstres isolés. */
class StblBMonsterTest {

    /** Attaque, puis règle tout (déclencheurs obligatoires). */
    private static void battle(RealDuel d, CardInstance a, CardInstance t) {
        attack(d, a, t);
        d.settle();
    }

    @Test
    void tanngrisnirLeavesTwoBeastTokens() {
        RealDuel d = turn(3);
        CardInstance grisnir = d.monster("Tanngrisnir of the Nordic Beasts", 1, DEF);
        CardInstance a = d.monster("Summoned Skull", 0);
        battle(d, a, grisnir);
        assertEquals(2, d.where(1, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Nordic Beast Token")).size());
    }

    @Test
    void tanngrisnirDestroyedByAnEffectGivesNothing() {
        RealDuel d = turn(1);
        d.monster("Tanngrisnir of the Nordic Beasts", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(0, d.where(0, ZoneType.MONSTER_ZONE, c -> true).size());
    }

    @Test
    void guldfaxeNeedsAnOpposingSynchroAndAnEmptyField() {
        RealDuel d = turn(1);
        CardInstance g = d.hand("Guldfaxe of the Nordic Beasts", 0);
        assertFalse(tryProcedure(d, 0, g));
        d.monster("Stardust Dragon", 1);
        procedure(d, 0, g);
        assertNotNull(d.onField(0, "Guldfaxe of the Nordic Beasts"));
        CardInstance second = d.hand("Guldfaxe of the Nordic Beasts", 0);
        assertFalse(tryProcedure(d, 0, second), "j'ai déjà un monstre");
    }

    @Test
    void reedButterflyNeedsOnlyTheOpponentToHaveASynchro() {
        RealDuel d = turn(1);
        CardInstance r = d.hand("Reed Butterfly", 0);
        assertFalse(tryProcedure(d, 0, r));
        d.monster("Stardust Dragon", 1);
        d.monster("Summoned Skull", 0);
        procedure(d, 0, r);
        assertNotNull(d.onField(0, "Reed Butterfly"));
        d.monster("Stardust Dragon", 0);
        assertFalse(tryProcedure(d, 0, d.hand("Reed Butterfly", 0)));
    }

    @Test
    void garmrMayReturnALowLevelFoeAfterDamageCalculation() {
        RealDuel d = turn(3);
        CardInstance garmr = d.monster("Garmr of the Nordic Beasts", 0);
        CardInstance foe = d.monster("Gemini Elf", 1, DEF);                 // Niveau 4, DEF 900 > 800
        attack(d, garmr, foe);
        fire(d, garmr);
        d.settle();
        assertEquals(ZoneType.HAND, now(d, foe).zone());
    }

    @Test
    void garmrIgnoresAHighLevelFoe() {
        RealDuel d = turn(3);
        CardInstance garmr = d.monster("Garmr of the Nordic Beasts", 0);
        CardInstance foe = d.monster("Summoned Skull", 1, DEF);            // Niveau 6
        battle(d, garmr, foe);
        assertEquals(ZoneType.MONSTER_ZONE, now(d, foe).zone());
    }

    @Test
    void tanngnjostrComesFromHandWhenYourMonsterFalls() {
        RealDuel d = turn(3);
        CardInstance mine = d.monster("Beaver Warrior", 1);
        CardInstance njostr = d.hand("Tanngnjostr of the Nordic Beasts", 1);
        CardInstance a = d.monster("Summoned Skull", 0);
        attack(d, a, mine);
        fire(d, njostr);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, njostr).zone());
    }

    @Test
    void tanngnjostrCallsANordicBeastWhenTurnedToAttack() {
        RealDuel d = turn(1);
        CardInstance njostr = d.monster("Tanngnjostr of the Nordic Beasts", 0, DEF);
        d.deck("Tanngnjostr of the Nordic Beasts", 0);
        CardInstance called = d.deck("Tanngrisnir of the Nordic Beasts", 0);
        d.ok(0, new Action.ChangePosition(njostr.uid));
        fire(d, njostr);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, d.onField(0, "Tanngrisnir of the Nordic Beasts").position());
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().startsWith("Tanngnjostr")).size());
    }

    @Test
    void ljosalfSummonsALowerOrEqualNordicFromHand() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance other = d.monster("Gemini Elf", 0);                    // Niveau 4
        CardInstance ljos = d.hand("Ljosalf of the Nordic Alfar", 0);
        CardInstance small = d.hand("Tanngrisnir of the Nordic Beasts", 0);
        normal(d, 0, ljos);
        fire(d, ljos, other);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, small).zone());
    }

    @Test
    void svartalfRecoversANordicMonster() {
        RealDuel d = turn(1);
        CardInstance dead = d.grave("Dverg of the Nordic Alfar", 0);
        CardInstance svart = d.hand("Svartalf of the Nordic Alfar", 0);
        d.monster("Beaver Warrior", 0);
        normal(d, 0, svart, d.onField(0, "Beaver Warrior"));                  // Niveau 5 : 1 Sacrifice
        fire(d, svart, dead);
        d.settle();
        assertEquals(ZoneType.HAND, now(d, dead).zone());
    }

    @Test
    void dvergGrantsOneExtraNordicSummonOncePerTurn() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance dverg = d.hand("Dverg of the Nordic Alfar", 0);
        CardInstance second = d.hand("Dverg of the Nordic Alfar", 0);
        CardInstance third = d.hand("Tanngrisnir of the Nordic Beasts", 0);
        CardInstance beaver = d.hand("Beaver Warrior", 0);
        normal(d, 0, dverg);
        d.settle();
        assertFalse(tryNormal(d, 0, beaver), "seulement un « Nordic »");
        normal(d, 0, second);
        d.settle();
        assertFalse(tryNormal(d, 0, third), "une seule fois par tour");
    }

    @Test
    void dvergSentToTheGraveyardRecoversARelic() {
        RealDuel d = turn(1);
        d.monster("Dverg of the Nordic Alfar", 0);
        CardInstance relic = d.grave("Nordic Relic Draupnir", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.HAND, now(d, relic).zone());
    }

    @Test
    void valkyrieBanishesTwoNordicsForTwoEinherjar() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        d.monster("Summoned Skull", 1);
        CardInstance v = d.hand("Valkyrie of the Nordic Ascendant", 0);
        CardInstance a = d.hand("Tanngrisnir of the Nordic Beasts", 0), b = d.hand("Dverg of the Nordic Alfar", 0);
        normal(d, 0, v);
        fire(d, v);
        pick(d, a, b);
        d.settle();
        assertEquals(2, d.where(0, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Einherjar Token") && c.position() == BattlePosition.FACE_UP_DEFENSE).size());
        assertEquals(ZoneType.BANISHED, now(d, a).zone());
    }

    @Test
    void valkyrieNeedsNoOtherCardOnYourSide() {
        RealDuel d = turn(1);
        d.monster("Summoned Skull", 1);
        d.setCard("Dark Hole", 0);
        CardInstance v = d.hand("Valkyrie of the Nordic Ascendant", 0);
        d.hand("Tanngrisnir of the Nordic Beasts", 0);
        d.hand("Dverg of the Nordic Alfar", 0);
        normal(d, 0, v);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, c -> true).size());
    }

    @Test
    void mimirReturnsInYourStandbyBySendingASpell() {
        RealDuel d = turn(2);
        CardInstance mimir = d.grave("Mimir of the Nordic Ascendant", 0);
        d.monster("Tanngrisnir of the Nordic Beasts", 0);
        CardInstance spell = d.hand("Dark Hole", 0);
        d.toTrigger(mimir);
        assertEquals(3, d.e.state().turnNumber());
        fire(d, mimir);
        pick(d, spell);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, mimir).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, spell).zone());
    }

    @Test
    void tyrProtectsTheOtherNordicsAndDiesAlone() {
        RealDuel d = turn(2);
        CardInstance tyr = d.monster("Tyr of the Nordic Champions", 0);
        CardInstance other = d.monster("Tanngrisnir of the Nordic Beasts", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, other.uid)).accepted());
        assertTrue(d.submit(1, new Action.DeclareAttack(foe.uid, tyr.uid)).accepted());
        d.settle();
        RealDuel e = turn(1);
        CardInstance alone = e.hand("Tyr of the Nordic Champions", 0);
        normal(e, 0, alone);
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, now(e, alone).zone());
    }

    @Test
    void vanadisTakesTheLevelOfTheNordicSentToTheGraveyard() {
        RealDuel d = turn(1);
        CardInstance v = d.monster("Vanadis of the Nordic Ascendant", 0);
        CardInstance sent = d.deck("Dverg of the Nordic Alfar", 0);
        d.activate(0, v);
        d.passAll();
        pick(d, sent);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, sent).zone());
        assertEquals(1, d.e.viewFor(0).cards().stream().filter(x -> x.uid() == v.uid).findFirst().orElseThrow().level());
    }

    @Test
    void vanadisSubstitutesForAnyNordicTunerWithNordicMaterials() {
        java.util.function.Function<String, com.ygocraft.engine.card.CardData> c = RealDuel::card;
        var vanadis = c.apply("Vanadis of the Nordic Ascendant");       // Niveau 4
        var njostr = c.apply("Tanngnjostr of the Nordic Beasts");       // 3
        var grisnir = c.apply("Tanngrisnir of the Nordic Beasts");      // 3
        var thor = c.apply("Thor, Lord of the Aesir");                  // 10
        var loki = c.apply("Loki, Lord of the Aesir");
        var odin = c.apply("Odin, Father of the Aesir");
        for (var aesir : java.util.List.of(thor, loki, odin))
            assertTrue(com.ygocraft.engine.summon.MaterialRules.synchro(aesir, java.util.List.of(vanadis, njostr, grisnir)), aesir.name());
        var skull = c.apply("Gemini Elf");                              // Niveau 4, pas « Nordic »
        assertFalse(com.ygocraft.engine.summon.MaterialRules.synchro(thor, java.util.List.of(vanadis, njostr, skull)));
        var svart = c.apply("Svartalf of the Nordic Alfar");            // 5 : Syntoniseur « Alfar »
        assertFalse(com.ygocraft.engine.summon.MaterialRules.synchro(thor, java.util.List.of(svart, njostr, c.apply("Sangan"))), "Svartalf n'est pas Nordic Beast");
        assertTrue(com.ygocraft.engine.summon.MaterialRules.synchro(loki, java.util.List.of(svart, njostr, c.apply("Kuriboh"), grisnir)) == false);
    }

    @Test
    void maxxCDrawsOncePerSpecialSummonOfTheOpponent() {
        RealDuel d = turn(2);                                              // tour du joueur 1
        CardInstance maxx = d.hand("Maxx \"C\"", 0);
        d.monster("Stardust Dragon", 0);
        CardInstance g = d.hand("Guldfaxe of the Nordic Beasts", 1);
        d.monster("Stardust Dragon", 0);
        d.ok(1, new Action.NextPhase());
        d.untilOffered(0, maxx);
        d.activate(0, maxx);
        d.passAll();
        int before = d.handSize(0);
        d.advanceTo(2, Phase.MAIN2);
        procedure(d, 1, g);
        d.settle();
        assertEquals(before + 1, d.handSize(0));
    }

    @Test
    void maxxCDrawsOnceForSimultaneousSummons() {
        RealDuel d = turn(1);
        CardInstance maxx = d.hand("Maxx \"C\"", 1);
        emptyHand(d, 0);
        d.monster("Summoned Skull", 1);
        CardInstance v = d.hand("Valkyrie of the Nordic Ascendant", 0);
        CardInstance a = d.hand("Tanngrisnir of the Nordic Beasts", 0), b = d.hand("Dverg of the Nordic Alfar", 0);
        normal(d, 0, v);
        fire(d, v);
        pick(d, a, b);
        d.untilOffered(1, maxx);
        int before = d.handSize(1) - 1;                                     // Maxx part de la main
        d.activate(1, maxx);
        d.settle();
        assertEquals(before + 1, d.handSize(1));
    }

    @Test
    void chaosHunterComesByDiscardingAndStopsTheOpponentBanishing() {
        RealDuel d = turn(2);
        CardInstance hunter = d.hand("Chaos Hunter", 0);
        d.hand("Dark Hole", 0);
        d.monster("Stardust Dragon", 0);
        CardInstance g = d.hand("Guldfaxe of the Nordic Beasts", 1);
        procedure(d, 1, g);
        fire(d, hunter);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, hunter).zone());
        CardInstance v = d.hand("Valkyrie of the Nordic Ascendant", 1);
        d.hand("Tanngrisnir of the Nordic Beasts", 1);
        d.hand("Dverg of the Nordic Alfar", 1);
        d.e.state().moveCard(d.e.state().card(g.uid), ZoneType.GRAVEYARD, 1, -1);
        normal(d, 1, v);
        d.settle();
        assertEquals(1, d.where(1, ZoneType.MONSTER_ZONE, c -> true).size(), "ne peut plus payer en bannissant");
    }

    @Test
    void chaosHunterStopsTheOpponentBanishingWhatTheyDestroyByBattle() {
        RealDuel d = turn(2);
        d.monster("Chaos Hunter", 0);
        CardInstance mine = d.monster("Beaver Warrior", 0), fiend = d.monster("Lesser Fiend", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(fiend.uid, mine.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, mine).zone(), "Lesser Fiend ne peut pas bannir");
    }

    @Test
    void chaosHunterMakesABanishFromFieldCostUnpayable() {
        RealDuel d = turn(2);
        CardInstance gainer = d.monster("Evil HERO Infernal Gainer", 1);
        d.monster("Lesser Fiend", 1);
        assertTrue(d.canUse(1, gainer));
        d.monster("Chaos Hunter", 0);
        assertFalse(d.canUse(1, gainer));
    }
}
