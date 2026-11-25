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
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Metal Raiders, lot D : stats variables, Équipements à effet continu, sorts divers, FLIP (vrais IDs). */
class MrdBatchDTest {
    static CardData eff(long id, String name, MonsterRace race, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.EARTH, race, 4, atk, def), "");
    }

    static final CardData SWAMP = eff(40453765L, "Swamp Battleguard", MonsterRace.WARRIOR, 1800, 1500);
    static final CardData LAVA = eff(20394040L, "Lava Battleguard", MonsterRace.WARRIOR, 1550, 1800);
    static final CardData MUKA = eff(46657337L, "Muka Muka", MonsterRace.ROCK, 600, 300);
    static final CardData BIG_EYE = eff(16768387L, "Big Eye", MonsterRace.SPELLCASTER, 1200, 1000);
    static final CardData PARALYZE = CardData.spell(50152549L, "Paralyzing Potion", SpellType.EQUIP, "");
    static final CardData STIM = CardData.spell(83225447L, "Stim-Pack", SpellType.EQUIP, "");
    static final CardData COFFIN = CardData.spell(41142615L, "The Cheerful Coffin", SpellType.NORMAL, "");

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(SWAMP, LAVA, MUKA, BIG_EYE, PARALYZE, STIM, COFFIN, BEAVER_WARRIOR),
                s, DuelConfig.STANDARD, 4L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    /** Fait avancer le duel jusqu'à la Main Phase 1 du tour {@code turn}. */
    static void advanceTo(DuelEngine e, int turn) {
        for (int i = 0; i < 200 && !(e.state().turnNumber() == turn && e.state().phase() == Phase.MAIN1
                && !(e.pendingDecision() instanceof PendingDecision.RespondWindow w && w.player() != e.state().turnPlayer())); i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.RespondWindow || d instanceof PendingDecision.PlaceTrigger
                    || d instanceof PendingDecision.SelectCards) drain(e);
            else if (d instanceof PendingDecision.DiscardExcess x)
                ok(e.submit(x.player(), new Action.Discard(x.handUids().subList(0, x.count()))));
            else { SubmitResult r = e.submit(e.state().turnPlayer(), new Action.NextPhase()); assertTrue(r.accepted(), () -> r.errorKey() + " " + d + " t" + e.state().turnNumber() + " " + e.state().phase()); }
        }
        drain(e);
        assertEquals(turn, e.state().turnNumber());
    }

    @Test
    void battleguardsAndMukaMukaScale() {
        DuelEngine e = engine();
        CardInstance swamp = put(e, SWAMP, 0, ZoneType.MONSTER_ZONE, 0);
        assertEquals(1800, e.effectiveAtk(swamp));
        CardInstance lava = put(e, LAVA, 0, ZoneType.MONSTER_ZONE, 1);
        assertEquals(2300, e.effectiveAtk(swamp), "+500 par Lava Battleguard");
        assertEquals(2050, e.effectiveAtk(lava), "+500 par Swamp Battleguard");

        CardInstance muka = put(e, MUKA, 1, ZoneType.MONSTER_ZONE, 0);
        int hand = e.state().player(1).hand().size();
        assertEquals(600 + 300 * hand, e.effectiveAtk(muka));
        assertEquals(300 + 300 * hand, e.effectiveDef(muka));
    }

    @Test
    void paralyzingPotionStopsAttacksAndStimPackDecays() {
        DuelEngine e = engine();
        CardInstance target = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance stim = e.state().createCard(STIM, 0, ZoneType.HAND);
        ok(e.submit(0, new Action.Activate(stim.uid, "activate", List.of(target.uid))));
        settle(e);
        int base = BEAVER_WARRIOR.monster().atk();
        assertEquals(base + 700, e.effectiveAtk(target));
        advanceTo(e, 3);                                                   // Standby Phase du tour 3 (P0)
        assertEquals(base + 500, e.effectiveAtk(target), "−200 à chacune de vos Standby Phases");
        advanceTo(e, 5);
        assertEquals(base + 300, e.effectiveAtk(target));

        DuelEngine f = engine();
        CardInstance victim = put(f, BEAVER_WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance potion = f.state().createCard(PARALYZE, 0, ZoneType.HAND);
        ok(f.submit(0, new Action.Activate(potion.uid, "activate", List.of(victim.uid))));
        settle(f);
        advanceTo(f, 2);
        ok(f.submit(1, new Action.NextPhase()));
        settle(f);
        assertFalse(f.submit(1, new Action.DeclareAttack(victim.uid, Action.DeclareAttack.DIRECT)).accepted(),
                "le monstre équipé ne peut pas attaquer");
    }

    @Test
    void cheerfulCoffinAndBigEye() {
        DuelEngine e = engine();
        CardInstance m1 = e.state().createCard(MUKA, 0, ZoneType.HAND);
        CardInstance m2 = e.state().createCard(SWAMP, 0, ZoneType.HAND);
        CardInstance coffin = e.state().createCard(COFFIN, 0, ZoneType.HAND);
        ok(e.submit(0, new Action.Activate(coffin.uid, "activate", List.of())));
        ok(e.submit(1, new Action.Pass()));
        ok(e.submit(0, new Action.Pass()));
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertEquals(3, q.max());
        ok(e.submit(0, new Action.Select(List.of(m1.uid, m2.uid))));
        assertEquals(ZoneType.GRAVEYARD, m1.zone());
        assertEquals(ZoneType.GRAVEYARD, m2.zone());

        DuelEngine f = engine();
        CardInstance eye = put(f, BIG_EYE, 0, ZoneType.MONSTER_ZONE, 0);
        eye.setPosition(com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE);
        eye.setTurnPlaced(-1);
        for (CardData d : List.of(SWAMP, LAVA, MUKA, STIM, COFFIN))                // 5 cartes distinctes au-dessus
            f.state().moveCard(f.state().createCard(d, 0, ZoneType.HAND), ZoneType.DECK, 0, 0);
        List<CardInstance> top = List.copyOf(f.state().player(0).deck().subList(0, 5));
        ok(f.submit(0, new Action.FlipSummon(eye.uid)));                // Invocation par Flip
        for (int i = 0; i < 20 && !(f.pendingDecision() instanceof PendingDecision.SelectCards); i++) {
            PendingDecision d = f.pendingDecision();
            if (d instanceof PendingDecision.RespondWindow w) ok(f.submit(w.player(), new Action.Pass()));
            else if (d instanceof PendingDecision.PlaceTrigger t)
                ok(f.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of())));
            else break;
        }
        PendingDecision.SelectCards order = assertInstanceOf(PendingDecision.SelectCards.class, f.pendingDecision());
        assertEquals(5, order.min());
        List<Integer> reversed = top.reversed().stream().map(c -> c.uid).toList();
        ok(f.submit(0, new Action.Select(reversed)));
        drain(f);
        assertEquals(top.reversed().stream().map(c -> c.data).toList(),
                f.state().player(0).deck().subList(0, 5).stream().map(c -> c.data).toList(), "les 5 cartes sont replacées dans l'ordre choisi");
    }
}
