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
import com.ygocraft.engine.phase.Phase;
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

/** Spell Ruler (MRL), lot B (vrais IDs). */
class MrlBatchBTest {
    static CardData eff(long id, String name, int level, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.EARTH, MonsterRace.WARRIOR,
                level, atk, def), "");
    }

    static final CardData BLACK_PENDANT = CardData.spell(65169794L, "Black Pendant", SpellType.EQUIP, "");
    static final CardData NUZZLER = CardData.spell(99597615L, "Malevolent Nuzzler", SpellType.EQUIP, "");
    static final CardData UNICORN = CardData.spell(64047146L, "Horn of the Unicorn", SpellType.EQUIP, "");
    static final CardData MEGAMORPH = CardData.spell(22046459L, "Megamorph", SpellType.EQUIP, "");
    static final CardData RUSH = CardData.spell(70046172L, "Rush Recklessly", SpellType.QUICK_PLAY, "");
    static final CardData SNAKE_FANG = CardData.trap(596051L, "Snake Fang", TrapType.NORMAL, "");
    static final CardData ETERNAL_REST = CardData.spell(95051344L, "Eternal Rest", SpellType.NORMAL, "");
    static final CardData CHORUS = CardData.spell(81380218L, "Chorus of Sanctuary", SpellType.FIELD, "");
    static final CardData MESSENGER = CardData.spell(44656491L, "Messenger of Peace", SpellType.CONTINUOUS, "");
    static final CardData EATGABOON = CardData.trap(42578427L, "Eatgaboon", TrapType.NORMAL, "");
    static final CardData ADHESIVE = CardData.trap(15083728L, "House of Adhesive Tape", TrapType.NORMAL, "");
    static final CardData UPSTART = CardData.spell(70368879L, "Upstart Goblin", SpellType.NORMAL, "");
    static final CardData OOKAZI = CardData.spell(19523799L, "Ookazi", SpellType.NORMAL, "");
    static final CardData DARK_HOLE = CardData.spell(53129443L, "Dark Hole", SpellType.NORMAL, "");
    static final CardData MAHA_VAILO = eff(93013676L, "Maha Vailo", 4, 1550, 1400);
    static final CardData FLASH = eff(96890582L, "Flash Assailant", 4, 2000, 2000);
    static final CardData BOAR = eff(21340051L, "Boar Soldier", 4, 2000, 500);
    static final CardData SENJU = eff(23401839L, "Senju of the Thousand Hands", 4, 1400, 1000);
    static final CardData KARATE = eff(23289281L, "Karate Man", 3, 1000, 1000);
    static final CardData GERM = eff(95178994L, "Giant Germ", 2, 1000, 100);
    static final CardData WEAK = CardData.monster(20L, "Weak", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.WATER,
            MonsterRace.AQUA, 2, 500, 1500), "");
    static final CardData RITUAL_MON = CardData.monster(21L, "Ritual Mon", new MonsterData(MonsterFrame.RITUAL, Set.of(),
            Attribute.LIGHT, MonsterRace.WARRIOR, 6, 2300, 2000), "");
    static final CardData BIG = CardData.monster(22L, "Big", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.FIRE,
            MonsterRace.WARRIOR, 4, 1900, 1000), "");

    static DuelEngine engine(List<CardData> deck0, List<CardData> deck1) {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(BLACK_PENDANT, NUZZLER, UNICORN, MEGAMORPH, RUSH, SNAKE_FANG, ETERNAL_REST, CHORUS,
                MESSENGER, EATGABOON, ADHESIVE, DARK_HOLE, UPSTART, OOKAZI, MAHA_VAILO, FLASH, BOAR, SENJU, KARATE, GERM, WEAK, RITUAL_MON, BIG,
                BEAVER_WARRIOR), s, DuelConfig.STANDARD, 4L);
        e.start(new DuelDeck(ids(deck0), List.of()), new DuelDeck(ids(deck1), List.of()), 0);
        return e;
    }

    static List<Long> ids(List<CardData> cards) {
        List<Long> d = new ArrayList<>();
        for (CardData c : cards) d.add(c.id());
        while (d.size() < 40) d.add(BEAVER_WARRIOR.id());
        return d;
    }

    static CardInstance inHand(DuelEngine e, CardData d, int p) { return e.state().createCard(d, p, ZoneType.HAND); }

    /** Ajoute une carte au fond du Deck (après le mélange et la pioche de départ). */
    static CardInstance toDeck(DuelEngine e, CardData d, int p) {
        CardInstance c = inHand(e, d, p);
        e.state().moveCard(c, ZoneType.DECK, p, -1);
        return c;
    }

    static int atk(DuelEngine e, CardInstance c) {
        return e.viewFor(0).cards().stream().filter(v -> v.uid() == c.uid).findFirst().orElseThrow().atk();
    }

    static int def(DuelEngine e, CardInstance c) {
        return e.viewFor(0).cards().stream().filter(v -> v.uid() == c.uid).findFirst().orElseThrow().def();
    }

    static void activate(DuelEngine e, int p, CardInstance card, CardInstance... targets) {
        List<Integer> t = new ArrayList<>();
        for (CardInstance c : targets) t.add(c.uid);
        ok(e.submit(p, new Action.Activate(card.uid, "activate", t)));
        drain(e);
    }

    @Test
    void equipsBurnOrGoBackOnTopOfTheDeck() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance beaver = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance pendant = inHand(e, BLACK_PENDANT, 0), nuzzler = inHand(e, NUZZLER, 0);
        activate(e, 0, pendant, beaver);
        activate(e, 0, nuzzler, beaver);
        assertEquals(1200 + 500 + 700, atk(e, beaver));
        activate(e, 0, inHand(e, DARK_HOLE, 0));
        assertEquals(ZoneType.GRAVEYARD, beaver.zone());
        assertEquals(8000 - 500, e.state().player(1).lifePoints(), "Black Pendant : 500 dommages en quittant le Terrain");
        assertEquals(ZoneType.GRAVEYARD, pendant.zone());
        assertEquals(8000 - 500, e.state().player(0).lifePoints(), "Malevolent Nuzzler : 500 LP payés");
        assertEquals(NUZZLER.id(), e.state().player(0).deck().getFirst().data.id(), "Nuzzler revient sur le dessus du Deck");
    }

    @Test
    void rushRecklesslyEternalRestAndHornOfTheUnicorn() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance beaver = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance theirs = put(e, BIG, 1, ZoneType.MONSTER_ZONE, 0);
        activate(e, 0, inHand(e, RUSH, 0), beaver);
        assertEquals(1900, atk(e, beaver), "Rush Recklessly : +700 ATK");
        CardInstance horn = inHand(e, UNICORN, 0);
        activate(e, 0, horn, theirs);
        assertEquals(2600, atk(e, theirs));
        assertEquals(1700, def(e, theirs));
        activate(e, 0, inHand(e, ETERNAL_REST, 0));
        assertEquals(ZoneType.GRAVEYARD, theirs.zone(), "Eternal Rest détruit le monstre équipé");
        assertEquals(ZoneType.MONSTER_ZONE, beaver.zone(), "un monstre non équipé reste");
        assertEquals(UNICORN.id(), e.state().player(0).deck().getFirst().data.id(), "Horn of the Unicorn revient sur le Deck");
    }

    @Test
    void megamorphFollowsTheLifePointsAndChorusBoostsDefense() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance beaver = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance wall = put(e, WEAK, 1, ZoneType.MONSTER_ZONE, 0);
        wall.setPosition(BattlePosition.FACE_UP_DEFENSE);
        activate(e, 0, inHand(e, MEGAMORPH, 0), beaver);
        assertEquals(1200, atk(e, beaver), "LP égaux : ATK inchangée");
        activate(e, 0, inHand(e, NUZZLER, 0), beaver);        // +700
        activate(e, 0, inHand(e, UPSTART, 0));                // l'adversaire gagne 1000 LP
        assertEquals(2400 + 700, atk(e, beaver), "LP plus bas : ATK d'origine doublée (+ autres bonus)");
        activate(e, 0, inHand(e, OOKAZI, 0));
        activate(e, 0, inHand(e, OOKAZI, 0));                 // 9000 - 1600 < 8000
        assertEquals(600 + 700, atk(e, beaver), "LP plus hauts : moitié de l'ATK d'origine");
        activate(e, 0, inHand(e, CHORUS, 0));
        assertEquals(2000, def(e, wall), "Chorus of Sanctuary : +500 DEF en position de Défense");
        assertEquals(1500, def(e, beaver), "pas en Attaque");
    }

    @Test
    void messengerOfPeaceStopsStrongAttackersAndCostsUpkeep() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance big = put(e, BIG, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance beaver = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance messenger = put(e, MESSENGER, 0, ZoneType.SPELL_TRAP_ZONE, 0);
        messenger.setFaceUp(true);
        ok(e.submit(0, new Action.NextPhase()));
        drain(e);
        for (int i = 0; i < 3; i++) { ok(e.submit(1, new Action.NextPhase())); drain(e); }
        // tour 3 : Standby Phase de P0 → payer 100 LP (1re option)
        for (int i = 0; i < 10 && e.state().phase() != Phase.MAIN1; i++) {
            if (e.pendingDecision() instanceof PendingDecision.SelectCards s && s.isOption()) ok(e.submit(0, new Action.Select(List.of(0))));
            drain(e);
            if (e.state().phase() == Phase.STANDBY && e.pendingDecision() instanceof PendingDecision.OpenGameState) ok(e.submit(0, new Action.NextPhase()));
        }
        assertEquals(8000 - 100, e.state().player(0).lifePoints(), "entretien : 100 LP");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, messenger.zone());
        ok(e.submit(0, new Action.NextPhase()));
        drain(e);
        assertEquals(DuelEngine.E_CANNOT_ATTACK, e.submit(0, new Action.DeclareAttack(big.uid, Action.DeclareAttack.DIRECT)).errorKey(),
                "1900 ATK : ne peut pas attaquer");
        ok(e.submit(0, new Action.DeclareAttack(beaver.uid, Action.DeclareAttack.DIRECT)));
        drain(e);
        assertEquals(8000 - 1200, e.state().player(1).lifePoints());
    }

    @Test
    void eatgaboonDestroysAWeakNormalSummon() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance gaboon = put(e, EATGABOON, 0, ZoneType.SPELL_TRAP_ZONE, 0);
        CardInstance tape = put(e, ADHESIVE, 0, ZoneType.SPELL_TRAP_ZONE, 1);
        ok(e.submit(0, new Action.NextPhase()));
        drain(e);
        while (!(e.state().turnPlayer() == 1 && e.state().phase() == Phase.MAIN1)) { ok(e.submit(e.state().turnPlayer(), new Action.NextPhase())); drain(e); }
        CardInstance weak = inHand(e, WEAK, 1);
        ok(e.submit(1, new Action.NormalSummon(weak.uid, List.of(), -1)));
        PendingDecision.RespondWindow w = assertInstanceOf(PendingDecision.RespondWindow.class, e.pendingDecision());
        assertEquals(0, w.player());
        assertEquals(List.of(gaboon.uid), w.activatable().stream().map(PendingDecision.ActivatableEffect::uid).toList(),
                "500 ATK : Eatgaboon oui ; 1500 DEF : House of Adhesive Tape non");
        ok(e.submit(0, new Action.Activate(gaboon.uid, "activate", List.of(weak.uid))));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, weak.zone());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, tape.zone());
    }

    @Test
    void variableStatMonsters() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance vailo = put(e, MAHA_VAILO, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance flash = put(e, FLASH, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance boar = put(e, BOAR, 0, ZoneType.MONSTER_ZONE, 2);
        activate(e, 0, inHand(e, BLACK_PENDANT, 0), vailo);
        assertEquals(1550 + 500 + 500, atk(e, vailo), "Maha Vailo : +500 par Équipement en plus du bonus");
        int hand = e.state().player(0).hand().size();
        assertEquals(Math.max(0, 2000 - 400 * hand), atk(e, flash), "Flash Assailant : -400 par carte en main");
        assertEquals(2000, atk(e, boar), "aucun monstre adverse");
        put(e, BEAVER_WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        assertEquals(1000, atk(e, boar), "l'adversaire contrôle un monstre : -1000");
    }

    @Test
    void boarSoldierDestroysItselfWhenNormalSummoned() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance boar = inHand(e, BOAR, 0);
        ok(e.submit(0, new Action.NormalSummon(boar.uid, List.of(), -1)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, boar.zone());
    }

    @Test
    void senjuSearchesARitualMonster() {
        DuelEngine e = engine(List.of(), List.of());
        toDeck(e, RITUAL_MON, 0);
        CardInstance senju = inHand(e, SENJU, 0);
        ok(e.submit(0, new Action.NormalSummon(senju.uid, List.of(), -1)));
        drain(e);
        assertTrue(e.state().player(0).hand().stream().anyMatch(c -> c.data.id() == RITUAL_MON.id()), "monstre Rituel ajouté");
        assertTrue(e.state().player(0).deck().stream().noneMatch(c -> c.data.id() == RITUAL_MON.id()));
    }

    @Test
    void karateManDoublesThenDiesAtTheEndPhase() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance karate = put(e, KARATE, 0, ZoneType.MONSTER_ZONE, 0);
        ok(e.submit(0, new Action.Activate(karate.uid, "karate", List.of())));
        drain(e);
        assertEquals(2000, atk(e, karate));
        assertFalse(e.submit(0, new Action.Activate(karate.uid, "karate", List.of())).accepted(), "une fois par tour");
        while (e.state().turnPlayer() == 0) { ok(e.submit(0, new Action.NextPhase())); drain(e); }
        assertEquals(ZoneType.GRAVEYARD, karate.zone(), "détruit pendant la End Phase");
    }

    @Test
    void giantGermBurnsAndCallsItsCopies() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance attacker = put(e, BIG, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance germ = put(e, GERM, 1, ZoneType.MONSTER_ZONE, 0);
        toBattle(e);
        toDeck(e, GERM, 1);
        toDeck(e, GERM, 1);
        ok(e.submit(0, new Action.DeclareAttack(attacker.uid, germ.uid)));
        boolean asked = false;
        for (int i = 0; i < 60; i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.SelectCards x && x.player() == 1) {
                assertEquals(0, x.min());
                ok(e.submit(1, new Action.Select(x.candidates())));
                asked = true;
            } else if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else if (d instanceof PendingDecision.PlaceTrigger t)
                ok(e.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of())));
            else break;
        }
        assertTrue(asked, "le joueur choisit les Giant Germ à Invoquer");
        assertEquals(ZoneType.GRAVEYARD, germ.zone());
        assertEquals(8000 - 500, e.state().player(0).lifePoints(), "Giant Germ : 500 dommages à l'adversaire");
        assertEquals(8000 - 900, e.state().player(1).lifePoints(), "dommages de combat");
        List<CardInstance> germs = e.state().player(1).monsters().stream().filter(c -> c.data.id() == GERM.id()).toList();
        assertTrue(germs.size() >= 2, "les Giant Germ du Deck sont Invoqués");
        assertTrue(germs.stream().allMatch(c -> c.position() == BattlePosition.FACE_UP_ATTACK));
    }

    @Test
    void lotBIsRegistered() {
        assertTrue(MrlScripts.SCRIPTED.size() >= 15 + 23);
    }
}
