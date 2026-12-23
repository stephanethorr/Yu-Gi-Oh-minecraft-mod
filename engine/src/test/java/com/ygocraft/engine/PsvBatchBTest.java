package com.ygocraft.engine;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
import com.ygocraft.cards.psv.PsvScripts;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.engine.MrdBatchATest.*;
import static com.ygocraft.engine.MrdBatchBTest.drain;
import static com.ygocraft.engine.PsvBatchATest.monster;
import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Pharaoh's Servant (PSV), lot B : dommages perçants, seconde attaque, cartes jouées pendant les attaques. */
class PsvBatchBTest {
    static final CardData MAD_SWORD_BEAST = monster(79870141L, "Mad Sword Beast", MonsterFrame.EFFECT, Attribute.EARTH, MonsterRace.DINOSAUR, 4, 1400, 1200);
    static final CardData FAIRY_METEOR_CRUSH = CardData.spell(97687912L, "Fairy Meteor Crush", SpellType.EQUIP, "");
    static final CardData HAYABUSA = monster(21015833L, "Hayabusa Knight", MonsterFrame.EFFECT, Attribute.EARTH, MonsterRace.WARRIOR, 3, 1000, 700);
    static final CardData GOBLIN_FORCE = monster(78658564L, "Goblin Attack Force", MonsterFrame.EFFECT, Attribute.EARTH, MonsterRace.WARRIOR, 4, 2300, 0);
    static final CardData JAVELIN = CardData.trap(96355986L, "Enchanted Javelin", TrapType.NORMAL, "");
    static final CardData DRILL_BUG = monster(88733579L, "Drill Bug", MonsterFrame.EFFECT, Attribute.EARTH, MonsterRace.INSECT, 2, 1100, 200);
    static final CardData PARACIDE = monster(27911549L, "Parasite Paracide", MonsterFrame.EFFECT, Attribute.EARTH, MonsterRace.INSECT, 2, 500, 300);
    static final CardData WALL = monster(911L, "Wall", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.ROCK, 4, 0, 1000);
    static final CardData NORMAL = monster(912L, "Normal", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 4, 1800, 1000);

    static DuelEngine engine(List<CardData> deck0) {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        PsvScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(MAD_SWORD_BEAST, FAIRY_METEOR_CRUSH, HAYABUSA, GOBLIN_FORCE, JAVELIN, DRILL_BUG, PARACIDE,
                WALL, NORMAL, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 11L);
        e.start(MrlBatchETest.deck(deck0), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static CardInstance setDefender(DuelEngine e, int p) {
        CardInstance w = put(e, WALL, p, ZoneType.MONSTER_ZONE, 0);
        w.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        return w;
    }

    /** Attaque puis fenêtres passées / déclencheurs activés jusqu'au retour en Battle Step. */
    static void attack(DuelEngine e, CardInstance attacker, int target) {
        ok(e.submit(e.state().turnPlayer(), new Action.DeclareAttack(attacker.uid, target)));
        drain(e);
    }

    @Test
    void madSwordBeastInflictsPiercingDamageButANormalMonsterDoesNot() {
        DuelEngine e = engine(List.of());
        CardInstance beast = put(e, MAD_SWORD_BEAST, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance normal = put(e, NORMAL, 0, ZoneType.MONSTER_ZONE, 1);
        setDefender(e, 1);
        MrlBatchFTest.advanceTo(e, 3, Phase.BATTLE);
        attack(e, beast, e.state().player(1).monsters().getFirst().uid);
        assertEquals(8000 - 400, e.state().player(1).lifePoints(), "1400 contre 1000 DEF : 400 de dommages perçants");
        CardInstance wall2 = setDefender(e, 1);
        attack(e, normal, wall2.uid);
        assertEquals(7600, e.state().player(1).lifePoints(), "sans perce-défense : aucun dommage");
    }

    @Test
    void fairyMeteorCrushGivesPiercingToTheEquippedMonster() {
        DuelEngine e = engine(List.of());
        CardInstance normal = put(e, NORMAL, 0, ZoneType.MONSTER_ZONE, 0);
        ok(e.submit(0, new Action.Activate(e.state().createCard(FAIRY_METEOR_CRUSH, 0, ZoneType.HAND).uid, "activate", List.of(normal.uid))));
        drain(e);
        CardInstance wall = setDefender(e, 1);
        MrlBatchFTest.advanceTo(e, 3, Phase.BATTLE);
        attack(e, normal, wall.uid);
        assertEquals(8000 - 800, e.state().player(1).lifePoints());
    }

    @Test
    void hayabusaKnightAttacksTwiceOthersOnce() {
        DuelEngine e = engine(List.of());
        CardInstance knight = put(e, HAYABUSA, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance normal = put(e, NORMAL, 0, ZoneType.MONSTER_ZONE, 1);
        MrlBatchFTest.advanceTo(e, 3, Phase.BATTLE);
        attack(e, knight, Action.DeclareAttack.DIRECT);
        attack(e, knight, Action.DeclareAttack.DIRECT);
        assertFalse(e.submit(0, new Action.DeclareAttack(knight.uid, Action.DeclareAttack.DIRECT)).accepted(), "pas de 3e attaque");
        attack(e, normal, Action.DeclareAttack.DIRECT);
        assertFalse(e.submit(0, new Action.DeclareAttack(normal.uid, Action.DeclareAttack.DIRECT)).accepted(), "un seul attaque pour un monstre normal");
        assertEquals(8000 - 2000 - 1800, e.state().player(1).lifePoints());
    }

    @Test
    void goblinAttackForceRestsInDefenseUntilYourNextTurnIsOver() {
        DuelEngine e = engine(List.of());
        CardInstance goblin = put(e, GOBLIN_FORCE, 0, ZoneType.MONSTER_ZONE, 0);
        MrlBatchFTest.advanceTo(e, 3, Phase.BATTLE);
        attack(e, goblin, Action.DeclareAttack.DIRECT);
        MrlBatchFTest.advanceTo(e, 3, Phase.MAIN2);
        assertEquals(BattlePosition.FACE_UP_DEFENSE, goblin.position(), "passé en Défense à la fin de la Battle Phase");
        MrlBatchFTest.advanceTo(e, 5, Phase.MAIN1);
        assertFalse(e.submit(0, new Action.ChangePosition(goblin.uid)).accepted(), "position figée pendant votre prochain tour");
        MrlBatchFTest.advanceTo(e, 7, Phase.MAIN1);
        ok(e.submit(0, new Action.ChangePosition(goblin.uid)));
    }

    @Test
    void enchantedJavelinGainsTheAttackersAtk() {
        DuelEngine e = engine(List.of());
        CardInstance javelin = put(e, JAVELIN, 0, ZoneType.SPELL_TRAP_ZONE, 0);
        javelin.setFaceUp(false);
        CardInstance attacker = put(e, NORMAL, 1, ZoneType.MONSTER_ZONE, 0);
        MrlBatchFTest.advanceTo(e, 2, Phase.BATTLE);
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT)));
        assertTrue(e.pendingDecision() instanceof PendingDecision.RespondWindow w && w.player() == 0);
        ok(e.submit(0, new Action.Activate(javelin.uid, "activate", List.of(attacker.uid))));
        drain(e);
        assertEquals(8000 + 1800 - 1800, e.state().player(0).lifePoints(), "+1800 puis l'attaque directe de 1800");
    }

    @Test
    void drillBugPutsParasiteParacideOnTopOfTheDeck() {
        DuelEngine e = engine(List.of(PARACIDE));
        CardInstance bug = put(e, DRILL_BUG, 0, ZoneType.MONSTER_ZONE, 0);
        MrlBatchFTest.advanceTo(e, 3, Phase.BATTLE);
        attack(e, bug, Action.DeclareAttack.DIRECT);
        assertEquals(PARACIDE.id(), e.state().player(0).deck().getFirst().data.id(), "Parasite Paracide sur le dessus du Deck");
    }
}
