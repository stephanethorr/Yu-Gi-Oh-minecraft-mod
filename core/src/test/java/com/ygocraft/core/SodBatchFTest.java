package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchATest.option;
import static com.ygocraft.core.PgdBatchBTest.opponentSummons;
import static com.ygocraft.core.PgdBatchBTest.until;
import static org.junit.jupiter.api.Assertions.*;

/** SOD, lot F : Horus' Servant, Abyssal Designator, Ectoplasmer (+ Malice Doll), Taunt, Absolute End, Gorgon's Eye. */
class SodBatchFTest {

    private static long shown(RealDuel d, int viewer, CardInstance c) {
        return d.e.viewFor(viewer).cards().stream().filter(v -> v.uid() == c.uid).findFirst().orElseThrow().cardId();
    }

    @Test
    void horusServantShieldsHorusFromOpponentTargeting() {
        RealDuel d = new RealDuel();
        CardInstance horus = d.monster("Horus the Black Flame Dragon LV4", 0);
        CardInstance other = d.monster("Mystical Elf", 0);
        d.monster("Horus' Servant", 0);
        CardInstance heart = d.hand("Change of Heart", 1);
        d.advanceTo(2, Phase.MAIN1);
        List<Integer> targets = d.offer(1, heart).orElseThrow().targetCandidates();
        assertFalse(targets.contains(horus.uid));
        assertTrue(targets.contains(other.uid));
    }

    @Test
    void abyssalDesignatorMakesTheOpponentSendAMatchingMonster() {
        RealDuel d = new RealDuel();
        CardInstance designator = d.hand("Abyssal Designator", 0);
        CardInstance dm = d.hand("Dark Magician", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, designator);
        option(d, "ygocraft.attribute.dark");                     // déclarations à l'activation (EDOPro)
        option(d, "ygocraft.race.spellcaster");
        d.passAll();
        var pick = until(d, "ygocraft.select.send_to_graveyard");
        assertEquals(1, pick.player());
        d.ok(1, new Action.Select(List.of(dm.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, dm.zone());
        assertEquals(8000 - 1000, d.lp(0));
    }

    @Test
    void ectoplasmerTributesAtTheEndPhaseAndMaliceDollComesBack() {
        RealDuel d = new RealDuel();
        CardInstance ecto = d.setCard("Ectoplasmer", 0);
        CardInstance doll = d.monster("Malice Doll of Demise", 0);       // 1600 ATK
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, ecto);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(doll.uid).zone(), "Sacrifiée pendant l'End Phase");
        assertEquals(8000 - 800, d.lp(1), "moitié de l'ATK d'origine");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(doll.uid).zone(), "revenue à la Standby Phase suivante");
    }

    @Test
    void maliceDollStaysInTheGraveyardWhenNotSentByAContinuousSpell() {
        RealDuel d = new RealDuel();
        CardInstance doll = d.monster("Malice Doll of Demise", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, hole);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(doll.uid).zone());
    }

    @Test
    void tauntForcesTheOpponentToAttackTheSelectedMonster() {
        RealDuel d = new RealDuel();
        CardInstance taunt = d.setCard("Taunt", 0);
        CardInstance elf = d.monster("Mystical Elf", 0, BattlePosition.FACE_UP_DEFENSE), beaver = d.monster("Beaver Warrior", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance attacker = opponentSummons(d, "Celtic Guardian");
        d.activate(0, taunt, elf);
        d.settle();
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(attacker.uid, beaver.uid)).accepted());
        d.ok(1, new Action.DeclareAttack(attacker.uid, elf.uid));
    }

    @Test
    void absoluteEndTurnsTheOpponentAttacksIntoDirectAttacks() {
        RealDuel d = new RealDuel();
        CardInstance end = d.setCard("Absolute End", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, end), "seulement pendant le tour adverse");
        d.advanceTo(2, Phase.MAIN1);
        CardInstance attacker = opponentSummons(d, "Celtic Guardian");
        d.activate(0, end);
        d.settle();
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(attacker.uid, beaver.uid)).accepted());
        d.ok(1, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 1400, d.lp(0));
    }

    @Test
    void gorgonsEyeNegatesDefensePositionMonstersThisTurn() {
        RealDuel d = new RealDuel();
        CardInstance eye = d.setCard("Gorgon's Eye", 0);
        d.monster("Mind on Air", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance secret = d.hand("Dark Hole", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertEquals(secret.data.id(), shown(d, 0, secret));
        d.activate(0, eye);
        d.settle();
        assertEquals(0, shown(d, 0, secret), "Mind on Air en Défense : annulé");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(secret.data.id(), shown(d, 0, secret), "jusqu'à la fin du tour seulement");
    }
}
