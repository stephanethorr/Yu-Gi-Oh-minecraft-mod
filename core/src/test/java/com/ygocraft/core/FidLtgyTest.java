package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Fidélité LTGY / NUMH : les écarts fermés après le lot. */
class FidLtgyTest {

    private static final String TOKEN = "Mecha Phantom Beast Tetherwolf";

    private static boolean negated(RealDuel d, CardInstance c) {
        try {
            var m = com.ygocraft.engine.DuelEngine.class.getDeclaredMethod("effectsNegated", CardInstance.class);
            m.setAccessible(true);
            return (boolean) m.invoke(d.e, c);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    @Test
    void aerialRechargeUpkeepFormsNoChainAndCannotBeAnswered() {
        RealDuel d = turn(3);
        CardInstance r = field(d, "Aerial Recharge", 0);
        CardInstance fuel = d.monster(TOKEN, 0);
        d.setCard("Mystical Space Typhoon", 1);
        d.ok(0, new Action.NextPhase());                                 // Battle Phase ou End Phase
        d.toQuestion();
        assertEquals(Phase.END, d.e.state().phase(), "question directe, sans fenêtre de réponse");
        assertTrue(d.e.state().chain().isEmpty(), "aucun maillon");
        d.choose(fuel);
        assertEquals(ZoneType.GRAVEYARD, zone(d, fuel));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, r));
    }

    @Test
    void aerialRechargeIsSentWithoutFuelEvenWhenTrapsAreNegated() {
        RealDuel d = turn(3);
        CardInstance r = field(d, "Aerial Recharge", 0);
        field(d, "Royal Decree", 1);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, r));
    }

    @Test
    void aerialRechargeSummonsItsTokenOnTheOpponentsTurnToo() {
        RealDuel d = turn(3);
        CardInstance r = field(d, "Aerial Recharge", 0);
        d.monster(TOKEN, 0);
        d.ok(0, new Action.NextPhase());
        d.toQuestion();
        d.choose(d.e.state().player(0).monsters().getFirst());          // entretien de notre End Phase
        d.advanceTo(4, Phase.MAIN1);
        d.untilOffered(0, r);
        assertEquals(1, d.e.state().turnPlayer(), "Effet Rapide pendant le tour adverse");
    }

    @Test
    void abyssbalaenNeedsItsDiscardsToReachTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance whale = d.hand("Mermail Abyssbalaen", 0);
        for (String n : List.of("Mermail Abysslinde", "Mermail Abyssgunde", "Mermail Abysspike", "Mermail Abyssturge")) d.hand(n, 0);
        assertTrue(d.canUse(0, whale));
        field(d, "Macro Cosmos", 1);
        assertFalse(d.canUse(0, whale), "le coût les enverrait au Banni");
    }

    @Test
    void zerofyneForgetsASpellTurnedFaceDownAndRevealedAgain() {
        RealDuel d = turn(3);
        CardInstance z = d.summonedMonster("Ice Beast Zerofyne", 0);
        for (int i = 0; i < 2; i++) d.e.state().moveCard(d.hand("Kuriboh", 0), ZoneType.OVERLAY, 0, z.uid);
        CardInstance banner = field(d, "Banner of Courage", 1);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        d.activate(0, z);
        d.settle();
        assertTrue(negated(d, banner));
        banner.setFaceUp(false);
        banner.setFaceUp(true);
        assertFalse(negated(d, banner), "remise face verso : ce n'est plus la carte annulée");
    }

    @Test
    void stoicChallengeFallsWithTheLastMaterialAndTakesItsMonster() {
        RealDuel d = turn(3);
        CardInstance host = d.summonedMonster("Ice Beast Zerofyne", 0);
        d.e.state().moveCard(d.hand("Kuriboh", 0), ZoneType.OVERLAY, 0, host.uid);
        CardInstance eq = d.equip("Stoic Challenge", 0, host);
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.e.state().moveCard(host.overlayUnits().getFirst(), ZoneType.GRAVEYARD, 0, -1);
        d.hand("Kuriboh", 0);
        d.activate(0, mst, field(d, "Gravity Bind", 1));      // une action : le moteur revérifie l'équipement
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, eq));
        assertEquals(ZoneType.GRAVEYARD, zone(d, host), "EDOPro : « destroy the equipped monster »");
    }

    @Test
    void counterpunchIsOncePerTurnFromHandAndGraveyardTogether() {
        RealDuel d = turn(3);
        CardInstance boxer = d.monster("Battlin' Boxer Headgeared", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance inGrave = d.grave("Battlin' Boxer Counterpunch", 0), inHand = d.hand("Battlin' Boxer Counterpunch", 0);
        attack(d, boxer, foe);
        d.untilOffered(0, inGrave);
        assertTrue(d.canUse(0, inHand));
        d.activate(0, inGrave);
        d.settle();
        assertFalse(d.canUse(0, inHand), "une fois par tour, main ou Cimetière");
    }

    @Test
    void cheerGirlBurnsWhenTheDestroyedMonsterWasOnlyControlledByTheOpponent() {
        RealDuel d = turn(3);
        CardInstance girl = d.summonedMonster("CXyz Dark Fairy Cheer Girl", 0);
        d.e.state().moveCard(d.hand("Fairy Cheer Girl", 0), ZoneType.OVERLAY, 0, girl.uid);
        CardInstance mine = d.monster("Kuriboh", 0);
        d.e.state().switchControl(mine, 1);                              // notre carte, contrôlée par l'adversaire
        d.hand("Celtic Guardian", 0);
        attack(d, girl, mine);
        d.toTrigger(girl);
    }
}
