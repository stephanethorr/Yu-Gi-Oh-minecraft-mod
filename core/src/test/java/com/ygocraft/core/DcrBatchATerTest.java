package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATest.equip;
import static com.ygocraft.core.PgdBatchATest.faceUpSpell;
import static org.junit.jupiter.api.Assertions.*;

/** DCR, 24g-2-ter — Morale Boost, Non-Spellcasting Area, Different Dimension Gate, Cost Down, Final Countdown ({@link RealDuel}). */
class DcrBatchATerTest {

    // ================================================================== Magies Continues

    @Test
    void moraleBoostHealsEachEquipAndHurtsWhenAnEquippingSpellLeaves() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        faceUpSpell(d, "Morale Boost", 0);
        CardInstance sword = equip(d, "Legendary Sword", 0, celtic);
        assertEquals(9000, d.lp(0), "équipée : +1000 à son contrôleur");
        assertEquals(8000, d.lp(1));

        d.advanceTo(2, Phase.MAIN1);
        CardInstance set = d.setCard("Axe of Despair", 1);                      // Posée : n'équipe rien
        equip(d, "Sword of Deep-Seated", 1, foe);
        assertEquals(9000, d.lp(1), "l'adversaire équipe : c'est lui qui gagne");
        d.activate(1, d.hand("Mystical Space Typhoon", 1), sword);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, sword.zone());
        assertEquals(8000, d.lp(0), "Magie d'Équipement partie : 1000 à son contrôleur");
        d.activate(1, d.hand("Mystical Space Typhoon", 1), set);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, set.zone());
        assertEquals(9000, d.lp(1), "une Magie d'Équipement Posée ne compte pas");
    }

    @Test
    void nonSpellcastingAreaShieldsNonEffectMonstersFromOtherSpells() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        CardInstance bug = d.monster("Man-Eater Bug", 0);
        d.advanceTo(1, Phase.MAIN1);
        equip(d, "Legendary Sword", 0, celtic);
        assertEquals(1700, d.e.effectiveAtk(celtic));
        faceUpSpell(d, "Non-Spellcasting Area", 0);
        assertEquals(1400, d.e.effectiveAtk(celtic), "Monstre Normal : bonus de la Magie d'Équipement ignoré");
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, celtic.zone(), "Dark Hole sans effet sur lui");
        assertEquals(ZoneType.GRAVEYARD, bug.zone(), "Monstre à Effet : détruit");
    }

    @Test
    void differentDimensionGateBanishesOneMonsterPerSideAndReturnsThemInPlace() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        CardInstance elf = d.monster("Mystical Elf", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance gate = d.hand("Different Dimension Gate", 0);
        d.activate(0, gate, celtic, elf);
        d.settle();
        assertEquals(ZoneType.BANISHED, celtic.zone());
        assertEquals(ZoneType.BANISHED, elf.zone());

        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Mystical Space Typhoon", 1), gate);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, celtic.zone(), "revenu chez son joueur");
        assertEquals(0, celtic.controller());
        assertEquals(BattlePosition.FACE_UP_ATTACK, celtic.position());
        assertEquals(ZoneType.MONSTER_ZONE, elf.zone());
        assertEquals(1, elf.controller());
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, elf.position(), "même position, face verso comprise");
    }

    @Test
    void differentDimensionGateLeavingWithoutBeingDestroyedReturnsNothing() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance gate = d.hand("Different Dimension Gate", 0);
        d.activate(0, gate, celtic, elf);
        d.settle();
        d.e.state().moveCard(gate, ZoneType.HAND, 0, -1);                        // renvoyée en main, pas détruite
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, celtic.zone());
        assertEquals(ZoneType.BANISHED, elf.zone());
    }

    // ================================================================== Magies Normales

    @Test
    void costDownLowersLevelsInHandForTheTurnEvenAfterTheSummon() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance skull = d.hand("Summoned Skull", 0);
        CardInstance blue = d.hand("Blue-Eyes White Dragon", 0);
        d.activate(0, d.hand("Cost Down", 0));
        d.passAll();
        PgdBatchBTest.until(d, "ygocraft.select.discard_cost");
        MfcBatchATest.pick(d, d.e.state().player(0).hand().stream().filter(c -> c.data.name().equals("Beaver Warrior")).findFirst().orElseThrow());
        d.settle();
        assertEquals(4, d.e.effectiveLevel(skull));
        assertEquals(6, d.e.effectiveLevel(blue));
        d.ok(0, new Action.NormalSummon(skull.uid, List.of()));                   // Niveau 4 : sans Sacrifice
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, skull.zone());
        assertEquals(4, d.e.effectiveLevel(skull), "même après l'Invocation");
        CardInstance late = d.hand("Gemini Elf", 0);                               // ajouté à la main ensuite
        assertEquals(2, d.e.effectiveLevel(late));

        d.advanceTo(3, Phase.MAIN1);
        assertEquals(8, d.e.effectiveLevel(blue), "le tour suivant : Niveau normal");
        assertEquals(6, d.e.effectiveLevel(skull));
    }

    @Test
    void finalCountdownWinsAtTheEndOfTheTwentiethTurn() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Final Countdown", 0));
        d.settle();
        assertEquals(6000, d.lp(0), "2000 LP payés");
        d.advanceTo(20, Phase.MAIN2);
        assertFalse(d.e.state().isOver(), "pas avant la fin du 20e tour");
        for (int i = 0; i < 50 && !d.e.state().isOver(); i++) {
            if (d.decision() instanceof PendingDecision.OpenGameState) d.ok(d.e.state().turnPlayer(), new Action.NextPhase());
            else d.settle();
        }
        assertTrue(d.e.state().isOver());
        assertEquals(0, d.e.state().winner());
        assertEquals("final_countdown", d.e.state().endReason());
        assertEquals(20, d.e.state().turnNumber());
    }
}
