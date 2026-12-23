package com.ygocraft.core;

import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.action.Action;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.ygocraft.core.SoiBatchATest.zone;
import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité, lot K : effets « select 1 … » qui ciblent à l'activation (référence EDOPro : SelectTarget). */
class FidGapsKTest {

    /** L'effet demande ses cibles à l'activation ; ce qu'il en fait est couvert par le test de chaque extension. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Crass Clown|clown|1|1", "Dream Clown|clown|1|1",
            "Aqua Spirit|tide|1|1", "Tornado Bird|flip|2|2", "Spiritualism|activate|1|1",
            "Lady Panther|recall|1|1", "Crimson Sentry|recall|1|1", "The Forgiving Maiden|recall|1|1",
            "Winged Minion|minion|1|1", "Ryu-Kishin Clown|clown|1|1", "Bombardment Beetle|flip|1|1",
            "Keldo|keldo|2|2", "Checkmate|activate|1|1",
            "Chopman the Desperate Outlaw|chopman|1|1", "Witch Doctor of Chaos|flip|1|1", "Recycle|recycle|1|1",
            "Orca Mega-Fortress of Darkness|orca_monster|1|1", "Orca Mega-Fortress of Darkness|orca_spelltrap|1|1",
            "Aswan Apparition|recycle|1|1", "Nubian Guard|recycle|1|1", "Spirit of the Pharaoh|pharaoh|1|4", "Desertapir|flip|1|1",
            "Nobleman-Eater Bug|flip|2|2", "Hade-Hane|flip|1|3", "The Graveyard in the Fourth Dimension|activate|2|2",
            "Behemoth the King of All Animals|return|1|2"})
    void targetsWhenActivated(String name, String key, int min, int max) {
        EffectDefinition e = RealDuel.scripts().get(RealDuel.card(name).id()).effects().stream()
                .filter(x -> x.key().equals(key)).findFirst().orElseThrow();
        assertEquals(min, e.targeting().min());
        assertEquals(max, e.targeting().max());
    }

    @Test
    void crassClownReturnsItsTarget() {
        RealDuel d = new RealDuel();
        CardInstance clown = d.monster("Crass Clown", 0, BattlePosition.FACE_UP_DEFENSE), kept = d.monster("Summoned Skull", 1), t = d.monster("Mystical Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.ChangePosition(clown.uid));
        PgdBatchDTest.fire(d, clown, "clown", t);
        assertEquals(java.util.List.of(t.uid), d.e.state().chain().links().getFirst().targetUids());
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, t));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, kept));
    }

    @Test
    void checkmateLetsOnlyTheTargetAttackDirectly() {
        RealDuel d = new RealDuel();
        CardInstance fodder = d.monster("Shadowknight Archfiend", 0), a = d.monster("Terrorking Archfiend", 0), b = d.monster("Terrorking Archfiend", 0);
        d.monster("Mystical Elf", 1);
        CardInstance checkmate = d.hand("Checkmate", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, checkmate);
        d.ok(0, new Action.Select(java.util.List.of(fodder.uid)));                 // coût
        d.ok(0, new Action.Select(java.util.List.of(a.uid)));                      // cible
        d.settle();
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(b.uid, Action.DeclareAttack.DIRECT)).accepted());
        assertTrue(d.submit(0, new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void behemothTargetsAsManyBeastsAsTributes() {
        RealDuel d = new RealDuel();
        CardInstance behemoth = d.hand("Behemoth the King of All Animals", 0), x = d.monster("Mystical Elf", 0), y = d.monster("Mystical Elf", 0);
        CardInstance a = d.grave("Silver Fang", 0), b = d.grave("Silver Fang", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(behemoth.uid, java.util.List.of(x.uid, y.uid)));
        d.toTrigger(behemoth);
        assertFalse(d.submit(0, new Action.Activate(behemoth.uid, "return", java.util.List.of(a.uid))).accepted(), "2 Sacrifices : 2 cibles");
        PgdBatchDTest.fire(d, behemoth, "return", a, b);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
    }
}
