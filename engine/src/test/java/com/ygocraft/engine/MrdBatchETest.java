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
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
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

/** Metal Raiders, lot E : contrôle, Standby Phase, coût d'attaque, effets différés, Shield & Sword (vrais IDs). */
class MrdBatchETest {
    static CardData eff(long id, String name, MonsterRace race, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.DARK, race, 4, atk, def), "");
    }

    static final CardData DARK_ELF = eff(21417692L, "Dark Elf", MonsterRace.SPELLCASTER, 2000, 800);
    static final CardData LIZARD = eff(55875323L, "Electric Lizard", MonsterRace.THUNDER, 850, 800);
    static final CardData SCORPION = eff(13599884L, "Steel Scorpion", MonsterRace.MACHINE, 250, 300);
    static final CardData MUSHROOM = eff(93900406L, "Mushroom Man #2", MonsterRace.WARRIOR, 1250, 800);
    static final CardData BIG = CardData.monster(7L, "Big", new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.LIGHT,
            MonsterRace.DRAGON, 4, 1800, 1000), "");
    static final CardData HEART = CardData.spell(4031928L, "Change of Heart", SpellType.NORMAL, "");
    static final CardData RING = CardData.spell(20436034L, "Ring of Magnetism", SpellType.EQUIP, "");
    static final CardData SHIELD_SWORD = CardData.spell(52097679L, "Shield & Sword", SpellType.NORMAL, "");

    static DuelEngine engine() {
        CardScriptRegistry s = new CardScriptRegistry();
        LobScripts.registerAll(s);
        MrdScripts.registerAll(s);
        DuelEngine e = new DuelEngine(mapRepo(DARK_ELF, LIZARD, SCORPION, MUSHROOM, BIG, HEART, RING, SHIELD_SWORD, BEAVER_WARRIOR),
                s, DuelConfig.STANDARD, 5L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(BEAVER_WARRIOR, 40), 0);
        return e;
    }

    static void cast(DuelEngine e, CardData spell, List<Integer> targets) {
        CardInstance c = e.state().createCard(spell, 0, ZoneType.HAND);
        ok(e.submit(0, new Action.Activate(c.uid, "activate", targets)));
        drain(e);
    }

    /** P0 passe en Battle Phase depuis sa Main Phase 1. */
    static void battle(DuelEngine e) {
        ok(e.submit(0, new Action.NextPhase()));
        settle(e);
        assertEquals(Phase.BATTLE, e.state().phase());
    }

    @Test
    void changeOfHeartTakesControlUntilTheEndPhase() {
        DuelEngine e = engine();
        CardInstance theirs = put(e, BIG, 1, ZoneType.MONSTER_ZONE, 2);
        cast(e, HEART, List.of(theirs.uid));
        assertEquals(0, theirs.controller());
        assertTrue(e.state().player(0).monsters().contains(theirs));
        advanceTo(e, 2);
        assertEquals(1, theirs.controller(), "le contrôle revient à la fin du tour");
        assertEquals(ZoneType.MONSTER_ZONE, theirs.zone());
    }

    @Test
    void shieldAndSwordSwapsOriginalStatsForTheTurn() {
        DuelEngine e = engine();
        CardInstance big = put(e, BIG, 1, ZoneType.MONSTER_ZONE, 0);
        cast(e, SHIELD_SWORD, List.of());
        assertEquals(1000, e.effectiveAtk(big));
        assertEquals(1800, e.effectiveDef(big));
        advanceTo(e, 2);
        assertEquals(1800, e.effectiveAtk(big), "jusqu'à la fin du tour");
    }

    @Test
    void ringOfMagnetismForcesAttacksOntoTheEquippedMonster() {
        DuelEngine e = engine();
        CardInstance mine = put(e, BIG, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance other = put(e, BEAVER_WARRIOR, 0, ZoneType.MONSTER_ZONE, 1);
        cast(e, RING, List.of(mine.uid));
        assertEquals(1300, e.effectiveAtk(mine), "-500 ATK");
        CardInstance attacker = put(e, BIG, 1, ZoneType.MONSTER_ZONE, 0);
        advanceTo(e, 2);
        ok(e.submit(1, new Action.NextPhase()));
        settle(e);
        assertFalse(e.submit(1, new Action.DeclareAttack(attacker.uid, other.uid)).accepted(), "seul le monstre équipé peut être attaqué");
        ok(e.submit(1, new Action.DeclareAttack(attacker.uid, mine.uid)));
    }

    @Test
    void electricLizardAndSteelScorpionPunishTheAttacker() {
        DuelEngine e = engine();
        CardInstance lizard = put(e, LIZARD, 1, ZoneType.MONSTER_ZONE, 0);
        lizard.setPosition(com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE);
        CardInstance scorpion = put(e, SCORPION, 1, ZoneType.MONSTER_ZONE, 1);
        scorpion.setPosition(com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE);
        CardInstance a1 = put(e, BIG, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance a2 = put(e, BIG, 0, ZoneType.MONSTER_ZONE, 1);
        advanceTo(e, 3);
        battle(e);
        ok(e.submit(0, new Action.DeclareAttack(a1.uid, lizard.uid)));
        drain(e);
        ok(e.submit(0, new Action.DeclareAttack(a2.uid, scorpion.uid)));
        drain(e);
        advanceTo(e, 5);
        battle(e);
        assertFalse(e.submit(0, new Action.DeclareAttack(a1.uid, Action.DeclareAttack.DIRECT)).accepted(),
                "Electric Lizard : ne peut pas attaquer au tour suivant");
        assertEquals(ZoneType.MONSTER_ZONE, a2.zone());
        advanceTo(e, 7);
        assertEquals(ZoneType.MONSTER_ZONE, a2.zone(), "pas encore : détruit à la End Phase du tour 7");
        advanceTo(e, 8);
        assertEquals(ZoneType.GRAVEYARD, a2.zone(), "Steel Scorpion : détruit à la End Phase du 2e tour suivant");
    }

    @Test
    void darkElfPaysToAttackAndMushroomManDrainsItsController() {
        DuelEngine e = engine();
        CardInstance elf = put(e, DARK_ELF, 0, ZoneType.MONSTER_ZONE, 0);
        CardInstance mushroom = put(e, MUSHROOM, 1, ZoneType.MONSTER_ZONE, 4);
        advanceTo(e, 2);
        assertEquals(8000 - 300, e.state().player(1).lifePoints(), "Mushroom Man #2 : -300 LP à la Standby Phase de son contrôleur");
        advanceTo(e, 3);                                  // End Phase du tour 2 : P1 paie 500 et donne Mushroom Man #2
        assertEquals(0, mushroom.controller());
        assertEquals(8000 - 800, e.state().player(1).lifePoints());
        assertEquals(8000 - 300, e.state().player(0).lifePoints(), "la perte suit le nouveau contrôleur");
        battle(e);
        ok(e.submit(0, new Action.DeclareAttack(elf.uid, Action.DeclareAttack.DIRECT)));
        drain(e);
        assertEquals(8000 - 300 - 1000, e.state().player(0).lifePoints(), "Dark Elf : 1000 LP pour attaquer");
    }
}
