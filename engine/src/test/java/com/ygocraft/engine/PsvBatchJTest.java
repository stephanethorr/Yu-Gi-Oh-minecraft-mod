package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.cards.psv.PsvScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.CardRepository;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.MrlBatchFTest.advanceTo;
import static com.ygocraft.engine.PsvBatchATest.monster;
import static com.ygocraft.engine.PsvBatchCTest.activateWhenPossible;
import static com.ygocraft.engine.PsvBatchCTest.faceUp;
import static com.ygocraft.engine.PsvBatchCTest.setTrap;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Pharaoh's Servant (PSV), lot J : cartes prêtées, déguisées, monstre devenu Équipement. */
class PsvBatchJTest {
    static final CardData GRAVEROBBER = CardData.trap(61705417L, "Graverobber", TrapType.NORMAL, "");
    static final CardData KISEITAI = monster(4266839L, "Kiseitai", MonsterFrame.EFFECT, Attribute.DARK, MonsterRace.FIEND, 2, 300, 800);
    static final CardData RIOT = CardData.trap(9074847L, "Major Riot", TrapType.NORMAL, "");
    static final CardData HATS = CardData.trap(81210420L, "Magical Hats", TrapType.NORMAL, "");
    static final CardData PARACIDE = CardData.monster(27911549L, "Parasite Paracide", new com.ygocraft.engine.card.MonsterData(MonsterFrame.EFFECT,
            java.util.Set.of(com.ygocraft.engine.card.MonsterAbility.FLIP), Attribute.EARTH, MonsterRace.INSECT, 2, 500, 300), "");
    static final CardData HANE = CardData.monster(7089711L, "Hane-Hane", new com.ygocraft.engine.card.MonsterData(MonsterFrame.EFFECT,
            java.util.Set.of(com.ygocraft.engine.card.MonsterAbility.FLIP), Attribute.EARTH, MonsterRace.BEAST, 2, 450, 500), "");
    static final CardData POT = CardData.spell(55144522L, "Pot of Greed", SpellType.NORMAL, "");
    static final CardData LIGHT_INTERVENTION = CardData.trap(62867251L, "Light of Intervention", TrapType.CONTINUOUS, "");
    static final CardData STRONG = monster(991L, "Strong", MonsterFrame.NORMAL, Attribute.DARK, MonsterRace.FIEND, 4, 1800, 1000);
    static final CardData SMALL = monster(992L, "Small", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 3, 1000, 900);

    static final CardData JAR2 = CardData.monster(79106360L, "Morphing Jar #2", new com.ygocraft.engine.card.MonsterData(MonsterFrame.EFFECT,
            java.util.Set.of(com.ygocraft.engine.card.MonsterAbility.FLIP), Attribute.EARTH, MonsterRace.ROCK, 3, 800, 700), "");
    static final CardData SWORD = CardData.spell(61854111L, "Legendary Sword", SpellType.EQUIP, "");

    static final List<CardData> CARDS = List.of(GRAVEROBBER, KISEITAI, RIOT, HATS, PARACIDE, HANE, POT, LIGHT_INTERVENTION, STRONG, SMALL, BEAVER_WARRIOR, JAR2, SWORD);

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        PsvScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(CARDS.toArray(CardData[]::new)), s, DuelConfig.STANDARD, 41L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static CardInstance inHand(DuelEngine e, CardData d, int p) { return e.state().createCard(d, p, ZoneType.HAND); }

    static void toBattleStep(DuelEngine e, int turn) {
        advanceTo(e, turn, Phase.BATTLE);
        for (int i = 0; i < 6 && e.pendingDecision() instanceof PendingDecision.RespondWindow w; i++) ok(e.submit(w.player(), new Action.Pass()));
    }

    static CardInstance robbed(DuelEngine e) {
        CardInstance pot = put(e, POT, 1, ZoneType.GRAVEYARD, 0);
        CardInstance robber = setTrap(e, GRAVEROBBER, 0, 0);
        advanceTo(e, 3, Phase.MAIN1);
        ok(e.submit(0, new Action.Activate(robber.uid, "activate", List.of(pot.uid))));
        drain(e);
        return pot;
    }

    @Test
    void graverobberLendsTheSpellAndCosts2000WhenUsed() {
        DuelEngine e = engine();
        CardInstance pot = robbed(e);
        assertEquals(ZoneType.HAND, pot.zone());
        assertEquals(0, pot.controller());
        assertTrue(e.state().player(0).hand().contains(pot));
        assertEquals(8000, e.state().player(0).lifePoints(), "pas de dommages tant qu'elle n'est pas jouée");
        int hand = e.state().player(0).hand().size();
        ok(e.submit(0, new Action.Activate(pot.uid, "activate", List.of())));
        drain(e);
        assertEquals(hand - 1 + 2, e.state().player(0).hand().size());
        assertEquals(6000, e.state().player(0).lifePoints());
        assertTrue(e.state().player(1).graveyard().contains(pot), "elle retourne au Cimetière de son propriétaire");
    }

    @Test
    void graverobberUnusedSpellGoesBackAtTheEndOfTheTurn() {
        DuelEngine e = engine();
        CardInstance pot = robbed(e);
        advanceTo(e, 4, Phase.MAIN1);
        assertTrue(e.state().player(1).graveyard().contains(pot));
        assertEquals(8000, e.state().player(0).lifePoints());
    }

    @Test
    void kiseitaiEquipsItselfToTheAttackerWithoutDamageAndGivesLifePoints() {
        DuelEngine e = engine();
        CardInstance kiseitai = put(e, KISEITAI, 0, ZoneType.MONSTER_ZONE, 0);
        kiseitai.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance attacker = put(e, STRONG, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 2);
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, kiseitai.uid)));
        drain(e);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, kiseitai.zone(), "pas de calcul de dommages : pas détruite");
        assertEquals(0, kiseitai.controller(), "dans la zone de son contrôleur");
        assertEquals(8000, e.state().player(0).lifePoints());
        advanceTo(e, 3, Phase.MAIN1);
        assertEquals(8000, e.state().player(0).lifePoints(), "pas pendant votre Standby Phase");
        advanceTo(e, 4, Phase.MAIN1);
        assertEquals(8000 + 900, e.state().player(0).lifePoints());
    }

    @Test
    void kiseitaiFaceUpIsDestroyedNormally() {
        DuelEngine e = engine();
        CardInstance kiseitai = put(e, KISEITAI, 0, ZoneType.MONSTER_ZONE, 0);
        kiseitai.setPosition(BattlePosition.FACE_UP_DEFENSE);
        CardInstance attacker = put(e, STRONG, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 2);
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, kiseitai.uid)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, kiseitai.zone());
    }

    @Test
    void majorRiotAnswersAnOpponentsBounceAndReplacesEveryMonster() {
        DuelEngine e = engine();
        CardInstance riot = setTrap(e, RIOT, 0, 0);
        CardInstance mine = put(e, STRONG, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance second = put(e, SMALL, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance hane = put(e, HANE, 1, ZoneType.MONSTER_ZONE, 0);
        hane.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        advanceTo(e, 2, Phase.MAIN1);
        ok(e.submit(1, new Action.FlipSummon(hane.uid)));
        PendingDecision.PlaceTrigger t = assertInstanceOf(PendingDecision.PlaceTrigger.class, e.pendingDecision());
        ok(e.submit(1, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of(mine.uid))));
        activateWhenPossible(e, 0, riot, List.of());
        assertEquals(ZoneType.HAND, mine.zone());
        drain(e);
        assertEquals(1, e.state().player(0).monsters().size(), "1 monstre renvoyé par Major Riot : 1 Invoqué");
        assertEquals(1, e.state().player(1).monsters().size());
        e.state().monstersOnField().forEach(m -> assertEquals(BattlePosition.FACE_DOWN_DEFENSE, m.position()));
        assertNotEquals(ZoneType.MONSTER_ZONE, riot.zone());
        assertTrue(second.zone() == ZoneType.HAND || !second.isFaceUp());
    }

    private static DuelEngine hatsDuel(CardInstance[] out) {
        DuelEngine e = engine();
        out[0] = setTrap(e, HATS, 0, 0);
        out[1] = put(e, STRONG, 0, ZoneType.MONSTER_ZONE, 0);
        e.state().createCard(POT, 0, ZoneType.DECK);
        e.state().createCard(POT, 0, ZoneType.DECK);
        out[2] = put(e, SMALL, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStepWithHats(e);
        return e;
    }

    /** Magical Hats est activable dès le début de la Battle Phase : on passe pour l'utiliser pendant l'attaque. */
    private static void toBattleStepWithHats(DuelEngine e) { toBattleStep(e, 2); }

    @Test
    void magicalHatsHidesTheMonsterAmongTwoDisguisedCards() {
        CardInstance[] c = new CardInstance[3];
        DuelEngine e = hatsDuel(c);
        CardInstance strong = c[1];
        int oldUid = strong.uid;
        ok(e.submit(1, new Action.DeclareAttack(c[2].uid, strong.uid)));
        activateWhenPossible(e, 0, c[0], List.of());
        SubmitResult last = null;
        for (int i = 0; i < 10; i++) {
            if (e.pendingDecision() instanceof PendingDecision.RespondWindow w) last = e.submit(w.player(), new Action.Pass());
            else if (e.pendingDecision() instanceof PendingDecision.SelectCards q) last = e.submit(q.player(), new Action.Select(q.candidates().subList(0, q.min())));
            else break;
            ok(last);
        }
        List<CardInstance> hidden = e.state().player(0).monsters();
        assertEquals(3, hidden.size());
        hidden.forEach(m -> assertEquals(BattlePosition.FACE_DOWN_DEFENSE, m.position()));
        assertEquals(2, hidden.stream().filter(CardInstance::isDisguised).count());
        // l'adversaire ne peut reconnaître aucune des 3 cartes
        assertNotEquals(oldUid, strong.uid);
        e.viewFor(1).cards().stream().filter(v -> v.zone() == ZoneType.MONSTER_ZONE && v.controller() == 0).forEach(v -> {
            assertTrue(v.hidden());
            assertNotEquals(oldUid, v.uid());
        });
        assertFalse(e.submit(1, new Action.DeclareAttack(c[2].uid, oldUid)).accepted(), "l'ancien uid ne désigne plus rien");
        // l'attaque est rejouée : elle peut viser un chapeau, qui a 0 DEF
        CardInstance hat = hidden.stream().filter(CardInstance::isDisguised).findFirst().orElseThrow();
        ok(e.submit(1, new Action.DeclareAttack(c[2].uid, hat.uid)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, hat.zone());
        assertTrue(hat.data.isSpell(), "redevenue une Magie au Cimetière");
        advanceTo(e, 2, Phase.MAIN2);
        assertEquals(List.of(strong), e.state().player(0).monsters(), "l'autre chapeau est détruit à la fin de la Battle Phase");
        assertEquals(2, e.state().player(0).graveyard().stream().filter(x -> x.data.id() == POT.id()).count());
    }

    @Test
    void magicalHatsNeedsFaceDownMonstersToBeAllowed() {
        DuelEngine e = engine();
        CardInstance hats = setTrap(e, HATS, 0, 0);
        faceUp(e, LIGHT_INTERVENTION, 0, 1);
        put(e, STRONG, 0, ZoneType.MONSTER_ZONE, 0);
        e.state().createCard(POT, 0, ZoneType.DECK);
        e.state().createCard(POT, 0, ZoneType.DECK);
        CardInstance attacker = put(e, SMALL, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e, 2);
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, e.state().player(0).monsters().getFirst().uid)));
        assertTrue(e.activatable(0).stream().noneMatch(a -> a.uid() == hats.uid));
    }

    @Test
    void parasiteParacideWaitsInTheOpponentsDeckThenInfestsTheirField() {
        DuelEngine e = engine();
        CardInstance paracide = put(e, PARACIDE, 0, ZoneType.MONSTER_ZONE, 0);
        paracide.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance theirs = put(e, STRONG, 1, ZoneType.MONSTER_ZONE, 0);
        advanceTo(e, 3, Phase.MAIN1);
        int deck = e.state().player(1).deck().size();
        ok(e.submit(0, new Action.FlipSummon(paracide.uid)));
        drain(e);
        assertEquals(deck + 1, e.state().player(1).deck().size());
        CardInstance hidden = e.state().player(1).deck().stream().filter(x -> x.data.id() == PARACIDE.id()).findFirst().orElseThrow();
        assertEquals(0, hidden.owner);
        e.state().moveCard(hidden, ZoneType.DECK, 1, 0);            // dessus du Deck (nouvel exemplaire)
        hidden = e.state().player(1).deck().getFirst();
        assertEquals(PARACIDE.id(), hidden.data.id(), "elle reste dans le Deck adverse");
        advanceTo(e, 4, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, hidden.zone());
        assertEquals(1, hidden.controller());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, hidden.position());
        assertEquals(7000, e.state().player(1).lifePoints());
        CardInstance mine = put(e, STRONG, 0, ZoneType.MONSTER_ZONE, 3);
        assertEquals(MonsterRace.INSECT, e.currentRace(theirs));
        assertEquals(MonsterRace.FIEND, e.currentRace(mine), "seulement le Terrain de l'adversaire");
    }

    /** Plantage trouvé par les duels de bots : le monstre équipé retourne dans le Deck (et y reçoit un nouvel uid). */
    @Test
    void equipCardIsDestroyedWhenItsMonsterReturnsToTheDeck() {
        DuelEngine e = engine();
        CardInstance warrior = put(e, SMALL, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance jar = put(e, JAR2, 0, ZoneType.MONSTER_ZONE, 1);
        jar.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance sword = inHand(e, SWORD, 0);
        ok(e.submit(0, new Action.Activate(sword.uid, "activate", List.of(warrior.uid))));
        drain(e);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, sword.zone());
        ok(e.submit(0, new Action.FlipSummon(jar.uid)));
        drain(e);
        assertFalse(e.state().player(0).monsters().contains(warrior));
        assertEquals(ZoneType.GRAVEYARD, sword.zone());
    }
}
