package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchBTest.until;
import static org.junit.jupiter.api.Assertions.*;

/** Écarts de {@code docs/CARD_FIDELITY.md} corrigés après coup, avec les vraies données ({@link RealDuel}). */
class FidelityGapsTest {

    /** DNA Surgery (Piège Continu Posé par le joueur 0) : le Type déclaré s'applique à tous les monstres face recto. */
    private static void dnaSurgery(RealDuel d, String raceKey) {
        CardInstance dna = d.e.state().player(0).spellTraps().stream()
                .filter(c -> c.data.name().equals("DNA Surgery")).findFirst().orElseThrow();
        d.activate(0, dna);
        PendingDecision.SelectCards q = until(d, "ygocraft.select.declare_type");
        d.ok(q.player(), new Action.Select(List.of(q.optionKeys().indexOf(raceKey))));
        d.settle();
    }

    @Test
    void aTypeEquipIsDestroyedWhenTheEquippedMonsterIsNoLongerOfThatType() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);           // Guerrier
        d.setCard("DNA Surgery", 0);
        CardInstance sword = d.hand("Legendary Sword", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, sword, celtic);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, sword.zone());
        dnaSurgery(d, "ygocraft.race.warrior");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, sword.zone(), "toujours Guerrier : reste");
        RealDuel d2 = new RealDuel();
        CardInstance celtic2 = d2.monster("Celtic Guardian", 0);
        d2.setCard("DNA Surgery", 0);
        CardInstance sword2 = d2.hand("Legendary Sword", 0);
        d2.advanceTo(3, Phase.MAIN1);
        d2.activate(0, sword2, celtic2);
        d2.settle();
        dnaSurgery(d2, "ygocraft.race.dragon");
        assertEquals(ZoneType.GRAVEYARD, sword2.zone(), "plus Guerrier : Legendary Sword détruite");
        assertEquals(1400, d2.e.effectiveAtk(celtic2), "bonus perdu");
    }

    @Test
    void paralyzingPotionIsDestroyedWhenTheMonsterBecomesAMachine() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        d.setCard("DNA Surgery", 0);
        CardInstance potion = d.hand("Paralyzing Potion", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, potion, celtic);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, potion.zone());
        dnaSurgery(d, "ygocraft.race.machine");
        assertEquals(ZoneType.GRAVEYARD, potion.zone(), "« non Machine » seulement");
    }
}
