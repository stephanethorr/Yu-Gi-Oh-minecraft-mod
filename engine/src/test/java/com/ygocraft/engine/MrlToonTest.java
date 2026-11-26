package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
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
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Spell Ruler (MRL) : Toon World et monstres Toon (vrais IDs). */
class MrlToonTest {
    static final CardData TOON_WORLD = CardData.spell(15259703L, "Toon World", SpellType.CONTINUOUS, "");
    static final CardData TOON_MERMAID = CardData.monster(65458948L, "Toon Mermaid", new MonsterData(MonsterFrame.EFFECT, Set.of(),
            Attribute.WATER, MonsterRace.AQUA, 4, 1400, 1500), "");
    static final CardData TOON_SKULL = CardData.monster(91842653L, "Toon Summoned Skull", new MonsterData(MonsterFrame.EFFECT, Set.of(),
            Attribute.DARK, MonsterRace.FIEND, 6, 2500, 1200), "");
    static final CardData MST = CardData.spell(5318639L, "Mystical Space Typhoon", SpellType.QUICK_PLAY, "");

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(TOON_WORLD, TOON_MERMAID, TOON_SKULL, MST, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 8L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static CardInstance inHand(DuelEngine e, CardData d, int p) { return e.state().createCard(d, p, ZoneType.HAND); }

    /** Invocation Spéciale par procédure puis choix de la position (Attaque). */
    static void procedure(DuelEngine e, CardInstance toon, List<Integer> mats) {
        ok(e.submit(0, new Action.ProcedureSummon(toon.uid, mats, Action.ANY_ZONE)));
        for (int i = 0; i < 10; i++) {
            if (e.pendingDecision() instanceof PendingDecision.SelectCards x && x.promptKey().equals("ygocraft.select.position"))
                ok(e.submit(0, new Action.Select(List.of(0))));
            else if (e.pendingDecision() instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else break;
        }
    }

    @Test
    void toonsNeedToonWorldCannotAttackAtOnceAndPay500ToAttackDirectly() {
        DuelEngine e = engine();
        CardInstance mermaid = inHand(e, TOON_MERMAID, 0);
        assertFalse(e.submit(0, new Action.ProcedureSummon(mermaid.uid, List.of(), Action.ANY_ZONE)).accepted(),
                "sans Toon World : impossible");
        CardInstance world = inHand(e, TOON_WORLD, 0);
        ok(e.submit(0, new Action.Activate(world.uid, "activate", List.of())));
        drain(e);
        assertEquals(7000, e.state().player(0).lifePoints(), "Toon World : 1000 LP");
        procedure(e, mermaid, List.of());
        assertEquals(ZoneType.MONSTER_ZONE, mermaid.zone(), "Toon Mermaid Invoquée sans Sacrifice");
        CardInstance beaver = put(e, BEAVER_WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        // tour suivant de P0 : Battle Phase
        ok(e.submit(0, new Action.NextPhase()));
        drain(e);
        for (int i = 0; i < 3; i++) { ok(e.submit(1, new Action.NextPhase())); drain(e); }
        ok(e.submit(0, new Action.NextPhase()));
        drain(e);
        int lp = e.state().player(0).lifePoints();
        ok(e.submit(0, new Action.DeclareAttack(mermaid.uid, Action.DeclareAttack.DIRECT)));   // attaque directe malgré le monstre adverse
        drain(e);
        assertEquals(lp - 500, e.state().player(0).lifePoints(), "500 LP pour déclarer l'attaque");
        assertEquals(8000 - 1400, e.state().player(1).lifePoints(), "attaque directe");
    }

    @Test
    void aToonMustAttackAnOpposingToon() {
        DuelEngine e = engine();
        ok(e.submit(0, new Action.Activate(inHand(e, TOON_WORLD, 0).uid, "activate", List.of())));
        drain(e);
        CardInstance mermaid = inHand(e, TOON_MERMAID, 0);
        procedure(e, mermaid, List.of());
        CardInstance beaver = put(e, BEAVER_WARRIOR, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance oppToon = put(e, TOON_SKULL, 1, ZoneType.MONSTER_ZONE, 1);   // Toon adverse face recto
        ok(e.submit(0, new Action.NextPhase()));
        drain(e);
        for (int i = 0; i < 3; i++) { ok(e.submit(1, new Action.NextPhase())); drain(e); }
        ok(e.submit(0, new Action.NextPhase()));
        drain(e);
        assertFalse(e.submit(0, new Action.DeclareAttack(mermaid.uid, Action.DeclareAttack.DIRECT)).accepted(), "pas d'attaque directe");
        assertFalse(e.submit(0, new Action.DeclareAttack(mermaid.uid, beaver.uid)).accepted(), "doit viser un Toon");
        ok(e.submit(0, new Action.DeclareAttack(mermaid.uid, oppToon.uid)));
    }

    @Test
    void toonCannotAttackTheTurnItIsSummonedAndDiesWithToonWorld() {
        DuelEngine e = engine();
        // tour 3 de P0 directement en Main Phase 1, avec Toon World et un monstre à Sacrifier
        ok(e.submit(0, new Action.NextPhase()));
        drain(e);
        for (int i = 0; i < 3; i++) { ok(e.submit(1, new Action.NextPhase())); drain(e); }
        CardInstance world = inHand(e, TOON_WORLD, 0);
        ok(e.submit(0, new Action.Activate(world.uid, "activate", List.of())));
        drain(e);
        CardInstance tribute = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance skull = inHand(e, TOON_SKULL, 0);
        procedure(e, skull, List.of(tribute.uid));
        assertEquals(ZoneType.MONSTER_ZONE, skull.zone(), "Toon Summoned Skull : 1 Sacrifice");
        ok(e.submit(0, new Action.NextPhase()));             // → Battle Phase
        drain(e);
        assertFalse(e.submit(0, new Action.DeclareAttack(skull.uid, Action.DeclareAttack.DIRECT)).accepted(),
                "ne peut pas attaquer le tour de son Invocation");
        ok(e.submit(0, new Action.NextPhase()));             // → Main Phase 2
        drain(e);
        CardInstance mst = inHand(e, MST, 0);
        ok(e.submit(0, new Action.Activate(mst.uid, "activate", List.of(world.uid))));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, world.zone());
        assertEquals(ZoneType.GRAVEYARD, skull.zone(), "détruit avec Toon World");
    }
}
