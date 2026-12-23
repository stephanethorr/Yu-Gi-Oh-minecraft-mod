package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Produits spéciaux, lot N : Embodiment of Apophis et la mécanique « Piège-Monstre ». */
class SpecialBatchNTest {
    /** Apophis Posé par le joueur 0, activé et Invoqué en Attaque (option 0) ou en Défense (option 1). */
    private static CardInstance summoned(RealDuel d, int option) {
        CardInstance apophis = d.setCard("Embodiment of Apophis", 0);
        d.activate(0, apophis);
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        PendingDecision.SelectCards s = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(s.player(), new Action.Select(List.of(option)));
        d.settle();
        return apophis;
    }

    @Test
    void apophisBecomesANormalMonsterAndStaysATrap() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance apophis = summoned(d, 0);
        assertEquals(ZoneType.MONSTER_ZONE, apophis.zone());
        assertTrue(apophis.data.isNormalMonster() && apophis.data.isTrap());
        assertEquals(1600, d.atk(apophis));
        assertTrue(d.e.state().player(0).spellTraps().contains(apophis));
        assertEquals(1, d.e.state().player(0).cardsOnField(), "compté une seule fois");
        for (int viewer = 0; viewer < 2; viewer++) {
            CardView v = d.e.viewFor(viewer).cards().stream().filter(c -> c.uid() == apophis.uid).findFirst().orElseThrow();
            assertEquals(1600, v.atk());
            assertEquals(1800, v.def());
            assertEquals(4, v.level());
            assertEquals(com.ygocraft.engine.card.Attribute.EARTH, v.attribute());
            assertEquals(com.ygocraft.engine.card.MonsterRace.REPTILE, v.race());
        }
        d.advanceTo(d.e.state().turnNumber() + 2, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, apophis.zone(), "il survit à la fin de la Battle Phase");
    }

    @Test
    void apophisCanAttackAndLeavesAsAPlainTrap() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance apophis = summoned(d, 0);
        d.toBattle(d.e.state().turnNumber() + 2);
        int before = d.lp(1);
        d.ok(0, new Action.DeclareAttack(apophis.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(before - 1600, d.lp(1));
        d.advanceTo(d.e.state().turnNumber(), Phase.MAIN2);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, apophis.zone());
        assertFalse(apophis.data.isMonster());
        CardView v = d.e.viewFor(0).cards().stream().filter(c -> c.uid() == apophis.uid).findFirst().orElseThrow();
        assertTrue(v.atk() == 0 && v.def() == 0 && v.level() == 0 && v.attribute() == null && v.race() == null, "vue du Cimetière : " + v);
    }

    @Test
    void spellTrapRemovalStillHitsIt() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance apophis = summoned(d, 1);
        assertTrue(apophis.position().isDefense());
        d.activate(0, d.hand("Mystical Space Typhoon", 0), apophis);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, apophis.zone());

        RealDuel e = SpecialBatchATest.main();
        CardInstance other = summoned(e, 0);
        e.activate(0, e.hand("Heavy Storm", 0));
        e.settle();
        assertEquals(ZoneType.GRAVEYARD, other.zone());
    }

    @Test
    void typhoonOnATrapMonsterCountsAsDestroyingAMonster() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance apophis = summoned(d, 0), shield = d.setCard("My Body as a Shield", 1);
        d.activate(0, d.hand("Mystical Space Typhoon", 0), apophis);
        assertTrue(d.canUse(1, shield));

        RealDuel e = SpecialBatchATest.main();
        summoned(e, 0);
        CardInstance other = e.setCard("Dust Tornado", 0), shield2 = e.setCard("My Body as a Shield", 1);
        e.activate(0, e.hand("Mystical Space Typhoon", 0), other);
        assertFalse(e.canUse(1, shield2), "la cible n'est pas un monstre");
    }

    @Test
    void onlyDuringAMainPhaseWithAFreeZone() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance apophis = d.setCard("Embodiment of Apophis", 0);
        assertTrue(d.canUse(0, apophis));
        for (int i = 0; i < 5; i++) d.monster("Beaver Warrior", 0);
        assertFalse(d.canUse(0, apophis));
        RealDuel e = SpecialBatchATest.main();
        CardInstance inBattle = e.setCard("Embodiment of Apophis", 0);
        e.toBattle(e.e.state().turnNumber() + 2);
        assertFalse(e.canUse(0, inBattle));
    }

    @Test
    void cardCountingEffectsCountATrapMonsterAndAFieldSpellOnce() {
        RealDuel d = SpecialBatchATest.main();
        summoned(d, 0);
        d.activate(0, d.hand("Umi", 0));
        d.settle();
        CardInstance barrel = d.setCard("Secret Barrel", 1), envoy = d.monster("Chaos Emperor Dragon - Envoy of the End", 1);
        d.advanceTo(d.e.state().turnNumber() + 1, Phase.MAIN1);
        int lp = d.lp(0), cards = d.handSize(0) + 2;
        d.activate(1, barrel);
        d.settle();
        assertEquals(lp - 200 * cards, d.lp(0), "Secret Barrel");
        d.activate(1, envoy);
        d.settle();
        assertEquals(lp - 500 * cards, d.lp(0), "Chaos Emperor Dragon");
    }

    /** Duels au hasard avec Apophis et les cartes qui touchent monstres, Pièges ou positions. */
    @Test
    void randomDuelsWithTrapMonstersNeverBreakTheEngine() {
        String[] cards = {"Embodiment of Apophis", "Embodiment of Apophis", "Embodiment of Apophis", "Mystical Space Typhoon", "Heavy Storm",
                "Book of Moon", "Magical Hats", "Dark Magician", "Jinzo", "Giant Trunade", "Morphing Jar #2", "Change of Heart", "Raigeki",
                "Tornado Bird", "Chaos Emperor Dragon - Envoy of the End", "Mobius the Frost Monarch", "Beaver Warrior", "Kuriboh", "Royal Decree",
                "Compulsory Evacuation Device", "Penguin Soldier", "Creature Swap"};
        FocusFuzzTest.run(120, 730_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, List.of());
        });
    }
}
