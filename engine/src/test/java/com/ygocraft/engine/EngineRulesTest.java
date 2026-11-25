package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Règles de l'étape 9 : limite de main, fenêtres de phase, rejeu d'attaque. */
class EngineRulesTest {

    /** Piège de test : « Ciblez 1 monstre sur le Terrain ; détruisez-le. » (activable à tout moment). */
    static final CardData BREAKER = CardData.trap(999_001L, "Test Breaker", TrapType.NORMAL, "Target 1 monster on the field; destroy it.");

    static DuelEngine engine(DuelDeck d0, DuelDeck d1) {
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        scripts.register(SimpleScript.of(BREAKER.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE))
                .resolve(ctx -> ctx.destroy(ctx.target(0)))
                .build()));
        DuelEngine e = new DuelEngine(mapRepo(BEAVER_WARRIOR, MYSTIC_HORSEMAN, BREAKER), scripts, DuelConfig.STANDARD, 42L);
        e.start(d0, d1, 0);
        return e;
    }

    static void ok(SubmitResult r) { assertTrue(r.accepted(), () -> "rejected: " + r.errorKey()); }

    static CardInstance inHand(DuelEngine e, int p, CardData card) {
        return e.state().player(p).hand().stream().filter(c -> c.data.id() == card.id()).findFirst().orElse(null);
    }

    @Test
    void handLimitAsksTheTurnPlayerToDiscardInTheEndPhase() {
        DuelEngine e = engine(deckOf(BEAVER_WARRIOR, 40), deckOf(MYSTIC_HORSEMAN, 40));
        ok(e.submit(0, new Action.NextPhase()));                         // tour 1 (5 cartes) → tour 2
        for (int i = 0; i < 3; i++) ok(e.submit(1, new Action.NextPhase()));   // tour 2 : 6 cartes, pas de défausse
        assertEquals(3, e.state().turnNumber());
        for (int i = 0; i < 3; i++) ok(e.submit(0, new Action.NextPhase()));   // tour 3 : 6 cartes
        for (int i = 0; i < 3; i++) ok(e.submit(1, new Action.NextPhase()));   // tour 4 : 7 cartes → défausse
        PendingDecision d = e.pendingDecision();
        PendingDecision.DiscardExcess x = assertInstanceOf(PendingDecision.DiscardExcess.class, d);
        assertEquals(1, x.player());
        assertEquals(1, x.count());
        assertEquals(Phase.END, e.state().phase());
        assertFalse(e.submit(1, new Action.NextPhase()).accepted(), "rien d'autre tant que la défausse n'est pas faite");
        List<Integer> hand = x.handUids();
        assertEquals(DuelEngine.E_DISCARD, e.submit(1, new Action.Discard(hand.subList(0, 2))).errorKey(), "trop de cartes");
        assertEquals(DuelEngine.E_NOT_YOUR_TURN, e.submit(0, new Action.Discard(hand.subList(0, 1))).errorKey());
        SubmitResult r = e.submit(1, new Action.Discard(List.of(hand.getFirst())));
        ok(r);
        assertTrue(r.events().stream().anyMatch(ev -> ev instanceof DuelEvent.CardDiscarded c && c.uid() == hand.getFirst()));
        assertEquals(6, e.state().player(1).hand().size());
        assertEquals(1, e.state().player(1).graveyard().size());
        assertEquals(5, e.state().turnNumber(), "le tour suivant commence après la défausse");
    }

    /** Magie de test : « Retournez face recto tous les monstres face verso. » */
    static final CardData FLIPPER = CardData.spell(999_002L, "Test Flipper", com.ygocraft.engine.card.SpellType.NORMAL,
            "Change all face-down monsters on the field to face-up Defense Position.");

    @Test
    void simultaneousFlipTriggersFollowSegocTurnPlayerFirst() {
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        scripts.register(SimpleScript.of(FLIPPER.id(), EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .resolve(ctx -> {
                    for (CardInstance c : ctx.state().allCards())
                        if (c.zone() == ZoneType.MONSTER_ZONE && !c.isFaceUp())
                            ctx.changePosition(c, com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE);
                })
                .build()));
        List<Long> p0 = new ArrayList<>(Collections.nCopies(20, MAN_EATER_BUG.id()));
        p0.addAll(Collections.nCopies(20, FLIPPER.id()));
        DuelEngine e = new DuelEngine(mapRepo(MAN_EATER_BUG, FLIPPER, BEAVER_WARRIOR), scripts, DuelConfig.STANDARD, 7L);
        e.start(new DuelDeck(p0, List.of()), deckOf(MAN_EATER_BUG, 40), 0);

        CardInstance bug0 = inHand(e, 0, MAN_EATER_BUG);
        assertNotNull(bug0, "la graine donne un Man-Eater Bug à P0");
        ok(e.submit(0, new Action.SetMonster(bug0.uid, List.of())));
        ok(e.submit(0, new Action.NextPhase()));
        passWindows(e);
        CardInstance bug1 = inHand(e, 1, MAN_EATER_BUG);
        ok(e.submit(1, new Action.SetMonster(bug1.uid, List.of())));
        for (int i = 0; i < 3; i++) { ok(e.submit(1, new Action.NextPhase())); passWindows(e); }

        CardInstance flipper = inHand(e, 0, FLIPPER);
        assertNotNull(flipper, "la graine donne un Test Flipper à P0 au tour 3");
        ok(e.submit(0, new Action.Activate(flipper.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));                                  // résolution : les deux Bugs se retournent
        // SEGOC : le déclencheur du joueur du tour est placé en premier (maillon 1), puis celui de l'adversaire
        PendingDecision.PlaceTrigger t0 = assertInstanceOf(PendingDecision.PlaceTrigger.class, e.pendingDecision());
        assertEquals(0, t0.player());
        assertEquals(bug0.uid, t0.trigger().uid());
        ok(e.submit(0, new Action.Activate(bug0.uid, t0.trigger().effectKey(), List.of(bug1.uid))));
        PendingDecision.PlaceTrigger t1 = assertInstanceOf(PendingDecision.PlaceTrigger.class, e.pendingDecision());
        assertEquals(1, t1.player());
        assertEquals(bug1.uid, t1.trigger().uid());
        ok(e.submit(1, new Action.Activate(bug1.uid, t1.trigger().effectKey(), List.of(bug0.uid))));
        assertEquals(2, e.state().chain().size());
        assertEquals(bug1.uid, e.state().chain().top().source().uid, "le maillon de l'adversaire est au sommet : il se résout en premier");
    }

    /** Passe les fenêtres de réponse (de phase ou autres) jusqu'à l'état ouvert du joueur du tour. */
    static int passWindows(DuelEngine e) {
        int windows = 0;
        while (e.pendingDecision() instanceof PendingDecision.RespondWindow w) {
            ok(e.submit(w.player(), new Action.Pass()));
            windows++;
        }
        return windows;
    }

    @Test
    void phaseWindowsOpenOnlyWhenSomeoneCanRespondAndAttackReplays() {
        // P1 : 20 Mystic Horseman + 20 pièges « Breaker », mélange déterministe (graine fixe)
        List<Long> p1 = new ArrayList<>(Collections.nCopies(20, MYSTIC_HORSEMAN.id()));
        p1.addAll(Collections.nCopies(20, BREAKER.id()));
        DuelEngine e = engine(deckOf(BEAVER_WARRIOR, 40), new DuelDeck(p1, List.of()));

        // tour 1 : P0 invoque Beaver Warrior (P1 n'a encore rien de posé : aucune fenêtre de phase)
        CardInstance beaver = inHand(e, 0, BEAVER_WARRIOR);
        ok(e.submit(0, new Action.NormalSummon(beaver.uid, List.of())));
        passWindows(e);
        ok(e.submit(0, new Action.NextPhase()));
        assertEquals(0, passWindows(e), "tour 2 : personne n'a d'effet activable → pas de fenêtre en Draw/Standby");
        assertEquals(Phase.MAIN1, e.state().phase());

        // tour 2 : P1 invoque un Horseman et pose un Breaker
        CardInstance horseman = inHand(e, 1, MYSTIC_HORSEMAN), breaker = inHand(e, 1, BREAKER);
        assertNotNull(horseman, "la graine donne un Horseman en main");
        assertNotNull(breaker, "la graine donne un Breaker en main");
        ok(e.submit(1, new Action.NormalSummon(horseman.uid, List.of())));
        passWindows(e);
        ok(e.submit(1, new Action.SetSpellTrap(breaker.uid)));
        ok(e.submit(1, new Action.NextPhase()));                          // Main 1 → Battle (début : rien d'activable)
        passWindows(e);
        ok(e.submit(1, new Action.NextPhase()));
        passWindows(e);
        ok(e.submit(1, new Action.NextPhase()));                          // → tour 3

        // tour 3 : le Breaker de P1 est activable → fenêtre en Draw Phase, P0 (joueur du tour) d'abord, puis P1
        PendingDecision.RespondWindow draw = assertInstanceOf(PendingDecision.RespondWindow.class, e.pendingDecision());
        assertEquals("draw_phase", draw.trigger());
        assertEquals(0, draw.player(), "le joueur du tour a la priorité en premier");
        assertEquals(Phase.DRAW, e.state().phase());
        ok(e.submit(0, new Action.Pass()));
        PendingDecision.RespondWindow drawP1 = assertInstanceOf(PendingDecision.RespondWindow.class, e.pendingDecision());
        assertEquals(1, drawP1.player(), "puis l'adversaire peut encore répondre");
        assertFalse(drawP1.activatable().isEmpty());
        ok(e.submit(1, new Action.Pass()));
        assertEquals("standby_phase", ((PendingDecision.RespondWindow) e.pendingDecision()).trigger());
        passWindows(e);
        assertEquals(Phase.MAIN1, e.state().phase());

        // Battle Phase : fenêtre de début de Battle Phase, puis attaque de Beaver sur Horseman
        ok(e.submit(0, new Action.NextPhase()));
        assertEquals("battle_start", ((PendingDecision.RespondWindow) e.pendingDecision()).trigger());
        passWindows(e);
        ok(e.submit(0, new Action.DeclareAttack(beaver.uid, horseman.uid)));
        // P1 répond en détruisant son propre Horseman → le nombre de monstres change → rejeu
        ok(e.submit(1, new Action.Activate(breaker.uid, "activate", List.of(horseman.uid))));
        ok(e.submit(0, new Action.Pass()));
        SubmitResult resolved = e.submit(1, new Action.Pass());
        ok(resolved);
        assertTrue(resolved.events().stream().anyMatch(ev -> ev instanceof DuelEvent.AttackReplay r && r.attackerUid() == beaver.uid),
                "rejeu annoncé");
        assertEquals(beaver.uid, e.replayAttacker());
        assertEquals(8000, e.state().player(1).lifePoints(), "pas de dommages : l'attaque n'a pas eu lieu");

        // l'attaquant redéclare : attaque directe (plus de monstre en face)
        ok(e.submit(0, new Action.DeclareAttack(beaver.uid, Action.DeclareAttack.DIRECT)));
        passWindows(e);
        assertEquals(8000 - 1200, e.state().player(1).lifePoints());
        assertEquals(DuelEngine.E_CANNOT_ATTACK,
                e.submit(0, new Action.DeclareAttack(beaver.uid, Action.DeclareAttack.DIRECT)).errorKey(),
                "le rejeu ne donne pas une attaque de plus");
    }
}
