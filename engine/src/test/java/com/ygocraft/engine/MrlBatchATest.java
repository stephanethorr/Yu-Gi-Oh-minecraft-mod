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

/** Spell Ruler (MRL), lot A (vrais IDs). */
class MrlBatchATest {
    static CardData mon(long id, String name, Attribute a, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.EFFECT, Set.of(), a, MonsterRace.PLANT, 4, atk, def), "");
    }

    static final CardData MYSTIC_TOMATO = mon(83011277L, "Mystic Tomato", Attribute.DARK, 1400, 1100);
    static final CardData DARK_SMALL = CardData.monster(9L, "Dark Small", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.DARK,
            MonsterRace.FIEND, 3, 1200, 800), "");
    static final CardData DARK_BIG = CardData.monster(10L, "Dark Big", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.DARK,
            MonsterRace.FIEND, 7, 2400, 2000), "");
    static final CardData EARTH_MON = CardData.monster(11L, "Earth", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH,
            MonsterRace.ROCK, 4, 1000, 1000), "");
    static final CardData GAIA_POWER = CardData.spell(56594520L, "Gaia Power", SpellType.FIELD, "");
    static final CardData OOKAZI = CardData.spell(19523799L, "Ookazi", SpellType.NORMAL, "");
    static final CardData UPSTART = CardData.spell(70368879L, "Upstart Goblin", SpellType.NORMAL, "");
    static final CardData MST = CardData.spell(5318639L, "Mystical Space Typhoon", SpellType.QUICK_PLAY, "");
    static final CardData TRUNADE = CardData.spell(42703248L, "Giant Trunade", SpellType.NORMAL, "");
    static final CardData FINAL_DESTINY = CardData.spell(18591904L, "Final Destiny", SpellType.NORMAL, "");
    static final CardData TRAP = CardData.trap(44095762L, "Mirror Force", TrapType.NORMAL, "");
    static final CardData BIG_ATTACKER = CardData.monster(12L, "Attacker", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.FIRE,
            MonsterRace.WARRIOR, 4, 1900, 1000), "");

    static DuelEngine engine(List<CardData> deck0) {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(MYSTIC_TOMATO, DARK_SMALL, DARK_BIG, EARTH_MON, GAIA_POWER, OOKAZI, UPSTART, MST, TRUNADE,
                FINAL_DESTINY, TRAP, BIG_ATTACKER, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 3L);
        List<Long> d = new ArrayList<>();
        for (CardData c : deck0) d.add(c.id());
        while (d.size() < 40) d.add(BEAVER_WARRIOR.id());
        e.start(new DuelDeck(d, List.of()), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static CardInstance inHand(DuelEngine e, CardData d, int p) { return e.state().createCard(d, p, ZoneType.HAND); }

    @Test
    void attributeFieldBoostsAtkAndLowersDef() {
        DuelEngine e = engine(List.of());
        CardInstance earth = put(e, EARTH_MON, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance other = put(e, BIG_ATTACKER, 1, ZoneType.MONSTER_ZONE, 0);   // FIRE
        CardInstance gaia = inHand(e, GAIA_POWER, 0);
        ok(e.submit(0, new Action.Activate(gaia.uid, "activate", List.of())));
        drain(e);
        var view = e.viewFor(0);
        var ev = view.cards().stream().filter(c -> c.uid() == earth.uid).findFirst().orElseThrow();
        assertEquals(1500, ev.atk(), "EARTH : +500 ATK");
        assertEquals(600, ev.def(), "EARTH : -400 DEF");
        var ov = view.cards().stream().filter(c -> c.uid() == other.uid).findFirst().orElseThrow();
        assertEquals(1900, ov.atk(), "un monstre d'un autre Attribut n'est pas modifié");
    }

    @Test
    void ookaziUpstartGoblinAndTrunade() {
        DuelEngine e = engine(List.of());
        ok(e.submit(0, new Action.Activate(inHand(e, OOKAZI, 0).uid, "activate", List.of())));
        drain(e);
        assertEquals(7200, e.state().player(1).lifePoints());
        CardInstance upstart = inHand(e, UPSTART, 0);
        int hand = e.state().player(0).hand().size();
        ok(e.submit(0, new Action.Activate(upstart.uid, "activate", List.of())));
        drain(e);
        assertEquals(hand, e.state().player(0).hand().size(), "Upstart Goblin quitte la main et en pioche 1");
        assertEquals(8200, e.state().player(1).lifePoints(), "l'adversaire gagne 1000 LP");
        CardInstance myTrap = put(e, TRAP, 0, ZoneType.SPELL_TRAP_ZONE, 0);
        CardInstance oppTrap = put(e, TRAP, 1, ZoneType.SPELL_TRAP_ZONE, 0);
        CardInstance trunade = inHand(e, TRUNADE, 0);
        ok(e.submit(0, new Action.Activate(trunade.uid, "activate", List.of())));
        drain(e);
        assertEquals(ZoneType.HAND, myTrap.zone());
        assertEquals(ZoneType.HAND, oppTrap.zone());
        assertEquals(1, oppTrap.owner, "chacun récupère ses cartes");
        assertEquals(ZoneType.GRAVEYARD, trunade.zone(), "Giant Trunade ne se renvoie pas elle-même");
    }

    @Test
    void mysticalSpaceTyphoonDestroysTheTarget() {
        DuelEngine e = engine(List.of());
        CardInstance oppTrap = put(e, TRAP, 1, ZoneType.SPELL_TRAP_ZONE, 0);
        CardInstance mst = inHand(e, MST, 0);
        ok(e.submit(0, new Action.Activate(mst.uid, "activate", List.of(oppTrap.uid))));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, oppTrap.zone());
    }

    @Test
    void finalDestinyCostsFiveCardsAndClearsTheField() {
        DuelEngine e = engine(List.of());
        CardInstance mine = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance theirs = put(e, BEAVER_WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance trap = put(e, TRAP, 1, ZoneType.SPELL_TRAP_ZONE, 0);
        CardInstance fd = inHand(e, FINAL_DESTINY, 0);
        int handBefore = e.state().player(0).hand().size();
        assertTrue(handBefore - 1 >= 5, "assez de cartes en main pour le coût");
        ok(e.submit(0, new Action.Activate(fd.uid, "activate", List.of())));
        drain(e);
        assertEquals(handBefore - 6, e.state().player(0).hand().size(), "5 cartes défaussées + Final Destiny");
        assertEquals(ZoneType.GRAVEYARD, mine.zone());
        assertEquals(ZoneType.GRAVEYARD, theirs.zone());
        assertEquals(ZoneType.GRAVEYARD, trap.zone());
    }

    @Test
    void mysticTomatoRecruitsADarkMonsterWith1500AtkOrLess() {
        DuelEngine e = engine(List.of(DARK_BIG, DARK_SMALL, DARK_BIG));
        CardInstance attacker = put(e, BIG_ATTACKER, 0, ZoneType.MONSTER_ZONE, 0);
        put(e, MYSTIC_TOMATO, 1, ZoneType.MONSTER_ZONE, 0);
        // le recruteur est chez le joueur 1 : on lui donne des monstres DARK dans le Deck
        for (CardData d : List.of(DARK_BIG, DARK_SMALL)) {
            CardInstance c = e.state().createCard(d, 1, ZoneType.HAND);
            e.state().moveCard(c, ZoneType.DECK, 1, -1);          // au fond du Deck (le joueur 1 pioche pendant toBattle)
        }
        toBattle(e);
        CardInstance tomato = e.state().player(1).monsters().getFirst();
        ok(e.submit(0, new Action.DeclareAttack(attacker.uid, tomato.uid)));
        StringBuilder trace = new StringBuilder();
        for (int i = 0; i < 40; i++) {                       // résoudre ; le recruteur active son effet optionnel
            PendingDecision d = e.pendingDecision();
            trace.append(d).append(" / ");
            if (d instanceof PendingDecision.PlaceTrigger t && t.player() == 1)
                ok(e.submit(1, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of())));
            else if (d instanceof PendingDecision.SelectCards x) {
                assertTrue(x.candidates().stream().allMatch(uid -> e.state().card(uid).data.id() == DARK_SMALL.id()),
                        "seuls les monstres DARK de 1500 ATK ou moins sont proposés");
                ok(e.submit(x.player(), new Action.Select(x.candidates().subList(0, 1))));
            } else if (d instanceof PendingDecision.RespondWindow w) { var rr = e.submit(w.player(), new Action.Pass()); ok(rr); trace.append(rr.events()).append(" deck=").append(e.state().player(1).deck().stream().map(c -> c.data.name()).distinct().toList()); }
            else break;
        }
        assertEquals(ZoneType.GRAVEYARD, tomato.zone());
        CardInstance summoned = e.state().player(1).monsters().stream().filter(c -> c.data.id() == DARK_SMALL.id()).findFirst()
                .orElseThrow(() -> new AssertionError("aucun monstre DARK invoqué depuis le Deck : " + trace + " tomato=" + tomato.zone()));
        assertEquals(BattlePosition.FACE_UP_ATTACK, summoned.position());
    }
}
