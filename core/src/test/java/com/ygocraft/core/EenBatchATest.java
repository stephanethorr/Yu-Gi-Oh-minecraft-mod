package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.PgdBatchDTest.neverOffered;
import static org.junit.jupiter.api.Assertions.*;

/** EEN, lot A : cartes couvertes par les primitives existantes. */
class EenBatchATest {

    static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }
    static ZoneType zone(RealDuel d, CardInstance c) { return now(d, c).zone(); }

    static void attack(RealDuel d, int p, CardInstance a, CardInstance t) {
        d.ok(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    /** Attaque complète, tout le reste réglé automatiquement. */
    static void battle(RealDuel d, int p, CardInstance a, CardInstance t) {
        attack(d, p, a, t);
        d.settle();
    }

    static RealDuel main1() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        return d;
    }

    static void emptyHand(RealDuel d, int p) {
        for (CardInstance c : List.copyOf(d.e.state().player(p).hand())) d.e.state().moveCard(c, ZoneType.GRAVEYARD, p, -1);
    }

    static int fieldCount(RealDuel d, int p, String name) {
        return d.where(p, ZoneType.MONSTER_ZONE, c -> c.data.name().equals(name)).size();
    }

    static int handCount(RealDuel d, int p, String name) {
        return d.where(p, ZoneType.HAND, c -> c.data.name().equals(name)).size();
    }

    @Test
    void kingsKnightCallsJackOnlyWithTheQueen() {
        RealDuel d = main1();
        d.deck("Jack's Knight", 0);
        CardInstance king = d.hand("King's Knight", 0);
        d.monster("Queen's Knight", 0);
        d.ok(0, new Action.NormalSummon(king.uid, List.of()));
        fire(d, king, "knights");
        d.settle();
        assertNotNull(d.onField(0, "Jack's Knight"));

        RealDuel alone = main1();
        alone.deck("Jack's Knight", 0);
        CardInstance k2 = alone.hand("King's Knight", 0);
        alone.ok(0, new Action.NormalSummon(k2.uid, List.of()));
        neverOffered(alone, k2, "knights");
    }

    @Test
    void bladedgePierces() {
        RealDuel d = new RealDuel();
        CardInstance blade = d.monster("Elemental HERO Bladedge", 0);     // 2600
        CardInstance wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);   // 1500
        d.toBattle(3);
        battle(d, 0, blade, wall);
        assertEquals(8000 - 1100, d.lp(1));
    }

    @Test
    void rebornZombieHoldsOnlyWithAnEmptyHand() {
        for (boolean empty : new boolean[]{true, false}) {
            RealDuel d = new RealDuel();
            CardInstance zombie = d.monster("Reborn Zombie", 0);
            CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
            d.toBattle(2);
            if (empty) emptyHand(d, 0);
            battle(d, 1, gaia, zombie);
            assertEquals(empty ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, zombie));
            assertTrue(d.lp(0) < 8000, "les dommages passent");
        }
    }

    @Test
    void wWingEquipsVTigerJet() {
        RealDuel d = main1();
        CardInstance tiger = d.monster("V-Tiger Jet", 0);
        CardInstance wing = d.monster("W-Wing Catapult", 0);
        int base = d.atk(tiger);
        d.activate(0, wing, tiger);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, wing));
        assertEquals(base + 400, d.atk(tiger));
    }

    @Test
    void hydrogeddonMultipliesAfterAKill() {
        RealDuel d = new RealDuel();
        d.deck("Hydrogeddon", 0);
        CardInstance hydro = d.monster("Hydrogeddon", 0);                 // 1600
        CardInstance prey = d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        attack(d, 0, hydro, prey);
        fire(d, hydro, "hydro");
        d.settle();
        assertEquals(2, fieldCount(d, 0, "Hydrogeddon"));
    }

    @Test
    void oxygeddonBurnsBothOnlyAgainstPyro() {
        RealDuel d = new RealDuel();
        CardInstance oxy = d.monster("Oxygeddon", 0);                     // 1800/800, Dinosaure
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        battle(d, 1, gaia, oxy);
        assertEquals(8000, d.lp(1), "Gaia n'est pas Pyro");

        RealDuel f = new RealDuel();
        CardInstance oxy2 = f.monster("Oxygeddon", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance pyro = f.monster("Darkfire Soldier #1", 1);          // Pyro, 1700
        f.toBattle(2);
        battle(f, 1, pyro, oxy2);
        assertEquals(7200, f.lp(0));
        assertEquals(7200, f.lp(1));
    }

    @Test
    void etoileCyberHitsHarderDirectly() {
        RealDuel d = new RealDuel();
        CardInstance etoile = d.monster("Etoile Cyber", 0);               // 1200
        d.toBattle(3);
        battle(d, 0, etoile, null);
        assertEquals(8000 - 1700, d.lp(1));
        assertEquals(1200, d.atk(etoile), "seulement pendant le Damage Step");
    }

    @Test
    void tetranSpendsACounterToDestroyASpellOrTrap() {
        RealDuel d = main1();
        CardInstance tetran = d.hand("B.E.S. Tetran", 0);
        CardInstance t1 = d.monster("Beaver Warrior", 0);
        d.ok(0, new Action.NormalSummon(tetran.uid, List.of(t1.uid)));
        d.settle();
        CardInstance trap = d.setCard("Dimension Wall", 1);
        d.activate(0, tetran, "tetran_fire", trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(2, d.e.viewFor(1).markersOf(tetran.uid).stream().filter(m -> m.key().equals("shown_counter")).mapToInt(m -> m.value()).sum());
        d.setCard("Dimension Wall", 1);
        assertFalse(d.canUse(0, tetran), "une fois par tour");
    }

    @Test
    void nanobreakerDestroysWeakFaceUpMonstersWithoutDamage() {
        RealDuel d = new RealDuel();
        CardInstance nano = d.monster("Nanobreaker", 0);                  // 1600
        CardInstance weak = d.monster("Kuriboh", 1);                      // Niveau 1
        CardInstance strong = d.monster("Beaver Warrior", 1);             // Niveau 4, 1200
        d.toBattle(3);
        battle(d, 0, nano, weak);
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak));
        assertEquals(8000, d.lp(1), "pas de calcul des dommages");
        d.toBattle(5);
        battle(d, 0, nano, strong);
        assertEquals(8000 - 400, d.lp(1));
    }

    @Test
    void scarrFetchesADarkWorldMonster() {
        RealDuel d = new RealDuel();
        d.deck("Broww, Huntsman of Dark World", 0);
        CardInstance scarr = d.monster("Scarr, Scout of Dark World", 0);
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        battle(d, 1, gaia, scarr);
        assertEquals(1, handCount(d, 0, "Broww, Huntsman of Dark World"));
    }

    @Test
    void chthonianAllianceCountsNamesakesOnBothSides() {
        RealDuel d = main1();
        CardInstance a = d.monster("Beaver Warrior", 0);
        d.monster("Beaver Warrior", 1);
        d.monster("Beaver Warrior", 0);
        CardInstance eq = d.hand("Chthonian Alliance", 0);
        d.activate(0, eq, a);
        d.settle();
        assertEquals(1200 + 1600, d.atk(a));
    }

    @Test
    void potOfAvariceRecyclesFiveAndDrawsTwo() {
        RealDuel d = main1();
        CardInstance[] five = new CardInstance[5];
        for (int i = 0; i < 4; i++) five[i] = d.grave("Kuriboh", 0);
        CardInstance pot = d.hand("Pot of Avarice", 0);
        assertFalse(d.canUse(0, pot), "4 monstres : pas assez");
        five[4] = d.grave("Kuriboh", 0);
        int hand = d.handSize(0), deck = d.e.state().player(0).deck().size();
        d.activate(0, pot, five);
        d.settle();
        assertEquals(hand - 1 + 2, d.handSize(0));
        assertEquals(deck + 5 - 2, d.e.state().player(0).deck().size());
    }

    @Test
    void darkWorldLightningDestroysThenDiscards() {
        RealDuel d = main1();
        CardInstance trap = d.setCard("Dimension Wall", 1);
        CardInstance bolt = d.hand("Dark World Lightning", 0);
        int hand = d.handSize(0);
        d.activate(0, bolt, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(hand - 2, d.handSize(0), "la Magie et la défausse");
    }

    @Test
    void ojamagicFetchesTheTrioWhenDiscardedOrPlayed() {
        RealDuel d = main1();
        for (String n : List.of("Ojama Green", "Ojama Yellow", "Ojama Black")) d.deck(n, 0);
        CardInstance magic = d.hand("Ojamagic", 0);
        d.activate(0, magic);
        d.settle();
        for (String n : List.of("Ojama Green", "Ojama Yellow", "Ojama Black")) assertEquals(1, handCount(d, 0, n));

        RealDuel two = main1();
        two.deck("Ojama Green", 0);
        two.deck("Ojama Yellow", 0);
        two.activate(0, two.hand("Ojamagic", 0));
        two.settle();
        assertEquals(0, handCount(two, 0, "Ojama Green"), "il faut les trois");
    }

    @Test
    void ojamuscleFeedsTheKing() {
        RealDuel d = main1();
        CardInstance king = d.monster("Ojama King", 0);
        CardInstance spell = d.hand("Ojamuscle", 0);
        assertFalse(d.canUse(0, spell), "aucun autre Ojama");
        d.monster("Ojama Green", 0);
        d.monster("Ojama Black", 1);
        d.monster("Beaver Warrior", 1);
        d.activate(0, spell, king);
        d.settle();
        assertEquals(2000, d.atk(king));                                  // 0 de base
        assertNull(d.onField(0, "Ojama Green"));
        assertNull(d.onField(1, "Ojama Black"));
        assertNotNull(d.onField(1, "Beaver Warrior"));
    }

    @Test
    void levelLimitAreaAForcesWeakMonstersToAttackPosition() {
        RealDuel d = main1();
        CardInstance weak = d.monster("Kuriboh", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance strong = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        d.activate(0, d.setCard("Level Limit - Area A", 0));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, weak).position());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, strong).position());
    }

    @Test
    void featherWindNegatesASpellOnlyWithAvian() {
        RealDuel d = main1();
        CardInstance wind = d.setCard("Feather Wind", 1);
        CardInstance pot = d.hand("Pot of Greed", 0);
        CardInstance pot2 = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        assertFalse(d.canUse(1, wind), "sans Avian");
        d.settle();
        d.monster("Elemental HERO Avian", 1);
        int hand = d.handSize(0);
        d.activate(0, pot2);
        d.untilOffered(1, wind);
        d.activate(1, wind);
        d.settle();
        assertEquals(hand - 1, d.handSize(0), "pioche annulée");
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot2));
    }

    @Test
    void forcesOfDarknessReturnsTwoDarkWorldMonsters() {
        RealDuel d = main1();
        CardInstance a = d.grave("Scarr, Scout of Dark World", 0), b = d.grave("Zure, Knight of Dark World", 0);
        d.activate(0, d.setCard("The Forces of Darkness", 0), a, b);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
    }

    @Test
    void simultaneousLossMillsBoth() {
        RealDuel d = main1();
        int g0 = d.graveSize(0), g1 = d.graveSize(1);
        d.activate(0, d.setCard("Simultaneous Loss", 0));
        d.settle();
        assertEquals(g0 + 2, d.graveSize(0), "la carte du Deck et le Piège");
        assertEquals(g1 + 1, d.graveSize(1));
    }

    @Test
    void weedOutDestroysOnlyLevelThreeAttackers() {
        RealDuel d = main1();
        CardInstance three = d.monster("Robotic Knight", 1);              // Niveau 4 : témoin
        CardInstance weed = d.setCard("Weed Out", 0);
        assertFalse(d.canUse(0, weed));
        CardInstance target = d.monster("Celtic Guardian", 1);
        String level3 = RealDuel.catalog().all().stream().filter(c -> c.isNormalMonster() && c.monster().level() == 3).findFirst().orElseThrow().name();
        CardInstance l3 = d.monster(level3, 1), l3def = d.monster(level3, 1, BattlePosition.FACE_UP_DEFENSE);
        d.activate(0, weed);
        d.settle();
        assertEquals(7500, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, l3));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, l3def));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, three));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, target));
    }

    @Test
    void leagueOfUniformNomenclatureSummonsEveryNamesake() {
        RealDuel d = main1();
        CardInstance green = d.monster("Ojama Green", 0);
        d.deck("Ojama Green", 0);
        d.deck("Ojama Green", 0);
        d.activate(0, d.setCard("The League of Uniform Nomenclature", 0), green);
        d.settle();
        assertEquals(3, fieldCount(d, 0, "Ojama Green"));
        assertFalse(d.decision() instanceof PendingDecision.SelectCards);
    }
}
