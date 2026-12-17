package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** TLM, lot G : Batteryman AA, Ultimate Insect LV7, King of the Skull Servants, Impenetrable Formation, Doriado. */
class TlmBatchGTest {

    private static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    @Test
    void batterymanAaCountsOnlyWhenAllShareAPosition() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Batteryman AA", 0), b = d.monster("Batteryman AA", 0);
        assertEquals(2000, d.atk(a));
        CardInstance c = d.monster("Batteryman AA", 0, BattlePosition.FACE_UP_DEFENSE);
        assertEquals(0, d.atk(a), "positions mélangées : rien");
        assertEquals(0, d.e.effectiveDef(c));
        now(d, a).setPosition(BattlePosition.FACE_UP_DEFENSE);
        now(d, b).setPosition(BattlePosition.FACE_UP_DEFENSE);
        assertEquals(3000, d.e.effectiveDef(c));
    }

    @Test
    void ultimateInsectLv7FromLv5WeakensBy700() {
        RealDuel d = new RealDuel();
        CardInstance lv5 = d.monster("Ultimate Insect LV5", 0);
        CardInstance lv7 = d.deck("Ultimate Insect LV7", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.toTrigger(lv5);
        PgdBatchDTest.fire(d, lv5, "lv");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, lv7).zone());
        assertEquals(800 - 700, d.atk(elf));
        assertEquals(2000 - 700, d.e.effectiveDef(now(d, elf)));

        RealDuel d2 = new RealDuel();
        d2.monster("Ultimate Insect LV7", 0);
        CardInstance elf2 = d2.monster("Mystical Elf", 1);
        assertEquals(800, d2.atk(elf2), "pas Invoqué par LV5 : rien");
    }

    @Test
    void kingOfTheSkullServantsCountsAndRevives() {
        RealDuel d = new RealDuel();
        CardInstance king = d.monster("King of the Skull Servants", 0);
        assertEquals(0, d.atk(king));
        CardInstance servant = d.grave("Skull Servant", 0);
        d.grave("King of the Skull Servants", 0);
        assertEquals(2000, d.atk(king));
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, king.uid));
        d.toTrigger(king);
        PgdBatchDTest.fire(d, king, "revive");
        var cost = LodBatchBTest.question(d);
        assertFalse(cost.candidates().contains(king.uid), "un AUTRE");
        d.ok(0, new Action.Select(List.of(servant.uid)));
        d.settle();
        assertEquals(ZoneType.BANISHED, now(d, servant).zone());
        assertEquals(ZoneType.MONSTER_ZONE, now(d, king).zone());
        assertEquals(1000, d.atk(king), "1 King restant au Cimetière");
    }

    @Test
    void impenetrableFormationNeedsTwoDefenders() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Mystical Elf", 0, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Impenetrable Formation", 0), elf);
        d.settle();
        assertEquals(2000, d.e.effectiveDef(now(d, elf)), "un seul monstre");
        CardInstance other = d.monster("Celtic Guardian", 0);
        assertEquals(2000, d.e.effectiveDef(now(d, elf)), "un monstre en Attaque");
        now(d, other).setPosition(BattlePosition.FACE_UP_DEFENSE);
        assertEquals(2700, d.e.effectiveDef(now(d, elf)));
        assertEquals(1200, d.e.effectiveDef(now(d, other)), "seulement le monstre choisi");
    }

    @Test
    void impenetrableFormationIsDestroyedWhenItsMonsterLeaves() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Mystical Elf", 0, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance formation = d.hand("Impenetrable Formation", 0);
        d.activate(0, formation, elf);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Fissure", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, elf).zone());
        assertEquals(ZoneType.GRAVEYARD, now(d, formation).zone());
    }

    @Test
    void doriadoIsRitualSummonedAndCountsAsEveryBasicAttribute() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        d.advanceTo(1, Phase.MAIN1);
        List.copyOf(d.e.state().player(0).hand()).forEach(c -> d.e.state().moveCard(c, ZoneType.DECK, 0, -1));
        CardInstance doriado = d.hand("Elemental Mistress Doriado", 0);
        d.activate(0, d.hand("Doriado's Blessing", 0));
        d.passAll();
        MfcBatchATest.pick(d, doriado);
        MfcBatchATest.pick(d, celtic);
        PgdBatchATest.option(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, now(d, doriado).zone());
        CardInstance warrior = d.monster("Celtic Guardian", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Lightning Blade", 1), warrior);             // « All WATER monsters lose 500 ATK »
        d.settle();
        assertEquals(1200 - 500, d.atk(doriado), "aussi EAU");
    }
}
