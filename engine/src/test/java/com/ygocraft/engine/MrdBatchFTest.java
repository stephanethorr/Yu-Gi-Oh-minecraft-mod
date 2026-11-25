package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.MrdBatchDTest.advanceTo;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Metal Raiders, lot F : Invocations Spéciales sous condition, Castle of Dark Illusions / Pumpking, Fake Trap (vrais IDs). */
class MrdBatchFTest {
    static CardData mon(long id, String name, MonsterRace race, int level, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.WIND, race, level, atk, def), "");
    }

    static final CardData SANGA = mon(25955164L, "Sanga of the Thunder", MonsterRace.THUNDER, 7, 2600, 2200);
    static final CardData KAZEJIN = mon(62340868L, "Kazejin", MonsterRace.SPELLCASTER, 7, 2400, 2200);
    static final CardData SUIJIN = mon(98434877L, "Suijin", MonsterRace.AQUA, 7, 2500, 2400);
    static final CardData GATE = mon(25833572L, "Gate Guardian", MonsterRace.WARRIOR, 11, 3750, 3400);
    static final CardData HARPIE = mon(76812113L, "Harpie Lady", MonsterRace.WINGED_BEAST, 4, 1300, 1400);
    static final CardData SISTERS = mon(12206212L, "Harpie Lady Sisters", MonsterRace.WINGED_BEAST, 6, 1950, 2100);
    static final CardData EGOTIST = CardData.spell(90219263L, "Elegant Egotist", SpellType.NORMAL, "");
    static final CardData PETIT = mon(58192742L, "Petit Moth", MonsterRace.INSECT, 1, 300, 200);
    static final CardData COCOON = mon(40240595L, "Cocoon of Evolution", MonsterRace.INSECT, 3, 0, 2000);
    static final CardData LARVAE = mon(87756343L, "Larvae Moth", MonsterRace.INSECT, 2, 500, 400);
    static final CardData CASTLE = mon(62121L, "Castle of Dark Illusions", MonsterRace.FIEND, 4, 920, 1930);
    static final CardData PUMPKING = mon(29155212L, "Pumpking the King of Ghosts", MonsterRace.ZOMBIE, 6, 1800, 2000);
    static final CardData FAKE_TRAP = CardData.trap(3027001L, "Fake Trap", TrapType.NORMAL, "");
    static final CardData OTHER_TRAP = CardData.trap(9L, "Some Trap", TrapType.NORMAL, "");
    static final CardData HEAVY_STORM = CardData.spell(19613556L, "Heavy Storm", SpellType.NORMAL, "");

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(SANGA, KAZEJIN, SUIJIN, GATE, HARPIE, SISTERS, EGOTIST, PETIT, COCOON, LARVAE, CASTLE,
                PUMPKING, FAKE_TRAP, OTHER_TRAP, HEAVY_STORM, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 8L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    @Test
    void gateGuardianNeedsItsThreeTributes() {
        DuelEngine e = engine();
        CardInstance gate = e.state().createCard(GATE, 0, ZoneType.HAND);
        CardInstance sanga = put(e, SANGA, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance kaze = put(e, KAZEJIN, 0, ZoneType.MONSTER_ZONE, 1);
        CardInstance beaver = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 2);
        assertFalse(e.submit(0, new Action.NormalSummon(gate.uid, List.of(sanga.uid, kaze.uid, beaver.uid))).accepted(),
                "ne peut pas être Invoqué Normalement");
        assertFalse(e.submit(0, new Action.ProcedureSummon(gate.uid, List.of(sanga.uid, kaze.uid, beaver.uid), Action.ANY_ZONE)).accepted(),
                "il faut Sanga, Kazejin ET Suijin");
        CardInstance sui = put(e, SUIJIN, 0, ZoneType.MONSTER_ZONE, 3);
        sui.setPosition(BattlePosition.FACE_DOWN_DEFENSE);                      // un sacrifice peut être face verso
        ok(e.submit(0, new Action.ProcedureSummon(gate.uid, List.of(sanga.uid, kaze.uid, sui.uid), Action.ANY_ZONE)));
        settle(e);
        assertEquals(ZoneType.MONSTER_ZONE, gate.zone());
        assertEquals(ZoneType.GRAVEYARD, sanga.zone());
        assertFalse(e.state().player(0).normalSummonUsed(), "Invocation Spéciale : l'Invocation Normale reste disponible");
    }

    @Test
    void harpieLadySistersOnlyWithElegantEgotist() {
        DuelEngine e = engine();
        CardInstance sisters = e.state().createCard(SISTERS, 0, ZoneType.HAND);
        assertFalse(e.submit(0, new Action.NormalSummon(sisters.uid, List.of())).accepted());
        put(e, HARPIE, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance ego = e.state().createCard(EGOTIST, 0, ZoneType.HAND);
        ok(e.submit(0, new Action.Activate(ego.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        ok(e.submit(0, new Action.Select(List.of(sisters.uid))));
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, sisters.zone());
    }

    @Test
    void cocoonOfEvolutionLetsLarvaeMothArriveOnYour2ndTurn() {
        DuelEngine e = engine();
        CardInstance petit = put(e, PETIT, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance cocoon = e.state().createCard(COCOON, 0, ZoneType.HAND);
        CardInstance larvae = e.state().createCard(LARVAE, 0, ZoneType.HAND);
        ok(e.submit(0, new Action.Activate(cocoon.uid, "cocoon", List.of(petit.uid))));
        drain(e);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, cocoon.zone(), "Cocoon devient une carte d'Équipement");
        assertEquals(0, e.effectiveAtk(petit));
        assertEquals(2000, e.effectiveDef(petit), "ATK/DEF d'origine de Cocoon of Evolution");
        advanceTo(e, 3);
        assertFalse(e.submit(0, new Action.ProcedureSummon(larvae.uid, List.of(petit.uid), Action.ANY_ZONE)).accepted(),
                "1er tour après l'équipement : trop tôt");
        advanceTo(e, 5);
        ok(e.submit(0, new Action.ProcedureSummon(larvae.uid, List.of(petit.uid), Action.ANY_ZONE)));
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, larvae.zone());
        assertEquals(ZoneType.GRAVEYARD, cocoon.zone(), "l'Équipement part avec Petit Moth");
    }

    @Test
    void castleOfDarkIllusionsAndPumpkingGrowEachStandbyPhase() {
        DuelEngine e = engine();
        CardInstance castle = put(e, CASTLE, 0, ZoneType.MONSTER_ZONE, 0);
        castle.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        castle.setTurnPlaced(-1);
        CardInstance pumpking = put(e, PUMPKING, 0, ZoneType.MONSTER_ZONE, 1);
        assertEquals(1800, e.effectiveAtk(pumpking), "Castle face verso : pas sur le Terrain face recto");
        ok(e.submit(0, new Action.FlipSummon(castle.uid)));
        drain(e);
        assertEquals(1800 + 200 + 100, e.effectiveAtk(pumpking), "FLIP : +200 aux Zombies ; Pumpking +100");
        advanceTo(e, 3);
        assertEquals(1800 + 400 + 200, e.effectiveAtk(pumpking), "Standby Phase : +200 (Castle) et +100 (Pumpking)");
        assertEquals(2000 + 400 + 200, e.effectiveDef(pumpking));
    }

    @Test
    void fakeTrapProtectsYourOtherTrapsFromHeavyStorm() {
        DuelEngine e = engine();
        CardInstance fake = put(e, FAKE_TRAP, 1, ZoneType.SPELL_TRAP_ZONE, 0);
        fake.setFaceUp(false);
        fake.setTurnPlaced(-1);
        CardInstance other = put(e, OTHER_TRAP, 1, ZoneType.SPELL_TRAP_ZONE, 1);
        other.setFaceUp(false);
        CardInstance storm = e.state().createCard(HEAVY_STORM, 0, ZoneType.HAND);
        ok(e.submit(0, new Action.Activate(storm.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Activate(fake.uid, "activate", List.of())));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, fake.zone(), "Fake Trap est détruite à la place");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, other.zone(), "l'autre Piège survit à Heavy Storm");
    }
}
