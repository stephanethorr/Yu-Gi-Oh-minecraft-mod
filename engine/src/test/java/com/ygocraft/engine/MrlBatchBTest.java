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
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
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

/** Spell Ruler (MRL), lot B (vrais IDs). */
class MrlBatchBTest {
    static CardData eff(long id, String name, int atk, int def, MonsterFrame frame) {
        return CardData.monster(id, name, new MonsterData(frame, Set.of(), Attribute.EARTH, MonsterRace.WARRIOR, 4, atk, def), "");
    }

    static final CardData BLACK_PENDANT = CardData.spell(65169794L, "Black Pendant", SpellType.EQUIP, "");
    static final CardData HORN_UNICORN = CardData.spell(64047146L, "Horn of the Unicorn", SpellType.EQUIP, "");
    static final CardData CONFISCATION = CardData.spell(17375316L, "Confiscation", SpellType.NORMAL, "");
    static final CardData DELINQUENT = CardData.spell(44763025L, "Delinquent Duo", SpellType.NORMAL, "");
    static final CardData ETERNAL_REST = CardData.spell(95051344L, "Eternal Rest", SpellType.NORMAL, "");
    static final CardData MESSENGER = CardData.spell(44656491L, "Messenger of Peace", SpellType.CONTINUOUS, "");
    static final CardData MAHA_VAILO = eff(93013676L, "Maha Vailo", 1550, 1400, MonsterFrame.EFFECT);
    static final CardData BOAR = eff(21340051L, "Boar Soldier", 2000, 500, MonsterFrame.EFFECT);
    static final CardData SENJU = eff(23401839L, "Senju of the Thousand Hands", 1400, 1000, MonsterFrame.EFFECT);
    static final CardData RITUAL_MON = CardData.monster(20L, "Ritual Guy", new MonsterData(MonsterFrame.RITUAL, Set.of(), Attribute.DARK,
            MonsterRace.FIEND, 6, 2400, 2000), "");
    static final CardData DARK_HOLE = CardData.spell(53129443L, "Dark Hole", SpellType.NORMAL, "");

    static DuelEngine engine(List<CardData> deck0) {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(BLACK_PENDANT, HORN_UNICORN, CONFISCATION, DELINQUENT, ETERNAL_REST, MESSENGER, MAHA_VAILO,
                BOAR, SENJU, RITUAL_MON, DARK_HOLE, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 4L);
        List<Long> d = new ArrayList<>();
        for (CardData c : deck0) d.add(c.id());
        while (d.size() < 40) d.add(BEAVER_WARRIOR.id());
        e.start(new DuelDeck(d, List.of()), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static CardInstance inHand(DuelEngine e, CardData d, int p) { return e.state().createCard(d, p, ZoneType.HAND); }

    @Test
    void blackPendantBurnsAndHornOfTheUnicornReturnsOnTopOfTheDeck() {
        DuelEngine e = engine(List.of());
        CardInstance mon = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance pendant = inHand(e, BLACK_PENDANT, 0);
        ok(e.submit(0, new Action.Activate(pendant.uid, "activate", List.of(mon.uid))));
        drain(e);
        assertEquals(1700, e.viewFor(0).cards().stream().filter(c -> c.uid() == mon.uid).findFirst().orElseThrow().atk());
        CardInstance unicorn = inHand(e, HORN_UNICORN, 0);
        ok(e.submit(0, new Action.Activate(unicorn.uid, "activate", List.of(mon.uid))));
        drain(e);
        ok(e.submit(0, new Action.Activate(inHand(e, DARK_HOLE, 0).uid, "activate", List.of())));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, mon.zone());
        assertEquals(7500, e.state().player(1).lifePoints(), "Black Pendant : 500 de dommages en quittant le Terrain");
        assertEquals(HORN_UNICORN.id(), e.state().player(0).deck().getFirst().data.id(), "Horn of the Unicorn revient sur le dessus du Deck");
    }

    @Test
    void confiscationShowsTheOpponentsHandAndDelinquentDuoDiscardsTwo() {
        DuelEngine e = engine(List.of());
        int oppHand = e.state().player(1).hand().size();
        CardInstance conf = inHand(e, CONFISCATION, 0);
        ok(e.submit(0, new Action.Activate(conf.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
        var select = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertTrue(select.shownIds().stream().noneMatch(id -> id == 0L), "« Look at your opponent's hand » : cartes montrées");
        ok(e.submit(0, new Action.Select(select.candidates().subList(0, 1))));
        drain(e);
        assertEquals(oppHand - 1, e.state().player(1).hand().size());
        assertEquals(7000, e.state().player(0).lifePoints(), "1000 LP payés");
        CardInstance duo = inHand(e, DELINQUENT, 0);
        int before = e.state().player(1).hand().size();
        ok(e.submit(0, new Action.Activate(duo.uid, "activate", List.of())));
        drain(e);                                              // le choix de la 2e carte est rejoué avec le même tirage
        assertEquals(before - 2, e.state().player(1).hand().size(), "1 carte au hasard + 1 au choix");
        assertEquals(6000, e.state().player(0).lifePoints());
    }

    @Test
    void mahaVailoEternalRestAndMessengerOfPeace() {
        DuelEngine e = engine(List.of());
        CardInstance maha = put(e, MAHA_VAILO, 0, ZoneType.MONSTER_ZONE, 0);
        ok(e.submit(0, new Action.Activate(inHand(e, HORN_UNICORN, 0).uid, "activate", List.of(maha.uid))));
        drain(e);
        assertEquals(1550 + 700 + 500, e.viewFor(0).cards().stream().filter(c -> c.uid() == maha.uid).findFirst().orElseThrow().atk(),
                "Maha Vailo : +700 de la Corne, +500 par Carte d'Équipement");
        CardInstance messenger = inHand(e, MESSENGER, 0);
        ok(e.submit(0, new Action.Activate(messenger.uid, "activate", List.of())));
        drain(e);
        // vers notre Battle Phase du tour 3 (la Standby Phase demande de payer 100 LP : drain choisit « payer »)
        ok(e.submit(0, new Action.NextPhase()));
        drain(e);
        for (int i = 0; i < 3; i++) { ok(e.submit(1, new Action.NextPhase())); drain(e); }
        ok(e.submit(0, new Action.NextPhase()));
        drain(e);
        assertEquals(7900, e.state().player(0).lifePoints(), "Messenger of Peace : 100 LP payés pendant la Standby Phase");
        assertEquals(com.ygocraft.engine.phase.Phase.BATTLE, e.state().phase(), "en Battle Phase (sinon le refus ne prouverait rien)");
        CardInstance small = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 1);
        ok(e.submit(0, new Action.DeclareAttack(small.uid, Action.DeclareAttack.DIRECT)));   // 1200 ATK : peut attaquer
        drain(e);
        assertFalse(e.submit(0, new Action.DeclareAttack(maha.uid, Action.DeclareAttack.DIRECT)).accepted(),
                "Messenger of Peace : 1500 ATK ou plus ne peut pas attaquer");
        ok(e.submit(0, new Action.NextPhase()));
        drain(e);
        ok(e.submit(0, new Action.Activate(inHand(e, ETERNAL_REST, 0).uid, "activate", List.of())));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, maha.zone(), "Eternal Rest détruit les monstres équipés");
    }

    static final CardData HAMBURGER_RECIPE = CardData.spell(80811661L, "Hamburger Recipe", SpellType.RITUAL, "");
    static final CardData HUNGRY_BURGER = CardData.monster(30243636L, "Hungry Burger", new MonsterData(MonsterFrame.RITUAL, Set.of(),
            Attribute.DARK, MonsterRace.WARRIOR, 6, 2000, 1850), "");
    static final CardData LV4 = CardData.monster(21L, "Level 4", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH,
            MonsterRace.WARRIOR, 4, 1000, 1000), "");

    @Test
    void ritualSpellRequiresEnoughLevelsAndReasksAnInvalidTributeChoice() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(HAMBURGER_RECIPE, HUNGRY_BURGER, LV4, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 5L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        CardInstance burger = inHand(e, HUNGRY_BURGER, 0);
        CardInstance a = put(e, LV4, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance b = put(e, LV4, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance recipe = inHand(e, HAMBURGER_RECIPE, 0);
        ok(e.submit(0, new Action.Activate(recipe.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
        boolean reasked = false;
        for (int i = 0; i < 20; i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.SelectCards x && x.promptKey().equals("ygocraft.select.ritual_tributes")) {
                if (!reasked) { reasked = true; ok(e.submit(0, new Action.Select(List.of(a.uid)))); }   // 4 < 6 : refusé, redemandé
                else ok(e.submit(0, new Action.Select(List.of(a.uid, b.uid))));
            } else if (d instanceof PendingDecision.SelectCards x) ok(e.submit(x.player(), new Action.Select(x.candidates().subList(0, Math.max(1, x.min())))));
            else if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else break;
        }
        assertTrue(reasked);
        assertEquals(ZoneType.MONSTER_ZONE, burger.zone(), "Hungry Burger Invoqué par Rituel");
        assertEquals(ZoneType.GRAVEYARD, a.zone());
        assertEquals(ZoneType.GRAVEYARD, b.zone());
        assertTrue(burger.properlySummoned(), "Invoqué correctement (Monster Reborn pourra le ressusciter)");
    }

    @Test
    void boarSoldierDiesWhenNormalSummonedAndSenjuSearchesARitualMonster() {
        DuelEngine e = engine(List.of(RITUAL_MON));
        CardInstance boar = inHand(e, BOAR, 0);
        ok(e.submit(0, new Action.NormalSummon(boar.uid, List.of())));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, boar.zone(), "Boar Soldier Invoqué Normalement est détruit");
        DuelEngine f = engine(List.of(RITUAL_MON, BEAVER_WARRIOR, BEAVER_WARRIOR, BEAVER_WARRIOR, BEAVER_WARRIOR, BEAVER_WARRIOR, RITUAL_MON));
        CardInstance senju = inHand(f, SENJU, 0);
        ok(f.submit(0, new Action.NormalSummon(senju.uid, List.of())));
        drain(f);
        assertTrue(f.state().player(0).hand().stream().anyMatch(c -> c.data.id() == RITUAL_MON.id()),
                "Senju ajoute un Monstre Rituel du Deck à la main");
    }
}
