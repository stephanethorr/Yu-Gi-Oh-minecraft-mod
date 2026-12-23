package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Produits spéciaux, lot L (janvier à mai 2005) : un test par carte. */
class SpecialBatchLTest {
    private static boolean procedure(RealDuel d, CardInstance c, CardInstance... mats) {
        return d.submit(0, new Action.ProcedureSummon(c.uid, Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE)).accepted();
    }

    private static boolean attack(RealDuel d, int p, CardInstance a, CardInstance t) {
        return d.submit(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid)).accepted();
    }

    private static void pick(RealDuel d, CardInstance... cards) {
        PendingDecision.SelectCards s = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(s.player(), new Action.Select(Arrays.stream(cards).map(c -> c.uid).toList()));
    }

    private static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    @Test
    void redEyesDarknessDragonNeedsRedEyesAndCountsDragons() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance dark = d.hand("Red-Eyes Darkness Dragon", 0), red = d.monster("Red-Eyes Black Dragon", 0), beaver = d.monster("Beaver Warrior", 0);
        d.grave("Blue-Eyes White Dragon", 0);
        d.grave("Blue-Eyes White Dragon", 1);
        assertFalse(procedure(d, dark, beaver));
        assertTrue(procedure(d, dark, red));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dark));
        assertEquals(2400 + 2 * 300, d.atk(dark), "Red-Eyes sacrifié et Blue-Eyes de son Cimetière");
    }

    @Test
    void vampireGenesisBanishesVampireLordFromTheFieldThenRaisesAWeakerZombie() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance genesis = d.hand("Vampire Genesis", 0);
        d.grave("Vampire Lord", 0);
        assertFalse(procedure(d, genesis), "Vampire Lord doit être sur le Terrain");
        CardInstance lord = d.monster("Vampire Lord", 0);
        assertTrue(procedure(d, genesis));
        pick(d, lord);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, lord));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, genesis));

        CardInstance weak = d.grave("Pyramid Turtle", 0), cost = d.hand("Vampire Lord", 0);
        d.activate(0, genesis);
        pick(d, cost);
        PendingDecision.SelectCards targets = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(List.of(weak.uid), targets.candidates(), "Niveau strictement inférieur à la carte défaussée");
        pick(d, weak);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, weak));
        d.hand("Vampire Lord", 0);
        d.grave("Pyramid Turtle", 0);
        assertFalse(d.canUse(0, genesis), "une fois par tour");
    }

    @Test
    void silentSwordsmanLv7ComesFromLv5AndNegatesSpells() {
        RealDuel d = new RealDuel();
        CardInstance seven = d.hand("Silent Swordsman LV7", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NormalSummon(seven.uid, List.of())).accepted());
        assertFalse(procedure(d, seven));
        CardInstance onField = d.monster("Silent Swordsman LV7", 0), foe = d.monster("Beaver Warrior", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
        assertEquals(2800, d.atk(onField));
    }

    @Test
    void silentSwordsmanLv5LevelsUpIntoLv7() {
        RealDuel d = new RealDuel();
        CardInstance five = d.monster("Silent Swordsman LV5", 0);
        d.hand("Silent Swordsman LV7", 0);
        d.toBattle(3);
        assertTrue(attack(d, 0, five, null));
        d.settle();
        d.toTrigger(five);
        PgdBatchDTest.fire(d, five, "lv");
        d.settle();
        assertNotNull(d.onField(0, "Silent Swordsman LV7"));
    }

    @Test
    void kaibamanSummonsBlueEyesFromTheHand() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance kaibaman = d.monster("Kaibaman", 0);
        assertFalse(d.canUse(0, kaibaman));
        CardInstance dragon = d.hand("Blue-Eyes White Dragon", 0);
        d.activate(0, kaibaman);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, kaibaman));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
    }

    @Test
    void mindControlledMonsterCannotAttackNorBeTributedAndComesBackFree() {
        RealDuel d = new RealDuel();
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.hand("Mind Control", 0), gaia);
        d.settle();
        assertEquals(0, gaia.controller());
        CardInstance teva = d.hand("Teva", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(teva.uid, List.of(gaia.uid))).accepted());
        d.toBattle(3);
        assertFalse(attack(d, 0, gaia, null));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, gaia.controller());
        assertFalse(d.e.cannotBeTributed(gaia, true), "de nouveau Sacrifiable par son propriétaire");
        d.toBattle(4);
        assertTrue(attack(d, 1, gaia, null));
    }

    @Test
    void cyberHarpieLadyCountsAsHarpieLady() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance egotist = d.hand("Elegant Egotist", 0);
        d.deck("Harpie Lady Sisters", 0);
        assertFalse(d.canUse(0, egotist));
        d.monster("Cyber Harpie Lady", 0);
        assertTrue(d.canUse(0, egotist));
    }

    @Test
    void toonGoblinAttackForceAttacksDirectlyThenRests() {
        RealDuel d = new RealDuel();
        d.setCard("Toon World", 0).setFaceUp(true);
        CardInstance goblins = d.monster("Toon Goblin Attack Force", 0);
        d.monster("Beaver Warrior", 1);
        d.toBattle(3);
        assertTrue(attack(d, 0, goblins, null));
        d.settle();
        assertEquals(8000 - 2300, d.lp(1));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, goblins.position());
        d.advanceTo(5, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.ChangePosition(goblins.uid)).accepted());
    }

    @Test
    void infernalFlameEmperorBanishesFireToDestroyAsManySpellTraps() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance emperor = d.hand("Infernal Flame Emperor", 0), a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0);
        CardInstance f1 = d.grave("Twinheaded Beast", 0), f2 = d.grave("Twinheaded Beast", 0), f3 = d.grave("Twinheaded Beast", 0);
        CardInstance s1 = d.setCard("Trap Hole", 1), s2 = d.setCard("Mirror Force", 1), s3 = d.setCard("Jar of Greed", 1);
        d.ok(0, new Action.NormalSummon(emperor.uid, List.of(a.uid, b.uid)));
        PgdBatchDTest.fire(d, emperor, "inferno");
        d.passAll();
        pick(d, f1, f2);
        pick(d, s1, s2);
        d.settle();
        assertEquals(List.of(ZoneType.BANISHED, ZoneType.BANISHED, ZoneType.GRAVEYARD), List.of(zone(d, f1), zone(d, f2), zone(d, f3)));
        assertEquals(List.of(ZoneType.GRAVEYARD, ZoneType.GRAVEYARD, ZoneType.SPELL_TRAP_ZONE), List.of(zone(d, s1), zone(d, s2), zone(d, s3)));
    }

    @Test
    void neoDaedalusSweepsHandsAndField() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance neo = d.hand("Ocean Dragon Lord - Neo-Daedalus", 0), levia = d.monster("Levia-Dragon - Daedalus", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1), trap = d.setCard("Trap Hole", 1);
        assertTrue(procedure(d, neo, levia));
        d.settle();
        assertFalse(d.canUse(0, neo), "pas d'Umi");
        CardInstance ocean = d.hand("A Legendary Ocean", 0);
        d.activate(0, ocean);
        d.settle();
        d.activate(0, neo);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, neo));
        for (CardInstance c : List.of(foe, trap, ocean)) assertEquals(ZoneType.GRAVEYARD, zone(d, c));
        assertEquals(0, d.handSize(0));
        assertEquals(0, d.handSize(1));
    }

    @Test
    void amazonessChainMasterTakesAMonsterFromTheOpponentsHand() {
        RealDuel d = new RealDuel();
        CardInstance master = d.monster("Amazoness Chain Master", 0), gaia = d.monster("Gaia The Fierce Knight", 1), prey = d.hand("Kuriboh", 1);
        d.toBattle(2);
        assertTrue(attack(d, 1, gaia, master));
        d.toTrigger(master);
        PgdBatchDTest.fire(d, master, "chain");
        d.passAll();
        pick(d, prey);
        d.settle();
        assertEquals(8000 - 800 - 1500, d.lp(0));
        assertEquals(ZoneType.HAND, zone(d, prey));
        assertEquals(0, d.e.state().card(prey.uid).controller());
    }

    /** Duels au hasard avec les cartes du lot et leurs matériels. */
    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        String[] cards = {"Red-Eyes Darkness Dragon", "Red-Eyes Black Dragon", "Vampire Genesis", "Vampire Lord", "Pyramid Turtle", "Silent Swordsman LV5",
                "Silent Swordsman LV7", "Kaibaman", "Blue-Eyes White Dragon", "Mind Control", "Cyber Harpie Lady", "Elegant Egotist", "Toon Goblin Attack Force",
                "Toon World", "Infernal Flame Emperor", "Twinheaded Beast", "Ocean Dragon Lord - Neo-Daedalus", "Levia-Dragon - Daedalus", "Umi",
                "Amazoness Chain Master", "Monster Reborn", "Kuriboh"};
        FocusFuzzTest.run(60, 710_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, List.of());
        });
    }
}
