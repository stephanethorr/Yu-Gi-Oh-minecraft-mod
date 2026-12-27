package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.cards.psv.PsvScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.CardRepository;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.MrlBatchFTest.advanceTo;
import static com.ygocraft.engine.PsvBatchATest.monster;
import static com.ygocraft.engine.PsvBatchCTest.activateWhenPossible;
import static com.ygocraft.engine.PsvBatchCTest.faceUp;
import static com.ygocraft.engine.PsvBatchCTest.setTrap;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Pharaoh's Servant (PSV), lot I : Types modifiés, zones bloquées, monstres face verso interdits, nom déclaré. */
class PsvBatchITest {
    static final CardData MIRROR_WALL = CardData.trap(22359980L, "Mirror Wall", TrapType.CONTINUOUS, "");
    static final CardData DNA = CardData.trap(74701381L, "DNA Surgery", TrapType.CONTINUOUS, "");
    static final CardData LIGHT = CardData.trap(62867251L, "Light of Intervention", TrapType.CONTINUOUS, "");
    static final CardData PROHIBITION = CardData.spell(43711255L, "Prohibition", SpellType.CONTINUOUS, "");
    static final CardData HOLE = CardData.spell(22959079L, "Dimensionhole", SpellType.NORMAL, "");
    static final CardData COLLAPSE = CardData.spell(90502999L, "Ground Collapse", SpellType.CONTINUOUS, "");
    static final CardData SOGEN_SPELL = CardData.spell(86318356L, "Sogen", SpellType.FIELD, "");
    static final CardData POT = CardData.spell(55144522L, "Pot of Greed", SpellType.NORMAL, "");
    static final CardData MST = CardData.spell(5318639L, "Mystical Space Typhoon", SpellType.QUICK_PLAY, "");
    static final CardData FIEND = monster(981L, "Fiend", MonsterFrame.NORMAL, Attribute.DARK, MonsterRace.FIEND, 4, 1501, 1000);
    static final CardData WALL = monster(982L, "Wall", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.ROCK, 4, 500, 2000);

    static final List<CardData> CARDS = List.of(MIRROR_WALL, DNA, LIGHT, PROHIBITION, HOLE, COLLAPSE, SOGEN_SPELL, POT, MST, FIEND, WALL, BEAVER_WARRIOR);

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        PsvScripts.registerAll(s);
        CardRepository repo = new CardRepository() {
            @Override public Optional<CardData> find(long id) { return CARDS.stream().filter(c -> c.id() == id).findFirst(); }
            @Override public List<CardData> all() { return CARDS; }
        };
        DuelEngine e = new DuelEngine(repo, s, DuelConfig.STANDARD, 37L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static CardInstance inHand(DuelEngine e, CardData d, int p) { return e.state().createCard(d, p, ZoneType.HAND); }

    /** Passe les fenêtres jusqu'au choix d'option, puis répond par la clé donnée. */
    static void choose(DuelEngine e, String key) {
        for (int i = 0; i < 6 && e.pendingDecision() instanceof PendingDecision.RespondWindow w; i++) ok(e.submit(w.player(), new Action.Pass()));
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertTrue(q.optionKeys().contains(key), key);
        ok(e.submit(q.player(), new Action.Select(List.of(q.optionKeys().indexOf(key)))));
    }

    /** Tour 2, Battle Step ouverte : les fenêtres du début de la Battle Phase sont passées. */
    static void toBattleStep(DuelEngine e) {
        advanceTo(e, 2, Phase.BATTLE);
        for (int i = 0; i < 6 && e.pendingDecision() instanceof PendingDecision.RespondWindow w; i++) ok(e.submit(w.player(), new Action.Pass()));
    }

    @Test
    void mirrorWallHalvesAttackersOnlyWhileItStays() {
        DuelEngine e = engine();
        CardInstance wall = setTrap(e, MIRROR_WALL, 0, 0);
        CardInstance defender = put(e, WALL, 0, ZoneType.MONSTER_ZONE, 0);
        defender.setPosition(BattlePosition.FACE_UP_DEFENSE);
        CardInstance attacker = put(e, FIEND, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance idle = put(e, FIEND, 1, ZoneType.MONSTER_ZONE, 1);
        toBattleStep(e);
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, defender.uid)));
        activateWhenPossible(e, 0, wall, List.of());
        drain(e);
        assertEquals(751, e.effectiveAtk(attacker), "1501 ÷ 2, arrondi au supérieur, et toujours après l'attaque");
        assertEquals(1501, e.effectiveAtk(idle), "n'a pas attaqué");
        assertEquals(8000 - 1249, e.state().player(1).lifePoints(), "751 contre 2000");
        advanceTo(e, 2, Phase.MAIN2);
        ok(e.submit(1, new Action.Activate(inHand(e, MST, 1).uid, "activate", List.of(wall.uid))));
        drain(e);
        assertEquals(1501, e.effectiveAtk(attacker), "Mirror Wall partie : ATK rendue");
    }

    @Test
    void mirrorWallIgnoresAttacksMadeBeforeItWasFaceUp() {
        DuelEngine e = engine();
        CardInstance wall = setTrap(e, MIRROR_WALL, 0, 0);
        CardInstance attacker = put(e, FIEND, 1, ZoneType.MONSTER_ZONE, 0);
        toBattleStep(e);
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT)));
        for (int i = 0; i < 10 && e.state().player(0).lifePoints() == 8000; i++)
            if (e.pendingDecision() instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
        assertEquals(8000 - 1501, e.state().player(0).lifePoints());
        for (int i = 0; i < 10 && e.state().battleStep() == com.ygocraft.engine.phase.BattleStep.DAMAGE; i++)
            if (e.pendingDecision() instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
        if (e.pendingDecision() instanceof PendingDecision.OpenGameState) ok(e.submit(1, new Action.NextPhase()));   // fin de la Battle Phase
        activateWhenPossible(e, 0, wall, List.of());
        drain(e);
        assertTrue(wall.isFaceUp());
        assertEquals(1501, e.effectiveAtk(attacker));
    }

    @Test
    void dnaSurgeryChangesTheTypeOfFaceUpMonstersForOtherEffects() {
        DuelEngine e = engine();
        CardInstance fiend = put(e, FIEND, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance field = put(e, SOGEN_SPELL, 0, ZoneType.FIELD_ZONE, 0);
        field.setFaceUp(true);
        assertEquals(1501, e.effectiveAtk(fiend), "Démon : Sogen ne l'aide pas");
        CardInstance dna = setTrap(e, DNA, 0, 0);
        dna.setTurnPlaced(-1);
        advanceTo(e, 2, Phase.MAIN1);
        for (int i = 0; i < 20 && !dna.isFaceUp() && !(e.pendingDecision() instanceof PendingDecision.SelectCards); i++) {
            if (e.activatable(0).stream().anyMatch(a -> a.uid() == dna.uid)) ok(e.submit(0, new Action.Activate(dna.uid, "activate", List.of())));
            else if (e.pendingDecision() instanceof PendingDecision.RespondWindow w) ok(e.submit(w.player(), new Action.Pass()));
            else ok(e.submit(e.state().turnPlayer(), new Action.NextPhase()));
        }
        choose(e, "ygocraft.race.warrior");
        drain(e);
        assertEquals(1701, e.effectiveAtk(fiend), "devenu Guerrier : +200 de Sogen");
        assertTrue(e.viewFor(1).markersOf(dna.uid).stream()
                .anyMatch(m -> m.key().equals("shown_type") && m.value() == MonsterRace.WARRIOR.ordinal() + 1), "Type déclaré visible par tous");
    }

    @Test
    void lightOfInterventionTurnsASetIntoAFaceUpDefenseNormalSummon() {
        DuelEngine e = engine();
        faceUp(e, LIGHT, 1, 0);
        CardInstance m = inHand(e, WALL, 0);
        SubmitResult r = e.submit(0, new Action.SetMonster(m.uid, List.of(), 0));
        ok(r);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, m.position());
        assertTrue(r.events().stream().anyMatch(x -> x instanceof com.ygocraft.engine.event.DuelEvent.Summoned), "c'est une Invocation Normale");
    }

    @Test
    void prohibitionStopsOnlyCardsThatAreNotOnTheField() {
        DuelEngine e = engine();
        CardInstance mstSet = setTrap(e, MST, 0, 0);                // déjà sur le Terrain
        CardInstance pot = inHand(e, POT, 0);
        CardInstance mst = inHand(e, MST, 0);
        CardInstance prohibition = inHand(e, PROHIBITION, 0);
        ok(e.submit(0, new Action.Activate(prohibition.uid, "activate", List.of())));
        choose(e, "card:" + MST.id());
        drain(e);
        assertEquals(DuelEngine.E_PROHIBITED, e.submit(0, new Action.SetSpellTrap(mst.uid, 3)).errorKey());
        assertTrue(e.activatable(0).stream().noneMatch(a -> a.uid() == mst.uid), "MST en main : interdite");
        assertTrue(e.activatable(0).stream().anyMatch(a -> a.uid() == pot.uid), "les autres cartes restent utilisables");
        assertTrue(e.activatable(0).stream().anyMatch(a -> a.uid() == mstSet.uid), "MST déjà Posée : utilisable");
        ok(e.submit(0, new Action.Activate(mstSet.uid, "activate", List.of(prohibition.uid))));
        drain(e);
        assertTrue(e.activatable(0).isEmpty() || e.state().card(mst.uid).zone() == ZoneType.HAND);
        ok(e.submit(0, new Action.SetSpellTrap(mst.uid, 3)));       // Prohibition détruite : de nouveau permise
    }

    @Test
    void prohibitionAlsoStopsSummons() {
        DuelEngine e = engine();
        CardInstance fiend = inHand(e, FIEND, 0);
        ok(e.submit(0, new Action.Activate(inHand(e, PROHIBITION, 0).uid, "activate", List.of())));
        choose(e, "card:" + FIEND.id());
        drain(e);
        assertEquals(DuelEngine.E_PROHIBITED, e.submit(0, new Action.NormalSummon(fiend.uid, List.of(), 0)).errorKey());
        assertEquals(DuelEngine.E_PROHIBITED, e.submit(0, new Action.SetMonster(fiend.uid, List.of(), 0)).errorKey());
        ok(e.submit(0, new Action.NormalSummon(inHand(e, WALL, 0).uid, List.of(), 0)));
    }

    @Test
    void dimensionholeBlocksTheZoneUntilTheMonsterComesBack() {
        DuelEngine e = engine();
        CardInstance m = put(e, FIEND, 0, ZoneType.MONSTER_ZONE, 2);
        ok(e.submit(0, new Action.Activate(inHand(e, HOLE, 0).uid, "activate", List.of(m.uid))));
        drain(e);
        assertEquals(ZoneType.BANISHED, m.zone());
        assertFalse(e.state().player(0).monsterZoneUsable(2));
        assertTrue(e.viewFor(1).markers().stream().anyMatch(x -> x.key().equals(DuelView.BLOCKED_ZONES) && x.value() == 1 << 2));
        CardInstance other = inHand(e, WALL, 0);
        ok(e.submit(0, new Action.NormalSummon(other.uid, List.of(), 2)));
        assertNotEquals(2, other.sequence(), "zone inutilisable : une autre est prise");
        drain(e);
        advanceTo(e, 2, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, m.zone(), "pas pendant la Standby Phase adverse");
        advanceTo(e, 3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, m.zone());
        assertEquals(2, m.sequence());
        assertEquals(BattlePosition.FACE_UP_ATTACK, m.position());
        assertFalse(e.state().player(0).monsterZoneBlocked(2));
    }

    @Test
    void groundCollapseBlocksTwoFreeZonesWhileItStays() {
        DuelEngine e = engine();
        put(e, WALL, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance collapse = inHand(e, COLLAPSE, 0);
        ok(e.submit(0, new Action.Activate(collapse.uid, "activate", List.of())));
        for (int i = 0; i < 6 && e.pendingDecision() instanceof PendingDecision.RespondWindow w; i++) ok(e.submit(w.player(), new Action.Pass()));
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, e.pendingDecision());
        assertFalse(q.optionKeys().contains("ygocraft.option.zone.theirs.1"), "zone occupée");
        choose(e, "ygocraft.option.zone.theirs.2");
        choose(e, "ygocraft.option.zone.mine.1");
        drain(e);
        assertTrue(e.state().player(1).monsterZoneBlocked(1));
        assertTrue(e.state().player(0).monsterZoneBlocked(0));
        assertEquals(1, e.state().player(0).freeMonsterZone(), "la zone 1 est sautée");
        ok(e.submit(0, new Action.Activate(inHand(e, MST, 0).uid, "activate", List.of(collapse.uid))));
        drain(e);
        assertEquals(0, e.state().player(0).freeMonsterZone(), "Ground Collapse partie : zones libérées");
    }
}
