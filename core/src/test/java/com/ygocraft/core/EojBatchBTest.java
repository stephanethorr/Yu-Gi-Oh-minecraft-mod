package com.ygocraft.core;

import com.ygocraft.engine.SubmitResult;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.core.EojBatchATest.settleChoosing;
import static com.ygocraft.core.SoiBatchATest.attack;
import static com.ygocraft.core.SoiBatchATest.extra;
import static com.ygocraft.core.SoiBatchATest.zone;
import static org.junit.jupiter.api.Assertions.*;

/** EOJ, lot B : monstres et Fusions. */
class EojBatchBTest {

    static SubmitResult summon(RealDuel d, int p, CardInstance c, CardInstance... tributes) {
        return d.submit(p, new Action.NormalSummon(c.uid, Arrays.stream(tributes).map(m -> m.uid).toList()));
    }

    static void grave(RealDuel d, CardInstance... cards) {
        for (CardInstance c : cards) assertEquals(ZoneType.GRAVEYARD, zone(d, c), c.data.name());
    }

    /** Invoque la Fusion avec Polymerization depuis la main du joueur 0 (tour 1). */
    static CardInstance fuse(RealDuel d, String name, String... materials) {
        extra(d, name, 0);
        CardInstance[] m = Arrays.stream(materials).map(x -> d.hand(x, 0)).toArray(CardInstance[]::new);
        CardInstance poly = d.hand("Polymerization", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, poly);
        d.settle();
        assertNotNull(d.onField(0, name));
        for (CardInstance c : m) assertEquals(ZoneType.GRAVEYARD, zone(d, c));
        return d.onField(0, name);
    }

    /** Le joueur 1 attaque ce monstre face verso du joueur 0 au tour 2, puis revient en Main Phase 2. */
    private static void flippedByAttack(RealDuel d, String name) {
        CardInstance flip = d.monster(name, 0, BattlePosition.FACE_DOWN_DEFENSE), beaver = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        attack(d, 1, beaver, flip);
        d.settle();
        d.advanceTo(2, Phase.MAIN2);
    }

    @Test
    void searchlightmanForbidsSetting() {
        RealDuel d = new RealDuel();
        CardInstance hole = d.hand("Dark Hole", 1), m = d.hand("Feral Imp", 1), later = d.hand("Dark Hole", 0);
        flippedByAttack(d, "Searchlightman");
        assertFalse(d.submit(1, new Action.SetSpellTrap(hole.uid, Action.ANY_ZONE)).accepted());
        assertFalse(d.submit(1, new Action.SetMonster(m.uid, List.of(), Action.ANY_ZONE)).accepted());
        assertTrue(summon(d, 1, m).accepted());
        d.advanceTo(3, Phase.MAIN1);
        assertTrue(d.submit(0, new Action.SetSpellTrap(later.uid, Action.ANY_ZONE)).accepted());
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.submit(1, new Action.SetSpellTrap(hole.uid, Action.ANY_ZONE)).accepted());
    }

    @Test
    void guardDogForbidsSpecialSummons() {
        RealDuel d = new RealDuel();
        CardInstance reborn = d.hand("Monster Reborn", 1);
        d.grave("Feral Imp", 1);
        flippedByAttack(d, "Guard Dog");
        assertFalse(d.canUse(1, reborn));
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.canUse(1, reborn));
    }

    @Test
    void whirlwindWeaselForbidsSpellsAndTraps() {
        RealDuel d = new RealDuel();
        CardInstance hole = d.hand("Dark Hole", 1);
        flippedByAttack(d, "Whirlwind Weasel");
        assertFalse(d.canUse(1, hole));
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.canUse(1, hole));
    }

    @Test
    void phoenixEnforcersSurviveBattlesAndOnlyComeFromAFusion() {
        RealDuel d = new RealDuel();
        CardInstance p = fuse(d, "Elemental HERO Phoenix Enforcer", "Elemental HERO Avian", "Elemental HERO Burstinatrix");
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        attack(d, 1, gaia, p);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, p));
        assertEquals(8000 - 200, d.lp(0));

        RealDuel d2 = new RealDuel();
        CardInstance s = d2.monster("Elemental HERO Shining Phoenix Enforcer", 0);
        d2.grave("Elemental HERO Avian", 0);
        d2.grave("R - Righteous Justice", 0);
        d2.grave("Beaver Warrior", 0);
        assertEquals(2800, d2.atk(s));
        CardInstance reborn = d2.hand("Monster Reborn", 0), dead = d2.grave("Elemental HERO Phoenix Enforcer", 0);
        assertEquals(3100, d2.atk(s));
        d2.advanceTo(1, Phase.MAIN1);
        assertFalse(d2.offer(0, reborn).orElseThrow().targetCandidates().contains(dead.uid));
    }

    /** Les identifiants de matériels des données sont ceux des cartes du mod (l'import peut donner l'autre illustration). */
    @Test
    void theOtherFusionsCanBeFusionSummoned() {
        fuse(new RealDuel(), "Elemental HERO Shining Phoenix Enforcer", "Elemental HERO Phoenix Enforcer", "Elemental HERO Sparkman");
        fuse(new RealDuel(), "Elemental HERO Mariner", "Elemental HERO Bubbleman", "Elemental HERO Avian");
        fuse(new RealDuel(), "Elemental HERO Wild Wingman", "Elemental HERO Wildheart", "Elemental HERO Avian");
    }

    @Test
    void marinerAttacksDirectlyWithASetCard() {
        for (boolean set : new boolean[]{true, false}) {
            RealDuel d = new RealDuel();
            CardInstance m = d.monster("Elemental HERO Mariner", 1);
            d.monster("Beaver Warrior", 0);
            if (set) d.setCard("Magic Jammer", 1);
            d.toBattle(2);
            assertEquals(set, d.submit(1, new Action.DeclareAttack(m.uid, Action.DeclareAttack.DIRECT)).accepted());
        }
    }

    @Test
    void wildWingmanDiscardsAsOftenAsYouWant() {
        RealDuel d = new RealDuel();
        CardInstance w = d.monster("Elemental HERO Wild Wingman", 0), a = d.setCard("Magic Jammer", 1), b = d.setCard("Magic Jammer", 1);
        CardInstance x = d.hand("Beaver Warrior", 0), y = d.hand("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, w, a);
        settleChoosing(d, x);
        d.activate(0, w, b);
        settleChoosing(d, y);
        grave(d, a, b, x, y);
    }

    @Test
    void necroidShamanDestroysThenRevivesOnTheOpponentsSide() {
        RealDuel d = new RealDuel();
        CardInstance foe = d.monster("Gaia The Fierce Knight", 1), weak = d.grave("Sasuke Samurai", 1);
        extra(d, "Elemental HERO Necroid Shaman", 0);
        d.hand("Elemental HERO Wildheart", 0);
        d.hand("King of the Swamp", 0);
        CardInstance poly = d.hand("Polymerization", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, poly);
        settleChoosing(d, weak);
        assertNotNull(d.onField(0, "Elemental HERO Necroid Shaman"));
        grave(d, foe);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, weak));
        assertEquals(1, d.e.state().card(weak.uid).controller());
    }

    @Test
    void cyberTutuAttacksDirectlyPastStrongerMonsters() {
        for (String foe : List.of("Gaia The Fierce Knight", "Sasuke Samurai")) {
            RealDuel d = new RealDuel();
            CardInstance t = d.monster("Cyber Tutu", 1);
            d.monster(foe, 0);
            d.toBattle(2);
            assertEquals(foe.startsWith("Gaia"), d.submit(1, new Action.DeclareAttack(t.uid, Action.DeclareAttack.DIRECT)).accepted());
        }
        RealDuel d = new RealDuel();
        CardInstance t = d.monster("Cyber Tutu", 1);
        d.monster("Gaia The Fierce Knight", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(t.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void cyberGymnastDestroysOnceAnAttackPositionMonster() {
        RealDuel d = new RealDuel();
        CardInstance g = d.monster("Cyber Gymnast", 0), foe = d.monster("Feral Imp", 1), def = d.monster("Feral Imp", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance x = d.hand("Beaver Warrior", 0);
        d.monster("Feral Imp", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.offer(0, g).orElseThrow().targetCandidates().contains(def.uid));
        d.activate(0, g, foe);
        settleChoosing(d, x);
        grave(d, foe, x);
        assertFalse(d.canUse(0, g));
    }

    @Test
    void cyberPrimaDestroysFaceUpSpellsWhenTributeSummoned() {
        RealDuel d = new RealDuel();
        CardInstance prima = d.hand("Cyber Prima", 0), t = d.monster("Beaver Warrior", 0);
        CardInstance fissure = d.setCard("Mystic Plasma Zone", 1), set = d.setCard("Dark Hole", 1);
        fissure.setFaceUp(true);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(summon(d, 0, prima, t).accepted());
        d.settle();
        grave(d, fissure);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, set));
    }

    @Test
    void cyberKirinStopsEffectDamageThisTurn() {
        RealDuel d = new RealDuel();
        CardInstance k = d.monster("Cyber Kirin", 0), fire = d.hand("Tremendous Fire", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, k);
        d.settle();
        grave(d, k);
        d.activate(0, fire);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(7000, d.lp(1));
    }

    @Test
    void cyberPhoenixProtectsAloneTargetedMachinesInAttackPosition() {
        for (BattlePosition pos : List.of(BattlePosition.FACE_UP_ATTACK, BattlePosition.FACE_UP_DEFENSE)) {
            RealDuel d = new RealDuel();
            d.monster("Cyber Phoenix", 0, pos);
            CardInstance kirin = d.monster("Cyber Kirin", 0), rb = d.setCard("Raigeki Break", 1), x = d.hand("Beaver Warrior", 1);
            d.advanceTo(2, Phase.MAIN1);
            d.activate(1, rb, kirin);
            settleChoosing(d, x);
            assertEquals(pos.isAttack() ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, kirin));
            grave(d, rb);
        }
    }

    @Test
    void cyberPhoenixDrawsWhenDestroyedByBattle() {
        RealDuel d = new RealDuel();
        CardInstance p = d.monster("Cyber Phoenix", 0), gaia = d.monster("Gaia The Fierce Knight", 1);
        d.toBattle(2);
        attack(d, 1, gaia, p);
        int before = d.handSize(0);
        d.toTrigger(p);
        d.ok(0, new Action.Activate(p.uid, "phoenix", List.of()));
        d.settle();
        assertEquals(before + 1, d.handSize(0));
    }

    @Test
    void swiftBirdmanJoeNeedsAWindTribute() {
        for (String tribute : List.of("Birdface", "Feral Imp")) {
            RealDuel d = new RealDuel();
            CardInstance joe = d.hand("Swift Birdman Joe", 0), t = d.monster(tribute, 0), a = d.setCard("Magic Jammer", 1), b = d.setCard("Dark Hole", 0);
            d.advanceTo(1, Phase.MAIN1);
            assertTrue(summon(d, 0, joe, t).accepted());
            d.settle();
            ZoneType expected = tribute.equals("Birdface") ? ZoneType.HAND : ZoneType.SPELL_TRAP_ZONE;
            assertEquals(expected, zone(d, a));
            assertEquals(expected, zone(d, b));
        }
    }

    @Test
    void harpiesPetBabyDragonGrowsWithTheHarpies() {
        RealDuel d = new RealDuel();
        CardInstance pet = d.monster("Harpie's Pet Baby Dragon", 0), h1 = d.monster("Harpie Lady", 0), foe = d.monster("Gaia The Fierce Knight", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertEquals(1200, d.atk(pet));
        d.monster("Harpie Lady", 0);
        assertEquals(2400, d.atk(pet));
        assertEquals(1200, d.e.effectiveDef(pet));
        assertFalse(d.canUse(0, pet));
        d.monster("Harpie Lady", 0);
        CardInstance set = d.setCard("Magic Jammer", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, pet, set);
        d.settle();
        grave(d, set);
        assertFalse(d.canUse(0, pet));
        d.toBattle(4);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, h1.uid)).accepted());
        attack(d, 1, foe, pet);
    }

    @Test
    void batterymanDGuardsOtherThunders() {
        RealDuel d = new RealDuel();
        CardInstance bd = d.monster("Batteryman D", 0), c = d.monster("Batteryman C", 0), foe = d.monster("Beaver Warrior", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, c.uid)).accepted());
        attack(d, 1, foe, bd);
    }

    @Test
    void voltechDragonGainsTheEffectOfItsBattery() {
        for (String battery : List.of("Batteryman D", "Batteryman C", "Batteryman AA")) {
            RealDuel d = new RealDuel();
            CardInstance v = d.hand("Super-Electromagnetic Voltech Dragon", 1), t = d.monster(battery, 1);
            CardInstance wall = d.monster("Beaver Warrior", 0, BattlePosition.FACE_UP_DEFENSE), rb = d.setCard("Raigeki Break", 0), x = d.hand("Beaver Warrior", 0);
            d.advanceTo(2, Phase.MAIN1);
            assertTrue(summon(d, 1, v, t).accepted());
            d.settle();
            assertEquals(battery.endsWith("AA") ? 3400 : 2400, d.atk(v));
            d.toBattle(2);
            attack(d, 1, v, wall);
            d.settle();
            assertEquals(battery.endsWith(" C") ? 8000 - 900 : 8000, d.lp(0));
            d.advanceTo(3, Phase.MAIN1);
            d.activate(0, rb, v);
            settleChoosing(d, x);
            assertEquals(battery.endsWith(" D") ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, v));
        }
    }

    @Test
    void majesticMechSenkuDrawsOnDirectDamageThenLeaves() {
        RealDuel d = new RealDuel();
        CardInstance s = d.hand("Majestic Mech - Senku", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(summon(d, 1, s).accepted());
        d.settle();
        int before = d.handSize(1);
        d.toBattle(2);
        attack(d, 1, s, null);
        d.settle();
        assertEquals(before + 1, d.handSize(1));
        d.advanceTo(3, Phase.MAIN1);
        grave(d, s);
    }

    @Test
    void majesticMechOhkaStaysOnlyWithATribute() {
        for (boolean tribute : new boolean[]{true, false}) {
            RealDuel d = new RealDuel();
            CardInstance o = d.hand("Majestic Mech - Ohka", 0), t = d.monster("Beaver Warrior", 0);
            d.advanceTo(1, Phase.MAIN1);
            assertFalse(d.submit(0, new Action.SetMonster(o.uid, List.of(), Action.ANY_ZONE)).accepted(), "la Pose demande un Sacrifice");
            assertTrue((tribute ? summon(d, 0, o, t) : summon(d, 0, o)).accepted());
            d.settle();
            assertEquals(2400, d.atk(o));
            d.advanceTo(2, Phase.MAIN1);
            assertEquals(tribute ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, o));
        }
    }

    @Test
    void majesticMechGoryuStaysOnlyWithTwoTributes() {
        for (boolean two : new boolean[]{true, false}) {
            RealDuel d = new RealDuel();
            CardInstance g = d.hand("Majestic Mech - Goryu", 1), a = d.monster("Beaver Warrior", 1), b = d.monster("Beaver Warrior", 1);
            CardInstance wall = d.monster("Beaver Warrior", 0, BattlePosition.FACE_UP_DEFENSE);
            d.advanceTo(2, Phase.MAIN1);
            assertFalse(d.submit(1, new Action.SetMonster(g.uid, List.of(a.uid), Action.ANY_ZONE)).accepted());
            assertTrue((two ? summon(d, 1, g, a, b) : summon(d, 1, g, a)).accepted());
            d.settle();
            d.toBattle(2);
            attack(d, 1, g, wall);
            d.settle();
            assertEquals(8000 - 1400, d.lp(0));
            d.advanceTo(3, Phase.MAIN1);
            assertEquals(two ? ZoneType.MONSTER_ZONE : ZoneType.GRAVEYARD, zone(d, g));
        }
    }

    @Test
    void royalKnightHealsByTheDefOfItsVictim() {
        RealDuel d = new RealDuel();
        CardInstance k = d.monster("Royal Knight", 1), v = d.monster("Sasuke Samurai", 0);
        d.toBattle(2);
        attack(d, 1, k, v);
        d.settle();
        assertEquals(8800, d.lp(1));
    }

    @Test
    void heraldsNegateFromTheHandWithAnotherFairy() {
        for (boolean spell : new boolean[]{true, false}) {
            RealDuel d = new RealDuel();
            CardInstance h = d.hand(spell ? "Herald of Green Light" : "Herald of Purple Light", 0), wrong = d.hand(spell ? "Herald of Purple Light" : "Herald of Green Light", 0);
            CardInstance m = d.monster("Beaver Warrior", 0), rb = d.setCard("Raigeki Break", 1), hole = d.hand("Dark Hole", 1), x = d.hand("Beaver Warrior", 1);
            d.advanceTo(2, Phase.MAIN1);
            if (spell) d.activate(1, hole); else d.activate(1, rb, m);
            for (int i = 0; i < 5 && !d.canUse(0, h); i++) d.settleOneForTest();
            assertFalse(d.canUse(0, wrong));
            d.activate(0, h);
            settleChoosing(d, wrong);
            grave(d, h, wrong, spell ? hole : rb);
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, m));
        }
    }

    @Test
    void bountifulArtemisDrawsAfterEachCounterTrap() {
        RealDuel d = new RealDuel();
        d.monster("Bountiful Artemis", 0);
        CardInstance tools = d.setCard("Seven Tools of the Bandit", 0), rb = d.setCard("Raigeki Break", 1), foe = d.monster("Beaver Warrior", 0);
        d.hand("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        int before = d.handSize(0);
        d.activate(1, rb, foe);
        d.untilOffered(0, tools);
        d.activate(0, tools);
        d.settle();
        assertEquals(before + 1, d.handSize(0), "seulement pour le Contre-Piège");
    }

    @Test
    void charmersSummonAMonsterLinkedToThem() {
        for (String[] x : new String[][]{{"Avalanching Aussa", "Beaver Warrior", "Gaia The Fierce Knight"}, {"Raging Eria", "Mother Grizzly", "Mother Grizzly"},
                {"Blazing Hiita", "Elemental HERO Burstinatrix", "Elemental HERO Burstinatrix"}, {"Storming Wynn", "Birdface", "Harpie Lady"}}) {
            RealDuel d = new RealDuel();
            CardInstance c = d.monster(x[0], 0), t = d.monster(x[1], 0), wrong = d.hand("Feral Imp", 0), big = d.hand(x[2], 0), rb = d.setCard("Raigeki Break", 0);
            d.advanceTo(1, Phase.MAIN1);
            d.activate(0, c);
            settleChoosing(d, t, big);
            grave(d, t);
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
            assertFalse(d.canUse(0, c));
            d.activate(0, rb, c);
            settleChoosing(d, wrong);
            grave(d, c, big);
        }
    }
}
