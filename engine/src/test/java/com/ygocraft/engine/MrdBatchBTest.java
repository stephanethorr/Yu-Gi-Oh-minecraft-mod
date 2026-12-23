package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Metal Raiders, lot B : effets déclenchés (vrais IDs). */
class MrdBatchBTest {
    static CardData eff(long id, String name, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.DARK, MonsterRace.FIEND, 4, atk, def), "");
    }

    static final CardData MASKED_SORCERER = eff(10189126L, "Masked Sorcerer", 900, 1400);
    static final CardData SANGAN = eff(26202165L, "Sangan", 1000, 600);
    static final CardData DREAM_CLOWN = eff(13215230L, "Dream Clown", 1200, 900);
    static final CardData UNHAPPY_MAIDEN = eff(51275027L, "The Unhappy Maiden", 0, 100);
    static final CardData BIG = CardData.monster(3L, "Big", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.LIGHT,
            MonsterRace.DRAGON, 7, 2500, 2000), "");
    static final CardData ROBBIN_GOBLIN = CardData.trap(88279736L, "Robbin' Goblin", TrapType.CONTINUOUS, "");
    static final CardData DARK_HOLE = CardData.spell(53129443L, "Dark Hole", SpellType.NORMAL, "");

    static DuelEngine engine(List<CardData> deck0) {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(MASKED_SORCERER, SANGAN, DREAM_CLOWN, UNHAPPY_MAIDEN, BIG, ROBBIN_GOBLIN, DARK_HOLE,
                BEAVER_WARRIOR), s, DuelConfig.STANDARD, 6L);
        List<Long> d = new ArrayList<>();
        for (CardData c : deck0) d.add(c.id());
        while (d.size() < 40) d.add(BEAVER_WARRIOR.id());
        e.start(new DuelDeck(d, List.of()), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    /** Résout tout ce qui est en attente : fenêtres (passer), déclencheurs (activer), choix (premiers candidats). */
    static void drain(DuelEngine e) {
        for (int i = 0; i < 60; i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else if (d instanceof PendingDecision.PlaceTrigger t)
                ok(e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), t.trigger().targetCandidates().subList(0, t.trigger().minTargets()))));
            else if (d instanceof PendingDecision.SelectCards x) ok(e.submit(x.player(), new Action.Select(x.candidates().subList(0, x.min()))));
            else return;
        }
    }

    @Test
    void battleDamageTriggersAndRobbinGoblin() {
        DuelEngine e = engine(List.of());
        CardInstance sorcerer = put(e, MASKED_SORCERER, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance goblin = put(e, ROBBIN_GOBLIN, 0, ZoneType.SPELL_TRAP_ZONE, 0);
        goblin.setFaceUp(true);                                                                  // Piège Continu déjà activé
        toBattle(e);
        int hand0 = e.state().player(0).hand().size(), hand1 = e.state().player(1).hand().size();
        ok(e.submit(0, new Action.DeclareAttack(sorcerer.uid, Action.DeclareAttack.DIRECT)));
        drain(e);
        assertEquals(8000 - 900, e.state().player(1).lifePoints());
        assertEquals(hand0 + 1, e.state().player(0).hand().size(), "Masked Sorcerer : pioche 1");
        assertEquals(hand1 - 1, e.state().player(1).hand().size(), "Robbin' Goblin : défausse 1 au hasard");
        assertEquals(1, e.state().player(1).graveyard().size());
        assertTrue(goblin.isFaceUp());
    }

    @Test
    void searchedCardIsRevealedAndGraveyardOrderIsPublic() {
        DuelEngine e = engine(List.of(BIG, BIG, MASKED_SORCERER));
        CardInstance sangan = put(e, SANGAN, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance hole = e.state().createCard(DARK_HOLE, 0, ZoneType.HAND);
        ok(e.submit(0, new Action.Activate(hole.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, e.pendingDecision());
        List<com.ygocraft.engine.event.DuelEvent> events = new java.util.ArrayList<>();
        events.addAll(e.submit(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of())).events());
        for (int i = 0; i < 60; i++) {
            PendingDecision d = e.pendingDecision();
            SubmitResult r;
            if (d instanceof PendingDecision.RespondWindow w) r = e.submit(w.player(), new Action.Pass());
            else if (d instanceof PendingDecision.SelectCards x) r = e.submit(x.player(), new Action.Select(x.candidates().subList(0, x.min())));
            else break;
            ok(r);
            events.addAll(r.events());
        }
        var reveal = events.stream().filter(ev -> ev instanceof com.ygocraft.engine.event.DuelEvent.CardRevealed)
                .map(ev -> (com.ygocraft.engine.event.DuelEvent.CardRevealed) ev).toList();
        assertEquals(1, reveal.size(), "la carte cherchée dans le Deck est montrée à l'adversaire");
        CardInstance searched = e.state().card(reveal.getFirst().uid());
        assertEquals(ZoneType.HAND, searched.zone());
        assertEquals(searched.data.id(), reveal.getFirst().cardId());
        assertEquals(0, reveal.getFirst().player());
        // vue de l'adversaire : la carte en main reste cachée (seul l'événement la montre)
        var oppView = e.viewFor(1);
        assertTrue(oppView.cards().stream().filter(c -> c.uid() == searched.uid).allMatch(c -> c.hidden()));
        // ordre du Cimetière public : Sangan (détruit) puis Dark Hole (résolu) — le dessus = la dernière carte envoyée
        var gy = oppView.cards().stream().filter(c -> c.zone() == ZoneType.GRAVEYARD && c.controller() == 0)
                .sorted(java.util.Comparator.comparingInt(com.ygocraft.engine.state.CardView::sequence)).toList();
        List<CardInstance> real = e.state().player(0).graveyard();
        assertEquals(real.size(), gy.size());
        for (int i = 0; i < gy.size(); i++) {
            assertEquals(i, gy.get(i).sequence());
            assertEquals(real.get(i).uid, gy.get(i).uid());
        }
        assertEquals(sangan.uid, gy.getFirst().uid(), "Sangan est envoyé avant Dark Hole");
        assertEquals(hole.uid, gy.getLast().uid(), "Dark Hole (dernière carte envoyée) est sur le dessus");
    }

    @Test
    void sanganSearchesAMonsterWith1500OrLessAtkWhenSentToTheGraveyard() {
        DuelEngine e = engine(List.of(BIG, BIG, MASKED_SORCERER));
        CardInstance sangan = put(e, SANGAN, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance hole = e.state().createCard(DARK_HOLE, 0, ZoneType.HAND);
        ok(e.submit(0, new Action.Activate(hole.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
        assertEquals(ZoneType.GRAVEYARD, sangan.zone());
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, e.pendingDecision(), "Sangan se déclenche depuis le Cimetière");
        ok(e.submit(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), t.trigger().targetCandidates().subList(0, t.trigger().minTargets()))));
        drain(e);
        // le choix ne proposait que des monstres à 1500 ATK ou moins (pas « Big » à 2500)
        assertTrue(e.state().player(0).hand().stream().noneMatch(c -> c.data.id() == BIG.id()));
        assertTrue(e.state().player(0).deck().stream().filter(c -> c.data.id() == BIG.id()).count() == 2);
    }

    @Test
    void dreamClownDestroysWhenSwitchedToDefense() {
        DuelEngine e = engine(List.of());
        CardInstance clown = put(e, DREAM_CLOWN, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance victim = put(e, BEAVER_WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        ok(e.submit(0, new Action.ChangePosition(clown.uid)));
        drain(e);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, clown.position());
        assertEquals(ZoneType.GRAVEYARD, victim.zone(), "Attaque → Défense : détruit 1 monstre adverse");
        ok(e.submit(0, new Action.NextPhase()));
        settle(e);
    }

    @Test
    void unhappyMaidenEndsTheBattlePhase() {
        DuelEngine e = engine(List.of());
        put(e, UNHAPPY_MAIDEN, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance attacker = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance second = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 1);
        toBattle(e);
        CardInstance maiden = e.state().player(1).monsters().getFirst();
        ok(e.submit(0, new Action.DeclareAttack(attacker.uid, maiden.uid)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, maiden.zone());
        assertEquals(Phase.MAIN2, e.state().phase(), "la Battle Phase se termine immédiatement");
        assertNotEquals(true, e.submit(0, new Action.DeclareAttack(second.uid, Action.DeclareAttack.DIRECT)).accepted());
    }
}
