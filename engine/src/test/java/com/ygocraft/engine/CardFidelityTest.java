package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Interactions exactes (étape 22d) : timing officiel des effets corrigés, un test par correction. */
class CardFidelityTest {
    static CardData eff(long id, String name, MonsterRace race, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.DARK, race, 4, atk, def), "");
    }

    static final CardData JUGGLER = eff(70138455L, "Blast Juggler", MonsterRace.MACHINE, 800, 900);
    static final CardData DARK_ELF = eff(21417692L, "Dark Elf", MonsterRace.SPELLCASTER, 2000, 800);
    static final CardData LIZARD = eff(55875323L, "Electric Lizard", MonsterRace.THUNDER, 850, 800);
    static final CardData FAKE_TRAP = CardData.trap(3027001L, "Fake Trap", com.ygocraft.engine.card.TrapType.NORMAL, "");
    static final CardData OTHER_TRAP = CardData.trap(9L, "Some Trap", com.ygocraft.engine.card.TrapType.NORMAL, "");
    static final CardData DARK_HOLE = CardData.spell(53129443L, "Dark Hole", com.ygocraft.engine.card.SpellType.NORMAL, "");
    static final CardData BIG = CardData.monster(32L, "Big", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.LIGHT,
            MonsterRace.DRAGON, 4, 1900, 1000), "");
    static final CardData WEAK = CardData.monster(31L, "Weak", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH,
            MonsterRace.BEAST, 2, 700, 500), "");

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(JUGGLER, DARK_ELF, WEAK, LIZARD, FAKE_TRAP, OTHER_TRAP, DARK_HOLE, BIG, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 9L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static boolean canActivate(DuelEngine e, int player, CardInstance c) {
        return e.activatable(player).stream().anyMatch(a -> a.uid() == c.uid);
    }

    @Test
    void blastJugglerIsAnIgnitionEffectUsableOnlyDuringYourStandbyPhase() {
        DuelEngine e = engine();
        CardInstance juggler = put(e, JUGGLER, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance weak1 = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance weak2 = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 1);
        assertFalse(canActivate(e, 0, juggler), "pas en Main Phase");
        // jusqu'à la Standby Phase du tour 3 (P0) : la fenêtre de phase s'ouvre parce que Blast Juggler peut s'activer
        boolean reached = false;
        for (int i = 0; i < 80 && !reached; i++) {
            PendingDecision d = e.pendingDecision();
            if (e.state().turnNumber() == 3 && e.state().phase() == Phase.STANDBY
                    && d instanceof PendingDecision.RespondWindow w && w.player() == 0) { reached = true; break; }
            if (e.state().turnNumber() == 2 && e.state().phase() == Phase.STANDBY && d instanceof PendingDecision.RespondWindow w2)
                assertFalse(canActivate(e, w2.player(), juggler), "pas pendant la Standby Phase adverse");
            if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else if (d instanceof PendingDecision.DiscardExcess x) ok(e.submit(x.player(), new Action.Discard(x.handUids().subList(0, x.count()))));
            else ok(e.submit(e.state().turnPlayer(), new Action.NextPhase()));
        }
        assertTrue(reached, "la Standby Phase du tour 3 offre une fenêtre");
        assertTrue(canActivate(e, 0, juggler));
        ok(e.submit(0, new Action.Activate(juggler.uid, "juggle", List.of(weak1.uid, weak2.uid))));
        assertEquals(ZoneType.GRAVEYARD, juggler.zone(), "se sacrifie comme coût");
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, weak1.zone());
        assertEquals(ZoneType.GRAVEYARD, weak2.zone(), "détruit 2 monstres face recto de 1000 ATK ou moins");
        assertEquals(Phase.MAIN1, e.state().phase(), "le tour continue après la Standby Phase");
    }

    @Test
    void darkElfPaysItsAttackCostAtDeclarationWithoutAChain() {
        DuelEngine e = engine();
        CardInstance elf = put(e, DARK_ELF, 0, ZoneType.MONSTER_ZONE, 0);
        toBattle(e);
        int before = e.state().player(0).lifePoints();
        ok(e.submit(0, new Action.DeclareAttack(elf.uid, Action.DeclareAttack.DIRECT)));
        assertEquals(before - 1000, e.state().player(0).lifePoints(), "coût payé dès la déclaration, avant toute réponse");
        assertTrue(e.state().chain().isEmpty(), "un coût d'attaque n'utilise pas la chaîne");
        drain(e);
        assertEquals(8000 - 2000, e.state().player(1).lifePoints());

        DuelEngine f = engine();
        CardInstance elf2 = put(f, DARK_ELF, 0, ZoneType.MONSTER_ZONE, 0);
        toBattle(f);
        com.ygocraft.engine.state.StateTestAccess.setLifePoints(f.state().player(0), 900);
        assertFalse(f.submit(0, new Action.DeclareAttack(elf2.uid, Action.DeclareAttack.DIRECT)).accepted(),
                "moins de 1000 LP : impossible d'attaquer");
        assertEquals(900, f.state().player(0).lifePoints());
    }

    @Test
    void electricLizardAppliesAfterTheBattleEvenWhenDestroyed() {
        DuelEngine e = engine();
        CardInstance lizard = put(e, LIZARD, 1, ZoneType.MONSTER_ZONE, 0);
        lizard.setPosition(com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance big = put(e, BIG, 0, ZoneType.MONSTER_ZONE, 0);
        toBattle(e);
        ok(e.submit(0, new Action.DeclareAttack(big.uid, lizard.uid)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, lizard.zone(), "retourné puis détruit au combat");
        MrdBatchDTest.advanceTo(e, 5);
        ok(e.submit(0, new Action.NextPhase()));
        settle(e);
        assertFalse(e.submit(0, new Action.DeclareAttack(big.uid, Action.DeclareAttack.DIRECT)).accepted(),
                "l'effet s'applique même si Electric Lizard a été détruit par ce combat");
    }

    @Test
    void fakeTrapOnlyAnswersAnEffectThatWouldDestroyATrap() {
        DuelEngine e = engine();
        CardInstance fake = put(e, FAKE_TRAP, 1, ZoneType.SPELL_TRAP_ZONE, 0);
        fake.setFaceUp(false);
        fake.setTurnPlaced(-1);
        put(e, OTHER_TRAP, 1, ZoneType.SPELL_TRAP_ZONE, 1).setFaceUp(false);
        put(e, BEAVER_WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance hole = e.state().createCard(DARK_HOLE, 0, ZoneType.HAND);
        ok(e.submit(0, new Action.Activate(hole.uid, "activate", List.of())));
        assertFalse(canActivate(e, 1, fake), "Dark Hole ne détruit pas de Piège : Fake Trap ne peut pas répondre");
    }

    @Test
    void monsterRebornRespectsSummonConditionsAndLetsYouChooseThePosition() {
        CardData reborn = CardData.spell(83764718L, "Monster Reborn", com.ygocraft.engine.card.SpellType.NORMAL, "");
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(reborn, MrdBatchFTest.GATE, BIG, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 9L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        CardInstance gate = e.state().createCard(MrdBatchFTest.GATE, 0, ZoneType.HAND);
        e.state().moveCard(gate, ZoneType.GRAVEYARD, 0, -1);                     // défaussé : jamais Invoqué correctement
        CardInstance big = put(e, BIG, 1, ZoneType.MONSTER_ZONE, 0);
        e.state().moveCard(big, ZoneType.GRAVEYARD, 1, -1);
        CardInstance card = e.state().createCard(reborn, 0, ZoneType.HAND);
        assertFalse(e.submit(0, new Action.Activate(card.uid, "activate", List.of(gate.uid))).accepted(),
                "Gate Guardian doit d'abord être Invoqué par sa procédure");
        ok(e.submit(0, new Action.Activate(card.uid, "activate", List.of(big.uid))));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
        PendingDecision.SelectCards pos = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals("ygocraft.select.position", pos.promptKey());
        ok(e.submit(0, new Action.Select(List.of(1))));                    // option 1 = Défense
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, big.zone());
        assertEquals(0, big.controller(), "Invoqué de votre côté, depuis le Cimetière adverse");
        assertEquals(com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE, big.position());
    }
}
