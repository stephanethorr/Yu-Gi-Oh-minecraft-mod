package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.cards.psv.PsvScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.MrlBatchFTest.advanceTo;
import static com.ygocraft.engine.PsvBatchATest.monster;
import static com.ygocraft.engine.PsvBatchCTest.activateWhenPossible;
import static com.ygocraft.engine.PsvBatchCTest.faceUp;
import static com.ygocraft.engine.PsvBatchCTest.setTrap;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Pharaoh's Servant (PSV), lot H : pioches et défausses suivies, verrous, attaques / cibles détournées. */
class PsvBatchHTest {
    static final CardData LIGHTFORCE = CardData.spell(49587034L, "Lightforce Sword", SpellType.NORMAL, "");
    static final CardData APPROPRIATE = CardData.trap(48539234L, "Appropriate", TrapType.CONTINUOUS, "");
    static final CardData REQUISITION = CardData.trap(74923978L, "Forced Requisition", TrapType.CONTINUOUS, "");
    static final CardData REGULATION = CardData.trap(296499L, "The Regulation of Tribe", TrapType.CONTINUOUS, "");
    static final CardData COLD_WAVE = CardData.spell(60682203L, "Cold Wave", SpellType.NORMAL, "");
    static final CardData SHIFT = CardData.trap(59560625L, "Shift", TrapType.NORMAL, "");
    static final CardData DISMISSAL = CardData.trap(54109233L, "Infinite Dismissal", TrapType.CONTINUOUS, "");
    static final CardData POT = CardData.spell(55144522L, "Pot of Greed", SpellType.NORMAL, "");
    static final CardData SWORD = CardData.spell(61854111L, "Legendary Sword", SpellType.EQUIP, "");
    static final CardData LV3 = monster(971L, "Level 3", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 3, 1000, 1000);
    static final CardData LV4 = monster(972L, "Level 4", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.FIEND, 4, 1500, 1000);
    static final CardData BIG = monster(973L, "Big", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 4, 1900, 1000);

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        PsvScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(LIGHTFORCE, APPROPRIATE, REQUISITION, REGULATION, COLD_WAVE, SHIFT, DISMISSAL, POT,
                LV3, LV4, BIG, SWORD, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 31L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static CardInstance inHand(DuelEngine e, CardData d, int p) { return e.state().createCard(d, p, ZoneType.HAND); }

    static int hand(DuelEngine e, int p) { return e.state().player(p).hand().size(); }

    @Test
    void lightforceSwordBanishesFaceDownUntilTheFourthOpponentStandby() {
        DuelEngine e = engine();
        int before = hand(e, 1);
        ok(e.submit(0, new Action.Activate(inHand(e, LIGHTFORCE, 0).uid, "activate", List.of())));
        drain(e);
        assertEquals(before - 1, hand(e, 1));
        CardInstance gone = e.state().allCards().stream().filter(c -> c.owner == 1 && c.zone() == ZoneType.BANISHED).findFirst().orElseThrow();
        assertFalse(gone.isFaceUp(), "bannie face verso");
        advanceTo(e, 6, Phase.MAIN1);                              // 3e Standby Phase de l'adversaire passée
        assertEquals(ZoneType.BANISHED, gone.zone());
        advanceTo(e, 8, Phase.MAIN1);
        assertEquals(ZoneType.HAND, gone.zone(), "4e Standby Phase : retour dans la main");
    }

    @Test
    void appropriateIgnoresTheNormalDrawButAnswersEffectDraws() {
        DuelEngine e = engine();
        CardInstance trap = faceUp(e, APPROPRIATE, 0, 0);
        int mine = hand(e, 0);
        advanceTo(e, 2, Phase.MAIN1);
        assertEquals(mine, hand(e, 0), "la pioche normale ne compte pas");
        ok(e.submit(1, new Action.Activate(inHand(e, POT, 1).uid, "activate", List.of())));
        drain(e);
        assertEquals(mine + 2, hand(e, 0), "une seule fois pour les 2 cartes de Pot of Greed");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, trap.zone());

        DuelEngine f = engine();                                   // carte Posée : son activation ne fait pas piocher
        CardInstance set = setTrap(f, APPROPRIATE, 0, 0);
        int start = hand(f, 0);
        advanceTo(f, 2, Phase.MAIN1);
        assertFalse(set.isFaceUp());
        ok(f.submit(1, new Action.Activate(inHand(f, POT, 1).uid, "activate", List.of())));
        activateWhenPossible(f, 0, set, List.of());
        drain(f);
        assertTrue(set.isFaceUp());
        assertEquals(start, hand(f, 0), "« After that » : pas pour la pioche qui a permis l'activation");
    }

    @Test
    void forcedRequisitionMakesTheOpponentDiscardAsMany() {
        DuelEngine e = engine();
        faceUp(e, REQUISITION, 0, 0);
        for (int i = 0; i < 3; i++) inHand(e, LV4, 0);             // main trop grande : 2 cartes à défausser
        int over = hand(e, 0) - 6;
        assertTrue(over >= 2);
        int theirs = hand(e, 1);
        for (int i = 0; i < 30 && !(e.pendingDecision() instanceof PendingDecision.DiscardExcess); i++) {
            if (e.pendingDecision() instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else ok(e.submit(0, new Action.NextPhase()));
        }
        PendingDecision.DiscardExcess x = assertInstanceOf(PendingDecision.DiscardExcess.class, e.pendingDecision());
        ok(e.submit(0, new Action.Discard(x.handUids().subList(0, x.count()))));
        for (int i = 0; i < 10 && !(e.pendingDecision() instanceof PendingDecision.SelectCards); i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else if (d instanceof PendingDecision.PlaceTrigger t) ok(e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of())));
        }
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(1, q.player(), "c'est l'adversaire qui choisit");
        assertEquals(over, q.min());
        ok(e.submit(1, new Action.Select(q.candidates().subList(0, over))));
        assertEquals(over, e.state().allCards().stream().filter(c -> c.owner == 1 && c.zone() == ZoneType.GRAVEYARD).count());
        assertTrue(hand(e, 1) >= theirs - over);
    }

    @Test
    void regulationOfTribeStopsTheDeclaredTypeAndNeedsATribute() {
        DuelEngine e = engine();
        CardInstance reg = setTrap(e, REGULATION, 0, 0);
        CardInstance fodder = put(e, LV4, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance warrior = put(e, BIG, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance fiend = put(e, LV4, 1, ZoneType.MONSTER_ZONE, 1);
        advanceTo(e, 2, Phase.MAIN1);
        activateWhenPossibleAfterPhase(e, reg);
        for (int i = 0; i < 5 && e.pendingDecision() instanceof PendingDecision.RespondWindow w; i++) ok(e.submit(w.player(), new Action.Pass()));
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertTrue(q.isOption());
        assertEquals(0, q.player());
        ok(e.submit(0, new Action.Select(List.of(q.optionKeys().indexOf("ygocraft.race.warrior")))));
        drain(e);
        advanceTo(e, 2, Phase.BATTLE);
        assertFalse(e.submit(1, new Action.DeclareAttack(warrior.uid, fodder.uid)).accepted(), "Guerrier déclaré : pas d'attaque");
        ok(e.submit(1, new Action.DeclareAttack(fiend.uid, fodder.uid)));
        drain(e);
        CardInstance second = put(e, LV3, 0, ZoneType.MONSTER_ZONE, 2);
        for (int i = 0; i < 60 && !(e.pendingDecision() instanceof PendingDecision.SelectCards s && s.player() == 0); i++) step(e);
        PendingDecision.SelectCards t = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(0, t.min(), "on peut refuser");
        ok(e.submit(0, new Action.Select(List.of(second.uid))));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, second.zone());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, reg.zone());
        advanceTo(e, 5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, reg.zone(), "pas de Sacrifice : détruite");
    }

    private static void step(DuelEngine e) {
        PendingDecision d = e.pendingDecision();
        if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
        else if (d instanceof PendingDecision.PlaceTrigger t) ok(e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of())));
        else if (d instanceof PendingDecision.DiscardExcess x) ok(e.submit(x.player(), new Action.Discard(x.handUids().subList(0, x.count()))));
        else if (d instanceof PendingDecision.SelectCards x) ok(e.submit(x.player(), new Action.Select(x.candidates().subList(0, x.min()))));
        else ok(e.submit(e.state().turnPlayer(), new Action.NextPhase()));
    }

    /** Le joueur dont ce n'est pas le tour n'a la main que dans une fenêtre : on avance jusqu'à la suivante. */
    private static void activateWhenPossibleAfterPhase(DuelEngine e, CardInstance card) {
        for (int i = 0; i < 20; i++) {
            if (e.pendingDecision() instanceof PendingDecision.RespondWindow w && w.player() == 0
                    && e.activatable(0).stream().anyMatch(a -> a.uid() == card.uid)) {
                ok(e.submit(0, new Action.Activate(card.uid, "activate", List.of())));
                return;
            }
            step(e);
        }
        fail("jamais activable");
    }

    @Test
    void coldWaveOnlyAtTheStartOfMainPhaseOneAndUntilYourNextTurn() {
        DuelEngine e = engine();
        CardInstance wave = inHand(e, COLD_WAVE, 0);
        ok(e.submit(0, new Action.NormalSummon(inHand(e, LV4, 0).uid, List.of(), 0)));
        drain(e);
        assertTrue(e.activatable(0).stream().noneMatch(a -> a.uid() == wave.uid), "une action a déjà été faite");

        DuelEngine f = engine();
        CardInstance w2 = inHand(f, COLD_WAVE, 0);
        CardInstance pot = inHand(f, POT, 0);
        CardInstance theirPot = inHand(f, POT, 1);
        CardInstance theirTrap = inHand(f, SHIFT, 1);
        assertTrue(f.activatable(0).stream().anyMatch(a -> a.uid() == pot.uid));
        ok(f.submit(0, new Action.Activate(w2.uid, "activate", List.of())));
        drain(f);
        assertFalse(f.submit(0, new Action.Activate(pot.uid, "activate", List.of())).accepted(), "vous aussi");
        assertEquals(DuelEngine.E_SPELL_TRAPS_LOCKED, f.submit(0, new Action.SetSpellTrap(pot.uid, 0)).errorKey());
        advanceTo(f, 2, Phase.MAIN1);
        assertFalse(f.submit(1, new Action.Activate(theirPot.uid, "activate", List.of())).accepted());
        assertFalse(f.submit(1, new Action.SetSpellTrap(theirTrap.uid, 0)).accepted());
        advanceTo(f, 3, Phase.MAIN1);
        ok(f.submit(0, new Action.SetSpellTrap(inHand(f, SHIFT, 0).uid, 0)));
    }

    @Test
    void shiftMovesAnAttackToAnotherMonster() {
        DuelEngine e = engine();
        CardInstance shift = setTrap(e, SHIFT, 0, 0);
        CardInstance weak = put(e, LV3, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance strong = put(e, BIG, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance attacker = put(e, LV4, 1, ZoneType.MONSTER_ZONE, 0);
        advanceTo(e, 2, Phase.BATTLE);
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, weak.uid)));
        activateWhenPossible(e, 0, shift, List.of(strong.uid));
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, weak.zone());
        assertEquals(ZoneType.GRAVEYARD, attacker.zone(), "1500 contre 1900");
        assertEquals(8000 - 400, e.state().player(1).lifePoints());
    }

    @Test
    void shiftMovesAnOpponentsSpellOnlyToAnAppropriateTarget() {
        DuelEngine e = engine();
        CardInstance shift = setTrap(e, SHIFT, 0, 0);
        CardInstance warrior = put(e, LV3, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance other = put(e, BIG, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance fiend = put(e, LV4, 0, ZoneType.MONSTER_ZONE, 2);
        advanceTo(e, 2, Phase.MAIN1);
        ok(e.submit(1, new Action.Activate(inHand(e, SWORD, 1).uid, "activate", List.of(warrior.uid))));
        PendingDecision.ActivatableEffect a = e.activatable(0).stream().filter(x -> x.uid() == shift.uid).findFirst().orElseThrow();
        assertEquals(List.of(other.uid), a.targetCandidates(), "ni la cible actuelle, ni le Démon (Legendary Sword : Guerrier)");
        ok(e.submit(0, new Action.Activate(shift.uid, "activate", List.of(other.uid))));
        drain(e);
        assertEquals(1000, e.effectiveAtk(warrior));
        assertEquals(1900 + 300, e.effectiveAtk(other), "la Magie s'applique à la nouvelle cible");
        assertEquals(1500, e.effectiveAtk(fiend));
    }

    @Test
    void infiniteDismissalOnlyHitsLowLevelNormalOrFlipSummons() {
        DuelEngine e = engine();
        faceUp(e, DISMISSAL, 1, 0);
        CardInstance old = put(e, LV3, 0, ZoneType.MONSTER_ZONE, 3);     // pas Invoqué ce tour-ci
        CardInstance summoned = inHand(e, LV3, 0);
        ok(e.submit(0, new Action.NormalSummon(summoned.uid, List.of(), 0)));
        drain(e);
        advanceTo(e, 2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, summoned.zone());
        assertEquals(ZoneType.MONSTER_ZONE, old.zone());
        CardInstance four = inHand(e, LV4, 1);
        ok(e.submit(1, new Action.NormalSummon(four.uid, List.of(), 0)));
        drain(e);
        advanceTo(e, 3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, four.zone(), "Niveau 4 : épargné");
    }
}
