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

/** Pharaoh's Servant (PSV), lot E : Invocation Spéciale intrinsèque, immunités d'Umi, monstres détruits au combat, excavation. */
class PsvBatchETest {
    static final CardData MEGACYBER = monster(66362965L, "The Fiend Megacyber", MonsterFrame.EFFECT, Attribute.DARK, MonsterRace.WARRIOR, 6, 2200, 1200);
    static final CardData DEEPSEA = monster(24128274L, "Deepsea Warrior", MonsterFrame.EFFECT, Attribute.WATER, MonsterRace.WARRIOR, 5, 1600, 1800);
    static final CardData FISHERMAN = monster(3643300L, "The Legendary Fisherman", MonsterFrame.EFFECT, Attribute.WATER, MonsterRace.WARRIOR, 5, 1850, 1600);
    static final CardData BEETLE = monster(57409948L, "Bombardment Beetle", MonsterFrame.EFFECT, Attribute.WIND, MonsterRace.INSECT, 2, 400, 900);
    static final CardData VAMPIRE = monster(56387350L, "Vampire Baby", MonsterFrame.EFFECT, Attribute.DARK, MonsterRace.ZOMBIE, 3, 700, 1000);
    static final CardData SWORD_HUNTER = monster(51345461L, "Sword Hunter", MonsterFrame.EFFECT, Attribute.EARTH, MonsterRace.WARRIOR, 7, 2450, 1700);
    static final CardData JAR2 = monster(79106360L, "Morphing Jar #2", MonsterFrame.EFFECT, Attribute.EARTH, MonsterRace.ROCK, 3, 800, 700);
    static final CardData UMI = CardData.spell(22702055L, "Umi", SpellType.FIELD, "");
    static final CardData DARK_HOLE = CardData.spell(53129443L, "Dark Hole", SpellType.NORMAL, "");
    static final CardData SMALL = monster(941L, "Small", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 3, 500, 400);
    static final CardData NORMAL = monster(942L, "Normal", MonsterFrame.NORMAL, Attribute.EARTH, MonsterRace.WARRIOR, 4, 1800, 1000);
    static final CardData EFFECTY = monster(943L, "Effecty", MonsterFrame.EFFECT, Attribute.EARTH, MonsterRace.WARRIOR, 4, 1000, 1000);

    static DuelEngine engine(List<CardData> deck0, List<CardData> deck1) {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        MrlScripts.registerAll(s);
        PsvScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(MEGACYBER, DEEPSEA, FISHERMAN, BEETLE, VAMPIRE, SWORD_HUNTER, JAR2, UMI, DARK_HOLE, SMALL, NORMAL,
                EFFECTY, BEAVER_WARRIOR), s, DuelConfig.STANDARD, 19L);
        e.start(MrlBatchETest.deck(deck0), MrlBatchETest.deck(deck1), 0);
        return e;
    }

    static CardInstance inHand(DuelEngine e, CardData d, int p) { return e.state().createCard(d, p, ZoneType.HAND); }

    static CardInstance umi(DuelEngine e, int p) {
        CardInstance u = put(e, UMI, p, ZoneType.FIELD_ZONE, 0);
        u.setFaceUp(true);
        return u;
    }

    @Test
    void fiendMegacyberSpecialSummonsItselfWhenOutnumberedAndCanStillBeNormalSummoned() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance cyber = inHand(e, MEGACYBER, 0);
        put(e, SMALL, 1, ZoneType.MONSTER_ZONE, 0);
        assertFalse(e.submit(0, new Action.ProcedureSummon(cyber.uid, List.of(), Action.ANY_ZONE)).accepted(), "1 monstre adverse : pas assez");
        put(e, SMALL, 1, ZoneType.MONSTER_ZONE, 1);
        ok(e.submit(0, new Action.ProcedureSummon(cyber.uid, List.of(), Action.ANY_ZONE)));
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, cyber.zone());
        assertFalse(e.state().player(0).normalSummonUsed(), "Invocation Spéciale : l'Invocation Normale reste disponible");
        // un autre exemplaire peut être Invoqué Normalement (par Sacrifice : Niveau 6)
        CardInstance other = inHand(e, MEGACYBER, 0);
        ok(e.submit(0, new Action.NormalSummon(other.uid, List.of(cyber.uid))));
    }

    @Test
    void deepseaWarriorIgnoresSpellsWhileUmiIsOnTheField() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance deepsea = put(e, DEEPSEA, 1, ZoneType.MONSTER_ZONE, 0);
        CardInstance other = put(e, NORMAL, 1, ZoneType.MONSTER_ZONE, 1);
        umi(e, 0);
        ok(e.submit(0, new Action.Activate(inHand(e, DARK_HOLE, 0).uid, "activate", List.of())));
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, deepsea.zone(), "insensible à Dark Hole avec Umi");
        assertEquals(ZoneType.GRAVEYARD, other.zone());
        // sans Umi : affecté
        e.state().moveCard(e.state().player(0).fieldZone(), ZoneType.GRAVEYARD, 0, -1);
        ok(e.submit(0, new Action.Activate(inHand(e, DARK_HOLE, 0).uid, "activate", List.of())));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, deepsea.zone());
    }

    @Test
    void legendaryFishermanCannotBeAttackedButDirectAttacksStillWork() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance fisher = put(e, FISHERMAN, 1, ZoneType.MONSTER_ZONE, 0);
        umi(e, 1);
        CardInstance attacker = put(e, NORMAL, 0, ZoneType.MONSTER_ZONE, 0);
        MrlBatchFTest.advanceTo(e, 3, Phase.BATTLE);
        assertFalse(e.submit(0, new Action.DeclareAttack(attacker.uid, fisher.uid)).accepted(), "ne peut pas être attaqué");
        ok(e.submit(0, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT)));
        drain(e);
        assertEquals(8000 - 1800, e.state().player(1).lifePoints(), "attaque directe autorisée s'il est le seul monstre");
        CardInstance wall = put(e, SMALL, 1, ZoneType.MONSTER_ZONE, 1);
        CardInstance attacker2 = put(e, NORMAL, 0, ZoneType.MONSTER_ZONE, 1);
        assertFalse(e.submit(0, new Action.DeclareAttack(attacker2.uid, Action.DeclareAttack.DIRECT)).accepted(),
                "un autre monstre attaquable : pas d'attaque directe");
        ok(e.submit(0, new Action.DeclareAttack(attacker2.uid, wall.uid)));
    }

    @Test
    void bombardmentBeetleDestroysAFaceDownEffectMonsterOnly() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance beetle = put(e, BEETLE, 0, ZoneType.MONSTER_ZONE, 0);
        beetle.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance hiddenEffect = put(e, EFFECTY, 1, ZoneType.MONSTER_ZONE, 0);
        hiddenEffect.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        ok(e.submit(0, new Action.FlipSummon(beetle.uid)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, hiddenEffect.zone(), "monstre à effet face verso : détruit");
        CardInstance beetle2 = put(e, BEETLE, 0, ZoneType.MONSTER_ZONE, 1);
        beetle2.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance hiddenNormal = put(e, NORMAL, 1, ZoneType.MONSTER_ZONE, 1);
        hiddenNormal.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        ok(e.submit(0, new Action.FlipSummon(beetle2.uid)));
        drain(e);
        assertEquals(ZoneType.MONSTER_ZONE, hiddenNormal.zone());
        assertEquals(BattlePosition.FACE_DOWN_DEFENSE, hiddenNormal.position(), "Monstre Normal : remis tel quel");
    }

    @Test
    void vampireBabyRevivesItsVictimAtTheEndOfTheBattlePhase() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance baby = put(e, VAMPIRE, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance prey = put(e, SMALL, 1, ZoneType.MONSTER_ZONE, 0);
        MrlBatchFTest.advanceTo(e, 3, Phase.BATTLE);
        ok(e.submit(0, new Action.DeclareAttack(baby.uid, prey.uid)));
        drain(e);
        assertEquals(ZoneType.GRAVEYARD, prey.zone());
        MrlBatchFTest.advanceTo(e, 3, Phase.MAIN2);
        assertEquals(ZoneType.MONSTER_ZONE, prey.zone(), "Invoqué Spécialement à la fin de la Battle Phase");
        assertEquals(0, prey.controller(), "de votre côté du Terrain");
    }

    @Test
    void swordHunterEquipsItsVictimsAndGains200Each() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance hunter = put(e, SWORD_HUNTER, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance prey = put(e, SMALL, 1, ZoneType.MONSTER_ZONE, 0);
        MrlBatchFTest.advanceTo(e, 3, Phase.BATTLE);
        ok(e.submit(0, new Action.DeclareAttack(hunter.uid, prey.uid)));
        drain(e);
        MrlBatchFTest.advanceTo(e, 3, Phase.MAIN2);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, prey.zone(), "équipé comme Carte d'Équipement");
        assertEquals(2650, e.viewFor(0).cards().stream().filter(v -> v.uid() == hunter.uid).findFirst().orElseThrow().atk());
    }

    @Test
    void morphingJar2ShufflesMonstersAndExcavatesTheSameNumber() {
        DuelEngine e = engine(List.of(), List.of());
        CardInstance jar = put(e, JAR2, 0, ZoneType.MONSTER_ZONE, 0);
        jar.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        put(e, NORMAL, 1, ZoneType.MONSTER_ZONE, 0);
        put(e, NORMAL, 1, ZoneType.MONSTER_ZONE, 1);
        ok(e.submit(0, new Action.FlipSummon(jar.uid)));
        drain(e);
        // chaque Deck ne contient que des Monstres Normaux de Niveau 4 ou moins : autant de monstres reviennent, face verso
        assertEquals(1, e.state().player(0).monsters().size(), "le joueur 0 a mélangé 1 monstre (le Jar) : 1 Invoqué");
        assertEquals(2, e.state().player(1).monsters().size(), "le joueur 1 en a mélangé 2 : 2 Invoqués");
        assertTrue(e.state().monstersOnField().stream().allMatch(m -> m.position() == BattlePosition.FACE_DOWN_DEFENSE));
    }
}
