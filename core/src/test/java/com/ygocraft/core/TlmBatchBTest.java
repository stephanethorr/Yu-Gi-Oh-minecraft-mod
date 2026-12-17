package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** TLM, lot B : Ancient Gear, Charmers (contrôle tant que face recto), vol jusqu'à la End Phase. */
class TlmBatchBTest {

    private static CardInstance now(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    @Test
    void ancientGearSoldierLocksSpellTrapsOnlyWhileItAttacks() {
        RealDuel d = new RealDuel();
        CardInstance soldier = d.monster("Ancient Gear Soldier", 0), elf = d.monster("Mystical Elf", 0);
        CardInstance force = d.setCard("Mirror Force", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(soldier.uid, Action.DeclareAttack.DIRECT));
        assertFalse(d.canUse(1, force), "attaque d'Ancient Gear : pas de Piège adverse");
        d.settle();
        assertEquals(8000 - 1300, d.lp(1));
        d.ok(0, new Action.DeclareAttack(elf.uid, Action.DeclareAttack.DIRECT));
        assertTrue(d.canUse(1, force), "un autre monstre attaque : Mirror Force redevient possible");
    }

    @Test
    void ancientGearGolemPiercesAndCannotBeSpecialSummoned() {
        RealDuel d = new RealDuel();
        CardInstance golem = d.monster("Ancient Gear Golem", 0);
        CardInstance wall = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(golem.uid, wall.uid));
        d.settle();
        assertEquals(8000 - 1000, d.lp(1));

        RealDuel d2 = new RealDuel();
        d2.grave("Ancient Gear Golem", 0);
        d2.advanceTo(1, Phase.MAIN1);
        assertFalse(d2.canUse(0, d2.hand("Monster Reborn", 0)), "seule cible : ne peut pas être Invoqué Spécialement");
    }

    @Test
    void ancientGearBeastNegatesItsBattleVictimInTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance beast = d.monster("Ancient Gear Beast", 0);
        CardInstance sangan = d.monster("Sangan", 1);
        d.toBattle(3);
        int hand = d.handSize(1);
        d.ok(0, new Action.DeclareAttack(beast.uid, sangan.uid));
        d.settle();
        assertTrue(d.e.state().player(1).monsters().isEmpty());
        assertEquals(hand, d.handSize(1), "l'effet de Sangan est annulé");
    }

    @Test
    void hiitaKeepsControlOnlyWhileFaceUp() {
        RealDuel d = new RealDuel();
        CardInstance hiita = d.monster("Hiita the Fire Charmer", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance fire = d.monster("Fireyarou", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(hiita.uid));
        d.settle();
        assertEquals(0, now(d, fire).controller());
        d.activate(0, d.hand("Book of Moon", 0), hiita);
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, now(d, hiita).position());
        assertEquals(1, now(d, fire).controller(), "Hiita face verso : le contrôle revient");
    }

    @Test
    void wynnTakesAWindMonsterUntilItLeavesTheField() {
        RealDuel d = new RealDuel();
        CardInstance wynn = d.monster("Wynn the Wind Charmer", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance avian = d.monster("Elemental HERO Avian", 1);
        d.monster("Mystical Elf", 1);                                  // LUMIÈRE : pas un choix
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(wynn.uid));
        d.settle();
        assertEquals(0, now(d, avian).controller());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(0, now(d, avian).controller(), "pas de limite de tour");
        d.activate(1, d.hand("Fissure", 1));                          // détruit Wynn (ATK la plus basse)
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, wynn) == null ? ZoneType.GRAVEYARD : now(d, wynn).zone());
        assertEquals(1, now(d, avian).controller());
    }

    @Test
    void brainControlCostsLpAndSkipsFusions() {
        RealDuel d = new RealDuel();
        CardInstance dm = d.monster("Dark Magician", 1);
        CardInstance fusion = d.monster("Flame Swordsman", 1);
        CardInstance bc = d.hand("Brain Control", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertThrows(Throwable.class, () -> d.activate(0, bc, fusion), "une Fusion ne peut pas être Invoquée Normalement");
        d.activate(0, bc, dm);
        d.settle();
        assertEquals(7200, d.lp(0));
        assertEquals(0, now(d, dm).controller());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1, now(d, dm).controller(), "rendu à la fin du tour");
    }

    @Test
    void reshefDiscardsASpellToStealUntilEndOfTurn() {
        RealDuel d = new RealDuel();
        CardInstance reshef = d.monster("Reshef the Dark Being", 0);
        CardInstance dm = d.monster("Dark Magician", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.advanceTo(1, Phase.MAIN1);
        List.copyOf(d.e.state().player(0).hand()).forEach(c -> d.e.state().moveCard(c, ZoneType.DECK, 0, -1));
        assertFalse(d.canUse(0, reshef), "pas de Magie à défausser");
        CardInstance spell = d.hand("Hinotama", 0);
        d.activate(0, reshef, "steal");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, now(d, spell) == null ? ZoneType.GRAVEYARD : now(d, spell).zone());
        assertEquals(0, now(d, dm).controller(), "monstre face verso : pas une cible, peut être pris");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1, now(d, dm).controller());
    }

    @Test
    void finalRitualOfTheAncientsSummonsReshef() {
        RealDuel d = new RealDuel();
        CardInstance gaia = d.monster("Gaia The Fierce Knight", 0), elf = d.monster("Mystical Elf", 0);
        d.advanceTo(1, Phase.MAIN1);
        List.copyOf(d.e.state().player(0).hand()).forEach(c -> d.e.state().moveCard(c, ZoneType.DECK, 0, -1));
        CardInstance reshef = d.hand("Reshef the Dark Being", 0);
        d.activate(0, d.hand("Final Ritual of the Ancients", 0));
        d.passAll();
        MfcBatchATest.pick(d, reshef);
        MfcBatchATest.pick(d, gaia, elf);                              // 7 + 4 ≥ 8
        PgdBatchATest.option(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, reshef.zone());
    }
}
