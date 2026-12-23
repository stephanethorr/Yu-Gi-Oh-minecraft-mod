package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK;
import static com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE;
import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité, lot M : les cartes qui modifient ATK/DEF s'activent en Damage Step, avant le calcul (EDOPro : StatChangeDamageStepCondition). */
class FidGapsMTest {

    /** {@code attacker} (joueur 0) attaque Summoned Skull ; arrêt à la première fenêtre du Damage Step du joueur 0, s'il y en a une. */
    private static CardInstance inDamageStep(RealDuel d, String attacker, CardInstance foe) {
        CardInstance a = d.monster(attacker, 0);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(a.uid, foe.uid));
        for (int i = 0; i < 20 && d.e.state().battleStep() != BattleStep.DAMAGE && d.lp(0) == 8000; i++) d.settleOneForTest();
        return a;
    }

    /** Active {@code card} ; {@code target} est donnée à l'activation, ou après le coût (Rising Energy). */
    private static void use(RealDuel d, CardInstance card, CardInstance target) {
        if (d.offer(0, card).orElseThrow().targetCandidates().contains(target.uid)) d.activate(0, card, target);
        else d.activate(0, card);
        while (d.decision() instanceof PendingDecision.SelectCards s && s.player() == 0)
            d.ok(0, new Action.Select(List.of(s.candidates().contains(target.uid) ? target.uid : s.candidates().getFirst())));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            // carte | attaquant (joueur 0) | cible : lui, l'adversaire ou aucune | ATK et DEF ensuite du monstre modifié
            "Rush Recklessly|Beaver Warrior|self|1900|1500", "The Reliable Guardian|Beaver Warrior|self|1200|2200",
            "Snake Fang|Beaver Warrior|foe|2500|700", "Limiter Removal|Mechanicalchaser|none|3700|800",
            "Pyramid Energy|Beaver Warrior|none|1400|1500", "Energy Drain|Beaver Warrior|self|1600|1900",
            "Micro Ray|Beaver Warrior|foe|2500|0", "The Big March of Animals|Silver Fang|none|1400|800",
            "Rising Energy|Beaver Warrior|self|2700|1500", "Miracle Kids|Beaver Warrior|foe|2100|1200",
            "Rare Metalmorph|Mechanicalchaser|self|2350|800"})
    void activatesInTheDamageStep(String name, String attacker, String target, int atk, int def) {
        RealDuel d = new RealDuel();
        CardInstance card = d.setCard(name, 0), foe = d.monster("Summoned Skull", 1,
                target.equals("foe") ? FACE_UP_ATTACK : FACE_UP_DEFENSE);                     // le monstre lu survit au combat
        d.grave("Hero Kid", 0);
        CardInstance mine = inDamageStep(d, attacker, foe);
        assertEquals(BattleStep.DAMAGE, d.e.state().battleStep());
        assertTrue(d.canUse(0, card));
        for (CardInstance c : d.where(1, ZoneType.HAND, c -> true).stream().skip(2).toList())
            d.e.state().moveCard(c, ZoneType.DECK, 1, 0);          // Energy Drain : 2 cartes en main
        CardInstance changed = target.equals("foe") ? foe : mine;
        use(d, card, changed);
        for (int i = 0; i < 10 && (!d.e.state().chain().isEmpty() || d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        assertEquals(atk, d.atk(changed));
        assertEquals(def, d.e.effectiveDef(changed));
    }

    @Test
    void risingEnergyInTheDamageStepWinsTheBattle() {
        RealDuel d = new RealDuel();
        CardInstance card = d.setCard("Rising Energy", 0), foe = d.monster("Summoned Skull", 1);
        CardInstance mine = inDamageStep(d, "Beaver Warrior", foe);
        use(d, card, mine);
        d.settle();
        assertEquals(8000 - 200, d.lp(1), "2700 contre 2500");
        assertEquals(8000, d.lp(0));
    }

    @Test
    void otherCardsStayForbiddenInTheDamageStep() {
        RealDuel d = new RealDuel();
        CardInstance rush = d.setCard("Rush Recklessly", 0), typhoon = d.setCard("Mystical Space Typhoon", 0), foe = d.monster("Summoned Skull", 1);
        d.setCard("Pot of Greed", 1);
        inDamageStep(d, "Beaver Warrior", foe);
        assertTrue(d.canUse(0, rush));
        assertFalse(d.canUse(0, typhoon));
    }
}
