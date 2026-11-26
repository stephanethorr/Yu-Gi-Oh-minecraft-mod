package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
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
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Spell Ruler (MRL), lot E (vrais IDs). */
class MrlBatchETest {
    static CardData mon(long id, String name, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.EARTH, MonsterRace.WARRIOR, 3, atk, def), "");
    }

    static final CardData TOLL = CardData.spell(82003859L, "Toll", SpellType.CONTINUOUS, "");
    static final CardData SERVANT = CardData.spell(16762927L, "Gravekeeper's Servant", SpellType.CONTINUOUS, "");
    static final CardData MEGAMORPH = CardData.spell(22046459L, "Megamorph", SpellType.EQUIP, "");
    static final CardData EATGABOON = CardData.trap(42578427L, "Eatgaboon", TrapType.NORMAL, "");
    static final CardData PAINFUL = CardData.spell(74191942L, "Painful Choice", SpellType.NORMAL, "");
    static final CardData GIANT_GERM = mon(95178994L, "Giant Germ", 1000, 100);
    static final CardData KARATE_MAN = mon(23289281L, "Karate Man", 1000, 1000);
    static final CardData HIRO = mon(81863068L, "Hiro's Shadow Scout", 650, 500);
    static final CardData WEAK = CardData.monster(30L, "Weak", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH,
            MonsterRace.WARRIOR, 2, 400, 400), "");
    static final CardData BIG = CardData.monster(31L, "Big", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.FIRE,
            MonsterRace.WARRIOR, 4, 1900, 1000), "");
    static final CardData POT = CardData.spell(55144522L, "Pot of Greed", SpellType.NORMAL, "");

    static DuelEngine engine(List<CardData> deck0, List<CardData> deck1) {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(TOLL, SERVANT, MEGAMORPH, EATGABOON, PAINFUL, GIANT_GERM, KARATE_MAN, HIRO, WEAK, BIG, POT,
                BEAVER_WARRIOR), s, DuelConfig.STANDARD, 9L);
        e.start(deck(deck0), deck(deck1), 0);
        return e;
    }

    static DuelDeck deck(List<CardData> first) {
        List<Long> d = new ArrayList<>();
        for (CardData c : first) d.add(c.id());
        while (d.size() < 40) d.add(BEAVER_WARRIOR.id());
        return new DuelDeck(d, List.of());
    }

    static CardInstance inHand(DuelEngine e, CardData d, int p) { return e.state().createCard(d, p, ZoneType.HAND); }

    static void toMyBattle(DuelEngine e) {
        ok(e.submit(0, new Action.NextPhase()));
        drain(e);
        for (int i = 0; i < 3; i++) { ok(e.submit(1, new Action.NextPhase())); drain(e); }
        ok(e.submit(0, new Action.NextPhase()));
        drain(e);
    }

    @Test
    void tollMakesTheAttackerPay500AndServantMillsTheAttacker() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance attacker = put(e, BIG, 0, ZoneType.MONSTER_ZONE, 0);
        ok(e.submit(0, new Action.Activate(inHand(e, TOLL, 0).uid, "activate", List.of())));
        drain(e);
        // Gravekeeper's Servant du joueur 1 : posée et activée pendant son tour
        ok(e.submit(0, new Action.NextPhase()));
        drain(e);
        ok(e.submit(1, new Action.Activate(inHand(e, SERVANT, 1).uid, "activate", List.of())));
        drain(e);
        for (int i = 0; i < 3; i++) { ok(e.submit(1, new Action.NextPhase())); drain(e); }
        ok(e.submit(0, new Action.NextPhase()));
        drain(e);
        int deck = e.state().player(0).deck().size(), gy = e.state().player(0).graveyard().size();
        ok(e.submit(0, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT)));
        drain(e);
        assertEquals(8000 - 500, e.state().player(0).lifePoints(), "Toll : 500 LP pour déclarer l'attaque");
        assertEquals(deck - 1, e.state().player(0).deck().size(), "Gravekeeper's Servant : 1 carte du Deck…");
        assertTrue(e.state().player(0).graveyard().size() >= gy + 1, "… envoyée au Cimetière");
        assertEquals(8000 - 1900, e.state().player(1).lifePoints());
    }

    @Test
    void megamorphDoublesOrHalvesTheOriginalAtk() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance m = put(e, BIG, 0, ZoneType.MONSTER_ZONE, 0);
        ok(e.submit(0, new Action.Activate(inHand(e, MEGAMORPH, 0).uid, "activate", List.of(m.uid))));
        drain(e);
        assertEquals(1900, atk(e, m), "LP égaux : ATK inchangée");
        e.state().setLifePoints(0, 3000);
        assertEquals(3800, atk(e, m), "LP inférieurs : ATK d'origine doublée");
        e.state().setLifePoints(0, 9000);
        assertEquals(950, atk(e, m), "LP supérieurs : moitié de l'ATK d'origine");
    }

    static int atk(DuelEngine e, CardInstance c) {
        return e.viewFor(0).cards().stream().filter(v -> v.uid() == c.uid).findFirst().orElseThrow().atk();
    }

    @Test
    void eatgaboonDestroysASummonedMonsterWith500AtkOrLess() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance trap = put(e, EATGABOON, 1, ZoneType.SPELL_TRAP_ZONE, 0);
        CardInstance weak = inHand(e, WEAK, 0);
        ok(e.submit(0, new Action.NormalSummon(weak.uid, List.of())));
        var w = assertInstanceOf(PendingDecision.RespondWindow.class, e.pendingDecision());
        assertEquals(1, w.player());
        assertTrue(w.activatable().stream().anyMatch(a -> a.uid() == trap.uid), "Eatgaboon activable");
        ok(e.submit(1, new Action.Activate(trap.uid, "activate", List.of(weak.uid))));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, weak.zone());
    }

    @Test
    void giantGermBurnsAndSwarmsAndKarateManDoublesThenDies() {
        DuelEngine e = engine(List.of(), List.of(GIANT_GERM, GIANT_GERM));
        CardInstance attacker = put(e, BIG, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance germ = put(e, GIANT_GERM, 1, ZoneType.MONSTER_ZONE, 0);
        // les deux autres Giant Germ au fond du Deck du joueur 1 (il pioche pendant toMyBattle)
        for (int i = 0; i < 2; i++) e.state().moveCard(e.state().createCard(GIANT_GERM, 1, ZoneType.HAND), ZoneType.DECK, 1, -1);
        toMyBattle(e);
        ok(e.submit(0, new Action.DeclareAttack(attacker.uid, germ.uid)));
        for (int i = 0; i < 40; i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.PlaceTrigger t) ok(e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of())));
            else if (d instanceof PendingDecision.SelectCards x) ok(e.submit(x.player(), new Action.Select(x.candidates())));   // tous
            else if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else break;
        }
        assertEquals(ZoneType.GRAVEYARD, germ.zone());
        assertEquals(7500, e.state().player(0).lifePoints(), "Giant Germ : 500 de dommages à l'adversaire du Germ");
        long germs = e.state().player(1).monsters().stream().filter(c -> c.data.id() == GIANT_GERM.id()).count();
        assertTrue(germs >= 2, "Giant Germs Invoqués depuis le Deck : " + germs);
    }

    @Test
    void karateManDoublesItsOriginalAtkThenIsDestroyedAtTheEndPhase() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance karate = put(e, KARATE_MAN, 0, ZoneType.MONSTER_ZONE, 0);
        ok(e.submit(0, new Action.Activate(karate.uid, "double", List.of())));
        drain(e);
        assertEquals(2000, atk(e, karate));
        ok(e.submit(0, new Action.NextPhase()));     // fin du tour 1 (pas de Battle Phase au 1er tour)
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, karate.zone(), "détruit pendant l'End Phase");
    }

    @Test
    void painfulChoiceLetsTheOpponentPickAndHiroRevealsDraws() {
        DuelEngine e = engine(List.of(POT, POT, POT, POT, POT, POT, POT, POT, POT, POT), List.of());
        CardInstance pc = inHand(e, PAINFUL, 0);
        int hand = e.state().player(0).hand().size();
        ok(e.submit(0, new Action.Activate(pc.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
        var mine = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(0, mine.player());
        ok(e.submit(0, new Action.Select(mine.candidates().subList(0, 5))));
        var theirs = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(1, theirs.player(), "c'est l'adversaire qui choisit");
        assertTrue(theirs.shownIds().stream().noneMatch(id -> id == 0L), "les 5 cartes lui sont montrées");
        ok(e.submit(1, new Action.Select(theirs.candidates().subList(0, 1))));
        drain(e);
        assertEquals(hand, e.state().player(0).hand().size(), "Painful Choice part, 1 carte arrive");
        assertTrue(e.state().player(0).graveyard().size() >= 5, "les 4 autres (et Painful Choice) au Cimetière");
        // Hiro's Shadow Scout : l'adversaire pioche 3 cartes, les Magies parmi elles sont défaussées
        DuelEngine f = engine(List.of(), List.of(POT, BEAVER_WARRIOR, POT));
        CardInstance hiro = put(f, HIRO, 0, ZoneType.MONSTER_ZONE, 0);
        hiro.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        int oppHand = f.state().player(1).hand().size();
        // l'adversaire a déjà pioché sa main de départ : on remet 2 Pot of Greed sur le dessus de son Deck
        for (int i = 0; i < 2; i++) f.state().moveCard(f.state().createCard(POT, 1, ZoneType.HAND), ZoneType.DECK, 1, 0);
        ok(f.submit(0, new Action.FlipSummon(hiro.uid)));
        drain(f);
        assertEquals(oppHand + 1, f.state().player(1).hand().size(), "3 cartes piochées, 2 Magies défaussées");
        assertEquals(2, f.state().player(1).graveyard().stream().filter(c -> c.data.id() == POT.id()).count());
    }
}
