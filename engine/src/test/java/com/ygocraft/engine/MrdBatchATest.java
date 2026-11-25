package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterAbility;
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

import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Metal Raiders, lot A (vrais IDs). */
class MrdBatchATest {
    static CardData mon(long id, String name, Attribute attr, int atk, Set<MonsterAbility> ab) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.EFFECT, ab, attr, MonsterRace.FIEND, 4, atk, 1000), "");
    }

    static final CardData OOGUCHI = mon(58861941L, "Ooguchi", Attribute.WATER, 300, Set.of());
    static final CardData HOSHININGEN = mon(67629977L, "Hoshiningen", Attribute.LIGHT, 500, Set.of());
    static final CardData PRINCESS = mon(51371017L, "Princess of Tsurugi", Attribute.WIND, 900, Set.of(MonsterAbility.FLIP));
    static final CardData LIGHT_MON = CardData.monster(1L, "Light", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.LIGHT,
            MonsterRace.FAIRY, 4, 1000, 1000), "");
    static final CardData DARK_MON = CardData.monster(2L, "Dark", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.DARK,
            MonsterRace.FIEND, 4, 1000, 1000), "");
    static final CardData MIRROR_FORCE = CardData.trap(44095762L, "Mirror Force", TrapType.NORMAL, "");
    static final CardData HEAVY_STORM = CardData.spell(19613556L, "Heavy Storm", SpellType.NORMAL, "");
    static final CardData SOGEN_FIELD = CardData.spell(86318356L, "Sogen", SpellType.FIELD, "");

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(OOGUCHI, HOSHININGEN, PRINCESS, LIGHT_MON, DARK_MON, MIRROR_FORCE, HEAVY_STORM,
                SOGEN_FIELD, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 2L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static CardInstance put(DuelEngine e, CardData d, int p, ZoneType z, int seq) {
        CardInstance c = e.state().createCard(d, p, ZoneType.HAND);
        e.state().moveCard(c, z, p, seq);
        if (z == ZoneType.MONSTER_ZONE) c.setPosition(BattlePosition.FACE_UP_ATTACK);
        c.setTurnPlaced(0);
        return c;
    }

    static void ok(SubmitResult r) { assertTrue(r.accepted(), () -> "rejected: " + r.errorKey()); }

    static void settle(DuelEngine e) {
        for (int i = 0; i < 40 && e.pendingDecision() instanceof PendingDecision.RespondWindow w; i++)
            ok(e.submit(w.player(), new Action.Pass()));
    }

    /** Amène P0 en Battle Phase de son 2e tour (tour 3). */
    static void toBattle(DuelEngine e) {
        ok(e.submit(0, new Action.NextPhase()));
        settle(e);
        for (int i = 0; i < 3; i++) { ok(e.submit(1, new Action.NextPhase())); settle(e); }
        ok(e.submit(0, new Action.NextPhase()));
        settle(e);
    }

    @Test
    void directAttackerIgnoresOpponentMonsters() {
        DuelEngine e = engine();
        CardInstance ooguchi = put(e, OOGUCHI, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance beaver = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 1);
        put(e, BEAVER_WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        toBattle(e);
        assertEquals(DuelEngine.E_CANNOT_ATTACK, e.submit(0, new Action.DeclareAttack(beaver.uid, Action.DeclareAttack.DIRECT)).errorKey(),
                "un monstre ordinaire ne peut pas attaquer directement");
        ok(e.submit(0, new Action.DeclareAttack(ooguchi.uid, Action.DeclareAttack.DIRECT)));
        settle(e);
        assertEquals(8000 - 300, e.state().player(1).lifePoints());
    }

    @Test
    void attributeAurasAndPrincessOfTsurugi() {
        DuelEngine e = engine();
        CardInstance light = put(e, LIGHT_MON, 0, ZoneType.MONSTER_ZONE, 0), dark = put(e, DARK_MON, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance hoshi = put(e, HOSHININGEN, 0, ZoneType.MONSTER_ZONE, 1);
        assertEquals(1500, e.effectiveAtk(light), "LIGHT +500");
        assertEquals(600, e.effectiveAtk(dark), "DARK -400 (des deux côtés)");
        assertEquals(1000, e.effectiveAtk(hoshi), "Hoshiningen est LUMIÈRE : il se renforce aussi");
        hoshi.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        assertEquals(1000, e.effectiveAtk(light), "face verso : plus d'effet");

        // Princess of Tsurugi retournée par l'attaque : 500 par Magie/Piège de l'adversaire
        DuelEngine f = engine();
        CardInstance princess = put(f, PRINCESS, 1, ZoneType.MONSTER_ZONE, 0);
        princess.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        put(f, HEAVY_STORM, 0, ZoneType.SPELL_TRAP_ZONE, 0).setFaceUp(false);
        put(f, MIRROR_FORCE, 0, ZoneType.SPELL_TRAP_ZONE, 1).setFaceUp(false);
        CardInstance attacker = put(f, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        toBattle(f);
        ok(f.submit(0, new Action.DeclareAttack(attacker.uid, princess.uid)));
        for (int i = 0; i < 20; i++) {
            PendingDecision d = f.pendingDecision();
            if (d instanceof PendingDecision.PlaceTrigger t) ok(f.submit(t.player(), new Action.Activate(t.trigger().uid(), t.trigger().effectKey(), List.of())));
            else if (d instanceof PendingDecision.RespondWindow w) ok(f.submit(w.player(), new Action.Pass()));
            else break;
        }
        assertEquals(8000 - 1000, f.state().player(0).lifePoints(), "2 cartes Magie/Piège → 1000 dommages");
    }

    @Test
    void mirrorForceAndHeavyStorm() {
        DuelEngine e = engine();
        CardInstance mf = put(e, MIRROR_FORCE, 1, ZoneType.SPELL_TRAP_ZONE, 0);
        mf.setFaceUp(false);
        CardInstance a = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 0), b = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 1);
        b.setPosition(BattlePosition.FACE_UP_DEFENSE);
        toBattle(e);
        ok(e.submit(0, new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT)));
        ok(e.submit(1, new Action.Activate(mf.uid, "activate", List.of())));
        settle(e);
        assertEquals(ZoneType.GRAVEYARD, a.zone(), "position d'attaque : détruit");
        assertEquals(ZoneType.MONSTER_ZONE, b.zone(), "position de défense : épargné");
        assertEquals(8000, e.state().player(1).lifePoints(), "l'attaque n'a pas eu lieu");

        DuelEngine f = engine();
        CardInstance storm = f.state().createCard(HEAVY_STORM, 0, ZoneType.HAND);
        CardInstance s1 = put(f, SOGEN_FIELD, 1, ZoneType.SPELL_TRAP_ZONE, 2), s2 = put(f, MIRROR_FORCE, 0, ZoneType.SPELL_TRAP_ZONE, 3);
        ok(f.submit(0, new Action.Activate(storm.uid, "activate", List.of())));
        settle(f);
        assertEquals(ZoneType.GRAVEYARD, s1.zone());
        assertEquals(ZoneType.GRAVEYARD, s2.zone(), "y compris les siennes");
        assertTrue(MrdScripts.SCRIPTED.size() >= 20);
    }
}
