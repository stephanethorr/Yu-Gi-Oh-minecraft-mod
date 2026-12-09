package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATerTest.windowFor;
import static com.ygocraft.core.MfcBatchATest.equip;
import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PgdBatchBTest.until;
import static org.junit.jupiter.api.Assertions.*;

/** DCR, lot B (24g-3) — 8 Pièges, avec les vraies données ({@link RealDuel}). */
class DcrBatchBTest {

    // ================================================================== Piège Continu

    @Test
    void finalAttackOrdersPutsFaceUpMonstersInAttackAndFreezesPositions() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance hidden = d.monster("Celtic Guardian", 1, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance mine = d.monster("Petit Angel", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance orders = d.setCard("Final Attack Orders", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, orders);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, elf.position());
        assertEquals(BattlePosition.FACE_UP_ATTACK, mine.position());
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, hidden.position(), "face verso : non concerné");
        assertFalse(d.submit(0, new Action.ChangePosition(mine.uid)).accepted(), "position figée");
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.submit(1, new Action.FlipSummon(hidden.uid)).accepted(), "ni Invocation Flip (référence EDOPro)");
        CardInstance zaloog = d.hand("Don Zaloog", 1);
        d.ok(1, new Action.SetMonster(zaloog.uid, List.of()));
        d.settle();
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, zaloog.position(), "la Pose reste possible");
    }

    // ================================================================== Pièges Normaux

    @Test
    void sakuretsuArmorDestroysTheAttacker() {
        RealDuel d = new RealDuel();
        CardInstance gemini = d.monster("Gemini Elf", 0);
        CardInstance armor = d.setCard("Sakuretsu Armor", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(d.offer(1, armor).isEmpty(), "pas sans attaque");
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(gemini.uid, Action.DeclareAttack.DIRECT));
        windowFor(d, 1);
        d.activate(1, armor, gemini);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, gemini.zone());
        assertEquals(8000, d.lp(1));
    }

    @Test
    void rayOfHopeShufflesTwoLightMonstersFromYourGraveyardIntoTheDeck() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.grave("Mystical Elf", 0);
        CardInstance angel = d.grave("Petit Angel", 0);
        d.grave("Celtic Guardian", 0);
        CardInstance ray = d.setCard("Ray of Hope", 0);
        d.advanceTo(1, Phase.MAIN1);
        int deck = d.e.state().player(0).deck().size();
        d.activate(0, ray, elf, angel);
        d.settle();
        assertEquals(deck + 2, d.e.state().player(0).deck().size());
        assertTrue(d.e.state().player(0).deck().stream().anyMatch(c -> c.data.name().equals("Mystical Elf")));
        assertTrue(d.e.state().player(0).graveyard().stream().noneMatch(c -> c.data.name().equals("Petit Angel")));
    }

    @Test
    void reallyEternalRestDestroysOnlyEquippedMonsters() {
        RealDuel d = new RealDuel();
        CardInstance celtic = d.monster("Celtic Guardian", 0);
        CardInstance bare = d.monster("Mystical Elf", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        CardInstance rest = d.setCard("Really Eternal Rest", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(d.offer(1, rest).isEmpty(), "aucun monstre équipé");
        d.advanceTo(3, Phase.MAIN1);
        equip(d, "Legendary Sword", 0, celtic);
        d.advanceTo(4, Phase.MAIN1);
        d.activate(1, rest);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, celtic.zone());
        assertEquals(ZoneType.MONSTER_ZONE, bare.zone());
        assertEquals(ZoneType.MONSTER_ZONE, foe.zone());
    }

    @Test
    void altarForTributeSendsYourMonsterAndGainsItsOriginalAtk() {
        RealDuel d = new RealDuel();
        CardInstance gemini = d.monster("Gemini Elf", 0);
        CardInstance altar = d.setCard("Altar for Tribute", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, altar);
        pick(d, gemini);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, gemini.zone());
        assertEquals(8000 + 1900, d.lp(0));
    }

    @Test
    void arsenalRobberMakesTheOpponentSendAnEquipSpellFromTheirDeck() {
        RealDuel d = new RealDuel();
        CardInstance sword = d.deck("Legendary Sword", 1);
        CardInstance fangs = d.deck("Beast Fangs", 1);
        CardInstance robber = d.setCard("Arsenal Robber", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, robber);
        d.passAll();
        var q = until(d, "ygocraft.select.equip_to_send");
        assertEquals(1, q.player(), "l'adversaire choisit");
        assertEquals(2, q.candidates().size(), "seulement ses Magies d'Équipement");
        pick(d, fangs);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, fangs.zone());
        assertEquals(ZoneType.DECK, sword.zone());
    }

    @Test
    void interdimensionalMatterTransporterBanishesUntilTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance elf = d.monster("Mystical Elf", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance transporter = d.setCard("Interdimensional Matter Transporter", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, transporter, elf);
        d.settle();
        assertEquals(ZoneType.BANISHED, elf.zone());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, elf.zone(), "revenu à l'End Phase");
        assertEquals(0, elf.controller());
        assertEquals(BattlePosition.FACE_UP_DEFENSE, elf.position());
    }

    @Test
    void frozenSoulNeedsTwoThousandLessLpAndSkipsTheNextBattlePhase() {
        RealDuel d = new RealDuel();
        CardInstance gemini = d.monster("Gemini Elf", 1);
        CardInstance soul = d.setCard("Frozen Soul", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, soul).isEmpty(), "LP égaux");
        d.e.state().setLifePoints(0, 6000);
        d.activate(0, soul);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.ok(1, new Action.NextPhase());
        d.settle();
        assertNotEquals(Phase.BATTLE, d.e.state().phase(), "Battle Phase sautée");
        assertEquals(ZoneType.MONSTER_ZONE, gemini.zone());
    }
}
