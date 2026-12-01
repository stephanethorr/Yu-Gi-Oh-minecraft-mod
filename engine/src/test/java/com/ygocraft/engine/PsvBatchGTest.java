package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.cards.psv.PsvScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterAbility;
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
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.PsvBatchATest.monster;
import static com.ygocraft.engine.PsvBatchCTest.activateWhenPossible;
import static com.ygocraft.engine.PsvBatchCTest.faceUp;
import static com.ygocraft.engine.PsvBatchCTest.setTrap;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Pharaoh's Servant (PSV), lot G : bannissements de copies, mains révélées, réponses à une destruction adverse. */
class PsvBatchGTest {
    static final CardData CROSSOUT = CardData.spell(71044499L, "Nobleman of Crossout", SpellType.NORMAL, "");
    static final CardData EXTERMINATION = CardData.spell(17449108L, "Nobleman of Extermination", SpellType.NORMAL, "");
    static final CardData SHALLOW_GRAVE = CardData.spell(43434803L, "The Shallow Grave", SpellType.NORMAL, "");
    static final CardData EARTHSHAKER = CardData.trap(60866277L, "Earthshaker", TrapType.NORMAL, "");
    static final CardData RESPECT_PLAY = CardData.trap(8951260L, "Respect Play", TrapType.CONTINUOUS, "");
    static final CardData EYE_OF_TRUTH = CardData.trap(34694160L, "The Eye of Truth", TrapType.CONTINUOUS, "");
    static final CardData INSPECTION = CardData.spell(16227556L, "Inspection", SpellType.CONTINUOUS, "");
    static final CardData GUST = CardData.trap(73079365L, "Gust", TrapType.NORMAL, "");
    static final CardData DRIVING_SNOW = CardData.trap(473469L, "Driving Snow", TrapType.NORMAL, "");
    static final CardData DUST_TORNADO = CardData.trap(60082869L, "Dust Tornado", TrapType.NORMAL, "");
    static final CardData INSECT_BARRIER = CardData.spell(23615409L, "Insect Barrier", SpellType.CONTINUOUS, "");
    static final CardData GRAVITY_BIND = CardData.trap(85742772L, "Gravity Bind", TrapType.CONTINUOUS, "");
    static final CardData TIME_SEAL = CardData.trap(35316708L, "Time Seal", TrapType.NORMAL, "");
    static final CardData RAIGEKI = CardData.spell(12580477L, "Raigeki", SpellType.NORMAL, "");
    static final CardData FLIPPER = CardData.monster(83994646L, "4-Starred Ladybug of Doom", new MonsterData(MonsterFrame.EFFECT,
            Set.of(MonsterAbility.FLIP), Attribute.WIND, MonsterRace.INSECT, 3, 800, 1200), "");
    static final CardData LIGHT = monster(961L, "Light", MonsterFrame.NORMAL, Attribute.LIGHT, MonsterRace.FAIRY, 4, 1400, 1000);
    static final CardData DARK = monster(962L, "Dark", MonsterFrame.NORMAL, Attribute.DARK, MonsterRace.FIEND, 4, 1500, 1000);

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        PsvScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(CROSSOUT, EXTERMINATION, SHALLOW_GRAVE, EARTHSHAKER, RESPECT_PLAY, EYE_OF_TRUTH, INSPECTION,
                GUST, DRIVING_SNOW, DUST_TORNADO, INSECT_BARRIER, GRAVITY_BIND, TIME_SEAL, RAIGEKI, FLIPPER, LIGHT, DARK, BEAVER_WARRIOR),
                s, DuelConfig.STANDARD, 29L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static CardInstance inHand(DuelEngine e, CardData d, int p) { return e.state().createCard(d, p, ZoneType.HAND); }

    static long inZone(DuelEngine e, int p, ZoneType z, CardData d) {
        return e.state().allCards().stream().filter(c -> c.owner == p && c.zone() == z && c.data.id() == d.id()).count();
    }

    @Test
    void noblemanOfCrossoutBanishesTheFlipMonsterAndEveryCopyInBothDecks() {
        DuelEngine e = engine();
        CardInstance hidden = put(e, FLIPPER, 1, ZoneType.MONSTER_ZONE, 0);
        hidden.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance shown = put(e, DARK, 1, ZoneType.MONSTER_ZONE, 1);
        e.state().createCard(FLIPPER, 1, ZoneType.DECK);
        e.state().createCard(FLIPPER, 1, ZoneType.DECK);
        e.state().createCard(FLIPPER, 0, ZoneType.DECK);
        CardInstance crossout = inHand(e, CROSSOUT, 0);
        assertFalse(e.submit(0, new Action.Activate(crossout.uid, "activate", List.of(shown.uid))).accepted(), "cible face recto refusée");
        ok(e.submit(0, new Action.Activate(crossout.uid, "activate", List.of(hidden.uid))));
        drain(e);
        assertEquals(ZoneType.BANISHED, hidden.zone(), "détruit puis banni");
        assertEquals(0, inZone(e, 0, ZoneType.DECK, FLIPPER) + inZone(e, 1, ZoneType.DECK, FLIPPER), "monstre FLIP : copies des deux Decks bannies");
        assertEquals(4, inZone(e, 0, ZoneType.BANISHED, FLIPPER) + inZone(e, 1, ZoneType.BANISHED, FLIPPER));

        DuelEngine f = engine();                                   // monstre non FLIP : seulement lui
        CardInstance plain = put(f, DARK, 1, ZoneType.MONSTER_ZONE, 0);
        plain.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        f.state().createCard(DARK, 1, ZoneType.DECK);
        ok(f.submit(0, new Action.Activate(inHand(f, CROSSOUT, 0).uid, "activate", List.of(plain.uid))));
        drain(f);
        assertEquals(ZoneType.BANISHED, plain.zone());
        assertEquals(1, inZone(f, 1, ZoneType.DECK, DARK), "pas un monstre FLIP : le Deck n'est pas touché");
    }

    @Test
    void noblemanOfExterminationBanishesASetTrapAndItsCopies() {
        DuelEngine e = engine();
        CardInstance seal = setTrap(e, TIME_SEAL, 1, 0);
        CardInstance open = faceUp(e, GRAVITY_BIND, 1, 1);
        e.state().createCard(TIME_SEAL, 1, ZoneType.DECK);
        e.state().createCard(TIME_SEAL, 0, ZoneType.DECK);
        CardInstance ext = inHand(e, EXTERMINATION, 0);
        assertFalse(e.submit(0, new Action.Activate(ext.uid, "activate", List.of(open.uid))).accepted(), "seulement une carte Posée");
        ok(e.submit(0, new Action.Activate(ext.uid, "activate", List.of(seal.uid))));
        drain(e);
        assertEquals(ZoneType.BANISHED, seal.zone());
        assertEquals(0, inZone(e, 0, ZoneType.DECK, TIME_SEAL) + inZone(e, 1, ZoneType.DECK, TIME_SEAL), "Piège : copies des Decks bannies");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, open.zone());
    }

    @Test
    void theShallowGraveSummonsOneMonsterFaceDownForEachPlayer() {
        DuelEngine e = engine();
        CardInstance mine = put(e, LIGHT, 0, ZoneType.GRAVEYARD, 0);
        CardInstance theirs = put(e, DARK, 1, ZoneType.GRAVEYARD, 0);
        ok(e.submit(0, new Action.Activate(inHand(e, SHALLOW_GRAVE, 0).uid, "activate", List.of())));
        for (int i = 0; i < 5 && e.pendingDecision() instanceof PendingDecision.RespondWindow w; i++) ok(e.submit(w.player(), new Action.Pass()));
        PendingDecision.SelectCards q0 = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(0, q0.player(), "vous choisissez d'abord");
        ok(e.submit(0, new Action.Select(List.of(mine.uid))));
        PendingDecision.SelectCards q1 = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(1, q1.player(), "puis l'adversaire, dans son propre Cimetière");
        assertEquals(List.of(theirs.uid), q1.candidates());
        ok(e.submit(1, new Action.Select(List.of(theirs.uid))));
        drain(e);
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, mine.position());
        assertEquals(ZoneType.MONSTER_ZONE, theirs.zone());
        assertEquals(1, theirs.controller());
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, theirs.position());
    }

    @Test
    void earthshakerLetsTheOpponentPickWhichOfTheTwoAttributesIsDestroyed() {
        DuelEngine e = engine();
        CardInstance shaker = setTrap(e, EARTHSHAKER, 0, 0);
        CardInstance light = put(e, LIGHT, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance dark = put(e, DARK, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance hiddenDark = put(e, DARK, 1, ZoneType.MONSTER_ZONE, 1);
        hiddenDark.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        ok(e.submit(0, new Action.Activate(shaker.uid, "activate", List.of())));
        for (int i = 0; i < 5 && e.pendingDecision() instanceof PendingDecision.RespondWindow w; i++) ok(e.submit(w.player(), new Action.Pass()));
        PendingDecision.SelectCards a1 = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(0, a1.player());
        assertEquals(7, a1.optionKeys().size(), "les 7 Attributs");
        ok(e.submit(0, new Action.Select(List.of(0))));                        // LIGHT
        PendingDecision.SelectCards a2 = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertFalse(a2.optionKeys().contains("ygocraft.attribute.light"), "2e Attribut différent du 1er");
        ok(e.submit(0, new Action.Select(List.of(0))));                        // DARK
        PendingDecision.SelectCards pick = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(1, pick.player(), "l'adversaire choisit");
        assertEquals(List.of("ygocraft.attribute.light", "ygocraft.attribute.dark"), pick.optionKeys());
        ok(e.submit(1, new Action.Select(List.of(1))));                        // DARK
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, dark.zone(), "DARK face recto détruit");
        assertEquals(ZoneType.MONSTER_ZONE, hiddenDark.zone(), "face verso : pas concerné");
        assertEquals(ZoneType.MONSTER_ZONE, light.zone());
    }

    static boolean handVisible(DuelEngine e, int viewer, int owner) {
        List<CardView> hand = e.viewFor(viewer).cards().stream().filter(c -> c.zone() == ZoneType.HAND && c.controller() == owner).toList();
        assertFalse(hand.isEmpty());
        return hand.stream().noneMatch(CardView::hidden);
    }

    @Test
    void respectPlayRevealsOnlyTheTurnPlayersHand() {
        DuelEngine e = engine();
        assertFalse(handVisible(e, 1, 0));
        faceUp(e, RESPECT_PLAY, 0, 0);
        assertTrue(handVisible(e, 1, 0), "tour du joueur 0 : sa main est montrée");
        assertFalse(handVisible(e, 0, 1));
        MrlBatchFTest.advanceTo(e, 2, Phase.MAIN1);
        assertTrue(handVisible(e, 0, 1), "tour du joueur 1 : sa main est montrée");
        assertFalse(handVisible(e, 1, 0));
    }

    @Test
    void theEyeOfTruthRevealsTheOpponentsHandAndHealsThemIfTheyHoldASpell() {
        DuelEngine e = engine();
        faceUp(e, EYE_OF_TRUTH, 0, 0);
        assertTrue(handVisible(e, 0, 1), "main adverse révélée");
        assertFalse(handVisible(e, 1, 0), "pas la vôtre");
        inHand(e, RAIGEKI, 1);
        MrlBatchFTest.advanceTo(e, 2, Phase.MAIN1);
        assertEquals(9000, e.state().player(1).lifePoints(), "Standby adverse avec une Magie en main : +1000");
        MrlBatchFTest.advanceTo(e, 3, Phase.MAIN1);
        assertEquals(8000, e.state().player(0).lifePoints());
        assertEquals(9000, e.state().player(1).lifePoints(), "pas pendant votre Standby Phase");
    }

    @Test
    void inspectionShowsOneRandomOpponentCardOnlyToItsController() {
        DuelEngine e = engine();
        faceUp(e, INSPECTION, 0, 0);
        PendingDecision.SelectCards look = null;
        for (int i = 0; i < 200 && look == null; i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.SelectCards x && x.promptKey().equals("ygocraft.select.inspection")) look = x;
            else if (d instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else if (d instanceof PendingDecision.PlaceTrigger t) {
                assertEquals(0, t.player());
                assertTrue(t.optional(), "« you can pay »");
                ok(e.submit(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of())));
            } else if (d instanceof PendingDecision.SelectCards x) ok(e.submit(x.player(), new Action.Select(x.candidates().subList(0, x.min()))));
            else ok(e.submit(e.state().turnPlayer(), new Action.NextPhase()));
        }
        assertNotNull(look, "Inspection proposée pendant la Standby Phase adverse");
        assertEquals(2, e.state().turnNumber());
        assertEquals(0, look.player(), "seul le contrôleur regarde la carte");
        CardInstance seen = e.state().card(look.candidates().getFirst());
        assertEquals(ZoneType.HAND, seen.zone());
        assertEquals(1, seen.owner);
        assertEquals(seen.data.id(), look.shownIds().getFirst(), "carte montrée face recto au contrôleur");
        assertEquals(7500, e.state().player(0).lifePoints(), "500 LP payés");
        ok(e.submit(0, new Action.Select(List.of(seen.uid))));
        drain(e);
        assertEquals(ZoneType.HAND, seen.zone(), "la carte reste dans la main");
    }

    /** L'adversaire détruit la carte {@code victim} du joueur 0 avec Dust Tornado, en réponse à une Invocation. */
    static void opponentDustTornado(DuelEngine e, CardInstance victim) {
        CardInstance tornado = setTrap(e, DUST_TORNADO, 1, 4);
        ok(e.submit(0, new Action.NormalSummon(inHand(e, LIGHT, 0).uid, List.of(), -1)));
        PendingDecision.RespondWindow w = assertInstanceOf(PendingDecision.RespondWindow.class, e.pendingDecision());
        assertEquals(1, w.player());
        ok(e.submit(1, new Action.Activate(tornado.uid, "activate", List.of(victim.uid))));
        for (int i = 0; i < 10 && e.pendingDecision() instanceof PendingDecision.RespondWindow r; i++) ok(e.submit(r.player(), new Action.Pass()));
        assertEquals(ZoneType.GRAVEYARD, victim.zone());
    }

    @Test
    void gustAnswersASpellDestroyedByAnOpponentsEffect() {
        DuelEngine e = engine();
        CardInstance gust = setTrap(e, GUST, 0, 0);
        CardInstance barrier = faceUp(e, INSECT_BARRIER, 0, 1);
        CardInstance theirs = setTrap(e, TIME_SEAL, 1, 0);
        assertTrue(e.activatable(0).stream().noneMatch(a -> a.uid() == gust.uid), "rien n'a été détruit");
        opponentDustTornado(e, barrier);
        activateWhenPossible(e, 0, gust, List.of(theirs.uid));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, theirs.zone(), "Gust détruit 1 Magie/Piège");
    }

    @Test
    void drivingSnowAnswersOnlyATrapDestroyedByTheOpponent() {
        DuelEngine e = engine();
        CardInstance snow = setTrap(e, DRIVING_SNOW, 0, 0);
        CardInstance bind = faceUp(e, GRAVITY_BIND, 0, 1);
        CardInstance theirs = setTrap(e, TIME_SEAL, 1, 0);
        opponentDustTornado(e, bind);
        activateWhenPossible(e, 0, snow, List.of(theirs.uid));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, theirs.zone());

        DuelEngine f = engine();                                   // une Magie détruite ne suffit pas pour Driving Snow
        CardInstance snow2 = setTrap(f, DRIVING_SNOW, 0, 0);
        CardInstance barrier = faceUp(f, INSECT_BARRIER, 0, 1);
        setTrap(f, TIME_SEAL, 1, 0);
        opponentDustTornado(f, barrier);
        assertTrue(f.activatable(0).stream().noneMatch(a -> a.uid() == snow2.uid), "Driving Snow : seulement pour un Piège");
    }
}
