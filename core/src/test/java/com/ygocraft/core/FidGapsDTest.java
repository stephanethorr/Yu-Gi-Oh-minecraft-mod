package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité : stats d'origine remplacées (référence EDOPro relue), avec les vraies données ({@link RealDuel}). */
class FidGapsDTest {

    static final String FUSILIER = "Fusilier Dragon, the Dual-Mode Beast";

    // ================================================================== Fusilier Dragon (EDOPro : SET_BASE_ATTACK / SET_BASE_DEFENSE)

    @Test
    void fusilierWithoutTributesHasHalvedOriginalAtkAndDef() {
        RealDuel d = new RealDuel();
        CardInstance fus = d.hand(FUSILIER, 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(fus.uid, List.of()));
        d.settle();
        CardInstance f = d.e.state().card(fus.uid);
        assertEquals(1400, d.e.originalAtk(f), "l'ATK d'origine elle-même vaut 1400, pas 2800 - 1400");
        assertEquals(1000, f.originalDef());
        assertEquals(1400, d.atk(f));
        assertEquals(1000, d.e.effectiveDef(f));
    }

    @Test
    void fusilierSetWithoutTributesIsHalvedWhenFlipSummoned() {
        RealDuel d = new RealDuel();
        CardInstance fus = d.hand(FUSILIER, 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.SetMonster(fus.uid, List.of(), -1));
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(fus.uid));
        d.settle();
        CardInstance f = d.e.state().card(fus.uid);
        assertEquals(1400, d.atk(f));
        assertEquals(1000, d.e.effectiveDef(f));
    }

    @Test
    void fusilierSetWithoutTributesDefendsWith1000WhenAttackedFaceDown() {
        RealDuel d = new RealDuel();
        CardInstance fus = d.hand(FUSILIER, 0);
        CardInstance guardian = d.monster("Celtic Guardian", 1);           // 1400 ATK : bat 1000 DEF, pas 2000
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.SetMonster(fus.uid, List.of(), -1));
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(guardian.uid, fus.uid));
        d.settle();
        assertNull(d.onField(0, FUSILIER), "retourné par l'attaque, il défend avec sa DEF d'origine moitié (1000)");
    }

    @Test
    void fusilierTributeSummonedKeepsFullOriginalStats() {
        RealDuel d = new RealDuel();
        CardInstance fus = d.hand(FUSILIER, 0);
        CardInstance a = d.monster("Mystical Elf", 0), b = d.monster("Mystical Elf", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(fus.uid, List.of(a.uid, b.uid), -1));
        d.settle();
        CardInstance f = d.e.state().card(fus.uid);
        assertEquals(2800, d.e.originalAtk(f));
        assertEquals(2000, f.originalDef());
    }

    // ================================================================== Mokey Mokey Smackdown (EDOPro : effet continu, SET_ATTACK)

    /** Smackdown face recto, une Fée (Mokey Mokey m2) détruite au combat pendant le tour 2 ; renvoie Mokey Mokey m1. */
    private static CardInstance smackdownAfterAFairyFalls(RealDuel d, CardInstance[] smackHolder) {
        CardInstance m1 = d.monster("Mokey Mokey", 0);
        CardInstance m2 = d.monster("Mokey Mokey", 0);
        CardInstance smack = d.hand("Mokey Mokey Smackdown", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, smack);
        d.settle();
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, m2.uid));
        d.settle();
        smackHolder[0] = smack;
        return m1;
    }

    @Test
    void smackdownAlsoPowersUpAMokeyMokeyThatArrivesLaterThisTurn() {
        RealDuel d = new RealDuel();
        CardInstance[] smack = new CardInstance[1];
        CardInstance m1 = smackdownAfterAFairyFalls(d, smack);
        assertEquals(3000, d.atk(m1));
        CardInstance late = d.monster("Mokey Mokey", 0);                  // arrive après la destruction, même tour
        assertEquals(3000, d.atk(late), "EDOPro : SET_ATTACK de terrain, s'applique à chaque Mokey Mokey face recto");
    }

    @Test
    void smackdownEndsWhenItLeavesTheFieldAndAtEndOfTurn() {
        RealDuel d = new RealDuel();
        CardInstance[] smack = new CardInstance[1];
        CardInstance m1 = smackdownAfterAFairyFalls(d, smack);
        d.e.state().moveCard(d.e.state().card(smack[0].uid), ZoneType.GRAVEYARD, 0, -1);
        assertEquals(300, d.atk(m1), "la carte partie, l'ATK redevient 300 (effet continu, pas un maillon résolu)");

        RealDuel d2 = new RealDuel();
        CardInstance m = smackdownAfterAFairyFalls(d2, new CardInstance[1]);
        d2.advanceTo(3, Phase.MAIN1);
        assertEquals(300, d2.atk(m), "jusqu'à la fin du tour seulement");
    }

    // ================================================================== Magical Hats (EDOPro : ni Attribut, ni Type, ni Niveau ; Invoquées)

    /** Le joueur 1 attaque Celtic Guardian ; le joueur 0 répond avec Magical Hats (2 Pot of Greed du Deck), résolue. */
    private static CardInstance hatsResolved(RealDuel d) {
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        CardInstance hats = d.setCard("Magical Hats", 0);
        CardInstance pot1 = d.deck("Pot of Greed", 0), pot2 = d.deck("Pot of Greed", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, celtic.uid));
        MfcBatchATerTest.windowFor(d, 0);
        d.activate(0, hats);
        d.passAll();
        MfcBatchATest.pick(d, celtic);
        MfcBatchATest.pick(d, pot1, pot2);
        return pot1;
    }

    @Test
    void magicalHatsDecoyCanBeTributed() {
        RealDuel d = new RealDuel();
        CardInstance axe = d.hand("Axe of Despair", 0), wall = d.monster("Mystical Elf", 1), typhoon = d.hand("Mystical Space Typhoon", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, axe, wall);
        d.settle();
        hatsResolved(d);
        d.activate(1, typhoon, axe);
        PgdBatchDTest.fire(d, axe, "return");
        CardInstance hat = d.e.state().player(0).monsters().stream().filter(CardInstance::isDisguised).findFirst().orElseThrow();
        d.ok(0, new Action.Select(List.of(hat.uid)));
        d.passAll();
        assertEquals(1, d.where(0, ZoneType.DECK, x -> x.data.name().equals("Axe of Despair")).size());
    }

    @Test
    void magicalHatsCardsHaveNoAttributeTypeOrLevelAndAreRevealed() {
        RealDuel d = new RealDuel();
        CardInstance pot = hatsResolved(d);
        CardInstance hat = d.e.state().player(0).monsters().stream().filter(CardInstance::isDisguised).findFirst().orElseThrow();
        assertNull(hat.data.monster().attribute(), "EDOPro : REMOVE_ATTRIBUTE");
        assertNull(hat.data.monster().race(), "EDOPro : REMOVE_RACE");
        assertEquals(0, hat.data.monster().level(), "EDOPro : STATUS_NO_LEVEL");
        assertTrue(d.log.stream().anyMatch(e -> e instanceof com.ygocraft.engine.event.DuelEvent.CardRevealed r && r.cardId() == pot.data.id()),
                "EDOPro : ConfirmCards à l'adversaire avant le mélange");
    }

    @Test
    void torrentialTributeCanRespondToTheHatsSpecialSummon() {
        RealDuel d = new RealDuel();
        CardInstance torrential = d.setCard("Torrential Tribute", 1);
        hatsResolved(d);
        assertTrue(d.canUse(1, torrential), "EDOPro : EVENT_SPSUMMON_SUCCESS levé par l'Invocation des chapeaux");
    }
}

