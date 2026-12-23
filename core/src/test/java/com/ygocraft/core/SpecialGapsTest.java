package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Écarts corrigés des produits spéciaux. */
class SpecialGapsTest {
    /** Le joueur 0 attaque ; on passe jusqu'à la Damage Step. */
    private static RealDuel inDamageStep(RealDuel d, CardInstance attacker, CardInstance target) {
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(attacker.uid, target.uid));
        for (int i = 0; i < 20 && d.e.state().battleStep() != BattleStep.DAMAGE; i++) d.settleOneForTest();
        assertEquals(BattleStep.DAMAGE, d.e.state().battleStep());
        return d;
    }

    @Test
    void shadowSpellCanBeActivatedInTheDamageStep() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Celtic Guardian", 0), foe = d.monster("Beaver Warrior", 1), spell = d.setCard("Shadow Spell", 1);
        inDamageStep(d, mine, foe);
        d.ok(0, new Action.Pass());
        d.activate(1, spell, mine);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, mine.zone(), "1400 - 700 : l'attaquant perd contre 1200");
        assertEquals(ZoneType.MONSTER_ZONE, foe.zone());
    }

    @Test
    void aquaChorusCanBeActivatedInTheDamageStep() {
        RealDuel d = new RealDuel();
        CardInstance mine = d.monster("Celtic Guardian", 0), foe = d.monster("Beaver Warrior", 1);
        d.monster("Beaver Warrior", 1);
        CardInstance chorus = d.setCard("Aqua Chorus", 1);
        inDamageStep(d, mine, foe);
        int atk = d.atk(foe);
        d.ok(0, new Action.Pass());
        d.activate(1, chorus);
        d.passAll();
        d.settle();
        assertEquals(atk + 500, d.atk(foe));
    }

    @Test
    void goblinFanSilencesTheFlipEffect() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance bug = d.monster("Man-Eater Bug", 0, BattlePosition.FACE_DOWN_DEFENSE), foe = d.monster("Celtic Guardian", 1);
        d.setCard("Goblin Fan", 1).setFaceUp(true);
        d.ok(0, new Action.FlipSummon(bug.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, bug.zone());
        assertEquals(ZoneType.MONSTER_ZONE, foe.zone());
    }

    @Test
    void metalzoaOnlyComesFromTheDeckByTributingAnEquippedZoa() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance zoa = d.monster("Zoa", 0), metal = d.deck("Metalzoa", 0);
        Action summon = new Action.ProcedureSummon(Action.ProcedureSummon.FROM_DECK, List.of(), Action.ANY_ZONE);
        assertFalse(d.submit(0, summon).accepted(), "Zoa sans Metalmorph");
        CardInstance inHand = d.hand("Metalzoa", 0), morph = d.setCard("Metalmorph", 0);
        d.activate(0, morph, zoa);
        d.passAll();
        assertFalse(d.submit(0, new Action.ProcedureSummon(inHand.uid, List.of(zoa.uid), Action.ANY_ZONE)).accepted(), "depuis la main");
        d.ok(0, summon);
        d.ok(0, new Action.Select(List.of(metal.uid)));
        d.ok(0, new Action.Select(List.of(zoa.uid)));
        assertEquals(ZoneType.MONSTER_ZONE, metal.zone());
        assertEquals(ZoneType.GRAVEYARD, zoa.zone());
    }
}
