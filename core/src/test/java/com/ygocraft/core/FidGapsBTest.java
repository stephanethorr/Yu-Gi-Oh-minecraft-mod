package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.LodBatchBTest.question;
import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité du lot 2 (Question, Unions, Neko Mane King…). */
class FidGapsBTest {

    private static long shown(RealDuel d, int viewer, CardInstance c) {
        return d.e.viewFor(viewer).cards().stream().filter(v -> v.uid() == c.uid).findFirst().orElseThrow().cardId();
    }

    @Test
    void questionHidesGraveyardsFromTheAnsweringOpponentOnly() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance bottom = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance theirs = d.grave("Dark Magician", 1);
        assertEquals(bottom.data.id(), shown(d, 1, bottom));
        d.activate(0, d.hand("Question", 0));
        d.passAll();
        assertEquals(1, question(d).player());
        assertEquals(CardView.HIDDEN, shown(d, 1, bottom), "il ne voit pas le Cimetière adverse");
        assertEquals(CardView.HIDDEN, shown(d, 1, theirs), "ni le sien");
        assertEquals(bottom.data.id(), shown(d, 0, bottom), "le joueur de la carte voit tout");
    }

    @Test
    void anEquippedUnionIsASpellCardForEffectsThatTargetSpells() {
        RealDuel d = new RealDuel();
        CardInstance x = d.monster("X-Head Cannon", 0);
        CardInstance y = d.monster("Y-Dragon Head", 0);
        CardInstance mask = d.setCard("Mask of Dispel", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(1, mask).isEmpty(), "aucune Magie sur le Terrain");
        MfcUnionTest.equip(d, 0, y, x);
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(d.offer(1, mask).isPresent(), "l'Union équipée est une Carte Magie");
        d.activate(1, mask, y);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, mask.zone());
    }

    // ------------------------------------------------------------------ plusieurs Unions protègent le même monstre

    private static CardInstance[] xWithYAndZ(RealDuel d) {
        CardInstance x = d.monster("X-Head Cannon", 0);
        CardInstance y = d.monster("Y-Dragon Head", 0);
        CardInstance z = d.monster("Z-Metal Tank", 0);
        d.advanceTo(1, Phase.MAIN1);
        MfcUnionTest.equip(d, 0, y, x);
        MfcUnionTest.equip(d, 0, z, x);
        return new CardInstance[]{x, y, z};
    }

    @Test
    void controllerChoosesTheUnionDestroyedInsteadInBattle() {
        RealDuel d = new RealDuel();
        CardInstance[] u = xWithYAndZ(d);
        d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(u[0].uid, d.where(1, ZoneType.MONSTER_ZONE, c -> true).getFirst().uid));
        d.passAll();
        PendingDecision.SelectCards q = question(d);
        assertEquals(0, q.player());
        assertEquals("ygocraft.select.union_substitute", q.promptKey());
        d.ok(0, new Action.Select(List.of(u[2].uid)));            // Z-Metal Tank, pas la première trouvée
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, u[2].zone());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, u[1].zone());
        assertEquals(ZoneType.MONSTER_ZONE, u[0].zone());
    }

    @Test
    void controllerChoosesTheUnionDestroyedInsteadByAnEffect() {
        RealDuel d = new RealDuel();
        CardInstance[] u = xWithYAndZ(d);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Fissure", 1));
        d.passAll();
        PendingDecision.SelectCards q = question(d);
        assertEquals(0, q.player());
        d.ok(0, new Action.Select(List.of(u[2].uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, u[2].zone());
        assertEquals(ZoneType.SPELL_TRAP_ZONE, u[1].zone());
        assertEquals(ZoneType.MONSTER_ZONE, u[0].zone());
    }
}
