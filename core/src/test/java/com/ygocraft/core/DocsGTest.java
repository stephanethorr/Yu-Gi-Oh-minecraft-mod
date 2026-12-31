package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static com.ygocraft.core.ThsfATest.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot DOCS G : Superheavy Samurai, Blazing Mirror Force, Urgent Ritual Art. */
class DocsGTest {

    // ------------------------------------------------------------------ Thief / Transporter : Invocation depuis la main

    @Test
    void thiefSpecialSummonsItselfOnlyWithoutSpellTrapsInGraveyardThenLocksOtherSummons() {
        RealDuel d = main();
        CardInstance thief = d.hand("Superheavy Samurai Thief", 0);
        d.grave("Dark Hole", 0);
        assertFalse(tryProcedure(d, 0, thief));
        RealDuel o = main();
        CardInstance t = o.hand("Superheavy Samurai Thief", 0);
        procedure(o, 0, t);
        o.settle();
        assertEquals(ZoneType.MONSTER_ZONE, at(o, t));
        CardInstance other = o.hand("Cyber Dragon", 0), samurai = o.hand("Superheavy Samurai Transporter", 0);
        o.monster("Gemini Elf", 1);
        assertFalse(tryProcedure(o, 0, other), "seulement Superheavy Samurai");
        procedure(o, 0, samurai);
        assertEquals(ZoneType.MONSTER_ZONE, at(o, samurai));
    }

    @Test
    void thiefDestroysABackrowCardAndSetsIt() {
        RealDuel d = main();
        CardInstance thief = d.monster("Superheavy Samurai Thief", 0), prey = d.setCard("Raigeki Break", 1);
        assertTrue(d.offer(0, thief, "thief_backrow").isPresent());
        assertFalse(d.offer(0, thief, "thief_pendulum").isPresent());
        d.activate(0, thief, "thief_backrow");
        run(d, prey);
        assertEquals(ZoneType.GRAVEYARD, at(d, thief));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, at(d, prey));
        assertEquals(0, now(d, prey).controller());
        assertFalse(now(d, prey).isFaceUp());
    }

    @Test
    void thiefMovesAPendulumScale() {
        RealDuel d = main();
        d.endTurn();
        CardInstance scale = d.hand("Qliphort Scout", 1);
        d.ok(1, new Action.ActivatePendulumScale(scale.uid, com.ygocraft.engine.state.PlayerState.PENDULUM_LEFT));
        d.settle();
        d.endTurn();
        CardInstance thief = d.monster("Superheavy Samurai Thief", 0);
        assertFalse(d.offer(0, thief, "thief_backrow").isPresent(), "la Zone Pendule n'est pas la Zone Magie/Piège");
        d.activate(0, thief, "thief_pendulum");
        run(d, scale);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, at(d, scale));
        assertEquals(0, now(d, scale).controller());
    }

    @Test
    void transporterGivesTheOpponentUpToTwoMonstersAndDraws() {
        RealDuel d = main();
        CardInstance t = d.monster("Superheavy Samurai Transporter", 0);
        CardInstance a = d.hand("Gemini Elf", 0), b = d.hand("Celtic Guardian", 0);
        int hand = d.handSize(0);
        d.activate(0, t);
        run(d, a, b);
        assertEquals(ZoneType.GRAVEYARD, at(d, t));
        for (CardInstance c : List.of(a, b)) {
            assertEquals(1, now(d, c).controller());
            assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, c).position());
        }
        assertEquals(hand, d.handSize(0), "2 sorties, 2 piochées");
    }

    @Test
    void transporterNeedsNoSpellTrapInGraveyardAndRespectsTheSamuraiLock() {
        RealDuel d = main();
        CardInstance t = d.monster("Superheavy Samurai Transporter", 0);
        d.hand("Gemini Elf", 0);
        d.grave("Dark Hole", 0);
        assertFalse(d.canUse(0, t));

        RealDuel o = main();
        CardInstance tr = o.hand("Superheavy Samurai Transporter", 0);
        o.hand("Gemini Elf", 0);
        procedure(o, 0, tr);
        assertFalse(o.canUse(0, tr), "le verrou interdit d'Invoquer Gemini Elf, même chez l'adversaire");
    }

    // ------------------------------------------------------------------ Drum

    @Test
    void drumRevivesAnotherSamuraiWhenDestroyedOnTheField() {
        RealDuel d = main();
        CardInstance drum = d.monster("Superheavy Samurai Drum", 0), kabuto = d.grave("Superheavy Samurai Kabuto", 0);
        d.grave("Superheavy Samurai Drum", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        run(d, kabuto);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, kabuto));
        assertEquals(ZoneType.GRAVEYARD, at(d, drum));
    }

    @Test
    void drumDoesNothingWhenDiscarded() {
        RealDuel d = main();
        d.hand("Superheavy Samurai Drum", 0);
        CardInstance kabuto = d.grave("Superheavy Samurai Kabuto", 0);
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, at(d, kabuto));
    }

    // ------------------------------------------------------------------ Soulhorns / Soulclaw

    @Test
    void soulhornsEquipsFromHandAndGivesASecondAttackThenComesBack() {
        RealDuel d = main();
        d.endTurn();
        d.endTurn();
        CardInstance horns = d.hand("Superheavy Samurai Soulhorns", 0), big = d.monster("Superheavy Samurai Big Benkei", 0);
        CardInstance a = d.monster("Kuriboh", 1), b = d.monster("Kuriboh", 1);
        d.activate(0, horns, "equip_hand", big);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, at(d, horns));
        assertEquals(Integer.valueOf(big.uid), now(d, horns).equippedToUid());
        assertTrue(d.offer(0, horns, "soul_release").isPresent());
        d.activate(0, horns, "soul_release");
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, horns));
        assertNotNull(a);
        assertNotNull(b);
    }

    @Test
    void soulhornsSecondAttackInBattle() {
        RealDuel d = main();
        d.endTurn();
        d.endTurn();
        CardInstance horns = d.monster("Superheavy Samurai Soulhorns", 0), big = d.monster("Superheavy Samurai Big Benkei", 0);
        d.activate(0, horns, "equip_field", big);
        d.passAll();
        d.toBattle(d.e.state().turnNumber());
        CardInstance a = d.monster("Kuriboh", 1), b = d.monster("Kuriboh", 1);
        d.ok(0, new Action.DeclareAttack(big.uid, a.uid));
        d.settle();
        d.ok(0, new Action.DeclareAttack(big.uid, b.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, at(d, a));
        assertEquals(ZoneType.GRAVEYARD, at(d, b));
    }

    @Test
    void soulclawBoostsAndProtectsAndCanRelease() {
        RealDuel d = main();
        CardInstance claw = d.monster("Superheavy Samurai Soulclaw", 0), kabuto = d.monster("Superheavy Samurai Kabuto", 0);
        int atk = d.atk(kabuto);
        d.activate(0, claw, "equip_field", kabuto);
        d.passAll();
        assertEquals(atk + 500, d.atk(kabuto));
        d.endTurn();
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.toBattle(d.e.state().turnNumber());
        d.ok(1, new Action.DeclareAttack(dragon.uid, kabuto.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, at(d, kabuto));
        d.endTurn();
        d.activate(0, claw, "soul_release");
        run(d);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, claw));
        assertEquals(atk, d.atk(kabuto));
    }

    @Test
    void soulEquipNeedsASamuraiAndReleaseOncePerTurn() {
        RealDuel d = main();
        CardInstance claw = d.hand("Superheavy Samurai Soulclaw", 0);
        d.monster("Gemini Elf", 0);
        assertFalse(d.canUse(0, claw));
        CardInstance kabuto = d.monster("Superheavy Samurai Kabuto", 0);
        d.activate(0, claw, "equip_hand", kabuto);
        d.passAll();
        d.activate(0, claw, "soul_release");
        run(d);
        d.activate(0, claw, "equip_field", kabuto);
        d.passAll();
        assertFalse(d.canUse(0, claw), "Invocation une fois par tour");
    }

    // ------------------------------------------------------------------ Blazing Mirror Force

    @Test
    void blazingMirrorForceDestroysAttackersAndDealsHalfDamageBoth() {
        RealDuel d = main();
        d.endTurn();
        CardInstance force = d.setCard("Blazing Mirror Force", 0), mine = d.monster("Gemini Elf", 0);
        CardInstance a = d.monster("Celtic Guardian", 1), b = d.monster("Kuriboh", 1),
                def = d.monster("Blue-Eyes White Dragon", 1, BattlePosition.FACE_UP_DEFENSE);
        attack(d, a, mine);
        d.windowFor(0);
        int life0 = d.lp(0), life1 = d.lp(1);
        d.activate(0, force);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, at(d, a));
        assertEquals(ZoneType.GRAVEYARD, at(d, b));
        assertEquals(ZoneType.MONSTER_ZONE, at(d, def));
        assertEquals(life0 - (1400 + 300) / 2, d.lp(0));
        assertEquals(life1 - (1400 + 300) / 2, d.lp(1));
    }

    @Test
    void blazingMirrorForceNotOnYourOwnAttack() {
        RealDuel d = main();
        d.endTurn();
        d.endTurn();
        CardInstance force = d.setCard("Blazing Mirror Force", 0), mine = d.monster("Gemini Elf", 0);
        CardInstance foe = d.monster("Kuriboh", 1);
        attack(d, mine, foe);
        assertFalse(d.canUse(0, force));
    }

    // ------------------------------------------------------------------ Urgent Ritual Art

    @Test
    void urgentRitualArtUsesARitualSpellFromTheGraveyard() {
        RealDuel d = main();
        CardInstance urgent = d.setCard("Urgent Ritual Art", 0), spell = d.grave("Black Illusion Ritual", 0);
        CardInstance relinquished = d.hand("Relinquished", 0), food = d.hand("Kuriboh", 0);
        d.endTurn();
        normal(d, 1, d.hand("Kuriboh", 1));
        d.windowFor(0);
        assertTrue(d.canUse(0, urgent));
        d.activate(0, urgent);
        run(d, spell, relinquished, food);
        assertEquals(ZoneType.BANISHED, at(d, spell));
        assertEquals(ZoneType.MONSTER_ZONE, at(d, relinquished));
        assertEquals(ZoneType.GRAVEYARD, at(d, food));
    }

    @Test
    void urgentRitualArtNeedsNoRitualMonsterAndAPlayableSpell() {
        RealDuel d = main();
        CardInstance urgent = d.setCard("Urgent Ritual Art", 0);
        d.grave("Black Illusion Ritual", 0);
        d.endTurn();
        d.endTurn();
        assertFalse(d.canUse(0, urgent), "aucun Monstre Rituel à Invoquer");
        d.hand("Relinquished", 0);
        d.hand("Kuriboh", 0);
        assertTrue(d.canUse(0, urgent));
        d.monster("Hungry Burger", 0);
        assertFalse(d.canUse(0, urgent), "vous contrôlez un Monstre Rituel");
    }

    // ------------------------------------------------------------------ cas limites

    @Test
    void transporterWithOneFreeZoneGivesOnlyOne() {
        RealDuel d = main();
        CardInstance t = d.monster("Superheavy Samurai Transporter", 0);
        for (int i = 0; i < 4; i++) d.monster("Kuriboh", 1);
        CardInstance a = d.hand("Gemini Elf", 0), b = d.hand("Celtic Guardian", 0);
        d.activate(0, t);
        run(d, a, b);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, a));
        assertEquals(ZoneType.HAND, at(d, b));
    }

    @Test
    void urgentRitualArtOffersTheHandSpellToo() {
        RealDuel d = main();
        CardInstance urgent = d.setCard("Urgent Ritual Art", 0), spell = d.hand("Black Illusion Ritual", 0);
        CardInstance relinquished = d.hand("Relinquished", 0), food = d.hand("Kuriboh", 0);
        d.endTurn();
        d.endTurn();
        d.activate(0, urgent);
        run(d, spell, relinquished, food);
        assertEquals(ZoneType.BANISHED, at(d, spell));
        assertEquals(ZoneType.MONSTER_ZONE, at(d, relinquished));
    }

    @Test
    void drumHasNoTargetWithOnlyDrumsInGraveyard() {
        RealDuel d = main();
        d.monster("Superheavy Samurai Drum", 0);
        CardInstance twin = d.grave("Superheavy Samurai Drum", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        run(d, twin);
        assertEquals(ZoneType.GRAVEYARD, at(d, twin));
    }

    @Test
    void soulEquipGoesToTheGraveyardIfItsTargetLeavesInResponse() {
        RealDuel d = main();
        CardInstance claw = d.hand("Superheavy Samurai Soulclaw", 0), kabuto = d.monster("Superheavy Samurai Kabuto", 0);
        CardInstance compulse = d.setCard("Compulsory Evacuation Device", 1);
        d.activate(0, claw, "equip_hand", kabuto);
        d.windowFor(1);
        d.activate(1, compulse, kabuto);
        run(d);
        assertEquals(ZoneType.HAND, at(d, kabuto));
        assertEquals(ZoneType.GRAVEYARD, at(d, claw));
    }

    @Test
    void drumStillRevivesUnderSkillDrainBecauseItActivatesInTheGraveyard() {
        RealDuel d = main();
        CardInstance drum = d.monster("Superheavy Samurai Drum", 0), kabuto = d.grave("Superheavy Samurai Kabuto", 0);
        d.setCard("Skill Drain", 1).setPosition(com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        run(d, kabuto);
        assertEquals(ZoneType.MONSTER_ZONE, at(d, kabuto));
        assertEquals(ZoneType.GRAVEYARD, at(d, drum));
    }
}
