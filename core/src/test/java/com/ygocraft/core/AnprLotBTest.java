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

/** Lot B (ANPR, SOVR, HA01, SDWS) : un test de comportement par carte. */
class AnprLotBTest {
    private static final String CORE = "Iron Core of Koa'ki Meiru";

    /** Avance jusqu'à la question posée pendant la End Phase du tour courant (entretien Koa'ki), sinon s'arrête au tour suivant. */
    private static void toUpkeep(RealDuel d) {
        int turn = d.e.state().turnNumber();
        for (int i = 0; i < 100 && d.e.state().turnNumber() == turn; i++) {
            if (d.decision() instanceof PendingDecision.SelectCards) return;
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settleOneForTest();
        }
    }

    /** Termine le tour en détruisant tout monstre à entretien (dernière option). */
    private static void endTurn(RealDuel d) {
        int turn = d.e.state().turnNumber();
        for (int i = 0; i < 100 && d.e.state().turnNumber() == turn; i++) {
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settleOneForTest();
        }
    }

    private static int options(RealDuel d) { return ((PendingDecision.SelectCards) d.decision()).candidates().size(); }

    private static CardInstance equip(RealDuel d, String name, CardInstance monster) {
        CardInstance c = d.hand(name, 0);
        d.activate(0, c, monster);
        d.settle();
        return c;
    }

    // ------------------------------------------------------------------ Koa'ki Meiru

    @Test
    void boulderSearchesACoreOrALowKoakiOnlyWhenDestroyedByBattle() {
        RealDuel d = turn(3);
        CardInstance boulder = d.monster("Koa'ki Meiru Boulder", 0), foe = d.monster("Summoned Skull", 1);
        CardInstance core = d.deck(CORE, 0), low = d.deck("Koa'ki Meiru Drago", 0), high = d.deck("Koa'ki Meiru Maximus", 0);
        attack(d, boulder, foe);
        fire(d, boulder);
        d.passAll();
        var s = (PendingDecision.SelectCards) d.decision();
        assertTrue(s.candidates().containsAll(List.of(core.uid, low.uid)));
        assertFalse(s.candidates().contains(high.uid));
        pick(d, core);
        assertEquals(ZoneType.HAND, zone(d, core));

        RealDuel e = turn(1);
        CardInstance other = e.monster("Koa'ki Meiru Boulder", 0);
        e.deck(CORE, 0);
        e.activate(0, e.hand("Dark Hole", 0));
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, other));
        assertEquals(0, e.where(0, ZoneType.HAND, c -> c.data.name().equals(CORE)).size());
    }

    @Test
    void upkeepSendsACoreRevealsTheRightMonsterOrDestroys() {
        String[][] cases = {{"Koa'ki Meiru Crusader", "Beaver Warrior"}, {"Koa'ki Meiru Speeder", "Fusilier Dragon, the Dual-Mode Beast"},
                {"Koa'ki Meiru Ghoulungulate", "Goblin Zombie"}, {"Koa'ki Meiru Gravirose", "Koa'ki Meiru Gravirose"},
                {"Koa'ki Meiru Beetle", "Chainsaw Insect"}, {"Koa'ki Meiru Sea Panther", "7 Colored Fish"},
                {"Koa'ki Meiru Rooklord", "Dark Blade"}};
        for (String[] k : cases) {
            for (int choice = 0; choice < 3; choice++) {          // 0 = envoyer le Noyau, 1 = révéler, 2 = détruire
                RealDuel d = turn(1);
                emptyHand(d, 0);
                CardInstance m = d.monster(k[0], 0), core = d.hand(CORE, 0), shown = d.hand(k[1], 0);
                toUpkeep(d);
                assertEquals(3, options(d), k[0]);
                option(d, choice);
                if (choice == 1) pick(d, shown);
                d.settle();
                assertEquals(choice == 0 ? ZoneType.GRAVEYARD : ZoneType.HAND, zone(d, core), k[0]);
                assertEquals(choice == 2 ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, zone(d, m), k[0]);
            }
            RealDuel d = turn(1);                                 // rien en main : détruit sans question
            emptyHand(d, 0);
            CardInstance m = d.monster(k[0], 0);
            endTurn(d);
            assertEquals(ZoneType.GRAVEYARD, zone(d, m), k[0]);
        }
    }

    @Test
    void crusaderAddsAKoakiCardAfterKillingAnOpposingMonster() {
        RealDuel d = turn(3);
        CardInstance crusader = d.monster("Koa'ki Meiru Crusader", 0), foe = d.monster("Beaver Warrior", 1);
        CardInstance core = d.grave(CORE, 0);
        attack(d, crusader, foe);
        fire(d, crusader);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, core));
    }

    @Test
    void speederDrawsOnceMoreWhenItDrawsACore() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        d.monster("Koa'ki Meiru Speeder", 0);
        d.hand("Fusilier Dragon, the Dual-Mode Beast", 0);
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        d.deck(CORE, 0);
        d.deck("Beaver Warrior", 0);
        d.deck("Beaver Warrior", 0);
        d.advanceTo(2, Phase.MAIN1);
        int before = d.handSize(0);
        for (int i = 0; i < 100 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) {
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settleOneForTest();
        }
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
        d.settle();
        assertEquals(3, d.e.state().turnNumber());
        assertEquals(before + 2, d.handSize(0));
    }

    @Test
    void tornadoReturnsACoreToDestroyOnlySpecialSummonedMonsters() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance tornado = d.monster("Koa'ki Meiru Tornado", 0), normal = d.monster("Beaver Warrior", 1);
        assertFalse(d.canUse(0, tornado));
        CardInstance core = d.hand(CORE, 0);
        assertFalse(d.canUse(0, tornado), "aucun monstre Invoqué Spécialement");
        CardInstance revived = d.grave("Summoned Skull", 1);
        CardInstance call = d.setCard("Call of the Haunted", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, call, revived);
        d.settle();
        endTurn(d);
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, tornado);
        pickCost(d, core);
        assertEquals(CORE, d.e.state().player(0).deck().getFirst().data.name());
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, revived));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, normal));
    }

    @Test
    void hydroBarrierNegatesNonKoakiEffectMonstersUntilYourNextStandby() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance barrier = d.monster("Koa'ki Meiru Hydro Barrier", 0), mine = d.monster("Koa'ki Meiru Valafar", 0);
        CardInstance gottoms = d.monster("Commander Gottoms, Swordmaster", 1), saber = d.monster("X-Saber Airbellum", 1);
        d.hand(CORE, 0);
        d.hand(CORE, 0);
        assertEquals(2000, d.atk(saber));
        d.activate(0, barrier);
        d.settle();
        assertEquals(1600, d.atk(saber), "Gottoms annulé");
        assertEquals(2100, d.atk(gottoms));
        endTurn(d);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1600, d.atk(saber));
        endTurn(d);
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(2000, d.atk(saber), "Standby Phase de votre prochain tour");
        assertNotNull(mine);
    }

    @Test
    void coreBlasterDestroysLightAndDarkBeforeDamageAndComesBack() {
        RealDuel d = turn(3);
        CardInstance drago = d.monster("Koa'ki Meiru Drago", 0), foe = d.monster("Summoned Skull", 1, DOWN);
        emptyHand(d, 0);
        d.hand(CORE, 0);
        CardInstance blaster = equip(d, "Core Blaster", drago);
        attack(d, drago, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, drago));

        CardInstance earth = d.monster("Chainsaw Insect", 1);
        d.advanceTo(5, Phase.MAIN1);
        attack(d, drago, earth);                                   // TERRE : combat normal, le porteur meurt
        fire(d, blaster);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, drago));
        assertEquals(ZoneType.HAND, zone(d, blaster));
    }

    @Test
    void coreBlasterOnlyEquipsKoakiAndDoesNotReturnWhenItIsDestroyedItself() {
        RealDuel d = turn(1);
        CardInstance drago = d.monster("Koa'ki Meiru Drago", 0), beaver = d.monster("Beaver Warrior", 0);
        CardInstance blaster = d.hand("Core Blaster", 0);
        assertFalse(d.offer(0, blaster).orElseThrow().targetCandidates().contains(beaver.uid));
        d.activate(0, blaster, drago);
        d.settle();
        d.activate(0, d.hand("Mystical Space Typhoon", 0), blaster);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, blaster));
    }

    @Test
    void coreReinforcementRevivesInAttackAndBurnsOnlyInYourEndPhase() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance drago = d.grave("Koa'ki Meiru Drago", 0), trap = d.setCard("Core Reinforcement", 0);
        d.activate(0, trap, drago);
        d.settle();
        assertEquals(ATK, now(d, drago).position());
        endTurn(d);                                                // entretien non payé : détruit pendant votre End Phase
        assertEquals(ZoneType.GRAVEYARD, zone(d, drago));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(8000 - 1900, d.lp(0));
        assertEquals(8000, d.lp(1));
    }

    @Test
    void coreReinforcementAndItsMonsterLeaveTogether() {
        RealDuel d = turn(1);
        CardInstance drago = d.grave("Koa'ki Meiru Drago", 0), trap = d.setCard("Core Reinforcement", 0);
        d.activate(0, trap, drago);
        d.settle();
        d.activate(0, d.hand("Mystical Space Typhoon", 0), trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, drago));
        CardInstance second = d.setCard("Core Reinforcement", 0), again = d.grave("Koa'ki Meiru Doom", 0);
        d.activate(0, second, again);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, second));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void ghoulungulateBanishesAKoakiFromTheGraveyardInsteadOfEffectDestruction() {
        RealDuel d = turn(1);
        CardInstance ghoul = d.monster("Koa'ki Meiru Ghoulungulate", 0), drago = d.monster("Koa'ki Meiru Drago", 0);
        CardInstance food = d.grave("Koa'ki Meiru Doom", 0), food2 = d.grave("Koa'ki Meiru Boulder", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        pick(d, food);
        pick(d, food2);                                            // le 2e est demandé aussi, bien que le duel ait changé
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ghoul));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, drago));
        assertEquals(ZoneType.BANISHED, zone(d, food));
        assertEquals(ZoneType.BANISHED, zone(d, food2));
    }

    @Test
    void ghoulungulateSavesFromBattleOrDeclines() {
        for (boolean save : new boolean[]{true, false}) {
            RealDuel d = turn(3);
            d.monster("Koa'ki Meiru Ghoulungulate", 0);
            CardInstance drago = d.monster("Koa'ki Meiru Drago", 0), foe = d.monster("Summoned Skull", 1);
            CardInstance food = d.grave("Koa'ki Meiru Doom", 0);
            attack(d, drago, foe);
            d.passAll();
            var s = (PendingDecision.SelectCards) d.decision();
            d.ok(0, new Action.Select(save ? List.of(food.uid) : List.of()));
            assertEquals(0, s.min());
            d.settle();
            assertEquals(save ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, drago));
            assertEquals(save ? ZoneType.BANISHED : ZoneType.GRAVEYARD, zone(d, food));
            assertEquals(8000 - 600, d.lp(0), "les dommages restent");
        }
    }

    @Test
    void gravirosesStandbyMillIsOptionalAndOnlyLevel3OrLower() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance rose = d.monster("Koa'ki Meiru Gravirose", 0), core = d.hand(CORE, 0);
        CardInstance low = d.deck("Sangan", 0), high = d.deck("Summoned Skull", 0);
        toUpkeep(d);
        option(d, 0);
        d.settle();
        d.toTrigger(rose);                                        // Standby du tour 3 (pas celle de l'adversaire)
        assertEquals(3, d.e.state().turnNumber());
        fire(d, rose);
        d.passAll();
        var s = (PendingDecision.SelectCards) d.decision();
        assertTrue(s.candidates().contains(low.uid));
        assertFalse(s.candidates().contains(high.uid));
        pick(d, low);
        assertEquals(ZoneType.GRAVEYARD, zone(d, low));
        assertEquals(ZoneType.GRAVEYARD, zone(d, core));
    }

    @Test
    void beetlePutsSpecialSummonedLightAndDarkInDefense() {
        RealDuel d = turn(1);
        d.monster("Koa'ki Meiru Beetle", 0);
        CardInstance dark = d.grave("Summoned Skull", 0), earth = d.grave("Chainsaw Insect", 0);
        CardInstance call = d.setCard("Call of the Haunted", 0), call2 = d.setCard("Call of the Haunted", 0);
        d.activate(0, call, dark);
        d.settle();
        assertEquals(DEF, now(d, dark).position());
        d.activate(0, call2, earth);
        d.settle();
        assertEquals(ATK, now(d, earth).position());
    }

    @Test
    void seaPantherRecyclesASpellOncePerTurn() {
        RealDuel d = turn(1);
        CardInstance panther = d.monster("Koa'ki Meiru Sea Panther", 0), spell = d.grave("Dark Hole", 0), spell2 = d.grave("Raigeki", 0);
        CardInstance core = d.hand(CORE, 0);
        d.hand(CORE, 0);
        d.activate(0, panther, spell);
        pickCost(d, core);
        d.settle();
        assertEquals("Dark Hole", d.e.state().player(0).deck().getFirst().data.name());
        assertEquals(ZoneType.GRAVEYARD, zone(d, core));
        assertFalse(d.canUse(0, panther), "une fois par tour ; " + spell2);
    }

    @Test
    void rooklordIsTributeSummonedWithOneKoakiAndPurgesUpToTwoCards() {
        RealDuel d = turn(1);
        CardInstance lord = d.hand("Koa'ki Meiru Rooklord", 0), fodder = d.monster("Koa'ki Meiru Drago", 0);
        CardInstance banished = d.grave("Koa'ki Meiru Doom", 0);
        CardInstance a = d.monster("Summoned Skull", 1), b = d.setCard("Mirror Force", 1), c = d.monster("Sangan", 1);
        normal(d, 0, lord, fodder);
        fire(d, lord, a, b);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, banished));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, c));

        RealDuel e = turn(1);
        CardInstance two = e.hand("Koa'ki Meiru Rooklord", 0), beaver = e.monster("Beaver Warrior", 0);
        assertFalse(e.submit(0, new Action.NormalSummon(two.uid, List.of(beaver.uid))).accepted(), "un seul Sacrifice non Koa'ki");
    }

    @Test
    void ironCoreArmorWeakensTheOpponentOnlyDuringDamageCalculation() {
        RealDuel d = turn(3);
        CardInstance drago = d.monster("Koa'ki Meiru Drago", 0), foe = d.monster("Giant Orc", 1);   // 1900 contre 2200 - 400
        equip(d, "Iron Core Armor", drago);
        assertEquals(2200, d.atk(foe));
        attack(d, drago, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, drago));
        assertEquals(8000 - 100, d.lp(1));
    }

    @Test
    void ironCoreArmorCanLeaveInsteadOfAnEndPhaseDestructionOnly() {
        for (boolean save : new boolean[]{true, false}) {
            RealDuel d = turn(1);
            emptyHand(d, 0);
            CardInstance drago = d.monster("Koa'ki Meiru Drago", 0), armor = equip(d, "Iron Core Armor", drago);
            for (int i = 0; i < 40 && !(d.decision() instanceof PendingDecision.SelectCards); i++) {
                if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(0, new Action.NextPhase());
                else d.settleOneForTest();
            }
            var s = (PendingDecision.SelectCards) d.decision();
            assertEquals(0, s.min());
            d.ok(0, new Action.Select(save ? List.of(armor.uid) : List.of()));
            d.settle();
            assertEquals(save ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, drago));
            assertEquals(ZoneType.GRAVEYARD, zone(d, armor));
        }
        RealDuel d = turn(1);                                     // hors End Phase : aucune protection
        CardInstance drago = d.monster("Koa'ki Meiru Drago", 0);
        equip(d, "Iron Core Armor", drago);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, drago));
    }

    @Test
    void negaTonNeedsAKoakiAndACoreThenNegatesAndDestroys() {
        RealDuel d = turn(3);
        CardInstance panther = d.monster("Koa'ki Meiru Sea Panther", 1);
        d.grave("Dark Hole", 1);
        d.hand(CORE, 1);
        CardInstance trap = d.setCard("Nega-Ton Corepanel", 0);
        d.monster("Koa'ki Meiru Drago", 0);
        CardInstance tornado = d.monster("Koa'ki Meiru Tornado", 1);
        CardInstance mine = d.monster("Sangan", 0);
        assertFalse(d.canUse(0, trap));
        d.advanceTo(4, Phase.MAIN1);
        CardInstance spell = d.where(1, ZoneType.GRAVEYARD, c -> c.data.name().equals("Dark Hole")).getFirst();
        d.activate(1, panther, spell);
        assertFalse(d.canUse(0, trap), "pas de Noyau au Cimetière");
        d.settle();
        d.hand(CORE, 1);
        endTurn(d);
        d.advanceTo(6, Phase.MAIN1);
        d.grave(CORE, 0);
        d.hand(CORE, 1);
        d.monster("Koa'ki Meiru Drago", 0);                       // le premier n'a pas survécu à son entretien
        CardInstance spell2 = d.grave("Raigeki", 1);
        d.activate(1, panther, spell2);
        var cost = (PendingDecision.SelectCards) d.decision();
        d.ok(1, new Action.Select(List.of(cost.candidates().getFirst())));
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, panther));
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell2));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tornado));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
    }

    @Test
    void maximusOnlyComesFromBanishingACoreFromHandAndDestroysOncePerTurn() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance max = d.hand("Koa'ki Meiru Maximus", 0);
        assertFalse(tryNormal(d, 0, max));
        assertFalse(tryProcedure(d, 0, max), "pas de Noyau en main");
        CardInstance core = d.hand(CORE, 0), a = d.monster("Summoned Skull", 1), b = d.monster("Sangan", 1);
        procedure(d, 0, max, core);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, max));
        assertEquals(ZoneType.BANISHED, zone(d, core));
        d.activate(0, max, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertFalse(d.canUse(0, max));
        CardInstance food = d.hand("Koa'ki Meiru Drago", 0);
        toUpkeep(d);
        pick(d, food);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, max));
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
        assertNotNull(b);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        CardInstance call = d.setCard("Call of the Haunted", 0);
        assertFalse(d.offer(0, call).map(o -> o.targetCandidates().contains(max.uid)).orElse(false), "jamais ressuscité");
    }

    @Test
    void maximusIsDestroyedWithoutFood() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance max = d.monster("Koa'ki Meiru Maximus", 0);
        d.hand("Beaver Warrior", 0);
        endTurn(d);
        assertEquals(ZoneType.GRAVEYARD, zone(d, max));
    }

    // ------------------------------------------------------------------ autres monstres

    @Test
    void shinyBlackBanishesItselfToDestroyALoneOpposingSynchro() {
        RealDuel d = turn(3);
        CardInstance roach = d.grave("Shiny Black \"C\"", 1);
        CardInstance tuner = d.monster("Krebons", 0), other = d.monster("Beaver Warrior", 0);
        CardInstance synchro = extra(d, "Magical Android", 0);
        CardInstance other2 = d.monster("Sangan", 0);
        SynchroTest.synchro(d, synchro, tuner, other2);
        fire(d, roach, synchro);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, roach));
        assertEquals(ZoneType.GRAVEYARD, zone(d, synchro));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    @Test
    void shinyBlackIgnoresYourOwnSynchro() {
        RealDuel d = turn(3);
        CardInstance roach = d.grave("Shiny Black \"C\"", 0);
        CardInstance tuner = d.monster("Krebons", 0), mate = d.monster("Sangan", 0);
        SynchroTest.synchro(d, extra(d, "Magical Android", 0), tuner, mate);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, roach));
    }

    @Test
    void magicatReturnsASpellToTheDeckTopForASpellcasterSynchro() {
        RealDuel d = turn(3);
        CardInstance cat = d.monster("Magicat", 0), tuner = d.monster("Krebons", 0), mage = d.monster("Summoner of Illusions", 0);
        CardInstance spell = d.grave("Raigeki", 0);
        SynchroTest.synchro(d, extra(d, "Arcanite Magician", 0), tuner, cat, mage);
        fire(d, cat, spell);
        d.settle();
        assertEquals("Raigeki", d.e.state().player(0).deck().getFirst().data.name());
    }

    @Test
    void sunnyPixieGains1000OnlyForALightSynchro() {
        for (boolean light : new boolean[]{true, false}) {
            RealDuel d = turn(3);                                  // Sunny Pixie est un Syntoniseur
            CardInstance pixie = d.monster("Sunny Pixie", 0);
            CardInstance other = d.monster(light ? "Summoner of Illusions" : "Dark Blade", 0);
            SynchroTest.synchro(d, extra(d, light ? "Armory Arm" : "Ally of Justice Catastor", 0), pixie, other);
            d.settle();
            assertEquals(light ? 9000 : 8000, d.lp(0));
        }
    }

    @Test
    void stardustXiaolongFollowsStardustDragonAndSurvivesOneBattlePerTurn() {
        RealDuel d = turn(3);
        CardInstance small = d.grave("Stardust Xiaolong", 0);
        CardInstance tuner = d.monster("Junk Synchron", 0), five = d.monster("Gogiga Gagagigo", 0);
        CardInstance dragon = extra(d, "Stardust Dragon", 0);
        d.e.state().moveCard(five, ZoneType.GRAVEYARD, 0, -1);
        CardInstance a = d.monster("Vanity's Fiend", 0);
        d.e.state().moveCard(a, ZoneType.GRAVEYARD, 0, -1);
        CardInstance mate = d.monster("Magical Android", 0);       // Niveau 5 + 3 = 8
        SynchroTest.synchro(d, dragon, tuner, mate);
        fire(d, small);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
        assertEquals(ATK, now(d, small).position());
        CardInstance foe = d.monster("Summoned Skull", 1), foe2 = d.monster("Giant Orc", 1);
        d.toBattle(3);
        attack(d, small, foe);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
        endTurn(d);
        d.toBattle(4);
        attack(d, foe, small);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small), "une fois par tour");
        attack(d, foe2, small);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, small));
    }

    @Test
    void shutendojiOffersOneOfTwoEffectsPerTurn() {
        RealDuel d = turn(1);
        CardInstance oni = d.monster("Shutendoji", 0), a = d.grave("Goblin Zombie", 0), b = d.grave("Skull Servant", 0);
        int hand = d.handSize(0);
        d.activate(0, oni, "feast");
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
        assertEquals(hand + 1, d.handSize(0));
        assertFalse(d.canUse(0, oni), "un seul effet par tour");
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, oni, "return", a);
        d.settle();
        assertEquals("Goblin Zombie", d.e.state().player(0).deck().getFirst().data.name());
    }

    @Test
    void blizzardWarriorMovesTheOpponentsTopCardOrNot() {
        for (boolean bottom : new boolean[]{true, false}) {
            RealDuel d = turn(3);
            CardInstance warrior = d.monster("Blizzard Warrior", 0), foe = d.monster("Mokey Mokey", 1);
            for (CardInstance c : List.copyOf(d.e.state().player(1).deck())) d.e.state().moveCard(c, ZoneType.BANISHED, 1, -1);
            CardInstance top = d.deck("Dark Hole", 1);
            d.deck("Beaver Warrior", 1);
            attack(d, warrior, foe);
            d.toTrigger(warrior);
            var t = (PendingDecision.PlaceTrigger) d.decision();
            d.ok(0, new Action.Activate(warrior.uid, t.trigger().effectKey(), List.of()));
            d.passAll();
            var s = (PendingDecision.SelectCards) d.decision();
            assertEquals(0, s.player());
            assertEquals(List.of(top.uid), s.candidates());
            d.ok(0, new Action.Select(bottom ? List.of(top.uid) : List.of()));
            d.settle();
            var deck = d.e.state().player(1).deck();
            assertEquals("Dark Hole", (bottom ? deck.getLast() : deck.getFirst()).data.name());
        }
    }

    @Test
    void featherizerSendsAGeminiAndDraws() {
        RealDuel d = turn(3);
        CardInstance bird = d.monster("Featherizer", 0), foe = d.monster("Summoned Skull", 1);
        CardInstance gemini = d.deck("Future Samurai", 0);
        int hand = d.handSize(0);
        attack(d, bird, foe);
        fire(d, bird);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gemini));
        assertEquals(hand + 1, d.handSize(0));

        RealDuel e = turn(3);                                     // sans Gemini dans le Deck : rien à activer
        CardInstance b2 = e.monster("Featherizer", 0), f2 = e.monster("Summoned Skull", 1);
        attack(e, b2, f2);
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(e, b2));
    }

    @Test
    void metaboSharkShufflesTwoFishOnNormalSummon() {
        RealDuel d = turn(1);
        CardInstance shark = d.hand("Metabo-Shark", 0), a = d.grave("7 Colored Fish", 0), b = d.grave("Metabo-Shark", 0);
        normal(d, 0, shark);
        fire(d, shark, a, b);
        d.settle();
        assertEquals(0, d.graveSize(0));
        assertEquals(1, d.where(0, ZoneType.DECK, c -> c.data.name().equals("7 Colored Fish")).size());
        assertEquals(1, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Metabo-Shark")).size());

        RealDuel e = turn(1);                                     // un seul Poisson : pas de déclencheur
        CardInstance s2 = e.hand("Metabo-Shark", 0);
        e.grave("7 Colored Fish", 0);
        normal(e, 0, s2);
        e.settle();
        assertEquals(1, e.graveSize(0));
    }

    @Test
    void energyBraveryProtectsOnlyAwakenedGeminiFromEffects() {
        RealDuel d = turn(1);
        d.monster("Energy Bravery", 0);
        CardInstance awake = d.monster("Future Samurai", 0), asleep = d.monster("Dark Valkyria", 0);
        awake.unlockGemini();
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, awake));
        assertEquals(ZoneType.GRAVEYARD, zone(d, asleep));
    }

    @Test
    void geminiSparkTributesALevel4GeminiDestroysAndDraws() {
        RealDuel d = turn(1);
        CardInstance spark = d.setCard("Gemini Spark", 0), gem = d.monster("Future Samurai", 0), foe = d.monster("Summoned Skull", 1);
        CardInstance big = d.monster("Phoenix Gearfried", 0);
        int hand = d.handSize(0);
        var offer = d.offer(0, spark).orElseThrow();
        d.ok(0, new Action.Activate(spark.uid, offer.effectKey(), List.of()));
        for (int i = 0; i < 4 && d.decision() instanceof PendingDecision.SelectCards s; i++) {
            if (s.candidates().contains(gem.uid)) {
                assertFalse(s.candidates().contains(big.uid), "Niveau 4 seulement");
                d.ok(0, new Action.Select(List.of(gem.uid)));
            } else d.ok(0, new Action.Select(List.of(foe.uid)));
        }
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gem));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void gottomsBoostsYourSabers() {
        RealDuel d = turn(1);
        CardInstance saber = d.monster("X-Saber Airbellum", 0), foe = d.monster("X-Saber Airbellum", 1), beaver = d.monster("Beaver Warrior", 0);
        CardInstance gottoms = d.monster("Commander Gottoms, Swordmaster", 0);
        assertEquals(2000, d.atk(saber));
        assertEquals(1600, d.atk(foe));
        assertEquals(1200, d.atk(beaver));
        assertEquals(2100, d.atk(gottoms));
    }

    @Test
    void advanceDrawTributesALevel8ForTwoCards() {
        RealDuel d = turn(1);
        CardInstance draw = d.hand("Advance Draw", 0);
        d.monster("Summoned Skull", 0);
        assertFalse(d.canUse(0, draw));
        CardInstance big = d.monster("Blue-Eyes White Dragon", 0);
        int hand = d.handSize(0);
        d.activate(0, draw);
        pickCost(d, big);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
        assertEquals(hand + 1, d.handSize(0));
    }

    private static void pickCost(RealDuel d, CardInstance c) {
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(List.of(c.uid)));
    }

    // ------------------------------------------------------------------ fuzz

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Koa'ki Meiru Boulder", "Koa'ki Meiru Crusader", "Koa'ki Meiru Speeder", "Koa'ki Meiru Tornado",
                "Koa'ki Meiru Hydro Barrier", "Core Blaster", "Core Reinforcement", "Koa'ki Meiru Ghoulungulate", "Koa'ki Meiru Gravirose",
                "Koa'ki Meiru Beetle", "Koa'ki Meiru Sea Panther", "Koa'ki Meiru Rooklord", "Iron Core Armor", "Nega-Ton Corepanel",
                "Koa'ki Meiru Maximus", CORE, CORE, CORE, "Shiny Black \"C\"", "Stardust Xiaolong", "Shutendoji", "Magicat",
                "Blizzard Warrior", "Featherizer", "Metabo-Shark", "Sunny Pixie", "Energy Bravery", "Gemini Spark",
                "Commander Gottoms, Swordmaster", "Advance Draw", "Future Samurai", "Krebons", "Goblin Zombie", "7 Colored Fish",
                "Dark Hole", "Call of the Haunted", "X-Saber Airbellum"};
        List<Long> extra = new ArrayList<>();
        for (String n : new String[]{"Magical Android", "Armory Arm", "Arcanite Magician", "Stardust Dragon"}) extra.add(RealDuel.card(n).id());
        FocusFuzzTest.run(250, 820_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new DuelDeck(ids, extra);
        });
    }
}
