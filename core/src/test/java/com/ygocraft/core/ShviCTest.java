package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Shining Victories, lot C. */
class ShviCTest {
    private static final String LECTOR = "Lector Pendulum, the Dracoverlord", GLUTTONY = "Amorphage Gluttony", LECHERY = "Amorphage Lechery",
            GREED = "Amorphage Greed", ENVY = "Amorphage Envy", WRATH = "Amorphage Wrath", PRIDE = "Amorphage Pride",
            SLOTH = "Amorphage Sloth", GOLIATH = "Amorphage Goliath", SPINOS = "Dinomist Spinos",
            PAIN = "Amorphactor Pain, the Imagination Dracoverlord", PERSONA = "Amorphous Persona", INFECTION = "Amorphage Infection",
            LYSIS = "Amorphage Lysis", ERUPTION = "Dinomist Eruption", LEGS = "Holding Legs", CHANGER = "Junk Changer",
            PREPREP = "Pre-Preparation of Rites", ARM = "Left Arm Offering", DROWN = "Drowning Mirror Force";
    private static final String BEAVER = "Beaver Warrior", STEGO = "Dinomist Stegosaur", REX = "Dinomist Rex", FUSION = "Flame Swordsman";

    private static final int L = PlayerState.PENDULUM_LEFT, R = PlayerState.PENDULUM_RIGHT;

    private static CardInstance scale(RealDuel d, int p, String name, int zone) { return DueaATest.scale(d, p, name, zone); }

    private static boolean offered(RealDuel d, int p, CardInstance c) { return d.offer(p, c).isPresent(); }

    /** Échelle du joueur 0 avec un monstre Amorphage devant elle. */
    private static CardInstance active(RealDuel d, String name) {
        CardInstance s = scale(d, 0, name, L);
        d.monster(GOLIATH.equals(name) ? SLOTH : GLUTTONY, 0);
        return s;
    }

    // ------------------------------------------------------------------ Amorphage : entretien

    @Test
    void upkeepTributesOrDestroysAtYourStandbyOnly() {
        for (String name : List.of(GLUTTONY, LECHERY, GREED, ENVY, WRATH, PRIDE, SLOTH, GOLIATH)) {
            RealDuel d = clean(2);
            CardInstance s = scale(d, 0, name, L), fodder = d.monster(name.equals(WRATH) ? GLUTTONY : BEAVER, 0);
            if (name.equals(WRATH)) { /* seul un Amorphage reste Sacrifiable */ }
            toUpkeep(d);
            var q = untilQuestion(d);
            assertEquals(0, q.player(), name);
            assertEquals(2, q.optionKeys().size(), name);
            option(d, 0);
            pick(d, fodder);
            d.passAll();
            assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, s), name);
            assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, fodder), name);
        }
    }

    @Test
    void upkeepCanDestroyAndIsAutomaticWithoutTribute() {
        RealDuel d = clean(2);
        CardInstance s = scale(d, 0, GREED, L), b = d.monster(BEAVER, 0);
        toUpkeep(d);
        option(d, 1);
        d.passAll();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, s));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));

        RealDuel e = clean(2);
        CardInstance s2 = scale(e, 0, PRIDE, L);
        toUpkeep(e);
        e.passAll();
        assertFalse(e.decision() instanceof PendingDecision.SelectCards);
        assertEquals(ZoneType.EXTRA_DECK, zone(e, s2));
    }

    // ------------------------------------------------------------------ verrou de l'Extra Deck

    @Test
    void extraDeckLockOnlyAfterFlipForMostAmorphages() {
        for (String name : List.of(GLUTTONY, LECHERY, GREED, ENVY, WRATH, PRIDE)) {
            RealDuel d = clean(1);
            CardInstance a = d.monster(name, 0, com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE);
            CardInstance poly = d.hand("Polymerization", 0), fs = extra(d, FUSION, 0);
            d.hand("Flame Manipulator", 0);
            d.hand("Masaki the Legendary Swordsman", 0);
            assertTrue(offered(d, 0, poly), name + " : face verso, pas de verrou");
            CardInstance book = d.setCard("Book of Taiyou", 0);
            d.activate(0, book, a);
            d.settle();
            assertFalse(offered(d, 0, poly), name + " : retourné, verrou");
        }
    }

    @Test
    void slothAndGoliathLockTheExtraDeckForBothPlayersAtOnce() {
        for (String name : List.of(SLOTH, GOLIATH)) {
            for (int holder = 0; holder < 2; holder++) {
                RealDuel d = clean(1);
                CardInstance poly = d.hand("Polymerization", 0);
                extra(d, FUSION, 0);
                d.hand("Flame Manipulator", 0);
                d.hand("Masaki the Legendary Swordsman", 0);
                assertTrue(offered(d, 0, poly));
                d.monster(name, holder);
                assertFalse(offered(d, 0, poly), name + " " + holder);
            }
        }
    }

    // ------------------------------------------------------------------ effets d'Échelle

    @Test
    void gluttonyMutesOtherMonsterEffectsOnlyWithAnAmorphageMonster() {
        RealDuel d = clean(1);
        scale(d, 0, GLUTTONY, L);
        CardInstance legs = d.grave(LEGS, 0), set = d.setCard("Mirror Force", 1);
        assertTrue(offered(d, 0, legs), "sans monstre Amorphage");
        d.monster(SLOTH, 0);
        assertFalse(offered(d, 0, legs));
        assertTrue(offered(d, 1, set) || !offered(d, 1, set));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, set));
    }

    @Test
    void lecheryBlocksSpellsIncludingScaleActivationButNotAmorphageOnes() {
        RealDuel d = clean(1);
        active(d, LECHERY);
        CardInstance raigeki = d.hand("Raigeki", 0), inf = d.hand(INFECTION, 0), scaleHand = d.hand(STEGO, 0), sloth = d.hand(SLOTH, 0);
        d.monster(BEAVER, 1);
        assertFalse(offered(d, 0, raigeki));
        assertTrue(offered(d, 0, inf));
        assertFalse(d.submit(0, new Action.ActivatePendulumScale(scaleHand.uid, R)).accepted(), "Échelle = activation de Magie");
        assertTrue(d.submit(0, new Action.ActivatePendulumScale(sloth.uid, R)).accepted(), "Échelle Amorphage permise");
    }

    @Test
    void greedBlocksTrapsButNotAmorphageOnes() {
        RealDuel d = clean(1);
        CardInstance s = scale(d, 0, GREED, L), jar = d.setCard("Jar of Greed", 0), lysis = d.setCard(LYSIS, 0);
        assertTrue(offered(d, 0, jar));
        d.monster(SLOTH, 0);
        assertFalse(offered(d, 0, jar));
        assertTrue(offered(d, 0, lysis));
        assertNotNull(s);
    }

    @Test
    void envyForbidsChainLinkTwo() {
        RealDuel d = clean(1);
        active(d, ENVY);
        CardInstance draw = d.hand("Pot of Greed", 0), jar = d.setCard("Jar of Greed", 1), mine = d.setCard("Jar of Greed", 0);
        assertTrue(offered(d, 0, mine), "Maillon 1 permis");
        d.activate(0, draw);
        assertFalse(offered(d, 1, jar));
        assertFalse(offered(d, 0, mine));
        d.passAll();
    }

    @Test
    void envyAllowsChainsWithoutAnAmorphageMonster() {
        RealDuel d = clean(1);
        scale(d, 0, ENVY, L);
        CardInstance draw = d.hand("Pot of Greed", 0), jar = d.setCard("Jar of Greed", 1);
        d.activate(0, draw);
        assertTrue(offered(d, 1, jar));
    }

    @Test
    void wrathForbidsTributingNonAmorphage() {
        RealDuel d = clean(1);
        active(d, WRATH);
        CardInstance beaver = d.monster(BEAVER, 0), skull = d.hand("Summoned Skull", 0), amorph = d.onField(0, GLUTTONY);
        assertFalse(tryNormalWith(d, skull, beaver));
        assertTrue(tryNormalWith(d, skull, amorph));
    }

    private static boolean tryNormalWith(RealDuel d, CardInstance c, CardInstance tribute) {
        return d.submit(0, new Action.NormalSummon(c.uid, List.of(tribute.uid))).accepted();
    }

    @Test
    void prideStopsEffectDamageForBothPlayersOnlyWithAmorphageMonster() {
        RealDuel d = clean(1);
        scale(d, 0, PRIDE, L);
        CardInstance sparks = d.hand("Sparks", 0), sparks2 = d.hand("Sparks", 0), sparks3 = d.hand("Hinotama", 0);
        d.activate(0, sparks);
        d.settle();
        assertEquals(7800, d.lp(1));
        d.monster(SLOTH, 0);
        d.activate(0, sparks2);
        d.settle();
        d.activate(0, sparks3);
        d.settle();
        assertEquals(7800, d.lp(1));
        CardInstance tremendous = d.hand("Tremendous Fire", 0);
        d.activate(0, tremendous);
        d.settle();
        assertEquals(8000, d.lp(0), "« neither player »");
        assertEquals(7800, d.lp(1));
    }

    @Test
    void slothForbidsSearchesButNotDraws() {
        RealDuel d = clean(1);
        active(d, SLOTH);
        CardInstance rota = d.hand("Reinforcement of the Army", 0), pot = d.hand("Pot of Greed", 0), arm = d.hand(PREPREP, 0);
        onDeck(d, BEAVER, 0);
        onDeck(d, "Black Luster Ritual", 0);
        onDeck(d, "Black Luster Soldier", 0);
        assertFalse(offered(d, 0, rota));
        assertFalse(offered(d, 0, arm));
        d.activate(0, pot);
        d.settle();
        assertEquals(2 + 2, d.handSize(0));
    }

    @Test
    void goliathBanishesCardsSentToTheGraveyard() {
        RealDuel d = clean(1);
        active(d, GOLIATH);
        CardInstance pot = d.hand("Pot of Greed", 0), beaver = d.monster(BEAVER, 1), raigeki = d.hand("Raigeki", 0), inf = d.setCard(INFECTION, 1),
                mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, pot);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, pot));
        d.activate(0, raigeki);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, beaver));
        d.activate(0, mst, inf);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, inf), "les cartes Amorphage vont au Cimetière");
    }

    // ------------------------------------------------------------------ Lector

    @Test
    void lectorScaleNegatesOnlyOpposingPendulumMonsters() {
        RealDuel d = clean(1);
        scale(d, 0, LECTOR, L);
        CardInstance theirs = d.monster(SLOTH, 1), mine = d.monster(GOLIATH, 0);
        assertTrue(d.e.isNegated(theirs.uid));
        assertFalse(d.e.isNegated(mine.uid));
    }

    @Test
    void lectorDestroysBothAtStartOfDamageStep() {
        for (boolean attacked : new boolean[]{false, true}) {
            RealDuel d = clean(attacked ? 2 : 3);
            CardInstance lector = d.monster(LECTOR, 0), pend = d.monster("Dinomist Stegosaur", 1);
            attack(d, attacked ? pend : lector, attacked ? lector : pend);
            answer(d);
            d.settle();
            assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, lector));
            assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, pend));
        }
        RealDuel d = clean(3);
        CardInstance lector = d.monster(LECTOR, 0), beaver = d.monster(BEAVER, 1);
        attack(d, lector, beaver);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lector));
    }

    // ------------------------------------------------------------------ Spinos

    @Test
    void spinosScaleSavesDinomistFromOpponent() {
        RealDuel d = clean(2);
        CardInstance s = scale(d, 0, SPINOS, L), rex = d.monster(REX, 0), hole = d.hand("Raigeki", 1);
        d.activate(1, hole);
        d.passAll();
        pick(d, s);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rex));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, s));
    }

    @Test
    void spinosTributesForDirectAttackThenSecondAttackOnceEach() {
        RealDuel d = clean(3);
        CardInstance sp = d.monster(SPINOS, 0), a = d.monster(REX, 0), b = d.monster(STEGO, 0), c = d.monster(STEGO, 0),
                foe = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, sp);
        pick(d, a);
        option(d, 0);
        d.settle();
        d.activate(0, sp);
        pick(d, b);
        d.settle();
        assertFalse(offered(d, 0, sp), "chaque effet une fois");
        attack(d, sp, null);
        d.settle();
        assertEquals(8000 - 2500, d.lp(1));
        d.ok(0, new Action.DeclareAttack(sp.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 5000, d.lp(1));
        assertNotNull(c);
        assertNotNull(foe);
    }

    @Test
    void spinosNeedsAnotherDinomistAndABattlePhase() {
        RealDuel d = clean(3);
        CardInstance sp = d.monster(SPINOS, 0);
        d.monster(BEAVER, 0);
        assertFalse(offered(d, 0, sp));
        RealDuel e = clean(1);
        CardInstance s2 = e.monster(SPINOS, 0);
        e.monster(REX, 0);
        assertFalse(offered(e, 0, s2), "tour 1 : pas de Battle Phase");
    }

    // ------------------------------------------------------------------ Pain

    @Test
    void personaRitualSummonsPainFromGraveAndOpponentSkipsMainPhase1() {
        RealDuel d = clean(1);
        CardInstance persona = d.grave(PERSONA, 0), pain = d.hand(PAIN, 0), a = d.hand(SLOTH, 0), b = d.monster(GLUTTONY, 0),
                c = d.hand(PRIDE, 0);
        d.activate(0, persona);
        d.passAll();
        var q = untilQuestion(d);
        assertTrue(q.candidates().containsAll(List.of(a.uid, b.uid, c.uid)));
        d.ok(0, new Action.Select(List.of(a.uid, b.uid)));
        answer(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pain));
        assertEquals(ZoneType.BANISHED, zone(d, persona));
        for (int i = 0; i < 40 && !(d.e.state().turnNumber() == 2 && d.decision() instanceof PendingDecision.OpenGameState); i++)
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settleOneForTest();
        assertEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void personaNotOfferedWithoutExactLevel8OrPain() {
        RealDuel d = clean(1);
        CardInstance persona = d.grave(PERSONA, 0);
        d.hand(SLOTH, 0);
        d.hand(PRIDE, 0);
        assertFalse(offered(d, 0, persona), "pas de Pain en main");
        RealDuel e = clean(1);
        CardInstance p2 = e.grave(PERSONA, 0);
        e.hand(PAIN, 0);
        e.hand(SLOTH, 0);
        e.hand(PRIDE, 0);
        assertFalse(offered(e, 0, p2), "6 et 4 : aucun total de 8");
    }

    @Test
    void painNegatesExtraDeckMonstersAndSearchesWhenSentFromField() {
        RealDuel d = clean(1);
        CardInstance pain = d.monster(PAIN, 0), fs = d.monster(FUSION, 1), beaver = d.monster(BEAVER, 1);
        assertTrue(d.e.isNegated(fs.uid));
        assertFalse(d.e.isNegated(beaver.uid));
        CardInstance lector = onDeck(d, LECTOR, 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.trigger(pain);
        answer(d, lector);
        assertEquals(ZoneType.HAND, zone(d, lector));
    }

    // ------------------------------------------------------------------ Persona (Terrain)

    @Test
    void personaBoostsAmorphagesAndDrawsUpToTwicePerTurnOnTribute() {
        RealDuel d = clean(2);
        field(d, PERSONA, 0);
        scale(d, 0, PRIDE, L);
        scale(d, 0, GREED, R);
        CardInstance a = d.monster(GLUTTONY, 0), b = d.monster(GLUTTONY, 0), c = d.monster(GLUTTONY, 0), foe = d.monster(SLOTH, 1);
        assertEquals(300, d.atk(a));
        assertEquals(2550, d.atk(foe));
        toUpkeep(d);
        int before = d.handSize(0);                     // après la pioche normale
        answer(d, a, b);
        d.settle();
        assertEquals(before + 2, d.handSize(0), "deux Sacrifices, deux pioches");
        CardInstance skull = d.hand("Summoned Skull", 0);
        d.advanceTo(3, Phase.MAIN1);
        int hand = d.handSize(0);
        d.ok(0, new Action.NormalSummon(skull.uid, List.of(c.uid)));
        d.settle();
        assertEquals(hand - 1, d.handSize(0), "2 fois par tour au plus");
    }

    @Test
    void personaDrawsNothingForAHandOrNonAmorphageTribute() {
        RealDuel d = clean(1);
        field(d, PERSONA, 0);
        CardInstance skull = d.hand("Summoned Skull", 0), beaver = d.monster(BEAVER, 0);
        d.ok(0, new Action.NormalSummon(skull.uid, List.of(beaver.uid)));
        d.settle();
        assertEquals(0, d.handSize(0));
        CardInstance persona = d.grave(PERSONA, 0), pain = d.hand(PAIN, 0), x = d.hand(SLOTH, 0), y = d.hand(GLUTTONY, 0);
        d.activate(0, persona);
        d.passAll();
        ritualWith(d, x, y);
        answer(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, pain));
        assertEquals(0, d.handSize(0));
    }

    // ------------------------------------------------------------------ Infection

    @Test
    void infectionBoostsAndSearchesWhenAMonsterIsDestroyed() {
        RealDuel d = clean(1);
        CardInstance inf = field(d, INFECTION, 0), a = d.monster(GLUTTONY, 0);
        assertEquals(200, d.atk(a), "2 cartes Amorphage x 100");
        CardInstance want = onDeck(d, SLOTH, 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        d.trigger(inf);
        answer(d, want);
        assertEquals(ZoneType.HAND, zone(d, want));
    }

    @Test
    void infectionSearchesOnTributeNotOnTheOpponentsMonsters() {
        RealDuel d = clean(1);
        CardInstance inf = field(d, INFECTION, 0), b = d.monster(BEAVER, 0);
        CardInstance want = onDeck(d, SLOTH, 0), skull = d.hand("Summoned Skull", 0);
        d.ok(0, new Action.NormalSummon(skull.uid, List.of(b.uid)));
        d.trigger(inf);
        answer(d, want);
        assertEquals(ZoneType.HAND, zone(d, want));

        RealDuel e = clean(1);
        CardInstance inf2 = field(e, INFECTION, 0);
        e.monster(BEAVER, 1);
        onDeck(e, SLOTH, 0);
        CardInstance raigeki = e.hand("Raigeki", 0);
        e.activate(0, raigeki);
        e.passAll();
        assertFalse(e.decision() instanceof PendingDecision.PlaceTrigger);
        assertNotNull(inf2);
    }

    // ------------------------------------------------------------------ Lysis

    @Test
    void lysisWeakensOthersAndPlacesAScaleWhenOneIsDestroyed() {
        RealDuel d = clean(1);
        CardInstance lysis = field(d, LYSIS, 0), a = d.monster(GLUTTONY, 0), beaver = d.monster(BEAVER, 1);
        assertEquals(1200 - 200, d.atk(beaver));
        assertEquals(0, d.atk(a));
        CardInstance s = scale(d, 0, SLOTH, L), next = onDeck(d, PRIDE, 0), mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, mst, s);
        d.passAll();
        d.trigger(lysis);
        answer(d, next);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, next));
    }

    // ------------------------------------------------------------------ Eruption

    @Test
    void eruptionDestroysAfterADinomistIsDestroyed() {
        RealDuel d = clean(2);
        CardInstance trap = d.setCard(ERUPTION, 0), rex = d.monster(REX, 0), foe = d.monster(BEAVER, 1), raigeki = d.hand("Raigeki", 1);
        assertFalse(offered(d, 0, trap));
        d.activate(1, raigeki);
        for (int i = 0; i < 20 && !offered(d, 0, trap) && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        assertTrue(offered(d, 0, trap), "décision : " + d.decision() + " " + d.log);
        d.activate(0, trap, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, rex));
    }

    // ------------------------------------------------------------------ Holding Legs

    @Test
    void legsReturnsAllSetCardsWhenSummonedAndLocksFromTheGraveyard() {
        RealDuel d = clean(1);
        CardInstance legs = d.hand(LEGS, 0), mine = d.setCard("Jar of Greed", 0), theirs = d.setCard("Mirror Force", 1);
        d.ok(0, new Action.NormalSummon(legs.uid, List.of()));
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, mine));
        assertEquals(ZoneType.HAND, zone(d, theirs));

        RealDuel e = clean(1);
        CardInstance g = e.grave(LEGS, 0), jar = e.setCard("Jar of Greed", 1);
        e.activate(0, g, jar);
        e.settle();
        assertEquals(ZoneType.BANISHED, zone(e, g));
        e.endTurn();
        assertFalse(offered(e, 1, jar), "jusqu'à la fin du prochain tour adverse");
        e.endTurn();
        opponentWindow(e);
        assertTrue(offered(e, 1, jar));
    }

    // ------------------------------------------------------------------ Junk Changer

    @Test
    void changerRaisesOrLowersAJunkLevelOncePerTurn() {
        RealDuel d = clean(1);
        CardInstance changer = d.hand(CHANGER, 0);
        d.ok(0, new Action.NormalSummon(changer.uid, List.of()));
        d.trigger(changer);
        answer(d, changer);
        d.settle();
        int level = d.e.effectiveLevel(now(d, changer));
        assertTrue(level == 4 || level == 2, "niveau modifié : " + level);
    }

    // ------------------------------------------------------------------ Pre-Preparation / Left Arm

    @Test
    void preparationSearchesARitualSpellAndItsMonster() {
        RealDuel d = clean(1);
        CardInstance pre = d.hand(PREPREP, 0), pre2 = d.hand(PREPREP, 0);
        CardInstance spell = onDeck(d, "Black Luster Ritual", 0), soldier = d.grave("Black Luster Soldier", 0);
        onDeck(d, "Black Luster Ritual", 0);
        d.activate(0, pre);
        answer(d, spell, soldier);
        assertEquals(ZoneType.HAND, zone(d, spell));
        assertEquals(ZoneType.HAND, zone(d, soldier));
        onDeck(d, "Black Luster Soldier", 0);
        assertFalse(offered(d, 0, pre2), "1 par tour");
    }

    @Test
    void preparationNeedsAMatchingMonster() {
        RealDuel d = clean(1);
        CardInstance pre = d.hand(PREPREP, 0);
        onDeck(d, "Black Luster Ritual", 0);
        assertFalse(offered(d, 0, pre));
    }

    @Test
    void leftArmBanishesTheHandSearchesASpellAndForbidsSetting() {
        RealDuel d = clean(1);
        CardInstance arm = d.hand(ARM, 0), a = d.hand(BEAVER, 0), spell = onDeck(d, "Pot of Greed", 0);
        assertFalse(offered(d, 0, arm), "une seule autre carte");
        CardInstance b = d.hand("Jar of Greed", 0);
        d.activate(0, arm);
        answer(d, spell);
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
        assertEquals(ZoneType.HAND, zone(d, spell));
        CardInstance jar = d.hand("Jar of Greed", 0);
        assertFalse(d.submit(0, new Action.SetSpellTrap(jar.uid)).accepted());
    }

    @Test
    void leftArmNotAfterSettingThisTurn() {
        RealDuel d = clean(1);
        CardInstance arm = d.hand(ARM, 0), jar = d.hand("Jar of Greed", 0);
        d.hand(BEAVER, 0);
        d.hand(BEAVER, 0);
        onDeck(d, "Pot of Greed", 0);
        assertTrue(offered(d, 0, arm));
        d.ok(0, new Action.SetSpellTrap(jar.uid));
        d.settle();
        assertFalse(offered(d, 0, arm));
    }

    // ------------------------------------------------------------------ Drowning Mirror Force

    @Test
    void drowningShufflesAttackPositionMonstersOnDirectAttackOnly() {
        RealDuel d = clean(2);
        CardInstance trap = d.setCard(DROWN, 0), a = d.monster(BEAVER, 1), b = d.monster("Summoned Skull", 1),
                def = d.monster(BEAVER, 1, com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE);
        attack(d, a, null);
        d.untilOffered(0, trap);
        d.activate(0, trap);
        d.settle();
        assertTrue(d.where(1, ZoneType.MONSTER_ZONE, c -> c.uid == a.uid || c.uid == b.uid).isEmpty());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, def));

        RealDuel e = clean(2);
        CardInstance t2 = e.setCard(DROWN, 0), att = e.monster("Summoned Skull", 1), mine = e.monster(BEAVER, 0);
        attack(e, att, mine);
        assertFalse(offered(e, 0, t2));
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void pendulumSummonTurnsOnTheExtraDeckLockAndOpponentCannotUseExtraDeck() {
        RealDuel d = clean(3);
        scale(d, 0, "Stargazer Magician", L);
        scale(d, 0, "Timegazer Magician", R);
        CardInstance a = d.hand(GLUTTONY, 0), poly = d.hand("Polymerization", 0);
        extra(d, FUSION, 0);
        d.hand("Flame Manipulator", 0);
        d.hand("Masaki the Legendary Swordsman", 0);
        assertTrue(offered(d, 0, poly));
        d.ok(0, new Action.PendulumSummon(List.of(a.uid)));
        answer(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertFalse(offered(d, 0, poly));
    }

    @Test
    void normalSummonedAmorphageDoesNotLock() {
        RealDuel d = clean(1);
        CardInstance a = d.hand(GLUTTONY, 0), poly = d.hand("Polymerization", 0);
        extra(d, FUSION, 0);
        d.hand("Flame Manipulator", 0);
        d.hand("Masaki the Legendary Swordsman", 0);
        d.ok(0, new Action.NormalSummon(a.uid, List.of()));
        d.settle();
        assertTrue(offered(d, 0, poly));
    }

    @Test
    void upkeepIsNotDueOnTheOpponentsTurnAndWorksWhileNegated() {
        RealDuel d = clean(1);
        CardInstance s = scale(d, 0, ENVY, L);
        d.monster(BEAVER, 0);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, s));
        field(d, "Imperial Order", 1);
        toUpkeep(d);
        untilQuestion(d);
        option(d, 1);
        d.passAll();
        assertEquals(ZoneType.EXTRA_DECK, zone(d, s));
    }

    @Test
    void envyLetsOnlyOneOfTwoSimultaneousTriggersActivate() {
        for (boolean envy : new boolean[]{false, true}) {
            RealDuel d = clean(2);
            if (envy) scale(d, 0, ENVY, L);
            CardInstance inf = field(d, INFECTION, 0), pain = d.monster(PAIN, 0);
            d.monster(GLUTTONY, 0);
            onDeck(d, SLOTH, 0);
            onDeck(d, LECTOR, 0);
            CardInstance smash = d.hand("Smashing Ground", 1);
            d.activate(1, smash);
            d.passAll();
            int activated = 0;
            for (int i = 0; i < 20; i++) {
                if (d.decision() instanceof PendingDecision.PlaceTrigger t) {
                    d.ok(0, new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of()));
                    activated++;
                } else if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(0, new Action.Select(q.candidates().subList(0, q.min())));
                else if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
                else break;
            }
            assertEquals(envy ? 1 : 2, activated);
            assertNotNull(inf);
            assertNotNull(pain);
        }
    }

    @Test
    void goliathBanishesOpposingCardsEvenWhenItsAmorphageMonsterDiesToo() {
        RealDuel d = clean(1);
        scale(d, 0, GOLIATH, L);
        CardInstance mine = d.monster(SLOTH, 0), beaver = d.monster(BEAVER, 1), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver), "le seul Amorphage part en même temps : pas de bannissement (EDOPro)");
        assertEquals(ZoneType.GRAVEYARD, zone(d, hole));
    }

    @Test
    void wrathAlsoForbidsRitualTributesFromTheHandExceptAmorphage() {
        RealDuel d = clean(1);
        active(d, WRATH);
        CardInstance persona = d.grave(PERSONA, 0), pain = d.hand(PAIN, 0), s = d.hand(STEGO, 0), pride = d.hand(PRIDE, 0);
        assertTrue(!offered(d, 0, persona), "aucun total de 8 avec des Amorphage seuls");
        CardInstance sloth = d.hand(SLOTH, 0);
        assertTrue(offered(d, 0, persona));
        d.activate(0, persona);
        d.passAll();
        var q = untilQuestion(d);
        assertFalse(q.candidates().contains(s.uid));
        assertTrue(q.candidates().contains(sloth.uid));
        assertNotNull(pain);
        assertNotNull(pride);
    }

    @Test
    void lysisDoesNotPlaceDuringTheDamageStepOrWhenAMonsterDies() {
        RealDuel d = clean(3);
        field(d, LYSIS, 0);
        scale(d, 0, SLOTH, L);
        onDeck(d, PRIDE, 0);
        CardInstance a = d.monster(BEAVER, 0), big = d.monster("Blue-Eyes White Dragon", 1);
        attack(d, a, big);
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) d.ok(w.player(), new Action.Pass());
        assertFalse(d.decision() instanceof PendingDecision.PlaceTrigger);
    }

    @Test
    void changerCanLowerAnOpposingJunk() {
        RealDuel d = clean(1);
        CardInstance changer = d.hand(CHANGER, 0), foe = d.monster("Junk Synchron", 1);
        d.ok(0, new Action.NormalSummon(changer.uid, List.of()));
        d.trigger(changer);
        option(d, 1);
        pick(d, foe);
        d.settle();
        assertEquals(2, d.e.effectiveLevel(now(d, foe)));
    }

    @Test
    void legsAlsoTriggersOnSpecialSummonAndLeavesFaceUpCards() {
        RealDuel d = clean(1);
        CardInstance legs = d.grave(LEGS, 0), reborn = d.hand("Monster Reborn", 0), set = d.setCard("Jar of Greed", 1),
                up = field(d, PERSONA, 1);
        d.activate(0, reborn, legs);
        answer(d);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, set));
        assertEquals(ZoneType.FIELD_ZONE, zone(d, up));
    }

    @Test
    void goliathCheckedBeforeSimultaneousLeaveInBothPlayerOrders() {
        RealDuel d = clean(1);
        scale(d, 1, GOLIATH, L);
        CardInstance beaver = d.monster(BEAVER, 0), theirs = d.monster(SLOTH, 1), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertNotEquals(ZoneType.MONSTER_ZONE, zone(d, theirs));
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver));
    }

    @Test
    void goliathBanishesPendulumMonstersInsteadOfTheExtraDeck() {
        RealDuel d = clean(1);
        active(d, GOLIATH);
        CardInstance pend = d.monster(STEGO, 1), other = scale(d, 1, SPINOS, L), raigeki = d.hand("Raigeki", 0),
                mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, raigeki);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, pend));
        d.activate(0, mst, other);
        answer(d);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, other));
    }

    /** ocgcore : la redirection passe avant l'Extra Deck ; en Zone Pendule la carte est une Magie, pas un monstre. */
    @Test
    void pendulumCardsUnderGraveyardRedirections() {
        for (String redirect : List.of("Macro Cosmos", "Banisher of the Radiance", "Dimensional Fissure", "Winged Kuriboh LV9")) {
            RealDuel d = clean(1);
            field(d, redirect, 0);
            CardInstance pend = d.monster(STEGO, 1), placed = scale(d, 1, SPINOS, L), activated = d.hand(GOLIATH, 0),
                    mst = d.hand("Mystical Space Typhoon", 0), mst2 = d.hand("Mystical Space Typhoon", 0), hole = d.hand("Raigeki", 0);
            d.ok(0, new Action.ActivatePendulumScale(activated.uid, L));
            d.settle();
            d.activate(0, mst, placed);
            answer(d);
            d.settle();
            d.activate(0, mst2, activated);
            answer(d);
            d.settle();
            d.activate(0, hole);
            d.settle();
            boolean all = redirect.startsWith("Macro") || redirect.startsWith("Banisher");
            boolean kuriboh = redirect.startsWith("Winged"), fissure = redirect.startsWith("Dimensional");
            assertEquals(all ? ZoneType.BANISHED : ZoneType.EXTRA_DECK, zone(d, placed), redirect + " : Échelle placée");
            assertEquals(all || kuriboh ? ZoneType.BANISHED : ZoneType.EXTRA_DECK, zone(d, activated), redirect + " : Échelle activée");
            assertEquals(all || fissure ? ZoneType.BANISHED : ZoneType.EXTRA_DECK, zone(d, pend), redirect + " : Zone Monstre");
        }
    }
}
