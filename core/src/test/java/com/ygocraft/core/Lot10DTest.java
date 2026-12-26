package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** The Shining Darkness, lot D (Aile Noire, Infernity, annulations et retraits). */
class Lot10DTest {
    static final String FILL = "Beaver Warrior";                        // 1200/1500, Guerrier-Bête Terre Niveau 4
    static final String GALE = "Blackwing - Gale the Whirlwind", BORA = "Blackwing - Bora the Spear";
    static final String DWARF = "Infernity Dwarf", GUARD = "Infernity Guardian", BEAST = "Infernity Beast";

    /** Tour {@code t}, mains vides. */
    private static RealDuel empty(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    private static void direct(RealDuel d, CardInstance a) { d.ok(d.e.state().turnPlayer(), new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT)); }

    private static void offered(RealDuel d, int p, CardInstance c) { d.untilOffered(p, c); }

    private static void run(RealDuel d) { d.passAll(); d.settle(); }

    private static ZoneType z(RealDuel d, CardInstance c) { return zone(d, c); }

    // ------------------------------------------------------------------ Aile Noire

    @Test
    void ghibliJumpsFromHandOnADirectAttackAndSwapsItsOriginalStats() {
        RealDuel d = turn(2);
        CardInstance g = d.hand("Blackwing - Ghibli the Searing Wind", 0), a = d.monster(FILL, 1);
        d.toBattle(2);
        direct(d, a);
        fire(d, g);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, g));

        d = turn(3);
        g = d.monster("Blackwing - Ghibli the Searing Wind", 0);
        d.activate(0, g);
        run(d);
        assertEquals(1600, d.atk(g));
        assertEquals(0, d.e.effectiveDef(now(d, g)));
        assertFalse(d.canUse(0, g), "une fois par tour");
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(0, d.atk(g), "jusqu'à la fin du tour");
        assertEquals(1600, d.e.effectiveDef(now(d, g)));
    }

    @Test
    void ghibliIsNotOfferedForAnAttackOnAMonster() {
        RealDuel d = turn(2);
        CardInstance g = d.hand("Blackwing - Ghibli the Searing Wind", 0), a = d.monster(FILL, 1), t = d.monster(FILL, 0, DEF);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(a.uid, t.uid));
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, g));
            d.ok(w.player(), new Action.Pass());
        }
    }

    @Test
    void gustNeedsAnEmptyFieldAndWeakensAttackersOfBlackwings() {
        RealDuel d = turn(3);
        CardInstance g = d.hand("Blackwing - Gust the Backblast", 0);
        procedure(d, 0, g);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, g));
        d = turn(3);
        g = d.hand("Blackwing - Gust the Backblast", 0);
        d.setCard("Dark Hole", 0);
        assertFalse(tryProcedure(d, 0, g), "pas de carte du tout");

        d = turn(2);
        g = d.monster("Blackwing - Gust the Backblast", 0, DEF);
        CardInstance wing = d.monster(BORA, 0), a = d.monster("Beaver Warrior", 1);       // 1200 - 300 < 1700 (Bora)
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(a.uid, wing.uid));
        assertEquals(1200, d.atk(a), "seulement pendant la Damage Step");
        run(d);
        assertEquals(8000 - (1700 - 900), d.lp(1));
    }

    @Test
    void gustDoesNotWeakenAttacksOnOtherMonsters() {
        RealDuel d = turn(2);
        d.monster("Blackwing - Gust the Backblast", 0, DEF);
        CardInstance other = d.monster("Dark Magician", 0), a = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(a.uid, other.uid));
        run(d);
        assertEquals(8000 - 1300, d.lp(1));
    }

    @Test
    void breezeIsSpecialSummonedWhenSearchedButNotOnANormalDraw() {
        RealDuel d = turn(3);
        CardInstance shura = d.monster("Blackwing - Shura the Blue Flame", 0), foe = d.monster(FILL, 1);
        CardInstance breeze = d.deck("Blackwing - Breeze the Zephyr", 0);
        CardInstance whirl = d.setCard("Black Whirlwind", 0);
        whirl.setFaceUp(true);
        CardInstance sirocco = d.hand("Blackwing - Sirocco the Dawn", 0);
        normal(d, 0, sirocco, shura);                                    // Black Whirlwind cherche ATK < 2000
        fire(d, whirl);
        d.passAll();
        pick(d, breeze);
        fire(d, breeze);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, breeze));
    }

    @Test
    void breezeCannotBeASynchroMaterialExceptForBlackwings() {
        RealDuel d = turn(3);
        CardInstance breeze = d.monster("Blackwing - Breeze the Zephyr", 0), five = d.monster("Summoned Skull", 0);
        CardInstance goyo = extra(d, "Goyo Guardian", 0);              // 3 + 6 = 9 : on essaie avec un Niveau 3 (3 + 3 = 6)
        CardInstance three = d.monster("Infernity Mirage", 0);
        assertFalse(d.submit(0, summon(goyo, breeze, five)).accepted());
        CardInstance bora = d.monster(BORA, 0), armor = extra(d, "Blackwing Armor Master", 0);
        SynchroTest.synchro(d, armor, breeze, bora);                     // 3 + 4 = 7
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, armor));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, three));
    }

    private static Action summon(CardInstance s, CardInstance... mats) { return SynchroTest.summonOf(s, mats); }

    @Test
    void breezeStaysInHandOnANormalDrawButNotOnAnEffectDraw() {
        RealDuel d = empty(3);
        CardInstance breeze = d.e.state().player(0).deck().getFirst();
        d.e.state().moveCard(breeze, ZoneType.DECK, 0, -1);
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1);
        CardInstance b = d.deck("Blackwing - Breeze the Zephyr", 0);
        d.advanceTo(5, Phase.MAIN1);                                      // pioche normale : rien ne se propose
        assertEquals(ZoneType.HAND, z(d, b));

        d = empty(3);
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1);
        b = d.deck("Blackwing - Breeze the Zephyr", 0);
        CardInstance pot = d.hand("Into the Void", 0);
        for (int i = 0; i < 3; i++) d.hand(FILL, 0);
        d.activate(0, pot);
        fire(d, b);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, b));
    }

    @Test
    void hunterNeedsTwoFaceUpMonstersOfOneTypeAndSendsACardToDestroy() {
        RealDuel d = turn(3);
        CardInstance hunter = d.monster("Hunter of Black Feathers", 0), a = d.monster(FILL, 1);
        assertFalse(d.canUse(0, hunter), "1 seul monstre");
        CardInstance b = d.monster("Dark Magician", 1);
        assertFalse(d.canUse(0, hunter), "Types différents");
        d.e.state().moveCard(b, ZoneType.DECK, 1, -1);
        CardInstance c = d.monster(FILL, 1);
        int hand = d.handSize(0);
        CardInstance fodder = d.hand("Dark Hole", 0);
        d.activate(0, hunter, a);
        pick(d, fodder);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, a));
        assertEquals(ZoneType.GRAVEYARD, z(d, fodder));
        assertEquals(hand, d.handSize(0));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, c));
    }

    @Test
    void blackWingedDragonTurnsEffectDamageIntoCounters() {
        RealDuel d = turn(3);
        CardInstance dragon = d.monster("Black-Winged Dragon", 0), foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance burn = d.hand("Ookazi", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, burn);
        run(d);
        assertEquals(8000, d.lp(0));
        assertEquals(2100, d.atk(dragon), "700 d'ATK en moins par Compteur");
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, dragon, foe);
        run(d);
        assertEquals(2800, d.atk(dragon), "Compteurs retirés");
        assertEquals(3000 - 700, d.atk(foe));
        assertEquals(8000 - 700, d.lp(1));
        assertFalse(d.canUse(0, dragon), "sans Compteur et une fois par tour");
    }

    @Test
    void blackWingedDragonDealsOnlyTheAtkActuallyLost() {
        RealDuel d = turn(3);
        CardInstance dragon = d.monster("Black-Winged Dragon", 0), foe = d.monster("Kuriboh", 1);    // 300
        d.e.state().card(dragon.uid);
        d.hand("Ookazi", 1);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, d.e.state().player(1).hand().stream().filter(c -> c.data.name().equals("Ookazi")).findFirst().orElseThrow());
        run(d);
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, dragon, foe);
        run(d);
        assertEquals(0, d.atk(foe));
        assertEquals(8000 - 300, d.lp(1));
    }

    @Test
    void strafeSendsADefenseMonsterEvenFaceDown() {
        RealDuel d = empty(3);
        CardInstance s = d.hand("Black-Winged Strafe", 0), foe = d.monster(FILL, 1, DOWN), atk = d.monster(FILL, 1);
        assertFalse(d.canUse(0, s), "aucune Aile Noire en main");
        CardInstance wing = d.hand(BORA, 0);
        assertFalse(d.offer(0, s).orElseThrow().targetCandidates().contains(atk.uid));
        d.activate(0, s, foe);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, wing));
        assertEquals(ZoneType.GRAVEYARD, z(d, foe));
    }

    @Test
    void cardsForBlackFeathersDrawsTwoAndForbidsSpecialSummons() {
        RealDuel d = empty(3);
        CardInstance s = d.hand("Cards for Black Feathers", 0), wing = d.hand(BORA, 0);
        d.activate(0, s);
        run(d);
        assertEquals(ZoneType.BANISHED, z(d, wing));
        assertEquals(2, d.handSize(0));
        CardInstance g = d.hand("Blackwing - Gust the Backblast", 0);
        assertFalse(tryProcedure(d, 0, g), "pas d'Invocation Spéciale ce tour");
        CardInstance s2 = d.hand("Cards for Black Feathers", 0);
        d.hand(BORA, 0);
        assertFalse(d.canUse(0, s2), "1 par tour");
    }

    @Test
    void cardsForBlackFeathersCannotBeActivatedAfterASpecialSummon() {
        RealDuel d = empty(3);
        CardInstance g = d.hand("Blackwing - Gust the Backblast", 0);
        procedure(d, 0, g);
        CardInstance s = d.hand("Cards for Black Feathers", 0);
        d.hand(BORA, 0);
        assertFalse(d.canUse(0, s));
    }

    @Test
    void backlashNeedsFiveBlackwingsAndADirectAttack() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Blackwing - Backlash", 0), a = d.monster(FILL, 1), b = d.monster(FILL, 1);
        for (int i = 0; i < 5; i++) d.grave(BORA, 0);
        d.toBattle(2);
        direct(d, a);
        offered(d, 0, trap);
        d.activate(0, trap);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, a));
        assertEquals(ZoneType.GRAVEYARD, z(d, b));

        d = turn(2);
        trap = d.setCard("Blackwing - Backlash", 0);
        a = d.monster(FILL, 1);
        for (int i = 0; i < 4; i++) d.grave(BORA, 0);
        d.toBattle(2);
        direct(d, a);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, trap), "4 Ailes Noires seulement");
            d.ok(w.player(), new Action.Pass());
        }
    }

    @Test
    void bombardmentGivesTheTributedAtkToASynchroUntilEndPhase() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Blackwing - Bombardment", 0), wing = d.monster(BORA, 0);
        assertFalse(d.canUse(0, trap), "aucun Synchro");
        CardInstance sync = d.monster("Black-Winged Dragon", 0);
        d.activate(0, trap);
        pick(d, wing);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, wing));
        assertEquals(2800 + 1700, d.atk(sync));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2800, d.atk(sync));
    }

    @Test
    void blackThunderBurnsWhenABlackwingDiesInBattle() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Black Thunder", 0), wing = d.monster(GALE, 0), a = d.monster("Dark Magician", 1);
        d.monster(FILL, 1, DEF);
        d.setCard("Dark Hole", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(a.uid, wing.uid));
        d.untilOffered(0, trap);
        int before = d.lp(1);
        d.activate(0, trap);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, wing));
        assertEquals(before - 400 * 3, d.lp(1), "2 monstres + 1 Magie Posée");
    }

    // ------------------------------------------------------------------ Infernity

    @Test
    void mirageTributesItselfForTwoInfernitiesAndCannotBeRevived() {
        RealDuel d = empty(3);
        CardInstance m = d.monster("Infernity Mirage", 0), a = d.grave(DWARF, 0), b = d.grave(GUARD, 0);
        CardInstance card = d.hand(FILL, 0);
        assertFalse(d.canUse(0, m), "main non vide");
        d.e.state().moveCard(card, ZoneType.DECK, 0, -1);
        d.activate(0, m, a, b);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, m));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, b));

        assertFalse(d.canUse(0, d.hand("Monster Reborn", 0)), "seul Mirage est au Cimetière : pas de cible");
    }

    @Test
    void randomizerBurnsByLevelOrHurtsItsOwner() {
        RealDuel d = empty(3);
        CardInstance r = d.monster("Infernity Randomizer", 0);
        d.e.state().player(0).hand();
        CardInstance top = d.e.state().player(0).deck().getFirst();      // Beaver Warrior : Niveau 4
        d.activate(0, r);
        run(d);
        assertEquals(8000 - 800, d.lp(1));
        assertEquals(1, d.handSize(0));
        assertNotNull(top);
        d.advanceTo(5, Phase.MAIN1);
        emptyHand(d, 0);
        for (CardInstance c : List.copyOf(d.e.state().player(0).deck())) d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1);
        d.deck("Dark Hole", 0);
        d.activate(0, r);
        run(d);
        assertEquals(8000 - 500, d.lp(0));
    }

    @Test
    void beetleSpecialSummonsUpToTwoBeetlesFromTheDeck() {
        RealDuel d = empty(3);
        CardInstance b = d.monster("Infernity Beetle", 0), x = d.deck("Infernity Beetle", 0), y = d.deck("Infernity Beetle", 0);
        d.activate(0, b);
        d.passAll();
        pick(d, x, y);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, b));
        assertEquals(2, d.e.state().player(0).monsters().size());
    }

    @Test
    void avengerReturnsWithTheLevelOfTheDestroyedMonster() {
        RealDuel d = empty(2);
        CardInstance av = d.grave("Infernity Avenger", 0), mine = d.monster(DWARF, 0), a = d.monster("Dark Magician", 1);
        int level = mine.data.monster().level();
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(a.uid, mine.uid));
        fire(d, av);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, av));
        assertEquals(level, d.e.effectiveLevel(now(d, av)));
    }

    @Test
    void avengerStaysWithCardsInHand() {
        RealDuel d = turn(2);
        CardInstance av = d.grave("Infernity Avenger", 0), mine = d.monster(DWARF, 0), a = d.monster("Dark Magician", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(a.uid, mine.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, av));
    }

    @Test
    void doomDragonDestroysDealsHalfAtkAndCannotAttack() {
        RealDuel d = empty(3);
        CardInstance dr = d.monster("Infernity Doom Dragon", 0), t = d.monster("Dark Magician", 1);
        d.activate(0, dr, t);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, t));
        assertEquals(8000 - 1250, d.lp(1));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(dr.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.advanceTo(5, Phase.MAIN1);
        emptyHand(d, 0);
        d.toBattle(5);
        assertTrue(d.submit(0, new Action.DeclareAttack(dr.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void doomDragonNeedsADarkTuner() {
        RealDuel d = turn(3);
        CardInstance dark = d.monster("Infernity Beetle", 0), six = d.monster("Summoned Skull", 0);
        CardInstance dr = extra(d, "Infernity Doom Dragon", 0);
        SynchroTest.synchro(d, dr, dark, six);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dr));
    }

    @Test
    void zeroMaxRevivesAndDestroysWeakerMonstersWithoutBattlePhase() {
        RealDuel d = empty(3);
        CardInstance s = d.hand("ZERO-MAX", 0), target = d.grave(BEAST, 0);
        CardInstance weak = d.monster("Kuriboh", 1), strong = d.monster("Blue-Eyes White Dragon", 1), hidden = d.monster("Kuriboh", 1, DOWN);
        d.activate(0, s, target);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, target));
        assertEquals(ZoneType.GRAVEYARD, z(d, weak));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, strong));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, hidden), "face verso : pas touché");
        d.ok(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void launcherSendsOrFiresWithAnEmptyHand() {
        RealDuel d = empty(3);
        CardInstance l = d.hand("Infernity Launcher", 0);
        d.activate(0, l);
        run(d);
        CardInstance a = d.hand(DWARF, 0), b = d.grave(GUARD, 0);
        d.activate(0, l, "load");
        run(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, a));
        assertFalse(d.offer(0, l, "load").isPresent(), "une fois par tour");
        d.activate(0, l, "fire", a, b);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, l));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, b));
    }

    @Test
    void reflectorDiscardsTheHandRevivesAndBurns() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Infernity Reflector", 0), mine = d.monster(DWARF, 0), a = d.monster("Dark Magician", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(a.uid, mine.uid));
        d.untilOffered(0, trap);
        int before = d.lp(1);
        d.activate(0, trap, mine);
        run(d);
        assertEquals(0, d.handSize(0));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, mine));
        assertEquals(before - 1000, d.lp(1));
    }

    @Test
    void breakBanishesFromGraveThenDestroys() {
        RealDuel d = empty(3);
        CardInstance trap = d.setCard("Infernity Break", 0), g = d.grave("Infernity Launcher", 0), t = d.monster(FILL, 1);
        d.activate(0, trap, g, t);
        run(d);
        assertEquals(ZoneType.BANISHED, z(d, g));
        assertEquals(ZoneType.GRAVEYARD, z(d, t));
        d = turn(3);
        trap = d.setCard("Infernity Break", 0);
        d.grave(DWARF, 0);
        d.monster(FILL, 1);
        assertFalse(d.canUse(0, trap), "main non vide");
    }

    @Test
    void infernoDiscardsUpToTwoAndSendsAsManyFromDeck() {
        RealDuel d = empty(3);
        CardInstance trap = d.setCard("Infernity Inferno", 0), h1 = d.hand(FILL, 0), h2 = d.hand(FILL, 0);
        CardInstance a = d.deck(DWARF, 0), b = d.deck(GUARD, 0);
        d.activate(0, trap);
        d.passAll();
        pick(d, h1, h2);
        pick(d, a, b);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, h1));
        assertEquals(ZoneType.GRAVEYARD, z(d, a));
        assertEquals(ZoneType.GRAVEYARD, z(d, b));
    }

    @Test
    void phantomHandBanishesFaceDownUntilMyNextStandby() {
        RealDuel d = empty(3);
        CardInstance ph = d.setCard("Phantom Hand", 0), card = d.hand(FILL, 0);
        d.activate(0, ph);
        run(d);
        assertFalse(d.canUse(0, ph), "pas d'Infernity");
        d.monster(DWARF, 0);
        d.activate(0, ph);
        run(d);
        assertEquals(ZoneType.BANISHED, z(d, card));
        assertFalse(now(d, card).isFaceUp());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, z(d, card), "pas à la Standby adverse");
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.HAND, z(d, card));
    }

    @Test
    void waveMotionBoostsWithEmptyHandAndCanEmptyIt() {
        RealDuel d = turn(3);
        CardInstance w = d.hand("Wave-Motion Inferno", 0), m = d.monster(DWARF, 0), other = d.monster(FILL, 0);
        d.activate(0, w);
        run(d);
        int base = m.data.monster().atk();
        assertEquals(base, d.atk(m), "main non vide");
        d.activate(0, w, "vent");
        run(d);
        assertEquals(0, d.handSize(0));
        assertEquals(ZoneType.GRAVEYARD, z(d, w));
        d = empty(3);
        w = d.hand("Wave-Motion Inferno", 0);
        m = d.monster(DWARF, 0);
        other = d.monster(FILL, 0);
        d.activate(0, w);
        run(d);
        assertEquals(base + 400, d.atk(m));
        assertEquals(m.data.monster().def() + 400, d.e.effectiveDef(now(d, m)));
        assertEquals(1200, d.atk(other), "seulement les Infernity");
    }

    @Test
    void barrierNegatesOpponentSpellWithAttackPositionInfernity() {
        RealDuel d = empty(2);
        CardInstance trap = d.setCard("Infernity Barrier", 0), m = d.monster(DWARF, 0), hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        offered(d, 0, trap);
        d.activate(0, trap);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, m));
        assertEquals(ZoneType.GRAVEYARD, z(d, hole));

        d = empty(2);
        trap = d.setCard("Infernity Barrier", 0);
        d.monster(DWARF, 0, DEF);
        hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, trap), "en Défense");
            d.ok(w.player(), new Action.Pass());
        }
    }

    @Test
    void destroyerBurnsOnlyWithAnEmptyHand() {
        RealDuel d = empty(3);
        CardInstance m = d.monster("Infernity Destroyer", 0), t = d.monster(FILL, 1);
        attack(d, m, t);
        run(d);
        assertEquals(8000 - (2300 - 1200) - 1600, d.lp(1));
        d = turn(3);
        m = d.monster("Infernity Destroyer", 0);
        t = d.monster(FILL, 1);
        attack(d, m, t);
        run(d);
        assertEquals(8000 - 1100, d.lp(1));
    }

    // ------------------------------------------------------------------ Magies et Pièges divers

    @Test
    void intoTheVoidDrawsAndDiscardsTheHandAtEndPhase() {
        RealDuel d = empty(3);
        CardInstance s = d.hand("Into the Void", 0);
        d.hand(FILL, 0);
        d.hand(FILL, 0);
        assertFalse(d.canUse(0, s), "2 autres cartes seulement");
        d.hand(FILL, 0);
        d.activate(0, s);
        run(d);
        assertEquals(4, d.handSize(0));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(0, d.handSize(0));
    }

    @Test
    void silentGraveyardNegatesEffectsActivatedInTheGraveyard() {
        RealDuel d = turn(3);
        CardInstance s = d.setCard("Silent Graveyard", 1), mez = d.grave("Mezuki", 0), z = d.grave("Vampire Lord", 0);
        d.hand(FILL, 1);
        d.activate(0, mez, z);
        offered(d, 1, s);
        d.activate(1, s);
        run(d);
        assertEquals(ZoneType.GRAVEYARD, z(d, z), "effet annulé");
    }

    @Test
    void guardMinesNegatesATargetedDestructionAndBurns() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Guard Mines", 0), m = d.monster(FILL, 0), bird = d.hand("Smashing Ground", 1);
        d.activate(1, bird);
        for (int i = 0; i < 3 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, trap), "ne cible pas");
            d.ok(w.player(), new Action.Pass());
        }
        d = turn(2);
        trap = d.setCard("Guard Mines", 0);
        m = d.monster(FILL, 0);
        CardInstance fissure = d.hand("Tribute to the Doomed", 1);
        d.activate(1, fissure, m);
        offered(d, 0, trap);
        d.activate(0, trap);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, m));
        assertEquals(ZoneType.GRAVEYARD, z(d, fissure));
        assertEquals(8000 - 500, d.lp(1));
    }

    @Test
    void damageGateRevivesAMonsterWithAtkUpToTheDamage() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Damage Gate", 0), small = d.grave("Kuriboh", 0), big = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance a = d.monster(FILL, 1);
        d.toBattle(2);
        direct(d, a);
        d.untilOffered(0, trap);
        while (d.lp(0) == 8000) { d.ok(((PendingDecision.RespondWindow) d.decision()).player(), new Action.Pass()); d.untilOffered(0, trap); }
        var offer = d.offer(0, trap).orElseThrow();
        assertTrue(offer.targetCandidates().contains(small.uid));
        assertFalse(offer.targetCandidates().contains(big.uid), "ATK > dommages");
        d.activate(0, trap, small);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, small));
    }

    @Test
    void creviceBanishesTwoMonstersOfOneAttribute() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Crevice Into the Different Dimension", 0);
        CardInstance a = d.grave(FILL, 0), b = d.grave(FILL, 1), c = d.grave("Kuriboh", 0);
        d.e.state().card(c.uid);
        assertFalse(d.submit(0, new Action.Activate(trap.uid, "activate", List.of(a.uid, c.uid))).accepted(), "Attributs différents");
        d.activate(0, trap, a, b);
        run(d);
        assertEquals(ZoneType.BANISHED, z(d, a));
        assertEquals(ZoneType.BANISHED, z(d, b));
    }

    @Test
    void synchroEjectionBanishesAndLetsTheOpponentDraw() {
        RealDuel d = empty(3);
        CardInstance trap = d.setCard("Synchro Ejection", 0), s = d.monster("Goyo Guardian", 1);
        d.activate(0, trap, s);
        run(d);
        assertEquals(ZoneType.BANISHED, z(d, s));
        assertEquals(1, d.handSize(1));
    }

    @Test
    void chaosTrapHoleNegatesDarkSummonAndBanishes() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Chaos Trap Hole", 0), dark = d.hand("Kuriboh", 1);
        normal(d, 1, dark);
        offered(d, 0, trap);
        d.activate(0, trap);
        run(d);
        assertEquals(ZoneType.BANISHED, z(d, dark));
        assertEquals(6000, d.lp(0));

        d = turn(2);
        trap = d.setCard("Chaos Trap Hole", 0);
        CardInstance earth = d.hand(FILL, 1);
        normal(d, 1, earth);
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, trap), "ni LUMIÈRE ni TÉNÈBRES");
            d.ok(w.player(), new Action.Pass());
        }
    }

    // ------------------------------------------------------------------ Starlight Road

    @Test
    void starlightRoadStopsAMassDestructionAndSummonsStardust() {
        RealDuel d = turn(2);
        CardInstance road = d.setCard("Starlight Road", 0), a = d.monster(FILL, 0), b = d.monster(FILL, 0);
        CardInstance dust = extra(d, "Stardust Dragon", 0), hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        offered(d, 0, road);
        d.activate(0, road);
        d.passAll();
        pick(d, dust);
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, z(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, z(d, dust));
        assertEquals(ZoneType.GRAVEYARD, z(d, hole));
    }

    @Test
    void starlightRoadNeedsTwoOfMyCards() {
        RealDuel d = turn(2);
        CardInstance road = d.setCard("Starlight Road", 0);
        d.monster(FILL, 0);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, road), "1 seul monstre");
            d.ok(w.player(), new Action.Pass());
        }
        d = turn(2);
        road = d.setCard("Starlight Road", 0);
        d.setCard("Dark Hole", 0);
        CardInstance duster = d.hand("Heavy Storm", 1);
        d.activate(1, duster);
        offered(d, 0, road);
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void avengerIgnoresAnotherAvengerAndRandomizerIsOncePerTurn() {
        RealDuel d = empty(2);
        CardInstance av = d.grave("Infernity Avenger", 0), mine = d.monster("Infernity Avenger", 0), a = d.monster("Dark Magician", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(a.uid, mine.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, av));

        d = empty(2);                                                   // un Xyz n'a pas de Niveau à reprendre
        av = d.grave("Infernity Avenger", 0);
        mine = d.monster("Gem-Knight Pearl", 0);
        a = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(a.uid, mine.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, z(d, av));

        d = empty(3);
        CardInstance r = d.monster("Infernity Randomizer", 0);
        d.activate(0, r);
        run(d);
        emptyHand(d, 0);
        assertFalse(d.canUse(0, r), "une fois par tour");
    }

    @Test
    void launcherAndBeetleNeedAnEmptyHand() {
        RealDuel d = turn(3);
        CardInstance l = d.monster("Infernity Beetle", 0);
        d.deck("Infernity Beetle", 0);
        d.grave(DWARF, 0);
        CardInstance launcher = d.setCard("Infernity Launcher", 0);
        d.activate(0, launcher);
        run(d);
        assertFalse(d.canUse(0, l), "Scarabée : main non vide");
        assertFalse(d.offer(0, launcher, "fire").isPresent(), "Canon : main non vide");
    }

    @Test
    void blackThunderAndReflectorIgnoreOtherMonsters() {
        RealDuel d = turn(2);
        CardInstance thunder = d.setCard("Black Thunder", 0), mirror = d.setCard("Infernity Reflector", 0);
        CardInstance mine = d.monster(FILL, 0), a = d.monster("Dark Magician", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(a.uid, mine.uid));
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, thunder));
            assertFalse(d.canUse(0, mirror));
            d.ok(w.player(), new Action.Pass());
        }
        assertEquals(ZoneType.GRAVEYARD, z(d, mine));
    }

    @Test
    void chaosTrapHoleStopsALightSynchroSummon() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Chaos Trap Hole", 1);
        CardInstance tuner = d.monster("Infernity Beetle", 0), six = d.monster("Summoned Skull", 0);
        CardInstance dr = extra(d, "Infernity Doom Dragon", 0);        // TÉNÈBRES
        SynchroTest.synchro(d, dr, tuner, six);
        d.untilOffered(1, trap);
        d.activate(1, trap);
        run(d);
        assertEquals(ZoneType.BANISHED, z(d, dr));
    }

    @Test
    void starlightRoadCountsItselfAndWorksWithoutStardust() {
        RealDuel d = turn(2);
        CardInstance road = d.setCard("Starlight Road", 0), other = d.setCard("Dark Hole", 0), storm = d.hand("Heavy Storm", 1);
        d.activate(1, storm);
        offered(d, 0, road);
        d.activate(0, road);
        run(d);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, z(d, other));
        assertEquals(ZoneType.GRAVEYARD, z(d, storm));
    }

    @Test
    void mirrorForceThreatensOnlyMyAttackMonstersForStarlightRoad() {
        RealDuel d = turn(3);
        CardInstance road = d.setCard("Starlight Road", 0), a = d.monster(FILL, 0), b = d.monster(FILL, 0, DEF);
        CardInstance force = d.setCard("Mirror Force", 1);
        attack(d, a, null);
        d.untilOffered(1, force);
        d.activate(1, force);
        for (int i = 0; i < 5 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(0, road), "1 seul monstre en Attaque (et la Route)");
            d.ok(w.player(), new Action.Pass());
        }
        assertNotNull(b);
    }

    // ------------------------------------------------------------------ robustesse

    @Test
    void botsPlayTheLotDCardsWithoutErrors() {
        String[] cards = {"Starlight Road", "Blackwing - Ghibli the Searing Wind", "Blackwing - Gust the Backblast",
                "Blackwing - Breeze the Zephyr", "Infernity Mirage", "Infernity Randomizer", "Infernity Beetle", "Infernity Avenger",
                "Hunter of Black Feathers", "Black-Winged Strafe", "Cards for Black Feathers", "ZERO-MAX", "Infernity Launcher",
                "Into the Void", "Silent Graveyard", "Blackwing - Backlash", "Blackwing - Bombardment", "Black Thunder", "Guard Mines",
                "Infernity Reflector", "Infernity Break", "Damage Gate", "Infernity Inferno", "Phantom Hand",
                "Crevice Into the Different Dimension", "Synchro Ejection", "Chaos Trap Hole", "Wave-Motion Inferno", "Infernity Barrier",
                "Infernity Destroyer", BORA, GALE, DWARF, GUARD, "Dark Hole", "Heavy Storm", "Ookazi", "Infernity Necromancer"};
        List<Long> extra = List.of(RealDuel.card("Black-Winged Dragon").id(), RealDuel.card("Infernity Doom Dragon").id(),
                RealDuel.card("Stardust Dragon").id());
        java.util.function.Function<java.util.SplittableRandom, com.ygocraft.engine.DuelDeck> decks = rng -> {
            List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, extra);
        };
        FocusFuzzTest.run(130, 101_004, decks);
        FocusFuzzTest.run(30, 909_404, decks, true);                    // Duel en Équipe
    }
}
