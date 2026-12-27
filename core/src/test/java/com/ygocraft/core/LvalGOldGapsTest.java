package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Anciens « écarts » vérifiés contre les scripts EDOPro : le comportement du mod est celui d'EDOPro. */
class LvalGOldGapsTest {
    /** c72497366 : {@code tc:IsFaceup() and tc:IsNormalSummoned()} — un monstre Posé compte une fois retourné face recto. */
    @Test void yorishiroProtegeUnMonstrePoseUneFoisRetourne() {
        RealDuel d = LvalGTest.start();
        CardInstance yorishiro = d.setCard("Sinister Yorishiro", 0);
        yorishiro.setFaceUp(true);
        CardInstance skull = d.hand("Summoned Skull", 0);
        CardInstance fodder = d.monster("Beaver Warrior", 0);
        d.ok(0, new Action.SetMonster(skull.uid, List.of(fodder.uid), Action.ANY_ZONE));
        d.passAll();
        d.advanceTo(5, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(skull.uid));
        d.passAll();
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        for (var q = untilQuestion(d); q != null; q = null) d.ok(q.player(), new Action.Select(List.of(yorishiro.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
        assertEquals(ZoneType.GRAVEYARD, zone(d, yorishiro));
    }

    /** c24096228 : l'effet copié n'est pas une activation de la carte, son « 1 par tour » n'est ni compté ni exigé. */
    @Test void doubleSpellNeConsommePasLeUneParTourDeLaMagieCopiee() {
        RealDuel d = LvalGTest.start();
        CardInstance base = d.monster("Number 39: Utopia", 0);
        CardInstance excalibur = extra(d, "Heroic Champion - Excalibur", 0);
        extra(d, "Number 39: Utopia", 0);
        CardInstance theirs = d.grave("Xyz Shift", 1);
        CardInstance fodder = d.hand("Dark Hole", 0);
        CardInstance mine = d.hand("Xyz Shift", 0);
        d.activate(0, d.hand("Double Spell", 0), theirs);
        for (int i = 0; i < 6 && zone(d, excalibur) != ZoneType.MONSTER_ZONE; i++) {
            var q = untilQuestion(d);
            d.ok(q.player(), new Action.Select(List.of(q.candidates().contains(fodder.uid) ? fodder.uid : q.candidates().getFirst())));
        }
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, excalibur));
        assertEquals(ZoneType.GRAVEYARD, zone(d, base));
        assertTrue(d.canUse(0, mine), "votre propre Xyz Shift reste activable");
    }

    /** c20065549 : EFFECT_IMMUNE_EFFECT ne retire pas un effet simple déjà appliqué (Rush Recklessly) ; un Équipement, si. */
    @Test void nonSpellcastingAreaLaisseLeBonusDejaApplique() {
        RealDuel d = LvalGTest.start();
        CardInstance elf = d.monster("Mystical Elf", 0);
        d.activate(0, d.hand("Rush Recklessly", 0), elf);
        d.settle();
        assertEquals(1500, d.atk(elf));
        CardInstance area = d.setCard("Non-Spellcasting Area", 0);
        d.activate(0, area);
        d.settle();
        assertEquals(1500, d.atk(elf));
    }

    /** c15545291 (et c23689697) : {@code AddNormalSetProcedure} — la Pose aussi avec 1 monstre Invoqué par Sacrifice. */
    @Test void monarqueMegaPoseAvecUnSeulMonstreInvoqueParSacrifice() {
        for (String name : List.of("Granmarg the Mega Monarch", "Mobius the Mega Monarch")) {
            RealDuel d = LvalGTest.start();
            CardInstance first = d.hand("Summoned Skull", 0);
            normal(d, 0, first, d.monster("Beaver Warrior", 0));
            d.passAll();
            d.advanceTo(5, Phase.MAIN1);
            CardInstance mega = d.hand(name, 0);
            d.ok(0, new Action.SetMonster(mega.uid, List.of(first.uid), Action.ANY_ZONE));
            assertEquals(ZoneType.MONSTER_ZONE, zone(d, mega), name);
        }
    }
}
